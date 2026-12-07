package app.tend.flows

import app.tend.core.*
import app.tend.data.TendStore
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class GentleDaysTest {
    @Test fun firstTwoDaysAreGentle() {
        val ctx = org.robolectric.RuntimeEnvironment.getApplication()
        val s = TendStore(ctx)
        // The night rest, starting this hour (it lasts until 7:00).
        val h = java.time.LocalTime.now().hour
        if (h in 3..7) return // the rest would start as (or after) it ends at 7:00: nothing to check at this hour
        s.eveningFrom = h; s.eveningMode = EveningMode.LOCK
        val day = 24 * 3_600_000L
        s.onboardedAt = System.currentTimeMillis()
        assertEquals(1, s.dayOfUse); assertTrue(s.gentleDays); assertNull(s.activeLock("x"))
        s.onboardedAt = System.currentTimeMillis() - day
        assertEquals(2, s.dayOfUse); assertTrue(s.gentleDays); assertNull(s.activeLock("x"))
        s.onboardedAt = System.currentTimeMillis() - 2 * day
        assertEquals(3, s.dayOfUse); assertFalse(s.gentleDays); assertNotNull(s.activeLock("x"))
        // Installs from before this was kept: never gentle.
        s.onboardedAt = 0
        assertEquals(0, s.dayOfUse); assertFalse(s.gentleDays)
    }
}
