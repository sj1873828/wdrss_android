package com.example.data.sync

import android.content.Context
import android.util.Log
import com.example.data.local.AppDatabase
import com.example.data.local.ArticleEntity
import com.example.data.local.PreferencesManager
import com.example.data.model.Article
import com.example.data.model.RssFeed
import com.example.data.remote.WebDavService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.File
import java.io.Reader
import java.io.StringReader
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

class LocalRssSyncManager(
    private val context: Context,
    private val database: AppDatabase,
    private val preferencesManager: PreferencesManager,
    private val webDavService: WebDavService,
    sharedClient: OkHttpClient = OkHttpClient()
) {

    companion object {
        private const val TAG = "LocalRssSync"
        private val STYLE_REGEX = Regex("<style[\\s\\S]*?</style>", RegexOption.IGNORE_CASE)
        private val SCRIPT_REGEX = Regex("<script[\\s\\S]*?</script>", RegexOption.IGNORE_CASE)
        private val TAG_REGEX = Regex("<[^>]*>")
        private val WHITESPACE_REGEX = Regex("\\s+")
        private val IMG_REGEX = Regex("""src=["'](https?://[^"']+\.(?:jpg|jpeg|png|webp|gif)[^"']*)["']""", RegexOption.IGNORE_CASE)

        // Default popular RSS feeds for standard groups when server is unavailable or on first launch
        val DEFAULT_GROUP_FEEDS: Map<String, List<RssFeed>> = mapOf(
            "titulares" to listOf(
                RssFeed("El País", "https://feeds.elpais.com/mrss-s/pages/ep/site/elpais.com/portada/rss.xml"),
                RssFeed("El Mundo", "https://e00-elmundo.uecdn.es/elmundo/rss/portada.xml"),
                RssFeed("RTVE Noticias", "https://api.rtve.es/api/noticias.xml"),
                RssFeed("20 Minutos", "https://www.20minutos.es/rss/"),
                RssFeed("ABC", "https://www.abc.es/rss/2.0/portada/"),
                RssFeed("elDiario.es", "https://www.eldiario.es/rss/"),
                RssFeed("La Vanguardia", "https://www.lavanguardia.com/rss/home.xml")
            ),
            "tecnologia" to listOf(
                RssFeed("Xataka", "https://feeds.weblogssl.com/xataka2"),
                RssFeed("Genbeta", "https://feeds.weblogssl.com/genbeta"),
                RssFeed("Hipertextual", "https://hipertextual.com/feed"),
                RssFeed("El Output", "https://eloutput.com/feed/")
            ),
            "ciencia" to listOf(
                RssFeed("Materia", "https://feeds.elpais.com/mrss-s/pages/ep/site/elpais.com/seccion/ciencia/rss.xml"),
                RssFeed("Agencia SINC", "https://www.agenciasinc.es/feed/rss/noticias")
            ),
            "economia" to listOf(
                RssFeed("Cinco Días", "https://feeds.elpais.com/mrss-s/pages/ep/site/cincodias.com/portada/rss.xml"),
                RssFeed("El Economista", "https://www.eleconomista.es/rss/rss-portada.php")
            ),
            "deportes" to listOf(
                RssFeed("Marca", "https://e00-marca.uecdn.es/rss/portada.xml"),
                RssFeed("AS", "https://as.com/rss/tags/ultimas_noticias.xml")
            ),
            "cultura" to listOf(
                RssFeed("Babelia", "https://feeds.elpais.com/mrss-s/pages/ep/site/elpais.com/seccion/cultura/rss.xml")
            )
        )
    }

    private val httpClient = sharedClient.newBuilder()
        .cache(null)
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    /**
     * Resolves feeds for a group:
     * 1. Check local file cache (wdrss_cache/{groupName}.txt)
     * 2. If empty, check predefined default feeds
     * 3. If still empty, check WebDAV if available
     */
    suspend fun getFeedsForGroup(groupName: String): List<RssFeed> = withContext(Dispatchers.IO) {
        val norm = WebDavService.normalizeGroupId(groupName)

        // 1. Check local cache
        val localFeeds = readLocalFeedsFile(norm)
        if (localFeeds.isNotEmpty()) {
            return@withContext localFeeds
        }

        // 2. Check predefined defaults
        DEFAULT_GROUP_FEEDS[norm]?.let {
            if (it.isNotEmpty()) return@withContext it
        }

        // 3. Fallback to any general matching default
        if (norm == "general" || norm.contains("titular") || norm.contains("noticia")) {
            DEFAULT_GROUP_FEEDS["titulares"]?.let { return@withContext it }
        }

        emptyList()
    }

    /**
     * Directly synchronizes a single group from RSS feed URLs:
     * - Downloads XML from each feed URL
     * - Parses RSS 2.0 / Atom items
     * - Mixes all articles from all sources
     * - Sorts descending by timestamp (newest to oldest)
     * - Saves to local Room DB
     */
    suspend fun syncGroupDirectRss(groupName: String): List<Article> = withContext(Dispatchers.IO) {
        val normGroup = WebDavService.normalizeGroupId(groupName)
        val feeds = getFeedsForGroup(normGroup)

        if (feeds.isEmpty()) {
            Log.d(TAG, "No feeds found for direct RSS sync on group $groupName")
            return@withContext emptyList()
        }

        val allArticles = mutableListOf<Article>()
        val seenLinks = mutableSetOf<String>()

        // Fetch feeds in parallel (up to 4 concurrently to protect battery & RAM on low-end devices)
        val feedChunks = feeds.chunked(4)
        for (chunk in feedChunks) {
            val deferredList = chunk.map { feed ->
                async {
                    fetchAndParseFeed(feed, normGroup)
                }
            }
            val results = deferredList.awaitAll()
            for (feedArticles in results) {
                for (article in feedArticles) {
                    if (seenLinks.add(article.link)) {
                        allArticles.add(article)
                    }
                }
            }
            kotlinx.coroutines.yield()
        }

        // Sort mixed articles from all sources from newest to oldest
        val sortedArticles = allArticles.sortedByDescending { it.timestamp }

        if (sortedArticles.isNotEmpty()) {
            database.articleDao().upsertGroupArticlesTransactional(
                groupName = normGroup,
                articles = sortedArticles,
                archivePreviousActive = false,
                isArchivedBatch = false
            )
            // Save to local wdrss_cache/{group}_sync.txt for rapid offline display
            webDavService.saveArticlesToLocalSyncFile(context, normGroup, sortedArticles)
        }

        sortedArticles
    }

    private suspend fun fetchAndParseFeed(feed: RssFeed, groupName: String): List<Article> {
        val articles = mutableListOf<Article>()
        try {
            val request = Request.Builder()
                .url(feed.url)
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 14; wdrss-reader)")
                .header("Accept", "application/rss+xml, application/atom+xml, application/xml, text/xml, */*")
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return emptyList()
                }
                val body = response.body ?: return emptyList()
                body.charStream().use { reader ->
                    articles.addAll(parseRssOrAtomReader(reader, feed.name, groupName))
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Direct RSS fetch failed for '${feed.name}' (${feed.url}): ${e.message}")
        }
        return articles
    }

    private fun parseRssOrAtomXml(xml: String, defaultSourceTitle: String, groupName: String): List<Article> {
        return parseRssOrAtomReader(StringReader(xml), defaultSourceTitle, groupName)
    }

    private fun parseRssOrAtomReader(reader: Reader, defaultSourceTitle: String, groupName: String): List<Article> {
        val articles = mutableListOf<Article>()
        try {
            val factory = XmlPullParserFactory.newInstance()
            factory.isNamespaceAware = true
            val parser = factory.newPullParser()
            parser.setInput(reader)

            var eventType = parser.eventType
            var inItem = false
            var inEntry = false

            var title = ""
            var link = ""
            var description = ""
            var pubDate = ""
            var imageUrl = ""
            var sourceTitle = defaultSourceTitle

            while (eventType != XmlPullParser.END_DOCUMENT) {
                val tagName = parser.name?.lowercase(Locale.ROOT) ?: ""

                when (eventType) {
                    XmlPullParser.START_TAG -> {
                        if (tagName == "item") {
                            inItem = true
                            title = ""
                            link = ""
                            description = ""
                            pubDate = ""
                            imageUrl = ""
                            sourceTitle = defaultSourceTitle
                        } else if (tagName == "entry") {
                            inEntry = true
                            title = ""
                            link = ""
                            description = ""
                            pubDate = ""
                            imageUrl = ""
                            sourceTitle = defaultSourceTitle
                        } else if (inItem || inEntry) {
                            when (tagName) {
                                "title" -> {
                                    title = parser.nextText().trim()
                                }
                                "link" -> {
                                    val href = parser.getAttributeValue(null, "href")
                                    if (!href.isNullOrBlank()) {
                                        link = href.trim()
                                    } else {
                                        val text = parser.nextText().trim()
                                        if (text.isNotBlank()) link = text
                                    }
                                }
                                "description", "summary" -> {
                                    val rawDesc = parser.nextText()
                                    if (description.isBlank()) description = rawDesc
                                    if (imageUrl.isBlank()) imageUrl = extractImageFromHtml(rawDesc)
                                }
                                "encoded", "content" -> {
                                    val rawContent = parser.nextText()
                                    if (description.isBlank() || description.length < 50) {
                                        description = rawContent
                                    }
                                    if (imageUrl.isBlank()) imageUrl = extractImageFromHtml(rawContent)
                                }
                                "pubdate", "published", "updated", "date" -> {
                                    pubDate = parser.nextText().trim()
                                }
                                "enclosure" -> {
                                    val url = parser.getAttributeValue(null, "url")
                                    val type = parser.getAttributeValue(null, "type")
                                    if (!url.isNullOrBlank() && (type?.startsWith("image") == true || isImageUrl(url))) {
                                        imageUrl = url
                                    }
                                }
                                "thumbnail" -> {
                                    val url = parser.getAttributeValue(null, "url")
                                    if (!url.isNullOrBlank()) imageUrl = url
                                }
                            }
                        }
                    }

                    XmlPullParser.END_TAG -> {
                        if (tagName == "item" || tagName == "entry") {
                            if (title.isNotBlank() && link.isNotBlank()) {
                                val cleanDesc = cleanHtml(description)
                                val domain = WebDavService.getDomain(link)
                                val resolvedSource = sourceTitle.ifBlank { domain.ifBlank { "General" } }
                                val sourceImage = if (domain.isNotBlank()) {
                                    "https://www.google.com/s2/favicons?domain=$domain&sz=128"
                                } else ""

                                val timestamp = parseArticleTimestamp(pubDate)
                                val hash = Article.generateHash(title, link, pubDate, resolvedSource)

                                articles.add(
                                    Article(
                                        hash = hash,
                                        groupName = groupName,
                                        title = cleanHtml(title),
                                        description = cleanDesc,
                                        link = link,
                                        pubDate = pubDate,
                                        timestamp = timestamp,
                                        image = imageUrl,
                                        sourceTitle = resolvedSource,
                                        sourceImage = sourceImage
                                    )
                                )
                            }
                            inItem = false
                            inEntry = false
                        }
                    }
                }
                eventType = parser.next()
            }
        } catch (e: Exception) {
            Log.w(TAG, "XML parse error: ${e.message}")
        }
        return articles
    }

    private fun cleanHtml(html: String): String {
        if (html.isBlank()) return ""
        return html
            .replace(STYLE_REGEX, "")
            .replace(SCRIPT_REGEX, "")
            .replace(TAG_REGEX, "")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&nbsp;", " ")
            .replace(WHITESPACE_REGEX, " ")
            .trim()
    }

    private fun extractImageFromHtml(html: String): String {
        if (html.isBlank()) return ""
        val match = IMG_REGEX.find(html)
        return match?.groupValues?.getOrNull(1) ?: ""
    }

    private fun isImageUrl(url: String): Boolean {
        val lower = url.lowercase(Locale.ROOT)
        return lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".png") || lower.endsWith(".webp") || lower.endsWith(".gif")
    }

    private fun parseArticleTimestamp(pubDate: String): Long {
        if (pubDate.isBlank()) return System.currentTimeMillis()
        val parsed = webDavService.parsePubDate(pubDate)
        return if (parsed > 0L) parsed else System.currentTimeMillis()
    }

    private fun readLocalFeedsFile(groupId: String): List<RssFeed> {
        return try {
            val cacheDir = File(context.filesDir, "wdrss_cache")
            val file = File(cacheDir, "${groupId}.txt")
            if (file.exists()) {
                val list = mutableListOf<RssFeed>()
                file.readLines(Charsets.UTF_8).forEach { line ->
                    if (line.isNotBlank()) {
                        val parts = line.split(",")
                        if (parts.size >= 2) {
                            val name = parts[0].trim()
                            val url = parts.drop(1).joinToString(",").trim()
                            if (url.isNotBlank()) list.add(RssFeed(name, url))
                        }
                    }
                }
                list
            } else {
                emptyList()
            }
        } catch (_: Exception) {
            emptyList()
        }
    }
}
