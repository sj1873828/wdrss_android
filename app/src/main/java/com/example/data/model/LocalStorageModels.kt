package com.example.data.model

import androidx.compose.runtime.Immutable

@Immutable
data class LocalTrack(
    val path: String,
    val uriString: String,
    val folderPath: String,
    val folderName: String,
    val fileName: String,
    val title: String,
    val artist: String,
    val album: String,
    val genre: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val mimeType: String,
    val isAudio: Boolean,
    val dateModifiedSec: Long,
    val fileSignature: String,
    val coverPath: String? = null,
    val mediaStoreId: Long = 0L,
    val indexedAt: Long = 0L
)

@Immutable
data class LocalFolder(
    val folderPath: String,
    val displayName: String,
    val parentPath: String,
    val lastModifiedMs: Long,
    val folderSignature: String,
    val itemCount: Int,
    val isSafTree: Boolean = false,
    val lastSyncedAt: Long = 0L
)

@Immutable
data class LocalStorageSyncState(
    val isSyncing: Boolean = false,
    val isIncremental: Boolean = true,
    val progress: Float = 0f,
    val processedCount: Int = 0,
    val totalCount: Int = 0,
    val skippedFoldersCount: Int = 0,
    val skippedTracksCount: Int = 0,
    val updatedTracksCount: Int = 0,
    val deletedTracksCount: Int = 0,
    val currentFolder: String = "",
    val phaseMessage: String = "",
    val lastCompletedAt: Long = 0L,
    val errorMessage: String? = null
)

enum class LocalStorageTab {
    TRACKS,
    FOLDERS
}

enum class LocalMediaFilter {
    ALL,
    AUDIO_ONLY,
    DOCUMENTS_OTHER
}
