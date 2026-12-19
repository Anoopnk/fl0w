package tv.flow.game.gl

import tv.flow.game.sim.Game
import tv.flow.game.sim.GameEvent
import tv.flow.game.sim.Plane

/**
 * The interface between the engine and the scene: what swims in the water. A painter draws into
 * the target bound when it is called, never into the default framebuffer, and never changes the
 * viewport. It may make its own targets for its own passes and must restore the one it was given.
 * Colours are premultiplied. All calls come from the GL thread.
 */
interface ScenePainter {
    /**
     * Draws one plane's content in world units through `view`, into the bound target.
     * `time` is seconds, for idle motion. Computer creatures come largest first, the player last.
     */
    fun drawPlane(gl: Gl, game: Game, plane: Plane, view: PlaneView, time: Float)

    /** Draws what belongs to no plane: edge arrows and world-space effects during a level change. */
    fun drawOverlay(gl: Gl, game: Game, view: FrameView, time: Float)

    /** Feeds gameplay events to the painter's effects; called before the next draw. */
    fun onEvents(events: List<GameEvent>)

    /** Drops what the painter holds. Objects made through `gl` need no deleting: [Gl.release] frees them. */
    fun release(gl: Gl)
}
