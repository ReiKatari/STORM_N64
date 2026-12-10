# STORM N64

Version: **1.0.0**

Cross-platform Nintendo 64 ecosystem emulator for **Windows (x64)** and **Android (ARM64)** powered by `mupen64plus-next` (`GLideN64`, Angrylion, ParaLLEl-RDP).

- GitHub: https://github.com/ReiKatari/STORM_N64
- STORM GAMES WORLD Catalog: https://stormgamesworld.ru/programs?repo=STORM_N64

## Supported Platforms

| Platform | Extensions | Notes |
| --- | --- | --- |
| Nintendo 64 | `.z64`, `.n64`, `.v64` | 4MB / 8MB Expansion Pak, Controller Pak, Rumble Pak, Transfer Pak |
| Nintendo 64DD | `.ndd`, `.d64` | Disk mount, side A/B flip, eject, `64DD_IPL.bin` |
| Nintendo iQue Player | `.z64`, `.wad`, `.cmd` | Direct iQue Player ROM and NAND launch |
| Seta Aleck 64 | `.zip`, `.z64` | Arcade Coin slot, Test/Service switches, EEPROM |

## Key Features

- **Native C++ Core**: `storm_n64_core` (`mupen64plus_next_libretro`), dynamic recompiler, cached/pure interpreter, multi-threaded RDP.
- **Display & Upscaling**: Vulkan and OpenGL ES 3.0 / OpenGL backends, 6-tier AMD FidelityFX Super Resolution 3.1 (default Quality 80%), RetroArch SkSL/GLSL shaders, frame generation, and 3D depth modes.
- **Controls & Skins**: Interactive 3-prong N64 virtual controller (Analog stick, C-Up/Down/Left/Right, Z, L, R, A, B, 64DD disk controls, Aleck 64 coin), XInput/Gamepad mapping, and 40 selectable 3D console skins (10 per platform).
- **Online & Ecosystem**: 4-mode Netplay (Local, Direct TCP/UDP, Relay Room, LAN), RetroAchievements (Softcore and Hardcore), STORM GAMES WORLD catalog integration, and 12-language UI.

## BIOS Placement

Bundled system firmware assets reside in `assets/bios/` (Android and Windows):
- `64DD_IPL.bin` (Nintendo 64DD IPL)
- `aleck64.zip` (Seta Aleck 64 arcade BIOS)
- `Mupen64plus/IPL.n64`
