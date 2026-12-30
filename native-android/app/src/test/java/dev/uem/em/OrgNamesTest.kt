package dev.uem.em

import dev.uem.em.comp.Leagues
import dev.uem.em.core.Dates
import dev.uem.em.data.GameData
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.RealNames
import dev.uem.em.model.Org
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Clubs can be told apart by name: no two organisations share one, and no generated club repeats another club's word. */
class OrgNamesTest {
    @Test
    fun organisationsHaveTheirOwnNames() {
        TestData.init()
        val w = WorldGen.create(TestData.source, "orgnames", "Names", Dates.day(2026, 11, 21))
        fun active() = w.orgs.filter { o -> o.teams.any { w.teams[it].active } }
        fun same(of: (Org) -> String) = active().groupBy(of).values.filter { it.size > 1 }
        assertEquals("organisations with the same name", emptyList<Any>(), same { it.name.lowercase() }.map { g -> g.map { it.name } })
        // Real clubs may (Falcons and Team Falcons are one club in different leagues' data); a generated one may not.
        val words = same { GameData.clubWord(it.name) }.filter { g -> g.any { !it.real } }
        assertEquals("a generated club with another club's word", emptyList<Any>(), words.map { g -> g.map { it.name } })
        println("active organisations ${active().size}, generated ${active().count { !it.real }}: ${active().filter { !it.real }.take(40).joinToString { it.name }}")
        val generated = active().filter { !it.real }.map { it.name }
        assertTrue("some generated clubs are called Team …: $generated", generated.count { it.startsWith("Team ") } >= 5)

        // A career from before: ONIC's Philippine club had an organisation of its own (see gen.Brands), and both carried the brand's name.
        val club = w.teams.first { it.active && it.name == "ONIC PH" }
        val ph = w.orgs.first { it.name == "ONIC PH" && it.id != club.orgId }
        w.orgs[club.orgId].teams.remove(club.id); ph.teams.add(club.id); club.orgId = ph.id
        ph.name = "ONIC"
        assertEquals(1, RealNames.clubs(w))
        assertEquals("ONIC PH", ph.name)
        assertEquals("once", 0, RealNames.clubs(w))

        // A club that left the game does not come back while it plays under another spelling.
        for (l in w.leagues) {
            val live = w.teams.filter { it.active && it.titleId == l.titleId && it.nationalOf.isEmpty() }.map { WorldGen.orgKey(it.name) }.toSet()
            val twins = Leagues.dormant(w, l).filter { WorldGen.orgKey(Leagues.baseName(it.name)) in live }
            assertTrue("${l.short}: ${twins.map { it.name }}", twins.isEmpty())
        }
    }
}
