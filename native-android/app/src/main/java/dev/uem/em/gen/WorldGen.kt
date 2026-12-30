package dev.uem.em.gen

import dev.uem.em.comp.Season
import dev.uem.em.core.Dates
import dev.uem.em.core.Rng
import dev.uem.em.core.clamp
import dev.uem.em.data.DataSource
import dev.uem.em.data.GameData
import dev.uem.em.model.CareerEntry
import dev.uem.em.model.League
import dev.uem.em.model.Org
import dev.uem.em.model.Player
import dev.uem.em.model.Attrs
import dev.uem.em.sim.Ratings
import kotlinx.serialization.json.double
import dev.uem.em.model.Team
import dev.uem.em.model.World
import dev.uem.em.sim.Lineups
import dev.uem.em.titles.Catalogue
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.text.Normalizer
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * New world: the real leagues, teams and players of the snapshot (src/data/real), fictional leagues
 * where no real data covers a popular region, real teams without a league place (dormant) and their
 * former players as free agents, a free-agent pool and prospects. Ported from the web version.
 */
object WorldGen {
    private fun JsonObject.str(k: String) = this[k]?.jsonPrimitive?.contentOrNull
    private fun norm(s: String) = Normalizer.normalize(s.lowercase(), Normalizer.Form.NFKD).replace(Regex("[^a-z0-9]"), "")

    private val AMER = "AMER-NA.LATN.LATS.BR"
    private val EMEA = "EMEA-EUW.EUE.CIS.MENA.AFR"
    private val LEAGUE_REGION = mapOf(
        "mpl-id" to "ID", "mpl-ph" to "PH", "lol-lck" to "KR", "lol-lpl" to "CN", "lol-lec" to "EMEA-EUW.EUE.CIS.MENA", "lol-lcs" to "NA", "lol-cblol" to "BR", "lol-lcp" to "APN-PCS.JP.VN", "lol-ljl" to "JP", "lol-pcs" to "PCS", "lol-vcs" to "VN",
        // National and regional leagues below the top leagues (22 Dec 2026): LoL's from lolesports.com, VALORANT's Challengers from vlr.gg.
        "lol-lfl" to "EUW", "lol-les" to "EUW", "lol-prm" to "EUW", "lol-rl" to "EUE", "lol-tcl" to "MENA", "lol-al" to "MENA",
        "lol-nacl" to "NA", "lol-lrn" to "LATN", "lol-cd" to "BR", "lol-lrs" to "LATS",
        "val-na" to "NA", "val-latn" to "LATN", "val-lats" to "LATS", "val-br" to "BR", "val-fr" to "EUW", "val-es" to "EUW", "val-dach" to "EUW",
        "val-ne" to "EUE", "val-tr" to "MENA", "val-mena" to "MENA", "val-kr" to "KR", "val-jp" to "JP", "val-sea" to "APS-VN.TH.ID.PH.MYSG.OCE",
        "val-sa" to "SA", "val-cn" to "CN",
        "vct-americas" to AMER, "vct-emea" to EMEA, "vct-pacific" to "APN-KR.JP.PCS.VN.TH.ID.PH.MYSG.SA.OCE", "vct-china" to "CN",
        "cs2-vrs-europe" to EMEA, "cs2-vrs-americas" to AMER, "cs2-vrs-asia" to "APS-CN.KR.JP.PCS.MYSG.OCE.SA.ID.PH.TH.VN",
        "wr-sea-pi" to "APS-PH.ID", "wr-sea-m" to "APS-MYSG.TH.VN.OCE.SA", "wr-emea" to EMEA,
    )
    private val DOTA_GROUP = mapOf(
        "EU" to Triple("EMEA-EUW.EUE.CIS.MENA", "Dota 2 Europe & CIS League", "D2 EU"),
        "CN" to Triple("CN", "Dota 2 China League", "D2 CN"),
        "SEA" to Triple("APS-MYSG.PH.ID.TH.VN.OCE.SA", "Dota 2 Southeast Asia League", "D2 SEA"),
        "AM" to Triple(AMER, "Dota 2 Americas League", "D2 AM"),
    )
    /**
     * Dota 2's data estimate a team's region from the servers of its last matches, which says "Europe" of whoever has just played there.
     * These are at home elsewhere: they play in the league of their own part of the world.
     */
    private val DOTA_ABROAD = mapOf("Team Resilience" to "CN", "Team Nemesis" to "PH")
    private val CS2_NAME = mapOf("cs2-vrs-europe" to ("CS2 Europe League" to "CS EU"), "cs2-vrs-americas" to ("CS2 Americas League" to "CS AM"), "cs2-vrs-asia" to ("CS2 Asia-Pacific League" to "CS AP"))
    private val ORG_ALIAS = mapOf("navi" to "natusvincere", "rrqhoshi" to "rrq", "rexregumqeon" to "rrq", "teamliquidph" to "liquid", "teamliquidid" to "liquid")
    private val ORG_NOISE = Regex("\\b(team|esports?|e-sports|gaming|club|pro|by vit|alienware|kia|movistar|beijing|shenzhen|suzhou|xi'an|shanghai|hangzhou|chengdu|wuhan|guangzhou|ph|id|indonesia|philippines)\\b")

    fun orgKey(name: String): String {
        val k = Normalizer.normalize(name.lowercase(), Normalizer.Form.NFKD).replace(Regex("\\p{M}"), "").replace(ORG_NOISE, " ").replace(Regex("[^a-z0-9]"), "")
        return ORG_ALIAS[k] ?: k.ifEmpty { name.lowercase() }
    }

    /**
     * Clubs of one game that only share their name with a club of another: Dota 2's Team Nemesis (South-East Asia) and Counter-Strike's
     * Nemesis (Russia), Counter-Strike's Legacy (Brazil) and Australia's Legacy Esports, its Echo (Italy) and the Philippines' ECHO, its
     * Rebels (Poland) and Spain's Rebels Gaming, a BARCA of Brazil and Barcelona's, Japan's VeLocitY and India's Velocity Gaming, a Fox
     * Gaming in Tunisia and one in Chile. They are organisations of their own (one page showed both as one club).
     */
    private val NAMESAKES = setOf("dota2|nemesis", "cs2|legacy", "cs2|echo", "cs2|rebels", "cs2|barca", "lol|velocity", "valorant|fox")

    /** Whether the club of this name in this game has nothing to do with its namesakes in the others. */
    fun namesake(titleId: String, name: String): Boolean = "$titleId|${orgKey(name)}" in NAMESAKES

    /** The key of the organisation behind a club of one game. */
    fun orgKey(titleId: String, name: String): String = orgKey(name).let { if ("$titleId|$it" in NAMESAKES) "$it.$titleId" else it }

    private fun cleanOrg(s: String) = s.replace(Regex("^(Beijing|Shenzhen|Suzhou|Xi'an|Shanghai|Hangzhou|Chengdu|Wuhan|Guangzhou|Chongqing|Shaanxi)\\s+", RegexOption.IGNORE_CASE), "").trim()
    private fun shortOf(name: String, fallback: String?) = (fallback?.ifBlank { null } ?: name).replace(Regex("\\s+"), "").take(6).uppercase()
    private fun valid(cc: String?): String? = cc?.uppercase()?.takeIf { GameData.countries.containsKey(it) }

    private val NAT_ALIAS = mapOf("thai" to "TH", "england" to "GB", "uk" to "GB", "laos" to "LA", "myanmar" to "MM", "india" to "IN", "korea" to "KR", "vietnam" to "VN", "philippines" to "PH", "usa" to "US",
        "south korea" to "KR", "united states" to "US", "united kingdom" to "GB", "czech republic" to "CZ", "czechia" to "CZ", "hong kong" to "HK", "taiwan" to "TW", "russia" to "RU", "turkey" to "TR", "united arab emirates" to "AE", "palestine" to "PS", "dominican republic" to "DO")

    fun countryCode(name: String?): String? {
        if (name.isNullOrBlank()) return null
        val s = name.split(',')[0].trim()
        if (s.length == 2) valid(s)?.let { return it }
        val lc = s.lowercase()
        val code = NAT_ALIAS[lc] ?: GameData.countries.values.firstOrNull { it.name.lowercase() == lc }?.code
        return valid(code)
    }

    private class Facts(val name: String?, val cc: String?, val birth: String?, val birthYear: Int?, val role: String?, val src: String, val cc2: String? = null)

    private lateinit var facts: Map<String, Facts>

    private class Build(val ctx: GenCtx, val src: DataSource) {
        val world get() = ctx.world
        val rng get() = ctx.rng
        val realOrgs = HashMap<String, Org>()
        val nameRank = HashMap<Int, Int>()
        /** The real teams of the past that have no league place yet, by game, best known first (none in a made-up world). */
        val past = HashMap<String, MutableList<PastTeams.Entry>>()
        /** Those that have one, by the names the records know them by: "game|name" → the name in this world. */
        val placed = HashMap<String, String>()
        /** Real teams the snapshot listed fewer than a full lineup for (filled from real free agents). */
        val short = ArrayList<Team>()
        /** Real teams that wait for the league of their own region ([DOTA_ABROAD]). */
        val abroad = ArrayList<JsonObject>()
        /** Curated ratings (assets/ratings.json): team strength and star players, the same in every save. */
        val teamRating = HashMap<String, Double>()
        val playerRating = HashMap<String, DoubleArray>()
        /** A running career ([joinLeagues]): listed players it does not take (they are in it already, or too old by now). */
        var leaveOut: (String, String) -> Boolean = { _, _ -> false }
        /** ... and organisations it has already: their name, supporters and money are the career's. */
        var firstOrg = 0
    }

    private fun loadRatings(b: Build) {
        val j = runCatching { Json.parseToJsonElement(b.src.read("ratings.json")).jsonObject }.getOrNull() ?: return
        j["teams"]?.jsonObject?.forEach { (title, m) -> m.jsonObject.forEach { (k, v) -> b.teamRating["$title|${k.lowercase()}"] = v.jsonPrimitive.double } }
        j["players"]?.jsonObject?.forEach { (title, m) -> m.jsonObject.forEach { (k, v) -> b.playerRating["$title|${norm(k)}"] = v.jsonArray.map { it.jsonPrimitive.double }.toDoubleArray() } }
    }

    /** A real player's own random stream: the same player gets the same attributes in every save. */
    private fun realCtx(b: Build, titleId: String, handle: String) = GenCtx(b.world, Rng.of("real|$titleId|${norm(handle)}"))

    /** Curated rating override: current ability (and potential) for a known player. */
    private fun curate(b: Build, p: Player) {
        val r = b.playerRating["${p.titleId}|${norm(p.handle)}"] ?: return
        val t = Catalogue.get(p.titleId)
        val role = t.role(p.mainRole)
        // Shift every non-development attribute until the rating matches the curated value.
        for (it in 0 until 8) {
            val e = Ratings.effectiveness(p, t, role)
            val delta = r[0] - e
            if (kotlin.math.abs(delta) < 0.3) break
            // Attributes and the game / role / character or weapon proficiencies all move toward the target.
            for (i in 0 until Attrs.COUNT) if (Attrs.ALL[i].group != dev.uem.em.model.AttrGroup.Development) p.attrs[i] = clamp(p.attrs[i] + delta / 0.66, 1.0, 99.0).roundToInt().toDouble()
            p.profTitle[t.id] = clamp((p.profTitle[t.id] ?: 60.0) + delta, 1.0, 99.0).roundToInt().toDouble()
            val rk = "${t.id}:${role.id}"
            p.profRole[rk] = clamp((p.profRole[rk] ?: 60.0) + delta, 1.0, 99.0).roundToInt().toDouble()
            for (k in p.profChar.keys.toList().sortedByDescending { p.profChar[it] }.take(5)) p.profChar[k] = clamp(p.profChar[k]!! + delta, 1.0, 99.0).roundToInt().toDouble()
            for (k in p.profWeapon.keys.toList()) p.profWeapon[k] = clamp(p.profWeapon[k]!! + delta, 1.0, 99.0).roundToInt().toDouble()
            p.attrVersion++
        }
        p.ca = Ratings.computeCA(p, t)
        p.pa = maxOf(p.ca, r.getOrElse(1) { p.pa })
        p.rep = clamp((p.ca - 50) * 2 + 8, 1.0, 99.0).roundToInt().toDouble()
    }

    fun create(src: DataSource, seed: String, name: String, startDay: Int = Dates.today(), titles: List<String> = Catalogue.IDS, fictional: Boolean = false, regional: Boolean = true, past: Boolean = true, national: Boolean = true): World {
        Catalogue.init(src)
        GameData.init(src)
        val y = Dates.year(startDay)
        val season = if (Dates.month(startDay) >= 11) y + 1 else y
        val world = World(seed = seed, name = name, day = startDay, season = season, titles = titles, fictional = fictional)
        // The past teams come last (below), not in the set-up of older saves. Those that have a league place have it from the start.
        world.histTeams = 2
        // (Tests: [past] = false makes a career as versions before that did, with made-up clubs in the leagues.)
        world.pastPlaces = if (past) 1 else 0
        // Heroes for another position are picked up once every team stands (below): a real second team is rated by its club's
        // first team, whose strength must be the same in every career.
        world.softLanes = 1
        world.firstSeason = season
        world.moreLeagues = if (national && regional) 1 else 0
        world.clubHomes = 1
        world.metaRule = 1
        Catalogue.applyCustom(world)
        val ctx = GenCtx(world, Rng.of("$seed|world"))
        val b = Build(ctx, src)
        if (!fictional && past) for (id in titles) b.past[id] = PastTeams.of(id).toMutableList()
        loadFacts(src)
        loadRatings(b)
        val rosters = Json.parseToJsonElement(src.read("rosters.json")).jsonObject
        val wild = Json.parseToJsonElement(src.read("wildrift.json")).jsonObject
        val snapLeagues = (rosters["leagues"]!!.jsonArray + wild["leagues"]!!.jsonArray).map { it.jsonObject }
            // (Tests: [national] = false makes a career as versions before 22 Dec 2026 did, without the leagues [joinLeagues] brings.)
            .filter { national || (it["tier"]?.jsonPrimitive?.intOrNull ?: 1) < 2 || it.str("league_id") in EARLY }
        val wrTeams = wild["teams"]!!.jsonArray.map { it.jsonObject }
        // Special additions (special.json): teams added at the player's request, labelled on their team page.
        val special = runCatching { Json.parseToJsonElement(src.read("special.json")).jsonObject["teams"]!!.jsonArray.map { it.jsonObject } }.getOrDefault(emptyList())
        for (st in special) st["team_rating"]?.jsonPrimitive?.doubleOrNull?.let { b.teamRating["${st.str("title_id")}|${st.str("name")!!.lowercase()}"] = it }
        val snapTeams = rosters["teams"]!!.jsonArray.map { it.jsonObject } + wrTeams.filter { it.str("league_id") != null }
        // Added after everything else, so the rest of the world is generated exactly as without them.
        val extra = if (fictional) emptyList() else special.filter { sp -> sp.str("title_id") in titles && snapTeams.none { it.str("title_id") == sp.str("title_id") && it.str("name").equals(sp.str("name"), ignoreCase = true) } }
        val extraTeams = extra.map { "${it.str("title_id")}|${it.str("name")!!.lowercase()}" }.toSet()
        if (!fictional) for (st in snapTeams + wrTeams + extra) for (n in listOfNotNull(st.str("org"), st.str("name"))) ctx.orgWords.add(GameData.clubWord(n))
        // No made-up club with the name of a real club of the past, either.
        if (!fictional) for (id in Catalogue.IDS) for (e in PastTeams.of(id)) ctx.orgWords.add(GameData.clubWord(e.name))
        val extraPlayers = extra.flatMap { st -> st["roster"]!!.jsonArray.mapNotNull { r -> r.jsonObject.str("handle")?.let { "${st.str("title_id")}|${it.lowercase()}" } } }.toSet()
        for (id in titles) {
            val t = Catalogue.get(id)
            val pop = Catalogue.POPULARITY[id]!!
            var regions = planLeagueRegions(pop)
            val mine = if (fictional) emptyList() else snapTeams.filter { it.str("title_id") == id }
            if (mine.isNotEmpty()) {
                if (id == "dota2") b.abroad.addAll(mine.filter { it.str("name") in DOTA_ABROAD })
                val covered = buildRealTitle(b, id, snapLeagues, mine - b.abroad.toSet())
                regions = regions.filter { lr -> GameData.expand(lr.first).none { it in covered } }.take(2)
            }
            regions.forEachIndexed { idx, (region, strength0) -> fictionalLeague(b, id, region, strength0, idx == 0 || (fictional && idx == 1)) }
            // (Tests: [regional] = false leaves the parts of the world without a league as they were before 22 Dec 2026.)
            if (regional) regionalLeagues(b, id)
            // (Nobody is left out when their part of the world has no league: the game's first one takes them.)
            for (st in b.abroad) world.leagues.first { it.titleId == id }.let { l -> createRealTeam(b, st, l, b.teamRating["$id|${st.str("name")!!.lowercase()}"] ?: 70.0) }
            b.abroad.clear()
            if (t.characters.isEmpty() && !t.isMoba) Unit
        }
        if (!fictional) addHistory(b, wrTeams.filter { it.str("league_id") == null }, extraTeams, extraPlayers)
        fillShortRosters(b)
        freeAgents(b)
        for (st in extra) addSpecialTeam(b, st, snapLeagues)
        for (team in world.teams) {
            team.lineup = Lineups.auto(world, team)
            team.elo = (1500 + (Lineups.strength(world, team) - 65) * 18).roundToInt().toDouble()
        }
        dev.uem.em.mgmt.Economy.ensureSetup(world, src)
        seedAcademies(world)
        // The LEC is franchised: its national and regional leagues play for EMEA Masters, not for a place in it (a league
        // review can open it to promotion later).
        world.leagues.firstOrNull { it.titleId == "lol" && it.real && it.short == "LEC" }?.let { dev.uem.em.comp.Formats.of(world, "lol").proRel[it.id] = false }
        if (!fictional) applyRealAcademies(b)
        world.softLanes = 0
        dev.uem.em.titles.LaneFit.begin(world)
        for (id in titles) world.poolTarget[id] = world.players.count { !it.retired && it.titleId == id }
        // After the pool's target size: these extra veterans retire over the seasons without a matching youth boom.
        if (!fictional) { PastTeams.apply(world); addPastRosterPlayers(b); Brands.join(world) }
        // A past team that an organisation of today has again stands behind its other teams: pages, crests and the schedule
        // strip open with the first one (T1's Wild Rift team of 2022 came before its League team).
        for (o in world.orgs) if (o.teams.size > 1) o.teams.sortBy { if (PastTeams.find(world.teams[it]) != null) 1 else 0 }
        Season.plan(world, season)
        // The level this world's ratings are held to (see mgmt.Standard).
        dev.uem.em.mgmt.Standard.start(world)
        // (The players the second teams start with are rosters, not moves: a thousand of them hid a first season's real ones.)
        world.transfers.clear()
        world.rebuildSchedule()
        return world
    }

    // ------------------------------------------------------------------ leagues for a running career

    private var source: DataSource? = null
    fun open(src: DataSource) { source = src }

    /** Second-tier leagues that careers had before the national and regional ones came (22 Dec 2026). */
    private val EARLY = setOf("lol-ljl", "lol-pcs", "lol-vcs")
    /** Listed players older than this when their league joins have stopped playing. */
    private const val STOPPED = 29

    /**
     * The national and regional professional leagues that new careers start with (22 Dec 2026) join a career from an older
     * version, once, when a season changes (the owner, 24 Dec 2026; [World.moreLeagues]):
     *
     * * the real ones of the roster data (France's LFL, Challengers Brazil, Counter-Strike's Nordic league ...) with their real
     *   clubs. A club the career knows from before plays again under its own record; a second team of a club that is there
     *   (Karmine Corp Blue) moves over with its players; a club that plays elsewhere stays there. The players the data lists come
     *   with their club unless they are in the career already or have stopped by now; free agents fill the gaps;
     * * a league for each part of the world whose clubs had none, as in a new career, with teams of the past first.
     *
     * A league that the career has or had (a merged one, too) does not come again, nor does one for a country whose own scene
     * turned professional meanwhile. In parts (see [dev.uem.em.core.Pace]).
     */
    fun joinLeagues(w: World): Sequence<Unit> = sequence {
        if (w.moreLeagues >= 1) return@sequence
        w.moreLeagues = 1
        val src = source ?: return@sequence
        val pace = dev.uem.em.core.Pace()
        loadFacts(src)
        val b = Build(GenCtx(w, Rng.derive(w.seed, "more-leagues", w.season)), src)
        loadRatings(b)
        val firstPlayer = w.players.size; val firstTeam = w.teams.size; val firstLeague = w.leagues.size
        for (p in w.players) b.ctx.handles.add(p.handle.lowercase())
        b.firstOrg = w.orgs.size
        for (o in w.orgs) { b.ctx.orgNames.add(o.name); b.ctx.orgWords.add(GameData.clubWord(o.name)); b.nameRank[o.id] = -1; if (o.real) b.realOrgs.putIfAbsent(orgKey(o.name), w.orgs[Brands.now(w, o.id)]) }
        for (t in w.teams) b.ctx.orgWords.add(GameData.clubWord(t.name))
        for (id in Catalogue.IDS) for (e in PastTeams.of(id)) b.ctx.orgWords.add(GameData.clubWord(e.name))
        yield(Unit); pace.go()
        // Everyone the career has under that name, and whoever would be too old by now.
        val there = w.players.mapTo(HashSet()) { "${it.titleId}|${norm(it.handle)}" }
        b.leaveOut = { titleId, handle ->
            val key = "$titleId|${norm(handle)}"
            val f = facts[key]
            val born = f?.birthYear ?: f?.birth?.take(4)?.toIntOrNull()
            key in there || (born != null && w.season - born > STOPPED)
        }
        val told = LinkedHashMap<String, MutableList<String>>(); val yours = ArrayList<String>()
        val clubs = ArrayList<Team>()
        val snap = if (w.fictional) null else Json.parseToJsonElement(src.read("rosters.json")).jsonObject
        yield(Unit); pace.go()
        for (id in w.titles) {
            val t = Catalogue.get(id); val pop = Catalogue.POPULARITY[id]!!
            val lines = told.getOrPut(id) { ArrayList() }
            if (snap != null) {
                val mine = snap["teams"]!!.jsonArray.map { it.jsonObject }.filter { it.str("title_id") == id }
                val groups = realGroups(id, snap["leagues"]!!.jsonArray.map { it.jsonObject }, mine)
                for (g in groups) {
                    if (g.tier != 2 || w.leagues.any { l -> l.titleId == id && (l.name.equals(g.name, true) || (l.short.equals(g.short, true) && l.region == g.region)) }) continue
                    val lands = g.country.split(' ').filter { it.isNotEmpty() }
                    if (lands.isNotEmpty() && w.leagues.any { l -> l.titleId == id && l.until == 0 && lands.any { l.isHome(it) } }) continue
                    // Its top league: the data's, or the one that covers its region now.
                    val named = groups.firstOrNull { it.lid == g.upper }
                    val parts = GameData.expand(g.region).ifEmpty { listOf(g.region) }
                    val upper = w.leagues.filter { it.titleId == id && it.tier == 1 && it.until == 0 && !it.academy }.let { tops ->
                        tops.firstOrNull { l -> named != null && (l.name.equals(named.name, true) || l.short.equals(named.short, true)) }
                            ?: tops.firstOrNull { l -> parts.any { it == l.region || it in GameData.expand(l.region) } } } ?: continue
                    // Its clubs, as far as they can come: (data, the career's record or second team, or null for a new one).
                    val can = g.teams.mapNotNull { st -> comes(b, id, st) }
                    if (can.size < 2) continue
                    val league = League(w.leagues.size, id, g.region, 2, g.name, g.short, real = g.real, realSrc = g.src, upperId = upper.id, since = w.season, country = g.country)
                    w.leagues.add(league)
                    val leagueMean = 57 + 19 * (sceneStrength(t, g.region, popStrength(pop, g.region)) / 100)
                    val spread = Spread(g.teams.map { signal(it) })
                    for ((st, team) in can) {
                        if (pace.due()) { yield(Unit); pace.go() }
                        if (team != null && team.parentId >= 0 && team.active) {
                            // The second team of a club that is there: it moves over with its players and gets its real name.
                            Season.moveTeam(w, team, league)
                            team.name = st.str("name")!!; st.str("short")?.takeIf { it.isNotBlank() && it.length <= 6 }?.let { team.short = it }
                            team.region = league.region
                            if (w.isUserTeam(team.id)) yours.add("${team.name}, your second team, plays in ${league.name}.")
                        } else teamMean(b, id, st, 2, leagueMean, spread).let { mean -> clubs.add(createRealTeam(b, st, league, mean, team).also { it.elo = (1500 + (mean - 65) * 18).roundToInt().toDouble() }) }
                    }
                    while (league.teamIds.size < 6) {
                        if (pace.due()) { yield(Unit); pace.go() }
                        val team = createClub(b, id, parts[league.teamIds.size % parts.size], league)
                        populate(b, team, leagueMean - 3 + b.rng.normal(0.0, 2.0), g.region, 0.1)
                        team.dataNote = "Fictional team added to complete a real league (generated players)"
                        clubs.add(team)
                    }
                    lines.add("${league.name} (${dev.uem.em.core.counted(league.teamIds.size, "club")}, below ${upper.short})")
                }
            }
            // Parts of the world without a league: generated clubs, whose places teams of the past take over.
            val before = w.leagues.size
            regionalLeagues(b, id)
            val made = w.leagues.subList(before, w.leagues.size).toList()
            for (l in made) {
                l.since = w.season
                for (tid in l.teamIds) clubs.add(w.teams[tid])
                if (l.tier == 1) dev.uem.em.comp.Formats.joins(w, l)
                yield(Unit); pace.go()
            }
            if (made.isNotEmpty()) dev.uem.em.mgmt.PastPlaces.fill(w, made)
            for (l in made) lines.add("${l.name} (${dev.uem.em.core.counted(l.teamIds.size, "club")}${w.leagues.getOrNull(l.upperId)?.let { ", below ${it.short}" } ?: ", with places at the international events"})")
        }
        if (w.leagues.size == firstLeague) return@sequence
        // The LEC is franchised, as in a new career: the leagues below it play for EMEA Masters.
        w.leagues.firstOrNull { it.titleId == "lol" && it.real && it.short == "LEC" && it.until == 0 }?.let { lec ->
            val tf = dev.uem.em.comp.Formats.of(w, "lol")
            if (tf.proRel[lec.id] == null && w.leagues.any { it.upperId == lec.id && it.id >= firstLeague }) tf.proRel[lec.id] = false
        }
        // What a new career's set-up does for its clubs: wages, contracts from now on, a staff, a second team.
        for (i in firstPlayer until w.players.size) {
            val p = w.players[i]; val team = w.teams.getOrNull(p.teamId) ?: continue
            p.salary = dev.uem.em.mgmt.Economy.expectedSalary(p, region = team.region) * b.rng.float(0.85, 1.15)
            p.joinedDay = w.day
            for (k in p.career.indices) if (p.career[k].type == "start") p.career[k] = CareerEntry(w.season, w.day, team.id, "signed")
            dev.uem.em.mgmt.Holds.onJoin(w, p, team); dev.uem.em.mgmt.Contracts.record(w, p, "signed")
            if (pace.due()) { yield(Unit); pace.go() }
        }
        for (id in w.titles) w.poolTarget[id] = (w.poolTarget[id] ?: 0) + (firstPlayer until w.players.size).count { w.players[it].titleId == id }
        val rng = Rng.derive(w.seed, "more-leagues-staff", w.season)
        for (team in clubs) {
            if (pace.due()) { yield(Unit); pace.go() }
            if (!team.active) continue // (a made-up club whose place a team of the past has)
            settle(w, team, rng)
        }
        for (l in w.leagues.subList(firstLeague, w.leagues.size)) for (tid in l.teamIds) w.teams[tid].let { if (it !in clubs && it.active && it.parentId < 0) settle(w, it, rng) }
        tell(w, told, yours, firstLeague)
    }

    /** A club of a league that just joined: lineup, rating, staff and a second team, as every club of a new career has. */
    private fun settle(w: World, team: Team, rng: Rng) {
        team.lineup = Lineups.auto(w, team)
        if (team.roster.size >= Catalogue.get(team.titleId).teamSize) team.elo = (1500 + (Lineups.strength(w, team) - 65) * 18).roundToInt().toDouble()
        dev.uem.em.mgmt.Staffing.fill(w, team, rng, pool = ArrayList())
        if (team.parentId < 0 && dev.uem.em.mgmt.Academies.of(w, team) == null) dev.uem.em.mgmt.Academies.found(w, team, false, rng, joinLeague = false, realStaff = false).team?.let { it.scrims = 1 }
    }

    /** Whether a club of the data can join a running career's league: with the record or the second team it becomes, or as a new team. */
    private fun comes(b: Build, titleId: String, st: JsonObject): Pair<JsonObject, Team?>? {
        val w = b.world
        val name = norm(st.str("name")!!)
        val parentName = st.str("academy_of")
        if (parentName != null) {
            val parent = w.teams.firstOrNull { it.titleId == titleId && it.parentId < 0 && it.active && it.kind.isEmpty() && it.nationalOf.isEmpty() && it.name.equals(parentName, ignoreCase = true) } ?: return null
            // (Without a second team it stays out: a club founds one of its own when it wants to.)
            return dev.uem.em.mgmt.Academies.of(w, parent)?.let { st to it }
        }
        // (Which games your organisation plays is for you to decide.)
        if (w.userOrg >= 0 && b.realOrgs[orgKey(st.str("org")?.ifBlank { null } ?: st.str("name")!!)]?.id == w.userOrg) return null
        val known = w.teams.filter { it.titleId == titleId && it.nationalOf.isEmpty() && it.squadFor < 0 && norm(it.name) == name }
        if (known.any { it.active }) return null
        val record = known.maxByOrNull { it.roster.size }
        if (record != null && (record.orgId == w.userOrg || record.parentId >= 0)) return null
        return st to record
    }

    /** One message and one news item a game: which leagues are new. */
    private fun tell(w: World, told: Map<String, List<String>>, yours: List<String>, first: Int) {
        val lines = ArrayList<String>()
        for ((id, ls) in told) {
            if (ls.isEmpty()) continue
            val t = Catalogue.get(id)
            val new = w.leagues.subList(first, w.leagues.size).filter { it.titleId == id }
            w.news.add(dev.uem.em.model.News(w.day, "${dev.uem.em.core.counted(ls.size, "new professional league")} in ${t.short}", "From ${w.season}, ${t.name} is played professionally in more countries and regions:\n" + ls.joinToString("\n"),
                new.mapNotNull { l -> l.teamIds.maxByOrNull { w.teams[it].elo } }.take(8)))
            dev.uem.em.comp.Formats.of(w, id).log.add(dev.uem.em.model.FormatChange(w.season - 1, w.day, "leagues", "", "${dev.uem.em.core.counted(ls.size, "national or regional league", "national and regional leagues")} ${if (ls.size == 1) "joins" else "join"}",
                ls.joinToString("; "), new.map { it.id }, new.map { it.id }, "$id-${w.season}-leagues", w.season, "effective"))
            lines.add("${t.short}: ${ls.joinToString(", ")}")
        }
        if (w.userOrg >= 0 && lines.isNotEmpty()) w.inbox.add(dev.uem.em.model.Message(w.day, "Director", "New professional leagues from ${w.season}",
            "National and regional leagues that new careers start with have joined yours. Their clubs bring players you can scout and sign, and their best can win a place in the league above.\n\n" +
                (if (yours.isEmpty()) "" else yours.joinToString(" ") + "\n\n") + lines.joinToString("\n") + "\n\nEvents shows them under each game."))
    }

    private fun loadFacts(src: DataSource) {
        if (::facts.isInitialized) return
        val j = Json.parseToJsonElement(src.read("playerFacts.json")).jsonObject["players"]!!.jsonObject
        facts = j.mapValues { (_, v) ->
            val o = v.jsonObject
            Facts(o.str("name"), o.str("countryCode"), o.str("birth"), o["birthYear"]?.jsonPrimitive?.intOrNull, o.str("role"), o.str("src") ?: "", o.str("countryCode2")).let { f ->
                if (f.cc == null) Facts(f.name, countryCode(o.str("country")), f.birth, f.birthYear, f.role, f.src, f.cc2) else f
            }
        }
    }

    private val EASTERN = setOf("KR", "CN", "TW", "HK", "VN", "JP", "MO")
    /** Romanisation variants of common Korean and Chinese surnames. */
    private val SURNAME_ALIAS = mapOf(
        "jung" to "jeong", "chung" to "jeong", "yi" to "lee", "rhee" to "lee", "ri" to "lee", "bak" to "park", "pak" to "park", "gim" to "kim",
        "choe" to "choi", "kang" to "gang", "cho" to "jo", "yoon" to "yun", "lim" to "im", "suh" to "seo", "sin" to "shin", "hwang" to "hwang",
        "noh" to "no", "roh" to "no", "ahn" to "an", "koo" to "gu", "ku" to "gu", "kwon" to "gwon", "ko" to "go", "goh" to "go", "woo" to "u",
    )
    private val LOL_ROLE = mapOf("top" to "top", "jungle" to "jungle", "mid" to "mid", "bot" to "bot", "adc" to "bot", "support" to "support")

    /** A real name as sorted, normalised parts (the facts snapshot's key for players who share a handle). */
    private fun nameKey(s: String): String = Normalizer.normalize(s, Normalizer.Form.NFKD).replace("-", "").split(Regex("[\\s,]+"))
        .map { norm(it) }.filter { it.length >= 2 }.map { SURNAME_ALIAS[it] ?: it }.sorted().joinToString("_")

    /** A facts-snapshot position as this game's role id (null when the game does not use it). */
    private fun factRoleId(titleId: String, r: String): String? = when (titleId) {
        "lol" -> LOL_ROLE[r.lowercase()]
        "wildrift" -> r.takeIf { it in setOf("baron", "jungle", "mid", "dragon", "support") }
        "dota2" -> r.takeIf { it in setOf("pos1", "pos2", "pos3", "pos4", "pos5") }
        "cs2" -> r.takeIf { it in setOf("entry", "awper", "rifler", "support", "lurker") }
        else -> null
    }

    /**
     * Counter-Strike's roster source lists no positions: the well-known ones (every leading club's AWPer) come from the
     * facts snapshot, compiled by hand (scripts/data/roles_cs2.py). The other positions of a club are the game's.
     */
    private fun knownRole(titleId: String, handle: String?): String? =
        if (titleId != "cs2" || handle == null) null else facts["cs2|${norm(handle)}"]?.role?.let { factRoleId(titleId, it) }
    private const val ROLE_COMPILED = "role (compiled)"

    /** Real birthdays, nationalities, names and (LoL) positions from the facts snapshot. */
    private fun applyFacts(p: Player) {
        val byName = if (p.first.isNotBlank() || p.last.isNotBlank()) facts["${p.titleId}|${norm(p.handle)}|${nameKey("${p.first} ${p.last}")}"] else null
        val f = byName ?: facts["${p.titleId}|${norm(p.handle)}"] ?: run { inferNat(p); return }
        // Same handle, different person (e.g. two players called "Peyz"): the real names must share a part.
        if (byName == null && f.name != null && (p.first.isNotBlank() || p.last.isNotBlank())) {
            fun parts(s: String) = s.lowercase().replace("-", "").split(Regex("[^\\p{L}0-9]+")).filter { it.length >= 2 }.map { norm(it).let { x -> SURNAME_ALIAS[x] ?: x } }.toSet()
            val mine = parts("${p.first} ${p.last}")
            val theirs = parts(f.name)
            val sameName = mine.any { a -> theirs.any { b -> a == b || (a.length >= 3 && b.startsWith(a)) || (b.length >= 3 && a.startsWith(b)) } }
            // Different spelling of the same person is fine when country and position agree.
            val roleOk = p.titleId != "lol" || f.role == null || LOL_ROLE[f.role.lowercase()] == p.roles[0]
            if (mine.isNotEmpty() && theirs.isNotEmpty() && !sameName && !(valid(f.cc) == p.nat && roleOk)) { inferNat(p); return }
        }
        // Matched by handle alone (no real name to compare): a fact whose nationality contradicts the
        // nationality the roster source lists is another player with the same handle (common handles
        // such as "Master", "Life" or "Sato" belong to several people). A Wikidata match is also
        // turned down when it points to another continent than the club's country (not Dota 2, see below).
        val handleOnly = byName == null && (f.name == null || (p.first.isBlank() && p.last.isBlank()))
        val sourceNat = p.realEst.none { it.startsWith("nationality") }
        valid(f.cc)?.let { fc ->
            if (handleOnly && sourceNat && fc != p.nat && fc != p.nat2) { inferNat(p); return }
            // (Dota 2 Wikidata matches are checked against OpenDota profile countries in the snapshot itself.)
            if (handleOnly && !sourceNat && p.titleId != "dota2" && f.src == "wikidata.org" && GameData.continentOf(fc) != GameData.continentOf(p.nat)) { inferNat(p); return }
            // MLBB / HoK rosters list no real names, so a handle-only Wikidata match is never trusted there
            // (RRQ's ARTHUR matched a Korean "Park Mir"; the continent check let it through).
            if (handleOnly && !sourceNat && (p.titleId == "mlbb" || p.titleId == "hok") && f.src == "wikidata.org" && fc != p.nat) { inferNat(p); return }
        }
        val est = p.realEst.toMutableSet()
        if (f.birth != null && Regex("\\d{4}-\\d{2}-\\d{2}").matches(f.birth)) {
            val (yy, mm, dd) = f.birth.split('-').map { it.toInt() }
            p.birth = Dates.day(yy, mm, dd)
            est.remove("age")
        } else if (f.birthYear != null) {
            p.birth = Dates.day(f.birthYear, 7, 1)
            est.remove("age")
            est.add("birthday (year known)")
        }
        valid(f.cc)?.let { p.nat = it; est.remove("nationality"); est.remove("nationality (from the real name)") }
        valid(f.cc2)?.let { if (it != p.nat) p.nat2 = it }
        if (f.name != null && p.first.isBlank() && p.last.isBlank()) {
            val parts = f.name.split(Regex("\\s+")).filter { it.isNotBlank() }
            if (parts.size >= 2) {
                if (p.nat in EASTERN) { p.last = parts[0]; p.first = parts.drop(1).joinToString(" ") } else { p.first = parts.dropLast(1).joinToString(" "); p.last = parts.last() }
            }
        }
        if (f.role != null) {
            val r = when (p.titleId) { "lol" -> LOL_ROLE[f.role.lowercase()]; "wildrift" -> f.role.takeIf { it in setOf("baron", "jungle", "mid", "dragon", "support") }; else -> null }
            if (r != null) { if (p.roles[0] != r) p.roles = listOf(r, p.roles[0]); est.removeAll { it.startsWith("role") } }
            // Dota 2: positions worked out from lanes and farm in pro matches, for players the roster did not place.
            if (p.titleId == "dota2" && f.role in setOf("pos1", "pos2", "pos3", "pos4", "pos5") && est.contains("role (game assignment)")) {
                if (p.roles[0] != f.role) p.roles = listOf(f.role!!, p.roles[0])
                est.remove("role (game assignment)"); est.add("role (from recent matches)")
            }
        }
        p.realEst = est.toList()
        p.realSrc = p.realSrc.ifBlank { f.src }
        inferNat(p)
    }

    private val KOREAN_SURNAMES = setOf("kim", "lee", "park", "choi", "jeong", "jung", "gang", "kang", "jo", "cho", "yun", "yoon", "jang", "im", "lim", "oh", "seo", "shin",
        "gwon", "kwon", "hwang", "an", "ahn", "hong", "jeon", "go", "ko", "moon", "mun", "son", "bae", "baek", "heo", "nam", "no", "noh", "ha", "gwak", "kwak", "seong", "sung",
        "cha", "joo", "ju", "u", "woo", "min", "ryu", "yoo", "jin", "eom", "chae", "won", "cheon", "bang", "gong", "hyeon", "hyun", "byeon", "byun", "pyo", "gil", "gu", "koo")
    private val KOREAN_GIVEN = Regex("eo|eu|ae|oo|yeong|yeon|hyeon|hyun|seung|jae|joon|woo|hwan|sik|cheol|chul|gyu|kyu|hoon|hyuk|hyeok|seok|suk|sang|yong|beom|bin|won|gun|geon")
    private val VIETNAMESE_SURNAMES = setOf("nguyen", "tran", "pham", "hoang", "huynh", "phan", "vu", "vo", "dang", "bui", "ngo", "duong", "trinh", "dinh", "doan", "luong", "truong", "lam")

    /**
     * A nationality that was only estimated from the player's club is checked against the real
     * name: Korean and Vietnamese names are distinctive, so a Korean name at a Chinese club is a
     * Korean import, not a Chinese player.
     */
    private fun inferNat(p: Player) {
        if (!p.realEst.contains("nationality") || (p.first.isBlank() && p.last.isBlank())) return
        val raw = "${p.first} ${p.last}"
        val parts = raw.split(Regex("\\s+")).map { norm(it) }.filter { it.isNotEmpty() }
        if (parts.isEmpty()) return
        val hyphen = raw.contains('-')
        val korean = parts.any { it in KOREAN_SURNAMES } && parts.any { it !in KOREAN_SURNAMES && (KOREAN_GIVEN.containsMatchIn(it) || hyphen) }
        val vietnamese = Normalizer.normalize(raw, Normalizer.Form.NFD).let { d -> parts.any { it in VIETNAMESE_SURNAMES } && (d != raw || parts.any { it == "nguyen" || it == "tran" || it == "pham" || it == "huynh" }) }
        val nat = when { vietnamese -> "VN"; korean -> "KR"; else -> return }
        if (nat == p.nat) return
        p.nat = nat
        p.realEst = p.realEst.map { if (it == "nationality") "nationality (from the real name)" else it }
    }

    private fun planLeagueRegions(pop: Map<String, Int>): List<Pair<String, Double>> {
        val sorted = pop.entries.sortedByDescending { it.value }
        val singles = sorted.filter { it.value >= 50 }.take(3).ifEmpty { listOf(sorted[0]) }
        val used = singles.map { it.key }.toSet()
        val out = singles.map { it.key to it.value.toDouble() }.toMutableList()
        val macroCands = ArrayList<Pair<String, Int>>()
        for (m in listOf("AMER", "EMEA", "APN", "APS")) {
            val members = GameData.regions.values.filter { it.macro == m && it.id !in used && (pop[it.id] ?: 0) >= 15 }.map { it.id }
            if (members.isEmpty()) continue
            val score = members.maxOf { pop[it] ?: 0 }
            if (score < 20) continue
            macroCands.add("$m-${members.joinToString(".")}" to score)
        }
        macroCands.sortByDescending { it.second }
        for ((id, score) in macroCands.take(2)) out.add(id to score * 0.85)
        return out
    }

    /** A new organisation with a generated name; [real]: the caller gives it its real one. */
    private fun createOrg(b: Build, region: String, real: Boolean = false): Org {
        val (name, short) = if (real) GameData.makeOrgName(b.rng, b.ctx.orgNames) else GameData.makeOrgName(b.rng, b.ctx.orgNames, b.ctx.orgWords)
        val country = GameData.countries.values.filter { it.region == region }.let { if (it.isEmpty()) "US" else b.rng.weighted(it) { c -> c.weight.toDouble() }.code }
        val rep = clamp(b.rng.normal(40.0, 15.0), 5.0, 90.0)
        val econ = GameData.economy(region)
        val org = Org(b.world.orgs.size, name, short, country, region, rep = rep, fans = (rep.pow(2.2) * 40 * econ + b.rng.int(1000, 20000)))
        org.balance = (rep * 30000 * econ + b.rng.int(200_000, 1_500_000))
        b.world.orgs.add(org)
        return org
    }

    /**
     * A club for a league no source names (enough) clubs for: a real team of the past from the league's own part of the
     * world, the best known first (the owner, 23 Dec 2026), else a made-up club based in [orgRegion]. Its players are
     * generated either way. A past club whose organisation plays another game in this world is the same organisation.
     */
    private fun createClub(b: Build, titleId: String, orgRegion: String, league: League): Team {
        val w = b.world
        val made = createOrg(b, orgRegion)
        val list = b.past[titleId]
        val e = list?.firstOrNull { dev.uem.em.mgmt.PastPlaces.fits(league, it.country) } ?: return createTeam(b, made, titleId, league.region, league).also { it.dataNote = fictionalNote(titleId) }
        list.remove(e)
        val key = orgKey(titleId, e.name)
        val known = b.realOrgs[key]?.takeIf { o -> (norm(o.name) == norm(e.name) || o.country == e.country) && o.teams.none { w.teams[it].titleId == titleId } }
        val org = if (known != null) known.also { w.orgs.removeAt(w.orgs.lastIndex) } else made.also { o ->
            o.name = e.name; o.short = e.short; o.country = ClubHomes.org(key) ?: e.country; o.region = GameData.regionOf(o.country); o.real = true
            // Its supporters are at home in its own region, not in the one the made-up club was planned for.
            o.fans += o.rep.pow(2.2) * 40 * (GameData.economy(o.region) - GameData.economy(orgRegion))
            b.realOrgs.putIfAbsent(key, o)
        }
        val team = createTeam(b, org, titleId, league.region, league, e.name, e.short)
        team.real = true; team.country = e.country; team.dataNote = PastTeams.note(e)
        b.placed["$titleId|${norm(e.name)}"] = e.name; b.placed["$titleId|${norm(e.record)}"] = e.name
        return team
    }

    private fun createTeam(b: Build, org: Org, titleId: String, region: String, league: League?, name: String = org.name, short: String = org.short): Team {
        val t = Catalogue.get(titleId)
        val team = Team(b.world.teams.size, org.id, titleId, name, short.take(6), region, leagueId = league?.id ?: -1, style = b.rng.pick(t.styles), aggression = clamp(b.rng.normal(50.0, 15.0), 10.0, 90.0).roundToInt().toDouble(),
            chemistry = clamp(b.rng.normal(62.0, 10.0), 30.0, 90.0).roundToInt().toDouble(), metaAdapt = clamp(b.rng.normal(72.0, 8.0), 45.0, 95.0).roundToInt().toDouble())
        b.world.teams.add(team)
        org.teams.add(team.id)
        league?.teamIds?.add(team.id)
        return team
    }

    private fun sign(b: Build, p: Player, team: Team) {
        val t = Catalogue.get(team.titleId)
        p.teamId = team.id
        p.salary = (t.baseSalary * GameData.economy(team.region) * Math.pow(maxOf(20.0, p.ca) / 70, 4.0) * clamp(b.rng.normal(1.0, 0.1), 0.75, 1.3) / 100).roundToInt() * 100.0
        p.contractEnd = b.world.season + b.rng.int(0, 2)
        p.joinedDay = b.world.day - b.rng.int(0, 500)
        team.roster.add(p.id)
        p.career.add(CareerEntry(b.world.season, b.world.day, team.id, "start"))
    }

    /**
     * A made-up world has its stars too. Clubs drawn around their league's mean leave nobody far above it (the best of a
     * game at 81-84, where the real scenes have a handful at 88 and more), so what stands above a good starter is
     * stretched to the real scenes' spread.
     */
    private fun starred(w: World, ca: Double): Double = if (!w.fictional || ca <= STAR_FROM) ca else clamp(STAR_FROM + (ca - STAR_FROM) * 1.5, STAR_FROM, 96.0)
    private const val STAR_FROM = 66.0

    private fun populate(b: Build, team: Team, mean: Double, leagueRegion: String, importRate: Double) {
        val t = Catalogue.get(team.titleId)
        val pop = Catalogue.POPULARITY[t.id]!!
        val regs = GameData.expand(leagueRegion)
        val hubs = if (t.isMoba) listOf("KR", "CN", "VN", "PH", "ID", "EUW") else listOf("EUE", "CIS", "BR", "NA", "EUW", "KR")
        fun nat(): String {
            if (b.rng.chance(importRate)) {
                val h = hubs.filter { it !in regs }
                if (h.isNotEmpty()) return GameData.pickNationality(b.rng, listOf(b.rng.weighted(h) { (pop[it] ?: 30).toDouble() }), t.isMoba, pop)
            }
            return GameData.pickNationality(b.rng, regs, t.isMoba, pop)
        }
        for (roleId in t.lineup) sign(b, PlayerGen.generate(b.ctx, t.id, roleId, nat(), clamp(b.rng.normal(22.0, 2.6), 16.0, 31.0).roundToInt(), starred(b.world, clamp(b.rng.normal(mean, 2.8), 30.0, 95.0))), team)
        repeat(2) { sign(b, PlayerGen.generate(b.ctx, t.id, b.rng.pick(t.lineup), nat(), clamp(b.rng.normal(19.5, 2.4), 15.0, 30.0).roundToInt(), starred(b.world, clamp(b.rng.normal(mean - 6, 3.5), 30.0, 90.0))), team) }
        team.coach = clamp(b.rng.normal(45 + (mean - 57) * 1.2, 7.0), 25.0, 92.0)
    }

    private fun sceneStrength(t: dev.uem.em.titles.TitleDef, region: String, popStrength: Double): Double {
        val cs = GameData.expand(region).flatMap { r -> GameData.countries.values.filter { it.region == r } }
        val scene = if (cs.isEmpty()) 50.0 else cs.sumOf { (if (t.isMoba) it.moba else it.shooter).toDouble() } / cs.size
        return 0.6 * popStrength + 0.4 * scene
    }

    private fun popStrength(pop: Map<String, Int>, region: String): Double {
        pop[region]?.let { return it.toDouble() }
        val parts = GameData.expand(region)
        return if (parts.isEmpty()) 30.0 else parts.maxOf { pop[it] ?: 0 } * 0.85
    }

    private val LEAGUE_WORDS = listOf("Pro League", "Premier League", "Championship", "Masters League", "Elite Series", "Major League")

    private fun fictionalLeague(b: Build, titleId: String, region: String, strength0: Double, allowTier2: Boolean) {
        val t = Catalogue.get(titleId)
        val pop = Catalogue.POPULARITY[titleId]!!
        val rs = GameData.regionShort(region)
        val word = b.rng.pick(LEAGUE_WORDS)
        val league = League(b.world.leagues.size, titleId, region, 1, "${t.short} $rs $word", rs + word.split(" ").joinToString("") { it.take(1) })
        b.world.leagues.add(league)
        val strength = sceneStrength(t, region, strength0)
        val mean = 57 + 19 * (strength / 100)
        val single = GameData.regions.containsKey(region)
        val importRate = if (single) 0.08 else 0.15
        val members = GameData.expand(region)
        // The real teams of this part of the world whose data place them in another take the first places.
        val home = b.abroad.filter { GameData.regionOf(DOTA_ABROAD[it.str("name")] ?: "") in members }
        for (st in home) createRealTeam(b, st, league, b.teamRating["$titleId|${st.str("name")!!.lowercase()}"] ?: mean)
        b.abroad.removeAll(home.toSet())
        repeat(8 - home.size) {
            val orgRegion = b.rng.weighted(members) { (pop[it] ?: 10) + 5.0 }
            val team = createClub(b, titleId, orgRegion, league)
            populate(b, team, mean + b.rng.normal(0.0, 2.4) + (b.world.orgs[team.orgId].rep - 40) * 0.04, region, importRate)
        }
        if (allowTier2 && single && strength0 >= 70) {
            // Named after its top league, as the real ones are ("WR SEA C"): "CNC" was also the short name of a "CN Championship".
            val l2 = League(b.world.leagues.size, titleId, region, 2, "${t.short} $rs Challengers", "${league.short} C", upperId = league.id)
            league.lowerId = l2.id
            b.world.leagues.add(l2)
            repeat(8) {
                val team = createClub(b, titleId, b.rng.weighted(members) { (pop[it] ?: 10) + 5.0 }, l2)
                populate(b, team, mean - 7 + b.rng.normal(0.0, 3.0), region, importRate * 0.5)
            }
        }
    }

    /**
     * Professional leagues where a game has none yet (the owner, 22 Dec 2026: "some games dont even have leagues to
     * represent some regions/continents"): no roster source covers them, so their clubs are generated and say so.
     * Where the game has a multi-region top league in that part of the world (LoL's LCP and LEC, Dota 2's Europe), they
     * are second-tier leagues under it, one a continent; otherwise the part of the world gets a top league of its own
     * with international places (or, where the game is small, a second-tier league under the neighbours' top league).
     * The biggest scenes that only share a top league with several other regions get a second-tier league of their own
     * below it ([BIG_SCENE]): Dota 2's Eastern Europe, Wild Rift's Japan, Mobile Legends' Middle East.
     */
    private fun regionalLeagues(b: Build, titleId: String) {
        val w = b.world
        val t = Catalogue.get(titleId)
        val pop = Catalogue.POPULARITY[titleId]!!
        fun tops() = w.leagues.filter { it.titleId == titleId && it.tier == 1 }
        fun parts(l: League) = GameData.expand(l.region).ifEmpty { listOf(l.region) }
        fun multi(l: League) = parts(l).size > 1
        val covered = HashSet<String>()
        for (l in w.leagues) if (l.titleId == titleId) covered.addAll(parts(l))
        for (macro in listOf("EMEA", "AMER", "APS", "APN")) {
            val open = GameData.regions.values.filter { it.macro == macro && it.id !in covered }.map { it.id }
            if (open.isEmpty()) continue
            val sister = if (macro == "APS") "APN" else if (macro == "APN") "APS" else ""
            fun hostIn(m: String) = tops().filter { l -> multi(l) && parts(l).any { GameData.regions[it]?.macro == m } }.maxByOrNull { Season.leagueStrength(it) }
            val best = open.maxOf { pop[it] ?: 0 }
            val host = hostIn(macro) ?: if (best >= 25) null else (hostIn(sister) ?: tops().filter { l -> parts(l).any { GameData.regions[it]?.macro == macro } }.maxByOrNull { Season.leagueStrength(it) })
            // Under a host: a league for each continent it leaves out (Southeast Asia, South Asia, Oceania, Africa ...).
            val groups = if (host == null) listOf(open) else open.groupBy { when (it) { "SA", "OCE", "AFR" -> it; else -> macro } }.values.toList()
            for (g in groups) { regionalLeague(b, t, g, host); covered.addAll(g) }
        }
        // Regions without a league to themselves: no second-tier league, and a top league shared by three regions or more.
        fun alone(): List<String> {
            val served = w.leagues.filter { it.titleId == titleId && (it.tier == 2 || parts(it).size < 3) }.flatMap { parts(it) }.toSet()
            return GameData.regions.keys.filter { it !in served }
        }
        fun above(g: List<String>) = tops().filter { l -> parts(l).size >= 3 && parts(l).any { it in g } }.maxByOrNull { Season.leagueStrength(it) }
        for (g in alone().groupBy { if (it in LATAM) "LATAM" else if (it in SEA) "SEA" else it }.values) {
            if (g.maxOf { pop[it] ?: 0 } < BIG_SCENE) continue
            regionalLeague(b, t, g, above(g) ?: continue)
        }
        // Where two parts of a top league have leagues below it, the ones left out share one (Counter-Strike's South and Southeast Asia).
        for (top in tops()) {
            val rest = parts(top).filter { it in alone() }
            if (rest.size >= 3 && w.leagues.count { it.titleId == titleId && it.tier == 2 && it.upperId == top.id && it.id != top.lowerId } >= 2) regionalLeague(b, t, rest, top)
        }
    }

    /** From this popularity on (0-100, Catalogue.POPULARITY) a region's scene carries a second-tier league of its own. */
    private const val BIG_SCENE = 45
    private val LATAM = setOf("LATN", "LATS")
    private val SEA = setOf("VN", "TH", "ID", "PH", "MYSG")

    /** A league of generated clubs for the regions [g]: a second-tier league under [host], or a top league without one. */
    private fun regionalLeague(b: Build, t: dev.uem.em.titles.TitleDef, g: List<String>, host: League?) {
        val w = b.world
        val pop = Catalogue.POPULARITY[t.id]!!
        val region = if (g.size == 1) g[0] else "${GameData.regions[g[0]]!!.macro}-${g.joinToString(".")}"
        val area = areaName(g)
        val strength = sceneStrength(t, region, popStrength(pop, region))
        val league = League(w.leagues.size, t.id, region, if (host == null) 1 else 2, "${t.short} ${area.first} ${b.rng.pick(LEAGUE_WORDS)}", "${t.short} ${area.second}", upperId = host?.id ?: -1)
        w.leagues.add(league)
        val mean = 57 + 19 * (strength / 100) - (if (host == null) 0.0 else 6.0)
        repeat(if (host == null || g.size > 2 || g.maxOf { pop[it] ?: 0 } >= 80) 8 else 6) {
            val team = createClub(b, t.id, b.rng.weighted(g) { (pop[it] ?: 10) + 5.0 }, league)
            populate(b, team, mean + b.rng.normal(0.0, 2.6), region, if (g.size > 1) 0.12 else 0.06)
        }
    }

    /** What a group of regions is called: name and short name. */
    internal fun areaName(g: List<String>): Pair<String, String> {
        if (g.size == 1) return when (g[0]) {
            "AFR" -> "Africa" to "AFR"; "SA" -> "South Asia" to "S.Asia"; "EUE" -> "Central Europe" to "CEU"; "CIS" -> "Eastern Europe" to "EEU"
            "MENA" -> "Middle East" to "MENA"; "PCS" -> "Taiwan & Hong Kong" to "TWHK"; "MYSG" -> "Malaysia & Singapore" to "MYSG"
            else -> GameData.regionName(g[0]) to GameData.regionShort(g[0])
        }
        return when {
            g.all { it in SEA } -> "Southeast Asia" to "SEA"
            g.all { it in SEA || it == "SA" } -> "South & Southeast Asia" to "S.SEA"
            g.all { it in setOf("KR", "CN", "PCS", "JP") } -> "East Asia" to "E.Asia"
            g.all { GameData.regions[it]?.macro == "AMER" } -> if ("NA" in g) "Americas" to "AMER" else "Latin America" to "LATAM"
            g.all { it == "MENA" || it == "AFR" } -> "Middle East & Africa" to "MEA"
            g.all { it == "EUE" || it == "CIS" } -> "Central & Eastern Europe" to "CEE"
            g.all { it == "EUW" || it == "EUE" } -> "Europe" to "EU"
            g.all { GameData.regions[it]?.macro == "EMEA" } -> "EMEA" to "EMEA"
            else -> "Asia-Pacific" to "APAC"
        }
    }

    /** Real academy leagues (rosters generated) under these tier-1 leagues: tier-1 short name → name, short. */
    private val ACADEMY_LEAGUES = mapOf("lol|KR" to ("LCK Challengers League" to "LCK CL"), "mlbb|ID" to ("MDL Indonesia" to "MDL ID"), "mlbb|PH" to ("MDL Philippines" to "MDL PH"))

    /**
     * Academy teams: every LCK and MPL ID/PH team has one in its academy league (as in real life; the
     * rosters are generated), and the strongest teams of leagues with a Challengers division field one there.
     * Every other club gets a second team too; those of LoL, MLBB, HoK and Wild Rift top leagues play in
     * their league's academy league (Academies.ensureLeagues).
     */
    private fun seedAcademies(w: World) {
        val rng = Rng.of("${w.seed}|academies")
        for (league in w.leagues.toList()) {
            if (league.tier != 1) continue
            val names = ACADEMY_LEAGUES["${league.titleId}|${league.region}"]
            if (names != null && league.lowerId < 0 && !w.fictional) {
                val l2 = League(w.leagues.size, league.titleId, league.region, 2, names.first, names.second, upperId = league.id, academy = true)
                league.lowerId = l2.id
                w.leagues.add(l2)
                for (tid in league.teamIds.toList()) dev.uem.em.mgmt.Academies.found(w, w.teams[tid], false, rng)
            } else if (league.lowerId >= 0) {
                val parents = league.teamIds.map { w.teams[it] }.sortedByDescending { it.elo }.take(if (w.fictional) 4 else 3)
                for (t in parents) dev.uem.em.mgmt.Academies.found(w, t, false, rng)
            }
        }
        // Every other club of every game has a second team too: a development squad that trains, scrims and feeds the
        // main team (call-ups, promotions); it plays no league, so leagues keep their size.
        for (team in w.teams.toList()) {
            if (!team.active || team.parentId >= 0 || team.nationalOf.isNotEmpty() || team.kind.isNotEmpty() || team.leagueId < 0) continue
            if (dev.uem.em.mgmt.Academies.of(w, team) != null) continue
            dev.uem.em.mgmt.Academies.found(w, team, false, rng, joinLeague = false, realStaff = false).team?.let { it.scrims = 1 }
        }
        // Academy leagues for the second teams of every MOBA top league.
        dev.uem.em.mgmt.Academies.ensureLeagues(w)
    }

    /**
     * Real academy rosters (academies.json): the academy of a real club gets its real academy's name and players
     * (a club with several real academies gets one academy with all of them). A player already in the world (on a
     * main roster) stays on that roster; positions the snapshot leaves empty are filled by the academy's scouts as for
     * any academy. Each player has its own random stream, so the rest of the world comes out as without the file.
     */
    private fun applyRealAcademies(b: Build) {
        val w = b.world
        val j = runCatching { Json.parseToJsonElement(b.src.read("academies.json")).jsonObject }.getOrNull() ?: return
        val asOf = j.str("as_of") ?: ""
        val taken = HashSet<String>()
        for (p in w.players) if (p.real) taken.add("${p.titleId}|${norm(p.handle)}")
        for (e in j["academies"]?.jsonArray.orEmpty().map { it.jsonObject }) {
            val titleId = e.str("title_id") ?: continue
            if (titleId !in w.titles) continue
            val parent = w.teams.firstOrNull { it.titleId == titleId && it.parentId < 0 && it.active && it.real && it.name.equals(e.str("parent"), ignoreCase = true) } ?: continue
            val academy = dev.uem.em.mgmt.Academies.of(w, parent) ?: continue
            // A real academy that plays in a second division (in the roster snapshot) keeps its roster.
            if (academy.real) continue
            val t = Catalogue.get(titleId)
            val roster = e["roster"]!!.jsonArray.map { it.jsonObject }.filter { it.str("handle") != null && "$titleId|${norm(it.str("handle")!!)}" !in taken }
            if (roster.size < 3) continue
            val merged = e["merged_from"]?.jsonArray?.mapNotNull { it.jsonPrimitive.contentOrNull }.orEmpty()
            val srcs = e["source_urls"]?.jsonArray?.mapNotNull { it.jsonPrimitive.contentOrNull }.orEmpty()
            academy.name = e.str("name")!!
            // The history database may hold the same club's earlier record under this name (Karmine Corp Blue): it
            // keeps its history as "<name> (archived)", as the data names such records, so no two teams share a name.
            for (o in w.teams) if (o !== academy && o.titleId == titleId && !o.active && o.name.equals(academy.name, ignoreCase = true)) o.name = "${o.name} (archived)"
            e.str("short")?.takeIf { it.isNotBlank() && it.length <= 6 }?.let { academy.short = it }
            academy.real = true
            academy.realSrc = srcs.firstOrNull() ?: ""
            val host = Regex("https?://([^/]+)").find(academy.realSrc)?.groupValues?.get(1) ?: "the snapshot"
            val mean = clamp(Lineups.strength(w, parent) - 13, 38.0, 68.0)
            val known = roster.map { o -> o.str("role")?.takeIf { r -> t.roles.any { it.id == r } } }
            val missing = t.lineup.filter { r -> known.withIndex().none { (i, k) -> k == r && roster[i].str("starter") != "false" } }.toMutableList()
            roster.forEachIndexed { i, sp ->
                val handle = sp.str("handle")!!
                val est = ArrayList<String>()
                if (sp.str("role_source")?.startsWith("estimate") == true) est.add("role (from recent matches)")
                val roleId = known[i] ?: (missing.removeFirstOrNull() ?: Rng.of("realrole|$titleId|${norm(handle)}").pick(t.lineup)).also { est.add("role (game assignment)") }
                val nat = valid(sp.str("nationality")) ?: (valid(sp.str("nationality_estimate")) ?: dev.uem.em.mgmt.Naturalise.clubCountry(w, academy) ?: w.orgs[parent.orgId].country).also { est.add("nationality") }
                est.add("age")
                val starter = sp["starter"]?.jsonPrimitive?.booleanOrNull == true
                val pctx = realCtx(b, titleId, handle)
                val p = PlayerGen.generate(pctx, titleId, roleId, nat, clamp(pctx.rng.normal(19.5, 1.6), 16.0, 24.0).roundToInt(),
                    clamp(mean + (if (starter) 1 else -3) + pctx.rng.normal(0.0, 2.2), 30.0, 85.0), pctx.rng.normal(7.0, 3.0))
                p.handle = handle
                val first = sp.str("first_name")
                val realName = sp.str("real_name")
                if (first != null) { p.first = first; p.last = sp.str("last_name") ?: "" }
                else if (realName != null) { val parts = realName.split(' '); p.first = parts.dropLast(1).joinToString(" "); p.last = parts.last() }
                else { p.first = ""; p.last = "" }
                p.real = true
                p.realSrc = academy.realSrc
                p.realEst = est
                applyFacts(p)
                curate(b, p)
                // No real name in the data: one of the player's country, marked as generated (the owner, 17 Dec 2026).
                dev.uem.em.mgmt.RealNames.give(p)
                b.ctx.handles.add(handle.lowercase())
                taken.add("$titleId|${norm(handle)}")
                // Signed with the academy's own stream (the world's stream is left as it was).
                val r = Rng.of("realacad|$titleId|${norm(handle)}")
                p.teamId = academy.id
                p.salary = (t.baseSalary * GameData.economy(academy.region) * Math.pow(maxOf(20.0, p.ca) / 70, 4.0) * 0.6 / 100).roundToInt() * 100.0
                p.contractEnd = w.season + r.int(0, 1)
                p.joinedDay = w.day - r.int(30, 400)
                academy.roster.add(p.id)
                p.career.add(CareerEntry(w.season, w.day, academy.id, "start"))
            }
            academy.dataNote = "Real academy" + (if (merged.size > 1) " — the club's academies ${merged.joinToString(" and ")} merged into one" else "") +
                ", roster snapshot of $asOf ($host): ${dev.uem.em.core.counted(roster.size, "player")}"
            academy.lineup = Lineups.auto(w, academy)
            academy.elo = (1500 + (Lineups.strength(w, academy) - 65) * 18).roundToInt().toDouble()
        }
    }

    private fun fictionalNote(titleId: String) = if (titleId == "hok") "Fictional team: no verified current Honor of Kings roster source could be used, so the league, teams and players are generated" else "Fictional team (generated league, players and staff)"

    private fun signal(st: JsonObject): Double {
        st["vrs_points"]?.jsonPrimitive?.doubleOrNull?.let { return it }
        st["rating"]?.jsonPrimitive?.doubleOrNull?.let { return it }
        // The place in the league's last stage (VALORANT Challengers).
        st["place"]?.jsonPrimitive?.doubleOrNull?.let { return 20 - it }
        val rec = st["record"]?.jsonObject
        if (rec != null) {
            val w = rec["w"]!!.jsonPrimitive.doubleOrNull ?: 0.0
            val l = rec["l"]!!.jsonPrimitive.doubleOrNull ?: 0.0
            return (w + 1) / (w + l + 2)
        }
        return 0.5
    }

    /** A league of the roster data with its teams. */
    private class Group(val region: String, val name: String, val short: String, val src: String, val teams: List<JsonObject>, val real: Boolean, val lid: String = "", val tier: Int = 1, val upper: String? = null, val country: String = "")

    /** The leagues of one title in the roster data. */
    private fun realGroups(titleId: String, snapLeagues: List<JsonObject>, mine: List<JsonObject>): List<Group> {
        val groups = ArrayList<Group>()
        if (titleId == "dota2") {
            val by = LinkedHashMap<String, MutableList<JsonObject>>()
            for (st in mine) {
                val r = st.str("region")
                val g = if (r == "NA" || r == "SA") "AM" else if (r != null && DOTA_GROUP.containsKey(r)) r else "EU"
                by.getOrPut(g) { ArrayList() }.add(st)
            }
            for ((g, list) in by) DOTA_GROUP[g]!!.let { groups.add(Group(it.first, it.second, it.third, "https://api.opendota.com/api/teams", list, false)) }
        } else {
            for (l in snapLeagues.filter { it.str("title_id") == titleId }) {
                val lid = l.str("league_id")!!
                val list = mine.filter { it.str("league_id") == lid }
                // Counter-Strike's regional leagues name their region themselves (rosters_cs2_regional.py).
                val region = LEAGUE_REGION[lid] ?: l.str("region")?.takeIf { lid.startsWith("cs2-") } ?: continue
                if (list.isEmpty()) continue
                val cs = CS2_NAME[lid]
                groups.add(Group(region, cs?.first ?: l.str("name")!!, cs?.second ?: l.str("short")!!, l.str("source_url") ?: "", list, cs == null && l.str("real_league") != "false", lid,
                    l["tier"]?.jsonPrimitive?.intOrNull ?: 1, l.str("upper"), (l.str("country") ?: "").split(' ').mapNotNull { valid(it) }.joinToString(" ")))
            }
        }
        return groups
    }

    /** How the teams of one league compare in the data ([signal]). */
    private class Spread(sigs: List<Double>) {
        val mean = sigs.average()
        val sd = sqrt(sigs.sumOf { (it - mean) * (it - mean) } / sigs.size).let { if (it == 0.0) 1.0 else it }
    }

    /** A real team's strength: curated, or (CS2) the Valve Regional Standings points, or the snapshot signal; never random per save. */
    private fun teamMean(b: Build, titleId: String, st: JsonObject, tier: Int, leagueMean: Double, of: Spread): Double {
        val z = (signal(st) - of.mean) / of.sd
        val curated = b.teamRating["$titleId|${st.str("name")!!.lowercase()}"]
        val vrs = st["vrs_points"]?.jsonPrimitive?.doubleOrNull
        return curated ?: vrs?.let { clamp(66 + (it - 1000) * 0.021, 60.0, 88.0) }
            ?: (leagueMean + (if (tier == 2) -5 else 0) + clamp(z, -2.2, 2.2) * 1.8 + Rng.of("realteam|$titleId|${norm(st.str("name")!!)}").normal(0.0, 0.8))
    }

    /** Real leagues and teams of one title; returns the regions they cover. */
    private fun buildRealTitle(b: Build, titleId: String, snapLeagues: List<JsonObject>, mine: List<JsonObject>): Set<String> {
        val t = Catalogue.get(titleId)
        val pop = Catalogue.POPULARITY[titleId]!!
        val covered = HashSet<String>()
        val groups = realGroups(titleId, snapLeagues, mine)
        // Leagues of the snapshot by id (a second-tier league names its upper league: LJL, PCS, VCS under the LCP).
        val made = HashMap<String, League>()
        for (g in groups.sortedBy { it.tier }) {
            covered.addAll(GameData.expand(g.region))
            val strength = sceneStrength(t, g.region, popStrength(pop, g.region))
            val leagueMean = 57 + 19 * (strength / 100)
            val ordered = g.teams.sortedByDescending { signal(it) }
            val spread = Spread(ordered.map { signal(it) })
            val cut = if (ordered.size > 16 && g.tier == 1) 12 else ordered.size
            val tiers = mutableListOf(g.tier to ordered.take(cut))
            if (cut < ordered.size) tiers.add(2 to ordered.drop(cut))
            var upper: League? = g.upper?.let { made[it] }
            for ((tier, list) in tiers) {
                val own = g.tier == 2 && tier == 2
                val league = League(b.world.leagues.size, titleId, g.region, tier,
                    if (tier == 1 || own) g.name else if (g.name.endsWith("League")) g.name.removeSuffix("League") + "Challengers" else "${g.name} — Challengers",
                    if (tier == 1 || own) g.short else "${g.short} C", real = g.real, realSrc = g.src, upperId = upper?.id ?: -1, country = g.country)
                // A tier-1 league with several real lower leagues keeps no single "lower" league.
                if (!own) upper?.lowerId = league.id
                if (tier == g.tier) made[g.lid] = league
                b.world.leagues.add(league)
                for (st in list) createRealTeam(b, st, league, teamMean(b, titleId, st, tier, leagueMean, spread))
                while (league.teamIds.size < 6) {
                    val members = GameData.expand(g.region)
                    val team = createClub(b, titleId, members[league.teamIds.size % members.size], league)
                    populate(b, team, leagueMean - 3 + b.rng.normal(0.0, 2.0), g.region, 0.1)
                    if (!team.real) team.dataNote = "Fictional team added to complete a real league (generated players)"
                }
                upper = league
            }
        }
        return covered
    }

    private val NAME_RANK = mapOf("valorant" to 0, "dota2" to 1, "lol" to 2, "mlbb" to 3, "cs2" to 4)
    private fun isCaps(s: String) = s == s.uppercase() && Regex("[A-Z]{3}").containsMatchIn(s)

    /** [into]: the record a running career has of the club (it played before, or never found a league), else a new team is made. */
    private fun createRealTeam(b: Build, st: JsonObject, league: League, teamMean: Double, into: Team? = null): Team {
        val titleId = st.str("title_id")!!
        val t = Catalogue.get(titleId)
        val roster = st["roster"]!!.jsonArray.map { it.jsonObject }
        val players = roster.filter { it.str("status") == "player" }
        fun natOf(o: JsonObject) = valid(o.str("nationality")) ?: countryCode(o.str("nationality_name"))
        // (The facts snapshot's nationality where the roster lists handles only: Valve's standings, Dota 2, Wild Rift.)
        val nats = players.mapNotNull { natOf(it) ?: valid(facts["$titleId|${norm(it.str("handle") ?: "")}"]?.cc) }
        val top = nats.groupingBy { it }.eachCount().maxByOrNull { it.value }
        // The club's home, set by hand in the snapshot (Counter-Strike), counts wherever its league is: Mongolia's clubs play in Asia's.
        val home = valid(st.str("home_country"))
        val orgCountry = valid(st.str("country")) ?: home ?: countryCode(st.str("country_name")) ?: (if (top != null && top.value >= 3) top.key else null)
        // (A team whose data say nothing about its region is at home where all its known players come from: Team Resilience in China.)
        val alone = if (st.str("region") == null && nats.size >= 2) nats.distinct().singleOrNull() else null
        val orgName = st.str("org")?.ifBlank { null } ?: st.str("name")!!
        val key = orgKey(titleId, orgName)
        // The academy of a real team (a second team of the same organisation in a lower league).
        val parent = st.str("academy_of")?.let { pn -> b.world.teams.firstOrNull { it.titleId == titleId && it.parentId < 0 && it.name.equals(pn, ignoreCase = true) } }
        var org = into?.let { b.world.orgs[it.orgId] } ?: parent?.let { b.world.orgs[it.orgId] } ?: b.realOrgs[key]
        // An organisation's other club in the same game (ONIC PH beside ONIC) is an organisation of its own, named after that club.
        val other = into == null && parent == null && org != null && org.teams.any { b.world.teams[it].titleId == titleId }
        if (other) org = null
        val name = cleanOrg(if (other) st.str("name")!! else orgName)
        // Where the organisation is based, when it is known (see ClubHomes); else what the data say, or the league's region.
        val based = if (other) null else ClubHomes.org(key)
        if (org == null) {
            val country = based ?: orgCountry ?: alone ?: ClubHomes.league(st.str("league_id")) ?: GameData.pickCountry(Rng.of("realorg|$titleId|${norm(name)}"), league.region)
            org = createOrg(b, GameData.countries[country]?.region ?: GameData.expand(league.region)[0], real = true)
            org.name = name
            org.short = shortOf(name, st.str("short"))
            org.country = country
            org.real = true
            b.realOrgs.putIfAbsent(key, org)
            b.nameRank[org.id] = (if (isCaps(name)) 10 else 0) + (NAME_RANK[titleId] ?: 5)
        } else {
            val rank = (if (isCaps(name)) 10 else 0) + (NAME_RANK[titleId] ?: 5)
            if (rank < (b.nameRank[org.id] ?: 99) && orgKey(name) == orgKey(org.name)) {
                b.nameRank[org.id] = rank
                org.name = name
            }
        }
        val team = into?.also { it.name = st.str("name")!!; it.short = (st.str("short") ?: it.name).take(6); it.region = league.region; it.leagueId = league.id; it.active = true; it.kind = ""; league.teamIds.add(it.id) }
            ?: createTeam(b, org, titleId, league.region, league, st.str("name")!!, st.str("short") ?: st.str("name")!!)
        // The club's own country (an organisation can field teams in several regions): the data's or its players', when
        // in the league's region; otherwise worked out from the organisation and the region (Naturalise.clubCountry).
        val leagueRegions = GameData.expand(league.region)
        fun here(cc: String) = cc in GameData.countries && (leagueRegions.isEmpty() || GameData.regionOf(cc) in leagueRegions)
        val its = if (based == null) null else ClubHomes.club(titleId, key, leagueRegions)
        team.country = home ?: valid(st.str("country"))?.takeIf { here(it) } ?: its ?: listOfNotNull(orgCountry, top?.takeIf { it.value >= 3 }?.key).firstOrNull { here(it) } ?: alone ?: ""
        team.real = true
        team.realSrc = st.str("source_url") ?: ""
        if (parent != null) {
            team.parentId = parent.id
            // A club is at home where its second team plays the country's own league (Vitality.Bee in France's LFL, G2 NORD
            // in Germany's Prime League); the second team is based with it (Naturalise.clubCountry).
            if (its == null) league.country.substringBefore(' ').takeIf { it in GameData.countries }?.let { parent.country = it }
            team.country = ""
        }
        val fans = org.fans
        org.rep = maxOf(org.rep, clamp(42 + (teamMean - 64) * 3 + b.rng.normal(0.0, 4.0), 15.0, 95.0)).roundToInt().toDouble()
        org.fans = (org.rep.pow(2.2) * 40 * GameData.economy(org.region) + b.rng.int(1000, 20000))
        org.prestige = (org.rep * 0.5).roundToInt().toDouble()
        if (org.id < b.firstOrg) {
            // An organisation a running career knows: its supporters stay, and one that had closed opens again with money to start.
            org.fans = maxOf(org.fans.takeIf { org.teams.none { x -> x != team.id && b.world.teams[x].active } } ?: 0.0, fans)
            if (org.closedSeason > 0 || org.balance < 200_000) org.balance = maxOf(org.balance, org.rep * 30000 * GameData.economy(org.region) + b.rng.int(200_000, 1_500_000))
            org.closedSeason = 0; org.distress = 0
        }
        val usable = players.take(t.teamSize + 2 + 4)
        val known = usable.map { o -> o.str("role")?.takeIf { r -> t.roles.any { it.id == r } } ?: knownRole(titleId, o.str("handle")) }
        val missing = t.lineup.filter { r -> known.withIndex().none { (i, k) -> k == r && usable[i].str("starter") != "false" } }.toMutableList()
        val flagged = usable.any { it["starter"]?.jsonPrimitive?.contentOrNull == "true" }
        val firstOfRole = HashSet<Int>()
        run { val seen = HashSet<String>(); known.forEachIndexed { i, k -> if (k != null && seen.add(k)) firstOfRole.add(i) } }
        usable.forEachIndexed { i, sp ->
            if (b.leaveOut(titleId, sp.str("handle")!!)) return@forEachIndexed
            val est = ArrayList<String>()
            // Positions worked out from recent pro matches (agents played, lanes and farm) rather than listed by the source.
            if (sp.str("role_source")?.startsWith("estimate") == true) est.add("role (from recent matches)")
            else if (sp.str("role") == null && known[i] != null) est.add(ROLE_COMPILED)
            val roleId = known[i] ?: (missing.removeFirstOrNull() ?: Rng.of("realrole|$titleId|${norm(sp.str("handle") ?: "")}").pick(t.lineup)).also { est.add("role (game assignment)") }
            val nat = natOf(sp) ?: (valid(sp.str("nationality_estimate")) ?: dev.uem.em.mgmt.Naturalise.clubCountry(b.world, team) ?: org.country).also { est.add("nationality") }
            est.add("age")
            val starter = roleId in t.lineup && (if (flagged) sp["starter"]?.jsonPrimitive?.contentOrNull == "true" else i in firstOfRole || known[i] == null)
            val pctx = realCtx(b, titleId, sp.str("handle")!!)
            val p = PlayerGen.generate(pctx, titleId, roleId, nat, clamp(pctx.rng.normal(22.0, 2.4), 17.0, 30.0).roundToInt(),
                clamp(teamMean + (if (starter) 1 else -4) + pctx.rng.normal(0.0, if (starter) 1.6 else 2.2), 35.0, 95.0))
            p.handle = sp.str("handle")!!
            val first = sp.str("first_name")
            val realName = sp.str("real_name")
            if (first != null) { p.first = first; p.last = sp.str("last_name") ?: "" }
            else if (realName != null) { val parts = realName.split(' '); p.first = parts.dropLast(1).joinToString(" "); p.last = parts.last() }
            else { p.first = ""; p.last = "" }
            p.real = true
            p.realSrc = team.realSrc
            p.realEst = est
            applyFacts(p)
            curate(b, p)
            // No real name in the data: one of the player's country, marked as generated (the owner, 17 Dec 2026).
            dev.uem.em.mgmt.RealNames.give(p)
            b.ctx.handles.add(p.handle.lowercase())
            sign(b, p, team)
        }
        // Short rosters are completed later from real free agents (never generated players).
        if (team.roster.size < t.teamSize) b.short.add(team)
        val listed = team.roster.size
        val src = team.realSrc
        val host = Regex("https?://([^/]+)").find(src)?.groupValues?.get(1) ?: "the snapshot"
        team.dataNote = if (src.contains("wildrift-esports.fandom")) "Real team, roster from the Wild Rift Esports Wiki as of early 2021 — a historical roster: no current Wild Rift source could be used"
        else "Real team, roster snapshot of ${snapshotDay(st)} ($host): ${dev.uem.em.core.counted(listed, "player")} listed"
        st.str("special")?.let { team.dataNote = it }
        st["org_rep"]?.jsonPrimitive?.doubleOrNull?.let { r -> org.rep = maxOf(org.rep, r); org.fans = (org.rep.pow(2.2) * 40 * GameData.economy(org.region) + 20000); org.prestige = (org.rep * 0.5).roundToInt().toDouble() }
        team.coach = clamp(Rng.of("realcoach|$titleId|${norm(team.name)}").normal(55 + (teamMean - 64) * 1.2, 7.0), 30.0, 92.0)
        return team
    }

    /** The day a team's roster was collected ("22 Dec 2026"). */
    private fun snapshotDay(st: JsonObject): String = runCatching {
        val (y, m, d) = st.str("collected_at")!!.take(10).split('-').map { it.toInt() }
        "$d ${listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")[m - 1]} $y"
    }.getOrDefault("20 Nov 2026")

    private val HIST_REGION = mapOf("AMER" to AMER, "EMEA" to EMEA, "APN" to "APN-KR.JP.PCS.VN.TH.ID.PH.MYSG.SA.OCE")

    /**
     * A team added at the player's request (special.json) in its league, after the rest of the world: the other
     * teams, players and coaches come out the same as without it. Players already in the world stay where they are.
     */
    private fun addSpecialTeam(b: Build, st: JsonObject, snapLeagues: List<JsonObject>) {
        val titleId = st.str("title_id")!!
        val lname = snapLeagues.firstOrNull { it.str("league_id") == st.str("league_id") }?.str("name") ?: return
        val league = b.world.leagues.firstOrNull { it.titleId == titleId && it.tier == 1 && it.name == lname } ?: return
        val taken = b.world.players.filter { it.titleId == titleId && it.real }.map { it.handle.lowercase() }.toHashSet()
        val roster = st["roster"]!!.jsonArray.filter { it.jsonObject.str("handle")?.lowercase() !in taken }
        val obj = JsonObject(st + ("roster" to kotlinx.serialization.json.JsonArray(roster)))
        val mean = b.teamRating["$titleId|${st.str("name")!!.lowercase()}"] ?: 68.0
        createRealTeam(b, obj, league, mean)
    }

    /** Real teams without a league place stay dormant; their former players are free agents. */
    private fun addHistory(b: Build, wrDormant: List<JsonObject>, skipTeams: Set<String> = emptySet(), skipPlayers: Set<String> = emptySet()) {
        val h = Json.parseToJsonElement(b.src.read("history.json")).jsonObject
        val w = b.world
        val titles = w.titles.toSet()
        val histTeams = h["teams"]!!.jsonArray.map { it.jsonObject }.map { Triple(it, it.str("title_id")!!, it.str("name")!!) } +
            wrDormant.map { Triple(it, "wildrift", it.str("name")!!) }
        data class HP(val title: String, val handle: String, val first: String?, val last: String?, val nat: String?, val role: String?, val lastTeam: String?, val retired: Boolean, val src: String)
        val histPlayers = h["players"]!!.jsonArray.map { it.jsonObject }.map { HP(it.str("title_id")!!, it.str("handle")!!, it.str("first_name"), it.str("last_name"), valid(it.str("nationality")), it.str("role"), it.str("last_team"), it.str("status") == "retired", it.str("source_url") ?: "") } +
            wrDormant.flatMap { tm -> tm["roster"]!!.jsonArray.map { it.jsonObject }.filter { it.str("status") == "player" }.map { p ->
                val parts = (p.str("real_name") ?: "").split(Regex("\\s+")).filter { it.isNotBlank() }
                HP("wildrift", p.str("handle")!!, if (parts.size > 1) parts.dropLast(1).joinToString(" ") else null, if (parts.size > 1) parts.last() else null, countryCode(p.str("nationality_name")), p.str("role"), tm.str("name"), false, tm.str("source_url") ?: "")
            } }
        val liveTeamNames = w.teams.map { "${it.titleId}|${it.name.lowercase()}" }.toHashSet()
        val dormant = HashMap<String, Team>()
        val aliases = HashMap<String, String>()
        for ((ht, titleId, name) in histTeams) {
            // A past team with a league place in this world: no second record, and its former players left it.
            val placed = b.placed["$titleId|${norm(name)}"]
            if (titleId !in titles || (placed == null && "$titleId|${name.lowercase()}" in liveTeamNames) || "$titleId|${name.lowercase()}" in skipTeams) continue
            val r = ht.str("region")
            val region = if (r != null) HIST_REGION[r] ?: r else if (titleId == "cs2" || titleId == "dota2") EMEA else "NA"
            val key = orgKey(titleId, name)
            // A club that left the game but still has a second team there (FURIA Academy) stays one organisation.
            var org = b.realOrgs[key]?.takeIf { o -> o.teams.none { w.teams[it].titleId == titleId && orgKey(titleId, w.teams[it].name) == key } }
            // Another name of a club, a second team, a national or a women's team (see PastTeams): no team of its own.
            val club = placed ?: PastTeams.clubOf(titleId, name)
            val fresh = org == null
            if (org == null) {
                val country = GameData.pickCountry(b.rng, region).let { ClubHomes.org(key) ?: it }
                org = createOrg(b, GameData.countries[country]?.region ?: GameData.expand(region).firstOrNull() ?: "NA", real = true)
                org.name = cleanOrg(name)
                org.short = shortOf(name, ht.str("short"))
                org.country = country
                org.real = true
                org.rep = clamp(b.rng.normal(32.0, 8.0), 10.0, 60.0).roundToInt().toDouble()
                if (club == null) b.realOrgs.putIfAbsent(key, org)
            }
            val team = createTeam(b, org, titleId, region, null, name, ht.str("short") ?: name)
            if (club != null) {
                // (Drawn all the same: the rest of the world does not depend on this list.)
                org.teams.remove(team.id); w.teams.removeAt(w.teams.lastIndex)
                if (fresh) w.orgs.removeAt(w.orgs.lastIndex)
                if (club.isNotEmpty()) aliases["$titleId|${name.lowercase()}"] = club
                continue
            }
            team.active = false
            team.real = true
            team.realSrc = ht.str("source_url") ?: ""
            team.elo = 1450.0
            team.dataNote = if (titleId == "wildrift") "Real team from the Wild Rift Esports Wiki (early 2021), without a league place now" else "Real team without a current league place (historical record); its former players are free agents"
            dormant["$titleId|${name.lowercase()}"] = team
        }
        // Their former players left the club behind the name.
        if (aliases.isNotEmpty()) {
            val byName = HashMap<String, Team>()
            for (x in w.teams) if (x.real && x.parentId < 0) byName.putIfAbsent("${x.titleId}|${norm(x.name)}", x)
            for ((k, club) in aliases) byName["${k.substringBefore('|')}|${norm(club)}"]?.let { dormant[k] = it }
        }
        val live = HashMap<String, HashSet<String>>()
        for (p in w.players) if (p.real) live.getOrPut(p.titleId) { HashSet() }.add(p.handle.lowercase())
        // Real players only (fictional leagues differ per save; real ratings must not).
        val avg = titles.associateWith { id -> w.players.filter { it.titleId == id && it.teamId >= 0 && it.real }.map { it.ca }.ifEmpty { listOf(62.0) }.average() }
        for (hp in histPlayers) {
            if (hp.title !in titles || "${hp.title}|${hp.handle.lowercase()}" in skipPlayers) continue
            val set = live.getOrPut(hp.title) { HashSet() }
            if (!set.add(hp.handle.lowercase())) continue
            val t = Catalogue.get(hp.title)
            val listed = hp.role?.takeIf { r -> t.roles.any { it.id == r } }
            // No position in the history pack: the facts snapshot's (Leaguepedia, or Dota 2 lanes and farm in pro matches).
            val factRole = if (listed == null) facts["${hp.title}|${norm(hp.handle)}"]?.role?.let { r -> factRoleId(hp.title, r) }?.takeIf { r -> t.roles.any { it.id == r } } else null
            val roleId = listed ?: factRole
            val team = hp.lastTeam?.let { dormant["${hp.title}|${it.lowercase()}"] }
            val pctx = realCtx(b, hp.title, hp.handle)
            val nat = hp.nat ?: team?.let { GameData.pickCountry(pctx.rng, it.region) } ?: "US"
            val p = PlayerGen.generate(pctx, t.id, roleId ?: pctx.rng.pick(t.lineup), nat, clamp(pctx.rng.normal(if (hp.retired) 27.0 else 24.0, 2.5), 18.0, 33.0).roundToInt(),
                clamp((avg[t.id] ?: 62.0) - (if (hp.retired) 8 else 5) + pctx.rng.normal(0.0, 3.0), 35.0, 90.0))
            p.handle = hp.handle
            p.first = hp.first ?: ""
            p.last = hp.last ?: ""
            p.real = true
            p.realSrc = hp.src
            p.realEst = listOfNotNull("free agent", "age", if (roleId == null) "role (game assignment)" else if (factRole != null && hp.title == "dota2") "role (from recent matches)" else if (factRole != null && hp.title == "cs2") ROLE_COMPILED else null, if (hp.nat == null) "nationality" else null)
            applyFacts(p)
            curate(b, p)
            // No real name in the data: one of the player's country, marked as generated (the owner, 17 Dec 2026).
            dev.uem.em.mgmt.RealNames.give(p)
            if (team != null) p.career.add(CareerEntry(w.season - 1, w.day, team.id, "released"))
        }
    }

    /**
     * Every player of the real past rosters (pastRosters.json) who is not yet in the world joins it as a
     * real free agent: position and flag from those rosters (else the facts snapshot), age from the facts
     * snapshot or the debut year, ability fading with the seasons since the last one on a roster. They are
     * added last, from their own random streams, so the rest of the world is generated exactly as without
     * them; the oldest retire over the next seasons like any unsigned veteran.
     */
    private fun addPastRosterPlayers(b: Build) {
        // One normalisation for every source here (the past rosters, the careers keys and the UI use it: "Noob™" is noobtm).
        fun norm(h: String) = dev.uem.em.mgmt.Careers.norm(h)
        val w = b.world
        val text = runCatching { b.src.read("pastRosters.json") }.getOrNull() ?: return
        val root = runCatching { Json.parseToJsonElement(text).jsonObject }.getOrNull() ?: return
        val teams = root["teams"]?.jsonObject ?: return
        val sources = root["sources"]?.jsonArray?.map { it.jsonPrimitive.content } ?: emptyList()
        val titles = w.titles.toSet()
        val have = HashMap<String, HashSet<String>>()
        for (p in w.players) if (p.real) have.getOrPut(p.titleId) { HashSet() }.add(norm(p.handle))
        class Agg(val title: String, val handle: String) {
            var first = 9999; var last = 0; var lastTeam = ""
            val roles = HashMap<String, Int>(); val flags = HashMap<String, Int>(); val src = sortedSetOf<Int>()
        }
        val agg = LinkedHashMap<String, Agg>()
        for ((key, v) in teams) {
            val title = key.substringBefore('|')
            if (title !in titles) continue
            val o = v.jsonObject
            val teamName = o.str("n") ?: continue
            val years = o["y"]?.jsonObject ?: continue
            for ((ys, yv) in years) {
                val year = ys.toIntOrNull() ?: continue
                for (e in yv.jsonObject["p"]?.jsonArray ?: continue) {
                    val a = e.jsonArray
                    val h = a.getOrNull(0)?.jsonPrimitive?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() } ?: continue
                    val n = norm(h)
                    if (n.isEmpty() || have[title]?.contains(n) == true) continue
                    val g = agg.getOrPut("$title|$n") { Agg(title, h) }
                    g.first = minOf(g.first, year)
                    if (year > g.last || (year == g.last && teamName < g.lastTeam)) { g.last = year; g.lastTeam = teamName }
                    a.getOrNull(1)?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }?.let { g.roles[it] = (g.roles[it] ?: 0) + 1 }
                    valid(a.getOrNull(2)?.jsonPrimitive?.contentOrNull)?.let { g.flags[it] = (g.flags[it] ?: 0) + 1 }
                    a.getOrNull(5)?.jsonArray?.forEach { x -> x.jsonPrimitive.intOrNull?.let { g.src.add(it) } }
                }
            }
        }
        // Players of the career records and the honours rosters who were on no past roster (careers keys are
        // normalised handles: the spelling comes from the honours rosters when they have it).
        val spelled = HashMap<String, String>()
        runCatching { Json.parseToJsonElement(b.src.read("honours.json")).jsonObject["events"]!!.jsonArray }.getOrNull()?.forEach { ev ->
            val o = ev.jsonObject
            val ti = o.str("t") ?: return@forEach
            for (k in listOf("wp", "rp")) o[k]?.jsonArray?.forEach { h -> h.jsonPrimitive.contentOrNull?.let { spelled.putIfAbsent("$ti|${norm(it)}", it) } }
        }
        val careers = runCatching { Json.parseToJsonElement(b.src.read("careers.json")).jsonObject["careers"]!!.jsonObject }.getOrNull()
        val playing = setOf("", "sub") + titles.flatMap { Catalogue.get(it).roles.map { r -> r.id } }
        // Players already on the past rosters keep those (their teams are resolved to the game's names there).
        val onRosters = agg.keys.toHashSet()
        if (careers != null) for ((key, v) in careers) {
            val title = key.substringBefore('|')
            val n = key.substringAfter('|')
            if (title !in titles || n.isEmpty() || have[title]?.contains(n) == true || key in onRosters) continue
            val spells = v.jsonArray.map { it.jsonArray }.filter { sp -> (sp.getOrNull(3)?.jsonPrimitive?.contentOrNull ?: "").lowercase() in playing }
            if (spells.isEmpty()) continue
            val g = agg.getOrPut("$title|$n") { Agg(title, spelled["$title|$n"] ?: n) }
            g.src.add(sources.indexOf("title rosters").coerceAtLeast(0))
            for (sp in spells) {
                val team = sp.getOrNull(0)?.jsonPrimitive?.contentOrNull ?: continue
                val y0 = sp.getOrNull(1)?.jsonPrimitive?.contentOrNull?.take(4)?.toIntOrNull() ?: continue
                val y1 = sp.getOrNull(2)?.jsonPrimitive?.contentOrNull?.take(4)?.toIntOrNull() ?: w.season - 1
                g.first = minOf(g.first, y0)
                if (y1 > g.last || (y1 == g.last && team < g.lastTeam)) { g.last = y1; g.lastTeam = team }
                sp.getOrNull(3)?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() && it != "sub" }?.let { g.roles[it] = (g.roles[it] ?: 0) + 1 }
            }
        }
        if (agg.isEmpty()) return
        val avg = titles.associateWith { id -> w.players.filter { it.titleId == id && it.teamId >= 0 && it.real }.map { it.ca }.ifEmpty { listOf(62.0) }.average() }
        val teamByName = HashMap<String, Team>()
        for (tm in w.teams) if (tm.real) {
            teamByName.putIfAbsent("${tm.titleId}|${tm.name}", tm); teamByName.putIfAbsent("${tm.titleId}|${norm(tm.name)}", tm)
            // A past team goes by a name of its own here ("Griffin"), the records by theirs ("Griffin (Korean Team)").
            PastTeams.find(tm)?.let { teamByName.putIfAbsent("${tm.titleId}|${norm(it.record)}", tm) }
        }
        // The names in the records that are another name of a club.
        for ((title, l) in PastTeams.others()) for ((n, club) in l) if (club.isNotEmpty()) teamByName["$title|${norm(club)}"]?.let { teamByName.putIfAbsent("$title|${norm(n)}", it) }
        for (g in agg.values.sortedWith(compareBy({ it.title }, { norm(it.handle) }))) {
            val t = Catalogue.get(g.title)
            val listed = g.roles.entries.filter { (r, _) -> t.roles.any { it.id == r } }.sortedWith(compareBy({ -it.value }, { it.key })).firstOrNull()?.key
            val factRole = if (listed == null) facts["${g.title}|${norm(g.handle)}"]?.role?.let { r -> factRoleId(g.title, r) }?.takeIf { r -> t.roles.any { it.id == r } } else null
            val roleId = listed ?: factRole
            val team = teamByName["${g.title}|${g.lastTeam}"] ?: teamByName["${g.title}|${norm(g.lastTeam)}"]
            val pctx = realCtx(b, g.title, g.handle)
            val flag = g.flags.entries.sortedWith(compareBy({ -it.value }, { it.key })).firstOrNull()?.key
            val nat = flag ?: team?.let { tm -> w.orgs.getOrNull(tm.orgId)?.country?.takeIf { GameData.countries.containsKey(it) } ?: GameData.pickCountry(pctx.rng, tm.region) } ?: "US"
            // Debut at about 19; the facts snapshot's birthday wins when there is one.
            val age = (w.season - g.first + 19).coerceIn(17, 40)
            val since = (w.season - 1 - g.last).coerceAtLeast(0)
            val ca = clamp((avg[t.id] ?: 62.0) - 5 - 2.2 * since + pctx.rng.normal(0.0, 3.0), 30.0, 85.0)
            val p = PlayerGen.generate(pctx, t.id, roleId ?: pctx.rng.pick(t.lineup), nat, age, ca)
            p.handle = g.handle
            // Real names only where the facts snapshot has them (the rosters list handles); else RealNames gives one below.
            p.first = ""; p.last = ""
            p.real = true
            p.realSrc = "Past rosters: " + g.src.mapNotNull { sources.getOrNull(it) }.ifEmpty { listOf("real-data snapshot") }.joinToString(", ")
            p.realEst = listOfNotNull("free agent", "age", if (roleId == null) "role (game assignment)" else if (factRole != null && g.title == "cs2") ROLE_COMPILED else null, if (flag == null) "nationality" else null)
            applyFacts(p)
            curate(b, p)
            // No real name in the data: one of the player's country, marked as generated (the owner, 17 Dec 2026).
            dev.uem.em.mgmt.RealNames.give(p)
            if (team != null) p.career.add(CareerEntry(w.season - 1, w.day, team.id, "released"))
        }
    }

    /**
     * Real teams the snapshot listed fewer than a full lineup for are completed with real free agents
     * (players of the same game without a team, the needed position first, the same region preferred).
     * Generated players are used only when no real free agent is left.
     */
    private fun fillShortRosters(b: Build) {
        val w = b.world
        for (team in b.short) {
            val t = Catalogue.get(team.titleId)
            val regions = GameData.expand(team.region).toSet()
            while (team.roster.size < t.teamSize) {
                val have = team.roster.map { w.players[it].roles[0] }.toSet()
                val need = t.lineup.firstOrNull { it !in have }
                val pool = w.players.filter { it.real && !it.retired && it.teamId < 0 && it.titleId == team.titleId }
                val pick = pool.filter { need == null || it.roles[0] == need || it.roles.getOrNull(1) == need }
                    .maxByOrNull { it.ca + (if (GameData.regionOf(it.nat) in regions) 8 else 0) + (if (it.roles[0] == need) 4 else 0) }
                    ?: pool.maxByOrNull { it.ca + (if (GameData.regionOf(it.nat) in regions) 8 else 0) }
                if (pick != null) {
                    if (need != null && pick.roles[0] != need) pick.roles = listOf(need) + pick.roles.filter { it != need }
                    sign(b, pick, team)
                    pick.career.add(CareerEntry(w.season, w.day, team.id, "signed"))
                    team.dataNote += "; ${pick.handle} (real free agent) completes the lineup"
                } else {
                    val roleId = need ?: t.lineup[0]
                    val gp = PlayerGen.generate(GenCtx(w, Rng.of("fill|${w.seed}|${team.titleId}|${norm(team.name)}|${team.roster.size}")), team.titleId, roleId, w.orgs[team.orgId].country, 20, 60.0)
                    gp.realEst = listOf("generated: no real free agent left to complete ${team.name}")
                    sign(b, gp, team)
                    team.dataNote += "; 1 generated player (no real free agent left)"
                }
            }
        }
    }

    /** Free agents and prospects in each title (about 22% / 12% of the rostered players). */
    private fun freeAgents(b: Build) {
        val w = b.world
        for (id in w.titles) {
            val t = Catalogue.get(id)
            val pop = Catalogue.POPULARITY[id]!!
            val rostered = w.teams.count { it.titleId == id && it.active } * (t.teamSize + 2)
            val regs = w.leagues.filter { it.titleId == id }.flatMap { GameData.expand(it.region) }.ifEmpty { listOf("NA") }
            repeat((rostered * 0.22).roundToInt()) {
                PlayerGen.generate(b.ctx, id, null, GameData.pickNationality(b.rng, regs, t.isMoba, pop), clamp(b.rng.normal(22.0, 3.5), 16.0, 33.0).roundToInt(), clamp(b.rng.normal(58.0, 6.0), 35.0, 85.0))
            }
            repeat((rostered * 0.12).roundToInt()) {
                PlayerGen.generate(b.ctx, id, null, GameData.pickNationality(b.rng, regs, t.isMoba, pop), b.rng.int(14, 17), clamp(b.rng.normal(47.0, 6.0), 30.0, 68.0), b.rng.normal(4.0, 3.0))
            }
        }
    }
}
