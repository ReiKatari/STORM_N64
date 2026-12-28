#ifdef ANDROID

#include "storm_vulkan_internal.hpp"
#include <android/api-level.h>
#include <dlfcn.h>
#include <cstdlib>
#include <type_traits>

#if defined(STORM_HAS_ADRENOTOOLS) && defined(__aarch64__)
#include <adrenotools/driver.h>
#endif

namespace storm {
namespace vk_detail {

using PFN_vk_icdNegotiateLoaderICDInterfaceVersion = VkResult(VKAPI_PTR*)(uint32_t*);

void* VkFuncs::try_open_direct_icd(const std::string& driver_path, PFN_vkGetInstanceProcAddr& out_get) {
    out_get = nullptr;
    if (driver_path.empty()) return nullptr;
    void* h = dlopen(driver_path.c_str(), RTLD_NOW | RTLD_LOCAL);
    if (!h) {
        VK_LOGW("Direct ICD dlopen failed for %s: %s", driver_path.c_str(), dlerror() ? dlerror() : "unknown");
        return nullptr;
    }

    auto get = reinterpret_cast<PFN_vkGetInstanceProcAddr>(dlsym(h, "vk_icdGetInstanceProcAddr"));
    if (!get) {
        safe_close_vk_lib(h, true);
        return nullptr;
    }

    auto negotiate = reinterpret_cast<PFN_vk_icdNegotiateLoaderICDInterfaceVersion>(
        dlsym(h, "vk_icdNegotiateLoaderICDInterfaceVersion"));
    if (!negotiate) {
        negotiate = reinterpret_cast<PFN_vk_icdNegotiateLoaderICDInterfaceVersion>(
            get(VK_NULL_HANDLE, "vk_icdNegotiateLoaderICDInterfaceVersion"));
    }
    uint32_t iface_ver = 5;
    if (negotiate) {
        const VkResult nres = negotiate(&iface_ver);
        if (nres != VK_SUCCESS || iface_ver < 4) {
            VK_LOGW("Direct ICD interface version rejected (%u, res=%d)", iface_ver, static_cast<int>(nres));
            safe_close_vk_lib(h, true);
            return nullptr;
        }
    }

    auto enum_exts = reinterpret_cast<PFN_vkEnumerateInstanceExtensionProperties>(
        get(VK_NULL_HANDLE, "vkEnumerateInstanceExtensionProperties"));
    uint32_t ext_cnt = 0;
    if (!get(VK_NULL_HANDLE, "vkCreateInstance") || !enum_exts ||
        enum_exts(nullptr, &ext_cnt, nullptr) != VK_SUCCESS || ext_cnt == 0) {
        safe_close_vk_lib(h, true);
        return nullptr;
    }

    std::vector<VkExtensionProperties> exts(ext_cnt);
    if (enum_exts(nullptr, &ext_cnt, exts.data()) != VK_SUCCESS) {
        safe_close_vk_lib(h, true);
        return nullptr;
    }
    auto has_ext = [&](const char* name) {
        for (uint32_t i = 0; i < ext_cnt; ++i) {
            if (std::strcmp(exts[i].extensionName, name) == 0) return true;
        }
        return false;
    };
    if (!has_ext(VK_KHR_SURFACE_EXTENSION_NAME) || !has_ext(VK_KHR_ANDROID_SURFACE_EXTENSION_NAME)) {
        VK_LOGW("Direct ICD missing required surface extensions on %s", driver_path.c_str());
        safe_close_vk_lib(h, true);
        return nullptr;
    }

    out_get = get;
    return h;
}

bool VkFuncs::load_library(const std::string& custom_driver_path,
                           const std::string& native_lib_dir,
                           const std::string& tmp_dir) {
    safe_close_vk_lib(lib, using_custom_driver);
    getInstanceProcAddr = nullptr;
    getDeviceProcAddr = nullptr;
    enumerateInstanceExtensionProperties = nullptr;
    createInstance = nullptr;
    using_custom_driver = false;
    using_direct_icd = false;

    if (!custom_driver_path.empty()) {
        const bool is_panvk_or_mali =
            contains_ci(custom_driver_path, "panvk") ||
            contains_ci(custom_driver_path, "panfrost") ||
            contains_ci(custom_driver_path, "malisx2") ||
            contains_ci(custom_driver_path, "mali");

        if (is_panvk_or_mali) {
            setenv("PAN_I_WANT_A_BROKEN_VULKAN_DRIVER", "1", 1);
            setenv("MESA_NO_ERROR", "1", 1);
            if (post_process_state().storm_compiler_enabled.load(std::memory_order_relaxed)) {
                setenv("PAN_MESA_DEBUG", "gofaster", 0);
            }
            // Mali/PanVK: Tier-1 Direct ICD first
            PFN_vkGetInstanceProcAddr icd_get = nullptr;
            lib = try_open_direct_icd(custom_driver_path, icd_get);
            if (lib && icd_get) {
                getInstanceProcAddr = icd_get;
                using_custom_driver = true;
                using_direct_icd = true;
                VK_LOGI("Loaded custom Mali/PanVK ICD via Direct ICD: %s", custom_driver_path.c_str());
            }
        } else {
            // Clear any prior Mali/PanVK env overrides when loading Turnip/Adreno or other ICDs
            unsetenv("PAN_I_WANT_A_BROKEN_VULKAN_DRIVER");
            unsetenv("MESA_NO_ERROR");
            unsetenv("PAN_MESA_DEBUG");

#if defined(STORM_HAS_ADRENOTOOLS) && defined(__aarch64__)
            // Adreno/Turnip: libadrenotools MUST run before direct dlopen
            if (!native_lib_dir.empty()) {
                std::string drv_dir, drv_name;
                split_dir_and_file(custom_driver_path, drv_dir, drv_name);
                if (!drv_dir.empty() && !drv_name.empty()) {
                    const char* tmp_ptr = (android_get_device_api_level() < 29 && !tmp_dir.empty())
                        ? tmp_dir.c_str() : nullptr;
                    lib = adrenotools_open_libvulkan(
                        RTLD_NOW | RTLD_LOCAL,
                        ADRENOTOOLS_DRIVER_CUSTOM,
                        tmp_ptr,
                        native_lib_dir.c_str(),
                        drv_dir.c_str(),
                        drv_name.c_str(),
                        nullptr,
                        nullptr);
                    if (lib) {
                        using_custom_driver = true;
                        VK_LOGI("Loaded custom Turnip/Adreno driver via libadrenotools: %s", drv_name.c_str());
                    }
                }
            }
#else
            (void)native_lib_dir;
            (void)tmp_dir;
#endif
            if (!lib) {
                PFN_vkGetInstanceProcAddr icd_get = nullptr;
                lib = try_open_direct_icd(custom_driver_path, icd_get);
                if (lib && icd_get) {
                    getInstanceProcAddr = icd_get;
                    using_custom_driver = true;
                    using_direct_icd = true;
                    VK_LOGI("Loaded custom Vulkan driver via Direct ICD fallback: %s", custom_driver_path.c_str());
                }
            }
        }
    } else {
        unsetenv("PAN_I_WANT_A_BROKEN_VULKAN_DRIVER");
        unsetenv("MESA_NO_ERROR");
        unsetenv("PAN_MESA_DEBUG");
    }

    if (!lib) {
        if (!custom_driver_path.empty()) {
            VK_LOGW("Custom Vulkan driver (%s) failed Tier-1/Tier-2, falling back to system libvulkan.so",
                    custom_driver_path.c_str());
        }
        lib = dlopen("libvulkan.so", RTLD_NOW | RTLD_LOCAL);
    }
    if (!lib) {
        VK_LOGE("Failed to dlopen libvulkan.so");
        return false;
    }

    if (!getInstanceProcAddr) {
        getInstanceProcAddr = reinterpret_cast<PFN_vkGetInstanceProcAddr>(dlsym(lib, "vkGetInstanceProcAddr"));
        if (!getInstanceProcAddr) {
            getInstanceProcAddr = reinterpret_cast<PFN_vkGetInstanceProcAddr>(dlsym(lib, "vk_icdGetInstanceProcAddr"));
        }
    }
    if (!getInstanceProcAddr) {
        safe_close_vk_lib(lib, using_custom_driver);
        return false;
    }
    enumerateInstanceExtensionProperties = reinterpret_cast<PFN_vkEnumerateInstanceExtensionProperties>(
        getInstanceProcAddr(VK_NULL_HANDLE, "vkEnumerateInstanceExtensionProperties"));
    if (!enumerateInstanceExtensionProperties && !using_direct_icd && lib) {
        enumerateInstanceExtensionProperties = reinterpret_cast<PFN_vkEnumerateInstanceExtensionProperties>(
            dlsym(lib, "vkEnumerateInstanceExtensionProperties"));
    }
    createInstance = reinterpret_cast<PFN_vkCreateInstance>(
        getInstanceProcAddr(VK_NULL_HANDLE, "vkCreateInstance"));
    if (!createInstance && !using_direct_icd && lib) {
        createInstance = reinterpret_cast<PFN_vkCreateInstance>(dlsym(lib, "vkCreateInstance"));
    }
    if (!createInstance) {
        safe_close_vk_lib(lib, using_custom_driver);
        getInstanceProcAddr = nullptr;
        return false;
    }
    return true;
}

bool VkFuncs::check_required_instance_extensions() const {
    if (!enumerateInstanceExtensionProperties) return true;
    uint32_t ext_cnt = 0;
    if (enumerateInstanceExtensionProperties(nullptr, &ext_cnt, nullptr) != VK_SUCCESS || ext_cnt == 0) {
        return false;
    }
    std::vector<VkExtensionProperties> exts(ext_cnt);
    if (enumerateInstanceExtensionProperties(nullptr, &ext_cnt, exts.data()) != VK_SUCCESS) {
        return false;
    }
    auto has = [&](const char* name) {
        for (const auto& e : exts) {
            if (std::strcmp(e.extensionName, name) == 0) return true;
        }
        return false;
    };
    return has(VK_KHR_SURFACE_EXTENSION_NAME) && has(VK_KHR_ANDROID_SURFACE_EXTENSION_NAME);
}

uint32_t VkFuncs::query_instance_version() const {
    if (!getInstanceProcAddr) return VK_API_VERSION_1_0;
    auto fn = reinterpret_cast<PFN_vkEnumerateInstanceVersion>(
        getInstanceProcAddr(VK_NULL_HANDLE, "vkEnumerateInstanceVersion"));
    uint32_t ver = VK_API_VERSION_1_0;
    if (fn && fn(&ver) == VK_SUCCESS && ver >= VK_API_VERSION_1_0) {
        return ver;
    }
    return VK_API_VERSION_1_0;
}

bool VkFuncs::load_instance(VkInstance inst) {
    auto g = [&](auto& fn, const char* name) {
        auto p = reinterpret_cast<std::decay_t<decltype(fn)>>(getInstanceProcAddr(inst, name));
        if (!p && !using_direct_icd && lib) {
            p = reinterpret_cast<std::decay_t<decltype(fn)>>(dlsym(lib, name));
        }
        fn = p;
    };
    g(getDeviceProcAddr, "vkGetDeviceProcAddr");
    g(destroyInstance, "vkDestroyInstance");
    g(enumeratePhysicalDevices, "vkEnumeratePhysicalDevices");
    g(enumerateDeviceExtensionProperties, "vkEnumerateDeviceExtensionProperties");
    g(getPhysicalDeviceProperties, "vkGetPhysicalDeviceProperties");
    g(getPhysicalDeviceProperties2, "vkGetPhysicalDeviceProperties2");
    g(getPhysicalDeviceMemoryProperties, "vkGetPhysicalDeviceMemoryProperties");
    g(getPhysicalDeviceQueueFamilyProperties, "vkGetPhysicalDeviceQueueFamilyProperties");
    g(createDevice, "vkCreateDevice");
    g(destroyDevice, "vkDestroyDevice");
    g(getDeviceQueue, "vkGetDeviceQueue");
    g(deviceWaitIdle, "vkDeviceWaitIdle");
    g(createAndroidSurfaceKHR, "vkCreateAndroidSurfaceKHR");
    g(destroySurfaceKHR, "vkDestroySurfaceKHR");
    g(getPhysicalDeviceSurfaceSupportKHR, "vkGetPhysicalDeviceSurfaceSupportKHR");
    g(getPhysicalDeviceSurfaceCapabilitiesKHR, "vkGetPhysicalDeviceSurfaceCapabilitiesKHR");
    g(getPhysicalDeviceSurfaceFormatsKHR, "vkGetPhysicalDeviceSurfaceFormatsKHR");
    g(getPhysicalDeviceSurfacePresentModesKHR, "vkGetPhysicalDeviceSurfacePresentModesKHR");
    g(createSwapchainKHR, "vkCreateSwapchainKHR");
    g(destroySwapchainKHR, "vkDestroySwapchainKHR");
    g(getSwapchainImagesKHR, "vkGetSwapchainImagesKHR");
    g(acquireNextImageKHR, "vkAcquireNextImageKHR");
    g(queuePresentKHR, "vkQueuePresentKHR");
    g(createCommandPool, "vkCreateCommandPool");
    g(destroyCommandPool, "vkDestroyCommandPool");
    g(allocateCommandBuffers, "vkAllocateCommandBuffers");
    g(resetCommandBuffer, "vkResetCommandBuffer");
    g(beginCommandBuffer, "vkBeginCommandBuffer");
    g(endCommandBuffer, "vkEndCommandBuffer");
    g(queueSubmit, "vkQueueSubmit");
    g(createSemaphore, "vkCreateSemaphore");
    g(destroySemaphore, "vkDestroySemaphore");
    g(createFence, "vkCreateFence");
    g(destroyFence, "vkDestroyFence");
    g(waitForFences, "vkWaitForFences");
    g(resetFences, "vkResetFences");
    g(createBuffer, "vkCreateBuffer");
    g(destroyBuffer, "vkDestroyBuffer");
    g(getBufferMemoryRequirements, "vkGetBufferMemoryRequirements");
    g(bindBufferMemory, "vkBindBufferMemory");
    g(createImage, "vkCreateImage");
    g(destroyImage, "vkDestroyImage");
    g(getImageMemoryRequirements, "vkGetImageMemoryRequirements");
    g(bindImageMemory, "vkBindImageMemory");
    g(createImageView, "vkCreateImageView");
    g(destroyImageView, "vkDestroyImageView");
    g(createFramebuffer, "vkCreateFramebuffer");
    g(destroyFramebuffer, "vkDestroyFramebuffer");
    g(createRenderPass, "vkCreateRenderPass");
    g(destroyRenderPass, "vkDestroyRenderPass");
    g(createSampler, "vkCreateSampler");
    g(destroySampler, "vkDestroySampler");
    g(createShaderModule, "vkCreateShaderModule");
    g(destroyShaderModule, "vkDestroyShaderModule");
    g(createDescriptorSetLayout, "vkCreateDescriptorSetLayout");
    g(destroyDescriptorSetLayout, "vkDestroyDescriptorSetLayout");
    g(createDescriptorPool, "vkCreateDescriptorPool");
    g(destroyDescriptorPool, "vkDestroyDescriptorPool");
    g(allocateDescriptorSets, "vkAllocateDescriptorSets");
    g(updateDescriptorSets, "vkUpdateDescriptorSets");
    g(createPipelineLayout, "vkCreatePipelineLayout");
    g(destroyPipelineLayout, "vkDestroyPipelineLayout");
    g(createPipelineCache, "vkCreatePipelineCache");
    g(destroyPipelineCache, "vkDestroyPipelineCache");
    g(getPipelineCacheData, "vkGetPipelineCacheData");
    g(createGraphicsPipelines, "vkCreateGraphicsPipelines");
    g(destroyPipeline, "vkDestroyPipeline");
    g(allocateMemory, "vkAllocateMemory");
    g(freeMemory, "vkFreeMemory");
    g(mapMemory, "vkMapMemory");
    g(unmapMemory, "vkUnmapMemory");
    g(cmdPipelineBarrier, "vkCmdPipelineBarrier");
    g(cmdCopyBufferToImage, "vkCmdCopyBufferToImage");
    g(cmdBeginRenderPass, "vkCmdBeginRenderPass");
    g(cmdEndRenderPass, "vkCmdEndRenderPass");
    g(cmdBindPipeline, "vkCmdBindPipeline");
    g(cmdBindDescriptorSets, "vkCmdBindDescriptorSets");
    g(cmdPushConstants, "vkCmdPushConstants");
    g(cmdSetViewport, "vkCmdSetViewport");
    g(cmdSetScissor, "vkCmdSetScissor");
    g(cmdDraw, "vkCmdDraw");
    return enumeratePhysicalDevices && createDevice && createAndroidSurfaceKHR &&
           getPhysicalDeviceProperties && getPhysicalDeviceMemoryProperties &&
           getPhysicalDeviceQueueFamilyProperties;
}

bool VkFuncs::load_device(VkDevice device) {
    if (!getDeviceProcAddr || device == VK_NULL_HANDLE) {
        return createSwapchainKHR && createRenderPass && createGraphicsPipelines;
    }
    auto d = [&](auto& fn, const char* name) {
        auto p = reinterpret_cast<std::decay_t<decltype(fn)>>(vkGetDeviceProcAddr_dispatch(device, name));
        if (p) fn = p;
        if (!fn && !using_direct_icd && lib) {
            fn = reinterpret_cast<std::decay_t<decltype(fn)>>(dlsym(lib, name));
        }
    };
    d(destroyDevice, "vkDestroyDevice");
    d(getDeviceQueue, "vkGetDeviceQueue");
    d(deviceWaitIdle, "vkDeviceWaitIdle");
    d(createSwapchainKHR, "vkCreateSwapchainKHR");
    d(destroySwapchainKHR, "vkDestroySwapchainKHR");
    d(getSwapchainImagesKHR, "vkGetSwapchainImagesKHR");
    d(acquireNextImageKHR, "vkAcquireNextImageKHR");
    d(queuePresentKHR, "vkQueuePresentKHR");
    d(createCommandPool, "vkCreateCommandPool");
    d(destroyCommandPool, "vkDestroyCommandPool");
    d(allocateCommandBuffers, "vkAllocateCommandBuffers");
    d(resetCommandBuffer, "vkResetCommandBuffer");
    d(beginCommandBuffer, "vkBeginCommandBuffer");
    d(endCommandBuffer, "vkEndCommandBuffer");
    d(queueSubmit, "vkQueueSubmit");
    d(createSemaphore, "vkCreateSemaphore");
    d(destroySemaphore, "vkDestroySemaphore");
    d(createFence, "vkCreateFence");
    d(destroyFence, "vkDestroyFence");
    d(waitForFences, "vkWaitForFences");
    d(resetFences, "vkResetFences");
    d(createBuffer, "vkCreateBuffer");
    d(destroyBuffer, "vkDestroyBuffer");
    d(getBufferMemoryRequirements, "vkGetBufferMemoryRequirements");
    d(bindBufferMemory, "vkBindBufferMemory");
    d(createImage, "vkCreateImage");
    d(destroyImage, "vkDestroyImage");
    d(getImageMemoryRequirements, "vkGetImageMemoryRequirements");
    d(bindImageMemory, "vkBindImageMemory");
    d(createImageView, "vkCreateImageView");
    d(destroyImageView, "vkDestroyImageView");
    d(createFramebuffer, "vkCreateFramebuffer");
    d(destroyFramebuffer, "vkDestroyFramebuffer");
    d(createRenderPass, "vkCreateRenderPass");
    d(destroyRenderPass, "vkDestroyRenderPass");
    d(createSampler, "vkCreateSampler");
    d(destroySampler, "vkDestroySampler");
    d(createShaderModule, "vkCreateShaderModule");
    d(destroyShaderModule, "vkDestroyShaderModule");
    d(createDescriptorSetLayout, "vkCreateDescriptorSetLayout");
    d(destroyDescriptorSetLayout, "vkDestroyDescriptorSetLayout");
    d(createDescriptorPool, "vkCreateDescriptorPool");
    d(destroyDescriptorPool, "vkDestroyDescriptorPool");
    d(allocateDescriptorSets, "vkAllocateDescriptorSets");
    d(updateDescriptorSets, "vkUpdateDescriptorSets");
    d(createPipelineLayout, "vkCreatePipelineLayout");
    d(destroyPipelineLayout, "vkDestroyPipelineLayout");
    d(createPipelineCache, "vkCreatePipelineCache");
    d(destroyPipelineCache, "vkDestroyPipelineCache");
    d(getPipelineCacheData, "vkGetPipelineCacheData");
    d(createGraphicsPipelines, "vkCreateGraphicsPipelines");
    d(destroyPipeline, "vkDestroyPipeline");
    d(allocateMemory, "vkAllocateMemory");
    d(freeMemory, "vkFreeMemory");
    d(mapMemory, "vkMapMemory");
    d(unmapMemory, "vkUnmapMemory");
    d(cmdPipelineBarrier, "vkCmdPipelineBarrier");
    d(cmdCopyBufferToImage, "vkCmdCopyBufferToImage");
    d(cmdBeginRenderPass, "vkCmdBeginRenderPass");
    d(cmdEndRenderPass, "vkCmdEndRenderPass");
    d(cmdBindPipeline, "vkCmdBindPipeline");
    d(cmdBindDescriptorSets, "vkCmdBindDescriptorSets");
    d(cmdPushConstants, "vkCmdPushConstants");
    d(cmdSetViewport, "vkCmdSetViewport");
    d(cmdSetScissor, "vkCmdSetScissor");
    d(cmdDraw, "vkCmdDraw");
    return createSwapchainKHR && getSwapchainImagesKHR && acquireNextImageKHR &&
           queuePresentKHR && createFence && resetFences && waitForFences &&
           createCommandPool && allocateCommandBuffers && queueSubmit &&
           createRenderPass && createFramebuffer && createGraphicsPipelines &&
           createShaderModule && createSampler && createDescriptorSetLayout &&
           createDescriptorPool && allocateDescriptorSets && updateDescriptorSets &&
           createPipelineLayout && cmdBeginRenderPass && cmdEndRenderPass &&
           cmdBindPipeline && cmdBindDescriptorSets && cmdPushConstants && cmdDraw;
}

bool VkFuncs::supports_device_extension(VkPhysicalDevice phys, const char* ext_name) const {
    if (!enumerateDeviceExtensionProperties) return std::strcmp(ext_name, VK_KHR_SWAPCHAIN_EXTENSION_NAME) == 0;
    uint32_t cnt = 0;
    if (enumerateDeviceExtensionProperties(phys, nullptr, &cnt, nullptr) != VK_SUCCESS || cnt == 0) {
        return false;
    }
    std::vector<VkExtensionProperties> exts(cnt);
    if (enumerateDeviceExtensionProperties(phys, nullptr, &cnt, exts.data()) != VK_SUCCESS) {
        return false;
    }
    for (const auto& e : exts) {
        if (std::strcmp(e.extensionName, ext_name) == 0) return true;
    }
    return false;
}

bool VkFuncs::supports_device_swapchain(VkPhysicalDevice phys) const {
    return supports_device_extension(phys, VK_KHR_SWAPCHAIN_EXTENSION_NAME);
}

} // namespace vk_detail
} // namespace storm

#endif // ANDROID
