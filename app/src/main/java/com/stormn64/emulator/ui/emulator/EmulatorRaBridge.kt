package com.stormn64.emulator.ui.emulator

import android.content.Context
import androidx.compose.runtime.mutableStateOf
import com.stormn64.emulator.R
import com.stormn64.emulator.data.N64Prefs
import com.stormn64.emulator.data.RaAchievementBadge
import com.stormn64.emulator.data.RaGameSession
import com.stormn64.emulator.data.RetroAchievementsClient
import com.stormn64.emulator.data.RomRepository
import com.stormn64.emulator.model.RomEntry
import com.stormn64.emulator.ui.ra.RaActiveLeaderboardData
import com.stormn64.emulator.ui.ra.RaMeasuredProgress
import com.stormn64.emulator.ui.ra.RaUnlockToastData
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.stormgames.n64.NativeCore
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.withLock

/**
 * Coordinates RetroAchievements runtime activation, event polling, hardcore
 * transitions (preserving SRAM cleanly across resets), leaderboard trackers,
 * and achievement toast/banner UI state.
 */
internal class EmulatorRaBridge(
    private val context: Context,
    private val activityScope: CoroutineScope,
    private val controller: EmulatorController,
) {
    val raSessionState = mutableStateOf<RaGameSession?>(null)
    val raHardcoreActive = AtomicBoolean(false)
    val raHardcoreActiveState = mutableStateOf(false)
    val showSwitchToHardcoreDialogState = mutableStateOf(false)
    val raStartupBannerState = mutableStateOf<Pair<RaGameSession, Boolean>?>(null)
    val raUnlockToastState = mutableStateOf<RaUnlockToastData?>(null)
    val raMeasuredPillState = mutableStateOf<String?>(null)
    val raActiveLeaderboardState = mutableStateOf<RaActiveLeaderboardData?>(null)
    val raPrimedMapState = mutableStateOf<Map<Int, RaAchievementBadge>>(emptyMap())
    val raMeasuredMapState = mutableStateOf<Map<Int, RaMeasuredProgress>>(emptyMap())
    val raRichPresenceState = mutableStateOf("")

    @Volatile var activeRaHash: String = ""
    @Volatile var lastRaLoggedInState = false

    private var raPollJob: Job? = null
    private var raPingJob: Job? = null
    private var raBannerJob: Job? = null
    private var raUnlockToastJob: Job? = null
    private var raMeasuredPillJob: Job? = null

    suspend fun initSessionOnBoot(rom: RomEntry, cachedRom: File?) {
        lastRaLoggedInState = RetroAchievementsClient.isLoggedIn()
        if (!lastRaLoggedInState) return
        val loadedHash = controller.coreLock.withLock {
            val h = controller.activeHandle()
            if (h != 0L) NativeCore.raGetLoadedRomHash(h) else null
        }
        val raHash = loadedHash?.takeIf { it.isNotBlank() }
            ?: (cachedRom ?: RomRepository.materializeRomToCache(context, rom))?.let { f ->
                NativeCore.nativeComputeRaHash(f.absolutePath, rom.platform)
            }
        if (raHash.isNullOrBlank()) return
        activeRaHash = raHash
        val session = RetroAchievementsClient.lookupGameSession(raHash) ?: return
        val activeHc = raHardcoreActive.get()
        RetroAchievementsClient.startSession(session.gameId, raHash, activeHc)
        controller.coreLock.withLock {
            val h = controller.activeHandle()
            if (h != 0L) activateRaRuntimeLocked(h, session, activeHc)
        }
        withContext(Dispatchers.Main) { raSessionState.value = session }
        showRaStartupBanner(session, activeHc)
        startRaLoops()
    }

    fun seedBootHardcoreState() {
        val loggedIn = RetroAchievementsClient.isLoggedIn()
        val hc = loggedIn && RetroAchievementsClient.isHardcore()
        raHardcoreActive.set(hc)
        raHardcoreActiveState.value = hc
        lastRaLoggedInState = loggedIn
    }

    fun refreshRaSessionAsync() {
        val rom = controller.romEntry ?: return
        if (!RetroAchievementsClient.isLoggedIn()) {
            raPollJob?.cancel()
            raPingJob?.cancel()
            raSessionState.value = null
            if (raHardcoreActive.get()) {
                raHardcoreActive.set(false)
                raHardcoreActiveState.value = false
                controller.coreLock.withLock {
                    val h = controller.activeHandle()
                    if (h != 0L) {
                        NativeCore.setHardcoreMode(h, false)
                        NativeCore.raClearAll(h)
                    }
                }
            }
            return
        }
        activityScope.launch(Dispatchers.IO) {
            runCatching {
            val loadedHash = controller.coreLock.withLock {
                val h = controller.activeHandle()
                if (h != 0L) NativeCore.raGetLoadedRomHash(h) else null
            }
            val raHash = loadedHash?.takeIf { it.isNotBlank() }
                ?: RomRepository.materializeRomToCache(context, rom)?.let { cachedRom ->
                    NativeCore.nativeComputeRaHash(cachedRom.absolutePath, rom.platform)
                }
                ?: return@launch
            activeRaHash = raHash
            val session = RetroAchievementsClient.lookupGameSession(raHash) ?: return@launch
            val wasNull = withContext(Dispatchers.Main) {
                val prevNull = raSessionState.value == null
                raSessionState.value = session
                prevNull
            }
            if (wasNull) {
                val activeHc = RetroAchievementsClient.isHardcore()
                raHardcoreActive.set(activeHc)
                withContext(Dispatchers.Main) { raHardcoreActiveState.value = activeHc }
                RetroAchievementsClient.startSession(session.gameId, raHash, activeHc)
                controller.coreLock.withLock {
                    val h = controller.activeHandle()
                    if (h != 0L) {
                        NativeCore.setHardcoreMode(h, activeHc)
                        controller.applyCoreConfigLocked(h, rom)
                        if (activeHc) NativeCore.nativeCheatsClear(h)
                        activateRaRuntimeLocked(h, session, activeHc)
                    }
                }
                showRaStartupBanner(session, activeHc)
                startRaLoops()
            }
            }
        }
    }

    fun activateRaRuntimeLocked(h: Long, session: RaGameSession, hardcore: Boolean) {
        NativeCore.raClearAll(h)
        for (ach in session.achievements) {
            val alreadyUnlocked = if (hardcore) ach.unlockedHardcore else ach.unlocked
            if (ach.flags == 3 && ach.memAddr.isNotBlank() && !alreadyUnlocked) {
                NativeCore.raActivateAchievement(h, ach.id, ach.memAddr)
            }
        }
        for (lb in session.leaderboards) {
            if (!lb.hidden && lb.mem.isNotBlank()) {
                NativeCore.raActivateLeaderboard(h, lb.id, lb.mem, lb.format)
            }
        }
        if (session.richPresencePatch.isNotBlank() && (hardcore || N64Prefs.isRaRichPresence())) {
            NativeCore.raActivateRichPresence(h, session.richPresencePatch)
        }
    }

    private fun pollRaRuntimeLocked(h: Long, eventsOut: MutableList<String>): String {
        while (true) {
            val ev = NativeCore.raPollEvent(h) ?: break
            eventsOut.add(ev)
        }
        return NativeCore.raGetRichPresence(h).orEmpty()
    }

    private fun updateRaLeaderboardTick(
        id: Int,
        value: Long,
        formatted: String,
        sess: RaGameSession,
        isHc: Boolean,
        triggered: Boolean,
    ) {
        val lb = sess.leaderboards.firstOrNull { it.id == id }
        val scoreLabel = formatted.ifBlank { value.toString() }
        if (!triggered) {
            if (RetroAchievementsClient.isLeaderboardPopupsEnabled()) {
                raActiveLeaderboardState.value = RaActiveLeaderboardData(
                    id = id,
                    title = lb?.title ?: context.getString(R.string.ra_leaderboard_fallback_fmt, id),
                    scoreText = scoreLabel,
                )
            }
            return
        }
        if (raActiveLeaderboardState.value?.id == id) raActiveLeaderboardState.value = null
        if (isHc) {
            val hash = activeRaHash.ifBlank { sess.gameHash }
            activityScope.launch(Dispatchers.IO) {
                RetroAchievementsClient.submitLeaderboard(id, value.toInt(), hash, true)
            }
            if (RetroAchievementsClient.isLeaderboardPopupsEnabled()) {
                controller.showToast(
                    context.getString(
                        R.string.ra_lb_submitted_fmt,
                        lb?.title ?: context.getString(R.string.ra_leaderboard_fallback_fmt, id),
                        scoreLabel,
                    ),
                )
            }
        }
    }

    fun resetRaOnCoreReset(clearInCore: Boolean = true) {
        if (clearInCore) {
            controller.coreLock.withLock {
                val h = controller.activeHandle()
                if (h != 0L) {
                    NativeCore.nativeReset(h)
                    NativeCore.raReset(h)
                }
            }
        }
        raPrimedMapState.value = emptyMap()
        raMeasuredMapState.value = emptyMap()
        raActiveLeaderboardState.value = null
    }

    fun onResumeSync() {
        if (!controller.isBootCompleted.get() || controller.activeHandle() == 0L) return
        val isLoggedInNow = RetroAchievementsClient.isLoggedIn()
        val wantHardcore = isLoggedInNow && N64Prefs.isRaHardcore()
        val wasHardcore = raHardcoreActive.get()
        if (wantHardcore && !wasHardcore) {
            executeSwitchToHardcore()
        } else if (!wantHardcore && wasHardcore) {
            performSwitchToCasual(persistPref = false)
        } else if (!isLoggedInNow && raSessionState.value != null) {
            refreshRaSessionAsync()
        } else if (isLoggedInNow && !lastRaLoggedInState && raSessionState.value == null) {
            refreshRaSessionAsync()
        }
        lastRaLoggedInState = isLoggedInNow
    }

    fun requestRaModeSwitch(targetHardcore: Boolean) {
        if (targetHardcore == raHardcoreActive.get()) {
            N64Prefs.setRaHardcore(targetHardcore)
            return
        }
        if (!targetHardcore) performSwitchToCasual(persistPref = true)
        else showSwitchToHardcoreDialogState.value = true
    }

    fun performSwitchToCasual(persistPref: Boolean = true) {
        if (persistPref) N64Prefs.setRaHardcore(false)
        raHardcoreActive.set(false)
        raHardcoreActiveState.value = false
        controller.coreLock.withLock {
            val h = controller.activeHandle()
            if (h != 0L) {
                NativeCore.setHardcoreMode(h, false)
                controller.romEntry?.let { rom ->
                    controller.applyCoreConfigLocked(h, rom)
                    if (controller.romOverrides.effectiveCheatsEnabled()) {
                        controller.applyCheatsLocked(h, N64Prefs.getCheatsForRom(RomRepository.getRomStorageKey(rom)))
                    } else {
                        NativeCore.nativeCheatsClear(h)
                    }
                }
                raSessionState.value?.let { activateRaRuntimeLocked(h, it, false) }
            }
        }
        controller.showToast(context.getString(R.string.ra_switched_casual_toast))
        val sess = raSessionState.value
        if (RetroAchievementsClient.isLoggedIn() && sess != null) {
            showRaStartupBanner(sess, false)
            val hash = activeRaHash.ifBlank { sess.gameHash }
            if (hash.isNotBlank()) {
                activityScope.launch(Dispatchers.IO) { runCatching { RetroAchievementsClient.startSession(sess.gameId, hash, false) } }
            }
        } else {
            refreshRaSessionAsync()
        }
    }

    fun executeSwitchToHardcore() {
        controller.saveManager.flushSram()
        N64Prefs.setRaHardcore(true)
        N64Prefs.setRaRichPresence(true)
        raHardcoreActive.set(true)
        raHardcoreActiveState.value = true
        resetRaOnCoreReset(clearInCore = false)

        controller.coreLock.withLock {
            val h = controller.activeHandle()
            if (h != 0L) {
                NativeCore.nativeCheatsClear(h)
                if (controller.fastForward.get()) {
                    val clamped = N64Prefs.coreConfigState.value.fastForwardMultiplier.coerceAtLeast(1.0f)
                    NativeCore.nativeSetFastForward(h, clamped)
                }
                controller.romEntry?.let { controller.applyCoreConfigLocked(h, it) }
                NativeCore.setHardcoreMode(h, true)
                NativeCore.nativeReset(h)
                controller.romEntry?.let { controller.saveManager.loadSramLocked(h, it) }
                NativeCore.raReset(h)
                raSessionState.value?.let { activateRaRuntimeLocked(h, it, true) }
            }
        }

        controller.netplayBridge.refreshLinkStatus(controller.activeHandle())
        controller.surfaceHost.requestVideoRender()
        controller.showToast(context.getString(R.string.ra_switched_hardcore_toast))
        val sess = raSessionState.value
        if (sess != null) {
            showRaStartupBanner(sess, true)
            val hash = activeRaHash.ifBlank { sess.gameHash }
            if (hash.isNotBlank()) {
                activityScope.launch(Dispatchers.IO) { runCatching { RetroAchievementsClient.startSession(sess.gameId, hash, true) } }
            }
            startRaLoops()
        } else if (RetroAchievementsClient.isLoggedIn()) {
            refreshRaSessionAsync()
        }
    }

    fun dispose() {
        raPollJob?.cancel()
        raPingJob?.cancel()
        raBannerJob?.cancel()
        raUnlockToastJob?.cancel()
        raMeasuredPillJob?.cancel()
    }

    private fun showRaStartupBanner(session: RaGameSession, hardcore: Boolean) {
        raBannerJob?.cancel()
        raBannerJob = activityScope.launch(Dispatchers.Main) {
            raStartupBannerState.value = session to hardcore
            delay(4000L)
            raStartupBannerState.value = null
        }
    }

    private fun showRaUnlockToast(ach: RaAchievementBadge, hardcore: Boolean) {
        if (!N64Prefs.isRaNotifications()) return
        raUnlockToastJob?.cancel()
        raUnlockToastJob = activityScope.launch(Dispatchers.Main) {
            raUnlockToastState.value = RaUnlockToastData(ach, hardcore)
            delay(5000L)
            raUnlockToastState.value = null
        }
    }

    private fun showRaMeasuredPill(text: String) {
        if (!N64Prefs.isRaProgressIndicators()) return
        raMeasuredPillJob?.cancel()
        raMeasuredPillJob = activityScope.launch(Dispatchers.Main) {
            raMeasuredPillState.value = text
            delay(2800L)
            raMeasuredPillState.value = null
        }
    }

    private fun startRaLoops() {
        raPollJob?.cancel()
        raPingJob?.cancel()

        raPollJob = activityScope.launch(Dispatchers.Default) {
            val events = mutableListOf<String>()
            while (isActive && controller.isRunning.get()) {
                delay(100L)
                val h = controller.activeHandle()
                if (controller.isPaused.get() || h == 0L) continue
                events.clear()
                var rpText = ""
                controller.coreLock.withLock {
                    val cur = controller.activeHandle()
                    if (cur != 0L) rpText = pollRaRuntimeLocked(cur, events)
                }
                if (rpText.isNotBlank() || events.isNotEmpty()) {
                    val snapshot = if (events.isNotEmpty()) events.toList() else emptyList()
                    withContext(Dispatchers.Main) {
                        if (rpText.isNotBlank()) raRichPresenceState.value = rpText
                        for (ev in snapshot) handleRaEvent(ev)
                    }
                }
            }
        }

        raPingJob = activityScope.launch(Dispatchers.IO) {
            delay(5_000L)
            while (isActive && controller.isRunning.get()) {
                runCatching {
                    val sess = withContext(Dispatchers.Main) { raSessionState.value }
                    val hash = activeRaHash
                    if (sess != null && hash.isNotBlank() && controller.activeHandle() != 0L) {
                        val rp = controller.coreLock.withLock {
                            val cur = controller.activeHandle()
                            if (cur != 0L) NativeCore.raGetRichPresence(cur).orEmpty() else ""
                        }
                        if (rp.isNotBlank()) withContext(Dispatchers.Main) { raRichPresenceState.value = rp }
                        RetroAchievementsClient.sendPing(sess.gameId, hash, rp, raHardcoreActive.get())
                    }
                }
                delay(120_000L)
            }
        }
    }

    private fun handleRaEvent(rawEvent: String) {
        val parts = rawEvent.split('|', limit = 5)
        val type = parts.getOrNull(0)?.toIntOrNull() ?: return
        val id = parts.getOrNull(1)?.toIntOrNull() ?: 0
        val value = parts.getOrNull(2)?.toLongOrNull() ?: 0L
        val target = parts.getOrNull(3)?.toLongOrNull() ?: 0L
        val formatted = parts.getOrNull(4) ?: ""
        val sess = raSessionState.value ?: return
        val isHc = raHardcoreActive.get()

        when (type) {
            NativeCore.RA_EVT_ACH_TRIGGERED -> {
                val ach = sess.achievements.firstOrNull { it.id == id } ?: return
                val updatedList = sess.achievements.map {
                    if (it.id == id) it.copy(unlocked = true, unlockedCasual = true, unlockedHardcore = it.unlockedHardcore || isHc) else it
                }
                raSessionState.value = sess.copy(achievements = updatedList)
                raPrimedMapState.value = raPrimedMapState.value - id
                raMeasuredMapState.value = raMeasuredMapState.value - id
                controller.coreLock.withLock {
                    val cur = controller.activeHandle()
                    if (cur != 0L) NativeCore.raDeactivateAchievement(cur, id)
                }
                showRaUnlockToast(ach, isHc)
                val hash = activeRaHash.ifBlank { sess.gameHash }
                activityScope.launch(Dispatchers.IO) { runCatching { RetroAchievementsClient.awardAchievement(id, isHc, hash) } }
            }
            NativeCore.RA_EVT_ACH_PRIMED -> {
                val ach = sess.achievements.firstOrNull { it.id == id } ?: return
                raPrimedMapState.value = raPrimedMapState.value + (id to ach)
            }
            NativeCore.RA_EVT_ACH_UNPRIMED, NativeCore.RA_EVT_ACH_RESET -> {
                raPrimedMapState.value = raPrimedMapState.value - id
            }
            NativeCore.RA_EVT_ACH_MEASURED -> {
                val ach = sess.achievements.firstOrNull { it.id == id }
                raMeasuredMapState.value = raMeasuredMapState.value + (id to RaMeasuredProgress(value, target, formatted))
                val label = formatted.ifBlank { "$value/$target" }
                showRaMeasuredPill(if (ach != null) "${ach.title}: $label" else label)
            }
            NativeCore.RA_EVT_LBOARD_STARTED, NativeCore.RA_EVT_LBOARD_UPDATED -> {
                updateRaLeaderboardTick(id, value, formatted, sess, isHc, triggered = false)
            }
            NativeCore.RA_EVT_LBOARD_CANCELED -> {
                if (raActiveLeaderboardState.value?.id == id) raActiveLeaderboardState.value = null
            }
            NativeCore.RA_EVT_LBOARD_TRIGGERED -> {
                updateRaLeaderboardTick(id, value, formatted, sess, isHc, triggered = true)
            }
        }
    }
}
