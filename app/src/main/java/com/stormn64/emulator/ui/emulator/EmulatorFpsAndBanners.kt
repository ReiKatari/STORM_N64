package com.stormn64.emulator.ui.emulator

import android.net.Uri
import androidx.activity.result.ActivityResultLauncher
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.IntState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormn64.emulator.data.N64Prefs
import com.stormn64.emulator.data.RetroAchievementsClient
import com.stormn64.emulator.data.RomRepository
import com.stormn64.emulator.model.CheatItem
import com.stormn64.emulator.model.ConsoleSystem
import com.stormn64.emulator.model.N64CoreConfig
import com.stormn64.emulator.model.RomEntry
import com.stormn64.emulator.ui.common.StormFolderPickerDialog
import com.stormn64.emulator.ui.common.StormFolderPickerLogic
import com.stormn64.emulator.ui.common.StormPickerMode
import com.stormn64.emulator.ui.common.stormBottomSystemBarPadding
import com.stormn64.emulator.ui.common.stormHorizontalSafePadding
import com.stormn64.emulator.ui.common.stormTopSystemBarPadding
import com.stormn64.emulator.ui.emulator.overlay.OverlayPickerDialog
import com.stormn64.emulator.ui.emulator.skin.ConsoleSkinPickerDialog
import com.stormn64.emulator.ui.ra.RaChallengeOverlayStrip
import com.stormn64.emulator.ui.ra.RaLeaderboardTrackerPill
import com.stormn64.emulator.ui.ra.RaMeasuredPill
import com.stormn64.emulator.ui.ra.RaStartupSessionBanner
import com.stormn64.emulator.ui.ra.RaSwitchToHardcoreConfirmDialog
import com.stormn64.emulator.ui.ra.RaUnlockToastCard
import com.stormn64.emulator.ui.ra.RetroAchievementsAccountDialog
import com.stormn64.emulator.ui.theme.SpaceGrotesk
import com.stormn64.emulator.ui.theme.WatermelonMono
import ru.stormgames.n64.NativeCore
import java.util.UUID
import kotlin.concurrent.withLock
import kotlin.math.roundToInt

internal enum class TvFilePickerPurpose {
    PATCH,
    TPAK_ROM,
    TPAK_SAVE,
    DD_DISK,
}

@Composable
internal fun BoxScope.EmulatorToastsAndBanners(
    coreCfg: N64CoreConfig,
    showFloatingFps: Boolean,
    gameRect: Rect,
    fpsState: IntState,
    raBridge: EmulatorRaBridge,
    statusToast: String?,
) {
    if (showFloatingFps) {
        val fpsAlign = when (coreCfg.fpsCounterPosition) {
            1 -> Alignment.TopEnd
            2 -> Alignment.BottomStart
            3 -> Alignment.BottomEnd
            else -> Alignment.TopStart
        }
        val density = LocalDensity.current
        val fpsBoxMod = if (!gameRect.isEmpty) {
            Modifier
                .offset { IntOffset(gameRect.left.roundToInt(), gameRect.top.roundToInt()) }
                .size(with(density) { gameRect.width.toDp() }, with(density) { gameRect.height.toDp() })
                .padding(horizontal = 8.dp, vertical = 6.dp)
        } else {
            val isTop = coreCfg.fpsCounterPosition == 0 || coreCfg.fpsCounterPosition == 1
            Modifier
                .fillMaxSize()
                .then(if (isTop) Modifier.stormTopSystemBarPadding() else Modifier.stormBottomSystemBarPadding())
                .stormHorizontalSafePadding()
                .padding(horizontal = 12.dp, vertical = 10.dp)
        }
        Box(modifier = fpsBoxMod) {
            EmulatorFpsBadge(fpsState = fpsState, modifier = Modifier.align(fpsAlign))
        }
    }
    AnimatedVisibility(
        visible = raBridge.raStartupBannerState.value != null,
        enter = fadeIn() + slideInVertically { -it },
        exit = fadeOut() + slideOutVertically { -it },
        modifier = Modifier
            .align(Alignment.TopCenter)
            .stormTopSystemBarPadding()
            .stormHorizontalSafePadding()
            .padding(top = 12.dp, start = 16.dp, end = 16.dp),
    ) { raBridge.raStartupBannerState.value?.let { (sess, hc) -> RaStartupSessionBanner(sess, hc) } }

    val notifAlign = if (N64Prefs.getRaNotifPosition() == "bottom") Alignment.BottomCenter else Alignment.TopCenter
    AnimatedVisibility(
        visible = raBridge.raUnlockToastState.value != null,
        enter = fadeIn() + slideInVertically { if (notifAlign == Alignment.TopCenter) -it else it },
        exit = fadeOut() + slideOutVertically { if (notifAlign == Alignment.TopCenter) -it else it },
        modifier = Modifier
            .align(notifAlign)
            .then(if (notifAlign == Alignment.TopCenter) Modifier.stormTopSystemBarPadding() else Modifier.stormBottomSystemBarPadding())
            .stormHorizontalSafePadding()
            .padding(horizontal = 16.dp, vertical = 18.dp),
    ) { raBridge.raUnlockToastState.value?.let { RaUnlockToastCard(it) } }

    if (N64Prefs.isRaChallengeIndicators() && raBridge.raPrimedMapState.value.isNotEmpty()) {
        RaChallengeOverlayStrip(
            primed = raBridge.raPrimedMapState.value.values.toList(),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .stormTopSystemBarPadding()
                .stormHorizontalSafePadding()
                .padding(top = 12.dp, end = 12.dp),
        )
    }
    if (N64Prefs.isRaProgressIndicators()) {
        raBridge.raMeasuredPillState.value?.let { pillText ->
            RaMeasuredPill(
                text = pillText,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .stormTopSystemBarPadding()
                    .stormHorizontalSafePadding()
                    .padding(top = 12.dp, start = 12.dp),
            )
        }
    }
    if (RetroAchievementsClient.isLeaderboardPopupsEnabled()) {
        raBridge.raActiveLeaderboardState.value?.let { lbData ->
            RaLeaderboardTrackerPill(
                lb = lbData,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .stormBottomSystemBarPadding()
                    .stormHorizontalSafePadding()
                    .padding(end = 12.dp, bottom = 14.dp),
            )
        }
    }
    AnimatedVisibility(
        visible = !statusToast.isNullOrBlank(),
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .stormBottomSystemBarPadding()
            .stormHorizontalSafePadding()
            .padding(bottom = 22.dp, start = 16.dp, end = 16.dp),
    ) {
        if (!statusToast.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(Color(0xEB1D5FD6), Color(0xEB2563EB))))
                    .border(1.5.dp, Color(0xCC60A5FA), RoundedCornerShape(14.dp))
                    .padding(horizontal = 18.dp, vertical = 9.dp),
            ) {
                Text(
                    text = statusToast,
                    color = Color.White,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
internal fun EmulatorFpsBadge(
    fpsState: IntState,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xAA05070E))
            .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        Text(
            text = "${fpsState.intValue} FPS",
            color = Color(0xFF00E5FF),
            fontFamily = WatermelonMono,
            fontSize = 11.sp,
        )
    }
}

@Composable
internal fun EmulatorAuxDialogs(
    rom: RomEntry,
    activeSystem: ConsoleSystem,
    controller: EmulatorController,
    surfaceHost: EmulatorSurfaceHost,
    saveManager: EmulatorSaveStateManager,
    netplayBridge: EmulatorNetplayBridge,
    raBridge: EmulatorRaBridge,
    showMultiplayerState: MutableState<Boolean>,
    showSkinPickerState: MutableState<Boolean>,
    showOverlayPickerState: MutableState<Boolean>,
    showRamFinderState: MutableState<Boolean>,
    showRaAccountState: MutableState<Boolean>,
    tvFilePickerPurposeState: MutableState<TvFilePickerPurpose?>,
    safLaunchers: Map<TvFilePickerPurpose, ActivityResultLauncher<Array<String>>>,
    onTvFileSelected: (TvFilePickerPurpose, Uri) -> Unit,
) {
    if (showMultiplayerState.value) {
        MultiplayerDialog(
            nativeHandle = controller.activeHandle(),
            romTitle = rom.displayTitle,
            netplayBridge = netplayBridge,
            onConfigChanged = { controller.applyCoreConfig() },
            onDismiss = { showMultiplayerState.value = false },
        )
    }
    if (showSkinPickerState.value) {
        ConsoleSkinPickerDialog(activeSystem) { showSkinPickerState.value = false }
    }
    if (showOverlayPickerState.value) {
        OverlayPickerDialog(
            initialSystem = activeSystem,
            liveFrameBitmap = saveManager.livePauseFrameState.value,
            onShaderChanged = { sys, path ->
                if (sys == activeSystem) {
                    NativeCore.nativeSetRetroArchShader(path)
                    surfaceHost.requestVideoRender()
                }
            },
            onDismiss = { showOverlayPickerState.value = false },
        )
    }
    if (showRamFinderState.value) {
        val romKey = remember(rom) { RomRepository.getRomStorageKey(rom) }
        RamCheatFinderDialog(
            system = activeSystem,
            onResetSearch = { r, s -> controller.coreLock.withLock { controller.activeHandle().takeIf { it != 0L }?.let { NativeCore.nativeMemSearchReset(it, r, s) } ?: 0 } },
            onFilterSearch = { op, t -> controller.coreLock.withLock { controller.activeHandle().takeIf { it != 0L }?.let { NativeCore.nativeMemSearchFilter(it, op, t) } ?: 0 } },
            onFetchResults = {
                controller.coreLock.withLock {
                    val h = controller.activeHandle()
                    if (h == 0L) emptyList() else {
                        val a = IntArray(64)
                        val v = IntArray(64)
                        (0 until NativeCore.nativeMemSearchGetResults(h, a, v)).map { RamSearchHit(a[it], v[it]) }
                    }
                }
            },
            onWriteValue = { r, off, v, s -> controller.coreLock.withLock { controller.activeHandle().let { it != 0L && NativeCore.nativeWriteMemory(it, r, off, v, s) == 0 } } },
            onAddAsCheat = { name, code ->
                val next = N64Prefs.getCheatsForRom(romKey) + CheatItem(UUID.randomUUID().toString(), name, code, true)
                N64Prefs.saveCheatsForRom(romKey, next)
                controller.applyCheats(next)
            },
            onDismiss = { showRamFinderState.value = false },
        )
    }
    if (showRaAccountState.value) {
        RetroAchievementsAccountDialog(
            onHardcoreChanged = { wantsHc ->
                if (raBridge.raSessionState.value != null || RetroAchievementsClient.isLoggedIn()) {
                    raBridge.requestRaModeSwitch(wantsHc)
                } else {
                    N64Prefs.setRaHardcore(wantsHc)
                    if (wantsHc) N64Prefs.setRaRichPresence(true)
                }
            },
            onDismiss = { showRaAccountState.value = false; raBridge.refreshRaSessionAsync() },
        )
    }
    if (raBridge.showSwitchToHardcoreDialogState.value) {
        RaSwitchToHardcoreConfirmDialog(
            onConfirm = { raBridge.showSwitchToHardcoreDialogState.value = false; raBridge.executeSwitchToHardcore() },
            onDismiss = { raBridge.showSwitchToHardcoreDialogState.value = false; N64Prefs.setRaHardcore(false) },
        )
    }
    tvFilePickerPurposeState.value?.let { purpose ->
        val allowedExts = when (purpose) {
            TvFilePickerPurpose.PATCH -> setOf("ips", "ups", "bps", "xdelta", "vcdiff", "ppf")
            TvFilePickerPurpose.TPAK_ROM -> setOf("gb", "gbc")
            TvFilePickerPurpose.TPAK_SAVE -> setOf("sav", "srm")
            TvFilePickerPurpose.DD_DISK -> setOf("ndd", "d64")
        }
        val safLauncher = safLaunchers[purpose]
        StormFolderPickerDialog(
            mode = StormPickerMode.FILE,
            allowedExtensions = allowedExts,
            onSelectUri = { uri -> onTvFileSelected(purpose, uri) },
            onOpenSystemPicker = safLauncher?.let { launcher ->
                {
                    tvFilePickerPurposeState.value = null
                    StormFolderPickerLogic.safeLaunchSaf(launcher, arrayOf("*/*")) {
                        tvFilePickerPurposeState.value = purpose
                    }
                }
            },
            onDismiss = { tvFilePickerPurposeState.value = null },
        )
    }
}
