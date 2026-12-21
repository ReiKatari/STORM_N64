cmake_minimum_required(VERSION 3.22)
project(storm_n64_core LANGUAGES C CXX)


# STORM Fast-Build: auto-enable sccache / ccache compiler launcher when available
if((ANDROID OR NOT MSVC) AND NOT CMAKE_C_COMPILER_LAUNCHER AND NOT CMAKE_CXX_COMPILER_LAUNCHER)
    find_program(STORM_SCCACHE_BIN NAMES sccache sccache.exe ccache ccache.exe
        PATHS
            "$ENV{LOCALAPPDATA}/Microsoft/WinGet/Packages/Mozilla.sccache_Microsoft.Winget.Source_8wekyb3d8bbwe/sccache-v0.21.0-x86_64-pc-windows-msvc"
            "$ENV{LOCALAPPDATA}/Microsoft/WinGet/Links"
        NO_CMAKE_FIND_ROOT_PATH
    )
    if(STORM_SCCACHE_BIN)
        message(STATUS "STORM Fast-Build: using compiler cache ${STORM_SCCACHE_BIN}")
        set(CMAKE_C_COMPILER_LAUNCHER "${STORM_SCCACHE_BIN}")
        set(CMAKE_CXX_COMPILER_LAUNCHER "${STORM_SCCACHE_BIN}")
    endif()
endif()

set(CMAKE_C_STANDARD 11)
set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
set(CMAKE_POSITION_INDEPENDENT_CODE ON)

option(STORM_N64_BUILD_TESTS "Build desktop smoke test executable" ON)

if(MSVC)
    add_compile_options(/MP2 /Gy /wd4244 /wd4267 /wd4146 /wd4996)
    add_link_options($<$<NOT:$<CONFIG:Debug>>:/OPT:REF> $<$<NOT:$<CONFIG:Debug>>:/OPT:ICF>)
    add_compile_definitions(_CRT_SECURE_NO_WARNINGS NOMINMAX WIN32_LEAN_AND_MEAN)
endif()

set(MUPEN_DIR "${CMAKE_CURRENT_SOURCE_DIR}/third_party/mupen64plus-next")
set(LIBRETRO_COMMON_DIR "${MUPEN_DIR}/libretro-common")

# ------------------------------------------------------------------------------
# 1. rcheevos static library (RetroAchievements hashing + runtime)
# ------------------------------------------------------------------------------
file(GLOB_RECURSE RCHEEVOS_SRC
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/rcheevos/src/api/*.c"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/rcheevos/src/hash/*.c"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/rcheevos/src/runtime/*.c"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/rcheevos/src/util/*.c"
)
add_library(rcheevos STATIC ${RCHEEVOS_SRC})
target_include_directories(rcheevos
    PUBLIC "${CMAKE_CURRENT_SOURCE_DIR}/third_party/rcheevos/include"
    PRIVATE "${CMAKE_CURRENT_SOURCE_DIR}/third_party/rcheevos/src"
)
target_compile_definitions(rcheevos PRIVATE RC_HASH_NO_DISC RC_HASH_NO_ENCRYPTED)
if(MSVC)
    target_compile_options(rcheevos PRIVATE /wd4244 /wd4267 /wd4996 $<$<NOT:$<CONFIG:Debug>>:/O2> $<$<NOT:$<CONFIG:Debug>>:/Oi> $<$<NOT:$<CONFIG:Debug>>:/Ot>)
else()
    target_compile_options(rcheevos PRIVATE $<$<NOT:$<CONFIG:Debug>>:-O3> $<$<NOT:$<CONFIG:Debug>>:-fno-math-errno> $<$<NOT:$<CONFIG:Debug>>:-fno-trapping-math> $<$<NOT:$<CONFIG:Debug>>:-fomit-frame-pointer> $<$<NOT:$<CONFIG:Debug>>:-fno-semantic-interposition>)
    if(ANDROID AND CMAKE_ANDROID_ARCH_ABI STREQUAL "armeabi-v7a")
        target_compile_definitions(rcheevos PRIVATE _FILE_OFFSET_BITS=64)
    endif()
endif()

# ------------------------------------------------------------------------------
# 3. Oboe & libadrenotools (Android only)
# ------------------------------------------------------------------------------
if(ANDROID)
    option(STORM_ENABLE_ADRENOTOOLS "Enable libadrenotools custom Vulkan driver loader on arm64-v8a" ON)
    add_subdirectory(third_party/oboe EXCLUDE_FROM_ALL)
    if(CMAKE_ANDROID_ARCH_ABI STREQUAL "arm64-v8a" AND STORM_ENABLE_ADRENOTOOLS)
        add_subdirectory(third_party/libadrenotools EXCLUDE_FROM_ALL)
    endif()
endif()

# ------------------------------------------------------------------------------
# 4. Unified storm_n64_core shared library (loads mupen64plus_next_libretro)
# ------------------------------------------------------------------------------
set(STORM_CORE_SRC
    src/storm_n64_core.cpp
    src/storm_n64_state.cpp
    src/storm_rom_loader.cpp
    src/storm_n64_env.cpp
    src/storm_hw_gl.cpp
    src/storm_compiler.cpp
    src/storm_color_lut.cpp
    src/storm_audio_dsp.cpp
    src/storm_rewind.cpp
    src/storm_patcher.cpp
    src/storm_cheats.cpp
    src/storm_upscaler.cpp
    src/storm_mem_search.cpp
    src/storm_ra_runtime.cpp
    src/storm_netplay_transport.cpp
)

if(ANDROID)
    list(APPEND STORM_CORE_SRC
        jni/storm_n64_jni.cpp
        jni/storm_n64_jni_video.cpp
        jni/storm_n64_jni_extras.cpp
        jni/storm_oboe_audio.cpp
        jni/storm_librashader.cpp
        jni/storm_slang_previewer.cpp
        jni/storm_gles3_renderer.cpp
        jni/storm_vulkan_loader.cpp
        jni/storm_vulkan_context.cpp
        jni/storm_vulkan_pipeline.cpp
        jni/storm_vulkan_renderer.cpp
        jni/storm_adpf.cpp
        jni/storm_cpu_policy.cpp
    )
endif()

add_library(storm_n64_core SHARED ${STORM_CORE_SRC})
target_include_directories(storm_n64_core
    PUBLIC "${CMAKE_CURRENT_SOURCE_DIR}/include"
    PRIVATE
        "${CMAKE_CURRENT_SOURCE_DIR}/src"
        "${CMAKE_CURRENT_SOURCE_DIR}/jni"
        "${LIBRETRO_COMMON_DIR}/include"
        "${CMAKE_CURRENT_SOURCE_DIR}/third_party/rcheevos/include"
        "${CMAKE_CURRENT_SOURCE_DIR}/third_party/librashader"
)
target_compile_definitions(storm_n64_core PRIVATE STORM_N64_EXPORTS)
if(MSVC)
    target_compile_options(storm_n64_core PRIVATE $<$<NOT:$<CONFIG:Debug>>:/O2> $<$<NOT:$<CONFIG:Debug>>:/Oi> $<$<NOT:$<CONFIG:Debug>>:/Ot> $<$<NOT:$<CONFIG:Debug>>:/Oy>)
else()
    target_compile_options(storm_n64_core PRIVATE $<$<NOT:$<CONFIG:Debug>>:-O3> $<$<NOT:$<CONFIG:Debug>>:-fno-math-errno> $<$<NOT:$<CONFIG:Debug>>:-fno-trapping-math> $<$<NOT:$<CONFIG:Debug>>:-fomit-frame-pointer> $<$<NOT:$<CONFIG:Debug>>:-funroll-loops> $<$<NOT:$<CONFIG:Debug>>:-fno-semantic-interposition>)
    if(CMAKE_CXX_COMPILER_ID MATCHES "Clang")
        target_compile_options(storm_n64_core PRIVATE $<$<NOT:$<CONFIG:Debug>>:-fvectorize> $<$<NOT:$<CONFIG:Debug>>:-fslp-vectorize>)
    endif()
endif()

target_link_libraries(storm_n64_core PRIVATE rcheevos)

if(ANDROID)
    target_link_libraries(storm_n64_core PRIVATE oboe GLESv3 EGL android log z dl)
    target_link_options(storm_n64_core PRIVATE "-Wl,-z,max-page-size=16384" "-Wl,-Bsymbolic-functions")
    if(CMAKE_ANDROID_ARCH_ABI STREQUAL "arm64-v8a")
        target_compile_options(storm_n64_core PRIVATE $<$<NOT:$<CONFIG:Debug>>:-march=armv8-a> $<$<NOT:$<CONFIG:Debug>>:-mtune=cortex-a55>)
        if(STORM_ENABLE_ADRENOTOOLS)
            target_link_libraries(storm_n64_core PRIVATE adrenotools)
            target_compile_definitions(storm_n64_core PRIVATE STORM_HAS_ADRENOTOOLS=1 STORM_ENABLE_ADRENOTOOLS=1)
        endif()
    elseif(CMAKE_ANDROID_ARCH_ABI STREQUAL "armeabi-v7a")
        target_compile_definitions(storm_n64_core PRIVATE _FILE_OFFSET_BITS=64)
    endif()
elseif(WIN32)
    target_link_libraries(storm_n64_core PRIVATE ws2_32 shlwapi opengl32 user32 gdi32)
    set_target_properties(storm_n64_core PROPERTIES PREFIX "" OUTPUT_NAME "storm_n64_core")
    if(EXISTS "${CMAKE_CURRENT_SOURCE_DIR}/prebuilt/win64/mupen64plus_next_libretro.dll")
        add_custom_command(TARGET storm_n64_core POST_BUILD
            COMMAND ${CMAKE_COMMAND} -E copy_if_different
                "${CMAKE_CURRENT_SOURCE_DIR}/prebuilt/win64/mupen64plus_next_libretro.dll"
                "$<TARGET_FILE_DIR:storm_n64_core>/mupen64plus_next_libretro.dll"
        )
    endif()
endif()

if(MSVC AND CMAKE_SIZEOF_VOID_P EQUAL 8 AND NOT CMAKE_SYSTEM_PROCESSOR MATCHES "ARM64|aarch64")
    set_source_files_properties("src/storm_compiler.cpp" "src/storm_upscaler.cpp" PROPERTIES COMPILE_OPTIONS "/arch:AVX2")
endif()

if(NOT ANDROID AND STORM_N64_BUILD_TESTS)
    add_executable(core_smoke_test tests/core_smoke_test.cpp)
    target_include_directories(core_smoke_test PRIVATE "${CMAKE_CURRENT_SOURCE_DIR}/include" "${CMAKE_CURRENT_SOURCE_DIR}/src")
    target_link_libraries(core_smoke_test PRIVATE storm_n64_core)
endif()
