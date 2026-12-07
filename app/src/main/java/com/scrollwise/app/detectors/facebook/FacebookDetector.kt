package com.scrollwise.app.detectors.facebook

import android.graphics.Rect
import android.view.accessibility.AccessibilityNodeInfo
import com.scrollwise.app.core.accessibility.walk
import com.scrollwise.app.core.model.DetectionResult
import com.scrollwise.app.core.model.SupportedApps
import com.scrollwise.app.core.utils.Hashing
import com.scrollwise.app.core.utils.MonotonicClock
import com.scrollwise.app.counter.detector.ShortFormDetector
import com.scrollwise.app.detectors.common.AdMarkers

class FacebookDetector(private val clock: MonotonicClock) : ShortFormDetector {
    override val id = "facebook"
    override val version = 1
    override fun supports(packageName: String) = packageName == SupportedApps.FACEBOOK || packageName == SupportedApps.FACEBOOK_LITE

    override suspend fun detect(root: AccessibilityNodeInfo, packageName: String): DetectionResult {
        val screen = Rect().also(root::getBoundsInScreen)
        if (screen.width() <= 0) return DetectionResult.NOT_SHORT_FORM
        var fullWidthVideo = false
        var searchVisible = false
        var author: String? = null
        var caption: String? = null
        var isAd = false

        root.walk(900) { node ->
            if (!node.isVisibleToUser) return@walk false
            val cls = node.className?.toString().orEmpty()
            val rect = Rect().also(node::getBoundsInScreen)
            val leftOk = rect.left <= (screen.width() * 0.03f)
            val rightOk = rect.right >= (screen.width() * 0.97f)
            if (leftOk && rightOk && rect.height() >= 800) fullWidthVideo = true
            if (cls.endsWith("AutoCompleteTextView")) searchVisible = true

            val text = node.text?.toString()?.trim().orEmpty()
            val desc = node.contentDescription?.toString()?.trim().orEmpty()
            if (AdMarkers.isSponsoredLabel(text) || AdMarkers.isSponsoredLabel(desc) ||
                AdMarkers.isCtaLabel(text) || AdMarkers.isCtaLabel(desc)) isAd = true
            if (cls.endsWith("Button") && text.length > 2 && !AdMarkers.isCtaLabel(text) && author == null) author = text
            if (cls.endsWith("ViewGroup") && text.length > 20 && (caption?.length ?: 0) < text.length) caption = text
            false
        }
        if (!fullWidthVideo || searchVisible) return DetectionResult.NOT_SHORT_FORM
        val identity = when {
            !author.isNullOrBlank() || !caption.isNullOrBlank() -> "${author.orEmpty()}|${caption.orEmpty().take(80)}"
            else -> "bucket:${clock.elapsedMs() / 10_000L}"
        }
        val hash = Hashing.hex(Hashing.fnv1a64(identity))
        if (isAd) return DetectionResult.ad("fb-ad:$hash")
        return DetectionResult.reel("fb:$hash")
    }
}
