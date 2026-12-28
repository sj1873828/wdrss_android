package com.example

import com.example.data.model.Article
import com.example.data.remote.WebDavService
import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LogicUnitTest {

  @Test
  fun `test text cleaning utility logic`() {
    val rawText = "Hello **world** ### title"
    val cleaned = rawText.replace("**", "").replace("###", "").trim()
    assertEquals("Hello world  title", cleaned)
  }

  @Test
  fun `test article url validation`() {
    val sampleUrl = "https://example.com/feed.xml"
    assertTrue(sampleUrl.startsWith("https://"))
  }

  @Test
  fun `parseGroupJson and serializeGroupJson round trip preserves fields and deduplicates`() {
    val service = WebDavService()
    val a1 = Article(
      hash = "h1",
      groupName = "tech",
      title = "First Article",
      description = "Summary 1",
      link = "https://example.com/1",
      pubDate = "Wed, 16 Dec 2026 10:00:00 +0000",
      timestamp = 2000L,
      image = "https://example.com/1.jpg",
      sourceTitle = "Source 1",
      sourceImage = "https://example.com/icon1.png"
    )
    val duplicateOlder = a1.copy(title = "Duplicate Older", timestamp = 1000L)
    val a2 = Article(
      hash = "h2",
      groupName = "tech",
      title = "Second Article",
      description = "Summary 2",
      link = "https://example.com/2",
      pubDate = "Wed, 16 Dec 2026 11:00:00 +0000",
      timestamp = 3000L,
      image = "",
      sourceTitle = "",
      sourceImage = ""
    )

    val json = service.serializeGroupJson(listOf(a1, duplicateOlder, a2), maxEntries = 10)
    assertTrue(json.contains("\"actualizado\""))
    assertTrue(json.contains("\"articulos\""))

    val parsed = service.parseGroupJson(json, "tech.json", isArchived = true)
    assertEquals(2, parsed.size)
    assertEquals("Second Article", parsed[0].title)
    assertEquals("First Article", parsed[1].title)
    assertTrue(parsed.all { it.isArchived })
    assertEquals("tech", parsed[0].groupName)
    assertEquals("example.com", parsed[0].sourceTitle)
  }

  @Test
  fun `incremental diff skips intact folders and unchanged tracks inside modified folders`() = kotlinx.coroutines.runBlocking {
    val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
    val db = androidx.room.Room.inMemoryDatabaseBuilder(context, com.example.data.local.AppDatabase::class.java)
      .allowMainThreadQueries()
      .build()
    try {
      val repo = com.example.data.local.LocalStorageRepository(context, db.localStorageDao())

      val item1 = com.example.data.local.DiscoveredStorageItem(
        path = "/storage/emulated/0/Music/Rock/track1.mp3",
        uriString = "content://media/external/audio/media/1",
        folderPath = "/storage/emulated/0/Music/Rock",
        folderName = "Rock",
        parentFolderPath = "/storage/emulated/0/Music",
        fileName = "track1.mp3",
        sizeBytes = 4096L,
        dateModifiedSec = 100L,
        mimeType = "audio/mpeg",
        isAudio = true
      )
      val item2 = com.example.data.local.DiscoveredStorageItem(
        path = "/storage/emulated/0/Music/Jazz/track2.flac",
        uriString = "content://media/external/audio/media/2",
        folderPath = "/storage/emulated/0/Music/Jazz",
        folderName = "Jazz",
        parentFolderPath = "/storage/emulated/0/Music",
        fileName = "track2.flac",
        sizeBytes = 8192L,
        dateModifiedSec = 200L,
        mimeType = "audio/flac",
        isAudio = true
      )
      val item3New = com.example.data.local.DiscoveredStorageItem(
        path = "/storage/emulated/0/Music/Jazz/track3.mp3",
        uriString = "content://media/external/audio/media/3",
        folderPath = "/storage/emulated/0/Music/Jazz",
        folderName = "Jazz",
        parentFolderPath = "/storage/emulated/0/Music",
        fileName = "track3.mp3",
        sizeBytes = 3000L,
        dateModifiedSec = 300L,
        mimeType = "audio/mpeg",
        isAudio = true
      )

      val rockSig = com.example.data.local.LocalStorageSignatures.computeFolderSignature(
        1000L,
        listOf(item1.fileName to item1.fileSignature)
      )
      val jazzUpdatedSig = com.example.data.local.LocalStorageSignatures.computeFolderSignature(
        2500L,
        listOf(item2.fileName to item2.fileSignature, item3New.fileName to item3New.fileSignature)
      )

      val existingFolders = mapOf(
        item1.folderPath to com.example.data.local.LocalFolderEntity(
          folderPath = item1.folderPath,
          displayName = "Rock",
          parentPath = item1.parentFolderPath,
          lastModifiedMs = 1000L,
          folderSignature = rockSig,
          itemCount = 1
        ),
        item2.folderPath to com.example.data.local.LocalFolderEntity(
          folderPath = item2.folderPath,
          displayName = "Jazz",
          parentPath = item2.parentFolderPath,
          lastModifiedMs = 2000L,
          folderSignature = "old_jazz_sig",
          itemCount = 1
        ),
        "/storage/emulated/0/Music/Deleted" to com.example.data.local.LocalFolderEntity(
          folderPath = "/storage/emulated/0/Music/Deleted",
          displayName = "Deleted",
          parentPath = "/storage/emulated/0/Music",
          lastModifiedMs = 500L,
          folderSignature = "dead_sig",
          itemCount = 1
        )
      )

      val existingTracks = mapOf(
        item1.path to com.example.data.local.TrackSignatureRow(item1.path, item1.folderPath, item1.fileSignature, item1.dateModifiedSec, null),
        item2.path to com.example.data.local.TrackSignatureRow(item2.path, item2.folderPath, item2.fileSignature, item2.dateModifiedSec, null),
        "/storage/emulated/0/Music/Deleted/old.mp3" to com.example.data.local.TrackSignatureRow(
          "/storage/emulated/0/Music/Deleted/old.mp3",
          "/storage/emulated/0/Music/Deleted",
          "old_sig",
          50L,
          null
        )
      )

      val planRock = com.example.data.local.FolderScanPlan(
        folderPath = item1.folderPath,
        displayName = "Rock",
        parentPath = item1.parentFolderPath,
        lastModifiedMs = 1000L,
        folderSignature = rockSig,
        items = listOf(item1),
        isSafTree = false
      )
      val planJazz = com.example.data.local.FolderScanPlan(
        folderPath = item2.folderPath,
        displayName = "Jazz",
        parentPath = item2.parentFolderPath,
        lastModifiedMs = 2500L,
        folderSignature = jazzUpdatedSig,
        items = listOf(item2, item3New),
        isSafTree = false
      )

      val diff = repo.planIncrementalDiff(
        discoveredFolders = listOf(planRock, planJazz),
        existingFolders = existingFolders,
        existingTracks = existingTracks,
        forceFullResync = false
      )

      assertEquals(listOf(planRock), diff.skippedFolders)
      assertEquals(listOf(planJazz), diff.changedFolders)
      assertTrue(item1.path in diff.unchangedTrackPaths)
      assertTrue(item2.path in diff.unchangedTrackPaths)
      assertTrue(item3New.path !in diff.unchangedTrackPaths)
      assertEquals(listOf("/storage/emulated/0/Music/Deleted/old.mp3"), diff.deletedTrackPaths)
      assertEquals(listOf("/storage/emulated/0/Music/Deleted"), diff.deletedFolderPaths)
    } finally {
      db.close()
    }
  }

  @Test
  fun `sqlite index persists paths metadata covers and filters search immediately`() = kotlinx.coroutines.runBlocking {
    val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
    val db = androidx.room.Room.inMemoryDatabaseBuilder(context, com.example.data.local.AppDatabase::class.java)
      .allowMainThreadQueries()
      .build()
    try {
      val dao = db.localStorageDao()
      val t1 = com.example.data.local.LocalTrackEntity(
        path = "/storage/emulated/0/Music/Daft Punk/Aerodynamic.flac",
        uriString = "content://media/external/audio/media/10",
        folderPath = "/storage/emulated/0/Music/Daft Punk",
        folderName = "Daft Punk",
        fileName = "Aerodynamic.flac",
        title = "Aerodynamic",
        artist = "Daft Punk",
        album = "Discovery",
        genre = "Electronic",
        durationMs = 207000L,
        sizeBytes = 25_000_000L,
        mimeType = "audio/flac",
        isAudio = true,
        dateModifiedSec = 1700000100L,
        fileSignature = "v1:25000000:1700000100:aerodynamic.flac",
        coverPath = "/data/user/0/com.example/files/local_covers/cover1.jpg"
      )
      val t2 = com.example.data.local.LocalTrackEntity(
        path = "/storage/emulated/0/Download/manual_sintetizador.pdf",
        uriString = "content://media/external/file/11",
        folderPath = "/storage/emulated/0/Download",
        folderName = "Download",
        fileName = "manual_sintetizador.pdf",
        title = "manual sintetizador",
        artist = "",
        album = "",
        genre = "",
        durationMs = 0L,
        sizeBytes = 1_200_000L,
        mimeType = "application/pdf",
        isAudio = false,
        dateModifiedSec = 1700000200L,
        fileSignature = "v1:1200000:1700000200:manual_sintetizador.pdf",
        coverPath = null
      )

      dao.upsertTracks(listOf(t1, t2))

      val allResults = dao.observeTracksFiltered("", null, 0).first()
      assertEquals(2, allResults.size)

      val searchByAlbum = dao.observeTracksFiltered("Discovery", null, 0).first()
      assertEquals(1, searchByAlbum.size)
      assertEquals("/data/user/0/com.example/files/local_covers/cover1.jpg", searchByAlbum.first().coverPath)

      val searchByPath = dao.observeTracksFiltered("Download", null, 0).first()
      assertEquals(1, searchByPath.size)
      assertEquals("manual_sintetizador.pdf", searchByPath.first().fileName)

      val audioOnly = dao.observeTracksFiltered("", null, 1).first()
      assertEquals(1, audioOnly.size)
      assertTrue(audioOnly.first().isAudio)
    } finally {
      db.close()
    }
  }

  @Test
  fun `parseGroupJsonStream handles root array and extra fields without full DOM allocation`() {
    val service = WebDavService()
    val rawArray = """
      [
        {
          "title": "Streamed Item",
          "description": "Body text",
          "link": "https://example.org/post",
          "pubDate": "Wed, 16 Dec 2026 12:00:00 +0000",
          "image": "https://example.org/img.jpg",
          "sourceTitle": "Org News",
          "extra_object": {"nested": [1, 2, 3]},
          "hash": "stream_h1"
        },
        {
          "title": "Null Desc",
          "description": null,
          "link": "https://example.org/post2",
          "hash": "stream_h2"
        }
      ]
    """.trimIndent()

    val parsed = service.parseGroupJsonStream(java.io.StringReader(rawArray), "science.json", isArchived = false)
    assertEquals(2, parsed.size)
    assertEquals("Streamed Item", parsed[0].title)
    assertEquals("science", parsed[0].groupName)
    assertEquals("Org News", parsed[0].sourceTitle)
    assertEquals("", parsed[1].description)
  }

  @Test
  fun `upsertGroupArticlesTransactional preserves user state and pruneStaleArchived keeps starred items`() = kotlinx.coroutines.runBlocking {
    val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
    val db = androidx.room.Room.inMemoryDatabaseBuilder(context, com.example.data.local.AppDatabase::class.java)
      .allowMainThreadQueries()
      .build()
    try {
      val dao = db.articleDao()
      val oldMs = 1_000_000L
      val recentMs = 9_000_000L

      // Insert initial user-interacted article + stale archived article + favorite archived article
      val existingUserArt = com.example.data.local.ArticleEntity(
        hash = "art_1",
        groupName = "tech",
        title = "Old Title",
        description = "Old Desc",
        link = "https://example.com/1",
        pubDate = "Wed, 16 Dec 2026 10:00:00 +0000",
        timestamp = recentMs,
        image = "https://example.com/old.jpg",
        sourceTitle = "Src",
        sourceImage = "",
        isRead = true,
        isFavorite = true,
        isSaved = true,
        offlineContent = "Full cached text",
        aiSummary = "Cached summary",
        relevanceScore = 5,
        translatedTitle = "Titulo traducido",
        translatedDescription = "Desc traducida",
        translatedContent = "Contenido traducido",
        translatedLang = "es",
        isArchived = false
      )
      val staleUnstarredArchived = existingUserArt.copy(
        hash = "stale_1",
        timestamp = oldMs,
        isRead = false,
        isFavorite = false,
        isSaved = false,
        offlineContent = null,
        aiSummary = null,
        translatedTitle = null,
        translatedDescription = null,
        translatedContent = null,
        translatedLang = null,
        isArchived = true
      )
      val staleFavoriteArchived = staleUnstarredArchived.copy(
        hash = "stale_fav",
        isFavorite = true
      )
      dao.insertArticles(listOf(existingUserArt, staleUnstarredArchived, staleFavoriteArchived))

      // Sync batch updates art_1 metadata and adds art_2
      val synced = listOf(
        Article(
          hash = "art_1",
          groupName = "tech",
          title = "Updated Title",
          description = "Updated Desc",
          link = "https://example.com/1",
          pubDate = "Wed, 16 Dec 2026 11:00:00 +0000",
          timestamp = recentMs + 1000L,
          image = "",
          sourceTitle = "Src",
          sourceImage = ""
        ),
        Article(
          hash = "art_2",
          groupName = "tech",
          title = "Brand New",
          description = "New Desc",
          link = "https://example.com/2",
          pubDate = "Wed, 16 Dec 2026 12:00:00 +0000",
          timestamp = recentMs + 2000L,
          image = "",
          sourceTitle = "Src",
          sourceImage = ""
        )
      )

      val insertedCount = dao.upsertGroupArticlesTransactional(
        groupName = "tech",
        articles = synced,
        archivePreviousActive = false,
        isArchivedBatch = false
      )
      assertEquals(1, insertedCount)

      val updatedArt1 = dao.getArticleByHash("art_1")!!
      assertEquals("Updated Title", updatedArt1.title)
      assertEquals("https://example.com/old.jpg", updatedArt1.image)
      assertTrue(updatedArt1.isRead)
      assertTrue(updatedArt1.isFavorite)
      assertTrue(updatedArt1.isSaved)
      assertEquals("Full cached text", updatedArt1.offlineContent)
      assertEquals("Cached summary", updatedArt1.aiSummary)
      assertEquals("Titulo traducido", updatedArt1.translatedTitle)
      assertEquals("es", updatedArt1.translatedLang)

      val pruned = dao.pruneStaleArchived(cutoffTimestamp = 5_000_000L)
      assertEquals(1, pruned)
      assertEquals(null, dao.getArticleByHash("stale_1"))
      org.junit.Assert.assertNotNull(dao.getArticleByHash("stale_fav"))
    } finally {
      db.close()
    }
  }

  @Test
  fun `WdApplication newImageLoader initializes memory and disk bounds cleanly`() {
    val app = androidx.test.core.app.ApplicationProvider.getApplicationContext<WdApplication>()
    val loader = app.newImageLoader()
    org.junit.Assert.assertNotNull(loader.memoryCache)
    org.junit.Assert.assertNotNull(loader.diskCache)
    loader.shutdown()
  }

  @Test
  fun `timeline seen tracker never marks on rest, small nudges, stale group switch, jumps, or upward scroll`() {
    val tracker = com.example.util.ScrollSeenRules.TimelineTracker()
    val viewport = listOf(
      com.example.util.VisibleItemWindow(index = 0, offset = 0, size = 300),
      com.example.util.VisibleItemWindow(index = 1, offset = 300, size = 300)
    )

    // 1. Initial rest at top (index 0, offset 0): nothing marked
    assertTrue(
      tracker.evaluate("tecnologia", false, 0, 0, viewport, 0, 900, false, 20).isEmpty()
    )

    // 2. Small accidental nudge (offset <= 48px): nothing marked
    assertTrue(
      tracker.evaluate("tecnologia", false, 0, 40, viewport, 0, 900, false, 20).isEmpty()
    )

    // 3. Stale index lingering from previous group before scrollToItem(0) (not scrolling): ignored
    assertTrue(
      tracker.evaluate(
        "tecnologia",
        false,
        12,
        0,
        listOf(com.example.util.VisibleItemWindow(index = 12, offset = 0, size = 300)),
        0,
        900,
        false,
        20
      ).isEmpty()
    )

    // 4. Genuine downward continuous scroll marks only items that left through the top;
    // items appearing at the bottom or still visible when scroll settles stay unread
    tracker.evaluate("tecnologia", false, 0, 120, viewport, 0, 900, true, 20)
    val continuousResult = tracker.evaluate(
      "tecnologia",
      false,
      2,
      20,
      listOf(
        com.example.util.VisibleItemWindow(index = 2, offset = 20, size = 300),
        com.example.util.VisibleItemWindow(index = 3, offset = 320, size = 300),
        com.example.util.VisibleItemWindow(index = 4, offset = 850, size = 300) // < 55% visible
      ),
      0,
      900,
      false,
      20
    )
    assertEquals(listOf(0, 1), continuousResult)

    // 5. Large jump (delta > 3) does NOT mark skipped items
    assertTrue(
      tracker.evaluate(
        "tecnologia",
        false,
        15,
        0,
        listOf(com.example.util.VisibleItemWindow(index = 15, offset = 0, size = 300)),
        0,
        900,
        false,
        20
      ).isEmpty()
    )

    // 6. Upward scroll (delta < 0) does NOT mark previously skipped items
    assertTrue(
      tracker.evaluate(
        "tecnologia",
        false,
        13,
        0,
        listOf(com.example.util.VisibleItemWindow(index = 13, offset = 0, size = 300)),
        0,
        900,
        false,
        20
      ).isEmpty()
    )

    // 7. Ineligible groups (favoritos, guardar, etc.) and selection mode NEVER mark seen
    assertTrue(
      tracker.evaluate("favoritos", false, 14, 100, listOf(com.example.util.VisibleItemWindow(14, 0, 300)), 0, 900, false, 20).isEmpty()
    )
    assertTrue(
      tracker.evaluate("tecnologia", true, 14, 100, listOf(com.example.util.VisibleItemWindow(14, 0, 300)), 0, 900, false, 20).isEmpty()
    )
  }

  @Test
  fun `carousel seen tracker ignores active drag and backward swipes and bounds forward jumps`() {
    val tracker = com.example.util.ScrollSeenRules.CarouselTracker()
    tracker.reset(0)

    // Active drag on page 0 or cancelled drag snapping back to page 0 must NOT mark read
    assertTrue(tracker.evaluate("tecnologia", false, 0, true, 10).isEmpty())
    assertTrue(tracker.evaluate("tecnologia", false, 0, false, 10).isEmpty())

    // Special groups & selection mode must NOT mark read
    assertTrue(tracker.evaluate("guardar", false, 1, false, 10).isEmpty())
    assertTrue(tracker.evaluate("tecnologia", true, 1, false, 10).isEmpty())

    // Forward settled swipe 0 -> 1 marks only 0, the page that left the screen
    assertEquals(listOf(0), tracker.evaluate("tecnologia", false, 1, false, 10))

    // Backward swipe 1 -> 0 must NOT mark newly seen
    assertTrue(tracker.evaluate("tecnologia", false, 0, false, 10).isEmpty())

    // Large programmatic jump 0 -> 6 marks neither skipped pages nor the destination
    assertTrue(tracker.evaluate("tecnologia", false, 6, false, 10).isEmpty())
  }

  @Test
  fun `article list projection omits full content blobs and batch actions update cleanly`() = kotlinx.coroutines.runBlocking {
    val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
    val db = androidx.room.Room.inMemoryDatabaseBuilder(context, com.example.data.local.AppDatabase::class.java)
      .allowMainThreadQueries()
      .build()
    try {
      val dao = db.articleDao()
      val e1 = com.example.data.local.ArticleEntity(
        hash = "proj_1",
        groupName = "tech",
        title = "Title 1",
        description = "Short desc",
        link = "https://example.com/1",
        pubDate = "Wed, 16 Dec 2026 10:00:00 +0000",
        timestamp = 5000L,
        image = "",
        sourceTitle = "Src",
        sourceImage = "",
        offlineContent = "Very large cached article body",
        translatedContent = "Contenido largo traducido"
      )
      val e2 = e1.copy(hash = "proj_2", title = "Title 2", timestamp = 4000L)
      dao.insertArticles(listOf(e1, e2))

      val listRows = dao.getArticlesByGroupScoped("tech", includeArchived = false).first()
      assertEquals(2, listRows.size)
      val domainFromRow = listRows[0].toDomain()
      assertEquals(null, domainFromRow.offlineContent)
      assertEquals(null, domainFromRow.translatedContent)

      val fullEntity = dao.getArticleByHash("proj_1")!!
      assertEquals("Very large cached article body", fullEntity.offlineContent)
      assertEquals("Contenido largo traducido", fullEntity.translatedContent)

      dao.setSavedBatch(listOf("proj_1", "proj_2"), true)
      dao.setFavoriteBatch(listOf("proj_1", "proj_2"), true)
      assertTrue(dao.getArticleByHash("proj_1")!!.isSaved)
      assertTrue(dao.getArticleByHash("proj_2")!!.isFavorite)
    } finally {
      db.close()
    }
  }

  @Test
  fun `MainViewModel markArticlesAsSeenOnScroll skips non-feed collections and selection mode`() = kotlinx.coroutines.runBlocking {
    val app = androidx.test.core.app.ApplicationProvider.getApplicationContext<WdApplication>()
    val vm = com.example.ui.viewmodel.MainViewModel(app)
    val dao = app.database.articleDao()
    val testHash = "vm_seen_guard_test_${System.currentTimeMillis()}"
    val entity = com.example.data.local.ArticleEntity(
      hash = testHash,
      groupName = "tecnologia",
      title = "Guard Test",
      description = "Body",
      link = "https://example.com/guard",
      pubDate = "Wed, 16 Dec 2026 10:00:00 +0000",
      timestamp = System.currentTimeMillis(),
      image = "",
      sourceTitle = "Src",
      sourceImage = "",
      isRead = false,
      isFavorite = true
    )
    dao.insertArticles(listOf(entity))
    val domain = entity.toDomain()

    try {
      // 1. Special group 'favoritos' must NOT mark unread article as read
      vm.selectGroup("favoritos")
      vm.markArticlesAsSeenOnScroll(listOf(domain))
      kotlinx.coroutines.delay(500)
      assertEquals(false, dao.getArticleByHash(testHash)!!.isRead)

      // 2. Selection mode in normal group must NOT mark unread article as read
      vm.selectGroup("tecnologia")
      vm.toggleSelectionMode()
      vm.markArticlesAsSeenOnScroll(listOf(domain))
      kotlinx.coroutines.delay(500)
      assertEquals(false, dao.getArticleByHash(testHash)!!.isRead)

      // 3. Normal mode in normal feed group DOES mark seen after debounce
      vm.toggleSelectionMode() // exit selection mode
      vm.markArticlesAsSeenOnScroll(listOf(domain))
      kotlinx.coroutines.delay(700)
      assertTrue(dao.getArticleByHash(testHash)!!.isRead)
    } finally {
      dao.deleteOlderThan(Long.MAX_VALUE)
    }
  }
}
