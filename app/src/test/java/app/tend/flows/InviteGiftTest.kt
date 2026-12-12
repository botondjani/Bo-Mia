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
class InviteGiftTest {
    @Test fun newFriendGivesOneSplendidHeartLostIfWilted() {
        val s = TendStore(org.robolectric.RuntimeEnvironment.getApplication())
        s.focusSpecies = Species.DAISY
        // The first time: friends already there count as given.
        s.giftFor(setOf("a"))
        assertEquals(0, s.giftPending); assertEquals(Species.DAISY, s.focusSpecies)
        // A new friend: a bleeding heart among the seeds, picked for the next plant, splendid even at 15 minutes.
        s.giftFor(setOf("a", "b"))
        assertEquals(1, s.giftPending); assertEquals(Species.BLEEDING_HEART, s.focusSpecies)
        assertTrue(Species.BLEEDING_HEART in s.seeds)
        // Another seed can be picked first: the gift waits.
        s.focusSpecies = Species.DAISY; s.plant(Plant(System.currentTimeMillis(), 15, s.focusSpecies, grown = true))
        assertEquals(1, s.giftPending); assertTrue(Species.BLEEDING_HEART in s.seeds)
        s.focusSpecies = Species.BLEEDING_HEART
        assertEquals(Bloom.SPLENDID.size, Plant(0, 15, Species.BLEEDING_HEART, true).size)
        assertEquals(Bloom.of(15).coins, Garden.coinsFor(Plant(0, 15, Species.BLEEDING_HEART, true)))
        // The same friend again gives nothing more.
        s.giftFor(setOf("a", "b"))
        assertEquals(1, s.giftPending)
        // It wilts: gone, and the picked seed is back.
        s.plant(Plant(System.currentTimeMillis(), 15, s.focusSpecies, grown = false))
        assertEquals(0, s.giftPending); assertEquals(Species.DAISY, s.focusSpecies)
        assertFalse(Species.BLEEDING_HEART in s.seeds)
    }
}
