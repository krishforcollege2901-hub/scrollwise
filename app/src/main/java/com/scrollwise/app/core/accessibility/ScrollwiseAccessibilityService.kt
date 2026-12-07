package com.scrollwise.app.core.accessibility

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.view.accessibility.AccessibilityEvent
import android.view.inputmethod.InputMethodManager
import com.scrollwise.app.core.utils.MonotonicClock
import com.scrollwise.app.core.utils.WallClock
import com.scrollwise.app.counter.detector.DetectionEngine
import com.scrollwise.app.counter.detector.ShortFormDetector
import com.scrollwise.app.counter.diagnostics.DiagnosticsRepository
import com.scrollwise.app.counter.tracker.ReelTracker
import com.scrollwise.app.experience.ExperienceCoordinator
import com.scrollwise.app.settings.ScrollwisePreferences
import com.scrollwise.app.fallback.FallbackCounterService
import com.scrollwise.app.core.permissions.PermissionUtils
import com.scrollwise.app.di.ApplicationScope
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import javax.inject.Inject

/**
 * Primary counting tier. Does no detection itself: it forwards events from supported packages to the
 * rate-limited [DetectionEngine] and finalizes tracking when the user leaves or the screen turns off.
 * Connect/disconnect ordering is owned by [ServiceLifecycleCoordinator].
 */
@AndroidEntryPoint
class ScrollwiseAccessibilityService : AccessibilityService() {

    @Inject lateinit var tracker: ReelTracker
    @Inject lateinit var detectors: @JvmSuppressWildcards List<ShortFormDetector>
    @Inject lateinit var diagnostics: DiagnosticsRepository
    @Inject lateinit var clock: MonotonicClock
    @Inject lateinit var wall: WallClock
    @Inject lateinit var experience: ExperienceCoordinator
    @Inject lateinit var prefs: ScrollwisePreferences
    @field:ApplicationScope @Inject lateinit var appScope: CoroutineScope

    private lateinit var lifecycle: ServiceLifecycleCoordinator
    private var imePackages: Set<String> = emptySet()

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == Intent.ACTION_SCREEN_OFF) {
                experience.hideOverlay()
                lifecycle.flush("screen-off")
            }
        }
    }

    override fun onCreate() {
        super.onCreate() // Hilt injects here
        lifecycle = ServiceLifecycleCoordinator(
            scope = appScope,
            resetState = { reason ->
                tracker.flushAll(reason)
                detectors.forEach { it.reset() }
            },
            createEngine = {
                DetectionEngine(
                    scope = appScope,
                    detectors = detectors,
                    tracker = tracker,
                    diagnostics = diagnostics,
                    clock = clock,
                    wall = wall,
                    rootProvider = { rootInActiveWindow },
                    experience = experience
                )
            },
            receiver = object : ReceiverHandle {
                override fun register() {
                    registerReceiver(screenReceiver, IntentFilter(Intent.ACTION_SCREEN_OFF))
                }

                override fun unregister() {
                    try {
                        unregisterReceiver(screenReceiver)
                    } catch (_: IllegalArgumentException) {
                        // already unregistered
                    }
                }
            },
            onConnectionChanged = { diagnostics.setServiceConnected(it) }
        )
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        FallbackCounterService.stop(this)
        imePackages = loadImePackages()
        lifecycle.onConnected()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val pkg = event.packageName?.toString() ?: return
        if (detectors.any { it.supports(pkg) }) {
            if (prefs.isAppEnabled(pkg)) lifecycle.offer(pkg) else lifecycle.flush("app-disabled")
            return
        }
        // A different app took the foreground: the reel we were tracking has been left.
        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED && isForeignApp(pkg)) {
            lifecycle.flush("app-switch")
        }
    }

    override fun onInterrupt() {
        // Nothing to do; state is finalized on app switch / screen off / unbind.
    }

    override fun onUnbind(intent: Intent?): Boolean {
        lifecycle.shutdown("service-unbound")
        if (prefs.fallbackEnabled && PermissionUtils.hasUsageAccess(this)) FallbackCounterService.start(this)
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        lifecycle.shutdown("service-destroyed")
        super.onDestroy()
    }

    private fun isForeignApp(pkg: String): Boolean =
        pkg != packageName && pkg != "android" && pkg != "com.android.systemui" && pkg !in imePackages

    private fun loadImePackages(): Set<String> = try {
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.enabledInputMethodList.map { it.packageName }.toSet()
    } catch (_: Throwable) {
        emptySet()
    }
}
