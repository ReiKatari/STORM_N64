package com.stormn64.emulator.ui.emulator.overlay

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import com.stormn64.emulator.R
import com.stormn64.emulator.StormN64Application

data class GbcaButtonStyle(
    val key: String,
    @StringRes val labelRes: Int,
    val dpadBgTop: Color,
    val dpadBgBottom: Color,
    val dpadBorder: Color,
    val btnATop: Color,
    val btnABottom: Color,
    val btnBTop: Color,
    val btnBBottom: Color,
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
}

object ButtonThemeManager {
    val STYLES: List<GbcaButtonStyle> = listOf(
        GbcaButtonStyle(
            key = "n64_charcoal",
            labelRes = R.string.btn_style_dmg_magenta,
            dpadBgTop = Color(0xFF33363E), dpadBgBottom = Color(0xFF1A1C22), dpadBorder = Color(0xFF6B7280),
            btnATop = Color(0xFFDC2626), btnABottom = Color(0xFF7F1D1D),
            btnBTop = Color(0xFFDC2626), btnBBottom = Color(0xFF7F1D1D),
            shoulderTop = Color(0xFF64748B), shoulderBottom = Color(0xFF334155),
            pillBg = Color(0xFF475569), labelColor = Color(0xFFFDF2F8), glow = Color(0xFFEF4444),
        ),
        GbcaButtonStyle(
            key = "funtastic_grape",
            labelRes = R.string.btn_style_gbc_atomic,
            dpadBgTop = Color(0xFF991B1B), dpadBgBottom = Color(0xFF450A0A), dpadBorder = Color(0xFFFACC15),
            btnATop = Color(0xFFDC2626), btnABottom = Color(0xFF7F1D1D),
            btnBTop = Color(0xFFDC2626), btnBBottom = Color(0xFF7F1D1D),
            shoulderTop = Color(0xFFD4AF37), shoulderBottom = Color(0xFF92400E),
            pillBg = Color(0xFF7F1D1D), labelColor = Color(0xFFFEF3C7), glow = Color(0xFFFACC15),
        ),
        GbcaButtonStyle(
            key = "dd_randnet",
            labelRes = R.string.btn_style_gba_indigo,
            dpadBgTop = Color(0xFF9F1239), dpadBgBottom = Color(0xFF4C0519), dpadBorder = Color(0xFFFACC15),
            btnATop = Color(0xFFE11D48), btnABottom = Color(0xFF881337),
            btnBTop = Color(0xFFE11D48), btnBBottom = Color(0xFF881337),
            shoulderTop = Color(0xFFFACC15), shoulderBottom = Color(0xFFCA8A04),
            pillBg = Color(0xFF881337), labelColor = Color(0xFFFFF1F2), glow = Color(0xFFFACC15),
        ),
        GbcaButtonStyle(
            key = "funtastic_ice",
            labelRes = R.string.btn_style_gba_glacier,
            dpadBgTop = Color(0xFF334155), dpadBgBottom = Color(0xFF1E293B), dpadBorder = Color(0xFF94A3B8),
            btnATop = Color(0xFFEF4444), btnABottom = Color(0xFF991B1B),
            btnBTop = Color(0xFF2563EB), btnBBottom = Color(0xFF1E3A8A),
            shoulderTop = Color(0xFF475569), shoulderBottom = Color(0xFF1E293B),
            pillBg = Color(0xFF1E293B), labelColor = Color(0xFFF8FAFC), glow = Color(0xFFEF4444),
        ),
        GbcaButtonStyle(
            key = "ique_jade",
            labelRes = R.string.btn_style_gbasp_cobalt,
            dpadBgTop = Color(0xFFDC2626), dpadBgBottom = Color(0xFF7F1D1D), dpadBorder = Color(0xFFFACC15),
            btnATop = Color(0xFFFACC15), btnABottom = Color(0xFFB45309),
            btnBTop = Color(0xFFEF4444), btnBBottom = Color(0xFF991B1B),
            shoulderTop = Color(0xFF1E293B), shoulderBottom = Color(0xFF0F172A),
            pillBg = Color(0xFF1E293B), labelColor = Color(0xFFFEF9C3), glow = Color(0xFFFACC15),
        ),
        GbcaButtonStyle(
            key = "aleck64_arcade",
            labelRes = R.string.btn_style_micro_famicom,
            dpadBgTop = Color(0xFF1E3A8A), dpadBgBottom = Color(0xFF0F172A), dpadBorder = Color(0xFF38BDF8),
            btnATop = Color(0xFF38BDF8), btnABottom = Color(0xFF0284C7),
            btnBTop = Color(0xFF6366F1), btnBBottom = Color(0xFF312E81),
            shoulderTop = Color(0xFF1E40AF), shoulderBottom = Color(0xFF1E293B),
            pillBg = Color(0xFF0F172A), labelColor = Color(0xFFE0F2FE), glow = Color(0xFF38BDF8),
        ),
        GbcaButtonStyle(
            key = "storm_neon",
            labelRes = R.string.btn_style_storm_neon,
            dpadBgTop = Color(0xFF151E2E), dpadBgBottom = Color(0xFF090D16), dpadBorder = Color(0xFF00E5FF),
            btnATop = Color(0xFF00E5FF), btnABottom = Color(0xFF0284C7),
            btnBTop = Color(0xFFA855F7), btnBBottom = Color(0xFF6B21A8),
            shoulderTop = Color(0xFF1E293B), shoulderBottom = Color(0xFF0F172A),
            pillBg = Color(0xFF111827), labelColor = Color.White, glow = Color(0xFF00E5FF),
        ),
        GbcaButtonStyle(
            key = "matte_dark",
            labelRes = R.string.btn_style_matte_dark,
            dpadBgTop = Color(0xFF27272A), dpadBgBottom = Color(0xFF18181B), dpadBorder = Color(0xFF52525B),
            btnATop = Color(0xFF3F3F46), btnABottom = Color(0xFF18181B),
            btnBTop = Color(0xFF3F3F46), btnBBottom = Color(0xFF18181B),
            shoulderTop = Color(0xFF27272A), shoulderBottom = Color(0xFF18181B),
            pillBg = Color(0xFF18181B), labelColor = Color(0xFFF4F4F5), glow = Color(0xFF71717A),
        ),
        GbcaButtonStyle(
            key = "crystal_glass",
            labelRes = R.string.btn_style_crystal_glass,
            dpadBgTop = Color(0x99334155), dpadBgBottom = Color(0x660F172A), dpadBorder = Color(0xCCBAE6FD),
            btnATop = Color(0xAA7DD3FC), btnABottom = Color(0x880284C7),
            btnBTop = Color(0xAA7DD3FC), btnBBottom = Color(0x880284C7),
            shoulderTop = Color(0x99475569), shoulderBottom = Color(0x661E293B),
            pillBg = Color(0x881E293B), labelColor = Color(0xFFE0F2FE), glow = Color(0xFF7DD3FC),
        ),
        GbcaButtonStyle(
            key = "cyberpunk",
            labelRes = R.string.btn_style_cyberpunk,
            dpadBgTop = Color(0xFF2E1065), dpadBgBottom = Color(0xFF090612), dpadBorder = Color(0xFFFF007F),
            btnATop = Color(0xFFFF007F), btnABottom = Color(0xFF881337),
            btnBTop = Color(0xFF22D3EE), btnBBottom = Color(0xFF0E7490),
            shoulderTop = Color(0xFF1E1B4B), shoulderBottom = Color(0xFF0F172A),
            pillBg = Color(0xFF1E1638), labelColor = Color(0xFFFDF2F8), glow = Color(0xFFFF007F),
        ),
        GbcaButtonStyle(
            key = "sakura",
            labelRes = R.string.btn_style_sakura,
            dpadBgTop = Color(0xFFFBCFE8), dpadBgBottom = Color(0xFFEC4899), dpadBorder = Color(0xFFBE123C),
            btnATop = Color(0xFFFB7185), btnABottom = Color(0xFFBE123C),
            btnBTop = Color(0xFFF472B6), btnBBottom = Color(0xFF9D174D),
            shoulderTop = Color(0xFFF9A8D4), shoulderBottom = Color(0xFFDB2777),
            pillBg = Color(0xFF881337), labelColor = Color.White, glow = Color(0xFFF472B6),
        ),
        GbcaButtonStyle(
            key = "solar",
            labelRes = R.string.btn_style_solar_amber,
            dpadBgTop = Color(0xFF451A03), dpadBgBottom = Color(0xFF1C0A00), dpadBorder = Color(0xFFF59E0B),
            btnATop = Color(0xFFFBBF24), btnABottom = Color(0xFFB45309),
            btnBTop = Color(0xFFFB923C), btnBBottom = Color(0xFFC2410C),
            shoulderTop = Color(0xFF78350F), shoulderBottom = Color(0xFF451A03),
            pillBg = Color(0xFF451A03), labelColor = Color(0xFFFFFBEB), glow = Color(0xFFF59E0B),
        ),
        GbcaButtonStyle(
            key = "matrix",
            labelRes = R.string.btn_style_matrix,
            dpadBgTop = Color(0xFF064E3B), dpadBgBottom = Color(0xFF022C22), dpadBorder = Color(0xFF00FF66),
            btnATop = Color(0xFF10B981), btnABottom = Color(0xFF064E3B),
            btnBTop = Color(0xFF34D399), btnBBottom = Color(0xFF047857),
            shoulderTop = Color(0xFF065F46), shoulderBottom = Color(0xFF022C22),
            pillBg = Color(0xFF022C22), labelColor = Color(0xFFE6FFF0), glow = Color(0xFF00FF66),
        ),
        GbcaButtonStyle(
            key = "aurora_glass",
            labelRes = R.string.btn_style_aurora_glass,
            dpadBgTop = Color(0xAA0F172A), dpadBgBottom = Color(0x881E1B4B), dpadBorder = Color(0xFF2DD4BF),
            btnATop = Color(0xCC2DD4BF), btnABottom = Color(0xAA0D9488),
            btnBTop = Color(0xCCA855F7), btnBBottom = Color(0xAA6D28D9),
            shoulderTop = Color(0xAA1E293B), shoulderBottom = Color(0x880F172A),
            pillBg = Color(0x991E1B4B), labelColor = Color.White, glow = Color(0xFF2DD4BF),
        ),
        GbcaButtonStyle(
            key = "pm_wooper_blue",
            labelRes = R.string.btn_style_pm_wooper_blue,
            dpadBgTop = Color(0xFF38BDF8), dpadBgBottom = Color(0xFF0369A1), dpadBorder = Color(0xFFBAE6FD),
            btnATop = Color(0xFF0284C7), btnABottom = Color(0xFF075985),
            btnBTop = Color(0xFFFACC15), btnBBottom = Color(0xFFCA8A04),
            shoulderTop = Color(0xFF0EA5E9), shoulderBottom = Color(0xFF0369A1),
            pillBg = Color(0xFF0C4A6E), labelColor = Color(0xFFF8FAFC), glow = Color(0xFF38BDF8),
        ),
        GbcaButtonStyle(
            key = "pm_chikorita_leaf",
            labelRes = R.string.btn_style_pm_chikorita_leaf,
            dpadBgTop = Color(0xFF4ADE80), dpadBgBottom = Color(0xFF15803D), dpadBorder = Color(0xFFBBF7D0),
            btnATop = Color(0xFF22C55E), btnABottom = Color(0xFF166534),
            btnBTop = Color(0xFFA3E635), btnBBottom = Color(0xFF4D7C0F),
            shoulderTop = Color(0xFF86EFAC), shoulderBottom = Color(0xFF15803D),
            pillBg = Color(0xFF14532D), labelColor = Color(0xFFF0FDF4), glow = Color(0xFF4ADE80),
        ),
        GbcaButtonStyle(
            key = "pocket_minimal_black",
            labelRes = R.string.btn_style_pocket_minimal_black,
            dpadBgTop = Color(0xFF272A34), dpadBgBottom = Color(0xFF111318), dpadBorder = Color(0xFF64748B),
            btnATop = Color(0xFF334155), btnABottom = Color(0xFF0F172A),
            btnBTop = Color(0xFF334155), btnBBottom = Color(0xFF0F172A),
            shoulderTop = Color(0xFF1E293B), shoulderBottom = Color(0xFF090B10),
            pillBg = Color(0xFF141720), labelColor = Color(0xFFF8FAFC), glow = Color(0xFF94A3B8),
        ),
        GbcaButtonStyle(
            key = "pocket_smoked_glass",
            labelRes = R.string.btn_style_pocket_smoked_glass,
            dpadBgTop = Color(0xAA334155), dpadBgBottom = Color(0x770F172A), dpadBorder = Color(0xFFCBD5E1),
            btnATop = Color(0xBB475569), btnABottom = Color(0x881E293B),
            btnBTop = Color(0xBB475569), btnBBottom = Color(0x881E293B),
            shoulderTop = Color(0xAA334155), shoulderBottom = Color(0x771E293B),
            pillBg = Color(0x991E293B), labelColor = Color(0xFFF1F5F9), glow = Color(0xFFE2E8F0),
        ),
        GbcaButtonStyle(
            key = "gbs_studio_cyan",
            labelRes = R.string.btn_style_gbs_studio_cyan,
            dpadBgTop = Color(0xFF1E293B), dpadBgBottom = Color(0xFF0F172A), dpadBorder = Color(0xFF06B6D4),
            btnATop = Color(0xFF06B6D4), btnABottom = Color(0xFF0E7490),
            btnBTop = Color(0xFFEC4899), btnBBottom = Color(0xFF9D174D),
            shoulderTop = Color(0xFF334155), shoulderBottom = Color(0xFF1E293B),
            pillBg = Color(0xFF162032), labelColor = Color.White, glow = Color(0xFF22D3EE),
        ),
    )

    fun resolve(key: String?): GbcaButtonStyle =
        STYLES.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: STYLES[6]
}
