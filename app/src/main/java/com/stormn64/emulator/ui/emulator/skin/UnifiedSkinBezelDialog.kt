package com.stormn64.emulator.ui.emulator.skin

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.Slider
import androidx.compose.material.SliderDefaults
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Devices
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormn64.emulator.R
import com.stormn64.emulator.data.N64Prefs
import com.stormn64.emulator.model.ConsoleSystem
import com.stormn64.emulator.ui.common.StormDsDialogScaffold
import com.stormn64.emulator.ui.common.StormPlatformDropdown
import com.stormn64.emulator.ui.common.WatermelonSwitch
import com.stormn64.emulator.ui.common.stormTvFocusRing
import com.stormn64.emulator.ui.theme.Manrope
import com.stormn64.emulator.ui.theme.SpaceGrotesk
import com.stormn64.emulator.ui.theme.WatermelonMono
import com.stormn64.emulator.ui.theme.watermelon
import kotlin.math.roundToInt

/**
 * Block 22 consolidated single window for 3D Skins, Landscape Bezels, and Auto Orientation.
 */
@Composable
fun UnifiedSkinBezelDialog(
    initialSystem: ConsoleSystem,
    initialTab: Int = 0,
    onDismiss: () -> Unit,
    onImportCustomPng: ((ConsoleSystem) -> Unit)? = null,
) {
    val colors = watermelon
    val context = LocalContext.current
    var activeTab by remember(initialSystem) { mutableStateOf(initialSystem) }
    var selectedSection by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 1)) }

    val coreCfg = N64Prefs.coreConfigState.value
    val skinEnabled = coreCfg.consoleSkinEnabled
    val autoSkinBezel = N64Prefs.coreConfigState.value.autoSkinBezelOrientation
    val selectedKey = N64Prefs.skinStateFor(activeTab).value
    val dimming = N64Prefs.skinDimmingStateFor(activeTab).intValue
    val skins = remember(activeTab) { N64SkinId.forSystem(activeTab) }
    val profile = N64Prefs.overlayStateFor(activeTab).value
    val activeBezelStyle = SystemBezelStyle.fromKey(profile.bezelStyle)
    val bezelStyles = remember(profile.customBezelPath) {
        SystemBezelStyle.entries.filter { it != SystemBezelStyle.CUSTOM || profile.customBezelPath.isNotBlank() }
    }

    StormDsDialogScaffold(
        onDismiss = onDismiss,
        title = stringResource(R.string.skin_bezel_unified_title),
        subtitle = stringResource(R.string.skin_bezel_unified_desc),
        icon = Icons.Filled.Devices,
        iconTint = colors.green,
        maxWidth = 820.dp,
        maxHeightFraction = 0.90f,
        showBottomBackButton = true,
    ) {
        Spacer(Modifier.height(8.dp))

        val autoSrc = remember { MutableInteractionSource() }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(colors.surface2)
                .border(1.dp, if (autoSkinBezel) colors.green.copy(alpha = 0.6f) else colors.line, RoundedCornerShape(12.dp))
                .stormTvFocusRing(autoSrc, shape = RoundedCornerShape(12.dp))
                .clickable(interactionSource = autoSrc, indication = LocalIndication.current) {
                    val c = !autoSkinBezel
                    N64Prefs.setAutoSkinBezelOrientation(c, activeTab)
                }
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
                    text = stringResource(R.string.skin_bezel_auto_cascade_hint),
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

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
        ) {
            listOf(
                0 to R.string.pause_skins,
                1 to R.string.bezel_picker_title,
            ).forEach { (tabIdx, labelRes) ->
                val isSel = selectedSection == tabIdx
                val tabSrc = remember(tabIdx) { MutableInteractionSource() }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isSel) colors.green else colors.surface2)
                        .border(1.dp, if (isSel) colors.green else colors.line, RoundedCornerShape(10.dp))
                        .stormTvFocusRing(tabSrc, shape = RoundedCornerShape(10.dp))
                        .clickable(interactionSource = tabSrc, indication = LocalIndication.current) { selectedSection = tabIdx }
                        .padding(vertical = 8.dp, horizontal = 10.dp),
                ) {
                    Text(
                        text = stringResource(labelRes),
                        color = if (isSel) Color(0xFF05060A) else colors.text,
                        fontFamily = SpaceGrotesk,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        StormPlatformDropdown(
            selectedSystem = activeTab,
            onSelectSystem = { activeTab = it },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
        )

        if (selectedSection == 0) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(stringResource(R.string.skin_brightness_fmt, activeTab.label), color = colors.text2, fontSize = 12.sp)
                    Text("$dimming%", color = colors.green, fontFamily = WatermelonMono, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                Slider(
                    value = dimming.toFloat(),
                    onValueChange = { N64Prefs.setSkinDimming(activeTab, it.roundToInt()) },
                    valueRange = 30f..100f,
                    colors = SliderDefaults.colors(
                        thumbColor = colors.green,
                        activeTrackColor = colors.green,
                        inactiveTrackColor = colors.surface3,
                    ),
                )
            }
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentPadding = PaddingValues(12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(skins, key = { "${activeTab.name}_${it.key}" }) { skin ->
                    val isSelected = if (!skinEnabled) skin == N64SkinId.NONE else skin.key.equals(selectedKey, ignoreCase = true)
                    val skinSrc = remember(activeTab, skin.key) { MutableInteractionSource() }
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
                            .stormTvFocusRing(skinSrc, shape = RoundedCornerShape(14.dp))
                            .clickable(interactionSource = skinSrc, indication = LocalIndication.current) {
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
                                .aspectRatio(0.95f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF0A0E17))
                                .border(0.8.dp, colors.line, RoundedCornerShape(10.dp)),
                        ) {
                            SkinMiniPreview(system = activeTab, skinId = skin, dimming = dimming, modifier = Modifier.fillMaxSize())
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
                                    )
                                }
                    }
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (onImportCustomPng != null) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        val impSrc = remember { MutableInteractionSource() }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.greenDim)
                                .border(1.dp, colors.green.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                                .stormTvFocusRing(impSrc, shape = RoundedCornerShape(12.dp))
                                .clickable(interactionSource = impSrc, indication = LocalIndication.current) { onImportCustomPng(activeTab) }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, tint = colors.green, modifier = Modifier.size(20.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.bezel_import_png),
                                    color = colors.text,
                                    fontFamily = SpaceGrotesk,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.5.sp,
                                )
                                Text(
                                    text = stringResource(R.string.bezel_import_png_sub),
                                    color = colors.text2,
                                    fontSize = 10.5.sp,
                                    maxLines = 2,
                                )
                            }
                        }
                    }
                }
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.surface2)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(stringResource(R.string.bezel_dimming_title), color = colors.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Text("${profile.bezelDimmingPercent}%", color = colors.green, fontFamily = WatermelonMono, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        Slider(
                            value = profile.bezelDimmingPercent.toFloat(),
                            onValueChange = { v ->
                                N64Prefs.updateOverlayProfile(activeTab) {
                                    it.copy(bezelDimmingPercent = v.roundToInt().coerceIn(30, 100))
                                }
                            },
                            valueRange = 30f..100f,
                            colors = SliderDefaults.colors(thumbColor = colors.green, activeTrackColor = colors.green),
                            modifier = Modifier.height(32.dp),
                        )
                    }
                }
                items(bezelStyles, key = { "${activeTab.name}_${it.key}" }) { style ->
                    val selected = style == activeBezelStyle
                    val cardSrc = remember(activeTab, style) { MutableInteractionSource() }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) colors.greenDim else colors.surface2)
                            .border(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) colors.green else colors.line,
                                shape = RoundedCornerShape(12.dp),
                            )
                            .stormTvFocusRing(cardSrc, shape = RoundedCornerShape(12.dp))
                            .clickable(interactionSource = cardSrc, indication = LocalIndication.current) {
                                if (style != SystemBezelStyle.NONE && !autoSkinBezel) {
                                    N64Prefs.setConsoleSkinEnabled(false)
                                }
                                N64Prefs.updateOverlayProfile(activeTab) { it.copy(bezelStyle = style.key) }
                            }
                            .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(modifier = Modifier.fillMaxWidth()) {
                            BezelMiniPreview(
                                system = activeTab,
                                style = style,
                                customPath = profile.customBezelPath,
                                modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f),
                            )
                            if (selected) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(4.dp)
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(colors.green),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(Icons.Filled.Check, contentDescription = null, tint = Color(0xFF05060A), modifier = Modifier.size(13.dp))
                                }
                            }
                        }
                        Text(
                            text = stringResource(style.labelRes),
                            color = if (selected) colors.green else colors.text,
                            fontFamily = Manrope,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            lineHeight = 15.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}
