package com.scrollwise.app.detectors.common

import java.util.Locale

/** Shared, conservative ad/sponsored text predicates. Exact-match CTAs only, to limit false positives. */
object AdMarkers {
    private val CTA_LABELS = setOf(
        "learn more", "shop now", "install now", "install", "sign up", "book now", "order now",
        "get offer", "get quote", "apply now", "visit site", "contact us", "send message", "play now"
    )

    fun isSponsoredLabel(text: String?): Boolean {
        if (text == null) return false
        val t = text.trim().lowercase(Locale.ROOT)
        return t == "sponsored" || t.startsWith("sponsored ") || t == "paid partnership" ||
            t.startsWith("paid partnership ")
    }

    fun isCtaLabel(text: String?): Boolean {
        if (text == null) return false
        return text.trim().lowercase(Locale.ROOT) in CTA_LABELS
    }

    /** Instagram describes sponsored reels as "Sponsored Reel by <account>". */
    fun descriptionMarksSponsoredReel(description: String?): Boolean =
        description?.contains("sponsored reel", ignoreCase = true) == true
}
