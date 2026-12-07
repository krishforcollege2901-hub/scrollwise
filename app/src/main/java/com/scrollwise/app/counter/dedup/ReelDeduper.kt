package com.scrollwise.app.counter.dedup

import com.scrollwise.app.core.model.ReelClassification

/**
 * Remembers recently started reels ("package|reelKey") so the same reel is not counted twice.
 *
 *  - key == current key                         -> SAME
 *  - key seen within [ttlMs] and not current    -> RECENT (becomes current again)
 *  - otherwise                                  -> NEW (caller must [commitNew] when tracking starts)
 *
 * The map is LRU-bounded by [maxEntries]. Not thread-safe: use under the tracker's mutex.
 */
class ReelDeduper(
    private val ttlMs: Long = DEFAULT_TTL_MS,
    private val maxEntries: Int = DEFAULT_MAX_ENTRIES
) {
    private val seen = object : LinkedHashMap<String, Long>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Long>?): Boolean =
            size > maxEntries
    }
    private var currentKey: String? = null

    fun classify(key: String, now: Long): ReelClassification {
        prune(now)
        if (key == currentKey) {
            seen[key] = now
            return ReelClassification.SAME
        }
        if (seen.containsKey(key)) {
            currentKey = key
            seen[key] = now
            return ReelClassification.RECENT
        }
        return ReelClassification.NEW
    }

    /** Record that a NEW reel started being tracked. */
    fun commitNew(key: String, now: Long) {
        currentKey = key
        seen[key] = now
    }

    /** Forget which reel is current (app switch / screen off) but keep the recent history. */
    fun clearCurrent() {
        currentKey = null
    }

    fun size(): Int = seen.size

    private fun prune(now: Long) {
        val it = seen.entries.iterator()
        while (it.hasNext()) {
            if (now - it.next().value > ttlMs) it.remove()
        }
    }

    companion object {
        const val DEFAULT_TTL_MS = 300_000L
        const val DEFAULT_MAX_ENTRIES = 256
    }
}
