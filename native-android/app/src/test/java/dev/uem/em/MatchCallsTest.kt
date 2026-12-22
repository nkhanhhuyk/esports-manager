package dev.uem.em

import dev.uem.em.sim.MatchCalls
import org.junit.Assert.*
import org.junit.Test

class MatchCallsTest {
    @Test fun league() {
        val plan=mapOf("lane" to "Mid","path" to "Full clear","split" to "Mid splits")
        assertEquals(1,MatchCalls.lane(plan,2))
        assertEquals(12,MatchCalls.interval(plan,6))
        assertTrue(MatchCalls.split(plan,1,2,4.0))
        assertFalse(MatchCalls.split(plan,0,0,8.0))
        assertTrue(MatchCalls.split(emptyMap(),0,0,8.0))
        assertEquals(6,MatchCalls.interval(emptyMap(),6))
        assertNull(MatchCalls.signature(mapOf("x" to 84.9)))
        assertEquals("y",MatchCalls.signature(mapOf("x" to 85.0,"y" to 94.0)))
    }
}
