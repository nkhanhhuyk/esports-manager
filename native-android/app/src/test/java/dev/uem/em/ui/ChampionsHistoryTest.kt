package dev.uem.em.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import dev.uem.em.TestData
import dev.uem.em.comp.Formats
import dev.uem.em.comp.Leagues
import dev.uem.em.core.Dates
import dev.uem.em.core.Rng
import dev.uem.em.game.Advance
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Champions
import dev.uem.em.mgmt.ChampionshipSkins
import dev.uem.em.mgmt.Circuits
import dev.uem.em.mgmt.GameChange
import dev.uem.em.mgmt.PlayerPath
import dev.uem.em.model.CompTier
import dev.uem.em.model.Competition
import dev.uem.em.model.Stage
import dev.uem.em.model.StageType
import dev.uem.em.model.World
import dev.uem.em.titles.Catalogue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The owner's requests of 23 Dec 2026, on one League of Legends career in which two leagues merge after the first season:
 *  - every season's champions of every competition with the roster that won, in position order;
 *  - a split's champion in the Events list opens that split;
 *  - leagues that merged leave the calendar and the lists of the years after (their own years keep them), and no development
 *    event is left without teams; every top league has its University League;
 *  - the championship skins in position order, and MVP skins for the Worlds MVP and the MVP of the final.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h2400dp-port-xxhdpi")
class ChampionsHistoryTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private class Career(val w: World, val first: Int, val merged: Int, val old: List<Int>)

    companion object {
        /** Season one in full, the merger of LCS and CBLOL, and season two until the university finals are over. */
        private val career by lazy {
            TestData.init(); Pics.init(TestData.source); Pics.online = false
            // (A page of the app opened by an earlier test leaves its box score folder attached.)
            BoxStore.clear(); BoxStore.store = null
            val w = WorldGen.create(TestData.source, "champions-history", "C", Dates.day(2026, 11, 21), titles = listOf("lol"))
            w.simDetail = "fast"
            Advance.run(w, 1)
            val first = w.season
            val tf = Formats.of(w, "lol")
            val plan = Leagues.propose(w, Catalogue.get("lol"), tf, Formats.tier1(w, "lol"), "merge", Rng.of("m"), first + 1)!!
            while (w.season == first) Advance.run(w, 7)
            Advance.run(w, Dates.day(first + 1, 6, 1) - w.day)
            Career(w, first, w.leagues.last { it.titleId == "lol" && it.predecessors.containsAll(plan.third) }.id, plan.third)
        }
    }

    private fun nodes(text: String, sub: Boolean = false) = rule.onAllNodes(hasText(text, substring = sub), useUnmergedTree = true).fetchSemanticsNodes()
    private fun shown(text: String, sub: Boolean = false) = nodes(text, sub).isNotEmpty()

    private fun click(n: SemanticsNode) {
        var x: SemanticsNode? = n
        while (x != null) { x.config.getOrNull(SemanticsActions.OnClick)?.action?.let { a -> rule.runOnIdle { a() }; rule.waitForIdle(); return }; x = x.parent }
        error("not tappable")
    }

    private fun linked(n: SemanticsNode) = n.config.getOrNull(SemanticsProperties.Text).orEmpty().any { it.getLinkAnnotations(0, it.length).isNotEmpty() } ||
        generateSequence(n) { it.parent }.any { it.config.contains(SemanticsActions.OnClick) }

    private fun open(w: World): GameVm {
        w.userOrg = w.teams.first { it.titleId == "lol" && it.leagueId >= 0 }.orgId
        dev.uem.em.mgmt.Career.setupBoard(w)
        val vm = GameVm(ApplicationProvider.getApplicationContext())
        vm.setWorldForTest(w)
        UiDefaults.tab = 0
        vm.tab(Screen.Home)
        rule.setContent { AppRoot(vm) {} }
        return vm
    }

    /** A development event of a league (the entry rule names it: "amateur:lol:L3:8"). */
    private fun of(c: Competition, league: Int) = c.entrants.any { ":L$league:" in "$it:" }

    @Test fun mergedLeaguesLeaveTheCalendarOfTheYearsAfter() {
        val c = career; val w = c.w; val next = c.first + 1
        assertEquals(next, w.season)
        for (id in c.old) {
            val l = w.leagues[id]
            assertEquals("${l.short} ended", c.first, l.until)
            // Its own year keeps it, with champions; the years after have nothing of it.
            assertEquals("${l.short}: splits of ${c.first}", 3, w.comps.count { it.leagueId == id && it.season == c.first && it.split > 0 && it.placements.isNotEmpty() })
            val later = w.comps.filter { it.season == next && (it.leagueId == id || of(it, id)) }
            assertTrue("${l.short} still has events in $next: ${later.map { it.name }}", later.isEmpty())
        }
        // Every top league of the year has its universities and its Community Cups, played and won.
        val tops = Circuits.tops(w, "lol")
        assertTrue(c.merged in tops.map { it.id } && c.old.none { o -> tops.any { it.id == o } })
        for (l in tops) for (season in listOf(c.first, next)) {
            if (season == c.first && l.id == c.merged) continue
            val uni = w.comps.filter { it.season == season && it.circuit == Circuits.COLLEGIATE && of(it, l.id) }
            assertEquals("${l.short} $season: one University League", 1, uni.size)
            assertTrue("${uni[0].name}: ${uni[0].teamIds.size} teams", uni[0].teamIds.size >= Circuits.UNIVERSITIES)
            assertTrue("${uni[0].name} was played", uni[0].done && uni[0].placements.isNotEmpty())
            val cups = w.comps.filter { it.season == season && it.circuit == Circuits.AMATEUR && of(it, l.id) && it.stages.last().startDay < w.day - 21 }
            assertTrue("${l.short} $season: Community Cups", cups.size >= 2 && cups.all { it.placements.isNotEmpty() })
        }
        // Nothing is over without having been played, in any season.
        val empty = w.comps.filter { it.status == 2 && it.teamIds.isEmpty() }
        assertTrue("finished without teams: ${empty.map { it.name }}", empty.isEmpty())
        val stuck = w.comps.filter { it.status == 0 && it.startDay < w.day - 14 }
        assertTrue("never started: ${stuck.map { "${it.name} ${Dates.format(it.startDay)}" }}", stuck.isEmpty())

        // A career from the version before: an event planned for a league that had merged is called off the next day, and leaves the lists.
        val ended = w.leagues[c.old[0]]
        val leftover = Competition(w.comps.size, "${ended.short} University League $next", "Uni", "lol", next, CompTier.CHALLENGER,
            entrants = listOf("kind:lol:L${ended.id}:collegiate"), stages = arrayListOf(Stage("Season", StageType.RR, w.day + 30, 3, listOf(3))), startDay = w.day + 30, leagueId = ended.id)
        leftover.circuit = Circuits.COLLEGIATE; leftover.defKey = "lol:L${ended.id}:uni"
        w.comps.add(leftover)
        Circuits.daily(w)
        assertTrue("called off", leftover.status == 2 && leftover.neverPlayed)
    }

    @Test fun everyChampionHasTheRosterThatWon() {
        val c = career; val w = c.w
        val lineup = Catalogue.get("lol").lineup
        val done = w.comps.filter { it.done && it.placements.isNotEmpty() && it.stages.any { s -> s.fixtureIds.isNotEmpty() } }
        assertTrue("${done.size} finished competitions", done.size > 60)
        for (e in done) {
            val squad = Champions.squad(w, e)
            assertEquals("${e.name}: ${squad.all.map { w.players[it].handle }}", lineup.size, squad.starters.size)
            assertEquals(squad.all.size, squad.all.toSet().size)
            for (id in squad.all) assertEquals("${w.players[id].handle} at ${e.name}", e.placements[0], e.pstats[id]!!.teamId)
            // Position order: whoever starts in a position plays it, unless nobody who won does.
            for ((k, role) in lineup.withIndex()) {
                val mine = Champions.rolesIn(w.players[squad.starters[k]], "lol")
                assertTrue("${e.name} $role: ${w.players[squad.starters[k]].handle} $mine", role == mine.firstOrNull() || squad.all.none { Champions.rolesIn(w.players[it], "lol").firstOrNull() == role })
            }
            // The most used player of a position starts, the others are listed as substitutes, most games first.
            assertEquals(squad.subs, squad.subs.sortedByDescending { e.pstats[it]!!.gp })
        }
        // A player who changes games keeps the position they won in.
        val worlds = w.comps.first { it.defKey == "lol:worlds" && it.done }
        val before = Champions.squad(w, worlds).all
        val p = w.players[before[1]]
        val roles = p.roles.toList()
        try {
            p.path = (p.path ?: PlayerPath()).also { it.gameChange = GameChange(w.day, "lol", roles, p.mainRole, emptyMap(), emptyMap(), emptyMap(), 0.0) }
            p.titleId = "hok"
            assertEquals(before, Champions.squad(w, worlds).all)
        } finally { p.titleId = "lol"; p.path!!.gameChange = null }
    }

    @Test fun skinsOfTheChampionsAndTheMvps() {
        val c = career; val w = c.w
        val worlds = w.comps.first { it.defKey == "lol:worlds" && it.done }
        val line = worlds.skinLine!!
        assertEquals("in position order", Champions.squad(w, worlds).all, line.designs.map { it.player })
        // Lines of earlier versions were kept in the order of the players' numbers: shown in position order all the same.
        worlds.skinLine = line.copy(designs = line.designs.sortedBy { it.player })
        assertEquals(line.designs, ChampionshipSkins.history(w, null, null, worlds.id).single().second.designs)
        worlds.skinLine = line

        val finals = finalsMvp(w, worlds)
        assertTrue("MVPs recorded", worlds.mvp >= 0 && finals >= 0)
        assertEquals(listOf("worlds" to worlds.mvp, "finals" to finals), worlds.mvpSkins.map { it.kind to it.player })
        val final = worlds.stages.flatMap { it.bracket }.last { it.isFinal }.fixtureId
        val heroes = BoxStore.get(w, final)!!.games.flatMap { it.lines }.filter { it.playerId == finals }.map { it.charId }.toSet()
        for (s in worlds.mvpSkins) {
            assertTrue("${s.kind}: ${s.handle} ${s.name}", s.target in Catalogue.get("lol").charIndex && s.sold > 0 && s.revenue == 5 * s.sold)
            assertEquals(worlds.pstats[s.player]!!.teamId, s.team)
            // None of the champions' skins, unless the event's MVP played for another team.
            if (s.kind == "finals" || s.team == line.team) assertTrue("${s.kind} ${s.name}", line.designs.none { it.target == s.target })
        }
        assertEquals("the champions' skins are all different", line.designs.size, line.designs.map { it.target }.distinct().size)
        if (worlds.mvpSkins.first().team == line.team) assertEquals("two MVP skins", 2, worlds.mvpSkins.map { it.target }.distinct().size)
        val fs = worlds.mvpSkins.last()
        assertTrue("${fs.name}: played in the final ($heroes)", fs.target in heroes || heroes.all { h -> line.designs.any { it.target == h } })
        assertTrue("one announcement", w.news.count { it.title.startsWith("MVP skins released") } == 1)
        assertTrue(ChampionshipSkins.mvpHistory(w, fs.team, null).any { it.first == worlds.id } && ChampionshipSkins.mvpHistory(w, null, fs.player).single { it.first == worlds.id }.second.any { it.kind == "finals" })
        // Championships from before the feature get theirs once, without sales.
        val kept = worlds.mvpSkins
        val org = w.orgs[w.teams[fs.team].orgId]
        val money = org.balance; val fans = org.fans; val news = w.news.size
        worlds.mvpSkins = emptyList()
        ChampionshipSkins.backfill(w)
        assertEquals(kept.map { it.kind to it.player }, worlds.mvpSkins.map { it.kind to it.player })
        assertTrue(worlds.mvpSkins.all { it.sold == 0 && it.revenue == 0 && it.target.isNotEmpty() })
        assertEquals(money, org.balance, 0.0); assertEquals(fans, org.fans, 0.0); assertEquals(news, w.news.size)
        worlds.mvpSkins = kept
    }

    @Test fun theHistoryTabNamesEverySeasonsWinners() {
        val c = career; val w = c.w
        val vm = open(w)
        val splits = w.comps.filter { it.season == c.first && it.leagueId >= 0 && it.split > 0 && it.tier == CompTier.LEAGUE }.groupBy { it.leagueId }
        val lck = splits.entries.first { w.leagues[it.key].short == "LCK" }.value.sortedBy { it.split }
        for (e in listOf(lck.last(), w.comps.first { it.defKey == "lol:worlds" && it.done })) {
            UiDefaults.tab = 5
            rule.runOnIdle { vm.go(Screen.Comp(e.id)) }
            rule.waitUntil(30_000) { shown("CHAMPIONS IN THE SAVE") }
            rule.waitForIdle()
            val editions = compFamily(w, e)
            for (ed in editions.take(3)) for (pid in Champions.squad(w, ed).starters) {
                val h = nodes(w.players[pid].handle)
                assertTrue("${ed.name}: ${w.players[pid].handle} of ${w.teams[ed.placements[0]].name} shown", h.isNotEmpty())
                assertTrue("${w.players[pid].handle} is a link", h.any { linked(it) })
            }
            assertTrue("the real history follows", shown("BEFORE THE SAVE (REAL HISTORY)"))
        }
        // The skins of the championship, on its page.
        val worlds = w.comps.first { it.defKey == "lol:worlds" && it.done }
        UiDefaults.tab = 0
        rule.runOnIdle { vm.go(Screen.Comp(worlds.id)) }
        rule.waitUntil(30_000) { shown("MVP skins") }
        assertTrue(shown("Championship skins"))
        for (s in worlds.mvpSkins) assertTrue("${s.handle} · ${s.name}", shown("${s.handle} · ${s.name}", sub = true))
        UiDefaults.tab = 0
    }

    @Test fun theEventsListOpensTheSplitAndLeavesOutLeaguesThatEnded() {
        val c = career; val w = c.w
        val vm = open(w)
        val merged = w.leagues[c.merged]
        rule.runOnIdle { vm.go(Screen.Comps) }
        rule.waitUntil(30_000) { shown(merged.short, sub = true) }
        rule.waitForIdle()
        for (id in c.old) assertTrue("${w.leagues[id].short} is still listed in ${w.season}", !shown("${w.leagues[id].short} ${w.season}"))
        // The champion of a finished split of this season: a tap opens the split, not the club.
        val s1 = w.comps.first { it.season == w.season && it.leagueId == w.leagues.first { l -> l.short == "LCK" }.id && it.split == 1 }
        assertTrue(s1.done)
        val champ = w.teams[s1.placements[0]].short
        click(nodes("S1").first { n -> n.parent!!.children.any { x -> x.config.getOrNull(SemanticsProperties.Text).orEmpty().any { it.text == champ } } })
        assertTrue("opened ${vm.screen}", vm.screen.let { it is Screen.Comp && w.comps[it.id].split == 1 && w.comps[it.id].season == w.season })
        // The league directory lists the leagues that ended apart, with what they became.
        UiDefaults.tab = 0
        rule.runOnIdle { vm.go(Screen.Teams) }
        rule.waitForIdle()
        rule.onAllNodes(hasScrollToNodeAction()).let { all -> all[all.fetchSemanticsNodes().size - 1] }.performScrollToNode(hasText("Former leagues"))
        rule.waitForIdle()
        for (id in c.old) assertTrue("${w.leagues[id].name} among the former leagues", shown(w.leagues[id].name))
        assertTrue(shown("became ${merged.short}", sub = true))
    }
}
