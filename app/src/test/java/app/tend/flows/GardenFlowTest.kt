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
        s.plant(Plant(System.currentTimeMillis(), 90, Species.DAISY, grown = true))
        assertEquals(start + 90, s.coins) // 90 minutes: a bush
        s.plant(Plant(System.currentTimeMillis(), 30, Species.DAISY, grown = false))
        assertEquals(start + 90, s.coins)
        assertEquals(2, s.garden().size)
        // The daisy is everyone's; lavender is bought once, then it can be planted.
        assertEquals(setOf(Species.DAISY), s.seeds)
        assertTrue(s.buySeed(Species.LAVENDER))
        assertEquals(start + 90 - Species.LAVENDER.price, s.coins)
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

    @Test fun decorationsAndOutfits() {
        s.addCoins(1000, "test")
        val today = java.time.LocalDate.of(2026, 12, 4) // Advent, winter
        assertTrue(s.buyDecor(Decor.FENCE, today))
        assertTrue(s.buyDecor(Decor.ADVENT_TREE, today))
        assertFalse(s.buyDecor(Decor.JACK_O_LANTERN, today)) // only at Halloween
        assertEquals(setOf(Decor.FENCE, Decor.ADVENT_TREE), s.decor)
        // Bought outfits go on; one per place: the Santa hat takes the straw hat's place.
        assertTrue(s.buyOutfit(Outfit.STRAW_HAT, today))
        assertTrue(s.buyOutfit(Outfit.SANTA_HAT, today))
        assertEquals(setOf(Outfit.SANTA_HAT), s.worn)
        assertTrue(s.buyOutfit(Outfit.BOW_TIE, today))
        assertEquals(setOf(Outfit.SANTA_HAT, Outfit.BOW_TIE), s.worn)
        s.toggleWear(Outfit.SANTA_HAT)
        assertEquals(setOf(Accessory.BOWTIE), s.wornAccessories)
        assertFalse(s.buyOutfit(Outfit.SCARF, today)) // autumn's
    }
}
