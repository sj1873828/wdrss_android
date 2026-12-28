package com.example.data.remote

import android.content.Context
import android.util.Log
import com.example.data.model.Article
import com.example.data.model.FeedGroup
import com.example.data.model.GroupStatusInfo
import com.example.data.model.GroupVisibility
import com.example.data.model.KeywordRelevance
import com.example.data.model.RssFeed
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.CacheControl
import okhttp3.Credentials
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import android.util.JsonReader
import android.util.JsonToken
import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.Reader
import java.io.StringReader
import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.text.Normalizer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

class WebDavService(
    sharedClient: OkHttpClient = OkHttpClient.Builder().build()
) {

    private val client = sharedClient.newBuilder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .writeTimeout(8, TimeUnit.SECONDS)
        .build()

    private val articleFetchClient = sharedClient.newBuilder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(9, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val readFileMutex = Mutex()
    private val relevantesMutex = Mutex()

    companion object {
        const val CSV_SEPARATOR = "⇄"
        const val MAX_JSON_RECENT_ENTRIES = 1000
        const val MAX_JSON_ARCHIVE_ENTRIES = 5000
        private const val TAG = "WebDavService"

        private val EXCLUDED_GROUP_NAMES = setOf(
            "resumen", "resumen-total", "tts", "relevantes", "relevancia",
            "spritz", "favoritos", "guardar", "leido"
        )

        private val STOPWORDS = setOf(
            "a", "al", "algo", "alguna", "algunas", "alguno", "algunos", "ante", "antes", "aunque", "bajo",
            "bien", "casi", "como", "con", "contra", "cual", "cuando", "de", "del", "desde", "donde", "dos",
            "el", "ella", "ellas", "ellos", "en", "entre", "era", "eran", "eres", "es", "esa", "esas", "ese",
            "eso", "esos", "esta", "estaba", "estaban", "estamos", "estar", "este", "esto", "estos", "fue",
            "fueron", "ha", "habia", "habian", "han", "hasta", "hay", "he", "hemos", "hizo", "la", "las", "le",
            "les", "lo", "los", "mas", "me", "mi", "mis", "mientras", "muy", "nada", "ni", "no", "nos",
            "nosotros", "nuestra", "nuestras", "nuestro", "nuestros", "o", "otra", "otras", "otro", "otros",
            "para", "pero", "poco", "pocos", "por", "porque", "que", "quien", "quienes", "se", "sea", "sean",
            "segun", "ser", "si", "sin", "sobre", "somos", "son", "su", "sus", "tal", "tambien", "tampoco",
            "te", "tenemos", "tiene", "tienen", "toda", "todas", "todavia", "todo", "todos", "tras", "tu",
            "tus", "un", "una", "unas", "uno", "unos", "usted", "ustedes", "va", "vamos", "ya", "yo", "e", "u",
            "the", "an", "and", "or", "but", "of", "to", "in", "on", "at", "for", "with", "from", "by", "is",
            "are", "was", "were", "be", "been", "has", "have", "had", "will", "would", "could", "should",
            "can", "may", "might", "this", "that", "these", "those", "it", "its", "as", "not", "new", "says",
            "said", "after", "over", "about", "up", "out", "than", "then", "so", "who", "what", "when",
            "where", "why", "how", "his", "her", "he", "she", "they", "we", "you", "our", "your", "their"
        )
        private val WORD_REGEX = Regex("[A-Za-zÁÉÍÓÚÜÑáéíóúüñ]+")
        private val DIACRITICS_REGEX = Regex("\\p{InCombiningDiacriticalMarks}+")
        private val CAPITAL_START_REGEX = Regex("^[A-ZÁÉÍÓÚÜÑ]")

        fun normalizeKeywordText(input: String): String {
            if (input.isBlank()) return ""
            val nfd = Normalizer.normalize(input, Normalizer.Form.NFD)
            return DIACRITICS_REGEX.replace(nfd, "").lowercase(Locale.ROOT)
        }

        fun analyzeKeywords(raw: String): List<KeywordRelevance> {
            if (raw.isBlank()) return emptyList()
            data class Token(val word: String, val norm: String, val cap: Boolean)
            data class Acc(
                val norm: String,
                val variants: MutableMap<String, Int> = mutableMapOf(),
                var freq: Int = 0,
                var caps: Int = 0,
                val first: Int
            )

            val tokens = WORD_REGEX.findAll(raw).map { match ->
                val w = match.value
                Token(word = w, norm = normalizeKeywordText(w), cap = CAPITAL_START_REGEX.containsMatchIn(w))
            }.toList()

            val total = tokens.size
            val groups = linkedMapOf<String, Acc>()
            tokens.forEachIndexed { i, t ->
                if (t.norm in STOPWORDS || t.norm.length < 2) return@forEachIndexed
                val g = groups.getOrPut(t.norm) { Acc(norm = t.norm, first = i) }
                g.freq++
                if (t.cap) g.caps++
                g.variants[t.word] = (g.variants[t.word] ?: 0) + 1
            }

            data class Scored(val word: String, val norm: String, val freq: Int, val score: Double)
            val list = groups.values.map { g ->
                var bestWord = g.norm
                var bestCount = -1
                for ((w, c) in g.variants) {
                    if (c > bestCount) {
                        bestCount = c
                        bestWord = w
                    }
                }
                val capRatio = g.caps.toDouble() / g.freq.toDouble()
                if (capRatio >= 0.6) {
                    for ((w, _) in g.variants) {
                        if (CAPITAL_START_REGEX.containsMatchIn(w)) {
                            bestWord = w
                            break
                        }
                    }
                }
                val score = (g.freq * 10.0) +
                    (minOf(g.norm.length, 12) * 1.2) +
                    (capRatio * 8.0) +
                    (if (g.first < total * 0.35) 3.0 else 0.0)
                Scored(bestWord, g.norm, g.freq, score)
            }.sortedWith(
                compareByDescending<Scored> { it.score }
                    .thenByDescending { it.norm.length }
                    .thenBy { it.norm }
            )

            return list.take(3).map { KeywordRelevance(word = it.word, norm = it.norm, count = it.freq) }
        }

        private val THREAD_LOCAL_FORMATTERS = object : ThreadLocal<MutableMap<String, SimpleDateFormat>>() {
            override fun initialValue(): MutableMap<String, SimpleDateFormat> = mutableMapOf()
        }

        fun getThreadLocalFormatter(pattern: String, locale: Locale): SimpleDateFormat {
            val key = "$pattern|${locale.language}_${locale.country}"
            val map = THREAD_LOCAL_FORMATTERS.get() ?: mutableMapOf<String, SimpleDateFormat>().also {
                THREAD_LOCAL_FORMATTERS.set(it)
            }
            return map.getOrPut(key) {
                SimpleDateFormat(pattern, locale).apply { isLenient = true }
            }
        }

        val RFC_PATTERNS = listOf(
            "EEE, dd MMM yyyy HH:mm:ss zzz",
            "EEE, dd MMM yyyy HH:mm:ss Z",
            "EEE, d MMM yyyy HH:mm:ss Z",
            "EEE, dd MMM yyyy HH:mm:ss",
            "dd MMM yyyy HH:mm:ss zzz",
            "dd MMM yyyy HH:mm:ss Z",
            "dd MMM yyyy HH:mm:ss"
        )

        val ISO_PATTERNS = listOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
            "yyyy-MM-dd'T'HH:mm:ssXXX",
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd'T'HH:mm:ss",
            "yyyy-MM-dd HH:mm:ss",
            "yyyy-MM-dd"
        )

        val LOCALE_US = Locale.US
        val LOCALE_ES = Locale("es", "ES")

        fun splitCsvLine(line: String): List<String> {
            val sepChar = if (CSV_SEPARATOR.isNotEmpty()) CSV_SEPARATOR[0] else '⇄'
            if (!line.contains(sepChar)) {
                return listOf(line)
            }
            val result = ArrayList<String>(8)
            val len = line.length
            var start = 0
            var inQuotes = false
            var i = 0
            while (i < len) {
                val c = line[i]
                if (c == '"') {
                    inQuotes = !inQuotes
                } else if (c == sepChar && !inQuotes) {
                    result.add(line.substring(start, i))
                    start = i + 1
                }
                i++
            }
            result.add(line.substring(start, len))
            return result
        }

        fun stripKnownSuffix(name: String): String {
            val lower = name.lowercase(Locale.ROOT)
            return when {
                lower.endsWith("_archivo.json") -> name.dropLast("_archivo.json".length)
                lower.endsWith(".json") -> name.dropLast(".json".length)
                lower.endsWith("_oldsync.txt") -> name.dropLast("_oldsync.txt".length)
                lower.endsWith("_sync.txt") -> name.dropLast("_sync.txt".length)
                lower.endsWith(".txt") -> name.dropLast(".txt".length)
                lower.endsWith(".xml") -> name.dropLast(".xml".length)
                else -> name
            }
        }

        fun extractRemoteBaseName(rawName: String): String {
            if (rawName.isBlank()) return ""
            var decoded = rawName.trim()
            try {
                decoded = URLDecoder.decode(decoded, "UTF-8")
                if (decoded.contains("%20") || decoded.contains("%C3")) {
                    decoded = URLDecoder.decode(decoded, "UTF-8")
                }
            } catch (_: Exception) {}
            return stripKnownSuffix(decoded).trim()
        }

        /**
         * Cleans category/group names completely:
         * - Decodes %20, %C3%A1, %C3%B3, etc.
         * - Removes _archivo.json, .json, _sync.txt, _oldsync.txt, .txt, .xml
         * - Replaces dashes and underscores with spaces
         * - Capitalizes words properly, keeping accents
         */
        fun cleanCategoryTitle(rawName: String): String {
            if (rawName.isBlank()) return ""
            var decoded = rawName
            try {
                decoded = URLDecoder.decode(rawName, "UTF-8")
                if (decoded.contains("%20") || decoded.contains("%C3")) {
                    decoded = URLDecoder.decode(decoded, "UTF-8")
                }
            } catch (_: Exception) {}

            decoded = stripKnownSuffix(decoded)
                .replace("-", " ")
                .replace("_", " ")
                .trim()

            val words = decoded.split(Regex("\\s+")).filter { it.isNotBlank() }
            return words.joinToString(" ") { word ->
                word.replaceFirstChar { char ->
                    if (char.isLowerCase()) char.titlecase(Locale.getDefault()) else char.toString()
                }
            }
        }

        fun normalizeGroupId(rawName: String): String {
            if (rawName.isBlank()) return ""
            var decoded = rawName
            try {
                decoded = URLDecoder.decode(rawName, "UTF-8")
            } catch (_: Exception) {}
            return stripKnownSuffix(decoded)
                .replace("-", " ")
                .replace("_", " ")
                .trim()
                .lowercase(Locale.getDefault())
        }

        val KNOWN_LANGUAGE_CODES = setOf(
            "en", "es", "fr", "de", "it", "pt", "ru", "zh", "ja", "ko", "ar",
            "nl", "pl", "tr", "uk", "sv", "no", "da", "fi", "cs", "el", "he",
            "hi", "id", "ro", "hu", "vi", "th", "ca", "eu", "gl", "bg", "hr",
            "sk", "sl", "et", "lv", "lt", "fa", "ur"
        )

        /**
         * Detecta el código de idioma ISO de 2 letras a partir del nombre del archivo de sincronización
         * (por ejemplo `_en.json`, `tech_en.json`, `_en_sync.txt` o `tech_en_sync.txt` -> "en") o del id del grupo.
         */
        fun extractGroupLanguage(syncFileName: String, groupId: String = ""): String? {
            var decoded = syncFileName.trim()
            try {
                decoded = URLDecoder.decode(decoded, "UTF-8")
            } catch (_: Exception) {}

            val base = stripKnownSuffix(decoded)
                .trim()
                .lowercase(Locale.US)

            if (base.isNotBlank()) {
                val suffixMatch = Regex("(?:^|.*_)([a-z]{2})$").find(base)
                val candidate = suffixMatch?.groupValues?.getOrNull(1)
                if (candidate != null && candidate in KNOWN_LANGUAGE_CODES) {
                    return candidate
                }
            }

            val cleanId = groupId.trim().lowercase(Locale.US)
            if (cleanId in KNOWN_LANGUAGE_CODES) {
                return cleanId
            }
            val idMatch = Regex("(?:^|.*[ _-])([a-z]{2})$").find(cleanId)
            val idCandidate = idMatch?.groupValues?.getOrNull(1)
            if (idCandidate != null && idCandidate in KNOWN_LANGUAGE_CODES) {
                return idCandidate
            }
            return null
        }

        fun getDomain(url: String): String {
            return try {
                val uri = java.net.URI(url)
                val host = uri.host ?: ""
                host.removePrefix("www.")
            } catch (_: Exception) {
                ""
            }
        }
    }

    /**
     * Safely constructs an OkHttp URL, encoding path segments to prevent spaces and invalid chars.
     */
    fun buildSafeUrl(baseUrl: String, relativePath: String): String {
        val cleanBase = if (baseUrl.endsWith("/")) baseUrl else "$baseUrl/"
        val encodedSegments = relativePath.split("/").joinToString("/") { segment ->
            if (segment.isBlank()) ""
            else {
                try {
                    val dec = URLDecoder.decode(segment, "UTF-8")
                    URLEncoder.encode(dec, "UTF-8").replace("+", "%20")
                } catch (_: Exception) {
                    segment.replace(" ", "%20")
                }
            }
        }
        return "$cleanBase$encodedSegments"
    }

    suspend fun getGroupList(baseUrl: String, user: String, pass: String): List<FeedGroup> = withContext(Dispatchers.IO) {
        val groupsMap = mutableMapOf<String, FeedGroup>()
        // Grupos visibles según grupos.txt, igual que en wdrss web: si el
        // archivo existe, solo se muestran los grupos que lista (más
        // Favoritos y Guardar, que van aparte). Si no existe o no se puede
        // leer, se muestran todos los descubiertos.
        var visibleGroupIds: Set<String>? = null

        try {
            coroutineScope {
                val gruposDeferred = async {
                    getFileContent(buildSafeUrl(baseUrl, "grupos.txt"), user, pass, bypassCache = true)
                }
                val pubPropfindDeferred = async {
                    discoverSyncFilesViaPropfind(baseUrl, user, pass, isPrivate = false)
                }
                val privPropfindDeferred = async {
                    discoverSyncFilesViaPropfind(buildSafeUrl(baseUrl, "private/"), user, pass, isPrivate = true)
                }

                val gruposContent = gruposDeferred.await()
                if (gruposContent != null) {
                    visibleGroupIds = gruposContent.lines()
                        .map { normalizeGroupId(it.trim()) }
                        .filter { it.isNotBlank() }
                        .toSet()
                }
                if (!gruposContent.isNullOrBlank()) {
                    val lines = gruposContent.lines().filter { it.isNotBlank() }
                    for (line in lines) {
                        val rawFile = line.trim()
                        val id = normalizeGroupId(rawFile)
                        val name = cleanCategoryTitle(rawFile)
                        val remoteBase = extractRemoteBaseName(rawFile).ifBlank { id }
                        if (id.isNotBlank() && id !in EXCLUDED_GROUP_NAMES) {
                            val jsonFileName = "${remoteBase}.json"
                            val sourceLang = extractGroupLanguage(rawFile, id)
                            groupsMap[id] = FeedGroup(
                                id = id,
                                name = name.ifBlank { id.uppercase(Locale.getDefault()) },
                                syncFileName = jsonFileName,
                                sourceLang = sourceLang,
                                remoteBaseName = remoteBase
                            )
                        }
                    }
                }

                val propfindGroups = pubPropfindDeferred.await() + privPropfindDeferred.await()
                for (pg in propfindGroups) {
                    val existing = groupsMap[pg.id]
                    if (existing == null) {
                        groupsMap[pg.id] = pg
                    } else if (pg.syncFileName.endsWith(".json", ignoreCase = true) && !existing.syncFileName.endsWith(".json", ignoreCase = true)) {
                        groupsMap[pg.id] = pg.copy(name = existing.name.ifBlank { pg.name })
                    } else if (existing.remoteBaseName.isBlank()) {
                        groupsMap[pg.id] = existing.copy(remoteBaseName = pg.remoteBaseName)
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error listing groups: ${e.message}", e)
        }

        val visible = visibleGroupIds
        if (visible != null) {
            groupsMap.keys.retainAll { it in visible || it == "favoritos" || it == "guardar" }
        }

        // Ensure essential groups always exist. Con grupos.txt presente no
        // se fuerzan los grupos por defecto: manda la selección de Ángel.
        val defaultGroups = if (visible != null) listOf(
            FeedGroup(id = "favoritos", name = "Favoritos", syncFileName = "favoritos_sync.txt", remoteBaseName = "favoritos"),
            FeedGroup(id = "guardar", name = "Guardar", syncFileName = "guardar_sync.txt", remoteBaseName = "guardar")
        ) else listOf(
            FeedGroup(id = "titulares", name = "Titulares", syncFileName = "titulares.json", remoteBaseName = "titulares"),
            FeedGroup(id = "general", name = "General", syncFileName = "general.json", remoteBaseName = "general"),
            FeedGroup(id = "tecnologia", name = "Tecnología", syncFileName = "tecnologia.json", remoteBaseName = "tecnologia"),
            FeedGroup(id = "noticias", name = "Noticias", syncFileName = "noticias.json", remoteBaseName = "noticias"),
            FeedGroup(id = "favoritos", name = "Favoritos", syncFileName = "favoritos_sync.txt", remoteBaseName = "favoritos"),
            FeedGroup(id = "guardar", name = "Guardar", syncFileName = "guardar_sync.txt", remoteBaseName = "guardar")
        )

        for (dg in defaultGroups) {
            if (!groupsMap.containsKey(dg.id)) {
                groupsMap[dg.id] = dg
            }
        }

        // Always put 'titulares' at top if present, then alphabetical
        groupsMap.values.toList().sortedWith(compareBy({ it.id != "titulares" }, { it.name }))
    }

    /**
     * «Editar grupo» de wdrss web: todos los grupos disponibles en el
     * servidor (públicos y privados), marcados los que figuran en
     * grupos.txt y por tanto se ven en la pantalla principal.
     */
    suspend fun getManageableGroups(baseUrl: String, user: String, pass: String): List<GroupVisibility> = withContext(Dispatchers.IO) {
        val gruposContent = getFileContent(buildSafeUrl(baseUrl, "grupos.txt"), user, pass, bypassCache = true)
        val visibleLines = gruposContent?.lines()?.map { it.trim() }?.filter { it.isNotBlank() } ?: emptyList()
        val visibleIds = visibleLines.map { normalizeGroupId(it) }.filter { it.isNotBlank() }.toSet()

        val discovered = coroutineScope {
            val pub = async { discoverSyncFilesViaPropfind(baseUrl, user, pass, isPrivate = false) }
            val priv = async { discoverSyncFilesViaPropfind(buildSafeUrl(baseUrl, "private/"), user, pass, isPrivate = true) }
            pub.await() + priv.await()
        }

        val byKey = linkedMapOf<String, GroupVisibility>()
        for (group in discovered) {
            val remoteBase = group.remoteBaseName.ifBlank { extractRemoteBaseName(group.syncFileName) }.ifBlank { group.id }
            // La línea de grupos.txt en wdrss web es el nombre _sync.txt.
            val line = visibleLines.firstOrNull { normalizeGroupId(it) == group.id }
                ?: "${remoteBase}_sync.txt"
            byKey["${group.id}|${group.isPrivate}"] = GroupVisibility(
                group = group,
                gruposFileLine = line,
                isVisible = group.id in visibleIds
            )
        }
        // Grupos listados en grupos.txt que el PROPFIND no ha descubierto:
        // se ofrecen igualmente, marcados, para no perderlos al guardar.
        for (line in visibleLines) {
            val id = normalizeGroupId(line)
            if (id.isBlank() || id in EXCLUDED_GROUP_NAMES) continue
            if (byKey.keys.none { it.startsWith("$id|") }) {
                val remoteBase = extractRemoteBaseName(line).ifBlank { id }
                byKey["$id|false"] = GroupVisibility(
                    group = FeedGroup(
                        id = id,
                        name = cleanCategoryTitle(line).ifBlank { id.uppercase(Locale.getDefault()) },
                        syncFileName = "${remoteBase}.json",
                        sourceLang = extractGroupLanguage(line, id),
                        remoteBaseName = remoteBase
                    ),
                    gruposFileLine = line,
                    isVisible = true
                )
            }
        }
        byKey.values.sortedWith(compareBy({ it.group.isPrivate }, { it.group.name.lowercase(Locale.getDefault()) }))
    }

    /** Guarda la selección de «Editar grupo» en grupos.txt, como wdrss web. */
    suspend fun saveVisibleGroups(baseUrl: String, user: String, pass: String, gruposFileLines: List<String>): Boolean = withContext(Dispatchers.IO) {
        try {
            val content = gruposFileLines.map { it.trim() }.filter { it.isNotBlank() }.distinct()
                .joinToString("\n", postfix = if (gruposFileLines.isEmpty()) "" else "\n")
            putFileContent(buildSafeUrl(baseUrl, "grupos.txt"), user, pass, content, "text/plain; charset=utf-8")
        } catch (_: Exception) {
            false
        }
    }

    private fun resolveRemoteBase(group: FeedGroup): String {
        val candidate = group.remoteBaseName.ifBlank { extractRemoteBaseName(group.syncFileName) }
        return candidate.ifBlank { group.id }
    }

    /**
     * Two-stage JSON-first downloader (matching SPA loadGroupArticles):
     * 1. Try <base><group>.json using HTTP ETag/304 conditional cache + local disk copy.
     * 2. Fallback to <base><group>_sync.txt via CSV (if JSON not yet generated).
     * 3. Fallback to offline local JSON or CSV cache when offline.
     */
    suspend fun downloadGroupArticles(
        context: Context,
        baseUrl: String,
        user: String,
        pass: String,
        group: FeedGroup
    ): List<Article> = withContext(Dispatchers.IO) {
        val remoteBase = resolveRemoteBase(group)
        val prefix = if (group.isPrivate) "private/" else ""
        val jsonFileName = "${remoteBase}.json"
        val csvFileName = "${remoteBase}_sync.txt"

        var parsedArticles: List<Article>? = null

        if (baseUrl.isNotBlank()) {
            // 1. JSON-first (streamed to disk + JsonReader to minimize peak heap)
            try {
                val jsonUrl = buildSafeUrl(baseUrl, "$prefix$jsonFileName")
                val parsed = fetchAndCacheGroupJson(
                    context = context,
                    url = jsonUrl,
                    user = user,
                    pass = pass,
                    localFilename = jsonFileName,
                    groupId = group.id,
                    isArchived = false
                )
                if (!parsed.isNullOrEmpty()) {
                    parsedArticles = parsed
                }
            } catch (e: Exception) {
                Log.w(TAG, "JSON fetch failed for ${group.id}: ${e.message}")
            }

            // 2. Fallback to _sync.txt if .json missing/empty
            if (parsedArticles == null) {
                try {
                    val csvUrl = buildSafeUrl(baseUrl, "$prefix$csvFileName")
                    val csvContent = getFileContent(csvUrl, user, pass, bypassCache = false)
                    if (!csvContent.isNullOrBlank()) {
                        saveFileToLocalStorage(context, csvFileName, csvContent)
                        parsedArticles = parseSyncCsv(csvContent, group.id)
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "CSV fallback failed for ${group.id}: ${e.message}")
                }
            }
        }

        // 3. Offline local storage fallback (streamed JSON first, then CSV)
        if (parsedArticles == null) {
            val parsedLocalJson = parseLocalJsonFileIfExists(context, jsonFileName, group.id, isArchived = false)
            if (!parsedLocalJson.isNullOrEmpty()) {
                parsedArticles = parsedLocalJson
            }
            if (parsedArticles == null) {
                val localCsv = readFileFromLocalStorage(context, csvFileName)
                if (!localCsv.isNullOrBlank()) {
                    parsedArticles = parseSyncCsv(localCsv, group.id)
                }
            }
        }

        // Refresh feeds definition (<name>.txt) opportunistically
        if (baseUrl.isNotBlank()) {
            try {
                val txtFileName = "${remoteBase}.txt"
                val txtFileUrl = buildSafeUrl(baseUrl, "$prefix$txtFileName")
                val txtContent = getFileContent(txtFileUrl, user, pass, bypassCache = false)
                if (!txtContent.isNullOrBlank()) {
                    saveFileToLocalStorage(context, txtFileName, txtContent)
                }
            } catch (_: Exception) {}
        }

        val dedup = LinkedHashMap<String, Article>()
        (parsedArticles ?: emptyList()).forEach { art ->
            if (art.link.isNotBlank() && !dedup.containsKey(art.link)) {
                dedup[art.link] = art
            }
        }
        dedup.values.sortedByDescending { it.timestamp }
    }

    /**
     * Lazy historical archive loader (matching SPA loadArchiveOnce):
     * Loads <group>_archivo.json (or falls back to <group>_oldsync.txt).
     */
    suspend fun downloadGroupArchiveArticles(
        context: Context,
        baseUrl: String,
        user: String,
        pass: String,
        group: FeedGroup
    ): List<Article> = withContext(Dispatchers.IO) {
        val remoteBase = resolveRemoteBase(group)
        val prefix = if (group.isPrivate) "private/" else ""
        val archiveJsonName = "${remoteBase}_archivo.json"
        val archiveCsvName = "${remoteBase}_oldsync.txt"

        var parsedArticles: List<Article>? = null

        if (baseUrl.isNotBlank()) {
            try {
                val jsonUrl = buildSafeUrl(baseUrl, "$prefix$archiveJsonName")
                val parsed = fetchAndCacheGroupJson(
                    context = context,
                    url = jsonUrl,
                    user = user,
                    pass = pass,
                    localFilename = archiveJsonName,
                    groupId = group.id,
                    isArchived = true
                )
                if (!parsed.isNullOrEmpty()) {
                    parsedArticles = parsed
                }
            } catch (e: Exception) {
                Log.w(TAG, "Archive JSON fetch failed for ${group.id}: ${e.message}")
            }

            if (parsedArticles == null) {
                try {
                    val csvUrl = buildSafeUrl(baseUrl, "$prefix$archiveCsvName")
                    val csvContent = getFileContent(csvUrl, user, pass, bypassCache = false)
                    if (!csvContent.isNullOrBlank()) {
                        saveFileToLocalStorage(context, archiveCsvName, csvContent)
                        parsedArticles = parseSyncCsv(csvContent, group.id).map { it.copy(isArchived = true) }
                    }
                } catch (_: Exception) {}
            }
        }

        if (parsedArticles == null) {
            val parsedLocalJson = parseLocalJsonFileIfExists(context, archiveJsonName, group.id, isArchived = true)
            if (!parsedLocalJson.isNullOrEmpty()) {
                parsedArticles = parsedLocalJson
            }
            if (parsedArticles == null) {
                val localCsv = readFileFromLocalStorage(context, archiveCsvName)
                if (!localCsv.isNullOrBlank()) {
                    parsedArticles = parseSyncCsv(localCsv, group.id).map { it.copy(isArchived = true) }
                }
            }
        }

        val dedup = LinkedHashMap<String, Article>()
        (parsedArticles ?: emptyList()).forEach { art ->
            if (art.link.isNotBlank() && !dedup.containsKey(art.link)) {
                dedup[art.link] = art
            }
        }
        dedup.values.sortedByDescending { it.timestamp }
    }

    /**
     * Downloads _read.txt to get the set of article hashes already read on server.
     */
    suspend fun downloadReadHashes(baseUrl: String, user: String, pass: String): Set<String> = withContext(Dispatchers.IO) {
        try {
            val url = buildSafeUrl(baseUrl, "_read.txt")
            val content = getFileContent(url, user, pass)
            if (!content.isNullOrBlank()) {
                return@withContext content.lines().map { it.trim() }.filter { it.isNotBlank() }.toSet()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Could not fetch _read.txt: ${e.message}")
        }
        emptySet()
    }

    /**
     * Uploads seen article hash to _read.txt on the WebDAV server.
     */
    suspend fun uploadReadHash(baseUrl: String, user: String, pass: String, hash: String): Boolean =
        uploadReadHashesBatch(baseUrl, user, pass, listOf(hash))

    suspend fun uploadReadHashesBatch(baseUrl: String, user: String, pass: String, hashes: List<String>): Boolean = withContext(Dispatchers.IO) {
        val cleanHashes = hashes.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        if (cleanHashes.isEmpty() || baseUrl.isBlank()) return@withContext false
        readFileMutex.withLock {
            try {
                val url = buildSafeUrl(baseUrl, "_read.txt")
                val current = getFileContent(url, user, pass) ?: ""
                val existingLines = current.lineSequence().map { it.trim() }.filter { it.isNotBlank() }.toSet()
                val missing = cleanHashes.filterNot { existingLines.contains(it) }
                if (missing.isEmpty()) return@withLock true
                val toAppend = missing.joinToString("\n")
                val updated = if (current.isBlank()) "$toAppend\n" else "${current.trimEnd()}\n$toAppend\n"
                putFileContent(url, user, pass, updated, "text/plain; charset=utf-8")
            } catch (e: Exception) {
                Log.e(TAG, "Error uploading read hashes: ${e.message}")
                false
            }
        }
    }

    /**
     * Uploads seen article to leido_sync.txt on WebDAV server (matching SPA web app saveToLeido).
     */
    suspend fun uploadLeidoArticle(baseUrl: String, user: String, pass: String, article: Article): Boolean = withContext(Dispatchers.IO) {
        try {
            val url = buildSafeUrl(baseUrl, "leido_sync.txt")
            val current = getFileContent(url, user, pass) ?: ""
            val t = article.title.replace("\"", "\"\"")
            val d = article.description.replace("\"", "\"\"").replace("\n", " ")
            val l = article.link
            val p = article.pubDate
            val im = article.image
            val s = article.sourceTitle.replace("\"", "\"\"")
            val si = article.sourceImage
            val line = "\"$t\"$CSV_SEPARATOR\"$d\"$CSV_SEPARATOR\"$l\"$CSV_SEPARATOR\"$p\"$CSV_SEPARATOR\"$im\"$CSV_SEPARATOR\"$s\"$CSV_SEPARATOR\"$si\""

            val updated = if (current.isBlank()) line else "$line\n$current"
            return@withContext putFileContent(url, user, pass, updated, "text/plain; charset=utf-8")
        } catch (e: Exception) {
            Log.e(TAG, "Error uploading to leido_sync.txt: ${e.message}")
            false
        }
    }

    suspend fun appendToSpecialFile(
        baseUrl: String,
        user: String,
        pass: String,
        fileName: String,
        article: Article
    ): Boolean = withContext(Dispatchers.IO) {
        val fileUrl = buildSafeUrl(baseUrl, fileName)
        val existing = getFileContent(fileUrl, user, pass) ?: ""
        val t = article.title.replace("\"", "\"\"")
        val d = (article.aiSummary ?: article.description).replace("\"", "\"\"").replace("\n", " ")
        val l = article.link
        val p = article.pubDate
        val im = article.image
        val s = article.sourceTitle.replace("\"", "\"\"")
        val si = article.sourceImage
        val line = "\"$t\"$CSV_SEPARATOR\"$d\"$CSV_SEPARATOR\"$l\"$CSV_SEPARATOR\"$p\"$CSV_SEPARATOR\"$im\"$CSV_SEPARATOR\"$s\"$CSV_SEPARATOR\"$si\""

        val newContent = if (existing.isNotBlank()) "$line\n$existing" else line
        putFileContent(fileUrl, user, pass, newContent, "text/plain; charset=utf-8")
    }

    /**
     * Archives previous <group>.json articles into <group>_archivo.json (cap 5000),
     * saves <group>.json (cap 1000) + local JSON copy, and generates/uploads <group>.xml (RSS 2.0).
     */
    suspend fun archiveAndUploadGroupJsonAndXml(
        context: Context? = null,
        baseUrl: String,
        user: String,
        pass: String,
        groupName: String,
        articles: List<Article>,
        isPrivate: Boolean = false
    ): Boolean = withContext(Dispatchers.IO) {
        if (baseUrl.isBlank() || articles.isEmpty()) return@withContext false
        try {
            val remoteBase = extractRemoteBaseName(groupName).ifBlank { normalizeGroupId(groupName) }
            val prefix = if (isPrivate) "private/" else ""
            val groupStub = FeedGroup(
                id = normalizeGroupId(groupName),
                name = cleanCategoryTitle(groupName),
                isPrivate = isPrivate,
                syncFileName = "${remoteBase}.json",
                remoteBaseName = remoteBase
            )

            // 1. Archive previous recent articles into <group>_archivo.json
            if (context != null) {
                try {
                    val previous = downloadGroupArticles(context, baseUrl, user, pass, groupStub)
                    if (previous.isNotEmpty()) {
                        val archive = downloadGroupArchiveArticles(context, baseUrl, user, pass, groupStub)
                        val merged = LinkedHashMap<String, Article>()
                        for (a in previous) {
                            if (a.link.isNotBlank() && !merged.containsKey(a.link)) merged[a.link] = a
                        }
                        for (a in archive) {
                            if (a.link.isNotBlank() && !merged.containsKey(a.link)) merged[a.link] = a
                        }
                        val archiveJson = serializeGroupJson(merged.values.toList(), MAX_JSON_ARCHIVE_ENTRIES)
                        val archiveUrl = buildSafeUrl(baseUrl, "$prefix${remoteBase}_archivo.json")
                        if (putFileContent(archiveUrl, user, pass, archiveJson, "application/json; charset=utf-8")) {
                            saveFileToLocalStorage(context, "${remoteBase}_archivo.json", archiveJson)
                        }
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "Non-fatal error archiving previous JSON for $remoteBase: ${e.message}")
                }
            }

            // 2. Upload <group>.json
            val recentJson = serializeGroupJson(articles, MAX_JSON_RECENT_ENTRIES)
            if (context != null) {
                saveFileToLocalStorage(context, "${remoteBase}.json", recentJson)
            }
            val jsonUrl = buildSafeUrl(baseUrl, "$prefix${remoteBase}.json")
            val jsonOk = putFileContent(jsonUrl, user, pass, recentJson, "application/json; charset=utf-8")

            // 3. Upload <group>.xml (RSS 2.0)
            val rssXml = generateRssXml(articles, cleanCategoryTitle(remoteBase), jsonUrl)
            val xmlUrl = buildSafeUrl(baseUrl, "$prefix${remoteBase}.xml")
            putFileContent(xmlUrl, user, pass, rssXml, "application/rss+xml; charset=utf-8")

            jsonOk
        } catch (e: Exception) {
            Log.e(TAG, "Error uploading JSON/XML for $groupName: ${e.message}", e)
            false
        }
    }

    suspend fun uploadGroupArticlesToWebDav(
        baseUrl: String,
        user: String,
        pass: String,
        groupName: String,
        articles: List<Article>,
        context: Context? = null,
        isPrivate: Boolean = false
    ): Boolean = archiveAndUploadGroupJsonAndXml(
        context = context,
        baseUrl = baseUrl,
        user = user,
        pass = pass,
        groupName = groupName,
        articles = articles,
        isPrivate = isPrivate
    )

    suspend fun markReadAndArchiveOnWebDav(
        context: Context,
        baseUrl: String,
        user: String,
        pass: String,
        group: FeedGroup,
        article: Article
    ): Boolean = withContext(Dispatchers.IO) {
        if (baseUrl.isBlank() || article.link.isBlank()) return@withContext false
        try {
            uploadReadHash(baseUrl, user, pass, article.hash)
            val remoteBase = resolveRemoteBase(group)
            val prefix = if (group.isPrivate) "private/" else ""

            coroutineScope {
                val recentDeferred = async { downloadGroupArticles(context, baseUrl, user, pass, group) }
                val archiveDeferred = async { downloadGroupArchiveArticles(context, baseUrl, user, pass, group) }
                val recent = recentDeferred.await()
                val archive = archiveDeferred.await()

                val mergedArchive = LinkedHashMap<String, Article>()
                mergedArchive[article.link] = article.copy(isArchived = true, isRead = true)
                for (a in archive) {
                    if (a.link.isNotBlank() && !mergedArchive.containsKey(a.link)) {
                        mergedArchive[a.link] = a
                    }
                }
                val archiveJson = serializeGroupJson(mergedArchive.values.toList(), MAX_JSON_ARCHIVE_ENTRIES)
                val recentFiltered = recent.filterNot { it.link == article.link }
                val recentJson = serializeGroupJson(recentFiltered, MAX_JSON_RECENT_ENTRIES)

                saveFileToLocalStorage(context, "${remoteBase}_archivo.json", archiveJson)
                saveFileToLocalStorage(context, "${remoteBase}.json", recentJson)

                val archiveOk = async {
                    putFileContent(
                        buildSafeUrl(baseUrl, "$prefix${remoteBase}_archivo.json"),
                        user,
                        pass,
                        archiveJson,
                        "application/json; charset=utf-8"
                    )
                }
                val recentOk = async {
                    putFileContent(
                        buildSafeUrl(baseUrl, "$prefix${remoteBase}.json"),
                        user,
                        pass,
                        recentJson,
                        "application/json; charset=utf-8"
                    )
                }
                archiveOk.await() && recentOk.await()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Error archiving article on WebDAV: ${e.message}")
            false
        }
    }

    suspend fun removeLinksFromGroupRemoteFiles(
        context: Context,
        baseUrl: String,
        user: String,
        pass: String,
        group: FeedGroup,
        linksToRemove: Set<String>
    ): Boolean = withContext(Dispatchers.IO) {
        if (baseUrl.isBlank() || linksToRemove.isEmpty()) return@withContext false
        try {
            val remoteBase = resolveRemoteBase(group)
            val prefix = if (group.isPrivate) "private/" else ""
            val recent = downloadGroupArticles(context, baseUrl, user, pass, group)
                .filterNot { it.link in linksToRemove }
            val archive = downloadGroupArchiveArticles(context, baseUrl, user, pass, group)
                .filterNot { it.link in linksToRemove }

            val recentJson = serializeGroupJson(recent, MAX_JSON_RECENT_ENTRIES)
            val archiveJson = serializeGroupJson(archive, MAX_JSON_ARCHIVE_ENTRIES)
            saveFileToLocalStorage(context, "${remoteBase}.json", recentJson)
            saveFileToLocalStorage(context, "${remoteBase}_archivo.json", archiveJson)

            val rOk = putFileContent(buildSafeUrl(baseUrl, "$prefix${remoteBase}.json"), user, pass, recentJson, "application/json; charset=utf-8")
            val aOk = putFileContent(buildSafeUrl(baseUrl, "$prefix${remoteBase}_archivo.json"), user, pass, archiveJson, "application/json; charset=utf-8")
            rOk || aOk
        } catch (e: Exception) {
            Log.w(TAG, "Error removing links from WebDAV JSON: ${e.message}")
            false
        }
    }

    suspend fun getFeedsForGroup(
        baseUrl: String,
        user: String,
        pass: String,
        groupName: String
    ): List<RssFeed> = withContext(Dispatchers.IO) {
        val fileUrl = buildSafeUrl(baseUrl, "$groupName.txt")
        val content = getFileContent(fileUrl, user, pass) ?: return@withContext emptyList()
        val feeds = mutableListOf<RssFeed>()
        content.lines().forEach { line ->
            if (line.isNotBlank()) {
                val parts = line.split(",")
                if (parts.size >= 2) {
                    val name = parts[0].trim()
                    val url = parts.drop(1).joinToString(",").trim()
                    if (url.isNotBlank()) feeds.add(RssFeed(name, url))
                }
            }
        }
        feeds
    }

    suspend fun saveFeedsForGroup(
        baseUrl: String,
        user: String,
        pass: String,
        groupName: String,
        feeds: List<RssFeed>
    ): Boolean = withContext(Dispatchers.IO) {
        val fileUrl = buildSafeUrl(baseUrl, "$groupName.txt")
        val content = feeds.joinToString("\n") { "${it.name}, ${it.url}" }
        putFileContent(fileUrl, user, pass, content, "text/plain; charset=utf-8")
    }

    suspend fun getFilterKeywords(baseUrl: String, user: String, pass: String): List<String> = withContext(Dispatchers.IO) {
        try {
            val fileUrl = buildSafeUrl(baseUrl, "filtro.txt")
            val content = getFileContent(fileUrl, user, pass) ?: return@withContext emptyList()
            content.split(CSV_SEPARATOR).map { it.trim() }.filter { it.isNotBlank() }
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun saveFilterKeywords(baseUrl: String, user: String, pass: String, keywords: List<String>): Boolean = withContext(Dispatchers.IO) {
        try {
            val fileUrl = buildSafeUrl(baseUrl, "filtro.txt")
            val content = keywords.filter { it.isNotBlank() }.joinToString(CSV_SEPARATOR)
            putFileContent(fileUrl, user, pass, content, "text/plain; charset=utf-8")
        } catch (_: Exception) {
            false
        }
    }

    private fun buildProxyUrl(proxyBase: String, targetUrl: String): String {
        val clean = proxyBase.trim()
        val encoded = URLEncoder.encode(targetUrl, "UTF-8")
        return when {
            clean.endsWith("=") -> "$clean$encoded"
            clean.endsWith("?") -> "${clean}url=$encoded"
            clean.contains("?") -> "$clean&url=$encoded"
            else -> "$clean?url=$encoded"
        }
    }

    suspend fun fetchArticleHtmlThroughProxy(proxyUrl: String, articleUrl: String): String = withContext(Dispatchers.IO) {
        if (articleUrl.isBlank()) return@withContext ""

        // Try direct fetch first with realistic modern Android browser headers
        // In Android, direct HTTPS requests have NO CORS restrictions and take 150-300ms
        try {
            val directReq = Request.Builder()
                .url(articleUrl)
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 14; Pixel 8 Build/UQ1A.240205.004) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.6613.127 Mobile Safari/537.36")
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,image/avif,image/webp,*/*;q=0.8")
                .header("Accept-Language", "es-ES,es;q=0.9,en;q=0.8")
                .header("Sec-Ch-Ua", "\"Chromium\";v=\"128\", \"Not;A=Brand\";v=\"24\", \"Google Chrome\";v=\"128\"")
                .header("Sec-Ch-Ua-Mobile", "?1")
                .header("Sec-Ch-Ua-Platform", "\"Android\"")
                .build()

            articleFetchClient.newCall(directReq).execute().use { res ->
                if (res.isSuccessful) {
                    val body = res.body?.string() ?: ""
                    if (body.isNotBlank() && (body.contains("<html", ignoreCase = true) || body.contains("<article", ignoreCase = true) || body.contains("<body", ignoreCase = true) || body.contains("<div", ignoreCase = true) || body.contains("<p>", ignoreCase = true))) {
                        return@withContext body
                    }
                }
            }
        } catch (de: Exception) {
            Log.d(TAG, "Direct fetch failed (${de.message}), proceeding to proxies...")
        }

        // Build list of proxy endpoints (user configured, AllOrigins, CORS proxy, and local)
        val candidates = mutableListOf<String>()
        if (proxyUrl.isNotBlank()) {
            candidates.add(proxyUrl.trim())
        }
        // AllOrigins (as requested by user)
        candidates.add("https://api.allorigins.win/raw?url=")
        candidates.add("https://api.allorigins.win/get?url=")
        // CORS Proxy & CodeTabs
        candidates.add("https://corsproxy.io/?")
        candidates.add("https://api.codetabs.com/v1/proxy?quest=")
        // Local network proxy
        candidates.add("http://192.168.1.116:94/raw?url=")
        candidates.add("http://192.168.1.116:94/get?url=")

        val distinctCandidates = candidates.distinct()

        for (candidate in distinctCandidates) {
            try {
                val fullUrl = buildProxyUrl(candidate, articleUrl)
                val request = Request.Builder()
                    .url(fullUrl)
                    .header("User-Agent", "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Mobile Safari/537.36")
                    .header("Accept", "text/html,application/xhtml+xml,application/json,*/*")
                    .build()

                articleFetchClient.newCall(request).execute().use { response ->
                    if (response.isSuccessful) {
                        val body = response.body?.string() ?: ""
                        if (body.startsWith("{") && (body.contains("\"contents\"") || body.contains("\"body\""))) {
                            try {
                                val json = org.json.JSONObject(body)
                                val contents = json.optString("contents").ifBlank { json.optString("body") }
                                if (contents.isNotBlank() && (contents.contains("<") || contents.length > 50)) {
                                    return@withContext contents
                                }
                            } catch (_: Exception) {}
                        }
                        if (body.isNotBlank() && (body.contains("<html", ignoreCase = true) || body.contains("<article", ignoreCase = true) || body.contains("<body", ignoreCase = true) || body.contains("<div", ignoreCase = true) || body.contains("<p>", ignoreCase = true))) {
                            return@withContext body
                        }
                    }
                }
            } catch (e: Exception) {
                Log.d(TAG, "Proxy candidate $candidate failed: ${e.message}")
            }
        }

        ""
    }

    suspend fun getFileContent(
        url: String,
        user: String,
        pass: String,
        bypassCache: Boolean = true
    ): String? = withContext(Dispatchers.IO) {
        try {
            val requestBuilder = Request.Builder().url(url)
            if (bypassCache) {
                requestBuilder.cacheControl(CacheControl.FORCE_NETWORK)
            }
            if (user.isNotBlank() && pass.isNotBlank()) {
                requestBuilder.header("Authorization", Credentials.basic(user, pass))
            }
            client.newCall(requestBuilder.build()).execute().use { response ->
                if (response.isSuccessful) {
                    return@withContext response.body?.string()
                } else {
                    Log.w(TAG, "GET $url returned ${response.code}")
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to GET $url: ${e.message}")
        }
        null
    }

    suspend fun headFileInfo(url: String, user: String, pass: String): Pair<Long?, Long?>? = withContext(Dispatchers.IO) {
        try {
            val requestBuilder = Request.Builder()
                .url(url)
                .head()
                .cacheControl(CacheControl.FORCE_NETWORK)
            if (user.isNotBlank() && pass.isNotBlank()) {
                requestBuilder.header("Authorization", Credentials.basic(user, pass))
            }
            client.newCall(requestBuilder.build()).execute().use { response ->
                if (!response.isSuccessful) return@withContext null
                val lmHeader = response.header("Last-Modified")
                val clHeader = response.header("Content-Length")
                val lmMillis = lmHeader?.let { parsePubDate(it) }?.takeIf { it > 0L }
                val lenBytes = clHeader?.toLongOrNull()
                Pair(lmMillis, lenBytes)
            }
        } catch (e: Exception) {
            null
        }
    }

    suspend fun fetchGroupStatusInfo(
        baseUrl: String,
        user: String,
        pass: String,
        group: FeedGroup,
        loadedCount: Int,
        unreadCount: Int,
        pendingArchive: Boolean
    ): GroupStatusInfo = withContext(Dispatchers.IO) {
        if (baseUrl.isBlank()) {
            return@withContext GroupStatusInfo(
                groupName = group.name,
                loadedCount = loadedCount,
                unreadCount = unreadCount,
                pendingArchive = pendingArchive
            )
        }
        val remoteBase = resolveRemoteBase(group)
        val prefix = if (group.isPrivate) "private/" else ""
        val jsonUrl = buildSafeUrl(baseUrl, "$prefix${remoteBase}.json")
        val archiveUrl = buildSafeUrl(baseUrl, "$prefix${remoteBase}_archivo.json")
        val dropboxUrl = buildDropboxArticulosUrl(baseUrl)

        coroutineScope {
            val jsonHead = async { headFileInfo(jsonUrl, user, pass) }
            val archiveHead = async { headFileInfo(archiveUrl, user, pass) }
            val dropboxHead = async { headFileInfo(dropboxUrl, user, pass) }

            val j = jsonHead.await()
            val a = archiveHead.await()
            val d = dropboxHead.await()

            GroupStatusInfo(
                groupName = group.name.ifBlank { group.id },
                jsonLastModified = j?.first,
                jsonSizeBytes = j?.second,
                archiveLastModified = a?.first,
                archiveSizeBytes = a?.second,
                loadedCount = loadedCount,
                unreadCount = unreadCount,
                pendingArchive = pendingArchive,
                dropboxLastModified = d?.first,
                dropboxSizeBytes = d?.second
            )
        }
    }

    fun buildDropboxArticulosUrl(baseUrl: String): String {
        return try {
            val uri = URI(baseUrl)
            "${uri.scheme}://${uri.authority}/media/dropbox/apps/wdrss/articulos.txt"
        } catch (_: Exception) {
            buildSafeUrl(baseUrl, "/media/dropbox/apps/wdrss/articulos.txt")
        }
    }

    suspend fun appendToDropboxArticulos(
        baseUrl: String,
        user: String,
        pass: String,
        title: String,
        cleanText: String
    ): Result<Boolean> = withContext(Dispatchers.IO) {
        try {
            val trimmedText = cleanText.trim()
            if (trimmedText.isBlank()) {
                return@withContext Result.failure(Exception("Readability no devolvió texto"))
            }
            val url = buildDropboxArticulosUrl(baseUrl)
            val block = buildString {
                if (title.isNotBlank()) append(title.trim()).append("\n\n")
                append(trimmedText).append("\n")
            }

            val reqGet = Request.Builder()
                .url(url)
                .cacheControl(CacheControl.FORCE_NETWORK)
                .apply {
                    if (user.isNotBlank() && pass.isNotBlank()) {
                        header("Authorization", Credentials.basic(user, pass))
                    }
                }.build()

            var existing = ""
            var statusCode = 0
            client.newCall(reqGet).execute().use { res ->
                statusCode = res.code
                if (res.isSuccessful) {
                    existing = res.body?.string() ?: ""
                } else if (res.code != 404) {
                    return@withContext Result.failure(Exception("Error leyendo articulos.txt: HTTP ${res.code}"))
                }
            }

            // Create WebDAV collections on 404 (ignoring 405 already exists)
            if (statusCode == 404) {
                val uri = URI(url)
                val origin = "${uri.scheme}://${uri.authority}"
                val parts = uri.path.split("/").filter { it.isNotBlank() }
                var pathAcc = ""
                for (i in 0 until (parts.size - 1)) {
                    pathAcc += "/${parts[i]}"
                    try {
                        val mkReq = Request.Builder()
                            .url("$origin$pathAcc/")
                            .method("MKCOL", null)
                            .apply {
                                if (user.isNotBlank() && pass.isNotBlank()) {
                                    header("Authorization", Credentials.basic(user, pass))
                                }
                            }.build()
                        client.newCall(mkReq).execute().close()
                    } catch (_: Exception) {}
                }
            }

            val separator = when {
                existing.isEmpty() -> ""
                existing.endsWith("\n") -> "\n"
                else -> "\n\n"
            }
            val updated = existing + separator + block
            val ok = putFileContent(url, user, pass, updated, "text/plain; charset=utf-8")
            if (ok) Result.success(true) else Result.failure(Exception("Error guardando articulos.txt"))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun downloadRelevantesJson(baseUrl: String, user: String, pass: String): List<KeywordRelevance> = withContext(Dispatchers.IO) {
        if (baseUrl.isBlank()) return@withContext emptyList()
        try {
            val url = buildSafeUrl(baseUrl, "relevantes.json")
            val content = getFileContent(url, user, pass, bypassCache = true) ?: return@withContext emptyList()
            val arr = JSONArray(content)
            val list = ArrayList<KeywordRelevance>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val word = obj.optString("word", "").trim()
                val norm = obj.optString("norm", "").ifBlank { normalizeKeywordText(word) }
                val count = obj.optInt("count", 1)
                if (norm.isNotBlank()) {
                    list.add(KeywordRelevance(word = word.ifBlank { norm }, norm = norm, count = count))
                }
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun registerArticleKeywordsToWebDav(
        baseUrl: String,
        user: String,
        pass: String,
        articleTitle: String
    ): List<KeywordRelevance> = withContext(Dispatchers.IO) {
        if (baseUrl.isBlank() || articleTitle.isBlank()) return@withContext emptyList()
        val top = analyzeKeywords(articleTitle)
        if (top.isEmpty()) return@withContext emptyList()

        relevantesMutex.withLock {
            val current = downloadRelevantesJson(baseUrl, user, pass)
            val kwMap = LinkedHashMap<String, KeywordRelevance>()
            current.forEach { item -> kwMap[item.norm] = item }
            top.forEach { kw ->
                val ex = kwMap[kw.norm]
                if (ex != null) {
                    val updatedWord = if (CAPITAL_START_REGEX.containsMatchIn(kw.word)) kw.word else ex.word
                    kwMap[kw.norm] = ex.copy(word = updatedWord, count = ex.count + 1)
                } else {
                    kwMap[kw.norm] = KeywordRelevance(word = kw.word, norm = kw.norm, count = 1)
                }
            }
            val updatedList = kwMap.values.sortedByDescending { it.count }
            val arr = JSONArray()
            updatedList.forEach { item ->
                arr.put(JSONObject().apply {
                    put("word", item.word)
                    put("norm", item.norm)
                    put("count", item.count)
                })
            }
            val url = buildSafeUrl(baseUrl, "relevantes.json")
            putFileContent(url, user, pass, arr.toString(2), "application/json; charset=utf-8")
            updatedList
        }
    }

    suspend fun putFileContent(
        url: String,
        user: String,
        pass: String,
        content: String,
        contentType: String
    ): Boolean = withContext(Dispatchers.IO) {
        try {
            val body = content.toRequestBody(contentType.toMediaType())
            val requestBuilder = Request.Builder()
                .url(url)
                .put(body)

            if (user.isNotBlank() && pass.isNotBlank()) {
                requestBuilder.header("Authorization", Credentials.basic(user, pass))
            }
            client.newCall(requestBuilder.build()).execute().use { response ->
                return@withContext response.isSuccessful
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to PUT $url: ${e.message}")
            false
        }
    }

    private suspend fun discoverSyncFilesViaPropfind(
        targetUrl: String,
        user: String,
        pass: String,
        isPrivate: Boolean = false
    ): List<FeedGroup> = withContext(Dispatchers.IO) {
        val resultMap = linkedMapOf<String, FeedGroup>()
        try {
            val safeTargetUrl = buildSafeUrl(targetUrl, "")
            val requestBuilder = Request.Builder()
                .url(safeTargetUrl)
                .method("PROPFIND", "<d:propfind xmlns:d='DAV:'><d:prop><d:displayname/></d:prop></d:propfind>".toRequestBody("application/xml".toMediaType()))
                .header("Depth", "1")
                .cacheControl(CacheControl.FORCE_NETWORK)

            if (user.isNotBlank() && pass.isNotBlank()) {
                requestBuilder.header("Authorization", Credentials.basic(user, pass))
            }

            client.newCall(requestBuilder.build()).execute().use { response ->
                if (response.isSuccessful) {
                    val xml = response.body?.string() ?: return@withContext emptyList()
                    val factory = XmlPullParserFactory.newInstance()
                    val parser = factory.newPullParser()
                    parser.setInput(StringReader(xml))

                    var eventType = parser.eventType
                    while (eventType != XmlPullParser.END_DOCUMENT) {
                        val name = parser.name
                        if (eventType == XmlPullParser.START_TAG && name.equals("href", ignoreCase = true)) {
                            val href = parser.nextText()
                            if (!href.isNullOrBlank() && !href.endsWith("/")) {
                                val rawEncoded = href.substringAfterLast("/")
                                val rawFileName = try {
                                    URLDecoder.decode(rawEncoded, "UTF-8")
                                } catch (_: Exception) {
                                    rawEncoded
                                }
                                val lower = rawFileName.lowercase(Locale.ROOT)
                                val isSyncTxt = lower.endsWith("_sync.txt") && !lower.endsWith("_oldsync.txt")
                                val isGroupJson = lower.endsWith(".json") && !lower.endsWith("_archivo.json")
                                if (isSyncTxt || isGroupJson) {
                                    val id = normalizeGroupId(rawFileName)
                                    val cleanName = cleanCategoryTitle(rawFileName)
                                    val remoteBase = extractRemoteBaseName(rawFileName).ifBlank { id }
                                    if (id.isNotBlank() && id !in EXCLUDED_GROUP_NAMES) {
                                        val sourceLang = extractGroupLanguage(rawFileName, id)
                                        val existing = resultMap[id]
                                        if (existing == null || (isGroupJson && !existing.syncFileName.endsWith(".json", ignoreCase = true))) {
                                            resultMap[id] = FeedGroup(
                                                id = id,
                                                name = cleanName.ifBlank { id.uppercase(Locale.getDefault()) },
                                                isPrivate = isPrivate,
                                                syncFileName = rawFileName,
                                                sourceLang = sourceLang,
                                                remoteBaseName = remoteBase
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        eventType = parser.next()
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "PROPFIND failed on $targetUrl: ${e.message}")
        }
        resultMap.values.toList()
    }

    private suspend fun fetchAndCacheGroupJson(
        context: Context,
        url: String,
        user: String,
        pass: String,
        localFilename: String,
        groupId: String,
        isArchived: Boolean
    ): List<Article>? = withContext(Dispatchers.IO) {
        try {
            val requestBuilder = Request.Builder().url(url)
            if (user.isNotBlank() && pass.isNotBlank()) {
                requestBuilder.header("Authorization", Credentials.basic(user, pass))
            }
            client.newCall(requestBuilder.build()).execute().use { response ->
                if (!response.isSuccessful) {
                    Log.w(TAG, "GET $url returned ${response.code}")
                    return@withContext null
                }
                val bodyStream = response.body?.byteStream() ?: return@withContext null
                val cacheDir = File(context.filesDir, "wdrss_cache").apply {
                    if (!exists()) mkdirs()
                }
                val safeName = localFilename.replace("/", "_")
                val targetFile = File(cacheDir, safeName)
                val tmpFile = File(cacheDir, "$safeName.tmp")

                BufferedInputStream(bodyStream, 16 * 1024).use { input ->
                    BufferedOutputStream(FileOutputStream(tmpFile), 16 * 1024).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                        }
                    }
                }

                if (tmpFile.length() == 0L) {
                    tmpFile.delete()
                    return@withContext null
                }

                val parsed = tmpFile.bufferedReader(Charsets.UTF_8).use { reader ->
                    parseGroupJsonStream(reader, groupId, isArchived)
                }
                if (parsed.isNotEmpty()) {
                    if (targetFile.exists()) targetFile.delete()
                    if (!tmpFile.renameTo(targetFile)) {
                        tmpFile.copyTo(targetFile, overwrite = true)
                        tmpFile.delete()
                    }
                    parsed
                } else {
                    tmpFile.delete()
                    null
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to stream JSON from $url: ${e.message}")
            null
        }
    }

    private fun parseLocalJsonFileIfExists(
        context: Context,
        filename: String,
        groupId: String,
        isArchived: Boolean
    ): List<Article>? {
        return try {
            val cacheDir = File(context.filesDir, "wdrss_cache")
            val safeName = filename.replace("/", "_")
            val file = File(cacheDir, safeName)
            if (!file.exists() || file.length() == 0L) return null
            file.bufferedReader(Charsets.UTF_8).use { reader ->
                parseGroupJsonStream(reader, groupId, isArchived)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Error streaming local JSON $filename: ${e.message}")
            null
        }
    }

    fun parseGroupJson(jsonText: String, groupName: String, isArchived: Boolean = false): List<Article> {
        if (jsonText.isBlank()) return emptyList()
        return parseGroupJsonStream(StringReader(jsonText), groupName, isArchived)
    }

    fun parseGroupJsonStream(reader: Reader, groupName: String, isArchived: Boolean = false): List<Article> {
        val list = ArrayList<Article>()
        val normalizedGroup = normalizeGroupId(groupName)

        fun JsonReader.nextStringOrEmpty(): String {
            return when (peek()) {
                JsonToken.NULL -> {
                    nextNull()
                    ""
                }
                JsonToken.STRING -> nextString().trim()
                JsonToken.NUMBER -> nextString().trim()
                JsonToken.BOOLEAN -> nextBoolean().toString()
                else -> {
                    skipValue()
                    ""
                }
            }
        }

        fun readArticlesArray(jr: JsonReader) {
            jr.beginArray()
            while (jr.hasNext()) {
                if (jr.peek() != JsonToken.BEGIN_OBJECT) {
                    jr.skipValue()
                    continue
                }
                var title = ""
                var description = ""
                var link = ""
                var pubDate = ""
                var image = ""
                var sourceTitle = ""
                var rawSourceImage = ""

                jr.beginObject()
                while (jr.hasNext()) {
                    when (jr.nextName()) {
                        "title" -> title = jr.nextStringOrEmpty()
                        "description" -> description = jr.nextStringOrEmpty()
                        "link" -> link = jr.nextStringOrEmpty()
                        "pubDate" -> pubDate = jr.nextStringOrEmpty()
                        "image" -> image = jr.nextStringOrEmpty()
                        "sourceTitle" -> sourceTitle = jr.nextStringOrEmpty()
                        "sourceImage" -> rawSourceImage = jr.nextStringOrEmpty()
                        else -> jr.skipValue()
                    }
                }
                jr.endObject()

                if (link.isBlank() || title.isBlank()) continue
                val domain = getDomain(link)
                val resolvedSourceTitle = sourceTitle.ifBlank { domain }
                val resolvedSourceImage = when {
                    rawSourceImage.isNotBlank() -> rawSourceImage
                    domain.isNotBlank() -> "https://www.google.com/s2/favicons?domain=$domain&sz=128"
                    else -> ""
                }
                val hash = Article.generateHash(title, link, pubDate, resolvedSourceTitle)
                val timestamp = parsePubDate(pubDate)

                list.add(
                    Article(
                        hash = hash,
                        groupName = normalizedGroup,
                        title = title,
                        description = description,
                        link = link,
                        pubDate = pubDate,
                        timestamp = timestamp,
                        image = image,
                        sourceTitle = resolvedSourceTitle,
                        sourceImage = resolvedSourceImage,
                        isArchived = isArchived
                    )
                )
            }
            jr.endArray()
        }

        try {
            JsonReader(reader).use { jr ->
                jr.isLenient = true
                when (jr.peek()) {
                    JsonToken.BEGIN_ARRAY -> readArticlesArray(jr)
                    JsonToken.BEGIN_OBJECT -> {
                        jr.beginObject()
                        var parsedArray = false
                        while (jr.hasNext()) {
                            val key = jr.nextName()
                            if (!parsedArray && (key == "articulos" || key == "articles") && jr.peek() == JsonToken.BEGIN_ARRAY) {
                                readArticlesArray(jr)
                                parsedArray = true
                            } else {
                                jr.skipValue()
                            }
                        }
                        jr.endObject()
                    }
                    else -> Unit
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Error streaming group JSON for $groupName: ${e.message}")
        }
        return list
    }

    fun serializeGroupJson(articles: List<Article>, maxEntries: Int = MAX_JSON_RECENT_ENTRIES): String {
        val dedup = LinkedHashMap<String, Article>()
        articles.sortedByDescending {
            if (it.timestamp > 0L) it.timestamp else parsePubDate(it.pubDate)
        }.forEach { art ->
            if (art.link.isNotBlank() && !dedup.containsKey(art.link)) {
                dedup[art.link] = art
            }
        }
        val capped = dedup.values.take(maxEntries)

        val isoFormatter = getThreadLocalFormatter("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", LOCALE_US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val rfcFormatter = getThreadLocalFormatter("EEE, dd MMM yyyy HH:mm:ss Z", LOCALE_US)

        val root = JSONObject()
        root.put("actualizado", isoFormatter.format(Date()))
        val arr = JSONArray()
        for (art in capped) {
            val dateStr = if (art.pubDate.isNotBlank()) art.pubDate else rfcFormatter.format(
                Date(if (art.timestamp > 0L) art.timestamp else System.currentTimeMillis())
            )
            arr.put(JSONObject().apply {
                put("title", art.title)
                put("description", art.description)
                put("link", art.link)
                put("pubDate", dateStr)
                put("image", art.image)
                put("sourceTitle", art.sourceTitle)
                put("sourceImage", art.sourceImage)
            })
        }
        root.put("articulos", arr)
        return root.toString()
    }

    fun generateRssXml(articles: List<Article>, groupTitle: String, channelLink: String = ""): String {
        fun escXml(s: String): String = s
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")

        fun mimeType(url: String): String {
            val ext = url.substringAfterLast('.', "").substringBefore('?').substringBefore('#').lowercase(Locale.ROOT)
            return when (ext) {
                "png" -> "image/png"
                "gif" -> "image/gif"
                "webp" -> "image/webp"
                else -> "image/jpeg"
            }
        }

        val utcSdf = getThreadLocalFormatter("EEE, dd MMM yyyy HH:mm:ss 'GMT'", LOCALE_US).apply {
            timeZone = TimeZone.getTimeZone("GMT")
        }
        val items = articles
            .sortedByDescending { if (it.timestamp > 0L) it.timestamp else parsePubDate(it.pubDate) }
            .take(MAX_JSON_RECENT_ENTRIES)
            .joinToString("\n") { x ->
                val ts = if (x.timestamp > 0L) x.timestamp else parsePubDate(x.pubDate).takeIf { it > 0L } ?: System.currentTimeMillis()
                val safeTitle = x.title.replace("]]>", "]]]]><![CDATA[>")
                val safeDesc = x.description.replace("]]>", "]]]]><![CDATA[>")
                val enclosure = if (x.image.isNotBlank()) "<enclosure url=\"${escXml(x.image)}\" type=\"${mimeType(x.image)}\" />" else ""
                "<item><title><![CDATA[$safeTitle]]></title><link>${escXml(x.link)}</link><description><![CDATA[$safeDesc]]></description><pubDate>${utcSdf.format(Date(ts))}</pubDate>$enclosure<source url=\"${escXml(x.link)}\">${escXml(x.sourceTitle)}</source></item>"
            }
        val nowRfc = utcSdf.format(Date())
        val safeTitle = escXml(groupTitle)
        return "<?xml version=\"1.0\" encoding=\"UTF-8\"?><rss version=\"2.0\"><channel><title>Artículos Web - $safeTitle</title><link>${escXml(channelLink)}</link><description>Artículos recopilados de: $safeTitle</description><language>es-es</language><lastBuildDate>$nowRfc</lastBuildDate>$items</channel></rss>"
    }

    fun parseSyncCsv(content: String, groupName: String): List<Article> {
        val list = mutableListOf<Article>()
        val normalizedGroup = normalizeGroupId(groupName)

        content.lineSequence().filter { it.isNotBlank() }.forEach { line ->
            val cols = splitCsvLine(line)
            if (cols.size >= 3) {
                val title = cleanField(cols.getOrNull(0))
                val description = cleanField(cols.getOrNull(1))
                val link = cleanField(cols.getOrNull(2))
                val pubDate = cleanField(cols.getOrNull(3))
                val image = cleanField(cols.getOrNull(4))
                val sourceTitle = cleanField(cols.getOrNull(5)).ifBlank { getDomain(link) }
                val sourceImage = cleanField(cols.getOrNull(6))
                val domain = getDomain(link)
                val resolvedSourceImage = when {
                    sourceImage.isNotBlank() -> sourceImage
                    domain.isNotBlank() -> "https://www.google.com/s2/favicons?domain=$domain&sz=128"
                    else -> ""
                }

                if (link.isNotBlank() && title.isNotBlank()) {
                    val hash = Article.generateHash(title, link, pubDate, sourceTitle)
                    val timestamp = parsePubDate(pubDate)
                    list.add(
                        Article(
                            hash = hash,
                            groupName = normalizedGroup,
                            title = title,
                            description = description,
                            link = link,
                            pubDate = pubDate,
                            timestamp = timestamp,
                            image = image,
                            sourceTitle = sourceTitle,
                            sourceImage = resolvedSourceImage
                        )
                    )
                }
            }
        }
        return list
    }

    private fun cleanField(field: String?): String {
        if (field == null) return ""
        var s = field.trim()
        if (s.startsWith("\"") && s.endsWith("\"") && s.length >= 2) {
            s = s.substring(1, s.length - 1)
        }
        return s.replace("\"\"", "\"").replace("\\n", "\n")
    }

    suspend fun sendToTtsStudio(
        ttsStudioUrl: String,
        user: String,
        pass: String,
        article: Article
    ): Result<Boolean> = withContext(Dispatchers.IO) {
        try {
            val safeUrl = buildSafeUrl(ttsStudioUrl, "")
            val currentJson = getFileContent(safeUrl, user, pass) ?: ""
            val now = System.currentTimeMillis()

            val rootObj = if (currentJson.isNotBlank()) {
                try { org.json.JSONObject(currentJson) } catch (_: Exception) { org.json.JSONObject() }
            } else {
                org.json.JSONObject()
            }

            if (!rootObj.has("version")) rootObj.put("version", 1)
            rootObj.put("updatedAt", now)

            val articlesArray = rootObj.optJSONArray("articles") ?: org.json.JSONArray().also {
                rootObj.put("articles", it)
            }

            val domain = getDomain(article.link)
            val siteName = article.sourceTitle.ifBlank { domain }
            val cleanText = article.offlineContent ?: article.description

            val newArtObj = org.json.JSONObject().apply {
                put("title", article.title)
                put("siteName", siteName)
                put("url", article.link)
                put("cleanText", cleanText)
                put("imageUrl", article.image)
                put("dateAdded", now)
                put("isRead", false)
            }

            val newArray = org.json.JSONArray()
            newArray.put(newArtObj)
            for (i in 0 until articlesArray.length()) {
                newArray.put(articlesArray.get(i))
            }
            rootObj.put("articles", newArray)

            val updatedContent = rootObj.toString(2)
            val success = putFileContent(safeUrl, user, pass, updatedContent, "application/json; charset=utf-8")

            // Also save full article to articulos.org in wdlinks as requested
            saveFullArticleToOrg(ttsStudioUrl, user, pass, article)

            if (success) {
                Result.success(true)
            } else {
                Result.failure(Exception("Error al enviar a TTS Studio"))
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error in sendToTtsStudio: ${e.message}", e)
            Result.failure(e)
        }
    }

    fun getOrgModeDate(): String {
        return try {
            val sdf = java.text.SimpleDateFormat("yyyy-MM-dd EEE HH:mm", java.util.Locale("es", "ES"))
            val formatted = sdf.format(java.util.Date())
            val capitalized = formatted.replaceFirstChar { if (it.isLowerCase()) it.titlecase(java.util.Locale("es", "ES")) else it.toString() }
            "CREATED::$capitalized"
        } catch (_: Exception) {
            "CREATED::"
        }
    }

    suspend fun saveFullArticleToOrg(
        baseUrl: String,
        user: String,
        pass: String,
        article: Article,
        fileName: String = "articulos.org"
    ): Boolean {
        try {
            val orgUrl = buildSafeUrl(baseUrl, "../wdlinks/$fileName")
            val currentOrg = getFileContent(orgUrl, user, pass) ?: ""
            val cleanText = (article.offlineContent ?: article.description).trim()

            val createdDate = getOrgModeDate()
            val sourceStr = article.sourceTitle.ifBlank { getDomain(article.link) }

            val entry = buildString {
                append("* ").append(article.title).append("\n")
                append(createdDate).append("\n")
                append("IMAGE:: ").append(article.image).append("\n")
                append("FUENTE:: ").append(sourceStr).append("\n\n")
                if (cleanText.isNotBlank()) {
                    append(cleanText).append("\n\n")
                }
                if (article.link.isNotBlank()) {
                    append(article.link)
                }
            }

            val updatedOrg = if (currentOrg.isBlank()) {
                entry
            } else if (currentOrg.contains("* ${article.title}") || (article.link.isNotBlank() && currentOrg.contains(article.link))) {
                // Section replacement: Replace existing entry in .org file with newly downloaded content
                val sections = currentOrg.split(Regex("(?m)^(?=\\*+\\s+)")).filter { it.isNotBlank() }
                var replaced = false
                val newSections = sections.map { section ->
                    val lines = section.lines()
                    val header = lines.firstOrNull { it.startsWith("*") } ?: ""
                    val cleanHeader = header.removePrefix("*").trim()
                    val matchesTitle = cleanHeader.equals(article.title.trim(), ignoreCase = true) || cleanHeader.contains(article.title.trim(), ignoreCase = true)
                    val matchesLink = article.link.isNotBlank() && section.contains(article.link.trim())
                    if ((matchesTitle || matchesLink) && !replaced) {
                        replaced = true
                        entry.trim()
                    } else {
                        section.trim()
                    }
                }
                if (replaced) {
                    newSections.joinToString("\n\n")
                } else {
                    "$entry\n\n$currentOrg"
                }
            } else {
                "$entry\n\n$currentOrg"
            }

            return putFileContent(orgUrl, user, pass, updatedOrg, "text/plain; charset=utf-8")
        } catch (e: Exception) {
            Log.e(TAG, "Error saving to $fileName: ${e.message}", e)
            return false
        }
    }

    suspend fun saveAiSummaryToOrg(
        baseUrl: String,
        user: String,
        pass: String,
        article: Article,
        summaryText: String
    ): Boolean {
        try {
            val orgUrl = buildSafeUrl(baseUrl, "../wdlinks/resumenes_ia.org")
            val currentOrg = getFileContent(orgUrl, user, pass) ?: ""

            val entry = buildString {
                append("* ").append(article.title).append("\n")
                if (article.link.isNotBlank()) {
                    append("FUENTE:: ").append(article.link).append("\n")
                }
                if (article.image.isNotBlank()) {
                    append("IMAGE:: ").append(article.image).append("\n")
                }
                append("\n")
                append(summaryText.trim()).append("\n\n")
            }

            val updatedOrg = if (currentOrg.contains("* ${article.title}") || (article.link.isNotBlank() && currentOrg.contains(article.link))) {
                currentOrg
            } else {
                entry + currentOrg
            }

            return putFileContent(orgUrl, user, pass, updatedOrg, "text/plain; charset=utf-8")
        } catch (e: Exception) {
            Log.e(TAG, "Error saving to resumenes_ia.org: ${e.message}", e)
            return false
        }
    }

    suspend fun removeArticleFromOrg(
        baseUrl: String,
        user: String,
        pass: String,
        article: Article,
        fileName: String = "articulos.org"
    ): Boolean {
        try {
            val orgUrl = buildSafeUrl(baseUrl, "../wdlinks/$fileName")
            val currentOrg = getFileContent(orgUrl, user, pass) ?: return true
            if (currentOrg.isBlank()) return true

            // Split into Org entries
            val sections = currentOrg.split(Regex("(?m)^(?=\\*+\\s+)")).filter { it.isNotBlank() }
            val remainingSections = sections.filterNot { section ->
                val lines = section.lines()
                val header = lines.firstOrNull { it.startsWith("*") } ?: ""
                val cleanHeader = header.removePrefix("*").trim()
                val matchesTitle = cleanHeader.equals(article.title.trim(), ignoreCase = true) ||
                        cleanHeader.contains(article.title.trim(), ignoreCase = true)
                val matchesLink = article.link.isNotBlank() && section.contains(article.link.trim())
                matchesTitle || matchesLink
            }

            val updatedOrg = remainingSections.joinToString("\n\n") { it.trim() }
            return putFileContent(orgUrl, user, pass, updatedOrg, "text/plain; charset=utf-8")
        } catch (e: Exception) {
            Log.e(TAG, "Error removing article from $fileName: ${e.message}", e)
            return false
        }
    }

    fun parseOrgContent(orgText: String): List<Article> {
        val articles = mutableListOf<Article>()
        if (orgText.isBlank()) return articles

        val lines = orgText.lines()
        var currentTitle = ""
        var currentLink = ""
        var currentImage = ""
        var currentSource = "Org-mode"
        val bodyLines = mutableListOf<String>()
        var inProperties = false

        fun flushCurrent() {
            if (currentTitle.isNotBlank()) {
                val fullBody = bodyLines.joinToString("\n").trim()
                val hash = Article.generateHash(currentTitle, currentLink, "", currentSource)
                articles.add(
                    Article(
                        hash = hash,
                        groupName = "org",
                        title = currentTitle,
                        description = if (fullBody.length > 250) fullBody.take(250) + "..." else fullBody,
                        link = currentLink,
                        pubDate = "",
                        timestamp = System.currentTimeMillis(),
                        image = currentImage,
                        sourceTitle = currentSource,
                        offlineContent = fullBody,
                        aiSummary = if (fullBody.isNotBlank()) fullBody else null
                    )
                )
            }
            currentTitle = ""
            currentLink = ""
            currentImage = ""
            currentSource = "Org-mode"
            bodyLines.clear()
            inProperties = false
        }

        val headerRegex = Regex("^\\*+\\s+(.*)")
        val linkTitleRegex = Regex("\\[\\[(.*?)\\]\\[(.*?)\\]\\]")

        for (line in lines) {
            val trimmed = line.trim()
            if (trimmed.startsWith("* ") || trimmed.startsWith("** ") || trimmed.startsWith("*** ")) {
                flushCurrent()
                val match = headerRegex.find(trimmed)
                if (match != null) {
                    val rawHeader = match.groupValues[1].trim()
                    val linkMatch = linkTitleRegex.find(rawHeader)
                    if (linkMatch != null) {
                        currentLink = linkMatch.groupValues[1]
                        currentTitle = linkMatch.groupValues[2]
                    } else {
                        currentTitle = rawHeader
                    }
                }
            } else if (currentTitle.isNotBlank()) {
                when {
                    trimmed.startsWith("IMAGE::", ignoreCase = true) -> {
                        currentImage = trimmed.substringAfter("::").trim()
                    }
                    trimmed.startsWith("IMAGE:", ignoreCase = true) -> {
                        currentImage = trimmed.substringAfter(":").trim()
                    }
                    trimmed.startsWith("FUENTE::", ignoreCase = true) -> {
                        currentLink = trimmed.substringAfter("::").trim()
                    }
                    trimmed.startsWith("FUENTE:", ignoreCase = true) -> {
                        currentLink = trimmed.substringAfter(":").trim()
                    }
                    trimmed.startsWith("SOURCE:", ignoreCase = true) -> {
                        currentSource = trimmed.substringAfter(":").trim()
                    }
                    trimmed.equals(":PROPERTIES:", ignoreCase = true) -> {
                        inProperties = true
                    }
                    trimmed.equals(":END:", ignoreCase = true) -> {
                        inProperties = false
                    }
                    trimmed.startsWith("CREATED::", ignoreCase = true) || trimmed.startsWith("CREATED:", ignoreCase = true) -> {
                        // skip
                    }
                    trimmed.startsWith(":SOURCE:", ignoreCase = true) || trimmed.startsWith(":DATE:", ignoreCase = true) || trimmed.startsWith(":IMAGE:", ignoreCase = true) -> {
                        if (trimmed.startsWith(":IMAGE:", ignoreCase = true) && currentImage.isBlank()) {
                            currentImage = trimmed.substringAfter(":IMAGE:").trim()
                        }
                        if (trimmed.startsWith(":SOURCE:", ignoreCase = true) && currentSource == "Org-mode") {
                            currentSource = trimmed.substringAfter(":SOURCE:").trim()
                        }
                    }
                    !inProperties -> {
                        bodyLines.add(line)
                    }
                }
            }
        }
        flushCurrent()

        return articles
    }

    suspend fun fetchOrgArticles(
        baseUrl: String,
        user: String,
        pass: String,
        fileName: String = "articulos.org"
    ): List<Article> {
        return try {
            val orgUrl = buildSafeUrl(baseUrl, "../wdlinks/$fileName")
            val content = getFileContent(orgUrl, user, pass) ?: ""
            parseOrgContent(content)
        } catch (e: Exception) {
            Log.e(TAG, "Error fetching org articles from $fileName: ${e.message}", e)
            emptyList()
        }
    }

    fun parsePubDate(pubDate: String): Long {
        val clean = pubDate.trim()
        if (clean.isBlank()) return 0L

        // Numeric timestamp (seconds or milliseconds)
        clean.toLongOrNull()?.let { num ->
            return if (num > 100_000_000_000L) num else num * 1000L
        }

        // java.time for ISO 8601 with offset on API 26+
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            try {
                return java.time.Instant.parse(clean).toEpochMilli()
            } catch (_: Exception) {}
            try {
                return java.time.OffsetDateTime.parse(clean).toInstant().toEpochMilli()
            } catch (_: Exception) {}
            try {
                return java.time.ZonedDateTime.parse(clean).toInstant().toEpochMilli()
            } catch (_: Exception) {}
        }

        val firstChar = clean[0]
        val isDigit = firstChar in '0'..'9'
        val patternsToTry = if (isDigit && clean.length >= 4 && clean.getOrNull(4) == '-') {
            ISO_PATTERNS + RFC_PATTERNS
        } else {
            RFC_PATTERNS + ISO_PATTERNS
        }

        for (p in patternsToTry) {
            try {
                val sdf = getThreadLocalFormatter(p, LOCALE_US)
                val d = sdf.parse(clean)
                if (d != null) return d.time
            } catch (_: Exception) {}

            try {
                val sdfEs = getThreadLocalFormatter(p, LOCALE_ES)
                val d = sdfEs.parse(clean)
                if (d != null) return d.time
            } catch (_: Exception) {}
        }

        if (clean.contains('-')) {
            val ymdMatch = Regex("""(\d{4})-(\d{2})-(\d{2})""").find(clean)
            if (ymdMatch != null) {
                try {
                    val sdf = getThreadLocalFormatter("yyyy-MM-dd", LOCALE_US)
                    val d = sdf.parse(ymdMatch.value)
                    if (d != null) return d.time
                } catch (_: Exception) {}
            }
        }

        return 0L
    }

    private fun unescapeJson(s: String): String {
        return s.replace("\\\"", "\"").replace("\\n", "\n").replace("\\/", "/").replace("\\t", "\t")
    }

    fun saveFileToLocalStorage(context: Context, filename: String, content: String) {
        try {
            val cacheDir = File(context.filesDir, "wdrss_cache")
            if (!cacheDir.exists()) cacheDir.mkdirs()
            val safeName = filename.replace("/", "_")
            File(cacheDir, safeName).writeText(content, Charsets.UTF_8)
        } catch (e: Exception) {
            Log.w(TAG, "Error saving local file $filename: ${e.message}")
        }
    }

    fun readFileFromLocalStorage(context: Context, filename: String): String? {
        return try {
            val cacheDir = File(context.filesDir, "wdrss_cache")
            val safeName = filename.replace("/", "_")
            val file = File(cacheDir, safeName)
            if (file.exists()) file.readText(Charsets.UTF_8) else null
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Reads all cached .json and _sync.txt files from local storage on device without any network requests.
     */
    fun loadAllCachedArticlesFromDisk(context: Context): List<Article> {
        val result = mutableListOf<Article>()
        val seenLinks = mutableSetOf<String>()
        try {
            val cacheDir = File(context.filesDir, "wdrss_cache")
            if (cacheDir.exists() && cacheDir.isDirectory) {
                val jsonFiles = cacheDir.listFiles { file ->
                    val n = file.name.lowercase(Locale.ROOT)
                    n.endsWith(".json") && !n.endsWith("_archivo.json") &&
                        n != "relevantes.json" && n != "spritz.json"
                } ?: emptyArray()

                for (f in jsonFiles) {
                    val groupId = normalizeGroupId(f.name)
                    if (f.length() > 0L) {
                        val parsed = f.bufferedReader(Charsets.UTF_8).use { reader ->
                            parseGroupJsonStream(reader, groupId)
                        }
                        for (art in parsed) {
                            if (seenLinks.add(art.link)) result.add(art)
                        }
                    }
                }

                val csvFiles = cacheDir.listFiles { file ->
                    file.name.endsWith("_sync.txt") && !file.name.contains("_oldsync") && !file.name.contains("_read")
                } ?: emptyArray()

                for (f in csvFiles) {
                    val groupId = normalizeGroupId(f.name)
                    val content = f.readText(Charsets.UTF_8)
                    if (content.isNotBlank()) {
                        for (art in parseSyncCsv(content, groupId)) {
                            if (seenLinks.add(art.link)) result.add(art)
                        }
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Error reading cached files: ${e.message}")
        }
        return result.sortedByDescending { it.timestamp }
    }

    /**
     * Serializes articles into <group>.json (and saves locally).
     */
    fun saveArticlesToLocalJsonFile(context: Context, groupName: String, articles: List<Article>) {
        try {
            val remoteBase = extractRemoteBaseName(groupName).ifBlank { normalizeGroupId(groupName) }
            val json = serializeGroupJson(articles, MAX_JSON_RECENT_ENTRIES)
            saveFileToLocalStorage(context, "${remoteBase}.json", json)
        } catch (e: Exception) {
            Log.w(TAG, "Error saving articles to local JSON file: ${e.message}")
        }
    }

    /**
     * Serializes articles into the standard _sync.txt CSV format and persists to local disk.
     */
    fun saveArticlesToLocalSyncFile(context: Context, groupName: String, articles: List<Article>) {
        saveArticlesToLocalJsonFile(context, groupName, articles)
        try {
            val normGroup = normalizeGroupId(groupName)
            val fileName = "${normGroup}_sync.txt"
            val sb = java.lang.StringBuilder()
            val sdf = getThreadLocalFormatter("EEE, dd MMM yyyy HH:mm:ss Z", LOCALE_US)
            for (art in articles) {
                val cleanTitle = art.title.replace("\"", "'").replace("\n", " ").trim()
                val cleanDesc = art.description.replace("\"", "'").replace("\n", " ").trim()
                val dateStr = if (art.pubDate.isNotBlank()) art.pubDate else sdf.format(Date(if (art.timestamp > 0) art.timestamp else System.currentTimeMillis()))
                sb.append("\"").append(cleanTitle).append("\"").append(CSV_SEPARATOR)
                sb.append("\"").append(cleanDesc).append("\"").append(CSV_SEPARATOR)
                sb.append("\"").append(art.link).append("\"").append(CSV_SEPARATOR)
                sb.append("\"").append(dateStr).append("\"").append(CSV_SEPARATOR)
                sb.append("\"").append(art.image).append("\"").append(CSV_SEPARATOR)
                sb.append("\"").append(art.sourceTitle).append("\"").append(CSV_SEPARATOR)
                sb.append("\"").append(art.sourceImage).append("\"")
                sb.append("\n")
            }
            saveFileToLocalStorage(context, fileName, sb.toString())
        } catch (e: Exception) {
            Log.w(TAG, "Error saving articles to local sync file: ${e.message}")
        }
    }
}
