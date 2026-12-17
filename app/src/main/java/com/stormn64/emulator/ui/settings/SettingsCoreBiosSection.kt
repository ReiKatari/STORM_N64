package com.stormn64.emulator.ui.settings

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormn64.emulator.R
import com.stormn64.emulator.data.N64BiosEntryStatus
import com.stormn64.emulator.data.N64Prefs
import com.stormn64.emulator.data.RetroAchievementsClient
import com.stormn64.emulator.model.N64CoreConfig
import com.stormn64.emulator.ui.common.StormDsPreferenceCard
import com.stormn64.emulator.ui.common.StormDsPreferenceCategory
import com.stormn64.emulator.ui.common.StormDsSeekBarPreferenceCard
import com.stormn64.emulator.ui.common.StormDsSwitchPreferenceCard
import com.stormn64.emulator.ui.common.stormTvFocusRing
import com.stormn64.emulator.ui.emulator.overlay.formatRewindSpeedLabel
import com.stormn64.emulator.ui.theme.SpaceGrotesk
import com.stormn64.emulator.ui.theme.WatermelonMono
import com.stormn64.emulator.ui.theme.watermelon
import ru.stormgames.n64.NativeCore
import java.io.File
import kotlin.math.roundToInt

@Composable
internal fun SettingsCoreBiosSection(
    cfg: N64CoreConfig,
    biosStatuses: List<N64BiosEntryStatus>,
    onUpdateConfig: ((N64CoreConfig) -> N64CoreConfig) -> Unit,
    onOpenChoice: (SettingsChoiceKind) -> Unit,
    onPickBios: (String) -> Unit,
    onResetBios: (String) -> Unit,
    onPickTransferPakRom: () -> Unit,
    onPickTransferPakSave: () -> Unit,
) {
    val compilerCaps = remember {
        Triple(
            NativeCore.CORE_BRAND_NAME,
            NativeCore.COMPILER_BRAND_NAME,
            N64Prefs.detectedPrimaryAbi,
        )
    }
    val cModeLabel = compilerModeLabel(cfg)

    StormDsPreferenceCategory(stringResource(R.string.pref_cat_core_compiler))
    StormDsPreferenceCard(
        title = "${compilerCaps.first} \u2022 ${compilerCaps.second}",
        summary = stringResource(R.string.storm_core_status_fmt, compilerCaps.third, N64Prefs.detectedTotalRamMb),
    )
    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.enable_storm_compiler),
        summary = stringResource(R.string.enable_storm_compiler_summary),
        checked = cfg.enableStormCompiler,
        onCheckedChange = { enabled ->
            onUpdateConfig { cur ->
                val nextMode = if (enabled) {
                    cur.stormCompilerMode.coerceIn(NativeCore.COMPILER_LOW_LATENCY, NativeCore.COMPILER_AUTO)
                } else {
                    NativeCore.COMPILER_ACCURACY
                }
                cur.copy(enableStormCompiler = enabled, stormCompilerMode = nextMode)
            }
        },
    )
    StormDsPreferenceCard(
        title = stringResource(R.string.storm_compiler_mode_title),
        summary = cModeLabel,
        enabled = cfg.enableStormCompiler,
        onClick = { onOpenChoice(SettingsChoiceKind.STORM_COMPILER_MODE) },
    )

    val activeOpt = N64Prefs.getEffectiveOptimizationProfile()
    val activeOptLabel = stringResource(
        when (activeOpt) {
            NativeCore.OPT_LITE -> R.string.opt_lite
            NativeCore.OPT_PERFORMANCE -> R.string.opt_performance
            NativeCore.OPT_HIGH_ACCURACY -> R.string.opt_accuracy
            else -> R.string.opt_balanced
        },
    )
    val recLabel = if (N64Prefs.isLowEndDevice) stringResource(R.string.opt_lite) else stringResource(R.string.opt_balanced)
    val deviceInfo = stringResource(R.string.opt_device_info_fmt, N64Prefs.detectedPrimaryAbi, N64Prefs.detectedTotalRamMb, recLabel)
    StormDsPreferenceCategory(stringResource(R.string.opt_profile_title))
    StormDsPreferenceCard(
        title = stringResource(R.string.opt_profile_title),
        summary = "$activeOptLabel \u2022 $deviceInfo",
        onClick = { onOpenChoice(SettingsChoiceKind.OPTIMIZATION_PROFILE) },
    )

    StormDsPreferenceCategory(stringResource(R.string.sys_cat_cpu))
    val raHardcoreLocked = RetroAchievementsClient.isLoggedIn() && RetroAchievementsClient.isHardcore()
    if (raHardcoreLocked) {
        StormDsPreferenceCard(
            title = stringResource(R.string.sys_overclock),
            summary = "${stringResource(R.string.set_overclock_hardcore)} - ${stringResource(R.string.ra_hardcore_blocked_overclock)}",
            enabled = false,
        )
    } else {
        StormDsSeekBarPreferenceCard(
            title = stringResource(R.string.sys_overclock),
            valueText = "${cfg.cpuOverclockPct}%",
            value = cfg.cpuOverclockPct.toFloat(),
            valueRange = 50f..400f,
            steps = 13,
            formatValue = { v -> "${((v / 25f).roundToInt() * 25).coerceIn(50, 400)}%" },
            onValueChangeFinished = { v ->
                val snapped = ((v / 25f).roundToInt() * 25).coerceIn(50, 400)
                onUpdateConfig { it.copy(cpuOverclockPct = snapped) }
            },
        )
    }

    StormDsPreferenceCard(
        title = stringResource(R.string.n64_cpu_core_title),
        summary = cpuCoreLabel(cfg.cpuCore),
        onClick = { onOpenChoice(SettingsChoiceKind.CPU_CORE) },
    )
    StormDsPreferenceCard(
        title = stringResource(R.string.n64_count_per_op),
        summary = if (cfg.countPerOp == 0) stringResource(R.string.auto) else "${cfg.countPerOp}",
        onClick = { onOpenChoice(SettingsChoiceKind.COUNT_PER_OP) },
    )
    StormDsPreferenceCard(
        title = stringResource(R.string.sys_frame_skip),
        summary = if (cfg.frameSkip == 0) stringResource(R.string.off_label) else "${cfg.frameSkip}",
        onClick = { onOpenChoice(SettingsChoiceKind.FRAME_SKIP) },
    )
    StormDsPreferenceCard(
        title = stringResource(R.string.sys_run_ahead),
        summary = if (cfg.runAheadFrames == 0) stringResource(R.string.off_label) else stringResource(R.string.unit_frames_short, cfg.runAheadFrames),
        onClick = { onOpenChoice(SettingsChoiceKind.RUN_AHEAD) },
    )
    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.sys_rewind),
        checked = cfg.rewindEnabled,
        onCheckedChange = { c -> onUpdateConfig { it.copy(rewindEnabled = c) } },
    )
    StormDsPreferenceCard(
        title = stringResource(R.string.rewind_speed_title),
        summary = formatRewindSpeedLabel(cfg.rewindSpeedMultiplier),
        onClick = { onOpenChoice(SettingsChoiceKind.REWIND_SPEED) },
    )
    val regionRes = when (cfg.regionMode) {
        NativeCore.REGION_NTSC -> R.string.nes_region_ntsc
        NativeCore.REGION_PAL -> R.string.nes_region_pal
        else -> R.string.auto
    }
    StormDsPreferenceCard(
        title = stringResource(R.string.nes_region_title),
        summary = stringResource(regionRes),
        onClick = { onOpenChoice(SettingsChoiceKind.REGION_OVERRIDE) },
    )

    StormDsPreferenceCategory(stringResource(R.string.n64_rdp_plugin_title))
    StormDsPreferenceCard(
        title = stringResource(R.string.n64_rdp_plugin_title),
        summary = rdpPluginLabel(cfg.rdpPlugin),
        onClick = { onOpenChoice(SettingsChoiceKind.RDP_PLUGIN) },
    )
    StormDsPreferenceCard(
        title = stringResource(R.string.n64_rsp_plugin_title),
        summary = rspPluginLabel(cfg.rspPlugin),
        onClick = { onOpenChoice(SettingsChoiceKind.RSP_PLUGIN) },
    )
    StormDsPreferenceCard(
        title = stringResource(R.string.n64_expansion_pak_mode),
        summary = stringResource(if (cfg.enableExpansionPak) R.string.n64_ram_8mb else R.string.n64_ram_4mb),
        onClick = { onOpenChoice(SettingsChoiceKind.EXPANSION_PAK_MODE) },
    )
    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.n64_fb_emulation),
        summary = stringResource(R.string.n64_fb_emulation_sub),
        checked = cfg.enableFbEmulation,
        onCheckedChange = { c -> onUpdateConfig { it.copy(enableFbEmulation = c) } },
    )
    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.n64_copy_color_rdram),
        summary = stringResource(R.string.n64_copy_color_rdram_sub),
        checked = cfg.copyColorToRdram != 0,
        enabled = cfg.enableFbEmulation,
        onCheckedChange = { c -> onUpdateConfig { it.copy(copyColorToRdram = if (c) 1 else 0) } },
    )
    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.n64_hw_lighting),
        summary = stringResource(R.string.n64_hw_lighting_sub),
        checked = cfg.enableHwLighting,
        onCheckedChange = { c -> onUpdateConfig { it.copy(enableHwLighting = c) } },
    )
    StormDsPreferenceCard(
        title = stringResource(R.string.n64_native_res_factor),
        summary = if (cfg.nativeResFactor <= 0) stringResource(R.string.auto) else "${cfg.nativeResFactor}x",
        onClick = { onOpenChoice(SettingsChoiceKind.NATIVE_RES_FACTOR) },
    )

    StormDsPreferenceCategory(stringResource(R.string.n64_pak_title))
    StormDsPreferenceCard(
        title = stringResource(R.string.n64_pak_port_fmt, 1),
        summary = pakModeLabel(cfg.pak1),
        onClick = { onOpenChoice(SettingsChoiceKind.PAK_PORT_1) },
    )
    StormDsPreferenceCard(
        title = stringResource(R.string.n64_pak_port_fmt, 2),
        summary = pakModeLabel(cfg.pak2),
        onClick = { onOpenChoice(SettingsChoiceKind.PAK_PORT_2) },
    )
    StormDsPreferenceCard(
        title = stringResource(R.string.n64_pak_port_fmt, 3),
        summary = pakModeLabel(cfg.pak3),
        onClick = { onOpenChoice(SettingsChoiceKind.PAK_PORT_3) },
    )
    StormDsPreferenceCard(
        title = stringResource(R.string.n64_pak_port_fmt, 4),
        summary = pakModeLabel(cfg.pak4),
        onClick = { onOpenChoice(SettingsChoiceKind.PAK_PORT_4) },
    )
    TransferPakCard(
        romPath = cfg.transferPakGbRomPath,
        savePath = cfg.transferPakGbSavePath,
        onPickRom = onPickTransferPakRom,
        onPickSave = onPickTransferPakSave,
        onClear = {
            onUpdateConfig {
                it.copy(transferPakGbRomPath = "", transferPakGbSavePath = "")
            }
        },
    )
    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.n64_dd_mouse_mode),
        summary = stringResource(R.string.n64_dd_mouse_mode_sub),
        checked = cfg.ddMouseEnabled,
        onCheckedChange = { c -> onUpdateConfig { it.copy(ddMouseEnabled = c) } },
    )

    StormDsPreferenceCategory(stringResource(R.string.bios_manager_title))
    biosStatuses.forEach { entry ->
        N64BiosStatusCard(
            status = entry,
            onImportCustom = { onPickBios(entry.key) },
            onResetBuiltIn = { onResetBios(entry.key) },
        )
    }
}

@Composable
private fun TransferPakCard(
    romPath: String,
    savePath: String,
    onPickRom: () -> Unit,
    onPickSave: () -> Unit,
    onClear: () -> Unit,
) {
    val colors = watermelon
    val hasFiles = romPath.isNotBlank() || savePath.isNotBlank()
    val romName = if (romPath.isNotBlank()) File(romPath).name else stringResource(R.string.bios_not_configured)
    val saveName = if (savePath.isNotBlank()) File(savePath).name else stringResource(R.string.bios_not_configured)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(colors.surface)
            .border(1.dp, colors.line, RoundedCornerShape(14.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(R.string.n64_pak_transfer),
            color = colors.text,
            fontFamily = SpaceGrotesk,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = "${stringResource(R.string.n64_tpak_gb_rom)}: $romName",
            color = if (romPath.isNotBlank()) colors.green else colors.text2,
            fontFamily = WatermelonMono,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = "${stringResource(R.string.n64_tpak_gb_save)}: $saveName",
            color = if (savePath.isNotBlank()) colors.green else colors.text2,
            fontFamily = WatermelonMono,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val pickRomSrc = remember { MutableInteractionSource() }
            val pickSaveSrc = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.greenDim)
                    .border(1.dp, colors.green.copy(alpha = 0.65f), RoundedCornerShape(10.dp))
                    .stormTvFocusRing(pickRomSrc, shape = RoundedCornerShape(10.dp))
                    .clickable(interactionSource = pickRomSrc, indication = LocalIndication.current, onClick = onPickRom)
                    .padding(horizontal = 8.dp, vertical = 9.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.n64_tpak_pick_rom),
                    color = colors.green,
                    fontFamily = SpaceGrotesk,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.greenDim)
                    .border(1.dp, colors.green.copy(alpha = 0.65f), RoundedCornerShape(10.dp))
                    .stormTvFocusRing(pickSaveSrc, shape = RoundedCornerShape(10.dp))
                    .clickable(interactionSource = pickSaveSrc, indication = LocalIndication.current, onClick = onPickSave)
                    .padding(horizontal = 8.dp, vertical = 9.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.n64_tpak_pick_save),
                    color = colors.green,
                    fontFamily = SpaceGrotesk,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (hasFiles) {
            val clearSrc = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.red.copy(alpha = 0.14f))
                    .border(1.dp, colors.red.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                    .stormTvFocusRing(clearSrc, shape = RoundedCornerShape(10.dp))
                    .clickable(interactionSource = clearSrc, indication = LocalIndication.current, onClick = onClear)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.n64_tpak_clear),
                    color = colors.red,
                    fontFamily = SpaceGrotesk,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun N64BiosStatusCard(
    status: N64BiosEntryStatus,
    onImportCustom: () -> Unit,
    onResetBuiltIn: () -> Unit,
) {
    val colors = watermelon
    val source = status.source
    val isUserOverride = source == "USER_OVERRIDE"
    val isMissing = source == "MISSING"
    val isVerified = status.isVerified

    val statusText = when {
        isMissing -> stringResource(R.string.bios_not_configured)
        isUserOverride -> stringResource(R.string.bios_status_user_override)
        isVerified -> stringResource(R.string.bios_status_builtin_verified)
        else -> stringResource(R.string.bios_status_checksum_mismatch)
    }
    val statusAccent = when {
        isMissing -> colors.red
        isVerified -> colors.green
        else -> Color(0xFFF59E0B)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(colors.surface)
            .border(1.dp, colors.line, RoundedCornerShape(14.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(
                    text = status.fileName,
                    color = colors.text,
                    fontFamily = SpaceGrotesk,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (status.requiredFor.isNotBlank()) {
                    Text(
                        text = status.requiredFor,
                        color = colors.text2,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(statusAccent.copy(alpha = 0.16f))
                    .border(1.dp, statusAccent.copy(alpha = 0.50f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            ) {
                Text(
                    text = statusText,
                    color = statusAccent,
                    fontFamily = SpaceGrotesk,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        if (!isMissing) {
            val details = buildString {
                appendLine("$source | ${status.sizeBytes} B | CRC32: ${status.crc32Hex}")
                if (status.sha256Hex.isNotBlank()) {
                    append("SHA-256: ${status.sha256Hex}")
                }
            }.trimEnd()
            Text(
                text = details,
                color = colors.text2,
                fontFamily = WatermelonMono,
                fontSize = 10.5.sp,
                lineHeight = 15.sp,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val importSrc = remember { MutableInteractionSource() }
            val resetSrc = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.greenDim)
                    .border(1.dp, colors.green.copy(alpha = 0.65f), RoundedCornerShape(10.dp))
                    .stormTvFocusRing(importSrc, shape = RoundedCornerShape(10.dp))
                    .clickable(interactionSource = importSrc, indication = LocalIndication.current, onClick = onImportCustom)
                    .padding(horizontal = 10.dp, vertical = 9.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.bios_import_custom),
                    color = colors.green,
                    fontFamily = SpaceGrotesk,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (isUserOverride) colors.red.copy(alpha = 0.14f) else colors.surface2)
                    .border(
                        1.dp,
                        if (isUserOverride) colors.red.copy(alpha = 0.55f) else colors.line,
                        RoundedCornerShape(10.dp),
                    )
                    .let { m ->
                        if (isUserOverride) {
                            m.stormTvFocusRing(resetSrc, shape = RoundedCornerShape(10.dp))
                                .clickable(interactionSource = resetSrc, indication = LocalIndication.current, onClick = onResetBuiltIn)
                        } else {
                            m
                        }
                    }
                    .padding(horizontal = 10.dp, vertical = 9.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.bios_reset_builtin),
                    color = if (isUserOverride) colors.red else colors.text3,
                    fontFamily = SpaceGrotesk,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
