package tv.flow.game

import android.app.Activity
import android.app.ActivityManager
import android.os.Build
import android.os.Bundle
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import tv.flow.game.gl.GameHost
import tv.flow.game.gl.GameSurface

/**
 * The one activity of the game: a full-screen, immersive game view that keeps the screen on.
 * The view is the GPU one ([GameSurface]) on a device with OpenGL ES 3.0 and the Canvas one
 * ([GameView]) elsewhere; when the GPU view cannot be made, the Canvas one takes its place.
 */
class MainActivity : Activity() {

    private lateinit var gameView: View
    private lateinit var host: GameHost
    private var resumed = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (hasEs3()) useGpuView() else useCanvasView()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        hideSystemBars()
    }

    override fun onResume() {
        super.onResume()
        resumed = true
        host.onResume()
    }

    override fun onPause() {
        resumed = false
        host.onPause()
        super.onPause()
    }

    /** The game view consumes Back itself; this covers a Back press that misses it. */
    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (currentFocus === gameView) super.onBackPressed() else host.onBackPressed()
    }

    /** Joystick events reach the game view first, even when it does not have focus. */
    override fun onGenericMotionEvent(event: MotionEvent): Boolean {
        return if (gameView.onGenericMotionEvent(event)) true else super.onGenericMotionEvent(event)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        // The system bars come back after a dialog or a notification; hide them again.
        if (hasFocus) hideSystemBars()
    }

    /** Immersive mode: no system bars, and they only peek when the user swipes from an edge. */
    private fun hideSystemBars() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val controller = window.insetsController ?: return
            controller.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsets.Type.systemBars())
        } else {
            useLegacyImmersiveMode()
        }
    }

    @Suppress("DEPRECATION")
    private fun useLegacyImmersiveMode() {
        window.decorView.systemUiVisibility = LEGACY_IMMERSIVE_FLAGS
    }

    /** The GPU view, which draws the game the way the design means it. */
    private fun useGpuView() {
        val surface = GameSurface(this)
        surface.onExit = { finish() }
        surface.onFallback = {
            // the Canvas view takes over at once if the game is already showing
            useCanvasView()
            if (resumed) host.onResume()
        }
        setContentView(surface)
        gameView = surface
        host = surface
    }

    /** The Canvas view: for a device without OpenGL ES 3.0, and when the GPU view fails. */
    private fun useCanvasView() {
        val view = GameView(this)
        view.onExit = { finish() }
        setContentView(view)
        gameView = view
        host = view
    }

    /** Whether the device reports OpenGL ES 3.0: the upper half of the version is its major number. */
    private fun hasEs3(): Boolean {
        val manager = getSystemService(ActivityManager::class.java) ?: return false
        val info = manager.deviceConfigurationInfo ?: return false
        return info.reqGlEsVersion >= ES_3
    }

    private companion object {
        @Suppress("DEPRECATION")
        const val LEGACY_IMMERSIVE_FLAGS = (View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_FULLSCREEN
                or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN)

        /** OpenGL ES 3.0 in the form `reqGlEsVersion` reports a version. */
        const val ES_3 = 0x00030000
    }
}
