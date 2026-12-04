package app.tend.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class GardenTest {
    @Test fun `plants grow bigger with longer sessions`() {
        assertEquals(listOf(1, 2, 3, 4), listOf(15, 25, 45, 90).map { Plant(0, it, Species.DAISY, true).size })
    }

    @Test fun `a grown plant gives a coin a minute, a wilted one nothing`() {
        assertEquals(25, Garden.coinsFor(Plant(0, 25, Species.TULIP, true)))
        assertEquals(0, Garden.coinsFor(Plant(0, 25, Species.TULIP, false)))
        val s = Garden.summary(listOf(Plant(0, 25, Species.DAISY, true), Plant(0, 45, Species.POPPY, true), Plant(0, 30, Species.DAISY, false)))
        assertEquals(Garden.Summary(2, 1, 70), s)
    }

    @Test fun `a plant is saved and read back`() {
        val p = Plant(1_700_000_000_000, 45, Species.HELLEBORE, false)
        assertEquals(p, Plant.parse(p.line()))
        assertNull(Plant.parse("nonsense"))
        assertNull(Plant.parse("1,25,NOPE,true"))
    }

    @Test fun `seeds are sold in their season and special time`() {
        val advent = LocalDate.of(2026, 12, 4)
        val spring = LocalDate.of(2026, 4, 10)
        assertEquals(Season.WINTER, Season.of(advent))
        assertEquals(SpecialTime.ADVENT, SpecialTime.on(advent))
        assertNull(SpecialTime.on(spring))
        assertTrue(Species.HELLEBORE.forSale(advent) && !Species.HELLEBORE.forSale(spring))
        assertTrue(Species.SNOWDROP.forSale(advent) && !Species.SNOWDROP.forSale(spring))
        assertTrue(Species.TULIP.forSale(spring) && !Species.TULIP.forSale(advent))
        assertTrue(Species.LAVENDER.forSale(advent) && Species.LAVENDER.forSale(spring))
        assertFalse(Species.PUMPKIN.forSale(advent))
        assertEquals(22, SpecialTime.ADVENT.daysLeft(LocalDate.of(2026, 12, 5)))
    }
}
