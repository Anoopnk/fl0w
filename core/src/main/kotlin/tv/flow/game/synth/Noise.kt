package tv.flow.game.synth

/** A small seeded generator: the synth's only source of randomness, so it never reads the clock. */
internal class Noise(seed: Int) {
    private var state: Int = seed

    /** Next uniform value in −1..1. */
    fun next(): Float {
        // xorshift32; a zero state would lock, so it is never allowed.
        var x = state
        x = x xor (x shl 13)
        x = x xor (x ushr 17)
        x = x xor (x shl 5)
        state = x
        return (x ushr 8) * (1f / 8388608f) - 1f
    }

    /** Next uniform value in 0..1. */
    fun unit(): Float = 0.5f * (next() + 1f)

    /** Next uniform value in `min`..`max`. */
    fun range(min: Float, max: Float): Float = min + (max - min) * unit()

    /** Next integer in 0 until `maxExclusive`. */
    fun int(maxExclusive: Int): Int = (unit() * maxExclusive).toInt()

    /** True with probability `p`. */
    fun chance(p: Float): Boolean = unit() < p

    /** Draws a value from an approximation of a bell curve (sum of three uniforms), range about −1..1. */
    fun gaussian(): Float = (next() + next() + next()) * 0.33333334f
}
