package com.example.data.remote

import android.util.Log
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class GeminiAiService(
    sharedClient: OkHttpClient = OkHttpClient()
) {

    private val client = sharedClient.newBuilder()
        .cache(null)
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    companion object {
        private const val TAG = "GeminiAiService"

        const val SUMMARY_SYSTEM_PROMPT = """Instrucciones para reescribir artículos:
1. Objetivo: Reescribe el artículo de la página de forma directa y concisa. Extrae todo lo esencial del texto, reorganiza la estructura si hace falta para mejorar la fluidez, y elimina relleno y repeticiones.
2. Formato de salida: No incluyas frases introductorias ni de despedida.
3. Idioma y extensión: Resume en español. Si el artículo está en otro idioma, tradúcelo al español. SIEMPRE EL TEXTO TIENE QUE SER EN ESPAÑOL."""

        const val SHORT_SUMMARY_SYSTEM_PROMPT = """Instrucciones para reescribir artículos:
1. Objetivo: Reescribe el artículo de forma breve, directa y contundente en 2 a 4 oraciones clave.
2. Formato de salida: No incluyas frases introductorias ni de despedida.
3. Idioma: Siempre en español."""

        const val TAGS_SYSTEM_PROMPT = """Analiza los siguientes títulos de noticias y extrae una lista de etiquetas (tags) generales y relevantes (máximo 15 etiquetas en total). Devuelve SOLO las etiquetas separadas por comas, sin numeración ni explicaciones."""
    }

    suspend fun generateSummary(
        articleTitle: String,
        articleContent: String,
        isShort: Boolean = false,
        customApiKey: String = ""
    ): Result<String> = withContext(Dispatchers.IO) {
        val defaultKey = try {
            val field = BuildConfig::class.java.getDeclaredField("GEMINI_API_KEY")
            field.get(null) as? String ?: ""
        } catch (_: Exception) { "" }

        val apiKey = when {
            customApiKey.isNotBlank() -> customApiKey
            defaultKey.isNotBlank() && defaultKey != "MY_GEMINI_API_KEY" -> defaultKey
            else -> ""
        }

        if (apiKey.isBlank()) {
            return@withContext Result.failure(Exception("Clave API de IA no configurada. Añádela en Ajustes de la app."))
        }

        try {
            val systemPrompt = if (isShort) SHORT_SUMMARY_SYSTEM_PROMPT else SUMMARY_SYSTEM_PROMPT
            val userPrompt = "Título: $articleTitle\n\nContenido:\n$articleContent"

            val url = "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=$apiKey"

            val requestJson = JSONObject().apply {
                val contentsArray = JSONArray().apply {
                    put(JSONObject().apply {
                        put("role", "user")
                        put("parts", JSONArray().apply {
                            put(JSONObject().put("text", userPrompt))
                        })
                    })
                }
                put("contents", contentsArray)

                val systemInstruction = JSONObject().apply {
                    put("parts", JSONArray().apply {
                        put(JSONObject().put("text", systemPrompt))
                    })
                }
                put("system_instruction", systemInstruction)

                val genConfig = JSONObject().apply {
                    put("temperature", 0.7)
                }
                put("generationConfig", genConfig)
            }

            val request = Request.Builder()
                .url(url)
                .post(requestJson.toString().toRequestBody("application/json".toMediaType()))
                .build()

            client.newCall(request).execute().use { response ->
                val responseBody = response.body?.string() ?: ""
                if (response.isSuccessful) {
                    val root = JSONObject(responseBody)
                    val candidates = root.optJSONArray("candidates")
                    if (candidates != null && candidates.length() > 0) {
                        val firstCandidate = candidates.getJSONObject(0)
                        val contentObj = firstCandidate.optJSONObject("content")
                        val parts = contentObj?.optJSONArray("parts")
                        if (parts != null && parts.length() > 0) {
                            val text = parts.getJSONObject(0).optString("text", "")
                            return@withContext Result.success(text.trim())
                        }
                    }
                    Result.failure(Exception("No se generó respuesta de IA."))
                } else {
                    val errorObj = try { JSONObject(responseBody).optJSONObject("error") } catch (_: Exception) { null }
                    val message = errorObj?.optString("message") ?: "Error en la llamada a la API de IA (${response.code})"
                    Result.failure(Exception(message))
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "AI summary exception: ${e.message}", e)
            Result.failure(e)
        }
    }

    suspend fun generateTagsFromHeadlines(
        headlines: List<String>,
        customApiKey: String = ""
    ): Result<List<String>> = withContext(Dispatchers.IO) {
        val defaultKey = try {
            val field = BuildConfig::class.java.getDeclaredField("GEMINI_API_KEY")
            field.get(null) as? String ?: ""
        } catch (_: Exception) { "" }

        val apiKey = when {
            customApiKey.isNotBlank() -> customApiKey
            defaultKey.isNotBlank() && defaultKey != "MY_GEMINI_API_KEY" -> defaultKey
            else -> ""
        }

        if (apiKey.isBlank()) {
            return@withContext Result.failure(Exception("Clave API de IA no configurada."))
        }

        try {
            val content = headlines.joinToString("\n")
            val url = "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=$apiKey"

            val requestJson = JSONObject().apply {
                put("contents", JSONArray().apply {
                    put(JSONObject().apply {
                        put("parts", JSONArray().apply {
                            put(JSONObject().put("text", "$TAGS_SYSTEM_PROMPT\n\nTitulares:\n$content"))
                        })
                    })
                })
            }

            val request = Request.Builder()
                .url(url)
                .post(requestJson.toString().toRequestBody("application/json".toMediaType()))
                .build()

            client.newCall(request).execute().use { response ->
                val body = response.body?.string() ?: ""
                if (response.isSuccessful) {
                    val root = JSONObject(body)
                    val candidates = root.optJSONArray("candidates")
                    val text = candidates?.optJSONObject(0)
                        ?.optJSONObject("content")
                        ?.optJSONArray("parts")
                        ?.optJSONObject(0)
                        ?.optString("text") ?: ""

                    val tags = text.split(",").map { it.trim() }.filter { it.isNotBlank() }
                    Result.success(tags)
                } else {
                    Result.failure(Exception("Error al generar etiquetas."))
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
