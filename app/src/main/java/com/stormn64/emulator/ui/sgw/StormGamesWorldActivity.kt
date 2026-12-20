package com.stormn64.emulator.ui.sgw

import android.os.Bundle
import android.view.KeyEvent
import android.view.MotionEvent
import com.stormn64.emulator.ui.common.isSoftwareKeyboardVisible
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.platform.LocalFocusManager
import com.stormn64.emulator.ui.common.ProvideStormTvMode
import com.stormn64.emulator.ui.common.StormTvInputDispatcher
import com.stormn64.emulator.ui.theme.AppThemeManager
import com.stormn64.emulator.ui.theme.StormWatermelonTheme

class StormGamesWorldActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_INITIAL_TAB = "sgw_initial_tab"
        const val EXTRA_HIGHLIGHT_ROM_URI = "sgw_highlight_rom_uri"
    }

    private val viewModel by viewModels<StormGamesWorldViewModel>()
    private var activeFocusManager: FocusManager? = null

    private val tvInputDispatcher = StormTvInputDispatcher(
        focusManagerProvider = { activeFocusManager },
        onBack = {
            onBackPressedDispatcher.onBackPressed()
            true
        },
        onPrevTab = { cycleStoreTab(-1); true },
        onNextTab = { cycleStoreTab(1); true },
    )

    private fun cycleStoreTab(delta: Int) {
        val tabs = SgwStoreTab.entries
        val cur = viewModel.selectedTab.value
        val idx = tabs.indexOf(cur).let { if (it < 0) 0 else it }
        viewModel.selectTab(tabs[(idx + delta + tabs.size) % tabs.size])
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        AppThemeManager.applyEdgeToEdgeTheme(this)
        super.onCreate(savedInstanceState)
        supportActionBar?.hide()
        AppThemeManager.applyImmersiveFullscreen(this)

        if (savedInstanceState == null) {
            intent?.getStringExtra(EXTRA_INITIAL_TAB)?.let { tabName ->
                runCatching { SgwStoreTab.valueOf(tabName) }.getOrNull()?.let(viewModel::selectTab)
            }
            intent?.getStringExtra(EXTRA_HIGHLIGHT_ROM_URI)?.takeIf { it.isNotBlank() }?.let { uri ->
                viewModel.setHighlightedRomUri(uri)
            }
        }

        setContent {
            ProvideStormTvMode {
                StormWatermelonTheme {
                    val fm = LocalFocusManager.current
                    SideEffect { activeFocusManager = fm }
                    val snapshot by viewModel.snapshot.collectAsState()
                    val isLoading by viewModel.isLoading.collectAsState()
                    val selectedTab by viewModel.selectedTab.collectAsState()
                    val searchQuery by viewModel.searchQuery.collectAsState()
                    val downloadProgress by viewModel.downloadProgress.collectAsState()
                    val isBusy by viewModel.isBusy.collectAsState()
                    val highlightedRomUri by viewModel.highlightedRomUri.collectAsState()
                    val lastReplaceResult by viewModel.lastReplaceResult.collectAsState()
                    val installedRoms by viewModel.installedRoms.collectAsState()
                    val installedMetaByUri by viewModel.installedMetaByUri.collectAsState()
                    val coverFilesByKey by viewModel.coverFilesByKey.collectAsState()

                    BackHandler { finish() }

                    StormGamesWorldScreen(
                        snapshot = snapshot,
                        isLoading = isLoading,
                        selectedTab = selectedTab,
                        searchQuery = searchQuery,
                        downloadProgress = downloadProgress,
                        isBusy = isBusy,
                        highlightedRomUri = highlightedRomUri,
                        lastReplaceResult = lastReplaceResult,
                        installedRoms = installedRoms,
                        installedMetaByUri = installedMetaByUri,
                        coverFilesByKey = coverFilesByKey,
                        onResolveCover = viewModel::resolveCoverForEntry,
                        onBack = { finish() },
                        onSelectTab = viewModel::selectTab,
                        onSearchChange = viewModel::updateSearchQuery,
                        onRefresh = { viewModel.refreshCatalog(force = true) },
                        onDownloadEntry = viewModel::downloadGame,
                        onUpdateRom = viewModel::updateInstalledRom,
                        onCancelDownload = viewModel::cancelDownload,
                        onDismissResult = viewModel::clearLastResult,
                    )
                }
            }
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        return tvInputDispatcher.dispatchKeyEvent(event) { super.dispatchKeyEvent(it) }
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        if (isSoftwareKeyboardVisible(window?.decorView)) {
            return super.dispatchGenericMotionEvent(event)
        }
        return tvInputDispatcher.dispatchGenericMotionEvent(event) { super.dispatchGenericMotionEvent(it) }
    }

    override fun onResume() {
        super.onResume()
        supportActionBar?.hide()
        AppThemeManager.applyImmersiveFullscreen(this)
        viewModel.onResume()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            if (!isSoftwareKeyboardVisible(window?.decorView)) AppThemeManager.applyImmersiveFullscreen(this)
        }
    }
}
