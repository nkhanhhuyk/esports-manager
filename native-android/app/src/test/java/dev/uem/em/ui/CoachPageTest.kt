package dev.uem.em.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import dev.uem.em.TestData
import dev.uem.em.core.Dates
import dev.uem.em.core.Rng
import dev.uem.em.game.Advance
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.CoachBook
import dev.uem.em.mgmt.StaffYearly
import dev.uem.em.mgmt.Staffing
import dev.uem.em.mgmt.Yearly
import dev.uem.em.model.Staff
import dev.uem.em.model.StaffSpell
import dev.uem.em.model.World
import dev.uem.em.persist.SaveStore
import dev.uem.em.titles.Catalogue
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.math.abs

/**
 * A coach's page like a player's (the owner, 23 Dec 2026): the years of every job, the teams coached with the win
 * percentage by season and by club, how their teams play, ratings by year and, for a former player, the playing career.
 * One League of Legends career of a full season and the first months of the next.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h2400dp-port-xxhdpi")
class CoachPageTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    companion object {
        private val w: World by lazy {
            TestData.init(); Pics.init(TestData.source); Pics.online = false
            // (A page of the app opened by an earlier test leaves its box score folder attached.)
            BoxStore.clear(); BoxStore.store = null
            WorldGen.create(TestData.source, "coach-page", "C", Dates.day(2026, 11, 21), titles = listOf("lol")).also {
                it.simDetail = "fast"
                Advance.run(it, Dates.day(2028, 2, 20) - it.day)
            }
        }
        /** The seasons in which this coach played series, with their club then. */
        private class Seen(val season: Int, val team: Int, val spell: Int, val role: String, val won: Boolean, val mine: Int, val theirs: Int)

        /** The record worked out the plain way: every series, and the job the coach had with one of its teams that day. */
        private fun count(w: World, s: Staff): List<Seen> = w.fixtures.filter { it.done }.mapNotNull { f ->
            listOf(f.a, f.b).firstNotNullOfOrNull { team ->
                val i = s.spells.indexOfLast { it.role in Staffing.COACHING && it.teamId == team && f.day >= it.from && (it.to < 0 || f.day <= it.to) }
                if (i < 0) null else Seen(w.comps[f.compId].season, team, i, s.spells[i].role, f.winner == team, if (team == f.a) f.scoreA else f.scoreB, if (team == f.a) f.scoreB else f.scoreA)
            }
        }
    }

    private fun same(what: String, want: List<Seen>, got: CoachBook.Tally) {
        assertEquals("$what: series won", want.count { it.won }, got.w)
        assertEquals("$what: series lost", want.count { !it.won }, got.l)
        assertEquals("$what: games won", want.sumOf { it.mine }, got.gw)
        assertEquals("$what: games lost", want.sumOf { it.theirs }, got.gl)
    }

    private fun sum(what: String, book: CoachBook, parts: List<CoachBook.Tally>) {
        val t = CoachBook.Tally(); parts.forEach { t.add(it) }
        assertEquals("$what adds up", listOf(book.total.w, book.total.l, book.total.gw, book.total.gl), listOf(t.w, t.l, t.gw, t.gl))
    }

    @Test
    fun everySeriesIsCounted() {
        assertEquals("the second season runs", 2028, w.season)
        val coaches = w.staff.filter { CoachBook.coached(it) }
        assertTrue("${coaches.size} coaches", coaches.size > 200)
        // Those with several jobs, and head coaches of top clubs.
        val picked = coaches.sortedByDescending { s -> s.spells.size * 100 + s.rep }.take(40)
        var titles = 0; var moved = 0
        for (s in picked) {
            val want = count(w, s); val book = CoachBook.read(w, s)
            same(s.name(), want, book.total)
            for (ln in book.lines) same("${s.name()} in ${ln.season}", want.filter { it.season == ln.season && it.team == ln.team }, ln.all)
            for (c in book.clubs) same("${s.name()} at ${w.teams[c.team].name}", want.filter { it.team == c.team }, c.all)
            for ((i, t) in book.spells.withIndex()) if (t != null) same("${s.name()}'s job ${i + 1}", want.filter { it.spell == i }, t)
            sum("by season", book, book.lines.map { it.all }); sum("by club", book, book.clubs.map { it.all })
            sum("by kind", book, book.kinds.map { it.second }); sum("by length", book, book.lengths.map { it.second })
            sum("by opponent", book, book.foes.map { it.second }); sum("by event", book, book.events.map { it.all })
            assertTrue("coaches met are head coaches of other clubs", book.rivals.all { (id, _) -> id != s.id && w.staff[id].spells.any { it.role == "head-coach" } })
            // The same titles as the honours list.
            val won = Staffing.honours(w, s).filter { it.trophy && !it.past }.map { it.compId }.toSet()
            assertEquals("${s.name()}'s titles", won, book.events.filter { it.title }.map { it.comp }.toSet())
            assertEquals("titles by season", won.size, book.lines.sumOf { it.titles }); assertEquals("titles by club", won.size, book.clubs.sumOf { it.titles })
            titles += won.size; if (book.clubs.size > 1) moved++
            // Runs of wins are within the record; the expectation lies between no and every series.
            assertTrue((book.bestRun?.n ?: 0) <= book.total.w && (book.worstRun?.n ?: 0) <= book.total.l)
            assertTrue("expected ${book.expected} of ${book.rated}", book.expected >= 0 && book.expected <= book.rated && book.rated <= book.total.series)
        }
        assertTrue("titles among them", titles > 0)
        assertTrue("and coaches of more than one club", moved > 0)
    }

    @Test
    fun jobsAndRolesAreKeptApart() {
        // Half a season as head coach of one club, then an assistant at another.
        val clubs = w.teams.filter { it.leagueId >= 0 && w.leagues[it.leagueId].tier == 1 && it.parentId < 0 && it.history.any { h -> h.season == 2027 } }.take(2)
        val s = Staffing.create(w, Rng.of("two-jobs"), "assistant-coach", "KR", "lol", 60.0)
        s.spells.add(StaffSpell(clubs[0].id, "head-coach", Dates.day(2026, 12, 1), Dates.day(2027, 5, 31), "replaced"))
        s.spells.add(StaffSpell(clubs[1].id, "assistant-coach", Dates.day(2027, 6, 1)))
        w.staff.add(s)
        try {
            val want = count(w, s)
            val all = CoachBook.read(w, s); val head = CoachBook.read(w, s, headOnly = true)
            assertEquals("two lines in 2027, one in 2028", listOf(2028 to clubs[1].id, 2027 to clubs[1].id, 2027 to clubs[0].id), all.lines.map { it.season to it.team })
            same("all jobs", want, all.total)
            same("as head coach", want.filter { it.role == "head-coach" }, head.total)
            assertEquals(listOf(clubs[0].id), head.clubs.map { it.team })
            assertEquals("the jobs' own records count both", all.spells.map { it!!.series }, head.spells.map { it!!.series })
            // The league table counts for the club they were at when the season ended.
            assertEquals(0, all.lines.single { it.team == clubs[0].id }.league)
            assertEquals(clubs[1].history.last { it.season == 2027 && it.compId < 0 }.position, all.lines.single { it.season == 2027 && it.team == clubs[1].id }.league)
            // An event they left in the middle is not theirs to have won or lost.
            for (ev in head.events) if (!ev.stayed) assertTrue(!ev.title && !ev.final)
        } finally { w.staff.remove(s) }
    }

    @Test
    fun stylesAndDraftsAreMeasured() {
        val champion = w.comps.first { it.season == 2027 && it.done && it.leagueId >= 0 && w.leagues[it.leagueId].tier == 1 && it.placements.isNotEmpty() }.placements.first()
        val s = w.staff.filter { it.role == "head-coach" && it.spells.any { sp -> sp.role == "head-coach" && sp.teamId == champion && sp.from < Dates.day(2027, 6, 1) } }.maxBy { CoachBook.read(w, it).total.series }
        val book = CoachBook.read(w, s)
        assertTrue("${book.measured} games measured", book.measured > 20)
        for (k in listOf("fights", "deaths", "lead", "fb", "objectives", "vision", "age", "used")) assertNotNull("measures $k", book.traits.firstOrNull { it.key == k })
        assertTrue("every number is a number", book.traits.none { it.own.contains("NaN") || it.field.contains("NaN") || it.diff.contains("NaN") || it.weight.isNaN() })
        // First bloods of the others average half: what one team takes the other gives.
        val fb = book.traits.first { it.key == "fb" }.field.removeSuffix("%").toDouble()
        assertTrue("the others' first bloods: $fb %", fb in 44.0..56.0)
        assertEquals("shares of the damage", 100.0, book.shares.sumOf { it.own }, 0.01)
        assertEquals(100.0, book.shares.sumOf { it.field }, 0.01)
        assertEquals("five positions", 5, book.shares.size)
        assertTrue("players they worked with", book.players.size >= 5 && book.players.first().gp > 20)

        val d = book.detail(w, 2027)
        val games = book.lines.filter { it.season == 2027 }.sumOf { it.all.games }
        assertEquals("every box score read", d.of, d.read)
        assertEquals(games, d.games)
        assertEquals("five heroes a game", games * 5, d.heroes.sumOf { it.gp })
        assertEquals("one side or the other", games, d.first.series + d.second.series)
        assertEquals(book.lines.filter { it.season == 2027 }.sumOf { it.all.gw }, d.first.w + d.second.w)
        assertTrue("wins of ${d.winLen} s, the quickest ${d.quickest} s", d.quickest in 600..d.winLen && d.winLen in 1200..3000)
        assertTrue("bans", d.bans.sumOf { it.second } in games * 3..games * 5)
    }

    @Test
    fun ratingsAreKeptEverySeason() {
        val employed = w.staff.filter { !it.retired && it.teamId >= 0 && it.spells.any { sp -> sp.from < Dates.day(2027, 11, 1) } }
        assertTrue(employed.size > 200)
        for (s in employed) {
            val r = StaffYearly.rows(s)
            assertEquals("${s.name()}: one season so far", listOf(2027), r.map { it.season })
            assertTrue(r[0].ability in 1..100 && r[0].rep in 0..100 && r[0].attrs.size == Staffing.ATTRS.size && r[0].attrs.all { it in 0..100 })
        }
        assertTrue("head coaches' game plans", employed.count { StaffYearly.rows(it)[0].style in Catalogue.get("lol").styles } > 100)
        // A season's row is written once; the save keeps the rows.
        val s = employed.first()
        val before = s.yearly
        StaffYearly.snapshot(w, s); StaffYearly.snapshot(w, s)
        assertEquals(listOf(2027, 2028), StaffYearly.rows(s).map { it.season })
        val dir = File("build/coach-page-save").apply { deleteRecursively(); mkdirs() }
        val store = SaveStore(dir)
        store.save("slot1", w)
        val again = store.load("slot1").staff[s.id]
        assertArrayEquals(s.yearly, again.yearly)
        assertEquals(s.quality.toInt(), StaffYearly.rows(again).last().ability, 1)
        s.yearly = before
        dir.deleteRecursively()
    }

    /** A career from an older build has no records of its earlier seasons: what is worked out for them must be close. */
    @Test
    fun seasonsBeforeTheRecordsAreWorkedOut() {
        val employed = w.staff.filter { !it.retired && it.teamId >= 0 && it.spells.any { sp -> sp.from < Dates.day(2027, 11, 1) } }
        val ability = ArrayList<Int>(); val rep = ArrayList<Int>()
        for (s in employed) {
            val kept = s.yearly
            val then = StaffYearly.rows(s).single()
            assertTrue("${s.name()}: everything is recorded", StaffYearly.before(w, s).isEmpty())
            s.yearly = ByteArray(0)
            val about = try { StaffYearly.before(w, s).single() } finally { s.yearly = kept }
            assertEquals(2027, about.season); assertTrue(about.estimated)
            assertEquals("${s.name()}'s role", then.role, about.role)
            ability.add(about.ability - then.ability); rep.add(about.rep - then.rep)
            assertTrue("${s.name()}: ability ${about.ability}, it was ${then.ability}", abs(about.ability - then.ability) <= 4)
        }
        assertTrue("ability off by ${ability.map { abs(it) }.average()} on average", ability.map { abs(it) }.average() < 1.0)
        assertTrue("ability ${ability.average()} too high or low", abs(ability.average()) < 0.4)
        assertTrue("reputations that are more than a point off: ${rep.count { abs(it) > 1 }} of ${rep.size}", rep.count { abs(it) > 1 } <= rep.size / 20)
    }

    private fun assertEquals(want: Int, got: Int, off: Int) = assertTrue("$got, not $want", abs(want - got) <= off)

    @Test
    fun playersGrowUnderThem() {
        val s = w.staff.first { it.role == "head-coach" && it.teamId >= 0 && it.spells.last().from <= Dates.day(2026, 12, 31) && w.leagues.getOrNull(w.teams[it.teamId].leagueId)?.tier == 1 }
        val roster = w.teams[s.teamId].history.last { it.season == 2027 && it.compId < 0 }.roster.toSet()
        // A year before: everybody 3 lower, their own players 8 lower.
        val kept = w.players.associate { it.id to it.yearly }
        try {
            for (p in w.players) if (p.yearly.size == Yearly.STRIDE) {
                val row = p.yearly.copyOf(); row[0] = (row[0] - 1).toByte(); row[1] = (row[1] - if (p.id in roster) 8 else 3).coerceAtLeast(1).toByte()
                p.yearly = row + p.yearly
            }
            val g = CoachBook.read(w, s).growth
            assertNotNull("measured", g)
            assertTrue("${g!!.n} of ${roster.size} players", g.n in 3..roster.size)
            assertTrue("theirs ${g.own}, others ${g.field}", g.own > g.field + 2 && g.field > 1)
        } finally { for (p in w.players) kept[p.id]?.let { p.yearly = it } }
        assertEquals("nothing to compare in a first season", null, CoachBook.read(w, s).growth)
    }

    // ------------------------------------------------------------------ the page

    /** The owner, 30 Dec 2026: "why is peyz position dashed out LOL. this is in the coaches page. just put in which position he played". */
    @Test
    fun playersKeepThePositionTheyHadThen() {
        val s = w.staff.filter { it.titleId == "lol" && it.role == "head-coach" && CoachBook.coached(it) }.maxBy { CoachBook.read(w, it).total.series }
        val lanes = dev.uem.em.titles.Catalogue.get("lol").roles.map { it.id }
        val before = CoachBook.read(w, s).players
        assertTrue("${before.size} players of ${s.name()}", before.size >= 5)
        for (m in before) assertTrue("${w.players[m.id].handle}: ${m.role}", m.role in lanes)
        // The player with the most games starts again in another game: with this coach they still played what they played.
        val m = before.maxBy { it.gp }; val p = w.players[m.id]; val was = p.titleId
        dev.uem.em.mgmt.GameChanges.change(w, p, "valorant", 1)
        assertTrue("${p.handle} plays VALORANT now", was == "lol" && p.titleId == "valorant" && p.roles.none { it in lanes })
        val after = CoachBook.read(w, s).players
        assertEquals("the same players", before.map { it.id to it.gp }, after.map { it.id to it.gp })
        assertEquals("the same positions", before.map { it.role }, after.map { it.role })
    }

    private fun nodes(text: String, sub: Boolean = false) = rule.onAllNodes(hasText(text, substring = sub), useUnmergedTree = true).fetchSemanticsNodes()
    private fun shown(text: String, sub: Boolean = false) = nodes(text, sub).isNotEmpty()
    private fun tappable(n: SemanticsNode): Boolean { var x: SemanticsNode? = n; while (x != null) { if (x.config.getOrNull(SemanticsActions.OnClick) != null) return true; x = x.parent }; return false }

    private fun tab(name: String) {
        rule.onNode(SemanticsMatcher("the tab $name") { it.config.getOrNull(SemanticsProperties.TestTag) == "tab:$name" }, useUnmergedTree = true).performScrollTo().performClick()
        rule.waitForIdle()
    }

    private fun waitFor(text: String, sub: Boolean = false) {
        try { rule.waitUntil(30_000) { shown(text, sub) } }
        catch (e: Throwable) { throw AssertionError("\"$text\" is not on the page: " + texts().joinToString(" | ").take(1500), e) }
        rule.waitForIdle()
    }

    private fun texts() = rule.onAllNodes(SemanticsMatcher("a text") { it.config.getOrNull(SemanticsProperties.Text) != null }, useUnmergedTree = true).fetchSemanticsNodes()
        .map { n -> n.config[SemanticsProperties.Text].joinToString("") { it.text } }

    /** With UEM_SHOTS=1: a picture of the page as it is (build/owner-shots/coach-NAME.png). */
    private fun shot(name: String) {
        if (System.getenv("UEM_SHOTS") != "1") return
        repeat(4) { rule.waitForIdle(); Thread.sleep(100) }
        val v = rule.activity.window.decorView
        val bmp = android.graphics.Bitmap.createBitmap(v.width, v.height, android.graphics.Bitmap.Config.ARGB_8888)
        v.draw(android.graphics.Canvas(bmp))
        File("build/owner-shots").apply { mkdirs() }.resolve("coach-$name.png").outputStream().use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun thePageShowsACareer() {
        UiDefaults.tab = 0
        val vm = GameVm(ApplicationProvider.getApplicationContext())
        vm.setWorldForTest(w)
        w.spectator = true
        vm.tab(Screen.Home)
        rule.setContent { AppRoot(vm) {} }
        rule.waitForIdle()

        // A coach who has moved: the years of every job, the record by season and club.
        val s = w.staff.filter { !it.retired && it.role == "head-coach" && it.spells.count { sp -> sp.role == "head-coach" } >= 2 }.maxBy { CoachBook.read(w, it).total.series }
        val book = CoachBook.read(w, s)
        rule.runOnIdle { vm.go(Screen.Staff(s.id)) }
        shot("overview")
        waitFor("${book.total.w}–${book.total.l}", sub = true)
        tab("Career"); shot("career")
        for (sp in s.spells) waitFor("${Dates.format(sp.from)} – ${if (sp.to < 0) "now" else Dates.format(sp.to)}", sub = true)
        tab("Record")
        for (card in listOf("Coaching record", "By season", "By club", "By kind of event", "Events", "Opponents", "Against other head coaches")) waitFor(card)
        shot("record")
        for (ln in book.lines) assertTrue("the season ${ln.season}", shown("${ln.season}") && shown("${ln.all.w}–${ln.all.l}"))
        for (c in book.clubs) assertTrue("${w.teams[c.team].name} opens its page", nodes(w.teams[c.team].short).any { tappable(it) })
        tab("Style of play")
        waitFor("How their teams play"); waitFor("Coaching school"); waitFor("Drafts and games"); waitFor("Where the damage comes from"); waitFor("Players they worked with")
        waitFor("Average win"); shot("style")
        tab("Ratings by year")
        waitFor("2028 (now)"); shot("ratings"); assertTrue("last season's row", shown("2027"))
        for (a in Staffing.ATTRS) assertTrue(a, shown(a.uppercase()))
        tab("Honours"); waitFor("Legacy"); shot("honours")

        // A real coach who played before: the clubs of both careers with their years.
        val score = w.staff.first { it.real && it.handle == "Score" }
        rule.runOnIdle { vm.go(Screen.Staff(score.id)) }
        rule.waitForIdle()
        tab("Career"); waitFor("Career before the save"); shot("score-career"); assertTrue("coached Gen.G", shown("Gen.G", sub = true))
        assertTrue("a job's years", shown("2021", sub = true))
        tab("Playing career"); waitFor("As a player"); shot("score-played")
        assertTrue("played for kt", shown("kt rolster", sub = true) || shown("KT Rolster", sub = true))
        assertTrue("in 2012", shown("2012", sub = true))

        // A coach whose records have them beside the head coach in some years and in charge in others.
        val tom = w.staff.first { it.real && it.handle == "Tom" && it.titleId == "lol" }
        rule.runOnIdle { vm.go(Screen.Staff(tom.id)) }
        rule.waitForIdle()
        tab("Career"); waitFor("Coaching staff, head coach in 2023 and 2026")

        // The profile of a real player who has not moved gives the month they really came to the club.
        val stays = w.players.filter { it.real && it.titleId == "lol" && !it.retired && realSince(w, it) != null }
        assertTrue("${stays.size} real players with a known month", stays.size > 40)
        val still = stays.maxBy { it.ca }
        rule.runOnIdle { vm.go(Screen.Player(still.id)) }
        rule.waitForIdle()
        tab("Overview"); waitFor("At the club since"); waitFor(realSince(w, still)!!)

        // A former player of this world: their games, clubs and ratings as a player.
        fun games(id: Int) = w.players[id].stats.sumOf { it.gp }
        val ex = w.staff.firstOrNull { it.playerId >= 0 && games(it.playerId) > 20 } ?: run {
            // Nobody has yet: the player without a club who played the most ends their career and becomes a coach.
            val p = w.players.filter { it.teamId < 0 && it.id !in w.staff.map { s -> s.playerId } }.maxBy { games(it.id) }
            if (!p.retired) p.retiredSeason = 2027
            (1..200).firstNotNullOf { Staffing.fromPlayer(w, p, Rng.of(it.toString())) }
        }
        rule.runOnIdle { vm.go(Screen.Staff(ex.id)) }
        rule.waitForIdle()
        tab("Playing career"); waitFor("As a player")
        val p = w.players[ex.playerId]
        waitFor("${p.stats.sumOf { it.w }}–${p.stats.sumOf { it.gp - it.w }}", sub = true)
        shot("ex-played")
        assertTrue("statistics by team", shown("League of Legends by team")); assertTrue("ratings as a player", shown("Ratings by year"))
        assertTrue("their player page", nodes(p.handle).any { tappable(it) })

        // Somebody who never coached has no record or style of play.
        val scout = w.staff.first { it.role == "physio" && it.spells.none { sp -> sp.role in Staffing.COACHING } && it.playerId < 0 }
        rule.runOnIdle { vm.go(Screen.Staff(scout.id)) }
        rule.waitForIdle()
        val tabs = rule.onAllNodes(SemanticsMatcher("tab") { it.config.getOrNull(SemanticsProperties.TestTag)?.startsWith("tab:") == true }, useUnmergedTree = true).fetchSemanticsNodes().map { it.config[SemanticsProperties.TestTag] }
        assertEquals(listOf("tab:Overview", "tab:Career", "tab:Ratings by year", "tab:Honours"), tabs)
    }
}
