package tv.flow.game.save

import android.content.Context
import android.content.SharedPreferences
import tv.flow.game.sim.SaveData

/** Keeps the saved game in the app's private preferences. */
class Preferences(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    /** The saved game, or the defaults when nothing was saved yet. */
    fun load(): SaveData = SaveData(
        unlocked = prefs.getInt(UNLOCKED, 1),
        creditsSeen = prefs.getBoolean(CREDITS_SEEN, false),
    )

    fun save(data: SaveData) {
        prefs.edit()
            .putInt(UNLOCKED, data.unlocked)
            .putBoolean(CREDITS_SEEN, data.creditsSeen)
            .apply()
    }

    private companion object {
        const val FILE = "tv.flow.game.save"
        const val UNLOCKED = "unlocked"
        const val CREDITS_SEEN = "credits_seen"
    }
}
