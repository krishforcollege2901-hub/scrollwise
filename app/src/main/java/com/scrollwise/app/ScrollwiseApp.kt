package com.scrollwise.app

import android.app.Application
import com.scrollwise.app.brain.BrainStateMapper
import com.scrollwise.app.core.utils.DateKeys
import com.scrollwise.app.core.utils.WallClock
import com.scrollwise.app.counter.repository.ReelRepository
import com.scrollwise.app.counter.tracker.TrackerEvent
import com.scrollwise.app.di.ApplicationScope
import com.scrollwise.app.experience.CounterEventBus
import com.scrollwise.app.overlay.OverlayController
import com.scrollwise.app.settings.ScrollwisePreferences
import com.scrollwise.app.recovery.RecoveryScheduler
import com.scrollwise.app.notifications.ScrollwiseNotifier
import com.scrollwise.app.widgets.WidgetUpdater
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.collect
import javax.inject.Inject

@HiltAndroidApp
class ScrollwiseApp : Application() {
    @Inject lateinit var events: CounterEventBus
    @Inject lateinit var repository: ReelRepository
    @Inject lateinit var overlay: OverlayController
    @Inject lateinit var prefs: ScrollwisePreferences
    @Inject lateinit var wall: WallClock
    @Inject lateinit var notifier: ScrollwiseNotifier
    @Inject lateinit var widgets: WidgetUpdater
    @field:ApplicationScope @Inject lateinit var scope: CoroutineScope

    override fun onCreate() {
        super.onCreate()
        RecoveryScheduler.schedule(this)
        scope.launch {
            events.events.collect { event ->
                if (event.kind == TrackerEvent.Kind.COUNTED) {
                    val count = repository.todayCountOnce()
                    overlay.showOrUpdate(count)
                    notifier.onCount(count)
                    widgets.refresh()
                    val state = BrainStateMapper.fromCount(count)
                    val boundary = when (count) { 50,100,150,200 -> count; else -> 0 }
                    if (boundary > 0) {
                        val day = DateKeys.dateKey(wall.nowMs())
                        if (prefs.milestoneFor(day) < boundary) prefs.setMilestone(day,boundary)
                    }
                    state // keep mapping exercised for app-level consumers
                }
            }
        }
    }
}
