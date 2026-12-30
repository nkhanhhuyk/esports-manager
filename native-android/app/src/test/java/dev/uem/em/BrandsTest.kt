package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.Brands
import dev.uem.em.gen.WorldGen
import dev.uem.em.model.LedgerLine
import dev.uem.em.model.Org
import dev.uem.em.model.Sponsor
import dev.uem.em.model.Team
import dev.uem.em.model.World
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Clubs of one brand are one organisation (the owner, 30 Dec 2026: "these 3 impunity why are they not considered from the same organization"). */
class BrandsTest {
    private fun world(seed: String, titles: List<String>): World {
        TestData.init(); BoxStore.clear()
        return WorldGen.create(TestData.source, seed, "B", Dates.day(2026, 11, 21), titles = titles).also { it.simDetail = "fast" }
    }

    /** Teams, staff and organisations name each other. */
    private fun sound(w: World) {
        val at = HashMap<Int, Int>()
        for (o in w.orgs) for (t in o.teams) { assertEquals("${w.teams[t].name} of ${o.name}", o.id, w.teams[t].orgId); assertEquals("${w.teams[t].name} is in two organisations", null, at.put(t, o.id)) }
        for (t in w.teams) if (t.orgId >= 0) assertEquals("${t.name} is in no organisation", t.orgId, at[t.id])
        for (s in w.staff) if (s.teamId >= 0) assertEquals("${s.name()} of ${w.teams[s.teamId].name}", w.teams[s.teamId].orgId, s.orgId)
        for (o in w.orgs) if (o.joined >= 0) {
            assertTrue("${o.name} still has something", o.teams.isEmpty() && o.sponsors.isEmpty() && o.creators.isEmpty() && o.balance == 0.0 && o.fans == 0.0)
            assertTrue("${o.name} leads nowhere", w.orgs[Brands.now(w, o.id)].let { it.joined < 0 && it.teams.isNotEmpty() })
        }
    }

    @Test fun everyBrandIsOneOrganisation() {
        val w = world("brands", dev.uem.em.titles.Catalogue.IDS)
        sound(w)
        fun org(title: String, name: String): Org = w.orgs[w.teams.first { it.titleId == title && it.name.equals(name, true) && it.nationalOf.isEmpty() }.orgId]
        for ((brand, all) in w.orgs.filter { it.real && it.joined < 0 }.groupBy { Brands.home(it.name) }) if (brand != null) assertEquals("$brand: ${all.map { it.name }}", 1, all.size)
        val impunity = w.teams.filter { it.name.startsWith("Impunity") }
        assertTrue("only ${impunity.map { it.name }}", impunity.size >= 3 && impunity.map { it.titleId }.toSet().size >= 2)
        assertEquals(impunity.map { "${it.name} in ${w.orgs[it.orgId].name}" }.toString(), 1, impunity.map { it.orgId }.toSet().size)
        // A brand with clubs in several countries is at home where it comes from, and its other clubs stay where they are.
        for ((name, at) in listOf("ONIC" to "ID", "EVOS Esports" to "ID", "Rex Regum Qeon" to "ID", "Unicorns of Love" to "DE", "Talon Esports" to "HK", "Nova Esports" to "HK", "MOUZ" to "DE")) {
            val o = w.orgs.firstOrNull { it.real && it.joined < 0 && it.name == name } ?: continue
            assertEquals("$name is at home in", at, o.country)
        }
        val ph = w.teams.first { it.active && it.name == "ONIC PH" }
        assertEquals("ONIC", w.orgs[ph.orgId].name); assertEquals("ONIC PH is at home in", "PH", dev.uem.em.mgmt.Amateur.home(w, ph))
        // A club that changed its name for good is not the one it became (the owner, 23 Dec 2026).
        assertNotEquals(org("lol", "T1").id, org("lol", "SK Telecom T1").id)
        assertNotEquals(org("lol", "Gen.G Esports").id, org("lol", "Samsung Galaxy").id)
        val joined = w.orgs.count { it.joined >= 0 }
        println("BRANDS joined $joined organisations in ${w.orgs.count { o -> w.orgs.any { it.joined == o.id } }}, ${w.orgs.count { it.real && it.joined < 0 }} real ones stand")
        assertTrue("only $joined", joined in 80..260)
        assertEquals("a second time", 0, Brands.join(w))
        // No two real organisations of one name.
        val names = w.orgs.filter { o -> o.real && o.joined < 0 && o.teams.any { w.teams[it].active } }.groupingBy { it.name.lowercase() }.eachCount().filter { it.value > 1 }
        assertTrue("two of one name: $names", names.isEmpty())
    }

    /** A world as careers from before 30 Dec 2026 have it: three organisations called Impunity. */
    private fun split(w: World): List<Org> {
        val main = w.orgs[w.teams.first { it.name.startsWith("Impunity") }.orgId]
        val clubs = main.teams.map { w.teams[it] }.filter { it.parentId < 0 }
        assertTrue("only ${clubs.size} clubs", clubs.size >= 2)
        fun own(t: Team, i: Int): Org {
            val o = Org(w.orgs.size, if (i == 0) "Impunity KH" else "Impunity SG", t.short, t.country.ifEmpty { "SG" }, main.region, rep = 41.0 + i, fans = 5_000.0 + i, balance = 70_000.0 + i)
            o.real = true
            o.sponsors.add(Sponsor("Sponsor $i", 1_000.0, 2030, industry = "industry $i"))
            o.ledger.add(LedgerLine(w.day, "sponsor", 1_000.0, "of its own"))
            w.orgs.add(o)
            for (x in listOf(t) + main.teams.map { w.teams[it] }.filter { it.parentId == t.id }) {
                main.teams.remove(x.id); o.teams.add(x.id); x.orgId = o.id
                for (s in x.staffIds) w.staff[s].orgId = o.id
            }
            return o
        }
        val out = clubs.drop(1).take(2).mapIndexed { i, t -> own(t, i) }
        w.brands = 0
        return listOf(main) + out
    }

    @Test fun careersFromBeforeJoinThemOnce() {
        val w = world("brands-old", listOf("mlbb", "lol"))
        val three = split(w)
        sound(w)
        val fans = three.sumOf { it.fans }; val money = three.sumOf { it.balance }; val teams = three.flatMap { it.teams }.toSet(); val sponsors = three.flatMap { it.sponsors }.size
        val all = w.teams.size; val staff = w.staff.size
        assertEquals(three.size - 1, Brands.join(w))
        sound(w)
        assertEquals("a team was lost or made", all, w.teams.size); assertEquals(staff, w.staff.size)
        val one = w.orgs[Brands.now(w, three[0].id)]
        assertEquals("Impunity", one.name)
        assertEquals(teams, one.teams.toSet())
        assertEquals(fans, one.fans, 1.0); assertEquals(money, one.balance, 1.0)
        assertTrue("${one.sponsors.size} of $sponsors sponsors", one.sponsors.size in 1..sponsors)
        // Whoever opens one of the old pages is led to the one organisation; what it wrote in its books is still there.
        for (o in three) assertEquals(one.id, Brands.now(w, o.id))
        for (o in three) if (o !== one && o !== three[0]) assertEquals("of its own", o.ledger.single().note)
        assertEquals(0, Brands.join(w))
    }

    @Test fun yourOwnClubKeepsItsBooksWhileYouRunIt() {
        val w = world("brands-own", listOf("mlbb", "lol"))
        val three = split(w)
        val mine = three.last()
        w.userOrg = mine.id
        val teams = mine.teams.toList(); val money = mine.balance
        Brands.join(w)
        assertEquals(-1, mine.joined); assertEquals(teams, mine.teams.toList()); assertEquals(money, mine.balance, 0.0)
        // You leave for another club: now it joins the others.
        w.userOrg = -1
        assertEquals(1, Brands.join(w))
        assertTrue(mine.joined >= 0)
        sound(w)
    }
}
