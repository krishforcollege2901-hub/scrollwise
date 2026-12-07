package com.scrollwise.app.counter

import com.scrollwise.app.core.model.ReelClassification.NEW
import com.scrollwise.app.core.model.ReelClassification.RECENT
import com.scrollwise.app.core.model.ReelClassification.SAME
import com.scrollwise.app.counter.dedup.ReelDeduper
import org.junit.Assert.assertEquals
import org.junit.Test

class ReelDeduperTest {

    @Test
    fun newSameNewRecent() {
        val d = ReelDeduper(ttlMs = 300_000L)
        assertEquals(NEW, d.classify("ig|A", 0)); d.commitNew("ig|A", 0)
        assertEquals(SAME, d.classify("ig|A", 1_000))
        assertEquals(NEW, d.classify("ig|B", 2_000)); d.commitNew("ig|B", 2_000)
        assertEquals(RECENT, d.classify("ig|A", 3_000))
    }

    @Test
    fun recentRevisitBecomesCurrent() {
        val d = ReelDeduper()
        d.commitNew("ig|A", 0)
        d.commitNew("ig|B", 1_000)
        assertEquals(RECENT, d.classify("ig|A", 2_000))
        assertEquals(SAME, d.classify("ig|A", 2_500))
    }

    @Test
    fun entryStillRecentExactlyAtTtl() {
        val d = ReelDeduper(ttlMs = 300_000L)
        d.commitNew("ig|A", 0)
        d.commitNew("ig|B", 1_000)
        assertEquals(RECENT, d.classify("ig|A", 300_000))
    }

    @Test
    fun entryExpiresAfterTtl() {
        val d = ReelDeduper(ttlMs = 300_000L)
        d.commitNew("ig|A", 0)
        d.commitNew("ig|B", 1_000)
        assertEquals(NEW, d.classify("ig|A", 300_001))
    }

    @Test
    fun sameKeyInDifferentPackagesIsDistinct() {
        val d = ReelDeduper()
        d.commitNew("ig|X", 0)
        assertEquals(NEW, d.classify("yt|X", 10))
    }

    @Test
    fun mapIsBounded() {
        val d = ReelDeduper(ttlMs = 1_000_000L, maxEntries = 3)
        for (i in 0 until 10) d.commitNew("ig|$i", i.toLong())
        assertEquals(3, d.size())
        assertEquals(NEW, d.classify("ig|0", 100)) // evicted
    }

    @Test
    fun clearCurrentKeepsHistory() {
        val d = ReelDeduper()
        d.commitNew("ig|A", 0)
        d.clearCurrent()
        assertEquals(RECENT, d.classify("ig|A", 10))
    }
}
