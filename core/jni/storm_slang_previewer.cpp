#ifdef ANDROID

#include "storm_slang_previewer.hpp"
#include "storm_n64_core.h"
#include <android/log.h>

#include <algorithm>
#include <cstring>

#ifndef EGL_OPENGL_ES3_BIT
#define EGL_OPENGL_ES3_BIT 0x0040
#endif

#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, "StormSlangPreview", __VA_ARGS__)

namespace storm {

namespace {

class EglContextGuard {
public:
    EglContextGuard(EGLDisplay target_dpy, EGLSurface target_surf, EGLContext target_ctx)
        : target_dpy_(target_dpy) {
        prev_dpy_ = eglGetCurrentDisplay();
        prev_draw_ = eglGetCurrentSurface(EGL_DRAW);
        prev_read_ = eglGetCurrentSurface(EGL_READ);
        prev_ctx_ = eglGetCurrentContext();
        if (target_dpy_ != EGL_NO_DISPLAY && target_surf != EGL_NO_SURFACE && target_ctx != EGL_NO_CONTEXT) {
            if (prev_dpy_ == target_dpy_ && prev_ctx_ == target_ctx &&
                prev_draw_ == target_surf && prev_read_ == target_surf) {
                active_ = true;
            } else {
                active_ = (eglMakeCurrent(target_dpy_, target_surf, target_surf, target_ctx) == EGL_TRUE);
                need_restore_ = active_;
            }
        }
    }

    ~EglContextGuard() {
        if (!need_restore_) return;
        if (prev_dpy_ != EGL_NO_DISPLAY && prev_ctx_ != EGL_NO_CONTEXT) {
            eglMakeCurrent(prev_dpy_, prev_draw_, prev_read_, prev_ctx_);
        } else if (target_dpy_ != EGL_NO_DISPLAY) {
            eglMakeCurrent(target_dpy_, EGL_NO_SURFACE, EGL_NO_SURFACE, EGL_NO_CONTEXT);
        }
    }

    bool ok() const { return active_; }

private:
    EGLDisplay target_dpy_ = EGL_NO_DISPLAY;
    EGLDisplay prev_dpy_ = EGL_NO_DISPLAY;
    EGLSurface prev_draw_ = EGL_NO_SURFACE;
    EGLSurface prev_read_ = EGL_NO_SURFACE;
    EGLContext prev_ctx_ = EGL_NO_CONTEXT;
    bool active_ = false;
    bool need_restore_ = false;
};

} // namespace

StormOffscreenSlangPreviewer& StormOffscreenSlangPreviewer::instance() {
    static StormOffscreenSlangPreviewer inst;
    return inst;
}

StormOffscreenSlangPreviewer::~StormOffscreenSlangPreviewer() {
    release();
}

bool StormOffscreenSlangPreviewer::ensure_egl_locked() {
    if (dpy_ != EGL_NO_DISPLAY && surface_ != EGL_NO_SURFACE && ctx_ != EGL_NO_CONTEXT) {
        return true;
    }

    dpy_ = eglGetDisplay(EGL_DEFAULT_DISPLAY);
    if (dpy_ == EGL_NO_DISPLAY) {
        LOGE("eglGetDisplay failed");
        return false;
    }

    EGLint major = 0, minor = 0;
    if (!eglInitialize(dpy_, &major, &minor)) {
        LOGE("eglInitialize failed (err=0x%x)", eglGetError());
        dpy_ = EGL_NO_DISPLAY;
        return false;
    }

    const EGLint attribs_es3[] = {
        EGL_SURFACE_TYPE, EGL_PBUFFER_BIT,
        EGL_RENDERABLE_TYPE, EGL_OPENGL_ES3_BIT,
        EGL_RED_SIZE, 8, EGL_GREEN_SIZE, 8, EGL_BLUE_SIZE, 8, EGL_ALPHA_SIZE, 8,
        EGL_NONE
    };
    const EGLint attribs_es2[] = {
        EGL_SURFACE_TYPE, EGL_PBUFFER_BIT,
        EGL_RENDERABLE_TYPE, EGL_OPENGL_ES2_BIT,
        EGL_RED_SIZE, 8, EGL_GREEN_SIZE, 8, EGL_BLUE_SIZE, 8, EGL_ALPHA_SIZE, 8,
        EGL_NONE
    };

    EGLint num_cfg = 0;
    if (!eglChooseConfig(dpy_, attribs_es3, &cfg_, 1, &num_cfg) || num_cfg < 1) {
        num_cfg = 0;
        if (!eglChooseConfig(dpy_, attribs_es2, &cfg_, 1, &num_cfg) || num_cfg < 1) {
            LOGE("eglChooseConfig failed for PBuffer");
            destroy_egl_locked();
            return false;
        }
    }

    const EGLint pbuf_attribs[] = { EGL_WIDTH, 1, EGL_HEIGHT, 1, EGL_NONE };
    surface_ = eglCreatePbufferSurface(dpy_, cfg_, pbuf_attribs);
    if (surface_ == EGL_NO_SURFACE) {
        LOGE("eglCreatePbufferSurface failed (err=0x%x)", eglGetError());
        destroy_egl_locked();
        return false;
    }

    const EGLint ctx_attribs[] = { EGL_CONTEXT_CLIENT_VERSION, 3, EGL_NONE };
    ctx_ = eglCreateContext(dpy_, cfg_, EGL_NO_CONTEXT, ctx_attribs);
    if (ctx_ == EGL_NO_CONTEXT) {
        LOGE("eglCreateContext(ES3) failed (err=0x%x)", eglGetError());
        destroy_egl_locked();
        return false;
    }

    return true;
}

void StormOffscreenSlangPreviewer::destroy_gl_objects_locked() {
    shader_.reset_gl_chain();
    if (dst_fbo_) { glDeleteFramebuffers(1, &dst_fbo_); dst_fbo_ = 0; }
    if (src_tex_) { glDeleteTextures(1, &src_tex_); src_tex_ = 0; }
    if (dst_tex_) { glDeleteTextures(1, &dst_tex_); dst_tex_ = 0; }
    src_tex_w_ = src_tex_h_ = 0;
    dst_tex_w_ = dst_tex_h_ = 0;
    frame_counter_ = 0;
}

void StormOffscreenSlangPreviewer::destroy_egl_locked() {
    if (dpy_ != EGL_NO_DISPLAY) {
        if (surface_ != EGL_NO_SURFACE) {
            eglDestroySurface(dpy_, surface_);
            surface_ = EGL_NO_SURFACE;
        }
        if (ctx_ != EGL_NO_CONTEXT) {
            eglDestroyContext(dpy_, ctx_);
            ctx_ = EGL_NO_CONTEXT;
        }
    }
    cfg_ = nullptr;
    dpy_ = EGL_NO_DISPLAY;
}

void StormOffscreenSlangPreviewer::release() {
    std::lock_guard<std::mutex> lock(mu_);
    if (dpy_ != EGL_NO_DISPLAY && surface_ != EGL_NO_SURFACE && ctx_ != EGL_NO_CONTEXT) {
        EglContextGuard guard(dpy_, surface_, ctx_);
        if (guard.ok()) {
            destroy_gl_objects_locked();
        }
    }
    destroy_egl_locked();
    failed_preset_.clear();
    rgba_in_.clear();
    rgba_out_.clear();
}

bool StormOffscreenSlangPreviewer::render(const int32_t* src_argb, int src_w, int src_h,
                                          const std::string& preset_path,
                                          int32_t* dst_argb, int dst_w, int dst_h,
                                          int color_correction_mode) {
    std::lock_guard<std::mutex> lock(mu_);
    if (!src_argb || !dst_argb || src_w <= 0 || src_h <= 0 || dst_w <= 0 || dst_h <= 0 || preset_path.empty()) {
        return false;
    }
    if (failed_preset_ == preset_path) return false;
    if (!StormLibraShader::is_available()) return false;
    if (!ensure_egl_locked()) return false;

    EglContextGuard guard(dpy_, surface_, ctx_);
    if (!guard.ok()) return false;

    const size_t src_count = static_cast<size_t>(src_w) * static_cast<size_t>(src_h);
    rgba_in_.resize(src_count);
    for (size_t i = 0; i < src_count; ++i) {
        const uint32_t argb = static_cast<uint32_t>(src_argb[i]);
        rgba_in_[i] = (argb & 0xFF00FF00u) | ((argb & 0x00FF0000u) >> 16) | ((argb & 0x000000FFu) << 16);
    }

    if (!src_tex_) glGenTextures(1, &src_tex_);
    glActiveTexture(GL_TEXTURE0);
    glBindTexture(GL_TEXTURE_2D, src_tex_);
    if (src_tex_w_ != src_w || src_tex_h_ != src_h) {
        glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA8, src_w, src_h, 0, GL_RGBA, GL_UNSIGNED_BYTE, rgba_in_.data());
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_NEAREST);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_NEAREST);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_BASE_LEVEL, 0);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAX_LEVEL, 0);
        src_tex_w_ = src_w;
        src_tex_h_ = src_h;
    } else {
        glTexSubImage2D(GL_TEXTURE_2D, 0, 0, 0, src_w, src_h, GL_RGBA, GL_UNSIGNED_BYTE, rgba_in_.data());
    }

    if (!dst_fbo_) glGenFramebuffers(1, &dst_fbo_);
    if (!dst_tex_) glGenTextures(1, &dst_tex_);
    if (dst_tex_w_ != dst_w || dst_tex_h_ != dst_h) {
        glBindTexture(GL_TEXTURE_2D, dst_tex_);
        glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA8, dst_w, dst_h, 0, GL_RGBA, GL_UNSIGNED_BYTE, nullptr);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_BASE_LEVEL, 0);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAX_LEVEL, 0);
        glBindFramebuffer(GL_FRAMEBUFFER, dst_fbo_);
        glFramebufferTexture2D(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, dst_tex_, 0);
        if (glCheckFramebufferStatus(GL_FRAMEBUFFER) != GL_FRAMEBUFFER_COMPLETE) {
            LOGE("Offscreen FBO incomplete for %dx%d", dst_w, dst_h);
            glBindFramebuffer(GL_FRAMEBUFFER, 0);
            return false;
        }
        glBindFramebuffer(GL_FRAMEBUFFER, 0);
        dst_tex_w_ = dst_w;
        dst_tex_h_ = dst_h;
    }

    std::string status;
    if (!shader_.has_chain() || shader_.active_preset() != preset_path) {
        shader_.reset_gl_chain();
        frame_counter_ = 0;
        if (!shader_.create_gl_chain(preset_path, status)) {
            failed_preset_ = preset_path;
            shader_.reset_gl_chain();
            return false;
        }
    }

    // Run 2 warmup frames when initializing a chain so temporal/history shaders populate OriginalHistory1 cleanly
    const int runs = (frame_counter_ == 0) ? 2 : 1;
    bool ran_ok = true;
    for (int r = 0; r < runs; ++r) {
        ++frame_counter_;
        if (!shader_.run_gl_chain(src_tex_, static_cast<uint32_t>(src_w), static_cast<uint32_t>(src_h),
                                  dst_tex_, static_cast<uint32_t>(dst_w), static_cast<uint32_t>(dst_h),
                                  frame_counter_, 0, 60.0f, status)) {
            ran_ok = false;
            break;
        }
    }
    if (!ran_ok) {
        failed_preset_ = preset_path;
        shader_.reset_gl_chain();
        return false;
    }

    const size_t dst_count = static_cast<size_t>(dst_w) * static_cast<size_t>(dst_h);
    rgba_out_.resize(dst_count);
    glBindFramebuffer(GL_READ_FRAMEBUFFER, dst_fbo_);
    glPixelStorei(GL_PACK_ALIGNMENT, 4);
    glReadPixels(0, 0, dst_w, dst_h, GL_RGBA, GL_UNSIGNED_BYTE, rgba_out_.data());
    glBindFramebuffer(GL_READ_FRAMEBUFFER, 0);

    for (size_t i = 0; i < dst_count; ++i) {
        const uint32_t px = rgba_out_[i];
        const uint32_t r = px & 0xFFu;
        const uint32_t g = (px >> 8) & 0xFFu;
        const uint32_t b = (px >> 16) & 0xFFu;
        dst_argb[i] = static_cast<int32_t>(0xFF000000u | (r << 16) | (g << 8) | b);
    }

    if (color_correction_mode > 0) {
        storm_n64_render_postprocess_preview(
            dst_argb, dst_w, dst_h,
            STORM_VIDEO_FILTER_NEAREST, color_correction_mode, 1.0f,
            0, 0.0f, 0, 0, 0.0f,
            dst_argb, dst_w, dst_h);
    }

    return true;
}

} // namespace storm

#endif // ANDROID
