package com.stormn64.emulator.ui.emulator.overlay

import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Icon
import androidx.compose.material.Slider
import androidx.compose.material.SliderDefaults
import androidx.compose.material.Surface
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VisibilityOff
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormn64.emulator.R
import com.stormn64.emulator.data.GbcaPrefs
import com.stormn64.emulator.model.ConsoleSystem
import com.stormn64.emulator.model.CustomControlPos
import com.stormn64.emulator.model.OrientationControlsLayout
import com.stormn64.emulator.model.OverlayLayoutPreset
import com.stormn64.emulator.model.RightStickMapping
import com.stormn64.emulator.model.ScreenRectConfig
import com.stormn64.emulator.ui.common.StormBackButtonBottomPadding
import com.stormn64.emulator.ui.common.StormBottomBackBar
import com.stormn64.emulator.ui.common.StormDsDialogScaffold
import com.stormn64.emulator.ui.common.UnifiedBackButton
import com.stormn64.emulator.ui.common.WatermelonSwitch
import com.stormn64.emulator.ui.common.stormBottomSystemBarPadding
import com.stormn64.emulator.ui.common.stormHorizontalSafePadding
import com.stormn64.emulator.ui.common.stormTopSystemBarPadding
import com.stormn64.emulator.ui.emulator.skin.ConsoleSkinOverlayView
import com.stormn64.emulator.ui.emulator.skin.GbcaSkinId
import com.stormn64.emulator.ui.emulator.skin.computeGameViewportRect
import com.stormn64.emulator.ui.theme.AppOrientationManager
import com.stormn64.emulator.ui.theme.AppThemeManager
import com.stormn64.emulator.ui.theme.SpaceGrotesk
import com.stormn64.emulator.ui.theme.StormWatermelonTheme
import com.stormn64.emulator.ui.theme.WatermelonMono
import com.stormn64.emulator.ui.theme.watermelon
import kotlin.math.roundToInt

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
                LayoutEditorScreen(
                    initialSystem = initialSystem,
                    onDone = { finish() },
                )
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
        if (hasFocus) AppThemeManager.applyImmersiveFullscreen(this)
    }
}

private const val GRID_SNAP_STEP = 0.025f

private fun snapFraction(v: Float, enabled: Boolean, min: Float, max: Float): Float {
    val snapped = if (enabled) (v / GRID_SNAP_STEP).roundToInt() * GRID_SNAP_STEP else v
    return snapped.coerceIn(min, max)
}

private enum class EditorElement {
    DPAD,
    ANALOG_STICK,
    C_BUTTONS,
    RIGHT_STICK,
    AB_CLUSTER,
    BTN_A,
    BTN_B,
    TURBO_A,
    TURBO_B,
    SELECT,
    START,
    SHOULDER_L,
    SHOULDER_R,
    REWIND,
    FAST_FORWARD,
    QUICK_SAVE,
    QUICK_LOAD,
    SCREENSHOT,
    MENU,
}

@Composable
private fun LayoutEditorScreen(
    initialSystem: ConsoleSystem,
    onDone: () -> Unit,
) {
    val colors = watermelon
    var activeSystem by remember { mutableStateOf(initialSystem) }
    val initialSnapshots = remember {
        ConsoleSystem.entries.associateWith { GbcaPrefs.getOverlayProfile(it) }
    }
    var draftProfiles by remember { mutableStateOf(initialSnapshots) }
    val undoStack = remember { mutableStateListOf<Pair<ConsoleSystem, com.stormn64.emulator.model.SystemOverlayProfile>>() }
    var panelExpanded by remember { mutableStateOf(false) }
    var elementsPanelExpanded by remember { mutableStateOf(false) }
    var selectedElement by remember { mutableStateOf<EditorElement?>(null) }
    var snapToGrid by remember { mutableStateOf(false) }
    var liveTestMode by remember { mutableStateOf(false) }
    var livePressedLabel by remember { mutableStateOf<String?>(null) }
    var showExitConfirm by remember { mutableStateOf(false) }

    val profile = draftProfiles[activeSystem] ?: GbcaPrefs.getOverlayProfile(activeSystem)
    val hasUnsavedChanges = remember(draftProfiles, initialSnapshots) {
        ConsoleSystem.entries.any { draftProfiles[it] != initialSnapshots[it] }
    }

    fun pushUndoSnapshot() {
        if (undoStack.size >= 40) undoStack.removeAt(0)
        undoStack.add(activeSystem to profile)
    }

    fun setDraftProfile(next: com.stormn64.emulator.model.SystemOverlayProfile, recordUndo: Boolean = true) {
        if (next == profile) return
        if (recordUndo) pushUndoSnapshot()
        draftProfiles = draftProfiles + (activeSystem to next)
    }

    fun saveAllAndExit() {
        ConsoleSystem.entries.forEach { sys ->
            val draft = draftProfiles[sys]
            if (draft != null && draft != initialSnapshots[sys]) {
                GbcaPrefs.saveOverlayProfile(sys, draft)
            }
        }
        onDone()
    }

    fun requestExit() {
        if (hasUnsavedChanges) {
            showExitConfirm = true
        } else {
            onDone()
        }
    }

    BackHandler(onBack = ::requestExit)

    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE ||
        configuration.screenWidthDp > configuration.screenHeightDp
    val coreCfg = GbcaPrefs.coreConfigState.value
    val currentScreenCfg = if (isLandscape) profile.landscapeScreen else profile.portraitScreen
    val currentControls = if (isLandscape) profile.landscapeControls else profile.portraitControls

    fun updateScreenCfg(recordUndo: Boolean = true, transform: (ScreenRectConfig) -> ScreenRectConfig) {
        val nextCfg = transform(currentScreenCfg)
        val next = if (isLandscape) {
            profile.copy(landscapeScreen = nextCfg)
        } else {
            profile.copy(portraitScreen = nextCfg)
        }
        setDraftProfile(next, recordUndo = recordUndo)
    }

    fun updateControls(recordUndo: Boolean = true, transform: (OrientationControlsLayout) -> OrientationControlsLayout) {
        val nextCtrl = transform(currentControls)
        val next = if (isLandscape) {
            profile.copy(layoutPreset = OverlayLayoutPreset.CUSTOM.key, landscapeControls = nextCtrl)
        } else {
            profile.copy(layoutPreset = OverlayLayoutPreset.CUSTOM.key, portraitControls = nextCtrl)
        }
        setDraftProfile(next, recordUndo = recordUndo)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF05070E)),
    ) {
        // Docked Top Toolbar (strictly outside canvas: zero overlap with controls or screen preview)
        Surface(
            color = colors.surface.copy(alpha = 0.98f),
            elevation = 0.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .stormTopSystemBarPadding()
                    .stormHorizontalSafePadding()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                if (isLandscape) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        UnifiedBackButton(onClick = ::requestExit)
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(rememberScrollState()),
                        ) {
                            ConsoleSystem.entries.forEach { sys ->
                                val sel = sys == activeSystem
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (sel) colors.green else colors.surface2)
                                        .clickable { activeSystem = sys }
                                        .padding(horizontal = 8.dp, vertical = 5.dp),
                                ) {
                                    Text(sys.label, color = if (sel) Color(0xFF05060A) else colors.text, fontWeight = FontWeight.Bold, fontSize = 11.sp, maxLines = 1)
                                }
                            }
                            Spacer(Modifier.width(4.dp))
                            LayoutEditorActionChips(
                                panelExpanded = panelExpanded,
                                onTogglePanel = { panelExpanded = !panelExpanded },
                                elementsExpanded = elementsPanelExpanded,
                                onToggleElements = { elementsPanelExpanded = !elementsPanelExpanded },
                                canUndo = undoStack.isNotEmpty(),
                                onUndo = {
                                    val last = undoStack.removeAt(undoStack.lastIndex)
                                    activeSystem = last.first
                                    draftProfiles = draftProfiles + (last.first to last.second)
                                },
                                snapToGrid = snapToGrid,
                                onToggleSnap = { snapToGrid = !snapToGrid },
                                liveTestMode = liveTestMode,
                                onToggleLiveTest = {
                                    liveTestMode = !liveTestMode
                                    livePressedLabel = null
                                },
                                onReset = {
                                    val def = GbcaPrefs.defaultOverlayFor(activeSystem)
                                    setDraftProfile(def, recordUndo = true)
                                },
                                onDone = { saveAllAndExit() },
                            )
                        }
                    }
                } else {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                    ) {
                        ConsoleSystem.entries.forEach { sys ->
                            val sel = sys == activeSystem
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (sel) colors.green else colors.surface2)
                                    .clickable { activeSystem = sys }
                                    .padding(horizontal = 8.dp, vertical = 5.dp),
                            ) {
                                Text(sys.label, color = if (sel) Color(0xFF05060A) else colors.text, fontWeight = FontWeight.Bold, fontSize = 11.sp, maxLines = 1)
                            }
                        }
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                    ) {
                        LayoutEditorActionChips(
                            panelExpanded = panelExpanded,
                            onTogglePanel = { panelExpanded = !panelExpanded },
                            elementsExpanded = elementsPanelExpanded,
                            onToggleElements = { elementsPanelExpanded = !elementsPanelExpanded },
                            canUndo = undoStack.isNotEmpty(),
                            onUndo = {
                                val last = undoStack.removeAt(undoStack.lastIndex)
                                activeSystem = last.first
                                draftProfiles = draftProfiles + (last.first to last.second)
                            },
                            snapToGrid = snapToGrid,
                            onToggleSnap = { snapToGrid = !snapToGrid },
                            liveTestMode = liveTestMode,
                            onToggleLiveTest = {
                                liveTestMode = !liveTestMode
                                livePressedLabel = null
                            },
                            onReset = {
                                val def = GbcaPrefs.defaultOverlayFor(activeSystem)
                                setDraftProfile(def, recordUndo = true)
                            },
                            onDone = { saveAllAndExit() },
                        )
                    }
                }
            }
        }
        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(colors.line))

        if (liveTestMode) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surface.copy(alpha = 0.90f))
                    .padding(horizontal = 12.dp, vertical = 5.dp),
                contentAlignment = Alignment.Center,
            ) {
                val text = if (livePressedLabel != null) {
                    stringResource(R.string.layout_live_test_pressed_fmt, livePressedLabel!!)
                } else {
                    stringResource(R.string.layout_live_test_hint)
                }
                Text(text, color = colors.green, fontFamily = WatermelonMono, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(colors.green.copy(alpha = 0.35f)))
        } else if (selectedElement != null) {
            val selEl = selectedElement!!
            val selPos: CustomControlPos? = when (selEl) {
                EditorElement.DPAD -> currentControls.dpadPos
                EditorElement.ANALOG_STICK -> currentControls.analogPos
                EditorElement.C_BUTTONS -> currentControls.cButtonsPos
                EditorElement.RIGHT_STICK -> currentControls.rightStickPos
                EditorElement.AB_CLUSTER -> currentControls.abPos
                EditorElement.BTN_A -> currentControls.btnAPos
                EditorElement.BTN_B -> currentControls.btnBPos
                EditorElement.TURBO_A -> currentControls.turboAPos
                EditorElement.TURBO_B -> currentControls.turboBPos
                EditorElement.SELECT -> currentControls.selectPos
                EditorElement.START -> currentControls.startPos
                EditorElement.SHOULDER_L -> currentControls.lPos
                EditorElement.SHOULDER_R -> currentControls.rPos
                EditorElement.REWIND -> currentControls.rewindBtnPos
                EditorElement.FAST_FORWARD -> currentControls.fastForwardBtnPos
                EditorElement.QUICK_SAVE -> currentControls.quickSaveBtnPos
                EditorElement.QUICK_LOAD -> currentControls.quickLoadBtnPos
                EditorElement.SCREENSHOT -> currentControls.screenshotBtnPos
                EditorElement.MENU -> currentControls.menuBtnPos
            }
            val selLabel = when (selEl) {
                EditorElement.DPAD -> stringResource(R.string.layout_dpad)
                EditorElement.ANALOG_STICK -> stringResource(R.string.layout_stick)
                EditorElement.C_BUTTONS -> "C▲▼◄►"
                EditorElement.RIGHT_STICK -> stringResource(R.string.layout_rstick)
                EditorElement.AB_CLUSTER -> "B / A"
                EditorElement.BTN_A -> "A"
                EditorElement.BTN_B -> "B"
                EditorElement.TURBO_A -> "TA"
                EditorElement.TURBO_B -> "TB"
                EditorElement.SELECT -> "SELECT"
                EditorElement.START -> "START"
                EditorElement.SHOULDER_L -> "ACT 1"
                EditorElement.SHOULDER_R -> "ACT 2"
                EditorElement.REWIND -> stringResource(R.string.qbtn_rewind)
                EditorElement.FAST_FORWARD -> stringResource(R.string.qbtn_ff)
                EditorElement.QUICK_SAVE -> stringResource(R.string.qbtn_qsave)
                EditorElement.QUICK_LOAD -> stringResource(R.string.qbtn_qload)
                EditorElement.SCREENSHOT -> stringResource(R.string.qbtn_screenshot)
                EditorElement.MENU -> stringResource(R.string.qbtn_menu)
            }
            if (selPos != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.surface.copy(alpha = 0.94f))
                        .stormHorizontalSafePadding()
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        selLabel,
                        color = colors.green,
                        fontFamily = WatermelonMono,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        maxLines = 1,
                    )
                    Text(
                        stringResource(R.string.layout_size_fmt, (selPos.scale * 100f).roundToInt()),
                        color = colors.text,
                        fontFamily = WatermelonMono,
                        fontSize = 10.5.sp,
                        maxLines = 1,
                    )
                    Slider(
                        value = selPos.scale.coerceIn(0.60f, 1.60f),
                        onValueChange = { nextScale ->
                            val clamped = nextScale.coerceIn(0.60f, 1.60f)
                            updateControls(recordUndo = false) { ctrl ->
                                when (selEl) {
                                    EditorElement.DPAD -> ctrl.copy(dpadPos = ctrl.dpadPos.copy(scale = clamped))
                                    EditorElement.ANALOG_STICK -> ctrl.copy(analogPos = ctrl.analogPos.copy(scale = clamped))
                                    EditorElement.C_BUTTONS -> ctrl.copy(cButtonsPos = ctrl.cButtonsPos.copy(scale = clamped))
                                    EditorElement.RIGHT_STICK -> ctrl.copy(rightStickPos = ctrl.rightStickPos.copy(scale = clamped))
                                    EditorElement.AB_CLUSTER -> ctrl.copy(abPos = ctrl.abPos.copy(scale = clamped))
                                    EditorElement.BTN_A -> ctrl.copy(btnAPos = ctrl.btnAPos.copy(scale = clamped))
                                    EditorElement.BTN_B -> ctrl.copy(btnBPos = ctrl.btnBPos.copy(scale = clamped))
                                    EditorElement.TURBO_A -> ctrl.copy(turboAPos = ctrl.turboAPos.copy(scale = clamped))
                                    EditorElement.TURBO_B -> ctrl.copy(turboBPos = ctrl.turboBPos.copy(scale = clamped))
                                    EditorElement.SELECT -> ctrl.copy(selectPos = ctrl.selectPos.copy(scale = clamped))
                                    EditorElement.START -> ctrl.copy(startPos = ctrl.startPos.copy(scale = clamped))
                                    EditorElement.SHOULDER_L -> ctrl.copy(lPos = ctrl.lPos.copy(scale = clamped))
                                    EditorElement.SHOULDER_R -> ctrl.copy(rPos = ctrl.rPos.copy(scale = clamped))
                                    EditorElement.REWIND -> ctrl.copy(rewindBtnPos = ctrl.rewindBtnPos.copy(scale = clamped))
                                    EditorElement.FAST_FORWARD -> ctrl.copy(fastForwardBtnPos = ctrl.fastForwardBtnPos.copy(scale = clamped))
                                    EditorElement.QUICK_SAVE -> ctrl.copy(quickSaveBtnPos = ctrl.quickSaveBtnPos.copy(scale = clamped))
                                    EditorElement.QUICK_LOAD -> ctrl.copy(quickLoadBtnPos = ctrl.quickLoadBtnPos.copy(scale = clamped))
                                    EditorElement.SCREENSHOT -> ctrl.copy(screenshotBtnPos = ctrl.screenshotBtnPos.copy(scale = clamped))
                                    EditorElement.MENU -> ctrl.copy(menuBtnPos = ctrl.menuBtnPos.copy(scale = clamped))
                                }
                            }
                        },
                        valueRange = 0.60f..1.60f,
                        colors = SliderDefaults.colors(thumbColor = colors.green, activeTrackColor = colors.green),
                        modifier = Modifier.weight(1f).height(30.dp),
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .background(colors.red.copy(alpha = 0.18f))
                            .border(1.dp, colors.red.copy(alpha = 0.55f), RoundedCornerShape(7.dp))
                            .clickable {
                                val next = when (selEl) {
                                    EditorElement.DPAD -> profile.copy(showDpad = false)
                                    EditorElement.ANALOG_STICK -> profile.copy(showLeftAnalog = false)
                                    EditorElement.C_BUTTONS -> profile.copy(showCButtons = false)
                                    EditorElement.RIGHT_STICK -> profile.copy(showRightStick = false)
                                    EditorElement.AB_CLUSTER, EditorElement.BTN_A, EditorElement.BTN_B -> profile.copy(showABButtons = false)
                                    EditorElement.TURBO_A, EditorElement.TURBO_B -> profile.copy(showTurboButtons = false)
                                    EditorElement.SELECT, EditorElement.START -> profile.copy(showStartSelect = false)
                                    EditorElement.SHOULDER_L, EditorElement.SHOULDER_R -> profile.copy(showShoulders = false)
                                    EditorElement.REWIND -> profile.copy(showRewindBtn = false)
                                    EditorElement.FAST_FORWARD -> profile.copy(showFastForwardBtn = false)
                                    EditorElement.QUICK_SAVE -> profile.copy(showQuickSaveBtn = false)
                                    EditorElement.QUICK_LOAD -> profile.copy(showQuickLoadBtn = false)
                                    EditorElement.SCREENSHOT -> profile.copy(showScreenshotBtn = false)
                                    EditorElement.MENU -> profile.copy(showMenuBtn = false, showQuickStrip = if (!profile.showQuickStrip) false else profile.showQuickStrip)
                                }
                                setDraftProfile(next)
                                selectedElement = null
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.VisibilityOff, contentDescription = null, tint = colors.red, modifier = Modifier.size(13.dp))
                            Spacer(Modifier.width(3.dp))
                            Text(stringResource(R.string.layout_hide), color = colors.red, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .background(colors.surface2)
                            .clickable { selectedElement = null }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Text(stringResource(R.string.layout_done), color = colors.text, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(colors.green.copy(alpha = 0.35f)))
            }
        }

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clipToBounds(),
        ) {
            val w = constraints.maxWidth.toFloat().coerceAtLeast(1f)
            val h = constraints.maxHeight.toFloat().coerceAtLeast(1f)
            val density = LocalDensity.current

            val nativeW = 256
            val nativeH = 240
            val activeSkin = if (coreCfg.consoleSkinEnabled) {
                GbcaSkinId.fromKey(GbcaPrefs.getSkinKey(activeSystem), activeSystem)
            } else {
                GbcaSkinId.NONE
            }
            val viewportRect = computeGameViewportRect(
                containerW = w.roundToInt(),
                containerH = h.roundToInt(),
                skinId = activeSkin,
                aspectMode = currentScreenCfg.aspectMode,
                nativeW = nativeW,
                nativeH = nativeH,
                customScreen = currentScreenCfg,
            )

            val hideSkinNow = currentScreenCfg.hideSkinInFullscreen && (
                currentScreenCfg.screenPreset == 1 ||
                    currentScreenCfg.screenPreset == 2 ||
                    (currentScreenCfg.useCustom && currentScreenCfg.widthFraction >= 0.96f && currentScreenCfg.heightFraction >= 0.88f)
                )
            if (!hideSkinNow && activeSkin != GbcaSkinId.NONE) {
                ConsoleSkinOverlayView(
                    skinId = activeSkin,
                    screenRect = viewportRect,
                    dimmingPercent = GbcaPrefs.getSkinDimming(activeSystem),
                    modifier = Modifier.fillMaxSize(),
                )
            } else if (!hideSkinNow &&
                com.stormn64.emulator.ui.emulator.skin.SystemBezelStyle.fromKey(profile.bezelStyle) !=
                com.stormn64.emulator.ui.emulator.skin.SystemBezelStyle.NONE
            ) {
                com.stormn64.emulator.ui.emulator.skin.ConsoleBezelOverlayView(
                    system = activeSystem,
                    profile = profile,
                    screenRect = viewportRect,
                    modifier = Modifier.fillMaxSize(),
                )
            }

        // Alignment center snap guides + optional snap grid overlay
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (snapToGrid) {
                val gridStep = 0.05f
                var gx = gridStep
                while (gx < 1f) {
                    drawLine(
                        color = colors.green.copy(alpha = 0.14f),
                        start = Offset(size.width * gx, 0f),
                        end = Offset(size.width * gx, size.height),
                        strokeWidth = 1f,
                    )
                    gx += gridStep
                }
                var gy = gridStep
                while (gy < 1f) {
                    drawLine(
                        color = colors.green.copy(alpha = 0.14f),
                        start = Offset(0f, size.height * gy),
                        end = Offset(size.width, size.height * gy),
                        strokeWidth = 1f,
                    )
                    gy += gridStep
                }
            }
            val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
            drawLine(
                color = colors.green.copy(alpha = 0.24f),
                start = Offset(size.width / 2f, 0f),
                end = Offset(size.width / 2f, size.height),
                strokeWidth = 1.5f,
                pathEffect = dash,
            )
            drawLine(
                color = colors.green.copy(alpha = 0.24f),
                start = Offset(0f, size.height / 2f),
                end = Offset(size.width, size.height / 2f),
                strokeWidth = 1.5f,
                pathEffect = dash,
            )
        }

        // INTERACTIVE DRAGGABLE & RESIZABLE GAME SCREEN FRAME
        val vpWidthDp = with(density) { viewportRect.width.toDp() }
        val vpHeightDp = with(density) { viewportRect.height.toDp() }
        val latestW by rememberUpdatedState(w)
        val latestH by rememberUpdatedState(h)
        val latestViewportRect by rememberUpdatedState(viewportRect)
        val latestScreenCfg by rememberUpdatedState(currentScreenCfg)
        val latestSnapToGrid by rememberUpdatedState(snapToGrid)
        val latestLiveTest by rememberUpdatedState(liveTestMode)
        val latestPushUndo by rememberUpdatedState(::pushUndoSnapshot)
        val latestUpdateScreenCfg by rememberUpdatedState(::updateScreenCfg)
        Box(
            modifier = Modifier
                .offset { IntOffset(viewportRect.left.roundToInt(), viewportRect.top.roundToInt()) }
                .size(width = vpWidthDp, height = vpHeightDp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xBB0F172A))
                .border(2.dp, colors.green, RoundedCornerShape(8.dp))
                .pointerInput(activeSystem, isLandscape, liveTestMode) {
                    if (latestLiveTest) return@pointerInput
                    detectDragGestures(
                        onDragStart = { latestPushUndo() },
                    ) { change, dragAmount ->
                        change.consume()
                        val cw = latestW
                        val ch = latestH
                        val vr = latestViewportRect
                        val curCx = (vr.left + vr.width / 2f) / cw
                        val curCy = (vr.top + vr.height / 2f) / ch
                        val curWf = vr.width / cw
                        val curHf = vr.height / ch
                        var nx = snapFraction(curCx + dragAmount.x / cw, latestSnapToGrid, 0.05f, 0.95f)
                        val ny = snapFraction(curCy + dragAmount.y / ch, latestSnapToGrid, 0.05f, 0.95f)
                        if (kotlin.math.abs(nx - 0.5f) < 0.018f) nx = 0.5f
                        latestUpdateScreenCfg(false) {
                            it.copy(
                                useCustom = true,
                                screenPreset = 4,
                                centerX = nx,
                                centerY = ny,
                                widthFraction = if (it.useCustom) it.widthFraction else curWf.coerceIn(0.20f, 1.0f),
                                heightFraction = if (it.useCustom) it.heightFraction else curHf.coerceIn(0.20f, 1.0f),
                            )
                        }
                    }
                },
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.align(Alignment.Center).padding(6.dp),
            ) {
                Icon(Icons.Filled.OpenWith, contentDescription = null, tint = colors.green, modifier = Modifier.size(20.dp))
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(
                        R.string.layout_screen_title_fmt,
                        activeSystem.label,
                        stringResource(if (isLandscape) R.string.layout_landscape else R.string.layout_portrait),
                    ),
                    color = Color.White,
                    fontFamily = SpaceGrotesk,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                )
                Text(
                    text = "${viewportRect.width.roundToInt()}x${viewportRect.height.roundToInt()} px | ${currentScreenCfg.rotationDeg}°",
                    color = colors.green,
                    fontFamily = WatermelonMono,
                    fontSize = 10.sp,
                )
                Text(
                    text = stringResource(R.string.layout_drag_hint),
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 9.5.sp,
                )
            }

            // Bottom-Right Resize Handle
            if (!liveTestMode) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(36.dp)
                        .clip(RoundedCornerShape(topStart = 10.dp))
                        .background(colors.green)
                        .pointerInput(activeSystem, isLandscape) {
                            detectDragGestures(
                                onDragStart = { latestPushUndo() },
                            ) { change, dragAmount ->
                                change.consume()
                                val cw = latestW
                                val ch = latestH
                                val vr = latestViewportRect
                                val cfgSnap = latestScreenCfg
                                val curWf = if (cfgSnap.useCustom) cfgSnap.widthFraction else (vr.width / cw)
                                val curHf = if (cfgSnap.useCustom) cfgSnap.heightFraction else (vr.height / ch)
                                val nwf = snapFraction(curWf + (dragAmount.x * 1.6f) / cw, latestSnapToGrid, 0.20f, 1.0f)
                                val nhf = snapFraction(curHf + (dragAmount.y * 1.6f) / ch, latestSnapToGrid, 0.20f, 1.0f)
                                latestUpdateScreenCfg(false) {
                                    it.copy(
                                        useCustom = true,
                                        screenPreset = 4,
                                        aspectMode = if (it.aspectMode == 1) 1 else 3,
                                        widthFraction = nwf,
                                        heightFraction = nhf,
                                    )
                                }
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text("⤡", color = Color(0xFF05060A), fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                }
            }
        }

        // Draggable & Resizable Main Virtual Controls (per-orientation!)
        if (profile.showDpad) {
            val dpadLabel = stringResource(R.string.layout_dpad)
            DraggableNode(
                label = dpadLabel,
                pos = currentControls.dpadPos,
                containerW = w,
                containerH = h,
                sizeDp = 82,
                accent = colors.green,
                snapToGrid = snapToGrid,
                liveTestMode = liveTestMode,
                isSelected = selectedElement == EditorElement.DPAD,
                isLivePressed = livePressedLabel == dpadLabel,
                onSelect = { selectedElement = EditorElement.DPAD },
                onLivePressChange = { pressed -> livePressedLabel = if (pressed) dpadLabel else if (livePressedLabel == dpadLabel) null else livePressedLabel },
                onDragStart = { selectedElement = EditorElement.DPAD; pushUndoSnapshot() },
                onMove = { next -> updateControls(false) { it.copy(dpadPos = next) } },
            )
        }

        if (profile.showLeftAnalog && profile.useAnalogStick) {
            val stickLabel = stringResource(R.string.layout_stick)
            DraggableNode(
                label = stickLabel,
                pos = currentControls.analogPos,
                containerW = w,
                containerH = h,
                sizeDp = 86,
                accent = Color(0xFF38BDF8),
                snapToGrid = snapToGrid,
                liveTestMode = liveTestMode,
                isSelected = selectedElement == EditorElement.ANALOG_STICK,
                isLivePressed = livePressedLabel == stickLabel,
                onSelect = { selectedElement = EditorElement.ANALOG_STICK },
                onLivePressChange = { pressed -> livePressedLabel = if (pressed) stickLabel else if (livePressedLabel == stickLabel) null else livePressedLabel },
                onDragStart = { selectedElement = EditorElement.ANALOG_STICK; pushUndoSnapshot() },
                onMove = { next -> updateControls(false) { it.copy(analogPos = next) } },
            )
        }

        if (profile.showCButtons && !profile.showRightStick) {
            val cLabel = "C▲▼◄►"
            DraggableNode(
                label = cLabel,
                pos = currentControls.cButtonsPos,
                containerW = w,
                containerH = h,
                sizeDp = 86,
                accent = Color(0xFFFACC15),
                snapToGrid = snapToGrid,
                liveTestMode = liveTestMode,
                isSelected = selectedElement == EditorElement.C_BUTTONS,
                isLivePressed = livePressedLabel == cLabel,
                onSelect = { selectedElement = EditorElement.C_BUTTONS },
                onLivePressChange = { pressed -> livePressedLabel = if (pressed) cLabel else if (livePressedLabel == cLabel) null else livePressedLabel },
                onDragStart = { selectedElement = EditorElement.C_BUTTONS; pushUndoSnapshot() },
                onMove = { next -> updateControls(false) { it.copy(cButtonsPos = next) } },
            )
        }

        if (profile.showRightStick) {
            val rStickLabel = stringResource(R.string.layout_rstick)
            DraggableNode(
                label = rStickLabel,
                pos = currentControls.rightStickPos,
                containerW = w,
                containerH = h,
                sizeDp = 88,
                accent = Color(0xFF00E5FF),
                snapToGrid = snapToGrid,
                liveTestMode = liveTestMode,
                isSelected = selectedElement == EditorElement.RIGHT_STICK,
                isLivePressed = livePressedLabel == rStickLabel,
                onSelect = { selectedElement = EditorElement.RIGHT_STICK },
                onLivePressChange = { pressed -> livePressedLabel = if (pressed) rStickLabel else if (livePressedLabel == rStickLabel) null else livePressedLabel },
                onDragStart = { selectedElement = EditorElement.RIGHT_STICK; pushUndoSnapshot() },
                onMove = { next -> updateControls(false) { it.copy(rightStickPos = next) } },
            )
        }

        if (profile.showABButtons) {
            if (profile.separateABButtons) {
                DraggableNode(
                    label = "A",
                    pos = currentControls.btnAPos,
                    containerW = w,
                    containerH = h,
                    sizeDp = 64,
                    accent = colors.green,
                    snapToGrid = snapToGrid,
                    liveTestMode = liveTestMode,
                    isSelected = selectedElement == EditorElement.BTN_A,
                    isLivePressed = livePressedLabel == "A",
                    onSelect = { selectedElement = EditorElement.BTN_A },
                    onLivePressChange = { pressed -> livePressedLabel = if (pressed) "A" else if (livePressedLabel == "A") null else livePressedLabel },
                    onDragStart = { selectedElement = EditorElement.BTN_A; pushUndoSnapshot() },
                    onMove = { next -> updateControls(false) { it.copy(btnAPos = next) } },
                )
                DraggableNode(
                    label = "B",
                    pos = currentControls.btnBPos,
                    containerW = w,
                    containerH = h,
                    sizeDp = 64,
                    accent = colors.red,
                    snapToGrid = snapToGrid,
                    liveTestMode = liveTestMode,
                    isSelected = selectedElement == EditorElement.BTN_B,
                    isLivePressed = livePressedLabel == "B",
                    onSelect = { selectedElement = EditorElement.BTN_B },
                    onLivePressChange = { pressed -> livePressedLabel = if (pressed) "B" else if (livePressedLabel == "B") null else livePressedLabel },
                    onDragStart = { selectedElement = EditorElement.BTN_B; pushUndoSnapshot() },
                    onMove = { next -> updateControls(false) { it.copy(btnBPos = next) } },
                )
            } else {
                DraggableNode(
                    label = "B / A",
                    pos = currentControls.abPos,
                    containerW = w,
                    containerH = h,
                    sizeDp = 98,
                    accent = colors.red,
                    snapToGrid = snapToGrid,
                    liveTestMode = liveTestMode,
                    isSelected = selectedElement == EditorElement.AB_CLUSTER,
                    isLivePressed = livePressedLabel == "B / A",
                    onSelect = { selectedElement = EditorElement.AB_CLUSTER },
                    onLivePressChange = { pressed -> livePressedLabel = if (pressed) "B / A" else if (livePressedLabel == "B / A") null else livePressedLabel },
                    onDragStart = { selectedElement = EditorElement.AB_CLUSTER; pushUndoSnapshot() },
                    onMove = { next -> updateControls(false) { it.copy(abPos = next) } },
                )
            }
        }

        if (profile.showTurboButtons) {
            DraggableNode(
                label = "TA",
                pos = currentControls.turboAPos,
                containerW = w,
                containerH = h,
                sizeDp = 48,
                accent = Color(0xFFF59E0B),
                snapToGrid = snapToGrid,
                liveTestMode = liveTestMode,
                isSelected = selectedElement == EditorElement.TURBO_A,
                isLivePressed = livePressedLabel == "TA",
                onSelect = { selectedElement = EditorElement.TURBO_A },
                onLivePressChange = { pressed -> livePressedLabel = if (pressed) "TA" else if (livePressedLabel == "TA") null else livePressedLabel },
                onDragStart = { selectedElement = EditorElement.TURBO_A; pushUndoSnapshot() },
                onMove = { next -> updateControls(false) { it.copy(turboAPos = next) } },
            )
            DraggableNode(
                label = "TB",
                pos = currentControls.turboBPos,
                containerW = w,
                containerH = h,
                sizeDp = 48,
                accent = Color(0xFFF59E0B),
                snapToGrid = snapToGrid,
                liveTestMode = liveTestMode,
                isSelected = selectedElement == EditorElement.TURBO_B,
                isLivePressed = livePressedLabel == "TB",
                onSelect = { selectedElement = EditorElement.TURBO_B },
                onLivePressChange = { pressed -> livePressedLabel = if (pressed) "TB" else if (livePressedLabel == "TB") null else livePressedLabel },
                onDragStart = { selectedElement = EditorElement.TURBO_B; pushUndoSnapshot() },
                onMove = { next -> updateControls(false) { it.copy(turboBPos = next) } },
            )
        }

        if (profile.showStartSelect) {
            DraggableNode(
                label = "Z",
                pos = currentControls.selectPos,
                containerW = w,
                containerH = h,
                sizeDp = 68,
                accent = colors.green,
                snapToGrid = snapToGrid,
                liveTestMode = liveTestMode,
                isSelected = selectedElement == EditorElement.SELECT,
                isLivePressed = livePressedLabel == "SELECT",
                onSelect = { selectedElement = EditorElement.SELECT },
                onLivePressChange = { pressed -> livePressedLabel = if (pressed) "SELECT" else if (livePressedLabel == "SELECT") null else livePressedLabel },
                onDragStart = { selectedElement = EditorElement.SELECT; pushUndoSnapshot() },
                onMove = { next -> updateControls(false) { it.copy(selectPos = next) } },
            )
            DraggableNode(
                label = if (activeSystem == ConsoleSystem.ALECK64) "1P" else "START",
                pos = currentControls.startPos,
                containerW = w,
                containerH = h,
                sizeDp = 68,
                accent = colors.green,
                snapToGrid = snapToGrid,
                liveTestMode = liveTestMode,
                isSelected = selectedElement == EditorElement.START,
                isLivePressed = livePressedLabel == "START",
                onSelect = { selectedElement = EditorElement.START },
                onLivePressChange = { pressed -> livePressedLabel = if (pressed) "START" else if (livePressedLabel == "START") null else livePressedLabel },
                onDragStart = { selectedElement = EditorElement.START; pushUndoSnapshot() },
                onMove = { next -> updateControls(false) { it.copy(startPos = next) } },
            )
        }

        val showAct = profile.showPlatformActions || profile.showShoulders
        if (showAct && true) {
            val lLbl = when (activeSystem) {
                ConsoleSystem.N64DD -> "SIDE"
                ConsoleSystem.ALECK64 -> "COIN"
                else -> "L"
            }
            DraggableNode(
                label = lLbl,
                pos = currentControls.lPos,
                containerW = w,
                containerH = h,
                sizeDp = 78,
                accent = colors.green,
                snapToGrid = snapToGrid,
                liveTestMode = liveTestMode,
                isSelected = selectedElement == EditorElement.SHOULDER_L,
                isLivePressed = livePressedLabel == lLbl,
                onSelect = { selectedElement = EditorElement.SHOULDER_L },
                onLivePressChange = { pressed -> livePressedLabel = if (pressed) lLbl else if (livePressedLabel == lLbl) null else livePressedLabel },
                onDragStart = { selectedElement = EditorElement.SHOULDER_L; pushUndoSnapshot() },
                onMove = { next -> updateControls(false) { it.copy(lPos = next) } },
            )
            if (true) {
                DraggableNode(
                    label = if (activeSystem == ConsoleSystem.N64DD) "DISK" else "R",
                    pos = currentControls.rPos,
                    containerW = w,
                    containerH = h,
                    sizeDp = 78,
                    accent = colors.green,
                    snapToGrid = snapToGrid,
                    liveTestMode = liveTestMode,
                    isSelected = selectedElement == EditorElement.SHOULDER_R,
                    isLivePressed = livePressedLabel == "DISK",
                    onSelect = { selectedElement = EditorElement.SHOULDER_R },
                    onLivePressChange = { pressed -> livePressedLabel = if (pressed) "DISK" else if (livePressedLabel == "DISK") null else livePressedLabel },
                    onDragStart = { selectedElement = EditorElement.SHOULDER_R; pushUndoSnapshot() },
                    onMove = { next -> updateControls(false) { it.copy(rPos = next) } },
                )
            }
        }

        // 5 SEPARATELY DRAGGABLE & RESIZABLE QUICK ACTION BUTTONS
        if (profile.showQuickStrip && profile.showRewindBtn) {
            val rewindLabel = stringResource(R.string.qbtn_rewind)
            DraggableIconNode(
                icon = Icons.Filled.History,
                label = rewindLabel,
                pos = currentControls.rewindBtnPos,
                containerW = w,
                containerH = h,
                accent = Color(0xFF94A3B8),
                snapToGrid = snapToGrid,
                liveTestMode = liveTestMode,
                isSelected = selectedElement == EditorElement.REWIND,
                isLivePressed = livePressedLabel == rewindLabel,
                onSelect = { selectedElement = EditorElement.REWIND },
                onLivePressChange = { pressed -> livePressedLabel = if (pressed) rewindLabel else if (livePressedLabel == rewindLabel) null else livePressedLabel },
                onDragStart = { selectedElement = EditorElement.REWIND; pushUndoSnapshot() },
                onMove = { next -> updateControls(false) { it.copy(rewindBtnPos = next) } },
            )
        }
        if (profile.showQuickStrip && profile.showFastForwardBtn) {
            val ffLabel = stringResource(R.string.qbtn_ff)
            DraggableIconNode(
                icon = Icons.Filled.FastForward,
                label = ffLabel,
                pos = currentControls.fastForwardBtnPos,
                containerW = w,
                containerH = h,
                accent = colors.green,
                snapToGrid = snapToGrid,
                liveTestMode = liveTestMode,
                isSelected = selectedElement == EditorElement.FAST_FORWARD,
                isLivePressed = livePressedLabel == ffLabel,
                onSelect = { selectedElement = EditorElement.FAST_FORWARD },
                onLivePressChange = { pressed -> livePressedLabel = if (pressed) ffLabel else if (livePressedLabel == ffLabel) null else livePressedLabel },
                onDragStart = { selectedElement = EditorElement.FAST_FORWARD; pushUndoSnapshot() },
                onMove = { next -> updateControls(false) { it.copy(fastForwardBtnPos = next) } },
            )
        }
        if (profile.showQuickStrip && profile.showQuickSaveBtn) {
            val qsaveLabel = stringResource(R.string.qbtn_qsave)
            DraggableIconNode(
                icon = Icons.Filled.Save,
                label = qsaveLabel,
                pos = currentControls.quickSaveBtnPos,
                containerW = w,
                containerH = h,
                accent = Color(0xFF38BDF8),
                snapToGrid = snapToGrid,
                liveTestMode = liveTestMode,
                isSelected = selectedElement == EditorElement.QUICK_SAVE,
                isLivePressed = livePressedLabel == qsaveLabel,
                onSelect = { selectedElement = EditorElement.QUICK_SAVE },
                onLivePressChange = { pressed -> livePressedLabel = if (pressed) qsaveLabel else if (livePressedLabel == qsaveLabel) null else livePressedLabel },
                onDragStart = { selectedElement = EditorElement.QUICK_SAVE; pushUndoSnapshot() },
                onMove = { next -> updateControls(false) { it.copy(quickSaveBtnPos = next) } },
            )
        }
        if (profile.showQuickStrip && profile.showQuickLoadBtn) {
            val qloadLabel = stringResource(R.string.qbtn_qload)
            DraggableIconNode(
                icon = Icons.Filled.Upload,
                label = qloadLabel,
                pos = currentControls.quickLoadBtnPos,
                containerW = w,
                containerH = h,
                accent = Color(0xFFA855F7),
                snapToGrid = snapToGrid,
                liveTestMode = liveTestMode,
                isSelected = selectedElement == EditorElement.QUICK_LOAD,
                isLivePressed = livePressedLabel == qloadLabel,
                onSelect = { selectedElement = EditorElement.QUICK_LOAD },
                onLivePressChange = { pressed -> livePressedLabel = if (pressed) qloadLabel else if (livePressedLabel == qloadLabel) null else livePressedLabel },
                onDragStart = { selectedElement = EditorElement.QUICK_LOAD; pushUndoSnapshot() },
                onMove = { next -> updateControls(false) { it.copy(quickLoadBtnPos = next) } },
            )
        }
        if (profile.showQuickStrip && profile.showScreenshotBtn) {
            val shotLabel = stringResource(R.string.qbtn_screenshot)
            DraggableIconNode(
                icon = Icons.Filled.CameraAlt,
                label = shotLabel,
                pos = currentControls.screenshotBtnPos,
                containerW = w,
                containerH = h,
                accent = Color(0xFF00E5FF),
                snapToGrid = snapToGrid,
                liveTestMode = liveTestMode,
                isSelected = selectedElement == EditorElement.SCREENSHOT,
                isLivePressed = livePressedLabel == shotLabel,
                onSelect = { selectedElement = EditorElement.SCREENSHOT },
                onLivePressChange = { pressed -> livePressedLabel = if (pressed) shotLabel else if (livePressedLabel == shotLabel) null else livePressedLabel },
                onDragStart = { selectedElement = EditorElement.SCREENSHOT; pushUndoSnapshot() },
                onMove = { next -> updateControls(false) { it.copy(screenshotBtnPos = next) } },
            )
        }
        if (profile.showMenuBtn || !profile.showQuickStrip) {
            val menuLabel = stringResource(R.string.qbtn_menu)
            DraggableIconNode(
                icon = Icons.Filled.Menu,
                label = menuLabel,
                pos = currentControls.menuBtnPos,
                containerW = w,
                containerH = h,
                accent = Color.White,
                snapToGrid = snapToGrid,
                liveTestMode = liveTestMode,
                isSelected = selectedElement == EditorElement.MENU,
                isLivePressed = livePressedLabel == menuLabel,
                onSelect = { selectedElement = EditorElement.MENU },
                onLivePressChange = { pressed -> livePressedLabel = if (pressed) menuLabel else if (livePressedLabel == menuLabel) null else livePressedLabel },
                onDragStart = { selectedElement = EditorElement.MENU; pushUndoSnapshot() },
                onMove = { next -> updateControls(false) { it.copy(menuBtnPos = next) } },
            )
        }

        } // End canvas BoxWithConstraints

        if (!isLandscape) {
            StormBottomBackBar(onBack = ::requestExit)
        }
    } // End outer Column

    if (panelExpanded) {
        var editLandscapeScreen by remember(panelExpanded, isLandscape) { mutableStateOf(isLandscape) }
        val editedScreenCfg = if (editLandscapeScreen) profile.landscapeScreen else profile.portraitScreen
        fun updateEditedScreen(transform: (ScreenRectConfig) -> ScreenRectConfig) {
            val nextCfg = transform(editedScreenCfg)
            val next = if (editLandscapeScreen) {
                profile.copy(landscapeScreen = nextCfg)
            } else {
                profile.copy(portraitScreen = nextCfg)
            }
            setDraftProfile(next)
        }
        val presets = listOf(
            2 to R.string.screen_preset_fullscreen,
            1 to R.string.screen_preset_max_fit,
            0 to R.string.screen_preset_skin,
            3 to R.string.screen_preset_integer,
        )
        val aspectModes = listOf(
            0 to R.string.vid_aspect_orig,
            1 to R.string.vid_aspect_int,
            2 to R.string.vid_aspect_full,
            3 to R.string.layout_aspect_free,
        )
        val snapChoices = listOf(
            "top" to R.string.screen_snap_top,
            "mid" to R.string.screen_snap_middle,
            "bot" to R.string.screen_snap_bottom,
            "cx" to R.string.layout_center_x,
        )
        StormDsDialogScaffold(
            onDismiss = { panelExpanded = false },
            title = stringResource(R.string.layout_screen_btn),
            icon = Icons.Filled.Fullscreen,
            maxWidth = 520.dp,
            maxHeightFraction = 0.85f,
            fillHeight = false,
            showBottomBackButton = true,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Portrait / Landscape target screen tabs
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf(false to R.string.layout_portrait, true to R.string.layout_landscape).forEach { (isLandTab, lblRes) ->
                        val sel = editLandscapeScreen == isLandTab
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(9.dp))
                                .background(if (sel) colors.green else colors.surface2)
                                .border(1.dp, if (sel) colors.green else colors.line, RoundedCornerShape(9.dp))
                                .clickable { editLandscapeScreen = isLandTab }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                stringResource(lblRes),
                                color = if (sel) Color(0xFF05060A) else colors.text,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        stringResource(
                            R.string.layout_geometry_fmt,
                            activeSystem.label,
                            stringResource(if (editLandscapeScreen) R.string.layout_landscape else R.string.layout_portrait),
                        ),
                        color = colors.text,
                        fontFamily = SpaceGrotesk,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.surface2)
                            .border(1.dp, colors.line, RoundedCornerShape(8.dp))
                            .clickable { updateEditedScreen { it.copy(rotationDeg = (it.rotationDeg + 90) % 360) } }
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.AutoMirrored.Filled.RotateRight, contentDescription = null, tint = colors.green, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("${editedScreenCfg.rotationDeg}°", color = colors.text, fontFamily = WatermelonMono, fontSize = 11.sp)
                        }
                    }
                }

                // 3D Shell Toggle (OFF by default)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.ctrl_skin_enabled), color = colors.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Text(stringResource(R.string.ctrl_skin_enabled_sub), color = colors.text2, fontSize = 10.sp)
                    }
                    WatermelonSwitch(
                        checked = coreCfg.consoleSkinEnabled,
                        onCheckedChange = { c -> GbcaPrefs.setConsoleSkinEnabled(c) },
                    )
                }

                // 1-Tap Screen Mode Presets (2x2 grid - zero truncation/overlap)
                presets.chunked(2).forEach { rowItems ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        rowItems.forEach { (pid, labelRes) ->
                            val sel = !editedScreenCfg.useCustom && editedScreenCfg.screenPreset == pid
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(if (sel) colors.green else colors.surface2)
                                    .border(1.dp, if (sel) colors.green else colors.line, RoundedCornerShape(9.dp))
                                    .clickable {
                                        updateEditedScreen {
                                            it.copy(
                                                useCustom = false,
                                                screenPreset = pid,
                                                aspectMode = if (pid == 2) 2 else if (pid == 3) 1 else 0,
                                                widthFraction = if (pid == 2 || pid == 1) 1.0f else it.widthFraction,
                                                heightFraction = if (pid == 2 || pid == 1) 1.0f else it.heightFraction,
                                                centerX = 0.50f,
                                                centerY = if (pid == 2 || pid == 1 || editLandscapeScreen) 0.50f else 0.32f,
                                            )
                                        }
                                    }
                                    .padding(vertical = 7.dp, horizontal = 8.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (pid == 2) {
                                        Icon(Icons.Filled.Fullscreen, contentDescription = null, tint = if (sel) Color(0xFF05060A) else colors.green, modifier = Modifier.size(13.dp))
                                        Spacer(Modifier.width(4.dp))
                                    }
                                    Text(
                                        stringResource(labelRes),
                                        color = if (sel) Color(0xFF05060A) else colors.text,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }

                // Aspect Mode (2x2 grid)
                aspectModes.chunked(2).forEach { rowItems ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        rowItems.forEach { (m, labelRes) ->
                            val sel = editedScreenCfg.aspectMode == m
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(if (sel) colors.green else colors.surface2)
                                    .border(1.dp, if (sel) colors.green else colors.line, RoundedCornerShape(9.dp))
                                    .clickable { updateEditedScreen { it.copy(useCustom = true, screenPreset = 4, aspectMode = m) } }
                                    .padding(vertical = 7.dp, horizontal = 8.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    stringResource(labelRes),
                                    color = if (sel) Color(0xFF05060A) else colors.text,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }

                // Position Snaps (2x2 grid)
                snapChoices.chunked(2).forEach { rowItems ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        rowItems.forEach { (key, lblRes) ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(colors.surface2)
                                    .border(1.dp, colors.line, RoundedCornerShape(9.dp))
                                    .clickable {
                                        when (key) {
                                            "top" -> updateEditedScreen { it.copy(useCustom = true, screenPreset = 4, centerY = 0.24f) }
                                            "mid" -> updateEditedScreen { it.copy(useCustom = true, screenPreset = 4, centerY = 0.50f) }
                                            "bot" -> updateEditedScreen { it.copy(useCustom = true, screenPreset = 4, centerY = 0.74f) }
                                            else -> updateEditedScreen { it.copy(useCustom = true, screenPreset = 4, centerX = 0.50f) }
                                        }
                                    }
                                    .padding(vertical = 7.dp, horizontal = 8.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (key == "cx") {
                                        Icon(Icons.Filled.CenterFocusStrong, contentDescription = null, tint = colors.green, modifier = Modifier.size(13.dp))
                                        Spacer(Modifier.width(4.dp))
                                    }
                                    Text(
                                        stringResource(lblRes),
                                        color = colors.text,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }

                ScreenSliderRow(stringResource(R.string.layout_width), "${(editedScreenCfg.widthFraction * 100).roundToInt()}%", editedScreenCfg.widthFraction, 0.20f..1.0f) { v ->
                    updateEditedScreen { it.copy(useCustom = true, screenPreset = 4, aspectMode = if (it.aspectMode == 0 || it.aspectMode == 1) 3 else it.aspectMode, widthFraction = v) }
                }
                ScreenSliderRow(stringResource(R.string.layout_height), "${(editedScreenCfg.heightFraction * 100).roundToInt()}%", editedScreenCfg.heightFraction, 0.20f..1.0f) { v ->
                    updateEditedScreen { it.copy(useCustom = true, screenPreset = 4, aspectMode = if (it.aspectMode == 0 || it.aspectMode == 1) 3 else it.aspectMode, heightFraction = v) }
                }
                ScreenSliderRow(stringResource(R.string.layout_pos_x), "${(editedScreenCfg.centerX * 100).roundToInt()}%", editedScreenCfg.centerX, 0.05f..0.95f) { v ->
                    updateEditedScreen { it.copy(useCustom = true, screenPreset = 4, centerX = v) }
                }
                ScreenSliderRow(stringResource(R.string.layout_pos_y), "${(editedScreenCfg.centerY * 100).roundToInt()}%", editedScreenCfg.centerY, 0.05f..0.95f) { v ->
                    updateEditedScreen { it.copy(useCustom = true, screenPreset = 4, centerY = v) }
                }

                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(stringResource(R.string.screen_hide_skin_fs), color = colors.text, fontSize = 12.sp, modifier = Modifier.weight(1f))
                    WatermelonSwitch(
                        checked = editedScreenCfg.hideSkinInFullscreen,
                        onCheckedChange = { c -> updateEditedScreen { it.copy(hideSkinInFullscreen = c) } },
                    )
                }
            }
        }
    }

    if (elementsPanelExpanded) {
        StormDsDialogScaffold(
            onDismiss = { elementsPanelExpanded = false },
            title = stringResource(R.string.layout_elements_title),
            icon = Icons.Filled.Tune,
            maxWidth = 520.dp,
            maxHeightFraction = 0.85f,
            fillHeight = false,
            showBottomBackButton = true,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(stringResource(R.string.layout_elem_dpad_stick), color = colors.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    WatermelonSwitch(checked = profile.showDpad, onCheckedChange = { c -> setDraftProfile(profile.copy(showDpad = c)) })
                }
                if (profile.showDpad) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(stringResource(R.string.overlay_use_analog_stick), color = colors.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Text(stringResource(R.string.overlay_use_analog_stick_sub), color = colors.text2, fontSize = 10.sp)
                        }
                        WatermelonSwitch(checked = profile.useAnalogStick, onCheckedChange = { c -> setDraftProfile(profile.copy(useAnalogStick = c)) })
                    }
                    ScreenSliderRow(stringResource(R.string.layout_stick) + " / " + stringResource(R.string.layout_dpad), "${(currentControls.dpadPos.scale * 100f).roundToInt()}%", currentControls.dpadPos.scale, 0.60f..1.60f) { s ->
                        updateControls(recordUndo = false) { it.copy(dpadPos = it.dpadPos.copy(scale = s)) }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.overlay_show_right_stick), color = colors.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Text(stringResource(R.string.overlay_show_right_stick_sub), color = colors.text2, fontSize = 10.sp)
                    }
                    WatermelonSwitch(checked = profile.showRightStick, onCheckedChange = { c -> setDraftProfile(profile.copy(showRightStick = c)) })
                }
                if (profile.showRightStick) {
                    Text(stringResource(R.string.overlay_right_stick_mapping), color = colors.text2, fontFamily = WatermelonMono, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                    val rMapChoices = listOf(
                        RightStickMapping.AB_LR to R.string.rstick_map_ab_lr,
                        RightStickMapping.DPAD to R.string.rstick_map_dpad,
                        RightStickMapping.TURBO_AB to R.string.rstick_map_turbo,
                        RightStickMapping.HOTKEYS to R.string.rstick_map_hotkeys,
                    )
                    rMapChoices.chunked(2).forEach { rowItems ->
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            rowItems.forEach { (mMode, lblRes) ->
                                val sel = RightStickMapping.fromKey(profile.rightStickMapping) == mMode
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (sel) colors.green else colors.surface2)
                                        .border(1.dp, if (sel) colors.green else colors.line, RoundedCornerShape(8.dp))
                                        .clickable { setDraftProfile(profile.copy(rightStickMapping = mMode.key)) }
                                        .padding(vertical = 7.dp, horizontal = 6.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        stringResource(lblRes),
                                        color = if (sel) Color(0xFF05060A) else colors.text,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                    ScreenSliderRow(stringResource(R.string.layout_rstick), "${(currentControls.rightStickPos.scale * 100f).roundToInt()}%", currentControls.rightStickPos.scale, 0.60f..1.60f) { s ->
                        updateControls(recordUndo = false) { it.copy(rightStickPos = it.rightStickPos.copy(scale = s)) }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(stringResource(R.string.layout_elem_ab), color = colors.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    WatermelonSwitch(checked = profile.showABButtons, onCheckedChange = { c -> setDraftProfile(profile.copy(showABButtons = c)) })
                }
                if (profile.showABButtons) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(stringResource(R.string.overlay_separate_ab), color = colors.text, fontSize = 12.sp, modifier = Modifier.weight(1f))
                        WatermelonSwitch(checked = profile.separateABButtons, onCheckedChange = { c -> setDraftProfile(profile.copy(separateABButtons = c)) })
                    }
                    if (!profile.separateABButtons) {
                        ScreenSliderRow(stringResource(R.string.overlay_ab_spacing), "${profile.abSpacingPercent}%", profile.abSpacingPercent.toFloat(), 100f..180f) { v ->
                            setDraftProfile(profile.copy(abSpacingPercent = v.roundToInt().coerceIn(100, 180)))
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.overlay_show_turbo), color = colors.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Text(stringResource(R.string.overlay_show_turbo_sub), color = colors.text2, fontSize = 10.sp)
                    }
                    WatermelonSwitch(checked = profile.showTurboButtons, onCheckedChange = { c -> setDraftProfile(profile.copy(showTurboButtons = c)) })
                }

                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        stringResource(R.string.layout_elem_start_select),
                        color = colors.text,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                    )
                    WatermelonSwitch(checked = profile.showStartSelect, onCheckedChange = { c -> setDraftProfile(profile.copy(showStartSelect = c)) })
                }

                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(stringResource(R.string.layout_elem_shoulders), color = colors.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    WatermelonSwitch(checked = profile.showPlatformActions, onCheckedChange = { c -> setDraftProfile(profile.copy(showPlatformActions = c, showShoulders = c)) })
                }

                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(stringResource(R.string.layout_elem_quick_master), color = colors.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    WatermelonSwitch(checked = profile.showQuickStrip, onCheckedChange = { c -> setDraftProfile(profile.copy(showQuickStrip = c)) })
                }

                Text(stringResource(R.string.quick_buttons_section), color = colors.text2, fontFamily = WatermelonMono, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    QuickToggleChip(stringResource(R.string.qbtn_rewind), profile.showRewindBtn, Modifier.weight(1f)) {
                        setDraftProfile(profile.copy(showRewindBtn = !profile.showRewindBtn))
                    }
                    QuickToggleChip(stringResource(R.string.qbtn_ff), profile.showFastForwardBtn, Modifier.weight(1f)) {
                        setDraftProfile(profile.copy(showFastForwardBtn = !profile.showFastForwardBtn))
                    }
                    QuickToggleChip(stringResource(R.string.qbtn_menu), profile.showMenuBtn, Modifier.weight(1f)) {
                        setDraftProfile(profile.copy(showMenuBtn = !profile.showMenuBtn))
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    QuickToggleChip(stringResource(R.string.qbtn_qsave), profile.showQuickSaveBtn, Modifier.weight(1f)) {
                        setDraftProfile(profile.copy(showQuickSaveBtn = !profile.showQuickSaveBtn))
                    }
                    QuickToggleChip(stringResource(R.string.qbtn_qload), profile.showQuickLoadBtn, Modifier.weight(1f)) {
                        setDraftProfile(profile.copy(showQuickLoadBtn = !profile.showQuickLoadBtn))
                    }
                    QuickToggleChip(stringResource(R.string.qbtn_screenshot), profile.showScreenshotBtn, Modifier.weight(1f)) {
                        setDraftProfile(profile.copy(showScreenshotBtn = !profile.showScreenshotBtn))
                    }
                }
            }
        }
    }

    if (showExitConfirm) {
            StormDsDialogScaffold(
                onDismiss = { showExitConfirm = false },
                title = stringResource(R.string.layout_unsaved_title),
                icon = Icons.Filled.Save,
                maxWidth = 380.dp,
                maxHeightFraction = 0.85f,
                fillHeight = false,
                showBottomBackButton = true,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = stringResource(R.string.layout_unsaved_msg),
                        color = colors.text2,
                        fontSize = 13.sp,
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(11.dp))
                                .background(colors.green)
                                .clickable {
                                    showExitConfirm = false
                                    saveAllAndExit()
                                }
                                .padding(vertical = 11.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stringResource(R.string.layout_save_exit),
                                color = Color(0xFF05060A),
                                fontFamily = SpaceGrotesk,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(colors.red.copy(alpha = 0.16f))
                                    .border(1.dp, colors.red.copy(alpha = 0.6f), RoundedCornerShape(11.dp))
                                    .clickable {
                                        showExitConfirm = false
                                        onDone()
                                    }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = stringResource(R.string.layout_discard_exit),
                                    color = colors.red,
                                    fontFamily = SpaceGrotesk,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(colors.surface2)
                                    .border(1.dp, colors.line, RoundedCornerShape(11.dp))
                                    .clickable { showExitConfirm = false }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = stringResource(R.string.cancel),
                                    color = colors.text,
                                    fontFamily = SpaceGrotesk,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            }
        } // End exit confirm if
}

@Composable
private fun LayoutEditorActionChips(
    panelExpanded: Boolean,
    onTogglePanel: () -> Unit,
    elementsExpanded: Boolean,
    onToggleElements: () -> Unit,
    canUndo: Boolean,
    onUndo: () -> Unit,
    snapToGrid: Boolean,
    onToggleSnap: () -> Unit,
    liveTestMode: Boolean,
    onToggleLiveTest: () -> Unit,
    onReset: () -> Unit,
    onDone: () -> Unit,
) {
    val colors = watermelon
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (panelExpanded) colors.greenDim else colors.surface2)
            .border(1.dp, if (panelExpanded) colors.green else Color.Transparent, RoundedCornerShape(8.dp))
            .clickable(onClick = onTogglePanel)
            .padding(horizontal = 8.dp, vertical = 5.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.layout_screen_btn), color = colors.text, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            Icon(
                if (panelExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                contentDescription = null,
                tint = colors.green,
                modifier = Modifier.size(15.dp),
            )
        }
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (elementsExpanded) colors.greenDim else colors.surface2)
            .border(1.dp, if (elementsExpanded) colors.green else Color.Transparent, RoundedCornerShape(8.dp))
            .clickable(onClick = onToggleElements)
            .padding(horizontal = 8.dp, vertical = 5.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Tune, contentDescription = null, tint = colors.green, modifier = Modifier.size(13.dp))
            Spacer(Modifier.width(3.dp))
            Text(stringResource(R.string.layout_elements_btn), color = colors.text, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
    Box(
        modifier = Modifier
            .alpha(if (canUndo) 1f else 0.42f)
            .clip(RoundedCornerShape(8.dp))
            .background(colors.surface2)
            .clickable(enabled = canUndo, onClick = onUndo)
            .padding(horizontal = 7.dp, vertical = 5.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = null, tint = colors.green, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(3.dp))
            Text(stringResource(R.string.layout_undo), color = colors.text, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (snapToGrid) colors.green else colors.surface2)
            .clickable(onClick = onToggleSnap)
            .padding(horizontal = 7.dp, vertical = 5.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.GridOn, contentDescription = null, tint = if (snapToGrid) Color(0xFF05060A) else colors.text2, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(3.dp))
            Text(stringResource(R.string.layout_snap_grid), color = if (snapToGrid) Color(0xFF05060A) else colors.text, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (liveTestMode) colors.green else colors.surface2)
            .clickable(onClick = onToggleLiveTest)
            .padding(horizontal = 7.dp, vertical = 5.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.TouchApp, contentDescription = null, tint = if (liveTestMode) Color(0xFF05060A) else colors.text2, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(3.dp))
            Text(stringResource(R.string.layout_live_test), color = if (liveTestMode) Color(0xFF05060A) else colors.text, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(colors.surface2)
            .clickable(onClick = onReset)
            .padding(horizontal = 8.dp, vertical = 5.dp),
    ) {
        Text(stringResource(R.string.reset), color = colors.text, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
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
private fun QuickToggleChip(label: String, active: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val colors = watermelon
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (active) colors.green else colors.surface2)
            .border(1.dp, if (active) colors.green else colors.line, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp, horizontal = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = if (active) Color(0xFF05060A) else colors.text,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ScreenSliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
) {
    val colors = watermelon
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                label,
                color = colors.text2,
                fontSize = 11.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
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
private fun DraggableNode(
    label: String,
    pos: CustomControlPos,
    containerW: Float,
    containerH: Float,
    sizeDp: Int,
    accent: Color,
    snapToGrid: Boolean,
    liveTestMode: Boolean,
    isSelected: Boolean,
    isLivePressed: Boolean,
    onSelect: () -> Unit,
    onLivePressChange: (Boolean) -> Unit,
    onDragStart: () -> Unit,
    onMove: (CustomControlPos) -> Unit,
) {
    val density = LocalDensity.current
    val scaledSizeDp = (sizeDp * pos.scale.coerceIn(0.60f, 1.60f)).roundToInt()
    val sizePx = with(density) { scaledSizeDp.dp.toPx() }
    val xPx = pos.xFraction * containerW
    val yPx = pos.yFraction * containerH
    val latestPos by rememberUpdatedState(pos)
    val latestW by rememberUpdatedState(containerW)
    val latestH by rememberUpdatedState(containerH)
    val latestSnap by rememberUpdatedState(snapToGrid)
    val latestOnSelect by rememberUpdatedState(onSelect)
    val latestOnDragStart by rememberUpdatedState(onDragStart)
    val latestOnMove by rememberUpdatedState(onMove)
    val latestOnLivePress by rememberUpdatedState(onLivePressChange)

    Box(
        modifier = Modifier
            .offset { IntOffset((xPx - sizePx / 2f).roundToInt(), (yPx - sizePx / 2f).roundToInt()) }
            .size(scaledSizeDp.dp)
            .clip(CircleShape)
            .background(if (isLivePressed) accent.copy(alpha = 0.65f) else if (isSelected) accent.copy(alpha = 0.42f) else accent.copy(alpha = 0.28f))
            .border(if (isLivePressed || isSelected) 3.dp else 2.dp, if (isLivePressed || isSelected) Color.White else accent, CircleShape)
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
                    ) { change, dragAmount ->
                        change.consume()
                        val cw = latestW
                        val ch = latestH
                        val cur = latestPos
                        val nx = snapFraction((cur.xFraction * cw + dragAmount.x) / cw, latestSnap, 0.03f, 0.97f)
                        val ny = snapFraction((cur.yFraction * ch + dragAmount.y) / ch, latestSnap, 0.05f, 0.95f)
                        latestOnMove(cur.copy(xFraction = nx, yFraction = ny))
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = Color.White,
            fontFamily = SpaceGrotesk,
            fontWeight = FontWeight.Bold,
            fontSize = 10.5.sp,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun DraggableIconNode(
    icon: ImageVector,
    label: String,
    pos: CustomControlPos,
    containerW: Float,
    containerH: Float,
    accent: Color,
    snapToGrid: Boolean,
    liveTestMode: Boolean,
    isSelected: Boolean,
    isLivePressed: Boolean,
    onSelect: () -> Unit,
    onLivePressChange: (Boolean) -> Unit,
    onDragStart: () -> Unit,
    onMove: (CustomControlPos) -> Unit,
) {
    val density = LocalDensity.current
    val sizeDp = (44f * pos.scale.coerceIn(0.60f, 1.60f)).roundToInt()
    val sizePx = with(density) { sizeDp.dp.toPx() }
    val xPx = pos.xFraction * containerW
    val yPx = pos.yFraction * containerH
    val latestPos by rememberUpdatedState(pos)
    val latestW by rememberUpdatedState(containerW)
    val latestH by rememberUpdatedState(containerH)
    val latestSnap by rememberUpdatedState(snapToGrid)
    val latestOnSelect by rememberUpdatedState(onSelect)
    val latestOnDragStart by rememberUpdatedState(onDragStart)
    val latestOnMove by rememberUpdatedState(onMove)
    val latestOnLivePress by rememberUpdatedState(onLivePressChange)

    Box(
        modifier = Modifier
            .offset { IntOffset((xPx - sizePx / 2f).roundToInt(), (yPx - sizePx / 2f).roundToInt()) }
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
                    ) { change, dragAmount ->
                        change.consume()
                        val cw = latestW
                        val ch = latestH
                        val cur = latestPos
                        val nx = snapFraction((cur.xFraction * cw + dragAmount.x) / cw, latestSnap, 0.03f, 0.97f)
                        val ny = snapFraction((cur.yFraction * ch + dragAmount.y) / ch, latestSnap, 0.05f, 0.95f)
                        latestOnMove(cur.copy(xFraction = nx, yFraction = ny))
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size((20f * pos.scale.coerceIn(0.60f, 1.60f)).roundToInt().dp))
    }
}
