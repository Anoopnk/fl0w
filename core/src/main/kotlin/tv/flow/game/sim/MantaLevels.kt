package tv.flow.game.sim

import tv.flow.game.sim.CreatureKind.ELECTRIC_EEL
import tv.flow.game.sim.CreatureKind.FOOD_SPITTER
import tv.flow.game.sim.CreatureKind.JELLYFISH
import tv.flow.game.sim.CreatureKind.MANTA
import tv.flow.game.sim.CreatureKind.PUFFERFISH
import tv.flow.game.sim.CreatureKind.SNAKE

/** The Manta's campaign, one line per level; the comment holds the guide's words for it. */
internal val mantaLevels: List<LevelSpec> = listOf(
    LevelSpec(basicFood = 4), // 1: little food
    LevelSpec(listOf(Group(MANTA, count = 5))), // 2: 5 mantas
    LevelSpec(listOf(Group(SNAKE, Size.LARGE, count = 2))), // 3: 2 large snakes
    LevelSpec(evolutionFood = 2), // 4: food + evolution food
    LevelSpec(listOf(Group(ELECTRIC_EEL, count = 6))), // 5: 5-6 eels
    LevelSpec(listOf(Group(SNAKE, Size.GIANT, chases = true)), basicFood = 4), // 6: 1 giant snake (chases)
    LevelSpec(basicFood = 8), // 7: food
    LevelSpec(listOf(Group(ELECTRIC_EEL), Group(PUFFERFISH, count = 2))), // 8: 1 eel + puffer fish
    LevelSpec(listOf(Group(JELLYFISH, count = 5))), // 9: ~5 jellyfish
    LevelSpec(listOf(Group(FOOD_SPITTER, count = 3))), // 10: 3 food-spitters
    LevelSpec(listOf(Group(SNAKE, count = 6, chases = true)), basicFood = 4), // 11: swarm of angry snakes
    LevelSpec(listOf(Group(ELECTRIC_EEL, Size.LARGE, count = 2))), // 12: 2 large eels
    LevelSpec(listOf(Group(MANTA, Size.MEDIUM, count = 4), Group(MANTA, Size.LARGE, count = 2))), // 13: 4 medium + 2 large mantas
    LevelSpec(flowers = 3), // 14: food + flowers
    LevelSpec(listOf(Group(SNAKE, Size.VERY_BIG, count = 2, chases = true)), basicFood = 4), // 15: 2 very big snakes
    LevelSpec(listOf(Group(ELECTRIC_EEL, Size.TINY, count = 3, harmless = true))), // 16: ~3 tiny eels
)
