package com.stormn64.emulator.netplay

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cable
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormn64.emulator.R
import com.stormn64.emulator.ui.theme.SpaceGrotesk
import com.stormn64.emulator.ui.theme.WatermelonMono
import com.stormn64.emulator.ui.theme.watermelon
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.stormgames.n64.NativeCore

@Composable
fun UnifiedNetplay4ModeSection(
    nativeHandle: Long,
    romTitle: String? = null,
    externalRelayClient: StormInternetRelayClient? = null,
    externalRelayScope: CoroutineScope? = null,
    onModeActivated: ((UnifiedMultiplayerMode) -> Unit)? = null,
) {
    val colors = watermelon
    val accent = colors.green
    val onAccent = if (accent.luminance() > 0.45f) Color(0xFF0B0F14) else Color.White
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()

    val ownsRelayClient = externalRelayClient == null
    val relayClient = remember(externalRelayClient) {
        externalRelayClient ?: StormInternetRelayClient(defaultEmulator = "N64")
    }
    val relayLoopScope = externalRelayScope ?: scope
    DisposableEffect(ownsRelayClient, relayClient) {
        onDispose {
            if (ownsRelayClient) relayClient.stopRelayLoop()
        }
    }

    var selectedMode by remember { mutableStateOf(UnifiedMultiplayerMode.LOCAL) }
    var roomName by remember { mutableStateOf("STORM-N64") }
    var playerName by remember { mutableStateOf("Player 1") }
    var roomCode by remember { mutableStateOf("") }
    var hostIp by remember { mutableStateOf("192.168.1.100") }
    var portStr by remember { mutableStateOf("55435") }
    var netStatus by remember { mutableStateOf(NativeCore.NetplayStatusInfo()) }
    var lanRooms by remember { mutableStateOf<List<NativeCore.NetplayLanRoomInfo>>(emptyList()) }
    var sgwRooms by remember { mutableStateOf<List<SgwRoomInfo>>(emptyList()) }
    var feedback by remember { mutableStateOf<String?>(null) }
    var localRelayConnected by remember { mutableStateOf(false) }
    var relayPlayers by remember { mutableIntStateOf(1) }
    var relayPing by remember { mutableIntStateOf(0) }

    val titleForNetplay = romTitle?.takeIf { it.isNotBlank() } ?: "N64 Session"

    LaunchedEffect(nativeHandle) {
        while (isActive) {
            if (nativeHandle != 0L) {
                netStatus = withContext(Dispatchers.IO) {
                    NativeCore.parseNetplayStatus(NativeCore.nativeNetplayGetStatus(nativeHandle))
                }
            }
            delay(1000L)
        }
    }

    val isSessionActive = netStatus.active || localRelayConnected
    val shownPlayers = if (netStatus.active) netStatus.playerCount else relayPlayers
    val shownPing = if (netStatus.active && netStatus.pingMs > 0) netStatus.pingMs else relayPing

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Header + Status Bar
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(colors.surface2)
                .border(1.dp, if (isSessionActive) accent else colors.line, RoundedCornerShape(14.dp))
                .padding(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(if (isSessionActive) Color(0xFF22C55E) else colors.red),
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.np4_hub_title),
                    color = colors.text,
                    fontFamily = SpaceGrotesk,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.5.sp,
                )
                Text(
                    text = if (isSessionActive) {
                        stringResource(
                            R.string.np4_status_active_fmt,
                            netStatus.playerSlot + 1,
                            shownPlayers,
                            shownPing,
                        )
                    } else {
                        stringResource(R.string.np4_status_idle)
                    },
                    color = if (isSessionActive) accent else colors.text2,
                    fontFamily = WatermelonMono,
                    fontSize = 10.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (isSessionActive) {
                    Text(
                        text = stringResource(R.string.np4_packets_fmt, netStatus.txPackets, netStatus.rxPackets) +
                            if (relayClient.activeRoomCode.isNotBlank()) " | ${relayClient.activeRoomCode}" else "",
                        color = colors.text3,
                        fontFamily = WatermelonMono,
                        fontSize = 10.sp,
                    )
                }
            }
            if (isSessionActive) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(9.dp))
                        .background(colors.red.copy(alpha = 0.18f))
                        .border(1.dp, colors.red, RoundedCornerShape(9.dp))
                        .clickable {
                            val wasHost = relayClient.activePlayerSlot == 0 && relayClient.activeRoomCode.isNotBlank()
                            scope.launch {
                                if (wasHost) relayClient.closeRoom()
                                relayClient.stopRelayLoop()
                                if (nativeHandle != 0L) {
                                    withContext(Dispatchers.IO) { NativeCore.nativeNetplayStop(nativeHandle) }
                                }
                                localRelayConnected = false
                                netStatus = NativeCore.NetplayStatusInfo()
                                StormNetplayUiSync.bump()
                                feedback = resources.getString(R.string.np4_status_idle)
                            }
                        }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.LinkOff, contentDescription = null, tint = colors.red, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.np4_btn_disconnect),
                            color = colors.red,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }

        // 4-Mode Selector Grid (2x2)
        val modeEntries: List<Triple<UnifiedMultiplayerMode, ImageVector, Int>> = listOf(
            Triple(UnifiedMultiplayerMode.LOCAL, Icons.Filled.SportsEsports, R.string.np4_mode_local),
            Triple(UnifiedMultiplayerMode.LAN, Icons.Filled.Wifi, R.string.np4_mode_lan),
            Triple(UnifiedMultiplayerMode.INTERNET, Icons.Filled.Public, R.string.np4_mode_internet),
            Triple(UnifiedMultiplayerMode.LOCAL_OVER_INTERNET, Icons.Filled.Cable, R.string.np4_mode_local_net),
        )
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            modeEntries.chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    pair.forEach { (mode, icon, labelRes) ->
                        val sel = selectedMode == mode
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(11.dp))
                                .background(if (sel) accent else colors.surface2)
                                .border(1.dp, if (sel) accent else colors.line, RoundedCornerShape(11.dp))
                                .clickable {
                                    selectedMode = mode
                                    feedback = null
                                }
                                .padding(horizontal = 10.dp, vertical = 9.dp),
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = if (sel) onAccent else accent,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = stringResource(labelRes),
                                color = if (sel) onAccent else colors.text,
                                fontFamily = SpaceGrotesk,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        // Mode Controls Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(colors.surface2)
                .border(1.dp, colors.line, RoundedCornerShape(14.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val descRes = when (selectedMode) {
                UnifiedMultiplayerMode.LOCAL -> R.string.np4_local_desc
                UnifiedMultiplayerMode.LAN -> R.string.np4_lan_desc
                UnifiedMultiplayerMode.INTERNET -> R.string.np4_internet_desc
                UnifiedMultiplayerMode.LOCAL_OVER_INTERNET -> R.string.np4_local_net_desc
            }
            Text(text = stringResource(descRes), color = colors.text2, fontSize = 11.5.sp)

            when (selectedMode) {
                UnifiedMultiplayerMode.LOCAL -> {
                    val isLocalActive = isSessionActive && (localRelayConnected || netStatus.mode == 0)
                    Np4ActionButton(
                        label = stringResource(if (isLocalActive) R.string.np4_btn_disconnect else R.string.np4_btn_start_local),
                        primary = !isLocalActive,
                        accent = if (isLocalActive) colors.red else accent,
                        onAccent = if (isLocalActive) Color.White else onAccent,
                    ) {
                        scope.launch {
                            if (isLocalActive) {
                                relayClient.stopRelayLoop()
                                if (nativeHandle != 0L) {
                                    withContext(Dispatchers.IO) {
                                        NativeCore.nativeNetplayStop(nativeHandle)
                                    }
                                }
                                localRelayConnected = false
                                netStatus = NativeCore.NetplayStatusInfo()
                                StormNetplayUiSync.bump()
                                feedback = resources.getString(R.string.np4_status_idle)
                            } else {
                                relayClient.stopRelayLoop()
                                if (nativeHandle != 0L) {
                                    withContext(Dispatchers.IO) {
                                        NativeCore.nativeNetplayStartLocal(nativeHandle, titleForNetplay)
                                    }
                                    netStatus = withContext(Dispatchers.IO) {
                                        NativeCore.parseNetplayStatus(NativeCore.nativeNetplayGetStatus(nativeHandle))
                                    }
                                }
                                localRelayConnected = true
                                StormNetplayUiSync.bump()
                                onModeActivated?.invoke(UnifiedMultiplayerMode.LOCAL)
                                feedback = resources.getString(R.string.np4_local_started)
                            }
                        }
                    }
                }

                UnifiedMultiplayerMode.LAN -> {
                    Np4InputRow(stringResource(R.string.np4_room_name_label), roomName) { roomName = it }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(modifier = Modifier.weight(1.6f)) {
                            Np4InputRow(stringResource(R.string.np4_host_ip_label), hostIp) { hostIp = it }
                        }
                        Box(modifier = Modifier.weight(1f)) {
                            Np4InputRow(stringResource(R.string.np4_port_label), portStr) {
                                portStr = it.filter { ch -> ch.isDigit() }
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Box(modifier = Modifier.weight(1f)) {
                            Np4ActionButton(stringResource(R.string.np4_btn_host_lan), true, accent, onAccent) {
                                val p = portStr.toIntOrNull() ?: 55435
                                scope.launch {
                                    relayClient.stopRelayLoop()
                                    if (nativeHandle != 0L) {
                                        withContext(Dispatchers.IO) {
                                            NativeCore.nativeNetplayStartLanHost(nativeHandle, titleForNetplay, roomName, p)
                                        }
                                        netStatus = withContext(Dispatchers.IO) {
                                            NativeCore.parseNetplayStatus(NativeCore.nativeNetplayGetStatus(nativeHandle))
                                        }
                                    }
                                    localRelayConnected = true
                                    onModeActivated?.invoke(UnifiedMultiplayerMode.LAN)
                                    feedback = resources.getString(R.string.np4_room_created_fmt, "$roomName:$p")
                                }
                            }
                        }
                        Box(modifier = Modifier.weight(1f)) {
                            Np4ActionButton(stringResource(R.string.np4_btn_join_lan), false, accent, onAccent) {
                                val p = portStr.toIntOrNull() ?: 55435
                                scope.launch {
                                    relayClient.stopRelayLoop()
                                    if (nativeHandle != 0L) {
                                        withContext(Dispatchers.IO) {
                                            NativeCore.nativeNetplayStartLanClient(nativeHandle, hostIp.trim(), p)
                                        }
                                        netStatus = withContext(Dispatchers.IO) {
                                            NativeCore.parseNetplayStatus(NativeCore.nativeNetplayGetStatus(nativeHandle))
                                        }
                                    }
                                    localRelayConnected = true
                                    onModeActivated?.invoke(UnifiedMultiplayerMode.LAN)
                                    feedback = resources.getString(R.string.np4_room_joined_fmt, "$hostIp:$p", 2)
                                }
                            }
                        }
                    }
                    Np4ActionButton(stringResource(R.string.np4_btn_scan_lan), false, accent, onAccent) {
                        scope.launch {
                            val raw = withContext(Dispatchers.IO) {
                                runCatching { NativeCore.nativeNetplayDiscoverLan(900) }.getOrNull()
                            }
                            lanRooms = NativeCore.parseNetplayLanRooms(raw)
                            if (lanRooms.isEmpty()) feedback = resources.getString(R.string.np4_rooms_empty)
                        }
                    }
                    Text(
                        text = stringResource(R.string.np4_lan_rooms_header),
                        color = colors.text2,
                        fontFamily = SpaceGrotesk,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                    )
                    if (lanRooms.isEmpty()) {
                        Text(stringResource(R.string.np4_rooms_empty), color = colors.text3, fontSize = 11.sp)
                    } else {
                        lanRooms.forEach { r ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(colors.bg)
                                    .border(1.dp, colors.line, RoundedCornerShape(9.dp))
                                    .clickable {
                                        hostIp = r.hostIp
                                        portStr = r.port.toString()
                                        scope.launch {
                                            if (nativeHandle != 0L) {
                                                withContext(Dispatchers.IO) {
                                                    NativeCore.nativeNetplayStartLanClient(nativeHandle, r.hostIp, r.port)
                                                }
                                            }
                                            localRelayConnected = true
                                            feedback = resources.getString(R.string.np4_room_joined_fmt, r.roomName, 2)
                                        }
                                    }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                            ) {
                                Text(
                                    text = "${r.roomName} (${r.hostIp}:${r.port})",
                                    color = colors.text,
                                    fontFamily = WatermelonMono,
                                    fontSize = 11.sp,
                                    modifier = Modifier.weight(1f),
                                )
                                Text("${r.playerCount}P", color = accent, fontFamily = WatermelonMono, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                UnifiedMultiplayerMode.INTERNET, UnifiedMultiplayerMode.LOCAL_OVER_INTERNET -> {
                    val isLocalTunnel = selectedMode == UnifiedMultiplayerMode.LOCAL_OVER_INTERNET
                    Np4InputRow(stringResource(R.string.np4_player_name_label), playerName) { playerName = it }
                    Np4InputRow(stringResource(R.string.np4_room_code_label), roomCode) {
                        roomCode = it.uppercase().take(16)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Box(modifier = Modifier.weight(1f)) {
                            Np4ActionButton(stringResource(R.string.np4_btn_create_room), true, accent, onAccent) {
                                scope.launch {
                                    val res = relayClient.createRoom(
                                        gameTitle = titleForNetplay,
                                        hostName = playerName,
                                        localOverInternet = isLocalTunnel,
                                        customRoomCode = roomCode.takeIf { it.isNotBlank() },
                                    )
                                    res.onSuccess { session ->
                                        roomCode = session.roomCode
                                        val nativeMode = if (isLocalTunnel) NativeCore.NETPLAY_MODE_LOCAL_NET_HOST else NativeCore.NETPLAY_MODE_INTERNET_HOST
                                        if (nativeHandle != 0L) {
                                            withContext(Dispatchers.IO) {
                                                NativeCore.nativeNetplayStartInternet(nativeHandle, nativeMode, session.roomCode, session.playerSlot, titleForNetplay)
                                                NativeCore.nativeNetplaySetRelayInfo(nativeHandle, 1, 0)
                                            }
                                        }
                                        relayClient.startRelayLoop(relayLoopScope, nativeHandle) { players, ping ->
                                            relayPlayers = players
                                            relayPing = ping
                                        }
                                        localRelayConnected = true
                                        onModeActivated?.invoke(selectedMode)
                                        feedback = resources.getString(R.string.np4_room_created_fmt, session.roomCode)
                                    }.onFailure { err ->
                                        feedback = resources.getString(R.string.np4_error_fmt, err.message ?: "error")
                                    }
                                }
                            }
                        }
                        Box(modifier = Modifier.weight(1f)) {
                            Np4ActionButton(stringResource(R.string.np4_btn_join_room), false, accent, onAccent) {
                                val targetCode = roomCode.trim()
                                if (targetCode.isBlank()) return@Np4ActionButton
                                scope.launch {
                                    val res = relayClient.joinRoom(targetCode, playerName)
                                    res.onSuccess { session ->
                                        roomCode = session.roomCode
                                        val nativeMode = if (isLocalTunnel) NativeCore.NETPLAY_MODE_LOCAL_NET_CLIENT else NativeCore.NETPLAY_MODE_INTERNET_CLIENT
                                        if (nativeHandle != 0L) {
                                            withContext(Dispatchers.IO) {
                                                NativeCore.nativeNetplayStartInternet(nativeHandle, nativeMode, session.roomCode, session.playerSlot, session.gameTitle.ifBlank { titleForNetplay })
                                                NativeCore.nativeNetplaySetRelayInfo(nativeHandle, 2, 0)
                                            }
                                        }
                                        relayClient.startRelayLoop(relayLoopScope, nativeHandle) { players, ping ->
                                            relayPlayers = players
                                            relayPing = ping
                                        }
                                        localRelayConnected = true
                                        onModeActivated?.invoke(selectedMode)
                                        feedback = resources.getString(R.string.np4_room_joined_fmt, session.roomCode, session.playerSlot + 1)
                                    }.onFailure { err ->
                                        feedback = resources.getString(R.string.np4_error_fmt, err.message ?: "error")
                                    }
                                }
                            }
                        }
                    }
                    Np4ActionButton(stringResource(R.string.np4_btn_list_rooms), false, accent, onAccent) {
                        scope.launch {
                            relayClient.listRooms().onSuccess { list ->
                                sgwRooms = list
                                if (list.isEmpty()) feedback = resources.getString(R.string.np4_rooms_empty)
                            }.onFailure { err ->
                                feedback = resources.getString(R.string.np4_error_fmt, err.message ?: "error")
                            }
                        }
                    }
                    Text(
                        text = stringResource(R.string.np4_sgw_rooms_header),
                        color = colors.text2,
                        fontFamily = SpaceGrotesk,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                    )
                    if (sgwRooms.isEmpty()) {
                        Text(stringResource(R.string.np4_rooms_empty), color = colors.text3, fontSize = 11.sp)
                    } else {
                        sgwRooms.forEach { r ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(colors.bg)
                                    .border(1.dp, colors.line, RoundedCornerShape(9.dp))
                                    .clickable { roomCode = r.code }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                            ) {
                                Text(
                                    text = "${r.code} | ${r.gameTitle} (${r.mode})",
                                    color = colors.text,
                                    fontFamily = WatermelonMono,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Text("${r.playerCount}P", color = accent, fontFamily = WatermelonMono, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            feedback?.let { msg ->
                Text(
                    text = msg,
                    color = accent,
                    fontFamily = WatermelonMono,
                    fontSize = 11.sp,
                )
            }
        }
    }
}

@Composable
private fun Np4InputRow(label: String, value: String, onValueChange: (String) -> Unit) {
    val colors = watermelon
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(9.dp))
            .background(colors.bg)
            .border(1.dp, colors.line, RoundedCornerShape(9.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Text(
            text = label,
            color = colors.text2,
            fontFamily = SpaceGrotesk,
            fontSize = 11.sp,
            modifier = Modifier.width(88.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = TextStyle(color = colors.text, fontFamily = WatermelonMono, fontSize = 12.sp),
            cursorBrush = SolidColor(colors.green),
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun Np4ActionButton(
    label: String,
    primary: Boolean,
    accent: Color,
    onAccent: Color,
    onClick: () -> Unit,
) {
    val colors = watermelon
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(9.dp))
            .background(if (primary) accent else colors.bg)
            .border(1.dp, if (primary) accent else colors.line, RoundedCornerShape(9.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 9.dp, horizontal = 8.dp),
    ) {
        Text(
            text = label,
            color = if (primary) onAccent else colors.text,
            fontFamily = SpaceGrotesk,
            fontWeight = FontWeight.Bold,
            fontSize = 11.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

object StormNetplayUiSync {
    val statusVersion = androidx.compose.runtime.mutableIntStateOf(0)
    fun bump() { statusVersion.intValue = statusVersion.intValue + 1 }
}
