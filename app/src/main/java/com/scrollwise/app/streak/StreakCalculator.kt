package com.scrollwise.app.streak

import com.scrollwise.app.core.database.DailyTotal
import java.time.LocalDate

object StreakCalculator {
    fun current(rows: List<DailyTotal>, limit: Int, today: LocalDate = LocalDate.now()): Int {
        val map = rows.associateBy { LocalDate.parse(it.date) }
        var day = today.minusDays(1) // today is not final yet; streak represents completed days
        var streak = 0
        while (true) {
            val row = map[day] ?: break
            if (row.reelCount > limit) break
            streak++
            day = day.minusDays(1)
        }
        return streak
    }
}
