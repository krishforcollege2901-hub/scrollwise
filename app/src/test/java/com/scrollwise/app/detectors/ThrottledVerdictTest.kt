package com.scrollwise.app.detectors

import com.scrollwise.app.detectors.common.ThrottledVerdict
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThrottledVerdictTest {
    private var now = 0L
    private var calls = 0

    @Test
    fun sameIdentityIsThrottled() {
        val v = ThrottledVerdict(1_000L) { now }
        assertFalse(v.get(1) { calls++; false })
        now = 999
        assertFalse(v.get(1) { calls++; false })
        assertEquals(1, calls)
        now = 1_000
        assertFalse(v.get(1) { calls++; false })
        assertEquals(2, calls)
    }

    @Test
    fun positiveVerdictIsStickyForTheIdentity() {
        val v = ThrottledVerdict(1_000L) { now }
        assertTrue(v.get(1) { calls++; true })
        now = 50_000
        assertTrue(v.get(1) { calls++; false })
        assertEquals(1, calls)
    }

    @Test
    fun newIdentityRecomputesImmediately() {
        val v = ThrottledVerdict(1_000L) { now }
        assertTrue(v.get(1) { calls++; true })
        assertFalse(v.get(2) { calls++; false })
        assertEquals(2, calls)
    }

    @Test
    fun resetForgetsEverything() {
        val v = ThrottledVerdict(1_000L) { now }
        assertTrue(v.get(1) { true })
        v.reset()
        assertFalse(v.get(1) { false })
    }
}
