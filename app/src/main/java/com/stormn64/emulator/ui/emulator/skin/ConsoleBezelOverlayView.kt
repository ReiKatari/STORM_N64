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
import androidx.compose.runtime.DisposableEffect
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
        val studioLoadResult by produceState<Pair<BezelRepository.BitmapLease?, BezelRepository.BezelCutoutSpec?>?>(
            initialValue = null,
            system,
            style,
            isPortraitLayout,
            profile.customBezelPath,
            wInt,
            hInt,
        ) {
            value = withContext(Dispatchers.IO) {
                val lease = if (style == SystemBezelStyle.CUSTOM) {
                    BezelRepository.acquireScaledLease(profile.customBezelPath, wInt, hInt)
                        ?: BezelRepository.acquireStudioBezelLease(context, system, SystemBezelStyle.HARDWARE_ART.key, isPortraitLayout, wInt, hInt)
                } else {
                    BezelRepository.acquireStudioBezelLease(context, system, style.key, isPortraitLayout, wInt, hInt)
                }
                val cutout = if (style == SystemBezelStyle.CUSTOM) {
                    if (profile.customBezelPath.isNotBlank()) null else BezelRepository.getCutoutSpec(context, SystemBezelStyle.HARDWARE_ART.key, system)
                } else {
                    BezelRepository.getCutoutSpec(context, style.key, system)
                }
                lease to cutout
            }
        }
        DisposableEffect(studioLoadResult?.first) {
            val activeLease = studioLoadResult?.first
            onDispose { activeLease?.close() }
        }
        val loadReady = studioLoadResult != null
        val studioBmp = studioLoadResult?.first?.imageBitmap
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

        val previewBitmap by produceState<ImageBitmap?>(
            initialValue = null,
            wPx,
            hPx,
            system,
            style,
            customPath,
        ) {
            value = withContext(Dispatchers.IO) {
                val lease = if (style == SystemBezelStyle.NONE) {
                    null
                } else if (style == SystemBezelStyle.CUSTOM) {
                    BezelRepository.acquireScaledLease(customPath, wPx, hPx)
                        ?: BezelRepository.acquireStudioBezelLease(ctx, system, SystemBezelStyle.HARDWARE_ART.key, false, wPx, hPx)
                } else {
                    BezelRepository.acquireStudioBezelLease(ctx, system, style.key, false, wPx, hPx)
                }
                val cutout = if (style == SystemBezelStyle.CUSTOM) {
                    if (customPath.isNotBlank()) null else BezelRepository.getCutoutSpec(ctx, SystemBezelStyle.HARDWARE_ART.key, system)
                } else {
                    BezelRepository.getCutoutSpec(ctx, style.key, system)
                }
                try {
                    val bmp = ImageBitmap(wPx, hPx, ImageBitmapConfig.Argb8888)
                    val canvas = ComposeCanvas(bmp)
                    val scope = CanvasDrawScope()
                    scope.draw(density, layoutDirection, canvas, Size(wPx.toFloat(), hPx.toFloat())) {
                        val rect = Rect(wPx * 0.21f, hPx * 0.08f, wPx * 0.79f, hPx * 0.92f)
                        if (style == SystemBezelStyle.NONE) {
                            drawRect(Color(0xFF0A0D16), size = size)
                        } else {
                            val hole = Path().apply { addRoundRect(RoundRect(rect, CornerRadius(4f, 4f))) }
                            clipPath(hole, clipOp = ClipOp.Difference) {
                                val previewBmp = lease?.imageBitmap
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
                    bmp.prepareToDraw()
                    bmp
                } finally {
                    lease?.close()
                }
            }
        }

        Canvas(modifier = Modifier.fillMaxSize()) {
            previewBitmap?.let { drawImage(it) }
        }
    }
}

@Composable
fun BezelPickerDialog(
    initialSystem: ConsoleSystem,
    onDismiss: () -> Unit,
    onImportCustomPng: (ConsoleSystem) -> Unit,
) {
    UnifiedSkinBezelDialog(
        initialSystem = initialSystem,
        initialTab = 1,
        onDismiss = onDismiss,
        onImportCustomPng = onImportCustomPng,
    )
}
