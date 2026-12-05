package app.tend.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class CollectionTest {
    private val today = LocalDate.of(2026, 12, 5) // a Saturday
    private fun at(d: LocalDate, grown: Boolean = true, sp: Species = Species.DAISY) =
        Plant(d.atTime(10, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(), 30, sp, grown)

    @Test fun `the run holds until the day is over, and counts today once something grew`() {
        val plants = listOf(at(today.minusDays(1)), at(today.minusDays(2)), at(today.minusDays(4)))
        assertEquals(2, Streak.current(plants, today))
        assertEquals(3, Streak.current(plants + at(today), today))
        // A wilted plant or a twinflower doesn't make a day.
        assertEquals(0, Streak.current(listOf(at(today.minusDays(1), grown = false), at(today.minusDays(1), sp = Species.TWINFLOWER)), today))
        assertEquals(3, Streak.best(plants + at(today)))
    }

    @Test fun `the weekly goal adds up everyone planting this week, two people at least`() {
        val me = WeeklyGoal.Member("Te", "BO", 3, me = true)
        val k = WeeklyGoal.key(today)
        assertEquals("2026-W49", k)
        val alone = WeeklyGoal.of(me, listOf(Triple(WeeklyGoal.Member("Anna", "BO", 0), "2026-W48", 9)), today)
        assertEquals(10, alone.target); assertEquals(1, alone.members.size); assertFalse(alone.done)
        val two = WeeklyGoal.of(me, listOf(Triple(WeeklyGoal.Member("Anna", "BO", 0), k, 7), Triple(WeeklyGoal.Member("Bence", "BO", 0), k, 0)), today)
        assertEquals(10, two.target); assertEquals(10, two.total); assertTrue(two.done)
        assertEquals(2, WeeklyGoal.daysLeft(today))
    }

    @Test fun `the collection counts each kind`() {
        val c = Collected.of(listOf(at(today), at(today.minusDays(3)), at(today, grown = false, sp = Species.ROSE)))
        assertEquals(2, c.getValue(Species.DAISY).grown)
        assertEquals(today.minusDays(3), c.getValue(Species.DAISY).first)
        assertFalse(c.getValue(Species.ROSE).found)
        assertTrue(Species.entries.all { it.line.isNotBlank() })
    }
}
