package dev.uem.em

import dev.uem.em.comp.Fearless
import dev.uem.em.mgmt.FearlessPlan
import dev.uem.em.model.*
import dev.uem.em.titles.Catalogue
import org.junit.Assert.*
import org.junit.Test

class FearlessPlanTest {
    @Test fun bansAndOpposingPicksDependOnMode() {
        fun locks(mode: String) = Fearless.locks(mode, setOf("a"), setOf("b"), setOf("c"))
        assertEquals(setOf("b"), locks("soft")[1])
        assertEquals(setOf("a","b"), locks("hard")[1])
        assertEquals(setOf("a","b","c"), locks("insane")[0])
        assertTrue(locks("none")[0].isEmpty())
    }
    @Test fun warnsForGameFiveAndKeepsUsedPicksAfterSubstitution() {
        TestData.init()
        val t = Catalogue.get("lol")
        val role = t.lineupRoles.first()
        val w = World("plan","plan",1,2027,listOf(t.id))
        val p = Player(0,"A","B","P",0,"KR",t.id,listOf(role.id),dev.uem.em.model.Skills(86),DoubleArray(3))
        w.players.add(p)
        val pool = t.characters.filter { it.fits(role) }.take(5)
        pool.forEachIndexed { i,c -> p.profChar[c.id] = if (i==4) 59.0 else 60.0 }
        val id = pool.first().id
        val game = GameRecord(1,600,"",lines=listOf(Line(99,1,role.id,id,s=doubleArrayOf())))
        val plan = FearlessPlan.plan(w,t,listOf(0),setOf(id),listOf(game),1,5)
        assertEquals(1,plan.seats.single().shortBy(plan.remaining))
        assertEquals(listOf(id),plan.used)
        assertEquals(listOf(id),plan.seats.single().blocked)
    }
}
