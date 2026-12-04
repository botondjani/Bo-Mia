package app.tend.flows

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import app.tend.core.*
import app.tend.data.TendStore
import app.tend.health.TaskSync
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowUsageStatsManager

/** A session from start to end, with the phone's own usage events: what grows, and what wilts. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class WiltFlowTest {
    private val ctx = org.robolectric.RuntimeEnvironment.getApplication()
    private val s = TendStore(ctx)
    private val usm = shadowOf(ctx.getSystemService(UsageStatsManager::class.java))

    private fun event(at: Long, type: Int, pkg: String) =
        usm.addEvent(ShadowUsageStatsManager.EventBuilder.buildEvent().setTimeStamp(at).setEventType(type).setPackage(pkg).setClass("$pkg.Main").build())

    /** A 25-minute session that started [ago] ms ago, with Instagram open for [insta] ms in the middle. */
    private fun session(insta: Long): Plant {
        val now = System.currentTimeMillis()
        val start = now - 26 * 60_000L
        s.focusTimerMinutes = 25
        s.focusSpecies = Species.DAISY
        s.focusStartedAt = start
        val at = start + 5 * 60_000L
        @Suppress("DEPRECATION")
        event(at, UsageEvents.Event.MOVE_TO_FOREGROUND, "com.instagram.android")
        @Suppress("DEPRECATION")
        event(at + insta, UsageEvents.Event.MOVE_TO_BACKGROUND, "com.instagram.android")
        assertNotNull(TaskSync.checkTimer(ctx))
        assertEquals(0L, s.focusStartedAt)
        return s.garden().last()
    }

    @Test fun aGlanceIsForgiven() {
        val coins = s.coins
        val p = session(insta = 5_000)
        assertTrue(p.grown)
        assertEquals(coins + Bloom.of(25).coins, s.coins)
    }

    @Test fun scrollingWilts() {
        val coins = s.coins
        val p = session(insta = 30_000)
        assertFalse(p.grown)
        assertEquals(coins, s.coins)
        assertEquals(Tasks.TIMER_ID, s.timerBroken)
    }

    @Test fun stillRunningIsLeftAlone() {
        s.focusTimerMinutes = 25
        s.focusStartedAt = System.currentTimeMillis() - 60_000L
        assertNull(TaskSync.checkTimer(ctx))
        assertTrue(s.focusStartedAt > 0)
    }
}
