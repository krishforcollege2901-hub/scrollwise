package com.scrollwise.app.core

import com.scrollwise.app.core.utils.DateKeys
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class DateKeysTest {
    private val utc = ZoneId.of("UTC")
    private fun ms(iso: String) = Instant.parse(iso).toEpochMilli()

    @Test fun midnightRollsTheDateKey() {
        val a = DateKeys.dateKey(ms("2026-12-05T23:59:00Z"), utc)
        val b = DateKeys.dateKey(ms("2026-12-06T00:00:00Z"), utc)
        assertEquals("2026-12-05", a)
        assertEquals("2026-12-06", b)
        assertNotEquals(a, b)
    }

    @Test fun timeZoneChangesTheKeyForTheSameInstant() {
        val t = ms("2026-12-05T23:30:00Z")
        assertEquals("2026-12-05", DateKeys.dateKey(t, utc))
        assertEquals("2026-12-06", DateKeys.dateKey(t, ZoneId.of("Asia/Kolkata")))
    }

    @Test fun hourOfUsesTheZone() {
        assertEquals(23, DateKeys.hourOf(ms("2026-12-05T23:59:00Z"), utc))
    }
}
