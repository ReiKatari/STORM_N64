#ifndef STORM_LIBRASHADER_HPP
#define STORM_LIBRASHADER_HPP

#ifdef ANDROID

#include <GLES3/gl3.h>
#ifndef LIBRA_RUNTIME_OPENGL
#define LIBRA_RUNTIME_OPENGL 1
#endif
#include "librashader.h"

#include <cstdint>
#include <string>

namespace storm {

class StormLibraShader {
public:
    StormLibraShader() = default;
    ~StormLibraShader();

    StormLibraShader(const StormLibraShader&) = delete;
    StormLibraShader& operator=(const StormLibraShader&) = delete;

    static bool is_available();
    static const void* android_gl_loader(const char* name);

    bool create_gl_chain(const std::string& preset_path, std::string& out_status);
    bool run_gl_chain(GLuint src_tex, uint32_t src_w, uint32_t src_h,
                      GLuint dst_tex, uint32_t dst_w, uint32_t dst_h,
                      uint64_t frame_count, int rotation_deg, float target_fps,
                      std::string& out_status);
    void reset_gl_chain();

    bool has_chain() const { return chain_ != nullptr; }
    const std::string& active_preset() const { return active_preset_; }

private:
    libra_gl_filter_chain_t chain_ = nullptr;
    std::string active_preset_;
};

} // namespace storm

#endif // ANDROID
#endif // STORM_LIBRASHADER_HPP
