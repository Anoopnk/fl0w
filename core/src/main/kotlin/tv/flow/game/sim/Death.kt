package tv.flow.game.sim

import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** Removes the creatures that have no lit circle left; each breaks into food. */
internal fun Game.sweepDead(plane: Plane, onPlayerPlane: Boolean) {
    val list = plane.creatureList
    var i = 0
    while (i < list.size) {
        val c = list[i]
        val dead = c.circles() > 0 && c.litCircles() == 0
        if (!c.alive || dead) {
            if (c.alive) kill(c, plane, onPlayerPlane)
            list.removeAt(i)
        } else {
            i++
        }
    }
}

/** A creature whose circles are all dim dies: every segment turns into food. */
internal fun Game.kill(c: Organism, plane: Plane, onPlayerPlane: Boolean) {
    c.alive = false
    val cx = c.head.x
    val cy = c.head.y
    val body = c.segments.size - 1
    val big = body >= Tuning.FLOWER_BODY_SEGMENTS
    val list = plane.foodList
    for (i in c.segments.indices) {
        val s = c.segments[i]
        var dx = s.x - cx
        var dy = s.y - cy
        val d = sqrt(dx * dx + dy * dy)
        if (d < 1f) {
            val a = rng.range(0f, TWO_PI)
            dx = cos(a)
            dy = sin(a)
        } else {
            dx /= d
            dy /= d
        }
        val f = makeFood(FoodType.BASIC, s.x, s.y, max(1, min(5, s.dots)))
        f.heading = rng.range(0f, TWO_PI)
        val v = Tuning.FOOD_THROW * rng.range(0.6f, 1.4f)
        f.vx = dx * v
        f.vy = dy * v
        list.add(f)
    }
    val head = makeFood(FoodType.EVOLUTION, cx + cos(c.angle) * Tuning.R_EVOLUTION * 2f, cy + sin(c.angle) * Tuning.R_EVOLUTION * 2f, 0)
    list.add(head)
    if (big) list.add(makeFood(FoodType.FLOWER, cx, cy, 0))
    if (onPlayerPlane) raise(GameEvent.CreatureDeath(cx, cy, big))
}
