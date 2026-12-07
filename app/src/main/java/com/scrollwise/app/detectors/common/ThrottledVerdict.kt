package com.scrollwise.app.detectors.common

/**
 * Caches an expensive boolean check per identity. The check re-runs at most every [minIntervalMs]
 * for the same identity, and once it returns true it stays true until the identity changes
 * (sponsored labels can flicker in and out of the accessibility tree).
 */
class ThrottledVerdict(
    private val minIntervalMs: Long,
    private val nowMs: () -> Long
) {
    private var lastId: Long? = null
    private var lastAtMs: Long? = null
    private var lastVerdict = false

    fun get(id: Long, compute: () -> Boolean): Boolean {
        val now = nowMs()
        if (lastId == id) {
            if (lastVerdict) return true
            val at = lastAtMs
            if (at != null && now - at < minIntervalMs) return false
        }
        val verdict = compute()
        lastId = id
        lastAtMs = now
        lastVerdict = verdict
        return verdict
    }

    fun reset() {
        lastId = null
        lastAtMs = null
        lastVerdict = false
    }
}
