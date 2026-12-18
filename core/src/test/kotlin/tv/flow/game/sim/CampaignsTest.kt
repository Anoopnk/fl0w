package tv.flow.game.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CampaignsTest {
    private val playable = listOf(
        CreatureKind.SNAKE,
        CreatureKind.JELLYFISH,
        CreatureKind.MANTA,
        CreatureKind.ELECTRIC_EEL,
        CreatureKind.PREDATOR,
    )

    @Test
    fun orderIsTheUnlockOrder() {
        assertEquals(
            listOf(
                CreatureKind.SNAKE,
                CreatureKind.JELLYFISH,
                CreatureKind.MANTA,
                CreatureKind.ELECTRIC_EEL,
                CreatureKind.PREDATOR,
                CreatureKind.CREDIT_SNAKE,
            ),
            Campaigns.order,
        )
    }

    @Test
    fun everyCampaignHasItsNumberOfLevels() {
        for (kind in playable) assertEquals(kind.name, 16, Campaigns.levels(kind).size)
        assertEquals(7, Campaigns.levels(CreatureKind.CREDIT_SNAKE).size)
    }

    @Test
    fun everyGroupHoldsCreaturesOfAComputerKind() {
        for (kind in Campaigns.order) {
            for (level in Campaigns.levels(kind)) {
                for (group in level.groups) {
                    assertTrue(group.toString(), group.count >= 1)
                    assertFalse(group.toString(), group.kind == CreatureKind.CREDIT_SNAKE)
                }
            }
        }
    }

    @Test
    fun theLastLevelOfEveryCampaignIsHarmless() {
        for (kind in Campaigns.order) {
            for (group in Campaigns.levels(kind).last().groups) {
                assertTrue(group.toString(), group.harmless)
                assertFalse(group.toString(), group.chases)
                assertEquals(group.toString(), Size.TINY, group.size)
            }
        }
    }

    @Test
    fun beforeLevelElevenOnlyFastOrChasingGroupsChase() {
        // "(chases)": level 4 of the Predator, level 6 of the Manta. "fast": level 6 of the
        // Electric Eel, level 8 of the Jelly Fish and of the Electric Eel.
        val listed = setOf(
            CreatureKind.PREDATOR to 3,
            CreatureKind.MANTA to 5,
            CreatureKind.ELECTRIC_EEL to 5,
            CreatureKind.JELLYFISH to 7,
            CreatureKind.ELECTRIC_EEL to 7,
        )
        for (kind in playable) {
            Campaigns.levels(kind).take(10).forEachIndexed { index, level ->
                val chases = level.groups.any { it.chases }
                assertEquals("$kind level ${index + 1}", (kind to index) in listed, chases)
            }
        }
    }

    @Test
    fun theBossesOfTheSnakeCampaignHuntThePlayer() {
        val levels = Campaigns.levels(CreatureKind.SNAKE)
        assertTrue(huntsInSize(levels[10], Size.EXTRA_LARGE))
        assertTrue(huntsInSize(levels[12], Size.LARGE))
        assertTrue(huntsInSize(levels[14], Size.EXTRA_LARGE))
    }

    @Test
    fun everyVeryLargeCreatureHuntsThePlayerOnALevelOfFourFood() {
        for (kind in playable) {
            for (level in Campaigns.levels(kind).dropLast(1)) {
                for (group in level.groups) {
                    if (group.size.scale >= Size.VERY_BIG.scale) {
                        assertTrue(group.toString(), group.chases)
                        assertEquals(group.toString(), 4, level.basicFood)
                    }
                }
            }
        }
    }

    @Test
    fun noCountIsNegativeAndBasicFoodStaysWithinFourteen() {
        for (kind in Campaigns.order) {
            for (level in Campaigns.levels(kind)) {
                assertTrue(level.basicFood in 0..14)
                assertTrue(level.evolutionFood >= 0)
                assertTrue(level.flowers >= 0)
                assertTrue(level.creditLines >= 0)
                for (group in level.groups) assertTrue(group.toString(), group.count >= 1)
            }
        }
    }

    @Test
    fun theCreditsHoldTwentyFourLinesInSixLevelsOfFour() {
        val levels = Campaigns.levels(CreatureKind.CREDIT_SNAKE)
        assertEquals(24, levels.sumOf { it.creditLines })
        assertEquals(listOf(4, 4, 4, 4, 4, 4, 0), levels.map { it.creditLines })
        assertEquals(listOf(0, 0, 0, 0, 0, 0, 4), levels.map { it.basicFood })
        assertEquals(listOf(2, 2, 2, 2, 2, 2, 3), levels.map { it.groups.single().count })
    }

    @Test
    fun everyColourIsOpaqueAndTheWaterDarkensWithDepth() {
        assertEquals(255, Campaigns.menuWater ushr 24)
        for (kind in Campaigns.order) {
            val top = Campaigns.waterTop(kind)
            val bottom = Campaigns.waterBottom(kind)
            assertEquals(kind.name, 255, top ushr 24)
            assertEquals(kind.name, 255, bottom ushr 24)
            assertTrue(kind.name, brightness(bottom) < brightness(top))
        }
    }

    @Test
    fun theColoursAreThePlannedOnes() {
        val planned = mapOf(
            CreatureKind.SNAKE to (0x1F6FB0 to 0x03101F),
            CreatureKind.JELLYFISH to (0xC96A2A to 0x1A0708),
            CreatureKind.MANTA to (0x1F9C8A to 0x03140F),
            CreatureKind.ELECTRIC_EEL to (0x6E7C20 to 0x0A0F03),
            CreatureKind.PREDATOR to (0x8A1F3A to 0x12020A),
            CreatureKind.CREDIT_SNAKE to (0x0A1428 to 0x02040A),
        )
        for ((kind, colours) in planned) {
            assertEquals(kind.name, colours.first, Campaigns.waterTop(kind) and 0xFFFFFF)
            assertEquals(kind.name, colours.second, Campaigns.waterBottom(kind) and 0xFFFFFF)
        }
        assertEquals(0x103A5C, Campaigns.menuWater and 0xFFFFFF)
    }

    @Test
    fun theKindsWithoutAPaletteHaveNoCampaignAndSwimInSnakeWater() {
        for (kind in listOf(CreatureKind.PUFFERFISH, CreatureKind.FOOD_SPITTER)) {
            assertFalse(kind.name, kind in Campaigns.order)
            assertTrue(kind.name, Campaigns.levels(kind).isEmpty())
            assertEquals(Campaigns.waterTop(CreatureKind.SNAKE), Campaigns.waterTop(kind))
            assertEquals(Campaigns.waterBottom(CreatureKind.SNAKE), Campaigns.waterBottom(kind))
        }
    }

    /** True when a hunting group of this size or a larger one lives on the level. */
    private fun huntsInSize(level: LevelSpec, atLeast: Size): Boolean =
        level.groups.any { it.chases && it.size.scale >= atLeast.scale }

    private fun brightness(colour: Int): Int =
        ((colour ushr 16) and 0xFF) + ((colour ushr 8) and 0xFF) + (colour and 0xFF)
}
