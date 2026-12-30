package dev.uem.em.mgmt

import dev.uem.em.comp.Season
import dev.uem.em.core.Rng
import dev.uem.em.core.clamp
import dev.uem.em.core.formatMoney
import dev.uem.em.core.whose
import dev.uem.em.data.GameData
import dev.uem.em.gen.GenCtx
import dev.uem.em.gen.PastTeams
import dev.uem.em.model.AmScene
import dev.uem.em.model.League
import dev.uem.em.model.Message
import dev.uem.em.model.NewTeam
import dev.uem.em.model.News
import dev.uem.em.model.Org
import dev.uem.em.model.Team
import dev.uem.em.model.World
import dev.uem.em.titles.Catalogue
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Organisations that go into another game (the owner, 30 Dec 2026: "make the organizations that do not have a team for either of the games to create a
 * team for the game once they have the financial power or want to expand").
 *
 * On 1 January, between two seasons, professional organisations with money to spare look at the games they have no team in. Who goes is a draw. The
 * richer and better known an organisation is, the fewer games it runs, the more people at home follow the game and the bolder its strategy, the likelier;
 * one that had a team in the game before likes to come back. There are three ways in:
 *
 * * [Way.CLUB]: a small club of a league sells its place, with players, staff and second team ([PastPlaces.giveOver]). A made-up one closes and keeps its
 *   page; a real one sells only in trouble or after two seasons at the bottom, and plays on in the amateur leagues.
 * * [Way.PLACE]: a second league with fewer than [SMALL] clubs takes one more, whose first players come from the market ([squads]).
 * * [Way.AMATEUR]: the cheap one, a team of unsigned players in the amateur league at home that has to win its way up. Whoever is still down there after
 *   [PATIENCE] days may buy a place instead.
 *
 * An organisation that is strong or popular can also have a second team in a game it plays, in another country ([Abroad]); one to four do so in a winter.
 *
 * Nobody goes who could not pay half a year of the new wages on top of half a year of today's costs. Your own organisation decides for itself ([plan]):
 * what you arranged happens on 1 January, before the others choose. A game's first season stays as it is, like every roster.
 */
object Expansion {
    enum class Way(val label: String) { CLUB("Take over a club"), PLACE("New place in a league"), AMATEUR("Start in the amateur league") }

    /** One way into a game: [cost] is paid once, [wages] is what the players cost a year (0: nobody is under contract). */
    class Offer(val titleId: String, val way: Way, val league: League?, val club: Team?, val country: String, val cost: Double, val wages: Double)

    /** A second league with fewer clubs has room for one more. */
    const val SMALL = 8
    /** How many organisations go in a winter, over seven games; at most [PER_GAME] into one, and one place a league. */
    const val FEWEST = 9
    const val MOST = 16
    const val PER_GAME = 3
    private const val PATIENCE = 700

    internal fun senior(t: Team) = t.active && t.parentId < 0 && t.kind.isEmpty() && t.nationalOf.isEmpty() && t.leagueId >= 0
    private fun teams(w: World, o: Org) = o.teams.map { w.teams[it] }.filter { it.active && it.parentId < 0 && it.nationalOf.isEmpty() }

    /** Whether the organisation has no team of its own in the game now (professional or amateur). */
    fun free(w: World, o: Org, titleId: String): Boolean = teams(w, o).none { it.titleId == titleId }

    /** A team the organisation had in the game once (in one [country], if given) and that nobody runs now, the best known. */
    fun former(w: World, o: Org, titleId: String, country: String? = null): Team? =
        o.teams.map { w.teams[it] }.filter { it.titleId == titleId && PastTeams.asleep(it) && (country == null || it.country == country) }.maxByOrNull { (PastTeams.find(it)?.fame ?: 0) * 100 + it.history.size }

    /** The countries an organisation is at home in: its own, and where its professional teams play. */
    fun homes(w: World, o: Org): List<String> =
        (listOf(o.country) + teams(w, o).filter { senior(it) }.mapNotNull { Naturalise.clubCountry(w, it) }).filter { it in GameData.countries }.distinct()

    /** What every look at the market needs, once: the clubs you follow (they are not sold) and the organisations that own others. */
    internal class Scene(w: World) {
        val keep = PastPlaces.chosen(w)
        val owners = w.orgs.mapNotNullTo(HashSet()) { o -> o.ownerOrg.takeIf { it >= 0 } }
    }

    /**
     * Whether a club would sell its place to this organisation: one with nothing but this team and less known than the buyer. A made-up club does, a real
     * one only when its money runs out or after two seasons in which it lost two series for each it won.
     */
    internal fun sells(w: World, t: Team, to: Org, x: Scene): Boolean {
        val s = w.orgs[t.orgId]
        // A team its organisation gives up at the end of the year is for sale, whoever asks.
        if (senior(t) && s.id != to.id && Exits.leaving(w, t.id)) return true
        if (!senior(t) || s.id == to.id || s.id == w.userOrg || s.id in x.owners || s.ownerOrg >= 0 || s.rep >= to.rep || s.teams.count { senior(w.teams[it]) } > 1) return false
        // (Whoever has only just come up plays a season there first.)
        if (t.history.none { it.leagueId == t.leagueId && it.compId < 0 }) return false
        if (PastPlaces.madeUp(w, t, x.keep)) return true
        return t.real && t.id !in x.keep && s.rep < to.rep * .7 && (s.distress > 0 || t.history.takeLast(2).let { h -> h.size == 2 && h.all { it.leagueId == t.leagueId && it.w * 2 < it.l } })
    }

    internal fun tidy(x: Double) = (x / 10_000).roundToInt() * 10_000.0

    /** What a club asks for its place: the game's worth in the region, more in a top league, for a strong side and for titles. */
    internal fun price(w: World, t: Team, l: League, mean: Double) =
        tidy(Economy.divisionValue(w, t) * (if (l.tier == 1) 2.5 else 1.0) * clamp(1 + (t.elo - mean) / 500, .75, 1.6) * (1 + .1 * min(3, t.trophies.size)))

    /** What a buyer pays: the [price], less for a team that has to go now. */
    internal fun asks(w: World, t: Team, l: League, mean: Double) = price(w, t, l, mean).let { if (Exits.leaving(w, t.id)) tidy(it * Exits.CHEAPER) else it }

    /** Every way into a game the organisation has no team in, whatever it costs. */
    fun offers(w: World, o: Org, titleId: String): List<Offer> = if (free(w, o, titleId)) ways(w, o, titleId, Scene(w)) else emptyList()

    private fun ways(w: World, o: Org, titleId: String, scene: Scene, homes: List<String> = homes(w, o)): List<Offer> {
        val out = ArrayList<Offer>()
        for (l in w.leagues) {
            if (l.titleId != titleId || l.until != 0 || l.academy) continue
            val cc = homes.firstOrNull { PastPlaces.fits(l, it) } ?: continue
            val clubs = l.teamIds.map { w.teams[it] }
            if (clubs.isEmpty()) continue
            val mean = clubs.sumOf { it.elo } / clubs.size
            for (t in clubs) if (sells(w, t, o, scene)) out.add(Offer(titleId, Way.CLUB, l, t, cc, asks(w, t, l, mean), Economy.wages(w, t)))
            if (l.tier == 2 && clubs.size < SMALL) out.add(Offer(titleId, Way.PLACE, l, null, cc, place(l), clubs.map { Economy.wages(w, it) }.sorted()[clubs.size / 2]))
        }
        homes.firstOrNull { cc -> Amateur.scene(w, titleId, cc).let { it >= 0 && w.amScenes[it].status == AmScene.AMATEUR } }
            ?.let { cc -> out.add(Offer(titleId, Way.AMATEUR, null, null, cc, amateurCost(titleId, cc), 0.0)) }
        return out
    }

    /** What a new place in a league costs, and a team in a country's amateur league. */
    internal fun place(l: League) = tidy(max(50_000.0, Economy.value(l.titleId, l.region) * .6))
    internal fun amateurCost(titleId: String, country: String) = tidy(max(30_000.0, Economy.value(titleId, GameData.regionOf(country)) * .1))

    /** How ready an organisation is for something new, as its strategy has it. */
    internal fun bold(o: Org) = when (o.strategy) { "brand" -> 1.5; "win-now" -> 1.35; "contender" -> 1.15; "moneyball" -> .9; "development" -> .8; "patient" -> .6; else -> 1.0 }

    // ------------------------------------------------------------------ the winter

    internal class Able(val o: Org, val spare: Double, val games: Int, val homes: List<String>)

    private fun able(w: World, o: Org): Able? {
        if (o.id == w.userOrg || o.ownerOrg >= 0 || o.closedSeason > 0 || o.distress > 0 || o.balance < 400_000) return null
        val own = teams(w, o)
        if (own.none { senior(it) }) return null
        // One game at a time: whoever has just started somewhere builds that team first.
        if (own.any { it.foundedDay >= 0 && w.day - it.foundedDay < PATIENCE }) return null
        val b = Economy.monthly(w, o)
        val spare = o.balance - b.costs * 6
        if (spare < 200_000 || (b.income < b.costs && spare < b.costs * 24)) return null
        return Able(o, spare, own.distinctBy { it.titleId }.size, homes(w, o))
    }

    /** How much an organisation wants a team in the game, as a weight in the draw. */
    private fun wish(w: World, a: Able, titleId: String): Double {
        val o = a.o
        val fame = clamp(o.rep / 100, .05, 1.0)
        val home = a.homes.maxOfOrNull { Audience.index(w, titleId, it) * (.4 + .6 * Economy.pop(titleId, GameData.regionOf(it)) / 100) } ?: return 0.0
        val titles = teams(w, o).count { t -> t.trophies.any { it.season == w.season - 1 } }
        return fame.pow(3) * min(15.0, a.spare / 1e6).pow(.8) * home * bold(o) * (1 + .25 * min(2, titles)) * (if (former(w, o, titleId) != null) 1.8 else 1.0) / a.games.toDouble().pow(1.1)
    }

    /** The way an organisation takes: the best place it can afford, or the one that costs least, as its strategy has it. */
    private fun choose(w: World, a: Able, offers: List<Offer>, rng: Rng): Offer? {
        val (share, level, thrift) = when (a.o.strategy) {
            "win-now" -> Triple(.8, 1.6, .2); "brand" -> Triple(.75, 1.4, .3); "contender" -> Triple(.6, 1.1, .5)
            "moneyball" -> Triple(.5, .8, 1.0); "development" -> Triple(.5, .5, 1.1); "patient" -> Triple(.4, .5, 1.0); else -> Triple(.6, 1.0, .6)
        }
        val best = offers.maxOfOrNull { x -> x.league?.let { Season.leagueStrength(it) } ?: 0.0 }?.takeIf { it > 0 } ?: 1.0
        return offers.filter { it.cost + it.wages * .5 <= a.spare * share }.maxByOrNull { x ->
            val l = x.league
            val high = if (l == null) 0.0 else Season.leagueStrength(l) / best * (if (l.tier == 1) 1.0 else .55) + (if (x.club != null) .08 else 0.0)
            level * high + thrift * (1 - x.cost / a.spare) + rng.next() * .35
        }
    }

    /**
     * Who goes into another game this winter (yours first, as you arranged it), in parts so that the app answers in between. [seats]: the leagues'
     * numbers of clubs for the season ahead; a new place adds one (see [Circuits.rebalance]).
     */
    fun winterParts(w: World, seats: MutableMap<Int, Int>): Sequence<Unit> = sequence {
        if (Market.frozen(w)) return@sequence
        val rng = Rng.derive(w.seed, "new divisions", w.season)
        val go = Winter(w, seats, rng)
        yours(w, go)
        yield(Unit)
        val scene = Scene(w)
        val able = ArrayList<Able>()
        for (i in w.orgs.indices) { able(w, w.orgs[i])?.let { able.add(it) }; if (i % 300 == 299) yield(Unit) }
        // A place a league changes hands, and nobody buys twice.
        val leagues = HashSet<Int>(); val gone = HashSet<Int>()
        fun open(offers: List<Offer>) = offers.filter { x -> x.league == null || x.league.id !in leagues }
        fun take(a: Able, x: Offer, into: Team? = null) { x.league?.let { leagues.add(it.id) }; gone.add(a.o.id); tell(w, x, start(a.o, x, go, into), into) }
        val byOrg = able.associateBy { it.o.id }
        // Teams their organisations give up look for a new one, in a top league more often than not.
        for (m in Exits.open(w)) {
            val from = w.teams[m.teamId]
            val l = w.leagues.getOrNull(from.leagueId)?.takeIf { it.until == 0 && it.id !in leagues } ?: continue
            if (!rng.chance(if (l.tier == 1) .75 else .45)) continue
            val cost = asks(w, from, l, l.teamIds.sumOf { w.teams[it].elo } / l.teamIds.size); val wages = Economy.wages(w, from)
            val near = able.filter { a -> a.o.id !in gone && a.o.id != from.orgId && !Exits.leaves(w, a.o) && free(w, a.o, from.titleId) && cost + wages * .5 <= a.spare * .7 && a.homes.any { PastPlaces.fits(l, it) } }
                .map { it to wish(w, it, from.titleId) }.filter { it.second > 0 }
            if (near.isEmpty()) continue
            val a = rng.weighted(near) { it.second }.first
            take(a, Offer(from.titleId, Way.CLUB, l, from, a.homes.first { PastPlaces.fits(l, it) }, cost, wages))
            yield(Unit)
        }
        // Still in the amateur leagues after two seasons: some buy a place now.
        for (t in w.teams.toList()) {
            if (t.foundedDay < 0 || t.parentId >= 0 || !AmateurJobs.amateur(t) || w.day - t.foundedDay < PATIENCE) continue
            val a = byOrg[t.orgId] ?: continue
            if (a.o.id in gone || !rng.chance(.5)) continue
            take(a, choose(w, a, open(ways(w, a.o, t.titleId, scene, listOf(Amateur.home(w, t)))).filter { it.way == Way.CLUB }, rng) ?: continue, t)
            yield(Unit)
        }
        val wishes = ArrayList<Triple<Able, String, Double>>()
        for ((i, a) in able.withIndex()) {
            for (id in w.titles) if (free(w, a.o, id) && !Exits.left(w, a.o, id)) wishes.add(Triple(a, id, wish(w, a, id) * (if (Exits.wants(w, a.o) == id) 12.0 else 1.0)))
            if (i % 100 == 99) yield(Unit)
        }
        val aim = (rng.int(FEWEST, MOST) * w.titles.size / 7.0).roundToInt().coerceAtLeast(1)
        val per = HashMap<String, Int>()
        var n = 0; var tries = 0
        while (n < aim && wishes.isNotEmpty() && tries++ < aim * 8) {
            val pick = rng.weighted(wishes) { it.third }
            wishes.remove(pick)
            val (a, id) = pick
            if (a.o.id in gone || (per[id] ?: 0) >= PER_GAME) continue
            take(a, choose(w, a, open(ways(w, a.o, id, scene)), rng) ?: continue)
            per.merge(id, 1, Int::plus); n++
            yield(Unit)
        }
        // A second country in a game they play already: the strong and the popular.
        val scale = Abroad.Scale(w)
        val far = ArrayList<Triple<Able, String, Double>>()
        for ((i, a) in able.withIndex()) {
            if (a.o.id !in gone) for (id in w.titles) if (!free(w, a.o, id) && Abroad.reach(w, a.o, id, scale).ok) far.add(Triple(a, id, Abroad.wish(w, a, id)))
            if (i % 100 == 99) yield(Unit)
        }
        var more = (rng.int(Abroad.FEWEST_A_WINTER, Abroad.MOST_A_WINTER) * w.titles.size / 7.0).let { it.toInt() + if (rng.chance(it % 1)) 1 else 0 }
        tries = 0
        while (more > 0 && far.isNotEmpty() && tries++ < 16) {
            val pick = rng.weighted(far) { it.third }
            far.remove(pick)
            val (a, id) = pick
            if (a.o.id in gone) continue
            val ways = open(Abroad.offers(w, a.o, id, scene)).filter { it.cost + it.wages * .5 <= a.spare * .6 }
            val cc = Abroad.where(w, a.o, id, ways, rng) ?: continue
            take(a, choose(w, a, ways.filter { it.country == cc }, rng) ?: continue)
            more--
            yield(Unit)
        }
        if (go.moved.isNotEmpty()) PastPlaces.follow(w, go.moved)
    }

    /** What a winter's new teams share: the leagues' sizes, the clubs that sold (old to new) and the maker of new players. */
    private class Winter(val w: World, val seats: MutableMap<Int, Int>, val rng: Rng) {
        val moved = HashMap<Int, Int>()
        val makers by lazy { GenCtx(w, rng).also { c -> for (p in w.players) c.handles.add(p.handle.lowercase()) } }
    }

    /** The team starts: paid for, on a page of its own (a former team of the organisation: on the one it always had). */
    private fun start(o: Org, x: Offer, go: Winter, into: Team? = null): Team {
        val w = go.w; val rng = go.rng
        val t = Catalogue.get(x.titleId)
        val second = into == null && !free(w, o, x.titleId)
        val back = if (into == null) former(w, o, x.titleId, x.country.takeIf { second }) else null
        val region = x.league?.region ?: GameData.regionOf(x.country)
        val team = into ?: back ?: Team(w.teams.size, o.id, t.id, Abroad.name(w, o, t.id, x.country), Abroad.short(o, x.country), region,
            style = rng.pick(t.styles), aggression = rng.int(35, 70).toDouble(), chemistry = 50.0, metaAdapt = rng.int(60, 82).toDouble(), real = o.real, foundedDay = w.day)
            .also { w.teams.add(it); o.teams.add(it.id) }
        val since = (if (into != null) "It bought its place" else if (back != null) "${o.name} returned to the game" else "Started by ${o.name}") + " before the ${w.season} season"
        Economy.ledger(w, o, "ownership", -x.cost, "New ${t.short} team${if (second) ": ${team.name}" else ""}")
        val l = x.league
        when (x.way) {
            Way.CLUB -> {
                val from = x.club!!; val seller = w.orgs[from.orgId]
                val given = Exits.of(w, from.id)
                PastPlaces.giveOver(w, l!!, from, team)
                Economy.ledger(w, seller, "ownership", x.cost, if (given != null) "${t.short} team sold" else "Club sold")
                team.dataNote = "$since: it took over ${whose(from.name)} place in ${l.name}, with players and staff"
                if (given != null) Exits.sold(w, given, team, l, x.cost) else {
                    o.fans += seller.fans * .5
                    o.sponsors.addAll(seller.sponsors.filter { s -> o.sponsors.none { it.name == s.name } }); seller.sponsors.clear()
                    val sold = "It sold its place in ${l.name} to ${team.name} before the ${w.season} season"
                    if (from.real) {
                        Circuits.begin(w, go.makers, from, rng)
                        from.dataNote = "$sold and plays on in the amateur leagues"
                    } else {
                        from.dataNote = "Made-up club. $sold"
                        if (PastTeams.small(w, seller)) seller.closedSeason = w.season
                    }
                }
                go.moved[from.id] = team.id
            }
            Way.PLACE -> {
                Amateur.leaveFor(w, team)
                val mean = l!!.teamIds.map { w.teams[it].elo }.average()
                team.active = true; team.kind = ""; team.region = region; team.elo = mean - 45
                team.roster.clear(); team.lineup = ArrayList(); team.lineupSig = 0
                Season.moveTeam(w, team, l)
                go.seats[l.id] = (go.seats[l.id] ?: (l.teamIds.size - 1)) + 1
                team.dataNote = "$since, in a new place of ${l.name}; its first players came from the market"
            }
            Way.AMATEUR -> {
                team.region = region
                team.country = x.country
                Circuits.begin(w, go.makers, team, rng)
                team.dataNote = "$since, in the amateur league of ${GameData.countryInText(x.country)}"
            }
        }
        team.country = x.country
        w.orgMoves.add(OrgMove(w.season, w.day, o.id, team.id, t.id, false, l?.id ?: -1, x.country, x.way.ordinal, x.club?.id ?: -1, amount = x.cost))
        return team
    }

    /** New and returning teams without a player sign their first ones before the other clubs fill up (yours: [Market.coverUserRosters]). */
    fun squads(w: World, rng: Rng) {
        for (t in w.teams.toList()) {
            if (!senior(t) || t.roster.isNotEmpty() || w.isUserTeam(t.id) || (t.history.lastOrNull()?.season ?: 0) >= w.season - 1) continue
            val usual = w.leagues[t.leagueId].teamIds.filter { it != t.id }.map { Economy.wages(w, w.teams[it]) }.sorted().let { if (it.isEmpty()) 0.0 else it[it.size / 2] }
            Market.firstSquad(w, t, min(usual * 1.3, w.orgs[t.orgId].balance * .5), rng)
        }
    }

    private fun tell(w: World, x: Offer, team: Team, into: Team?) {
        val o = w.orgs[team.orgId]; val t = Catalogue.get(x.titleId); val l = x.league
        val last = PastTeams.find(team)?.to?.takeIf { it > 0 } ?: team.history.lastOrNull()?.season
        val back = into == null && team.foundedDay != w.day
        val others = teams(w, o).filter { it.id != team.id && it.titleId != t.id && it.kind.isEmpty() }.map { Catalogue.get(it.titleId).short }.distinct()
        // A second team in a game they play: where the others are.
        val sisters = if (into != null) emptyList() else Abroad.teams(w, o, t.id).filter { it.id != team.id }.map { GameData.countryInText(Amateur.home(w, it)) }.distinct()
        val how = when (x.way) {
            Way.CLUB -> "${team.name} take over ${whose(x.club!!.name)} place in ${l!!.name} for ${formatMoney(x.cost)}: the players and the staff stay, ${if (Exits.gone(w, x.club)) "${w.orgs[x.club.orgId].name} leave the game" else if (x.club.real) "${x.club.name} go on in the amateur leagues" else "the old club closes"}."
            Way.PLACE -> "${l!!.name} grows to ${l.teamIds.size} clubs and ${team.name} get the new place for ${formatMoney(x.cost)}. The first players come from free agents and transfers."
            Way.AMATEUR -> "${team.name} start from the bottom, with unsigned players in the amateur league of ${GameData.countryInText(x.country)}. The Amateur Championship is the way up."
        }
        val gaveUp = Exits.gaveUp(w, o)
        val why = when {
            gaveUp != null && gaveUp.want == t.id -> "They gave up their ${Catalogue.get(gaveUp.titleId).short} team for it."
            into != null -> "Two seasons in the amateur leagues were not enough to win a place."
            back && last != null -> "They last played the game ${if (sisters.isEmpty()) "" else "there "}in $last."
            teams(w, o).any { tm -> tm.id != team.id && tm.trophies.any { it.season == w.season - 1 } } -> "A title last season gave them the means."
            o.strategy == "brand" && sisters.isEmpty() -> "They want to be in the games their supporters follow."
            Audience.index(w, t.id, x.country) >= 1.12 -> "${t.short} is growing in ${GameData.countryInText(x.country)}."
            else -> ""
        }
        fun list(all: List<String>) = if (all.size == 1) all[0] else all.dropLast(1).joinToString(", ") + " and " + all.last()
        val beside = if (sisters.isNotEmpty()) "${o.name} also have a ${t.short} team in ${list(sisters)}." else if (others.isEmpty()) "" else "${o.name} also play ${list(others)}."
        val head = if (sisters.isNotEmpty()) "${o.name} start a ${listOf("second", "third", "fourth").getOrElse(Abroad.teams(w, o, t.id).size - 2) { "new" }} ${t.short} team, in ${GameData.countryInText(x.country)}" else if (into != null) "${o.name} buy their way up in ${t.short}" else if (back) "${o.name} return to ${t.short}" else "${o.name} enter ${t.short}"
        w.news.add(News(w.day, head, listOf(how, why, beside).filter { it.isNotEmpty() }.joinToString(" "), listOfNotNull(team.id, x.club?.id)))
        if (o.id != w.userOrg && l != null && l.teamIds.any { w.isUserTeam(it) })
            w.inbox.add(Message(w.day, l.short, "New in your league: ${team.name}", how))
    }

    // ------------------------------------------------------------------ your organisation

    /** Arrange a team for the next season; it is paid and starts on 1 January. The answer to show. */
    fun plan(w: World, o: Org, x: Offer): String {
        if (o.id != w.userOrg || !Roles.can(w, "expansion")) return "Your job does not include new teams."
        if (x.cost > o.balance) return "The organisation has ${formatMoney(o.balance)}: not enough for ${formatMoney(x.cost)}."
        if (!free(w, o, x.titleId)) Abroad.reach(w, o, x.titleId).let { if (!it.ok) return it.why }
        o.newTeam = NewTeam(x.titleId, x.way.ordinal, x.league?.id ?: -1, x.club?.id ?: -1, x.country, x.cost, w.day)
        return "Arranged: ${if (free(w, o, x.titleId)) Catalogue.get(x.titleId).name else Abroad.name(w, o, x.titleId, x.country)} from 1 January."
    }

    /** The offer behind an arrangement, as it stands today: null when it has gone (the club sold or left its league, the league filled up). */
    fun arranged(w: World, o: Org): Offer? {
        val n = o.newTeam ?: return null
        val open = if (free(w, o, n.titleId)) offers(w, o, n.titleId) else Abroad.offers(w, o, n.titleId).filter { it.country == n.country }
        return open.firstOrNull { it.way.ordinal == n.way && (it.club?.id ?: -1) == n.clubId && (it.club != null || (it.league?.id ?: -1) == n.leagueId) }
            ?.let { Offer(it.titleId, it.way, it.league, it.club, it.country, n.cost, it.wages) }
    }

    private fun yours(w: World, go: Winter) {
        val o = w.orgs.getOrNull(w.userOrg) ?: return
        val n = o.newTeam ?: return
        val x = arranged(w, o)
        o.newTeam = null
        val game = Catalogue.get(n.titleId).name
        if (x == null || x.cost > o.balance) {
            w.inbox.add(Message(w.day, "Board", "No $game team yet", if (x == null) "The place you arranged is not to be had any more. Nothing was paid; Club projects shows what is open for next year."
                else "The organisation could not pay ${formatMoney(x.cost)} on 1 January. Nothing was paid."))
            return
        }
        val second = !free(w, o, x.titleId)
        val team = start(o, x, go)
        tell(w, x, team, null)
        for (id in team.roster) w.scouting[id] = 100
        w.inbox.add(Message(w.day, "Board", "${if (second) team.name else "Your $game team"} start${if (second) "" else "s"}", when (x.way) {
            Way.CLUB -> "${team.name} play ${x.league!!.name} from this season, with ${whose(x.club!!.name)} players and staff. The transfer window is open: look at the contracts first."
            Way.PLACE -> "${team.name} have a place in ${x.league!!.name}. The coaching staff sign free agents for one season wherever the lineup has a gap; the transfer window is open."
            Way.AMATEUR -> "${team.name} play the amateur league of ${GameData.countryInText(x.country)} with unsigned players. Win the Amateur Championship to go up."
        }))
    }
}
