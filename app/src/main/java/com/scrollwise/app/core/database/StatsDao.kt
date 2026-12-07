package com.scrollwise.app.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
abstract class StatsDao {

    @Insert
    abstract suspend fun insertEvent(event: ReelEvent): Long

    @Query("SELECT * FROM reel_events WHERE id = :id")
    abstract suspend fun getEvent(id: Long): ReelEvent?

    @Query("UPDATE reel_events SET viewDurationMs = :durationMs WHERE id = :id")
    abstract suspend fun setEventDuration(id: Long, durationMs: Long)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    abstract suspend fun ensureDaily(row: DailyAppStats): Long

    @Query(
        "UPDATE daily_app_stats SET reelCount = reelCount + :countDelta, " +
            "viewDurationMs = viewDurationMs + :durationDelta WHERE date = :date AND appPackage = :pkg"
    )
    abstract suspend fun addDaily(date: String, pkg: String, countDelta: Int, durationDelta: Long)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    abstract suspend fun ensureHourly(row: HourlyAppStats): Long

    @Query(
        "UPDATE hourly_app_stats SET reelCount = reelCount + :countDelta, " +
            "viewDurationMs = viewDurationMs + :durationDelta " +
            "WHERE date = :date AND hour = :hour AND appPackage = :pkg"
    )
    abstract suspend fun addHourly(date: String, hour: Int, pkg: String, countDelta: Int, durationDelta: Long)

    /** Insert the event and bump daily + hourly aggregates atomically. Returns the event id. */
    @Transaction
    open suspend fun recordCounted(
        pkg: String,
        displayName: String,
        timestamp: Long,
        dateKey: String,
        hour: Int,
        durationMs: Long
    ): Long {
        val id = insertEvent(ReelEvent(0, timestamp, pkg, durationMs, dateKey, hour))
        ensureDaily(DailyAppStats(dateKey, pkg, displayName, 0, 0L))
        addDaily(dateKey, pkg, 1, durationMs)
        ensureHourly(HourlyAppStats(dateKey, hour, pkg, 0, 0L))
        addHourly(dateKey, hour, pkg, 1, durationMs)
        return id
    }

    /**
     * A counted reel ended: raise its duration and propagate the increase to the aggregates.
     * Durations are monotonic: a value that is not larger than the stored one changes nothing.
     */
    @Transaction
    open suspend fun updateDuration(eventId: Long, newDurationMs: Long) {
        val event = getEvent(eventId) ?: return
        val delta = newDurationMs - event.viewDurationMs
        if (delta <= 0L) return
        setEventDuration(eventId, newDurationMs)
        addDaily(event.dateKey, event.appPackage, 0, delta)
        addHourly(event.dateKey, event.hour, event.appPackage, 0, delta)
    }

    @Query("SELECT COALESCE(SUM(reelCount), 0) FROM daily_app_stats WHERE date = :date")
    abstract fun observeCountForDate(date: String): Flow<Int>

    @Query("SELECT COALESCE(SUM(reelCount), 0) FROM daily_app_stats WHERE date = :date")
    abstract suspend fun countForDate(date: String): Int

    @Query("SELECT * FROM daily_app_stats WHERE date = :date ORDER BY reelCount DESC")
    abstract fun observeDailyByApp(date: String): Flow<List<DailyAppStats>>

    @Query("SELECT * FROM hourly_app_stats WHERE date = :date ORDER BY hour")
    abstract fun observeHourly(date: String): Flow<List<HourlyAppStats>>

    @Query("SELECT * FROM daily_app_stats WHERE date = :date AND appPackage = :pkg")
    abstract suspend fun getDaily(date: String, pkg: String): DailyAppStats?

    @Query("SELECT * FROM hourly_app_stats WHERE date = :date AND hour = :hour AND appPackage = :pkg")
    abstract suspend fun getHourly(date: String, hour: Int, pkg: String): HourlyAppStats?


    @Query("SELECT date, SUM(reelCount) AS reelCount FROM daily_app_stats GROUP BY date ORDER BY date DESC LIMIT 30")
    abstract fun observeRecentDailyTotals(): Flow<List<DailyTotal>>

    @Query("SELECT COUNT(*) FROM daily_app_stats")
    abstract suspend fun dailyRowCount(): Int
}
