package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface LocalStorageDao {

    @Query("""
        SELECT * FROM local_tracks
        WHERE (:folderPath IS NULL OR folderPath = :folderPath)
          AND (
              :mediaMode = 0
              OR (:mediaMode = 1 AND isAudio = 1)
              OR (:mediaMode = 2 AND isAudio = 0)
          )
          AND (
              :query = ''
              OR title LIKE '%' || :query || '%' COLLATE NOCASE
              OR artist LIKE '%' || :query || '%' COLLATE NOCASE
              OR album LIKE '%' || :query || '%' COLLATE NOCASE
              OR fileName LIKE '%' || :query || '%' COLLATE NOCASE
              OR path LIKE '%' || :query || '%' COLLATE NOCASE
              OR folderName LIKE '%' || :query || '%' COLLATE NOCASE
          )
        ORDER BY isAudio DESC, folderName COLLATE NOCASE ASC, title COLLATE NOCASE ASC
    """)
    fun observeTracksFiltered(
        query: String,
        folderPath: String?,
        mediaMode: Int
    ): Flow<List<LocalTrackEntity>>

    @Query("""
        SELECT * FROM local_folders
        WHERE (:query = '' OR displayName LIKE '%' || :query || '%' COLLATE NOCASE OR folderPath LIKE '%' || :query || '%' COLLATE NOCASE)
        ORDER BY displayName COLLATE NOCASE ASC
    """)
    fun observeFoldersFiltered(query: String): Flow<List<LocalFolderEntity>>

    @Query("SELECT COUNT(*) FROM local_tracks")
    fun observeTrackCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM local_tracks WHERE isAudio = 1")
    fun observeAudioCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM local_folders")
    fun observeFolderCount(): Flow<Int>

    @Query("SELECT * FROM local_folders")
    suspend fun getAllFoldersOnce(): List<LocalFolderEntity>

    @Query("SELECT path, folderPath, fileSignature, dateModifiedSec, coverPath FROM local_tracks")
    suspend fun getAllTrackSignaturesOnce(): List<TrackSignatureRow>

    @Query("SELECT * FROM local_tracks WHERE folderPath = :folderPath")
    suspend fun getTracksInFolderOnce(folderPath: String): List<LocalTrackEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTracks(tracks: List<LocalTrackEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFolders(folders: List<LocalFolderEntity>)

    @Query("DELETE FROM local_tracks WHERE path IN (:paths)")
    suspend fun deleteTracksByPaths(paths: List<String>)

    @Query("DELETE FROM local_folders WHERE folderPath IN (:folderPaths)")
    suspend fun deleteFoldersByPaths(folderPaths: List<String>)

    @Transaction
    suspend fun applyBatch(
        tracks: List<LocalTrackEntity>,
        folders: List<LocalFolderEntity>
    ) {
        if (folders.isNotEmpty()) upsertFolders(folders)
        if (tracks.isNotEmpty()) upsertTracks(tracks)
    }

    @Query("DELETE FROM local_tracks")
    suspend fun clearAllTracks()

    @Query("DELETE FROM local_folders")
    suspend fun clearAllFolders()
}
