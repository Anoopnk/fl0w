package tv.flow.game.sim

/** What every creature kind is: shape, decorations, sizes and swimming speed. */
internal object Bestiary {
    private val CHAIN_SIZES = intArrayOf(4, 6, 10, 14, 20, 26, 32, 40, 48)
    private val MANTA_SIZES = intArrayOf(6, 8, 10, 12, 14, 16, 18, 20, 22)
    private val EEL_SIZES = intArrayOf(8, 12, 16, 20, 24, 28, 32, 40, 44)
    private val PREDATOR_SIZES = intArrayOf(6, 8, 12, 16, 22, 28, 34, 42, 50)
    private val CIRCLES = intArrayOf(1, 1, 2, 2, 3, 3, 4, 5, 6)

    private val CILIA = setOf(Decoration.CILIA)
    private val TENTACLES = setOf(Decoration.TENTACLES)
    private val WINGS = setOf(Decoration.WINGS)
    private val EEL = setOf(Decoration.SPOTS, Decoration.FINS)
    private val PREDATOR = setOf(Decoration.BARBS, Decoration.FINS)
    private val SPIKES = setOf(Decoration.SPIKES)
    private val FINS = setOf(Decoration.FINS)

    /** Cruising speed of a fresh creature, in the original's pixels per second. */
    fun baseSpeed(kind: CreatureKind): Float = when (kind) {
        CreatureKind.SNAKE, CreatureKind.CREDIT_SNAKE -> 40f
        CreatureKind.JELLYFISH -> 30f
        CreatureKind.MANTA -> 45f
        CreatureKind.ELECTRIC_EEL -> 42f
        CreatureKind.PREDATOR -> 46f
        CreatureKind.PUFFERFISH -> 20f
        CreatureKind.FOOD_SPITTER -> 35f
    }

    fun planOf(kind: CreatureKind): BodyPlan = when (kind) {
        CreatureKind.JELLYFISH -> BodyPlan.JELLY
        CreatureKind.MANTA -> BodyPlan.MANTA
        CreatureKind.PUFFERFISH -> BodyPlan.PUFFER
        else -> BodyPlan.CHAIN
    }

    fun decorationsOf(kind: CreatureKind): Set<Decoration> = when (kind) {
        CreatureKind.SNAKE, CreatureKind.CREDIT_SNAKE -> CILIA
        CreatureKind.JELLYFISH -> TENTACLES
        CreatureKind.MANTA -> WINGS
        CreatureKind.ELECTRIC_EEL -> EEL
        CreatureKind.PREDATOR -> PREDATOR
        CreatureKind.PUFFERFISH -> SPIKES
        CreatureKind.FOOD_SPITTER -> FINS
    }

    /** Radius of the last body segment as a fraction of the first body segment's. */
    fun taperOf(kind: CreatureKind): Float = when (kind) {
        CreatureKind.SNAKE, CreatureKind.CREDIT_SNAKE -> 0.75f
        CreatureKind.JELLYFISH -> 0.15f
        CreatureKind.MANTA -> 0.25f
        CreatureKind.ELECTRIC_EEL, CreatureKind.FOOD_SPITTER -> 0.5f
        CreatureKind.PREDATOR -> 0.7f
        CreatureKind.PUFFERFISH -> 0.8f
    }

    /** Head radius as a multiple of a body segment's. */
    fun headFactor(kind: CreatureKind): Float = if (kind == CreatureKind.JELLYFISH) 1.8f else 1f

    /** Segments, head included, of a computer creature of that size. */
    fun segmentsOf(kind: CreatureKind, size: Size): Int = when (kind) {
        CreatureKind.SNAKE, CreatureKind.CREDIT_SNAKE -> CHAIN_SIZES[size.ordinal]
        CreatureKind.JELLYFISH -> 9
        CreatureKind.MANTA -> MANTA_SIZES[size.ordinal]
        CreatureKind.ELECTRIC_EEL -> EEL_SIZES[size.ordinal]
        CreatureKind.PREDATOR -> PREDATOR_SIZES[size.ordinal]
        CreatureKind.PUFFERFISH -> 2
        CreatureKind.FOOD_SPITTER -> 4
    }

    /** Lit circles a computer creature of that size starts with. */
    fun circlesOf(size: Size): Int = CIRCLES[size.ordinal]

    /** Most health circles a kind can have. */
    fun circleCap(kind: CreatureKind): Int = when (kind) {
        CreatureKind.MANTA -> Tuning.MANTA_CIRCLE_CAP
        CreatureKind.CREDIT_SNAKE -> 0
        else -> Tuning.CIRCLE_CAP
    }

    /** The two kinds that swim faster while the ability button is held. */
    fun isBooster(kind: CreatureKind): Boolean =
        kind == CreatureKind.SNAKE || kind == CreatureKind.CREDIT_SNAKE

    /** Kinds that never bite anything. */
    fun neverBites(kind: CreatureKind): Boolean =
        kind == CreatureKind.PUFFERFISH || kind == CreatureKind.FOOD_SPITTER
}
