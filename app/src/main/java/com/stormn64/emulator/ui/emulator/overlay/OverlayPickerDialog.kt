package com.stormn64.emulator.ui.emulator.overlay

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Gamepad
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormn64.emulator.R
import com.stormn64.emulator.data.N64Prefs
import com.stormn64.emulator.model.ConsoleSystem
import com.stormn64.emulator.ui.common.LocalIsTvMode
import com.stormn64.emulator.ui.common.StormDsDialogScaffold
import com.stormn64.emulator.ui.common.StormFolderPickerDialog
import com.stormn64.emulator.ui.common.StormFolderPickerLogic
import com.stormn64.emulator.ui.common.StormPickerMode
import com.stormn64.emulator.ui.common.StormPlatformDropdown
import com.stormn64.emulator.ui.common.stormTvFocusRing
import com.stormn64.emulator.ui.emulator.skin.BezelPickerDialog
import com.stormn64.emulator.ui.emulator.skin.BezelRepository
import com.stormn64.emulator.ui.emulator.skin.SystemBezelStyle
import com.stormn64.emulator.ui.theme.WatermelonMono
import com.stormn64.emulator.ui.theme.watermelon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.stormgames.n64.NativeCore

@Composable
fun OverlayPickerDialog(
    initialSystem: ConsoleSystem,
    liveFrameBitmap: Bitmap? = null,
    onShaderChanged: ((ConsoleSystem, String) -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val colors = watermelon
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var activeTab by remember { mutableStateOf(initialSystem) }
    var studioTabIndex by remember { mutableIntStateOf(0) }
    var showBezelDialog by remember { mutableStateOf(false) }
    var showTvBezelPicker by remember { mutableStateOf<ConsoleSystem?>(null) }
    val isTv = LocalIsTvMode.current

    val importBezelUri: (Uri, ConsoleSystem) -> Unit = { uri, targetSys ->
        scope.launch {
            val savedPath = BezelRepository.importCustomBezel(context, uri, targetSys)
            if (savedPath != null) {
                N64Prefs.updateOverlayProfile(targetSys) {
                    it.copy(bezelStyle = SystemBezelStyle.CUSTOM.key, customBezelPath = savedPath)
                }
            }
        }
    }
    val bezelImportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) importBezelUri(uri, activeTab)
    }

    var librashaderReady by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        librashaderReady = withContext(Dispatchers.IO) {
            runCatching { NativeCore.nativeIsLibrashaderAvailable() }.getOrDefault(false)
        }
    }

    val profile = N64Prefs.overlayStateFor(activeTab).value

    StormDsDialogScaffold(
        onDismiss = onDismiss,
        title = stringResource(R.string.overlay_title),
        subtitle = stringResource(R.string.overlay_subtitle),
        icon = Icons.Filled.Gamepad,
        iconTint = colors.green,
        fullScreen = true,
    ) {
        Spacer(Modifier.height(10.dp))

        StormPlatformDropdown(
            selectedSystem = activeTab,
            onSelectSystem = { activeTab = it },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
        )

        Spacer(Modifier.height(8.dp))

        val studioTabs = listOf(
            stringResource(R.string.overlay_tab_appearance),
            stringResource(R.string.overlay_tab_controls),
            stringResource(R.string.overlay_tab_hotkeys),
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max).padding(horizontal = 14.dp),
        ) {
            studioTabs.forEachIndexed { idx, tabLabel ->
                val selected = studioTabIndex == idx
                val tabSrc = remember(idx) { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selected) colors.greenDim else colors.surface2)
                        .border(1.5.dp, if (selected) colors.green else colors.line, RoundedCornerShape(10.dp))
                        .stormTvFocusRing(tabSrc, shape = RoundedCornerShape(10.dp))
                        .clickable(interactionSource = tabSrc, indication = LocalIndication.current) { studioTabIndex = idx }
                        .padding(vertical = 8.dp, horizontal = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = tabLabel,
                        color = if (selected) colors.green else colors.text,
                        fontSize = 12.sp,
                        lineHeight = 15.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        softWrap = true,
                    )
                }
            }
        }

        Column(
            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (studioTabIndex) {
                0 -> OverlayPickerAppearanceTab(activeTab = activeTab, profile = profile, onOpenBezelDialog = { showBezelDialog = true })
                1 -> OverlayPickerControlsTab(activeTab = activeTab, profile = profile, librashaderReady = librashaderReady, liveFrameBitmap = liveFrameBitmap, onShaderChanged = onShaderChanged)
                else -> OverlayHotkeySettingsSection(activeTab = activeTab, profile = profile)
            }
        }
    }

    if (showBezelDialog) {
        BezelPickerDialog(
            initialSystem = activeTab,
            onDismiss = { showBezelDialog = false },
            onImportCustomPng = { targetSys ->
                activeTab = targetSys
                if (isTv) {
                    showTvBezelPicker = targetSys
                } else {
                    StormFolderPickerLogic.safeLaunchSaf(bezelImportLauncher, arrayOf("image/*")) {
                        showTvBezelPicker = targetSys
                    }
                }
            },
        )
    }
    showTvBezelPicker?.let { targetSys ->
        StormFolderPickerDialog(
            mode = StormPickerMode.FILE,
            allowedExtensions = setOf("png", "webp", "jpg", "jpeg"),
            onSelectUri = { uri -> importBezelUri(uri, targetSys) },
            onDismiss = { showTvBezelPicker = null },
        )
    }
}
