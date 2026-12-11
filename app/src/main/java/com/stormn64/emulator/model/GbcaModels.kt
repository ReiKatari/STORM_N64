package com.stormn64.emulator.model

import kotlinx.serialization.Serializable
import ru.stormgames.n64.NativeCore

enum class ConsoleSystem(
    val label: String,
    val fullName: String,
    val linkedGroup: String,
) {
    N64("Nintendo 64", "Nintendo 64", "n64_family"),
    N64DD("Nintendo 64DD", "Nintendo 64DD", "n64dd"),
    IQUE("Nintendo iQue Player", "Nintendo iQue Player", "n64_family"),
    ALECK64("Seta Aleck 64", "Seta Aleck 64", "aleck64");

    fun matchesLinkedGroup(other: ConsoleSystem): Boolean =
        this == other || linkedGroup == other.linkedGroup

    companion object {
        fun fromPlatform(platform: Int): ConsoleSystem = when (platform) {
            NativeCore.PLATFORM_N64DD -> N64DD
            NativeCore.PLATFORM_IQUE -> IQUE
            NativeCore.PLATFORM_ALECK64 -> ALECK64
            else -> N64
        }
    }
}

enum class RomFilter {
    ALL,
    FAVORITES,
    RECENTLY_PLAYED,
    UNPLAYED,
    HAS_SAVES,
    N64,
    N64DD,
    IQUE,
    ALECK64,
    RUS_TRANSLATIONS,
    RETRO_ACHIEVEMENTS;

    val targetSystem: ConsoleSystem?
        get() = when (this) {
            N64 -> ConsoleSystem.N64
            N64DD -> ConsoleSystem.N64DD
            IQUE -> ConsoleSystem.IQUE
            ALECK64 -> ConsoleSystem.ALECK64
            else -> null
        }

    val linkedGroup: String?
        get() = targetSystem?.linkedGroup

    fun matchesPlatform(platform: Int): Boolean {
        val group = linkedGroup ?: return true
        return ConsoleSystem.fromPlatform(platform).linkedGroup == group
    }
}

enum class RomSortMode {
    TITLE,
    RECENT,
    PLATFORM,
    PLAY_TIME,
}

enum class RomViewMode {
    GRID,
    LIST,
}

enum class OverlayLayoutPreset(val key: String) {
    CLASSIC_HANDHELD("classic_handheld"),
    WIDE_GRIP("wide_grip"),
    COMPACT_MINIMAL("compact_minimal"),
    FLOATING_GLASS("floating_glass"),
    CUSTOM("custom");

    companion object {
        fun fromKey(key: String?): OverlayLayoutPreset =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: CLASSIC_HANDHELD
    }
}

enum class RightStickMapping(val key: String) {
    C_BUTTONS("c_buttons"),
    DPAD("dpad"),
    AB_LR("ab_lr"),
    TURBO_AB("turbo_ab"),
    HOTKEYS("hotkeys");

    companion object {
        fun fromKey(key: String?): RightStickMapping =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: C_BUTTONS
    }
}

@Serializable
data class CustomControlPos(
    val xFraction: Float,
    val yFraction: Float,
    val scale: Float = 1.0f,
)

@Serializable
data class OrientationControlsLayout(
    val dpadPos: CustomControlPos,
    val abPos: CustomControlPos,
    val btnAPos: CustomControlPos,
    val btnBPos: CustomControlPos,
    val selectPos: CustomControlPos,
    val startPos: CustomControlPos,
    val lPos: CustomControlPos,
    val rPos: CustomControlPos,
    val menuBtnPos: CustomControlPos,
    val rewindBtnPos: CustomControlPos,
    val fastForwardBtnPos: CustomControlPos,
    val quickSaveBtnPos: CustomControlPos,
    val quickLoadBtnPos: CustomControlPos,
    val screenshotBtnPos: CustomControlPos = CustomControlPos(0.91f, 0.048f, 1.0f),
    val turboAPos: CustomControlPos = CustomControlPos(0.900f, 0.635f, 1.0f),
    val turboBPos: CustomControlPos = CustomControlPos(0.730f, 0.690f, 1.0f),
    val rightStickPos: CustomControlPos = CustomControlPos(0.805f, 0.670f, 0.95f),
    val analogPos: CustomControlPos = CustomControlPos(0.185f, 0.675f, 1.0f),
    val cButtonsPos: CustomControlPos = CustomControlPos(0.805f, 0.670f, 1.0f),
    val platActionPos: CustomControlPos = CustomControlPos(0.500f, 0.545f, 1.0f),
) {
    companion object {
        fun defaultPortrait(system: ConsoleSystem = ConsoleSystem.N64): OrientationControlsLayout {
            val qy = 0.048f
            return OrientationControlsLayout(
                dpadPos = CustomControlPos(0.185f, 0.620f, 0.96f),
                abPos = CustomControlPos(0.805f, 0.840f, 1.0f),
                btnAPos = CustomControlPos(0.880f, 0.820f, 1.0f),
                btnBPos = CustomControlPos(0.725f, 0.860f, 1.0f),
                selectPos = CustomControlPos(0.355f, 0.945f, 1.0f),
                startPos = CustomControlPos(0.645f, 0.945f, 1.0f),
                lPos = CustomControlPos(0.130f, 0.505f, 1.0f),
                rPos = CustomControlPos(0.870f, 0.505f, 1.0f),
                rewindBtnPos = CustomControlPos(0.090f, qy, 1.0f),
                fastForwardBtnPos = CustomControlPos(0.254f, qy, 1.0f),
                menuBtnPos = CustomControlPos(0.418f, qy, 1.0f),
                quickSaveBtnPos = CustomControlPos(0.582f, qy, 1.0f),
                quickLoadBtnPos = CustomControlPos(0.746f, qy, 1.0f),
                screenshotBtnPos = CustomControlPos(0.910f, qy, 1.0f),
                turboAPos = CustomControlPos(0.880f, 0.750f, 1.0f),
                turboBPos = CustomControlPos(0.725f, 0.790f, 1.0f),
                rightStickPos = CustomControlPos(0.805f, 0.625f, 0.95f),
                analogPos = CustomControlPos(0.185f, 0.815f, 1.02f),
                cButtonsPos = CustomControlPos(0.805f, 0.625f, 0.96f),
                platActionPos = CustomControlPos(0.500f, 0.515f, 1.0f),
            )
        }

        fun defaultLandscape(system: ConsoleSystem = ConsoleSystem.N64): OrientationControlsLayout {
            return OrientationControlsLayout(
                dpadPos = CustomControlPos(0.095f, 0.420f, 0.90f),
                abPos = CustomControlPos(0.895f, 0.790f, 0.94f),
                btnAPos = CustomControlPos(0.940f, 0.750f, 0.94f),
                btnBPos = CustomControlPos(0.850f, 0.815f, 0.94f),
                selectPos = CustomControlPos(0.130f, 0.175f, 0.95f),
                startPos = CustomControlPos(0.895f, 0.950f, 0.95f),
                lPos = CustomControlPos(0.052f, 0.175f, 0.95f),
                rPos = CustomControlPos(0.945f, 0.175f, 0.95f),
                menuBtnPos = CustomControlPos(0.032f, 0.082f, 1.0f),
                rewindBtnPos = CustomControlPos(0.084f, 0.082f, 1.0f),
                fastForwardBtnPos = CustomControlPos(0.136f, 0.082f, 1.0f),
                quickSaveBtnPos = CustomControlPos(0.864f, 0.082f, 1.0f),
                quickLoadBtnPos = CustomControlPos(0.916f, 0.082f, 1.0f),
                screenshotBtnPos = CustomControlPos(0.968f, 0.082f, 1.0f),
                turboAPos = CustomControlPos(0.940f, 0.605f, 0.92f),
                turboBPos = CustomControlPos(0.850f, 0.670f, 0.92f),
                rightStickPos = CustomControlPos(0.895f, 0.355f, 0.90f),
                analogPos = CustomControlPos(0.095f, 0.745f, 0.98f),
                cButtonsPos = CustomControlPos(0.895f, 0.355f, 0.94f),
                platActionPos = CustomControlPos(0.848f, 0.175f, 0.92f),
            )
        }
    }
}

@Serializable
data class ScreenRectConfig(
    val useCustom: Boolean = false,
    val screenPreset: Int = 0,
    val hideSkinInFullscreen: Boolean = true,
    val centerX: Float = 0.50f,
    val centerY: Float = 0.30f,
    val widthFraction: Float = 0.92f,
    val heightFraction: Float = 0.46f,
    val aspectMode: Int = 0,
    val rotationDeg: Int = 0,
)

@Serializable
data class SystemOverlayProfile(
    val layoutVersion: Int = 12,
    val layoutPreset: String = OverlayLayoutPreset.CLASSIC_HANDHELD.key,
    val buttonStyle: String = "storm_neon",
    val customAccentColorHex: String = "",
    val stickStyle: String = "classic",
    val hotkeyStyle: String = "circle",
    val buttonIconOverrides: Map<String, String> = emptyMap(),
    val uiThemeKey: String = "",
    val shaderOverlay: Int = NativeCore.FILTER_NEAREST,
    val retroArchShaderPath: String = "",
    val bezelStyle: String = "none",
    val customBezelPath: String = "",
    val bezelDimmingPercent: Int = 100,
    val opacityPercent: Int = 78,
    val scalePercent: Int = 100,
    val hapticsEnabled: Boolean = true,
    val showDpad: Boolean = true,
    val showABButtons: Boolean = true,
    val showStartSelect: Boolean = true,
    val showPlatformActions: Boolean = true,
    val showShoulders: Boolean = true,
    val showQuickStrip: Boolean = true,
    val showMenuBtn: Boolean = true,
    val showRewindBtn: Boolean = true,
    val showFastForwardBtn: Boolean = true,
    val showQuickSaveBtn: Boolean = true,
    val showQuickLoadBtn: Boolean = true,
    val showScreenshotBtn: Boolean = true,
    val separateABButtons: Boolean = false,
    val abSpacingPercent: Int = 132,
    val useAnalogStick: Boolean = true,
    val swapDpadAndStick: Boolean = false,
    val showLeftAnalog: Boolean = true,
    val showCButtons: Boolean = true,
    val showRightStick: Boolean = false,
    val rightStickMapping: String = RightStickMapping.C_BUTTONS.key,
    val showTurboButtons: Boolean = false,
    val portraitScreen: ScreenRectConfig = ScreenRectConfig(
        useCustom = false, screenPreset = 0, hideSkinInFullscreen = true, centerX = 0.50f, centerY = 0.30f, widthFraction = 0.94f, heightFraction = 0.43f, aspectMode = 0, rotationDeg = 0,
    ),
    val landscapeScreen: ScreenRectConfig = ScreenRectConfig(
        useCustom = false, screenPreset = 0, hideSkinInFullscreen = true, centerX = 0.50f, centerY = 0.50f, widthFraction = 1.0f, heightFraction = 1.0f, aspectMode = 0, rotationDeg = 0,
    ),
    val portraitControls: OrientationControlsLayout = OrientationControlsLayout.defaultPortrait(),
    val landscapeControls: OrientationControlsLayout = OrientationControlsLayout.defaultLandscape(),
    val dpadPos: CustomControlPos = CustomControlPos(0.102f, 0.665f, 1.0f),
    val abPos: CustomControlPos = CustomControlPos(0.895f, 0.725f, 1.0f),
    val btnAPos: CustomControlPos = CustomControlPos(0.938f, 0.682f, 1.0f),
    val btnBPos: CustomControlPos = CustomControlPos(0.852f, 0.768f, 1.0f),
    val startSelectPos: CustomControlPos = CustomControlPos(0.500f, 0.922f, 1.0f),
    val lPos: CustomControlPos = CustomControlPos(0.095f, 0.275f, 1.0f),
    val rPos: CustomControlPos = CustomControlPos(0.905f, 0.275f, 1.0f),
    val quickStripPos: CustomControlPos = CustomControlPos(0.500f, 0.068f, 1.0f),
)

@Serializable
data class CheatItem(
    val id: String,
    val name: String,
    val code: String,
    val enabled: Boolean = true,
)

private val YEAR_TAG_REGEX = Regex("""\s*[\(\[]\s*(?:19|20)\d{2}\b.*""")
private val BRACKET_TAG_REGEX = Regex("""\s*[\(\[].*""")

@Serializable
data class RomEntry(
    val uriString: String,
    val fileName: String,
    val internalTitle: String,
    val platform: Int,
    val gameCode: String,
    val region: String,
    val crc32: Long,
    val md5: String,
    val romSize: Long,
    val hwFlags: Int,
    val cicChip: Int = 0,
    val saveType: Int = 0,
    val romFormat: Int = 0,
    val isFavorite: Boolean = false,
    val coreOverride: Int = -1,
    val softPatchUri: String = "",
    val customName: String = "",
    val lastPlayedEpochMs: Long = 0L,
    val totalPlaySeconds: Long = 0L,
) {
    val consoleSystem: ConsoleSystem get() = ConsoleSystem.fromPlatform(platform)
    val platformLabel: String get() = ConsoleSystem.fromPlatform(platform).fullName

    val fileExtension: String get() {
        val ext = fileName.substringAfterLast('.', "").trim()
        return if (ext.isNotBlank() && ext.length <= 8) ".${ext.uppercase()}" else "-"
    }

    val displayTitle: String get() {
        ArcadeTitleResolver.resolveOrNull(fileName)?.let { return it }
        val base = fileName.substringBeforeLast('.').replace('_', ' ').replace(Regex("""\s+"""), " ").trim()
        return if (base.isNotBlank()) base else internalTitle.ifBlank { fileName.replace('_', ' ') }
    }

    val cleanTitleBeforeYear: String get() {
        val raw = displayTitle
        val yearMatch = YEAR_TAG_REGEX.find(raw)
        val cut = if (yearMatch != null) {
            raw.substring(0, yearMatch.range.first)
        } else {
            raw.replace(BRACKET_TAG_REGEX, "")
        }
        val trimmed = cut.trim().trimEnd('-', '_').trim()
        return trimmed.ifBlank { raw }
    }

    fun formattedTitle(useInternalTitle: Boolean): String =
        customName.trim().ifBlank {
            if (useInternalTitle && internalTitle.isNotBlank()) internalTitle else displayTitle
        }

    val hasBattery: Boolean get() = (hwFlags and NativeCore.HW_BATTERY) != 0
    val has64Dd: Boolean get() = (hwFlags and NativeCore.HW_64DD) != 0
    val hasExpansionPak: Boolean get() = (hwFlags and NativeCore.HW_EXPANSION_PAK) != 0
    val hasRumblePak: Boolean get() = (hwFlags and NativeCore.HW_RUMBLE_PAK) != 0
    val hasTransferPak: Boolean get() = (hwFlags and NativeCore.HW_TRANSFER_PAK) != 0
    val hasIque: Boolean get() = (hwFlags and NativeCore.HW_IQUE) != 0
    val hasAleck64: Boolean get() = (hwFlags and NativeCore.HW_ALECK64) != 0
    val hasPalTiming: Boolean get() = (hwFlags and NativeCore.HW_PAL_TIMING) != 0
}

@Serializable
data class GbcaCoreConfig(
    val stormCompilerMode: Int = NativeCore.COMPILER_AUTO,
    val enableStormCompiler: Boolean = true,
    val regionMode: Int = NativeCore.REGION_AUTO,
    val rdpPlugin: Int = NativeCore.RDP_AUTO,
    val cpuCore: Int = NativeCore.CPU_AUTO,
    val enableExpansionPak: Boolean = true,
    val pak1: Int = NativeCore.PAK_MEMPAK,
    val pak2: Int = NativeCore.PAK_MEMPAK,
    val pak3: Int = NativeCore.PAK_MEMPAK,
    val pak4: Int = NativeCore.PAK_MEMPAK,
    val widescreen169: Boolean = false,
    val threadedRenderer: Boolean = false,
    val bios64ddIplPath: String = "",
    val biosAleck64Path: String = "",
    val ddDiskPath: String = "",
    val colorCorrectionMode: Int = NativeCore.CC_DISABLED,
    val videoFilter: Int = NativeCore.FILTER_CRT_SCANLINES,
    val aspectMode: Int = 0,
    val audioHighpassMode: Int = NativeCore.HIGHPASS_ACCURATE,
    val audioInterpMode: Int = NativeCore.INTERP_HERMITE,
    val channelVolumes: List<Float> = listOf(1f, 1f),
    val masterVolume: Float = 1.0f,
    val audioMuted: Boolean = false,
    val runAheadFrames: Int = 0,
    val rewindEnabled: Boolean = false,
    val rewindBufferMb: Int = 32,
    val rewindInterval: Int = 2,
    val dynamicRateControl: Boolean = true,
    val drcMaxSkew: Float = 0.005f,
    val fastForwardMultiplier: Float = 2.0f,
    val showBootSplash: Boolean = false,
    val showTranslateButton: Boolean = false,
    val showLibretroCovers: Boolean = true,
    val showRaCovers: Boolean = false,
    val showPlatformBadge: Boolean = true,
    val showRegionBadge: Boolean = true,
    val showHardwareBadges: Boolean = true,
    val showRaBadge: Boolean = true,
    val romDisplayNameMode: Int = 0,
    val graphicsBackend: Int = 1,
    val customVulkanDriverPath: String = "",
    val resolutionScale: Int = 1,
    val upscaleMode: Int = NativeCore.UPSCALE_NONE,
    val fsrSharpness: Int = 65,
    val fsrQualityMode: Int = 1,
    val frameGenerationEnabled: Boolean = false,
    val depth3dMode: Int = 0,
    val depth3dStrength: Int = 50,
    val cpuOverclockPct: Int = 100,
    val frameSkip: Int = 0,
    val optimizationProfile: Int = -1,
    val appLanguage: String = "system",
    val appOrientation: String = "auto",
    val extendedPauseMenu: Boolean = false,
    val autoCheckUpdates: Boolean = true,
    val updateChannel: String = "stable",
    val updateSourcePref: String = "auto",
    val autoCheckGameUpdates: Boolean = true,
    val showFpsCounter: Boolean = false,
    val fpsCounterPosition: Int = 0,
    val muteAudioOnFastForward: Boolean = false,
    val audioLatencyMs: Int = 48,
    val autoSaveOnExit: Boolean = true,
    val autoLoadOnStart: Boolean = false,
    val periodicAutoSaveMin: Int = 0,
    val consoleSkinEnabled: Boolean = false,
    val turboRateHz: Int = 15,
    val showTouchControls: Boolean = true,
    val hideTouchOnGamepad: Boolean = true,
    val keepHotkeysOnGamepad: Boolean = false,
    val fastForwardMode: String = FastForwardMode.TOGGLE.prefValue,
    val screenViewLocked: Boolean = false,
)

enum class FastForwardMode(val prefValue: String) {
    TOGGLE("toggle"),
    HOLD("hold");

    companion object {
        fun fromPrefValue(value: String?): FastForwardMode =
            entries.firstOrNull { it.prefValue.equals(value?.trim(), ignoreCase = true) } ?: TOGGLE
    }
}

object GamepadAxisBinding {
    const val AXIS_FLAG: Int = 0x40000000
    const val NEGATIVE_FLAG: Int = 0x20000000
    private const val AXIS_MASK: Int = 0x0000FFFF

    fun encode(axis: Int, positive: Boolean): Int {
        val sign = if (positive) 0 else NEGATIVE_FLAG
        return AXIS_FLAG or sign or (axis and AXIS_MASK)
    }

    fun isAxis(code: Int): Boolean = code != 0 && (code and AXIS_FLAG) != 0
    fun axisCode(code: Int): Int = code and AXIS_MASK
    fun isPositive(code: Int): Boolean = (code and NEGATIVE_FLAG) == 0

    fun formatAxisChip(code: Int): String {
        if (!isAxis(code)) return ""
        val axis = axisCode(code)
        val pos = isPositive(code)
        return when (axis) {
            android.view.MotionEvent.AXIS_Z -> if (pos) "RS ->" else "RS <-"
            android.view.MotionEvent.AXIS_RZ -> if (pos) "RS down" else "RS up"
            android.view.MotionEvent.AXIS_RX -> if (pos) "RX ->" else "RX <-"
            android.view.MotionEvent.AXIS_RY -> if (pos) "RY down" else "RY up"
            android.view.MotionEvent.AXIS_X -> if (pos) "LS ->" else "LS <-"
            android.view.MotionEvent.AXIS_Y -> if (pos) "LS down" else "LS up"
            android.view.MotionEvent.AXIS_HAT_X -> if (pos) "HAT ->" else "HAT <-"
            android.view.MotionEvent.AXIS_HAT_Y -> if (pos) "HAT down" else "HAT up"
            android.view.MotionEvent.AXIS_LTRIGGER,
            android.view.MotionEvent.AXIS_BRAKE -> "LT"
            android.view.MotionEvent.AXIS_RTRIGGER,
            android.view.MotionEvent.AXIS_GAS -> "RT"
            else -> {
                val name = android.view.MotionEvent.axisToString(axis).removePrefix("AXIS_")
                if (pos) "$name +" else "$name -"
            }
        }
    }
}

enum class PhysicalAction(val defaultKeyCode: Int, val coreKeyMask: Int = 0, val isTurbo: Boolean = false) {
    UP(android.view.KeyEvent.KEYCODE_DPAD_UP, NativeCore.KEY_UP),
    DOWN(android.view.KeyEvent.KEYCODE_DPAD_DOWN, NativeCore.KEY_DOWN),
    LEFT(android.view.KeyEvent.KEYCODE_DPAD_LEFT, NativeCore.KEY_LEFT),
    RIGHT(android.view.KeyEvent.KEYCODE_DPAD_RIGHT, NativeCore.KEY_RIGHT),
    A(android.view.KeyEvent.KEYCODE_BUTTON_A, NativeCore.KEY_A),
    B(android.view.KeyEvent.KEYCODE_BUTTON_B, NativeCore.KEY_B),
    Z(android.view.KeyEvent.KEYCODE_BUTTON_L2, NativeCore.KEY_Z),
    L(android.view.KeyEvent.KEYCODE_BUTTON_L1, NativeCore.KEY_L),
    R(android.view.KeyEvent.KEYCODE_BUTTON_R1, NativeCore.KEY_R),
    C_UP(GamepadAxisBinding.encode(android.view.MotionEvent.AXIS_RY, false), NativeCore.KEY_C_UP),
    C_DOWN(GamepadAxisBinding.encode(android.view.MotionEvent.AXIS_RY, true), NativeCore.KEY_C_DOWN),
    C_LEFT(GamepadAxisBinding.encode(android.view.MotionEvent.AXIS_RX, false), NativeCore.KEY_C_LEFT),
    C_RIGHT(GamepadAxisBinding.encode(android.view.MotionEvent.AXIS_RX, true), NativeCore.KEY_C_RIGHT),
    TURBO_A(android.view.KeyEvent.KEYCODE_BUTTON_X, NativeCore.KEY_A, isTurbo = true),
    TURBO_B(android.view.KeyEvent.KEYCODE_BUTTON_Y, NativeCore.KEY_B, isTurbo = true),
    START(android.view.KeyEvent.KEYCODE_BUTTON_START, NativeCore.KEY_START),
    DD_FLIP(0, NativeCore.KEY_DD_FLIP),
    DD_EJECT(0, NativeCore.KEY_DD_EJECT),
    ALECK_COIN(android.view.KeyEvent.KEYCODE_BUTTON_SELECT, NativeCore.KEY_ALECK_COIN),
    ALECK_TEST(0, NativeCore.KEY_ALECK_TEST),
    ALECK_SERVICE(0, NativeCore.KEY_ALECK_SERVICE),
    POWER(0, NativeCore.KEY_POWER),
    FAST_FORWARD(android.view.KeyEvent.KEYCODE_BUTTON_R2),
    HOLD_FAST_FORWARD(0),
    REWIND(0),
    SLOW_MOTION(0),
    FRAME_ADVANCE(0),
    QUICK_SAVE(0),
    QUICK_LOAD(0),
    SAVE_SLOT_PREV(0),
    SAVE_SLOT_NEXT(0),
    TAKE_SCREENSHOT(0),
    OPEN_MENU(0),
    PAUSE_TOGGLE(0),
    TOGGLE_SOFT_INPUT(0),
    SCREEN_VIEW_LOCK(0),
    LOCK_ROTATION(0),
    CYCLE_LAYOUT(0),
    RESET_ROM(0),
}
