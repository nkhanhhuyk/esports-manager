package dev.uem.em
import dev.uem.em.sim.UtilityLedger
import org.junit.Assert.*
import org.junit.Test

class UtilityLedgerTest {
    @Test fun byLine() {
        val row=intArrayOf(2,1,200,4,0,120)
        val totals=UtilityLedger.add(intArrayOf(),row,1,7)
        assertArrayEquals(intArrayOf(4,0,120,7),totals)
        assertArrayEquals(intArrayOf(6,1,320,10),UtilityLedger.add(totals,row,0,3))
        assertSame(totals,UtilityLedger.add(totals,intArrayOf(),0,3))
    }
    @Test fun veto() {
        val own=listOf(35.0,90.0)
        assertTrue(UtilityLedger.veto("Back specialists",own,own)>UtilityLedger.veto("Protect weak links",own,own))
        assertTrue(UtilityLedger.veto("Target opponents",own,own)<0)
        assertEquals(0.0,UtilityLedger.veto(null,own,own),.001)
    }
}
