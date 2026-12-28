@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package com.stormn64.emulator.ui.emulator.overlay
import androidx.compose.material.IconButton

import android.os.Vibrator
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.stormn64.emulator.R
import com.stormn64.emulator.data.N64Prefs
import com.stormn64.emulator.model.ConsoleSystem
import com.stormn64.emulator.model.DEFAULT_HOTKEY_ORDER
import com.stormn64.emulator.model.SystemOverlayProfile
import kotlin.math.roundToInt
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow

internal val STORM_HOTKEY_DOCK_BG = Color(0xEB0B0F1A)
internal val STORM_HOTKEY_CRIMSON = Color(0xFFEF4444)
internal val STORM_HOTKEY_REWIND_RING = STORM_HOTKEY_CRIMSON

internal data class DockActionCallbacks(
    val onOpenMenu: () -> Unit,
    val onRewindTap: () -> Unit,
    val onToggleFastForward: () -> Unit,
    val onQuickSave: () -> Unit,
    val onQuickLoad: () -> Unit,
    val onTakeScreenshot: () -> Unit,
    val onDdFlipSide: (() -> Unit)? = null,
    val onDdEjectInsert: (() -> Unit)? = null,
    val onToggleDdMouseMode: (() -> Unit)? = null,
    val onIqueHome: (() -> Unit)? = null,
    val onAleckCoin: (() -> Unit)? = null,
    val onAleckTest: (() -> Unit)? = null,
    val onAleckService: (() -> Unit)? = null,
    val onAleckStart2p: (() -> Unit)? = null,
    val onPulseCoreKey: ((Int) -> Unit)? = null,
    val onShowToast: ((String) -> Unit)? = null,
    val onSelectFastForwardSpeed: ((Float) -> Unit)? = null,
    val onSelectRewindSpeed: ((Float) -> Unit)? = null,
    val onSetFastForwardActive: ((Boolean, Boolean) -> Unit)? = null,
    val onSetRewindActive: ((Boolean, Boolean) -> Unit)? = null,
)

private data class FloatingBtnSpec(
    val id: QuickActionId,
    val visible: Boolean,
    val iconKey: String,
    val fallbackIcon: ImageVector,
    val center: Offset,
    val radius: Float,
    val accent: Color,
    val active: Boolean,
    val onAction: () -> Unit,
)

private data class OrderedHotkeySpec(
    val key: String,
    val fallbackIcon: ImageVector,
    val accent: Color,
    val active: Boolean,
    val onClick: () -> Unit,
)

internal fun computePortraitControlsTopPx(
    profile: SystemOverlayProfile,
    meta: PlatformLayoutMeta,
    rects: ResolvedControlRects,
): Float? = listOfNotNull(
    if (profile.showLeftAnalog && profile.useAnalogStick) rects.analogCenter.y - rects.analogRadius else null,
    if (profile.showDpad) rects.dpadCenter.y - rects.dpadRadius else null,
    if (meta.showCButtons) rects.cUpCenter.y - rects.cButtonRadius else null,
    if (profile.showABButtons) rects.btnBCenter.y - rects.btnBRadius else null,
    if (profile.showRightStick) rects.rightStickCenter.y - rects.rightStickRadius else null,
    if (meta.showStartButton) rects.startCenter.y - rects.startH * 0.5f else null,
    if (meta.showZButton) rects.selectCenter.y - rects.selectH * 0.5f else null,
    if (meta.showShoulders) rects.shoulderLCenter.y - rects.shoulderLH * 0.5f else null,
    if (meta.showShoulders) rects.shoulderRCenter.y - rects.shoulderRH * 0.5f else null,
    if (meta.showPlatActionPill) rects.platActionCenter.y - rects.platActionH * 0.5f else null,
).minOrNull()

internal fun computeLeftWingControlsTopPx(
    profile: SystemOverlayProfile,
    meta: PlatformLayoutMeta,
    rects: ResolvedControlRects,
): Float? = if (profile.swapDpadAndStick) computeAbSideControlsTopPx(profile, meta, rects) else computeDpadSideControlsTopPx(profile, meta, rects)

internal fun computeRightWingControlsTopPx(
    profile: SystemOverlayProfile,
    meta: PlatformLayoutMeta,
    rects: ResolvedControlRects,
): Float? = if (profile.swapDpadAndStick) computeDpadSideControlsTopPx(profile, meta, rects) else computeAbSideControlsTopPx(profile, meta, rects)

private fun computeDpadSideControlsTopPx(profile: SystemOverlayProfile, meta: PlatformLayoutMeta, rects: ResolvedControlRects): Float? = listOfNotNull(
    if (meta.showShoulders) rects.shoulderLCenter.y - rects.shoulderLH * 0.5f else null,
    if (meta.showZButton) rects.selectCenter.y - rects.selectH * 0.5f else null,
    if (profile.showLeftAnalog && profile.useAnalogStick) rects.analogCenter.y - rects.analogRadius else null,
    if (profile.showDpad && !meta.isArcadeSystem) rects.dpadCenter.y - rects.dpadRadius else null,
    if (meta.showStartButton && !meta.isArcadeSystem) rects.startCenter.y - rects.startH * 0.5f else null,
).minOrNull()

private fun computeAbSideControlsTopPx(profile: SystemOverlayProfile, meta: PlatformLayoutMeta, rects: ResolvedControlRects): Float? = listOfNotNull(
    if (meta.showShoulders) rects.shoulderRCenter.y - rects.shoulderRH * 0.5f else null,
    if (meta.showPlatActionPill) rects.platActionCenter.y - rects.platActionH * 0.5f else null,
    if (meta.showCButtons) rects.cUpCenter.y - rects.cButtonRadius else null,
    if (profile.showRightStick) rects.rightStickCenter.y - rects.rightStickRadius else null,
    if (profile.showABButtons) rects.btnBCenter.y - rects.btnBRadius else null,
    if (meta.showStartButton) rects.startCenter.y - rects.startH * 0.5f else null,
).minOrNull()

private fun buildOrderedHotkeys(
    context: android.content.Context,
    system: ConsoleSystem,
    profile: SystemOverlayProfile,
    meta: PlatformLayoutMeta,
    fastForwardActive: Boolean,
    rewindActive: Boolean,
    glow: Color,
    vibrator: Vibrator?,
    actions: DockActionCallbacks,
): List<OrderedHotkeySpec> {
    if (N64OverlayExtras.effectiveHotkeyPlacement(profile) == "minimal") {
        return listOf(
            OrderedHotkeySpec("MENU", Icons.Filled.Menu, Color.White, false) {
                triggerHapticTick(vibrator, profile.hapticsEnabled)
                actions.onOpenMenu()
            },
        )
    }
    val showQuick = profile.showQuickStrip
    val order = N64OverlayExtras.normalizeHotkeyOrder(profile.hotkeyOrder.ifEmpty { DEFAULT_HOTKEY_ORDER })
    return order.mapNotNull { key ->
        when (key) {
            "MENU" -> if (profile.showMenuBtn || !showQuick) OrderedHotkeySpec("MENU", Icons.Filled.Menu, Color.White, false) {
                triggerHapticTick(vibrator, profile.hapticsEnabled); actions.onOpenMenu()
            } else null
            "QUICK_SAVE" -> if (showQuick && profile.showQuickSaveBtn) OrderedHotkeySpec("QUICK_SAVE", Icons.Filled.Save, Color(0xFF38BDF8), false) {
                triggerHapticTick(vibrator, profile.hapticsEnabled); actions.onQuickSave()
            } else null
            "QUICK_LOAD" -> if (showQuick && profile.showQuickLoadBtn) OrderedHotkeySpec("QUICK_LOAD", Icons.Filled.Upload, Color(0xFFA855F7), false) {
                triggerHapticTick(vibrator, profile.hapticsEnabled); actions.onQuickLoad()
            } else null
            "FAST_FORWARD" -> if (showQuick && profile.showFastForwardBtn) OrderedHotkeySpec("FAST_FORWARD", Icons.Filled.FastForward, STORM_HOTKEY_CRIMSON, fastForwardActive) {
                triggerHapticTick(vibrator, profile.hapticsEnabled); actions.onToggleFastForward()
            } else null
            "REWIND" -> if (showQuick && profile.showRewindBtn) OrderedHotkeySpec(
                "REWIND",
                Icons.Filled.History,
                Color(0xFFA855F7),
                rewindActive,
            ) {
                triggerHapticTick(vibrator, profile.hapticsEnabled); actions.onRewindTap()
            } else null
            "SCREENSHOT" -> if (showQuick && profile.showScreenshotBtn) OrderedHotkeySpec("SCREENSHOT", Icons.Filled.CameraAlt, Color(0xFF00E5FF), false) {
                triggerHapticTick(vibrator, profile.hapticsEnabled); actions.onTakeScreenshot()
            } else null
            "STICK_TOGGLE" -> if (showQuick && profile.showStickToggleBtn) {
                val curMode = profile.effectiveLeftControlMode(system)
                val (stickIcon, stickActive) = when (curMode) {
                    1 -> Icons.Filled.SportsEsports to false
                    2 -> Icons.Filled.ControlCamera to true
                    else -> Icons.Filled.Gamepad to true
                }
                OrderedHotkeySpec("STICK_TOGGLE", stickIcon, STORM_HOTKEY_CRIMSON, stickActive) {
                    triggerHapticTick(vibrator, profile.hapticsEnabled)
                    val nextMode = if (meta.isArcadeSystem) (if (curMode == 2) 1 else 2) else ((curMode + 1) % 3)
                    N64Prefs.updateOverlayProfile(system) {
                        it.copy(
                            leftControlMode = nextMode,
                            useAnalogStick = nextMode != 0 || meta.isArcadeSystem,
                            showLeftAnalog = true,
                        )
                    }
                    N64Prefs.updateCoreConfig { it.copy(leftControlMode = nextMode) }
                    val modeName = if (meta.isArcadeSystem) {
                        if (nextMode == 2) {
                            n64UiString(context, "overlay_left_mode_arcade_floating", "Invisible Floating Arcade Stick")
                        } else {
                            n64UiString(context, "overlay_left_mode_arcade_lever", "8-Way Arcade Lever")
                        }
                    } else {
                        when (nextMode) {
                            1 -> n64UiString(context, "overlay_left_mode_stick", "Virtual Stick")
                            2 -> n64UiString(context, "overlay_left_mode_floating", "Invisible Floating Stick")
                            else -> n64UiString(context, "overlay_left_mode_dpad", "D-Pad")
                        }
                    }
                    actions.onShowToast?.invoke(modeName)
                }
            } else null
            "SWAP_SIDES" -> if (showQuick && profile.showSwapSidesBtn) OrderedHotkeySpec("SWAP_SIDES", Icons.Filled.SwapHoriz, STORM_HOTKEY_CRIMSON, profile.swapDpadAndStick) {
                triggerHapticTick(vibrator, profile.hapticsEnabled)
                val nextSwapped = !profile.swapDpadAndStick
                N64Prefs.updateOverlayProfile(system) { it.copy(swapDpadAndStick = nextSwapped) }
                N64Prefs.updateCoreConfig { it.copy(leftHandedMode = nextSwapped) }
            } else null
            else -> null
        }
    }
}

@Composable
internal fun GamepadHotkeysAndDockLayer(
    system: ConsoleSystem,
    profile: SystemOverlayProfile,
    meta: PlatformLayoutMeta,
    style: N64ButtonStyle,
    alpha: Float,
    fastForwardActive: Boolean,
    rewindActive: Boolean,
    ddMouseActive: Boolean,
    platformPopupOpen: Boolean,
    onTogglePlatformPopup: () -> Unit,
    onDismissPlatformPopup: () -> Unit,
    effectiveLayout: PlayfieldLayout,
    rects: ResolvedControlRects,
    touchState: GamepadTouchState,
    radialState: FastForwardRadialState,
    rewindRadialState: RewindRadialState,
    vibrator: Vibrator?,
    safeLeftPx: Float,
    safeTopPx: Float,
    actions: DockActionCallbacks,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val placement = N64OverlayExtras.effectiveHotkeyPlacement(profile)
    val hotkeyScale = profile.hotkeyScale.coerceIn(0.75f, 1.50f)
    val effectiveRewindActive = rewindActive

    val orderedHotkeys = remember(system, profile, meta, fastForwardActive, effectiveRewindActive, style.glow, actions) {
        buildOrderedHotkeys(context, system, profile, meta, fastForwardActive, effectiveRewindActive, style.glow, vibrator, actions)
    }
    val hasPlatformControls = hasSystemExtraControls(system, ddMouseActive)
    val ffGestureMod = Modifier.speedHotkeyGestures(
        gestureKey = radialState,
        isCurrentlyActive = fastForwardActive,
        sectorCount = FAST_FORWARD_RADIAL_SPEEDS.size,
        containerW = radialState.containerW,
        containerH = radialState.containerH,
        anchorRoot = radialState.anchorRoot,
        hoveredSector = radialState.hoveredSector,
        onHoveredSectorChanged = { radialState.hoveredSector = it },
        onOpenRadialAt = { radialState.openAt(it) },
        onSelectRadialSector = { idx ->
            FAST_FORWARD_RADIAL_SPEEDS.getOrNull(idx)?.let { opt ->
                actions.onSelectFastForwardSpeed?.invoke(opt.multiplier)
            }
            radialState.close()
        },
        onSetActive = { enabled, fromHold ->
            if (actions.onSetFastForwardActive != null) {
                actions.onSetFastForwardActive.invoke(enabled, fromHold)
            } else if (enabled != fastForwardActive) {
                actions.onToggleFastForward()
            }
        },
        vibrator = vibrator,
        hapticsEnabled = profile.hapticsEnabled,
    )
    val rewindGestureMod = Modifier.speedHotkeyGestures(
        gestureKey = rewindRadialState,
        isCurrentlyActive = effectiveRewindActive,
        sectorCount = REWIND_RADIAL_SPEEDS.size,
        containerW = rewindRadialState.containerW,
        containerH = rewindRadialState.containerH,
        anchorRoot = rewindRadialState.anchorRoot,
        hoveredSector = rewindRadialState.hoveredSector,
        onHoveredSectorChanged = { rewindRadialState.hoveredSector = it },
        onOpenRadialAt = { rewindRadialState.openAt(it) },
        onSelectRadialSector = { idx ->
            REWIND_RADIAL_SPEEDS.getOrNull(idx)?.let { opt ->
                actions.onSelectRewindSpeed?.invoke(opt.multiplier)
            }
            rewindRadialState.close()
        },
        onSetActive = { enabled, fromHold ->
            if (actions.onSetRewindActive != null) {
                actions.onSetRewindActive.invoke(enabled, fromHold)
            } else if (enabled) {
                actions.onRewindTap()
            }
        },
        vibrator = vibrator,
        hapticsEnabled = profile.hapticsEnabled,
    )

    val dockDescs = mapOf(
        "MENU" to stringResource(R.string.a11y_hotkey_menu),
        "QUICK_SAVE" to stringResource(R.string.a11y_hotkey_save),
        "QUICK_LOAD" to stringResource(R.string.a11y_hotkey_load),
        "FAST_FORWARD" to stringResource(R.string.a11y_hotkey_ff),
        "REWIND" to stringResource(R.string.a11y_hotkey_rewind),
        "SCREENSHOT" to stringResource(R.string.a11y_hotkey_screenshot),
        "STICK_TOGGLE" to stringResource(R.string.a11y_hotkey_mode),
        "SWAP_SIDES" to stringResource(R.string.a11y_hotkey_swap),
    )

    if (placement == "floating") {
        val showAnyQuick = profile.showQuickStrip
        val specs = listOf(
            FloatingBtnSpec(QuickActionId.MENU, profile.showMenuBtn || !showAnyQuick, "MENU", Icons.Filled.Menu, rects.menuCenter, rects.menuRadius * hotkeyScale, Color.White, false, actions.onOpenMenu),
            FloatingBtnSpec(QuickActionId.REWIND, showAnyQuick && profile.showRewindBtn, "REWIND", Icons.Filled.History, rects.rewindCenter, rects.rewindRadius * hotkeyScale, Color(0xFFA855F7), effectiveRewindActive, actions.onRewindTap),
            FloatingBtnSpec(QuickActionId.FAST_FORWARD, showAnyQuick && profile.showFastForwardBtn, "FAST_FORWARD", Icons.Filled.FastForward, rects.fastForwardCenter, rects.fastForwardRadius * hotkeyScale, STORM_HOTKEY_CRIMSON, fastForwardActive, actions.onToggleFastForward),
            FloatingBtnSpec(QuickActionId.QUICK_SAVE, showAnyQuick && profile.showQuickSaveBtn, "QUICK_SAVE", Icons.Filled.Save, rects.quickSaveCenter, rects.quickSaveRadius * hotkeyScale, Color(0xFF38BDF8), false, actions.onQuickSave),
            FloatingBtnSpec(QuickActionId.QUICK_LOAD, showAnyQuick && profile.showQuickLoadBtn, "QUICK_LOAD", Icons.Filled.Upload, rects.quickLoadCenter, rects.quickLoadRadius * hotkeyScale, Color(0xFFA855F7), false, actions.onQuickLoad),
            FloatingBtnSpec(QuickActionId.SCREENSHOT, showAnyQuick && profile.showScreenshotBtn, "SCREENSHOT", Icons.Filled.CameraAlt, rects.screenshotCenter, rects.screenshotRadius * hotkeyScale, Color(0xFF00E5FF), false, actions.onTakeScreenshot),
        )
        specs.forEach { spec ->
            val cb: () -> Unit = { triggerHapticTick(vibrator, profile.hapticsEnabled); spec.onAction() }
            val isFf = spec.id == QuickActionId.FAST_FORWARD
            val isRewind = spec.id == QuickActionId.REWIND
            if (isFf || isRewind) {
                touchState.quickBounds.remove(spec.id)
                touchState.quickCallbacks.remove(spec.id)
            } else {
                touchState.quickCallbacks[spec.id] = cb
            }
            if (spec.visible) {
                FloatingQuickActionButton(
                    icon = OverlayCustomizationKit.resolveIcon(profile.buttonIconOverrides[spec.iconKey]) ?: spec.fallbackIcon,
                    center = spec.center, radiusPx = spec.radius, accent = spec.accent,
                    borderGlow = if (isRewind) STORM_HOTKEY_REWIND_RING else STORM_HOTKEY_CRIMSON,
                    active = spec.active, alpha = alpha, hotkeyStyle = profile.hotkeyStyle,
                    pulseWhenActive = isFf || isRewind,
                    contentDescription = dockDescs[spec.iconKey],
                    gestureModifier = when {
                        isFf -> ffGestureMod
                        isRewind -> rewindGestureMod
                        else -> null
                    },
                    onBoundsChanged = { if (!isFf && !isRewind) touchState.quickBounds[spec.id] = it },
                    onClick = cb,
                )
            } else touchState.quickBounds.remove(spec.id)
        }
        if (hasPlatformControls) {
            Box(modifier = Modifier.fillMaxWidth().padding(top = with(density) { (safeTopPx + 4f).toDp() }), contentAlignment = Alignment.TopCenter) {
                SystemControlsToggleButton(system, ddMouseActive, style.glow, platformPopupOpen, profile.hotkeyStyle, onClick = onTogglePlatformPopup, pillMode = true)
            }
            if (platformPopupOpen) {
                Box(modifier = Modifier.fillMaxWidth().padding(top = with(density) { (safeTopPx + 4f).toDp() } + 34.dp), contentAlignment = Alignment.TopCenter) {
                    PlatformControlsPopupCard(system, ddMouseActive, style.glow, actions, onDismiss = onDismissPlatformPopup, modifier = Modifier.widthIn(min = 230.dp, max = 280.dp))
                }
            }
        }
        return
    }

    touchState.quickBounds.clear()
    touchState.quickCallbacks.clear()

    if (!effectiveLayout.isLandscape && !effectiveLayout.isStretchMode) {
        val dock = effectiveLayout.dockBarRect
        val dockW = with(density) { dock.width.toDp() }
        val dockH = with(density) { dock.height.toDp() }
        val swapped = profile.swapDpadAndStick
        val displayHotkeys = (if (swapped) orderedHotkeys.asReversed() else orderedHotkeys).take(8)
        val itemCount = displayHotkeys.size.coerceAtLeast(1)
        val sideMarginDp = 12.dp
        val availIconsW = (dockW - sideMarginDp * 2).coerceAtLeast(1.dp)
        val slotW = availIconsW / itemCount.toFloat()
        var gapDp = if (itemCount > 1) (slotW * 0.14f).coerceIn(3.dp, 8.dp) else 0.dp
        var maxBtnFit = if (itemCount > 1) {
            (availIconsW - gapDp * (itemCount - 1)) / itemCount.toFloat()
        } else {
            availIconsW
        }
        if (maxBtnFit < 28.dp && itemCount > 1) {
            gapDp = 3.dp
            maxBtnFit = (availIconsW - gapDp * (itemCount - 1)) / itemCount.toFloat()
        }
        val minBtnDp = minOf(16.dp, maxBtnFit).coerceAtLeast(12.dp)
        val btnSize = minOf(34.dp * hotkeyScale, maxBtnFit).coerceIn(minBtnDp, 38.dp)
        val iconSize = (btnSize * 0.53f).coerceIn(11.dp, 21.dp)

        Box(
            modifier = Modifier.offset { IntOffset(dock.left.roundToInt(), dock.top.roundToInt()) }.size(dockW, dockH)
                .background(STORM_HOTKEY_DOCK_BG)
                .drawBehind {
                    val strokePx = 0.8.dp.toPx()
                    val hairline = STORM_HOTKEY_CRIMSON.copy(alpha = 0.34f)
                    drawRect(color = hairline, topLeft = Offset.Zero, size = Size(size.width, strokePx))
                    drawRect(color = hairline, topLeft = Offset(0f, size.height - strokePx), size = Size(size.width, strokePx))
                },
            contentAlignment = Alignment.Center,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = sideMarginDp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(gapDp, Alignment.CenterHorizontally),
            ) {
                displayHotkeys.forEach { item ->
                    val isFf = item.key == "FAST_FORWARD"
                    val isRewind = item.key == "REWIND"
                    StormDrawerIconButton(
                        icon = OverlayCustomizationKit.resolveIcon(profile.buttonIconOverrides[item.key]) ?: item.fallbackIcon,
                        accent = item.accent,
                        borderGlow = if (isRewind) STORM_HOTKEY_REWIND_RING else STORM_HOTKEY_CRIMSON,
                        active = item.active,
                        onClick = item.onClick,
                        sizeDp = btnSize,
                        iconSizeDp = iconSize,
                        hotkeyStyle = profile.hotkeyStyle,
                        pulseWhenActive = isFf || isRewind,
                        contentDescription = dockDescs[item.key],
                        gestureModifier = when {
                            isFf -> ffGestureMod
                            isRewind -> rewindGestureMod
                            else -> null
                        },
                    )
                }
            }
        }
        if (hasPlatformControls) {
            Box(
                modifier = Modifier
                    .offset { IntOffset(0, (dock.bottom + with(density) { 4.dp.toPx() }).roundToInt()) }
                    .fillMaxWidth(),
                contentAlignment = Alignment.TopCenter,
            ) {
                SystemControlsToggleButton(system, ddMouseActive, style.glow, platformPopupOpen, profile.hotkeyStyle, onClick = onTogglePlatformPopup, pillMode = true)
            }
        }
    } else if (effectiveLayout.hasSideWings) {
        val lw = effectiveLayout.leftWingRect
        val rw = effectiveLayout.rightWingRect
        val lwDp = with(density) { lw.width.toDp() }
        val rwDp = with(density) { rw.width.toDp() }
        val topOffsetPx = with(density) { 4.dp.toPx() }
        val gap8Px = with(density) { 12.dp.toPx() }
        val leftControlsTopPx = computeLeftWingControlsTopPx(profile, meta, rects) ?: lw.bottom
        val rightControlsTopPx = computeRightWingControlsTopPx(profile, meta, rects) ?: rw.bottom
        val minWingClearancePx = with(density) { 48.dp.toPx() }
        val leftMaxHeightDp = with(density) { ((leftControlsTopPx - gap8Px).coerceAtLeast(lw.top + topOffsetPx + minWingClearancePx) - (lw.top + topOffsetPx)).coerceAtLeast(48f).toDp() }
        val rightMaxHeightDp = with(density) { ((rightControlsTopPx - gap8Px).coerceAtLeast(rw.top + topOffsetPx + minWingClearancePx) - (rw.top + topOffsetPx)).coerceAtLeast(48f).toDp() }

        val swapped = profile.swapDpadAndStick
        val splitIdx = (orderedHotkeys.size + 1) / 2
        val dpadWingHotkeys = orderedHotkeys.take(splitIdx)
        val abWingHotkeys = orderedHotkeys.drop(splitIdx)
        val leftHotkeys = if (swapped) abWingHotkeys else dpadWingHotkeys
        val rightHotkeys = if (swapped) dpadWingHotkeys else abWingHotkeys
        val wingHotkeyStyle = profile.hotkeyStyle
        val spacingDp = 6.dp
        val sharedWingW = minOf((lwDp - 8.dp).coerceAtLeast(32.dp), (rwDp - 8.dp).coerceAtLeast(32.dp))
        val dpadWingReservedDp = if (hasPlatformControls) 34.dp else 0.dp
        val leftReservedDp = if (swapped) 0.dp else dpadWingReservedDp
        val rightReservedDp = if (swapped) dpadWingReservedDp else 0.dp
        val sharedGridMaxH = minOf((leftMaxHeightDp - leftReservedDp).coerceAtLeast(24.dp), (rightMaxHeightDp - rightReservedDp).coerceAtLeast(24.dp))
        val maxRows = maxOf(if (leftHotkeys.size > 2) (leftHotkeys.size + 1) / 2 else 1, if (rightHotkeys.size > 2) (rightHotkeys.size + 1) / 2 else 1)
        val maxCols = if (leftHotkeys.size >= 2 || rightHotkeys.size >= 2) 2 else 1
        val desiredBtnDp = (46.dp * hotkeyScale).coerceIn(38.dp, 54.dp)
        val fitW = ((sharedWingW - spacingDp * (maxCols - 1)) / maxCols.toFloat()).coerceAtLeast(36.dp)
        val fitH = ((sharedGridMaxH - spacingDp * (maxRows - 1)) / maxRows.toFloat()).coerceAtLeast(34.dp)
        val symmetricBtnDp = minOf(desiredBtnDp, fitW, fitH).coerceIn(34.dp, 54.dp)

        @Composable
        fun LandscapeWingColumn(wingRect: Rect, wingWidthDp: Dp, maxHeightDp: Dp, items: List<OrderedHotkeySpec>, isDpadSide: Boolean, isLeftWing: Boolean) {
            val rows = if (items.isEmpty()) 0 else if (items.size > 2) (items.size + 1) / 2 else 1
            val gridH = if (rows == 0) 0.dp else symmetricBtnDp * rows + spacingDp * (rows - 1)
            val remainingAfterGrid = maxHeightDp - gridH - (if (items.isNotEmpty()) 4.dp else 0.dp)
            Column(
                modifier = Modifier.offset { IntOffset(wingRect.left.roundToInt(), (wingRect.top + topOffsetPx).roundToInt()) }.width(wingWidthDp).heightIn(max = maxHeightDp).clipToBounds().padding(horizontal = 4.dp),
                horizontalAlignment = if (isLeftWing) Alignment.Start else Alignment.End,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (items.isNotEmpty()) LandscapeWingHotkeysGrid(items, profile, style.glow, wingHotkeyStyle, symmetricBtnDp, spacingDp, ffGestureMod, rewindGestureMod, dockDescs)
                if (isDpadSide && hasPlatformControls && remainingAfterGrid >= 30.dp) {
                    SystemControlsToggleButton(system, ddMouseActive, style.glow, platformPopupOpen, wingHotkeyStyle, onClick = onTogglePlatformPopup, pillMode = true)
                }
            }
        }

        LandscapeWingColumn(lw, lwDp, leftMaxHeightDp, leftHotkeys, isDpadSide = !swapped, isLeftWing = true)
        LandscapeWingColumn(rw, rwDp, rightMaxHeightDp, rightHotkeys, isDpadSide = swapped, isLeftWing = false)
    } else {
        val handle = effectiveLayout.edgeHandleRect
        val hx = if (handle != Rect.Zero) handle.left.roundToInt() else safeLeftPx.roundToInt()
        val hy = if (handle != Rect.Zero) handle.top.roundToInt() else safeTopPx.roundToInt()
        val btnSize = (34.dp * hotkeyScale.coerceIn(0.80f, 1.25f)).coerceIn(28.dp, 42.dp)
        val iconSize = (btnSize * 0.52f).coerceIn(14.dp, 22.dp)
        val swapped = profile.swapDpadAndStick
        val displayHotkeys = if (swapped) orderedHotkeys.asReversed() else orderedHotkeys
        FlowRow(modifier = Modifier.offset { IntOffset(hx, hy) }.alpha(0.82f), horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            if (swapped && hasPlatformControls) SystemControlsToggleButton(system, ddMouseActive, style.glow, platformPopupOpen, profile.hotkeyStyle, onClick = onTogglePlatformPopup, pillMode = false, sizeDp = btnSize, iconSizeDp = iconSize)
            displayHotkeys.forEach { item ->
                val isFf = item.key == "FAST_FORWARD"
                val isRewind = item.key == "REWIND"
                StormDrawerIconButton(
                    icon = OverlayCustomizationKit.resolveIcon(profile.buttonIconOverrides[item.key]) ?: item.fallbackIcon,
                    accent = item.accent,
                    borderGlow = if (isRewind) STORM_HOTKEY_REWIND_RING else STORM_HOTKEY_CRIMSON,
                    active = item.active,
                    onClick = item.onClick,
                    sizeDp = btnSize,
                    iconSizeDp = iconSize,
                    hotkeyStyle = profile.hotkeyStyle,
                    pulseWhenActive = isFf || isRewind,
                    contentDescription = dockDescs[item.key],
                    gestureModifier = when {
                        isFf -> ffGestureMod
                        isRewind -> rewindGestureMod
                        else -> null
                    },
                )
            }
            if (!swapped && hasPlatformControls) SystemControlsToggleButton(system, ddMouseActive, style.glow, platformPopupOpen, profile.hotkeyStyle, onClick = onTogglePlatformPopup, pillMode = false, sizeDp = btnSize, iconSizeDp = iconSize)
        }
    }

    if (platformPopupOpen && hasPlatformControls) {
        if (!effectiveLayout.isLandscape && !effectiveLayout.isStretchMode) {
            val deck = effectiveLayout.controlsDeckRect
            val controlsTopPx = computePortraitControlsTopPx(profile, meta, rects) ?: deck.bottom
            val deckWDp = with(density) { deck.width.toDp() }
            val popupW = (deckWDp - 16.dp).coerceIn(220.dp, 300.dp)
            val topPx = effectiveLayout.dockBarRect.bottom + with(density) { 36.dp.toPx() }
            val maxHPx = (controlsTopPx - with(density) { 8.dp.toPx() } - topPx).coerceAtLeast(with(density) { 72.dp.toPx() })
            val leftPx = deck.center.x - with(density) { popupW.toPx() } * 0.5f
            PlatformControlsPopupCard(system, ddMouseActive, style.glow, actions, onDismiss = onDismissPlatformPopup, modifier = Modifier.offset { IntOffset(leftPx.roundToInt(), topPx.roundToInt()) }.width(popupW).heightIn(max = with(density) { maxHPx.toDp() }))
        } else if (effectiveLayout.hasSideWings) {
            val gameW = with(density) { effectiveLayout.gameRect.width.toDp() }
            val popupW = (gameW - 16.dp).coerceIn(224.dp, 286.dp)
            val leftPx = effectiveLayout.gameRect.center.x - with(density) { popupW.toPx() } * 0.5f
            val topPx = maxOf(safeTopPx + with(density) { 8.dp.toPx() }, with(density) { 12.dp.toPx() })
            PlatformControlsPopupCard(system, ddMouseActive, style.glow, actions, onDismiss = onDismissPlatformPopup, modifier = Modifier.offset { IntOffset(leftPx.roundToInt(), topPx.roundToInt()) }.width(popupW))
        } else {
            Box(modifier = Modifier.fillMaxWidth().padding(top = with(density) { safeTopPx.toDp() } + 44.dp), contentAlignment = Alignment.TopCenter) {
                PlatformControlsPopupCard(system, ddMouseActive, style.glow, actions, onDismiss = onDismissPlatformPopup, modifier = Modifier.widthIn(min = 230.dp, max = 280.dp))
            }
        }
    }
}

@Composable
private fun LandscapeWingHotkeysGrid(
    items: List<OrderedHotkeySpec>,
    profile: SystemOverlayProfile,
    glow: Color,
    hotkeyStyle: String,
    btnSizeDp: Dp,
    spacingDp: Dp,
    ffGestureMod: Modifier,
    rewindGestureMod: Modifier,
    dockDescs: Map<String, String>,
) {
    if (items.isEmpty()) return
    val cols = if (items.size > 2) 2 else items.size.coerceAtLeast(1)
    val iconSize = (btnSizeDp * 0.52f).coerceIn(13.dp, 26.dp)
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(spacingDp)) {
        items.chunked(cols).forEach { rowItems ->
            Row(horizontalArrangement = Arrangement.spacedBy(spacingDp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
                rowItems.forEach { item ->
                    val isFf = item.key == "FAST_FORWARD"
                    val isRewind = item.key == "REWIND"
                    Box(modifier = Modifier.size(btnSizeDp).aspectRatio(1f), contentAlignment = Alignment.Center) {
                        StormDrawerIconButton(
                            icon = OverlayCustomizationKit.resolveIcon(profile.buttonIconOverrides[item.key]) ?: item.fallbackIcon,
                            accent = item.accent,
                            borderGlow = if (isRewind) STORM_HOTKEY_REWIND_RING else STORM_HOTKEY_CRIMSON,
                            active = item.active,
                            onClick = item.onClick,
                            sizeDp = btnSizeDp,
                            iconSizeDp = iconSize,
                            hotkeyStyle = hotkeyStyle,
                            pulseWhenActive = isFf || isRewind,
                            contentDescription = dockDescs[item.key],
                            gestureModifier = when {
                                isFf -> ffGestureMod
                                isRewind -> rewindGestureMod
                                else -> null
                            },
                        )
                    }
                }
            }
        }
    }
}
