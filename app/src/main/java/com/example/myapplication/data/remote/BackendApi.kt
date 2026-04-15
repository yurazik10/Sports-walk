package com.example.myapplication.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

object BackendApi {

    private const val BASE_URL = "http://192.168.0.145:80/api/"
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val client = OkHttpClient()

    fun normalizeMediaUrl(raw: String?): String? {
        val value = raw?.trim()?.takeIf { it.isNotBlank() } ?: return null
        val lower = value.lowercase()
        if (lower.startsWith("http://") || lower.startsWith("https://")) return value

        val baseNoSlash = BASE_URL.removeSuffix("/")
        if (value.startsWith("/")) {
            val origin = baseNoSlash.substringBefore("/api")
            return origin + value
        }
        return "$baseNoSlash/$value"
    }

    suspend fun postJson(
        endpoint: String,
        payload: JSONObject = JSONObject(),
        token: String? = null
    ): JSONObject = withContext(Dispatchers.IO) {
        val body = payload.toString().toRequestBody(jsonMediaType)
        val requestBuilder = Request.Builder()
            .url(BASE_URL + endpoint)
            .post(body)
            .addHeader("Content-Type", "application/json")
            .addHeader("Accept", "application/json")

        if (!token.isNullOrBlank()) {
            requestBuilder.addHeader("Authorization", "Bearer $token")
        }

        client.newCall(requestBuilder.build()).execute().use { response ->
            val responseBody = response.body?.string().orEmpty()
            if (responseBody.isBlank()) {
                throw IllegalStateException("Empty server response")
            }
            JSONObject(responseBody)
        }
    }
}
