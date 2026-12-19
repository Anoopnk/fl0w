package tv.flow.game.gl.scene

import tv.flow.game.sim.CreatureKind
import tv.flow.game.sim.GameEvent

/** Feeds the gameplay events to the effects; call before `draw` for the same step. */
internal fun Particles.onEvents(events: List<GameEvent>) {
    for (i in events.indices) {
        val event = events[i]
        when (event) {
            is GameEvent.GameStart -> {
                reset()
                ring(event.x, event.y, 0.8f, 160f, 0)
            }
            is GameEvent.Eat -> {
                burst(event.x, event.y, 6, 170f, 9f, 0, 0.5f)
                ring(event.x, event.y, 0.4f, 70f, 0)
            }
            is GameEvent.Evolve -> evolveAge = 0f
            is GameEvent.Grow -> ring(event.x, event.y, 0.6f, 90f, 0)
            is GameEvent.CircleTaken -> {
                burst(event.x, event.y, 4, 200f, 10f, 0, 0.4f)
                ring(event.x, event.y, 0.5f, 80f, 3)
            }
            // the wash of a lost circle and of a defeat is the engine's
            is GameEvent.CircleLost -> Unit
            is GameEvent.CreatureDeath -> {
                val size = if (event.big) 2f else 1f
                burst(event.x, event.y, (14f * size).toInt(), 200f * size, 10f, 0, 0.9f)
                ring(event.x, event.y, 0.8f, 150f * size, 0)
            }
            is GameEvent.PlayerDefeated -> Unit
            is GameEvent.Dive -> travel(true)
            is GameEvent.Rise -> travel(false)
            is GameEvent.Ability -> startAbility(event.kind, event.x, event.y)
            is GameEvent.Angry -> ring(event.x, event.y, 0.8f, 220f, 1)
            is GameEvent.Stunned -> stunAge = 0f
            is GameEvent.CampaignComplete -> Unit
            is GameEvent.Hatch -> {
                val tint = 8 + minOf(event.kind.ordinal, 4)
                burst(event.x, event.y, 14, 200f, 10f, tint, 0.8f)
                ring(event.x, event.y, 0.7f, 170f, tint)
            }
        }
    }
}

/** By creature: bubbles, swirl arcs, red streaks, a ring with sparks, a line to the lunge target. */
private fun Particles.startAbility(kind: CreatureKind, x: Float, y: Float) {
    when (kind) {
        CreatureKind.JELLYFISH -> swirlAge = 0f
        CreatureKind.MANTA -> streakRun = 1f
        CreatureKind.ELECTRIC_EEL -> {
            ring(x, y, 0.5f, 110f, 0)
            burst(x, y, 10, 160f, 7f, 4, 0.6f)
        }
        CreatureKind.PREDATOR -> lungeAge = 0f
        else -> bubbleRun = 0.8f
    }
}
