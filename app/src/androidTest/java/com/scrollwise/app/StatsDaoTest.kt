package com.scrollwise.app

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.scrollwise.app.core.database.ScrollwiseDatabase
import com.scrollwise.app.core.database.StatsDao
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Instrumented (needs a device/emulator). Verifies counts AND durations in event, daily and hourly rows. */
@RunWith(AndroidJUnit4::class)
class StatsDaoTest {
    private lateinit var db: ScrollwiseDatabase
    private lateinit var dao: StatsDao
    private val day = "2026-12-05"
    private val pkg = "p"

    @Before fun setUp() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(ctx, ScrollwiseDatabase::class.java).allowMainThreadQueries().build()
        dao = db.statsDao()
    }

    @After fun tearDown() = db.close()

    @Test fun countAt750ThenExitAt2500AccountsDurationExactlyOnce() = runBlocking {
        val id = dao.recordCounted(pkg, "P", 1L, day, 10, 750)

        // after the initial count
        assertEquals(750L, dao.getEvent(id)!!.viewDurationMs)
        assertEquals(1, dao.getDaily(day, pkg)!!.reelCount)
        assertEquals(750L, dao.getDaily(day, pkg)!!.viewDurationMs)
        assertEquals(1, dao.getHourly(day, 10, pkg)!!.reelCount)
        assertEquals(750L, dao.getHourly(day, 10, pkg)!!.viewDurationMs)

        // reel ends at 2500 ms
        dao.updateDuration(id, 2_500)
        assertEquals(2_500L, dao.getEvent(id)!!.viewDurationMs)
        assertEquals(1, dao.getDaily(day, pkg)!!.reelCount)
        assertEquals(2_500L, dao.getDaily(day, pkg)!!.viewDurationMs)
        assertEquals(1, dao.getHourly(day, 10, pkg)!!.reelCount)
        assertEquals(2_500L, dao.getHourly(day, 10, pkg)!!.viewDurationMs)

        // updating again with the same value must not add anything
        dao.updateDuration(id, 2_500)
        assertEquals(2_500L, dao.getDaily(day, pkg)!!.viewDurationMs)
        assertEquals(2_500L, dao.getHourly(day, 10, pkg)!!.viewDurationMs)
    }

    @Test fun smallerDurationNeverReducesAnything() = runBlocking {
        val id = dao.recordCounted(pkg, "P", 1L, day, 10, 750)
        dao.updateDuration(id, 2_500)

        dao.updateDuration(id, 2_000) // an accidental smaller value must be ignored

        assertEquals(2_500L, dao.getEvent(id)!!.viewDurationMs)
        assertEquals(1, dao.getDaily(day, pkg)!!.reelCount)
        assertEquals(2_500L, dao.getDaily(day, pkg)!!.viewDurationMs)
        assertEquals(1, dao.getHourly(day, 10, pkg)!!.reelCount)
        assertEquals(2_500L, dao.getHourly(day, 10, pkg)!!.viewDurationMs)

        dao.updateDuration(id, 0)     // zero and equal values are ignored as well
        assertEquals(2_500L, dao.getEvent(id)!!.viewDurationMs)
        assertEquals(2_500L, dao.getDaily(day, pkg)!!.viewDurationMs)
    }

    @Test fun twoReelsSameHourSumCountsAndDurations() = runBlocking {
        val a = dao.recordCounted(pkg, "P", 1L, day, 10, 750)
        val b = dao.recordCounted(pkg, "P", 2L, day, 10, 800)
        dao.updateDuration(a, 1_000)
        dao.updateDuration(b, 2_000)
        assertEquals(2, dao.countForDate(day))
        assertEquals(3_000L, dao.getDaily(day, pkg)!!.viewDurationMs)
        assertEquals(2, dao.getHourly(day, 10, pkg)!!.reelCount)
        assertEquals(3_000L, dao.getHourly(day, 10, pkg)!!.viewDurationMs)
    }

    @Test fun differentPackagesAndHoursAreSeparateRows() = runBlocking {
        dao.recordCounted("a", "A", 1L, day, 10, 750)
        dao.recordCounted("b", "B", 2L, day, 11, 750)
        assertEquals(1, dao.getDaily(day, "a")!!.reelCount)
        assertEquals(1, dao.getDaily(day, "b")!!.reelCount)
        assertNotNull(dao.getHourly(day, 11, "b"))
        assertEquals(2, dao.countForDate(day))
    }

    @Test fun lateDurationUpdateAfterMidnightStaysOnTheOriginalDay() = runBlocking {
        val id = dao.recordCounted(pkg, "P", 1L, day, 23, 750)
        // the reel ends after midnight; the delta must still land on the reel's own day and hour
        dao.updateDuration(id, 3_000)
        assertEquals(3_000L, dao.getDaily(day, pkg)!!.viewDurationMs)
        assertEquals(3_000L, dao.getHourly(day, 23, pkg)!!.viewDurationMs)
        assertEquals(0, dao.countForDate("2026-12-06"))
    }

    @Test fun newDayStartsAtZeroWithoutDeletingOldRows() = runBlocking {
        dao.recordCounted(pkg, "P", 1L, day, 23, 800)
        assertEquals(0, dao.countForDate("2026-12-06"))
        assertEquals(1, dao.countForDate(day))
        assertEquals(1, dao.dailyRowCount())
        dao.recordCounted(pkg, "P", 2L, "2026-12-06", 0, 800)
        assertEquals(1, dao.countForDate("2026-12-06"))
        assertEquals(1, dao.countForDate(day))
        assertEquals(2, dao.dailyRowCount())
    }
}
