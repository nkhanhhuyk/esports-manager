package dev.uem.em

import dev.uem.em.comp.Stages
import dev.uem.em.core.Dates
import dev.uem.em.core.NumberedFrom
import dev.uem.em.core.Rng
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Amateur
import dev.uem.em.mgmt.AmateurBooks
import dev.uem.em.mgmt.Book
import dev.uem.em.mgmt.BookKey
import dev.uem.em.mgmt.Circuits
import dev.uem.em.mgmt.OpenCups
import dev.uem.em.mgmt.SplitAwards
import dev.uem.em.mgmt.Yearbooks
import dev.uem.em.model.AmScene
import dev.uem.em.model.StageType
import dev.uem.em.model.World
import dev.uem.em.persist.SaveStore
import dev.uem.em.titles.Catalogue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/**
 * The owner, 24 Dec 2026: "i cant see the results of the amateur competitions and leagues? i only can see the winner? can u do like
 * the other leagues and competitions with a proper competition page and i can look through each year and see the results and what
 * happened and all that. and also the box scores of matches also. also all the awards."
 *
 * An amateur season is played as a table; [AmateurBooks] works its matches out when somebody opens it. The results are the ones that
 * decided the table, the line-ups those of the time, and it is the same season every time.
 */
class AmateurBooksTest {
    @get:Rule val temp = TemporaryFolder()

    private fun world(vararg titles: String, seed: String = "am-books"): World {
        TestData.init(); BoxStore.clear()
        val w = WorldGen.create(TestData.source, seed, "A", Dates.day(2026, 11, 21), titles = titles.toList())
        w.simDetail = "fast"
        Circuits.ensure(w); Circuits.ensureCountries(w)
        Amateur.ensure(w)
        return w
    }

    /** The amateur leagues alone, day after day. */
    private fun play(w: World, from: Int, to: Int) { for (d in from..to) { w.day = d; Amateur.daily(w) } }

    private fun book(w: World, key: BookKey, full: Boolean = true): Book {
        val src = AmateurBooks.source(w, key)
        assertNotNull("$key is known", src)
        // As the page does it: the results first, the box scores from the same source after them. Each has every match once.
        val b = AmateurBooks.open(src!!)
        if (src.matches.isNotEmpty()) assertEquals("$key: every match once", b.world.fixtures.map { it.id }, b.comp.stages.flatMap { it.fixtureIds })
        if (!full) return b
        val p = AmateurBooks.play(src)
        if (src.matches.isNotEmpty()) assertEquals("$key: every match once, played through", p.world.fixtures.map { it.id }, p.comp.stages.flatMap { it.fixtureIds })
        assertEquals("$key: the first look is left alone", b.world.fixtures.own(), b.comp.stages.sumOf { it.fixtureIds.size })
        return p
    }

    /** Everything a page shows of the matches, as text. */
    private fun print(b: Book): String = buildString {
        for (f in b.world.fixtures) {
            append(f.id).append(' ').append(f.day).append(' ').append(f.a).append('-').append(f.b).append(' ').append(f.scoreA).append(':').append(f.scoreB).append(" mvp ").append(f.mvp).append('\n')
            for (g in b.records[f.id]?.games.orEmpty()) for (l in g.lines) append(l.playerId).append(l.charId).append("%.3f".format(l.rating)).append(l.s.joinToString(",")).append(g.duration).append(g.mapId).append('\n')
        }
        for (a in b.world.awards) append(a.name).append(' ').append(a.playerId).append(' ').append(a.teamId).append('\n')
        append(b.comp.placements)
    }

    /** Every finished match has a box score that fits its result, played by players of its two clubs. */
    private fun checkMatches(w: World, b: Book) {
        val bw = b.world; val t = Catalogue.get(b.key.titleId)
        for (f in bw.fixtures) {
            if (!f.done) { assertNull("no box score before the match", b.records[f.id]); continue }
            val r = b.records[f.id]
            assertNotNull("${b.key}: a box score for match ${f.id}", r)
            assertEquals("${b.key} ${f.id}: maps", f.scoreA + f.scoreB, r!!.games.size)
            assertEquals("${b.key} ${f.id}: maps of the first club", f.scoreA, r.games.count { it.winner == 0 })
            assertEquals("the winner", if (f.scoreA > f.scoreB) f.a else f.b, f.winner)
            assertTrue("a series MVP", f.mvp >= AmateurBooks.PLAYERS)
            for (g in r.games) {
                assertEquals("${b.key} ${f.id}: players", t.teamSize * 2, g.lines.size)
                for (l in g.lines) assertTrue("a player of the club", l.playerId in bw.teams[if (l.team == 0) f.a else f.b].roster)
                if (!t.isMoba) {
                    val (x, y) = g.score[0] to g.score[1]
                    assertTrue("${b.key} ${f.id}: the map's winner has more rounds ($x-$y)", (x > y) == (g.winner == 0))
                }
            }
        }
        assertEquals("nothing reached the career", 0, w.fixtures.count { it.id >= AmateurBooks.MATCHES })
    }

    @Test
    fun aSeasonOpensAsItWasPlayed() {
        val w = world("lol", "valorant")
        val season = w.season
        val out = StringBuilder()

        // Before the first round: the draw, every match with its Monday, nobody has won anything.
        play(w, Dates.day(season, 1, 2), Dates.day(season, 1, 5))
        val draw = book(w, BookKey("lol", "KR", season))
        assertEquals("nothing played", 0, draw.world.fixtures.count { it.done })
        assertEquals("everybody twice", draw.comp.teamIds.size * (draw.comp.teamIds.size - 1), draw.world.fixtures.own())
        assertTrue("on Mondays", draw.world.fixtures.all { Dates.dow(it.day) == 1 })
        assertEquals("the first in February", Amateur.leagueDays(season).first.let { d -> var x = d; while (Dates.dow(x) != 1) x++; x }, draw.world.fixtures.minOf { it.day })

        // In the middle of the season: the rounds so far, the rest of the schedule.
        play(w, Dates.day(season, 2, 1), Dates.day(season, 4, 13))
        val si = Amateur.scene(w, "lol", "KR"); val kr = w.amScenes[si]
        // Korea has the LCK already, so its amateur league has nothing to turn into; Singapore could get a league of its own.
        assertEquals("LCK", Amateur.ownLeague(w, kr)?.short)
        assertNull(Amateur.ownLeague(w, w.amScenes[Amateur.scene(w, "lol", "SG")]))
        val half = book(w, BookKey("lol", "KR", season))
        val clubs = half.comp.teamIds.size
        assertTrue("rounds played", kr.round in 5 until Amateur.rounds(clubs))
        assertEquals("matches played", (0 until kr.round).sumOf { Amateur.pairs(clubs, it).size }, half.world.fixtures.count { it.done })
        assertEquals("the last on Monday 12 April", Dates.day(season, 4, 12), half.world.fixtures.filter { it.done }.maxOf { it.day })
        assertEquals("the next a week later", Dates.day(season, 4, 19), half.world.fixtures.filter { !it.done }.minOf { it.day })
        checkMatches(w, half)
        assertTrue("no award before the end", half.world.awards.isEmpty())

        play(w, Dates.day(season, 4, 14), Amateur.finalsDay(season))
        val print = HashMap<BookKey, String>()
        for ((id, country) in listOf("lol" to "KR", "lol" to "SG", "valorant" to "US", "valorant" to "BR")) {
            val i = Amateur.scene(w, id, country); val s = w.amScenes[i]
            val order = Amateur.standings(w, s)
            for (div in 0 until Amateur.divisions(s)) {
                val key = BookKey(id, country, season, div)
                val t0 = System.nanoTime()
                val b = book(w, key)
                val ms = (System.nanoTime() - t0) / 1_000_000
                out.append("$key: ${b.comp.teamIds.size} clubs, ${b.records.size} matches, ${b.records.values.sumOf { it.games.size }} maps, $ms ms\n")
                checkMatches(w, b)
                // The table is the career's.
                val mine = order.filter { s.clubs[it].div == div }
                val table = Stages.sortStandings(b.world, b.comp.stages[0].standings)
                assertEquals("$key: the clubs in the order of the table", mine, table.map { b.sides.getValue(it.teamId).club })
                for (row in table) { val ci = b.sides.getValue(row.teamId).club; assertEquals("$key: won", s.table[ci * 2], row.w); assertEquals("$key: lost", s.table[ci * 2 + 1], row.l) }
                assertEquals("$key: champion", mine[0], b.sides.getValue(b.comp.placements[0]).club)
                assertTrue("it is over", b.comp.done)
                // The awards of any other competition, and the amateurs' own.
                assertTrue("$key: an MVP", b.comp.mvp in b.comp.pstats)
                val teams = b.world.awards.filter { SplitAwards.isEventTeam(it.name) }
                assertEquals("$key: a first team", Catalogue.get(id).teamSize, teams.count { SplitAwards.eventTeam(it.name) == 0 })
                assertTrue("$key: a second team", teams.any { SplitAwards.eventTeam(it.name) == 1 })
                assertNotNull("$key: the play of the event", b.comp.bestPlay)
                val star = b.world.awards.filter { it.name.endsWith(SplitAwards.RISING) }
                assertTrue("$key: one rising star at most", star.size <= 1)
                // (On the day of the last match: somebody can turn 19 on the day after, when the book is closed.)
                val end = b.world.fixtures.filter { it.done }.maxOf { it.day }
                for (x in star) assertTrue("18 or younger", Dates.ageAt(b.world.players[x.playerId].birth, end) <= 18)
                // The same again, and the quick look agrees with it.
                val again = book(w, key)
                assertEquals("$key: the same season every time", print(b), print(again))
                val light = book(w, key, full = false)
                assertEquals("$key: the same results without the box scores", b.world.fixtures.map { Triple(it.day, it.winner, it.scoreA + it.scoreB * 10) }, light.world.fixtures.map { Triple(it.day, it.winner, it.scoreA + it.scoreB * 10) })
                assertTrue("light", light.records.isEmpty() && !light.played && b.played)
                print[key] = print(b)
            }
        }
        // Continental finals.
        for (cont in Amateur.CONTINENTS) for (id in w.titles) {
            val raw = w.amFinals["$id|$season|$cont"] ?: continue
            val key = BookKey(id, cont, season, -1)
            val b = book(w, key)
            checkMatches(w, b)
            fun side(tag: String) = raw.split(';').firstOrNull { it.startsWith(tag) }?.removePrefix(tag)
            fun of(k: Int) = b.sides.getValue(b.comp.placements[k]).let { "${it.scene}.${it.club}" }
            assertEquals("$key: the champion", side("W:"), of(0))
            assertEquals("$key: the runner-up", side("R:"), of(1))
            assertEquals("$key: every national champion took part", side("N:")!!.toInt(), b.comp.teamIds.size)
            assertEquals("$key: everybody has a place", b.comp.teamIds.size, b.comp.placements.toSet().size)
            assertTrue("$key: every match of the bracket was played", b.world.fixtures.all { it.done })
            assertTrue("$key: the final on the finals' day", b.world.fixtures.maxOf { it.day } == Amateur.finalsDay(season))
            assertTrue("$key: none before July", b.world.fixtures.minOf { it.day } >= Dates.day(season, 7, 1))
            if (b.comp.stages.size > 1) {
                assertEquals(StageType.GROUPS, b.comp.stages[0].type)
                // Who went on from the groups is who the table says.
                val on = b.comp.stages[1].teamIds.toSet()
                for (g in b.comp.stages[0].standings.groupBy { it.group }.values) assertEquals("$key: the first two of a group go on", Stages.sortStandings(b.world, g).take(2).map { it.teamId }.toSet(), g.map { it.teamId }.filter { it in on }.toSet())
            }
            out.append("$key: ${b.comp.teamIds.size} champions, ${b.records.size} matches\n")
            print[key] = print(b)
        }

        // Years later: the clubs have other players, the league another table; the season is still the same.
        w.day = Dates.day(season, 12, 31)
        Yearbooks.closeParts(w).forEach { }
        Amateur.seasonEnd(w)
        w.season++; w.day = Dates.day(w.season, 1, 1)
        play(w, w.day + 1, Dates.day(w.season, 3, 1))
        AmateurBooks.trim(); Yearbooks.trim()
        for ((key, was) in print) assertEquals("$key: the same after the New Year", was, print(book(w, key)))
        // The other seasons are one choice away, with the champions of each.
        val now = book(w, BookKey("lol", "KR", w.season))
        val last = now.editions.entries.single()
        assertEquals("last season is listed", BookKey("lol", "KR", season), last.value)
        val old = now.world.comps[last.key]
        assertEquals("with its champion", Amateur.champion(w, kr, season), now.sides.getValue(old.placements[0]).club)
        assertEquals("and the line-up that won", 5, old.pstats.size)

        // The season on file as it went when somebody played it again from an older save: this career's own records count.
        val lost = BookKey("lol", "KR", season); val asia = BookKey("lol", "Asia", season, -1)
        val file = Yearbooks.read(w, "lol", season)!!
        file.leagues.first { it.scene == si }.results.let { it[0] = it[0] xor 1 }
        file.finals.first { it.continent == "Asia" }.series.let { x -> val last = (0 until x.size / 4).maxOf { x[it * 4] }; val k = (0 until x.size / 4).first { x[it * 4] == last } * 4 + 3; x[k] = x[k] % 8 * 8 + x[k] / 8 }
        BoxStore.putFile(w.pagesName(), "amateur/lol-$season.yb", kotlinx.serialization.protobuf.ProtoBuf.encodeToByteArray(dev.uem.em.model.Yearbook.serializer(), file))
        Yearbooks.trim(); AmateurBooks.trim()
        val other = book(w, lost)
        assertTrue("the other story's line-ups are not this season's", other.nameless)
        for (row in other.comp.stages[0].standings) assertEquals("the career's table", kr.clubs[other.sides.getValue(row.teamId).club].seasons.first { it.season == season }.wins, row.w)
        assertEquals("the career's finalists", 2, book(w, asia).comp.placements.size)
        assertEquals("the leagues that went the same way", print[BookKey("lol", "SG", season)], print(book(w, BookKey("lol", "SG", season))))

        // Seasons from before the results were kept: the table is known, the scores are worked out to fit it, nobody knows who played.
        BoxStore.clear(); Yearbooks.trim(); AmateurBooks.trim()
        val b = book(w, lost)
        assertTrue("no line-ups", b.nameless && b.records.isEmpty())
        assertEquals("every result was worked out", b.world.fixtures.count { it.done }, b.fitted)
        for (row in Stages.sortStandings(b.world, b.comp.stages[0].standings).withIndex()) {
            val c = kr.clubs[b.sides.getValue(row.value.teamId).club].seasons.first { it.season == season }
            assertEquals("the place", c.place, row.index + 1); assertEquals("won", c.wins, row.value.w); assertEquals("lost", c.losses, row.value.l)
        }
        val fin = book(w, asia)
        assertEquals("the finalists of old finals", 2, fin.comp.placements.size)

        // A league that has turned professional since: its amateur seasons keep their name, their champion and their page.
        val sg = w.amScenes[Amateur.scene(w, "lol", "SG")]
        sg.status = dev.uem.em.model.AmScene.PRO; sg.since = w.season; sg.leagueId = w.leagues.first { it.titleId == "lol" }.id
        AmateurBooks.trim()
        assertEquals("the scene's league now", w.leagues[sg.leagueId].name, Amateur.name(w, sg))
        assertEquals("the page of its past", "Singapore LoL Amateur League", dev.uem.em.ui.AmateurView.detail(w, "lol", "SG").single().name)
        assertTrue("a season of its past", book(w, BookKey("lol", "SG", season)).comp.name.startsWith("Singapore LoL Amateur League $season"))
        fun row(year: Int) = dev.uem.em.ui.AmateurView.board(w, "lol", year).scenes.first { it.country == "SG" }
        assertTrue("professional now", row(w.season).pro)
        assertTrue("amateur in $season", row(season).let { !it.pro && it.name == "Singapore LoL Amateur League" && it.champion?.index == Amateur.champion(w, sg, season) })
        // The way from a league's page to its amateur seasons: from the league that grew out of the scene, also when it has changed its level since
        // (the country's other clubs play on as amateurs), not from a real national league that joined the career in the same year.
        fun league(since: Int, src: String = "") = dev.uem.em.model.League(w.leagues.size, "lol", dev.uem.em.data.GameData.regionOf("SG"), 2, "Singapore LoL League", "SG LoL",
            real = src.isNotEmpty(), realSrc = src, since = since, country = "SG").also { w.leagues.add(it) }
        sg.past += intArrayOf(season + 1, 0, 1, 0, 1)
        val grown = league(season + 1)
        assertEquals("its last amateur season", season, Amateur.before(w, grown)?.second); assertTrue("its scene", Amateur.before(w, grown)?.first === sg)
        assertEquals("the same after it went up", season, Amateur.before(w, league(season + 3).also { it.predecessors.add(grown.id) })?.second)
        assertNull("a real league that joined", Amateur.before(w, league(season + 1, "data")))
        assertNull("there since the career began", Amateur.before(w, w.leagues.first { it.titleId == "lol" && it.tier == 1 }))
        println(out)
        java.io.File("build/amateur-books.txt").writeText(out.toString())
    }

    /**
     * The national open cups of December, professional clubs among them: a bracket with results in the career, and the page of any other
     * competition when somebody opens it, at the draw, while it is played and years later.
     */
    @Test
    fun aNationalCupOpensAsItWasPlayed() {
        val w = world("lol", "cs2", seed = "am-cups")
        val year = 2026; val last = OpenCups.finalDay(year)
        fun cups(from: Int, to: Int) { for (d in from..to) { w.day = d; OpenCups.daily(w) } }
        cups(OpenCups.drawDay(year), OpenCups.drawDay(year))
        fun edition(key: BookKey) = w.amScenes[Amateur.scene(w, key.titleId, key.place)].let { s -> s to s.cups.single { it.season == key.season } }
        // One cup of each size in both games, and those that are not full (some clubs have no match in the first round).
        val keys = w.titles.flatMap { id ->
            val all = Amateur.scenes(w, id).map { w.amScenes[it] }.filter { it.cups.isNotEmpty() }
            (all.distinctBy { OpenCups.size(it.cups[0]) } + all.filter { it.cups[0].seeds.size < OpenCups.size(it.cups[0]) }.take(1)).distinct().map { BookKey(id, it.country, year, BookKey.CUP) }
        }
        assertTrue("cups of several sizes: $keys", keys.size >= 5 && keys.map { OpenCups.size(edition(it).second) }.toSet().size == 3)
        /** The bracket on the page is the career's: who met whom, on which day, best of how many, and the result as far as it is played. */
        fun check(key: BookKey, b: Book) {
            val (s, e) = edition(key)
            fun club(x: Int) = b.sides.entries.single { (_, v) -> if (x >= 0) v.scene < 0 && v.team == x else v.scene >= 0 && v.club == -1 - x }.key
            val open = OpenCups.matches(e).filter { !it.bye && it.a != null && it.b != null }
            assertEquals("$key: matches", open.size, b.world.fixtures.own())
            for (m in open) {
                val f = b.world.fixtures.first { setOf(it.a, it.b) == setOf(club(m.a!!), club(m.b!!)) && (it.nodeId == "third") == m.third }
                assertEquals("$key: the day of ${OpenCups.roundName(m, OpenCups.size(e))}", m.day, f.day); assertEquals("$key: best of", m.bestOf, f.bestOf)
                assertEquals("$key: played", m.played, f.done)
                if (m.played) { assertEquals("$key: the winner", club(m.winner!!), f.winner); assertEquals("$key: maps", setOf(club(m.a!!) to m.wonA, club(m.b!!) to m.wonB), setOf(f.a to f.scoreA, f.b to f.scoreB)) }
            }
            for (x in e.seeds) {
                val side = b.world.teams[club(x)]
                assertEquals("$key: its name", OpenCups.name(w, s, x), side.name)
                // A professional club has its own players, whoever they were on the cup's first day.
                if (x >= 0 && !e.scores.any { it != 0 }) assertEquals("$key: ${side.name}'s line-up", w.teams[x].lineup.toList(), side.lineup.map { b.people.getValue(it).pid })
            }
            if (OpenCups.over(e)) assertEquals("$key: places", OpenCups.placings(e).map { club(it) }, b.comp.placements)
        }
        for (key in keys) { val b = book(w, key); check(key, b); checkMatches(w, b); assertEquals("nothing played yet", 0, b.records.size); assertTrue("known", !b.nameless) }

        // Half-way: the rounds so far; whoever joins a club now does not change who has played.
        cups(OpenCups.drawDay(year) + 1, last - 4)
        val half = keys.associateWith { print(book(w, it).also { b -> check(it, b); checkMatches(w, b); assertTrue("a round was played", b.records.isNotEmpty()); assertTrue("no award before the end", b.world.awards.isEmpty()) }) }
        val swapped = w.teams.filter { it.active && it.lineup.size == 5 && it.nationalOf.isEmpty() }
        for (t in swapped) { val five = t.lineup.toList(); t.lineup.clear(); t.lineup.addAll(five.reversed()) }
        AmateurBooks.trim(); Yearbooks.trim()
        for ((key, was) in half) assertEquals("$key: the line-ups of the first day", was, print(book(w, key)))

        cups(last - 3, last)
        val out = StringBuilder(); val print = HashMap<BookKey, String>()
        for (key in keys) {
            val t0 = System.nanoTime(); val b = book(w, key); val ms = (System.nanoTime() - t0) / 1_000_000
            check(key, b); checkMatches(w, b)
            assertTrue("$key: over", b.comp.done)
            assertTrue("$key: an MVP", b.comp.mvp in b.comp.pstats)
            assertEquals("$key: a first team", 5, b.world.awards.count { SplitAwards.isEventTeam(it.name) && SplitAwards.eventTeam(it.name) == 0 })
            assertTrue("$key: the play of the cup", b.comp.bestPlay.isNotBlank())
            print[key] = print(b)
            out.append("$key: ${b.comp.teamIds.size} clubs, ${b.records.size} matches, ${b.records.values.sumOf { it.games.size }} maps, $ms ms\n")
        }
        // A year later: other clubs, players and supporters, and a new cup; the old one is still the same, one choice away.
        w.season = year + 1
        for (o in w.orgs) { o.rep = 50.0; o.fans *= 1.7 }
        cups(OpenCups.drawDay(year + 1), OpenCups.finalDay(year + 1))
        AmateurBooks.trim(); Yearbooks.trim()
        for ((key, was) in print) {
            assertEquals("$key: the same a year later", was, print(book(w, key)))
            val now = book(w, key.copy(season = year + 1), full = false)
            val (id, before) = now.editions.entries.single()
            assertEquals("last year's cup is listed", key, before)
            val (s, e) = edition(key)
            assertEquals("with its winner", OpenCups.name(w, s, OpenCups.winner(e)!!), now.world.teams[now.world.comps[id].placements[0]].name)
            assertEquals("and the line-up that won", 5, now.world.comps[id].pstats.size)
        }
        // No file (it was lost): the results are still there.
        BoxStore.clear(); Yearbooks.trim(); AmateurBooks.trim()
        val lost = book(w, keys[0])
        assertTrue("no line-ups", lost.nameless && lost.records.isEmpty()); check(keys[0], lost)
        println(out)
        java.io.File("build/amateur-cups.txt").writeText(out.toString())
    }

    /** The seasons are files beside the save: a copy of the career and an exported one have them too. */
    @Test
    fun theSeasonsTravelWithTheCareer() {
        val here = SaveStore(temp.newFolder("here")); val there = SaveStore(temp.newFolder("there"))
        val w = world("valorant", seed = "am-travel")
        BoxStore.store = here.pages()
        try {
            val season = w.season
            play(w, Dates.day(season, 1, 30), Amateur.finalsDay(season))
            here.save("slot", w)
            val keys = listOf(BookKey("valorant", "US", season), BookKey("valorant", "Europe", season, -1))
            val was = keys.map { print(book(w, it)) }
            assertTrue("box scores", was.all { it.length > 10_000 })
            val sent = java.io.ByteArrayOutputStream().also { here.export("slot", it) }.toByteArray()
            val copy = here.load(here.saveAs("Second career", w))
            for (v in listOf(copy to here, there.load(there.import(sent.inputStream()).slot) to there)) {
                BoxStore.store = v.second.pages(); Yearbooks.trim(); AmateurBooks.trim()
                for ((k, key) in keys.withIndex()) assertEquals("$key", was[k], print(book(v.first, key)))
            }
        } finally { BoxStore.store = null; BoxStore.clear() }
    }

    /** A club that loses players during the year (to professional clubs) signs others; nobody plays with four. */
    @Test
    fun aClubShortOfPlayersFindsOthers() {
        val w = world("lol", seed = "am-refill")
        val (first, _) = Amateur.leagueDays(w.season)
        play(w, w.day, first + 13)
        val pool = Amateur.pool(w, "lol")
        val short = w.amScenes.indices.filter { w.amScenes[it].let { s -> s.status == AmScene.AMATEUR && Amateur.active(s).isNotEmpty() } }
            .map { si -> si to Amateur.active(w.amScenes[si]).first { ci -> w.amScenes[si].clubs[ci].let { it.teamId < 0 && it.roster.size == 6 } } }.take(2)
        fun club(k: Int) = w.amScenes[short[k].first].clubs[short[k].second]
        // Three stop playing at the first club; two of the second one's are between clubs.
        for (i in club(0).roster.take(3)) { pool.club[i] = -1; pool.pid[i] = -2 }
        club(0).roster = club(0).roster.drop(3).toIntArray()
        val free = club(1).roster.take(2)
        for (i in free) pool.club[i] = -1
        club(1).roster = club(1).roster.drop(2).toIntArray()
        val before = pool.size
        play(w, first + 14, first + 21)
        for (k in 0..1) {
            val (si, ci) = short[k]
            assertEquals("a line-up", 5, club(k).roster.size)
            assertEquals("somebody in every position", club(k).roster.toSet(), Amateur.lineup(w, w.amScenes[si], ci).toSet())
            assertTrue("their club", club(k).roster.all { pool.club[it] == ci && pool.scene[it] == si })
        }
        assertTrue("newcomers: ${pool.size - before}", pool.size - before in 2..3)
        assertTrue("those between clubs first", free.any { it in club(1).roster })

        // A full team in a league played as a table: the bench fills an empty place.
        val team = w.teams.first { it.titleId == "lol" && it.active && it.roster.size >= 6 && it.lineup.size == 5 && it.lineup.all { p -> p >= 0 } }
        val five = team.lineup.toList()
        assertEquals(five, Amateur.complete(w, team, 5))
        team.lineup = five.toMutableList().also { it[2] = -1 }
        val filled = Amateur.complete(w, team, 5)
        assertTrue("five players", filled.toSet().size == 5 && filled.all { it in team.roster })
        assertEquals("the others stay", five.filterIndexed { k, _ -> k != 2 }, filled.filterIndexed { k, _ -> k != 2 })
    }

    /** Winners for a table whose results nobody kept: any set of results a season could have had is found again. */
    @Test
    fun resultsThatFitATable() {
        val rng = Rng.of("fit")
        repeat(300) { k ->
            val n = rng.int(2, 11)
            val matches = (0 until Amateur.rounds(n)).flatMap { Amateur.pairs(n, it) }
            // Some seasons have a club that wins everything, others none.
            val edge = rng.float(0.0, 1.2)
            val won = IntArray(n)
            for ((a, b) in matches) won[if (rng.chance(1.0 / (1.0 + Math.exp((a - b) * edge)))) a else b]++
            val first = AmateurBooks.fit(Rng.derive("fit", k), matches, won.copyOf())
            assertNotNull("season $k", first)
            val have = IntArray(n)
            for ((i, m) in matches.withIndex()) have[if (first!![i]) m.first else m.second]++
            assertEquals("season $k", won.toList(), have.toList())
        }
        assertNull("a table no season gives", AmateurBooks.fit(Rng.of("x"), listOf(0 to 1), intArrayOf(2, 0)))
    }

    /** A list that starts at a high number: found by number, walked from its first item, and the next item goes on. */
    @Test
    fun aListFromAHighNumber() {
        val l = NumberedFrom<String>(1000)
        assertTrue(l.isEmpty())
        l.add("a"); l.add("b"); l.add("c")
        assertEquals(1003, l.size); assertEquals("b", l[1001]); assertNull(l.getOrNull(5)); assertNull(l.getOrNull(1003))
        assertEquals(listOf("a", "b", "c"), l.map { it })
        assertEquals("c", l.last()); assertEquals("a", l.first { it != "x" }); assertEquals("b", l.lastOrNull { it != "c" })
        assertEquals(listOf("a", "c"), l.filter { it != "b" })
        assertEquals(listOf("c", "b", "a"), l.sortedByDescending { it })
        assertEquals(2, l.count { it > "a" })
    }

    private fun List<*>.own(): Int = (this as NumberedFrom<*>).own.size
}
