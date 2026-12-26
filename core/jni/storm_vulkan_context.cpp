#ifdef ANDROID

#include "storm_vulkan_internal.hpp"
#include <dlfcn.h>
#include <algorithm>


namespace {
std::mutex& g_last_vk_drv_mu() { static std::mutex m; return m; }
std::string& g_last_vk_drv_str() { static std::string s; return s; }
void g_last_vk_driver_info_set(const std::string& v) {
    std::lock_guard<std::mutex> lk(g_last_vk_drv_mu());
    g_last_vk_drv_str() = v;
}
} // namespace
namespace storm {
std::string vk_last_driver_info() {
    std::lock_guard<std::mutex> lk(g_last_vk_drv_mu());
    return g_last_vk_drv_str();
}
} // namespace storm

namespace storm {
namespace vk_detail {

std::mutex g_cache_dir_mu;
std::string g_cache_dir;

bool VulkanRenderer::probe_info(std::string& out_device_name,
                                std::string& out_device_api_ver,
                                std::string& out_instance_api_ver,
                                const std::string& custom_driver_path,
                                const std::string& native_lib_dir,
                                const std::string& tmp_dir) {
    std::lock_guard<std::mutex> lock(mu_);
    if (probed_once_ && probe_ok_ && custom_driver_path == probed_driver_path_) {
        out_device_name = device_name_;
        out_device_api_ver = device_api_ver_;
        out_instance_api_ver = instance_api_ver_;
        return true;
    }

    VkFuncs tmp{};
    if (!tmp.load_library(custom_driver_path, native_lib_dir, tmp_dir)) {
        return false;
    }
    if (!tmp.check_required_instance_extensions()) {
        safe_close_vk_lib(tmp.lib, tmp.using_custom_driver);
        return false;
    }

    uint32_t inst_ver = tmp.query_instance_version();
    uint32_t req_api = (inst_ver >= VK_API_VERSION_1_1) ? VK_API_VERSION_1_1 : VK_API_VERSION_1_0;

    VkApplicationInfo app{};
    app.sType = VK_STRUCTURE_TYPE_APPLICATION_INFO;
    app.pApplicationName = "STORM N64";
    app.apiVersion = req_api;
    const char* exts[] = { VK_KHR_SURFACE_EXTENSION_NAME, VK_KHR_ANDROID_SURFACE_EXTENSION_NAME };
    VkInstanceCreateInfo ci{};
    ci.sType = VK_STRUCTURE_TYPE_INSTANCE_CREATE_INFO;
    ci.pApplicationInfo = &app;
    ci.enabledExtensionCount = 2;
    ci.ppEnabledExtensionNames = exts;
    VkInstance inst = VK_NULL_HANDLE;
    VkResult cres = tmp.createInstance(&ci, nullptr, &inst);
    if (cres != VK_SUCCESS && app.apiVersion != VK_API_VERSION_1_0) {
        app.apiVersion = VK_API_VERSION_1_0;
        inst_ver = VK_API_VERSION_1_0;
        cres = tmp.createInstance(&ci, nullptr, &inst);
    }
    std::string inst_ver_str = format_vk_version(inst_ver);
    if (cres != VK_SUCCESS || inst == VK_NULL_HANDLE) {
        safe_close_vk_lib(tmp.lib, tmp.using_custom_driver);
        return false;
    }
    tmp.load_instance(inst);
    uint32_t count = 0;
    bool ok = false;
    if (tmp.enumeratePhysicalDevices && tmp.enumeratePhysicalDevices(inst, &count, nullptr) == VK_SUCCESS && count > 0) {
        std::vector<VkPhysicalDevice> devs(count);
        if (tmp.enumeratePhysicalDevices(inst, &count, devs.data()) == VK_SUCCESS) {
            VkPhysicalDevice chosen = devs[0];
            for (VkPhysicalDevice cand : devs) {
                if (tmp.supports_device_swapchain(cand)) {
                    chosen = cand;
                    break;
                }
            }
            VkPhysicalDeviceProperties props{};
            tmp.getPhysicalDeviceProperties(chosen, &props);
            std::string drv_str;
            if (tmp.getPhysicalDeviceProperties2 && props.apiVersion >= VK_API_VERSION_1_1) {
                VkPhysicalDeviceDriverProperties drv_props{};
                drv_props.sType = VK_STRUCTURE_TYPE_PHYSICAL_DEVICE_DRIVER_PROPERTIES;
                VkPhysicalDeviceProperties2 props2{};
                props2.sType = VK_STRUCTURE_TYPE_PHYSICAL_DEVICE_PROPERTIES_2;
                props2.pNext = &drv_props;
                tmp.getPhysicalDeviceProperties2(chosen, &props2);
                std::string dname(drv_props.driverName);
                std::string dinfo(drv_props.driverInfo);
                if (!dname.empty() && !dinfo.empty()) drv_str = dname + " " + dinfo;
                else if (!dname.empty()) drv_str = dname;
                else if (!dinfo.empty()) drv_str = dinfo;
            }
            driver_info_ = drv_str;
            g_last_vk_driver_info_set(drv_str);
            device_name_ = props.deviceName;
            device_api_ver_ = format_vk_version(props.apiVersion);
            instance_api_ver_ = inst_ver_str;
            out_device_name = device_name_;
            out_device_api_ver = device_api_ver_;
            out_instance_api_ver = instance_api_ver_;
            ok = true;
        }
    }
    if (tmp.destroyInstance) tmp.destroyInstance(inst, nullptr);
    safe_close_vk_lib(tmp.lib, tmp.using_custom_driver);
    if (ok) {
        probed_once_ = true;
        probe_ok_ = true;
        probed_driver_path_ = custom_driver_path;
    }
    return ok;
}

bool VulkanRenderer::init(ANativeWindow* window,
                          const std::string& custom_driver_path,
                          const std::string& native_lib_dir,
                          const std::string& tmp_dir) {
    std::lock_guard<std::mutex> lock(mu_);
    destroy_locked();
    if (!window) return false;
    if (ANativeWindow_getWidth(window) <= 0 || ANativeWindow_getHeight(window) <= 0) {
        VK_LOGW("vk_init deferred/rejected: ANativeWindow has 0x0 dimensions");
        return false;
    }
    window_ = window;
    ANativeWindow_acquire(window_);

    if (!vk_.load_library(custom_driver_path, native_lib_dir, tmp_dir)) {
        destroy_locked();
        return false;
    }
    if (!vk_.check_required_instance_extensions()) {
        VK_LOGE("Vulkan instance missing VK_KHR_surface or VK_KHR_android_surface");
        destroy_locked();
        return false;
    }

    uint32_t inst_ver = vk_.query_instance_version();
    uint32_t req_api = (inst_ver >= VK_API_VERSION_1_1) ? VK_API_VERSION_1_1 : VK_API_VERSION_1_0;

    VkApplicationInfo app{};
    app.sType = VK_STRUCTURE_TYPE_APPLICATION_INFO;
    app.pApplicationName = "STORM N64";
    app.applicationVersion = VK_MAKE_VERSION(1, 0, 1);
    app.pEngineName = "STORM N64 Core";
    app.engineVersion = VK_MAKE_VERSION(1, 0, 1);
    app.apiVersion = req_api;

    const char* inst_exts[] = { VK_KHR_SURFACE_EXTENSION_NAME, VK_KHR_ANDROID_SURFACE_EXTENSION_NAME };
    VkInstanceCreateInfo ici{};
    ici.sType = VK_STRUCTURE_TYPE_INSTANCE_CREATE_INFO;
    ici.pApplicationInfo = &app;
    ici.enabledExtensionCount = 2;
    ici.ppEnabledExtensionNames = inst_exts;

    VkResult cres = vk_.createInstance(&ici, nullptr, &instance_);
    if (cres != VK_SUCCESS && app.apiVersion != VK_API_VERSION_1_0) {
        app.apiVersion = VK_API_VERSION_1_0;
        inst_ver = VK_API_VERSION_1_0;
        cres = vk_.createInstance(&ici, nullptr, &instance_);
    }
    instance_api_ver_ = format_vk_version(inst_ver);
    if (cres != VK_SUCCESS || instance_ == VK_NULL_HANDLE) {
        VK_LOGE("vkCreateInstance failed: %d", static_cast<int>(cres));
        destroy_locked();
        return false;
    }
    if (!vk_.load_instance(instance_)) {
        destroy_locked();
        return false;
    }

    VkAndroidSurfaceCreateInfoKHR sci{};
    sci.sType = VK_STRUCTURE_TYPE_ANDROID_SURFACE_CREATE_INFO_KHR;
    sci.window = window_;
    if (vk_.createAndroidSurfaceKHR(instance_, &sci, nullptr, &surface_) != VK_SUCCESS || surface_ == VK_NULL_HANDLE) {
        VK_LOGE("vkCreateAndroidSurfaceKHR failed");
        destroy_locked();
        return false;
    }

    uint32_t dev_count = 0;
    if (vk_.enumeratePhysicalDevices(instance_, &dev_count, nullptr) != VK_SUCCESS || dev_count == 0) {
        destroy_locked();
        return false;
    }
    std::vector<VkPhysicalDevice> devs(dev_count);
    if (vk_.enumeratePhysicalDevices(instance_, &dev_count, devs.data()) != VK_SUCCESS || dev_count == 0) {
        destroy_locked();
        return false;
    }

    for (VkPhysicalDevice candidate : devs) {
        if (!vk_.supports_device_swapchain(candidate)) continue;
        uint32_t qfc = 0;
        vk_.getPhysicalDeviceQueueFamilyProperties(candidate, &qfc, nullptr);
        if (qfc == 0) continue;
        std::vector<VkQueueFamilyProperties> qfs(qfc);
        vk_.getPhysicalDeviceQueueFamilyProperties(candidate, &qfc, qfs.data());
        uint32_t cand_qf = UINT32_MAX;
        uint32_t first_gfx_qf = UINT32_MAX;
        for (uint32_t i = 0; i < qfc; ++i) {
            if (qfs[i].queueFlags & VK_QUEUE_GRAPHICS_BIT) {
                if (first_gfx_qf == UINT32_MAX) first_gfx_qf = i;
                VkBool32 present_ok = VK_FALSE;
                if (!vk_.getPhysicalDeviceSurfaceSupportKHR ||
                    (vk_.getPhysicalDeviceSurfaceSupportKHR(candidate, i, surface_, &present_ok) == VK_SUCCESS && present_ok)) {
                    cand_qf = i;
                    break;
                }
            }
        }
        if (cand_qf == UINT32_MAX) cand_qf = first_gfx_qf;
        if (cand_qf == UINT32_MAX) continue;

        std::vector<const char*> enabled_dev_exts = { VK_KHR_SWAPCHAIN_EXTENSION_NAME };
        if (vk_.supports_device_extension(candidate, "VK_KHR_portability_subset")) {
            enabled_dev_exts.push_back("VK_KHR_portability_subset");
        }

        float prio = 1.0f;
        VkDeviceQueueCreateInfo qci{};
        qci.sType = VK_STRUCTURE_TYPE_DEVICE_QUEUE_CREATE_INFO;
        qci.queueFamilyIndex = cand_qf;
        qci.queueCount = 1;
        qci.pQueuePriorities = &prio;

        VkDeviceCreateInfo dci{};
        dci.sType = VK_STRUCTURE_TYPE_DEVICE_CREATE_INFO;
        dci.queueCreateInfoCount = 1;
        dci.pQueueCreateInfos = &qci;
        dci.enabledExtensionCount = static_cast<uint32_t>(enabled_dev_exts.size());
        dci.ppEnabledExtensionNames = enabled_dev_exts.data();

        VkDevice cand_dev = VK_NULL_HANDLE;
        if (vk_.createDevice(candidate, &dci, nullptr, &cand_dev) != VK_SUCCESS || cand_dev == VK_NULL_HANDLE) {
            VK_LOGW("vkCreateDevice failed on candidate GPU, trying next physical device");
            continue;
        }
        if (!vk_.load_device(cand_dev)) {
            VK_LOGW("vk_.load_device failed on candidate GPU, destroying device and retrying");
            if (vk_.destroyDevice) vk_.destroyDevice(cand_dev, nullptr);
            continue;
        }

        phys_ = candidate;
        queue_family_ = cand_qf;
        device_ = cand_dev;
        break;
    }

    if (device_ == VK_NULL_HANDLE || phys_ == VK_NULL_HANDLE || queue_family_ == UINT32_MAX) {
        VK_LOGE("No usable Vulkan physical device succeeded");
        destroy_locked();
        return false;
    }

    VkPhysicalDeviceProperties props{};
    vk_.getPhysicalDeviceProperties(phys_, &props);
    device_name_ = props.deviceName;
    device_api_ver_ = format_vk_version(props.apiVersion);
    vendor_id_ = props.vendorID;
    device_id_ = props.deviceID;
    driver_ver_ = props.driverVersion;
    vk_.getPhysicalDeviceMemoryProperties(phys_, &mem_props_);
    vk_.getDeviceQueue(device_, queue_family_, 0, &queue_);

    VkCommandPoolCreateInfo cpci{};
    cpci.sType = VK_STRUCTURE_TYPE_COMMAND_POOL_CREATE_INFO;
    cpci.flags = VK_COMMAND_POOL_CREATE_RESET_COMMAND_BUFFER_BIT;
    cpci.queueFamilyIndex = queue_family_;
    if (vk_.createCommandPool(device_, &cpci, nullptr, &cmd_pool_) != VK_SUCCESS) {
        destroy_locked();
        return false;
    }

    std::array<VkCommandBuffer, kFramesInFlight> cmds{};
    VkCommandBufferAllocateInfo cbai{};
    cbai.sType = VK_STRUCTURE_TYPE_COMMAND_BUFFER_ALLOCATE_INFO;
    cbai.commandPool = cmd_pool_;
    cbai.level = VK_COMMAND_BUFFER_LEVEL_PRIMARY;
    cbai.commandBufferCount = kFramesInFlight;
    if (vk_.allocateCommandBuffers(device_, &cbai, cmds.data()) != VK_SUCCESS) {
        destroy_locked();
        return false;
    }

    VkSemaphoreCreateInfo sem_ci{ VK_STRUCTURE_TYPE_SEMAPHORE_CREATE_INFO, nullptr, 0 };
    VkFenceCreateInfo fence_ci{ VK_STRUCTURE_TYPE_FENCE_CREATE_INFO, nullptr, VK_FENCE_CREATE_SIGNALED_BIT };
    for (uint32_t i = 0; i < kFramesInFlight; ++i) {
        frames_[i].cmd = cmds[i];
        if (vk_.createSemaphore(device_, &sem_ci, nullptr, &frames_[i].img_avail) != VK_SUCCESS ||
            vk_.createFence(device_, &fence_ci, nullptr, &frames_[i].in_flight) != VK_SUCCESS) {
            destroy_locked();
            return false;
        }
    }

    if (!init_shared_descriptors_and_samplers_locked()) {
        VK_LOGE("Failed to initialize Vulkan samplers and descriptor sets");
        destroy_locked();
        return false;
    }
    if (!recreate_swapchain_locked()) {
        VK_LOGE("Failed to create initial Vulkan swapchain and present render pass");
        destroy_locked();
        return false;
    }

    init_gpu_postprocess_locked();

    probed_once_ = true;
    probe_ok_ = true;
    probed_driver_path_ = custom_driver_path;
    ready_ = true;
    VK_LOGI("Vulkan %s (instance %s, custom=%d, icd=%d, gpu_post=%d) initialized on %s (%ux%u, fmt=%d)",
            device_api_ver_.c_str(), instance_api_ver_.c_str(),
            vk_.using_custom_driver ? 1 : 0, vk_.using_direct_icd ? 1 : 0,
            gpu_post_ready_ ? 1 : 0,
            device_name_.c_str(), swap_extent_.width, swap_extent_.height,
            static_cast<int>(swap_format_));
    return true;
}

void VulkanRenderer::resize(int w, int h) {
    std::lock_guard<std::mutex> lock(mu_);
    if (!ready_ || w <= 0 || h <= 0) return;
    if (surface_w_ != w || surface_h_ != h || swap_extent_.width != static_cast<uint32_t>(w) || swap_extent_.height != static_cast<uint32_t>(h)) {
        surface_w_ = w;
        surface_h_ = h;
        need_recreate_ = true;
    }
}

void VulkanRenderer::destroy() {
    std::lock_guard<std::mutex> lock(mu_);
    destroy_locked();
}

std::string VulkanRenderer::device_name() {
    std::lock_guard<std::mutex> lock(mu_);
    return device_name_;
}

void VulkanRenderer::recreate_frame_img_avail_locked(FrameSlot& slot) {
    if (!device_) return;
    if (slot.img_avail && vk_.destroySemaphore) {
        vk_.destroySemaphore(device_, slot.img_avail, nullptr);
        slot.img_avail = VK_NULL_HANDLE;
    }
    if (vk_.createSemaphore) {
        VkSemaphoreCreateInfo sci{ VK_STRUCTURE_TYPE_SEMAPHORE_CREATE_INFO, nullptr, 0 };
        vk_.createSemaphore(device_, &sci, nullptr, &slot.img_avail);
    }
}

void VulkanRenderer::destroy_swapchain_views_and_fbs_locked() {
    for (VkFramebuffer fb : swap_framebuffers_) {
        if (fb && vk_.destroyFramebuffer) vk_.destroyFramebuffer(device_, fb, nullptr);
    }
    swap_framebuffers_.clear();
    for (VkImageView iv : swap_views_) {
        if (iv && vk_.destroyImageView) vk_.destroyImageView(device_, iv, nullptr);
    }
    swap_views_.clear();
}

bool VulkanRenderer::recreate_swapchain_locked() {
    if (device_) vk_.deviceWaitIdle(device_);
    librashader_reset_vk();

    const int win_w = window_ ? ANativeWindow_getWidth(window_) : 0;
    const int win_h = window_ ? ANativeWindow_getHeight(window_) : 0;
    if (win_w <= 0 || win_h <= 0) {
        VK_LOGW("Skipping swapchain creation on 0x0 ANativeWindow");
        return false;
    }

    VkSurfaceCapabilitiesKHR caps{};
    if (vk_.getPhysicalDeviceSurfaceCapabilitiesKHR(phys_, surface_, &caps) != VK_SUCCESS) return false;

    const VkSurfaceTransformFlagBitsKHR pre_transform =
        (caps.supportedTransforms & VK_SURFACE_TRANSFORM_IDENTITY_BIT_KHR)
            ? VK_SURFACE_TRANSFORM_IDENTITY_BIT_KHR
            : caps.currentTransform;
    swap_pre_transform_ = pre_transform;
    swap_current_transform_ = caps.currentTransform;

    const uint32_t req_w = static_cast<uint32_t>(surface_w_ > 0 ? surface_w_ : win_w);
    const uint32_t req_h = static_cast<uint32_t>(surface_h_ > 0 ? surface_h_ : win_h);
    const bool transform_matches = (pre_transform == caps.currentTransform);
    if (transform_matches &&
        caps.currentExtent.width != UINT32_MAX && caps.currentExtent.height != UINT32_MAX &&
        caps.currentExtent.width > 0 && caps.currentExtent.height > 0) {
        swap_extent_ = caps.currentExtent;
    } else {
        const uint32_t max_w = caps.maxImageExtent.width > 0 ? caps.maxImageExtent.width : req_w;
        const uint32_t max_h = caps.maxImageExtent.height > 0 ? caps.maxImageExtent.height : req_h;
        const uint32_t min_w = std::min(caps.minImageExtent.width, max_w);
        const uint32_t min_h = std::min(caps.minImageExtent.height, max_h);
        swap_extent_.width = std::clamp(req_w, min_w, max_w);
        swap_extent_.height = std::clamp(req_h, min_h, max_h);
    }
    if (swap_extent_.width == 0 || swap_extent_.height == 0) return false;

    uint32_t fmt_count = 0;
    vk_.getPhysicalDeviceSurfaceFormatsKHR(phys_, surface_, &fmt_count, nullptr);
    std::vector<VkSurfaceFormatKHR> raw_fmts(fmt_count);
    if (fmt_count > 0) {
        vk_.getPhysicalDeviceSurfaceFormatsKHR(phys_, surface_, &fmt_count, raw_fmts.data());
    }
    std::vector<VkSurfaceFormatKHR> ranked_fmts;
    ranked_fmts.reserve(raw_fmts.size() + 1);
    for (const auto& f : raw_fmts) {
        if (f.format == VK_FORMAT_UNDEFINED) {
            ranked_fmts.push_back({ VK_FORMAT_R8G8B8A8_UNORM, VK_COLOR_SPACE_SRGB_NONLINEAR_KHR });
        } else if (!is_a8b8g8r8_pack32(f.format)) {
            ranked_fmts.push_back(f);
        }
    }
    if (ranked_fmts.empty()) {
        if (!raw_fmts.empty()) ranked_fmts.push_back(raw_fmts[0]);
        else ranked_fmts.push_back({ VK_FORMAT_R8G8B8A8_UNORM, VK_COLOR_SPACE_SRGB_NONLINEAR_KHR });
    }
    std::stable_sort(ranked_fmts.begin(), ranked_fmts.end(), [](const VkSurfaceFormatKHR& a, const VkSurfaceFormatKHR& b) {
        return rank_surface_format(a.format) < rank_surface_format(b.format);
    });

    std::vector<VkPresentModeKHR> avail_pms;
    if (vk_.getPhysicalDeviceSurfacePresentModesKHR) {
        uint32_t pm_count = 0;
        if (vk_.getPhysicalDeviceSurfacePresentModesKHR(phys_, surface_, &pm_count, nullptr) == VK_SUCCESS && pm_count > 0) {
            avail_pms.resize(pm_count);
            vk_.getPhysicalDeviceSurfacePresentModesKHR(phys_, surface_, &pm_count, avail_pms.data());
        }
    }
    std::vector<VkPresentModeKHR> ranked_pms;
    const VkPresentModeKHR pm_order[] = {
        VK_PRESENT_MODE_MAILBOX_KHR,
        VK_PRESENT_MODE_IMMEDIATE_KHR,
        VK_PRESENT_MODE_FIFO_RELAXED_KHR,
        VK_PRESENT_MODE_FIFO_KHR,
    };
    for (VkPresentModeKHR cand : pm_order) {
        if (std::find(avail_pms.begin(), avail_pms.end(), cand) != avail_pms.end()) ranked_pms.push_back(cand);
    }
    if (std::find(ranked_pms.begin(), ranked_pms.end(), VK_PRESENT_MODE_FIFO_KHR) == ranked_pms.end()) {
        ranked_pms.push_back(VK_PRESENT_MODE_FIFO_KHR);
    }

    uint32_t img_count = std::max(2u, caps.minImageCount);
    if (caps.maxImageCount > 0 && img_count > caps.maxImageCount) img_count = caps.maxImageCount;

    VkCompositeAlphaFlagBitsKHR comp_alpha = VK_COMPOSITE_ALPHA_OPAQUE_BIT_KHR;
    if (caps.supportedCompositeAlpha & VK_COMPOSITE_ALPHA_OPAQUE_BIT_KHR) comp_alpha = VK_COMPOSITE_ALPHA_OPAQUE_BIT_KHR;
    else if (caps.supportedCompositeAlpha & VK_COMPOSITE_ALPHA_INHERIT_BIT_KHR) comp_alpha = VK_COMPOSITE_ALPHA_INHERIT_BIT_KHR;
    else if (caps.supportedCompositeAlpha & VK_COMPOSITE_ALPHA_PRE_MULTIPLIED_BIT_KHR) comp_alpha = VK_COMPOSITE_ALPHA_PRE_MULTIPLIED_BIT_KHR;
    else if (caps.supportedCompositeAlpha & VK_COMPOSITE_ALPHA_POST_MULTIPLIED_BIT_KHR) comp_alpha = VK_COMPOSITE_ALPHA_POST_MULTIPLIED_BIT_KHR;

    destroy_swapchain_views_and_fbs_locked();

    VkSwapchainKHR old_swapchain = swapchain_;
    swapchain_ = VK_NULL_HANDLE;
    VkSwapchainKHR new_swapchain = VK_NULL_HANDLE;
    VkSurfaceFormatKHR chosen_fmt = ranked_fmts[0];
    bool created = false;
    for (VkPresentModeKHR pm : ranked_pms) {
        for (const VkSurfaceFormatKHR& sf : ranked_fmts) {
            VkSwapchainCreateInfoKHR sci{};
            sci.sType = VK_STRUCTURE_TYPE_SWAPCHAIN_CREATE_INFO_KHR;
            sci.surface = surface_;
            sci.minImageCount = img_count;
            sci.imageFormat = sf.format;
            sci.imageColorSpace = sf.colorSpace;
            sci.imageExtent = swap_extent_;
            sci.imageArrayLayers = 1;
            sci.imageUsage = VK_IMAGE_USAGE_COLOR_ATTACHMENT_BIT;
            sci.imageSharingMode = VK_SHARING_MODE_EXCLUSIVE;
            sci.preTransform = pre_transform;
            sci.compositeAlpha = comp_alpha;
            sci.presentMode = pm;
            sci.clipped = VK_TRUE;
            sci.oldSwapchain = old_swapchain;

            if (vk_.createSwapchainKHR(device_, &sci, nullptr, &new_swapchain) == VK_SUCCESS && new_swapchain != VK_NULL_HANDLE) {
                chosen_fmt = sf;
                created = true;
                break;
            }
            if (old_swapchain != VK_NULL_HANDLE) {
                vk_.destroySwapchainKHR(device_, old_swapchain, nullptr);
                old_swapchain = VK_NULL_HANDLE;
            }
        }
        if (created) break;
    }

    if (old_swapchain != VK_NULL_HANDLE) {
        vk_.destroySwapchainKHR(device_, old_swapchain, nullptr);
        old_swapchain = VK_NULL_HANDLE;
    }
    if (!created && pre_transform != caps.currentTransform) {
        const VkExtent2D fallback_ext =
            (caps.currentExtent.width != UINT32_MAX && caps.currentExtent.height != UINT32_MAX &&
             caps.currentExtent.width > 0 && caps.currentExtent.height > 0)
                ? caps.currentExtent : swap_extent_;
        for (VkPresentModeKHR pm : ranked_pms) {
            for (const VkSurfaceFormatKHR& sf : ranked_fmts) {
                VkSwapchainCreateInfoKHR sci{};
                sci.sType = VK_STRUCTURE_TYPE_SWAPCHAIN_CREATE_INFO_KHR;
                sci.surface = surface_;
                sci.minImageCount = img_count;
                sci.imageFormat = sf.format;
                sci.imageColorSpace = sf.colorSpace;
                sci.imageExtent = fallback_ext;
                sci.imageArrayLayers = 1;
                sci.imageUsage = VK_IMAGE_USAGE_COLOR_ATTACHMENT_BIT;
                sci.imageSharingMode = VK_SHARING_MODE_EXCLUSIVE;
                sci.preTransform = caps.currentTransform;
                sci.compositeAlpha = comp_alpha;
                sci.presentMode = pm;
                sci.clipped = VK_TRUE;
                if (vk_.createSwapchainKHR(device_, &sci, nullptr, &new_swapchain) == VK_SUCCESS && new_swapchain != VK_NULL_HANDLE) {
                    chosen_fmt = sf;
                    swap_pre_transform_ = caps.currentTransform;
                    swap_extent_ = fallback_ext;
                    created = true;
                    break;
                }
            }
            if (created) break;
        }
    }
    if (!created) {
        VK_LOGE("vkCreateSwapchainKHR failed across all (presentMode, format) pairs");
        return false;
    }
    swapchain_ = new_swapchain;
    swap_format_ = chosen_fmt.format;

    if (!ensure_present_renderpass_and_pipeline_locked(swap_format_)) {
        VK_LOGE("Failed to build present RenderPass/Pipeline for swap format %d", static_cast<int>(swap_format_));
        return false;
    }

    uint32_t sc_cnt = 0;
    vk_.getSwapchainImagesKHR(device_, swapchain_, &sc_cnt, nullptr);
    swap_images_.resize(sc_cnt);
    if (sc_cnt > 0) vk_.getSwapchainImagesKHR(device_, swapchain_, &sc_cnt, swap_images_.data());
    if (swap_images_.empty()) return false;

    swap_views_.resize(swap_images_.size(), VK_NULL_HANDLE);
    swap_framebuffers_.resize(swap_images_.size(), VK_NULL_HANDLE);
    for (size_t i = 0; i < swap_images_.size(); ++i) {
        VkImageViewCreateInfo ivci{};
        ivci.sType = VK_STRUCTURE_TYPE_IMAGE_VIEW_CREATE_INFO;
        ivci.image = swap_images_[i];
        ivci.viewType = VK_IMAGE_VIEW_TYPE_2D;
        ivci.format = swap_format_;
        ivci.subresourceRange = { VK_IMAGE_ASPECT_COLOR_BIT, 0, 1, 0, 1 };
        if (vk_.createImageView(device_, &ivci, nullptr, &swap_views_[i]) != VK_SUCCESS) return false;

        VkFramebufferCreateInfo fbci{};
        fbci.sType = VK_STRUCTURE_TYPE_FRAMEBUFFER_CREATE_INFO;
        fbci.renderPass = present_rp_;
        fbci.attachmentCount = 1;
        fbci.pAttachments = &swap_views_[i];
        fbci.width = swap_extent_.width;
        fbci.height = swap_extent_.height;
        fbci.layers = 1;
        if (vk_.createFramebuffer(device_, &fbci, nullptr, &swap_framebuffers_[i]) != VK_SUCCESS) return false;
    }

    for (VkSemaphore s : render_done_sems_) {
        if (s) vk_.destroySemaphore(device_, s, nullptr);
    }
    render_done_sems_.assign(swap_images_.size(), VK_NULL_HANDLE);
    VkSemaphoreCreateInfo sem_ci{ VK_STRUCTURE_TYPE_SEMAPHORE_CREATE_INFO, nullptr, 0 };
    for (size_t i = 0; i < swap_images_.size(); ++i) {
        if (vk_.createSemaphore(device_, &sem_ci, nullptr, &render_done_sems_[i]) != VK_SUCCESS) return false;
    }
    return true;
}

void VulkanRenderer::destroy_slot_staging_locked(FrameSlot& slot) {
    if (slot.mapped_ptr && slot.staging_mem && vk_.unmapMemory) {
        vk_.unmapMemory(device_, slot.staging_mem);
        slot.mapped_ptr = nullptr;
    }
    if (slot.staging_buf && vk_.destroyBuffer) { vk_.destroyBuffer(device_, slot.staging_buf, nullptr); slot.staging_buf = VK_NULL_HANDLE; }
    if (slot.staging_mem && vk_.freeMemory) { vk_.freeMemory(device_, slot.staging_mem, nullptr); slot.staging_mem = VK_NULL_HANDLE; }
    slot.staging_bytes = 0;
}

void VulkanRenderer::destroy_offscreen_locked(OffscreenTarget& t) {
    if (t.fb && vk_.destroyFramebuffer) { vk_.destroyFramebuffer(device_, t.fb, nullptr); t.fb = VK_NULL_HANDLE; }
    if (t.view && vk_.destroyImageView) { vk_.destroyImageView(device_, t.view, nullptr); t.view = VK_NULL_HANDLE; }
    if (t.img && vk_.destroyImage) { vk_.destroyImage(device_, t.img, nullptr); t.img = VK_NULL_HANDLE; }
    if (t.mem && vk_.freeMemory) { vk_.freeMemory(device_, t.mem, nullptr); t.mem = VK_NULL_HANDLE; }
    t.w = t.h = 0;
    t.layout = VK_IMAGE_LAYOUT_UNDEFINED;
}

void VulkanRenderer::destroy_locked() {
    ready_ = false;
    need_recreate_ = false;
    gpu_post_ready_ = false;
    if (device_) {
        if (vk_.deviceWaitIdle) vk_.deviceWaitIdle(device_);
        save_pipeline_cache_locked();
        librashader_reset_vk();

        destroy_swapchain_views_and_fbs_locked();
        if (present_pipe_ && vk_.destroyPipeline) { vk_.destroyPipeline(device_, present_pipe_, nullptr); present_pipe_ = VK_NULL_HANDLE; }
        if (present_rp_ && vk_.destroyRenderPass) { vk_.destroyRenderPass(device_, present_rp_, nullptr); present_rp_ = VK_NULL_HANDLE; }
        if (present_pipe_layout_ && vk_.destroyPipelineLayout) { vk_.destroyPipelineLayout(device_, present_pipe_layout_, nullptr); present_pipe_layout_ = VK_NULL_HANDLE; }
        if (present_ds_layout_ && vk_.destroyDescriptorSetLayout) { vk_.destroyDescriptorSetLayout(device_, present_ds_layout_, nullptr); present_ds_layout_ = VK_NULL_HANDLE; }
        present_ds_sets_.fill(VK_NULL_HANDLE);
        present_pipe_fmt_ = VK_FORMAT_UNDEFINED;

        destroy_offscreen_locked(raw_targets_[0]);
        destroy_offscreen_locked(raw_targets_[1]);
        destroy_offscreen_locked(fg_target_);
        destroy_offscreen_locked(fsr_stage1_target_);
        destroy_offscreen_locked(fsr_history_target_);
        destroy_offscreen_locked(fsr_rcas_target_);
        destroy_offscreen_locked(depth_target_);
        destroy_offscreen_locked(shader_out_target_);

        auto dp = [&](VkPipeline& p) {
            if (p && vk_.destroyPipeline) { vk_.destroyPipeline(device_, p, nullptr); p = VK_NULL_HANDLE; }
        };
        dp(fg_pipe_); dp(easu_pipe_); dp(temporal_pipe_); dp(rcas_pipe_); dp(depth3d_pipe_);
        if (offscreen_rp_ && vk_.destroyRenderPass) { vk_.destroyRenderPass(device_, offscreen_rp_, nullptr); offscreen_rp_ = VK_NULL_HANDLE; }
        if (pipe_layout_ && vk_.destroyPipelineLayout) { vk_.destroyPipelineLayout(device_, pipe_layout_, nullptr); pipe_layout_ = VK_NULL_HANDLE; }
        if (ds_pool_ && vk_.destroyDescriptorPool) { vk_.destroyDescriptorPool(device_, ds_pool_, nullptr); ds_pool_ = VK_NULL_HANDLE; }
        for (auto& arr : ds_sets_) arr.fill(VK_NULL_HANDLE);
        if (ds_layout_ && vk_.destroyDescriptorSetLayout) { vk_.destroyDescriptorSetLayout(device_, ds_layout_, nullptr); ds_layout_ = VK_NULL_HANDLE; }
        if (nearest_sampler_ && vk_.destroySampler) { vk_.destroySampler(device_, nearest_sampler_, nullptr); nearest_sampler_ = VK_NULL_HANDLE; }
        if (linear_sampler_ && vk_.destroySampler) { vk_.destroySampler(device_, linear_sampler_, nullptr); linear_sampler_ = VK_NULL_HANDLE; }
        if (pipeline_cache_ && vk_.destroyPipelineCache) { vk_.destroyPipelineCache(device_, pipeline_cache_, nullptr); pipeline_cache_ = VK_NULL_HANDLE; }

        for (auto& slot : frames_) {
            destroy_slot_staging_locked(slot);
            if (slot.in_flight && vk_.destroyFence) { vk_.destroyFence(device_, slot.in_flight, nullptr); slot.in_flight = VK_NULL_HANDLE; }
            if (slot.img_avail && vk_.destroySemaphore) { vk_.destroySemaphore(device_, slot.img_avail, nullptr); slot.img_avail = VK_NULL_HANDLE; }
            slot.cmd = VK_NULL_HANDLE;
        }
        for (VkSemaphore s : render_done_sems_) {
            if (s && vk_.destroySemaphore) vk_.destroySemaphore(device_, s, nullptr);
        }
        render_done_sems_.clear();
        if (cmd_pool_ && vk_.destroyCommandPool) { vk_.destroyCommandPool(device_, cmd_pool_, nullptr); cmd_pool_ = VK_NULL_HANDLE; }
        if (swapchain_ && vk_.destroySwapchainKHR) { vk_.destroySwapchainKHR(device_, swapchain_, nullptr); swapchain_ = VK_NULL_HANDLE; }
        if (vk_.destroyDevice) vk_.destroyDevice(device_, nullptr);
        device_ = VK_NULL_HANDLE;
    }
    if (surface_ && instance_ && vk_.destroySurfaceKHR) { vk_.destroySurfaceKHR(instance_, surface_, nullptr); surface_ = VK_NULL_HANDLE; }
    if (instance_ && vk_.destroyInstance) { vk_.destroyInstance(instance_, nullptr); instance_ = VK_NULL_HANDLE; }
    if (window_) { ANativeWindow_release(window_); window_ = nullptr; }
    safe_close_vk_lib(vk_.lib, vk_.using_custom_driver);
    swap_images_.clear();
    raw_mirror_[0].clear();
    raw_mirror_[1].clear();
    raw_valid_[0] = raw_valid_[1] = false;
    cached_w_ = cached_h_ = 0;
    last_uploaded_seq_ = 0;
    fsr3_history_valid_ = false;
    fsr3_frame_idx_ = 0;
    frame_idx_ = 0;
}

} // namespace vk_detail
} // namespace storm

#endif // ANDROID
