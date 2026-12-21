package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.ui.viewmodel.MainViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class StartupCrashDiagnosticTest {

    @Test(timeout = 20000)
    fun `MainActivity launches and renders without throwing`() {
        val controller = Robolectric.buildActivity(MainActivity::class.java)
            .create()
            .start()
            .resume()
            .visible()
        assertNotNull(controller.get())
        controller.pause().stop().destroy()
    }

    @Test
    fun `diagnostic - MainViewModel local storage flows initialize cleanly`() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<WdApplication>()
        val vm = MainViewModel(app)
        assertNotNull(vm.hasLocalStoragePermission)
        assertNotNull(vm.localStorageSyncState)
        assertNotNull(vm.localTracks)
        assertNotNull(vm.localFolders)
        val count = vm.localTrackCount.first()
        assertTrue(count >= 0)
    }

    @Test
    fun `diagnostic - AppDatabase migrates cleanly from v3 to v4`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "diag_mig_v3_v4.db"
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()
        if (dbFile.exists()) dbFile.delete()

        val raw = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        try {
            createV3Schema(raw)
            raw.version = 3
        } finally {
            raw.close()
        }

        val migrated = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(AppDatabase.MIGRATION_1_2, AppDatabase.MIGRATION_2_3, AppDatabase.MIGRATION_3_4)
            .allowMainThreadQueries()
            .build()
        try {
            val articles = migrated.articleDao().getAllArticlesOnce()
            val tracks = migrated.localStorageDao().getAllFoldersOnce()
            assertTrue(articles.isEmpty())
            assertTrue(tracks.isEmpty())
        } finally {
            migrated.close()
            dbFile.delete()
        }
    }

    @Test
    fun `diagnostic - AppDatabase migrates cleanly from v2 to v4`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "diag_mig_v2_v4.db"
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()
        if (dbFile.exists()) dbFile.delete()

        val raw = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        try {
            createV2Schema(raw)
            raw.version = 2
        } finally {
            raw.close()
        }

        val migrated = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(AppDatabase.MIGRATION_1_2, AppDatabase.MIGRATION_2_3, AppDatabase.MIGRATION_3_4)
            .allowMainThreadQueries()
            .build()
        try {
            val articles = migrated.articleDao().getAllArticlesOnce()
            val folders = migrated.localStorageDao().getAllFoldersOnce()
            assertTrue(articles.isEmpty())
            assertTrue(folders.isEmpty())
        } finally {
            migrated.close()
            dbFile.delete()
        }
    }

    @Test
    fun `diagnostic - AppDatabase migrates cleanly from v1 to v4`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "diag_mig_v1_v4.db"
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()
        if (dbFile.exists()) dbFile.delete()

        val raw = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        try {
            createV1Schema(raw)
            raw.version = 1
        } finally {
            raw.close()
        }

        val migrated = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(AppDatabase.MIGRATION_1_2, AppDatabase.MIGRATION_2_3, AppDatabase.MIGRATION_3_4)
            .allowMainThreadQueries()
            .build()
        try {
            val articles = migrated.articleDao().getAllArticlesOnce()
            val folders = migrated.localStorageDao().getAllFoldersOnce()
            assertTrue(articles.isEmpty())
            assertTrue(folders.isEmpty())
        } finally {
            migrated.close()
            dbFile.delete()
        }
    }

    private fun createV1Schema(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS articles (
                hash TEXT NOT NULL PRIMARY KEY,
                groupName TEXT NOT NULL,
                title TEXT NOT NULL,
                description TEXT NOT NULL,
                link TEXT NOT NULL,
                pubDate TEXT NOT NULL,
                timestamp INTEGER NOT NULL,
                image TEXT NOT NULL,
                sourceTitle TEXT NOT NULL,
                sourceImage TEXT NOT NULL,
                isRead INTEGER NOT NULL,
                isFavorite INTEGER NOT NULL,
                isSaved INTEGER NOT NULL,
                offlineContent TEXT,
                aiSummary TEXT,
                relevanceScore INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS index_articles_groupName ON articles (groupName)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_articles_isRead ON articles (isRead)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_articles_isFavorite ON articles (isFavorite)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_articles_isSaved ON articles (isSaved)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_articles_timestamp ON articles (timestamp)")
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS feed_groups (
                id TEXT NOT NULL PRIMARY KEY,
                name TEXT NOT NULL,
                isPrivate INTEGER NOT NULL,
                isEnabled INTEGER NOT NULL,
                lastSync INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE TABLE IF NOT EXISTS search_filters (keyword TEXT NOT NULL PRIMARY KEY)")
    }

    private fun createV2Schema(db: SQLiteDatabase) {
        createV1Schema(db)
        db.execSQL("ALTER TABLE articles ADD COLUMN translatedTitle TEXT")
        db.execSQL("ALTER TABLE articles ADD COLUMN translatedDescription TEXT")
        db.execSQL("ALTER TABLE articles ADD COLUMN translatedContent TEXT")
        db.execSQL("ALTER TABLE articles ADD COLUMN translatedLang TEXT")
        db.execSQL("ALTER TABLE feed_groups ADD COLUMN syncFileName TEXT NOT NULL DEFAULT ''")
    }

    private fun createV3Schema(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS articles (
                hash TEXT NOT NULL PRIMARY KEY,
                groupName TEXT NOT NULL,
                title TEXT NOT NULL,
                description TEXT NOT NULL,
                link TEXT NOT NULL,
                pubDate TEXT NOT NULL,
                timestamp INTEGER NOT NULL,
                image TEXT NOT NULL,
                sourceTitle TEXT NOT NULL,
                sourceImage TEXT NOT NULL,
                isRead INTEGER NOT NULL,
                isFavorite INTEGER NOT NULL,
                isSaved INTEGER NOT NULL,
                offlineContent TEXT,
                aiSummary TEXT,
                relevanceScore INTEGER NOT NULL,
                translatedTitle TEXT,
                translatedDescription TEXT,
                translatedContent TEXT,
                translatedLang TEXT,
                isArchived INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS index_articles_groupName_isArchived ON articles (groupName, isArchived)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_articles_isRead ON articles (isRead)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_articles_isFavorite ON articles (isFavorite)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_articles_isSaved ON articles (isSaved)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_articles_timestamp ON articles (timestamp)")
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS feed_groups (
                id TEXT NOT NULL PRIMARY KEY,
                name TEXT NOT NULL,
                isPrivate INTEGER NOT NULL,
                isEnabled INTEGER NOT NULL,
                lastSync INTEGER NOT NULL,
                syncFileName TEXT NOT NULL DEFAULT '',
                remoteBaseName TEXT NOT NULL DEFAULT ''
            )
            """.trimIndent()
        )
        db.execSQL("CREATE TABLE IF NOT EXISTS search_filters (keyword TEXT NOT NULL PRIMARY KEY)")
    }
}
