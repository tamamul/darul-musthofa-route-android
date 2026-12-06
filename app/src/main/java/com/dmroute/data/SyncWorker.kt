package com.dmroute.data

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters

class SyncWorker(c: Context, p: WorkerParameters) : CoroutineWorker(c, p) {
    override suspend fun doWork(): Result {
        val repo = Repository(applicationContext)
        if (repo.prefs.token.isEmpty()) return Result.success()
        return if (repo.sync().isSuccess) Result.success() else Result.retry()
    }
}