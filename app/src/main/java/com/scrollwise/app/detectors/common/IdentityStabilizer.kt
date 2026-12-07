package com.scrollwise.app.detectors.common

import com.scrollwise.app.core.utils.Hashing

/**
 * Turns noisy (description, caption) hashes into a stable reel key.
 *
 *  - nothing confirmed yet                          -> accept
 *  - description unchanged                          -> same reel (a late/changed caption is absorbed)
 *  - description AND caption changed                -> accept immediately (a different reel)
 *  - description changed, caption unchanged         -> ambiguous: accept only after [stabilityMs]
 *    of the same new values; until then keep returning the confirmed key
 *  - description changed, neither has a caption     -> accept immediately (nothing to disambiguate with)
 *
 * Keys are opaque: "<prefix><hex(desc)>:<hex(caption)>" computed when the identity is accepted.
 */
class IdentityStabilizer(
    private val keyPrefix: String,
    private val stabilityMs: Long,
    private val nowMs: () -> Long
) {
    private class Confirmed(
        val key: String,
        var desc: Long,
        var caption: Long,
        var captionPresent: Boolean
    )

    private class Candidate(val desc: Long, val caption: Long, val firstSeenMs: Long)

    private var confirmed: Confirmed? = null
    private var candidate: Candidate? = null

    fun reset() {
        confirmed = null
        candidate = null
    }

    fun update(descHash: Long, captionHash: Long, captionPresent: Boolean): String {
        val now = nowMs()
        val c = confirmed ?: return accept(descHash, captionHash, captionPresent)

        if (descHash == c.desc) {
            c.caption = captionHash
            c.captionPresent = captionPresent
            candidate = null
            return c.key
        }
        val captionChanged = captionHash != c.caption
        val bothCaptionless = !captionPresent && !c.captionPresent
        if (captionChanged || bothCaptionless) {
            return accept(descHash, captionHash, captionPresent)
        }
        val cand = candidate
        if (cand != null && cand.desc == descHash && cand.caption == captionHash) {
            if (now - cand.firstSeenMs >= stabilityMs) return accept(descHash, captionHash, captionPresent)
        } else {
            candidate = Candidate(descHash, captionHash, now)
        }
        return c.key
    }

    private fun accept(desc: Long, caption: Long, captionPresent: Boolean): String {
        val key = keyPrefix + Hashing.hex(desc) + ":" + Hashing.hex(caption)
        confirmed = Confirmed(key, desc, caption, captionPresent)
        candidate = null
        return key
    }
}
