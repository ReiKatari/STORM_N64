package com.stormn64.emulator.ui.emulator.overlay

import androidx.compose.ui.geometry.Offset
import com.stormn64.emulator.model.ConsoleSystem
import com.stormn64.emulator.model.CustomControlPos
import com.stormn64.emulator.model.OrientationControlsLayout
import com.stormn64.emulator.model.OverlayLayoutPreset
import com.stormn64.emulator.model.SystemOverlayProfile
import com.stormn64.emulator.ui.emulator.skin.N64SkinId
import kotlin.math.roundToInt

internal data class LayoutMeasureEnv(
    val w: Float,
    val h: Float,
    val d: Float,
    val safeLeftPx: Float,
    val safeTopPx: Float,
    val safeRightPx: Float,
    val safeBottomPx: Float,
    val safeW: Float,
    val safeH: Float,
    val layout: PlayfieldLayout,
    val system: ConsoleSystem,
    val profile: SystemOverlayProfile,
    val preset: OverlayLayoutPreset,
    val isFloatingHotkeys: Boolean,
    val activeControls: OrientationControlsLayout,
    val baseScale: Float,
    val dpadR: Float,
    val analogR: Float,
    val cBtnR: Float,
    val rStickR: Float,
    val baseAbR: Float,
    val btnAR: Float,
    val btnBR: Float,
    val selectW: Float,
    val selectH: Float,
    val startW: Float,
    val startH: Float,
    val startD: Float,
    val shLW: Float,
    val shLH: Float,
    val shRW: Float,
    val shRH: Float,
    val platW: Float,
    val platH: Float,
    val baseQBtnR: Float,
) {
    fun dpPx(v: Float): Float = v * d
    fun ctrlScale(s: Float): Float = s.coerceIn(0.60f, 1.60f)

    fun clampPos(pos: CustomControlPos, halfW: Float, halfH: Float = halfW): Offset {
        val minX = safeLeftPx + halfW + 4f
        val maxX = (w - safeRightPx - halfW - 4f).coerceAtLeast(minX)
        val minY = safeTopPx + halfH + 4f
        val maxY = (h - safeBottomPx - halfH - 4f).coerceAtLeast(minY)
        return Offset(
            (safeLeftPx + safeW * pos.xFraction).coerceIn(minX, maxX),
            (safeTopPx + safeH * pos.yFraction).coerceIn(minY, maxY),
        )
    }
}

fun computeOverlayControlRects(
    width: Float,
    height: Float,
    system: ConsoleSystem,
    profile: SystemOverlayProfile,
    safeLeftPx: Float = 0f,
    safeTopPx: Float = 0f,
    safeRightPx: Float = 0f,
    safeBottomPx: Float = 0f,
    densityPx: Float = 3.0f,
    playfieldLayout: PlayfieldLayout? = null,
): ResolvedControlRects {
    val w = width.coerceAtLeast(1f)
    val h = height.coerceAtLeast(1f)
    val d = densityPx.coerceIn(1.5f, 4.5f)
    fun dpPx(v: Float): Float = v * d
    fun ctrlScale(s: Float): Float = s.coerceIn(0.60f, 1.60f)

    val layout = playfieldLayout ?: PlayfieldLayoutSolver.solve(
        containerW = w.roundToInt(), containerH = h.roundToInt(),
        nativeW = 320, nativeH = 240, skinId = N64SkinId.NONE, aspectMode = 0, customScreen = null,
        safeLeftPx = safeLeftPx, safeTopPx = safeTopPx, safeRightPx = safeRightPx, safeBottomPx = safeBottomPx, densityPx = d,
    )

    val isLandscape = layout.isLandscape
    val preset = OverlayLayoutPreset.fromKey(profile.layoutPreset)
    val baseScale = (profile.scalePercent.coerceIn(70, 140) / 100f)
    val activeControls = if (isLandscape) profile.landscapeControls else profile.portraitControls
    val safeW = (w - safeLeftPx - safeRightPx).coerceAtLeast(1f)
    val safeH = (h - safeTopPx - safeBottomPx).coerceAtLeast(1f)
    val minDim = minOf(w, h)

    val dpadR = (minDim * (if (isLandscape) 0.180f else 0.172f) * baseScale * ctrlScale(activeControls.dpadPos.scale))
        .coerceIn(dpPx(42f), dpPx(84f))
    val analogR = (minDim * (if (isLandscape) 0.144f else 0.130f) * baseScale * ctrlScale(activeControls.analogPos.scale))
        .coerceIn(dpPx(34f), dpPx(60f))
    val cBtnR = (minDim * (if (isLandscape) 0.072f else 0.062f) * baseScale * ctrlScale(activeControls.cButtonsPos.scale))
        .coerceIn(dpPx(17f), dpPx(33f))
    val rStickR = (minDim * 0.124f * baseScale * ctrlScale(activeControls.rightStickPos.scale))
        .coerceIn(dpPx(34f), dpPx(64f))
    val baseAbR = (minDim * (if (isLandscape) 0.084f else 0.078f) * baseScale).coerceIn(dpPx(22f), dpPx(37f))
    val abClusterScale = ctrlScale(activeControls.abPos.scale)
    val btnAR = (baseAbR * if (profile.separateABButtons) ctrlScale(activeControls.btnAPos.scale) else abClusterScale).coerceIn(dpPx(18f), dpPx(42f))
    val btnBR = (baseAbR * 0.96f * if (profile.separateABButtons) ctrlScale(activeControls.btnBPos.scale) else abClusterScale).coerceIn(dpPx(17f), dpPx(40f))

    val basePillW = (minDim * 0.158f * baseScale).coerceIn(dpPx(46f), dpPx(74f))
    val selectW = (basePillW * ctrlScale(activeControls.selectPos.scale)).coerceIn(dpPx(38f), dpPx(88f))
    val startW = (basePillW * ctrlScale(activeControls.startPos.scale)).coerceIn(dpPx(38f), dpPx(88f))
    val startD = (minDim * (if (isLandscape) 0.124f else 0.122f) * baseScale * ctrlScale(activeControls.startPos.scale))
        .coerceIn(dpPx(34f), dpPx(54f))
    val baseShW = (minDim * 0.198f * baseScale).coerceIn(dpPx(54f), dpPx(84f))
    val shLW = (baseShW * ctrlScale(activeControls.lPos.scale)).coerceIn(dpPx(42f), dpPx(98f))
    val shRW = (baseShW * ctrlScale(activeControls.rPos.scale)).coerceIn(dpPx(42f), dpPx(98f))
    val platW = (basePillW * 1.06f * ctrlScale(activeControls.platActionPos.scale)).coerceIn(dpPx(36f), dpPx(76f))

    val env = LayoutMeasureEnv(
        w = w, h = h, d = d, safeLeftPx = safeLeftPx, safeTopPx = safeTopPx, safeRightPx = safeRightPx, safeBottomPx = safeBottomPx,
        safeW = safeW, safeH = safeH, layout = layout, system = system, profile = profile, preset = preset,
        isFloatingHotkeys = N64OverlayExtras.effectiveHotkeyPlacement(profile) == "floating", activeControls = activeControls,
        baseScale = baseScale, dpadR = dpadR, analogR = analogR, cBtnR = cBtnR, rStickR = rStickR, baseAbR = baseAbR,
        btnAR = btnAR, btnBR = btnBR,
        selectW = selectW, selectH = selectW * 0.39f, startW = startW, startH = startW * 0.39f, startD = startD,
        shLW = shLW, shLH = shLW * 0.40f, shRW = shRW, shRH = shRW * 0.40f,
        platW = platW, platH = platW * 0.40f,
        baseQBtnR = (minDim * 0.044f * baseScale).coerceIn(dpPx(14f), dpPx(20f)),
    )

    return when {
        preset == OverlayLayoutPreset.CUSTOM -> {
            val raw = computeCustomControlRects(env)
            val rects = if (profile.swapDpadAndStick) raw.mirroredHorizontally(safeLeftPx + (w - safeRightPx)) else raw
            rects.clampedHorizontally(safeLeftPx, w - safeRightPx)
        }
        !isLandscape -> {
            val raw = computePortraitControlRects(env)
            val rects = if (profile.swapDpadAndStick) {
                raw.mirroredHorizontally(layout.controlsDeckRect.left + layout.controlsDeckRect.right)
            } else {
                raw
            }
            rects.clampedHorizontally(safeLeftPx, w - safeRightPx)
        }
        else -> computeLandscapeControlRects(env)
    }
}

private fun computeCustomControlRects(env: LayoutMeasureEnv): ResolvedControlRects = with(env) {
    val dpadC = clampPos(activeControls.dpadPos, dpadR)
    val analogC = clampPos(activeControls.analogPos, analogR)
    val spacingFactor = (profile.abSpacingPercent.coerceIn(100, 180) / 100f)
    val cStep = (cBtnR * 2.18f * (0.85f + 0.15f * spacingFactor)).coerceAtLeast(cBtnR * 2.12f)
    val cSpan = cStep + cBtnR
    val cCenter = Offset(
        (safeLeftPx + safeW * activeControls.cButtonsPos.xFraction).coerceIn(safeLeftPx + cSpan + 4f, (w - safeRightPx - cSpan - 4f).coerceAtLeast(safeLeftPx + cSpan + 4f)),
        (safeTopPx + safeH * activeControls.cButtonsPos.yFraction).coerceIn(safeTopPx + cSpan + 4f, (h - safeBottomPx - cSpan - 4f).coerceAtLeast(safeTopPx + cSpan + 4f)),
    )
    val cUp = Offset(cCenter.x, cCenter.y - cStep)
    val cDown = Offset(cCenter.x, cCenter.y + cStep)
    val cLeft = Offset(cCenter.x - cStep, cCenter.y)
    val cRight = Offset(cCenter.x + cStep, cCenter.y)

    val btnA: Offset
    val btnB: Offset
    if (profile.separateABButtons) {
        btnA = clampPos(activeControls.btnAPos, btnAR)
        btnB = clampPos(activeControls.btnBPos, btnBR)
    } else {
        val abBase = Offset(safeLeftPx + safeW * activeControls.abPos.xFraction, safeTopPx + safeH * activeControls.abPos.yFraction)
        val diagX = maxOf(btnAR, btnBR) * 1.08f * spacingFactor
        val diagY = maxOf(btnAR, btnBR) * 0.94f * spacingFactor
        val cx = abBase.x.coerceIn(safeLeftPx + btnBR + diagX + 6f, (w - safeRightPx - btnAR - diagX - 6f).coerceAtLeast(safeLeftPx + btnBR + diagX + 6f))
        val cy = abBase.y.coerceIn(safeTopPx + btnBR + diagY + 6f, (h - safeBottomPx - btnAR - diagY - 6f).coerceAtLeast(safeTopPx + btnBR + diagY + 6f))
        btnA = Offset(cx + diagX, cy + diagY)
        btnB = Offset(cx - diagX, cy - diagY)
    }

    val baseTurboR = (baseAbR * 0.72f).coerceIn(dpPx(13f), dpPx(22f))
    val turboAR = (baseTurboR * ctrlScale(activeControls.turboAPos.scale)).coerceIn(dpPx(12f), dpPx(26f))
    val turboBR = (baseTurboR * ctrlScale(activeControls.turboBPos.scale)).coerceIn(dpPx(12f), dpPx(26f))
    fun clampQuick(pos: CustomControlPos): Pair<Offset, Float> {
        val r = (baseQBtnR * ctrlScale(pos.scale)).coerceIn(dpPx(14f), dpPx(30f))
        return clampPos(pos, r) to r
    }
    val (menuC, menuR) = clampQuick(activeControls.menuBtnPos)
    val (rewC, rewR) = clampQuick(activeControls.rewindBtnPos)
    val (ffC, ffR) = clampQuick(activeControls.fastForwardBtnPos)
    val (qsC, qsR) = clampQuick(activeControls.quickSaveBtnPos)
    val (qlC, qlR) = clampQuick(activeControls.quickLoadBtnPos)
    val (shC, shR) = clampQuick(activeControls.screenshotBtnPos)

    val isRoundStart = system != ConsoleSystem.ALECK64
    val effStartW = if (isRoundStart) startD else startW
    val effStartH = if (isRoundStart) startD else startH

    ResolvedControlRects(
        dpadCenter = dpadC, dpadRadius = dpadR,
        analogCenter = analogC, analogRadius = analogR,
        cButtonsCenter = cCenter, cUpCenter = cUp, cDownCenter = cDown, cLeftCenter = cLeft, cRightCenter = cRight, cButtonRadius = cBtnR,
        rightStickCenter = clampPos(activeControls.rightStickPos, rStickR), rightStickRadius = rStickR,
        btnACenter = btnA, btnARadius = btnAR, btnBCenter = btnB, btnBRadius = btnBR,
        turboACenter = clampPos(activeControls.turboAPos, turboAR), turboARadius = turboAR,
        turboBCenter = clampPos(activeControls.turboBPos, turboBR), turboBRadius = turboBR,
        selectCenter = clampPos(activeControls.selectPos, selectW * 0.5f, selectH * 0.5f), selectW = selectW, selectH = selectH,
        startCenter = clampPos(activeControls.startPos, effStartW * 0.5f, effStartH * 0.5f), startW = effStartW, startH = effStartH,
        shoulderLCenter = clampPos(activeControls.lPos, shLW * 0.5f, shLH * 0.5f), shoulderLW = shLW, shoulderLH = shLH,
        shoulderRCenter = clampPos(activeControls.rPos, shRW * 0.5f, shRH * 0.5f), shoulderRW = shRW, shoulderRH = shRH,
        platActionCenter = clampPos(activeControls.platActionPos, platW * 0.5f, platH * 0.5f), platActionW = platW, platActionH = platH,
        menuCenter = menuC, menuRadius = menuR, rewindCenter = rewC, rewindRadius = rewR,
        fastForwardCenter = ffC, fastForwardRadius = ffR, quickSaveCenter = qsC, quickSaveRadius = qsR,
        quickLoadCenter = qlC, quickLoadRadius = qlR, screenshotCenter = shC, screenshotRadius = shR,
    )
}

private fun computePortraitQuickOffsets(env: LayoutMeasureEnv): Pair<List<Offset>, Float> = with(env) {
    val dock = layout.dockBarRect
    val deck = layout.controlsDeckRect
    val hasPlatItem = system == ConsoleSystem.N64DD || system == ConsoleSystem.IQUE || system == ConsoleSystem.ALECK64
    val dockItemsCount = if (hasPlatItem) 9 else 8
    val dockAvailW = (dock.width - dpPx(52f) - dpPx(16f)).coerceAtLeast(dpPx(120f))
    val dockSlotW = dockAvailW / dockItemsCount.toFloat()
    val dockGapPx = (dockSlotW * 0.14f).coerceIn(dpPx(4f), dpPx(8f))
    val dockDiamPx = ((dockAvailW - dockGapPx * (dockItemsCount - 1)) / dockItemsCount.toFloat()).coerceIn(dpPx(28f), dpPx(38f))
    val qR = minOf(dockDiamPx * 0.5f, dock.height * 0.41f).coerceAtLeast(dpPx(12f))
    fun dockSlot(idx: Int, total: Int): Offset {
        val padX = qR + dpPx(8f)
        val span = (dock.width - padX * 2f).coerceAtLeast(1f)
        val frac = if (total <= 1) 0.5f else idx.toFloat() / (total - 1).toFloat()
        return Offset(dock.left + padX + span * frac, dock.center.y)
    }
    val quickOffsets = if (isFloatingHotkeys) {
        val y = (deck.top + qR + dpPx(6f)).coerceAtMost(deck.bottom - qR)
        listOf(
            activeControls.menuBtnPos, activeControls.rewindBtnPos, activeControls.fastForwardBtnPos,
            activeControls.quickSaveBtnPos, activeControls.quickLoadBtnPos, activeControls.screenshotBtnPos,
        ).map { Offset((safeLeftPx + safeW * it.xFraction).coerceIn(safeLeftPx + qR + 4f, w - safeRightPx - qR - 4f), y) }
    } else {
        List(6) { idx -> dockSlot(idx, 6) }
    }
    return quickOffsets to qR
}

private fun computePortraitControlRects(env: LayoutMeasureEnv): ResolvedControlRects = with(env) {
    val (quickOffsets, qR) = computePortraitQuickOffsets(env)
    val raw = when (system) {
        ConsoleSystem.ALECK64 -> computeAleck64PortraitRects(env, quickOffsets, qR)
        ConsoleSystem.IQUE -> computeIquePortraitRects(env, quickOffsets, qR)
        else -> computeN64TridentPortraitRects(env, quickOffsets, qR)
    }
    return anchorPortraitDeckToBottom(raw, env)
}

/**
 * Real Nintendo 64 & 64DD 3-Prong Trident Portrait Layout:
 * Top: L (left shoulder), Z (upper-left-center shoulder), 64DD (center, N64DD only), R (right shoulder).
 * Iconic Horizontal Face Band: Left D-Pad, Center Red Round START, Right Green B -> Blue A, Upper-Right Yellow C-Diamond.
 * Center Prong: Octagonal-gated Analog Stick directly beneath START (compact real-hardware gap).
 */
private fun computeN64TridentPortraitRects(
    env: LayoutMeasureEnv,
    quickOffsets: List<Offset>,
    qR: Float,
): ResolvedControlRects = with(env) {
    val deck = layout.controlsDeckRect
    val deckTop = if (isFloatingHotkeys) {
        maxOf(deck.top, (quickOffsets.firstOrNull()?.y ?: deck.top) + qR + dpPx(8f))
    } else {
        deck.top
    }
    val deckBot = deck.bottom
    val padY = dpPx(8f)
    val centerX = safeLeftPx + safeW * 0.50f

    val topRowY = (deckTop + shLH * 0.5f + padY).coerceAtMost(deckBot - shLH * 0.5f - padY)
    val lMaxX = if (system == ConsoleSystem.N64DD) safeLeftPx + safeW * 0.22f else safeLeftPx + safeW * 0.26f
    val shLCenter = Offset(
        (safeLeftPx + safeW * 0.135f).coerceIn(safeLeftPx + shLW * 0.5f + dpPx(6f), lMaxX.coerceAtLeast(safeLeftPx + shLW * 0.5f + dpPx(6f))),
        topRowY,
    )
    val shRCenter = Offset(
        (safeLeftPx + safeW * 0.865f).coerceIn(safeLeftPx + safeW * 0.74f, w - safeRightPx - shRW * 0.5f - dpPx(6f)),
        topRowY,
    )
    val platC = Offset(
        centerX,
        topRowY,
    )
    val zGap = dpPx(14f)
    val zDesiredX = maxOf(safeLeftPx + safeW * 0.34f, shLCenter.x + shLW * 0.5f + selectW * 0.5f + zGap)
    val zMaxRightX = if (system == ConsoleSystem.N64DD) {
        platC.x - platW * 0.5f - dpPx(8f)
    } else {
        shRCenter.x - shRW * 0.5f - dpPx(12f)
    }
    val selectC = if (zDesiredX + selectW * 0.5f <= zMaxRightX) {
        Offset(zDesiredX, (topRowY + dpPx(3f)).coerceAtMost(deckBot - selectH * 0.5f - dpPx(8f)))
    } else {
        Offset(
            shLCenter.x + dpPx(14f),
            (shLCenter.y + shLH * 0.5f + selectH * 0.5f + dpPx(8f)).coerceAtMost(deckBot - selectH * 0.5f - dpPx(8f)),
        )
    }

    val topFloor = maxOf(
        shLCenter.y + shLH * 0.5f,
        shRCenter.y + shRH * 0.5f,
        selectC.y + selectH * 0.5f,
        if (system == ConsoleSystem.N64DD) platC.y + platH * 0.5f else 0f,
    ) + dpPx(10f)
    val deckAvailH = (deckBot - dpPx(10f) - topFloor).coerceAtLeast(dpPx(120f))

    var effStartD = startD
    var effAnalogR = analogR
    var effDpadR = dpadR
    val gapSA = dpPx(16f)
    val needCenterH = effStartD + gapSA + effAnalogR * 2f
    if (needCenterH > deckAvailH * 0.84f) {
        val ratio = ((deckAvailH * 0.84f) / needCenterH).coerceIn(0.45f, 1f)
        effStartD *= ratio; effAnalogR *= ratio; effDpadR *= ratio
    }
    val startR = effStartD * 0.5f

    // Center prong: Round Red START along horizontal face band, Analog Stick directly below
    val desiredFaceDrop = (deckAvailH * 0.16f).coerceIn(dpPx(16f), dpPx(44f))
    val maxFaceY = (deckBot - dpPx(22f) - effAnalogR * 2f - gapSA - startR).coerceAtLeast(topFloor + startR)
    val faceBandY = (topFloor + maxOf(effDpadR, startR) + desiredFaceDrop * 0.5f)
        .coerceIn(topFloor + maxOf(effDpadR, startR), maxFaceY)
    val startC = Offset(centerX, faceBandY)
    val analogC = Offset(
        centerX,
        (startC.y + startR + gapSA + effAnalogR).coerceAtMost(deckBot - dpPx(10f) - effAnalogR),
    )

    // Left prong: D-Pad horizontally aligned with START (generous NES/SNES cross size)
    val dpadRightLimit = minOf(centerX - startR - dpPx(6f), centerX - effAnalogR - dpPx(4f))
    val dpadMaxRByW = ((dpadRightLimit - (safeLeftPx + dpPx(4f))) * 0.5f).coerceAtLeast(dpPx(28f))
    if (effDpadR > dpadMaxRByW) effDpadR = dpadMaxRByW
    val dpadX = (safeLeftPx + safeW * (if (preset == OverlayLayoutPreset.WIDE_GRIP) 0.165f else 0.180f))
        .coerceIn(safeLeftPx + effDpadR + dpPx(4f), (dpadRightLimit - effDpadR).coerceAtLeast(safeLeftPx + effDpadR + dpPx(4f)))
    val dpadC = Offset(dpadX, faceBandY.coerceIn(topFloor + effDpadR, (deckBot - dpPx(10f) - effDpadR).coerceAtLeast(topFloor + effDpadR)))

    // Right prong: Enlarged Yellow C-Diamond upper-right + Green B (left of C) & Blue A (down-right from B)
    val rightZoneMinX = centerX + startR + dpPx(8f)
    val stickRightLimitX = centerX + effAnalogR + dpPx(8f)
    val rightMaxX = w - safeRightPx - dpPx(4f)
    val rightSpanW = (rightMaxX - rightZoneMinX).coerceAtLeast(dpPx(84f))

    val spacingFactor = (profile.abSpacingPercent.coerceIn(100, 180) / 100f)
    var effCBtnR = cBtnR
    var cStep = effCBtnR * (2.14f + 0.06f * spacingFactor)
    val maxCSpanW = (rightSpanW * 0.36f).coerceAtLeast(dpPx(32f))
    if (cStep + effCBtnR > maxCSpanW) {
        val r = maxCSpanW / (cStep + effCBtnR)
        effCBtnR *= r; cStep *= r
    }
    var effRStickR = minOf(rStickR, maxCSpanW)
    var effBtnAR = btnAR
    var effBtnBR = btnBR
    val maxAbR = (rightSpanW * 0.16f).coerceAtLeast(dpPx(13f))
    if (effBtnAR > maxAbR) {
        val r = maxAbR / effBtnAR
        effBtnAR *= r; effBtnBR *= r
    }

    val baseTurboR = (baseAbR * 0.66f).coerceIn(dpPx(11f), dpPx(19f))
    var turboAR = (baseTurboR * ctrlScale(activeControls.turboAPos.scale)).coerceIn(dpPx(10f), dpPx(21f))
    var turboBR = (baseTurboR * ctrlScale(activeControls.turboBPos.scale)).coerceIn(dpPx(10f), dpPx(21f))
    val rightTop = shRCenter.y + shRH * 0.5f + dpPx(8f)
    val rightBot = deckBot - dpPx(10f)
    val turboGap = dpPx(8f)
    val availRightH = (rightBot - rightTop).coerceAtLeast(dpPx(96f))

    val upperHalfH = if (profile.showRightStick) effRStickR else (cStep + effCBtnR)
    val bToAGapY = dpPx(4f)
    val neededRightH = upperHalfH * 2f + dpPx(4f) + effBtnBR * 2f + effBtnAR * 2f + bToAGapY +
        if (profile.showTurboButtons) (maxOf(turboAR, turboBR) * 2f + turboGap) else 0f
    if (neededRightH > availRightH) {
        val ratio = (availRightH / neededRightH).coerceIn(0.40f, 1f)
        effCBtnR *= ratio; cStep *= ratio; effRStickR *= ratio
        effBtnAR *= ratio; effBtnBR *= ratio; turboAR *= ratio; turboBR *= ratio
    }

    val cSpan = if (profile.showRightStick) effRStickR else (cStep + effCBtnR)
    val cCenterX = (rightMaxX - cSpan - dpPx(2f)).coerceAtLeast(rightZoneMinX + cSpan)
    val cCenterY = (faceBandY - dpPx(24f)).coerceIn(
        rightTop + cSpan + dpPx(2f),
        (rightBot - cSpan - effBtnAR * 2f - effBtnBR * 2f - dpPx(12f)).coerceAtLeast(rightTop + cSpan + dpPx(2f)),
    )
    val cCenter = Offset(cCenterX, cCenterY)
    val cUp = Offset(cCenter.x, cCenter.y - cStep)
    val cDown = Offset(cCenter.x, cCenter.y + cStep)
    val cLeft = Offset(cCenter.x - cStep, cCenter.y)
    val cRight = Offset(cCenter.x + cStep, cCenter.y)
    val rightStickC = Offset(cCenter.x, cCenter.y)

    val cLeftEdge = if (profile.showRightStick) (rightStickC.x - effRStickR) else (cLeft.x - effCBtnR)
    val cBotEdge = if (profile.showRightStick) (rightStickC.y + effRStickR) else (cDown.y + effCBtnR)
    val cDownLeftEdge = if (profile.showRightStick) (rightStickC.x - effRStickR) else (cDown.x - effCBtnR)
    val bXLimit = (cLeftEdge - effBtnBR - dpPx(4f)).coerceAtLeast(rightZoneMinX + effBtnBR)
    val bDesiredX = (safeLeftPx + safeW * 0.650f).coerceIn(rightZoneMinX + effBtnBR, bXLimit)
    val bClearAboveStick = bDesiredX - effBtnBR < stickRightLimitX
    val bMaxY = if (bClearAboveStick) (analogC.y - effAnalogR - dpPx(4f) - effBtnBR) else (rightBot - effBtnBR)
    val bDesiredY = (faceBandY + dpPx(10f)).coerceIn(topFloor + effBtnBR, bMaxY.coerceAtLeast(topFloor + effBtnBR))
    val collidesCHoriz = (bDesiredX + effBtnBR > cLeftEdge - dpPx(2f)) ||
        (bDesiredX + effBtnBR > cDownLeftEdge - dpPx(2f) && bDesiredY - effBtnBR < cBotEdge + dpPx(2f))
    val btnB = if (collidesCHoriz) {
        Offset(
            maxOf(bDesiredX, stickRightLimitX + effBtnBR),
            maxOf(bDesiredY, cBotEdge + effBtnBR + dpPx(4f)),
        )
    } else {
        Offset(bDesiredX, bDesiredY)
    }

    val turboY = rightBot - maxOf(turboAR, turboBR)
    val aBotLimit = if (profile.showTurboButtons) (turboY - maxOf(turboAR, turboBR) - turboGap) else rightBot
    val aMinX = maxOf(stickRightLimitX + effBtnAR, btnB.x + dpPx(24f) * (0.85f + 0.15f * spacingFactor))
    val aMaxX = (rightMaxX - effBtnAR).coerceAtLeast(aMinX)
    val aX = (safeLeftPx + safeW * 0.745f).coerceIn(aMinX, aMaxX)
    val aMinY = maxOf(btnB.y + effBtnBR + effBtnAR + dpPx(4f), cBotEdge + effBtnAR + dpPx(4f))
    val aMaxY = (aBotLimit - effBtnAR).coerceAtLeast(aMinY)
    val aY = (aMinY + dpPx(4f)).coerceIn(aMinY, aMaxY)
    val btnA = clampPointX(Offset(aX, aY), effBtnAR, stickRightLimitX, rightMaxX)
    val minTurboDist = turboAR + turboBR + dpPx(4f)
    val tMidX = (btnB.x + btnA.x) * 0.5f
    val tHalfGap = maxOf((btnA.x - btnB.x) * 0.5f, minTurboDist * 0.5f)
    val turboBC = clampPointX(Offset(tMidX - tHalfGap, turboY), turboBR, stickRightLimitX, rightMaxX)
    val turboAC = clampPointX(Offset(maxOf(tMidX + tHalfGap, turboBC.x + minTurboDist), turboY), turboAR, stickRightLimitX, rightMaxX)

    return ResolvedControlRects(
        dpadCenter = dpadC, dpadRadius = effDpadR, analogCenter = analogC, analogRadius = effAnalogR,
        cButtonsCenter = cCenter, cUpCenter = cUp, cDownCenter = cDown, cLeftCenter = cLeft, cRightCenter = cRight, cButtonRadius = effCBtnR,
        rightStickCenter = rightStickC, rightStickRadius = effRStickR,
        btnACenter = btnA, btnARadius = effBtnAR, btnBCenter = btnB, btnBRadius = effBtnBR,
        turboACenter = turboAC, turboARadius = turboAR, turboBCenter = turboBC, turboBRadius = turboBR,
        selectCenter = selectC, selectW = selectW, selectH = selectH, startCenter = startC, startW = effStartD, startH = effStartD,
        shoulderLCenter = shLCenter, shoulderLW = shLW, shoulderLH = shLH, shoulderRCenter = shRCenter, shoulderRW = shRW, shoulderRH = shRH,
        platActionCenter = platC, platActionW = platW, platActionH = platH,
        menuCenter = quickOffsets[0], menuRadius = qR, rewindCenter = quickOffsets[1], rewindRadius = qR,
        fastForwardCenter = quickOffsets[2], fastForwardRadius = qR, quickSaveCenter = quickOffsets[3], quickSaveRadius = qR,
        quickLoadCenter = quickOffsets[4], quickLoadRadius = qR, screenshotCenter = quickOffsets[5], screenshotRadius = qR,
    )
}

/**
 * Real Nintendo iQue Player Monoblock Portrait Layout:
 * Left: Analog Stick UPPER-LEFT + 3D D-Pad DIRECTLY BELOW Analog Stick.
 * Center: HOME above Round Red START.
 * Right: Compact Yellow C-Cluster upper-right + tight diagonal B & A below-left.
 */
private fun computeIquePortraitRects(
    env: LayoutMeasureEnv,
    quickOffsets: List<Offset>,
    qR: Float,
): ResolvedControlRects = with(env) {
    val deck = layout.controlsDeckRect
    val deckTop = deck.top
    val deckBot = deck.bottom
    val padY = dpPx(8f)
    val centerX = safeLeftPx + safeW * 0.50f

    val shLCenter = Offset((safeLeftPx + safeW * 0.16f).coerceIn(safeLeftPx + shLW * 0.5f + dpPx(6f), safeLeftPx + safeW * 0.30f), (deckTop + shLH * 0.5f + padY).coerceAtMost(deckBot - shLH * 0.5f - padY))
    val shRCenter = Offset((safeLeftPx + safeW * 0.84f).coerceIn(safeLeftPx + safeW * 0.70f, w - safeRightPx - shRW * 0.5f - dpPx(6f)), (deckTop + shRH * 0.5f + padY).coerceAtMost(deckBot - shRH * 0.5f - padY))
    val selectC = Offset(shLCenter.x, (shLCenter.y + shLH * 0.5f + selectH * 0.5f + dpPx(10f)).coerceAtMost(deckBot - selectH * 0.5f - dpPx(8f)))
    val platC = Offset(centerX, (deckTop + platH * 0.5f + dpPx(14f)).coerceAtMost(deckBot - platH * 0.5f - dpPx(8f)))
    val startR = startD * 0.5f
    val startC = Offset(centerX, (platC.y + platH * 0.5f + startR + dpPx(16f)).coerceAtMost(deckBot - startR - dpPx(10f)))

    val leftMinX = safeLeftPx + dpPx(6f)
    val leftMaxX = (centerX - startR - dpPx(8f)).coerceAtLeast(leftMinX + dpPx(60f))
    val leftTopLimit = selectC.y + selectH * 0.5f + dpPx(8f)
    val leftBotLimit = deckBot - dpPx(8f)
    val leftAvailH = (leftBotLimit - leftTopLimit).coerceAtLeast(dpPx(64f))
    val gapAD = dpPx(10f)
    val maxLeftR = ((leftMaxX - leftMinX) * 0.48f).coerceAtLeast(dpPx(28f))
    var effAnalogR = minOf(analogR, maxLeftR)
    var effDpadR = minOf(dpadR, maxLeftR)
    val showBothLeft = (profile.showLeftAnalog && profile.useAnalogStick) && profile.showDpad
    val neededLeftH = if (showBothLeft) (effAnalogR * 2f + effDpadR * 2f + gapAD) else maxOf(effAnalogR, effDpadR) * 2f
    if (neededLeftH > leftAvailH) {
        val ratio = (leftAvailH / neededLeftH).coerceIn(0.42f, 1f)
        effAnalogR *= ratio; effDpadR *= ratio
    }
    val leftColX = (safeLeftPx + safeW * 0.19f).coerceIn(leftMinX + maxOf(effAnalogR, effDpadR), (leftMaxX - maxOf(effAnalogR, effDpadR)).coerceAtLeast(leftMinX + maxOf(effAnalogR, effDpadR)))
    val analogC: Offset
    val dpadC: Offset
    if (showBothLeft) {
        val span = effAnalogR * 2f + gapAD + effDpadR * 2f
        val topY = leftTopLimit + ((leftAvailH - span) * 0.42f).coerceAtLeast(0f)
        analogC = Offset(leftColX, topY + effAnalogR)
        dpadC = Offset(leftColX, analogC.y + effAnalogR + gapAD + effDpadR)
    } else {
        val midY = leftTopLimit + leftAvailH * 0.46f
        analogC = Offset(leftColX, midY)
        dpadC = Offset(leftColX, midY)
    }

    val rightMinX = centerX + startR + dpPx(8f)
    val rightMaxX = w - safeRightPx - dpPx(6f)
    val rightSpanW = (rightMaxX - rightMinX).coerceAtLeast(dpPx(80f))
    val spacingFactor = (profile.abSpacingPercent.coerceIn(100, 180) / 100f)
    var effCBtnR = cBtnR
    var cStep = effCBtnR * (2.12f + 0.08f * spacingFactor)
    val maxCSpanW = (rightSpanW * 0.44f).coerceAtLeast(dpPx(32f))
    if (cStep + effCBtnR > maxCSpanW) {
        val r = maxCSpanW / (cStep + effCBtnR)
        effCBtnR *= r; cStep *= r
    }
    var effRStickR = minOf(rStickR, maxCSpanW)
    var effBtnAR = btnAR
    var effBtnBR = btnBR
    var diagX = maxOf(effBtnAR, effBtnBR) * 1.02f * (0.85f + 0.15f * spacingFactor)
    var diagY = maxOf(effBtnAR, effBtnBR) * 0.94f * (0.85f + 0.15f * spacingFactor)
    if (diagY < (effBtnAR + effBtnBR) * 0.5f + dpPx(2f)) diagY = (effBtnAR + effBtnBR) * 0.5f + dpPx(2f)

    val baseTurboR = (baseAbR * 0.68f).coerceIn(dpPx(11f), dpPx(20f))
    var turboAR = (baseTurboR * ctrlScale(activeControls.turboAPos.scale)).coerceIn(dpPx(10f), dpPx(22f))
    var turboBR = (baseTurboR * ctrlScale(activeControls.turboBPos.scale)).coerceIn(dpPx(10f), dpPx(22f))
    val rightTop = shRCenter.y + shRH * 0.5f + dpPx(6f)
    val rightBot = deckBot - dpPx(8f)
    val turboGap = dpPx(8f)
    val gapCB = dpPx(6f)
    val upperH = if (profile.showRightStick) effRStickR * 2f else (cStep + effCBtnR) * 2f
    val neededRightH = upperH + gapCB + (diagY + maxOf(effBtnAR, effBtnBR)) * 2f +
        if (profile.showTurboButtons) (maxOf(turboAR, turboBR) * 2f + turboGap) else 0f
    val availRightH = (rightBot - rightTop).coerceAtLeast(dpPx(96f))
    if (neededRightH > availRightH) {
        val ratio = (availRightH / neededRightH).coerceIn(0.35f, 1f)
        effCBtnR *= ratio; cStep *= ratio; effRStickR *= ratio
        effBtnAR *= ratio; effBtnBR *= ratio; diagX *= ratio; diagY *= ratio
        turboAR *= ratio; turboBR *= ratio
    }
    val upperHNow = if (profile.showRightStick) effRStickR * 2f else (cStep + effCBtnR) * 2f
    val cSpan = cStep + effCBtnR
    val cCenter = Offset(
        (safeLeftPx + safeW * 0.835f).coerceIn(rightMinX + cSpan, (rightMaxX - cSpan).coerceAtLeast(rightMinX + cSpan)),
        (rightTop + upperHNow * 0.5f + dpPx(4f)).coerceAtMost(rightBot - upperHNow * 0.5f),
    )
    val cUp = Offset(cCenter.x, cCenter.y - cStep)
    val cDown = Offset(cCenter.x, cCenter.y + cStep)
    val cLeft = Offset(cCenter.x - cStep, cCenter.y)
    val cRight = Offset(cCenter.x + cStep, cCenter.y)
    val rightStickC = Offset(cCenter.x, cCenter.y)

    val turboY = rightBot - maxOf(turboAR, turboBR)
    val abBotLimit = if (profile.showTurboButtons) (turboY - maxOf(turboAR, turboBR) - turboGap) else rightBot
    val abMinCenterY = cCenter.y + upperHNow * 0.5f + gapCB + diagY + maxOf(effBtnAR, effBtnBR)
    val abMaxCenterY = (abBotLimit - diagY - maxOf(effBtnAR, effBtnBR)).coerceAtLeast(abMinCenterY)
    val abBaseY = (startC.y + diagY * 0.5f).coerceIn(abMinCenterY, abMaxCenterY)
    val abCenterX = (safeLeftPx + safeW * 0.725f).coerceIn(rightMinX + maxOf(effBtnAR, effBtnBR) + diagX, (rightMaxX - maxOf(effBtnAR, effBtnBR) - diagX).coerceAtLeast(rightMinX + maxOf(effBtnAR, effBtnBR) + diagX))
    val btnB = clampPointX(Offset(abCenterX - diagX, abBaseY - diagY), effBtnBR, rightMinX, rightMaxX)
    val btnA = clampPointX(Offset(abCenterX + diagX, abBaseY + diagY), effBtnAR, rightMinX, rightMaxX)
    val minTurboDist = turboAR + turboBR + dpPx(4f)
    val tMidX = (btnB.x + btnA.x) * 0.5f
    val tHalfGap = maxOf((btnA.x - btnB.x) * 0.5f, minTurboDist * 0.5f)
    val turboBC = clampPointX(Offset(tMidX - tHalfGap, turboY), turboBR, rightMinX, rightMaxX)
    val turboAC = clampPointX(Offset(maxOf(tMidX + tHalfGap, turboBC.x + minTurboDist), turboY), turboAR, rightMinX, rightMaxX)

    return ResolvedControlRects(
        dpadCenter = dpadC, dpadRadius = effDpadR,
        analogCenter = analogC, analogRadius = effAnalogR,
        cButtonsCenter = cCenter, cUpCenter = cUp, cDownCenter = cDown, cLeftCenter = cLeft, cRightCenter = cRight, cButtonRadius = effCBtnR,
        rightStickCenter = rightStickC, rightStickRadius = effRStickR,
        btnACenter = btnA, btnARadius = effBtnAR, btnBCenter = btnB, btnBRadius = effBtnBR,
        turboACenter = turboAC, turboARadius = turboAR, turboBCenter = turboBC, turboBRadius = turboBR,
        selectCenter = selectC, selectW = selectW, selectH = selectH,
        startCenter = startC, startW = startD, startH = startD,
        shoulderLCenter = shLCenter, shoulderLW = shLW, shoulderLH = shLH,
        shoulderRCenter = shRCenter, shoulderRW = shRW, shoulderRH = shRH,
        platActionCenter = platC, platActionW = platW, platActionH = platH,
        aleckTestCenter = Offset.Zero, aleckTestW = 0f, aleckTestH = 0f,
        menuCenter = quickOffsets[0], menuRadius = qR, rewindCenter = quickOffsets[1], rewindRadius = qR,
        fastForwardCenter = quickOffsets[2], fastForwardRadius = qR, quickSaveCenter = quickOffsets[3], quickSaveRadius = qR,
        quickLoadCenter = quickOffsets[4], quickLoadRadius = qR, screenshotCenter = quickOffsets[5], screenshotRadius = qR,
    )
}

/**
 * Real Seta Aleck 64 Japanese JAMMA Arcade Control Panel Portrait Layout:
 * Top: L, COIN, 1P START, R, plus Z below L.
 * Left: 8-Way Red Ball-Top Arcade Joystick.
 * Right: Curved 2-Row Japanese 6-Button Deck (Row 1: C-Left, C-Up, C-Right; Row 2: B, A, C-Down).
 */
private fun computeAleck64PortraitRects(
    env: LayoutMeasureEnv,
    quickOffsets: List<Offset>,
    qR: Float,
): ResolvedControlRects = with(env) {
    val deck = layout.controlsDeckRect
    val deckTop = deck.top
    val deckBot = deck.bottom
    val padY = dpPx(8f)
    val topRowY = (deckTop + shLH * 0.5f + padY).coerceAtMost(deckBot - shLH * 0.5f - padY)

    val effStartW = minOf(startW * 1.15f, safeW * 0.22f)
    val effStartH = effStartW * 0.39f
    val shLCenter = Offset((safeLeftPx + safeW * 0.13f).coerceAtLeast(safeLeftPx + shLW * 0.5f + dpPx(6f)), topRowY)
    val shRCenter = Offset((safeLeftPx + safeW * 0.87f).coerceAtMost(w - safeRightPx - shRW * 0.5f - dpPx(6f)), topRowY)
    val platC = Offset((safeLeftPx + safeW * 0.38f).coerceAtLeast(shLCenter.x + shLW * 0.5f + platW * 0.5f + dpPx(8f)), topRowY)
    val startC = Offset((safeLeftPx + safeW * 0.63f).coerceIn(platC.x + platW * 0.5f + effStartW * 0.5f + dpPx(8f), (shRCenter.x - shRW * 0.5f - effStartW * 0.5f - dpPx(8f)).coerceAtLeast(platC.x + platW * 0.5f + effStartW * 0.5f + dpPx(8f))), topRowY)
    val selectC = Offset(shLCenter.x, (shLCenter.y + shLH * 0.5f + selectH * 0.5f + dpPx(10f)).coerceAtMost(deckBot - selectH * 0.5f - dpPx(8f)))
    val aleckTestC = Offset(shRCenter.x, selectC.y)

    val leftTopLimit = selectC.y + selectH * 0.5f + dpPx(10f)
    val joyBotLimit = deckBot - dpPx(12f)
    val effAnalogR = minOf(analogR * 1.06f, safeW * 0.185f, (joyBotLimit - leftTopLimit) * 0.45f).coerceAtLeast(dpPx(34f))
    val analogC = Offset(
        (safeLeftPx + safeW * 0.21f).coerceIn(safeLeftPx + effAnalogR + dpPx(8f), safeLeftPx + safeW * 0.38f),
        ((leftTopLimit + joyBotLimit) * 0.5f).coerceIn(leftTopLimit + effAnalogR, (joyBotLimit - effAnalogR).coerceAtLeast(leftTopLimit + effAnalogR)),
    )

    val deckLeft = analogC.x + effAnalogR + dpPx(14f)
    val deckRight = w - safeRightPx - dpPx(8f)
    val arcadeW = (deckRight - deckLeft).coerceAtLeast(dpPx(96f))
    val colGap = dpPx(6f)
    var arcR = minOf(baseAbR * 0.94f, ((arcadeW - colGap * 2f) / 6.2f)).coerceIn(dpPx(14f), dpPx(28f))
    val baseTurboR = (arcR * 0.68f).coerceIn(dpPx(10f), dpPx(19f))
    var turboAR = (baseTurboR * ctrlScale(activeControls.turboAPos.scale)).coerceIn(dpPx(9f), dpPx(21f))
    var turboBR = (baseTurboR * ctrlScale(activeControls.turboBPos.scale)).coerceIn(dpPx(9f), dpPx(21f))
    var effRStickR = minOf(rStickR, arcR * 1.45f)
    val arcLift = dpPx(4f)
    val row1HalfH = if (profile.showRightStick) effRStickR else (arcR + arcLift)
    val rowGap = dpPx(12f)
    val turboGap = dpPx(10f)
    val rightTop = maxOf(shRCenter.y + shRH * 0.5f, aleckTestC.y + selectH * 0.5f) + dpPx(10f)
    val rightBot = deckBot - dpPx(10f)
    val availH = (rightBot - rightTop).coerceAtLeast(dpPx(80f))
    val needH = row1HalfH * 2f + arcR * 2f + rowGap + arcLift + if (profile.showTurboButtons) (maxOf(turboAR, turboBR) * 2f + turboGap) else 0f
    if (needH > availH) {
        val ratio = (availH / needH).coerceIn(0.40f, 1f)
        arcR *= ratio; effRStickR *= ratio; turboAR *= ratio; turboBR *= ratio
    }
    val row1HalfNow = if (profile.showRightStick) effRStickR else (arcR + arcLift)
    val colStep = ((arcadeW - arcR * 2f) * 0.48f).coerceAtLeast(arcR * 2f + dpPx(4f))
    val midX = (deckLeft + deckRight) * 0.5f
    val col0 = (midX - colStep).coerceAtLeast(deckLeft + arcR)
    val col1 = midX
    val col2 = (midX + colStep).coerceAtMost(deckRight - arcR)

    val turboY = rightBot - maxOf(turboAR, turboBR)
    val deckBotLim = if (profile.showTurboButtons) (turboY - maxOf(turboAR, turboBR) - turboGap) else rightBot
    val rowsH = row1HalfNow * 2f + rowGap + arcR * 2f + arcLift
    val row1Y = rightTop + ((deckBotLim - rightTop - rowsH) * 0.45f).coerceAtLeast(0f) + row1HalfNow
    val row2Y = row1Y + row1HalfNow + rowGap + arcR + arcLift

    val cLeft = Offset(col0, row1Y)
    val cUp = Offset(col1, row1Y - arcLift)
    val cRight = Offset(col2, row1Y)
    val btnB = Offset(col0, row2Y)
    val btnA = Offset(col1, row2Y - arcLift)
    val cDown = Offset(col2, row2Y)
    val cCenter = Offset(col1, (row1Y + row2Y) * 0.5f)
    val rightStickC = Offset(col1, row1Y)
    val minTurboDist = turboAR + turboBR + dpPx(4f)
    val turboBC = clampPointX(Offset(col0, turboY), turboBR, deckLeft, deckRight)
    val turboAC = clampPointX(Offset(maxOf(col1, turboBC.x + minTurboDist), turboY), turboAR, deckLeft, deckRight)

    return ResolvedControlRects(
        dpadCenter = analogC, dpadRadius = effAnalogR,
        analogCenter = analogC, analogRadius = effAnalogR,
        cButtonsCenter = cCenter, cUpCenter = cUp, cDownCenter = cDown, cLeftCenter = cLeft, cRightCenter = cRight, cButtonRadius = arcR,
        rightStickCenter = rightStickC, rightStickRadius = effRStickR,
        btnACenter = btnA, btnARadius = arcR, btnBCenter = btnB, btnBRadius = arcR,
        turboACenter = turboAC, turboARadius = turboAR, turboBCenter = turboBC, turboBRadius = turboBR,
        selectCenter = selectC, selectW = selectW, selectH = selectH,
        startCenter = startC, startW = effStartW, startH = effStartH,
        shoulderLCenter = shLCenter, shoulderLW = shLW, shoulderLH = shLH,
        shoulderRCenter = shRCenter, shoulderRW = shRW, shoulderRH = shRH,
        platActionCenter = platC, platActionW = platW, platActionH = platH,
        aleckTestCenter = aleckTestC, aleckTestW = selectW, aleckTestH = selectH,
        menuCenter = quickOffsets[0], menuRadius = qR, rewindCenter = quickOffsets[1], rewindRadius = qR,
        fastForwardCenter = quickOffsets[2], fastForwardRadius = qR, quickSaveCenter = quickOffsets[3], quickSaveRadius = qR,
        quickLoadCenter = quickOffsets[4], quickLoadRadius = qR, screenshotCenter = quickOffsets[5], screenshotRadius = qR,
    )
}
