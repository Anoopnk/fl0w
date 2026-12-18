package tv.flow.game.input

/**
 * The Android key codes the game claims, with the values of `android.view.KeyEvent`.
 *
 * The table follows §7 of the architecture. A D-pad diagonal counts for both of its
 * directions, so a key code can stand for two [Button]s; [buttonsFor] gives both.
 */
object KeyMap {
    const val BACK = 4
    const val DPAD_UP = 19
    const val DPAD_DOWN = 20
    const val DPAD_LEFT = 21
    const val DPAD_RIGHT = 22
    const val DPAD_CENTER = 23
    const val SPACE = 62
    const val ENTER = 66
    const val MENU = 82
    const val BUTTON_A = 96
    const val BUTTON_B = 97
    const val BUTTON_X = 99
    const val BUTTON_L1 = 102
    const val BUTTON_R1 = 103
    const val BUTTON_L2 = 104
    const val BUTTON_R2 = 105
    const val BUTTON_START = 108
    const val BUTTON_SELECT = 109
    const val ESCAPE = 111
    const val NUMPAD_ENTER = 160
    const val DPAD_UP_LEFT = 268
    const val DPAD_DOWN_LEFT = 269
    const val DPAD_UP_RIGHT = 270
    const val DPAD_DOWN_RIGHT = 271

    // One bit per button, `1 shl button.ordinal`, so that a mask fits an Int.
    private val up = 1 shl Button.UP.ordinal
    private val down = 1 shl Button.DOWN.ordinal
    private val left = 1 shl Button.LEFT.ordinal
    private val right = 1 shl Button.RIGHT.ordinal
    private val ok = 1 shl Button.OK.ordinal
    private val back = 1 shl Button.BACK.ordinal

    private val upKeys = intArrayOf(DPAD_UP, DPAD_UP_LEFT, DPAD_UP_RIGHT)
    private val downKeys = intArrayOf(DPAD_DOWN, DPAD_DOWN_LEFT, DPAD_DOWN_RIGHT)
    private val leftKeys = intArrayOf(DPAD_LEFT, DPAD_UP_LEFT, DPAD_DOWN_LEFT)
    private val rightKeys = intArrayOf(DPAD_RIGHT, DPAD_UP_RIGHT, DPAD_DOWN_RIGHT)
    private val okKeys = intArrayOf(
        DPAD_CENTER, ENTER, NUMPAD_ENTER, SPACE,
        BUTTON_A, BUTTON_X, BUTTON_L1, BUTTON_R1, BUTTON_L2, BUTTON_R2,
    )
    private val backKeys = intArrayOf(BACK, ESCAPE, BUTTON_B, BUTTON_START, BUTTON_SELECT, MENU)

    /** The buttons a key code stands for, as a mask of button bits; 0 when the key is not one of ours. */
    fun buttonsFor(keyCode: Int): Int {
        var mask = 0
        if (keyCode in upKeys) mask = mask or up
        if (keyCode in downKeys) mask = mask or down
        if (keyCode in leftKeys) mask = mask or left
        if (keyCode in rightKeys) mask = mask or right
        if (keyCode in okKeys) mask = mask or ok
        if (keyCode in backKeys) mask = mask or back
        return mask
    }

    /**
     * Android key code → button, or null when the key is not one of ours.
     * A diagonal key stands for two buttons; this gives the vertical one.
     */
    fun buttonFor(keyCode: Int): Button? {
        val mask = buttonsFor(keyCode)
        return if (mask == 0) null else Button.entries[Integer.numberOfTrailingZeros(mask)]
    }

    /** Every key code the game claims. */
    val allKeyCodes: Set<Int> = (upKeys + downKeys + leftKeys + rightKeys + okKeys + backKeys).toSet()
}
