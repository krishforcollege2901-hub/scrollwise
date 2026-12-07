package com.scrollwise.app.experience

import com.scrollwise.app.counter.tracker.TrackerEvent
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CounterEventBus @Inject constructor() {
    private val _events = MutableSharedFlow<TrackerEvent>(extraBufferCapacity = 64)
    val events: SharedFlow<TrackerEvent> = _events.asSharedFlow()
    fun emit(event: TrackerEvent) { _events.tryEmit(event) }
}
