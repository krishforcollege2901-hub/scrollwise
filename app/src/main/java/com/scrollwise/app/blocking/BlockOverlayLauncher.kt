package com.scrollwise.app.blocking

import android.content.Context
import android.content.Intent
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BlockOverlayLauncher @Inject constructor(@ApplicationContext private val context: Context) {
    @Volatile private var lastLaunchMs: Long = 0L
    fun show(packageName: String) {
        val now = System.currentTimeMillis()
        if (now - lastLaunchMs < 750L) return
        lastLaunchMs = now
        val intent = Intent(context, BlockReelsOverlayActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            .putExtra(BlockReelsOverlayActivity.EXTRA_PACKAGE, packageName)
        context.startActivity(intent)
    }
}
