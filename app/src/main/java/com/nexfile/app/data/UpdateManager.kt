package com.nexfile.app.data

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.FileProvider
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.nexfile.app.BuildConfig
import com.nexfile.app.MainActivity
import com.nexfile.app.R
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.TimeUnit

data class UpdateInfo(
    val versionName: String,
    val build: Int,
    val notes: String,
    val apkUrl: String
)

sealed interface UpdateCheck {
    data class Available(val info: UpdateInfo) : UpdateCheck
    data object UpToDate : UpdateCheck
    data class Failed(val message: String) : UpdateCheck
}

/** Checks GitHub Releases for a newer NexFile build, downloads it and opens the installer. */
object UpdateManager {

    const val RELEASE_API = "https://api.github.com/repos/MahmudUday/NexFile/releases/tags/latest"
    const val APK_URL = "https://github.com/MahmudUday/NexFile/releases/download/latest/NexFile.apk"
    const val VERSION_JSON_URL = "https://github.com/MahmudUday/NexFile/releases/download/latest/version.json"
    private const val CHANNEL_ID = "nexfile_updates"
    private const val NOTIFICATION_ID = 4201
    private const val WORK_NAME = "nexfile_update_check"
    private val BUILD_REGEX = Regex("\\(build\\s+(\\d+)\\)", RegexOption.IGNORE_CASE)
    private val VERSION_REGEX = Regex("NexFile\\s+v?([0-9][0-9A-Za-z._-]*)\\s*\\(", RegexOption.IGNORE_CASE)

    fun check(): UpdateCheck {
        // First try the release asset (not rate limited). The GitHub API allows only 60 calls
        // per hour per IP, so it often returns 403 on shared mobile networks.
        checkVersionJson()?.let { return it }
        return try {
            checkReleaseApi()
        } catch (e: Exception) {
            val msg = e.message ?: "Could not check for updates"
            UpdateCheck.Failed(
                if (msg.contains("403")) "GitHub blocked the check for now (rate limit, error 403). Please try again later."
                else msg
            )
        }
    }

    private fun checkVersionJson(): UpdateCheck? {
        return try {
            val json = httpGet(VERSION_JSON_URL)
            val obj = JSONObject(json)
            val build = obj.optInt("build", 0)
            if (build <= 0) return null
            val version = obj.optString("version", BuildConfig.VERSION_NAME)
            val notes = obj.optString("notes", "").trim()
            val url = obj.optString("apk", APK_URL).ifBlank { APK_URL }
            val info = UpdateInfo(versionName = version, build = build, notes = notes, apkUrl = url)
            if (build > BuildConfig.VERSION_CODE) UpdateCheck.Available(info) else UpdateCheck.UpToDate
        } catch (_: Exception) {
            null
        }
    }

    private fun checkReleaseApi(): UpdateCheck {
        return try {
            val json = httpGet(RELEASE_API)
            val obj = JSONObject(json)
            val name = obj.optString("name", "")
            val body = obj.optString("body", "")
            val build = BUILD_REGEX.find(name)?.groupValues?.getOrNull(1)?.toIntOrNull()
                ?: BUILD_REGEX.find(body)?.groupValues?.getOrNull(1)?.toIntOrNull()
                ?: return UpdateCheck.Failed("Could not read the latest build number")
            val version = VERSION_REGEX.find(name)?.groupValues?.getOrNull(1) ?: BuildConfig.VERSION_NAME
            val url = obj.optJSONArray("assets")
                ?.let { arr ->
                    (0 until arr.length())
                        .map { arr.optJSONObject(it) }
                        .firstOrNull { it?.optString("name") == "NexFile.apk" }
                        ?.optString("browser_download_url")
                }
                ?.takeIf { it.isNotBlank() } ?: APK_URL
            val notes = body.lineSequence()
                .filter { line -> !line.startsWith("Commit:", ignoreCase = true) && !line.startsWith("Signed with", ignoreCase = true) }
                .joinToString("\n")
                .trim()
            val info = UpdateInfo(versionName = version, build = build, notes = notes, apkUrl = url)
            if (build > BuildConfig.VERSION_CODE) UpdateCheck.Available(info) else UpdateCheck.UpToDate
        } catch (e: Exception) {
            UpdateCheck.Failed(e.message ?: "Could not check for updates")
        }
    }

    private fun openConnection(url: String): HttpURLConnection {
        return (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            instanceFollowRedirects = false
            useCaches = false
            connectTimeout = 15000
            readTimeout = 30000
            setRequestProperty("User-Agent", "NexFile/${BuildConfig.VERSION_NAME}")
            setRequestProperty("Cache-Control", "no-cache")
        }
    }

    /** Opens a GitHub download link and follows redirects by hand (GitHub moves files to another host). */
    private fun openWithRedirects(url: String): HttpURLConnection {
        var current = url
        for (hop in 0 until 5) {
            val conn = openConnection(current)
            val code = conn.responseCode
            if (code in 300..399) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (location.isNullOrBlank()) throw IllegalStateException("Server returned $code")
                current = if (location.startsWith("http")) location else URL(URL(current), location).toString()
                continue
            }
            if (code !in 200..299) {
                conn.disconnect()
                throw IllegalStateException("Server returned $code")
            }
            return conn
        }
        throw IllegalStateException("Too many redirects")
    }

    private fun httpGet(url: String): String {
        val conn = openWithRedirects(url).apply {
            setRequestProperty("Accept", "application/vnd.github+json")
        }
        try {
            return conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    /** The update file already downloaded on this device, if it is complete. */
    fun existingDownload(context: Context): File? {
        val file = File(updateDir(context), "NexFile-update.apk")
        return if (file.isFile && file.length() > 100_000L) file else null
    }

    fun updateDir(context: Context): File {
        val base = context.getExternalFilesDir(null) ?: context.filesDir
        val dir = File(base, "updates")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    /** Downloads the newest APK. Returns the file or throws with a short message. */
    fun download(context: Context, url: String, onProgress: (Int) -> Unit): File {
        val dest = File(updateDir(context), "NexFile-update.apk")
        val part = File(updateDir(context), "NexFile-update.apk.part")
        val conn = try {
            openWithRedirects(url)
        } catch (e: IllegalStateException) {
            val msg = e.message ?: ""
            if (msg.startsWith("Server returned")) throw IllegalStateException("Download failed (${msg.removePrefix("Server returned ")})")
            throw e
        }
        try {
            val total = conn.contentLengthLong
            var done = 0L
            var lastPercent = -1
            conn.inputStream.use { input ->
                part.outputStream().use { output ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val n = input.read(buf)
                        if (n <= 0) break
                        output.write(buf, 0, n)
                        done += n
                        if (total > 0) {
                            val p = ((done * 100) / total).toInt().coerceIn(0, 100)
                            if (p != lastPercent) {
                                lastPercent = p
                                onProgress(p)
                            }
                        }
                    }
                    output.flush()
                }
            }
            if (part.length() < 100_000L) {
                part.delete()
                throw IllegalStateException("Downloaded file looks incomplete")
            }
            // An APK is a ZIP file: it must start with "PK". This catches error pages saved by mistake.
            val magic = ByteArray(2)
            FileInputStream(part).use { it.read(magic) }
            if (magic[0] != 'P'.code.toByte() || magic[1] != 'K'.code.toByte()) {
                part.delete()
                throw IllegalStateException("The downloaded file is not an APK. Please try again later.")
            }
            if (dest.exists()) dest.delete()
            if (!part.renameTo(dest)) throw IllegalStateException("Could not save the update file")
            onProgress(100)
            return dest
        } finally {
            conn.disconnect()
        }
    }

    /** Opens the system installer for the downloaded APK. Returns an error message, or null if the installer opened. */
    fun install(context: Context, apk: File): String? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                !context.packageManager.canRequestPackageInstalls()
            ) {
                val intent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}")
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                return "Allow \"Install unknown apps\" for NexFile, then tap Install update again"
            }
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.provider", apk)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            null
        } catch (e: Exception) {
            "Could not open the installer: ${e.message ?: "unknown error"}"
        }
    }

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "App updates",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Tells you when a new NexFile build is available"
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    /**
     * Posts (or refreshes) the status-bar notification about a new build. It stays in the
     * notification bar every time the app is opened while an update is waiting, and it is
     * removed once the app is up to date again.
     */
    fun notifyUpdate(context: Context, info: UpdateInfo) {
        ensureChannel(context)
        try {
            val intent = Intent(context, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            val pending = PendingIntent.getActivity(
                context,
                NOTIFICATION_ID,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val summary = info.notes.lines()
                .map { it.trim().trimStart('-', '•', '*').trim() }
                .filter { it.isNotEmpty() && !(it.endsWith(":") && it.length < 48) }
                .take(4)
                .joinToString("\n") { "• $it" }
            val big = buildString {
                append("NexFile ${info.versionName} (build ${info.build}) is ready.\n")
                if (summary.isNotBlank()) append(summary).append("\n")
                append("Tap to open NexFile and update.")
            }
            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification)
                .setColor(0xFF6E8BFF.toInt())
                .setContentTitle("Update available · NexFile ${info.versionName}")
                .setContentText("Build ${info.build} is ready. Tap to update.")
                .setStyle(NotificationCompat.BigTextStyle().bigText(big))
                .setContentIntent(pending)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setCategory(NotificationCompat.CATEGORY_STATUS)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .build()
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
            Prefs(context).notifiedBuild = info.build
        } catch (_: SecurityException) {
            // Notification permission not granted; the update prompt still shows inside the app.
        } catch (_: Exception) {
        }
    }

    /** Removes the "update available" notification once the app is on the latest build. */
    fun cancelNotification(context: Context) {
        try {
            NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
        } catch (_: Exception) {
        }
    }

    /** Schedules (or cancels) the background check that runs about every 12 hours. */
    fun schedule(context: Context, enabled: Boolean) {
        try {
            val wm = WorkManager.getInstance(context)
            if (!enabled) {
                wm.cancelUniqueWork(WORK_NAME)
                return
            }
            val request = PeriodicWorkRequestBuilder<UpdateWorker>(12, TimeUnit.HOURS)
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .build()
                )
                .build()
            wm.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
        } catch (_: Exception) {
        }
    }
}

/** Reads an image size without decoding the whole bitmap. */
fun imageDimensions(file: File): Pair<Int, Int>? {
    return try {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, opts)
        if (opts.outWidth > 0 && opts.outHeight > 0) opts.outWidth to opts.outHeight else null
    } catch (_: Exception) {
        null
    }
}
