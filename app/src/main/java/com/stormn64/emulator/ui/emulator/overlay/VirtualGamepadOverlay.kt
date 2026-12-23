package com.stormn64.emulator.ui.emulator.overlay

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.stormn64.emulator.data.N64Prefs
import com.stormn64.emulator.model.ConsoleSystem
import com.stormn64.emulator.model.OverlayLayoutPreset
import com.stormn64.emulator.model.RightStickMapping
import com.stormn64.emulator.model.SystemOverlayProfile
import com.stormn64.emulator.ui.emulator.skin.N64SkinId
import com.stormn64.emulator.ui.emulator.skin.Skin3DRepository
import com.stormn64.emulator.ui.emulator.skin.Skin3DTouchAlignmentMapper
import ru.stormgames.n64.NativeCore
import kotlin.math.roundToInt

private fun applySkin3DRegions(
    base: ResolvedControlRects,
    regions: Map<String, android.graphics.RectF>,
): ResolvedControlRects {
    if (regions.isEmpty()) return base
    fun centerOf(r: android.graphics.RectF): Offset = Offset(r.centerX(), r.centerY())
    fun radiusOf(r: android.graphics.RectF, fallback: Float): Float =
        (minOf(r.width(), r.height()) * 0.5f).coerceIn(fallback * 0.72f, fallback * 1.28f)

    var out = base
    regions["dpad"]?.let { r ->
        out = out.copy(dpadCenter = centerOf(r), dpadRadius = radiusOf(r, out.dpadRadius))
    }
    regions["stick"]?.let { r ->
        out = out.copy(analogCenter = centerOf(r), analogRadius = radiusOf(r, out.analogRadius))
    }
    regions["c_up"]?.let { r -> out = out.copy(cUpCenter = centerOf(r), cButtonRadius = radiusOf(r, out.cButtonRadius)) }
    regions["c_down"]?.let { r -> out = out.copy(cDownCenter = centerOf(r)) }
    regions["c_left"]?.let { r -> out = out.copy(cLeftCenter = centerOf(r)) }
    regions["c_right"]?.let { r -> out = out.copy(cRightCenter = centerOf(r)) }
    if (regions["c_up"] != null && regions["c_down"] != null && regions["c_left"] != null && regions["c_right"] != null) {
        val cx = (out.cLeftCenter.x + out.cRightCenter.x) * 0.5f
        val cy = (out.cUpCenter.y + out.cDownCenter.y) * 0.5f
        out = out.copy(cButtonsCenter = Offset(cx, cy))
    }
    regions["a"]?.let { r -> out = out.copy(btnACenter = centerOf(r), btnARadius = radiusOf(r, out.btnARadius)) }
    regions["b"]?.let { r -> out = out.copy(btnBCenter = centerOf(r), btnBRadius = radiusOf(r, out.btnBRadius)) }
    regions["start"]?.let { r -> out = out.copy(startCenter = centerOf(r)) }
    regions["l"]?.let { r -> out = out.copy(shoulderLCenter = centerOf(r)) }
    regions["r"]?.let { r -> out = out.copy(shoulderRCenter = centerOf(r)) }
    return out
}

@Composable
fun VirtualGamepadOverlay(
    system: ConsoleSystem,
    profile: SystemOverlayProfile,
    fastForwardActive: Boolean,
    fastForwardMultiplier: Float = 2.0f,
    rewindActive: Boolean = false,
    rewindSpeedMultiplier: Float = 1.0f,
    onKeyMaskChanged: (Int) -> Unit,
    onAnalogStickChanged: (Float, Float) -> Unit = { _, _ -> },
    onQuickSave: () -> Unit,
    onQuickLoad: () -> Unit,
    onToggleFastForward: () -> Unit,
    onSelectFastForwardSpeed: (Float) -> Unit = {},
    onRewindTap: () -> Unit,
    onSelectRewindSpeed: (Float) -> Unit = {},
    onOpenMenu: () -> Unit,
    onTakeScreenshot: () -> Unit = {},
    modifier: Modifier = Modifier,
    onTurboMaskChanged: (Int) -> Unit = {},
    hideGameplayControls: Boolean = false,
    playfieldLayout: PlayfieldLayout? = null,
    ddMouseActive: Boolean = false,
    onDdFlipSide: (() -> Unit)? = null,
    onDdEjectInsert: (() -> Unit)? = null,
    onToggleDdMouseMode: (() -> Unit)? = null,
    onIqueHome: (() -> Unit)? = null,
    onAleckCoin: (() -> Unit)? = null,
    onAleckTest: (() -> Unit)? = null,
    onAleckService: (() -> Unit)? = null,
    onAleckStart2p: (() -> Unit)? = null,
    onPulseCoreKey: ((Int) -> Unit)? = null,
    onShowToast: ((String) -> Unit)? = null,
    onSetFastForwardActive: ((Boolean, Boolean) -> Unit)? = null,
    onSetRewindActive: ((Boolean, Boolean) -> Unit)? = null,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val layoutDir = LocalLayoutDirection.current
    val safeInsets = WindowInsets.safeDrawing
    val vibrator = remember(context) { resolveVibrator(context) }
    val touchState = rememberGamepadTouchState()
    val radialState = rememberFastForwardRadialState()
    val rewindRadialState = rememberRewindRadialState()

    val style = remember(profile.buttonStyle, profile.customAccentColorHex) {
        OverlayCustomizationKit.applyAccentTint(ButtonThemeManager.resolve(profile.buttonStyle), profile.customAccentColorHex)
    }
    val meta = remember(system, profile) { resolvePlatformLayoutMeta(system, profile) }
    val alpha = (profile.opacityPercent.coerceIn(15, 100) / 100f)

    var platformPopupOpen by remember(system) { mutableStateOf(false) }
    val hasPlatformControls = hasSystemExtraControls(system, ddMouseActive)
    LaunchedEffect(hasPlatformControls) { if (!hasPlatformControls) platformPopupOpen = false }
    val togglePopup: () -> Unit = {
        triggerHapticTick(vibrator, profile.hapticsEnabled)
        platformPopupOpen = !platformPopupOpen
    }

    val dockActions = remember(
        onOpenMenu, onRewindTap, onSelectRewindSpeed, onToggleFastForward, onSelectFastForwardSpeed, onQuickSave, onQuickLoad, onTakeScreenshot,
        onDdFlipSide, onDdEjectInsert, onToggleDdMouseMode, onIqueHome,
        onAleckCoin, onAleckTest, onAleckService, onAleckStart2p, onPulseCoreKey, onShowToast,
        onSetFastForwardActive, onSetRewindActive,
    ) {
        DockActionCallbacks(
            onOpenMenu = onOpenMenu, onRewindTap = onRewindTap, onToggleFastForward = onToggleFastForward,
            onQuickSave = onQuickSave, onQuickLoad = onQuickLoad, onTakeScreenshot = onTakeScreenshot,
            onDdFlipSide = onDdFlipSide, onDdEjectInsert = onDdEjectInsert, onToggleDdMouseMode = onToggleDdMouseMode,
            onIqueHome = onIqueHome, onAleckCoin = onAleckCoin, onAleckTest = onAleckTest,
            onAleckService = onAleckService, onAleckStart2p = onAleckStart2p, onPulseCoreKey = onPulseCoreKey, onShowToast = onShowToast,
            onSelectFastForwardSpeed = onSelectFastForwardSpeed,
            onSelectRewindSpeed = onSelectRewindSpeed,
            onSetFastForwardActive = onSetFastForwardActive,
            onSetRewindActive = onSetRewindActive,
        )
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val wPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val hPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        radialState.containerW = wPx
        radialState.containerH = hPx
        rewindRadialState.containerW = wPx
        rewindRadialState.containerH = hPx
        val safeL = safeInsets.getLeft(density, layoutDir).toFloat()
        val safeT = safeInsets.getTop(density).toFloat()
        val safeR = safeInsets.getRight(density, layoutDir).toFloat()
        val safeB = safeInsets.getBottom(density).toFloat()

        val effectiveLayout = playfieldLayout ?: remember(wPx, hPx, safeL, safeT, safeR, safeB, density.density) {
            PlayfieldLayoutSolver.solve(
                containerW = wPx.toInt(), containerH = hPx.toInt(), nativeW = 320, nativeH = 240,
                skinId = N64SkinId.NONE, aspectMode = 0, customScreen = null,
                safeLeftPx = safeL, safeTopPx = safeT, safeRightPx = safeR, safeBottomPx = safeB, densityPx = density.density,
            )
        }
        val skinEnabled = if (N64Prefs.isInitialized()) N64Prefs.coreConfigState.value.consoleSkinEnabled else false
        val activeSkinKey = if (N64Prefs.isInitialized()) N64Prefs.skinStateFor(system).value else N64SkinId.NONE.key
        val activeSkinId = N64SkinId.fromKey(activeSkinKey, system)
        val active3dStyle = if (skinEnabled && activeSkinId != N64SkinId.NONE) {
            Skin3DRepository.resolveStyleForSkin(activeSkinId)
        } else {
            null
        }
        val isCustomPreset = OverlayLayoutPreset.fromKey(profile.layoutPreset) == OverlayLayoutPreset.CUSTOM
        val skinQuery = if (!isCustomPreset && active3dStyle != null) {
            "${system.name.lowercase()}/$active3dStyle"
        } else {
            null
        }
        val rects = remember(wPx, hPx, system, profile, safeL, safeT, safeR, safeB, density.density, effectiveLayout, skinQuery) {
            val base = computeOverlayControlRects(wPx, hPx, system, profile, safeL, safeT, safeR, safeB, density.density, effectiveLayout)
            if (skinQuery != null) {
                val regions = Skin3DTouchAlignmentMapper.resolveRegions(
                    context = context,
                    skinAssetPathOrId = skinQuery,
                    isLandscape = wPx >= hPx,
                    containerWidth = wPx,
                    containerHeight = hPx,
                )
                applySkin3DRegions(base, regions)
            } else {
                base
            }
        }

        val dispatcherMod = Modifier.fillMaxSize().gamepadTouchDispatcher(
            state = touchState, system = system, rects = rects, profile = profile, meta = meta,
            effectiveLayout = effectiveLayout, hideGameplayControls = hideGameplayControls,
            ddMouseActive = ddMouseActive && system == ConsoleSystem.N64DD,
            vibrator = vibrator, onKeyMaskChanged = onKeyMaskChanged,
            onAnalogStickChanged = onAnalogStickChanged, onTurboMaskChanged = onTurboMaskChanged,
            onToggleFastForward = onToggleFastForward, onRewindTap = onRewindTap,
            onQuickSave = onQuickSave, onQuickLoad = onQuickLoad,
            onTogglePlatformPopup = togglePopup,
            onPulseKey = { keyBit -> onPulseCoreKey?.invoke(keyBit) },
        )

        Box(modifier = dispatcherMod) {
            if (ddMouseActive && system == ConsoleSystem.N64DD && effectiveLayout.gameRect.width > 4f) {
                val gr = effectiveLayout.gameRect
                Box(
                    modifier = Modifier
                        .offset { IntOffset(gr.left.roundToInt(), gr.top.roundToInt()) }
                        .size(with(density) { gr.width.toDp() }, with(density) { gr.height.toDp() })
                        .border(1.5.dp, Color(0x9900E5FF), RoundedCornerShape(4.dp)),
                )
            }

            if (!hideGameplayControls) {
                Box(modifier = Modifier.fillMaxSize()) {
                    val leftMode = profile.effectiveLeftControlMode(system)
                    if (meta.isArcadeSystem) {
                        if (leftMode == 2) {
                            val origin = touchState.floatingStickOrigin
                            if (touchState.stickPointerId != -1 && origin != null) {
                                FloatingInvisibleAnalogStick(
                                    origin = origin, radius = rects.analogRadius,
                                    stickDxProvider = touchState.stickDxProvider, stickDyProvider = touchState.stickDyProvider,
                                    style = style,
                                )
                            }
                        } else {
                            ModernAnalogStick(
                                center = rects.analogCenter, radius = rects.analogRadius,
                                stickDxProvider = touchState.stickDxProvider, stickDyProvider = touchState.stickDyProvider,
                                style = style, stickStyle = profile.stickStyle, isArcadeLever = true, octagonalGate = true,
                            )
                        }
                    } else {
                        if (profile.showLeftAnalog) {
                            if (leftMode == 1 && profile.useAnalogStick) {
                                ModernAnalogStick(
                                    center = rects.analogCenter, radius = rects.analogRadius,
                                    stickDxProvider = touchState.stickDxProvider, stickDyProvider = touchState.stickDyProvider,
                                    style = style, stickStyle = profile.stickStyle, isArcadeLever = false, octagonalGate = true,
                                )
                            } else if (leftMode == 2) {
                                val origin = touchState.floatingStickOrigin
                                if (touchState.stickPointerId != -1 && origin != null) {
                                    FloatingInvisibleAnalogStick(
                                        origin = origin, radius = rects.analogRadius,
                                        stickDxProvider = touchState.stickDxProvider, stickDyProvider = touchState.stickDyProvider,
                                        style = style,
                                    )
                                }
                            }
                        }
                        if (profile.showDpad) {
                            Modern3DDpad(
                                center = rects.dpadCenter, radius = rects.dpadRadius, style = style,
                                touchMaskProvider = touchState.touchMaskProvider, dpadStyle = profile.effectiveDpadStyle(),
                            )
                        }
                    }

                    if (profile.showRightStick) {
                        val rStickBadge = when (meta.rightStickMapping) {
                            RightStickMapping.DPAD -> "D"
                            RightStickMapping.AB_LR -> "A"
                            RightStickMapping.TURBO_AB -> "T"
                            RightStickMapping.HOTKEYS -> "H"
                            else -> "C"
                        }
                        ModernAnalogStick(
                            center = rects.rightStickCenter, radius = rects.rightStickRadius,
                            stickDxProvider = touchState.rightStickDxProvider, stickDyProvider = touchState.rightStickDyProvider,
                            style = style, centerBadge = rStickBadge, stickStyle = profile.stickStyle,
                            isArcadeLever = false, octagonalGate = false,
                        )
                    }

                    if (meta.showCButtons) {
                        val cArrow = style.contrastLabelFor(style.btnCTop)
                        if (!meta.isArcadeSystem) {
                            N64CClusterCenterIndicator(rects.cButtonsCenter, rects.cButtonRadius, style.labelColor)
                        }
                        N64CButton(CButtonDir.UP, rects.cUpCenter, rects.cButtonRadius, style.btnCTop, style.btnCBottom, style.glow, cArrow, NativeCore.KEY_C_UP, touchState.touchMaskProvider)
                        N64CButton(CButtonDir.DOWN, rects.cDownCenter, rects.cButtonRadius, style.btnCTop, style.btnCBottom, style.glow, cArrow, NativeCore.KEY_C_DOWN, touchState.touchMaskProvider)
                        N64CButton(CButtonDir.LEFT, rects.cLeftCenter, rects.cButtonRadius, style.btnCTop, style.btnCBottom, style.glow, cArrow, NativeCore.KEY_C_LEFT, touchState.touchMaskProvider)
                        N64CButton(CButtonDir.RIGHT, rects.cRightCenter, rects.cButtonRadius, style.btnCTop, style.btnCBottom, style.glow, cArrow, NativeCore.KEY_C_RIGHT, touchState.touchMaskProvider)
                    }

                    if (profile.showABButtons) {
                        N64FaceCircleButton(
                            label = "A", center = rects.btnACenter, radius = rects.btnARadius,
                            topColor = style.btnATop, bottomColor = style.btnABottom, borderGlow = style.glow,
                            textColor = style.contrastLabelFor(style.btnATop), keyBit = NativeCore.KEY_A,
                            touchMaskProvider = touchState.touchMaskProvider,
                            overrideIcon = OverlayCustomizationKit.resolveIcon(profile.buttonIconOverrides["A"]),
                        )
                        N64FaceCircleButton(
                            label = "B", center = rects.btnBCenter, radius = rects.btnBRadius,
                            topColor = style.btnBTop, bottomColor = style.btnBBottom, borderGlow = style.glow,
                            textColor = style.contrastLabelFor(style.btnBTop), keyBit = NativeCore.KEY_B,
                            touchMaskProvider = touchState.touchMaskProvider,
                            overrideIcon = OverlayCustomizationKit.resolveIcon(profile.buttonIconOverrides["B"]),
                        )
                    }

                    if (profile.showTurboButtons) {
                        N64FaceCircleButton("TA", rects.turboACenter, rects.turboARadius, style.btnATop, style.btnABottom, style.glow, style.contrastLabelFor(style.btnATop), NativeCore.KEY_A, touchState.turboMaskProvider)
                        N64FaceCircleButton("TB", rects.turboBCenter, rects.turboBRadius, style.btnBTop, style.btnBBottom, style.glow, style.contrastLabelFor(style.btnBTop), NativeCore.KEY_B, touchState.turboMaskProvider)
                    }

                    if (meta.showZButton) {
                        PillButton("Z", rects.selectCenter, rects.selectW, rects.selectH, style.pillBg, style.dpadBorder, style.glow, style.labelColor, VIS_Z, touchState.visualControlMaskProvider, overrideIcon = OverlayCustomizationKit.resolveIcon(profile.buttonIconOverrides["Z"]))
                    }
                    if (meta.showStartButton) {
                        val startIcon = OverlayCustomizationKit.resolveIcon(profile.buttonIconOverrides["START"])
                        if (system == ConsoleSystem.ALECK64 || rects.startW > rects.startH * 1.2f) {
                            PillButton("1P START", rects.startCenter, rects.startW, rects.startH, style.startBgTop, style.startBgBottom, style.glow, style.contrastLabelFor(style.startBgTop), VIS_START, touchState.visualControlMaskProvider, overrideIcon = startIcon)
                        } else {
                            N64StartCircleButton(
                                center = rects.startCenter,
                                radius = minOf(rects.startW, rects.startH) * 0.5f,
                                topColor = style.startBgTop,
                                bottomColor = style.startBgBottom,
                                borderGlow = style.glow,
                                textColor = style.contrastLabelFor(style.startBgTop),
                                keyBit = VIS_START,
                                touchMaskProvider = touchState.visualControlMaskProvider,
                                overrideIcon = startIcon,
                            )
                        }
                    }
                    if (meta.showShoulders) {
                        val swapped = profile.swapDpadAndStick
                        ShoulderButton("L", isLeft = !swapped, rects.shoulderLCenter, rects.shoulderLW, rects.shoulderLH, style.shoulderTop, style.shoulderBottom, style.glow, style.labelColor, VIS_L, touchState.visualControlMaskProvider, overrideIcon = OverlayCustomizationKit.resolveIcon(profile.buttonIconOverrides["L"]))
                        ShoulderButton("R", isLeft = swapped, rects.shoulderRCenter, rects.shoulderRW, rects.shoulderRH, style.shoulderTop, style.shoulderBottom, style.glow, style.labelColor, VIS_R, touchState.visualControlMaskProvider, overrideIcon = OverlayCustomizationKit.resolveIcon(profile.buttonIconOverrides["R"]))
                    }
                    if (meta.showPlatActionPill && meta.platActionLabel.isNotEmpty()) {
                        PillButton(meta.platActionLabel, rects.platActionCenter, rects.platActionW, rects.platActionH, style.pillBg, style.dpadBorder, style.glow, style.labelColor, VIS_PLAT, touchState.visualControlMaskProvider)
                    }
                    if (system == ConsoleSystem.ALECK64 && meta.showPlatActionPill && rects.aleckTestW > 1f) {
                        PillButton("TEST", rects.aleckTestCenter, rects.aleckTestW, rects.aleckTestH, style.pillBg, style.dpadBorder, style.glow, style.labelColor, VIS_TEST, touchState.visualControlMaskProvider)
                    }
                }
            }

            GamepadHotkeysAndDockLayer(
                system = system, profile = profile, meta = meta, style = style, alpha = alpha,
                fastForwardActive = fastForwardActive, rewindActive = rewindActive, ddMouseActive = ddMouseActive,
                platformPopupOpen = platformPopupOpen, onTogglePlatformPopup = togglePopup,
                onDismissPlatformPopup = { platformPopupOpen = false },
                effectiveLayout = effectiveLayout, rects = rects, touchState = touchState, radialState = radialState,
                rewindRadialState = rewindRadialState,
                vibrator = vibrator, safeLeftPx = safeL, safeTopPx = safeT,
                actions = dockActions,
            )

            StormFastForwardRadialMenuOverlay(
                state = radialState,
                currentMultiplier = fastForwardMultiplier,
                glowColor = style.glow,
                vibrator = vibrator,
                hapticsEnabled = profile.hapticsEnabled,
                onSelectSpeed = onSelectFastForwardSpeed,
                onDismiss = { radialState.close() },
            )

            StormRewindRadialMenuOverlay(
                state = rewindRadialState,
                currentMultiplier = rewindSpeedMultiplier,
                glowColor = style.glow,
                vibrator = vibrator,
                hapticsEnabled = profile.hapticsEnabled,
                onSelectSpeed = onSelectRewindSpeed,
                onDismiss = { rewindRadialState.close() },
            )
        }
    }
}
