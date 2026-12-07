package com.scrollwise.app.counter.tracker

import com.scrollwise.app.core.model.ActiveReel
import com.scrollwise.app.core.model.DetectionResult
import com.scrollwise.app.core.model.ReelClassification
import com.scrollwise.app.core.utils.MonotonicClock
import com.scrollwise.app.counter.dedup.ReelDeduper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Persistence boundary. Implemented by the Room-backed repository. */
interface ReelSink {
    /** Persist a counted reel; returns its event id. */
    suspend fun recordCountedReel(packageName: String, durationMs: Long): Long

    /** A counted reel ended: store its final view duration. */
    suspend fun updateReelDuration(eventId: Long, durationMs: Long)
}

data class TrackOutcome(
    val classification: ReelClassification?,
    val reason: String,
    val dwellMs: Long,
    val counted: Boolean
)

data class TrackerEvent(
    val kind: Kind,
    val packageName: String,
    val keyHash: String,
    val dwellMs: Long,
    val reason: String
) {
    enum class Kind { COUNTED, FINALIZED_COUNTED, DISCARDED }
}

/**
 * Dwell tracking state machine.
 *
 *  NEW organic reel      -> finalize previous, start tracking, schedule a count after [minDwellMs]
 *  SAME reel             -> keep tracking (a tick may count if the timer has not run yet)
 *  RECENT reel           -> finalize current, do not track the revisited reel
 *  ad / left short-form  -> finalize current, never track
 *  suppressed            -> keep tracking untouched
 *
 * All state changes happen under [mutex]. A delayed count job carries the immutable start token of
 * its session, so a scheduled count and an exit-finalization can never both count the same reel.
 * Durations use the monotonic [clock].
 */
class ReelTracker(
    private val scope: CoroutineScope,
    private val clock: MonotonicClock,
    private val sink: ReelSink,
    private val deduper: ReelDeduper = ReelDeduper(),
    private val minDwellMs: Long = DEFAULT_MIN_DWELL_MS,
    private val onEvent: (TrackerEvent) -> Unit = {}
) {
    private val mutex = Mutex()
    private var active: ActiveReel? = null
    private var countJob: Job? = null
    private var nextToken = 0L

    suspend fun onDetection(packageName: String, result: DetectionResult): TrackOutcome =
        mutex.withLock {
            val now = clock.elapsedMs()
            if (result.suppressed) return@withLock outcome(null, "suppressed-preserve", now)
            if (!result.isShortFormScreen) {
                finalizeLocked("left-short-form", now)
                return@withLock outcome(null, "not-short-form", now)
            }
            if (result.isAd) {
                finalizeLocked("ad", now)
                return@withLock outcome(null, "ad-skipped", now)
            }
            val reelKey = result.reelKey ?: return@withLock outcome(null, "pending-key", now)
            handleKeyLocked(packageName, reelKey, now)
        }

    /** App switch, screen off, service stopped: finalize and forget the current reel. */
    suspend fun flushAll(reason: String) {
        mutex.withLock {
            finalizeLocked(reason, clock.elapsedMs())
            deduper.clearCurrent()
        }
    }

    suspend fun snapshot(): ActiveReel? = mutex.withLock { active }

    private suspend fun handleKeyLocked(pkg: String, reelKey: String, now: Long): TrackOutcome {
        val composite = "$pkg|$reelKey"
        val cls = deduper.classify(composite, now)
        return when (cls) {
            ReelClassification.NEW -> {
                finalizeLocked("next-reel", now)
                deduper.commitNew(composite, now)
                startLocked(pkg, reelKey, now)
                outcome(cls, "tracking-started", now)
            }
            ReelClassification.SAME -> {
                val a = active
                if (a != null && !a.counted && now - a.startedAtElapsedMs >= minDwellMs) {
                    countLocked("same-tick", now)
                }
                outcome(cls, "same-reel", now)
            }
            ReelClassification.RECENT -> {
                finalizeLocked("recent-revisit", now)
                outcome(cls, "recent-skip", now)
            }
        }
    }

    private fun startLocked(pkg: String, reelKey: String, now: Long) {
        val token = ++nextToken
        active = ActiveReel(pkg, reelKey, now, counted = false, eventId = null, token = token)
        countJob?.cancel()
        countJob = scope.launch {
            delay(minDwellMs)
            mutex.withLock {
                val a = active
                if (a != null && a.token == token && !a.counted) {
                    countLocked("dwell-timer", clock.elapsedMs())
                }
            }
        }
    }

    private suspend fun countLocked(via: String, now: Long) {
        val a = active ?: return
        if (a.counted) return
        val dwell = now - a.startedAtElapsedMs
        // Acquiring the mutex is cancellable, but once inside, persisting must finish: a cancelled
        // lifecycle job must never leave a half-applied count behind.
        withContext(NonCancellable) {
            val id = sink.recordCountedReel(a.packageName, dwell)
            active = a.copy(counted = true, eventId = id)
        }
        onEvent(TrackerEvent(TrackerEvent.Kind.COUNTED, a.packageName, a.key, dwell, via))
    }

    private suspend fun finalizeLocked(reason: String, now: Long) {
        val a = active ?: return
        active = null
        countJob?.cancel()
        countJob = null
        val dwell = now - a.startedAtElapsedMs
        // Same rule as countLocked: persistence inside the lock is not cancellable.
        withContext(NonCancellable) {
            when {
                a.counted -> {
                    a.eventId?.let { sink.updateReelDuration(it, dwell) }
                    onEvent(TrackerEvent(TrackerEvent.Kind.FINALIZED_COUNTED, a.packageName, a.key, dwell, reason))
                }
                dwell >= minDwellMs -> {
                    sink.recordCountedReel(a.packageName, dwell)
                    onEvent(TrackerEvent(TrackerEvent.Kind.COUNTED, a.packageName, a.key, dwell, "on-exit:$reason"))
                }
                else -> {
                    onEvent(TrackerEvent(TrackerEvent.Kind.DISCARDED, a.packageName, a.key, dwell, "below-threshold:$reason"))
                }
            }
        }
    }

    private fun outcome(cls: ReelClassification?, reason: String, now: Long): TrackOutcome {
        val a = active
        val dwell = if (a != null) now - a.startedAtElapsedMs else 0L
        return TrackOutcome(cls, reason, dwell, a?.counted == true)
    }

    companion object {
        const val DEFAULT_MIN_DWELL_MS = 750L
    }
}
