package com.example.data.remote

import android.util.Base64
import android.util.Log
import com.example.data.model.Article
import com.example.data.model.NtfyProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

class NtfyService(
    sharedClient: OkHttpClient = OkHttpClient()
) {

    private val client = sharedClient.newBuilder()
        .cache(null)
        .build()

    suspend fun sendNotification(
        profile: NtfyProfile,
        article: Article
    ): Result<Boolean> = withContext(Dispatchers.IO) {
        if (profile.topic.isBlank()) {
            return@withContext Result.failure(Exception("Tema de Ntfy no configurado."))
        }

        try {
            val serverUrl = if (profile.url.isBlank()) "https://ntfy.sh" else profile.url.trimEnd('/')
            val endpoint = "$serverUrl/${profile.topic}"

            val payload = JSONObject().apply {
                put("topic", profile.topic)
                put("title", article.title)
                put("message", "*${article.sourceTitle}*\n\n${article.description.take(500)}")
                put("markdown", true)
                put("actions", JSONArray().apply {
                    put(JSONObject().apply {
                        put("action", "view")
                        put("label", "Abrir Original")
                        put("url", article.link)
                    })
                })
            }

            val requestBuilder = Request.Builder()
                .url(endpoint)
                .post(payload.toString().toRequestBody("application/json".toMediaType()))

            if (profile.user.isNotBlank() && profile.pass.isNotBlank()) {
                val creds = "${profile.user}:${profile.pass}"
                val authHeader = "Basic " + Base64.encodeToString(creds.toByteArray(), Base64.NO_WRAP)
                requestBuilder.header("Authorization", authHeader)
            }

            client.newCall(requestBuilder.build()).execute().use { response ->
                if (response.isSuccessful) {
                    Result.success(true)
                } else {
                    Result.failure(Exception("Error enviando Ntfy: ${response.code}"))
                }
            }
        } catch (e: Exception) {
            Log.e("NtfyService", "Error enviando ntfy: ${e.message}", e)
            Result.failure(e)
        }
    }
}
