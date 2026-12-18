package tv.flow.game.sim

/** One circle of a creature's body. Index 0 of `Organism.segments` is the head. */
class Segment {
    var x: Float = 0f
    var y: Float = 0f
    var r: Float = 1f
    /** Direction, in radians, from this segment towards the one ahead of it. */
    var dir: Float = 0f
    /** Evolution stage, 0 (unevolved) to 5. */
    var stage: Int = 0
    /** Food dots stored here. An unevolved segment holds one, an evolved one up to five. */
    var dots: Int = 0
    var hasCircle: Boolean = false
    /** False once bitten: the circle stays dim until basic food recharges it. */
    var circleLit: Boolean = false
}

internal const val PI_F = 3.14159265f
internal const val TWO_PI = 6.2831855f
internal const val HALF_PI = 1.5707964f

/** Wraps an angle, in radians, to the range [-π, π). */
internal fun wrapAngle(a: Float): Float {
    var v = a
    if (v >= PI_F || v < -PI_F) {
        v = (v + PI_F) % TWO_PI
        if (v < 0f) v += TWO_PI
        v -= PI_F
    }
    return v
}

/** Turns `angle` towards `target` by at most `maxDelta` radians. */
internal fun rotateTowards(angle: Float, target: Float, maxDelta: Float): Float {
    var d = wrapAngle(target - angle)
    if (d > maxDelta) d = maxDelta
    if (d < -maxDelta) d = -maxDelta
    return wrapAngle(angle + d)
}

/** Distance between two points. */
internal fun dist(x0: Float, y0: Float, x1: Float, y1: Float): Float {
    val dx = x1 - x0
    val dy = y1 - y0
    return kotlin.math.sqrt(dx * dx + dy * dy)
}

/** Mixes two ARGB colours; `t` 0 gives `a`, 1 gives `b`. */
internal fun mixColor(a: Int, b: Int, t: Float): Int {
    val inv = 1f - t
    val r = (a shr 16 and 255) * inv + (b shr 16 and 255) * t
    val g = (a shr 8 and 255) * inv + (b shr 8 and 255) * t
    val bl = (a and 255) * inv + (b and 255) * t
    return (0xFF shl 24) or ((r + 0.5f).toInt() shl 16) or ((g + 0.5f).toInt() shl 8) or (bl + 0.5f).toInt()
}

/** Multiplies the brightness of an ARGB colour by `f`; the alpha stays 255. */
internal fun darken(color: Int, f: Float): Int = mixColor(0xFF shl 24, color, f)
