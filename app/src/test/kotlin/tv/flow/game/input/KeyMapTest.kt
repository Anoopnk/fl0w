package tv.flow.game.input

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KeyMapTest {

    @Test
    fun keyCodesHaveTheValuesOfKeyEvent() {
        assertEquals(4, KeyMap.BACK)
        assertEquals(19, KeyMap.DPAD_UP)
        assertEquals(20, KeyMap.DPAD_DOWN)
        assertEquals(21, KeyMap.DPAD_LEFT)
        assertEquals(22, KeyMap.DPAD_RIGHT)
        assertEquals(23, KeyMap.DPAD_CENTER)
        assertEquals(62, KeyMap.SPACE)
        assertEquals(66, KeyMap.ENTER)
        assertEquals(82, KeyMap.MENU)
        assertEquals(96, KeyMap.BUTTON_A)
        assertEquals(97, KeyMap.BUTTON_B)
        assertEquals(99, KeyMap.BUTTON_X)
        assertEquals(102, KeyMap.BUTTON_L1)
        assertEquals(103, KeyMap.BUTTON_R1)
        assertEquals(104, KeyMap.BUTTON_L2)
        assertEquals(105, KeyMap.BUTTON_R2)
        assertEquals(108, KeyMap.BUTTON_START)
        assertEquals(109, KeyMap.BUTTON_SELECT)
        assertEquals(111, KeyMap.ESCAPE)
        assertEquals(160, KeyMap.NUMPAD_ENTER)
        assertEquals(268, KeyMap.DPAD_UP_LEFT)
        assertEquals(269, KeyMap.DPAD_DOWN_LEFT)
        assertEquals(270, KeyMap.DPAD_UP_RIGHT)
        assertEquals(271, KeyMap.DPAD_DOWN_RIGHT)
    }

    @Test
    fun upKeys() {
        assertEquals(Button.UP, KeyMap.buttonFor(KeyMap.DPAD_UP))
        assertEquals(Button.UP, KeyMap.buttonFor(KeyMap.DPAD_UP_LEFT))
        assertEquals(Button.UP, KeyMap.buttonFor(KeyMap.DPAD_UP_RIGHT))
    }

    @Test
    fun downKeys() {
        assertEquals(Button.DOWN, KeyMap.buttonFor(KeyMap.DPAD_DOWN))
        assertEquals(Button.DOWN, KeyMap.buttonFor(KeyMap.DPAD_DOWN_LEFT))
        assertEquals(Button.DOWN, KeyMap.buttonFor(KeyMap.DPAD_DOWN_RIGHT))
    }

    @Test
    fun leftAndRightKeys() {
        assertEquals(Button.LEFT, KeyMap.buttonFor(KeyMap.DPAD_LEFT))
        assertEquals(Button.RIGHT, KeyMap.buttonFor(KeyMap.DPAD_RIGHT))
    }

    @Test
    fun okKeys() {
        val okKeys = intArrayOf(
            KeyMap.DPAD_CENTER, KeyMap.ENTER, KeyMap.NUMPAD_ENTER, KeyMap.SPACE,
            KeyMap.BUTTON_A, KeyMap.BUTTON_X, KeyMap.BUTTON_L1, KeyMap.BUTTON_R1,
            KeyMap.BUTTON_L2, KeyMap.BUTTON_R2,
        )
        for (keyCode in okKeys) assertEquals("key code $keyCode", Button.OK, KeyMap.buttonFor(keyCode))
    }

    @Test
    fun backKeys() {
        val backKeys = intArrayOf(
            KeyMap.BACK, KeyMap.ESCAPE, KeyMap.BUTTON_B,
            KeyMap.BUTTON_START, KeyMap.BUTTON_SELECT, KeyMap.MENU,
        )
        for (keyCode in backKeys) assertEquals("key code $keyCode", Button.BACK, KeyMap.buttonFor(keyCode))
    }

    @Test
    fun aDirectionKeyAlsoMatchesItsDiagonals() {
        assertEquals(mask(Button.UP, Button.LEFT), KeyMap.buttonsFor(KeyMap.DPAD_UP_LEFT))
        assertEquals(mask(Button.UP, Button.RIGHT), KeyMap.buttonsFor(KeyMap.DPAD_UP_RIGHT))
        assertEquals(mask(Button.DOWN, Button.LEFT), KeyMap.buttonsFor(KeyMap.DPAD_DOWN_LEFT))
        assertEquals(mask(Button.DOWN, Button.RIGHT), KeyMap.buttonsFor(KeyMap.DPAD_DOWN_RIGHT))

        assertEquals(mask(Button.UP), KeyMap.buttonsFor(KeyMap.DPAD_UP))
        assertEquals(mask(Button.OK), KeyMap.buttonsFor(KeyMap.BUTTON_A))
        assertEquals(mask(Button.BACK), KeyMap.buttonsFor(KeyMap.MENU))
    }

    @Test
    fun otherKeysAreNotOurs() {
        // KEYCODE_UNKNOWN, volume down, volume up, power, BUTTON_Y, BUTTON_C, MEDIA_PLAY_PAUSE
        for (keyCode in intArrayOf(0, 25, 24, 26, 100, 98, 85)) {
            assertEquals("key code $keyCode", 0, KeyMap.buttonsFor(keyCode))
            assertNull("key code $keyCode", KeyMap.buttonFor(keyCode))
        }
    }

    @Test
    fun allKeyCodesListsTheWholeTableAndNothingElse() {
        val all = KeyMap.allKeyCodes
        assertEquals(24, all.size)
        for (keyCode in intArrayOf(
            KeyMap.BACK, KeyMap.DPAD_UP, KeyMap.DPAD_DOWN, KeyMap.DPAD_LEFT, KeyMap.DPAD_RIGHT,
            KeyMap.DPAD_CENTER, KeyMap.SPACE, KeyMap.ENTER, KeyMap.MENU, KeyMap.BUTTON_A,
            KeyMap.BUTTON_B, KeyMap.BUTTON_X, KeyMap.BUTTON_L1, KeyMap.BUTTON_R1, KeyMap.BUTTON_L2,
            KeyMap.BUTTON_R2, KeyMap.BUTTON_START, KeyMap.BUTTON_SELECT, KeyMap.ESCAPE,
            KeyMap.NUMPAD_ENTER, KeyMap.DPAD_UP_LEFT, KeyMap.DPAD_DOWN_LEFT, KeyMap.DPAD_UP_RIGHT,
            KeyMap.DPAD_DOWN_RIGHT,
        )) {
            assertTrue("key code $keyCode", all.contains(keyCode))
        }
        for (keyCode in all) assertTrue("key code $keyCode", KeyMap.buttonsFor(keyCode) != 0)
    }

    private fun mask(vararg buttons: Button): Int {
        var bits = 0
        for (button in buttons) bits = bits or (1 shl button.ordinal)
        return bits
    }
}
