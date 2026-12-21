package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.model.Article

@Entity(
    tableName = "articles",
    indices = [
        Index(value = ["groupName", "isArchived"]),
        Index(value = ["isRead"]),
        Index(value = ["isFavorite"]),
        Index(value = ["isSaved"]),
        Index(value = ["timestamp"])
    ]
)
data class ArticleEntity(
    @PrimaryKey val hash: String,
    val groupName: String,
    val title: String,
    val description: String,
    val link: String,
    val pubDate: String,
    val timestamp: Long,
    val image: String,
    val sourceTitle: String,
    val sourceImage: String = "",
    val isRead: Boolean = false,
    val isFavorite: Boolean = false,
    val isSaved: Boolean = false,
    val offlineContent: String? = null,
    val aiSummary: String? = null,
    val relevanceScore: Int = 0,
    val translatedTitle: String? = null,
    val translatedDescription: String? = null,
    val translatedContent: String? = null,
    val translatedLang: String? = null,
    val isArchived: Boolean = false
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
        offlineContent = offlineContent,
        aiSummary = aiSummary,
        relevanceScore = relevanceScore,
        translatedTitle = translatedTitle,
        translatedDescription = translatedDescription,
        translatedContent = translatedContent,
        translatedLang = translatedLang,
        showTranslated = showTranslated,
        isArchived = isArchived
    )

    companion object {
        fun fromDomain(article: Article): ArticleEntity = ArticleEntity(
            hash = article.hash,
            groupName = article.groupName,
            title = article.title,
            description = article.description,
            link = article.link,
            pubDate = article.pubDate,
            timestamp = article.timestamp,
            image = article.image,
            sourceTitle = article.sourceTitle,
            sourceImage = article.sourceImage,
            isRead = article.isRead,
            isFavorite = article.isFavorite,
            isSaved = article.isSaved,
            offlineContent = article.offlineContent,
            aiSummary = article.aiSummary,
            relevanceScore = article.relevanceScore,
            translatedTitle = article.translatedTitle,
            translatedDescription = article.translatedDescription,
            translatedContent = article.translatedContent,
            translatedLang = article.translatedLang,
            isArchived = article.isArchived
        )
    }
}

@Entity(tableName = "feed_groups")
data class GroupEntity(
    @PrimaryKey val id: String,
    val name: String,
    val isPrivate: Boolean = false,
    val isEnabled: Boolean = true,
    val lastSync: Long = 0L,
    val syncFileName: String = "",
    val remoteBaseName: String = ""
)

@Entity(tableName = "search_filters")
data class FilterEntity(
    @PrimaryKey val keyword: String
)
