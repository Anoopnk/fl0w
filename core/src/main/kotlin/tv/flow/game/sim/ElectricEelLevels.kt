package tv.flow.game.sim

import tv.flow.game.sim.CreatureKind.ELECTRIC_EEL
import tv.flow.game.sim.CreatureKind.FOOD_SPITTER
import tv.flow.game.sim.CreatureKind.JELLYFISH
import tv.flow.game.sim.CreatureKind.PREDATOR
import tv.flow.game.sim.CreatureKind.SNAKE

/** The Electric Eel's campaign, one line per level; the comment holds the guide's words for it. */
internal val electricEelLevels: List<LevelSpec> = listOf(
    LevelSpec(basicFood = 4), // 1: little food
    LevelSpec(listOf(Group(SNAKE), Group(JELLYFISH))), // 2: 1 snake + 1 jellyfish
    LevelSpec(listOf(Group(SNAKE, count = 2), Group(ELECTRIC_EEL))), // 3: 2 snakes + 1 eel
    LevelSpec(listOf(Group(JELLYFISH, count = 2))), // 4: 2 jellyfish
    LevelSpec(listOf(Group(FOOD_SPITTER, count = 3))), // 5: food-spitting fish
    LevelSpec(listOf(Group(SNAKE, count = 5, chases = true))), // 6: ~5 fast snakes
    LevelSpec(listOf(Group(JELLYFISH, count = 4))), // 7: 4 jellyfish
    LevelSpec(listOf(Group(SNAKE, chases = true), Group(FOOD_SPITTER))), // 8: 1 fast snake + food-spitter
    LevelSpec(listOf(Group(PREDATOR, count = 2))), // 9: 2 predators
    LevelSpec(basicFood = 8), // 10: food
    LevelSpec(listOf(Group(PREDATOR, Size.SMALL, count = 6, chases = true)), basicFood = 4), // 11: swarm of small predators
    LevelSpec(listOf(Group(SNAKE, count = 2, chases = true))), // 12: 2 fast snakes
    LevelSpec(listOf(Group(SNAKE, Size.VERY_BIG, chases = true)), basicFood = 4), // 13: 1 very large snake
    LevelSpec(listOf(Group(FOOD_SPITTER, count = 4))), // 14: food-spitters
    LevelSpec(listOf(Group(PREDATOR, Size.BIG), Group(PREDATOR, count = 6, chases = true)), basicFood = 4), // 15: big predator + swarm
    LevelSpec(listOf(Group(PREDATOR, Size.TINY, count = 6, harmless = true))), // 16: 6 tiny predators
)
