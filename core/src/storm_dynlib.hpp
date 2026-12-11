#ifndef STORM_DYNLIB_HPP
#define STORM_DYNLIB_HPP

#include <mutex>
#include <string>
#include <unordered_map>

#ifdef _WIN32
#ifndef WIN32_LEAN_AND_MEAN
#define WIN32_LEAN_AND_MEAN
#endif
#include <windows.h>
#else
#include <dlfcn.h>
#endif

namespace storm {

class StormDynLib {
public:
    StormDynLib() = default;
    ~StormDynLib() { unload(); }

    StormDynLib(const StormDynLib&) = delete;
    StormDynLib& operator=(const StormDynLib&) = delete;

    bool load_near_self(const char* lib_filename) {
        unload();
        if (!lib_filename || !lib_filename[0]) return false;

        std::lock_guard<std::mutex> lock(cache_mutex());
        auto& cache = handle_cache();
        auto it = cache.find(lib_filename);
        if (it != cache.end() && it->second.handle) {
            handle_ = it->second.handle;
            loaded_path_ = it->second.path;
            return true;
        }

#ifdef _WIN32
        HMODULE self_mod = nullptr;
        GetModuleHandleExW(
            GET_MODULE_HANDLE_EX_FLAG_FROM_ADDRESS | GET_MODULE_HANDLE_EX_FLAG_UNCHANGED_REFCOUNT,
            reinterpret_cast<LPCWSTR>(&self_anchor),
            &self_mod);
        wchar_t self_path[MAX_PATH] = {};
        if (self_mod && GetModuleFileNameW(self_mod, self_path, MAX_PATH) > 0) {
            std::wstring dir(self_path);
            auto pos = dir.find_last_of(L"\\/");
            if (pos != std::wstring::npos) {
                dir.resize(pos + 1);
                int wlen = MultiByteToWideChar(CP_UTF8, 0, lib_filename, -1, nullptr, 0);
                if (wlen > 0) {
                    std::wstring wlib(static_cast<size_t>(wlen - 1), L'\0');
                    MultiByteToWideChar(CP_UTF8, 0, lib_filename, -1, &wlib[0], wlen);
                    std::wstring full = dir + wlib;
                    handle_ = LoadLibraryExW(full.c_str(), nullptr, LOAD_WITH_ALTERED_SEARCH_PATH);
                    if (handle_) {
                        loaded_path_ = narrow_from_wide(full);
                        cache[lib_filename] = CachedLib{handle_, loaded_path_};
                        return true;
                    }
                }
            }
        }
        int wlen = MultiByteToWideChar(CP_UTF8, 0, lib_filename, -1, nullptr, 0);
        if (wlen > 0) {
            std::wstring wlib(static_cast<size_t>(wlen - 1), L'\0');
            MultiByteToWideChar(CP_UTF8, 0, lib_filename, -1, &wlib[0], wlen);
            handle_ = LoadLibraryW(wlib.c_str());
            if (handle_) {
                loaded_path_ = lib_filename;
                cache[lib_filename] = CachedLib{handle_, loaded_path_};
                return true;
            }
        }
        return false;
#else
        Dl_info info{};
        if (dladdr(reinterpret_cast<const void*>(&self_anchor), &info) != 0 && info.dli_fname) {
            std::string dir(info.dli_fname);
            auto pos = dir.find_last_of('/');
            if (pos != std::string::npos) {
                dir.resize(pos + 1);
                std::string full = dir + lib_filename;
                handle_ = dlopen(full.c_str(), RTLD_NOW | RTLD_LOCAL);
                if (handle_) {
                    loaded_path_ = full;
                    cache[lib_filename] = CachedLib{handle_, loaded_path_};
                    return true;
                }
            }
        }
        handle_ = dlopen(lib_filename, RTLD_NOW | RTLD_LOCAL);
        if (handle_) {
            loaded_path_ = lib_filename;
            cache[lib_filename] = CachedLib{handle_, loaded_path_};
            return true;
        }
        return false;
#endif
    }

    // Intentionally keep heavy C++/JIT/EGL libretro libraries pinned process-wide
    // instead of calling dlclose()/FreeLibrary() on game close (prevents SIGSEGV on exit).
    void unload() {
        handle_ = nullptr;
        loaded_path_.clear();
    }

    template <typename Fn>
    bool symbol(const char* name, Fn& out_fn) const {
        out_fn = nullptr;
        if (!handle_ || !name) return false;
#ifdef _WIN32
        FARPROC p = GetProcAddress(handle_, name);
        if (!p) return false;
        out_fn = reinterpret_cast<Fn>(p);
        return true;
#else
        void* p = dlsym(handle_, name);
        if (!p) return false;
        out_fn = reinterpret_cast<Fn>(p);
        return true;
#endif
    }

    bool is_loaded() const { return handle_ != nullptr; }
    const std::string& loaded_path() const { return loaded_path_; }

private:
#ifdef _WIN32
    using HandleT = HMODULE;
#else
    using HandleT = void*;
#endif
    struct CachedLib {
        HandleT handle = nullptr;
        std::string path;
    };
    static std::mutex& cache_mutex() {
        static std::mutex mu;
        return mu;
    }
    static std::unordered_map<std::string, CachedLib>& handle_cache() {
        static std::unordered_map<std::string, CachedLib> map;
        return map;
    }
    static void self_anchor() {}
#ifdef _WIN32
    static std::string narrow_from_wide(const std::wstring& ws) {
        if (ws.empty()) return {};
        int len = WideCharToMultiByte(CP_UTF8, 0, ws.c_str(), static_cast<int>(ws.size()), nullptr, 0, nullptr, nullptr);
        if (len <= 0) return {};
        std::string out(static_cast<size_t>(len), '\0');
        WideCharToMultiByte(CP_UTF8, 0, ws.c_str(), static_cast<int>(ws.size()), &out[0], len, nullptr, nullptr);
        return out;
    }
#endif
    HandleT handle_ = nullptr;
    std::string loaded_path_;
};

} // namespace storm

#endif // STORM_DYNLIB_HPP
