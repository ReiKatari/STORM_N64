# Open-Source Cores, Libraries and Licenses - STORM N64

**STORM N64** is free, open-source cross-platform software. All original wrapper, frontend, and UI sources (Kotlin/Jetpack Compose, Rust/WebView2, C++ JNI/ABI bridge) are authored under the **Mozilla Public License 2.0 (MPL-2.0)** and integrated with **GPL-2.0** emulation cores and graphics plugins (**mupen64plus-next**, **GLideN64**). Under **MPL-2.0 Section 3.3** and **GPL-2.0**, any combined binary distribution incorporating GPL-2.0 components is distributed under **GPL-2.0** terms as a whole, with complete source code available at `https://github.com/ReiKatari/STORM_N64` (see [LICENSE](LICENSE) and [THIRD_PARTY_LICENSES.md](THIRD_PARTY_LICENSES.md)).

## 1. Emulation Cores, Graphics Plugins & Native Libraries (`core/`)

| Component | Purpose | License | Upstream Repository |
| :--- | :--- | :--- | :--- |
| **mupen64plus-next / mupen64plus** | Nintendo 64, 64DD, iQue Player & Aleck 64 emulation core | GPL-2.0 / LGPL | `https://github.com/libretro/mupen64plus-libretro-nx` |
| **GLideN64** | High-level OpenGL / GLES3 N64 RDP graphics plugin | GPL-2.0 | `https://github.com/gonetz/GLideN64` |
| **ParaLLEl-RDP & Angrylion RDP Plus** | Accurate Vulkan & software RDP renderers | MIT / CC0 | `https://github.com/Themaister/parallel-rdp` |
| **libretro-common** | Cross-platform libretro API & helper utilities | MIT | `https://github.com/libretro/libretro-common` |
| **rcheevos** | RetroAchievements hashing, memory evaluation & leaderboards | MIT | `https://github.com/RetroAchievements/rcheevos` |
| **librashader** | RetroArch `.slangp` multi-pass GPU shader pipeline | MPL-2.0 / GPL-3.0 | `https://github.com/SnowflakePowered/librashader` |
| **AMD FidelityFX Super Resolution 3.1** | Spatial/temporal upscaling & RCAS sharpening | MIT | `https://github.com/GPUOpen-Effects/FidelityFX-SDK` |

## 2. Audio, Graphics & GPU Drivers

| Component | Purpose | License | Upstream Repository |
| :--- | :--- | :--- | :--- |
| **Google Oboe** | Low-latency Android `AAudio` / `OpenSL ES` audio output | Apache-2.0 | `https://github.com/google/oboe` |
| **libadrenotools** | Custom Vulkan driver loader for Adreno & Arm Mali (`PanVK` / `malisx2`) | BSD-3-Clause / MIT | `https://github.com/bylaws/libadrenotools` |
| **Vulkan-Headers** | Khronos Vulkan API headers | Apache-2.0 | `https://github.com/KhronosGroup/Vulkan-Headers` |

## 3. UI Frameworks & Supporting Libraries

| Component | Purpose | License | Upstream Repository |
| :--- | :--- | :--- | :--- |
| **AndroidX, Jetpack Compose & Material** | Android UI framework (`STORM` design system) | Apache-2.0 | `https://github.com/androidx/androidx` |
| **OkHttp, Coil & Markwon** | HTTP client, cover loading & Markdown rendering | Apache-2.0 | `https://github.com/square/okhttp` |
| **zlib / minizip / Commons Compress** | Archive extraction & compression utilities | zlib / Apache-2.0 | `https://github.com/apache/commons-compress` |
| **Avalonia UI & SkiaSharp** | Cross-platform desktop UI & 2D rendering references | MIT | `https://github.com/AvaloniaUI/Avalonia` |
