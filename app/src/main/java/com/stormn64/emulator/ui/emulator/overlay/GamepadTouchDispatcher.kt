package com.stormn64.emulator.ui.emulator.overlay

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.MotionEvent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.pointerInteropFilter
import com.stormn64.emulator.model.ConsoleSystem
import com.stormn64.emulator.model.RightStickMapping
import com.stormn64.emulator.model.SystemOverlayProfile
import ru.stormgames.n64.NativeCore
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot

internal const val VIS_Z = 1 shl 0
internal const val VIS_START = 1 shl 1
internal const val VIS_L = 1 shl 2
internal const val VIS_R = 1 shl 3
internal const val VIS_PLAT = 1 shl 4
internal const val VIS_TEST = 1 shl 5

internal data class PillHitResult(
    val coreMask: Int,
    val visualBit: Int,
    val isPopupTrigger: Boolean = false,
)

internal fun resolveVibrator(context: Context): Vibrator? = runCatching {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }
}.getOrNull()

internal fun triggerHapticTick(vibrator: Vibrator?, enabled: Boolean) {
    if (!enabled || vibrator == null) return
    runCatching {
        if (vibrator.hasVibrator()) {
            vibrator.vibrate(VibrationEffect.createOneShot(14L, 90))
        }
    }
}

internal class GamepadTouchState {
    var activeTouchMask by mutableIntStateOf(0)
    var activeTurboMask by mutableIntStateOf(0)
    var activeVisualControlBits by mutableIntStateOf(0)
    val touchMaskProvider: () -> Int = { activeTouchMask }
    val turboMaskProvider: () -> Int = { activeTurboMask }
    val visualControlMaskProvider: () -> Int = { activeVisualControlBits }

    val pointerButtons: MutableMap<Int, Int> = mutableMapOf()
    val pointerVisualControl: MutableMap<Int, Int> = mutableMapOf()
    val pointerTurboButtons: MutableMap<Int, Int> = mutableMapOf()
    val quickBounds: SnapshotStateMap<QuickActionId, Rect> = mutableStateMapOf()
    val pointerQuickButtons: MutableMap<Int, QuickActionId> = mutableMapOf()
    val quickCallbacks: MutableMap<QuickActionId, () -> Unit> = mutableMapOf()

    var stickDx by mutableFloatStateOf(0f)
    var stickDy by mutableFloatStateOf(0f)
    var stickPointerId by mutableIntStateOf(-1)
    var floatingStickOrigin by mutableStateOf<Offset?>(null)
    val stickDxProvider: () -> Float = { stickDx }
    val stickDyProvider: () -> Float = { stickDy }

    var dpadPointerId by mutableIntStateOf(-1)

    var rightStickDx by mutableFloatStateOf(0f)
    var rightStickDy by mutableFloatStateOf(0f)
    var rightStickPointerId by mutableIntStateOf(-1)
    var rightStickHotkeyDir by mutableIntStateOf(0)
    val rightStickDxProvider: () -> Float = { rightStickDx }
    val rightStickDyProvider: () -> Float = { rightStickDy }

    var mousePointerId by mutableIntStateOf(-1)
    var mouseDownPos: Offset? = null
    var mouseLastPos: Offset? = null
    var mouseMovedDist by mutableFloatStateOf(0f)
    var mouseDownTimeMs: Long = 0L
    var mouseTwoFingerTap: Boolean = false
}

@Composable
internal fun rememberGamepadTouchState(): GamepadTouchState = remember { GamepadTouchState() }

private fun angleTo8WayMask(angleDeg: Double, rightBit: Int, downBit: Int, leftBit: Int, upBit: Int): Int {
    return when {
        angleDeg >= 337.5 || angleDeg < 22.5 -> rightBit
        angleDeg < 67.5 -> rightBit or downBit
        angleDeg < 112.5 -> downBit
        angleDeg < 157.5 -> downBit or leftBit
        angleDeg < 202.5 -> leftBit
        angleDeg < 247.5 -> leftBit or upBit
        angleDeg < 292.5 -> upBit
        else -> upBit or rightBit
    }
}

internal fun resolveDpadMask(dx: Float, dy: Float, dpadRadius: Float): Int {
    val dead = dpadRadius * 0.22f
    var mask = 0
    if (dx < -dead) mask = mask or NativeCore.KEY_LEFT
    if (dx > dead) mask = mask or NativeCore.KEY_RIGHT
    if (dy < -dead) mask = mask or NativeCore.KEY_UP
    if (dy > dead) mask = mask or NativeCore.KEY_DOWN
    return mask
}

/**
 * Clamps stick displacement to an authentic N64 8-way octagonal gate (or circular rim when false).
 */
internal fun clampStickDisplacement(
    dx: Float,
    dy: Float,
    radius: Float,
    octagonalGate: Boolean = true,
): Pair<Float, Float> {
    val maxTravel = (radius * 0.44f).coerceAtLeast(1f)
    val dist = hypot(dx, dy)
    if (dist <= 0.001f) return 0f to 0f
    val limit = if (octagonalGate) {
        val theta = atan2(dy.toDouble(), dx.toDouble())
        val sector = ((theta % (PI / 4.0)) + (PI / 4.0)) % (PI / 4.0) - (PI / 8.0)
        (maxTravel * (cos(PI / 8.0) / cos(sector))).toFloat()
    } else {
        maxTravel
    }
    return if (dist > limit) {
        val s = limit / dist
        (dx * s) to (dy * s)
    } else {
        dx to dy
    }
}

internal fun computeNormalizedAnalog(
    dx: Float,
    dy: Float,
    radius: Float,
    octagonalGate: Boolean = true,
): Pair<Float, Float> {
    val maxTravel = (radius * 0.44f).coerceAtLeast(1f)
    val dist = hypot(dx, dy)
    val deadzone = radius * 0.06f
    if (dist < deadzone) return 0f to 0f
    val (cx, cy) = clampStickDisplacement(dx, dy, radius, octagonalGate)
    return (cx / maxTravel).coerceIn(-1f, 1f) to (-cy / maxTravel).coerceIn(-1f, 1f)
}

private fun isInsideCircleArea(pt: Offset, center: Offset, radius: Float, multiplier: Float): Boolean {
    val dx = pt.x - center.x
    val dy = pt.y - center.y
    val hitR = radius * multiplier
    return dx * dx + dy * dy <= hitR * hitR
}

internal fun isInsideFloatingStickZone(
    pt: Offset,
    layout: PlayfieldLayout,
    swapDpadAndStick: Boolean,
): Boolean {
    val w = layout.containerW.toFloat().coerceAtLeast(1f)
    val inHalf = if (!swapDpadAndStick) pt.x < w * 0.5f else pt.x >= w * 0.5f
    val inPortraitArea = layout.isLandscape || layout.isStretchMode || pt.y >= layout.dockBarRect.bottom
    return inHalf && inPortraitArea
}

private data class PillCandidate(
    val center: Offset,
    val w: Float,
    val h: Float,
    val coreMask: Int,
    val visualBit: Int,
    val isPopupTrigger: Boolean = false,
)

internal fun resolvePillHitAt(
    pt: Offset,
    system: ConsoleSystem,
    rects: ResolvedControlRects,
    meta: PlatformLayoutMeta,
): PillHitResult {
    val pills = ArrayList<PillCandidate>(5)
    if (meta.showZButton) {
        pills.add(PillCandidate(rects.selectCenter, rects.selectW, rects.selectH, NativeCore.KEY_Z, VIS_Z))
    }
    if (meta.showStartButton) {
        pills.add(PillCandidate(rects.startCenter, rects.startW, rects.startH, NativeCore.KEY_START, VIS_START))
    }
    if (meta.showShoulders) {
        pills.add(PillCandidate(rects.shoulderLCenter, rects.shoulderLW, rects.shoulderLH, NativeCore.KEY_L, VIS_L))
        pills.add(PillCandidate(rects.shoulderRCenter, rects.shoulderRW, rects.shoulderRH, NativeCore.KEY_R, VIS_R))
    }
    if (meta.showPlatActionPill) {
        when (system) {
            ConsoleSystem.ALECK64 -> {
                pills.add(PillCandidate(rects.platActionCenter, rects.platActionW, rects.platActionH, NativeCore.KEY_ALECK_COIN, VIS_PLAT))
                if (rects.aleckTestW > 1f) {
                    pills.add(PillCandidate(rects.aleckTestCenter, rects.aleckTestW, rects.aleckTestH, NativeCore.KEY_ALECK_TEST, VIS_TEST))
                }
            }
            ConsoleSystem.N64DD -> pills.add(PillCandidate(rects.platActionCenter, rects.platActionW, rects.platActionH, 0, VIS_PLAT, isPopupTrigger = true))
            ConsoleSystem.IQUE -> pills.add(PillCandidate(rects.platActionCenter, rects.platActionW, rects.platActionH, NativeCore.KEY_POWER, VIS_PLAT, isPopupTrigger = true))
            else -> Unit
        }
    }
    var bestHit: PillHitResult? = null
    var bestD2 = Float.MAX_VALUE
    for (i in pills.indices) {
        val p = pills[i]
        var minStackedHalfDist = Float.MAX_VALUE
        for (j in pills.indices) {
            if (i == j) continue
            val other = pills[j]
            if (abs(p.center.x - other.center.x) <= (p.w + other.w) * 0.60f) {
                val halfDist = abs(p.center.y - other.center.y) * 0.5f
                if (halfDist < minStackedHalfDist) minStackedHalfDist = halfDist
            }
        }
        val maxHalfH = if (minStackedHalfDist < Float.MAX_VALUE) {
            minOf(p.h * 0.65f, minStackedHalfDist * 0.90f)
        } else {
            p.h * 0.65f
        }
        val hit = if (abs(p.w - p.h) < 1f) {
            val dx = pt.x - p.center.x
            val dy = pt.y - p.center.y
            val rad = p.w * 0.5f * 1.18f
            dx * dx + dy * dy <= rad * rad
        } else {
            abs(pt.x - p.center.x) <= p.w * 0.60f && abs(pt.y - p.center.y) <= maxHalfH
        }
        if (hit) {
            val dx = pt.x - p.center.x
            val dy = pt.y - p.center.y
            val d2 = dx * dx + dy * dy
            if (d2 < bestD2) {
                bestD2 = d2
                bestHit = PillHitResult(p.coreMask, p.visualBit, p.isPopupTrigger)
            }
        }
    }
    return bestHit ?: PillHitResult(0, 0)
}

internal fun resolveNonDpadHitAt(
    pt: Offset,
    system: ConsoleSystem,
    rects: ResolvedControlRects,
    profile: SystemOverlayProfile,
    meta: PlatformLayoutMeta,
): PillHitResult {
    val circleCandidates = ArrayList<Triple<Offset, Float, Int>>(6)
    if (profile.showABButtons) {
        circleCandidates.add(Triple(rects.btnACenter, rects.btnARadius, NativeCore.KEY_A))
        circleCandidates.add(Triple(rects.btnBCenter, rects.btnBRadius, NativeCore.KEY_B))
    }
    if (meta.showCButtons) {
        circleCandidates.add(Triple(rects.cUpCenter, rects.cButtonRadius, NativeCore.KEY_C_UP))
        circleCandidates.add(Triple(rects.cDownCenter, rects.cButtonRadius, NativeCore.KEY_C_DOWN))
        circleCandidates.add(Triple(rects.cLeftCenter, rects.cButtonRadius, NativeCore.KEY_C_LEFT))
        circleCandidates.add(Triple(rects.cRightCenter, rects.cButtonRadius, NativeCore.KEY_C_RIGHT))
    }
    var bestBit = 0
    var bestD2 = Float.MAX_VALUE
    for ((c, rad, bit) in circleCandidates) {
        val hitR2 = (rad * 1.16f) * (rad * 1.16f)
        val dx = pt.x - c.x
        val dy = pt.y - c.y
        val d2 = dx * dx + dy * dy
        if (d2 <= hitR2 && d2 < bestD2) {
            bestD2 = d2
            bestBit = bit
        }
    }
    if (bestBit != 0) return PillHitResult(bestBit, 0)
    return resolvePillHitAt(pt, system, rects, meta)
}

private fun resolveTurboMaskAt(pt: Offset, rects: ResolvedControlRects, profile: SystemOverlayProfile): Int {
    if (!profile.showTurboButtons) return 0
    if (isInsideCircleArea(pt, rects.turboACenter, rects.turboARadius, 1.24f)) return NativeCore.KEY_A
    if (isInsideCircleArea(pt, rects.turboBCenter, rects.turboBRadius, 1.24f)) return NativeCore.KEY_B
    return 0
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun Modifier.gamepadTouchDispatcher(
    state: GamepadTouchState,
    system: ConsoleSystem,
    rects: ResolvedControlRects,
    profile: SystemOverlayProfile,
    meta: PlatformLayoutMeta,
    effectiveLayout: PlayfieldLayout,
    hideGameplayControls: Boolean,
    ddMouseActive: Boolean,
    vibrator: Vibrator?,
    onKeyMaskChanged: (Int) -> Unit,
    onAnalogStickChanged: (Float, Float) -> Unit,
    onTurboMaskChanged: (Int) -> Unit,
    onToggleFastForward: () -> Unit,
    onRewindTap: () -> Unit,
    onQuickSave: () -> Unit,
    onQuickLoad: () -> Unit,
    onTogglePlatformPopup: () -> Unit,
    onPulseKey: (Int) -> Unit,
): Modifier {
    val curSystem by rememberUpdatedState(system)
    val curRects by rememberUpdatedState(rects)
    val curProfile by rememberUpdatedState(profile)
    val curMeta by rememberUpdatedState(meta)
    val curLayout by rememberUpdatedState(effectiveLayout)
    val curHide by rememberUpdatedState(hideGameplayControls)
    val curMouseActive by rememberUpdatedState(ddMouseActive)
    val curKeyMaskCb by rememberUpdatedState(onKeyMaskChanged)
    val curAnalogCb by rememberUpdatedState(onAnalogStickChanged)
    val curTurboMaskCb by rememberUpdatedState(onTurboMaskChanged)
    val curFfCb by rememberUpdatedState(onToggleFastForward)
    val curRewCb by rememberUpdatedState(onRewindTap)
    val curQsCb by rememberUpdatedState(onQuickSave)
    val curQlCb by rememberUpdatedState(onQuickLoad)
    val curPopupCb by rememberUpdatedState(onTogglePlatformPopup)
    val curPulseKeyCb by rememberUpdatedState(onPulseKey)

    return this.pointerInteropFilter { ev ->
        val sys = curSystem
        val r = curRects
        val prof = curProfile
        val m = curMeta
        val layout = curLayout
        val hide = curHide
        val leftMode = prof.effectiveLeftControlMode(sys)
        val isFloatingStick = leftMode == 2 && (m.isArcadeSystem || prof.showLeftAnalog)
        val showPrimaryStick = if (m.isArcadeSystem) leftMode != 2 else (leftMode == 1 && prof.showLeftAnalog && prof.useAnalogStick)
        val useOctoGate = m.isArcadeSystem || prof.stickStyle.equals("arcade_octo", ignoreCase = true) || prof.stickStyle.equals("classic", ignoreCase = true)

        fun resolveRightStickMasks(dx: Float, dy: Float): Pair<Int, Int> {
            val dist = hypot(dx, dy)
            val deadzone = r.rightStickRadius * 0.18f
            if (dist < deadzone) {
                state.rightStickHotkeyDir = 0
                return 0 to 0
            }
            var angle = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble()))
            if (angle < 0.0) angle += 360.0
            return when (m.rightStickMapping) {
                RightStickMapping.DPAD ->
                    angleTo8WayMask(angle, NativeCore.KEY_RIGHT, NativeCore.KEY_DOWN, NativeCore.KEY_LEFT, NativeCore.KEY_UP) to 0
                RightStickMapping.AB_LR ->
                    angleTo8WayMask(angle, NativeCore.KEY_A, NativeCore.KEY_B, NativeCore.KEY_L, NativeCore.KEY_R) to 0
                RightStickMapping.TURBO_AB ->
                    0 to angleTo8WayMask(angle, NativeCore.KEY_A, NativeCore.KEY_B, NativeCore.KEY_L, NativeCore.KEY_R)
                RightStickMapping.HOTKEYS -> {
                    val activateThreshold = r.rightStickRadius * 0.50f
                    val releaseThreshold = r.rightStickRadius * 0.24f
                    if (dist < releaseThreshold) {
                        state.rightStickHotkeyDir = 0
                    } else if (dist >= activateThreshold) {
                        val dir = if (abs(dx) >= abs(dy)) (if (dx >= 0f) 1 else 2) else (if (dy < 0f) 3 else 4)
                        if (state.rightStickHotkeyDir != dir) {
                            state.rightStickHotkeyDir = dir
                            triggerHapticTick(vibrator, prof.hapticsEnabled)
                            when (dir) { 1 -> curFfCb(); 2 -> curRewCb(); 3 -> curQsCb(); 4 -> curQlCb() }
                        }
                    }
                    0 to 0
                }
                else ->
                    angleTo8WayMask(angle, NativeCore.KEY_C_RIGHT, NativeCore.KEY_C_DOWN, NativeCore.KEY_C_LEFT, NativeCore.KEY_C_UP) to 0
            }
        }

        fun dispatchQuickAt(pt: Offset): QuickActionId? {
            for ((id, rect) in state.quickBounds) {
                if (rect.contains(pt)) {
                    state.quickCallbacks[id]?.invoke()
                    return id
                }
            }
            return null
        }

        fun applyNonDpadHit(pid: Int, hit: PillHitResult): Boolean {
            var didChange = false
            val prevMask = state.pointerButtons[pid] ?: 0
            val prevVis = state.pointerVisualControl[pid] ?: 0
            if (hit.coreMask != prevMask) {
                if (hit.coreMask == 0) state.pointerButtons.remove(pid) else state.pointerButtons[pid] = hit.coreMask
                didChange = true
            }
            if (hit.visualBit != prevVis) {
                if (hit.visualBit == 0) state.pointerVisualControl.remove(pid) else state.pointerVisualControl[pid] = hit.visualBit
                didChange = true
            }
            return didChange
        }

        fun updatePrimaryStick(dx: Float, dy: Float, rad: Float, pid: Int): Boolean {
            val (sx, sy) = clampStickDisplacement(dx, dy, rad, useOctoGate)
            state.stickDx = sx; state.stickDy = sy
            val (ax, ay) = computeNormalizedAnalog(dx, dy, rad, useOctoGate)
            curAnalogCb(ax, ay)
            if (m.isArcadeSystem) {
                val dist = hypot(dx, dy)
                val mask = if (dist >= rad * 0.16f) {
                    var angle = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble()))
                    if (angle < 0.0) angle += 360.0
                    angleTo8WayMask(angle, NativeCore.KEY_RIGHT, NativeCore.KEY_DOWN, NativeCore.KEY_LEFT, NativeCore.KEY_UP)
                } else 0
                if (mask != (state.pointerButtons[pid] ?: 0)) {
                    if (mask == 0) state.pointerButtons.remove(pid) else state.pointerButtons[pid] = mask
                    return true
                }
            }
            return false
        }

        val action = ev.actionMasked
        val idx = ev.actionIndex
        var changed = false
        when (action) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val pid = ev.getPointerId(idx)
                val pt = Offset(ev.getX(idx), ev.getY(idx))
                val quickId = dispatchQuickAt(pt)
                if (quickId != null) {
                    state.pointerQuickButtons[pid] = quickId
                } else if (curMouseActive && layout.gameRect.contains(pt)) {
                    if (state.mousePointerId == -1) {
                        state.mousePointerId = pid
                        state.mouseDownPos = pt
                        state.mouseLastPos = pt
                        state.mouseMovedDist = 0f
                        state.mouseDownTimeMs = System.currentTimeMillis()
                        state.mouseTwoFingerTap = ev.pointerCount >= 2
                    } else {
                        state.mouseTwoFingerTap = true
                    }
                } else if (!hide) {
                    val hitStick = showPrimaryStick &&
                        state.stickPointerId == -1 &&
                        isInsideCircleArea(pt, r.analogCenter, r.analogRadius, 1.24f)
                    val hitDpad = !m.isArcadeSystem &&
                        prof.showDpad &&
                        state.dpadPointerId == -1 &&
                        isInsideCircleArea(pt, r.dpadCenter, r.dpadRadius, 1.24f)
                    if (hitStick) {
                        state.stickPointerId = pid
                        if (updatePrimaryStick(pt.x - r.analogCenter.x, pt.y - r.analogCenter.y, r.analogRadius, pid)) changed = true
                    } else if (hitDpad) {
                        state.dpadPointerId = pid
                        val mask = resolveDpadMask(pt.x - r.dpadCenter.x, pt.y - r.dpadCenter.y, r.dpadRadius)
                        if (mask != 0) state.pointerButtons[pid] = mask
                        changed = true
                    } else if (state.rightStickPointerId == -1 && prof.showRightStick && isInsideCircleArea(pt, r.rightStickCenter, r.rightStickRadius, 1.24f)) {
                        state.rightStickPointerId = pid
                        val dx = pt.x - r.rightStickCenter.x; val dy = pt.y - r.rightStickCenter.y
                        val (rx, ry) = clampStickDisplacement(dx, dy, r.rightStickRadius, false)
                        state.rightStickDx = rx; state.rightStickDy = ry
                        val (rm, rtm) = resolveRightStickMasks(dx, dy)
                        if (rm != 0) state.pointerButtons[pid] = rm
                        if (rtm != 0) state.pointerTurboButtons[pid] = rtm
                        changed = true
                    } else {
                        val hit = resolveNonDpadHitAt(pt, sys, r, prof, m)
                        if (hit.isPopupTrigger) {
                            triggerHapticTick(vibrator, prof.hapticsEnabled)
                            curPopupCb()
                        } else if (hit.coreMask != 0 || hit.visualBit != 0) {
                            if (applyNonDpadHit(pid, hit)) changed = true
                        } else {
                            val tMask = resolveTurboMaskAt(pt, r, prof)
                            if (tMask != 0) {
                                state.pointerTurboButtons[pid] = tMask
                                changed = true
                            } else if (isFloatingStick && state.stickPointerId == -1 && isInsideFloatingStickZone(pt, layout, prof.swapDpadAndStick)) {
                                state.stickPointerId = pid
                                state.floatingStickOrigin = pt
                                state.stickDx = 0f; state.stickDy = 0f
                                curAnalogCb(0f, 0f)
                            }
                        }
                    }
                }
            }
            MotionEvent.ACTION_MOVE -> {
                for (i in 0 until ev.pointerCount) {
                    val pid = ev.getPointerId(i)
                    if (pid in state.pointerQuickButtons) continue
                    val pt = Offset(ev.getX(i), ev.getY(i))
                    if (pid == state.mousePointerId && curMouseActive) {
                        val prev = state.mouseLastPos ?: pt
                        val dx = pt.x - prev.x
                        val dy = pt.y - prev.y
                        state.mouseLastPos = pt
                        state.mouseMovedDist += hypot(dx, dy)
                        val normDx = (dx / 18f).coerceIn(-1f, 1f)
                        val normDy = (-dy / 18f).coerceIn(-1f, 1f)
                        curAnalogCb(normDx, normDy)
                        continue
                    }
                    if (hide) continue
                    if (pid == state.stickPointerId) {
                        val origin = if (isFloatingStick) (state.floatingStickOrigin ?: r.analogCenter) else r.analogCenter
                        val rad = r.analogRadius
                        if (updatePrimaryStick(pt.x - origin.x, pt.y - origin.y, rad, pid)) changed = true
                    } else if (pid == state.dpadPointerId) {
                        if (prof.showDpad && isInsideCircleArea(pt, r.dpadCenter, r.dpadRadius, 1.35f)) {
                            val mask = resolveDpadMask(pt.x - r.dpadCenter.x, pt.y - r.dpadCenter.y, r.dpadRadius)
                            if (mask != (state.pointerButtons[pid] ?: 0)) {
                                if (mask == 0) state.pointerButtons.remove(pid) else state.pointerButtons[pid] = mask
                                changed = true
                            }
                        } else {
                            state.dpadPointerId = -1
                            val hit = resolveNonDpadHitAt(pt, sys, r, prof, m)
                            if (applyNonDpadHit(pid, hit)) changed = true
                        }
                    } else if (pid == state.rightStickPointerId) {
                        val dx = pt.x - r.rightStickCenter.x; val dy = pt.y - r.rightStickCenter.y
                        val (rx, ry) = clampStickDisplacement(dx, dy, r.rightStickRadius, false)
                        state.rightStickDx = rx; state.rightStickDy = ry
                        val (rm, rtm) = resolveRightStickMasks(dx, dy)
                        if (rm != (state.pointerButtons[pid] ?: 0)) {
                            if (rm == 0) state.pointerButtons.remove(pid) else state.pointerButtons[pid] = rm
                            changed = true
                        }
                        if (rtm != (state.pointerTurboButtons[pid] ?: 0)) {
                            if (rtm == 0) state.pointerTurboButtons.remove(pid) else state.pointerTurboButtons[pid] = rtm
                            changed = true
                        }
                    } else {
                        val hit = resolveNonDpadHitAt(pt, sys, r, prof, m)
                        if (!hit.isPopupTrigger && applyNonDpadHit(pid, hit)) changed = true
                        val tMask = if (hit.coreMask == 0) resolveTurboMaskAt(pt, r, prof) else 0
                        if (tMask != (state.pointerTurboButtons[pid] ?: 0)) {
                            if (tMask == 0) state.pointerTurboButtons.remove(pid) else state.pointerTurboButtons[pid] = tMask
                            changed = true
                        }
                    }
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                val pid = ev.getPointerId(idx)
                state.pointerQuickButtons.remove(pid)
                if (pid == state.mousePointerId) {
                    val elapsed = System.currentTimeMillis() - state.mouseDownTimeMs
                    if (state.mouseMovedDist < 14f && elapsed < 300L) {
                        curPulseKeyCb(if (state.mouseTwoFingerTap) NativeCore.KEY_B else NativeCore.KEY_A)
                    }
                    state.mousePointerId = -1
                    state.mouseDownPos = null
                    state.mouseLastPos = null
                    state.mouseMovedDist = 0f
                    state.mouseTwoFingerTap = false
                    curAnalogCb(0f, 0f)
                }
                if (pid == state.stickPointerId) {
                    state.stickPointerId = -1; state.stickDx = 0f; state.stickDy = 0f; state.floatingStickOrigin = null
                    curAnalogCb(0f, 0f)
                }
                if (pid == state.dpadPointerId) state.dpadPointerId = -1
                if (pid == state.rightStickPointerId) {
                    state.rightStickPointerId = -1; state.rightStickDx = 0f; state.rightStickDy = 0f; state.rightStickHotkeyDir = 0
                }
                if (state.pointerButtons.remove(pid) != null) changed = true
                if (state.pointerVisualControl.remove(pid) != null) changed = true
                if (state.pointerTurboButtons.remove(pid) != null) changed = true
            }
            MotionEvent.ACTION_CANCEL -> {
                state.pointerQuickButtons.clear()
                state.mousePointerId = -1; state.mouseDownPos = null; state.mouseLastPos = null
                state.stickPointerId = -1; state.stickDx = 0f; state.stickDy = 0f; state.floatingStickOrigin = null
                curAnalogCb(0f, 0f)
                state.dpadPointerId = -1
                state.rightStickPointerId = -1; state.rightStickDx = 0f; state.rightStickDy = 0f; state.rightStickHotkeyDir = 0
                if (state.pointerButtons.isNotEmpty()) { state.pointerButtons.clear(); changed = true }
                if (state.pointerVisualControl.isNotEmpty()) { state.pointerVisualControl.clear(); changed = true }
                if (state.pointerTurboButtons.isNotEmpty()) { state.pointerTurboButtons.clear(); changed = true }
            }
        }
        if (changed) {
            var combined = 0
            for (btnMask in state.pointerButtons.values) combined = combined or btnMask
            val prevCombined = state.activeTouchMask
            if (combined != prevCombined) {
                if ((combined and prevCombined.inv()) != 0) triggerHapticTick(vibrator, prof.hapticsEnabled)
                state.activeTouchMask = combined
                curKeyMaskCb(combined)
            }
            var combinedVisual = 0
            for (visBit in state.pointerVisualControl.values) combinedVisual = combinedVisual or visBit
            if (combinedVisual != state.activeVisualControlBits) {
                state.activeVisualControlBits = combinedVisual
            }
            var combinedTurbo = 0
            for (tMask in state.pointerTurboButtons.values) combinedTurbo = combinedTurbo or tMask
            if (combinedTurbo != state.activeTurboMask) {
                if ((combinedTurbo and state.activeTurboMask.inv()) != 0) triggerHapticTick(vibrator, prof.hapticsEnabled)
                state.activeTurboMask = combinedTurbo
                curTurboMaskCb(combinedTurbo)
            }
        }
        state.pointerButtons.isNotEmpty() || state.pointerTurboButtons.isNotEmpty() ||
            state.stickPointerId != -1 || state.dpadPointerId != -1 ||
            state.rightStickPointerId != -1 || state.pointerQuickButtons.isNotEmpty() ||
            state.mousePointerId != -1
    }
}
