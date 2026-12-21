package com.example.service

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Klien sinkronisasi otomatis URL Cloudflare Quick Tunnel ke endpoint Vercel Proxy (/api/register).
 */
object PermanentTunnelSync {
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    suspend fun syncUpstreamToPermanentHost(
        permanentBaseUrl: String,
        syncSecret: String,
        quickTunnelUrl: String,
        deviceId: String? = null
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val base = permanentBaseUrl.trim().trimEnd('/').removeSuffix("/mcp").trimEnd('/')
            if (!base.startsWith("https://", ignoreCase = true)) {
                return@withContext Result.failure(
                    IllegalArgumentException("Permanent Tunnel URL harus diawali https://")
                )
            }
            if (syncSecret.isBlank()) {
                return@withContext Result.failure(
                    IllegalArgumentException("Sync Secret belum diisi.")
                )
            }
            val cleanUpstream = quickTunnelUrl.trim().trimEnd('/')
            if (!cleanUpstream.startsWith("https://", ignoreCase = true)) {
                return@withContext Result.failure(
                    IllegalArgumentException("URL tunnel upstream tidak valid.")
                )
            }

            val endpoint = "$base/api/register"
            val bodyJson = JSONObject().apply {
                put("tunnelUrl", cleanUpstream)
                if (!deviceId.isNullOrBlank() && deviceId.trim() != "default") {
                    put("deviceId", deviceId.trim())
                }
            }

            val req = Request.Builder()
                .url(endpoint)
                .post(bodyJson.toString().toRequestBody("application/json".toMediaType()))
                .addHeader("X-Sync-Secret", syncSecret.trim())
                .build()

            httpClient.newCall(req).execute().use { resp ->
                val text = resp.body?.string().orEmpty()
                if (resp.isSuccessful) {
                    Result.success(base)
                } else {
                    val reason = when (resp.code) {
                        401 -> "Sync Secret ditolak (HTTP 401)"
                        404 -> "Endpoint /api/register tidak ditemukan (HTTP 404)"
                        else -> "HTTP ${resp.code}: ${text.take(160)}"
                    }
                    Result.failure(IllegalStateException(reason))
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
