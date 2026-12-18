#ifdef ANDROID

#include "storm_vulkan_internal.hpp"
#include <algorithm>
#include <cmath>

namespace storm {
namespace vk_detail {

bool VulkanRenderer::render(const uint32_t* rgba, int w, int h,
                            int vp_x, int vp_y, int vp_w, int vp_h,
                            int display_mode, int rotation_deg,
                            float ghosting, float cc_strength,
                            bool is_grayscale, bool integer_scaling) {
    std::lock_guard<std::mutex> lock(mu_);
    if (!ready_ || !rgba || w <= 0 || h <= 0 || vp_w <= 0 || vp_h <= 0) return false;

    if (need_recreate_) {
        if (window_ && (ANativeWindow_getWidth(window_) <= 0 || ANativeWindow_getHeight(window_) <= 0)) {
            return true;
        }
        if (!recreate_swapchain_locked()) return false;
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
    if (wf == VK_TIMEOUT) return true;
    if (wf == VK_ERROR_DEVICE_LOST) { ready_ = false; return false; }
    if (wf != VK_SUCCESS) { need_recreate_ = true; return false; }

    const PostProcessParams post = get_post_process_params();
    const bool fg_midpoint = post.frame_gen_enabled &&
                             post.frame_gen_alpha > 0.01f &&
                             post.frame_gen_alpha < 0.99f;

    const uint64_t cur_seq = pp_get_frame_seq();
    const size_t raw_count = static_cast<size_t>(w) * static_cast<size_t>(h);
    const size_t frame_bytes = raw_count * 4;

    if (!ensure_raw_images_locked(static_cast<uint32_t>(w), static_cast<uint32_t>(h))) return false;
    if (!ensure_staging_locked(slot, frame_bytes)) return false;

    const bool size_changed = (cached_w_ != w || cached_h_ != h || raw_mirror_[0].size() != raw_count);
    bool upload_needed = size_changed || (last_uploaded_seq_ != cur_seq) || !raw_valid_[cur_raw_];
    if (size_changed) {
        raw_mirror_[0].assign(rgba, rgba + raw_count);
        raw_mirror_[1].assign(rgba, rgba + raw_count);
        cached_w_ = w;
        cached_h_ = h;
        cur_raw_ = 0;
        raw_valid_[0] = raw_valid_[1] = false;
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
                if (!row_dirty && off < row_bytes && std::memcmp(nr + off, orow + off, row_bytes - off) != 0) {
                    row_dirty = true;
                }
                if (row_dirty) {
                    if (y < dirty_min_y) dirty_min_y = y;
                    dirty_max_y = y;
                }
            }
            if (dirty_max_y < dirty_min_y) upload_needed = false;
        }

        if (upload_needed) {
            if (full_upload) { dirty_min_y = 0; dirty_max_y = h - 1; }
            const size_t row_bytes = static_cast<size_t>(w) * 4;
            const size_t copy_offset = static_cast<size_t>(dirty_min_y) * row_bytes;
            const size_t copy_bytes = static_cast<size_t>(dirty_max_y - dirty_min_y + 1) * row_bytes;
            std::memcpy(reinterpret_cast<uint8_t*>(raw_mirror_[cur_raw_].data()) + copy_offset,
                        reinterpret_cast<const uint8_t*>(rgba) + copy_offset, copy_bytes);
            if (slot.mapped_ptr) {
                std::memcpy(slot.mapped_ptr, reinterpret_cast<const uint8_t*>(rgba) + copy_offset, copy_bytes);
            }
        }
    }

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
    const int eff_fsr = (!librashader_has_preset() && can_gpu_post && (raw_fsr == 1 || raw_fsr == 2)) ? raw_fsr : 0;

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
        if (stage_pipe_ok && ensure_fsr_targets_locked(fsr_st_w, fsr_st_h, need_hist)) run_fsr_gpu = true;
    }

    const bool want_librashader = !run_fsr_gpu && librashader_has_preset() &&
                                  ensure_offscreen_locked(shader_out_target_, dst_w, dst_h);

    uint32_t d3_in_w = static_cast<uint32_t>(w), d3_in_h = static_cast<uint32_t>(h);
    if (run_fsr_gpu) { d3_in_w = fsr_st_w; d3_in_h = fsr_st_h; }
    else if (want_librashader) { d3_in_w = dst_w; d3_in_h = dst_h; }

    const uint32_t d3_out_w = (post.depth_3d_mode == 3 && d3_in_w < 384u) ? (d3_in_w * 2u) : d3_in_w;
    const uint32_t d3_out_h = d3_in_h;
    const bool want_depth3d = can_gpu_post && (post.depth_3d_mode != 0) && depth3d_pipe_ != VK_NULL_HANDLE &&
                              ensure_offscreen_locked(depth_target_, d3_out_w, d3_out_h);

    uint32_t img_idx = 0;
    VkResult acq = vk_.acquireNextImageKHR(device_, swapchain_, 50000000ULL, slot.img_avail, VK_NULL_HANDLE, &img_idx);
    if (acq == VK_TIMEOUT) return true;
    if (acq == VK_ERROR_OUT_OF_DATE_KHR) { need_recreate_ = true; return true; }
    if (acq == VK_ERROR_SURFACE_LOST_KHR || acq == VK_ERROR_DEVICE_LOST) { ready_ = false; return false; }
    if (acq != VK_SUCCESS && acq != VK_SUBOPTIMAL_KHR) return false;
    if (img_idx >= swap_images_.size() || img_idx >= swap_framebuffers_.size() || img_idx >= render_done_sems_.size()) {
        recreate_frame_img_avail_locked(slot);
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
                         VK_ACCESS_SHADER_READ_BIT | VK_ACCESS_TRANSFER_READ_BIT, VK_ACCESS_TRANSFER_WRITE_BIT,
                         VK_PIPELINE_STAGE_FRAGMENT_SHADER_BIT | VK_PIPELINE_STAGE_TRANSFER_BIT, VK_PIPELINE_STAGE_TRANSFER_BIT);
        VkBufferImageCopy region{};
        region.imageSubresource = { VK_IMAGE_ASPECT_COLOR_BIT, 0, 0, 1 };
        region.imageOffset = { 0, dirty_min_y, 0 };
        region.imageExtent = { static_cast<uint32_t>(w), dirty_h, 1 };
        vk_.cmdCopyBufferToImage(slot.cmd, slot.staging_buf, raw_targets_[cur_raw_].img,
                                 VK_IMAGE_LAYOUT_TRANSFER_DST_OPTIMAL, 1, &region);
        raw_targets_[cur_raw_].layout = VK_IMAGE_LAYOUT_TRANSFER_DST_OPTIMAL;
        raw_valid_[cur_raw_] = true;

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
            epc.v0[0] = static_cast<float>(w); epc.v0[1] = static_cast<float>(h);
            epc.v0[2] = 1.0f / static_cast<float>(w); epc.v0[3] = 1.0f / static_cast<float>(h);
            record_fullscreen_pass(slot.cmd, easu_pipe_, fsr_stage1_target_,
                                   active_src->view, raw_targets_[prev_raw].view, raw_targets_[prev_raw].view,
                                   false, epc, 1);
            fsr_stage1_target_.layout = VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL;
        } else {
            ensure_layout(fsr_history_target_, VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL,
                          VK_ACCESS_SHADER_READ_BIT, VK_PIPELINE_STAGE_FRAGMENT_SHADER_BIT);
            // Zero subpixel jitter for crisp 2D text/HUD (N64-027)
            PushConstantsData tpc{};
            tpc.v0[0] = static_cast<float>(w); tpc.v0[1] = static_cast<float>(h);
            tpc.v0[2] = 1.0f / static_cast<float>(w); tpc.v0[3] = 1.0f / static_cast<float>(h);
            tpc.v1[2] = fsr3_history_valid_ ? 0.0f : 1.0f;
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
        rpc.v1[0] = 1.0f; rpc.v1[3] = 2.2f;
        rpc.v2[1] = 1.0f; rpc.v3[2] = 1.0f;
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
    si.waitSemaphoreCount = 1; si.pWaitSemaphores = &slot.img_avail;
    si.pWaitDstStageMask = &wait_stage;
    si.commandBufferCount = 1; si.pCommandBuffers = &slot.cmd;
    si.signalSemaphoreCount = 1; si.pSignalSemaphores = &render_done;

    vk_.resetFences(device_, 1, &slot.in_flight);
    VkResult sr = vk_.queueSubmit(queue_, 1, &si, slot.in_flight);
    if (sr != VK_SUCCESS) {
        recreate_frame_img_avail_locked(slot);
        if (slot.in_flight) { vk_.destroyFence(device_, slot.in_flight, nullptr); slot.in_flight = VK_NULL_HANDLE; }
        VkFenceCreateInfo fence_ci{ VK_STRUCTURE_TYPE_FENCE_CREATE_INFO, nullptr, VK_FENCE_CREATE_SIGNALED_BIT };
        vk_.createFence(device_, &fence_ci, nullptr, &slot.in_flight);
        if (sr == VK_ERROR_DEVICE_LOST || sr == VK_ERROR_SURFACE_LOST_KHR) ready_ = false;
        else need_recreate_ = true;
        return false;
    }

    VkPresentInfoKHR pi{};
    pi.sType = VK_STRUCTURE_TYPE_PRESENT_INFO_KHR;
    pi.waitSemaphoreCount = 1; pi.pWaitSemaphores = &render_done;
    pi.swapchainCount = 1; pi.pSwapchains = &swapchain_;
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

} // namespace vk_detail

static vk_detail::VulkanRenderer g_vk;

void vk_set_cache_dir(const std::string& cache_dir) {
    std::lock_guard<std::mutex> lk(vk_detail::g_cache_dir_mu);
    vk_detail::g_cache_dir = cache_dir;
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
