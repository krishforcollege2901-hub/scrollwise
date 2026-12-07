package com.scrollwise.app.detectors.instagram

import com.scrollwise.app.core.model.SupportedApps

/** All Instagram identifiers and tunables live here so app updates need a one-file fix. */
object InstagramConstants {
    const val DETECTOR_VERSION = 1

    val PACKAGES = setOf(SupportedApps.INSTAGRAM, SupportedApps.INSTAGRAM_LITE)

    const val PAGER_SUFFIX = "clips_viewer_view_pager"
    const val VIDEO_CONTAINER_SUFFIX = "clips_video_container"
    const val MEDIA_COMPONENT_SUFFIX = "clips_media_component"
    const val CAPTION_COMPONENT_SUFFIX = "clips_caption_component"
    const val COMMENT_EDIT_SUFFIX = "layout_comment_thread_edittext"
    const val SNACKBAR_SUFFIX = "igds_snackbar"

    fun viewId(packageName: String, suffix: String) = "$packageName:id/$suffix"

    const val KEY_PREFIX = "ig:"
    const val STABILITY_MS = 1000L
    const val MAX_AD_SCAN_NODES = 800
    const val AD_SCAN_MIN_INTERVAL_MS = 1000L
    const val MAX_CAPTION_NODES = 200
    const val MIN_CAPTION_LENGTH = 6
}
