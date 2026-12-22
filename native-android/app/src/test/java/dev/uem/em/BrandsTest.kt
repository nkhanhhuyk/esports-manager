package dev.uem.em

import dev.uem.em.mgmt.*
import dev.uem.em.model.*
import org.junit.Assert.*
import org.junit.Test

class BrandsTest {
    @Test fun dealsExpireAndNamingRightsNeedAVenue() {
        TestData.init()
        val w=World("brands","test",100,2027,listOf("lol"),userOrg=0)
        val org=Org(0,"A","A","KR","KR")
        w.orgs.add(org)
        assertFalse(Brands.sign(w,org,2))
        org.venue=1
        assertTrue(Brands.sign(w,org,2))
        assertTrue(Brands.sign(w,org,0))
        assertTrue(Brands.blocked(w,org,"Peripherals"))
        assertFalse(Brands.sign(w,org,0))
        w.season+=2
        assertFalse(Brands.blocked(w,org,"PC hardware"))
    }
}
