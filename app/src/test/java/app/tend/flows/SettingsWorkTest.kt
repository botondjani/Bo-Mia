package app.tend.flows

import app.tend.core.*
import app.tend.data.TendStore
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Each setting, changed, does what it says where it matters. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SettingsWorkTest {
    private val ctx = org.robolectric.RuntimeEnvironment.getApplication()
    private val s = TendStore(ctx)

    @Test fun strictModeSetsTheWait() {
        // One switch: 5 seconds, or 10 in Strict mode (an old "Easy" is just the normal now).
        s.strictLevel = StrictLevel.EASY
        assertEquals(5, Budget.openDelaySeconds(s.effectiveStrict))
        s.setStrict(true)
        assertEquals(10, Budget.openDelaySeconds(s.effectiveStrict))
    }

    @Test fun nightRestClosesFromItsHourUntilSeven() {
        s.eveningFrom = 22
        s.eveningMode = EveningMode.LOCK
        val bed = s.lockSchedules.first { it.id == "bed" }
        assertTrue(bed.on); assertEquals(22, bed.from); assertEquals(7, bed.to)
        s.eveningMode = EveningMode.OFF
        assertFalse(s.lockSchedules.first { it.id == "bed" }.on)
        assertEquals(1, s.lockSchedules.size) // work hours are gone
    }

    @Test fun appModes() {
        s.blockedPackages = setOf("a.b")
        assertTrue(s.pausesOnOpen("a.b"))
        // "Only count" is gone: an old setting of it still gets the Megállító.
        s.setAppMode("a.b", AppMode.COUNT)
        assertTrue(s.pausesOnOpen("a.b"))
        s.setAppMode("a.b", AppMode.STOP)
        assertTrue(s.pausesOnOpen("a.b"))
    }

    @Test fun notesLevel() {
        s.applyNotesLevel(NotesLevel.QUIET)
        assertFalse(s.notesMorning || s.notesNudges || s.reminderEnabled || s.weeklyLetter)
        s.applyNotesLevel(NotesLevel.NORMAL)
        assertTrue(s.notesMorning && s.notesNudges && s.reminderEnabled && s.weeklyLetter)
    }

    @Test fun dayOffLiftsTheNightRest() {
        val h = java.time.LocalTime.now().hour
        if (h in 3..7) return // the rest would start as (or after) it ends at 7:00
        s.eveningFrom = h; s.eveningMode = EveningMode.LOCK
        assertNotNull(s.activeLock("a.b"))
        s.pause(1)
        assertNull(s.activeLock("a.b"))
    }

    @Test fun budget() {
        s.baseConfig = s.baseConfig.copy(freeMinutes = 30)
        assertEquals(30, s.baseConfig.freeMinutes)
        // From half an hour to four hours.
        s.baseConfig = s.baseConfig.copy(freeMinutes = 15)
        assertEquals(30, s.baseConfig.freeMinutes)
        s.baseConfig = s.baseConfig.copy(freeMinutes = 300)
        assertEquals(240, s.baseConfig.freeMinutes)
        // The morning opens what's set (at most half); a grown plant opens as many minutes more.
        s.baseConfig = s.baseConfig.copy(freeMinutes = 120, morningMinutes = 40)
        assertEquals(40, s.config.freeMinutes)
        assertEquals(80, s.unlockable)
        s.plant(app.tend.core.Plant(System.currentTimeMillis(), 45, app.tend.core.Species.DAISY, grown = true))
        assertEquals(85, s.config.freeMinutes)
        s.plant(app.tend.core.Plant(System.currentTimeMillis(), 30, app.tend.core.Species.DAISY, grown = false))
        assertEquals(85, s.config.freeMinutes)
        s.baseConfig = s.baseConfig.copy(morningMinutes = 90)
        assertEquals(60, s.baseConfig.morningMinutes)
    }
}
