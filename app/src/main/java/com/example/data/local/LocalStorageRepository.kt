package com.example.data.local

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.util.Log
import android.util.Size
import androidx.core.content.ContextCompat
import com.example.data.model.LocalFolder
import com.example.data.model.LocalMediaFilter
import com.example.data.model.LocalStorageSyncState
import com.example.data.model.LocalTrack
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.Locale
import kotlin.coroutines.coroutineContext

/**
 * Pure-Kotlin helpers for deterministic file and folder signatures so incremental sync
 * can skip unchanged folders and tracks in O(1) without reading media headers.
 */
object LocalStorageSignatures {
    private val AUDIO_EXTENSIONS = setOf(
        "mp3", "m4a", "aac", "flac", "ogg", "opus", "wav", "wma", "alac", "aiff", "mid", "midi", "amr"
    )
    private val FOLDER_ART_NAMES = setOf(
        "cover.jpg", "cover.jpeg", "cover.png", "cover.webp",
        "folder.jpg", "folder.jpeg", "folder.png",
        "albumart.jpg", "albumart.jpeg", "albumart.png",
        "front.jpg", "front.jpeg", "front.png"
    )
    private val IGNORED_DIR_NAMES = setOf(
        "android", ".thumbnails", ".trash", ".trashed", ".git", "lost.dir"
    )

    fun isAudioExtension(fileName: String, mimeType: String = ""): Boolean {
        if (mimeType.startsWith("audio/", ignoreCase = true)) return true
        val ext = fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
        return ext in AUDIO_EXTENSIONS
    }

    fun isFolderArtFile(fileName: String): Boolean =
        fileName.lowercase(Locale.ROOT) in FOLDER_ART_NAMES

    fun isIgnoredDirectory(dirName: String): Boolean {
        val lower = dirName.lowercase(Locale.ROOT)
        return lower.startsWith(".") || lower in IGNORED_DIR_NAMES
    }

    fun computeFileSignature(
        sizeBytes: Long,
        dateModifiedSec: Long,
        fileName: String
    ): String = "v1:$sizeBytes:$dateModifiedSec:${fileName.lowercase(Locale.ROOT)}"

    fun computeFolderSignature(
        folderLastModifiedMs: Long,
        childEntries: List<Pair<String, String>>
    ): String {
        val sorted = childEntries.sortedBy { it.first }
        val digest = MessageDigest.getInstance("SHA-256")
        digest.update("dir:$folderLastModifiedMs:${sorted.size}".toByteArray(Charsets.UTF_8))
        for ((nameOrPath, sig) in sorted) {
            digest.update(0)
            digest.update(nameOrPath.toByteArray(Charsets.UTF_8))
            digest.update(1)
            digest.update(sig.toByteArray(Charsets.UTF_8))
        }
        return digest.digest().joinToString("") { "%02x".format(it) }.take(32)
    }

    fun hashKey(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }.take(28)
    }

    fun cleanTitleFromFileName(fileName: String): String {
        val base = fileName.substringBeforeLast('.', fileName)
        return base.replace('_', ' ').trim().ifBlank { fileName }
    }
}

data class DiscoveredStorageItem(
    val path: String,
    val uriString: String,
    val folderPath: String,
    val folderName: String,
    val parentFolderPath: String,
    val fileName: String,
    val sizeBytes: Long,
    val dateModifiedSec: Long,
    val mimeType: String,
    val isAudio: Boolean,
    val mediaStoreId: Long = 0L,
    val mediaStoreTitle: String = "",
    val mediaStoreArtist: String = "",
    val mediaStoreAlbum: String = "",
    val mediaStoreDurationMs: Long = 0L,
    val folderLastModifiedMs: Long = 0L,
    val isSafTree: Boolean = false
) {
    val fileSignature: String = LocalStorageSignatures.computeFileSignature(
        sizeBytes = sizeBytes,
        dateModifiedSec = dateModifiedSec,
        fileName = fileName
    )
}

data class FolderScanPlan(
    val folderPath: String,
    val displayName: String,
    val parentPath: String,
    val lastModifiedMs: Long,
    val folderSignature: String,
    val items: List<DiscoveredStorageItem>,
    val isSafTree: Boolean,
    val folderArtPath: String? = null
)

data class IncrementalDiffResult(
    val skippedFolders: List<FolderScanPlan>,
    val changedFolders: List<FolderScanPlan>,
    val unchangedTrackPaths: Set<String>,
    val deletedTrackPaths: List<String>,
    val deletedFolderPaths: List<String>
)

class LocalStorageRepository(
    private val context: Context,
    private val dao: LocalStorageDao,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {
    companion object {
        private const val TAG = "LocalStorageRepo"
        private const val BATCH_SIZE = 45
        private const val PROGRESS_THROTTLE_MS = 250L
        private const val COVER_MAX_PX = 256
        private const val MAX_EMBEDDED_COVER_BYTES = 4 * 1024 * 1024
    }

    private val syncMutex = Mutex()
    private val coverCacheDir: File by lazy {
        File(context.filesDir, "local_covers").apply {
            if (!exists()) mkdirs()
        }
    }

    private val _syncState = MutableStateFlow(LocalStorageSyncState())
    val syncState: StateFlow<LocalStorageSyncState> = _syncState.asStateFlow()

    fun observeTracks(
        query: String,
        folderPath: String?,
        filter: LocalMediaFilter
    ): Flow<List<LocalTrack>> {
        val mediaMode = when (filter) {
            LocalMediaFilter.ALL -> 0
            LocalMediaFilter.AUDIO_ONLY -> 1
            LocalMediaFilter.DOCUMENTS_OTHER -> 2
        }
        return dao.observeTracksFiltered(
            query = query.trim(),
            folderPath = folderPath,
            mediaMode = mediaMode
        ).map { list -> list.map { it.toDomain() } }
    }

    fun observeFolders(query: String): Flow<List<LocalFolder>> =
        dao.observeFoldersFiltered(query.trim()).map { list -> list.map { it.toDomain() } }

    fun observeTrackCount(): Flow<Int> = dao.observeTrackCount()
    fun observeAudioCount(): Flow<Int> = dao.observeAudioCount()
    fun observeFolderCount(): Flow<Int> = dao.observeFolderCount()

    fun hasStorageReadPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_MEDIA_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
        }
    }

    fun hasAnyPersistedSafFolder(): Boolean =
        context.contentResolver.persistedUriPermissions.any { it.isReadPermission }

    fun persistSafFolderPermission(uri: Uri) {
        try {
            val flags = android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
            context.contentResolver.takePersistableUriPermission(uri, flags)
        } catch (e: Exception) {
            Log.w(TAG, "Unable to persist SAF permission for $uri: ${e.message}")
        }
    }

    /**
     * Pure diff planner comparing discovered folders and files against persisted SQLite signatures.
     */
    fun planIncrementalDiff(
        discoveredFolders: List<FolderScanPlan>,
        existingFolders: Map<String, LocalFolderEntity>,
        existingTracks: Map<String, TrackSignatureRow>,
        forceFullResync: Boolean,
        coverExists: (String) -> Boolean = { path -> File(path).exists() }
    ): IncrementalDiffResult {
        val skippedFolders = mutableListOf<FolderScanPlan>()
        val changedFolders = mutableListOf<FolderScanPlan>()
        val unchangedTrackPaths = HashSet<String>(existingTracks.size)
        val allSeenTrackPaths = HashSet<String>()
        val allSeenFolderPaths = HashSet<String>()

        for (folderPlan in discoveredFolders) {
            allSeenFolderPaths.add(folderPlan.folderPath)
            for (item in folderPlan.items) {
                allSeenTrackPaths.add(item.path)
            }

            val existingFolder = existingFolders[folderPlan.folderPath]
            val canSkipFolder = !forceFullResync &&
                existingFolder != null &&
                existingFolder.folderSignature == folderPlan.folderSignature &&
                existingFolder.itemCount == folderPlan.items.size &&
                folderPlan.items.all { item ->
                    val ex = existingTracks[item.path]
                    ex != null &&
                        ex.fileSignature == item.fileSignature &&
                        (ex.coverPath == null || coverExists(ex.coverPath))
                }

            if (canSkipFolder) {
                skippedFolders.add(folderPlan)
                for (item in folderPlan.items) {
                    unchangedTrackPaths.add(item.path)
                }
            } else {
                changedFolders.add(folderPlan)
                if (!forceFullResync) {
                    for (item in folderPlan.items) {
                        val ex = existingTracks[item.path]
                        if (ex != null &&
                            ex.fileSignature == item.fileSignature &&
                            (ex.coverPath == null || coverExists(ex.coverPath))
                        ) {
                            unchangedTrackPaths.add(item.path)
                        }
                    }
                }
            }
        }

        val deletedTracks = existingTracks.keys.filter { it !in allSeenTrackPaths }
        val deletedFolders = existingFolders.keys.filter { it !in allSeenFolderPaths }

        return IncrementalDiffResult(
            skippedFolders = skippedFolders,
            changedFolders = changedFolders,
            unchangedTrackPaths = unchangedTrackPaths,
            deletedTrackPaths = deletedTracks,
            deletedFolderPaths = deletedFolders
        )
    }

    /**
     * Runs incremental (or forced full) sync completely on Dispatchers.IO, emitting real-time
     * progress and committing partial SQLite batches so the UI updates smoothly without blocking.
     */
    suspend fun syncInternalStorage(forceFullResync: Boolean = false) = withContext(ioDispatcher) {
        if (syncMutex.isLocked) return@withContext

        syncMutex.withLock {
            val startTime = System.currentTimeMillis()
            var lastProgressEmitMs = 0L

            fun emitProgress(
                progress: Float,
                processed: Int,
                total: Int,
                skippedFolders: Int,
                skippedTracks: Int,
                updatedTracks: Int,
                deletedTracks: Int,
                currentFolder: String,
                phaseMessage: String,
                force: Boolean = false
            ) {
                val now = System.currentTimeMillis()
                if (!force && (now - lastProgressEmitMs) < PROGRESS_THROTTLE_MS) return
                lastProgressEmitMs = now
                _syncState.value = LocalStorageSyncState(
                    isSyncing = true,
                    isIncremental = !forceFullResync,
                    progress = progress.coerceIn(0f, 1f),
                    processedCount = processed,
                    totalCount = total,
                    skippedFoldersCount = skippedFolders,
                    skippedTracksCount = skippedTracks,
                    updatedTracksCount = updatedTracks,
                    deletedTracksCount = deletedTracks,
                    currentFolder = currentFolder,
                    phaseMessage = phaseMessage,
                    lastCompletedAt = _syncState.value.lastCompletedAt,
                    errorMessage = null
                )
            }

            try {
                emitProgress(
                    progress = 0.02f,
                    processed = 0,
                    total = 0,
                    skippedFolders = 0,
                    skippedTracks = 0,
                    updatedTracks = 0,
                    deletedTracks = 0,
                    currentFolder = "",
                    phaseMessage = "Cargando índice SQLite...",
                    force = true
                )

                val existingFolders = dao.getAllFoldersOnce().associateBy { it.folderPath }
                val existingTracksList = dao.getAllTrackSignaturesOnce()
                val existingTracks = existingTracksList.associateBy { it.path }

                coroutineContext.ensureActive()
                emitProgress(
                    progress = 0.08f,
                    processed = 0,
                    total = 0,
                    skippedFolders = 0,
                    skippedTracks = 0,
                    updatedTracks = 0,
                    deletedTracks = 0,
                    currentFolder = "",
                    phaseMessage = "Verificando firmas y fechas de modificación...",
                    force = true
                )

                val folderPlans = discoverAllFolders()
                coroutineContext.ensureActive()

                val totalDiscoveredTracks = folderPlans.sumOf { it.items.size }
                val diff = planIncrementalDiff(
                    discoveredFolders = folderPlans,
                    existingFolders = existingFolders,
                    existingTracks = existingTracks,
                    forceFullResync = forceFullResync
                )

                // Delete removed entries right away so stale files disappear cleanly
                var deletedCount = 0
                if (diff.deletedTrackPaths.isNotEmpty()) {
                    diff.deletedTrackPaths.chunked(300).forEach { chunk ->
                        dao.deleteTracksByPaths(chunk)
                    }
                    deletedCount += diff.deletedTrackPaths.size
                }
                if (diff.deletedFolderPaths.isNotEmpty()) {
                    diff.deletedFolderPaths.chunked(300).forEach { chunk ->
                        dao.deleteFoldersByPaths(chunk)
                    }
                }

                val skippedFoldersCount = diff.skippedFolders.size
                var skippedTracksCount = diff.skippedFolders.sumOf { it.items.size }
                var processedCount = skippedTracksCount
                var updatedTracksCount = 0

                if (diff.changedFolders.isEmpty() && deletedCount == 0) {
                    val finishedAt = System.currentTimeMillis()
                    _syncState.value = LocalStorageSyncState(
                        isSyncing = false,
                        isIncremental = !forceFullResync,
                        progress = 1f,
                        processedCount = totalDiscoveredTracks,
                        totalCount = totalDiscoveredTracks,
                        skippedFoldersCount = skippedFoldersCount,
                        skippedTracksCount = skippedTracksCount,
                        updatedTracksCount = 0,
                        deletedTracksCount = 0,
                        currentFolder = "",
                        phaseMessage = if (totalDiscoveredTracks == 0) {
                            "Sin archivos nuevos en el almacenamiento"
                        } else {
                            "Al día ($skippedFoldersCount carpetas y $skippedTracksCount pistas intactas omitidas)"
                        },
                        lastCompletedAt = finishedAt
                    )
                    return@withLock
                }

                emitProgress(
                    progress = if (totalDiscoveredTracks > 0) {
                        (processedCount.toFloat() / totalDiscoveredTracks.toFloat()).coerceIn(0.1f, 0.95f)
                    } else 0.2f,
                    processed = processedCount,
                    total = totalDiscoveredTracks,
                    skippedFolders = skippedFoldersCount,
                    skippedTracks = skippedTracksCount,
                    updatedTracks = updatedTracksCount,
                    deletedTracks = deletedCount,
                    currentFolder = diff.changedFolders.firstOrNull()?.displayName ?: "",
                    phaseMessage = "Omitidas $skippedFoldersCount carpetas intactas; analizando ${diff.changedFolders.size} carpetas modificadas...",
                    force = true
                )

                val trackBatch = ArrayList<LocalTrackEntity>(BATCH_SIZE)
                val folderBatch = ArrayList<LocalFolderEntity>(BATCH_SIZE)
                val pendingChangedFoldersMap = HashMap<String, LocalFolderEntity>()

                for (plan in diff.changedFolders) {
                    coroutineContext.ensureActive()
                    val folderNow = System.currentTimeMillis()
                    val folderEntity = LocalFolderEntity(
                        folderPath = plan.folderPath,
                        displayName = plan.displayName,
                        parentPath = plan.parentPath,
                        lastModifiedMs = plan.lastModifiedMs,
                        folderSignature = plan.folderSignature,
                        itemCount = plan.items.size,
                        isSafTree = plan.isSafTree,
                        lastSyncedAt = folderNow
                    )
                    pendingChangedFoldersMap[plan.folderPath] = folderEntity

                    for (item in plan.items) {
                        coroutineContext.ensureActive()
                        if (item.path in diff.unchangedTrackPaths) {
                            skippedTracksCount++
                            processedCount++
                        } else {
                            val extracted = extractTrackMetadataAndCover(item, plan.folderArtPath)
                            trackBatch.add(extracted)
                            updatedTracksCount++
                            processedCount++
                        }

                        if (trackBatch.size >= BATCH_SIZE) {
                            val partialFolders = plan.folderPath.let { fp ->
                                listOfNotNull(pendingChangedFoldersMap[fp])
                            }
                            dao.applyBatch(trackBatch.toList(), partialFolders)
                            trackBatch.clear()
                        }

                        val pct = if (totalDiscoveredTracks > 0) {
                            (processedCount.toFloat() / totalDiscoveredTracks.toFloat()).coerceIn(0.05f, 0.99f)
                        } else 0.5f

                        emitProgress(
                            progress = pct,
                            processed = processedCount,
                            total = totalDiscoveredTracks,
                            skippedFolders = skippedFoldersCount,
                            skippedTracks = skippedTracksCount,
                            updatedTracks = updatedTracksCount,
                            deletedTracks = deletedCount,
                            currentFolder = plan.displayName,
                            phaseMessage = "Indexando ${plan.displayName} ($processedCount/$totalDiscoveredTracks)"
                        )
                    }

                    folderBatch.add(folderEntity)
                    if (folderBatch.size >= BATCH_SIZE) {
                        dao.applyBatch(trackBatch.toList(), folderBatch.toList())
                        trackBatch.clear()
                        folderBatch.clear()
                    }
                }

                // Commit remaining partial batch
                if (trackBatch.isNotEmpty() || folderBatch.isNotEmpty()) {
                    dao.applyBatch(trackBatch.toList(), folderBatch.toList())
                    trackBatch.clear()
                    folderBatch.clear()
                }

                // Cleanup orphaned cover art thumbnails
                cleanupOrphanedCovers()

                val elapsed = System.currentTimeMillis() - startTime
                val summaryMsg = buildString {
                    append("Sincronizado en ${elapsed} ms: ")
                    append("$updatedTracksCount actualizadas, ")
                    append("$skippedTracksCount pistas y $skippedFoldersCount carpetas omitidas")
                    if (deletedCount > 0) append(", $deletedCount eliminadas")
                }

                _syncState.value = LocalStorageSyncState(
                    isSyncing = false,
                    isIncremental = !forceFullResync,
                    progress = 1f,
                    processedCount = totalDiscoveredTracks,
                    totalCount = totalDiscoveredTracks,
                    skippedFoldersCount = skippedFoldersCount,
                    skippedTracksCount = skippedTracksCount,
                    updatedTracksCount = updatedTracksCount,
                    deletedTracksCount = deletedCount,
                    currentFolder = "",
                    phaseMessage = summaryMsg,
                    lastCompletedAt = System.currentTimeMillis(),
                    errorMessage = null
                )
            } catch (ce: kotlinx.coroutines.CancellationException) {
                _syncState.value = _syncState.value.copy(
                    isSyncing = false,
                    phaseMessage = "Sincronización cancelada"
                )
                throw ce
            } catch (e: Exception) {
                Log.e(TAG, "Error during incremental local storage sync: ${e.message}", e)
                _syncState.value = _syncState.value.copy(
                    isSyncing = false,
                    errorMessage = e.message ?: "Error al escanear el almacenamiento interno",
                    phaseMessage = "Error: ${e.message ?: "fallo desconocido"}"
                )
            }
        }
    }

    private suspend fun discoverAllFolders(): List<FolderScanPlan> {
        val itemsByPath = LinkedHashMap<String, DiscoveredStorageItem>(512)
        val folderArtByFolder = HashMap<String, String>()
        val folderLastModByFolder = HashMap<String, Long>()

        // 1. Query MediaStore.Audio (fast indexed query for all audio tracks on internal storage)
        if (hasStorageReadPermission()) {
            queryMediaStoreAudio(itemsByPath, folderLastModByFolder)
        }

        // 2. Walk readable direct directories on /storage/emulated/0 (captures non-indexed files + folder mtimes + folder art)
        val rootDir = runCatching { Environment.getExternalStorageDirectory() }.getOrNull()
        if (rootDir != null && rootDir.exists() && rootDir.canRead()) {
            walkDirectStorageDirectory(
                dir = rootDir,
                itemsByPath = itemsByPath,
                folderArtByFolder = folderArtByFolder,
                folderLastModByFolder = folderLastModByFolder,
                depth = 0
            )
        }

        // 3. Query MediaStore.Files for any remaining accessible files (downloads, docs, podcasts)
        if (hasStorageReadPermission()) {
            queryMediaStoreFiles(itemsByPath)
        }

        // 4. Query any persisted SAF tree folders added by the user
        val safRoots = context.contentResolver.persistedUriPermissions.filter { it.isReadPermission }
        for (perm in safRoots) {
            coroutineContext.ensureActive()
            walkSafTree(
                treeUri = perm.uri,
                itemsByPath = itemsByPath,
                folderArtByFolder = folderArtByFolder,
                folderLastModByFolder = folderLastModByFolder
            )
        }

        // Group discovered items by folderPath and compute deterministic folderSignature
        val grouped = LinkedHashMap<String, MutableList<DiscoveredStorageItem>>()
        for (item in itemsByPath.values) {
            grouped.getOrPut(item.folderPath) { ArrayList() }.add(item)
        }

        val plans = ArrayList<FolderScanPlan>(grouped.size)
        for ((folderPath, items) in grouped) {
            val first = items.first()
            val dirMtime = folderLastModByFolder[folderPath]
                ?: items.maxOfOrNull { it.dateModifiedSec * 1000L }
                ?: first.folderLastModifiedMs
            val entriesForSig = items.map { it.fileName to it.fileSignature }
            val folderSig = LocalStorageSignatures.computeFolderSignature(dirMtime, entriesForSig)

            plans.add(
                FolderScanPlan(
                    folderPath = folderPath,
                    displayName = first.folderName,
                    parentPath = first.parentFolderPath,
                    lastModifiedMs = dirMtime,
                    folderSignature = folderSig,
                    items = items.sortedBy { it.fileName.lowercase(Locale.ROOT) },
                    isSafTree = first.isSafTree,
                    folderArtPath = folderArtByFolder[folderPath]
                )
            )
        }

        return plans.sortedBy { it.displayName.lowercase(Locale.ROOT) }
    }

    private suspend fun queryMediaStoreAudio(
        itemsByPath: MutableMap<String, DiscoveredStorageItem>,
        folderLastModByFolder: MutableMap<String, Long>
    ) {
        val projection = mutableListOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.DATA,
            MediaStore.Audio.Media.DISPLAY_NAME,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.SIZE,
            MediaStore.Audio.Media.DATE_MODIFIED,
            MediaStore.Audio.Media.MIME_TYPE
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            projection.add(MediaStore.Audio.Media.RELATIVE_PATH)
        }

        try {
            context.contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                projection.toTypedArray(),
                "${MediaStore.Audio.Media.SIZE} > 0",
                null,
                "${MediaStore.Audio.Media.DATE_MODIFIED} DESC"
            )?.use { cursor ->
                val colId = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val colData = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
                val colName = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
                val colTitle = cursor.getColumnIndex(MediaStore.Audio.Media.TITLE)
                val colArtist = cursor.getColumnIndex(MediaStore.Audio.Media.ARTIST)
                val colAlbum = cursor.getColumnIndex(MediaStore.Audio.Media.ALBUM)
                val colDur = cursor.getColumnIndex(MediaStore.Audio.Media.DURATION)
                val colSize = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
                val colMod = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_MODIFIED)
                val colMime = cursor.getColumnIndex(MediaStore.Audio.Media.MIME_TYPE)
                val colRel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
                } else -1

                while (cursor.moveToNext()) {
                    coroutineContext.ensureActive()
                    val id = cursor.getLong(colId)
                    val fileName = cursor.getString(colName) ?: continue
                    val rawPath = if (colData >= 0) cursor.getString(colData) ?: "" else ""
                    val relPath = if (colRel >= 0) cursor.getString(colRel) ?: "" else ""
                    val resolvedPath = rawPath.ifBlank {
                        "/storage/emulated/0/${relPath.trimStart('/')}$fileName"
                    }
                    val folderFile = File(resolvedPath).parentFile
                    val folderPath = folderFile?.absolutePath ?: relPath.trimEnd('/').ifBlank { "/" }
                    val folderName = folderFile?.name?.ifBlank { "Interno" }
                        ?: folderPath.substringAfterLast('/').ifBlank { "Interno" }
                    val parentFolder = folderFile?.parent ?: "/"

                    val sizeBytes = cursor.getLong(colSize).coerceAtLeast(0L)
                    val dateModSec = cursor.getLong(colMod).coerceAtLeast(0L)
                    val dirMtime = if (folderFile != null && folderFile.exists()) {
                        folderFile.lastModified()
                    } else {
                        dateModSec * 1000L
                    }
                    folderLastModByFolder.putIfAbsent(folderPath, dirMtime)

                    val contentUri = ContentUris.withAppendedId(
                        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                        id
                    ).toString()

                    val mimeType = if (colMime >= 0) cursor.getString(colMime) ?: "audio/*" else "audio/*"
                    val title = if (colTitle >= 0) cursor.getString(colTitle) ?: "" else ""
                    val artist = if (colArtist >= 0) cursor.getString(colArtist) ?: "" else ""
                    val album = if (colAlbum >= 0) cursor.getString(colAlbum) ?: "" else ""
                    val durationMs = if (colDur >= 0) cursor.getLong(colDur).coerceAtLeast(0L) else 0L

                    itemsByPath[resolvedPath] = DiscoveredStorageItem(
                        path = resolvedPath,
                        uriString = contentUri,
                        folderPath = folderPath,
                        folderName = folderName,
                        parentFolderPath = parentFolder,
                        fileName = fileName,
                        sizeBytes = sizeBytes,
                        dateModifiedSec = dateModSec,
                        mimeType = mimeType,
                        isAudio = true,
                        mediaStoreId = id,
                        mediaStoreTitle = title,
                        mediaStoreArtist = if (artist == "<unknown>") "" else artist,
                        mediaStoreAlbum = album,
                        mediaStoreDurationMs = durationMs,
                        folderLastModifiedMs = dirMtime,
                        isSafTree = false
                    )
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "MediaStore audio query warning: ${e.message}")
        }
    }

    private suspend fun queryMediaStoreFiles(
        itemsByPath: MutableMap<String, DiscoveredStorageItem>
    ) {
        val projection = arrayOf(
            MediaStore.Files.FileColumns._ID,
            MediaStore.Files.FileColumns.DATA,
            MediaStore.Files.FileColumns.DISPLAY_NAME,
            MediaStore.Files.FileColumns.SIZE,
            MediaStore.Files.FileColumns.DATE_MODIFIED,
            MediaStore.Files.FileColumns.MIME_TYPE,
            MediaStore.Files.FileColumns.MEDIA_TYPE
        )
        try {
            val selection = "${MediaStore.Files.FileColumns.SIZE} > 0 AND " +
                "${MediaStore.Files.FileColumns.MEDIA_TYPE} != ${MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE} AND " +
                "${MediaStore.Files.FileColumns.MEDIA_TYPE} != ${MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO}"
            context.contentResolver.query(
                MediaStore.Files.getContentUri("external"),
                projection,
                selection,
                null,
                "${MediaStore.Files.FileColumns.DATE_MODIFIED} DESC"
            )?.use { cursor ->
                val colId = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID)
                val colData = cursor.getColumnIndex(MediaStore.Files.FileColumns.DATA)
                val colName = cursor.getColumnIndex(MediaStore.Files.FileColumns.DISPLAY_NAME)
                val colSize = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.SIZE)
                val colMod = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DATE_MODIFIED)
                val colMime = cursor.getColumnIndex(MediaStore.Files.FileColumns.MIME_TYPE)

                var cap = 0
                while (cursor.moveToNext() && cap < 4000) {
                    coroutineContext.ensureActive()
                    val path = if (colData >= 0) cursor.getString(colData) ?: "" else ""
                    if (path.isBlank() || itemsByPath.containsKey(path)) continue
                    if (path.contains("/Android/data", ignoreCase = true) ||
                        path.contains("/Android/obb", ignoreCase = true) ||
                        path.contains("/.")
                    ) continue

                    val fileName = (if (colName >= 0) cursor.getString(colName) else null)
                        ?: path.substringAfterLast('/')
                    if (fileName.startsWith(".")) continue

                    val mimeType = (if (colMime >= 0) cursor.getString(colMime) else null)
                        ?: "application/octet-stream"
                    val isAudio = LocalStorageSignatures.isAudioExtension(fileName, mimeType)
                    val id = cursor.getLong(colId)
                    val contentUri = ContentUris.withAppendedId(
                        MediaStore.Files.getContentUri("external"),
                        id
                    ).toString()
                    val f = File(path)
                    val folderPath = f.parent ?: "/"
                    val folderName = f.parentFile?.name?.ifBlank { "Interno" } ?: "Interno"
                    val parentFolder = f.parentFile?.parent ?: "/"

                    itemsByPath[path] = DiscoveredStorageItem(
                        path = path,
                        uriString = contentUri,
                        folderPath = folderPath,
                        folderName = folderName,
                        parentFolderPath = parentFolder,
                        fileName = fileName,
                        sizeBytes = cursor.getLong(colSize).coerceAtLeast(0L),
                        dateModifiedSec = cursor.getLong(colMod).coerceAtLeast(0L),
                        mimeType = mimeType,
                        isAudio = isAudio,
                        mediaStoreId = id,
                        folderLastModifiedMs = f.parentFile?.lastModified() ?: 0L,
                        isSafTree = false
                    )
                    cap++
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "MediaStore files query warning: ${e.message}")
        }
    }

    private suspend fun walkDirectStorageDirectory(
        dir: File,
        itemsByPath: MutableMap<String, DiscoveredStorageItem>,
        folderArtByFolder: MutableMap<String, String>,
        folderLastModByFolder: MutableMap<String, Long>,
        depth: Int
    ) {
        if (depth > 8) return
        coroutineContext.ensureActive()

        val dirPath = dir.absolutePath
        folderLastModByFolder[dirPath] = dir.lastModified()
        val children = try {
            dir.listFiles()
        } catch (_: SecurityException) {
            null
        } ?: return

        val subdirs = ArrayList<File>()
        for (child in children) {
            coroutineContext.ensureActive()
            val name = child.name
            if (child.isDirectory) {
                if (!LocalStorageSignatures.isIgnoredDirectory(name)) {
                    subdirs.add(child)
                }
            } else if (child.isFile && child.length() > 0L) {
                if (LocalStorageSignatures.isFolderArtFile(name)) {
                    folderArtByFolder.putIfAbsent(dirPath, child.absolutePath)
                    continue
                }
                if (name.startsWith(".")) continue
                val filePath = child.absolutePath
                val isAudio = LocalStorageSignatures.isAudioExtension(name)
                if (!itemsByPath.containsKey(filePath)) {
                    val modSec = child.lastModified() / 1000L
                    itemsByPath[filePath] = DiscoveredStorageItem(
                        path = filePath,
                        uriString = Uri.fromFile(child).toString(),
                        folderPath = dirPath,
                        folderName = dir.name.ifBlank { "Almacenamiento" },
                        parentFolderPath = dir.parent ?: "/",
                        fileName = name,
                        sizeBytes = child.length(),
                        dateModifiedSec = modSec,
                        mimeType = guessMimeType(name, isAudio),
                        isAudio = isAudio,
                        folderLastModifiedMs = dir.lastModified(),
                        isSafTree = false
                    )
                } else {
                    // Enrich direct modification date for fast folder signature accuracy
                    val existing = itemsByPath[filePath]!!
                    itemsByPath[filePath] = existing.copy(
                        sizeBytes = child.length(),
                        dateModifiedSec = child.lastModified() / 1000L,
                        folderLastModifiedMs = dir.lastModified()
                    )
                }
            }
        }

        for (sub in subdirs) {
            walkDirectStorageDirectory(
                dir = sub,
                itemsByPath = itemsByPath,
                folderArtByFolder = folderArtByFolder,
                folderLastModByFolder = folderLastModByFolder,
                depth = depth + 1
            )
        }
    }

    private suspend fun walkSafTree(
        treeUri: Uri,
        itemsByPath: MutableMap<String, DiscoveredStorageItem>,
        folderArtByFolder: MutableMap<String, String>,
        folderLastModByFolder: MutableMap<String, Long>
    ) {
        val rootDocId = try {
            DocumentsContract.getTreeDocumentId(treeUri)
        } catch (_: Exception) {
            return
        }

        suspend fun recurse(docId: String, folderLabel: String, parentLabel: String, depth: Int) {
            if (depth > 8) return
            coroutineContext.ensureActive()
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, docId)
            val projection = arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
                DocumentsContract.Document.COLUMN_LAST_MODIFIED,
                DocumentsContract.Document.COLUMN_SIZE
            )
            val folderKey = "saf://$docId"
            var maxMod = 0L

            try {
                context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                    val colId = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                    val colName = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                    val colMime = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE)
                    val colMod = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)
                    val colSize = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)

                    val childDirs = ArrayList<Pair<String, String>>()
                    while (cursor.moveToNext()) {
                        coroutineContext.ensureActive()
                        val childId = cursor.getString(colId) ?: continue
                        val name = cursor.getString(colName) ?: continue
                        val mime = cursor.getString(colMime) ?: "application/octet-stream"
                        val modMs = if (colMod >= 0) cursor.getLong(colMod) else 0L
                        val size = if (colSize >= 0) cursor.getLong(colSize) else 0L
                        if (modMs > maxMod) maxMod = modMs

                        if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                            if (!LocalStorageSignatures.isIgnoredDirectory(name)) {
                                childDirs.add(childId to name)
                            }
                        } else if (!name.startsWith(".")) {
                            val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, childId).toString()
                            if (LocalStorageSignatures.isFolderArtFile(name)) {
                                folderArtByFolder.putIfAbsent(folderKey, docUri)
                                continue
                            }
                            val isAudio = LocalStorageSignatures.isAudioExtension(name, mime)
                            val itemKey = "$folderKey/$name"
                            itemsByPath[itemKey] = DiscoveredStorageItem(
                                path = itemKey,
                                uriString = docUri,
                                folderPath = folderKey,
                                folderName = folderLabel,
                                parentFolderPath = parentLabel,
                                fileName = name,
                                sizeBytes = size,
                                dateModifiedSec = modMs / 1000L,
                                mimeType = mime,
                                isAudio = isAudio,
                                folderLastModifiedMs = maxMod,
                                isSafTree = true
                            )
                        }
                    }
                    folderLastModByFolder[folderKey] = maxMod
                    for ((cid, cname) in childDirs) {
                        recurse(cid, cname, folderKey, depth + 1)
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "SAF tree walk failed on $docId: ${e.message}")
            }
        }

        val rootLabel = rootDocId.substringAfter(':').substringAfterLast('/').ifBlank { "Carpeta SAF" }
        recurse(rootDocId, rootLabel, "/", 0)
    }

    private fun extractTrackMetadataAndCover(
        item: DiscoveredStorageItem,
        folderArtPath: String?
    ): LocalTrackEntity {
        var title = item.mediaStoreTitle.ifBlank { LocalStorageSignatures.cleanTitleFromFileName(item.fileName) }
        var artist = item.mediaStoreArtist
        var album = item.mediaStoreAlbum
        var genre = ""
        var durationMs = item.mediaStoreDurationMs
        var coverPath: String? = null

        if (item.isAudio) {
            val retriever = MediaMetadataRetriever()
            try {
                val uri = Uri.parse(item.uriString)
                when {
                    item.uriString.startsWith("content://") -> retriever.setDataSource(context, uri)
                    File(item.path).exists() -> retriever.setDataSource(item.path)
                    else -> retriever.setDataSource(context, uri)
                }

                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                    ?.trim()?.takeIf { it.isNotBlank() }?.let { title = it }
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                    ?.trim()?.takeIf { it.isNotBlank() }?.let { artist = it }
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
                    ?.trim()?.takeIf { it.isNotBlank() }?.let { album = it }
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_GENRE)
                    ?.trim()?.takeIf { it.isNotBlank() }?.let { genre = it }
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull()?.takeIf { it > 0L }?.let { durationMs = it }

                val embedded = retriever.embeddedPicture
                if (embedded != null && embedded.isNotEmpty() && embedded.size <= MAX_EMBEDDED_COVER_BYTES) {
                    coverPath = saveCoverBytesToDisk(
                        cacheKey = LocalStorageSignatures.hashKey(item.path),
                        bytes = embedded
                    )
                }
            } catch (e: Exception) {
                Log.d(TAG, "Metadata retriever skipped for ${item.fileName}: ${e.message}")
            } finally {
                runCatching { retriever.release() }
            }

            // Fallback to MediaStore thumbnail on API 29+ if no embedded picture was found
            if (coverPath == null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && item.uriString.startsWith("content://")) {
                try {
                    val bmp = context.contentResolver.loadThumbnail(
                        Uri.parse(item.uriString),
                        Size(COVER_MAX_PX, COVER_MAX_PX),
                        null
                    )
                    coverPath = saveBitmapToDisk(
                        cacheKey = LocalStorageSignatures.hashKey(item.path),
                        bitmap = bmp
                    )
                    bmp.recycle()
                } catch (_: Exception) {
                    // No system thumbnail available
                }
            }

            // Fallback to folder cover art image (cover.jpg / folder.jpg)
            if (coverPath == null && !folderArtPath.isNullOrBlank()) {
                coverPath = cacheFolderArtIfNeeded(item.folderPath, folderArtPath)
            }
        }

        return LocalTrackEntity(
            path = item.path,
            uriString = item.uriString,
            folderPath = item.folderPath,
            folderName = item.folderName,
            fileName = item.fileName,
            title = title,
            artist = artist,
            album = album,
            genre = genre,
            durationMs = durationMs,
            sizeBytes = item.sizeBytes,
            mimeType = item.mimeType,
            isAudio = item.isAudio,
            dateModifiedSec = item.dateModifiedSec,
            fileSignature = item.fileSignature,
            coverPath = coverPath,
            mediaStoreId = item.mediaStoreId,
            indexedAt = System.currentTimeMillis()
        )
    }

    private fun cacheFolderArtIfNeeded(folderPath: String, artSource: String): String? {
        val folderKey = "folder_${LocalStorageSignatures.hashKey(folderPath)}"
        val target = File(coverCacheDir, "$folderKey.jpg")
        if (target.exists() && target.length() > 0L) {
            return target.absolutePath
        }
        return try {
            fun openStream() = if (artSource.startsWith("content://")) {
                context.contentResolver.openInputStream(Uri.parse(artSource))
            } else {
                val f = File(artSource)
                if (f.exists() && f.canRead()) f.inputStream() else null
            }

            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            openStream()?.use { BitmapFactory.decodeStream(it, null, bounds) } ?: return null
            val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
            if (maxDim <= 0) return null
            var sampleSize = 1
            while (maxDim / sampleSize > COVER_MAX_PX * 2) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            val bmp = openStream()?.use { BitmapFactory.decodeStream(it, null, decodeOpts) } ?: return null
            val savedPath = saveBitmapToDisk(folderKey, bmp)
            bmp.recycle()
            savedPath
        } catch (_: Exception) {
            null
        }
    }

    private fun saveCoverBytesToDisk(cacheKey: String, bytes: ByteArray): String? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
            var sampleSize = 1
            while (maxDim / sampleSize > COVER_MAX_PX * 2) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts) ?: return null
            val savedPath = saveBitmapToDisk(cacheKey, bmp)
            bmp.recycle()
            savedPath
        } catch (_: Exception) {
            null
        }
    }

    private fun saveBitmapToDisk(cacheKey: String, bitmap: Bitmap): String? {
        return try {
            val outFile = File(coverCacheDir, "$cacheKey.jpg")
            val scale = minOf(
                1f,
                COVER_MAX_PX.toFloat() / maxOf(1, maxOf(bitmap.width, bitmap.height)).toFloat()
            )
            val finalBitmap = if (scale < 0.99f) {
                Bitmap.createScaledBitmap(
                    bitmap,
                    (bitmap.width * scale).toInt().coerceAtLeast(1),
                    (bitmap.height * scale).toInt().coerceAtLeast(1),
                    true
                )
            } else {
                bitmap
            }
            FileOutputStream(outFile).use { fos ->
                finalBitmap.compress(Bitmap.CompressFormat.JPEG, 82, fos)
            }
            if (finalBitmap !== bitmap) {
                finalBitmap.recycle()
            }
            outFile.absolutePath
        } catch (_: Exception) {
            null
        }
    }

    private suspend fun cleanupOrphanedCovers() {
        try {
            val activeCoverPaths = dao.getAllTrackSignaturesOnce()
                .mapNotNull { it.coverPath }
                .toHashSet()
            coverCacheDir.listFiles()?.forEach { file ->
                if (file.absolutePath !in activeCoverPaths) {
                    runCatching { file.delete() }
                }
            }
        } catch (_: Exception) {}
    }

    private fun guessMimeType(fileName: String, isAudio: Boolean): String {
        val ext = fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
        return when (ext) {
            "mp3" -> "audio/mpeg"
            "m4a", "aac" -> "audio/mp4"
            "flac" -> "audio/flac"
            "ogg", "opus" -> "audio/ogg"
            "wav" -> "audio/wav"
            "pdf" -> "application/pdf"
            "txt", "md", "org" -> "text/plain"
            "epub" -> "application/epub+zip"
            "json" -> "application/json"
            else -> if (isAudio) "audio/*" else "application/octet-stream"
        }
    }
}
