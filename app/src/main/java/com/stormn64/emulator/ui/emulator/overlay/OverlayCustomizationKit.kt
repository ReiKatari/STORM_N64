package com.stormn64.emulator.ui.emulator.overlay

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Upload
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormn64.emulator.ui.theme.WatermelonMono
import com.stormn64.emulator.ui.theme.watermelon

object OverlayCustomizationKit {

    data class ColorSwatch(val hex: String, val label: String, val color: Color)
    data class StyleOption(val key: String, val labelRu: String, val labelEn: String)
    data class IconChoice(val key: String, val label: String, val icon: ImageVector?)

    val ACCENT_SWATCHES = listOf(
        ColorSwatch("", "Auto", Color(0xFF00E5FF)),
        ColorSwatch("#00E5FF", "Cyan", Color(0xFF00E5FF)),
        ColorSwatch("#22C55E", "Emerald", Color(0xFF22C55E)),
        ColorSwatch("#3B82F6", "Cobalt", Color(0xFF3B82F6)),
        ColorSwatch("#A855F7", "Violet", Color(0xFFA855F7)),
        ColorSwatch("#FF2E93", "Neon Pink", Color(0xFFFF2E93)),
        ColorSwatch("#EF4444", "Crimson", Color(0xFFEF4444)),
        ColorSwatch("#F59E0B", "Amber", Color(0xFFF59E0B)),
        ColorSwatch("#FACC15", "Gold", Color(0xFFFACC15)),
        ColorSwatch("#F8FAFC", "Pearl", Color(0xFFF8FAFC)),
    )

    val STICK_STYLES = listOf(
        StyleOption("classic", "Классика 3D", "Classic 3D"),
        StyleOption("neon_ring", "Неоновое кольцо", "Neon Ring"),
        StyleOption("arcade_octo", "Октагон (Аркада)", "Octagonal Gate"),
        StyleOption("tactile_concave", "Вогнутый хват", "Concave Grip"),
        StyleOption("minimal_dot", "Минимализм", "Minimal Dot"),
    )

    val HOTKEY_STYLES = listOf(
        StyleOption("circle", "Круглые", "Circle"),
        StyleOption("rounded_square", "Квадратные", "Rounded Square"),
        StyleOption("pill", "Капсулы", "Compact Pill"),
        StyleOption("minimal", "Минимальные", "Minimal"),
    )

    val ICON_CHOICES = listOf(
        IconChoice("", "Текст", null),
        IconChoice("bolt", "Молния", Icons.Filled.Bolt),
        IconChoice("star", "Звезда", Icons.Filled.Star),
        IconChoice("shield", "Щит", Icons.Filled.Security),
        IconChoice("heart", "Сердце", Icons.Filled.Favorite),
        IconChoice("target", "Прицел", Icons.Filled.GpsFixed),
        IconChoice("gamepad", "Геймпад", Icons.Filled.Gamepad),
        IconChoice("play", "Пуск", Icons.Filled.PlayArrow),
        IconChoice("flash", "Турбо", Icons.Filled.FlashOn),
        IconChoice("history", "Отмотка", Icons.Filled.History),
        IconChoice("ff", "Ускорение", Icons.Filled.FastForward),
        IconChoice("save", "Сохранить", Icons.Filled.Save),
        IconChoice("load", "Загрузить", Icons.Filled.Upload),
        IconChoice("camera", "Снимок", Icons.Filled.CameraAlt),
        IconChoice("menu", "Меню", Icons.Filled.Menu),
        IconChoice("reset", "Сброс", Icons.Filled.Refresh),
        IconChoice("bookmark", "Слот", Icons.Filled.Bookmark),
        IconChoice("tune", "Настройки", Icons.Filled.Tune),
    )

    val TARGET_BUTTONS = listOf(
        "A" to "A",
        "B" to "B",
        "X" to "X",
        "Y" to "Y",
        "REWIND" to "Rewind",
        "FAST_FORWARD" to "FF",
        "QUICK_SAVE" to "Save",
        "QUICK_LOAD" to "Load",
        "SCREENSHOT" to "Shot",
        "MENU" to "Menu",
    )

    fun parseColorOrNull(hex: String): Color? {
        if (hex.isBlank()) return null
        return runCatching {
            Color(android.graphics.Color.parseColor(hex.trim()))
        }.getOrNull()
    }

    fun resolveIcon(key: String?): ImageVector? {
        if (key.isNullOrBlank()) return null
        return ICON_CHOICES.firstOrNull { it.key == key }?.icon
    }

    fun resolveHotkeyShape(styleKey: String): Shape = when (styleKey.lowercase()) {
        "rounded_square" -> RoundedCornerShape(10.dp)
        "pill" -> RoundedCornerShape(16.dp)
        "minimal" -> CircleShape
        else -> CircleShape
    }

    fun applyAccentTint(base: GbcaButtonStyle, customAccentHex: String): GbcaButtonStyle {
        val custom = parseColorOrNull(customAccentHex) ?: return base
        return base.copy(
            glow = custom,
            dpadBorder = lerp(base.dpadBorder, custom, 0.55f),
            btnATop = lerp(base.btnATop, custom, 0.38f),
            btnABottom = lerp(base.btnABottom, custom, 0.25f),
        )
    }
}

@Composable
fun OverlayCustomizationSection(
    customAccentHex: String,
    stickStyle: String,
    hotkeyStyle: String,
    buttonIconOverrides: Map<String, String>,
    onAccentChanged: (String) -> Unit,
    onStickStyleChanged: (String) -> Unit,
    onHotkeyStyleChanged: (String) -> Unit,
    onButtonIconChanged: (buttonId: String, iconKey: String) -> Unit,
) {
    val colors = watermelon
    val isRu = java.util.Locale.getDefault().language.equals("ru", ignoreCase = true)
    var selectedBtnTarget by remember { mutableStateOf("A") }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // 1. Custom Controls Accent Color
        Text(
            text = if (isRu) "ЦВЕТ КНОПОК И ПОДСВЕТКИ" else "CONTROLS ACCENT COLOR",
            color = colors.text2,
            fontFamily = WatermelonMono,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
        ) {
            OverlayCustomizationKit.ACCENT_SWATCHES.forEach { sw ->
                val selected = customAccentHex.equals(sw.hex, ignoreCase = true)
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(if (sw.hex.isBlank()) colors.surface2 else sw.color)
                        .border(
                            width = if (selected) 2.5.dp else 1.dp,
                            color = if (selected) Color.White else colors.line,
                            shape = CircleShape,
                        )
                        .clickable { onAccentChanged(sw.hex) },
                    contentAlignment = Alignment.Center,
                ) {
                    if (sw.hex.isBlank()) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Auto",
                            tint = colors.text2,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }

        // 2. Stick Visual Style
        Text(
            text = if (isRu) "СТИЛЬ СТИКОВ" else "ANALOG STICK STYLE",
            color = colors.text2,
            fontFamily = WatermelonMono,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
        ) {
            OverlayCustomizationKit.STICK_STYLES.forEach { opt ->
                val selected = stickStyle.equals(opt.key, ignoreCase = true)
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selected) colors.green else colors.surface2)
                        .border(1.dp, if (selected) colors.green else colors.line, RoundedCornerShape(10.dp))
                        .clickable { onStickStyleChanged(opt.key) }
                        .padding(horizontal = 11.dp, vertical = 7.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (isRu) opt.labelRu else opt.labelEn,
                        color = if (selected) Color(0xFF05060A) else colors.text,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                }
            }
        }

        // 3. Hotkey Strip Style
        Text(
            text = if (isRu) "СТИЛЬ ГОРЯЧИХ КЛАВИШ" else "HOTKEYS STYLE",
            color = colors.text2,
            fontFamily = WatermelonMono,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
        ) {
            OverlayCustomizationKit.HOTKEY_STYLES.forEach { opt ->
                val selected = hotkeyStyle.equals(opt.key, ignoreCase = true)
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selected) colors.green else colors.surface2)
                        .border(1.dp, if (selected) colors.green else colors.line, RoundedCornerShape(10.dp))
                        .clickable { onHotkeyStyleChanged(opt.key) }
                        .padding(horizontal = 11.dp, vertical = 7.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (isRu) opt.labelRu else opt.labelEn,
                        color = if (selected) Color(0xFF05060A) else colors.text,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                }
            }
        }

        // 4. Custom Button & Hotkey Icons
        Text(
            text = if (isRu) "ИКОНКИ КНОПОК И ГОРЯЧИХ КЛАВИШ" else "BUTTON & HOTKEY ICONS",
            color = colors.text2,
            fontFamily = WatermelonMono,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
        ) {
            OverlayCustomizationKit.TARGET_BUTTONS.forEach { (btnKey, btnLbl) ->
                val selected = selectedBtnTarget == btnKey
                val hasCustom = !buttonIconOverrides[btnKey].isNullOrBlank()
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (selected) colors.greenDim else colors.surface2)
                        .border(1.dp, if (selected) colors.green else if (hasCustom) colors.green.copy(alpha = 0.5f) else colors.line, RoundedCornerShape(8.dp))
                        .clickable { selectedBtnTarget = btnKey }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (hasCustom) "$btnLbl *" else btnLbl,
                        color = if (selected) colors.green else colors.text,
                        fontFamily = WatermelonMono,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
        val activeIconKey = buttonIconOverrides[selectedBtnTarget].orEmpty()
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
        ) {
            OverlayCustomizationKit.ICON_CHOICES.forEach { choice ->
                val selected = activeIconKey == choice.key
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(if (selected) colors.green else colors.surface2)
                        .border(1.dp, if (selected) colors.green else colors.line, RoundedCornerShape(9.dp))
                        .clickable { onButtonIconChanged(selectedBtnTarget, choice.key) },
                    contentAlignment = Alignment.Center,
                ) {
                    if (choice.icon != null) {
                        Icon(
                            imageVector = choice.icon,
                            contentDescription = choice.label,
                            tint = if (selected) Color(0xFF05060A) else colors.text,
                            modifier = Modifier.size(18.dp),
                        )
                    } else {
                        Text(
                            text = "Aa",
                            color = if (selected) Color(0xFF05060A) else colors.text,
                            fontFamily = WatermelonMono,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}
