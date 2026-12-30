package dev.uem.em.mgmt

import dev.uem.em.comp.Season
import dev.uem.em.comp.Stages
import dev.uem.em.core.Dates
import dev.uem.em.core.Pace
import dev.uem.em.core.Rng
import dev.uem.em.core.clamp
import dev.uem.em.core.runAll
import dev.uem.em.core.whose
import dev.uem.em.data.Cities
import dev.uem.em.data.GameData
import dev.uem.em.gen.GenCtx
import dev.uem.em.gen.PastTeams
import dev.uem.em.gen.PlayerGen
import dev.uem.em.model.AmClub
import dev.uem.em.model.AmScene
import dev.uem.em.model.CareerEntry
import dev.uem.em.model.CompTier
import dev.uem.em.model.Competition
import dev.uem.em.model.FinalsYear
import dev.uem.em.model.Fixture
import dev.uem.em.model.FormatChange
import dev.uem.em.model.IntList
import dev.uem.em.model.League
import dev.uem.em.model.News
import dev.uem.em.model.Org
import dev.uem.em.model.Player
import dev.uem.em.model.Prospects
import dev.uem.em.model.QualEntry
import dev.uem.em.model.Staff
import dev.uem.em.model.Stage
import dev.uem.em.model.StageType
import dev.uem.em.model.Standing
import dev.uem.em.model.Team
import dev.uem.em.model.World
import dev.uem.em.sim.Lineups
import dev.uem.em.titles.Catalogue
import dev.uem.em.titles.TitleDef
import kotlin.math.exp
import kotlin.math.ln

/**
 * National amateur leagues (the owner, 22 Dec 2026): every country and territory has an amateur league in every game,
 * with at least five clubs (clubs are founded as a scene grows and fold when it shrinks). The league runs from February to
 * June; its champion goes to its continent's Amateur Finals in July, and the six continental winners and runners-up meet
 * at the World Amateur Finals (a full event) in August.
 *
 * The clubs (the owner, 23 Dec 2026): first the real teams of the past from the country ([PastTeams]: disbanded, renamed or
 * without a league place now), with generated players and a generated coach; then the clubs of the amateur circuits that
 * are at home there ([Circuits]); clubs are made up only where these are fewer than the scene can carry. More than
 * [DIVISION] clubs play in divisions: two go up and two go down each season, and the champion is Division 1's.
 *
 * A club you run (the owner, 24 Dec 2026: "run a team of the past from the amateur leagues") plays for real: its division is
 * a competition with fixtures and full teams ([goLive]), and so are its continent's finals when it is its country's champion.
 *
 * Memory: about 240 countries × 7 games. Clubs and players live in packed arrays (a few bytes per player, see
 * [Prospects]) and play as league tables. A prospect becomes a full [Player] only when the wider game needs one: a
 * national call-up ([forNations]), the season's most promising amateurs ([showcase]), a club's World Amateur Finals
 * or its league turning professional. From then on the player keeps one identity.
 *
 * A scene turns professional when its score (the game's popularity in the country and its audience this season, the
 * economy, the country's size, international amateur results, its clubs' fans and money) stays at [PRO_SCORE] or more for
 * two seasons: a top league with its own international places where no league covers the country (League of Legends,
 * Mobile Legends, Honor of Kings, Wild Rift), else a national league under the region's top league. Its eight leading
 * clubs go up; the others keep playing the amateur league when there are five or more. A professional league made this way
 * whose score stays under [AMATEUR_SCORE] for two seasons becomes amateur again. Both are news, social posts and rule
 * changes.
 */
object Amateur {
    private val UNINHABITED = setOf("AQ", "BV", "HM", "GS", "UM", "IO", "TF")
    private val PREFIX = listOf("Royal", "United", "Metro", "Capital", "Coastal", "Highland", "Northern", "Southern", "Eastern", "Western", "Central", "City",
        "Old Town", "Harbour", "Riverside", "Valley", "Summit", "Lakeside", "Iron", "Golden", "Silver", "Crimson", "Azure", "Emerald",
        "Midnight", "Neon", "Lunar", "Solar", "Arctic", "Jade", "Scarlet", "Obsidian", "Electric", "Hillside", "Bayside", "Uptown")
    /** Real sports clubs these towns and words would form: left out. */
    private val KNOWN = setOf("dresden monarchs", "rostock griffins", "leipzig lions", "aarhus tigers", "tampere saints", "budapest wolves", "dublin rebels", "oxford saints", "prague lions",
        "zurich lions", "wrocław panthers", "kandy falcons", "galle titans", "lahore lions", "lahore eagles", "faisalabad wolves", "multan tigers", "peshawar panthers", "pokhara rhinos",
        "boise hawks", "spokane empire", "el paso rhinos", "fresno falcons", "accra lions")
    /** The second word of a made-up amateur club ("Tema Sharks"). */
    internal val WORDS = listOf("Phoenix", "Titans", "Wolves", "Falcons", "Dragons", "Vipers", "Storm", "Eclipse", "Nova", "Apex", "Zenith", "Rogues",
        "Valor", "Spectres", "Raptors", "Comets", "Pulse", "Vortex", "Legion", "Knights", "Lions", "Tigers", "Panthers", "Hawks", "Owls", "Ravens",
        "Sharks", "Cobras", "Rhinos", "Bulls", "Stags", "Foxes", "Bears", "Eagles", "Griffins", "Krakens", "Hydras", "Golems", "Wardens", "Rangers",
        "Pioneers", "Voyagers", "Nomads", "Outlaws", "Rebels", "Saints", "Monarchs", "Dynasty", "Empire", "Republic", "Union", "Alliance",
        "Esports", "Gaming", "Collective", "Academy", "Club", "Society", "Crew", "Squad")
    internal val CONT_SHORT = mapOf("Africa" to "AF", "Asia" to "AS", "Europe" to "EU", "North America" to "NA", "South America" to "SA", "Oceania" to "OC")
    val CONTINENTS = listOf("Africa", "Asia", "Europe", "North America", "South America", "Oceania")

    const val PRO_SCORE = 58.0
    /** Every scene of a game that is professional already raises the bar for the next one: sponsors and viewers are shared. */
    private const val PRO_STEP = 3.0
    /** Seasons between two scenes of one game turning professional. */
    private const val PRO_GAP = 3

    /** The score a game's scenes need to turn professional this season. */
    fun proScore(w: World, titleId: String): Double = PRO_SCORE + PRO_STEP * w.amScenes.count { it.titleId == titleId && it.leagueId >= 0 }

    const val AMATEUR_SCORE = 34.0
    private const val ROSTER = 6
    /** Clubs a league keeps (it founds new ones below that). */
    const val LEAST = 5
    /** Most clubs in one division. */
    const val DIVISION = 10
    /** Clubs that go up and down between two divisions each season. */
    const val MOVES = 2

    // ------------------------------------------------------------------ lookups (also for the screens)

    fun pool(w: World, titleId: String): Prospects = w.prospects.firstOrNull { it.titleId == titleId } ?: Prospects(titleId).also { w.prospects.add(it) }

    fun scenes(w: World, titleId: String): List<Int> = w.amScenes.indices.filter { w.amScenes[it].titleId == titleId }

    fun scene(w: World, titleId: String, country: String): Int = w.amScenes.indexOfFirst { it.titleId == titleId && it.country == country }

    /** What the names of a scene's competitions begin with: the country and the game. */
    private fun head(s: AmScene) = "${GameData.countries[s.country]?.name ?: s.country} ${Catalogue.get(s.titleId).short}"

    /** The league a scene plays now: the professional one it became, or its amateur league. */
    fun name(w: World, s: AmScene): String = if (s.status == AmScene.PRO) w.leagues.getOrNull(s.leagueId)?.name ?: "${head(s)} League" else leagueName(s)

    /** The country's amateur league, also when the scene is professional by now: the seasons it was played keep this name. */
    fun leagueName(s: AmScene): String = "${head(s)} Amateur League"

    /** The amateur scene a professional league grew out of and its last season before that (null: the league did not begin this way). */
    fun before(w: World, l: League): Pair<AmScene, Int>? {
        // (A league that went up or down a level goes on as a new one, with the old one before it.)
        val first = generateSequence(l) { x -> x.predecessors.singleOrNull()?.let { w.leagues.getOrNull(it) } }.last()
        // (The real national leagues that join a running career have a first season there too, but no amateur past.)
        if (first.since <= 0 || first.country.isEmpty() || first.real || first.realSrc.isNotEmpty() || first.academy) return null
        val s = w.amScenes.getOrNull(scene(w, first.titleId, first.country)) ?: return null
        return (0 until s.past.size / 5).map { s.past[it * 5] }.filter { it < first.since }.maxOrNull()?.let { s to it }
    }

    fun active(s: AmScene): List<Int> = s.clubs.indices.filter { s.clubs[it].folded == 0 }

    /** How many divisions a league plays in this season. */
    fun divisions(s: AmScene): Int = (s.clubs.maxOfOrNull { if (it.folded == 0) it.div else 0 } ?: 0) + 1

    /** Where a team record without a full team plays as an amateur club now: scene and club (null: nowhere). */
    fun placeOf(w: World, team: Team): Pair<Int, Int>? =
        if (team.active) null else clubOf(w, team)?.takeIf { (si, ci) -> w.amScenes[si].let { s -> s.status == AmScene.AMATEUR && s.clubs[ci].let { it.folded == 0 && it.teamId < 0 } } }

    /** The club a team is (or was) in its country's amateur league: scene and club, or null. */
    fun clubOf(w: World, team: Team): Pair<Int, Int>? {
        if (w.amScenes.isEmpty() || team.nationalOf.isNotEmpty() || team.parentId >= 0) return null
        val si = scene(w, team.titleId, home(w, team))
        if (si < 0) return null
        val ci = w.amScenes[si].clubs.indexOfLast { it.teamId == team.id || it.past == team.id }
        return if (ci < 0) null else si to ci
    }

    /** The club somebody without a contract plays for: [team] is its record (-1: an amateur club nobody opened yet, known by its [scene] and [club]). */
    class Home(val name: String, val team: Int, val scene: Int = -1, val club: Int = -1, val university: Boolean = false)

    /** A game's unsigned players who play for an amateur club or a university, by player. */
    fun homes(w: World, titleId: String): Map<Int, Home> {
        val out = HashMap<Int, Home>()
        w.prospects.firstOrNull { it.titleId == titleId }?.let { pool ->
            for (i in 0 until pool.size) {
                val pid = pool.pid[i]; val ci = pool.club[i]
                if (pid < 0 || ci < 0) continue
                val c = w.amScenes.getOrNull(pool.scene[i])?.clubs?.getOrNull(ci) ?: continue
                if (c.folded == 0) out[pid] = Home(c.name, if (c.teamId >= 0) c.teamId else c.past, pool.scene[i], ci)
            }
        }
        for (t in w.teams) if (t.active && t.titleId == titleId && t.kind.isNotEmpty() && t.nationalOf.isEmpty()) for (pid in t.roster) out[pid] = Home(t.name, t.id, university = t.kind == Circuits.COLLEGIATE)
        return out
    }

    /** The amateur league a team plays in now, with or without a full team; null for every other team. */
    fun leagueOf(w: World, team: Team): AmScene? =
        clubOf(w, team)?.let { (si, ci) -> w.amScenes[si].takeIf { it.status == AmScene.AMATEUR && it.clubs[ci].folded == 0 } }

    /** The country a team of the amateur circuits is at home in. */
    internal fun home(w: World, team: Team) = team.country.ifEmpty { (if (team.kind.isEmpty() && team.leagueId >= 0) Naturalise.clubCountry(w, team) else null) ?: w.orgs[team.orgId].country }

    /** A full team that plays its country's amateur league: an amateur circuit's club or a country's community club. */
    private fun plays(team: Team) = AmateurJobs.amateur(team)

    private fun economy(s: AmScene) = GameData.regions[GameData.countries[s.country]?.region ?: ""]?.economy ?: 0.3

    /** The organisation of a club with a full team, when the amateur club is all it has (else its supporters and money are not the club's). */
    private fun org(w: World, c: AmClub): Org? = w.teams.getOrNull(c.teamId)?.let { w.orgs.getOrNull(it.orgId) }?.takeIf { PastTeams.small(w, it) }

    /** A club's supporters and money: its organisation's once it has a full team. */
    private fun fans(w: World, c: AmClub) = org(w, c)?.fans ?: c.fans
    private fun money(w: World, c: AmClub) = org(w, c)?.balance ?: c.cash

    /** A prospect's name: "First Last" and the handle, the same every time it is shown and once it is a full player. */
    fun person(w: World, pool: Prospects, i: Int): Triple<String, String, String> {
        val pid = pool.pid[i]
        if (pid >= 0) w.players.getOrNull(pid)?.let { return Triple(it.first, it.last, it.handle) }
        return person(w, pool.titleId, w.amScenes[pool.scene[i]].country, pool.seed[i])
    }

    /** The same from the prospect's number alone (also for one who stopped playing: a past champion). */
    fun person(w: World, titleId: String, country: String, seed: Long): Triple<String, String, String> {
        val rng = Rng.derive(w.seed, "am-person", titleId, seed)
        val (first, last) = GameData.personName(rng, country)
        return Triple(first, last, GameData.makeHandle(rng, HashSet(), country, first, last))
    }

    /** Current ability of a prospect (a full player's own once there is one). */
    fun ca(w: World, pool: Prospects, i: Int): Double = pool.pid[i].let { if (it >= 0) w.players[it].ca else pool.ca[i].toDouble() }

    /** A club's strength: its best prospect (or player) in each position; a missing position costs six points. */
    fun strength(w: World, s: AmScene, ci: Int): Double {
        val club = s.clubs[ci]
        if (club.teamId >= 0) return w.teams.getOrNull(club.teamId)?.let { tm -> if (tm.roster.isEmpty()) 30.0 else Lineups.strength(w, tm) } ?: 30.0
        val t = Catalogue.get(s.titleId)
        val pool = pool(w, s.titleId)
        val best = DoubleArray(t.lineup.size) { -1.0 }
        val spare = ArrayList<Double>()
        for (i in club.roster) {
            val r = pool.role[i].coerceIn(0, t.lineup.size - 1)
            val v = ca(w, pool, i)
            if (v > best[r]) { if (best[r] >= 0) spare.add(best[r]); best[r] = v } else spare.add(v)
        }
        spare.sortDescending()
        var k = 0
        return best.map { if (it >= 0) it else (spare.getOrNull(k++) ?: 30.0) - 6 }.average()
    }

    /** A club's line-up: for each position the prospect's place in the pool (its best there, else its best one left), -1 for nobody. */
    fun lineup(w: World, s: AmScene, ci: Int): IntArray {
        val t = Catalogue.get(s.titleId)
        val pool = pool(w, s.titleId)
        val left = s.clubs[ci].roster.sortedByDescending { ca(w, pool, it) }.toMutableList()
        val out = IntArray(t.lineup.size) { r -> left.firstOrNull { pool.role[it] == r }?.also { left.remove(it) } ?: -1 }
        for (r in out.indices) if (out[r] < 0 && left.isNotEmpty()) out[r] = left.removeAt(0)
        return out
    }

    /** One player of a champion's line-up: the full player, else the prospect's name ([index]: still in the game's pool, -1: not any more; [birth]: 0 then). */
    class Winner(val role: String, val playerId: Int, val index: Int, val seed: Long, val first: String, val last: String, val handle: String, val nat: String, val birth: Int)

    /** The line-up of the champion of the [k]-th season of [AmScene.past], in position order (empty for seasons before 23 Dec 2026). */
    fun winners(w: World, s: AmScene, k: Int): List<Winner> {
        val size = Catalogue.get(s.titleId).lineup.size
        return five(w, s, LongArray(size) { r -> s.winners.getOrElse(k * size + r) { 0L } })
    }

    /** A line-up that was kept (see [AmScene.winners] and [dev.uem.em.model.CupEdition.five]), in position order. */
    fun five(w: World, s: AmScene, kept: LongArray): List<Winner> {
        val roles = Catalogue.get(s.titleId).lineup
        val pool = pool(w, s.titleId)
        return roles.indices.mapNotNull { r ->
            val x = kept.getOrElse(r) { 0L }
            if (x == 0L) return@mapNotNull null
            if (x < 0) return@mapNotNull w.players.getOrNull((-x - 1).toInt())?.let { Winner(roles[r], it.id, -1, 0L, it.first, it.last, it.handle, it.nat, it.birth) }
            val (first, last, handle) = person(w, s.titleId, s.country, x)
            val i = (0 until pool.size).firstOrNull { pool.seed[it] == x } ?: -1
            Winner(roles[r], -1, i, x, first, last, handle, s.country, if (i >= 0) pool.birth[i] else 0)
        }
    }

    // ------------------------------------------------------------------ head coaches

    private fun coachRng(w: World, si: Int, ci: Int) = Rng.derive(w.seed, "am-coach", si, ci, w.amScenes[si].clubs[ci].coachSince)

    /** The name of a club's head coach ("": none), the same every time it is shown and once there is a staff record. */
    fun coach(w: World, si: Int, ci: Int): String {
        val c = w.amScenes[si].clubs[ci]
        w.staff.getOrNull(c.coachId)?.let { return it.name() }
        if (c.coachSince == 0) return ""
        val (first, last) = GameData.personName(coachRng(w, si, ci), w.amScenes[si].country)
        return "$first $last"
    }

    /** The head coach as a staff record (made when their page is opened, or when the club gets a full team), at [team]. */
    fun coachRecord(w: World, si: Int, ci: Int, team: Team = clubRecord(w, si, ci)): Staff? {
        val s = w.amScenes[si]; val c = s.clubs[ci]
        w.staff.getOrNull(c.coachId)?.let { return it }
        if (c.coachSince == 0) return null
        // (The name is the first thing the shared stream draws: nothing may be drawn from it before.)
        val level = Rng.derive(w.seed, "am-coach-level", si, ci, c.coachSince)
        val q = clamp(level.normal(30.0 + 2.0 * ln(maxOf(1.0, c.fans) / 500.0), 6.0), 22.0, 52.0)
        val x = Staffing.create(w, coachRng(w, si, ci), "head-coach", s.country, s.titleId, q)
        Staffing.hire(w, x, team, "head-coach", level.int(1, 3), Staffing.demand(w, x, team.region, "head-coach") * 0.5, quiet = true)
        c.coachId = x.id
        return x
    }

    // ------------------------------------------------------------------ setting up

    /**
     * Every country's amateur league in every game (new worlds and older saves alike, once): the circuits' clubs at home
     * there, every past team of the country, and made-up clubs up to what the scene can carry. Careers whose amateur
     * leagues began without the past teams get them between two seasons: the real ones play in the first divisions, best
     * known first, and the made-up clubs below them. Only last season's champion keeps its place at the top.
     */
    fun ensure(w: World) {
        if (w.amateurNat >= 2) return
        val fresh = w.amateurNat == 0
        if (!fresh && w.amScenes.any { it.round > 0 && it.status == AmScene.AMATEUR }) return
        w.amateurNat = 2
        val rng = Rng.derive(w.seed, "amateur-scenes")
        for (id in w.titles) {
            val t = Catalogue.get(id)
            val pool = pool(w, id)
            val full = w.teams.filter { it.titleId == id && plays(it) }.groupBy { home(w, it) }
            val past = PastTeams.waiting(w, id, full = false).groupBy { it.second.country }
            val taken = names(w, id)
            if (fresh) for (c in GameData.countries.values.sortedBy { it.code })
                if (c.code !in UNINHABITED && c.continent.isNotBlank() && c.continent != "Antarctica") w.amScenes.add(AmScene(id, c.code))
            var joined = 0; var leagues = 0
            for (si in scenes(w, id)) {
                val s = w.amScenes[si]
                if (s.status != AmScene.AMATEUR) continue
                sift(w, s, pool)
                val before = active(s).sortedBy { s.clubs[it].div }
                for (ci in before) s.clubs[ci].let { if (it.coachSince == 0) it.coachSince = w.season }
                val top = full[s.country].orEmpty().filter { team -> s.clubs.none { it.folded == 0 && it.teamId == team.id } }.sortedByDescending { it.elo }.map { enter(w, s, it) }
                val old = past[s.country].orEmpty().map { (team, e) -> join(w, s, si, team, e, t, pool) }.sortedByDescending { s.clubs[it].fans }
                val made = ArrayList<Int>()
                if (fresh) repeat(maxOf(LEAST, clubsFor(w, t, s.country)) - s.clubs.size) { made.add(newClub(w, s, si, t, pool, rng, w.season, start = true, taken)) }
                val champion = before.firstOrNull { ci -> s.clubs[ci].seasons.lastOrNull()?.let { it.season == w.season - 1 && it.division == 0 && it.place == 1 } == true }
                val teams = (top + before.filter { s.clubs[it].teamId >= 0 }).sortedByDescending { w.teams[s.clubs[it].teamId].elo }
                cut(s, (listOfNotNull(champion) + teams + old + before + made).distinct())
                s.table = IntArray(s.clubs.size * 2)
                s.score = score(w, s)
                if (old.isNotEmpty()) { joined += old.size; leagues++ }
            }
            if (!fresh && joined > 0) w.news.add(News(w.day, "${dev.uem.em.core.counted(joined, "team")} of the past ${if (joined == 1) "returns" else "return"} to ${t.short}", "The amateur leagues of ${dev.uem.em.core.counted(leagues, "country", "countries")} take in the " +
                "game's disbanded and renamed teams, each a club of its own with new players and staff. The best known start in the first division, the made-up clubs play below them; last season's champions keep their place."))
        }
        if (fresh) for (id in w.titles) plan(w, id, w.season)
    }

    /** The divisions from the clubs in order, best first (see [sizes]). */
    private fun cut(s: AmScene, order: List<Int>) {
        var at = 0
        for ((d, n) in sizes(order.size).withIndex()) repeat(n) { s.clubs[order[at++]].div = d }
    }

    /**
     * How many clubs play in each division when a league has [n]: [DIVISION] each, and the rest in the last one; a rest of
     * fewer than six shares with the division above it (15 clubs: eight and seven). Only the last divisions change when a
     * league grows or shrinks: with divisions of equal size, a club that had won its place in the one above was back where
     * it came from as soon as the league got one division more.
     */
    internal fun sizes(n: Int): List<Int> {
        val full = n / DIVISION; val rest = n % DIVISION
        return when {
            n <= DIVISION -> listOf(n)
            rest == 0 -> List(full) { DIVISION }
            rest > LEAST -> List(full) { DIVISION } + rest
            else -> List(full - 1) { DIVISION } + listOf((DIVISION + rest + 1) / 2, (DIVISION + rest) / 2)
        }
    }

    /**
     * The new season's divisions from last season's tables: [MOVES] clubs change places between two neighbours (a club that
     * folded or went up to a professional league frees a place for one that would have gone down). [first] enter from the
     * circuits and start in the first division; clubs new to the league start in the last.
     */
    private fun draw(w: World, s: AmScene, first: List<Int>) {
        // Where a club finished last season: the closing table, not worked out again (clubs level on wins and losses are
        // ranked by strength, and that has changed since July).
        val last = s.clubs.indices.filter { it !in first }.mapNotNull { ci -> s.clubs[ci].seasons.lastOrNull()?.takeIf { it.season == w.season - 1 }?.let { ci to it } }.toMap()
        val rest = active(s).filter { it !in first }
        val known = rest.associateWith { fans(w, s.clubs[it]) }
        val order = ArrayList(first)
        if (last.isEmpty()) order.addAll(rest.sortedWith(compareBy<Int> { s.clubs[it].div }.thenByDescending { known.getValue(it) }))
        else {
            // (With the clubs that left since: they keep the place they finished in.)
            val tables = last.keys.groupBy { last.getValue(it).division }.toSortedMap().values.map { l -> l.sortedBy { last.getValue(it).place } }
            val moves = List(maxOf(0, tables.size - 1)) { d -> minOf(MOVES, tables[d].size / 2, tables[d + 1].size / 2) }
            for ((d, l) in tables.withIndex()) {
                val up = moves.getOrElse(d - 1) { 0 }; val down = moves.getOrElse(d) { 0 }
                if (d > 0) order.addAll(tables[d - 1].takeLast(up))
                if (d < tables.lastIndex) order.addAll(tables[d + 1].take(down))
                order.addAll(l.drop(up).dropLast(down))
            }
            order.retainAll { s.clubs[it].folded == 0 }
            order.addAll(rest.filter { it !in last }.sortedByDescending { known.getValue(it) })
        }
        if (order.isNotEmpty()) cut(s, order)
        s.table = IntArray(s.clubs.size * 2)
        s.round = 0
        s.results = IntArray(0)
        s.changes = IntArray(0); s.came = null; s.seen = null
        s.live = -1; s.liveDiv = 0
    }

    /**
     * A new season's clubs in every amateur league (once promotions and reforms are settled): clubs of the amateur circuits
     * and community clubs play their country's league, whoever has a professional place now leaves it, and a league keeps
     * at least [LEAST] clubs. Then the divisions are drawn.
     */
    fun enroll(w: World) {
        if (w.amScenes.isEmpty()) return
        val rng = Rng.derive(w.seed, "am-enroll", w.season)
        for (id in w.titles) {
            val t = Catalogue.get(id)
            val pool = pool(w, id)
            val full = w.teams.filter { it.titleId == id && plays(it) }.groupBy { home(w, it) }
            var taken: HashSet<String>? = null
            for (si in scenes(w, id)) {
                val s = w.amScenes[si]
                if (s.leagueId >= 0 && proLeague(w, s) == null) {
                    // Its professional league went up in another one (merged, split up): the country's other clubs play on as amateurs.
                    s.leagueId = -1; s.streak = 0
                    if (s.status == AmScene.PRO) { s.status = AmScene.AMATEUR; s.since = w.season }
                }
                if (s.status != AmScene.AMATEUR) continue
                sift(w, s, pool)
                val new = full[s.country].orEmpty().filter { team -> s.clubs.none { it.folded == 0 && it.teamId == team.id } }.sortedByDescending { it.elo }
                // (A club you founded while the league was running begins at the bottom, like every new club.)
                val (own, others) = new.partition { team -> w.ownClubs.any { it.orgId == team.orgId } && s.clubs.none { it.teamId == team.id } }
                val first = others.map { enter(w, s, it) }
                for (team in own) { val last = divisions(s); s.clubs[enter(w, s, team)].div = last }
                while (active(s).size < LEAST) newClub(w, s, si, t, pool, rng, w.season, start = false, taken ?: names(w, id).also { taken = it })
                draw(w, s, first)
            }
        }
        goLive(w)
    }

    /** Clubs that play somewhere else now (a professional place, another country) or not at all leave the league. */
    private fun sift(w: World, s: AmScene, pool: Prospects) {
        for (ci in active(s)) {
            val c = s.clubs[ci]
            val team = w.teams.getOrNull(c.teamId)
            val out = if (team != null) !plays(team) || home(w, team) != s.country else w.teams.getOrNull(c.past)?.active == true
            if (!out) continue
            leave(s, ci, pool, w.season - 1)
            // A full team that folded is a record again (see PastTeams.asleep): the club can come back.
            if (team != null && !team.active) { c.past = team.id; c.teamId = -1; c.coachSince = 0; c.coachId = -1 }
        }
    }

    /** A past team that takes a professional place between two seasons leaves its country's amateur league at once (its players stay in the country). */
    internal fun leaveFor(w: World, team: Team) {
        val (si, ci) = placeOf(w, team) ?: return
        leave(w.amScenes[si], ci, pool(w, team.titleId), w.season - 1)
    }

    /** The professional league a scene became, while it is played (after a reform that kept it the country's own league, the league that followed). */
    fun proLeague(w: World, s: AmScene): League? {
        var l = w.leagues.getOrNull(s.leagueId) ?: return null
        var guard = 0
        while (l.until > 0 && guard++ < 12) l = l.successors.mapNotNull { w.leagues.getOrNull(it) }.firstOrNull { it.country == s.country } ?: return null
        if (l.until > 0) return null
        s.leagueId = l.id
        return l
    }

    /** A club leaves the amateur league after [season]; its prospects can join another club of the country. */
    private fun leave(s: AmScene, ci: Int, pool: Prospects, season: Int) {
        val c = s.clubs[ci]
        c.folded = season
        for (i in c.roster) if (pool.club[i] == ci) pool.club[i] = -1
        c.roster = IntArray(0)
    }

    /** A full team enters its country's amateur league (in its old place in the records if it played there before). */
    private fun enter(w: World, s: AmScene, team: Team): Int {
        val o = w.orgs[team.orgId]
        val old = s.clubs.indexOfLast { it.teamId == team.id || it.past == team.id }
        if (old >= 0) s.clubs[old].let { c -> c.teamId = team.id; c.folded = 0; c.name = team.name; c.short = team.short }
        else {
            val own = PastTeams.small(w, o)
            s.clubs.add(AmClub(team.name, team.short, if (own) o.fans else minOf(o.fans, 6_000.0), if (own) o.balance else minOf(o.balance, 50_000.0), w.season, teamId = team.id))
        }
        if (s.table.size < s.clubs.size * 2) s.table = s.table.copyOf(s.clubs.size * 2)
        return if (old >= 0) old else s.clubs.lastIndex
    }

    /**
     * A club founded today ([OwnClub]) enters its country's league in the last division, if the year's league has not begun and is not planned as a
     * competition already; otherwise it waits for the next season's draw ([enroll]).
     */
    internal fun welcome(w: World, team: Team): Boolean {
        val s = w.amScenes.getOrNull(scene(w, team.titleId, home(w, team))) ?: return false
        if (s.status != AmScene.AMATEUR || s.round > 0 || live(w, s) != null) return false
        val before = active(s).sortedBy { s.clubs[it].div }
        cut(s, before + enter(w, s, team))
        s.table = IntArray(s.clubs.size * 2)
        return true
    }

    /** A past team enters its country's amateur league with players of its own (six prospects) and a head coach. */
    private fun join(w: World, s: AmScene, si: Int, team: Team, e: PastTeams.Entry, t: TitleDef, pool: Prospects): Int {
        val rng = Rng.derive(w.seed, "am-past", team.id)
        val o = w.orgs[team.orgId]
        val own = PastTeams.small(w, o) && o.fans in 500.0..8_000.0
        s.clubs.add(AmClub(team.name, team.short, if (own) o.fans else PastTeams.fans(e, rng), rng.float(8_000.0, 30_000.0) * economy(s) * 2, w.season, past = team.id, coachSince = w.season))
        val ci = s.clubs.lastIndex
        s.clubs[ci].roster = six(w, s, si, ci, t, pool, rng, start = true)
        if (s.table.size < s.clubs.size * 2) s.table = s.table.copyOf(s.clubs.size * 2)
        return ci
    }

    /** A new club's players: one in every position and one more. */
    private fun six(w: World, s: AmScene, si: Int, ci: Int, t: TitleDef, pool: Prospects, rng: Rng, start: Boolean): IntArray = IntArray(ROSTER) { k ->
        val role = if (k < t.lineup.size) k else rng.int(0, t.lineup.size - 1)
        newProspect(w, s, si, ci, role, pool, rng, if (start) rng.int(16, 25) else rng.int(15, 18))
    }

    /** How many clubs a scene supports: five, up to ten where the game is big in a large, rich country. */
    private fun clubsFor(w: World, t: TitleDef, code: String): Int {
        val c = GameData.countries[code] ?: return 5
        val pop = (if (t.isMoba) c.moba else c.shooter) * Audience.index(w, t.id, code)
        return (5 + (pop / 25.0) + c.weight / 3.0).toInt().coerceIn(5, 10)
    }

    /** A scene's talent: the level of its average newcomer. */
    private fun level(w: World, s: AmScene): Double {
        val c = GameData.countries[s.country]
        val t = Catalogue.get(s.titleId)
        val pop = if (c == null) 12.0 else (if (t.isMoba) c.moba else c.shooter) * Audience.index(w, s.titleId, s.country)
        return 34.0 + pop * 0.15 + (c?.weight ?: 0) * 0.5
    }

    /** Every club name of a game: its amateur clubs in all countries and its teams. Two clubs of one name could meet at the finals. */
    private fun names(w: World, titleId: String): HashSet<String> {
        val out = HashSet<String>()
        for (s in w.amScenes) if (s.titleId == titleId) for (c in s.clubs) out.add(c.name.lowercase())
        for (team in w.teams) if (team.titleId == titleId) out.add(team.name.lowercase())
        return out
    }

    /** Most clubs are named after their town ("Busan Falcons"), the others after a colour or a place ("Harbour Eagles"). */
    private fun clubName(s: AmScene, rng: Rng, taken: Set<String>): Pair<String, String> {
        val towns = Cities.of(s.country)
        var name = ""
        for (tries in 0 until 60) {
            name = "${if (rng.chance(0.72)) rng.pick(towns) else rng.pick(PREFIX)} ${rng.pick(WORDS)}"
            if (name.lowercase() !in taken && name.lowercase() !in KNOWN) break
        }
        if (name.lowercase() in taken) name = "$name ${s.clubs.size + 1}"
        return name to initials(name)
    }

    /** "Busan Falcons" → BUFA (plain letters only). */
    private fun initials(name: String): String {
        val plain = java.text.Normalizer.normalize(name.replace('ł', 'l').replace('Ł', 'L').replace('ø', 'o').replace('Ø', 'O').replace('ı', 'i').replace('ə', 'e'), java.text.Normalizer.Form.NFKD)
        val words = plain.split(' ', '-').map { x -> x.filter { it in 'a'..'z' || it in 'A'..'Z' } }.filter { it.isNotEmpty() }
        return (words.first().take(2) + words.last().take(2)).uppercase()
    }

    private fun newClub(w: World, s: AmScene, si: Int, t: TitleDef, pool: Prospects, rng: Rng, season: Int, start: Boolean, taken: MutableSet<String>): Int {
        val (name, short) = clubName(s, rng, taken)
        taken.add(name.lowercase())
        val club = AmClub(name, short, fans = rng.float(40.0, 900.0) * (1 + level(w, s) / 40), cash = rng.float(3_000.0, 30_000.0) * economy(s) * 2, founded = season, coachSince = season)
        s.clubs.add(club)
        val ci = s.clubs.size - 1
        club.roster = six(w, s, si, ci, t, pool, rng, start)
        if (s.table.size < s.clubs.size * 2) s.table = s.table.copyOf(s.clubs.size * 2)
        return ci
    }

    /** Somebody new from a club's country who plays for nobody (see [OpenTrials]): their place in the game's pool. */
    internal fun walkIn(w: World, si: Int, ci: Int, role: Int, rng: Rng): Int {
        val s = w.amScenes[si]; val pool = pool(w, s.titleId)
        return newProspect(w, s, si, ci, role, pool, rng, rng.int(maxOf(15, Catalogue.get(s.titleId).minAge), 20)).also { pool.club[it] = -1 }
    }

    private fun newProspect(w: World, s: AmScene, si: Int, ci: Int, role: Int, pool: Prospects, rng: Rng, age: Int): Int {
        // A club people know draws slightly better newcomers.
        val lv = level(w, s) + clamp(1.5 * ln(maxOf(1.0, s.clubs[ci].fans) / 1_500.0), 0.0, 4.0)
        val young = age <= 18
        val ca = clamp(rng.normal(if (young) lv - 6 else lv, 5.5), 22.0, 63.0)
        // Most stay amateurs; a few are real talents (high potential).
        val gap = when {
            rng.chance(0.03) -> rng.float(18.0, 34.0)
            young -> kotlin.math.abs(rng.normal(9.0, 6.0))
            age <= 21 -> kotlin.math.abs(rng.normal(4.0, 4.0))
            else -> kotlin.math.abs(rng.normal(1.0, 1.5))
        }
        val birth = w.day - (age * 365.25).toInt() - rng.int(0, 364)
        return pool.add(rng.int(1, Int.MAX_VALUE).toLong() * 31 + w.day, birth, role, ca.toFloat(), clamp(ca + gap, ca, 92.0).toFloat(), si, ci)
    }

    // ------------------------------------------------------------------ the season

    internal fun leagueDays(season: Int) = Dates.day(season, 2, 1) to Dates.day(season, 6, 30)
    fun finalsDay(season: Int) = Dates.day(season, 7, 8)
    fun worldDay(season: Int) = Dates.day(season, 8, 20)

    /** One round each Monday from February to June; the tables close on 1 July; the continental finals on 8 July. */
    fun daily(w: World) = dailyParts(w).runAll()

    /** [daily] in parts (see [Pace]): the countries' leagues one after another. */
    fun dailyParts(w: World): Sequence<Unit> = sequence {
        if (w.amScenes.isEmpty()) return@sequence
        val pace = Pace()
        val (from, to) = leagueDays(w.season)
        goLive(w)
        if (w.day in from..to && Dates.dow(w.day) == 1) {
            yieldAll(Yearbooks.openParts(w))
            for (si in w.amScenes.indices) { if (pace.due()) { yield(Unit); pace.go() }; round(w, si) }
        }
        // (A league played for real may be late, with postponed series: it closes once it is through, at the latest before the finals.)
        if (w.day == to + 1) for (si in w.amScenes.indices) { if (pace.due()) { yield(Unit); pace.go() }; if (live(w, w.amScenes[si])?.done != false) close(w, si) }
        else if (w.day in to + 2 until finalsDay(w.season)) for ((si, s) in w.amScenes.withIndex()) {
            val c = live(w, s) ?: continue
            if (s.past.getOrElse(s.past.size - 5) { 0 } != w.season && (c.done || w.day == finalsDay(w.season) - 1)) close(w, si)
        }
        if (w.day == finalsDay(w.season)) for (id in w.titles) {
            if (pace.due()) { yield(Unit); pace.go() }
            val played = ArrayList<FinalsYear>()
            continental(w, id, w.season, played)
            if (pace.due()) { yield(Unit); pace.go() }
            Yearbooks.close(w, id, played)
        }
        // The clubs you meet in a league or a continent's finals played for real become full teams in time for its first day.
        for (tid in w.orgs.getOrNull(w.userOrg)?.teams.orEmpty()) {
            val team = w.teams[tid]
            val (si, _) = (if (plays(team)) clubOf(w, team) else null) ?: continue
            val s = w.amScenes[si]
            live(w, s)?.takeIf { it.status == 0 && it.startDay <= w.day + 6 }?.let { for (ci in active(s)) if (s.clubs[ci].div == s.liveDiv) { if (pace.due()) { yield(Unit); pace.go() }; clubTeam(w, si, ci) } }
            if (w.day !in finalsDay(w.season)..finalsDay(w.season) + 6) continue
            val cont = GameData.continentOf(s.country)
            if (finals(w, s.titleId, w.season, cont)?.status == 0) for ((i, ci) in champions(w, s.titleId, w.season, cont)) { if (pace.due()) { yield(Unit); pace.go() }; clubTeam(w, i, ci) }
        }
        // (A continent's finals that could not be played: the World Amateur Finals go on without it.)
        if (w.day in worldDay(w.season) - 8..worldDay(w.season)) for (id in w.titles) if (w.amFinals["$id|${w.season}|world"] == null) worldField(w, id, w.season)
        // Full players who signed elsewhere or stopped playing leave their amateur club's roster.
        if (Dates.dow(w.day) == 0) sync(w)
        // The national open cups in December.
        yieldAll(OpenCups.dailyParts(w))
    }

    /** Double round robin by the circle method: round r of 2(n−1). */
    internal fun pairs(n: Int, r: Int): List<Pair<Int, Int>> {
        val m = if (n % 2 == 0) n else n + 1
        val rounds = m - 1
        val rr = r % rounds
        val idx = (0 until m).toMutableList()
        // Rotate all but the first.
        val rest = idx.drop(1)
        val rot = rest.indices.map { rest[(it + rr) % rest.size] }
        val order = listOf(idx[0]) + rot
        val out = ArrayList<Pair<Int, Int>>()
        for (k in 0 until m / 2) {
            val a = order[k]; val b = order[m - 1 - k]
            if (a < n && b < n) out.add(if (r >= rounds) b to a else a to b)
        }
        return out
    }

    private fun p(sa: Double, sb: Double) = 1.0 / (1.0 + exp(-(sa - sb) / 6.0))

    /** A best-of-three (or of [best]) between two strengths: true when the first wins. */
    private fun bo3(rng: Rng, sa: Double, sb: Double, best: Int = 3): Pair<Boolean, String> {
        var a = 0; var b = 0
        while (a <= best / 2 && b <= best / 2) if (rng.chance(p(sa, sb))) a++ else b++
        return (a > b) to "$a-$b"
    }

    /** Rounds a division of [n] clubs plays: everyone twice. */
    fun rounds(n: Int) = if (n < 2) 0 else 2 * ((if (n % 2 == 0) n else n + 1) - 1)
    /** Whether a scene's league has played its last round of the year. */
    fun played(s: AmScene): Boolean = s.round >= (active(s).groupBy { s.clubs[it].div }.values.maxOfOrNull { rounds(it.size) } ?: 0)

    private fun round(w: World, si: Int) {
        val s = w.amScenes[si]
        if (s.status != AmScene.AMATEUR) return
        val divs = active(s).groupBy { s.clubs[it].div }.toSortedMap()
        if (played(s)) return
        Yearbooks.watch(w, s)
        if (s.table.size < s.clubs.size * 2) s.table = s.table.copyOf(s.clubs.size * 2)
        val rng = Rng.derive(w.seed, "am-round", si, w.season, s.round)
        val real = live(w, s) != null
        val won = IntArray(divs.lastKey() + 1) { -1 }
        for ((d, act) in divs) {
            // A smaller division is through a little earlier; one with a club of yours plays its matches for real.
            if (s.round >= rounds(act.size) || (real && d == s.liveDiv)) continue
            val str = act.associateWith { strength(w, s, it) }
            won[d] = 0
            for ((k, pair) in pairs(act.size, s.round).withIndex()) {
                val a = act[pair.first]; val b = act[pair.second]
                val (aWins, _) = bo3(rng, str.getValue(a) + 0.8, str.getValue(b))
                val win = if (aWins) a else b; val lose = if (aWins) b else a
                s.table[win * 2]++; s.table[lose * 2 + 1]++
                if (aWins) won[d] = won[d] or (1 shl k)
            }
        }
        // (Rounds from before the results were kept stay unknown.)
        val at = s.round * won.size
        s.results = IntArray(at + won.size) { i -> if (i >= at) won[i - at] else s.results.getOrElse(i) { -1 } }
        s.round++
    }

    /** A series of a league that is played as a table: the round (from 0), both clubs (index in the scene) and the maps they won. */
    class Series(val round: Int, val a: Int, val b: Int, val wonA: Int, val wonB: Int)

    /**
     * This season's results of a division, oldest first. Rounds from before 24 Dec 2026 are not known; a division played for
     * real has its competition ([live]).
     */
    private fun results(w: World, si: Int, div: Int): List<Series> {
        val s = w.amScenes[si]
        val act = active(s).filter { s.clubs[it].div == div }
        val n = divisions(s)
        val out = ArrayList<Series>()
        for (r in 0 until minOf(s.round, rounds(act.size))) {
            val won = s.results.getOrElse(r * n + div) { -1 }
            if (won >= 0) for ((k, p) in pairs(act.size, r).withIndex()) out.add(series(w, si, w.season, div, r, k, act[p.first], act[p.second], (won shr k) and 1 == 1))
        }
        return out
    }

    /** A best of three with its score: the table keeps who won, the score is drawn when it is shown (the same every time). */
    internal fun series(w: World, si: Int, season: Int, div: Int, round: Int, k: Int, a: Int, b: Int, aWon: Boolean): Series {
        val lost = if (Rng.derive(w.seed, "am-score", si, season, div, round, k).chance(0.42)) 1 else 0
        return Series(round, a, b, if (aWon) 2 else lost, if (aWon) lost else 2)
    }

    // ------------------------------------------------------------------ a club you run: played for real

    /** The competition a division is played as this season because you run one of its clubs (see [goLive]), or null. */
    fun live(w: World, s: AmScene): Competition? = if (s.live < 0) null else w.comps.getOrNull(s.live)?.takeIf { it.season == w.season && it.titleId == s.titleId }

    /** The amateur leagues of the clubs you run are played for real from now on. */
    fun goLive(w: World) {
        for (tid in w.orgs.getOrNull(w.userOrg)?.teams.orEmpty()) {
            val team = w.teams[tid]
            if (plays(team)) clubOf(w, team)?.let { (si, _) -> goLive(w, si) }
        }
    }

    /**
     * The division of a club you run becomes a competition: a double round robin of best-of-three series on Mondays between
     * full teams, with fixtures, statistics and a page. Its results count in the league's table ([onSeries]). Taken over in the
     * middle of a season, the rounds played so far keep their results. The league's other divisions go on as tables.
     */
    private fun goLive(w: World, si: Int) {
        val s = w.amScenes[si]
        if (s.status != AmScene.AMATEUR || live(w, s) != null) return
        val mine = active(s).firstOrNull { ci -> s.clubs[ci].teamId.let { it >= 0 && w.isUserTeam(it) } } ?: return
        val div = s.clubs[mine].div
        val clubs = active(s).count { s.clubs[it].div == div }
        val (from, to) = leagueDays(w.season)
        if (s.round >= rounds(clubs) || w.day > to - 7) return
        val t = Catalogue.get(s.titleId)
        val start = monday(from)
        val c = Season.mk(w, t, w.season, "${name(w, s)} ${w.season}" + (if (divisions(s) > 1) " · Division ${div + 1}" else ""), "${s.country} Am" + (if (div > 0) " D${div + 1}" else ""),
            CompTier.CHALLENGER, null, listOf("amleague:${s.titleId}:${s.country}"), listOf(Stage("Season", StageType.DRR, start, 3, listOf(1), daysBetween = 7)),
            if (div == 0) 8_000.0 else 3_000.0, 6, emptyList(), key = "${s.titleId}$LEAGUE_KEY${s.country}")
        c.circuit = Circuits.AMATEUR; c.elig = "amateur"; c.rules = "amateur-preset"; c.plannedTeams = clubs
        s.live = c.id; s.liveDiv = div
        // Before the season it starts like every event (see Progress.startParts).
        if (w.day >= start - 3) underWay(w, si, c)
    }

    /** The first Monday on or after a day. */
    internal fun monday(day: Int): Int { var d = day; while (Dates.dow(d) != 1) d++; return d }

    /** The clubs of a division that is played for real, as full teams (-1: a club without one), in the order of the draw. */
    internal fun field(w: World, titleId: String, country: String): List<Int> {
        val si = scene(w, titleId, country)
        val s = w.amScenes.getOrNull(si) ?: return emptyList()
        return active(s).filter { s.clubs[it].div == s.liveDiv }.map { clubTeam(w, si, it)?.id ?: -1 }
    }

    /** A league taken over while it runs: the rounds played keep their results, the others get dates up to the end of June. */
    private fun underWay(w: World, si: Int, c: Competition) {
        val s = w.amScenes[si]
        val act = active(s).filter { s.clubs[it].div == s.liveDiv }
        val ids = field(w, s.titleId, s.country)
        val total = rounds(act.size); val left = total - s.round
        val (_, to) = leagueDays(w.season)
        // One round a week; more when the season is too short for that (a career whose league began late).
        val days = listOf(listOf(1), listOf(1, 4), listOf(1, 3, 5), listOf(0, 1, 2, 3, 4, 5, 6)).map { dows -> (w.day + 1..to).filter { Dates.dow(it) in dows } }.let { l -> l.firstOrNull { it.size >= left } ?: l.last() }
        var last = w.day; while (Dates.dow(last) != 1) last--
        val teams = ids.filter { it >= 0 }
        c.entries.addAll(teams.map { QualEntry(it, c.entrants[0], -1, -1, "club of the division", "", "in", w.day) })
        c.teamIds = teams.toMutableList(); c.status = 1; c.current = 0
        Supporters.register(w, c)
        val st = c.stages[0]
        st.teamIds = IntList.of(teams); st.status = 1; st.standings = teams.map { Standing(it) }.toMutableList()
        val n = divisions(s)
        for (r in 0 until total) {
            val played = r < s.round
            val day = if (played) last - 7 * (s.round - 1 - r) else days.getOrNull(r - s.round) ?: (days.lastOrNull() ?: w.day) + (r - s.round - days.size + 1)
            val won = s.results.getOrElse(r * n + s.liveDiv) { -1 }
            for ((k, p) in pairs(act.size, r).withIndex()) {
                val a = ids[p.first]; val b = ids[p.second]
                if (a < 0 || b < 0) continue
                val f = Stages.addFixture(w, c, 0, day, a, b, st.bestOf, r)
                if (!played) continue
                val x = act[p.first]; val y = act[p.second]
                val aWon = if (won >= 0) (won shr k) and 1 == 1 else bo3(Rng.derive(w.seed, "am-late", si, w.season, r, k), strength(w, s, x) + 0.8, strength(w, s, y)).first
                val res = series(w, si, w.season, s.liveDiv, r, k, x, y, aWon)
                f.scoreA = res.wonA; f.scoreB = res.wonB; f.winner = if (aWon) a else b; f.done = true
                Stages.apply(w, c, f)
            }
        }
        // (The same numbers, unless the first rounds were played before their results were kept.)
        for (row in st.standings) s.clubs.indexOfFirst { it.teamId == row.teamId }.let { ci -> s.table[ci * 2] = row.w; s.table[ci * 2 + 1] = row.l }
    }

    /** A series of a division that is played for real counts in its league's table. */
    internal fun onSeries(w: World, c: Competition, f: Fixture) {
        if (LEAGUE_KEY !in c.defKey) return
        val s = w.amScenes.getOrNull(scene(w, c.titleId, c.defKey.substringAfterLast(':')))?.takeIf { it.live == c.id } ?: return
        if (s.table.size < s.clubs.size * 2) s.table = s.table.copyOf(s.clubs.size * 2)
        val lost = if (f.winner == f.a) f.b else f.a
        for ((ci, club) in s.clubs.withIndex()) if (club.teamId >= 0) { if (club.teamId == f.winner) s.table[ci * 2]++ else if (club.teamId == lost) s.table[ci * 2 + 1]++ }
    }

    /** A continent's finals that were played for real are over (see [continental]). */
    internal fun onFinished(w: World, c: Competition) {
        if (FINALS_KEY !in c.defKey || c.placements.size < 2) return
        val cont = c.defKey.substringAfterLast(':')
        fun side(tid: Int): Pair<Int, Int>? = clubOf(w, w.teams[tid])
        crown(w, c.titleId, c.season, cont, side(c.placements[0]) ?: return, side(c.placements[1]), c.teamIds.mapNotNull { side(it) })
        worldField(w, c.titleId, c.season)
    }

    internal const val LEAGUE_KEY = ":am:"
    private const val FINALS_KEY = ":amfinals:"

    /** The tables as they stand, the first division's clubs first: wins, then the maps won and lost, then fewer losses, then strength (as every league ranks, see comp.Stages.sortStandings). */
    fun standings(w: World, s: AmScene): List<Int> = ranked(w, s, active(s))

    private fun ranked(w: World, s: AmScene, clubs: List<Int>): List<Int> {
        val str = HashMap<Int, Double>()
        // A division played for real is ranked as its competition ranks it (wins, then the difference of maps).
        val real = live(w, s)?.stages?.firstOrNull()?.takeIf { it.standings.isNotEmpty() }?.let { st -> Stages.sortStandings(w, st.standings).withIndex().associate { (k, row) -> row.teamId to k } }
        fun place(ci: Int) = if (real == null || s.clubs[ci].div != s.liveDiv) 0 else real[s.clubs[ci].teamId] ?: 99
        val maps = IntArray(s.clubs.size * 2)
        val si = w.amScenes.indexOf(s)
        if (s.round > 0) for (d in clubs.mapTo(HashSet()) { s.clubs[it].div }) if (real == null || d != s.liveDiv) for (x in results(w, si, d)) {
            maps[x.a * 2] += x.wonA; maps[x.a * 2 + 1] += x.wonB; maps[x.b * 2] += x.wonB; maps[x.b * 2 + 1] += x.wonA
        }
        return clubs.sortedWith(compareBy<Int> { s.clubs[it].div }.thenBy { place(it) }.thenByDescending { s.table.getOrElse(it * 2) { 0 } }
            .thenByDescending { maps[it * 2] - maps[it * 2 + 1] }.thenByDescending { maps[it * 2] }
            .thenBy { s.table.getOrElse(it * 2 + 1) { 0 } }.thenByDescending { str.getOrPut(it) { strength(w, s, it) } })
    }

    private fun close(w: World, si: Int) {
        val s = w.amScenes[si]
        if (s.status != AmScene.AMATEUR || s.round == 0) return
        val order = standings(w, s)
        val first = order.firstOrNull() ?: return
        fun won(ci: Int) = s.table.getOrElse(ci * 2) { 0 }
        fun lost(ci: Int) = s.table.getOrElse(ci * 2 + 1) { 0 }
        val five = champions(w, s, first)
        // (Seasons before the line-ups were kept count as unknown.)
        s.winners = s.winners.copyOf(s.past.size / 5 * five.size) + five
        s.past = s.past + intArrayOf(w.season, first, won(first), lost(first), order.getOrElse(1) { -1 })
        s.clubs[first].titles++
        // Winning brings supporters and money, most of all in the first division.
        for ((d, table) in order.groupBy { s.clubs[it].div }) for ((k, ci) in table.withIndex()) {
            val c = s.clubs[ci]
            if (k == 0) { c.fans *= if (d == 0) 1.15 else 1.06; c.cash += if (d == 0) 4_000.0 else 1_000.0 }
            c.fans *= 1.0 + (table.size - k) * 0.01 / (d + 1)
            c.addSeason(AmClub.Season(w.season, d, k + 1, won(ci), lost(ci)))
        }
    }

    /** A club's line-up as [AmScene.winners] keeps it: a prospect's seed, or -id - 1 of a full player; 0 for an empty place. */
    internal fun champions(w: World, s: AmScene, ci: Int): LongArray {
        val size = Catalogue.get(s.titleId).lineup.size
        val team = w.teams.getOrNull(s.clubs[ci].teamId)
        if (team != null) return five(w, team, size)
        val pool = pool(w, s.titleId)
        val five = lineup(w, s, ci)
        return LongArray(size) { k -> five[k].let { i -> if (i < 0) 0L else if (pool.pid[i] >= 0) -pool.pid[i] - 1L else pool.seed[i] } }
    }

    /** A full team's line-up in the same form. */
    internal fun five(w: World, team: Team, size: Int) = complete(w, team, size).let { five -> LongArray(size) { k -> if (five[k] >= 0) -five[k] - 1L else 0L } }

    /** A full team's line-up where a league is played as a table: somebody else of the roster takes an empty place (an injury), the position's own players first. */
    internal fun complete(w: World, team: Team, size: Int): List<Int> {
        val five = MutableList(size) { k -> team.lineup.getOrElse(k) { -1 } }
        if (five.all { it >= 0 }) return five
        val roles = Catalogue.get(team.titleId).lineup
        val rest = team.roster.filterTo(ArrayList()) { it !in five }
        for (k in five.indices) if (five[k] < 0) (rest.firstOrNull { w.players[it].roles.firstOrNull() == roles[k] } ?: rest.firstOrNull())?.let { five[k] = it; rest.remove(it) }
        return five
    }

    /** A season's champion of an amateur scene (after 1 July; [place] 1: the runner-up), or -1. */
    fun champion(w: World, s: AmScene, season: Int, place: Int = 0): Int {
        var k = 0
        while (k + 4 < s.past.size) {
            if (s.past[k] == season) return (if (place == 0) s.past[k + 1] else s.past[k + 4]).takeIf { it in s.clubs.indices && s.clubs[it].folded == 0 } ?: -1
            k += 5
        }
        return -1
    }

    // ------------------------------------------------------------------ continental and world finals

    /**
     * A continent's Amateur Finals: every amateur scene's champion. Twelve or more: 4, 8 or 16 groups of three or more
     * (best of three, two go through), then a best-of-three bracket without byes; fewer: the bracket alone. Stored compactly in World.amFinals; the winner
     * and runner-up go to the World Amateur Finals as full teams. The continent whose finals a club of yours reached plays
     * them for real ([playFinals]).
     */
    private fun continental(w: World, titleId: String, season: Int, log: MutableList<FinalsYear>) {
        for (cont in CONTINENTS) {
            val key = "$titleId|$season|$cont"
            if (key in w.amFinals) continue
            val entrants = champions(w, titleId, season, cont)
            if (entrants.size < 2) continue
            if (entrants.any { (si, ci) -> w.amScenes[si].clubs[ci].teamId.let { it >= 0 && w.isUserTeam(it) } }) { playFinals(w, titleId, season, cont, entrants.size); continue }
            val rng = Rng.derive(w.seed, "am-finals", key)
            val base = entrants.associateWith { strength(w, w.amScenes[it.first], it.second) }
            fun str(e: Pair<Int, Int>) = base.getValue(e) + rng.normal(0.0, 1.0)
            var field: List<Pair<Int, Int>> = entrants.sortedByDescending { w.amScenes[it.first].prestige + base.getValue(it) * 0.01 }
            // Every series for the year's book: the round (-1 - match day in the groups), both clubs by seed, the maps they won.
            val seeds = field; val seed = field.withIndex().associate { (k, e) -> e to k }
            val lineups = Yearbooks.Squad().also { q -> for ((si, ci) in seeds) q.five(w, w.amScenes[si], ci) }.done()
            val series = ArrayList<Int>()
            var groups = 0
            val group = IntArray(seeds.size)
            // (The final is as long as in every other bracket of the game, see Stages.start.)
            val long = Catalogue.get(titleId).formats.third.n
            fun meet(round: Int, a: Pair<Int, Int>, b: Pair<Int, Int>, best: Int = 3): IntArray {
                val won = bo3(rng, str(a), str(b), best).second.split('-').map { it.toInt() }.toIntArray()
                series.add(round); series.add(seed.getValue(a)); series.add(seed.getValue(b)); series.add(won[0] * 8 + won[1])
                return won
            }
            if (field.size >= 12) {
                // A power-of-two number of groups, so the bracket after them needs no byes.
                groups = 4
                while (groups < 16 && groups * 2 * 3 <= field.size) groups *= 2
                val g = List(groups) { ArrayList<Pair<Int, Int>>() }
                // Seeded pots: the strongest scenes spread over the groups.
                for ((k, e) in field.withIndex()) g[if ((k / groups) % 2 == 0) k % groups else groups - 1 - k % groups].add(e)
                val through = ArrayList<Pair<Int, Int>>()
                for ((gi, grp) in g.withIndex()) {
                    for (e in grp) group[seed.getValue(e)] = gi
                    // (Everyone plays once a match day; the table ranks like every group stage: wins, then the maps.)
                    val day = HashMap<Pair<Int, Int>, Int>()
                    for ((d, l) in Stages.roundRobin(grp.indices.toList()).withIndex()) for ((a, b) in l) day[minOf(a, b) to maxOf(a, b)] = d
                    val wins = IntArray(grp.size); val won = IntArray(grp.size); val lost = IntArray(grp.size)
                    for (a in grp.indices) for (b in a + 1 until grp.size) {
                        val m = meet(-1 - day.getValue(a to b), grp[a], grp[b])
                        if (m[0] > m[1]) wins[a]++ else wins[b]++
                        won[a] += m[0]; lost[a] += m[1]; won[b] += m[1]; lost[b] += m[0]
                    }
                    val order = grp.indices.sortedWith(compareByDescending<Int> { wins[it] }.thenByDescending { won[it] - lost[it] }.thenByDescending { won[it] }.thenByDescending { base.getValue(grp[it]) })
                    through.addAll(order.take(2).map { grp[it] })
                }
                // Group winners first, then the runners-up placed so that winner k meets the runner-up of group k + 1:
                // no winner meets another winner, nor a team of its own group, in the first round.
                val winners = through.filterIndexed { i, _ -> i % 2 == 0 }
                val seconds = through.filterIndexed { i, _ -> i % 2 == 1 }
                field = winners + seconds.indices.map { j -> seconds[(seconds.size - j) % seconds.size] }
            }
            var alive = field
            var runnerUp: Pair<Int, Int>? = null
            var round = 0
            var semi = emptyList<Pair<Int, Int>>()
            while (alive.size > 1) {
                val next = ArrayList<Pair<Int, Int>>()
                val size = Integer.highestOneBit(alive.size - 1) * 2
                val byes = size - alive.size
                next.addAll(alive.take(byes))
                val play = alive.drop(byes)
                val out = ArrayList<Pair<Int, Int>>()
                for (k in 0 until play.size / 2) {
                    val a = play[k]; val b = play[play.size - 1 - k]
                    val aw = meet(round, a, b, if (size == 2) long else 3).let { it[0] > it[1] }
                    val win = if (aw) a else b; val lose = if (aw) b else a
                    next.add(win); out.add(lose)
                    if (play.size == 2 && byes == 0) runnerUp = lose
                }
                if (size == 4) semi = out
                alive = next; round++
            }
            val champ = alive.first()
            // The beaten semi-finalists play for third place, as in every bracket.
            if (semi.size == 2) meet(round - 1, semi[0], semi[1])
            log.add(FinalsYear(cont, IntArray(seeds.size * 2) { k -> seeds[k / 2].let { if (k % 2 == 0) it.first else it.second } }, lineups, groups, group, series.toIntArray()))
            crown(w, titleId, season, cont, champ, runnerUp ?: field.firstOrNull { it != champ }, entrants)
        }
        worldField(w, titleId, season)
    }

    /** The champions of a continent's amateur leagues this season: scene and club. */
    private fun champions(w: World, titleId: String, season: Int, cont: String): List<Pair<Int, Int>> =
        scenes(w, titleId).filter { si -> w.amScenes[si].status == AmScene.AMATEUR && GameData.continentOf(w.amScenes[si].country) == cont }
            .mapNotNull { si -> champion(w, w.amScenes[si], season).takeIf { it >= 0 }?.let { si to it } }

    /** The result of a continent's finals: full teams for its two finalists, who go to the World Amateur Finals, the record and the news. */
    private fun crown(w: World, titleId: String, season: Int, cont: String, champ: Pair<Int, Int>, second: Pair<Int, Int>?, entrants: List<Pair<Int, Int>>) {
        val won = clubTeam(w, champ.first, champ.second)
        second?.let { clubTeam(w, it.first, it.second) }
        w.amFinals["$titleId|$season|$cont"] = "W:${champ.first}.${champ.second};R:${second?.let { "${it.first}.${it.second}" } ?: ""};N:${entrants.size}" +
            (won?.lineup?.filter { it >= 0 }?.joinToString(",", ";P:") ?: "")
        w.amScenes[champ.first].prestige += 4.0
        second?.let { w.amScenes[it.first].prestige += 2.0 }
        for ((si, _) in entrants) w.amScenes[si].prestige += 0.3
        val t = Catalogue.get(titleId)
        val cs = w.amScenes[champ.first].clubs[champ.second]
        w.news.add(News(w.day, "${cs.name} win the ${t.short} $cont Amateur Finals",
            "${cs.name} (${GameData.countries[w.amScenes[champ.first].country]?.name}) beat the champions of ${entrants.size - 1} other amateur leagues and go to the ${t.short} World Amateur Finals with " +
                "${second?.let { w.amScenes[it.first].clubs[it.second].name } ?: "the runner-up"}.", listOfNotNull(cs.teamId.takeIf { it >= 0 })))
    }

    /** Who goes to the World Amateur Finals: known once every continent's finals are over (one played for real may take weeks). */
    private fun worldField(w: World, titleId: String, season: Int) {
        val world = ArrayList<Int>()
        for (cont in CONTINENTS) {
            val row = w.amFinals["$titleId|$season|$cont"]
            if (row == null) { if (finals(w, titleId, season, cont)?.done == false) return; continue }
            for (part in row.split(';').take(2)) {
                val (si, ci) = part.substringAfter(':').split('.').mapNotNull { it.toIntOrNull() }.takeIf { it.size == 2 } ?: continue
                w.amScenes[si].clubs[ci].teamId.takeIf { it >= 0 }?.let { world.add(it) }
            }
        }
        if (world.isNotEmpty()) w.amFinals["$titleId|$season|world"] = world.joinToString(",")
    }

    /** A continent's Amateur Finals of a season as a competition (only when a club of yours reached them), or null. */
    fun finals(w: World, titleId: String, season: Int, cont: String): Competition? = w.comps.lastOrNull { it.season == season && it.defKey == "$titleId$FINALS_KEY$cont" }

    /**
     * A club of yours is its country's champion: its continent's Amateur Finals are a competition between full teams, in the
     * format the other continents' finals have (see [continental]), and end well before the World Amateur Finals.
     */
    private fun playFinals(w: World, titleId: String, season: Int, cont: String, n: Int) {
        if (finals(w, titleId, season, cont) != null) return
        val t = Catalogue.get(titleId)
        val start = w.day + 4
        var groups = 4
        while (groups < 16 && groups * 2 * 3 <= n) groups *= 2
        val stages = if (n < 12) listOf(Stage("Playoffs", StageType.SINGLE_ELIM, start, 3, listOf(1, 3, 5), daysBetween = 1))
            // Groups of up to four (three match days); two of each go on to a bracket without byes.
            else listOf(Stage("Groups", StageType.GROUPS, start, 3, listOf(0, 1, 2, 3, 4, 5, 6), groups, 2, 1), Stage("Playoffs", StageType.SINGLE_ELIM, start + 7, 3, listOf(1, 3, 5), daysBetween = 1))
        val c = Season.mk(w, t, season, "${t.short} $cont Amateur Finals $season", "${t.short} ${CONT_SHORT[cont]} AF", CompTier.CHALLENGER, null, listOf("amfinals:$titleId:$cont"), stages, 25_000.0, 9, emptyList(), key = "$titleId$FINALS_KEY$cont")
        c.circuit = Circuits.AMATEUR; c.elig = "amateur"; c.realName = true; c.rules = "amateur-preset"; c.plannedTeams = n
    }

    /** The clubs in a continent's finals that are played for real, as full teams: the scenes that did best internationally first. */
    internal fun finalists(w: World, titleId: String, season: Int, cont: String): List<Pair<Int, String>> =
        champions(w, titleId, season, cont).sortedByDescending { (si, ci) -> w.amScenes[si].prestige + strength(w, w.amScenes[si], ci) * 0.01 }
            .mapNotNull { (si, ci) -> clubTeam(w, si, ci)?.let { it.id to "champion of the ${name(w, w.amScenes[si])}" } }

    /** The World Amateur Finals of a season (a full event: groups of three, then a best-of-three bracket). */
    fun plan(w: World, titleId: String, season: Int) {
        val key = "$titleId:amworld"
        if (w.comps.any { it.season == season && it.defKey == key }) return
        val start = worldDay(season)
        if (start < w.day + 3) return
        val t = Catalogue.get(titleId)
        val stages = listOf(Stage("Groups", StageType.GROUPS, start, 1, listOf(1, 3, 5), 4, 2, 1),
            Stage("Playoffs", StageType.SINGLE_ELIM, start + 9, 3, listOf(1, 3, 5), 0, 0, 1))
        val c = Season.mk(w, t, season, "${t.short} World Amateur Finals $season", "${t.short} WAF", CompTier.CHALLENGER, null, listOf("amworld:$titleId"), stages, 40_000.0, 10, emptyList(), key = key)
        c.circuit = Circuits.AMATEUR; c.elig = "amateur"; c.realName = true; c.rules = "amateur-preset"; c.plannedTeams = 12
    }

    /** The teams that qualified for a season's World Amateur Finals (null until the continental finals are played). */
    fun worldEntrants(w: World, titleId: String, season: Int): List<Int>? =
        w.amFinals["$titleId|$season|world"]?.split(',')?.mapNotNull { it.toIntOrNull() }

    // ------------------------------------------------------------------ full players and teams when needed

    /** The prospect as a full player (made once; registered with its amateur club, which is not a contract). */
    fun materialize(w: World, ti: Prospects, i: Int, ctx: GenCtx? = null): Player? {
        val pid = ti.pid[i]
        if (pid >= 0) return w.players[pid]
        if (pid == -2) return null
        val s = w.amScenes[ti.scene[i]]
        val t = Catalogue.get(ti.titleId)
        val (first, last, handle0) = person(w, ti, i)
        val c = ctx ?: GenCtx(w, Rng.derive(w.seed, "am-make", ti.titleId, ti.seed[i])).also { g -> for (p in w.players) g.handles.add(p.handle.lowercase()) }
        val age = Dates.ageAt(ti.birth[i], w.day).coerceIn(14, 40)
        val p = PlayerGen.generate(c, ti.titleId, t.lineup[ti.role[i].coerceIn(0, t.lineup.size - 1)], s.country, age, ti.ca[i].toDouble())
        p.first = first; p.last = last
        val handle = dev.uem.em.data.NameBank.variant(Rng.derive(w.seed, "am-variant", ti.titleId, ti.seed[i]), handle0) { it in c.handles && it != p.handle.lowercase() }
        p.handle = handle; c.handles.add(handle.lowercase())
        p.birth = ti.birth[i]
        p.pa = maxOf(p.ca, ti.pa[i].toDouble())
        p.amateur = true; p.salary = 0.0; p.contractEnd = 0; p.realSrc = "generated amateur (${leagueName(s)})"
        p.amSeed = ti.seed[i]
        ti.pid[i] = p.id
        for (k in s.winners.indices) if (s.winners[k] == ti.seed[i]) s.winners[k] = -p.id - 1L
        for (e in s.cups) for (k in e.five.indices) if (e.five[k] == ti.seed[i]) e.five[k] = -p.id - 1L
        return p
    }

    /** What a made-up club's crest and colours follow from, the same with or without a record (see Org.mark). */
    internal fun mark(titleId: String, si: Int, ci: Int): Int = ("$titleId|$si|$ci".hashCode() * 0x9E3779B1.toInt()).let { if (it == 0) 1 else it }

    /**
     * A club's team record without a full team (its page: league, players, coach, seasons). A made-up club gets one the first
     * time its page is opened.
     */
    fun clubRecord(w: World, si: Int, ci: Int): Team {
        val s = w.amScenes[si]
        val club = s.clubs[ci]
        w.teams.getOrNull(if (club.teamId >= 0) club.teamId else club.past)?.let { return it }
        val t = Catalogue.get(s.titleId)
        val c = GameData.countries.getValue(s.country)
        // Careers from before 23 Dec 2026 may have two amateur clubs of one name in different countries: the second to become a team adds its country.
        if (w.teams.any { it.titleId == s.titleId && it.name.equals(club.name, true) }) club.name = "${club.name} ${s.country}"
        val rng = Rng.derive(w.seed, "am-record", si, ci)
        val org = Org(w.orgs.size, club.name, club.short, c.code, c.region, rep = 6.0, fans = club.fans, balance = club.cash)
        org.mark = mark(s.titleId, si, ci)
        w.orgs.add(org)
        val team = Team(w.teams.size, org.id, t.id, club.name, club.short, c.region, style = rng.pick(t.styles), elo = 1450.0, active = false, country = c.code,
            dataNote = "Fictional amateur club of ${GameData.countryInText(c.code)} (unsigned players)")
        w.teams.add(team); org.teams.add(team.id)
        club.past = team.id
        return team
    }

    /** A club as a full team (kind "country", like the community clubs): its prospects become players on its roster. */
    fun clubTeam(w: World, si: Int, ci: Int): Team? {
        val s = w.amScenes[si]
        val club = s.clubs[ci]
        if (club.teamId >= 0) return w.teams.getOrNull(club.teamId)
        val t = Catalogue.get(s.titleId)
        val rng = Rng.derive(w.seed, "am-club", si, ci)
        val team = clubRecord(w, si, ci)
        // (Its record plays professionally: the club leaves the league when the next season is drawn.)
        if (team.active) return null
        // Its organisation has the club's supporters and money (unless it has a team in another game).
        val org = w.orgs[team.orgId]
        if (org.teams.none { w.teams[it].active }) { org.fans = club.fans; org.balance = club.cash }
        PastTeams.wake(w, team, Circuits.COUNTRY, rng)
        club.teamId = team.id
        val pool = pool(w, s.titleId)
        val ctx = GenCtx(w, rng).also { g -> for (p in w.players) g.handles.add(p.handle.lowercase()) }
        // One development club each: a player another club registered since the weekly check stays there.
        val elsewhere = registered(w)
        for (i in club.roster) {
            val p = materialize(w, pool, i, ctx) ?: continue
            // The team holds the roster from now on (registrations, not contracts).
            pool.club[i] = -1
            if (p.retired || p.teamId >= 0 || p.titleId != s.titleId || p.id in elsewhere || team.roster.size >= t.teamSize + 1) continue
            team.roster.add(p.id)
            p.career.add(CareerEntry(w.season, w.day, team.id, Circuits.COUNTRY))
        }
        club.roster = IntArray(0)
        team.lineup = Lineups.auto(w, team)
        coachRecord(w, si, ci, team)
        return team
    }

    /**
     * The best club of the amateur leagues in a lower league's countries, as a full team that leaves its amateur league (which
     * keeps at least [LEAST] clubs, see [enroll]): for a free place in a professional league whose region has no club in the
     * amateur circuit (a season's champion went up and nobody came down to it).
     */
    fun riser(w: World, l: League): Team? {
        val regs = GameData.expand(l.region)
        val near = scenes(w, l.titleId).filter { si -> w.amScenes[si].let { it.status == AmScene.AMATEUR && (l.isHome(it.country) || GameData.regionOf(it.country) in regs) } }
        // (The league's own countries first: not those with a league of their own on its level.)
        val mine = near.filter { Circuits.takes(w, l, w.amScenes[it].country) }.ifEmpty { near }
        val (si, ci) = mine.flatMap { si -> active(w.amScenes[si]).filter { ci -> w.amScenes[si].clubs[ci].let { it.teamId < 0 && w.teams.getOrNull(it.past)?.active != true } }.map { si to it } }
            .maxByOrNull { (si, ci) -> strength(w, w.amScenes[si], ci) } ?: return null
        return clubTeam(w, si, ci)
    }

    /**
     * Before a game's national squads are named: each nation's best amateur in a position becomes a full player when
     * nobody of the nation plays the position or the amateur is clearly better than the nation's best there (small nations get
     * call-ups from their amateur leagues instead of the same few players every time).
     */
    fun forNations(w: World, titleId: String, nats: Set<String>) {
        if (w.amScenes.isEmpty()) return
        val t = Catalogue.get(titleId)
        val pool = pool(w, titleId)
        var ctx: GenCtx? = null
        // The nation's best player in each position (any club or none).
        val best = HashMap<String, Double>()
        for (p in w.players) if (p.titleId == titleId && !p.retired && p.nat in nats) best.merge("${p.nat}|${p.mainRole}", p.ca) { a, b -> maxOf(a, b) }
        val sceneOf = HashMap<Int, String>()
        for (nat in nats) scene(w, titleId, nat).takeIf { it >= 0 }?.let { sceneOf[it] = nat }
        if (sceneOf.isEmpty()) return
        // Each nation's best eligible amateur in each position (one pass over the game's prospects).
        val top = HashMap<String, Int>()
        for (i in 0 until pool.size) {
            if (pool.pid[i] != -1) continue
            val nat = sceneOf[pool.scene[i]] ?: continue
            if (Dates.ageAt(pool.birth[i], w.day) < t.minAge) continue
            val key = "$nat|${pool.role[i]}"
            val cur = top[key]
            if (cur == null || pool.ca[i] > pool.ca[cur]) top[key] = i
        }
        for ((key, i) in top) {
            val nat = key.substringBefore('|')
            val role = t.lineup.getOrNull(pool.role[i]) ?: continue
            val have = best["$nat|$role"]
            // Called up only when nobody plays the position or the amateur is better than the nation's best there.
            // (Clearly better: with one point 1,400 amateurs a year became full players for one call-up, two in five of all newcomers.)
            if (have != null && pool.ca[i] <= have + 4.0) continue
            val g = ctx ?: GenCtx(w, Rng.derive(w.seed, "am-callups", titleId, w.day)).also { c -> for (p in w.players) c.handles.add(p.handle.lowercase()); ctx = c }
            materialize(w, pool, i, g)?.career?.add(CareerEntry(w.season, w.day, -1, "amateur (national call-up)"))
        }
    }

    /** At the start of a season, each game's most promising amateurs (young with high potential, or already good) become full players. */
    fun showcase(w: World) = showcaseParts(w).runAll()

    /** [showcase] in parts (see [Pace]): game by game. */
    fun showcaseParts(w: World): Sequence<Unit> = sequence {
        val pace = Pace()
        for (id in w.titles) {
            if (pace.due()) { yield(Unit); pace.go() }
            val pool = pool(w, id)
            val idx = (0 until pool.size).filter { pool.pid[it] == -1 }
                .sortedByDescending { i -> val age = Dates.ageAt(pool.birth[i], w.day); maxOf(pool.ca[i].toDouble(), pool.pa[i] - maxOf(0, age - 18) * 2.0) }.take(20)
            if (idx.isEmpty()) continue
            val ctx = GenCtx(w, Rng.derive(w.seed, "am-showcase", id, w.season)).also { c -> for (p in w.players) c.handles.add(p.handle.lowercase()) }
            for (i in idx) materialize(w, pool, i, ctx)
        }
    }

    /**
     * A player of a national league's club signed for a club of yours: the club finds somebody new for the position the same day
     * (a prospect between clubs, else a newcomer), so nobody's league gets easier because you took its players.
     */
    internal fun replace(w: World, p: Player) {
        val pool = w.prospects.firstOrNull { it.titleId == p.titleId } ?: return
        for (i in 0 until pool.size) {
            if (pool.pid[i] != p.id || pool.club[i] < 0) continue
            val si = pool.scene[i]; val ci = pool.club[i]
            val s = w.amScenes[si]
            val club = s.clubs.getOrNull(ci) ?: return
            club.roster = club.roster.filter { it != i }.toIntArray()
            pool.club[i] = -1
            if (club.folded != 0 || club.teamId >= 0) return
            val rng = Rng.derive(w.seed, "am-replace", p.id, w.day)
            val spare = (0 until pool.size).filter { pool.pid[it] == -1 && pool.club[it] < 0 && pool.scene[it] == si && pool.role[it] == pool.role[i] }.maxByOrNull { pool.ca[it] }
            val new = spare ?: newProspect(w, s, si, ci, pool.role[i], pool, rng, rng.int(16, 21))
            pool.club[new] = ci
            club.roster = club.roster + new
            return
        }
    }

    /** Everyone registered with a development club that is a full team (community, amateur, university, Game Changers). */
    private fun registered(w: World): Set<Int> = w.teams.filter { it.active && it.kind.isNotEmpty() && it.nationalOf.isEmpty() }.flatMapTo(HashSet()) { it.roster }

    /** Full players who signed for a club, joined another development club, play another game now or retired leave their amateur club's roster, and clubs left without a line-up find others. */
    private fun sync(w: World) {
        val elsewhere = registered(w)
        for (pool in w.prospects) for (i in 0 until pool.size) {
            val pid = pool.pid[i]
            if (pid < 0 || pool.club[i] < 0) continue
            val p = w.players[pid]
            if (p.retired || p.teamId >= 0 || p.titleId != pool.titleId || pid in elsewhere) {
                val s = w.amScenes[pool.scene[i]]
                s.clubs.getOrNull(pool.club[i])?.let { c -> c.roster = c.roster.filter { it != i }.toIntArray() }
                pool.club[i] = -1
            }
        }
        refill(w)
    }

    /**
     * During the year a club with fewer players than a line-up has positions signs others: the missing positions first, a prospect
     * between clubs before a newcomer. (At the season's end all go back to six.)
     */
    private fun refill(w: World) {
        for (id in w.titles) {
            val size = Catalogue.get(id).lineup.size
            val short = ArrayList<Pair<Int, Int>>()
            for ((si, s) in w.amScenes.withIndex()) if (s.titleId == id && s.status == AmScene.AMATEUR)
                for ((ci, c) in s.clubs.withIndex()) if (c.folded == 0 && c.teamId < 0 && c.roster.size < size) short.add(si to ci)
            if (short.isEmpty()) continue
            val pool = pool(w, id)
            val scenes = short.mapTo(HashSet()) { it.first }
            val free = (0 until pool.size).filter { pool.pid[it] == -1 && pool.club[it] < 0 && pool.scene[it] in scenes }.toMutableList()
            for ((si, ci) in short) {
                val s = w.amScenes[si]; val club = s.clubs[ci]
                val rng = Rng.derive(w.seed, "am-refill", id, si, ci, w.day)
                while (club.roster.size < size) {
                    val role = (0 until size).firstOrNull { r -> club.roster.none { pool.role[it] == r } } ?: rng.int(0, size - 1)
                    val spare = free.filter { pool.scene[it] == si && pool.role[it] == role }.maxByOrNull { pool.ca[it] }?.also { free.remove(it) }
                    val new = spare ?: newProspect(w, s, si, ci, role, pool, rng, rng.int(16, 21))
                    pool.club[new] = ci
                    club.roster = club.roster + new
                }
            }
        }
    }

    // ------------------------------------------------------------------ season end: growth, clubs, status

    /** Score 0–100: popularity (with this season's audience), economy, size, international amateur results, fans, money. */
    fun score(w: World, s: AmScene): Double {
        val c = GameData.countries[s.country] ?: return 0.0
        val t = Catalogue.get(s.titleId)
        val pop = (if (t.isMoba) c.moba else c.shooter) * Audience.index(w, s.titleId, s.country) / 100.0
        val econ = GameData.regions[c.region]?.economy ?: 0.3
        val size = c.weight / 10.0
        // The ten biggest clubs, professional ones of the league it became included (a country with a hundred small clubs is no richer).
        val pros = proLeague(w, s)?.teamIds.orEmpty().map { w.orgs[w.teams[it].orgId] }
        val act = active(s).map { s.clubs[it] }
        val crowd = clamp(ln(1 + (act.map { fans(w, it) } + pros.map { it.fans }).sortedDescending().take(10).sum()) / ln(1 + 400_000.0), 0.0, 1.0)
        val cash = clamp(ln(1 + (act.map { money(w, it) } + pros.map { it.balance }).map { maxOf(0.0, it) }.sortedDescending().take(10).sum()) / ln(1 + 3_000_000.0), 0.0, 1.0)
        val pres = clamp(s.prestige / 12.0, 0.0, 1.0)
        return clamp(100 * (0.30 * pop + 0.18 * econ + 0.18 * size + 0.14 * pres + 0.12 * crowd + 0.08 * cash), 0.0, 100.0)
    }

    /**
     * The season's end (before the new season): prospects grow, age and stop playing; clubs refill their rosters, fold
     * when money runs out (keeping five), real teams of the past that folded get going again now and then, and new clubs are
     * founded where the scene grows; each scene's score and its run above or below the thresholds are updated. (The new
     * season's divisions are drawn later, see [enroll].)
     */
    fun seasonEnd(w: World) = seasonEndParts(w).runAll()

    /** [seasonEnd] in parts (see [Pace]): the prospects some thousands at a time, then scene by scene. */
    fun seasonEndParts(w: World): Sequence<Unit> = sequence {
        if (w.amScenes.isEmpty()) return@sequence
        val pace = Pace()
        settle(w)
        val rng = Rng.derive(w.seed, "am-season", w.season)
        for (pool in w.prospects) for (i in 0 until pool.size) {
            if (i and 1023 == 0 && pace.due()) { yield(Unit); pace.go() }
            if (pool.pid[i] != -1) continue
            val age = Dates.ageAt(pool.birth[i], w.day)
            var ca = pool.ca[i].toDouble(); var pa = pool.pa[i].toDouble()
            ca += when {
                age <= 20 -> maxOf(0.0, pa - ca) * rng.float(0.15, 0.4) + rng.normal(0.0, 1.5)
                age <= 24 -> maxOf(0.0, pa - ca) * rng.float(0.05, 0.25) + rng.normal(0.0, 1.5)
                age <= 27 -> rng.normal(-0.4, 1.5)
                else -> -rng.float(0.5, 2.5)
            }
            pa = maxOf(ca, pa + rng.normal(0.0, 1.2))
            pool.ca[i] = clamp(ca, 15.0, 90.0).toFloat(); pool.pa[i] = clamp(pa, ca, 95.0).toFloat()
            // Stop playing: age, a low level for their age, or life.
            if (age >= 29 || (age >= 24 && ca < 36 && rng.chance(0.5)) || rng.chance(0.04)) {
                pool.pid[i] = -2
                val s = w.amScenes[pool.scene[i]]
                s.clubs.getOrNull(pool.club[i])?.let { c -> c.roster = c.roster.filter { it != i }.toIntArray() }
                pool.club[i] = -1
            }
        }
        // Prospects between clubs (their club folded), by scene: clubs needing players sign them first.
        val free = HashMap<String, MutableList<Int>>()
        for (pool in w.prospects) for (i in 0 until pool.size) if (pool.pid[i] == -1 && pool.club[i] < 0) free.getOrPut("${pool.titleId}|${pool.scene[i]}") { ArrayList() }.add(i)
        val taken = HashMap<String, HashSet<String>>()
        // No scene turns professional or amateur meanwhile: a game's bar stays where it is.
        val bars = w.titles.associateWith { proScore(w, it) }
        for (si in w.amScenes.indices) {
            val s = w.amScenes[si]
            if (pace.due()) { yield(Unit); pace.go() }
            if (s.status != AmScene.AMATEUR) { s.score = score(w, s); review(w, si, bars.getValue(s.titleId)); continue }
            val t = Catalogue.get(s.titleId)
            val pool = pool(w, s.titleId)
            val spare = free["${s.titleId}|$si"]
            val econ = economy(s)
            for (ci in active(s)) {
                val club = s.clubs[ci]
                if (club.teamId >= 0) continue
                club.cash += club.fans * 6 * econ - 9_000 * econ + rng.normal(0.0, 2_000.0)
                club.fans = maxOf(20.0, club.fans * (0.95 + 0.1 * Audience.index(w, s.titleId, s.country) / 1.1))
                // Coaches come and go.
                val coach = w.staff.getOrNull(club.coachId)
                val left = coach != null && (coach.retired || coach.teamId != club.past)
                if (left || rng.chance(0.15)) {
                    if (coach != null && !left) Staffing.release(w, coach, "left the club", severance = false)
                    club.coachSince = w.season + 1; club.coachId = -1
                }
                // Refill to six: the missing positions first.
                val have = club.roster.map { pool.role[it] }.toMutableList()
                val ids = club.roster.toMutableList()
                while (ids.size < ROSTER) {
                    val missing = t.lineup.indices.firstOrNull { it !in have } ?: rng.int(0, t.lineup.size - 1)
                    val old = spare?.filter { pool.role[it] == missing }?.maxByOrNull { pool.ca[it] }
                    if (old != null) { spare?.remove(old); pool.club[old] = ci; ids.add(old) }
                    else ids.add(newProspect(w, s, si, ci, missing, pool, rng, rng.int(15, 18)))
                    have.add(missing)
                }
                club.roster = ids.toIntArray()
            }
            // Clubs fold when the money runs out (a league keeps five).
            val gone = ArrayList<AmClub>()
            var left = active(s).size
            for (ci in active(s).sortedBy { s.clubs[it].cash }) {
                if (left <= LEAST) break
                val club = s.clubs[ci]
                if (club.cash >= 0 || club.teamId >= 0) continue
                w.staff.getOrNull(club.coachId)?.let { if (it.teamId == club.past) Staffing.release(w, it, "club folded", severance = false) }
                leave(s, ci, pool, w.season)
                club.coachSince = 0; club.coachId = -1
                gone.add(club); left--
            }
            if (gone.size == 1) gone[0].let { club -> w.news.add(News(w.day, "${club.name} fold", "${club.name} leave the ${name(w, s)} after ${dev.uem.em.core.counted(w.season - club.founded + 1, "season")}: the money ran out.", ids(club))) }
            else if (gone.isNotEmpty()) w.news.add(News(w.day, "${gone.size} clubs leave the ${name(w, s)}", "The money ran out for ${gone.joinToString(", ") { it.name }}.", gone.flatMap { ids(it) }.take(8)))
            // A real team of the past that folded can start again after a season or more; made-up clubs join while the scene can carry more.
            val back = ArrayList<AmClub>()
            for (ci in s.clubs.indices) {
                val club = s.clubs[ci]
                val team = w.teams.getOrNull(club.past) ?: continue
                if (club.folded == 0 || club.folded >= w.season || club.teamId >= 0 || !PastTeams.asleep(team) || w.isUserTeam(team.id) || !rng.chance(0.2)) continue
                val e = PastTeams.find(team) ?: continue
                club.folded = 0
                club.fans = maxOf(club.fans, PastTeams.fans(e, rng) * 0.8); club.cash = rng.float(8_000.0, 30_000.0) * econ * 2
                club.coachSince = w.season + 1
                club.roster = six(w, s, si, ci, t, pool, rng, start = true)
                back.add(club)
            }
            if (back.isNotEmpty()) w.news.add(News(w.day, "${back[0].name}${if (back.size > 1) " and ${dev.uem.em.core.counted(back.size - 1, "other club")}" else ""} ${if (back.size > 1) "are" else "is"} back in the ${name(w, s)}",
                "${back.joinToString(", ") { it.name }} ${if (back.size > 1) "start" else "starts"} again in ${w.season + 1} with new players.", back.flatMap { ids(it) }.take(8)))
            val cap = clubsFor(w, t, s.country)
            if (active(s).size < cap && rng.chance(0.35)) {
                val ci = newClub(w, s, si, t, pool, rng, w.season + 1, start = false, taken.getOrPut(s.titleId) { names(w, s.titleId) })
                w.news.add(News(w.day, "${s.clubs[ci].name} join the ${name(w, s)}", "A new club for ${w.season + 1}: the ${t.short} scene in ${GameData.countryInText(s.country)} keeps growing."))
            }
            s.prestige *= 0.8
            s.score = score(w, s)
            review(w, si, bars.getValue(s.titleId))
        }
        if (pace.due()) { yield(Unit); pace.go() }
        compact(w)
    }

    /**
     * The full teams made for the finals go on as amateur clubs without one: the players keep their records and stay on the
     * club's roster, the team keeps its page. Only the [Circuits.COMMUNITY] best community clubs of a country no league covers
     * stay full teams, for the next Continental Amateur Circuit (and any club you manage or follow). Before 23 Dec 2026 every
     * finalist stayed a full team for ever, up to 84 more each season.
     */
    private fun settle(w: World) {
        for (id in w.titles) {
            val t = Catalogue.get(id)
            val pool = pool(w, id)
            val open = Circuits.uncovered(w, id).mapTo(HashSet()) { it.code }
            for (si in scenes(w, id)) {
                val s = w.amScenes[si]
                val full = active(s).filter { ci -> w.teams.getOrNull(s.clubs[ci].teamId)?.let { it.active && it.kind == Circuits.COUNTRY } == true }.sortedByDescending { w.teams[s.clubs[it].teamId].elo }
                for (ci in full.drop(if (s.country in open) Circuits.COMMUNITY else 0)) {
                    val club = s.clubs[ci]
                    val team = w.teams[club.teamId]
                    if (w.isUserTeam(team.id) || team.id in w.followed) continue
                    club.fans = fans(w, club); club.cash = money(w, club)
                    club.roster = team.roster.map { w.players[it] }.filter { !it.retired && it.teamId < 0 }.map { p ->
                        pool.add(p.amSeed, p.birth, t.lineup.indexOf(p.mainRole).coerceAtLeast(0), p.ca.toFloat(), p.pa.toFloat(), si, ci).also { pool.pid[it] = p.id }
                    }.toIntArray()
                    val coach = Staffing.members(w, team).firstOrNull { it.role == "head-coach" }
                    if (coach != null && coach.id != club.coachId) { club.coachId = coach.id; club.coachSince = Dates.year(coach.joinedDay) }
                    team.roster.clear(); team.lineup = Lineups.auto(w, team)
                    team.active = false; team.kind = ""
                    club.past = team.id; club.teamId = -1
                }
            }
        }
    }

    /** A club's team page, for a news item's link. */
    private fun ids(c: AmClub): List<Int> = listOf(if (c.teamId >= 0) c.teamId else c.past).filter { it >= 0 }

    /**
     * The packed pools keep only prospects who still play as amateurs (and full players still registered with an amateur
     * club): the others leave (a full player lives on in World.players). Club rosters are renumbered.
     */
    private fun compact(w: World) {
        for (pool in w.prospects) {
            val n = pool.size
            val map = IntArray(n) { -1 }
            var k = 0
            for (i in 0 until n) if (pool.pid[i] == -1 || (pool.pid[i] >= 0 && pool.club[i] >= 0)) map[i] = k++
            if (k == n && pool.seed.size == n) continue
            val seed = LongArray(k); val birth = IntArray(k); val role = IntArray(k); val ca = FloatArray(k); val pa = FloatArray(k)
            val scene = IntArray(k); val club = IntArray(k); val pid = IntArray(k)
            for (i in 0 until n) {
                val j = map[i]
                if (j < 0) continue
                seed[j] = pool.seed[i]; birth[j] = pool.birth[i]; role[j] = pool.role[i]; ca[j] = pool.ca[i]; pa[j] = pool.pa[i]
                scene[j] = pool.scene[i]; club[j] = pool.club[i]; pid[j] = pool.pid[i]
            }
            pool.seed = seed; pool.birth = birth; pool.role = role; pool.ca = ca; pool.pa = pa; pool.scene = scene; pool.club = club; pool.pid = pid
            pool.size = k
            for (s in w.amScenes) if (s.titleId == pool.titleId) for (c in s.clubs) if (c.roster.isNotEmpty()) c.roster = c.roster.map { map.getOrElse(it) { -1 } }.filter { it >= 0 }.toIntArray()
        }
    }

    /** The run above (no professional league) or below (with one) the thresholds; a change takes effect next season. */
    private fun review(w: World, si: Int, bar: Double) {
        val s = w.amScenes[si]
        if (s.leagueId < 0) {
            s.streak = if (s.score >= bar && canTurnPro(w, s)) s.streak + 1 else 0
        } else {
            val l = proLeague(w, s)
            s.streak = if (s.score < AMATEUR_SCORE && l != null && l.teamIds.none { w.isUserTeam(it) }) s.streak + 1 else 0
        }
    }

    private fun canTurnPro(w: World, s: AmScene): Boolean = active(s).size >= 6 && s.country in GameData.countries && ownLeague(w, s) == null

    /**
     * The professional league a country already has as its own, which leaves its amateur league nothing to turn: one with the country's name
     * (France and the LFL), or its region's when the country is most of that region (Korea and the LCK, the United States and the LCS).
     * Only the other countries of a region can get a national league from their amateurs.
     */
    internal fun ownLeague(w: World, s: AmScene): League? {
        val c = GameData.countries[s.country] ?: return null
        val open = w.leagues.filter { it.titleId == s.titleId && it.until == 0 }
        open.filter { it.country == s.country }.minByOrNull { it.tier + if (it.academy) 100 else 0 }?.let { return it }
        val mates = GameData.countries.values.filter { it.region == c.region && it.code !in UNINHABITED }
        val dominant = mates.size <= 1 || c.weight * 2 >= mates.sumOf { it.weight }
        return if (dominant) open.filter { !it.academy && it.region == c.region }.minByOrNull { it.tier } else null
    }

    /**
     * The new season's status changes (before its calendar is drawn): scenes two seasons at [PRO_SCORE] turn
     * professional, professional leagues made this way two seasons under [AMATEUR_SCORE] become amateur again.
     */
    fun reform(w: World) {
        if (w.amScenes.isEmpty()) return
        for ((si, s) in w.amScenes.withIndex()) if (s.leagueId >= 0 && s.streak >= 2) { turnAmateur(w, si); s.streak = 0 }
        // One new professional league per game at a time, and three seasons before the next (the strongest candidate; the
        // others keep their run): the market has to carry the last one first.
        for (id in w.titles) {
            if (dev.uem.em.comp.Formats.of(w, id).log.any { it.kind == "pro" && w.season - (it.season + 1) < PRO_GAP }) continue
            val si = scenes(w, id).filter { w.amScenes[it].leagueId < 0 && w.amScenes[it].status == AmScene.AMATEUR && w.amScenes[it].streak >= 2 && w.amScenes[it].score >= proScore(w, id) && canTurnPro(w, w.amScenes[it]) }
                .maxByOrNull { w.amScenes[it].score } ?: continue
            turnPro(w, si)
            w.amScenes[si].streak = 0
        }
    }

    private val EVOLVING = setOf("lol", "mlbb", "hok", "wildrift")

    private fun turnPro(w: World, si: Int) {
        val s = w.amScenes[si]
        val t = Catalogue.get(s.titleId)
        val c = GameData.countries[s.country] ?: return
        val tier1 = w.leagues.filter { it.titleId == s.titleId && it.tier == 1 && it.until == 0 && !it.academy }
        // The top league covering the country, or the one above the second-tier league of its region (Latin America North's
        // Liga Regional Norte plays under the LCS).
        val covering = tier1.firstOrNull { it.region == c.region || c.region in GameData.expand(it.region) }
            ?: w.leagues.firstOrNull { it.titleId == s.titleId && it.tier == 2 && it.until == 0 && !it.academy && it.upperId >= 0 && (it.region == c.region || c.region in GameData.expand(it.region)) }?.let { l -> tier1.firstOrNull { it.id == l.upperId } }
        val host = covering ?: if (s.titleId in EVOLVING) null else tier1.filter { GameData.regions[it.region]?.macro == GameData.regions[c.region]?.macro }
            .maxByOrNull { Season.leagueStrength(it) } ?: tier1.maxByOrNull { Season.leagueStrength(it) }
        val was = name(w, s)
        val league = League(w.leagues.size, s.titleId, c.region, if (host == null) 1 else 2, "${c.name} ${t.short} League", "${s.country} ${t.short}",
            upperId = host?.id ?: -1, since = w.season, country = s.country)
        w.leagues.add(league)
        // (A club you run goes along with its scene.)
        val best = standingsAllTime(s)
        val yours = best.filter { s.clubs[it].teamId.let { id -> id >= 0 && w.isUserTeam(id) } }
        val clubs = (yours + best.filter { it !in yours }).take(8).sortedBy { best.indexOf(it) }
        // Enough clubs besides the eight: they keep playing the country's amateur league, below the professional one.
        val goesOn = active(s).size - clubs.size >= LEAST
        var circuit = false
        for (ci in clubs) {
            val team = clubTeam(w, si, ci) ?: continue
            if (team.kind == Circuits.AMATEUR) circuit = true
            team.kind = ""
            team.dataNote = (PastTeams.find(team)?.let { PastTeams.note(it) + ". " } ?: "") + "Founding club of the ${league.name} (${w.season})"
            if (goesOn) s.clubs[ci].folded = w.season - 1
            Season.moveTeam(w, team, league)
            // The league's founding backing: enough for a first season of contracts.
            Economy.ledger(w, w.orgs[team.orgId], "expansion", t.baseSalary * t.teamSize * 2.0, "Founding backing: ${team.name} (${league.name})")
            // (Somebody who retired or agreed with another club at New Year is not signed.)
            team.roster.removeAll { w.players[it].let { p -> p.retired || p.titleId != team.titleId || (p.teamId < 0 && p.preContractTeam >= 0 && p.preContractTeam != team.id) } }
            for (pid in team.roster) { val p = w.players[pid]; if (p.teamId < 0 && !p.retired) { p.teamId = team.id; p.amateur = false; p.contractEnd = w.season + 1; p.salary = Economy.expectedSalary(p, region = team.region) * 0.35; Contracts.record(w, p, "signed (league turned professional)"); p.career.add(CareerEntry(w.season, w.day, team.id, "signed (league turned professional)")) } }
            team.lineup = Lineups.auto(w, team)
            if (w.isUserTeam(team.id)) AmateurJobs.wentUp(w, team, league, t.baseSalary * t.teamSize * 2.0)
        }
        // The amateur circuit that lost clubs to it gets others.
        if (circuit) Circuits.topUp(w, s.titleId)
        s.leagueId = league.id; s.since = w.season
        if (!goesOn) { s.status = AmScene.PRO; s.table = IntArray(s.clubs.size * 2); s.round = 0 }
        val tf = dev.uem.em.comp.Formats.of(w, s.titleId)
        // Only top leagues affect the format template. Both tiers contest the actual annual places.
        if (host == null) dev.uem.em.comp.Formats.joins(w, league)
        val where = if (host == null) "a top league competing for international places on its own coefficient" else "a professional league under ${host.name} with its own international coefficient and promotion to ${host.short}"
        tf.log.add(FormatChange(w.season - 1, w.day, "pro", "", "${league.short} turns professional", "$was → $where. Scene score ${"%.0f".format(s.score)} (popularity, audience, economy, size, amateur results, fans, money).",
            listOf(league.id), listOf(league.id), "${s.titleId}-${w.season}-pro-${league.id}", w.season, "effective"))
        w.news.add(News(w.day, "${whose(c.name)} ${t.short} scene turns professional", "From ${w.season}, the ${league.name} is $where: ${league.teamIds.size} clubs sign their players to contracts. " +
            "Its clubs leave the amateur competitions" + (if (goesOn) "; ${dev.uem.em.core.counted(active(s).size, "other club")} keep playing the ${name(w, s)}." else "."), league.teamIds.toList()))
    }

    /** All-time order of a scene's active clubs (titles, then fans). */
    internal fun standingsAllTime(s: AmScene): List<Int> = active(s).sortedWith(compareByDescending<Int> { s.clubs[it].titles }.thenByDescending { s.clubs[it].fans })

    private fun turnAmateur(w: World, si: Int) {
        val s = w.amScenes[si]
        val l = proLeague(w, s) ?: return
        val t = Catalogue.get(s.titleId)
        l.until = w.season - 1
        val tf = dev.uem.em.comp.Formats.of(w, s.titleId)
        // Its international places go to the best-ranked leagues with room (the events keep their size).
        for (key in dev.uem.em.comp.Formats.KEYS) {
            var give = tf.seeds.remove("$key:${l.id}") ?: 0
            for (lid in tf.rank) {
                if (give <= 0) break
                val o = w.leagues.getOrNull(lid)?.takeIf { it.id != l.id && it.until == 0 && it.tier == 1 } ?: continue
                val have = tf.seeds["$key:${o.id}"] ?: 0
                val room = dev.uem.em.comp.Formats.cap(key, o) - have
                if (room > 0) { val n = minOf(room, give); tf.seeds["$key:${o.id}"] = have + n; give -= n }
            }
        }
        tf.rank = tf.rank.filter { it != l.id }
        // Clubs that came down from the league above move to another league under it; the scene's own clubs become amateur.
        val other = w.leagues.firstOrNull { it.id != l.id && it.upperId == l.upperId && l.upperId >= 0 && it.tier == l.tier && it.until == 0 && !it.academy }
        for (tid in l.teamIds.toList()) {
            val team = w.teams[tid]
            if (other != null && s.clubs.none { it.teamId == tid } && home(w, team) != s.country) { Season.moveTeam(w, team, other); continue }
            l.teamIds.remove(tid); team.leagueId = -1; team.kind = Circuits.COUNTRY
            team.dataNote = (PastTeams.find(team)?.let { PastTeams.note(it) + ". " } ?: "") + "Amateur club again since ${w.season} (${l.name} folded)"
            for (pid in team.roster.toList()) { val p = w.players[pid]; if (p.teamId == team.id) { Contracts.ended(w, p, team.id, "released (league turned amateur)"); p.teamId = -1; p.contractEnd = 0; p.salary = 0.0; p.amateur = true; p.career.add(CareerEntry(w.season, w.day, -1, "released (league turned amateur)")) } }
            AmateurJobs.wentDown(w, team, l)
        }
        // (The clubs enter their country's amateur league when the season's divisions are drawn, see enroll.)
        s.status = AmScene.AMATEUR; s.leagueId = -1; s.since = w.season
        tf.log.add(FormatChange(w.season - 1, w.day, "amateur", "", "${l.short} becomes amateur", "Popularity, money and results no longer carry a professional league (scene score ${"%.0f".format(s.score)}): its clubs play the ${name(w, s)} again.",
            listOf(l.id), emptyList(), "${s.titleId}-${w.season}-amateur-${l.id}", w.season, "effective"))
        w.news.add(News(w.day, "${l.name} is amateur again", "From ${w.season}, the ${t.short} clubs of ${GameData.countryInText(s.country)} play the amateur league again; players' contracts end. The league's professional seasons stay in its history."))
    }
}
