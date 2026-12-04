package app.tend.core

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class OverviewTest {
    private val day = LocalDate.of(2026, 12, 4) // a Friday
    private fun at(d: LocalDate) = d.atStartOfDay(ZoneId.systemDefault()).plusHours(10).toInstant().toEpochMilli()

    @Test fun periods() {
        assertEquals(LocalDate.of(2026, 11, 30)..LocalDate.of(2026, 12, 6), Period.WEEK.range(day))
        assertEquals(LocalDate.of(2026, 12, 1)..LocalDate.of(2026, 12, 31), Period.MONTH.range(day))
        assertEquals(7, Period.WEEK.buckets(day).size)
        assertEquals(31, Period.MONTH.buckets(day).size)
        assertEquals(12, Period.YEAR.buckets(day).size)
        assertEquals(LocalDate.of(2026, 11, 27), Period.WEEK.shift(day, -1))
    }

    @Test fun statsCountOnlyTheWeekAndKnownDays() {
        val plants = listOf(
            Plant(at(day), 30, Species.DAISY, true), Plant(at(day.minusDays(1)), 20, Species.DAISY, false),
            Plant(at(day.minusDays(7)), 60, Species.DAISY, true), // last week
        )
        val screen = mapOf(day.minusDays(1) to 120, day to 60, day.minusDays(8) to 500)
        val s = PeriodStats.of(Period.WEEK.range(day), plants, screen, emptyMap(), day)
        assertEquals(1, s.grown); assertEquals(1, s.wilted); assertEquals(30, s.phoneDown)
        assertEquals(180, s.screen); assertEquals(90, s.screenPerDay)
        assertEquals(null, s.appsPerDay)
    }
}
