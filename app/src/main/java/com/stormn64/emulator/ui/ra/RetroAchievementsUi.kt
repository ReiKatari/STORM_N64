package com.stormn64.emulator.ui.ra

import android.widget.Toast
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.CircularProgressIndicator
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormn64.emulator.R
import com.stormn64.emulator.data.N64Prefs
import com.stormn64.emulator.data.RaConnectionDiagnostics
import com.stormn64.emulator.data.RetroAchievementsClient
import com.stormn64.emulator.ui.common.StormChoiceOption
import com.stormn64.emulator.ui.common.StormDsCompactConfirmDialog
import com.stormn64.emulator.ui.common.StormDsDialogScaffold
import com.stormn64.emulator.ui.common.StormDsPreferenceCard
import com.stormn64.emulator.ui.common.StormDsPreferenceCategory
import com.stormn64.emulator.ui.common.StormDsSwitchPreferenceCard
import com.stormn64.emulator.ui.common.StormSettingsChoiceDialog
import com.stormn64.emulator.ui.theme.SpaceGrotesk
import com.stormn64.emulator.ui.theme.WatermelonColors
import com.stormn64.emulator.ui.theme.watermelon
import kotlinx.coroutines.launch

private enum class RaTestConnState {
    IDLE,
    TESTING,
    RESULT,
}

@Composable
fun RetroAchievementsSettingsContent(
    modifier: Modifier = Modifier,
    onHardcoreChanged: ((Boolean) -> Unit)? = null,
) {
    val colors = watermelon
    val context = LocalContext.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    val soundOptions = remember {
        listOf(
            "chime" to R.string.ra_sound_chime,
            "trophy" to R.string.ra_sound_trophy,
            "retro" to R.string.ra_sound_retro,
            "none" to R.string.ra_sound_none,
        )
    }

    var profile by remember { mutableStateOf(RetroAchievementsClient.getCachedProfile()) }

    var showLoginModal by remember { mutableStateOf(false) }
    var showLogoutConfirm by remember { mutableStateOf(false) }
    var showTestConnModal by remember { mutableStateOf(false) }
    var testConnState by remember { mutableStateOf(RaTestConnState.IDLE) }
    var diagResult by remember { mutableStateOf<RaConnectionDiagnostics?>(null) }

    var showPosChoice by remember { mutableStateOf(false) }
    var showStyleChoice by remember { mutableStateOf(false) }
    var showSoundChoice by remember { mutableStateOf(false) }

    var raEnabled by remember { mutableStateOf(N64Prefs.isRaEnabled()) }
    var hardcore by remember { mutableStateOf(N64Prefs.isRaHardcore()) }
    var richPresence by remember { mutableStateOf(N64Prefs.isRaRichPresence()) }
    var encore by remember { mutableStateOf(N64Prefs.isRaEncore()) }
    var unofficial by remember { mutableStateOf(N64Prefs.isRaUnofficial()) }
    var offlineSoftcore by remember { mutableStateOf(N64Prefs.isRaOfflineSoftcore()) }
    var challengeInd by remember { mutableStateOf(N64Prefs.isRaChallengeIndicators()) }
    var progressInd by remember { mutableStateOf(N64Prefs.isRaProgressIndicators()) }
    var leaderboardInd by remember { mutableStateOf(N64Prefs.isRaLeaderboardIndicators()) }
    var notifPos by remember { mutableStateOf(N64Prefs.getRaNotifPosition()) }
    var notifStyle by remember { mutableStateOf(N64Prefs.getRaNotifStyle()) }
    var notifSound by remember { mutableStateOf(N64Prefs.getRaNotifSound()) }
    var pendingCount by remember { mutableIntStateOf(N64Prefs.getRaPendingQueueCount()) }
    LaunchedEffect(N64Prefs.raStateRevision.intValue, N64Prefs.raHardcoreState.value) {
        raEnabled = N64Prefs.isRaEnabled()
        hardcore = N64Prefs.raHardcoreState.value
        richPresence = N64Prefs.isRaRichPresence()
        encore = N64Prefs.isRaEncore()
        unofficial = N64Prefs.isRaUnofficial()
        offlineSoftcore = N64Prefs.isRaOfflineSoftcore()
        challengeInd = N64Prefs.isRaChallengeIndicators()
        progressInd = N64Prefs.isRaProgressIndicators()
        leaderboardInd = N64Prefs.isRaLeaderboardIndicators()
        notifPos = N64Prefs.getRaNotifPosition()
        notifStyle = N64Prefs.getRaNotifStyle()
        notifSound = N64Prefs.getRaNotifSound()
        pendingCount = N64Prefs.getRaPendingQueueCount()
    }

    LaunchedEffect(profile.connected) {
        if (profile.connected) {
            profile = RetroAchievementsClient.refreshProfileWithToken()
        }
    }

    fun runConnectionTest() {
        testConnState = RaTestConnState.TESTING
        diagResult = null
        scope.launch {
            diagResult = RetroAchievementsClient.testConnection()
            testConnState = RaTestConnState.RESULT
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
    ) {
        if (profile.connected) {
            RetroAchievementsProfileCard(
                profile = profile,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }

        if (profile.connected) {
            StormDsPreferenceCard(
                title = stringResource(R.string.ra_sign_out),
                summary = stringResource(R.string.ra_connected_as, profile.username),
                onClick = { showLogoutConfirm = true },
            )
        } else {
            StormDsPreferenceCard(
                title = stringResource(R.string.ra_login_title),
                summary = stringResource(R.string.ra_not_connected),
                onClick = { showLoginModal = true },
            )
        }

        if (profile.connected) {
            StormDsSwitchPreferenceCard(
                title = stringResource(R.string.ra_enable),
                summary = stringResource(R.string.ra_enable_sub),
                checked = raEnabled,
                onCheckedChange = {
                    raEnabled = it
                    N64Prefs.setRaEnabled(it)
                },
            )

            if (raEnabled) {
                StormDsSwitchPreferenceCard(
                    title = stringResource(R.string.ra_hardcore),
                    summary = stringResource(R.string.ra_hardcore_sub),
                    checked = hardcore,
                    onCheckedChange = { wantsHardcore ->
                        if (onHardcoreChanged != null && wantsHardcore) {
                            onHardcoreChanged.invoke(true)
                        } else {
                            hardcore = wantsHardcore
                            N64Prefs.setRaHardcore(wantsHardcore)
                            if (wantsHardcore) {
                                richPresence = true
                                N64Prefs.setRaRichPresence(true)
                            }
                            onHardcoreChanged?.invoke(wantsHardcore)
                        }
                    },
                )

                if (!hardcore) {
                    StormDsSwitchPreferenceCard(
                        title = stringResource(R.string.ra_rich_presence),
                        summary = stringResource(R.string.ra_rich_presence_sub),
                        checked = richPresence,
                        onCheckedChange = {
                            richPresence = it
                            N64Prefs.setRaRichPresence(it)
                        },
                    )
                }

                StormDsSwitchPreferenceCard(
                    title = stringResource(R.string.ra_unofficial),
                    summary = stringResource(R.string.ra_unofficial_sub),
                    checked = unofficial,
                    onCheckedChange = {
                        unofficial = it
                        N64Prefs.setRaUnofficial(it)
                    },
                )

                StormDsSwitchPreferenceCard(
                    title = stringResource(R.string.ra_encore),
                    summary = stringResource(R.string.ra_encore_sub),
                    checked = encore,
                    onCheckedChange = {
                        encore = it
                        N64Prefs.setRaEncore(it)
                    },
                )

                StormDsSwitchPreferenceCard(
                    title = stringResource(R.string.ra_offline_casual),
                    summary = stringResource(R.string.ra_offline_casual_sub),
                    checked = offlineSoftcore,
                    onCheckedChange = {
                        offlineSoftcore = it
                        N64Prefs.setRaOfflineSoftcore(it)
                    },
                )

                StormDsSwitchPreferenceCard(
                    title = stringResource(R.string.ra_challenge_ind),
                    checked = challengeInd,
                    onCheckedChange = {
                        challengeInd = it
                        N64Prefs.setRaChallengeIndicators(it)
                    },
                )

                StormDsSwitchPreferenceCard(
                    title = stringResource(R.string.ra_progress_ind),
                    checked = progressInd,
                    onCheckedChange = {
                        progressInd = it
                        N64Prefs.setRaProgressIndicators(it)
                    },
                )

                StormDsSwitchPreferenceCard(
                    title = stringResource(R.string.ra_lb_ind),
                    checked = leaderboardInd,
                    onCheckedChange = {
                        leaderboardInd = it
                        N64Prefs.setRaLeaderboardIndicators(it)
                    },
                )
            }
        }

        StormDsPreferenceCategory(title = stringResource(R.string.ra_notif_section))

        val posLabel = stringResource(if (notifPos == "bottom") R.string.ra_pos_bottom else R.string.ra_pos_top)
        StormDsPreferenceCard(
            title = stringResource(R.string.ra_notif_pos),
            summary = posLabel,
            onClick = { showPosChoice = true },
        )

        val styleLabel = stringResource(if (notifStyle == "compact") R.string.ra_style_compact else R.string.ra_style_detailed)
        StormDsPreferenceCard(
            title = stringResource(R.string.ra_notif_style),
            summary = styleLabel,
            onClick = { showStyleChoice = true },
        )

        val soundLabel = stringResource(soundOptions.firstOrNull { it.first == notifSound }?.second ?: R.string.ra_sound_chime)
        StormDsPreferenceCard(
            title = stringResource(R.string.ra_notif_sound),
            summary = soundLabel,
            onClick = { showSoundChoice = true },
        )

        StormDsPreferenceCategory(title = stringResource(R.string.ra_cat_sync_and_diagnostics))

        StormDsPreferenceCard(
            title = stringResource(R.string.ra_sync_pending),
            summary = if (pendingCount == 0) {
                stringResource(R.string.ra_sync_all_synced)
            } else {
                stringResource(R.string.ra_pending_count_fmt, pendingCount)
            },
            onClick = {
                scope.launch {
                    val synced = RetroAchievementsClient.syncPendingSubmissions()
                    pendingCount = N64Prefs.getRaPendingQueueCount()
                    val msg = if (synced > 0) {
                        resources.getString(R.string.ra_synced_pending_fmt, synced)
                    } else {
                        resources.getString(R.string.ra_sync_all_synced)
                    }
                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                }
            },
        )

        StormDsPreferenceCard(
            title = stringResource(R.string.ra_test_connection),
            summary = stringResource(R.string.ra_test_connection_sub),
            onClick = {
                showTestConnModal = true
                runConnectionTest()
            },
        )
    }

    if (showLoginModal) {
        RetroAchievementsLoginModal(
            existingUsername = N64Prefs.getRaUsername(),
            onLoginSuccess = { loggedProfile ->
                profile = loggedProfile
                showLoginModal = false
            },
            onDismiss = { showLoginModal = false },
        )
    }

    if (showLogoutConfirm) {
        StormDsCompactConfirmDialog(
            onDismiss = { showLogoutConfirm = false },
            onConfirm = {
                N64Prefs.clearRaAccount()
                profile = RetroAchievementsClient.getCachedProfile()
                showLogoutConfirm = false
            },
            title = stringResource(R.string.ra_sign_out),
            message = stringResource(R.string.ra_logout_confirm_msg),
            icon = Icons.Filled.EmojiEvents,
            iconTint = colors.green,
            cancelLabel = stringResource(R.string.cancel),
            confirmLabel = stringResource(R.string.ra_sign_out),
            confirmColor = colors.red,
        )
    }

    if (showTestConnModal) {
        StormDsDialogScaffold(
            onDismiss = { showTestConnModal = false },
            title = stringResource(R.string.ra_test_connection),
            icon = Icons.Filled.Wifi,
            maxWidth = 420.dp,
            maxHeightFraction = 0.85f,
            fillHeight = false,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                when (testConnState) {
                    RaTestConnState.IDLE,
                    RaTestConnState.TESTING -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 20.dp),
                        ) {
                            CircularProgressIndicator(
                                color = colors.green,
                                modifier = Modifier.size(24.dp),
                                strokeWidth = 2.5.dp,
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = stringResource(R.string.ra_diag_checking),
                                color = colors.text,
                                fontFamily = SpaceGrotesk,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                    RaTestConnState.RESULT -> {
                        val current = diagResult
                        if (current != null) {
                            val reachValue = if (current.serverReachable) {
                                "retroachievements.org - ${stringResource(R.string.ra_diag_reachable_fmt, current.latencyMs)}"
                            } else {
                                "retroachievements.org - ${stringResource(R.string.ra_diag_unreachable_fmt, current.message)}"
                            }
                            ConnectionDiagnosticRow(
                                label = stringResource(R.string.ra_diag_reachability),
                                value = reachValue,
                                statusIcon = if (current.serverReachable) Icons.Filled.CheckCircle else Icons.Filled.Error,
                                statusColor = if (current.serverReachable) colors.green else colors.red,
                            )

                            val (authText, authIcon, authColor) = if (current.authenticated) {
                                Triple(
                                    stringResource(R.string.ra_diag_auth_ok_fmt, current.username),
                                    Icons.Filled.CheckCircle,
                                    colors.green,
                                )
                            } else {
                                Triple(
                                    stringResource(R.string.ra_diag_auth_none),
                                    Icons.Filled.Warning,
                                    WatermelonColors.gold,
                                )
                            }
                            ConnectionDiagnosticRow(
                                label = stringResource(R.string.ra_diag_account),
                                value = authText,
                                statusIcon = authIcon,
                                statusColor = authColor,
                            )

                            val queueText = if (pendingCount == 0) {
                                stringResource(R.string.ra_sync_all_synced)
                            } else {
                                stringResource(R.string.ra_pending_count_fmt, pendingCount)
                            }
                            ConnectionDiagnosticRow(
                                label = stringResource(R.string.ra_sync_pending),
                                value = queueText,
                                statusIcon = if (pendingCount == 0) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                                statusColor = if (pendingCount == 0) colors.green else WatermelonColors.gold,
                            )

                            Spacer(Modifier.height(4.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(colors.surface2)
                                        .border(1.dp, colors.line, RoundedCornerShape(12.dp))
                                        .clickable { runConnectionTest() }
                                        .padding(vertical = 12.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = stringResource(R.string.ra_diag_retest),
                                        color = colors.text,
                                        fontFamily = SpaceGrotesk,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                val onAccent = if (colors.green.luminance() > 0.45f) Color(0xFF0B0F14) else Color.White
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(colors.green)
                                        .clickable { showTestConnModal = false }
                                        .padding(vertical = 12.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = stringResource(R.string.ra_test_connection_close),
                                        color = onAccent,
                                        fontFamily = SpaceGrotesk,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showPosChoice) {
        val posKeys = listOf("top", "bottom")
        StormSettingsChoiceDialog(
            title = stringResource(R.string.ra_notif_pos),
            icon = Icons.Filled.EmojiEvents,
            options = listOf(
                StormChoiceOption(stringResource(R.string.ra_pos_top)),
                StormChoiceOption(stringResource(R.string.ra_pos_bottom)),
            ),
            selectedIndex = posKeys.indexOf(notifPos).coerceAtLeast(0),
            onSelect = { idx ->
                val chosen = posKeys.getOrElse(idx) { "top" }
                notifPos = chosen
                N64Prefs.setRaNotifPosition(chosen)
            },
            onDismiss = { showPosChoice = false },
        )
    }

    if (showStyleChoice) {
        val styleKeys = listOf("detailed", "compact")
        StormSettingsChoiceDialog(
            title = stringResource(R.string.ra_notif_style),
            icon = Icons.Filled.EmojiEvents,
            options = listOf(
                StormChoiceOption(stringResource(R.string.ra_style_detailed)),
                StormChoiceOption(stringResource(R.string.ra_style_compact)),
            ),
            selectedIndex = styleKeys.indexOf(notifStyle).coerceAtLeast(0),
            onSelect = { idx ->
                val chosen = styleKeys.getOrElse(idx) { "detailed" }
                notifStyle = chosen
                N64Prefs.setRaNotifStyle(chosen)
            },
            onDismiss = { showStyleChoice = false },
        )
    }

    if (showSoundChoice) {
        StormSettingsChoiceDialog(
            title = stringResource(R.string.ra_notif_sound),
            icon = Icons.Filled.EmojiEvents,
            options = soundOptions.map { StormChoiceOption(stringResource(it.second)) },
            selectedIndex = soundOptions.indexOfFirst { it.first == notifSound }.coerceAtLeast(0),
            onSelect = { idx ->
                val chosen = soundOptions.getOrElse(idx) { soundOptions.first() }.first
                notifSound = chosen
                N64Prefs.setRaNotifSound(chosen)
            },
            onDismiss = { showSoundChoice = false },
        )
    }
}

