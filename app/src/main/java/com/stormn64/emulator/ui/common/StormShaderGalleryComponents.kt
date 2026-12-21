@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package com.stormn64.emulator.ui.common

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.documentfile.provider.DocumentFile
import com.stormn64.emulator.R
import com.stormn64.emulator.data.RetroArchShaderPreset
import com.stormn64.emulator.data.ShaderRepository
import com.stormn64.emulator.model.ConsoleSystem
import com.stormn64.emulator.ui.theme.SpaceGrotesk
import com.stormn64.emulator.ui.theme.WatermelonMono
import com.stormn64.emulator.ui.theme.watermelon
import com.stormn64.emulator.utils.DirectoryPickerContract
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.stormgames.n64.NativeCore
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow

enum class ShaderGalleryCategory(@StringRes val labelRes: Int, val key: String) {
    ALL(R.string.shader_cat_all, "all"),
    BUILTIN(R.string.shader_cat_builtin, "builtin"),
    FEATURED(R.string.shader_cat_featured, "featured"),
    CRT(R.string.shader_cat_crt_short, "crt"),
    PIXEL(R.string.shader_cat_pixel_short, "pixel"),
    UPSCALE(R.string.shader_cat_upscale_short, "upscale"),
    ANALOG(R.string.shader_cat_analog_short, "analog"),
    HANDHELD(R.string.shader_cat_handheld_short, "handheld"),
    CUSTOM(R.string.shader_cat_custom_short, "custom"),
}

enum class ShaderPreviewMode(@StringRes val labelRes: Int) {
    SPLIT(R.string.shader_preview_split),
    AFTER(R.string.shader_preview_mode_after),
    BEFORE(R.string.shader_preview_mode_before),
}

data class BuiltinDisplayFilterDef(
    val mode: Int,
    @StringRes val titleRes: Int,
    @StringRes val descRes: Int,
    val category: ShaderGalleryCategory,
    val featured: Boolean = false,
)

val BUILTIN_DISPLAY_FILTERS = listOf(
    BuiltinDisplayFilterDef(NativeCore.FILTER_CRT_SCANLINES, R.string.filter_crt_scanlines, R.string.filter_crt_scanlines_desc, ShaderGalleryCategory.CRT, featured = true),
    BuiltinDisplayFilterDef(NativeCore.FILTER_SHARP_BILINEAR, R.string.filter_sharp_bilinear, R.string.filter_sharp_bilinear_desc, ShaderGalleryCategory.PIXEL, featured = true),
    BuiltinDisplayFilterDef(NativeCore.FILTER_FSR1, R.string.filter_fsr1, R.string.filter_fsr1_desc, ShaderGalleryCategory.UPSCALE, featured = true),
    BuiltinDisplayFilterDef(NativeCore.FILTER_FSR3, R.string.filter_fsr3, R.string.filter_fsr3_desc, ShaderGalleryCategory.UPSCALE, featured = true),
    BuiltinDisplayFilterDef(NativeCore.FILTER_XBRZ_LITE, R.string.filter_xbrz_lite, R.string.filter_xbrz_lite_desc, ShaderGalleryCategory.UPSCALE, featured = true),
    BuiltinDisplayFilterDef(NativeCore.FILTER_NEAREST, R.string.filter_nearest, R.string.filter_nearest_desc, ShaderGalleryCategory.PIXEL),
    BuiltinDisplayFilterDef(NativeCore.FILTER_BILINEAR, R.string.filter_bilinear, R.string.filter_bilinear_desc, ShaderGalleryCategory.PIXEL),
    BuiltinDisplayFilterDef(NativeCore.FILTER_RGB_SUBPIXEL, R.string.filter_rgb_subpixel, R.string.filter_rgb_subpixel_desc, ShaderGalleryCategory.HANDHELD, featured = true),
    BuiltinDisplayFilterDef(NativeCore.FILTER_LCD_GRID, R.string.filter_lcd_grid, R.string.filter_lcd_grid_desc, ShaderGalleryCategory.HANDHELD, featured = true),
)

internal sealed interface GalleryEntry {
    val stableKey: String
    data class BuiltinFilter(val def: BuiltinDisplayFilterDef) : GalleryEntry {
        override val stableKey: String = "builtin_${def.mode}"
    }
    data class SlangpPreset(val preset: RetroArchShaderPreset) : GalleryEntry {
        override val stableKey: String = "slangp_${preset.id}_${ShaderRepository.normalizeShaderPath(preset.path)}"
    }
}

internal fun resolveActiveGallerySelectionKey(
    entries: List<GalleryEntry>,
    stagedFilter: Int,
    stagedSlangpPath: String,
): String? {
    val normalizedTarget = ShaderRepository.normalizeShaderPath(stagedSlangpPath)
    if (normalizedTarget.isNotBlank()) {
        val exactPathMatch = entries.firstOrNull { entry ->
            entry is GalleryEntry.SlangpPreset &&
                ShaderRepository.normalizeShaderPath(entry.preset.path).equals(normalizedTarget, ignoreCase = true)
        }
        if (exactPathMatch != null) return exactPathMatch.stableKey
        val trimmedTarget = stagedSlangpPath.trim()
        val exactIdMatch = entries.firstOrNull { entry ->
            entry is GalleryEntry.SlangpPreset &&
                entry.preset.id.isNotBlank() &&
                entry.preset.id.equals(trimmedTarget, ignoreCase = true)
        }
        return exactIdMatch?.stableKey
    }
    return entries.firstOrNull { entry ->
        entry is GalleryEntry.BuiltinFilter && entry.def.mode == stagedFilter
    }?.stableKey
}

private fun presetMatchesCategory(preset: RetroArchShaderPreset, cat: ShaderGalleryCategory): Boolean {
    if (cat == ShaderGalleryCategory.ALL) return true
    if (cat == ShaderGalleryCategory.BUILTIN) return false
    if (cat == ShaderGalleryCategory.FEATURED) return preset.featured
    if (cat == ShaderGalleryCategory.CUSTOM) return !preset.isBuiltIn || preset.category.equals("custom", ignoreCase = true)
    val c = preset.category.lowercase()
    return when (cat) {
        ShaderGalleryCategory.HANDHELD -> c.contains("handheld") || c.contains("lcd")
        ShaderGalleryCategory.CRT -> c.contains("crt")
        ShaderGalleryCategory.PIXEL -> c.contains("pixel") || c.contains("sharp")
        ShaderGalleryCategory.UPSCALE -> c.contains("upscale") || c.contains("fsr") || c.contains("aa")
        ShaderGalleryCategory.ANALOG -> c.contains("analog") || c.contains("color") || c.contains("fx")
        else -> true
    }
}

internal class ShaderGalleryCatalogState(
    val activeLabel: String,
    val filteredEntries: List<GalleryEntry>,
    val activeCategory: ShaderGalleryCategory,
    val onCategoryChange: (ShaderGalleryCategory) -> Unit,
    val searchQuery: String,
    val onSearchQueryChange: (String) -> Unit,
    val onImportFile: () -> Unit,
    val onImportFolder: () -> Unit,
)

@Composable
internal fun rememberShaderGalleryCatalogState(
    stagedFilter: Int,
    stagedSlangpPath: String,
    isMaxPerformance: Boolean,
    initialCategory: ShaderGalleryCategory,
    onSelectSlangpPreset: (RetroArchShaderPreset) -> Unit,
): ShaderGalleryCatalogState {
    val context = LocalContext.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()

    var activeCategory by remember(initialCategory) { mutableStateOf(initialCategory) }
    var searchQuery by remember { mutableStateOf("") }
    var refreshTick by remember { mutableIntStateOf(0) }
    var raPresets by remember { mutableStateOf<List<RetroArchShaderPreset>>(emptyList()) }

    LaunchedEffect(refreshTick) {
        raPresets = withContext(Dispatchers.IO) { ShaderRepository.listPresets(context) }
    }

    val importFileUri: (Uri, String?) -> Unit = { uri, fallbackName ->
        scope.launch {
            val docName = runCatching { DocumentFile.fromSingleUri(context, uri)?.name }.getOrNull() ?: fallbackName
            val imported = ShaderRepository.importCustomShader(context, uri, docName)
            if (imported != null) {
                refreshTick++
                activeCategory = ShaderGalleryCategory.CUSTOM
                onSelectSlangpPreset(imported)
                Toast.makeText(context, resources.getString(R.string.overlay_shader_added_fmt, imported.name), Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, resources.getString(R.string.overlay_shader_import_fail), Toast.LENGTH_SHORT).show()
            }
        }
    }

    val importFolderUri: (Uri) -> Unit = { uri ->
        scope.launch {
            val imported = ShaderRepository.importCustomShaderFolder(context, uri)
            if (imported.isNotEmpty()) {
                refreshTick++
                activeCategory = ShaderGalleryCategory.CUSTOM
                onSelectSlangpPreset(imported.first())
                Toast.makeText(context, resources.getString(R.string.overlay_shader_added_fmt, "${imported.size} .slangp"), Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, resources.getString(R.string.overlay_shader_import_fail), Toast.LENGTH_SHORT).show()
            }
        }
    }

    val fileImportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) importFileUri(uri, uri.lastPathSegment)
    }

    val folderImportLauncher = rememberLauncherForActivityResult(DirectoryPickerContract()) { uri ->
        if (uri != null) importFolderUri(uri)
    }

    var tvPickerMode by remember { mutableStateOf<StormPickerMode?>(null) }
    tvPickerMode?.let { pMode ->
        StormFolderPickerDialog(
            mode = pMode,
            allowedExtensions = if (pMode == StormPickerMode.FILE) setOf("slangp", "slang", "glslp", "glsl", "zip") else emptySet(),
            onSelectUri = { uri ->
                if (pMode == StormPickerMode.FOLDER) importFolderUri(uri) else importFileUri(uri, uri.lastPathSegment)
            },
            onDismiss = { tvPickerMode = null },
        )
    }

    val activeLabel = remember(stagedFilter, stagedSlangpPath, raPresets) {
        if (stagedSlangpPath.isNotBlank()) {
            val normTarget = ShaderRepository.normalizeShaderPath(stagedSlangpPath)
            raPresets.firstOrNull {
                ShaderRepository.normalizeShaderPath(it.path).equals(normTarget, ignoreCase = true) ||
                    (it.id.isNotBlank() && it.id.equals(stagedSlangpPath.trim(), ignoreCase = true))
            }?.localizedName(context)
                ?: stagedSlangpPath.substringAfterLast('/').substringAfterLast('\\')
        } else {
            val def = BUILTIN_DISPLAY_FILTERS.firstOrNull { it.mode == stagedFilter }
            if (def != null) resources.getString(def.titleRes) else resources.getString(R.string.filter_nearest)
        }
    }

    val queryLower = searchQuery.trim().lowercase()
    val filteredEntries = remember(activeCategory, queryLower, raPresets, isMaxPerformance) {
        val list = ArrayList<GalleryEntry>()
        val seenKeys = HashSet<String>()
        for (def in BUILTIN_DISPLAY_FILTERS) {
            val catMatch = when (activeCategory) {
                ShaderGalleryCategory.ALL, ShaderGalleryCategory.BUILTIN -> true
                ShaderGalleryCategory.FEATURED -> def.featured
                else -> def.category == activeCategory
            }
            if (!catMatch) continue
            val name = resources.getString(def.titleRes)
            val desc = resources.getString(def.descRes)
            if (queryLower.isBlank() || name.lowercase().contains(queryLower) || desc.lowercase().contains(queryLower)) {
                val entry = GalleryEntry.BuiltinFilter(def)
                if (seenKeys.add(entry.stableKey)) list.add(entry)
            }
        }
        val dedupedPresets = ShaderRepository.deduplicatePresets(raPresets)
        for (preset in dedupedPresets) {
            if (preset.path.isBlank() || !presetMatchesCategory(preset, activeCategory)) continue
            val name = preset.localizedName(context)
            val desc = if (preset.descriptionRes != 0) resources.getString(preset.descriptionRes) else preset.description
            if (queryLower.isBlank() || name.lowercase().contains(queryLower) || desc.lowercase().contains(queryLower) || preset.id.lowercase().contains(queryLower)) {
                val entry = GalleryEntry.SlangpPreset(preset)
                if (seenKeys.add(entry.stableKey)) list.add(entry)
            }
        }
        list
    }

    return ShaderGalleryCatalogState(
        activeLabel = activeLabel,
        filteredEntries = filteredEntries,
        activeCategory = activeCategory,
        onCategoryChange = { activeCategory = it },
        searchQuery = searchQuery,
        onSearchQueryChange = { searchQuery = it },
        onImportFile = {
            if (StormTvMode.isTv(context)) {
                tvPickerMode = StormPickerMode.FILE
            } else {
                StormFolderPickerLogic.safeLaunchSaf(fileImportLauncher, arrayOf("*/*")) {
                    tvPickerMode = StormPickerMode.FILE
                }
            }
        },
        onImportFolder = {
            if (StormTvMode.isTv(context)) {
                tvPickerMode = StormPickerMode.FOLDER
            } else {
                StormFolderPickerLogic.safeLaunchSaf(folderImportLauncher, null) {
                    tvPickerMode = StormPickerMode.FOLDER
                }
            }
        },
    )
}

@Composable
internal fun ShaderSearchAndImportRow(
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onImportFile: () -> Unit,
    onImportFolder: () -> Unit,
    trailingCloseButton: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val colors = watermelon
    Row(modifier = modifier.fillMaxWidth().height(38.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f).padding(vertical = 6.dp).clip(RoundedCornerShape(10.dp)).background(colors.surface).border(1.dp, colors.line, RoundedCornerShape(10.dp)).padding(horizontal = 10.dp),
        ) {
            Icon(Icons.Filled.Search, contentDescription = null, tint = colors.text3, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (searchQuery.isEmpty()) Text(stringResource(R.string.shader_search_hint), color = colors.text3, fontFamily = SpaceGrotesk, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                BasicTextField(value = searchQuery, onValueChange = onSearchQueryChange, singleLine = true, textStyle = TextStyle(color = colors.text, fontFamily = SpaceGrotesk, fontSize = 12.sp), cursorBrush = SolidColor(colors.green), modifier = Modifier.fillMaxWidth())
            }
            if (searchQuery.isNotEmpty()) {
                val clearSrc = remember { MutableInteractionSource() }
                Icon(
                    Icons.Filled.Close,
                    contentDescription = stringResource(R.string.clear),
                    tint = colors.text3,
                    modifier = Modifier
                        .size(16.dp)
                        .stormTvFocusRing(clearSrc, shape = CircleShape)
                        .clickable(interactionSource = clearSrc, indication = LocalIndication.current) { onSearchQueryChange("") },
                )
            }
        }
        val importFileSrc = remember { MutableInteractionSource() }
        val importFolderSrc = remember { MutableInteractionSource() }
        Box(
            modifier = Modifier
                .padding(vertical = 6.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(colors.surface2)
                .border(1.dp, colors.line, RoundedCornerShape(10.dp))
                .stormTvFocusRing(importFileSrc, shape = RoundedCornerShape(10.dp))
                .clickable(interactionSource = importFileSrc, indication = LocalIndication.current, onClick = onImportFile)
                .padding(horizontal = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(Icons.Filled.Add, contentDescription = null, tint = colors.green, modifier = Modifier.size(14.dp))
                Text(".slangp", color = colors.text, fontFamily = WatermelonMono, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        Box(
            modifier = Modifier
                .padding(vertical = 6.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(colors.surface2)
                .border(1.dp, colors.line, RoundedCornerShape(10.dp))
                .stormTvFocusRing(importFolderSrc, shape = RoundedCornerShape(10.dp))
                .clickable(interactionSource = importFolderSrc, indication = LocalIndication.current, onClick = onImportFolder)
                .padding(horizontal = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(Icons.Filled.FolderOpen, contentDescription = null, tint = colors.green, modifier = Modifier.size(14.dp))
                Text(stringResource(R.string.shader_import_folder), color = colors.text, fontFamily = SpaceGrotesk, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
        }
        trailingCloseButton?.invoke()
    }
}

@Composable
internal fun ShaderCategoryChipStrip(
    activeCategory: ShaderGalleryCategory,
    onSelectCategory: (ShaderGalleryCategory) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = watermelon
    FlowRow(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        ShaderGalleryCategory.entries.forEach { cat ->
            val selected = activeCategory == cat
            val catSrc = remember(cat) { MutableInteractionSource() }
            Box(
                modifier = Modifier.padding(vertical = 6.dp).clip(RoundedCornerShape(8.dp))
                    .background(if (selected) colors.greenDim else colors.surface2)
                    .border(1.dp, if (selected) colors.green else colors.line, RoundedCornerShape(8.dp))
                    .stormTvFocusRing(catSrc, shape = RoundedCornerShape(8.dp))
                    .clickable(interactionSource = catSrc, indication = LocalIndication.current) { onSelectCategory(cat) }
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(stringResource(cat.labelRes), color = if (selected) colors.green else colors.text2, fontFamily = SpaceGrotesk, fontSize = 11.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, maxLines = 1)
            }
        }
    }
}

@Composable
internal fun ShaderPlatformChipStrip(
    activeSystem: ConsoleSystem,
    onSelectSystem: (ConsoleSystem) -> Unit,
    modifier: Modifier = Modifier,
) {
    StormPlatformDropdown(
        selectedSystem = activeSystem,
        onSelectSystem = onSelectSystem,
        modifier = modifier.fillMaxWidth(),
    )
}

@Composable
internal fun ShaderGalleryEntriesList(
    entries: List<GalleryEntry>,
    stagedFilter: Int,
    stagedSlangpPath: String,
    isMaxPerformance: Boolean,
    compactCards: Boolean,
    onSelectBuiltinFilter: (Int) -> Unit,
    onSelectSlangpPreset: (RetroArchShaderPreset) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = watermelon
    if (entries.isEmpty()) {
        Box(
            modifier = modifier.fillMaxWidth().heightIn(min = 90.dp).clip(RoundedCornerShape(12.dp)).background(colors.surface).border(1.dp, colors.line, RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Text(stringResource(R.string.shader_gallery_empty), color = colors.text3, fontFamily = SpaceGrotesk, fontSize = 12.sp)
        }
    } else {
        val activeSelectionKey = remember(entries, stagedFilter, stagedSlangpPath) {
            resolveActiveGallerySelectionKey(entries, stagedFilter, stagedSlangpPath)
        }
        LazyColumn(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(if (compactCards) 5.dp else 6.dp)) {
            items(entries, key = { it.stableKey }) { entry ->
                val isRowSelected = entry.stableKey == activeSelectionKey
                when (entry) {
                    is GalleryEntry.BuiltinFilter -> {
                        val def = entry.def
                        val locked = def.mode == NativeCore.FILTER_FSR3 && isMaxPerformance
                        ShaderGalleryItemRow(
                            title = stringResource(def.titleRes),
                            subtitle = stringResource(def.descRes),
                            badge = stringResource(R.string.shader_cat_builtin),
                            selected = isRowSelected,
                            locked = locked,
                            compact = compactCards,
                            onClick = { if (!locked) onSelectBuiltinFilter(def.mode) },
                        )
                    }
                    is GalleryEntry.SlangpPreset -> {
                        val p = entry.preset
                        ShaderGalleryItemRow(
                            title = p.localizedName(),
                            subtitle = p.localizedDescription(),
                            badge = if (p.isBuiltIn) ".slangp" else stringResource(R.string.shader_cat_custom_short),
                            selected = isRowSelected,
                            locked = false,
                            compact = compactCards,
                            onClick = { onSelectSlangpPreset(p) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ShaderGalleryItemRow(
    title: String,
    subtitle: String,
    badge: String,
    selected: Boolean,
    locked: Boolean,
    compact: Boolean,
    onClick: () -> Unit,
) {
    val colors = watermelon
    val rowSrc = remember(title) { MutableInteractionSource() }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
            .background(if (selected) colors.greenDim else colors.surface2)
            .border(1.dp, if (selected) colors.green else colors.line, RoundedCornerShape(10.dp))
            .stormTvFocusRing(rowSrc, shape = RoundedCornerShape(10.dp))
            .clickable(interactionSource = rowSrc, indication = LocalIndication.current, enabled = !locked, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = if (compact) 8.dp else 9.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(title, color = if (locked) colors.text3 else if (selected) colors.green else colors.text, fontFamily = SpaceGrotesk, fontSize = if (compact) 12.5.sp else 13.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                Box(modifier = Modifier.clip(RoundedCornerShape(5.dp)).background(colors.bg).border(1.dp, colors.line, RoundedCornerShape(5.dp)).padding(horizontal = 5.dp, vertical = 1.dp)) {
                    Text(badge, color = colors.text3, fontFamily = WatermelonMono, fontSize = 9.sp)
                }
            }
            if (subtitle.isNotBlank()) {
                Spacer(Modifier.height(if (compact) 1.dp else 2.dp))
                Text(subtitle, color = colors.text2, fontFamily = SpaceGrotesk, fontSize = if (compact) 10.5.sp else 11.sp, lineHeight = if (compact) 13.sp else 14.sp, maxLines = if (compact) 1 else 2, overflow = TextOverflow.Ellipsis)
            }
        }
        Spacer(Modifier.width(8.dp))
        when {
            locked -> Icon(Icons.Filled.Lock, contentDescription = null, tint = colors.text3, modifier = Modifier.size(16.dp))
            selected -> Box(modifier = Modifier.size(20.dp).clip(CircleShape).background(colors.green), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Check, contentDescription = null, tint = Color.Black, modifier = Modifier.size(13.dp))
            }
        }
    }
}

@Composable
internal fun ShaderGalleryActionFooter(
    onCancel: () -> Unit,
    onApply: () -> Unit,
    buttonHeight: Int = 42,
    modifier: Modifier = Modifier,
) {
    val colors = watermelon
    val cancelSrc = remember { MutableInteractionSource() }
    val applySrc = remember { MutableInteractionSource() }
    Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(
            modifier = Modifier.weight(1f).height(buttonHeight.dp).clip(RoundedCornerShape(10.dp))
                .background(colors.surface2).border(1.dp, colors.line, RoundedCornerShape(10.dp))
                .stormTvFocusRing(cancelSrc, shape = RoundedCornerShape(10.dp))
                .clickable(interactionSource = cancelSrc, indication = LocalIndication.current, onClick = onCancel),
            contentAlignment = Alignment.Center,
        ) {
            Text(stringResource(R.string.cancel), color = colors.text, fontFamily = SpaceGrotesk, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
        Box(
            modifier = Modifier.weight(1f).height(buttonHeight.dp).clip(RoundedCornerShape(10.dp))
                .background(colors.green)
                .stormTvFocusRing(applySrc, shape = RoundedCornerShape(10.dp))
                .clickable(interactionSource = applySrc, indication = LocalIndication.current, onClick = onApply),
            contentAlignment = Alignment.Center,
        ) {
            Text(stringResource(R.string.apply), color = Color.Black, fontFamily = SpaceGrotesk, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
internal fun ShaderGalleryTopBar(
    subtitle: String,
    showCloseButton: Boolean,
    onDismiss: () -> Unit,
    heightDp: Int = 46,
) {
    val colors = watermelon
    Row(modifier = Modifier.fillMaxWidth().height(heightDp.dp).background(colors.surface).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.size(28.dp).clip(RoundedCornerShape(8.dp)).background(colors.greenDim).border(1.dp, colors.green.copy(alpha = 0.5f), RoundedCornerShape(8.dp)), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.AutoFixHigh, contentDescription = null, tint = colors.green, modifier = Modifier.size(16.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(stringResource(R.string.shader_gallery_title), color = colors.text, fontFamily = SpaceGrotesk, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, color = colors.text2, fontFamily = WatermelonMono, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (showCloseButton) {
            Spacer(Modifier.width(8.dp))
            val closeSrc = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier.size(32.dp).clip(RoundedCornerShape(8.dp)).background(colors.surface2)
                    .border(1.dp, colors.line, RoundedCornerShape(8.dp))
                    .stormTvFocusRing(closeSrc, shape = RoundedCornerShape(8.dp))
                    .clickable(interactionSource = closeSrc, indication = LocalIndication.current, onClick = onDismiss),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.close), tint = colors.text2, modifier = Modifier.size(16.dp))
            }
        }
    }
}
