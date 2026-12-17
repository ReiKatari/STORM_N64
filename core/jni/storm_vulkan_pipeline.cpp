#ifdef ANDROID

#include "storm_vulkan_internal.hpp"
#include "storm_vk_shaders.hpp"
#include "storm_vk_present_spv.h"
#include <algorithm>
#include <fstream>

namespace storm {
namespace vk_detail {

uint32_t VulkanRenderer::find_mem_type(uint32_t bits, VkMemoryPropertyFlags flags) {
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
            if (bits & (1u << i)) return i;
        }
    }
    return UINT32_MAX;
}

void VulkanRenderer::transition_image(VkCommandBuffer cmd, VkImage img, VkImageLayout old_l, VkImageLayout new_l,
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

std::string VulkanRenderer::pipeline_cache_file_path() const {
    std::lock_guard<std::mutex> lk(g_cache_dir_mu);
    if (g_cache_dir.empty()) return {};
    const auto& pp = post_process_state();
    char settings[96];
    std::snprintf(settings, sizeof(settings), "vk:ptr=%zu:fsr=%d:%d:fg=%d:d3d=%d",
                  sizeof(void*),
                  pp.fsr_mode.load(std::memory_order_relaxed),
                  pp.fsr_quality.load(std::memory_order_relaxed),
                  pp.frame_gen_enabled.load(std::memory_order_relaxed) ? 1 : 0,
                  pp.depth_3d_mode.load(std::memory_order_relaxed));
    uint64_t sh = 14695981039346656037ULL;
    for (const unsigned char* p = reinterpret_cast<const unsigned char*>(settings); *p; ++p) {
        sh ^= static_cast<uint64_t>(*p);
        sh *= 1099511628211ULL;
    }
    char buf[144];
    std::snprintf(buf, sizeof(buf), "/vk_pipeline_%04x_%04x_%08x_%016llx.bin",
                  vendor_id_, device_id_, driver_ver_, static_cast<unsigned long long>(sh));
    return g_cache_dir + buf;
}

void VulkanRenderer::save_pipeline_cache_locked() {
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
    if (os.good()) std::rename(tmp.c_str(), path.c_str());
    else std::remove(tmp.c_str());
}

bool VulkanRenderer::init_shared_descriptors_and_samplers_locked() {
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
                    if (!is.read(reinterpret_cast<char*>(init_data.data()), end_pos)) init_data.clear();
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
    if (vk_.createDescriptorSetLayout(device_, &dslci, nullptr, &ds_layout_) != VK_SUCCESS) return false;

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
    if (vk_.createDescriptorSetLayout(device_, &pdslci, nullptr, &present_ds_layout_) != VK_SUCCESS) return false;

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
    if (vk_.createDescriptorPool(device_, &dpci, nullptr, &ds_pool_) != VK_SUCCESS) return false;

    std::array<VkDescriptorSetLayout, kTotalSets> alloc_layouts{};
    for (uint32_t i = 0; i < kOffscreenSetCount; ++i) alloc_layouts[i] = ds_layout_;
    for (uint32_t i = 0; i < kPresentSetCount; ++i) alloc_layouts[kOffscreenSetCount + i] = present_ds_layout_;

    std::array<VkDescriptorSet, kTotalSets> alloc_sets{};
    VkDescriptorSetAllocateInfo dsai{};
    dsai.sType = VK_STRUCTURE_TYPE_DESCRIPTOR_SET_ALLOCATE_INFO;
    dsai.descriptorPool = ds_pool_;
    dsai.descriptorSetCount = kTotalSets;
    dsai.pSetLayouts = alloc_layouts.data();
    if (vk_.allocateDescriptorSets(device_, &dsai, alloc_sets.data()) != VK_SUCCESS) return false;

    for (uint32_t f = 0; f < kFramesInFlight; ++f) {
        for (uint32_t s = 0; s < 4u; ++s) ds_sets_[f][s] = alloc_sets[f * 4u + s];
        present_ds_sets_[f] = alloc_sets[kOffscreenSetCount + f];
    }

    VkPushConstantRange ppcr{ VK_SHADER_STAGE_FRAGMENT_BIT, 0, sizeof(PresentPushConstants) };
    VkPipelineLayoutCreateInfo pplci{};
    pplci.sType = VK_STRUCTURE_TYPE_PIPELINE_LAYOUT_CREATE_INFO;
    pplci.setLayoutCount = 1;
    pplci.pSetLayouts = &present_ds_layout_;
    pplci.pushConstantRangeCount = 1;
    pplci.pPushConstantRanges = &ppcr;
    return vk_.createPipelineLayout(device_, &pplci, nullptr, &present_pipe_layout_) == VK_SUCCESS;
}

bool VulkanRenderer::ensure_present_renderpass_and_pipeline_locked(VkFormat fmt) {
    if (present_rp_ != VK_NULL_HANDLE && present_pipe_ != VK_NULL_HANDLE && present_pipe_fmt_ == fmt) return true;
    if (present_pipe_ != VK_NULL_HANDLE && vk_.destroyPipeline) { vk_.destroyPipeline(device_, present_pipe_, nullptr); present_pipe_ = VK_NULL_HANDLE; }
    if (present_rp_ != VK_NULL_HANDLE && vk_.destroyRenderPass) { vk_.destroyRenderPass(device_, present_rp_, nullptr); present_rp_ = VK_NULL_HANDLE; }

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
    deps[1].dstSubpass = VK_SUBPASS_EXTERNAL;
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
    if (vk_.createRenderPass(device_, &rpci, nullptr, &present_rp_) != VK_SUCCESS) return false;

    auto make_mod = [&](const uint32_t* words, size_t word_count, VkShaderModule& mod) -> bool {
        VkShaderModuleCreateInfo smci{};
        smci.sType = VK_STRUCTURE_TYPE_SHADER_MODULE_CREATE_INFO;
        smci.codeSize = word_count * sizeof(uint32_t);
        smci.pCode = words;
        return vk_.createShaderModule(device_, &smci, nullptr, &mod) == VK_SUCCESS;
    };

    VkShaderModule vert_mod = VK_NULL_HANDLE, frag_mod = VK_NULL_HANDLE;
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
    vp.viewportCount = 1; vp.scissorCount = 1;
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
    cb.attachmentCount = 1; cb.pAttachments = &cba;
    VkDynamicState dyn_states[2] = { VK_DYNAMIC_STATE_VIEWPORT, VK_DYNAMIC_STATE_SCISSOR };
    VkPipelineDynamicStateCreateInfo dyn{ VK_STRUCTURE_TYPE_PIPELINE_DYNAMIC_STATE_CREATE_INFO };
    dyn.dynamicStateCount = 2; dyn.pDynamicStates = dyn_states;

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

    VkResult pres = vk_.createGraphicsPipelines(device_, pipeline_cache_, 1, &gpci, nullptr, &present_pipe_);
    if ((pres != VK_SUCCESS || present_pipe_ == VK_NULL_HANDLE) && pipeline_cache_ != VK_NULL_HANDLE) {
        pres = vk_.createGraphicsPipelines(device_, VK_NULL_HANDLE, 1, &gpci, nullptr, &present_pipe_);
    }
    vk_.destroyShaderModule(device_, vert_mod, nullptr);
    vk_.destroyShaderModule(device_, frag_mod, nullptr);
    if (pres != VK_SUCCESS || present_pipe_ == VK_NULL_HANDLE) return false;
    present_pipe_fmt_ = fmt;
    save_pipeline_cache_locked();
    return true;
}

bool VulkanRenderer::init_gpu_postprocess_locked() {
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
    if (vk_.createPipelineLayout(device_, &plci, nullptr, &pipe_layout_) != VK_SUCCESS) return false;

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
    if (vk_.createRenderPass(device_, &rpci, nullptr, &offscreen_rp_) != VK_SUCCESS) return false;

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
        stages[0].stage = VK_SHADER_STAGE_VERTEX_BIT; stages[0].module = vert_mod; stages[0].pName = "main";
        stages[1].sType = VK_STRUCTURE_TYPE_PIPELINE_SHADER_STAGE_CREATE_INFO;
        stages[1].stage = VK_SHADER_STAGE_FRAGMENT_BIT; stages[1].module = frag_mod; stages[1].pName = "main";
        VkPipelineVertexInputStateCreateInfo vi{ VK_STRUCTURE_TYPE_PIPELINE_VERTEX_INPUT_STATE_CREATE_INFO };
        VkPipelineInputAssemblyStateCreateInfo ia{ VK_STRUCTURE_TYPE_PIPELINE_INPUT_ASSEMBLY_STATE_CREATE_INFO };
        ia.topology = VK_PRIMITIVE_TOPOLOGY_TRIANGLE_STRIP;
        VkPipelineViewportStateCreateInfo vp{ VK_STRUCTURE_TYPE_PIPELINE_VIEWPORT_STATE_CREATE_INFO };
        vp.viewportCount = 1; vp.scissorCount = 1;
        VkPipelineRasterizationStateCreateInfo rs{ VK_STRUCTURE_TYPE_PIPELINE_RASTERIZATION_STATE_CREATE_INFO };
        rs.polygonMode = VK_POLYGON_MODE_FILL; rs.cullMode = VK_CULL_MODE_NONE; rs.frontFace = VK_FRONT_FACE_COUNTER_CLOCKWISE; rs.lineWidth = 1.0f;
        VkPipelineMultisampleStateCreateInfo ms{ VK_STRUCTURE_TYPE_PIPELINE_MULTISAMPLE_STATE_CREATE_INFO };
        ms.rasterizationSamples = VK_SAMPLE_COUNT_1_BIT;
        VkPipelineColorBlendAttachmentState cba{};
        cba.colorWriteMask = VK_COLOR_COMPONENT_R_BIT | VK_COLOR_COMPONENT_G_BIT | VK_COLOR_COMPONENT_B_BIT | VK_COLOR_COMPONENT_A_BIT;
        VkPipelineColorBlendStateCreateInfo cb{ VK_STRUCTURE_TYPE_PIPELINE_COLOR_BLEND_STATE_CREATE_INFO };
        cb.attachmentCount = 1; cb.pAttachments = &cba;
        VkDynamicState dyn_states[2] = { VK_DYNAMIC_STATE_VIEWPORT, VK_DYNAMIC_STATE_SCISSOR };
        VkPipelineDynamicStateCreateInfo dyn{ VK_STRUCTURE_TYPE_PIPELINE_DYNAMIC_STATE_CREATE_INFO };
        dyn.dynamicStateCount = 2; dyn.pDynamicStates = dyn_states;
        VkGraphicsPipelineCreateInfo gpci{};
        gpci.sType = VK_STRUCTURE_TYPE_GRAPHICS_PIPELINE_CREATE_INFO;
        gpci.stageCount = 2; gpci.pStages = stages;
        gpci.pVertexInputState = &vi; gpci.pInputAssemblyState = &ia; gpci.pViewportState = &vp;
        gpci.pRasterizationState = &rs; gpci.pMultisampleState = &ms; gpci.pColorBlendState = &cb;
        gpci.pDynamicState = &dyn; gpci.layout = pipe_layout_; gpci.renderPass = offscreen_rp_;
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

void VulkanRenderer::record_fullscreen_pass(VkCommandBuffer cmd, VkPipeline pipe, OffscreenTarget& dst,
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

bool VulkanRenderer::ensure_staging_locked(FrameSlot& slot, VkDeviceSize bytes) {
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

bool VulkanRenderer::ensure_offscreen_locked(OffscreenTarget& t, uint32_t w, uint32_t h) {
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

bool VulkanRenderer::ensure_raw_images_locked(uint32_t w, uint32_t h) {
    return ensure_offscreen_locked(raw_targets_[0], w, h) &&
           ensure_offscreen_locked(raw_targets_[1], w, h);
}

bool VulkanRenderer::ensure_fsr_targets_locked(uint32_t st_w, uint32_t st_h, bool need_history) {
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

} // namespace vk_detail
} // namespace storm

#endif // ANDROID
