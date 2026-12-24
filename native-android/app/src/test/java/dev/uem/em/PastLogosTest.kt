package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.gen.PastTeams
import dev.uem.em.gen.WorldGen
import dev.uem.em.ui.Pics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The owner, 24 Dec 2026: "for all the past teams, can u add all their real life logos and badges. allow me to download them also like
 * how u did with all the logos right now". The links are data (scripts/data/past_team_logos.py): every past team that has one shows it,
 * Settings → Pictures loads them all, and a team that was renamed keeps the badge of its own time.
 */
class PastLogosTest {
    @Test fun pastTeamsWearTheirOwnBadge() {
        TestData.init(); Pics.init(TestData.source)
        val w = WorldGen.create(TestData.source, "pastlogos", "L", Dates.day(2026, 11, 21))
        dev.uem.em.mgmt.PastPlaces.open(w)
        val least = mapOf("lol" to 725, "valorant" to 120, "cs2" to 75, "dota2" to 72, "mlbb" to 50, "wildrift" to 30, "hok" to 15)
        val all = Pics.everything(w).toSet()
        for ((id, n) in least) {
            val past = PastTeams.of(id)
            val shown = past.filter { Pics.teamLink(id, it.name) != null || Pics.teamLink(id, it.record) != null }
            println("$id: ${shown.size} of ${past.size} past teams with a real logo")
            assertTrue("$id: ${shown.size} of ${past.size}", shown.size >= n)
            for (p in shown) { val u = Pics.teamLink(id, p.name) ?: Pics.teamLink(id, p.record)!!; assertTrue(u, u.startsWith("https://") && u.length > 20); assertTrue("downloaded with the others: $u", u in all) }
            // The teams in the world: the same.
            val teams = w.teams.filter { it.titleId == id && it.real && shown.any { p -> p.name == it.name } }
            for (t in teams) assertNotNull("$id ${t.name}", Pics.team(t))
        }
        // The buttons inside a career ("My games", "All seven games") store the same links: a page looks a picture up by its own link, not by
        // the address of the image proxy (VALORANT's were stored that way and never found until 24 Dec 2026).
        val inside = Pics.allFor(w, w.titles.toSet()).toSet()
        assertEquals("only the start menu loads them", emptyList<String>(), (all - inside).filter { !it.startsWith("https://flagcdn.com/") })
        assertEquals("addresses no page looks for", emptyList<String>(), inside.filter { Pics.isProxy(it) })
        for (p in w.players) if (!p.retired) Pics.player(p)?.let { assertTrue("${p.handle}: $it", it in inside) }
        val one = Pics.allFor(w, setOf("valorant"))
        println("${inside.size} pictures of seven games, ${one.size} of VALORANT")
        assertTrue("${one.size} of VALORANT", one.size in 600..1_800)
        assertEquals("League's among them", 0, one.count { "lolesports" in it || "ddragon" in it })
        // Renamed teams are teams of their own (the owner, 23 Dec 2026), badge included.
        for ((old, now) in listOf("SK Telecom T1" to "T1", "Samsung Galaxy" to "Gen.G Esports", "Kingzone DragonX" to "KIWOOM DRX", "DAMWON Gaming" to "Dplus KIA")) {
            val a = Pics.teamLink("lol", old); val b = Pics.teamLink("lol", now)
            assertNotNull(old, a); assertNotNull(now, b); assertNotEquals("$old and $now", a, b)
        }
        assertEquals("one organisation, one badge", Pics.teamLink("lol", "SK Telecom T1"), Pics.teamLink("lol", "SK Telecom T1 1"))
    }

    /**
     * LoL Esports gives players without a photo a dark silhouette under many names, and some teams its own icon for a badge: 205 players had
     * one as their "photo" until 24 Dec 2026, one kind of it invisible. Whoever has no photo gets a face drawn by the game.
     */
    @Test fun nobodyHasAStandInForAPicture() {
        TestData.init(); Pics.init(TestData.source)
        // (Two dozen files do not say so in their name: a list the picture scripts read, too.)
        val listed = java.io.File("../../scripts/data/stand_ins.txt").readLines().map { it.trim() }.filter { it.isNotEmpty() && it[0] != '#' }
        assertTrue("${listed.size} files", listed.size > 20)
        val standIn = Regex((listOf("placeholder|silhouette|silhueta|[/_]download\\.png|NoPlayer|darkimage|_Dammy\\.|NeutralPortrait|/sil\\.png|LOLESPORTSICON") + listed.map { Regex.escape(it) }).joinToString("|"), RegexOption.IGNORE_CASE)
        val all = Pics.everything(null)
        assertTrue("${all.size} links", all.size > 4_000)
        assertEquals(emptyList<String>(), all.filter { standIn.containsMatchIn(it) })
    }
}
