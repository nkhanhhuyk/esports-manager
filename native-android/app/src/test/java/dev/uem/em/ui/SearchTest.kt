package dev.uem.em.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import dev.uem.em.TestData
import dev.uem.em.core.Dates
import dev.uem.em.gen.WorldGen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * The owner's report of 17 Dec 2026: "when using the search button, the game freezes and crashes". Two people with the
 * same handle and the same description line (one game, both free agents) gave the list two rows with the same key,
 * which a lazy list does not allow (it throws), and every letter typed searched the whole world on the main thread.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-port-xxhdpi")
class SearchTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    /** The amateur leagues, the continents' finals and the national cups are in no list of the career: the search did not know them (25 Dec 2026). */
    @Test fun amateurCompetitionsAreFound() {
        TestData.init(); Pics.init(TestData.source); Pics.online = false
        val w = WorldGen.create(TestData.source, "search-am", "S", Dates.day(2026, 11, 21), titles = listOf("lol"))
        w.spectator = true
        dev.uem.em.game.Advance.run(w, 14)      // (The cups are drawn on 1 December.)
        val vm = GameVm(ApplicationProvider.getApplicationContext())
        vm.setWorldForTest(w)
        val league = w.amScenes.first { it.status == dev.uem.em.model.AmScene.AMATEUR && it.country !in setOf("KR", "CN") && it.cups.isNotEmpty() }
        val country = dev.uem.em.data.GameData.countries[league.country]!!.name
        fun open(typed: String, name: String): Screen {
            val hits = Search.find(vm, w, typed)
            assertEquals("one key per hit for \"$typed\"", hits.size, hits.map { it.key }.distinct().size)
            val hit = hits.firstOrNull { it.name == name } ?: error("\"$typed\" does not find $name: ${hits.take(8).map { it.name }}")
            assertEquals("Competition", hit.kind)
            hit.open(); return vm.screen
        }
        assertEquals(Screen.Amateur("lol", league.country), open(country, "$country LoL Amateur League"))
        assertEquals(Screen.OpenCup("lol", league.country), open("$country lol open", "$country LoL Open Cup"))
        assertEquals(Screen.OpenCup("lol", "KR"), open("kespa", "KeSPA Cup"))
        assertEquals(Screen.AmateurFinals("lol", "Asia"), open("asia amateur", "LoL Asia Amateur Finals"))
        assertEquals(Screen.OpenCups("lol"), open("open cups", "LoL open cups"))
        // A made-up club of an amateur league has no team record before its page is opened: it was not found either.
        val club = w.amScenes.flatMap { s -> s.clubs }.first { it.folded == 0 && it.teamId < 0 && it.past < 0 }
        val hit = Search.find(vm, w, club.name).first { it.name == club.name && it.key.startsWith("amclub:") }
        assertEquals("Team", hit.kind); hit.open()
        assertEquals(club.name, w.teams[(vm.screen as Screen.Team).id].name)
        assertTrue("found once, as a team, from then on", Search.find(vm, w, club.name).filter { it.name == club.name }.let { l -> l.none { it.key.startsWith("amclub:") && w.teams.any { t -> it.name == t.name && t.id == club.past } } && l.any { it.key == "team:${club.past}" } })
    }

    @Test fun sameNamesAndDescriptionsDoNotCrash() {
        TestData.init(); Pics.init(TestData.source); Pics.online = false
        val w = WorldGen.create(TestData.source, "search", "S", Dates.day(2026, 11, 21))
        // How the old list keys (kind, name, description) collide in a whole world, and how long a search takes.
        val vm = GameVm(ApplicationProvider.getApplicationContext())
        vm.setWorldForTest(w)
        val out = StringBuilder("players ${w.players.size}, staff ${w.staff.size}, teams ${w.teams.size}\n")
        for (q in listOf("ho", "an", "te", "ace", "li")) {
            val t0 = System.nanoTime()
            val hits = Search.find(vm, w, q)
            val ms = (System.nanoTime() - t0) / 1_000_000
            val oldKeys = hits.groupBy { "${it.kind}|${it.name}|${it.detail}" }.filterValues { it.size > 1 }.keys
            out.appendLine("\"$q\": ${hits.size} hits in $ms ms; names and lines shown twice ${oldKeys.size} ${oldKeys.take(3)}")
            assertEquals("one key per hit for \"$q\"", hits.size, hits.map { it.key }.distinct().size)
        }
        // The page's index: made once, then each query.
        run {
            val t0 = System.nanoTime(); val ix = Search.index(w); val t1 = System.nanoTime(); ix.ready(); val t2 = System.nanoTime()
            val found = ix.rank("an"); val t3 = System.nanoTime()
            out.appendLine("index: copy ${(t1 - t0) / 1_000_000} ms, names ${(t2 - t1) / 1_000_000} ms; query \"an\" ${(t3 - t2) / 1_000_000} ms (${found.size} hits)")
        }
        File("build/search-probe.txt").writeText(out.toString())
        println(out)

        // Two free agents of one game with the same handle and name: the same description line.
        // (Before, the list keyed rows by kind, name and line: two such rows threw "Key … was already used".)
        val a = w.players.first { it.teamId < 0 && !it.retired && it.titleId == "lol" && it.handle.length >= 4 }
        val b = w.players.first { it.teamId < 0 && !it.retired && it.titleId == "lol" && it.id != a.id }
        b.handle = a.handle; b.first = a.first; b.last = a.last; b.nat = a.nat
        w.userOrg = w.teams.first { it.titleId == "lol" && it.active && it.leagueId >= 0 }.orgId
        dev.uem.em.mgmt.Career.setupBoard(w)
        UiDefaults.tab = 0
        vm.tab(Screen.Home)
        rule.setContent { AppRoot(vm) {} }
        rule.runOnIdle { vm.go(Screen.Search) }
        rule.waitForIdle()
        rule.onNode(hasSetTextAction()).performTextInput(a.handle)
        // Both rows are shown (the text field holds the handle too: it is left out).
        val rows = {
            rule.onAllNodes(hasText(a.handle), useUnmergedTree = true).fetchSemanticsNodes()
                .count { !it.config.contains(SemanticsActions.SetText) }
        }
        rule.waitUntil(20_000) { rows() >= 2 }
        assertTrue("both players called ${a.handle} are listed", rows() >= 2)
        val found = Search.find(vm, w, a.handle).filter { it.kind == "Player" && it.name == a.handle }
        assertTrue("both are hits, with their own keys", found.size >= 2 && found.map { it.key }.distinct().size == found.size)
    }

    /** The faster scoring ranks exactly as the old one did (lower case without accents; whole, start, word start, inside). */
    @Test fun scoresAsBefore() {
        TestData.init()
        val w = WorldGen.create(TestData.source, "search2", "S", Dates.day(2026, 11, 21), titles = listOf("lol", "valorant"))
        fun oldNorm(s: String) = java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").lowercase()
        fun oldScore(name: String, q: String): Int {
            val n = oldNorm(name)
            return when { n == q -> 100; n.startsWith(q) -> 80; n.split(' ', '-', '_', '.').any { it.startsWith(q) } -> 60; q in n -> 40; else -> 0 }
        }
        val names = w.players.flatMap { listOf(it.handle, "${it.first} ${it.last}") } + w.teams.flatMap { listOf(it.name, it.short) } +
            w.staff.map { it.name() } + listOf("José Álvarez", "Lê Văn", "Nguyễn Thị", "Faker", "T1", "Gen.G", "Team-Liquid", "a_b.c d", "Ünal", "ÇAĞ")
        val queries = listOf("an", "te", "li", "ng", "jo", "jose", "le", "ga", "nguyen", "t1", "gen.g", "team-l", "b.c", "c d", "un", "cag", "fa", "faker", "ea", "s ")
        var n = 0
        for (name in names) for (q0 in queries) {
            val q = Search.norm(q0.trim())
            if (q.length < 2) continue
            assertEquals("norm of \"$name\"", oldNorm(name), Search.norm(name))
            assertEquals("\"$name\" for \"$q\"", oldScore(name, q), Search.scoreNorm(Search.norm(name), q, q.any { it in " -_." }))
            n++
        }
        println("$n name and query pairs score as before")
    }
}
