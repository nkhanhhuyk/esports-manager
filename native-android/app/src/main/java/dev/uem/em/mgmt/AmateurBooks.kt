package dev.uem.em.mgmt

import dev.uem.em.comp.Fearless
import dev.uem.em.comp.Progress
import dev.uem.em.comp.Stages
import dev.uem.em.core.Dates
import dev.uem.em.core.NumberedFrom
import dev.uem.em.core.Rng
import dev.uem.em.data.GameData
import dev.uem.em.game.Advance
import dev.uem.em.gen.GenCtx
import dev.uem.em.gen.PlayerGen
import dev.uem.em.model.AmClub
import dev.uem.em.model.AmScene
import dev.uem.em.model.CompStats
import dev.uem.em.model.CompTier
import dev.uem.em.model.Competition
import dev.uem.em.model.FinalsYear
import dev.uem.em.model.Fixture
import dev.uem.em.model.IntList
import dev.uem.em.model.LeagueYear
import dev.uem.em.model.MatchRecord
import dev.uem.em.model.Org
import dev.uem.em.model.PatchRec
import dev.uem.em.model.Player
import dev.uem.em.model.PrepPlan
import dev.uem.em.model.QualEntry
import dev.uem.em.model.Registration
import dev.uem.em.model.STAGE_KEY
import dev.uem.em.model.Stage
import dev.uem.em.model.StageType
import dev.uem.em.model.Standing
import dev.uem.em.model.Team
import dev.uem.em.model.Trophy
import dev.uem.em.model.World
import dev.uem.em.model.YearSquad
import dev.uem.em.sim.Early
import dev.uem.em.sim.LiveSeries
import dev.uem.em.sim.SeriesIntel
import dev.uem.em.sim.SeriesOutcome
import dev.uem.em.sim.StatBook
import dev.uem.em.sim.VetoSession
import dev.uem.em.titles.Catalogue
import dev.uem.em.titles.CharDef
import dev.uem.em.titles.Engine
import dev.uem.em.titles.MapDef
import dev.uem.em.titles.TitleDef
import java.util.concurrent.Callable
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * An amateur season a page can show: a division of a country's league ([place]: the country); with [division] [FINALS] a continent's
 * Amateur Finals ([place]: the continent); with [CUP] a country's open cup in the December of [season].
 */
data class BookKey(val titleId: String, val place: String, val season: Int, val division: Int = 0) {
    val finals: Boolean get() = division == FINALS
    val cup: Boolean get() = division == CUP

    companion object { const val FINALS = -1; const val CUP = -2 }
}

/**
 * An amateur season opened like a book: a small world of its own that holds one competition with its clubs, players, matches and
 * (once [played]) box scores, statistics and awards, so the ordinary competition and match pages show it. It is never saved and
 * nothing in it reaches the career. Its players, clubs and matches have numbers no list of the career reaches (see
 * [AmateurBooks.PLAYERS]), so a link knows which of the two it belongs to; [people] and [sides] say who they are there.
 */
class Book internal constructor(val key: BookKey, val gameSeed: String) {
    /** [seed]: the number as a prospect (0: none known); [pid]: the career's player (-1: none at the time). */
    class Person(val seed: Long, val pid: Int, val country: String, val birth: Int)
    /** A club: its country's place in World.amScenes, its own in the scene, and its team record (-1: none when the book was made). A professional team in a cup: scene -1, twice its team. */
    class Side(val scene: Int, val club: Int, val team: Int)

    lateinit var world: World
        internal set
    var compId = -1
        internal set
    val comp: Competition get() = world.comps[compId]
    val people = HashMap<Int, Person>()
    val sides = HashMap<Int, Side>()
    /** The box scores by match. */
    val records = HashMap<Int, MatchRecord>()
    /** The other seasons the page can go to, by competition. */
    val editions = HashMap<Int, BookKey>()
    /** Where the clubs stand in the career's own table (from 0): decides between clubs level on everything the table shows. */
    internal val place = HashMap<Int, Int>()
    /** The matches were played through: there are box scores, statistics and (when it is over) awards. */
    var played = false
        internal set
    /** Matches whose winner was worked out from the final table (their results were not kept). */
    var fitted = 0
        internal set
    /** Nobody knows who played: the season has results, but no line-ups and no box scores. */
    var nameless = false
        internal set
}

/**
 * Amateur competitions by year with everything a professional one has (the owner, 24 Dec 2026: "do like the other leagues and
 * competitions with a proper competition page and i can look through each year and see the results ... also the box scores of
 * matches also. also all the awards").
 *
 * About 240 amateur leagues a game are played as tables: who won each series, and with whom, is kept (see [Yearbooks]); the games
 * themselves would fill the phone. They are worked out when somebody opens the season: the same clubs with the same line-ups on the
 * characters, maps and patches of the time, each series played by the quick model until the known side wins the known maps. All
 * draws come from the career's seed and the match, so a season looks the same every time it is opened, also years later.
 */
object AmateurBooks {
    /** The first number of a book's players, clubs (and competitions) and matches: more than a career ever has. */
    const val PLAYERS = 1_000_000
    const val CLUBS = 500_000
    const val MATCHES = 5_000_000

    // ------------------------------------------------------------------ what a book is made of

    internal class Club(val scene: Int, val index: Int, val name: String, val short: String, val country: String, val style: String, val team: Int, val real: Boolean,
                        val colors: List<String>, val mark: Int, val fans: Double, val place: Int, val how: String, val rep: Double = 6.0) { val pro get() = scene < 0 }
    internal class Human(val seed: Long, val pid: Int, val birth: Int, val ca: Double, val heroes: String?, val first: String, val last: String, val handle: String, val nat: String, val country: String)
    /** A club's line-up from a round on. */
    internal class Five(val club: Int, val from: Int, val people: List<Human?>)
    /** A series: the stage and round, both clubs (place in the list), and the maps they won (null: still to be played). */
    internal class Match(val stage: Int, val round: Int, val day: Int, val a: Int, val b: Int, val score: IntArray?, val group: Int = 0)
    /** Another season of the same league or finals: its first two clubs and the line-up that won it. */
    internal class Edition(val season: Int, val name: String, val champion: Club, val second: Club?, val five: List<Human?>)

    /**
     * Everything a book is made of, read from the career in one go. The rest is worked out from it without looking at the
     * career again, so a simulation can go on meanwhile.
     */
    class Source internal constructor(
        val key: BookKey, internal val seed: String, internal val titles: List<String>, internal val t: TitleDef,
        internal val name: String, internal val short: String, internal val today: Int, internal val over: Boolean,
        internal val stages: List<Stage>, internal val prize: Double, internal val prestige: Int, internal val defKey: String, internal val entrants: String, internal val region: String,
        internal val clubs: List<Club>, internal val fives: List<Five>, internal val matches: List<Match>, internal val fitted: Int,
        /** Finals: the clubs in the bracket's seed order (empty: a league, or only the two finalists are known). */
        internal val bracket: List<Int>, internal val groups: List<Int>,
        internal val editions: List<Edition>,
        /** The draft rule of its series ("none", see comp.Fearless). */
        internal val fearless: String = "none",
    ) {
        /** Coaches on the team voice in fights (MOBAs): the game's rule at the time. */
        internal var comms = false
        /** The line-ups are known, so its matches can be played through ([play]). */
        val known: Boolean get() = fives.isNotEmpty()
        internal lateinit var characters: List<Pair<Int, CharDef>>
        internal lateinit var maps: List<MapDef>
        internal lateinit var patches: List<PatchRec>
        internal lateinit var added: World
    }

    /** What the career knows of an amateur season; null when it was never played. Reads the season's file: not on the main thread, and not while a simulation runs. */
    fun source(w: World, key: BookKey): Source? {
        val src = (if (key.cup) cup(w, key) else if (key.finals) finals(w, key) else league(w, key)) ?: return null
        val last = src.matches.maxOfOrNull { it.day } ?: w.day
        // The game as it was: characters, maps and patches of the time, what other seasons' patches added stays out.
        val released = w.customChars.filter { it.titleId == key.titleId }.associate { it.id to (if (it.day > 0) it.day else Dates.day(it.season, 1, 1)) }
        src.characters = src.t.characters.map { (released[it.id] ?: 0) to it }
        src.maps = mapsIn(w, src.t, key.season)
        src.patches = w.patches.filter { it.titleId == key.titleId && it.day <= last }
        src.comms = src.t.isMoba && PatchState.comms(w, key.titleId, src.matches.minOfOrNull { it.day } ?: w.day)
        src.added = World(w.seed, "", w.day, key.season, src.titles).also { a ->
            a.metaRule = w.metaRule
            val until = if (key.cup) key.season else key.season - 1
            a.customItems.addAll(w.customItems.filter { it.season <= until }); a.customRunes.addAll(w.customRunes.filter { it.season <= until })
            a.customSpells.addAll(w.customSpells.filter { it.season <= until }); a.customNeutrals.addAll(w.customNeutrals.filter { it.season <= until })
        }
        return src
    }

    /** A shooter's map pool in a season: the pool the game began with and the changes since (as [MapPools.rollover] makes them). */
    private fun mapsIn(w: World, t: TitleDef, season: Int): List<MapDef> {
        if (t.isMoba) return t.maps
        fun pool(until: Int): List<String> {
            val start = Catalogue.startingPool(t.id).map { it.id }
            val now = start.toMutableList()
            for (c in w.mapPoolLog) if (c.titleId == t.id && c.applied && c.effective <= until) {
                if (c.removed in now) now.remove(c.removed) else if (now.size >= start.size) now.removeAt(0)
                if (c.added !in now) now.add(c.added)
            }
            return now
        }
        // (A pool the commissioner changed by hand is not in the log: then every season has today's.)
        if (pool(w.season).toSet() != t.maps.map { it.id }.toSet()) return t.maps
        return pool(season).mapNotNull { id -> t.allMaps.firstOrNull { it.id == id } }.ifEmpty { t.maps }
    }

    private fun club(w: World, si: Int, ci: Int, place: Int, how: String): Club {
        val s = w.amScenes[si]; val c = s.clubs[ci]
        val team = w.teams.getOrNull(if (c.teamId >= 0) c.teamId else c.past)
        val org = team?.let { w.orgs.getOrNull(it.orgId) }
        val style = Rng.derive(w.seed, "am-record", si, ci).pick(Catalogue.get(s.titleId).styles)
        return Club(si, ci, team?.name ?: c.name, team?.short ?: c.short, s.country, style, team?.id ?: -1, team?.real == true, org?.colors?.toList().orEmpty(),
            if (org != null) org.mark else Amateur.mark(s.titleId, si, ci), c.fans, place, how)
    }

    /** People by what the file kept of them: a full player by their record, a prospect by their number (also one who became a full player since). */
    private class Names(val w: World, val titleId: String) {
        private val made: Map<Long, Player> by lazy { HashMap<Long, Player>().also { m -> for (p in w.players) if (p.amSeed != 0L) m[p.amSeed] = p } }

        fun human(seed: Long, id: Int, birth: Int, ca: Double, heroes: String?, country: String): Human? {
            if (seed == 0L && id < 0) return null
            val p = w.players.getOrNull(id) ?: made[seed]
            if (p != null) return Human(if (seed != 0L) seed else p.amSeed, if (id >= 0) id else -1, birth, ca, heroes, p.first, p.last, p.handle, p.nat, country)
            val (first, last, handle) = Amateur.person(w, titleId, country, seed)
            return Human(seed, -1, birth, ca, heroes, first, last, handle, country, country)
        }

        /** [n] players of a squad from its [from]-th on. */
        fun five(q: YearSquad, from: Int, n: Int, country: String): List<Human?> {
            var h = (0 until from.coerceAtMost(q.size)).count { q.pid[it] > 0 }
            return List(n) { k ->
                val i = from + k
                val heroes = if (i < q.size && q.pid[i] > 0) q.heroes.getOrNull(h++) else null
                if (q.none(i)) null else human(q.seed[i], q.pid[i] - 1, q.birth[i], q.ca[i] / 10.0, heroes, country)
            }
        }

        /** A line-up as AmScene.winners keeps one. */
        fun kept(five: LongArray, country: String, day: Int): List<Human?> = five.map { x -> if (x == 0L) null else if (x < 0) human(0L, (-x - 1).toInt(), day - 7000, 50.0, null, country) else human(x, -1, day - 7000, 50.0, null, country) }
    }

    /**
     * Whether a season's file tells what this career has on record: who played in the division and what they won. The saves of a career
     * share their files, so a season that was played again from an older save is on file as it went there.
     */
    internal fun own(s: AmScene, y: LeagueYear, key: BookKey): Boolean {
        val n = y.sizes.getOrNull(key.division) ?: return false
        val at = y.sizes.take(key.division).sum()
        val wins = IntArray(n); var all = true
        for (r in 0 until minOf(y.rounds, Amateur.rounds(n))) {
            val x = y.results.getOrElse(r * y.sizes.size + key.division) { -1 }
            if (x < 0) all = false else for ((k, p) in Amateur.pairs(n, r).withIndex()) wins[if ((x shr k) and 1 == 1) p.first else p.second]++
        }
        return (0 until n).all { k ->
            val mine = (s.clubs.getOrNull(y.clubs[at + k]) ?: return false).seasons.firstOrNull { it.season == key.season }
            mine == null || (mine.division == key.division && if (all) mine.wins == wins[k] else mine.wins >= wins[k])
        }
    }

    /** The same for a continent's finals: their last match as the career has it. */
    private fun own(f: FinalsYear, champion: Pair<Int, Int>, second: Pair<Int, Int>?): Boolean {
        fun club(k: Int) = f.clubs[k * 2] to f.clubs[k * 2 + 1]
        val rows = (0 until f.series.size / 4).map { k -> IntArray(4) { f.series[k * 4 + it] } }
        val last = rows.maxOfOrNull { it[0] } ?: return (0 until f.clubs.size / 2).any { club(it) == champion }
        return rows.any { x ->
            val first = x[3] / 8 > x[3] % 8
            x[0] == last && club(if (first) x[1] else x[2]) == champion && (second == null || club(if (first) x[2] else x[1]) == second)
        }
    }

    /** A division of a country's league in one season. */
    private fun league(w: World, key: BookKey): Source? {
        val si = Amateur.scene(w, key.titleId, key.place)
        val s = w.amScenes.getOrNull(si) ?: return null
        val t = Catalogue.get(key.titleId)
        val size = t.lineup.size
        val running = key.season == w.season
        val year = Yearbooks.league(w, si, key.season)?.takeIf { running || own(s, it, key) }
        if (running && year == null) return null
        fun log(c: AmClub) = c.seasons.firstOrNull { it.season == key.season && it.division == key.division }
        val at = year?.sizes?.take(key.division)?.sum() ?: 0
        // (Without a file: the clubs whose own record names the season. They met in this order too: the draw goes by their numbers.)
        val act = if (year != null) (0 until (year.sizes.getOrNull(key.division) ?: return null)).map { year.clubs[at + it] } else s.clubs.indices.filter { log(s.clubs[it]) != null }
        if (act.size < 2) return null
        val divs = year?.sizes?.size ?: ((s.clubs.maxOfOrNull { c -> c.seasons.maxOfOrNull { if (it.season == key.season) it.division else 0 } ?: 0 } ?: 0) + 1)
        val total = Amateur.rounds(act.size)
        val played = if (year != null) minOf(year.rounds, total) else total
        val over = !running || played >= total || w.day > Amateur.leagueDays(key.season).second
        // Where they stand and what they won, as the career has it.
        val table = if (running) Amateur.standings(w, s).filter { s.clubs[it].div == key.division }.withIndex().associate { (k, ci) -> ci to k } else act.associateWith { (log(s.clubs[it])?.place ?: 99) - 1 }
        val won = IntArray(act.size) { k -> if (running) s.table.getOrElse(act[k] * 2) { 0 } else log(s.clubs[act[k]])?.wins ?: 0 }

        // The winners round by round; what was not kept has to fit the table.
        val first = Array(total) { r -> val x = year?.results?.getOrNull(r * divs + key.division) ?: -1; val n = Amateur.pairs(act.size, r).size; if (r >= played || x < 0) null else BooleanArray(n) { k -> (x shr k) and 1 == 1 } }
        var fitted = 0
        val open = (0 until played).filter { first[it] == null }
        if (open.isNotEmpty()) {
            val need = won.copyOf()
            for (r in 0 until played) first[r]?.let { f -> for ((k, p) in Amateur.pairs(act.size, r).withIndex()) need[if (f[k]) p.first else p.second]-- }
            val list = open.flatMap { r -> Amateur.pairs(act.size, r) }
            val fit = fit(Rng.derive(w.seed, "am-fit", si, key.season, key.division), list, need)
            if (fit != null) { fitted = list.size; var i = 0; for (r in open) first[r] = BooleanArray(Amateur.pairs(act.size, r).size) { fit[i++] } }
        }
        // One round each Monday from February on; a season that began late has them in a row up to now.
        val (from, to) = Amateur.leagueDays(key.season)
        var monday = Amateur.monday(from)
        if (running && w.day in from..to && played in 1 until total) { var last = w.day; while (Dates.dow(last) != 1) last--; monday = last - 7 * (played - 1) }
        val matches = ArrayList<Match>()
        for (r in 0 until total) {
            if (over && first[r] == null) continue
            for ((k, p) in Amateur.pairs(act.size, r).withIndex()) {
                val x = first[r]?.let { f -> Amateur.series(w, si, key.season, key.division, r, k, act[p.first], act[p.second], f[k]) }
                matches.add(Match(0, r, monday + 7 * r, p.first, p.second, x?.let { intArrayOf(it.wonA, it.wonB) }))
            }
        }
        // (The maps of a season nobody kept have to fit the order of the table as well.)
        if (fitted > 0) level(matches, act.size, IntArray(act.size) { k -> table[act[k]] ?: 99 })
        val names = Names(w, key.titleId)
        val fives = ArrayList<Five>()
        if (year != null) {
            for (k in act.indices) fives.add(Five(k, 0, names.five(year.people, (at + k) * size, size, s.country)))
            for (j in 0 until year.changes.size / 2) { val k = year.changes[j * 2] - at; if (k in act.indices) fives.add(Five(k, year.changes[j * 2 + 1], names.five(year.people, (year.clubs.size + j) * size, size, s.country))) }
        }
        val base = Amateur.leagueName(s)
        val part = if (divs > 1) " · Division ${key.division + 1}" else ""
        return Source(key, w.seed, w.titles, t, "$base ${key.season}$part", "${s.country} Am" + (if (key.division > 0) " D${key.division + 1}" else ""), w.day, over,
            listOf(Stage("Season", StageType.DRR, monday, 3, listOf(1), daysBetween = 7)), if (key.division == 0) 8_000.0 else 3_000.0, 6, "${key.titleId}:am:${s.country}", "amleague:${key.titleId}:${s.country}",
            GameData.countries[s.country]?.region ?: "", act.mapIndexed { k, ci -> club(w, si, ci, table[ci] ?: 99, "club of the division") }, fives, matches, fitted, emptyList(), emptyList(),
            // The other seasons of the division, from the clubs' own records (the first division's champions with their line-up).
            years(w, si, key, names, "$base %d$part"))
    }

    private fun years(w: World, si: Int, key: BookKey, names: Names, name: String): List<Edition> {
        val s = w.amScenes[si]
        val size = Catalogue.get(key.titleId).lineup.size
        val top = HashMap<Int, IntArray>()
        for ((ci, c) in s.clubs.withIndex()) for (x in c.seasons) if (x.division == key.division && x.place in 1..2 && x.season != key.season) top.getOrPut(x.season) { intArrayOf(-1, -1) }[x.place - 1] = ci
        return top.filter { it.value[0] >= 0 }.toSortedMap().map { (season, two) ->
            val k = if (key.division == 0) (0 until s.past.size / 5).firstOrNull { s.past[it * 5] == season } ?: -1 else -1
            val five = if (k < 0) emptyList() else names.kept(LongArray(size) { r -> s.winners.getOrElse(k * size + r) { 0L } }, s.country, Dates.day(season, 7, 1))
            Edition(season, name.format(season), club(w, si, two[0], 0, ""), two[1].takeIf { it >= 0 }?.let { club(w, si, it, 1, "") }, five)
        }
    }

    /** A continent's finals: every series when they are on file, else the two finalists. */
    private fun finals(w: World, key: BookKey): Source? {
        val t = Catalogue.get(key.titleId)
        val size = t.lineup.size
        fun row(season: Int): Triple<Pair<Int, Int>, Pair<Int, Int>?, List<Int>>? {
            val raw = w.amFinals["${key.titleId}|$season|${key.place}"] ?: return null
            fun side(tag: String) = raw.split(';').firstOrNull { it.startsWith(tag) }?.removePrefix(tag)?.split('.')?.mapNotNull { it.toIntOrNull() }?.takeIf { it.size == 2 && w.amScenes.getOrNull(it[0])?.clubs?.getOrNull(it[1]) != null }?.let { it[0] to it[1] }
            return Triple(side("W:") ?: return null, side("R:"), raw.substringAfter(";P:", "").split(',').mapNotNull { it.toIntOrNull() })
        }
        val (champion, second, _) = row(key.season) ?: return null
        val f = Yearbooks.finals(w, key.titleId, key.season, key.place)?.takeIf { own(it, champion, second) }
        val names = Names(w, key.titleId)
        fun how(si: Int) = "champion of the ${Amateur.leagueName(w.amScenes[si])}"
        val end = Amateur.finalsDay(key.season)
        val clubs = ArrayList<Club>(); val fives = ArrayList<Five>(); val matches = ArrayList<Match>()
        var bracket = emptyList<Int>(); var groups = 0; var start = end; var knock = end
        if (f == null) for ((k, e) in listOfNotNull(champion, second).withIndex()) clubs.add(club(w, e.first, e.second, k, how(e.first)))
        else {
            val n = f.clubs.size / 2
            for (k in 0 until n) {
                clubs.add(club(w, f.clubs[k * 2], f.clubs[k * 2 + 1], k, how(f.clubs[k * 2])))
                fives.add(Five(k, 0, names.five(f.people, k * size, size, w.amScenes[f.clubs[k * 2]].country)))
            }
            groups = f.groups
            val series = (0 until f.series.size / 4).map { k -> IntArray(4) { f.series[k * 4 + it] } }
            val rounds = (series.maxOfOrNull { it[0] } ?: 0) + 1; val days = -(series.minOfOrNull { it[0] } ?: 0)
            // The last match is on the finals' day, the bracket's rounds on the days before it, the groups from 2 July on.
            knock = end - (rounds - 1); start = if (groups > 0) minOf(knock - 1, Dates.day(key.season, 7, 2)) else knock
            for (x in series) {
                val day = if (x[0] < 0) start + (-1 - x[0]) * (knock - start) / days else knock + x[0]
                matches.add(Match(if (groups > 0 && x[0] >= 0) 1 else 0, x[0], day, x[1], x[2], intArrayOf(x[3] / 8, x[3] % 8), f.group.getOrElse(x[1]) { 0 }))
            }
            val open = series.filter { it[0] == 0 }
            bracket = if (groups > 0) open.map { it[1] } + open.map { it[2] }.reversed() else (0 until n).toList()
        }
        val stages = if (groups == 0) listOf(Stage("Playoffs", StageType.SINGLE_ELIM, knock, 3, listOf(1, 3, 5), daysBetween = 1))
            else listOf(Stage("Groups", StageType.GROUPS, start, 3, listOf(0, 1, 2, 3, 4, 5, 6), groups, 2, 1), Stage("Playoffs", StageType.SINGLE_ELIM, knock, 3, listOf(1, 3, 5), daysBetween = 1))
        val editions = w.amFinals.keys.filter { it.startsWith("${key.titleId}|") && it.endsWith("|${key.place}") }.mapNotNull { it.split('|')[1].toIntOrNull() }.filter { it != key.season }.sorted().mapNotNull { season ->
            val (c, r, five) = row(season) ?: return@mapNotNull null
            val day = Amateur.finalsDay(season)
            Edition(season, "${t.short} ${key.place} Amateur Finals $season", club(w, c.first, c.second, 0, ""), r?.let { club(w, it.first, it.second, 1, "") },
                five.map { names.human(0L, it, day - 7000, 50.0, null, w.amScenes[c.first].country) })
        }
        return Source(key, w.seed, w.titles, t, "${t.short} ${key.place} Amateur Finals ${key.season}", "${t.short} ${Amateur.CONT_SHORT[key.place]} AF", w.day, true, stages, 25_000.0, 9,
            "${key.titleId}:amfinals:${key.place}", "amfinals:${key.titleId}:${key.place}", "", clubs, fives, matches, 0, bracket, f?.group?.toList().orEmpty(), editions)
    }

    /** A country's open cup: its draw and results are in the career ([OpenCups]), the line-ups on file. */
    private fun cup(w: World, key: BookKey): Source? {
        val t = Catalogue.get(key.titleId)
        val si = Amateur.scene(w, key.titleId, key.place)
        val s = w.amScenes.getOrNull(si) ?: return null
        val e = s.cups.lastOrNull { it.season == key.season } ?: return null
        val names = Names(w, key.titleId)
        fun side(x: Int, place: Int, how: String): Club {
            if (x < 0) return club(w, si, -1 - x, place, how)
            val team = w.teams[x]; val org = w.orgs[team.orgId]
            return Club(-1, x, team.name, team.short, s.country, team.style, x, team.real, org.colors.toList(), org.mark, org.fans, place, how, org.rep)
        }
        val at = HashMap<Int, Int>().also { m -> e.seeds.forEachIndexed { k, x -> m[x] = k } }
        val people = Yearbooks.cup(w, si, e)
        val size = t.lineup.size
        val fives = if (people == null) emptyList() else e.seeds.indices.map { Five(it, 0, names.five(people, it * size, size, s.country)) }
        val matches = OpenCups.matches(e).filter { !it.bye && it.a != null && it.b != null }
            .map { Match(0, it.round, it.day, at.getValue(it.a!!), at.getValue(it.b!!), if (it.played) intArrayOf(it.wonA, it.wonB) else null) }
        val name = OpenCups.name(w, s)
        val editions = s.cups.filter { it.season != key.season && it.five.isNotEmpty() }.map { x ->
            val order = OpenCups.placings(x)
            Edition(x.season, "$name ${x.season}", side(order[0], 0, ""), order.getOrNull(1)?.let { side(it, 1, "") }, names.kept(x.five, s.country, OpenCups.finalDay(x.season)))
        }
        return Source(key, w.seed, w.titles, t, "$name ${e.season}", OpenCups.short(w, s), w.day, OpenCups.over(e), listOf(OpenCups.knockout(e)), e.prize, OpenCups.PRESTIGE,
            OpenCups.defKey(s), OpenCups.entrants(s), "", e.seeds.mapIndexed { k, x -> side(x, k, OpenCups.how(s, x)) }, fives, matches, 0, e.seeds.indices.toList(), emptyList(), editions,
            Fearless.rule(w, t, "league"))
    }

    /**
     * Winners for matches whose results nobody kept, so that every club has the wins its table says ([need]): drawn by how many
     * each of the two won, then a club with a win too many passes it on along matches it won, from club to club, to one with a win
     * too few. The real season was such a set of results, so there always is one; null when the numbers do not belong together.
     */
    internal fun fit(rng: Rng, matches: List<Pair<Int, Int>>, need: IntArray): BooleanArray? {
        if (need.sum() != matches.size || need.any { it < 0 }) return null
        val first = BooleanArray(matches.size) { k -> rng.chance(1.0 / (1.0 + exp(-(need[matches[k].first] - need[matches[k].second]) * 0.3))) }
        fun winner(k: Int) = if (first[k]) matches[k].first else matches[k].second
        fun loser(k: Int) = if (first[k]) matches[k].second else matches[k].first
        val have = IntArray(need.size)
        for (k in matches.indices) have[winner(k)]++
        while (true) {
            val from = need.indices.firstOrNull { have[it] > need[it] } ?: return first
            val via = IntArray(need.size) { -1 }
            val queue = ArrayDeque(listOf(from)); val seen = hashSetOf(from)
            var to = -1
            while (to < 0) {
                val x = queue.removeFirstOrNull() ?: return null
                for (k in matches.indices) if (to < 0 && winner(k) == x && seen.add(loser(k))) {
                    val y = loser(k)
                    via[y] = k
                    if (have[y] < need[y]) to = y else queue.add(y)
                }
            }
            have[from]--; have[to]++
            var x = to
            while (x != from) { val k = via[x]; val before = winner(k); first[k] = !first[k]; x = before }
        }
    }

    /**
     * Of clubs level on series won, the one that finished higher ([place]) gets the better difference of maps: some 2–1 become 2–0 and the
     * other way round, one after the other, always the change that puts most of the table right (nothing changes where the order is right).
     */
    internal fun level(matches: List<Match>, clubs: Int, place: IntArray) {
        val won = IntArray(clubs); val maps = IntArray(clubs); val lost = IntArray(clubs)
        for (m in matches) { val x = m.score ?: continue; if (x[0] > x[1]) won[m.a]++ else won[m.b]++; maps[m.a] += x[0]; maps[m.b] += x[1]; lost[m.a] += x[1]; lost[m.b] += x[0] }
        val groups = (0 until clubs).groupBy { won[it] }.values.filter { it.size > 1 }.map { g -> g.sortedBy { place[it] } }
        // How far the clubs of a group stand from their order: the difference of maps counts first, then the maps won.
        fun off(): Int = groups.sumOf { g -> (1 until g.size).sumOf { i -> maxOf(0, (maps[g[i]] - lost[g[i]] - maps[g[i - 1]] + lost[g[i - 1]]) * 50 + maps[g[i]] - maps[g[i - 1]]) } }
        fun turn(m: Match) {
            val x = m.score!!; val a = x[0] > x[1]
            val loser = if (a) m.b else m.a; val winner = if (a) m.a else m.b
            val d = if (minOf(x[0], x[1]) == 0) 1 else -1
            if (a) x[1] += d else x[0] += d
            maps[loser] += d; lost[winner] += d
        }
        var now = off()
        var guard = 0
        while (now > 0 && guard++ < 400) {
            var best: Match? = null; var least = now
            for (m in matches) if (m.score != null) { turn(m); val o = off(); if (o < least) { least = o; best = m }; turn(m) }
            turn(best ?: return)
            now = least
        }
    }

    // ------------------------------------------------------------------ the book

    /** The season's table, results and schedule: ready in an instant. */
    fun open(src: Source): Book = Making(src, false).book

    /** The same with every match played through: box scores, statistics, awards. Takes a second or two on a phone. */
    fun play(src: Source): Book = Making(src, src.fives.isNotEmpty()).book

    private class Making(private val src: Source, private val full: Boolean) {
        private val key = src.key
        private val w = World("${src.seed}|am|${key.titleId}|${key.season}|${key.place}|${key.division}", "", src.today, key.season, src.titles,
            players = NumberedFrom(PLAYERS), teams = NumberedFrom(CLUBS), orgs = NumberedFrom(CLUBS), comps = NumberedFrom(CLUBS), fixtures = NumberedFrom(MATCHES))
        val book = Book(key, src.seed).also { it.world = w; w.book = it }
        private var then: TitleDef = Catalogue.at(src.t, emptyList(), src.maps)
        private val ctx: GenCtx
        private val begin = src.matches.firstOrNull()?.day ?: src.today
        private val ids = HashMap<Long, Int>()
        private val c: Competition

        init {
            w.metaRule = src.added.metaRule
            w.customItems.addAll(src.added.customItems); w.customRunes.addAll(src.added.customRunes); w.customSpells.addAll(src.added.customSpells); w.customNeutrals.addAll(src.added.customNeutrals)
            w.day = begin
            game(begin)
            ctx = GenCtx(w, Rng.derive(w.seed, "people"))
            val teams = src.clubs.map { team(it) }
            for ((k, x) in src.clubs.withIndex()) book.place[teams[k]] = x.place
            // (Stages of its own: a source is opened first and played through after that, and a stage collects its matches.)
            c = competition(src.name, key.season, src.stages.mapTo(ArrayList()) { Stage(it.name, it.type, it.startDay, it.bestOf, it.dows, it.groups, it.advance, it.daysBetween, variant = it.variant) }, src.stages[0].startDay)
            book.compId = c.id
            book.fitted = src.fitted
            book.nameless = src.fives.isEmpty()
            Catalogue.within(then) { for (f in src.fives) if (f.from == 0) lineup(teams[f.club], f.people) }
            strengths(teams)
            c.teamIds = teams.toMutableList()
            for ((k, x) in src.clubs.withIndex()) c.entries.add(QualEntry(teams[k], src.entrants, -1, -1, x.how, "", "in", begin))
            for (tid in teams) if (w.teams[tid].roster.isNotEmpty()) c.registrations[tid] = Registration(IntList.of(w.teams[tid].roster))
            if (key.finals || key.cup) knockout(teams) else season(teams)
            w.day = if (src.over) maxOf(src.matches.lastOrNull()?.day ?: begin, begin) + 1 else src.today
            c.packStats()
            book.played = full
            for (e in src.editions) edition(e)
        }

        private fun competition(name: String, season: Int, stages: MutableList<Stage>, start: Int): Competition {
            val c = Competition(w.comps.size, name, src.short, key.titleId, season, CompTier.CHALLENGER, region = src.region, entrants = listOf(src.entrants), stages = stages, startDay = start,
                prizePool = src.prize, prestige = src.prestige, defKey = src.defKey, rules = "amateur-preset")
            c.coachComms = if (src.comms) 1 else 0
            if (key.cup) { OpenCups.rules(c, src.clubs.size); c.fearlessMode = src.fearless; c.fearless = Fearless.locksPicks(src.fearless) }
            else { c.circuit = Circuits.AMATEUR; c.elig = "amateur"; c.fearlessMode = "none"; c.realName = key.finals; c.plannedTeams = src.clubs.size }
            w.comps.add(c)
            return c
        }

        private fun team(x: Club): Int {
            book.sides.entries.firstOrNull { it.value.scene == x.scene && it.value.club == x.index }?.let { return it.key }
            val code = GameData.countries[x.country]
            val org = Org(w.orgs.size, x.name, x.short, x.country, code?.region ?: "", rep = x.rep, fans = x.fans, balance = 0.0, real = x.real)
            if (x.colors.isNotEmpty()) org.colors = x.colors
            org.mark = x.mark
            w.orgs.add(org)
            val team = Team(w.teams.size, org.id, key.titleId, x.name, x.short, code?.region ?: "", style = x.style, active = true, country = x.country)
            team.real = x.real; team.kind = if (x.pro) "" else Circuits.COUNTRY
            w.teams.add(team); org.teams.add(team.id)
            book.sides[team.id] = Book.Side(x.scene, x.index, x.team)
            return team.id
        }

        /** The game on a day: the characters that were out by then. */
        private fun game(day: Int): TitleDef {
            val n = src.characters.count { it.first <= day }
            if (then.characters.size != n) then = Catalogue.at(src.t, src.characters.filter { it.first <= day }.map { it.second }, src.maps)
            return then
        }

        private fun person(h: Human, role: String, pro: Boolean): Int {
            val id = if (h.seed != 0L) h.seed else -1L - h.pid
            return ids.getOrPut(id) {
                // (With the draws that make the full player of them, see Amateur.materialize.)
                val g = GenCtx(w, Rng.derive(src.seed, "am-make", key.titleId, if (h.seed != 0L) h.seed else h.pid))
                val p = PlayerGen.generate(g, key.titleId, role, h.country, Dates.ageAt(h.birth, begin).coerceIn(14, 40), h.ca)
                p.first = h.first; p.last = h.last; p.handle = h.handle; p.nat = h.nat; p.birth = h.birth; p.amSeed = h.seed; p.amateur = !pro
                if (!h.heroes.isNullOrEmpty()) for (x in h.heroes.split(',')) p.profChar[x.substringBeforeLast(':')] = x.substringAfterLast(':').toDoubleOrNull() ?: continue
                book.people[p.id] = Book.Person(h.seed, h.pid, h.country, h.birth)
                p.id
            }
        }

        private fun lineup(tid: Int, five: List<Human?>) {
            val team = w.teams[tid]; val pro = book.sides.getValue(tid).scene < 0
            team.lineup = five.mapIndexed { k, h -> if (h == null) -1 else person(h, then.lineup[k], pro) }.toMutableList()
            for (id in team.lineup) if (id >= 0 && id !in team.roster) { team.roster.add(id); w.players[id].teamId = tid }
        }

        /** Ratings to start with, from the line-ups: about 44 points for each point of ability above the others. */
        private fun strengths(teams: List<Int>) {
            val s = teams.associateWith { tid -> w.teams[tid].lineup.map { if (it >= 0) w.players[it].ca else 24.0 }.let { l -> if (l.isEmpty()) 0.0 else l.average() } }
            val mean = s.values.average()
            for ((tid, x) in s) w.teams[tid].elo = (1500 + (x - mean) * 44).coerceIn(1100.0, 1900.0).roundToInt().toDouble()
        }

        // -------------------------------------------------------------- the matches

        /** A league: all fixtures at once, then round after round what was played. */
        private fun season(teams: List<Int>) {
            val st = c.stages[0]
            st.teamIds = IntList.of(teams); st.status = 1; st.standings = teams.map { Standing(it) }.toMutableList()
            c.status = if (src.matches.any { it.score != null }) 1 else 0
            val fixtures = src.matches.map { m -> Stages.addFixture(w, c, 0, m.day, teams[m.a], teams[m.b], 3, m.round) to m }
            val changes = src.fives.filter { it.from > 0 }.groupBy { it.from }
            for ((r, round) in fixtures.groupBy { it.second.round }.toSortedMap()) {
                val list = round.filter { it.second.score != null }
                if (list.isEmpty()) continue
                game(list[0].second.day)
                for (x in changes[r].orEmpty()) Catalogue.within(then) { lineup(teams[x.club], x.people) }
                results(list.map { (f, m) -> f to m.score!! })
            }
            // (Who came later than the last round that was played.)
            if (!src.over) for ((r, l) in changes) if (fixtures.none { it.second.round == r && it.second.score != null }) for (x in l) Catalogue.within(then) { lineup(teams[x.club], x.people) }
            for (tid in teams) c.registrations[tid]?.let { reg -> for (id in w.teams[tid].roster) if (id !in reg.players) { reg.players.add(id); reg.amendments++ } }
            if (src.over) end()
        }

        /** Finals and cups: the groups as they were drawn, then the bracket match by match. */
        private fun knockout(teams: List<Int>) {
            c.status = 1
            if (src.matches.isEmpty()) {
                // Only the finalists are known.
                c.stages.clear(); c.status = 2; c.placements = teams.toMutableList(); c.endDay = begin
                return
            }
            if (src.groups.isNotEmpty() && c.stages.size > 1) {
                val st = c.stages[0]
                st.teamIds = IntList.of(teams); st.status = 1
                st.standings = teams.indices.sortedBy { src.groups[it] }.map { Standing(teams[it], group = src.groups[it]) }.toMutableList()
                for ((_, day) in src.matches.filter { it.stage == 0 }.groupBy { it.round }.toSortedMap(reverseOrder())) {
                    val list = day.map { m -> Stages.addFixture(w, c, 0, m.day, teams[m.a], teams[m.b], 3, -1 - m.round, m.group) to m.score!! }
                    game(list[0].first.day)
                    results(list)
                }
                st.status = 2; st.placements = IntList.of(Stages.placements(w, st))
                c.current = 1
            }
            val si = c.stages.lastIndex; val st = c.stages[si]
            w.day = st.startDay - 1
            Stages.start(w, c, si, src.bracket.map { teams[it] })
            for ((_, round) in src.matches.filter { it.stage == si && it.round >= 0 }.groupBy { it.round }.toSortedMap()) {
                val list = round.mapNotNull { m ->
                    val a = teams[m.a]; val b = teams[m.b]; val score = m.score ?: return@mapNotNull null
                    val f = st.fixtureIds.map { w.fixtures[it] }.firstOrNull { !it.done && ((it.a == a && it.b == b) || (it.a == b && it.b == a)) } ?: return@mapNotNull null
                    f.day = m.day
                    f to if (f.a == a) score else intArrayOf(score[1], score[0])
                }
                if (list.isEmpty()) continue
                game(list[0].first.day)
                results(list)
                Stages.progressBracket(w, c, si)
            }
            if (src.over) end()
        }

        private var patch = 0

        /** Some series of one day with their scores: played through for the book's box scores, or only entered. */
        private fun results(list: List<Pair<Fixture, IntArray>>) {
            val day = list[0].first.day
            w.day = day
            while (patch < src.patches.size && src.patches[patch].day <= day) {
                val p = src.patches[patch++]
                w.patches.add(p)
                if (p.roleMetas.isNotBlank()) w.roleMetas[key.titleId] = p.roleMetas
            }
            if (!full) { for ((f, score) in list) enter(f, score); return }
            val now = then
            val outs = Advance.parallel(list.map { (f, score) -> Callable { Catalogue.within(now) { series(f, score) } } })
            Catalogue.within(now) { for ((k, o) in outs.withIndex()) { statistics(o); enter(list[k].first, list[k].second); list[k].first.mvp = o.mvp } }
        }

        /** The games of a series whose score is known: the quick model with line-ups, drafts and map vetoes as in any other match. */
        private fun series(f: Fixture, score: IntArray): SeriesOutcome {
            val won = if (score[0] > score[1]) 0 else 1
            // The loser took any maps but the last.
            val lost = (0 until score[0] + score[1] - 1).toMutableList().also { Rng.derive(w.seed, "lost", f.id).shuffle(it) }.take(score[1 - won])
            val s = LiveSeries(w, f, Array(2) { w.teams[if (it == 0) f.a else f.b].lineup.toList() }, arrayOf<PrepPlan?>(null, null), arrayOf(emptyList(), emptyList()))
            s.quick = true
            s.known = IntArray(score[0] + score[1]) { if (it in lost) 1 - won else won }
            if (s.t.engine == Engine.TACTICAL) { val v = VetoSession(s); while (!v.done) v.aiAct() }
            while (!s.done) { val setup = s.setup(); s.play(setup, s.draftSession(setup).runAll()) }
            return s.outcome()
        }

        private fun enter(f: Fixture, score: IntArray) {
            val a = w.teams[f.a]; val b = w.teams[f.b]
            f.done = true; f.scoreA = score[0]; f.scoreB = score[1]; f.winner = if (score[0] > score[1]) f.a else f.b
            Stages.apply(w, c, f)
            // Ratings move as in every other series (see game.Advance.apply).
            val ea = 1 / (1 + 10.0.pow((b.elo - a.elo) / 400))
            val won = if (f.winner == f.a) 1.0 else 0.0
            f.winnerOdds = (1000 * (if (won == 1.0) ea else 1 - ea)).roundToInt().coerceIn(1, 999)
            val d = 24 * (1 + abs(score[0] - score[1]).toDouble() / maxOf(1, score[0] + score[1]) * 0.3) * (won - ea)
            a.elo = (a.elo + d).roundToInt().toDouble(); b.elo = (b.elo - d).roundToInt().toDouble()
        }

        /** What a series adds to the competition's statistics (the part of game.Advance.apply that belongs to the competition). */
        private fun statistics(o: SeriesOutcome) {
            val t = then; val f = o.fixture; val sides = intArrayOf(f.a, f.b); val n = t.stats.size
            for (g in o.record.games) for ((li, l) in g.lines.withIndex()) {
                val tid = sides[l.team]
                for (cs in listOf(c.pstats.getOrPut(l.playerId) { CompStats(tid, v = DoubleArray(n)) }, c.stageStats.getOrPut(f.stageIdx * STAGE_KEY + l.playerId) { CompStats(tid, v = DoubleArray(n)) })) {
                    cs.gp++; if (l.team == g.winner) cs.w++
                    cs.r += l.rating; cs.teamId = tid
                    for (i in 0 until n) cs.v[i] += l.s[i]
                    if (t.isMoba) cs.v = Early.add(t, g, li, cs.v)
                }
            }
            Plays.consider(w, c, f, o.record.games, sides)
            StatBook.calibrate(w, t, o.record.games, o.quick)
            StatBook.tallyMvp(w, t, o.record.games, o.mvp)
            if (t.isMoba && t.draft.mode == "sequential") for (s in 0..1) SeriesIntel.remember(w.teams[sides[s]].shown, o.record.games, s)
            if (o.mvp >= 0) { c.pstats[o.mvp]?.let { it.m++ }; c.stageStat(f.stageIdx, o.mvp)?.let { it.m++ } }
            book.records[f.id] = o.record
        }

        /** The competition is over: the places, and with the box scores its MVP and awards. */
        private fun end() {
            val st = c.stages.last()
            st.status = 2; st.placements = IntList.of(Stages.placements(w, st))
            val order = ArrayList<Int>()
            for (x in c.stages.reversed()) for (tid in x.placements) if (tid !in order) order.add(tid)
            for (tid in c.teamIds) if (tid !in order) order.add(tid)
            c.placements = order; c.status = 2; c.current = c.stages.lastIndex
            c.endDay = src.matches.maxOfOrNull { it.day } ?: begin
            order.firstOrNull()?.let { w.teams[it].trophies.add(Trophy(c.season, c.id, c.name)) }
            if (!full) return
            Catalogue.within(then) {
                c.mvp = Progress.mvpOf(w, c)
                SplitAwards.giveEvent(w, c)
            }
        }

        /** Another season: its page is a book of its own, here it is a line of the history and a year to choose. */
        private fun edition(e: Edition) {
            val x = competition(e.name, e.season, ArrayList(), if (key.cup) OpenCups.drawDay(e.season) else if (key.finals) Dates.day(e.season, 7, 2) else Amateur.leagueDays(e.season).first)
            val first = team(e.champion); val second = e.second?.let { team(it) }
            x.teamIds = listOfNotNull(first, second).toMutableList(); x.placements = x.teamIds.toMutableList(); x.status = 2
            x.endDay = if (key.cup) OpenCups.finalDay(e.season) else if (key.finals) Amateur.finalsDay(e.season) else Amateur.leagueDays(e.season).second
            Catalogue.within(then) { for ((k, h) in e.five.withIndex()) if (h != null) x.pstats[person(h, then.lineup.getOrElse(k) { then.lineup[0] }, e.champion.pro)] = CompStats(first, gp = 1, w = 1) }
            book.editions[x.id] = BookKey(key.titleId, key.place, e.season, key.division)
        }
    }

    // ------------------------------------------------------------------ the last ones opened

    private class Kept(val world: Int, val stamp: Int, val book: Book)
    private val kept = object : LinkedHashMap<String, Kept>(4, 0.75f, true) { override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Kept>?) = size > 2 }

    /** What a book of this season would be made of now, as one number: another one, another book. */
    fun stamp(w: World, key: BookKey): Int {
        if (key.cup) {
            val s = w.amScenes.getOrNull(Amateur.scene(w, key.titleId, key.place)) ?: return 0
            val e = s.cups.lastOrNull { it.season == key.season } ?: return 0
            return ((e.scores.contentHashCode() * 31 + e.seeds.contentHashCode()) * 31 + s.cups.size) * 31 + (if (e.five.isEmpty()) w.day else 0)
        }
        if (key.season != w.season || key.finals) return key.season * 31 + w.season
        val s = w.amScenes.getOrNull(Amateur.scene(w, key.titleId, key.place)) ?: return 0
        return ((s.round * 31 + s.changes.size) * 31 + s.results.size) * 31 + (if (s.round == 0 || w.day <= Amateur.leagueDays(w.season).second) w.day else 0)
    }

    /** A book that was opened lately and is still right, played through if there is one. */
    fun kept(w: World, key: BookKey): Book? = synchronized(kept) { kept[key.toString()]?.takeIf { it.world == System.identityHashCode(w) && it.stamp == stamp(w, key) }?.book }
    /** [stamp]: from before its source was read. */
    fun keep(w: World, key: BookKey, book: Book, stamp: Int) = synchronized(kept) { kept[key.toString()] = Kept(System.identityHashCode(w), stamp, book) }
    fun trim() = synchronized(kept) { kept.clear() }
}
