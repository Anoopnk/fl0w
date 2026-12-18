package tv.flow.game.audio

import tv.flow.game.sim.GameEvent
import tv.flow.game.sim.GameState

/**
 * Commands handed to the synth thread from any other thread. The storage is fixed when the queue
 * is made: offering a command allocates nothing, never waits for long, and when the queue is full
 * the oldest queued effect is dropped to make room (the oldest command if there is no effect).
 */
internal class AudioQueue(capacity: Int) {
    private val n: Int = capacity.coerceAtLeast(1)
    private val kinds = IntArray(n)
    private val first = IntArray(n)
    private val second = IntArray(n)
    private val ordinals = IntArray(n)
    private val flags = BooleanArray(n)
    private val events = arrayOfNulls<GameEvent>(n)
    private val lock = Any()

    /** Command count; slot 0 is always the oldest. */
    private var count: Int = 0

    // The last command taken by [take].
    var kind: Int = NONE
        private set
    /** Depth of a scene. */
    var depth: Int = 0
        private set
    /** Number of levels of a scene. */
    var maxDepth: Int = 0
        private set
    var state: GameState = GameState.entries.first()
        private set
    var flag: Boolean = false
        private set
    var event: GameEvent? = null
        private set

    val queued: Int
        get() = synchronized(lock) { count }

    /** Queues an effect. When the queue is full, the oldest queued effect makes room for it. */
    fun offerEffect(effect: GameEvent) {
        synchronized(lock) {
            if (count == n) evict()
            append(EFFECT, 0, 0, -1, false, effect)
        }
    }

    /** Queues a scene change; if the queue is full, the oldest queued effect (or command) makes room. */
    fun offerScene(newDepth: Int, newMaxDepth: Int, newState: GameState) {
        synchronized(lock) {
            if (count == n) evict()
            append(SCENE, newDepth, newMaxDepth, newState.ordinal, false, null)
        }
    }

    /** Queues [MUTED] or [PAUSED]. */
    fun offerFlag(command: Int, value: Boolean) {
        synchronized(lock) {
            if (count == n) evict()
            append(command, 0, 0, -1, value, null)
        }
    }

    private fun append(command: Int, a: Int, b: Int, stateOrdinal: Int, value: Boolean, effect: GameEvent?) {
        kinds[count] = command
        first[count] = a
        second[count] = b
        ordinals[count] = stateOrdinal
        flags[count] = value
        events[count] = effect
        count++
    }

    /** Makes room: drops the oldest effect, or the oldest command when no effect is queued. */
    private fun evict() {
        var victim = 0
        for (i in 0 until count) {
            if (kinds[i] == EFFECT) {
                victim = i
                break
            }
        }
        remove(victim)
    }

    private fun remove(slot: Int) {
        // Commands behind the slot move one slot forward; the last slot is given up.
        val behind = count - 1 - slot
        if (behind > 0) {
            System.arraycopy(kinds, slot + 1, kinds, slot, behind)
            System.arraycopy(first, slot + 1, first, slot, behind)
            System.arraycopy(second, slot + 1, second, slot, behind)
            System.arraycopy(ordinals, slot + 1, ordinals, slot, behind)
            System.arraycopy(flags, slot + 1, flags, slot, behind)
            System.arraycopy(events, slot + 1, events, slot, behind)
        }
        count--
        events[count] = null
    }

    /** Takes the oldest command into the fields above; false when nothing is queued. */
    fun take(): Boolean = synchronized(lock) {
        if (count == 0) return@synchronized false
        kind = kinds[0]
        depth = first[0]
        maxDepth = second[0]
        val ordinal = ordinals[0]
        state = if (ordinal in GameState.entries.indices) GameState.entries[ordinal] else GameState.entries.first()
        flag = flags[0]
        event = events[0]
        remove(0)
        true
    }

    /** Forgets every command. */
    fun clear() {
        synchronized(lock) {
            events.fill(null)
            count = 0
        }
    }

    companion object {
        const val NONE = 0
        const val EFFECT = 1
        const val SCENE = 2
        const val MUTED = 3
        const val PAUSED = 4
    }
}
