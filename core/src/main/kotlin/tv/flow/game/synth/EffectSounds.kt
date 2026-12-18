package tv.flow.game.synth

import kotlin.math.max
import tv.flow.game.sim.FoodType

/*
 * The effects that are notes: eating, growing, evolving, hatching, starting, finishing.
 * Each takes voices from the pool and sets up their generators. Amplitudes keep the loudest
 * event near a limiter input of 2, so that the limiter stays a safety net.
 */

/** A new game: a low swell and one soft chime half a second later. */
internal fun EffectPool.gameStart() {
    val low = max(noteHz(-scaleSize()), 92f)
    spawn(Fx.SWELL, 0f, 1.9f, -0.2f).tone.apply {
        pitch(low, low, 1f)
        timbre(2f, 0.18f, 0.5f)
        envelope(0.24f, 0.45f, 0.3f, 0f, 1f)
    }
    val chime = noteHz(scaleSize() + 2)
    spawn(Fx.CHIME, 0.5f, 1.9f, 0.3f).tone.apply {
        pitch(chime, chime, 1f)
        timbre(3f, 0.22f, 0.3f)
        envelope(0.13f, 0.004f, 0.26f, 0f, 1f)
    }
}

/**
 * Eating: a glassy note of half a second. More dots give a lower, fuller note; no dots the plain
 * high one. The pitch walks along the scale, so that a run of eats sounds musical. Travel food
 * and the special balls get a clearer bell.
 */
internal fun EffectPool.eat(food: FoodType, dots: Int) {
    val size = dots.coerceIn(0, 5) / 5f
    val hz = Maths.shift(noteHz(nextWalkStep()), -12f * size)
    val v = spawn(Fx.PLUCK, 0f, 0.5f, 0f).tone
    v.pitch(hz, hz, 1f)
    when (food) {
        FoodType.RED, FoodType.BLUE, FoodType.BALL, FoodType.CREDIT -> {
            v.timbre(2.76f, 0.4f, 0.2f)
            v.envelope(0.12f, 0.003f, 0.16f, 0f, 1f)
        }
        else -> {
            v.timbre(2f, 0.3f + 0.35f * size, 0.06f + 0.08f * size)
            v.envelope(0.11f + 0.1f * size, 0.003f, 0.07f + 0.06f * size, 0f, 1f)
        }
    }
}

/** The player evolved: a rising chime of two notes. */
internal fun EffectPool.evolve() {
    for (i in 0 until 2) {
        val hz = noteHz(scaleSize() + 2 * i)
        spawn(Fx.CHIME, i * 0.16f, 1.8f, (i * 2 - 1) * 0.25f).tone.apply {
            pitch(hz, hz, 1f)
            timbre(3f, 0.3f, 0.2f)
            envelope(if (i == 0) 0.11f else 0.13f, 0.004f, 0.3f, 0f, 1f)
        }
    }
}

/** The player grew a segment: a soft, low pluck. */
internal fun EffectPool.grow() {
    val hz = noteHz(0)
    spawn(Fx.PLUCK, 0f, 0.9f, 0f).tone.apply {
        pitch(hz, hz, 1f)
        timbre(2f, 0.15f, 0.05f)
        envelope(0.09f, 0.004f, 0.11f, 0f, 1f)
    }
}

/** An egg hatched: a gentle two-note figure, the second note a third higher. */
internal fun EffectPool.hatch() {
    val octave = scaleSize()
    for (i in 0 until 2) {
        val hz = noteHz(octave + 2 * i)
        spawn(Fx.CHIME, i * 0.16f, 1.9f, (i * 2 - 1) * 0.3f).tone.apply {
            pitch(hz, hz, 1f)
            timbre(3f, 0.3f, 0.15f)
            envelope(if (i == 0) 0.12f else 0.14f, 0.003f, 0.3f, 0f, 1f)
        }
    }
}

/** The game-complete ball was eaten: a warm major swell that lasts as long as the state, 4 s. */
internal fun EffectPool.campaignComplete() {
    for (i in 0 until 4) {
        val hz = semitoneHz(FINALE_CHORD[i])
        val pan = (i % 2 * 2 - 1) * 0.35f
        spawn(Fx.FINALE, i * 0.12f, 4f, pan).tone.apply {
            pitch(hz, hz, 1f)
            timbre(2f, 0.12f, 1.5f)
            envelope(0.09f, 0.05f, 1.3f, 0.55f, 1.2f)
        }
    }
}

/** Root, major third, fifth and octave, in semitones above the effect base. */
internal val FINALE_CHORD = intArrayOf(0, 4, 7, 12)
