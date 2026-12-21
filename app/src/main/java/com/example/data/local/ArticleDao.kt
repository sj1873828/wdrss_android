package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.room.Transaction
import com.example.data.model.Article
import kotlinx.coroutines.flow.Flow

data class ArticleRelevanceRow(
    val hash: String,
    val title: String,
    val description: String,
    val relevanceScore: Int
)

data class ArticleHeaderTranslationRow(
    val hash: String,
    val title: String,
    val description: String,
    val translatedTitle: String?,
    val translatedLang: String?
)

/**
 * Lightweight list projection omitting large offlineContent/translatedContent blobs
 * so feed lists stay fast and within SQLite CursorWindow limits on low-RAM devices.
 */
data class ArticleListRow(
    val hash: String,
    val groupName: String,
    val title: String,
    val description: String,
    val link: String,
    val pubDate: String,
    val timestamp: Long,
    val image: String,
    val sourceTitle: String,
    val sourceImage: String,
    val isRead: Boolean,
    val isFavorite: Boolean,
    val isSaved: Boolean,
    val aiSummary: String?,
    val relevanceScore: Int,
    val translatedTitle: String?,
    val translatedDescription: String?,
    val translatedLang: String?,
    val isArchived: Boolean
) {
    fun toDomain(showTranslated: Boolean = false): Article = Article(
        hash = hash,
        groupName = groupName,
        title = title,
        description = description,
        link = link,
        pubDate = pubDate,
        timestamp = timestamp,
        image = image,
        sourceTitle = sourceTitle,
        sourceImage = sourceImage,
        isRead = isRead,
        isFavorite = isFavorite,
        isSaved = isSaved,
        offlineContent = null,
        aiSummary = aiSummary,
        relevanceScore = relevanceScore,
        translatedTitle = translatedTitle,
        translatedDescription = translatedDescription,
        translatedContent = null,
        translatedLang = translatedLang,
        showTranslated = showTranslated,
        isArchived = isArchived
    )
}

@Dao
interface ArticleDao {

    @Query("SELECT * FROM articles WHERE groupName = :groupName COLLATE NOCASE ORDER BY timestamp DESC LIMIT 1000")
    fun getArticlesByGroup(groupName: String): Flow<List<ArticleEntity>>

    @Query("""
        SELECT hash, groupName, title, description, link, pubDate, timestamp, image, sourceTitle,
               sourceImage, isRead, isFavorite, isSaved, aiSummary, relevanceScore,
               translatedTitle, translatedDescription, translatedLang, isArchived
        FROM articles 
        WHERE groupName = :groupName COLLATE NOCASE 
          AND (:includeArchived = 1 OR isArchived = 0)
        ORDER BY timestamp DESC
        LIMIT CASE WHEN :includeArchived = 1 THEN 1500 ELSE 1000 END
    """)
    fun getArticlesByGroupScoped(groupName: String, includeArchived: Boolean): Flow<List<ArticleListRow>>

    @Query("SELECT * FROM articles ORDER BY timestamp DESC LIMIT 1000")
    fun getAllArticles(): Flow<List<ArticleEntity>>

    @Query("SELECT * FROM articles ORDER BY timestamp DESC")
    suspend fun getAllArticlesOnce(): List<ArticleEntity>

    @Query("SELECT hash, title, description, relevanceScore FROM articles WHERE isArchived = 0")
    suspend fun getActiveArticlesForRelevanceOnce(): List<ArticleRelevanceRow>

    @Query("SELECT hash, title, description, translatedTitle, translatedLang FROM articles WHERE groupName = :groupName COLLATE NOCASE AND isArchived = 0 ORDER BY timestamp DESC LIMIT 1000")
    suspend fun getActiveHeadersForTranslationOnce(groupName: String): List<ArticleHeaderTranslationRow>

    @Query("""
        SELECT hash, groupName, title, description, link, pubDate, timestamp, image, sourceTitle,
               sourceImage, isRead, isFavorite, isSaved, aiSummary, relevanceScore,
               translatedTitle, translatedDescription, translatedLang, isArchived
        FROM articles WHERE isFavorite = 1 ORDER BY timestamp DESC LIMIT 500
    """)
    fun getFavoriteArticles(): Flow<List<ArticleListRow>>

    @Query("""
        SELECT hash, groupName, title, description, link, pubDate, timestamp, image, sourceTitle,
               sourceImage, isRead, isFavorite, isSaved, aiSummary, relevanceScore,
               translatedTitle, translatedDescription, translatedLang, isArchived
        FROM articles WHERE isSaved = 1 ORDER BY timestamp DESC LIMIT 500
    """)
    fun getSavedArticles(): Flow<List<ArticleListRow>>

    @Query("""
        SELECT hash, groupName, title, description, link, pubDate, timestamp, image, sourceTitle,
               sourceImage, isRead, isFavorite, isSaved, aiSummary, relevanceScore,
               translatedTitle, translatedDescription, translatedLang, isArchived
        FROM articles WHERE aiSummary IS NOT NULL AND aiSummary != '' ORDER BY timestamp DESC LIMIT 500
    """)
    fun getSummaryArticles(): Flow<List<ArticleListRow>>

    @Query("""
        SELECT hash, groupName, title, description, link, pubDate, timestamp, image, sourceTitle,
               sourceImage, isRead, isFavorite, isSaved, aiSummary, relevanceScore,
               translatedTitle, translatedDescription, translatedLang, isArchived
        FROM articles WHERE relevanceScore > 0 ORDER BY relevanceScore DESC, timestamp DESC LIMIT 500
    """)
    fun getRelevantArticles(): Flow<List<ArticleListRow>>

    @Query("""
        SELECT * FROM articles 
        WHERE (title LIKE '%' || :query || '%' OR description LIKE '%' || :query || '%')
        ORDER BY timestamp DESC
        LIMIT 300
    """)
    fun searchArticles(query: String): Flow<List<ArticleEntity>>

    @Query("""
        SELECT * FROM articles 
        WHERE groupName = :groupName COLLATE NOCASE 
          AND (title LIKE '%' || :query || '%' OR description LIKE '%' || :query || '%')
        ORDER BY timestamp DESC
        LIMIT 300
    """)
    fun searchArticlesInGroup(groupName: String, query: String): Flow<List<ArticleEntity>>

    @Query("SELECT * FROM articles WHERE hash = :hash LIMIT 1")
    suspend fun getArticleByHash(hash: String): ArticleEntity?

    @Query("SELECT hash FROM articles")
    suspend fun getAllHashes(): List<String>

    @Query("SELECT hash FROM articles WHERE hash IN (:hashes)")
    suspend fun getExistingHashes(hashes: List<String>): List<String>

    @Query("SELECT COUNT(*) FROM articles WHERE isRead = 0")
    suspend fun getUnreadCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertArticles(articles: List<ArticleEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertArticlesIgnore(articles: List<ArticleEntity>)

    @Update
    suspend fun updateArticle(article: ArticleEntity)

    @Query("UPDATE articles SET isRead = :isRead WHERE hash = :hash")
    suspend fun setReadStatus(hash: String, isRead: Boolean)

    @Query("UPDATE articles SET isRead = 1, isArchived = 1 WHERE hash = :hash")
    suspend fun markReadAndArchive(hash: String)

    @Query("UPDATE articles SET isArchived = 1 WHERE groupName = :groupName COLLATE NOCASE AND isArchived = 0")
    suspend fun markGroupAsArchived(groupName: String)

    @Query("UPDATE articles SET relevanceScore = :score WHERE hash = :hash")
    suspend fun updateRelevanceScore(hash: String, score: Int)

    @Query("UPDATE articles SET isRead = 1 WHERE hash IN (:hashes)")
    suspend fun markMultipleAsRead(hashes: List<String>)

    @Transaction
    suspend fun markMultipleAsReadTransactional(hashes: List<String>) {
        if (hashes.isEmpty()) return
        hashes.chunked(500).forEach { chunk ->
            markMultipleAsRead(chunk)
        }
    }

    @Transaction
    suspend fun updateRelevanceScoresTransactional(updates: List<Pair<String, Int>>) {
        for ((hash, score) in updates) {
            updateRelevanceScore(hash, score)
        }
    }

    @Query("UPDATE articles SET isRead = 1 WHERE groupName = :groupName COLLATE NOCASE")
    suspend fun markAllAsReadInGroup(groupName: String)

    @Query("UPDATE articles SET isFavorite = :isFav WHERE hash = :hash")
    suspend fun setFavorite(hash: String, isFav: Boolean)

    @Query("UPDATE articles SET isFavorite = :isFav WHERE hash IN (:hashes)")
    suspend fun setFavoriteChunk(hashes: List<String>, isFav: Boolean)

    @Transaction
    suspend fun setFavoriteBatch(hashes: Collection<String>, isFav: Boolean) {
        if (hashes.isEmpty()) return
        hashes.chunked(500).forEach { chunk ->
            setFavoriteChunk(chunk, isFav)
        }
    }

    @Query("UPDATE articles SET isSaved = :isSaved WHERE hash = :hash")
    suspend fun setSaved(hash: String, isSaved: Boolean)

    @Query("UPDATE articles SET isSaved = :isSaved WHERE hash IN (:hashes)")
    suspend fun setSavedChunk(hashes: List<String>, isSaved: Boolean)

    @Transaction
    suspend fun setSavedBatch(hashes: Collection<String>, isSaved: Boolean) {
        if (hashes.isEmpty()) return
        hashes.chunked(500).forEach { chunk ->
            setSavedChunk(chunk, isSaved)
        }
    }

    @Query("UPDATE articles SET offlineContent = :content WHERE hash = :hash")
    suspend fun updateOfflineContent(hash: String, content: String)

    @Query("UPDATE articles SET aiSummary = :summary WHERE hash = :hash")
    suspend fun updateAiSummary(hash: String, summary: String)

    @Query("UPDATE articles SET aiSummary = :summary, timestamp = :timestamp WHERE hash = :hash")
    suspend fun updateAiSummaryWithTimestamp(hash: String, summary: String, timestamp: Long)

    @Query("UPDATE articles SET translatedTitle = :translatedTitle, translatedDescription = :translatedDescription, translatedLang = :lang WHERE hash = :hash")
    suspend fun updateHeaderTranslation(
        hash: String,
        translatedTitle: String,
        translatedDescription: String?,
        lang: String
    )

    @Query("UPDATE articles SET translatedTitle = :translatedTitle, translatedContent = :translatedContent, translatedLang = :lang WHERE hash = :hash")
    suspend fun updateArticleContentTranslation(
        hash: String,
        translatedTitle: String,
        translatedContent: String,
        lang: String
    )

    @Query("""
        UPDATE articles SET
            groupName = :groupName,
            title = :title,
            description = CASE WHEN :description != '' THEN :description ELSE description END,
            link = :link,
            pubDate = :pubDate,
            timestamp = CASE WHEN :timestamp > 0 THEN :timestamp ELSE timestamp END,
            image = CASE WHEN :image != '' THEN :image ELSE image END,
            sourceTitle = :sourceTitle,
            sourceImage = CASE WHEN :sourceImage != '' THEN :sourceImage ELSE sourceImage END,
            aiSummary = CASE WHEN :aiSummary != '' AND (aiSummary IS NULL OR aiSummary = '') THEN :aiSummary ELSE aiSummary END,
            isArchived = CASE WHEN :preserveActiveIfNotArchived = 1 AND isArchived = 0 THEN 0 ELSE :isArchived END
        WHERE hash = :hash
    """)
    suspend fun updateSyncedArticleFields(
        hash: String,
        groupName: String,
        title: String,
        description: String,
        link: String,
        pubDate: String,
        timestamp: Long,
        image: String,
        sourceTitle: String,
        sourceImage: String,
        aiSummary: String,
        isArchived: Boolean,
        preserveActiveIfNotArchived: Boolean
    )

    @Transaction
    suspend fun upsertGroupArticlesTransactional(
        groupName: String,
        articles: List<Article>,
        archivePreviousActive: Boolean,
        isArchivedBatch: Boolean,
        preserveActiveIfNotArchived: Boolean = false
    ): Int {
        if (articles.isEmpty()) return 0
        val existingHashes = HashSet<String>(articles.size)
        articles.map { it.hash }.chunked(500).forEach { chunk ->
            existingHashes.addAll(getExistingHashes(chunk))
        }

        if (archivePreviousActive) {
            markGroupAsArchived(groupName)
        }

        val toInsert = ArrayList<ArticleEntity>()
        val seenInsertHashes = HashSet<String>()
        for (art in articles) {
            if (art.hash in existingHashes) {
                updateSyncedArticleFields(
                    hash = art.hash,
                    groupName = art.groupName,
                    title = art.title,
                    description = art.description,
                    link = art.link,
                    pubDate = art.pubDate,
                    timestamp = art.timestamp,
                    image = art.image,
                    sourceTitle = art.sourceTitle,
                    sourceImage = art.sourceImage,
                    aiSummary = art.aiSummary ?: "",
                    isArchived = isArchivedBatch,
                    preserveActiveIfNotArchived = preserveActiveIfNotArchived
                )
            } else if (seenInsertHashes.add(art.hash)) {
                toInsert.add(ArticleEntity.fromDomain(art.copy(isArchived = isArchivedBatch)))
            }
        }
        if (toInsert.isNotEmpty()) {
            toInsert.chunked(200).forEach { batch ->
                insertArticlesIgnore(batch)
            }
        }
        return toInsert.size
    }

    @Query("SELECT * FROM articles WHERE groupName = :groupName COLLATE NOCASE ORDER BY timestamp DESC")
    suspend fun getArticlesByGroupOnce(groupName: String): List<ArticleEntity>

    @Query("DELETE FROM articles WHERE timestamp < :cutoffTimestamp")
    suspend fun deleteOlderThan(cutoffTimestamp: Long): Int

    @Query("DELETE FROM articles WHERE isArchived = 1 AND isFavorite = 0 AND isSaved = 0 AND (aiSummary IS NULL OR aiSummary = '') AND timestamp > 0 AND timestamp < :cutoffTimestamp")
    suspend fun pruneStaleArchived(cutoffTimestamp: Long): Int

    @Query("DELETE FROM articles WHERE hash = :hash")
    suspend fun deleteByHash(hash: String)

    @Query("DELETE FROM articles WHERE hash IN (:hashes)")
    suspend fun deleteByHashes(hashes: List<String>)

    @Query("DELETE FROM articles WHERE isSaved = 1")
    suspend fun deleteAllSaved()

    // Groups
    @Query("SELECT * FROM feed_groups ORDER BY name ASC")
    fun getAllGroups(): Flow<List<GroupEntity>>

    @Query("SELECT * FROM feed_groups WHERE id = :id LIMIT 1")
    suspend fun getGroupById(id: String): GroupEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGroups(groups: List<GroupEntity>)

    @Query("UPDATE feed_groups SET lastSync = :timestamp WHERE id = :id")
    suspend fun updateGroupSyncTime(id: String, timestamp: Long)

    @Query("DELETE FROM feed_groups WHERE id = :id")
    suspend fun deleteGroup(id: String)

    // Filters
    @Query("SELECT * FROM search_filters ORDER BY keyword ASC")
    fun getAllFilters(): Flow<List<FilterEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFilters(filters: List<FilterEntity>)

    @Query("DELETE FROM search_filters")
    suspend fun clearFilters()
}
