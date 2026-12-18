package tv.flow.game.sim

/** A species. The first five and the last are playable, in unlock order. */
enum class CreatureKind { SNAKE, JELLYFISH, MANTA, ELECTRIC_EEL, PREDATOR, PUFFERFISH, FOOD_SPITTER, CREDIT_SNAKE }

enum class FoodType { BASIC, EVOLUTION, FLOWER, RED, BLUE, BALL, CREDIT }

/** White is normal. Blue: just bitten. Red: angry, after a flower. Yellow: stunned or dizzy. */
enum class Status { NORMAL, HURT, ANGRY, STUNNED }

enum class GameState { CONTROLS, LOGO, POOL, PLAY, LEVEL_CHANGE, HURT, COMPLETE, PAUSE }

enum class BodyPlan { CHAIN, JELLY, MANTA, PUFFER }
enum class Decoration { CILIA, FLAGELLUM, FINS, WINGS, SPOTS, TENTACLES, BARBS, SPIKES }
enum class Size(val scale: Float) {
    TINY(0.45f), SMALL(0.7f), NORMAL(1f), MEDIUM(1.25f), LARGE(1.5f),
    BIG(1.9f), VERY_BIG(2.4f), GIANT(3f), EXTRA_LARGE(3.6f)
}

sealed class GameEvent {
    abstract val x: Float
    abstract val y: Float

    /** The player swallowed food. `dots` is its nutrition, 0 for special food. */
    data class Eat(override val x: Float, override val y: Float, val food: FoodType, val dots: Int) : GameEvent()
    /** The player gained a health circle or an evolution stage. */
    data class Evolve(override val x: Float, override val y: Float) : GameEvent()
    /** The player grew a new segment. */
    data class Grow(override val x: Float, override val y: Float) : GameEvent()
    /** The player bit a health circle off another creature. */
    data class CircleTaken(override val x: Float, override val y: Float) : GameEvent()
    /** The player lost a health circle. */
    data class CircleLost(override val x: Float, override val y: Float) : GameEvent()
    /** A creature died and broke into food; `big` for a large one. */
    data class CreatureDeath(override val x: Float, override val y: Float, val big: Boolean) : GameEvent()
    /** The player lost its last circle and retreats one level up. */
    data class PlayerDefeated(override val x: Float, override val y: Float) : GameEvent()
    /** The camera moves between planes. Depths are level indices; −1 for the logo and pool. */
    data class Dive(override val x: Float, override val y: Float, val fromDepth: Int, val toDepth: Int) : GameEvent()
    data class Rise(override val x: Float, override val y: Float, val fromDepth: Int, val toDepth: Int) : GameEvent()
    /** The player used its creature's ability. */
    data class Ability(override val x: Float, override val y: Float, val kind: CreatureKind) : GameEvent()
    /** The player ate a flower and turned angry. */
    data class Angry(override val x: Float, override val y: Float) : GameEvent()
    /** The player became stunned or dizzy. */
    data class Stunned(override val x: Float, override val y: Float) : GameEvent()
    /** The player ate the game-complete ball: the campaign is finished. */
    data class CampaignComplete(override val x: Float, override val y: Float) : GameEvent()
    /** The player ate an egg in the selection pool and hatched that creature. */
    data class Hatch(override val x: Float, override val y: Float, val kind: CreatureKind) : GameEvent()
    /** The player left the selection pool for the first level. */
    data class GameStart(override val x: Float, override val y: Float, val kind: CreatureKind) : GameEvent()
}
