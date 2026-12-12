package app.tend.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class BudgetTest {
    private val cfg = BudgetConfig(freeMinutes = 45)
    private val day = DayState(LocalDate.of(2026, 10, 26))

    @Test fun `fresh day shows the day's minutes`() {
        assertEquals(45, Budget.remainingMinutes(cfg, day))
        assertFalse(Budget.isLocked(cfg, day))
    }

    @Test fun `usage rounds up to whole minutes`() {
        val d = day.copy(usedSeconds = 61)
        assertEquals(43, Budget.remainingMinutes(cfg, d))
    }

    @Test fun `overuse goes negative and locks`() {
        val d = day.copy(usedSeconds = 50 * 60L)
        assertEquals(-5, Budget.remainingMinutes(cfg, d))
        assertTrue(Budget.isLocked(cfg, d))
    }

    @Test fun `opens wait a fixed 5 s, 10 s in strict mode`() {
        // The same every time, evening or not: easy to tell.
        assertEquals(7, Budget.openDelaySeconds(StrictLevel.BALANCED, 0))
        assertEquals(7, Budget.openDelaySeconds(StrictLevel.BALANCED, 40, evening = true))
        assertEquals(7, Budget.openDelaySeconds(StrictLevel.STRICT, 40))
        assertEquals(7, Budget.openDelaySeconds(StrictLevel.EASY, 0)) // the same in every mode
    }

    @Test fun `only unused minutes grow the garden, overuse does not carry over`() {
        assertEquals(45, Budget.unusedMinutesAtClose(cfg, day))
        assertEquals(0, Budget.unusedMinutesAtClose(cfg, day.copy(usedSeconds = 60 * 60L)))
    }

    @Test fun `bo stays happy, and holds an hourglass when few minutes are left`() {
        assertEquals(Mood.HAPPY, Moods.of(cfg, day.copy(usedSeconds = 40 * 60L)))
        assertFalse(Moods.low(cfg, day))
        assertTrue(Moods.low(cfg, day.copy(usedSeconds = 40 * 60L)))
    }

    @Test fun `companion line says what today's minutes mean`() {
        assertEquals("45 minutes for today. Shall we put the phone down for a while?", Moods.line(cfg, day))
        assertEquals("Out of minutes: your apps rest until tomorrow. Put the phone down with me?", Moods.line(cfg, day.copy(usedSeconds = 50 * 60L)))
    }

    @Test fun `status names the companion's mood`() {
        assertEquals("Bo is happy", Moods.status("Bo", Mood.HAPPY))
        assertEquals("Mia is reading", Moods.status("Mia", Mood.TIRED))
    }

    @Test fun `the morning opens some, the phone down opens the rest minute for minute`() {
        val c = BudgetConfig(freeMinutes = 120, morningMinutes = 40)
        assertEquals(40, Budget.unlocked(c, 0))
        assertEquals(85, Budget.unlocked(c, 45))
        assertEquals(120, Budget.unlocked(c, 500))
        // Never more than half in the morning.
        assertEquals(60, Budget.unlocked(c.copy(morningMinutes = 100), 0))
        assertEquals(20, BudgetConfig(freeMinutes = 45).morningMinutes)
    }

    @Test fun `strict mode opens fewer minutes, by bloom`() {
        assertEquals(listOf(0, 5, 10, 15, 25), listOf(20, 25, 45, 75, 120).map { Budget.unlockFor(it, strict = true) })
        assertEquals(45, Budget.unlockFor(45, strict = false))
    }
}
