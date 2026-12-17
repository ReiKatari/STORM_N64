package com.stormn64.emulator.ui.emulator

import com.stormn64.emulator.netplay.UnifiedNetplay4ModeSection
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Icon
import androidx.compose.material.Surface
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.stormn64.emulator.R
import com.stormn64.emulator.data.N64Prefs
import com.stormn64.emulator.ui.common.StormBottomBackBar
import com.stormn64.emulator.ui.common.StormDialogImmersiveEffect
import com.stormn64.emulator.ui.common.StormDsDialogScaffold
import com.stormn64.emulator.ui.common.StormDsSwitch
import com.stormn64.emulator.ui.common.stormHorizontalSafePadding
import com.stormn64.emulator.ui.common.stormTopSystemBarPadding
import com.stormn64.emulator.ui.theme.SpaceGrotesk
import com.stormn64.emulator.ui.theme.WatermelonMono
import com.stormn64.emulator.ui.theme.watermelon

data class LinkStatusInfo(
    val active: Boolean = false,
    val mode: Int = 0,
    val connected: Boolean = false,
    val playerId: Int = 0,
    val playerCount: Int = 2,
    val pingMs: Int = 0,
    val roomName: String = "",
    val statusText: String = "",
)

fun parseLinkStatus(raw: String): LinkStatusInfo {
    val clean = raw.trim()
    return LinkStatusInfo(active = clean.isNotEmpty(), playerCount = 2, statusText = clean)
}

@Composable
fun MultiplayerHubOverlay(
    onDismiss: () -> Unit,
) {
    val colors = watermelon
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        StormDialogImmersiveEffect()
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = colors.bg,
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.bg)
                        .stormTopSystemBarPadding()
                        .stormHorizontalSafePadding(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(colors.greenDim)
                                .border(1.dp, colors.green.copy(alpha = 0.5f), RoundedCornerShape(11.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Groups,
                                contentDescription = null,
                                tint = colors.green,
                                modifier = Modifier.size(21.dp),
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.mp_title),
                                color = colors.text,
                                fontFamily = SpaceGrotesk,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = stringResource(R.string.set_multiplayer_summary),
                                color = colors.text3,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .stormHorizontalSafePadding()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    MultiplayerPanelContent(nativeHandle = 0L)
                }

                StormBottomBackBar(onBack = onDismiss)
            }
        }
    }
}

@Composable
fun MultiplayerPanelContent(
    @Suppress("UNUSED_PARAMETER") nativeHandle: Long = 0L,
    romTitle: String? = null,
    netplayBridge: EmulatorNetplayBridge? = null,
    onConfigChanged: (() -> Unit)? = null,
) {
    val colors = watermelon
    val accent = colors.green
    val onAccent = if (accent.luminance() > 0.45f) Color(0xFF0B0F14) else Color.White
    val cfg = N64Prefs.coreConfigState.value

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        UnifiedNetplay4ModeSection(
            nativeHandle = nativeHandle,
            romTitle = romTitle,
            externalRelayClient = netplayBridge?.relayClient,
            externalRelayScope = netplayBridge?.relaySessionScope,
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(colors.surface)
                .border(1.dp, colors.green.copy(alpha = 0.28f), RoundedCornerShape(14.dp))
                .padding(14.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.n64_pak_title),
                    color = colors.text,
                    fontFamily = SpaceGrotesk,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                )
                val paks = listOf(
                    ru.stormgames.n64.NativeCore.PAK_NONE to R.string.n64_pak_none,
                    ru.stormgames.n64.NativeCore.PAK_MEMPAK to R.string.n64_pak_mempak,
                    ru.stormgames.n64.NativeCore.PAK_RUMBLE to R.string.n64_pak_rumble,
                    ru.stormgames.n64.NativeCore.PAK_TRANSFER to R.string.n64_pak_transfer,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    paks.forEach { (mode, resId) ->
                        val sel = cfg.pak1 == mode
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (sel) accent else colors.surface2)
                                .border(1.dp, if (sel) accent else colors.green.copy(alpha = 0.28f), RoundedCornerShape(8.dp))
                                .clickable {
                                    N64Prefs.updateCoreConfig { it.copy(pak1 = mode) }
                                    onConfigChanged?.invoke()
                                }
                                .padding(vertical = 8.dp, horizontal = 4.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stringResource(resId),
                                color = if (sel) onAccent else colors.text2,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(stringResource(R.string.n64_expansion_pak), color = colors.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    StormDsSwitch(
                        checked = cfg.enableExpansionPak,
                        onCheckedChange = { c ->
                            N64Prefs.updateCoreConfig { it.copy(enableExpansionPak = c) }
                            onConfigChanged?.invoke()
                        },
                    )
                }
            }
        }
    }
}

@Composable
fun MultiplayerDialog(
    nativeHandle: Long,
    romTitle: String? = null,
    netplayBridge: EmulatorNetplayBridge? = null,
    onConfigChanged: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    StormDsDialogScaffold(
        onDismiss = onDismiss,
        title = stringResource(R.string.mp_title),
        subtitle = romTitle ?: stringResource(R.string.set_multiplayer_summary),
        icon = Icons.Filled.Wifi,
        maxWidth = 760.dp,
        maxHeightFraction = 0.85f,
        showBottomBackButton = true,
    ) {
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
        ) {
            MultiplayerPanelContent(
                nativeHandle = nativeHandle,
                romTitle = romTitle,
                netplayBridge = netplayBridge,
                onConfigChanged = onConfigChanged,
            )
        }
    }
}
