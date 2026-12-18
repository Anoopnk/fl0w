package tv.flow.game.sim

/** Every campaign's levels and water colours. The level tables are in the `<Kind>Levels` files. */
object Campaigns {
    /** Playable creatures in unlock order. */
    val order: List<CreatureKind> = listOf(
        CreatureKind.SNAKE,
        CreatureKind.JELLYFISH,
        CreatureKind.MANTA,
        CreatureKind.ELECTRIC_EEL,
        CreatureKind.PREDATOR,
        CreatureKind.CREDIT_SNAKE,
    )

    /** The sixteen levels of a creature (seven for the credits), first level first. */
    fun levels(kind: CreatureKind): List<LevelSpec> = when (kind) {
        CreatureKind.SNAKE -> snakeLevels
        CreatureKind.JELLYFISH -> jellyfishLevels
        CreatureKind.MANTA -> mantaLevels
        CreatureKind.ELECTRIC_EEL -> electricEelLevels
        CreatureKind.PREDATOR -> predatorLevels
        CreatureKind.CREDIT_SNAKE -> creditSnakeLevels
        CreatureKind.PUFFERFISH, CreatureKind.FOOD_SPITTER -> emptyList()
    }

    /** ARGB water colour at the top of the first and of the last level of a campaign. */
    fun waterTop(kind: CreatureKind): Int = when (kind) {
        CreatureKind.JELLYFISH -> rgb(0xC9, 0x6A, 0x2A)
        CreatureKind.MANTA -> rgb(0x1F, 0x9C, 0x8A)
        CreatureKind.ELECTRIC_EEL -> rgb(0x6E, 0x7C, 0x20)
        CreatureKind.PREDATOR -> rgb(0x8A, 0x1F, 0x3A)
        CreatureKind.CREDIT_SNAKE -> rgb(0x0A, 0x14, 0x28)
        else -> rgb(0x1F, 0x6F, 0xB0)
    }

    fun waterBottom(kind: CreatureKind): Int = when (kind) {
        CreatureKind.JELLYFISH -> rgb(0x1A, 0x07, 0x08)
        CreatureKind.MANTA -> rgb(0x03, 0x14, 0x0F)
        CreatureKind.ELECTRIC_EEL -> rgb(0x0A, 0x0F, 0x03)
        CreatureKind.PREDATOR -> rgb(0x12, 0x02, 0x0A)
        CreatureKind.CREDIT_SNAKE -> rgb(0x02, 0x04, 0x0A)
        else -> rgb(0x03, 0x10, 0x1F)
    }

    /** ARGB water colour of the logo and pool planes. */
    val menuWater: Int = rgb(0x10, 0x3A, 0x5C)
}

private fun rgb(r: Int, g: Int, b: Int): Int = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
