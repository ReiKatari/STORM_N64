package com.stormn64.emulator.ui.ra

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.CircularProgressIndicator
import androidx.compose.material.Divider
import androidx.compose.material.Icon
import androidx.compose.material.IconButton
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.stormn64.emulator.R
import com.stormn64.emulator.data.GbcaPrefs
import com.stormn64.emulator.data.RaAchievementBadge
import com.stormn64.emulator.data.RaConnectionDiagnostics
import com.stormn64.emulator.data.RaGameSession
import com.stormn64.emulator.data.RaLeaderboard
import com.stormn64.emulator.data.RaLeaderboardEntry
import com.stormn64.emulator.data.RaUserProfile
import com.stormn64.emulator.data.RetroAchievementsClient
import com.stormn64.emulator.ui.common.GamepadHint
import com.stormn64.emulator.ui.common.GamepadHintsFooter
import com.stormn64.emulator.ui.common.StormChoiceOption
import com.stormn64.emulator.ui.common.StormDialogImmersiveEffect
import com.stormn64.emulator.ui.common.StormDsCompactConfirmDialog
import com.stormn64.emulator.ui.common.StormDsDialogScaffold
import com.stormn64.emulator.ui.common.StormDsPreferenceCard
import com.stormn64.emulator.ui.common.StormDsPreferenceCategory
import com.stormn64.emulator.ui.common.StormDsSwitchPreferenceCard
import com.stormn64.emulator.ui.common.StormSettingsChoiceDialog
import com.stormn64.emulator.ui.common.UnifiedBackButton
import com.stormn64.emulator.ui.common.stormHorizontalSafePadding
import com.stormn64.emulator.ui.common.stormTopSystemBarPadding
import com.stormn64.emulator.ui.theme.DarkWatermelonColors
import com.stormn64.emulator.ui.theme.Manrope
import com.stormn64.emulator.ui.theme.SpaceGrotesk
import com.stormn64.emulator.ui.theme.WatermelonColors
import com.stormn64.emulator.ui.theme.WatermelonMono
import com.stormn64.emulator.ui.theme.watermelon
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.NumberFormat

data class RaMeasuredProgress(
    val value: Long,
    val target: Long,
    val formatted: String = "",
)

data class RaUnlockToastData(
    val achievement: RaAchievementBadge,
    val hardcore: Boolean,
    val key: Long = System.currentTimeMillis(),
)

data class RaActiveLeaderboardData(
    val id: Int,
    val title: String,
    val scoreText: String,
)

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

    var raEnabled by remember { mutableStateOf(GbcaPrefs.isRaEnabled()) }
    var hardcore by remember { mutableStateOf(GbcaPrefs.isRaHardcore()) }
    LaunchedEffect(GbcaPrefs.raHardcoreState.value) {
        hardcore = GbcaPrefs.raHardcoreState.value
    }
    var richPresence by remember { mutableStateOf(GbcaPrefs.isRaRichPresence()) }
    var encore by remember { mutableStateOf(GbcaPrefs.isRaEncore()) }
    var unofficial by remember { mutableStateOf(GbcaPrefs.isRaUnofficial()) }
    var offlineSoftcore by remember { mutableStateOf(GbcaPrefs.isRaOfflineSoftcore()) }
    var challengeInd by remember { mutableStateOf(GbcaPrefs.isRaChallengeIndicators()) }
    var progressInd by remember { mutableStateOf(GbcaPrefs.isRaProgressIndicators()) }
    var leaderboardInd by remember { mutableStateOf(GbcaPrefs.isRaLeaderboardIndicators()) }
    var notifPos by remember { mutableStateOf(GbcaPrefs.getRaNotifPosition()) }
    var notifStyle by remember { mutableStateOf(GbcaPrefs.getRaNotifStyle()) }
    var notifSound by remember { mutableStateOf(GbcaPrefs.getRaNotifSound()) }
    var pendingCount by remember { mutableIntStateOf(GbcaPrefs.getRaPendingQueueCount()) }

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
                    GbcaPrefs.setRaEnabled(it)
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
                            GbcaPrefs.setRaHardcore(wantsHardcore)
                            if (wantsHardcore) {
                                richPresence = true
                                GbcaPrefs.setRaRichPresence(true)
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
                            GbcaPrefs.setRaRichPresence(it)
                        },
                    )
                }

                StormDsSwitchPreferenceCard(
                    title = stringResource(R.string.ra_unofficial),
                    summary = stringResource(R.string.ra_unofficial_sub),
                    checked = unofficial,
                    onCheckedChange = {
                        unofficial = it
                        GbcaPrefs.setRaUnofficial(it)
                    },
                )

                StormDsSwitchPreferenceCard(
                    title = stringResource(R.string.ra_encore),
                    summary = stringResource(R.string.ra_encore_sub),
                    checked = encore,
                    onCheckedChange = {
                        encore = it
                        GbcaPrefs.setRaEncore(it)
                    },
                )

                StormDsSwitchPreferenceCard(
                    title = stringResource(R.string.ra_offline_casual),
                    summary = stringResource(R.string.ra_offline_casual_sub),
                    checked = offlineSoftcore,
                    onCheckedChange = {
                        offlineSoftcore = it
                        GbcaPrefs.setRaOfflineSoftcore(it)
                    },
                )

                StormDsSwitchPreferenceCard(
                    title = stringResource(R.string.ra_challenge_ind),
                    checked = challengeInd,
                    onCheckedChange = {
                        challengeInd = it
                        GbcaPrefs.setRaChallengeIndicators(it)
                    },
                )

                StormDsSwitchPreferenceCard(
                    title = stringResource(R.string.ra_progress_ind),
                    checked = progressInd,
                    onCheckedChange = {
                        progressInd = it
                        GbcaPrefs.setRaProgressIndicators(it)
                    },
                )

                StormDsSwitchPreferenceCard(
                    title = stringResource(R.string.ra_lb_ind),
                    checked = leaderboardInd,
                    onCheckedChange = {
                        leaderboardInd = it
                        GbcaPrefs.setRaLeaderboardIndicators(it)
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
                    pendingCount = GbcaPrefs.getRaPendingQueueCount()
                    val msg = if (synced > 0) {
                        context.getString(R.string.ra_synced_pending_fmt, synced)
                    } else {
                        context.getString(R.string.ra_sync_all_synced)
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
            existingUsername = GbcaPrefs.getRaUsername(),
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
                GbcaPrefs.clearRaAccount()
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
                GbcaPrefs.setRaNotifPosition(chosen)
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
                GbcaPrefs.setRaNotifStyle(chosen)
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
                GbcaPrefs.setRaNotifSound(chosen)
            },
            onDismiss = { showSoundChoice = false },
        )
    }
}

@Composable
private fun RetroAchievementsProfileCard(
    profile: RaUserProfile,
    modifier: Modifier = Modifier,
) {
    val colors = watermelon
    val shape = RoundedCornerShape(15.dp)
    val numberFormat = remember { NumberFormat.getIntegerInstance() }
    val avatarData = profile.avatarUrl.ifBlank {
        "https://media.retroachievements.org/UserPic/${profile.username}.png"
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surface2)
            .border(1.dp, WatermelonColors.gold.copy(alpha = 0.35f), shape),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(WatermelonColors.gold.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center,
            ) {
                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(avatarData)
                        .crossfade(true)
                        .build(),
                    contentDescription = profile.username,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            Column(Modifier.padding(start = 13.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.EmojiEvents,
                        contentDescription = null,
                        tint = WatermelonColors.gold,
                        modifier = Modifier.size(12.dp),
                    )
                    Text(
                        text = stringResource(R.string.ra_welcome_eyebrow),
                        color = WatermelonColors.gold,
                        fontFamily = WatermelonMono,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                        modifier = Modifier.padding(start = 5.dp),
                    )
                }
                Text(
                    text = profile.username,
                    color = colors.text,
                    fontFamily = SpaceGrotesk,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp),
                )
                Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    ScorePill(
                        text = "${stringResource(R.string.ra_mode_hardcore)} ${numberFormat.format(profile.points)}",
                        accent = WatermelonColors.gold,
                    )
                    Box(Modifier.padding(start = 6.dp)) {
                        ScorePill(
                            text = "${stringResource(R.string.ra_mode_casual)} ${numberFormat.format(profile.softcorePoints)}",
                            accent = colors.green,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ScorePill(text: String, accent: Color) {
    Text(
        text = text,
        color = accent,
        fontFamily = Manrope,
        fontSize = 10.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.4.sp,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(accent.copy(alpha = 0.14f))
            .padding(horizontal = 7.dp, vertical = 3.dp),
    )
}

@Composable
private fun ConnectionDiagnosticRow(
    label: String,
    value: String,
    statusIcon: ImageVector,
    statusColor: Color,
) {
    val colors = watermelon
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.surface2)
            .border(1.dp, colors.line, RoundedCornerShape(12.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Icon(
            imageVector = statusIcon,
            contentDescription = null,
            tint = statusColor,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                color = colors.text2,
                fontFamily = SpaceGrotesk,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = value,
                color = colors.text,
                fontFamily = SpaceGrotesk,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

@Composable
fun RetroAchievementsLoginModal(
    existingUsername: String?,
    onLoginSuccess: (RaUserProfile) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = watermelon
    val scope = rememberCoroutineScope()
    var username by rememberSaveable { mutableStateOf(existingUsername.orEmpty()) }
    var password by rememberSaveable { mutableStateOf("") }
    var passwordVisible by rememberSaveable { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    StormDsDialogScaffold(
        onDismiss = onDismiss,
        title = stringResource(R.string.ra_login_title),
        subtitle = stringResource(R.string.ra_enable_sub),
        icon = Icons.Filled.EmojiEvents,
        iconTint = colors.green,
        maxWidth = 440.dp,
        maxHeightFraction = 0.85f,
        fillHeight = false,
        showBottomBackButton = true,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.ra_username),
                    color = colors.text2,
                    fontFamily = SpaceGrotesk,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.surface2)
                        .border(
                            width = 1.2.dp,
                            color = if (username.isNotEmpty()) colors.green.copy(alpha = 0.65f) else colors.line,
                            shape = RoundedCornerShape(12.dp),
                        )
                        .padding(horizontal = 14.dp, vertical = 13.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Person,
                        contentDescription = null,
                        tint = colors.green,
                        modifier = Modifier.size(19.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (username.isEmpty()) {
                            Text(
                                text = stringResource(R.string.ra_username),
                                color = colors.text3,
                                fontFamily = SpaceGrotesk,
                                fontSize = 14.5.sp,
                            )
                        }
                        BasicTextField(
                            value = username,
                            onValueChange = { username = it },
                            textStyle = TextStyle(
                                color = colors.text,
                                fontFamily = SpaceGrotesk,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                            ),
                            cursorBrush = SolidColor(colors.green),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.ra_password),
                    color = colors.text2,
                    fontFamily = SpaceGrotesk,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.surface2)
                        .border(
                            width = 1.2.dp,
                            color = if (password.isNotEmpty()) colors.green.copy(alpha = 0.65f) else colors.line,
                            shape = RoundedCornerShape(12.dp),
                        )
                        .padding(horizontal = 14.dp, vertical = 13.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = null,
                        tint = colors.green,
                        modifier = Modifier.size(19.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (password.isEmpty()) {
                            Text(
                                text = stringResource(R.string.ra_password),
                                color = colors.text3,
                                fontFamily = SpaceGrotesk,
                                fontSize = 14.5.sp,
                            )
                        }
                        BasicTextField(
                            value = password,
                            onValueChange = { password = it },
                            textStyle = TextStyle(
                                color = colors.text,
                                fontFamily = SpaceGrotesk,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                            ),
                            cursorBrush = SolidColor(colors.green),
                            singleLine = true,
                            visualTransformation = if (passwordVisible) {
                                VisualTransformation.None
                            } else {
                                PasswordVisualTransformation()
                            },
                            keyboardOptions = KeyboardOptions(
                                autoCorrectEnabled = false,
                                keyboardType = KeyboardType.Password,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Icon(
                        imageVector = if (passwordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                        contentDescription = null,
                        tint = colors.text3,
                        modifier = Modifier
                            .size(20.dp)
                            .clickable { passwordVisible = !passwordVisible },
                    )
                }
            }

            if (!errorMsg.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.red.copy(alpha = 0.14f))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = errorMsg!!,
                        color = colors.red,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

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
                        .clickable { onDismiss() }
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.cancel),
                        color = colors.text2,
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
                        .background(if (busy) colors.surface2 else colors.green)
                        .clickable(enabled = !busy) {
                            scope.launch {
                                busy = true
                                errorMsg = null
                                val res = RetroAchievementsClient.login(username.trim(), password)
                                busy = false
                                if (res.success) {
                                    onLoginSuccess(res.profile)
                                } else {
                                    errorMsg = res.error
                                }
                            }
                        }
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (busy) {
                        CircularProgressIndicator(
                            color = colors.green,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp),
                        )
                    } else {
                        Text(
                            text = stringResource(R.string.ra_sign_in),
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

@Composable
fun RetroAchievementsAccountDialog(
    onHardcoreChanged: ((Boolean) -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val profile = RetroAchievementsClient.getCachedProfile()
    val subtitle = if (profile.connected) {
        stringResource(R.string.ra_connected_as, profile.username)
    } else {
        stringResource(R.string.ra_not_connected)
    }

    StormDsDialogScaffold(
        onDismiss = onDismiss,
        title = "RetroAchievements",
        subtitle = subtitle,
        icon = Icons.Filled.EmojiEvents,
        iconTint = WatermelonColors.gold,
        maxWidth = 760.dp,
        maxHeightFraction = 0.85f,
        showBottomBackButton = true,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(vertical = 12.dp),
        ) {
            RetroAchievementsSettingsContent(onHardcoreChanged = onHardcoreChanged)
        }
    }
}

private enum class RaTypeFilter(val labelRes: Int) {
    ALL(R.string.ra_tab_all),
    CORE(R.string.ra_filter_core),
    LEADERBOARDS(R.string.ra_tab_leaderboards),
    UNOFFICIAL(R.string.rom_ra_type_unofficial),
}

private enum class RaStateFilter(val labelRes: Int) {
    ALL(R.string.ra_tab_all),
    UNLOCKED(R.string.ra_tab_unlocked),
    LOCKED(R.string.ra_tab_locked),
}

@Composable
fun WatermelonAchievementList(
    session: RaGameSession,
    modifier: Modifier = Modifier,
    raHardcoreActive: Boolean = GbcaPrefs.isRaHardcore(),
    primedIds: Set<Int> = emptySet(),
    measuredMap: Map<Int, RaMeasuredProgress> = emptyMap(),
    onAchievementSelected: (RaAchievementBadge) -> Unit,
    onOpenWeb: (() -> Unit)? = null,
    onBackHandlingChanged: ((() -> Unit)?) -> Unit = {},
) {
    val colors = watermelon
    val scope = rememberCoroutineScope()

    var selectedTypeFilter by rememberSaveable { mutableStateOf(RaTypeFilter.ALL) }
    var selectedStateFilter by rememberSaveable { mutableStateOf(RaStateFilter.ALL) }
    var missableOnly by rememberSaveable { mutableStateOf(false) }

    var selectedLb by remember { mutableStateOf<RaLeaderboard?>(null) }
    var lbEntries by remember { mutableStateOf<List<RaLeaderboardEntry>>(emptyList()) }
    var lbLoading by remember { mutableStateOf(false) }

    BackHandler(enabled = selectedLb != null) {
        selectedLb = null
    }
    DisposableEffect(selectedLb) {
        onBackHandlingChanged(if (selectedLb != null) ({ selectedLb = null }) else null)
        onDispose { onBackHandlingChanged(null) }
    }

    val activeLb = selectedLb
    if (activeLb != null) {
        Column(modifier = modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { selectedLb = null }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.back),
                        tint = colors.text,
                    )
                }
                Spacer(Modifier.width(4.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = activeLb.title,
                        color = colors.text,
                        fontFamily = SpaceGrotesk,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (activeLb.description.isNotBlank()) {
                        Text(
                            text = activeLb.description,
                            color = colors.text3,
                            fontSize = 11.5.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (onOpenWeb != null) {
                    IconButton(onClick = onOpenWeb) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = stringResource(R.string.ra_open_web),
                            tint = colors.green,
                        )
                    }
                }
            }
            Divider(color = colors.line)
            if (lbLoading) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = colors.green)
                }
            } else if (lbEntries.isEmpty()) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.ra_no_leaderboards), color = colors.text2, fontSize = 13.sp)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(lbEntries) { entry ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.surface2)
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "#${entry.rank}",
                                color = WatermelonColors.gold,
                                fontFamily = WatermelonMono,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                modifier = Modifier.width(44.dp),
                            )
                            Text(
                                text = entry.user,
                                color = colors.text,
                                fontFamily = SpaceGrotesk,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = entry.scoreFormatted,
                                color = colors.green,
                                fontFamily = WatermelonMono,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                            )
                        }
                    }
                }
            }
        }
        return
    }

    val availableTypeFilters = remember(session) {
        buildList {
            add(RaTypeFilter.ALL)
            add(RaTypeFilter.CORE)
            if (session.leaderboards.isNotEmpty()) {
                add(RaTypeFilter.LEADERBOARDS)
            }
            if (session.achievements.any { it.isUnofficial }) {
                add(RaTypeFilter.UNOFFICIAL)
            }
        }
    }
    LaunchedEffect(availableTypeFilters) {
        if (selectedTypeFilter !in availableTypeFilters) {
            selectedTypeFilter = RaTypeFilter.ALL
        }
    }

    val filteredAchievements = remember(session.achievements, selectedTypeFilter, selectedStateFilter, missableOnly) {
        if (selectedTypeFilter == RaTypeFilter.LEADERBOARDS) {
            emptyList()
        } else {
            session.achievements.filter { ach ->
                val unlocked = ach.unlocked || ach.unlockedCasual || ach.unlockedHardcore
                val stateOk = when (selectedStateFilter) {
                    RaStateFilter.ALL -> true
                    RaStateFilter.UNLOCKED -> unlocked
                    RaStateFilter.LOCKED -> !unlocked
                }
                val typeOk = when (selectedTypeFilter) {
                    RaTypeFilter.ALL -> true
                    RaTypeFilter.CORE -> !ach.isUnofficial
                    RaTypeFilter.UNOFFICIAL -> ach.isUnofficial
                    RaTypeFilter.LEADERBOARDS -> false
                }
                val missOk = !missableOnly || ach.type.equals("missable", ignoreCase = true)
                stateOk && typeOk && missOk
            }
        }
    }

    val primingBucket = remember(filteredAchievements, primedIds) {
        filteredAchievements.filter { ach ->
            val unlocked = ach.unlocked || ach.unlockedCasual || ach.unlockedHardcore
            !unlocked && primedIds.contains(ach.id)
        }
    }
    val unlockedBucket = remember(filteredAchievements) {
        filteredAchievements.filter { it.unlocked || it.unlockedCasual || it.unlockedHardcore }
    }
    val lockedBucket = remember(filteredAchievements, primedIds) {
        filteredAchievements.filter { ach ->
            val unlocked = ach.unlocked || ach.unlockedCasual || ach.unlockedHardcore
            !unlocked && !primedIds.contains(ach.id)
        }
    }
    val showLeaderboards = session.leaderboards.isNotEmpty() &&
        (selectedTypeFilter == RaTypeFilter.LEADERBOARDS || (selectedTypeFilter == RaTypeFilter.ALL && session.achievements.isEmpty()))

    Column(modifier = modifier.fillMaxSize()) {
        AchievementsHeader(
            session = session,
            raHardcoreActive = raHardcoreActive,
            typeFilter = selectedTypeFilter,
            availableTypeFilters = availableTypeFilters,
            onTypeFilterChanged = { selectedTypeFilter = it },
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 24.dp),
        ) {
            if (selectedTypeFilter != RaTypeFilter.LEADERBOARDS) {
                item(key = "state_filters") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                    ) {
                        ConsoleChipRow(
                            options = RaStateFilter.entries,
                            selected = selectedStateFilter,
                            onSelected = { selectedStateFilter = it },
                            label = { stringResource(it.labelRes) },
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Spacer(Modifier.width(5.dp))
                        MissableToggleChip(
                            active = missableOnly,
                            onToggle = { missableOnly = !missableOnly },
                        )
                    }
                }
            }

            if (filteredAchievements.isEmpty() && !showLeaderboards) {
                item(key = "empty_filtered") {
                    Text(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 28.dp),
                        text = stringResource(R.string.ra_not_found_title),
                        textAlign = TextAlign.Center,
                        color = colors.text3,
                        fontFamily = Manrope,
                        fontSize = 13.sp,
                    )
                }
            }

            if (primingBucket.isNotEmpty()) {
                item(key = "bucket_priming") {
                    BucketLabel(stringResource(R.string.ra_bucket_priming))
                }
                items(primingBucket, key = { "prime_${it.id}" }) { ach ->
                    WatermelonAchievementCard(
                        achievement = ach,
                        measured = measuredMap[ach.id],
                        onClick = { onAchievementSelected(ach) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                    )
                }
            }

            if (unlockedBucket.isNotEmpty()) {
                item(key = "bucket_unlocked") {
                    BucketLabel(stringResource(R.string.ra_tab_unlocked))
                }
                items(unlockedBucket, key = { "unl_${it.id}" }) { ach ->
                    WatermelonAchievementCard(
                        achievement = ach,
                        measured = measuredMap[ach.id],
                        onClick = { onAchievementSelected(ach) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                    )
                }
            }

            if (lockedBucket.isNotEmpty()) {
                item(key = "bucket_locked") {
                    BucketLabel(stringResource(R.string.ra_tab_locked))
                }
                items(lockedBucket, key = { "loc_${it.id}" }) { ach ->
                    WatermelonAchievementCard(
                        achievement = ach,
                        measured = measuredMap[ach.id],
                        onClick = { onAchievementSelected(ach) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                    )
                }
            }

            if (showLeaderboards) {
                item(key = "bucket_leaderboards") {
                    BucketLabel(stringResource(R.string.ra_tab_leaderboards))
                }
                items(session.leaderboards, key = { "lb_${it.id}" }) { lb ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .background(colors.surface2)
                            .clickable {
                                selectedLb = lb
                                lbEntries = emptyList()
                                lbLoading = true
                                scope.launch {
                                    lbEntries = RetroAchievementsClient.fetchLeaderboardEntries(lb.id)
                                    lbLoading = false
                                }
                            }
                            .padding(horizontal = 13.dp, vertical = 11.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.surface3)
                                .border(1.dp, colors.line, RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Leaderboard,
                                contentDescription = null,
                                tint = WatermelonColors.gold,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = lb.title,
                                color = colors.text,
                                fontFamily = SpaceGrotesk,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (lb.description.isNotBlank()) {
                                Text(
                                    text = lb.description,
                                    color = colors.text3,
                                    fontSize = 11.5.sp,
                                    lineHeight = 16.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(top = 2.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AchievementsHeader(
    session: RaGameSession,
    raHardcoreActive: Boolean,
    typeFilter: RaTypeFilter,
    availableTypeFilters: List<RaTypeFilter>,
    onTypeFilterChanged: (RaTypeFilter) -> Unit,
) {
    val colors = watermelon
    val softcoreColor = Color(0xFF38BDF8)
    val hardcoreColor = Color(0xFFFBBF24)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        ConsoleChipRow(
            options = availableTypeFilters,
            selected = typeFilter,
            onSelected = onTypeFilterChanged,
            label = { stringResource(it.labelRes) },
            modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
        )
        Box(Modifier.fillMaxWidth().height(1.dp).background(colors.line))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Softcore Metric Card
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.surface)
                    .border(
                        1.dp,
                        if (!raHardcoreActive) softcoreColor.copy(alpha = 0.45f) else colors.line,
                        RoundedCornerShape(10.dp),
                    )
                    .padding(horizontal = 10.dp, vertical = 7.dp),
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(softcoreColor),
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = stringResource(R.string.ra_mode_softcore),
                            fontFamily = SpaceGrotesk,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = softcoreColor,
                        )
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = "${session.unlockedCount}/${session.totalCount}",
                            fontFamily = WatermelonMono,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.text,
                        )
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = "${stringResource(R.string.unit_pts_fmt, session.earnedPoints)} (${session.completionPercent}%)",
                        fontFamily = WatermelonMono,
                        fontSize = 9.sp,
                        color = colors.text3,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // Hardcore 2x Metric Card
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.surface)
                    .border(
                        1.dp,
                        if (raHardcoreActive || session.hardcoreUnlockedCount > 0) hardcoreColor.copy(alpha = 0.60f) else colors.line,
                        RoundedCornerShape(10.dp),
                    )
                    .padding(horizontal = 10.dp, vertical = 7.dp),
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(hardcoreColor),
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = "${stringResource(R.string.ra_mode_hardcore)} 2x",
                            fontFamily = SpaceGrotesk,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = hardcoreColor,
                        )
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = "${session.hardcoreUnlockedCount}/${session.totalCount}",
                            fontFamily = WatermelonMono,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.text,
                        )
                    }
                    Spacer(Modifier.height(3.dp))
                    val hcPts = session.hardcoreEarnedPoints * 2
                    Text(
                        text = "${stringResource(R.string.unit_pts_fmt, hcPts)} (${session.hardcorePercent}%)",
                        fontFamily = WatermelonMono,
                        fontSize = 9.sp,
                        color = if (session.hardcoreUnlockedCount > 0) hardcoreColor else colors.text3,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        Divider(color = colors.line)
    }
}

@Composable
private fun BucketLabel(text: String) {
    val colors = watermelon
    Text(
        text = text.uppercase(),
        color = colors.text3,
        fontFamily = WatermelonMono,
        fontSize = 9.5.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.8.sp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 2.dp, top = 15.dp, bottom = 8.dp),
    )
}

@Composable
private fun <T> ConsoleChipRow(
    options: List<T>,
    selected: T,
    onSelected: (T) -> Unit,
    label: @Composable (T) -> String,
    modifier: Modifier = Modifier,
) {
    val colors = watermelon
    LazyRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        items(options) { option ->
            val isSelected = option == selected
            Text(
                text = label(option),
                color = if (isSelected) Color.White else colors.text3,
                fontFamily = WatermelonMono,
                fontSize = 8.5.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.4.sp,
                maxLines = 1,
                modifier = Modifier
                    .clip(RoundedCornerShape(13.dp))
                    .background(if (isSelected) colors.red else colors.surface2)
                    .clickable { onSelected(option) }
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            )
        }
    }
}

@Composable
private fun MissableToggleChip(active: Boolean, onToggle: () -> Unit) {
    val colors = watermelon
    val gold = Color(0xFFFACC15)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(13.dp))
            .background(if (active) gold else colors.surface2)
            .clickable(onClick = onToggle)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Icon(
            imageVector = Icons.Filled.Warning,
            contentDescription = null,
            tint = if (active) Color.Black else gold,
            modifier = Modifier.size(11.dp),
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = stringResource(R.string.ra_tab_missable),
            color = if (active) Color.Black else colors.text3,
            fontFamily = WatermelonMono,
            fontSize = 8.5.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.4.sp,
            maxLines = 1,
        )
    }
}

@Composable
fun WatermelonAchievementCard(
    achievement: RaAchievementBadge,
    measured: RaMeasuredProgress? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = watermelon
    val unlocked = achievement.unlocked || achievement.unlockedCasual || achievement.unlockedHardcore
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val shape = RoundedCornerShape(13.dp)

    Row(
        modifier = modifier
            .clip(shape)
            .background(if (isFocused) colors.surface3 else colors.surface2)
            .let { if (isFocused) it.border(2.dp, colors.red, shape) else it }
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 11.dp),
    ) {
        AchievementBadgeBox(
            badgeUrl = achievement.badgeUrl,
            unlocked = unlocked,
            size = 42.dp,
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = achievement.title,
                    color = if (unlocked) colors.text else colors.text2,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (achievement.isUnofficial) {
                    Spacer(Modifier.width(8.dp))
                    UnofficialBadge()
                }
                if (achievement.type.equals("missable", ignoreCase = true)) {
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Filled.Warning,
                        contentDescription = stringResource(R.string.ra_tab_missable),
                        tint = WatermelonColors.gold,
                        modifier = Modifier.size(13.dp),
                    )
                }
            }
            Text(
                text = achievement.description,
                color = colors.text3,
                fontSize = 11.5.sp,
                lineHeight = 16.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp),
            )
            if (!unlocked && measured != null && measured.target > 0L) {
                val frac = (measured.value.toFloat() / measured.target.toFloat()).coerceIn(0f, 1f)
                val progressText = measured.formatted.ifBlank { "${measured.value}/${measured.target}" }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(top = 7.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(colors.surface3),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(frac)
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(colors.green),
                        )
                    }
                    Spacer(Modifier.width(9.dp))
                    Text(
                        text = progressText,
                        color = colors.text3,
                        fontFamily = WatermelonMono,
                        fontSize = 9.sp,
                    )
                }
            }
        }
        Spacer(Modifier.width(10.dp))
        Text(
            text = achievement.points.toString(),
            color = WatermelonColors.gold,
            fontFamily = WatermelonMono,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun UnofficialBadge() {
    Text(
        text = stringResource(R.string.ra_unofficial_short).uppercase(),
        color = WatermelonColors.gold,
        fontFamily = WatermelonMono,
        fontSize = 7.5.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.5.sp,
        modifier = Modifier
            .border(1.dp, WatermelonColors.gold, RoundedCornerShape(4.dp))
            .padding(horizontal = 5.dp, vertical = 1.dp),
    )
}

@Composable
private fun AchievementBadgeBox(
    badgeUrl: String,
    unlocked: Boolean,
    size: Dp,
) {
    val colors = watermelon
    val shape = RoundedCornerShape((size.value * 0.24f).dp)
    Box(
        modifier = Modifier
            .size(size)
            .clip(shape)
            .background(colors.surface3)
            .border(1.dp, colors.line, shape),
        contentAlignment = Alignment.Center,
    ) {
        if (badgeUrl.isNotBlank()) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(badgeUrl)
                    .crossfade(true)
                    .build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Icon(
                imageVector = if (unlocked) Icons.Filled.EmojiEvents else Icons.Filled.Lock,
                contentDescription = null,
                tint = if (unlocked) WatermelonColors.gold else colors.text3,
                modifier = Modifier.size(size * 0.5f),
            )
        }
    }
}

@Composable
fun AchievementDetailOverlay(
    achievement: RaAchievementBadge,
    measured: RaMeasuredProgress? = null,
    onClose: () -> Unit,
) {
    val colors = watermelon
    val unlocked = achievement.unlocked || achievement.unlockedCasual || achievement.unlockedHardcore

    BackHandler { onClose() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xE6080709))
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown && (event.key == Key.ButtonB || event.key == Key.Back)) {
                    onClose()
                    true
                } else {
                    false
                }
            }
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onClose() },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .padding(24.dp)
                .widthIn(max = 400.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(colors.surface)
                .border(1.dp, colors.line, RoundedCornerShape(18.dp))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                .padding(horizontal = 22.dp, vertical = 22.dp),
        ) {
            AchievementBadgeBox(
                badgeUrl = achievement.badgeUrl,
                unlocked = unlocked,
                size = 84.dp,
            )
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = achievement.title,
                    color = colors.text,
                    fontFamily = SpaceGrotesk,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (achievement.isUnofficial) {
                    Spacer(Modifier.width(8.dp))
                    UnofficialBadge()
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                val statusText = stringResource(if (unlocked) R.string.ra_tab_unlocked else R.string.ra_tab_locked)
                Box(
                    Modifier
                        .size(7.dp)
                        .clip(RoundedCornerShape(50))
                        .background(if (unlocked) colors.green else colors.text3),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = statusText.uppercase(),
                    color = if (unlocked) colors.green else colors.text3,
                    fontFamily = WatermelonMono,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.6.sp,
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "- ${achievement.points}",
                    color = WatermelonColors.gold,
                    fontFamily = WatermelonMono,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.ra_points).uppercase(),
                    color = WatermelonColors.gold,
                    fontFamily = WatermelonMono,
                    fontSize = 8.sp,
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = achievement.description,
                color = colors.text2,
                fontSize = 13.sp,
                lineHeight = 19.sp,
                textAlign = TextAlign.Center,
            )
            if (!unlocked && measured != null && measured.target > 0L) {
                val frac = (measured.value.toFloat() / measured.target.toFloat()).coerceIn(0f, 1f)
                val progressText = measured.formatted.ifBlank { "${measured.value}/${measured.target}" }
                Spacer(Modifier.height(16.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(colors.surface2),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(frac)
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(colors.green),
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = progressText,
                        color = colors.text3,
                        fontFamily = WatermelonMono,
                        fontSize = 10.sp,
                    )
                }
            }
            if (achievement.type.equals("missable", ignoreCase = true)) {
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Warning,
                        contentDescription = null,
                        tint = WatermelonColors.gold,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.ra_tab_missable),
                        color = colors.text3,
                        fontSize = 11.sp,
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            GamepadHintsFooter(
                hints = listOf(GamepadHint("B", stringResource(R.string.back))),
                showTopBorder = false,
            )
        }
    }
}

@Composable
fun GameAchievementsDialog(
    gameTitleFallback: String,
    session: RaGameSession?,
    isLoading: Boolean = false,
    raHardcoreActive: Boolean = GbcaPrefs.isRaHardcore(),
    richPresenceText: String = "",
    primedIds: Set<Int> = emptySet(),
    measuredMap: Map<Int, RaMeasuredProgress> = emptyMap(),
    onToggleHardcoreMode: ((Boolean) -> Unit)? = null,
    onOpenLogin: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val colors = watermelon
    val context = LocalContext.current
    val isLoggedIn = GbcaPrefs.getRaUsername().isNotBlank() && GbcaPrefs.getRaToken().isNotBlank()

    var detailAchievement by remember { mutableStateOf<RaAchievementBadge?>(null) }
    var closeSelectedLeaderboard by remember { mutableStateOf<(() -> Unit)?>(null) }
    val handleBack: () -> Unit = {
        when {
            detailAchievement != null -> detailAchievement = null
            closeSelectedLeaderboard != null -> closeSelectedLeaderboard?.invoke()
            else -> onDismiss()
        }
    }

    @Suppress("UNUSED_PARAMETER") val unusedGameTitleFallback = gameTitleFallback
    @Suppress("UNUSED_PARAMETER") val unusedRichPresenceText = richPresenceText
    @Suppress("UNUSED_PARAMETER") val unusedRaHardcoreActive = raHardcoreActive
    @Suppress("UNUSED_PARAMETER") val unusedOnToggleHardcore = onToggleHardcoreMode

    Dialog(
        onDismissRequest = handleBack,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        StormDialogImmersiveEffect()
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = if (colors.isDark) 0.82f else 0.65f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                ),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .widthIn(max = 760.dp)
                    .fillMaxWidth()
                    .stormTopSystemBarPadding()
                    .stormHorizontalSafePadding()
                    .padding(bottom = 16.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    ),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .fillMaxHeight(0.85f)
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(colors.surface)
                        .border(1.dp, colors.line, RoundedCornerShape(20.dp)),
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 12.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.EmojiEvents,
                                contentDescription = null,
                                tint = colors.green,
                                modifier = Modifier.size(22.dp),
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.v870_ra_achievements_title),
                                    color = colors.text,
                                    fontFamily = SpaceGrotesk,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "RetroAchievements",
                                    color = colors.text3,
                                    fontSize = 10.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(colors.surface2)
                                    .border(1.dp, colors.green.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                                    .clickable(onClick = onDismiss)
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Filled.PlayArrow,
                                        contentDescription = stringResource(R.string.pause_resume),
                                        tint = colors.green,
                                        modifier = Modifier.size(15.dp),
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = stringResource(R.string.v870_overlay_resume_game),
                                        color = colors.green,
                                        fontFamily = SpaceGrotesk,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                        Box(Modifier.fillMaxWidth().height(1.dp).background(colors.line))

                        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            when {
                                isLoading -> {
                                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            CircularProgressIndicator(color = colors.green)
                                            Spacer(Modifier.height(10.dp))
                                            Text(stringResource(R.string.ra_loading), color = colors.text, fontSize = 13.sp)
                                        }
                                    }
                                }
                                !isLoggedIn -> {
                                    Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            Text(
                                                text = stringResource(R.string.ra_not_connected),
                                                color = colors.text,
                                                fontFamily = SpaceGrotesk,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 15.sp,
                                            )
                                            Text(
                                                text = stringResource(R.string.ra_enable_sub),
                                                color = colors.text2,
                                                fontSize = 12.5.sp,
                                                textAlign = TextAlign.Center,
                                            )
                                            if (onOpenLogin != null) {
                                                val onAccent = if (colors.green.luminance() > 0.45f) Color(0xFF0B0F14) else Color.White
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(10.dp))
                                                        .background(colors.green)
                                                        .clickable { onOpenLogin() }
                                                        .padding(horizontal = 18.dp, vertical = 10.dp),
                                                ) {
                                                    Text(
                                                        text = stringResource(R.string.ra_sign_in),
                                                        color = onAccent,
                                                        fontFamily = SpaceGrotesk,
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 13.sp,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                session == null -> {
                                    Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Text(
                                                text = stringResource(R.string.ra_not_found_title),
                                                color = colors.text,
                                                fontFamily = SpaceGrotesk,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 14.sp,
                                            )
                                            Text(
                                                text = stringResource(R.string.ra_not_found_desc),
                                                color = colors.text2,
                                                fontSize = 12.sp,
                                                textAlign = TextAlign.Center,
                                            )
                                        }
                                    }
                                }
                                else -> {
                                    WatermelonAchievementList(
                                        session = session,
                                        modifier = Modifier.fillMaxSize(),
                                        raHardcoreActive = raHardcoreActive,
                                        primedIds = primedIds,
                                        measuredMap = measuredMap,
                                        onAchievementSelected = { detailAchievement = it },
                                        onOpenWeb = {
                                            runCatching {
                                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(session.webUrl)))
                                            }
                                        },
                                        onBackHandlingChanged = { closeSelectedLeaderboard = it },
                                    )
                                }
                            }

                            detailAchievement?.let { ach ->
                                AchievementDetailOverlay(
                                    achievement = ach,
                                    measured = measuredMap[ach.id],
                                    onClose = { detailAchievement = null },
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                UnifiedBackButton(onClick = handleBack)
            }
        }
    }
}

@Composable
fun WatermelonRaCard(
    modifier: Modifier = Modifier,
    iconUrl: String?,
    iconShape: Shape = RoundedCornerShape(10.dp),
    eyebrowIcon: ImageVector = Icons.Filled.EmojiEvents,
    eyebrow: String,
    title: String,
    subtitle: String = "",
    subtitleMaxLines: Int = 1,
    accent: Color = WatermelonColors.gold,
    isCompact: Boolean = false,
) {
    val colors = DarkWatermelonColors
    if (isCompact) {
        val compactShape = RoundedCornerShape(10.dp)
        Box(
            modifier = modifier
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .widthIn(max = 320.dp)
                .shadow(8.dp, compactShape)
                .clip(compactShape)
                .background(colors.surface2)
                .border(1.dp, accent.copy(alpha = 0.35f), compactShape),
        ) {
            Row(Modifier.padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (iconUrl.isNullOrBlank()) {
                    Box(
                        modifier = Modifier.size(30.dp).clip(iconShape).background(accent.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(eyebrowIcon, null, tint = accent, modifier = Modifier.size(17.dp))
                    }
                } else {
                    AsyncImage(
                        model = ImageRequest.Builder(LocalContext.current)
                            .data(iconUrl)
                            .crossfade(false)
                            .build(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(30.dp).clip(iconShape),
                    )
                }

                Text(
                    text = title,
                    color = colors.text,
                    fontFamily = SpaceGrotesk,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 8.dp, end = 4.dp),
                )
            }
        }
        return
    }
    val shape = RoundedCornerShape(15.dp)
    Box(
        modifier = modifier
            .padding(12.dp)
            .widthIn(max = 400.dp)
            .shadow(10.dp, shape)
            .clip(shape)
            .background(colors.surface2)
            .border(1.dp, accent.copy(alpha = 0.35f), shape),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (iconUrl.isNullOrBlank()) {
                Box(
                    modifier = Modifier.size(48.dp).clip(iconShape).background(accent.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(eyebrowIcon, null, tint = accent, modifier = Modifier.size(26.dp))
                }
            } else {
                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(iconUrl)
                        .crossfade(false)
                        .build(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(48.dp).clip(iconShape),
                )
            }

            Column(Modifier.padding(start = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(eyebrowIcon, null, tint = accent, modifier = Modifier.size(12.dp))
                    Text(
                        text = eyebrow,
                        color = accent,
                        fontFamily = WatermelonMono,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                        modifier = Modifier.padding(start = 5.dp),
                    )
                }
                Text(
                    text = title,
                    color = colors.text,
                    fontFamily = SpaceGrotesk,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp),
                )
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        color = colors.text2,
                        fontFamily = Manrope,
                        fontSize = 11.5.sp,
                        lineHeight = 15.sp,
                        maxLines = subtitleMaxLines,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
fun RaStartupSessionBanner(
    session: RaGameSession,
    hardcore: Boolean,
    modifier: Modifier = Modifier,
) {
    val accent = if (hardcore) WatermelonColors.gold else Color(0xFF38BDF8)
    val unlocked = if (hardcore) session.hardcoreUnlockedCount else session.unlockedCount
    val modeLabel = stringResource(if (hardcore) R.string.ra_banner_hardcore else R.string.ra_banner_casual)
    val isCompact = GbcaPrefs.getRaNotifStyle() == "compact"

    WatermelonRaCard(
        modifier = modifier,
        iconUrl = session.gameIconUrl,
        eyebrow = modeLabel.uppercase(),
        title = session.gameTitle,
        subtitle = "$unlocked / ${session.totalCount}",
        accent = accent,
        isCompact = isCompact,
    )
}

private enum class RaPopupStage {
    SHOW_ICON,
    SHOW_TITLE,
    SHOW_DESCRIPTION,
}

@Composable
fun RaUnlockToastCard(
    toast: RaUnlockToastData,
    modifier: Modifier = Modifier,
) {
    val colors = DarkWatermelonColors
    val ach = toast.achievement
    val isCompact = GbcaPrefs.getRaNotifStyle() == "compact"
    val badgeUrl = if (ach.badgeName.isNotBlank()) {
        "https://media.retroachievements.org/Badge/${ach.badgeName}.png"
    } else ""

    if (isCompact) {
        Box(
            modifier = modifier
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .shadow(8.dp, RoundedCornerShape(10.dp))
                .widthIn(max = 320.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(colors.surface2)
                .border(1.dp, WatermelonColors.gold.copy(alpha = 0.35f), RoundedCornerShape(10.dp)),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(colors.greenDim)
                        .border(1.dp, colors.green, RoundedCornerShape(7.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (badgeUrl.isNotBlank()) {
                        AsyncImage(
                            model = ImageRequest.Builder(LocalContext.current).data(badgeUrl).crossfade(false).build(),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(28.dp),
                        )
                    } else {
                        Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = WatermelonColors.gold, modifier = Modifier.size(16.dp))
                    }
                }
                Text(
                    text = ach.title,
                    color = colors.text,
                    fontFamily = SpaceGrotesk,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 8.dp).weight(1f, fill = false),
                )
                Text(
                    text = "+${ach.points}",
                    color = WatermelonColors.gold,
                    fontFamily = WatermelonMono,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(start = 8.dp, end = 2.dp),
                )
            }
        }
        return
    }

    var popupStage by remember(toast.key) { mutableStateOf(RaPopupStage.SHOW_ICON) }
    LaunchedEffect(toast.key) {
        delay(500)
        popupStage = RaPopupStage.SHOW_TITLE
        delay(2000)
        popupStage = RaPopupStage.SHOW_DESCRIPTION
    }

    Box(
        modifier = modifier
            .padding(16.dp)
            .shadow(12.dp, RoundedCornerShape(13.dp))
            .widthIn(max = 400.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(colors.surface2)
            .border(1.dp, WatermelonColors.gold.copy(alpha = 0.35f), RoundedCornerShape(13.dp)),
    ) {
        Row(
            modifier = Modifier.padding(8.dp).height(IntrinsicSize.Min),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.greenDim)
                    .border(1.dp, colors.green, RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center,
            ) {
                if (badgeUrl.isNotBlank()) {
                    AsyncImage(
                        model = ImageRequest.Builder(LocalContext.current).data(badgeUrl).crossfade(false).build(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(42.dp),
                    )
                } else {
                    Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = WatermelonColors.gold, modifier = Modifier.size(22.dp))
                }
            }

            AnimatedContent(
                modifier = Modifier.fillMaxHeight(),
                targetState = popupStage,
                transitionSpec = {
                    if (targetState == RaPopupStage.SHOW_TITLE) {
                        expandHorizontally(expandFrom = Alignment.Start) togetherWith fadeOut()
                    } else {
                        slideInVertically { it } + fadeIn() togetherWith slideOutVertically { -it } + fadeOut()
                    }
                },
                label = "ra_popup_stage",
            ) { stage ->
                when (stage) {
                    RaPopupStage.SHOW_ICON -> {
                        Box(Modifier.fillMaxHeight())
                    }
                    RaPopupStage.SHOW_TITLE -> {
                        Column(
                            modifier = Modifier.padding(start = 10.dp, end = 6.dp),
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Text(
                                text = stringResource(if (toast.hardcore) R.string.ra_unlock_hardcore else R.string.ra_unlock_casual).uppercase(),
                                color = WatermelonColors.gold,
                                fontFamily = WatermelonMono,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.8.sp,
                                maxLines = 1,
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = ach.title,
                                    color = colors.text,
                                    fontFamily = SpaceGrotesk,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                Text(
                                    text = "+${ach.points}",
                                    color = WatermelonColors.gold,
                                    fontFamily = WatermelonMono,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(start = 8.dp),
                                )
                            }
                        }
                    }
                    RaPopupStage.SHOW_DESCRIPTION -> {
                        Text(
                            modifier = Modifier.padding(start = 10.dp, end = 6.dp),
                            text = ach.description,
                            color = colors.text2,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun RaChallengeOverlayStrip(
    primed: List<RaAchievementBadge>,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier,
    ) {
        primed.take(4).forEach { ach ->
            val url = if (ach.badgeName.isNotBlank()) {
                "https://media.retroachievements.org/Badge/${ach.badgeName}.png"
            } else ""
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(Color(0xE00B101C))
                    .border(1.5.dp, Color(0xFFFACC15), RoundedCornerShape(9.dp)),
                contentAlignment = Alignment.Center,
            ) {
                if (url.isNotBlank()) {
                    AsyncImage(
                        model = ImageRequest.Builder(context).data(url).crossfade(true).build(),
                        contentDescription = ach.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(34.dp),
                    )
                } else {
                    Icon(Icons.Filled.Bolt, contentDescription = ach.title, tint = Color(0xFFFACC15), modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
fun RaMeasuredPill(
    text: String,
    modifier: Modifier = Modifier,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xE00A0E18))
            .border(1.dp, Color(0xFF38BDF8), RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 5.dp),
    ) {
        Icon(Icons.Filled.Shield, contentDescription = null, tint = Color(0xFF38BDF8), modifier = Modifier.size(14.dp))
        Text(
            text = text,
            color = Color.White,
            fontFamily = WatermelonMono,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun RaLeaderboardTrackerPill(
    lb: RaActiveLeaderboardData,
    modifier: Modifier = Modifier,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xE00A0E18))
            .border(1.dp, Color(0xFFFACC15), RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 5.dp),
    ) {
        Icon(Icons.Filled.Leaderboard, contentDescription = null, tint = Color(0xFFFACC15), modifier = Modifier.size(14.dp))
        Text(
            text = "${lb.title}: ${lb.scoreText}",
            color = Color(0xFFFACC15),
            fontFamily = WatermelonMono,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun RaSwitchToHardcoreConfirmDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    StormDsCompactConfirmDialog(
        onDismiss = onDismiss,
        onConfirm = onConfirm,
        title = stringResource(R.string.ra_switch_to_hardcore_title),
        message = stringResource(R.string.ra_switch_to_hardcore_msg),
        icon = Icons.Filled.Warning,
        iconTint = Color(0xFFFACC15),
        cancelLabel = stringResource(R.string.cancel),
        confirmLabel = stringResource(R.string.confirm),
        confirmColor = Color(0xFFFACC15),
        confirmTextColor = Color(0xFF05060A),
    )
}
