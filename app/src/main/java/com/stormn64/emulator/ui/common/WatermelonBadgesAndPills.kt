package com.stormn64.emulator.ui.common

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import android.view.ViewTreeObserver
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormn64.emulator.R
import com.stormn64.emulator.ui.theme.AppThemeManager
import com.stormn64.emulator.ui.theme.WatermelonMono
import com.stormn64.emulator.ui.theme.findComponentActivity
import com.stormn64.emulator.ui.theme.watermelon
import androidx.compose.ui.text.style.TextOverflow

data class GamepadHint(val button: String?, val label: String)

@Composable
fun GamepadHintsFooter(
    hints: List<GamepadHint>,
    modifier: Modifier = Modifier,
    showTopBorder: Boolean = true,
) {
    val colors = watermelon
    Column(modifier = modifier.fillMaxWidth()) {
        if (showTopBorder) {
            Box(Modifier.fillMaxWidth().height(1.dp).background(colors.line))
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
        ) {
            hints.forEach { hint ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (hint.button == null) {
                        Icon(
                            imageVector = Icons.Filled.SportsEsports,
                            contentDescription = null,
                            tint = colors.text3,
                            modifier = Modifier.size(15.dp),
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(17.dp)
                                .border(1.5.dp, colors.text3, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = hint.button,
                                color = colors.text3,
                                fontSize = 9.sp,
                                lineHeight = 9.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Text(
                        text = hint.label,
                        color = colors.text3,
                        fontFamily = WatermelonMono,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false).padding(start = 6.dp),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun stormTopSystemBarInsets(): WindowInsets =
    WindowInsets.statusBarsIgnoringVisibility
        .union(WindowInsets.statusBars)
        .union(WindowInsets.displayCutout.only(WindowInsetsSides.Top))

@Composable
fun stormBottomSystemBarInsets(): WindowInsets = WindowInsets.navigationBars.union(WindowInsets.displayCutout.only(WindowInsetsSides.Bottom))

@Composable
fun stormHorizontalSafeInsets(): WindowInsets =
    WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)

@Composable
fun stormAllSystemBarsInsets(): WindowInsets =
    stormTopSystemBarInsets()
        .union(stormBottomSystemBarInsets())
        .union(stormHorizontalSafeInsets())

fun Modifier.stormTopSystemBarPadding(): Modifier = composed {
    this.windowInsetsPadding(stormTopSystemBarInsets())
}

fun Modifier.stormBottomSystemBarPadding(): Modifier = composed {
    this.windowInsetsPadding(stormBottomSystemBarInsets())
}

fun Modifier.stormHorizontalSafePadding(): Modifier = composed {
    this.windowInsetsPadding(stormHorizontalSafeInsets())
}

fun Modifier.stormAllSystemBarsPadding(): Modifier = composed {
    this.windowInsetsPadding(stormAllSystemBarsInsets())
}

val StormBackButtonSize: Dp = 42.dp
val StormBackButtonLandscapeSize: Dp = 38.dp
val StormBackButtonIconSize: Dp = 19.dp
val StormBackButtonTopPadding: Dp = 4.dp
val StormBackButtonBottomPadding: Dp = 6.dp
val StormModalBackBarReservedHeight: Dp = StormBackButtonSize + StormBackButtonTopPadding + StormBackButtonBottomPadding

@Composable
fun stormBackButtonSize(): Dp {
    val cfg = LocalConfiguration.current
    return if (cfg.screenWidthDp > cfg.screenHeightDp) StormBackButtonLandscapeSize else StormBackButtonSize
}

@Composable
fun stormModalBackBarReservedHeight(): Dp =
    stormBackButtonSize() + StormBackButtonTopPadding + StormBackButtonBottomPadding

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StormDialogImmersiveEffect(onBack: (() -> Unit)? = null) {
    StormDialogGamepadInputEffect(onBack = onBack)
    val view = LocalView.current
    val context = LocalContext.current
    val dialogWindow = (view.parent as? DialogWindowProvider)?.window
    val hostActivity = remember(context) { context.findComponentActivity() }
    val applyNow = {
        if (dialogWindow != null) {
            AppThemeManager.applyDialogImmersiveFullscreen(dialogWindow)
        } else {
            AppThemeManager.applyViewImmersiveFullscreen(view)
        }
    }

    SideEffect { applyNow() }

    val imeVisible = WindowInsets.isImeVisible
    LaunchedEffect(imeVisible, dialogWindow, view) {
        if (!imeVisible) {
            applyNow()
            (dialogWindow?.decorView ?: view).post { applyNow() }
        }
    }

    DisposableEffect(view, dialogWindow, hostActivity) {
        val decor = dialogWindow?.decorView ?: view
        val runnable = Runnable { applyNow() }
        val focusListener = ViewTreeObserver.OnWindowFocusChangeListener { hasFocus ->
            if (hasFocus) {
                runnable.run()
                decor.post(runnable)
            }
        }
        runnable.run()
        decor.post(runnable)
        decor.postDelayed(runnable, 50L)
        decor.postDelayed(runnable, 180L)
        decor.viewTreeObserver.addOnWindowFocusChangeListener(focusListener)
        onDispose {
            decor.removeCallbacks(runnable)
            if (decor.viewTreeObserver.isAlive) {
                decor.viewTreeObserver.removeOnWindowFocusChangeListener(focusListener)
            }
            hostActivity?.let { activity ->
                AppThemeManager.applyImmersiveFullscreen(activity)
                activity.window?.decorView?.post {
                    AppThemeManager.applyImmersiveFullscreen(activity)
                }
            }
        }
    }
}

@Composable
fun StormPopupImmersiveEffect() {
    val view = LocalView.current
    val context = LocalContext.current
    val hostActivity = remember(context) { context.findComponentActivity() }

    SideEffect { AppThemeManager.applyViewImmersiveFullscreen(view) }

    DisposableEffect(view, hostActivity) {
        val runnable = Runnable { AppThemeManager.applyViewImmersiveFullscreen(view) }
        runnable.run()
        view.post(runnable)
        onDispose {
            view.removeCallbacks(runnable)
            hostActivity?.let { activity ->
                AppThemeManager.applyImmersiveFullscreen(activity)
                activity.window?.decorView?.post {
                    AppThemeManager.applyImmersiveFullscreen(activity)
                }
            }
        }
    }
}

@Composable
fun UnifiedBackButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = stormBackButtonSize(),
    iconSize: Dp = StormBackButtonIconSize,
) {
    val colors = watermelon
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(colors.surface2)
            .border(1.5.dp, colors.green, CircleShape)
            .stormTvFocusRing(interactionSource, shape = CircleShape)
            .bouncingClickable(interactionSource = interactionSource, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = stringResource(R.string.back),
            tint = colors.text,
            modifier = Modifier.size(iconSize),
        )
    }
}

@Composable
fun StormBottomBackBar(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    backgroundColor: Color = watermelon.bg,
    showDivider: Boolean = false,
    applyNavigationBarPadding: Boolean = true,
    size: Dp = stormBackButtonSize(),
    iconSize: Dp = StormBackButtonIconSize,
) {
    Column(modifier = modifier.fillMaxWidth().background(backgroundColor)) {
        if (showDivider) {
            WatermelonRowSeparator()
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .stormHorizontalSafePadding()
                .let { if (applyNavigationBarPadding) it.stormBottomSystemBarPadding() else it }
                .padding(top = StormBackButtonTopPadding, bottom = StormBackButtonBottomPadding),
            contentAlignment = Alignment.Center,
        ) {
            UnifiedBackButton(onClick = onBack, size = size, iconSize = iconSize)
        }
    }
}


fun Modifier.bouncingClickable(
    enabled: Boolean = true,
    interactionSource: MutableInteractionSource? = null,
    hapticType: HapticFeedbackType = HapticFeedbackType.TextHandleMove,
    onClick: () -> Unit,
): Modifier = composed {
    val haptic = LocalHapticFeedback.current
    val currentInteractionSource = interactionSource ?: remember { MutableInteractionSource() }
    val isPressed by currentInteractionSource.collectIsPressedAsState()
    val isFocused by currentInteractionSource.collectIsFocusedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.93f else if (isFocused) 1.02f else 1f,
        animationSpec = spring(
            stiffness = Spring.StiffnessMedium,
            dampingRatio = Spring.DampingRatioMediumBouncy,
        ),
        label = "bouncing_scale",
    )

    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(
            interactionSource = currentInteractionSource,
            indication = null,
            enabled = enabled,
            onClick = {
                haptic.performHapticFeedback(hapticType)
                onClick()
            },
        )
}

