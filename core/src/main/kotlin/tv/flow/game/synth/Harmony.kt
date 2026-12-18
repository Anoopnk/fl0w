package tv.flow.game.synth

/** Scales and the four-chord progressions played over them. All arrays are shared, never copied. */
internal object Harmony {
    /** Band indexes: 0 major pentatonic, 1 Dorian, 2 minor pentatonic, 3 Phrygian, 4 the ending. */
    const val MAJOR_PENTATONIC = 0
    const val DORIAN = 1
    const val MINOR_PENTATONIC = 2
    const val PHRYGIAN = 3
    const val ENDING = 4
    private const val BANDS = 5

    /** Semitones above the root, one octave per row. */
    private val SCALES = arrayOf(
        intArrayOf(0, 2, 4, 7, 9),
        intArrayOf(0, 2, 3, 5, 7, 9, 10),
        intArrayOf(0, 3, 5, 7, 10),
        intArrayOf(0, 1, 3, 5, 7, 8, 10),
        intArrayOf(0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11),
    )

    /** Scale degrees of the three notes of each chord, lowest first. */
    private val CHORDS = arrayOf(
        arrayOf(intArrayOf(0, 2, 4), intArrayOf(3, 5, 7), intArrayOf(1, 3, 5), intArrayOf(2, 4, 6)),
        arrayOf(intArrayOf(0, 2, 4), intArrayOf(3, 5, 7), intArrayOf(4, 6, 8), intArrayOf(1, 3, 5)),
        arrayOf(intArrayOf(0, 2, 4), intArrayOf(3, 5, 7), intArrayOf(1, 3, 5), intArrayOf(2, 4, 6)),
        arrayOf(intArrayOf(0, 2, 4), intArrayOf(1, 3, 5), intArrayOf(4, 6, 8), intArrayOf(6, 8, 10)),
        arrayOf(intArrayOf(0, 4, 7), intArrayOf(5, 9, 12), intArrayOf(7, 11, 14), intArrayOf(0, 4, 7)),
    )

    const val CHORDS_PER_PROGRESSION = 4

    /** MIDI note of the root: A3 (57) at the first level, D2 (38) at level `maxDepth`. */
    fun rootNote(depth: Int, maxDepth: Int): Int {
        val last = if (maxDepth > 0) maxDepth else 1
        val d = depth.coerceIn(0, last)
        return Math.round(57f - 19f * d / last)
    }

    /** Which scale family a level belongs to: a quarter of the levels each, from the top. */
    fun band(depth: Int, maxDepth: Int): Int {
        val n = if (maxDepth > 0) maxDepth else 1
        return (depth * 4 / n).coerceIn(0, 3)
    }

    fun scale(band: Int): IntArray = SCALES[band.coerceIn(0, BANDS - 1)]

    /** Semitone offset from the root of a scale degree; degrees beyond the scale go up in octaves. */
    fun degreeToSemitones(scale: IntArray, degree: Int): Int {
        val size = scale.size
        return scale[Math.floorMod(degree, size)] + 12 * Math.floorDiv(degree, size)
    }

    /** The three notes of a chord, as scale degrees. */
    fun chord(band: Int, index: Int): IntArray =
        CHORDS[band.coerceIn(0, BANDS - 1)][Math.floorMod(index, CHORDS_PER_PROGRESSION)]
}
