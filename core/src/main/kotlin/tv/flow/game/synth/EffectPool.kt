package tv.flow.game.synth

import tv.flow.game.sim.GameEvent

/**
 * The fixed pool of effect voices and the events that set them off. When every voice is busy,
 * the least important one is taken over: kinds with a lower [Fx] number go first.
 */
internal class EffectPool(private val sampleRate: Int, val noise: Noise) {
    private val voices = Array(SIZE) { EffectVoice(sampleRate, noise) }
    private val dt: Float = 1f / sampleRate
    private var scale: IntArray = Harmony.scale(Harmony.MAJOR_PENTATONIC)
    private var root: Int = 57

    /** Degrees on the scale where the next eat sounds; a run of eats walks along it. */
    private var walk: Int = 2

    /** The harmony effects play in: the bed's root, one octave up, in the bed's scale. */
    fun setHarmony(band: Int, rootNote: Int) {
        scale = Harmony.scale(band)
        root = rootNote
        if (walk >= scale.size) walk = scale.size - 1
    }

    /** Frequency of a scale degree above the effect base (the bed's root plus an octave). */
    fun noteHz(degree: Int): Float =
        Maths.midiToHz((root + 12 + Harmony.degreeToSemitones(scale, degree)).toFloat())

    /** Notes in the scale: five or seven. An octave above the base is degree `scaleSize`. */
    fun scaleSize(): Int = scale.size

    /** Frequency of a number of semitones above the effect base, whatever the scale. */
    fun semitoneHz(semitones: Int): Float = Maths.midiToHz((root + 12 + semitones).toFloat())

    /** Spawns a voice; the caller sets up `tone` and `breath` afterwards. */
    fun spawn(kind: Int, delay: Float, duration: Float, pan: Float): EffectVoice {
        var victim: EffectVoice? = null
        var victimKind: Int = Fx.COUNT
        var victimAge: Float = -1f
        for (v in voices) {
            if (!v.active) {
                v.begin(kind, delay, duration, pan)
                return v
            }
            if (v.kind < victimKind || (v.kind == victimKind && v.age > victimAge)) {
                victim = v
                victimKind = v.kind
                victimAge = v.age
            }
        }
        val taken = victim ?: voices[0]
        taken.begin(kind, delay, duration, pan)
        return taken
    }

    /** Adds `frames` of every active voice to the two mono buffers. */
    fun add(l: FloatArray, r: FloatArray, frames: Int) {
        for (v in voices) {
            if (v.active) for (i in 0 until frames) v.render(l, r, i, dt)
        }
    }

    /** Turns one game event into sound. */
    fun trigger(event: GameEvent) {
        when (event) {
            is GameEvent.Eat -> eat(event.food, event.dots)
            is GameEvent.Evolve -> evolve()
            is GameEvent.Grow -> grow()
            is GameEvent.CircleTaken -> circleTaken()
            is GameEvent.CircleLost -> circleLost()
            is GameEvent.CreatureDeath -> creatureDeath(event.big)
            is GameEvent.PlayerDefeated -> playerDefeated()
            is GameEvent.Dive -> dive()
            is GameEvent.Rise -> rise()
            is GameEvent.Ability -> ability(event.kind)
            is GameEvent.Angry -> angry()
            is GameEvent.Stunned -> stunned()
            is GameEvent.CampaignComplete -> campaignComplete()
            is GameEvent.Hatch -> hatch()
            is GameEvent.GameStart -> gameStart()
        }
    }

    /** Next degree along the scale for a run of eats: mostly up by a step, sometimes down two. */
    fun nextWalkStep(): Int {
        val roll = noise.unit()
        walk += when {
            roll < 0.2f -> -2
            roll < 0.35f -> -1
            roll < 0.65f -> 2
            else -> 1
        }
        val top = scale.size * 2 - 1
        if (walk < 0) walk += scale.size
        if (walk > top) walk -= scale.size
        return walk
    }

    /** Silences every voice. */
    fun clear() {
        for (v in voices) v.end()
    }

    companion object {
        const val SIZE = 24
    }
}
