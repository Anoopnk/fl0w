package tv.flow.game.sim

/** Seeded generator (SplitMix64). Every random draw of the simulation goes through one of these. */
class Rng(seed: Long) {
    private var state: Long = seed

    /** Uniform over the whole 64-bit range. */
    fun nextLong(): Long {
        state += GOLDEN
        var z = state
        z = (z xor (z ushr 30)) * MIX1
        z = (z xor (z ushr 27)) * MIX2
        return z xor (z ushr 31)
    }

    /** Uniform in [0, 1): 24 bits, so the result is never 1. */
    fun nextFloat(): Float = (nextLong() ushr 40).toFloat() * (1f / 16777216f)

    /** Uniform in [min, max). */
    fun range(min: Float, max: Float): Float = min + nextFloat() * (max - min)

    /** Uniform integer in [0, maxExclusive). */
    fun int(maxExclusive: Int): Int {
        if (maxExclusive <= 1) return 0
        return (nextLong() ushr 33).toInt() % maxExclusive
    }

    /** True with probability `p`. */
    fun chance(p: Float): Boolean = nextFloat() < p

    private companion object {
        const val GOLDEN = -7046029254386353131L
        const val MIX1 = -4658895280553007687L
        const val MIX2 = -7723592293110705685L
    }
}
