package com.stormn64.emulator.ui.emulator

import android.app.Activity
import android.content.Intent
import android.net.Uri
import com.stormn64.emulator.R
import com.stormn64.emulator.data.N64Prefs
import com.stormn64.emulator.model.AppOrientation
import com.stormn64.emulator.model.ConsoleSystem
import com.stormn64.emulator.model.N64CoreConfig
import com.stormn64.emulator.utils.DirectoryPickerContract
import com.stormn64.emulator.ui.theme.AppOrientationManager
import ru.stormgames.n64.NativeCore
import kotlin.concurrent.withLock

internal data class PlatformOverlayCallbacks(
    val onDdFlipSide: (() -> Unit)? = null,
    val onDdEjectInsert: (() -> Unit)? = null,
    val onToggleDdMouseMode: (() -> Unit)? = null,
    val onIqueHome: (() -> Unit)? = null,
    val onAleckCoin: (() -> Unit)? = null,
    val onAleckTest: (() -> Unit)? = null,
    val onAleckService: (() -> Unit)? = null,
    val onAleckStart2p: (() -> Unit)? = null,
)

internal object EmulatorActivityPlatformHelper {
    fun uriToStoredPath(uri: Uri): String =
        if (uri.scheme == "file") uri.path.orEmpty().ifBlank { uri.toString() } else uri.toString()

    fun applyTransferPakRomUri(activity: Activity, controller: EmulatorController, uri: Uri) {
        if (uri.scheme == "content") {
            DirectoryPickerContract.takePersistableUriPermissionSafe(activity.contentResolver, uri)
        }
        N64Prefs.updateCoreConfig { it.copy(transferPakGbRomPath = uriToStoredPath(uri), pak1 = NativeCore.PAK_TRANSFER) }
        controller.applyCoreConfig()
    }

    fun applyTransferPakSaveUri(activity: Activity, controller: EmulatorController, uri: Uri) {
        if (uri.scheme == "content") {
            DirectoryPickerContract.takePersistableUriPermissionSafe(activity.contentResolver, uri)
        }
        N64Prefs.updateCoreConfig { it.copy(transferPakGbSavePath = uriToStoredPath(uri)) }
        controller.applyCoreConfig()
    }

    fun applyDdDiskUri(activity: Activity, controller: EmulatorController, uri: Uri) {
        if (uri.scheme == "content") {
            DirectoryPickerContract.takePersistableUriPermissionSafe(activity.contentResolver, uri)
        }
        N64Prefs.updateCoreConfig { it.copy(ddDiskPath = uriToStoredPath(uri)) }
        controller.applyCoreConfig()
    }

    fun resolveCompilerMode(cfg: N64CoreConfig): Int =
        if (cfg.enableStormCompiler) cfg.stormCompilerMode else NativeCore.COMPILER_ACCURACY

    fun setFastForwardActive(
        activity: Activity,
        controller: EmulatorController,
        enabled: Boolean,
        fromHold: Boolean,
    ) {
        val wasActive = controller.fastForward.get()
        val mult = controller.applyFastForwardState(enabled)
        if (!fromHold && wasActive != enabled) {
            val label = com.stormn64.emulator.ui.emulator.overlay.formatFastForwardLabel(
                mult,
                activity.getString(R.string.ff_speed_unlimited),
            )
            controller.showToast(
                if (enabled) activity.getString(R.string.toast_ff_on_label_fmt, label)
                else activity.getString(R.string.toast_ff_off),
            )
        }
    }

    fun setRewindHeldState(
        activity: Activity,
        controller: EmulatorController,
        raBridge: EmulatorRaBridge,
        pressed: Boolean,
    ) {
        if (pressed) {
            if (raBridge.raHardcoreActive.get()) {
                controller.rewindHeld.set(false)
                controller.rewindHeldState.value = false
                controller.showToast(activity.getString(R.string.ra_hardcore_blocked_rewind))
                return
            }
            if (controller.fastForward.get()) {
                controller.applyFastForwardState(false)
            }
            if (!N64Prefs.coreConfigState.value.rewindEnabled) {
                N64Prefs.updateCoreConfig { it.copy(rewindEnabled = true) }
                controller.applyCoreConfig()
            }
            val h = controller.activeHandle()
            val avail = if (h != 0L) NativeCore.nativeRewindAvailableFrames(h) else 0
            if (h != 0L && avail <= 0) {
                controller.rewindHeld.set(false)
                controller.rewindHeldState.value = false
                NativeCore.nativeSetRewindActive(h, false)
                NativeCore.nativeAudioPause(controller.shouldMuteAudio())
                controller.showToast(activity.getString(R.string.toast_rewind_empty))
                return
            }
        }
        controller.rewindHeld.set(pressed)
        controller.rewindHeldState.value = pressed
        val h = controller.activeHandle()
        if (h != 0L) NativeCore.nativeSetRewindActive(h, pressed)
        NativeCore.nativeAudioPause(controller.shouldMuteAudio())
        if (pressed) controller.performRewindStep()
    }

    fun toggleOrientationLock(activity: Activity) {
        val next = when (N64Prefs.getAppOrientation()) {
            AppOrientation.PORTRAIT -> AppOrientation.LANDSCAPE
            AppOrientation.LANDSCAPE -> AppOrientation.AUTO
            else -> AppOrientation.LANDSCAPE
        }
        N64Prefs.setAppOrientation(next)
        AppOrientationManager.applyToActivity(activity)
    }

    fun buildPlatformCallbacks(
        activity: Activity,
        system: ConsoleSystem,
        controller: EmulatorController,
        inputBridge: EmulatorInputBridge,
    ): PlatformOverlayCallbacks {
        val isDd = system == ConsoleSystem.N64DD
        val isIque = system == ConsoleSystem.IQUE
        val isAleck = system == ConsoleSystem.ALECK64
        return PlatformOverlayCallbacks(
            onDdFlipSide = if (isDd) {
                {
                    controller.coreLock.withLock {
                        controller.activeHandle().takeIf { it != 0L }?.let { NativeCore.nativeDdFlipSide(it) }
                    }
                    controller.showToast(activity.getString(R.string.action_dd_flip))
                }
            } else null,
            onDdEjectInsert = if (isDd) {
                {
                    controller.coreLock.withLock {
                        controller.activeHandle().takeIf { it != 0L }?.let { NativeCore.nativeDdEjectInsert(it) }
                    }
                    controller.showToast(activity.getString(R.string.action_dd_eject))
                }
            } else null,
            onToggleDdMouseMode = if (isDd) {
                {
                    val next = !N64Prefs.coreConfigState.value.ddMouseEnabled
                    N64Prefs.updateCoreConfig { it.copy(ddMouseEnabled = next) }
                    controller.applyCoreConfig()
                    controller.showToast(activity.getString(R.string.n64_dd_mouse_mode) + if (next) ": ON" else ": OFF")
                }
            } else null,
            onIqueHome = if (isIque) {
                {
                    inputBridge.pulseCoreKey(0, NativeCore.KEY_POWER)
                    controller.showToast(activity.getString(R.string.action_ique_home))
                }
            } else null,
            onAleckCoin = if (isAleck) {
                {
                    controller.coreLock.withLock {
                        controller.activeHandle().takeIf { it != 0L }?.let { NativeCore.nativeInsertCoin(it, 0) }
                    }
                    inputBridge.pulseCoreKey(0, NativeCore.KEY_ALECK_COIN)
                    controller.showToast(activity.getString(R.string.action_coin))
                }
            } else null,
            onAleckTest = if (isAleck) {
                {
                    inputBridge.pulseCoreKey(0, NativeCore.KEY_ALECK_TEST)
                    controller.showToast(activity.getString(R.string.action_aleck_test))
                }
            } else null,
            onAleckService = if (isAleck) {
                {
                    inputBridge.pulseCoreKey(0, NativeCore.KEY_ALECK_SERVICE)
                    controller.showToast(activity.getString(R.string.action_aleck_service))
                }
            } else null,
            onAleckStart2p = if (isAleck) {
                {
                    inputBridge.pulseCoreKey(1, NativeCore.KEY_START)
                    controller.showToast(activity.getString(R.string.aleck_2p_start))
                }
            } else null,
        )
    }
}
