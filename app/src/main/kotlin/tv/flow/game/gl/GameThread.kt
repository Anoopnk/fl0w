package tv.flow.game.gl

import tv.flow.game.sim.Game
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * Runs something with a game on the thread that owns it and hands the result to the caller,
 * who waits for it. For the instrumentation tests: they must not touch a game that another
 * thread is stepping.
 */
internal class GameThread(private val post: (Runnable) -> Unit) {
    /** Runs `block` with `game` on the thread that owns it; throws what `block` threw. */
    fun <T> call(game: Game, block: (Game) -> T): T {
        val done = CountDownLatch(1)
        var result: T? = null
        var failure: Throwable? = null
        post {
            try {
                result = block(game)
            } catch (t: Throwable) {
                failure = t
            }
            done.countDown()
        }
        if (!done.await(WAIT_SECONDS, TimeUnit.SECONDS)) {
            throw IllegalStateException("the thread of the game did not answer within $WAIT_SECONDS seconds")
        }
        failure?.let { throw it }
        @Suppress("UNCHECKED_CAST")
        val answer = result as T
        return answer
    }

    private companion object {
        /** Generous: on a software renderer the thread of the game is busy with a frame for a long time. */
        const val WAIT_SECONDS = 30L
    }
}
