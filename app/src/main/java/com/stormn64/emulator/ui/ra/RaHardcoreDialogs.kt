package com.stormn64.emulator.ui.ra

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.pointer.pointerInput
import com.stormn64.emulator.ui.common.StormRequestInitialFocus
import com.stormn64.emulator.ui.common.stormGamepadTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.CircularProgressIndicator
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.stormn64.emulator.R
import com.stormn64.emulator.data.N64Prefs
import com.stormn64.emulator.data.RaAchievementBadge
import com.stormn64.emulator.data.RaGameSession
import com.stormn64.emulator.data.RaUserProfile
import com.stormn64.emulator.data.RetroAchievementsClient
import com.stormn64.emulator.ui.common.StormBackButtonBottomPadding
import com.stormn64.emulator.ui.common.StormBackButtonTopPadding
import com.stormn64.emulator.ui.common.StormDialogImmersiveEffect
import com.stormn64.emulator.ui.common.StormDsCompactConfirmDialog
import com.stormn64.emulator.ui.common.StormDsDialogScaffold
import com.stormn64.emulator.ui.common.UnifiedBackButton
import com.stormn64.emulator.ui.common.stormHorizontalSafePadding
import com.stormn64.emulator.ui.common.stormTopSystemBarPadding
import com.stormn64.emulator.ui.theme.SpaceGrotesk
import com.stormn64.emulator.ui.theme.WatermelonColors
import com.stormn64.emulator.ui.theme.watermelon
import kotlinx.coroutines.launch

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
    val userFocus = remember { FocusRequester() }; val passFocus = remember { FocusRequester() }
    StormRequestInitialFocus(userFocus)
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
                            modifier = Modifier.fillMaxWidth().stormGamepadTextField(userFocus, singleLine = true),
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
                            modifier = Modifier.fillMaxWidth().stormGamepadTextField(passFocus, singleLine = true),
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
                        text = errorMsg.orEmpty(),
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


@Composable
fun GameAchievementsDialog(
    gameTitleFallback: String,
    session: RaGameSession?,
    isLoading: Boolean = false,
    raHardcoreActive: Boolean = N64Prefs.isRaHardcore(),
    richPresenceText: String = "",
    primedIds: Set<Int> = emptySet(),
    measuredMap: Map<Int, RaMeasuredProgress> = emptyMap(),
    onToggleHardcoreMode: ((Boolean) -> Unit)? = null,
    onOpenLogin: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val colors = watermelon
    val context = LocalContext.current
    val isLoggedIn = N64Prefs.getRaUsername().isNotBlank() && N64Prefs.getRaToken().isNotBlank()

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
        val isLandscape = LocalConfiguration.current.screenWidthDp > LocalConfiguration.current.screenHeightDp
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = if (colors.isDark) 0.82f else 0.65f))
                .pointerInput(Unit) { detectTapGestures { onDismiss() } },
            contentAlignment = Alignment.BottomCenter,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .widthIn(max = 760.dp)
                    .fillMaxWidth()
                    .let { if (isLandscape) it.fillMaxHeight() else it }
                    .stormTopSystemBarPadding()
                    .stormHorizontalSafePadding()
                    .padding(top = if (isLandscape) 4.dp else 8.dp, bottom = StormBackButtonBottomPadding)
                    .pointerInput(Unit) { detectTapGestures { } },
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = isLandscape)
                        .let { if (isLandscape) it.fillMaxHeight() else it.fillMaxHeight(0.85f) }
                        .padding(horizontal = 12.dp, vertical = if (isLandscape) 2.dp else 4.dp)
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
                Spacer(Modifier.height(StormBackButtonTopPadding))
                UnifiedBackButton(onClick = handleBack)
            }
        }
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
