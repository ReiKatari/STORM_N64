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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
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
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageBitmapConfig
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.Canvas as ComposeCanvas
import com.stormn64.emulator.R
import com.stormn64.emulator.data.N64Prefs
import com.stormn64.emulator.model.ConsoleSystem
import com.stormn64.emulator.model.SystemOverlayProfile
import com.stormn64.emulator.ui.common.StormDsDialogScaffold
import com.stormn64.emulator.ui.common.StormPlatformDropdown
import com.stormn64.emulator.ui.common.WatermelonSwitch
import com.stormn64.emulator.ui.theme.Manrope
import com.stormn64.emulator.ui.theme.SpaceGrotesk
import com.stormn64.emulator.ui.theme.WatermelonMono
import com.stormn64.emulator.ui.theme.watermelon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@Composable
fun ConsoleBezelOverlayView(
    system: ConsoleSystem,
    profile: SystemOverlayProfile,
    screenRect: Rect,
    modifier: Modifier = Modifier,
) {
    val style = SystemBezelStyle.fromKey(profile.bezelStyle)
    if (style == SystemBezelStyle.NONE) return
    val context = LocalContext.current
    val dimFactor = (profile.bezelDimmingPercent.coerceIn(30, 100) / 100f)
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val wInt = constraints.maxWidth
        val hInt = constraints.maxHeight
        if (wInt <= 1 || hInt <= 1) return@BoxWithConstraints

        val isPortraitLayout = hInt > wInt
        val studioLoadResult by produceState<Pair<ImageBitmap?, BezelRepository.BezelCutoutSpec?>?>(
            initialValue = null,
            system,
            style,
            isPortraitLayout,
            profile.customBezelPath,
            wInt,
            hInt,
        ) {
            value = withContext(Dispatchers.IO) {
                val bmp = if (style == SystemBezelStyle.CUSTOM) {
                    BezelRepository.loadScaledBitmap(profile.customBezelPath, wInt, hInt)
                        ?: BezelRepository.loadStudioBezelBitmap(context, system, SystemBezelStyle.HARDWARE_ART.key, isPortraitLayout, wInt, hInt)
                } else {
                    BezelRepository.loadStudioBezelBitmap(context, system, style.key, isPortraitLayout, wInt, hInt)
                }
                val cutout = if (style == SystemBezelStyle.CUSTOM) {
                    if (profile.customBezelPath.isNotBlank()) null else BezelRepository.getCutoutSpec(context, SystemBezelStyle.HARDWARE_ART.key)
                } else {
                    BezelRepository.getCutoutSpec(context, style.key)
                }
                bmp to cutout
            }
        }
        val loadReady = studioLoadResult != null
        val studioBmp = studioLoadResult?.first
        val manifestCutout = studioLoadResult?.second

        var cachedBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
        var renderedW by remember { mutableIntStateOf(0) }
        var renderedH by remember { mutableIntStateOf(0) }

        LaunchedEffect(wInt, hInt, system, style, loadReady, studioBmp, manifestCutout, screenRect, dimFactor) {
            if (!loadReady) return@LaunchedEffect
            if (renderedW != 0 && (renderedW != wInt || renderedH != hInt)) {
                delay(45L)
            }
            val built = withContext(Dispatchers.Default) {
                val imageBitmap = ImageBitmap(wInt, hInt, ImageBitmapConfig.Argb8888)
                val offscreenCanvas = ComposeCanvas(imageBitmap)
                val drawScope = CanvasDrawScope()
                drawScope.draw(
                    density = density,
                    layoutDirection = layoutDirection,
                    canvas = offscreenCanvas,
                    size = Size(wInt.toFloat(), hInt.toFloat()),
                ) {
                    val holePath = Path().apply {
                        addRoundRect(RoundRect(rect = screenRect, cornerRadius = CornerRadius(6f, 6f)))
                    }
                    clipPath(holePath, clipOp = ClipOp.Difference) {
                        if (studioBmp != null) {
                            drawStudioImageBezelFrame(studioBmp, wInt, hInt, screenRect, dimFactor, manifestCutout)
                        } else {
                            val effectiveStyle = if (style == SystemBezelStyle.CUSTOM) SystemBezelStyle.HARDWARE_ART else style
                            drawProceduralBezelArtwork(size.width, size.height, screenRect, system, effectiveStyle, dimFactor)
                        }
                    }
                    drawBezelInnerFrame(screenRect, bezelThemeFor(system), dimFactor)
                }
                imageBitmap.prepareToDraw()
                imageBitmap
            }
            cachedBitmap = built
            renderedW = wInt
            renderedH = hInt
        }

        val activeBmp = cachedBitmap
        if (activeBmp != null) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val dw = size.width.roundToInt().coerceAtLeast(1)
                val dh = size.height.roundToInt().coerceAtLeast(1)
                if (activeBmp.width == dw && activeBmp.height == dh) {
                    drawImage(activeBmp)
                } else {
                    drawImage(activeBmp, dstSize = IntSize(dw, dh))
                }
            }
        }
    }
}

@Composable
fun BezelMiniPreview(
    system: ConsoleSystem,
    style: SystemBezelStyle,
    customPath: String = "",
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val ctx = LocalContext.current
    val theme = bezelThemeFor(system)

    BoxWithConstraints(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF060810)),
    ) {
        val wPx = with(density) { maxWidth.toPx() }.roundToInt().coerceAtLeast(80)
        val hPx = with(density) { maxHeight.toPx() }.roundToInt().coerceAtLeast(45)

        val previewBitmap = remember(wPx, hPx, system, style, customPath) {
            val bmp = ImageBitmap(wPx, hPx, ImageBitmapConfig.Argb8888)
            val canvas = ComposeCanvas(bmp)
            val scope = CanvasDrawScope()
            scope.draw(density, layoutDirection, canvas, Size(wPx.toFloat(), hPx.toFloat())) {
                val rect = Rect(wPx * 0.21f, hPx * 0.08f, wPx * 0.79f, hPx * 0.92f)
                if (style == SystemBezelStyle.NONE) {
                    drawRect(Color(0xFF0A0D16), size = size)
                } else {
                    val previewBmp = if (style == SystemBezelStyle.CUSTOM) {
                        BezelRepository.loadScaledBitmap(customPath, wPx, hPx)
                            ?: BezelRepository.loadStudioBezelBitmap(ctx, system, SystemBezelStyle.HARDWARE_ART.key, false, wPx, hPx)
                    } else {
                        BezelRepository.loadStudioBezelBitmap(ctx, system, style.key, false, wPx, hPx)
                    }
                    val cutout = if (style == SystemBezelStyle.CUSTOM) {
                        if (customPath.isNotBlank()) null else BezelRepository.getCutoutSpec(ctx, SystemBezelStyle.HARDWARE_ART.key)
                    } else {
                        BezelRepository.getCutoutSpec(ctx, style.key)
                    }
                    val hole = Path().apply { addRoundRect(RoundRect(rect, CornerRadius(4f, 4f))) }
                    clipPath(hole, ClipOp.Difference) {
                        if (previewBmp != null) {
                            drawStudioImageBezelFrame(previewBmp, wPx, hPx, rect, 1f, cutout)
                        } else {
                            drawProceduralBezelArtwork(size.width, size.height, rect, system, if (style == SystemBezelStyle.CUSTOM) SystemBezelStyle.HARDWARE_ART else style, 1f)
                        }
                    }
                    drawBezelInnerFrame(rect, theme, 1f)
                }
                drawRect(
                    brush = Brush.verticalGradient(listOf(Color(0xFF1E293B), Color(0xFF0F172A))),
                    topLeft = Offset(rect.left, rect.top),
                    size = Size(rect.width, rect.height),
                )
            }
            bmp
        }

        Canvas(modifier = Modifier.fillMaxSize()) {
            drawImage(previewBitmap)
        }
    }
}

@Composable
fun BezelPickerDialog(
    initialSystem: ConsoleSystem,
    onDismiss: () -> Unit,
    onImportCustomPng: (ConsoleSystem) -> Unit,
) {
    val colors = watermelon
    var activeTab by remember { mutableStateOf(initialSystem) }
    val profile = N64Prefs.overlayStateFor(activeTab).value
    val autoSkinBezel = N64Prefs.coreConfigState.value.autoSkinBezelOrientation
    val activeStyle = SystemBezelStyle.fromKey(profile.bezelStyle)

    StormDsDialogScaffold(
        onDismiss = onDismiss,
        title = stringResource(R.string.bezel_picker_title),
        icon = Icons.Filled.Wallpaper,
        fullScreen = true,
    ) {
        val styles = remember(profile.customBezelPath) {
            SystemBezelStyle.entries.filter { it != SystemBezelStyle.CUSTOM || profile.customBezelPath.isNotBlank() }
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(text = stringResource(R.string.bezel_auto_adapt_hint), color = colors.text2, fontSize = 11.5.sp)
            }

            item(span = { GridItemSpan(maxLineSpan) }) {
                StormPlatformDropdown(
                    selectedSystem = activeTab,
                    onSelectSystem = { activeTab = it },
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.greenDim)
                        .border(1.dp, colors.green.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                        .clickable { onImportCustomPng(activeTab) }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, tint = colors.green, modifier = Modifier.size(20.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.bezel_import_png), color = colors.text, fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                        Text(stringResource(R.string.bezel_import_png_sub), color = colors.text2, fontSize = 10.5.sp, maxLines = 2, softWrap = true)
                    }
                }
            }

            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.surface2)
                        .border(1.dp, if (autoSkinBezel) colors.green.copy(alpha = 0.6f) else colors.line, RoundedCornerShape(12.dp))
                        .clickable { N64Prefs.setAutoSkinBezelOrientation(!autoSkinBezel, activeTab) }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                        Text(
                            text = stringResource(R.string.auto_skin_bezel_title),
                            color = colors.text,
                            fontFamily = SpaceGrotesk,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.5.sp,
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
                        onValueChange = { v -> N64Prefs.updateOverlayProfile(activeTab) { it.copy(bezelDimmingPercent = v.roundToInt().coerceIn(30, 100)) } },
                        valueRange = 30f..100f,
                        colors = SliderDefaults.colors(thumbColor = colors.green, activeTrackColor = colors.green),
                        modifier = Modifier.height(32.dp),
                    )
                }
            }

            items(styles, key = { it.key }) { style ->
                val selected = style == activeStyle
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (selected) colors.greenDim else colors.surface2)
                        .border(if (selected) 1.5.dp else 1.dp, if (selected) colors.green else colors.line, RoundedCornerShape(12.dp))
                        .clickable {
                            if (style != SystemBezelStyle.NONE && !autoSkinBezel) N64Prefs.setConsoleSkinEnabled(false)
                            N64Prefs.updateOverlayProfile(activeTab) { it.copy(bezelStyle = style.key) }
                        }
                        .padding(start = 9.dp, end = 9.dp, top = 9.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        BezelMiniPreview(activeTab, style, profile.customBezelPath, Modifier.fillMaxWidth().aspectRatio(16f / 9f))
                        if (selected) {
                            Box(modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).size(20.dp).clip(CircleShape).background(colors.green), contentAlignment = Alignment.Center) {
                                Icon(Icons.Filled.Check, contentDescription = null, tint = Color(0xFF05060A), modifier = Modifier.size(13.dp))
                            }
                        }
                    }
                    Text(
                        stringResource(style.labelRes),
                        color = if (selected) colors.green else colors.text,
                        fontFamily = Manrope,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        lineHeight = 15.sp,
                        maxLines = 2,
                        softWrap = true,
                    )
                    Text(
                        stringResource(style.descRes),
                        color = colors.text2,
                        fontSize = 10.5.sp,
                        lineHeight = 13.5.sp,
                        maxLines = 4,
                        softWrap = true,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
