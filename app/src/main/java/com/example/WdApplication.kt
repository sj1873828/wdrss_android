package com.example

import android.app.Application
import com.example.data.local.AppDatabase
import com.example.data.local.PreferencesManager
import com.example.data.remote.GeminiAiService
import com.example.data.remote.NtfyService
import com.example.data.remote.TelegramService
import com.example.data.remote.WebDavService
import com.example.data.sync.SyncManager
import kotlinx.coroutines.launch

import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import okhttp3.Cache
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import java.io.File
import java.util.concurrent.TimeUnit

class WdApplication : Application(), ImageLoaderFactory {

    lateinit var database: AppDatabase
        private set

    lateinit var preferencesManager: PreferencesManager
        private set

    lateinit var sharedHttpClient: OkHttpClient
        private set

    lateinit var webDavService: WebDavService
        private set

    lateinit var geminiAiService: GeminiAiService
        private set

    lateinit var openAiService: com.example.data.remote.OpenAiCompatibleService
        private set

    lateinit var telegramService: TelegramService
        private set

    lateinit var ntfyService: NtfyService
        private set

    lateinit var sshService: com.example.data.remote.SshService
        private set

    lateinit var localRssService: com.example.data.remote.LocalRssService
        private set

    lateinit var libreTranslateService: com.example.data.remote.LibreTranslateService
        private set

    lateinit var syncManager: SyncManager
        private set

    lateinit var localStorageRepository: com.example.data.local.LocalStorageRepository
        private set

    override fun newImageLoader(): ImageLoader {
        val imageHttpClient = sharedHttpClient.newBuilder()
            .cache(null)
            .build()
        return ImageLoader.Builder(this)
            .okHttpClient(imageHttpClient)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.10)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache"))
                    .maxSizeBytes(24 * 1024 * 1024) // 24 MB max disk cache
                    .build()
            }
            .allowHardware(true)
            .allowRgb565(true)
            .respectCacheHeaders(false)
            .crossfade(false)
            .build()
    }

    override fun onCreate() {
        super.onCreate()

        val httpDispatcher = Dispatcher().apply {
            maxRequests = 32
            maxRequestsPerHost = 8
        }
        val httpCache = Cache(
            directory = File(cacheDir, "http_cache"),
            maxSize = 25L * 1024L * 1024L // 25 MB HTTP ETag/304 cache
        )
        sharedHttpClient = OkHttpClient.Builder()
            .dispatcher(httpDispatcher)
            .connectionPool(ConnectionPool(10, 5, TimeUnit.MINUTES))
            .cache(httpCache)
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .writeTimeout(8, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()

        database = AppDatabase.getInstance(this)
        preferencesManager = PreferencesManager(this)
        webDavService = WebDavService(sharedHttpClient)
        geminiAiService = GeminiAiService(sharedHttpClient)
        openAiService = com.example.data.remote.OpenAiCompatibleService(sharedHttpClient)
        sshService = com.example.data.remote.SshService()
        localRssService = com.example.data.remote.LocalRssService(sharedHttpClient)
        libreTranslateService = com.example.data.remote.LibreTranslateService(sharedHttpClient)
        telegramService = TelegramService(sharedHttpClient)
        ntfyService = NtfyService(sharedHttpClient)

        localStorageRepository = com.example.data.local.LocalStorageRepository(
            context = this,
            dao = database.localStorageDao()
        )

        syncManager = SyncManager(
            context = this,
            database = database,
            preferencesManager = preferencesManager,
            webDavService = webDavService
        )

        // Initialize Diagnostic Logger
        com.example.util.DiagnosticLogger.init(this, false)
        kotlinx.coroutines.MainScope().launch(kotlinx.coroutines.Dispatchers.IO) {
            preferencesManager.diagnosticLogsEnabled.collect { enabled ->
                com.example.util.DiagnosticLogger.setLoggingEnabled(enabled)
            }
        }
        com.example.util.DiagnosticLogger.logInfo("WdApplication", "Aplicación iniciada correctamente")

        // Start background battery-friendly sync
        syncManager.startBackgroundSync()
    }
}
