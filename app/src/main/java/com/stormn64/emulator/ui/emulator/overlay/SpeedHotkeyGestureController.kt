package com.stormn64.emulator.ui.emulator.overlay

import android.os.SystemClock
import android.os.Vibrator
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.hypot

internal const val SPEED_HOTKEY_HOLD_MS = 260L
internal const val SPEED_HOTKEY_DOUBLE_TAP_MS = 450L

internal sealed interface SpeedHotkeyGestureAction {
    data object None : SpeedHotkeyGestureAction
    data class SetActive(val active: Boolean, val fromHold: Boolean) : SpeedHotkeyGestureAction
    data class DoubleTapOpenRadial(val restoreActive: Boolean) : SpeedHotkeyGestureAction
}

/**
 * Pure state machine implementing Rule 27 unified FF / Rewind gestures:
 * - Short tap (< 260ms): toggle ON / OFF
 * - Hold (>= 260ms): momentary active while held, OFF on release (no radial wheel)
 * - Fast double-tap (2nd down <= 280ms after 1st short tap up): restores pre-tap state & opens radial wheel
 */
internal class SpeedHotkeyGestureMachine {
    private var isDown: Boolean = false
    private var holdActivated: Boolean = false
    private var isDoubleTapGesture: Boolean = false
    private var preDownActive: Boolean = false
    private var preFirstTapActive: Boolean = false
    private var lastShortTapUpMs: Long = -1L

    val isHoldActive: Boolean
        get() = holdActivated

    fun onDown(nowMs: Long, isCurrentlyActive: Boolean): SpeedHotkeyGestureAction {
        if (lastShortTapUpMs >= 0L && (nowMs - lastShortTapUpMs) in 0L..SPEED_HOTKEY_DOUBLE_TAP_MS) {
            isDown = true
            holdActivated = false
            isDoubleTapGesture = true
            lastShortTapUpMs = -1L
            return SpeedHotkeyGestureAction.DoubleTapOpenRadial(restoreActive = preFirstTapActive)
        }
        isDown = true
        holdActivated = false
        isDoubleTapGesture = false
        preDownActive = isCurrentlyActive
        return SpeedHotkeyGestureAction.None
    }

    fun onHoldThresholdReached(): SpeedHotkeyGestureAction {
        if (!isDown || holdActivated || isDoubleTapGesture) {
            return SpeedHotkeyGestureAction.None
        }
        holdActivated = true
        lastShortTapUpMs = -1L
        return SpeedHotkeyGestureAction.SetActive(active = true, fromHold = true)
    }

    fun onUp(nowMs: Long): SpeedHotkeyGestureAction {
        if (!isDown) return SpeedHotkeyGestureAction.None
        isDown = false
        if (isDoubleTapGesture) {
            isDoubleTapGesture = false
            holdActivated = false
            lastShortTapUpMs = -1L
            return SpeedHotkeyGestureAction.None
        }
        if (holdActivated) {
            holdActivated = false
            lastShortTapUpMs = -1L
            return SpeedHotkeyGestureAction.SetActive(active = false, fromHold = true)
        }
        preFirstTapActive = preDownActive
        lastShortTapUpMs = nowMs
        return SpeedHotkeyGestureAction.SetActive(active = !preDownActive, fromHold = false)
    }

    fun onCancel(): SpeedHotkeyGestureAction {
        val wasHold = holdActivated
        isDown = false
        holdActivated = false
        isDoubleTapGesture = false
        lastShortTapUpMs = -1L
        return if (wasHold) {
            SpeedHotkeyGestureAction.SetActive(active = false, fromHold = true)
        } else {
            SpeedHotkeyGestureAction.None
        }
    }
}

@Composable
internal fun Modifier.speedHotkeyGestures(
    gestureKey: Any,
    isCurrentlyActive: Boolean,
    sectorCount: Int,
    containerW: Float,
    containerH: Float,
    anchorRoot: Offset,
    hoveredSector: Int,
    onHoveredSectorChanged: (Int) -> Unit,
    onOpenRadialAt: (Offset) -> Unit,
    onSelectRadialSector: (Int) -> Unit,
    onSetActive: (enabled: Boolean, fromHold: Boolean) -> Unit,
    vibrator: Vibrator?,
    hapticsEnabled: Boolean,
): Modifier {
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val machine = remember(gestureKey) { SpeedHotkeyGestureMachine() }
    val curActive by rememberUpdatedState(isCurrentlyActive)
    val curContainerW by rememberUpdatedState(containerW)
    val curContainerH by rememberUpdatedState(containerH)
    val curAnchorRoot by rememberUpdatedState(anchorRoot)
    val curHoveredSector by rememberUpdatedState(hoveredSector)
    val curHoveredChanged by rememberUpdatedState(onHoveredSectorChanged)
    val curOpenRadial by rememberUpdatedState(onOpenRadialAt)
    val curSelectSector by rememberUpdatedState(onSelectRadialSector)
    val curSetActive by rememberUpdatedState(onSetActive)
    val curHaptics by rememberUpdatedState(hapticsEnabled)

    var triggerCenterRoot by remember { mutableStateOf(Offset.Zero) }
    var triggerTopLeftRoot by remember { mutableStateOf(Offset.Zero) }
    var triggerSizePx by remember { mutableStateOf(0f) }

    val ringRadiusPx = with(density) { 86.dp.toPx() }
    val chipRadiusPx = with(density) { 23.dp.toPx() }
    val safeMarginPx = with(density) { 14.dp.toPx() }
    val deadRadiusPx = with(density) { 26.dp.toPx() }
    val dragActivatePx = with(density) { 18.dp.toPx() }

    return this
        .onGloballyPositioned { coords ->
            val b = coords.boundsInRoot()
            triggerCenterRoot = b.center
            triggerTopLeftRoot = b.topLeft
            triggerSizePx = maxOf(b.width, b.height)
        }
        .pointerInput(gestureKey) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                down.consume()
                val downAction = machine.onDown(SystemClock.uptimeMillis(), curActive)
                var openedHere = false
                var timerJob: Job? = null
                var maxDrag = 0f

                if (downAction is SpeedHotkeyGestureAction.DoubleTapOpenRadial) {
                    openedHere = true
                    curSetActive(downAction.restoreActive, false)
                    triggerHapticTick(vibrator, curHaptics)
                    curOpenRadial(triggerCenterRoot)
                } else {
                    timerJob = scope.launch {
                        delay(SPEED_HOTKEY_HOLD_MS)
                        val holdAction = machine.onHoldThresholdReached()
                        if (holdAction is SpeedHotkeyGestureAction.SetActive) {
                            triggerHapticTick(vibrator, curHaptics)
                            curSetActive(holdAction.active, holdAction.fromHold)
                        }
                    }
                }

                var completedCleanly = false
                try {
                    val dragCancelThreshold = maxOf(viewConfiguration.touchSlop * 2.5f, triggerSizePx * 1.15f)
                    while (true) {
                        val ev = awaitPointerEvent()
                        val change = ev.changes.firstOrNull { it.id == down.id }
                            ?: ev.changes.firstOrNull()
                            ?: break
                        val dFromDown = hypot(
                            change.position.x - down.position.x,
                            change.position.y - down.position.y,
                        )
                        if (dFromDown > maxDrag) maxDrag = dFromDown

                        if (!change.pressed) {
                            timerJob?.cancel()
                            change.consume()
                            completedCleanly = true
                            val upAction = machine.onUp(SystemClock.uptimeMillis())
                            if (openedHere) {
                                val chosen = curHoveredSector
                                if (maxDrag >= dragActivatePx && chosen in 0 until sectorCount) {
                                    triggerHapticTick(vibrator, curHaptics)
                                    curSelectSector(chosen)
                                } else {
                                    curHoveredChanged(-1)
                                }
                            } else if (upAction is SpeedHotkeyGestureAction.SetActive) {
                                if (!upAction.fromHold) {
                                    triggerHapticTick(vibrator, curHaptics)
                                }
                                curSetActive(upAction.active, upAction.fromHold)
                            }
                            break
                        }

                        if (!openedHere && !machine.isHoldActive && maxDrag > dragCancelThreshold) {
                            timerJob?.cancel()
                        } else if (openedHere) {
                            change.consume()
                            val cw = curContainerW.coerceAtLeast(ringRadiusPx * 2.5f)
                            val ch = curContainerH.coerceAtLeast(ringRadiusPx * 2.5f)
                            val menuCenter = resolveClampedRadialCenter(
                                curAnchorRoot,
                                cw,
                                ch,
                                ringRadiusPx + chipRadiusPx,
                                safeMarginPx,
                            )
                            val nextSector = if (maxDrag >= dragActivatePx) {
                                resolveRadialSectorIndex(
                                    delta = (triggerTopLeftRoot + change.position) - menuCenter,
                                    deadRadiusPx = deadRadiusPx,
                                    sectorCount = sectorCount,
                                ) ?: -1
                            } else {
                                -1
                            }
                            if (nextSector != curHoveredSector) {
                                curHoveredChanged(nextSector)
                                if (nextSector >= 0) triggerHapticTick(vibrator, curHaptics)
                            }
                        }
                    }
                } finally {
                    timerJob?.cancel()
                    if (!completedCleanly) {
                        val cancelAction = machine.onCancel()
                        if (cancelAction is SpeedHotkeyGestureAction.SetActive) {
                            curSetActive(cancelAction.active, cancelAction.fromHold)
                        }
                    }
                }
            }
        }
}
