package dev.uem.em
import dev.uem.em.sim.River
import org.junit.Assert.*
import org.junit.Test

class RiverTest {
    @Test fun actualContests() {
        val plays=intArrayOf(12,34,0,34,12,3,12,-1,2)
        assertArrayEquals(intArrayOf(1,0,0,2,0,0),River.read(intArrayOf(),plays,12))
        assertArrayEquals(intArrayOf(1,1,0,1,1,1),River.read(intArrayOf(),plays,34))
        assertTrue(River.read(intArrayOf(),plays,3).isEmpty())
        assertNotEquals(River.identity("SEA",2027),River.identity("SEA",2029))
    }
}
