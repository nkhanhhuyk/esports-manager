package dev.uem.em.comp

import dev.uem.em.core.Dates
import dev.uem.em.core.Pace
import dev.uem.em.core.runAll
import dev.uem.em.data.GameData
import dev.uem.em.model.BracketNode
import dev.uem.em.model.CompTier
import dev.uem.em.model.Competition
import dev.uem.em.model.Fixture
import dev.uem.em.model.QualEntry
import dev.uem.em.model.League
import dev.uem.em.model.Stage
import dev.uem.em.model.StageType
import dev.uem.em.model.Standing
import dev.uem.em.model.Team
import dev.uem.em.model.Trophy
import dev.uem.em.model.World
import dev.uem.em.titles.Catalogue
import dev.uem.em.titles.TitleDef
import kotlin.math.ceil
import kotlin.math.ln
import kotlin.math.pow

/**
 * The season calendar (ported from the web version): three league splits per tier-1 / tier-2 league,
 * then three internationals — First Stand after split 1 (hard Fearless in MOBAs), the Mid-Season
 * Invitational after split 2 (double-elimination bracket) and the World Championship after split 3
 * (circuit points decide the seeds).
 */
object Season {
    /** A split: number, start (month, day), its usual match days, and the weeks its double round robin may take. */
    private class Split(val n: Int, val m: Int, val d: Int, val dows: List<Int>, val weeks: Int)

    // Every league's regular season is a double round robin (each pair meets twice); a big league plays more days a
    // week so the split still ends before the event that follows it (First Stand, the mid-season event, Worlds).
    private val SPLITS = listOf(Split(1, 1, 9, listOf(5, 6, 0), 6), Split(2, 3, 27, listOf(5, 6), 9), Split(3, 7, 24, listOf(4, 5, 6, 0), 5))
    /**
     * The leagues below the VCT (Challengers) play between the VCT's own events since its open format (2027: qualifiers on
     * 8 Jan, 22 Mar and 27 Jul, the territories' events on 16 Jan, 5 Apr and 6 Aug): their clubs can enter every open
     * qualifier, and one that comes through never has two matches at once.
     */
    private val CHALLENGERS_SPLITS = listOf(Split(1, 2, 6, listOf(5, 6, 0), 4), Split(2, 4, 27, listOf(5, 6, 0), 5), Split(3, 8, 28, listOf(5, 6, 0), 4))
    /** Days of the week used when a split needs more match days than usual (weekends first). */
    private val EXTRA_DAYS = listOf(5, 6, 0, 4, 3, 2, 1)
    private val SPLIT_POINTS = listOf(90, 70, 50, 40, 30, 30, 10, 10, 5, 5, 5, 5)
    private val FS_POINTS = listOf(70, 50, 40, 40, 20, 20, 20, 20)
    private val MSI_POINTS = listOf(100, 80, 60, 60, 40, 40, 40, 40, 20, 20, 20, 20, 10, 10, 10, 10)

    fun splitWeight(split: Int) = when (split) { 3 -> 1.5; 2 -> 1.25; else -> 1.0 }
    /** The last day of the competitions: awards, the season's review and the board's verdict. The rosters stay as they are until the year ends. */
    fun endDay(season: Int) = Dates.day(season, 11, 22)
    /** The 1 January after a season: contracts ended the day before, the next season begins with every move, and the winter window opens. */
    fun newYear(season: Int) = Dates.day(season + 1, 1, 1)
    /** The season's competitions are over and the next season has not begun (22 November to 31 December). */
    fun over(w: World) = w.day >= endDay(w.season)
    /** The day the world changed to a season: 1 January (22 November of the year before until 24 Dec 2026's version). Its moves carry this date. */
    fun turn(w: World, season: Int) = if (w.yearStart in 1..season) Dates.day(season, 1, 1) else endDay(season - 1)
    /** Does a day belong to a season? (A season that used to begin on 22 November began in the evening: the day's matches were the old one's.) */
    fun holds(w: World, season: Int, day: Int): Boolean {
        fun first(s: Int) = turn(w, s) + (if (w.yearStart in 1..s) 0 else 1)
        return day >= first(season) && day < first(season + 1)
    }

    val REAL_EVENTS: Map<String, Map<String, Pair<String, String>>> = mapOf(
        "lol" to mapOf("fs" to ("First Stand" to "FST"), "msi" to ("Mid-Season Invitational" to "MSI"), "worlds" to ("League of Legends World Championship" to "Worlds")),
        "mlbb" to mapOf("msi" to ("MLBB Mid Season Cup" to "MSC"), "worlds" to ("MLBB M-Series World Championship" to "M-Series")),
        "valorant" to mapOf("fs" to ("VALORANT Masters (spring)" to "Masters I"), "msi" to ("VALORANT Masters (summer)" to "Masters II"), "worlds" to ("VALORANT Champions" to "Champions")),
        "cs2" to mapOf("msi" to ("Counter-Strike Major (first half)" to "Major I"), "worlds" to ("Counter-Strike Major (second half)" to "Major II")),
        "dota2" to mapOf("worlds" to ("The International" to "TI")),
        "hok" to mapOf("msi" to ("Honor of Kings World Cup" to "KWC"), "worlds" to ("Honor of Kings International Championship" to "KIC")),
    )

    private fun stage(name: String, type: StageType, start: Int, bestOf: Int, dows: List<Int> = listOf(5, 6), groups: Int = 0, advance: Int = 0, daysBetween: Int = 2) =
        Stage(name, type, start, bestOf, dows, groups, advance, daysBetween)

    fun leagueStrength(l: League): Double {
        val pop = Catalogue.POPULARITY[l.titleId]!!
        pop[l.region]?.let { return it.toDouble() }
        val parts = l.region.substringAfter('-', "").split('.').filter { it.isNotEmpty() }
        return if (parts.isEmpty()) 30.0 else parts.maxOf { pop[it] ?: 0 } * 0.85
    }

    internal fun allocate(strengths: List<Double>, total: Int, maxPer: Int = 4): IntArray {
        val n = strengths.size
        val slots = IntArray(n) { 1 }
        var left = total - n
        val w = strengths.map { maxOf(1.0, it).pow(1.5) }
        while (left > 0) {
            var best = -1
            var bs = -1.0
            for (i in 0 until n) {
                if (slots[i] >= maxPer) continue
                val s = w[i] / (slots[i] + 0.5)
                if (s > bs) { bs = s; best = i }
            }
            if (best < 0) break
            slots[best]++
            left--
        }
        return slots
    }

    internal fun mk(w: World, t: TitleDef, season: Int, name: String, short: String, tier: CompTier, league: League?, entrants: List<String>, stages: List<Stage>, prize: Double, prestige: Int, points: List<Int>, split: Int = 0, key: String = ""): Competition {
        val defKey = key.ifBlank { if (league != null) "${t.id}:L${league.id}:split$split" else "" }
        // An event family's prestige evolves (comp.Prestige); each edition keeps the value it starts with.
        val pres = if (defKey.isEmpty()) prestige else Prestige.of(w, defKey, prestige)
        // Prize pools are dynamic: the game's popularity, the event's reputation, the local market (see Prizes).
        val pool = if (tier == CompTier.CUSTOM) (prize / 1000).toInt() * 1000.0 else Prizes.pool(w, t, tier, league, defKey, pres, prize)
        val c = Competition(w.comps.size, name, short, t.id, season, tier, league?.id ?: -1, split, league?.region ?: "", entrants, stages.toMutableList(),
            startDay = stages[0].startDay, circuitPoints = points, prizePool = pool, prestige = pres,
            defKey = defKey, rules = Rulesets.of(t.id, season).id)
        w.comps.add(c)
        Fearless.assign(w, t, c)
        return c
    }

    private fun matchDays(from: Int, count: Int, dows: List<Int>): List<Int> {
        val out = ArrayList<Int>()
        var d = from
        while (out.size < count) {
            if (Dates.dow(d) in dows) out.add(d)
            d++
        }
        return out
    }

    private fun international(t: TitleDef, n: Int, start: Int): List<Stage> {
        val (std, po, _) = t.formats
        return when {
            n >= 16 -> listOf(Stage("Swiss Stage", StageType.SWISS, start, std.n, listOf(0, 1, 2, 3, 4, 5, 6), advance = 8, daysBetween = 1), stage("Knockout Stage", StageType.SINGLE_ELIM, start + 9, po.n, daysBetween = 3))
            n >= 7 -> listOf(stage("Group Stage", StageType.GROUPS, start, std.n, listOf(0, 1, 2, 3, 4, 5, 6), groups = maxOf(2, Math.round(n / 4.0).toInt()), advance = 2), stage("Knockout Stage", StageType.SINGLE_ELIM, start + 6, po.n, daysBetween = 3))
            else -> listOf(stage("Knockout Stage", StageType.SINGLE_ELIM, start, po.n, daysBetween = 3))
        }
    }

    /** Esports World Cup club championship points by placing in each game's event. */
    val EWC_CLUB_POINTS = listOf(1000, 600, 350, 350, 150, 150, 150, 150)
    const val EWC = "Esports World Cup"
    const val ENC = "Esports Nations Cup"
    private val EWC_CLUB_PRIZE = listOf(3_500_000.0, 2_000_000.0, 1_000_000.0, 600_000.0, 500_000.0, 400_000.0, 300_000.0, 250_000.0)

    /** Esports World Cup club championship: organisations by points over every game's event of the season. */
    fun ewcClubStandings(w: World, season: Int): List<Triple<Int, Int, Int>> {
        val pts = HashMap<Int, IntArray>() // org → points, events
        for (c in w.comps) {
            if (c.season != season || !c.name.startsWith(EWC) || !c.done) continue
            c.placements.forEachIndexed { i, tid -> val org = w.teams[tid].orgId; val a = pts.getOrPut(org) { IntArray(2) }; a[0] += EWC_CLUB_POINTS.getOrElse(i) { 50 }; a[1]++ }
        }
        return pts.entries.sortedByDescending { it.value[0] }.map { Triple(it.key, it.value[0], it.value[1]) }
    }

    /** When the last game's Esports World Cup ends: the club championship prizes. */
    fun ewcClubPayout(w: World, season: Int) {
        if (w.comps.any { it.season == season && it.name.startsWith(EWC) && !it.done }) return
        if (w.news.any { it.title == "$EWC $season Club Championship" }) return
        val table = ewcClubStandings(w, season)
        table.take(EWC_CLUB_PRIZE.size).forEachIndexed { i, (org, p, _) -> dev.uem.em.mgmt.Economy.ledger(w, w.orgs[org], "prize", EWC_CLUB_PRIZE[i], "$EWC Club Championship: ${dev.uem.em.core.ordinal(i + 1)} ($p points)") }
        table.firstOrNull()?.let { (org, p, n) -> w.news.add(dev.uem.em.model.News(w.day, "$EWC $season Club Championship", "${w.orgs[org].name} win the Club Championship with $p points from ${dev.uem.em.core.counted(n, "event")}.")) }
    }

    /** Short names of the continents for qualifier names. */
    private val CONTINENT_SHORT = mapOf("Asia" to "AS", "Europe" to "EU", "North America" to "NA", "South America" to "SA", "Africa" to "AF", "Oceania" to "OC")

    /** Whether a competition is an Esports Nations Cup qualifier. */
    fun isEncQualifier(c: Competition) = c.entrants.any { it.startsWith("continent:") }

    /**
     * A continent's Nations Cup qualifier: every nation, in small best-of-one groups (Monday to
     * Wednesday), then a best-of-three bracket the week after. The two finalists qualify.
     */
    private fun encQualifier(w: World, t: TitleDef, season: Int, continent: String, ti: Int, ci: Int): Competition {
        val n = dev.uem.em.mgmt.Extras.nationsOf(continent).size
        var start = Dates.day(season, 4, 6) + 7 * ((ti + ci) % 4)
        while (Dates.dow(start) != 1) start++
        val groups = when { n >= 40 -> (n + 3) / 4; n >= 24 -> 8; n >= 10 -> 4; n >= 5 -> 2; else -> 0 }
        val advance = if (groups >= 9) 1 else 2
        val stages = ArrayList<Stage>()
        if (groups > 0) stages.add(stage("Group Stage", StageType.GROUPS, start, 1, listOf(1, 2, 3), groups = groups, advance = advance, daysBetween = 1))
        stages.add(stage("Playoffs", StageType.SINGLE_ELIM, if (groups > 0) start + 7 else start, 3, listOf(1, 2, 3, 4), daysBetween = 1))
        val c = mk(w, t, season, "$ENC $season ${continent} Qualifier — ${t.name}", "ENC ${CONTINENT_SHORT[continent] ?: continent} Q ${t.short}", CompTier.INTERNATIONAL, null,
            listOf("continent:${t.id}:$continent"), stages, t.prizeScale * 40_000, 30, emptyList())
        c.finalBo = 3
        c.realName = true
        return c
    }

    /** The lower league a team plays in when it leaves [upper]: its country's own league, one of its region, else the strongest. */
    fun homeLower(w: World, upper: League, team: dev.uem.em.model.Team): League? {
        // The club's own country: an organisation with teams on several continents has one country on its record.
        val cc = dev.uem.em.mgmt.Naturalise.clubCountry(w, team) ?: w.orgs[team.orgId].country
        // (A top league with only its clubs' second teams below it: the club plays among them, see Circuits.GUESTS.)
        return lowerFor(w.leagues.filter { it.upperId == upper.id && it.tier == 2 && !it.academy && it.until == 0 }, cc, GameData.regionOf(cc)) ?: dev.uem.em.mgmt.Academies.academyLeague(w, upper)
    }

    /** Of [lowers], the league of [country]; else one of [region] (a league of the whole region before another country's own); else the strongest. */
    fun lowerFor(lowers: List<League>, country: String, region: String): League? =
        lowers.firstOrNull { it.isHome(country) }
            ?: lowers.filter { region in GameData.expand(it.region) || GameData.lies(country, GameData.expand(it.region)) }.minByOrNull { if (it.country.isEmpty()) 0 else 1 }
            ?: lowers.maxByOrNull { leagueStrength(it) }

    /** Move a team to another league (its academy steps out of a league its parent now plays in). */
    fun moveTeam(w: World, team: dev.uem.em.model.Team, to: League) {
        w.leagues.getOrNull(team.leagueId)?.teamIds?.remove(team.id)
        team.leagueId = to.id
        if (team.id !in to.teamIds) to.teamIds.add(team.id)
        for (a in w.teams) if (a.parentId == team.id && a.leagueId == to.id) {
            to.teamIds.remove(a.id); a.leagueId = -1
            w.news.add(dev.uem.em.model.News(w.day, "${a.name} leave ${to.short}", "With ${team.name} in ${to.name}, their academy cannot play there and continues as a development squad.", listOf(a.id)))
        }
    }

    /**
     * End of season: the top two of each promotion tournament play the tier-1 league next season,
     * the tier-1 teams that missed out go down to their home lower league.
     */
    fun applyPromotions(w: World) {
        for (c in w.comps) {
            if (c.season != w.season || c.promoLeague < 0 || !c.done) continue
            val upper = w.leagues[c.promoLeague]
            val wasUp = c.teamIds.filter { w.teams[it].leagueId == upper.id }
            val slots = wasUp.size
            val winners = c.placements.take(slots)
            val up = winners.filter { it !in wasUp && w.teams[it].active }
            val down = wasUp.filter { it !in winners }
            // Survival series: the last place goes down and the best lower team comes up without playing.
            val bn = c.entrants.firstOrNull { it.startsWith("bottomnth:") }?.split(':')?.getOrNull(1)?.toIntOrNull()?.let { w.comps[it] }
            val pn = c.entrants.firstOrNull { it.startsWith("promonth:") }?.split(':')?.getOrNull(1)?.toIntOrNull()?.let { w.comps[it] }
            if (bn != null && pn != null) {
                val directDown = bn.placements.lastOrNull { w.teams[it].leagueId == upper.id && w.teams[it].active && it !in c.teamIds }
                val directUp = pn.placements.firstOrNull { it !in c.teamIds && mayGoUp(w, pn, upper.id, it) }
                if (directDown != null && directUp != null) {
                    homeLower(w, upper, w.teams[directDown])?.let { to ->
                        moveTeam(w, w.teams[directDown], to)
                        dev.uem.em.mgmt.Career.moved(w, w.teams[directDown], false, to.short)
                        w.news.add(dev.uem.em.model.News(w.day, "${w.teams[directDown].name} relegated to ${to.short}", "${w.teams[directDown].name} finished last in ${upper.name} and go down directly.", listOf(directDown)))
                        moveTeam(w, w.teams[directUp], upper)
                        dev.uem.em.mgmt.Career.moved(w, w.teams[directUp], true, upper.short)
                        w.news.add(dev.uem.em.model.News(w.day, "${w.teams[directUp].name} promoted to ${upper.short}", "${w.teams[directUp].name} won ${pn.short} and go up directly.", listOf(directUp)))
                    }
                }
            }
            if (up.size != down.size) continue
            for (tid in down) {
                val team = w.teams[tid]
                val to = homeLower(w, upper, team)
                if (to == null) {
                    // Nothing below the league: the club plays the amateur circuit.
                    dev.uem.em.mgmt.Circuits.toAmateur(w, team, upper)
                    w.news.add(dev.uem.em.model.News(w.day, "${team.name} lose their place in ${upper.short}", "${team.name} lost ${c.name} and play the amateur circuit next season.", listOf(tid)))
                    continue
                }
                moveTeam(w, team, to)
                dev.uem.em.mgmt.Career.moved(w, team, false, to.short)
                w.news.add(dev.uem.em.model.News(w.day, "${team.name} relegated to ${to.short}", "${team.name} finished outside the top $slots of ${c.name} and play ${to.name} next season.", listOf(tid)))
            }
            for (tid in up) {
                val team = w.teams[tid]
                val from = w.leagues.getOrNull(team.leagueId)
                // (An amateur champion that beat the league's last club signs its players to contracts.)
                if (team.kind.isNotEmpty()) dev.uem.em.mgmt.Circuits.toTop(w, team, upper, c.name) else { moveTeam(w, team, upper); dev.uem.em.mgmt.Career.moved(w, team, true, upper.short) }
                w.news.add(dev.uem.em.model.News(w.day, "${team.name} promoted to ${upper.short}", "${team.name}${from?.let { " (${it.short})" } ?: ""} earned a place in ${upper.name} through ${c.name}.", listOf(tid)))
            }
        }
    }

    /**
     * A club placed in [src] that may go up to league [upperId]: a first team, still in the lower league that played it (a
     * Regional Masters belongs to no league: any club of a lower league under the same top league).
     */
    internal fun mayGoUp(w: World, src: Competition, upperId: Int, tid: Int): Boolean = w.teams[tid].let { t ->
        t.active && t.parentId < 0 && (t.leagueId == src.leagueId || (src.leagueId < 0 && w.leagues.getOrNull(t.leagueId)?.upperId == upperId))
    }

    fun plan(w: World, season: Int) = planParts(w, season).runAll()

    /** [plan] in parts (see [Pace]): one game after another, then the host cities. */
    fun planParts(w: World, season: Int): Sequence<Unit> = sequence {
        val first = w.comps.size
        w.titles.forEachIndexed { ti, titleId -> planTitle(w, season, ti, titleId); yield(Unit) }
        // Host cities for this season's international events: first those that are known, then the bids (earliest event first, so no city hosts two at once).
        val events = w.comps.drop(first).filter { c -> (c.tier == CompTier.INTERNATIONAL || c.tier == CompTier.WORLDS) && !isEncQualifier(c) && c.defKey.isNotEmpty() }.sortedBy { it.startDay }
        for (c in events) if (c.name.startsWith(EWC)) { c.host = "Riyadh, SA"; c.hostNote = "The Esports World Cup is held in Riyadh." } else Hosts.announced(c)
        for (c in events) Hosts.choose(w, c)
    }

    /**
     * A top league without a promotion tournament (its second division is its own, or its clubs' second teams') defends one place a
     * year since 24 Dec 2026: its last club plays the best independent club of that division, best of five. A division of second
     * teams has one only after an amateur champion went up to it ([dev.uem.em.mgmt.Circuits.above]). Not in a league that a rule
     * change closed.
     */
    private fun challenge(w: World, t: TitleDef, season: Int, upper: League, splits: Map<Int, List<Competition>>, D: (Int, Int) -> Int) {
        if (Formats.proRel(w, upper) == false) return
        val division = w.leagues.getOrNull(upper.lowerId)?.takeIf { it.until == 0 && it.upperId == upper.id && !it.academy } ?: dev.uem.em.mgmt.Academies.academyLeague(w, upper) ?: return
        if (division.teamIds.none { id -> w.teams[id].let { it.active && it.parentId < 0 } }) return
        val last = splits[upper.id]?.lastOrNull() ?: return
        val low = splits[division.id]?.lastOrNull() ?: return
        val c = mk(w, t, season, "${upper.name} Promotion Series $season", "${upper.short} PRO", CompTier.CHALLENGER, null, listOf("bottom:${last.id}:1", "promo:${low.id}:1"),
            listOf(stage("Promotion Series", StageType.SINGLE_ELIM, D(10, 13), t.formats.third.n, listOf(1, 2, 3), daysBetween = 1)), t.prizeScale * 60_000, 20, emptyList())
        c.promoLeague = upper.id
        c.realName = true
    }

    /** From this many lower leagues on, a league's promotion places go through its [regionalMasters]. */
    private const val MANY_LOWERS = 4

    /**
     * The best two clubs of every lower league under a top league meet after the last split (LoL's EMEA Masters for the
     * LEC's national and regional leagues): the title their clubs play for when the top league has no promotion, and the
     * way to its promotion tournament when it has and there are [MANY_LOWERS] or more lower leagues.
     */
    private fun regionalMasters(w: World, t: TitleDef, season: Int, upper: League, splits: Map<Int, List<Competition>>, D: (Int, Int) -> Int): Competition? {
        val up = Formats.promotionLowers(w, upper)
        val lows = Formats.independentLowers(w, upper).filter { it.until == 0 }.mapNotNull { splits[it.id]?.lastOrNull() }
        if (lows.size < 3 || (up.isNotEmpty() && up.size < MANY_LOWERS)) return null
        val real = t.id == "lol" && upper.short == "LEC"
        val c = mk(w, t, season, (if (real) "EMEA Masters" else "${upper.short} Regional Masters") + " $season", if (real) "EMEA M" else "${upper.short} RM", CompTier.CHALLENGER, null,
            lows.map { "top:${it.id}:2" }, international(t, lows.size * 2, D(10, 13)), t.prizeScale * 120_000, 35, emptyList(), key = "${t.id}:masters:L${upper.id}")
        c.realName = real
        return c
    }

    /** A league's three splits: a regular season, then playoffs. */
    private fun planSplits(w: World, t: TitleDef, season: Int, l: League, D: (Int, Int) -> Int, calendar: List<Split> = SPLITS): MutableList<Competition> {
        val size = l.teamIds.size
        val strength = leagueStrength(l)
        val prizeBase = t.prizeScale * 1_000_000 * (if (l.tier == 1) 0.08 else 0.012) * (0.4 + strength / 100)
        val list = ArrayList<Competition>()
        // The league's format this season (reviewed now and then: regular season, playoff size, format, best-of).
        val lf = Formats.leagueFormat(w, t, l, season, size)
        for (sp in calendar) {
            val dbl = lf.rs == "drr"
            val rounds = (if (size % 2 == 0) size - 1 else size) * (if (dbl) 2 else 1)
            val perWeek = maxOf(sp.dows.size, kotlin.math.ceil(rounds / sp.weeks.toDouble()).toInt()).coerceAtMost(7)
            val dows = if (perWeek <= sp.dows.size) sp.dows else (sp.dows + EXTRA_DAYS.filter { it !in sp.dows }).take(perWeek)
            val opening = D(sp.m,sp.d) - RegionalCalendar.offset(t.id,l.region)
            val days = matchDays(opening, rounds, dows)
            val poType = if (lf.po == "double") StageType.DOUBLE_ELIM else StageType.SINGLE_ELIM
            val take = minOf(lf.teams, size)
            val regAdv = Stage("Regular Season", if (dbl) StageType.DRR else StageType.RR, opening, t.formats.first.n, dows, advance = take)
            val po = stage("Playoffs", poType, days.last() + 4, lf.bo, daysBetween = if (poType == StageType.DOUBLE_ELIM || lf.po == "gauntlet") 2 else 3)
            if (lf.po == "gauntlet") po.variant = "gauntlet"
            list.add(mk(w, t, season, "${l.name} $season Split ${sp.n}", "${l.short} S${sp.n}", if (l.tier == 1) CompTier.LEAGUE else CompTier.CHALLENGER, l,
                listOf("league:${l.id}"), listOf(regAdv, po), prizeBase * (if (sp.n == 1) 0.7 else 1.0), if (l.tier == 1) (25 + strength * 0.3).toInt() else 12,
                if (l.tier == 1) SPLIT_POINTS else emptyList(), sp.n))
        }
        return list
    }

    /** One game's competitions of a season ([ti]: its place among the career's games, which shifts its days a little). */
    private fun planTitle(w: World, season: Int, ti: Int, titleId: String) {
        val t = Catalogue.get(titleId)
        val off = ti % 3
        fun D(m: Int, d: Int) = Dates.day(season, m, d) + off
        // Reforms announced for this season take effect first (a new format, leagues expanded, merged or split).
        if (Formats.applies(titleId)) Formats.applyPending(w, titleId, season)
        // Every world championship opens with a play-in / wildcard by default (once per save; then only reviews change it).
        Formats.defaultWorldPlayIn(w, titleId, season)
        val tier1 = w.leagues.filter { it.titleId == titleId && it.tier == 1 && it.until == 0 }.sortedByDescending { leagueStrength(it) }
        // International places follow the leagues' two-year coefficient (every game; see Coefficients).
        if (Formats.applies(titleId)) Coefficients.reseat(w, titleId, season, tier1)
        else { Coefficients.record(w, titleId, season - 2); Coefficients.record(w, titleId, season - 1) }
        val tier2 = w.leagues.filter { it.titleId == titleId && it.tier == 2 && it.until == 0 }
        if (titleId == "valorant" && Rulesets.vctOpen(season) && tier1.isNotEmpty()) {
            // The national and regional leagues below the VCT play their splits too; their clubs enter the open qualifiers.
            for (l in tier2) planSplits(w, t, season, l, ::D, CHALLENGERS_SPLITS)
            planVctOpen(w, t, season, tier1, ::D)
            wildcard(w, t, season, tier1, D(10, 3))
            rivalryCup(w, t, season, tier1, ::D)
            allStarEvent(w, t, season, tier1, ::D)
            nationsCup(w, t, season, ti)
            return
        }
        val splitComps = HashMap<Int, MutableList<Competition>>()
        for (l in tier1 + tier2) splitComps[l.id] = planSplits(w, t, season, l, ::D)
        if (tier1.isEmpty()) return
        // Promotion tournaments: a tier-1 league with its own lower leagues (LCP: LJL, PCS, VCS) puts its
        // last two teams against the lower leagues' champions (the strongest lower league sends two); the
        // top two play the tier-1 league next season. Midweek in October, after the last splits.
        for (upper in tier1) {
            val masters = regionalMasters(w, t, season, upper, splitComps, ::D)
            // Independent lower leagues only (not an academy league; the upper league's own Challengers division only when
            // a major patch opened the league up — see Formats.proRel). A franchised league has none.
            val lowers = Formats.promotionLowers(w, upper)
            if (lowers.isEmpty()) challenge(w, t, season, upper, splitComps, ::D)
            if (lowers.isEmpty() || upper.teamIds.size < 6) continue
            val last = splitComps[upper.id]?.lastOrNull() ?: continue
            val fmt = w.formats[titleId]?.promo?.get(upper.id) ?: "rr"
            val playoff = fmt == "playoff"
            val survival = fmt == "survival"
            // Playoffs: the bottom two against the lower leagues' best two, cross-seeded (9th vs the best, 10th vs the second);
            // the two semi-final winners take the places (the final decides nothing but the title).
            // Survival series: the last place goes down and the best lower team comes up directly; the second-last plays
            // the lower leagues' second-best in one series for the last place.
            val lowSplit = splitComps[lowers[0].id]!!.last().id
            // Many lower leagues: their best two are those of their Masters, whatever the promotion's format (later in the month).
            val viaMasters = masters != null && lowers.size >= MANY_LOWERS
            val from = if (viaMasters) masters!!.id else lowSplit
            val day = if (viaMasters) D(10, 29) else D(10, 13)
            val rules = when {
                survival -> listOf("bottomnth:${last.id}:2", "promonth:$from:2")
                viaMasters -> listOf("bottom:${last.id}:2", "promo:$from:2")
                playoff -> listOf("bottom:${last.id}:2") + (if (lowers.size == 1) listOf("promo:$lowSplit:2") else lowers.take(2).map { "promo:${splitComps[it.id]!!.last().id}:1" })
                else -> listOf("bottom:${last.id}:2") + lowers.mapIndexed { i, l -> "promo:${splitComps[l.id]!!.last().id}:${if (i == 0) 2 else 1}" }
            }
            val pc = mk(w, t, season, when { survival -> "${upper.name} Survival Series $season"; playoff -> "${upper.name} Promotion Playoffs $season"; else -> "${upper.name} Promotion $season" }, "${upper.short} PRO", CompTier.CHALLENGER, null, rules,
                listOf(when {
                    survival -> stage("Survival Series", StageType.SINGLE_ELIM, day, t.formats.third.n, listOf(1, 2, 3), daysBetween = 1)
                    playoff -> stage("Promotion Playoffs", StageType.SINGLE_ELIM, day, t.formats.second.n, listOf(1, 2, 3), daysBetween = 1)
                    else -> stage("Promotion", StageType.RR, day, t.formats.second.n, listOf(1, 2, 3), daysBetween = 1)
                }), t.prizeScale * 60_000, 20, emptyList())
            pc.promoLeague = upper.id
            pc.realName = true
        }
        val real = REAL_EVENTS[titleId]
        fun name(k: String, generic: String, short: String): Triple<String, String, Boolean> =
            real?.get(k)?.let { Triple("${it.first} $season", it.second, true) } ?: Triple("${t.short} $generic $season", "${t.short} $short", false)
        // LoL, MLBB, HoK, Wild Rift: internationals with formats that evolve at major patches (comp.Formats).
        if (Formats.applies(titleId) && tier1.size >= 2) {
            planEvolving(w, t, season, tier1, splitComps, ::name, ::D)
            nationsCup(w, t, season, ti)
            return
        }
        // The calendar's places, then shared out again on the coefficient (same total; a league may have none at First Stand).
        val pros = Coefficients.field(w, titleId, tier1)
        // Fixed calendars still decide how many invitations and qualifying places exist.
        fun fixedSeats(baseline: IntArray, cap: Int, world: Boolean = false): IntArray {
            if (!Coefficients.hasResults(w, titleId, season)) return baseline.copyOf(pros.size)
            val score = Coefficients.scores(w, titleId, pros, season)
            val s = Coefficients.share(w, pros, score, baseline.sum()) { cap }
            return if (world) Wildcard.seat(s, pros, score, Wildcard.promoted(w, titleId, season - 1)) else s
        }
        fun topOf(split: Int, two: (Int) -> Boolean): List<String> {
            val def = IntArray(tier1.size) { if (two(it)) 2 else 1 }
            val key = if (split == 1) "fs" else "msi"
            val s = fixedSeats(def, if (key == "fs") 2 else 3)
            return pros.mapIndexedNotNull { i, l -> if (s[i] > 0) "top:${splitComps[l.id]!![split - 1].id}:${s[i]}" else null }
        }
        fun count(rules: List<String>) = rules.sumOf { it.split(':')[2].toInt() }
        val lol = titleId == "lol"
        val fsE = (if (lol) topOf(1) { i -> tier1[i].short in setOf("LCK", "LPL") } else topOf(1) { i -> tier1.size <= 3 || i < 2 }).take(8)
        val fsN = name("fs", "First Stand", "FST")
        val fs = mk(w, t, season, fsN.first, fsN.second, CompTier.INTERNATIONAL, null, fsE, international(t, minOf(8, count(fsE)), D(3, 6)), t.prizeScale * 250_000, 60, FS_POINTS, key = "$titleId:fs")
        fs.realName = fsN.third
        Fearless.assign(w, t, fs)
        val msiN = name("msi", "Mid-Season Invitational", "MSI")
        // Counter-Strike Majors: Valve-style regional-standings invitations plus open qualifiers per region.
        val cs = titleId == "cs2"
        val csInvites = mapOf(0 to 6, 1 to 3, 2 to 3)
        // Invitations per region, at most two apart (the strongest regions a little more).
        // Issue earned league invitations first so a broader regional invitation cannot take the same club.
        fun csRules(n: IntArray) = pros.indices.filter { n[it] > 0 }.sortedByDescending { pros[it].tier }
            .map { "invite:cs2:L${pros[it].id}:${n[it]}" }
        fun csEntrants(): List<String> { val total = tier1.indices.sumOf { csInvites[it] ?: 2 }
            val inv = fixedSeats(Formats.fairSplit(total, tier1.size), total)
            return csRules(inv) }
        val msiE = when {
            cs -> csEntrants()
            lol -> topOf(2) { i -> tier1[i].short != "CBLOL" }
            else -> topOf(2) { i -> tier1.size <= 2 || i < 2 || tier1.size <= 4 }
        }
        val n = if (cs) 16 else count(msiE)
        val msiStages = if (n > 8) listOf(stage("Play-In Groups", StageType.GROUPS, D(6, 26), t.formats.first.n, listOf(0, 1, 2, 3, 4, 5, 6), groups = 2, advance = 4), stage("Bracket Stage", StageType.DOUBLE_ELIM, D(6, 26) + 6, t.formats.second.n))
        else listOf(stage("Bracket Stage", StageType.DOUBLE_ELIM, D(6, 26), t.formats.second.n))
        val msi = mk(w, t, season, msiN.first, msiN.second, CompTier.INTERNATIONAL, null, msiE, if (cs) international(t, 16, D(6, 26)) else msiStages, t.prizeScale * 400_000, 70, MSI_POINTS, key = "$titleId:msi")
        msi.realName = msiN.third
        if (cs) openQualifiers(w, t, season, msi, tier1, csInvites)
        // Esports World Cup (after the mid-season event): its top four and the strongest other teams; club championship across all games.
        ewcFor(w, t, season, msi, D(7, 14))
        val target = maxOf(4, minOf(16, tier1.size * 4 / 4 * 4))
        // LoL: two of the 16 places are extra seeds for the regions of the First Stand winner and of the MSI winner.
        val wTotal = if (lol && target >= 8) target - 2 else target
        val slots = Coefficients.seats(w, titleId, "worlds", tier1, season, wTotal, 1) { 4 } ?: allocate(tier1.map { leagueStrength(it) }, wTotal, 4)
        val dota = titleId == "dota2"
        // The world championship's shape (main-event size, play-in / wild card on by default) — reviewed by the organiser, see Formats.simpleWorld.
        val ws = if ((cs || dota) && tier1.isNotEmpty()) Formats.simpleWorld(w, titleId, season, 4, if (cs) 1 else 2) else null
        val worldPi = ws?.playIn == true
        val piAdv = if (worldPi) ws!!.adv else 0
        // CS2: invitations per region for the main event's size, at most two apart; each open qualifier sends one team
        // (the first one two when there is no play-in).
        val csOqMain = if (worldPi) tier1.size else tier1.size + 1
        val csTotal = if (cs) maxOf(tier1.size, ws!!.main - csOqMain - piAdv) else 0
        val csInv = if (cs) fixedSeats(Formats.fairSplit(csTotal, tier1.size), csTotal, world = true) else IntArray(0)
        val dotaInv = if (dota) maxOf(2, ws!!.main - 2 * tier1.size - piAdv) else 0
        val wE = when {
            cs -> csRules(csInv)
            // The International: invitations on results, then two places from each region's qualifier.
            dota -> listOf("invite:dota2:all:$dotaInv")
            // The regions of the First Stand winner and of the MSI winner get an extra place each (nobody qualifies by winning).
            lol && target >= 8 -> tier1.mapIndexed { i, l -> "circuit:${l.id}:${minOf(slots[i], l.teamIds.size)}" } + "winregion:${fs.id}" + "winregion:${msi.id}"
            else -> tier1.mapIndexed { i, l -> "circuit:${l.id}:${minOf(slots[i], l.teamIds.size)}" }
        }
        val wN = name("worlds", "World Championship", "Worlds")
        val worldsN = when { cs -> csInv.sum() + csOqMain + piAdv; dota -> dotaInv + 2 * tier1.size + piAdv; lol && target >= 8 -> target; else -> count(wE) }
        val worlds = mk(w, t, season, wN.first, wN.second, CompTier.WORLDS, null, wE, international(t, worldsN, D(9, 24)), t.prizeScale * 1_000_000, 100, emptyList(), key = "$titleId:worlds")
        worlds.realName = wN.third
        if (cs) {
            openQualifiers(w, t, season, worlds, tier1, csInvites)
            // Play-in: the first open qualifier sends one team straight in instead of two; each open qualifier's next team
            // (the first one's next two) plays the play-in, whose winner takes the last place at the Major.
            if (worldPi) {
                val oqs = worlds.entrants.filter { it.startsWith("qual:") }
                if (oqs.isNotEmpty()) {
                    val first = oqs[0].split(':')
                    worlds.entrants = worlds.entrants.map { if (it == oqs[0]) "qual:${first[1]}:1" else it }
                    val per = spreadOver(ws!!.teams, oqs.size)
                    val rules = oqs.mapIndexedNotNull { i, r -> if (per[i] <= 0) null else "top:${r.split(':')[1]}:${per[i]}:1" }
                    worldPlayIn(w, t, season, worlds, rules, per.sum(), ws.adv)
                }
            }
        }
        if (dota) {
            val direct = fixedSeats(IntArray(tier1.size) { 2 }, 3, world = true)
            val rqs = pros.filterIndexed { i, _ -> i < tier1.size || direct[i] > 0 }
                .map { regionalQualifier(w, t, season, worlds, it) }
            val awarded = direct.filterIndexed { i, n -> i < tier1.size || n > 0 }
            worlds.entrants = worlds.entrants + rqs.mapIndexedNotNull { i, q -> if (awarded[i] > 0) "qual:${q.id}:${awarded[i]}" else null }
            // Wild card: every regional qualifier's next team after its direct places (and the strongest region's
            // next one too until there are enough teams); the direct places go straight to TI.
            if (worldPi) {
                val per = spreadOver(ws!!.teams, rqs.size)
                worldPlayIn(w, t, season, worlds, rqs.mapIndexedNotNull { i, q -> if (per[i] <= 0) null else "top:${q.id}:${per[i]}:${awarded[i]}" }, per.sum(), ws.adv)
            }
        }
        wildcard(w, t, season, tier1, D(10, 1))
        rivalryCup(w, t, season, tier1, ::D)
        allStarEvent(w, t, season, tier1, ::D)
        nationsCup(w, t, season, ti)
    }

    /**
     * Rivalry Cup: the serious all-star contest. The two best-ranked top leagues each send their Rivalry Cup squad
     * (the best player at each position and a substitute, see AllStars.rivalLeague) to one best-of-five; a game with
     * fewer than two top leagues sends its two strongest continents instead (leagues first, continents only then).
     * Played on the full match engines (Advance.important), with the coaches' usual substitutions — unlike the
     * all-star event, an exhibition. 14 November, after the Nations Cup and before the all-star event.
     */
    private fun rivalryCup(w: World, t: TitleDef, season: Int, order: List<League>, D: (Int, Int) -> Int) {
        val (entrants, label) = if (order.size >= 2) listOf("rivalstar:${order[0].id}", "rivalstar:${order[1].id}") to "${order[0].short}–${order[1].short}"
            else AllStars.topContinents(w, t.id).takeIf { it.size == 2 }?.let { m -> m.map { "rivalcont:$it" } to m.joinToString("–") { dev.uem.em.data.GameData.macroName(it) } } ?: return
        val c = mk(w, t, season, "$label Rivalry Cup $season", "${t.short} Rivalry", CompTier.CHALLENGER, null, entrants,
            listOf(stage("Rivalry Final", StageType.SINGLE_ELIM, D(11, 14), 5, listOf(0, 1, 2, 3, 4, 5, 6), daysBetween = 1)), t.prizeScale * 150_000, 55, emptyList(), key = "${t.id}:rivalry")
        c.finalBo = 5
        c.realName = true
    }

    /**
     * All-star event: every top league's all-stars (two per position, see AllStars), seeded by league rank, single
     * elimination with every series best of seven (byes when the leagues are not a power of two). Squads rotate
     * between games so every all-star plays (AllStars.rotation). From 17 November, after the rivalry cups, before
     * the season ends. A game with fewer than two top leagues has none.
     */
    private fun allStarEvent(w: World, t: TitleDef, season: Int, order: List<League>, D: (Int, Int) -> Int) {
        if (order.size < 2) return
        val two = order.size == 2
        val sh = mk(w, t, season, if (two) "${order[0].short} vs ${order[1].short} All-Star Showdown $season" else "${t.short} All-Star Invitational $season",
            if (two) "${order[0].short}★${order[1].short}" else "${t.short} All-Stars", CompTier.CHALLENGER, null, order.map { "allstar:${it.id}" },
            listOf(stage(if (two) "Showdown" else "All-Star Bracket", StageType.SINGLE_ELIM, D(11, 17), 7, listOf(0, 1, 2, 3, 4, 5, 6), daysBetween = 1)),
            t.prizeScale * 30_000 * maxOf(1.0, order.size / 2.0), 30, emptyList(), key = "${t.id}:allstar")
        sh.finalBo = 7
        sh.realName = true
    }

    /**
     * First Stand, MSI, the Esports World Cup, Worlds with its regional finals, and the best-of-the-rest
     * invitational, each with the game's current format (seeds per league, play-in, stages, best-of).
     * With the formats never changed this is the 2026 calendar exactly.
     */
    private fun planEvolving(w: World, t: TitleDef, season: Int, tier1: List<League>, splitComps: Map<Int, List<Competition>>,
                             name: (String, String, String) -> Triple<String, String, Boolean>, D: (Int, Int) -> Int) {
        val tf = Formats.of(w, t.id)
        val rank = Formats.rankIdx(w, t.id, tier1)
        val field = Coefficients.field(w, t.id, tier1)
        val scores = Coefficients.scores(w, t.id, field, season)
        val order = if (Coefficients.hasResults(w, t.id, season)) field.indices.sortedByDescending { scores[it] }
            else rank + (tier1.size until field.size)
        fun allocated(key: String) = Coefficients.actual(w, t.id, key, field, season)
        fun split(l: League, n: Int) = splitComps[l.id]!![n - 1]
        fun topRule(n: Int) = { l: League, _: Int, from: Int, count: Int -> "top:${split(l, n).id}:$count" + if (from > 0) ":$from" else "" }
        fun topPi(n: Int) = { _: Int, l: League, from: Int, s: Int -> "top:${split(l, n).id}:${s - from}:$from" }
        val fs = planEvent(w, t, season, "fs", name("fs", "First Stand", "FST"), CompTier.INTERNATIONAL, D(3, 6), field, order, allocated("fs"), tf.events["fs"],
            emptyList(), null, topRule(1), topPi(1), { n, st -> international(t, minOf(8, n), st) }, t.prizeScale * 250_000, 60, FS_POINTS)
        Fearless.assign(w, t, fs)
        val msi = planEvent(w, t, season, "msi", name("msi", "Mid-Season Invitational", "MSI"), CompTier.INTERNATIONAL, D(6, 26), field, order, allocated("msi"), tf.events["msi"],
            emptyList(), null, topRule(2), topPi(2), { n, st ->
                if (n > 8) listOf(stage("Play-In Groups", StageType.GROUPS, st, t.formats.first.n, listOf(0, 1, 2, 3, 4, 5, 6), groups = 2, advance = 4), stage("Bracket Stage", StageType.DOUBLE_ELIM, st + 6, t.formats.second.n))
                else listOf(stage("Bracket Stage", StageType.DOUBLE_ELIM, st, t.formats.second.n)) }, t.prizeScale * 400_000, 70, MSI_POINTS)
        ewcFor(w, t, season, msi, D(7, 14))
        val wef = tf.events["worlds"]
        val mode = when (wef?.qual) { "points" -> "points"; "season" -> "season"; else -> "placings" }
        val wSeeds = allocated("worlds")
        val circuitRule = { l: League, s: Int, from: Int, count: Int -> if (from == 0 && count == s && mode == "placings") "circuit:${l.id}:$s" else "circuit:${l.id}:$s:$from:$count:$mode" }
        val worlds = planEvent(w, t, season, "worlds", name("worlds", "World Championship", "Worlds"), CompTier.WORLDS, D(9, 24), field, order, wSeeds, wef,
            // Extra places for the regions of the winners of the year's internationals: MSI's winner's region (the
            // "winner" place) and First Stand's winner's region (the "runner" place), each filled from that region's own
            // standings; a region that wins both gets both.
            emptyList(), listOfNotNull(if (Formats.runnerSeed(t.id, wef)) "winregion:${fs.id}" else null, if (Formats.winnerSpot(t.id, wef)) "winregion:${msi.id}" else null).takeIf { it.isNotEmpty() }?.joinToString("|"),
            circuitRule, { mainId, l, from, s -> "pseed:$mainId:${l.id}:$from:$s:$mode" }, { n, st -> international(t, n, st) }, t.prizeScale * 1_000_000, 100, emptyList())
        // Regional finals (LPL-style last chance) for the places the placings do not decide.
        if (tf.lastChance) field.forEachIndexed { i, l -> regionalFinals(w, t, season, worlds, l, wSeeds[i], wSeeds[i], mode) }
        if (tf.invitational) invitational(w, t, season, worlds, tier1, rank)
        wildcard(w, t, season, tier1, D(10, 1))
        if (tf.academyCup) academyCup(w, t, season, splitComps, D)
        rivalryCup(w, t, season, rank.map { tier1[it] }, D)
        if (tf.allStar) allStarEvent(w, t, season, rank.map { tier1[it] }, D)
    }

    /**
     * Continental Academy Champions League: the champion and runner-up of each academy league's last split, after
     * the senior season (late October): groups of four (two groups up to 8 teams, four groups beyond), the top
     * two of each group to a knockout. Academy teams only; none of it counts for senior seeds or circuit points.
     */
    private fun academyCup(w: World, t: TitleDef, season: Int, splitComps: Map<Int, List<Competition>>, D: (Int, Int) -> Int) {
        val als = w.leagues.filter { it.titleId == t.id && it.academy && splitComps[it.id] != null && it.teamIds.size >= 4 }.sortedByDescending { leagueStrength(it) }.take(8)
        if (als.size < 2) return
        val n = als.size * 2
        val groups = if (n <= 8) 2 else 4
        val start = D(10, 20)
        val all = listOf(0, 1, 2, 3, 4, 5, 6)
        val stages = listOf(stage("Group Stage", StageType.GROUPS, start, t.formats.first.n, all, groups = groups, advance = 2, daysBetween = 1),
            stage("Knockout Stage", StageType.SINGLE_ELIM, start + ceil(n.toDouble() / groups).toInt() + 2, t.formats.second.n, all, daysBetween = 1))
        val c = mk(w, t, season, "${t.short} Continental Academy Champions League $season", "${t.short} CACL", CompTier.CHALLENGER, null,
            als.map { "top:${splitComps[it.id]!!.last().id}:2" }, stages, t.prizeScale * 40_000, 28, emptyList(), key = "${t.id}:cacl")
        c.realName = true
    }

    /**
     * An international under its format. Without a play-in every seed goes straight in. With one, the main
     * event keeps [EventFormat.size] places: the best-ranked leagues' top seeds go straight in (every league's
     * first seed, then second seeds...), the rest play the play-in (its own competition, before the main
     * event), whose top [EventFormat.playInAdvance] join the main event.
     */
    private fun planEvent(w: World, t: TitleDef, season: Int, key: String, nm: Triple<String, String, Boolean>, tier: CompTier, start: Int, tier1: List<League>, rank: List<Int>,
                          seeds: IntArray, ef: dev.uem.em.model.EventFormat?, before: List<String>, runner: String?,
                          rule: (League, Int, Int, Int) -> String, piRule: (Int, League, Int, Int) -> String, default: (Int, Int) -> List<Stage>,
                          prize: Double, prestige: Int, points: List<Int>): Competition {
        val runners = runner?.split('|').orEmpty()
        val extra = runners.size
        val adv = ef?.playInAdvance ?: 0
        val size = ef?.size ?: 0
        val direct = (size - adv - before.size).coerceIn(0, seeds.sum())
        val mainS = Formats.mainSeeds(seeds, rank, direct)
        val piN = seeds.sum() - mainS.sum() + extra
        val withPi = ef != null && ef.playIn.isNotEmpty() && adv > 0 && size > 0 && piN >= 2 && adv < piN
        if (!withPi) {
            val n = before.size + seeds.sum() + extra
            val rules = before + tier1.indices.filter { seeds[it] > 0 }.map { rule(tier1[it], seeds[it], 0, seeds[it]) } + runners
            val c = mk(w, t, season, nm.first, nm.second, tier, null, rules, Formats.mainStages(t, key, ef, n, start, default(n, start)), prize, prestige, points, key = "${t.id}:$key")
            c.realName = nm.third
            c.plannedTeams = n
            return c
        }
        val mainStart = start + Formats.playInDays(ef!!.playIn, piN)
        val mainN = before.size + mainS.sum() + adv
        // With extra seeds (the regions that did best at MSI) a league's direct rule names its count: the extra team goes to the play-in.
        fun counted(r: String, n: Int) = if (extra > 0 && r.startsWith("circuit:") && r.split(':').size == 3) "$r:0:$n:placings" else r
        val rules = before + tier1.indices.filter { mainS[it] > 0 }.map { counted(rule(tier1[it], seeds[it], 0, mainS[it]), mainS[it]) } + runners
        val main = mk(w, t, season, nm.first, nm.second, tier, null, rules, Formats.mainStages(t, key, ef, mainN, mainStart, default(mainN, mainStart)), prize, prestige, points, key = "${t.id}:$key")
        main.realName = nm.third
        main.plannedTeams = mainN
        // Only leagues with a seed or a chance of winning a bonus need a play-in route.
        val contenders = if (runner == null) emptySet() else tier1.filter { l -> l.tier == 1 || listOf("fs", "msi").any { k ->
            (Coefficients.seatsOf(w, t.id, k, l.id, season) ?: 0) > 0
        } }.mapTo(HashSet()) { it.id }
        val piRules = tier1.indices.filter { seeds[it] > mainS[it] || tier1[it].id in contenders }.map { piRule(main.id, tier1[it], mainS[it], seeds[it]) }
        val label = Formats.playInLabel(t.id)
        val pi = mk(w, t, season, "${nm.first} $label", "${nm.second} ${if (label == "Play-In") "PI" else "WC"}", CompTier.INTERNATIONAL, null, piRules, Formats.playInStages(t, ef.playIn, piN, adv, start),
            prize * 0.08, maxOf(30, prestige - 25), if (points.isEmpty()) emptyList() else List(piN) { if (it < adv) 0 else 10 }, key = "${t.id}:$key:playin")
        pi.realName = nm.third
        pi.plannedTeams = piN
        pi.finalBo = if (ef.playIn == "decider") 5 else t.formats.second.n
        main.entrants = main.entrants + "qual:${pi.id}:$adv"
        return main
    }

    /**
     * Regional finals for every league with three or more Worlds places: its playoffs decide all but one (see
     * [Formats.direct]) and the teams not yet qualified with the most circuit points (six by default; the size,
     * who plays and the format change by rules) play for the last one. After MSI an extra seed can add one (see [afterFinish]).
     */
    internal fun regionalFinals(w: World, t: TitleDef, season: Int, worlds: Competition, l: League, places: Int, base: Int, mode: String): Competition? {
        if (w.comps.any { it.season == season && it.defKey == "${t.id}:rf:L${l.id}" }) return null
        if (places - Formats.direct(places) <= 0) return null
        val tf = w.formats[t.id]
        // Size and who plays (Formats reviews): six by default; "all": every team of the league not qualified directly.
        val left = l.teamIds.count { w.teams[it].active } - Formats.direct(places)
        val n = if (tf?.rfPick == "all") minOf(10, left) else minOf(tf?.rfTeams?.takeIf { it > 0 } ?: 6, left)
        if (n < 3) return null
        val first = w.comps.filter { it.season == season && (it.id == worlds.id || it.defKey == worlds.defKey + ":playin") }.minOf { it.startDay }
        val start = first - 12 - RegionalCalendar.offset(t.id,l.region)
        val all = listOf(0, 1, 2, 3, 4, 5, 6)
        val fmt = tf?.rfFormat.orEmpty()
        val stages = if (fmt == "single" || fmt == "gauntlet") listOf(stage(if (fmt == "gauntlet") "Gauntlet" else "Knockout Stage", StageType.SINGLE_ELIM, start, t.formats.second.n, all, daysBetween = 1).also { it.variant = if (fmt == "gauntlet") "gauntlet" else "" })
            else if (fmt == "double") listOf(stage("Bracket Stage", StageType.DOUBLE_ELIM, start, t.formats.second.n, all, daysBetween = 1))
            else if (n >= 6) listOf(stage("Group Stage", StageType.GROUPS, start, t.formats.second.n, all, groups = 2, advance = 2, daysBetween = 1), stage("Knockout Stage", StageType.SINGLE_ELIM, start + 4, t.formats.second.n, all, daysBetween = 1))
            else listOf(stage("Knockout Stage", StageType.SINGLE_ELIM, start, t.formats.second.n, all, daysBetween = 1))
        val c = mk(w, t, season, "${l.name} Regional Finals $season", "${l.short} RF", CompTier.CHALLENGER, null, listOf("lcq:${worlds.id}:${l.id}:$n:$base:$mode:${tf?.rfPick.orEmpty()}"), stages,
            t.prizeScale * 50_000, 35, emptyList(), key = "${t.id}:rf:L${l.id}")
        c.realName = true
        return c
    }

    /**
     * The best of the rest (like LoL's Demacia Cup Global Invitational): during Worlds, two to four teams per
     * league that missed it (the best-ranked leagues send four), chosen on circuit points within their league.
     */
    private fun invitational(w: World, t: TitleDef, season: Int, worlds: Competition, tier1: List<League>, rank: List<Int>) {
        // (A top league without a place of its own at the world championship sends its clubs to the Wildcard Championship instead, see [wildcard].)
        val there = Wildcard.direct(w, worlds)
        val per = IntArray(tier1.size)
        rank.filter { tier1[it].id in there }.forEachIndexed { r, i -> per[i] = when { r < (tier1.size + 2) / 3 -> 4; r < (2 * tier1.size + 2) / 3 -> 3; else -> 2 } }
        val n = per.sum()
        val start = worlds.startDay + 2
        val all = listOf(0, 1, 2, 3, 4, 5, 6)
        val stages = when {
            n >= 16 && n % 2 == 0 -> listOf(Stage("Swiss Stage", StageType.SWISS, start, t.formats.first.n, all, advance = 8, daysBetween = 1), stage("Knockout Stage", StageType.SINGLE_ELIM, start + 7, t.formats.second.n, all, daysBetween = 1))
            n >= 8 -> listOf(stage("Group Stage", StageType.GROUPS, start, t.formats.first.n, all, groups = if (n >= 12) 4 else 2, advance = 2, daysBetween = 1), stage("Knockout Stage", StageType.SINGLE_ELIM, start + 6, t.formats.second.n, all, daysBetween = 1))
            else -> listOf(stage("Knockout Stage", StageType.SINGLE_ELIM, start, t.formats.second.n, all, daysBetween = 1))
        }
        val (nm, short) = if (t.id == "lol") "Demacia Cup Global Invitational $season" to "DCGI" else "${t.short} Global Invitational $season" to "${t.short} GI"
        val c = mk(w, t, season, nm, short, CompTier.INTERNATIONAL, null, tier1.indices.filter { per[it] > 0 }.map { "rest:${worlds.id}:${tier1[it].id}:${per[it]}" }, stages,
            t.prizeScale * 200_000, 45, emptyList(), key = "${t.id}:dcgi")
        c.realName = t.id == "lol"
    }

    /**
     * The International Wildcard Championship for the leagues without a place at the world championship (see [Wildcard]): in the first half of October,
     * beside the world championship and before the promotions and the regional masters. Each league's clubs in the order of its last split, as for the
     * world championship; the clubs are drawn into groups, or into a Swiss stage from 17 clubs on, and the best eight (four of a small event) play the knockout.
     */
    private fun wildcard(w: World, t: TitleDef, season: Int, tier1: List<League>, from: Int) {
        val worlds = w.comps.lastOrNull { it.season == season && it.defKey == "${t.id}:worlds" } ?: return
        // (Its field waits for the world championship's: after a play-in that one is drawn a week later.)
        val start = maxOf(from, worlds.startDay + 2)
        val field = Coefficients.field(w, t.id, tier1)
        val score = Coefficients.scores(w, t.id, field, season)
        val clubs = Wildcard.places(w, field, score, Wildcard.direct(w, worlds))
        val n = clubs.sum()
        if (n < 4) return
        val all = listOf(0, 1, 2, 3, 4, 5, 6)
        val stages = when {
            n > 16 && n % 2 == 0 -> listOf(Stage("Swiss Stage", StageType.SWISS, start, t.formats.first.n, all, advance = 8, daysBetween = 1), stage("Knockout Stage", StageType.SINGLE_ELIM, start + 7, t.formats.second.n, all, daysBetween = 1))
            else -> listOf(stage("Group Stage", StageType.GROUPS, start, t.formats.first.n, all, groups = if (n > 16) 8 else if (n >= 12) 4 else 2, advance = 2, daysBetween = 1), stage("Knockout Stage", StageType.SINGLE_ELIM, start + 6, t.formats.second.n, all, daysBetween = 1))
        }
        val (name, short) = Wildcard.names(t, season)
        val order = field.indices.filter { clubs[it] > 0 }.sortedByDescending { score[it] }
        val c = mk(w, t, season, name, short, CompTier.INTERNATIONAL, null, order.map { "circuit:${field[it].id}:${clubs[it]}" }, stages, t.prizeScale * 120_000, 40, emptyList(), key = "${t.id}:${Wildcard.KEY}")
        c.plannedTeams = n
        val seats = Formats.of(w, t.id).seats
        for (i in field.indices) if (clubs[i] > 0) seats["$season:${Wildcard.KEY}:${field[i].id}"] = clubs[i]
    }

    /**
     * After MSI: its runner-up's region has an extra Worlds seed, which can call for regional finals (two
     * places become three: the finalists, then the regional finals), the playoffs decide one more place (the third-place match).
     */
    /**
     * The top leagues ranked by how their teams did at a mid-season event: the best finish of each region's teams
     * first, then its second-best and so on (a region with two semi-finalists is ahead of one with a semi-finalist and
     * a quarter-finalist).
     */
    fun msiRegions(w: World, msi: Competition): List<Int> {
        val byLeague = msi.placements.withIndex().groupBy({ w.teams[it.value].leagueId }, { it.index }).filterKeys { id -> w.leagues.getOrNull(id)?.tier == 1 }
        return byLeague.entries.sortedWith { a, b ->
            val x = a.value.sorted(); val y = b.value.sorted()
            (0 until maxOf(x.size, y.size)).map { i -> (x.getOrNull(i) ?: 999).compareTo(y.getOrNull(i) ?: 999) }.firstOrNull { it != 0 } ?: a.key.compareTo(b.key)
        }.map { it.key }
    }

    /**
     * The leagues a world championship's extra places went to: the regions of the First Stand and MSI winners (older
     * saves: MSI's best regions, or its runner-up's region), once those events are over; [from]: only one event's.
     */
    fun bonusLeagues(w: World, main: Competition, from: Int = -1): List<Int> {
        val out = ArrayList<Int>()
        for (r in main.entrants) {
            val p = r.split(':')
            if (p[0] != "winregion" && p[0] != "msiregion" && p[0] != "msiseed") continue
            val src = w.comps.getOrNull(p.getOrNull(1)?.toIntOrNull() ?: -1)?.takeIf { it.done } ?: continue
            if (from >= 0 && src.id != from) continue
            when (p[0]) {
                "winregion" -> winnerLeague(w, src)?.let { out.add(it) }
                "msiregion" -> msiRegions(w, src).getOrNull(p[2].toInt())?.let { out.add(it) }
                "msiseed" -> src.placements.getOrNull(1)?.let { out.add(w.teams[it].leagueId) }
            }
        }
        return out
    }

    /** Preserve the winning league even if a club later moves between divisions. */
    fun winnerLeague(w: World, src: Competition): Int? =
        src.placements.firstOrNull()?.let { Coefficients.origin(w, src, it) }?.takeIf { it >= 0 }

    internal fun afterFinish(w: World, c: Competition) {
        if (Wildcard.isIt(c)) Wildcard.finished(w, c)
        if (!Formats.applies(c.titleId) || (c.defKey != "${c.titleId}:msi" && c.defKey != "${c.titleId}:fs")) return
        val worlds = w.comps.firstOrNull { it.season == c.season && it.defKey == "${c.titleId}:worlds" && it.status == 0 &&
            it.entrants.any { r -> r == "msiseed:${c.id}" || r.startsWith("msiregion:${c.id}:") || r == "winregion:${c.id}" } } ?: return
        // Only the places this event gives (First Stand's, then MSI's): a region's count includes both when it won both.
        for (lid in bonusLeagues(w, worlds, c.id).distinct()) extraSeed(w, c, worlds, lid)
    }

    /** One more Worlds place for a league after the mid-season event: regional finals added or made unnecessary. */
    private fun extraSeed(w: World, c: Competition, worlds: Competition, leagueId: Int) {
        val league = w.leagues.getOrNull(leagueId)?.takeUnless { it.academy } ?: return
        val extraN = bonusLeagues(w, worlds).count { it == leagueId }
        val pi = w.comps.firstOrNull { it.season == c.season && it.defKey == worlds.defKey + ":playin" }
        val rule = worlds.entrants.firstOrNull { it.startsWith("circuit:${league.id}:") }?.split(':')
        val pr = pi?.entrants?.firstOrNull { it.startsWith("pseed:${worlds.id}:${league.id}:") }?.split(':')
        val base = rule?.getOrNull(2)?.toIntOrNull() ?: pr?.getOrNull(4)?.toIntOrNull() ?: return
        val mode = rule?.getOrNull(5) ?: pr?.getOrNull(5) ?: "placings"
        val places = base + extraN
        val rf = w.comps.firstOrNull { it.season == c.season && it.defKey == "${c.titleId}:rf:L${league.id}" }
        if (rf != null && rf.status == 0 && places - Formats.direct(places) <= 0) {
            rf.status = 2
            rf.name = "${rf.name} (cancelled)"
            w.news.add(dev.uem.em.model.News(w.day, "${rf.short} cancelled", "${league.short} gets an extra Worlds seed ${seedWhy(w, c)}: its $places places go to ${Formats.directText(places)}, so the regional finals are not needed."))
            return
        }
        if (rf != null && rf.status == 0 && !rf.name.endsWith("(cancelled)")) {
            val r = rf.entrants.firstOrNull()?.split(':')
            val left = league.teamIds.count { w.teams[it].active } - Formats.direct(places)
            if (r != null && r[0] == "lcq" && left in 1 until (r.getOrNull(3)?.toIntOrNull() ?: 0))
                rf.entrants = listOf(r.toMutableList().also { it[3] = "$left" }.joinToString(":")) + rf.entrants.drop(1)
            return
        }
        if (rf == null && w.formats[c.titleId]?.lastChance != false) regionalFinals(w, Catalogue.get(c.titleId), c.season, worlds, league, places, base, mode)?.let {
            w.news.add(dev.uem.em.model.News(w.day, "${it.short} added", "${league.short} gets an extra Worlds seed ${seedWhy(w, c)}: ${Formats.directText(Formats.direct(places))} go, and the next teams on circuit points play ${it.name} for the last place."))
        }
    }

    /** Why a region has an extra Worlds seed after an event: its team won it (older saves: its results there). */
    private fun seedWhy(w: World, c: Competition) = c.placements.firstOrNull()?.let { "as ${w.teams[it].name} won ${c.short}" } ?: "for its results at ${c.short}"

    /** Esports World Cup (after the mid-season event): its top four and the strongest other teams; club championship across all games. */
    private fun ewcFor(w: World, t: TitleDef, season: Int, src: Competition, start: Int) {
        val ewc = mk(w, t, season, "$EWC $season — ${t.name}", "EWC ${t.short}", CompTier.INTERNATIONAL, null, listOf("top:${src.id}:4", "elo:${t.id}:4"),
            listOf(stage("Group Stage", StageType.GROUPS, start, t.formats.first.n, listOf(0, 1, 2, 3, 4, 5, 6), groups = 2, advance = 2, daysBetween = 1),
                stage("Playoffs", StageType.SINGLE_ELIM, start + 4, t.formats.second.n, listOf(0, 1, 2, 3, 4, 5, 6), daysBetween = 1)),
            t.prizeScale * 700_000, 80, emptyList(), key = "${t.id}:ewc")
        ewc.realName = true
    }

    /**
     * Esports Nations Cup: continental qualifiers after First Stand (every nation of the continent;
     * midweek so they never clash with league days), then the two finalists of each continent at the
     * Nations Cup after the World Championship.
     */
    private fun nationsCup(w: World, t: TitleDef, season: Int, ti: Int) {
        val quals = GameData.CONTINENTS.mapIndexed { ci, continent -> encQualifier(w, t, season, continent, ti, ci) }
        val encStart = Dates.day(season, 11, 2) + ti % 3
        mk(w, t, season, "$ENC $season — ${t.name}", "ENC ${t.short}", CompTier.INTERNATIONAL, null, quals.map { "qual:${it.id}:2" } + "fill:${t.id}:12",
            listOf(stage("Group Stage", StageType.GROUPS, encStart, t.formats.first.n, listOf(0, 1, 2, 3, 4, 5, 6), groups = 2, advance = 4, daysBetween = 1),
                stage("Playoffs", StageType.SINGLE_ELIM, encStart + 6, t.formats.second.n, listOf(0, 1, 2, 3, 4, 5, 6), daysBetween = 1)),
            t.prizeScale * 300_000, 75, emptyList(), key = "${t.id}:enc").realName = true
    }

    /** A region's open qualifier for an invitation event (CS2 Majors): every team of the region not invited, single elimination. */
    private fun openQualifiers(w: World, t: TitleDef, season: Int, main: Competition, tier1: List<League>, invites: Map<Int, Int>) {
        val add = ArrayList<String>()
        tier1.forEachIndexed { i, l ->
            val q = mk(w, t, season, "${main.name} — ${l.short} Open Qualifier", "${main.short} ${l.short} OQ", CompTier.CHALLENGER, null,
                listOf("open:${t.id}:L${l.id}:16:${main.id}:all"), listOf(stage("Open Qualifier", StageType.SINGLE_ELIM, main.startDay - 16 - RegionalCalendar.offset(t.id,l.region), t.formats.second.n, listOf(0, 1, 2, 3, 4, 5, 6), daysBetween = 1)),
                t.prizeScale * 30_000, 18, emptyList(), key = "${t.id}:${main.defKey.substringAfter(':')}:oq:L${l.id}")
            q.realName = true
            add.add("qual:${q.id}:${if (i == 0) 2 else 1}")
        }
        main.entrants = main.entrants + add
    }

    /**
     * A play-in (wild card) before a world championship planned outside the evolving formats: [n] teams from [rules],
     * the top [adv] join [main]. Played in the days just before the main event.
     */
    private fun worldPlayIn(w: World, t: TitleDef, season: Int, main: Competition, rules: List<String>, n: Int, adv: Int) {
        if (adv <= 0 || n <= adv) return
        val kind = if (n <= 6) "group4" else "knockout"
        val start = main.startDay - Formats.playInDays(kind, n) - 1
        val label = Formats.playInLabel(t.id)
        val pi = mk(w, t, season, "${main.name} $label", "${main.short} ${if (label == "Play-In") "PI" else "WC"}", CompTier.INTERNATIONAL, null, rules,
            Formats.playInStages(t, kind, n, adv, start), t.prizeScale * 80_000, maxOf(30, main.prestige - 25), emptyList(), key = main.defKey + ":playin")
        pi.realName = main.realName
        pi.plannedTeams = n
        pi.finalBo = t.formats.second.n
        main.entrants = main.entrants + "qual:${pi.id}:$adv"
    }

    /** [n] play-in teams over [k] sources (qualifiers, territories): one each first, then more from the first ones. */
    private fun spreadOver(n: Int, k: Int): IntArray = IntArray(k) { i -> if (n <= k) (if (i < n) 1 else 0) else 1 + (n - k) / k + (if (i < (n - k) % k) 1 else 0) }

    /** A region's closed qualifier for The International: the region's teams that were not invited. */
    private fun regionalQualifier(w: World, t: TitleDef, season: Int, main: Competition, l: League): Competition {
        val q = mk(w, t, season, "${main.name} — ${l.short} Regional Qualifier", "${main.short} ${l.short} RQ", CompTier.CHALLENGER, null,
            listOf("open:${t.id}:L${l.id}:12:${main.id}:all"), listOf(stage("Regional Qualifier", StageType.SINGLE_ELIM, main.startDay - 16 - RegionalCalendar.offset(t.id,l.region), t.formats.second.n, listOf(0, 1, 2, 3, 4, 5, 6), daysBetween = 1)),
            t.prizeScale * 40_000, 25, emptyList(), key = "${t.id}:worlds:rq:L${l.id}")
        q.realName = true
        return q
    }

    /**
     * VALORANT from 2027 (official announcement, 8 Apr 2026): one tier. Each of three stages has an open
     * qualifier per territory (any team without a partner place), a territory event (Kickoff, Cup 1, Cup 2:
     * partner teams seeded in, two qualifiers join) and a global event: Masters Seoul and Masters Valencia
     * take the top three of each territory event; Champions takes Cup 2's top two per territory and the
     * two best on championship points. Partners have no automatic international place.
     */
    private fun planVctOpen(w: World, t: TitleDef, season: Int, territories: List<League>, D: (Int, Int) -> Int) {
        val named = season == 2027
        // (The first qualifier is a week into the year: clubs build their rosters from 1 January on.)
        val stagesDef = listOf(Triple("Kickoff", D(1, 8), D(1, 16)), Triple("Cup 1", D(3, 22), D(4, 5)), Triple("Cup 2", D(7, 27), D(8, 6)))
        val events = HashMap<Int, MutableList<Competition>>()
        for ((si, def) in stagesDef.withIndex()) {
            val (label, oqDay, evDay) = def
            for (l in territories) {
                val base = l.short.removePrefix("VCT ").trim()
                val oq = mk(w, t, season, "VCT $base $label Open Qualifier $season", "$base $label OQ", CompTier.CHALLENGER, null,
                    listOf("open:${t.id}:L${l.id}:16"), listOf(stage("Open Qualifier", StageType.SINGLE_ELIM, oqDay, t.formats.second.n, listOf(0, 1, 2, 3, 4, 5, 6), daysBetween = 1)),
                    t.prizeScale * 25_000, 15, emptyList(), key = "${t.id}:L${l.id}:${label.lowercase().replace(" ", "")}:oq")
                oq.realName = true
                val n = l.teamIds.size + 2
                val ev = mk(w, t, season, "VCT $base $label $season", "$base $label", CompTier.LEAGUE, l,
                    listOf("league:${l.id}", "top:${oq.id}:2"), international(t, n, evDay), t.prizeScale * 1_000_000 * 0.08 * (0.4 + leagueStrength(l) / 100),
                    (25 + leagueStrength(l) * 0.3).toInt(), SPLIT_POINTS, si + 1)
                ev.realName = true
                events.getOrPut(l.id) { ArrayList() }.add(ev)
            }
        }
        fun global(si: Int, name: String, short: String, start: Int, prize: Double, prestige: Int, points: List<Int>, entr: List<String>, n: Int, key: String, tier: CompTier = CompTier.INTERNATIONAL): Competition {
            val c = mk(w, t, season, "$name $season", short, tier, null, entr, international(t, n, start), t.prizeScale * prize, prestige, points, key = key)
            c.realName = true
            return c
        }
        // The top two from each open territory event qualify as before. The remaining Masters
        // and Champions places are contestable by any senior league, including Challengers.
        val pros = Coefficients.field(w, t.id, territories)
        fun contested(n: Int, cap: Int, initial: IntArray, world: Boolean = false): IntArray {
            if (!Coefficients.hasResults(w, t.id, season)) return initial.copyOf(pros.size)
            val score = Coefficients.scores(w, t.id, pros, season)
            val s = Coefficients.share(w, pros, score, n) { cap }
            return if (world) Wildcard.seat(s, pros, score, Wildcard.promoted(w, t.id, season - 1)) else s
        }
        val extra = contested(territories.size, 2, IntArray(territories.size) { 1 })
        fun masters(stage: Int) = territories.mapIndexed { i, l -> "top:${events[l.id]!![stage].id}:${2 + extra[i]}" } +
            pros.indices.filter { it >= territories.size && extra[it] > 0 }.map { "points:L${pros[it].id}:${extra[it]}" }
        val m1 = global(0, if (named) "VALORANT Masters Seoul" else "VALORANT Masters (spring)", "Masters I", D(3, 1), 250_000.0, 60, FS_POINTS,
            masters(0), 2 * territories.size + extra.sum(), "${t.id}:fs")
        val m2 = global(1, if (named) "VALORANT Masters Valencia" else "VALORANT Masters (summer)", "Masters II", D(6, 7), 400_000.0, 70, MSI_POINTS,
            masters(1), 2 * territories.size + extra.sum(), "${t.id}:msi")
        ewcFor(w, t, season, m2, D(7, 14))
        // Champions' play-in (on by default): every territory's Cup 2 third (and the strongest's fourth and fifth until there are
        // four teams) for two places, taken from the two weakest territories' points places.
        // Champions' shape (reviewed by the organiser, see Formats.simpleWorld): each territory's Cup 2 top two, then places on
        // championship points (at most two apart between territories) for the main event's size, and the play-in.
        val ws = if (territories.size >= 2) Formats.simpleWorld(w, t.id, season, 4, 2) else null
        val pi = ws?.playIn == true
        val T = territories.size
        val ptsTotal = if (ws != null) maxOf(0, ws.main - 2 * T - (if (pi) ws.adv else 0)) else 2 * T
        // Points places per territory from the league coefficient (none to three each; the calendar's even split before results).
        val pts = contested(ptsTotal, 3, Formats.fairSplit(ptsTotal, T), world = true)
        val champ = global(2, if (named) "VALORANT Champions Austin" else "VALORANT Champions", "Champions", D(9, 24), 1_000_000.0, 100, emptyList(),
            territories.map { "top:${events[it.id]!![2].id}:2" } + pros.mapIndexedNotNull { i, l -> if (pts[i] > 0) "points:L${l.id}:${pts[i]}" else null },
            2 * T + pts.sum() + (if (pi) ws!!.adv else 0), "${t.id}:worlds", CompTier.WORLDS)
        if (pi) {
            val per = spreadOver(ws!!.teams, T)
            worldPlayIn(w, t, season, champ, territories.mapIndexedNotNull { i, l -> if (per[i] <= 0) null else "top:${events[l.id]!![2].id}:${per[i]}:2" }, per.sum(), ws.adv)
        }
        @Suppress("UNUSED_VARIABLE") val unused = m1
    }
}

/** Stage scheduling, brackets and progression. */
object Stages {
    internal fun addFixture(w: World, c: Competition, stageIdx: Int, day: Int, a: Int, b: Int, bestOf: Int, round: Int = 0, group: Int = 0, nodeId: String = ""): Fixture {
        val f = Fixture(w.fixtures.size, c.id, stageIdx, c.titleId, day, a, b, bestOf, round, group, nodeId)
        w.fixtures.add(f)
        w.schedule.getOrPut(day) { ArrayList() }.add(f.id)
        c.stages[stageIdx].fixtureIds.add(f.id)
        return f
    }

    private fun matchDays(from: Int, count: Int, dows: List<Int>): List<Int> {
        val out = ArrayList<Int>()
        var d = from
        while (out.size < count) {
            if (Dates.dow(d) in dows) out.add(d)
            d++
        }
        return out
    }

    fun roundRobin(teams: List<Int>): List<List<Pair<Int, Int>>> {
        val list = teams.toMutableList()
        if (list.size % 2 == 1) list.add(-1)
        val n = list.size
        val rounds = ArrayList<List<Pair<Int, Int>>>()
        val arr = list.toMutableList()
        for (r in 0 until n - 1) {
            val pairs = ArrayList<Pair<Int, Int>>()
            for (i in 0 until n / 2) {
                val a = arr[i]
                val b = arr[n - 1 - i]
                if (a >= 0 && b >= 0) pairs.add(if (r % 2 == 0) a to b else b to a)
            }
            rounds.add(pairs)
            arr.add(1, arr.removeAt(arr.size - 1))
        }
        return rounds
    }

    /**
     * The teams a finished stage sends on, in the next stage's seed order. After a group stage into a bracket the group
     * winners keep the top seeds and every tier keeps its order across the groups, but the lower tiers are arranged so
     * that no first-round match pairs two teams of one group, and a group's teams sit in different halves of the bracket
     * where the draw allows (the owner, 22 Dec 2026: "1st in the group should face 2nd in the other group ... they shldnt
     * play a team in the same group at least in the 1st round of playoffs. and if they are 1st in their group they shldnt
     * play with another groups first place"). Group winners only meet in the first round when there are more of them
     * than first-round matches.
     */
    fun advancing(w: World, stage: Stage, next: Stage, n: Int): List<Int> {
        val out = stage.placements.take(minOf(n, stage.placements.size))
        if (stage.type != StageType.GROUPS || next.type !in elimTypes || next.variant == "gauntlet" || out.size < 3) return out
        val group = HashMap<Int, Int>().also { m -> for (s in stage.standings) m[s.teamId] = s.group }
        if (out.mapNotNull { group[it] }.distinct().size < 2) return out
        val size = if (next.type == StageType.DOUBLE_ELIM) (if (out.size <= 4) 4 else 8) else maxOf(2, Integer.highestOneBit(maxOf(2, out.size) - 1) shl 1)
        return crossGroups(out, group, seeding(size))
    }

    /**
     * See [advancing]. [order]: the qualifiers tier by tier (each group's first, then each group's second, ...); [seeds]:
     * the bracket's seed order (first-round pairs side by side, the top half first). Costs, lowest wins: two teams of one
     * group in a first-round match, then in the same half (and quarter) of the bracket, then any move away from [order].
     * The group winners' tier is never reordered.
     */
    internal fun crossGroups(order: List<Int>, group: Map<Int, Int>, seeds: List<Int>): List<Int> {
        val n = order.size
        val size = seeds.size
        val at = IntArray(size + 1).also { a -> seeds.forEachIndexed { i, s -> if (s <= size) a[s] = i } }
        val pairs = (0 until size / 2).mapNotNull { i -> val a = seeds[2 * i]; val b = seeds[2 * i + 1]; if (a <= n && b <= n) (a - 1) to (b - 1) else null }
        val half = IntArray(n) { if (at[it + 1] < size / 2) 0 else 1 }
        val quarter = IntArray(n) { if (size >= 8) at[it + 1] / (size / 4) else 0 }
        val orig = HashMap<Int, Int>().also { m -> order.forEachIndexed { p, t -> m[t] = p } }
        fun groupOf(t: Int) = group[t] ?: (-1 - orig.getValue(t))
        val seen = HashMap<Int, Int>()
        val tier = IntArray(n) { p -> seen.merge(groupOf(order[p]), 1, Int::plus)!! - 1 }
        val free = (0 until n).groupBy { tier[it] }.toSortedMap().values.drop(1).map { it.toIntArray() }.filter { it.size > 1 }
        if (free.isEmpty()) return order
        // Each place of the seed order holds a team, named by its place in [order]; the teams' groups as small numbers.
        val slot = IntArray(n) { it }
        val ids = HashMap<Int, Int>()
        val g = IntArray(n) { p -> ids.getOrPut(groupOf(order[p])) { ids.size } }
        // What two teams of one group cost at two places.
        val clash = Array(n) { p -> LongArray(n) { q -> (if (half[p] == half[q]) 1_000L else 0L) + (if (size >= 8 && quarter[p] == quarter[q]) 100L else 0L) } }
        for ((x, y) in pairs) { clash[x][y] += 1_000_000L; clash[y][x] += 1_000_000L }
        fun cost(): Long {
            var c = 0L
            for (p in 0 until n) {
                c += kotlin.math.abs(p - slot[p])
                for (q in p + 1 until n) if (g[slot[p]] == g[slot[q]]) c += clash[p][q]
            }
            return c
        }
        var best = cost()
        var bestSlot = slot.copyOf()
        // The places in the order they are filled: those that never change, then each tier's.
        val settled = ArrayList<Int>().also { l -> val moving = free.flatMap { it.asList() }.toSet(); for (p in 0 until n) if (p !in moving) l.add(p) }.toIntArray().copyOf(n)
        var held = n - free.sumOf { it.size }
        /** What the team at place [p] adds to the places settled so far. */
        fun adds(p: Int): Long {
            var c = kotlin.math.abs(p - slot[p]).toLong()
            for (i in 0 until held) { val q = settled[i]; if (g[slot[q]] == g[slot[p]]) c += clash[p][q] }
            return c
        }
        var base = 0L
        run { val all = held; held = 0; while (held < all) { base += adds(settled[held]); held++ } }
        // Every arrangement in turn; one that already costs as much as the best so far cannot become better.
        fun arrange(ti: Int, k: Int, soFar: Long) {
            if (ti == free.size) { if (soFar < best) { best = soFar; bestSlot = slot.copyOf() }; return }
            val pos = free[ti]
            if (k == pos.size) { arrange(ti + 1, 0, soFar); return }
            for (i in k until pos.size) {
                var t = slot[pos[k]]; slot[pos[k]] = slot[pos[i]]; slot[pos[i]] = t
                val c = soFar + adds(pos[k])
                if (c < best) { settled[held++] = pos[k]; arrange(ti, k + 1, c); held-- }
                t = slot[pos[k]]; slot[pos[k]] = slot[pos[i]]; slot[pos[i]] = t
            }
        }
        // Every arrangement when there are few (up to 8 teams in a tier, 100,000 arrangements in all; counted without
        // overflowing), else swaps within a tier while they lower the cost: a big knockout drawn from many groups takes
        // milliseconds instead of an exhaustive search that never ends.
        var combos = 1L
        for (t in free) { if (t.size > 8) { combos = Long.MAX_VALUE; break }; for (k in 2..t.size) combos *= k; if (combos > 100_000L) break }
        if (combos <= 100_000L) { arrange(0, 0, base); return bestSlot.map { order[it] } }
        var pass = 0
        var improved = true
        while (improved && pass++ < 60) {
            improved = false
            for (t in free) for (i in t.indices) for (j in i + 1 until t.size) {
                val a = t[i]; val b = t[j]
                var x = slot[a]; slot[a] = slot[b]; slot[b] = x
                val c = cost()
                if (c < best) { best = c; improved = true } else { x = slot[a]; slot[a] = slot[b]; slot[b] = x }
            }
        }
        return slot.map { order[it] }
    }

    /** The seeds of a bracket in the order of its first round's matches (1 and the last, …). */
    internal fun seeding(size: Int): List<Int> {
        var order = listOf(1, 2)
        while (order.size < size) {
            val n = order.size * 2
            order = order.flatMap { listOf(it, n + 1 - it) }
        }
        return order
    }

    /** Id of a bracket's third-place match. */
    const val THIRD = "third"
    /** Ids of the fifth- and seventh-place matches (classification for leagues whose playoffs decide five or more places). */
    const val FIFTH = "fifth"
    const val SEVENTH = "seventh"
    /** Placement-only matches between teams already out of the title race (not eliminations). */
    val CLASSIFICATION = setOf(THIRD, FIFTH, SEVENTH, "c5s0", "c5s1")

    /**
     * Whether a league's playoffs must decide fifth place and below: its last split of the season, when its world
     * championship places (an extra seed from the mid-season event included) leave five or more to the playoffs.
     */
    internal fun needsClassification(w: World, c: Competition): Boolean {
        if (c.leagueId < 0 || c.split <= 0) return false
        if (w.comps.any { it.season == c.season && it.leagueId == c.leagueId && it.split > c.split }) return false
        val worlds = w.comps.firstOrNull { it.season == c.season && it.titleId == c.titleId && it.tier == CompTier.WORLDS && it.defKey.endsWith(":worlds") } ?: return false
        val pi = w.comps.firstOrNull { it.season == c.season && it.defKey == worlds.defKey + ":playin" }
        val base = worlds.entrants.firstOrNull { it.startsWith("circuit:${c.leagueId}:") }?.split(':')?.getOrNull(2)?.toIntOrNull()
            ?: pi?.entrants?.firstOrNull { it.startsWith("pseed:${worlds.id}:${c.leagueId}:") }?.split(':')?.getOrNull(4)?.toIntOrNull() ?: return false
        val places = base + Season.bonusLeagues(w, worlds).count { it == c.leagueId }
        return Formats.direct(places) >= 5
    }

    /** [opening]: best of how many the first round is. */
    private fun singleElim(n: Int, bestOf: Int, finalBo: Int, classify: Boolean = false, opening: Int = bestOf): MutableList<BracketNode> {
        val size = maxOf(2, 2.0.pow(ceil(ln(maxOf(2, n).toDouble()) / ln(2.0))).toInt())
        val rounds = (ln(size.toDouble()) / ln(2.0)).toInt()
        val seeds = seeding(size)
        fun label(r: Int): String = when (size / 2.0.pow(r).toInt()) { 2 -> "Grand Final"; 4 -> "Semifinal"; 8 -> "Quarterfinal"; else -> "Round of ${size / 2.0.pow(r).toInt()}" }
        val nodes = ArrayList<BracketNode>()
        for (i in 0 until size / 2) nodes.add(BracketNode("r0m$i", 0, label(0), "s${seeds[2 * i]}", "s${seeds[2 * i + 1]}", size / 2 + 1, rounds == 1, if (rounds == 1) finalBo else opening))
        for (r in 1 until rounds) {
            val count = size / 2.0.pow(r + 1).toInt()
            for (i in 0 until count) {
                val fin = r == rounds - 1
                nodes.add(BracketNode("r${r}m$i", r, label(r), "wr${r - 1}m${2 * i}", "wr${r - 1}m${2 * i + 1}", count + 1, fin, if (fin) finalBo else bestOf))
            }
        }
        // A third-place match between the semi-final losers, so every place is decided (none in a two- or three-team bracket).
        if (rounds >= 2) {
            val semi = rounds - 2
            nodes.add(BracketNode(THIRD, rounds - 1, "Third-place match", "lr${semi}m0", "lr${semi}m1", 4, false, bestOf))
        }
        // Fifth to eighth: the quarter-final losers play classification semi-finals, then the fifth- and seventh-place matches.
        if (classify && rounds >= 3) {
            val qf = rounds - 3
            nodes.add(BracketNode("c5s0", qf + 1, "5th–8th place semifinal", "lr${qf}m0", "lr${qf}m1", 7, false, bestOf))
            nodes.add(BracketNode("c5s1", qf + 1, "5th–8th place semifinal", "lr${qf}m2", "lr${qf}m3", 7, false, bestOf))
            nodes.add(BracketNode(FIFTH, qf + 2, "Fifth-place match", "wc5s0", "wc5s1", 6, false, bestOf))
            nodes.add(BracketNode(SEVENTH, qf + 2, "Seventh-place match", "lc5s0", "lc5s1", 8, false, bestOf))
        }
        return nodes
    }

    /**
     * A gauntlet: the two lowest seeds play first and the winner climbs the ladder, one higher seed at a time, to the
     * top seed in the final (each loser is out, placed by the rung where it fell).
     */
    private fun gauntlet(n: Int, bo: Int, fin: Int): MutableList<BracketNode> {
        val out = ArrayList<BracketNode>()
        if (n < 2) return out
        for (k in 1 until n) {
            val final = k == n - 1
            out.add(BracketNode("g$k", k - 1, if (final) "Grand Final" else "Gauntlet Round $k", if (k == 1) "s$n" else "wg${k - 1}", "s${n - k}", n - k + 1, final, if (final) fin else bo))
        }
        return out
    }

    private fun doubleElim(n: Int, bo: Int, fin: Int, classify: Boolean = false): MutableList<BracketNode> {
        fun nd(id: String, r: Int, label: String, a: String, b: String, place: Int, isFinal: Boolean = false) = BracketNode(id, r, label, a, b, place, isFinal, if (isFinal) fin else bo)
        if (n > 4 && classify) return mutableListOf(
            nd("u1", 0, "Upper Quarterfinal", "s1", "s8", 0), nd("u2", 0, "Upper Quarterfinal", "s4", "s5", 0), nd("u3", 0, "Upper Quarterfinal", "s2", "s7", 0), nd("u4", 0, "Upper Quarterfinal", "s3", "s6", 0),
            nd("u5", 1, "Upper Semifinal", "wu1", "wu2", 0), nd("u6", 1, "Upper Semifinal", "wu3", "wu4", 0), nd("l1", 1, "Lower Round 1", "lu1", "lu2", 7), nd("l2", 1, "Lower Round 1", "lu3", "lu4", 7),
            nd("u7", 2, "Upper Final", "wu5", "wu6", 0), nd("l3", 2, "Lower Round 2", "wl1", "lu6", 5), nd("l4", 2, "Lower Round 2", "wl2", "lu5", 5), nd(SEVENTH, 2, "Seventh-place match", "ll1", "ll2", 8),
            nd("l5", 3, "Lower Round 3", "wl3", "wl4", 4), nd(FIFTH, 3, "Fifth-place match", "ll3", "ll4", 6), nd("l6", 4, "Lower Final", "wl5", "lu7", 3), nd("gf", 5, "Grand Final", "wu7", "wl6", 2, true),
        )
        if (n <= 4) return mutableListOf(
            nd("u1", 0, "Upper Semifinal", "s1", "s4", 0), nd("u2", 0, "Upper Semifinal", "s2", "s3", 0), nd("uf", 1, "Upper Final", "wu1", "wu2", 0),
            nd("l1", 1, "Lower Round 1", "lu1", "lu2", 4), nd("lf", 2, "Lower Final", "wl1", "luf", 3), nd("gf", 3, "Grand Final", "wuf", "wlf", 2, true),
        )
        return mutableListOf(
            nd("u1", 0, "Upper Quarterfinal", "s1", "s8", 0), nd("u2", 0, "Upper Quarterfinal", "s4", "s5", 0), nd("u3", 0, "Upper Quarterfinal", "s2", "s7", 0), nd("u4", 0, "Upper Quarterfinal", "s3", "s6", 0),
            nd("u5", 1, "Upper Semifinal", "wu1", "wu2", 0), nd("u6", 1, "Upper Semifinal", "wu3", "wu4", 0), nd("l1", 1, "Lower Round 1", "lu1", "lu2", 7), nd("l2", 1, "Lower Round 1", "lu3", "lu4", 7),
            nd("u7", 2, "Upper Final", "wu5", "wu6", 0), nd("l3", 2, "Lower Round 2", "wl1", "lu6", 5), nd("l4", 2, "Lower Round 2", "wl2", "lu5", 5),
            nd("l5", 3, "Lower Round 3", "wl3", "wl4", 4), nd("l6", 4, "Lower Final", "wl5", "lu7", 3), nd("gf", 5, "Grand Final", "wu7", "wl6", 2, true),
        )
    }

    /** -2 = not decided yet, -1 = bye. */
    private fun resolve(stage: Stage, src: String): Int {
        if (src[0] == 's') return stage.teamIds.getOrNull(src.substring(1).toInt() - 1) ?: -1
        val ref = stage.bracket.firstOrNull { it.id == src.substring(1) } ?: return -1
        val decided = ref.winner != -2 || ref.loser != -2 || (ref.teamA == -1 && ref.teamB == -1)
        if (!decided) return -2
        return if (src[0] == 'w') ref.winner.coerceAtLeast(-1) else ref.loser.coerceAtLeast(-1)
    }

    fun progressBracket(w: World, c: Competition, si: Int) {
        val stage = c.stages[si]
        var changed = true
        while (changed) {
            changed = false
            for (nd in stage.bracket) {
                if (nd.fixtureId >= 0 || nd.winner != -2 || nd.loser != -2 || (nd.teamA == -1 && nd.teamB == -1)) continue
                val a = resolve(stage, nd.a)
                val b = resolve(stage, nd.b)
                if (a == -2 || b == -2) continue
                nd.teamA = a
                nd.teamB = b
                if (a == -1 || b == -1) {
                    nd.winner = if (a >= 0) a else if (b >= 0) b else -1
                    nd.loser = -1
                    changed = true
                    continue
                }
                val day = maxOf(stage.startDay + nd.round * stage.daysBetween, w.day + 1)
                nd.fixtureId = addFixture(w, c, si, day, a, b, nd.bestOf, nd.round, nodeId = nd.id).id
                changed = true
            }
        }
    }

    /** A pairing of the whole pool without a rematch (strongest first, lowest-ranked opponent first), or null if there is none. */
    private fun noRematch(pool: List<Int>, played: Set<Long>, key: (Int, Int) -> Long, depth: Int = 0): List<Pair<Int, Int>>? {
        if (pool.isEmpty()) return emptyList()
        if (pool.size % 2 == 1 || depth > 12) return null
        val a = pool[0]
        for (j in pool.size - 1 downTo 1) {
            if (key(a, pool[j]) in played) continue
            val rest = pool.filterIndexed { i, _ -> i != 0 && i != j }
            val sub = noRematch(rest, played, key, depth + 1) ?: continue
            return listOf(a to pool[j]) + sub
        }
        return null
    }

    private fun swissRound(w: World, c: Competition, si: Int): Boolean {
        val stage = c.stages[si]
        val active = stage.standings.filter { it.w < stage.swissWins && it.l < stage.swissLosses }
        if (active.size < 2) return false
        // An international's first round is drawn from pots (see Draw).
        if (stage.swissRound == 0) Draw.make(w, c, si)?.let { lots ->
            for ((a, b) in Draw.pairs(lots)) addFixture(w, c, si, maxOf(stage.startDay, w.day + 1), a, b, stage.bestOf, 0)
            stage.swissRound = 1
            return true
        }
        val played = HashSet<Long>()
        fun key(a: Int, b: Int) = (minOf(a, b).toLong() shl 32) or maxOf(a, b).toLong()
        for (fid in stage.fixtureIds) w.fixtures[fid].let { played.add(key(it.a, it.b)) }
        val pools = active.groupBy { it.w * 100 - it.l }.toSortedMap(compareByDescending { it })
        val pairs = ArrayList<Pair<Int, Int>>()
        var carry: List<Standing> = emptyList()
        for ((_, rows) in pools) {
            val order = (carry + rows).sortedWith(compareByDescending<Standing> { it.gw - it.gl }.thenBy { stage.teamIds.indexOf(it.teamId) }).map { it.teamId }
            carry = emptyList()
            // The usual draw: the strongest against the lowest-ranked team it has not met.
            val pool = order.toMutableList()
            val greedy = ArrayList<Pair<Int, Int>>()
            while (pool.size >= 2) {
                val a = pool.removeAt(0)
                var j = pool.size - 1
                while (j > 0 && key(a, pool[j]) in played) j--
                greedy.add(a to pool.removeAt(j))
            }
            var left = pool.firstOrNull()
            var chosen: List<Pair<Int, Int>> = greedy
            // That draw forced a rematch: look for one without (the team left over may change); a rematch stays only when none exists.
            if (greedy.any { key(it.first, it.second) in played }) {
                val alt = if (order.size % 2 == 0) noRematch(order, played, ::key)?.let { it to null }
                else order.indices.reversed().firstNotNullOfOrNull { k -> noRematch(order.filterIndexed { i, _ -> i != k }, played, ::key)?.let { it to order[k] } }
                if (alt != null) { chosen = alt.first; left = alt.second }
            }
            pairs.addAll(chosen)
            if (left != null) carry = stage.standings.filter { it.teamId == left }
        }
        if (pairs.isEmpty()) return false
        val day = maxOf(stage.startDay + stage.swissRound * stage.daysBetween, w.day + 1)
        for ((a, b) in pairs) addFixture(w, c, si, day, a, b, stage.bestOf, stage.swissRound)
        stage.swissRound++
        return true
    }

    fun start(w: World, c: Competition, si: Int, teamIds: List<Int>) {
        val stage = c.stages[si]
        stage.teamIds = dev.uem.em.model.IntList.of(teamIds)
        stage.status = 1
        stage.startDay = maxOf(stage.startDay, w.day + 1)
        stage.standings = teamIds.map { Standing(it) }.toMutableList()
        stage.fixtureIds = dev.uem.em.model.IntList()
        stage.bracket = ArrayList()
        stage.swissRound = 0
        val fin = if (c.finalBo > 0) c.finalBo else Catalogue.get(c.titleId).formats.third.n
        when (stage.type) {
            StageType.RR, StageType.DRR -> {
                var rounds = roundRobin(stage.teamIds)
                if (stage.type == StageType.DRR) rounds = rounds + rounds.map { r -> r.map { (a, b) -> b to a } }
                val days = matchDays(stage.startDay, rounds.size, stage.dows)
                rounds.forEachIndexed { ri, pairs -> for ((a, b) in pairs) addFixture(w, c, si, days[ri], a, b, stage.bestOf, ri) }
            }
            StageType.GROUPS -> {
                val g = maxOf(1, stage.groups)
                val groups = List(g) { ArrayList<Int>() }
                // An international's opening stage is drawn from pots (see Draw); every other one is set by the seeding.
                val lots = Draw.make(w, c, si)
                if (lots != null) for (b in lots) groups[b.place].add(b.team)
                else stage.teamIds.forEachIndexed { i, tid -> val cycle = i / g; groups[if (cycle % 2 == 0) i % g else g - 1 - i % g].add(tid) }
                stage.standings = groups.flatMapIndexed { gi, ts -> ts.map { Standing(it, group = gi) } }.toMutableList()
                groups.forEachIndexed { gi, ts ->
                    val rounds = roundRobin(ts)
                    val days = matchDays(stage.startDay, rounds.size, stage.dows)
                    rounds.forEachIndexed { ri, pairs -> for ((a, b) in pairs) addFixture(w, c, si, days[ri], a, b, stage.bestOf, ri, gi) }
                }
            }
            StageType.SWISS -> swissRound(w, c, si)
            StageType.SINGLE_ELIM -> { stage.bracket = if (stage.variant == "gauntlet") gauntlet(teamIds.size, stage.bestOf, fin) else singleElim(teamIds.size, stage.bestOf, fin, classify = teamIds.size >= 8 && needsClassification(w, c),
                opening = if (stage.variant == dev.uem.em.mgmt.OpenCups.SHAPE) 1 else stage.bestOf); progressBracket(w, c, si) }
            StageType.DOUBLE_ELIM -> { stage.bracket = doubleElim(teamIds.size, stage.bestOf, fin, classify = teamIds.size > 4 && needsClassification(w, c)); progressBracket(w, c, si) }
        }
    }

    private val elimTypes = setOf(StageType.SINGLE_ELIM, StageType.DOUBLE_ELIM)

    fun sortStandings(w: World, rows: List<Standing>): List<Standing> = rows.sortedWith(
        // (A rebuilt amateur season: clubs level on all of it stand as they did in the career's own table; where the maps had to be worked out,
        // the career's table comes before them.)
        compareByDescending<Standing> { it.w }.thenBy { r -> w.book?.let { if (it.fitted > 0) it.place[r.teamId] else null } ?: 0 }.thenByDescending { it.gw - it.gl }.thenByDescending { it.gw }.thenBy { it.l }.thenBy { r -> w.book?.place?.get(r.teamId) ?: 0 }
            .thenByDescending { w.teams[it.teamId].elo }.thenBy { it.teamId },
    )

    fun apply(w: World, c: Competition, f: Fixture) {
        val stage = c.stages[f.stageIdx]
        if (stage.type !in elimTypes) {
            val ra = stage.standings.firstOrNull { it.teamId == f.a }
            val rb = stage.standings.firstOrNull { it.teamId == f.b }
            if (ra != null && rb != null) {
                ra.gw += f.scoreA; ra.gl += f.scoreB; rb.gw += f.scoreB; rb.gl += f.scoreA
                if (f.winner == f.a) { ra.w++; rb.l++ } else { rb.w++; ra.l++ }
            }
        }
        if (f.nodeId.isNotEmpty()) stage.bracket.firstOrNull { it.id == f.nodeId }?.let { it.winner = f.winner; it.loser = if (f.winner == f.a) f.b else f.a }
    }

    fun stageDone(w: World, c: Competition, si: Int): Boolean {
        val stage = c.stages[si]
        val pending = stage.fixtureIds.any { !w.fixtures[it].done }
        if (stage.type in elimTypes) {
            progressBracket(w, c, si)
            val fin = stage.bracket.firstOrNull { it.isFinal } ?: return false
            return (fin.winner != -2 || (fin.teamA == -1 && fin.teamB == -1)) && stage.fixtureIds.all { w.fixtures[it].done }
        }
        if (pending) return false
        if (stage.type == StageType.SWISS) return !swissRound(w, c, si)
        return true
    }

    fun placements(w: World, stage: Stage): List<Int> {
        if (stage.type in elimTypes) {
            val place = HashMap<Int, Int>()
            for (nd in stage.bracket) {
                if (nd.loser >= 0) place[nd.loser] = if (nd.elimPlace > 0) nd.elimPlace else 99
                if (nd.isFinal && nd.winner >= 0) place[nd.winner] = 1
                if (nd.id == THIRD && nd.winner >= 0) place[nd.winner] = 3
                if (nd.id == FIFTH && nd.winner >= 0) place[nd.winner] = 5
                if (nd.id == SEVENTH && nd.winner >= 0) place[nd.winner] = 7
            }
            return stage.teamIds.sortedWith(compareBy<Int> { place[it] ?: 99 }.thenBy { stage.teamIds.indexOf(it) })
        }
        if (stage.type == StageType.GROUPS) {
            val groups = stage.standings.groupBy { it.group }.values.map { sortStandings(w, it) }
            val out = ArrayList<Int>()
            // Across groups (which can differ in size): win rate, then game difference per series, then seed strength.
            val across = compareByDescending<dev.uem.em.model.Standing> { it.w.toDouble() / maxOf(1, it.w + it.l) }
                .thenByDescending { (it.gw - it.gl).toDouble() / maxOf(1, it.w + it.l) }.thenByDescending { w.teams[it.teamId].elo }.thenBy { it.teamId }
            for (rank in 0 until groups.maxOf { it.size }) out.addAll(groups.mapNotNull { it.getOrNull(rank) }.sortedWith(across).map { it.teamId })
            return out
        }
        if (stage.type == StageType.SWISS) return stage.standings.sortedWith(compareByDescending<Standing> { it.w }.thenBy { it.l }.thenByDescending { it.gw - it.gl }.thenBy { stage.teamIds.indexOf(it.teamId) }).map { it.teamId }
        return sortStandings(w, stage.standings).map { it.teamId }
    }
}

/** Starting competitions when their entrants are known, and moving them stage to stage. */
object Progress {
    fun circuitPoints(w: World, season: Int, titleId: String): Map<Int, Double> {
        val pts = HashMap<Int, Double>()
        for (c in w.comps) {
            if (c.season != season || c.titleId != titleId || !c.done || c.circuitPoints.isEmpty()) continue
            c.placements.forEachIndexed { i, tid -> pts[tid] = (pts[tid] ?: 0.0) + (c.circuitPoints.getOrNull(i) ?: 0) * Season.splitWeight(c.split) }
        }
        return pts
    }

    /**
     * Who enters a competition and why: each entry rule in order (a team already in is skipped and the
     * place passes down the same source), every place recorded with its route, source and placing.
     * Null while a source competition has not finished. The same rules apply to the user's teams and
     * the AI's; inactive teams are recorded as withdrawn and their place passes on.
     */
    internal fun entrants(w: World, c: Competition): List<QualEntry>? {
        val out = ArrayList<QualEntry>()
        val ids = HashSet<Int>()
        fun has(id: Int) = id in ids
        // A team that played this event's play-in enters it only through the play-in.
        val piTeams = if (c.defKey.isEmpty()) emptySet() else w.comps.filter { it.season == c.season && it.defKey == c.defKey + ":playin" && it.id != c.id }.flatMap { it.teamIds }.toHashSet()
        fun add(id: Int, rule: String, how: String, src: Int = -1, place: Int = -1, note: String = ""): Boolean {
            if (id in ids) return false
            if (id in piTeams && !rule.startsWith("qual:")) return false
            if (!w.teams[id].active) { out.add(QualEntry(id, rule, src, place, how, "team no longer active — place passed on", "withdrawn", w.day)); return false }
            // A team that declined this event's invitation does not come in by another route either (e.g. its open qualifier).
            if (w.invites.any { it.compId == c.id && it.teamId == id && it.status == "declined" }) {
                if (out.none { it.teamId == id && it.status == "declined" } && c.entries.none { it.teamId == id && it.status == "declined" }) out.add(QualEntry(id, rule, src, place, how, "declined the invitation — place passed on", "declined", w.day))
                return false
            }
            ids.add(id); out.add(QualEntry(id, rule, src, place, how, note, "in", w.day)); return true
        }
        // Best of the rest: places a league could not fill (too few teams left) and the teams that could take them.
        var restShort = 0
        val restShortOf = ArrayList<String>()
        val restPool = ArrayList<Int>()
        for (rule in c.entrants) {
            val p = rule.split(':')
            when (p[0]) {
                "league" -> { val l = w.leagues[p[1].toInt()]; l.teamIds.forEach { add(it, rule, "member of ${l.short}") } }
                "ids" -> p[1].split(',').mapNotNull { it.toIntOrNull() }.filter { it in w.teams.indices }.forEach { add(it, rule, "invited") }
                "nations" -> dev.uem.em.mgmt.Extras.nationalTeams(w, p[1], p[2].toInt(), c.id).forEach { add(it, rule, "one of the strongest nations") }
                // Every nation of a continent (Nations Cup qualifier), squads called up now.
                "continent" -> dev.uem.em.mgmt.Extras.continentTeams(w, p[1], p.drop(2).joinToString(":"), c.id).forEach { add(it, rule, "nation of ${p.drop(2).joinToString(":")}") }
                // The best of a finished qualifier (national squads are called up again on this season's form).
                "qual" -> {
                    val src = w.comps[p[1].toInt()]
                    if (!src.done) return null
                    var taken = 0
                    for ((i, tid) in src.placements.withIndex()) {
                        if (taken >= p[2].toInt()) break
                        if (has(tid)) continue
                        // Squads are normally named in the selection window; a nation not named yet is called up now.
                        if (w.teams[tid].nationalOf.isNotEmpty() && w.teams[tid].squadFor != c.id) {
                            val tm = dev.uem.em.mgmt.Extras.callUp(w, w.teams[tid], compId = c.id)
                            val (inn, outt) = dev.uem.em.mgmt.Extras.lastChanges
                            if (inn.isNotEmpty() || outt.isNotEmpty()) w.news.add(dev.uem.em.model.News(w.day, "${tm.name} squad for ${c.short}",
                                "Changes from the qualifier — in: ${inn.joinToString { w.players[it].handle }.ifEmpty { "none" }}; out: ${outt.joinToString { w.players[it].handle }.ifEmpty { "none" }}.", listOf(tm.id)))
                        }
                        if (add(tid, rule, if (src.defKey.endsWith(":playin")) "through the play-in" else "qualifier", src.id, i)) taken++
                    }
                }
                // Up to a number of nations: the strongest national teams not already in (a qualifier without enough nations; all-star squads, "*…", are none).
                "fill" -> {
                    val need = p[2].toInt() - ids.size
                    if (need > 0) w.teams.filter { it.titleId == p[1] && it.nationalOf.isNotEmpty() && !it.nationalOf.startsWith("*") && !has(it.id) }.sortedByDescending { it.elo }.take(need)
                        .forEach { dev.uem.em.mgmt.Extras.callUp(w, it, compId = c.id); add(it.id, rule, "filled an empty place (strongest remaining nation)") }
                }
                // The strongest tier-1 teams of a game not already in (by Elo).
                "elo" -> { val need = p[2].toInt(); w.teams.filter { it.titleId == p[1] && it.active && it.nationalOf.isEmpty() && w.leagues.getOrNull(it.leagueId)?.tier == 1 && !has(it.id) }.sortedByDescending { it.elo }.take(need).forEach { add(it.id, rule, "invited on strength (Elo)") } }
                // The last teams of a finished league split that are still in its league (promotion tournaments).
                "bottom" -> {
                    val src = w.comps[p[1].toInt()]
                    if (!src.done) return null
                    val n = src.placements.size
                    src.placements.withIndex().reversed().filter { (_, it) -> w.teams[it].active && w.teams[it].leagueId == src.leagueId && !has(it) }.take(p[2].toInt())
                        .forEach { (i, it) -> add(it, rule, "defending its place (bottom ${n - i} of ${src.short})", src.id, i) }
                }
                // Survival series: the k-th from the bottom of a split (still in its league) / the k-th best lower team that may go up.
                "bottomnth" -> {
                    val src = w.comps[p[1].toInt()]
                    if (!src.done) return null
                    src.placements.withIndex().reversed().filter { (_, it) -> w.teams[it].active && w.teams[it].leagueId == src.leagueId }.getOrNull(p[2].toInt() - 1)
                        ?.let { (i, it) -> add(it, rule, "survival series (${dev.uem.em.core.ordinal(p[2].toInt())} from the bottom of ${src.short})", src.id, i) }
                }
                "promonth" -> {
                    val src = w.comps[p[1].toInt()]
                    if (!src.done) return null
                    src.placements.withIndex().filter { (_, it) -> Season.mayGoUp(w, src, c.promoLeague, it) }.getOrNull(p[2].toInt() - 1)
                        ?.let { (i, it) -> add(it, rule, "survival series challenger", src.id, i) }
                }
                // The best teams of a finished lower-league split that may go up: no academies (their parent's league).
                "promo" -> {
                    val src = w.comps[p[1].toInt()]
                    if (!src.done) return null
                    src.placements.withIndex().filter { (_, it) -> !has(it) && Season.mayGoUp(w, src, c.promoLeague, it) }.take(p[2].toInt())
                        .forEach { (i, it) -> add(it, rule, "promotion candidate", src.id, i) }
                }
                "top" -> {
                    val src = w.comps[p[1].toInt()]
                    if (!src.done) return null
                    // Optional 4th part: places already taken by the main event (a play-in starts below them).
                    val seniorOnly = w.leagues.getOrNull(src.leagueId)?.tier == 2 && Coefficients.weight(c) != null
                    var skip = p.getOrNull(3)?.toIntOrNull() ?: 0
                    var taken = 0
                    var passed = ""
                    for ((i, tid) in src.placements.withIndex()) {
                        if (taken >= p[2].toInt()) break
                        if (has(tid)) { passed = "${w.teams[tid].short} already qualified — place passed down"; continue }
                        if (seniorOnly && w.teams[tid].parentId >= 0) continue
                        if (skip > 0) { if (w.teams[tid].active) skip--; continue }
                        if (add(tid, rule, if (p.size > 3) "placing (play-in seed)" else "placing", src.id, i, passed)) { taken++; passed = "" }
                    }
                }
                // A league's play-in seeds for the world championship: its qualifiers below the main-event seeds.
                "pseed" -> {
                    val main = w.comps[p[1].toInt()]
                    val league = w.leagues[p[2].toInt()]
                    if (p[4] == p[3] && main.entrants.none { it.startsWith("msiwin:") } &&
                        main.entrants.filter { it.startsWith("winregion:") || it.startsWith("msiregion:") || it.startsWith("msiseed:") }
                            .all { w.comps[it.split(':')[1].toInt()].done } && league.id !in Season.bonusLeagues(w, main)) continue
                    val list = leagueOrder(w, main, league, "circuit:${league.id}:${p[4]}:0:99:${p.getOrElse(5) { "placings" }}") ?: return null
                    for (e in list.drop(p[3].toInt())) add(e.teamId, rule, e.how + " — play-in seed", e.src, e.place, e.note)
                }
                // Regional finals: the next teams on circuit points after the league's direct qualifiers.
                "lcq" -> {
                    val main = w.comps[p[1].toInt()]
                    val league = w.leagues[p[2].toInt()]
                    val direct = leagueOrder(w, main, league, "circuit:${league.id}:${p[4]}:0:99:${p.getOrElse(5) { "placings" }}", directOnly = true) ?: return null
                    val winner = main.entrants.firstOrNull { it.startsWith("msiwin:") }?.let { w.comps[it.split(':')[1].toInt()].placements.firstOrNull() }
                    val pts = circuitPoints(w, c.season, c.titleId)
                    val pick = p.getOrNull(6).orEmpty()
                    // Who plays: the next on circuit points (default), the next in the last split's regular season, or every team left.
                    val last = w.comps.filter { it.season == c.season && it.leagueId == league.id }.maxByOrNull { it.split }
                    val table = last?.stages?.firstOrNull()?.let { Stages.placements(w, it) }.orEmpty()
                    league.teamIds.filter { t -> w.teams[t].active && t != winner && direct.none { it.teamId == t } }
                        .sortedWith(if (pick == "season") compareBy<Int> { table.indexOf(it).let { i -> if (i < 0) 99 else i } }.thenByDescending { pts[it] ?: 0.0 }
                            else compareByDescending<Int> { pts[it] ?: 0.0 }.thenByDescending { w.teams[it].elo }).take(p[3].toInt())
                        .forEach { add(it, rule, when (pick) { "season" -> "regular season standings (next after the direct places)"; "all" -> "every team without a direct place"; else -> "circuit points (next after the direct places)" },
                            note = if (pick == "season") "${dev.uem.em.core.ordinal(table.indexOf(it) + 1)} in ${last?.short ?: league.short}'s regular season" else "${dev.uem.em.core.counted((pts[it] ?: 0.0).toInt(), "point")} in ${league.short}") }
                }
                // All-star showdown: a league's representative squad (its best players by position), named now.
                "allstar" -> {
                    val league = w.leagues[p[1].toInt()]
                    add(AllStars.select(w, league, c.id).id, rule, "the best of ${league.short} by position (this season's form)")
                }
                // Rivalry Cup: a league's (or continent's) squad, five starters and a substitute, named now.
                "rivalstar" -> {
                    val league = w.leagues[p[1].toInt()]
                    add(AllStars.rivalLeague(w, league, c.id).id, rule, "the best of ${league.short} at each position and a substitute (this season's form)", note = "L${league.id}")
                }
                "rivalcont" -> {
                    val name = dev.uem.em.data.GameData.macroName(p[1])
                    add(AllStars.rivalContinent(w, c.titleId, p[1], c.id).id, rule, "the best of $name's clubs at each position and a substitute (this season's form)")
                }
                // Rivalry cup (older editions): the two leagues' top teams on circuit points, alternately (so the bracket pairs them across).
                "rival" -> {
                    val la = w.leagues[p[1].toInt()]; val lb = w.leagues[p[2].toInt()]
                    val pts = circuitPoints(w, c.season, c.titleId)
                    fun top(l: League) = l.teamIds.filter { w.teams[it].active && w.teams[it].parentId < 0 }.sortedWith(compareByDescending<Int> { pts[it] ?: 0.0 }.thenByDescending { w.teams[it].elo }).take(p[3].toInt())
                    val ta = top(la); val tb = top(lb)
                    for (i in 0 until maxOf(ta.size, tb.size)) {
                        ta.getOrNull(i)?.let { add(it, rule, "${la.short} — ${dev.uem.em.core.ordinal(i + 1)} on circuit points", note = "L${la.id}") }
                        tb.getOrNull(i)?.let { add(it, rule, "${lb.short} — ${dev.uem.em.core.ordinal(i + 1)} on circuit points", note = "L${lb.id}") }
                    }
                }
                // Best of the rest: a league's best teams on circuit points that are not at the world championship.
                "rest" -> {
                    val main = w.comps[p[1].toInt()]
                    val league = w.leagues[p[2].toInt()]
                    val pis = w.comps.filter { it.season == main.season && it.defKey == main.defKey + ":playin" }
                    if (main.status == 0 || pis.any { it.status == 0 }) return null
                    val busy = HashSet<Int>(main.teamIds)
                    for (pi in pis) busy.addAll(pi.teamIds)
                    // Teams defending their place in a promotion tournament stay home.
                    for (pc in w.comps) if (pc.season == c.season && pc.promoLeague == league.id) for (r in pc.entrants.filter { it.startsWith("bottom:") }) {
                        val src = w.comps[r.split(':')[1].toInt()]
                        busy.addAll(src.placements.filter { w.teams[it].leagueId == league.id }.takeLast(r.split(':')[2].toInt()))
                    }
                    val pts = circuitPoints(w, c.season, c.titleId)
                    val pool = league.teamIds.filter { w.teams[it].active && it !in busy && !has(it) && w.teams[it].parentId < 0 }
                        .sortedWith(compareByDescending<Int> { pts[it] ?: 0.0 }.thenByDescending { w.teams[it].elo })
                    var got = 0
                    for (t in pool) { if (got >= p[3].toInt()) break; if (add(t, rule, "circuit points (missed ${main.short})", note = "${dev.uem.em.core.counted((pts[t] ?: 0.0).toInt(), "point")} in ${league.short}")) got++ }
                    if (got < p[3].toInt()) { restShort += p[3].toInt() - got; restShortOf.add(league.short) }
                    restPool.addAll(pool.drop(got).filter { !has(it) })
                }
                // A league's places at the world championship (see leagueOrder); with a play-in, the main event takes the
                // first [from, from + count) of them and the play-in the rest.
                "circuit" -> {
                    val league = w.leagues[p[1].toInt()]
                    val list = leagueOrder(w, c, league, rule) ?: return null
                    val from = p.getOrNull(3)?.toIntOrNull() ?: 0
                    // A rule for all of the league's places (no play-in to send its extra seeds to) takes the extra
                    // seed its region earned at the mid-season event as well: the count names the base places only.
                    val all = from == 0 && p.getOrNull(4) == p[2] && w.comps.none { it.season == c.season && it.defKey == c.defKey + ":playin" }
                    val count = if (all) Int.MAX_VALUE else p.getOrNull(4)?.toIntOrNull() ?: Int.MAX_VALUE
                    for (e in list.drop(from).take(count)) add(e.teamId, rule, e.how, e.src, e.place, e.note)
                }
                // Championship points earned in a territory's events this season (VCT 2027: top two per territory).
                "points" -> {
                    val league = w.leagues[p[1].removePrefix("L").toInt()]
                    val own = w.comps.filter { it.season == c.season && it.leagueId == league.id && it.startDay < c.startDay }
                    if (league.tier == 2) {
                        // Challengers can still be in progress on Masters day. Use only completed results.
                        val points = circuitPoints(w, c.season, c.titleId)
                        val last = own.filter { it.done }.maxByOrNull { it.split }
                        val order = league.teamIds.filter { w.teams[it].active && w.teams[it].parentId < 0 && !has(it) }
                            .sortedWith(compareByDescending<Int> { points[it] ?: 0.0 }
                                .thenBy { id -> last?.placements?.indexOf(id)?.takeIf { it >= 0 } ?: Int.MAX_VALUE }
                                .thenByDescending { w.teams[it].elo })
                        for (id in order.take(p[2].toInt())) add(id, rule, "league coefficient place", note = "Championship points, last completed split and Elo")
                        continue
                    }
                    if (own.any { !it.done }) return null
                    val pts = circuitPoints(w, c.season, c.titleId)
                    var chosen = 0
                    for (t in w.teams.filter { it.titleId == c.titleId && it.active && Ecosystem.inRegion(w, it, league) && (pts[it.id] ?: 0.0) > 0 }.sortedByDescending { pts[it.id] ?: 0.0 }) {
                        if (chosen >= p[2].toInt()) break
                        if (add(t.id, rule, "championship points", note = "${dev.uem.em.core.counted((pts[t.id] ?: 0.0).toInt(), "point")} (${league.short} territory)")) chosen++
                    }
                }
                // Ranking invitations accepted by the start (see Ecosystem.daily).
                "invite" -> {
                    if (w.invites.none { it.compId == c.id && it.route == rule }) Ecosystem.issue(w, c, rule)
                    for (inv in w.invites.filter { it.compId == c.id && it.route == rule }) {
                        if (inv.status == "pending") Ecosystem.respond(w, inv, true, "accepted by the staff at the deadline")
                        if (inv.status == "accepted") add(inv.teamId, rule, "invitation (regional standings)", place = inv.rank - 1, note = "${dev.uem.em.core.ordinal(inv.rank)} in the standings")
                    }
                }
                // Open qualifier: every team of the region without a league place in it or an invitation to the main event (strongest first, capped).
                "open" -> {
                    val league = Ecosystem.leagueOf(w, p[2])
                    val cap = p[3].toInt()
                    val main = p.getOrNull(4)?.toIntOrNull()
                    // "all": league teams play it too (CS2, Dota 2); otherwise the league's teams are seeded past it (VALORANT partners).
                    val all = p.getOrNull(5) == "all"
                    val invited = if (main != null) w.invites.filter { it.compId == main && it.status != "declined" }.map { it.teamId }.toSet() else emptySet()
                    // One regional open qualifier per event: a team already entered in another region's qualifier for the same event stays there.
                    val elsewhere = w.comps.filter { o -> o.id != c.id && o.season == c.season && o.titleId == c.titleId && o.status == 1 && o.entrants.any { r -> r.startsWith("open:") && r.split(':').getOrNull(4) == p.getOrNull(4) } }.flatMap { it.teamIds }.toHashSet()
                    // Teams still playing another event over these days (a league's playoffs) do not enter: no team plays twice on a day.
                    for (o in w.comps) if (o.id != c.id && o.status == 1 && o.titleId == c.titleId && o.circuit.isBlank() &&
                        maxOf(dev.uem.em.mgmt.Rankings.endDay(w, o), (o.stages.lastOrNull()?.startDay ?: o.startDay) + 10) >= c.startDay) elsewhere.addAll(o.teamIds)
                    // A professional league with its own TI qualifier no longer shares the upper qualifier.
                    val separate = if (c.defKey.startsWith("dota2:worlds:rq:")) w.comps.asSequence()
                        .filter { it.season == c.season && it.defKey.startsWith("dota2:worlds:rq:") }
                        .mapNotNull { it.defKey.substringAfterLast(":L").toIntOrNull() }
                        .filter { it != league?.id && w.leagues[it].tier == 2 }.toSet() else emptySet()
                    w.teams.filter { it.titleId == p[1] && it.leagueId !in separate && it.active && it.nationalOf.isEmpty() && it.parentId < 0 && (it.kind.isEmpty() || it.kind == "amateur") && it.id !in invited && it.id !in elsewhere && (league == null || all || it.leagueId != league.id) && Ecosystem.inRegion(w, it, league) && it.roster.size >= Catalogue.get(it.titleId).teamSize }
                        .sortedByDescending { it.elo }.take(cap).forEach { add(it.id, rule, "open qualifier entry") }
                }
                // Development circuits: a region's amateur clubs (strongest first), the best on amateur points, or every team of a kind.
                "amateur", "amateurpts", "kind" -> {
                    val league = Ecosystem.leagueOf(w, p[2])
                    val kind = if (p[0] == "kind") p[3] else "amateur"
                    val full = dev.uem.em.mgmt.Circuits.teamsOf(w, p[1], league, kind).filter { tm -> tm.roster.count { dev.uem.em.mgmt.Circuits.eligible(w, c, w.players[it]) == null && !w.players[it].retired } >= Catalogue.get(tm.titleId).teamSize }
                    val pts = if (p[0] == "amateurpts") dev.uem.em.mgmt.Circuits.amateurPoints(w, c.season, p[1]) else emptyMap()
                    if (p[0] == "amateurpts" && w.comps.any { it.season == c.season && it.titleId == p[1] && it.circuit == "amateur" && it.startDay < c.startDay && !it.done && it.entrants.firstOrNull()?.split(':')?.getOrNull(2) == p[2] }) return null
                    val ranked = full.sortedWith(compareByDescending<Team> { pts[it.id] ?: 0.0 }.thenByDescending { it.elo })
                    val cap = if (p[0] == "kind") Int.MAX_VALUE else p[3].toInt()
                    // (A club of yours always gets in: the last of the others makes room.)
                    val order = if (ranked.size <= cap) ranked else ranked.filter { w.isUserTeam(it.id) }.let { mine -> ranked.filter { it in mine || it in ranked.filter { x -> x !in mine }.take(cap - mine.size) } }
                    order.take(cap).forEach { tm -> add(tm.id, rule, when (p[0]) { "amateurpts" -> "amateur points"; "kind" -> "${kind} team of the region"; else -> "amateur club of the region" },
                        note = if (p[0] == "amateurpts") "${dev.uem.em.core.counted((pts[tm.id] ?: 0.0).toInt(), "point")}" else "") }
                }
                // A continent's Amateur Circuit: the community clubs of its countries that no league of the game covers.
                "country" -> {
                    val size = Catalogue.get(p[1]).teamSize
                    dev.uem.em.mgmt.Circuits.continentClubs(w, p[1], p[2]).filter { it.roster.count { pid -> dev.uem.em.mgmt.Circuits.eligible(w, c, w.players[pid]) == null && !w.players[pid].retired } >= size }
                        .sortedByDescending { it.elo }.forEach { add(it.id, rule, "community club of ${GameData.countryInText(dev.uem.em.mgmt.Amateur.home(w, it), "its country")}") }
                }
                // A division of a national amateur league you run a club in, and your continent's finals (see mgmt.Amateur).
                "amleague" -> for (id in dev.uem.em.mgmt.Amateur.field(w, p[1], p[2])) if (id >= 0) add(id, rule, "club of the division")
                "amfinals" -> for ((id, how) in dev.uem.em.mgmt.Amateur.finalists(w, p[1], c.season, p[2])) add(id, rule, how)
                // A country's open cup that a club of yours plays in: the clubs of its draw by seed (see mgmt.OpenCups).
                "opencup" -> for ((id, how) in dev.uem.em.mgmt.OpenCups.field(w, p[1], p[2], c.id)) add(id, rule, how)
                // The World Amateur Finals: the six Continental Amateur Finals' winners and runners-up (see mgmt.Amateur).
                "amworld" -> {
                    val ids = dev.uem.em.mgmt.Amateur.worldEntrants(w, p[1], c.season) ?: return null
                    for (id in ids) add(id, rule, "Continental Amateur Finals")
                }
                // The winner of an earlier international qualifies directly (LoL 2026: the MSI winner goes to Worlds).
                "msiwin" -> {
                    val src = w.comps[p[1].toInt()]
                    if (!src.done) return null
                    src.placements.firstOrNull()?.let { add(it, rule, "won ${src.short}", src.id, 0) }
                }
                // An extra place for one of the regions that did best at the mid-season event, filled on circuit points.
                "msiregion" -> {
                    val src = w.comps[p[1].toInt()]
                    if (!src.done) return null
                    val league = Season.msiRegions(w, src).getOrNull(p[2].toInt())?.let { w.leagues.getOrNull(it) } ?: continue
                    if (c.entrants.any { it.startsWith("circuit:${league.id}:") } || w.comps.any { it.season == c.season && it.defKey == c.defKey + ":playin" }) continue
                    val pts = circuitPoints(w, c.season, c.titleId)
                    league.teamIds.filter { !has(it) }.sortedWith(compareByDescending<Int> { pts[it] ?: 0.0 }.thenByDescending { w.teams[it].elo }).firstOrNull()
                        ?.let { add(it, rule, "extra ${league.short} seed (${dev.uem.em.core.ordinal(p[2].toInt() + 1)} best region at ${src.short})", note = "${(pts[it] ?: 0.0).toInt()} circuit points") }
                }
                // An extra place for the region (top league) of an earlier international's winner (LoL: First Stand, MSI),
                // filled from the league's own order when it has a rule here, else on circuit points.
                "winregion" -> {
                    val src = w.comps[p[1].toInt()]
                    if (!src.done) return null
                    val league = Season.winnerLeague(w, src)?.let { w.leagues.getOrNull(it) } ?: continue
                    if (c.entrants.any { it.startsWith("circuit:${league.id}:") } || w.comps.any { it.season == c.season && it.defKey == c.defKey + ":playin" }) continue
                    val pts = circuitPoints(w, c.season, c.titleId)
                    league.teamIds.filter { !has(it) }.sortedWith(compareByDescending<Int> { pts[it] ?: 0.0 }.thenByDescending { w.teams[it].elo }).firstOrNull()
                        ?.let { add(it, rule, "extra ${league.short} seed (${src.short} winner's region)", note = "${(pts[it] ?: 0.0).toInt()} circuit points") }
                }
                // Older saves: an extra place for the league of an earlier international's runner-up, filled on circuit points.
                "msiseed" -> {
                    val src = w.comps[p[1].toInt()]
                    if (!src.done) return null
                    val runner = src.placements.getOrNull(1) ?: continue
                    val league = w.leagues.getOrNull(w.teams[runner].leagueId) ?: continue
                    // The league's own rule already counted this seed (its playoff order fills it), or the play-in's does.
                    if (c.entrants.any { it.startsWith("circuit:${league.id}:") } || w.comps.any { it.season == c.season && it.defKey == c.defKey + ":playin" }) continue
                    val pts = circuitPoints(w, c.season, c.titleId)
                    league.teamIds.filter { !has(it) }.sortedWith(compareByDescending<Int> { pts[it] ?: 0.0 }.thenByDescending { w.teams[it].elo }).firstOrNull()
                        ?.let { add(it, rule, "extra ${league.short} seed (${src.short} runner-up region)", note = "${(pts[it] ?: 0.0).toInt()} circuit points") }
                }
            }
        }
        if (restShort > 0) {
            // The event keeps its size: the best remaining teams of the other leagues on circuit points.
            val pts = circuitPoints(w, c.season, c.titleId)
            val rule = c.entrants.first { it.startsWith("rest:") }
            for (t in restPool.distinct().sortedWith(compareByDescending<Int> { pts[it] ?: 0.0 }.thenByDescending { w.teams[it].elo })) {
                if (restShort <= 0) break
                if (has(t)) continue
                if (add(t, rule, "circuit points (a place ${restShortOf.joinToString("/")} could not fill)", note = "${dev.uem.em.core.counted((pts[t] ?: 0.0).toInt(), "point")} in ${w.leagues.getOrNull(w.teams[t].leagueId)?.short ?: ""}")) restShort--
            }
        }
        if (c.tier == CompTier.INTERNATIONAL || c.tier == CompTier.WORLDS) {
            // Seeding by strength; the ledger keeps the order it was earned in.
            val order = ids.sortedByDescending { w.teams[it].elo }
            return out.filter { it.status != "in" } + order.map { id -> out.first { it.teamId == id && it.status == "in" } }
        }
        return out
    }

    /**
     * A league's world-championship qualifiers in seed order ([rule] = "circuit:<league>:<places>[:from:count:mode]"),
     * or null while a source is still running. Places come from the last split's playoffs (upsets count): one place
     * the champion, two the finalists; with three or more, all but one by playoff placement (the finalists, then the
     * third-place match winner, the semi-finalists, the fifth-place match winner...) and the last through the league's
     * regional finals (on circuit points when it plays none); in "points" mode the playoff places go to the best on
     * circuit points instead. A
     * place taken by a team qualified another way (the MSI winner) passes down; the region of the MSI runner-up
     * counts its extra seed in the total.
     */
    internal fun leagueOrder(w: World, main: Competition, league: League, rule: String, directOnly: Boolean = false): List<QualEntry>? {
        val p = rule.split(':')
        val splits = w.comps.filter { it.season == main.season && it.leagueId == league.id }
        if (splits.any { !it.done }) return null
        val taken = HashSet<Int>()
        // The Wildcard Championship takes the clubs that are not at the world championship by another way in (an open qualifier, an invitation).
        if (Wildcard.isIt(main)) {
            val big = w.comps.filter { it.season == main.season && (it.defKey == "${main.titleId}:worlds" || it.defKey == "${main.titleId}:worlds:playin") }
            if (big.any { it.status == 0 }) return null
            for (b in big) taken.addAll(b.teamIds)
        } else if (w.comps.any { it.season == main.season && it.titleId == main.titleId && it.tier == CompTier.INTERNATIONAL && !it.done && it.startDay < main.startDay && !Wildcard.isIt(it) && !Season.isEncQualifier(it) && it.promoLeague < 0 && !it.defKey.startsWith(main.defKey + ":") }) return null
        val pts = circuitPoints(w, main.season, main.titleId)
        val last = splits.maxByOrNull { it.split }
        main.entrants.firstOrNull { it.startsWith("msiwin:") }?.let { r -> val src = w.comps[r.split(':')[1].toInt()]; if (!src.done) return null; src.placements.firstOrNull()?.let { taken.add(it) } }
        val extra = Season.bonusLeagues(w, main).count { it == league.id }
        val places = p[2].toInt() + extra
        val byPoints = p.getOrNull(5) == "points"
        val direct = Formats.direct(places)
        val label = Formats.directShort(direct)
        // Seeds a league has only through its region's mid-season result: the playoff places beyond the base number's
        // direct ones, or the regional finals / points places beyond the base number's.
        val baseP = p[2].toInt()
        val dBase = Formats.direct(baseP)
        // The events that gave this league its extra seeds (First Stand, MSI; older saves: MSI).
        val bonusFrom = main.entrants.filter { it.startsWith("winregion:") || it.startsWith("msiregion:") || it.startsWith("msiseed:") }
            .mapNotNull { r -> w.comps.getOrNull(r.split(':')[1].toIntOrNull() ?: -1) }.distinct()
            .filter { src -> Season.bonusLeagues(w, main, src.id).contains(league.id) }.joinToString(" and ") { it.short }.ifEmpty { "the mid-season event" }
        fun tag(k: Int, directPart: Boolean) = if (extra > 0 && (if (directPart) k >= dBase else k - direct >= baseP - dBase)) " · extra seed from $bonusFrom" else ""
        val out = ArrayList<QualEntry>()
        fun inOut(id: Int) = out.any { it.teamId == id }
        val pointsOrder = league.teamIds.filter { w.teams[it].parentId < 0 }.sortedWith(compareByDescending<Int> { pts[it] ?: 0.0 }.thenByDescending { w.teams[it].elo })
        var passed = ""
        // "season": the last split's regular-season standings decide instead of its playoffs.
        val bySeason = p.getOrNull(5) == "season"
        if (!byPoints) {
            val src = if (bySeason) last?.stages?.firstOrNull()?.let { Stages.placements(w, it) } else last?.placements
            val order = src?.withIndex()?.filter { (_, it) -> w.teams[it].leagueId == league.id && w.teams[it].parentId < 0 }.orEmpty()
            for ((i, tid) in order) {
                if (out.size >= direct) break
                if (tid in taken) { passed = "${w.teams[tid].short} already qualified — place passed down"; continue }
                if (!w.teams[tid].active) continue
                val what = if (bySeason) "${dev.uem.em.core.ordinal(i + 1)} in the ${league.short} regular season" else if (i == 0) "${league.short} champion" else if (i == 1) "${league.short} finalist" else "${league.short} ${dev.uem.em.core.ordinal(i + 1)} in the playoffs"
                out.add(QualEntry(tid, rule, last!!.id, i, "$what (last split) · $label" + tag(out.size, true), passed, "in", w.day)); passed = ""
            }
        } else for ((i, tid) in pointsOrder.withIndex()) {
            if (out.size >= direct) break
            if (tid in taken) { passed = "${w.teams[tid].short} already qualified — place passed down"; continue }
            if (!w.teams[tid].active) continue
            out.add(QualEntry(tid, rule, -1, -1, "${dev.uem.em.core.ordinal(i + 1)} on circuit points in ${league.short}" + tag(out.size, true), "${dev.uem.em.core.counted((pts[tid] ?: 0.0).toInt(), "point")}" + if (passed.isNotEmpty()) " — $passed" else "", "in", w.day)); passed = ""
        }
        if (directOnly) return out
        val rf = w.comps.firstOrNull { it.season == main.season && it.defKey == "${main.titleId}:rf:L${league.id}" && !it.name.endsWith("(cancelled)") }
        if (rf != null && out.size < places) {
            if (!rf.done) return null
            for ((i, tid) in rf.placements.withIndex()) {
                if (out.size >= places) break
                if (tid in taken || inOut(tid) || !w.teams[tid].active || w.teams[tid].parentId >= 0) continue
                out.add(QualEntry(tid, rule, rf.id, i, (if (i == 0) "won ${rf.short}" else "${dev.uem.em.core.ordinal(i + 1)} in ${rf.short}") + tag(out.size, false), "", "in", w.day))
            }
        }
        for (tid in pointsOrder) {
            if (out.size >= places) break
            if (tid in taken || inOut(tid) || !w.teams[tid].active || w.teams[tid].parentId >= 0) continue
            out.add(QualEntry(tid, rule, -1, -1, "circuit points" + tag(out.size, false), "${dev.uem.em.core.counted((pts[tid] ?: 0.0).toInt(), "point")} in ${league.short}", "in", w.day))
        }
        return out
    }

    fun startDue(w: World, day: Int) = startParts(w, day).runAll()

    /** [startDue] in parts (see [Pace]): the events one after another, a pause wherever a part has taken its share. */
    fun startParts(w: World, day: Int): Sequence<Unit> = sequence {
        val pace = Pace()
        val january = Dates.month(day) == 1
        for (i in w.comps.indices) {
            val c = w.comps[i]
            // The winter window is open until the day before the first match: the lists made three days earlier are made again.
            if (january && c.status == 1 && c.current == 0 && c.startDay <= day && c.stages.firstOrNull()?.fixtureIds?.minOfOrNull { w.fixtures[it].day } == day) dev.uem.em.mgmt.Supporters.register(w, c)
            if (c.status != 0 || c.startDay > day + 3) continue
            if (pace.due()) { yield(Unit); pace.go() }
            val entries = entrants(w, c) ?: continue
            // The ledger is written once, when the edition starts (declined invitations recorded earlier stay).
            c.entries.addAll(entries)
            val teams = entries.filter { it.status == "in" }.map { it.teamId }
            if (teams.size < 2) {
                c.status = 2
                c.placements = teams.toMutableList()
                continue
            }
            c.teamIds = teams.toMutableList()
            c.status = 1
            dev.uem.em.mgmt.Supporters.register(w, c)
            c.current = 0
            Hosts.arrive(w,c)
            dev.uem.em.mgmt.Expectations.preview(w,c)
            Stages.start(w, c, 0, teams)
            settle(w, c, 0)
        }
    }

    /**
     * A stage with nothing to play (a group of one, a bracket of byes) is complete as soon as it starts; without this
     * it would wait for a series that never comes (seen with an amateur championship of two clubs in two groups).
     */
    fun settle(w: World, c: Competition, si: Int) {
        var i = si
        var guard = 0
        while (guard++ < c.stages.size + 1) {
            val stage = c.stages.getOrNull(i) ?: return
            if (stage.status != 1 || stage.fixtureIds.any { !w.fixtures[it].done } || !Stages.stageDone(w, c, i)) return
            stage.status = 2
            stage.placements = dev.uem.em.model.IntList.of(Stages.placements(w, stage))
            val next = c.stages.getOrNull(i + 1)
            if (next == null) { finish(w, c); return }
            val n = if (stage.type == StageType.GROUPS) stage.advance * maxOf(1, stage.groups) else if (stage.advance > 0) stage.advance else stage.placements.size
            c.current = i + 1
            Stages.start(w, c, i + 1, Stages.advancing(w, stage, next, n))
            i++
        }
    }

    /** After a series: standings / bracket, then the next stage or the final placements. */
    fun onFixtureDone(w: World, f: Fixture) {
        val c = w.comps[f.compId]
        Stages.apply(w, c, f)
        if (c.circuit.isNotEmpty()) { dev.uem.em.mgmt.Amateur.onSeries(w, c, f); dev.uem.em.mgmt.OpenCups.onSeries(w, c, f) }
        val stage = c.stages[f.stageIdx]
        if (stage.status != 1) return
        if (!Stages.stageDone(w, c, f.stageIdx)) return
        stage.status = 2
        stage.placements = dev.uem.em.model.IntList.of(Stages.placements(w, stage))
        // The stage's MVP, kept (position-fair; see mvpFrom).
        if (c.stages.size >= 2) c.stageRows(f.stageIdx).takeIf { it.isNotEmpty() }?.let { stage.mvp = mvpFrom(w, it, stage.placements, fair = true, titleId = c.titleId) }
        val next = c.stages.getOrNull(f.stageIdx + 1)
        if (next != null) {
            val n = if (stage.type == StageType.GROUPS) stage.advance * maxOf(1, stage.groups) else if (stage.advance > 0) stage.advance else stage.placements.size
            c.current = f.stageIdx + 1
            Stages.start(w, c, f.stageIdx + 1, Stages.advancing(w, stage, next, n))
            settle(w, c, f.stageIdx + 1)
            return
        }
        finish(w, c)
    }

    /**
     * Competition MVP, as event awards go: a player of a team that went deep (the top four of the final
     * standings, the top two in events with few teams), who played most of their team's games, by average
     * rating with a bonus for the placing — never a player whose team went out early.
     */
    fun mvpOf(w: World, c: Competition): Int = mvpFrom(w, c.pstats, c.placements, fair = true, titleId = c.titleId)

    /**
     * A stage's MVP (once the stage is over): the best rating per game among regular players of the teams that went
     * deepest in that stage, as for the competition MVP. -1 when the stage has no stats (older saves) or is not over.
     * Kept when the stage ends; stages that ended before stage MVPs were kept are chosen again by the rule of the
     * time (the raw best average), so an existing career's history does not change.
     */
    fun stageMvp(w: World, c: Competition, si: Int): Int {
        if (si >= c.stages.size || !(c.done || c.current > si)) return -1
        c.stages[si].mvp.takeIf { it != -2 }?.let { return it }
        val rows = c.stageRows(si)
        if (rows.isEmpty()) return -1
        return mvpFrom(w, rows, Stages.placements(w, c.stages[si]), fair = false)
    }

    /**
     * [fair]: each candidate measured against the regulars of their own position (FairAward), so supports and junglers
     * (whose averages run higher over many games) no longer take most event MVPs, with the game's running correction
     * by position ([titleId]; the award is tallied, so only where it is given); false: the raw best average, the rule
     * for stages that ended before (their MVPs are not kept and are chosen again when shown).
     */
    private fun mvpFrom(w: World, stats: Map<Int, dev.uem.em.model.CompStats>, order: List<Int>, fair: Boolean, titleId: String? = null): Int {
        if (stats.isEmpty()) return -1
        val deep = if (order.size >= 6) 4 else 2
        val rank = HashMap<Int, Int>().also { m -> order.forEachIndexed { i, t -> m.putIfAbsent(t, i) } }
        val teamGp = HashMap<Int, Int>().also { m -> for (st in stats.values) m[st.teamId] = maxOf(m[st.teamId] ?: 0, st.gp) }
        fun bonus(r: Int) = when (r) { 0 -> 0.12; 1 -> 0.07; 2, 3 -> 0.03; else -> 0.0 }
        fun regular(st: dev.uem.em.model.CompStats) = st.gp > 0 && st.gp * 10 >= (teamGp[st.teamId] ?: 0) * 6
        val pool = stats.entries.filter { (_, st) -> regular(st) && (rank[st.teamId] ?: 99) < deep }
            .ifEmpty { stats.entries.filter { it.value.gp > 0 && (rank[it.value.teamId] ?: 99) < deep } }
            .ifEmpty { stats.entries.filter { it.value.gp > 0 } }
        if (!fair) return pool.maxByOrNull { (_, st) -> st.r / st.gp + bonus(rank[st.teamId] ?: 99) }?.key ?: -1
        fun cand(pid: Int, st: dev.uem.em.model.CompStats, withBonus: Boolean) =
            FairAward.Cand(pid, w.players.getOrNull(pid)?.mainRole, st.r / st.gp, if (withBonus) bonus(rank[st.teamId] ?: 99) else 0.0)
        // Each position's standard comes from every regular of the event (all teams), not only the deep runs.
        val ref = stats.entries.filter { regular(it.value) }.map { (pid, st) -> cand(pid, st, false) }
        return FairAward.pick(pool.map { (pid, st) -> cand(pid, st, true) }, ref, w, titleId)
    }

    fun finish(w: World, c: Competition) {
        if (c.done) return
        val order = ArrayList<Int>()
        for (i in c.stages.indices.reversed()) for (t in c.stages[i].placements) if (t !in order) order.add(t)
        for (t in c.teamIds) if (t !in order) order.add(t)
        // A farewell match has a result, but no champion: no title, no award, no prize money (mgmt.Farewells).
        if (dev.uem.em.mgmt.Farewells.isMatch(c)) { c.status = 2; dev.uem.em.mgmt.Farewells.onFinished(w, c); c.packStats(); return }
        c.placements = order
        c.status = 2
        dev.uem.em.mgmt.Expectations.review(w,c)
        if (w.pickems.isNotEmpty()) dev.uem.em.mgmt.Pickem.settle(w, c)
        order.firstOrNull()?.let { champ ->
            w.teams[champ].trophies.add(Trophy(dev.uem.em.mgmt.OpenCups.yearOf(w, c) ?: c.season, c.id, c.name))
            dev.uem.em.mgmt.Milestones.crowned(w, c, champ)
            // Performance bonuses in the champions' contracts (qualifiers and other challenger events do not count).
            if (c.tier != CompTier.CHALLENGER) dev.uem.em.mgmt.Clauses.onTrophy(w, w.teams[champ], c.name)
            if (c.tier != CompTier.CHALLENGER) w.news.add(dev.uem.em.model.News(w.day, "${w.teams[champ].name} win ${c.name}", "${w.teams[champ].name} are champions of ${c.name}.", listOf(champ)))
        }
        c.mvp = mvpOf(w, c)
        dev.uem.em.mgmt.SplitAwards.give(w, c)
        dev.uem.em.mgmt.SplitAwards.giveEvent(w, c)
        dev.uem.em.mgmt.Economy.onCompetitionFinished(w, c)
        if (c.name.startsWith(Season.EWC)) Season.ewcClubPayout(w, c.season)
        dev.uem.em.mgmt.Career.onCompetitionFinished(w, c)
        dev.uem.em.mgmt.Extras.onCompetitionFinished(w, c)
        dev.uem.em.mgmt.Supporters.onCompetitionFinished(w, c)
        dev.uem.em.mgmt.ChampionshipSkins.launch(w, c)
        if (c.circuit.isNotEmpty()) { dev.uem.em.mgmt.Amateur.onFinished(w, c); dev.uem.em.mgmt.OpenCups.onFinished(w, c) }
        if (c.customId >= 0) dev.uem.em.mgmt.OwnCups.onFinished(w, c)
        Season.afterFinish(w, c)
        // The event's player stats are final: packed into arrays (a long career keeps thousands of them in memory).
        c.packStats()
    }
}
