package com.scrollwise.app.counter.detector

import android.view.accessibility.AccessibilityNodeInfo
import com.scrollwise.app.core.accessibility.EngineHandle
import com.scrollwise.app.core.accessibility.safeRecycle
import com.scrollwise.app.core.model.DetectionResult
import com.scrollwise.app.core.utils.MonotonicClock
import com.scrollwise.app.core.utils.WallClock
import com.scrollwise.app.counter.diagnostics.DiagnosticEntry
import com.scrollwise.app.counter.diagnostics.DiagnosticsRepository
import com.scrollwise.app.counter.tracker.ReelTracker
import com.scrollwise.app.experience.ExperienceCoordinator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope

/**
 * Detection engine. Accessibility callbacks only [offer] package signals and [offerFlush] control
 * signals; both are processed in order by one [EngineSignalPump] coroutine. Evaluations are coalesced
 * and rate limited (at most one per [minIntervalMs]); flushes are never dropped, coalesced or delayed.
 */
class DetectionEngine(
    private val scope: CoroutineScope,
    private val detectors: List<ShortFormDetector>,
    private val tracker: ReelTracker,
    private val diagnostics: DiagnosticsRepository,
    private val clock: MonotonicClock,
    private val wall: WallClock,
    private val rootProvider: () -> AccessibilityNodeInfo?,
    private val experience: ExperienceCoordinator? = null,
    private val minIntervalMs: Long = DEFAULT_MIN_INTERVAL_MS
) : EngineHandle {
    private val pump = EngineSignalPump(
        scope = scope,
        clock = clock,
        minIntervalMs = minIntervalMs,
        onEvaluate = { pkg -> evaluateSafely(pkg) },
        onFlush = { reason -> flush(reason) },
        onError = { t ->
            diagnostics.recordPass(ok = false)
            diagnostics.add(errorEntry("-", t))
        }
    )

    override fun start() = pump.start()

    override fun stop() = pump.stop()

    override fun offer(packageName: String) = pump.offerEvaluate(packageName)

    override fun offerFlush(reason: String) = pump.offerFlush(reason)

    override suspend fun awaitStopped() = pump.awaitStopped()

    private suspend fun flush(reason: String) {
        tracker.flushAll(reason)
        detectors.forEach { it.reset() }
        experience?.onFlush()
    }

    private suspend fun evaluateSafely(pkg: String) {
        try {
            evaluate(pkg)
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            diagnostics.recordPass(ok = false)
            diagnostics.add(errorEntry(pkg, t))
        }
    }

    private suspend fun evaluate(pkg: String) {
        val detector = detectors.firstOrNull { it.supports(pkg) } ?: return
        val root = rootProvider() ?: return
        try {
            // The active window may already belong to another app; evaluating it would be wrong.
            if (root.packageName?.toString() != pkg) return
            val result: DetectionResult = try {
                detector.detect(root, pkg).also { diagnostics.markDetectorSuccess(detector.id, detector.version) }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                diagnostics.markDetectorFailure(detector.id, detector.version)
                throw t
            }
            if (experience?.beforeTracking(pkg, result) == true) {
                tracker.flushAll("limit-blocked")
                diagnostics.add(
                    DiagnosticEntry(
                        timestampMs = wall.nowMs(), packageName = pkg, detector = detector.id,
                        detectorVersion = detector.version, inShortForm = true, keyHash = result.reelKey,
                        suppressed = false, isAd = false, classification = "BLOCKED", dwellMs = 0,
                        counted = false, reason = "daily-limit"
                    )
                )
                diagnostics.recordPass(ok = true)
                return
            }
            val outcome = tracker.onDetection(pkg, result)
            diagnostics.add(
                DiagnosticEntry(
                    timestampMs = wall.nowMs(),
                    packageName = pkg,
                    detector = detector.id,
                    detectorVersion = detector.version,
                    inShortForm = result.isShortFormScreen,
                    keyHash = result.reelKey,
                    suppressed = result.suppressed,
                    isAd = result.isAd,
                    classification = outcome.classification?.name ?: "-",
                    dwellMs = outcome.dwellMs,
                    counted = outcome.counted,
                    reason = outcome.reason
                )
            )
            diagnostics.recordPass(ok = true)
        } finally {
            root.safeRecycle()
        }
    }

    private fun errorEntry(pkg: String, t: Throwable) = DiagnosticEntry(
        timestampMs = wall.nowMs(),
        packageName = pkg,
        detector = "engine",
        inShortForm = false,
        keyHash = null,
        suppressed = false,
        isAd = false,
        classification = "ERROR",
        dwellMs = 0,
        counted = false,
        reason = t.javaClass.simpleName
    )

    companion object {
        const val DEFAULT_MIN_INTERVAL_MS = 200L
    }
}
