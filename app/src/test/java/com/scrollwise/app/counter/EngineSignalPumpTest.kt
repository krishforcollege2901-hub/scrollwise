package com.scrollwise.app.counter

import com.scrollwise.app.core.model.DetectionResult
import com.scrollwise.app.core.utils.MonotonicClock
import com.scrollwise.app.counter.detector.EngineSignalPump
import com.scrollwise.app.counter.tracker.ReelSink
import com.scrollwise.app.counter.tracker.ReelTracker
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

/**
 * Wires a REAL ReelTracker to the pump so the tests observe true finalize/start ordering.
 * log entries: "eval:<pkg>@<t>", "flush:<reason>@<t>", "event:<KIND>:<key>:<reason>".
 */
@OptIn(ExperimentalCoroutinesApi::class)
class EngineSignalPumpTest {

    private class FakeSink : ReelSink {
        private var n = 0L
        override suspend fun recordCountedReel(packageName: String, durationMs: Long): Long = ++n
        override suspend fun updateReelDuration(eventId: Long, durationMs: Long) {}
    }

    private class Rig(testScope: TestScope) {
        val log = mutableListOf<String>()
        val results = ArrayDeque<DetectionResult>()
        val clock = MonotonicClock { testScope.testScheduler.currentTime }
        val tracker = ReelTracker(
            scope = testScope.backgroundScope,
            clock = clock,
            sink = FakeSink(),
            onEvent = { e -> log += "event:${e.kind}:${e.keyHash}:${e.reason}" }
        )
        val pump = EngineSignalPump(
            scope = testScope.backgroundScope,
            clock = clock,
            minIntervalMs = 200,
            onEvaluate = { pkg ->
                log += "eval:$pkg@${clock.elapsedMs()}"
                tracker.onDetection(pkg, results.removeFirst())
            },
            onFlush = { reason ->
                log += "flush:$reason@${clock.elapsedMs()}"
                tracker.flushAll(reason)
            }
        )
    }

    private val ig = "com.instagram.android"

    @Test
    fun appSwitchFlushThenImmediateReelB_finalizesAFirstAndBIsNeverCleared() = runTest {
        val r = Rig(this)
        r.results += DetectionResult.reel("A")
        r.results += DetectionResult.reel("B")
        r.pump.start()

        r.pump.offerEvaluate(ig); runCurrent()        // A starts tracking at t=0
        advanceTimeBy(100)                             // A watched 100 ms (below threshold)

        r.pump.offerFlush("app-switch")                // older control signal ...
        r.pump.offerEvaluate(ig)                       // ... immediately followed by Reel B
        runCurrent()
        advanceTimeBy(300); runCurrent()

        assertEquals(
            listOf(
                "eval:$ig@0",
                "flush:app-switch@100",
                "event:DISCARDED:A:below-threshold:app-switch", // A finalized by the flush ...
                "eval:$ig@200"                                  // ... and only then B starts
            ),
            r.log
        )
        val active = r.tracker.snapshot()
        assertNotNull("B must still be tracked", active)
        assertEquals("B", active!!.key)
        assertEquals("no later flush may clear B", 1, r.log.count { it.startsWith("event:") })
    }

    @Test
    fun screenOffThenImmediateSupportedEvent_finalizesBeforeTheNewEvaluation() = runTest {
        val r = Rig(this)
        r.results += DetectionResult.reel("A")
        r.results += DetectionResult.reel("B")
        r.pump.start()

        r.pump.offerEvaluate(ig); runCurrent()
        advanceTimeBy(900)                             // A counted by its timer at 750

        r.pump.offerFlush("screen-off")
        r.pump.offerEvaluate(ig)
        runCurrent()

        assertEquals(
            listOf(
                "eval:$ig@0",
                "event:COUNTED:A:dwell-timer",
                "flush:screen-off@900",
                "event:FINALIZED_COUNTED:A:screen-off",
                "eval:$ig@900"
            ),
            r.log
        )
        assertEquals("B", r.tracker.snapshot()!!.key)
    }

    @Test
    fun flushArrivingDuringTheRateLimitWaitRunsImmediately() = runTest {
        val r = Rig(this)
        r.results += DetectionResult.reel("A")
        r.results += DetectionResult.reel("B")
        r.pump.start()

        r.pump.offerEvaluate(ig); runCurrent()         // eval at 0, next evaluation allowed at 200
        advanceTimeBy(10)
        r.pump.offerEvaluate(ig); runCurrent()         // now waiting for the rate-limit window
        advanceTimeBy(10)
        r.pump.offerFlush("screen-off"); runCurrent()  // t=20

        assertEquals("flush must not wait for the 200 ms window", true, r.log.contains("flush:screen-off@20"))
        advanceTimeBy(300); runCurrent()
        assertEquals(listOf("eval:$ig@0", "flush:screen-off@20", "eval:$ig@200"), r.log.filter { !it.startsWith("event:") })
    }

    @Test
    fun evaluationBurstsAreCoalescedButFlushesAreNeverLost() = runTest {
        val r = Rig(this)
        r.results += DetectionResult.reel("X")
        r.pump.start()

        for (i in 1..50) r.pump.offerEvaluate("p$i")
        r.pump.offerFlush("burst")
        for (i in 51..100) r.pump.offerEvaluate("p$i")
        runCurrent()
        advanceTimeBy(1_000); runCurrent()

        assertEquals(1, r.log.count { it.startsWith("flush:") })
        assertEquals("only the latest package is evaluated", listOf("eval:p100@0"), r.log.filter { it.startsWith("eval:") })
        assertEquals("flush runs before the pending evaluation", true, r.log.indexOf("flush:burst@0") < r.log.indexOf("eval:p100@0"))
    }

    @Test
    fun everyFlushInABurstIsDeliveredInOrder() = runTest {
        val r = Rig(this)
        r.pump.start()
        r.pump.offerFlush("one"); r.pump.offerFlush("two"); r.pump.offerFlush("three")
        runCurrent()
        assertEquals(listOf("flush:one@0", "flush:two@0", "flush:three@0"), r.log)
    }

    @Test
    fun stoppedPumpIgnoresFurtherSignals() = runTest {
        val r = Rig(this)
        r.pump.start(); runCurrent()
        r.pump.stop(); runCurrent()
        r.pump.offerFlush("late"); r.pump.offerEvaluate(ig)
        advanceTimeBy(1_000); runCurrent()
        assertEquals(emptyList<String>(), r.log)
    }
}
