package dev.uem.em

import dev.uem.em.comp.Formats
import dev.uem.em.comp.Progress
import dev.uem.em.core.Dates
import dev.uem.em.data.GameData
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Amateur
import dev.uem.em.mgmt.Circuits
import dev.uem.em.model.AmScene
import dev.uem.em.model.World
import dev.uem.em.persist.SaveStore
import dev.uem.em.titles.Catalogue
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.protobuf.ProtoBuf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * National amateur leagues (22 Dec 2026): every country in every game, at least five clubs, a league season from
 * February to June, continental finals in July and the World Amateur Finals entrants; season end (growth, clubs, the
 * packed pools); a scene turning professional and back (with its international places); national call-ups; the save.
 * Divisions of up to ten clubs since 23 Dec 2026, when the real teams of the past joined (see PastTeamsTest).
 */
@OptIn(ExperimentalSerializationApi::class)
class AmateurTest {
    private val titles = listOf("lol", "valorant")

    private fun world(): World {
        TestData.init(); BoxStore.clear()
        val w = WorldGen.create(TestData.source, "amateur-test", "A", Dates.day(2026, 11, 21), titles = titles)
        w.simDetail = "fast"
        Circuits.ensure(w); Circuits.ensureCountries(w)
        Amateur.ensure(w)
        return w
    }

    /** Every club roster points at prospects of its own scene and club; packed arrays agree in size. */
    private fun checkPools(w: World) {
        for (pool in w.prospects) {
            val n = pool.size
            for (a in listOf(pool.birth.size, pool.role.size, pool.ca.size, pool.pa.size, pool.scene.size, pool.club.size, pool.pid.size))
                assertTrue("${pool.titleId}: arrays hold the pool", a >= n)
            assertTrue("${pool.titleId}: seeds hold the pool", pool.seed.size >= n)
            for (si in Amateur.scenes(w, pool.titleId)) {
                val s = w.amScenes[si]
                for ((ci, c) in s.clubs.withIndex()) for (i in c.roster) {
                    assertTrue("${s.country} ${c.name}: roster index $i in the pool ($n)", i in 0 until n)
                    assertEquals("${s.country} ${c.name}: prospect's scene", si, pool.scene[i])
                    assertEquals("${s.country} ${c.name}: prospect's club", ci, pool.club[i])
                }
            }
        }
    }

    @Test
    fun amateurLeaguesSeasonFinalsReformsAndSave() {
        val w = world()
        val out = StringBuilder()
        val countries = GameData.countries.values.filter { it.continent.isNotBlank() && it.continent != "Antarctica" && it.code !in setOf("AQ", "BV", "HM", "GS", "UM", "IO", "TF") }
        for (id in titles) {
            val sc = Amateur.scenes(w, id)
            assertEquals("$id: one amateur league per country", countries.size, sc.size)
            for (si in sc) {
                val s = w.amScenes[si]
                val act = Amateur.active(s)
                assertTrue("$id ${s.country}: five clubs or more (${act.size})", act.size >= 5)
                for (ci in act) if (s.clubs[ci].teamId < 0) assertEquals("$id ${s.country} ${s.clubs[ci].name}: six players", 6, s.clubs[ci].roster.size)
            }
            out.appendLine("$id: ${sc.size} amateur leagues, ${sc.sumOf { Amateur.active(w.amScenes[it]).size }} clubs, ${Amateur.pool(w, id).size} players in the pool")
            // Two clubs of one name could meet at the continental finals, and a name must not be taken for a professional club's.
            val clubs = sc.flatMap { si -> w.amScenes[si].clubs.filter { it.teamId < 0 }.map { it.name to w.amScenes[si].country } }
            val twice = clubs.groupBy { it.first.lowercase() }.filter { it.value.size > 1 }
            assertTrue("$id: clubs sharing a name: ${twice.values.take(5)}", twice.isEmpty())
            val teams = w.teams.filter { it.titleId == id && it.active }.map { it.name.lowercase() }.toHashSet()
            assertTrue("$id: named like a team: ${clubs.filter { it.first.lowercase() in teams }.take(5)}", clubs.none { it.first.lowercase() in teams })
            // (Made-up clubs only: a real team of the past keeps its name.)
            val madeUp = sc.flatMap { si -> w.amScenes[si].clubs.filter { it.teamId < 0 && it.past < 0 }.map { it.name to w.amScenes[si].country } }
            assertTrue("$id: named after a country code: ${madeUp.filter { it.first.startsWith(it.second + " ") }.take(5)}", madeUp.none { it.first.startsWith(it.second + " ") })
            val long = madeUp.maxByOrNull { it.first.length }!!
            assertTrue("$id: a long name: $long", long.first.length <= 28)
            assertTrue("$id: every country has its towns", countries.all { dev.uem.em.data.Cities.of(it.code).size >= (if (it.code == "VA") 1 else 2) })
            out.appendLine("  e.g. " + sc.take(200).filterIndexed { i, _ -> i % 25 == 0 }.joinToString { si -> w.amScenes[si].let { s -> s.clubs.last().let { "${it.name} (${it.short}, ${s.country})" } } })
        }
        checkPools(w)
        // Once only.
        val scenes0 = w.amScenes.size
        Amateur.ensure(w)
        assertEquals(scenes0, w.amScenes.size)
        // The World Amateur Finals are on the calendar.
        for (id in titles) assertTrue("$id: World Amateur Finals planned", w.comps.any { it.season == w.season && it.defKey == "$id:amworld" })

        // Names are the same each time they are read (derived from the save's seed), and differ between people.
        val lol = Amateur.pool(w, "lol")
        assertEquals(Amateur.person(w, lol, 0), Amateur.person(w, lol, 0))
        val names = (0 until minOf(400, lol.size)).map { Amateur.person(w, lol, it).let { p -> "${p.first} ${p.second}" } }.toSet()
        assertTrue("varied names (${names.size} of ${minOf(400, lol.size)})", names.size > minOf(400, lol.size) * 0.8)

        // A league season: one round each Monday from February to June, the tables close on 1 July, continental finals on 8 July.
        val season = w.season
        var d = Dates.day(season, 2, 1)
        val started = System.nanoTime()
        while (d <= Amateur.finalsDay(season)) { w.day = d; Amateur.daily(w); d++ }
        out.appendLine("league season and continental finals: %.1f s".format((System.nanoTime() - started) / 1e9))
        for (id in titles) {
            for (si in Amateur.scenes(w, id)) {
                val s = w.amScenes[si]
                val act = Amateur.active(s)
                val divisions = act.groupBy { s.clubs[it].div }
                assertEquals("$id ${s.country}: every round played", divisions.values.maxOf { Amateur.rounds(it.size) }, s.round)
                assertTrue("$id ${s.country}: the season's rounds fit between February and June (${s.round})", s.round <= 18)
                for ((div, l) in divisions) {
                    val wins = l.sumOf { s.table[it * 2] }; val losses = l.sumOf { s.table[it * 2 + 1] }
                    assertEquals("$id ${s.country} division ${div + 1}: a winner and a loser each match", wins, losses)
                    assertEquals("$id ${s.country} division ${div + 1}: every club plays everyone twice", l.size * (l.size - 1), wins)
                }
                val champ = Amateur.champion(w, s, season)
                assertTrue("$id ${s.country}: a champion", champ in act)
                assertEquals("$id ${s.country}: the champion tops the table", Amateur.standings(w, s).first(), champ)
            }
            for (cont in Amateur.CONTINENTS) assertNotNull("$id $cont: continental finals played", w.amFinals["$id|$season|$cont"])
            val entrants = Amateur.worldEntrants(w, id, season)
            assertNotNull("$id: World Amateur Finals entrants", entrants)
            assertEquals("$id: two teams a continent", Amateur.CONTINENTS.size * 2, entrants!!.distinct().size)
            val t = Catalogue.get(id)
            for (tid in entrants) {
                val team = w.teams[tid]
                assertTrue("${team.name}: an amateur club (${team.kind})", team.kind == Circuits.COUNTRY || team.kind == Circuits.AMATEUR)
                assertTrue("${team.name}: a full lineup", team.roster.size >= t.teamSize)
                for (pid in team.roster) {
                    val p = w.players[pid]
                    // Unsigned: generated amateurs, or former professionals without a club (a real free agent may play
                    // for his country's community club, as Relhia does for the Philippines).
                    assertTrue("${p.handle}: unsigned (team ${p.teamId}, ${p.realSrc}, club ${team.name})", p.teamId < 0 && !p.retired)
                    // (A club of a region's amateur circuit has players from all over its region.)
                    if (team.kind == Circuits.COUNTRY) assertEquals("${p.handle}: own country's player", team.country, p.nat)
                }
            }
            // The event's entrant rule reads the same list.
            val waf = w.comps.first { it.season == season && it.defKey == "$id:amworld" }
            val resolved = Progress.entrants(w, waf)
            assertNotNull("$id: entrants resolve", resolved)
            assertEquals("$id: resolver", entrants.toSet(), resolved!!.map { it.teamId }.toSet())
            out.appendLine("$id World Amateur Finals: " + entrants.joinToString { "${w.teams[it].name} (${w.orgs[w.teams[it].orgId].country})" })
        }

        // Season end: players grow and stop, clubs refill, fold or are founded, the pools are compacted.
        w.day = Dates.day(season, 11, 25)
        val before = Amateur.pool(w, "lol").size
        Amateur.seasonEnd(w)
        checkPools(w)
        w.season = season + 1
        Amateur.enroll(w)
        checkPools(w)
        for (id in titles) for (si in Amateur.scenes(w, id)) {
            val s = w.amScenes[si]
            assertTrue("$id ${s.country}: still five clubs", Amateur.active(s).size >= 5)
            assertEquals("$id ${s.country}: new table", 0, s.round)
            for (ci in Amateur.active(s)) if (s.clubs[ci].teamId < 0) assertEquals("$id ${s.country} ${s.clubs[ci].name}: refilled", 6, s.clubs[ci].roster.size)
        }
        for (pool in w.prospects) for (i in 0 until pool.size) assertFalse("${pool.titleId}: no stopped players kept", pool.pid[i] == -2)
        out.appendLine("lol pool $before → ${Amateur.pool(w, "lol").size} after the season end")

        // Turning professional and back. In a new world every region has a professional league, so the scene of a country
        // no top league covers plays under the region's top league.
        turnsProfessionalAndBack(w, season, false, out)

        // National call-ups: positions nobody of the nation plays are filled from its amateur league.
        val nat = countries.map { it.code }.firstOrNull { c -> w.players.none { it.titleId == "lol" && !it.retired && it.nat == c } && Amateur.scene(w, "lol", c) >= 0 }
        if (nat != null) {
            Amateur.forNations(w, "lol", setOf(nat))
            val t = Catalogue.get("lol")
            for (role in t.lineup) assertTrue("$nat $role: an amateur call-up", w.players.any { it.titleId == "lol" && it.nat == nat && it.mainRole == role && it.amateur })
            out.appendLine("call-ups for $nat: " + w.players.filter { it.titleId == "lol" && it.nat == nat }.joinToString { "${it.handle} (${it.mainRole}, %.0f)".format(it.ca) })
        }

        // Showcase: the most promising amateurs become full players.
        val players0 = w.players.size
        Amateur.showcase(w)
        assertEquals("twenty a game", players0 + 20 * titles.size, w.players.size)

        // The save keeps everything (through the app's own save files).
        val dir = java.io.File("build/amateur-save").apply { deleteRecursively(); mkdirs() }
        val store = SaveStore(dir)
        store.save("career", w)
        val back = store.load("career")
        assertEquals(w.amateurNat, back.amateurNat)
        assertEquals(w.amFinals, back.amFinals)
        assertEquals(w.amScenes.size, back.amScenes.size)
        for ((a, b) in w.amScenes.zip(back.amScenes)) {
            assertEquals(a.titleId + a.country + a.status + a.leagueId + a.since + a.streak + a.round, b.titleId + b.country + b.status + b.leagueId + b.since + b.streak + b.round)
            assertEquals(a.score, b.score, 1e-9); assertEquals(a.prestige, b.prestige, 1e-9)
            assertTrue("${a.country} past", a.past.contentEquals(b.past)); assertTrue("${a.country} table", a.table.contentEquals(b.table))
            for (k in 0 until a.past.size / 5) assertEquals("${a.country}: the champions' line-up", Amateur.winners(w, a, k).map { it.handle }, Amateur.winners(back, b, k).map { it.handle })
            assertEquals(a.clubs.size, b.clubs.size)
            for ((x, y) in a.clubs.zip(b.clubs)) {
                assertEquals(x.name + x.short + x.founded + x.folded + x.teamId + x.titles, y.name + y.short + y.founded + y.folded + y.teamId + y.titles)
                assertEquals("${x.name}: team page, division, coach", listOf(x.past, x.div, x.coachSince, x.coachId), listOf(y.past, y.div, y.coachSince, y.coachId))
                assertTrue("${x.name} roster", x.roster.contentEquals(y.roster)); assertTrue("${x.name} seasons", x.log.contentEquals(y.log))
            }
        }
        assertEquals(w.prospects.size, back.prospects.size)
        for ((a, b) in w.prospects.zip(back.prospects)) {
            assertEquals(a.titleId, b.titleId); assertEquals(a.size, b.size)
            val n = a.size
            assertTrue(a.seed.copyOf(n).contentEquals(b.seed.copyOf(n))); assertTrue(a.birth.copyOf(n).contentEquals(b.birth.copyOf(n)))
            assertTrue(a.role.copyOf(n).contentEquals(b.role.copyOf(n))); assertTrue(a.ca.copyOf(n).contentEquals(b.ca.copyOf(n)))
            assertTrue(a.pa.copyOf(n).contentEquals(b.pa.copyOf(n))); assertTrue(a.scene.copyOf(n).contentEquals(b.scene.copyOf(n)))
            assertTrue(a.club.copyOf(n).contentEquals(b.club.copyOf(n))); assertTrue(a.pid.copyOf(n).contentEquals(b.pid.copyOf(n)))
        }
        val all = ProtoBuf.encodeToByteArray(World.serializer(), w).size
        val am = ProtoBuf.encodeToByteArray(World.serializer(), World(seed = "x", name = "x", day = w.day, season = w.season, titles = w.titles).also { x ->
            x.amScenes.addAll(w.amScenes); x.prospects.addAll(w.prospects)
        }).size
        out.appendLine("save: ${all / 1024} KB in all, amateur leagues %.0f KB".format(am / 1024.0))
        java.io.File("build/amateur-test.txt").apply { parentFile?.mkdirs() }.writeText(out.toString())
        println(out)
    }

    /**
     * Turning professional: LoL scenes two seasons over the threshold, one of which gets a league: a top league of its own
     * with international places where no professional league plays at all ([top], careers made before 22 Dec 2026), else a
     * second division under the region's top league. Then two seasons under the lower threshold: amateur again.
     */
    private fun turnsProfessionalAndBack(w: World, season: Int, top: Boolean, out: StringBuilder) {
        w.season = season + 1
        val tf = Formats.of(w, "lol")
        fun places() = Formats.KEYS.associateWith { k -> tf.seeds.filterKeys { it.startsWith("$k:") }.values.sum() }
        val totals = places()
        val live = w.leagues.filter { it.titleId == "lol" && it.until == 0 && !it.academy }
        val covered = live.filter { top || it.tier == 1 }.flatMap { GameData.expand(it.region) }.toSet()
        val cand = Amateur.scenes(w, "lol").filter { val s = w.amScenes[it]; Amateur.active(s).size >= 6 && GameData.countries[s.country]?.region !in covered }
        assertTrue("a LoL scene with six clubs where no ${if (top) "professional" else "top"} league plays", cand.isNotEmpty())
        out.appendLine("candidates to turn professional: ${cand.size}")
        for (si in cand) { w.amScenes[si].streak = 2; w.amScenes[si].score = 90.0 }
        val leagues0 = w.leagues.size
        Amateur.reform(w)
        val pro = Amateur.scenes(w, "lol").filter { w.amScenes[it].leagueId >= 0 }
        assertEquals("one new professional league a season", 1, pro.size)
        for (si in cand) w.amScenes[si].streak = 0
        val ps = w.amScenes[pro.first()]
        val league = w.leagues[ps.leagueId]
        assertEquals("a new league", leagues0 + 1, w.leagues.size)
        assertEquals("the league's country", ps.country, league.country)
        assertTrue("its clubs (${league.teamIds.size})", league.teamIds.size in 6..8)
        for (tid in league.teamIds) {
            val team = w.teams[tid]
            assertEquals("${team.name}: a professional team", "", team.kind)
            for (pid in team.roster) { val p = w.players[pid]; assertTrue("${p.handle}: signed", p.teamId == tid && !p.amateur && p.salary > 0) }
        }
        // Five or more other clubs keep playing the country's amateur league; with fewer the whole scene is professional.
        val others = Amateur.active(ps).filter { w.teams.getOrNull(ps.clubs[it].teamId)?.leagueId != league.id }
        assertEquals("the other ${others.size} clubs", if (others.size >= Amateur.LEAST) AmScene.AMATEUR else AmScene.PRO, ps.status)
        assertTrue("the league's clubs left the amateur competitions", ps.status == AmScene.PRO || ps.clubs.none { it.folded == 0 && it.teamId in league.teamIds })
        val after = places()
        if (top) {
            assertEquals("a top league (nobody plays professionally there)", 1, league.tier)
            for (k in Formats.KEYS) {
                assertEquals("$k: a place for the new league", 1, tf.seeds["$k:${league.id}"])
                assertTrue("$k: the event keeps its size or grows by one (${totals[k]} → ${after[k]})", after[k] == totals[k] || after[k] == totals[k]!! + 1)
            }
            assertTrue("ranked", league.id in tf.rank)
            // Its cups and University League have clubs from the first season on (they were called off until 23 Dec 2026).
            Circuits.plan(w, w.season)
            val own = Circuits.clubsOf(w, "lol", league)
            assertEquals("${league.name}: universities", Circuits.UNIVERSITIES, own.count { it.kind == Circuits.COLLEGIATE })
            assertTrue("${league.name}: community clubs", own.count { it.kind == Circuits.AMATEUR } >= 4)
            for (c in own) assertTrue("${c.name}: ${c.roster.size} players", c.roster.size >= 5)
            for (c in own.filter { it.dataNote.startsWith("Fictional") }) assertTrue("${c.name} is from the league's country", league.isHome(Amateur.home(w, c)))
            // ... and it stays at that: four universities for each top league, however often it is looked at.
            val unis = Circuits.teamsOf(w, "lol", null, Circuits.COLLEGIATE).size
            assertEquals("universities of all top leagues", Circuits.UNIVERSITIES * Circuits.tops(w, "lol").size, unis)
            Circuits.plan(w, w.season); assertEquals("no more of them", unis, Circuits.teamsOf(w, "lol", null, Circuits.COLLEGIATE).size)
        } else {
            assertEquals("a second division", 2, league.tier)
            val upper = w.leagues[league.upperId]
            assertTrue("under a top league (${upper.name})", upper.tier == 1 && upper.titleId == "lol" && !upper.academy && upper.until == 0)
            val region = GameData.countries[ps.country]!!.region
            assertTrue("the top league its region already plays under", live.any { it.tier == 2 && it.upperId == upper.id && region in GameData.expand(it.region) })
            assertEquals("international places stay with the top leagues", totals, after)
            assertFalse("not ranked with the top leagues", league.id in tf.rank)
        }
        assertTrue("announced", tf.log.any { it.kind == "pro" && league.id in it.leagues })
        assertTrue("in the news", w.news.any { it.title.contains("turns professional") })
        out.appendLine("turned professional: ${league.name} (tier ${league.tier}, ${league.teamIds.size} clubs: ${league.teamIds.joinToString { w.teams[it].name }})")
        // The market has to carry it first: no other scene of the game follows at once.
        for (si in cand) if (w.amScenes[si].leagueId < 0) w.amScenes[si].streak = 2
        Amateur.reform(w)
        assertEquals("the next one waits", 1, Amateur.scenes(w, "lol").count { w.amScenes[it].leagueId >= 0 })
        for (si in cand) w.amScenes[si].streak = 0

        // And back: two seasons under the lower threshold.
        w.season = season + 2
        ps.streak = 2
        Amateur.reform(w)
        assertEquals("amateur again", AmScene.AMATEUR, ps.status)
        assertEquals("the league's last season", season + 1, league.until)
        val back = places()
        for (k in Formats.KEYS) {
            assertEquals("$k: its place goes to other leagues", null, tf.seeds["$k:${league.id}"])
            assertTrue("$k: places kept where there is room (${after[k]} → ${back[k]})", back[k]!! >= after[k]!! - 1)
        }
        assertFalse("unranked", league.id in tf.rank)
        for (tid in league.teamIds.toList() + w.teams.filter { it.dataNote.contains("Amateur club again") }.map { it.id }) {
            val team = w.teams[tid]
            if (team.leagueId >= 0) continue
            assertEquals("${team.name}: an amateur club again", Circuits.COUNTRY, team.kind)
            for (pid in team.roster) { val p = w.players[pid]; assertTrue("${p.handle}: contract ended", p.teamId < 0 && p.amateur) }
        }
        assertTrue("announced", tf.log.any { it.kind == "amateur" && league.id in it.leagues })
        // The clubs that came down enter their country's amateur league when the season's divisions are drawn.
        Amateur.enroll(w)
        for (tid in w.teams.filter { it.dataNote.contains("Amateur club again") }.map { it.id }) {
            val club = Amateur.clubOf(w, w.teams[tid])
            assertTrue("${w.teams[tid].name}: plays the amateur league again", club != null && w.amScenes[club.first].clubs[club.second].folded == 0)
        }
    }

    /** Careers made before 22 Dec 2026 have regions without any league: a scene there becomes a top league. */
    @Test
    fun aSceneWithoutAnyLeagueAroundBecomesATopLeague() {
        TestData.init(); BoxStore.clear()
        val w = WorldGen.create(TestData.source, "amateur-top", "T", Dates.day(2026, 11, 21), titles = listOf("lol"), regional = false)
        Circuits.ensure(w); Circuits.ensureCountries(w); Amateur.ensure(w)
        val out = StringBuilder()
        turnsProfessionalAndBack(w, w.season, true, out)
        println(out)
    }
}
