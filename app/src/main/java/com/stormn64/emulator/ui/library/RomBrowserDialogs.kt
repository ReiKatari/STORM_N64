package com.stormn64.emulator.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Icon
import androidx.compose.material.Surface
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SystemUpdateAlt
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.stormn64.emulator.R
import com.stormn64.emulator.data.N64Prefs
import com.stormn64.emulator.data.RomRepository
import com.stormn64.emulator.model.RomEntry
import com.stormn64.emulator.sgw.SgwUpdateCandidate
import com.stormn64.emulator.ui.common.StormDialogImmersiveEffect
import com.stormn64.emulator.ui.common.WatermelonRowSeparator
import com.stormn64.emulator.ui.common.stormBottomSystemBarPadding
import com.stormn64.emulator.ui.common.stormHorizontalSafePadding
import com.stormn64.emulator.ui.common.stormTopSystemBarPadding
import com.stormn64.emulator.ui.common.stormTvFocusRing
import com.stormn64.emulator.ui.theme.Manrope
import com.stormn64.emulator.ui.theme.SpaceGrotesk
import com.stormn64.emulator.ui.theme.WatermelonColors
import com.stormn64.emulator.ui.theme.WatermelonMono
import com.stormn64.emulator.ui.theme.watermelon
import java.io.File
import java.util.Locale

@Composable
internal fun RomContextDialog(
    rom: RomEntry,
    boxArtPath: String?,
    hasCustomCover: Boolean,
    gameUpdate: SgwUpdateCandidate? = null,
    onDismiss: () -> Unit,
    onLaunch: () -> Unit,
    onUpdateFromSgw: () -> Unit = {},
    onToggleFavorite: () -> Unit,
    onOpenDetails: () -> Unit,
    onSendSaveFile: () -> Unit,
    onImportSaveFile: () -> Unit,
    onPickCustomCover: () -> Unit,
    onClearCustomCover: () -> Unit,
    onViewCover: () -> Unit,
    onShowInfo: () -> Unit,
    onDeleteGame: () -> Unit = {},
) {
    val colors = watermelon
    val context = LocalContext.current
    val cfg = N64Prefs.coreConfigState.value
    val title = rom.formattedTitle(cfg.romDisplayNameMode == 1)
    val hoursUnit = stringResource(R.string.unit_hours_short)
    val minutesUnit = stringResource(R.string.unit_minutes_short)
    val pt = formatPlayTime(rom.totalPlaySeconds, hoursUnit, minutesUnit)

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
                .widthIn(max = 345.dp)
                .fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 8.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 10.dp),
                ) {
                    val coverThumbSrc = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(colors.surface2)
                            .stormTvFocusRing(coverThumbSrc, RoundedCornerShape(9.dp))
                            .clickable(interactionSource = coverThumbSrc, indication = null, onClick = onViewCover),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (!boxArtPath.isNullOrBlank()) {
                            AsyncImage(
                                model = ImageRequest.Builder(context).data(File(boxArtPath)).build(),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.SportsEsports,
                                contentDescription = null,
                                tint = colors.green,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                    Spacer(Modifier.width(11.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            color = colors.text,
                            fontFamily = SpaceGrotesk,
                            fontSize = 15.sp,
                            lineHeight = 18.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val metaLine = listOfNotNull(
                            rom.platformLabel,
                            rom.region.takeIf { it.isNotBlank() }?.let { RomRepository.localizedRegion(it) },
                            pt.takeIf { it.isNotBlank() },
                        ).joinToString(" · ")
                        Text(
                            text = metaLine,
                            color = colors.text3,
                            fontFamily = WatermelonMono,
                            fontSize = 9.5.sp,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                }

                WatermelonRowSeparator()
                Spacer(Modifier.height(6.dp))

                ContextMenuGroup(title = stringResource(R.string.v870_ctx_group_launch)) {
                    ContextMenuItem(
                        icon = Icons.Filled.PlayArrow,
                        iconTint = colors.red,
                        label = stringResource(R.string.play),
                        subtitle = stringResource(R.string.v870_ctx_sub_launch),
                        onClick = onLaunch,
                    )
                    if (!rom.isCloudSgw && gameUpdate != null) {
                        ContextMenuItem(
                            icon = Icons.Filled.SystemUpdateAlt,
                            iconTint = colors.green,
                            label = stringResource(R.string.ctx_update_sgw),
                            subtitle = stringResource(R.string.sgw_reason_new_version),
                            onClick = onUpdateFromSgw,
                        )
                    }
                    ContextMenuItem(
                        icon = if (rom.isFavorite) Icons.Filled.Star else Icons.Outlined.StarOutline,
                        iconTint = if (rom.isFavorite) WatermelonColors.favoriteStar else colors.text2,
                        label = stringResource(if (rom.isFavorite) R.string.rom_action_unfavorite else R.string.rom_action_favorite),
                        subtitle = stringResource(R.string.v870_ctx_sub_pin),
                        onClick = onToggleFavorite,
                    )
                    ContextMenuItem(
                        icon = Icons.Filled.Info,
                        iconTint = colors.green,
                        label = stringResource(R.string.rom_action_details),
                        subtitle = stringResource(R.string.v870_ctx_sub_config),
                        onClick = onOpenDetails,
                    )
                }

                Spacer(Modifier.height(4.dp))

                ContextMenuGroup(title = stringResource(R.string.v870_ctx_group_data)) {
                    ContextMenuItem(
                        icon = Icons.Filled.Share,
                        iconTint = colors.text2,
                        label = stringResource(R.string.rom_action_send_save_file),
                        subtitle = stringResource(R.string.v870_ctx_sub_backup_sav),
                        onClick = onSendSaveFile,
                    )
                    ContextMenuItem(
                        icon = Icons.Filled.Download,
                        iconTint = colors.text2,
                        label = stringResource(R.string.rom_action_import_save_file),
                        subtitle = stringResource(R.string.v870_ctx_sub_restore_sav),
                        onClick = onImportSaveFile,
                    )
                    if (!rom.isCloudSgw) {
                        ContextMenuItem(
                            icon = Icons.Filled.Image,
                            iconTint = colors.text2,
                            label = stringResource(R.string.custom_cover_pick),
                            subtitle = stringResource(R.string.v870_ctx_sub_set_cover),
                            onClick = onPickCustomCover,
                        )
                        if (hasCustomCover) {
                            ContextMenuItem(
                                icon = Icons.Filled.Delete,
                                iconTint = colors.red,
                                label = stringResource(R.string.custom_cover_reset),
                                subtitle = stringResource(R.string.v870_ctx_sub_reset_cover),
                                onClick = onClearCustomCover,
                            )
                        }
                        ContextMenuItem(
                            icon = Icons.Filled.Delete,
                            iconTint = colors.red,
                            label = stringResource(R.string.ctx_delete_game),
                            subtitle = stringResource(R.string.ctx_delete_game_sub),
                            onClick = onDeleteGame,
                        )
                    }
                }

                Spacer(Modifier.height(4.dp))

                ContextMenuGroup(title = stringResource(R.string.v870_ctx_group_tech)) {
                    ContextMenuItem(
                        icon = Icons.Filled.Info,
                        iconTint = colors.green,
                        label = stringResource(R.string.rom_technical_info_title),
                        subtitle = stringResource(R.string.v870_ctx_sub_tech),
                        onClick = onShowInfo,
                    )
                }
            }
        }
    }
}

@Composable
private fun ContextMenuGroup(
    title: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = watermelon
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 3.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(colors.surface2.copy(alpha = 0.5f))
            .border(1.dp, colors.line, RoundedCornerShape(12.dp))
            .padding(vertical = 4.dp),
    ) {
        Text(
            text = title.uppercase(Locale.ROOT),
            color = colors.text3,
            fontFamily = SpaceGrotesk,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.6.sp,
            modifier = Modifier.padding(start = 12.dp, top = 4.dp, bottom = 2.dp),
        )
        content()
    }
}

@Composable
private fun ContextMenuItem(
    icon: ImageVector,
    iconTint: Color,
    label: String,
    subtitle: String?,
    onClick: () -> Unit,
) {
    val colors = watermelon
    val itemSrc = remember { MutableInteractionSource() }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .stormTvFocusRing(itemSrc, RoundedCornerShape(10.dp), focusScale = 1.01f)
            .clickable(interactionSource = itemSrc, indication = null, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(colors.surface2),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                color = colors.text,
                fontFamily = SpaceGrotesk,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    color = colors.text3,
                    fontFamily = Manrope,
                    fontSize = 10.5.sp,
                    lineHeight = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
