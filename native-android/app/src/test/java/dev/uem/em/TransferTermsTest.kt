package dev.uem.em
import dev.uem.em.mgmt.*
import dev.uem.em.model.*
import org.junit.Test
import org.junit.Assert.*

class TransferTermsTest {
    @Test fun balancedOneTimePayment() {
        val w = World("rights","test",10,2028,listOf("lol"))
        repeat(2) {
            w.teams.add(Team(it,it,"lol","Club$it","C$it","KR"))
            w.orgs.add(Org(it,"Club$it","C$it","KR","KR"))
        }
        val rights = SaleRights(0,1,10000.0,2028,3)
        repeat(2) { TransferTerms.pay(w,rights,2000.0) }
        assertEquals(1,w.orgs.first().ledger.size)
        assertEquals(1002000.0,w.orgs[0].balance,.01)
        assertEquals(998000.0,w.orgs[1].balance,.01)
    }
}
