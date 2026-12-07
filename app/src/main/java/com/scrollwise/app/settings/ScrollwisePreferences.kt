package com.scrollwise.app.settings

import android.content.Context
import androidx.core.content.edit
import com.scrollwise.app.core.model.SupportedApps
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ScrollwisePreferences @Inject constructor(@ApplicationContext context: Context) {
    private val prefs = context.getSharedPreferences("scrollwise_prefs", Context.MODE_PRIVATE)

    var onboardingComplete: Boolean
        get() = prefs.getBoolean(KEY_ONBOARDING, false)
        set(v) = prefs.edit { putBoolean(KEY_ONBOARDING, v) }

    var dailyLimitEnabled: Boolean
        get() = prefs.getBoolean(KEY_LIMIT_ENABLED, false)
        set(v) = prefs.edit { putBoolean(KEY_LIMIT_ENABLED, v) }

    var dailyLimit: Int
        get() = prefs.getInt(KEY_DAILY_LIMIT, 50).coerceIn(1, 500)
        set(v) = prefs.edit { putInt(KEY_DAILY_LIMIT, v.coerceIn(1, 500)) }

    var overlayEnabled: Boolean
        get() = prefs.getBoolean(KEY_OVERLAY_ENABLED, true)
        set(v) = prefs.edit { putBoolean(KEY_OVERLAY_ENABLED, v) }

    var fallbackEnabled: Boolean
        get() = prefs.getBoolean(KEY_FALLBACK_ENABLED, true)
        set(v) = prefs.edit { putBoolean(KEY_FALLBACK_ENABLED, v) }

    var strictLock: Boolean
        get() = prefs.getBoolean(KEY_STRICT_LOCK, false)
        set(v) = prefs.edit { putBoolean(KEY_STRICT_LOCK, v) }

    var pauseUntilMs: Long
        get() = prefs.getLong(KEY_PAUSE_UNTIL, 0L)
        set(v) = prefs.edit { putLong(KEY_PAUSE_UNTIL, v) }

    var overlayHiddenUntilMs: Long
        get() = prefs.getLong(KEY_OVERLAY_HIDDEN_UNTIL, 0L)
        set(v) = prefs.edit { putLong(KEY_OVERLAY_HIDDEN_UNTIL, v) }

    fun setOverlayPosition(x: Int, y: Int) = prefs.edit {
        putInt(KEY_OVERLAY_X, x)
        putInt(KEY_OVERLAY_Y, y)
    }

    fun overlayX(): Int = prefs.getInt(KEY_OVERLAY_X, 24)
    fun overlayY(): Int = prefs.getInt(KEY_OVERLAY_Y, 320)


    fun isAppEnabled(packageName: String): Boolean = when (packageName) {
        SupportedApps.INSTAGRAM, SupportedApps.INSTAGRAM_LITE -> prefs.getBoolean(KEY_APP_INSTAGRAM, true)
        SupportedApps.YOUTUBE -> prefs.getBoolean(KEY_APP_YOUTUBE, true)
        SupportedApps.FACEBOOK, SupportedApps.FACEBOOK_LITE -> prefs.getBoolean(KEY_APP_FACEBOOK, true)
        SupportedApps.SNAPCHAT -> prefs.getBoolean(KEY_APP_SNAPCHAT, true)
        in SupportedApps.TIKTOK -> prefs.getBoolean(KEY_APP_TIKTOK, true)
        else -> false
    }

    fun setAppEnabled(packageName: String, enabled: Boolean) {
        val key = when (packageName) {
            SupportedApps.INSTAGRAM, SupportedApps.INSTAGRAM_LITE -> KEY_APP_INSTAGRAM
            SupportedApps.YOUTUBE -> KEY_APP_YOUTUBE
            SupportedApps.FACEBOOK, SupportedApps.FACEBOOK_LITE -> KEY_APP_FACEBOOK
            SupportedApps.SNAPCHAT -> KEY_APP_SNAPCHAT
            in SupportedApps.TIKTOK -> KEY_APP_TIKTOK
            else -> return
        }
        prefs.edit { putBoolean(key, enabled) }
    }

    fun setMilestone(date: String, milestone: Int) = prefs.edit {
        putString(KEY_MILESTONE_DAY, date)
        putInt(KEY_MILESTONE, milestone)
    }

    fun milestoneFor(date: String): Int =
        if (prefs.getString(KEY_MILESTONE_DAY, null) == date) prefs.getInt(KEY_MILESTONE, 0) else 0

    companion object {
        private const val KEY_ONBOARDING = "onboarding_complete_v1"
        private const val KEY_LIMIT_ENABLED = "daily_limit_enabled_v1"
        private const val KEY_DAILY_LIMIT = "daily_limit_v1"
        private const val KEY_OVERLAY_ENABLED = "overlay_enabled_v1"
        private const val KEY_FALLBACK_ENABLED = "fallback_enabled_v1"
        private const val KEY_STRICT_LOCK = "strict_lock_v1"
        private const val KEY_PAUSE_UNTIL = "pause_until_v1"
        private const val KEY_OVERLAY_HIDDEN_UNTIL = "overlay_hidden_until_v1"
        private const val KEY_OVERLAY_X = "overlay_x_v1"
        private const val KEY_OVERLAY_Y = "overlay_y_v1"
        private const val KEY_MILESTONE_DAY = "last_milestone_day_v1"
        private const val KEY_MILESTONE = "last_milestone_v1"
        private const val KEY_APP_INSTAGRAM = "app_instagram_enabled_v1"
        private const val KEY_APP_YOUTUBE = "app_youtube_enabled_v1"
        private const val KEY_APP_FACEBOOK = "app_facebook_enabled_v1"
        private const val KEY_APP_SNAPCHAT = "app_snapchat_enabled_v1"
        private const val KEY_APP_TIKTOK = "app_tiktok_enabled_v1"
    }
}
