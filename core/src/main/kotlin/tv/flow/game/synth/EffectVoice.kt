package tv.flow.game.synth

/** Kinds of effect voice; also the order in which they are stolen, lowest first. */
internal object Fx {
    const val NONE = 0
    const val TICK = 1
    const val BLIP = 2
    const val PLUCK = 3
    const val CHIME = 4
    const val BREATH = 5
    const val POP = 6
    const val SWIRL = 7
    const val HUM = 8
    const val THUD = 9
    const val SWELL = 10
    const val GLIDE = 11
    const val BOOM = 12
    const val FINALE = 13
    const val COUNT = 14
}

/**
 * One voice of the effect pool: a tone and a breath under one clock. It waits for `delay`,
 * sounds for `duration`, then becomes idle again.
 */
internal class EffectVoice(sampleRate: Int, noise: Noise) {
    val tone = Tone(sampleRate)
    val breath = Breath(sampleRate, noise)

    var kind: Int = Fx.NONE
        private set
    /** Seconds since [begin]; drives both generators. */
    var age: Float = 0f
        private set
    private var delay: Float = 0f
    private var duration: Float = 0f
    private var panL: Float = 1f
    private var panR: Float = 1f
    private var release: Float = MIN_RELEASE

    /** What this voice added to the two buffers at its last sample; zero when that was nothing. */
    private var lastL: Float = 0f
    private var lastR: Float = 0f

    /** The same of a voice that was replaced while it sounded; it fades out over [STEAL_FADE]. */
    private var tailL: Float = 0f
    private var tailR: Float = 0f

    private companion object {
        /** Fade at the end of a voice, so that cutting its tail never clicks. */
        const val MIN_RELEASE = 0.015f
        const val MAX_RELEASE = 0.25f
        /** Seconds over which a voice that is taken over for a new sound fades out. */
        const val STEAL_FADE = 0.01f
    }

    val active: Boolean get() = kind != Fx.NONE

    /** Makes the voice idle without a sound. */
    fun end() {
        kind = Fx.NONE
        age = 0f
        lastL = 0f
        lastR = 0f
    }

    /** Claims the voice. [tone] and [breath] must be set up right after this call. */
    fun begin(newKind: Int, delaySeconds: Float, durationSeconds: Float, pan: Float) {
        // A voice that was still sounding is not cut off: what it last added fades out first.
        tailL = lastL
        tailR = lastR
        lastL = 0f
        lastR = 0f
        kind = newKind
        age = 0f
        delay = delaySeconds
        duration = if (durationSeconds > delaySeconds) durationSeconds else delaySeconds + 0.001f
        panL = 1f - 0.5f * pan
        panR = 1f + 0.5f * pan
        // A long sound may end with a long fade; a short one fades only a few milliseconds.
        val sounding = duration - delay
        release = (sounding * 0.08f).coerceIn(MIN_RELEASE, MAX_RELEASE)
        tone.reset()
        breath.reset()
    }

    /** Adds one stereo frame to `l` and `r`. */
    fun render(l: FloatArray, r: FloatArray, i: Int, dt: Float) {
        // The pool keeps calling a voice until the end of its block; a voice that has just ended stays silent.
        if (kind == Fx.NONE) return
        age += dt
        if (age >= duration) {
            end()
            return
        }
        var outL = 0f
        var outR = 0f
        if (age < STEAL_FADE) {
            val fade = 1f - age / STEAL_FADE
            outL = tailL * fade
            outR = tailR * fade
        }
        val t = age - delay
        if (t > 0f) {
            var s = tone.render(t) + breath.render(t)
            val rest = duration - age
            if (rest < release) s *= rest / release
            outL += s * panL
            outR += s * panR
        }
        lastL = outL
        lastR = outR
        l[i] += outL
        r[i] += outR
    }
}
