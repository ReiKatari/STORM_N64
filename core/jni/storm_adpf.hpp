#pragma once

#include <cstdint>
#include <sys/types.h>

namespace storm {

class AdpfHintSession {
public:
    AdpfHintSession();
    ~AdpfHintSession();

    void begin_session(pid_t tid, int64_t target_duration_ns = 16666667LL);
    void report_actual_duration(int64_t actual_duration_ns);
    void update_target_duration(int64_t target_duration_ns);
    void close_session();

private:
    void* manager_ = nullptr;
    void* session_ = nullptr;
    pid_t bound_tid_ = 0;

    using PFN_getManager = void* (*)();
    using PFN_createSession = void* (*)(void*, const int32_t*, size_t, int64_t);
    using PFN_closeSession = void (*)(void*);
    using PFN_reportActual = int (*)(void*, int64_t);
    using PFN_updateTarget = int (*)(void*, int64_t);

    PFN_getManager fn_get_manager_ = nullptr;
    PFN_createSession fn_create_session_ = nullptr;
    PFN_closeSession fn_close_session_ = nullptr;
    PFN_reportActual fn_report_actual_ = nullptr;
    PFN_updateTarget fn_update_target_ = nullptr;
};

} // namespace storm
