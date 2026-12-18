package tv.flow.game.sim

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** Steering and swimming for one step. The length of the aim is the pace, at most 1. */
internal fun Organism.move(dt: Float, ax0: Float, ay0: Float, mul: Float) {
    var ax = ax0
    var ay = ay0
    val len = sqrt(ax * ax + ay * ay)
    if (len > 1f) {
        ax /= len
        ay /= len
    }
    val magnitude = min(1f, len)
    val stunned = status == Status.STUNNED
    var turn = turnRate
    if (stunned) turn *= Tuning.STUN_TURN
    if (boostHeld) turn *= Tuning.BOOST_TURN
    if (rushing) turn *= Tuning.RUSH_TURN
    if (magnitude > Tuning.STILL && !lunging) angle = rotateTowards(angle, atan2(ay, ax), turn * dt)

    val cruise = cruiseSpeed()
    var target = cruise * magnitude * mul
    var ease = Tuning.SPEED_EASE
    if (boostHeld && magnitude > Tuning.STILL) {
        target = max(Tuning.BOOST_MIN, Tuning.BOOST_MULT * cruise)
        speed = if (speed < target) min(speed + Tuning.BOOST_ACCEL * dt, target) else target
    } else {
        if (rushing) {
            target = Tuning.RUSH_SPEED * rawCruise()
            ease = Tuning.RUSH_EASE
        } else if (lunging) {
            target = Tuning.LUNGE_SPEED * cruise
            ease = Tuning.RUSH_EASE
        } else if (Bestiary.isBooster(kind) && target < speed && speed > cruise) {
            ease = Tuning.BOOST_FALL
        }
        speed += (target - speed) * (1f - exp(-ease * dt))
    }

    val h = head
    val dx = cos(angle) * speed * dt
    val dy = sin(angle) * speed * dt
    h.x += dx
    h.y += dy
    wavePhase += speed * dt / h.r * Tuning.WAVE
    if (wavePhase >= TWO_PI) wavePhase -= TWO_PI
    updateSpine()
    val open = if (mouthNear) 1f else 0f
    mouthOpen += (open - mouthOpen) * min(1f, Tuning.MOUTH_EASE * dt)
    mouthNear = false
}

/** Makes every segment follow the one ahead of it. */
internal fun Organism.updateSpine() {
    val n = segments.size
    var prevAng = angle + PI_F
    var prevX = head.x
    var prevY = head.y
    var prevR = head.r
    head.dir = angle
    for (i in 1 until n) {
        val s = segments[i]
        val bx = s.x - prevX
        val by = s.y - prevY
        var ang = if (bx == 0f && by == 0f) prevAng else atan2(by, bx)
        val bend = wrapAngle(ang - prevAng)
        if (bend > Tuning.MAX_BEND) ang = wrapAngle(prevAng + Tuning.MAX_BEND)
        else if (bend < -Tuning.MAX_BEND) ang = wrapAngle(prevAng - Tuning.MAX_BEND)
        val link = Tuning.LINK * (prevR + s.r)
        s.x = prevX + cos(ang) * link
        s.y = prevY + sin(ang) * link
        s.dir = wrapAngle(ang + PI_F)
        prevAng = ang
        prevX = s.x
        prevY = s.y
        prevR = s.r
    }
}
