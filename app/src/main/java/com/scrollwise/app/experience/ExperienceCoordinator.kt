package com.scrollwise.app.experience

import com.scrollwise.app.blocking.BlockOverlayLauncher
import com.scrollwise.app.blocking.ReelLimitGate
import com.scrollwise.app.core.model.DetectionResult
import com.scrollwise.app.counter.repository.ReelRepository
import com.scrollwise.app.overlay.OverlayController
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ExperienceCoordinator @Inject constructor(
    private val limits: ReelLimitGate,
    private val blockOverlay: BlockOverlayLauncher,
    private val overlay: OverlayController,
    private val repository: ReelRepository
) {
    private var lastOverlayRefresh = 0L

    suspend fun beforeTracking(packageName: String, result: DetectionResult): Boolean {
        if (!result.isShortFormScreen) {
            limits.reset(packageName)
            overlay.hide()
            return false
        }
        if (!result.suppressed && !result.isAd) {
            val now = System.currentTimeMillis()
            if (now - lastOverlayRefresh > 800L) {
                overlay.showOrUpdate(repository.todayCountOnce())
                lastOverlayRefresh = now
            }
        }
        if (result.reelKey != null && limits.shouldBlock(packageName, result.reelKey)) {
            overlay.hide()
            blockOverlay.show(packageName)
            return true
        }
        return false
    }

    fun onFlush() { limits.reset(); overlay.hide() }
    fun hideOverlay() = overlay.hide()
}
