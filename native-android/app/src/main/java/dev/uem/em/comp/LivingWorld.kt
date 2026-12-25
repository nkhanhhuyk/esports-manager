package dev.uem.em.comp

import dev.uem.em.core.Rng
import dev.uem.em.data.GameData
import dev.uem.em.model.CompTier
import dev.uem.em.model.Competition
import dev.uem.em.model.News
import dev.uem.em.model.World
import dev.uem.em.titles.Catalogue
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Host cities for international events: candidate cities in the game's regions bid; the organiser scores
 * venue capacity, infrastructure, audience for the game, cost and continental rotation (published policy),
 * and no city hosts two events at once. Travel and crowd effects apply once when entrants arrive.
 */
object Hosts {
    class City(val name: String, val country: String, val capacity: Int, val infra: Double, val cost: Double, val appeal: Double)

    val CITIES = listOf(
        City("Seoul", "KR", 18, 0.95, 0.7, 0.95), City("Busan", "KR", 10, 0.8, 0.5, 0.7), City("Shanghai", "CN", 18, 0.95, 0.7, 0.9), City("Chengdu", "CN", 12, 0.85, 0.5, 0.8),
        City("Shenzhen", "CN", 14, 0.9, 0.6, 0.8), City("Tokyo", "JP", 15, 0.95, 0.9, 0.85), City("Taipei", "TW", 10, 0.85, 0.5, 0.75), City("Bangkok", "TH", 12, 0.8, 0.4, 0.8),
        City("Ho Chi Minh City", "VN", 10, 0.75, 0.35, 0.8), City("Jakarta", "ID", 14, 0.75, 0.35, 0.9), City("Manila", "PH", 16, 0.75, 0.35, 0.9), City("Kuala Lumpur", "MY", 12, 0.8, 0.4, 0.8),
        City("Singapore", "SG", 10, 0.95, 0.8, 0.8), City("Riyadh", "SA", 18, 0.9, 0.6, 0.7), City("Berlin", "DE", 15, 0.9, 0.7, 0.85), City("Paris", "FR", 16, 0.9, 0.8, 0.9),
        City("London", "GB", 18, 0.95, 0.9, 0.85), City("Madrid", "ES", 14, 0.85, 0.7, 0.8), City("Copenhagen", "DK", 12, 0.9, 0.85, 0.7), City("Istanbul", "TR", 14, 0.8, 0.5, 0.8),
        City("Los Angeles", "US", 18, 0.95, 0.9, 0.85), City("New York", "US", 18, 0.95, 0.95, 0.85), City("Toronto", "CA", 14, 0.9, 0.8, 0.7), City("Mexico City", "MX", 15, 0.8, 0.5, 0.8),
        City("São Paulo", "BR", 16, 0.8, 0.5, 0.9), City("Santiago", "CL", 10, 0.75, 0.45, 0.7), City("Sydney", "AU", 12, 0.9, 0.85, 0.7),
    )

    /** Towns of events announced under their name ("VALORANT Masters Valencia"); they do not bid for others. */
    private val ANNOUNCED = listOf(City("Valencia", "ES", 12, 0.85, 0.6, 0.8), City("Austin", "US", 14, 0.9, 0.75, 0.8))

    /** Every city an event can be played in. */
    val ALL = CITIES + ANNOUNCED

    /** The city an international event carries in its name: it is played there, nobody bids for it. */
    fun namesake(c: Competition): City? =
        if (c.defKey.isEmpty() || c.tier != CompTier.INTERNATIONAL && c.tier != CompTier.WORLDS) null else ALL.firstOrNull { " ${it.name} " in " ${c.name} " }

    /** Sets the host of an event named after its city. */
    fun announced(c: Competition) {
        val city = namesake(c) ?: return
        c.host = "${city.name}, ${city.country}"
        c.hostNote = "${city.name} was announced as the host together with the event."
    }

    /** Careers from versions before 25 Dec 2026: such an event still to come had gone to another city's bid. */
    fun correct(w: World) { for (c in w.comps) if (c.status == 0 && c.host.isNotEmpty()) namesake(c)?.let { if (c.host != "${it.name}, ${it.country}") announced(c) } }

    /** A story's title: "VALORANT Champions 2028: host city Tokyo". */
    const val HOST_CITY = ": host city "

    private fun continent(cc: String) = GameData.continentOf(cc).ifEmpty { "Asia" }

    /** Apply the journey once at opening. Keep the crowd size with the historical event. */
    fun arrive(w:World,c:Competition) {
        if (c.attendance>0 || c.teamIds.isEmpty()) return
        val city=ALL.firstOrNull { "${it.name}, ${it.country}"==c.host } ?: return
        val interest=dev.uem.em.mgmt.Audience.index(w,c.titleId,city.country)
        val capacity=city.capacity*1000
        c.attendance=(capacity*(.35+.005*c.prestige+.2*(interest-1)+.15*city.appeal)).roundToInt().coerceIn(1,capacity)
        val crowd=c.attendance.toDouble()/capacity
        for(tid in c.teamIds) {
            val t=w.teams[tid]
            val cc=t.nationalOf.ifEmpty { t.country.ifEmpty { w.orgs.getOrNull(t.orgId)?.country.orEmpty() } }
            if (cc !in GameData.countries) continue
            val home=cc==city.country
            val travel=if(home) 0.0 else if(continent(cc)==continent(city.country)) 1.0 else 3.0
            for(id in t.roster.distinct()) {
                val p=w.players.getOrNull(id) ?: continue
                if (p.retired) continue
                p.fatigue=(p.fatigue+travel).coerceAtMost(100.0)
                if(home) p.morale=(p.morale+3*crowd).coerceAtMost(100.0)
            }
        }
    }

    /** Cities the game has an audience in (its leagues' regions). */
    fun candidates(w: World, titleId: String): List<City> {
        val regs = w.leagues.filter { it.titleId == titleId && it.tier == 1 && it.until == 0 }.flatMap { GameData.expand(it.region).ifEmpty { listOf(it.region) } }.toSet()
        return CITIES.filter { c -> val r = GameData.countries[c.country]?.region; r != null && r in regs }.ifEmpty { CITIES }
    }

    /**
     * Choose the host of [c] (an international event of the game's calendar): the best-scoring bid, rotation
     * across continents from the event's last two editions, never a city already hosting an event on those days.
     */
    fun choose(w: World, c: Competition) {
        if (c.host.isNotEmpty() || c.defKey.isEmpty()) return
        val rng = Rng.derive(w.seed, "host", c.defKey, c.season)
        // The event's published host policy (a major patch can change it): rotation, the last champion's region, or a permanent home.
        val policy = w.formats[c.titleId]?.hosts?.get(c.defKey.removePrefix("${c.titleId}:")) ?: "rotation"
        val last = w.comps.filter { it.defKey == c.defKey && it.season < c.season && it.host.isNotEmpty() }.maxByOrNull { it.season }
        val dayStart = c.startDay; val dayEnd = c.startDay + 21
        val taken = w.comps.filter { o -> o.id != c.id && o.host.isNotEmpty() && o.startDay < dayEnd && o.startDay + 21 > dayStart }.map { it.host.substringBefore(',') }.toSet()
        if (policy == "fixed" && last != null && last.host.substringBefore(',') !in taken) {
            c.host = last.host
            c.hostNote = "Permanent home (host policy): ${last.host} hosts every edition."
            return
        }
        val champCountry = if (policy == "champion") last?.placements?.firstOrNull()?.let { w.teams[it].let { t -> dev.uem.em.mgmt.Naturalise.clubCountry(w, t) ?: w.orgs[t.orgId].country } } else null
        val champRegion = champCountry?.let { GameData.countries[it]?.region }
        val pop = Catalogue.POPULARITY[c.titleId] ?: emptyMap()
        val past = w.comps.filter { it.defKey == c.defKey && it.season < c.season && it.host.isNotEmpty() }.sortedByDescending { it.season }.take(2)
        val pastContinents = past.map { continent(it.host.substringAfterLast(", ")) }
        val start = c.startDay; val end = c.startDay + 21
        val busy = w.comps.filter { o -> o.id != c.id && o.host.isNotEmpty() && o.startDay < end && o.startDay + 21 > start }.map { it.host.substringBefore(',') }.toSet()
        val bids = candidates(w, c.titleId).filter { it.name !in busy }.map { city ->
            val audience = ((pop[GameData.countries[city.country]?.region ?: ""] ?: 30) / 100.0 * dev.uem.em.mgmt.Audience.index(w,c.titleId,city.country)).coerceIn(0.0, 1.0)
            val rotation = if (policy == "champion") (if (city.country == champCountry) 1.5 else if (champRegion != null && GameData.countries[city.country]?.region == champRegion) 1.0 else 0.0)
                else if (continent(city.country) in pastContinents) 0.0 else 1.0
            val size = (city.capacity / 18.0).coerceAtMost(1.0) * (c.prestige / 100.0) + (1 - c.prestige / 100.0) * 0.6
            city to (0.25 * city.infra + 0.2 * audience + 0.15 * size + 0.15 * city.appeal + 0.2 * rotation - 0.1 * city.cost + rng.float(0.0, 0.05))
        }.sortedByDescending { it.second }.take(4)
        val win = bids.firstOrNull() ?: return
        c.host = "${win.first.name}, ${win.first.country}"
        c.hostNote = "Bids: " + bids.joinToString { "${it.first.name} (${(it.second * 100).roundToInt()})" } + ". Scored on infrastructure 25%, audience 20%, " +
            (if (policy == "champion") "the last champion's home 20%" else "continental rotation 20%") + ", venue 15%, appeal 15%, cost −10%" + (if (policy == "fixed") " (the city chosen now becomes the permanent home)" else "") + "."
        if (c.tier == CompTier.WORLDS || c.prestige >= 60) w.news.add(News(w.day, "${c.name}$HOST_CITY${win.first.name}", "${win.first.name} wins the bid to host ${c.name}${if (bids.size > 1) " ahead of ${bids.drop(1).joinToString { it.first.name }}" else ""}."))
    }
}

/**
 * Prestige of each event family, smoothed over seasons: it follows the quality of its field and its age, a
 * few points a season at most; secondary events stay below the world championship. Each edition keeps the
 * prestige it was created with.
 */
object Prestige {
    fun update(w: World, season: Int) {
        val byKey = w.comps.filter { it.season == season && it.done && it.defKey.isNotEmpty() && it.customId < 0 && it.teamIds.size >= 2 }.groupBy { it.defKey }
        // Take one snapshot for this review. Count every completed edition,
        // but use the first edition's design even when it did not finish.
        val baseByKey = HashMap<String, Double>()
        val completed = HashMap<String, Int>()
        for (event in w.comps) {
            val key = event.defKey
            if (key !in byKey) continue
            baseByKey.putIfAbsent(key, event.prestige.toDouble())
            if (event.done) completed[key] = 1 + (completed[key] ?: 0)
        }
        val topByTitle = HashMap<String, Double>()
        for ((key, list) in byKey) {
            val c = list.first()
            if (c.tier == CompTier.WORLDS) { w.prestige[key] = 100.0; continue }
            val top = topByTitle.getOrPut(c.titleId) {
                w.teams.asSequence().filter { it.titleId == c.titleId && it.active && it.parentId < 0 }
                    .maxOfOrNull { it.elo } ?: 1600.0
            }
            val field = c.teamIds.map { w.teams[it].elo }.sortedDescending().take(8).average()
            val quality = ((field - (top - 600)) / 600).coerceIn(0.0, 1.0)            // 0 weak field … 1 the best teams
            val editions = completed.getValue(key)
            // The family's designed prestige (its first edition's), not the last edition's: no drift season after season.
            val base = baseByKey.getValue(key)
            val target = (base * (0.85 + 0.3 * quality) + minOf(8, editions) * 0.5).coerceAtMost(if (c.tier == CompTier.INTERNATIONAL) 90.0 else 80.0)
            val old = w.prestige[key] ?: base
            val next = old + (target - old).coerceIn(-3.0, 3.0) * 0.5
            w.prestige[key] = next.coerceIn(5.0, 95.0)
        }
    }

    /** The prestige a new edition is created with ([fallback] for a family without a history). */
    fun of(w: World, key: String, fallback: Int): Int = w.prestige[key]?.roundToInt() ?: fallback
}

/**
 * Rivalry cups between the two best-ranked leagues of a game (after the Nations Cup): each league's top four on
 * circuit points, a straight knockout seeded across the leagues. Prestige and pride only — they never count for
 * seeds or circuit points.
 */
object Rivalry {
    /** Series won by each league in an edition: league id → wins. */
    fun score(w: World, c: Competition): Map<Int, Int> {
        val out = HashMap<Int, Int>()
        val leagueOf = c.entries.filter { it.status == "in" }.associate { it.teamId to (it.note.removePrefix("L").toIntOrNull() ?: -1) }
        for (st in c.stages) for (fid in st.fixtureIds) { val f = w.fixtures[fid]; if (f.done && f.winner >= 0) leagueOf[f.winner]?.let { out.merge(it, 1, Int::plus) } }
        return out
    }
}

/**
 * Organisations across the seven games: points from every finished event of their teams (world championship,
 * internationals scaled by prestige, league titles), in a window. "Total" sums every department, "per title"
 * averages over the games the organisation competes in (so a seven-game organisation does not win on volume
 * alone), and the development index counts academy and second-tier results apart.
 */
object OrgRankings {
    class Row(val orgId: Int, val total: Double, val perTitle: Double, val development: Double, val titles: Set<String>, val byTitle: Map<String, Double>, val best: List<Int>)

    private fun points(c: Competition, place: Int): Double {
        val share = when (place) { 0 -> 1.0; 1 -> 0.6; 2, 3 -> 0.35; in 4..7 -> 0.15; else -> 0.0 }
        return share * when (c.tier) { CompTier.WORLDS -> 100.0; CompTier.INTERNATIONAL -> c.prestige * 0.6; CompTier.LEAGUE -> 25.0; else -> 0.0 }
    }

    fun table(w: World, from: Int, to: Int): List<Row> {
        val tot = HashMap<Int, Double>(); val dev = HashMap<Int, Double>(); val by = HashMap<Int, HashMap<String, Double>>(); val best = HashMap<Int, MutableList<Pair<Int, Double>>>()
        for (c in w.comps) {
            if (!c.done || c.season !in from..to || c.customId >= 0 || c.placements.isEmpty() || Season.isEncQualifier(c)) continue
            if (c.teamIds.any { w.teams[it].nationalOf.isNotEmpty() }) continue
            for ((i, tid) in c.placements.withIndex()) {
                val team = w.teams[tid]
                val org = team.orgId
                // Development index: second teams' results and second-tier leagues only (not qualifiers, promotion or rivalry cups).
                if (team.parentId >= 0 || (c.tier == CompTier.CHALLENGER && w.leagues.getOrNull(c.leagueId)?.tier == 2)) {
                    val d = when (i) { 0 -> 5.0; 1 -> 2.0; else -> 0.0 }
                    if (d > 0) dev.merge(org, d, Double::plus)
                    continue
                }
                if (c.tier == CompTier.CHALLENGER) continue
                val p = points(c, i)
                if (p <= 0) continue
                tot.merge(org, p, Double::plus)
                by.getOrPut(org) { HashMap() }.merge(team.titleId, p, Double::plus)
                best.getOrPut(org) { ArrayList() }.add(c.id to p)
            }
        }
        val orgs = (tot.keys + dev.keys).distinct()
        return orgs.map { o ->
            val titles = w.orgs[o].teams.mapNotNull { w.teams.getOrNull(it) }.filter { it.active && it.parentId < 0 && it.nationalOf.isEmpty() }.map { it.titleId }.toSet()
            val t = tot[o] ?: 0.0
            Row(o, t, t / maxOf(1, titles.size), dev[o] ?: 0.0, titles, by[o] ?: emptyMap(), best[o].orEmpty().sortedByDescending { it.second }.take(3).map { it.first })
        }
    }

    /** "6 May 2027": a stable tie-break on the organisation id keeps the order reproducible. */
    fun sorted(rows: List<Row>, mode: Int): List<Row> = rows.sortedWith(compareByDescending<Row> { when (mode) { 1 -> it.perTitle; 2 -> it.development; else -> it.total } }.thenBy { it.orgId })

    @Suppress("unused") private fun close(a: Double, b: Double) = abs(a - b) < 1e-9
}

/**
 * All-star squads: every top league names its all-stars before the all-star event — two players at each position
 * on this season's form (ten in a five-player game), from its clubs' rosters. Their club contracts and registrations
 * stay as they are; the squad steps down when the event ends (as national teams do), and its games are not club
 * results. In the event the squads rotate between games so that every all-star plays ([rotation]).
 */
object AllStars {
    /** All-stars per position. */
    const val PER_ROLE = 2

    // Use the match-day availability and minimum age checks before registering a squad.
    // Registration itself is created after selection, so it cannot be a prerequisite here.
    /** Whether a competition is an all-star event. */
    fun isEvent(c: dev.uem.em.model.Competition) = c.defKey.endsWith(":allstar")

    fun team(w: World, league: dev.uem.em.model.League): dev.uem.em.model.Team {
        val code = "*${league.id}"
        w.teams.firstOrNull { it.nationalOf == code && it.titleId == league.titleId }?.let { return it }
        val org = dev.uem.em.model.Org(w.orgs.size, "${league.short} All-Stars", league.short, "", league.region, rep = 50.0).also { w.orgs.add(it) }
        val team = dev.uem.em.model.Team(w.teams.size, org.id, league.titleId, "${league.short} All-Stars", "${league.short}★", league.region, nationalOf = code)
        team.active = false
        team.dataNote = "All-star squad of ${league.name}: its two best players at each position (this season's form), named before each all-star event; not a club."
        w.teams.add(team); org.teams.add(team.id)
        return team
    }

    fun select(w: World, league: dev.uem.em.model.League, compId: Int): dev.uem.em.model.Team {
        val team = team(w, league)
        team.dataNote = "All-star squad of ${league.name}: its two best players at each position (this season's form), named before each all-star event; not a club."
        val t = Catalogue.get(league.titleId)
        val pool = leaguePool(w, league, team)
        val score = pool.associateWith { dev.uem.em.mgmt.Extras.selectionScore(w, it) }
        val picked = byRole(t, pool, score).flatten().toMutableList()
        // A league short of players at a position fills the squad with its best others.
        val want = t.lineup.size * PER_ROLE
        if (picked.size < want) picked.addAll(pool.filter { it !in picked }.sortedByDescending { score[it] }.take(want - picked.size))
        team.roster.clear(); team.roster.addAll(picked.map { it.id })
        team.active = true
        team.squadFor = compId
        val clubs = league.teamIds.map { w.teams[it] }.sortedByDescending { it.elo }.take(4)
        team.elo = if (clubs.isEmpty()) 1500.0 else clubs.map { it.elo }.average() + 40
        team.lineup = dev.uem.em.sim.Lineups.auto(w, team)
        team.lineupSig = 0
        return team
    }

    /** A league's players a selection can name. */
    private fun leaguePool(w: World, league: dev.uem.em.model.League, team: dev.uem.em.model.Team) = league.teamIds.flatMap { w.teams[it].roster }.distinct().map { w.players[it] }
        .filter { it.titleId == team.titleId && dev.uem.em.sim.Subs.canPlay(w, null, team, it) }

    /** Two per position: players whose main position it is first, then those who play it as their second. */
    private fun byRole(t: dev.uem.em.titles.TitleDef, pool: List<dev.uem.em.model.Player>, score: Map<dev.uem.em.model.Player, Double>): List<List<dev.uem.em.model.Player>> {
        val picked = HashSet<Int>()
        return t.lineup.map { role ->
            val mains = pool.filter { it.id !in picked && it.roles.firstOrNull() == role }.sortedByDescending { score[it] }
            val seconds = pool.filter { it.id !in picked && it.roles.firstOrNull() != role && it.roles.getOrNull(1) == role }.sortedByDescending { score[it] }
            (mains + seconds).take(PER_ROLE).onEach { picked.add(it.id) }
        }
    }

    /** Who would be named today, position by position (a selection's page between events): both all-stars, or a Rivalry Cup squad's player of the position. */
    fun today(w: World, team: dev.uem.em.model.Team): List<dev.uem.em.mgmt.Nations.Likely> {
        val t = Catalogue.get(team.titleId); val code = team.nationalOf
        val league = w.leagues.getOrNull(code.removePrefix("*").removePrefix("R").toIntOrNull() ?: -1)
        val pool = when {
            code.startsWith("*C") -> continentPool(w, team.titleId, code.drop(2)).flatMap { it.roster }.distinct().map { w.players[it] }.filter { it.titleId == team.titleId && dev.uem.em.sim.Subs.canPlay(w, null, team, it) }
            league != null -> leaguePool(w, league, team)
            else -> emptyList()
        }
        if (pool.isEmpty()) return emptyList()
        val all = !code.startsWith("*C") && !code.startsWith("*R")
        if (!all) {
            val named = pickStartersAndSub(w, t, pool).toMutableList()
            return t.lineup.map { r -> dev.uem.em.mgmt.Nations.Likely(r, (named.firstOrNull { it.roles.firstOrNull() == r } ?: named.firstOrNull { it.roles.getOrNull(1) == r })?.also { named.remove(it) }?.id ?: -1, -1) }
        }
        return byRole(t, pool, pool.associateWith { dev.uem.em.mgmt.Extras.selectionScore(w, it) }).mapIndexed { i, l -> dev.uem.em.mgmt.Nations.Likely(t.lineup[i], l.firstOrNull()?.id ?: -1, l.getOrNull(1)?.id ?: -1) }
    }

    // ------------------------------------------------------------------ Rivalry Cup squads

    /**
     * Rivalry Cup squads: a league's (or, in a game without two top leagues, a continent's) five best players, one
     * at each position, and one substitute, on this season's form. A serious contest, not an exhibition: the coach
     * makes the usual substitutions only. Separate from the all-star squads (two per position).
     */
    fun rivalTeam(w: World, titleId: String, code: String, name: String, short: String, region: String, note: String): dev.uem.em.model.Team {
        w.teams.firstOrNull { it.nationalOf == code && it.titleId == titleId }?.let { return it }
        val org = dev.uem.em.model.Org(w.orgs.size, name, short, "", region, rep = 55.0).also { w.orgs.add(it) }
        val team = dev.uem.em.model.Team(w.teams.size, org.id, titleId, name, short, region, nationalOf = code)
        team.active = false
        team.dataNote = note
        w.teams.add(team); org.teams.add(team.id)
        return team
    }

    private fun pickStartersAndSub(w: World, t: dev.uem.em.titles.TitleDef, pool: List<dev.uem.em.model.Player>): List<dev.uem.em.model.Player> {
        val score = pool.associateWith { dev.uem.em.mgmt.Extras.selectionScore(w, it) }
        val picked = ArrayList<dev.uem.em.model.Player>()
        for (role in t.lineup) {
            (pool.filter { it !in picked && it.roles.firstOrNull() == role }.maxByOrNull { score[it] ?: 0.0 }
                ?: pool.filter { it !in picked && it.roles.getOrNull(1) == role }.maxByOrNull { score[it] ?: 0.0 })?.let { picked.add(it) }
        }
        // The substitute (and anyone a short position still needs): the best of the rest.
        picked.addAll(pool.filter { it !in picked }.sortedByDescending { score[it] ?: 0.0 }.take(t.teamSize + 1 - picked.size))
        return picked
    }

    private fun fill(w: World, team: dev.uem.em.model.Team, picked: List<dev.uem.em.model.Player>, compId: Int, elo: Double) {
        team.roster.clear(); team.roster.addAll(picked.map { it.id })
        team.active = true
        team.squadFor = compId
        team.elo = elo
        team.lineup = dev.uem.em.sim.Lineups.auto(w, team)
        team.lineupSig = 0
    }

    /** A league's Rivalry Cup squad. */
    fun rivalLeague(w: World, league: dev.uem.em.model.League, compId: Int): dev.uem.em.model.Team {
        val t = Catalogue.get(league.titleId)
        val team = rivalTeam(w, league.titleId, "*R${league.id}", "${league.short} Select", "${league.short}◆", league.region,
            "${league.name}'s Rivalry Cup squad: its best player at each position and a substitute (this season's form); not a club.")
        val pool = league.teamIds.flatMap { w.teams[it].roster }.distinct().map { w.players[it] }
            .filter { it.titleId == team.titleId && dev.uem.em.sim.Subs.canPlay(w, null, team, it) }
        val clubs = league.teamIds.map { w.teams[it] }.sortedByDescending { it.elo }.take(4)
        fill(w, team, pickStartersAndSub(w, t, pool), compId, if (clubs.isEmpty()) 1500.0 else clubs.map { it.elo }.average() + 50)
        return team
    }

    /** The continent (macro region) of a team's league region. */
    fun continentOf(region: String): String = dev.uem.em.data.GameData.expand(region).firstOrNull()?.let { dev.uem.em.data.GameData.regions[it]?.macro } ?: region

    /** Professional players of a game on clubs of a continent. */
    private fun continentPool(w: World, titleId: String, macro: String) = w.teams.filter { it.titleId == titleId && it.active && it.parentId < 0 && it.nationalOf.isEmpty() && it.leagueId >= 0 && continentOf(it.region) == macro }

    /** The two strongest continents of a game (by their five best players), for a game without two top leagues. */
    fun topContinents(w: World, titleId: String): List<String> {
        val macros = w.teams.filter { it.titleId == titleId && it.active && it.parentId < 0 && it.nationalOf.isEmpty() && it.leagueId >= 0 }.map { continentOf(it.region) }.distinct()
        return macros.sortedByDescending { m -> continentPool(w, titleId, m).flatMap { it.roster }.map { dev.uem.em.mgmt.Extras.selectionScore(w, w.players[it]) }.sortedDescending().take(5).sum() }.take(2)
    }

    /** A continent's Rivalry Cup squad (a game without two top leagues). */
    fun rivalContinent(w: World, titleId: String, macro: String, compId: Int): dev.uem.em.model.Team {
        val t = Catalogue.get(titleId)
        val name = dev.uem.em.data.GameData.macroName(macro)
        val team = rivalTeam(w, titleId, "*C$macro", "$name Select", "${macro.take(4).uppercase()}◆", macro,
            "$name's Rivalry Cup squad: the continent's best player at each position and a substitute (this season's form); not a club.")
        val clubs = continentPool(w, titleId, macro)
        val pool = clubs.flatMap { it.roster }.distinct().map { w.players[it] }
            .filter { it.titleId == team.titleId && dev.uem.em.sim.Subs.canPlay(w, null, team, it) }
        fill(w, team, pickStartersAndSub(w, t, pool), compId, clubs.sortedByDescending { it.elo }.take(4).map { it.elo }.average().takeIf { !it.isNaN() }?.plus(50) ?: 1500.0)
        return team
    }

    /**
     * The all-stars at each position for game `game` of a series (0-based), or null to keep the lineup: the first
     * game the best at each position; from the second game the squad rotates (the other all-star at each position,
     * then mixed lineups), whatever the results, so every all-star plays. `available` are the squad's players who can
     * play in this series, in squad order.
     */
    fun rotation(t: dev.uem.em.titles.TitleDef, available: List<dev.uem.em.model.Player>, current: List<Int>, game: Int): List<Int>? {
        if (game <= 0) return null
        val out = current.toMutableList()
        val used = HashSet<Int>()
        for ((slot, role) in t.lineupRoles.withIndex()) {
            if (slot >= out.size) break
            // The position's own all-stars (main position) first; others who play it only if there are none.
            val cands = available.filter { it.roles.firstOrNull() == role.id && it.id !in used }.map { it.id }
                .ifEmpty { available.filter { dev.uem.em.sim.Subs.plays(it, role.id) && it.id !in used }.map { it.id } }
            if (cands.isEmpty()) { if (out[slot] >= 0) used.add(out[slot]); continue }
            // Game 2: the second all-star everywhere; then the positions take turns (half the lineup changes each game).
            val k = if (game == 1) 1 else game + slot
            val pick = cands[k % cands.size]
            out[slot] = pick; used.add(pick)
        }
        return if (out.toSet().size == out.size) out else null
    }
}

