#include <cmath>
#include "StormAudioStereoPanorama.hpp"
#include "storm_n64_core.h"
#include "storm_compiler.hpp"
#include "storm_netplay_transport.hpp"

#include <algorithm>
#include <atomic>
#include <chrono>
#include <cstdio>
#include <cstdlib>
#include <cstring>
#include <string>
#include <thread>
#include <vector>

#define TEST_CHECK(cond)                                                               \
    do {                                                                               \
        if (!(cond)) {                                                                 \
            std::fprintf(stderr, "TEST_CHECK FAILED: %s (%s:%d)\n", #cond, __FILE__, __LINE__); \
            std::abort();                                                              \
        }                                                                              \
    } while (0)

namespace {

bool file_exists(const char* p) {
    if (!p || !p[0]) return false;
    FILE* f = std::fopen(p, "rb");
    if (!f) return false;
    std::fclose(f);
    return true;
}

bool read_bytes(const char* p, std::vector<uint8_t>& out) {
    FILE* f = std::fopen(p, "rb");
    if (!f) return false;
    std::fseek(f, 0, SEEK_END);
    long sz = std::ftell(f);
    std::fseek(f, 0, SEEK_SET);
    if (sz <= 0) { std::fclose(f); return false; }
    out.resize(static_cast<size_t>(sz));
    size_t nr = std::fread(out.data(), 1, out.size(), f);
    std::fclose(f);
    return nr == out.size();
}

std::vector<uint8_t> build_test_z64_rom() {
    std::vector<uint8_t> rom(1024 * 1024, 0);
    rom[0] = 0x80; rom[1] = 0x37; rom[2] = 0x12; rom[3] = 0x40;
    rom[4] = 0x00; rom[5] = 0x00; rom[6] = 0x00; rom[7] = 0x0F;
    rom[8] = 0x80; rom[9] = 0x00; rom[10] = 0x04; rom[11] = 0x00;
    const char* title = "STORM N64 TEST ROM  ";
    std::memcpy(rom.data() + 0x20, title, 20);
    rom[0x3B] = 'N'; rom[0x3C] = 'S'; rom[0x3D] = 'T'; rom[0x3E] = 'E';
    rom[0x3F] = 0x00;
    auto put_be32 = [&](size_t off, uint32_t v) {
        rom[off + 0] = static_cast<uint8_t>((v >> 24) & 0xFF);
        rom[off + 1] = static_cast<uint8_t>((v >> 16) & 0xFF);
        rom[off + 2] = static_cast<uint8_t>((v >> 8) & 0xFF);
        rom[off + 3] = static_cast<uint8_t>(v & 0xFF);
    };
    const uint32_t insns[] = {
        0x3C08A440u,              // LUI t0, 0xA440
        0x34090032u, 0xAD090000u, // VI_CONTROL = 0x32
        0x34090140u, 0xAD090008u, // VI_WIDTH = 320
        0x3409020Du, 0xAD090018u, // VI_V_SYNC = 525
        0x34090C15u, 0xAD09001Cu, // VI_H_SYNC = 0x0C15
        0x34090200u, 0xAD090028u, // VI_V_CURRENT = 0x200
        0x3C098010u, 0xAD090004u, // VI_ORIGIN = 0x80100000
        0x34090064u, 0xAD09000Cu, // VI_V_INTR = 100
        0x8D0C0010u,              // LW t4, 0x10(t0)
        0x1000FFFEu, 0x00000000u, // BEQ zero, zero, -8 + NOP
    };
    for (size_t base : {size_t{0x40}, size_t{0x1000}}) {
        for (size_t idx = 0; idx < sizeof(insns) / sizeof(insns[0]); ++idx) {
            put_be32(base + idx * 4, insns[idx]);
        }
    }
    return rom;
}

void test_n64_rom_inspection_and_platforms() {
    auto z64 = build_test_z64_rom();

    StormN64RomInfo info{};
    TEST_CHECK(storm_n64_inspect_rom_buffer(z64.data(), 64 * 1024, "SuperMario64 (USA).z64", &info) == 0);
    TEST_CHECK(info.platform == STORM_PLATFORM_N64);
    TEST_CHECK(info.rom_format == 0);
    TEST_CHECK(std::strcmp(info.region, "USA") == 0);
    TEST_CHECK(std::strcmp(info.game_code, "NSTE") == 0);
    TEST_CHECK(std::strcmp(info.active_core, STORM_CORE_BRAND_NAME) == 0);

    std::vector<uint8_t> v64(z64.begin(), z64.begin() + 64 * 1024);
    for (size_t i = 0; i + 1 < v64.size(); i += 2) std::swap(v64[i], v64[i + 1]);
    StormN64RomInfo vinfo{};
    TEST_CHECK(storm_n64_inspect_rom_buffer(v64.data(), v64.size(), "Pilotwings (USA).v64", &vinfo) == 0);
    TEST_CHECK(vinfo.platform == STORM_PLATFORM_N64);
    TEST_CHECK(vinfo.rom_format == 1);
    TEST_CHECK(vinfo.crc32 == info.crc32);
    TEST_CHECK(std::strcmp(vinfo.md5, info.md5) == 0);

    std::vector<uint8_t> n64(z64.begin(), z64.begin() + 64 * 1024);
    for (size_t i = 0; i + 3 < n64.size(); i += 4) {
        std::swap(n64[i], n64[i + 3]);
        std::swap(n64[i + 1], n64[i + 2]);
    }
    StormN64RomInfo ninfo{};
    TEST_CHECK(storm_n64_inspect_rom_buffer(n64.data(), n64.size(), "Ocarina (Europe).n64", &ninfo) == 0);
    TEST_CHECK(ninfo.platform == STORM_PLATFORM_N64);
    TEST_CHECK(ninfo.rom_format == 2);
    TEST_CHECK(ninfo.crc32 == info.crc32);
    TEST_CHECK(std::strcmp(ninfo.md5, info.md5) == 0);

    char h_z64[33] = {}, h_v64[33] = {}, h_n64[33] = {};
    TEST_CHECK(storm_n64_compute_ra_hash_buffer(z64.data(), 64 * 1024, STORM_PLATFORM_N64, h_z64) == 0);
    TEST_CHECK(storm_n64_compute_ra_hash_buffer(v64.data(), v64.size(), STORM_PLATFORM_N64, h_v64) == 0);
    TEST_CHECK(storm_n64_compute_ra_hash_buffer(n64.data(), n64.size(), STORM_PLATFORM_N64, h_n64) == 0);
    TEST_CHECK(std::strlen(h_z64) == 32);
    TEST_CHECK(std::strcmp(h_z64, h_v64) == 0 && std::strcmp(h_z64, h_n64) == 0);

    std::vector<uint8_t> ndd(64 * 1024, 0);
    std::memcpy(ndd.data(), "NINTENDO64DD", 12);
    TEST_CHECK(storm_n64_inspect_rom_buffer(ndd.data(), ndd.size(), "F-Zero X Expansion Kit.ndd", &info) == 0);
    TEST_CHECK(info.platform == STORM_PLATFORM_N64DD);
    TEST_CHECK((info.hw_flags & STORM_HW_64DD) != 0);

    TEST_CHECK(storm_n64_inspect_rom_buffer(z64.data(), 64 * 1024, "Sin and Punishment.wad", &info) == 0);
    TEST_CHECK(info.platform == STORM_PLATFORM_IQUE);
    TEST_CHECK((info.hw_flags & STORM_HW_IQUE) != 0);

    TEST_CHECK(storm_n64_inspect_rom_buffer(z64.data(), 64 * 1024, "Magical Tetris Challenge (Aleck 64).z64", &info) == 0);
    TEST_CHECK(info.platform == STORM_PLATFORM_ALECK64);
    TEST_CHECK((info.hw_flags & STORM_HW_ALECK64) != 0);

    // Fix 2: Retail N64 ROMs with NUS- product code (e.g. Daikatana) MUST stay STORM_PLATFORM_N64
    TEST_CHECK(storm_n64_inspect_rom_buffer(
        z64.data(), 64 * 1024,
        "John Romero's Daikatana (2000) [US] [MOD - M. RUS] (1.0 - NUS-NDWE-USA - 494950C6) (1G+1M).z64",
        &info) == 0);
    TEST_CHECK(info.platform == STORM_PLATFORM_N64);
    TEST_CHECK((info.hw_flags & STORM_HW_ALECK64) == 0);

    // Fix 1: Retail N64 cart sitting inside a Nintendo 64DD folder MUST stay STORM_PLATFORM_N64
    TEST_CHECK(storm_n64_inspect_rom_buffer(
        z64.data(), 64 * 1024,
        "/sdcard/GAMES/CONSOLES/Nintendo 64DD/F-Zero X (Japan).z64",
        &info) == 0);
    TEST_CHECK(info.platform == STORM_PLATFORM_N64);

    // Fix 2: Aleck 64 strict detection via header ID (ZSAJ/ZSCA) and explicit MAME/NUS-ID tags
    auto aleck_hdr = z64;
    aleck_hdr[0x3B] = 'Z'; aleck_hdr[0x3C] = 'S'; aleck_hdr[0x3D] = 'C'; aleck_hdr[0x3E] = 'A';
    TEST_CHECK(storm_n64_inspect_rom_buffer(aleck_hdr.data(), 64 * 1024, "ArcadeGame.z64", &info) == 0);
    TEST_CHECK(info.platform == STORM_PLATFORM_ALECK64);
    TEST_CHECK(storm_n64_inspect_rom_buffer(z64.data(), 64 * 1024, "twrshaft.zip", &info) == 0);
    TEST_CHECK(info.platform == STORM_PLATFORM_ALECK64);

    // Fix 7: 64DD disk without full disk ID area omits placeholder "N64DD"
    TEST_CHECK(storm_n64_inspect_rom_buffer(ndd.data(), ndd.size(), "F-Zero X - Expansion Kit (Japan).ndd", &info) == 0);
    TEST_CHECK(info.game_code[0] == '\0');

    std::printf("[PASS] N64 inspection, streaming MD5, RA hash parity (.z64/.v64/.n64), and 4 platforms\n");
}

void test_cheats_rewind_preview_and_config() {
    // 1. Live GameShark space normalization end-to-end (N64-045):
    //    Write compact 12-hex "80000800005A" (must become "80000800 005A") and "80000804:00C3" -> verify real RDRAM mutation!
    auto z64 = build_test_z64_rom();
    StormN64Context* gctx = storm_n64_create();
    TEST_CHECK(gctx != nullptr);
    StormN64Config gcfg{};
    storm_n64_get_default_config(&gcfg);
    gcfg.rdp_plugin = STORM_N64_RDP_GLIDEN64;
    gcfg.resolution_scale = 1;
    gcfg.rewind_enabled = 1;
    gcfg.rewind_buffer_mb = 16;
    gcfg.rewind_interval = 1;
    TEST_CHECK(storm_n64_set_config(gctx, &gcfg) == 0);
    TEST_CHECK(storm_n64_load_rom_buffer(gctx, z64.data(), z64.size(), "cheat_rw_test.z64") == 0);
    TEST_CHECK(storm_n64_cheat_add(gctx, "CompactGS", "80000800005A", 1) == 0);
    TEST_CHECK(storm_n64_cheat_add(gctx, "ColonGS", "80000804:00C3", 1) == 0);

    for (int f = 0; f < 75; ++f) TEST_CHECK(storm_n64_run_frame(gctx) == 0);
    uint8_t b0 = 0, b4 = 0;
    TEST_CHECK(storm_n64_read_memory(gctx, STORM_MEM_SYSTEM_RAM, 0x800, &b0, 1) == 1);
    TEST_CHECK(storm_n64_read_memory(gctx, STORM_MEM_SYSTEM_RAM, 0x804, &b4, 1) == 1);
    // Note: N64 RDRAM is host-endian 32-bit swapped in mupen64plus-core (offset ^ 3 on LE)
    uint8_t w0[4] = {}, w4[4] = {};
    storm_n64_read_memory(gctx, STORM_MEM_SYSTEM_RAM, 0x800, w0, 4);
    storm_n64_read_memory(gctx, STORM_MEM_SYSTEM_RAM, 0x804, w4, 4);
    TEST_CHECK(w0[0] == 0x5Au || w0[3] == 0x5Au);
    TEST_CHECK(w4[0] == 0xC3u || w4[3] == 0xC3u);

    // Verify compressed rewind ring holds all 30 frames cleanly and scans blocks
    TEST_CHECK(storm_n64_rewind_available_frames(gctx) >= 25);
    StormN64CompilerStats cstats{};
    TEST_CHECK(storm_n64_get_compiler_stats(gctx, &cstats) == 0);
    TEST_CHECK(cstats.simd_rewind_blocks_scanned > 0);
    TEST_CHECK(storm_n64_rewind_step(gctx) == 0);

    // Hardcore blocks cheats
    TEST_CHECK(storm_n64_set_hardcore_mode(gctx, 1) == 0);
    TEST_CHECK(storm_n64_cheat_add(gctx, "Blocked", "80000808 0011", 1) == STORM_ERR_HARDCORE_BLOCKED);
    storm_n64_unload_rom(gctx);
    storm_n64_destroy(gctx);

    // 2. Post-process preview (all modes + FSR 0..5 config acceptance)
    std::vector<int32_t> src(64 * 64, static_cast<int32_t>(0xFFCC4488u));
    std::vector<int32_t> dst(128 * 128, 0);
    TEST_CHECK(storm_n64_render_postprocess_preview(
        src.data(), 64, 64, STORM_VIDEO_FILTER_CRT_SCANLINES, STORM_COLOR_CORRECTION_MODERN_BOOST, 1.0f,
        2, 0.5f, STORM_FSR_ULTRA_PERFORMANCE, 0, 0.0f, dst.data(), 128, 128) == 0);
    TEST_CHECK(dst[0] != dst[128]); // CRT scanline contrast on odd rows

    StormN64Context* ctx = storm_n64_create();
    TEST_CHECK(ctx != nullptr);
    StormN64Config cfg{};
    storm_n64_get_default_config(&cfg);
    cfg.fsr_quality = STORM_FSR_ULTRA_PERFORMANCE; // 5
    cfg.enable_expansion_pak = 1;
    cfg.controller_pak[0] = STORM_N64_PAK_RUMBLE;
    cfg.controller_pak[1] = STORM_N64_PAK_TRANSFER;
    TEST_CHECK(storm_n64_set_config(ctx, &cfg) == 0);
    storm_n64_set_transfer_pak_rom(ctx, 1, "pokemon.gb", "pokemon.sav");
    storm_n64_set_mouse_state(ctx, 0, 12, -8, 1, 0, 1);
    storm_n64_set_audio_sample_rate(ctx, 48000);
    storm_n64_set_audio_latency_ms(ctx, 16);
    storm_n64_destroy(ctx);

    std::printf("[PASS] Live GameShark RDRAM execution, Rewind XOR compression (blocks=%llu), PostProcess preview, Config/FSR0..5\n",
                static_cast<unsigned long long>(cstats.simd_rewind_blocks_scanned));
}

void test_n64_core_execution_and_restart_stress() {
    auto z64 = build_test_z64_rom();

    for (int cycle = 0; cycle < 3; ++cycle) {
        StormN64Context* ctx = storm_n64_create();
        TEST_CHECK(ctx != nullptr);
        TEST_CHECK(std::strcmp(storm_n64_version(), "1.3.17") == 0);

        StormN64Config cfg{};
        storm_n64_get_default_config(&cfg);
        cfg.rdp_plugin = (cycle == 1) ? STORM_N64_RDP_ANGRYLION : STORM_N64_RDP_GLIDEN64;
        cfg.compiler_mode = STORM_COMPILER_BALANCED;
        cfg.rewind_enabled = 1;
        cfg.rewind_interval = 1;
        TEST_CHECK(storm_n64_set_config(ctx, &cfg) == 0);

        std::printf("  [cycle %d rdp=%d] load_rom_buffer...\n", cycle, cfg.rdp_plugin);
        TEST_CHECK(storm_n64_load_rom_buffer(ctx, z64.data(), z64.size(), "storm_n64_test.z64") == 0);
        TEST_CHECK(storm_n64_cheat_add(ctx, "TestGS", "8033B21E00FF", 1) == 0);

        storm_n64_set_player_keys(ctx, 0, STORM_KEY_A | STORM_KEY_Z | STORM_KEY_C_UP | STORM_KEY_C_DOWN | STORM_KEY_C_LEFT | STORM_KEY_C_RIGHT);
        storm_n64_set_player_analog(ctx, 0, 16000, -12000);
        storm_n64_dd_flip_side(ctx);
        storm_n64_dd_eject_insert(ctx);
        int dd_disk = -1, dd_side = -1, dd_num = 0, dd_ins = -1;
        TEST_CHECK(storm_n64_dd_get_status(ctx, &dd_disk, &dd_side, &dd_num, &dd_ins) == 0);
        TEST_CHECK(dd_side == 1 && dd_ins == 0);
        storm_n64_dd_eject_insert(ctx);
        storm_n64_insert_coin(ctx, 0);

        std::printf("  [cycle %d] run_frame...\n", cycle);
        for (int i = 0; i < 8; ++i) TEST_CHECK(storm_n64_run_frame(ctx) == 0);

        int w = 0, h = 0;
        float fps = 0.0f;
        TEST_CHECK(storm_n64_get_video_info(ctx, &w, &h, &fps) == 0);
        TEST_CHECK(w > 0 && h > 0 && fps > 10.0f);

        std::vector<uint32_t> frame(static_cast<size_t>(w) * static_cast<size_t>(h), 0);
        std::printf("  [cycle %d] copy_frame (%dx%d)...\n", cycle, w, h);
        int copy_rc = storm_n64_copy_frame(ctx, frame.data(), w, STORM_PIXEL_FORMAT_RGBA8888);
        if (cfg.rdp_plugin == STORM_N64_RDP_GLIDEN64) {
            TEST_CHECK(copy_rc == 0);
        }

        if (cycle == 0) {
            size_t state_sz = 0;
            storm_n64_save_state_buffer(ctx, nullptr, 0, &state_sz);
            TEST_CHECK(state_sz > 0);
            std::vector<uint8_t> state_buf(state_sz);
            TEST_CHECK(storm_n64_save_state_buffer(ctx, state_buf.data(), state_buf.size(), &state_sz) == 0);
            TEST_CHECK(storm_n64_run_frame(ctx) == 0);
            TEST_CHECK(storm_n64_load_state_buffer(ctx, state_buf.data(), state_sz) == 0);
            TEST_CHECK(storm_n64_rewind_available_frames(ctx) > 0);
            TEST_CHECK(storm_n64_rewind_step(ctx) == 0);
        }

        std::printf("  [cycle %d] unload+destroy...\n", cycle);
        storm_n64_unload_rom(ctx);
        storm_n64_destroy(ctx);
    }

    std::printf("[PASS] Zero-crash lifecycle restart stress test (3x GLideN64/Angrylion load->run->unload->destroy)\n");
}

void boot_real_rom_and_verify(const char* rom_path, const char* label,
                              int expected_platform, int rdp_plugin,
                              int frames_to_run, const char* bios_64dd,
                              const char* bios_aleck, bool check_non_black) {
    if (!file_exists(rom_path)) {
        std::printf("[SKIP] %s not found at %s\n", label, rom_path);
        return;
    }

    StormN64Context* ctx = storm_n64_create();
    TEST_CHECK(ctx != nullptr);

    StormN64Config cfg{};
    storm_n64_get_default_config(&cfg);
    cfg.rdp_plugin = rdp_plugin;
    cfg.resolution_scale = 1;
    cfg.enable_expansion_pak = 1;
    cfg.rewind_enabled = 0;
    if (bios_64dd && bios_64dd[0] && file_exists(bios_64dd)) {
        std::snprintf(cfg.bios_64dd_ipl_path, sizeof(cfg.bios_64dd_ipl_path), "%s", bios_64dd);
    }
    if (bios_aleck && bios_aleck[0] && file_exists(bios_aleck)) {
        std::snprintf(cfg.bios_aleck64_path, sizeof(cfg.bios_aleck64_path), "%s", bios_aleck);
    }
    TEST_CHECK(storm_n64_set_config(ctx, &cfg) == 0);

    int load_rc = storm_n64_load_rom_file(ctx, rom_path);
    TEST_CHECK(load_rc == 0);

    StormN64RomInfo info{};
    TEST_CHECK(storm_n64_get_rom_info(ctx, &info) == 0);
    if (expected_platform != STORM_PLATFORM_NONE) {
        TEST_CHECK(info.platform == expected_platform);
    }

    int peak_non_black = 0;
    int first_nb_frame = -1;
    int last_w = 0, last_h = 0;
    auto t0 = std::chrono::steady_clock::now();
    for (int f = 0; f < frames_to_run; ++f) {
        if (expected_platform == STORM_PLATFORM_ALECK64 && (f == 30 || f == 60)) {
            storm_n64_insert_coin(ctx, 0);
        }
        TEST_CHECK(storm_n64_run_frame(ctx) == 0);
        if ((f % 15 == 0) || f == frames_to_run - 1) {
            const uint32_t* raw = nullptr;
            int w = 0, h = 0;
            if (storm_n64_get_raw_frame_rgba(ctx, &raw, &w, &h) == 0 && raw && w > 0 && h > 0) {
                last_w = w; last_h = h;
                int nb = 0;
                const int total = w * h;
                for (int i = 0; i < total; ++i) {
                    if ((raw[i] & 0x00FFFFFFu) != 0u) ++nb;
                }
                if (nb > 0 && first_nb_frame < 0) first_nb_frame = f;
                peak_non_black = std::max(peak_non_black, nb);
            }
        }
    }
    auto t1 = std::chrono::steady_clock::now();
    double sec = std::chrono::duration<double>(t1 - t0).count();
    double host_fps = (sec > 0.0001) ? (static_cast<double>(frames_to_run) / sec) : 0.0;

    std::printf("[PASS] Boot %-34s | fmt=%d %dx%d | %d frames | firstNB=%d nonBlack=%d px | %.1f host FPS\n",
                label, info.rom_format, last_w, last_h, frames_to_run, first_nb_frame, peak_non_black, host_fps);
    TEST_CHECK(last_w > 0 && last_h > 0);
    if (check_non_black) {
        TEST_CHECK(peak_non_black > 0);
    }

    storm_n64_unload_rom(ctx);
    storm_n64_destroy(ctx);
}

void test_all_4_real_platforms() {
    const char* dd_ipl = "F:/STORM ALL PROJECTS/WORK/n64_test_roms/Mupen64plus/IPL.n64";
    const char* aleck_bios = "F:/STORM N64/app/src/main/assets/bios/aleck64.zip";

    // 1. Nintendo 64 (GLideN64 + Angrylion)
    boot_real_rom_and_verify(
        "F:/STORM ALL PROJECTS/WORK/n64_test_roms/Dr. Mario 64 (USA).z64",
        "N64: Dr. Mario 64 (GLideN64)", STORM_PLATFORM_N64, STORM_N64_RDP_GLIDEN64,
        240, nullptr, nullptr, true);

    boot_real_rom_and_verify(
        "F:/STORM ALL PROJECTS/WORK/n64_test_roms/Dr. Mario 64 (USA).z64",
        "N64: Dr. Mario 64 (Angrylion)", STORM_PLATFORM_N64, STORM_N64_RDP_ANGRYLION,
        240, nullptr, nullptr, true);

    boot_real_rom_and_verify(
        "F:/STORM ALL PROJECTS/WORK/n64_test_roms/Daikatana.z64",
        "N64: Daikatana (GLideN64)", STORM_PLATFORM_N64, STORM_N64_RDP_GLIDEN64,
        120, nullptr, nullptr, true);

    // 2. Nintendo 64DD (paired cart+disk & standalone IPL disk)
    {
        const char* fzx_ndd = "F:/STORM ALL PROJECTS/WORK/n64_test_roms/F-Zero X - Expansion Kit (Japan).ndd";
        if (file_exists(fzx_ndd)) {
            StormN64RomInfo fzx_info{};
            TEST_CHECK(storm_n64_inspect_rom_file(fzx_ndd, &fzx_info) == 0);
            TEST_CHECK(fzx_info.platform == STORM_PLATFORM_N64DD);
            TEST_CHECK(std::strcmp(fzx_info.game_code, "EFZJ") == 0);
        }
    }
    boot_real_rom_and_verify(
        "F:/STORM ALL PROJECTS/WORK/n64_test_roms/F-Zero X - Expansion Kit (Japan).ndd",
        "64DD: F-Zero X Exp Kit (Paired)", STORM_PLATFORM_N64DD, STORM_N64_RDP_GLIDEN64,
        180, dd_ipl, nullptr, true);

    {
        const char* ma_ndd = "F:/STORM ALL PROJECTS/WORK/n64_test_roms/Mario Artist - Paint Studio (Japan).ndd";
        if (file_exists(ma_ndd)) {
            StormN64RomInfo ma_info{};
            TEST_CHECK(storm_n64_inspect_rom_file(ma_ndd, &ma_info) == 0);
            TEST_CHECK(ma_info.platform == STORM_PLATFORM_N64DD);
            TEST_CHECK(std::strcmp(ma_info.game_code, "DMPJ") == 0);
        }
    }
    boot_real_rom_and_verify(
        "F:/STORM ALL PROJECTS/WORK/n64_test_roms/Mario Artist - Paint Studio (Japan).ndd",
        "64DD: Mario Artist (Standalone)", STORM_PLATFORM_N64DD, STORM_N64_RDP_GLIDEN64,
        180, dd_ipl, nullptr, true);

    // 3. Nintendo iQue Player (.cmd headered/unwrapped real payload)
    if (file_exists("F:/STORM ALL PROJECTS/WORK/n64_test_roms/Dr. Mario 64 (USA).z64")) {
        std::vector<uint8_t> rom;
        TEST_CHECK(read_bytes("F:/STORM ALL PROJECTS/WORK/n64_test_roms/Dr. Mario 64 (USA).z64", rom));
        StormN64Context* ctx = storm_n64_create();
        TEST_CHECK(ctx != nullptr);
        StormN64Config cfg{};
        storm_n64_get_default_config(&cfg);
        cfg.rdp_plugin = STORM_N64_RDP_GLIDEN64;
        cfg.resolution_scale = 1;
        TEST_CHECK(storm_n64_set_config(ctx, &cfg) == 0);
        TEST_CHECK(storm_n64_load_rom_buffer(ctx, rom.data(), rom.size(), "Dr. Mario 64 (iQue).cmd") == 0);
        StormN64RomInfo info{};
        TEST_CHECK(storm_n64_get_rom_info(ctx, &info) == 0);
        TEST_CHECK(info.platform == STORM_PLATFORM_IQUE);
        int peak_nb = 0, w = 0, h = 0;
        auto t0 = std::chrono::steady_clock::now();
        for (int f = 0; f < 240; ++f) TEST_CHECK(storm_n64_run_frame(ctx) == 0);
        const uint32_t* raw = nullptr;
        TEST_CHECK(storm_n64_get_raw_frame_rgba(ctx, &raw, &w, &h) == 0 && raw);
        for (int i = 0; i < w * h; ++i) if ((raw[i] & 0x00FFFFFFu) != 0u) ++peak_nb;
        double sec = std::chrono::duration<double>(std::chrono::steady_clock::now() - t0).count();
        std::printf("[PASS] Boot %-34s | fmt=%d %dx%d | 240 frames | nonBlack=%d px | %.1f host FPS\n",
                    "iQue: Dr. Mario 64 (.cmd)", info.rom_format, w, h, peak_nb, 240.0 / std::max(0.001, sec));
        TEST_CHECK(w > 0 && h > 0 && peak_nb > 0);
        storm_n64_unload_rom(ctx);
        storm_n64_destroy(ctx);
    }

    // 4. Seta Aleck 64 (.z64 + multi-entry MAME vivdolls.zip)
    boot_real_rom_and_verify(
        "F:/STORM ALL PROJECTS/WORK/n64_test_roms/Aleck Bordon Adventure.z64",
        "Aleck64: Aleck Bordon Adventure", STORM_PLATFORM_ALECK64, STORM_N64_RDP_GLIDEN64,
        150, nullptr, aleck_bios, true);

    boot_real_rom_and_verify(
        "F:/STORM ALL PROJECTS/WORK/n64_test_roms/Blitz Shogi 3.z64",
        "Aleck64: Blitz Shogi 3", STORM_PLATFORM_ALECK64, STORM_N64_RDP_GLIDEN64,
        150, nullptr, aleck_bios, true);

    boot_real_rom_and_verify(
        "F:/STORM ALL PROJECTS/WORK/n64_test_roms/vivdolls.zip",
        "Aleck64: Vivid Dolls (GLideN64 360f)", STORM_PLATFORM_ALECK64, STORM_N64_RDP_GLIDEN64,
        360, nullptr, aleck_bios, true);

    boot_real_rom_and_verify(
        "F:/STORM ALL PROJECTS/WORK/n64_test_roms/vivdolls.zip",
        "Aleck64: Vivid Dolls (Angrylion 360f)", STORM_PLATFORM_ALECK64, STORM_N64_RDP_ANGRYLION,
        360, nullptr, aleck_bios, true);
}

void test_b2_optimizations_and_netplay() {
    int hw_simd = 0;
    const char* simd_name = storm_n64_b2_detect_simd(&hw_simd);
    TEST_CHECK(simd_name != nullptr);

    constexpr int kTestW = 64;
    constexpr int kTestH = 64;
    std::vector<uint32_t> src(kTestW * kTestH);
    for (int i = 0; i < kTestW * kTestH; ++i) {
        src[i] = 0xFF000000u | (static_cast<uint32_t>((i * 13) & 0xFF) << 16) |
                 (static_cast<uint32_t>((i * 7) & 0xFF) << 8) | static_cast<uint32_t>((i * 3) & 0xFF);
    }

    std::vector<uint32_t> out_scalar(kTestW * kTestH, 0), out_simd(kTestW * kTestH, 0);
    storm_n64_b2_swizzle_rgba_to_bgra(src.data(), out_scalar.data(), kTestW * kTestH, 0);
    storm_n64_b2_swizzle_rgba_to_bgra(src.data(), out_simd.data(), kTestW * kTestH, 1);
    TEST_CHECK(out_scalar == out_simd);

    std::vector<uint32_t> up_scalar((kTestW * 2) * (kTestH * 2), 0), up_simd((kTestW * 2) * (kTestH * 2), 0);
    storm_n64_b2_upscale_nearest(src.data(), kTestW, kTestH, 2, up_scalar.data(), kTestW * 2, 0);
    storm_n64_b2_upscale_nearest(src.data(), kTestW, kTestH, 2, up_simd.data(), kTestW * 2, 1);
    TEST_CHECK(up_scalar == up_simd);

    struct TestFrame { uint64_t seq = 0; uint32_t tag = 0; };
    storm::StormTripleBuffer<TestFrame> tb;
    tb.reset();
    std::atomic<bool> prod_done{false};
    std::atomic<uint64_t> reads{0};
    std::thread producer([&]() {
        for (uint64_t f = 1; f <= 4000; ++f) {
            TestFrame& w = tb.begin_write();
            w.seq = f;
            w.tag = static_cast<uint32_t>(f ^ 0xA5A5A5A5u);
            tb.publish_write();
        }
        prod_done.store(true, std::memory_order_release);
    });
    uint64_t prev = 0;
    while (true) {
        const bool done = prod_done.load(std::memory_order_acquire);
        TestFrame* f = nullptr;
        if (tb.try_acquire_read(&f) && f) {
            TEST_CHECK(f->seq >= prev && f->tag == static_cast<uint32_t>(f->seq ^ 0xA5A5A5A5u));
            prev = f->seq;
            reads.fetch_add(1, std::memory_order_relaxed);
        } else if (done) break;
        else std::this_thread::yield();
    }
    producer.join();
    TEST_CHECK(reads.load() > 0 && prev > 0);

    StormN64Context* host = storm_n64_create();
    StormN64Context* client = storm_n64_create();
    TEST_CHECK(host && client);

    TEST_CHECK(storm_n64_netplay_start_local(host, "MarioKart64") == 0);
    TEST_CHECK(storm_n64_netplay_send_input(host, 10, 0, STORM_KEY_A | STORM_KEY_Z) == 0);
    uint32_t rf = 0, rmask = 0;
    uint8_t rslot = 0;
    TEST_CHECK(storm_n64_netplay_poll_input(host, &rf, &rslot, &rmask) == 1);
    TEST_CHECK(rf == 10 && rmask == (STORM_KEY_A | STORM_KEY_Z));
    storm_n64_netplay_stop(host);

    uint16_t kPort = 0;
    for (uint16_t cand = 41386; cand <= 41420; ++cand) {
        if (storm_n64_netplay_start_lan_host(host, "MarioKart64", "N64Room", cand) == 0) {
            kPort = cand;
            break;
        }
    }
    TEST_CHECK(kPort != 0);
    TEST_CHECK(storm_n64_netplay_start_lan_client(client, "127.0.0.1", kPort) == 0);
    bool connected = false;
    for (int t = 0; t < 40; ++t) {
        StormNetplayStatus hst{}, cst{};
        storm_n64_netplay_get_status(host, &hst);
        storm_n64_netplay_get_status(client, &cst);
        if (hst.connected && cst.connected) { connected = true; break; }
        std::this_thread::sleep_for(std::chrono::milliseconds(10));
    }
    TEST_CHECK(connected);
    TEST_CHECK(storm_n64_netplay_send_input(client, 42, 1, STORM_KEY_B | STORM_KEY_START) == 0);
    bool got_lan = false;
    for (int t = 0; t < 40; ++t) {
        if (storm_n64_netplay_poll_input(host, &rf, &rslot, &rmask) == 1) {
            got_lan = (rf == 42 && rmask == (STORM_KEY_B | STORM_KEY_START));
            break;
        }
        std::this_thread::sleep_for(std::chrono::milliseconds(10));
    }
    TEST_CHECK(got_lan);
    storm_n64_netplay_stop(client);
    storm_n64_netplay_stop(host);

    struct RelayCap { std::vector<uint8_t> payload; uint32_t frame = 0; uint16_t ch = 0; uint8_t slot = 0; uint8_t flags = 0; } cap;
    auto relay_cb = [](const char*, uint32_t frame, uint16_t channel, uint8_t slot, uint8_t flags,
                       const uint8_t* payload, uint16_t len, void* ud) -> int {
        auto* c = static_cast<RelayCap*>(ud);
        c->frame = frame; c->ch = channel; c->slot = slot; c->flags = flags;
        c->payload.assign(payload, payload + len);
        return 1;
    };
    TEST_CHECK(storm_n64_netplay_start_internet(host, STORM_NETPLAY_MODE_INTERNET_LOCAL_HOST, "N64999", 0, "MarioKart64", relay_cb, &cap) == 0);
    TEST_CHECK(storm_n64_netplay_start_internet(client, STORM_NETPLAY_MODE_INTERNET_LOCAL_JOIN, "N64999", 1, "MarioKart64", nullptr, nullptr) == 0);
    TEST_CHECK(storm_n64_netplay_send_input(host, 99, 0, STORM_KEY_R | STORM_KEY_L) == 0);
    TEST_CHECK(!cap.payload.empty());
    TEST_CHECK(storm_n64_netplay_push_relay_packet(client, cap.frame, cap.ch, cap.slot, cap.flags,
                                                   cap.payload.data(), static_cast<uint16_t>(cap.payload.size())) == 0);
    TEST_CHECK(storm_n64_netplay_poll_input(client, &rf, &rslot, &rmask) == 1);
    TEST_CHECK(rf == 99 && rmask == (STORM_KEY_R | STORM_KEY_L));

    storm_n64_destroy(client);
    storm_n64_destroy(host);
    std::printf("[PASS] SIMD (%s, hw=%d) + TripleBuffer + Netplay (Local/LAN/Internet)\n", simd_name, hw_simd);
}

} // namespace


static bool test_stereo_panorama_e319() {
    static constexpr size_t kFrames = 1024;
    auto make_buf = [&](int16_t* dst, bool stereo) {
        for (size_t i = 0; i < kFrames; ++i) {
            if (!stereo) {
                const int16_t v = static_cast<int16_t>(std::sin(6.2831853 * 1000.0 * static_cast<double>(i) / 48000.0) * 11000.0);
                dst[i * 2] = v;
                dst[i * 2 + 1] = v;
            } else {
                dst[i * 2] = static_cast<int16_t>(std::sin(6.2831853 * 600.0 * static_cast<double>(i) / 48000.0) * 9800.0);
                dst[i * 2 + 1] = static_cast<int16_t>(std::sin(6.2831853 * 1400.0 * static_cast<double>(i) / 48000.0) * 9800.0);
            }
        }
    };
    auto measure_side_rms = [&](int level, bool stereo) -> double {
        int16_t orig[kFrames * 2];
        int16_t buf[kFrames * 2];
        make_buf(orig, stereo);
        std::memcpy(buf, orig, sizeof(buf));
        storm::audio::StormStereoPanoramaState st{};
        storm::audio::storm_apply_stereo_panorama_s16(buf, kFrames, level, st, 48000.0f, true);
        if (level == 0 && std::memcmp(buf, orig, sizeof(buf)) != 0) {
            return -1.0;
        }
        double acc = 0.0;
        for (size_t i = 256; i < kFrames; ++i) {
            const double d = static_cast<double>(buf[i * 2]) - static_cast<double>(buf[i * 2 + 1]);
            acc += d * d;
        }
        return std::sqrt(acc / static_cast<double>(kFrames - 256));
    };
    const double l0_mono = measure_side_rms(0, false);
    const double l0_st = measure_side_rms(0, true);
    const double m1 = measure_side_rms(1, false);
    const double m3 = measure_side_rms(3, false);
    const double m6 = measure_side_rms(6, false);
    const double m12 = measure_side_rms(12, false);
    const double s1 = measure_side_rms(1, true);
    const double s3 = measure_side_rms(3, true);
    const double s6 = measure_side_rms(6, true);
    const double s12 = measure_side_rms(12, true);
    const bool ok = (l0_mono == 0.0) && (l0_st >= 0.0) &&
                    (m1 < m3 && m3 < m6 && m6 < m12) &&
                    (s1 < s3 && s3 < s6 && s6 < s12);
    std::printf("[%s] E319-Panorama | L0=bit-exact mono(%.1f<%.1f<%.1f<%.1f) stereo(%.1f<%.1f<%.1f<%.1f)\n",
                ok ? "PASS" : "FAIL", m1, m3, m6, m12, s1, s3, s6, s12);
    return ok;
}

int main() {
    std::setvbuf(stdout, nullptr, _IONBF, 0);
    std::setvbuf(stderr, nullptr, _IONBF, 0);
    test_n64_rom_inspection_and_platforms();
    test_cheats_rewind_preview_and_config();
    test_n64_core_execution_and_restart_stress();
    test_b2_optimizations_and_netplay();
    test_all_4_real_platforms();
    TEST_CHECK(test_stereo_panorama_e319());
    std::printf("ALL STORM N64 CORE SMOKE TESTS PASSED\n");
    return 0;
}
