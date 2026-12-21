package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        ArticleEntity::class,
        GroupEntity::class,
        FilterEntity::class,
        LocalTrackEntity::class,
        LocalFolderEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun articleDao(): ArticleDao
    abstract fun localStorageDao(): LocalStorageDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE articles ADD COLUMN translatedTitle TEXT")
                db.execSQL("ALTER TABLE articles ADD COLUMN translatedDescription TEXT")
                db.execSQL("ALTER TABLE articles ADD COLUMN translatedContent TEXT")
                db.execSQL("ALTER TABLE articles ADD COLUMN translatedLang TEXT")
                db.execSQL("ALTER TABLE feed_groups ADD COLUMN syncFileName TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE articles ADD COLUMN isArchived INTEGER NOT NULL DEFAULT 0")
                db.execSQL("DROP INDEX IF EXISTS index_articles_groupName")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_articles_groupName_isArchived ON articles (groupName, isArchived)")
                db.execSQL("ALTER TABLE feed_groups ADD COLUMN remoteBaseName TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS local_tracks (
                        path TEXT NOT NULL PRIMARY KEY,
                        uriString TEXT NOT NULL,
                        folderPath TEXT NOT NULL,
                        folderName TEXT NOT NULL,
                        fileName TEXT NOT NULL,
                        title TEXT NOT NULL,
                        artist TEXT NOT NULL,
                        album TEXT NOT NULL,
                        genre TEXT NOT NULL,
                        durationMs INTEGER NOT NULL,
                        sizeBytes INTEGER NOT NULL,
                        mimeType TEXT NOT NULL,
                        isAudio INTEGER NOT NULL,
                        dateModifiedSec INTEGER NOT NULL,
                        fileSignature TEXT NOT NULL,
                        coverPath TEXT,
                        mediaStoreId INTEGER NOT NULL DEFAULT 0,
                        indexedAt INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_local_tracks_folderPath ON local_tracks (folderPath)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_local_tracks_title ON local_tracks (title)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_local_tracks_artist ON local_tracks (artist)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_local_tracks_album ON local_tracks (album)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_local_tracks_fileName ON local_tracks (fileName)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_local_tracks_isAudio_dateModifiedSec ON local_tracks (isAudio, dateModifiedSec)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_local_tracks_fileSignature ON local_tracks (fileSignature)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS local_folders (
                        folderPath TEXT NOT NULL PRIMARY KEY,
                        displayName TEXT NOT NULL,
                        parentPath TEXT NOT NULL,
                        lastModifiedMs INTEGER NOT NULL,
                        folderSignature TEXT NOT NULL,
                        itemCount INTEGER NOT NULL,
                        isSafTree INTEGER NOT NULL DEFAULT 0,
                        lastSyncedAt INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_local_folders_parentPath ON local_folders (parentPath)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_local_folders_displayName ON local_folders (displayName)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_local_folders_folderSignature ON local_folders (folderSignature)")
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "wdrss_database.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
