package com.skalabattery.app.data

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

/** Saves one battery reading every ~15 minutes, even when the app is closed. Very cheap. */
class SampleWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        withContext(Dispatchers.IO) {
            SampleStore.record(applicationContext, BatteryReader.read(applicationContext))
        }
        return Result.success()
    }

    companion object {
        fun schedule(ctx: Context) {
            WorkManager.getInstance(ctx).enqueueUniquePeriodicWork(
                "battery-sample",
                ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<SampleWorker>(15, TimeUnit.MINUTES).build(),
            )
        }
    }
}
