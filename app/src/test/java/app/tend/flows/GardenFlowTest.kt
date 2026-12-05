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
        // Three are everyone's; the cactus is bought once, then it can be planted.
        assertEquals(setOf(Species.DAISY, Species.LAVENDER, Species.POPPY), s.seeds)
        assertFalse(s.buySeed(Species.CACTUS)) // 110 coins, it's 180
        s.addCoins(100, "test")
        assertTrue(s.buySeed(Species.CACTUS))
        assertEquals(start + 190 - Species.CACTUS.price, s.coins)
        assertFalse(s.buySeed(Species.CACTUS))
        s.focusSpecies = Species.CACTUS
        assertEquals(Species.CACTUS, s.focusSpecies)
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

    @Test fun decorationsRefundedAndOutfits() {
        // Decorations are gone from the garden: once, whatever was bought comes back as coins.
        val before = s.coins
        ctx.getSharedPreferences("tend", android.content.Context.MODE_PRIVATE).edit().putStringSet("decor", setOf(Decor.FENCE.name, Decor.ADVENT_TREE.name)).commit()
        s.refundDecor()
        assertEquals(before + Decor.FENCE.price + Decor.ADVENT_TREE.price, s.coins)
        s.refundDecor()
        assertEquals(before + Decor.FENCE.price + Decor.ADVENT_TREE.price, s.coins)
        val today = java.time.LocalDate.of(2026, 12, 4) // Advent, winter
        // Bo dresses for the time of year by himself: Advent's hat now, the scarf in autumn, the crown in spring.
        assertEquals(Outfit.SANTA_HAT, Outfit.of(today))
        assertEquals(Outfit.SCARF, Outfit.of(java.time.LocalDate.of(2026, 10, 10)))
        assertEquals(Outfit.WITCH_HAT, Outfit.of(java.time.LocalDate.of(2026, 10, 30)))
        assertEquals(Outfit.FLOWER_CROWN, Outfit.of(java.time.LocalDate.of(2026, 4, 2)))
        assertEquals(Outfit.BOBBLE_HAT, Outfit.of(java.time.LocalDate.of(2027, 1, 15)))
    }
}
