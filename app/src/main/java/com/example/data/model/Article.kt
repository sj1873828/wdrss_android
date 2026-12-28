package com.example.data.model

import androidx.compose.runtime.Immutable

@Immutable
data class Article(
    val hash: String,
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
    val showTranslated: Boolean = false,
    val isArchived: Boolean = false
) {
    val displayTitle: String
        get() = if (showTranslated && !translatedTitle.isNullOrBlank()) translatedTitle else title

    val displayDescription: String
        get() = if (showTranslated && !translatedDescription.isNullOrBlank()) translatedDescription else description

    companion object {
        fun generateHash(title: String, link: String, pubDate: String, sourceTitle: String): String {
            val raw = "$title|$link|$pubDate|$sourceTitle"
            var h = 0
            for (ch in raw) {
                h = (h shl 5) - h + ch.code
            }
            return h.toString()
        }
    }
}

enum class ViewMode {
    LIST,
    COVERS,
    CAROUSEL,
    MATERIAL
}

@Immutable
data class FeedGroup(
    val id: String,
    val name: String,
    val isPrivate: Boolean = false,
    val articleCount: Int = 0,
    val syncFileName: String = "${id}.json",
    val sourceLang: String? = null,
    val remoteBaseName: String = id
)

/**
 * Grupo disponible en el servidor para «Editar grupo», con la línea que lo
 * representa en grupos.txt y si está seleccionado para verse en la
 * pantalla principal, igual que en wdrss web.
 */
@Immutable
data class GroupVisibility(
    val group: FeedGroup,
    val gruposFileLine: String,
    val isVisible: Boolean
)

@Immutable
data class RssFeed(
    val name: String,
    val url: String
)

@Immutable
data class NtfyProfile(
    val name: String,
    val topic: String,
    val url: String = "https://ntfy.sh",
    val user: String = "",
    val pass: String = ""
)

@Immutable
data class TelegramUser(
    val name: String,
    val chatId: String
)

@Immutable
data class KeywordRelevance(
    val word: String,
    val norm: String,
    val count: Int
)

@Immutable
data class GroupStatusInfo(
    val groupName: String,
    val jsonLastModified: Long? = null,
    val jsonSizeBytes: Long? = null,
    val archiveLastModified: Long? = null,
    val archiveSizeBytes: Long? = null,
    val loadedCount: Int = 0,
    val unreadCount: Int = 0,
    val pendingArchive: Boolean = false,
    val dropboxLastModified: Long? = null,
    val dropboxSizeBytes: Long? = null
)
