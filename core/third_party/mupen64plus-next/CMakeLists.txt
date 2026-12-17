cmake_minimum_required(VERSION 3.22.1)

project(mupen64plus_next_libretro LANGUAGES C CXX)

set(CMAKE_C_STANDARD 11)
set(CMAKE_C_STANDARD_REQUIRED ON)
set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
set(CMAKE_POSITION_INDEPENDENT_CODE ON)

if(EXISTS "${CMAKE_CURRENT_SOURCE_DIR}/Makefile.common")
    set(MUPEN_ROOT "${CMAKE_CURRENT_SOURCE_DIR}" CACHE PATH "Path to mupen64plus-libretro-nx source")
else()
    set(MUPEN_ROOT "${CMAKE_CURRENT_LIST_DIR}/../../wave_c_cores/mupen64plus-libretro-nx" CACHE PATH "Path to mupen64plus-libretro-nx source")
endif()

if(NOT EXISTS "${MUPEN_ROOT}/Makefile.common")
    message(FATAL_ERROR "MUPEN_ROOT (${MUPEN_ROOT}) does not contain Makefile.common")
endif()

# Renderer & Feature Options
if(ANDROID)
    option(FORCE_GLES3 "Use OpenGL ES 3" ON)
    option(FORCE_GLES "Use OpenGL ES 2" OFF)
else()
    option(FORCE_GLES3 "Use OpenGL ES 3" OFF)
    option(FORCE_GLES "Use OpenGL ES 2" OFF)
endif()

option(HAVE_OPENGL "Use Desktop OpenGL (disabled automatically when GLES/GLES3 is enabled)" ON)
option(USE_CORE_GL_PROFILE "Pass -DCORE for desktop GL core profile switching" OFF)
option(HAVE_THR_AL "Enable Angrylion Threaded Software RDP" ON)
option(HAVE_LLE "Enable CXD4 LLE RSP" ON)
option(HAVE_PARALLEL_RDP "Enable ParaLLEl-RDP Vulkan Renderer" ON)
option(HAVE_NEON "Enable ARM64 NEON optimizations" ON)

set(WITH_DYNAREC "AUTO" CACHE STRING "Dynarec architecture: AUTO, NONE, aarch64, arm, x86_64, x86")

# Resolve dynarec target
set(_DYNAREC_MODE "NONE")
if(WITH_DYNAREC STREQUAL "AUTO")
    if(ANDROID)
        if(CMAKE_ANDROID_ARCH_ABI STREQUAL "arm64-v8a")
            set(_DYNAREC_MODE "aarch64")
        elseif(CMAKE_ANDROID_ARCH_ABI STREQUAL "armeabi-v7a")
            set(_DYNAREC_MODE "arm")
        elseif(CMAKE_ANDROID_ARCH_ABI STREQUAL "x86_64")
            set(_DYNAREC_MODE "x86_64")
        elseif(CMAKE_ANDROID_ARCH_ABI STREQUAL "x86")
            set(_DYNAREC_MODE "x86")
        endif()
    elseif(MSVC)
        # MSVC x64 has no built-in NASM toolchain; use Cached/Pure Interpreter cleanly via NO_ASM
        set(_DYNAREC_MODE "NONE")
    elseif(CMAKE_SYSTEM_PROCESSOR MATCHES "aarch64|arm64|ARM64")
        set(_DYNAREC_MODE "aarch64")
    endif()
else()
    set(_DYNAREC_MODE "${WITH_DYNAREC}")
endif()

set(CORE_DIR "${MUPEN_ROOT}/mupen64plus-core")
set(RSPDIR "${MUPEN_ROOT}/mupen64plus-rsp-hle")
set(CXD4DIR "${MUPEN_ROOT}/mupen64plus-rsp-cxd4")
set(LIBRETRO_DIR "${MUPEN_ROOT}/libretro")
set(LIBRETRO_COMM_DIR "${MUPEN_ROOT}/libretro-common")
set(AUDIO_LIBRETRO_DIR "${MUPEN_ROOT}/custom/mupen64plus-core/plugin/audio_libretro")
set(VIDEODIR_GLIDEN64 "${MUPEN_ROOT}/GLideN64")
set(VIDEODIR_ANGRYLION "${MUPEN_ROOT}/mupen64plus-video-angrylion")
set(VIDEODIR_PARALLEL "${MUPEN_ROOT}/mupen64plus-video-paraLLEl")
set(PARALLEL_RDP_IMPL "${VIDEODIR_PARALLEL}/parallel-rdp")
set(MINIZIP_DIR "${CORE_DIR}/subprojects/minizip")
set(LIBPNG_DIR "${MUPEN_ROOT}/custom/dependencies/libpng")
set(XXHASH_DIR "${MUPEN_ROOT}/xxHash")
set(ZLIB_DIR "${MUPEN_ROOT}/custom/dependencies/libzlib")
set(RSPDIR_PARALLEL "${MUPEN_ROOT}/mupen64plus-rsp-paraLLEl")

set(N64_INCDIRS
    "${MUPEN_ROOT}/custom"
    "${MUPEN_ROOT}/custom/mupen64plus-core"
    "${MUPEN_ROOT}/custom/GLideN64"
    "${VIDEODIR_GLIDEN64}/src"
    "${VIDEODIR_GLIDEN64}/src/osal"
    "${VIDEODIR_GLIDEN64}/src/inc"
    "${VIDEODIR_GLIDEN64}/src/GLideNHQ/inc"
    "${CORE_DIR}/src"
    "${CORE_DIR}/src/api"
    "${CORE_DIR}/subprojects/md5"
    "${AUDIO_LIBRETRO_DIR}"
    "${LIBRETRO_COMM_DIR}/include"
    "${LIBRETRO_DIR}"
    "${MINIZIP_DIR}"
    "${LIBPNG_DIR}"
    "${XXHASH_DIR}"
    "${ZLIB_DIR}"
)

if(ANDROID)
    list(APPEND N64_INCDIRS "${MUPEN_ROOT}/custom/android/include")
elseif(WIN32)
    list(APPEND N64_INCDIRS "${MUPEN_ROOT}/custom/mman-win32")
    if(MSVC)
        list(APPEND N64_INCDIRS "${CMAKE_CURRENT_LIST_DIR}" "${CMAKE_CURRENT_LIST_DIR}/win_compat")
    endif()
endif()

set(N64_DEFINES
    __STDC_CONSTANT_MACROS
    __STDC_LIMIT_MACROS
    __LIBRETRO__
    USE_FILE32API
    M64P_PLUGIN_API
    M64P_CORE_PROTOTYPES
    _ENDUSER_RELEASE
    SINC_LOWER_QUALITY
    TXFILTER_LIB
    __VEC4_OPT
    MUPENPLUSAPI
    _CRT_SECURE_NO_WARNINGS
)

if(WIN32)
    list(APPEND N64_DEFINES OS_WINDOWS)
    if(CMAKE_SIZEOF_VOID_P EQUAL 8)
        list(APPEND N64_DEFINES WIN64)
    else()
        list(APPEND N64_DEFINES WIN32)
    endif()
elseif(ANDROID)
    list(APPEND N64_DEFINES OS_LINUX OS_ANDROID ANDROID EGL_EGLEXT_PROTOTYPES HAVE_POSIX_MEMALIGN=1)
    if(CMAKE_ANDROID_ARCH_ABI STREQUAL "armeabi-v7a")
        list(APPEND N64_DEFINES _FILE_OFFSET_BITS=64)
    endif()
else()
    list(APPEND N64_DEFINES OS_LINUX)
endif()

# Core C Sources (mupen64plus-core)
set(N64_SOURCES_C
    "${CORE_DIR}/src/api/callbacks.c"
    "${MUPEN_ROOT}/custom/mupen64plus-core/api/config.c"
    "${CORE_DIR}/src/api/debugger.c"
    "${CORE_DIR}/src/api/frontend.c"
    "${CORE_DIR}/src/backends/plugins_compat/audio_plugin_compat.c"
    "${CORE_DIR}/src/backends/api/video_capture_backend.c"
    "${CORE_DIR}/src/backends/plugins_compat/input_plugin_compat.c"
    "${CORE_DIR}/src/backends/clock_ctime_plus_delta.c"
    "${CORE_DIR}/src/backends/dummy_video_capture.c"
    "${CORE_DIR}/src/backends/file_storage.c"
    "${CORE_DIR}/src/device/cart/cart.c"
    "${CORE_DIR}/src/device/cart/af_rtc.c"
    "${CORE_DIR}/src/device/cart/cart_rom.c"
    "${CORE_DIR}/src/device/cart/eeprom.c"
    "${CORE_DIR}/src/device/cart/flashram.c"
    "${CORE_DIR}/src/device/cart/is_viewer.c"
    "${CORE_DIR}/src/device/cart/sram.c"
    "${CORE_DIR}/src/device/controllers/game_controller.c"
    "${CORE_DIR}/src/device/controllers/vru_controller.c"
    "${CORE_DIR}/src/device/controllers/paks/biopak.c"
    "${CORE_DIR}/src/device/controllers/paks/mempak.c"
    "${CORE_DIR}/src/device/controllers/paks/rumblepak.c"
    "${CORE_DIR}/src/device/controllers/paks/transferpak.c"
    "${CORE_DIR}/src/device/dd/dd_controller.c"
    "${CORE_DIR}/src/device/dd/disk.c"
    "${CORE_DIR}/src/device/device.c"
    "${CORE_DIR}/src/device/gb/gb_cart.c"
    "${CORE_DIR}/src/device/gb/mbc3_rtc.c"
    "${CORE_DIR}/src/device/gb/m64282fp.c"
    "${CORE_DIR}/src/device/memory/memory.c"
    "${CORE_DIR}/src/device/pif/bootrom_hle.c"
    "${CORE_DIR}/src/device/pif/cic.c"
    "${CORE_DIR}/src/device/pif/n64_cic_nus_6105.c"
    "${CORE_DIR}/src/device/pif/pif.c"
    "${CORE_DIR}/src/device/r4300/cached_interp.c"
    "${CORE_DIR}/src/device/r4300/cp0.c"
    "${CORE_DIR}/src/device/r4300/cp1.c"
    "${CORE_DIR}/src/device/r4300/cp2.c"
    "${CORE_DIR}/src/device/r4300/idec.c"
    "${CORE_DIR}/src/device/r4300/interrupt.c"
    "${CORE_DIR}/src/device/r4300/pure_interp.c"
    "${CORE_DIR}/src/device/r4300/r4300_core.c"
    "${CORE_DIR}/src/device/r4300/tlb.c"
    "${CORE_DIR}/src/device/rcp/ai/ai_controller.c"
    "${CORE_DIR}/src/device/rcp/mi/mi_controller.c"
    "${CORE_DIR}/src/device/rcp/pi/pi_controller.c"
    "${CORE_DIR}/src/device/rcp/rdp/fb.c"
    "${CORE_DIR}/src/device/rcp/rdp/rdp_core.c"
    "${CORE_DIR}/src/device/rcp/ri/ri_controller.c"
    "${CORE_DIR}/src/device/rcp/rsp/rsp_core.c"
    "${CORE_DIR}/src/device/rcp/si/si_controller.c"
    "${CORE_DIR}/src/device/rcp/vi/vi_controller.c"
    "${CORE_DIR}/src/device/rdram/rdram.c"
    "${CORE_DIR}/src/main/main.c"
    "${CORE_DIR}/src/main/util.c"
    "${CORE_DIR}/src/main/cheat.c"
    "${CORE_DIR}/src/main/rom.c"
    "${CORE_DIR}/src/main/savestates.c"
    "${CORE_DIR}/src/plugin/plugin.c"
    "${CORE_DIR}/src/plugin/dummy_audio.c"
    "${CORE_DIR}/src/plugin/dummy_input.c"
    "${CORE_DIR}/subprojects/md5/md5.c"
    # minizip
    "${MINIZIP_DIR}/zip.c"
    "${MINIZIP_DIR}/unzip.c"
    "${MINIZIP_DIR}/ioapi.c"
    # libpng
    "${LIBPNG_DIR}/png.c"
    "${LIBPNG_DIR}/pngerror.c"
    "${LIBPNG_DIR}/pngget.c"
    "${LIBPNG_DIR}/pngmem.c"
    "${LIBPNG_DIR}/pngpread.c"
    "${LIBPNG_DIR}/pngread.c"
    "${LIBPNG_DIR}/pngrio.c"
    "${LIBPNG_DIR}/pngrtran.c"
    "${LIBPNG_DIR}/pngrutil.c"
    "${LIBPNG_DIR}/pngset.c"
    "${LIBPNG_DIR}/pngtrans.c"
    "${LIBPNG_DIR}/pngwio.c"
    "${LIBPNG_DIR}/pngwrite.c"
    "${LIBPNG_DIR}/pngwtran.c"
    "${LIBPNG_DIR}/pngwutil.c"
    # zlib
    "${ZLIB_DIR}/adler32.c"
    "${ZLIB_DIR}/compress.c"
    "${ZLIB_DIR}/crc32.c"
    "${ZLIB_DIR}/deflate.c"
    "${ZLIB_DIR}/gzclose.c"
    "${ZLIB_DIR}/gzlib.c"
    "${ZLIB_DIR}/gzread.c"
    "${ZLIB_DIR}/gzwrite.c"
    "${ZLIB_DIR}/infback.c"
    "${ZLIB_DIR}/inffast.c"
    "${ZLIB_DIR}/inflate.c"
    "${ZLIB_DIR}/inftrees.c"
    "${ZLIB_DIR}/trees.c"
    "${ZLIB_DIR}/uncompr.c"
    "${ZLIB_DIR}/zutil.c"
    # libretro + libretro-common
    "${LIBRETRO_DIR}/libretro.c"
    "${LIBRETRO_COMM_DIR}/memmap/memalign.c"
    "${MUPEN_ROOT}/custom/mupen64plus-core/plugin/emulate_game_controller_via_libretro.c"
    "${LIBRETRO_COMM_DIR}/audio/resampler/drivers/sinc_resampler.c"
    "${LIBRETRO_COMM_DIR}/audio/resampler/drivers/nearest_resampler.c"
    "${LIBRETRO_COMM_DIR}/audio/resampler/audio_resampler.c"
    "${AUDIO_LIBRETRO_DIR}/audio_backend_libretro.c"
    "${LIBRETRO_COMM_DIR}/file/config_file.c"
    "${LIBRETRO_COMM_DIR}/file/config_file_userdata.c"
    "${LIBRETRO_COMM_DIR}/file/file_path.c"
    "${LIBRETRO_COMM_DIR}/file/file_path_io.c"
    "${LIBRETRO_COMM_DIR}/time/rtime.c"
    "${LIBRETRO_COMM_DIR}/compat/compat_strl.c"
    "${LIBRETRO_COMM_DIR}/compat/compat_posix_string.c"
    "${LIBRETRO_COMM_DIR}/compat/compat_strcasestr.c"
    "${LIBRETRO_COMM_DIR}/audio/conversion/float_to_s16.c"
    "${LIBRETRO_COMM_DIR}/audio/conversion/s16_to_float.c"
    "${LIBRETRO_COMM_DIR}/features/features_cpu.c"
    "${LIBRETRO_COMM_DIR}/lists/string_list.c"
    "${LIBRETRO_COMM_DIR}/encodings/encoding_utf.c"
    "${LIBRETRO_COMM_DIR}/string/stdstring.c"
    "${LIBRETRO_COMM_DIR}/vfs/vfs_implementation.c"
    "${LIBRETRO_COMM_DIR}/streams/file_stream.c"
    "${LIBRETRO_COMM_DIR}/compat/fopen_utf8.c"
    "${MUPEN_ROOT}/custom/mupen64plus-core/api/vidext_libretro.c"
    "${LIBRETRO_COMM_DIR}/glsm/glsm.c"
    "${LIBRETRO_COMM_DIR}/libco/libco.c"
    "${LIBRETRO_COMM_DIR}/glsym/rglgen.c"
    # mupen64plus-rsp-hle
    "${RSPDIR}/src/alist.c"
    "${RSPDIR}/src/alist_audio.c"
    "${RSPDIR}/src/alist_naudio.c"
    "${RSPDIR}/src/alist_nead.c"
    "${RSPDIR}/src/audio.c"
    "${RSPDIR}/src/cicx105.c"
    "${RSPDIR}/src/hle.c"
    "${RSPDIR}/src/hvqm.c"
    "${RSPDIR}/src/jpeg.c"
    "${RSPDIR}/src/memory.c"
    "${RSPDIR}/src/mp3.c"
    "${RSPDIR}/src/musyx.c"
    "${RSPDIR}/src/re2.c"
    "${RSPDIR}/src/plugin.c"
)

if(WIN32)
    list(APPEND N64_SOURCES_C
        "${VIDEODIR_GLIDEN64}/src/osal/osal_files_win32.c"
        "${MUPEN_ROOT}/custom/mman-win32/mman.c"
    )
else()
    list(APPEND N64_SOURCES_C "${VIDEODIR_GLIDEN64}/src/osal/osal_files_unix.c")
endif()

if(HAVE_LLE)
    list(APPEND N64_DEFINES HAVE_LLE)
    list(APPEND N64_SOURCES_C "${CXD4DIR}/rsp.c")
endif()

# GLideN64 + GLideNHQ C++ Sources
set(N64_SOURCES_CXX
    "${VIDEODIR_GLIDEN64}/src/Combiner.cpp"
    "${VIDEODIR_GLIDEN64}/src/CombinerKey.cpp"
    "${VIDEODIR_GLIDEN64}/src/CommonPluginAPI.cpp"
    "${VIDEODIR_GLIDEN64}/src/Config.cpp"
    "${VIDEODIR_GLIDEN64}/src/convert.cpp"
    "${VIDEODIR_GLIDEN64}/src/DebugDump.cpp"
    "${VIDEODIR_GLIDEN64}/src/Debugger.cpp"
    "${VIDEODIR_GLIDEN64}/src/DepthBuffer.cpp"
    "${VIDEODIR_GLIDEN64}/src/DisplayWindow.cpp"
    "${VIDEODIR_GLIDEN64}/src/Graphics/OpenGLContext/mupen64plus/mupen64plus_DisplayWindow.cpp"
    "${VIDEODIR_GLIDEN64}/src/DisplayLoadProgress.cpp"
    "${VIDEODIR_GLIDEN64}/src/FrameBuffer.cpp"
    "${VIDEODIR_GLIDEN64}/src/FrameBufferInfo.cpp"
    "${VIDEODIR_GLIDEN64}/src/GBI.cpp"
    "${VIDEODIR_GLIDEN64}/src/gDP.cpp"
    "${VIDEODIR_GLIDEN64}/src/GLideN64.cpp"
    "${VIDEODIR_GLIDEN64}/src/gSP.cpp"
    "${VIDEODIR_GLIDEN64}/src/N64.cpp"
    "${VIDEODIR_GLIDEN64}/src/TextDrawer.cpp"
    "${VIDEODIR_GLIDEN64}/src/PaletteTexture.cpp"
    "${VIDEODIR_GLIDEN64}/src/Performance.cpp"
    "${VIDEODIR_GLIDEN64}/src/PostProcessor.cpp"
    "${VIDEODIR_GLIDEN64}/src/RDP.cpp"
    "${VIDEODIR_GLIDEN64}/src/RSP.cpp"
    "${VIDEODIR_GLIDEN64}/src/SoftwareRender.cpp"
    "${VIDEODIR_GLIDEN64}/src/TexrectDrawer.cpp"
    "${VIDEODIR_GLIDEN64}/src/TextureFilterHandler.cpp"
    "${VIDEODIR_GLIDEN64}/src/Textures.cpp"
    "${VIDEODIR_GLIDEN64}/src/VI.cpp"
    "${VIDEODIR_GLIDEN64}/src/ZlutTexture.cpp"
    "${VIDEODIR_GLIDEN64}/src/common/CommonAPIImpl_common.cpp"
    "${VIDEODIR_GLIDEN64}/src/DepthBufferRender/ClipPolygon.cpp"
    "${VIDEODIR_GLIDEN64}/src/DepthBufferRender/DepthBufferRender.cpp"
    "${VIDEODIR_GLIDEN64}/src/BufferCopy/BlueNoiseTexture.cpp"
    "${VIDEODIR_GLIDEN64}/src/BufferCopy/ColorBufferToRDRAM.cpp"
    "${VIDEODIR_GLIDEN64}/src/BufferCopy/DepthBufferToRDRAM.cpp"
    "${VIDEODIR_GLIDEN64}/src/BufferCopy/RDRAMtoColorBuffer.cpp"
    "${VIDEODIR_GLIDEN64}/src/GraphicsDrawer.cpp"
    "${VIDEODIR_GLIDEN64}/src/Graphics/Context.cpp"
    "${VIDEODIR_GLIDEN64}/src/Graphics/ColorBufferReader.cpp"
    "${VIDEODIR_GLIDEN64}/src/Graphics/CombinerProgram.cpp"
    "${VIDEODIR_GLIDEN64}/src/Graphics/ObjectHandle.cpp"
    "${VIDEODIR_GLIDEN64}/src/Graphics/OpenGLContext/GLFunctions.cpp"
    "${VIDEODIR_GLIDEN64}/src/Graphics/OpenGLContext/ThreadedOpenGl/opengl_Wrapper.cpp"
    "${VIDEODIR_GLIDEN64}/src/Graphics/OpenGLContext/ThreadedOpenGl/opengl_WrappedFunctions.cpp"
    "${VIDEODIR_GLIDEN64}/src/Graphics/OpenGLContext/ThreadedOpenGl/opengl_Command.cpp"
    "${VIDEODIR_GLIDEN64}/src/Graphics/OpenGLContext/ThreadedOpenGl/opengl_ObjectPool.cpp"
    "${VIDEODIR_GLIDEN64}/src/Graphics/OpenGLContext/ThreadedOpenGl/RingBufferPool.cpp"
    "${VIDEODIR_GLIDEN64}/src/Graphics/OpenGLContext/opengl_Attributes.cpp"
    "${VIDEODIR_GLIDEN64}/src/Graphics/OpenGLContext/opengl_BufferedDrawer.cpp"
    "${VIDEODIR_GLIDEN64}/src/Graphics/OpenGLContext/opengl_BufferManipulationObjectFactory.cpp"
    "${VIDEODIR_GLIDEN64}/src/Graphics/OpenGLContext/opengl_CachedFunctions.cpp"
    "${VIDEODIR_GLIDEN64}/src/Graphics/OpenGLContext/opengl_ColorBufferReaderWithBufferStorage.cpp"
    "${VIDEODIR_GLIDEN64}/src/Graphics/OpenGLContext/opengl_ColorBufferReaderWithPixelBuffer.cpp"
    "${VIDEODIR_GLIDEN64}/src/Graphics/OpenGLContext/opengl_ColorBufferReaderWithReadPixels.cpp"
    "${VIDEODIR_GLIDEN64}/src/Graphics/OpenGLContext/opengl_ColorBufferReaderWithEGLImage.cpp"
    "${VIDEODIR_GLIDEN64}/src/Graphics/OpenGLContext/opengl_ContextImpl.cpp"
    "${VIDEODIR_GLIDEN64}/src/Graphics/OpenGLContext/opengl_GLInfo.cpp"
    "${VIDEODIR_GLIDEN64}/src/Graphics/OpenGLContext/opengl_Parameters.cpp"
    "${VIDEODIR_GLIDEN64}/src/Graphics/OpenGLContext/opengl_TextureManipulationObjectFactory.cpp"
    "${VIDEODIR_GLIDEN64}/src/Graphics/OpenGLContext/opengl_UnbufferedDrawer.cpp"
    "${VIDEODIR_GLIDEN64}/src/Graphics/OpenGLContext/opengl_Utils.cpp"
    "${VIDEODIR_GLIDEN64}/src/Graphics/OpenGLContext/GLSL/glsl_CombinerInputs.cpp"
    "${VIDEODIR_GLIDEN64}/src/Graphics/OpenGLContext/GLSL/glsl_CombinerProgramBuilder.cpp"
    "${VIDEODIR_GLIDEN64}/src/Graphics/OpenGLContext/GLSL/glsl_CombinerProgramImpl.cpp"
    "${VIDEODIR_GLIDEN64}/src/Graphics/OpenGLContext/GLSL/glsl_CombinerProgramUniformFactory.cpp"
    "${VIDEODIR_GLIDEN64}/src/Graphics/OpenGLContext/GLSL/glsl_CombinerProgramUniformFactoryAccurate.cpp"
    "${VIDEODIR_GLIDEN64}/src/Graphics/OpenGLContext/GLSL/glsl_CombinerProgramUniformFactoryFast.cpp"
    "${VIDEODIR_GLIDEN64}/src/Graphics/OpenGLContext/GLSL/glsl_CombinerProgramUniformFactoryCommon.cpp"
    "${VIDEODIR_GLIDEN64}/src/Graphics/OpenGLContext/GLSL/glsl_CombinerProgramBuilderCommon.cpp"
    "${VIDEODIR_GLIDEN64}/src/Graphics/OpenGLContext/GLSL/glsl_CombinerProgramBuilderAccurate.cpp"
    "${VIDEODIR_GLIDEN64}/src/Graphics/OpenGLContext/GLSL/glsl_CombinerProgramBuilderFast.cpp"
    "${VIDEODIR_GLIDEN64}/src/Graphics/OpenGLContext/GLSL/glsl_FXAA.cpp"
    "${VIDEODIR_GLIDEN64}/src/Graphics/OpenGLContext/GLSL/glsl_ShaderStorage.cpp"
    "${VIDEODIR_GLIDEN64}/src/Graphics/OpenGLContext/GLSL/glsl_SpecialShadersFactory.cpp"
    "${VIDEODIR_GLIDEN64}/src/Graphics/OpenGLContext/GLSL/glsl_Utils.cpp"
    "${VIDEODIR_GLIDEN64}/src/Graphics/OpenGLContext/GraphicBuffer/PrivateApi/GraphicBuffer.cpp"
    "${VIDEODIR_GLIDEN64}/src/mupenplus/MemoryStatus_mupenplus.cpp"
    "${VIDEODIR_GLIDEN64}/src/uCodes/F3D.cpp"
    "${VIDEODIR_GLIDEN64}/src/uCodes/F3DAM.cpp"
    "${VIDEODIR_GLIDEN64}/src/uCodes/F3DBETA.cpp"
    "${VIDEODIR_GLIDEN64}/src/uCodes/F3DDKR.cpp"
    "${VIDEODIR_GLIDEN64}/src/uCodes/F3DEX.cpp"
    "${VIDEODIR_GLIDEN64}/src/uCodes/F3DEX2.cpp"
    "${VIDEODIR_GLIDEN64}/src/uCodes/F3DEX3.cpp"
    "${VIDEODIR_GLIDEN64}/src/uCodes/F3DEX095.cpp"
    "${VIDEODIR_GLIDEN64}/src/uCodes/F3DEX2ACCLAIM.cpp"
    "${VIDEODIR_GLIDEN64}/src/uCodes/F3DEX2CBFD.cpp"
    "${VIDEODIR_GLIDEN64}/src/uCodes/F3DZEX2.cpp"
    "${VIDEODIR_GLIDEN64}/src/uCodes/F3DFLX2.cpp"
    "${VIDEODIR_GLIDEN64}/src/uCodes/F3DGOLDEN.cpp"
    "${VIDEODIR_GLIDEN64}/src/uCodes/F3DPD.cpp"
    "${VIDEODIR_GLIDEN64}/src/uCodes/F3DSETA.cpp"
    "${VIDEODIR_GLIDEN64}/src/uCodes/F5Indi_Naboo.cpp"
    "${VIDEODIR_GLIDEN64}/src/uCodes/F5Rogue.cpp"
    "${VIDEODIR_GLIDEN64}/src/uCodes/F3DTEXA.cpp"
    "${VIDEODIR_GLIDEN64}/src/uCodes/L3D.cpp"
    "${VIDEODIR_GLIDEN64}/src/uCodes/L3DEX2.cpp"
    "${VIDEODIR_GLIDEN64}/src/uCodes/L3DEX.cpp"
    "${VIDEODIR_GLIDEN64}/src/uCodes/S2DEX2.cpp"
    "${VIDEODIR_GLIDEN64}/src/uCodes/S2DEX.cpp"
    "${VIDEODIR_GLIDEN64}/src/uCodes/T3DUX.cpp"
    "${VIDEODIR_GLIDEN64}/src/uCodes/Turbo3D.cpp"
    "${VIDEODIR_GLIDEN64}/src/uCodes/ZSort.cpp"
    "${VIDEODIR_GLIDEN64}/src/uCodes/ZSortBOSS.cpp"
    "${VIDEODIR_GLIDEN64}/src/MupenPlusPluginAPI.cpp"
    "${VIDEODIR_GLIDEN64}/src/mupenplus/MupenPlusAPIImpl.cpp"
    "${MUPEN_ROOT}/custom/GLideN64/mupenplus/Config_mupenplus.cpp"
    "${MUPEN_ROOT}/custom/GLideN64/mupenplus/CommonAPIImpl_mupenplus.cpp"
    "${VIDEODIR_GLIDEN64}/src/Log.cpp"
    # GLideNHQ
    "${VIDEODIR_GLIDEN64}/src/GLideNHQ/TextureFilters.cpp"
    "${VIDEODIR_GLIDEN64}/src/GLideNHQ/TextureFilters_2xsai.cpp"
    "${VIDEODIR_GLIDEN64}/src/GLideNHQ/TextureFilters_hq2x.cpp"
    "${VIDEODIR_GLIDEN64}/src/GLideNHQ/TextureFilters_hq4x.cpp"
    "${VIDEODIR_GLIDEN64}/src/GLideNHQ/TextureFilters_xbrz.cpp"
    "${VIDEODIR_GLIDEN64}/src/GLideNHQ/TxCache.cpp"
    "${VIDEODIR_GLIDEN64}/src/GLideNHQ/TxDbg.cpp"
    "${VIDEODIR_GLIDEN64}/src/GLideNHQ/TxFilter.cpp"
    "${VIDEODIR_GLIDEN64}/src/GLideNHQ/TxFilterExport.cpp"
    "${VIDEODIR_GLIDEN64}/src/GLideNHQ/TxHiResCache.cpp"
    "${VIDEODIR_GLIDEN64}/src/GLideNHQ/TxHiResNoCache.cpp"
    "${VIDEODIR_GLIDEN64}/src/GLideNHQ/TxHiResLoader.cpp"
    "${VIDEODIR_GLIDEN64}/src/GLideNHQ/TxImage.cpp"
    "${VIDEODIR_GLIDEN64}/src/GLideNHQ/TxQuantize.cpp"
    "${VIDEODIR_GLIDEN64}/src/GLideNHQ/TxReSample.cpp"
    "${VIDEODIR_GLIDEN64}/src/GLideNHQ/TxTexCache.cpp"
    "${VIDEODIR_GLIDEN64}/src/GLideNHQ/TxUtil.cpp"
    "${VIDEODIR_GLIDEN64}/src/RSP_LoadMatrix.cpp"
)

set(N64_SOURCES_ASM "")
if(_DYNAREC_MODE STREQUAL "aarch64" AND HAVE_NEON)
    list(APPEND N64_DEFINES HAVE_NEON __NEON_OPT)
    list(APPEND N64_SOURCES_CXX
        "${VIDEODIR_GLIDEN64}/src/CRC32_ARMV8.cpp"
        "${VIDEODIR_GLIDEN64}/src/Neon/3DMathNeon.cpp"
        "${VIDEODIR_GLIDEN64}/src/Neon/gSPNeon.cpp"
    )
    set_source_files_properties("${VIDEODIR_GLIDEN64}/src/CRC32_ARMV8.cpp"
        PROPERTIES COMPILE_OPTIONS "-march=armv8-a+crc")
elseif(_DYNAREC_MODE STREQUAL "arm" AND HAVE_NEON)
    list(APPEND N64_DEFINES HAVE_NEON __NEON_OPT)
    list(APPEND N64_SOURCES_CXX
        "${VIDEODIR_GLIDEN64}/src/CRC_OPT.cpp"
        "${VIDEODIR_GLIDEN64}/src/Neon/3DMathNeon.cpp"
        "${VIDEODIR_GLIDEN64}/src/Neon/gSPNeon.cpp"
    )
else()
    list(APPEND N64_SOURCES_CXX
        "${VIDEODIR_GLIDEN64}/src/CRC_OPT.cpp"
        "${VIDEODIR_GLIDEN64}/src/3DMath.cpp"
    )
endif()

if(HAVE_THR_AL)
    list(APPEND N64_DEFINES HAVE_THR_AL)
    list(APPEND N64_SOURCES_CXX "${VIDEODIR_ANGRYLION}/parallel_al.cpp")
    list(APPEND N64_SOURCES_C
        "${VIDEODIR_ANGRYLION}/interface.c"
        "${VIDEODIR_ANGRYLION}/n64video.c"
    )
endif()

if(HAVE_PARALLEL_RDP)
    list(APPEND N64_DEFINES HAVE_PARALLEL_RDP GRANITE_VULKAN_MT)
    if(WIN32)
        list(APPEND N64_DEFINES VK_USE_PLATFORM_WIN32_KHR)
    endif()
    list(APPEND N64_INCDIRS
        "${VIDEODIR_PARALLEL}"
        "${PARALLEL_RDP_IMPL}/parallel-rdp"
        "${PARALLEL_RDP_IMPL}/volk"
        "${PARALLEL_RDP_IMPL}/vulkan"
        "${PARALLEL_RDP_IMPL}/vulkan-headers/include"
        "${PARALLEL_RDP_IMPL}/util"
    )
    file(GLOB PARALLEL_RDP_CORE_CXX CONFIGURE_DEPENDS "${PARALLEL_RDP_IMPL}/parallel-rdp/*.cpp")
    list(APPEND N64_SOURCES_C "${PARALLEL_RDP_IMPL}/volk/volk.c")
    list(APPEND N64_SOURCES_CXX
        ${PARALLEL_RDP_CORE_CXX}
        "${VIDEODIR_PARALLEL}/parallel.cpp"
        "${VIDEODIR_PARALLEL}/rdp.cpp"
        "${PARALLEL_RDP_IMPL}/vulkan/buffer.cpp"
        "${PARALLEL_RDP_IMPL}/vulkan/buffer_pool.cpp"
        "${PARALLEL_RDP_IMPL}/vulkan/command_buffer.cpp"
        "${PARALLEL_RDP_IMPL}/vulkan/command_pool.cpp"
        "${PARALLEL_RDP_IMPL}/vulkan/context.cpp"
        "${PARALLEL_RDP_IMPL}/vulkan/cookie.cpp"
        "${PARALLEL_RDP_IMPL}/vulkan/descriptor_set.cpp"
        "${PARALLEL_RDP_IMPL}/vulkan/device.cpp"
        "${PARALLEL_RDP_IMPL}/vulkan/event_manager.cpp"
        "${PARALLEL_RDP_IMPL}/vulkan/fence.cpp"
        "${PARALLEL_RDP_IMPL}/vulkan/fence_manager.cpp"
        "${PARALLEL_RDP_IMPL}/vulkan/image.cpp"
        "${PARALLEL_RDP_IMPL}/vulkan/memory_allocator.cpp"
        "${PARALLEL_RDP_IMPL}/vulkan/pipeline_event.cpp"
        "${PARALLEL_RDP_IMPL}/vulkan/query_pool.cpp"
        "${PARALLEL_RDP_IMPL}/vulkan/render_pass.cpp"
        "${PARALLEL_RDP_IMPL}/vulkan/sampler.cpp"
        "${PARALLEL_RDP_IMPL}/vulkan/semaphore.cpp"
        "${PARALLEL_RDP_IMPL}/vulkan/semaphore_manager.cpp"
        "${PARALLEL_RDP_IMPL}/vulkan/shader.cpp"
        "${PARALLEL_RDP_IMPL}/vulkan/texture_format.cpp"
        "${PARALLEL_RDP_IMPL}/util/arena_allocator.cpp"
        "${PARALLEL_RDP_IMPL}/util/logging.cpp"
        "${PARALLEL_RDP_IMPL}/util/thread_id.cpp"
        "${PARALLEL_RDP_IMPL}/util/aligned_alloc.cpp"
        "${PARALLEL_RDP_IMPL}/util/timer.cpp"
        "${PARALLEL_RDP_IMPL}/util/timeline_trace_file.cpp"
        "${PARALLEL_RDP_IMPL}/util/thread_name.cpp"
    )
endif()

# OpenGL / GLES3 / CORE graphics configuration
set(N64_LINK_LIBS "")
if(FORCE_GLES3)
    list(APPEND N64_DEFINES EGL HAVE_OPENGLES HAVE_OPENGLES3 GLES3)
    list(APPEND N64_SOURCES_C "${LIBRETRO_COMM_DIR}/glsym/glsym_es3.c")
    if(ANDROID)
        list(APPEND N64_SOURCES_CXX
            "${VIDEODIR_GLIDEN64}/src/Graphics/OpenGLContext/GraphicBuffer/GraphicBufferWrapper.cpp"
            "${VIDEODIR_GLIDEN64}/src/Graphics/OpenGLContext/GraphicBuffer/PublicApi/android_hardware_buffer_compat.cpp"
        )
        list(APPEND N64_LINK_LIBS EGL GLESv3 log android)
    else()
        list(APPEND N64_LINK_LIBS EGL GLESv2)
    endif()
elseif(FORCE_GLES)
    list(APPEND N64_DEFINES EGL HAVE_OPENGLES HAVE_OPENGLES2 GLES2)
    list(APPEND N64_SOURCES_C "${LIBRETRO_COMM_DIR}/glsym/glsym_es2.c")
    if(ANDROID)
        list(APPEND N64_SOURCES_CXX
            "${VIDEODIR_GLIDEN64}/src/Graphics/OpenGLContext/GraphicBuffer/GraphicBufferWrapper.cpp"
            "${VIDEODIR_GLIDEN64}/src/Graphics/OpenGLContext/GraphicBuffer/PublicApi/android_hardware_buffer_compat.cpp"
        )
        list(APPEND N64_LINK_LIBS EGL GLESv2 log android)
    else()
        list(APPEND N64_LINK_LIBS EGL GLESv2)
    endif()
elseif(HAVE_OPENGL)
    if(USE_CORE_GL_PROFILE)
        list(APPEND N64_DEFINES CORE)
    endif()
    list(APPEND N64_DEFINES HAVE_OPENGL)
    list(APPEND N64_SOURCES_C "${LIBRETRO_COMM_DIR}/glsym/glsym_gl.c")
    if(WIN32)
        list(APPEND N64_LINK_LIBS opengl32)
    else()
        find_package(OpenGL REQUIRED)
        list(APPEND N64_LINK_LIBS OpenGL::GL)
    endif()
endif()

# Dynarec & asm_defines generation
set(ASM_DEFINES_DIR "${CMAKE_CURRENT_BINARY_DIR}/asm_defines")
if(_DYNAREC_MODE STREQUAL "aarch64")
    enable_language(ASM)
    list(APPEND N64_DEFINES DYNAREC NEW_DYNAREC=4)
    list(APPEND N64_SOURCES_C "${CORE_DIR}/src/device/r4300/new_dynarec/new_dynarec.c")
    set(DYNAREC_ASM_SOURCES "${CORE_DIR}/src/device/r4300/new_dynarec/arm64/linkage_arm64.S")
elseif(_DYNAREC_MODE STREQUAL "arm")
    enable_language(ASM)
    list(APPEND N64_DEFINES DYNAREC NEW_DYNAREC=3)
    list(APPEND N64_SOURCES_C
        "${CORE_DIR}/src/device/r4300/new_dynarec/new_dynarec.c"
        "${CORE_DIR}/src/device/r4300/new_dynarec/arm/arm_cpu_features.c"
    )
    set(DYNAREC_ASM_SOURCES "${CORE_DIR}/src/device/r4300/new_dynarec/arm/linkage_arm.S")
else()
    list(APPEND N64_DEFINES NO_ASM)
endif()

if(DYNAREC_ASM_SOURCES)
    add_library(n64_asm_defines OBJECT "${CORE_DIR}/src/asm_defines/asm_defines.c")
    target_include_directories(n64_asm_defines PRIVATE ${N64_INCDIRS})
    target_compile_definitions(n64_asm_defines PRIVATE ${N64_DEFINES})
    target_compile_options(n64_asm_defines PRIVATE -O0)

    set(ASM_DEFINES_GAS_H "${ASM_DEFINES_DIR}/asm_defines_gas.h")
    add_custom_command(
        OUTPUT "${ASM_DEFINES_GAS_H}"
        COMMAND "${CMAKE_COMMAND}"
            -DOBJ_FILE=$<TARGET_OBJECTS:n64_asm_defines>
            -DOUT_DIR=${ASM_DEFINES_DIR}
            -P "${CMAKE_CURRENT_LIST_DIR}/gen_asm_defines.cmake"
        DEPENDS n64_asm_defines "${CMAKE_CURRENT_LIST_DIR}/gen_asm_defines.cmake"
        COMMENT "Generating asm_defines_gas.h"
        VERBATIM
    )
    set_source_files_properties(${DYNAREC_ASM_SOURCES} PROPERTIES OBJECT_DEPENDS "${ASM_DEFINES_GAS_H}")
    list(APPEND N64_INCDIRS "${ASM_DEFINES_DIR}")
else()
    list(APPEND N64_SOURCES_C "${CORE_DIR}/src/asm_defines/asm_defines.c")
endif()

add_library(${PROJECT_NAME} SHARED
    ${N64_SOURCES_C}
    ${N64_SOURCES_CXX}
    ${DYNAREC_ASM_SOURCES}
    ${N64_SOURCES_ASM}
)

set_target_properties(${PROJECT_NAME} PROPERTIES
    OUTPUT_NAME "mupen64plus_next_libretro"
    C_VISIBILITY_PRESET hidden
    CXX_VISIBILITY_PRESET hidden
    VISIBILITY_INLINES_HIDDEN ON
)

target_include_directories(${PROJECT_NAME} PRIVATE ${N64_INCDIRS})
target_compile_definitions(${PROJECT_NAME} PRIVATE ${N64_DEFINES})

if(MSVC)
    target_compile_options(${PROJECT_NAME} PRIVATE
        /utf-8
        /FIn64_msvc_compat.h
        $<$<COMPILE_LANGUAGE:CXX>:/EHsc>
    )
    target_compile_definitions(${PROJECT_NAME} PRIVATE NOMINMAX _USE_MATH_DEFINES)
else()
    target_compile_options(${PROJECT_NAME} PRIVATE
        $<$<CONFIG:Release>:-O3>
        -fsigned-char
        -fno-strict-aliasing
        -ffast-math
        $<$<COMPILE_LANGUAGE:C>:-fcommon>
        $<$<AND:$<COMPILE_LANGUAGE:C>,$<C_COMPILER_ID:GNU>>:-Wno-discarded-qualifiers>
        $<$<AND:$<COMPILE_LANGUAGE:C>,$<C_COMPILER_ID:Clang>>:-Wno-ignored-qualifiers>
        $<$<COMPILE_LANGUAGE:CXX>:-Wno-narrowing>
    )
    target_link_options(${PROJECT_NAME} PRIVATE
        "-Wl,--version-script=${LIBRETRO_DIR}/link.T"
        "-Wl,--no-undefined"
    )
    if(ANDROID)
        target_compile_options(${PROJECT_NAME} PRIVATE
            $<$<CONFIG:Release>:-fno-semantic-interposition>
        )
        target_link_options(${PROJECT_NAME} PRIVATE "-Wl,-z,max-page-size=16384" "-Wl,-Bsymbolic-functions")
    endif()
endif()

if(HAVE_PARALLEL_RDP)
    if(WIN32)
        list(APPEND N64_LINK_LIBS winmm)
    elseif(NOT ANDROID)
        list(APPEND N64_LINK_LIBS dl)
    endif()
endif()

if(NOT ANDROID AND NOT WIN32)
    find_package(Threads REQUIRED)
    list(APPEND N64_LINK_LIBS Threads::Threads)
endif()

if(N64_LINK_LIBS)
    target_link_libraries(${PROJECT_NAME} PRIVATE ${N64_LINK_LIBS})
endif()
