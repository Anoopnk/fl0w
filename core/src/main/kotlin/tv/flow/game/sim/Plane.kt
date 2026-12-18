package tv.flow.game.sim

class Egg(val kind: CreatureKind, var x: Float, var y: Float)

/** One plane of water. A campaign's level k lies at depth k; the pause plane lies half a level above its level. */
class Plane(
    val depth: Float,
    /** Campaign level index, or −1 for the logo, pool and pause planes. */
    val levelIndex: Int,
    val waterTop: Int,
    val waterBottom: Int,
) {
    /** Computer creatures; excludes the player. */
    val creatures: List<Organism> = ArrayList()
    val food: List<Food> = ArrayList()
    val eggs: List<Egg> = ArrayList()
    /** Number of credit text lines; their circles are food of type CREDIT, in line order. */
    var creditLines: Int = 0

    internal val creatureList: MutableList<Organism> get() = creatures as MutableList<Organism>
    internal val foodList: MutableList<Food> get() = food as MutableList<Food>
    internal val eggList: MutableList<Egg> get() = eggs as MutableList<Egg>

    /** The level's content once populated; null for the logo, pool and pause planes. */
    internal var spec: LevelSpec? = null
    internal var fleeingFood = false
    internal var populated = false
    /** True of the empty plane a creature retires to when the game pauses. */
    internal var isPause = false
    /** True while the plane is within one level of the camera. */
    internal var inView = false
    /** Time until the next piece of basic food is added. */
    internal var spawnTimer = 0f
}
