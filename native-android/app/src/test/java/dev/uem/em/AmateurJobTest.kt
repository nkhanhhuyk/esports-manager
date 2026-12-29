package dev.uem.em

import dev.uem.em.comp.Invariants
import dev.uem.em.core.Dates
import dev.uem.em.game.Advance
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Amateur
import dev.uem.em.mgmt.AmateurJobs
import dev.uem.em.mgmt.Ambitions
import dev.uem.em.mgmt.Career
import dev.uem.em.mgmt.Circuits
import dev.uem.em.mgmt.Deals
import dev.uem.em.mgmt.Economy
import dev.uem.em.mgmt.Market
import dev.uem.em.mgmt.PastPlaces
import dev.uem.em.mgmt.Staffing
import dev.uem.em.model.Team
import dev.uem.em.model.World
import dev.uem.em.sim.Lineups
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Running an amateur club (24 Dec 2026, see mgmt.AmateurJobs). */
class AmateurJobTest {
    private fun world(seed: String, titles: List<String>): World {
        TestData.init(); BoxStore.clear()
        val w = WorldGen.create(TestData.source, seed, "J", Dates.day(2026, 11, 21), titles = titles)
        w.simDetail = "fast"
        PastPlaces.open(w)
        return w
    }

    /** Scene and club of a club by its name. */
    private fun find(w: World, titleId: String, name: String): Pair<Int, Int> {
        for (si in Amateur.scenes(w, titleId)) w.amScenes[si].clubs.indexOfFirst { it.name == name && it.folded == 0 }.takeIf { it >= 0 }?.let { return si to it }
        error("$name plays no $titleId league")
    }

    private fun take(w: World, si: Int, ci: Int): Team {
        val team = AmateurJobs.prepare(w, si, ci)
        assertNotNull("${w.amScenes[si].clubs[ci].name} can be taken over", team)
        w.userOrg = team!!.orgId; w.spectator = false; w.sacked = false
        AmateurJobs.begin(w)
        Career.setupBoard(w)
        return team
    }

    /** Your club in one line: division, roster, money. */
    private fun line(w: World, team: Team): String {
        val org = w.orgs[team.orgId]
        val row = Amateur.clubOf(w, team)?.let { (si, ci) -> val s = w.amScenes[si]; "D${s.clubs[ci].div + 1} ${s.table.getOrElse(ci * 2) { 0 }}-${s.table.getOrElse(ci * 2 + 1) { 0 }} r${s.round}" } ?: "-"
        return "${Dates.format(w.day)} kind='${team.kind}' league=${team.leagueId} $row roster=${team.roster.size} pay=${team.roster.sumOf { w.players[it].salary }.toInt()} staff=${team.staffIds.sumOf { w.staff[it].salary }.toInt()} " +
            "balance=${org.balance.toInt()} fans=${org.fans.toInt()} rep=%.0f str=%.1f elo=${team.elo.toInt()} conf=${w.board?.confidence?.toInt()}".format(org.rep, dev.uem.em.sim.Lineups.strength(w, team))
    }

    /** Taking SK Telecom T1 over: a full team with agreements, a coach and an objective, whose league is played for real. */
    @Test
    fun takingAClubOver() {
        val w = world("amateur-job", listOf("lol"))
        val (si, ci) = find(w, "lol", "SK Telecom T1")
        val s = w.amScenes[si]
        assertTrue(AmateurJobs.open(w, si, ci))
        val fans = s.clubs[ci].let { c -> w.teams.getOrNull(if (c.teamId >= 0) c.teamId else c.past)?.let { w.orgs[it.orgId].fans } ?: c.fans }
        val team = take(w, si, ci)
        val org = w.orgs[team.orgId]
        assertTrue(team.active); assertTrue(w.isUserTeam(team.id)); assertTrue(AmateurJobs.runs(w, team)); assertTrue("no professional team", AmateurJobs.only(w))
        assertEquals("Korea has the LCK, so its amateur clubs play that league's circuit too", Circuits.AMATEUR, team.kind)
        assertEquals("its supporters came along", fans, org.fans, 1.0)
        // Agreements: an allowance, for one to three seasons.
        assertTrue(team.roster.size >= 5)
        for (pid in team.roster) w.players[pid].let { p ->
            assertEquals(p.handle, team.id, p.teamId); assertTrue("${p.handle} until ${p.contractEnd}", p.contractEnd in w.season..w.season + 2)
            assertTrue("${p.handle} asks ${p.salary}", p.salary >= 200 && p.salary <= Economy.expectedSalary(p, "lol", team.region))
        }
        assertEquals("a head coach", listOf("head-coach"), Staffing.members(w, team).map { it.role })
        assertTrue("the board wants a place in the league: ${w.board!!.objectives.map { it.text }}", w.board!!.objectives.any { it.kind == "amleague" && it.teamId == team.id })
        assertTrue("it can pay its way", Economy.monthly(w, org).let { it.income + 2 * dev.uem.em.mgmt.Commerce.value(w, org) >= it.costs * 0.9 })

        // Its division is a competition between full teams, on Mondays from February to June.
        val c = Amateur.live(w, s)!!
        assertEquals(Amateur.active(s).count { s.clubs[it].div == s.liveDiv }, Amateur.field(w, "lol", "KR").size)
        while (w.day < c.startDay + 1) Advance.day(w)
        assertEquals(Amateur.field(w, "lol", "KR").toSet(), c.teamIds.toSet()); assertTrue(team.id in c.teamIds)
        for (tid in c.teamIds) assertTrue("${w.teams[tid].name}: a full line-up", w.teams[tid].active && Lineups.auto(w, w.teams[tid]).all { it >= 0 })
        val played = w.fixtures.filter { it.compId == c.id }
        assertTrue("on Mondays: ${played.map { Dates.dow(it.day) }.toSet()}", played.isNotEmpty() && played.all { Dates.dow(it.day) == 1 })

        // Unsigned players join on any day; somebody registered with another club changes in July.
        assertEquals(2, Dates.month(w.day))
        val free = w.players.filter { it.titleId == "lol" && it.teamId < 0 && !it.retired && it.id !in team.roster && AmateurJobs.clubOf(w, it) == null && Ambitions.refusal(w, it, team, AmateurJobs.asking(w, team, it), false) == null }
        assertTrue("unsigned players who would come: ${free.size}", free.size >= 5)
        val new = free.filter { AmateurJobs.asking(w, team, it) < org.balance }.maxByOrNull { it.ca }!!
        while (team.roster.size >= Deals.maxRoster("lol")) Market.release(w, team.roster.last())
        val said = Market.offerContract(w, new.id, team.id, AmateurJobs.asking(w, team, new), 2)
        assertTrue(said.text, said.ok); assertEquals(team.id, new.teamId); assertTrue(new.id in team.roster)
        val rival = w.teams[c.teamIds.first { it != team.id }]
        val theirs = w.players[rival.roster.first()]
        assertEquals(rival.name, AmateurJobs.clubOf(w, theirs))
        val no = Market.offerContract(w, theirs.id, team.id, 50_000.0, 2)
        assertTrue(no.text, !no.ok && rival.name in no.text && "July" in no.text)

        // Leaving it: the club goes on as before, without agreements.
        w.userOrg = w.teams.first { it.titleId == "lol" && it.name == "T1" }.orgId
        AmateurJobs.begin(w)
        assertTrue(team.active); assertEquals(Circuits.AMATEUR, team.kind)
        for (pid in team.roster) w.players[pid].let { p -> assertEquals(p.handle, -1, p.teamId); assertEquals(0.0, p.salary, 0.0) }
        val r = Invariants.world(w).also { x -> Invariants.season(w, w.season, r = x) }
        assertTrue("${r.violations.take(3)}", r.violations.isEmpty())
    }

    /** With good players the club becomes champion and professional; with poor ones it goes back to the amateur leagues. */
    @Test
    fun upAndDown() {
        val w = world("amateur-way", listOf("lol"))
        val (si, ci) = find(w, "lol", "against All authority")
        val s = w.amScenes[si]
        val team = take(w, si, ci)
        val before = w.board!!.confidence
        fun season(ca: Double, daily: () -> Unit = {}) { val now = w.season; while (w.season == now) { if (Dates.dom(w.day) == 1 || w.day == Dates.day(2026, 11, 21)) level(w, team, ca); daily(); Advance.day(w) } }
        season(92.0)
        val won = (0 until s.past.size / 5).firstOrNull { s.past[it * 5] == 2027 }
        assertNotNull("the league was played", won); assertEquals("the league's champion", ci, s.past[won!! * 5 + 1])
        val titles = w.comps.filter { it.season == 2027 && it.done && it.placements.firstOrNull() == team.id }.map { it.name }
        assertTrue("the Amateur Championship is won: $titles", titles.any { "Amateur Championship" in it })
        assertTrue("a trophy for the league", team.trophies.any { it.name.startsWith(Amateur.name(w, s)) })
        // Promoted: into a professional league, on the players' running agreements, with the league's backing.
        assertEquals("", team.kind); assertTrue(team.leagueId >= 0)
        val league = w.leagues[team.leagueId]
        assertTrue("${league.name}: France's own league", league.isHome("FR") && team.id in league.teamIds)
        assertTrue("the board is pleased: $before → ${w.board!!.confidence}", w.board!!.confidence > 60 && w.board!!.notes.any { "promoted" in it })
        assertTrue(!AmateurJobs.only(w)); assertTrue(w.isUserTeam(team.id))
        assertTrue("you hear of it", w.inbox.any { it.subject == "${team.name} are a professional club" })
        assertTrue("backing", w.orgs[team.orgId].ledger.any { it.kind == "expansion" && it.amount > 0 && team.name in it.note })
        assertTrue("the players stay", team.roster.count { w.players[it].teamId == team.id } >= 5)
        assertTrue("its place in the amateur league is taken", s.clubs[ci].folded != 0 || s.clubs[ci].teamId != team.id && s.clubs[ci].past != team.id)
        var r = Invariants.world(w).also { x -> Invariants.season(w, 2027, r = x) }
        assertTrue("${r.violations.take(3)}", r.violations.isEmpty())

        // Poor players in the professional league: back to the amateur one, and the club's expensive side goes. The league that takes the amateur
        // champion in loses its last club, and that is the champion's own country's: here the French clubs of the championship are its best.
        season(20.0) {
            for (c in w.comps) if (c.season == 2028 && !c.done && c.circuit == Circuits.AMATEUR && c.defKey.endsWith("amchamp"))
                for (id in c.teamIds) w.teams[id].let { x -> if (x != team && Amateur.home(w, x) == "FR" && x.roster.any { w.players[it].ca < 85 }) level(w, x, 92.0) }
        }
        println("AMCHAMP " + w.comps.filter { it.season == 2028 && it.circuit == Circuits.AMATEUR && it.defKey.endsWith("amchamp") }.joinToString { c -> "${c.name}: ${w.teams.getOrNull(c.placements.firstOrNull() ?: -1)?.name}" })
        assertTrue("last in ${league.name}: relegated", AmateurJobs.amateur(team) && team.leagueId < 0)
        assertNotNull("in its country's league again", Amateur.clubOf(w, team))
        if (w.sacked) return
        assertTrue(AmateurJobs.runs(w, team))
        assertTrue("you hear of it", w.inbox.any { it.subject == "${team.name} play amateur next season" })
        assertTrue("the board is not: ${w.board!!.confidence}", w.sacked || w.board!!.confidence < 55 && w.board!!.notes.any { "relegated" in it })
        assertTrue("full team with agreements: ${team.roster.map { w.players[it] }.map { "${it.handle} at ${it.teamId} (${team.id}) retired=${it.retired} until ${it.contractEnd} ca=${it.ca.toInt()} ${it.career.takeLast(3).map { c -> "${c.season} ${c.type} ${c.teamId}" }}" }}",
            team.roster.size >= 5 && team.roster.all { w.players[it].teamId == team.id })
        assertTrue("its league is a competition again", Amateur.live(w, s) != null)
        r = Invariants.world(w).also { x -> Invariants.season(w, 2028, r = x) }
        assertTrue("${r.violations.take(3)}", r.violations.isEmpty())
    }

    @Test
    fun probe() {
        val at = System.getenv("UEM_JOB") ?: return
        val (titleId, name) = at.split(':')
        val w = world("job", listOf(titleId))
        // (UEM_JOB_FIRST=KE: the best club of that country instead of the one named.)
        val (si, ci) = System.getenv("UEM_JOB_FIRST")?.let { cc -> val si = Amateur.scene(w, titleId, cc); val s = w.amScenes[si]
            si to Amateur.active(s).filter { AmateurJobs.open(w, si, it) }.maxByOrNull { Amateur.strength(w, s, it) }!! } ?: find(w, titleId, name)
        val team = take(w, si, ci)
        println("JOB ${team.name} region=${team.region} country=${team.country} open: ${line(w, team)}")
        for (pid in team.roster) w.players[pid].let { p -> println("JOB   ${p.handle} ${p.roles.firstOrNull()} ca=%.0f pa=%.0f age=${Dates.ageAt(p.birth, w.day)} pay=${p.salary.toInt()} until=${p.contractEnd}".format(p.ca, p.pa)) }
        println("JOB board: ${w.board?.objectives?.map { it.text }}")
        println("JOB live: ${Amateur.live(w, w.amScenes[si])?.let { "${it.name} ${Dates.format(it.startDay)} ${it.stages.map { s -> s.type }}" }}")
        val days = System.getenv("UEM_JOB_DAYS")?.toInt() ?: 240
        // UEM_JOB_BOOST=92,92,30: how good your players are, season by season (the last value goes on).
        val boost = System.getenv("UEM_JOB_BOOST")?.split(',')?.map { it.toDouble() }
        val start = w.day; var month = 0; var season = 0; var told = w.inbox.size
        while (w.day < start + days) {
            if (boost != null && (w.season != season || Dates.dom(w.day) == 1)) level(w, team, boost.getOrElse(w.season - 2027) { boost.last() })
            season = w.season
            Advance.day(w)
            if (w.season != season) {
                println("JOB == ${season}: ${w.comps.filter { it.season == season && team.id in it.teamIds }.map { "${it.name} (place ${it.placements.indexOf(team.id) + 1} of ${it.teamIds.size})" }}")
                println("JOB == ${w.season}: league ${w.leagues.getOrNull(team.leagueId)?.name} kind='${team.kind}' note '${team.dataNote}' board ${w.board?.objectives?.map { it.text }} sacked ${w.sacked}")
                val inv = dev.uem.em.comp.Invariants.world(w).also { r -> dev.uem.em.comp.Invariants.season(w, season, r = r) }
                println("JOB == invariants ${inv.violations.size} bad ${inv.violations.take(6)} ${inv.warnings.size} warnings ${inv.warnings.take(3)}")
                if (w.sacked) { w.sacked = false; Career.setupBoard(w); w.board?.confidence = 60.0 }
            }
            for (m in w.inbox.drop(told)) if (m.from == "Board" || m.subject.startsWith("New players") || m.subject.startsWith("Emergency")) println("JOB inbox ${Dates.format(m.day)} [${m.from}] ${m.subject}: ${m.body}")
            told = w.inbox.size
            if (Dates.month(w.day) != month) { month = Dates.month(w.day); println("JOB ${line(w, team)}") }
            // A copy for the tap-around test (UEM_JOB_SAVE=<folder>, at the first of the month UEM_JOB_SAVE_AT).
            System.getenv("UEM_JOB_SAVE")?.let { dir ->
                if (Dates.dom(w.day) == 10 && Dates.month(w.day) == (System.getenv("UEM_JOB_SAVE_AT")?.toInt() ?: 4) && w.season == 2027) {
                    val f = java.io.File(dir).apply { deleteRecursively(); mkdirs() }
                    dev.uem.em.persist.SaveStore(f).save("slot1", w); println("JOB saved ${Dates.format(w.day)}")
                }
            }
        }
        Amateur.live(w, w.amScenes[si])?.let { c ->
            println("JOB ${c.name}: status ${c.status} fixtures ${w.fixtures.count { it.compId == c.id && it.done }}/${w.fixtures.count { it.compId == c.id }} order ${c.placements.map { w.teams[it].short }}")
        }
        println("JOB finals ${w.amFinals.filterKeys { titleId in it }}")
        println("JOB events ${w.comps.filter { team.id in it.teamIds }.map { "${it.name} (${it.status}, place ${it.placements.indexOf(team.id) + 1} of ${it.teamIds.size})" }}")
        val inv = dev.uem.em.comp.Invariants.world(w).also { r -> dev.uem.em.comp.Invariants.season(w, 2027, r = r) }
        println("JOB invariants ${inv.violations.size} bad ${inv.violations.take(8)} ${inv.warnings.size} warnings ${inv.warnings.take(4)}")
        println("JOB ledger ${w.orgs[team.orgId].months.takeLast(3).map { m -> "%d: in %.0f out %.0f ${m.detail.filterValues { it != 0.0 }.mapValues { it.value.toInt() }}".format(m.month, m.income, m.expenses) }}")
        println("JOB inbox ${w.inbox.takeLast(12).map { it.subject }}")
        println("JOB last ${line(w, team)}")
    }

    /** Your players as good as [to], on contracts that run on. */
    private fun level(w: World, team: Team, to: Double) {
        val t = dev.uem.em.titles.Catalogue.get(team.titleId)
        for (pid in team.roster) {
            val p = w.players[pid]
            for (i in p.attrs.indices) p.attrs[i] = to
            p.profTitle[t.id] = to
            for (r in p.roles) p.profRole["${t.id}:$r"] = to
            p.attrVersion++
            p.ca = dev.uem.em.sim.Ratings.computeCA(p, t); p.pa = maxOf(p.pa, p.ca)
            if (p.teamId == team.id) p.contractEnd = maxOf(p.contractEnd, w.season + 2)
        }
        team.lineup = dev.uem.em.sim.Lineups.auto(w, team)
    }

    /** What clubs of rich and poor, big and small scenes earn and pay (UEM_JOB_MONEY=1). */
    @Test
    fun money() {
        if (System.getenv("UEM_JOB_MONEY") == null) return
        val titles = listOf("lol", "cs2", "mlbb", "wildrift")
        val w = world("money", titles)
        for (id in titles) for (cc in listOf("KR", "CN", "US", "DE", "BR", "ID", "SG", "NO", "KE", "FJ")) {
            val si = Amateur.scene(w, id, cc); if (si < 0) continue
            val s = w.amScenes[si]
            val order = Amateur.active(s).filter { AmateurJobs.open(w, si, it) }.sortedByDescending { Amateur.strength(w, s, it) }
            for (ci in listOfNotNull(order.firstOrNull(), order.lastOrNull()).distinct()) {
                val team = take(w, si, ci)
                val org = w.orgs[team.orgId]
                val b = dev.uem.em.mgmt.Economy.monthly(w, org)
                val sponsor = dev.uem.em.mgmt.Commerce.value(w, org)
                println("MONEY $id $cc %-24s str=%.0f fans=%6d bal=%6d | media=%5d merch=%4d stream=%3d sponsor=2x%d | players=%5d staff=%4d fac=%4d ops=%4d merchc=%3d | net=%6d a month, means=%6d a year, asks ${team.roster.map { w.players[it].let { p -> "%.0f:%d".format(p.ca, p.salary.toInt()) } }}".format(
                    team.name.take(24), dev.uem.em.sim.Lineups.strength(w, team), org.fans.toInt(), org.balance.toInt(), b.revenue["Media"]!!.toInt(), b.revenue["Merchandise"]!!.toInt(), b.revenue["Streaming"]!!.toInt(), sponsor.toInt(),
                    b.expenses["Player salaries"]!!.toInt(), b.expenses["Staff salaries"]!!.toInt(), b.expenses["Facilities"]!!.toInt(), b.expenses["Operations"]!!.toInt(), b.expenses["Merchandise operations"]!!.toInt(),
                    (b.income + 2 * sponsor - b.costs).toInt(), AmateurJobs.means(w, team).toInt()))
            }
        }
    }
}
