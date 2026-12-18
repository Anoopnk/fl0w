package tv.flow.game.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import tv.flow.game.sim.CreatureKind
import tv.flow.game.sim.FoodType
import tv.flow.game.sim.GameEvent
import tv.flow.game.sim.GameState
import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicInteger

class AudioQueueTest {
    private val grow = GameEvent.Grow(1f, 2f)
    private val eat = GameEvent.Eat(3f, 4f, FoodType.BASIC, 2)
    private val hatch = GameEvent.Hatch(5f, 6f, CreatureKind.SNAKE)
    private val angry = GameEvent.Angry(7f, 8f)

    private fun AudioQueue.drain(): List<Any> {
        val out = ArrayList<Any>()
        while (take()) {
            out.add(
                when (kind) {
                    AudioQueue.EFFECT -> event!!
                    AudioQueue.SCENE -> Triple(depth, maxDepth, state)
                    else -> kind to flag
                },
            )
        }
        return out
    }

    @Test
    fun commandsComeOutInOrder() {
        val q = AudioQueue(8)
        q.offerScene(3, 15, GameState.PLAY)
        q.offerEffect(grow)
        q.offerFlag(AudioQueue.MUTED, true)
        q.offerEffect(eat)
        assertEquals(4, q.queued)
        assertEquals(
            listOf(Triple(3, 15, GameState.PLAY), grow, AudioQueue.MUTED to true, eat),
            q.drain(),
        )
        assertEquals(0, q.queued)
        assertFalse(q.take())
    }

    @Test
    fun everyStateSurvivesTheQueue() {
        val q = AudioQueue(16)
        for (state in GameState.entries) q.offerScene(state.ordinal, 15 + state.ordinal, state)
        for (state in GameState.entries) {
            assertTrue(q.take())
            assertEquals(state.ordinal, q.depth)
            assertEquals(15 + state.ordinal, q.maxDepth)
            assertEquals(state, q.state)
        }
        assertFalse(q.take())
    }

    @Test
    fun takenEventIsLetGo() {
        val q = AudioQueue(4)
        q.offerEffect(grow)
        q.offerScene(0, 15, GameState.PLAY)
        assertTrue(q.take())
        assertEquals(grow, q.event)
        assertTrue(q.take())
        assertNull(q.event)
    }

    @Test
    fun aFullQueueDropsItsOldestEffect() {
        val q = AudioQueue(4)
        q.offerScene(0, 15, GameState.PLAY)
        q.offerEffect(grow)
        q.offerEffect(eat)
        q.offerFlag(AudioQueue.PAUSED, false)
        q.offerEffect(hatch)
        assertEquals(4, q.queued)
        assertEquals(
            listOf(Triple(0, 15, GameState.PLAY), eat, AudioQueue.PAUSED to false, hatch),
            q.drain(),
        )
    }

    @Test
    fun effectsPushOutOlderEffects() {
        val q = AudioQueue(3)
        q.offerEffect(grow)
        q.offerEffect(eat)
        q.offerEffect(hatch)
        q.offerEffect(angry)
        assertEquals(listOf(eat, hatch, angry), q.drain())
    }

    @Test
    fun aQueueFullOfOtherCommandsLosesItsOldest() {
        val q = AudioQueue(2)
        q.offerScene(1, 15, GameState.PLAY)
        q.offerFlag(AudioQueue.MUTED, true)
        q.offerScene(2, 15, GameState.LEVEL_CHANGE)
        assertEquals(listOf(AudioQueue.MUTED to true, Triple(2, 15, GameState.LEVEL_CHANGE)), q.drain())
    }

    @Test
    fun clearForgetsEverythingAndZeroCapacityMeansOne() {
        val q = AudioQueue(0)
        q.offerEffect(grow)
        q.offerEffect(eat)
        assertEquals(1, q.queued)
        q.clear()
        assertEquals(0, q.queued)
        assertFalse(q.take())
    }

    @Test
    fun manyThreadsNeverLoseTrackOfTheCount() {
        val q = AudioQueue(16)
        val producers = 4
        val each = 500
        val done = CountDownLatch(producers)
        val taken = AtomicInteger()
        for (p in 0 until producers) {
            Thread {
                for (i in 0 until each) q.offerEffect(GameEvent.Grow(p.toFloat(), i.toFloat()))
                done.countDown()
            }.start()
        }
        var sizeOverCapacity = false
        while (done.count > 0 || q.queued > 0) {
            if (q.take()) taken.incrementAndGet()
            if (q.queued > 16) sizeOverCapacity = true
        }
        assertFalse(sizeOverCapacity)
        assertTrue("taken ${taken.get()}", taken.get() in 1..(producers * each))
    }
}
