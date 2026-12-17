package com.stormn64.emulator.ui.emulator.overlay

import androidx.compose.ui.geometry.Offset
import com.stormn64.emulator.model.ConsoleSystem
import com.stormn64.emulator.model.RightStickMapping
import com.stormn64.emulator.model.SystemOverlayProfile

internal enum class QuickActionId {
    REWIND,
    FAST_FORWARD,
    QUICK_SAVE,
    QUICK_LOAD,
    SCREENSHOT,
    MENU,
}

internal data class PlatformLayoutMeta(
    val isFloatingHotkeys: Boolean,
    val isArcadeSystem: Boolean,
    val showShoulders: Boolean,
    val showZButton: Boolean,
    val showStartButton: Boolean,
    val showPlatActionPill: Boolean,
    val platActionLabel: String,
    val showCButtons: Boolean,
    val rightStickMapping: RightStickMapping,
)

internal fun resolvePlatformLayoutMeta(
    system: ConsoleSystem,
    profile: SystemOverlayProfile,
): PlatformLayoutMeta {
    val isArcadeSystem = system == ConsoleSystem.ALECK64
    val showPlat = (profile.showPlatformActions || profile.showShoulders) &&
        (system == ConsoleSystem.N64DD || system == ConsoleSystem.ALECK64 || system == ConsoleSystem.IQUE)
    val platLabel = when (system) {
        ConsoleSystem.N64DD -> "64DD"
        ConsoleSystem.ALECK64 -> "COIN"
        ConsoleSystem.IQUE -> "HOME"
        else -> ""
    }
    return PlatformLayoutMeta(
        isFloatingHotkeys = N64OverlayExtras.effectiveHotkeyPlacement(profile) == "floating",
        isArcadeSystem = isArcadeSystem,
        showShoulders = profile.showPlatformActions || profile.showShoulders,
        showZButton = profile.showStartSelect,
        showStartButton = profile.showStartSelect,
        showPlatActionPill = showPlat,
        platActionLabel = platLabel,
        showCButtons = profile.showCButtons && !profile.showRightStick,
        rightStickMapping = RightStickMapping.fromKey(profile.rightStickMapping),
    )
}

data class ResolvedControlRects(
    val dpadCenter: Offset,
    val dpadRadius: Float,
    val analogCenter: Offset,
    val analogRadius: Float,
    val cButtonsCenter: Offset,
    val cUpCenter: Offset,
    val cDownCenter: Offset,
    val cLeftCenter: Offset,
    val cRightCenter: Offset,
    val cButtonRadius: Float,
    val rightStickCenter: Offset,
    val rightStickRadius: Float,
    val btnACenter: Offset,
    val btnARadius: Float,
    val btnBCenter: Offset,
    val btnBRadius: Float,
    val turboACenter: Offset,
    val turboARadius: Float,
    val turboBCenter: Offset,
    val turboBRadius: Float,
    val selectCenter: Offset,
    val selectW: Float,
    val selectH: Float,
    val startCenter: Offset,
    val startW: Float,
    val startH: Float,
    val shoulderLCenter: Offset,
    val shoulderLW: Float,
    val shoulderLH: Float,
    val shoulderRCenter: Offset,
    val shoulderRW: Float,
    val shoulderRH: Float,
    val platActionCenter: Offset,
    val platActionW: Float,
    val platActionH: Float,
    val aleckTestCenter: Offset = Offset.Zero,
    val aleckTestW: Float = 0f,
    val aleckTestH: Float = 0f,
    val menuCenter: Offset,
    val menuRadius: Float,
    val rewindCenter: Offset,
    val rewindRadius: Float,
    val fastForwardCenter: Offset,
    val fastForwardRadius: Float,
    val quickSaveCenter: Offset,
    val quickSaveRadius: Float,
    val quickLoadCenter: Offset,
    val quickLoadRadius: Float,
    val screenshotCenter: Offset,
    val screenshotRadius: Float,
)

internal fun clampPointX(pt: Offset, halfW: Float, minBoundX: Float, maxBoundX: Float): Offset {
    val lo = minBoundX + halfW
    val hi = maxBoundX - halfW
    val clampedX = if (lo <= hi) pt.x.coerceIn(lo, hi) else (minBoundX + maxBoundX) * 0.5f
    return Offset(clampedX, pt.y)
}

internal fun ResolvedControlRects.mirroredHorizontally(axisSum: Float): ResolvedControlRects {
    fun m(pt: Offset): Offset = Offset(axisSum - pt.x, pt.y)
    return copy(
        dpadCenter = m(dpadCenter),
        analogCenter = m(analogCenter),
        cButtonsCenter = m(cButtonsCenter),
        cUpCenter = m(cUpCenter),
        cDownCenter = m(cDownCenter),
        cLeftCenter = m(cLeftCenter),
        cRightCenter = m(cRightCenter),
        rightStickCenter = m(rightStickCenter),
        btnACenter = m(btnACenter),
        btnBCenter = m(btnBCenter),
        turboACenter = m(turboACenter),
        turboBCenter = m(turboBCenter),
        selectCenter = m(selectCenter),
        startCenter = m(startCenter),
        shoulderLCenter = m(shoulderLCenter),
        shoulderRCenter = m(shoulderRCenter),
        platActionCenter = m(platActionCenter),
        aleckTestCenter = m(aleckTestCenter),
        menuCenter = m(menuCenter),
        rewindCenter = m(rewindCenter),
        fastForwardCenter = m(fastForwardCenter),
        quickSaveCenter = m(quickSaveCenter),
        quickLoadCenter = m(quickLoadCenter),
        screenshotCenter = m(screenshotCenter),
    )
}

internal fun ResolvedControlRects.clampedHorizontally(minBoundX: Float, maxBoundX: Float): ResolvedControlRects = copy(
    dpadCenter = clampPointX(dpadCenter, dpadRadius, minBoundX, maxBoundX),
    analogCenter = clampPointX(analogCenter, analogRadius, minBoundX, maxBoundX),
    cButtonsCenter = clampPointX(cButtonsCenter, cButtonRadius, minBoundX, maxBoundX),
    cUpCenter = clampPointX(cUpCenter, cButtonRadius, minBoundX, maxBoundX),
    cDownCenter = clampPointX(cDownCenter, cButtonRadius, minBoundX, maxBoundX),
    cLeftCenter = clampPointX(cLeftCenter, cButtonRadius, minBoundX, maxBoundX),
    cRightCenter = clampPointX(cRightCenter, cButtonRadius, minBoundX, maxBoundX),
    rightStickCenter = clampPointX(rightStickCenter, rightStickRadius, minBoundX, maxBoundX),
    btnACenter = clampPointX(btnACenter, btnARadius, minBoundX, maxBoundX),
    btnBCenter = clampPointX(btnBCenter, btnBRadius, minBoundX, maxBoundX),
    turboACenter = clampPointX(turboACenter, turboARadius, minBoundX, maxBoundX),
    turboBCenter = clampPointX(turboBCenter, turboBRadius, minBoundX, maxBoundX),
    selectCenter = clampPointX(selectCenter, selectW * 0.5f, minBoundX, maxBoundX),
    startCenter = clampPointX(startCenter, startW * 0.5f, minBoundX, maxBoundX),
    shoulderLCenter = clampPointX(shoulderLCenter, shoulderLW * 0.5f, minBoundX, maxBoundX),
    shoulderRCenter = clampPointX(shoulderRCenter, shoulderRW * 0.5f, minBoundX, maxBoundX),
    platActionCenter = clampPointX(platActionCenter, platActionW * 0.5f, minBoundX, maxBoundX),
    aleckTestCenter = if (aleckTestW > 1f) clampPointX(aleckTestCenter, aleckTestW * 0.5f, minBoundX, maxBoundX) else aleckTestCenter,
    menuCenter = clampPointX(menuCenter, menuRadius, minBoundX, maxBoundX),
    rewindCenter = clampPointX(rewindCenter, rewindRadius, minBoundX, maxBoundX),
    fastForwardCenter = clampPointX(fastForwardCenter, fastForwardRadius, minBoundX, maxBoundX),
    quickSaveCenter = clampPointX(quickSaveCenter, quickSaveRadius, minBoundX, maxBoundX),
    quickLoadCenter = clampPointX(quickLoadCenter, quickLoadRadius, minBoundX, maxBoundX),
    screenshotCenter = clampPointX(screenshotCenter, screenshotRadius, minBoundX, maxBoundX),
)
