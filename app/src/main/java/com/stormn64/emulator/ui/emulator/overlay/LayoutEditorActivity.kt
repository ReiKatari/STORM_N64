@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package com.stormn64.emulator.ui.emulator.overlay

import android.content.res.Configuration
import com.stormn64.emulator.ui.common.isSoftwareKeyboardVisible
import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.Surface
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Upload
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormn64.emulator.R
import com.stormn64.emulator.data.N64Prefs
import com.stormn64.emulator.model.ConsoleSystem
import com.stormn64.emulator.model.CustomControlPos
import com.stormn64.emulator.model.OrientationControlsLayout
import com.stormn64.emulator.model.OverlayLayoutPreset
import com.stormn64.emulator.model.ScreenRectConfig
import com.stormn64.emulator.model.SystemOverlayProfile
import com.stormn64.emulator.ui.common.StormBottomBackBar
import com.stormn64.emulator.ui.common.StormDsDialogScaffold
import com.stormn64.emulator.ui.common.StormPlatformDropdown
import com.stormn64.emulator.ui.common.stormHorizontalSafePadding
import com.stormn64.emulator.ui.common.stormTopSystemBarPadding
import com.stormn64.emulator.ui.emulator.skin.BezelRepository
import com.stormn64.emulator.ui.emulator.skin.ConsoleBezelOverlayView
import com.stormn64.emulator.ui.emulator.skin.ConsoleSkinOverlayView
import com.stormn64.emulator.ui.emulator.skin.N64SkinId
import com.stormn64.emulator.ui.emulator.skin.SystemBezelStyle
import com.stormn64.emulator.ui.theme.AppOrientationManager
import com.stormn64.emulator.ui.theme.AppThemeManager
import com.stormn64.emulator.ui.theme.SpaceGrotesk
import com.stormn64.emulator.ui.theme.StormWatermelonTheme
import com.stormn64.emulator.ui.theme.WatermelonMono
import com.stormn64.emulator.ui.theme.watermelon
import kotlin.math.abs
import kotlin.math.roundToInt
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow

class LayoutEditorActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        supportActionBar?.hide()
        if (AppOrientationManager.isLocked()) {
            AppOrientationManager.applyToActivity(this)
        }
        AppThemeManager.applyEdgeToEdgeTheme(this)
        val systemName = intent.getStringExtra("system") ?: ConsoleSystem.N64.name
        val initialSystem = runCatching { ConsoleSystem.valueOf(systemName) }.getOrDefault(ConsoleSystem.N64)
        setContent {
            StormWatermelonTheme {
                LayoutEditorScreen(initialSystem = initialSystem, onDone = { finish() })
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (AppOrientationManager.isLocked()) {
            AppOrientationManager.applyToActivity(this)
        }
        AppThemeManager.applyImmersiveFullscreen(this)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) if (!isSoftwareKeyboardVisible(window?.decorView)) AppThemeManager.applyImmersiveFullscreen(this)
    }
}

@Composable
private fun LayoutEditorScreen(initialSystem: ConsoleSystem, onDone: () -> Unit) {
    val colors = watermelon
    val context = LocalContext.current
    var activeSystem by remember { mutableStateOf(initialSystem) }
    val initialSnapshots = remember { ConsoleSystem.entries.associateWith { N64Prefs.getOverlayProfile(it) } }
    var draftProfiles by remember { mutableStateOf(initialSnapshots) }
    val undoStack = remember { mutableStateListOf<Pair<ConsoleSystem, SystemOverlayProfile>>() }
    val redoStack = remember { mutableStateListOf<Pair<ConsoleSystem, SystemOverlayProfile>>() }
    var panelExpanded by remember { mutableStateOf(false) }
    var elementsPanelExpanded by remember { mutableStateOf(false) }
    var selectedElement by remember { mutableStateOf<EditorElement?>(null) }
    var showRulers by remember { mutableStateOf(true) }
    var gridSnapMode by remember { mutableStateOf(GridSnapMode.OFF) }
    var mirrorSymmetry by remember { mutableStateOf(false) }
    var liveTestMode by remember { mutableStateOf(false) }
    var livePressedLabel by remember { mutableStateOf<String?>(null) }
    var activeGuides by remember { mutableStateOf<List<SnapGuideLine>>(emptyList()) }
    var showExitConfirm by remember { mutableStateOf(false) }

    val profile = draftProfiles[activeSystem] ?: N64Prefs.getOverlayProfile(activeSystem)
    val hasUnsavedChanges = remember(draftProfiles, initialSnapshots) {
        ConsoleSystem.entries.any { draftProfiles[it] != initialSnapshots[it] }
    }

    fun pushUndoSnapshot() {
        if (undoStack.size >= 40) undoStack.removeAt(0)
        undoStack.add(activeSystem to profile)
        redoStack.clear()
    }

    fun performUndo() {
        if (undoStack.isEmpty()) return
        val last = undoStack.removeAt(undoStack.lastIndex)
        if (redoStack.size >= 40) redoStack.removeAt(0)
        redoStack.add(activeSystem to (draftProfiles[activeSystem] ?: profile))
        activeSystem = last.first
        draftProfiles = draftProfiles + (last.first to last.second)
    }

    fun performRedo() {
        if (redoStack.isEmpty()) return
        val nextItem = redoStack.removeAt(redoStack.lastIndex)
        if (undoStack.size >= 40) undoStack.removeAt(0)
        undoStack.add(activeSystem to (draftProfiles[activeSystem] ?: profile))
        activeSystem = nextItem.first
        draftProfiles = draftProfiles + (nextItem.first to nextItem.second)
    }

    fun setDraftProfile(next: SystemOverlayProfile, recordUndo: Boolean = true) {
        if (next == profile) return
        if (recordUndo) pushUndoSnapshot()
        draftProfiles = draftProfiles + (activeSystem to next)
    }

    fun saveAllAndExit() {
        ConsoleSystem.entries.forEach { sys ->
            val draft = draftProfiles[sys]
            if (draft != null && draft != initialSnapshots[sys]) {
                N64Prefs.saveOverlayProfile(sys, draft)
            }
        }
        onDone()
    }

    fun requestExit() {
        if (hasUnsavedChanges) showExitConfirm = true else onDone()
    }

    BackHandler(onBack = ::requestExit)

    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE ||
        configuration.screenWidthDp > configuration.screenHeightDp
    val coreCfg = N64Prefs.coreConfigState.value
    val currentScreenCfg = if (isLandscape) profile.landscapeScreen else profile.portraitScreen
    val currentControls = if (isLandscape) profile.landscapeControls else profile.portraitControls

    fun updateScreenCfg(recordUndo: Boolean = true, transform: (ScreenRectConfig) -> ScreenRectConfig) {
        val nextCfg = transform(currentScreenCfg)
        val next = if (isLandscape) profile.copy(landscapeScreen = nextCfg) else profile.copy(portraitScreen = nextCfg)
        setDraftProfile(next, recordUndo = recordUndo)
    }

    var activeCanvasRects: ResolvedControlRects? = null
    var activeCanvasSafe = FloatArray(4)

    fun updateControls(recordUndo: Boolean = true, transform: (OrientationControlsLayout) -> OrientationControlsLayout) {
        val wasCustom = OverlayLayoutPreset.fromKey(profile.layoutPreset) == OverlayLayoutPreset.CUSTOM
        val seededCur = if (wasCustom || activeCanvasRects == null) {
            currentControls
        } else {
            val sa = activeCanvasSafe
            seedControlsFromRects(
                base = currentControls,
                rects = activeCanvasRects as ResolvedControlRects,
                safeLeftPx = sa[0], safeTopPx = sa[1], safeW = sa[2], safeH = sa[3],
                mirrored = profile.swapDpadAndStick,
                portraitMode = !isLandscape,
            )
        }
        val otherRects = if (wasCustom) {
            null
        } else {
            val ow = if (isLandscape) 1080f else 2400f
            val oh = if (isLandscape) 2400f else 1080f
            computeOverlayControlRects(ow, oh, activeSystem, profile.copy(swapDpadAndStick = false), densityPx = 3f)
        }
        val seededOther = if (otherRects == null) {
            if (isLandscape) profile.portraitControls else profile.landscapeControls
        } else {
            val ow = if (isLandscape) 1080f else 2400f
            val oh = if (isLandscape) 2400f else 1080f
            seedControlsFromRects(
                base = if (isLandscape) profile.portraitControls else profile.landscapeControls,
                rects = otherRects, safeLeftPx = 0f, safeTopPx = 0f, safeW = ow, safeH = oh, mirrored = false,
                portraitMode = isLandscape,
            )
        }
        val nextCtrl = transform(seededCur)
        val next = if (isLandscape) {
            profile.copy(layoutPreset = OverlayLayoutPreset.CUSTOM.key, landscapeControls = nextCtrl, portraitControls = seededOther)
        } else {
            profile.copy(layoutPreset = OverlayLayoutPreset.CUSTOM.key, portraitControls = nextCtrl, landscapeControls = seededOther)
        }
        setDraftProfile(next, recordUndo = recordUndo)
    }

    fun applyElementMove(el: EditorElement, newPos: CustomControlPos, recordUndo: Boolean = false) {
        updateControls(recordUndo = recordUndo) { ctrl ->
            if (mirrorSymmetry) {
                LayoutEditorSnapEngine.applyMirrorSymmetry(ctrl, el, newPos)
            } else {
                LayoutEditorSnapEngine.updateElementPos(ctrl, el, newPos)
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(Color(0xFF05070E))) {
        Surface(color = colors.surface.copy(alpha = 0.98f), elevation = 0.dp, modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.fillMaxWidth().stormTopSystemBarPadding().stormHorizontalSafePadding().padding(horizontal = 8.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                if (isLandscape) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        StormPlatformDropdown(
                            selectedSystem = activeSystem,
                            onSelectSystem = { activeSystem = it; selectedElement = null },
                            modifier = Modifier.widthIn(min = 148.dp, max = 210.dp),
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.weight(1f)) {
                            LayoutEditorActionChips(
                                panelExpanded = panelExpanded, onTogglePanel = { panelExpanded = !panelExpanded },
                                elementsExpanded = elementsPanelExpanded, onToggleElements = { elementsPanelExpanded = !elementsPanelExpanded },
                                canUndo = undoStack.isNotEmpty(), onUndo = ::performUndo,
                                canRedo = redoStack.isNotEmpty(), onRedo = ::performRedo,
                                showRulers = showRulers, onToggleRulers = { showRulers = !showRulers },
                                gridSnapMode = gridSnapMode, onCycleGridSnap = { gridSnapMode = gridSnapMode.cycleNext() },
                                mirrorSymmetry = mirrorSymmetry, onToggleMirrorSymmetry = { mirrorSymmetry = !mirrorSymmetry },
                                liveTestMode = liveTestMode, onToggleLiveTest = { liveTestMode = !liveTestMode; livePressedLabel = null; activeGuides = emptyList() },
                                onResetAll = { setDraftProfile(N64Prefs.defaultOverlayFor(activeSystem), recordUndo = true); selectedElement = null },
                                onDone = ::saveAllAndExit,
                            )
                        }
                    }
                } else {
                    StormPlatformDropdown(
                        selectedSystem = activeSystem,
                        onSelectSystem = { activeSystem = it; selectedElement = null },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
                        LayoutEditorActionChips(
                            panelExpanded = panelExpanded, onTogglePanel = { panelExpanded = !panelExpanded },
                            elementsExpanded = elementsPanelExpanded, onToggleElements = { elementsPanelExpanded = !elementsPanelExpanded },
                            canUndo = undoStack.isNotEmpty(), onUndo = ::performUndo,
                            canRedo = redoStack.isNotEmpty(), onRedo = ::performRedo,
                            showRulers = showRulers, onToggleRulers = { showRulers = !showRulers },
                            gridSnapMode = gridSnapMode, onCycleGridSnap = { gridSnapMode = gridSnapMode.cycleNext() },
                            mirrorSymmetry = mirrorSymmetry, onToggleMirrorSymmetry = { mirrorSymmetry = !mirrorSymmetry },
                            liveTestMode = liveTestMode, onToggleLiveTest = { liveTestMode = !liveTestMode; livePressedLabel = null; activeGuides = emptyList() },
                            onResetAll = { setDraftProfile(N64Prefs.defaultOverlayFor(activeSystem), recordUndo = true); selectedElement = null },
                            onDone = ::saveAllAndExit,
                        )
                    }
                }
            }
        }
        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(colors.line))

        if (liveTestMode) {
            Box(modifier = Modifier.fillMaxWidth().background(colors.surface.copy(alpha = 0.90f)).padding(horizontal = 12.dp, vertical = 5.dp), contentAlignment = Alignment.Center) {
                val pressed = livePressedLabel
                val text = if (pressed != null) stringResource(R.string.layout_live_test_pressed_fmt, pressed) else stringResource(R.string.layout_live_test_hint)
                Text(text, color = colors.green, fontFamily = WatermelonMono, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(colors.green.copy(alpha = 0.35f)))
        } else {
            selectedElement?.let { selEl ->
                val selPos = LayoutEditorSnapEngine.posForElement(currentControls, selEl)
                val selLabel = editorElementLabel(selEl, activeSystem)
                LayoutEditorInspectorBar(
                    elementLabel = selLabel,
                    pos = selPos,
                    opacityPercent = profile.opacityPercent,
                    onNudge = { dx, dy ->
                        val nextPos = selPos.copy(
                            xFraction = (selPos.xFraction + dx).coerceIn(0.03f, 0.97f),
                            yFraction = (selPos.yFraction + dy).coerceIn(0.04f, 0.96f),
                        )
                        applyElementMove(selEl, nextPos, recordUndo = true)
                    },
                    onScaleChange = { sc ->
                        applyElementMove(selEl, selPos.copy(scale = sc), recordUndo = false)
                    },
                    onOpacityChange = { op ->
                        setDraftProfile(profile.copy(opacityPercent = op), recordUndo = false)
                    },
                    onHide = {
                        setDraftProfile(hideEditorElement(profile, selEl))
                        selectedElement = null
                    },
                    onResetSelected = {
                        val defaults = if (isLandscape) N64Prefs.defaultOverlayFor(activeSystem).landscapeControls else N64Prefs.defaultOverlayFor(activeSystem).portraitControls
                        updateControls(recordUndo = true) { ctrl -> LayoutEditorSnapEngine.resetSelectedElement(ctrl, selEl, defaults) }
                    },
                    onDone = { selectedElement = null },
                )
            }
        }

        BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth().clipToBounds()) {
            val w = constraints.maxWidth.toFloat().coerceAtLeast(1f)
            val h = constraints.maxHeight.toFloat().coerceAtLeast(1f)
            val density = LocalDensity.current
            val layoutDir = LocalLayoutDirection.current
            val safeInsets = WindowInsets.safeDrawing
            val safeL = safeInsets.getLeft(density, layoutDir).toFloat()
            val safeR = safeInsets.getRight(density, layoutDir).toFloat()
            val safeT = 0f
            val safeB = if (isLandscape) safeInsets.getBottom(density).toFloat() else 0f
            val safeW = (w - safeL - safeR).coerceAtLeast(64f)
            val safeH = (h - safeT - safeB).coerceAtLeast(64f)

            val effectiveSkinEnabled = if (coreCfg.autoSkinBezelOrientation) !isLandscape else coreCfg.consoleSkinEnabled
            val effectiveBezelStyle = if (coreCfg.autoSkinBezelOrientation) {
                if (isLandscape) profile.bezelStyle.takeIf { it.isNotBlank() && !it.equals("none", ignoreCase = true) } ?: "hardware_art" else "none"
            } else {
                profile.bezelStyle
            }
            val activeSkin = if (effectiveSkinEnabled) N64SkinId.fromKey(N64Prefs.getSkinKey(activeSystem), activeSystem) else N64SkinId.NONE
            val bezelCutout = BezelRepository.getCutoutSpec(context, effectiveBezelStyle)?.let {
                BezelCutoutSpec(it.left, it.top, it.right, it.bottom, it.portraitLeft, it.portraitTop, it.portraitRight, it.portraitBottom)
            }
            val solverLayout = PlayfieldLayoutSolver.solve(
                containerW = w.roundToInt(), containerH = h.roundToInt(), nativeW = 320, nativeH = 240,
                skinId = activeSkin, aspectMode = currentScreenCfg.aspectMode, customScreen = currentScreenCfg,
                safeLeftPx = safeL, safeTopPx = safeT, safeRightPx = safeR, safeBottomPx = safeB,
                densityPx = density.density, bezelCutout = bezelCutout, widescreen169 = coreCfg.widescreen169,
            )
            val viewportRect = solverLayout.gameRect
            val ctrlRects = computeOverlayControlRects(
                width = w, height = h, system = activeSystem, profile = profile,
                safeLeftPx = safeL, safeTopPx = safeT, safeRightPx = safeR, safeBottomPx = safeB,
                densityPx = density.density, playfieldLayout = solverLayout,
            )
            activeCanvasRects = ctrlRects
            activeCanvasSafe = floatArrayOf(safeL, safeT, safeW, safeH)
            val mirrored = profile.swapDpadAndStick
            val abClusterCenter = Offset((ctrlRects.btnACenter.x + ctrlRects.btnBCenter.x) * 0.5f, (ctrlRects.btnACenter.y + ctrlRects.btnBCenter.y) * 0.5f)
            val gameRectFrac = Rect(
                ((viewportRect.left - safeL) / safeW).coerceIn(0f, 1f),
                ((viewportRect.top - safeT) / safeH).coerceIn(0f, 1f),
                ((viewportRect.right - safeL) / safeW).coerceIn(0f, 1f),
                ((viewportRect.bottom - safeT) / safeH).coerceIn(0f, 1f),
            )
            val lwFrac = if (solverLayout.isLandscape && solverLayout.hasSideWings) ((solverLayout.leftWingRect.center.x - safeL) / safeW) else null
            val rwFrac = if (solverLayout.isLandscape && solverLayout.hasSideWings) ((solverLayout.rightWingRect.center.x - safeL) / safeW) else null

            val hideSkinNow = currentScreenCfg.hideSkinInFullscreen && (
                currentScreenCfg.screenPreset == 1 || currentScreenCfg.screenPreset == 2 ||
                    (currentScreenCfg.useCustom && currentScreenCfg.widthFraction >= 0.96f && currentScreenCfg.heightFraction >= 0.88f)
                )
            if (!hideSkinNow && activeSkin != N64SkinId.NONE) {
                ConsoleSkinOverlayView(skinId = activeSkin, screenRect = viewportRect, dimmingPercent = N64Prefs.getSkinDimming(activeSystem), modifier = Modifier.fillMaxSize())
            } else if (!hideSkinNow && SystemBezelStyle.fromKey(effectiveBezelStyle) != SystemBezelStyle.NONE) {
                ConsoleBezelOverlayView(system = activeSystem, profile = profile, screenRect = viewportRect, modifier = Modifier.fillMaxSize())
            }

            LayoutEditorRulersAndGridCanvas(
                safeLeftPx = safeL, safeTopPx = safeT, safeW = safeW, safeH = safeH,
                showRulers = showRulers, gridSnapMode = gridSnapMode,
                solverLayout = solverLayout, viewportRect = viewportRect,
                activeGuides = activeGuides, mirrored = mirrored,
            )

            val vpWidthDp = with(density) { viewportRect.width.toDp() }
            val vpHeightDp = with(density) { viewportRect.height.toDp() }
            val latestSafeL by rememberUpdatedState(safeL)
            val latestSafeT by rememberUpdatedState(safeT)
            val latestSafeW by rememberUpdatedState(safeW)
            val latestSafeH by rememberUpdatedState(safeH)
            val latestVp by rememberUpdatedState(viewportRect)
            val latestScr by rememberUpdatedState(currentScreenCfg)
            val latestGridMode by rememberUpdatedState(gridSnapMode)
            val latestLive by rememberUpdatedState(liveTestMode)
            val latestUndo by rememberUpdatedState(::pushUndoSnapshot)
            val latestUpdScr by rememberUpdatedState(::updateScreenCfg)

            Box(
                modifier = Modifier
                    .offset { IntOffset(viewportRect.left.roundToInt(), viewportRect.top.roundToInt()) }
                    .size(width = vpWidthDp, height = vpHeightDp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xBB0F172A))
                    .border(2.dp, colors.green, RoundedCornerShape(8.dp))
                    .pointerInput(activeSystem, isLandscape, liveTestMode) {
                        if (latestLive) return@pointerInput
                        detectDragGestures(onDragStart = { latestUndo() }) { change, drag ->
                            change.consume()
                            val vr = latestVp
                            val sw = latestSafeW; val sh = latestSafeH
                            val curCx = (vr.center.x - latestSafeL) / sw
                            val curCy = (vr.center.y - latestSafeT) / sh
                            var nx = LayoutEditorSnapEngine.snapToGrid(curCx + drag.x / sw, latestGridMode, 0.05f, 0.95f)
                            val ny = LayoutEditorSnapEngine.snapToGrid(curCy + drag.y / sh, latestGridMode, 0.05f, 0.95f)
                            if (abs(nx - 0.5f) < 0.018f) nx = 0.5f
                            latestUpdScr(false) {
                                it.copy(
                                    useCustom = true, screenPreset = 4, centerX = nx, centerY = ny,
                                    widthFraction = if (it.useCustom) it.widthFraction else (vr.width / sw).coerceIn(0.20f, 1.0f),
                                    heightFraction = if (it.useCustom) it.heightFraction else (vr.height / sh).coerceIn(0.20f, 1.0f),
                                )
                            }
                        }
                    },
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center, modifier = Modifier.align(Alignment.Center).padding(6.dp)) {
                    Icon(Icons.Filled.OpenWith, contentDescription = null, tint = colors.green, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.height(4.dp))
                    Text(stringResource(R.string.layout_screen_title_fmt, activeSystem.shortEditorLabel(), stringResource(if (isLandscape) R.string.layout_landscape else R.string.layout_portrait)), color = Color.White, fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Text("${viewportRect.width.roundToInt()}x${viewportRect.height.roundToInt()} px | ${currentScreenCfg.rotationDeg}°", color = colors.green, fontFamily = WatermelonMono, fontSize = 10.sp)
                    Text(stringResource(R.string.layout_drag_hint), color = Color.White.copy(alpha = 0.85f), fontSize = 9.5.sp)
                }
                if (!liveTestMode) {
                    Box(
                        modifier = Modifier.align(Alignment.BottomEnd).size(36.dp).clip(RoundedCornerShape(topStart = 10.dp)).background(colors.green)
                            .pointerInput(activeSystem, isLandscape) {
                                detectDragGestures(onDragStart = { latestUndo() }) { change, drag ->
                                    change.consume()
                                    val sw = latestSafeW; val sh = latestSafeH
                                    val vr = latestVp; val snap = latestScr
                                    val curWf = if (snap.useCustom) snap.widthFraction else (vr.width / sw)
                                    val curHf = if (snap.useCustom) snap.heightFraction else (vr.height / sh)
                                    val nwf = LayoutEditorSnapEngine.snapToGrid(curWf + (drag.x * 1.6f) / sw, latestGridMode, 0.20f, 1.0f)
                                    val nhf = LayoutEditorSnapEngine.snapToGrid(curHf + (drag.y * 1.6f) / sh, latestGridMode, 0.20f, 1.0f)
                                    latestUpdScr(false) {
                                        it.copy(useCustom = true, screenPreset = 4, aspectMode = if (it.aspectMode == 1) 1 else 2, widthFraction = nwf, heightFraction = nhf)
                                    }
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) { Text("\u2921", color = Color(0xFF05060A), fontWeight = FontWeight.ExtraBold, fontSize = 15.sp) }
                }
            }

            val meta = resolvePlatformLayoutMeta(activeSystem, profile)
            fun pressCb(lbl: String): (Boolean) -> Unit = { p -> livePressedLabel = if (p) lbl else if (livePressedLabel == lbl) null else livePressedLabel }
            fun nodeStart(el: EditorElement) { selectedElement = el; pushUndoSnapshot() }
            fun sibsFor(el: EditorElement) = LayoutEditorSnapEngine.collectVisibleSnapSiblings(el, profile, meta, ctrlRects, safeL, safeT, safeW, safeH, mirrored)

            if (profile.showLeftAnalog && profile.useAnalogStick) {
                val lbl = editorElementLabel(EditorElement.ANALOG, activeSystem)
                DraggableNode(lbl, currentControls.analogPos, ctrlRects.analogCenter, safeL, safeT, safeW, safeH, mirrored, 92, colors.green, gridSnapMode, sibsFor(EditorElement.ANALOG), gameRectFrac, lwFrac, rwFrac, liveTestMode, selectedElement == EditorElement.ANALOG, livePressedLabel == lbl, { selectedElement = EditorElement.ANALOG }, pressCb(lbl), { nodeStart(EditorElement.ANALOG) }, { activeGuides = it }) { n -> applyElementMove(EditorElement.ANALOG, n) }
            }
            if (profile.showDpad && !meta.isArcadeSystem) {
                val lbl = editorElementLabel(EditorElement.DPAD, activeSystem)
                DraggableNode(lbl, currentControls.dpadPos, ctrlRects.dpadCenter, safeL, safeT, safeW, safeH, mirrored, 84, Color(0xFF94A3B8), gridSnapMode, sibsFor(EditorElement.DPAD), gameRectFrac, lwFrac, rwFrac, liveTestMode, selectedElement == EditorElement.DPAD, livePressedLabel == lbl, { selectedElement = EditorElement.DPAD }, pressCb(lbl), { nodeStart(EditorElement.DPAD) }, { activeGuides = it }) { n -> applyElementMove(EditorElement.DPAD, n) }
            }
            if (meta.showCButtons) {
                DraggableNode("C-Pad", currentControls.cButtonsPos, ctrlRects.cButtonsCenter, safeL, safeT, safeW, safeH, mirrored, 90, Color(0xFFFACC15), gridSnapMode, sibsFor(EditorElement.C_BUTTONS), gameRectFrac, lwFrac, rwFrac, liveTestMode, selectedElement == EditorElement.C_BUTTONS, livePressedLabel == "C-Pad", { selectedElement = EditorElement.C_BUTTONS }, pressCb("C-Pad"), { nodeStart(EditorElement.C_BUTTONS) }, { activeGuides = it }) { n -> applyElementMove(EditorElement.C_BUTTONS, n) }
            }
            if (profile.showRightStick) {
                val lbl = stringResource(R.string.layout_rstick)
                DraggableNode(lbl, currentControls.rightStickPos, ctrlRects.rightStickCenter, safeL, safeT, safeW, safeH, mirrored, 84, Color(0xFF00E5FF), gridSnapMode, sibsFor(EditorElement.RIGHT_STICK), gameRectFrac, lwFrac, rwFrac, liveTestMode, selectedElement == EditorElement.RIGHT_STICK, livePressedLabel == lbl, { selectedElement = EditorElement.RIGHT_STICK }, pressCb(lbl), { nodeStart(EditorElement.RIGHT_STICK) }, { activeGuides = it }) { n -> applyElementMove(EditorElement.RIGHT_STICK, n) }
            }
            if (profile.showABButtons) {
                if (profile.separateABButtons) {
                    DraggableNode("A", currentControls.btnAPos, ctrlRects.btnACenter, safeL, safeT, safeW, safeH, mirrored, 58, Color(0xFF3B82F6), gridSnapMode, sibsFor(EditorElement.BTN_A), gameRectFrac, lwFrac, rwFrac, liveTestMode, selectedElement == EditorElement.BTN_A, livePressedLabel == "A", { selectedElement = EditorElement.BTN_A }, pressCb("A"), { nodeStart(EditorElement.BTN_A) }, { activeGuides = it }) { n -> applyElementMove(EditorElement.BTN_A, n) }
                    DraggableNode("B", currentControls.btnBPos, ctrlRects.btnBCenter, safeL, safeT, safeW, safeH, mirrored, 58, Color(0xFF22C55E), gridSnapMode, sibsFor(EditorElement.BTN_B), gameRectFrac, lwFrac, rwFrac, liveTestMode, selectedElement == EditorElement.BTN_B, livePressedLabel == "B", { selectedElement = EditorElement.BTN_B }, pressCb("B"), { nodeStart(EditorElement.BTN_B) }, { activeGuides = it }) { n -> applyElementMove(EditorElement.BTN_B, n) }
                } else {
                    DraggableNode("A / B", currentControls.abPos, abClusterCenter, safeL, safeT, safeW, safeH, mirrored, 88, Color(0xFF3B82F6), gridSnapMode, sibsFor(EditorElement.AB_CLUSTER), gameRectFrac, lwFrac, rwFrac, liveTestMode, selectedElement == EditorElement.AB_CLUSTER, livePressedLabel == "A / B", { selectedElement = EditorElement.AB_CLUSTER }, pressCb("A / B"), { nodeStart(EditorElement.AB_CLUSTER) }, { activeGuides = it }) { n -> applyElementMove(EditorElement.AB_CLUSTER, n) }
                }
            }
            if (profile.showTurboButtons) {
                DraggableNode("TA", currentControls.turboAPos, ctrlRects.turboACenter, safeL, safeT, safeW, safeH, mirrored, 46, Color(0xFFF59E0B), gridSnapMode, sibsFor(EditorElement.TURBO_A), gameRectFrac, lwFrac, rwFrac, liveTestMode, selectedElement == EditorElement.TURBO_A, livePressedLabel == "TA", { selectedElement = EditorElement.TURBO_A }, pressCb("TA"), { nodeStart(EditorElement.TURBO_A) }, { activeGuides = it }) { n -> applyElementMove(EditorElement.TURBO_A, n) }
                DraggableNode("TB", currentControls.turboBPos, ctrlRects.turboBCenter, safeL, safeT, safeW, safeH, mirrored, 46, Color(0xFFF59E0B), gridSnapMode, sibsFor(EditorElement.TURBO_B), gameRectFrac, lwFrac, rwFrac, liveTestMode, selectedElement == EditorElement.TURBO_B, livePressedLabel == "TB", { selectedElement = EditorElement.TURBO_B }, pressCb("TB"), { nodeStart(EditorElement.TURBO_B) }, { activeGuides = it }) { n -> applyElementMove(EditorElement.TURBO_B, n) }
            }
            if (meta.showZButton) {
                DraggablePillNode("Z", currentControls.selectPos, ctrlRects.selectCenter, safeL, safeT, safeW, safeH, mirrored, 56, 22, colors.green, gridSnapMode, sibsFor(EditorElement.SELECT), gameRectFrac, lwFrac, rwFrac, liveTestMode, selectedElement == EditorElement.SELECT, livePressedLabel == "Z", { selectedElement = EditorElement.SELECT }, pressCb("Z"), { nodeStart(EditorElement.SELECT) }, { activeGuides = it }) { n -> applyElementMove(EditorElement.SELECT, n) }
            }
            if (meta.showStartButton) {
                if (activeSystem == ConsoleSystem.ALECK64) {
                    DraggablePillNode("1P START", currentControls.startPos, ctrlRects.startCenter, safeL, safeT, safeW, safeH, mirrored, 62, 22, colors.red, gridSnapMode, sibsFor(EditorElement.START), gameRectFrac, lwFrac, rwFrac, liveTestMode, selectedElement == EditorElement.START, livePressedLabel == "1P START", { selectedElement = EditorElement.START }, pressCb("1P START"), { nodeStart(EditorElement.START) }, { activeGuides = it }) { n -> applyElementMove(EditorElement.START, n) }
                } else {
                    DraggableNode("START", currentControls.startPos, ctrlRects.startCenter, safeL, safeT, safeW, safeH, mirrored, 48, colors.red, gridSnapMode, sibsFor(EditorElement.START), gameRectFrac, lwFrac, rwFrac, liveTestMode, selectedElement == EditorElement.START, livePressedLabel == "START", { selectedElement = EditorElement.START }, pressCb("START"), { nodeStart(EditorElement.START) }, { activeGuides = it }) { n -> applyElementMove(EditorElement.START, n) }
                }
            }
            if (meta.showPlatActionPill && meta.platActionLabel.isNotEmpty()) {
                val lbl = meta.platActionLabel
                DraggablePillNode(lbl, currentControls.platActionPos, ctrlRects.platActionCenter, safeL, safeT, safeW, safeH, mirrored, 62, 22, Color(0xFF38BDF8), gridSnapMode, sibsFor(EditorElement.PLAT_ACTION), gameRectFrac, lwFrac, rwFrac, liveTestMode, selectedElement == EditorElement.PLAT_ACTION, livePressedLabel == lbl, { selectedElement = EditorElement.PLAT_ACTION }, pressCb(lbl), { nodeStart(EditorElement.PLAT_ACTION) }, { activeGuides = it }) { n -> applyElementMove(EditorElement.PLAT_ACTION, n) }
            }
            if (meta.showShoulders) {
                DraggablePillNode("L", currentControls.lPos, ctrlRects.shoulderLCenter, safeL, safeT, safeW, safeH, mirrored, 64, 24, colors.green, gridSnapMode, sibsFor(EditorElement.SHOULDER_L), gameRectFrac, lwFrac, rwFrac, liveTestMode, selectedElement == EditorElement.SHOULDER_L, livePressedLabel == "L", { selectedElement = EditorElement.SHOULDER_L }, pressCb("L"), { nodeStart(EditorElement.SHOULDER_L) }, { activeGuides = it }) { n -> applyElementMove(EditorElement.SHOULDER_L, n) }
                DraggablePillNode("R", currentControls.rPos, ctrlRects.shoulderRCenter, safeL, safeT, safeW, safeH, mirrored, 64, 24, colors.green, gridSnapMode, sibsFor(EditorElement.SHOULDER_R), gameRectFrac, lwFrac, rwFrac, liveTestMode, selectedElement == EditorElement.SHOULDER_R, livePressedLabel == "R", { selectedElement = EditorElement.SHOULDER_R }, pressCb("R"), { nodeStart(EditorElement.SHOULDER_R) }, { activeGuides = it }) { n -> applyElementMove(EditorElement.SHOULDER_R, n) }
            }
            if (profile.showQuickStrip && profile.showRewindBtn) {
                val lbl = stringResource(R.string.qbtn_rewind)
                DraggableIconNode(Icons.Filled.History, lbl, currentControls.rewindBtnPos, ctrlRects.rewindCenter, safeL, safeT, safeW, safeH, mirrored, Color(0xFF94A3B8), gridSnapMode, sibsFor(EditorElement.REWIND), gameRectFrac, lwFrac, rwFrac, liveTestMode, selectedElement == EditorElement.REWIND, livePressedLabel == lbl, { selectedElement = EditorElement.REWIND }, pressCb(lbl), { nodeStart(EditorElement.REWIND) }, { activeGuides = it }) { n -> applyElementMove(EditorElement.REWIND, n) }
            }
            if (profile.showQuickStrip && profile.showFastForwardBtn) {
                val lbl = stringResource(R.string.qbtn_ff)
                DraggableIconNode(Icons.Filled.FastForward, lbl, currentControls.fastForwardBtnPos, ctrlRects.fastForwardCenter, safeL, safeT, safeW, safeH, mirrored, colors.green, gridSnapMode, sibsFor(EditorElement.FAST_FORWARD), gameRectFrac, lwFrac, rwFrac, liveTestMode, selectedElement == EditorElement.FAST_FORWARD, livePressedLabel == lbl, { selectedElement = EditorElement.FAST_FORWARD }, pressCb(lbl), { nodeStart(EditorElement.FAST_FORWARD) }, { activeGuides = it }) { n -> applyElementMove(EditorElement.FAST_FORWARD, n) }
            }
            if (profile.showQuickStrip && profile.showQuickSaveBtn) {
                val lbl = stringResource(R.string.qbtn_qsave)
                DraggableIconNode(Icons.Filled.Save, lbl, currentControls.quickSaveBtnPos, ctrlRects.quickSaveCenter, safeL, safeT, safeW, safeH, mirrored, Color(0xFF38BDF8), gridSnapMode, sibsFor(EditorElement.QUICK_SAVE), gameRectFrac, lwFrac, rwFrac, liveTestMode, selectedElement == EditorElement.QUICK_SAVE, livePressedLabel == lbl, { selectedElement = EditorElement.QUICK_SAVE }, pressCb(lbl), { nodeStart(EditorElement.QUICK_SAVE) }, { activeGuides = it }) { n -> applyElementMove(EditorElement.QUICK_SAVE, n) }
            }
            if (profile.showQuickStrip && profile.showQuickLoadBtn) {
                val lbl = stringResource(R.string.qbtn_qload)
                DraggableIconNode(Icons.Filled.Upload, lbl, currentControls.quickLoadBtnPos, ctrlRects.quickLoadCenter, safeL, safeT, safeW, safeH, mirrored, Color(0xFFA855F7), gridSnapMode, sibsFor(EditorElement.QUICK_LOAD), gameRectFrac, lwFrac, rwFrac, liveTestMode, selectedElement == EditorElement.QUICK_LOAD, livePressedLabel == lbl, { selectedElement = EditorElement.QUICK_LOAD }, pressCb(lbl), { nodeStart(EditorElement.QUICK_LOAD) }, { activeGuides = it }) { n -> applyElementMove(EditorElement.QUICK_LOAD, n) }
            }
            if (profile.showQuickStrip && profile.showScreenshotBtn) {
                val lbl = stringResource(R.string.qbtn_screenshot)
                DraggableIconNode(Icons.Filled.CameraAlt, lbl, currentControls.screenshotBtnPos, ctrlRects.screenshotCenter, safeL, safeT, safeW, safeH, mirrored, Color(0xFF00E5FF), gridSnapMode, sibsFor(EditorElement.SCREENSHOT), gameRectFrac, lwFrac, rwFrac, liveTestMode, selectedElement == EditorElement.SCREENSHOT, livePressedLabel == lbl, { selectedElement = EditorElement.SCREENSHOT }, pressCb(lbl), { nodeStart(EditorElement.SCREENSHOT) }, { activeGuides = it }) { n -> applyElementMove(EditorElement.SCREENSHOT, n) }
            }
            if (profile.showMenuBtn || !profile.showQuickStrip) {
                val lbl = stringResource(R.string.qbtn_menu)
                DraggableIconNode(Icons.Filled.Menu, lbl, currentControls.menuBtnPos, ctrlRects.menuCenter, safeL, safeT, safeW, safeH, mirrored, Color.White, gridSnapMode, sibsFor(EditorElement.MENU), gameRectFrac, lwFrac, rwFrac, liveTestMode, selectedElement == EditorElement.MENU, livePressedLabel == lbl, { selectedElement = EditorElement.MENU }, pressCb(lbl), { nodeStart(EditorElement.MENU) }, { activeGuides = it }) { n -> applyElementMove(EditorElement.MENU, n) }
            }

            if (!liveTestMode) {
                selectedElement?.let { selEl ->
                    val selPos = LayoutEditorSnapEngine.posForElement(currentControls, selEl)
                    LayoutEditorHudPill(
                        label = editorElementLabel(selEl, activeSystem).uppercase(),
                        xFraction = selPos.xFraction,
                        yFraction = selPos.yFraction,
                        scale = selPos.scale,
                        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp),
                    )
                }
            }
        }

        StormBottomBackBar(onBack = ::requestExit)
    }

    if (panelExpanded) {
        var editLandscapeScreen by remember(panelExpanded, isLandscape) { mutableStateOf(isLandscape) }
        val editedScreenCfg = if (editLandscapeScreen) profile.landscapeScreen else profile.portraitScreen
        StormDsDialogScaffold(
            onDismiss = { panelExpanded = false },
            title = stringResource(R.string.layout_screen_btn),
            icon = Icons.Filled.Fullscreen,
            maxWidth = 520.dp,
            maxHeightFraction = 0.85f,
            fillHeight = false,
            showBottomBackButton = true,
        ) {
            LayoutEditorScreenPanelBody(
                activeSystem = activeSystem,
                coreCfg = coreCfg,
                editLandscapeScreen = editLandscapeScreen,
                editedScreenCfg = editedScreenCfg,
                onSelectOrientationTab = { editLandscapeScreen = it },
                onUpdateEditedScreen = { transform ->
                    val nextCfg = transform(editedScreenCfg)
                    setDraftProfile(if (editLandscapeScreen) profile.copy(landscapeScreen = nextCfg) else profile.copy(portraitScreen = nextCfg))
                },
            )
        }
    }

    if (elementsPanelExpanded) {
        LayoutEditorElementsDialog(
            system = activeSystem,
            profile = profile,
            analogScale = currentControls.analogPos.scale,
            dpadScale = currentControls.dpadPos.scale,
            rStickScale = currentControls.rightStickPos.scale,
            onSetProfile = { setDraftProfile(it) },
            onAnalogScaleChange = { s -> updateControls(recordUndo = false) { it.copy(analogPos = it.analogPos.copy(scale = s)) } },
            onDpadScaleChange = { s -> updateControls(recordUndo = false) { it.copy(dpadPos = it.dpadPos.copy(scale = s)) } },
            onRStickScaleChange = { s -> updateControls(recordUndo = false) { it.copy(rightStickPos = it.rightStickPos.copy(scale = s)) } },
            onDismiss = { elementsPanelExpanded = false },
        )
    }

    if (showExitConfirm) {
        LayoutEditorUnsavedDialog(
            onSaveAndExit = { showExitConfirm = false; saveAllAndExit() },
            onDiscardAndExit = { showExitConfirm = false; onDone() },
            onCancel = { showExitConfirm = false },
        )
    }
}
