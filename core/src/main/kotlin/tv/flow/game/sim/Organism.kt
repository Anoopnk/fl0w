package tv.flow.game.sim

import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** A creature: the player and every computer creature. */
class Organism(val id: Int, val kind: CreatureKind, val isPlayer: Boolean) {
    /** Head first. Never empty while alive. */
    val segments: ArrayList<Segment> = ArrayList()
    /** Heading of the head in radians. 0 = +x (right), +π/2 = +y (down the screen). */
    var angle: Float = 0f
    /** Current speed in world units per second. */
    var speed: Float = 0f
    /** Advances while swimming; drives the undulation drawing. */
    var wavePhase: Float = 0f
    /** 0 = closed, 1 = fully open. */
    var mouthOpen: Float = 0f
    var status: Status = Status.NORMAL
    /** Seconds left in a status other than NORMAL. */
    var statusTime: Float = 0f
    var alive: Boolean = true
    /** Seconds of remaining immunity (player only). */
    var invulnerable: Float = 0f
    /** Seconds until the food in transit reaches the next segment; 0 when nothing is in transit. */
    var digestionTimer: Float = 0f
    /** Dots still travelling down the body. */
    var dotsInTransit: Int = 0
    /** Index of the segment the food in transit is in; −1 when nothing is in transit. */
    var transitIndex: Int = -1
    /** Evolution food travelling down the body. */
    var evolutionsInTransit: Int = 0
    /** Seconds remaining of the running ability; 0 when idle. */
    var abilityTime: Float = 0f
    /** Stored charges: the Electric Eel's spots. */
    var charges: Int = 0
    /** The Electric Eel's cloak is active. */
    var cloaked: Boolean = false
    /** Puffer fish inflation: 0 flat, 1 puffed. */
    var puff: Float = 0f
    /** Size class multiplier: 1 for the player. */
    var scale: Float = 1f
        private set
    val bodyPlan: BodyPlan = Bestiary.planOf(kind)
    val decorations: Set<Decoration> = Bestiary.decorationsOf(kind)

    val head: Segment get() = segments[0]
    val headRadius: Float get() = segments[0].r
    /** Two head radii; larger while angry or spinning. */
    val mouthRadius: Float
        get() {
            var m = 2f * segments[0].r
            if (status == Status.ANGRY) m *= Tuning.ANGRY_MOUTH
            if (kind == CreatureKind.JELLYFISH && abilityTime > 0f) m *= Tuning.SPIN_MOUTH
            return m
        }

    fun reach(): Float {
        val tail = segments[segments.size - 1]
        return dist(head.x, head.y, tail.x, tail.y)
    }

    fun litCircles(): Int {
        var n = 0
        for (i in segments.indices) {
            val s = segments[i]
            if (s.hasCircle && s.circleLit) n++
        }
        return n
    }

    fun dimCircles(): Int {
        var n = 0
        for (i in segments.indices) {
            val s = segments[i]
            if (s.hasCircle && !s.circleLit) n++
        }
        return n
    }

    fun circles(): Int {
        var n = 0
        for (i in segments.indices) {
            if (segments[i].hasCircle) n++
        }
        return n
    }

    /** Cruising speed in world units per second. */
    fun cruiseSpeed(): Float {
        var c = rawCruise()
        if (status == Status.STUNNED) c *= Tuning.STUN_SPEED
        if (cloaked) c *= Tuning.CLOAK_SPEED
        if (status == Status.ANGRY) c *= Tuning.ANGRY_SPEED
        return c
    }

    /** `cruiseSpeed` without the angry multiplier. Body segments count up to the growth limit of 24. */
    internal fun rawCruise(): Float = Tuning.SPEED *
        (Bestiary.baseSpeed(kind) +
            Tuning.SPEED_PER_SEGMENT * minOf(segments.size - 1, Tuning.MAX_BODY_SEGMENTS) +
            Tuning.SPEED_PER_STAGE * stageSum) *
        sqrt(scale)

    /** True when the ability button can start the ability now. */
    fun abilityReady(): Boolean {
        if (!alive || status == Status.STUNNED) return false
        return when (kind) {
            CreatureKind.SNAKE, CreatureKind.CREDIT_SNAKE -> true
            CreatureKind.JELLYFISH, CreatureKind.PREDATOR -> abilityTime <= 0f
            CreatureKind.MANTA -> abilityTime <= 0f && segments.size > 1 + Tuning.START_BODY_SEGMENTS
            CreatureKind.ELECTRIC_EEL -> charges > 0 && !cloaked
            else -> false
        }
    }

    // ---- state the simulation adds ----

    /** From the creature's `Group`. */
    internal var chases = false
    internal var harmless = false
    internal var stageSum = 0
    internal var turnRate = Tuning.TURN
    /** Aim chosen this step for a computer creature; its length is the pace. */
    internal var aimX = 0f
    internal var aimY = 0f
    internal var speedMul = 1f
    internal var boostHeld = false
    internal var wasBoost = false
    /** A bite target is near the mouth this step. */
    internal var mouthNear = false
    internal var wanderHeading = 0f
    internal var wanderTurn = 0f
    internal var wanderTimer = 0f
    internal var fleeX = 0f
    internal var fleeY = 0f
    /** Puffer fish: seconds since another creature's head was last close. */
    internal var calm = 1000f
    internal var regrowTimer = 0f
    internal var regrowOwed = 0
    internal var rechargeTimer = 0f

    val spinning: Boolean get() = kind == CreatureKind.JELLYFISH && abilityTime > 0f
    val rushing: Boolean get() = kind == CreatureKind.MANTA && abilityTime > 0f
    val lunging: Boolean get() = kind == CreatureKind.PREDATOR && abilityTime > 0f

    /** Builds a fresh body: `count` segments and `circles` lit circles from the head backwards. */
    internal fun build(scale: Float, count: Int, circles: Int, x: Float, y: Float, heading: Float) {
        this.scale = scale
        turnRate = Tuning.TURN * scale.pow(Tuning.SCALE_TURN_POWER)
        charges = if (kind == CreatureKind.ELECTRIC_EEL) Tuning.EEL_SPOTS else 0
        segments.clear()
        for (i in 0 until count) segments.add(Segment())
        var wanted = minOf(circles, Bestiary.circleCap(kind))
        head.stage = 1
        if (wanted > 0) {
            head.hasCircle = true
            head.circleLit = true
            wanted--
        }
        for (step in 0 until wanted * 5) evolve()
        refreshRadii()
        angle = wrapAngle(heading)
        placeStraight(x, y)
        speed = 0f
        wavePhase = 0f
        mouthOpen = 0f
        status = Status.NORMAL
        statusTime = 0f
        invulnerable = 0f
        digestionTimer = 0f
        dotsInTransit = 0
        transitIndex = -1
        evolutionsInTransit = 0
        abilityTime = 0f
        cloaked = false
        puff = 0f
        calm = 1000f
        regrowTimer = 0f
        regrowOwed = 0
        rechargeTimer = 0f
        alive = true
    }

    /** Sets every radius from the stages, the taper and the scale. */
    internal fun refreshRadii() {
        val n = segments.size
        val taper = Bestiary.taperOf(kind)
        val base = Tuning.RADIUS * scale
        var sum = 0
        for (i in 0 until n) {
            val s = segments[i]
            val shape = when {
                i == 0 -> Bestiary.headFactor(kind)
                n > 2 -> 1f - (1f - taper) * (i - 1) / (n - 2)
                else -> 1f
            }
            s.r = base * (1f + Tuning.STAGE_GROWTH * s.stage) * shape
            sum += s.stage
        }
        stageSum = sum
    }

    /** Lays the body out in a straight line behind the head. */
    internal fun placeStraight(x: Float, y: Float) {
        val cx = cos(angle)
        val sy = sin(angle)
        var d = 0f
        for (i in segments.indices) {
            val s = segments[i]
            if (i > 0) d += Tuning.LINK * (segments[i - 1].r + s.r)
            s.x = x - cx * d
            s.y = y - sy * d
            s.dir = angle
        }
    }

    /** Adds an unevolved segment at the tail. */
    internal fun addSegment() {
        val tail = segments[segments.size - 1]
        val s = Segment()
        segments.add(s)
        refreshRadii()
        val link = Tuning.LINK * (tail.r + s.r)
        s.x = tail.x - cos(tail.dir) * link
        s.y = tail.y - sin(tail.dir) * link
        s.dir = tail.dir
    }

    internal fun removeLastSegment() {
        if (segments.size > 1) segments.removeAt(segments.size - 1)
        refreshRadii()
    }

    /** Re-lights the first dim circle from the head. */
    internal fun relightOne(): Boolean {
        for (i in segments.indices) {
            val s = segments[i]
            if (s.hasCircle && !s.circleLit) {
                s.circleLit = true
                return true
            }
        }
        return false
    }

    /** True when something in transit still fills this creature's mouth. */
    internal fun digesting(): Boolean = dotsInTransit > 0 || evolutionsInTransit > 0

    /** One evolution step, on the first segment from the head below stage 5. */
    internal fun evolve(): Boolean {
        val n = segments.size
        var target = -1
        for (i in 0 until n) if (segments[i].stage < Tuning.MAX_STAGE) { target = i; break }
        if (target < 0) return false
        if (upgrade(target)) return true
        // At the circle cap: the first circle-bearing segment below stage 5 goes up instead.
        for (i in 0 until n) {
            if (segments[i].hasCircle && upgrade(i)) return true
        }
        return false
    }

    /** Upgrades one segment: without a circle it gains a lit one and stage 1, otherwise it goes up a stage. */
    internal fun upgrade(i: Int): Boolean {
        val s = segments[i]
        if (s.hasCircle) {
            if (s.stage >= Tuning.MAX_STAGE) return false
            s.stage++
        } else {
            if (circles() >= Bestiary.circleCap(kind)) return false
            s.hasCircle = true
            s.circleLit = true
            s.stage = 1
        }
        refreshRadii()
        return true
    }
}
