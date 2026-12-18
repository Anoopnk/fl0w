package tv.flow.game

import android.app.Activity
import android.os.Build
import android.os.Bundle
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager

/** The one activity of the game: a full-screen, immersive [GameView] that keeps the screen on. */
class MainActivity : Activity() {

    private lateinit var gameView: GameView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        gameView = GameView(this)
        gameView.onExit = { finish() }
        setContentView(gameView)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        hideSystemBars()
    }

    override fun onResume() {
        super.onResume()
        gameView.onResume()
    }

    override fun onPause() {
        gameView.onPause()
        super.onPause()
    }

    /** The game view consumes Back itself; this covers a Back press that misses it. */
    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (currentFocus === gameView) super.onBackPressed() else gameView.onBackPressed()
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

    private companion object {
        @Suppress("DEPRECATION")
        const val LEGACY_IMMERSIVE_FLAGS = (View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_FULLSCREEN
                or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN)
    }
}
