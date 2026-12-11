#ifdef ANDROID

#define VK_USE_PLATFORM_ANDROID_KHR 1
#define VK_NO_PROTOTYPES 1
#include <vulkan/vulkan.h>
#include <android/native_window.h>
#include <android/native_window_jni.h>
#include <android/log.h>
#include <android/api-level.h>
#include <dlfcn.h>

#if defined(STORM_HAS_ADRENOTOOLS) && defined(__aarch64__)
#include <adrenotools/driver.h>
#endif

#include "storm_n64_core.h"
#include "storm_postprocess.hpp"
#include "storm_compiler.hpp"
#include "storm_vk_shaders.hpp"
#include "storm_vk_present_spv.h"

#include <algorithm>
#include <array>
#include <cctype>
#include <cmath>
#include <cstdio>
#include <cstdlib>
#include <cstring>
#include <fstream>
#include <mutex>
#include <string>
#include <vector>

#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, "StormVulkan", __VA_ARGS__)
#define LOGW(...) __android_log_print(ANDROID_LOG_WARN, "StormVulkan", __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, "StormVulkan", __VA_ARGS__)

namespace storm {

extern bool librashader_has_preset();
extern bool librashader_apply_vk(VkInstance instance, VkPhysicalDevice phys, VkDevice device, VkQueue queue,
                                 PFN_vkGetInstanceProcAddr vk_entry, VkCommandBuffer cmd,
                                 VkImage src_img, VkFormat src_fmt, uint32_t src_w, uint32_t src_h,
                                 VkImage dst_img, VkFormat dst_fmt, uint32_t dst_w, uint32_t dst_h,
                                 uint32_t frames_in_flight, int rotation_deg);
extern void librashader_reset_vk();

namespace {

using PFN_vk_icdNegotiateLoaderICDInterfaceVersion = VkResult(VKAPI_PTR*)(uint32_t*);

static constexpr uint32_t kFramesInFlight = 2;

static bool contains_ci(const std::string& haystack, const char* needle) {
    if (!needle || !needle[0]) return false;
    const size_t nlen = std::strlen(needle);
    if (haystack.size() < nlen) return false;
    for (size_t i = 0; i + nlen <= haystack.size(); ++i) {
        bool ok = true;
        for (size_t j = 0; j < nlen; ++j) {
            if (std::tolower(static_cast<unsigned char>(haystack[i + j])) !=
                std::tolower(static_cast<unsigned char>(needle[j]))) {
                ok = false;
                break;
            }
        }
        if (ok) return true;
    }
    return false;
}

static void split_dir_and_file(const std::string& full_path, std::string& out_dir, std::string& out_name) {
    const auto slash = full_path.find_last_of('/');
    if (slash == std::string::npos) {
        out_dir.clear();
        out_name = full_path;
    } else {
        out_dir = full_path.substr(0, slash + 1);
        out_name = full_path.substr(slash + 1);
    }
}

static std::string format_vk_version(uint32_t ver) {
    const uint32_t major = (ver >> 22) & 0x7Fu;
    const uint32_t minor = (ver >> 12) & 0x3FFu;
    const uint32_t patch = ver & 0xFFFu;
    char buf[32];
    std::snprintf(buf, sizeof(buf), "%u.%u.%u", major, minor, patch);
    return buf;
}

static float halton_seq(int index, int base) {
    float f = 1.0f;
    float r = 0.0f;
    int i = index;
    while (i > 0) {
        f /= static_cast<float>(base);
        r += f * static_cast<float>(i % base);
        i /= base;
    }
    return r;
}

static bool is_a8b8g8r8_pack32(VkFormat fmt) {
    return fmt == VK_FORMAT_A8B8G8R8_UNORM_PACK32 ||
           fmt == VK_FORMAT_A8B8G8R8_SNORM_PACK32 ||
           fmt == VK_FORMAT_A8B8G8R8_USCALED_PACK32 ||
           fmt == VK_FORMAT_A8B8G8R8_SSCALED_PACK32 ||
           fmt == VK_FORMAT_A8B8G8R8_UINT_PACK32 ||
           fmt == VK_FORMAT_A8B8G8R8_SINT_PACK32 ||
           fmt == VK_FORMAT_A8B8G8R8_SRGB_PACK32;
}

static bool is_srgb_swapchain_format(VkFormat fmt) {
    return fmt == VK_FORMAT_R8G8B8A8_SRGB ||
           fmt == VK_FORMAT_B8G8R8A8_SRGB ||
           fmt == VK_FORMAT_A8B8G8R8_SRGB_PACK32;
}

static int rank_surface_format(VkFormat fmt) {
    switch (fmt) {
        case VK_FORMAT_R8G8B8A8_UNORM: return 0;
        case VK_FORMAT_B8G8R8A8_UNORM: return 1;
        case VK_FORMAT_R5G6B5_UNORM_PACK16: return 2;
        case VK_FORMAT_R8G8B8A8_SRGB: return 5;
        case VK_FORMAT_B8G8R8A8_SRGB: return 6;
        default: return is_a8b8g8r8_pack32(fmt) ? 100 : 10;
    }
}

static std::mutex g_cache_dir_mu;
static std::string g_cache_dir;

struct PushConstantsData {
    float v0[4];
    float v1[4];
    float v2[4];
    float v3[4];
};

struct PresentPushConstants {
    float src_w;
    float src_h;
    float vp_w;
    float vp_h;
    float display_mode;
    float ghosting;
    float cc_strength;
    float is_grayscale;
    float integer_scaling;
    float is_srgb_swapchain;
    float pad0;
    float pad1;
};

struct VkFuncs {
    void* lib = nullptr;
    bool using_custom_driver = false;
    bool using_direct_icd = false;

    PFN_vkGetInstanceProcAddr getInstanceProcAddr = nullptr;
    PFN_vkGetDeviceProcAddr getDeviceProcAddr = nullptr;
    PFN_vkEnumerateInstanceExtensionProperties enumerateInstanceExtensionProperties = nullptr;
    PFN_vkCreateInstance createInstance = nullptr;
    PFN_vkDestroyInstance destroyInstance = nullptr;
    PFN_vkEnumeratePhysicalDevices enumeratePhysicalDevices = nullptr;
    PFN_vkEnumerateDeviceExtensionProperties enumerateDeviceExtensionProperties = nullptr;
    PFN_vkGetPhysicalDeviceProperties getPhysicalDeviceProperties = nullptr;
    PFN_vkGetPhysicalDeviceMemoryProperties getPhysicalDeviceMemoryProperties = nullptr;
    PFN_vkGetPhysicalDeviceQueueFamilyProperties getPhysicalDeviceQueueFamilyProperties = nullptr;
    PFN_vkCreateDevice createDevice = nullptr;
    PFN_vkDestroyDevice destroyDevice = nullptr;
    PFN_vkGetDeviceQueue getDeviceQueue = nullptr;
    PFN_vkDeviceWaitIdle deviceWaitIdle = nullptr;
    PFN_vkCreateAndroidSurfaceKHR createAndroidSurfaceKHR = nullptr;
    PFN_vkDestroySurfaceKHR destroySurfaceKHR = nullptr;
    PFN_vkGetPhysicalDeviceSurfaceSupportKHR getPhysicalDeviceSurfaceSupportKHR = nullptr;
    PFN_vkGetPhysicalDeviceSurfaceCapabilitiesKHR getPhysicalDeviceSurfaceCapabilitiesKHR = nullptr;
    PFN_vkGetPhysicalDeviceSurfaceFormatsKHR getPhysicalDeviceSurfaceFormatsKHR = nullptr;
    PFN_vkGetPhysicalDeviceSurfacePresentModesKHR getPhysicalDeviceSurfacePresentModesKHR = nullptr;
    PFN_vkCreateSwapchainKHR createSwapchainKHR = nullptr;
    PFN_vkDestroySwapchainKHR destroySwapchainKHR = nullptr;
    PFN_vkGetSwapchainImagesKHR getSwapchainImagesKHR = nullptr;
    PFN_vkAcquireNextImageKHR acquireNextImageKHR = nullptr;
    PFN_vkQueuePresentKHR queuePresentKHR = nullptr;
    PFN_vkCreateCommandPool createCommandPool = nullptr;
    PFN_vkDestroyCommandPool destroyCommandPool = nullptr;
    PFN_vkAllocateCommandBuffers allocateCommandBuffers = nullptr;
    PFN_vkResetCommandBuffer resetCommandBuffer = nullptr;
    PFN_vkBeginCommandBuffer beginCommandBuffer = nullptr;
    PFN_vkEndCommandBuffer endCommandBuffer = nullptr;
    PFN_vkQueueSubmit queueSubmit = nullptr;
    PFN_vkCreateSemaphore createSemaphore = nullptr;
    PFN_vkDestroySemaphore destroySemaphore = nullptr;
    PFN_vkCreateFence createFence = nullptr;
    PFN_vkDestroyFence destroyFence = nullptr;
    PFN_vkWaitForFences waitForFences = nullptr;
    PFN_vkResetFences resetFences = nullptr;
    PFN_vkCreateBuffer createBuffer = nullptr;
    PFN_vkDestroyBuffer destroyBuffer = nullptr;
    PFN_vkGetBufferMemoryRequirements getBufferMemoryRequirements = nullptr;
    PFN_vkBindBufferMemory bindBufferMemory = nullptr;
    PFN_vkCreateImage createImage = nullptr;
    PFN_vkDestroyImage destroyImage = nullptr;
    PFN_vkGetImageMemoryRequirements getImageMemoryRequirements = nullptr;
    PFN_vkBindImageMemory bindImageMemory = nullptr;
    PFN_vkCreateImageView createImageView = nullptr;
    PFN_vkDestroyImageView destroyImageView = nullptr;
    PFN_vkCreateFramebuffer createFramebuffer = nullptr;
    PFN_vkDestroyFramebuffer destroyFramebuffer = nullptr;
    PFN_vkCreateRenderPass createRenderPass = nullptr;
    PFN_vkDestroyRenderPass destroyRenderPass = nullptr;
    PFN_vkCreateSampler createSampler = nullptr;
    PFN_vkDestroySampler destroySampler = nullptr;
    PFN_vkCreateShaderModule createShaderModule = nullptr;
    PFN_vkDestroyShaderModule destroyShaderModule = nullptr;
    PFN_vkCreateDescriptorSetLayout createDescriptorSetLayout = nullptr;
    PFN_vkDestroyDescriptorSetLayout destroyDescriptorSetLayout = nullptr;
    PFN_vkCreateDescriptorPool createDescriptorPool = nullptr;
    PFN_vkDestroyDescriptorPool destroyDescriptorPool = nullptr;
    PFN_vkAllocateDescriptorSets allocateDescriptorSets = nullptr;
    PFN_vkUpdateDescriptorSets updateDescriptorSets = nullptr;
    PFN_vkCreatePipelineLayout createPipelineLayout = nullptr;
    PFN_vkDestroyPipelineLayout destroyPipelineLayout = nullptr;
    PFN_vkCreatePipelineCache createPipelineCache = nullptr;
    PFN_vkDestroyPipelineCache destroyPipelineCache = nullptr;
    PFN_vkGetPipelineCacheData getPipelineCacheData = nullptr;
    PFN_vkCreateGraphicsPipelines createGraphicsPipelines = nullptr;
    PFN_vkDestroyPipeline destroyPipeline = nullptr;
    PFN_vkAllocateMemory allocateMemory = nullptr;
    PFN_vkFreeMemory freeMemory = nullptr;
    PFN_vkMapMemory mapMemory = nullptr;
    PFN_vkUnmapMemory unmapMemory = nullptr;
    PFN_vkCmdPipelineBarrier cmdPipelineBarrier = nullptr;
    PFN_vkCmdCopyBufferToImage cmdCopyBufferToImage = nullptr;
    PFN_vkCmdBeginRenderPass cmdBeginRenderPass = nullptr;
    PFN_vkCmdEndRenderPass cmdEndRenderPass = nullptr;
    PFN_vkCmdBindPipeline cmdBindPipeline = nullptr;
    PFN_vkCmdBindDescriptorSets cmdBindDescriptorSets = nullptr;
    PFN_vkCmdPushConstants cmdPushConstants = nullptr;
    PFN_vkCmdSetViewport cmdSetViewport = nullptr;
    PFN_vkCmdSetScissor cmdSetScissor = nullptr;
    PFN_vkCmdDraw cmdDraw = nullptr;

    // Tier 1: Direct ICD dlopen (PanVK / MaliSX2 / Mesa / Turnip with vk_icdGetInstanceProcAddr)
    static void* try_open_direct_icd(const std::string& driver_path, PFN_vkGetInstanceProcAddr& out_get) {
        out_get = nullptr;
        if (driver_path.empty()) return nullptr;
        void* h = dlopen(driver_path.c_str(), RTLD_NOW | RTLD_LOCAL);
        if (!h) {
            LOGW("Direct ICD dlopen failed for %s: %s", driver_path.c_str(), dlerror() ? dlerror() : "unknown");
            return nullptr;
        }

        auto get = reinterpret_cast<PFN_vkGetInstanceProcAddr>(dlsym(h, "vk_icdGetInstanceProcAddr"));
        if (!get) {
            dlclose(h);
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
                LOGW("Direct ICD interface version rejected (%u, res=%d)", iface_ver, static_cast<int>(nres));
                dlclose(h);
                return nullptr;
            }
        }

        auto enum_exts = reinterpret_cast<PFN_vkEnumerateInstanceExtensionProperties>(
            get(VK_NULL_HANDLE, "vkEnumerateInstanceExtensionProperties"));
        uint32_t ext_cnt = 0;
        if (!get(VK_NULL_HANDLE, "vkCreateInstance") || !enum_exts ||
            enum_exts(nullptr, &ext_cnt, nullptr) != VK_SUCCESS || ext_cnt == 0) {
            dlclose(h);
            return nullptr;
        }

        std::vector<VkExtensionProperties> exts(ext_cnt);
        if (enum_exts(nullptr, &ext_cnt, exts.data()) != VK_SUCCESS) {
            dlclose(h);
            return nullptr;
        }
        auto has_ext = [&](const char* name) {
            for (uint32_t i = 0; i < ext_cnt; ++i) {
                if (std::strcmp(exts[i].extensionName, name) == 0) return true;
            }
            return false;
        };
        if (!has_ext(VK_KHR_SURFACE_EXTENSION_NAME) || !has_ext(VK_KHR_ANDROID_SURFACE_EXTENSION_NAME)) {
            LOGW("Direct ICD missing required surface extensions on %s", driver_path.c_str());
            dlclose(h);
            return nullptr;
        }

        out_get = get;
        return h;
    }

    // 3-Tier ICD Loader matching STORM DS:
    //   PanVK/Panfrost/MaliSX2 environment variables when driver path/name matches
    //   Tier 1: Direct ICD via dlopen -> vk_icdGetInstanceProcAddr -> vk_icdNegotiateLoaderICDInterfaceVersion >= 4
    //   Tier 2: libadrenotools adrenotools_open_libvulkan (arm64-v8a custom driver hook)
    //   Tier 3: System libvulkan.so fallback (NEVER raw dlopen(custom_driver_path)!)
    bool load_library(const std::string& custom_driver_path,
                      const std::string& native_lib_dir,
                      const std::string& tmp_dir) {
        if (lib) {
            dlclose(lib);
            lib = nullptr;
        }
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
            }

            // Tier 1: Direct ICD
            PFN_vkGetInstanceProcAddr icd_get = nullptr;
            lib = try_open_direct_icd(custom_driver_path, icd_get);
            if (lib && icd_get) {
                getInstanceProcAddr = icd_get;
                using_custom_driver = true;
                using_direct_icd = true;
                LOGI("Loaded custom Vulkan driver via Tier-1 Direct ICD: %s", custom_driver_path.c_str());
            }

#if defined(STORM_HAS_ADRENOTOOLS) && defined(__aarch64__)
            // Tier 2: adrenotools_open_libvulkan
            if (!lib && !native_lib_dir.empty()) {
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
                        LOGI("Loaded custom Vulkan driver via Tier-2 libadrenotools: %s", drv_name.c_str());
                    }
                }
            }
#else
            (void)native_lib_dir;
            (void)tmp_dir;
#endif
        }

        // Tier 3: System libvulkan.so
        if (!lib) {
            if (!custom_driver_path.empty()) {
                LOGW("Custom Vulkan driver (%s) failed Tier-1/Tier-2, falling back to system libvulkan.so",
                     custom_driver_path.c_str());
            }
            lib = dlopen("libvulkan.so", RTLD_NOW | RTLD_LOCAL);
        }
        if (!lib) {
            LOGE("Failed to dlopen libvulkan.so");
            return false;
        }

        if (!getInstanceProcAddr) {
            getInstanceProcAddr = reinterpret_cast<PFN_vkGetInstanceProcAddr>(dlsym(lib, "vkGetInstanceProcAddr"));
            if (!getInstanceProcAddr) {
                getInstanceProcAddr = reinterpret_cast<PFN_vkGetInstanceProcAddr>(dlsym(lib, "vk_icdGetInstanceProcAddr"));
            }
        }
        if (!getInstanceProcAddr) {
            dlclose(lib);
            lib = nullptr;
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
            dlclose(lib);
            lib = nullptr;
            getInstanceProcAddr = nullptr;
            return false;
        }
        return true;
    }

    bool check_required_instance_extensions() const {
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

    uint32_t query_instance_version() const {
        if (!getInstanceProcAddr) return VK_API_VERSION_1_0;
        auto fn = reinterpret_cast<PFN_vkEnumerateInstanceVersion>(
            getInstanceProcAddr(VK_NULL_HANDLE, "vkEnumerateInstanceVersion"));
        uint32_t ver = VK_API_VERSION_1_0;
        if (fn && fn(&ver) == VK_SUCCESS && ver >= VK_API_VERSION_1_0) {
            return ver;
        }
        return VK_API_VERSION_1_0;
    }

    bool load_instance(VkInstance inst) {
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

    // Critical for MaliSX2 / PanVK / direct ICDs: resolve all device-level entry points via vkGetDeviceProcAddr
    bool load_device(VkDevice device) {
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

    bool supports_device_extension(VkPhysicalDevice phys, const char* ext_name) const {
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
            if (std::strcmp(e.extensionName, ext_name) == 0) {
                return true;
            }
        }
        return false;
    }

    bool supports_device_swapchain(VkPhysicalDevice phys) const {
        return supports_device_extension(phys, VK_KHR_SWAPCHAIN_EXTENSION_NAME);
    }

private:
    PFN_vkVoidFunction vkGetDeviceProcAddr_dispatch(VkDevice device, const char* name) const {
        return getDeviceProcAddr ? getDeviceProcAddr(device, name) : nullptr;
    }
};

struct FrameSlot {
    VkCommandBuffer cmd = VK_NULL_HANDLE;
    VkFence in_flight = VK_NULL_HANDLE;
    VkSemaphore img_avail = VK_NULL_HANDLE;
    VkBuffer staging_buf = VK_NULL_HANDLE;
    VkDeviceMemory staging_mem = VK_NULL_HANDLE;
    void* mapped_ptr = nullptr;
    VkDeviceSize staging_bytes = 0;
};

struct OffscreenTarget {
    VkImage img = VK_NULL_HANDLE;
    VkDeviceMemory mem = VK_NULL_HANDLE;
    VkImageView view = VK_NULL_HANDLE;
    VkFramebuffer fb = VK_NULL_HANDLE;
    VkImageLayout layout = VK_IMAGE_LAYOUT_UNDEFINED;
    uint32_t w = 0;
    uint32_t h = 0;
};

class VulkanRenderer {
public:
    bool probe_info(std::string& out_device_name,
                    std::string& out_device_api_ver,
                    std::string& out_instance_api_ver,
                    const std::string& custom_driver_path = "",
                    const std::string& native_lib_dir = "",
                    const std::string& tmp_dir = "") {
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
            if (tmp.lib) dlclose(tmp.lib);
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
            if (tmp.lib) dlclose(tmp.lib);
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
        if (tmp.lib) dlclose(tmp.lib);
        if (ok) {
            probed_once_ = true;
            probe_ok_ = true;
            probed_driver_path_ = custom_driver_path;
        }
        return ok;
    }

    bool init(ANativeWindow* window,
              const std::string& custom_driver_path,
              const std::string& native_lib_dir,
              const std::string& tmp_dir) {
        std::lock_guard<std::mutex> lock(mu_);
        destroy_locked();
        if (!window) return false;
        if (ANativeWindow_getWidth(window) <= 0 || ANativeWindow_getHeight(window) <= 0) {
            LOGW("vk_init deferred/rejected: ANativeWindow has 0x0 dimensions");
            return false;
        }
        window_ = window;
        ANativeWindow_acquire(window_);

        if (!vk_.load_library(custom_driver_path, native_lib_dir, tmp_dir)) {
            destroy_locked();
            return false;
        }
        if (!vk_.check_required_instance_extensions()) {
            LOGE("Vulkan instance missing VK_KHR_surface or VK_KHR_android_surface");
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
            LOGE("vkCreateInstance failed: %d", static_cast<int>(cres));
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
            LOGE("vkCreateAndroidSurfaceKHR failed");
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

        // Iterate ALL physical devices and retry next GPU if vkCreateDevice or load_device fails
        for (VkPhysicalDevice candidate : devs) {
            if (!vk_.supports_device_swapchain(candidate)) {
                continue;
            }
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
                LOGW("vkCreateDevice failed on candidate GPU, trying next physical device");
                continue;
            }
            if (!vk_.load_device(cand_dev)) {
                LOGW("vk_.load_device failed on candidate GPU, destroying device and retrying");
                if (vk_.destroyDevice) vk_.destroyDevice(cand_dev, nullptr);
                continue;
            }

            phys_ = candidate;
            queue_family_ = cand_qf;
            device_ = cand_dev;
            break;
        }

        if (device_ == VK_NULL_HANDLE || phys_ == VK_NULL_HANDLE || queue_family_ == UINT32_MAX) {
            LOGE("No usable Vulkan physical device succeeded");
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
            LOGE("Failed to initialize Vulkan samplers and descriptor sets");
            destroy_locked();
            return false;
        }

        if (!recreate_swapchain_locked()) {
            LOGE("Failed to create initial Vulkan swapchain and present render pass");
            destroy_locked();
            return false;
        }

        init_gpu_postprocess_locked();

        probed_once_ = true;
        probe_ok_ = true;
        probed_driver_path_ = custom_driver_path;
        ready_ = true;
        LOGI("Vulkan %s (instance %s, custom=%d, icd=%d, gpu_post=%d) initialized on %s (%ux%u, fmt=%d)",
             device_api_ver_.c_str(), instance_api_ver_.c_str(),
             vk_.using_custom_driver ? 1 : 0, vk_.using_direct_icd ? 1 : 0,
             gpu_post_ready_ ? 1 : 0,
             device_name_.c_str(), swap_extent_.width, swap_extent_.height,
             static_cast<int>(swap_format_));
        return true;
    }

    void resize(int w, int h) {
        std::lock_guard<std::mutex> lock(mu_);
        if (!ready_ || w <= 0 || h <= 0) return;
        if (surface_w_ != w || surface_h_ != h || swap_extent_.width != static_cast<uint32_t>(w) || swap_extent_.height != static_cast<uint32_t>(h)) {
            surface_w_ = w;
            surface_h_ = h;
            need_recreate_ = true;
        }
    }

    bool render(const uint32_t* rgba, int w, int h,
                int vp_x, int vp_y, int vp_w, int vp_h,
                int display_mode, int rotation_deg,
                float ghosting = 0.0f, float cc_strength = 0.0f,
                bool is_grayscale = false, bool integer_scaling = false) {
        std::lock_guard<std::mutex> lock(mu_);
        if (!ready_ || !rgba || w <= 0 || h <= 0 || vp_w <= 0 || vp_h <= 0) return false;

        if (need_recreate_) {
            if (window_ && (ANativeWindow_getWidth(window_) <= 0 || ANativeWindow_getHeight(window_) <= 0)) {
                return true;
            }
            if (!recreate_swapchain_locked()) {
                return false;
            }
            need_recreate_ = false;
        }

        const int sw = static_cast<int>(swap_extent_.width);
        const int sh = static_cast<int>(swap_extent_.height);
        if (sw <= 0 || sh <= 0 || vp_w <= 0 || vp_h <= 0 || swapchain_ == VK_NULL_HANDLE ||
            present_rp_ == VK_NULL_HANDLE || present_pipe_ == VK_NULL_HANDLE) {
            return false;
        }

        FrameSlot& slot = frames_[frame_idx_];
        VkResult wf = vk_.waitForFences(device_, 1, &slot.in_flight, VK_TRUE, 50000000ULL);
        if (wf == VK_TIMEOUT) {
            return true;
        }
        if (wf == VK_ERROR_DEVICE_LOST) {
            ready_ = false;
            return false;
        }
        if (wf != VK_SUCCESS) {
            need_recreate_ = true;
            return false;
        }

        const PostProcessParams post = get_post_process_params();
        const bool fg_midpoint = post.frame_gen_enabled &&
                                 post.frame_gen_alpha > 0.01f &&
                                 post.frame_gen_alpha < 0.99f;

        const uint64_t cur_seq = pp_get_frame_seq();
        const size_t raw_count = static_cast<size_t>(w) * static_cast<size_t>(h);
        const size_t frame_bytes = raw_count * 4;

        // Ensure raw GPU textures + per-frame staging buffer
        if (!ensure_raw_images_locked(static_cast<uint32_t>(w), static_cast<uint32_t>(h))) return false;
        if (!ensure_staging_locked(slot, frame_bytes)) return false;

        // Advance active raw slot only when a new emulation frame was produced
        const bool size_changed = (cached_w_ != w || cached_h_ != h || raw_mirror_[0].size() != raw_count);
        bool upload_needed = size_changed || (last_uploaded_seq_ != cur_seq) || !raw_valid_[cur_raw_];
        if (size_changed) {
            raw_mirror_[0].assign(rgba, rgba + raw_count);
            raw_mirror_[1].assign(rgba, rgba + raw_count);
            cached_w_ = w;
            cached_h_ = h;
            cur_raw_ = 0;
            raw_valid_[0] = false;
            raw_valid_[1] = false;
            fsr3_history_valid_ = false;
            fsr3_frame_idx_ = 0;
            last_uploaded_seq_ = cur_seq;
            upload_needed = true;
        } else if (last_uploaded_seq_ != cur_seq) {
            cur_raw_ ^= 1;
            last_uploaded_seq_ = cur_seq;
            upload_needed = true;
        }

        int dirty_min_y = 0;
        int dirty_max_y = h - 1;
        bool full_upload = !raw_valid_[cur_raw_];
        if (upload_needed) {
            if (!full_upload) {
                // Dirty-row tracking via StormCompiler::diff_segment_64
                const bool use_simd = post.storm_compiler_enabled;
                const uint8_t* new_bytes = reinterpret_cast<const uint8_t*>(rgba);
                const uint8_t* old_bytes = reinterpret_cast<const uint8_t*>(raw_mirror_[cur_raw_].data());
                const size_t row_bytes = static_cast<size_t>(w) * 4;
                dirty_min_y = h;
                dirty_max_y = -1;
                for (int y = 0; y < h; ++y) {
                    const uint8_t* nr = new_bytes + static_cast<size_t>(y) * row_bytes;
                    const uint8_t* orow = old_bytes + static_cast<size_t>(y) * row_bytes;
                    bool row_dirty = false;
                    size_t off = 0;
                    for (; off + 64 <= row_bytes; off += 64) {
                        if (StormCompiler::diff_segment_64(nr + off, orow + off, use_simd) != 0) {
                            row_dirty = true;
                            break;
                        }
                    }
                    if (!row_dirty && off < row_bytes) {
                        if (std::memcmp(nr + off, orow + off, row_bytes - off) != 0) {
                            row_dirty = true;
                        }
                    }
                    if (row_dirty) {
                        if (y < dirty_min_y) dirty_min_y = y;
                        dirty_max_y = y;
                    }
                }
                if (dirty_max_y < dirty_min_y) {
                    upload_needed = false;
                }
            }

            if (upload_needed) {
                if (full_upload) {
                    dirty_min_y = 0;
                    dirty_max_y = h - 1;
                }
                const size_t row_bytes = static_cast<size_t>(w) * 4;
                const size_t copy_offset = static_cast<size_t>(dirty_min_y) * row_bytes;
                const size_t copy_bytes = static_cast<size_t>(dirty_max_y - dirty_min_y + 1) * row_bytes;
                std::memcpy(reinterpret_cast<uint8_t*>(raw_mirror_[cur_raw_].data()) + copy_offset,
                            reinterpret_cast<const uint8_t*>(rgba) + copy_offset, copy_bytes);
                if (slot.mapped_ptr) {
                    std::memcpy(slot.mapped_ptr,
                                reinterpret_cast<const uint8_t*>(rgba) + copy_offset, copy_bytes);
                }
            }
        }

        // Clamp viewport inside swapchain extent
        const int dx0 = std::clamp(vp_x, 0, sw - 1);
        const int dx1 = std::clamp(vp_x + vp_w, dx0 + 1, sw);
        const int dy0 = std::clamp(vp_y, 0, sh - 1);
        const int dy1 = std::clamp(vp_y + vp_h, dy0 + 1, sh);
        const uint32_t dst_w = static_cast<uint32_t>(dx1 - dx0);
        const uint32_t dst_h = static_cast<uint32_t>(dy1 - dy0);

        const int prev_raw = cur_raw_ ^ 1;
        const bool can_gpu_post = gpu_post_ready_ && ds_pool_ != VK_NULL_HANDLE;
        const bool want_fg = can_gpu_post && fg_midpoint && fg_pipe_ != VK_NULL_HANDLE &&
                             ensure_offscreen_locked(fg_target_, static_cast<uint32_t>(w), static_cast<uint32_t>(h));

        int raw_fsr = post.fsr_mode;
        if (raw_fsr == 0) {
            if (display_mode == 7) raw_fsr = 1;
            else if (display_mode == 8) raw_fsr = 2;
        }
        const int eff_fsr = (!librashader_has_preset() && can_gpu_post && (raw_fsr == 1 || raw_fsr == 2))
            ? raw_fsr : 0;

        uint32_t fsr_st_w = static_cast<uint32_t>(w);
        uint32_t fsr_st_h = static_cast<uint32_t>(h);
        bool run_fsr_gpu = false;
        if (eff_fsr != 0 && rcas_pipe_ != VK_NULL_HANDLE) {
            const float q_scale = fsr_quality_scale(post.fsr_quality);
            const uint32_t max_w = std::max(static_cast<uint32_t>(w), dst_w);
            const uint32_t max_h = std::max(static_cast<uint32_t>(h), dst_h);
            const uint32_t min_w = std::min(static_cast<uint32_t>(w), dst_w);
            const uint32_t min_h = std::min(static_cast<uint32_t>(h), dst_h);
            const uint32_t desired_w = static_cast<uint32_t>(std::lround(static_cast<float>(dst_w) * q_scale));
            const uint32_t desired_h = static_cast<uint32_t>(std::lround(static_cast<float>(dst_h) * q_scale));
            fsr_st_w = std::max(1u, std::clamp(desired_w, min_w, max_w));
            fsr_st_h = std::max(1u, std::clamp(desired_h, min_h, max_h));
            const bool need_hist = (eff_fsr == 2);
            const bool stage_pipe_ok = (eff_fsr == 1) ? (easu_pipe_ != VK_NULL_HANDLE) : (temporal_pipe_ != VK_NULL_HANDLE);
            if (stage_pipe_ok && ensure_fsr_targets_locked(fsr_st_w, fsr_st_h, need_hist)) {
                run_fsr_gpu = true;
            }
        }

        const bool want_librashader = !run_fsr_gpu && librashader_has_preset() &&
                                      ensure_offscreen_locked(shader_out_target_, dst_w, dst_h);

        uint32_t d3_in_w = static_cast<uint32_t>(w);
        uint32_t d3_in_h = static_cast<uint32_t>(h);
        if (run_fsr_gpu) { d3_in_w = fsr_st_w; d3_in_h = fsr_st_h; }
        else if (want_librashader) { d3_in_w = dst_w; d3_in_h = dst_h; }

        const uint32_t d3_out_w = (post.depth_3d_mode == 3 && d3_in_w < 384u) ? (d3_in_w * 2u) : d3_in_w;
        const uint32_t d3_out_h = d3_in_h;
        const bool want_depth3d = can_gpu_post && (post.depth_3d_mode != 0) && depth3d_pipe_ != VK_NULL_HANDLE &&
                                  ensure_offscreen_locked(depth_target_, d3_out_w, d3_out_h);

        uint32_t img_idx = 0;
        VkResult acq = vk_.acquireNextImageKHR(device_, swapchain_, 50000000ULL, slot.img_avail, VK_NULL_HANDLE, &img_idx);
        if (acq == VK_TIMEOUT) {
            return true;
        }
        if (acq == VK_ERROR_OUT_OF_DATE_KHR) {
            need_recreate_ = true;
            return true;
        }
        if (acq == VK_ERROR_SURFACE_LOST_KHR || acq == VK_ERROR_DEVICE_LOST) {
            ready_ = false;
            return false;
        }
        if (acq != VK_SUCCESS && acq != VK_SUBOPTIMAL_KHR) {
            return false;
        }
        if (img_idx >= swap_images_.size() || img_idx >= swap_framebuffers_.size() || img_idx >= render_done_sems_.size()) {
            need_recreate_ = true;
            return true;
        }
        const bool acq_suboptimal = (acq == VK_SUBOPTIMAL_KHR);

        vk_.resetCommandBuffer(slot.cmd, 0);
        VkCommandBufferBeginInfo bi{
            VK_STRUCTURE_TYPE_COMMAND_BUFFER_BEGIN_INFO, nullptr, VK_COMMAND_BUFFER_USAGE_ONE_TIME_SUBMIT_BIT, nullptr
        };
        vk_.beginCommandBuffer(slot.cmd, &bi);

        if (upload_needed) {
            const uint32_t dirty_h = static_cast<uint32_t>(dirty_max_y - dirty_min_y + 1);
            transition_image(slot.cmd, raw_targets_[cur_raw_].img,
                             full_upload ? VK_IMAGE_LAYOUT_UNDEFINED : raw_targets_[cur_raw_].layout,
                             VK_IMAGE_LAYOUT_TRANSFER_DST_OPTIMAL,
                             VK_ACCESS_SHADER_READ_BIT | VK_ACCESS_TRANSFER_READ_BIT,
                             VK_ACCESS_TRANSFER_WRITE_BIT,
                             VK_PIPELINE_STAGE_FRAGMENT_SHADER_BIT | VK_PIPELINE_STAGE_TRANSFER_BIT,
                             VK_PIPELINE_STAGE_TRANSFER_BIT);
            VkBufferImageCopy region{};
            region.bufferOffset = 0;
            region.imageSubresource = { VK_IMAGE_ASPECT_COLOR_BIT, 0, 0, 1 };
            region.imageOffset = { 0, dirty_min_y, 0 };
            region.imageExtent = { static_cast<uint32_t>(w), dirty_h, 1 };
            vk_.cmdCopyBufferToImage(slot.cmd, slot.staging_buf, raw_targets_[cur_raw_].img,
                                     VK_IMAGE_LAYOUT_TRANSFER_DST_OPTIMAL, 1, &region);
            raw_targets_[cur_raw_].layout = VK_IMAGE_LAYOUT_TRANSFER_DST_OPTIMAL;
            raw_valid_[cur_raw_] = true;

            // Bootstrap previous frame slot on very first upload
            if (!raw_valid_[prev_raw]) {
                transition_image(slot.cmd, raw_targets_[prev_raw].img,
                                 VK_IMAGE_LAYOUT_UNDEFINED, VK_IMAGE_LAYOUT_TRANSFER_DST_OPTIMAL,
                                 0, VK_ACCESS_TRANSFER_WRITE_BIT,
                                 VK_PIPELINE_STAGE_TOP_OF_PIPE_BIT, VK_PIPELINE_STAGE_TRANSFER_BIT);
                vk_.cmdCopyBufferToImage(slot.cmd, slot.staging_buf, raw_targets_[prev_raw].img,
                                         VK_IMAGE_LAYOUT_TRANSFER_DST_OPTIMAL, 1, &region);
                transition_image(slot.cmd, raw_targets_[prev_raw].img,
                                 VK_IMAGE_LAYOUT_TRANSFER_DST_OPTIMAL, VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL,
                                 VK_ACCESS_TRANSFER_WRITE_BIT, VK_ACCESS_SHADER_READ_BIT,
                                 VK_PIPELINE_STAGE_TRANSFER_BIT, VK_PIPELINE_STAGE_FRAGMENT_SHADER_BIT);
                raw_targets_[prev_raw].layout = VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL;
                raw_valid_[prev_raw] = true;
            }
        }

        // Ensure offscreen target is in expected layout
        auto ensure_layout = [&](OffscreenTarget& t, VkImageLayout target_layout,
                                 VkAccessFlags dst_acc, VkPipelineStageFlags dst_stage) {
            if (t.layout == target_layout) return;
            transition_image(slot.cmd, t.img,
                             t.layout == VK_IMAGE_LAYOUT_UNDEFINED ? VK_IMAGE_LAYOUT_UNDEFINED : t.layout,
                             target_layout,
                             VK_ACCESS_TRANSFER_WRITE_BIT | VK_ACCESS_COLOR_ATTACHMENT_WRITE_BIT | VK_ACCESS_SHADER_READ_BIT,
                             dst_acc,
                             VK_PIPELINE_STAGE_TRANSFER_BIT | VK_PIPELINE_STAGE_COLOR_ATTACHMENT_OUTPUT_BIT | VK_PIPELINE_STAGE_FRAGMENT_SHADER_BIT,
                             dst_stage);
            t.layout = target_layout;
        };

        OffscreenTarget* active_src = &raw_targets_[cur_raw_];

        // 1. Optional GPU Frame Generation midpoint pass
        if (want_fg) {
            ensure_layout(raw_targets_[prev_raw], VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL,
                          VK_ACCESS_SHADER_READ_BIT, VK_PIPELINE_STAGE_FRAGMENT_SHADER_BIT);
            ensure_layout(raw_targets_[cur_raw_], VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL,
                          VK_ACCESS_SHADER_READ_BIT, VK_PIPELINE_STAGE_FRAGMENT_SHADER_BIT);
            PushConstantsData pc{};
            pc.v0[0] = 1.0f / static_cast<float>(w);
            pc.v0[1] = 1.0f / static_cast<float>(h);
            pc.v0[2] = post.frame_gen_alpha;
            record_fullscreen_pass(slot.cmd, fg_pipe_, fg_target_,
                                   raw_targets_[prev_raw].view, raw_targets_[cur_raw_].view, raw_targets_[cur_raw_].view,
                                   false, pc, 0);
            fg_target_.layout = VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL;
            active_src = &fg_target_;
        }

        OffscreenTarget* final_img = active_src;
        uint32_t final_w = active_src->w;
        uint32_t final_h = active_src->h;
        bool force_linear_present = false;

        // 2. Librashader .slangp OR GPU FSR1/FSR3
        bool shaded = false;
        if (want_librashader) {
            ensure_layout(*active_src, VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL,
                          VK_ACCESS_SHADER_READ_BIT, VK_PIPELINE_STAGE_FRAGMENT_SHADER_BIT);
            transition_image(slot.cmd, shader_out_target_.img, VK_IMAGE_LAYOUT_UNDEFINED,
                             VK_IMAGE_LAYOUT_COLOR_ATTACHMENT_OPTIMAL,
                             0, VK_ACCESS_COLOR_ATTACHMENT_WRITE_BIT,
                             VK_PIPELINE_STAGE_TOP_OF_PIPE_BIT, VK_PIPELINE_STAGE_COLOR_ATTACHMENT_OUTPUT_BIT);
            shaded = librashader_apply_vk(
                instance_, phys_, device_, queue_, vk_.getInstanceProcAddr, slot.cmd,
                active_src->img, VK_FORMAT_R8G8B8A8_UNORM, active_src->w, active_src->h,
                shader_out_target_.img, VK_FORMAT_R8G8B8A8_UNORM, dst_w, dst_h,
                static_cast<uint32_t>(swap_images_.size()), rotation_deg);
            if (shaded) {
                shader_out_target_.layout = VK_IMAGE_LAYOUT_COLOR_ATTACHMENT_OPTIMAL;
                final_img = &shader_out_target_;
                final_w = dst_w;
                final_h = dst_h;
                force_linear_present = true;
            }
        } else if (run_fsr_gpu) {
            ensure_layout(*active_src, VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL,
                          VK_ACCESS_SHADER_READ_BIT, VK_PIPELINE_STAGE_FRAGMENT_SHADER_BIT);
            ensure_layout(raw_targets_[prev_raw], VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL,
                          VK_ACCESS_SHADER_READ_BIT, VK_PIPELINE_STAGE_FRAGMENT_SHADER_BIT);

            const float sharp = std::clamp(post.rcas_sharpness + fsr_quality_sharpness_bias(post.fsr_quality), 0.0f, 1.0f);
            if (eff_fsr == 1) {
                PushConstantsData epc{};
                epc.v0[0] = static_cast<float>(w);
                epc.v0[1] = static_cast<float>(h);
                epc.v0[2] = 1.0f / static_cast<float>(w);
                epc.v0[3] = 1.0f / static_cast<float>(h);
                epc.v1[0] = 0.0f;
                record_fullscreen_pass(slot.cmd, easu_pipe_, fsr_stage1_target_,
                                       active_src->view, raw_targets_[prev_raw].view, raw_targets_[prev_raw].view,
                                       false, epc, 1);
                fsr_stage1_target_.layout = VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL;
            } else {
                ensure_layout(fsr_history_target_, VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL,
                              VK_ACCESS_SHADER_READ_BIT, VK_PIPELINE_STAGE_FRAGMENT_SHADER_BIT);
                const float jx = (halton_seq((fsr3_frame_idx_ & 15) + 1, 2) - 0.5f) * 0.5f;
                const float jy = (halton_seq((fsr3_frame_idx_ & 15) + 1, 3) - 0.5f) * 0.5f;
                PushConstantsData tpc{};
                tpc.v0[0] = static_cast<float>(w);
                tpc.v0[1] = static_cast<float>(h);
                tpc.v0[2] = 1.0f / static_cast<float>(w);
                tpc.v0[3] = 1.0f / static_cast<float>(h);
                tpc.v1[0] = jx;
                tpc.v1[1] = jy;
                tpc.v1[2] = fsr3_history_valid_ ? 0.0f : 1.0f;
                tpc.v1[3] = 0.0f;
                record_fullscreen_pass(slot.cmd, temporal_pipe_, fsr_stage1_target_,
                                       active_src->view, raw_targets_[prev_raw].view, fsr_history_target_.view,
                                       false, tpc, 1);
                fsr_stage1_target_.layout = VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL;
            }

            PushConstantsData rpc{};
            rpc.v0[0] = 1.0f / static_cast<float>(fsr_st_w);
            rpc.v0[1] = 1.0f / static_cast<float>(fsr_st_h);
            rpc.v0[2] = sharp;
            rpc.v0[3] = std::clamp(cc_strength, 0.0f, 1.0f);
            rpc.v1[0] = 1.0f; rpc.v1[1] = 0.0f; rpc.v1[2] = 0.0f; rpc.v1[3] = 2.2f;
            rpc.v2[0] = 0.0f; rpc.v2[1] = 1.0f; rpc.v2[2] = 0.0f;
            rpc.v3[0] = 0.0f; rpc.v3[1] = 0.0f; rpc.v3[2] = 1.0f;
            record_fullscreen_pass(slot.cmd, rcas_pipe_, fsr_rcas_target_,
                                   fsr_stage1_target_.view, fsr_stage1_target_.view, fsr_stage1_target_.view,
                                   true, rpc, 2);
            fsr_rcas_target_.layout = VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL;

            if (eff_fsr == 2) {
                std::swap(fsr_stage1_target_, fsr_history_target_);
                fsr3_history_valid_ = true;
                fsr3_frame_idx_ = (fsr3_frame_idx_ + 1) & 15;
            }

            final_img = &fsr_rcas_target_;
            final_w = fsr_st_w;
            final_h = fsr_st_h;
            force_linear_present = true;
        }

        // 3. Optional GPU 2.5D Depth3D pass
        if (want_depth3d) {
            ensure_layout(*final_img, VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL,
                          VK_ACCESS_SHADER_READ_BIT, VK_PIPELINE_STAGE_FRAGMENT_SHADER_BIT);
            PushConstantsData dpc{};
            dpc.v0[0] = 1.0f / static_cast<float>(std::max(1u, final_w));
            dpc.v0[1] = 1.0f / static_cast<float>(std::max(1u, final_h));
            dpc.v0[2] = static_cast<float>(post.depth_3d_mode);
            dpc.v0[3] = post.depth_3d_strength;
            dpc.v1[0] = post.depth_tilt_x;
            dpc.v1[1] = post.depth_tilt_y;
            record_fullscreen_pass(slot.cmd, depth3d_pipe_, depth_target_,
                                   final_img->view, final_img->view, final_img->view,
                                   true, dpc, 3);
            depth_target_.layout = VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL;
            final_img = &depth_target_;
            final_w = depth_target_.w;
            final_h = depth_target_.h;
            force_linear_present = true;
        }

        // 4. Final Swapchain Present RenderPass (clears full swapchain to black, draws filtered viewport, transitions to PRESENT_SRC_KHR)
        ensure_layout(*final_img, VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL,
                      VK_ACCESS_SHADER_READ_BIT, VK_PIPELINE_STAGE_FRAGMENT_SHADER_BIT);
        ensure_layout(raw_targets_[prev_raw], VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL,
                      VK_ACCESS_SHADER_READ_BIT, VK_PIPELINE_STAGE_FRAGMENT_SHADER_BIT);

        const int present_mode = (run_fsr_gpu || want_librashader) ? 0 : (force_linear_present ? 1 : std::clamp(display_mode, 0, 8));
        const bool use_linear_present_sampler = (!run_fsr_gpu && !want_librashader && force_linear_present) || (present_mode == 1) || (present_mode == 6 && integer_scaling);
        VkSampler present_samp = use_linear_present_sampler ? linear_sampler_ : nearest_sampler_;
        VkImageView prev_view = force_linear_present ? final_img->view : raw_targets_[prev_raw].view;
        VkDescriptorSet present_ds = present_ds_sets_[frame_idx_];
        VkDescriptorImageInfo p_img_infos[2]{
            { present_samp, final_img->view, VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL },
            { present_samp, prev_view, VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL },
        };
        VkWriteDescriptorSet p_writes[2]{};
        for (uint32_t i = 0; i < 2; ++i) {
            p_writes[i].sType = VK_STRUCTURE_TYPE_WRITE_DESCRIPTOR_SET;
            p_writes[i].dstSet = present_ds;
            p_writes[i].dstBinding = i;
            p_writes[i].descriptorCount = 1;
            p_writes[i].descriptorType = VK_DESCRIPTOR_TYPE_COMBINED_IMAGE_SAMPLER;
            p_writes[i].pImageInfo = &p_img_infos[i];
        }
        vk_.updateDescriptorSets(device_, 2, p_writes, 0, nullptr);

        VkClearValue clear_black{};
        clear_black.color = {{0.0f, 0.0f, 0.0f, 1.0f}};
        VkRenderPassBeginInfo rpbi{};
        rpbi.sType = VK_STRUCTURE_TYPE_RENDER_PASS_BEGIN_INFO;
        rpbi.renderPass = present_rp_;
        rpbi.framebuffer = swap_framebuffers_[img_idx];
        rpbi.renderArea = { {0, 0}, swap_extent_ };
        rpbi.clearValueCount = 1;
        rpbi.pClearValues = &clear_black;

        vk_.cmdBeginRenderPass(slot.cmd, &rpbi, VK_SUBPASS_CONTENTS_INLINE);
        vk_.cmdBindPipeline(slot.cmd, VK_PIPELINE_BIND_POINT_GRAPHICS, present_pipe_);
        vk_.cmdBindDescriptorSets(slot.cmd, VK_PIPELINE_BIND_POINT_GRAPHICS, present_pipe_layout_, 0, 1, &present_ds, 0, nullptr);

        PresentPushConstants ppc{};
        ppc.src_w = static_cast<float>(std::max(1u, final_w));
        ppc.src_h = static_cast<float>(std::max(1u, final_h));
        ppc.vp_w = static_cast<float>(std::max(1u, dst_w));
        ppc.vp_h = static_cast<float>(std::max(1u, dst_h));
        ppc.display_mode = static_cast<float>(present_mode);
        ppc.ghosting = force_linear_present ? 0.0f : std::clamp(ghosting, 0.0f, 1.0f);
        ppc.cc_strength = (run_fsr_gpu) ? 0.0f : std::clamp(cc_strength, 0.0f, 1.0f);
        ppc.is_grayscale = (is_grayscale && !shaded) ? 1.0f : 0.0f;
        ppc.integer_scaling = integer_scaling ? 1.0f : 0.0f;
        ppc.is_srgb_swapchain = is_srgb_swapchain_format(swap_format_) ? 1.0f : 0.0f;
        vk_.cmdPushConstants(slot.cmd, present_pipe_layout_, VK_SHADER_STAGE_FRAGMENT_BIT, 0, sizeof(PresentPushConstants), &ppc);

        VkViewport vp{ static_cast<float>(dx0), static_cast<float>(dy0),
                       static_cast<float>(dst_w), static_cast<float>(dst_h), 0.0f, 1.0f };
        VkRect2D sc{ {dx0, dy0}, {dst_w, dst_h} };
        vk_.cmdSetViewport(slot.cmd, 0, 1, &vp);
        vk_.cmdSetScissor(slot.cmd, 0, 1, &sc);
        vk_.cmdDraw(slot.cmd, 3, 1, 0, 0);
        vk_.cmdEndRenderPass(slot.cmd);

        vk_.endCommandBuffer(slot.cmd);

        VkSemaphore render_done = render_done_sems_[img_idx];
        VkPipelineStageFlags wait_stage = VK_PIPELINE_STAGE_COLOR_ATTACHMENT_OUTPUT_BIT;
        VkSubmitInfo si{};
        si.sType = VK_STRUCTURE_TYPE_SUBMIT_INFO;
        si.waitSemaphoreCount = 1;
        si.pWaitSemaphores = &slot.img_avail;
        si.pWaitDstStageMask = &wait_stage;
        si.commandBufferCount = 1;
        si.pCommandBuffers = &slot.cmd;
        si.signalSemaphoreCount = 1;
        si.pSignalSemaphores = &render_done;

        vk_.resetFences(device_, 1, &slot.in_flight);
        VkResult sr = vk_.queueSubmit(queue_, 1, &si, slot.in_flight);
        if (sr != VK_SUCCESS) {
            if (slot.in_flight) {
                vk_.destroyFence(device_, slot.in_flight, nullptr);
                slot.in_flight = VK_NULL_HANDLE;
            }
            VkFenceCreateInfo fence_ci{ VK_STRUCTURE_TYPE_FENCE_CREATE_INFO, nullptr, VK_FENCE_CREATE_SIGNALED_BIT };
            vk_.createFence(device_, &fence_ci, nullptr, &slot.in_flight);
            if (sr == VK_ERROR_DEVICE_LOST || sr == VK_ERROR_SURFACE_LOST_KHR) {
                ready_ = false;
            } else {
                need_recreate_ = true;
            }
            return false;
        }

        VkPresentInfoKHR pi{};
        pi.sType = VK_STRUCTURE_TYPE_PRESENT_INFO_KHR;
        pi.waitSemaphoreCount = 1;
        pi.pWaitSemaphores = &render_done;
        pi.swapchainCount = 1;
        pi.pSwapchains = &swapchain_;
        pi.pImageIndices = &img_idx;
        VkResult pr = vk_.queuePresentKHR(queue_, &pi);
        if (pr == VK_ERROR_SURFACE_LOST_KHR || pr == VK_ERROR_DEVICE_LOST) {
            ready_ = false;
            return false;
        }
        const bool rotated_suboptimal = (pr == VK_SUBOPTIMAL_KHR || acq_suboptimal) &&
                                        (swap_pre_transform_ != swap_current_transform_);
        bool extent_changed = false;
        if ((pr == VK_SUBOPTIMAL_KHR || acq_suboptimal) && rotated_suboptimal && window_) {
            const int cw = ANativeWindow_getWidth(window_);
            const int ch = ANativeWindow_getHeight(window_);
            if (cw > 0 && ch > 0 &&
                (static_cast<uint32_t>(cw) != swap_extent_.width || static_cast<uint32_t>(ch) != swap_extent_.height)) {
                extent_changed = true;
            }
        }
        if (pr == VK_ERROR_OUT_OF_DATE_KHR || ((pr == VK_SUBOPTIMAL_KHR || acq_suboptimal) && (!rotated_suboptimal || extent_changed))) {
            need_recreate_ = true;
        } else if (pr != VK_SUCCESS && pr != VK_SUBOPTIMAL_KHR) {
            return false;
        }

        frame_idx_ = (frame_idx_ + 1) % kFramesInFlight;
        return true;
    }

    void destroy() {
        std::lock_guard<std::mutex> lock(mu_);
        destroy_locked();
    }

    std::string device_name() {
        std::lock_guard<std::mutex> lock(mu_);
        return device_name_;
    }

private:
    uint32_t find_mem_type(uint32_t bits, VkMemoryPropertyFlags flags) {
        for (uint32_t i = 0; i < mem_props_.memoryTypeCount; ++i) {
            if ((bits & (1u << i)) && (mem_props_.memoryTypes[i].propertyFlags & flags) == flags) {
                return i;
            }
        }
        if (flags & VK_MEMORY_PROPERTY_HOST_VISIBLE_BIT) {
            for (uint32_t i = 0; i < mem_props_.memoryTypeCount; ++i) {
                if ((bits & (1u << i)) && (mem_props_.memoryTypes[i].propertyFlags & VK_MEMORY_PROPERTY_HOST_VISIBLE_BIT)) {
                    return i;
                }
            }
        }
        if (flags & VK_MEMORY_PROPERTY_DEVICE_LOCAL_BIT) {
            for (uint32_t i = 0; i < mem_props_.memoryTypeCount; ++i) {
                if (bits & (1u << i)) {
                    return i;
                }
            }
        }
        return UINT32_MAX;
    }

    void transition_image(VkCommandBuffer cmd, VkImage img, VkImageLayout old_l, VkImageLayout new_l,
                          VkAccessFlags src_acc, VkAccessFlags dst_acc,
                          VkPipelineStageFlags src_stage, VkPipelineStageFlags dst_stage) {
        VkImageMemoryBarrier b{};
        b.sType = VK_STRUCTURE_TYPE_IMAGE_MEMORY_BARRIER;
        b.oldLayout = old_l;
        b.newLayout = new_l;
        b.srcQueueFamilyIndex = VK_QUEUE_FAMILY_IGNORED;
        b.dstQueueFamilyIndex = VK_QUEUE_FAMILY_IGNORED;
        b.image = img;
        b.subresourceRange = { VK_IMAGE_ASPECT_COLOR_BIT, 0, 1, 0, 1 };
        b.srcAccessMask = src_acc;
        b.dstAccessMask = dst_acc;
        vk_.cmdPipelineBarrier(cmd, src_stage, dst_stage, 0, 0, nullptr, 0, nullptr, 1, &b);
    }

    std::string pipeline_cache_file_path() const {
        std::lock_guard<std::mutex> lk(g_cache_dir_mu);
        if (g_cache_dir.empty()) return {};
        char buf[128];
        std::snprintf(buf, sizeof(buf), "/vk_pipeline_%04x_%04x_%08x.bin", vendor_id_, device_id_, driver_ver_);
        return g_cache_dir + buf;
    }

    void save_pipeline_cache_locked() {
        if (!device_ || !pipeline_cache_ || !vk_.getPipelineCacheData) return;
        const std::string path = pipeline_cache_file_path();
        if (path.empty()) return;
        size_t sz = 0;
        if (vk_.getPipelineCacheData(device_, pipeline_cache_, &sz, nullptr) != VK_SUCCESS || sz == 0 || sz > 32 * 1024 * 1024) {
            return;
        }
        std::vector<uint8_t> data(sz);
        if (vk_.getPipelineCacheData(device_, pipeline_cache_, &sz, data.data()) != VK_SUCCESS || sz == 0) {
            return;
        }
        const std::string tmp = path + ".tmp";
        std::ofstream os(tmp, std::ios::binary | std::ios::trunc);
        if (!os) return;
        os.write(reinterpret_cast<const char*>(data.data()), static_cast<std::streamsize>(sz));
        os.close();
        if (os.good()) {
            std::rename(tmp.c_str(), path.c_str());
        } else {
            std::remove(tmp.c_str());
        }
    }

    bool init_shared_descriptors_and_samplers_locked() {
        if (vk_.createPipelineCache && pipeline_cache_ == VK_NULL_HANDLE) {
            std::vector<uint8_t> init_data;
            const std::string p = pipeline_cache_file_path();
            if (!p.empty()) {
                std::ifstream is(p, std::ios::binary | std::ios::ate);
                if (is) {
                    const auto end_pos = is.tellg();
                    if (end_pos > 0 && end_pos <= 32 * 1024 * 1024) {
                        init_data.resize(static_cast<size_t>(end_pos));
                        is.seekg(0);
                        if (!is.read(reinterpret_cast<char*>(init_data.data()), end_pos)) {
                            init_data.clear();
                        }
                    }
                }
            }
            VkPipelineCacheCreateInfo pcci{};
            pcci.sType = VK_STRUCTURE_TYPE_PIPELINE_CACHE_CREATE_INFO;
            pcci.initialDataSize = init_data.size();
            pcci.pInitialData = init_data.empty() ? nullptr : init_data.data();
            if (vk_.createPipelineCache(device_, &pcci, nullptr, &pipeline_cache_) != VK_SUCCESS && !init_data.empty()) {
                pcci.initialDataSize = 0;
                pcci.pInitialData = nullptr;
                vk_.createPipelineCache(device_, &pcci, nullptr, &pipeline_cache_);
            }
        }

        auto make_sampler = [&](VkFilter filter, VkSampler& out_s) -> bool {
            VkSamplerCreateInfo sci{};
            sci.sType = VK_STRUCTURE_TYPE_SAMPLER_CREATE_INFO;
            sci.magFilter = filter;
            sci.minFilter = filter;
            sci.mipmapMode = VK_SAMPLER_MIPMAP_MODE_NEAREST;
            sci.addressModeU = VK_SAMPLER_ADDRESS_MODE_CLAMP_TO_EDGE;
            sci.addressModeV = VK_SAMPLER_ADDRESS_MODE_CLAMP_TO_EDGE;
            sci.addressModeW = VK_SAMPLER_ADDRESS_MODE_CLAMP_TO_EDGE;
            sci.maxAnisotropy = 1.0f;
            return vk_.createSampler(device_, &sci, nullptr, &out_s) == VK_SUCCESS;
        };
        if (!make_sampler(VK_FILTER_NEAREST, nearest_sampler_) ||
            !make_sampler(VK_FILTER_LINEAR, linear_sampler_)) {
            return false;
        }

        // Offscreen Descriptor Set Layout (3 combined image samplers)
        VkDescriptorSetLayoutBinding bindings[3]{};
        for (uint32_t i = 0; i < 3; ++i) {
            bindings[i].binding = i;
            bindings[i].descriptorType = VK_DESCRIPTOR_TYPE_COMBINED_IMAGE_SAMPLER;
            bindings[i].descriptorCount = 1;
            bindings[i].stageFlags = VK_SHADER_STAGE_FRAGMENT_BIT;
        }
        VkDescriptorSetLayoutCreateInfo dslci{};
        dslci.sType = VK_STRUCTURE_TYPE_DESCRIPTOR_SET_LAYOUT_CREATE_INFO;
        dslci.bindingCount = 3;
        dslci.pBindings = bindings;
        if (vk_.createDescriptorSetLayout(device_, &dslci, nullptr, &ds_layout_) != VK_SUCCESS) {
            return false;
        }

        // Present Descriptor Set Layout (2 combined image samplers: current at 0, prev at 1)
        VkDescriptorSetLayoutBinding pbindings[2]{};
        for (uint32_t i = 0; i < 2; ++i) {
            pbindings[i].binding = i;
            pbindings[i].descriptorType = VK_DESCRIPTOR_TYPE_COMBINED_IMAGE_SAMPLER;
            pbindings[i].descriptorCount = 1;
            pbindings[i].stageFlags = VK_SHADER_STAGE_FRAGMENT_BIT;
        }
        VkDescriptorSetLayoutCreateInfo pdslci{};
        pdslci.sType = VK_STRUCTURE_TYPE_DESCRIPTOR_SET_LAYOUT_CREATE_INFO;
        pdslci.bindingCount = 2;
        pdslci.pBindings = pbindings;
        if (vk_.createDescriptorSetLayout(device_, &pdslci, nullptr, &present_ds_layout_) != VK_SUCCESS) {
            return false;
        }

        // Per-frame-in-flight descriptor sets (kFramesInFlight * 4 offscreen + kFramesInFlight present)
        constexpr uint32_t kOffscreenSetCount = kFramesInFlight * 4u;
        constexpr uint32_t kPresentSetCount = kFramesInFlight;
        constexpr uint32_t kTotalSets = kOffscreenSetCount + kPresentSetCount;
        constexpr uint32_t kTotalSamplers = kOffscreenSetCount * 3u + kPresentSetCount * 2u;

        VkDescriptorPoolSize pool_size{ VK_DESCRIPTOR_TYPE_COMBINED_IMAGE_SAMPLER, kTotalSamplers };
        VkDescriptorPoolCreateInfo dpci{};
        dpci.sType = VK_STRUCTURE_TYPE_DESCRIPTOR_POOL_CREATE_INFO;
        dpci.maxSets = kTotalSets;
        dpci.poolSizeCount = 1;
        dpci.pPoolSizes = &pool_size;
        if (vk_.createDescriptorPool(device_, &dpci, nullptr, &ds_pool_) != VK_SUCCESS) {
            return false;
        }

        std::array<VkDescriptorSetLayout, kTotalSets> alloc_layouts{};
        for (uint32_t i = 0; i < kOffscreenSetCount; ++i) {
            alloc_layouts[i] = ds_layout_;
        }
        for (uint32_t i = 0; i < kPresentSetCount; ++i) {
            alloc_layouts[kOffscreenSetCount + i] = present_ds_layout_;
        }
        std::array<VkDescriptorSet, kTotalSets> alloc_sets{};
        VkDescriptorSetAllocateInfo dsai{};
        dsai.sType = VK_STRUCTURE_TYPE_DESCRIPTOR_SET_ALLOCATE_INFO;
        dsai.descriptorPool = ds_pool_;
        dsai.descriptorSetCount = kTotalSets;
        dsai.pSetLayouts = alloc_layouts.data();
        if (vk_.allocateDescriptorSets(device_, &dsai, alloc_sets.data()) != VK_SUCCESS) {
            return false;
        }
        for (uint32_t f = 0; f < kFramesInFlight; ++f) {
            for (uint32_t s = 0; s < 4u; ++s) {
                ds_sets_[f][s] = alloc_sets[f * 4u + s];
            }
            present_ds_sets_[f] = alloc_sets[kOffscreenSetCount + f];
        }

        VkPushConstantRange ppcr{ VK_SHADER_STAGE_FRAGMENT_BIT, 0, sizeof(PresentPushConstants) };
        VkPipelineLayoutCreateInfo pplci{};
        pplci.sType = VK_STRUCTURE_TYPE_PIPELINE_LAYOUT_CREATE_INFO;
        pplci.setLayoutCount = 1;
        pplci.pSetLayouts = &present_ds_layout_;
        pplci.pushConstantRangeCount = 1;
        pplci.pPushConstantRanges = &ppcr;
        if (vk_.createPipelineLayout(device_, &pplci, nullptr, &present_pipe_layout_) != VK_SUCCESS) {
            return false;
        }

        return true;
    }

    bool ensure_present_renderpass_and_pipeline_locked(VkFormat fmt) {
        if (present_rp_ != VK_NULL_HANDLE && present_pipe_ != VK_NULL_HANDLE && present_pipe_fmt_ == fmt) {
            return true;
        }
        if (present_pipe_ != VK_NULL_HANDLE && vk_.destroyPipeline) {
            vk_.destroyPipeline(device_, present_pipe_, nullptr);
            present_pipe_ = VK_NULL_HANDLE;
        }
        if (present_rp_ != VK_NULL_HANDLE && vk_.destroyRenderPass) {
            vk_.destroyRenderPass(device_, present_rp_, nullptr);
            present_rp_ = VK_NULL_HANDLE;
        }

        VkAttachmentDescription att{};
        att.format = fmt;
        att.samples = VK_SAMPLE_COUNT_1_BIT;
        att.loadOp = VK_ATTACHMENT_LOAD_OP_CLEAR;
        att.storeOp = VK_ATTACHMENT_STORE_OP_STORE;
        att.stencilLoadOp = VK_ATTACHMENT_LOAD_OP_DONT_CARE;
        att.stencilStoreOp = VK_ATTACHMENT_STORE_OP_DONT_CARE;
        att.initialLayout = VK_IMAGE_LAYOUT_UNDEFINED;
        att.finalLayout = VK_IMAGE_LAYOUT_PRESENT_SRC_KHR;

        VkAttachmentReference ref{ 0, VK_IMAGE_LAYOUT_COLOR_ATTACHMENT_OPTIMAL };
        VkSubpassDescription sub{};
        sub.pipelineBindPoint = VK_PIPELINE_BIND_POINT_GRAPHICS;
        sub.colorAttachmentCount = 1;
        sub.pColorAttachments = &ref;

        VkSubpassDependency deps[2]{};
        deps[0].srcSubpass = VK_SUBPASS_EXTERNAL;
        deps[0].dstSubpass = 0;
        deps[0].srcStageMask = VK_PIPELINE_STAGE_COLOR_ATTACHMENT_OUTPUT_BIT | VK_PIPELINE_STAGE_FRAGMENT_SHADER_BIT | VK_PIPELINE_STAGE_TRANSFER_BIT;
        deps[0].dstStageMask = VK_PIPELINE_STAGE_COLOR_ATTACHMENT_OUTPUT_BIT;
        deps[0].srcAccessMask = VK_ACCESS_COLOR_ATTACHMENT_WRITE_BIT | VK_ACCESS_SHADER_READ_BIT;
        deps[0].dstAccessMask = VK_ACCESS_COLOR_ATTACHMENT_WRITE_BIT;
        deps[0].dependencyFlags = VK_DEPENDENCY_BY_REGION_BIT;

        deps[1].srcSubpass = 0;
        deps[1].dstSubpass = VK_SUBPASS_EXTERNAL;
        deps[1].srcStageMask = VK_PIPELINE_STAGE_COLOR_ATTACHMENT_OUTPUT_BIT;
        deps[1].dstStageMask = VK_PIPELINE_STAGE_BOTTOM_OF_PIPE_BIT;
        deps[1].srcAccessMask = VK_ACCESS_COLOR_ATTACHMENT_WRITE_BIT;
        deps[1].dstAccessMask = 0;
        deps[1].dependencyFlags = VK_DEPENDENCY_BY_REGION_BIT;

        VkRenderPassCreateInfo rpci{};
        rpci.sType = VK_STRUCTURE_TYPE_RENDER_PASS_CREATE_INFO;
        rpci.attachmentCount = 1;
        rpci.pAttachments = &att;
        rpci.subpassCount = 1;
        rpci.pSubpasses = &sub;
        rpci.dependencyCount = 2;
        rpci.pDependencies = deps;
        if (vk_.createRenderPass(device_, &rpci, nullptr, &present_rp_) != VK_SUCCESS) {
            return false;
        }

        auto make_mod = [&](const uint32_t* words, size_t word_count, VkShaderModule& mod) -> bool {
            VkShaderModuleCreateInfo smci{};
            smci.sType = VK_STRUCTURE_TYPE_SHADER_MODULE_CREATE_INFO;
            smci.codeSize = word_count * sizeof(uint32_t);
            smci.pCode = words;
            return vk_.createShaderModule(device_, &smci, nullptr, &mod) == VK_SUCCESS;
        };

        VkShaderModule vert_mod = VK_NULL_HANDLE;
        VkShaderModule frag_mod = VK_NULL_HANDLE;
        if (!make_mod(kStormVkPresentVertSpv, sizeof(kStormVkPresentVertSpv) / sizeof(uint32_t), vert_mod) ||
            !make_mod(kStormVkPresentFragSpv, sizeof(kStormVkPresentFragSpv) / sizeof(uint32_t), frag_mod)) {
            if (vert_mod) vk_.destroyShaderModule(device_, vert_mod, nullptr);
            if (frag_mod) vk_.destroyShaderModule(device_, frag_mod, nullptr);
            return false;
        }

        VkPipelineShaderStageCreateInfo stages[2]{};
        stages[0].sType = VK_STRUCTURE_TYPE_PIPELINE_SHADER_STAGE_CREATE_INFO;
        stages[0].stage = VK_SHADER_STAGE_VERTEX_BIT;
        stages[0].module = vert_mod;
        stages[0].pName = "main";
        stages[1].sType = VK_STRUCTURE_TYPE_PIPELINE_SHADER_STAGE_CREATE_INFO;
        stages[1].stage = VK_SHADER_STAGE_FRAGMENT_BIT;
        stages[1].module = frag_mod;
        stages[1].pName = "main";

        VkPipelineVertexInputStateCreateInfo vi{ VK_STRUCTURE_TYPE_PIPELINE_VERTEX_INPUT_STATE_CREATE_INFO };
        VkPipelineInputAssemblyStateCreateInfo ia{ VK_STRUCTURE_TYPE_PIPELINE_INPUT_ASSEMBLY_STATE_CREATE_INFO };
        ia.topology = VK_PRIMITIVE_TOPOLOGY_TRIANGLE_LIST;

        VkPipelineViewportStateCreateInfo vp{ VK_STRUCTURE_TYPE_PIPELINE_VIEWPORT_STATE_CREATE_INFO };
        vp.viewportCount = 1;
        vp.scissorCount = 1;

        VkPipelineRasterizationStateCreateInfo rs{ VK_STRUCTURE_TYPE_PIPELINE_RASTERIZATION_STATE_CREATE_INFO };
        rs.polygonMode = VK_POLYGON_MODE_FILL;
        rs.cullMode = VK_CULL_MODE_NONE;
        rs.frontFace = VK_FRONT_FACE_COUNTER_CLOCKWISE;
        rs.lineWidth = 1.0f;

        VkPipelineMultisampleStateCreateInfo ms{ VK_STRUCTURE_TYPE_PIPELINE_MULTISAMPLE_STATE_CREATE_INFO };
        ms.rasterizationSamples = VK_SAMPLE_COUNT_1_BIT;

        VkPipelineColorBlendAttachmentState cba{};
        cba.colorWriteMask = VK_COLOR_COMPONENT_R_BIT | VK_COLOR_COMPONENT_G_BIT |
                             VK_COLOR_COMPONENT_B_BIT | VK_COLOR_COMPONENT_A_BIT;
        VkPipelineColorBlendStateCreateInfo cb{ VK_STRUCTURE_TYPE_PIPELINE_COLOR_BLEND_STATE_CREATE_INFO };
        cb.attachmentCount = 1;
        cb.pAttachments = &cba;

        VkDynamicState dyn_states[2] = { VK_DYNAMIC_STATE_VIEWPORT, VK_DYNAMIC_STATE_SCISSOR };
        VkPipelineDynamicStateCreateInfo dyn{ VK_STRUCTURE_TYPE_PIPELINE_DYNAMIC_STATE_CREATE_INFO };
        dyn.dynamicStateCount = 2;
        dyn.pDynamicStates = dyn_states;

        VkGraphicsPipelineCreateInfo gpci{};
        gpci.sType = VK_STRUCTURE_TYPE_GRAPHICS_PIPELINE_CREATE_INFO;
        gpci.stageCount = 2;
        gpci.pStages = stages;
        gpci.pVertexInputState = &vi;
        gpci.pInputAssemblyState = &ia;
        gpci.pViewportState = &vp;
        gpci.pRasterizationState = &rs;
        gpci.pMultisampleState = &ms;
        gpci.pColorBlendState = &cb;
        gpci.pDynamicState = &dyn;
        gpci.layout = present_pipe_layout_;
        gpci.renderPass = present_rp_;
        gpci.subpass = 0;

        VkResult pres = vk_.createGraphicsPipelines(device_, pipeline_cache_, 1, &gpci, nullptr, &present_pipe_);
        if ((pres != VK_SUCCESS || present_pipe_ == VK_NULL_HANDLE) && pipeline_cache_ != VK_NULL_HANDLE) {
            pres = vk_.createGraphicsPipelines(device_, VK_NULL_HANDLE, 1, &gpci, nullptr, &present_pipe_);
        }
        vk_.destroyShaderModule(device_, vert_mod, nullptr);
        vk_.destroyShaderModule(device_, frag_mod, nullptr);
        if (pres != VK_SUCCESS || present_pipe_ == VK_NULL_HANDLE) {
            return false;
        }
        present_pipe_fmt_ = fmt;
        save_pipeline_cache_locked();
        return true;
    }

    bool init_gpu_postprocess_locked() {
        gpu_post_ready_ = false;
        if (!vk_.createRenderPass || !vk_.createGraphicsPipelines || !vk_.createShaderModule ||
            !vk_.createPipelineLayout || !vk_.createImageView || !vk_.createFramebuffer) {
            return false;
        }

        VkPushConstantRange pcr{ VK_SHADER_STAGE_FRAGMENT_BIT, 0, sizeof(PushConstantsData) };
        VkPipelineLayoutCreateInfo plci{};
        plci.sType = VK_STRUCTURE_TYPE_PIPELINE_LAYOUT_CREATE_INFO;
        plci.setLayoutCount = 1;
        plci.pSetLayouts = &ds_layout_;
        plci.pushConstantRangeCount = 1;
        plci.pPushConstantRanges = &pcr;
        if (vk_.createPipelineLayout(device_, &plci, nullptr, &pipe_layout_) != VK_SUCCESS) {
            return false;
        }

        // Offscreen RenderPass -> finalLayout = SHADER_READ_ONLY_OPTIMAL
        VkAttachmentDescription att{};
        att.format = VK_FORMAT_R8G8B8A8_UNORM;
        att.samples = VK_SAMPLE_COUNT_1_BIT;
        att.loadOp = VK_ATTACHMENT_LOAD_OP_DONT_CARE;
        att.storeOp = VK_ATTACHMENT_STORE_OP_STORE;
        att.stencilLoadOp = VK_ATTACHMENT_LOAD_OP_DONT_CARE;
        att.stencilStoreOp = VK_ATTACHMENT_STORE_OP_DONT_CARE;
        att.initialLayout = VK_IMAGE_LAYOUT_UNDEFINED;
        att.finalLayout = VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL;

        VkAttachmentReference ref{ 0, VK_IMAGE_LAYOUT_COLOR_ATTACHMENT_OPTIMAL };
        VkSubpassDescription sub{};
        sub.pipelineBindPoint = VK_PIPELINE_BIND_POINT_GRAPHICS;
        sub.colorAttachmentCount = 1;
        sub.pColorAttachments = &ref;

        VkSubpassDependency deps[2]{};
        deps[0].srcSubpass = VK_SUBPASS_EXTERNAL;
        deps[0].dstSubpass = 0;
        deps[0].srcStageMask = VK_PIPELINE_STAGE_FRAGMENT_SHADER_BIT | VK_PIPELINE_STAGE_TRANSFER_BIT;
        deps[0].dstStageMask = VK_PIPELINE_STAGE_COLOR_ATTACHMENT_OUTPUT_BIT;
        deps[0].srcAccessMask = VK_ACCESS_SHADER_READ_BIT | VK_ACCESS_TRANSFER_READ_BIT;
        deps[0].dstAccessMask = VK_ACCESS_COLOR_ATTACHMENT_WRITE_BIT;
        deps[0].dependencyFlags = VK_DEPENDENCY_BY_REGION_BIT;

        deps[1].srcSubpass = 0;
        deps[1].dstSubpass = VK_SUBPASS_EXTERNAL;
        deps[1].srcStageMask = VK_PIPELINE_STAGE_COLOR_ATTACHMENT_OUTPUT_BIT;
        deps[1].dstStageMask = VK_PIPELINE_STAGE_FRAGMENT_SHADER_BIT | VK_PIPELINE_STAGE_TRANSFER_BIT;
        deps[1].srcAccessMask = VK_ACCESS_COLOR_ATTACHMENT_WRITE_BIT;
        deps[1].dstAccessMask = VK_ACCESS_SHADER_READ_BIT | VK_ACCESS_TRANSFER_READ_BIT;
        deps[1].dependencyFlags = VK_DEPENDENCY_BY_REGION_BIT;

        VkRenderPassCreateInfo rpci{};
        rpci.sType = VK_STRUCTURE_TYPE_RENDER_PASS_CREATE_INFO;
        rpci.attachmentCount = 1;
        rpci.pAttachments = &att;
        rpci.subpassCount = 1;
        rpci.pSubpasses = &sub;
        rpci.dependencyCount = 2;
        rpci.pDependencies = deps;
        if (vk_.createRenderPass(device_, &rpci, nullptr, &offscreen_rp_) != VK_SUCCESS) {
            return false;
        }

        auto make_mod = [&](const uint32_t* words, size_t word_count, VkShaderModule& mod) -> bool {
            VkShaderModuleCreateInfo smci{};
            smci.sType = VK_STRUCTURE_TYPE_SHADER_MODULE_CREATE_INFO;
            smci.codeSize = word_count * sizeof(uint32_t);
            smci.pCode = words;
            return vk_.createShaderModule(device_, &smci, nullptr, &mod) == VK_SUCCESS;
        };

        VkShaderModule vert_mod = VK_NULL_HANDLE;
        if (!make_mod(kStormVkQuadVertSpv, sizeof(kStormVkQuadVertSpv) / 4, vert_mod)) return false;

        auto make_pipe = [&](const uint32_t* frag_words, size_t frag_count, VkPipeline& out_pipe) {
            VkShaderModule frag_mod = VK_NULL_HANDLE;
            if (!make_mod(frag_words, frag_count, frag_mod)) return;

            VkPipelineShaderStageCreateInfo stages[2]{};
            stages[0].sType = VK_STRUCTURE_TYPE_PIPELINE_SHADER_STAGE_CREATE_INFO;
            stages[0].stage = VK_SHADER_STAGE_VERTEX_BIT;
            stages[0].module = vert_mod;
            stages[0].pName = "main";
            stages[1].sType = VK_STRUCTURE_TYPE_PIPELINE_SHADER_STAGE_CREATE_INFO;
            stages[1].stage = VK_SHADER_STAGE_FRAGMENT_BIT;
            stages[1].module = frag_mod;
            stages[1].pName = "main";

            VkPipelineVertexInputStateCreateInfo vi{ VK_STRUCTURE_TYPE_PIPELINE_VERTEX_INPUT_STATE_CREATE_INFO };
            VkPipelineInputAssemblyStateCreateInfo ia{ VK_STRUCTURE_TYPE_PIPELINE_INPUT_ASSEMBLY_STATE_CREATE_INFO };
            ia.topology = VK_PRIMITIVE_TOPOLOGY_TRIANGLE_STRIP;

            VkPipelineViewportStateCreateInfo vp{ VK_STRUCTURE_TYPE_PIPELINE_VIEWPORT_STATE_CREATE_INFO };
            vp.viewportCount = 1;
            vp.scissorCount = 1;

            VkPipelineRasterizationStateCreateInfo rs{ VK_STRUCTURE_TYPE_PIPELINE_RASTERIZATION_STATE_CREATE_INFO };
            rs.polygonMode = VK_POLYGON_MODE_FILL;
            rs.cullMode = VK_CULL_MODE_NONE;
            rs.frontFace = VK_FRONT_FACE_COUNTER_CLOCKWISE;
            rs.lineWidth = 1.0f;

            VkPipelineMultisampleStateCreateInfo ms{ VK_STRUCTURE_TYPE_PIPELINE_MULTISAMPLE_STATE_CREATE_INFO };
            ms.rasterizationSamples = VK_SAMPLE_COUNT_1_BIT;

            VkPipelineColorBlendAttachmentState cba{};
            cba.colorWriteMask = VK_COLOR_COMPONENT_R_BIT | VK_COLOR_COMPONENT_G_BIT |
                                 VK_COLOR_COMPONENT_B_BIT | VK_COLOR_COMPONENT_A_BIT;
            VkPipelineColorBlendStateCreateInfo cb{ VK_STRUCTURE_TYPE_PIPELINE_COLOR_BLEND_STATE_CREATE_INFO };
            cb.attachmentCount = 1;
            cb.pAttachments = &cba;

            VkDynamicState dyn_states[2] = { VK_DYNAMIC_STATE_VIEWPORT, VK_DYNAMIC_STATE_SCISSOR };
            VkPipelineDynamicStateCreateInfo dyn{ VK_STRUCTURE_TYPE_PIPELINE_DYNAMIC_STATE_CREATE_INFO };
            dyn.dynamicStateCount = 2;
            dyn.pDynamicStates = dyn_states;

            VkGraphicsPipelineCreateInfo gpci{};
            gpci.sType = VK_STRUCTURE_TYPE_GRAPHICS_PIPELINE_CREATE_INFO;
            gpci.stageCount = 2;
            gpci.pStages = stages;
            gpci.pVertexInputState = &vi;
            gpci.pInputAssemblyState = &ia;
            gpci.pViewportState = &vp;
            gpci.pRasterizationState = &rs;
            gpci.pMultisampleState = &ms;
            gpci.pColorBlendState = &cb;
            gpci.pDynamicState = &dyn;
            gpci.layout = pipe_layout_;
            gpci.renderPass = offscreen_rp_;
            gpci.subpass = 0;

            vk_.createGraphicsPipelines(device_, pipeline_cache_, 1, &gpci, nullptr, &out_pipe);
            vk_.destroyShaderModule(device_, frag_mod, nullptr);
        };

        make_pipe(kStormVkFrameGenFragSpv, sizeof(kStormVkFrameGenFragSpv) / 4, fg_pipe_);
        make_pipe(kStormVkFsr1EasuFragSpv, sizeof(kStormVkFsr1EasuFragSpv) / 4, easu_pipe_);
        make_pipe(kStormVkFsr3TemporalFragSpv, sizeof(kStormVkFsr3TemporalFragSpv) / 4, temporal_pipe_);
        make_pipe(kStormVkFsrRcasFragSpv, sizeof(kStormVkFsrRcasFragSpv) / 4, rcas_pipe_);
        make_pipe(kStormVkDepth3dFragSpv, sizeof(kStormVkDepth3dFragSpv) / 4, depth3d_pipe_);

        vk_.destroyShaderModule(device_, vert_mod, nullptr);
        save_pipeline_cache_locked();

        gpu_post_ready_ = (offscreen_rp_ != VK_NULL_HANDLE) &&
                          (fg_pipe_ || easu_pipe_ || temporal_pipe_ || rcas_pipe_ || depth3d_pipe_);
        return gpu_post_ready_;
    }

    void record_fullscreen_pass(VkCommandBuffer cmd, VkPipeline pipe, OffscreenTarget& dst,
                                VkImageView v0, VkImageView v1, VkImageView v2,
                                bool use_linear, const PushConstantsData& pc, size_t set_idx) {
        VkSampler samp = use_linear ? linear_sampler_ : nearest_sampler_;
        VkDescriptorSet ds = ds_sets_[frame_idx_][set_idx];
        VkDescriptorImageInfo infos[3]{
            { samp, v0, VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL },
            { samp, v1, VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL },
            { samp, v2, VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL },
        };
        VkWriteDescriptorSet writes[3]{};
        for (uint32_t i = 0; i < 3; ++i) {
            writes[i].sType = VK_STRUCTURE_TYPE_WRITE_DESCRIPTOR_SET;
            writes[i].dstSet = ds;
            writes[i].dstBinding = i;
            writes[i].descriptorCount = 1;
            writes[i].descriptorType = VK_DESCRIPTOR_TYPE_COMBINED_IMAGE_SAMPLER;
            writes[i].pImageInfo = &infos[i];
        }
        vk_.updateDescriptorSets(device_, 3, writes, 0, nullptr);

        VkRenderPassBeginInfo rpbi{};
        rpbi.sType = VK_STRUCTURE_TYPE_RENDER_PASS_BEGIN_INFO;
        rpbi.renderPass = offscreen_rp_;
        rpbi.framebuffer = dst.fb;
        rpbi.renderArea = { {0, 0}, {dst.w, dst.h} };
        vk_.cmdBeginRenderPass(cmd, &rpbi, VK_SUBPASS_CONTENTS_INLINE);
        vk_.cmdBindPipeline(cmd, VK_PIPELINE_BIND_POINT_GRAPHICS, pipe);
        vk_.cmdBindDescriptorSets(cmd, VK_PIPELINE_BIND_POINT_GRAPHICS, pipe_layout_, 0, 1, &ds, 0, nullptr);
        vk_.cmdPushConstants(cmd, pipe_layout_, VK_SHADER_STAGE_FRAGMENT_BIT, 0, sizeof(PushConstantsData), &pc);
        VkViewport vp{ 0.0f, 0.0f, static_cast<float>(dst.w), static_cast<float>(dst.h), 0.0f, 1.0f };
        VkRect2D sc{ {0, 0}, {dst.w, dst.h} };
        vk_.cmdSetViewport(cmd, 0, 1, &vp);
        vk_.cmdSetScissor(cmd, 0, 1, &sc);
        vk_.cmdDraw(cmd, 4, 1, 0, 0);
        vk_.cmdEndRenderPass(cmd);
    }

    bool ensure_staging_locked(FrameSlot& slot, VkDeviceSize bytes) {
        if (slot.staging_buf && slot.staging_bytes >= bytes && slot.mapped_ptr) return true;
        vk_.deviceWaitIdle(device_);
        destroy_slot_staging_locked(slot);

        VkBufferCreateInfo bci{};
        bci.sType = VK_STRUCTURE_TYPE_BUFFER_CREATE_INFO;
        bci.size = std::max<VkDeviceSize>(bytes, 256);
        bci.usage = VK_BUFFER_USAGE_TRANSFER_SRC_BIT;
        bci.sharingMode = VK_SHARING_MODE_EXCLUSIVE;
        if (vk_.createBuffer(device_, &bci, nullptr, &slot.staging_buf) != VK_SUCCESS) {
            destroy_slot_staging_locked(slot);
            return false;
        }
        VkMemoryRequirements breq{};
        vk_.getBufferMemoryRequirements(device_, slot.staging_buf, &breq);
        uint32_t memType = find_mem_type(breq.memoryTypeBits, VK_MEMORY_PROPERTY_HOST_VISIBLE_BIT | VK_MEMORY_PROPERTY_HOST_COHERENT_BIT);
        if (memType == UINT32_MAX) {
            destroy_slot_staging_locked(slot);
            return false;
        }
        VkMemoryAllocateInfo bai{ VK_STRUCTURE_TYPE_MEMORY_ALLOCATE_INFO, nullptr, breq.size, memType };
        if (vk_.allocateMemory(device_, &bai, nullptr, &slot.staging_mem) != VK_SUCCESS ||
            vk_.bindBufferMemory(device_, slot.staging_buf, slot.staging_mem, 0) != VK_SUCCESS ||
            vk_.mapMemory(device_, slot.staging_mem, 0, bci.size, 0, &slot.mapped_ptr) != VK_SUCCESS ||
            !slot.mapped_ptr) {
            destroy_slot_staging_locked(slot);
            return false;
        }
        slot.staging_bytes = bci.size;
        return true;
    }

    bool ensure_offscreen_locked(OffscreenTarget& t, uint32_t w, uint32_t h) {
        if (t.img && t.w == w && t.h == h) return true;
        vk_.deviceWaitIdle(device_);
        destroy_offscreen_locked(t);

        VkImageCreateInfo ici{};
        ici.sType = VK_STRUCTURE_TYPE_IMAGE_CREATE_INFO;
        ici.imageType = VK_IMAGE_TYPE_2D;
        ici.format = VK_FORMAT_R8G8B8A8_UNORM;
        ici.extent = { w, h, 1 };
        ici.mipLevels = 1;
        ici.arrayLayers = 1;
        ici.samples = VK_SAMPLE_COUNT_1_BIT;
        ici.tiling = VK_IMAGE_TILING_OPTIMAL;
        ici.usage = VK_IMAGE_USAGE_TRANSFER_DST_BIT | VK_IMAGE_USAGE_TRANSFER_SRC_BIT |
                    VK_IMAGE_USAGE_SAMPLED_BIT | VK_IMAGE_USAGE_COLOR_ATTACHMENT_BIT;
        ici.initialLayout = VK_IMAGE_LAYOUT_UNDEFINED;
        if (vk_.createImage(device_, &ici, nullptr, &t.img) != VK_SUCCESS) {
            destroy_offscreen_locked(t);
            return false;
        }
        VkMemoryRequirements req{};
        vk_.getImageMemoryRequirements(device_, t.img, &req);
        uint32_t memType = find_mem_type(req.memoryTypeBits, VK_MEMORY_PROPERTY_DEVICE_LOCAL_BIT);
        if (memType == UINT32_MAX) {
            destroy_offscreen_locked(t);
            return false;
        }
        VkMemoryAllocateInfo ai{ VK_STRUCTURE_TYPE_MEMORY_ALLOCATE_INFO, nullptr, req.size, memType };
        if (vk_.allocateMemory(device_, &ai, nullptr, &t.mem) != VK_SUCCESS ||
            vk_.bindImageMemory(device_, t.img, t.mem, 0) != VK_SUCCESS) {
            destroy_offscreen_locked(t);
            return false;
        }
        if (vk_.createImageView) {
            VkImageViewCreateInfo ivci{};
            ivci.sType = VK_STRUCTURE_TYPE_IMAGE_VIEW_CREATE_INFO;
            ivci.image = t.img;
            ivci.viewType = VK_IMAGE_VIEW_TYPE_2D;
            ivci.format = VK_FORMAT_R8G8B8A8_UNORM;
            ivci.subresourceRange = { VK_IMAGE_ASPECT_COLOR_BIT, 0, 1, 0, 1 };
            vk_.createImageView(device_, &ivci, nullptr, &t.view);
        }
        if (offscreen_rp_ && t.view && vk_.createFramebuffer) {
            VkFramebufferCreateInfo fbci{};
            fbci.sType = VK_STRUCTURE_TYPE_FRAMEBUFFER_CREATE_INFO;
            fbci.renderPass = offscreen_rp_;
            fbci.attachmentCount = 1;
            fbci.pAttachments = &t.view;
            fbci.width = w;
            fbci.height = h;
            fbci.layers = 1;
            vk_.createFramebuffer(device_, &fbci, nullptr, &t.fb);
        }
        t.w = w;
        t.h = h;
        t.layout = VK_IMAGE_LAYOUT_UNDEFINED;
        return true;
    }

    bool ensure_raw_images_locked(uint32_t w, uint32_t h) {
        return ensure_offscreen_locked(raw_targets_[0], w, h) &&
               ensure_offscreen_locked(raw_targets_[1], w, h);
    }

    bool ensure_fsr_targets_locked(uint32_t st_w, uint32_t st_h, bool need_history) {
        if (!ensure_offscreen_locked(fsr_stage1_target_, st_w, st_h)) return false;
        if (!ensure_offscreen_locked(fsr_rcas_target_, st_w, st_h)) return false;
        if (need_history) {
            if (fsr_history_target_.w != st_w || fsr_history_target_.h != st_h || !fsr_history_target_.img) {
                if (!ensure_offscreen_locked(fsr_history_target_, st_w, st_h)) return false;
                fsr3_history_valid_ = false;
            }
        }
        return true;
    }

    void destroy_swapchain_views_and_fbs_locked() {
        for (VkFramebuffer fb : swap_framebuffers_) {
            if (fb && vk_.destroyFramebuffer) vk_.destroyFramebuffer(device_, fb, nullptr);
        }
        swap_framebuffers_.clear();
        for (VkImageView iv : swap_views_) {
            if (iv && vk_.destroyImageView) vk_.destroyImageView(device_, iv, nullptr);
        }
        swap_views_.clear();
    }

    bool recreate_swapchain_locked() {
        if (device_) vk_.deviceWaitIdle(device_);
        librashader_reset_vk();

        const int win_w = window_ ? ANativeWindow_getWidth(window_) : 0;
        const int win_h = window_ ? ANativeWindow_getHeight(window_) : 0;
        if (win_w <= 0 || win_h <= 0) {
            LOGW("Skipping swapchain creation on 0x0 ANativeWindow");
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
        if (swap_extent_.width == 0 || swap_extent_.height == 0) {
            return false;
        }

        // Query & rank surface formats (filter out VK_FORMAT_A8B8G8R8_*_PACK32)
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
            if (!raw_fmts.empty()) {
                ranked_fmts.push_back(raw_fmts[0]);
            } else {
                ranked_fmts.push_back({ VK_FORMAT_R8G8B8A8_UNORM, VK_COLOR_SPACE_SRGB_NONLINEAR_KHR });
            }
        }
        std::stable_sort(ranked_fmts.begin(), ranked_fmts.end(), [](const VkSurfaceFormatKHR& a, const VkSurfaceFormatKHR& b) {
            return rank_surface_format(a.format) < rank_surface_format(b.format);
        });

        // Query & rank present modes (MAILBOX -> IMMEDIATE -> FIFO_RELAXED -> FIFO)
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
            if (std::find(avail_pms.begin(), avail_pms.end(), cand) != avail_pms.end()) {
                ranked_pms.push_back(cand);
            }
        }
        if (std::find(ranked_pms.begin(), ranked_pms.end(), VK_PRESENT_MODE_FIFO_KHR) == ranked_pms.end()) {
            ranked_pms.push_back(VK_PRESENT_MODE_FIFO_KHR);
        }

        uint32_t img_count = std::max(2u, caps.minImageCount);
        if (caps.maxImageCount > 0 && img_count > caps.maxImageCount) img_count = caps.maxImageCount;

        VkCompositeAlphaFlagBitsKHR comp_alpha = VK_COMPOSITE_ALPHA_OPAQUE_BIT_KHR;
        if (caps.supportedCompositeAlpha & VK_COMPOSITE_ALPHA_OPAQUE_BIT_KHR) {
            comp_alpha = VK_COMPOSITE_ALPHA_OPAQUE_BIT_KHR;
        } else if (caps.supportedCompositeAlpha & VK_COMPOSITE_ALPHA_INHERIT_BIT_KHR) {
            comp_alpha = VK_COMPOSITE_ALPHA_INHERIT_BIT_KHR;
        } else if (caps.supportedCompositeAlpha & VK_COMPOSITE_ALPHA_PRE_MULTIPLIED_BIT_KHR) {
            comp_alpha = VK_COMPOSITE_ALPHA_PRE_MULTIPLIED_BIT_KHR;
        } else if (caps.supportedCompositeAlpha & VK_COMPOSITE_ALPHA_POST_MULTIPLIED_BIT_KHR) {
            comp_alpha = VK_COMPOSITE_ALPHA_POST_MULTIPLIED_BIT_KHR;
        }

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

                if (vk_.createSwapchainKHR(device_, &sci, nullptr, &new_swapchain) == VK_SUCCESS &&
                    new_swapchain != VK_NULL_HANDLE) {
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
                    sci.oldSwapchain = VK_NULL_HANDLE;
                    if (vk_.createSwapchainKHR(device_, &sci, nullptr, &new_swapchain) == VK_SUCCESS &&
                        new_swapchain != VK_NULL_HANDLE) {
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
            LOGE("vkCreateSwapchainKHR failed across all (presentMode, format) pairs");
            return false;
        }
        swapchain_ = new_swapchain;
        swap_format_ = chosen_fmt.format;

        if (!ensure_present_renderpass_and_pipeline_locked(swap_format_)) {
            LOGE("Failed to build present RenderPass/Pipeline for swap format %d", static_cast<int>(swap_format_));
            return false;
        }

        uint32_t sc_cnt = 0;
        vk_.getSwapchainImagesKHR(device_, swapchain_, &sc_cnt, nullptr);
        swap_images_.resize(sc_cnt);
        if (sc_cnt > 0) {
            vk_.getSwapchainImagesKHR(device_, swapchain_, &sc_cnt, swap_images_.data());
        }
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
            if (vk_.createImageView(device_, &ivci, nullptr, &swap_views_[i]) != VK_SUCCESS) {
                return false;
            }
            VkFramebufferCreateInfo fbci{};
            fbci.sType = VK_STRUCTURE_TYPE_FRAMEBUFFER_CREATE_INFO;
            fbci.renderPass = present_rp_;
            fbci.attachmentCount = 1;
            fbci.pAttachments = &swap_views_[i];
            fbci.width = swap_extent_.width;
            fbci.height = swap_extent_.height;
            fbci.layers = 1;
            if (vk_.createFramebuffer(device_, &fbci, nullptr, &swap_framebuffers_[i]) != VK_SUCCESS) {
                return false;
            }
        }

        for (VkSemaphore s : render_done_sems_) {
            if (s) vk_.destroySemaphore(device_, s, nullptr);
        }
        render_done_sems_.assign(swap_images_.size(), VK_NULL_HANDLE);
        VkSemaphoreCreateInfo sem_ci{ VK_STRUCTURE_TYPE_SEMAPHORE_CREATE_INFO, nullptr, 0 };
        for (size_t i = 0; i < swap_images_.size(); ++i) {
            if (vk_.createSemaphore(device_, &sem_ci, nullptr, &render_done_sems_[i]) != VK_SUCCESS) {
                return false;
            }
        }
        return true;
    }

    void destroy_slot_staging_locked(FrameSlot& slot) {
        if (slot.mapped_ptr && slot.staging_mem && vk_.unmapMemory) {
            vk_.unmapMemory(device_, slot.staging_mem);
            slot.mapped_ptr = nullptr;
        }
        if (slot.staging_buf && vk_.destroyBuffer) { vk_.destroyBuffer(device_, slot.staging_buf, nullptr); slot.staging_buf = VK_NULL_HANDLE; }
        if (slot.staging_mem && vk_.freeMemory) { vk_.freeMemory(device_, slot.staging_mem, nullptr); slot.staging_mem = VK_NULL_HANDLE; }
        slot.staging_bytes = 0;
    }

    void destroy_offscreen_locked(OffscreenTarget& t) {
        if (t.fb && vk_.destroyFramebuffer) { vk_.destroyFramebuffer(device_, t.fb, nullptr); t.fb = VK_NULL_HANDLE; }
        if (t.view && vk_.destroyImageView) { vk_.destroyImageView(device_, t.view, nullptr); t.view = VK_NULL_HANDLE; }
        if (t.img && vk_.destroyImage) { vk_.destroyImage(device_, t.img, nullptr); t.img = VK_NULL_HANDLE; }
        if (t.mem && vk_.freeMemory) { vk_.freeMemory(device_, t.mem, nullptr); t.mem = VK_NULL_HANDLE; }
        t.w = t.h = 0;
        t.layout = VK_IMAGE_LAYOUT_UNDEFINED;
    }

    void destroy_locked() {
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
        if (vk_.lib) { dlclose(vk_.lib); vk_.lib = nullptr; }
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

    std::mutex mu_;
    VkFuncs vk_{};
    ANativeWindow* window_ = nullptr;
    VkInstance instance_ = VK_NULL_HANDLE;
    VkSurfaceKHR surface_ = VK_NULL_HANDLE;
    VkPhysicalDevice phys_ = VK_NULL_HANDLE;
    VkPhysicalDeviceMemoryProperties mem_props_{};
    VkDevice device_ = VK_NULL_HANDLE;
    VkQueue queue_ = VK_NULL_HANDLE;
    uint32_t queue_family_ = UINT32_MAX;
    uint32_t vendor_id_ = 0;
    uint32_t device_id_ = 0;
    uint32_t driver_ver_ = 0;

    VkSwapchainKHR swapchain_ = VK_NULL_HANDLE;
    VkFormat swap_format_ = VK_FORMAT_R8G8B8A8_UNORM;
    VkExtent2D swap_extent_{};
    std::vector<VkImage> swap_images_;
    std::vector<VkImageView> swap_views_;
    std::vector<VkFramebuffer> swap_framebuffers_;
    VkCommandPool cmd_pool_ = VK_NULL_HANDLE;
    std::array<FrameSlot, kFramesInFlight> frames_{};
    uint32_t frame_idx_ = 0;
    std::vector<VkSemaphore> render_done_sems_;

    VkPipelineCache pipeline_cache_ = VK_NULL_HANDLE;
    VkSampler nearest_sampler_ = VK_NULL_HANDLE;
    VkSampler linear_sampler_ = VK_NULL_HANDLE;
    VkDescriptorSetLayout ds_layout_ = VK_NULL_HANDLE;
    VkDescriptorSetLayout present_ds_layout_ = VK_NULL_HANDLE;
    VkDescriptorPool ds_pool_ = VK_NULL_HANDLE;
    std::array<std::array<VkDescriptorSet, 4>, kFramesInFlight> ds_sets_{};
    std::array<VkDescriptorSet, kFramesInFlight> present_ds_sets_{};
    VkPipelineLayout pipe_layout_ = VK_NULL_HANDLE;
    VkPipelineLayout present_pipe_layout_ = VK_NULL_HANDLE;
    VkRenderPass offscreen_rp_ = VK_NULL_HANDLE;
    VkRenderPass present_rp_ = VK_NULL_HANDLE;
    VkPipeline present_pipe_ = VK_NULL_HANDLE;
    VkFormat present_pipe_fmt_ = VK_FORMAT_UNDEFINED;
    VkPipeline fg_pipe_ = VK_NULL_HANDLE;
    VkPipeline easu_pipe_ = VK_NULL_HANDLE;
    VkPipeline temporal_pipe_ = VK_NULL_HANDLE;
    VkPipeline rcas_pipe_ = VK_NULL_HANDLE;
    VkPipeline depth3d_pipe_ = VK_NULL_HANDLE;
    bool gpu_post_ready_ = false;

    OffscreenTarget raw_targets_[2]{};
    OffscreenTarget fg_target_{};
    OffscreenTarget fsr_stage1_target_{};
    OffscreenTarget fsr_history_target_{};
    OffscreenTarget fsr_rcas_target_{};
    OffscreenTarget depth_target_{};
    OffscreenTarget shader_out_target_{};

    std::vector<uint32_t> raw_mirror_[2];
    bool raw_valid_[2] = {false, false};
    int cur_raw_ = 0;
    int cached_w_ = 0, cached_h_ = 0;
    uint64_t last_uploaded_seq_ = 0;
    bool fsr3_history_valid_ = false;
    int fsr3_frame_idx_ = 0;

    bool ready_ = false;
    bool need_recreate_ = false;
    bool probed_once_ = false;
    bool probe_ok_ = false;
    std::string probed_driver_path_;
    std::string device_name_;
    int surface_w_ = 0;
    int surface_h_ = 0;
    VkSurfaceTransformFlagBitsKHR swap_pre_transform_ = VK_SURFACE_TRANSFORM_IDENTITY_BIT_KHR;
    VkSurfaceTransformFlagBitsKHR swap_current_transform_ = VK_SURFACE_TRANSFORM_IDENTITY_BIT_KHR;
    std::string device_api_ver_;
    std::string instance_api_ver_;
};

static VulkanRenderer g_vk;

} // namespace

void vk_set_cache_dir(const std::string& cache_dir) {
    std::lock_guard<std::mutex> lk(g_cache_dir_mu);
    g_cache_dir = cache_dir;
}

bool vk_probe_info(std::string& out_device_name,
                   std::string& out_device_api_ver,
                   std::string& out_instance_api_ver,
                   const std::string& custom_driver_path,
                   const std::string& native_lib_dir,
                   const std::string& tmp_dir) {
    return g_vk.probe_info(out_device_name, out_device_api_ver, out_instance_api_ver,
                           custom_driver_path, native_lib_dir, tmp_dir);
}

bool vk_probe_support(std::string& device_name) {
    std::string dev_ver, inst_ver;
    return vk_probe_info(device_name, dev_ver, inst_ver, "", "", "");
}

bool vk_init(ANativeWindow* window,
             const std::string& custom_driver_path,
             const std::string& native_lib_dir,
             const std::string& tmp_dir) {
    return g_vk.init(window, custom_driver_path, native_lib_dir, tmp_dir);
}

void vk_resize(int w, int h) { g_vk.resize(w, h); }

bool vk_render(const uint32_t* rgba, int w, int h,
               int vp_x, int vp_y, int vp_w, int vp_h,
               int display_mode, int rotation_deg,
               float ghosting, float cc_strength,
               bool is_grayscale, bool integer_scaling) {
    return g_vk.render(rgba, w, h, vp_x, vp_y, vp_w, vp_h, display_mode, rotation_deg,
                       ghosting, cc_strength, is_grayscale, integer_scaling);
}

void vk_destroy() { g_vk.destroy(); }

std::string vk_device_name() { return g_vk.device_name(); }

} // namespace storm

#endif // ANDROID
