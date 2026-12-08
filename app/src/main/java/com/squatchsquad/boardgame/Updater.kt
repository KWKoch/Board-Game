package com.squatchsquad.boardgame

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

// Downloads the APK into the app cache and reports progress from 0 to 1.
suspend fun downloadApk(
    context: Context,
    url: String,
    expectedSize: Long,
    onProgress: (Float) -> Unit
): File = withContext(Dispatchers.IO) {
    val dir = File(context.cacheDir, "updates")
    dir.mkdirs()
    val file = File(dir, "board-game.apk")

    // A finished copy from an earlier try can be reused.
    if (expectedSize > 0 && file.exists() && file.length() == expectedSize) {
        onProgress(1f)
        return@withContext file
    }
    dir.listFiles()?.forEach { it.delete() }

    val conn = URL(url).openConnection() as HttpURLConnection
    conn.connectTimeout = 10000
    conn.readTimeout = 15000
    conn.instanceFollowRedirects = true
    try {
        if (conn.responseCode != 200) throw IOException("Server said ${conn.responseCode}")
        val total = if (conn.contentLengthLong > 0) conn.contentLengthLong else expectedSize
        conn.inputStream.use { input ->
            file.outputStream().use { out ->
                val buf = ByteArray(32 * 1024)
                var done = 0L
                var lastPct = -1
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    out.write(buf, 0, n)
                    done += n
                    if (total > 0) {
                        val pct = (done * 100 / total).toInt()
                        if (pct != lastPct) {
                            lastPct = pct
                            onProgress(pct / 100f)
                        }
                    }
                }
            }
        }
    } finally {
        conn.disconnect()
    }
    file
}

// Hands the APK to Android's installer. Returns false if the app still needs the
// "install unknown apps" permission, in which case the settings page is opened.
fun launchInstaller(context: Context, file: File): Boolean {
    if (!context.packageManager.canRequestPackageInstalls()) {
        val settings = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(settings)
        return false
    }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val install = Intent(Intent.ACTION_VIEW)
        .setDataAndType(uri, "application/vnd.android.package-archive")
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    context.startActivity(install)
    return true
}
