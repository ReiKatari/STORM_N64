/* * * * * * * * * * * * * * * * * * * * * * * * * * * * * * * * * * * * * *
 *   Mupen64plus - device.c                                                *
 *   Mupen64Plus homepage: https://mupen64plus.org/                        *
 *   Copyright (C) 2016 Bobby Smiles                                       *
 *                                                                         *
 *   This program is free software; you can redistribute it and/or modify  *
 *   it under the terms of the GNU General Public License as published by  *
 *   the Free Software Foundation; either version 2 of the License, or     *
 *   (at your option) any later version.                                   *
 *                                                                         *
 *   This program is distributed in the hope that it will be useful,       *
 *   but WITHOUT ANY WARRANTY; without even the implied warranty of        *
 *   MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the         *
 *   GNU General Public License for more details.                          *
 *                                                                         *
 *   You should have received a copy of the GNU General Public License     *
 *   along with this program; if not, write to the                         *
 *   Free Software Foundation, Inc.,                                       *
 *   51 Franklin Street, Fifth Floor, Boston, MA 02110-1301, USA.          *
 * * * * * * * * * * * * * * * * * * * * * * * * * * * * * * * * * * * * * */

#include "device.h"
#include <stdlib.h>
#include <string.h>

#include <libretro_private.h>

#ifdef __LIBRETRO__
#include <libretro.h>
#include <mupen64plus-next_common.h>
extern retro_input_state_t input_cb;
#endif // __LIBRETRO__

#include "main/util.h"
#include "memory/memory.h"
#include "pif/pif.h"
#include "r4300/r4300_core.h"
#include "rcp/ai/ai_controller.h"
#include "rcp/mi/mi_controller.h"
#include "rcp/pi/pi_controller.h"
#include "rcp/rdp/rdp_core.h"
#include "rcp/ri/ri_controller.h"
#include "rcp/rsp/rsp_core.h"
#include "rcp/si/si_controller.h"
#include "rcp/vi/vi_controller.h"

#define ARRAY_SIZE(x) (sizeof(x)/sizeof((x)[0]))


static void read_open_bus(void* opaque, uint32_t address, uint32_t* value)
{
    (void)opaque;
    *value = (address & 0xffff);
    *value |= (*value << 16);
}

static void write_open_bus(void* opaque, uint32_t address, uint32_t value, uint32_t mask)
{
    (void)opaque; (void)address; (void)value; (void)mask;
}

static void ensure_aleck_sdram(struct device* dev)
{
    if (dev && !dev->aleck_sdram) {
        dev->aleck_sdram = (uint32_t*)calloc(0x100000, sizeof(uint32_t));
    }
}

static void read_aleck_sdram(void* opaque, uint32_t address, uint32_t* value)
{
    struct device* dev = (struct device*)opaque;
    ensure_aleck_sdram(dev);
    uint32_t idx = (address & UINT32_C(0x003ffffc)) >> 2;
    *value = dev->aleck_sdram ? dev->aleck_sdram[idx] : 0;
}

static void write_aleck_sdram(void* opaque, uint32_t address, uint32_t value, uint32_t mask)
{
    struct device* dev = (struct device*)opaque;
    ensure_aleck_sdram(dev);
    if (dev->aleck_sdram) {
        uint32_t idx = (address & UINT32_C(0x003ffffc)) >> 2;
        masked_write(&dev->aleck_sdram[idx], value, mask);
    }
}

static void read_aleck_io(void* opaque, uint32_t address, uint32_t* value)
{
    struct device* dev = (struct device*)opaque;
    uint32_t off = address & UINT32_C(0x00ffffff);
    if (off == 0x00800000u) {
        /* 0xC0800000..0xC0800003: upper half = DIPSW1/2 (idle 0xFFFF), lower half = P1/P2 JAMMA (active-low). */
        uint16_t jamma_p12 = 0xffffu;
#ifdef __LIBRETRO__
        if (input_cb) {
            uint16_t p1 = 0xffu, p2 = 0xffu;
            if (input_cb(0, RETRO_DEVICE_JOYPAD, 0, RETRO_DEVICE_ID_JOYPAD_UP))    p1 &= ~0x01u;
            if (input_cb(0, RETRO_DEVICE_JOYPAD, 0, RETRO_DEVICE_ID_JOYPAD_DOWN))  p1 &= ~0x02u;
            if (input_cb(0, RETRO_DEVICE_JOYPAD, 0, RETRO_DEVICE_ID_JOYPAD_LEFT))  p1 &= ~0x04u;
            if (input_cb(0, RETRO_DEVICE_JOYPAD, 0, RETRO_DEVICE_ID_JOYPAD_RIGHT)) p1 &= ~0x08u;
            if (input_cb(0, RETRO_DEVICE_JOYPAD, 0, RETRO_DEVICE_ID_JOYPAD_B))     p1 &= ~0x10u; /* A/Btn1 */
            if (input_cb(0, RETRO_DEVICE_JOYPAD, 0, RETRO_DEVICE_ID_JOYPAD_Y))     p1 &= ~0x20u; /* B/Btn2 */
            if (input_cb(0, RETRO_DEVICE_JOYPAD, 0, RETRO_DEVICE_ID_JOYPAD_L2))    p1 &= ~0x40u; /* Z/Btn3 */
            if (input_cb(1, RETRO_DEVICE_JOYPAD, 0, RETRO_DEVICE_ID_JOYPAD_UP))    p2 &= ~0x01u;
            if (input_cb(1, RETRO_DEVICE_JOYPAD, 0, RETRO_DEVICE_ID_JOYPAD_DOWN))  p2 &= ~0x02u;
            if (input_cb(1, RETRO_DEVICE_JOYPAD, 0, RETRO_DEVICE_ID_JOYPAD_LEFT))  p2 &= ~0x04u;
            if (input_cb(1, RETRO_DEVICE_JOYPAD, 0, RETRO_DEVICE_ID_JOYPAD_RIGHT)) p2 &= ~0x08u;
            if (input_cb(1, RETRO_DEVICE_JOYPAD, 0, RETRO_DEVICE_ID_JOYPAD_B))     p2 &= ~0x10u;
            if (input_cb(1, RETRO_DEVICE_JOYPAD, 0, RETRO_DEVICE_ID_JOYPAD_Y))     p2 &= ~0x20u;
            if (input_cb(1, RETRO_DEVICE_JOYPAD, 0, RETRO_DEVICE_ID_JOYPAD_L2))    p2 &= ~0x40u;
            jamma_p12 = (uint16_t)((p2 << 8) | p1);
        }
#endif
        *value = UINT32_C(0xffff0000) | (uint32_t)jamma_p12;
    } else if (off == 0x00800004u) {
        /* 0xC0800004..0xC0800005 (bits 31:16): active-low P1 START(0), P2 START(1), COIN1(2), COIN2(3), SERVICE(4), TEST(5). */
        uint16_t sys_hi = 0xffffu;
#ifdef __LIBRETRO__
        if (input_cb) {
            if (input_cb(0, RETRO_DEVICE_JOYPAD, 0, RETRO_DEVICE_ID_JOYPAD_START))  sys_hi &= ~0x0001u;
            if (input_cb(1, RETRO_DEVICE_JOYPAD, 0, RETRO_DEVICE_ID_JOYPAD_START))  sys_hi &= ~0x0002u;
            if (input_cb(0, RETRO_DEVICE_JOYPAD, 0, RETRO_DEVICE_ID_JOYPAD_SELECT)) sys_hi &= ~0x0004u;
            if (input_cb(0, RETRO_DEVICE_JOYPAD, 0, RETRO_DEVICE_ID_JOYPAD_L3))     sys_hi &= ~0x0010u;
            if (input_cb(0, RETRO_DEVICE_JOYPAD, 0, RETRO_DEVICE_ID_JOYPAD_R3))     sys_hi &= ~0x0020u;
        }
#endif
        *value = ((uint32_t)sys_hi << 16) | UINT32_C(0x0000ffff);
    } else if (off == 0x00800040u) {
        *value = (dev->aleck_io_regs[0x40 >> 2] & UINT32_C(0xffff0000)) | UINT32_C(0x00000002); /* bit 1 = ready */
    } else if (off < 0x00800100u && off >= 0x00800000u) {
        *value = dev->aleck_io_regs[(off - 0x00800000u) >> 2];
    } else {
        *value = 0;
    }
}

static void write_aleck_io(void* opaque, uint32_t address, uint32_t value, uint32_t mask)
{
    struct device* dev = (struct device*)opaque;
    uint32_t off = address & UINT32_C(0x00ffffff);
    if (off >= 0x00800000u && off < 0x00800100u) {
        masked_write(&dev->aleck_io_regs[(off - 0x00800000u) >> 2], value, mask);
    }
}

static void get_pi_dma_handler(struct cart* cart, struct dd_controller* dd, uint32_t address, void** opaque, const struct pi_dma_handler** handler)
{
#define RW(o, x) \
    do { \
    static const struct pi_dma_handler h = { x ## _dma_read, x ## _dma_write }; \
    *opaque = (o); \
    *handler = &h; \
    } while(0)

    if (address >= MM_CART_ROM) {
        if (address >= MM_CART_DOM3) {
            /* 0x1fd00000 - 0x7fffffff : dom3 addr2, cart rom */
            RW(cart, cart_dom3);
        }
        else {
            /* 0x10000000 - 0x1fbfffff : dom1 addr2, cart rom */
            RW(&cart->cart_rom, cart_rom);
        }
    }
    else if (address >= MM_DOM2_ADDR2) {
        /* 0x08000000 - 0x0fffffff : dom2 addr2, cart save */
        RW(cart, cart_dom2);
    }
    else if (address >= MM_DOM2_ADDR1) {
        /* 0x05000000 - 0x05ffffff : dom2 addr1, dd buffers */
        /* 0x06000000 - 0x07ffffff : dom1 addr1, dd rom */
        RW(dd, dd_dom);
    }
#undef RW
}

void setup_retroarch_memory_map(const struct mem_mapping mappings[], size_t mappings_count, struct device* dev) {
    // We allocate space for the number of mappings passed as arguments, and two additional slots since we map RDRAM and PIF as two separate mappings each.
    // There will be a few unused slots at the end of the array, but they will just get ignored by Retroarch
    struct retro_memory_descriptor *descs = (struct retro_memory_descriptor *)calloc(mappings_count + 2, sizeof(struct retro_memory_descriptor));

    struct retro_memory_map retromap;

    if (!descs) return;

    int mapped_regions_count = 0;

    for (int i = 0; i < mappings_count; i++) {
        const struct mem_mapping mapping = mappings[i];

        if (mapping.type == M64P_MEM_RDRAM) {
            // RDRAM is accessible cached, map to KSEG0 as well as KSEG1
            // RDRAM sets its pointer after the mappings struct is created, so we need to get it from the dev struct
            descs[mapped_regions_count].ptr = dev->rdram.dram;
            descs[mapped_regions_count].start = R4300_KSEG0 | mapping.begin;
            descs[mapped_regions_count].len = mapping.retroarch_mapping.len;
            descs[mapped_regions_count].flags = mapping.retroarch_mapping.flags;
            descs[mapped_regions_count].select = 0x20000000;
            descs[mapped_regions_count].disconnect = 0xC0000000;
            mapped_regions_count++;

            descs[mapped_regions_count].ptr = dev->rdram.dram;
            descs[mapped_regions_count].start = R4300_KSEG1 | mapping.begin;
            descs[mapped_regions_count].len = mapping.retroarch_mapping.len;
            descs[mapped_regions_count].flags = mapping.retroarch_mapping.flags;
            mapped_regions_count++;
        }
        else if (mapping.type == M64P_MEM_RSPMEM) {
            // RSPMEM sets its pointer after the mappings struct is created, so we need to get it from the dev struct
            descs[mapped_regions_count].ptr = dev->sp.mem;
            descs[mapped_regions_count].start = R4300_KSEG1 | mapping.begin;
            descs[mapped_regions_count].len = mapping.retroarch_mapping.len;
            descs[mapped_regions_count].flags = mapping.retroarch_mapping.flags;
            mapped_regions_count++;
        }
        else if (mapping.type == M64P_MEM_FLASHRAMSTAT) {
            // Handle save data as a special case, can use two different pointers
            if (dev->cart.use_flashram == -1) {
                descs[mapped_regions_count].ptr = &dev->cart.sram;
            }
            else {
                descs[mapped_regions_count].ptr = &dev->cart.flashram;
            }

            descs[mapped_regions_count].start = R4300_KSEG1 | mapping.begin;
            descs[mapped_regions_count].len = mapping.retroarch_mapping.len;
            descs[mapped_regions_count].flags = mapping.retroarch_mapping.flags;
            mapped_regions_count++;
        }
        else if (mapping.type == M64P_MEM_ROM) {
            // Cart rom sets its pointer after the mappings struct is created, so we need to get it from the dev struct
            descs[mapped_regions_count].ptr = dev->cart.cart_rom.rom;
            descs[mapped_regions_count].start = R4300_KSEG1 | mapping.begin;
            descs[mapped_regions_count].len = mapping.retroarch_mapping.len;
            descs[mapped_regions_count].flags = mapping.retroarch_mapping.flags;
            mapped_regions_count++;
        }
        else if (mapping.type == M64P_MEM_DDREG) {
            // DD Regs sets its pointer after the mappings struct is created, so we need to get it from the dev struct
            descs[mapped_regions_count].ptr = dev->dd.regs;
            descs[mapped_regions_count].start = R4300_KSEG1 | mapping.begin;
            descs[mapped_regions_count].len = mapping.retroarch_mapping.len;
            descs[mapped_regions_count].flags = mapping.retroarch_mapping.flags;
            mapped_regions_count++;
        }
        else if (mapping.type == M64P_MEM_DDROM) {
            // DD rom sets its pointer after the mappings struct is created, so we need to get it from the dev struct
            descs[mapped_regions_count].ptr = (void*)dev->dd.rom;
            descs[mapped_regions_count].start = R4300_KSEG1 | mapping.begin;
            descs[mapped_regions_count].len = mapping.retroarch_mapping.len;
            descs[mapped_regions_count].flags = mapping.retroarch_mapping.flags;
            mapped_regions_count++;
        }
        else if (mapping.type == M64P_MEM_PIF) {
            // Map PIF as two regions to allow making the PIF ROM read only
            descs[mapped_regions_count].ptr = dev->pif.base;
            descs[mapped_regions_count].start = R4300_KSEG1 | mapping.begin;
            descs[mapped_regions_count].len = PIF_ROM_SIZE;
            descs[mapped_regions_count].flags = RETRO_MEMDESC_CONST;
            mapped_regions_count++;

            descs[mapped_regions_count].ptr = dev->pif.ram;
            descs[mapped_regions_count].start = R4300_KSEG1 | mapping.begin + PIF_ROM_SIZE;
            descs[mapped_regions_count].len = PIF_RAM_SIZE;
            descs[mapped_regions_count].flags = 0;
            mapped_regions_count++;
        }
        else if (mapping.retroarch_mapping.ptr != NULL) {
            // Map memory regions that don't need special handling
            descs[mapped_regions_count].ptr = mapping.retroarch_mapping.ptr;
            descs[mapped_regions_count].start = R4300_KSEG1 | mapping.begin;
            descs[mapped_regions_count].len = mapping.retroarch_mapping.len;
            descs[mapped_regions_count].flags = mapping.retroarch_mapping.flags;
            mapped_regions_count++;
        }
    }

    retromap.descriptors = descs;
    retromap.num_descriptors = mapped_regions_count;

    environ_cb(RETRO_ENVIRONMENT_SET_MEMORY_MAPS, &retromap);
    free(descs);
}

void init_device(struct device* dev,
    /* memory */
    void* base,
    /* r4300 */
    unsigned int emumode,
    unsigned int count_per_op,
    unsigned int count_per_op_denom_pot,
    int no_compiled_jump,
    int randomize_interrupt,
    uint32_t start_address,
    /* ai */
    void* aout, const struct audio_out_backend_interface* iaout, float dma_modifier,
    /* si */
    unsigned int si_dma_duration,
    /* rdram */
    size_t dram_size,
    /* pif */
    void* jbds[PIF_CHANNELS_COUNT],
    const struct joybus_device_interface* ijbds[PIF_CHANNELS_COUNT],
    /* vi */
    unsigned int vi_clock, unsigned int expected_refresh_rate,
    /* cart */
    void* af_rtc_clock, const struct clock_backend_interface* iaf_rtc_clock,
    size_t rom_size,
    uint16_t eeprom_type,
    void* eeprom_storage, const struct storage_backend_interface* ieeprom_storage,
    uint32_t flashram_type,
    void* flashram_storage, const struct storage_backend_interface* iflashram_storage,
    void* sram_storage, const struct storage_backend_interface* isram_storage,
    /* dd */
    void* dd_rtc_clock, const struct clock_backend_interface* dd_rtc_iclock,
    size_t dd_rom_size,
    void* dd_disk, const struct storage_backend_interface* dd_idisk)
{
    struct interrupt_handler interrupt_handlers[] = {
        { &dev->vi,        vi_vertical_interrupt_event }, /* VI */
        { &dev->r4300,     compare_int_handler         }, /* COMPARE */
        { &dev->r4300,     check_int_handler           }, /* CHECK */
        { &dev->si,        si_end_of_dma_event         }, /* SI */
        { &dev->pi,        pi_end_of_dma_event         }, /* PI */
        { &dev->r4300.cp0, special_int_handler         }, /* SPECIAL */
        { &dev->ai,        ai_end_of_dma_event         }, /* AI */
        { &dev->sp,        rsp_interrupt_event         }, /* SP */
        { &dev->dp,        rdp_interrupt_event         }, /* DP */
        { &dev->pif,       hw2_int_handler             }, /* HW2 */
        { dev,             nmi_int_handler             }, /* NMI */
        { dev,             reset_hard_handler          }, /* reset_hard */
        { &dev->sp,        rsp_end_of_dma_event        },
        { &dev->dd,        dd_mecha_int_handler        }, /* DD MECHA */
        { &dev->dd,        dd_bm_int_handler           }, /* DD BM */
        { &dev->dd,        dd_dv_int_handler           }, /* DD DRIVE */
    };

#define R(x) read_ ## x
#define W(x) write_ ## x
#define RW(x) R(x), W(x)
#define A(x,m) (x), (x) | (m)
    struct mem_mapping mappings[] = {
        /* clear mappings */
        { 0x00000000, 0xffffffff, M64P_MEM_NOTHING, { NULL, RW(open_bus) }, { NULL, 0, 0 } },
        /* memory map */
        { A(MM_RDRAM_DRAM, 0x3efffff), M64P_MEM_RDRAM, { &dev->rdram, RW(rdram_dram) }, {NULL, dram_size, RETRO_MEMDESC_SYSTEM_RAM } },
        { A(MM_RDRAM_REGS, 0xfffff), M64P_MEM_RDRAMREG, { &dev->rdram, RW(rdram_regs) }, { dev->rdram.regs, 0xfffff, 0 } },
        { A(MM_RSP_MEM, 0xffff), M64P_MEM_RSPMEM, { &dev->sp, RW(rsp_mem) }, { NULL, 0xffff, 0 } },
        { A(MM_RSP_REGS, 0xffff), M64P_MEM_RSPREG, { &dev->sp, RW(rsp_regs) }, { dev->sp.regs, 0xffff, 0 } },
        { A(MM_RSP_REGS2, 0xffff), M64P_MEM_RSP, { &dev->sp, RW(rsp_regs2) }, { dev->sp.regs2, 0xffff, 0 } },
        { A(MM_DPC_REGS, 0xffff), M64P_MEM_DP, { &dev->dp, RW(dpc_regs) }, { dev->dp.dpc_regs, 0xffff, 0 } },
        { A(MM_DPS_REGS, 0xffff), M64P_MEM_DPS, { &dev->dp, RW(dps_regs) }, { dev->dp.dps_regs, 0xffff, 0 } },
        { A(MM_MI_REGS, 0xffff), M64P_MEM_MI, { &dev->mi, RW(mi_regs) }, { dev->mi.regs, 0xffff, 0 } },
        { A(MM_VI_REGS, 0xffff), M64P_MEM_VI, { &dev->vi, RW(vi_regs) }, { dev->vi.regs, 0xffff, 0} },
        { A(MM_AI_REGS, 0xffff), M64P_MEM_AI, { &dev->ai, RW(ai_regs) }, { dev->ai.regs, 0xffff, 0} },
        { A(MM_PI_REGS, 0xffff), M64P_MEM_PI, { &dev->pi, RW(pi_regs) }, { dev->pi.regs, 0xffff, 0} },
        { A(MM_RI_REGS, 0xffff), M64P_MEM_RI, { &dev->ri, RW(ri_regs) }, { dev->ri.regs, 0xffff, 0} },
        { A(MM_SI_REGS, 0xffff), M64P_MEM_SI, { &dev->si, RW(si_regs) }, { dev->si.regs, 0xffff, 0} },
        { A(MM_DOM2_ADDR1, 0xffffff), M64P_MEM_NOTHING, { NULL, RW(open_bus) }, { NULL, 0xffffff, 0 } },
        { A(MM_DD_ROM, 0x1ffffff), M64P_MEM_NOTHING, { NULL, RW(open_bus) }, { NULL, 0x1ffffff, 0 } },
        { A(MM_DOM2_ADDR2, 0x1ffff), M64P_MEM_FLASHRAMSTAT, { &dev->cart, RW(cart_dom2) }, { NULL, 0x1ffff, 0} },
        { A(MM_IS_VIEWER, 0xfff), M64P_MEM_NOTHING, { &dev->is, RW(is_viewer) }, { NULL, 0xfff, 0 } },
        { A(MM_CART_ROM, min(rom_size-1, 0xfbfffff)), M64P_MEM_ROM, { &dev->cart.cart_rom, RW(cart_rom) }, { NULL, rom_size-1, RETRO_MEMDESC_CONST } },
        { A(MM_PIF_MEM, 0xffff), M64P_MEM_PIF, { &dev->pif, RW(pif_mem) }, { NULL, 0xffff, 0 } },
        /* Seta Aleck 64 high physical regions: 4 MiB SDRAM (0xC0000000..0xC03FFFFF) & IO (0xC0800000..0xC0FFFFFF) */
        { UINT32_C(0xc0000000), UINT32_C(0xc03fffff), M64P_MEM_NOTHING, { dev, RW(aleck_sdram) }, { NULL, 0x3fffff, 0 } },
        { UINT32_C(0xc0800000), UINT32_C(0xc0ffffff), M64P_MEM_NOTHING, { dev, RW(aleck_io) }, { NULL, 0x7fffff, 0 } }
    };

    if (dev->aleck_sdram) {
        free(dev->aleck_sdram);
        dev->aleck_sdram = NULL;
    }
    memset(dev->aleck_io_regs, 0, sizeof(dev->aleck_io_regs));

    /* init and map DD if present */
    if (dd_rom_size > 0) {
        mappings[14] = (struct mem_mapping){ A(MM_DOM2_ADDR1, 0xffffff), M64P_MEM_DDREG, { &dev->dd, RW(dd_regs) }, { NULL, 0xffffff, 0 } };
        mappings[15] = (struct mem_mapping){ A(MM_DD_ROM, dd_rom_size-1), M64P_MEM_DDROM, { &dev->dd, RW(dd_rom) }, { NULL, dd_rom_size-1, RETRO_MEMDESC_CONST } };

        init_dd(&dev->dd,
                dd_rtc_clock, dd_rtc_iclock,
                mem_base_u32(base, MM_DD_ROM), dd_rom_size,
                dd_disk, dd_idisk,
                &dev->r4300);
    }

    struct mem_handler dbg_handler = { &dev->r4300, RW(with_bp_checks) };
#undef A
#undef R
#undef W
#undef RW

    init_memory(&dev->mem, mappings, ARRAY_SIZE(mappings), base, &dbg_handler);

    init_rdram(&dev->rdram, mem_base_u32(base, MM_RDRAM_DRAM), dram_size, &dev->r4300);

    init_r4300(&dev->r4300, &dev->mem, &dev->mi, &dev->rdram, interrupt_handlers,
            emumode, count_per_op, count_per_op_denom_pot, no_compiled_jump, randomize_interrupt, start_address);
    init_rdp(&dev->dp, &dev->sp, &dev->mi, &dev->mem, &dev->rdram, &dev->r4300);
    init_rsp(&dev->sp, mem_base_u32(base, MM_RSP_MEM), &dev->mi, &dev->dp, &dev->ri);
    init_ai(&dev->ai, &dev->mi, &dev->ri, &dev->vi, aout, iaout, dma_modifier);
    init_mi(&dev->mi, &dev->r4300);
    init_pi(&dev->pi,
            get_pi_dma_handler,
            &dev->cart, &dev->dd,
            &dev->mi, &dev->ri, &dev->dp);
    init_ri(&dev->ri, &dev->rdram);
    init_si(&dev->si, si_dma_duration, &dev->mi, &dev->pif, &dev->ri);
    init_vi(&dev->vi, vi_clock, expected_refresh_rate, &dev->mi, &dev->dp);

    /*
     * use CART unless DD is plugged and the plugged CART is not a combo media (cart+disk),
     * or rom_size is 0 meaning there's no CART loaded
     */
    uint8_t media = rom_size == 0 ? 0 : *((uint8_t*)mem_base_u32(base, MM_CART_ROM) + (0x3b ^ S8));
    uint32_t rom_base = (rom_size == 0 || (dd_rom_size > 0 && media != 'C'))
        ? MM_DD_ROM
        : MM_CART_ROM;

    init_pif(&dev->pif,
        (uint8_t*)mem_base_u32(base, MM_PIF_MEM),
        jbds, ijbds,
        (uint8_t*)mem_base_u32(base, rom_base) + 0x40,
        &dev->r4300,
        &dev->si);

    init_cart(&dev->cart,
            af_rtc_clock, iaf_rtc_clock,
            (uint8_t*)mem_base_u32(base, MM_CART_ROM), rom_size,
            &dev->r4300,
            &dev->pi,
            eeprom_type, eeprom_storage, ieeprom_storage,
            flashram_type, flashram_storage, iflashram_storage,
            (const uint8_t*)dev->rdram.dram,
            sram_storage, isram_storage);

    setup_retroarch_memory_map(mappings, ARRAY_SIZE(mappings), dev);
}

void poweron_device(struct device* dev)
{
    size_t i;

    poweron_rdram(&dev->rdram);
    poweron_r4300(&dev->r4300);
    poweron_rdp(&dev->dp);
    poweron_rsp(&dev->sp);
    poweron_ai(&dev->ai);
    poweron_mi(&dev->mi);
    poweron_pi(&dev->pi);
    poweron_ri(&dev->ri);
    poweron_si(&dev->si);
    poweron_vi(&dev->vi);

    poweron_pif(&dev->pif);

    poweron_cart(&dev->cart);

    poweron_is_viewer(&dev->is);

    /* poweron for controllers */
    for(i = 0; i < GAME_CONTROLLERS_COUNT; ++i) {
        struct pif_channel* channel = &dev->pif.channels[i];

        if ((channel->ijbd != NULL) && (channel->ijbd->poweron != NULL)) {
            channel->ijbd->poweron(channel->jbd);
        }
    }

    if (dev->dd.rom != NULL) {
        poweron_dd(&dev->dd);
    }
}

void run_device(struct device* dev)
{
    /* device execution is driven by the r4300 */
    run_r4300(&dev->r4300);
}

void stop_device(struct device* dev)
{
    /* set stop flag so that r4300 execution will be stopped at next interrupt */
    *r4300_stop(&dev->r4300) = 1;
}

void hard_reset_device(struct device* dev)
{
    /* set reset hard flag so reset_hard will be called at next interrupt */
    dev->r4300.reset_hard_job = 1;
}

void soft_reset_device(struct device* dev)
{
    /* schedule HW2 interrupt now and an NMI after 1/2 seconds */
    add_interrupt_event(&dev->r4300.cp0, HW2_INT, 0);
    add_interrupt_event(&dev->r4300.cp0, NMI_INT, 50000000);
}
