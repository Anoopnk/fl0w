package tv.flow.game.sim

import tv.flow.game.sim.CreatureKind.JELLYFISH
import tv.flow.game.sim.CreatureKind.MANTA
import tv.flow.game.sim.CreatureKind.PUFFERFISH
import tv.flow.game.sim.CreatureKind.SNAKE

/**
 * The Jelly Fish's campaign, one line per level; the comment holds the guide's words for it.
 * The six-circle fish of level 15 is not in this game; an extra-large snake stands in.
 */
internal val jellyfishLevels: List<LevelSpec> = listOf(
    LevelSpec(evolutionFood = 2, basicFood = 4), // 1: evolution food + few basic
    LevelSpec(listOf(Group(JELLYFISH, count = 3))), // 2: 3 jellyfish
    LevelSpec(listOf(Group(SNAKE, Size.SMALL, count = 2), Group(SNAKE, Size.LARGE))), // 3: 2 small + 1 large snake
    LevelSpec(evolutionFood = 3, basicFood = 3), // 4: evolution food
    LevelSpec(listOf(Group(PUFFERFISH, count = 3))), // 5: 3 puffer fish
    LevelSpec(basicFood = 14), // 6: rich food
    LevelSpec(listOf(Group(MANTA, count = 4))), // 7: several mantas
    LevelSpec(listOf(Group(SNAKE, Size.SMALL, count = 4, chases = true))), // 8: small fast snakes
    LevelSpec(basicFood = 14), // 9: rich food
    LevelSpec(listOf(Group(PUFFERFISH, count = 7), Group(SNAKE))), // 10: ~7 puffer fish + 1 snake
    LevelSpec(listOf(Group(SNAKE, Size.SMALL, count = 6, chases = true)), basicFood = 4), // 11: swarm of small snakes
    LevelSpec(flowers = 3), // 12: food + flowers
    LevelSpec(listOf(Group(MANTA, count = 6))), // 13: food + ~6 mantas
    LevelSpec(basicFood = 14), // 14: rich food
    LevelSpec(listOf(Group(SNAKE, Size.EXTRA_LARGE, chases = true)), basicFood = 4), // 15: 1 six-circle fish
    LevelSpec(listOf(Group(MANTA, Size.TINY, count = 6, harmless = true))), // 16: 6 tiny mantas
)
