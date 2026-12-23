package com.stormn64.emulator.ui.emulator

import android.content.Context
import android.graphics.Bitmap
import android.os.BatteryManager
import androidx.activity.compose.BackHandler
import com.stormn64.emulator.ui.theme.stormBlockFocusCycle
import com.stormn64.emulator.ui.theme.rememberStormBlockFocusCycle
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.focusGroup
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.Switch
import androidx.compose.material.SwitchDefaults
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DashboardCustomize
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Tune
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormn64.emulator.R
import com.stormn64.emulator.data.N64Prefs
import com.stormn64.emulator.data.RaGameSession
import com.stormn64.emulator.model.CheatItem
import com.stormn64.emulator.model.ConsoleSystem
import com.stormn64.emulator.model.RomEntry
import com.stormn64.emulator.ui.common.LocalIsTvMode
import com.stormn64.emulator.ui.common.StormBackButtonBottomPadding
import com.stormn64.emulator.ui.common.StormBackButtonTopPadding
import com.stormn64.emulator.ui.common.StormRequestInitialFocus
import com.stormn64.emulator.ui.common.UnifiedBackButton
import com.stormn64.emulator.ui.common.bouncingClickable
import com.stormn64.emulator.ui.common.stormHorizontalSafePadding
import com.stormn64.emulator.ui.common.stormModalBackBarReservedHeight
import com.stormn64.emulator.ui.common.stormTopSystemBarPadding
import com.stormn64.emulator.ui.common.stormTvFocusRing
import com.stormn64.emulator.ui.common.tvOverscanPadding
import com.stormn64.emulator.ui.emulator.skin.N64SkinId
import com.stormn64.emulator.ui.ra.GameAchievementsDialog
import com.stormn64.emulator.ui.ra.RaMeasuredProgress
import com.stormn64.emulator.ui.settings.VideoInterlockCompactLine
import com.stormn64.emulator.ui.settings.computeVideoInterlockState
import com.stormn64.emulator.ui.settings.readDisplayRefreshHz
import com.stormn64.emulator.ui.emulator.overlay.formatFastForwardLabel
import com.stormn64.emulator.ui.emulator.overlay.formatRewindSpeedLabel
import com.stormn64.emulator.ui.theme.SpaceGrotesk
import com.stormn64.emulator.ui.theme.WatermelonMono
import com.stormn64.emulator.ui.theme.watermelon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun PauseSubDialogHost(
    subDialog: PauseSubDialog,
    onDismiss: () -> Unit,
    onResume: () -> Unit,
    context: Context,
    rom: RomEntry,
    system: ConsoleSystem,
    nativeHandle: Long,
    isVulkanActive: Boolean,
    liveFrameBitmap: Bitmap?,
    activeQuickSlot: Int,
    raHardcoreActive: Boolean,
    raSession: RaGameSession?,
    raRichPresence: String,
    raPrimedIds: Set<Int>,
    raMeasuredMap: Map<Int, RaMeasuredProgress>,
    linkStatus: LinkStatusInfo,
    orderedTiles: List<PauseTileItem>,
    hiddenKeys: Set<String>,
    pinnedKeys: Set<String>,
    isExtended: Boolean,
    onHardcoreBlocked: (String) -> Unit,
    onSaveSlot: (Int) -> Unit,
    onLoadSlot: (Int) -> Unit,
    onDeleteSlot: (Int) -> Unit,
    onConfigApplied: () -> Unit,
    onCheatsUpdated: (List<CheatItem>) -> Unit,
    onOpenMultiplayer: () -> Unit,
    onToggleHardcoreMode: (Boolean) -> Unit,
    onOpenRaAccount: () -> Unit,
    onDdFlipSide: (() -> Unit)?,
    onDdEjectInsert: (() -> Unit)?,
    onPickDdDisk: (() -> Unit)?,
    onPickTransferPakRom: (() -> Unit)?,
    onPickTransferPakSave: (() -> Unit)?,
    onInsertCoin: (() -> Unit)?,
    onAleckTest: (() -> Unit)?,
    onAleckService: (() -> Unit)?,
    onIqueHome: (() -> Unit)?,
) {
    when (subDialog) {
        PauseSubDialog.SLOTS -> SaveSlotsDialog(
            rom = rom, activeSlot = activeQuickSlot, raHardcoreActive = raHardcoreActive, onHardcoreBlocked = onHardcoreBlocked,
            onSelectActive = { slot -> N64Prefs.setActiveQuickSlot(slot) },
            onSaveSlot = { slot -> N64Prefs.setActiveQuickSlot(slot); onSaveSlot(slot) },
            onLoadSlot = { slot -> N64Prefs.setActiveQuickSlot(slot); onLoadSlot(slot); onDismiss(); onResume() },
            onDeleteSlot = onDeleteSlot,
            onDismiss = { onDismiss() },
        )
        PauseSubDialog.VIDEO -> VideoSettingsDialog(
            rom = rom,
            system = system, isVulkanActive = isVulkanActive, liveFrameBitmap = liveFrameBitmap,
            onConfigApplied = onConfigApplied, onDismiss = { onDismiss() },
        )
        PauseSubDialog.AUDIO_MIXER -> AudioMixerDialog(
            onConfigApplied = onConfigApplied,
            onDismiss = { onDismiss() },
        )
        PauseSubDialog.CHEATS -> CheatsDialog(rom = rom, onCheatsUpdated = onCheatsUpdated, onDismiss = { onDismiss() })
        PauseSubDialog.SENSORS -> SensorsDialog(
            system = system,
            nativeHandle = nativeHandle,
            onDdFlipSide = onDdFlipSide,
            onDdEjectInsert = onDdEjectInsert,
            onPickDdDisk = onPickDdDisk,
            onPickTransferPakRom = onPickTransferPakRom,
            onPickTransferPakSave = onPickTransferPakSave,
            onInsertCoin = onInsertCoin,
            onAleckTest = onAleckTest,
            onAleckService = onAleckService,
            onIqueHome = onIqueHome,
            onConfigApplied = onConfigApplied,
            onDismiss = { onDismiss() },
        )
        PauseSubDialog.NETPLAY -> PauseNetplayTabSheet(linkStatus = linkStatus, onOpenMultiplayer = onOpenMultiplayer, onDismiss = { onDismiss() })
        PauseSubDialog.ACHIEVEMENTS -> GameAchievementsDialog(
            gameTitleFallback = rom.displayTitle, session = raSession, raHardcoreActive = raHardcoreActive,
            richPresenceText = raRichPresence, primedIds = raPrimedIds, measuredMap = raMeasuredMap,
            onToggleHardcoreMode = onToggleHardcoreMode, onOpenLogin = { onDismiss(); onOpenRaAccount() },
            onDismiss = { onDismiss() },
        )
        PauseSubDialog.CUSTOMIZER -> PauseCustomizerDialog(
            allTiles = orderedTiles, hiddenKeys = hiddenKeys, pinnedKeys = pinnedKeys, isExtended = isExtended,
            onToggleVisible = { tile ->
                if (tile.key == "settings") return@PauseCustomizerDialog
                val currentlyVisible = !hiddenKeys.contains(tile.key) && (!tile.extendedOnly || isExtended || pinnedKeys.contains(tile.key))
                if (tile.extendedOnly) {
                    if (!currentlyVisible) {
                        N64Prefs.setHiddenPauseTiles(hiddenKeys - tile.key)
                        if (!isExtended) N64Prefs.setPinnedPauseTiles(pinnedKeys + tile.key)
                    } else {
                        N64Prefs.setPinnedPauseTiles(pinnedKeys - tile.key)
                        if (isExtended) N64Prefs.setHiddenPauseTiles(hiddenKeys + tile.key)
                    }
                } else {
                    N64Prefs.setHiddenPauseTiles(if (currentlyVisible) hiddenKeys + tile.key else hiddenKeys - tile.key)
                }
            },
            onMoveTile = { fromIndex, delta ->
                val targetIndex = fromIndex + delta
                if (fromIndex in orderedTiles.indices && targetIndex in orderedTiles.indices) {
                    val keys = orderedTiles.map { it.key }.toMutableList().apply { add(targetIndex, removeAt(fromIndex)) }
                    N64Prefs.setPauseTileOrder(context, keys)
                }
            },
            onResetAll = {
                N64Prefs.setHiddenPauseTiles(emptySet())
                N64Prefs.setPinnedPauseTiles(emptySet())
                N64Prefs.setPauseTileOrder(context, emptyList())
            },
            onDismiss = { onDismiss() },
        )
        PauseSubDialog.NONE -> {}
    }
}
