package com.nexfile.app.data

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.nexfile.app.MainActivity
import com.nexfile.app.R
import java.util.concurrent.TimeUnit

/**
 * Periodic cleanup reminder. It never deletes anything by itself: it scans for junk and
 * posts a notification so the user can review and confirm the cleanup in the app.
 */
class CleanupWorker(appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return try {
            val store = ToolStore(applicationContext)
            if (!store.scheduledCleanup) return Result.success()
            val root = FileRepository.root
            val caches = StorageAnalyzer.scanCaches(root) { false }
            val emptyFolders = FileTools.findEmptyFolders(root)
            val junkBytes = caches.sumOf { it.bytes }
            if (junkBytes <= 0L && emptyFolders.isEmpty()) return Result.success()
            CleanupScheduler.notifyJunk(applicationContext, junkBytes, caches.size, emptyFolders.size)
            Result.success()
        } catch (_: Exception) {
            Result.success()
        }
    }
}

object CleanupScheduler {
    private const val CHANNEL_ID = "nexfile_cleanup"
    private const val NOTIFICATION_ID = 4210
    private const val WORK_NAME = "nexfile_cleanup_check"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                manager.createNotificationChannel(
                    NotificationChannel(
                        CHANNEL_ID,
                        "Cleanup reminders",
                        NotificationManager.IMPORTANCE_DEFAULT
                    ).apply {
                        description = "Tells you when junk files can be cleaned"
                    }
                )
            }
        }
    }

    fun notifyJunk(context: Context, junkBytes: Long, cacheGroups: Int, emptyFolders: Int) {
        try {
            if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return
            ensureChannel(context)
            val intent = Intent(context, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            val pending = PendingIntent.getActivity(
                context,
                NOTIFICATION_ID,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val text = buildString {
                append("About ${FileRepository.formatSize(junkBytes)} of junk found")
                if (cacheGroups > 0) append(" in $cacheGroups cache folder${if (cacheGroups == 1) "" else "s"}")
                if (emptyFolders > 0) append(" and $emptyFolders empty folder${if (emptyFolders == 1) "" else "s"}")
                append(". Open NexFile → Tools → Cleanup to review and confirm.")
            }
            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle("NexFile cleanup reminder")
                .setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setContentIntent(pending)
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .build()
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {
        } catch (_: Exception) {
        }
    }

    fun schedule(context: Context, enabled: Boolean) {
        try {
            val wm = WorkManager.getInstance(context)
            if (!enabled) {
                wm.cancelUniqueWork(WORK_NAME)
                return
            }
            ensureChannel(context)
            val request = PeriodicWorkRequestBuilder<CleanupWorker>(24, TimeUnit.HOURS).build()
            wm.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
        } catch (_: Exception) {
        }
    }
}
