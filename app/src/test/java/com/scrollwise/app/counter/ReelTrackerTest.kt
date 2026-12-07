package com.scrollwise.app.counter

import com.scrollwise.app.core.model.DetectionResult
import com.scrollwise.app.core.model.ReelClassification
import com.scrollwise.app.core.utils.MonotonicClock
import com.scrollwise.app.counter.tracker.ReelSink
import com.scrollwise.app.counter.tracker.ReelTracker
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Virtual-time tests. Note: advanceTimeBy(n) runs tasks scheduled strictly before now+n, so after
 * advanceTimeBy(750) the 750 ms count job is due but has NOT executed yet. That is exactly the
 * "exit at 750 ms before the delayed job runs" race.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ReelTrackerTest {

    private class FakeSink : ReelSink {
        val recorded = mutableListOf<Long>()            // durations passed when a reel was counted
        val updates = mutableListOf<Pair<Long, Long>>() // (eventId, finalDuration)
        override suspend fun recordCountedReel(packageName: String, durationMs: Long): Long {
            recorded += durationMs
            return recorded.size.toLong()
        }

        override suspend fun updateReelDuration(eventId: Long, durationMs: Long) {
            updates += eventId to durationMs
        }
    }

    private val pkg = "com.instagram.android"

    private fun TestScope.newTracker(sink: FakeSink) = ReelTracker(
        scope = backgroundScope,
        clock = MonotonicClock { testScheduler.currentTime },
        sink = sink
    )

    private fun reel(key: String) = DetectionResult.reel(key)

    // ---- dwell ----------------------------------------------------------------------------

    @Test
    fun exitAt300msIsNotCounted() = runTest {
        val sink = FakeSink()
        val tracker = newTracker(sink)
        tracker.onDetection(pkg, reel("A"))
        advanceTimeBy(300)
        tracker.flushAll("exit")
        advanceTimeBy(5_000); runCurrent()
        assertEquals(0, sink.recorded.size)
        assertEquals(0, sink.updates.size)
    }

    @Test
    fun exitAt749msIsNotCounted() = runTest {
        val sink = FakeSink()
        val tracker = newTracker(sink)
        tracker.onDetection(pkg, reel("A"))
        advanceTimeBy(749)
        tracker.flushAll("exit")
        advanceTimeBy(5_000); runCurrent()
        assertEquals(0, sink.recorded.size)
    }

    @Test
    fun exitExactlyAt750CountsOnceOnExitAndTimerDoesNothing() = runTest {
        val sink = FakeSink()
        val tracker = newTracker(sink)
        tracker.onDetection(pkg, reel("A"))
        advanceTimeBy(750)            // timer due at exactly 750, not executed yet
        tracker.flushAll("exit")      // finalizer runs first and counts
        runCurrent()                  // the (cancelled) timer must not count again
        advanceTimeBy(5_000); runCurrent()
        assertEquals(listOf(750L), sink.recorded)
        assertEquals("count-on-exit must not also update a duration", 0, sink.updates.size)
    }

    @Test
    fun staying1200msCountsExactlyOnce() = runTest {
        val sink = FakeSink()
        val tracker = newTracker(sink)
        tracker.onDetection(pkg, reel("A"))
        advanceTimeBy(1_200); runCurrent()
        assertEquals(listOf(750L), sink.recorded) // timer counted at 750
        tracker.flushAll("exit")
        assertEquals("exit must not increment", 1, sink.recorded.size)
    }

    @Test
    fun exitAfterTimerCountOnlyUpdatesFinalDuration() = runTest {
        val sink = FakeSink()
        val tracker = newTracker(sink)
        tracker.onDetection(pkg, reel("A"))
        advanceTimeBy(2_500); runCurrent()
        tracker.flushAll("exit")
        assertEquals(1, sink.recorded.size)
        assertEquals(listOf(1L to 2_500L), sink.updates)
    }

    @Test
    fun sameReelTicksNeverDuplicate() = runTest {
        val sink = FakeSink()
        val tracker = newTracker(sink)
        tracker.onDetection(pkg, reel("A"))
        for (i in 1..10) {
            advanceTimeBy(200)
            val o = tracker.onDetection(pkg, reel("A"))
            assertEquals(ReelClassification.SAME, o.classification)
        }
        runCurrent()
        assertEquals(1, sink.recorded.size)
    }

    // ---- next reel -------------------------------------------------------------------------

    @Test
    fun nextReelBefore750DiscardsPreviousAndStartsNew() = runTest {
        val sink = FakeSink()
        val tracker = newTracker(sink)
        tracker.onDetection(pkg, reel("A"))
        advanceTimeBy(300)
        val o = tracker.onDetection(pkg, reel("B"))
        assertEquals(ReelClassification.NEW, o.classification)
        advanceTimeBy(100); runCurrent()
        assertEquals(0, sink.recorded.size)
        advanceTimeBy(1_000); runCurrent() // B has now been watched 1100 ms
        assertEquals(1, sink.recorded.size)
    }

    // ---- ads -------------------------------------------------------------------------------

    @Test
    fun adAloneNeverCounts() = runTest {
        val sink = FakeSink()
        val tracker = newTracker(sink)
        tracker.onDetection(pkg, DetectionResult.ad())
        advanceTimeBy(10_000); runCurrent()
        tracker.onDetection(pkg, DetectionResult.ad())
        advanceTimeBy(10_000); runCurrent()
        assertEquals(0, sink.recorded.size)
        assertNull(tracker.snapshot())
    }

    @Test
    fun adFinalizesCountedOrganicReelByUpdatingDuration() = runTest {
        val sink = FakeSink()
        val tracker = newTracker(sink)
        tracker.onDetection(pkg, reel("A"))
        advanceTimeBy(1_000); runCurrent() // counted at 750
        tracker.onDetection(pkg, DetectionResult.ad())
        assertEquals(1, sink.recorded.size)
        assertEquals(listOf(1L to 1_000L), sink.updates)
        assertNull(tracker.snapshot())
    }

    @Test
    fun adFinalizesUncountedOrganicReelAt750OnExit() = runTest {
        val sink = FakeSink()
        val tracker = newTracker(sink)
        tracker.onDetection(pkg, reel("A"))
        advanceTimeBy(750) // timer due but not run
        tracker.onDetection(pkg, DetectionResult.ad())
        runCurrent()
        assertEquals(listOf(750L), sink.recorded)
    }

    @Test
    fun adFinalizesUncountedReelBelowThresholdAsNotCounted() = runTest {
        val sink = FakeSink()
        val tracker = newTracker(sink)
        tracker.onDetection(pkg, reel("A"))
        advanceTimeBy(400)
        tracker.onDetection(pkg, DetectionResult.ad())
        advanceTimeBy(5_000); runCurrent()
        assertEquals(0, sink.recorded.size)
    }

    // ---- suppression -----------------------------------------------------------------------

    @Test
    fun suppressionPreservesActiveReelAndItStillCounts() = runTest {
        val sink = FakeSink()
        val tracker = newTracker(sink)
        tracker.onDetection(pkg, reel("A"))
        advanceTimeBy(400)
        val o = tracker.onDetection(pkg, DetectionResult.SUPPRESSED)
        assertEquals("suppressed-preserve", o.reason)
        assertEquals("A", tracker.snapshot()?.key)
        advanceTimeBy(400); runCurrent()
        assertEquals(1, sink.recorded.size)
        // back from comments: same reel, no new session, no second count
        val back = tracker.onDetection(pkg, reel("A"))
        assertEquals(ReelClassification.SAME, back.classification)
        advanceTimeBy(5_000); runCurrent()
        assertEquals(1, sink.recorded.size)
    }

    // ---- recent / TTL ----------------------------------------------------------------------

    @Test
    fun revisitWithinTtlIsSkipped() = runTest {
        val sink = FakeSink()
        val tracker = newTracker(sink)
        tracker.onDetection(pkg, reel("A")); advanceTimeBy(2_000); runCurrent()
        tracker.onDetection(pkg, reel("B")); advanceTimeBy(2_000); runCurrent()
        val o = tracker.onDetection(pkg, reel("A"))
        assertEquals(ReelClassification.RECENT, o.classification)
        advanceTimeBy(5_000); runCurrent()
        assertEquals(2, sink.recorded.size)
        assertNull(tracker.snapshot())
    }

    @Test
    fun revisitAfterTtlIsNewAndCountsAgain() = runTest {
        val sink = FakeSink()
        val tracker = newTracker(sink)
        tracker.onDetection(pkg, reel("A")); advanceTimeBy(2_000); runCurrent()
        tracker.onDetection(pkg, reel("B")); advanceTimeBy(2_000); runCurrent()
        advanceTimeBy(300_001) // A (last seen at t=0) is now older than the 5 minute TTL
        val o = tracker.onDetection(pkg, reel("A"))
        assertEquals(ReelClassification.NEW, o.classification)
        advanceTimeBy(1_000); runCurrent()
        assertEquals(3, sink.recorded.size)
    }

    // ---- leaving ---------------------------------------------------------------------------

    @Test
    fun leavingShortFormFinalizesTracking() = runTest {
        val sink = FakeSink()
        val tracker = newTracker(sink)
        tracker.onDetection(pkg, reel("A"))
        advanceTimeBy(900); runCurrent()
        tracker.onDetection(pkg, DetectionResult.NOT_SHORT_FORM)
        assertNull(tracker.snapshot())
        assertEquals(1, sink.recorded.size)
        assertEquals(1, sink.updates.size)
    }

    @Test
    fun flushAllForgetsCurrentSoNextSameKeyIsRecentNotSame() = runTest {
        val sink = FakeSink()
        val tracker = newTracker(sink)
        tracker.onDetection(pkg, reel("A")); advanceTimeBy(1_000); runCurrent()
        tracker.flushAll("screen-off")
        val o = tracker.onDetection(pkg, reel("A"))
        assertEquals(ReelClassification.RECENT, o.classification)
        advanceTimeBy(5_000); runCurrent()
        assertEquals(1, sink.recorded.size)
    }

    @Test
    fun pendingKeyDoesNothing() = runTest {
        val sink = FakeSink()
        val tracker = newTracker(sink)
        val o = tracker.onDetection(pkg, DetectionResult.PENDING)
        assertEquals("pending-key", o.reason)
        advanceTimeBy(5_000); runCurrent()
        assertEquals(0, sink.recorded.size)
    }
}
