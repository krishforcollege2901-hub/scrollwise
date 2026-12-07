package com.scrollwise.app.detectors.snapchat

import android.view.accessibility.AccessibilityNodeInfo
import com.scrollwise.app.core.accessibility.hasVisible
import com.scrollwise.app.core.accessibility.walk
import com.scrollwise.app.core.model.DetectionResult
import com.scrollwise.app.core.model.SupportedApps
import com.scrollwise.app.core.utils.Hashing
import com.scrollwise.app.core.utils.MonotonicClock
import com.scrollwise.app.counter.detector.ShortFormDetector
import com.scrollwise.app.detectors.common.AdMarkers

class SnapchatDetector(private val clock: MonotonicClock) : ShortFormDetector {
    override val id = "snapchat"
    override val version = 1
    override fun supports(packageName: String) = packageName == SupportedApps.SNAPCHAT

    override suspend fun detect(root: AccessibilityNodeInfo, packageName: String): DetectionResult {
        val spotlight = root.hasVisible(SPOTLIGHT_ID)
        if (!spotlight) return DetectionResult.NOT_SHORT_FORM
        val numbers = sortedSetOf<String>()
        var ad = false
        root.walk(1500) { node ->
            if (!node.isVisibleToUser) return@walk false
            val values = listOfNotNull(node.text?.toString(), node.contentDescription?.toString())
            values.forEach { raw ->
                val t = raw.trim()
                if (AdMarkers.isSponsoredLabel(t) || AdMarkers.isCtaLabel(t)) ad = true
                if (NUMERIC.matches(t) && t.lowercase() !in NOISE) numbers += t
            }
            false
        }
        val material = numbers.take(5).joinToString("|").ifBlank { "bucket:${clock.elapsedMs()/10_000L}" }
        val hash = Hashing.hex(Hashing.fnv1a64(material))
        if (ad) return DetectionResult.ad("snap-ad:$hash")
        return DetectionResult.reel("snap:$hash")
    }

    companion object {
        private const val SPOTLIGHT_ID = "com.snapchat.android:id/spotlight_container"
        private val NUMERIC = Regex("[0-9kKmM.,+ ]+")
        private val NOISE = setOf("like", "share", "spotlight")
    }
}
