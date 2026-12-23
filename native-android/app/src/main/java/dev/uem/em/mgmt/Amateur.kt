package dev.uem.em.mgmt

import dev.uem.em.comp.Season
import dev.uem.em.core.Dates
import dev.uem.em.core.Rng
import dev.uem.em.core.clamp
import dev.uem.em.data.Cities
import dev.uem.em.data.GameData
import dev.uem.em.gen.GenCtx
import dev.uem.em.gen.PlayerGen
import dev.uem.em.model.AmClub
import dev.uem.em.model.AmScene
import dev.uem.em.model.CareerEntry
import dev.uem.em.model.CompTier
import dev.uem.em.model.FormatChange
import dev.uem.em.model.League
import dev.uem.em.model.News
import dev.uem.em.model.Org
import dev.uem.em.model.Player
import dev.uem.em.model.Prospects
import dev.uem.em.model.Stage
import dev.uem.em.model.StageType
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
 * Memory: about 240 countries × 7 games. Clubs and players live in packed arrays (a few bytes per player, see
 * [Prospects]) and play as league tables. A prospect becomes a full [Player] only when the wider game needs one: a
 * national call-up ([forNations]), the season's most promising amateurs ([showcase]), a club's World Amateur Finals
 * or its league turning professional. From then on the player keeps one identity.
 *
 * A scene turns professional when its score (the game's popularity in the country and its audience this season, the
 * economy, the country's size, international amateur results, its clubs' fans and money) stays at [PRO_SCORE] or more for
 * two seasons: a top league with its own international places where no league covers the country (League of Legends,
 * Mobile Legends, Honor of Kings, Wild Rift), else a national league under the region's top league. A professional
 * league made this way whose score stays under [AMATEUR_SCORE] for two seasons becomes amateur again. Both are news,
 * social posts and rule changes.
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
    private val WORDS = listOf("Phoenix", "Titans", "Wolves", "Falcons", "Dragons", "Vipers", "Storm", "Eclipse", "Nova", "Apex", "Zenith", "Rogues",
        "Valor", "Spectres", "Raptors", "Comets", "Pulse", "Vortex", "Legion", "Knights", "Lions", "Tigers", "Panthers", "Hawks", "Owls", "Ravens",
        "Sharks", "Cobras", "Rhinos", "Bulls", "Stags", "Foxes", "Bears", "Eagles", "Griffins", "Krakens", "Hydras", "Golems", "Wardens", "Rangers",
        "Pioneers", "Voyagers", "Nomads", "Outlaws", "Rebels", "Saints", "Monarchs", "Dynasty", "Empire", "Republic", "Union", "Alliance",
        "Esports", "Gaming", "Collective", "Academy", "Club", "Society", "Crew", "Squad")
    private val CONT_SHORT = mapOf("Africa" to "AF", "Asia" to "AS", "Europe" to "EU", "North America" to "NA", "South America" to "SA", "Oceania" to "OC")
    val CONTINENTS = listOf("Africa", "Asia", "Europe", "North America", "South America", "Oceania")

    const val PRO_SCORE = 58.0
    /** Every scene of a game that is professional already raises the bar for the next one: sponsors and viewers are shared. */
    private const val PRO_STEP = 3.0
    /** Seasons between two scenes of one game turning professional. */
    private const val PRO_GAP = 3

    /** The score a game's scenes need to turn professional this season. */
    fun proScore(w: World, titleId: String): Double = PRO_SCORE + PRO_STEP * w.amScenes.count { it.titleId == titleId && it.status == AmScene.PRO }

    const val AMATEUR_SCORE = 34.0
    private const val ROSTER = 6

    // ------------------------------------------------------------------ lookups (also for the screens)

    fun pool(w: World, titleId: String): Prospects = w.prospects.firstOrNull { it.titleId == titleId } ?: Prospects(titleId).also { w.prospects.add(it) }

    fun scenes(w: World, titleId: String): List<Int> = w.amScenes.indices.filter { w.amScenes[it].titleId == titleId }

    fun scene(w: World, titleId: String, country: String): Int = w.amScenes.indexOfFirst { it.titleId == titleId && it.country == country }

    fun name(w: World, s: AmScene): String {
        val c = GameData.countries[s.country]?.name ?: s.country
        val t = Catalogue.get(s.titleId)
        return if (s.status == AmScene.PRO) w.leagues.getOrNull(s.leagueId)?.name ?: "$c ${t.short} League" else "$c ${t.short} Amateur League"
    }

    fun active(s: AmScene): List<Int> = s.clubs.indices.filter { s.clubs[it].folded == 0 }

    /** A prospect's name: "First Last" and the handle, the same every time it is shown and once it is a full player. */
    fun person(w: World, pool: Prospects, i: Int): Triple<String, String, String> {
        val pid = pool.pid[i]
        if (pid >= 0) w.players.getOrNull(pid)?.let { return Triple(it.first, it.last, it.handle) }
        val nat = w.amScenes[pool.scene[i]].country
        val rng = Rng.derive(w.seed, "am-person", pool.titleId, pool.seed[i])
        val (first, last) = GameData.personName(rng, nat)
        return Triple(first, last, GameData.makeHandle(rng, HashSet(), nat, first, last))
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

    // ------------------------------------------------------------------ setting up

    /** Every country's amateur league in every game (new worlds and older saves alike, once). */
    fun ensure(w: World) {
        if (w.amateurNat >= 1) return
        w.amateurNat = 1
        val rng = Rng.derive(w.seed, "amateur-scenes")
        for (id in w.titles) {
            val t = Catalogue.get(id)
            val pool = pool(w, id)
            val taken = names(w, id)
            for (c in GameData.countries.values.sortedBy { it.code }) {
                if (c.code in UNINHABITED || c.continent.isBlank() || c.continent == "Antarctica") continue
                val si = w.amScenes.size
                val s = AmScene(id, c.code)
                w.amScenes.add(s)
                // The country's community clubs (countries no league covers) are clubs of its league too.
                for (team in w.teams) if (team.titleId == id && team.active && team.kind == Circuits.COUNTRY && w.orgs[team.orgId].country == c.code) {
                    val o = w.orgs[team.orgId]
                    s.clubs.add(AmClub(team.name, team.short, o.fans, o.balance, w.season, teamId = team.id))
                }
                val n = maxOf(5, clubsFor(w, t, c.code)) - s.clubs.size
                repeat(maxOf(0, n)) { newClub(w, s, si, t, pool, rng, w.season, start = true, taken) }
                s.table = IntArray(s.clubs.size * 2)
                s.score = score(w, s)
            }
        }
        for (id in w.titles) plan(w, id, w.season)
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
        val econ = GameData.regions[GameData.countries[s.country]?.region ?: ""]?.economy ?: 0.3
        val club = AmClub(name, short, fans = rng.float(40.0, 900.0) * (1 + level(w, s) / 40), cash = rng.float(3_000.0, 30_000.0) * econ * 2, founded = season)
        s.clubs.add(club)
        val ci = s.clubs.size - 1
        val ids = ArrayList<Int>()
        for (k in 0 until ROSTER) {
            val role = if (k < t.lineup.size) k else rng.int(0, t.lineup.size - 1)
            ids.add(newProspect(w, s, si, ci, role, pool, rng, if (start) rng.int(16, 25) else rng.int(15, 18)))
        }
        club.roster = ids.toIntArray()
        if (s.table.size < s.clubs.size * 2) s.table = s.table.copyOf(s.clubs.size * 2)
        return ci
    }

    private fun newProspect(w: World, s: AmScene, si: Int, ci: Int, role: Int, pool: Prospects, rng: Rng, age: Int): Int {
        val lv = level(w, s)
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

    private fun leagueDays(season: Int) = Dates.day(season, 2, 1) to Dates.day(season, 6, 30)
    fun finalsDay(season: Int) = Dates.day(season, 7, 8)
    fun worldDay(season: Int) = Dates.day(season, 8, 20)

    /** One round each Monday from February to June; the tables close on 1 July; the continental finals on 8 July. */
    fun daily(w: World) {
        if (w.amScenes.isEmpty()) return
        val (from, to) = leagueDays(w.season)
        if (w.day in from..to && Dates.dow(w.day) == 1) for (si in w.amScenes.indices) round(w, si)
        if (w.day == to + 1) for (si in w.amScenes.indices) close(w, si)
        if (w.day == finalsDay(w.season)) for (id in w.titles) continental(w, id, w.season)
        // Full players who signed elsewhere or stopped playing leave their amateur club's roster.
        if (Dates.dow(w.day) == 0) sync(w)
    }

    /** Double round robin by the circle method: round r of 2(n−1). */
    private fun pairs(n: Int, r: Int): List<Pair<Int, Int>> {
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

    /** A best-of-three between two strengths: true when the first wins. */
    private fun bo3(rng: Rng, sa: Double, sb: Double): Pair<Boolean, String> {
        var a = 0; var b = 0
        while (a < 2 && b < 2) if (rng.chance(p(sa, sb))) a++ else b++
        return (a > b) to "$a-$b"
    }

    private fun round(w: World, si: Int) {
        val s = w.amScenes[si]
        if (s.status != AmScene.AMATEUR) return
        val act = active(s)
        if (act.size < 2) return
        val total = 2 * ((if (act.size % 2 == 0) act.size else act.size + 1) - 1)
        if (s.round >= total) return
        if (s.table.size < s.clubs.size * 2) s.table = s.table.copyOf(s.clubs.size * 2)
        val rng = Rng.derive(w.seed, "am-round", si, w.season, s.round)
        val str = act.associateWith { strength(w, s, it) }
        for ((x, y) in pairs(act.size, s.round)) {
            val a = act[x]; val b = act[y]
            val (aWins, _) = bo3(rng, str.getValue(a) + 0.8, str.getValue(b))
            val win = if (aWins) a else b; val lose = if (aWins) b else a
            s.table[win * 2]++; s.table[lose * 2 + 1]++
        }
        s.round++
    }

    /** The table as it stands: clubs best first (wins, then fewer losses, then strength). */
    fun standings(w: World, s: AmScene): List<Int> = active(s).sortedWith(compareByDescending<Int> { s.table.getOrElse(it * 2) { 0 } }
        .thenBy { s.table.getOrElse(it * 2 + 1) { 0 } }.thenByDescending { strength(w, s, it) })

    private fun close(w: World, si: Int) {
        val s = w.amScenes[si]
        if (s.status != AmScene.AMATEUR || s.round == 0) return
        val order = standings(w, s)
        val first = order.firstOrNull() ?: return
        s.past = s.past + intArrayOf(w.season, first, s.table.getOrElse(first * 2) { 0 }, s.table.getOrElse(first * 2 + 1) { 0 }, order.getOrElse(1) { -1 })
        s.clubs[first].titles++; s.clubs[first].fans *= 1.15; s.clubs[first].cash += 4_000.0
        for ((k, ci) in order.withIndex()) s.clubs[ci].fans *= 1.0 + (order.size - k) * 0.01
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
     * and runner-up go to the World Amateur Finals as full teams.
     */
    private fun continental(w: World, titleId: String, season: Int) {
        val world = ArrayList<Int>()
        for (cont in CONTINENTS) {
            val key = "$titleId|$season|$cont"
            if (key in w.amFinals) continue
            val entrants = scenes(w, titleId).filter { si -> w.amScenes[si].status == AmScene.AMATEUR && GameData.continentOf(w.amScenes[si].country) == cont }
                .mapNotNull { si -> champion(w, w.amScenes[si], season).takeIf { it >= 0 }?.let { si to it } }
            if (entrants.size < 2) continue
            val rng = Rng.derive(w.seed, "am-finals", key)
            val base = entrants.associateWith { strength(w, w.amScenes[it.first], it.second) }
            fun str(e: Pair<Int, Int>) = base.getValue(e) + rng.normal(0.0, 1.0)
            var field: List<Pair<Int, Int>> = entrants.sortedByDescending { w.amScenes[it.first].prestige + base.getValue(it) * 0.01 }
            if (field.size >= 12) {
                // A power-of-two number of groups, so the bracket after them needs no byes.
                var groups = 4
                while (groups < 16 && groups * 2 * 3 <= field.size) groups *= 2
                val g = List(groups) { ArrayList<Pair<Int, Int>>() }
                // Seeded pots: the strongest scenes spread over the groups.
                for ((k, e) in field.withIndex()) g[if ((k / groups) % 2 == 0) k % groups else groups - 1 - k % groups].add(e)
                val through = ArrayList<Pair<Int, Int>>()
                for (grp in g) {
                    val wins = IntArray(grp.size)
                    for (a in grp.indices) for (b in a + 1 until grp.size) { if (bo3(rng, str(grp[a]), str(grp[b])).first) wins[a]++ else wins[b]++ }
                    val order = grp.indices.sortedByDescending { wins[it] * 100 + base.getValue(grp[it]) }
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
            while (alive.size > 1) {
                val next = ArrayList<Pair<Int, Int>>()
                val size = Integer.highestOneBit(alive.size - 1) * 2
                val byes = size - alive.size
                next.addAll(alive.take(byes))
                val play = alive.drop(byes)
                for (k in 0 until play.size / 2) {
                    val a = play[k]; val b = play[play.size - 1 - k]
                    val aw = bo3(rng, str(a), str(b)).first
                    val win = if (aw) a else b; val lose = if (aw) b else a
                    next.add(win)
                    if (play.size == 2 && byes == 0) runnerUp = lose
                }
                alive = next
            }
            val champ = alive.first()
            val second = runnerUp ?: field.firstOrNull { it != champ }
            w.amFinals[key] = "W:${champ.first}.${champ.second};R:${second?.let { "${it.first}.${it.second}" } ?: ""};N:${entrants.size}"
            w.amScenes[champ.first].prestige += 4.0
            second?.let { w.amScenes[it.first].prestige += 2.0 }
            for ((si, _) in entrants) w.amScenes[si].prestige += 0.3
            // The World Amateur Finals: full teams for the continent's two finalists.
            for (e in listOfNotNull(champ, second)) clubTeam(w, e.first, e.second)?.let { world.add(it.id) }
            val t = Catalogue.get(titleId)
            val cs = w.amScenes[champ.first].clubs[champ.second]
            w.news.add(News(w.day, "${cs.name} win the ${t.short} $cont Amateur Finals",
                "${cs.name} (${GameData.countries[w.amScenes[champ.first].country]?.name}) beat the champions of ${entrants.size - 1} other amateur leagues and go to the ${t.short} World Amateur Finals with " +
                    "${second?.let { w.amScenes[it.first].clubs[it.second].name } ?: "the runner-up"}.", listOfNotNull(cs.teamId.takeIf { it >= 0 })))
        }
        if (world.isNotEmpty()) w.amFinals["$titleId|$season|world"] = world.joinToString(",")
    }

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
        var handle = handle0; var k = 2
        while (handle.lowercase() in c.handles && handle.lowercase() != p.handle.lowercase()) handle = "$handle0$k".also { k++ }
        p.handle = handle; c.handles.add(handle.lowercase())
        p.birth = ti.birth[i]
        p.pa = maxOf(p.ca, ti.pa[i].toDouble())
        p.amateur = true; p.salary = 0.0; p.contractEnd = 0; p.realSrc = "generated amateur (${name(w, s)})"
        ti.pid[i] = p.id
        return p
    }

    /** A club as a full team (kind "country", like the community clubs): its prospects become players on its roster. */
    fun clubTeam(w: World, si: Int, ci: Int): Team? {
        val s = w.amScenes[si]
        val club = s.clubs[ci]
        if (club.teamId >= 0) return w.teams.getOrNull(club.teamId)
        val t = Catalogue.get(s.titleId)
        val c = GameData.countries[s.country] ?: return null
        val rng = Rng.derive(w.seed, "am-club", si, ci)
        // Careers from before 23 Dec 2026 may have two amateur clubs of one name in different countries: the second to become a team adds its country.
        if (w.teams.any { it.titleId == s.titleId && it.active && it.name.equals(club.name, true) }) club.name = "${club.name} ${s.country}"
        val org = Org(w.orgs.size, club.name, club.short, c.code, c.region, rep = 6.0, fans = club.fans, balance = club.cash)
        w.orgs.add(org)
        val team = Team(w.teams.size, org.id, t.id, club.name, club.short, c.region, style = rng.pick(t.styles), aggression = rng.float(35.0, 70.0), chemistry = 50.0,
            elo = 1500.0 - rng.float(250.0, 420.0), metaAdapt = 50.0, coach = rng.float(20.0, 40.0), real = false,
            dataNote = "Fictional amateur club of ${c.name}: plays the ${name(w, s)} (unsigned players)", kind = Circuits.COUNTRY)
        w.teams.add(team); org.teams.add(team.id)
        club.teamId = team.id
        val pool = pool(w, s.titleId)
        val ctx = GenCtx(w, rng).also { g -> for (p in w.players) g.handles.add(p.handle.lowercase()) }
        // One development club each: a player another club registered since the weekly check stays there.
        val elsewhere = registered(w)
        for (i in club.roster) {
            val p = materialize(w, pool, i, ctx) ?: continue
            // The team holds the roster from now on (registrations, not contracts).
            pool.club[i] = -1
            if (p.retired || p.teamId >= 0 || p.id in elsewhere || team.roster.size >= t.teamSize + 1) continue
            team.roster.add(p.id)
            p.career.add(CareerEntry(w.season, w.day, team.id, Circuits.COUNTRY))
        }
        club.roster = IntArray(0)
        team.lineup = Lineups.auto(w, team)
        return team
    }

    /**
     * The best club of the amateur leagues in a lower league's countries, as a full team that leaves its amateur league (a
     * new club takes its place there): for a free place in a professional league whose region has no club in the amateur
     * circuit (a season's champion went up and nobody came down to it).
     */
    fun riser(w: World, l: League): Team? {
        val regs = GameData.expand(l.region)
        val mine = scenes(w, l.titleId).filter { si -> w.amScenes[si].let { it.status == AmScene.AMATEUR && (l.isHome(it.country) || GameData.regionOf(it.country) in regs) } }
        val (si, ci) = mine.flatMap { si -> active(w.amScenes[si]).filter { w.amScenes[si].clubs[it].teamId < 0 }.map { si to it } }
            .maxByOrNull { (si, ci) -> strength(w, w.amScenes[si], ci) } ?: return null
        val s = w.amScenes[si]
        val team = clubTeam(w, si, ci) ?: return null
        s.clubs[ci].folded = w.season
        newClub(w, s, si, Catalogue.get(s.titleId), pool(w, s.titleId), Rng.derive(w.seed, "am-riser", si, ci, w.season), w.season, start = false, names(w, s.titleId))
        return team
    }

    /**
     * Before a game's national squads are named: each nation's best amateur in a position becomes a full player when
     * nobody of the nation plays the position or the amateur is better than the nation's best there (small nations get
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
            if (have != null && pool.ca[i] <= have + 1.0) continue
            val g = ctx ?: GenCtx(w, Rng.derive(w.seed, "am-callups", titleId, w.day)).also { c -> for (p in w.players) c.handles.add(p.handle.lowercase()); ctx = c }
            materialize(w, pool, i, g)?.career?.add(CareerEntry(w.season, w.day, -1, "amateur (national call-up)"))
        }
    }

    /** At the start of a season, each game's most promising amateurs (young with high potential, or already good) become full players. */
    fun showcase(w: World) {
        for (id in w.titles) {
            val pool = pool(w, id)
            val idx = (0 until pool.size).filter { pool.pid[it] == -1 }
                .sortedByDescending { i -> val age = Dates.ageAt(pool.birth[i], w.day); maxOf(pool.ca[i].toDouble(), pool.pa[i] - maxOf(0, age - 18) * 2.0) }.take(20)
            if (idx.isEmpty()) continue
            val ctx = GenCtx(w, Rng.derive(w.seed, "am-showcase", id, w.season)).also { c -> for (p in w.players) c.handles.add(p.handle.lowercase()) }
            for (i in idx) materialize(w, pool, i, ctx)
        }
    }

    /** Everyone registered with a development club that is a full team (community, amateur, university, Game Changers). */
    private fun registered(w: World): Set<Int> = w.teams.filter { it.active && it.kind.isNotEmpty() && it.nationalOf.isEmpty() }.flatMapTo(HashSet()) { it.roster }

    /** Full players who signed for a club, joined another development club or retired leave their amateur club's roster. */
    private fun sync(w: World) {
        val elsewhere = registered(w)
        for (pool in w.prospects) for (i in 0 until pool.size) {
            val pid = pool.pid[i]
            if (pid < 0 || pool.club[i] < 0) continue
            val p = w.players[pid]
            if (p.retired || p.teamId >= 0 || pid in elsewhere) {
                val s = w.amScenes[pool.scene[i]]
                s.clubs.getOrNull(pool.club[i])?.let { c -> c.roster = c.roster.filter { it != i }.toIntArray() }
                pool.club[i] = -1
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
        val act = active(s).map { s.clubs[it] }
        fun org(c: AmClub) = w.teams.getOrNull(c.teamId)?.let { w.orgs.getOrNull(it.orgId) }
        val fans = clamp(ln(1 + act.sumOf { org(it)?.fans ?: it.fans }) / ln(1 + 400_000.0), 0.0, 1.0)
        val cash = clamp(ln(1 + act.sumOf { maxOf(0.0, org(it)?.balance ?: it.cash) }) / ln(1 + 3_000_000.0), 0.0, 1.0)
        val pres = clamp(s.prestige / 12.0, 0.0, 1.0)
        return clamp(100 * (0.30 * pop + 0.18 * econ + 0.18 * size + 0.14 * pres + 0.12 * fans + 0.08 * cash), 0.0, 100.0)
    }

    /**
     * The season's end (before the new season): prospects grow, age and stop playing; clubs refill their rosters, fold
     * when money runs out (keeping five) and new ones are founded where the scene grows; each scene's score and its run
     * above or below the thresholds are updated, and status changes are announced for next season.
     */
    fun seasonEnd(w: World) {
        if (w.amScenes.isEmpty()) return
        val rng = Rng.derive(w.seed, "am-season", w.season)
        for (pool in w.prospects) for (i in 0 until pool.size) {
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
        for ((si, s) in w.amScenes.withIndex()) {
            if (s.status != AmScene.AMATEUR) { s.score = score(w, s); review(w, si); continue }
            val t = Catalogue.get(s.titleId)
            val pool = pool(w, s.titleId)
            val spare = free["${s.titleId}|$si"]
            val econ = GameData.regions[GameData.countries[s.country]?.region ?: ""]?.economy ?: 0.3
            for (ci in active(s)) {
                val club = s.clubs[ci]
                club.cash += club.fans * 6 * econ - 9_000 * econ + rng.normal(0.0, 2_000.0)
                club.fans = maxOf(20.0, club.fans * (0.95 + 0.1 * Audience.index(w, s.titleId, s.country) / 1.1))
                if (club.teamId >= 0) continue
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
            // Clubs fold when the money runs out (a league keeps five); new clubs where the scene can carry them.
            val act = active(s)
            for (ci in act.sortedBy { s.clubs[it].cash }) {
                if (active(s).size <= 5) break
                val club = s.clubs[ci]
                if (club.cash >= 0 || club.teamId >= 0) continue
                club.folded = w.season
                for (i in club.roster) pool.club[i] = -1
                club.roster = IntArray(0)
                w.news.add(News(w.day, "${club.name} fold", "${club.name} leave the ${name(w, s)} after ${dev.uem.em.core.counted(w.season - club.founded + 1, "season")}: the money ran out."))
            }
            val cap = clubsFor(w, t, s.country)
            if (active(s).size < cap && rng.chance(0.35)) {
                val ci = newClub(w, s, si, t, pool, rng, w.season + 1, start = false, taken.getOrPut(s.titleId) { names(w, s.titleId) })
                w.news.add(News(w.day, "${s.clubs[ci].name} join the ${name(w, s)}", "A new club for ${w.season + 1}: the ${t.short} scene in ${GameData.countries[s.country]?.name} keeps growing."))
            }
            s.prestige *= 0.8
            s.score = score(w, s)
            review(w, si)
            s.round = 0
            s.table = IntArray(s.clubs.size * 2)
        }
        compact(w)
    }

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

    /** The run above (amateur) or below (professional) the thresholds; a change takes effect next season. */
    private fun review(w: World, si: Int) {
        val s = w.amScenes[si]
        if (s.status == AmScene.AMATEUR) {
            s.streak = if (s.score >= proScore(w, s.titleId) && canTurnPro(w, s)) s.streak + 1 else 0
        } else {
            val l = w.leagues.getOrNull(s.leagueId)
            s.streak = if (s.score < AMATEUR_SCORE && l != null && l.until == 0 && l.teamIds.none { w.isUserTeam(it) }) s.streak + 1 else 0
        }
    }

    /**
     * A country that is most of a league's region already has its professional scene (Korea and the LCK, the United
     * States and the LCS): only the other countries of a region can get a national league of their own.
     */
    private fun canTurnPro(w: World, s: AmScene): Boolean {
        if (active(s).size < 6) return false
        val c = GameData.countries[s.country] ?: return false
        // A country with a professional league of its own (France and the LFL) has nothing left to turn.
        if (w.leagues.any { it.titleId == s.titleId && it.until == 0 && it.country == s.country }) return false
        val mates = GameData.countries.values.filter { it.region == c.region && it.code !in UNINHABITED }
        val dominant = mates.size <= 1 || c.weight * 2 >= mates.sumOf { it.weight }
        return !dominant || w.leagues.none { l -> l.titleId == s.titleId && l.until == 0 && !l.academy && l.region == c.region }
    }

    /**
     * The new season's status changes (before its calendar is drawn): scenes two seasons at [PRO_SCORE] turn
     * professional, professional leagues made this way two seasons under [AMATEUR_SCORE] become amateur again.
     */
    fun reform(w: World) {
        if (w.amScenes.isEmpty()) return
        for ((si, s) in w.amScenes.withIndex()) if (s.status == AmScene.PRO && s.streak >= 2) { turnAmateur(w, si); s.streak = 0 }
        // One new professional league per game at a time, and three seasons before the next (the strongest candidate; the
        // others keep their run): the market has to carry the last one first.
        for (id in w.titles) {
            if (dev.uem.em.comp.Formats.of(w, id).log.any { it.kind == "pro" && w.season - (it.season + 1) < PRO_GAP }) continue
            val si = scenes(w, id).filter { w.amScenes[it].status == AmScene.AMATEUR && w.amScenes[it].streak >= 2 && w.amScenes[it].score >= proScore(w, id) && canTurnPro(w, w.amScenes[it]) }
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
        val clubs = standingsAllTime(s).take(8)
        for (ci in clubs) {
            val team = clubTeam(w, si, ci) ?: continue
            team.kind = ""
            team.dataNote = "Founding club of the ${league.name} (${w.season})"
            Season.moveTeam(w, team, league)
            // The league's founding backing: enough for a first season of contracts.
            Economy.ledger(w, w.orgs[team.orgId], "expansion", t.baseSalary * t.teamSize * 2.0, "Founding backing: ${team.name} (${league.name})")
            for (pid in team.roster) { val p = w.players[pid]; if (p.teamId < 0 && !p.retired) { p.teamId = team.id; p.amateur = false; p.contractEnd = w.season + 1; p.salary = Economy.expectedSalary(p, region = team.region) * 0.35; Contracts.record(w, p, "signed (league turned professional)"); p.career.add(CareerEntry(w.season, w.day, team.id, "signed (league turned professional)")) } }
            team.lineup = Lineups.auto(w, team)
        }
        s.status = AmScene.PRO; s.leagueId = league.id; s.since = w.season
        val tf = dev.uem.em.comp.Formats.of(w, s.titleId)
        // A new top league: one place at each international to start with, from the league with the most places when it
        // has more than one (the event keeps its size); from then on the two-year coefficient decides.
        if (host == null) {
            for (key in dev.uem.em.comp.Formats.KEYS) {
                // Among the leagues with the most places, the lowest-ranked gives one.
                val donor = tf.rank.reversed().mapNotNull { w.leagues.getOrNull(it) }.filter { it.until == 0 && it.tier == 1 && it.id != league.id }
                    .maxByOrNull { tf.seeds["$key:${it.id}"] ?: 0 }
                val have = donor?.let { tf.seeds["$key:${it.id}"] } ?: 0
                if (donor != null && have > 1) tf.seeds["$key:${donor.id}"] = have - 1
                tf.seeds["$key:${league.id}"] = 1
            }
            tf.rank = tf.rank + league.id
        }
        val where = if (host == null) "a top league with its own international places (shared out on the league coefficient)" else "a professional league under ${host.name} (its clubs go up through ${host.short}'s promotion)"
        tf.log.add(FormatChange(w.season - 1, w.day, "pro", "", "${league.short} turns professional", "$was → $where. Scene score ${"%.0f".format(s.score)} (popularity, audience, economy, size, amateur results, fans, money).",
            listOf(league.id), listOf(league.id), "${s.titleId}-${w.season}-pro-${league.id}", w.season, "effective"))
        w.news.add(News(w.day, "${c.name}'s ${t.short} scene turns professional", "From ${w.season}, the ${league.name} is $where: ${league.teamIds.size} clubs sign their players to contracts. " +
            "Its clubs leave the amateur competitions.", league.teamIds.toList()))
    }

    /** All-time order of a scene's active clubs (titles, then fans). */
    private fun standingsAllTime(s: AmScene): List<Int> = active(s).sortedWith(compareByDescending<Int> { s.clubs[it].titles }.thenByDescending { s.clubs[it].fans })

    private fun turnAmateur(w: World, si: Int) {
        val s = w.amScenes[si]
        val l = w.leagues.getOrNull(s.leagueId) ?: return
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
            if (other != null && s.clubs.none { it.teamId == tid }) { Season.moveTeam(w, team, other); continue }
            l.teamIds.remove(tid); team.leagueId = -1; team.kind = Circuits.COUNTRY
            team.dataNote = "Amateur club again since ${w.season} (${l.name} folded)"
            for (pid in team.roster.toList()) { val p = w.players[pid]; if (p.teamId == team.id) { Contracts.ended(w, p, team.id, "released (league turned amateur)"); p.teamId = -1; p.contractEnd = 0; p.amateur = true; p.career.add(CareerEntry(w.season, w.day, -1, "released (league turned amateur)")) } }
            if (s.clubs.none { it.teamId == tid }) s.clubs.add(AmClub(team.name, team.short, w.orgs[team.orgId].fans, w.orgs[team.orgId].balance, w.season, teamId = tid))
        }
        s.status = AmScene.AMATEUR; s.leagueId = -1; s.since = w.season
        s.table = IntArray(s.clubs.size * 2); s.round = 0
        tf.log.add(FormatChange(w.season - 1, w.day, "amateur", "", "${l.short} becomes amateur", "Popularity, money and results no longer carry a professional league (scene score ${"%.0f".format(s.score)}): its clubs play the ${name(w, s)} again.",
            listOf(l.id), emptyList(), "${s.titleId}-${w.season}-amateur-${l.id}", w.season, "effective"))
        w.news.add(News(w.day, "${l.name} is amateur again", "From ${w.season}, the ${t.short} clubs of ${GameData.countries[s.country]?.name} play the amateur league again; players' contracts end. The league's professional seasons stay in its history."))
    }
}
