package com.example.data.sync

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.AppDatabase
import com.example.data.local.ArticleEntity
import com.example.data.local.GroupEntity
import com.example.data.local.PreferencesManager
import com.example.data.model.Article
import com.example.data.model.FeedGroup
import com.example.data.remote.WebDavService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.util.Date

class SyncManager(
    private val context: Context,
    private val database: AppDatabase,
    private val preferencesManager: PreferencesManager,
    private val webDavService: WebDavService
) {

    companion object {
        const val CHANNEL_ID = "wdrss_sync_channel"
        const val NOTIFICATION_ID = 1001
        private const val TAG = "SyncManager"
        private const val MAX_CONCURRENT_GROUPS = 2
        private const val ARCHIVE_RETENTION_MS = 45L * 24L * 3_600_000L
    }

    private var backgroundJob: Job? = null
    private val scope = CoroutineScope(Dispatchers.IO + Job())

    init {
        createNotificationChannel()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val name = "Notificaciones de Feeds"
            val desc = "Avisa cuando hay nuevas noticias disponibles en tus feeds"
            val importance = NotificationManager.IMPORTANCE_DEFAULT
            val channel = NotificationChannel(CHANNEL_ID, name, importance).apply {
                description = desc
            }
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(channel)
        }
    }

    fun startBackgroundSync() {
        backgroundJob?.cancel()
        backgroundJob = scope.launch {
            // Delay first run so it never competes with app startup and immediate cache loading
            delay(30_000L)
            while (isActive) {
                try {
                    val enabled = preferencesManager.autoSyncEnabled.first()
                    val intervalMinutes = preferencesManager.autoSyncInterval.first()

                    if (enabled && isBatteryAcceptable() && isNetworkAvailable()) {
                        syncAllFeeds(isBackground = true)
                    }

                    val sleepMillis = (intervalMinutes.coerceAtLeast(15)) * 60 * 1000L
                    delay(sleepMillis)
                } catch (e: Exception) {
                    Log.e(TAG, "Error in background sync loop: ${e.message}")
                    delay(60_000L)
                }
            }
        }
    }

    fun stopBackgroundSync() {
        backgroundJob?.cancel()
        backgroundJob = null
    }

    suspend fun syncAllFeeds(isBackground: Boolean = false): Result<SyncSummary> {
        val webdavUrl = preferencesManager.webdavUrl.first()
        val user = preferencesManager.webdavUser.first()
        val pass = preferencesManager.webdavPass.first()
        val notificationsEnabled = preferencesManager.notificationsEnabled.first()

        try {
            val groups = webDavService.getGroupList(webdavUrl, user, pass)

            // Save groups to DB (preserving remoteBaseName)
            val groupEntities = groups.map {
                GroupEntity(
                    id = it.id,
                    name = it.name,
                    isPrivate = it.isPrivate,
                    lastSync = System.currentTimeMillis(),
                    syncFileName = it.syncFileName,
                    remoteBaseName = it.remoteBaseName
                )
            }
            database.articleDao().insertGroups(groupEntities)

            val syncableGroups = groups.filterNot {
                it.id in listOf("resumen", "resumen-total", "tts", "favoritos", "guardar", "relevantes")
            }

            // 1. Download and sync groups concurrently with bounded semaphore (2)
            val semaphore = Semaphore(MAX_CONCURRENT_GROUPS)
            val groupCounts = coroutineScope {
                syncableGroups.map { group ->
                    async {
                        semaphore.withPermit {
                            try {
                                val downloaded = webDavService.downloadGroupArticles(context, webdavUrl, user, pass, group)
                                if (downloaded.isEmpty()) return@withPermit 0 to 0

                                val newForGroup = database.articleDao().upsertGroupArticlesTransactional(
                                    groupName = group.id,
                                    articles = downloaded,
                                    archivePreviousActive = true,
                                    isArchivedBatch = false
                                )
                                newForGroup to downloaded.size
                            } catch (groupError: Exception) {
                                Log.w(TAG, "Non-fatal error syncing group ${group.id}: ${groupError.message}")
                                0 to 0
                            }
                        }
                    }
                }.awaitAll()
            }

            var newArticlesTotal = groupCounts.sumOf { it.first }
            val totalArticlesCount = groupCounts.sumOf { it.second }

            // 2. Sync summaries (JSON first, CSV fallback)
            try {
                newArticlesTotal += syncSummaryFilesInternal(webdavUrl, user, pass)
            } catch (se: Exception) {
                Log.w(TAG, "Error syncing summaries: ${se.message}")
            }

            // 3. Sync read status from server (_read.txt) in a single transaction
            try {
                val serverReadHashes = webDavService.downloadReadHashes(webdavUrl, user, pass).toList()
                if (serverReadHashes.isNotEmpty()) {
                    database.articleDao().markMultipleAsReadTransactional(serverReadHashes)
                }
            } catch (e: Exception) {
                Log.w(TAG, "Error syncing _read.txt: ${e.message}")
            }

            // 4. Prune old non-favorite/non-saved archived articles to keep SQLite lightweight
            try {
                database.articleDao().pruneStaleArchived(System.currentTimeMillis() - ARCHIVE_RETENTION_MS)
            } catch (_: Exception) {}

            val timestampStr = com.example.util.SafeDateFormat.format("dd/MM HH:mm", Date())
            preferencesManager.saveLastSyncTime(timestampStr)

            if (isBackground && newArticlesTotal > 0 && notificationsEnabled) {
                showNewArticlesNotification(newArticlesTotal)
            }

            return Result.success(
                SyncSummary(
                    totalArticles = totalArticlesCount,
                    newArticles = newArticlesTotal,
                    groupsSynced = groups.size,
                    syncTime = timestampStr
                )
            )
        } catch (e: Exception) {
            Log.e(TAG, "Sync error: ${e.message}", e)
            return Result.failure(e)
        }
    }

    private suspend fun syncSummaryFilesInternal(webdavUrl: String, user: String, pass: String): Int {
        if (webdavUrl.isBlank()) return 0
        val jsonCandidates = listOf("Resúmenes.json", "resumenes.json", "Resumen.json")
        val csvCandidates = listOf("Resúmenes_sync.txt", "resumenes_sync.txt", "Resumen_sync.txt")

        var parsedSummaries: List<Article> = emptyList()
        for (jFile in jsonCandidates) {
            val sUrl = webDavService.buildSafeUrl(webdavUrl, jFile)
            val sContent = webDavService.getFileContent(sUrl, user, pass, bypassCache = false)
            if (!sContent.isNullOrBlank()) {
                val parsed = webDavService.parseGroupJson(sContent, "resumenes", isArchived = false)
                if (parsed.isNotEmpty()) {
                    parsedSummaries = parsed
                    break
                }
            }
        }
        if (parsedSummaries.isEmpty()) {
            for (sFile in csvCandidates) {
                val sUrl = webDavService.buildSafeUrl(webdavUrl, sFile)
                val sContent = webDavService.getFileContent(sUrl, user, pass, bypassCache = false)
                if (!sContent.isNullOrBlank()) {
                    val parsed = webDavService.parseSyncCsv(sContent, "resumenes")
                    if (parsed.isNotEmpty()) {
                        parsedSummaries = parsed
                        break
                    }
                }
            }
        }
        if (parsedSummaries.isEmpty()) return 0

        val normalized = parsedSummaries.map { art ->
            art.copy(aiSummary = art.description, groupName = "resumenes")
        }
        return database.articleDao().upsertGroupArticlesTransactional(
            groupName = "resumenes",
            articles = normalized,
            archivePreviousActive = false,
            isArchivedBatch = false
        )
    }

    suspend fun syncSingleGroup(groupName: String, isPrivate: Boolean = false): Result<Int> {
        val webdavUrl = preferencesManager.webdavUrl.first()
        val user = preferencesManager.webdavUser.first()
        val pass = preferencesManager.webdavPass.first()

        try {
            val normGroup = WebDavService.normalizeGroupId(groupName)
            if (normGroup in listOf("resumenes", "resumen", "resúmenes")) {
                val totalNew = syncSummaryFilesInternal(webdavUrl, user, pass)
                return Result.success(totalNew)
            }

            val groups = webDavService.getGroupList(webdavUrl, user, pass)
            val cachedGroup = database.articleDao().getGroupById(normGroup)
            val fallbackRemoteBase = cachedGroup?.remoteBaseName?.ifBlank {
                WebDavService.extractRemoteBaseName(cachedGroup.syncFileName)
            }?.ifBlank { normGroup } ?: WebDavService.extractRemoteBaseName(groupName).ifBlank { normGroup }
            val fallbackSyncFile = cachedGroup?.syncFileName?.ifBlank { "${fallbackRemoteBase}.json" } ?: "${fallbackRemoteBase}.json"
            val targetGroup = groups.firstOrNull { it.id.equals(normGroup, ignoreCase = true) || it.id.equals(groupName, ignoreCase = true) }
                ?: FeedGroup(
                    id = normGroup,
                    name = WebDavService.cleanCategoryTitle(normGroup),
                    syncFileName = fallbackSyncFile,
                    isPrivate = isPrivate || (cachedGroup?.isPrivate == true),
                    sourceLang = WebDavService.extractGroupLanguage(fallbackSyncFile, normGroup),
                    remoteBaseName = fallbackRemoteBase
                )

            val downloaded = webDavService.downloadGroupArticles(context, webdavUrl, user, pass, targetGroup)
            val newCount = if (downloaded.isNotEmpty()) {
                database.articleDao().upsertGroupArticlesTransactional(
                    groupName = normGroup,
                    articles = downloaded,
                    archivePreviousActive = true,
                    isArchivedBatch = false
                )
            } else {
                0
            }
            val timestampStr = com.example.util.SafeDateFormat.format("dd/MM HH:mm", Date())
            preferencesManager.saveLastSyncTime(timestampStr)
            return Result.success(newCount)
        } catch (e: Exception) {
            return Result.failure(e)
        }
    }

    suspend fun syncArchiveForGroup(group: FeedGroup): Result<Int> {
        val webdavUrl = preferencesManager.webdavUrl.first()
        val user = preferencesManager.webdavUser.first()
        val pass = preferencesManager.webdavPass.first()

        return try {
            val normGroup = WebDavService.normalizeGroupId(group.id)
            val archiveItems = webDavService.downloadGroupArchiveArticles(context, webdavUrl, user, pass, group)
            if (archiveItems.isEmpty()) return Result.success(0)

            val insertedNew = database.articleDao().upsertGroupArticlesTransactional(
                groupName = normGroup,
                articles = archiveItems,
                archivePreviousActive = false,
                isArchivedBatch = true,
                preserveActiveIfNotArchived = true
            )
            Result.success(insertedNew)
        } catch (e: Exception) {
            Log.w(TAG, "Error loading archive for ${group.id}: ${e.message}")
            Result.failure(e)
        }
    }


    private fun showNewArticlesNotification(count: Int) {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0)
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("wdrss: $count noticias nuevas")
            .setContentText("Tus feeds se han sincronizado con las últimas novedades.")
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIFICATION_ID, notification)
    }

    private fun isNetworkAvailable(): Boolean {
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } catch (_: Exception) {
            true
        }
    }

    private fun isBatteryAcceptable(): Boolean {
        return try {
            val ifilter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
            val batteryStatus = context.registerReceiver(null, ifilter)
            val level = batteryStatus?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = batteryStatus?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
            val batteryPct = if (level != -1 && scale != -1) (level / scale.toFloat()) * 100 else 100f
            val isLow = batteryStatus?.getBooleanExtra(BatteryManager.EXTRA_BATTERY_LOW, false) ?: false
            !isLow && batteryPct > 15f
        } catch (_: Exception) {
            true
        }
    }
}

data class SyncSummary(
    val totalArticles: Int,
    val newArticles: Int,
    val groupsSynced: Int,
    val syncTime: String
)
