package com.stormn64.emulator.ui.emulator.overlay

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.Slider
import androidx.compose.material.SliderDefaults
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Tune
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormn64.emulator.R
import com.stormn64.emulator.model.ConsoleSystem
import com.stormn64.emulator.model.CustomControlPos
import com.stormn64.emulator.model.OrientationControlsLayout
import com.stormn64.emulator.ui.theme.SpaceGrotesk
import com.stormn64.emulator.ui.theme.WatermelonMono
import com.stormn64.emulator.ui.theme.watermelon
import kotlin.math.roundToInt

internal fun ConsoleSystem.shortEditorLabel(): String = this.label

internal fun seedControlsFromRects(
    base: OrientationControlsLayout,
    rects: ResolvedControlRects,
    safeLeftPx: Float,
    safeTopPx: Float,
    safeW: Float,
    safeH: Float,
    mirrored: Boolean,
    portraitMode: Boolean = false,
): OrientationControlsLayout {
    val invW = 1f / safeW.coerceAtLeast(1f)
    val invH = 1f / safeH.coerceAtLeast(1f)
    fun toPos(pt: Offset, oldScale: Float): CustomControlPos {
        val rawX = ((pt.x - safeLeftPx) * invW).coerceIn(0.03f, 0.97f)
        val x = if (mirrored) (1f - rawX).coerceIn(0.03f, 0.97f) else rawX
        val y = ((pt.y - safeTopPx) * invH).coerceIn(0.04f, 0.96f)
        return CustomControlPos(x, y, oldScale)
    }
    fun toQuickPos(pt: Offset, oldScale: Float): CustomControlPos {
        val pos = toPos(pt, oldScale)
        return if (portraitMode) pos.copy(yFraction = maxOf(pos.yFraction, 0.485f)) else pos
    }
    val abCenter = Offset(
        (rects.btnACenter.x + rects.btnBCenter.x) * 0.5f,
        (rects.btnACenter.y + rects.btnBCenter.y) * 0.5f,
    )
    return base.copy(
        analogPos = toPos(rects.analogCenter, base.analogPos.scale),
        dpadPos = toPos(rects.dpadCenter, base.dpadPos.scale),
        cButtonsPos = toPos(rects.cButtonsCenter, base.cButtonsPos.scale),
        rightStickPos = toPos(rects.rightStickCenter, base.rightStickPos.scale),
        abPos = toPos(abCenter, base.abPos.scale),
        btnAPos = toPos(rects.btnACenter, base.btnAPos.scale),
        btnBPos = toPos(rects.btnBCenter, base.btnBPos.scale),
        turboAPos = toPos(rects.turboACenter, base.turboAPos.scale),
        turboBPos = toPos(rects.turboBCenter, base.turboBPos.scale),
        selectPos = toPos(rects.selectCenter, base.selectPos.scale),
        startPos = toPos(rects.startCenter, base.startPos.scale),
        lPos = toPos(rects.shoulderLCenter, base.lPos.scale),
        rPos = toPos(rects.shoulderRCenter, base.rPos.scale),
        platActionPos = toPos(rects.platActionCenter, base.platActionPos.scale),
        menuBtnPos = toQuickPos(rects.menuCenter, base.menuBtnPos.scale),
        rewindBtnPos = toQuickPos(rects.rewindCenter, base.rewindBtnPos.scale),
        fastForwardBtnPos = toQuickPos(rects.fastForwardCenter, base.fastForwardBtnPos.scale),
        quickSaveBtnPos = toQuickPos(rects.quickSaveCenter, base.quickSaveBtnPos.scale),
        quickLoadBtnPos = toQuickPos(rects.quickLoadCenter, base.quickLoadBtnPos.scale),
        screenshotBtnPos = toQuickPos(rects.screenshotCenter, base.screenshotBtnPos.scale),
    )
}

@Composable
internal fun LayoutEditorActionChips(
    panelExpanded: Boolean,
    onTogglePanel: () -> Unit,
    elementsExpanded: Boolean,
    onToggleElements: () -> Unit,
    canUndo: Boolean,
    onUndo: () -> Unit,
    canRedo: Boolean,
    onRedo: () -> Unit,
    showRulers: Boolean,
    onToggleRulers: () -> Unit,
    gridSnapMode: GridSnapMode,
    onCycleGridSnap: () -> Unit,
    mirrorSymmetry: Boolean,
    onToggleMirrorSymmetry: () -> Unit,
    liveTestMode: Boolean,
    onToggleLiveTest: () -> Unit,
    onResetAll: () -> Unit,
    onDone: () -> Unit,
) {
    val colors = watermelon
    val snapActive = gridSnapMode != GridSnapMode.OFF
    val snapLabel = if (snapActive) "${stringResource(R.string.layout_snap_grid)} ${gridSnapMode.label}" else stringResource(R.string.layout_snap_grid)

    EditorChip(active = panelExpanded, onClick = onTogglePanel) {
        Text(stringResource(R.string.layout_screen_btn), color = colors.text, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        Icon(if (panelExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, null, tint = colors.green, modifier = Modifier.size(15.dp))
    }
    EditorChip(active = elementsExpanded, onClick = onToggleElements) {
        Icon(Icons.Filled.Tune, null, tint = colors.green, modifier = Modifier.size(13.dp))
        Spacer(Modifier.width(3.dp))
        Text(stringResource(R.string.layout_elements_btn), color = colors.text, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
    EditorChip(active = false, enabled = canUndo, onClick = onUndo) {
        Icon(Icons.AutoMirrored.Filled.Undo, null, tint = colors.green, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(3.dp))
        Text(stringResource(R.string.layout_undo), color = colors.text, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
    EditorChip(active = false, enabled = canRedo, onClick = onRedo) {
        Icon(Icons.AutoMirrored.Filled.Redo, null, tint = colors.green, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(3.dp))
        Text(stringResource(R.string.layout_redo), color = colors.text, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
    EditorChip(filled = showRulers, onClick = onToggleRulers) {
        Icon(Icons.Filled.Straighten, null, tint = if (showRulers) Color(0xFF05060A) else colors.text2, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(3.dp))
        Text(stringResource(R.string.layout_rulers), color = if (showRulers) Color(0xFF05060A) else colors.text, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
    EditorChip(filled = snapActive, onClick = onCycleGridSnap) {
        Icon(Icons.Filled.GridOn, null, tint = if (snapActive) Color(0xFF05060A) else colors.text2, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(3.dp))
        Text(snapLabel, color = if (snapActive) Color(0xFF05060A) else colors.text, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
    EditorChip(filled = mirrorSymmetry, onClick = onToggleMirrorSymmetry) {
        Icon(Icons.AutoMirrored.Filled.CompareArrows, null, tint = if (mirrorSymmetry) Color(0xFF05060A) else colors.text2, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(3.dp))
        Text(stringResource(R.string.layout_mirror_lr), color = if (mirrorSymmetry) Color(0xFF05060A) else colors.text, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
    EditorChip(filled = liveTestMode, onClick = onToggleLiveTest) {
        Icon(Icons.Filled.TouchApp, null, tint = if (liveTestMode) Color(0xFF05060A) else colors.text2, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(3.dp))
        Text(stringResource(R.string.layout_live_test), color = if (liveTestMode) Color(0xFF05060A) else colors.text, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
    EditorChip(active = false, onClick = onResetAll) {
        Text(stringResource(R.string.layout_reset_all), color = colors.text, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(colors.green)
            .clickable(onClick = onDone)
            .padding(horizontal = 10.dp, vertical = 5.dp),
    ) {
        Text(stringResource(R.string.layout_done), color = Color(0xFF05060A), fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun EditorChip(
    active: Boolean = false,
    filled: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    val colors = watermelon
    Box(
        modifier = Modifier
            .alpha(if (enabled) 1f else 0.42f)
            .clip(RoundedCornerShape(8.dp))
            .background(when { filled -> colors.green; active -> colors.greenDim; else -> colors.surface2 })
            .border(1.dp, if (active) colors.green else Color.Transparent, RoundedCornerShape(8.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 7.dp, vertical = 5.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) { content() }
    }
}

@Composable
internal fun ScreenSliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
) {
    val colors = watermelon
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(label, color = colors.text2, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Text(valueText, color = colors.green, fontFamily = WatermelonMono, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = colors.green, activeTrackColor = colors.green),
            modifier = Modifier.height(34.dp),
        )
    }
}

@Composable
internal fun DraggableNode(
    label: String,
    pos: CustomControlPos,
    centerPx: Offset,
    safeLeftPx: Float,
    safeTopPx: Float,
    safeW: Float,
    safeH: Float,
    mirrored: Boolean,
    sizeDp: Int,
    accent: Color,
    gridSnapMode: GridSnapMode,
    siblings: List<SnapSibling>,
    gameRectFrac: Rect?,
    leftWingCenterFrac: Float?,
    rightWingCenterFrac: Float?,
    liveTestMode: Boolean,
    isSelected: Boolean,
    isLivePressed: Boolean,
    onSelect: () -> Unit,
    onLivePressChange: (Boolean) -> Unit,
    onDragStart: () -> Unit,
    onGuidesChanged: (List<SnapGuideLine>) -> Unit,
    onMove: (CustomControlPos) -> Unit,
) = DraggableNodeBox(
    label = label, pos = pos, centerPx = centerPx, safeLeftPx = safeLeftPx, safeTopPx = safeTopPx,
    safeW = safeW, safeH = safeH, mirrored = mirrored, widthDp = sizeDp, heightDp = sizeDp,
    accent = accent, gridSnapMode = gridSnapMode, siblings = siblings, gameRectFrac = gameRectFrac,
    leftWingCenterFrac = leftWingCenterFrac, rightWingCenterFrac = rightWingCenterFrac,
    liveTestMode = liveTestMode, isSelected = isSelected, isLivePressed = isLivePressed,
    onSelect = onSelect, onLivePressChange = onLivePressChange, onDragStart = onDragStart,
    onGuidesChanged = onGuidesChanged, onMove = onMove,
)

@Composable
internal fun DraggablePillNode(
    label: String,
    pos: CustomControlPos,
    centerPx: Offset,
    safeLeftPx: Float,
    safeTopPx: Float,
    safeW: Float,
    safeH: Float,
    mirrored: Boolean,
    widthDp: Int,
    heightDp: Int,
    accent: Color,
    gridSnapMode: GridSnapMode,
    siblings: List<SnapSibling>,
    gameRectFrac: Rect?,
    leftWingCenterFrac: Float?,
    rightWingCenterFrac: Float?,
    liveTestMode: Boolean,
    isSelected: Boolean,
    isLivePressed: Boolean,
    onSelect: () -> Unit,
    onLivePressChange: (Boolean) -> Unit,
    onDragStart: () -> Unit,
    onGuidesChanged: (List<SnapGuideLine>) -> Unit,
    onMove: (CustomControlPos) -> Unit,
) = DraggableNodeBox(
    label = label, pos = pos, centerPx = centerPx, safeLeftPx = safeLeftPx, safeTopPx = safeTopPx,
    safeW = safeW, safeH = safeH, mirrored = mirrored, widthDp = widthDp, heightDp = heightDp,
    accent = accent, gridSnapMode = gridSnapMode, siblings = siblings, gameRectFrac = gameRectFrac,
    leftWingCenterFrac = leftWingCenterFrac, rightWingCenterFrac = rightWingCenterFrac,
    liveTestMode = liveTestMode, isSelected = isSelected, isLivePressed = isLivePressed,
    onSelect = onSelect, onLivePressChange = onLivePressChange, onDragStart = onDragStart,
    onGuidesChanged = onGuidesChanged, onMove = onMove,
)

@Composable
private fun DraggableNodeBox(
    label: String,
    pos: CustomControlPos,
    centerPx: Offset,
    safeLeftPx: Float,
    safeTopPx: Float,
    safeW: Float,
    safeH: Float,
    mirrored: Boolean,
    widthDp: Int,
    heightDp: Int,
    accent: Color,
    gridSnapMode: GridSnapMode,
    siblings: List<SnapSibling>,
    gameRectFrac: Rect?,
    leftWingCenterFrac: Float?,
    rightWingCenterFrac: Float?,
    liveTestMode: Boolean,
    isSelected: Boolean,
    isLivePressed: Boolean,
    onSelect: () -> Unit,
    onLivePressChange: (Boolean) -> Unit,
    onDragStart: () -> Unit,
    onGuidesChanged: (List<SnapGuideLine>) -> Unit,
    onMove: (CustomControlPos) -> Unit,
) {
    val density = LocalDensity.current
    val scaledWidthDp = (widthDp * pos.scale.coerceIn(0.60f, 1.60f)).roundToInt()
    val scaledHeightDp = (heightDp * pos.scale.coerceIn(0.60f, 1.60f)).roundToInt()
    val widthPx = with(density) { scaledWidthDp.dp.toPx() }
    val heightPx = with(density) { scaledHeightDp.dp.toPx() }
    val halfW = widthPx * 0.5f
    val halfH = heightPx * 0.5f
    val maxX = (safeLeftPx + safeW - halfW - 4f).coerceAtLeast(safeLeftPx + halfW + 4f)
    val maxY = (safeTopPx + safeH - halfH - 4f).coerceAtLeast(safeTopPx + halfH + 4f)
    val drawX = centerPx.x.coerceIn(safeLeftPx + halfW + 4f, maxX)
    val drawY = centerPx.y.coerceIn(safeTopPx + halfH + 4f, maxY)
    val nodeShape = if (heightDp < widthDp) RoundedCornerShape(50) else CircleShape

    val latestPos by rememberUpdatedState(pos)
    val latestCenter by rememberUpdatedState(Offset(drawX, drawY))
    val latestSafeL by rememberUpdatedState(safeLeftPx)
    val latestSafeT by rememberUpdatedState(safeTopPx)
    val latestSafeW by rememberUpdatedState(safeW.coerceAtLeast(1f))
    val latestSafeH by rememberUpdatedState(safeH.coerceAtLeast(1f))
    val latestMirrored by rememberUpdatedState(mirrored)
    val latestGrid by rememberUpdatedState(gridSnapMode)
    val latestSiblings by rememberUpdatedState(siblings)
    val latestGameRect by rememberUpdatedState(gameRectFrac)
    val latestLwFrac by rememberUpdatedState(leftWingCenterFrac)
    val latestRwFrac by rememberUpdatedState(rightWingCenterFrac)
    val latestOnSelect by rememberUpdatedState(onSelect)
    val latestOnDragStart by rememberUpdatedState(onDragStart)
    val latestOnGuides by rememberUpdatedState(onGuidesChanged)
    val latestOnMove by rememberUpdatedState(onMove)
    val latestOnLivePress by rememberUpdatedState(onLivePressChange)

    Box(
        modifier = Modifier
            .offset { IntOffset((drawX - halfW).roundToInt(), (drawY - halfH).roundToInt()) }
            .size(width = scaledWidthDp.dp, height = scaledHeightDp.dp)
            .clip(nodeShape)
            .background(if (isLivePressed) accent.copy(alpha = 0.65f) else if (isSelected) accent.copy(alpha = 0.42f) else accent.copy(alpha = 0.28f))
            .border(if (isLivePressed || isSelected) 3.dp else 2.dp, if (isLivePressed || isSelected) Color.White else accent, nodeShape)
            .clickable(enabled = !liveTestMode) { latestOnSelect() }
            .pointerInput(label, liveTestMode) {
                if (liveTestMode) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        latestOnLivePress(true)
                        waitForUpOrCancellation()
                        latestOnLivePress(false)
                    }
                } else {
                    detectDragGestures(
                        onDragStart = { latestOnDragStart() },
                        onDragEnd = { latestOnGuides(emptyList()) },
                        onDragCancel = { latestOnGuides(emptyList()) },
                    ) { change, dragAmount ->
                        change.consume()
                        val rawNx = ((latestCenter.x + dragAmount.x - latestSafeL) / latestSafeW)
                        val canonX = if (latestMirrored) 1f - rawNx else rawNx
                        val rawNy = ((latestCenter.y + dragAmount.y - latestSafeT) / latestSafeH)
                        val snap = LayoutEditorSnapEngine.computeMagneticSnap(
                            rawX = canonX, rawY = rawNy,
                            halfWFrac = halfW / latestSafeW, halfHFrac = halfH / latestSafeH,
                            siblings = latestSiblings, safeW = latestSafeW, safeH = latestSafeH,
                            densityPx = density.density, gridMode = latestGrid,
                            gameRectFrac = latestGameRect, leftWingCenterFrac = latestLwFrac, rightWingCenterFrac = latestRwFrac,
                        )
                        latestOnGuides(snap.guides)
                        latestOnMove(latestPos.copy(xFraction = snap.xFraction, yFraction = snap.yFraction))
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = Color.White, fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold, fontSize = 10.5.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
internal fun DraggableIconNode(
    icon: ImageVector,
    label: String,
    pos: CustomControlPos,
    centerPx: Offset,
    safeLeftPx: Float,
    safeTopPx: Float,
    safeW: Float,
    safeH: Float,
    mirrored: Boolean,
    accent: Color,
    gridSnapMode: GridSnapMode,
    siblings: List<SnapSibling>,
    gameRectFrac: Rect?,
    leftWingCenterFrac: Float?,
    rightWingCenterFrac: Float?,
    liveTestMode: Boolean,
    isSelected: Boolean,
    isLivePressed: Boolean,
    onSelect: () -> Unit,
    onLivePressChange: (Boolean) -> Unit,
    onDragStart: () -> Unit,
    onGuidesChanged: (List<SnapGuideLine>) -> Unit,
    onMove: (CustomControlPos) -> Unit,
) {
    val density = LocalDensity.current
    val sizeDp = (44f * pos.scale.coerceIn(0.60f, 1.60f)).roundToInt()
    val sizePx = with(density) { sizeDp.dp.toPx() }
    val half = sizePx * 0.5f
    val maxX = (safeLeftPx + safeW - half - 4f).coerceAtLeast(safeLeftPx + half + 4f)
    val maxY = (safeTopPx + safeH - half - 4f).coerceAtLeast(safeTopPx + half + 4f)
    val drawX = centerPx.x.coerceIn(safeLeftPx + half + 4f, maxX)
    val drawY = centerPx.y.coerceIn(safeTopPx + half + 4f, maxY)

    val latestPos by rememberUpdatedState(pos)
    val latestCenter by rememberUpdatedState(Offset(drawX, drawY))
    val latestSafeL by rememberUpdatedState(safeLeftPx)
    val latestSafeT by rememberUpdatedState(safeTopPx)
    val latestSafeW by rememberUpdatedState(safeW.coerceAtLeast(1f))
    val latestSafeH by rememberUpdatedState(safeH.coerceAtLeast(1f))
    val latestMirrored by rememberUpdatedState(mirrored)
    val latestGrid by rememberUpdatedState(gridSnapMode)
    val latestSiblings by rememberUpdatedState(siblings)
    val latestGameRect by rememberUpdatedState(gameRectFrac)
    val latestLwFrac by rememberUpdatedState(leftWingCenterFrac)
    val latestRwFrac by rememberUpdatedState(rightWingCenterFrac)
    val latestOnSelect by rememberUpdatedState(onSelect)
    val latestOnDragStart by rememberUpdatedState(onDragStart)
    val latestOnGuides by rememberUpdatedState(onGuidesChanged)
    val latestOnMove by rememberUpdatedState(onMove)
    val latestOnLivePress by rememberUpdatedState(onLivePressChange)

    Box(
        modifier = Modifier
            .offset { IntOffset((drawX - half).roundToInt(), (drawY - half).roundToInt()) }
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(if (isLivePressed) accent.copy(alpha = 0.45f) else if (isSelected) accent.copy(alpha = 0.25f) else Color(0xCC0D1220))
            .border(if (isLivePressed || isSelected) 2.5.dp else 1.8.dp, if (isLivePressed || isSelected) Color.White else accent, CircleShape)
            .clickable(enabled = !liveTestMode) { latestOnSelect() }
            .pointerInput(label, liveTestMode) {
                if (liveTestMode) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        latestOnLivePress(true)
                        waitForUpOrCancellation()
                        latestOnLivePress(false)
                    }
                } else {
                    detectDragGestures(
                        onDragStart = { latestOnDragStart() },
                        onDragEnd = { latestOnGuides(emptyList()) },
                        onDragCancel = { latestOnGuides(emptyList()) },
                    ) { change, dragAmount ->
                        change.consume()
                        val rawNx = ((latestCenter.x + dragAmount.x - latestSafeL) / latestSafeW)
                        val canonX = if (latestMirrored) 1f - rawNx else rawNx
                        val rawNy = ((latestCenter.y + dragAmount.y - latestSafeT) / latestSafeH)
                        val snap = LayoutEditorSnapEngine.computeMagneticSnap(
                            rawX = canonX, rawY = rawNy,
                            halfWFrac = half / latestSafeW, halfHFrac = half / latestSafeH,
                            siblings = latestSiblings, safeW = latestSafeW, safeH = latestSafeH,
                            densityPx = density.density, gridMode = latestGrid,
                            gameRectFrac = latestGameRect, leftWingCenterFrac = latestLwFrac, rightWingCenterFrac = latestRwFrac,
                        )
                        latestOnGuides(snap.guides)
                        latestOnMove(latestPos.copy(xFraction = snap.xFraction, yFraction = snap.yFraction))
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size((20f * pos.scale.coerceIn(0.60f, 1.60f)).roundToInt().dp))
    }
}
