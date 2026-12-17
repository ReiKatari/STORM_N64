package com.stormn64.emulator.ui.emulator.overlay

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import com.stormn64.emulator.R
import com.stormn64.emulator.StormN64Application

data class N64ButtonStyle(
    val key: String,
    @StringRes val labelRes: Int,
    val dpadBgTop: Color,
    val dpadBgBottom: Color,
    val dpadBorder: Color,
    val btnATop: Color,
    val btnABottom: Color,
    val btnBTop: Color,
    val btnBBottom: Color,
    val btnCTop: Color = Color(0xFFFACC15),
    val btnCBottom: Color = Color(0xFFCA8A04),
    val startBgTop: Color = Color(0xFFEF4444),
    val startBgBottom: Color = Color(0xFF991B1B),
    val shoulderTop: Color,
    val shoulderBottom: Color,
    val pillBg: Color,
    val labelColor: Color,
    val glow: Color,
) {
    fun localizedLabel(@Suppress("UNUSED_PARAMETER") context: Context): String =
        StormN64Application.appString(labelRes)

    @Composable
    fun localizedLabel(): String = stringResource(labelRes)

    fun contrastLabelFor(topColor: Color): Color =
        if (topColor.luminance() > 0.48f) Color(0xFF111827) else labelColor
}

object ButtonThemeManager {
    val STYLES: List<N64ButtonStyle> = listOf(
        // Authentic Nintendo 64 Charcoal: Blue A, Green B, Matte Yellow C-Pad, Red START, Slate L/R/Z
        N64ButtonStyle(
            key = "n64_charcoal",
            labelRes = R.string.btn_style_dmg_magenta,
            dpadBgTop = Color(0xFF3E424D), dpadBgBottom = Color(0xFF1E2129), dpadBorder = Color(0xFF94A3B8),
            btnATop = Color(0xFF2563EB), btnABottom = Color(0xFF1E3A8A),
            btnBTop = Color(0xFF22C55E), btnBBottom = Color(0xFF15803D),
            btnCTop = Color(0xFFFACC15), btnCBottom = Color(0xFFCA8A04),
            startBgTop = Color(0xFFEF4444), startBgBottom = Color(0xFF991B1B),
            shoulderTop = Color(0xFF64748B), shoulderBottom = Color(0xFF334155),
            pillBg = Color(0xFF475569), labelColor = Color(0xFFF8FAFC), glow = Color(0xFF38BDF8),
        ),
        // Authentic N64 Funtastic Grape: Translucent Violet housing + authentic Blue A, Green B, Yellow C, Red START
        N64ButtonStyle(
            key = "funtastic_grape",
            labelRes = R.string.btn_style_gbc_atomic,
            dpadBgTop = Color(0xFF7E22CE), dpadBgBottom = Color(0xFF3B0764), dpadBorder = Color(0xFFD8B4FE),
            btnATop = Color(0xFF2563EB), btnABottom = Color(0xFF1E3A8A),
            btnBTop = Color(0xFF22C55E), btnBBottom = Color(0xFF15803D),
            btnCTop = Color(0xFFFACC15), btnCBottom = Color(0xFFCA8A04),
            startBgTop = Color(0xFFEF4444), startBgBottom = Color(0xFF991B1B),
            shoulderTop = Color(0xFF6B21A8), shoulderBottom = Color(0xFF3B0764),
            pillBg = Color(0xFF581C87), labelColor = Color(0xFFFAF5FF), glow = Color(0xFFC084FC),
        ),
        // Authentic 64DD Randnet Edition: Matte Charcoal + Crimson Rim, Blue A, Green B, Yellow C, Red START
        N64ButtonStyle(
            key = "dd_randnet",
            labelRes = R.string.btn_style_gba_indigo,
            dpadBgTop = Color(0xFF2E323D), dpadBgBottom = Color(0xFF13151B), dpadBorder = Color(0xFFF43F5E),
            btnATop = Color(0xFF2563EB), btnABottom = Color(0xFF1E3A8A),
            btnBTop = Color(0xFF22C55E), btnBBottom = Color(0xFF15803D),
            btnCTop = Color(0xFFFACC15), btnCBottom = Color(0xFFCA8A04),
            startBgTop = Color(0xFFE11D48), startBgBottom = Color(0xFF881337),
            shoulderTop = Color(0xFF475569), shoulderBottom = Color(0xFF1E293B),
            pillBg = Color(0xFF334155), labelColor = Color(0xFFFFF1F2), glow = Color(0xFFF43F5E),
        ),
        // Authentic N64 Funtastic Ice Blue: Translucent Glacier Blue + Blue A, Green B, Yellow C, Red START
        N64ButtonStyle(
            key = "funtastic_ice",
            labelRes = R.string.btn_style_gba_glacier,
            dpadBgTop = Color(0xFF38BDF8), dpadBgBottom = Color(0xFF0369A1), dpadBorder = Color(0xFFBAE6FD),
            btnATop = Color(0xFF2563EB), btnABottom = Color(0xFF1E3A8A),
            btnBTop = Color(0xFF22C55E), btnBBottom = Color(0xFF15803D),
            btnCTop = Color(0xFFFACC15), btnCBottom = Color(0xFFCA8A04),
            startBgTop = Color(0xFFEF4444), startBgBottom = Color(0xFF991B1B),
            shoulderTop = Color(0xFF0284C7), shoulderBottom = Color(0xFF0C4A6E),
            pillBg = Color(0xFF075985), labelColor = Color(0xFFF0F9FF), glow = Color(0xFF38BDF8),
        ),
        // Authentic Nintendo iQue Player Monoblock (ique_player): Jade/Slate monoblock chassis
        N64ButtonStyle(
            key = "ique_player",
            labelRes = R.string.btn_style_gbasp_cobalt,
            dpadBgTop = Color(0xFF0F766E), dpadBgBottom = Color(0xFF0B2928), dpadBorder = Color(0xFF5EEAD4),
            btnATop = Color(0xFF2563EB), btnABottom = Color(0xFF1E3A8A),
            btnBTop = Color(0xFF22C55E), btnBBottom = Color(0xFF15803D),
            btnCTop = Color(0xFFFACC15), btnCBottom = Color(0xFFCA8A04),
            startBgTop = Color(0xFFE11D48), startBgBottom = Color(0xFF881337),
            shoulderTop = Color(0xFF334155), shoulderBottom = Color(0xFF1E293B),
            pillBg = Color(0xFF134E4A), labelColor = Color(0xFFF0FDFA), glow = Color(0xFF2DD4BF),
        ),
        // Authentic Seta Aleck 64 Arcade Cabinet: Dark Brushed Steel + Arcade Amber/Gold Trim
        N64ButtonStyle(
            key = "aleck64_arcade",
            labelRes = R.string.btn_style_micro_famicom,
            dpadBgTop = Color(0xFF272B36), dpadBgBottom = Color(0xFF11131A), dpadBorder = Color(0xFFFACC15),
            btnATop = Color(0xFF2563EB), btnABottom = Color(0xFF1E3A8A),
            btnBTop = Color(0xFF22C55E), btnBBottom = Color(0xFF15803D),
            btnCTop = Color(0xFFF59E0B), btnCBottom = Color(0xFFB45309),
            startBgTop = Color(0xFFEF4444), startBgBottom = Color(0xFF991B1B),
            shoulderTop = Color(0xFF3F3F46), shoulderBottom = Color(0xFF18181B),
            pillBg = Color(0xFF1F2937), labelColor = Color(0xFFFEF9C3), glow = Color(0xFFFACC15),
        ),
        N64ButtonStyle(
            key = "storm_neon",
            labelRes = R.string.btn_style_storm_neon,
            dpadBgTop = Color(0xFF151E2E), dpadBgBottom = Color(0xFF090D16), dpadBorder = Color(0xFF00E5FF),
            btnATop = Color(0xFF00E5FF), btnABottom = Color(0xFF0284C7),
            btnBTop = Color(0xFFA855F7), btnBBottom = Color(0xFF6B21A8),
            btnCTop = Color(0xFFFACC15), btnCBottom = Color(0xFFCA8A04),
            startBgTop = Color(0xFFEF4444), startBgBottom = Color(0xFF991B1B),
            shoulderTop = Color(0xFF1E293B), shoulderBottom = Color(0xFF0F172A),
            pillBg = Color(0xFF111827), labelColor = Color.White, glow = Color(0xFF00E5FF),
        ),
        N64ButtonStyle(
            key = "matte_dark",
            labelRes = R.string.btn_style_matte_dark,
            dpadBgTop = Color(0xFF27272A), dpadBgBottom = Color(0xFF18181B), dpadBorder = Color(0xFF52525B),
            btnATop = Color(0xFF3F3F46), btnABottom = Color(0xFF18181B),
            btnBTop = Color(0xFF52525B), btnBBottom = Color(0xFF27272A),
            btnCTop = Color(0xFF71717A), btnCBottom = Color(0xFF3F3F46),
            startBgTop = Color(0xFFDC2626), startBgBottom = Color(0xFF7F1D1D),
            shoulderTop = Color(0xFF27272A), shoulderBottom = Color(0xFF18181B),
            pillBg = Color(0xFF18181B), labelColor = Color(0xFFF4F4F5), glow = Color(0xFF71717A),
        ),
        N64ButtonStyle(
            key = "crystal_glass",
            labelRes = R.string.btn_style_crystal_glass,
            dpadBgTop = Color(0x99334155), dpadBgBottom = Color(0x660F172A), dpadBorder = Color(0xCCBAE6FD),
            btnATop = Color(0xAA38BDF8), btnABottom = Color(0x880284C7),
            btnBTop = Color(0xAA4ADE80), btnBBottom = Color(0x8815803D),
            btnCTop = Color(0xCCFDE047), btnCBottom = Color(0x99CA8A04),
            startBgTop = Color(0xCCFB7185), startBgBottom = Color(0x88BE123C),
            shoulderTop = Color(0x99475569), shoulderBottom = Color(0x661E293B),
            pillBg = Color(0x881E293B), labelColor = Color(0xFFE0F2FE), glow = Color(0xFF7DD3FC),
        ),
        N64ButtonStyle(
            key = "cyberpunk",
            labelRes = R.string.btn_style_cyberpunk,
            dpadBgTop = Color(0xFF2E1065), dpadBgBottom = Color(0xFF090612), dpadBorder = Color(0xFFFF007F),
            btnATop = Color(0xFF22D3EE), btnABottom = Color(0xFF0E7490),
            btnBTop = Color(0xFFFF007F), btnBBottom = Color(0xFF881337),
            btnCTop = Color(0xFFFACC15), btnCBottom = Color(0xFFA16207),
            startBgTop = Color(0xFFFF007F), startBgBottom = Color(0xFF881337),
            shoulderTop = Color(0xFF1E1B4B), shoulderBottom = Color(0xFF0F172A),
            pillBg = Color(0xFF1E1638), labelColor = Color(0xFFFDF2F8), glow = Color(0xFFFF007F),
        ),
        N64ButtonStyle(
            key = "sakura",
            labelRes = R.string.btn_style_sakura,
            dpadBgTop = Color(0xFFFBCFE8), dpadBgBottom = Color(0xFFEC4899), dpadBorder = Color(0xFFBE123C),
            btnATop = Color(0xFF38BDF8), btnABottom = Color(0xFF0284C7),
            btnBTop = Color(0xFFF472B6), btnBBottom = Color(0xFF9D174D),
            btnCTop = Color(0xFFFDE047), btnCBottom = Color(0xFFD97706),
            startBgTop = Color(0xFFFB7185), startBgBottom = Color(0xFFBE123C),
            shoulderTop = Color(0xFFF9A8D4), shoulderBottom = Color(0xFFDB2777),
            pillBg = Color(0xFF881337), labelColor = Color.White, glow = Color(0xFFF472B6),
        ),
        N64ButtonStyle(
            key = "solar",
            labelRes = R.string.btn_style_solar_amber,
            dpadBgTop = Color(0xFF451A03), dpadBgBottom = Color(0xFF1C0A00), dpadBorder = Color(0xFFF59E0B),
            btnATop = Color(0xFF38BDF8), btnABottom = Color(0xFF0369A1),
            btnBTop = Color(0xFF4ADE80), btnBBottom = Color(0xFF15803D),
            btnCTop = Color(0xFFFBBF24), btnCBottom = Color(0xFFB45309),
            startBgTop = Color(0xFFFB923C), startBgBottom = Color(0xFFC2410C),
            shoulderTop = Color(0xFF78350F), shoulderBottom = Color(0xFF451A03),
            pillBg = Color(0xFF451A03), labelColor = Color(0xFFFFFBEB), glow = Color(0xFFF59E0B),
        ),
        N64ButtonStyle(
            key = "matrix",
            labelRes = R.string.btn_style_matrix,
            dpadBgTop = Color(0xFF064E3B), dpadBgBottom = Color(0xFF022C22), dpadBorder = Color(0xFF00FF66),
            btnATop = Color(0xFF10B981), btnABottom = Color(0xFF064E3B),
            btnBTop = Color(0xFF34D399), btnBBottom = Color(0xFF047857),
            btnCTop = Color(0xFFA3E635), btnCBottom = Color(0xFF4D7C0F),
            startBgTop = Color(0xFF059669), startBgBottom = Color(0xFF064E3B),
            shoulderTop = Color(0xFF065F46), shoulderBottom = Color(0xFF022C22),
            pillBg = Color(0xFF022C22), labelColor = Color(0xFFE6FFF0), glow = Color(0xFF00FF66),
        ),
        N64ButtonStyle(
            key = "aurora_glass",
            labelRes = R.string.btn_style_aurora_glass,
            dpadBgTop = Color(0xAA0F172A), dpadBgBottom = Color(0x881E1B4B), dpadBorder = Color(0xFF2DD4BF),
            btnATop = Color(0xCC2DD4BF), btnABottom = Color(0xAA0D9488),
            btnBTop = Color(0xCCA855F7), btnBBottom = Color(0xAA6D28D9),
            btnCTop = Color(0xCCFACC15), btnCBottom = Color(0xAACA8A04),
            startBgTop = Color(0xCCFB7185), startBgBottom = Color(0xAA9F1239),
            shoulderTop = Color(0xAA1E293B), shoulderBottom = Color(0x880F172A),
            pillBg = Color(0x991E1B4B), labelColor = Color.White, glow = Color(0xFF2DD4BF),
        ),
        N64ButtonStyle(
            key = "gbs_studio_cyan",
            labelRes = R.string.btn_style_gbs_studio_cyan,
            dpadBgTop = Color(0xFF1E293B), dpadBgBottom = Color(0xFF0F172A), dpadBorder = Color(0xFF06B6D4),
            btnATop = Color(0xFF06B6D4), btnABottom = Color(0xFF0E7490),
            btnBTop = Color(0xFFEC4899), btnBBottom = Color(0xFF9D174D),
            btnCTop = Color(0xFFFACC15), btnCBottom = Color(0xFFCA8A04),
            startBgTop = Color(0xFFEF4444), startBgBottom = Color(0xFF991B1B),
            shoulderTop = Color(0xFF334155), shoulderBottom = Color(0xFF1E293B),
            pillBg = Color(0xFF162032), labelColor = Color.White, glow = Color(0xFF22D3EE),
        ),
        N64ButtonStyle(
            key = "pm_wooper_blue",
            labelRes = R.string.btn_style_pm_wooper_blue,
            dpadBgTop = Color(0xFF38BDF8), dpadBgBottom = Color(0xFF0369A1), dpadBorder = Color(0xFFBAE6FD),
            btnATop = Color(0xFF0284C7), btnABottom = Color(0xFF075985),
            btnBTop = Color(0xFFFACC15), btnBBottom = Color(0xFFCA8A04),
            btnCTop = Color(0xFFFB7185), btnCBottom = Color(0xFFBE123C),
            startBgTop = Color(0xFFEF4444), startBgBottom = Color(0xFF991B1B),
            shoulderTop = Color(0xFF0EA5E9), shoulderBottom = Color(0xFF0369A1),
            pillBg = Color(0xFF0C4A6E), labelColor = Color(0xFFF8FAFC), glow = Color(0xFF38BDF8),
        ),
        N64ButtonStyle(
            key = "pm_chikorita_leaf",
            labelRes = R.string.btn_style_pm_chikorita_leaf,
            dpadBgTop = Color(0xFF4ADE80), dpadBgBottom = Color(0xFF15803D), dpadBorder = Color(0xFFBBF7D0),
            btnATop = Color(0xFF22C55E), btnABottom = Color(0xFF166534),
            btnBTop = Color(0xFFA3E635), btnBBottom = Color(0xFF4D7C0F),
            btnCTop = Color(0xFFFACC15), btnCBottom = Color(0xFFCA8A04),
            startBgTop = Color(0xFFEF4444), startBgBottom = Color(0xFF991B1B),
            shoulderTop = Color(0xFF86EFAC), shoulderBottom = Color(0xFF15803D),
            pillBg = Color(0xFF14532D), labelColor = Color(0xFFF0FDF4), glow = Color(0xFF4ADE80),
        ),
        N64ButtonStyle(
            key = "pocket_minimal_black",
            labelRes = R.string.btn_style_pocket_minimal_black,
            dpadBgTop = Color(0xFF272A34), dpadBgBottom = Color(0xFF111318), dpadBorder = Color(0xFF64748B),
            btnATop = Color(0xFF334155), btnABottom = Color(0xFF0F172A),
            btnBTop = Color(0xFF475569), btnBBottom = Color(0xFF1E293B),
            btnCTop = Color(0xFFFACC15), btnCBottom = Color(0xFFCA8A04),
            startBgTop = Color(0xFFEF4444), startBgBottom = Color(0xFF991B1B),
            shoulderTop = Color(0xFF1E293B), shoulderBottom = Color(0xFF090B10),
            pillBg = Color(0xFF141720), labelColor = Color(0xFFF8FAFC), glow = Color(0xFF94A3B8),
        ),
        N64ButtonStyle(
            key = "pocket_smoked_glass",
            labelRes = R.string.btn_style_pocket_smoked_glass,
            dpadBgTop = Color(0xAA334155), dpadBgBottom = Color(0x770F172A), dpadBorder = Color(0xFFCBD5E1),
            btnATop = Color(0xBB38BDF8), btnABottom = Color(0x880369A1),
            btnBTop = Color(0xBB4ADE80), btnBBottom = Color(0x8815803D),
            btnCTop = Color(0xCCFACC15), btnCBottom = Color(0x99CA8A04),
            startBgTop = Color(0xCCEF4444), startBgBottom = Color(0x88991B1B),
            shoulderTop = Color(0xAA334155), shoulderBottom = Color(0x771E293B),
            pillBg = Color(0x991E293B), labelColor = Color(0xFFF1F5F9), glow = Color(0xFFE2E8F0),
        ),
    )

    fun resolve(key: String?): N64ButtonStyle {
        val norm = when (key?.lowercase()) {
            "ique_jade" -> "ique_player"
            "n64_funtastic" -> "funtastic_grape"
            else -> key
        }
        return STYLES.firstOrNull { it.key.equals(norm, ignoreCase = true) } ?: STYLES[0]
    }
}
