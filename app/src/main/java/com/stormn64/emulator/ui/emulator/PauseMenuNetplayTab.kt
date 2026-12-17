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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cable
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormn64.emulator.R
import com.stormn64.emulator.ui.common.StormDsDialogScaffold
import com.stormn64.emulator.ui.common.stormTvFocusRing
import com.stormn64.emulator.ui.theme.SpaceGrotesk
import com.stormn64.emulator.ui.theme.WatermelonMono
import com.stormn64.emulator.ui.theme.watermelon

@Composable
internal fun PauseNetplayStatusBanner(
    linkStatus: LinkStatusInfo,
    onOpenMultiplayer: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = watermelon
    val active = linkStatus.active || linkStatus.connected
    val dotColor = if (active) colors.green else colors.text3
    val borderCol = if (active) colors.green.copy(alpha = 0.65f) else colors.line
    val summary = linkStatus.statusText.ifBlank {
        stringResource(if (active) R.string.np4_local_started else R.string.np4_status_idle)
    }

    val bannerSrc = remember { MutableInteractionSource() }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(11.dp))
            .background(if (active) colors.greenDim.copy(alpha = 0.35f) else colors.surface2)
            .border(1.dp, borderCol, RoundedCornerShape(11.dp))
            .stormTvFocusRing(bannerSrc, shape = RoundedCornerShape(11.dp))
            .clickable(interactionSource = bannerSrc, indication = LocalIndication.current, onClick = onOpenMultiplayer)
            .padding(horizontal = 12.dp, vertical = 7.dp),
    ) {
        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(dotColor))
        Spacer(Modifier.width(8.dp))
        Icon(Icons.Filled.Wifi, contentDescription = null, tint = if (active) colors.green else colors.text2, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(7.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(stringResource(R.string.np4_hub_title), color = colors.text, fontFamily = SpaceGrotesk, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(summary, color = if (active) colors.green else colors.text2, fontFamily = WatermelonMono, fontSize = 9.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (active) {
            Box(
                modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(colors.greenDim)
                    .border(1.dp, colors.green.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            ) {
                Text("${linkStatus.playerCount}P", color = colors.green, fontFamily = WatermelonMono, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(4.dp))
        }
        Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = colors.text3, modifier = Modifier.size(16.dp))
    }
}

@Composable
internal fun PauseNetplayTabSheet(
    linkStatus: LinkStatusInfo,
    onOpenMultiplayer: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = watermelon
    val active = linkStatus.active || linkStatus.connected
    val statusLine = linkStatus.statusText.ifBlank {
        stringResource(if (active) R.string.np4_local_started else R.string.np4_status_idle)
    }
    val modeEntries = listOf(
        Triple(Icons.Filled.SportsEsports, R.string.np4_mode_local, R.string.np4_local_desc),
        Triple(Icons.Filled.Wifi, R.string.np4_mode_lan, R.string.np4_lan_desc),
        Triple(Icons.Filled.Public, R.string.np4_mode_internet, R.string.np4_internet_desc),
        Triple(Icons.Filled.Cable, R.string.np4_mode_local_net, R.string.np4_local_net_desc),
    )

    StormDsDialogScaffold(
        onDismiss = onDismiss,
        title = stringResource(R.string.mp_title),
        subtitle = stringResource(R.string.np4_hub_title),
        icon = Icons.Filled.Wifi,
        maxWidth = 560.dp,
        fillHeight = false,
        showBottomBackButton = true,
    ) {
        Column(
            modifier = Modifier.weight(1f, fill = false).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(colors.surface2)
                    .border(1.dp, if (active) colors.green else colors.line, RoundedCornerShape(12.dp)).padding(12.dp),
            ) {
                Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(if (active) colors.green else colors.text3))
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(if (active) "${linkStatus.playerCount}P" else stringResource(R.string.mp_status_disconnected), color = if (active) colors.green else colors.text, fontFamily = SpaceGrotesk, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Text(statusLine, color = colors.text2, fontFamily = WatermelonMono, fontSize = 10.5.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }

            modeEntries.forEach { (icon, titleRes, descRes) ->
                NetplayModeSummaryRow(icon = icon, title = stringResource(titleRes), summary = stringResource(descRes))
            }

            val openMpSrc = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(11.dp)).background(colors.green)
                    .stormTvFocusRing(openMpSrc, shape = RoundedCornerShape(11.dp))
                    .clickable(interactionSource = openMpSrc, indication = LocalIndication.current) { onDismiss(); onOpenMultiplayer() }.padding(vertical = 11.dp),
                contentAlignment = Alignment.Center,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Filled.Wifi, contentDescription = null, tint = Color(0xFF05060A), modifier = Modifier.size(16.dp))
                    Text(stringResource(R.string.mp_title), color = Color(0xFF05060A), fontFamily = SpaceGrotesk, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun NetplayModeSummaryRow(icon: ImageVector, title: String, summary: String) {
    val colors = watermelon
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(colors.surface2)
            .border(1.dp, colors.line, RoundedCornerShape(10.dp)).padding(horizontal = 11.dp, vertical = 9.dp),
    ) {
        Icon(icon, contentDescription = null, tint = colors.green, modifier = Modifier.size(17.dp))
        Spacer(Modifier.width(9.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = colors.text, fontFamily = SpaceGrotesk, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(summary, color = colors.text2, fontSize = 10.5.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}
