package com.assistivetouch.app.util

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.core.content.FileProvider
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * In-app update flow for sideloaded releases.
 *
 * Research (grandcentrix in-app updater + Android install docs):
 *  1. Query `api.github.com/repos/nbhunter/AssistiveTouch-/releases/latest`
 *     and compare the tag against the installed `versionName`.
 *  2. Download the APK into internal `filesDir`.
 *  3. Hand it to the system installer through a [FileProvider] URI with
 *     `FLAG_GRANT_READ_URI_PERMISSION`.
 *  4. API 26+: the user must grant `REQUEST_INSTALL_PACKAGES` per source
 *     (`Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES`) — we gate on
 *     `canRequestPackageInstalls()` and deep-link to the toggle.
 *
 * Safety: updates ride HTTPS from GitHub, and Android itself refuses to
 * install an update whose signer does not match the installed app — our
 * stable release key (see keystore/) makes in-place upgrades seamless.
 */
object UpdateChecker {

    private const val RELEASES_URL =
        "https://api.github.com/repos/nbhunter/AssistiveTouch-/releases/latest"
    private const val CONNECT_TIMEOUT_MS = 15_000
    private const val READ_TIMEOUT_MS = 30_000

    /** Latest published release, or null when offline / rate-limited. */
    data class Latest(val version: String, val apkUrl: String?, val pageUrl: String)

    /** Installed versionName, e.g. "1.6.0". */
    fun currentVersion(context: Context): String = try {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "0.0.0"
    } catch (_: Throwable) {
        "0.0.0"
    }

    /** Network call — must run off the main thread. */
    fun fetchLatest(): Latest? {
        val conn = URL(RELEASES_URL).openConnection() as HttpURLConnection
        return try {
            conn.connectTimeout = CONNECT_TIMEOUT_MS
            conn.readTimeout = READ_TIMEOUT_MS
            conn.setRequestProperty("Accept", "application/vnd.github+json")
            if (conn.responseCode != 200) return null
            val json = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
            val tag = json.optString("tag_name").removePrefix("v")
            if (tag.isBlank()) return null
            val apk = json.optJSONArray("assets")?.let { arr ->
                (0 until arr.length())
                    .map { arr.getJSONObject(it) }
                    .firstOrNull {
                        it.optString("name").endsWith(".apk") &&
                            it.optString("name").startsWith("AssistiveTouch")
                    }
                    ?.optString("browser_download_url")
                    ?.takeIf { it.isNotBlank() }
            }
            Latest(tag, apk, json.optString("html_url").ifBlank { RELEASES_URL })
        } catch (_: Throwable) {
            null
        } finally {
            conn.disconnect()
        }
    }

    /** Semver-ish numeric comparison: "1.6.0" > "1.5.0". */
    fun isNewer(remote: String, local: String): Boolean {
        fun parts(v: String) = v.split('.', '-', '+').map { it.toIntOrNull() ?: 0 }
        val a = parts(remote)
        val b = parts(local)
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }

    /** Download the APK to internal storage — background thread. */
    fun download(context: Context, url: String, onDone: (File?) -> Unit) {
        Thread {
            val dest = File(context.filesDir, "update.apk")
            try {
                dest.delete()
                val conn = URL(url).openConnection() as HttpURLConnection
                conn.connectTimeout = CONNECT_TIMEOUT_MS
                conn.readTimeout = READ_TIMEOUT_MS
                if (conn.responseCode != 200) {
                    onDone(null)
                    return@Thread
                }
                conn.inputStream.use { input ->
                    dest.outputStream().use { output -> input.copyTo(output) }
                }
                onDone(dest)
            } catch (_: Throwable) {
                dest.delete()
                onDone(null)
            }
        }.start()
    }

    /**
     * Launch the package installer for a downloaded APK. Returns false when
     * the per-source install permission is missing (caller shows the hint and
     * opens the grant screen via [openInstallPermission]).
     */
    fun install(context: Context, apk: File): Boolean {
        if (!apk.exists() || apk.length() == 0L) return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !context.packageManager.canRequestPackageInstalls()
        ) {
            return false
        }
        return try {
            val uri = FileProvider.getUriForFile(
                context, "${context.packageName}.fileprovider", apk,
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Throwable) {
            false
        }
    }

    /** Deep-link to "install unknown apps" for our package (API 26+). */
    fun openInstallPermission(context: Context) {
        try {
            context.startActivity(
                Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}"),
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        } catch (_: Throwable) {
            // OEMs may block it; the toast hint still explains what to do
        }
    }

    /** Run [block] off the main thread, then [onResult] on the main thread. */
    fun background(block: () -> Unit, onResult: () -> Unit) {
        Thread {
            try {
                block()
            } finally {
                Handler(Looper.getMainLooper()).post(onResult)
            }
        }.start()
    }
}
