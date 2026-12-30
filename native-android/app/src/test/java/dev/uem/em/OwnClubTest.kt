package dev.uem.em

import dev.uem.em.comp.Invariants
import dev.uem.em.core.Dates
import dev.uem.em.game.Advance
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Amateur
import dev.uem.em.mgmt.AmateurJobs
import dev.uem.em.mgmt.Career
import dev.uem.em.mgmt.Chemistry
import dev.uem.em.mgmt.Economy
import dev.uem.em.mgmt.Market
import dev.uem.em.mgmt.OwnClub
import dev.uem.em.mgmt.PastPlaces
import dev.uem.em.mgmt.Staffing
import dev.uem.em.model.AttrGroup
import dev.uem.em.model.Attrs
import dev.uem.em.model.Team
import dev.uem.em.model.World
import dev.uem.em.persist.SaveStore
import dev.uem.em.sim.Ratings
import dev.uem.em.titles.Catalogue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

/** Founding a club of your own (the owner's list of 30 Dec 2026, see mgmt.OwnClub). */
class OwnClubTest {
    private fun world(seed: String, titles: List<String> = listOf("lol"), day: Int = Dates.day(2026, 12, 30)): World {
        TestData.init(); BoxStore.clear()
        val w = WorldGen.create(TestData.source, seed, "J", day, titles = titles)
        w.simDetail = "fast"
        Economy.ensureSetup(w, TestData.source)
        PastPlaces.open(w)
        return w
    }

    /** Where the club plays its country's league now, or null. */
    private fun place(w: World, team: Team): Pair<Int, Int>? = Amateur.clubOf(w, team)?.takeIf { (si, ci) -> w.amScenes[si].clubs[ci].folded == 0 }
    private fun to(w: World, day: Int) { while (w.day < day) Advance.day(w) }
    private fun plan(w: World, country: String = "VN", name: String = "Saigon Night Owls") = OwnClub.suggest(w, "lol", country, 7).copy(town = "Saigon", name = name, short = "SNO", crest = "v1|s=2|d=0|p=0|m=LETTERS|t=SNO|a=#112233|b=#F4C14E|c=#0B1F4B|r=2", colors = listOf("#112233", "#F4C14E", "#0B1F4B"))

    /** A plan that works is accepted; every mistake is named. */
    @Test
    fun thePlanIsChecked() {
        val w = world("own-plan")
        val p = plan(w)
        assertNull(OwnClub.problem(w, p))
        for (k in 1L..40L) OwnClub.suggest(w, "lol", OwnClub.countries(w, "lol").let { it[(k * 5 % it.size).toInt()] }, k).let { x -> assertNull("${x.name} (${x.short}) ${x.friends.map { it.handle to it.age }}", OwnClub.problem(w, x)) }
        fun wrong(x: OwnClub.Plan, word: String) { val s = OwnClub.problem(w, x); assertTrue("$word: $s", s != null && word in s) }
        wrong(p.copy(name = "T1"), "at least three"); wrong(p.copy(name = "SK Telecom T1"), "already"); wrong(p.copy(name = "gen.g esports"), "already")
        wrong(p.copy(short = "S"), "short name"); wrong(p.copy(short = "S!"), "short name")
        fun friend(k: Int, f: (OwnClub.Friend) -> OwnClub.Friend) = p.copy(friends = p.friends.mapIndexed { i, x -> if (i == k) f(x) else x })
        wrong(friend(1) { it.copy(handle = "Faker") }, "already"); wrong(friend(2) { it.copy(handle = " ") }, "two letters"); wrong(friend(2) { it.copy(handle = p.friends[0].handle.uppercase()) }, "Two of the five")
        wrong(friend(0) { it.copy(age = 12) }, "at least"); wrong(friend(0) { it.copy(age = 50) }, "nobody starts")
        wrong(p.copy(friends = p.friends.map { it.copy(gift = OwnClub.Gift.TALENT) }), "Only one")
        assertEquals("BUFA", OwnClub.shortOf("Busan Falcons")); assertEquals("ZENI", OwnClub.shortOf("Zenith")); assertEquals("DANA", OwnClub.shortOf("Đà Nẵng"))
    }

    /** Founded before the season: it starts in the last division, with the five as they were planned, and you run it without a board. */
    @Test
    fun foundedBeforeTheSeason() {
        val w = world("own-club")
        val p = plan(w).let { x -> x.copy(friends = x.friends.zip(listOf(OwnClub.Gift.HANDS, OwnClub.Gift.HEAD, OwnClub.Gift.HEART, OwnClub.Gift.OLD_HAND, OwnClub.Gift.TALENT)).map { (f, g) -> f.copy(gift = g) }) }
        val si = Amateur.scene(w, "lol", "VN"); val s = w.amScenes[si]
        val before = Amateur.active(s).map { s.clubs[it].name }.toSet()
        w.role = "coach-gm"
        val team = OwnClub.found(w, p)
        val org = w.orgs[team.orgId]
        assertEquals("Saigon Night Owls", org.name); assertEquals("SNO", team.short); assertEquals(p.colors, org.colors); assertEquals(p.crest, w.crests[org.id])
        assertEquals(org.id, w.userOrg); assertTrue(AmateurJobs.runs(w, team)); assertTrue(OwnClub.mine(w)); assertNull("no board", w.board)
        assertEquals("one club more in the league", before + "Saigon Night Owls", Amateur.active(s).map { s.clubs[it].name }.toSet())
        val place = place(w, team)
        assertNotNull("it plays the league", place)
        val club = s.clubs[place!!.second]
        assertEquals("in the last division", Amateur.divisions(s) - 1, club.div)
        assertTrue("divisions of a playable size: ${Amateur.active(s).groupBy { s.clubs[it].div }.mapValues { it.value.size }}", Amateur.active(s).groupBy { s.clubs[it].div }.values.all { it.size in 4..Amateur.DIVISION })
        assertEquals("a season's table for everybody", s.clubs.size * 2, s.table.size)

        // The five: names, positions, ages and what they are like.
        val t = Catalogue.get("lol")
        assertEquals(t.lineup, team.lineup.map { w.players[it].mainRole })
        for ((k, f) in p.friends.withIndex()) w.players[team.lineup[k]].let { x ->
            assertEquals(f.handle, x.handle); assertEquals(f.first, x.first); assertEquals(f.last, x.last); assertEquals(f.age, Dates.ageAt(x.birth, w.day)); assertEquals("VN", x.nat)
            assertEquals("${x.handle} signed", team.id, x.teamId); assertTrue("until ${x.contractEnd}", x.contractEnd in w.season..w.season + 2); assertTrue("an allowance: ${x.salary}", x.salary in 200.0..20_000.0)
        }
        val (hands, head, heart) = team.lineup.take(3).map { w.players[it] }
        assertTrue("fast hands", mean(hands, AttrGroup.Mechanical) > mean(hands, AttrGroup.Tactical) + 6)
        assertTrue("the brain", mean(head, AttrGroup.Tactical) > mean(head, AttrGroup.Mechanical) + 6)
        assertTrue("the captain", mean(heart, AttrGroup.Teamwork) > mean(heart, AttrGroup.Mechanical) + 6)
        val old = w.players[team.lineup[3]]; val raw = w.players[team.lineup[4]]
        assertTrue("the old hand is the best today: ${team.lineup.map { w.players[it].ca }}", old.ca >= team.lineup.maxOf { w.players[it].ca } - 2.0 && old.pa <= old.ca + 1.5)
        assertTrue("the rough diamond has the most to come: ${raw.ca} to ${raw.pa}", raw.pa >= raw.ca + 20 && raw.pa >= 60)
        val level = Amateur.active(s).filter { s.clubs[it].div == club.div && it != place.second }.map { Amateur.strength(w, s, it) }.sorted()
        val mine = Amateur.strength(w, s, place.second)
        assertTrue("a match for the others: $mine in $level", mine in level.first() - 6..level.last() + 3)
        val bond = Chemistry.lineup(w, team, team.lineup)
        assertTrue("they know each other: $bond", bond > 68)
        assertEquals("a head coach", listOf("head-coach"), Staffing.members(w, team).map { it.role })
        assertTrue("it can pay its way: ${Economy.monthly(w, org).let { "${it.income} / ${it.costs}" }}", Economy.monthly(w, org).let { it.income + 2 * dev.uem.em.mgmt.Commerce.value(w, org) >= it.costs * 0.8 })
        assertTrue(w.inbox.any { it.subject == "Saigon Night Owls is founded" && it.from == team.name }); assertTrue(w.news.any { it.title == "A new club in Saigon: Saigon Night Owls" }); assertFalse(w.news.any { "takes over at" in it.title && it.day == w.day })
        assertEquals(team.lineup.toSet(), OwnClub.of(w, org.id)!!.first.toSet())
        assertTrue("faces of their own", team.lineup.map { w.players[it].amSeed }.toSet().size == 5)

        // Its league is played for real, and a bad season does not cost you the job.
        to(w, Dates.day(2027, 7, 3))
        val c = w.comps.last { it.defKey == "lol:am:VN" && it.season == 2027 }
        val games = w.fixtures.filter { it.compId == c.id && it.done && (it.a == team.id || it.b == team.id) }
        assertTrue("it played ${games.size} series", games.size >= 6)
        assertTrue("the table counts them: ${club.seasons.map { "${it.season} D${it.division + 1} ${it.place}. ${it.wins}-${it.losses}" }}", club.seasons.single().let { it.season == 2027 && it.wins + it.losses == games.size })
        org.balance = -50_000.0
        to(w, Dates.day(2028, 1, 3))
        assertFalse("nobody dismisses you", w.sacked); assertNull(w.board); assertEquals(org.id, w.userOrg); assertTrue(team.active)
        // (Now and then a club wins the region's Amateur Championship in its first year and starts the next one as a professional.)
        assertTrue("it plays on: ${team.kind} ${team.leagueId}", place(w, team) != null || (team.kind.isEmpty() && team.leagueId >= 0))
        val r = Invariants.world(w); assertTrue("${r.violations.take(5)}", r.violations.isEmpty())
        println("OWN first season ${games.size} series, ${club.seasons.map { "D${it.division + 1} ${it.place}. ${it.wins}-${it.losses}" }}, roster ${team.roster.size}, balance ${org.balance.toInt()}, fans ${org.fans.toInt()}, ca ${team.lineup.filter { it >= 0 }.map { w.players[it].ca }}")
    }

    private fun mean(x: dev.uem.em.model.Player, g: AttrGroup) = Attrs.ALL.indices.filter { Attrs.ALL[it].group == g }.map { x.attrs[it] }.average()

    /** What a friend is known for shows in every position and every game, and makes them neither better nor worse as a player. */
    @Test
    fun giftsShowInEveryPosition() {
        val sides = listOf(AttrGroup.Mechanical, AttrGroup.Combat, AttrGroup.Tactical, AttrGroup.Mental, AttrGroup.Teamwork, AttrGroup.Knowledge)
        for (titleId in listOf("lol", "valorant", "cs2")) {
            val w = world("own-gifts", listOf(titleId))
            val gifts = OwnClub.Gift.entries.filter { it.tilt.isNotEmpty() }
            // Every gift in every position: the gifts go round once more with every club.
            for (k in gifts.indices) {
                val p = OwnClub.suggest(w, titleId, "SG", 20L + k).let { x -> x.copy(friends = x.friends.mapIndexed { i, f -> f.copy(gift = gifts[(i + k) % gifts.size], age = 19) }) }
                val team = OwnClub.found(w, p)
                for ((i, id) in team.lineup.withIndex()) w.players[id].let { x ->
                    val g = gifts[(i + k) % gifts.size]
                    val whole = sides.map { mean(x, it) }.average()
                    for ((group, d) in g.tilt) assertTrue("$titleId ${x.mainRole} ${g.label}: $group ${mean(x, group)} of $whole", if (d > 0) mean(x, group) > whole + 2.5 else mean(x, group) < whole - 1.0)
                }
                val cas = team.lineup.map { w.players[it].ca }
                assertTrue("$titleId: as good as each other: $cas", cas.max() - cas.min() < 9)
            }
        }
    }

    /** Founded while the league is running (after a dismissal, or leaving your club): it waits for the next season and then starts at the bottom. */
    @Test
    fun foundedInTheMiddleOfASeason() {
        val w = world("own-late")
        w.userOrg = w.teams.first { it.name == "T1" && it.titleId == "lol" }.orgId; Career.setupBoard(w)
        to(w, Dates.day(2027, 3, 20))
        val s = w.amScenes[Amateur.scene(w, "lol", "VN")]
        val clubs = Amateur.active(s).toList(); val table = s.table.copyOf()
        w.sacked = true
        val team = OwnClub.found(w, plan(w))
        // (Weak enough not to win the region's Amateur Championship in its first year, which would lead straight into the VCS.)
        for (id in team.roster) w.players[id].let { p -> for (i in 0 until Attrs.COUNT) p.attrs[i] = maxOf(1.0, p.attrs[i] - 25); p.attrVersion++; p.ca = Ratings.computeCA(p, Catalogue.get("lol")) }
        assertFalse(w.sacked); assertTrue(OwnClub.mine(w)); assertNull(w.board)
        assertEquals("the league goes on without it", clubs, Amateur.active(s)); assertTrue(table.contentEquals(s.table)); assertNull(place(w, team))
        assertTrue(w.inbox.last { it.from == team.name }.body.contains("has begun without you"))
        to(w, Dates.day(2027, 7, 2))
        assertTrue("the league finished as before", Amateur.played(s) && Amateur.active(s) == clubs)
        to(w, Dates.day(2028, 1, 2))
        val place = place(w, team)
        assertNotNull("in the next season's league", place)
        assertEquals("at the bottom", Amateur.divisions(s) - 1, s.clubs[place!!.second].div)
        assertTrue(team.roster.size >= 5)
    }

    /** Somebody left, and the club cannot field a lineup: who comes at short notice is about as good as the others, in the amateur league and after a promotion. */
    @Test
    fun whoComesAtShortNotice() {
        val w = world("own-help")
        val team = OwnClub.found(w, plan(w))
        for (level in listOf("amateur", "professional")) {
            if (level == "professional") team.kind = ""
            for (id in team.roster.take(2)) { team.roster.remove(id); w.players[id].teamId = -1 }
            val before = team.roster.toSet(); val there = before.map { w.players[it].ca }.average()
            Market.coverUserRosters(w)
            val new = team.roster.filter { it !in before }.map { w.players[it] }
            assertEquals("a full lineup ($level)", 2, new.size)
            for (p in new) assertTrue("$level: ${p.handle} (${p.ca.toInt()}) among players of ${there.toInt()}", p.ca <= there + if (level == "amateur") 4.01 else 8.0)
        }
    }

    /** What is saved is there again. */
    @Test
    fun theSaveKeepsIt() {
        val w = world("own-save")
        val team = OwnClub.found(w, plan(w, "SG", "Merlion Five"))
        val dir = Files.createTempDirectory("own").toFile()
        val store = SaveStore(dir)
        store.save("slot1", w, "Test")
        val v = store.load("slot1")!!
        val c = v.ownClubs.single(); val x = w.ownClubs.single()
        assertEquals(listOf(x.orgId, x.day, x.titleId, x.first, x.town), listOf(c.orgId, c.day, c.titleId, c.first, c.town))
        assertTrue(OwnClub.mine(v)); assertEquals(w.crests[team.orgId], v.crests[team.orgId]); assertNull(v.board)
        assertEquals(w.players[c.first[0]].amSeed, v.players[c.first[0]].amSeed)
        dir.deleteRecursively()
    }
}
