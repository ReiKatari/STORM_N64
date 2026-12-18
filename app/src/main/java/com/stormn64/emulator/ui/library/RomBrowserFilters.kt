package com.stormn64.emulator.ui.library

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.IconButton
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.DropdownMenuItem
import androidx.compose.material.DropdownMenu
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormn64.emulator.R
import com.stormn64.emulator.ui.common.StormPopupImmersiveEffect
import com.stormn64.emulator.model.RomFilter
import com.stormn64.emulator.model.RomModFilter
import com.stormn64.emulator.model.RomModFilterOption
import com.stormn64.emulator.model.RomModTagExtractor
import com.stormn64.emulator.ui.theme.AppThemeManager
import com.stormn64.emulator.ui.theme.SpaceGrotesk
import com.stormn64.emulator.ui.theme.watermelon

@Composable
internal fun WatermelonChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selectedBg: Color = watermelon.red,
    unselectedBorderColor: Color? = null,
    fontSize: TextUnit = 10.5.sp,
    cornerRadius: Dp = 20.dp,
    horizontalPadding: Dp = 13.dp,
    verticalPadding: Dp = 7.dp,
) {
    val colors = watermelon
    val shape = RoundedCornerShape(cornerRadius)
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.94f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "chip_press",
    )
    val bgColor by animateColorAsState(
        targetValue = if (selected) selectedBg else if (colors.isDark) colors.surface2 else colors.surface3,
        label = "chip_bg",
    )
    val selectedContentColor = if (selectedBg.luminance() > 0.5f) Color(0xFF05060A) else Color.White
    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(shape)
            .background(bgColor)
            .let { if (!selected && unselectedBorderColor != null && !isFocused) it.border(0.8.dp, unselectedBorderColor, shape) else it }
            .let { if (isFocused) it.border(1.dp, colors.red, shape) else it }
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick),
    ) {
        Text(
            text = label,
            color = if (selected) selectedContentColor else colors.text2,
            fontFamily = SpaceGrotesk,
            fontSize = fontSize,
            lineHeight = fontSize,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.5.sp,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = horizontalPadding, vertical = verticalPadding),
        )
    }
}

@Composable
internal fun FilterChipsRow(
    selected: RomFilter,
    onFilterSelected: (RomFilter) -> Unit,
    modifier: Modifier = Modifier,
    hasActiveModFilter: Boolean = false,
    selectedModFilter: RomModFilter = RomModFilter.NONE,
    totalModCount: Int = 0,
    modOptions: List<RomModFilterOption> = emptyList(),
    onModFilterSelected: ((RomModFilter) -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
) {
    val categoryItems = remember {
        listOf(
            RomFilter.ALL,
            RomFilter.FAVORITES,
            RomFilter.RECENTLY_PLAYED,
            RomFilter.UNPLAYED,
            RomFilter.HAS_SAVES,
            RomFilter.RUS_TRANSLATIONS,
            RomFilter.RETRO_ACHIEVEMENTS,
        )
    }
    val platformItems = remember {
        listOf(
            RomFilter.N64,
            RomFilter.N64DD,
            RomFilter.IQUE,
            RomFilter.ALECK64,
        )
    }

    @Composable
    fun categoryLabel(filter: RomFilter): String = when (filter) {
        RomFilter.ALL -> stringResource(R.string.rom_filter_all)
        RomFilter.FAVORITES -> stringResource(R.string.rom_filter_favorites)
        RomFilter.RECENTLY_PLAYED -> stringResource(R.string.library_filter_recent)
        RomFilter.UNPLAYED -> stringResource(R.string.library_filter_unplayed)
        RomFilter.HAS_SAVES -> stringResource(R.string.library_filter_has_saves)
        RomFilter.RUS_TRANSLATIONS -> stringResource(R.string.library_filter_rus)
        RomFilter.RETRO_ACHIEVEMENTS -> stringResource(R.string.library_filter_ra)
        else -> stringResource(R.string.rom_filter_all)
    }

    @Composable
    fun platformLabel(filter: RomFilter): String = when (filter) {
        RomFilter.ALL -> "${stringResource(R.string.info_platform)}: ${stringResource(R.string.filter_all)}"
        RomFilter.N64 -> stringResource(R.string.sgw_tab_n64)
        RomFilter.N64DD -> stringResource(R.string.sgw_tab_n64dd)
        RomFilter.IQUE -> stringResource(R.string.sgw_tab_ique)
        RomFilter.ALECK64 -> stringResource(R.string.sgw_tab_aleck64)
        else -> "${stringResource(R.string.info_platform)}: ${stringResource(R.string.filter_all)}"
    }

    @DrawableRes
    fun categoryIcon(filter: RomFilter): Int = when (filter) {
        RomFilter.ALL -> R.drawable.ic_cat_all_games
        RomFilter.FAVORITES -> R.drawable.ic_cat_favorites
        RomFilter.RECENTLY_PLAYED -> R.drawable.ic_cat_recent
        RomFilter.UNPLAYED -> R.drawable.ic_cat_unplayed
        RomFilter.HAS_SAVES -> R.drawable.ic_cat_saves
        RomFilter.RUS_TRANSLATIONS -> R.drawable.ic_cat_translations
        RomFilter.RETRO_ACHIEVEMENTS -> R.drawable.ic_cat_achievements
        else -> R.drawable.ic_cat_all_games
    }

    @DrawableRes
    fun platformIcon(filter: RomFilter): Int = when (filter) {
        RomFilter.ALL -> R.drawable.ic_plat_all
        RomFilter.N64 -> R.drawable.ic_plat_n64
        RomFilter.N64DD -> R.drawable.ic_plat_n64dd
        RomFilter.IQUE -> R.drawable.ic_plat_ique
        RomFilter.ALECK64 -> R.drawable.ic_plat_aleck64
        else -> R.drawable.ic_plat_all
    }

    val isPlatformSelected = selected in platformItems
    val activeCategory = if (selected in categoryItems) selected else RomFilter.ALL
    val activePlatform = if (isPlatformSelected) selected else RomFilter.ALL
    val hasModActive = hasActiveModFilter || selectedModFilter != RomModFilter.NONE
    val categoryHighlighted = activeCategory != RomFilter.ALL || (!isPlatformSelected && !hasModActive)
    val platformHighlighted = isPlatformSelected
    val accentColor = Color(AppThemeManager.getAccentColor())
    val colors = watermelon
    val modDropdownOptions = if (modOptions.isNotEmpty() && onModFilterSelected != null) {
        val allModsLabel = stringResource(R.string.rom_filter_mods_all)
        buildList {
            add(Triple<RomModFilter, String, Int>(RomModFilter.NONE, "$allModsLabel ($totalModCount)", R.drawable.ic_mod_all))
            modOptions.forEach { opt ->
                add(Triple<RomModFilter, String, Int>(RomModFilter.SPECIFIC(opt.tag), "${opt.tag} (${opt.count})", modTagIconRes(opt.tag)))
            }
        }
    } else {
        emptyList()
    }
    val activeModKey: RomModFilter = when (selectedModFilter) {
        is RomModFilter.SPECIFIC -> modOptions.firstOrNull { it.tag.equals(selectedModFilter.tag, ignoreCase = true) }
            ?.let { RomModFilter.SPECIFIC(it.tag) } ?: RomModFilter.NONE
        else -> RomModFilter.NONE
    }
    val activeModTriple = modDropdownOptions.firstOrNull { it.first == activeModKey } ?: modDropdownOptions.firstOrNull()

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(contentPadding),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StormFilterDropdownBox(
            label = categoryLabel(activeCategory),
            selectedIconRes = categoryIcon(activeCategory),
            highlighted = categoryHighlighted && activeCategory != RomFilter.ALL,
            accentColor = accentColor,
            options = categoryItems.map { Triple(it, categoryLabel(it), categoryIcon(it)) },
            selectedKey = activeCategory,
            onSelect = { onFilterSelected(it) },
            iconOnly = true,
            modifier = Modifier.weight(1f),
        )
        StormFilterDropdownBox(
            label = platformLabel(activePlatform),
            selectedIconRes = platformIcon(activePlatform),
            highlighted = platformHighlighted,
            accentColor = accentColor,
            options = listOf(Triple(RomFilter.ALL, platformLabel(RomFilter.ALL), R.drawable.ic_plat_all)) +
                platformItems.map { Triple(it, platformLabel(it), platformIcon(it)) },
            selectedKey = activePlatform,
            onSelect = { onFilterSelected(it) },
            iconOnly = true,
            modifier = Modifier.weight(1f),
        )
        if (activeModTriple != null && onModFilterSelected != null) {
            StormFilterDropdownBox(
                label = activeModTriple.second,
                selectedIconRes = activeModTriple.third,
                highlighted = activeModKey != RomModFilter.NONE,
                accentColor = colors.green,
                options = modDropdownOptions,
                selectedKey = activeModKey,
                onSelect = { chosen -> if (chosen != selectedModFilter) onModFilterSelected(chosen) },
                iconOnly = true,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun <T> StormFilterDropdownBox(
    label: String,
    @DrawableRes selectedIconRes: Int,
    highlighted: Boolean,
    accentColor: Color,
    options: List<Triple<T, String, Int>>,
    selectedKey: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    iconOnly: Boolean = false,
) {
    val colors = watermelon
    var expanded by remember { mutableStateOf(false) }
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val shape = RoundedCornerShape(12.dp)
    val bgColor = when {
        highlighted -> accentColor.copy(alpha = if (colors.isDark) 0.16f else 0.14f)
        colors.isDark -> colors.surface2
        else -> colors.surface3
    }
    val borderColor = when {
        isFocused -> Color(0xFF00E5FF)
        highlighted -> accentColor
        else -> colors.line
    }
    val borderWidth = if (isFocused) 2.dp else if (highlighted) 1.25.dp else 0.85.dp

    Box(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (iconOnly) 40.dp else 38.dp)
                .clip(shape)
                .background(bgColor)
                .border(borderWidth, borderColor, shape)
                .clickable(interactionSource = interactionSource, indication = null) { expanded = true }
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = if (iconOnly) Arrangement.Center else Arrangement.SpaceBetween,
        ) {
            if (iconOnly) {
                Image(
                    painter = painterResource(selectedIconRes),
                    contentDescription = label,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(24.dp),
                )
                Spacer(Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.Filled.KeyboardArrowDown,
                    contentDescription = null,
                    tint = if (highlighted) accentColor else colors.text2,
                    modifier = Modifier
                        .size(16.dp)
                        .graphicsLayer { rotationZ = if (expanded) 180f else 0f },
                )
            } else {
                Image(
                    painter = painterResource(selectedIconRes),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(7.dp))
                Text(
                    text = label,
                    color = if (highlighted) accentColor else colors.text,
                    fontFamily = SpaceGrotesk,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(end = 4.dp),
                )
                Icon(
                    imageVector = Icons.Filled.KeyboardArrowDown,
                    contentDescription = null,
                    tint = if (highlighted) accentColor else colors.text2,
                    modifier = Modifier
                        .size(18.dp)
                        .graphicsLayer { rotationZ = if (expanded) 180f else 0f },
                )
            }
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier
                .background(colors.surface)
                .heightIn(max = 360.dp),
        ) {
            StormPopupImmersiveEffect()
            options.forEach { (key, optionLabel, optionIconRes) ->
                val isSelected = key == selectedKey
                DropdownMenuItem(
                    onClick = {
                        expanded = false
                        onSelect(key)
                    },
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Image(
                            painter = painterResource(optionIconRes),
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(Modifier.width(9.dp))
                        Text(
                            text = optionLabel,
                            color = if (isSelected) accentColor else colors.text,
                            fontFamily = SpaceGrotesk,
                            fontSize = 12.5.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).padding(end = 8.dp),
                        )
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}


@androidx.annotation.DrawableRes
internal fun modTagIconRes(tag: String?): Int {
    val norm = tag?.trim()?.uppercase(java.util.Locale.ROOT)?.replace(Regex("""[\s_\-]+"""), " ").orEmpty()
    if (norm.isEmpty()) return R.drawable.ic_mod_all
    val isMachine = Regex("""\bM\.?(?:\s|$)""").containsMatchIn(norm) || "MACHINE" in norm || "AUTO" in norm
    val isVoice = "VOICE" in norm || ("DUB" in norm && "UNDUB" !in norm)
    return when {
        "UNDUB" in norm -> R.drawable.ic_mod_undub
        "60FPS" in norm || "60 FPS" in norm || "WIDESCREEN" in norm || "16:9" in norm || "FPS" in norm -> R.drawable.ic_mod_60fps
        ("RUS" in norm || "RU " in norm || norm.endsWith(" RU")) && isVoice -> R.drawable.ic_mod_rus_voice
        ("ENG" in norm || "EN " in norm || norm.endsWith(" EN")) && isVoice -> R.drawable.ic_mod_eng_voice
        ("RUS" in norm || "RU " in norm || norm.endsWith(" RU")) && isMachine -> R.drawable.ic_mod_m_rus
        ("RUS" in norm || "RU " in norm || norm.endsWith(" RU")) -> R.drawable.ic_mod_rus
        ("ENG" in norm || "EN " in norm || norm.endsWith(" EN")) && isMachine -> R.drawable.ic_mod_m_eng
        ("ENG" in norm || "EN " in norm || norm.endsWith(" EN")) -> R.drawable.ic_mod_eng
        else -> R.drawable.ic_mod_other
    }
}

@Composable
internal fun ModFilterChipsRow(
    selected: RomModFilter,
    totalModCount: Int,
    options: List<RomModFilterOption>,
    onModFilterSelected: (RomModFilter) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(start = 12.dp, end = 12.dp, top = 2.dp, bottom = 6.dp),
) {
    if (options.isEmpty()) return
    val colors = watermelon
    val allModsLabel = stringResource(R.string.rom_filter_mods_all)
    val dropdownOptions = buildList {
        add(Triple<RomModFilter, String, Int>(RomModFilter.NONE, "$allModsLabel ($totalModCount)", R.drawable.ic_mod_all))
        options.forEach { opt ->
            add(Triple<RomModFilter, String, Int>(RomModFilter.SPECIFIC(opt.tag), "${opt.tag} (${opt.count})", modTagIconRes(opt.tag)))
        }
    }
    val activeKey: RomModFilter = when (selected) {
        is RomModFilter.SPECIFIC -> options.firstOrNull { it.tag.equals(selected.tag, ignoreCase = true) }?.let { RomModFilter.SPECIFIC(it.tag) } ?: RomModFilter.NONE
        else -> RomModFilter.NONE
    }
    val activeTriple = dropdownOptions.firstOrNull { it.first == activeKey } ?: dropdownOptions.first()
    Row(
        modifier = modifier.fillMaxWidth().padding(contentPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StormFilterDropdownBox(
            label = activeTriple.second,
            selectedIconRes = activeTriple.third,
            highlighted = activeKey != RomModFilter.NONE,
            accentColor = colors.green,
            options = dropdownOptions,
            selectedKey = activeKey,
            onSelect = { chosen -> if (chosen != selected) onModFilterSelected(chosen) },
            modifier = Modifier.fillMaxWidth(0.58f),
        )
    }
}

@Composable
internal fun SgwUpdatesAvailableBanner(
    updatesCount: Int,
    onOpenUpdates: () -> Unit,
) {
    // Removed per E272: cloud header icon already renders the red numeric badge.
}

@Composable
internal fun MultiplayerInvitePill(onJoin: () -> Unit) {
    val colors = watermelon
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = Modifier
            .height(32.dp)
            .clip(shape)
            .background(colors.green.copy(alpha = 0.14f))
            .border(1.5.dp, colors.green.copy(alpha = 0.55f), shape)
            .clickable(onClick = onJoin)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Pulse()
        Text(
            text = stringResource(R.string.set_multiplayer_title),
            color = colors.text,
            fontFamily = SpaceGrotesk,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Box(
            modifier = Modifier
                .height(24.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(colors.red)
                .padding(horizontal = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = stringResource(R.string.mp_join).uppercase(),
                color = Color.White,
                fontFamily = SpaceGrotesk,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
            )
        }
    }
}

@Composable
internal fun Pulse() {
    val transition = rememberInfiniteTransition(label = "pulse")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1800), RepeatMode.Restart),
        label = "phase",
    )
    Box(Modifier.size(8.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .size(8.dp)
                .scale(1f + phase * 1.6f)
                .alpha(0.75f * (1f - phase))
                .clip(CircleShape)
                .background(watermelon.green),
        )
        Box(
            Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(watermelon.green),
        )
    }
}
