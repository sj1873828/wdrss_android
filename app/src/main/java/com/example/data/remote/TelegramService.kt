package com.example.data.remote

import android.util.Log
import com.example.data.model.Article
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

class TelegramService(
    sharedClient: OkHttpClient = OkHttpClient()
) {

    private val client = sharedClient.newBuilder()
        .cache(null)
        .build()

    suspend fun sendMessage(
        botToken: String,
        chatId: String,
        article: Article
    ): Result<Boolean> = withContext(Dispatchers.IO) {
        if (botToken.isBlank()) {
            return@withContext Result.failure(Exception("Token de Telegram no configurado."))
        }
        if (chatId.isBlank()) {
            return@withContext Result.failure(Exception("ID de Chat no configurado."))
        }

        try {
            val url = "https://api.telegram.org/bot$botToken/sendMessage"
            val text = "${article.title}\n\n${article.link}"

            val json = JSONObject().apply {
                put("chat_id", chatId)
                put("text", text)
                put("disable_web_page_preview", false)
            }

            val request = Request.Builder()
                .url(url)
                .post(json.toString().toRequestBody("application/json".toMediaType()))
                .build()

            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    Result.success(true)
                } else {
                    Result.failure(Exception("Error de Telegram: código ${response.code}"))
                }
            }
        } catch (e: Exception) {
            Log.e("TelegramService", "Error enviando a telegram: ${e.message}", e)
            Result.failure(e)
        }
    }
}
