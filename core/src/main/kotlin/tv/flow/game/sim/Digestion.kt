package tv.flow.game.sim

import kotlin.math.max
import kotlin.math.min

/** Seconds a packet of food takes to move one segment further. */
internal fun digestInterval(o: Organism): Float =
    if (o.status == Status.ANGRY || o.boostHeld) Tuning.DIGEST_FAST else Tuning.DIGEST_TIME

internal fun endTransit(o: Organism) {
    o.transitIndex = -1
    o.dotsInTransit = 0
    o.evolutionsInTransit = 0
    o.digestionTimer = 0f
}

/** Puts `dots` dots in transit; the packet starts by filling the head. */
internal fun Game.swallow(o: Organism, plane: Plane, dots: Int) {
    if (dots <= 0) return
    o.dotsInTransit += dots
    if (o.transitIndex < 0) o.transitIndex = 0
    o.digestionTimer = digestInterval(o)
    deposit(o, plane)
}

/** Puts a piece of evolution food in transit from the head. */
internal fun Game.swallowEvolution(o: Organism) {
    o.evolutionsInTransit = 1
    o.transitIndex = 0
    o.digestionTimer = digestInterval(o)
}

/** Advances what a creature has in transit by one step. */
internal fun Game.digest(o: Organism, plane: Plane, dt: Float) {
    if (!o.digesting()) return
    o.dotsInTransit = max(0, o.dotsInTransit)
    o.evolutionsInTransit = max(0, o.evolutionsInTransit)
    o.digestionTimer -= dt
    if (o.digestionTimer > 0f) return
    o.digestionTimer = digestInterval(o)
    if (o.dotsInTransit > 0) {
        if (o.transitIndex < o.segments.size - 1) o.transitIndex++
        deposit(o, plane)
    } else {
        evolveInTransit(o, plane)
    }
}

/** The packet leaves in its segment as many dots as the segment lacks. */
private fun Game.deposit(o: Organism, plane: Plane) {
    val n = o.segments.size
    if (o.transitIndex < 0 || o.transitIndex >= n) o.transitIndex = n - 1
    val atTail = o.transitIndex == n - 1
    val seg = o.segments[o.transitIndex]
    val take = min(max(1, seg.stage) - seg.dots, o.dotsInTransit)
    seg.dots += take
    o.dotsInTransit -= take
    if (allFull(o)) grow(o)
    if (o.dotsInTransit > 0 && atTail) releaseLeftover(o, plane)
    if (!o.digesting()) endTransit(o)
}

/** Every segment holds as many dots as its stage allows. */
internal fun allFull(o: Organism): Boolean {
    for (i in o.segments.indices) {
        val s = o.segments[i]
        if (s.dots < max(1, s.stage)) return false
    }
    return true
}

/** The body is full: empty it and add a segment, or evolve the least-evolved segment at the limit. */
private fun Game.grow(o: Organism) {
    for (i in o.segments.indices) o.segments[i].dots = 0
    if (o.segments.size - 1 < Tuning.MAX_BODY_SEGMENTS) {
        o.addSegment()
        if (o.isPlayer) raise(GameEvent.Grow(o.head.x, o.head.y))
    } else {
        var best = 0
        for (i in o.segments.indices) if (o.segments[i].stage < o.segments[best].stage) best = i
        if ((o.upgrade(best) || o.evolve()) && o.isPlayer) raise(GameEvent.Evolve(o.head.x, o.head.y))
    }
}

/** Food the body could not take leaves at the tail in pieces of at most five dots. */
private fun Game.releaseLeftover(o: Organism, plane: Plane) {
    val tail = o.segments[o.segments.size - 1]
    var left = o.dotsInTransit
    o.dotsInTransit = 0
    while (left > 0) {
        val d = min(5, left)
        left -= d
        val f = makeFood(FoodType.BASIC, tail.x, tail.y, d)
        f.heading = rng.range(0f, TWO_PI)
        plane.foodList.add(f)
    }
}

/** Evolution food acts on the first segment from the head below stage 5, one segment per interval on the way. */
private fun Game.evolveInTransit(o: Organism, plane: Plane) {
    var target = -1
    for (i in o.segments.indices) if (o.segments[i].stage < Tuning.MAX_STAGE) { target = i; break }
    if (target < 0) {
        releaseEvolution(o, plane)
        return
    }
    if (o.transitIndex < 0) o.transitIndex = 0
    if (o.transitIndex < target) {
        o.transitIndex++
        return
    }
    if (!o.evolve()) {
        // Every segment it could evolve is at its cap: nothing happened, so the food is not spent.
        releaseEvolution(o, plane)
        return
    }
    if (o.isPlayer) raise(GameEvent.Evolve(o.segments[target].x, o.segments[target].y))
    o.evolutionsInTransit--
    if (o.evolutionsInTransit > 0) o.transitIndex = 0 else endTransit(o)
}

/** A creature that is fully evolved lets evolution food go unused at its tail. */
private fun Game.releaseEvolution(o: Organism, plane: Plane) {
    val tail = o.segments[o.segments.size - 1]
    val f = makeFood(FoodType.EVOLUTION, tail.x, tail.y, 0)
    f.heading = rng.range(0f, TWO_PI)
    plane.foodList.add(f)
    endTransit(o)
}
