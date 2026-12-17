package com.stormn64.emulator.ui.common

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.DropdownMenu
import androidx.compose.material.DropdownMenuItem
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormn64.emulator.R
import com.stormn64.emulator.model.ConsoleSystem
import com.stormn64.emulator.ui.theme.SpaceGrotesk
import com.stormn64.emulator.ui.theme.WatermelonMono
import com.stormn64.emulator.ui.theme.watermelon

@DrawableRes
fun platformIconRes(system: ConsoleSystem?): Int = when (system) {
    null -> R.drawable.ic_plat_all
    ConsoleSystem.N64 -> R.drawable.ic_plat_n64
    ConsoleSystem.N64DD -> R.drawable.ic_plat_n64dd
    ConsoleSystem.IQUE -> R.drawable.ic_plat_ique
    ConsoleSystem.ALECK64 -> R.drawable.ic_plat_aleck64
}

data class StormDropdownEntry<T>(
    val key: T,
    val label: String,
    @DrawableRes val iconRes: Int? = null,
    val countBadge: String? = null,
    val vectorIcon: ImageVector? = null,
)

@Composable
fun <T> StormIconDropdown(
    selectedKey: T,
    options: List<StormDropdownEntry<T>>,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    accentColor: Color = watermelon.green,
    pillHeight: Dp = 40.dp,
) {
    val colors = watermelon
    var expanded by remember { mutableStateOf(false) }
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val selectedOption = options.firstOrNull { it.key == selectedKey } ?: options.firstOrNull()
    val shape = RoundedCornerShape(12.dp)
    val bgColor = when {
        highlighted -> accentColor.copy(alpha = if (colors.isDark) 0.16f else 0.12f)
        colors.isDark -> colors.surface2
        else -> colors.surface3
    }
    val borderColor = when {
        isFocused -> Color(0xFF00E5FF)
        highlighted -> accentColor.copy(alpha = 0.72f)
        else -> colors.line
    }
    val borderWidth = if (isFocused) 2.dp else if (highlighted) 1.25.dp else 1.dp

    Box(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(pillHeight)
                .clip(shape)
                .background(bgColor)
                .border(borderWidth, borderColor, shape)
                .stormTvFocusRing(interactionSource, shape = shape)
                .clickable(interactionSource = interactionSource, indication = null) { expanded = true }
                .padding(horizontal = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val triggerIconRes = selectedOption?.iconRes
            val triggerVec = selectedOption?.vectorIcon
            if (triggerIconRes != null) {
                Image(
                    painter = painterResource(triggerIconRes),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(20.dp).clip(RoundedCornerShape(4.dp)),
                )
                Spacer(Modifier.width(8.dp))
            } else if (triggerVec != null) {
                Icon(
                    imageVector = triggerVec,
                    contentDescription = null,
                    tint = if (highlighted) accentColor else colors.text2,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = selectedOption?.label.orEmpty(),
                color = if (highlighted) accentColor else colors.text,
                fontFamily = SpaceGrotesk,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(end = 6.dp),
            )
            val triggerBadge = selectedOption?.countBadge
            if (!triggerBadge.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (highlighted) accentColor.copy(alpha = 0.20f) else colors.surface)
                        .border(1.dp, if (highlighted) accentColor.copy(alpha = 0.5f) else colors.line, RoundedCornerShape(6.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = triggerBadge,
                        color = if (highlighted) accentColor else colors.text2,
                        fontFamily = WatermelonMono,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                }
                Spacer(Modifier.width(6.dp))
            }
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
                .heightIn(max = 380.dp),
        ) {
            StormPopupImmersiveEffect()
            options.forEach { opt ->
                val isSelected = opt.key == selectedKey
                DropdownMenuItem(
                    onClick = {
                        expanded = false
                        onSelect(opt.key)
                    },
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (opt.iconRes != null) {
                            Image(
                                painter = painterResource(opt.iconRes),
                                contentDescription = null,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.size(20.dp).clip(RoundedCornerShape(4.dp)),
                            )
                            Spacer(Modifier.width(9.dp))
                        } else if (opt.vectorIcon != null) {
                            Icon(
                                imageVector = opt.vectorIcon,
                                contentDescription = null,
                                tint = if (isSelected) accentColor else colors.text2,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(9.dp))
                        }
                        Text(
                            text = opt.label,
                            color = if (isSelected) accentColor else colors.text,
                            fontFamily = SpaceGrotesk,
                            fontSize = 12.5.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).padding(end = 8.dp),
                        )
                        if (!opt.countBadge.isNullOrBlank()) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (isSelected) accentColor.copy(alpha = 0.16f) else colors.surface2)
                                    .border(1.dp, if (isSelected) accentColor.copy(alpha = 0.45f) else colors.line, RoundedCornerShape(6.dp))
                                    .padding(horizontal = 6.dp, vertical = 1.5.dp),
                            ) {
                                Text(
                                    text = opt.countBadge,
                                    color = if (isSelected) accentColor else colors.text2,
                                    fontFamily = WatermelonMono,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                )
                            }
                            Spacer(Modifier.width(6.dp))
                        }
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
fun StormPlatformDropdown(
    selectedSystem: ConsoleSystem,
    onSelectSystem: (ConsoleSystem) -> Unit,
    modifier: Modifier = Modifier,
    counts: Map<ConsoleSystem, Int>? = null,
    accentColor: Color = watermelon.green,
    highlighted: Boolean = false,
) {
    val options = remember(counts) {
        ConsoleSystem.entries.map { sys ->
            StormDropdownEntry(
                key = sys,
                label = sys.label,
                iconRes = platformIconRes(sys),
                countBadge = counts?.get(sys)?.toString(),
            )
        }
    }
    StormIconDropdown(
        selectedKey = selectedSystem,
        options = options,
        onSelect = onSelectSystem,
        modifier = modifier,
        highlighted = highlighted,
        accentColor = accentColor,
    )
}
