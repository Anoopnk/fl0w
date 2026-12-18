package tv.flow.game.synth

import tv.flow.game.sim.GameState

/**
 * What the bed should sound like: which harmony, how loud, how bright. The engine moves towards
 * these targets smoothly; this class only decides them.
 */
internal class Scene {
    /** Campaign level, 0..`maxDepth`; 0 outside a campaign. */
    var depth: Int = 0
        private set
    /** Index of the last level; 0 outside a campaign. */
    var maxDepth: Int = 0
        private set
    var state: GameState = GameState.CONTROLS
        private set

    /** The harmony in use, and whether [set] changed it. */
    var band: Int = Harmony.MAJOR_PENTATONIC
        private set
    var root: Int = 57
        private set
    var harmonyChanged: Boolean = false

    /** Bed gain before the test hook, and the low-pass cut-off in hertz. */
    var gainTarget: Float = Maths.db(-6f)
        private set
    var cutoffTarget: Float = SURFACE_CUTOFF
        private set

    private var finaleT: Float = 0f
    private var finaleFromCutoff: Float = SURFACE_CUTOFF

    /** Takes a new scene; read [band], [root] and [harmonyChanged] afterwards. */
    fun set(newDepth: Int, newMaxDepth: Int, newState: GameState) {
        // Outside a campaign (logo, pool) there is no level: the first one's harmony is used.
        val levels = newMaxDepth.coerceAtLeast(0)
        val level = if (levels > 0) newDepth.coerceIn(0, levels) else 0
        val newBand = if (newState == GameState.COMPLETE) Harmony.ENDING else Harmony.band(level, levels)
        val newRoot = Harmony.rootNote(level, levels)
        harmonyChanged = newBand != band || newRoot != root
        band = newBand
        root = newRoot
        if (newState == GameState.COMPLETE && state != GameState.COMPLETE) {
            finaleT = 0f
            finaleFromCutoff = cutoffFor(depth, maxDepth)
        }
        depth = level
        maxDepth = levels
        state = newState
        updateTargets()
    }

    /** Lets `seconds` pass, for the crescendo of the ending. */
    fun advance(seconds: Float) {
        if (state == GameState.COMPLETE) {
            finaleT += seconds
            updateTargets()
        }
    }

    private fun updateTargets() {
        val cutoff = cutoffFor(depth, maxDepth)
        when (state) {
            GameState.CONTROLS, GameState.LOGO, GameState.POOL -> {
                gainTarget = Maths.db(-6f)
                cutoffTarget = cutoff
            }
            GameState.PLAY -> {
                gainTarget = 1f
                cutoffTarget = cutoff
            }
            GameState.PAUSE, GameState.HURT -> {
                gainTarget = Maths.db(-8f)
                cutoffTarget = cutoff / 3f
            }
            GameState.LEVEL_CHANGE -> {
                gainTarget = Maths.db(-10f)
                cutoffTarget = cutoff
            }
            GameState.COMPLETE -> {
                val u = Maths.unit(finaleT / FINALE_SECONDS)
                gainTarget = 1f + (Maths.db(4f) - 1f) * u
                cutoffTarget = finaleFromCutoff + (FINALE_CUTOFF - finaleFromCutoff) * u
            }
        }
    }

    /** 2400 Hz at the first level, 500 Hz at the last. */
    private fun cutoffFor(d: Int, n: Int): Float {
        val last = if (n > 0) n else 1
        val level = d.coerceIn(0, last)
        return SURFACE_CUTOFF - (SURFACE_CUTOFF - ABYSS_CUTOFF) * level / last
    }

    companion object {
        const val SURFACE_CUTOFF: Float = 2400f
        const val ABYSS_CUTOFF: Float = 500f
        const val FINALE_CUTOFF: Float = 6000f
        /** The `COMPLETE` state lasts four seconds; the crescendo fills them. */
        const val FINALE_SECONDS: Float = 4f
    }
}
