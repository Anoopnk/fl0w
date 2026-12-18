package tv.flow.game.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SaveTest {
    @Test
    fun aFreshGameSavesOneCreatureAndUnseenCredits() {
        val g = Game(1L)
        assertEquals(SaveData(), g.toSave())
        assertEquals(SaveData(1, false), g.toSave())
        assertEquals(listOf(CreatureKind.SNAKE), g.unlocked)
        assertEquals(CreatureKind.SNAKE, g.campaign)
        assertFalse(g.creditsSeen)
    }

    @Test
    fun applyThenSaveRoundTrips() {
        for (save in listOf(SaveData(1, false), SaveData(2, true), SaveData(4, false), SaveData(6, true))) {
            val g = Game(5L)
            g.applySave(save)
            assertEquals(save, g.toSave())
            val again = Game(99L)
            again.applySave(g.toSave())
            assertEquals(save, again.toSave())
            assertEquals(save.unlocked, again.unlocked.size)
            assertEquals(Campaigns.order[save.unlocked - 1], again.campaign)
            assertEquals(save.creditsSeen, again.creditsSeen)
        }
    }

    @Test
    fun theCountIsClampedToOneToSix() {
        val g = Game(1L)
        g.applySave(SaveData(unlocked = 0))
        assertEquals(1, g.toSave().unlocked)
        assertEquals(listOf(CreatureKind.SNAKE), g.unlocked)
        g.applySave(SaveData(unlocked = -7))
        assertEquals(SaveData(1, false), g.toSave())
        g.applySave(SaveData(unlocked = 99))
        assertEquals(6, g.toSave().unlocked)
        assertEquals(Campaigns.order, g.unlocked)
        assertEquals(CreatureKind.CREDIT_SNAKE, g.campaign)
        assertTrue(g.unlocked.size <= 6)
    }

    @Test
    fun theLastUnlockedCreatureIsThePoolsCurrentOne() {
        val g = Game(1L)
        for (n in 1..6) {
            g.applySave(SaveData(unlocked = n))
            assertEquals(Campaigns.order.take(n), g.unlocked)
            assertEquals(Campaigns.order[n - 1], g.campaign)
        }
        g.applySave(SaveData(unlocked = 3))
        g.toPool()
        assertEquals(CreatureKind.MANTA, g.player.kind)
        assertEquals(3, g.playerPlane.eggs.size)
    }

    @Test
    fun whatTheGameUnlocksIsWhatItSaves() {
        val g = Game(1L)
        g.toPool()
        g.toPlay()
        for (n in 1..5) {
            assertEquals(n, g.toSave().unlocked)
            if (g.state == GameState.POOL) g.toPlay()
            assertEquals(GameState.PLAY, g.state)
            g.changeLevel(15)
            g.step(80)
            g.offer(FoodType.BALL)
            g.update(DT, InputState())
            g.step(250)
            assertEquals(GameState.POOL, g.state)
        }
        assertEquals(SaveData(6, false), g.toSave())
        g.toPlay()
        g.changeLevel(6)
        g.step(80)
        g.offer(FoodType.BALL)
        g.update(DT, InputState())
        g.step(250)
        assertEquals(SaveData(6, true), g.toSave())
        assertTrue(g.creditsSeen)
        assertEquals(Campaigns.order, g.unlocked)
    }
}
