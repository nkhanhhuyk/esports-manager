package dev.uem.em.mgmt

import dev.uem.em.core.Dates
import dev.uem.em.game.BoxStore
import dev.uem.em.model.CompTier
import dev.uem.em.model.Competition
import dev.uem.em.model.Fixture
import dev.uem.em.model.SquadArchive
import dev.uem.em.model.Staff
import dev.uem.em.model.Team
import dev.uem.em.model.World
import dev.uem.em.sim.Early
import dev.uem.em.sim.Scale
import dev.uem.em.titles.Catalogue
import dev.uem.em.titles.TitleDef
import java.util.TreeSet
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * A coach's record in the save, read from the results themselves (every series is kept): what their clubs won while they
 * were on the coaching staff, by season, club, kind of event, series length and opponent, the players they worked with,
 * and how their teams play against the other teams of the same events. Nothing of it is stored: the coach's page reads it
 * on a worker. Series before the save are not in the data, so a real coach's counts start with the save.
 *
 * @property head only the jobs as head coach count (the spells' own records always count every coaching job).
 */
class CoachBook private constructor(val head: Boolean) {
    /** Series and games won and lost. */
    class Tally {
        var w = 0; var l = 0; var gw = 0; var gl = 0
        val series get() = w + l
        val games get() = gw + gl
        /** Series and games won, in percent. */
        val rate get() = if (series == 0) 0.0 else 100.0 * w / series
        val gameRate get() = if (games == 0) 0.0 else 100.0 * gw / games
        fun add(won: Boolean, mine: Int, theirs: Int) { if (won) w++ else l++; gw += mine; gl += theirs }
        fun add(o: Tally) { w += o.w; l += o.l; gw += o.gw; gl += o.gl }
    }

    /** One series: the coach's team, the other one, and whether theirs won. */
    class Play(val f: Fixture, val team: Int, val foe: Int, val won: Boolean) {
        val day = f.day
        private val a = f.a == team
        val mine = if (a) f.scoreA else f.scoreB
        val theirs = if (a) f.scoreB else f.scoreA
    }

    /**
     * An event one of their teams played. [stayed]: they were on the staff at the team's last series of it, so its place
     * is theirs; [place] counts from 0, -1 while the event runs (or without a place).
     */
    class Event(val comp: Int, val team: Int, val season: Int, val national: Boolean = false) {
        val all = Tally()
        /** Every series the team played there, also without this coach. */
        var total = 0
        var last = -1
        var stayed = false
        var place = -1
        var of = 0
        /** Counts as a title (not a second-tier or academy league, nor a play-in). */
        var counts = false
        val title get() = stayed && counts && place == 0
        val final get() = stayed && counts && place in 0..1
    }

    /** A season with one club. */
    class Line(val season: Int, val team: Int) {
        val all = Tally()
        val roles = LinkedHashSet<String>()
        var titles = 0
        /** The best place of the season (titles first, then by place and the event's prestige). */
        var best: Event? = null
        /** Place in the league table at the season's end (0: not there then, or no table). */
        var league = 0
    }

    class Club(val team: Int) {
        val all = Tally()
        val seasons = TreeSet<Int>()
        var titles = 0
        var finals = 0
        var last = 0
    }

    /** A run of series won or lost in a row. */
    class Run(val n: Int, val from: Int, val to: Int)

    /** A player who played for them: games, wins, the ratings added up, series MVPs. */
    class Mate(val id: Int) {
        var gp = 0; var w = 0; var r = 0.0; var m = 0
        /** Games by the position they had then (they may have moved, or play another game now). */
        internal val at = HashMap<String, Int>(2)
        /** The position they played most for this coach. */
        val role: String? get() = at.entries.maxByOrNull { it.value }?.key
    }

    /** Something their teams do, beside the other teams of the same events. [weight]: how far off the others (1 = clearly). */
    class Trait(val key: String, val label: String, val own: String, val field: String, val diff: String, val weight: Double, val good: Boolean?, val says: String)

    /** A lineup position's share of its team's damage: theirs and the others', in percent. */
    class Share(val role: String, val own: Double, val field: Double)

    /** How much their players' ability moved a season, against players of the same age in the game. */
    class Growth(val n: Int, val own: Double, val field: Double)

    val total = Tally()
    /** Newest season first. */
    var lines: List<Line> = emptyList(); private set
    /** Latest club first. */
    var clubs: List<Club> = emptyList(); private set
    /** Newest first. */
    var events: List<Event> = emptyList(); private set
    var national: List<Event> = emptyList(); private set
    var kinds: List<Pair<String, Tally>> = emptyList(); private set
    var lengths: List<Pair<String, Tally>> = emptyList(); private set
    /** Best-of-three and longer series that went to the last game. */
    val deciders = Tally()
    /** Opponents met most, and the head coaches met most (staff id). */
    var foes: List<Pair<Int, Tally>> = emptyList(); private set
    var rivals: List<Pair<Int, Tally>> = emptyList(); private set
    /** What the strength of the two teams said before each series: series they should have won, of [rated] (won: [ratedWon]). */
    var expected = 0.0; private set
    var rated = 0; private set
    var ratedWon = 0; private set
    /** Series won with a chance of 35 % or less, and lost with 65 % or more. */
    var upsets = 0; private set
    var slips = 0; private set
    var sweeps = 0; private set
    var bestRun: Run? = null; private set
    var worstRun: Run? = null; private set
    var players: List<Mate> = emptyList(); private set
    var traits: List<Trait> = emptyList(); private set
    var shares: List<Share> = emptyList(); private set
    var growth: Growth? = null; private set
    /** Team games behind [traits]. */
    var measured = 0; private set
    val titles get() = events.count { it.title }
    val finals get() = events.count { it.final }
    /** Series of each of the coach's spells, in the order of [Staff.spells] (null: not a coaching job). */
    var spells: List<Tally?> = emptyList(); private set
    private var plays: List<Play> = emptyList()

    fun seasons(): List<Int> = lines.map { it.season }.distinct()

    // ------------------------------------------------------------------ one season from its box scores

    class Hero(val id: String) { var gp = 0; var w = 0; val roles = HashMap<String, Int>() }

    /** What a season's box scores say about their teams' drafts, maps, sides and game lengths. */
    class Detail(val season: Int) {
        /** Series read and played (box scores can be left out by the player's settings). */
        var read = 0; var of = 0
        var games = 0
        val heroes = ArrayList<Hero>()
        val bans = ArrayList<Pair<String, Int>>()
        val maps = ArrayList<Pair<String, Tally>>()
        /** Game lengths in seconds: the averages of wins and defeats, and the quickest win. */
        var winLen = 0; var lossLen = 0; var quickest = 0
        /** Games on the first side (blue, Radiant, attack first) and on the second. */
        val first = Tally(); val second = Tally()
        /** Different players used. */
        var used = 0
    }

    /** Reads the box scores of a season's series (page by page, like SeasonForm): on a worker, when the page asks for it. */
    fun detail(w: World, season: Int): Detail {
        val out = Detail(season)
        val list = plays.filter { w.comps[it.f.compId].season == season }.sortedBy { it.f.page }
        out.of = list.size
        val heroes = HashMap<String, Hero>(); val bans = HashMap<String, Int>(); val maps = LinkedHashMap<String, Tally>(); val used = HashSet<Int>()
        var winSum = 0L; var winN = 0; var lossSum = 0L; var lossN = 0
        val series = list.associateBy { it.f.id }
        BoxStore.visit(w, series.keys) { rec ->
            val p = series.getValue(rec.fixtureId)
            out.read++
            val me = if (p.f.a == p.team) 0 else 1
            for (g in rec.games) {
                val won = g.winner == me
                out.games++
                if (g.duration > 0) {
                    if (won) { winSum += g.duration; winN++; if (out.quickest == 0 || g.duration < out.quickest) out.quickest = g.duration } else { lossSum += g.duration; lossN++ }
                }
                (if (g.blue == me) out.first else out.second).add(won, if (won) 1 else 0, if (won) 0 else 1)
                if (g.mapId.isNotEmpty()) maps.getOrPut(g.mapId) { Tally() }.add(won, if (won) 1 else 0, if (won) 0 else 1)
                for (l in g.lines) if (l.team == me) {
                    used.add(l.playerId)
                    if (l.charId.isEmpty()) continue
                    val h = heroes.getOrPut(l.charId) { Hero(l.charId) }
                    h.gp++; if (won) h.w++; h.roles.merge(l.roleId, 1, Int::plus)
                }
                for (step in g.draftOrder) if (step.startsWith("b|$me|")) step.split('|').getOrNull(2)?.let { bans.merge(it, 1, Int::plus) }
            }
        }
        if (winN > 0) out.winLen = (winSum / winN).toInt()
        if (lossN > 0) out.lossLen = (lossSum / lossN).toInt()
        out.used = used.size
        out.heroes.addAll(heroes.values.sortedWith(compareByDescending<Hero> { it.gp }.thenByDescending { it.w }.thenBy { it.id }))
        bans.entries.sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key }).mapTo(out.bans) { it.key to it.value }
        maps.entries.sortedWith(compareByDescending<Map.Entry<String, Tally>> { it.value.series }.thenBy { it.key }).mapTo(out.maps) { it.key to it.value }
        return out
    }

    companion object {
        /** What a series is called on the page's table of kinds. */
        fun kind(c: Competition, f: Fixture): String = when {
            c.promoLeague >= 0 -> "Promotion series"
            c.circuit == OpenCups.CIRCUIT -> "National open cups"
            c.circuit.isNotEmpty() -> "Amateur and university"
            c.tier == CompTier.WORLDS -> "World championships"
            c.tier == CompTier.INTERNATIONAL -> "International events"
            c.tier == CompTier.CHALLENGER -> "Second tier and academies"
            c.tier == CompTier.CUSTOM -> "Cups and other events"
            f.nodeId.isNotEmpty() -> "League playoffs"
            else -> "League season"
        }
        private val KINDS = listOf("World championships", "International events", "League playoffs", "League season", "Promotion series", "Second tier and academies", "Amateur and university", "Cups and other events")

        /** True when this person has coached in the save, or was named to a national team's staff. */
        fun coached(s: Staff) = s.spells.any { it.role in Staffing.COACHING }

        private fun key(comp: Int, team: Int) = comp.toLong() shl 32 or team.toLong()

        fun read(w: World, s: Staff, headOnly: Boolean = false): CoachBook {
            val book = CoachBook(headOnly)
            val jobs = s.spells.withIndex().filter { it.value.role in Staffing.COACHING }
            val mine = jobs.mapTo(HashSet()) { it.value.teamId }
            val games = mine.mapNotNullTo(HashSet()) { w.teams.getOrNull(it)?.titleId }.also { it.add(s.titleId) }
            fun jobAt(team: Int, day: Int) = jobs.lastOrNull { it.value.teamId == team && it.value.from <= day && (it.value.to < 0 || it.value.to >= day) }
            // Who was head coach of a club on a day, for the record against other coaches.
            val heads = HashMap<Int, ArrayList<Triple<Int, Int, Int>>>()
            for (o in w.staff) if (o.id != s.id) for (sp in o.spells) if (sp.role == "head-coach")
                heads.getOrPut(sp.teamId) { ArrayList() }.add(Triple(sp.from, if (sp.to < 0) Int.MAX_VALUE else sp.to, o.id))
            // National teams name their coaches with each squad.
            val nat = HashMap<Int, Int>()
            for (sq in SquadArchive.coachedBy(w, s.id, s.titleId)) nat[sq.compId] = sq.teamId

            val events = HashMap<Long, Event>()
            val plays = ArrayList<Play>()
            val bySpell = arrayOfNulls<Tally>(s.spells.size)
            for (j in jobs) bySpell[j.index] = Tally()
            for (f in w.fixtures) {
                if (f.titleId !in games || !f.done) continue
                val a = f.a; val b = f.b
                val side = nat[f.compId]
                if (side != null && (a == side || b == side)) {
                    val ev = events.getOrPut(key(f.compId, side)) { Event(f.compId, side, w.comps[f.compId].season, national = true) }
                    val p = Play(f, side, if (a == side) b else a, f.winner == side)
                    ev.total++; ev.stayed = true; ev.last = maxOf(ev.last, f.day)
                    ev.all.add(p.won, p.mine, p.theirs)
                    continue
                }
                for (team in intArrayOf(a, b)) {
                    if (team !in mine) continue
                    val day = f.day
                    val ev = events.getOrPut(key(f.compId, team)) { Event(f.compId, team, w.comps[f.compId].season) }
                    ev.total++
                    val job = jobAt(team, day)
                    val here = job != null && (!headOnly || job.value.role == "head-coach")
                    if (day >= ev.last) { ev.last = day; ev.stayed = here }
                    if (job == null) continue
                    val p = Play(f, team, if (team == a) b else a, f.winner == team)
                    bySpell[job.index]!!.add(p.won, p.mine, p.theirs)
                    if (!here) continue
                    ev.all.add(p.won, p.mine, p.theirs)
                    plays.add(p)
                }
            }
            plays.sortWith(compareBy({ it.day }, { it.f.id }))
            book.plays = plays
            book.spells = bySpell.toList()

            // Events with their places.
            val own = events.values.filter { it.all.series > 0 }
            for (ev in own) {
                val c = w.comps[ev.comp]
                ev.counts = Milestones.counts(c)
                ev.of = c.teamIds.size
                if (c.done) ev.place = c.placements.indexOf(ev.team)
            }
            val newest = compareByDescending<Event> { it.last }.thenByDescending { it.comp }
            book.events = own.filter { !it.national }.sortedWith(newest)
            book.national = own.filter { it.national }.sortedWith(newest)

            // Seasons and clubs.
            val lines = LinkedHashMap<Long, Line>()
            val clubs = LinkedHashMap<Int, Club>()
            for (p in plays) {
                val season = w.comps[p.f.compId].season
                lines.getOrPut(key(season, p.team)) { Line(season, p.team) }.let { ln ->
                    ln.all.add(p.won, p.mine, p.theirs)
                    jobAt(p.team, p.day)?.let { ln.roles.add(it.value.role) }
                }
                clubs.getOrPut(p.team) { Club(p.team) }.let { c -> c.all.add(p.won, p.mine, p.theirs); c.seasons.add(season); c.last = maxOf(c.last, p.day) }
                book.total.add(p.won, p.mine, p.theirs)
            }
            val better = compareBy<Event>({ if (it.title) 0 else 1 }, { it.place }, { -w.comps[it.comp].prestige })
            for (ev in book.events) {
                val ln = lines[key(ev.season, ev.team)] ?: continue
                if (ev.title) { ln.titles++; clubs[ev.team]?.let { it.titles++ } }
                if (ev.final) clubs[ev.team]?.let { it.finals++ }
                if (ev.stayed && ev.place >= 0) { val b = ln.best; if (b == null || better.compare(ev, b) < 0) ln.best = ev }
            }
            for (ln in lines.values) {
                val end = dev.uem.em.comp.Season.endDay(ln.season)
                if (jobAt(ln.team, end) != null || jobAt(ln.team, end - 30) != null)
                    ln.league = w.teams[ln.team].history.lastOrNull { it.season == ln.season && it.compId < 0 && it.leagueId >= 0 }?.position ?: 0
            }
            book.lines = lines.values.sortedWith(compareByDescending<Line> { it.season }.thenByDescending { ln -> clubs[ln.team]?.last ?: 0 })
            book.clubs = clubs.values.sortedByDescending { it.last }

            // Kinds of event, series lengths, opponents, coaches, runs.
            val kinds = HashMap<String, Tally>(); val lengths = java.util.TreeMap<Int, Tally>()
            val foes = HashMap<Int, Tally>(); val rivals = HashMap<Int, Tally>()
            var run = 0; var from = 0
            for ((i, p) in plays.withIndex()) {
                val f = p.f
                kinds.getOrPut(kind(w.comps[f.compId], f)) { Tally() }.add(p.won, p.mine, p.theirs)
                lengths.getOrPut(f.bestOf) { Tally() }.add(p.won, p.mine, p.theirs)
                foes.getOrPut(p.foe) { Tally() }.add(p.won, p.mine, p.theirs)
                heads[p.foe]?.lastOrNull { it.first <= p.day && it.second >= p.day }?.let { rivals.getOrPut(it.third) { Tally() }.add(p.won, p.mine, p.theirs) }
                if (f.bestOf >= 3 && p.mine + p.theirs == f.bestOf) book.deciders.add(p.won, p.mine, p.theirs)
                if (f.bestOf >= 3 && p.won && p.theirs == 0) book.sweeps++
                val odds = f.winnerOdds
                if (odds in 1..999) {
                    book.rated++
                    if (p.won) book.ratedWon++
                    book.expected += if (p.won) odds / 1000.0 else 1 - odds / 1000.0
                    if (odds <= 350) { if (p.won) book.upsets++ else book.slips++ }
                }
                if (i == 0 || (run > 0) != p.won) { run = 0; from = p.day }
                run += if (p.won) 1 else -1
                if (run > (book.bestRun?.n ?: 0)) book.bestRun = Run(run, from, p.day)
                if (-run > (book.worstRun?.n ?: 0)) book.worstRun = Run(-run, from, p.day)
            }
            book.kinds = KINDS.mapNotNull { k -> kinds[k]?.let { k to it } }
            book.lengths = lengths.map { "Best of ${it.key}" to it.value }
            val most = compareByDescending<Map.Entry<Int, Tally>> { it.value.series }.thenByDescending { it.value.w }.thenBy { it.key }
            book.foes = foes.entries.sortedWith(most).map { it.key to it.value }
            book.rivals = rivals.entries.sortedWith(most).map { it.key to it.value }

            style(w, s, book)
            develop(w, s, book, ::jobAt)
            return book
        }

        // ------------------------------------------------------------------ how their teams play

        /**
         * A number of a team's play: [of] reads it from summed statistics and the team games they come from (null: not
         * recorded). [spread] is about how far apart two teams of an event usually are; [rate] numbers are percentages,
         * compared in points, the others in percent of the field's.
         */
        private class Metric(val key: String, val label: String, val spread: Double, val good: Boolean?, val more: String, val less: String, val rate: Boolean = false, val digits: Int = 1, val of: (DoubleArray, Double) -> Double?)

        private fun metrics(t: TitleDef): List<Metric> {
            fun at(k: String): Int = t.statIndex[k] ?: -1
            fun per(k: String): (DoubleArray, Double) -> Double? = { s, n -> at(k).takeIf { it >= 0 && n > 0 }?.let { s[it] / n } }
            fun early(up: Int, down: Int): (DoubleArray, Double) -> Double? = { s, _ -> Early.at(s, t, down).takeIf { it > 0 }?.let { 100 * Early.at(s, t, up) / it } }
            val out = ArrayList<Metric>()
            if (t.isMoba) {
                val mark = Early.marks(t.id)[0]
                val five = t.teamSize.toDouble()
                out.add(Metric("fights", "Kills and deaths a game", 8.0, null, "Their games are full of fights", "They keep games quiet and pick their fights") { s, n -> if (n > 0) (s[at("k")] + s[at("d")]) / n else null })
                out.add(Metric("kills", "Kills a game", 9.0, true, "", "", of = per("k")))
                out.add(Metric("deaths", "Deaths a game", 9.0, false, "They give a lot of kills away", "They are hard to catch: few deaths", of = per("d")))
                // The lead in percent of a team's gold at the mark is what the others are compared with; the page shows the gold.
                out.add(Metric("lead", "Gold lead at $mark minutes", 3.0, true, "Fast starters: ahead in gold at $mark minutes", "Slow starters: behind in gold at $mark minutes", digits = 0) { s, _ ->
                    Early.at(s, t, Early.G_A).takeIf { it > 0 }?.let { five * Early.at(s, t, Early.GD_A) / it } })
                out.add(Metric("fb", "First blood", 6.0, true, "They go for first blood", "They rarely draw first blood", rate = true, digits = 0, of = early(Early.T_FB, Early.G_E)))
                out.add(Metric("ft", "First tower", 8.0, true, "First to take a tower", "Late to the first tower", rate = true, digits = 0, of = early(Early.T_FT, Early.G_E)))
                out.add(Metric("objectives", "Share of the objectives", 5.0, true, "They play for objectives", "They leave objectives to the others", rate = true, digits = 0, of = early(Early.T_OBJ, Early.ALL_OBJ)))
                out.add(Metric("gold", if (t.id == "dota2") "Net worth a game" else "Gold a game", 4.0, true, "", "", digits = 0, of = per("gold")))
                out.add(Metric("damage", "Damage a game", 7.0, true, "They deal a lot of damage", "They win or lose without much damage", digits = 0, of = per("dmg")))
                out.add(Metric("vision", if (t.id == "dota2") "Wards a game" else "Vision a game", 5.0, true, "They invest in vision", "They play with little vision", of = per("vision")))
            } else {
                out.add(Metric("kills", "Kills a map", 5.0, true, "", "", of = per("k")))
                out.add(Metric("deaths", "Deaths a map", 5.0, false, "They lose many players", "They stay alive: few deaths", of = per("d")))
                out.add(Metric("opening", "Opening duels won", 3.5, true, "They win the opening duels", "They often lose the opening duel", rate = true, digits = 0) { s, _ ->
                    (s[at("fk")] + s[at("fd")]).takeIf { it > 0 }?.let { 100 * s[at("fk")] / it } })
                out.add(Metric("clutch", "Clutches a map", 14.0, true, "They win their clutches", "They rarely win a clutch", digits = 2, of = per("clutch")))
                out.add(Metric("damage", "Damage a map", 5.0, true, "", "", digits = 0, of = per("dmg")))
                out.add(Metric("util", "Utility a map", 7.0, null, "They play through their utility", "They rely on aim more than utility", of = per("util")))
                out.add(Metric("hs", "Kills by headshot", 3.0, null, "Precise: many headshots", "Few headshots", rate = true, digits = 0) { s, _ -> s[at("k")].takeIf { it > 0 }?.let { 100 * s[at("hs")] / it } })
                out.add(Metric("multi", "Multi-kill rounds a map", 9.0, true, "Their stars take rounds over with multi-kills", "", digits = 2, of = per("mk")))
            }
            return out
        }

        /**
         * Their teams beside the others of the same events. Only events where they were on the staff for at least half of
         * the team's series count, and the others of an event weigh as much as the team's own games there.
         */
        private fun style(w: World, s: Staff, book: CoachBook) {
            val t = Catalogue.get(s.titleId)
            if (t.stats.isEmpty()) return
            val width = t.stats.size + Early.N
            val own = DoubleArray(width); val field = DoubleArray(width)
            var n = 0.0
            val mates = HashMap<Int, Mate>()
            val roles = t.lineupRoles.map { it.id }.distinct().filter { it != "flex" }
            val di = t.statIndex["dmg"] ?: -1
            val ownRole = DoubleArray(roles.size); val fieldRole = DoubleArray(roles.size)
            var ageOwn = 0.0; var ageN = 0.0; var ageField = 0.0; var ageF = 0.0
            var usedOwn = 0.0; var usedField = 0.0; var usedN = 0
            val sum = DoubleArray(width); val role = DoubleArray(roles.size)
            for (ev in book.events) {
                val c = w.comps[ev.comp]
                if (c.titleId != t.id || ev.all.series * 2 < ev.total) continue
                java.util.Arrays.fill(sum, 0.0); java.util.Arrays.fill(role, 0.0)
                var gpOwn = 0; var gpField = 0; var age = 0.0; var rows = 0
                val counts = HashMap<Int, Int>()
                for ((pid, cs) in c.pstats) {
                    if (cs.gp <= 0) continue
                    val p = w.players.getOrNull(pid) ?: continue
                    val k = Math.min(cs.v.size, width)
                    val then = CareerPositions.on(w, p, t.id, c.startDay)
                    val at = roles.indexOf(then)
                    val years = Dates.ageFloat(p.birth, c.startDay) * cs.gp
                    counts.merge(cs.teamId, 1, Int::plus)
                    if (cs.teamId == ev.team) {
                        gpOwn += cs.gp; rows++
                        for (i in 0 until k) own[i] += cs.v[i]
                        if (at >= 0 && di in 0 until k) ownRole[at] += cs.v[di]
                        ageOwn += years; ageN += cs.gp
                        mates.getOrPut(pid) { Mate(pid) }.let { it.gp += cs.gp; it.w += cs.w; it.r += cs.r; it.m += cs.m; if (then != null) it.at.merge(then, cs.gp, Int::plus) }
                    } else {
                        gpField += cs.gp
                        for (i in 0 until k) sum[i] += cs.v[i]
                        if (at >= 0 && di in 0 until k) role[at] += cs.v[di]
                        age += years
                    }
                }
                if (gpOwn == 0) continue
                n += gpOwn.toDouble() / t.teamSize
                if (gpField == 0) continue
                val f = gpOwn.toDouble() / gpField
                for (i in 0 until width) field[i] += sum[i] * f
                for (i in roles.indices) fieldRole[i] += role[i] * f
                ageField += age * f; ageF += gpOwn
                counts.remove(ev.team)
                if (counts.isNotEmpty()) { usedOwn += rows; usedField += counts.values.average(); usedN++ }
            }
            book.players = mates.values.sortedWith(compareByDescending<Mate> { it.gp }.thenBy { it.id })
            book.measured = n.roundToInt()
            if (n < 5 || field.all { it == 0.0 }) return
            val out = ArrayList<Trait>()
            fun num(v: Double, digits: Int) = if (digits == 0) "%,.0f".format(v) else "%.${digits}f".format(v)
            // One minus sign for the whole table, and no sign before a difference that rounds to nothing.
            fun signed(v: Double, digits: Int) = num(abs(v), digits).let { s -> if (s.none { it in '1'..'9' }) s else (if (v < 0) "−" else "+") + s }
            for (m in metrics(t)) {
                val a = m.of(own, n) ?: continue
                val b = m.of(field, n) ?: continue
                if (m.key == "lead") {
                    // In percent of what a team has at the mark, so that games with more gold compare.
                    val base = Early.at(field, t, Early.G_A).takeIf { it > 0 }?.let { t.teamSize * Early.at(field, t, Early.GOLD_A) / it } ?: continue
                    if (base <= 0) continue
                    val d = 100 * (a - b) / base
                    out.add(Trait(m.key, m.label, signed(a, 0), signed(b, 0), signed(a - b, 0), d / m.spread, m.good, if (d > 0) m.more else m.less))
                    continue
                }
                if (!m.rate && b <= 0) continue
                val d = if (m.rate) a - b else 100 * (a / b - 1)
                val unit = if (m.rate) "%" else ""
                out.add(Trait(m.key, m.label, num(a, m.digits) + unit, num(b, m.digits) + unit, signed(d, 0) + (if (m.rate) " pts" else "%"), d / m.spread, m.good, if (d > 0) m.more else m.less))
            }
            if (ageN > 0 && ageF > 0) {
                val a = ageOwn / ageN; val b = ageField / ageF
                out.add(Trait("age", "Average age of the players", "%.1f".format(a), "%.1f".format(b), signed(a - b, 1), (a - b) / 1.2, null, if (a > b) "They like experienced players" else "They trust young players"))
            }
            if (usedN > 0) {
                val a = usedOwn / usedN; val b = usedField / usedN
                out.add(Trait("used", "Players used an event", "%.1f".format(a), "%.1f".format(b), signed(a - b, 1), (a - b) / 0.8, null, if (a > b) "They change the line-up often" else "They stay with the same line-up"))
            }
            book.traits = out
            val so = ownRole.sum(); val sf = fieldRole.sum()
            if (so > 0 && sf > 0) book.shares = roles.indices.map { Share(roles[it], 100 * ownRole[it] / so, 100 * fieldRole[it] / sf) }
        }

        /**
         * How their players' ability changed in the seasons they finished at a club, against the average change of players
         * of the same age in the game in the same seasons (ratings as shown).
         */
        private fun develop(w: World, s: Staff, book: CoachBook, jobAt: (Int, Int) -> Any?) {
            class Sum { var d = 0.0; var n = 0 }
            val wanted = HashMap<Int, HashSet<Int>>() // season → players
            for (ln in book.lines) {
                if (ln.season >= w.season || jobAt(ln.team, dev.uem.em.comp.Season.endDay(ln.season)) == null || jobAt(ln.team, dev.uem.em.comp.Season.endDay(ln.season) - 150) == null) continue
                val roster = w.teams[ln.team].history.lastOrNull { it.season == ln.season && it.compId < 0 }?.roster ?: continue
                wanted.getOrPut(ln.season) { HashSet() }.addAll(roster.toList())
            }
            if (wanted.isEmpty()) return
            val byAge = HashMap<Int, Sum>() // season * 100 + age
            val mine = ArrayList<Triple<Int, Int, Double>>()
            for (p in w.players) {
                if (p.titleId != s.titleId || p.yearly.size < 2 * Yearly.STRIDE) continue
                val b = p.yearly
                var i = Yearly.STRIDE
                while (i + Yearly.STRIDE <= b.size) {
                    val season = 2000 + b[i]
                    val seen = wanted[season]
                    if (seen != null && b[i - Yearly.STRIDE] + 1 == b[i].toInt()) {
                        val d = Scale.show(b[i + 1].toDouble()) - Scale.show(b[i + 1 - Yearly.STRIDE].toDouble())
                        val k = season * 100 + Dates.ageAt(p.birth, Dates.day(season, 7, 1)).coerceIn(14, 40)
                        byAge.getOrPut(k) { Sum() }.let { it.d += d; it.n++ }
                        if (p.id in seen) mine.add(Triple(p.id, k, d))
                    }
                    i += Yearly.STRIDE
                }
            }
            if (mine.size < 3) return
            book.growth = Growth(mine.size, mine.sumOf { it.third } / mine.size, mine.sumOf { byAge.getValue(it.second).let { x -> x.d / x.n } } / mine.size)
        }
    }
}

/**
 * A staff member's ratings at the end of every season (like [Yearly] for players): ability, reputation, role, the
 * attributes and, for a head coach, how their team was set up. Recorded from 23 Dec 2026 on; the earlier seasons of a
 * running career are worked out ([before]).
 */
object StaffYearly {
    /** Season (from 2000), ability, reputation, role, the attributes, the team's style (from 1; 0: none) and its aggression. */
    private val STRIDE = 6 + Staffing.ATTRS.size

    /** [estimated]: not recorded at the time but worked out ([before]). */
    class Row(val season: Int, val ability: Int, val rep: Int, val role: String, val attrs: IntArray, val style: String, val aggression: Int, val estimated: Boolean = false)

    private fun styles(s: Staff) = Catalogue.BY_ID[s.titleId]?.styles.orEmpty()

    fun snapshot(w: World, s: Staff) {
        if (s.retired || (s.teamId < 0 && s.spells.isEmpty())) return
        val n = Staffing.ATTRS.size
        val rec = ByteArray(STRIDE)
        rec[0] = (w.season - 2000).coerceIn(0, 255).toByte()
        rec[1] = s.quality.roundToInt().coerceIn(0, 100).toByte()
        rec[2] = s.rep.roundToInt().coerceIn(0, 100).toByte()
        rec[3] = Staffing.ROLES.indexOfFirst { it.id == s.role }.coerceAtLeast(0).toByte()
        for (i in 0 until n) rec[4 + i] = Staffing.attr(s, i).roundToInt().coerceIn(0, 100).toByte()
        val team: Team? = w.teams.getOrNull(s.teamId)?.takeIf { s.role == "head-coach" }
        rec[4 + n] = (if (team == null) 0 else styles(s).indexOf(team.style) + 1).toByte()
        rec[5 + n] = (team?.aggression?.roundToInt()?.coerceIn(0, 100) ?: 0).toByte()
        // One row a season (a season simulated twice in a test keeps the last).
        val rows = s.yearly.size / STRIDE
        if (rows > 0 && s.yearly[(rows - 1) * STRIDE] == rec[0]) { val copy = s.yearly.copyOf(); System.arraycopy(rec, 0, copy, (rows - 1) * STRIDE, STRIDE); s.yearly = copy; return }
        s.yearly = s.yearly + rec
    }

    /** Oldest first. */
    fun rows(s: Staff): List<Row> {
        val b = s.yearly; val n = Staffing.ATTRS.size
        fun v(i: Int) = b[i].toInt() and 0xFF
        return (0 until b.size / STRIDE).map { r ->
            val o = r * STRIDE
            Row(2000 + v(o), v(o + 1), v(o + 2), Staffing.ROLES.getOrNull(v(o + 3))?.id ?: s.role, IntArray(n) { v(o + 4 + it) },
                styles(s).getOrNull(v(o + 4 + n) - 1).orEmpty(), v(o + 5 + n))
        }
    }

    /**
     * The seasons in this world before the first recorded one, oldest first, worked out back from it (or from now): a
     * season's growth at that age ([Staffing.growth]), and the titles, coach awards and sackings that moved the
     * reputation. Close, but estimates: a season's growth has a little luck in it.
     */
    fun before(w: World, s: Staff): List<Row> {
        val n = Staffing.ATTRS.size
        if (s.attrs.size != n) return emptyList()
        fun season(day: Int) = Dates.year(day).let { y -> if (day >= Dates.day(y, 11, 21)) y + 1 else y }
        val first = maxOf(season(s.spells.firstOrNull()?.from ?: return emptyList()), w.firstSeason)
        val known = rows(s).firstOrNull()
        var at = known?.season ?: if (s.retired && s.retiredSeason > 0) s.retiredSeason else w.season
        val attrs = DoubleArray(n) { (known?.attrs?.get(it) ?: s.attrs[it]).toDouble() }
        var rep = known?.rep?.toDouble() ?: s.rep
        val out = ArrayList<Row>()
        while (at > first) {
            // Back through the season itself...
            for (a in w.awards) if (a.staffId == s.id && a.season == at && a.name.endsWith(SplitAwards.COACH)) rep -= 2.0 * Levels.weight(Levels.of(w, a))
            for (sp in s.spells) if (sp.to >= 0 && sp.why == Staffing.SACKED && season(sp.to) == at) rep += 4.0
            // ... and through the change of season it began with: the growth, and what the last one's titles were worth.
            at--
            val turn = dev.uem.em.comp.Season.turn(w, at + 1)
            val job = s.spells.lastOrNull { it.from < turn && (it.to < 0 || it.to >= turn) }
            val role = job?.role ?: s.spells.lastOrNull { it.from < turn }?.role ?: s.role
            val grown = Staffing.growth(Dates.ageAt(s.birth, turn))
            for ((i, _) in Staffing.def(role).weights) attrs[i] = (attrs[i] - grown).coerceIn(8.0, 97.0)
            if (job != null && role in Staffing.COACHING) rep -= Staffing.titlePoints(w, job.teamId, at) * (if (role == "head-coach") 0.8 else 0.35)
            rep = rep.coerceIn(1.0, 99.0)
            val then = IntArray(n) { attrs[it].roundToInt() }
            out.add(Row(at, Staffing.qualityOf(role, then).roundToInt(), rep.roundToInt(), role, then, "", 0, estimated = true))
        }
        return out.asReversed()
    }
}
