package com.scrollwise.app.core

import com.scrollwise.app.core.accessibility.EngineHandle
import com.scrollwise.app.core.accessibility.ReceiverHandle
import com.scrollwise.app.core.accessibility.ServiceLifecycleCoordinator
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The reset step is gated by a CompletableDeferred per call so each test controls exactly when a
 * (possibly stale) startup flush finishes.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ServiceLifecycleCoordinatorTest {

    private class Counters {
        var active = 0
        var maxActive = 0
    }

    private class FakeEngine(val name: String, private val counters: Counters) : EngineHandle {
        var started = false
        var stopped = false
        val offered = mutableListOf<String>()
        val flushes = mutableListOf<String>()

        override fun start() {
            started = true
            counters.active++
            if (counters.active > counters.maxActive) counters.maxActive = counters.active
        }

        override fun stop() {
            if (started && !stopped) counters.active--
            stopped = true
        }

        override fun offer(packageName: String) {
            offered += packageName
        }

        override fun offerFlush(reason: String) {
            flushes += reason
        }

        override suspend fun awaitStopped() {}
    }

    private class FakeReceiver : ReceiverHandle {
        var registers = 0
        var unregisters = 0
        override fun register() { registers++ }
        override fun unregister() { unregisters++ }
    }

    /** Shared "tracker" state that a stale flush could wrongly clear. */
    private class Session { var active: String? = null }

    private class Harness(scope: CoroutineScope) {
        val counters = Counters()
        val receiver = FakeReceiver()
        val engines = mutableListOf<FakeEngine>()
        val gates = mutableListOf<CompletableDeferred<Unit>>()
        val session = Session()
        val connectionEvents = mutableListOf<Boolean>()

        val coordinator = ServiceLifecycleCoordinator(
            scope = scope,
            resetState = {
                val gate = CompletableDeferred<Unit>()
                gates += gate
                gate.await()          // cancelled startups never get past this line
                session.active = null // the "flush"
            },
            createEngine = { FakeEngine("e${engines.size + 1}", counters).also { engines += it } },
            receiver = receiver,
            onConnectionChanged = { connectionEvents += it }
        )
    }

    @Test
    fun engineStartsOnlyAfterFlushCompletes() = runTest {
        val h = Harness(backgroundScope)
        h.coordinator.onConnected()
        runCurrent()
        assertEquals("flush pending: no engine yet", 0, h.engines.size)
        h.gates[0].complete(Unit); runCurrent()
        assertEquals(1, h.engines.size)
        assertTrue(h.engines[0].started)
        assertEquals(listOf(false, true), h.connectionEvents)
    }

    @Test
    fun staleStartupCannotClearNewerSessionOrStartAnEngine() = runTest {
        val h = Harness(backgroundScope)

        h.coordinator.onConnected()      // connection A: its flush is in flight
        runCurrent()
        h.coordinator.onConnected()      // connection B replaces A
        runCurrent()

        h.gates[1].complete(Unit); runCurrent() // B's flush done -> B's engine starts
        assertEquals(1, h.engines.size)
        h.session.active = "reel-under-B"       // a new reel starts under B

        h.gates[0].complete(Unit); runCurrent() // A finishes late
        assertEquals("A must not clear B's session", "reel-under-B", h.session.active)
        assertEquals("A must not start an engine", 1, h.engines.size)
        assertEquals(1, h.counters.active)
        assertEquals(1, h.counters.maxActive)
    }

    @Test
    fun connectedThenImmediateUnbindNeverStartsAnEngine() = runTest {
        val h = Harness(backgroundScope)
        h.coordinator.onConnected()
        h.coordinator.shutdown("unbind")  // before the startup coroutine even ran
        runCurrent()
        h.gates.forEach { it.complete(Unit) }
        runCurrent()
        assertEquals(0, h.engines.size)
        assertEquals(h.receiver.registers, h.receiver.unregisters)
        assertEquals(false, h.connectionEvents.last())
    }

    @Test
    fun unbindWhileStartupFlushIsInFlightNeverStartsAnEngine() = runTest {
        val h = Harness(backgroundScope)
        h.coordinator.onConnected()
        runCurrent()                      // startup is waiting inside its flush
        h.coordinator.shutdown("unbind")
        runCurrent()
        h.gates.forEach { it.complete(Unit) }
        runCurrent()
        assertEquals(0, h.engines.size)
    }

    @Test
    fun reconnectWithoutUnbindKeepsOnlyOneEngineActive() = runTest {
        val h = Harness(backgroundScope)
        h.coordinator.onConnected(); runCurrent()
        h.gates[0].complete(Unit); runCurrent()
        assertEquals(1, h.counters.active)

        h.coordinator.onConnected(); runCurrent() // old engine stopped immediately
        assertTrue(h.engines[0].stopped)
        assertEquals(0, h.counters.active)
        h.gates[1].complete(Unit); runCurrent()

        assertEquals(2, h.engines.size)
        assertEquals(1, h.counters.active)
        assertEquals("never two engines at once", 1, h.counters.maxActive)
    }

    @Test
    fun receiverIsRegisteredOncePerActiveConnectionAndUnregisteredOnShutdown() = runTest {
        val h = Harness(backgroundScope)
        h.coordinator.onConnected()
        h.coordinator.onConnected()
        assertEquals("no double registration", 1, h.receiver.registers)

        h.coordinator.shutdown("unbind")
        h.coordinator.shutdown("destroy")
        assertEquals("unregister exactly once", 1, h.receiver.unregisters)

        h.coordinator.onConnected()
        assertEquals("a new connection registers again", 2, h.receiver.registers)
        h.coordinator.shutdown("destroy")
        assertEquals(2, h.receiver.unregisters)
    }

    @Test
    fun offersReachOnlyTheCurrentEngine() = runTest {
        val h = Harness(backgroundScope)
        h.coordinator.offer("before.start")
        h.coordinator.onConnected(); runCurrent()
        h.gates[0].complete(Unit); runCurrent()
        h.coordinator.offer("com.instagram.android")
        assertEquals(listOf("com.instagram.android"), h.engines[0].offered)

        h.coordinator.shutdown("unbind"); runCurrent()
        h.coordinator.offer("after.shutdown")
        assertFalse(h.engines[0].offered.contains("after.shutdown"))
    }

    @Test
    fun eventFlushesGoToTheCurrentEngineQueueAndAreDroppedWithoutOne() = runTest {
        val h = Harness(backgroundScope)
        h.coordinator.flush("screen-off") // no engine yet: nothing tracked by this connection
        h.coordinator.onConnected(); runCurrent()
        h.gates[0].complete(Unit); runCurrent()

        h.coordinator.flush("app-switch")
        assertEquals(listOf("app-switch"), h.engines[0].flushes)

        h.coordinator.shutdown("unbind"); runCurrent()
        h.coordinator.flush("late")
        assertEquals(listOf("app-switch"), h.engines[0].flushes)
    }
}
