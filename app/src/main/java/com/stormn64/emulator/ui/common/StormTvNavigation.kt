package com.stormn64.emulator.ui.common

import android.app.UiModeManager
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.SystemClock
import android.view.InputDevice
import android.view.KeyEvent
import android.hardware.input.InputManager
import android.view.MotionEvent
import android.view.Window
import android.view.inputmethod.InputMethodManager
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.abs

/**
 * Detects Android TV / Leanback / non-touchscreen environments safely and caches result.
 */
object StormTvMode {
    @Volatile
    private var cached: Boolean? = null

    fun evaluate(modeType: Int, hasLeanback: Boolean, hasTouchscreen: Boolean): Boolean {
        return modeType == Configuration.UI_MODE_TYPE_TELEVISION || hasLeanback || !hasTouchscreen
    }

    fun isTv(context: Context): Boolean {
        cached?.let { return it }
        val appCtx = context.applicationContext ?: context
        val uiModeMgr = appCtx.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
        val modeType = runCatching { uiModeMgr?.currentModeType ?: Configuration.UI_MODE_TYPE_NORMAL }
            .getOrDefault(Configuration.UI_MODE_TYPE_NORMAL)
        val pm = appCtx.packageManager
        val hasLeanback = runCatching { pm.hasSystemFeature(PackageManager.FEATURE_LEANBACK) }.getOrDefault(false)
        val hasTouch = runCatching { pm.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN) }.getOrDefault(true)
        return evaluate(modeType, hasLeanback, hasTouch).also { cached = it }
    }
}

val LocalIsTvMode = compositionLocalOf { false }

@Composable
fun ProvideStormTvMode(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val isTv = remember(context) { StormTvMode.isTv(context) }
    CompositionLocalProvider(LocalIsTvMode provides isTv) {
        content()
    }
}

fun Modifier.tvOverscanPadding(isTv: Boolean): Modifier =
    if (isTv) this.padding(horizontal = 24.dp, vertical = 16.dp) else this

/**
 * Unified TV D-Pad / Gamepad focus + Air-Mouse hover decoration.
 * When neither focused nor hovered (e.g. mobile touch), renders zero extra chrome so mobile UI stays 100% identical.
 */
fun Modifier.stormTvFocusRing(
    interactionSource: MutableInteractionSource,
    shape: Shape = RoundedCornerShape(12.dp),
    focusBorderColor: Color = Color(0xFF00E5FF),
    hoverBorderColor: Color = Color(0x6600E5FF),
    focusScale: Float = 1.03f,
    elevateOnFocus: Boolean = true,
    focusBorderWidth: Dp = 2.5.dp,
    hoverBorderWidth: Dp = 1.5.dp,
): Modifier = composed {
    val focused by interactionSource.collectIsFocusedAsState()
    val hovered by interactionSource.collectIsHoveredAsState()
    val scale by animateFloatAsState(
        targetValue = if (focused) focusScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "tv_focus_scale",
    )
    val tintColor by animateColorAsState(
        targetValue = if (focused && elevateOnFocus) focusBorderColor.copy(alpha = 0.12f) else Color.Transparent,
        label = "tv_focus_tint",
    )
    val base = this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .hoverable(interactionSource = interactionSource)
    when {
        focused -> base
            .background(tintColor, shape)
            .border(focusBorderWidth, focusBorderColor, shape)
        hovered -> base
            .border(hoverBorderWidth, hoverBorderColor, shape)
        else -> base
    }
}

fun Modifier.stormTvFocusable(
    enabled: Boolean = true,
    shape: Shape = RoundedCornerShape(12.dp),
    focusBorderColor: Color = Color(0xFF00E5FF),
    hoverBorderColor: Color = Color(0x6600E5FF),
    focusScale: Float = 1.03f,
    elevateOnFocus: Boolean = true,
    interactionSource: MutableInteractionSource? = null,
    onClick: (() -> Unit)? = null,
): Modifier = composed {
    val src = interactionSource ?: remember { MutableInteractionSource() }
    val decorated = this.stormTvFocusRing(
        interactionSource = src,
        shape = shape,
        focusBorderColor = focusBorderColor,
        hoverBorderColor = hoverBorderColor,
        focusScale = focusScale,
        elevateOnFocus = elevateOnFocus,
    )
    if (onClick != null) {
        decorated.clickable(
            interactionSource = src,
            indication = null,
            enabled = enabled,
            onClick = onClick,
        )
    } else {
        decorated.focusable(enabled = enabled, interactionSource = src)
    }
}

fun hasConnectedPhysicalGamepad(context: Context): Boolean {
    val im = runCatching { context.getSystemService(Context.INPUT_SERVICE) as? InputManager }.getOrNull() ?: return false
    return runCatching {
        im.inputDeviceIds.any { id ->
            val dev = im.getInputDevice(id) ?: return@any false
            if (dev.isVirtual) return@any false
            val src = dev.sources
            (src and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD ||
                (src and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK
        }
    }.getOrDefault(false)
}

@Composable
fun StormRequestInitialFocus(
    focusRequester: FocusRequester,
    key: Any? = Unit,
) {
    val isTv = LocalIsTvMode.current
    val view = LocalView.current
    val context = LocalContext.current
    LaunchedEffect(key, isTv) {
        if (!isTv && view.isInTouchMode && !hasConnectedPhysicalGamepad(context)) return@LaunchedEffect
        for (attempt in 0 until 6) {
            withFrameNanos { }
            if (runCatching { focusRequester.requestFocus(); true }.getOrDefault(false)) break
            delay(30L)
        }
    }
}


fun isSoftwareKeyboardVisible(view: android.view.View?): Boolean {
    if (view == null) return false
    return runCatching {
        androidx.core.view.ViewCompat.getRootWindowInsets(view)
            ?.isVisible(androidx.core.view.WindowInsetsCompat.Type.ime()) == true
    }.getOrDefault(false)
}

private class StormDialogWindowCallback(
    private val delegate: Window.Callback,
    private val dispatcher: StormTvInputDispatcher,
    private val decorView: android.view.View? = null,
) : Window.Callback by delegate {
    override fun dispatchKeyEvent(event: KeyEvent): Boolean = dispatcher.dispatchKeyEvent(event) { delegate.dispatchKeyEvent(it) }
    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        if (isSoftwareKeyboardVisible(decorView)) {
            return delegate.dispatchGenericMotionEvent(event)
        }
        return dispatcher.dispatchGenericMotionEvent(event) { delegate.dispatchGenericMotionEvent(it) }
    }
}

@Composable
fun StormDialogGamepadInputEffect(
    onBack: (() -> Unit)? = null,
    onPrevTab: (() -> Unit)? = null,
    onNextTab: (() -> Unit)? = null,
) {
    val view = LocalView.current
    val dialogWindow = (view.parent as? DialogWindowProvider)?.window ?: return
    val fm = LocalFocusManager.current
    val curFm = rememberUpdatedState(fm)
    val curBack = rememberUpdatedState(onBack)
    val curPrev = rememberUpdatedState(onPrevTab)
    val curNext = rememberUpdatedState(onNextTab)
    DisposableEffect(dialogWindow) {
        val orig = dialogWindow.callback
        if (orig == null || orig is StormDialogWindowCallback) { onDispose { } } else {
            val dispatcher = StormTvInputDispatcher(
                focusManagerProvider = { curFm.value },
                isGameplayPassthrough = { false },
                onBack = {
                    val cb = curBack.value
                    if (cb != null) { cb(); true } else {
                        val now = SystemClock.uptimeMillis()
                        orig.dispatchKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BACK, 0))
                        orig.dispatchKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_BACK, 0))
                        true
                    }
                },
                onPrevTab = { val cb = curPrev.value; if (cb != null) { cb(); true } else false },
                onNextTab = { val cb = curNext.value; if (cb != null) { cb(); true } else false },
            )
            val wrapped = StormDialogWindowCallback(orig, dispatcher)
            dialogWindow.callback = wrapped
            onDispose { if (dialogWindow.callback === wrapped) dialogWindow.callback = orig }
        }
    }
}

fun Modifier.stormGamepadTextField(
    focusRequester: FocusRequester,
    shape: Shape = RoundedCornerShape(12.dp),
    singleLine: Boolean = true,
    interactionSource: MutableInteractionSource? = null,
): Modifier = composed {
    val src = interactionSource ?: remember { MutableInteractionSource() }
    val kb = LocalSoftwareKeyboardController.current
    val view = LocalView.current
    val ctx = LocalContext.current
    val fm = LocalFocusManager.current
    this.focusRequester(focusRequester).stormTvFocusRing(interactionSource = src, shape = shape, focusScale = 1.01f)
        .onPreviewKeyEvent { ev ->
            if (isSoftwareKeyboardVisible(view)) return@onPreviewKeyEvent false
            if (ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
            when (ev.key) {
                Key.ButtonA, Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> {
                    runCatching { focusRequester.requestFocus() }
                    kb?.show()
                    view.post {
                        val imm = ctx.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                        val target = view.rootView?.findFocus() ?: view
                        target.requestFocus()
                        if (imm?.showSoftInput(target, InputMethodManager.SHOW_IMPLICIT) != true) {
                            @Suppress("DEPRECATION") imm?.showSoftInput(target, InputMethodManager.SHOW_FORCED)
                        }
                    }
                    ev.key == Key.ButtonA || ev.key == Key.DirectionCenter
                }
                Key.DirectionDown -> if (singleLine) { fm.moveFocus(FocusDirection.Down); true } else false
                Key.DirectionUp -> if (singleLine) { fm.moveFocus(FocusDirection.Up); true } else false
                else -> false
            }
        }
}

fun Modifier.cancelDpadDownIf(isLastRow: Boolean): Modifier =
    if (isLastRow) {
        this.focusProperties { down = FocusRequester.Cancel }
    } else {
        this
    }

/**
 * Reusable Activity dispatcher for TV Remote, Gamepad (stick + hat + A/B/L1/R1),
 * and Air-Mouse (right-click Back/Menu + wheel scroll).
 */
class StormTvInputDispatcher(
    private val focusManagerProvider: () -> FocusManager?,
    private val isGameplayPassthrough: () -> Boolean = { false },
    private val onBack: () -> Boolean,
    private val onMenu: (() -> Boolean)? = null,
    private val onPrevTab: (() -> Boolean)? = null,
    private val onNextTab: (() -> Boolean)? = null,
    private val onConfirm: (() -> Boolean)? = null,
    private val decorViewProvider: (() -> android.view.View?)? = null,
) {
    private var lastStickMoveMs = 0L
    private var lastRightClickMs = 0L
    private var prevSecondaryDown = false

    companion object {
        private const val STICK_DEADZONE = 0.5f
        private const val STICK_REPEAT_MS = 170L
    }

    fun dispatchKeyEvent(
        event: KeyEvent,
        superDispatch: (KeyEvent) -> Boolean,
    ): Boolean {
        if (decorViewProvider?.invoke()?.let { isSoftwareKeyboardVisible(it) } == true && event.keyCode != KeyEvent.KEYCODE_BUTTON_B) {
            return superDispatch(event)
        }
        if (isGameplayPassthrough()) {
            return superDispatch(event)
        }
        val action = event.action
        val code = event.keyCode

        if (action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
            when (code) {
                KeyEvent.KEYCODE_MENU,
                KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
                KeyEvent.KEYCODE_INFO,
                -> if (onMenu?.invoke() == true) return true

                KeyEvent.KEYCODE_BUTTON_L1,
                KeyEvent.KEYCODE_CHANNEL_DOWN,
                KeyEvent.KEYCODE_PAGE_UP,
                -> if (onPrevTab?.invoke() == true) return true

                KeyEvent.KEYCODE_BUTTON_R1,
                KeyEvent.KEYCODE_CHANNEL_UP,
                KeyEvent.KEYCODE_PAGE_DOWN,
                -> if (onNextTab?.invoke() == true) return true

                KeyEvent.KEYCODE_TAB -> {
                    val cb = if (event.isShiftPressed) onPrevTab else onNextTab
                    if (cb?.invoke() == true) return true
                }

                KeyEvent.KEYCODE_BUTTON_B,
                KeyEvent.KEYCODE_ESCAPE,
                -> if (onBack()) return true

                KeyEvent.KEYCODE_BUTTON_A -> {
                    if (onConfirm?.invoke() == true) return true
                    val centerDown = KeyEvent(
                        event.downTime, event.eventTime, KeyEvent.ACTION_DOWN,
                        KeyEvent.KEYCODE_DPAD_CENTER, event.repeatCount, event.metaState,
                        event.deviceId, event.scanCode, event.flags, event.source,
                    )
                    if (superDispatch(centerDown)) return true
                }
            }
        } else if (action == KeyEvent.ACTION_UP) {
            when (code) {
                KeyEvent.KEYCODE_BUTTON_A -> {
                    val centerUp = KeyEvent(
                        event.downTime, event.eventTime, KeyEvent.ACTION_UP,
                        KeyEvent.KEYCODE_DPAD_CENTER, 0, event.metaState,
                        event.deviceId, event.scanCode, event.flags, event.source,
                    )
                    if (superDispatch(centerUp)) return true
                }
                KeyEvent.KEYCODE_BUTTON_B -> return true
            }
        }
        return superDispatch(event)
    }

    fun dispatchGenericMotionEvent(
        event: MotionEvent,
        superDispatch: (MotionEvent) -> Boolean,
    ): Boolean {
        val imeVisible = decorViewProvider?.invoke()?.let { isSoftwareKeyboardVisible(it) } == true
        if (imeVisible || isGameplayPassthrough()) {
            return superDispatch(event)
        }

        val isMouse = (event.source and InputDevice.SOURCE_MOUSE) == InputDevice.SOURCE_MOUSE ||
            (event.source and InputDevice.SOURCE_TOUCHPAD) == InputDevice.SOURCE_TOUCHPAD
        if (isMouse) {
            val secMask = MotionEvent.BUTTON_SECONDARY or MotionEvent.BUTTON_BACK
            val secNow = (event.buttonState and secMask) != 0
            val buttonPressed = (event.actionMasked == MotionEvent.ACTION_BUTTON_PRESS &&
                (event.actionButton == MotionEvent.BUTTON_SECONDARY || event.actionButton == MotionEvent.BUTTON_BACK)) ||
                (event.actionMasked == MotionEvent.ACTION_DOWN && secNow && !prevSecondaryDown)
            prevSecondaryDown = secNow
            if (buttonPressed) {
                val now = SystemClock.uptimeMillis()
                if (now - lastRightClickMs > 180L) {
                    lastRightClickMs = now
                    if (onBack()) return true
                }
            }
            if (event.actionMasked == MotionEvent.ACTION_SCROLL) {
                return superDispatch(event)
            }
            return superDispatch(event)
        }

        val isJoyOrPad = (event.source and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK ||
            (event.source and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD
        if (isJoyOrPad && event.actionMasked == MotionEvent.ACTION_MOVE) {
            val lx = event.getAxisValue(MotionEvent.AXIS_X)
            val ly = event.getAxisValue(MotionEvent.AXIS_Y)
            val hx = event.getAxisValue(MotionEvent.AXIS_HAT_X)
            val hy = event.getAxisValue(MotionEvent.AXIS_HAT_Y)
            val x = if (abs(hx) >= STICK_DEADZONE) hx else lx
            val y = if (abs(hy) >= STICK_DEADZONE) hy else ly
            val dir = when {
                abs(x) >= abs(y) && x < -STICK_DEADZONE -> FocusDirection.Left
                abs(x) >= abs(y) && x > STICK_DEADZONE -> FocusDirection.Right
                abs(y) > abs(x) && y < -STICK_DEADZONE -> FocusDirection.Up
                abs(y) > abs(x) && y > STICK_DEADZONE -> FocusDirection.Down
                else -> null
            }
            if (dir != null) {
                val now = SystemClock.uptimeMillis()
                if (now - lastStickMoveMs >= STICK_REPEAT_MS) {
                    lastStickMoveMs = now
                    val fm = focusManagerProvider()
                    if (fm != null && fm.moveFocus(dir)) {
                        return true
                    }
                }
            }
        }
        return superDispatch(event)
    }
}
