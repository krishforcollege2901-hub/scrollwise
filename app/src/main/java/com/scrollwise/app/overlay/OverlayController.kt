package com.scrollwise.app.overlay

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.scrollwise.app.settings.ScrollwisePreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class OverlayController @Inject constructor(
    @ApplicationContext private val context: Context,
    private val prefs: ScrollwisePreferences
) {
    fun showOrUpdate(count: Int) {
        if (!prefs.overlayEnabled || !Settings.canDrawOverlays(context)) return
        ContextCompat.startForegroundService(context, Intent(context, ReelsOverlayService::class.java).putExtra(ReelsOverlayService.EXTRA_COUNT,count))
    }
    fun hide() { context.stopService(Intent(context, ReelsOverlayService::class.java)) }
}
