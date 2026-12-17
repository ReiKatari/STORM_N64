#include "storm_hw_gl.hpp"

#include <algorithm>
#include <cstring>

#ifdef _WIN32
#ifndef WIN32_LEAN_AND_MEAN
#define WIN32_LEAN_AND_MEAN
#endif
#include <windows.h>
#include <GL/gl.h>
#elif defined(__ANDROID__)
#include <EGL/egl.h>
#include <EGL/eglext.h>
#include <GLES3/gl3.h>
#include <GLES2/gl2ext.h>
#include <mutex>
#endif

namespace storm {

namespace {

#ifdef _WIN32
#ifndef APIENTRY
#define APIENTRY __stdcall
#endif
#define GL_FRAMEBUFFER_EXT_C            0x8D40u
#define GL_READ_FRAMEBUFFER_EXT_C       0x8CA8u
#define GL_DRAW_FRAMEBUFFER_EXT_C       0x8CA9u
#define GL_RENDERBUFFER_EXT_C           0x8D41u
#define GL_COLOR_ATTACHMENT0_EXT_C      0x8CE0u
#define GL_DEPTH_ATTACHMENT_EXT_C       0x8D00u
#define GL_STENCIL_ATTACHMENT_EXT_C     0x8D20u
#define GL_DEPTH_STENCIL_ATTACHMENT_C   0x821Au
#define GL_DEPTH24_STENCIL8_C           0x88F0u
#define GL_FRAMEBUFFER_COMPLETE_EXT_C   0x8CD5u
#define GL_CLAMP_TO_EDGE_C              0x812Fu

#define WGL_CONTEXT_MAJOR_VERSION_ARB_C 0x2091
#define WGL_CONTEXT_MINOR_VERSION_ARB_C 0x2092
#define WGL_CONTEXT_PROFILE_MASK_ARB_C  0x9126
#define WGL_CONTEXT_CORE_PROFILE_BIT_C  0x00000001
#define WGL_CONTEXT_COMPAT_BIT_C        0x00000002

using PFN_glGenFramebuffers = void (APIENTRY*)(GLsizei, GLuint*);
using PFN_glDeleteFramebuffers = void (APIENTRY*)(GLsizei, const GLuint*);
using PFN_glBindFramebuffer = void (APIENTRY*)(GLenum, GLuint);
using PFN_glFramebufferTexture2D = void (APIENTRY*)(GLenum, GLenum, GLenum, GLuint, GLint);
using PFN_glFramebufferRenderbuffer = void (APIENTRY*)(GLenum, GLenum, GLenum, GLuint);
using PFN_glCheckFramebufferStatus = GLenum (APIENTRY*)(GLenum);
using PFN_glGenRenderbuffers = void (APIENTRY*)(GLsizei, GLuint*);
using PFN_glDeleteRenderbuffers = void (APIENTRY*)(GLsizei, const GLuint*);
using PFN_glBindRenderbuffer = void (APIENTRY*)(GLenum, GLuint);
using PFN_glRenderbufferStorage = void (APIENTRY*)(GLenum, GLenum, GLsizei, GLsizei);
using PFN_wglCreateContextAttribsARB = HGLRC (WINAPI*)(HDC, HGLRC, const int*);
#endif

} // namespace

struct StormHwGlHost::Impl {
#ifdef _WIN32
    HWND hwnd = nullptr;
    HDC hdc = nullptr;
    HGLRC hglrc = nullptr;
    HMODULE opengl32 = nullptr;

    PFN_glGenFramebuffers glGenFramebuffers = nullptr;
    PFN_glDeleteFramebuffers glDeleteFramebuffers = nullptr;
    PFN_glBindFramebuffer glBindFramebuffer = nullptr;
    PFN_glFramebufferTexture2D glFramebufferTexture2D = nullptr;
    PFN_glFramebufferRenderbuffer glFramebufferRenderbuffer = nullptr;
    PFN_glCheckFramebufferStatus glCheckFramebufferStatus = nullptr;
    PFN_glGenRenderbuffers glGenRenderbuffers = nullptr;
    PFN_glDeleteRenderbuffers glDeleteRenderbuffers = nullptr;
    PFN_glBindRenderbuffer glBindRenderbuffer = nullptr;
    PFN_glRenderbufferStorage glRenderbufferStorage = nullptr;

    bool load_fbo_procs() {
        auto gp = [&](const char* s) -> void* {
            PROC p = wglGetProcAddress(s);
            uintptr_t pv = reinterpret_cast<uintptr_t>(p);
            if (pv == 0 || pv == 1 || pv == 2 || pv == 3 || pv == static_cast<uintptr_t>(-1)) {
                p = opengl32 ? GetProcAddress(opengl32, s) : nullptr;
            }
            return reinterpret_cast<void*>(p);
        };
        glGenFramebuffers = reinterpret_cast<PFN_glGenFramebuffers>(gp("glGenFramebuffers"));
        glDeleteFramebuffers = reinterpret_cast<PFN_glDeleteFramebuffers>(gp("glDeleteFramebuffers"));
        glBindFramebuffer = reinterpret_cast<PFN_glBindFramebuffer>(gp("glBindFramebuffer"));
        glFramebufferTexture2D = reinterpret_cast<PFN_glFramebufferTexture2D>(gp("glFramebufferTexture2D"));
        glFramebufferRenderbuffer = reinterpret_cast<PFN_glFramebufferRenderbuffer>(gp("glFramebufferRenderbuffer"));
        glCheckFramebufferStatus = reinterpret_cast<PFN_glCheckFramebufferStatus>(gp("glCheckFramebufferStatus"));
        glGenRenderbuffers = reinterpret_cast<PFN_glGenRenderbuffers>(gp("glGenRenderbuffers"));
        glDeleteRenderbuffers = reinterpret_cast<PFN_glDeleteRenderbuffers>(gp("glDeleteRenderbuffers"));
        glBindRenderbuffer = reinterpret_cast<PFN_glBindRenderbuffer>(gp("glBindRenderbuffer"));
        glRenderbufferStorage = reinterpret_cast<PFN_glRenderbufferStorage>(gp("glRenderbufferStorage"));
        return glGenFramebuffers && glBindFramebuffer && glFramebufferTexture2D && glCheckFramebufferStatus;
    }
#elif defined(__ANDROID__)
    EGLDisplay display = EGL_NO_DISPLAY;
    EGLSurface surface = EGL_NO_SURFACE;
    EGLContext context = EGL_NO_CONTEXT;
    PFNEGLCREATEIMAGEKHRPROC fn_create_image = nullptr;
    PFNEGLDESTROYIMAGEKHRPROC fn_destroy_image = nullptr;
    PFNEGLCREATESYNCKHRPROC fn_create_sync = nullptr;
    PFNEGLDESTROYSYNCKHRPROC fn_destroy_sync = nullptr;
    PFNEGLWAITSYNCKHRPROC fn_wait_sync = nullptr;
    PFNEGLCLIENTWAITSYNCKHRPROC fn_client_wait_sync = nullptr;
    EGLImageKHR egl_image = EGL_NO_IMAGE_KHR;
    EGLSyncKHR frame_sync = EGL_NO_SYNC_KHR;
    std::mutex image_mu;
    uint32_t pub_w = 0;
    uint32_t pub_h = 0;
    bool pub_bottom_left = true;
    bool has_pub_frame = false;

    void load_egl_exts() {
        fn_create_image = reinterpret_cast<PFNEGLCREATEIMAGEKHRPROC>(eglGetProcAddress("eglCreateImageKHR"));
        fn_destroy_image = reinterpret_cast<PFNEGLDESTROYIMAGEKHRPROC>(eglGetProcAddress("eglDestroyImageKHR"));
        fn_create_sync = reinterpret_cast<PFNEGLCREATESYNCKHRPROC>(eglGetProcAddress("eglCreateSyncKHR"));
        fn_destroy_sync = reinterpret_cast<PFNEGLDESTROYSYNCKHRPROC>(eglGetProcAddress("eglDestroySyncKHR"));
        fn_wait_sync = reinterpret_cast<PFNEGLWAITSYNCKHRPROC>(eglGetProcAddress("eglWaitSyncKHR"));
        fn_client_wait_sync = reinterpret_cast<PFNEGLCLIENTWAITSYNCKHRPROC>(eglGetProcAddress("eglClientWaitSyncKHR"));
    }

    void destroy_egl_image_locked() {
        if (frame_sync != EGL_NO_SYNC_KHR && display != EGL_NO_DISPLAY && fn_destroy_sync) {
            fn_destroy_sync(display, frame_sync);
            frame_sync = EGL_NO_SYNC_KHR;
        }
        if (egl_image != EGL_NO_IMAGE_KHR && display != EGL_NO_DISPLAY && fn_destroy_image) {
            fn_destroy_image(display, egl_image);
            egl_image = EGL_NO_IMAGE_KHR;
        }
        has_pub_frame = false;
    }
#endif
};

bool StormHwGlHost::init(uint32_t hw_context_type, unsigned major, unsigned minor, bool depth, bool stencil) {
    destroy();
    use_depth_ = depth;
    use_stencil_ = stencil;
    impl_ = new Impl();

#ifdef _WIN32
    impl_->opengl32 = LoadLibraryA("opengl32.dll");
    impl_->hwnd = CreateWindowExW(
        0, L"STATIC", L"STORM_HW_GL", WS_POPUP,
        0, 0, 64, 64, nullptr, nullptr, nullptr, nullptr);
    if (!impl_->hwnd) {
        destroy();
        return false;
    }
    impl_->hdc = GetDC(impl_->hwnd);
    if (!impl_->hdc) {
        destroy();
        return false;
    }

    PIXELFORMATDESCRIPTOR pfd{};
    pfd.nSize = sizeof(pfd);
    pfd.nVersion = 1;
    pfd.dwFlags = PFD_DRAW_TO_WINDOW | PFD_SUPPORT_OPENGL | PFD_DOUBLEBUFFER;
    pfd.iPixelType = PFD_TYPE_RGBA;
    pfd.cColorBits = 32;
    pfd.cDepthBits = depth ? 24 : 0;
    pfd.cStencilBits = stencil ? 8 : 0;
    int pf = ChoosePixelFormat(impl_->hdc, &pfd);
    if (pf == 0 || !SetPixelFormat(impl_->hdc, pf, &pfd)) {
        destroy();
        return false;
    }

    HGLRC base_ctx = wglCreateContext(impl_->hdc);
    if (!base_ctx || !wglMakeCurrent(impl_->hdc, base_ctx)) {
        if (base_ctx) wglDeleteContext(base_ctx);
        destroy();
        return false;
    }

    impl_->hglrc = base_ctx;
    // Upgrade to explicit core/compat context if requested (RETRO_HW_CONTEXT_OPENGL_CORE = 3)
    auto create_attribs = reinterpret_cast<PFN_wglCreateContextAttribsARB>(
        wglGetProcAddress("wglCreateContextAttribsARB"));
    if (create_attribs && (hw_context_type == 3 || major >= 3)) {
        int profile = (hw_context_type == 3) ? WGL_CONTEXT_CORE_PROFILE_BIT_C : WGL_CONTEXT_COMPAT_BIT_C;
        int req_maj = (major >= 3) ? static_cast<int>(major) : 3;
        int req_min = (major >= 3) ? static_cast<int>(minor) : 3;
        const int attribs[] = {
            WGL_CONTEXT_MAJOR_VERSION_ARB_C, req_maj,
            WGL_CONTEXT_MINOR_VERSION_ARB_C, req_min,
            WGL_CONTEXT_PROFILE_MASK_ARB_C, profile,
            0
        };
        HGLRC modern = create_attribs(impl_->hdc, nullptr, attribs);
        if (modern) {
            wglMakeCurrent(nullptr, nullptr);
            wglDeleteContext(base_ctx);
            impl_->hglrc = modern;
            if (!wglMakeCurrent(impl_->hdc, impl_->hglrc)) {
                destroy();
                return false;
            }
        }
    }

    if (!impl_->load_fbo_procs()) {
        destroy();
        return false;
    }
    ready_ = true;
    return ensure_fbo(640, 480);

#elif defined(__ANDROID__)
    (void)hw_context_type;
    (void)major;
    (void)minor;
    impl_->display = eglGetDisplay(EGL_DEFAULT_DISPLAY);
    EGLint egl_maj = 0;
    EGLint egl_min = 0;
    if (impl_->display == EGL_NO_DISPLAY || !eglInitialize(impl_->display, &egl_maj, &egl_min)) {
        destroy();
        return false;
    }
    eglBindAPI(EGL_OPENGL_ES_API);

    const char* egl_exts = eglQueryString(impl_->display, EGL_EXTENSIONS);
    const bool has_khr_create_ctx = (egl_maj > 1 || (egl_maj == 1 && egl_min >= 5)) ||
                                    (egl_exts && std::strstr(egl_exts, "EGL_KHR_create_context") != nullptr);
#ifndef EGL_CONTEXT_MAJOR_VERSION_KHR
#define EGL_CONTEXT_MAJOR_VERSION_KHR 0x3098
#endif
#ifndef EGL_CONTEXT_MINOR_VERSION_KHR
#define EGL_CONTEXT_MINOR_VERSION_KHR 0x3099
#endif
#ifndef EGL_OPENGL_ES3_BIT_KHR
#define EGL_OPENGL_ES3_BIT_KHR 0x00000040
#endif

    const EGLint depth_bits = depth ? 24 : 0;
    const EGLint stencil_bits = stencil ? 8 : 0;
    const EGLint cfg_candidates[3][17] = {
        {
            EGL_RENDERABLE_TYPE, EGL_OPENGL_ES3_BIT_KHR,
            EGL_SURFACE_TYPE, EGL_PBUFFER_BIT,
            EGL_RED_SIZE, 8, EGL_GREEN_SIZE, 8, EGL_BLUE_SIZE, 8, EGL_ALPHA_SIZE, 8,
            EGL_DEPTH_SIZE, depth_bits,
            EGL_STENCIL_SIZE, stencil_bits,
            EGL_NONE
        },
        {
            EGL_RENDERABLE_TYPE, EGL_OPENGL_ES3_BIT_KHR,
            EGL_SURFACE_TYPE, EGL_PBUFFER_BIT,
            EGL_RED_SIZE, 8, EGL_GREEN_SIZE, 8, EGL_BLUE_SIZE, 8, EGL_ALPHA_SIZE, 8,
            EGL_DEPTH_SIZE, depth ? 16 : 0,
            EGL_STENCIL_SIZE, 0,
            EGL_NONE
        },
        {
            EGL_RENDERABLE_TYPE, EGL_OPENGL_ES2_BIT,
            EGL_SURFACE_TYPE, EGL_PBUFFER_BIT,
            EGL_RED_SIZE, 8, EGL_GREEN_SIZE, 8, EGL_BLUE_SIZE, 8, EGL_ALPHA_SIZE, 8,
            EGL_DEPTH_SIZE, depth ? 16 : 0,
            EGL_STENCIL_SIZE, 0,
            EGL_NONE
        }
    };

    EGLConfig cfg = nullptr;
    EGLint num_cfg = 0;
    for (int ci = 0; ci < 3; ++ci) {
        if (eglChooseConfig(impl_->display, cfg_candidates[ci], &cfg, 1, &num_cfg) && num_cfg > 0 && cfg != nullptr) {
            break;
        }
        cfg = nullptr;
        num_cfg = 0;
    }
    if (!cfg) {
        destroy();
        return false;
    }
    const EGLint pb_attribs[] = { EGL_WIDTH, 16, EGL_HEIGHT, 16, EGL_NONE };
    impl_->surface = eglCreatePbufferSurface(impl_->display, cfg, pb_attribs);
    if (impl_->surface == EGL_NO_SURFACE) {
        destroy();
        return false;
    }

    if (has_khr_create_ctx) {
        const EGLint gl_vers[3][2] = { {3, 2}, {3, 1}, {3, 0} };
        for (int vi = 0; vi < 3 && impl_->context == EGL_NO_CONTEXT; ++vi) {
            const EGLint attribs[] = {
                EGL_CONTEXT_MAJOR_VERSION_KHR, gl_vers[vi][0],
                EGL_CONTEXT_MINOR_VERSION_KHR, gl_vers[vi][1],
                EGL_NONE
            };
            impl_->context = eglCreateContext(impl_->display, cfg, EGL_NO_CONTEXT, attribs);
        }
    }
    if (impl_->context == EGL_NO_CONTEXT) {
        const EGLint es3_attribs[] = { EGL_CONTEXT_CLIENT_VERSION, 3, EGL_NONE };
        impl_->context = eglCreateContext(impl_->display, cfg, EGL_NO_CONTEXT, es3_attribs);
    }
    if (impl_->context == EGL_NO_CONTEXT) {
        const EGLint es2_attribs[] = { EGL_CONTEXT_CLIENT_VERSION, 2, EGL_NONE };
        impl_->context = eglCreateContext(impl_->display, cfg, EGL_NO_CONTEXT, es2_attribs);
    }
    if (impl_->context == EGL_NO_CONTEXT ||
        !eglMakeCurrent(impl_->display, impl_->surface, impl_->surface, impl_->context)) {
        destroy();
        return false;
    }
    ready_ = true;
    impl_->load_egl_exts();
    return ensure_fbo(640, 480);
#else
    (void)hw_context_type;
    (void)major;
    (void)minor;
    destroy();
    return false;
#endif
}

bool StormHwGlHost::make_current() {
    if (!ready_ || !impl_) return false;
#ifdef _WIN32
    return wglMakeCurrent(impl_->hdc, impl_->hglrc) != FALSE;
#elif defined(__ANDROID__)
    return eglMakeCurrent(impl_->display, impl_->surface, impl_->surface, impl_->context) == EGL_TRUE;
#else
    return false;
#endif
}

bool StormHwGlHost::clear_current() {
#ifdef _WIN32
    return wglMakeCurrent(nullptr, nullptr) != FALSE;
#elif defined(__ANDROID__)
    if (impl_ && impl_->display != EGL_NO_DISPLAY) {
        return eglMakeCurrent(impl_->display, EGL_NO_SURFACE, EGL_NO_SURFACE, EGL_NO_CONTEXT) == EGL_TRUE;
    }
    return true;
#else
    return false;
#endif
}

bool StormHwGlHost::ensure_fbo(uint32_t width, uint32_t height) {
    if (!ready_ || !impl_) return false;
    width = std::clamp(width, 64u, 4096u);
    height = std::clamp(height, 64u, 4096u);
    if (fbo_ != 0 && fbo_w_ == width && fbo_h_ == height) return true;
    if (!make_current()) return false;

#ifdef _WIN32
    if (fbo_ != 0) {
        impl_->glDeleteFramebuffers(1, &fbo_);
        fbo_ = 0;
    }
    if (color_tex_ != 0) {
        glDeleteTextures(1, &color_tex_);
        color_tex_ = 0;
    }
    if (depth_rbo_ != 0 && impl_->glDeleteRenderbuffers) {
        impl_->glDeleteRenderbuffers(1, &depth_rbo_);
        depth_rbo_ = 0;
    }

    glGenTextures(1, &color_tex_);
    glBindTexture(GL_TEXTURE_2D, color_tex_);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE_C);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE_C);
    glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA8, static_cast<GLsizei>(width), static_cast<GLsizei>(height),
                 0, GL_RGBA, GL_UNSIGNED_BYTE, nullptr);
    glBindTexture(GL_TEXTURE_2D, 0);

    impl_->glGenFramebuffers(1, &fbo_);
    impl_->glBindFramebuffer(GL_FRAMEBUFFER_EXT_C, fbo_);
    impl_->glFramebufferTexture2D(GL_FRAMEBUFFER_EXT_C, GL_COLOR_ATTACHMENT0_EXT_C, GL_TEXTURE_2D, color_tex_, 0);

    if ((use_depth_ || use_stencil_) && impl_->glGenRenderbuffers && impl_->glBindRenderbuffer &&
        impl_->glRenderbufferStorage && impl_->glFramebufferRenderbuffer) {
        impl_->glGenRenderbuffers(1, &depth_rbo_);
        impl_->glBindRenderbuffer(GL_RENDERBUFFER_EXT_C, depth_rbo_);
        impl_->glRenderbufferStorage(GL_RENDERBUFFER_EXT_C, GL_DEPTH24_STENCIL8_C,
                                     static_cast<GLsizei>(width), static_cast<GLsizei>(height));
        impl_->glFramebufferRenderbuffer(GL_FRAMEBUFFER_EXT_C, GL_DEPTH_STENCIL_ATTACHMENT_C,
                                         GL_RENDERBUFFER_EXT_C, depth_rbo_);
    }

    GLenum st = impl_->glCheckFramebufferStatus(GL_FRAMEBUFFER_EXT_C);
    if (st != GL_FRAMEBUFFER_COMPLETE_EXT_C) {
        impl_->glBindFramebuffer(GL_FRAMEBUFFER_EXT_C, 0);
        return false;
    }
    fbo_w_ = width;
    fbo_h_ = height;
    glViewport(0, 0, static_cast<GLsizei>(width), static_cast<GLsizei>(height));
    return true;

#elif defined(__ANDROID__)
    {
        std::lock_guard<std::mutex> lock(impl_->image_mu);
        impl_->destroy_egl_image_locked();
    }
    if (fbo_ != 0) { glDeleteFramebuffers(1, &fbo_); fbo_ = 0; }
    if (color_tex_ != 0) { glDeleteTextures(1, &color_tex_); color_tex_ = 0; }
    if (depth_rbo_ != 0) { glDeleteRenderbuffers(1, &depth_rbo_); depth_rbo_ = 0; }

    glGenTextures(1, &color_tex_);
    glBindTexture(GL_TEXTURE_2D, color_tex_);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
    glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA8, static_cast<GLsizei>(width), static_cast<GLsizei>(height),
                 0, GL_RGBA, GL_UNSIGNED_BYTE, nullptr);
    glBindTexture(GL_TEXTURE_2D, 0);

    glGenFramebuffers(1, &fbo_);
    glBindFramebuffer(GL_FRAMEBUFFER, fbo_);
    glFramebufferTexture2D(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, color_tex_, 0);
    if (use_depth_ || use_stencil_) {
        glGenRenderbuffers(1, &depth_rbo_);
        glBindRenderbuffer(GL_RENDERBUFFER, depth_rbo_);
        glRenderbufferStorage(GL_RENDERBUFFER, GL_DEPTH24_STENCIL8,
                              static_cast<GLsizei>(width), static_cast<GLsizei>(height));
        glFramebufferRenderbuffer(GL_FRAMEBUFFER, GL_DEPTH_STENCIL_ATTACHMENT, GL_RENDERBUFFER, depth_rbo_);
    }
    if (glCheckFramebufferStatus(GL_FRAMEBUFFER) != GL_FRAMEBUFFER_COMPLETE) {
        glBindFramebuffer(GL_FRAMEBUFFER, 0);
        return false;
    }
    fbo_w_ = width;
    fbo_h_ = height;
    if (impl_->fn_create_image && color_tex_ != 0) {
        const EGLint img_attribs[] = { EGL_IMAGE_PRESERVED_KHR, EGL_TRUE, EGL_NONE };
        std::lock_guard<std::mutex> lock(impl_->image_mu);
        impl_->egl_image = impl_->fn_create_image(
            impl_->display, impl_->context, EGL_GL_TEXTURE_2D_KHR,
            reinterpret_cast<EGLClientBuffer>(static_cast<uintptr_t>(color_tex_)), img_attribs);
    }
    glViewport(0, 0, static_cast<GLsizei>(width), static_cast<GLsizei>(height));
    return true;
#else
    return false;
#endif
}

void* StormHwGlHost::get_proc_address(const char* sym) const {
    if (!sym || !sym[0]) return nullptr;
#ifdef _WIN32
    PROC p = wglGetProcAddress(sym);
    uintptr_t pv = reinterpret_cast<uintptr_t>(p);
    if (pv == 0 || pv == 1 || pv == 2 || pv == 3 || pv == static_cast<uintptr_t>(-1)) {
        p = (impl_ && impl_->opengl32) ? GetProcAddress(impl_->opengl32, sym) : nullptr;
    }
    return reinterpret_cast<void*>(p);
#elif defined(__ANDROID__)
    return reinterpret_cast<void*>(eglGetProcAddress(sym));
#else
    return nullptr;
#endif
}

void StormHwGlHost::publish_hw_frame(uint32_t width, uint32_t height, bool bottom_left_origin) {
#ifdef __ANDROID__
    if (!ready_ || !impl_) return;
    std::lock_guard<std::mutex> lock(impl_->image_mu);
    if (impl_->frame_sync != EGL_NO_SYNC_KHR && impl_->fn_destroy_sync) {
        impl_->fn_destroy_sync(impl_->display, impl_->frame_sync);
        impl_->frame_sync = EGL_NO_SYNC_KHR;
    }
    if (impl_->fn_create_sync && impl_->display != EGL_NO_DISPLAY) {
        impl_->frame_sync = impl_->fn_create_sync(impl_->display, EGL_SYNC_FENCE_KHR, nullptr);
        glFlush();
    } else {
        glFinish();
    }
    impl_->pub_w = (fbo_w_ > 0) ? std::min(width, fbo_w_) : width;
    impl_->pub_h = (fbo_h_ > 0) ? std::min(height, fbo_h_) : height;
    impl_->pub_bottom_left = bottom_left_origin;
    impl_->has_pub_frame = (impl_->egl_image != EGL_NO_IMAGE_KHR && impl_->pub_w > 0 && impl_->pub_h > 0);
#else
    (void)width;
    (void)height;
    (void)bottom_left_origin;
#endif
}

bool StormHwGlHost::acquire_egl_image(void** out_egl_image, uint32_t* out_w, uint32_t* out_h, bool* out_bottom_left) {
#ifdef __ANDROID__
    if (!ready_ || !impl_ || !out_egl_image) return false;
    impl_->image_mu.lock();
    if (!impl_->has_pub_frame || impl_->egl_image == EGL_NO_IMAGE_KHR) {
        impl_->image_mu.unlock();
        return false;
    }
    if (impl_->frame_sync != EGL_NO_SYNC_KHR && impl_->fn_wait_sync) {
        impl_->fn_wait_sync(impl_->display, impl_->frame_sync, 0);
    } else if (impl_->frame_sync != EGL_NO_SYNC_KHR && impl_->fn_client_wait_sync) {
        impl_->fn_client_wait_sync(impl_->display, impl_->frame_sync, EGL_SYNC_FLUSH_COMMANDS_BIT_KHR, 50000000ULL);
    }
    *out_egl_image = reinterpret_cast<void*>(impl_->egl_image);
    if (out_w) *out_w = impl_->pub_w;
    if (out_h) *out_h = impl_->pub_h;
    if (out_bottom_left) *out_bottom_left = impl_->pub_bottom_left;
    return true;
#else
    (void)out_egl_image;
    (void)out_w;
    (void)out_h;
    (void)out_bottom_left;
    return false;
#endif
}

void StormHwGlHost::release_egl_image() {
#ifdef __ANDROID__
    if (impl_) {
        impl_->image_mu.unlock();
    }
#endif
}

void StormHwGlHost::wait_sync_on_current_gl() {
}

bool StormHwGlHost::read_framebuffer_rgba(uint32_t width, uint32_t height, std::vector<uint32_t>& out_rgba, bool flip_y) {
    if (!ready_ || !impl_ || fbo_ == 0 || width == 0 || height == 0) return false;
    if (!make_current()) return false;

    const uint32_t rw = (fbo_w_ > 0) ? std::min(width, fbo_w_) : width;
    const uint32_t rh = (fbo_h_ > 0) ? std::min(height, fbo_h_) : height;
    const size_t total = static_cast<size_t>(width) * static_cast<size_t>(height);
    out_rgba.assign(total, 0xFF000000u);

#ifdef _WIN32
    impl_->glBindFramebuffer(GL_READ_FRAMEBUFFER_EXT_C, fbo_);
    glReadBuffer(GL_COLOR_ATTACHMENT0_EXT_C);
    glPixelStorei(GL_PACK_ALIGNMENT, 4);
    glPixelStorei(GL_PACK_ROW_LENGTH, static_cast<GLint>(width));
    glReadPixels(0, 0, static_cast<GLsizei>(rw), static_cast<GLsizei>(rh),
                 GL_RGBA, GL_UNSIGNED_BYTE, out_rgba.data());
    glPixelStorei(GL_PACK_ROW_LENGTH, 0);
    impl_->glBindFramebuffer(GL_FRAMEBUFFER_EXT_C, fbo_);
#elif defined(__ANDROID__)
    glBindFramebuffer(GL_READ_FRAMEBUFFER, fbo_);
    glReadBuffer(GL_COLOR_ATTACHMENT0);
    glPixelStorei(GL_PACK_ALIGNMENT, 4);
    glPixelStorei(GL_PACK_ROW_LENGTH, static_cast<GLint>(width));
    glReadPixels(0, 0, static_cast<GLsizei>(rw), static_cast<GLsizei>(rh),
                 GL_RGBA, GL_UNSIGNED_BYTE, out_rgba.data());
    glPixelStorei(GL_PACK_ROW_LENGTH, 0);
    glBindFramebuffer(GL_FRAMEBUFFER, fbo_);
#endif

    if (flip_y && height > 1) {
        std::vector<uint32_t> row_tmp(width);
        for (uint32_t y = 0; y < height / 2; ++y) {
            uint32_t* top = out_rgba.data() + static_cast<size_t>(y) * width;
            uint32_t* bot = out_rgba.data() + static_cast<size_t>(height - 1 - y) * width;
            std::memcpy(row_tmp.data(), top, static_cast<size_t>(width) * sizeof(uint32_t));
            std::memcpy(top, bot, static_cast<size_t>(width) * sizeof(uint32_t));
            std::memcpy(bot, row_tmp.data(), static_cast<size_t>(width) * sizeof(uint32_t));
        }
    }
    return true;
}

void StormHwGlHost::destroy() {
    if (!impl_) {
        ready_ = false;
        fbo_ = 0;
        color_tex_ = 0;
        depth_rbo_ = 0;
        fbo_w_ = 0;
        fbo_h_ = 0;
        return;
    }

#ifdef _WIN32
    if (impl_->hdc && impl_->hglrc) {
        wglMakeCurrent(impl_->hdc, impl_->hglrc);
        if (fbo_ != 0 && impl_->glDeleteFramebuffers) impl_->glDeleteFramebuffers(1, &fbo_);
        if (color_tex_ != 0) glDeleteTextures(1, &color_tex_);
        if (depth_rbo_ != 0 && impl_->glDeleteRenderbuffers) impl_->glDeleteRenderbuffers(1, &depth_rbo_);
        wglMakeCurrent(nullptr, nullptr);
        wglDeleteContext(impl_->hglrc);
    }
    if (impl_->hwnd && impl_->hdc) ReleaseDC(impl_->hwnd, impl_->hdc);
    if (impl_->hwnd) DestroyWindow(impl_->hwnd);
    if (impl_->opengl32) FreeLibrary(impl_->opengl32);
#elif defined(__ANDROID__)
    if (impl_->display != EGL_NO_DISPLAY) {
        {
            std::lock_guard<std::mutex> lock(impl_->image_mu);
            impl_->destroy_egl_image_locked();
        }
        if (impl_->surface != EGL_NO_SURFACE && impl_->context != EGL_NO_CONTEXT) {
            eglMakeCurrent(impl_->display, impl_->surface, impl_->surface, impl_->context);
            if (fbo_ != 0) glDeleteFramebuffers(1, &fbo_);
            if (color_tex_ != 0) glDeleteTextures(1, &color_tex_);
            if (depth_rbo_ != 0) glDeleteRenderbuffers(1, &depth_rbo_);
        }
        eglMakeCurrent(impl_->display, EGL_NO_SURFACE, EGL_NO_SURFACE, EGL_NO_CONTEXT);
        if (impl_->context != EGL_NO_CONTEXT) eglDestroyContext(impl_->display, impl_->context);
        if (impl_->surface != EGL_NO_SURFACE) eglDestroySurface(impl_->display, impl_->surface);
        // Never call eglTerminate() on EGL_DEFAULT_DISPLAY because GLSurfaceView shares the process EGLDisplay.
    }
#endif

    delete impl_;
    impl_ = nullptr;
    ready_ = false;
    fbo_ = 0;
    color_tex_ = 0;
    depth_rbo_ = 0;
    fbo_w_ = 0;
    fbo_h_ = 0;
}

} // namespace storm
