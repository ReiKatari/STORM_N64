package com.stormn64.emulator.ui.settings

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.stormn64.emulator.data.N64BiosEntryStatus
import com.stormn64.emulator.data.N64Prefs
import com.stormn64.emulator.model.N64CoreConfig
import com.stormn64.emulator.vulkandriver.VulkanDriverManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class SettingsViewModel : ViewModel() {
    val config: StateFlow<N64CoreConfig> = N64Prefs.coreConfigFlow

    private val _biosStatuses = MutableStateFlow<List<N64BiosEntryStatus>>(emptyList())
    val biosStatuses: StateFlow<List<N64BiosEntryStatus>> = _biosStatuses.asStateFlow()

    fun syncConfigFromPrefs() {
        // N64Prefs.coreConfigFlow is updated atomically by N64Prefs on every config mutation.
    }

    fun updateConfig(transform: (N64CoreConfig) -> N64CoreConfig) {
        N64Prefs.updateCoreConfig(transform)
    }

    fun refreshBiosStatuses(context: Context) {
        val appContext = context.applicationContext
        viewModelScope.launch {
            val statuses = withContext(Dispatchers.IO) {
                N64Prefs.getBiosStatuses(appContext)
            }
            _biosStatuses.value = statuses
        }
    }

    fun importBios(
        context: Context,
        key: String,
        uri: Uri,
        onResult: (Result<N64BiosEntryStatus>) -> Unit = {},
    ) {
        val appContext = context.applicationContext
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                N64Prefs.importCustomBios(appContext, key, uri)
            }
            result.onSuccess {
                _biosStatuses.value = withContext(Dispatchers.IO) {
                    N64Prefs.getBiosStatuses(appContext)
                }
            }
            onResult(result)
        }
    }

    fun resetBios(
        context: Context,
        key: String,
        onDone: (N64BiosEntryStatus) -> Unit = {},
    ) {
        val appContext = context.applicationContext
        viewModelScope.launch {
            val status = withContext(Dispatchers.IO) {
                N64Prefs.resetBiosToBuiltIn(appContext, key)
            }
            _biosStatuses.value = withContext(Dispatchers.IO) {
                N64Prefs.getBiosStatuses(appContext)
            }
            onDone(status)
        }
    }

    fun clearShaderCache(context: Context, onDone: (Int) -> Unit) {
        val appContext = context.applicationContext
        viewModelScope.launch {
            val removed = withContext(Dispatchers.IO) {
                var count = VulkanDriverManager.clearShaderCache(appContext)
                val cacheDir = File(appContext.cacheDir, "shader_cache")
                if (cacheDir.exists()) {
                    val files = if (cacheDir.isDirectory) {
                        cacheDir.walkTopDown().count { it.isFile }.coerceAtLeast(1)
                    } else {
                        1
                    }
                    if (cacheDir.deleteRecursively()) {
                        count += files
                    }
                }
                count
            }
            onDone(removed)
        }
    }
}
