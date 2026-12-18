package tv.flow.game.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RngTest {
    private fun floats(seed: Long, n: Int): FloatArray {
        val rng = Rng(seed)
        val out = FloatArray(n)
        for (i in 0 until n) out[i] = rng.nextFloat()
        return out
    }

    @Test
    fun sameSeedGivesTheSameSequence() {
        assertTrue(floats(42L, 256).contentEquals(floats(42L, 256)))
        val a = Rng(9L)
        val b = Rng(9L)
        for (i in 0 until 64) {
            assertEquals(a.nextLong(), b.nextLong())
            assertEquals(a.range(-3f, 7f), b.range(-3f, 7f), 0f)
            assertEquals(a.int(5), b.int(5))
        }
    }

    @Test
    fun firstValuesAreTheOnesTheAlgorithmGives() {
        val rng = Rng(42L)
        assertEquals(-4767286540954276203L, rng.nextLong())
        assertEquals(2949826092126892291L, rng.nextLong())
        assertEquals(0.2786011f, rng.nextFloat(), 1e-7f)
        assertEquals(0.34419065f, rng.nextFloat(), 1e-7f)
        assertEquals(6540257L, Rng(7L).nextLong() ushr 40)
    }

    @Test
    fun anotherSeedGivesAnotherSequence() {
        val a = floats(1L, 16)
        val b = floats(2L, 16)
        for (i in a.indices) assertNotEquals(a[i], b[i])
    }

    @Test
    fun valuesStayInRange() {
        val rng = Rng(-12345L)
        for (i in 0 until 20000) {
            val f = rng.nextFloat()
            assertTrue(f >= 0f && f < 1f)
            val r = rng.range(-2.5f, 4.5f)
            assertTrue(r >= -2.5f && r < 4.5f)
            val n = rng.int(7)
            assertTrue(n >= 0 && n < 7)
            assertTrue(rng.int(0) == 0 && rng.int(1) == 0 && rng.int(-3) == 0)
        }
        assertFalse(Rng(3L).chance(0f))
        assertTrue(Rng(3L).chance(1f))
        var hits = 0
        val c = Rng(77L)
        for (i in 0 until 10000) if (c.chance(0.25f)) hits++
        assertTrue("hits = $hits", hits in 2200..2800)
    }
}
