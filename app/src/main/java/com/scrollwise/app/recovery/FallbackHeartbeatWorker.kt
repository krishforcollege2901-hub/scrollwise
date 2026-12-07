package com.scrollwise.app.recovery

import android.content.Context
import android.content.Intent
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.scrollwise.app.core.permissions.PermissionUtils
import com.scrollwise.app.fallback.FallbackCounterService

class FallbackHeartbeatWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        if (PermissionUtils.hasUsageAccess(applicationContext)) {
            FallbackCounterService.start(applicationContext)
        } else {
            FallbackCounterService.stop(applicationContext)
        }
        return Result.success()
    }
}
