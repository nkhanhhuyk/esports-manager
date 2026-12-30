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
import dev.uem.em.comp.Season
import dev.uem.em.core.Dates
import dev.uem.em.core.formatMoney
import dev.uem.em.game.Advance
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Career
import dev.uem.em.mgmt.CoachMarket
import dev.uem.em.mgmt.Staffing
import dev.uem.em.model.StaffMove
import dev.uem.em.model.Team
import dev.uem.em.model.World
import dev.uem.em.model.inSeason
import dev.uem.em.persist.SaveStore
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

/**
 * Coaches on the move (the owner, 30 Dec 2026: "add like transfers for coaches so they can bought out like players but ofc not as often as players. also
 * contract ending or getting sacked. ofc they can renew contracts as well"): a League of Legends career of two seasons, managed at one club.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h2400dp-port-xxhdpi")
class CoachMarketTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    companion object {
        /** Who worked where when the season 2027 ended, and on New Year's Eve. */
        private lateinit var autumn: List<Pair<Int, Int>>
        private lateinit var eve: List<Pair<Int, Int>>
        private lateinit var mine: Team
        /** The clubs that were professional from the first day on: what happened at the others before they went up (or after they went down) is nobody's news. */
        private lateinit var pros: Set<Int>
        private fun jobs(w: World) = w.staff.filter { !it.retired && it.teamId >= 0 }.map { it.id to it.teamId }
        private val w: World by lazy {
            TestData.init(); Pics.init(TestData.source); Pics.online = false
            BoxStore.clear(); BoxStore.store = null
            WorldGen.create(TestData.source, "coach-market", "C", Dates.day(2026, 11, 21), titles = listOf("lol")).also {
                it.simDetail = "fast"
                pros = it.teams.filter { t -> club(t) }.map { t -> t.id }.toSet()
                mine = it.teams.first { t -> t.name == "KT Rolster" || t.name == "kt Rolster" }
                it.userOrg = mine.orgId; it.spectator = false; Career.setupBoard(it)
                Advance.run(it, Season.endDay(2027) - it.day); autumn = jobs(it)
                Advance.run(it, Dates.day(2027, 12, 31) - it.day); eve = jobs(it)
                Advance.run(it, Dates.day(2028, 8, 20) - it.day)
            }
        }
        private fun club(t: Team) = t.active && t.nationalOf.isEmpty() && t.kind.isEmpty() && t.parentId < 0
        private fun top(w: World, t: Team) = club(t) && w.leagues.getOrNull(t.leagueId)?.let { it.tier == 1 && !it.academy } == true
    }

    private fun name(m: StaffMove) = "${Dates.format(m.day)} ${w.staff[m.staffId].name()} ${m.role} ${w.teams.getOrNull(m.fromTeam)?.name} → ${w.teams.getOrNull(m.toTeam)?.name} ${m.kind}"

    @Test
    fun everyKindHappensAndCoachesAreBoughtLessOftenThanPlayers() {
        val year = w.staffMoves.filter { it.day in Dates.day(2027, 1, 2)..Dates.day(2028, 1, 1) && it.role == "head-coach" }
        fun n(k: String, clubs: (Team) -> Boolean = { true }) = year.count { m -> m.kind == k && clubs(w.teams[if (m.fromTeam >= 0) m.fromTeam else m.toTeam]) }
        println("COACHMARKET 2027: " + CoachMarket.KINDS.keys.joinToString { "$it ${n(it)}" })
        for (k in listOf(CoachMarket.BOUGHT, CoachMarket.SIGNED, CoachMarket.EXTENDED, CoachMarket.SACKED, CoachMarket.REPLACED, CoachMarket.ENDED)) assertTrue("nobody ${k}", n(k) > 0)
        assertTrue("sacked during the season too", year.any { it.kind == CoachMarket.SACKED && Dates.month(it.day) in 2..11 })
        val bought = w.staffMoves.count { it.kind == CoachMarket.BOUGHT && Dates.year(it.day) == 2028 }
        val players = w.transfers.inSeason(2028).count { it.fee > 0 }
        assertTrue("$bought coaches bought out in 2028, $players players", bought in 1..players / 2)
        // Between a fifth and three fifths of the top clubs have another head coach than a year before.
        val clubs = w.teams.filter { top(w, it) }
        fun boss(t: Team, day: Int) = w.staff.firstOrNull { s -> s.spells.any { it.role == "head-coach" && it.teamId == t.id && it.from <= day && (it.to < 0 || it.to > day) } }?.id
        val changed = clubs.count { boss(it, Dates.day(2027, 1, 10)) != boss(it, Dates.day(2028, 1, 10)) }
        println("COACHMARKET $changed of ${clubs.size} top clubs changed their head coach in a year; $bought bought out in 2028, $players players")
        assertTrue("$changed of ${clubs.size} top clubs", changed * 5 >= clubs.size && changed * 5 <= clubs.size * 3)
    }

    @Test
    fun theRecordIsWhatHappened() {
        val first = Dates.day(2026, 11, 22)
        assertTrue("in the order of the days", w.staffMoves.zipWithNext().all { (a, b) -> a.day <= b.day })
        // Every job a head coach of a professional club started or lost is written down, once.
        var jobs = 0
        for (s in w.staff) for ((k, x) in s.spells.withIndex()) {
            val t = w.teams[x.teamId]; if (x.role != "head-coach" || !club(t) || t.id !in pros) continue
            if (x.from > first) { jobs++; assertEquals("${s.name()} at ${t.name} from ${Dates.format(x.from)}", 1, w.staffMoves.count { it.staffId == s.id && it.day == x.from && it.toTeam == t.id && it.role == "head-coach" && it.kind != CoachMarket.EXTENDED }) }
            val next = s.spells.getOrNull(k + 1)
            if (x.to > first && next?.from != x.to) assertEquals("${s.name()} left ${t.name} on ${Dates.format(x.to)} (${x.why})", 1, w.staffMoves.count { it.staffId == s.id && it.day == x.to && it.fromTeam == t.id && it.toTeam < 0 })
        }
        assertTrue("$jobs jobs", jobs > 60)
        for (m in w.staffMoves) {
            assertTrue(name(m), m.kind in CoachMarket.KINDS && (m.fromTeam >= 0 || m.toTeam >= 0))
            if (m.toTeam >= 0) assertTrue("${name(m)}: the job is on the person's page", w.staff[m.staffId].spells.any { it.teamId == m.toTeam && (m.kind == CoachMarket.EXTENDED || it.from == m.day) })
            if (m.kind == CoachMarket.BOUGHT) assertTrue("${name(m)}: ${m.fee}", m.fee > 0 && w.teams[m.fromTeam].orgId != w.teams[m.toTeam].orgId) else assertEquals(name(m), 0.0, m.fee, 0.0)
            if (m.kind == CoachMarket.EXTENDED) assertTrue(name(m), m.fromTeam == m.toTeam && m.until >= Dates.year(m.day))
        }
        // The compensation is in both clubs' books (while their books still hold the day).
        var booked = 0
        for (m in w.staffMoves.filter { it.kind == CoachMarket.BOUGHT }) {
            val buyer = w.orgs[w.teams[m.toTeam].orgId]; val seller = w.orgs[w.teams[m.fromTeam].orgId]
            if (buyer.ledger.none { it.day <= m.day } || seller.ledger.none { it.day <= m.day }) continue
            assertTrue("${name(m)}: paid", buyer.ledger.any { it.day == m.day && it.kind == "staff fee" && it.amount == -m.fee })
            assertTrue("${name(m)}: received", seller.ledger.any { it.day == m.day && it.kind == "staff fee" && it.amount == m.fee })
            booked++
        }
        println("COACHMARKET $jobs jobs of head coaches, ${w.staffMoves.size} moves, $booked fees in the books")
    }

    @Test
    fun clubsHaveOneHeadCoachAndYoursAreYourBusiness() {
        for (t in w.teams) if (club(t) && t.leagueId >= 0) {
            val n = Staffing.members(w, t).count { it.role == "head-coach" && it.teamId == t.id }
            if (w.isUserTeam(t.id)) assertTrue("yours: $n", n <= 1) else assertEquals("${t.name}'s head coaches", 1, n)
        }
        // Nobody sacked, bought or replaced somebody of yours; contracts nobody extended ran out.
        val yours = w.staffMoves.filter { it.fromTeam == mine.id && it.day <= Dates.day(2028, 1, 1) }
        assertTrue(yours.joinToString { name(it) }, yours.all { it.kind in listOf(CoachMarket.ENDED, CoachMarket.LEFT, CoachMarket.EXTENDED, CoachMarket.RETIRED) })
        // From the end of the season to New Year nobody moves.
        val quiet = w.staffMoves.filter { it.day in Season.endDay(2027) + 1..Dates.day(2027, 12, 31) }
        assertTrue(quiet.joinToString { name(it) }, quiet.isEmpty())
        assertEquals("the same people everywhere until New Year", autumn, eve)
    }

    @Test
    fun pressureComesFromResults() {
        val seats = CoachMarket.seats(w, "lol", true)
        assertTrue("${seats.size} head coaches", seats.size > 40)
        assertTrue("the ones in danger first", seats.zipWithNext().all { (a, b) -> a.pressure >= b.pressure })
        for (x in seats) { assertTrue(x.pressure in 0..100 && x.won + x.lost >= 4); if (x.place > 0) assertTrue(x.place in 1..x.of && x.should in 1..x.of) }
        fun mean(l: List<CoachMarket.Seat>) = l.map { it.pressure }.average()
        val old = seats.filter { w.day - it.s.joinedDay >= 150 && it.place > 0 }
        val below = old.filter { it.place - it.should >= 3 }; val above = old.filter { it.place - it.should <= -3 }
        println("COACHMARKET pressure: below what the line-up promises ${below.size} × ${"%.0f".format(mean(below))}, above ${above.size} × ${"%.0f".format(mean(above))}")
        if (below.size >= 3 && above.size >= 3) assertTrue("below ${mean(below)}, above ${mean(above)}", mean(below) > mean(above) + 15)
        val x = seats.first(); val one = CoachMarket.seat(w, x.s, x.team)
        assertNotNull(one); assertEquals("the coach's page says the same", x.pressure, one!!.pressure)
    }

    /** A career from before the record gets it from the staff's own clubs; the record is saved. */
    @Test
    fun olderCareersAndSaves() {
        val kept = w.staffMoves.toList()
        fun key(m: StaffMove) = "${m.day} ${m.staffId} ${m.fromTeam} ${m.toTeam} ${m.role} ${m.kind}"
        try {
            w.staffMoves.clear(); CoachMarket.backfill(w)
            // Contracts extended are nowhere else; somebody bought without a fee reads as signed.
            fun always(m: StaffMove) = listOf(m.fromTeam, m.toTeam).all { it < 0 || (it in pros && club(w.teams[it])) }
            val want = kept.filter { it.kind != CoachMarket.EXTENDED && it.role == "head-coach" && always(it) }.map(::key).toSet()
            val got = w.staffMoves.filter { it.role == "head-coach" && always(it) }.map(::key).toSet()
            println("COACHMARKET made again: ${got.size} of ${want.size}, missing ${(want - got).size}, more ${(got - want).size}")
            assertTrue("missing ${(want - got).take(5)}, more ${(got - want).take(5)}", (want - got).size <= want.size / 20 && (got - want).size <= want.size / 20)
            val n = w.staffMoves.size; CoachMarket.backfill(w); assertEquals("only once", n, w.staffMoves.size)
        } finally { w.staffMoves.clear(); w.staffMoves.addAll(kept) }
        val dir = File("build/coach-market-save").apply { deleteRecursively(); mkdirs() }
        SaveStore(dir).save("slot1", w)
        val again = SaveStore(dir).load("slot1")
        assertEquals(kept.map { key(it) + it.fee + " " + it.until }, again.staffMoves.map { key(it) + it.fee + " " + it.until })
        dir.deleteRecursively()
    }

    // ------------------------------------------------------------------ the pages

    private fun nodes(text: String, sub: Boolean = false) = rule.onAllNodes(hasText(text, substring = sub), useUnmergedTree = true).fetchSemanticsNodes()
    private fun shown(text: String, sub: Boolean = false) = nodes(text, sub).isNotEmpty()
    private fun tappable(n: SemanticsNode): Boolean { var x: SemanticsNode? = n; while (x != null) { if (x.config.getOrNull(SemanticsActions.OnClick) != null) return true; x = x.parent }; return false }
    private fun tab(name: String) {
        rule.onNode(SemanticsMatcher("the tab $name") { it.config.getOrNull(SemanticsProperties.TestTag) == "tab:$name" }, useUnmergedTree = true).performScrollTo().performClick()
        rule.waitForIdle()
    }
    private fun texts() = rule.onAllNodes(SemanticsMatcher("a text") { it.config.getOrNull(SemanticsProperties.Text) != null }, useUnmergedTree = true).fetchSemanticsNodes()
        .map { n -> n.config[SemanticsProperties.Text].joinToString("") { it.text } }
    private fun waitFor(text: String, sub: Boolean = false) {
        try { rule.waitUntil(30_000) { shown(text, sub) } }
        catch (e: Throwable) { throw AssertionError("\"$text\" is not on the page: " + texts().joinToString(" | ").take(1500), e) }
        rule.waitForIdle()
    }
    private fun shot(name: String) {
        if (System.getenv("UEM_SHOTS") != "1") return
        repeat(4) { rule.waitForIdle(); Thread.sleep(100) }
        val v = rule.activity.window.decorView
        val bmp = android.graphics.Bitmap.createBitmap(v.width, v.height, android.graphics.Bitmap.Config.ARGB_8888)
        v.draw(android.graphics.Canvas(bmp))
        File("build/owner-shots").apply { mkdirs() }.resolve("market-$name.png").outputStream().use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun thePagesShowThem() {
        UiDefaults.tab = 0
        val vm = GameVm(ApplicationProvider.getApplicationContext())
        vm.setWorldForTest(w)
        vm.tab(Screen.Home)
        rule.setContent { AppRoot(vm) {} }
        rule.waitForIdle()

        // Transfers → Coaches: this year's head coaches on the move, the newest first; who, from where to where, what it cost.
        rule.runOnIdle { vm.go(Screen.Transfers) }
        waitFor("Coaches"); tab("Coaches")
        val rows = w.staffMoves.filter { Dates.year(it.day) == 2028 && it.role == "head-coach" }.sortedByDescending { it.day }
        assertTrue("${rows.size} moves this year", rows.size > 5)
        // (Somebody who left and signed elsewhere on the same day is one line of the list; the sum above it counts both.)
        waitFor("${rows.size} moves", sub = true); shot("coaches")
        val newest = rows.first(); val who = w.staff[newest.staffId].name()
        waitFor(who); assertTrue("$who opens their page", nodes(who).any { tappable(it) })
        assertTrue(CoachMarket.KINDS.getValue(newest.kind), shown(CoachMarket.KINDS.getValue(newest.kind), sub = true))

        tab("Under pressure")
        val first = CoachMarket.seats(w, "lol", true).first()
        waitFor(first.s.name()); waitFor(CoachMarket.security(first.pressure)); shot("pressure")
        assertTrue("${first.team.name} opens its page", nodes(first.team.name).any { tappable(it) })

        // The coach's own page: contract, what they would cost, how secure the job is.
        rule.runOnIdle { vm.go(Screen.Staff(first.s.id)) }
        waitFor("The job"); waitFor("To buy them out"); waitFor("about ${formatMoney(Staffing.compensation(w, first.s))}"); waitFor(CoachMarket.security(first.pressure)); shot("coach")

        // A club's transfers: its coaches of that year too.
        val m = w.staffMoves.last { it.toTeam >= 0 && club(w.teams[it.toTeam]) && it.kind != CoachMarket.EXTENDED && Dates.year(it.day) == 2028 }
        rule.runOnIdle { vm.go(Screen.Team(m.toTeam)) }
        waitFor("Transfer history"); tab("Transfer history")
        waitFor("Coaches and general managers · 2028"); waitFor(w.staff[m.staffId].name()); shot("club")
    }
}
