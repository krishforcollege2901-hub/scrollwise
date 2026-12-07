package com.scrollwise.app.core.database

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [ReelEvent::class, DailyAppStats::class, HourlyAppStats::class],
    version = 1,
    exportSchema = true
)
abstract class ScrollwiseDatabase : RoomDatabase() {
    abstract fun statsDao(): StatsDao
}
