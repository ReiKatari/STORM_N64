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
    contentPadding: PaddingValues = PaddingValues(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 6.dp),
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
    fun platformLabel(filter: RomFilter?): String = when (filter) {
        null -> "${stringResource(R.string.info_platform)}: ${stringResource(R.string.filter_all)}"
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
    fun platformIcon(filter: RomFilter?): Int = when (filter) {
        null -> R.drawable.ic_plat_all
        RomFilter.N64 -> R.drawable.ic_plat_n64
        RomFilter.N64DD -> R.drawable.ic_plat_n64dd
        RomFilter.IQUE -> R.drawable.ic_plat_ique
        RomFilter.ALECK64 -> R.drawable.ic_plat_aleck64
        else -> R.drawable.ic_plat_all
    }

    val isPlatformSelected = selected in platformItems
    val activeCategory = if (selected in categoryItems) selected else RomFilter.ALL
    val activePlatform = if (isPlatformSelected) selected else null
    val categoryHighlighted = activeCategory != RomFilter.ALL || (!isPlatformSelected && !hasActiveModFilter)
    val platformHighlighted = isPlatformSelected
    val accentColor = Color(AppThemeManager.getAccentColor())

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
            modifier = Modifier.weight(1f),
        )
        StormFilterDropdownBox(
            label = platformLabel(activePlatform),
            selectedIconRes = platformIcon(activePlatform),
            highlighted = platformHighlighted,
            accentColor = accentColor,
            options = listOf(Triple(null, platformLabel(null), R.drawable.ic_plat_all)) +
                platformItems.map { Triple(it, platformLabel(it), platformIcon(it)) },
            selectedKey = activePlatform,
            onSelect = { onFilterSelected(it ?: RomFilter.ALL) },
            modifier = Modifier.weight(1f),
        )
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
                .height(38.dp)
                .clip(shape)
                .background(bgColor)
                .border(borderWidth, borderColor, shape)
                .clickable(interactionSource = interactionSource, indication = null) { expanded = true }
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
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
    val rusSelectedBg = Color(0xFF059669)
    val rusBorderColor = Color(0x6610B981)
    val otherSelectedBg = Color(0xFFD97706)
    val otherBorderColor = Color(0x66F59E0B)
    val allModsLabel = stringResource(R.string.rom_filter_mods_all)

    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        item(key = "mod_all") {
            WatermelonChip(
                label = "🧩 $allModsLabel ($totalModCount)",
                selected = selected == RomModFilter.ANY_MOD,
                selectedBg = rusSelectedBg,
                unselectedBorderColor = rusBorderColor,
                fontSize = 9.5.sp,
                cornerRadius = 16.dp,
                horizontalPadding = 10.dp,
                verticalPadding = 5.5.dp,
                onClick = { onModFilterSelected(RomModFilter.ANY_MOD) },
            )
        }
        items(options, key = { it.tag }) { option ->
            val isRus = RomModTagExtractor.isRussianModTag(option.tag)
            val isSelected = selected is RomModFilter.SPECIFIC && selected.tag.equals(option.tag, ignoreCase = true)
            WatermelonChip(
                label = "${option.tag} (${option.count})",
                selected = isSelected,
                selectedBg = if (isRus) rusSelectedBg else otherSelectedBg,
                unselectedBorderColor = if (isRus) rusBorderColor else otherBorderColor,
                fontSize = 9.5.sp,
                cornerRadius = 16.dp,
                horizontalPadding = 10.dp,
                verticalPadding = 5.5.dp,
                onClick = { onModFilterSelected(RomModFilter.SPECIFIC(option.tag)) },
            )
        }
    }
}

@Composable
internal fun SgwUpdatesAvailableBanner(
    updatesCount: Int,
    onOpenUpdates: () -> Unit,
) {
    val colors = watermelon
    var bannerDismissed by rememberSaveable(updatesCount) { mutableStateOf(false) }
    if (bannerDismissed) return
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(colors.greenDim)
            .border(1.dp, colors.green, RoundedCornerShape(10.dp))
            .clickable(onClick = onOpenUpdates)
            .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.sgw_banner_updates_available, updatesCount),
            color = colors.text,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = stringResource(R.string.sgw_banner_open_updates),
            color = colors.green,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        IconButton(
            onClick = { bannerDismissed = true },
            modifier = Modifier.size(40.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.Close,
                contentDescription = stringResource(R.string.close),
                tint = colors.text2,
                modifier = Modifier.size(16.dp),
            )
        }
    }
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
