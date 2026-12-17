#ifdef ANDROID

#include <GLES3/gl3.h>
#include <GLES2/gl2ext.h>
#include <EGL/egl.h>
#include <android/log.h>
#include "storm_n64_core.h"
#include "storm_postprocess.hpp"
#include "storm_gles3_shaders.hpp"

#include <algorithm>
#include <cmath>
#include <cstdint>
#include <cstdio>
#include <cstring>
#include <fstream>
#include <mutex>
#include <string>
#include <vector>

#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, "StormN64GLES3", __VA_ARGS__)

namespace storm {

extern bool librashader_has_preset();
extern bool librashader_apply_gl(GLuint src_tex, uint32_t src_w, uint32_t src_h,
                                 int vp_x, int vp_y, uint32_t vp_w, uint32_t vp_h, int rotation_deg);
extern void librashader_reset_gl();

static std::mutex g_gles_ver_mu;
static std::string g_gles_version_str;
static std::string g_gles_cache_dir;

void gles_set_cache_dir(const std::string& cache_dir) {
    std::lock_guard<std::mutex> lock(g_gles_ver_mu);
    g_gles_cache_dir = cache_dir;
}

std::string gles_get_version_string() {
    std::lock_guard<std::mutex> lock(g_gles_ver_mu);
    return g_gles_version_str;
}

static uint64_t fnv1a_hash(const char* s, uint64_t seed = 14695981039346656037ULL) {
    uint64_t h = seed;
    if (!s) return h;
    for (const unsigned char* p = reinterpret_cast<const unsigned char*>(s); *p; ++p) {
        h ^= static_cast<uint64_t>(*p);
        h *= 1099511628211ULL;
    }
    return h;
}

static bool detect_is_gles3(const char* gl_ver_str) {
    if (!gl_ver_str) return false;
    const char* p = std::strstr(gl_ver_str, "OpenGL ES ");
    if (p) {
        p += 10;
        while (*p == ' ' || *p == 'C' || *p == 'M' || *p == '-') ++p;
        if (*p >= '0' && *p <= '9') {
            return (*p - '0') >= 3;
        }
    }
    return std::strstr(gl_ver_str, "ES 3.") != nullptr || std::strstr(gl_ver_str, "ES 3 ") != nullptr;
}

static std::string program_cache_path(const char* vs_src, const char* fs_src, bool is_gles3) {
    std::string dir;
    {
        std::lock_guard<std::mutex> lock(g_gles_ver_mu);
        dir = g_gles_cache_dir;
    }
    if (dir.empty()) return {};
    const char* rend = reinterpret_cast<const char*>(glGetString(GL_RENDERER));
    const char* vend = reinterpret_cast<const char*>(glGetString(GL_VENDOR));
    const char* ver  = reinterpret_cast<const char*>(glGetString(GL_VERSION));
    uint64_t h = fnv1a_hash(rend ? rend : "");
    h = fnv1a_hash(vend ? vend : "", h);
    h = fnv1a_hash(ver ? ver : "", h);
    h = fnv1a_hash(is_gles3 ? "gles3" : "gles2", h);
    const auto& pp = post_process_state();
    char settings_key[64];
    std::snprintf(settings_key, sizeof(settings_key), "fsr=%d:%d:d3d=%d",
                  pp.fsr_mode.load(std::memory_order_relaxed),
                  pp.fsr_quality.load(std::memory_order_relaxed),
                  pp.depth_3d_mode.load(std::memory_order_relaxed));
    h = fnv1a_hash(settings_key, h);
    h = fnv1a_hash(vs_src, h);
    h = fnv1a_hash(fs_src, h);
    char buf[96];
    std::snprintf(buf, sizeof(buf), "/gles_prog_%016llx.bin", static_cast<unsigned long long>(h));
    return dir + buf;
}

static std::string strip_version_directive(const std::string& src) {
    std::string out = src;
    size_t pos = 0;
    while ((pos = out.find("#version 300 es", pos)) != std::string::npos) {
        out.replace(pos, 15, "// #version 300 es");
        pos += 18;
    }
    return out;
}

static GLuint compile_shader(GLenum type, const char* src) {
    GLuint s = glCreateShader(type);
    glShaderSource(s, 1, &src, nullptr);
    glCompileShader(s);
    GLint ok = 0;
    glGetShaderiv(s, GL_COMPILE_STATUS, &ok);
    if (!ok) {
        char log[1024] = {};
        glGetShaderInfoLog(s, sizeof(log) - 1, nullptr, log);
        LOGE("Shader compile failed: %s", log);
        glDeleteShader(s);
        return 0;
    }
    return s;
}

static GLuint link_program(const char* vs_src, const char* fs_src, bool is_gles3) {
    GLint num_fmts = 0;
    if (is_gles3) {
        glGetIntegerv(GL_NUM_PROGRAM_BINARY_FORMATS, &num_fmts);
    }
    const std::string cache_path = (is_gles3 && num_fmts > 0) ? program_cache_path(vs_src, fs_src, is_gles3) : std::string();

    if (!cache_path.empty()) {
        std::ifstream is(cache_path, std::ios::binary | std::ios::ate);
        if (is) {
            const auto sz = is.tellg();
            if (sz > static_cast<std::streamoff>(sizeof(GLenum)) && sz < static_cast<std::streamoff>(16 * 1024 * 1024)) {
                std::vector<uint8_t> buf(static_cast<size_t>(sz));
                is.seekg(0);
                if (is.read(reinterpret_cast<char*>(buf.data()), sz)) {
                    GLenum fmt = 0;
                    std::memcpy(&fmt, buf.data(), sizeof(GLenum));
                    GLuint cached_prog = glCreateProgram();
                    glProgramBinary(cached_prog, fmt, buf.data() + sizeof(GLenum),
                                    static_cast<GLsizei>(buf.size() - sizeof(GLenum)));
                    GLint ok = 0;
                    glGetProgramiv(cached_prog, GL_LINK_STATUS, &ok);
                    if (ok) return cached_prog;
                    glDeleteProgram(cached_prog);
                }
            }
        }
    }

    GLuint vs = compile_shader(GL_VERTEX_SHADER, vs_src);
    GLuint fs = compile_shader(GL_FRAGMENT_SHADER, fs_src);
    if (!vs || !fs) {
        if (vs) glDeleteShader(vs);
        if (fs) glDeleteShader(fs);
        return 0;
    }
    GLuint prog = glCreateProgram();
    if (!cache_path.empty()) glProgramParameteri(prog, GL_PROGRAM_BINARY_RETRIEVABLE_HINT, GL_TRUE);
    glAttachShader(prog, vs);
    glAttachShader(prog, fs);
    glBindAttribLocation(prog, 0, "a_pos");
    glBindAttribLocation(prog, 1, "a_uv");
    glLinkProgram(prog);
    glDeleteShader(vs);
    glDeleteShader(fs);
    GLint ok = 0;
    glGetProgramiv(prog, GL_LINK_STATUS, &ok);
    if (!ok) {
        char log[1024] = {};
        glGetProgramInfoLog(prog, sizeof(log) - 1, nullptr, log);
        LOGE("Program link failed: %s", log);
        glDeleteProgram(prog);
        return 0;
    }

    if (!cache_path.empty()) {
        GLint bin_len = 0;
        glGetProgramiv(prog, GL_PROGRAM_BINARY_LENGTH, &bin_len);
        if (bin_len > 0 && bin_len < 16 * 1024 * 1024) {
            std::vector<uint8_t> out(sizeof(GLenum) + static_cast<size_t>(bin_len));
            GLenum fmt = 0;
            GLsizei written = 0;
            glGetProgramBinary(prog, bin_len, &written, &fmt, out.data() + sizeof(GLenum));
            if (written > 0) {
                std::memcpy(out.data(), &fmt, sizeof(GLenum));
                const std::string tmp = cache_path + ".tmp";
                std::ofstream os(tmp, std::ios::binary | std::ios::trunc);
                if (os) {
                    os.write(reinterpret_cast<const char*>(out.data()),
                             static_cast<std::streamsize>(sizeof(GLenum) + static_cast<size_t>(written)));
                    os.close();
                    if (os.good()) std::rename(tmp.c_str(), cache_path.c_str());
                    else std::remove(tmp.c_str());
                }
            }
        }
    }
    return prog;
}

class Gles3Renderer {
public:
    bool init(const std::string& shader_source) {
        destroy();

        const GLubyte* gl_ver = glGetString(GL_VERSION);
        const char* gl_ver_cstr = gl_ver ? reinterpret_cast<const char*>(gl_ver) : "";
        if (gl_ver) {
            std::lock_guard<std::mutex> lock(g_gles_ver_mu);
            g_gles_version_str = gl_ver_cstr;
        }
        is_gles3_ = detect_is_gles3(gl_ver_cstr);

        if (is_gles3_) {
            std::string body = shader_source.empty()
                ? std::string(gles_shaders::kFallbackShader)
                : strip_version_directive(shader_source);

            std::string vs_src = "#version 300 es\n#define STORM_VERTEX_SHADER\n" + body;
            std::string fs_src = "#version 300 es\n#define STORM_FRAGMENT_SHADER\n" + body;

            prog_ = link_program(vs_src.c_str(), fs_src.c_str(), true);
            if (!prog_ && !shader_source.empty()) {
                std::string fb(gles_shaders::kFallbackShader);
                prog_ = link_program(
                    ("#version 300 es\n#define STORM_VERTEX_SHADER\n" + fb).c_str(),
                    ("#version 300 es\n#define STORM_FRAGMENT_SHADER\n" + fb).c_str(), true);
            }
            if (!prog_) {
                is_gles3_ = false;
            }
        }

        if (is_gles3_) {
            prog_blit_ = link_program(gles_shaders::kPostVertexShader, gles_shaders::kBlitCopyFragmentShader, true);
            prog_fg_ = link_program(gles_shaders::kPostVertexShader, gles_shaders::kFrameGenFragmentShader, true);
            prog_easu_ = link_program(gles_shaders::kPostVertexShader, gles_shaders::kFsr1EasuFragmentShader, true);
            prog_temporal_ = link_program(gles_shaders::kPostVertexShader, gles_shaders::kFsr3TemporalFragmentShader, true);
            prog_rcas_ = link_program(gles_shaders::kPostVertexShader, gles_shaders::kFsrRcasFragmentShader, true);
            prog_depth3d_ = link_program(gles_shaders::kPostVertexShader, gles_shaders::kDepth3dFragmentShader, true);
        } else {
            prog_ = link_program(gles_shaders::kGles2FallbackVertexShader,
                                 gles_shaders::kGles2FallbackFragmentShader, false);
            if (!prog_) return false;
            prog_blit_ = link_program(gles_shaders::kGles2PostVertexShader,
                                      gles_shaders::kGles2BlitCopyFragmentShader, false);
        }
        fn_egl_image_target_tex2d_ = reinterpret_cast<PFNGLEGLIMAGETARGETTEXTURE2DOESPROC>(
            eglGetProcAddress("glEGLImageTargetTexture2DOES"));

        glGenTextures(2, tex_);
        for (int i = 0; i < 2; ++i) {
            glBindTexture(GL_TEXTURE_2D, tex_[i]);
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_NEAREST);
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_NEAREST);
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
        }
        glGenTextures(1, &hw_ext_tex_);
        glBindTexture(GL_TEXTURE_2D, hw_ext_tex_);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);

        static const float quad_flipped[] = {
            -1.0f, -1.0f, 0.0f, 1.0f,
             1.0f, -1.0f, 1.0f, 1.0f,
            -1.0f,  1.0f, 0.0f, 0.0f,
             1.0f,  1.0f, 1.0f, 0.0f,
        };
        static const float quad_unflipped[] = {
            -1.0f, -1.0f, 0.0f, 0.0f,
             1.0f, -1.0f, 1.0f, 0.0f,
            -1.0f,  1.0f, 0.0f, 1.0f,
             1.0f,  1.0f, 1.0f, 1.0f,
        };
        glGenBuffers(1, &vbo_);
        glBindBuffer(GL_ARRAY_BUFFER, vbo_);
        glBufferData(GL_ARRAY_BUFFER, sizeof(quad_flipped), quad_flipped, GL_STATIC_DRAW);
        glGenBuffers(1, &vbo_fbo_);
        glBindBuffer(GL_ARRAY_BUFFER, vbo_fbo_);
        glBufferData(GL_ARRAY_BUFFER, sizeof(quad_unflipped), quad_unflipped, GL_STATIC_DRAW);
        if (is_gles3_) {
            glGenVertexArrays(1, &vao_);
            glBindVertexArray(vao_);
            glBindBuffer(GL_ARRAY_BUFFER, vbo_);
            glEnableVertexAttribArray(0);
            glVertexAttribPointer(0, 2, GL_FLOAT, GL_FALSE, 4 * sizeof(float), nullptr);
            glEnableVertexAttribArray(1);
            glVertexAttribPointer(1, 2, GL_FLOAT, GL_FALSE, 4 * sizeof(float), reinterpret_cast<void*>(2 * sizeof(float)));

            glGenVertexArrays(1, &vao_fbo_);
            glBindVertexArray(vao_fbo_);
            glBindBuffer(GL_ARRAY_BUFFER, vbo_fbo_);
            glEnableVertexAttribArray(0);
            glVertexAttribPointer(0, 2, GL_FLOAT, GL_FALSE, 4 * sizeof(float), nullptr);
            glEnableVertexAttribArray(1);
            glVertexAttribPointer(1, 2, GL_FLOAT, GL_FALSE, 4 * sizeof(float), reinterpret_cast<void*>(2 * sizeof(float)));
            glBindVertexArray(0);
        }
        glBindBuffer(GL_ARRAY_BUFFER, 0);

        loc_tex_ = glGetUniformLocation(prog_, "u_tex");
        loc_prev_tex_ = glGetUniformLocation(prog_, "u_prev_tex");
        loc_lcd_size_ = glGetUniformLocation(prog_, "u_emu_lcd_size");
        loc_render_size_ = glGetUniformLocation(prog_, "u_render_size");
        loc_display_mode_ = glGetUniformLocation(prog_, "u_display_mode");
        loc_grayscale_ = glGetUniformLocation(prog_, "u_lcd_is_grayscale");
        loc_integer_ = glGetUniformLocation(prog_, "u_integer_scaling");
        loc_cc_strength_ = glGetUniformLocation(prog_, "u_color_correction_strength");
        loc_red_ = glGetUniformLocation(prog_, "u_red_color");
        loc_green_ = glGetUniformLocation(prog_, "u_green_color");
        loc_blue_ = glGetUniformLocation(prog_, "u_blue_color");
        loc_gamma_ = glGetUniformLocation(prog_, "u_input_gamma");
        loc_ghosting_ = glGetUniformLocation(prog_, "u_ghosting");

        cache_post_uniforms();
        has_cur_ = has_prev_ = history_valid_ = false;
        last_uploaded_seq_ = 0;
        fsr3_frame_idx_ = 0;
        return true;
    }

    void resize(int surface_w, int surface_h) {
        if (surface_w <= 0 || surface_h <= 0) return;
        surface_w_ = surface_w;
        surface_h_ = surface_h;
    }

    bool render_hw_egl_image(void* egl_image, int w, int h, bool bottom_left_origin,
                             int vp_x, int vp_y, int vp_w, int vp_h,
                             int display_mode, float ghosting, float cc_strength,
                             bool is_grayscale, bool integer_scaling) {
        if (!prog_ || !fn_egl_image_target_tex2d_ || !hw_ext_tex_ || !egl_image ||
            surface_w_ <= 0 || surface_h_ <= 0 || w <= 0 || h <= 0 || vp_w <= 0 || vp_h <= 0) {
            return false;
        }

        glBindFramebuffer(GL_FRAMEBUFFER, 0);
        glDisable(GL_SCISSOR_TEST);
        glDisable(GL_BLEND);
        glDisable(GL_DEPTH_TEST);
        glDisable(GL_CULL_FACE);
        glViewport(0, 0, surface_w_, surface_h_);
        glClearColor(0.0f, 0.0f, 0.0f, 1.0f);
        glClear(GL_COLOR_BUFFER_BIT);

        glActiveTexture(GL_TEXTURE0);
        glBindTexture(GL_TEXTURE_2D, hw_ext_tex_);
        fn_egl_image_target_tex2d_(GL_TEXTURE_2D, static_cast<GLeglImageOES>(egl_image));

        const PostProcessParams post = get_post_process_params();
        int eff_fsr = is_gles3_ ? post.fsr_mode : 0;
        if (is_gles3_ && eff_fsr == 0) {
            if (display_mode == STORM_VIDEO_FILTER_FSR1) eff_fsr = 1;
            else if (display_mode == STORM_VIDEO_FILTER_FSR3) eff_fsr = 2;
        }
        const bool use_depth = is_gles3_ && (post.depth_3d_mode != 0) && (prog_depth3d_ != 0);
        const bool want_libra = is_gles3_ && librashader_has_preset();

        // Single-pass zero-copy fast path directly to screen when no multi-pass post-processing is active
        if (!want_libra && eff_fsr == 0 && !use_depth) {
            draw_main_pass(0, hw_ext_tex_, hw_ext_tex_, w, h, vp_x, vp_y, vp_w, vp_h,
                           display_mode, ghosting, cc_strength, is_grayscale, integer_scaling,
                           bottom_left_origin);
            return true;
        }

        // Normalize bottom-left GL FBO image on GPU into top-down tex_fg_ (zero CPU copy!) so multi-pass shaders match
        GLuint input_tex = hw_ext_tex_;
        if (bottom_left_origin && prog_blit_ && ensure_fg_fbo(w, h)) {
            glBindFramebuffer(GL_FRAMEBUFFER, fbo_fg_);
            glViewport(0, 0, w, h);
            glUseProgram(prog_blit_);
            glActiveTexture(GL_TEXTURE0);
            glBindTexture(GL_TEXTURE_2D, hw_ext_tex_);
            if (blit_loc_tex_ >= 0) glUniform1i(blit_loc_tex_, 0);
            bind_and_draw_quad(false);
            glBindFramebuffer(GL_FRAMEBUFFER, 0);
            input_tex = tex_fg_;
        }

        present_from_texture(input_tex, input_tex, w, h, vp_x, vp_y, vp_w, vp_h,
                             display_mode, ghosting, cc_strength, is_grayscale, integer_scaling, post);
        return true;
    }

    void render(const uint32_t* rgba, int w, int h,
                int vp_x, int vp_y, int vp_w, int vp_h,
                int display_mode, float ghosting, float cc_strength,
                bool is_grayscale, bool integer_scaling) {
        if (!prog_ || surface_w_ <= 0 || surface_h_ <= 0) return;

        glBindFramebuffer(GL_FRAMEBUFFER, 0);
        glDisable(GL_SCISSOR_TEST);
        glDisable(GL_BLEND);
        glDisable(GL_DEPTH_TEST);
        glDisable(GL_CULL_FACE);
        glViewport(0, 0, surface_w_, surface_h_);
        glClearColor(0.0f, 0.0f, 0.0f, 1.0f);
        glClear(GL_COLOR_BUFFER_BIT);

        if (!rgba || w <= 0 || h <= 0 || vp_w <= 0 || vp_h <= 0) return;

        if (w != last_w_ || h != last_h_) {
            has_cur_ = has_prev_ = history_valid_ = false;
            last_uploaded_seq_ = 0;
            fsr3_frame_idx_ = 0;
            last_w_ = w;
            last_h_ = h;
        }

        const PostProcessParams post = get_post_process_params();
        const bool fg_midpoint = post.frame_gen_enabled &&
                                 post.frame_gen_alpha > 0.01f &&
                                 post.frame_gen_alpha < 0.99f;

        const GLint int_fmt = is_gles3_ ? GL_RGBA8 : GL_RGBA;
        const uint64_t cur_seq = pp_get_frame_seq();
        const bool need_upload = !has_cur_ || !has_prev_ || (last_uploaded_seq_ != cur_seq) ||
                                 (tex_w_[cur_tex_] != w) || (tex_h_[cur_tex_] != h);
        if (need_upload) {
            if (has_cur_) cur_tex_ ^= 1;
            int prev_idx = cur_tex_ ^ 1;
            glActiveTexture(GL_TEXTURE0);
            glBindTexture(GL_TEXTURE_2D, tex_[cur_tex_]);
            if (tex_w_[cur_tex_] != w || tex_h_[cur_tex_] != h) {
                glTexImage2D(GL_TEXTURE_2D, 0, int_fmt, w, h, 0, GL_RGBA, GL_UNSIGNED_BYTE, rgba);
                tex_w_[cur_tex_] = w;
                tex_h_[cur_tex_] = h;
            } else {
                upload_texture_pbo(rgba, w, h);
            }
            has_cur_ = true;
            last_uploaded_seq_ = cur_seq;
            if (!has_prev_ || tex_w_[prev_idx] != w || tex_h_[prev_idx] != h) {
                glBindTexture(GL_TEXTURE_2D, tex_[prev_idx]);
                if (tex_w_[prev_idx] != w || tex_h_[prev_idx] != h) {
                    glTexImage2D(GL_TEXTURE_2D, 0, int_fmt, w, h, 0, GL_RGBA, GL_UNSIGNED_BYTE, rgba);
                    tex_w_[prev_idx] = w;
                    tex_h_[prev_idx] = h;
                } else {
                    glTexSubImage2D(GL_TEXTURE_2D, 0, 0, 0, w, h, GL_RGBA, GL_UNSIGNED_BYTE, rgba);
                }
                has_prev_ = true;
            }
        }

        int prev = cur_tex_ ^ 1;
        GLuint input_tex = tex_[cur_tex_];
        if (is_gles3_ && fg_midpoint && prog_fg_ && ensure_fg_fbo(w, h)) {
            glBindFramebuffer(GL_FRAMEBUFFER, fbo_fg_);
            glViewport(0, 0, w, h);
            glUseProgram(prog_fg_);
            glActiveTexture(GL_TEXTURE0);
            glBindTexture(GL_TEXTURE_2D, tex_[prev]);
            if (fg_loc_prev_ >= 0) glUniform1i(fg_loc_prev_, 0);
            glActiveTexture(GL_TEXTURE1);
            glBindTexture(GL_TEXTURE_2D, tex_[cur_tex_]);
            if (fg_loc_cur_ >= 0) glUniform1i(fg_loc_cur_, 1);
            if (fg_loc_texel_ >= 0) glUniform2f(fg_loc_texel_, 1.0f / static_cast<float>(w), 1.0f / static_cast<float>(h));
            if (fg_loc_alpha_ >= 0) glUniform1f(fg_loc_alpha_, post.frame_gen_alpha);
            bind_and_draw_quad(true);
            glBindFramebuffer(GL_FRAMEBUFFER, 0);
            input_tex = tex_fg_;
        }

        present_from_texture(input_tex, tex_[prev], w, h, vp_x, vp_y, vp_w, vp_h,
                             display_mode, ghosting, cc_strength, is_grayscale, integer_scaling, post);
    }

    void set_rotation(int deg) { rotation_deg_ = ((deg % 360) + 360) % 360; }

    void destroy() {
        librashader_reset_gl();
        destroy_fbos();
        if (vbo_fbo_) { glDeleteBuffers(1, &vbo_fbo_); vbo_fbo_ = 0; }
        if (vao_fbo_ && is_gles3_) { glDeleteVertexArrays(1, &vao_fbo_); }
        vao_fbo_ = 0;
        if (pbo_[0] || pbo_[1]) { glDeleteBuffers(2, pbo_); pbo_[0] = pbo_[1] = 0; }
        pbo_bytes_ = 0;
        pbo_idx_ = 0;
        if (vbo_) { glDeleteBuffers(1, &vbo_); vbo_ = 0; }
        if (vao_ && is_gles3_) { glDeleteVertexArrays(1, &vao_); }
        vao_ = 0;
        is_gles3_ = false;
        if (hw_ext_tex_) { glDeleteTextures(1, &hw_ext_tex_); hw_ext_tex_ = 0; }
        if (tex_[0] || tex_[1]) { glDeleteTextures(2, tex_); tex_[0] = tex_[1] = 0; }
        if (prog_blit_) { glDeleteProgram(prog_blit_); prog_blit_ = 0; }
        if (prog_fg_) { glDeleteProgram(prog_fg_); prog_fg_ = 0; }
        if (prog_easu_) { glDeleteProgram(prog_easu_); prog_easu_ = 0; }
        if (prog_temporal_) { glDeleteProgram(prog_temporal_); prog_temporal_ = 0; }
        if (prog_rcas_) { glDeleteProgram(prog_rcas_); prog_rcas_ = 0; }
        if (prog_depth3d_) { glDeleteProgram(prog_depth3d_); prog_depth3d_ = 0; }
        if (prog_) { glDeleteProgram(prog_); prog_ = 0; }
        has_cur_ = has_prev_ = history_valid_ = false;
        last_uploaded_seq_ = 0;
        fsr3_frame_idx_ = 0;
        last_w_ = last_h_ = 0;
        tex_w_[0] = tex_w_[1] = tex_h_[0] = tex_h_[1] = 0;
    }

private:
    void bind_and_draw_quad(bool unflipped_uv) {
        if (is_gles3_) {
            glBindVertexArray(unflipped_uv ? vao_fbo_ : vao_);
            glDrawArrays(GL_TRIANGLE_STRIP, 0, 4);
            return;
        }
        glBindBuffer(GL_ARRAY_BUFFER, unflipped_uv ? vbo_fbo_ : vbo_);
        glEnableVertexAttribArray(0);
        glVertexAttribPointer(0, 2, GL_FLOAT, GL_FALSE, 4 * sizeof(float), nullptr);
        glEnableVertexAttribArray(1);
        glVertexAttribPointer(1, 2, GL_FLOAT, GL_FALSE, 4 * sizeof(float), reinterpret_cast<void*>(2 * sizeof(float)));
        glDrawArrays(GL_TRIANGLE_STRIP, 0, 4);
    }

    void present_from_texture(GLuint input_tex, GLuint prev_tex, int w, int h,
                              int vp_x, int vp_y, int vp_w, int vp_h,
                              int display_mode, float ghosting, float cc_strength,
                              bool is_grayscale, bool integer_scaling,
                              const PostProcessParams& post) {
        if (!is_gles3_) {
            draw_main_pass(0, input_tex, prev_tex, w, h, vp_x, vp_y, vp_w, vp_h,
                           display_mode, ghosting, cc_strength, is_grayscale, integer_scaling, false);
            return;
        }
        if (librashader_apply_gl(input_tex, static_cast<uint32_t>(w), static_cast<uint32_t>(h),
                                 vp_x, vp_y, static_cast<uint32_t>(vp_w), static_cast<uint32_t>(vp_h), rotation_deg_)) {
            return;
        }

        int eff_fsr = post.fsr_mode;
        if (eff_fsr == 0) {
            if (display_mode == STORM_VIDEO_FILTER_FSR1) eff_fsr = 1;
            else if (display_mode == STORM_VIDEO_FILTER_FSR3) eff_fsr = 2;
        }

        const bool use_depth = (post.depth_3d_mode != 0) && (prog_depth3d_ != 0) && ensure_depth_fbo(vp_w, vp_h);
        const GLuint out_fbo = use_depth ? fbo_depth_ : 0;
        const int out_x = use_depth ? 0 : vp_x;
        const int out_y = use_depth ? 0 : vp_y;

        if ((eff_fsr == 1 || eff_fsr == 2) && prog_rcas_) {
            float q_scale = fsr_quality_scale(post.fsr_quality);
            int st_w = std::max(1, std::clamp(static_cast<int>(std::lround(vp_w * q_scale)), std::min(w, vp_w), std::max(w, vp_w)));
            int st_h = std::max(1, std::clamp(static_cast<int>(std::lround(vp_h * q_scale)), std::min(h, vp_h), std::max(h, vp_h)));
            float sharp = std::clamp(post.rcas_sharpness + fsr_quality_sharpness_bias(post.fsr_quality), 0.0f, 1.0f);

            if (eff_fsr == 1 && prog_easu_ && ensure_stage_fbos(st_w, st_h, false)) {
                glBindFramebuffer(GL_FRAMEBUFFER, fbo_stage1_);
                glViewport(0, 0, st_w, st_h);
                glUseProgram(prog_easu_);
                glActiveTexture(GL_TEXTURE0);
                glBindTexture(GL_TEXTURE_2D, input_tex);
                if (easu_loc_tex_ >= 0) glUniform1i(easu_loc_tex_, 0);
                glActiveTexture(GL_TEXTURE1);
                glBindTexture(GL_TEXTURE_2D, prev_tex);
                if (easu_loc_prev_ >= 0) glUniform1i(easu_loc_prev_, 1);
                if (easu_loc_src_size_ >= 0) glUniform2f(easu_loc_src_size_, static_cast<float>(w), static_cast<float>(h));
                if (easu_loc_inv_src_ >= 0) glUniform2f(easu_loc_inv_src_, 1.0f / static_cast<float>(w), 1.0f / static_cast<float>(h));
                if (easu_loc_ghosting_ >= 0) glUniform1f(easu_loc_ghosting_, std::clamp(ghosting, 0.0f, 1.0f));
                bind_and_draw_quad(true);
                draw_rcas_to_target(out_fbo, out_x, out_y, vp_w, vp_h, st_w, st_h, sharp, cc_strength);
                if (use_depth) draw_depth3d_to_screen(vp_x, vp_y, vp_w, vp_h, post);
                return;
            }

            if (eff_fsr == 2 && prog_temporal_ && ensure_stage_fbos(st_w, st_h, true)) {
                // Zero subpixel jitter for 2D/HUD crispness (N64-027)
                glBindFramebuffer(GL_FRAMEBUFFER, fbo_stage1_);
                glViewport(0, 0, st_w, st_h);
                glUseProgram(prog_temporal_);
                glActiveTexture(GL_TEXTURE0);
                glBindTexture(GL_TEXTURE_2D, input_tex);
                if (temp_loc_tex_ >= 0) glUniform1i(temp_loc_tex_, 0);
                glActiveTexture(GL_TEXTURE1);
                glBindTexture(GL_TEXTURE_2D, prev_tex);
                if (temp_loc_prev_ >= 0) glUniform1i(temp_loc_prev_, 1);
                glActiveTexture(GL_TEXTURE2);
                glBindTexture(GL_TEXTURE_2D, tex_history_);
                if (temp_loc_history_ >= 0) glUniform1i(temp_loc_history_, 2);
                if (temp_loc_src_size_ >= 0) glUniform2f(temp_loc_src_size_, static_cast<float>(w), static_cast<float>(h));
                if (temp_loc_inv_src_ >= 0) glUniform2f(temp_loc_inv_src_, 1.0f / static_cast<float>(w), 1.0f / static_cast<float>(h));
                if (temp_loc_inv_stage_ >= 0) glUniform2f(temp_loc_inv_stage_, 1.0f / static_cast<float>(st_w), 1.0f / static_cast<float>(st_h));
                if (temp_loc_jitter_ >= 0) glUniform2f(temp_loc_jitter_, 0.0f, 0.0f);
                if (temp_loc_reset_ >= 0) glUniform1f(temp_loc_reset_, history_valid_ ? 0.0f : 1.0f);
                if (temp_loc_ghosting_ >= 0) glUniform1f(temp_loc_ghosting_, std::clamp(ghosting, 0.0f, 1.0f));
                bind_and_draw_quad(true);
                draw_rcas_to_target(out_fbo, out_x, out_y, vp_w, vp_h, st_w, st_h, sharp, cc_strength);
                if (use_depth) draw_depth3d_to_screen(vp_x, vp_y, vp_w, vp_h, post);
                std::swap(fbo_stage1_, fbo_history_);
                std::swap(tex_stage1_, tex_history_);
                history_valid_ = true;
                fsr3_frame_idx_ = (fsr3_frame_idx_ + 1) & 15;
                return;
            }
        }

        draw_main_pass(out_fbo, input_tex, prev_tex, w, h, out_x, out_y, vp_w, vp_h,
                       display_mode, ghosting, cc_strength, is_grayscale, integer_scaling, false);
        if (use_depth) draw_depth3d_to_screen(vp_x, vp_y, vp_w, vp_h, post);
    }

    void draw_main_pass(GLuint out_fbo, GLuint input_tex, GLuint prev_tex, int w, int h,
                        int out_x, int out_y, int vp_w, int vp_h,
                        int display_mode, float ghosting, float cc_strength,
                        bool is_grayscale, bool integer_scaling, bool unflipped_uv) {
        glBindFramebuffer(GL_FRAMEBUFFER, out_fbo);
        glViewport(out_x, out_y, vp_w, vp_h);
        glUseProgram(prog_);
        if (loc_tex_ >= 0) {
            glActiveTexture(GL_TEXTURE0);
            glBindTexture(GL_TEXTURE_2D, input_tex);
            glUniform1i(loc_tex_, 0);
        }
        if (loc_prev_tex_ >= 0) {
            glActiveTexture(GL_TEXTURE1);
            glBindTexture(GL_TEXTURE_2D, prev_tex);
            glUniform1i(loc_prev_tex_, 1);
        }
        if (loc_lcd_size_ >= 0) glUniform2f(loc_lcd_size_, static_cast<float>(w), static_cast<float>(h));
        if (loc_render_size_ >= 0) glUniform2f(loc_render_size_, static_cast<float>(vp_w), static_cast<float>(vp_h));
        if (loc_display_mode_ >= 0) glUniform1i(loc_display_mode_, display_mode);
        if (loc_grayscale_ >= 0) glUniform1f(loc_grayscale_, is_grayscale ? 1.0f : 0.0f);
        if (loc_integer_ >= 0) glUniform1f(loc_integer_, integer_scaling ? 1.0f : 0.0f);
        if (loc_ghosting_ >= 0) glUniform1f(loc_ghosting_, std::clamp(ghosting, 0.0f, 1.0f));
        if (loc_cc_strength_ >= 0) glUniform1f(loc_cc_strength_, std::clamp(cc_strength, 0.0f, 1.0f));
        if (loc_red_ >= 0) glUniform3f(loc_red_, 1.0f, 0.0f, 0.0f);
        if (loc_green_ >= 0) glUniform3f(loc_green_, 0.0f, 1.0f, 0.0f);
        if (loc_blue_ >= 0) glUniform3f(loc_blue_, 0.0f, 0.0f, 1.0f);
        if (loc_gamma_ >= 0) glUniform1f(loc_gamma_, 2.2f);
        bind_and_draw_quad(unflipped_uv);
    }

    void upload_texture_pbo(const uint32_t* rgba, int w, int h) {
        if (!is_gles3_) {
            glTexSubImage2D(GL_TEXTURE_2D, 0, 0, 0, w, h, GL_RGBA, GL_UNSIGNED_BYTE, rgba);
            return;
        }
        const size_t bytes = static_cast<size_t>(w) * static_cast<size_t>(h) * sizeof(uint32_t);
        if (!pbo_[0]) glGenBuffers(2, pbo_);
        if (pbo_[0] && pbo_[1] && bytes > 0) {
            if (pbo_bytes_ != bytes) {
                for (int i = 0; i < 2; ++i) {
                    glBindBuffer(GL_PIXEL_UNPACK_BUFFER, pbo_[i]);
                    glBufferData(GL_PIXEL_UNPACK_BUFFER, static_cast<GLsizeiptr>(bytes), nullptr, GL_STREAM_DRAW);
                }
                pbo_bytes_ = bytes;
            }
            pbo_idx_ ^= 1;
            glBindBuffer(GL_PIXEL_UNPACK_BUFFER, pbo_[pbo_idx_]);
            void* mapped = glMapBufferRange(GL_PIXEL_UNPACK_BUFFER, 0, static_cast<GLsizeiptr>(bytes),
                                            GL_MAP_WRITE_BIT | GL_MAP_INVALIDATE_BUFFER_BIT);
            if (mapped) {
                std::memcpy(mapped, rgba, bytes);
                glUnmapBuffer(GL_PIXEL_UNPACK_BUFFER);
                glTexSubImage2D(GL_TEXTURE_2D, 0, 0, 0, w, h, GL_RGBA, GL_UNSIGNED_BYTE, nullptr);
                glBindBuffer(GL_PIXEL_UNPACK_BUFFER, 0);
                return;
            }
            glBindBuffer(GL_PIXEL_UNPACK_BUFFER, 0);
        }
        glTexSubImage2D(GL_TEXTURE_2D, 0, 0, 0, w, h, GL_RGBA, GL_UNSIGNED_BYTE, rgba);
    }

    void cache_post_uniforms() {
        if (prog_blit_) blit_loc_tex_ = glGetUniformLocation(prog_blit_, "u_tex");
        if (prog_fg_) {
            fg_loc_prev_ = glGetUniformLocation(prog_fg_, "u_prev_tex");
            fg_loc_cur_ = glGetUniformLocation(prog_fg_, "u_cur_tex");
            fg_loc_texel_ = glGetUniformLocation(prog_fg_, "u_texel_size");
            fg_loc_alpha_ = glGetUniformLocation(prog_fg_, "u_alpha");
        }
        if (prog_easu_) {
            easu_loc_tex_ = glGetUniformLocation(prog_easu_, "u_tex");
            easu_loc_prev_ = glGetUniformLocation(prog_easu_, "u_prev_tex");
            easu_loc_src_size_ = glGetUniformLocation(prog_easu_, "u_src_size");
            easu_loc_inv_src_ = glGetUniformLocation(prog_easu_, "u_inv_src_size");
            easu_loc_ghosting_ = glGetUniformLocation(prog_easu_, "u_ghosting");
        }
        if (prog_temporal_) {
            temp_loc_tex_ = glGetUniformLocation(prog_temporal_, "u_tex");
            temp_loc_prev_ = glGetUniformLocation(prog_temporal_, "u_prev_tex");
            temp_loc_history_ = glGetUniformLocation(prog_temporal_, "u_history_tex");
            temp_loc_src_size_ = glGetUniformLocation(prog_temporal_, "u_src_size");
            temp_loc_inv_src_ = glGetUniformLocation(prog_temporal_, "u_inv_src_size");
            temp_loc_inv_stage_ = glGetUniformLocation(prog_temporal_, "u_inv_stage_size");
            temp_loc_jitter_ = glGetUniformLocation(prog_temporal_, "u_jitter");
            temp_loc_reset_ = glGetUniformLocation(prog_temporal_, "u_reset_history");
            temp_loc_ghosting_ = glGetUniformLocation(prog_temporal_, "u_ghosting");
        }
        if (prog_rcas_) {
            rcas_loc_tex_ = glGetUniformLocation(prog_rcas_, "u_tex");
            rcas_loc_inv_tex_ = glGetUniformLocation(prog_rcas_, "u_inv_tex_size");
            rcas_loc_sharp_ = glGetUniformLocation(prog_rcas_, "u_sharpness");
            rcas_loc_cc_ = glGetUniformLocation(prog_rcas_, "u_color_correction_strength");
            rcas_loc_red_ = glGetUniformLocation(prog_rcas_, "u_red_color");
            rcas_loc_green_ = glGetUniformLocation(prog_rcas_, "u_green_color");
            rcas_loc_blue_ = glGetUniformLocation(prog_rcas_, "u_blue_color");
            rcas_loc_gamma_ = glGetUniformLocation(prog_rcas_, "u_input_gamma");
        }
        if (prog_depth3d_) {
            depth_loc_tex_ = glGetUniformLocation(prog_depth3d_, "u_tex");
            depth_loc_inv_size_ = glGetUniformLocation(prog_depth3d_, "u_inv_size");
            depth_loc_mode_ = glGetUniformLocation(prog_depth3d_, "u_depth_mode");
            depth_loc_strength_ = glGetUniformLocation(prog_depth3d_, "u_strength");
            depth_loc_tilt_ = glGetUniformLocation(prog_depth3d_, "u_tilt");
        }
    }

    static bool create_fbo_tex(GLuint& fbo, GLuint& tex, int w, int h, GLenum filter, bool is_gles3 = true) {
        if (w <= 0 || h <= 0) return false;
        if (!fbo) glGenFramebuffers(1, &fbo);
        if (!tex) glGenTextures(1, &tex);
        glActiveTexture(GL_TEXTURE0);
        glBindTexture(GL_TEXTURE_2D, tex);
        glTexImage2D(GL_TEXTURE_2D, 0, is_gles3 ? GL_RGBA8 : GL_RGBA, w, h, 0, GL_RGBA, GL_UNSIGNED_BYTE, nullptr);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, filter);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, filter);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
        glBindFramebuffer(GL_FRAMEBUFFER, fbo);
        glFramebufferTexture2D(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, tex, 0);
        GLenum st = glCheckFramebufferStatus(GL_FRAMEBUFFER);
        glBindFramebuffer(GL_FRAMEBUFFER, 0);
        return st == GL_FRAMEBUFFER_COMPLETE;
    }

    bool ensure_fg_fbo(int w, int h) {
        if (fbo_fg_ && tex_fg_ && fg_w_ == w && fg_h_ == h) return true;
        if (!create_fbo_tex(fbo_fg_, tex_fg_, w, h, GL_NEAREST, is_gles3_)) return false;
        fg_w_ = w; fg_h_ = h;
        return true;
    }

    bool ensure_depth_fbo(int w, int h) {
        if (fbo_depth_ && tex_depth_ && depth_w_ == w && depth_h_ == h) return true;
        if (!create_fbo_tex(fbo_depth_, tex_depth_, w, h, GL_LINEAR, is_gles3_)) return false;
        depth_w_ = w; depth_h_ = h;
        return true;
    }

    bool ensure_stage_fbos(int w, int h, bool need_history) {
        if (stage_w_ != w || stage_h_ != h || !fbo_stage1_ || !tex_stage1_) {
            if (!create_fbo_tex(fbo_stage1_, tex_stage1_, w, h, GL_LINEAR, is_gles3_)) return false;
            if (need_history && !create_fbo_tex(fbo_history_, tex_history_, w, h, GL_LINEAR, is_gles3_)) return false;
            stage_w_ = w; stage_h_ = h; history_valid_ = false;
            return true;
        }
        if (need_history && (!fbo_history_ || !tex_history_)) {
            if (!create_fbo_tex(fbo_history_, tex_history_, w, h, GL_LINEAR, is_gles3_)) return false;
            history_valid_ = false;
        }
        return true;
    }

    void draw_rcas_to_target(GLuint target_fbo, int vp_x, int vp_y, int vp_w, int vp_h,
                             int st_w, int st_h, float sharp, float cc_strength) {
        glBindFramebuffer(GL_FRAMEBUFFER, target_fbo);
        glViewport(vp_x, vp_y, vp_w, vp_h);
        glUseProgram(prog_rcas_);
        glActiveTexture(GL_TEXTURE0);
        glBindTexture(GL_TEXTURE_2D, tex_stage1_);
        if (rcas_loc_tex_ >= 0) glUniform1i(rcas_loc_tex_, 0);
        if (rcas_loc_inv_tex_ >= 0) glUniform2f(rcas_loc_inv_tex_, 1.0f / static_cast<float>(st_w), 1.0f / static_cast<float>(st_h));
        if (rcas_loc_sharp_ >= 0) glUniform1f(rcas_loc_sharp_, sharp);
        if (rcas_loc_cc_ >= 0) glUniform1f(rcas_loc_cc_, std::clamp(cc_strength, 0.0f, 1.0f));
        if (rcas_loc_red_ >= 0) glUniform3f(rcas_loc_red_, 1.0f, 0.0f, 0.0f);
        if (rcas_loc_green_ >= 0) glUniform3f(rcas_loc_green_, 0.0f, 1.0f, 0.0f);
        if (rcas_loc_blue_ >= 0) glUniform3f(rcas_loc_blue_, 0.0f, 0.0f, 1.0f);
        if (rcas_loc_gamma_ >= 0) glUniform1f(rcas_loc_gamma_, 2.2f);
        bind_and_draw_quad(false);
    }

    void draw_depth3d_to_screen(int vp_x, int vp_y, int vp_w, int vp_h, const PostProcessParams& post) {
        glBindFramebuffer(GL_FRAMEBUFFER, 0);
        glViewport(vp_x, vp_y, vp_w, vp_h);
        glUseProgram(prog_depth3d_);
        glActiveTexture(GL_TEXTURE0);
        glBindTexture(GL_TEXTURE_2D, tex_depth_);
        if (depth_loc_tex_ >= 0) glUniform1i(depth_loc_tex_, 0);
        if (depth_loc_inv_size_ >= 0) {
            glUniform2f(depth_loc_inv_size_, 1.0f / static_cast<float>(std::max(1, depth_w_)),
                        1.0f / static_cast<float>(std::max(1, depth_h_)));
        }
        if (depth_loc_mode_ >= 0) glUniform1i(depth_loc_mode_, post.depth_3d_mode);
        if (depth_loc_strength_ >= 0) glUniform1f(depth_loc_strength_, post.depth_3d_strength);
        if (depth_loc_tilt_ >= 0) glUniform2f(depth_loc_tilt_, post.depth_tilt_x, post.depth_tilt_y);
        bind_and_draw_quad(true);
    }

    void destroy_fbos() {
        if (fbo_fg_) { glDeleteFramebuffers(1, &fbo_fg_); fbo_fg_ = 0; }
        if (tex_fg_) { glDeleteTextures(1, &tex_fg_); tex_fg_ = 0; }
        if (fbo_stage1_) { glDeleteFramebuffers(1, &fbo_stage1_); fbo_stage1_ = 0; }
        if (tex_stage1_) { glDeleteTextures(1, &tex_stage1_); tex_stage1_ = 0; }
        if (fbo_history_) { glDeleteFramebuffers(1, &fbo_history_); fbo_history_ = 0; }
        if (tex_history_) { glDeleteTextures(1, &tex_history_); tex_history_ = 0; }
        if (fbo_depth_) { glDeleteFramebuffers(1, &fbo_depth_); fbo_depth_ = 0; }
        if (tex_depth_) { glDeleteTextures(1, &tex_depth_); tex_depth_ = 0; }
        fg_w_ = fg_h_ = stage_w_ = stage_h_ = depth_w_ = depth_h_ = 0;
    }

    GLuint prog_ = 0, prog_blit_ = 0, prog_fg_ = 0, prog_easu_ = 0, prog_temporal_ = 0, prog_rcas_ = 0, prog_depth3d_ = 0;
    PFNGLEGLIMAGETARGETTEXTURE2DOESPROC fn_egl_image_target_tex2d_ = nullptr;
    GLuint hw_ext_tex_ = 0;
    GLuint tex_[2] = {0, 0}, pbo_[2] = {0, 0};
    size_t pbo_bytes_ = 0;
    int pbo_idx_ = 0;
    GLuint vao_ = 0, vbo_ = 0, vao_fbo_ = 0, vbo_fbo_ = 0;
    GLuint fbo_fg_ = 0, tex_fg_ = 0;
    int fg_w_ = 0, fg_h_ = 0;
    GLuint fbo_stage1_ = 0, tex_stage1_ = 0, fbo_history_ = 0, tex_history_ = 0;
    int stage_w_ = 0, stage_h_ = 0;
    GLuint fbo_depth_ = 0, tex_depth_ = 0;
    int depth_w_ = 0, depth_h_ = 0;
    int cur_tex_ = 0;
    bool is_gles3_ = false;
    bool has_cur_ = false, has_prev_ = false, history_valid_ = false;
    uint64_t last_uploaded_seq_ = 0;
    int fsr3_frame_idx_ = 0, last_w_ = 0, last_h_ = 0;
    int tex_w_[2] = {0, 0}, tex_h_[2] = {0, 0};
    int surface_w_ = 1, surface_h_ = 1, rotation_deg_ = 0;
    GLint loc_tex_ = -1, loc_prev_tex_ = -1, loc_lcd_size_ = -1, loc_render_size_ = -1;
    GLint loc_display_mode_ = -1, loc_grayscale_ = -1, loc_integer_ = -1;
    GLint loc_cc_strength_ = -1, loc_red_ = -1, loc_green_ = -1, loc_blue_ = -1, loc_gamma_ = -1, loc_ghosting_ = -1;
    GLint blit_loc_tex_ = -1;
    GLint fg_loc_prev_ = -1, fg_loc_cur_ = -1, fg_loc_texel_ = -1, fg_loc_alpha_ = -1;
    GLint easu_loc_tex_ = -1, easu_loc_prev_ = -1, easu_loc_src_size_ = -1, easu_loc_inv_src_ = -1, easu_loc_ghosting_ = -1;
    GLint temp_loc_tex_ = -1, temp_loc_prev_ = -1, temp_loc_history_ = -1, temp_loc_src_size_ = -1, temp_loc_inv_src_ = -1;
    GLint temp_loc_inv_stage_ = -1, temp_loc_jitter_ = -1, temp_loc_reset_ = -1, temp_loc_ghosting_ = -1;
    GLint rcas_loc_tex_ = -1, rcas_loc_inv_tex_ = -1, rcas_loc_sharp_ = -1, rcas_loc_cc_ = -1;
    GLint rcas_loc_red_ = -1, rcas_loc_green_ = -1, rcas_loc_blue_ = -1, rcas_loc_gamma_ = -1;
    GLint depth_loc_tex_ = -1, depth_loc_inv_size_ = -1, depth_loc_mode_ = -1, depth_loc_strength_ = -1, depth_loc_tilt_ = -1;
};

static Gles3Renderer g_gles3;

bool gles_init(const std::string& shader_source) { return g_gles3.init(shader_source); }
void gles_resize(int w, int h) { g_gles3.resize(w, h); }
void gles_set_rotation(int deg) { g_gles3.set_rotation(deg); }
bool gles_render_hw_egl_image(void* egl_image, int w, int h, bool bottom_left_origin,
                              int vp_x, int vp_y, int vp_w, int vp_h,
                              int display_mode, float ghosting, float cc_strength,
                              bool is_grayscale, bool integer_scaling) {
    return g_gles3.render_hw_egl_image(egl_image, w, h, bottom_left_origin,
                                       vp_x, vp_y, vp_w, vp_h,
                                       display_mode, ghosting, cc_strength, is_grayscale, integer_scaling);
}
void gles_render(const uint32_t* rgba, int w, int h, int vp_x, int vp_y, int vp_w, int vp_h,
                 int display_mode, float ghosting, float cc_strength, bool is_grayscale, bool integer_scaling) {
    g_gles3.render(rgba, w, h, vp_x, vp_y, vp_w, vp_h, display_mode, ghosting, cc_strength, is_grayscale, integer_scaling);
}
void gles_destroy() { g_gles3.destroy(); }

} // namespace storm

#endif // ANDROID
