#ifdef ANDROID

#include "storm_cpu_policy.hpp"
#include <algorithm>
#include <android/log.h>
#include <cstdint>
#include <cstdio>
#include <sched.h>
#include <vector>

namespace storm {

static bool read_cpu_capacity(size_t cpu, uint32_t& out_val) {
    static constexpr const char* kPaths[] = {
        "/sys/devices/system/cpu/cpu%zu/cpu_capacity",
        "/sys/devices/system/cpu/cpu%zu/cpufreq/cpuinfo_max_freq",
        "/sys/devices/system/cpu/cpu%zu/cpufreq/scaling_max_freq",
    };
    for (const char* fmt : kPaths) {
        char path[128];
        std::snprintf(path, sizeof(path), fmt, cpu);
        FILE* f = std::fopen(path, "r");
        if (!f) continue;
        unsigned long val = 0;
        int rc = std::fscanf(f, "%lu", &val);
        std::fclose(f);
        if (rc == 1 && val > 0) {
            out_val = static_cast<uint32_t>(val);
            return true;
        }
    }
    return false;
}

void pin_current_thread_to_big_cores(bool enable) {
    cpu_set_t current;
    CPU_ZERO(&current);
    if (sched_getaffinity(0, sizeof(current), &current) != 0) return;

    if (!enable) {
        cpu_set_t all;
        CPU_ZERO(&all);
        for (size_t cpu = 0; cpu < 64 && cpu < CPU_SETSIZE; ++cpu) {
            uint32_t cap = 0;
            if (read_cpu_capacity(cpu, cap)) CPU_SET(cpu, &all);
        }
        if (CPU_COUNT(&all) > 0) sched_setaffinity(0, sizeof(all), &all);
        return;
    }

    struct CoreCap { size_t cpu; uint32_t cap; };
    std::vector<CoreCap> cores;
    for (size_t cpu = 0; cpu < CPU_SETSIZE && cpu < 64; ++cpu) {
        if (!CPU_ISSET(cpu, &current)) continue;
        uint32_t cap = 0;
        if (read_cpu_capacity(cpu, cap)) {
            cores.push_back({ cpu, cap });
        }
    }
    if (cores.size() < 2) return;

    uint32_t min_cap = cores[0].cap;
    uint32_t max_cap = cores[0].cap;
    for (const auto& c : cores) {
        min_cap = std::min(min_cap, c.cap);
        max_cap = std::max(max_cap, c.cap);
    }
    if (max_cap <= min_cap) return; // Homogeneous

    // Pick big + prime cores strictly above the LITTLE cluster floor
    cpu_set_t big_set;
    CPU_ZERO(&big_set);
    for (const auto& c : cores) {
        if (c.cap > min_cap) {
            CPU_SET(c.cpu, &big_set);
        }
    }
    if (CPU_COUNT(&big_set) >= 1) {
        int res = sched_setaffinity(0, sizeof(big_set), &big_set);
        __android_log_print(ANDROID_LOG_INFO, "StormCpuPolicy",
                            "Pinned emulation thread to %d big/prime cores (res=%d, min=%u, max=%u)",
                            CPU_COUNT(&big_set), res, min_cap, max_cap);
    }
}

} // namespace storm

#endif
