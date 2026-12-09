package com.azktek.browser

import com.azktek.browser.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

object AiAssistantClient {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .callTimeout(60, TimeUnit.SECONDS)
        .build()

    suspend fun ask(message: String): String = withContext(Dispatchers.IO) {
        val baseUrl = BuildConfig.AI_API_BASE_URL.trim().trimEnd('/')
        require(baseUrl.startsWith("https://")) {
            "AI assistant is not configured. Set AI_API_BASE_URL to your HTTPS backend."
        }

        val payload = JSONObject().put("message", message).toString()
        val request = Request.Builder()
            .url("$baseUrl/v1/assistant")
            .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IllegalStateException("AI service returned HTTP ${response.code}")
            }
            val json = JSONObject(body)
            json.optString("answer").takeIf { it.isNotBlank() }
                ?: throw IllegalStateException("AI service returned an empty answer")
        }
    }
}
