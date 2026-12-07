package com.scrollwise.app.core.database

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** One counted reel. Holds only package, time and duration: never any on-screen text. */
@Entity(tableName = "reel_events", indices = [Index("dateKey")])
data class ReelEvent(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long,
    val appPackage: String,
    val viewDurationMs: Long,
    val dateKey: String,
    val hour: Int
)

@Entity(tableName = "daily_app_stats", primaryKeys = ["date", "appPackage"])
data class DailyAppStats(
    val date: String,
    val appPackage: String,
    val displayName: String,
    val reelCount: Int,
    val viewDurationMs: Long,
    val lastSyncedCount: Int = 0
)

@Entity(tableName = "hourly_app_stats", primaryKeys = ["date", "hour", "appPackage"])
data class HourlyAppStats(
    val date: String,
    val hour: Int,
    val appPackage: String,
    val reelCount: Int,
    val viewDurationMs: Long
)


data class DailyTotal(val date: String, val reelCount: Int)
