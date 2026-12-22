package dev.uem.em
import dev.uem.em.sim.DotaCalls
import org.junit.Assert.*
import org.junit.Test

class DotaCallsTest {
    @Test fun optionalCalls() {
        assertEquals(0f,DotaCalls.reserve("Keep gold",1499,true),.01f)
        assertEquals(0f,DotaCalls.reserve("Keep gold",1800,false),.01f)
        assertTrue(DotaCalls.reserve("Keep gold",1800,true)>2400f)
        assertTrue(DotaCalls.weight("Priority")>DotaCalls.weight("Yield"))
        assertTrue(DotaCalls.response("Counter damage",.95,.0)>DotaCalls.response("Counter damage",.55,.0))
        assertEquals(-.2,DotaCalls.response(null,.8,-.2),.001)
        assertEquals(5,DotaCalls.options.count { it.key.startsWith("farm") })
    }
}
