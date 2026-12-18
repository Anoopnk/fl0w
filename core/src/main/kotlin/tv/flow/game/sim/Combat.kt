package tv.flow.game.sim

import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** The nearest thing a creature can bite, as [findTarget] leaves it. */
internal class Target {
    var organism: Organism? = null
    var segment: Segment? = null
    var food: Food? = null
    var x = 0f
    var y = 0f
    /** Distance from the biter's head. */
    var dist = Float.MAX_VALUE
    /** False when nothing was in reach: `dist` alone cannot say so, since its square root is finite. */
    var found = false
}

/**
 * Finds the nearest food the creature may eat and the nearest lit circle of another creature,
 * all within its reach. With `frontOnly`, only what lies within 90° of its heading counts, and
 * a bite target close to the mouth is remembered to open the mouth.
 */
internal fun Game.findTarget(o: Organism, plane: Plane, withPlayer: Boolean, frontOnly: Boolean, out: Target) {
    out.dist = Float.MAX_VALUE
    out.found = false
    out.organism = null
    out.segment = null
    out.food = null
    if (o.harmless || Bestiary.neverBites(o.kind)) return
    val hx = o.head.x
    val hy = o.head.y
    val reach = Tuning.REACH * o.headRadius
    val reach2 = reach * reach
    val cx = cos(o.angle)
    val cy = sin(o.angle)
    val near2 = 4f * o.mouthRadius * o.mouthRadius
    val foods = plane.food
    for (i in foods.indices) {
        val f = foods[i]
        if (!o.mayEat(f.type)) continue
        val dx = f.x - hx
        val dy = f.y - hy
        val d2 = dx * dx + dy * dy
        if (d2 > reach2) continue
        if (frontOnly && dx * cx + dy * cy < 0f) continue
        if (frontOnly && d2 <= near2) o.mouthNear = true
        if (d2 < out.dist) {
            out.dist = d2
            out.found = true
            out.x = f.x
            out.y = f.y
            out.food = f
            out.organism = null
            out.segment = null
        }
    }
    val list = plane.creatures
    for (i in list.indices) scanCircles(o, list[i], reach2, cx, cy, frontOnly, near2, out)
    if (withPlayer) scanCircles(o, player, reach2, cx, cy, frontOnly, near2, out)
    out.dist = sqrt(out.dist)
}

/** The nearest lit circle a creature could bite, anywhere around it; false when there is none. */
internal fun Game.nearestCircle(o: Organism, plane: Plane, withPlayer: Boolean, out: Target): Boolean {
    out.dist = Float.MAX_VALUE
    out.found = false
    out.organism = null
    out.segment = null
    out.food = null
    val reach2 = Tuning.REACH * o.headRadius * (Tuning.REACH * o.headRadius)
    val list = plane.creatures
    for (i in list.indices) scanCircles(o, list[i], reach2, 1f, 0f, false, 0f, out)
    if (withPlayer) scanCircles(o, player, reach2, 1f, 0f, false, 0f, out)
    out.dist = sqrt(out.dist)
    return out.found
}

internal fun scanCircles(
    o: Organism, c: Organism, reach2: Float, cx: Float, cy: Float,
    frontOnly: Boolean, near2: Float, out: Target,
) {
    if (c === o || !c.alive || c.puff > 0.5f || c.invulnerable > 0f || c.kind == CreatureKind.CREDIT_SNAKE) return
    val hx = o.head.x
    val hy = o.head.y
    val segs = c.segments
    for (i in segs.indices) {
        val s = segs[i]
        if (!s.hasCircle || !s.circleLit) continue
        val dx = s.x - hx
        val dy = s.y - hy
        val d2 = dx * dx + dy * dy
        if (d2 > reach2) continue
        if (frontOnly && dx * cx + dy * cy < 0f) continue
        if (frontOnly && d2 <= near2) o.mouthNear = true
        if (d2 < out.dist) {
            out.dist = d2
            out.found = true
            out.x = s.x
            out.y = s.y
            out.organism = c
            out.segment = s
            out.food = null
        }
    }
}

/** Every creature of the plane that can bite bites the nearest thing in its mouth; then the player. */
internal fun Game.resolveBites(plane: Plane, withPlayer: Boolean, playerBites: Boolean) {
    val list = plane.creatures
    for (i in list.indices) {
        val c = list[i]
        if (!c.alive || c.litCircles() == 0 || c.digesting() || c.harmless || Bestiary.neverBites(c.kind)) continue
        biteIfClose(c, plane, withPlayer)
    }
    if (withPlayer && playerBites && player.alive && !player.digesting()) biteIfClose(player, plane, false)
}

private fun Game.biteIfClose(o: Organism, plane: Plane, withPlayer: Boolean) {
    findTarget(o, plane, withPlayer, true, target)
    if (!target.found || target.dist > o.mouthRadius) return
    val f = target.food
    if (f != null) {
        eatFood(o, f, plane)
    } else {
        val victim = target.organism ?: return
        val seg = target.segment ?: return
        biteCircle(o, victim, seg, plane)
    }
}

internal fun removeFood(plane: Plane, f: Food) {
    val list = plane.foodList
    for (i in list.indices) {
        if (list[i] === f) {
            list.removeAt(i)
            return
        }
    }
}

/** Swallows a piece of food. Travel food, the ball and credit circles act on the player only. */
internal fun Game.eatFood(o: Organism, f: Food, plane: Plane) {
    removeFood(plane, f)
    if (o.isPlayer) raise(GameEvent.Eat(f.x, f.y, f.type, f.dots))
    when (f.type) {
        FoodType.BASIC -> {
            o.relightOne()
            swallow(o, plane, f.dots)
        }
        FoodType.EVOLUTION -> swallowEvolution(o)
        FoodType.FLOWER -> makeAngry(o)
        FoodType.CREDIT -> if (o.isPlayer && o.segments.size - 1 < Tuning.MAX_BODY_SEGMENTS) {
            o.addSegment()
            raise(GameEvent.Grow(o.head.x, o.head.y))
        }
        else -> if (o.isPlayer) pendingFood = f.type
    }
}

/** A flower makes its eater angry for a while: a wider mouth and more speed. */
internal fun Game.makeAngry(o: Organism) {
    o.status = Status.ANGRY
    o.statusTime = Tuning.FLOWER_TIME
    if (o.isPlayer) raise(GameEvent.Angry(o.head.x, o.head.y))
}

/** A stunned or dizzy creature is sluggish and cannot use its ability. */
internal fun Game.stun(o: Organism, seconds: Float) {
    o.status = Status.STUNNED
    o.statusTime = seconds
    o.boostHeld = false
    if (o.isPlayer) raise(GameEvent.Stunned(o.head.x, o.head.y))
}

/** One bite removes one health circle and recharges the biter. */
internal fun Game.biteCircle(o: Organism, victim: Organism, seg: Segment, plane: Plane) {
    seg.circleLit = false
    if (o.cloaked) {
        stun(victim, Tuning.STUN_TIME)
    } else {
        victim.status = Status.HURT
        victim.statusTime = Tuning.HURT_TIME
    }
    victim.fleeX = o.head.x
    victim.fleeY = o.head.y
    if (o.isPlayer) raise(GameEvent.CircleTaken(seg.x, seg.y))
    if (victim.isPlayer) raise(GameEvent.CircleLost(seg.x, seg.y))
    if (o.cloaked) {
        o.cloaked = false
        o.abilityTime = 0f
    }
    o.relightOne()
    swallow(o, plane, Tuning.CHARGE_DOTS)
    if (victim.kind == CreatureKind.FOOD_SPITTER) spit(victim, plane)
}

/** A food-spitting fish that loses a circle releases a cloud of basic food. */
private fun Game.spit(v: Organism, plane: Plane) {
    val list = plane.foodList
    val base = rng.range(0f, TWO_PI)
    for (k in 0 until Tuning.SPIT_COUNT) {
        val a = base + TWO_PI * k / Tuning.SPIT_COUNT
        val d = v.headRadius * (1.5f + k * 0.4f)
        val f = makeFood(FoodType.BASIC, v.head.x + cos(a) * d, v.head.y + sin(a) * d, 1 + (k and 1))
        f.heading = a
        list.add(f)
    }
}
