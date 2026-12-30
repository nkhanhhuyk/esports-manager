package dev.uem.em.mgmt

import dev.uem.em.comp.Season
import dev.uem.em.core.Dates
import dev.uem.em.core.Pace
import dev.uem.em.core.Rng
import dev.uem.em.core.clamp
import dev.uem.em.core.runAll
import dev.uem.em.data.Cities
import dev.uem.em.data.GameData
import dev.uem.em.gen.GenCtx
import dev.uem.em.gen.PastTeams
import dev.uem.em.gen.PlayerGen
import dev.uem.em.model.CareerEntry
import dev.uem.em.model.CompTier
import dev.uem.em.model.Competition
import dev.uem.em.model.News
import dev.uem.em.model.Org
import dev.uem.em.model.Player
import dev.uem.em.model.Stage
import dev.uem.em.model.StageType
import dev.uem.em.model.Team
import dev.uem.em.model.World
import dev.uem.em.sim.Lineups
import dev.uem.em.titles.Catalogue
import dev.uem.em.titles.TitleDef

/**
 * Amateur, collegiate and specialized circuits for the seven games.
 *
 * * **Amateur clubs** (team kind "amateur"): community teams in every top league's region, rostered by
 *   unsigned players (the solo-queue amateurs, free agents, generated newcomers). A roster place is a
 *   registration, not a contract: players stay free agents and any professional team can sign them.
 *   Community Cups each quarter, a regional Amateur Championship in November; its champion is promoted
 *   into the region's independent lower league (where one exists) and the bottom independent team drops
 *   to amateur status. Amateur clubs also enter open qualifiers (VALORANT 2027, CS2 Majors, Dota 2 TI).
 *   The real teams of the past ([PastTeams]) come first, with generated players and coaches; a club is made up only
 *   where no past team of the region is free (the owner, 23 Dec 2026).
 * * **University League** (fictional preset): enrolled students aged 25 or under without a professional
 *   contract, in every top league's region of every game (before 23 Dec 2026 only League of Legends, VALORANT and
 *   Counter-Strike in the Americas and Europe).
 * * **VALORANT Game Changers** (Riot's circuit for women and marginalized genders) is no longer run: the
 *   game's players and staff are men (the owner's choice, 15 Dec 2026; see [GAME_CHANGERS]). Older saves'
 *   Game Changers clubs fold once their last event is over.
 *
 * Every event's eligibility is checked per player when the event registers its rosters and when a
 * team is fielded; players keep one identity (the same Player record) from the ladder to the pros.
 */
object Circuits {
    const val AMATEUR = "amateur"; const val COLLEGIATE = "collegiate"; const val GC = "gc"; const val COUNTRY = "country"
    private val CLUB_A = listOf("Northside", "Riverside", "Harbor", "Summit", "Ironwood", "Old Town", "Lakeside", "Eastgate", "Westfield", "Southbank", "Highland", "Midtown", "Bayview", "Crossroads", "Redhill", "Greenway")
    private val CLUB_B = listOf("Esports", "Gaming", "Collective", "Squad", "Club", "Academy", "Crew", "Union", "Five", "Society")
    /** Universities in a top league's University League (topped back up to this many at every season's end). */
    const val UNIVERSITIES = 4
    /** Countries whose universities are also called colleges. */
    private val ENGLISH = setOf("US", "CA", "GB", "IE", "AU", "NZ", "ZA", "NG", "KE", "GH", "IN", "PK", "SG", "PH", "MY", "JM", "TT", "BB")

    /**
     * A game's top leagues that run now: each has its Community Cups, Amateur Championship and University League. A league
     * that ended (merged into another, split up) has none: its clubs play in the league that took over its region. Before
     * 23 Dec 2026 its circuits were still planned every season, with no clubs to play them.
     */
    fun tops(w: World, titleId: String): List<dev.uem.em.model.League> = w.leagues.filter { it.titleId == titleId && it.tier == 1 && it.until == 0 }
    /**
     * Whether VALORANT Game Changers runs: not any more, as the game's players and staff are men (the owner's choice,
     * 15 Dec 2026). No new Game Changers clubs or events; older saves' events not yet started are cancelled
     * ([MaleOnly]) and their clubs fold once their last event is over ([daily]).
     */
    const val GAME_CHANGERS = false
    fun gcRegion(titleId: String, league: dev.uem.em.model.League): Boolean = GAME_CHANGERS && titleId == "valorant" && league.region != "CN"

    fun isDevelopment(team: Team) = team.kind.isNotEmpty()

    // ------------------------------------------------------------------ eligibility

    /** Whether a player may play an event with this eligibility rule, and why not. */
    fun eligible(w: World, c: Competition, p: Player): String? {
        if (c.elig.isBlank()) return null
        for (part in c.elig.split(';')) {
            val k = part.trim()
            when {
                k == "amateur" -> if (p.teamId >= 0 && !isDevelopment(w.teams[p.teamId])) return "under a professional contract"
                k == "enrolled" -> if (p.enrolled.isBlank()) return "not enrolled at a university"
                k.startsWith("age<=") -> if (Dates.ageAt(p.birth, w.day) > k.removePrefix("age<=").toInt()) return "older than ${k.removePrefix("age<=")}"
                k.startsWith("circuit:") -> if (k.removePrefix("circuit:") !in p.circuits.split(',')) return "not registered as eligible for this circuit"
            }
        }
        return null
    }

    fun eligibilityText(c: Competition): String = c.elig.split(';').filter { it.isNotBlank() }.joinToString(", ") {
        when {
            it == "amateur" -> "no professional contract"
            it == "enrolled" -> "enrolled at a university"
            it.startsWith("age<=") -> "aged ${it.removePrefix("age<=")} or under"
            it == "circuit:gc" -> "registered Game Changers player (women and marginalized genders; Riot policy)"
            else -> it
        }
    }.ifBlank { "open to every team" }

    // ------------------------------------------------------------------ setup

    /** Whether the world has development teams (or had: a folded one keeps its kind). */
    private fun developed(w: World) = w.teams.any { it.kind.isNotEmpty() && it.kind != PastTeams.ALIAS }

    /** Create the development teams of a world that has none (new worlds and older saves alike). */
    fun ensure(w: World) {
        if (developed(w)) return
        val rng = Rng.derive(w.seed, "circuits", w.season)
        val ctx = GenCtx(w, rng)
        for (p in w.players) ctx.handles.add(p.handle.lowercase())
        for (id in w.titles) {
            val t = Catalogue.get(id)
            val past = PastTeams.waiting(w, id).toMutableList()
            for (l in tops(w, id)) {
                repeat(amateurClubs(l)) { amateurClub(w, ctx, t, l, past, rng) }
                repeat(UNIVERSITIES) { newTeam(w, ctx, t, l, COLLEGIATE, rng) }
                if (gcRegion(id, l)) repeat(4) { newTeam(w, ctx, t, l, GC, rng) }
            }
        }
        // This season's remaining events (an older save gets the rest of the current calendar).
        plan(w, w.season, w.day + 7)
    }

    /**
     * A free place in the amateur circuits goes to a real team of the past ([past]: those of the game without a full team,
     * see [PastTeams.waiting]), a well-known one most often. One that plays its country's amateur league already comes with
     * its players and coach. Null when no team from a fitting country is free.
     */
    private fun recruit(w: World, ctx: GenCtx, kind: String, past: MutableList<Pair<Team, PastTeams.Entry>>, fits: (String) -> Boolean, rng: Rng): Team? {
        val free = past.filter { fits(it.second.country) }
        if (free.isEmpty()) return null
        val pick = rng.weighted(free) { it.second.fame + 3.0 }
        past.remove(pick)
        val team = pick.first
        Amateur.placeOf(w, team)?.let { (si, ci) -> Amateur.clubTeam(w, si, ci) }
        if (team.active) team.kind = kind else PastTeams.wake(w, team, kind, rng)
        fill(w, ctx, team, rng)
        return team
    }

    /**
     * A professional organisation starts from the bottom in a game ([Expansion]): its new team, or the one it had once, gets unsigned players and
     * plays the amateur circuit and its country's amateur league ([Amateur.enroll]).
     */
    internal fun begin(w: World, ctx: GenCtx, team: Team, rng: Rng) {
        val kind = if (circuitOf(w, team) != null) AMATEUR else COUNTRY
        if (team.elo == 1500.0 && team.history.isEmpty()) team.elo = 1500.0 - rng.float(210.0, 330.0)
        // (A former team that plays the amateur league already comes with its players and coach.)
        if (!team.active) Amateur.placeOf(w, team)?.let { (si, ci) -> Amateur.clubTeam(w, si, ci) }
        if (team.active) team.kind = kind else PastTeams.wake(w, team, kind, rng)
        fill(w, ctx, team, rng)
    }

    /** A new club of a top league's amateur circuit: a past team of its region, else a made-up community club. */
    private fun amateurClub(w: World, ctx: GenCtx, t: TitleDef, l: dev.uem.em.model.League, past: MutableList<Pair<Team, PastTeams.Entry>>, rng: Rng): Team {
        val owner = HashMap<String, Boolean>()
        return recruit(w, ctx, AMATEUR, past, { cc -> owner.getOrPut(cc) { ownerLeague(w, t.id, GameData.regionOf(cc), cc)?.id == l.id } }, rng) ?: newTeam(w, ctx, t, l, AMATEUR, rng)
    }

    /** Every top league's amateur circuit of a game back to its number of clubs (some went up, or turned professional). */
    internal fun topUp(w: World, titleId: String) = Rng.derive(w.seed, "circuit-top-up", titleId, w.season).let { rng ->
        topUpParts(w, titleId, rng, GenCtx(w, rng), PastTeams.waiting(w, titleId).toMutableList()).runAll()
    }

    private fun topUpParts(w: World, titleId: String, rng: Rng, ctx: GenCtx, past: MutableList<Pair<Team, PastTeams.Entry>>): Sequence<Unit> = sequence {
        val t = Catalogue.get(titleId)
        for (l in tops(w, titleId)) {
            if (homes(w, titleId, l).isEmpty()) continue
            var have = teamsOf(w, titleId, l, AMATEUR).size
            while (have < amateurClubs(l)) {
                if (ctx.handles.isEmpty()) for (p in w.players) ctx.handles.add(p.handle.lowercase())
                val nt = amateurClub(w, ctx, t, l, past, rng)
                w.news.add(if (nt.real) News(w.day, "${nt.name} join the ${l.short} amateur circuit", "A team of the past plays the ${t.short} cups and the amateur championship of ${l.name} again.", listOf(nt.id))
                    else News(w.day, "${nt.name} formed", "A new community club joins the ${l.short} amateur circuit.", listOf(nt.id)))
                have++
                yield(Unit)
            }
        }
    }

    /**
     * Careers from older versions, once and between two seasons ([PastPlaces.ensure]): the circuits' made-up community clubs
     * make way for real teams of the past, where one from the league's regions (or from the club's country) is free. Their
     * players are unsigned again. Returns how many past teams joined.
     */
    internal fun pastFirst(w: World): Int {
        if (!developed(w)) return 0
        val rng = Rng.derive(w.seed, "circuits-past", w.season)
        val ctx = GenCtx(w, rng)
        val busy = w.comps.filter { it.status == 1 }.flatMapTo(HashSet()) { it.teamIds }
        val keep = PastPlaces.chosen(w); val moved = HashMap<Int, Int>()
        fun yields(t: Team) = !t.real && !w.isUserTeam(t.id) && t.id !in keep && t.id !in busy && w.orgs[t.orgId].ownerOrg < 0
        var n = 0
        for (id in w.titles) {
            val past = PastTeams.waiting(w, id).toMutableList()
            if (past.isEmpty()) continue
            if (ctx.handles.isEmpty()) for (p in w.players) ctx.handles.add(p.handle.lowercase())
            val joined = ArrayList<Team>()
            for (l in tops(w, id)) {
                val owner = HashMap<String, Boolean>()
                fun here(cc: String) = owner.getOrPut(cc) { ownerLeague(w, id, GameData.regionOf(cc), cc)?.id == l.id }
                for (old in teamsOf(w, id, l, AMATEUR)) {
                    if (!yields(old)) continue
                    joined.add(recruit(w, ctx, AMATEUR, past, ::here, rng) ?: break)
                    moved[old.id] = joined.last().id; fold(w, old)
                }
            }
            for (old in w.teams.filter { it.titleId == id && it.active && it.kind == COUNTRY && it.nationalOf.isEmpty() && yields(it) }) {
                val home = Amateur.home(w, old)
                joined.add(recruit(w, ctx, COUNTRY, past, { it == home }, rng) ?: continue)
                moved[old.id] = joined.last().id; fold(w, old)
            }
            if (joined.isEmpty()) continue
            n += joined.size
            w.news.add(News(w.day, "${dev.uem.em.core.counted(joined.size, "team")} of the past ${if (joined.size == 1) "joins" else "join"} the ${Catalogue.get(id).short} amateur circuits",
                "Real teams of the past take the places of made-up community clubs in the open cups and amateur championships: ${joined.joinToString(", ") { it.name }}.", joined.map { it.id }.take(8)))
        }
        PastPlaces.followInstead(w, moved)
        return n
    }

    // ------------------------------------------------------------------ continental amateur circuits

    /** Places nobody lives (no clubs there). */
    private val UNINHABITED = setOf("AQ", "BV", "HM", "GS", "UM", "IO", "TF")
    private val COUNTRY_B = listOf("Esports", "Gaming", "Club", "Collective", "Union", "Squad", "Five", "Society", "Crew", "Legends", "Stars", "United")

    /** Countries and territories a game has no league for: their region is in no live league of the game (any tier). */
    fun uncovered(w: World, titleId: String): List<dev.uem.em.data.Country> {
        val covered = HashSet<String>()
        for (l in w.leagues) if (l.titleId == titleId && l.until == 0 && !l.academy) { covered.add(l.region); covered.addAll(GameData.expand(l.region)) }
        return GameData.countries.values.filter { it.region !in covered && it.code !in UNINHABITED && it.continent.isNotBlank() && it.continent != "Antarctica" }.sortedBy { it.code }
    }

    /** Community clubs of a country no league covers, in its continent's Amateur Circuit. */
    const val COMMUNITY = 2

    /**
     * Two community clubs for every country and territory a game has no league for, rostered by its own unsigned
     * players and newcomers (registrations, not contracts: any professional team can sign them). They play their
     * continent's Amateur Circuit every season: the countries' talent gets games, a record and a way to be seen.
     * New worlds and older saves alike, once.
     */
    fun ensureCountries(w: World) {
        if (w.countryClubs >= 1) return
        w.countryClubs = 1
        val rng = Rng.derive(w.seed, "country-clubs")
        val ctx = GenCtx(w, rng)
        for (p in w.players) ctx.handles.add(p.handle.lowercase())
        val taken = w.teams.filter { it.kind.isNotEmpty() && it.active }.flatMapTo(HashSet()) { it.roster }
        // Unsigned players by game, flag and position, best first (one pass; each club takes its own country's).
        val free = HashMap<String, ArrayDeque<Player>>()
        for (p in w.players.sortedByDescending { it.ca }) if (p.teamId < 0 && !p.retired && p.id !in taken && p.ca < 64 && p.enrolled.isBlank() && p.circuits.isBlank())
            free.getOrPut("${p.titleId}|${p.nat}|${p.roles.firstOrNull()}") { ArrayDeque() }.add(p)
        var made = 0
        for (id in w.titles) {
            val t = Catalogue.get(id)
            val names = w.teams.filter { it.titleId == id }.mapTo(HashSet()) { it.name.lowercase() }
            val past = PastTeams.waiting(w, id).toMutableList()
            for (c in uncovered(w, id)) repeat(COMMUNITY) { recruit(w, ctx, COUNTRY, past, { it == c.code }, rng) ?: countryClub(w, ctx, t, c, names, free, rng); made++ }
        }
        if (made > 0) planContinental(w, w.season, w.day + 7)
    }

    private fun countryClub(w: World, ctx: GenCtx, t: TitleDef, c: dev.uem.em.data.Country, names: MutableSet<String>, free: Map<String, ArrayDeque<Player>>, rng: Rng): Team {
        var name = "${c.name} ${rng.pick(COUNTRY_B)}"
        var guard = 0
        while (name.lowercase() in names && guard++ < 30) name = "${c.name} ${rng.pick(COUNTRY_B)}"
        if (name.lowercase() in names) name = "${c.name} ${rng.pick(COUNTRY_B)} ${names.count { it.startsWith(c.name.lowercase()) } + 1}"
        names.add(name.lowercase())
        val short = (c.code + name.substringAfter("${c.name} ").take(1)).uppercase()
        val org = Org(w.orgs.size, name, short, c.code, c.region, rep = 5.0, fans = rng.float(150.0, 2500.0), balance = rng.float(8_000.0, 30_000.0))
        w.orgs.add(org)
        val team = Team(w.teams.size, org.id, t.id, name, short, c.region, style = rng.pick(t.styles), aggression = rng.float(35.0, 70.0), chemistry = 45.0,
            elo = 1500.0 - rng.float(300.0, 460.0), metaAdapt = 50.0, coach = rng.float(20.0, 40.0), real = false,
            dataNote = "Fictional community club of ${GameData.countryInText(c.code)}: no ${t.short} league covers the country, so it plays the ${c.continent} Amateur Circuit (unsigned players)", kind = COUNTRY)
        w.teams.add(team); org.teams.add(team.id)
        val pop = (if (t.isMoba) c.moba else c.shooter).coerceIn(5, 90)
        for (role in t.lineup) {
            val p = free["${t.id}|${c.code}|$role"]?.removeFirstOrNull() ?: run {
                // A newcomer of the country: the bigger the game's scene there, the higher the level on average; some are real talents.
                val q = PlayerGen.generate(ctx, t.id, role, c.code, rng.int(16, 22), clamp(rng.normal(37.0 + pop * 0.12, 5.0), 30.0, 58.0), talent(rng))
                q.amateur = true; q.salary = 0.0; q.contractEnd = 0; q.realSrc = "generated $COUNTRY player"
                q
            }
            team.roster.add(p.id)
            p.career.add(CareerEntry(w.season, w.day, team.id, COUNTRY))
        }
        team.lineup = Lineups.auto(w, team)
        return team
    }

    private val CONTINENTS = listOf("Africa", "Asia", "Europe", "North America", "South America", "Oceania")
    private val CONT_SHORT = mapOf("Africa" to "AF", "Asia" to "AS", "Europe" to "EU", "North America" to "NA", "South America" to "SA", "Oceania" to "OC")

    /**
     * The clubs of a continent's Amateur Circuit: the [COMMUNITY] best community clubs of each country no league covers, and any
     * club of yours (the other clubs of your league are full teams too while you run one, see [Amateur.goLive]).
     */
    internal fun continentClubs(w: World, titleId: String, cont: String): List<Team> {
        val open = uncovered(w, titleId).mapTo(HashSet()) { it.code }
        return w.teams.filter { it.titleId == titleId && it.active && it.kind == COUNTRY }.groupBy { Amateur.home(w, it) }.filter { GameData.continentOf(it.key) == cont }
            .flatMap { (cc, l) -> val (mine, others) = l.sortedByDescending { it.elo }.partition { w.isUserTeam(it.id) }; mine + (if (cc in open) others.take(maxOf(0, COMMUNITY - mine.size)) else emptyList()) }
    }

    /** Each continent's Amateur Circuit for every game with community clubs there: groups of four (best of one), then a best-of-three bracket. */
    private fun planContinental(w: World, season: Int, from: Int) {
        for ((ti, id) in w.titles.withIndex()) {
            val t = Catalogue.get(id)
            for ((ci, cont) in CONTINENTS.withIndex()) {
                val n = continentClubs(w, id, cont).size
                if (n < 4) continue
                val start = Dates.day(season, 7, 6) + (ti + ci) % 4
                if (start < from) continue
                val groups = maxOf(1, n / 4)
                val ev = event(w, t, season, null, "${t.short} $cont Amateur Circuit $season", "${t.short} ${CONT_SHORT[cont]} Am", AMATEUR, "country:$id:$cont", "amateur",
                    listOf(stage("Groups", StageType.GROUPS, start, 1, listOf(2, 4, 6), groups = groups, advance = 2, daysBetween = 1),
                        stage("Playoffs", StageType.SINGLE_ELIM, start + 14, 3, listOf(2, 4, 6), daysBetween = 1)), 6_000.0 + n * 150.0, 6, "$id:cont:${cont.lowercase().replace(' ', '-')}")
                ev.plannedTeams = n
                ev.realName = false
            }
        }
    }

    /** How many community clubs a top league's amateur circuit has (and is topped back up to at every season's end). */
    private fun amateurClubs(l: dev.uem.em.model.League) = if (dev.uem.em.comp.Season.leagueStrength(l) >= 60) 6 else 4

    /**
     * The countries whose development clubs belong to a top league ([ownerLeague]): its own, or those of its regions without the ones that
     * have a top league to themselves. (Until 30 December 2026 a national league's new clubs came from the whole region, counted for the
     * league next door, and four more universities were founded every winter.) None: another league speaks for all of them, and this one has no circuit.
     */
    internal fun homes(w: World, titleId: String, l: dev.uem.em.model.League): List<String> = near(l).filter { ownerLeague(w, titleId, GameData.regionOf(it), it)?.id == l.id }
    private fun near(l: dev.uem.em.model.League): List<String> = GameData.expand(l.region).toSet().let { regs -> GameData.countries.values.filter { it.region in regs || l.isHome(it.code) }.map { it.code } }.ifEmpty { listOf("US") }

    private fun newTeam(w: World, ctx: GenCtx, t: TitleDef, l: dev.uem.em.model.League, kind: String, rng: Rng): Team {
        if (kind == COLLEGIATE) return universityTeam(w, ctx, t, l, rng)
        val regs = GameData.expand(l.region)
        val country = rng.pick(homes(w, t.id, l).ifEmpty { near(l) })
        var name: String
        var guard = 0
        do {
            name = when (kind) {
                GC -> "${rng.pick(CLUB_A)} ${rng.pick(listOf("Valkyries", "Sirens", "Aurora", "Phoenix", "Nova", "Lumen"))}"
                else -> "${rng.pick(CLUB_A)} ${rng.pick(CLUB_B)}"
            }
        } while (w.teams.any { it.titleId == t.id && it.name == name } && guard++ < 30)
        val short = name.split(' ').filter { it.isNotBlank() }.joinToString("") { it.take(1) }.uppercase().take(4)
        val org = Org(w.orgs.size, name, short, country, GameData.regionOf(country).ifEmpty { regs.firstOrNull() ?: l.region }, rep = 8.0, fans = rng.float(300.0, 6000.0), balance = rng.float(15_000.0, 60_000.0))
        w.orgs.add(org)
        val team = Team(w.teams.size, org.id, t.id, name, short, l.region, style = rng.pick(t.styles), aggression = rng.float(35.0, 70.0), chemistry = 45.0,
            elo = 1500.0 - rng.float(260.0, 420.0), metaAdapt = 50.0, coach = rng.float(25.0, 45.0), real = false,
            dataNote = if (kind == GC) "Fictional VALORANT Game Changers team (generated players)" else "Fictional amateur community club (unsigned players)", kind = kind)
        w.teams.add(team); org.teams.add(team.id)
        fill(w, ctx, team, rng)
        return team
    }

    /**
     * A university's team for a top league's University League. Half the time a university of the region that already plays
     * another game (one organisation, a team in each game); else a new one: a town of a country in the region (where the
     * game is popular, and one the league has no university of yet if there is one), "Busan University", "University of Porto".
     */
    private fun universityTeam(w: World, ctx: GenCtx, t: TitleDef, l: dev.uem.em.model.League, rng: Rng): Team {
        val regs = GameData.expand(l.region).ifEmpty { listOf("NA") }; val homes = homes(w, t.id, l).ifEmpty { near(l) }
        val here = teamsOf(w, t.id, l, COLLEGIATE).mapTo(HashSet()) { w.orgs[it.orgId].country }
        val known = w.orgs.filter { o -> (o.country !in here || homes.size == 1) && o.country in homes && o.teams.isNotEmpty() &&
            o.teams.all { w.teams[it].kind == COLLEGIATE && w.teams[it].titleId != t.id } }
        fun country(): String { if (homes.size > 1) repeat(40) { GameData.pickNationality(rng, regs, t.isMoba, Catalogue.POPULARITY[t.id]!!).let { if (it in homes) return it } }; return rng.pick(homes) }
        val org = (if (known.isNotEmpty() && rng.chance(0.5)) rng.pick(known) else null) ?: run {
            var code = country()
            var guard = 0
            while (code in here && homes.size > 1 && guard++ < 12) code = country()
            val names = w.orgs.mapTo(HashSet()) { it.name.lowercase() }
            var town = ""; var name = ""
            for (k in 0 until 40) {
                town = rng.pick(Cities.of(code))
                name = when (rng.int(0, if (code in ENGLISH) 4 else 3)) { 0, 1 -> "University of $town"; 2 -> "$town University"; 3 -> "$town Tech"; else -> "$town College" }
                if (name.lowercase() !in names) break
            }
            if (name.lowercase() in names) name = "$town University ${names.count { it.startsWith("$town university".lowercase()) } + 1}"
            val short = java.text.Normalizer.normalize(town, java.text.Normalizer.Form.NFKD).filter { it in 'a'..'z' || it in 'A'..'Z' }.take(3).uppercase() + "U"
            Org(w.orgs.size, name, short, code, GameData.regionOf(code), rep = 8.0, fans = rng.float(300.0, 6000.0), balance = rng.float(15_000.0, 60_000.0)).also { w.orgs.add(it) }
        }
        val team = Team(w.teams.size, org.id, t.id, "${org.name} ${t.short}", org.short, GameData.regionOf(org.country), style = rng.pick(t.styles), aggression = rng.float(35.0, 70.0), chemistry = 45.0,
            elo = 1500.0 - rng.float(260.0, 420.0), metaAdapt = 50.0, coach = rng.float(25.0, 45.0), real = false, dataNote = "Fictional university team (generated students)", kind = COLLEGIATE)
        w.teams.add(team); org.teams.add(team.id)
        fill(w, ctx, team, rng)
        return team
    }

    /** Fill a development roster: unsigned players of the region first (nobody of [below] or more), generated newcomers after (around [level], if given). */
    private fun fill(w: World, ctx: GenCtx, team: Team, rng: Rng, below: Double = 64.0, level: Double? = null) {
        val t = Catalogue.get(team.titleId)
        val regs = GameData.expand(team.region).toSet()
        val taken = w.teams.filter { it.kind.isNotEmpty() && it.active }.flatMap { it.roster }.toHashSet()
        // A team of the past plays with generated players only (see PastTeams).
        val past = PastTeams.find(team) != null
        for (role in t.lineup) {
            if (team.roster.any { w.players[it].roles.firstOrNull() == role }) continue
            val home = Amateur.home(w, team)
            val pool = if (team.kind == AMATEUR) ctx.playersAt(t.id, role).filter { it.teamId < 0 && !it.retired && it.id !in taken && GameData.regionOf(it.nat) in regs && it.ca < below && it.enrolled.isBlank() && it.circuits.isBlank() && !(past && it.real) }
                else if (team.kind == COUNTRY) ctx.playersAt(t.id, role).filter { it.teamId < 0 && !it.retired && it.id !in taken && it.nat == home && it.ca < below && it.enrolled.isBlank() && it.circuits.isBlank() && !(past && it.real) }
                else emptyList()
            val p = pool.maxByOrNull { it.ca + (if (it.amateur) 4 else 0) + rng.next() * 6 } ?: newcomer(w, ctx, team, role, rng, if (team.kind == COUNTRY || past) home else null, level)
            team.roster.add(p.id); taken.add(p.id)
            p.career.add(CareerEntry(w.season, w.day, team.id, team.kind))
        }
        // A roster grown past a starting five and two substitutes lets its weakest doubled-up player go (yours is your business).
        while (team.roster.size > t.teamSize + 2 && !w.isUserTeam(team.id)) {
            val counts = team.roster.groupingBy { w.players[it].roles.firstOrNull() }.eachCount()
            val drop = team.roster.filter { (counts[w.players[it].roles.firstOrNull()] ?: 0) > 1 }.minByOrNull { w.players[it].ca } ?: break
            team.roster.remove(drop); dropRegistrations(w, team, drop)
        }
        team.lineup = Lineups.auto(w, team)
    }

    /**
     * An amateur club of yours that cannot field a lineup: its people find somebody for every open position, about as good as those who are there (the
     * best unsigned players of the region would turn a village club into a favourite). The players who joined.
     */
    internal fun help(w: World, team: Team): List<Player> {
        val before = team.roster.toHashSet()
        val level = team.roster.map { w.players[it] }.filter { !it.retired }.ifEmpty { null }?.map { it.ca }?.average()
        val rng = Rng.derive(w.seed, "circuit-help", team.id, w.day)
        val ctx = GenCtx(w, rng)
        for (p in w.players) ctx.handles.add(p.handle.lowercase())
        fill(w, ctx, team, rng, minOf(64.0, (level ?: 60.0) + HELP), level)
        AmateurJobs.agreements(w, team)
        return team.roster.filter { it !in before }.map { w.players[it] }
    }

    /** How much better than the players of an amateur club somebody may be whom its people find. */
    private const val HELP = 4.0

    /** Extra potential of a newcomer to amateur play: most have little; one in 25 is a real talent. */
    private fun talent(rng: Rng) = if (rng.chance(0.04)) rng.float(12.0, 24.0) else rng.float(0.0, 6.0)

    /** A new amateur player for a club: from [home], or from anywhere in the club's region; about as good as [level], if given. */
    private fun newcomer(w: World, ctx: GenCtx, team: Team, role: String, rng: Rng, home: String?, level: Double? = null): Player {
        val t = Catalogue.get(team.titleId)
        val nat = home ?: GameData.pickNationality(rng, GameData.expand(team.region), t.isMoba, Catalogue.POPULARITY[t.id]!!)
        val age = when (team.kind) { COLLEGIATE -> rng.int(18, 22); else -> rng.int(16, 23) }
        val p = PlayerGen.generate(ctx, t.id, role, nat, age, clamp(if (level != null) rng.normal(level, 2.5) else rng.normal(if (team.kind == AMATEUR) 50.0 else 47.0, 5.0), 35.0, 62.0), talent(rng))
        p.amateur = true
        p.salary = 0.0; p.contractEnd = 0
        when (team.kind) {
            COLLEGIATE -> p.enrolled = team.name.removeSuffix(" ${t.short}")
            GC -> p.circuits = GC
        }
        p.realSrc = "generated ${team.kind} player"
        return p
    }

    // ------------------------------------------------------------------ calendar

    /**
     * A top league that was founded or split off this season change has no community clubs or universities yet, or only the few
     * of its country that played under the old one: it gets the others before its events are planned (its cups and University
     * League of the first season had no entrants).
     */
    private fun found(w: World, t: TitleDef, l: dev.uem.em.model.League) {
        val clubs = teamsOf(w, t.id, l, AMATEUR).size; val unis = teamsOf(w, t.id, l, COLLEGIATE).size
        if (clubs >= 4 && unis >= UNIVERSITIES || homes(w, t.id, l).isEmpty()) return
        val rng = Rng.derive(w.seed, "circuit-new-league", l.id, w.season)
        val ctx = GenCtx(w, rng)
        for (p in w.players) ctx.handles.add(p.handle.lowercase())
        val past = PastTeams.waiting(w, t.id).toMutableList()
        if (clubs < 4) repeat(amateurClubs(l) - clubs) { amateurClub(w, ctx, t, l, past, rng) }
        repeat(maxOf(0, UNIVERSITIES - unis)) { newTeam(w, ctx, t, l, COLLEGIATE, rng) }
    }

    /** A season's development events from [from] on: Community Cups, Amateur Championship, University League, Game Changers. */
    fun plan(w: World, season: Int, from: Int = 0) {
        if (!developed(w)) return
        planContinental(w, season, from)
        for (id in w.titles) {
            val t = Catalogue.get(id)
            for ((li, l) in tops(w, id).withIndex()) {
                found(w, t, l)
                val off = (w.titles.indexOf(id) + li) % 3
                val base = l.short.removePrefix("VCT ").trim()
                fun day(m: Int, d: Int) = Dates.day(season, m, d) + off
                // Community Cups: midweek single elimination, best of three, the region's eight strongest clubs.
                listOf(Triple(2, 16, "Winter"), Triple(4, 27, "Spring"), Triple(8, 18, "Summer"), Triple(10, 19, "Autumn")).forEachIndexed { qi, (m, d, label) ->
                    if (day(m, d) < from) return@forEachIndexed
                    event(w, t, season, l, "$base $label Community Cup $season", "$base ${label.take(2)} Cup", AMATEUR, "amateur:${t.id}:L${l.id}:8", "amateur",
                        listOf(stage("Bracket", StageType.SINGLE_ELIM, day(m, d), 3, listOf(2, 3, 4), daysBetween = 1)), 6_000.0, 8, "${t.id}:L${l.id}:cup${qi + 1}")
                }
                // Regional Amateur Championship: the eight best clubs on Community Cup results; the champion can move up.
                if (day(11, 3) >= from) event(w, t, season, l, "$base Amateur Championship $season", "$base Am Champ", AMATEUR, "amateurpts:${t.id}:L${l.id}:8", "amateur",
                    listOf(stage("Groups", StageType.GROUPS, day(11, 3), 3, listOf(2, 3, 4), groups = 2, advance = 2, daysBetween = 1), stage("Final Four", StageType.SINGLE_ELIM, day(11, 3) + 7, 3, listOf(2, 3, 4), daysBetween = 1)),
                    15_000.0, 12, "${t.id}:L${l.id}:amchamp")
                // A top league with nothing below it: the champion plays its last club for the place (see [above]).
                val last = if (above(w, l) == null && dev.uem.em.comp.Formats.proRel(w, l) != false) w.comps.lastOrNull { it.season == season && it.leagueId == l.id && it.tier == CompTier.LEAGUE } else null
                if (last != null && Dates.day(season, 11, 16) >= from) w.comps.lastOrNull { it.season == season && it.defKey == "${t.id}:L${l.id}:amchamp" }?.let { ch ->
                    val pc = Season.mk(w, t, season, "${l.name} Promotion Series $season", "${l.short} PRO", CompTier.CHALLENGER, null, listOf("bottom:${last.id}:1", "top:${ch.id}:1"),
                        listOf(stage("Promotion Series", StageType.SINGLE_ELIM, Dates.day(season, 11, 16), t.formats.third.n, listOf(0, 1, 2, 3, 4, 5, 6), daysBetween = 1)), t.prizeScale * 60_000, 20, emptyList(), key = "${t.id}:L${l.id}:promo")
                    pc.promoLeague = l.id; pc.realName = true
                }
                if (day(2, 4) >= from) {
                    val ul = event(w, t, season, l, "$base University League $season", "$base Uni", COLLEGIATE, "kind:${t.id}:L${l.id}:$COLLEGIATE", "enrolled;age<=25;amateur",
                        listOf(Stage("Season", StageType.RR, day(2, 4), 3, listOf(3), advance = 4, daysBetween = 7), stage("Finals", StageType.SINGLE_ELIM, day(5, 5), 3, listOf(3), daysBetween = 7)), 10_000.0, 10, "${t.id}:L${l.id}:uni")
                    ul.realName = false
                }
                if (gcRegion(id, l) && day(5, 12) >= from) event(w, t, season, l, "VCT Game Changers $base $season", "GC $base", GC, "kind:${t.id}:L${l.id}:$GC", "circuit:gc",
                    listOf(Stage("Group Stage", StageType.RR, day(5, 12), 3, listOf(2, 4), advance = 4, daysBetween = 2), stage("Playoffs", StageType.SINGLE_ELIM, day(6, 16), 3, listOf(2, 4), daysBetween = 2)), 20_000.0, 14, "${t.id}:L${l.id}:gc")
            }
            // Game Changers Championship: the two best of each region.
            if (id == "valorant" && GAME_CHANGERS) {
                val regional = w.comps.filter { it.season == season && it.titleId == id && it.circuit == GC && it.leagueId >= 0 }
                if (regional.isNotEmpty() && Dates.day(season, 11, 10) >= from) event(w, Catalogue.get(id), season, null, "VCT Game Changers Championship $season", "GC Champs", GC,
                    regional.map { "top:${it.id}:2" }, "circuit:gc", listOf(stage("Bracket", StageType.DOUBLE_ELIM, Dates.day(season, 11, 10), 3, listOf(1, 2, 3, 4, 5), daysBetween = 1)), 60_000.0, 30, "valorant:gc:champs")
            }
        }
    }

    private fun stage(name: String, type: StageType, start: Int, bestOf: Int, dows: List<Int>, groups: Int = 0, advance: Int = 0, daysBetween: Int = 2) = Stage(name, type, start, bestOf, dows, groups, advance, daysBetween)

    private fun event(w: World, t: TitleDef, season: Int, l: dev.uem.em.model.League?, name: String, short: String, circuit: String, rule: Any, elig: String,
                      stages: List<Stage>, prize: Double, prestige: Int, key: String): Competition {
        @Suppress("UNCHECKED_CAST") val rules = if (rule is String) listOf(rule) else rule as List<String>
        val c = Season.mk(w, t, season, name, short, CompTier.CHALLENGER, null, rules, stages, prize, prestige, emptyList(), key = key)
        c.circuit = circuit; c.elig = elig; c.realName = true
        c.rules = when (circuit) { COLLEGIATE -> "collegiate-preset"; GC -> "gc-preset"; else -> "amateur-preset" }
        if (l != null) c.entrants = rules // region kept in the rules; leagueId stays -1 (not a league split)
        return c
    }

    // ------------------------------------------------------------------ entrants, points, daily upkeep

    /** Amateur points: placings in this season's Community Cups of a region. */
    fun amateurPoints(w: World, season: Int, titleId: String): Map<Int, Double> {
        val pts = HashMap<Int, Double>()
        for (c in w.comps) {
            if (c.season != season || c.titleId != titleId || c.circuit != AMATEUR || !c.done || c.defKey.endsWith("amchamp")) continue
            // (The leagues and finals an amateur club of yours plays for real are not the region's cups.)
            if (!c.defKey.substringAfterLast(':').startsWith("cup")) continue
            c.placements.forEachIndexed { i, tid -> pts.merge(tid, listOf(100.0, 70.0, 45.0, 45.0, 20.0, 20.0, 20.0, 20.0).getOrElse(i) { 5.0 }, Double::plus) }
        }
        return pts
    }

    /** Teams of a development kind in a league's region (for the entrant rules). */
    fun teamsOf(w: World, titleId: String, league: dev.uem.em.model.League?, kind: String): List<Team> {
        // A development club belongs to one top league's circuit: the first live top league covering its region
        // (exactly, or as one of a merged / multi-region league's sub-regions). Never two at once.
        val owner = HashMap<String, Int>()
        val own = tops(w, titleId).any { it.country.isNotEmpty() }
        fun ownerOf(t: Team) = (if (own) Amateur.home(w, t) else "").let { cc -> owner.getOrPut("${t.region} $cc") { ownerLeague(w, titleId, t.region, cc)?.id ?: -1 } }
        return w.teams.filter { it.titleId == titleId && it.active && it.kind == kind && (league == null || ownerOf(it) == league.id) }
    }

    /**
     * The live top league whose circuits a club of this region plays in: the region's own, one covering it, or one that
     * shares part of it (a club registered under a merged league's regions after that league split again).
     */
    /** The top league that covers a region (its own, else a wider one); of a [country], its own first (a country that left a shared league, see [dev.uem.em.comp.Unions]). */
    internal fun ownerLeague(w: World, titleId: String, region: String, country: String = ""): dev.uem.em.model.League? {
        val all = tops(w, titleId)
        all.firstOrNull { it.country.isNotEmpty() && it.isHome(country) }?.let { return it }
        // One country's top league speaks for its region only when the region is that country (Vietnam, not France).
        val live = all.filter { l -> l.country.isEmpty() || GameData.countries.values.none { it.region == l.region && !l.isHome(it.code) && it.weight > 0 } }.ifEmpty { all }
        val parts = GameData.expand(region)
        return live.firstOrNull { it.region == region } ?: live.firstOrNull { region in GameData.expand(it.region) } ?: live.firstOrNull { l -> GameData.expand(l.region).any { it in parts } }
    }

    /** The top league whose amateur circuit a club of this team's region plays in, or null. */
    fun circuitOf(w: World, team: Team): dev.uem.em.model.League? = ownerLeague(w, team.titleId, team.region, Amateur.home(w, team))

    /** A league's development clubs of every kind (community clubs, universities, Game Changers in older careers). */
    fun clubsOf(w: World, titleId: String, league: dev.uem.em.model.League): List<Team> = listOf(AMATEUR, COLLEGIATE, GC).flatMap { teamsOf(w, titleId, league, it) }

    /**
     * Older careers: the circuits planned for a league that had already ended (merged into another) have no clubs. Those
     * not played yet are called off; the lists of events leave them out ([Competition.neverPlayed]).
     */
    private fun cancelEnded(w: World) {
        for (c in w.comps) {
            if (c.status != 0 || c.circuit.isEmpty()) continue
            val lid = c.entrants.firstOrNull()?.split(':')?.getOrNull(2)?.takeIf { it.startsWith("L") }?.drop(1)?.toIntOrNull() ?: continue
            val l = w.leagues.getOrNull(lid) ?: continue
            if (l.until == 0 || l.until >= c.season) continue
            c.status = 2
            if (!c.name.endsWith("(cancelled)")) c.name += " (cancelled)"
        }
    }

    /**
     * Older saves' Game Changers clubs fold once they have no event left to play (the circuit is not run any more, see
     * [GAME_CHANGERS]): their players stay unsigned, free to join any club, and lose the circuit registration.
     */
    fun windDownGameChangers(w: World) {
        if (w.teams.none { it.active && it.kind == GC }) return
        val playing = HashSet<Int>()
        for (c in w.comps) if (c.circuit == GC && c.status == 1) playing.addAll(c.teamIds)
        val folded = ArrayList<Team>()
        for (team in w.teams) {
            if (!team.active || team.kind != GC || team.id in playing) continue
            for (pid in team.roster) dropRegistrations(w, team, pid)
            fold(w, team)
            folded.add(team)
        }
        if (folded.isEmpty()) return
        if (w.teams.none { it.active && it.kind == GC }) for (p in w.players) if (p.circuits.isNotBlank())
            p.circuits = p.circuits.split(',').filter { it.isNotBlank() && it != GC }.joinToString(",")
        w.news.add(News(w.day, if (folded.size == 1) "${folded[0].name} fold" else "${folded.size} Game Changers clubs fold",
            "The Game Changers circuit has ended: ${folded.joinToString(", ") { it.name }} leave the development circuits; their players are free to join any club.", folded.map { it.id }.take(8)))
    }

    /** Each day: signed or retired players leave development rosters, which refill from the region's unsigned players. */
    fun daily(w: World) = dailyParts(w).runAll()

    /** [daily] in parts (see [Pace]), club by club: on 2 January every university club replaces its graduates. */
    fun dailyParts(w: World): Sequence<Unit> = sequence {
        val pace = Pace()
        windDownGameChangers(w)
        cancelEnded(w)
        // The season is over: rosters stay as they were until New Year (students graduate then, nobody is replaced).
        val rest = Season.over(w)
        var dirty = false
        for (i in w.teams.indices) {
            val team = w.teams[i]
            if (!team.active || team.kind.isEmpty()) continue
            if (pace.due()) { yield(Unit); pace.go() }
            // (Players registered with an amateur club you run have an agreement with it: a club that has just come down, an older career.)
            if (AmateurJobs.runs(w, team) && team.roster.any { w.players[it].teamId < 0 }) AmateurJobs.agreements(w, team)
            val gone = team.roster.filter { pid -> val p = w.players[pid]; p.retired || (p.teamId >= 0 && p.teamId != team.id) || (!rest && team.kind == COLLEGIATE && (p.enrolled.isBlank() || Dates.ageAt(p.birth, w.day) > 25)) }
            if (gone.isNotEmpty()) {
                team.roster.removeAll(gone.toSet())
                for (pid in gone) dropRegistrations(w, team, pid)
                team.lineup = Lineups.auto(w, team); dirty = true
            }
        }
        // Clubs left short or without a position (a player signed by a professional team, graduated, too old) refill
        // the same day, position for position; there is no transfer window for development clubs.
        // (An amateur club you run signs its own players, see AmateurJobs; one that cannot field a lineup gets help, see Market.coverUserRosters.)
        fun needs(team: Team) = !AmateurJobs.runs(w, team) && (team.roster.size < Catalogue.get(team.titleId).teamSize || Catalogue.get(team.titleId).lineup.any { r -> team.roster.none { w.players[it].roles.firstOrNull() == r } })
        val monday = Dates.dow(w.day) == 1
        if (!dirty && !monday && w.teams.none { it.active && it.kind.isNotEmpty() && needs(it) }) return@sequence
        val rng = Rng.derive(w.seed, "circuit-fill", w.day)
        val ctx = GenCtx(w, rng)
        for (i in w.teams.indices) {
            val team = w.teams[i]
            if (!team.active || team.kind.isEmpty() || !needs(team)) continue
            if (pace.due()) { yield(Unit); pace.go() }
            if (ctx.handles.isEmpty()) for (p in w.players) ctx.handles.add(p.handle.lowercase())
            fill(w, ctx, team, rng)
        }
        // Amateur clubs sign whenever they like: now and then a clearly better unsigned player of the region takes the place of their weakest at that position.
        if (monday && !rest) {
            val taken = w.teams.filter { it.kind.isNotEmpty() && it.active }.flatMap { it.roster }.toHashSet()
            for (i in w.teams.indices) {
                val team = w.teams[i]
                if (!team.active || team.kind != AMATEUR || w.isUserTeam(team.id) || !rng.chance(0.2)) continue
                if (pace.due()) { yield(Unit); pace.go() }
                val regs = GameData.expand(team.region).toSet()
                val past = PastTeams.find(team) != null
                val weakest = team.roster.map { w.players[it] }.minByOrNull { it.ca } ?: continue
                val role = weakest.roles.firstOrNull() ?: continue
                val better = ctx.playersAt(team.titleId, role).asSequence().filter { it.teamId < 0 && !it.retired && it.id !in taken && GameData.regionOf(it.nat) in regs && it.ca < 64 && it.ca >= weakest.ca + 6 && it.enrolled.isBlank() && it.circuits.isBlank() && !(past && it.real) }.maxByOrNull { it.ca } ?: continue
                team.roster.remove(weakest.id); dropRegistrations(w, team, weakest.id)
                team.roster.add(better.id); taken.add(better.id)
                better.career.add(CareerEntry(w.season, w.day, team.id, team.kind))
                team.lineup = Lineups.auto(w, team)
            }
        }
    }

    /** A player leaving a development club (signed, graduated, too old) leaves its event registrations too. */
    private fun dropRegistrations(w: World, team: Team, pid: Int) {
        for (c in w.comps) if (c.status != 2 && c.circuit.isNotBlank()) c.registrations[team.id]?.players?.remove(pid)
    }

    /** A player joining any club leaves the development clubs of the old registration, that same day. */
    fun leaveClubs(w: World, p: Player, joining: Team) {
        for (team in w.teams) {
            if (team.kind.isEmpty() || team.id == joining.id || p.id !in team.roster) continue
            team.roster.remove(p.id)
            team.lineup.replaceAll { if (it == p.id) -1 else it }
            dropRegistrations(w, team, p.id)
        }
    }

    // ------------------------------------------------------------------ the way up

    /** Places for independent clubs in a league of second teams (LCK CL): amateur champions, and a club the top league's promotion series sent down. */
    const val GUESTS = 2

    /**
     * The second leagues of independent clubs under a top league. A top league's own Challengers division ([dev.uem.em.model.League.lowerId])
     * counts when there is no other (since 24 Dec 2026: before, nobody went up there from the amateur circuit).
     */
    fun lowers(w: World, upper: dev.uem.em.model.League): List<dev.uem.em.model.League> {
        val all = w.leagues.filter { it.upperId == upper.id && it.tier == 2 && !it.academy && it.until == 0 }
        return all.filter { it.id != upper.lowerId }.ifEmpty { all }
    }

    /**
     * The league the winner of a top league's Amateur Championship joins ([champ]: which one of several): a second league of
     * independent clubs, else the division of the top league's second teams as an independent club ([GUESTS]). Null when the top
     * league has nothing below it: the champion plays its last club for the place ([plan], "Promotion Series").
     */
    fun above(w: World, upper: dev.uem.em.model.League, champ: Team? = null): dev.uem.em.model.League? {
        val lowers = lowers(w, upper)
        if (lowers.isEmpty()) return Academies.academyLeague(w, upper)
        if (champ == null) return lowers.first()
        // Several lower leagues under one top league (LCP: LJL, PCS, VCS): the champion goes up into its own region's.
        val cc = Naturalise.clubCountry(w, champ) ?: w.orgs[champ.orgId].country
        return lowers.firstOrNull { it.isHome(cc) } ?: dev.uem.em.comp.Season.lowerFor(lowers.filter { GameData.regionOf(cc) in GameData.expand(it.region) }, cc, GameData.regionOf(cc))
            ?: lowers.firstOrNull { inRegion(champ, it) } ?: lowers.first()
    }

    /** The lowest independent club of a second league's last split, or null. (Yours too, since 24 Dec 2026: an amateur club can be run and win its way back.) */
    private fun lowest(w: World, l: dev.uem.em.model.League): Team? =
        w.comps.lastOrNull { it.season == w.season && it.leagueId == l.id && it.done }?.placements?.lastOrNull { w.teams[it].parentId < 0 && w.teams[it].kind.isEmpty() && w.teams[it].leagueId == l.id }?.let { w.teams[it] }

    /** An amateur club goes up to a second league; its last independent club makes room (a league of second teams has [GUESTS] places to fill first). */
    private fun goUp(w: World, champ: Team, to: dev.uem.em.model.League, c: Competition): Boolean {
        val down = if (to.academy && to.teamIds.count { w.teams[it].parentId < 0 } < GUESTS) null else lowest(w, to) ?: return false
        promote(w, champ, to, "promoted from the amateur circuit (${c.name})")
        down?.let { relegate(w, it, to) }
        c.entries.add(dev.uem.em.model.QualEntry(champ.id, "promotion:${to.id}", c.id, 0, "promoted to ${to.short}", down?.let { "${it.short} relegated to the amateur circuit" } ?: "an independent club among the second teams", "promoted", w.day))
        w.news.add(News(w.day, "${champ.name} promoted to ${to.short}", "${champ.name} won ${c.name} and join ${to.name}" + (down?.let { "; ${it.name} drop to the amateur circuit." }
            ?: ", as an independent club among the second teams."), listOfNotNull(champ.id, down?.id)))
        return true
    }

    /** The second league nearest to a country no league of the game covers: on its continent (as leagues go), else the strongest. (Three clubs of its own are
     *  enough: on New Year's Day a league can be one short, as its champion has just gone up.) */
    fun nearest(w: World, titleId: String, country: String): dev.uem.em.model.League? {
        val macro = GameData.regions[GameData.regionOf(country)]?.macro
        return w.leagues.filter { it.titleId == titleId && it.tier == 2 && !it.academy && it.until == 0 && it.teamIds.count { id -> w.teams[id].parentId < 0 } >= 3 }
            .maxWithOrNull(compareBy({ l -> GameData.expand(l.region).any { GameData.regions[it]?.macro == macro } }, { dev.uem.em.comp.Season.leagueStrength(it) }))
    }

    /** A promotion series against a top league's last club was won by an amateur club ([dev.uem.em.comp.Season.applyPromotions]). */
    internal fun toTop(w: World, champ: Team, upper: dev.uem.em.model.League, how: String) = promote(w, champ, upper, "promoted from the amateur circuit ($how)")
    /** ... and the club that lost it has no second league to go to. */
    internal fun toAmateur(w: World, down: Team, from: dev.uem.em.model.League) = relegate(w, down, from)

    /**
     * Season end. The way up from the amateur leagues:
     * * each top league's Amateur Championship winner joins the league below it ([above]); the lowest-placed independent
     *   club there drops to the amateur circuit;
     * * the World Amateur Finals winner, when no league of the game covers its country, joins the second league nearest to it
     *   ([nearest]).
     * University graduates leave college; struggling amateur clubs fold and new ones form.
     *
     * In parts, so that the app answers in between: a quarter of a second in one go in a career of seven games.
     */
    fun seasonEndParts(w: World): Sequence<Unit> = sequence {
        val rng = Rng.derive(w.seed, "circuit-season", w.season)
        for (c in w.comps) {
            if (c.season != w.season || c.circuit != AMATEUR || !c.defKey.endsWith("amchamp") || !c.done) continue
            val champ = w.teams.getOrNull(c.placements.firstOrNull() ?: -1) ?: continue
            if (champ.kind != AMATEUR) continue
            val upper = w.leagues.firstOrNull { it.id.toString() == c.defKey.split(':').getOrNull(1)?.removePrefix("L") } ?: continue
            goUp(w, champ, above(w, upper, champ) ?: continue, c)
        }
        for (c in w.comps) {
            if (c.season != w.season || !c.defKey.endsWith(":amworld") || !c.done) continue
            val champ = w.teams.getOrNull(c.placements.firstOrNull() ?: -1)?.takeIf { it.active && it.kind == COUNTRY && circuitOf(w, it) == null } ?: continue
            goUp(w, champ, nearest(w, c.titleId, Amateur.home(w, champ)) ?: continue, c)
        }
        yield(Unit)
        for (p in w.players) if (p.enrolled.isNotBlank() && Dates.ageAt(p.birth, w.day) >= 24 && rng.chance(0.5)) p.enrolled = ""
        // Amateur clubs out of money fold; another club of their region takes the place.
        val ctx = GenCtx(w, rng)
        val waiting = HashMap<String, MutableList<Pair<Team, PastTeams.Entry>>>()
        fun past(id: String) = waiting.getOrPut(id) { PastTeams.waiting(w, id).toMutableList() }
        for (team in w.teams.toList()) {
            if (!team.active || team.kind != AMATEUR || w.isUserTeam(team.id)) continue
            val org = w.orgs[team.orgId]
            if (org.balance >= 0 && !(team.elo < 1050 && rng.chance(0.15))) continue
            fold(w, team)
            val league = circuitOf(w, team) ?: continue
            if (ctx.handles.isEmpty()) for (p in w.players) ctx.handles.add(p.handle.lowercase())
            val nt = amateurClub(w, ctx, Catalogue.get(team.titleId), league, past(team.titleId).also { l -> l.removeAll { it.first.id == team.id } }, rng)
            w.news.add(News(w.day, "${team.name} fold", "${team.name} leave the amateur circuit; ${nt.name} take their place.", listOf(team.id, nt.id)))
            yield(Unit)
        }
        // Clubs that went up leave the circuit: new community clubs form, so every region keeps its circuit (a circuit of
        // two clubs could not play its championship).
        if (w.teams.any { it.kind == AMATEUR }) for (id in w.titles) yieldAll(topUpParts(w, id, rng, ctx, past(id)))
        // Every top league has its University League (careers from before 23 Dec 2026 had it in two regions of three games;
        // for a league founded or split off this season change see [found]).
        if (developed(w)) for (id in w.titles) {
            val made = ArrayList<Team>()
            for (l in tops(w, id)) if (homes(w, id, l).isNotEmpty()) repeat(maxOf(0, UNIVERSITIES - teamsOf(w, id, l, COLLEGIATE).size)) {
                if (ctx.handles.isEmpty()) for (p in w.players) ctx.handles.add(p.handle.lowercase())
                made.add(newTeam(w, ctx, Catalogue.get(id), l, COLLEGIATE, rng))
            }
            yield(Unit)
            if (made.isNotEmpty()) w.news.add(News(w.day, "${dev.uem.em.core.counted(made.size, "university", "universities")} ${if (made.size == 1) "joins" else "join"} the ${Catalogue.get(id).short} University Leagues",
                "New for ${w.season + 1}: ${made.joinToString(", ") { w.orgs[it.orgId].name }}.", made.map { it.id }.take(8)))
        }
    }

    /** A development club stops playing: its players and staff are free. A team of the past is a record again and can come back. */
    private fun fold(w: World, team: Team) {
        endAcademy(w, team)
        team.active = false
        team.roster.clear(); team.lineup = Lineups.auto(w, team)
        for (s in Staffing.members(w, team)) Staffing.release(w, s, "club folded", severance = false)
        if (PastTeams.find(team) != null) team.kind = ""
    }

    /** The academy of a club that is no professional one any more. At the turn of the year it goes a moment later, with the new season's other moves ([Academies.giveUp]). */
    private fun endAcademy(w: World, team: Team) { if (!dev.uem.em.comp.Season.over(w)) Academies.of(w, team)?.let { Academies.close(w, it, "released (club relegated)") } }

    /** A club of the league's region: the same region, one of its sub-regions, or a multi-region circuit that covers it (APN-PCS.JP.VN covers PCS). */
    private fun inRegion(t: Team, l: dev.uem.em.model.League) = t.region == l.region || t.region in dev.uem.em.data.GameData.expand(l.region) || l.region in dev.uem.em.data.GameData.expand(t.region)

    /** An amateur club goes up ([note]: how): it turns semi-professional (its players now sign contracts with it). */
    internal fun promote(w: World, champ: Team, lower: dev.uem.em.model.League, note: String) {
        // Retired players (retirements are decided at the season's end, before seats are filled) are not signed, nor is anybody who has agreed to join another club.
        champ.roster.removeAll { w.players[it].let { p -> p.retired || p.titleId != champ.titleId || (p.teamId < 0 && p.preContractTeam >= 0 && p.preContractTeam != champ.id) } }
        champ.lineup = Lineups.auto(w, champ)
        champ.kind = ""
        champ.leagueId = lower.id; lower.teamIds.add(champ.id)
        champ.dataNote = PastTeams.find(champ)?.let { "${PastTeams.note(it)}. ${note.replaceFirstChar { x -> x.uppercase() }}" } ?: if (champ.real) note.replaceFirstChar { x -> x.uppercase() } else "Fictional club $note"
        for (pid in champ.roster) { val p = w.players[pid]; if (p.teamId < 0) { p.teamId = champ.id; p.contractEnd = w.season + 2; p.salary = Economy.expectedSalary(p, region = champ.region) * 0.4; Holds.onJoin(w, p, champ); Contracts.record(w, p, "signed (promoted club)"); p.career.add(CareerEntry(w.season + 1, w.day, champ.id, "signed (promoted club)")) } }
        AmateurJobs.backing(w, champ, lower)
        Career.moved(w, champ, true, lower.short)
    }

    /** A lower-league club drops to the amateur circuit: its players' contracts end, and the staff of a professional club leave with them. */
    private fun relegate(w: World, down: Team, lower: dev.uem.em.model.League) {
        lower.teamIds.remove(down.id); down.leagueId = -1; down.kind = AMATEUR
        down.dataNote = "Relegated to the amateur circuit (${lower.short} ${w.season})"
        if (!w.isUserTeam(down.id)) endAcademy(w, down)
        for (pid in down.roster.toList()) { val p = w.players[pid]; if (p.teamId == down.id) { Contracts.ended(w, p, down.id, "released (club relegated)"); p.teamId = -1; p.contractEnd = 0; p.salary = 0.0; p.career.add(CareerEntry(w.season + 1, w.day, -1, "released (club relegated)")) } }
        if (!w.isUserTeam(down.id)) Staffing.trim(w, down, "club relegated")
        AmateurJobs.wentDown(w, down, lower)
        Career.moved(w, down, false, "the amateur leagues")
    }

    /** The amateur club that would take a free place in a league: the best of the region's circuit (amateur points, then Elo), else of its countries' amateur leagues. */
    internal fun next(w: World, l: dev.uem.em.model.League, points: Map<Int, Double> = amateurPoints(w, w.season, l.titleId)): Team? {
        val size = Catalogue.get(l.titleId).teamSize
        return w.teams.filter { it.active && it.titleId == l.titleId && it.kind == AMATEUR && it.parentId < 0 && inRegion(it, l) && takes(w, l, Amateur.home(w, it)) && it.roster.count { pid -> !w.players[pid].retired } >= size }
            .maxWithOrNull(compareBy<Team>({ points[it.id] ?: 0.0 }, { it.elo })) ?: Amateur.riser(w, l)
    }

    /**
     * Seats: every independent lower league starts the new season with as many clubs as it had (unless a reform
     * changes that when the calendar is drawn). Promotion to a top league fed by several lower leagues sends the
     * relegated club home, and second teams follow their parents, so a lower league can come up short or over:
     * short, the best amateur clubs of its own region (amateur points, then Elo) go up; over, its last clubs drop
     * to the amateur circuit. [before]: league sizes when the season ended.
     */
    fun rebalance(w: World, before: Map<Int, Int>) {
        val pts = HashMap<String, Map<Int, Double>>()
        for (l in w.leagues) {
            if (l.tier < 2 || l.academy || l.until > 0) continue
            val want = before[l.id] ?: continue
            var guard = 0
            while (l.teamIds.size < want && guard++ < 6) {
                val pick = next(w, l, pts.getOrPut(l.titleId) { amateurPoints(w, w.season, l.titleId) }) ?: break
                promote(w, pick, l, "promoted from the amateur circuit (a free place in ${l.short}, ${w.season})")
                w.news.add(News(w.day, "${pick.name} promoted to ${l.short}", "${pick.name} take a free place in ${l.name} (a club left the league at the end of the season).", listOf(pick.id)))
            }
            guard = 0
            while (l.teamIds.size > want && guard++ < 6) {
                // The club that finished lowest in the league's last completed season (at a rollover that is the season
                // just ended); never a club that only joined the league now (promoted, relegated into it), if any other can go.
                val stayed = { id: Int -> w.teams[id].history.lastOrNull()?.leagueId == l.id }
                val table = w.comps.filter { it.leagueId == l.id && it.done }.maxByOrNull { it.season * 1000 + it.id }?.placements
                val ok = { id: Int -> id in l.teamIds && w.teams[id].parentId < 0 && w.teams[id].kind.isEmpty() && !w.isUserTeam(id) }
                val last = table?.lastOrNull { ok(it) && stayed(it) }
                    ?: l.teamIds.filter { ok(it) && stayed(it) }.minByOrNull { w.teams[it].elo }
                    ?: table?.lastOrNull { ok(it) }
                    ?: l.teamIds.filter { w.teams[it].parentId < 0 && !w.isUserTeam(it) }.minByOrNull { w.teams[it].elo } ?: break
                val down = w.teams[last]
                relegate(w, down, l)
                w.news.add(News(w.day, "${down.name} drop to the amateur circuit", "${l.name} keeps $want clubs: ${down.name} go down.", listOf(down.id)))
            }
        }
    }

    /**
     * Whether a free place in a league is open to a country's clubs: in a country's own league to its own, in a regional one to every country of the region
     * that has no league of its own on that level (once the Philippines have left the Southeast Asian league, their clubs go up into theirs).
     */
    internal fun takes(w: World, l: dev.uem.em.model.League, country: String): Boolean =
        if (l.country.isNotEmpty()) l.isHome(country)
        else w.leagues.none { it.id != l.id && it.titleId == l.titleId && it.until == 0 && !it.academy && it.tier <= l.tier && it.country == country }

    // ------------------------------------------------------------------ scouting evidence

    class Evidence(val games: Int, val rating: Double, val oppElo: Double, val events: Int, val confidence: String)

    /** What a player's development-circuit matches show (sample size and level of opposition, not hidden ratings). */
    fun evidence(w: World, p: Player): Evidence? {
        val sum = EvidenceSum()
        for (c in w.comps) if (c.circuit.isNotBlank()) c.pstats[p.id]?.let { sum.add(it, w, c) }
        return sum.result()
    }

    private class EvidenceSum { var games = 0; var r = 0.0; var opp = 0.0; var events = 0
        fun add(s: dev.uem.em.model.CompStats, w: World, c: Competition, elo: Double = oppElo(w, c)) { games += s.gp; r += s.r; opp += elo * s.gp; events++ }
        fun result(): Evidence? = if (games == 0) null else
            Evidence(games, r / games, opp / games, events, when { games >= 25 && events >= 4 -> "fair"; games >= 10 -> "low"; else -> "very low" })
    }

    private fun oppElo(w: World, c: Competition) = c.teamIds.map { w.teams[it].elo }.average()

    /**
     * The players of a game with the best results in its development circuits ([evidence], at least three games), best
     * first: every circuit event is read once (player by player, the page stood still for half a second in a career of
     * six seasons).
     */
    fun prospects(w: World, titleId: String, max: Int): List<Pair<Player, Evidence>> {
        val sums = HashMap<Int, EvidenceSum>()
        for (i in 0 until w.comps.size) {
            val c = w.comps[i]
            if (c.circuit.isBlank() || c.teamIds.isEmpty()) continue
            val elo = oppElo(w, c)
            for ((pid, s) in c.pstats) sums.getOrPut(pid) { EvidenceSum() }.add(s, w, c, elo)
        }
        return sums.entries.mapNotNull { (pid, sum) ->
            val p = w.players.getOrNull(pid)?.takeIf { it.titleId == titleId && !it.retired } ?: return@mapNotNull null
            sum.result()?.takeIf { it.games >= 3 }?.let { p to it }
        }.sortedWith(compareByDescending<Pair<Player, Evidence>> { it.second.rating }.thenBy { it.first.id }).take(max)
    }
}
