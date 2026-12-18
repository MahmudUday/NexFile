package com.nexfile.app.data

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters

/** Background check for a newer build. Posts a notification when one is found. */
class UpdateWorker(appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        if (!Prefs(applicationContext).autoUpdateCheck) return Result.success()
        return when (val result = UpdateManager.check()) {
            is UpdateCheck.Available -> {
                UpdateManager.notifyUpdate(applicationContext, result.info)
                Result.success()
            }
            is UpdateCheck.UpToDate -> Result.success()
            is UpdateCheck.Failed -> if (runAttemptCount < 3) Result.retry() else Result.success()
        }
    }
}
