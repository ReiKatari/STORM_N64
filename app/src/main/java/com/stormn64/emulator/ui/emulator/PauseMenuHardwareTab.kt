package com.stormn64.emulator.ui.emulator

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Cached
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Eject
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Tune
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormn64.emulator.R
import com.stormn64.emulator.data.N64Prefs
import com.stormn64.emulator.model.ConsoleSystem
import com.stormn64.emulator.ui.common.StormDsDialogScaffold
import com.stormn64.emulator.ui.common.StormRequestInitialFocus
import com.stormn64.emulator.ui.common.WatermelonSwitch
import com.stormn64.emulator.ui.common.stormTvFocusRing
import com.stormn64.emulator.ui.theme.SpaceGrotesk
import com.stormn64.emulator.ui.theme.WatermelonMono
import com.stormn64.emulator.ui.theme.watermelon
import ru.stormgames.n64.NativeCore

@Composable
internal fun SensorsDialog(
    system: ConsoleSystem,
    nativeHandle: Long = 0L,
    onDdFlipSide: (() -> Unit)? = null,
    onDdEjectInsert: (() -> Unit)? = null,
    onPickDdDisk: (() -> Unit)? = null,
    onPickTransferPakRom: (() -> Unit)? = null,
    onPickTransferPakSave: (() -> Unit)? = null,
    onInsertCoin: (() -> Unit)? = null,
    onAleckTest: (() -> Unit)? = null,
    onAleckService: (() -> Unit)? = null,
    onIqueHome: (() -> Unit)? = null,
    onConfigApplied: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = watermelon
    val cfg = N64Prefs.coreConfigState.value
    val pakModes = listOf(
        NativeCore.PAK_NONE to stringResource(R.string.n64_pak_none),
        NativeCore.PAK_MEMPAK to stringResource(R.string.n64_pak_mempak),
        NativeCore.PAK_RUMBLE to stringResource(R.string.n64_pak_rumble),
        NativeCore.PAK_TRANSFER to stringResource(R.string.n64_pak_transfer),
    )
    val firstFocus = remember { FocusRequester() }
    StormRequestInitialFocus(firstFocus, system)

    StormDsDialogScaffold(
        onDismiss = onDismiss,
        title = stringResource(R.string.pause_sensors),
        subtitle = system.label,
        icon = Icons.Filled.Sensors,
        maxWidth = 540.dp,
    ) {
        Column(
            modifier = Modifier.weight(1f, fill = false).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 1. N64 8 MB Expansion Pak
            HardwareToggleRow(
                title = stringResource(R.string.n64_expansion_pak),
                subtitle = stringResource(R.string.n64_expansion_pak_sub),
                checked = cfg.enableExpansionPak,
                focusRequester = firstFocus,
            ) { c ->
                N64Prefs.updateCoreConfig { it.copy(enableExpansionPak = c) }
                onConfigApplied()
            }

            // 2. Controller Pak Ports 1-4
            val portPaks = listOf(cfg.pak1, cfg.pak2, cfg.pak3, cfg.pak4)
            portPaks.forEachIndexed { portIdx, activeMode ->
                Text(
                    text = stringResource(R.string.n64_pak_port_fmt, portIdx + 1),
                    color = colors.text2,
                    fontFamily = WatermelonMono,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    pakModes.forEach { (mode, label) ->
                        val sel = activeMode == mode
                        val pakSrc = remember(portIdx, mode) { MutableInteractionSource() }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(9.dp))
                                .background(if (sel) colors.greenDim else colors.surface2)
                                .border(1.dp, if (sel) colors.green else colors.line, RoundedCornerShape(9.dp))
                                .stormTvFocusRing(pakSrc, shape = RoundedCornerShape(9.dp))
                                .clickable(interactionSource = pakSrc, indication = LocalIndication.current) {
                                    N64Prefs.updateCoreConfig { cur ->
                                        when (portIdx) {
                                            0 -> cur.copy(pak1 = mode)
                                            1 -> cur.copy(pak2 = mode)
                                            2 -> cur.copy(pak3 = mode)
                                            else -> cur.copy(pak4 = mode)
                                        }
                                    }
                                    onConfigApplied()
                                }
                                .padding(horizontal = 6.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(label, color = if (sel) colors.green else colors.text, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }

            // 3. Transfer Pak ROM & Save Pickers
            if (portPaks.any { it == NativeCore.PAK_TRANSFER } || cfg.transferPakGbRomPath.isNotBlank()) {
                HardwareFilePickerRow(
                    title = stringResource(R.string.n64_tpak_gb_rom),
                    path = cfg.transferPakGbRomPath,
                    emptyLabel = stringResource(R.string.n64_tpak_pick_rom),
                    onPick = { onPickTransferPakRom?.invoke() },
                    onClear = {
                        N64Prefs.updateCoreConfig { it.copy(transferPakGbRomPath = "", transferPakGbSavePath = "") }
                        onConfigApplied()
                    },
                )
                HardwareFilePickerRow(
                    title = stringResource(R.string.n64_tpak_gb_save),
                    path = cfg.transferPakGbSavePath,
                    emptyLabel = stringResource(R.string.n64_tpak_pick_save),
                    onPick = { onPickTransferPakSave?.invoke() },
                    onClear = {
                        N64Prefs.updateCoreConfig { it.copy(transferPakGbSavePath = "") }
                        onConfigApplied()
                    },
                )
            }

            // 4. Nintendo 64DD Hardware Controls
            if (system == ConsoleSystem.N64DD) {
                val ddStatus = remember(nativeHandle, cfg.ddDiskPath) {
                    if (nativeHandle != 0L) runCatching { NativeCore.nativeDdGetStatus(nativeHandle) }.getOrNull() else null
                }
                if (ddStatus != null && ddStatus.size >= 4) {
                    val sideChar = if (ddStatus[1] == 0) "A" else "B"
                    val stateLabel = if (ddStatus[3] != 0) "Disk ${ddStatus[0] + 1}/${ddStatus[2].coerceAtLeast(1)} Side $sideChar" else "Ejected"
                    Text("64DD: $stateLabel", color = colors.green, fontFamily = WatermelonMono, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    if (onDdFlipSide != null) {
                        HardwareActionButton(stringResource(R.string.action_dd_flip), Icons.Filled.Cached, colors.green, true, Modifier.weight(1f)) {
                            onDdFlipSide()
                            onDismiss()
                        }
                    }
                    if (onDdEjectInsert != null) {
                        HardwareActionButton(stringResource(R.string.action_dd_eject), Icons.Filled.Eject, colors.text, false, Modifier.weight(1f)) {
                            onDdEjectInsert()
                            onDismiss()
                        }
                    }
                }
                if (onPickDdDisk != null) {
                    HardwareFilePickerRow(
                        title = stringResource(R.string.hw_64dd),
                        path = cfg.ddDiskPath,
                        emptyLabel = ".ndd / .d64",
                        onPick = { onPickDdDisk() },
                        onClear = {
                            N64Prefs.updateCoreConfig { it.copy(ddDiskPath = "") }
                            onConfigApplied()
                        },
                    )
                }
                HardwareToggleRow(
                    title = stringResource(R.string.n64_dd_mouse_mode),
                    subtitle = stringResource(R.string.n64_dd_mouse_mode_sub),
                    checked = cfg.ddMouseEnabled,
                ) { c ->
                    N64Prefs.updateCoreConfig { it.copy(ddMouseEnabled = c) }
                    onConfigApplied()
                }
            }

            // 5. Seta Aleck 64 Arcade Switches
            if (system == ConsoleSystem.ALECK64) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    if (onInsertCoin != null) {
                        HardwareActionButton(stringResource(R.string.action_coin), Icons.Filled.MonetizationOn, colors.green, true, Modifier.weight(1f)) {
                            onInsertCoin()
                            onDismiss()
                        }
                    }
                    if (onAleckTest != null) {
                        HardwareActionButton(stringResource(R.string.action_aleck_test), Icons.Filled.Build, colors.text, false, Modifier.weight(1f)) {
                            onAleckTest()
                            onDismiss()
                        }
                    }
                }
                if (onAleckService != null) {
                    HardwareActionButton(stringResource(R.string.action_aleck_service), Icons.Filled.Tune, colors.text, false, Modifier.fillMaxWidth()) {
                        onAleckService()
                        onDismiss()
                    }
                }
            }

            // 6. Nintendo iQue Player Home
            if (system == ConsoleSystem.IQUE && onIqueHome != null) {
                HardwareActionButton(stringResource(R.string.action_ique_home), Icons.Filled.Home, colors.green, true, Modifier.fillMaxWidth()) {
                    onIqueHome()
                    onDismiss()
                }
            }
        }
    }
}

@Composable
private fun HardwareToggleRow(
    title: String,
    checked: Boolean,
    subtitle: String? = null,
    focusRequester: FocusRequester? = null,
    onCheckedChange: (Boolean) -> Unit,
) {
    val colors = watermelon
    val src = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(colors.surface2)
            .let { if (focusRequester != null) it.focusRequester(focusRequester) else it }
            .stormTvFocusRing(src, shape = RoundedCornerShape(10.dp))
            .clickable(interactionSource = src, indication = LocalIndication.current) { onCheckedChange(!checked) }
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, color = colors.text, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
            if (subtitle != null) Text(subtitle, color = colors.text2, fontSize = 10.sp)
        }
        WatermelonSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun HardwareFilePickerRow(
    title: String,
    path: String,
    emptyLabel: String,
    onPick: () -> Unit,
    onClear: () -> Unit,
) {
    val colors = watermelon
    val display = remember(path) { path.substringAfterLast('/').substringAfterLast('\\').ifBlank { emptyLabel } }
    val rowSrc = remember { MutableInteractionSource() }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(11.dp))
            .background(colors.surface2)
            .border(1.dp, if (path.isNotBlank()) colors.green else colors.line, RoundedCornerShape(11.dp))
            .stormTvFocusRing(rowSrc, shape = RoundedCornerShape(11.dp))
            .clickable(interactionSource = rowSrc, indication = LocalIndication.current, onClick = onPick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Icon(Icons.Filled.FolderOpen, contentDescription = null, tint = colors.green, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(9.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = colors.text2, fontFamily = WatermelonMono, fontSize = 10.sp)
            Text(display, color = colors.text, fontFamily = SpaceGrotesk, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (path.isNotBlank()) {
            val clearSrc = remember { MutableInteractionSource() }
            Icon(
                Icons.Filled.Close,
                contentDescription = null,
                tint = colors.red,
                modifier = Modifier
                    .size(20.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .stormTvFocusRing(clearSrc, shape = RoundedCornerShape(6.dp))
                    .clickable(interactionSource = clearSrc, indication = LocalIndication.current, onClick = onClear),
            )
        }
    }
}

@Composable
private fun HardwareActionButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    highlighted: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val colors = watermelon
    val btnSrc = remember { MutableInteractionSource() }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (highlighted) colors.greenDim else colors.surface2)
            .border(1.dp, if (highlighted) colors.greenLine else colors.line, RoundedCornerShape(10.dp))
            .stormTvFocusRing(btnSrc, shape = RoundedCornerShape(10.dp))
            .clickable(interactionSource = btnSrc, indication = LocalIndication.current, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, color = tint, fontWeight = FontWeight.Bold, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
