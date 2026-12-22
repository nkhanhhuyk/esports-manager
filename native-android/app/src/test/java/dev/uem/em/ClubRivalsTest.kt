package dev.uem.em

import dev.uem.em.mgmt.ClubRivals
import dev.uem.em.model.*
import org.junit.Assert.*
import org.junit.Test

class ClubRivalsTest {
    @Test fun rivalsGrowAndFade() {
        val w=World("r","r",20000,2028,listOf("lol"))
        repeat(2) { w.teams.add(Team(it,it,"lol","Club$it","C$it","KR")) }
        w.comps.add(Competition(0,"Cup","Cup","lol",2028,CompTier.LEAGUE,entrants=emptyList(),stages=mutableListOf()))
        repeat(2) { w.fixtures.add(Fixture(it,0,0,"lol",100+it,1,0,3,done=true,winner=it,winnerOdds=250)) }
        val r=ClubRivals.table(w,"lol",2028,0,1).single()
        assertTrue(r.label.startsWith("Upset"))
        w.transfers.add(Transfer(110,2028,0,1,0,12000.0,"transfer"))
        assertTrue(ClubRivals.table(w,"lol",2028).single().label.startsWith("Transfer"))
        assertTrue(ClubRivals.table(w,"lol",2032).isEmpty())
    }
}
