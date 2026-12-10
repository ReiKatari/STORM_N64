#include "storm_n64_core.h"
#include "storm_compiler.hpp"
#include "storm_netplay_transport.hpp"

#include <algorithm>
#include <atomic>
#include <cstdio>
#include <cstdlib>
#include <cstring>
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

std::vector<uint8_t> build_test_z64_rom() {
    // 1 MiB big-endian .z64 ROM with valid N64 header and tight MIPS boot loop
    std::vector<uint8_t> rom(1024 * 1024, 0);
    // Big-endian magic 0x80371240
    rom[0] = 0x80; rom[1] = 0x37; rom[2] = 0x12; rom[3] = 0x40;
    // Clock rate
    rom[4] = 0x00; rom[5] = 0x00; rom[6] = 0x00; rom[7] = 0x0F;
    // PC = 0x80000400
    rom[8] = 0x80; rom[9] = 0x00; rom[10] = 0x04; rom[11] = 0x00;
    // Title at 0x20
    const char* title = "STORM N64 TEST ROM  ";
    std::memcpy(rom.data() + 0x20, title, 20);
    // Game code 'NSTE'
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

    // .v64 byteswapped
    std::vector<uint8_t> v64(z64.begin(), z64.begin() + 64 * 1024);
    for (size_t i = 0; i + 1 < v64.size(); i += 2) std::swap(v64[i], v64[i + 1]);
    TEST_CHECK(storm_n64_inspect_rom_buffer(v64.data(), v64.size(), "Pilotwings (USA).v64", &info) == 0);
    TEST_CHECK(info.platform == STORM_PLATFORM_N64);
    TEST_CHECK(info.rom_format == 1);

    // .n64 little-endian
    std::vector<uint8_t> n64(z64.begin(), z64.begin() + 64 * 1024);
    for (size_t i = 0; i + 3 < n64.size(); i += 4) {
        std::swap(n64[i], n64[i + 3]);
        std::swap(n64[i + 1], n64[i + 2]);
    }
    TEST_CHECK(storm_n64_inspect_rom_buffer(n64.data(), n64.size(), "Ocarina (Europe).n64", &info) == 0);
    TEST_CHECK(info.platform == STORM_PLATFORM_N64);
    TEST_CHECK(info.rom_format == 2);

    // 64DD
    std::vector<uint8_t> ndd(64 * 1024, 0);
    std::memcpy(ndd.data(), "NINTENDO64DD", 12);
    TEST_CHECK(storm_n64_inspect_rom_buffer(ndd.data(), ndd.size(), "F-Zero X Expansion Kit.ndd", &info) == 0);
    TEST_CHECK(info.platform == STORM_PLATFORM_N64DD);
    TEST_CHECK((info.hw_flags & STORM_HW_64DD) != 0);

    // iQue Player
    TEST_CHECK(storm_n64_inspect_rom_buffer(z64.data(), 64 * 1024, "Sin and Punishment.wad", &info) == 0);
    TEST_CHECK(info.platform == STORM_PLATFORM_IQUE);
    TEST_CHECK((info.hw_flags & STORM_HW_IQUE) != 0);

    // Aleck 64
    TEST_CHECK(storm_n64_inspect_rom_buffer(z64.data(), 64 * 1024, "Magical Tetris Challenge (Aleck 64).z64", &info) == 0);
    TEST_CHECK(info.platform == STORM_PLATFORM_ALECK64);
    TEST_CHECK((info.hw_flags & STORM_HW_ALECK64) != 0);

    std::printf("[PASS] N64 inspection across N64/64DD/iQue/Aleck64 & z64/v64/n64 formats\n");
}

void test_n64_core_execution() {
    auto z64 = build_test_z64_rom();

    StormN64Context* ctx = storm_n64_create();
    TEST_CHECK(ctx != nullptr);
    TEST_CHECK(std::strcmp(storm_n64_version(), "1.0.1") == 0);

    StormN64Config cfg{};
    storm_n64_get_default_config(&cfg);
    TEST_CHECK(cfg.fsr_mode == 2);
    TEST_CHECK(cfg.fsr_quality == STORM_FSR_SUPER_QUALITY);
    cfg.compiler_mode = STORM_COMPILER_BALANCED;
    cfg.rewind_enabled = 1;
    cfg.rewind_interval = 1;
    TEST_CHECK(storm_n64_set_config(ctx, &cfg) == 0);

    int load_rc = storm_n64_load_rom_buffer(ctx, z64.data(), z64.size(), "storm_n64_test.z64");
    TEST_CHECK(load_rc == 0);

    StormN64RomInfo loaded_info{};
    TEST_CHECK(storm_n64_get_rom_info(ctx, &loaded_info) == 0);
    TEST_CHECK(loaded_info.platform == STORM_PLATFORM_N64);

    // Test 4-player analog, all 4 C-buttons, keys, 64DD flip/eject, Aleck64 coin
    storm_n64_set_player_keys(ctx, 0, STORM_KEY_A | STORM_KEY_Z | STORM_KEY_C_UP | STORM_KEY_C_DOWN | STORM_KEY_C_LEFT | STORM_KEY_C_RIGHT);
    storm_n64_set_player_analog(ctx, 0, 16000, -12000);
    storm_n64_dd_flip_side(ctx);
    storm_n64_dd_eject_insert(ctx);
    int dd_disk = -1, dd_side = -1, dd_num = 0, dd_ins = -1;
    TEST_CHECK(storm_n64_dd_get_status(ctx, &dd_disk, &dd_side, &dd_num, &dd_ins) == 0);
    TEST_CHECK(dd_side == 1 && dd_ins == 0);
    storm_n64_dd_eject_insert(ctx);
    storm_n64_insert_coin(ctx, 0);

    for (int i = 0; i < 8; ++i) {
        TEST_CHECK(storm_n64_run_frame(ctx) == 0);
    }

    int w = 0, h = 0;
    float fps = 0.0f;
    TEST_CHECK(storm_n64_get_video_info(ctx, &w, &h, &fps) == 0);
    TEST_CHECK(w > 0 && h > 0 && fps > 10.0f);

    std::vector<uint32_t> frame(static_cast<size_t>(w) * static_cast<size_t>(h), 0);
    TEST_CHECK(storm_n64_copy_frame(ctx, frame.data(), w, STORM_PIXEL_FORMAT_RGBA8888) == 0);

    // Savestate buffer roundtrip
    size_t state_sz = 0;
    storm_n64_save_state_buffer(ctx, nullptr, 0, &state_sz);
    TEST_CHECK(state_sz > 0);
    std::vector<uint8_t> state_buf(state_sz);
    TEST_CHECK(storm_n64_save_state_buffer(ctx, state_buf.data(), state_buf.size(), &state_sz) == 0);
    TEST_CHECK(storm_n64_run_frame(ctx) == 0);
    TEST_CHECK(storm_n64_load_state_buffer(ctx, state_buf.data(), state_sz) == 0);

    // Rewind step
    TEST_CHECK(storm_n64_rewind_available_frames(ctx) > 0);
    TEST_CHECK(storm_n64_rewind_step(ctx) == 0);

    // RA hash
    char ra_hash[33] = {};
    TEST_CHECK(storm_n64_compute_ra_hash_buffer(z64.data(), z64.size(), STORM_PLATFORM_N64, ra_hash) == 0);
    TEST_CHECK(std::strlen(ra_hash) == 32);

    // Compiler stats
    StormN64CompilerStats stats{};
    TEST_CHECK(storm_n64_get_compiler_stats(ctx, &stats) == 0);
    TEST_CHECK(stats.enabled == 1);

    storm_n64_unload_rom(ctx);
    storm_n64_destroy(ctx);
    std::printf("[PASS] N64 real mupen64plus_next_libretro execution (%dx%d @ %.2f FPS, state=%zu B)\n",
                w, h, fps, state_sz);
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

    std::vector<uint32_t> out_scalar(kTestW * kTestH, 0);
    std::vector<uint32_t> out_simd(kTestW * kTestH, 0);
    storm_n64_b2_swizzle_rgba_to_bgra(src.data(), out_scalar.data(), kTestW * kTestH, 0);
    storm_n64_b2_swizzle_rgba_to_bgra(src.data(), out_simd.data(), kTestW * kTestH, 1);
    TEST_CHECK(out_scalar == out_simd);

    std::vector<uint32_t> up_scalar_2x((kTestW * 2) * (kTestH * 2), 0);
    std::vector<uint32_t> up_simd_2x((kTestW * 2) * (kTestH * 2), 0);
    storm_n64_b2_upscale_nearest(src.data(), kTestW, kTestH, 2, up_scalar_2x.data(), kTestW * 2, 0);
    storm_n64_b2_upscale_nearest(src.data(), kTestW, kTestH, 2, up_simd_2x.data(), kTestW * 2, 1);
    TEST_CHECK(up_scalar_2x == up_simd_2x);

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
        } else if (done) {
            break;
        } else {
            std::this_thread::yield();
        }
    }
    producer.join();
    TEST_CHECK(reads.load() > 0 && prev > 0);

    // Netplay: Local + LAN + Internet relay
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

    constexpr uint16_t kPort = 54386;
    TEST_CHECK(storm_n64_netplay_start_lan_host(host, "MarioKart64", "N64Room", kPort) == 0);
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

int main() {
    test_n64_rom_inspection_and_platforms();
    test_n64_core_execution();
    test_b2_optimizations_and_netplay();
    std::printf("ALL STORM N64 CORE SMOKE TESTS PASSED\n");
    return 0;
}
