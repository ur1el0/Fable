package com.example.fable

import android.app.ActivityManager
import android.app.Application
import androidx.room.Room
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.memory.MemoryCache
import coil3.request.allowRgb565
import coil3.request.crossfade
import com.example.fable.data.audio.AndroidAudioNarrator
import com.example.fable.data.local.CoilImageCacheManager
import com.example.fable.data.local.DeviceIdentityStore
import com.example.fable.data.local.FableDatabase
import com.example.fable.data.local.ImageCacheManager
import com.example.fable.data.local.SecureSessionStore
import com.example.fable.data.local.SharedPreferencesAppSettingsRepository
import com.example.fable.data.local.SharedPreferencesReaderPreferencesRepository
import com.example.fable.data.local.SharedPreferencesServerConfigRepository
import com.example.fable.data.local.SharedPreferencesUserDiscoveryPrefsRepository
import com.example.fable.data.local.SharedPreferencesWriterDraftRepository
import com.example.fable.data.local.StoryDao
import com.example.fable.data.remote.FableApiService
import com.example.fable.data.repository.RemoteAccountRepository
import com.example.fable.data.repository.RoomAnnotationRepository
import com.example.fable.data.repository.RoomReadingStatsRepository
import com.example.fable.data.repository.RoomStoryRepository
import com.example.fable.domain.audio.AudioNarrator
import com.example.fable.domain.repository.AccountRepository
import com.example.fable.domain.repository.AnnotationRepository
import com.example.fable.domain.repository.AppSettingsRepository
import com.example.fable.domain.repository.ReaderPreferencesRepository
import com.example.fable.domain.repository.ReadingStatsRepository
import com.example.fable.domain.repository.ServerConfigRepository
import com.example.fable.domain.repository.StoryRepository
import com.example.fable.domain.repository.UserDiscoveryPrefsRepository
import com.example.fable.domain.repository.WriterDraftRepository
import okio.Path.Companion.toOkioPath
import java.io.File

class FableApplication : Application(), SingletonImageLoader.Factory {
    lateinit var sessionStore: SecureSessionStore
        private set
    lateinit var deviceIdentityStore: DeviceIdentityStore
        private set
    lateinit var serverConfigRepository: ServerConfigRepository
        private set
    lateinit var appSettingsRepository: AppSettingsRepository
        private set
    lateinit var imageCacheManager: ImageCacheManager
        private set
    lateinit var storyDao: StoryDao
        private set
    lateinit var apiService: FableApiService
        private set
    lateinit var storyRepository: StoryRepository
        private set
    lateinit var accountRepository: AccountRepository
        private set
    lateinit var readingStatsRepository: ReadingStatsRepository
        private set
    lateinit var annotationRepository: AnnotationRepository
        private set
    lateinit var readerPreferencesRepository: ReaderPreferencesRepository
        private set
    lateinit var writerDraftRepository: WriterDraftRepository
        private set
    lateinit var userDiscoveryPrefsRepository: UserDiscoveryPrefsRepository
        private set
    lateinit var audioNarrator: AudioNarrator
        private set
    var isLowRamDevice: Boolean = false
        private set

    override fun onCreate() {
        super.onCreate()
        isLowRamDevice = (getSystemService(ACTIVITY_SERVICE) as? ActivityManager)?.isLowRamDevice == true
        val database = Room.databaseBuilder(
            applicationContext,
            FableDatabase::class.java,
            "fable.db"
        ).addMigrations(
            FableDatabase.MIGRATION_1_2,
            FableDatabase.MIGRATION_2_3,
            FableDatabase.MIGRATION_3_4
        ).build()
        storyDao = database.storyDao()
        sessionStore = SecureSessionStore(applicationContext)
        deviceIdentityStore = DeviceIdentityStore(applicationContext)
        appSettingsRepository = SharedPreferencesAppSettingsRepository(applicationContext)
        serverConfigRepository = SharedPreferencesServerConfigRepository(
            context = applicationContext,
            defaultBaseUrl = BuildConfig.FABLE_API_BASE_URL,
            allowCleartextHttp = BuildConfig.DEBUG
        )
        imageCacheManager = CoilImageCacheManager(applicationContext)
        apiService = FableApiService(
            baseUrlProvider = serverConfigRepository::currentBaseUrl,
            accessTokenProvider = sessionStore::readAccessToken
        )
        storyRepository = RoomStoryRepository(
            api = apiService,
            dao = storyDao,
            deviceId = deviceIdentityStore.getOrCreateDeviceId(),
            accessTokenProvider = sessionStore::readAccessToken
        )
        accountRepository = RemoteAccountRepository(apiService, sessionStore)
        readingStatsRepository = RoomReadingStatsRepository(
            api = apiService,
            dao = database.readingStatsDao(),
            accessTokenProvider = sessionStore::readAccessToken
        )
        annotationRepository = RoomAnnotationRepository(database.annotationDao())
        readerPreferencesRepository = SharedPreferencesReaderPreferencesRepository(applicationContext)
        writerDraftRepository = SharedPreferencesWriterDraftRepository(applicationContext)
        userDiscoveryPrefsRepository = SharedPreferencesUserDiscoveryPrefsRepository(applicationContext)
        audioNarrator = AndroidAudioNarrator(applicationContext)
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader {
        val memoryPercent = if (isLowRamDevice) 0.15 else 0.22
        val diskBytes = if (isLowRamDevice) 50L * 1024L * 1024L else 100L * 1024L * 1024L
        return ImageLoader.Builder(context)
            .memoryCache {
                MemoryCache.Builder()
                    .maxSizePercent(context, memoryPercent)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(File(cacheDir, CoilImageCacheManager.DEFAULT_CACHE_DIR_NAME).toOkioPath())
                    .maxSizeBytes(diskBytes)
                    .build()
            }
            .allowRgb565(isLowRamDevice)
            .crossfade(!isLowRamDevice)
            .build()
    }
}
