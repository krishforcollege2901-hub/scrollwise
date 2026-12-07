package com.scrollwise.app.counter.repository

import com.scrollwise.app.core.database.DailyAppStats
import com.scrollwise.app.core.database.HourlyAppStats
import com.scrollwise.app.core.database.StatsDao
import com.scrollwise.app.core.model.SupportedApps
import com.scrollwise.app.core.utils.DateKeys
import com.scrollwise.app.core.utils.WallClock
import com.scrollwise.app.counter.tracker.ReelSink
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ReelRepository @Inject constructor(
    private val dao: StatsDao,
    private val wall: WallClock
) : ReelSink {

    override suspend fun recordCountedReel(packageName: String, durationMs: Long): Long {
        val now = wall.nowMs()
        return dao.recordCounted(
            pkg = packageName,
            displayName = SupportedApps.displayName(packageName),
            timestamp = now,
            dateKey = DateKeys.dateKey(now),
            hour = DateKeys.hourOf(now),
            durationMs = durationMs
        )
    }

    override suspend fun updateReelDuration(eventId: Long, durationMs: Long) {
        dao.updateDuration(eventId, durationMs)
    }

    /** Emits the current local date key and re-emits when the date rolls over. */
    private fun dateKeyFlow(): Flow<String> = flow {
        while (true) {
            emit(DateKeys.dateKey(wall.nowMs()))
            delay(DATE_POLL_MS)
        }
    }.distinctUntilChanged()

    fun observeTodayCount(): Flow<Int> = dateKeyFlow().flatMapLatest { dao.observeCountForDate(it) }

    fun observeTodayByApp(): Flow<List<DailyAppStats>> = dateKeyFlow().flatMapLatest { dao.observeDailyByApp(it) }

    fun observeTodayHourly(): Flow<List<HourlyAppStats>> = dateKeyFlow().flatMapLatest { dao.observeHourly(it) }

    suspend fun todayCountOnce(): Int = dao.countForDate(DateKeys.dateKey(wall.nowMs()))

    fun observeRecentDailyTotals() = dao.observeRecentDailyTotals()

    private companion object {
        const val DATE_POLL_MS = 30_000L
    }
}
