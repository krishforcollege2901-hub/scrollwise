package com.scrollwise.app.fallback

import android.app.Service
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.media.AudioPlaybackConfiguration
import android.os.Handler
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import android.os.Looper
import com.scrollwise.app.core.model.DetectionResult
import com.scrollwise.app.core.model.SupportedApps
import com.scrollwise.app.core.permissions.PermissionUtils
import com.scrollwise.app.counter.diagnostics.DiagnosticsRepository
import com.scrollwise.app.counter.tracker.ReelTracker
import com.scrollwise.app.settings.ScrollwisePreferences
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject
import com.scrollwise.app.di.ApplicationScope

@AndroidEntryPoint
class FallbackCounterService : Service() {
    @Inject lateinit var tracker: ReelTracker
    @Inject lateinit var diagnostics: DiagnosticsRepository
    @Inject lateinit var prefs: ScrollwisePreferences
    @field:ApplicationScope @Inject lateinit var scope: CoroutineScope

    private var loop: Job? = null
    private var foregroundPkg: String? = null
    private val audioManager by lazy { getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    private val callback = object : AudioManager.AudioPlaybackCallback() {
        override fun onPlaybackConfigChanged(configs: MutableList<AudioPlaybackConfiguration>?) {
            val pkg = foregroundPkg ?: return
            if (diagnostics.serviceConnected.value || !prefs.fallbackEnabled) return
            val active = configs.orEmpty().firstOrNull { it.isActive }
            if (active != null && isSupported(pkg) && prefs.isAppEnabled(pkg)) {
                scope.launch {
                    tracker.onDetection(pkg, DetectionResult.reel("fallback:${pkg}:${active.hashCode()}"))
                }
            } else {
                scope.launch { tracker.flushAll("fallback-audio-stop") }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(NotificationChannel(CHANNEL_ID, "Fallback counting", NotificationManager.IMPORTANCE_LOW))
        startForeground(NOTIFICATION_ID, NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle("Scrollwise fallback counting")
            .setContentText("Approximate counting is active while Accessibility is unavailable.")
            .setOngoing(true)
            .build())
        audioManager.registerAudioPlaybackCallback(callback, Handler(Looper.getMainLooper()))
        loop = scope.launch {
            val usage = getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
            var lastQuery = System.currentTimeMillis() - 30 * 60_000L
            while (true) {
                if (!diagnostics.serviceConnected.value && prefs.fallbackEnabled && PermissionUtils.hasUsageAccess(this@FallbackCounterService)) {
                    val now = System.currentTimeMillis()
                    val events = usage.queryEvents((lastQuery - 10_000L).coerceAtLeast(now - 30 * 60_000L), now)
                    val e = UsageEvents.Event()
                    while (events.hasNextEvent()) {
                        events.getNextEvent(e)
                        if (e.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND || e.eventType == UsageEvents.Event.ACTIVITY_RESUMED) {
                            foregroundPkg = e.packageName
                        }
                    }
                    lastQuery = now
                }
                delay(5_000L)
            }
        }
    }

    override fun onDestroy() {
        loop?.cancel()
        try { audioManager.unregisterAudioPlaybackCallback(callback) } catch (_: Throwable) {}
        scope.launch { tracker.flushAll("fallback-service-destroyed") }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (diagnostics.serviceConnected.value || !prefs.fallbackEnabled) {
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    private fun isSupported(pkg: String) = pkg == SupportedApps.INSTAGRAM || pkg == SupportedApps.INSTAGRAM_LITE || pkg == SupportedApps.YOUTUBE ||
        pkg == SupportedApps.FACEBOOK || pkg == SupportedApps.FACEBOOK_LITE || pkg == SupportedApps.SNAPCHAT || pkg in SupportedApps.TIKTOK

    companion object {
        private const val CHANNEL_ID = "scrollwise_fallback"
        private const val NOTIFICATION_ID = 4102
        fun start(context: Context) {
            try { ContextCompat.startForegroundService(context, Intent(context, FallbackCounterService::class.java)) } catch (_: Throwable) {}
        }
        fun stop(context: Context) { context.stopService(Intent(context, FallbackCounterService::class.java)) }
    }
}

