package tv.flow.game.synth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** The harmony rules of the plan: root and scale by level, the chords built on the scale. */
class HarmonyTest {
    @Test
    fun theRootFallsFromA3AtTheFirstLevelToD2AtTheLast() {
        assertEquals(57, Harmony.rootNote(0, 15))
        assertEquals(51, Harmony.rootNote(2, 6))
        assertEquals(48, Harmony.rootNote(7, 15))
        assertEquals(38, Harmony.rootNote(15, 15))
        assertEquals(38, Harmony.rootNote(6, 6))
    }

    @Test
    fun levelsOutsideTheCampaignCountAsTheFirstOrTheLast() {
        assertEquals(57, Harmony.rootNote(-1, 0))
        assertEquals(57, Harmony.rootNote(0, 0))
        assertEquals(57, Harmony.rootNote(-5, 15))
        assertEquals(38, Harmony.rootNote(20, 15))
        assertEquals(Harmony.MAJOR_PENTATONIC, Harmony.band(-1, 0))
        assertEquals(Harmony.MAJOR_PENTATONIC, Harmony.band(-3, 15))
        assertEquals(Harmony.PHRYGIAN, Harmony.band(40, 15))
    }

    @Test
    fun eachQuarterOfTheLevelsHasItsOwnScale() {
        val expected = intArrayOf(0, 0, 0, 0, 1, 1, 1, 1, 2, 2, 2, 2, 3, 3, 3, 3)
        for (depth in 0..15) assertEquals("level $depth", expected[depth], Harmony.band(depth, 15))
        val credits = intArrayOf(0, 0, 1, 2, 2, 3, 3)
        for (depth in 0..6) assertEquals("credits level $depth", credits[depth], Harmony.band(depth, 6))
    }

    @Test
    fun theScalesAreTheNamedOnes() {
        assertEquals(5, Harmony.scale(Harmony.MAJOR_PENTATONIC).size)
        assertEquals(7, Harmony.scale(Harmony.DORIAN).size)
        assertEquals(5, Harmony.scale(Harmony.MINOR_PENTATONIC).size)
        assertEquals(7, Harmony.scale(Harmony.PHRYGIAN).size)
        for (band in 0..4) {
            val scale = Harmony.scale(band)
            assertEquals(0, scale[0])
            for (i in 1 until scale.size) assertTrue("band $band rises", scale[i] > scale[i - 1])
        }
        // A band that does not exist falls back to the nearest one instead of throwing.
        assertEquals(12, Harmony.scale(9).size)
        assertEquals(5, Harmony.scale(-2).size)
    }

    @Test
    fun degreesClimbThroughOctavesInBothDirections() {
        val pentatonic = Harmony.scale(Harmony.MAJOR_PENTATONIC)
        assertEquals(0, Harmony.degreeToSemitones(pentatonic, 0))
        assertEquals(9, Harmony.degreeToSemitones(pentatonic, 4))
        assertEquals(12, Harmony.degreeToSemitones(pentatonic, 5))
        assertEquals(14, Harmony.degreeToSemitones(pentatonic, 6))
        assertEquals(-3, Harmony.degreeToSemitones(pentatonic, -1))
        assertEquals(-12, Harmony.degreeToSemitones(pentatonic, -5))
        val dorian = Harmony.scale(Harmony.DORIAN)
        assertEquals(12, Harmony.degreeToSemitones(dorian, 7))
        assertEquals(14, Harmony.degreeToSemitones(dorian, 8))
    }

    @Test
    fun everyBandHasFourChordsOfThreeRisingNotes() {
        for (band in 0..4) {
            for (index in 0 until Harmony.CHORDS_PER_PROGRESSION) {
                val chord = Harmony.chord(band, index)
                assertEquals(3, chord.size)
                assertTrue(chord[0] < chord[1] && chord[1] < chord[2])
            }
            assertSame(Harmony.chord(band, 0), Harmony.chord(band, 4))
            assertSame(Harmony.chord(band, 3), Harmony.chord(band, -1))
        }
    }
}
