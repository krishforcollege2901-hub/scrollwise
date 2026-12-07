package com.scrollwise.app.detectors.instagram

import android.view.accessibility.AccessibilityNodeInfo
import com.scrollwise.app.core.accessibility.hasVisible
import com.scrollwise.app.core.accessibility.walk
import com.scrollwise.app.core.accessibility.withFirstVisible
import com.scrollwise.app.core.model.DetectionResult
import com.scrollwise.app.core.utils.Hashing
import com.scrollwise.app.core.utils.MonotonicClock
import com.scrollwise.app.counter.detector.ShortFormDetector
import com.scrollwise.app.detectors.common.AdMarkers
import com.scrollwise.app.detectors.common.IdentityStabilizer
import com.scrollwise.app.detectors.common.ThrottledVerdict
import com.scrollwise.app.detectors.instagram.InstagramConstants as C

/**
 * Instagram Reels detector.
 *
 *  1. Requires the Reels pager to be visible.
 *  2. Suppresses while the comment editor or a snackbar is visible (temporary overlays).
 *  3. Reads the visible video container (fallback: media component) description and the caption.
 *  4. Flags sponsored reels (described as sponsored, or a visible sponsored/CTA label).
 *  5. Derives a stable key through [IdentityStabilizer]; only hashes leave this class.
 */
class InstagramDetector(clock: MonotonicClock) : ShortFormDetector {

    override val id: String = "instagram"
    override val version: Int = C.DETECTOR_VERSION

    private val stabilizer = IdentityStabilizer(C.KEY_PREFIX, C.STABILITY_MS) { clock.elapsedMs() }
    private val adVerdict = ThrottledVerdict(C.AD_SCAN_MIN_INTERVAL_MS) { clock.elapsedMs() }

    override fun supports(packageName: String): Boolean = packageName in C.PACKAGES

    override fun reset() {
        stabilizer.reset()
        adVerdict.reset()
    }

    override suspend fun detect(root: AccessibilityNodeInfo, packageName: String): DetectionResult {
        val pagerId = C.viewId(packageName, C.PAGER_SUFFIX)
        if (!root.hasVisible(pagerId)) {
            reset()
            return DetectionResult.NOT_SHORT_FORM
        }
        if (root.hasVisible(C.viewId(packageName, C.COMMENT_EDIT_SUFFIX)) || root.hasVisible(C.viewId(packageName, C.SNACKBAR_SUFFIX))) {
            return DetectionResult.SUPPRESSED
        }

        val description: String = root.withFirstVisible(C.viewId(packageName, C.VIDEO_CONTAINER_SUFFIX)) { it.contentDescription?.toString() }
            ?: root.withFirstVisible(C.viewId(packageName, C.MEDIA_COMPONENT_SUFFIX)) { it.contentDescription?.toString() }
            ?: return DetectionResult.PENDING

        // Only the hash of the description is used as the cache identity; the text itself stays local.
        val descriptionHash = Hashing.fnv1a64(description)
        val isAd = AdMarkers.descriptionMarksSponsoredReel(description) ||
            adVerdict.get(descriptionHash) { containsAdMarker(root) }
        if (isAd) return DetectionResult.ad("ig-ad:${Hashing.hex(descriptionHash)}")

        val caption: String? = root.withFirstVisible(C.viewId(packageName, C.CAPTION_COMPONENT_SUFFIX)) { longestLabel(it) }
        val key = stabilizer.update(
            descHash = descriptionHash,
            captionHash = Hashing.fnv1a64(caption.orEmpty()),
            captionPresent = !caption.isNullOrBlank()
        )
        return DetectionResult.reel(key)
    }

    private fun containsAdMarker(root: AccessibilityNodeInfo): Boolean {
        var found = false
        root.walk(C.MAX_AD_SCAN_NODES) { node ->
            if (node.isVisibleToUser) {
                val text = node.text?.toString()
                val desc = node.contentDescription?.toString()
                if (AdMarkers.isSponsoredLabel(text) || AdMarkers.isSponsoredLabel(desc) ||
                    AdMarkers.isCtaLabel(text) || AdMarkers.isCtaLabel(desc)
                ) {
                    found = true
                }
            }
            found
        }
        return found
    }

    /** Longest visible text/description (>= MIN_CAPTION_LENGTH) in the caption subtree. */
    private fun longestLabel(captionRoot: AccessibilityNodeInfo): String? {
        var best: String? = null
        captionRoot.walk(C.MAX_CAPTION_NODES) { node ->
            for (candidate in arrayOf(node.contentDescription?.toString(), node.text?.toString())) {
                val t = candidate?.trim()
                if (t != null && t.length >= C.MIN_CAPTION_LENGTH && t.length > (best?.length ?: 0)) best = t
            }
            false
        }
        return best
    }
}
