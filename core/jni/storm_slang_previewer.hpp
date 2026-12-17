#ifndef STORM_SLANG_PREVIEWER_HPP
#define STORM_SLANG_PREVIEWER_HPP

#include <cstdint>
#include <mutex>
#include <string>
#include <vector>

#ifdef ANDROID
#include <EGL/egl.h>
#include <GLES3/gl3.h>
#include "storm_librashader.hpp"
#endif

namespace storm {

class StormOffscreenSlangPreviewer {
public:
    StormOffscreenSlangPreviewer() = default;
    ~StormOffscreenSlangPreviewer();

    StormOffscreenSlangPreviewer(const StormOffscreenSlangPreviewer&) = delete;
    StormOffscreenSlangPreviewer& operator=(const StormOffscreenSlangPreviewer&) = delete;

    static StormOffscreenSlangPreviewer& instance();

    bool render(const int32_t* src_argb, int src_w, int src_h,
                const std::string& preset_path,
                int32_t* dst_argb, int dst_w, int dst_h,
                int color_correction_mode);

    void release();

private:
#ifdef ANDROID
    bool ensure_egl_locked();
    void destroy_gl_objects_locked();
    void destroy_egl_locked();

    EGLDisplay dpy_ = EGL_NO_DISPLAY;
    EGLConfig cfg_ = nullptr;
    EGLSurface surface_ = EGL_NO_SURFACE;
    EGLContext ctx_ = EGL_NO_CONTEXT;

    GLuint src_tex_ = 0;
    GLuint dst_tex_ = 0;
    GLuint dst_fbo_ = 0;
    int src_tex_w_ = 0;
    int src_tex_h_ = 0;
    int dst_tex_w_ = 0;
    int dst_tex_h_ = 0;

    StormLibraShader shader_;
    std::string failed_preset_;
    uint64_t frame_counter_ = 0;

    std::vector<uint32_t> rgba_in_;
    std::vector<uint32_t> rgba_out_;
#endif
    std::mutex mu_;
};

} // namespace storm

#endif // STORM_SLANG_PREVIEWER_HPP
