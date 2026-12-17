#ifdef ANDROID

#include "storm_adpf.hpp"
#include <algorithm>
#include <dlfcn.h>
#include <unistd.h>
#include <sys/syscall.h>
#include <sys/system_properties.h>
#include <android/api-level.h>
#include <cstring>
#include <cctype>

namespace storm {

static bool is_adpf_safe_device() {
    // Android 13 (API 33) vendor PowerHAL on Rockchip/Amlogic/Allwinner TV boxes
    // (e.g. H96 MAX V58 / RK3588) can stall or crash after ~1000 ADPF binder reports.
    if (android_get_device_api_level() < 34) return false;
    char prop[PROP_VALUE_MAX] = {};
    const char* keys[] = { "ro.board.platform", "ro.hardware", "ro.soc.manufacturer" };
    for (const char* k : keys) {
        prop[0] = '\0';
        if (__system_property_get(k, prop) > 0) {
            for (char* c = prop; *c; ++c) *c = static_cast<char>(std::tolower(static_cast<unsigned char>(*c)));
            if (std::strstr(prop, "rk") || std::strstr(prop, "rockchip") ||
                std::strstr(prop, "amlogic") || std::strstr(prop, "meson") ||
                std::strstr(prop, "allwinner") || std::strstr(prop, "sunxi")) {
                return false;
            }
        }
    }
    return true;
}

AdpfHintSession::AdpfHintSession() {
    void* handle = dlopen("libandroid.so", RTLD_NOW);
    if (!handle) return;

    fn_get_manager_ = reinterpret_cast<PFN_getManager>(dlsym(handle, "APerformanceHint_getManager"));
    fn_create_session_ = reinterpret_cast<PFN_createSession>(dlsym(handle, "APerformanceHint_createSession"));
    fn_close_session_ = reinterpret_cast<PFN_closeSession>(dlsym(handle, "APerformanceHint_closeSession"));
    fn_report_actual_ = reinterpret_cast<PFN_reportActual>(dlsym(handle, "APerformanceHint_reportActualWorkDuration"));
    fn_update_target_ = reinterpret_cast<PFN_updateTarget>(dlsym(handle, "APerformanceHint_updateTargetWorkDuration"));

    if (!fn_get_manager_ || !fn_create_session_ || !fn_close_session_ || !fn_report_actual_ || !fn_update_target_) {
        fn_get_manager_ = nullptr;
        return;
    }
    manager_ = fn_get_manager_();
}

AdpfHintSession::~AdpfHintSession() {
    close_session();
}

void AdpfHintSession::begin_session(pid_t tid, int64_t target_duration_ns) {
    if (!manager_) return;
    if (tid <= 0) {
        tid = static_cast<pid_t>(syscall(SYS_gettid));
    }
    if (session_ && bound_tid_ == tid) return;
    close_session();
    int32_t tids[1] = { static_cast<int32_t>(tid) };
    session_ = fn_create_session_(manager_, tids, 1, target_duration_ns);
    bound_tid_ = tid;
}

void AdpfHintSession::report_actual_duration(int64_t actual_duration_ns) {
    if (!session_ || actual_duration_ns <= 0) return;
    static thread_local uint32_t tl_report_div = 0;
    if ((++tl_report_div & 7u) != 0u) return;
    const int64_t clamped = std::clamp<int64_t>(
        actual_duration_ns,
        static_cast<int64_t>(100000),
        static_cast<int64_t>(100000000)
    );
    fn_report_actual_(session_, clamped);
}

void AdpfHintSession::update_target_duration(int64_t target_duration_ns) {
    if (!session_ || target_duration_ns <= 0) return;
    fn_update_target_(session_, target_duration_ns);
}

void AdpfHintSession::close_session() {
    if (session_ && fn_close_session_) {
        fn_close_session_(session_);
    }
    session_ = nullptr;
    bound_tid_ = 0;
}

} // namespace storm

#endif
