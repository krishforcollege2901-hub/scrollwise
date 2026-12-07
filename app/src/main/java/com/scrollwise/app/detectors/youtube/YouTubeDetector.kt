package com.scrollwise.app.detectors.youtube

import android.view.accessibility.AccessibilityNodeInfo
import com.scrollwise.app.core.accessibility.hasVisible
import com.scrollwise.app.core.accessibility.walk
import com.scrollwise.app.core.model.DetectionResult
import com.scrollwise.app.core.model.SupportedApps
import com.scrollwise.app.core.utils.Hashing
import com.scrollwise.app.counter.detector.ShortFormDetector
import com.scrollwise.app.detectors.common.AdMarkers
import java.util.Locale

class YouTubeDetector : ShortFormDetector {
    override val id = "youtube"
    override val version = 1
    override fun supports(packageName: String) = packageName == SupportedApps.YOUTUBE

    override suspend fun detect(root: AccessibilityNodeInfo, packageName: String): DetectionResult {
        if (!root.hasVisible(REEL_RECYCLER)) return DetectionResult.NOT_SHORT_FORM
        if (root.hasVisible(ENGAGEMENT_PANEL) || root.hasVisible(BOTTOM_SHEET)) return DetectionResult.SUPPRESSED

        var ad = false
        val labels = ArrayList<String>(32)
        root.walk(650) { node ->
            if (!node.isVisibleToUser) return@walk false
            val values = listOfNotNull(node.text?.toString(), node.contentDescription?.toString())
            values.forEach { raw ->
                val t = raw.trim()
                if (t.equals("Ad", true) || AdMarkers.isSponsoredLabel(t) || AdMarkers.isCtaLabel(t)) ad = true
                val normalized = normalize(t)
                if (normalized.isNotBlank()) labels += normalized
            }
            false
        }
        val keyText = labels.distinct().joinToString("|").take(240)
        if (ad) return DetectionResult.ad("yt-ad:${Hashing.hex(Hashing.fnv1a64(keyText.ifBlank { "ad" }))}")
        if (keyText.isBlank()) return DetectionResult.PENDING
        return DetectionResult.reel("yt:${Hashing.hex(Hashing.fnv1a64(keyText))}")
    }

    private fun normalize(value: String): String {
        val t = value.trim().lowercase(Locale.ROOT)
        if (t in NOISE) return ""
        if (t.contains("video progress") || t.contains(" seconds of ")) return ""
        return t.replace(Regex("\\s+"), " ")
    }

    companion object {
        private const val REEL_RECYCLER = "com.google.android.youtube:id/reel_recycler"
        private const val ENGAGEMENT_PANEL = "com.google.android.youtube:id/app_engagement_panel"
        private const val BOTTOM_SHEET = "com.google.android.youtube:id/design_bottom_sheet"
        private val NOISE = setOf("home", "shorts", "subscriptions", "you", "library")
    }
}
