package com.scrollwise.app.blocking

import com.scrollwise.app.core.model.SupportedApps
import com.scrollwise.app.counter.repository.ReelRepository
import com.scrollwise.app.settings.ScrollwisePreferences
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ReelLimitGate @Inject constructor(
    private val repository: ReelRepository,
    private val prefs: ScrollwisePreferences
) {
    private data class SeenKey(val key: String, val blocked: Boolean)
    private val currentKeys = mutableMapOf<String, SeenKey>()

    suspend fun shouldBlock(packageName: String, reelKey: String?): Boolean {
        if (!prefs.dailyLimitEnabled || prefs.pauseUntilMs > System.currentTimeMillis()) return false
        if (packageName != SupportedApps.INSTAGRAM && packageName != SupportedApps.YOUTUBE) return false
        val key = reelKey ?: return false
        synchronized(currentKeys) { currentKeys[packageName]?.takeIf { it.key == key }?.let { return it.blocked } }
        val blocked = repository.todayCountOnce() >= prefs.dailyLimit
        synchronized(currentKeys) { currentKeys[packageName] = SeenKey(key, blocked) }
        return blocked
    }

    fun reset(packageName: String? = null) = synchronized(currentKeys) {
        if (packageName == null) currentKeys.clear() else currentKeys.remove(packageName)
    }
}
