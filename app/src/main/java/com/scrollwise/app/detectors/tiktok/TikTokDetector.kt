package com.scrollwise.app.detectors.tiktok

import android.view.accessibility.AccessibilityNodeInfo
import com.scrollwise.app.core.accessibility.walk
import com.scrollwise.app.core.model.DetectionResult
import com.scrollwise.app.core.model.SupportedApps
import com.scrollwise.app.core.utils.Hashing
import com.scrollwise.app.counter.detector.ShortFormDetector
import com.scrollwise.app.detectors.common.AdMarkers

class TikTokDetector : ShortFormDetector {
    override val id = "tiktok"
    override val version = 1
    override fun supports(packageName: String) = packageName in SupportedApps.TIKTOK

    override suspend fun detect(root: AccessibilityNodeInfo, packageName: String): DetectionResult {
        var rootSeen = false
        var title = ""
        var desc = ""
        var ad = false
        root.walk(900) { node ->
            if (!node.isVisibleToUser) return@walk false
            val viewId = node.viewIdResourceName.orEmpty()
            if (viewId.endsWith(":id/view_rootview")) rootSeen = true
            val text = node.text?.toString()?.trim().orEmpty()
            val cd = node.contentDescription?.toString()?.trim().orEmpty()
            if (AdMarkers.isSponsoredLabel(text) || AdMarkers.isSponsoredLabel(cd) || AdMarkers.isCtaLabel(text)) ad = true
            if (viewId.endsWith(":id/title") && text.isNotBlank()) title = text
            if (viewId.endsWith(":id/desc") && text.isNotBlank()) desc = text
            false
        }
        if (!rootSeen) return DetectionResult.NOT_SHORT_FORM
        if (title.isBlank() && desc.isBlank()) return if (ad) DetectionResult.ad("tt-ad") else DetectionResult.PENDING
        val h1 = Hashing.hex(Hashing.fnv1a64(title))
        val h2 = Hashing.hex(Hashing.fnv1a64(desc))
        if (ad) return DetectionResult.ad("tt-ad:$h1:$h2")
        return DetectionResult.reel("tt:$h1:$h2")
    }
}
