package com.stormn64.emulator.ui.library

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.ButtonDefaults
import androidx.compose.material.Icon
import androidx.compose.material.OutlinedButton
import androidx.compose.material.Surface
import androidx.compose.material.Text
import androidx.compose.material.TextButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.stormn64.emulator.R
import com.stormn64.emulator.data.RomRepository
import com.stormn64.emulator.model.RomEntry
import com.stormn64.emulator.ui.common.StormDialogImmersiveEffect
import com.stormn64.emulator.ui.common.WatermelonRowSeparator
import com.stormn64.emulator.ui.common.stormBottomSystemBarPadding
import com.stormn64.emulator.ui.common.stormHorizontalSafePadding
import com.stormn64.emulator.ui.common.stormTopSystemBarPadding
import com.stormn64.emulator.ui.theme.Manrope
import com.stormn64.emulator.ui.theme.SpaceGrotesk
import com.stormn64.emulator.ui.theme.WatermelonMono
import com.stormn64.emulator.ui.theme.watermelon
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun RomTechnicalInfoDialog(
    rom: RomEntry,
    onDismiss: () -> Unit,
) {
    val colors = watermelon
    val context = LocalContext.current
    val resources = LocalResources.current
    val hoursUnit = stringResource(R.string.unit_hours_short)
    val minutesUnit = stringResource(R.string.unit_minutes_short)

    val currentLocale = LocalLocale.current.platformLocale
    val dateFormat = remember(currentLocale) { SimpleDateFormat("dd.MM.yyyy HH:mm", currentLocale) }
    val lastPlayedStr = remember(rom.lastPlayedEpochMs) {
        if (rom.lastPlayedEpochMs > 0L) dateFormat.format(Date(rom.lastPlayedEpochMs))
        else resources.getString(R.string.rom_info_never_played)
    }
    val playTimeStr = remember(rom.totalPlaySeconds, hoursUnit, minutesUnit) {
        formatPlayTime(rom.totalPlaySeconds, hoursUnit, minutesUnit).ifBlank { "0$minutesUnit" }
    }
    val formattedSize = if (rom.romSize <= 0L) {
        "-"
    } else {
        val mb = rom.romSize / (1024.0 * 1024.0)
        if (mb >= 1.0) stringResource(R.string.unit_mb_bytes_fmt, mb, rom.romSize)
        else stringResource(R.string.unit_kb_bytes_fmt, rom.romSize / 1024.0, rom.romSize)
    }
    val crcHex = remember(rom.crc32) {
        if (rom.crc32 != 0L) rom.crc32.toString(16).uppercase(Locale.ROOT).padStart(8, '0') else "-"
    }
    val batteryLabel = stringResource(R.string.hw_battery)
    val ddLabel = stringResource(R.string.hw_64dd)
    val expLabel = stringResource(R.string.hw_expansion_pak)
    val rumbleLabel = stringResource(R.string.hw_rumble_pak)
    val hwSummary = remember(rom.hwFlags, batteryLabel, ddLabel, expLabel, rumbleLabel) {
        buildList {
            if (rom.hasBattery) add(batteryLabel)
            if (rom.has64Dd) add(ddLabel)
            if (rom.hasExpansionPak) add(expLabel)
            if (rom.hasRumblePak) add(rumbleLabel)
            if (rom.hasTransferPak) add("Transfer Pak")
        }.joinToString(", ").ifBlank { "-" }
    }
    val localizedReg = RomRepository.localizedRegion(rom.region)

    val copyToClipboard = {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val sb = StringBuilder()
        sb.appendLine("STORM N64 - ${resources.getString(R.string.rom_technical_info_title)}")
        sb.appendLine("========================================")
        sb.appendLine("${resources.getString(R.string.info_name)}: ${rom.cleanTitleBeforeYear}")
        if (rom.internalTitle.isNotBlank() && rom.internalTitle != rom.cleanTitleBeforeYear) {
            sb.appendLine("${resources.getString(R.string.info_rom_header)}: ${rom.internalTitle}")
        }
        sb.appendLine("${resources.getString(R.string.info_filename)}: ${rom.fileName}")
        sb.appendLine("${resources.getString(R.string.info_platform)}: ${rom.platformLabel}")
        sb.appendLine("${resources.getString(R.string.info_code)}: ${rom.gameCode.ifBlank { "-" }}")
        sb.appendLine("${resources.getString(R.string.info_region)}: $localizedReg")
        sb.appendLine("${resources.getString(R.string.info_size)}: $formattedSize")
        sb.appendLine("CRC32: $crcHex")
        sb.appendLine("MD5: ${rom.md5.ifBlank { "-" }}")
        sb.appendLine("${resources.getString(R.string.rom_info_play_time_label)}: $playTimeStr")
        sb.appendLine("${resources.getString(R.string.rom_info_last_played_label)}: $lastPlayedStr")
        sb.appendLine("URI: ${rom.uriString}")
        sb.appendLine("========================================")
        clipboard?.setPrimaryClip(ClipData.newPlainText(resources.getString(R.string.rom_tech_info_title), sb.toString()))
        Toast.makeText(context, resources.getString(R.string.rom_technical_info_copied), Toast.LENGTH_SHORT).show()
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        StormDialogImmersiveEffect()
        Surface(
            shape = RoundedCornerShape(17.dp),
            color = colors.surface,
            elevation = 22.dp,
            modifier = Modifier
                .stormTopSystemBarPadding()
                .stormHorizontalSafePadding()
                .stormBottomSystemBarPadding()
                .padding(16.dp)
                .widthIn(max = 400.dp)
                .fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .height(16.dp)
                            .clip(RoundedCornerShape(1.5.dp))
                            .background(colors.green),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.rom_technical_info_title),
                        color = colors.text,
                        fontFamily = SpaceGrotesk,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }

                Spacer(Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        HardwareBadgeCard(
                            label = stringResource(R.string.info_code),
                            value = rom.gameCode.ifBlank { "-" },
                            isAccent = true,
                        )
                        HardwareBadgeCard(
                            label = stringResource(R.string.info_size),
                            value = formattedSize.split(" (").first(),
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        HardwareBadgeCard(
                            label = stringResource(R.string.info_platform),
                            value = rom.platformLabel,
                        )
                        HardwareBadgeCard(
                            label = "CRC32",
                            value = crcHex,
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))
                WatermelonRowSeparator()
                Spacer(Modifier.height(10.dp))

                TechInfoRow(stringResource(R.string.info_name), rom.cleanTitleBeforeYear)
                if (rom.internalTitle.isNotBlank() && rom.internalTitle != rom.cleanTitleBeforeYear) {
                    TechInfoRow(stringResource(R.string.info_rom_header), rom.internalTitle)
                }
                TechInfoRow(stringResource(R.string.info_filename), rom.fileName)
                TechInfoRow(stringResource(R.string.info_region), localizedReg)
                if (hwSummary != "-") {
                    TechInfoRow(stringResource(R.string.rom_info_hardware_label), hwSummary)
                }
                TechInfoRow(stringResource(R.string.rom_info_play_time_label), playTimeStr)
                TechInfoRow(stringResource(R.string.rom_info_last_played_label), lastPlayedStr)
                if (rom.md5.isNotBlank()) {
                    TechInfoRow("MD5", rom.md5.uppercase(Locale.ROOT), isMono = true)
                }
                if (rom.isCloudSgw) {
                    TechInfoRow("SGW", "STORM GAMES WORLD (Cloud)")
                }
                TechInfoRow("URI", rom.uriString, isMono = true)

                Spacer(Modifier.height(14.dp))
                WatermelonRowSeparator()
                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedButton(
                        onClick = copyToClipboard,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            backgroundColor = colors.surface2,
                            contentColor = colors.text,
                        ),
                        border = BorderStroke(1.dp, colors.green.copy(alpha = 0.5f)),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ContentCopy,
                            contentDescription = null,
                            tint = colors.green,
                            modifier = Modifier.padding(end = 6.dp).size(16.dp),
                        )
                        Text(
                            text = stringResource(R.string.rom_technical_info_copy),
                            fontSize = 12.5.sp,
                            fontFamily = SpaceGrotesk,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.text,
                        )
                    }
                    TextButton(onClick = onDismiss) {
                        Text(
                            text = stringResource(R.string.ok),
                            color = colors.green,
                            fontFamily = SpaceGrotesk,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HardwareBadgeCard(
    label: String,
    value: String,
    @Suppress("UNUSED_PARAMETER") isAccent: Boolean = false,
) {
    val colors = watermelon
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(colors.surface2)
            .border(1.dp, colors.line, RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = label.uppercase(Locale.ROOT),
            color = colors.text3,
            fontFamily = WatermelonMono,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.6.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = value,
            color = colors.text,
            fontFamily = WatermelonMono,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun TechInfoRow(
    label: String,
    value: String,
    isMono: Boolean = false,
) {
    val colors = watermelon
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(1.dp),
    ) {
        Text(
            text = label,
            color = colors.text3,
            fontFamily = SpaceGrotesk,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = value,
            color = colors.text,
            fontFamily = if (isMono) WatermelonMono else Manrope,
            fontSize = if (isMono) 11.sp else 12.5.sp,
            lineHeight = 16.sp,
        )
    }
}
