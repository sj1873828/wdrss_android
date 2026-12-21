package com.example.data.remote

import android.content.Context
import android.util.Log
import com.example.data.local.AppDatabase
import com.example.data.local.ArticleEntity
import com.example.data.model.Article
import com.example.data.model.FeedGroup
import com.example.data.model.RssFeed
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.File
import java.util.concurrent.TimeUnit

class LocalRssService(
    sharedClient: OkHttpClient = OkHttpClient.Builder().build()
) {

    private val fastClient = sharedClient.newBuilder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val retryClient = sharedClient.newBuilder()
        .connectTimeout(7, TimeUnit.SECONDS)
        .readTimeout(9, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    companion object {
        private const val TAG = "LocalRssService"
        private const val MAX_CONCURRENT_FEEDS = 4
        private val IMG_SRC_REGEX = Regex("""<img[^>]+src=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
        private val SCRIPT_REGEX = Regex("""<script[^>]*>([\s\S]*?)</script>""", RegexOption.IGNORE_CASE)
        private val STYLE_REGEX = Regex("""<style[^>]*>([\s\S]*?)</style>""", RegexOption.IGNORE_CASE)
        private val HTML_TAG_REGEX = Regex("""<[^>]+>""")
        private val WHITESPACE_REGEX = Regex("""\s+""")

        val DEFAULT_GROUP_FEEDS = mapOf(
            "titulares" to listOf(
                RssFeed("El País", "https://feeds.elpais.com/mrss-s/pages/ep/site/elpais.com/portada"),
                RssFeed("El Mundo", "https://e00-elmundo.uecdn.es/elmundo/rss/portada.xml"),
                RssFeed("ABC", "https://www.abc.es/rss/2.0/portada/"),
                RssFeed("20 Minutos", "https://www.20minutos.es/rss/"),
                RssFeed("RTVE Noticias", "https://www.rtve.es/api/noticias.rss")
            ),
            "general" to listOf(
                RssFeed("El Periódico", "https://www.elperiodico.com/es/rss/rss_portada.xml"),
                RssFeed("La Vanguardia", "https://www.lavanguardia.com/rss/home.xml"),
                RssFeed("Europa Press", "https://www.europapress.es/rss/rss.aspx")
            ),
            "tecnologia" to listOf(
                RssFeed("Xataka", "https://www.xataka.com/feedburner.xml"),
                RssFeed("Genbeta", "https://www.genbeta.com/feedburner.xml"),
                RssFeed("Applesfera", "https://www.applesfera.com/feedburner.xml"),
                RssFeed("El Android Libre", "https://eandlibre.elespanol.com/feed/"),
                RssFeed("TechCrunch", "https://techcrunch.com/feed/")
            ),
            "noticias" to listOf(
                RssFeed("BBC Mundo", "https://feeds.bbci.co.uk/mundo/rss.xml"),
                RssFeed("EFE España", "https://www.efe.com/efe/espana/1/rss"),
                RssFeed("elDiario.es", "https://www.eldiario.es/rss/")
            )
        )
    }

    /**
     * Retrieves the list of RSS feeds for a given group.
     * Searches local cache first (<remoteBase>.txt / <groupName>.txt), then WebDAV server, then defaults.
     */
    suspend fun getFeedsForGroup(
        context: Context,
        groupName: String,
        webDavService: WebDavService,
        webdavUrl: String,
        user: String,
        pass: String,
        remoteBaseName: String = "",
        isPrivate: Boolean = false
    ): List<RssFeed> = withContext(Dispatchers.IO) {
        val normGroup = WebDavService.normalizeGroupId(groupName)
        val remoteBase = remoteBaseName.ifBlank { WebDavService.extractRemoteBaseName(groupName).ifBlank { normGroup } }
        val feeds = mutableListOf<RssFeed>()

        fun parseFeedLines(content: String) {
            content.lines().filter { it.isNotBlank() }.forEach { line ->
                val parts = line.split(",")
                if (parts.size >= 2) {
                    val name = parts[0].trim()
                    val url = parts.drop(1).joinToString(",").trim()
                    if (url.startsWith("http://") || url.startsWith("https://")) {
                        feeds.add(RssFeed(name, url))
                    }
                }
            }
        }

        // 1. Try reading from local storage cache
        try {
            val cacheDir = File(context.filesDir, "wdrss_cache")
            val candidates = listOf("${remoteBase}.txt", "${normGroup}.txt").distinct()
            for (fname in candidates) {
                val localFile = File(cacheDir, fname)
                if (localFile.exists()) {
                    parseFeedLines(localFile.readText(Charsets.UTF_8))
                    if (feeds.isNotEmpty()) break
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Could not read cached feeds file for $normGroup: ${e.message}")
        }

        if (feeds.isNotEmpty()) return@withContext feeds

        // 2. Try fetching from WebDAV server if available
        if (webdavUrl.isNotBlank()) {
            val prefix = if (isPrivate) "private/" else ""
            val remoteCandidates = listOf("$prefix$remoteBase", "$prefix$normGroup", normGroup).distinct()
            for (cand in remoteCandidates) {
                try {
                    val webdavFeeds = webDavService.getFeedsForGroup(webdavUrl, user, pass, cand)
                    if (webdavFeeds.isNotEmpty()) {
                        try {
                            val cacheDir = File(context.filesDir, "wdrss_cache")
                            if (!cacheDir.exists()) cacheDir.mkdirs()
                            val localFile = File(cacheDir, "${remoteBase}.txt")
                            localFile.writeText(webdavFeeds.joinToString("\n") { "${it.name}, ${it.url}" }, Charsets.UTF_8)
                        } catch (_: Exception) {}
                        return@withContext webdavFeeds
                    }
                } catch (_: Exception) {}
            }
        }

        // 3. Fallback to default RSS feeds if known group
        DEFAULT_GROUP_FEEDS[normGroup] ?: emptyList()
    }

    /**
     * Downloads direct RSS/Atom feeds for a single group using bounded concurrency (6) + fast timeout & retry,
     * merges articles, archives prior JSON/DB entries, sorts NEWEST to OLDEST, saves to Room DB,
     * and uploads <group>.json + <group>.xml (+ <group>_archivo.json) to WebDAV.
     */
    suspend fun syncGroupRssDirectly(
        context: Context,
        groupName: String,
        database: AppDatabase,
        webDavService: WebDavService,
        webdavUrl: String,
        user: String,
        pass: String,
        isPrivate: Boolean = false,
        remoteBaseName: String = ""
    ): Result<Int> = withContext(Dispatchers.IO) {
        val normGroup = WebDavService.normalizeGroupId(groupName)
        if (normGroup.isBlank() || normGroup in listOf("favoritos", "guardar", "relevantes")) {
            return@withContext Result.success(0)
        }
        val remoteBase = remoteBaseName.ifBlank { WebDavService.extractRemoteBaseName(groupName).ifBlank { normGroup } }

        try {
            val feeds = getFeedsForGroup(
                context = context,
                groupName = normGroup,
                webDavService = webDavService,
                webdavUrl = webdavUrl,
                user = user,
                pass = pass,
                remoteBaseName = remoteBase,
                isPrivate = isPrivate
            )
            if (feeds.isEmpty()) {
                Log.w(TAG, "No RSS feeds found for group $normGroup")
                return@withContext Result.success(0)
            }

            // First pass: bounded parallel fetch (6 concurrent, 5s connect / 6s read)
            val semaphore = Semaphore(MAX_CONCURRENT_FEEDS)
            val firstPass = coroutineScope {
                feeds.map { feed ->
                    async {
                        semaphore.withPermit {
                            feed to fetchAndParseFeed(feed.url, feed.name, normGroup, webDavService, fastClient)
                        }
                    }
                }.awaitAll()
            }

            val rawArticles = mutableListOf<Article>()
            val failedFeeds = mutableListOf<RssFeed>()
            firstPass.forEach { (feed, items) ->
                if (items.isNotEmpty()) {
                    rawArticles.addAll(items)
                } else {
                    failedFeeds.add(feed)
                }
            }

            // Second pass: parallel retry (7s connect / 9s read) for feeds that failed or timed out
            if (failedFeeds.isNotEmpty()) {
                val retryPass = coroutineScope {
                    failedFeeds.map { feed ->
                        async {
                            semaphore.withPermit {
                                fetchAndParseFeed(feed.url, feed.name, normGroup, webDavService, retryClient)
                            }
                        }
                    }.awaitAll().flatten()
                }
                rawArticles.addAll(retryPass)
            }

            if (rawArticles.isEmpty()) {
                return@withContext Result.success(0)
            }

            // Deduplicate articles by link
            val uniqueArticlesMap = LinkedHashMap<String, Article>(rawArticles.size)
            for (art in rawArticles) {
                if (art.link.isNotBlank() && !uniqueArticlesMap.containsKey(art.link)) {
                    uniqueArticlesMap[art.link] = art
                }
            }

            // Sort ALL articles merged from all sources in group: NEWEST TO OLDEST (timestamp DESC)
            val sortedArticles = uniqueArticlesMap.values.sortedByDescending { it.timestamp }

            val newArticlesCount = database.articleDao().upsertGroupArticlesTransactional(
                groupName = normGroup,
                articles = sortedArticles,
                archivePreviousActive = true,
                isArchivedBatch = false
            )

            // Upload <group>.json + <group>.xml (archiving old .json into <group>_archivo.json) or save locally
            if (webdavUrl.isNotBlank()) {
                try {
                    webDavService.archiveAndUploadGroupJsonAndXml(
                        context = context,
                        baseUrl = webdavUrl,
                        user = user,
                        pass = pass,
                        groupName = remoteBase,
                        articles = sortedArticles,
                        isPrivate = isPrivate
                    )
                } catch (ue: Exception) {
                    Log.w(TAG, "Error uploading group JSON/XML to WebDAV server: ${ue.message}")
                    webDavService.saveArticlesToLocalJsonFile(context, remoteBase, sortedArticles)
                }
            } else {
                webDavService.saveArticlesToLocalJsonFile(context, remoteBase, sortedArticles)
            }

            Log.d(TAG, "Direct RSS sync for $normGroup ($remoteBase): fetched ${sortedArticles.size} articles ($newArticlesCount new)")
            Result.success(newArticlesCount)
        } catch (e: Exception) {
            Log.e(TAG, "Error syncing RSS directly for $normGroup: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Downloads an RSS/Atom feed URL over HTTP and parses its items using XmlPullParser.
     */
    private suspend fun fetchAndParseFeed(
        feedUrl: String,
        feedName: String,
        groupName: String,
        webDavService: WebDavService,
        httpClient: OkHttpClient = fastClient
    ): List<Article> = withContext(Dispatchers.IO) {
        val articles = mutableListOf<Article>()
        try {
            val request = Request.Builder()
                .url(feedUrl)
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Mobile Safari/537.36")
                .header("Accept", "application/rss+xml, application/atom+xml, application/xml, text/xml, */*")
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext emptyList()
                val body = response.body ?: return@withContext emptyList()

                val domain = WebDavService.getDomain(feedUrl)
                val faviconUrl = if (domain.isNotBlank()) "https://www.google.com/s2/favicons?domain=$domain&sz=128" else ""

                val factory = XmlPullParserFactory.newInstance().apply {
                    isNamespaceAware = true
                }
                val parser = factory.newPullParser()
                body.charStream().use { reader ->
                    parser.setInput(reader)

                    var eventType = parser.eventType
                var inItemOrEntry = false

                var title = ""
                var link = ""
                var description = ""
                var pubDate = ""
                var imageUrl = ""
                var channelTitle = ""

                while (eventType != XmlPullParser.END_DOCUMENT) {
                    val tagName = parser.name ?: ""

                    when (eventType) {
                        XmlPullParser.START_TAG -> {
                            if (tagName.equals("item", ignoreCase = true) || tagName.equals("entry", ignoreCase = true)) {
                                inItemOrEntry = true
                                title = ""
                                link = ""
                                description = ""
                                pubDate = ""
                                imageUrl = ""
                            } else if (inItemOrEntry) {
                                when {
                                    tagName.equals("title", ignoreCase = true) -> {
                                        title = try { parser.nextText().trim() } catch (_: Exception) { "" }
                                    }
                                    tagName.equals("link", ignoreCase = true) -> {
                                        val hrefAttr = parser.getAttributeValue(null, "href")
                                        val relAttr = parser.getAttributeValue(null, "rel")
                                        if (!hrefAttr.isNullOrBlank() && (relAttr == null || relAttr == "alternate")) {
                                            link = hrefAttr.trim()
                                        } else {
                                            val textLink = try { parser.nextText().trim() } catch (_: Exception) { "" }
                                            if (textLink.isNotBlank() && link.isBlank()) {
                                                link = textLink
                                            }
                                        }
                                    }
                                    tagName.equals("description", ignoreCase = true) ||
                                            tagName.equals("summary", ignoreCase = true) ||
                                            tagName.equals("content", ignoreCase = true) ||
                                            tagName.equals("encoded", ignoreCase = true) -> {
                                        val rawText = try { parser.nextText() } catch (_: Exception) { "" }
                                        if (description.isBlank() || rawText.length > description.length) {
                                            description = rawText
                                        }
                                        if (imageUrl.isBlank()) {
                                            imageUrl = extractFirstImageUrl(rawText)
                                        }
                                    }
                                    tagName.equals("pubDate", ignoreCase = true) ||
                                            tagName.equals("published", ignoreCase = true) ||
                                            tagName.equals("updated", ignoreCase = true) ||
                                            tagName.equals("date", ignoreCase = true) -> {
                                        val d = try { parser.nextText().trim() } catch (_: Exception) { "" }
                                        if (pubDate.isBlank()) pubDate = d
                                    }
                                    tagName.equals("enclosure", ignoreCase = true) -> {
                                        val type = parser.getAttributeValue(null, "type") ?: ""
                                        val url = parser.getAttributeValue(null, "url") ?: ""
                                        if (url.isNotBlank() && (type.startsWith("image") || isImageUrl(url))) {
                                            imageUrl = url
                                        }
                                    }
                                    tagName.equals("content", ignoreCase = true) && parser.prefix.equals("media", ignoreCase = true) ||
                                            tagName.equals("thumbnail", ignoreCase = true) && parser.prefix.equals("media", ignoreCase = true) -> {
                                        val url = parser.getAttributeValue(null, "url") ?: ""
                                        if (url.isNotBlank() && imageUrl.isBlank()) {
                                            imageUrl = url
                                        }
                                    }
                                    tagName.equals("image", ignoreCase = true) && parser.prefix.equals("itunes", ignoreCase = true) -> {
                                        val href = parser.getAttributeValue(null, "href") ?: ""
                                        if (href.isNotBlank() && imageUrl.isBlank()) {
                                            imageUrl = href
                                        }
                                    }
                                }
                            } else {
                                if (tagName.equals("title", ignoreCase = true) && channelTitle.isBlank()) {
                                    channelTitle = try { parser.nextText().trim() } catch (_: Exception) { "" }
                                }
                            }
                        }

                        XmlPullParser.END_TAG -> {
                            if (tagName.equals("item", ignoreCase = true) || tagName.equals("entry", ignoreCase = true)) {
                                inItemOrEntry = false
                                if (title.isNotBlank() && link.isNotBlank()) {
                                    val sourceName = feedName.ifBlank { channelTitle.ifBlank { domain } }
                                    val cleanDesc = cleanHtmlText(description)
                                    val timestamp = webDavService.parsePubDate(pubDate)
                                    val finalTimestamp = if (timestamp > 0) timestamp else System.currentTimeMillis()
                                    val hash = Article.generateHash(title, link, pubDate, sourceName)

                                    articles.add(
                                        Article(
                                            hash = hash,
                                            groupName = groupName,
                                            title = title,
                                            description = cleanDesc,
                                            link = link,
                                            pubDate = pubDate,
                                            timestamp = finalTimestamp,
                                            image = imageUrl,
                                            sourceTitle = sourceName,
                                            sourceImage = faviconUrl
                                        )
                                    )
                                }
                            }
                        }
                    }
                    eventType = parser.next()
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Error parsing RSS feed $feedUrl ($feedName): ${e.message}")
        }
        articles
    }

    private fun extractFirstImageUrl(html: String): String {
        if (html.isBlank()) return ""
        val match = IMG_SRC_REGEX.find(html)
        return match?.groupValues?.getOrNull(1)?.trim() ?: ""
    }

    private fun isImageUrl(url: String): Boolean {
        val l = url.lowercase()
        return l.endsWith(".jpg") || l.endsWith(".jpeg") || l.endsWith(".png") || l.endsWith(".webp") || l.endsWith(".gif") || l.contains("image")
    }

    private fun cleanHtmlText(html: String): String {
        if (html.isBlank()) return ""
        return html
            .replace(SCRIPT_REGEX, "")
            .replace(STYLE_REGEX, "")
            .replace(HTML_TAG_REGEX, " ")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace(WHITESPACE_REGEX, " ")
            .trim()
    }
}
