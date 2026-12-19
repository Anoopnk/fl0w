package tv.flow.game.gl

import tv.flow.game.sim.Campaigns
import tv.flow.game.sim.Game
import tv.flow.game.sim.GameEvent
import tv.flow.game.sim.GameState
import tv.flow.game.sim.Status
import tv.flow.game.sim.Tuning
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** The strength of the light shafts on the first level of a campaign. */
private const val SHAFT_STRENGTH = 0.5f

/** The levels on which there is shimmer: from the first to the fourth. */
private const val LIT_LEVELS = 4f

private const val BLUE_FLASH = 0x0B3350
private const val DARK_FLASH = 0x02060A

/** How long the black fade of a new screen takes, in seconds. */
private const val FADE_SECONDS = 0.5f

/**
 * What the frame shows besides the scene: the colour and the light of the water, and the washes
 * over everything. Read and written on the GL thread only.
 */
internal class FrameState {
    /** The colour of the water in this frame, opaque ARGB. */
    var water: Int = Campaigns.menuWater
        private set

    /** Strength of the caustic shimmer, 0..1, and of the light shafts, 0..0.5. */
    var shimmer = 1f
        private set
    var shafts = SHAFT_STRENGTH
        private set

    private var flashFrom = 0
    private var flashTo = 0
    private var flashLife = 0f
    private var flashAge = 0f

    /** The flash on screen now: a colour already multiplied by its weight. */
    var flashRed = 0f
        private set
    var flashGreen = 0f
        private set
    var flashBlue = 0f
        private set
    var flashWeight = 0f
        private set

    /** The red glow from the edges while the player is hurt, 0..1. */
    var hurt = 0f
        private set

    /** The white of a completed campaign, 0..1. */
    var white = 0f
        private set

    /** The black a new screen comes out of, 0..1. */
    var black = 0f
        private set

    /**
     * The water: a cross-fade of the colours of the planes near the camera, the nearest one
     * dominant. The logo, the pool and the pause plane have no level of their own and take the
     * light of the first one.
     */
    fun water(game: Game) {
        val planes = game.planes
        val cameraDepth = game.cameraDepth
        var sum = 0f
        var red = 0f
        var green = 0f
        var blue = 0f
        var levels = 0f
        var levelled = 0f
        for (i in planes.indices) {
            val plane = planes[i]
            val weight = 1f - abs(plane.depth - cameraDepth) / 1.6f
            if (weight <= 0f) continue
            sum += weight
            red += redOf(plane.waterTop) * weight
            green += greenOf(plane.waterTop) * weight
            blue += blueOf(plane.waterTop) * weight
            if (plane.levelIndex >= 0) {
                levels += plane.levelIndex * weight
                levelled += weight
            }
        }
        if (sum > 0f) water = rgb(red / sum, green / sum, blue / sum)
        val level = if (levelled > 0f) levels / levelled else 0f
        // the light falls from the first level to nothing on the fifth
        val light = max(0f, 1f - level / LIT_LEVELS)
        shimmer = light
        shafts = SHAFT_STRENGTH * light
    }

    /** Starts the flash that follows a lost circle or a defeat. The other events are the painter's. */
    fun onEvents(events: List<GameEvent>) {
        for (i in events.indices) {
            when (val event = events[i]) {
                is GameEvent.CircleLost -> flash(BLUE_FLASH, BLUE_FLASH, 0.45f)
                is GameEvent.PlayerDefeated -> flash(BLUE_FLASH, DARK_FLASH, 1.5f)
                else -> Unit
            }
        }
    }

    /** Runs the flash forward by the seconds the game just played. */
    fun advance(seconds: Float) {
        if (flashLife > 0f && flashAge < flashLife) flashAge = min(flashLife, flashAge + seconds)
    }

    /** The washes of this frame. */
    fun washes(game: Game) {
        val state = game.state
        val stateTime = game.stateTime

        // in over a quarter of its life, out over the rest, turning from its first colour to its second
        flashWeight = 0f
        if (flashLife > 0f && flashAge < flashLife) {
            val t = flashAge / flashLife
            flashWeight = if (t < 0.25f) t * 4f else (1f - t) / 0.75f
            flashRed = redOf(mix(flashFrom, flashTo, t)) * flashWeight
            flashGreen = greenOf(mix(flashFrom, flashTo, t)) * flashWeight
            flashBlue = blueOf(mix(flashFrom, flashTo, t)) * flashWeight
        }

        // the glow fades with the last three quarters of a second of the status
        val player = game.player
        hurt = if (player.status == Status.HURT) (player.statusTime / 0.75f).coerceIn(0f, 1f) else 0f

        white = if (state == GameState.COMPLETE) min(1f, stateTime / Tuning.COMPLETE_TIME) else 0f
        val fade = state == GameState.CONTROLS || state == GameState.LOGO || state == GameState.POOL
        black = if (fade) max(0f, 1f - stateTime / FADE_SECONDS) else 0f
    }

    /** The water colour made `factor` times as bright. */
    fun lightened(factor: Float): Int = rgb(
        min(1f, redOf(water) * factor),
        min(1f, greenOf(water) * factor),
        min(1f, blueOf(water) * factor),
    )

    private fun flash(from: Int, to: Int, life: Float) {
        flashFrom = from
        flashTo = to
        flashLife = life
        flashAge = 0f
    }

    private fun mix(a: Int, b: Int, t: Float): Int = rgb(
        redOf(a) + (redOf(b) - redOf(a)) * t,
        greenOf(a) + (greenOf(b) - greenOf(a)) * t,
        blueOf(a) + (blueOf(b) - blueOf(a)) * t,
    )

    private fun rgb(red: Float, green: Float, blue: Float): Int =
        (255 shl 24) or ((red * 255f + 0.5f).toInt() shl 16) or
            ((green * 255f + 0.5f).toInt() shl 8) or (blue * 255f + 0.5f).toInt()
}
