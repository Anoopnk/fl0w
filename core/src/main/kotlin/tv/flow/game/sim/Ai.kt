package tv.flow.game.sim

import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** Every computer creature of the plane picks its aim for this step. */
internal fun Game.think(plane: Plane, withPlayer: Boolean, dt: Float) {
    val list = plane.creatures
    for (i in list.indices) {
        if (list[i].alive) chooseAim(list[i], plane, withPlayer, dt)
    }
}

/**
 * A bitten creature flees; a group that chases goes for the player's circles from anywhere;
 * otherwise the nearest food or circle it may bite; otherwise it wanders.
 */
private fun Game.chooseAim(c: Organism, plane: Plane, withPlayer: Boolean, dt: Float) {
    c.speedMul = 1f
    val canBite = !c.harmless && !Bestiary.neverBites(c.kind)
    var found = false
    if (c.status == Status.HURT) {
        val dx = c.head.x - c.fleeX
        val dy = c.head.y - c.fleeY
        val d = sqrt(dx * dx + dy * dy)
        if (d > 1f) {
            c.aimX = dx / d
            c.aimY = dy / d
        } else {
            c.aimX = cos(c.angle)
            c.aimY = sin(c.angle)
        }
        c.speedMul = Tuning.FLEE_SPEED
        found = true
    } else if (c.chases && canBite && withPlayer && playerBiteable()) {
        found = aimAtNearestLitSegment(c, player)
    }
    if (!found && canBite && c.status != Status.HURT) {
        findTarget(c, plane, withPlayer, false, target)
        if (target.dist < Float.MAX_VALUE) {
            aimAt(c, target.x, target.y)
            found = true
        }
    }
    if (!found) wander(c, dt)
    if (c.status != Status.HURT) {
        // Creatures stay within about 1.3 screen radii of the camera.
        val dx = camera.x - c.head.x
        val dy = camera.y - c.head.y
        if (dx * dx + dy * dy > Tuning.LEASH * Tuning.LEASH) aimAt(c, camera.x, camera.y)
    }
}

private fun Game.playerBiteable(): Boolean {
    val p = player
    return p.alive && p.kind != CreatureKind.CREDIT_SNAKE && p.puff <= 0.5f && p.litCircles() > 0
}

private fun aimAtNearestLitSegment(c: Organism, victim: Organism): Boolean {
    var best: Segment? = null
    var best2 = Float.MAX_VALUE
    for (i in victim.segments.indices) {
        val s = victim.segments[i]
        if (!s.hasCircle || !s.circleLit) continue
        val dx = s.x - c.head.x
        val dy = s.y - c.head.y
        val d2 = dx * dx + dy * dy
        if (d2 < best2) {
            best2 = d2
            best = s
        }
    }
    val s = best ?: return false
    aimAt(c, s.x, s.y)
    return true
}

private fun aimAt(c: Organism, x: Float, y: Float) {
    val dx = x - c.head.x
    val dy = y - c.head.y
    val d = sqrt(dx * dx + dy * dy)
    if (d < 0.001f) {
        c.aimX = 0f
        c.aimY = 0f
    } else {
        c.aimX = dx / d
        c.aimY = dy / d
    }
}

/** The heading random-walks at a gentle pace. */
private fun Game.wander(c: Organism, dt: Float) {
    c.wanderTimer -= dt
    if (c.wanderTimer <= 0f) {
        c.wanderTurn = rng.range(-Tuning.WANDER_TURN, Tuning.WANDER_TURN)
        c.wanderTimer = rng.range(0.5f, 1.5f)
    }
    c.wanderHeading = wrapAngle(c.wanderHeading + c.wanderTurn * dt)
    c.aimX = cos(c.wanderHeading) * Tuning.WANDER_PACE
    c.aimY = sin(c.wanderHeading) * Tuning.WANDER_PACE
}

/** Puffer fish puff up when another creature's head comes near and push it away. */
internal fun Game.puffery(plane: Plane, withPlayer: Boolean, dt: Float) {
    val list = plane.creatures
    for (i in list.indices) {
        val p = list[i]
        if (p.kind != CreatureKind.PUFFERFISH || !p.alive) continue
        val range = Tuning.PUFFER_RANGE * p.headRadius
        var intruder = false
        for (j in list.indices) {
            val c = list[j]
            if (c !== p && c.alive && pushOut(c, p.head.x, p.head.y, range)) intruder = true
        }
        if (withPlayer && player.alive && pushOut(player, p.head.x, p.head.y, range)) intruder = true
        if (intruder) p.calm = 0f else p.calm += dt
        if (p.calm < Tuning.PUFFER_CALM) p.puff = minOf(1f, p.puff + Tuning.PUFFER_RISE * dt)
        else p.puff = maxOf(0f, p.puff - Tuning.PUFFER_FALL * dt)
    }
}

/** Moves a creature's head out to `range` from a point when it is closer; true when it was. */
private fun pushOut(c: Organism, x: Float, y: Float, range: Float): Boolean {
    val h = c.head
    val dx = h.x - x
    val dy = h.y - y
    val d = sqrt(dx * dx + dy * dy)
    if (d >= range) return false
    if (d < 0.001f) {
        h.x = x + range
        h.y = y
    } else {
        h.x = x + dx / d * range
        h.y = y + dy / d * range
    }
    c.updateSpine()
    return true
}
