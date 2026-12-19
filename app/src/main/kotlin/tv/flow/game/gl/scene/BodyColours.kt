package tv.flow.game.gl.scene

import tv.flow.game.sim.Organism
import tv.flow.game.sim.Status
import kotlin.math.max
import kotlin.math.min

/** White, and the colour each kind warms to with evolution: r, g, b from 0 to 1. By `CreatureKind` ordinal. */
private val WHITE = floatArrayOf(0.957f, 0.984f, 1.0f)
private val KIND_TINT = arrayOf(
    floatArrayOf(0.624f, 0.847f, 1.0f),
    floatArrayOf(1.0f, 0.690f, 0.784f),
    floatArrayOf(0.624f, 1.0f, 0.878f),
    floatArrayOf(0.949f, 1.0f, 0.541f),
    floatArrayOf(1.0f, 0.541f, 0.627f),
    WHITE,
    WHITE,
    WHITE,
)

/** The tint of each status, by ordinal; normal stays white. */
private val STATUS_TINT = arrayOf(
    WHITE,
    floatArrayOf(0.0f, 0.749f, 1.0f),
    floatArrayOf(1.0f, 0.298f, 0.267f),
    floatArrayOf(1.0f, 0.886f, 0.290f),
)

/** Seconds a status tint takes to come or go. */
private const val EASE = 0.4f

/**
 * The body colour of every organism, by id slot: white that warms towards its kind's colour
 * with evolution, tinted by its status, eased over 0.4 s.
 */
internal class BodyColours {
    private val ids = IntArray(256) { -1 }
    private val value = FloatArray(256)
    private val statusOf = IntArray(256)

    /** Writes the organism's r, g, b into `out` at `at`; `dt` is the time the easing advances by. */
    fun colour(o: Organism, dt: Float, out: FloatArray, at: Int) {
        var stageSum = 0
        val segments = o.segments
        for (i in segments.indices) stageSum += segments[i].stage
        val warm = min(1f, stageSum / 40f)
        val kind = KIND_TINT[min(o.kind.ordinal, KIND_TINT.size - 1)]
        val slot = o.id and 255
        if (ids[slot] != o.id) {
            ids[slot] = o.id
            value[slot] = 0f
        }
        if (o.status != Status.NORMAL) statusOf[slot] = o.status.ordinal
        val target = if (o.status == Status.NORMAL) 0f else 1f
        var v = value[slot]
        v = max(0f, min(1f, v + max(-dt / EASE, min(dt / EASE, target - v))))
        value[slot] = v
        val status = STATUS_TINT[statusOf[slot]]
        for (c in 0 until 3) {
            val base = WHITE[c] + (kind[c] - WHITE[c]) * warm
            out[at + c] = base + (status[c] - base) * v
        }
    }
}
