package com.stormn64.emulator.ui.emulator.skin

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.Slider
import androidx.compose.material.SliderDefaults
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Devices
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import com.stormn64.emulator.R
import com.stormn64.emulator.ui.common.StormDsDialogScaffold
import com.stormn64.emulator.ui.common.StormPlatformDropdown
import com.stormn64.emulator.ui.common.WatermelonSwitch
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormn64.emulator.data.N64Prefs
import com.stormn64.emulator.model.ConsoleSystem
import com.stormn64.emulator.ui.theme.SpaceGrotesk
import com.stormn64.emulator.ui.theme.WatermelonMono
import com.stormn64.emulator.ui.theme.watermelon

@Composable
fun ConsoleSkinPickerDialog(
    initialSystem: ConsoleSystem,
    onDismiss: () -> Unit,
) {
    val colors = watermelon
    val context = LocalContext.current
    var activeTab by remember { mutableStateOf(initialSystem) }

    val selectedKey = N64Prefs.skinStateFor(activeTab).value
    val dimming = N64Prefs.skinDimmingStateFor(activeTab).intValue
    val coreCfg = N64Prefs.coreConfigState.value
    val skinEnabled = coreCfg.consoleSkinEnabled
    val autoSkinBezel = coreCfg.autoSkinBezelOrientation
    val skins = remember(activeTab) { N64SkinId.forSystem(activeTab) }

    StormDsDialogScaffold(
        onDismiss = onDismiss,
        title = stringResource(R.string.skin_title),
        subtitle = stringResource(R.string.skin_subtitle),
        icon = Icons.Filled.Devices,
        iconTint = colors.green,
        maxWidth = 760.dp,
        maxHeightFraction = 0.88f,
        showBottomBackButton = true,
    ) {
        Spacer(Modifier.height(10.dp))

        // Master Toggle: 3D Console Shell ON / OFF (OFF by default)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(colors.surface2)
                .border(1.dp, if (skinEnabled) colors.green.copy(alpha = 0.6f) else colors.line, RoundedCornerShape(12.dp))
                .clickable { N64Prefs.setConsoleSkinEnabled(!skinEnabled) }
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                Text(
                    text = stringResource(R.string.ctrl_skin_enabled),
                    color = colors.text,
                    fontFamily = SpaceGrotesk,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = stringResource(R.string.ctrl_skin_enabled_sub),
                    color = colors.text2,
                    fontSize = 11.sp,
                )
            }
            WatermelonSwitch(
                checked = skinEnabled,
                onCheckedChange = { c -> N64Prefs.setConsoleSkinEnabled(c) },
            )
        }

        Spacer(Modifier.height(6.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(colors.surface2)
                .border(1.dp, if (autoSkinBezel) colors.green.copy(alpha = 0.6f) else colors.line, RoundedCornerShape(12.dp))
                .clickable { N64Prefs.setAutoSkinBezelOrientation(!autoSkinBezel, activeTab) }
                .padding(horizontal = 14.dp, vertical = 9.dp),
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                Text(
                    text = stringResource(R.string.auto_skin_bezel_title),
                    color = colors.text,
                    fontFamily = SpaceGrotesk,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = stringResource(R.string.auto_skin_bezel_sub),
                    color = colors.text2,
                    fontSize = 10.5.sp,
                    lineHeight = 13.5.sp,
                )
            }
            WatermelonSwitch(
                checked = autoSkinBezel,
                onCheckedChange = { c -> N64Prefs.setAutoSkinBezelOrientation(c, activeTab) },
            )
        }

        Spacer(Modifier.height(8.dp))

        StormPlatformDropdown(
            selectedSystem = activeTab,
            onSelectSystem = { activeTab = it },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
        )

        // Night dimming slider
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(stringResource(R.string.skin_brightness_fmt, activeTab.label), color = colors.text2, fontSize = 12.sp)
                Text("$dimming%", color = colors.green, fontFamily = WatermelonMono, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            Slider(
                value = dimming.toFloat(),
                onValueChange = { N64Prefs.setSkinDimming(activeTab, it.toInt()) },
                valueRange = 30f..100f,
                colors = SliderDefaults.colors(
                    thumbColor = colors.green,
                    activeTrackColor = colors.green,
                    inactiveTrackColor = colors.surface3,
                ),
            )
        }

        // 2-Column Live Canvas Preview Grid
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false),
            contentPadding = PaddingValues(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(skins, key = { "${activeTab.name}_${it.key}" }) { skin ->
                val isSelected = if (!skinEnabled) {
                    skin == N64SkinId.NONE
                } else {
                    skin.key.equals(selectedKey, ignoreCase = true)
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (isSelected) colors.green.copy(alpha = 0.14f) else colors.surface2)
                        .border(
                            width = if (isSelected) 2.dp else 1.dp,
                            color = if (isSelected) colors.green else colors.line,
                            shape = RoundedCornerShape(14.dp),
                        )
                        .clickable {
                            if (skin == N64SkinId.NONE) {
                                N64Prefs.setSkinKey(activeTab, N64SkinId.NONE.key)
                                N64Prefs.setConsoleSkinEnabled(false)
                            } else {
                                N64Prefs.setSkinKey(activeTab, skin.key)
                                N64Prefs.setConsoleSkinEnabled(true)
                                if (!autoSkinBezel) {
                                    N64Prefs.updateOverlayProfile(activeTab) { it.copy(bezelStyle = "none") }
                                }
                            }
                        }
                        .padding(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(0.85f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF0A0E17))
                            .border(0.8.dp, colors.line, RoundedCornerShape(10.dp)),
                    ) {
                        SkinMiniPreview(
                            system = activeTab,
                            skinId = skin,
                            dimming = dimming,
                            modifier = Modifier.fillMaxSize(),
                        )
                        if (isSelected) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(6.dp)
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(colors.green),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Filled.Check, contentDescription = null, tint = Color.Black, modifier = Modifier.size(14.dp))
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = skin.localizedLabel(context),
                        color = if (isSelected) colors.green else colors.text,
                        fontFamily = SpaceGrotesk,
                        fontSize = 11.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        minLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        lineHeight = 14.sp,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (skin != N64SkinId.NONE) {
                        Text(
                            text = stringResource(Skin3DRepository.labelResForSkin(skin)),
                            color = if (isSelected) colors.green.copy(alpha = 0.85f) else colors.text2,
                            fontFamily = WatermelonMono,
                            fontSize = 9.5.sp,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SkinMiniPreview(
    system: ConsoleSystem,
    skinId: N64SkinId,
    dimming: Int,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    BoxWithConstraints(modifier = modifier) {
        val wPx = with(density) { maxWidth.toPx() }.toInt().coerceAtLeast(1)
        val hPx = with(density) { maxHeight.toPx() }.toInt().coerceAtLeast(1)
        val rect = remember(wPx, hPx, system, skinId) {
            computeGameViewportRect(wPx, hPx, 256, 240, skinId, 0)
        }

        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF0F2B46), Color(0xFF1D4E89), Color(0xFF38BDF8)),
                    startY = rect.top,
                    endY = rect.bottom,
                ),
                topLeft = Offset(rect.left, rect.top),
                size = Size(rect.width, rect.height),
            )
        }
        ConsoleSkinOverlayView(
            skinId = skinId,
            screenRect = rect,
            dimmingPercent = dimming,
            modifier = Modifier.fillMaxSize(),
        )
    }
}
