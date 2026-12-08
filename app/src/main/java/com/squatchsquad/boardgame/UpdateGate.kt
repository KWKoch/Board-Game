package com.squatchsquad.boardgame

import android.content.Context
import androidx.core.content.pm.PackageInfoCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

// The gate reads min_version.json from the main branch. Bump minVersionCode there to force an update.
private const val GATE_URL = "https://raw.githubusercontent.com/KWKoch/board-game/main/min_version.json"
const val DEFAULT_UPDATE_URL = "https://github.com/KWKoch/board-game/releases/tag/latest"

private const val PREFS = "update_gate"
private const val KEY_MIN = "min_version_code"
private const val KEY_URL = "update_url"

data class GateInfo(val minVersionCode: Long, val updateUrl: String)

fun installedVersionCode(context: Context): Long {
    val info = context.packageManager.getPackageInfo(context.packageName, 0)
    return PackageInfoCompat.getLongVersionCode(info)
}

// Last minimum version we saw. Lets the gate keep working offline once we have seen a value.
fun cachedGate(context: Context): GateInfo {
    val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    return GateInfo(p.getLong(KEY_MIN, 0L), p.getString(KEY_URL, DEFAULT_UPDATE_URL) ?: DEFAULT_UPDATE_URL)
}

// Returns the fresh value and caches it, or null if the check could not complete (offline etc).
suspend fun refreshGate(context: Context): GateInfo? = withContext(Dispatchers.IO) {
    try {
        val conn = URL(GATE_URL).openConnection() as HttpURLConnection
        conn.connectTimeout = 4000
        conn.readTimeout = 4000
        conn.useCaches = false
        try {
            if (conn.responseCode != 200) return@withContext null
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            val info = GateInfo(
                json.getLong("minVersionCode"),
                json.optString("updateUrl", DEFAULT_UPDATE_URL)
            )
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putLong(KEY_MIN, info.minVersionCode)
                .putString(KEY_URL, info.updateUrl)
                .apply()
            info
        } finally {
            conn.disconnect()
        }
    } catch (e: Exception) {
        null
    }
}
