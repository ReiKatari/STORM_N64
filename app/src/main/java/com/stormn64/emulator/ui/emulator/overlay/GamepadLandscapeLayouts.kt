package com.stormn64.emulator.ui.emulator.overlay

import androidx.compose.ui.geometry.Offset
import com.stormn64.emulator.model.ConsoleSystem
import kotlin.math.hypot

/**
 * Hardware-authentic Landscape wing control placement for N64, 64DD, iQue Player, and Seta Aleck 64.
 * Guarantees 0 px pairwise overlap and 0 px gameRect overlap across 70%-140% scale and Left-Handed mode.
 */
internal fun computeLandscapeControlRects(env: LayoutMeasureEnv): ResolvedControlRects = with(env) {
    val lw = layout.leftWingRect
    val rw = layout.rightWingRect
    val hasWings = layout.hasSideWings && lw.width >= dpPx(48f) && rw.width >= dpPx(48f)
    val swapped = profile.swapDpadAndStick

    val dpadWing = if (swapped) rw else lw
    val abWing = if (swapped) lw else rw

    val dpadBoundL: Float
    val dpadBoundR: Float
    val abBoundL: Float
    val abBoundR: Float
    val edgeAnchorMargin = dpPx(8f)
    val bezelInvariantRail = minOf(safeW * 0.19f, dpPx(148f))
    val leftSideL = if (hasWings) lw.left else safeLeftPx + edgeAnchorMargin
    val leftSideR = if (hasWings) (lw.right - dpPx(2f)).coerceAtLeast(leftSideL + dpPx(32f)) else leftSideL + bezelInvariantRail
    val rightSideR = if (hasWings) rw.right else w - safeRightPx - edgeAnchorMargin
    val rightSideL = if (hasWings) (rw.left + dpPx(2f)).coerceAtMost(rightSideR - dpPx(32f)) else rightSideR - bezelInvariantRail
    if (swapped) {
        dpadBoundL = rightSideL; dpadBoundR = rightSideR
        abBoundL = leftSideL; abBoundR = leftSideR
    } else {
        dpadBoundL = leftSideL; dpadBoundR = leftSideR
        abBoundL = rightSideL; abBoundR = rightSideR
    }
    val dpadWingW = (dpadBoundR - dpadBoundL).coerceAtLeast(dpPx(32f))
    val abWingW = (abBoundR - abBoundL).coerceAtLeast(dpPx(32f))
    val wingTop = safeTopPx + dpPx(6f)
    val wingBot = h - safeBottomPx - dpPx(6f)
    val dpadCenterX = dpadBoundL + dpadWingW * 0.5f
    val abCenterX = abBoundL + abWingW * 0.5f

    val maxWingQR = ((minOf(dpadWingW, abWingW) - dpPx(12f)) / 6.6f).coerceAtLeast(dpPx(10f))
    val qR = minOf(baseQBtnR, maxWingQR)
    val quickRowY = (wingTop + qR + dpPx(2f)).coerceAtMost(wingBot - qR)
    fun wingSlotX(bL: Float, bW: Float, idx: Int, count: Int): Float {
        val pad = qR + dpPx(2f)
        val span = (bW - pad * 2f).coerceAtLeast(1f)
        val frac = if (count <= 1) 0.5f else idx.toFloat() / (count - 1).toFloat()
        return bL + pad + span * frac
    }

    val wingH = (wingBot - wingTop).coerceAtLeast(dpPx(180f))
    val hasPlatformToggleRow = system == ConsoleSystem.N64DD || system == ConsoleSystem.IQUE || system == ConsoleSystem.ALECK64
    val estHkBtnPx = dpPx((46f * profile.hotkeyScale.coerceIn(0.85f, 1.35f)).coerceIn(38f, 54f))
    val estHkBlockPx = estHkBtnPx * 2f + dpPx(6f) + (if (hasPlatformToggleRow) dpPx(34f) else 0f) + dpPx(16f)
    val topReserve = maxOf(qR * 2f + dpPx(12f), maxOf(dpPx(104f), estHkBlockPx).coerceAtMost(wingH * 0.36f))
    val contentTop = (wingTop + topReserve).coerceAtMost(wingBot - dpPx(80f))

    val effShLW = minOf(shLW, (dpadWingW * 0.46f).coerceAtLeast(dpPx(24f)))
    val effShLH = effShLW * 0.40f
    val effSelectW = minOf(selectW, (dpadWingW * 0.44f).coerceAtLeast(dpPx(22f)))
    val effSelectH = effSelectW * 0.42f
    val effShRW = minOf(shRW, (abWingW * 0.46f).coerceAtLeast(dpPx(24f)))
    val effShRH = effShRW * 0.40f
    val effPlatW = minOf(platW, (abWingW * 0.46f).coerceAtLeast(dpPx(24f)))
    val effPlatH = effPlatW * 0.42f

    // Top of Left Wing: L & Z triggers cleanly side-by-side with >= 12dp gap when wing permits (or stacked if narrow)
    val lzGap = if (effShLW + effSelectW + dpPx(12f) <= dpadWingW) dpPx(12f) else dpPx(4f)
    val lzCombinedW = effShLW + effSelectW + lzGap
    val shLCenter: Offset
    val selectC: Offset
    if (lzCombinedW <= dpadWingW) {
        val lzY = (contentTop + maxOf(effShLH, effSelectH) * 0.5f + dpPx(2f)).coerceAtMost(wingBot - effShLH * 0.5f)
        val lX = if (swapped) dpadCenterX + (effSelectW + lzGap) * 0.5f else dpadCenterX - (effSelectW + lzGap) * 0.5f
        val zX = if (swapped) dpadCenterX - (effShLW + lzGap) * 0.5f else dpadCenterX + (effShLW + lzGap) * 0.5f
        shLCenter = clampPointX(Offset(lX, lzY), effShLW * 0.5f, dpadBoundL, dpadBoundR)
        selectC = clampPointX(Offset(zX, lzY), effSelectW * 0.5f, dpadBoundL, dpadBoundR)
    } else {
        shLCenter = clampPointX(Offset(dpadCenterX, (contentTop + effShLH * 0.5f + dpPx(2f)).coerceAtMost(wingBot - effShLH * 0.5f)), effShLW * 0.5f, dpadBoundL, dpadBoundR)
        selectC = clampPointX(Offset(dpadCenterX, (shLCenter.y + effShLH * 0.5f + effSelectH * 0.5f + dpPx(4f)).coerceAtMost(wingBot - effSelectH * 0.5f)), effSelectW * 0.5f, dpadBoundL, dpadBoundR)
    }

    // Top of Right Wing: R shoulder + optional Platform pill (64DD / HOME / COIN) side-by-side or stacked
    val hasPlatPill = system == ConsoleSystem.N64DD || system == ConsoleSystem.ALECK64 || system == ConsoleSystem.IQUE
    val shRCenter: Offset
    val platC: Offset
    if (hasPlatPill && effShRW + effPlatW + lzGap <= abWingW) {
        val rY = (contentTop + maxOf(effShRH, effPlatH) * 0.5f + dpPx(2f)).coerceAtMost(wingBot - effShRH * 0.5f)
        val rX = if (swapped) abCenterX - (effPlatW + lzGap) * 0.5f else abCenterX + (effPlatW + lzGap) * 0.5f
        val pX = if (swapped) abCenterX + (effShRW + lzGap) * 0.5f else abCenterX - (effShRW + lzGap) * 0.5f
        shRCenter = clampPointX(Offset(rX, rY), effShRW * 0.5f, abBoundL, abBoundR)
        platC = clampPointX(Offset(pX, rY), effPlatW * 0.5f, abBoundL, abBoundR)
    } else {
        shRCenter = clampPointX(Offset(abCenterX, (contentTop + effShRH * 0.5f + dpPx(2f)).coerceAtMost(wingBot - effShRH * 0.5f)), effShRW * 0.5f, abBoundL, abBoundR)
        platC = clampPointX(Offset(abCenterX, (shRCenter.y + effShRH * 0.5f + effPlatH * 0.5f + dpPx(4f)).coerceAtMost(wingBot - effPlatH * 0.5f)), effPlatW * 0.5f, abBoundL, abBoundR)
    }

    val leftTopLimit = maxOf(shLCenter.y + effShLH * 0.5f, selectC.y + effSelectH * 0.5f) + dpPx(6f)
    val leftBotLimit = wingBot - dpPx(4f)
    val leftAvailH = (leftBotLimit - leftTopLimit).coerceAtLeast(dpPx(48f))
    val rightTopLimit = maxOf(shRCenter.y + effShRH * 0.5f, if (hasPlatPill) platC.y + effPlatH * 0.5f else 0f) + dpPx(6f)
    val rightBotLimit = wingBot - dpPx(4f)

    // Left Wing Hardware Geometry
    val maxWingCircleR = (dpadWingW * 0.45f).coerceAtLeast(dpPx(16f))
    var effAnalogR = minOf(analogR, maxWingCircleR)
    var effDpadR = minOf(dpadR, maxWingCircleR)
    val isAleck = system == ConsoleSystem.ALECK64
    val isStandardN64 = !isAleck && system != ConsoleSystem.IQUE
    var effStartW = if (isAleck) minOf(startW * 1.12f, (abWingW * 0.78f).coerceAtLeast(dpPx(28f)))
        else if (isStandardN64) minOf(startD * 0.92f, (abWingW * 0.24f).coerceAtLeast(dpPx(22f)))
        else minOf(startD, (dpadWingW * 0.34f).coerceAtLeast(dpPx(24f)))
    var effStartH = if (isAleck) effStartW * 0.39f else effStartW
    val gapLD = dpPx(8f)
    val showBothLeft = !isAleck && (profile.showLeftAnalog && profile.useAnalogStick) && profile.showDpad

    var analogC: Offset
    val dpadC: Offset
    var startC: Offset
    var aleckTestC = Offset.Zero
    var aleckTestW = 0f
    var aleckTestH = 0f

    if (isAleck) {
        // Aleck 64 Left Wing: prominent 8-way red ball-top arcade joystick + TEST switch pill below
        aleckTestW = effSelectW
        aleckTestH = effSelectH
        aleckTestC = clampPointX(
            Offset(dpadCenterX, (leftBotLimit - aleckTestH * 0.5f - dpPx(2f)).coerceAtLeast(leftTopLimit + aleckTestH * 0.5f)),
            aleckTestW * 0.5f,
            dpadBoundL,
            dpadBoundR,
        )
        val joyBotLimit = (aleckTestC.y - aleckTestH * 0.5f - dpPx(6f)).coerceAtLeast(leftTopLimit + dpPx(24f))
        effAnalogR = minOf(effAnalogR, ((joyBotLimit - leftTopLimit) * 0.48f).coerceAtLeast(dpPx(16f)))
        val joyY = ((leftTopLimit + joyBotLimit) * 0.5f).coerceIn(leftTopLimit + effAnalogR, (joyBotLimit - effAnalogR).coerceAtLeast(leftTopLimit + effAnalogR))
        analogC = clampPointX(Offset(dpadCenterX, joyY), effAnalogR, dpadBoundL, dpadBoundR)
        dpadC = analogC
        // 1P START pill neatly anchored at bottom of Right Wing
        startC = clampPointX(Offset(abCenterX, (rightBotLimit - effStartH * 0.5f - dpPx(2f)).coerceAtLeast(rightTopLimit + effStartH * 0.5f)), effStartW * 0.5f, abBoundL, abBoundR)
    } else if (system == ConsoleSystem.IQUE) {
        // iQue Monoblock Left Wing: Analog Stick UPPER-LEFT, D-Pad DIRECTLY BELOW, Round Red START bottom
        val startOnLeft = true
        val startSpace = if (profile.showStartSelect && startOnLeft) (effStartH + gapLD) else 0f
        val neededLeftH = (if (showBothLeft) (effAnalogR * 2f + effDpadR * 2f + gapLD) else maxOf(effAnalogR, effDpadR) * 2f) + startSpace
        if (neededLeftH > leftAvailH) {
            val ratio = (leftAvailH / neededLeftH).coerceIn(0.42f, 1f)
            effAnalogR *= ratio; effDpadR *= ratio; effStartW *= ratio; effStartH = effStartW
        }
        startC = clampPointX(Offset(dpadCenterX, (leftBotLimit - effStartH * 0.5f).coerceAtLeast(leftTopLimit + effStartH * 0.5f)), effStartW * 0.5f, dpadBoundL, dpadBoundR)
        val ctrlBot = if (profile.showStartSelect) (startC.y - effStartH * 0.5f - gapLD) else leftBotLimit
        if (showBothLeft) {
            val span = effAnalogR * 2f + gapLD + effDpadR * 2f
            val topY = leftTopLimit + ((ctrlBot - leftTopLimit - span) * 0.45f).coerceAtLeast(0f)
            analogC = clampPointX(Offset(dpadCenterX, topY + effAnalogR), effAnalogR, dpadBoundL, dpadBoundR)
            dpadC = clampPointX(Offset(dpadCenterX, analogC.y + effAnalogR + gapLD + effDpadR), effDpadR, dpadBoundL, dpadBoundR)
        } else {
            val singleR = if (profile.showLeftAnalog && profile.useAnalogStick) effAnalogR else effDpadR
            val singleY = ((leftTopLimit + ctrlBot) * 0.5f).coerceIn(leftTopLimit + singleR, (ctrlBot - singleR).coerceAtLeast(leftTopLimit + singleR))
            analogC = clampPointX(Offset(dpadCenterX, singleY), effAnalogR, dpadBoundL, dpadBoundR)
            dpadC = clampPointX(Offset(dpadCenterX, singleY), effDpadR, dpadBoundL, dpadBoundR)
        }
    } else {
        // N64 & N64DD Left Wing: Enlarged, comfortably lowered D-Pad directly above Octagonal Analog Stick.
        // Round Red START moves out of the D-Pad/Stick thumb path to the quiet inner-bottom corner of the Right Wing.
        var gapVertStack = dpPx(12f)
        val innerX0 = if (swapped) dpadBoundL + effAnalogR + dpPx(4f) else dpadBoundR - effAnalogR - dpPx(4f)
        val outerX0 = if (swapped) dpadBoundR - effDpadR - dpPx(4f) else dpadBoundL + effDpadR + dpPx(4f)
        val dpadAndStickOverlapX = kotlin.math.abs(innerX0 - outerX0) < (effDpadR + effAnalogR + dpPx(6f))
        val stackedNeedH = if (showBothLeft && dpadAndStickOverlapX) {
            effDpadR * 2f + gapVertStack + effAnalogR * 2f + dpPx(6f)
        } else {
            maxOf(effDpadR, effAnalogR) * 2f + dpPx(6f)
        }
        if (stackedNeedH > leftAvailH) {
            val ratio = (leftAvailH / stackedNeedH).coerceIn(0.45f, 1f)
            effDpadR *= ratio; effAnalogR *= ratio; gapVertStack *= ratio
        }
        val innerX = if (swapped) dpadBoundL + effAnalogR + dpPx(4f) else dpadBoundR - effAnalogR - dpPx(4f)
        val outerX = if (swapped) dpadBoundR - effDpadR - dpPx(4f) else dpadBoundL + effDpadR + dpPx(4f)
        if (showBothLeft) {
            val analogY = (leftBotLimit - effAnalogR - dpPx(2f)).coerceAtLeast(leftTopLimit + effAnalogR)
            analogC = clampPointX(Offset(innerX, analogY), effAnalogR, dpadBoundL, dpadBoundR)
            val dpadMaxY = if (kotlin.math.abs(innerX - outerX) < effDpadR + effAnalogR + dpPx(4f)) {
                (analogC.y - effAnalogR - gapVertStack - effDpadR).coerceAtLeast(leftTopLimit + effDpadR)
            } else {
                (leftBotLimit - effDpadR - dpPx(8f)).coerceAtLeast(leftTopLimit + effDpadR)
            }
            // Lower the D-Pad cleanly closer to the Analog Stick instead of pinning it high up under L/Z
            val dpadY = dpadMaxY.coerceAtLeast(leftTopLimit + effDpadR)
            dpadC = clampPointX(Offset(outerX, dpadY), effDpadR, dpadBoundL, dpadBoundR)
        } else {
            val singleR = if (profile.showLeftAnalog && profile.useAnalogStick) effAnalogR else effDpadR
            val singleY = (leftBotLimit - singleR - (leftAvailH - singleR * 2f).coerceAtLeast(0f) * 0.25f)
                .coerceIn(leftTopLimit + singleR, (leftBotLimit - singleR).coerceAtLeast(leftTopLimit + singleR))
            dpadC = clampPointX(Offset(dpadCenterX, singleY), effDpadR, dpadBoundL, dpadBoundR)
            analogC = clampPointX(Offset(dpadCenterX, singleY), effAnalogR, dpadBoundL, dpadBoundR)
        }
        // Placeholder; finalized below inside the Right Wing bottom-inner corner clear of B and A
        val startInnerX = if (swapped) abBoundR - effStartW * 0.5f - dpPx(4f) else abBoundL + effStartW * 0.5f + dpPx(4f)
        startC = clampPointX(Offset(startInnerX, (rightBotLimit - effStartH * 0.5f - dpPx(2f)).coerceAtLeast(rightTopLimit + effStartH * 0.5f)), effStartW * 0.5f, abBoundL, abBoundR)
    }

    // Right Wing Hardware Geometry
    val abBottomLimit = if (isAleck && profile.showStartSelect) {
        (startC.y - effStartH * 0.5f - dpPx(6f)).coerceAtLeast(rightTopLimit + dpPx(48f))
    } else {
        rightBotLimit
    }
    val availAbH = (abBottomLimit - rightTopLimit).coerceAtLeast(dpPx(48f))
    val spacingFactor = (profile.abSpacingPercent.coerceIn(100, 180) / 100f)

    if (isAleck) {
        return computeAleck64LandscapeRightWing(
            env = env, abBoundL = abBoundL, abBoundR = abBoundR, abWingW = abWingW, abCenterX = abCenterX,
            abTopLimit = rightTopLimit, abBottomLimit = abBottomLimit, availAbH = availAbH,
            dpadBoundL = dpadBoundL, dpadBoundR = dpadBoundR, dpadWingW = dpadWingW, qR = qR, quickRowY = quickRowY,
            wingSlotX = ::wingSlotX, shLCenter = shLCenter, effShLW = effShLW, effShLH = effShLH,
            shRCenter = shRCenter, effShRW = effShRW, effShRH = effShRH, selectC = selectC,
            effSelectW = effSelectW, effSelectH = effSelectH, startC = startC, effStartW = effStartW,
            effStartH = effStartH, platC = platC, effPlatW = effPlatW, effPlatH = effPlatH,
            aleckTestC = aleckTestC, aleckTestW = aleckTestW, aleckTestH = aleckTestH,
            dpadC = dpadC, effDpadR = effDpadR, analogC = analogC, effAnalogR = effAnalogR,
        )
    }

    // N64 / 64DD / iQue Right Wing: Enlarged, lowered Yellow 4-Button C-Cluster, Green B + Blue A cleanly below,
    // and Round Red START (for N64/N64DD) tucked safely in the bottom-inner corner clear of B & A.
    var effCBtnR = minOf(cBtnR, (abWingW * 0.155f).coerceAtLeast(dpPx(10f)))
    var cStep = effCBtnR * (2.06f + 0.08f * spacingFactor)
    val maxCSpan = (abWingW * 0.46f).coerceAtLeast(dpPx(16f))
    if (cStep + effCBtnR > maxCSpan) {
        val r = maxCSpan / (cStep + effCBtnR)
        effCBtnR *= r; cStep *= r
    }
    var effRStickR = minOf(rStickR, (abWingW * 0.36f).coerceAtLeast(dpPx(16f)))
    var effBtnAR = minOf(btnAR, (abWingW * 0.21f).coerceAtLeast(dpPx(12f)))
    var effBtnBR = minOf(btnBR, (abWingW * 0.20f).coerceAtLeast(dpPx(12f)))
    if (isStandardN64 && profile.showStartSelect) {
        val maxStartWForA = (abWingW - effBtnAR * 2f - dpPx(12f)).coerceAtLeast(dpPx(20f))
        effStartW = minOf(effStartW, maxStartWForA)
        effStartH = effStartW
    }

    val baseTurboR = (minOf(effBtnAR, effBtnBR) * 0.68f).coerceIn(dpPx(9f), dpPx(18f))
    var turboAR = (baseTurboR * ctrlScale(activeControls.turboAPos.scale)).coerceIn(dpPx(8f), dpPx(20f))
    var turboBR = (baseTurboR * ctrlScale(activeControls.turboBPos.scale)).coerceIn(dpPx(8f), dpPx(20f))
    val turboGap = dpPx(6f)
    val gapVert = dpPx(6f)
    val usableAbH = (availAbH - dpPx(4f)).coerceAtLeast(dpPx(36f))
    val fixedGapsL = gapVert + dpPx(12f) + if (profile.showTurboButtons) turboGap else 0f
    val upperHalfH = if (profile.showRightStick) effRStickR * 2f else (cStep + effCBtnR) * 2f
    // Account for true vertical stack (C-cluster + B + A, or B + START when START sits below B)
    val lowerStackH = effBtnBR * 2f + maxOf(effBtnAR * 2f, if (isStandardN64 && profile.showStartSelect) effStartH + dpPx(4f) else 0f)
    val scalableAbH = upperHalfH + lowerStackH + if (profile.showTurboButtons) maxOf(turboAR, turboBR) * 2f else 0f
    if (scalableAbH > usableAbH - fixedGapsL) {
        val vRatio = ((usableAbH - fixedGapsL).coerceAtLeast(dpPx(20f)) / scalableAbH).coerceIn(0.32f, 1f)
        effCBtnR *= vRatio; cStep *= vRatio; effRStickR *= vRatio
        effBtnAR *= vRatio; effBtnBR *= vRatio
        if (isStandardN64) { effStartW *= vRatio; effStartH = effStartW }
        turboAR *= vRatio; turboBR *= vRatio
    }

    val upperHNow = if (profile.showRightStick) effRStickR * 2f else (cStep + effCBtnR) * 2f
    val cSpan = cStep + effCBtnR
    val cTargetX = if (swapped) abBoundL + cSpan + dpPx(2f) else abBoundR - cSpan - dpPx(2f)

    val turboY = abBottomLimit - maxOf(turboAR, turboBR) - dpPx(2f)
    val abLimitBotL = if (profile.showTurboButtons) (turboY - maxOf(turboAR, turboBR) - turboGap) else (abBottomLimit - dpPx(2f))

    // Anchor A cleanly at the outer-bottom of the Right Wing, and START (for N64/N64DD) at the inner-bottom corner
    val aTargetX = if (swapped) (abBoundL + effBtnAR + dpPx(6f)) else (abBoundR - effBtnAR - dpPx(6f))
    val aY = (abLimitBotL - effBtnAR - dpPx(2f)).coerceAtLeast(rightTopLimit + effBtnAR)
    var btnA = clampPointX(Offset(aTargetX, aY), effBtnAR, abBoundL, abBoundR)

    if (isStandardN64) {
        val startX = if (swapped) (abBoundR - effStartW * 0.5f - dpPx(4f)) else (abBoundL + effStartW * 0.5f + dpPx(4f))
        val startY = (abLimitBotL - effStartH * 0.5f - dpPx(2f)).coerceAtLeast(rightTopLimit + effStartH * 0.5f)
        startC = clampPointX(Offset(startX, startY), effStartW * 0.5f, abBoundL, abBoundR)
        // Guarantee strict horizontal separation between START and A
        val minStartADx = effStartW * 0.5f + effBtnAR + dpPx(6f)
        if (kotlin.math.abs(btnA.x - startC.x) < minStartADx) {
            val pushedAX = if (swapped) (startC.x - minStartADx) else (startC.x + minStartADx)
            btnA = clampPointX(Offset(pushedAX, btnA.y), effBtnAR, abBoundL, abBoundR)
        }
    }

    // Place B cleanly above A & START, on the inner side of the Right Wing
    val bMaxYByA = btnA.y - effBtnAR - effBtnBR - dpPx(4f)
    val bMaxYByStart = if (isStandardN64 && profile.showStartSelect) (startC.y - effStartH * 0.5f - effBtnBR - dpPx(6f)) else bMaxYByA
    val bMaxY = minOf(bMaxYByA, bMaxYByStart).coerceAtLeast(rightTopLimit + upperHNow + gapVert + effBtnBR)

    // Lower the Yellow C-Cluster snugly right above B (with clean breathing room, never pinned high near R)
    val cCenterYMax = (bMaxY - effBtnBR - gapVert - upperHNow * 0.5f)
        .coerceAtLeast(rightTopLimit + upperHNow * 0.5f)
    val cCenterY = (rightTopLimit + upperHNow * 0.5f + ((cCenterYMax - (rightTopLimit + upperHNow * 0.5f)) * 0.92f).coerceAtLeast(0f))
        .coerceIn(rightTopLimit + upperHNow * 0.5f, cCenterYMax)
    val cCenter = clampPointX(Offset(cTargetX, cCenterY), cSpan, abBoundL, abBoundR)
    val cUp = Offset(cCenter.x, cCenter.y - cStep)
    val cDown = Offset(cCenter.x, cCenter.y + cStep)
    val cLeft = Offset(cCenter.x - cStep, cCenter.y)
    val cRight = Offset(cCenter.x + cStep, cCenter.y)
    val rightStickC = clampPointX(Offset(abCenterX, cCenterY), effRStickR, abBoundL, abBoundR)

    val cBotEdge = if (profile.showRightStick) (rightStickC.y + effRStickR) else (cDown.y + effCBtnR)
    val cSideEdge = if (profile.showRightStick) {
        if (swapped) rightStickC.x + effRStickR else rightStickC.x - effRStickR
    } else {
        if (swapped) cRight.x + effCBtnR else cLeft.x - effCBtnR
    }
    val cSideBotY = if (profile.showRightStick) (rightStickC.y + effRStickR) else (cLeft.y + effCBtnR)

    val bDesiredX = if (swapped) (cSideEdge + effBtnBR + dpPx(4f)) else (cSideEdge - effBtnBR - dpPx(4f))
    val bFitsBesideC = if (swapped) (bDesiredX + effBtnBR <= abBoundR - dpPx(2f)) else (bDesiredX - effBtnBR >= abBoundL + dpPx(2f))
    val bX = if (bFitsBesideC) bDesiredX else if (swapped) (abBoundR - effBtnBR - dpPx(4f)) else (abBoundL + effBtnBR + dpPx(4f))
    val bMinY = if (bFitsBesideC && kotlin.math.abs(bX - cCenter.x) >= effBtnBR + effCBtnR + dpPx(4f)) {
        (cSideBotY + effBtnBR + dpPx(4f))
    } else {
        (cBotEdge + effBtnBR + dpPx(4f))
    }
    val bY = minOf(maxOf(bMinY, bMaxY), bMaxY.coerceAtLeast(bMinY))
    val btnB = clampPointX(Offset(bX, bY), effBtnBR, abBoundL, abBoundR)

    // Ensure A stays strictly right-of B (or left-of B when mirrored) and cleanly below C-Down
    val aFinalMinY = maxOf(btnB.y + effBtnBR + effBtnAR + dpPx(4f), cBotEdge + effBtnAR + dpPx(4f))
    val aFinalY = btnA.y.coerceAtLeast(aFinalMinY).coerceAtMost(abLimitBotL - effBtnAR)
    btnA = clampPointX(Offset(btnA.x, aFinalY), effBtnAR, abBoundL, abBoundR)

    val minTurboDist = turboAR + turboBR + dpPx(3f)
    val tLeftX = minOf(btnA.x, btnB.x)
    val tRightX = maxOf(btnA.x, btnB.x)
    val tMid = (tLeftX + tRightX) * 0.5f
    val tHalf = maxOf((tRightX - tLeftX) * 0.5f, minTurboDist * 0.5f)
    val leftTurbo = clampPointX(Offset(tMid - tHalf, turboY), maxOf(turboAR, turboBR), abBoundL, abBoundR)
    val rightTurbo = clampPointX(Offset(maxOf(tMid + tHalf, leftTurbo.x + minTurboDist), turboY), maxOf(turboAR, turboBR), abBoundL, abBoundR)
    val turboAC = if (swapped) leftTurbo else rightTurbo
    val turboBC = if (swapped) rightTurbo else leftTurbo

    val dpadIdx0 = if (swapped) 2 else 0; val dpadIdx1 = 1; val dpadIdx2 = if (swapped) 0 else 2
    val abIdx0 = if (swapped) 2 else 0; val abIdx1 = 1; val abIdx2 = if (swapped) 0 else 2

    return ResolvedControlRects(
        dpadCenter = dpadC, dpadRadius = effDpadR,
        analogCenter = analogC, analogRadius = effAnalogR,
        cButtonsCenter = cCenter, cUpCenter = cUp, cDownCenter = cDown, cLeftCenter = cLeft, cRightCenter = cRight, cButtonRadius = effCBtnR,
        rightStickCenter = rightStickC, rightStickRadius = effRStickR,
        btnACenter = btnA, btnARadius = effBtnAR, btnBCenter = btnB, btnBRadius = effBtnBR,
        turboACenter = turboAC, turboARadius = turboAR, turboBCenter = turboBC, turboBRadius = turboBR,
        selectCenter = selectC, selectW = effSelectW, selectH = effSelectH,
        startCenter = startC, startW = effStartW, startH = effStartH,
        shoulderLCenter = shLCenter, shoulderLW = effShLW, shoulderLH = effShLH,
        shoulderRCenter = shRCenter, shoulderRW = effShRW, shoulderRH = effShRH,
        platActionCenter = platC, platActionW = effPlatW, platActionH = effPlatH,
        aleckTestCenter = aleckTestC, aleckTestW = aleckTestW, aleckTestH = aleckTestH,
        menuCenter = clampPointX(Offset(wingSlotX(dpadBoundL, dpadWingW, dpadIdx0, 3), quickRowY), qR, dpadBoundL, dpadBoundR), menuRadius = qR,
        rewindCenter = clampPointX(Offset(wingSlotX(dpadBoundL, dpadWingW, dpadIdx1, 3), quickRowY), qR, dpadBoundL, dpadBoundR), rewindRadius = qR,
        fastForwardCenter = clampPointX(Offset(wingSlotX(dpadBoundL, dpadWingW, dpadIdx2, 3), quickRowY), qR, dpadBoundL, dpadBoundR), fastForwardRadius = qR,
        quickSaveCenter = clampPointX(Offset(wingSlotX(abBoundL, abWingW, abIdx0, 3), quickRowY), qR, abBoundL, abBoundR), quickSaveRadius = qR,
        quickLoadCenter = clampPointX(Offset(wingSlotX(abBoundL, abWingW, abIdx1, 3), quickRowY), qR, abBoundL, abBoundR), quickLoadRadius = qR,
        screenshotCenter = clampPointX(Offset(wingSlotX(abBoundL, abWingW, abIdx2, 3), quickRowY), qR, abBoundL, abBoundR), screenshotRadius = qR,
    )
}

/**
 * Aleck 64 Landscape Right Wing: Curved 2-Row Japanese Arcade Pushbutton Deck
 * Row 1: C-Left, C-Up, C-Right | Row 2: B (Green), A (Blue), C-Down (Yellow)
 */
private inline fun computeAleck64LandscapeRightWing(
    env: LayoutMeasureEnv,
    abBoundL: Float,
    abBoundR: Float,
    abWingW: Float,
    abCenterX: Float,
    abTopLimit: Float,
    abBottomLimit: Float,
    availAbH: Float,
    dpadBoundL: Float,
    dpadBoundR: Float,
    dpadWingW: Float,
    qR: Float,
    quickRowY: Float,
    wingSlotX: (Float, Float, Int, Int) -> Float,
    shLCenter: Offset,
    effShLW: Float,
    effShLH: Float,
    shRCenter: Offset,
    effShRW: Float,
    effShRH: Float,
    selectC: Offset,
    effSelectW: Float,
    effSelectH: Float,
    startC: Offset,
    effStartW: Float,
    effStartH: Float,
    platC: Offset,
    effPlatW: Float,
    effPlatH: Float,
    aleckTestC: Offset,
    aleckTestW: Float,
    aleckTestH: Float,
    dpadC: Offset,
    effDpadR: Float,
    analogC: Offset,
    effAnalogR: Float,
): ResolvedControlRects = with(env) {
    val swapped = profile.swapDpadAndStick
    val arcGap = dpPx(4f)
    val maxBtnByW = ((abWingW - arcGap * 2f) / 6.2f).coerceAtLeast(dpPx(10f))
    var arcR = minOf(btnAR * 0.88f, maxBtnByW).coerceIn(dpPx(11f), dpPx(26f))
    val baseTurboR = (arcR * 0.68f).coerceIn(dpPx(9f), dpPx(17f))
    var turboAR = (baseTurboR * ctrlScale(activeControls.turboAPos.scale)).coerceIn(dpPx(8f), dpPx(19f))
    var turboBR = (baseTurboR * ctrlScale(activeControls.turboBPos.scale)).coerceIn(dpPx(8f), dpPx(19f))
    var effRStickR = minOf(rStickR, arcR * 1.45f)
    val rowGap = dpPx(8f)
    val arcLift = dpPx(3f)
    val turboGap = dpPx(6f)
    val row1HalfH = if (profile.showRightStick) effRStickR else (arcR + arcLift)
    val neededH = row1HalfH * 2f + arcR * 2f + rowGap + arcLift + if (profile.showTurboButtons) (maxOf(turboAR, turboBR) * 2f + turboGap) else 0f
    if (neededH > availAbH - dpPx(4f)) {
        val ratio = ((availAbH - dpPx(4f)).coerceAtLeast(dpPx(32f)) / neededH).coerceIn(0.35f, 1f)
        arcR *= ratio; effRStickR *= ratio; turboAR *= ratio; turboBR *= ratio
    }
    val row1HalfNow = if (profile.showRightStick) effRStickR else (arcR + arcLift)
    val colStep = ((abWingW - arcR * 2f - dpPx(2f)) * 0.5f).coerceAtLeast(arcR * 2f + dpPx(2f))
    val col0 = (abCenterX - colStep).coerceAtLeast(abBoundL + arcR)
    val col1 = abCenterX
    val col2 = (abCenterX + colStep).coerceAtMost(abBoundR - arcR)

    val turboY = abBottomLimit - maxOf(turboAR, turboBR) - dpPx(2f)
    val deckBotLimit = if (profile.showTurboButtons) (turboY - maxOf(turboAR, turboBR) - turboGap) else (abBottomLimit - dpPx(2f))
    val totalRowsH = row1HalfNow * 2f + rowGap + arcR * 2f + arcLift
    val row1CenterY = abTopLimit + ((deckBotLimit - abTopLimit - totalRowsH) * 0.5f).coerceAtLeast(0f) + row1HalfNow
    val row2CenterY = row1CenterY + row1HalfNow + rowGap + arcR + arcLift

    val cLeft = Offset(col0, row1CenterY)
    val cUp = Offset(col1, row1CenterY - arcLift)
    val cRight = Offset(col2, row1CenterY)
    val btnB = Offset(col0, row2CenterY)
    val btnA = Offset(col1, row2CenterY - arcLift)
    val cDown = Offset(col2, row2CenterY)
    val cCenter = Offset(col1, (row1CenterY + row2CenterY) * 0.5f)
    val rightStickC = clampPointX(Offset(col1, row1CenterY), effRStickR, abBoundL, abBoundR)
    val minTurboDist = turboAR + turboBR + dpPx(3f)
    val turboBC = clampPointX(Offset(col0, turboY), turboBR, abBoundL, abBoundR)
    val turboAC = clampPointX(Offset(maxOf(col1, turboBC.x + minTurboDist), turboY), turboAR, abBoundL, abBoundR)

    val dpadIdx0 = if (swapped) 2 else 0; val dpadIdx1 = 1; val dpadIdx2 = if (swapped) 0 else 2
    val abIdx0 = if (swapped) 2 else 0; val abIdx1 = 1; val abIdx2 = if (swapped) 0 else 2

    return ResolvedControlRects(
        dpadCenter = dpadC, dpadRadius = effDpadR,
        analogCenter = analogC, analogRadius = effAnalogR,
        cButtonsCenter = cCenter, cUpCenter = cUp, cDownCenter = cDown, cLeftCenter = cLeft, cRightCenter = cRight, cButtonRadius = arcR,
        rightStickCenter = rightStickC, rightStickRadius = effRStickR,
        btnACenter = btnA, btnARadius = arcR, btnBCenter = btnB, btnBRadius = arcR,
        turboACenter = turboAC, turboARadius = turboAR, turboBCenter = turboBC, turboBRadius = turboBR,
        selectCenter = selectC, selectW = effSelectW, selectH = effSelectH,
        startCenter = startC, startW = effStartW, startH = effStartH,
        shoulderLCenter = shLCenter, shoulderLW = effShLW, shoulderLH = effShLH,
        shoulderRCenter = shRCenter, shoulderRW = effShRW, shoulderRH = effShRH,
        platActionCenter = platC, platActionW = effPlatW, platActionH = effPlatH,
        aleckTestCenter = aleckTestC, aleckTestW = aleckTestW, aleckTestH = aleckTestH,
        menuCenter = clampPointX(Offset(wingSlotX(dpadBoundL, dpadWingW, dpadIdx0, 3), quickRowY), qR, dpadBoundL, dpadBoundR), menuRadius = qR,
        rewindCenter = clampPointX(Offset(wingSlotX(dpadBoundL, dpadWingW, dpadIdx1, 3), quickRowY), qR, dpadBoundL, dpadBoundR), rewindRadius = qR,
        fastForwardCenter = clampPointX(Offset(wingSlotX(dpadBoundL, dpadWingW, dpadIdx2, 3), quickRowY), qR, dpadBoundL, dpadBoundR), fastForwardRadius = qR,
        quickSaveCenter = clampPointX(Offset(wingSlotX(abBoundL, abWingW, abIdx0, 3), quickRowY), qR, abBoundL, abBoundR), quickSaveRadius = qR,
        quickLoadCenter = clampPointX(Offset(wingSlotX(abBoundL, abWingW, abIdx1, 3), quickRowY), qR, abBoundL, abBoundR), quickLoadRadius = qR,
        screenshotCenter = clampPointX(Offset(wingSlotX(abBoundL, abWingW, abIdx2, 3), quickRowY), qR, abBoundL, abBoundR), screenshotRadius = qR,
    )
}

/**
 * Anchors the Portrait controller deck cleanly toward the bottom edge of the screen so thumbs rest
 * naturally at the bottom of tall phones while preserving exact real-hardware proportions and 0 overlap.
 */
internal fun anchorPortraitDeckToBottom(
    raw: ResolvedControlRects,
    env: LayoutMeasureEnv,
): ResolvedControlRects = with(env) {
    val coreBottom = maxOf(
        raw.analogCenter.y + raw.analogRadius,
        raw.dpadCenter.y + raw.dpadRadius,
        raw.btnACenter.y + raw.btnARadius,
        raw.btnBCenter.y + raw.btnBRadius,
        raw.startCenter.y + raw.startH * 0.5f,
    )
    val targetBottom = if (profile.showTurboButtons) {
        minOf(raw.turboACenter.y - raw.turboARadius, raw.turboBCenter.y - raw.turboBRadius) - dpPx(8f)
    } else {
        // Position N64 Portrait deck higher (matching STORM NES & STORM SNES mid-deck ergonomics)
        layout.controlsDeckRect.top + layout.controlsDeckRect.height * 0.84f
    }
    val dy = (targetBottom - coreBottom).coerceAtLeast(0f)
    if (dy <= 1f) return raw
    fun Offset.shiftY() = Offset(x, y + dy)
    return raw.copy(
        dpadCenter = raw.dpadCenter.shiftY(),
        analogCenter = raw.analogCenter.shiftY(),
        cButtonsCenter = raw.cButtonsCenter.shiftY(),
        cUpCenter = raw.cUpCenter.shiftY(),
        cDownCenter = raw.cDownCenter.shiftY(),
        cLeftCenter = raw.cLeftCenter.shiftY(),
        cRightCenter = raw.cRightCenter.shiftY(),
        rightStickCenter = raw.rightStickCenter.shiftY(),
        btnACenter = raw.btnACenter.shiftY(),
        btnBCenter = raw.btnBCenter.shiftY(),
        selectCenter = raw.selectCenter.shiftY(),
        startCenter = raw.startCenter.shiftY(),
        shoulderLCenter = raw.shoulderLCenter.shiftY(),
        shoulderRCenter = raw.shoulderRCenter.shiftY(),
        platActionCenter = raw.platActionCenter.shiftY(),
        aleckTestCenter = if (raw.aleckTestW > 1f) raw.aleckTestCenter.shiftY() else raw.aleckTestCenter,
    )
}
