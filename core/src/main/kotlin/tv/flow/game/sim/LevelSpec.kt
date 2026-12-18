package tv.flow.game.sim

/** Computer creatures of one kind on a level. */
data class Group(
    val kind: CreatureKind,
    val size: Size = Size.NORMAL,
    val count: Int = 1,
    /** Hunts the player from anywhere on the level. */
    val chases: Boolean = false,
    /** Never bites, whatever its kind. */
    val harmless: Boolean = false,
)

data class LevelSpec(
    val groups: List<Group> = emptyList(),
    /** Basic food kept on the plane. */
    val basicFood: Int = 8,
    val evolutionFood: Int = 0,
    val flowers: Int = 0,
    /** Basic food swims away from creatures. */
    val fleeingFood: Boolean = false,
    /** Credit text lines, each with a CREDIT circle in front of it. */
    val creditLines: Int = 0,
)
