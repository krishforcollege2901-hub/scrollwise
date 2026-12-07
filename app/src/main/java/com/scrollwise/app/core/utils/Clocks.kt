package com.scrollwise.app.core.utils

/** Monotonic milliseconds (SystemClock.elapsedRealtime in production). Use for dwell math. */
fun interface MonotonicClock {
    fun elapsedMs(): Long
}

/** Wall-clock milliseconds. Use only for timestamps and calendar dates. */
fun interface WallClock {
    fun nowMs(): Long
}
