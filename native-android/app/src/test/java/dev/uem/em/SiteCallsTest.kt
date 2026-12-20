package dev.uem.em

import dev.uem.em.sim.SiteCalls
import org.junit.Assert.*
import org.junit.Test

class SiteCallsTest {
    @Test fun safeFallbacks() {
        assertEquals(1,SiteCalls.site("C",2,1))
        assertEquals(2,SiteCalls.site("C",3,1))
        assertEquals("pistol",SiteCalls.buy("Save together",1.0 to "pistol",900.0,4000.0).second)
        assertEquals("eco",SiteCalls.buy("Save together",.84 to "force",2100.0,4000.0).second)
        assertEquals("force",SiteCalls.buy("Force together",.58 to "eco",2100.0,4000.0).second)
        assertFalse(SiteCalls.ultimate("One per round","full",true))
        assertFalse(SiteCalls.ultimate("Full buys only","eco",false))
        assertTrue(SiteCalls.ultimate(null,"eco",true))
    }
}
