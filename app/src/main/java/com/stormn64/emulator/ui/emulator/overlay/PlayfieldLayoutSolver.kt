package com.stormn64.emulator.ui.emulator.overlay

import androidx.compose.ui.geometry.Rect
import com.stormn64.emulator.model.ScreenRectConfig
import com.stormn64.emulator.ui.emulator.skin.N64SkinId
import kotlin.math.abs

data class BezelCutoutSpec(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val portraitLeft: Float,
    val portraitTop: Float,
    val portraitRight: Float,
    val portraitBottom: Float,
)

data class PlayfieldLayout(
    val containerW: Int,
    val containerH: Int,
    val isLandscape: Boolean,
    val gameRect: Rect,
    val dockBarRect: Rect,
    val leftWingRect: Rect,
    val rightWingRect: Rect,
    val controlsDeckRect: Rect,
    val edgeHandleRect: Rect,
    val hasSideWings: Boolean,
    val isStretchMode: Boolean,
    val safeLeftPx: Float,
    val safeTopPx: Float,
    val safeRightPx: Float,
    val safeBottomPx: Float,
)

/**
 * Deterministic zero-overlap geometry solver for Portrait, Landscape-Wings, and Stretch modes.
 * Preserves N64 4:3 TV DAR (aspectMode = 0), 16:9 widescreen hack, integer scaling (1), and stretch (2)
 * with symmetric landscape wings and a strictly non-overlapping portrait DockBar below gameRect.
 */
object PlayfieldLayoutSolver {

    private const val DOCK_BAR_DP = 46f
    private const val DOCK_GAP_DP = 6f
    private const val MIN_WING_DP = 56f
    private const val STRETCH_WING_THRESHOLD_DP = 48f

    fun solve(
        containerW: Int,
        containerH: Int,
        nativeW: Int,
        nativeH: Int,
        skinId: N64SkinId,
        aspectMode: Int,
        customScreen: ScreenRectConfig? = null,
        safeLeftPx: Float = 0f,
        safeTopPx: Float = 0f,
        safeRightPx: Float = 0f,
        safeBottomPx: Float = 0f,
        densityPx: Float = 3.0f,
        bezelCutout: BezelCutoutSpec? = null,
        widescreen169: Boolean = false,
    ): PlayfieldLayout {
        val fullW = containerW.toFloat().coerceAtLeast(64f)
        val fullH = containerH.toFloat().coerceAtLeast(64f)
        val d = densityPx.coerceIn(1.5f, 4.5f)
        val safeW = (fullW - safeLeftPx - safeRightPx).coerceAtLeast(64f)
        val safeH = (fullH - safeTopPx - safeBottomPx).coerceAtLeast(64f)
        val isLandscape = containerW > containerH

        val rotated = customScreen != null && (customScreen.rotationDeg == 90 || customScreen.rotationDeg == 270)
        val rawSrcW = (if (rotated) nativeH else nativeW).coerceAtLeast(64).toFloat()
        val rawSrcH = (if (rotated) nativeW else nativeH).coerceAtLeast(64).toFloat()
        val effAspect = customScreen?.aspectMode ?: aspectMode
        val targetDar = if (widescreen169) (16f / 9f) else (4f / 3f)
        val srcAspect = when (effAspect) {
            0 -> if (rotated) (1f / targetDar) else targetDar
            else -> rawSrcW / rawSrcH
        }
        val preset = customScreen?.screenPreset ?: 0

        val dockBarH = DOCK_BAR_DP * d
        val dockGap = DOCK_GAP_DP * d

        // 1. Free Custom screen placement (from LayoutEditorActivity)
        if (customScreen != null && (customScreen.useCustom || preset == 4)) {
            val boxW = safeW * customScreen.widthFraction.coerceIn(0.20f, 1.0f)
            val boxH = safeH * customScreen.heightFraction.coerceIn(0.20f, 1.0f)
            var targetW: Float
            var targetH: Float
            when (customScreen.aspectMode) {
                2, 3 -> {
                    targetW = boxW
                    targetH = boxH
                }
                1 -> {
                    val intScale = minOf((boxW / rawSrcW).toInt(), (boxH / rawSrcH).toInt()).coerceAtLeast(1)
                    targetW = rawSrcW * intScale
                    targetH = rawSrcH * intScale
                }
                else -> {
                    if (boxW / boxH > srcAspect) {
                        targetH = boxH
                        targetW = targetH * srcAspect
                    } else {
                        targetW = boxW
                        targetH = targetW / srcAspect
                    }
                }
            }
            val cx = safeW * customScreen.centerX.coerceIn(0.05f, 0.95f)
            val cy = safeH * customScreen.centerY.coerceIn(0.05f, 0.95f)
            val left = safeLeftPx + (cx - targetW / 2f).coerceIn(0f, (safeW - targetW).coerceAtLeast(0f))
            val top = safeTopPx + (cy - targetH / 2f).coerceIn(0f, (safeH - targetH).coerceAtLeast(0f))
            val gameRect = Rect(left, top, left + targetW, top + targetH)
            return buildAuxiliaryRegions(
                containerW = containerW,
                containerH = containerH,
                isLandscape = isLandscape,
                gameRect = gameRect,
                dockBarH = dockBarH,
                dockGap = dockGap,
                safeLeftPx = safeLeftPx,
                safeTopPx = safeTopPx,
                safeRightPx = safeRightPx,
                safeBottomPx = safeBottomPx,
                densityPx = d,
                forceStretch = false,
            )
        }

        // 2. Fullscreen Stretch (preset == 2 or NONE + Stretch aspect)
        if (preset == 2 || (skinId == N64SkinId.NONE && effAspect == 2)) {
            val gameRect = Rect(0f, 0f, fullW, fullH)
            return buildAuxiliaryRegions(
                containerW = containerW,
                containerH = containerH,
                isLandscape = isLandscape,
                gameRect = gameRect,
                dockBarH = dockBarH,
                dockGap = dockGap,
                safeLeftPx = safeLeftPx,
                safeTopPx = safeTopPx,
                safeRightPx = safeRightPx,
                safeBottomPx = safeBottomPx,
                densityPx = d,
                forceStretch = true,
            )
        }

        // 3. Landscape Zero-Overlap Architecture:
        //    Symmetric cutout allowance keeps leftWingRect & rightWingRect equal-width around centered gameRect
        if (isLandscape) {
            val has3DSkin = skinId != N64SkinId.NONE
            val symSafeX = maxOf(safeLeftPx, safeRightPx)
            val availW = when {
                preset == 3 -> safeW * 0.64f
                has3DSkin -> safeW * 0.70f
                bezelCutout != null -> {
                    val wingFrac = (bezelCutout.right - bezelCutout.left).coerceIn(0.55f, 0.88f)
                    fullW * wingFrac
                }
                else -> safeW
            }
            val availH = when {
                preset == 3 -> safeH * 0.90f
                has3DSkin -> safeH * 0.86f
                bezelCutout != null -> {
                    val vFrac = (bezelCutout.bottom - bezelCutout.top).coerceIn(0.78f, 1.0f)
                    fullH * vFrac
                }
                else -> fullH
            }
            var targetW: Float
            var targetH: Float
            if (availW / availH > srcAspect) {
                targetH = availH
                targetW = targetH * srcAspect
            } else {
                targetW = availW
                targetH = targetW / srcAspect
            }
            if (effAspect == 1 || preset == 3) {
                val intScale = minOf((targetW / rawSrcW).toInt(), (targetH / rawSrcH).toInt()).coerceAtLeast(1)
                targetW = rawSrcW * intScale
                targetH = rawSrcH * intScale
            }
            val left = if (fullW - 2f * symSafeX >= targetW + 2f * MIN_WING_DP * d) {
                (fullW - targetW) / 2f
            } else {
                safeLeftPx + (safeW - targetW) / 2f
            }
            val top = if (has3DSkin || preset == 3) {
                safeTopPx + (safeH - targetH) / 2f
            } else {
                ((fullH - targetH) / 2f).coerceAtLeast(0f)
            }
            val gameRect = Rect(left, top, left + targetW, top + targetH)
            return buildAuxiliaryRegions(
                containerW = containerW,
                containerH = containerH,
                isLandscape = true,
                gameRect = gameRect,
                dockBarH = dockBarH,
                dockGap = dockGap,
                safeLeftPx = safeLeftPx,
                safeTopPx = safeTopPx,
                safeRightPx = safeRightPx,
                safeBottomPx = safeBottomPx,
                densityPx = d,
                forceStretch = false,
            )
        }

        // 4. Portrait Zero-Overlap Architecture:
        //    Top: safeTopPx + small margin -> Game Viewport -> Dock Bar (46dp) -> Lower Controls Deck
        val has3DSkin = skinId != N64SkinId.NONE
        val topPad = if (has3DSkin) (18f * d) else (4f * d)
        val minControlsHeight = (safeH * 0.48f).coerceAtLeast(250f * d)
        val maxGameHByDeck = (safeH - topPad - dockGap - dockBarH - dockGap - minControlsHeight)
            .coerceAtLeast(safeH * 0.28f)
        val availW = when {
            has3DSkin -> safeW * 0.84f
            bezelCutout != null -> {
                val frac = (bezelCutout.portraitRight - bezelCutout.portraitLeft).coerceIn(0.76f, 0.96f)
                safeW * frac
            }
            else -> safeW * 0.92f
        }
        val availH = minOf(
            maxGameHByDeck,
            if (has3DSkin) safeH * 0.36f else safeH * 0.38f,
        )
        var targetW: Float
        var targetH: Float
        if (availW / availH > srcAspect) {
            targetH = availH
            targetW = targetH * srcAspect
        } else {
            targetW = availW
            targetH = targetW / srcAspect
        }
        if (effAspect == 1 || preset == 3) {
            val intScale = minOf((targetW / rawSrcW).toInt(), (targetH / rawSrcH).toInt()).coerceAtLeast(1)
            targetW = rawSrcW * intScale
            targetH = rawSrcH * intScale
        }
        val left = safeLeftPx + (safeW - targetW) / 2f
        val top = safeTopPx + topPad
        val gameRect = Rect(left, top, left + targetW, top + targetH)
        return buildAuxiliaryRegions(
            containerW = containerW,
            containerH = containerH,
            isLandscape = false,
            gameRect = gameRect,
            dockBarH = dockBarH,
            dockGap = dockGap,
            safeLeftPx = safeLeftPx,
            safeTopPx = safeTopPx,
            safeRightPx = safeRightPx,
            safeBottomPx = safeBottomPx,
            densityPx = d,
            forceStretch = false,
        )
    }

    private fun buildAuxiliaryRegions(
        containerW: Int,
        containerH: Int,
        isLandscape: Boolean,
        gameRect: Rect,
        dockBarH: Float,
        dockGap: Float,
        safeLeftPx: Float,
        safeTopPx: Float,
        safeRightPx: Float,
        safeBottomPx: Float,
        densityPx: Float,
        forceStretch: Boolean,
    ): PlayfieldLayout {
        val fullW = containerW.toFloat().coerceAtLeast(64f)
        val fullH = containerH.toFloat().coerceAtLeast(64f)
        val safeRightX = (fullW - safeRightPx).coerceAtLeast(safeLeftPx + 1f)
        val safeBottomY = (fullH - safeBottomPx).coerceAtLeast(safeTopPx + 1f)

        if (isLandscape) {
            val symSafeX = maxOf(safeLeftPx, safeRightPx)
            val minWing = MIN_WING_DP * densityPx
            val edgeAnchorMargin = 8f * densityPx
            val outerEdgeX = maxOf(symSafeX, edgeAnchorMargin)
            val bezelInvariantRail = 156f * densityPx
            val useSymWings = !forceStretch &&
                gameRect.left >= outerEdgeX + minWing &&
                (fullW - outerEdgeX) - gameRect.right >= minWing
            val leftWing: Rect
            val rightWing: Rect
            if (useSymWings) {
                val availLeftW = (gameRect.left - outerEdgeX).coerceAtLeast(0f)
                val availRightW = ((fullW - outerEdgeX) - gameRect.right).coerceAtLeast(0f)
                val wingW = minOf(availLeftW, availRightW, bezelInvariantRail)
                leftWing = Rect(
                    left = outerEdgeX,
                    top = safeTopPx,
                    right = outerEdgeX + wingW,
                    bottom = safeBottomY,
                )
                rightWing = Rect(
                    left = fullW - outerEdgeX - wingW,
                    top = safeTopPx,
                    right = fullW - outerEdgeX,
                    bottom = safeBottomY,
                )
            } else {
                leftWing = Rect(
                    left = safeLeftPx,
                    top = safeTopPx,
                    right = gameRect.left.coerceAtLeast(safeLeftPx),
                    bottom = safeBottomY,
                )
                rightWing = Rect(
                    left = gameRect.right.coerceAtMost(safeRightX),
                    top = safeTopPx,
                    right = safeRightX,
                    bottom = safeBottomY,
                )
            }
            val leftWingW = leftWing.width
            val rightWingW = rightWing.width
            val stretchThreshold = STRETCH_WING_THRESHOLD_DP * densityPx
            val isStretch = forceStretch || leftWingW < stretchThreshold || rightWingW < stretchThreshold
            val hasSideWings = !isStretch && leftWingW >= minWing && rightWingW >= minWing
            val handleW = 36f * densityPx
            val handleH = 36f * densityPx
            val edgeHandle = if (isStretch) {
                Rect(
                    left = safeLeftPx + 4f * densityPx,
                    top = safeTopPx + 6f * densityPx,
                    right = safeLeftPx + 4f * densityPx + handleW,
                    bottom = safeTopPx + 6f * densityPx + handleH,
                )
            } else {
                Rect.Zero
            }
            val deckRect = Rect(safeLeftPx, safeTopPx, safeRightX, safeBottomY)
            return PlayfieldLayout(
                containerW = containerW,
                containerH = containerH,
                isLandscape = true,
                gameRect = gameRect,
                dockBarRect = Rect.Zero,
                leftWingRect = leftWing,
                rightWingRect = rightWing,
                controlsDeckRect = deckRect,
                edgeHandleRect = edgeHandle,
                hasSideWings = hasSideWings,
                isStretchMode = isStretch,
                safeLeftPx = safeLeftPx,
                safeTopPx = safeTopPx,
                safeRightPx = safeRightPx,
                safeBottomPx = safeBottomPx,
            )
        } else {
            val dockTop = (gameRect.bottom + dockGap).coerceAtMost(safeBottomY - dockBarH - 80f * densityPx)
            val dockBot = (dockTop + dockBarH).coerceAtMost(safeBottomY - 40f * densityPx)
            val dockRect = Rect(
                left = safeLeftPx,
                top = dockTop.coerceAtLeast(gameRect.bottom + 1f),
                right = safeRightX,
                bottom = dockBot.coerceAtLeast(dockTop + 24f * densityPx),
            )
            val deckTop = (dockRect.bottom + dockGap).coerceAtMost(safeBottomY - 20f * densityPx)
            val deckRect = Rect(
                left = safeLeftPx,
                top = deckTop,
                right = safeRightX,
                bottom = safeBottomY,
            )
            val deckTooSmall = abs(deckRect.height) < 100f * densityPx
            val edgeHandle = if (forceStretch || deckTooSmall) {
                Rect(
                    left = safeLeftPx + 4f * densityPx,
                    top = safeTopPx + 4f * densityPx,
                    right = safeLeftPx + 40f * densityPx,
                    bottom = safeTopPx + 40f * densityPx,
                )
            } else {
                Rect.Zero
            }
            return PlayfieldLayout(
                containerW = containerW,
                containerH = containerH,
                isLandscape = false,
                gameRect = gameRect,
                dockBarRect = dockRect,
                leftWingRect = Rect.Zero,
                rightWingRect = Rect.Zero,
                controlsDeckRect = deckRect,
                edgeHandleRect = edgeHandle,
                hasSideWings = false,
                isStretchMode = forceStretch || deckTooSmall,
                safeLeftPx = safeLeftPx,
                safeTopPx = safeTopPx,
                safeRightPx = safeRightPx,
                safeBottomPx = safeBottomPx,
            )
        }
    }
}
