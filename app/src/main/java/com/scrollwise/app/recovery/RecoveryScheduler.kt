package com.scrollwise.app.recovery

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

object RecoveryScheduler {
    fun schedule(context: Context) {
        val wm = WorkManager.getInstance(context)
        wm.enqueue(OneTimeWorkRequestBuilder<FallbackHeartbeatWorker>().build())
        wm.enqueue(OneTimeWorkRequestBuilder<PermissionHealthWorker>().build())
        wm.enqueueUniquePeriodicWork(
            "fallback_heartbeat",
            ExistingPeriodicWorkPolicy.UPDATE,
            PeriodicWorkRequestBuilder<FallbackHeartbeatWorker>(15, TimeUnit.MINUTES).build()
        )
        wm.enqueueUniquePeriodicWork(
            "permission_health",
            ExistingPeriodicWorkPolicy.UPDATE,
            PeriodicWorkRequestBuilder<PermissionHealthWorker>(3, TimeUnit.HOURS).build()
        )
    }
}
