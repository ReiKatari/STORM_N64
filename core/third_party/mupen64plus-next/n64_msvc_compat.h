#ifndef STORM_N64_MSVC_COMPAT_H
#define STORM_N64_MSVC_COMPAT_H

#ifdef _MSC_VER
#include <direct.h>
#include <stddef.h>
#include <stdlib.h>
#include <stdio.h>
#include <string.h>
#include <math.h>

#ifndef HAVE_SSIZE_T
#if defined(_WIN64)
typedef __int64 ssize_t;
#elif defined(_WIN32)
typedef int ssize_t;
#endif
#endif

#ifndef mkdir
#define mkdir(dirname, unused) _mkdir(dirname)
#endif
#ifndef strcasecmp
#define strcasecmp _stricmp
#endif
#ifndef strncasecmp
#define strncasecmp _strnicmp
#endif

#ifndef PATH_MAX
#define PATH_MAX _MAX_PATH
#endif

#pragma warning(disable : 4800 4805 4244 4305 4146 4267 4723 4996)
#endif

#endif
