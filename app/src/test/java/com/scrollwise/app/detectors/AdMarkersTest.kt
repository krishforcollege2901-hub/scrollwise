package com.scrollwise.app.detectors

import com.scrollwise.app.detectors.common.AdMarkers
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdMarkersTest {
    @Test fun sponsoredLabels() {
        assertTrue(AdMarkers.isSponsoredLabel("Sponsored"))
        assertTrue(AdMarkers.isSponsoredLabel("  sponsored · Brand "))
        assertTrue(AdMarkers.isSponsoredLabel("Paid partnership with Acme"))
        assertFalse(AdMarkers.isSponsoredLabel("This is not a sponsored thing"))
        assertFalse(AdMarkers.isSponsoredLabel(null))
    }

    @Test fun ctaLabelsAreExactMatch() {
        assertTrue(AdMarkers.isCtaLabel("Learn More"))
        assertTrue(AdMarkers.isCtaLabel(" shop now "))
        assertFalse(AdMarkers.isCtaLabel("learn more about cats"))
    }

    @Test fun sponsoredReelDescription() {
        assertTrue(AdMarkers.descriptionMarksSponsoredReel("Sponsored Reel by someone. 0:15"))
        assertFalse(AdMarkers.descriptionMarksSponsoredReel("Reel by someone. 0:15"))
    }
}
