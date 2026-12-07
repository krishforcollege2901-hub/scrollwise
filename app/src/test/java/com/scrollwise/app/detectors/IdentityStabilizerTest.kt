package com.scrollwise.app.detectors

import com.scrollwise.app.detectors.common.IdentityStabilizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class IdentityStabilizerTest {
    private var now = 0L
    private fun stabilizer() = IdentityStabilizer("t:", 1_000L) { now }

    @Test
    fun firstObservationIsAccepted() {
        val s = stabilizer()
        val k = s.update(1, 10, true)
        assertEquals(k, s.update(1, 10, true))
    }

    @Test
    fun captionOnlyChangeIsAbsorbed() {
        val s = stabilizer()
        val k = s.update(1, 10, true)
        assertEquals(k, s.update(1, 99, true))
        assertEquals(k, s.update(1, 0, false))
    }

    @Test
    fun fullyChangedSwitchesImmediately() {
        val s = stabilizer()
        val k1 = s.update(1, 10, true)
        val k2 = s.update(2, 20, true)
        assertNotEquals(k1, k2)
    }

    @Test
    fun descriptionOnlyChangeNeedsStability() {
        val s = stabilizer()
        val k1 = s.update(1, 10, true)
        now = 100
        assertEquals(k1, s.update(2, 10, true)) // candidate seen first at t=100
        now = 1_099
        assertEquals(k1, s.update(2, 10, true))
        now = 1_100
        assertNotEquals(k1, s.update(2, 10, true))
    }

    @Test
    fun candidateRestartsWhenValuesChangeAgain() {
        val s = stabilizer()
        val k1 = s.update(1, 10, true)
        now = 0; s.update(2, 10, true)
        now = 900; s.update(3, 10, true) // different candidate, timer restarts
        now = 1_500
        assertEquals(k1, s.update(3, 10, true))
        now = 1_900
        assertNotEquals(k1, s.update(3, 10, true))
    }

    @Test
    fun captionlessDescriptionChangeSwitchesImmediately() {
        val s = stabilizer()
        val k1 = s.update(1, 0, false)
        assertNotEquals(k1, s.update(2, 0, false))
    }

    @Test
    fun resetForgetsConfirmedIdentity() {
        val s = stabilizer()
        val k1 = s.update(1, 10, true)
        s.reset()
        assertNotEquals(k1, s.update(5, 50, true))
    }
}
