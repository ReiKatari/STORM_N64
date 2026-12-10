package com.stormn64.emulator.ui.emulator.skin

import android.content.Context
import android.graphics.Paint
import android.graphics.Typeface
import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import kotlin.math.roundToInt
import androidx.compose.ui.unit.IntSize
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas as ComposeCanvas
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageBitmapConfig
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import com.stormn64.emulator.R
import com.stormn64.emulator.StormN64Application
import com.stormn64.emulator.model.ConsoleSystem
import com.stormn64.emulator.model.ScreenRectConfig

enum class GbcaSkinId(
    val key: String,
    val system: ConsoleSystem?,
    @StringRes val labelRes: Int,
) {
    NONE("none", null, R.string.skin_none),

    // ==================== 1. NINTENDO 64 (10 models) ====================
    N64_CHARCOAL("n64_charcoal", ConsoleSystem.N64, R.string.skin_n64_charcoal),
    N64_FUNTASTIC_GRAPE("n64_funtastic_grape", ConsoleSystem.N64, R.string.skin_n64_funtastic_grape),
    N64_FUNTASTIC_ICE("n64_funtastic_ice", ConsoleSystem.N64, R.string.skin_n64_funtastic_ice),
    N64_FUNTASTIC_JUNGLE("n64_funtastic_jungle", ConsoleSystem.N64, R.string.skin_n64_funtastic_jungle),
    N64_FUNTASTIC_FIRE("n64_funtastic_fire", ConsoleSystem.N64, R.string.skin_n64_funtastic_fire),
    N64_FUNTASTIC_WATERMELON("n64_funtastic_watermelon", ConsoleSystem.N64, R.string.skin_n64_funtastic_watermelon),
    N64_FUNTASTIC_SMOKE("n64_funtastic_smoke", ConsoleSystem.N64, R.string.skin_n64_funtastic_smoke),
    N64_PIKACHU_BLUE("n64_pikachu_blue", ConsoleSystem.N64, R.string.skin_n64_pikachu_blue),
    N64_STORM_AURORA("n64_storm_aurora", ConsoleSystem.N64, R.string.skin_n64_storm_aurora),
    N64_STORM_STYLE("n64_storm_style", ConsoleSystem.N64, R.string.skin_n64_storm_style),

    // ==================== 2. NINTENDO 64DD (10 models) ====================
    N64DD_CHARCOAL("n64dd_charcoal", ConsoleSystem.N64DD, R.string.skin_n64dd_charcoal),
    N64DD_RANDNET_BLUE("n64dd_randnet_blue", ConsoleSystem.N64DD, R.string.skin_n64dd_randnet_blue),
    N64DD_DEV_AMBER("n64dd_dev_amber", ConsoleSystem.N64DD, R.string.skin_n64dd_dev_amber),
    N64DD_FZERO_RED("n64dd_fzero_red", ConsoleSystem.N64DD, R.string.skin_n64dd_fzero_red),
    N64DD_MARIO_ARTIST("n64dd_mario_artist", ConsoleSystem.N64DD, R.string.skin_n64dd_mario_artist),
    N64DD_BRUSHED_TITANIUM("n64dd_brushed_titanium", ConsoleSystem.N64DD, R.string.skin_n64dd_brushed_titanium),
    N64DD_GOLD_EDITION("n64dd_gold_edition", ConsoleSystem.N64DD, R.string.skin_n64dd_gold_edition),
    N64DD_TRANSPARENT_CRYSTAL("n64dd_transparent_crystal", ConsoleSystem.N64DD, R.string.skin_n64dd_transparent_crystal),
    N64DD_STORM_AURORA("n64dd_storm_aurora", ConsoleSystem.N64DD, R.string.skin_n64dd_storm_aurora),
    N64DD_STORM_STYLE("n64dd_storm_style", ConsoleSystem.N64DD, R.string.skin_n64dd_storm_style),

    // ==================== 3. NINTENDO IQUE PLAYER (10 models) ====================
    IQUE_CLASSIC_SLATE("ique_classic_slate", ConsoleSystem.IQUE, R.string.skin_ique_classic_slate),
    IQUE_GLACIER_WHITE("ique_glacier_white", ConsoleSystem.IQUE, R.string.skin_ique_glacier_white),
    IQUE_JADE_EMERALD("ique_jade_emerald", ConsoleSystem.IQUE, R.string.skin_ique_jade_emerald),
    IQUE_CRIMSON_DRAGON("ique_crimson_dragon", ConsoleSystem.IQUE, R.string.skin_ique_crimson_dragon),
    IQUE_COBALT_BLUE("ique_cobalt_blue", ConsoleSystem.IQUE, R.string.skin_ique_cobalt_blue),
    IQUE_CARBON_PRO("ique_carbon_pro", ConsoleSystem.IQUE, R.string.skin_ique_carbon_pro),
    IQUE_GOLD_EDITION("ique_gold_edition", ConsoleSystem.IQUE, R.string.skin_ique_gold_edition),
    IQUE_TRANSPARENT_CRYSTAL("ique_transparent_crystal", ConsoleSystem.IQUE, R.string.skin_ique_transparent_crystal),
    IQUE_STORM_AURORA("ique_storm_aurora", ConsoleSystem.IQUE, R.string.skin_ique_storm_aurora),
    IQUE_STORM_STYLE("ique_storm_style", ConsoleSystem.IQUE, R.string.skin_ique_storm_style),

    // ==================== 4. SETA ALECK 64 (10 models) ====================
    ALECK64_ARCADE_RED("aleck64_arcade_red", ConsoleSystem.ALECK64, R.string.skin_aleck64_arcade_red),
    ALECK64_CYBER_NAVY("aleck64_cyber_navy", ConsoleSystem.ALECK64, R.string.skin_aleck64_cyber_navy),
    ALECK64_NEO_STEEL("aleck64_neo_steel", ConsoleSystem.ALECK64, R.string.skin_aleck64_neo_steel),
    ALECK64_AMBER_CRT("aleck64_amber_crt", ConsoleSystem.ALECK64, R.string.skin_aleck64_amber_crt),
    ALECK64_EMERALD_CAB("aleck64_emerald_cab", ConsoleSystem.ALECK64, R.string.skin_aleck64_emerald_cab),
    ALECK64_MIDNIGHT_BLACK("aleck64_midnight_black", ConsoleSystem.ALECK64, R.string.skin_aleck64_midnight_black),
    ALECK64_GOLD_EDITION("aleck64_gold_edition", ConsoleSystem.ALECK64, R.string.skin_aleck64_gold_edition),
    ALECK64_TRANSPARENT_CRYSTAL("aleck64_transparent_crystal", ConsoleSystem.ALECK64, R.string.skin_aleck64_transparent_crystal),
    ALECK64_STORM_AURORA("aleck64_storm_aurora", ConsoleSystem.ALECK64, R.string.skin_aleck64_storm_aurora),
    ALECK64_STORM_STYLE("aleck64_storm_style", ConsoleSystem.ALECK64, R.string.skin_aleck64_storm_style);

    fun localizedLabel(@Suppress("UNUSED_PARAMETER") context: Context): String =
        StormN64Application.appString(labelRes)

    @Composable
    fun localizedLabel(): String = stringResource(labelRes)

    companion object {
        fun forSystem(system: ConsoleSystem): List<GbcaSkinId> =
            entries.filter { it.system == system } + listOf(NONE)

        fun fromKey(key: String?, system: ConsoleSystem): GbcaSkinId {
            val found = entries.firstOrNull { it.key.equals(key, ignoreCase = true) }
            if (found == NONE) return NONE
            if (found != null && found.system == system) return found
            return entries.first { it.system == system }
        }
    }
}

private enum class HardwareShellForm {
    N64_CONSOLE,
    N64DD_DRIVE,
    IQUE_HANDHELD,
    ARCADE_CAB,
    AURORA,
}

private data class SkinColors(
    val bodyTop: Color,
    val bodyBottom: Color,
    val bezelOuter: Color,
    val bezelInner: Color,
    val accent: Color,
    val secondaryTrim: Color,
    val brandText: Color,
    val powerLed: Color,
    val form: HardwareShellForm,
    val translucent: Boolean = false,
    val metallic: Boolean = false,
    val title: String,
)

private fun resolvePalette(id: GbcaSkinId): SkinColors = when (id) {
    GbcaSkinId.N64_CHARCOAL -> SkinColors(Color(0xFF2B2D36), Color(0xFF14161D), Color(0xFF3E4352), Color(0xFF0E1015), Color(0xFF4F46E5), Color(0xFFE11D48), Color(0xFFF1F5F9), Color(0xFFFF2442), HardwareShellForm.N64_CONSOLE, false, false, "NINTENDO 64")
    GbcaSkinId.N64_FUNTASTIC_GRAPE -> SkinColors(Color(0xFF7E22CE), Color(0xFF4C1D95), Color(0xFFA855F7), Color(0xFF1A0B2E), Color(0xFFD8B4FE), Color(0xFF6B21A8), Color(0xFFFAF5FF), Color(0xFFA855F7), HardwareShellForm.N64_CONSOLE, true, false, "FUNTASTIC GRAPE")
    GbcaSkinId.N64_FUNTASTIC_ICE -> SkinColors(Color(0xFF38BDF8), Color(0xFF0284C7), Color(0xFF7DD3FC), Color(0xFF0A1E2E), Color(0xFFBAE6FD), Color(0xFF0369A1), Color(0xFFF0F9FF), Color(0xFF38BDF8), HardwareShellForm.N64_CONSOLE, true, false, "FUNTASTIC ICE BLUE")
    GbcaSkinId.N64_FUNTASTIC_JUNGLE -> SkinColors(Color(0xFF22C55E), Color(0xFF15803D), Color(0xFF4ADE80), Color(0xFF0A2412), Color(0xFFBBF7D0), Color(0xFF166534), Color(0xFFF0FDF4), Color(0xFF4ADE80), HardwareShellForm.N64_CONSOLE, true, false, "FUNTASTIC JUNGLE")
    GbcaSkinId.N64_FUNTASTIC_FIRE -> SkinColors(Color(0xFFF97316), Color(0xFFC2410C), Color(0xFFFDBA74), Color(0xFF241005), Color(0xFFFED7AA), Color(0xFF9A3412), Color(0xFFFFF7ED), Color(0xFFFB923C), HardwareShellForm.N64_CONSOLE, true, false, "FUNTASTIC FIRE")
    GbcaSkinId.N64_FUNTASTIC_WATERMELON -> SkinColors(Color(0xFFF43F5E), Color(0xFFBE123C), Color(0xFFFB7185), Color(0xFF240912), Color(0xFFFECDD3), Color(0xFF9F1239), Color(0xFFFFF1F2), Color(0xFFFB7185), HardwareShellForm.N64_CONSOLE, true, false, "FUNTASTIC WATERMELON")
    GbcaSkinId.N64_FUNTASTIC_SMOKE -> SkinColors(Color(0xFF475569), Color(0xFF1E293B), Color(0xFF64748B), Color(0xFF0F172A), Color(0xFF94A3B8), Color(0xFF334155), Color(0xFFF8FAFC), Color(0xFF22C55E), HardwareShellForm.N64_CONSOLE, true, false, "FUNTASTIC SMOKE")
    GbcaSkinId.N64_PIKACHU_BLUE -> SkinColors(Color(0xFF2563EB), Color(0xFF1D4ED8), Color(0xFFFACC15), Color(0xFF0E1D44), Color(0xFFFDE047), Color(0xFFEF4444), Color(0xFFFEF9C3), Color(0xFFFACC15), HardwareShellForm.N64_CONSOLE, false, false, "PIKACHU N64 BLUE")
    GbcaSkinId.N64_STORM_AURORA -> SkinColors(Color(0xFF0E1526), Color(0xFF050810), Color(0xFF00E5FF), Color(0xFF070A12), Color(0xFF00E5FF), Color(0xFF22C55E), Color(0xFFE0F2FE), Color(0xFF00E5FF), HardwareShellForm.AURORA, false, false, "STORM N64 AURORA")
    GbcaSkinId.N64_STORM_STYLE -> SkinColors(Color(0xFF18102C), Color(0xFF090612), Color(0xFFA855F7), Color(0xFF0B0714), Color(0xFFEC4899), Color(0xFF38BDF8), Color(0xFFFDF4FF), Color(0xFFEC4899), HardwareShellForm.AURORA, false, false, "STORM STYLE N64")

    GbcaSkinId.N64DD_CHARCOAL -> SkinColors(Color(0xFF242730), Color(0xFF111319), Color(0xFF475569), Color(0xFF0B0D12), Color(0xFFEF4444), Color(0xFF334155), Color(0xFFF8FAFC), Color(0xFFEF4444), HardwareShellForm.N64DD_DRIVE, false, false, "NINTENDO 64DD")
    GbcaSkinId.N64DD_RANDNET_BLUE -> SkinColors(Color(0xFF1E3A8A), Color(0xFF0F172A), Color(0xFF38BDF8), Color(0xFF091124), Color(0xFF38BDF8), Color(0xFF1D4ED8), Color(0xFFE0F2FE), Color(0xFF38BDF8), HardwareShellForm.N64DD_DRIVE, false, false, "64DD RANDNET")
    GbcaSkinId.N64DD_DEV_AMBER -> SkinColors(Color(0xFFD97706), Color(0xFF78350F), Color(0xFFFBBF24), Color(0xFF1C1005), Color(0xFFFDE68A), Color(0xFF92400E), Color(0xFFFEF3C7), Color(0xFFF59E0B), HardwareShellForm.N64DD_DRIVE, false, false, "64DD DEV KIT")
    GbcaSkinId.N64DD_FZERO_RED -> SkinColors(Color(0xFFDC2626), Color(0xFF7F1D1D), Color(0xFFF87171), Color(0xFF1A0808), Color(0xFFFACC15), Color(0xFF991B1B), Color(0xFFFEF2F2), Color(0xFFFACC15), HardwareShellForm.N64DD_DRIVE, false, false, "64DD F-ZERO X")
    GbcaSkinId.N64DD_MARIO_ARTIST -> SkinColors(Color(0xFF6D28D9), Color(0xFF3B0764), Color(0xFFC084FC), Color(0xFF150826), Color(0xFFFACC15), Color(0xFF38BDF8), Color(0xFFFAF5FF), Color(0xFF22C55E), HardwareShellForm.N64DD_DRIVE, false, false, "64DD MARIO ARTIST")
    GbcaSkinId.N64DD_BRUSHED_TITANIUM -> SkinColors(Color(0xFF94A3B8), Color(0xFF475569), Color(0xFFCBD5E1), Color(0xFF0F172A), Color(0xFFE2E8F0), Color(0xFF334155), Color(0xFFF8FAFC), Color(0xFF22C55E), HardwareShellForm.N64DD_DRIVE, false, true, "64DD TITANIUM")
    GbcaSkinId.N64DD_GOLD_EDITION -> SkinColors(Color(0xFFFACC15), Color(0xFFB45309), Color(0xFF78350F), Color(0xFF1F1607), Color(0xFFFEF08A), Color(0xFFD97706), Color(0xFFFEF9C3), Color(0xFF22C55E), HardwareShellForm.N64DD_DRIVE, false, true, "64DD GOLD EDITION")
    GbcaSkinId.N64DD_TRANSPARENT_CRYSTAL -> SkinColors(Color(0xFF93C5FD), Color(0xFF2563EB), Color(0xFF60A5FA), Color(0xFF0B1426), Color(0xFFBAE6FD), Color(0xFF1D4ED8), Color(0xFFEFF6FF), Color(0xFF38BDF8), HardwareShellForm.N64DD_DRIVE, true, false, "64DD CRYSTAL")
    GbcaSkinId.N64DD_STORM_AURORA -> SkinColors(Color(0xFF1A0E1E), Color(0xFF08040A), Color(0xFFEC4899), Color(0xFF0B050E), Color(0xFFEC4899), Color(0xFF00E5FF), Color(0xFFFDF2F8), Color(0xFFEC4899), HardwareShellForm.AURORA, false, false, "STORM 64DD AURORA")
    GbcaSkinId.N64DD_STORM_STYLE -> SkinColors(Color(0xFF13182B), Color(0xFF060810), Color(0xFFEF4444), Color(0xFF0A0D18), Color(0xFFEF4444), Color(0xFFFACC15), Color(0xFFFEF2F2), Color(0xFFEF4444), HardwareShellForm.AURORA, false, false, "STORM STYLE 64DD")

    GbcaSkinId.IQUE_CLASSIC_SLATE -> SkinColors(Color(0xFF334155), Color(0xFF1E293B), Color(0xFF64748B), Color(0xFF0F172A), Color(0xFF10B981), Color(0xFF38BDF8), Color(0xFFF1F5F9), Color(0xFF10B981), HardwareShellForm.IQUE_HANDHELD, false, false, "IQUE PLAYER")
    GbcaSkinId.IQUE_GLACIER_WHITE -> SkinColors(Color(0xFFF1F5F9), Color(0xFFCBD5E1), Color(0xFF94A3B8), Color(0xFF1E293B), Color(0xFF0EA5E9), Color(0xFF64748B), Color(0xFF0F172A), Color(0xFF10B981), HardwareShellForm.IQUE_HANDHELD, false, false, "IQUE GLACIER WHITE")
    GbcaSkinId.IQUE_JADE_EMERALD -> SkinColors(Color(0xFF059669), Color(0xFF064E3B), Color(0xFF34D399), Color(0xFF042419), Color(0xFFA7F3D0), Color(0xFF047857), Color(0xFFECFDF5), Color(0xFF34D399), HardwareShellForm.IQUE_HANDHELD, false, false, "IQUE JADE EMERALD")
    GbcaSkinId.IQUE_CRIMSON_DRAGON -> SkinColors(Color(0xFFB91C1C), Color(0xFF450A0A), Color(0xFFF87171), Color(0xFF1C0606), Color(0xFFFACC15), Color(0xFF7F1D1D), Color(0xFFFEF2F2), Color(0xFFFACC15), HardwareShellForm.IQUE_HANDHELD, false, false, "IQUE CRIMSON DRAGON")
    GbcaSkinId.IQUE_COBALT_BLUE -> SkinColors(Color(0xFF2563EB), Color(0xFF1E3A8A), Color(0xFF60A5FA), Color(0xFF0A1432), Color(0xFF93C5FD), Color(0xFF1D4ED8), Color(0xFFEFF6FF), Color(0xFF38BDF8), HardwareShellForm.IQUE_HANDHELD, false, false, "IQUE COBALT BLUE")
    GbcaSkinId.IQUE_CARBON_PRO -> SkinColors(Color(0xFF27272A), Color(0xFF09090B), Color(0xFF52525B), Color(0xFF050507), Color(0xFF22C55E), Color(0xFF3F3F46), Color(0xFFFAFAFA), Color(0xFF22C55E), HardwareShellForm.IQUE_HANDHELD, false, true, "IQUE CARBON PRO")
    GbcaSkinId.IQUE_GOLD_EDITION -> SkinColors(Color(0xFFFDE047), Color(0xFFB45309), Color(0xFF78350F), Color(0xFF1D1305), Color(0xFFFEF08A), Color(0xFFD97706), Color(0xFFFEF9C3), Color(0xFF22C55E), HardwareShellForm.IQUE_HANDHELD, false, true, "IQUE GOLD EDITION")
    GbcaSkinId.IQUE_TRANSPARENT_CRYSTAL -> SkinColors(Color(0xFF6EE7B7), Color(0xFF059669), Color(0xFF34D399), Color(0xFF062018), Color(0xFFA7F3D0), Color(0xFF047857), Color(0xFFECFDF5), Color(0xFF34D399), HardwareShellForm.IQUE_HANDHELD, true, false, "IQUE CRYSTAL")
    GbcaSkinId.IQUE_STORM_AURORA -> SkinColors(Color(0xFF0A1D18), Color(0xFF040B09), Color(0xFF00E5FF), Color(0xFF06100E), Color(0xFF10B981), Color(0xFF00E5FF), Color(0xFFECFDF5), Color(0xFF00E5FF), HardwareShellForm.AURORA, false, false, "STORM IQUE AURORA")
    GbcaSkinId.IQUE_STORM_STYLE -> SkinColors(Color(0xFF121526), Color(0xFF060810), Color(0xFF22C55E), Color(0xFF090B14), Color(0xFF22C55E), Color(0xFFA855F7), Color(0xFFF0FDF4), Color(0xFF22C55E), HardwareShellForm.AURORA, false, false, "STORM STYLE IQUE")

    GbcaSkinId.ALECK64_ARCADE_RED -> SkinColors(Color(0xFFDC2626), Color(0xFF7F1D1D), Color(0xFF1E293B), Color(0xFF0F1318), Color(0xFFFACC15), Color(0xFF991B1B), Color(0xFFFEF2F2), Color(0xFFFACC15), HardwareShellForm.ARCADE_CAB, false, false, "SETA ALECK 64")
    GbcaSkinId.ALECK64_CYBER_NAVY -> SkinColors(Color(0xFF1E3A8A), Color(0xFF0F172A), Color(0xFF38BDF8), Color(0xFF090D16), Color(0xFF60A5FA), Color(0xFF1D4ED8), Color(0xFFE0F2FE), Color(0xFF38BDF8), HardwareShellForm.ARCADE_CAB, false, false, "ALECK 64 CYBER NAVY")
    GbcaSkinId.ALECK64_NEO_STEEL -> SkinColors(Color(0xFF94A3B8), Color(0xFF475569), Color(0xFF1E293B), Color(0xFF0F172A), Color(0xFFE2E8F0), Color(0xFF334155), Color(0xFFF8FAFC), Color(0xFF22C55E), HardwareShellForm.ARCADE_CAB, false, true, "ALECK 64 NEO STEEL")
    GbcaSkinId.ALECK64_AMBER_CRT -> SkinColors(Color(0xFF92400E), Color(0xFF451A03), Color(0xFFD97706), Color(0xFF1A0B04), Color(0xFFFBBF24), Color(0xFF78350F), Color(0xFFFEF3C7), Color(0xFFF59E0B), HardwareShellForm.ARCADE_CAB, false, false, "ALECK 64 AMBER CRT")
    GbcaSkinId.ALECK64_EMERALD_CAB -> SkinColors(Color(0xFF14532D), Color(0xFF052E16), Color(0xFF22C55E), Color(0xFF071A0E), Color(0xFF86EFAC), Color(0xFF16A34A), Color(0xFFF0FDF4), Color(0xFF22C55E), HardwareShellForm.ARCADE_CAB, false, false, "ALECK 64 EMERALD")
    GbcaSkinId.ALECK64_MIDNIGHT_BLACK -> SkinColors(Color(0xFF1F242D), Color(0xFF090B10), Color(0xFF475569), Color(0xFF07090D), Color(0xFFF59E0B), Color(0xFF334155), Color(0xFFF8FAFC), Color(0xFFF59E0B), HardwareShellForm.ARCADE_CAB, false, false, "ALECK 64 MIDNIGHT")
    GbcaSkinId.ALECK64_GOLD_EDITION -> SkinColors(Color(0xFFFACC15), Color(0xFFA16207), Color(0xFF422006), Color(0xFF1C1004), Color(0xFFFEF08A), Color(0xFF854D0E), Color(0xFFFEF9C3), Color(0xFFFACC15), HardwareShellForm.ARCADE_CAB, false, true, "ALECK 64 GOLD")
    GbcaSkinId.ALECK64_TRANSPARENT_CRYSTAL -> SkinColors(Color(0xFF67E8F9), Color(0xFF0891B2), Color(0xFF22D3EE), Color(0xFF082026), Color(0xFFA5F3FC), Color(0xFF0E7490), Color(0xFFECFEFF), Color(0xFF22D3EE), HardwareShellForm.ARCADE_CAB, true, false, "ALECK 64 CRYSTAL")
    GbcaSkinId.ALECK64_STORM_AURORA -> SkinColors(Color(0xFF1A0E1E), Color(0xFF08040A), Color(0xFFF59E0B), Color(0xFF0B050E), Color(0xFFF59E0B), Color(0xFF00E5FF), Color(0xFFFEF3C7), Color(0xFFF59E0B), HardwareShellForm.AURORA, false, false, "STORM ALECK 64 AURORA")
    GbcaSkinId.ALECK64_STORM_STYLE -> SkinColors(Color(0xFF13182B), Color(0xFF060810), Color(0xFF38BDF8), Color(0xFF0A0D18), Color(0xFF38BDF8), Color(0xFFEC4899), Color(0xFFF0F9FF), Color(0xFF38BDF8), HardwareShellForm.AURORA, false, false, "STORM STYLE ALECK 64")

    GbcaSkinId.NONE -> SkinColors(Color.Black, Color.Black, Color.Black, Color.Black, Color.Black, Color.Black, Color.White, Color.Green, HardwareShellForm.N64_CONSOLE, false, false, "")
}

fun computeGameViewportRect(
    containerW: Int,
    containerH: Int,
    nativeW: Int,
    nativeH: Int,
    skinId: GbcaSkinId,
    aspectMode: Int,
    customScreen: ScreenRectConfig? = null,
    safeLeftPx: Float = 0f,
    safeTopPx: Float = 0f,
    safeRightPx: Float = 0f,
    safeBottomPx: Float = 0f,
): Rect {
    val rotated = customScreen != null && (customScreen.rotationDeg == 90 || customScreen.rotationDeg == 270)
    val srcW = (if (rotated) nativeH else nativeW).coerceAtLeast(64).toFloat()
    val srcH = (if (rotated) nativeW else nativeH).coerceAtLeast(64).toFloat()
    // Authentic NES 4:3 DAR when aspectMode == 0
    val srcAspect = if ((customScreen?.aspectMode ?: aspectMode) == 0) (4f / 3f) else (srcW / srcH)
    val cw = (containerW.toFloat() - safeLeftPx - safeRightPx).coerceAtLeast(64f)
    val ch = (containerH.toFloat() - safeTopPx - safeBottomPx).coerceAtLeast(64f)
    val originX = safeLeftPx
    val originY = safeTopPx
    val isLandscape = containerW > containerH

    if (customScreen != null && (customScreen.useCustom || customScreen.screenPreset == 4)) {
        val boxW = cw * customScreen.widthFraction.coerceIn(0.20f, 1.0f)
        val boxH = ch * customScreen.heightFraction.coerceIn(0.20f, 1.0f)
        var targetW: Float
        var targetH: Float
        when (customScreen.aspectMode) {
            2, 3 -> {
                targetW = boxW
                targetH = boxH
            }
            1 -> {
                val intScale = minOf((boxW / srcW).toInt(), (boxH / srcH).toInt()).coerceAtLeast(1)
                targetW = srcW * intScale
                targetH = srcH * intScale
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
        val cx = cw * customScreen.centerX.coerceIn(0.05f, 0.95f)
        val cy = ch * customScreen.centerY.coerceIn(0.05f, 0.95f)
        val left = originX + (cx - targetW / 2f).coerceIn(0f, (cw - targetW).coerceAtLeast(0f))
        val top = originY + (cy - targetH / 2f).coerceIn(0f, (ch - targetH).coerceAtLeast(0f))
        return Rect(left, top, left + targetW, top + targetH)
    }

    val preset = customScreen?.screenPreset ?: 0
    val effAspect = customScreen?.aspectMode ?: aspectMode

    if (preset == 2 || (skinId == GbcaSkinId.NONE && effAspect == 2)) {
        return Rect(0f, 0f, containerW.toFloat().coerceAtLeast(1f), containerH.toFloat().coerceAtLeast(1f))
    }

    if (preset == 1) {
        val maxFitW = if (isLandscape) containerW.toFloat().coerceAtLeast(64f) else cw * 0.96f
        val maxFitH = if (isLandscape) containerH.toFloat().coerceAtLeast(64f) else ch * 0.44f
        var targetW: Float
        var targetH: Float
        if (maxFitW / maxFitH > srcAspect) {
            targetH = maxFitH
            targetW = targetH * srcAspect
        } else {
            targetW = maxFitW
            targetH = targetW / srcAspect
        }
        if (effAspect == 1) {
            val intScale = minOf((targetW / srcW).toInt(), (targetH / srcH).toInt()).coerceAtLeast(1)
            targetW = srcW * intScale
            targetH = srcH * intScale
        }
        val left = if (isLandscape) (containerW.toFloat() - targetW) / 2f else originX + (cw - targetW) / 2f
        val top = if (isLandscape) (containerH.toFloat() - targetH) / 2f else originY + (ch * 0.105f).coerceAtMost((ch - targetH) / 2f)
        return Rect(left, top, left + targetW, top + targetH)
    }

    if (skinId == GbcaSkinId.NONE) {
        val availW = if (isLandscape) containerW.toFloat().coerceAtLeast(64f) else cw * 0.94f
        val availH = if (isLandscape) containerH.toFloat().coerceAtLeast(64f) else ch * 0.43f
        var targetW: Float
        var targetH: Float
        if (availW / availH > srcAspect) {
            targetH = availH
            targetW = targetH * srcAspect
        } else {
            targetW = availW
            targetH = targetW / srcAspect
        }
        if (effAspect == 1) {
            val intScale = minOf((targetW / srcW).toInt(), (targetH / srcH).toInt()).coerceAtLeast(1)
            targetW = srcW * intScale
            targetH = srcH * intScale
        }
        val left = if (isLandscape) (containerW.toFloat() - targetW) / 2f else originX + (cw - targetW) / 2f
        val top = if (isLandscape) (containerH.toFloat() - targetH) / 2f else originY + (ch * 0.095f).coerceAtLeast(24f)
        return Rect(left, top, left + targetW, top + targetH)
    }

    if (preset == 3) {
        val maxIntW = cw * (if (isLandscape) 0.64f else 0.94f)
        val maxIntH = ch * (if (isLandscape) 0.88f else 0.45f)
        val intScale = minOf((maxIntW / srcW).toInt(), (maxIntH / srcH).toInt()).coerceAtLeast(1)
        val targetW = srcW * intScale
        val targetH = srcH * intScale
        val left = originX + (cw - targetW) / 2f
        val top = originY + if (isLandscape) (ch - targetH) / 2f else (ch * 0.115f).coerceAtLeast(24f)
        return Rect(left, top, left + targetW, top + targetH)
    }

    val availW = cw * (if (isLandscape) 0.58f else 0.78f)
    val availH = ch * (if (isLandscape) 0.74f else 0.41f)
    var targetW: Float
    var targetH: Float
    if (availW / availH > srcAspect) {
        targetH = availH
        targetW = targetH * srcAspect
    } else {
        targetW = availW
        targetH = targetW / srcAspect
    }
    if (effAspect == 1) {
        val intScale = minOf((targetW / srcW).toInt(), (targetH / srcH).toInt()).coerceAtLeast(1)
        targetW = srcW * intScale
        targetH = srcH * intScale
    }
    val left = originX + (cw - targetW) / 2f
    val top = originY + if (isLandscape) (ch - targetH) / 2f else (ch * 0.125f).coerceAtLeast(28f)
    return Rect(left, top, left + targetW, top + targetH)
}

@Composable
fun ConsoleSkinOverlayView(
    skinId: GbcaSkinId,
    screenRect: Rect,
    dimmingPercent: Int = 100,
    modifier: Modifier = Modifier,
) {
    if (skinId == GbcaSkinId.NONE) return
    val palette = remember(skinId) { resolvePalette(skinId) }
    val dimFactor = (dimmingPercent.coerceIn(30, 100) / 100f)
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val wInt = constraints.maxWidth
        val hInt = constraints.maxHeight
        if (wInt <= 1 || hInt <= 1) return@BoxWithConstraints

        var cachedBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
        var renderedW by remember { mutableIntStateOf(0) }
        var renderedH by remember { mutableIntStateOf(0) }

        LaunchedEffect(wInt, hInt, skinId, screenRect, dimmingPercent) {
            if (renderedW != 0 && (renderedW != wInt || renderedH != hInt)) {
                kotlinx.coroutines.delay(45L)
            }
            val built = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                val imageBitmap = ImageBitmap(wInt, hInt, ImageBitmapConfig.Argb8888)
                val offscreenCanvas = ComposeCanvas(imageBitmap)
                val drawScope = CanvasDrawScope()
                drawScope.draw(
                    density = density,
                    layoutDirection = layoutDirection,
                    canvas = offscreenCanvas,
                    size = Size(wInt.toFloat(), hInt.toFloat()),
                ) {
                    val w = size.width
                    val h = size.height
                    val holePath = Path().apply {
                        addRoundRect(RoundRect(rect = screenRect, cornerRadius = CornerRadius(6f, 6f)))
                    }
                    clipPath(holePath, clipOp = ClipOp.Difference) {
                        drawConsoleHardwareChassis(w, h, screenRect, palette, dimFactor)
                    }
                    drawRoundRect(
                        color = Color.Black.copy(alpha = 0.85f),
                        topLeft = Offset(screenRect.left - 2.5f, screenRect.top - 2.5f),
                        size = Size(screenRect.width + 5f, screenRect.height + 5f),
                        cornerRadius = CornerRadius(8f, 8f),
                        style = Stroke(width = 3.5f),
                    )
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.14f * dimFactor),
                        topLeft = Offset(screenRect.left - 4f, screenRect.top - 4f),
                        size = Size(screenRect.width + 8f, screenRect.height + 8f),
                        cornerRadius = CornerRadius(10f, 10f),
                        style = Stroke(width = 1.2f),
                    )
                }
                imageBitmap.prepareToDraw()
                imageBitmap
            }
            cachedBitmap = built
            renderedW = wInt
            renderedH = hInt
        }

        val activeBmp = cachedBitmap
        if (activeBmp != null) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val dw = size.width.roundToInt().coerceAtLeast(1)
                val dh = size.height.roundToInt().coerceAtLeast(1)
                if (activeBmp.width == dw && activeBmp.height == dh) {
                    drawImage(activeBmp)
                } else {
                    drawImage(activeBmp, dstSize = IntSize(dw, dh))
                }
            }
        }
    }
}

private fun DrawScope.drawConsoleHardwareChassis(
    w: Float,
    h: Float,
    screenRect: Rect,
    p: SkinColors,
    dim: Float,
) {
    drawRect(
        brush = Brush.verticalGradient(listOf(p.bodyTop.scaleRgb(dim), p.bodyBottom.scaleRgb(dim))),
        size = Size(w, h),
    )
    drawRect(
        brush = Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = (if (p.metallic) 0.28f else 0.14f) * dim),
                Color.Transparent,
                Color.Black.copy(alpha = 0.26f),
            ),
            start = Offset(0f, 0f),
            end = Offset(w, h),
        ),
        size = Size(w, h),
    )
    if (p.metallic) {
        for (i in 0 until 24) {
            val y = (h / 24f) * i
            drawLine(
                color = Color.White.copy(alpha = (if (i % 3 == 0) 0.055f else 0.025f) * dim),
                start = Offset(0f, y),
                end = Offset(w, y),
                strokeWidth = 1.4f,
            )
        }
    }
    if (p.translucent) {
        val traceCol = Color(0xFFD4AF37).copy(alpha = 0.16f * dim)
        drawRoundRect(
            color = Color(0xFF0A241A).copy(alpha = 0.20f * dim),
            topLeft = Offset(w * 0.07f, h * 0.06f),
            size = Size(w * 0.86f, h * 0.88f),
            cornerRadius = CornerRadius(16f, 16f),
        )
        for (i in 1..6) {
            val y = h * (0.12f * i)
            drawLine(traceCol, Offset(w * 0.10f, y), Offset(w * 0.90f, y), 1.4f)
        }
    }

    // Outer 3D molded bevel
    val edgeInset = (minOf(w, h) * 0.018f).coerceIn(4f, 12f)
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.30f * dim), Color.Black.copy(alpha = 0.38f))),
        topLeft = Offset(edgeInset, edgeInset),
        size = Size(w - edgeInset * 2f, h - edgeInset * 2f),
        cornerRadius = CornerRadius(24f, 24f),
        style = Stroke(width = 2.4f),
    )

    // Form-specific 3D hardware sculpting
    when (p.form) {
        HardwareShellForm.N64_CONSOLE, HardwareShellForm.N64DD_DRIVE -> {
            val stripeW = (w * 0.14f).coerceIn(28f, 68f)
            drawRect(
                color = Color(0xFF1A1D24).copy(alpha = 0.65f * dim),
                topLeft = Offset(w * 0.10f, 0f),
                size = Size(stripeW, h),
            )
            for (i in 0..5) {
                val vy = h * 0.03f + i * 7f
                drawLine(Color.Black.copy(alpha = 0.5f), Offset(w * 0.115f, vy), Offset(w * 0.10f + stripeW - 6f, vy), 2.5f)
            }
        }
        HardwareShellForm.IQUE_HANDHELD -> {
            drawRect(
                color = p.secondaryTrim.copy(alpha = 0.30f * dim),
                topLeft = Offset(0f, 0f),
                size = Size(w, (h * 0.055f).coerceIn(14f, 34f)),
            )
            drawLine(p.accent.copy(alpha = 0.78f * dim), Offset(0f, (h * 0.055f).coerceIn(14f, 34f)), Offset(w, (h * 0.055f).coerceIn(14f, 34f)), 2.2f)
        }
        HardwareShellForm.ARCADE_CAB -> {
            drawLine(p.accent.copy(alpha = 0.55f * dim), Offset(w * 0.04f, 0f), Offset(w * 0.04f, h), 3.0f)
            drawLine(p.accent.copy(alpha = 0.55f * dim), Offset(w * 0.96f, 0f), Offset(w * 0.96f, h), 3.0f)
        }
        HardwareShellForm.AURORA -> {
            drawLine(p.accent.copy(alpha = 0.85f * dim), Offset(w * 0.06f, h * 0.02f), Offset(w * 0.94f, h * 0.02f), 2.5f)
            drawLine(p.secondaryTrim.copy(alpha = 0.72f * dim), Offset(w * 0.06f, h * 0.98f), Offset(w * 0.94f, h * 0.98f), 2.5f)
        }
    }

    // Recessed CRT / Monitor Bezel Frame
    val padX = (screenRect.width * 0.095f).coerceIn(14f, 44f)
    val padTop = (screenRect.height * 0.11f).coerceIn(14f, 36f)
    val padBot = (screenRect.height * 0.16f).coerceIn(18f, 50f)
    val bezelRect = Rect(
        left = (screenRect.left - padX).coerceAtLeast(6f),
        top = (screenRect.top - padTop).coerceAtLeast(6f),
        right = (screenRect.right + padX).coerceAtMost(w - 6f),
        bottom = (screenRect.bottom + padBot).coerceAtMost(h - 6f),
    )

    drawRoundRect(
        color = Color.Black.copy(alpha = 0.48f),
        topLeft = Offset(bezelRect.left - 2f, bezelRect.top - 1f),
        size = Size(bezelRect.width + 4f, bezelRect.height + 5f),
        cornerRadius = CornerRadius(18f, 18f),
    )
    drawRoundRect(
        brush = Brush.verticalGradient(
            listOf(p.bezelInner.scaleRgb(dim * 1.15f), p.bezelInner.scaleRgb(dim * 0.85f)),
            startY = bezelRect.top,
            endY = bezelRect.bottom,
        ),
        topLeft = Offset(bezelRect.left, bezelRect.top),
        size = Size(bezelRect.width, bezelRect.height),
        cornerRadius = CornerRadius(16f, 16f),
    )
    drawRoundRect(
        color = (if (p.form == HardwareShellForm.AURORA) p.accent else p.bezelOuter).copy(alpha = 0.72f * dim),
        topLeft = Offset(bezelRect.left, bezelRect.top),
        size = Size(bezelRect.width, bezelRect.height),
        cornerRadius = CornerRadius(16f, 16f),
        style = Stroke(width = if (p.form == HardwareShellForm.AURORA) 2.8f else 2.0f),
    )

    // Power LED
    val ledCenter = Offset(bezelRect.left + padX * 0.45f, screenRect.top + screenRect.height * 0.34f)
    drawCircle(p.powerLed.copy(alpha = 0.34f), 9.5f, ledCenter)
    drawCircle(p.powerLed, 4.2f, ledCenter)
    drawCircle(Color.White.copy(alpha = 0.65f), 1.4f, Offset(ledCenter.x - 1f, ledCenter.y - 1f))

    // Bottom bezel title
    drawIntoCanvas { canvas ->
        val fontSize = (padBot * 0.40f).coerceIn(9f, 20f)
        val baseY = screenRect.bottom + padBot * 0.68f
        val paint = Paint().apply {
            isAntiAlias = true
            color = p.brandText.copy(alpha = 0.90f * dim).toArgb()
            textAlign = Paint.Align.CENTER
            textSize = fontSize
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD_ITALIC)
            letterSpacing = 0.08f
        }
        canvas.nativeCanvas.drawText(p.title, bezelRect.center.x, baseY, paint)
    }
}

private fun Color.scaleRgb(factor: Float): Color {
    val f = factor.coerceIn(0f, 1.5f)
    return Color(
        red = (red * f).coerceIn(0f, 1f),
        green = (green * f).coerceIn(0f, 1f),
        blue = (blue * f).coerceIn(0f, 1f),
        alpha = alpha,
    )
}
