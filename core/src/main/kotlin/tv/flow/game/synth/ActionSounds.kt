package tv.flow.game.synth

/*
 * The effects of things happening to the player and to others: biting, being bitten, a creature
 * breaking into food, defeat, and the travels between levels.
 */

/** The player bit a health circle off another creature: a bright tick with a short tail. */
internal fun EffectPool.circleTaken() {
    val hz = noteHz(scaleSize() + 1)
    spawn(Fx.TICK, 0f, 0.9f, 0.25f).tone.apply {
        pitch(hz, hz, 1f)
        timbre(2.76f, 0.3f, 0.12f)
        envelope(0.09f, 0.002f, 0.06f, 0f, 1f)
    }
}

/** The player lost a circle: a soft low thud, the sine dropping from 90 to 50 Hz, with a touch of noise. */
internal fun EffectPool.circleLost() {
    val v = spawn(Fx.THUD, 0f, 0.9f, 0f)
    v.tone.pitch(90f, 50f, 0.25f)
    v.tone.timbre(3f, 0.3f, 0.05f)
    v.tone.envelope(0.34f, 0.004f, 0.13f, 0f, 1f)
    v.breath.set(900f, 0f, 0.3f, 0.008f, 0.12f)
}

/**
 * A creature broke into food: a wide pop, then a small cascade of notes. A large creature adds a
 * deep tone and a longer tail.
 */
internal fun EffectPool.creatureDeath(big: Boolean) {
    spawn(Fx.POP, 0f, 0.12f, -0.6f).breath.set(1500f, 120f, 0.4f, 0.006f, 0.12f)
    spawn(Fx.POP, 0.012f, 0.14f, 0.6f).breath.set(900f, 200f, 0.4f, 0.006f, 0.14f)
    val top = scaleSize() + 4
    val count = if (big) 5 else 4
    for (i in 0 until count) {
        val hz = noteHz(top - 2 * i)
        val pan = (i % 2 * 2 - 1) * 0.4f
        spawn(Fx.PLUCK, i * 0.045f, 0.8f, pan).tone.apply {
            pitch(hz, hz, 1f)
            timbre(2f, 0.25f, 0.06f)
            envelope(0.06f, 0.003f, 0.08f, 0f, 1f)
        }
    }
    if (big) {
        val v = spawn(Fx.THUD, 0f, 1.8f, 0f)
        v.tone.pitch(110f, 55f, 0.6f)
        v.tone.timbre(2.5f, 0.3f, 0.3f)
        v.tone.envelope(0.3f, 0.01f, 0.35f, 0f, 1f)
    }
}

/** The player lost its last circle: a deep boom from 60 to 28 Hz over 2.5 s with a long tail. */
internal fun EffectPool.playerDefeated() {
    val v = spawn(Fx.BOOM, 0f, 8f, 0f)
    v.tone.pitch(60f, 28f, 2.5f)
    v.tone.timbre(2.5f, 0.4f, 0.7f)
    v.tone.envelope(0.6f, 0.01f, 1.7f, 0f, 1f)
    v.breath.set(420f, 0f, 0.4f, 0.05f, 1.6f)
}

/** Going down a level: a two-octave downward glide over 1.2 s, over a low rumble. */
internal fun EffectPool.dive() {
    val span = 2 * scaleSize()
    spawn(Fx.GLIDE, 0f, 1.6f, -0.25f).tone.apply {
        pitch(noteHz(span), noteHz(0), 1.2f)
        timbre(2f, 0.2f, 0.3f)
        envelope(0.17f, 0.02f, 0.36f, 0f, 1f)
    }
    spawn(Fx.BREATH, 0f, 1.5f, 0f).breath.set(240f, 0f, 0.7f, 0.25f, 1.5f)
}

/** Going up a level: a two-octave upward glide over half a second, with a high shimmer. */
internal fun EffectPool.rise() {
    val span = 2 * scaleSize()
    val top = noteHz(span)
    spawn(Fx.GLIDE, 0f, 1.6f, 0.25f).tone.apply {
        pitch(noteHz(0), top, 0.5f)
        timbre(2f, 0.2f, 0.25f)
        envelope(0.17f, 0.015f, 0.3f, 0f, 1f)
    }
    val high = top * 2f
    spawn(Fx.CHIME, 0.05f, 1.6f, -0.2f).tone.apply {
        pitch(high, high, 1f)
        tremolo(6f, 0.7f)
        envelope(0.06f, 0.2f, 0.3f, 0f, 1f)
    }
}
