#ifndef STORM_VULKAN_INTERNAL_HPP
#define STORM_VULKAN_INTERNAL_HPP

#ifdef ANDROID

#define VK_USE_PLATFORM_ANDROID_KHR 1
#define VK_NO_PROTOTYPES 1
#include <vulkan/vulkan.h>
#include <android/native_window.h>
#include <android/log.h>
#include <dlfcn.h>

#include "storm_n64_core.h"
#include "storm_postprocess.hpp"
#include "storm_compiler.hpp"

#include <array>
#include <cctype>
#include <cstdint>
#include <cstdio>
#include <cstring>
#include <mutex>
#include <string>
#include <vector>

#define VK_LOGI(...) __android_log_print(ANDROID_LOG_INFO, "StormVulkan", __VA_ARGS__)
#define VK_LOGW(...) __android_log_print(ANDROID_LOG_WARN, "StormVulkan", __VA_ARGS__)
#define VK_LOGE(...) __android_log_print(ANDROID_LOG_ERROR, "StormVulkan", __VA_ARGS__)

namespace storm {

bool librashader_has_preset();
bool librashader_apply_vk(VkInstance instance, VkPhysicalDevice phys, VkDevice device, VkQueue queue,
                          PFN_vkGetInstanceProcAddr vk_entry, VkCommandBuffer cmd,
                          VkImage src_img, VkFormat src_fmt, uint32_t src_w, uint32_t src_h,
                          VkImage dst_img, VkFormat dst_fmt, uint32_t dst_w, uint32_t dst_h,
                          uint32_t frames_in_flight, int rotation_deg);
void librashader_reset_vk();

namespace vk_detail {

constexpr uint32_t kFramesInFlight = 2;

inline bool contains_ci(const std::string& haystack, const char* needle) {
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

inline void split_dir_and_file(const std::string& full_path, std::string& out_dir, std::string& out_name) {
    const auto slash = full_path.find_last_of('/');
    if (slash == std::string::npos) {
        out_dir.clear();
        out_name = full_path;
    } else {
        out_dir = full_path.substr(0, slash + 1);
        out_name = full_path.substr(slash + 1);
    }
}

inline std::string format_vk_version(uint32_t ver) {
    const uint32_t major = (ver >> 22) & 0x7Fu;
    const uint32_t minor = (ver >> 12) & 0x3FFu;
    const uint32_t patch = ver & 0xFFFu;
    char buf[32];
    std::snprintf(buf, sizeof(buf), "%u.%u.%u", major, minor, patch);
    return buf;
}

inline bool is_a8b8g8r8_pack32(VkFormat fmt) {
    return fmt == VK_FORMAT_A8B8G8R8_UNORM_PACK32 ||
           fmt == VK_FORMAT_A8B8G8R8_SNORM_PACK32 ||
           fmt == VK_FORMAT_A8B8G8R8_USCALED_PACK32 ||
           fmt == VK_FORMAT_A8B8G8R8_SSCALED_PACK32 ||
           fmt == VK_FORMAT_A8B8G8R8_UINT_PACK32 ||
           fmt == VK_FORMAT_A8B8G8R8_SINT_PACK32 ||
           fmt == VK_FORMAT_A8B8G8R8_SRGB_PACK32;
}

inline bool is_srgb_swapchain_format(VkFormat fmt) {
    return fmt == VK_FORMAT_R8G8B8A8_SRGB ||
           fmt == VK_FORMAT_B8G8R8A8_SRGB ||
           fmt == VK_FORMAT_A8B8G8R8_SRGB_PACK32;
}

inline int rank_surface_format(VkFormat fmt) {
    switch (fmt) {
        case VK_FORMAT_R8G8B8A8_UNORM: return 0;
        case VK_FORMAT_B8G8R8A8_UNORM: return 1;
        case VK_FORMAT_R5G6B5_UNORM_PACK16: return 2;
        case VK_FORMAT_R8G8B8A8_SRGB: return 5;
        case VK_FORMAT_B8G8R8A8_SRGB: return 6;
        default: return is_a8b8g8r8_pack32(fmt) ? 100 : 10;
    }
}

extern std::mutex g_cache_dir_mu;
extern std::string g_cache_dir;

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

inline void safe_close_vk_lib(void*& lib, bool is_custom_driver) {
    if (!lib) return;
    // Never dlclose custom Mesa/Turnip/MaliSX2/adrenotools ICDs (background util_queue threads crash if unmapped).
    if (!is_custom_driver) {
        dlclose(lib);
    }
    lib = nullptr;
}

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
    PFN_vkGetPhysicalDeviceProperties2 getPhysicalDeviceProperties2 = nullptr;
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

    static void* try_open_direct_icd(const std::string& driver_path, PFN_vkGetInstanceProcAddr& out_get);
    bool load_library(const std::string& custom_driver_path, const std::string& native_lib_dir, const std::string& tmp_dir);
    bool check_required_instance_extensions() const;
    uint32_t query_instance_version() const;
    bool load_instance(VkInstance inst);
    bool load_device(VkDevice device);
    bool supports_device_extension(VkPhysicalDevice phys, const char* ext_name) const;
    bool supports_device_swapchain(VkPhysicalDevice phys) const;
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
                    const std::string& tmp_dir = "");
    bool init(ANativeWindow* window,
              const std::string& custom_driver_path,
              const std::string& native_lib_dir,
              const std::string& tmp_dir);
    void resize(int w, int h);
    bool render(const uint32_t* rgba, int w, int h,
                int vp_x, int vp_y, int vp_w, int vp_h,
                int display_mode, int rotation_deg,
                float ghosting = 0.0f, float cc_strength = 0.0f,
                bool is_grayscale = false, bool integer_scaling = false);
    void destroy();
    std::string device_name();

private:
    uint32_t find_mem_type(uint32_t bits, VkMemoryPropertyFlags flags);
    void transition_image(VkCommandBuffer cmd, VkImage img, VkImageLayout old_l, VkImageLayout new_l,
                          VkAccessFlags src_acc, VkAccessFlags dst_acc,
                          VkPipelineStageFlags src_stage, VkPipelineStageFlags dst_stage);
    std::string pipeline_cache_file_path() const;
    void save_pipeline_cache_locked();
    bool init_shared_descriptors_and_samplers_locked();
    bool ensure_present_renderpass_and_pipeline_locked(VkFormat fmt);
    bool init_gpu_postprocess_locked();
    void record_fullscreen_pass(VkCommandBuffer cmd, VkPipeline pipe, OffscreenTarget& dst,
                                VkImageView v0, VkImageView v1, VkImageView v2,
                                bool use_linear, const PushConstantsData& pc, size_t set_idx);
    bool ensure_staging_locked(FrameSlot& slot, VkDeviceSize bytes);
    bool ensure_offscreen_locked(OffscreenTarget& t, uint32_t w, uint32_t h);
    bool ensure_raw_images_locked(uint32_t w, uint32_t h);
    bool ensure_fsr_targets_locked(uint32_t st_w, uint32_t st_h, bool need_history);
    void destroy_swapchain_views_and_fbs_locked();
    void recreate_frame_img_avail_locked(FrameSlot& slot);
    bool recreate_swapchain_locked();
    void destroy_slot_staging_locked(FrameSlot& slot);
    void destroy_offscreen_locked(OffscreenTarget& t);
    void destroy_locked();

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
    std::string driver_info_;
    std::string instance_api_ver_;
};

} // namespace vk_detail
} // namespace storm

#endif // ANDROID
#endif // STORM_VULKAN_INTERNAL_HPP
