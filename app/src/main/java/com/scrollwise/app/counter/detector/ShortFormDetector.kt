package com.scrollwise.app.counter.detector

import android.view.accessibility.AccessibilityNodeInfo
import com.scrollwise.app.core.model.DetectionResult

/**
 * One implementation per target app. Implementations must not retain [AccessibilityNodeInfo]
 * objects after [detect] returns and must never expose raw UI text in the result.
 */
interface ShortFormDetector {
    /** Stable id used in diagnostics. */
    val id: String

    /** Bump when this detector's identifiers/heuristics change. */
    val version: Int

    fun supports(packageName: String): Boolean

    suspend fun detect(root: AccessibilityNodeInfo, packageName: String): DetectionResult

    /** Forget any per-session state (left the app, screen off, service restarted). */
    fun reset() {}
}
