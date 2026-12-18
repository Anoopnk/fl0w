package tv.flow.game.sim

import kotlin.math.atan2
import kotlin.math.min

/** The timers every organism keeps: status, immunity, the running ability, the eel's spots, the manta's tail. */
internal fun Game.tickOrganism(o: Organism, dt: Float) {
    if (o.statusTime > 0f) {
        o.statusTime -= dt
        if (o.statusTime <= 0f) {
            o.statusTime = 0f
            if (o.status != Status.NORMAL) o.status = Status.NORMAL
        }
    }
    if (o.invulnerable > 0f) o.invulnerable = if (o.invulnerable > dt) o.invulnerable - dt else 0f
    if (o.abilityTime > 0f) {
        o.abilityTime -= dt
        if (o.abilityTime <= 0f) {
            o.abilityTime = 0f
            endAbility(o)
        }
    }
    if (o.kind == CreatureKind.ELECTRIC_EEL) {
        if (o.charges < Tuning.EEL_SPOTS) {
            o.rechargeTimer += dt
            if (o.rechargeTimer >= Tuning.SPOT_RECHARGE) {
                o.rechargeTimer = 0f
                o.charges++
            }
        } else {
            o.rechargeTimer = 0f
        }
    }
    if (o.regrowOwed > 0) {
        o.regrowTimer -= dt
        if (o.regrowTimer <= 0f) {
            o.regrowOwed--
            o.regrowTimer += Tuning.REGROW_TIME
            o.addSegment()
            if (o.isPlayer) raise(GameEvent.Grow(o.head.x, o.head.y))
        }
    }
}

/** What is left when an ability runs out: the Jelly Fish is dizzy, the Electric Eel's cloak drops. */
private fun Game.endAbility(o: Organism) {
    when (o.kind) {
        CreatureKind.JELLYFISH -> stun(o, Tuning.DIZZY_TIME)
        CreatureKind.ELECTRIC_EEL -> o.cloaked = false
        else -> Unit
    }
}

/** The ability button, read once per step for the player. */
internal fun Game.playerAbility(input: InputState) {
    val p = player
    val pressed = input.boost && !p.wasBoost
    p.wasBoost = input.boost
    p.boostHeld = false
    if (Bestiary.isBooster(p.kind)) {
        p.boostHeld = input.boost && p.status != Status.STUNNED
        if (pressed && p.boostHeld) raise(GameEvent.Ability(p.head.x, p.head.y, p.kind))
    } else if (pressed && p.abilityReady()) {
        startAbility(p, playerPlane)
    }
}

/** Starts the creature's ability; false when a Predator has no circle to lunge at. */
internal fun Game.startAbility(o: Organism, plane: Plane): Boolean {
    when (o.kind) {
        CreatureKind.JELLYFISH -> o.abilityTime = Tuning.SPIN_TIME
        CreatureKind.MANTA -> {
            o.abilityTime = Tuning.RUSH_TIME
            o.status = Status.ANGRY
            o.statusTime = Tuning.RUSH_TIME
            // The rush costs a tail segment when there is one to spare; it regrows after 8 s.
            if (o.segments.size > 1 + Tuning.START_BODY_SEGMENTS) {
                if (o.regrowOwed == 0) o.regrowTimer = Tuning.REGROW_TIME
                o.regrowOwed++
                o.removeLastSegment()
            }
        }
        CreatureKind.ELECTRIC_EEL -> {
            o.charges--
            o.cloaked = true
            o.abilityTime = Tuning.CLOAK_TIME
        }
        CreatureKind.PREDATOR -> {
            if (!nearestCircle(o, plane, false, target)) return false
            o.angle = atan2(target.y - o.head.y, target.x - o.head.x)
            o.abilityTime = Tuning.LUNGE_TIME
        }
        else -> return false
    }
    raise(GameEvent.Ability(o.head.x, o.head.y, o.kind))
    return true
}

/** A spinning Jelly Fish pulls in food and smaller creatures around it. */
internal fun Game.spinPull(plane: Plane, dt: Float) {
    val o = player
    val range = Tuning.SPIN_RANGE * o.mouthRadius
    val hx = o.head.x
    val hy = o.head.y
    val list = plane.foodList
    for (i in list.indices) {
        val f = list[i]
        if (f.type != FoodType.BASIC && f.type != FoodType.EVOLUTION && f.type != FoodType.FLOWER) continue
        val dx = hx - f.x
        val dy = hy - f.y
        val d = dist(f.x, f.y, hx, hy)
        if (d > range || d < 1f) continue
        val step = min(d, Tuning.SPIN_FOOD_PULL * dt)
        f.x += dx / d * step
        f.y += dy / d * step
    }
    val creatures = plane.creatures
    for (i in creatures.indices) {
        val c = creatures[i]
        if (!c.alive || c.scale > o.scale) continue
        val h = c.head
        val d = dist(h.x, h.y, hx, hy)
        if (d > range || d < 1f) continue
        val step = min(d, Tuning.SPIN_CREATURE_PULL * dt)
        h.x += (hx - h.x) / d * step
        h.y += (hy - h.y) / d * step
        c.updateSpine()
    }
}
