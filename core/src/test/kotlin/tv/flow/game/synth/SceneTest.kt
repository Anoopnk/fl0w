package tv.flow.game.synth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import tv.flow.game.sim.GameState

/** What the bed should sound like in each state: the "tone by state" and "tone by depth" rules. */
class SceneTest {
    private val scene = Scene()

    private fun assertGain(expected: Float) = assertEquals(expected, scene.gainTarget, 1e-4f)

    private fun assertCutoff(expected: Float) = assertEquals(expected, scene.cutoffTarget, 1e-3f)

    @Test
    fun beforeAnySceneItIsQuietAndBright() {
        assertEquals(GameState.CONTROLS, scene.state)
        assertGain(Maths.db(-6f))
        assertCutoff(2400f)
        assertEquals(Harmony.MAJOR_PENTATONIC, scene.band)
        assertEquals(57, scene.root)
    }

    @Test
    fun theCutoffFallsFrom2400HzAtTheFirstLevelTo500HzAtTheLast() {
        scene.set(0, 15, GameState.PLAY)
        assertCutoff(2400f)
        scene.set(7, 15, GameState.PLAY)
        assertCutoff(1513.333f)
        scene.set(15, 15, GameState.PLAY)
        assertCutoff(500f)
        assertEquals(38, scene.root)
        assertEquals(Harmony.PHRYGIAN, scene.band)
        assertTrue(scene.harmonyChanged)
    }

    @Test
    fun outsideACampaignTheFirstLevelIsUsed() {
        scene.set(15, 15, GameState.PLAY)
        scene.set(-1, 0, GameState.POOL)
        assertCutoff(2400f)
        assertEquals(57, scene.root)
        assertEquals(Harmony.MAJOR_PENTATONIC, scene.band)
        assertTrue(scene.harmonyChanged)
        // A level number without levels counts for nothing either.
        scene.set(7, 0, GameState.PLAY)
        assertCutoff(2400f)
        assertEquals(57, scene.root)
        assertEquals(0, scene.depth)
        assertFalse(scene.harmonyChanged)
    }

    @Test
    fun menusAreSixDecibelsDown() {
        scene.set(15, 15, GameState.PLAY)
        for (state in listOf(GameState.CONTROLS, GameState.LOGO, GameState.POOL)) {
            scene.set(15, 15, state)
            assertGain(Maths.db(-6f))
            assertCutoff(500f)
            assertFalse(scene.harmonyChanged)
        }
    }

    @Test
    fun playIsFullAndAPauseOrAHurtIsEightDownAndDark() {
        scene.set(15, 15, GameState.PLAY)
        assertGain(1f)
        assertCutoff(500f)
        for (state in listOf(GameState.PAUSE, GameState.HURT)) {
            scene.set(15, 15, state)
            assertGain(Maths.db(-8f))
            assertCutoff(500f / 3f)
        }
    }

    @Test
    fun aLevelChangeDucksTheBedTenDecibels() {
        scene.set(15, 15, GameState.PLAY)
        scene.set(15, 15, GameState.LEVEL_CHANGE)
        assertGain(Maths.db(-10f))
        assertCutoff(500f)
    }

    @Test
    fun theHarmonyChangesOnlyWhenRootOrScaleChange() {
        scene.set(0, 15, GameState.PLAY)
        assertFalse(scene.harmonyChanged)
        scene.set(0, 15, GameState.PAUSE)
        assertFalse(scene.harmonyChanged)
        scene.set(1, 15, GameState.PLAY)
        assertTrue(scene.harmonyChanged)
        assertEquals(56, scene.root)
    }

    @Test
    fun theEndingIsAFourSecondCrescendoInAMajorHarmony() {
        scene.set(15, 15, GameState.PLAY)
        scene.set(15, 15, GameState.COMPLETE)
        assertGain(1f)
        assertCutoff(500f)
        assertEquals(Harmony.ENDING, scene.band)
        assertEquals(38, scene.root)
        assertTrue(scene.harmonyChanged)
        scene.advance(2f)
        assertGain(1f + (Maths.db(4f) - 1f) * 0.5f)
        assertCutoff(3250f)
        scene.advance(2f)
        assertGain(Maths.db(4f))
        assertCutoff(6000f)
        scene.advance(6f)
        assertGain(Maths.db(4f))
        assertCutoff(6000f)
    }

    @Test
    fun timeOnlyPassesDuringTheEnding() {
        scene.set(0, 15, GameState.PLAY)
        scene.advance(3f)
        assertGain(1f)
        assertCutoff(2400f)
    }
}
