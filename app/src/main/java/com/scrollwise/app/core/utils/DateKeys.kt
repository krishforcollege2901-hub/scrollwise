package com.scrollwise.app.core.utils

import java.time.Instant
import java.time.ZoneId

/** Local-date keys (yyyy-MM-dd). Counters are never zeroed; a new date key is a fresh day. */
object DateKeys {
    fun dateKey(epochMs: Long, zone: ZoneId = ZoneId.systemDefault()): String =
        Instant.ofEpochMilli(epochMs).atZone(zone).toLocalDate().toString()

    fun hourOf(epochMs: Long, zone: ZoneId = ZoneId.systemDefault()): Int =
        Instant.ofEpochMilli(epochMs).atZone(zone).hour
}
