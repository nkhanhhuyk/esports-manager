package dev.uem.em.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import dev.uem.em.TestData
import dev.uem.em.core.Dates
import dev.uem.em.game.Advance
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Ambitions
import dev.uem.em.mgmt.Career
import dev.uem.em.mgmt.Deals
import dev.uem.em.mgmt.Economy
import dev.uem.em.mgmt.LoanCheck
import dev.uem.em.mgmt.Market
import dev.uem.em.mgmt.MoveChain
import dev.uem.em.mgmt.Practice
import dev.uem.em.mgmt.Social
import dev.uem.em.mgmt.StageCheck
import dev.uem.em.model.Team
import dev.uem.em.model.World
import dev.uem.em.titles.Catalogue
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.protobuf.ProtoBuf
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * One League of Legends career into its second season: scrims beside official games (mgmt.StageCheck) in the spring, transfer chains
 * in January (mgmt.MoveChain), players out on loan until the summer (mgmt.LoanCheck).
 */
@OptIn(ExperimentalSerializationApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h2400dp-port-xxhdpi")
class SeasonTwoPagesTest {
    @get:Rule(order = 0) val window = PageWindow()
    @get:Rule(order = 1) val rule = createAndroidComposeRule<ComponentActivity>()

    private fun nodes(text: String) = rule.onAllNodes(hasText(text, substring = true, ignoreCase = true), useUnmergedTree = true)
    private fun shown(text: String) = nodes(text).fetchSemanticsNodes().isNotEmpty()
    private fun await(text: String) = try { rule.waitUntil(60_000) { rule.waitForIdle(); shown(text) } } catch (e: Throwable) { println("NOT SHOWN $text; the page says: ${page()}"); throw e }
    /** The texts of the page as it stands. */
    private fun page() = rule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Text), useUnmergedTree = true).fetchSemanticsNodes().flatMap { it.config[SemanticsProperties.Text] }.joinToString(" | ") { it.text }.take(1500)
    /** A part further down a long page: it is only built when the page gets there. */
    private fun reach(text: String) = rule.waitUntil(60_000) { rule.waitForIdle(); shown(text) || runCatching { rule.onAllNodes(hasScrollToNodeAction()).let { l -> l[l.fetchSemanticsNodes().lastIndex] }.performScrollToNode(hasText(text, substring = true, ignoreCase = true)) }.isSuccess && shown(text) }
    private fun tap(text: String) { nodes(text)[0].performScrollTo().performClick(); rule.waitForIdle() }
    @org.junit.After fun tidy() = PageShots.tidy()
    private fun shot(name: String) = rule.runOnIdle { PageShots.of(rule.activity.window.decorView, "$name${if (dev.uem.em.BuildConfig.ARENA) "-arena" else ""}") }
    private fun bytes(w: World) = ProtoBuf.encodeToByteArray(World.serializer(), w)

    @Test fun intoTheSecondSeason() {
        TestData.init(); Pics.init(TestData.source); Pics.online = false
        BoxStore.clear(); BoxStore.store = null
        val w = WorldGen.create(TestData.source, TestData.seed("season-two"), "W", Dates.day(2026, 11, 21), titles = listOf("lol"))
        w.simDetail = "fast"
        val team = w.teams.first { it.titleId == "lol" && it.active && it.parentId < 0 && w.leagues.getOrNull(it.leagueId)?.short == "LCK" && it.lineup.all { id -> id >= 0 } }
        Career.takeJob(w, team.orgId)
        val vm = GameVm(ApplicationProvider.getApplicationContext()).also { PageShots.theme(it) }
        fun page(s: Screen) = rule.runOnIdle { vm.edit(); vm.go(s) }
        // (The board keeps its manager, whatever the results.)
        fun to(day: Int) { page(Screen.Market); PageShots.quiet(rule); while (w.day < day) { Advance.day(w); w.board?.confidence = 90.0 } }
        vm.setWorldForTest(w); vm.go(Screen.Market); rule.setContent { AppRoot(vm) {} }

        // ---------------------------------------------------------------- scrims and stage
        to(Dates.day(2027, 2, 10))
        while (w.day < Dates.day(2027, 5, 31) && StageCheck.read(w, team).let { it.series < 3 || it.blocks < 3 }) Advance.day(w)
        for (p in w.players) Ambitions.of(w, p)
        val before = bytes(w); val v = StageCheck.read(w, team)
        assertArrayEquals("nothing changes", before, bytes(w))
        println("STAGE patch ${v.version} since ${Dates.format(v.since)}: ${v.blocks} blocks, ${v.series} series, ${v.rows.size} rows, offer ${v.offer?.let { "${it.row.key} ${Dates.format(it.day)} with ${w.teams[it.partner].name}" }}")
        for (r in v.rows.take(8)) println("STAGE ${r.kind} ${r.key}: scrims ${r.scrims.wins}/${r.scrims.games} vs %.0f, stage ${r.stage.wins}/${r.stage.games} vs %.0f".format(r.scrims.level, r.stage.level))
        assertTrue(v.blocks > 0 && v.rows.any { it.kind == StageCheck.STYLE })
        checkStage(w, team, v); StageCheck.read(w, team, 3).let { x -> assertTrue("three patches", x.since < v.since && x.series >= v.series && x.blocks >= v.blocks); checkStage(w, team, x) }
        page(Screen.Squad); await("Training"); tap("Training"); tap("Scrims"); reach("Scrims and stage"); await("scrim block"); nodes("Scrims and stage")[0].performScrollTo(); shot("stage-check")
        v.offer?.let { o ->
            assertTrue(o.day in Practice.dates(w) && Practice.partner(team, w.teams[o.partner]))
            tap("Rehearse it"); rule.runOnIdle { assertTrue("booked", team.practice.any { it.day == o.day && it.opponent == o.partner } && Practice.booked(team, o.row.kind, o.row.key)) }
            rule.waitUntil(60_000) { rule.waitForIdle(); !shown("Worth a rehearsal: ${StageCheck.name(Catalogue.get("lol"), o.row.kind, o.row.key)}") }
            to(o.day + 1)
            // (The ordinary blocks of the day are in the log too.)
            val b = team.scrimLog.lastOrNull { it.day == o.day && it.opp == o.partner }
            println("STAGE rehearsed: ${b?.let { "${it.picks} ${it.styles}" }} news ${w.news.lastOrNull { it.title == "Practice cancelled" && it.day == o.day }?.title}")
            if (w.news.none { it.title == "Practice cancelled" && it.day == o.day }) assertTrue("the block has it", b != null && b.opp == o.partner && (o.row.kind != StageCheck.PICK || b.picks.any { o.row.key in it.split(',') }) && (o.row.kind != StageCheck.STYLE || o.row.key in b.styles))
        }

        // ---------------------------------------------------------------- the window: loans go out, clubs fill gaps
        to(Dates.day(2028, 1, 2))
        assertTrue(Market.inWindow(w, team))
        val t = Catalogue.get("lol")
        val kids = w.players.filter { it.titleId == "lol" && !it.retired && it.teamId < 0 && Dates.ageAt(it.birth, w.day) in 17..20 && it.preContractTeam < 0 }.sortedByDescending { it.ca }.take(2)
        for (p in kids) { p.teamId = team.id; team.roster.add(p.id); p.contractEnd = 2030; p.salary = Economy.expectedSalary(p, "lol", team.region) }
        rule.runOnIdle { vm.edit(); vm.go(Screen.Loans(kids[0].id)) }; await("A loan for ${kids[0].handle}"); await("Send there"); shot("loan-places")
        val places = LoanCheck.places(w, kids[0], team); println("LOAN places for ${kids[0].handle} %.0f: ${places.size}, starts at ${places.count { it.starts }}: ${places.take(3).map { w.teams[it.team].name }}".format(kids[0].ca))
        assertTrue(places.isNotEmpty()); places.zipWithNext { a, b -> assertTrue(a.starts || !b.starts) }
        tap("Send there"); rule.runOnIdle { assertEquals(team.id, kids[0].loanFrom); assertEquals(places[0].team, kids[0].teamId) }
        // (The second one goes where they will not play.)
        val bench = LoanCheck.places(w, kids[1], team).lastOrNull { !it.starts } ?: LoanCheck.places(w, kids[1], team).last()
        assertTrue(Deals.loanOut(w, kids[1].id, to = bench.team).ok); assertEquals(2, w.loanNotes.size)
        assertEquals(setOf(kids[0].id, kids[1].id), LoanCheck.out(w).map { it.id }.toSet())
        val text = LoanCheck.held(w, kids[0]); assertNull("the window is open: $text", text)

        var chains = 0; var shotOf = false; val proofs = HashMap<String, Int>()
        while (w.day < Dates.day(2028, 1, 31)) {
            Advance.day(w)
            for (c in MoveChain.recent(w, "lol", emptySet(), 1)) { chains++; checkChain(w, c); for (l in c.links) proofs.merge("${l.how}/${l.proof}", 1, Int::plus)
                if (chains <= 6) println("CHAIN ${w.players[c.player].handle} ${w.teams[c.from].short} → ${w.teams[c.to].short}: " + c.links.joinToString(" ") { MoveChain.tell(w, it) }) }
            if (!shotOf) Social.feed(w, "lol").firstOrNull { (it.chain?.links?.size ?: 0) >= 2 }?.let { shotOf = true
                page(Screen.Social); reach("Who fills the gap"); nodes("Who fills the gap")[0].performScrollTo(); shot("move-chain"); page(Screen.Market); PageShots.quiet(rule) }
        }
        println("CHAIN seen $chains: $proofs, pictured $shotOf")
        assertTrue("chains in the window", chains > 0)

        // ---------------------------------------------------------------- the months
        to(Dates.day(2028, 4, 2))
        val notes = w.loanNotes.filter { it.player == kids[0].id }
        println("LOAN notes " + kids.map { p -> p.handle to w.loanNotes.filter { it.player == p.id }.map { "${Dates.short(it.day)} ${it.started}/${it.games} ${it.roles}" } })
        val mail = w.inbox.filter { LoanCheck.wrote(it) }; println("LOAN mail " + mail.map { it.subject + ": " + it.body.replace("\n", " / ") })
        assertEquals("one note a month and the first", 4, notes.size); assertTrue(mail.isNotEmpty() && mail.size <= 3)
        for (p in kids) {
            val x = LoanCheck.read(w, p); val club = w.teams[p.teamId]; val since = w.loanNotes.first { it.player == p.id }.day
            val played = w.fixtures.filter { it.done && it.day >= since && (it.a == club.id || it.b == club.id) }
            assertEquals("${p.handle}: games of ${club.name}", played.sumOf { it.scoreA + it.scoreB }, x.games)
            assertEquals("${p.handle}: started", played.sumOf { f -> BoxStore.get(w, f.id)!!.games.count { g -> g.lines.any { it.playerId == p.id } } }, x.started)
        }
        page(Screen.Loans()); await("Games started"); await("Month"); shot("loans"); page(Screen.Squad); reach("Out on loan"); nodes("Out on loan")[0].performScrollTo(); shot("loans-squad")
        assertNotNull(LoanCheck.held(w, kids[1])); assertFalse(LoanCheck.recall(w, kids[1]).ok)

        to(Dates.day(2028, 6, 3))
        val p = kids[1]; assertNull(LoanCheck.held(w, p)); val was = p.teamId
        val better = LoanCheck.places(w, p, team).first(); val sent = LoanCheck.move(w, p, better.team); println("LOAN move ${p.handle}: ${sent.text}")
        assertTrue(sent.ok && p.teamId == better.team && p.loanFrom == team.id && p.id !in w.teams[was].roster && p.id in w.teams[better.team].roster && p.id !in team.roster)
        assertEquals(listOf(w.day), w.loanNotes.filter { it.player == p.id }.map { it.day })
        val home = LoanCheck.recall(w, p); println("LOAN home: ${home.text}")
        if (home.ok) { assertTrue(p.teamId == team.id && p.loanFrom < 0 && p.id in team.roster && w.loanNotes.none { it.player == p.id }) }
        page(Screen.Loans()); await("Find another club"); tap("Find another club"); await("Send there"); shot("loans-window")
        // The end of the year: everybody is home and nothing is left behind.
        to(Dates.day(2029, 1, 2)); assertTrue(kids.none { it.loanFrom >= 0 }); assertTrue(w.loanNotes.isEmpty() || LoanCheck.out(w).isNotEmpty()); assertTrue(t.isMoba)
    }

    /** The counts again, straight from the log and the box scores. */
    private fun checkStage(w: World, team: Team, v: StageCheck.View) {
        val t = Catalogue.get("lol")
        val stage = HashMap<String, IntArray>(); val scrims = HashMap<String, IntArray>(); var games = 0
        for (f in w.fixtures) if (f.done && f.day >= v.since && (f.a == team.id || f.b == team.id)) { val side = if (f.a == team.id) 0 else 1
            for (g in BoxStore.get(w, f.id)!!.games) { games++; assertTrue("strategies are written down", StageCheck.style(t, g, 0) != null && StageCheck.style(t, g, 1) != null)
                for (l in g.lines) if (l.team == side) stage.getOrPut(l.charId) { IntArray(2) }.let { it[0]++; if (g.winner == side) it[1]++ } } }
        for (b in team.scrimLog) if (b.day >= v.since) for ((g, line) in b.picks.withIndex()) for (c in line.split(',')) if (c.isNotBlank()) scrims.getOrPut(c) { IntArray(2) }.let { it[0]++; if (b.results.getOrNull(g) == 'W') it[1]++ }
        assertTrue("official games", games > 0)
        for (r in v.rows.filter { it.kind == StageCheck.PICK }) {
            assertEquals(r.key, (stage[r.key] ?: IntArray(2)).toList(), listOf(r.stage.games, r.stage.wins)); assertEquals(r.key, (scrims[r.key] ?: IntArray(2)).toList(), listOf(r.scrims.games, r.scrims.wins))
            assertTrue(r.scrims.games == 0 || r.scrims.level in 20.0..99.0)
        }
        assertEquals((stage.keys + scrims.keys).size, v.rows.count { it.kind == StageCheck.PICK })
        assertEquals(games, v.rows.filter { it.kind == StageCheck.STYLE }.sumOf { it.stage.games })
    }

    /** Every step of a chain is a completed move, or somebody who was there; what is said to have been played was played. */
    private fun checkChain(w: World, c: MoveChain.Chain) {
        assertTrue(w.transfers.any { it.playerId == c.player && it.toTeam == c.to && it.day == c.day }); assertTrue(c.from != c.to)
        assertTrue(c.links.isNotEmpty() && c.links.map { it.club }.toSet().size == c.links.size)
        assertEquals(c.from, c.links[0].club); assertEquals(c.player, c.links[0].gone)
        for ((a, b) in c.links.zipWithNext()) { assertEquals(a.by, b.gone); assertEquals(a.from, b.club) }
        for (l in c.links) {
            val team = w.teams[l.club]; if (l.by < 0) { assertEquals(MoveChain.Proof.OPEN, l.proof); continue }
            val p = w.players[l.by]; assertEquals("${p.handle} is there", team.id, p.teamId)
            if (l.how == "signed" || l.how == "loan") assertTrue(w.transfers.any { it.playerId == p.id && it.toTeam == team.id && it.day == l.day })
            if (l.proof == MoveChain.Proof.LINEUP || l.proof == MoveChain.Proof.PLAYED) assertEquals(p.id, team.lineup[l.slot])
            if (l.proof == MoveChain.Proof.PLAYED) assertTrue(w.fixtures.any { f -> f.done && f.day >= l.day && (f.a == team.id || f.b == team.id) && BoxStore.get(w, f.id)!!.games.any { g -> g.lines.any { it.playerId == p.id } } })
        }
    }
}
