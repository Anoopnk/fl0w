package tv.flow.game.sim

import tv.flow.game.sim.CreatureKind.JELLYFISH
import tv.flow.game.sim.CreatureKind.PREDATOR
import tv.flow.game.sim.CreatureKind.SNAKE

/** The Snake's campaign, one line per level; the comment holds the guide's words for it. */
internal val snakeLevels: List<LevelSpec> = listOf(
    LevelSpec(basicFood = 10), // 1: food only
    LevelSpec(listOf(Group(SNAKE, Size.SMALL, count = 2))), // 2: 2 small snakes
    LevelSpec(listOf(Group(SNAKE, Size.LARGE))), // 3: 1 longer snake
    LevelSpec(listOf(Group(JELLYFISH, count = 4))), // 4: several jellyfish
    LevelSpec(basicFood = 10), // 5: mixed food
    LevelSpec(listOf(Group(JELLYFISH, Size.LARGE))), // 6: 1 large jellyfish
    LevelSpec(listOf(Group(SNAKE, Size.SMALL, count = 2), Group(SNAKE, Size.LARGE))), // 7: 2 small + 1 large snake
    LevelSpec(flowers = 4, basicFood = 6), // 8: flowers + food
    LevelSpec(listOf(Group(JELLYFISH, count = 4)), flowers = 4), // 9: several jellyfish + flowers
    LevelSpec(basicFood = 14), // 10: rich food
    LevelSpec(listOf(Group(SNAKE, Size.EXTRA_LARGE, chases = true)), basicFood = 4), // 11: 1 extra-large snake
    LevelSpec(basicFood = 10, fleeingFood = true), // 12: fleeing food
    LevelSpec(listOf(Group(PREDATOR, Size.LARGE, count = 3, chases = true)), basicFood = 4), // 13: 3 predators
    LevelSpec(basicFood = 14), // 14: rich food
    LevelSpec(listOf(Group(PREDATOR, Size.EXTRA_LARGE, chases = true)), basicFood = 4), // 15: 1 extra-large predator
    LevelSpec(listOf(Group(JELLYFISH, Size.TINY, count = 4, harmless = true))), // 16: 4 tiny jellyfish
)
