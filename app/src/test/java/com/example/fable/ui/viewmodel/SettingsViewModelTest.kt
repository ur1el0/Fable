package com.example.fable.ui.viewmodel

import com.example.fable.data.local.ImageCacheManager
import com.example.fable.data.remote.dto.HealthDto
import com.example.fable.domain.model.AppAppearance
import com.example.fable.domain.model.AppSettings
import com.example.fable.domain.model.ReaderPreferences
import com.example.fable.domain.model.ServerUrlNormalizer
import com.example.fable.domain.repository.AppSettingsRepository
import com.example.fable.domain.repository.ReaderPreferencesRepository
import com.example.fable.domain.repository.ServerConfigRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun updatesAppSettingsAndPersistsThem() = runTest(dispatcher) {
        val settingsRepo = FakeAppSettingsRepository()
        val viewModel = createViewModel(appSettingsRepository = settingsRepo)
        advanceUntilIdle()

        viewModel.setAppearance(AppAppearance.DARK)
        viewModel.setHapticFeedback(false)
        viewModel.setAutoArchiveCompleted(true)
        advanceUntilIdle()

        val current = viewModel.uiState.value.appSettings
        assertEquals(AppAppearance.DARK, current.appearance)
        assertFalse(current.hapticFeedbackEnabled)
        assertTrue(current.autoArchiveCompleted)
        assertEquals(current, settingsRepo.settings.value)
    }

    @Test
    fun validatesServerUrlChangesTriggersRefreshAndSupportsCloudAndReset() = runTest(dispatcher) {
        var refreshCalls = 0
        val serverRepo = FakeServerConfigRepository(
            defaultUrl = "https://default.fable.test/api/v1/",
            allowCleartext = false
        )
        val viewModel = createViewModel(
            serverConfigRepository = serverRepo,
            onServerChanged = { refreshCalls += 1 }
        )
        advanceUntilIdle()

        assertFalse(viewModel.saveCustomServerUrl("http://192.168.1.50:8001"))
        assertNotNull(viewModel.uiState.value.serverErrorMessage)
        assertEquals(0, refreshCalls)

        assertTrue(viewModel.saveCustomServerUrl("https://my-tunnel.trycloudflare.com"))
        assertNull(viewModel.uiState.value.serverErrorMessage)
        assertEquals("https://my-tunnel.trycloudflare.com/api/v1/", viewModel.uiState.value.activeServerUrl)
        assertTrue(viewModel.uiState.value.isCustomServer)
        assertEquals(1, refreshCalls)

        assertTrue(viewModel.useRenderCloudServer())
        assertEquals(ServerUrlNormalizer.CLOUD_RENDER_BASE_URL, viewModel.uiState.value.activeServerUrl)
        assertEquals(2, refreshCalls)

        viewModel.resetServerUrl()
        assertEquals("https://default.fable.test/api/v1/", viewModel.uiState.value.activeServerUrl)
        assertFalse(viewModel.uiState.value.isCustomServer)
        assertEquals(3, refreshCalls)
    }

    @Test
    fun clearsImageCacheAndUpdatesReportedUsage() = runTest(dispatcher) {
        val cacheManager = FakeImageCacheManager(initialBytes = 4_096L)
        val viewModel = createViewModel(imageCacheManager = cacheManager)
        advanceUntilIdle()
        assertEquals(4_096L, viewModel.uiState.value.imageCacheBytes)

        viewModel.clearImageCache()
        advanceUntilIdle()

        assertEquals(0L, viewModel.uiState.value.imageCacheBytes)
        assertEquals("Image cache cleared.", viewModel.uiState.value.cacheNoticeMessage)
    }

    @Test
    fun runsDiagnosticsForHealthyAndUnreachableBackends() = runTest(dispatcher) {
        var shouldFail = false
        val viewModel = createViewModel(
            healthCheck = {
                if (shouldFail) throw IllegalStateException("Connection refused")
                HealthDto(status = "healthy", database = "connected")
            },
            countStories = { 14 },
            countChapters = { 62 },
            isLowRamDevice = true
        )
        advanceUntilIdle()

        viewModel.runDiagnostics()
        advanceUntilIdle()

        val healthy = viewModel.uiState.value.diagnostics!!
        assertTrue(healthy.apiReachable)
        assertEquals("healthy • db: connected", healthy.apiStatusLabel)
        assertNotNull(healthy.apiLatencyMs)
        assertEquals(14, healthy.cachedStoriesCount)
        assertEquals(62, healthy.cachedChaptersCount)
        assertTrue(healthy.isLowRamDevice)

        shouldFail = true
        viewModel.runDiagnostics()
        advanceUntilIdle()

        val failed = viewModel.uiState.value.diagnostics!!
        assertFalse(failed.apiReachable)
        assertEquals("Connection refused", failed.apiStatusLabel)
        assertNull(failed.apiLatencyMs)
    }

    private fun createViewModel(
        appSettingsRepository: AppSettingsRepository = FakeAppSettingsRepository(),
        serverConfigRepository: ServerConfigRepository = FakeServerConfigRepository(),
        readerPreferencesRepository: ReaderPreferencesRepository = FakeReaderPreferencesRepository(),
        imageCacheManager: ImageCacheManager = FakeImageCacheManager(),
        healthCheck: suspend () -> HealthDto = { HealthDto(status = "healthy", database = "connected") },
        countStories: suspend () -> Int = { 0 },
        countChapters: suspend () -> Int = { 0 },
        isLowRamDevice: Boolean = false,
        onServerChanged: () -> Unit = {}
    ) = SettingsViewModel(
        appSettingsRepository = appSettingsRepository,
        serverConfigRepository = serverConfigRepository,
        readerPreferencesRepository = readerPreferencesRepository,
        imageCacheManager = imageCacheManager,
        healthCheck = healthCheck,
        countStories = countStories,
        countChapters = countChapters,
        isLowRamDevice = isLowRamDevice,
        onServerChanged = onServerChanged
    )

    private class FakeAppSettingsRepository : AppSettingsRepository {
        private val mutable = MutableStateFlow(AppSettings())
        override val settings: StateFlow<AppSettings> = mutable.asStateFlow()
        override fun update(settings: AppSettings) {
            mutable.value = settings
        }
    }

    private class FakeServerConfigRepository(
        private val defaultUrl: String = "https://default.fable.test/api/v1/",
        private val allowCleartext: Boolean = true
    ) : ServerConfigRepository {
        private val mutable = MutableStateFlow(defaultUrl)
        private var custom = false
        override val activeBaseUrl: StateFlow<String> = mutable.asStateFlow()
        override fun currentBaseUrl(): String = mutable.value
        override fun isCustomOverride(): Boolean = custom
        override fun setCustomBaseUrl(rawUrl: String?): Result<String> {
            if (rawUrl.isNullOrBlank()) return Result.success(resetToDefault())
            return ServerUrlNormalizer.normalize(rawUrl, allowCleartext).onSuccess {
                custom = true
                mutable.value = it
            }
        }
        override fun resetToDefault(): String {
            custom = false
            mutable.value = defaultUrl
            return defaultUrl
        }
    }

    private class FakeReaderPreferencesRepository : ReaderPreferencesRepository {
        private var stored = ReaderPreferences()
        override fun read(): ReaderPreferences = stored
        override fun save(preferences: ReaderPreferences) {
            stored = preferences
        }
    }

    private class FakeImageCacheManager(initialBytes: Long = 1_024L) : ImageCacheManager {
        private var bytes = initialBytes
        override suspend fun diskUsageBytes(): Long = bytes
        override suspend fun clearCache(): Result<Unit> {
            bytes = 0L
            return Result.success(Unit)
        }
    }
}
