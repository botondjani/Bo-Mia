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

    @Test fun `overuse goes negative and locks, the weekend hour opens it again`() {
        val d = day.copy(usedSeconds = 50 * 60L)
        assertEquals(-5, Budget.remainingMinutes(cfg, d))
        assertTrue(Budget.isLocked(cfg, d))
        assertFalse(Budget.isLocked(cfg.withWeekendExtra(), d))
    }

    @Test fun `opens wait 5 s, one second more each time, at most 10 s`() {
        // The first two opens in an hour wait the base; each one after, a second more; up to the most.
        assertEquals(5, Budget.openDelaySeconds(StrictLevel.BALANCED, 0))
        assertEquals(5, Budget.openDelaySeconds(StrictLevel.BALANCED, 1))
        assertEquals(6, Budget.openDelaySeconds(StrictLevel.BALANCED, 2))
        assertEquals(8, Budget.openDelaySeconds(StrictLevel.BALANCED, 4))
        assertEquals(12, Budget.openDelaySeconds(StrictLevel.BALANCED, 40))
        assertEquals(3, Budget.openDelaySeconds(StrictLevel.EASY, 0))
        assertEquals(10, Budget.openDelaySeconds(StrictLevel.EASY, 40))
        assertEquals(20, Budget.openDelaySeconds(StrictLevel.STRICT, 40))
    }

    @Test fun `only unused minutes grow the garden, overuse does not carry over`() {
        assertEquals(45, Budget.unusedMinutesAtClose(cfg, day))
        assertEquals(0, Budget.unusedMinutesAtClose(cfg, day.copy(usedSeconds = 60 * 60L)))
    }

    @Test fun `mood follows the day`() {
        assertEquals(Mood.HAPPY, Moods.of(cfg, day))
        assertEquals(Mood.TIRED, Moods.of(cfg, day.copy(usedSeconds = 40 * 60L)))
    }

    @Test fun `companion line says what today's minutes mean`() {
        assertEquals("45 minutes for today. Shall we put the phone down for a while?", Moods.line(cfg, day))
        assertEquals("Out of minutes: your apps rest until tomorrow. Put the phone down with me?", Moods.line(cfg, day.copy(usedSeconds = 50 * 60L)))
    }

    @Test fun `status names the companion's mood`() {
        assertEquals("Bo is happy", Moods.status("Bo", Mood.HAPPY))
        assertEquals("Mia is sleepy", Moods.status("Mia", Mood.TIRED))
    }
}
