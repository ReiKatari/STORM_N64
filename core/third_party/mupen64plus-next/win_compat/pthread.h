#ifndef _STORM_N64_WIN_PTHREAD_H
#define _STORM_N64_WIN_PTHREAD_H

#ifndef WIN32_LEAN_AND_MEAN
#define WIN32_LEAN_AND_MEAN
#endif
#include <windows.h>
#include <stdlib.h>

typedef HANDLE pthread_t;
typedef void pthread_attr_t;
typedef SRWLOCK pthread_mutex_t;
typedef void pthread_mutexattr_t;

#define PTHREAD_MUTEX_INITIALIZER SRWLOCK_INIT

struct storm_pthread_start_arg {
    void* (*fn)(void*);
    void* arg;
};

static DWORD WINAPI storm_pthread_trampoline(LPVOID p) {
    struct storm_pthread_start_arg* s = (struct storm_pthread_start_arg*)p;
    void* (*fn)(void*) = s->fn;
    void* arg = s->arg;
    free(s);
    fn(arg);
    return 0;
}

static __inline int pthread_create(pthread_t* thread, const pthread_attr_t* attr,
                                   void* (*start_routine)(void*), void* arg) {
    struct storm_pthread_start_arg* s =
        (struct storm_pthread_start_arg*)malloc(sizeof(struct storm_pthread_start_arg));
    (void)attr;
    if (!s) return -1;
    s->fn = start_routine;
    s->arg = arg;
    *thread = CreateThread(NULL, 0, storm_pthread_trampoline, s, 0, NULL);
    if (!*thread) {
        free(s);
        return -1;
    }
    return 0;
}

static __inline int pthread_join(pthread_t thread, void** retval) {
    (void)retval;
    if (!thread) return 0;
    WaitForSingleObject(thread, INFINITE);
    CloseHandle(thread);
    return 0;
}

static __inline int pthread_mutex_init(pthread_mutex_t* mutex, const pthread_mutexattr_t* attr) {
    (void)attr;
    InitializeSRWLock(mutex);
    return 0;
}

static __inline int pthread_mutex_destroy(pthread_mutex_t* mutex) {
    (void)mutex;
    return 0;
}

static __inline int pthread_mutex_lock(pthread_mutex_t* mutex) {
    AcquireSRWLockExclusive(mutex);
    return 0;
}

static __inline int pthread_mutex_unlock(pthread_mutex_t* mutex) {
    ReleaseSRWLockExclusive(mutex);
    return 0;
}

#endif
