package com.stormn64.emulator.ui.theme

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.view.Window
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets as ComposeWindowInsets
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.material.Colors
import androidx.compose.material.LocalContentColor
import androidx.compose.material.MaterialTheme
import androidx.compose.material.darkColors
import androidx.compose.material.lightColors
import androidx.compose.runtime.Composable
import com.stormn64.emulator.ui.common.isSoftwareKeyboardVisible
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.preference.PreferenceManager

tailrec fun Context.findComponentActivity(): ComponentActivity? = when (this) {
    is ComponentActivity -> this
    is ContextWrapper -> baseContext.findComponentActivity()
    else -> null
}

object AppThemeManager {
    const val DEFAULT_ACCENT_KEY = "theme_default"

    val themeState = mutableStateOf(Theme.STORM_NIGHT)
    val accentColorState = mutableStateOf(DEFAULT_ACCENT_KEY)
    val cardStyleState = mutableStateOf("3d_boxart")

    private var listener: SharedPreferences.OnSharedPreferenceChangeListener? = null

    fun init(context: Context) {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context.applicationContext)
        themeState.value = Theme.fromPreference(prefs.getString("theme", "storm_night"))
        accentColorState.value = prefs.getString("theme_accent_color", DEFAULT_ACCENT_KEY) ?: DEFAULT_ACCENT_KEY
        cardStyleState.value = prefs.getString("rom_card_style", "3d_boxart") ?: "3d_boxart"
        applyNightMode(themeState.value)

        if (listener == null) {
            val l = SharedPreferences.OnSharedPreferenceChangeListener { sp, key ->
                when (key) {
                    "theme" -> {
                        val t = Theme.fromPreference(sp.getString("theme", "storm_night"))
                        themeState.value = t
                        applyNightMode(t)
                    }
                    "theme_accent_color" -> {
                        accentColorState.value = sp.getString("theme_accent_color", DEFAULT_ACCENT_KEY) ?: DEFAULT_ACCENT_KEY
                    }
                    "rom_card_style" -> {
                        cardStyleState.value = sp.getString("rom_card_style", "3d_boxart") ?: "3d_boxart"
                    }
                }
            }
            listener = l
            prefs.registerOnSharedPreferenceChangeListener(l)
        }
    }

    private fun applyNightMode(theme: Theme) {
        if (AppCompatDelegate.getDefaultNightMode() != theme.nightMode) {
            AppCompatDelegate.setDefaultNightMode(theme.nightMode)
        }
    }

    fun isDarkTheme(): Boolean = baseWatermelonColorsFor(themeState.value).isDark

    fun getCurrentWatermelonColors(): WatermelonColors {
        val base = baseWatermelonColorsFor(themeState.value)
        return getCustomizedAccentColors(base, accentColorState.value)
    }

    fun getAccentColor(): Int = getCurrentWatermelonColors().green.toArgb()

    fun updateTheme(context: Context, theme: Theme) {
        themeState.value = theme
        applyNightMode(theme)
        PreferenceManager.getDefaultSharedPreferences(context.applicationContext)
            .edit()
            .putString("theme", theme.preferenceValue)
            .apply()
    }

    fun updateAccent(context: Context, accentKey: String) {
        accentColorState.value = accentKey
        PreferenceManager.getDefaultSharedPreferences(context.applicationContext)
            .edit()
            .putString("theme_accent_color", accentKey)
            .apply()
    }

    fun updateCardStyle(context: Context, style: String) {
        cardStyleState.value = style
        PreferenceManager.getDefaultSharedPreferences(context.applicationContext)
            .edit()
            .putString("rom_card_style", style)
            .apply()
    }

    fun applyEdgeToEdgeTheme(activity: ComponentActivity) {
        init(activity)
        activity.setTheme(themeState.value.getThemeResId())
        val isLight = !isDarkTheme()
        if (isLight) {
            activity.enableEdgeToEdge(
                statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
                navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            )
        } else {
            activity.enableEdgeToEdge(
                statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
                navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            )
        }
        applyImmersiveFullscreen(activity)
        activity.window?.decorView?.post { applyImmersiveFullscreen(activity) }
    }

    fun applyImmersiveFullscreen(activity: ComponentActivity) {
        val window = activity.window ?: return
        applyImmersiveFullscreen(window)
    }

    fun applyImmersiveFullscreen(window: Window) {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        @Suppress("DEPRECATION")
        run {
            window.statusBarColor = Color.TRANSPARENT
            window.navigationBarColor = Color.TRANSPARENT
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
            window.isStatusBarContrastEnforced = false
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val lp = window.attributes
            lp.layoutInDisplayCutoutMode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            } else {
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
            window.attributes = lp
        }
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
        applyViewImmersiveFullscreen(window.decorView)
    }

    fun applyDialogImmersiveFullscreen(window: Window) {
        window.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        window.setDimAmount(0f)
        window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS)
        applyImmersiveFullscreen(window)
    }

    fun applyViewImmersiveFullscreen(view: View) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            view.windowInsetsController?.apply {
                systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                hide(WindowInsets.Type.systemBars())
            }
        }
        @Suppress("DEPRECATION")
        view.systemUiVisibility = (
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_FULLSCREEN
            )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StormActivityImmersiveGuard() {
    val context = LocalContext.current
    val hostActivity = remember(context) { context.findComponentActivity() } ?: return
    val imeVisible = ComposeWindowInsets.isImeVisible

    LaunchedEffect(imeVisible, hostActivity) {
        if (!imeVisible) {
            AppThemeManager.applyImmersiveFullscreen(hostActivity)
            hostActivity.window?.decorView?.post {
                if (!isSoftwareKeyboardVisible(hostActivity.window?.decorView)) {
                    AppThemeManager.applyImmersiveFullscreen(hostActivity)
                }
            }
        }
    }

    DisposableEffect(hostActivity) {
        val decorView = hostActivity.window?.decorView
        val reapply = Runnable {
            if (!isSoftwareKeyboardVisible(decorView)) {
                AppThemeManager.applyImmersiveFullscreen(hostActivity)
            }
        }
        val focusListener = ViewTreeObserver.OnWindowFocusChangeListener { hasFocus ->
            if (hasFocus) {
                reapply.run()
                decorView?.post(reapply)
            }
        }
        reapply.run()
        decorView?.post(reapply)
        decorView?.viewTreeObserver?.addOnWindowFocusChangeListener(focusListener)
        onDispose {
            decorView?.removeCallbacks(reapply)
            if (decorView?.viewTreeObserver?.isAlive == true) {
                decorView.viewTreeObserver.removeOnWindowFocusChangeListener(focusListener)
            }
        }
    }
}

val watermelon: WatermelonColors
    @Composable get() = LocalWatermelonColors.current

private fun watermelonMaterialColors(colors: WatermelonColors): Colors {
    val onAccent = if (colors.green.red * 0.299f + colors.green.green * 0.587f + colors.green.blue * 0.114f > 0.55f) {
        androidx.compose.ui.graphics.Color(0xFF0A0A0F)
    } else {
        androidx.compose.ui.graphics.Color.White
    }
    return if (colors.isDark) {
        darkColors(
            primary = colors.green,
            primaryVariant = colors.greenDim,
            secondary = colors.green,
            secondaryVariant = colors.greenDim,
            background = colors.bg,
            surface = colors.surface,
            error = colors.red,
            onPrimary = onAccent,
            onSecondary = onAccent,
            onBackground = colors.text,
            onSurface = colors.text,
            onError = androidx.compose.ui.graphics.Color.White,
        )
    } else {
        lightColors(
            primary = colors.green,
            primaryVariant = colors.greenDim,
            secondary = colors.green,
            secondaryVariant = colors.greenDim,
            background = colors.bg,
            surface = colors.surface,
            error = colors.red,
            onPrimary = onAccent,
            onSecondary = onAccent,
            onBackground = colors.text,
            onSurface = colors.text,
            onError = androidx.compose.ui.graphics.Color.White,
        )
    }
}

@Composable
fun StormWatermelonTheme(
    themeOverride: Theme? = null,
    content: @Composable () -> Unit,
) {
    val theme = themeOverride ?: AppThemeManager.themeState.value
    val accentKey = AppThemeManager.accentColorState.value
    val watermelonColors = getCustomizedAccentColors(baseWatermelonColorsFor(theme), accentKey)

    CompositionLocalProvider(
        LocalWatermelonColors provides watermelonColors,
        LocalContentColor provides watermelonColors.text,
    ) {
        MaterialTheme(
            colors = watermelonMaterialColors(watermelonColors),
            typography = StormTypography,
        ) {
            StormActivityImmersiveGuard()
            content()
        }
    }
}
