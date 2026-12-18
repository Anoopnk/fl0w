package tv.flow.game.synth

import tv.flow.game.sim.CreatureKind

/*
 * The effects of the player's own state: using its ability, turning angry, being stunned.
 */

/** The player used its creature's ability: one short cue per kind of creature. */
internal fun EffectPool.ability(kind: CreatureKind) {
    when (kind) {
        CreatureKind.JELLYFISH -> jellyfish()
        CreatureKind.MANTA -> manta()
        CreatureKind.ELECTRIC_EEL -> electricEel()
        CreatureKind.PREDATOR -> predator()
        else -> breath()
    }
}

/** Snake, Credit Snake and the rest: a breath of filtered noise that swells for 0.9 s. */
internal fun EffectPool.breath() {
    spawn(Fx.BREATH, 0f, 0.9f, 0f).breath.set(1600f, 260f, 0.55f, 0.4f, 0.9f)
}

/** Jelly Fish: a swirl, two detuned tones sweeping up and taking turns left and right. */
internal fun EffectPool.jellyfish() {
    val top = noteHz(scaleSize())
    val bottom = noteHz(0)
    spawn(Fx.SWIRL, 0f, 1.7f, -0.5f).tone.apply {
        pitch(bottom, top, 0.9f)
        tremolo(6f, 0.8f)
        envelope(0.1f, 0.08f, 0.45f, 0f, 1f)
    }
    spawn(Fx.SWIRL, 0f, 1.7f, 0.5f).tone.apply {
        pitch(bottom * 1.012f, top * 1.012f, 0.9f)
        tremolo(4.5f, 0.8f)
        envelope(0.1f, 0.08f, 0.45f, 0f, 1f)
    }
    spawn(Fx.BREATH, 0f, 1.2f, 0f).breath.set(2000f, 400f, 0.3f, 0.3f, 1.2f)
}

/** Manta: a fast rising whoosh, dark noise first and bright noise on top. */
internal fun EffectPool.manta() {
    spawn(Fx.BREATH, 0f, 0.35f, -0.3f).breath.set(500f, 0f, 0.6f, 0.06f, 0.35f)
    spawn(Fx.BREATH, 0.08f, 0.55f, 0.3f).breath.set(3500f, 500f, 0.55f, 0.2f, 0.55f)
    spawn(Fx.GLIDE, 0f, 0.6f, 0f).tone.apply {
        pitch(noteHz(0), noteHz(2 * scaleSize()), 0.3f)
        timbre(2f, 0.2f, 0.1f)
        envelope(0.08f, 0.01f, 0.12f, 0f, 1f)
    }
}

/** Electric Eel: a buzzing hum over a crackle that jumps between the two sides. */
internal fun EffectPool.electricEel() {
    val hz = noteHz(-scaleSize()) * 2f
    spawn(Fx.HUM, 0f, 1.2f, 0f).tone.apply {
        pitch(hz, hz, 1f)
        timbre(3f, 0.45f, 0.6f)
        tremolo(28f, 0.85f)
        envelope(0.16f, 0.02f, 0.4f, 0f, 1f)
    }
    spawn(Fx.POP, 0f, 0.9f, 0.2f).breath.set(0f, 2500f, 0.3f, 0.12f, 0.9f)
    spawn(Fx.POP, 0f, 0.9f, -0.2f).breath.set(0f, 2500f, 0.3f, 0.12f, 0.9f)
}

/** Predator: a sharp snap, a click of noise on a short low knock. */
internal fun EffectPool.predator() {
    spawn(Fx.POP, 0f, 0.08f, 0f).breath.set(6000f, 300f, 0.8f, 0.004f, 0.08f)
    val v = spawn(Fx.THUD, 0f, 0.5f, 0f)
    v.tone.pitch(140f, 70f, 0.08f)
    v.tone.timbre(2f, 0.2f, 0.03f)
    v.tone.envelope(0.2f, 0.002f, 0.07f, 0f, 1f)
}

/** Angry: a hot swell with a rough edge, two tones a little apart so that they beat. */
internal fun EffectPool.angry() {
    val hz = noteHz(0)
    for (i in 0 until 2) {
        val detuned = Maths.shift(hz, if (i == 0) 0.14f else -0.14f)
        spawn(Fx.SWELL, 0f, 1.7f, (i * 2 - 1) * 0.35f).tone.apply {
            pitch(detuned, detuned, 1f)
            timbre(3f, 0.3f, 0.2f)
            tremolo(22f, 0.5f)
            envelope(0.13f, 0.25f, 0.35f, 0.3f, 0.5f)
        }
    }
}

/** Stunned or dizzy: a dull tone that wobbles and sags, for 1.5 s. */
internal fun EffectPool.stunned() {
    spawn(Fx.HUM, 0f, 1.5f, 0f).tone.apply {
        pitch(noteHz(0), noteHz(-2), 1.5f)
        timbre(2f, 0.08f, 0.15f)
        tremolo(5f, 0.6f)
        envelope(0.13f, 0.03f, 0.7f, 0f, 1f)
    }
}
