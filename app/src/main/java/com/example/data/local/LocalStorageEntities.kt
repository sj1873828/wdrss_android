package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.model.LocalFolder
import com.example.data.model.LocalTrack

@Entity(
    tableName = "local_tracks",
    indices = [
        Index(value = ["folderPath"]),
        Index(value = ["title"]),
        Index(value = ["artist"]),
        Index(value = ["album"]),
        Index(value = ["fileName"]),
        Index(value = ["isAudio", "dateModifiedSec"]),
        Index(value = ["fileSignature"])
    ]
)
data class LocalTrackEntity(
    @PrimaryKey val path: String,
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
    val indexedAt: Long = System.currentTimeMillis()
) {
    fun toDomain(): LocalTrack = LocalTrack(
        path = path,
        uriString = uriString,
        folderPath = folderPath,
        folderName = folderName,
        fileName = fileName,
        title = title,
        artist = artist,
        album = album,
        genre = genre,
        durationMs = durationMs,
        sizeBytes = sizeBytes,
        mimeType = mimeType,
        isAudio = isAudio,
        dateModifiedSec = dateModifiedSec,
        fileSignature = fileSignature,
        coverPath = coverPath,
        mediaStoreId = mediaStoreId,
        indexedAt = indexedAt
    )

    companion object {
        fun fromDomain(track: LocalTrack): LocalTrackEntity = LocalTrackEntity(
            path = track.path,
            uriString = track.uriString,
            folderPath = track.folderPath,
            folderName = track.folderName,
            fileName = track.fileName,
            title = track.title,
            artist = track.artist,
            album = track.album,
            genre = track.genre,
            durationMs = track.durationMs,
            sizeBytes = track.sizeBytes,
            mimeType = track.mimeType,
            isAudio = track.isAudio,
            dateModifiedSec = track.dateModifiedSec,
            fileSignature = track.fileSignature,
            coverPath = track.coverPath,
            mediaStoreId = track.mediaStoreId,
            indexedAt = track.indexedAt
        )
    }
}

@Entity(
    tableName = "local_folders",
    indices = [
        Index(value = ["parentPath"]),
        Index(value = ["displayName"]),
        Index(value = ["folderSignature"])
    ]
)
data class LocalFolderEntity(
    @PrimaryKey val folderPath: String,
    val displayName: String,
    val parentPath: String,
    val lastModifiedMs: Long,
    val folderSignature: String,
    val itemCount: Int,
    val isSafTree: Boolean = false,
    val lastSyncedAt: Long = System.currentTimeMillis()
) {
    fun toDomain(): LocalFolder = LocalFolder(
        folderPath = folderPath,
        displayName = displayName,
        parentPath = parentPath,
        lastModifiedMs = lastModifiedMs,
        folderSignature = folderSignature,
        itemCount = itemCount,
        isSafTree = isSafTree,
        lastSyncedAt = lastSyncedAt
    )
}

data class TrackSignatureRow(
    val path: String,
    val folderPath: String,
    val fileSignature: String,
    val dateModifiedSec: Long,
    val coverPath: String?
)
