package com.example.data.remote

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class LibreTranslateLanguage(
    val code: String,
    val name: String
)

class LibreTranslateService(
    sharedClient: OkHttpClient = OkHttpClient()
) {

    private val client = sharedClient.newBuilder()
        .cache(null)
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    companion object {
        private const val TAG = "LibreTranslateService"
        private const val MAX_CHUNK_CHARS = 2400
        private val PARAGRAPH_SPLIT_REGEX = Regex("\\n{2,}")
        private val SENTENCE_SPLIT_REGEX = Regex("(?<=[.!?])\\s+")

        val COMMON_LANGUAGES = listOf(
            LibreTranslateLanguage("auto", "Auto (Detectar idioma)"),
            LibreTranslateLanguage("es", "Español (es)"),
            LibreTranslateLanguage("en", "Inglés (en)"),
            LibreTranslateLanguage("fr", "Francés (fr)"),
            LibreTranslateLanguage("de", "Alemán (de)"),
            LibreTranslateLanguage("it", "Italiano (it)"),
            LibreTranslateLanguage("pt", "Portugués (pt)"),
            LibreTranslateLanguage("ru", "Ruso (ru)"),
            LibreTranslateLanguage("zh", "Chino (zh)"),
            LibreTranslateLanguage("ja", "Japonés (ja)"),
            LibreTranslateLanguage("ko", "Coreano (ko)"),
            LibreTranslateLanguage("ar", "Árabe (ar)"),
            LibreTranslateLanguage("nl", "Neerlandés (nl)"),
            LibreTranslateLanguage("pl", "Polaco (pl)"),
            LibreTranslateLanguage("tr", "Turco (tr)"),
            LibreTranslateLanguage("uk", "Ucraniano (uk)")
        )

        fun buildEndpointUrl(baseUrl: String, endpoint: String): String {
            val cleanBase = baseUrl.trim().trimEnd('/')
            val normalizedBase = if (cleanBase.startsWith("http://") || cleanBase.startsWith("https://")) {
                cleanBase
            } else {
                "http://$cleanBase"
            }
            // Si el usuario introdujo la URL completa terminada en /translate, la respetamos
            val baseRoot = if (normalizedBase.endsWith("/translate", ignoreCase = true)) {
                normalizedBase.removeSuffix("/translate").removeSuffix("/TRANSLATE")
            } else {
                normalizedBase
            }
            val cleanEndpoint = endpoint.trimStart('/')
            return "$baseRoot/$cleanEndpoint"
        }
    }

    /**
     * Traduce un texto corto o mediano usando POST <url>/translate.
     * Si source == "auto" y el servidor rechaza la detección automática, reintenta con fallbackSource ("en" por defecto).
     */
    suspend fun translate(
        baseUrl: String,
        text: String,
        source: String = "auto",
        target: String = "es",
        apiKey: String = "",
        fallbackSource: String = "en"
    ): Result<String> = withContext(Dispatchers.IO) {
        val trimmedText = text.trim()
        if (trimmedText.isBlank()) {
            return@withContext Result.success("")
        }
        if (baseUrl.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("La URL de LibreTranslate está vacía"))
        }

        val cleanSource = source.trim().ifBlank { "auto" }
        val cleanTarget = target.trim().ifBlank { "es" }
        val cleanFallback = fallbackSource.trim().ifBlank { "en" }

        if (cleanSource != "auto" && cleanSource.equals(cleanTarget, ignoreCase = true)) {
            return@withContext Result.success(trimmedText)
        }

        val primaryResult = executeTranslateRequest(
            baseUrl = baseUrl,
            text = trimmedText,
            source = cleanSource,
            target = cleanTarget,
            apiKey = apiKey
        )

        if (primaryResult.isSuccess) {
            return@withContext primaryResult
        }

        // Respaldo automático si source="auto" falla
        if (cleanSource.equals("auto", ignoreCase = true) && !cleanFallback.equals(cleanTarget, ignoreCase = true)) {
            Log.w(TAG, "Translation with source=auto failed, retrying with fallback source=$cleanFallback")
            val fallbackResult = executeTranslateRequest(
                baseUrl = baseUrl,
                text = trimmedText,
                source = cleanFallback,
                target = cleanTarget,
                apiKey = apiKey
            )
            if (fallbackResult.isSuccess) {
                return@withContext fallbackResult
            }
        }

        primaryResult
    }

    /**
     * Traduce textos largos (por ejemplo artículos extraídos con Readability) dividiéndolos por párrafos
     * para no superar los límites de longitud de LibreTranslate y mantener la estructura del artículo.
     */
    suspend fun translateLongText(
        baseUrl: String,
        text: String,
        source: String = "auto",
        target: String = "es",
        apiKey: String = "",
        fallbackSource: String = "en"
    ): Result<String> = withContext(Dispatchers.IO) {
        val trimmedText = text.trim()
        if (trimmedText.isBlank()) {
            return@withContext Result.success("")
        }
        if (trimmedText.length <= MAX_CHUNK_CHARS) {
            return@withContext translate(baseUrl, trimmedText, source, target, apiKey, fallbackSource)
        }

        val chunks = splitTextIntoChunks(trimmedText, MAX_CHUNK_CHARS)
        val translatedParts = mutableListOf<String>()

        for (chunk in chunks) {
            val res = translate(baseUrl, chunk, source, target, apiKey, fallbackSource)
            if (res.isFailure) {
                return@withContext Result.failure(
                    res.exceptionOrNull() ?: Exception("Error traduciendo bloque de texto")
                )
            }
            translatedParts.add(res.getOrDefault(chunk))
        }

        Result.success(translatedParts.joinToString("\n\n"))
    }

    /**
     * Consulta GET <url>/languages en el servidor LibreTranslate.
     */
    suspend fun fetchLanguages(baseUrl: String): Result<List<LibreTranslateLanguage>> = withContext(Dispatchers.IO) {
        if (baseUrl.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("URL de LibreTranslate vacía"))
        }
        try {
            val url = buildEndpointUrl(baseUrl, "languages")
            val request = Request.Builder()
                .url(url)
                .get()
                .header("Accept", "application/json")
                .build()

            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext Result.failure(Exception("HTTP ${response.code}: $body"))
                }
                val jsonArray = JSONArray(body)
                val list = mutableListOf<LibreTranslateLanguage>()
                for (i in 0 until jsonArray.length()) {
                    val item = jsonArray.optJSONObject(i) ?: continue
                    val code = item.optString("code", "").trim()
                    val name = item.optString("name", code).trim()
                    if (code.isNotBlank()) {
                        list.add(LibreTranslateLanguage(code, "$name ($code)"))
                    }
                }
                Result.success(list)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error fetching LibreTranslate languages: ${e.message}", e)
            Result.failure(e)
        }
    }

    private fun executeTranslateRequest(
        baseUrl: String,
        text: String,
        source: String,
        target: String,
        apiKey: String
    ): Result<String> {
        return try {
            val url = buildEndpointUrl(baseUrl, "translate")
            val payload = JSONObject().apply {
                put("q", text)
                put("source", source)
                put("target", target)
                put("format", "text")
                if (apiKey.isNotBlank()) {
                    put("api_key", apiKey.trim())
                }
            }

            val requestBody = payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
            val request = Request.Builder()
                .url(url)
                .post(requestBody)
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .build()

            client.newCall(request).execute().use { response ->
                val respStr = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val errorMsg = try {
                        JSONObject(respStr).optString("error").ifBlank { "HTTP ${response.code}" }
                    } catch (_: Exception) {
                        "HTTP ${response.code}: ${respStr.take(150)}"
                    }
                    Log.w(TAG, "POST $url failed ($source -> $target): $errorMsg")
                    return Result.failure(Exception(errorMsg))
                }

                val jsonResp = JSONObject(respStr)
                if (jsonResp.has("error")) {
                    val err = jsonResp.optString("error")
                    if (err.isNotBlank()) {
                        return Result.failure(Exception(err))
                    }
                }

                val translated = jsonResp.optString("translatedText", "")
                if (translated.isBlank() && text.isNotBlank()) {
                    return Result.failure(Exception("Respuesta de traducción vacía"))
                }
                Result.success(translated)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Translate request exception ($source -> $target): ${e.message}", e)
            Result.failure(e)
        }
    }

    private fun splitTextIntoChunks(text: String, maxChars: Int): List<String> {
        val paragraphs = text.split(PARAGRAPH_SPLIT_REGEX)
            .map { it.trim() }
            .filter { it.isNotBlank() }

        val chunks = mutableListOf<String>()
        val current = StringBuilder()

        fun flushCurrent() {
            if (current.isNotEmpty()) {
                chunks.add(current.toString().trim())
                current.clear()
            }
        }

        for (p in paragraphs) {
            if (p.length <= maxChars) {
                if (current.isNotEmpty() && current.length + p.length + 2 > maxChars) {
                    flushCurrent()
                }
                if (current.isNotEmpty()) current.append("\n\n")
                current.append(p)
            } else {
                flushCurrent()
                // Split very long paragraph by sentences
                val sentences = p.split(SENTENCE_SPLIT_REGEX)
                val sentenceBuilder = StringBuilder()
                for (s in sentences) {
                    if (s.length > maxChars) {
                        if (sentenceBuilder.isNotEmpty()) {
                            chunks.add(sentenceBuilder.toString().trim())
                            sentenceBuilder.clear()
                        }
                        var idx = 0
                        while (idx < s.length) {
                            val end = (idx + maxChars).coerceAtMost(s.length)
                            chunks.add(s.substring(idx, end).trim())
                            idx = end
                        }
                    } else {
                        if (sentenceBuilder.isNotEmpty() && sentenceBuilder.length + s.length + 1 > maxChars) {
                            chunks.add(sentenceBuilder.toString().trim())
                            sentenceBuilder.clear()
                        }
                        if (sentenceBuilder.isNotEmpty()) sentenceBuilder.append(" ")
                        sentenceBuilder.append(s)
                    }
                }
                if (sentenceBuilder.isNotEmpty()) {
                    chunks.add(sentenceBuilder.toString().trim())
                }
            }
        }
        flushCurrent()
        return chunks
    }
}
