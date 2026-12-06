package com.example.fable.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.fable.data.local.ImageCacheManager
import com.example.fable.data.remote.dto.HealthDto
import com.example.fable.domain.model.AppAppearance
import com.example.fable.domain.model.AppSettings
import com.example.fable.domain.model.ReaderPreferences
import com.example.fable.domain.model.RuntimeDiagnostics
import com.example.fable.domain.model.ServerUrlNormalizer
import com.example.fable.domain.repository.AppSettingsRepository
import com.example.fable.domain.repository.ReaderPreferencesRepository
import com.example.fable.domain.repository.ServerConfigRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SettingsUiState(
    val appSettings: AppSettings = AppSettings(),
    val readerPreferences: ReaderPreferences = ReaderPreferences(),
    val activeServerUrl: String = "",
    val isCustomServer: Boolean = false,
    val serverErrorMessage: String? = null,
    val imageCacheBytes: Long = 0L,
    val isClearingCache: Boolean = false,
    val cacheNoticeMessage: String? = null,
    val diagnostics: RuntimeDiagnostics? = null,
    val isRunningDiagnostics: Boolean = false
)

class SettingsViewModel(
    private val appSettingsRepository: AppSettingsRepository,
    private val serverConfigRepository: ServerConfigRepository,
    private val readerPreferencesRepository: ReaderPreferencesRepository,
    private val imageCacheManager: ImageCacheManager,
    private val healthCheck: suspend () -> HealthDto,
    private val countStories: suspend () -> Int,
    private val countChapters: suspend () -> Int,
    private val isLowRamDevice: Boolean,
    private val onServerChanged: () -> Unit = {}
) : ViewModel() {
    private val mutableUiState = MutableStateFlow(
        SettingsUiState(
            appSettings = appSettingsRepository.settings.value,
            readerPreferences = readerPreferencesRepository.read(),
            activeServerUrl = serverConfigRepository.currentBaseUrl(),
            isCustomServer = serverConfigRepository.isCustomOverride()
        )
    )
    val uiState: StateFlow<SettingsUiState> = mutableUiState.asStateFlow()

    init {
        appSettingsRepository.settings
            .onEach { settings -> mutableUiState.update { it.copy(appSettings = settings) } }
            .launchIn(viewModelScope)
        serverConfigRepository.activeBaseUrl
            .onEach { url ->
                mutableUiState.update {
                    it.copy(
                        activeServerUrl = url,
                        isCustomServer = serverConfigRepository.isCustomOverride()
                    )
                }
            }
            .launchIn(viewModelScope)
        refreshCacheSize()
    }

    fun setAppearance(appearance: AppAppearance) {
        val current = appSettingsRepository.settings.value
        if (current.appearance == appearance) return
        appSettingsRepository.update(current.copy(appearance = appearance))
    }

    fun setHapticFeedback(enabled: Boolean) {
        val current = appSettingsRepository.settings.value
        if (current.hapticFeedbackEnabled == enabled) return
        appSettingsRepository.update(current.copy(hapticFeedbackEnabled = enabled))
    }

    fun setAutoArchiveCompleted(enabled: Boolean) {
        val current = appSettingsRepository.settings.value
        if (current.autoArchiveCompleted == enabled) return
        appSettingsRepository.update(current.copy(autoArchiveCompleted = enabled))
    }

    fun updateReaderPreferences(preferences: ReaderPreferences) {
        if (preferences == mutableUiState.value.readerPreferences) return
        readerPreferencesRepository.save(preferences)
        mutableUiState.update { it.copy(readerPreferences = preferences) }
    }

    fun refreshReaderPreferences() {
        mutableUiState.update { it.copy(readerPreferences = readerPreferencesRepository.read()) }
    }

    fun saveCustomServerUrl(rawUrl: String): Boolean {
        val result = serverConfigRepository.setCustomBaseUrl(rawUrl)
        return result.fold(
            onSuccess = { normalized ->
                mutableUiState.update {
                    it.copy(
                        activeServerUrl = normalized,
                        isCustomServer = serverConfigRepository.isCustomOverride(),
                        serverErrorMessage = null
                    )
                }
                onServerChanged()
                true
            },
            onFailure = { error ->
                mutableUiState.update {
                    it.copy(serverErrorMessage = error.message ?: "Enter a valid server URL.")
                }
                false
            }
        )
    }

    fun useRenderCloudServer(): Boolean =
        saveCustomServerUrl(ServerUrlNormalizer.CLOUD_RENDER_BASE_URL)

    fun resetServerUrl() {
        val defaultUrl = serverConfigRepository.resetToDefault()
        mutableUiState.update {
            it.copy(
                activeServerUrl = defaultUrl,
                isCustomServer = false,
                serverErrorMessage = null
            )
        }
        onServerChanged()
    }

    fun clearServerError() {
        mutableUiState.update { it.copy(serverErrorMessage = null) }
    }

    fun refreshCacheSize() {
        viewModelScope.launch {
            val bytes = runCatching { imageCacheManager.diskUsageBytes() }.getOrDefault(0L)
            mutableUiState.update { it.copy(imageCacheBytes = bytes) }
        }
    }

    fun clearImageCache() {
        if (mutableUiState.value.isClearingCache) return
        viewModelScope.launch {
            mutableUiState.update { it.copy(isClearingCache = true, cacheNoticeMessage = null) }
            val result = imageCacheManager.clearCache()
            val bytes = runCatching { imageCacheManager.diskUsageBytes() }.getOrDefault(0L)
            mutableUiState.update {
                it.copy(
                    isClearingCache = false,
                    imageCacheBytes = bytes,
                    cacheNoticeMessage = if (result.isSuccess) {
                        "Image cache cleared."
                    } else {
                        "Unable to clear image cache."
                    }
                )
            }
        }
    }

    fun runDiagnostics() {
        if (mutableUiState.value.isRunningDiagnostics) return
        viewModelScope.launch {
            mutableUiState.update { it.copy(isRunningDiagnostics = true) }
            val startNanos = System.nanoTime()
            val healthResult = runCatching { healthCheck() }
            val elapsedMs = ((System.nanoTime() - startNanos) / 1_000_000L).coerceAtLeast(0L)
            val storiesCount = runCatching { countStories() }.getOrDefault(0)
            val chaptersCount = runCatching { countChapters() }.getOrDefault(0)
            val cacheBytes = runCatching { imageCacheManager.diskUsageBytes() }.getOrDefault(0L)

            val diagnostics = healthResult.fold(
                onSuccess = { health ->
                    val statusText = buildString {
                        append(health.status.ifBlank { "ok" })
                        if (health.database.isNotBlank()) {
                            append(" • db: ")
                            append(health.database)
                        }
                    }
                    RuntimeDiagnostics(
                        activeServerUrl = serverConfigRepository.currentBaseUrl(),
                        isCustomServer = serverConfigRepository.isCustomOverride(),
                        apiReachable = true,
                        apiStatusLabel = statusText,
                        apiLatencyMs = elapsedMs,
                        cachedStoriesCount = storiesCount,
                        cachedChaptersCount = chaptersCount,
                        imageCacheBytes = cacheBytes,
                        isLowRamDevice = isLowRamDevice
                    )
                },
                onFailure = { error ->
                    RuntimeDiagnostics(
                        activeServerUrl = serverConfigRepository.currentBaseUrl(),
                        isCustomServer = serverConfigRepository.isCustomOverride(),
                        apiReachable = false,
                        apiStatusLabel = error.message?.takeIf(String::isNotBlank) ?: "Unreachable",
                        apiLatencyMs = null,
                        cachedStoriesCount = storiesCount,
                        cachedChaptersCount = chaptersCount,
                        imageCacheBytes = cacheBytes,
                        isLowRamDevice = isLowRamDevice
                    )
                }
            )

            mutableUiState.update {
                it.copy(
                    isRunningDiagnostics = false,
                    imageCacheBytes = cacheBytes,
                    diagnostics = diagnostics
                )
            }
        }
    }

    class Factory(
        private val appSettingsRepository: AppSettingsRepository,
        private val serverConfigRepository: ServerConfigRepository,
        private val readerPreferencesRepository: ReaderPreferencesRepository,
        private val imageCacheManager: ImageCacheManager,
        private val healthCheck: suspend () -> HealthDto,
        private val countStories: suspend () -> Int,
        private val countChapters: suspend () -> Int,
        private val isLowRamDevice: Boolean,
        private val onServerChanged: () -> Unit = {}
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass.isAssignableFrom(SettingsViewModel::class.java))
            return SettingsViewModel(
                appSettingsRepository = appSettingsRepository,
                serverConfigRepository = serverConfigRepository,
                readerPreferencesRepository = readerPreferencesRepository,
                imageCacheManager = imageCacheManager,
                healthCheck = healthCheck,
                countStories = countStories,
                countChapters = countChapters,
                isLowRamDevice = isLowRamDevice,
                onServerChanged = onServerChanged
            ) as T
        }
    }
}
