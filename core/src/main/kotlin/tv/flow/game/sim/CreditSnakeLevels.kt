package tv.flow.game.sim

import tv.flow.game.sim.CreatureKind.SNAKE

/** Two harmless tiny fish beside the credit text. */
private val creditFish = listOf(Group(SNAKE, Size.TINY, count = 2, harmless = true))

/** The credits: the Credit Snake swims down through 24 lines of text, four on each of levels 1 to 6. */
internal val creditSnakeLevels: List<LevelSpec> = listOf(
    LevelSpec(creditFish, basicFood = 0, creditLines = 4), // 1: four credit lines
    LevelSpec(creditFish, basicFood = 0, creditLines = 4), // 2: four credit lines
    LevelSpec(creditFish, basicFood = 0, creditLines = 4), // 3: four credit lines
    LevelSpec(creditFish, basicFood = 0, creditLines = 4), // 4: four credit lines
    LevelSpec(creditFish, basicFood = 0, creditLines = 4), // 5: four credit lines
    LevelSpec(creditFish, basicFood = 0, creditLines = 4), // 6: four credit lines
    LevelSpec(listOf(Group(SNAKE, Size.TINY, count = 3, harmless = true)), basicFood = 4), // 7: complete ball
)
