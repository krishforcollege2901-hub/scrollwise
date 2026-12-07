package com.scrollwise.app.core

import com.scrollwise.app.core.utils.WallClock
import com.scrollwise.app.counter.diagnostics.DiagnosticsRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DiagnosticsHealthTest {
    private var now = 1_000L
    private fun repo() = DiagnosticsRepository(WallClock { now })

    @Test fun startsWithNoData() {
        val h = repo().health.value
        assertNull(h.lastPassOk)
        assertEquals(0, h.totalFailures)
    }

    @Test fun failureThenRecoveryTurnsCurrentHealthOkButKeepsTotal() {
        val r = repo()
        r.recordPass(ok = false)
        assertEquals(false, r.health.value.lastPassOk)
        now = 2_000
        r.recordPass(ok = true)
        val h = r.health.value
        assertEquals(true, h.lastPassOk)
        assertEquals("cumulative failures are never hidden", 1, h.totalFailures)
        assertEquals(1_000L, h.lastFailureWallMs)
    }

    @Test fun clearResetsHealthAndEntries() {
        val r = repo()
        r.recordPass(ok = false)
        r.clear()
        assertNull(r.health.value.lastPassOk)
        assertEquals(0, r.health.value.totalFailures)
    }
}
