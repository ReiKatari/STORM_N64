package com.stormn64.emulator.ui.romdetails

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormn64.emulator.R
import com.stormn64.emulator.model.ConsoleSystem
import com.stormn64.emulator.model.RomEntry
import com.stormn64.emulator.ui.theme.Manrope
import com.stormn64.emulator.ui.theme.SpaceGrotesk
import com.stormn64.emulator.ui.theme.WatermelonMono
import com.stormn64.emulator.ui.theme.watermelon
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun RomTechPassportCard(
    rom: RomEntry,
    hasSaveFile: Boolean,
    onOpenCover: () -> Unit,
) {
    val colors = watermelon
    val context = LocalContext.current
    val resources = LocalResources.current
    var expanded by rememberSaveable { mutableStateOf(true) }
    val dateFormat = remember { SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()) }
    val lastPlayed = remember(rom.lastPlayedEpochMs) {
        if (rom.lastPlayedEpochMs > 0L) dateFormat.format(Date(rom.lastPlayedEpochMs))
        else resources.getString(R.string.rom_info_never_played)
    }

    val formattedSize = if (rom.romSize <= 0L) {
        "-"
    } else {
        val mb = rom.romSize / (1024.0 * 1024.0)
        if (mb >= 1.0) stringResource(R.string.unit_mb_fmt, mb)
        else stringResource(R.string.unit_kb_fmt, rom.romSize / 1024.0)
    }
    val crcHex = remember(rom.crc32) {
        if (rom.crc32 != 0L) rom.crc32.toString(16).uppercase(Locale.ROOT).padStart(8, '0') else "-"
    }
    val hwSummary = remember(rom.hwFlags) {
        buildList {
            if (rom.hasBattery) add("SRAM")
            if (rom.has64Dd) add("64DD")
            if (rom.hasRumblePak) add("Rumble")
            if (rom.hasExpansionPak) add("Exp Pak")
            if (rom.hasTransferPak) add("Transfer Pak")
            if (rom.hasIque) add("iQue")
            if (rom.hasAleck64) add("Aleck 64")
            if (rom.hasPalTiming) add("PAL")
        }.joinToString(", ")
    }
    val platformFullSpec = remember(rom.platform) {
        ConsoleSystem.fromPlatform(rom.platform).fullName
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.surface)
            .border(1.dp, colors.line, RoundedCornerShape(16.dp))
            .padding(14.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(14.dp)
                    .clip(RoundedCornerShape(1.5.dp))
                    .background(colors.green),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.v870_rom_header_passport),
                color = colors.text2,
                fontFamily = SpaceGrotesk,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.6.sp,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = if (expanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                contentDescription = null,
                tint = colors.text3,
                modifier = Modifier.size(18.dp),
            )
        }

        AnimatedVisibility(visible = expanded) {
            Column(modifier = Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    RomInfoChip(stringResource(R.string.v870_rom_header_platform), platformFullSpec, Modifier.weight(1f))
                    RomInfoChip(stringResource(R.string.v870_rom_header_format), rom.fileExtension, Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    RomInfoChip(
                        stringResource(R.string.rom_info_game_code_label),
                        rom.gameCode.ifBlank { "-" },
                        Modifier.weight(1f),
                        accentValue = rom.gameCode.isNotBlank(),
                    )
                    RomInfoChip(
                        stringResource(R.string.v870_rom_header_sav_status),
                        stringResource(if (hasSaveFile) R.string.v870_rom_header_sav_found else R.string.v870_rom_header_sav_none),
                        Modifier.weight(1f),
                        accentValue = hasSaveFile,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    RomInfoChip(stringResource(R.string.info_size), formattedSize, Modifier.weight(1f))
                    RomInfoChip("CRC32", crcHex, Modifier.weight(1f))
                }

                PassportTextRow(stringResource(R.string.rom_info_last_played_label), lastPlayed)
                PassportTextRow(stringResource(R.string.info_filename), rom.fileName)
                if (hwSummary.isNotBlank()) {
                    PassportTextRow(stringResource(R.string.rom_info_hardware_label), hwSummary)
                }
                if (rom.pairedCartUri.isNotBlank()) {
                    PassportTextRow(stringResource(R.string.n64_dd_pair_cart), rom.pairedCartUri.substringAfterLast('/'))
                }
                if (rom.md5.isNotBlank()) {
                    PassportTextRow("MD5", rom.md5.uppercase(Locale.ROOT), mono = true)
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                ) {
                    if (rom.gameCode.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.surface2)
                                .border(1.dp, colors.line, RoundedCornerShape(10.dp))
                                .clickable {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    cm?.setPrimaryClip(ClipData.newPlainText("GameCode", rom.gameCode))
                                    Toast.makeText(
                                        context,
                                        resources.getString(R.string.v870_rom_header_gamecode_copied, rom.gameCode),
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                }
                                .padding(horizontal = 10.dp, vertical = 9.dp),
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = null, tint = colors.green, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.v870_rom_header_copy_gamecode),
                                color = colors.text,
                                fontFamily = SpaceGrotesk,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.surface2)
                            .border(1.dp, colors.line, RoundedCornerShape(10.dp))
                            .clickable(onClick = onOpenCover)
                            .padding(horizontal = 10.dp, vertical = 9.dp),
                    ) {
                        Icon(Icons.Filled.Image, contentDescription = null, tint = colors.green, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.v870_rom_header_view_cover),
                            color = colors.text,
                            fontFamily = SpaceGrotesk,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RomInfoChip(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    accentValue: Boolean = false,
) {
    val colors = watermelon
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (accentValue) colors.green.copy(alpha = 0.10f) else colors.surface2)
            .border(1.dp, if (accentValue) colors.green.copy(alpha = 0.45f) else colors.line, RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = label.uppercase(Locale.ROOT),
            color = colors.text3,
            fontFamily = SpaceGrotesk,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = value,
            color = if (accentValue) colors.green else colors.text,
            fontFamily = WatermelonMono,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun PassportTextRow(
    label: String,
    value: String,
    mono: Boolean = false,
) {
    val colors = watermelon
    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Text(
            text = label,
            color = colors.text3,
            fontFamily = SpaceGrotesk,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = value,
            color = colors.text2,
            fontFamily = if (mono) WatermelonMono else Manrope,
            fontSize = if (mono) 10.5.sp else 12.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
