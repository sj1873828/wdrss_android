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

class OpenAiCompatibleService(
    sharedClient: OkHttpClient = OkHttpClient()
) {

    private val client = sharedClient.newBuilder()
        .cache(null)
        .connectTimeout(60, TimeUnit.SECONDS)
        .readTimeout(180, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    companion object {
        private const val TAG = "OpenAiService"
    }

    suspend fun fetchModels(baseUrl: String, apiKey: String): Result<List<String>> = withContext(Dispatchers.IO) {
        val cleanUrl = baseUrl.trim().trimEnd('/')
        if (cleanUrl.isBlank()) {
            return@withContext Result.failure(Exception("La URL del proveedor de IA no puede estar vacía"))
        }

        val modelsEndpoint = when {
            cleanUrl.endsWith("/models") -> cleanUrl
            cleanUrl.endsWith("/v1") -> "$cleanUrl/models"
            cleanUrl.contains("/v1") -> "$cleanUrl/models"
            else -> "$cleanUrl/v1/models"
        }

        try {
            val reqBuilder = Request.Builder()
                .url(modelsEndpoint)
                .header("Accept", "application/json")

            if (apiKey.isNotBlank()) {
                reqBuilder.header("Authorization", "Bearer ${apiKey.trim()}")
            }

            client.newCall(reqBuilder.build()).execute().use { response ->
                val body = response.body?.string() ?: ""
                if (!response.isSuccessful) {
                    val errDetail = try {
                        JSONObject(body).optJSONObject("error")?.optString("message") ?: body
                    } catch (_: Exception) { body }
                    return@withContext Result.failure(Exception("HTTP ${response.code}: $errDetail"))
                }

                val modelList = mutableListOf<String>()

                // Case 1: JSON array directly [ ... ]
                if (body.trimStart().startsWith("[")) {
                    val array = JSONArray(body)
                    for (i in 0 until array.length()) {
                        val item = array.opt(i)
                        when (item) {
                            is JSONObject -> {
                                val id = item.optString("id").ifBlank { item.optString("name") }
                                if (id.isNotBlank()) modelList.add(id)
                            }
                            is String -> if (item.isNotBlank()) modelList.add(item)
                        }
                    }
                } else {
                    val root = JSONObject(body)
                    // Case 2: standard OpenAI { "data": [ { "id": "..." } ] }
                    val data = root.optJSONArray("data")
                    if (data != null) {
                        for (i in 0 until data.length()) {
                            val item = data.optJSONObject(i)
                            val id = item?.optString("id")?.ifBlank { item.optString("name") } ?: ""
                            if (id.isNotBlank()) modelList.add(id)
                        }
                    }
                    // Case 3: Ollama / other providers { "models": [ { "name": "..." } ] }
                    val models = root.optJSONArray("models")
                    if (models != null) {
                        for (i in 0 until models.length()) {
                            val item = models.optJSONObject(i)
                            val id = item?.optString("name")?.ifBlank { item.optString("model") ?: item.optString("id") } ?: ""
                            if (id.isNotBlank() && !modelList.contains(id)) modelList.add(id)
                        }
                    }
                }

                modelList.sort()
                if (modelList.isEmpty()) {
                    Result.failure(Exception("No se encontraron identificadores de modelos en la respuesta"))
                } else {
                    Result.success(modelList)
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error fetching models from $modelsEndpoint: ${e.message}", e)
            Result.failure(e)
        }
    }

    suspend fun generateChatSummary(
        baseUrl: String,
        apiKey: String,
        model: String,
        systemPrompt: String,
        articleTitle: String,
        articleContent: String
    ): Result<String> = withContext(Dispatchers.IO) {
        val cleanUrl = baseUrl.trim().trimEnd('/')
        val endpoint = when {
            cleanUrl.endsWith("/chat/completions") -> cleanUrl
            cleanUrl.endsWith("/v1") -> "$cleanUrl/chat/completions"
            cleanUrl.contains("/v1") -> "$cleanUrl/chat/completions"
            else -> "$cleanUrl/v1/chat/completions"
        }

        try {
            val messages = JSONArray().apply {
                if (systemPrompt.isNotBlank()) {
                    put(JSONObject().apply {
                        put("role", "system")
                        put("content", systemPrompt)
                    })
                }
                put(JSONObject().apply {
                    put("role", "user")
                    put("content", "Título: $articleTitle\n\nContenido:\n$articleContent")
                })
            }

            val requestJson = JSONObject().apply {
                put("model", model.ifBlank { "gpt-4o-mini" })
                put("messages", messages)
                put("temperature", 0.7)
            }

            val reqBuilder = Request.Builder()
                .url(endpoint)
                .post(requestJson.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .header("Accept", "application/json")

            if (apiKey.isNotBlank()) {
                reqBuilder.header("Authorization", "Bearer ${apiKey.trim()}")
            }

            client.newCall(reqBuilder.build()).execute().use { response ->
                val body = response.body?.string() ?: ""
                if (!response.isSuccessful) {
                    val errMsg = try {
                        JSONObject(body).optJSONObject("error")?.optString("message") ?: body
                    } catch (_: Exception) { body }
                    return@withContext Result.failure(Exception("Error IA (${response.code}): $errMsg"))
                }

                val root = JSONObject(body)
                val choices = root.optJSONArray("choices")
                if (choices != null && choices.length() > 0) {
                    val firstChoice = choices.getJSONObject(0)
                    val message = firstChoice.optJSONObject("message")
                    val content = message?.optString("content") ?: ""
                    if (content.isNotBlank()) {
                        return@withContext Result.success(content.trim())
                    }
                }

                Result.failure(Exception("Respuesta vacía del proveedor de IA"))
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error in generateChatSummary: ${e.message}", e)
            Result.failure(e)
        }
    }
}
