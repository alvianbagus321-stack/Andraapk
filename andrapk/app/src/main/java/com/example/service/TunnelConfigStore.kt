package com.example.service

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class TunnelMode(val id: String) {
    CLOUDFLARE_QUICK("cloudflare_quick"),
    PERMANENT_PROXY("permanent_proxy");

    companion object {
        fun fromId(raw: String?): TunnelMode =
            entries.firstOrNull { it.id == raw } ?: CLOUDFLARE_QUICK
    }
}

data class TunnelConfig(
    val mode: TunnelMode = TunnelMode.CLOUDFLARE_QUICK,
    val permanentTunnelUrl: String = "",
    val permanentSyncSecret: String = "",
    val permanentDeviceId: String = "default",
    val autoSyncToProxy: Boolean = true,
    val lastQuickTunnelUrl: String = "",
    val lastSyncStatus: String = "idle", // "idle" | "syncing" | "synced" | "error"
    val lastSyncMessage: String = "",
    val lastSyncTime: Long = 0L
) {
    fun normalizedPermanentBaseUrl(): String =
        permanentTunnelUrl.trim().trimEnd('/').removeSuffix("/mcp").trimEnd('/')

    fun permanentMcpEndpoint(): String {
        val base = normalizedPermanentBaseUrl()
        return if (base.isBlank()) "" else "$base/mcp"
    }

    fun isValidPermanentUrl(): Boolean {
        val base = normalizedPermanentBaseUrl()
        return base.startsWith("https://", ignoreCase = true) && base.length > "https://".length
    }
}

/**
 * Penyimpanan persisten konfigurasi Dual-Mode Tunnel & Permanent Cloud Proxy.
 */
object TunnelConfigStore {
    private const val PREFS_NAME = "andra_tunnel_config"
    private const val KEY_MODE = "tunnel_mode"
    private const val KEY_PERMANENT_URL = "permanent_tunnel_url"
    private const val KEY_SYNC_SECRET = "permanent_sync_secret"
    private const val KEY_DEVICE_ID = "permanent_device_id"
    private const val KEY_AUTO_SYNC = "permanent_auto_sync"
    private const val KEY_LAST_QUICK_URL = "last_quick_tunnel_url"
    private const val KEY_LAST_SYNC_STATUS = "last_sync_status"
    private const val KEY_LAST_SYNC_MESSAGE = "last_sync_message"
    private const val KEY_LAST_SYNC_TIME = "last_sync_time"

    @Volatile
    private var initialized = false
    private var prefs: SharedPreferences? = null

    private val _config = MutableStateFlow(TunnelConfig())
    val config: StateFlow<TunnelConfig> = _config.asStateFlow()

    fun init(context: Context) {
        if (initialized && prefs != null) return
        synchronized(this) {
            if (initialized && prefs != null) return
            val sp = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs = sp
            _config.value = TunnelConfig(
                mode = TunnelMode.fromId(sp.getString(KEY_MODE, TunnelMode.CLOUDFLARE_QUICK.id)),
                permanentTunnelUrl = sp.getString(KEY_PERMANENT_URL, "").orEmpty(),
                permanentSyncSecret = sp.getString(KEY_SYNC_SECRET, "").orEmpty(),
                permanentDeviceId = sp.getString(KEY_DEVICE_ID, "default").orEmpty().ifBlank { "default" },
                autoSyncToProxy = sp.getBoolean(KEY_AUTO_SYNC, true),
                lastQuickTunnelUrl = sp.getString(KEY_LAST_QUICK_URL, "").orEmpty(),
                lastSyncStatus = sp.getString(KEY_LAST_SYNC_STATUS, "idle").orEmpty().ifBlank { "idle" },
                lastSyncMessage = sp.getString(KEY_LAST_SYNC_MESSAGE, "").orEmpty(),
                lastSyncTime = sp.getLong(KEY_LAST_SYNC_TIME, 0L)
            )
            initialized = true
        }
    }

    private fun update(context: Context, transform: (TunnelConfig) -> TunnelConfig): TunnelConfig {
        init(context)
        val next = transform(_config.value)
        _config.value = next
        prefs?.edit()?.apply {
            putString(KEY_MODE, next.mode.id)
            putString(KEY_PERMANENT_URL, next.permanentTunnelUrl)
            putString(KEY_SYNC_SECRET, next.permanentSyncSecret)
            putString(KEY_DEVICE_ID, next.permanentDeviceId)
            putBoolean(KEY_AUTO_SYNC, next.autoSyncToProxy)
            putString(KEY_LAST_QUICK_URL, next.lastQuickTunnelUrl)
            putString(KEY_LAST_SYNC_STATUS, next.lastSyncStatus)
            putString(KEY_LAST_SYNC_MESSAGE, next.lastSyncMessage)
            putLong(KEY_LAST_SYNC_TIME, next.lastSyncTime)
            apply()
        }
        return next
    }

    fun setMode(context: Context, mode: TunnelMode): TunnelConfig =
        update(context) { it.copy(mode = mode) }

    fun savePermanentSettings(
        context: Context,
        permanentUrl: String,
        syncSecret: String,
        autoSyncToProxy: Boolean,
        deviceId: String = _config.value.permanentDeviceId
    ): TunnelConfig {
        val cleanUrl = permanentUrl.trim().trimEnd('/').removeSuffix("/mcp").trimEnd('/')
        val cleanSecret = syncSecret.trim()
        val cleanDevice = deviceId.trim().ifBlank { "default" }
        return update(context) { prev ->
            val urlChanged = !prev.normalizedPermanentBaseUrl().equals(cleanUrl, ignoreCase = true)
            prev.copy(
                permanentTunnelUrl = cleanUrl,
                permanentSyncSecret = cleanSecret,
                permanentDeviceId = cleanDevice,
                autoSyncToProxy = autoSyncToProxy,
                lastSyncStatus = if (urlChanged) "idle" else prev.lastSyncStatus,
                lastSyncMessage = if (urlChanged) "" else prev.lastSyncMessage
            )
        }
    }

    fun setLastQuickTunnelUrl(context: Context, url: String) {
        update(context) { it.copy(lastQuickTunnelUrl = url.trim().trimEnd('/')) }
    }

    fun setSyncState(context: Context, status: String, message: String = "") {
        update(context) {
            it.copy(
                lastSyncStatus = status,
                lastSyncMessage = message,
                lastSyncTime = if (status == "synced") System.currentTimeMillis() else it.lastSyncTime
            )
        }
    }
}
