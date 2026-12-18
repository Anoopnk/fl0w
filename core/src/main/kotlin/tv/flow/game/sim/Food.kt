package tv.flow.game.sim

import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

class Food {
    var x: Float = 0f
    var y: Float = 0f
    var r: Float = 1f
    var type: FoodType = FoodType.BASIC
    /** Nutrition of basic food, 1..5; 0 for other food. */
    var dots: Int = 0
    /** Index of the credit line this circle belongs to, or −1. */
    var line: Int = -1

    /** Drifting direction in radians, its random turn in radians per second, and the throw it still carries. */
    internal var heading: Float = 0f
    internal var turn: Float = 0f
    internal var turnTimer: Float = 0f
    internal var vx: Float = 0f
    internal var vy: Float = 0f
}

/** Radius of a piece of food of that type. */
internal fun foodRadius(type: FoodType, dots: Int): Float = when (type) {
    FoodType.BASIC -> Tuning.R_BASIC + Tuning.R_PER_DOT * dots
    FoodType.EVOLUTION -> Tuning.R_EVOLUTION
    FoodType.FLOWER -> Tuning.R_FLOWER
    FoodType.RED, FoodType.BLUE -> Tuning.R_TRAVEL
    FoodType.BALL -> Tuning.R_BALL
    FoodType.CREDIT -> Tuning.R_CREDIT
}

internal fun makeFood(type: FoodType, x: Float, y: Float, dots: Int): Food {
    val f = Food()
    f.type = type
    f.x = x
    f.y = y
    f.dots = dots
    f.r = foodRadius(type, dots)
    return f
}

/** A random number of dots, 1 to 5, with the odds 30, 25, 20, 15, 10 %. */
internal fun Rng.drawDots(): Int {
    val u = nextFloat()
    return when {
        u < 0.30f -> 1
        u < 0.55f -> 2
        u < 0.75f -> 3
        u < 0.90f -> 4
        else -> 5
    }
}

/** False for food a computer creature never touches. */
internal fun Organism.mayEat(type: FoodType): Boolean =
    isPlayer || type == FoodType.BASIC || type == FoodType.EVOLUTION || type == FoodType.FLOWER

/** True of food that is only placed by hand: the ball and the credit circles never drift. */
internal fun Food.isFixed(): Boolean = type == FoodType.BALL || type == FoodType.CREDIT

/** Drifts every food of the plane; on a plane of fleeing food, basic food swims from nearby creatures. */
internal fun Game.stepFood(plane: Plane, withPlayer: Boolean, dt: Float) {
    val list = plane.foodList
    val flee = plane.fleeingFood
    val damp = exp(-Tuning.FOOD_DAMP * dt)
    for (i in list.indices) {
        val f = list[i]
        if (f.isFixed()) continue
        f.turnTimer -= dt
        if (f.turnTimer <= 0f) {
            f.turn = rng.range(-Tuning.FOOD_DRIFT_TURN, Tuning.FOOD_DRIFT_TURN)
            f.turnTimer = rng.range(1f, 3f)
        }
        f.heading = wrapAngle(f.heading + f.turn * dt)
        var drift = f.r
        var hx = cos(f.heading)
        var hy = sin(f.heading)
        if (flee && f.type == FoodType.BASIC && nearestCreature(plane, withPlayer, f.x, f.y, Tuning.FOOD_FLEE_RANGE, near)) {
            val dx = f.x - near.x
            val dy = f.y - near.y
            if (near.dist > 0.001f) {
                hx = dx / near.dist
                hy = dy / near.dist
                drift = f.r * Tuning.FOOD_FLEE_SPEED
            }
        }
        f.vx *= damp
        f.vy *= damp
        f.x += (hx * drift + f.vx) * dt
        f.y += (hy * drift + f.vy) * dt
    }
}

/** The nearest creature's head within `range` of a point, in `near`; false when there is none. */
internal fun Game.nearestCreature(plane: Plane, withPlayer: Boolean, x: Float, y: Float, range: Float, near: Near): Boolean {
    near.dist = Float.MAX_VALUE
    val list = plane.creatures
    for (i in list.indices) {
        val c = list[i]
        if (c.alive) near.consider(c.head.x, c.head.y, x, y, range)
    }
    if (withPlayer) near.consider(player.head.x, player.head.y, x, y, range)
    return near.dist < Float.MAX_VALUE
}

/** Scratch point of the nearest creature. */
internal class Near {
    var x = 0f
    var y = 0f
    var dist = Float.MAX_VALUE

    fun consider(cx: Float, cy: Float, px: Float, py: Float, range: Float) {
        val d = dist(cx, cy, px, py)
        if (d <= range && d < dist) {
            dist = d
            x = cx
            y = cy
        }
    }
}

/** Red and blue travel food: it dives or rises, and is placed again when it drifts too far. */
internal fun Food.isTravel(): Boolean = type == FoodType.RED || type == FoodType.BLUE
