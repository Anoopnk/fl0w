package tv.flow.game.sim

import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

/** Camera position in world units. `zoom` converts world units to 1920×1080 design pixels (always 1). */
class Camera {
    var x: Float = 0f
    var y: Float = 0f
    var zoom: Float = 1f
}

/** The camera follows the head, looking a little ahead along the way the creature swims. */
internal fun Game.followCamera(dt: Float) {
    val h = player.head
    val lead = player.speed * Tuning.CAMERA_LOOKAHEAD
    val k = 1f - exp(-Tuning.CAMERA_EASE * dt)
    camera.x += (h.x + cos(player.angle) * lead - camera.x) * k
    camera.y += (h.y + sin(player.angle) * lead - camera.y) * k
}

/** Puts the camera on the head at once. */
internal fun Game.snapCamera() {
    camera.x = player.head.x
    camera.y = player.head.y
}
