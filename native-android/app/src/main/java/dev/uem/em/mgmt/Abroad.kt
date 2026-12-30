package dev.uem.em.mgmt

import dev.uem.em.core.Rng
import dev.uem.em.core.clamp
import dev.uem.em.core.whose
import dev.uem.em.data.GameData
import dev.uem.em.model.AmScene
import dev.uem.em.model.CareerEntry
import dev.uem.em.model.CompTier
import dev.uem.em.model.League
import dev.uem.em.model.News
import dev.uem.em.model.Org
import dev.uem.em.model.Player
import dev.uem.em.model.Team
import dev.uem.em.model.Transfer
import dev.uem.em.model.World
import dev.uem.em.sim.Lineups
import dev.uem.em.titles.Catalogue
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * Several teams of one organisation in one game, each in a country of its own (the owner, 30 Dec 2026: "allow one org to create multiple teams for one game
 * only but for different regions/countries, if they are strong enough or popular enough … onic is Indonesian but their Philippines team is onic ph").
 *
 * Who may ([reach]): an organisation with a professional team in the game that is strong (a title of a top league or an international event in the last two
 * seasons, or one of the best tenth of the game's clubs) or popular (as many supporters as the best-known tenth of all organisations; a fixed number would
 * mean nothing after ten years). It stays at home where it always was; a team abroad has the country's letters behind its name ([name]).
 *
 * The ways in are those of a new game ([Expansion.Way]). Two rules keep the sport fair: one team a country, and never two in one pyramid (a top league and
 * every league below it), where they could play each other for a title, a promotion or their survival.
 *
 * Teams of one game may share their players: [move] sends somebody to a sister team without a fee while its window is open, and the other organisations look
 * at their squads once in every window ([share]).
 */
object Abroad {
    /** First teams of one organisation in one game at most. */
    const val MOST = 4
    /** How many organisations take the step in a winter, over seven games. */
    const val FEWEST_A_WINTER = 1
    const val MOST_A_WINTER = 4

    /** Whether one more team may be started, and the reason, or what is missing. */
    class Reach(val ok: Boolean, val why: String)

    /** What the strong and the popular are measured by, once for many looks. */
    class Scale(private val w: World) {
        private val elo = HashMap<String, Double>()
        /** The rating the best tenth of a game's clubs begins at. */
        fun best(titleId: String): Double = elo.getOrPut(titleId) { tenth(w.teams.filter { it.titleId == titleId && Expansion.senior(it) }.map { it.elo }) }
        /** The supporters the best-known tenth of the professional organisations begins at. */
        val fans: Double by lazy { tenth(w.orgs.filter { o -> o.closedSeason == 0 && o.teams.any { Expansion.senior(w.teams[it]) } }.map { it.fans }) }
        private fun tenth(all: List<Double>) = all.sortedDescending().let { if (it.isEmpty()) Double.MAX_VALUE else it[min(it.size / 10, it.size - 1)] }
    }

    private fun first(t: Team) = t.active && t.parentId < 0 && t.nationalOf.isEmpty()

    /** The organisation's first teams in a game, professional and amateur. */
    fun teams(w: World, o: Org, titleId: String): List<Team> = o.teams.map { w.teams[it] }.filter { it.titleId == titleId && first(it) }

    /** The newest title of a top league or an international event a team won in the last two seasons. */
    private fun title(w: World, all: List<Team>): String? =
        all.flatMap { it.trophies }.filter { x -> x.season >= w.season - 2 && w.comps.getOrNull(x.compId)?.let { c ->
            c.tier == CompTier.WORLDS || c.tier == CompTier.INTERNATIONAL || (c.tier == CompTier.LEAGUE && w.leagues.getOrNull(c.leagueId)?.tier == 1) } == true }
            .maxByOrNull { it.season * 100_000L + it.compId }?.name

    fun reach(w: World, o: Org, titleId: String, s: Scale = Scale(w)): Reach {
        val game = Catalogue.get(titleId).short
        val mine = teams(w, o, titleId); val pro = mine.filter { Expansion.senior(it) }
        if (pro.isEmpty()) return Reach(false, "It takes a professional $game team before a second one in another country.")
        if (mine.size >= MOST) return Reach(false, "${o.name} have ${mine.size} $game teams. More are not allowed.")
        title(w, pro)?.let { return Reach(true, "Strong enough: champions of $it.") }
        if (pro.any { it.elo >= s.best(titleId) }) return Reach(true, "Strong enough: among the best tenth of all $game clubs.")
        if (o.fans >= s.fans) return Reach(true, "Popular enough: ${count(o.fans)} supporters.")
        return Reach(false, "Not strong or popular enough yet. It takes a title of a top league or an international event in the last two seasons, a place among the best tenth of all " +
            "$game clubs, or ${count(s.fans)} supporters (now ${count(o.fans)}).")
    }

    private fun count(x: Double) = "%,d".format(java.util.Locale.US, x.toLong())

    /** The top league over a league (itself, when nothing is above it). */
    private fun root(w: World, l: League): Int {
        var x = l; var steps = 0
        while (x.upperId in w.leagues.indices && steps++ < 6) x = w.leagues[x.upperId]
        return x.id
    }

    /** The pyramids the organisation has a team in. */
    private fun pyramids(w: World, o: Org, titleId: String): Set<Int> =
        teams(w, o, titleId).mapNotNullTo(HashSet()) { t -> (w.leagues.getOrNull(t.leagueId) ?: Circuits.circuitOf(w, t))?.let { root(w, it) } }

    /** Every way to one more team in a game, each with the country it would be at home in, whatever it costs. */
    fun offers(w: World, o: Org, titleId: String): List<Expansion.Offer> = offers(w, o, titleId, Expansion.Scene(w))

    internal fun offers(w: World, o: Org, titleId: String, scene: Expansion.Scene): List<Expansion.Offer> {
        val no = pyramids(w, o, titleId)
        val here = teams(w, o, titleId).mapTo(HashSet()) { Amateur.home(w, it) }
        val scenes = w.amScenes.filter { it.titleId == titleId && it.country !in here }
        val out = ArrayList<Expansion.Offer>()
        for (l in w.leagues) {
            if (l.titleId != titleId || l.until != 0 || l.academy || l.teamIds.isEmpty() || root(w, l) in no) continue
            val clubs = l.teamIds.map { w.teams[it] }
            val mean = clubs.sumOf { it.elo } / clubs.size
            for (t in clubs) {
                val at = Amateur.home(w, t)
                if (at !in here && Expansion.sells(w, t, o, scene)) out.add(Expansion.Offer(titleId, Expansion.Way.CLUB, l, t, at, Expansion.price(w, t, l, mean), Economy.wages(w, t)))
            }
            if (l.tier == 2 && clubs.size < Expansion.SMALL) {
                val wages = clubs.map { Economy.wages(w, it) }.sorted()[clubs.size / 2]
                for (s in scenes) if (PastPlaces.fits(l, s.country)) out.add(Expansion.Offer(titleId, Expansion.Way.PLACE, l, null, s.country, Expansion.place(l), wages))
            }
        }
        for (s in scenes) {
            if (s.status != AmScene.AMATEUR) continue
            val top = Circuits.ownerLeague(w, titleId, GameData.regionOf(s.country), s.country)
            if (top == null || root(w, top) !in no) out.add(Expansion.Offer(titleId, Expansion.Way.AMATEUR, null, null, s.country, Expansion.amateurCost(titleId, s.country), 0.0))
        }
        return out
    }

    // ------------------------------------------------------------------ the name

    /** The letters of a country in a team's name. */
    fun letters(country: String): String = if (country == "GB") "UK" else country

    private fun home(o: Org, country: String) = country.isBlank() || country == o.country

    /** What an organisation's new team is called: the organisation's name, away from home with the country's letters behind it ("ONIC PH"). */
    fun name(w: World, o: Org, titleId: String, country: String): String {
        val plain = if (home(o, country)) o.name else "${o.name} ${letters(country)}"
        return if (w.teams.none { it.titleId == titleId && it.name.equals(plain, true) }) plain else "$plain ${Catalogue.get(titleId).short}"
    }

    fun short(o: Org, country: String): String = if (home(o, country)) o.short.take(6) else o.short.take(4) + letters(country)

    // ------------------------------------------------------------------ the others

    /** How much an organisation is drawn to one more team in a game it plays, as a weight in the draw. */
    internal fun wish(w: World, a: Expansion.Able, titleId: String): Double {
        val o = a.o; val mine = teams(w, o, titleId)
        val titles = mine.count { t -> t.trophies.any { it.season == w.season - 1 } }
        return clamp(o.rep / 100, .05, 1.0).pow(3) * min(15.0, a.spare / 1e6).pow(.8) * Expansion.bold(o) * (1 + .4 * min(2, titles)) / mine.size.toDouble().pow(1.5)
    }

    /** The country an organisation picks among those with a way in: where the game is big, in its own part of the world above all. */
    internal fun where(w: World, o: Org, titleId: String, offers: List<Expansion.Offer>, rng: Rng): String? {
        val near = GameData.regions[o.region]?.macro ?: GameData.regions[GameData.regionOf(o.country)]?.macro
        val moba = Catalogue.get(titleId).isMoba
        val list = offers.map { it.country }.distinct().mapNotNull { cc ->
            val c = GameData.countries[cc] ?: return@mapNotNull null
            val love = (if (moba) c.moba else c.shooter) / 100.0
            val x = Audience.index(w, titleId, cc) * love.pow(2) * max(c.weight, 0).toDouble().pow(.7) * Economy.pop(titleId, c.region) / 100 * (if (GameData.regions[c.region]?.macro == near) 1.0 else .3)
            if (x > 0) cc to x.pow(1.5) else null
        }
        return if (list.isEmpty()) null else rng.weighted(list) { it.second }.first
    }

    // ------------------------------------------------------------------ sister teams

    /** The other professional first teams of a player's organisation in their game. */
    fun sisters(w: World, p: Player): List<Team> {
        val from = w.teams.getOrNull(p.teamId)?.takeIf { it.orgId in w.orgs.indices } ?: return emptyList()
        return teams(w, w.orgs[from.orgId], p.titleId).filter { it.id != from.id && it.id != from.parentId && Expansion.senior(it) }
    }

    /** Why a player cannot go to a sister team now, or null. */
    private fun blocked(w: World, p: Player, from: Team, to: Team): String? {
        val size = Catalogue.get(from.titleId).teamSize
        return when {
            p.loanFrom >= 0 -> "${p.handle} is on loan."
            p.preContractTeam >= 0 -> "${p.handle} joins ${w.teams[p.preContractTeam].name} on 1 January."
            p.callUpFrom >= 0 -> "${p.handle} is only called up from the academy."
            !Market.inWindow(w, to) -> "${to.name}: ${Market.windowLabel(w, to).replaceFirstChar { it.lowercase() }}."
            from.parentId < 0 && from.roster.count { !w.players[it].retired } <= size -> "${from.name} would not have enough players."
            to.roster.size >= Deals.maxRoster(to.titleId) -> "${to.name} have a full roster."
            else -> Imports.blocks(w, to, p) ?: SalaryCap.blocks(w, to, p.salary)
        }
    }

    /** Sends a player to a sister team: no fee, the same contract. */
    fun move(w: World, p: Player, to: Team): Academies.Result {
        val from = w.teams.getOrNull(p.teamId) ?: return Academies.Result(false, "Free agents cannot be moved.")
        if (to !in sisters(w, p)) return Academies.Result(false, "${to.name} are not a team of the same organisation in this game.")
        blocked(w, p, from, to)?.let { return Academies.Result(false, it) }
        send(w, p, from, to)
        for (t in listOf(from, to)) { t.lineup = Lineups.auto(w, t); t.manualLineup = false }
        return Academies.Result(true, "${p.handle} moves from ${from.name} to ${to.name}.")
    }

    private fun send(w: World, p: Player, from: Team, to: Team) {
        from.roster.remove(p.id)
        from.lineup = from.lineup.map { if (it == p.id) -1 else it }.toMutableList()
        w.transfers.add(Transfer(w.day, w.season, p.id, from.id, to.id, 0.0, MOVED))
        p.teamId = to.id; p.joinedDay = w.day; p.listed = false
        Imports.onJoin(w, p, to)
        if (p.id !in to.roster) to.roster.add(p.id)
        p.career.add(CareerEntry(w.season, w.day, to.id, MOVED))
        Contracts.record(w, p, MOVED)
    }

    /** What careers and the list of transfers call such a move. */
    const val MOVED = "sister team"

    /**
     * Once in every window the other organisations look at their teams in one game together. Somebody who only sits on the bench of one and would clearly
     * play for the other goes there; and the team in the stronger league takes a star of the other for its own weaker starter. One move an organisation
     * and game.
     */
    fun share(w: World) {
        if (Market.frozen(w)) return
        for (o in w.orgs) {
            if (o.id == w.userOrg || o.teams.size < 2) continue
            for ((_, all) in o.teams.map { w.teams[it] }.filter { Expansion.senior(it) }.groupBy { it.titleId }) if (all.size > 1) share(w, o, all)
        }
    }

    private fun share(w: World, o: Org, all: List<Team>) {
        val order = Catalogue.get(all[0].titleId).lineup
        fun starter(t: Team, i: Int) = w.players.getOrNull(t.lineup.getOrNull(i) ?: -1)
        for (to in all.sortedBy { it.elo }) for (from in all) {
            if (from === to) continue
            for (i in order.indices) {
                val now = starter(to, i)?.ca ?: 0.0
                val p = from.roster.map { w.players[it] }.filter { it.mainRole == order[i] && it.id !in from.lineup && !it.retired && it.ca >= now + BENCH }.maxByOrNull { it.ca } ?: continue
                if (blocked(w, p, from, to) != null) continue
                send(w, p, from, to)
                for (t in listOf(from, to)) t.lineup = Lineups.auto(w, t)
                w.news.add(News(w.day, "${o.name} send ${p.handle} to ${to.name}", "${p.handle} sat on the bench of ${from.name} and plays for the sister team from now on. There is no fee, and the contract stays the same.", listOf(to.id, from.id)))
                return
            }
        }
        val best = all.maxBy { t -> w.leagues.getOrNull(t.leagueId)?.let { dev.uem.em.comp.Season.leagueStrength(it) * (if (it.tier == 1) 1.0 else .55) } ?: 0.0 }
        for (from in all) {
            if (from === best) continue
            for (i in order.indices) {
                val star = starter(from, i) ?: continue; val own = starter(best, i) ?: continue
                if (star.ca < own.ca + STAR || star.loanFrom >= 0 || own.loanFrom >= 0 || star.preContractTeam >= 0 || own.preContractTeam >= 0) continue
                if (!Market.inWindow(w, best) || !Market.inWindow(w, from)) continue
                if (Imports.blocks(w, best, star, listOf(own.id)) != null || Imports.blocks(w, from, own, listOf(star.id)) != null) continue
                if (SalaryCap.blocks(w, best, star.salary, own.salary) != null || SalaryCap.blocks(w, from, own.salary, star.salary) != null) continue
                send(w, star, from, best); send(w, own, best, from)
                for (t in listOf(from, best)) t.lineup = Lineups.auto(w, t)
                w.news.add(News(w.day, "${o.name} bring ${star.handle} to ${best.name}", "The best ${Catalogue.get(from.titleId).role(order[i]).who} of ${from.name} moves up to ${whose(best.name)} lineup, and ${own.handle} goes the other way.", listOf(best.id, from.id)))
                return
            }
        }
    }

    /** How much better than a team's starter somebody on a sister's bench has to be, and a star for whom the first team gives up its own starter. */
    private const val BENCH = 3.0
    private const val STAR = 5.0
}
