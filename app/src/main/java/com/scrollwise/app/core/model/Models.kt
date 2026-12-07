package com.scrollwise.app.core.model

/** Output of one detector pass over the accessibility tree. Contains no raw UI text. */
data class DetectionResult(
    val isShortFormScreen: Boolean,
    val reelKey: String?,
    val suppressed: Boolean,
    val isAd: Boolean
) {
    companion object {
        /** Not inside a short-form player. */
        val NOT_SHORT_FORM = DetectionResult(false, null, false, false)

        /** Inside the player but a temporary overlay (comments, snackbar...) covers it. */
        val SUPPRESSED = DetectionResult(true, null, true, false)

        /** Inside the player but no stable identity is available yet. */
        val PENDING = DetectionResult(true, null, false, false)

        fun ad(key: String? = null) = DetectionResult(true, key, false, true)
        fun reel(key: String) = DetectionResult(true, key, false, false)
    }
}

enum class ReelClassification { NEW, SAME, RECENT }

/**
 * The reel currently being tracked. [token] is an immutable start token used to make
 * sure a delayed count job can only act on the session that scheduled it.
 */
data class ActiveReel(
    val packageName: String,
    val key: String,
    val startedAtElapsedMs: Long,
    val counted: Boolean,
    val eventId: Long?,
    val token: Long
)
