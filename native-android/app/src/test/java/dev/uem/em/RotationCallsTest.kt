package dev.uem.em
import dev.uem.em.sim.MatchCalls
import org.junit.Assert.*
import org.junit.Test

class RotationCallsTest {
    @Test fun routes() {
        val calls=mapOf("route" to "Mid and support","lane" to "Bot")
        assertTrue(MatchCalls.roam(calls,true,false,false))
        assertTrue(MatchCalls.roam(calls,false,true,false))
        assertFalse(MatchCalls.roam(calls,false,false,true))
        assertEquals(2,MatchCalls.lane(calls,0))
        assertTrue(MatchCalls.roam(emptyMap(),true,false,true))
        assertEquals("scaling",MatchCalls.style(mapOf("curve" to "Late game"),"pick"))
        assertEquals("pick",MatchCalls.style(emptyMap(),"pick"))
    }
}
