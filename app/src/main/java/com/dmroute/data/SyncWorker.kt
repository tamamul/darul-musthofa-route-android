package com.dmroute.data

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters

class SyncWorker(c: Context, p: WorkerParameters) : CoroutineWorker(c, p) {
    override suspend fun doWork(): Result =
        if (Repository(applicationContext).sync().isSuccess) Result.success() else Result.retry()
}