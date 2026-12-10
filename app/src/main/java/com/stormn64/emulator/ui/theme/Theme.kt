package com.stormn64.emulator.ui.theme

import android.content.Context
import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.stormn64.emulator.R
import com.stormn64.emulator.StormN64Application

enum class Theme(
    val nightMode: Int,
    val preferenceValue: String,
    val displayName: String,
    @StringRes val subtitleRes: Int,
) {
    STORM_NIGHT(AppCompatDelegate.MODE_NIGHT_YES, "storm_night", "STORM NIGHT", R.string.theme_sub_night),
    STORM_DAY(AppCompatDelegate.MODE_NIGHT_NO, "storm_day", "STORM DAY", R.string.theme_sub_day),
    MIDNIGHT(AppCompatDelegate.MODE_NIGHT_YES, "midnight", "STORM MIDNIGHT", R.string.theme_sub_midnight),
    CYBERPUNK(AppCompatDelegate.MODE_NIGHT_YES, "cyberpunk", "STORM CYBERPUNK", R.string.theme_sub_cyberpunk),
    GOTHIC(AppCompatDelegate.MODE_NIGHT_YES, "gothic", "STORM GOTHIC", R.string.theme_sub_gothic),
    MATRIX(AppCompatDelegate.MODE_NIGHT_YES, "matrix", "STORM MATRIX", R.string.theme_sub_matrix),
    SOLAR(AppCompatDelegate.MODE_NIGHT_YES, "solar", "STORM SOLAR", R.string.theme_sub_solar),
    SAKURA(AppCompatDelegate.MODE_NIGHT_NO, "sakura", "STORM SAKURA", R.string.theme_sub_sakura),
    CLASSIC_OLED(AppCompatDelegate.MODE_NIGHT_YES, "classic_oled", "CLASSIC OLED", R.string.theme_sub_classic),
    SYSTEM(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM, "system", "STORM SYSTEM", R.string.theme_sub_system);

    val displayNameRu: String get() = displayName
    val displayNameEn: String get() = displayName

    val subtitle: String
        get() = StormN64Application.appString(subtitleRes)

    fun localizedSubtitle(@Suppress("UNUSED_PARAMETER") context: Context): String =
        StormN64Application.appString(subtitleRes)

    @Composable
    fun localizedSubtitle(): String = stringResource(subtitleRes)

    fun getThemeResId(): Int = when (this) {
        STORM_NIGHT -> R.style.AppTheme_Dark
        STORM_DAY -> R.style.AppTheme_Light
        MIDNIGHT -> R.style.AppTheme_Midnight
        CYBERPUNK -> R.style.AppTheme_Cyberpunk
        GOTHIC -> R.style.AppTheme_Gothic
        MATRIX -> R.style.AppTheme_Matrix
        SOLAR -> R.style.AppTheme_Solar
        SAKURA -> R.style.AppTheme_Sakura
        CLASSIC_OLED -> R.style.AppTheme_ClassicOled
        SYSTEM -> {
            val sysDark = (android.content.res.Resources.getSystem().configuration.uiMode and
                android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES
            if (sysDark) R.style.AppTheme_Dark else R.style.AppTheme_Light
        }
    }

    companion object {
        fun fromPreference(value: String?): Theme {
            return when (value?.lowercase()?.trim()) {
                "dark", "storm_night" -> STORM_NIGHT
                "light", "storm_day" -> STORM_DAY
                "midnight" -> MIDNIGHT
                "cyberpunk" -> CYBERPUNK
                "gothic" -> GOTHIC
                "matrix" -> MATRIX
                "solar" -> SOLAR
                "sakura" -> SAKURA
                "classic_oled", "oled" -> CLASSIC_OLED
                "system", "auto" -> SYSTEM
                else -> STORM_NIGHT
            }
        }
    }
}
