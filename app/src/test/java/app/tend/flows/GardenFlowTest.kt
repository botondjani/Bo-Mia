package app.tend.flows

import app.tend.core.*
import app.tend.data.TendStore
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Planting, growing and buying seeds, through the store. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class GardenFlowTest {
    private val ctx = org.robolectric.RuntimeEnvironment.getApplication()
    private val s = TendStore(ctx)

    @Test fun growingGivesCoinsAndBuysSeeds() {
        val start = s.coins
        s.plant(Plant(System.currentTimeMillis(), 60, Species.DAISY, grown = true))
        assertEquals(start + 60, s.coins)
        s.plant(Plant(System.currentTimeMillis(), 30, Species.DAISY, grown = false))
        assertEquals(start + 60, s.coins)
        assertEquals(2, s.garden().size)
        // The daisy is everyone's; lavender is bought once, then it can be planted.
        assertEquals(setOf(Species.DAISY), s.seeds)
        assertTrue(s.buySeed(Species.LAVENDER))
        assertEquals(start + 60 - Species.LAVENDER.price, s.coins)
        assertFalse(s.buySeed(Species.LAVENDER))
        s.focusSpecies = Species.LAVENDER
        assertEquals(Species.LAVENDER, s.focusSpecies)
        // Not bought: the daisy grows instead.
        s.focusSpecies = Species.STRAWBERRY
        assertEquals(Species.DAISY, s.focusSpecies)
    }

    @Test fun givingUpWilts() {
        app.tend.health.TaskSync.startTimer(ctx, Tasks.timer(25))
        assertTrue(s.focusStartedAt > 0)
        app.tend.health.TaskSync.giveUp(ctx)
        assertEquals(0L, s.focusStartedAt)
        val p = s.garden().last()
        assertFalse(p.grown)
        assertEquals(25, p.minutes)
    }
}
