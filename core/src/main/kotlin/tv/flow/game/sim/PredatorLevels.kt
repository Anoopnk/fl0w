package tv.flow.game.sim

import tv.flow.game.sim.CreatureKind.ELECTRIC_EEL
import tv.flow.game.sim.CreatureKind.FOOD_SPITTER
import tv.flow.game.sim.CreatureKind.JELLYFISH
import tv.flow.game.sim.CreatureKind.PREDATOR
import tv.flow.game.sim.CreatureKind.PUFFERFISH
import tv.flow.game.sim.CreatureKind.SNAKE

/**
 * The Predator's campaign, one line per level; the comment holds the guide's words for it.
 * Level 16 holds nothing but the complete ball: the guide's tiny Man O' Wars belong to the
 * expansion, which this port leaves out.
 */
internal val predatorLevels: List<LevelSpec> = listOf(
    LevelSpec(listOf(Group(SNAKE, Size.SMALL))), // 1: 1 small snake + food
    LevelSpec(listOf(Group(SNAKE, count = 2))), // 2: 2 snakes
    LevelSpec(listOf(Group(SNAKE, Size.SMALL, count = 3), Group(SNAKE, Size.MEDIUM))), // 3: 3 small + 1 medium snake
    LevelSpec(listOf(Group(SNAKE, Size.VERY_BIG, chases = true)), basicFood = 4), // 4: 1 very big snake (chases)
    LevelSpec(flowers = 4, basicFood = 6), // 5: flowers + food
    LevelSpec(listOf(Group(PUFFERFISH, count = 4), Group(ELECTRIC_EEL, count = 2))), // 6: 4 puffer fish + 2 eels
    LevelSpec(listOf(Group(ELECTRIC_EEL, count = 2))), // 7: 2 eels
    LevelSpec(listOf(Group(ELECTRIC_EEL, Size.BIG))), // 8: 1 big eel
    LevelSpec(listOf(Group(FOOD_SPITTER, count = 3), Group(JELLYFISH))), // 9: food-spitters + 1 jellyfish
    LevelSpec(listOf(Group(JELLYFISH, count = 6))), // 10: 6 jellyfish
    LevelSpec(listOf(Group(JELLYFISH, Size.LARGE, count = 2))), // 11: 2 large jellyfish
    LevelSpec(listOf(Group(JELLYFISH, Size.GIANT, chases = true)), basicFood = 4), // 12: 1 giant jellyfish
    LevelSpec(basicFood = 8), // 13: food
    LevelSpec(listOf(Group(PREDATOR, count = 6, chases = true)), basicFood = 4), // 14: predator swarm
    LevelSpec(listOf(Group(PREDATOR, Size.VERY_BIG, chases = true)), basicFood = 4), // 15: 1 very big predator
    LevelSpec(), // 16: complete ball
)
