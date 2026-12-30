package dev.uem.em.mgmt

import dev.uem.em.core.Dates
import dev.uem.em.core.Rng
import dev.uem.em.core.clamp
import dev.uem.em.data.GameData
import dev.uem.em.model.CompTier
import dev.uem.em.model.Competition
import dev.uem.em.model.LedgerLine
import dev.uem.em.model.Message
import dev.uem.em.model.MonthFin
import dev.uem.em.model.Org
import dev.uem.em.model.Player
import dev.uem.em.model.Sponsor
import dev.uem.em.model.Staff
import dev.uem.em.model.Team
import dev.uem.em.model.World
import dev.uem.em.titles.Catalogue
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Money: salaries and market values (same formulas as the web version), monthly finances
 * (sponsorship, media, merchandise vs salaries, staff, facilities, operations), prize money, and
 * the ledger. Also staff (generation, salaries, their effect on teams).
 */
object Economy {
    fun pop(titleId: String, region: String): Double {
        val p = Catalogue.POPULARITY[titleId]!!
        p[region]?.let { return it.toDouble() }
        val members = GameData.expand(region)
        return if (members.isEmpty()) 40.0 else members.map { p[it] ?: 30 }.average()
    }

    fun refCA(titleId: String, region: String): Double = scene(titleId, region).refCA

    /**
     * A game's scene in a region: its popularity, the economy and the rating a normal salary goes with. They come from
     * fixed data only; working them out for every salary went through all countries each time (every player, every week).
     */
    private class Scene(val pop: Double, val economy: Double, val refCA: Double)
    private val scenes = java.util.concurrent.ConcurrentHashMap<String, java.util.concurrent.ConcurrentHashMap<String, Scene>>()

    private fun scene(titleId: String, region: String): Scene {
        val of = scenes[titleId] ?: scenes.getOrPut(titleId) { java.util.concurrent.ConcurrentHashMap() }
        return of[region] ?: run {
            val t = Catalogue.get(titleId)
            val cs = GameData.expand(region).flatMap { r -> GameData.countries.values.filter { it.region == r } }
            val scene = if (cs.isEmpty()) 40.0 else cs.sumOf { (if (t.isMoba) it.moba else it.shooter).toDouble() } / cs.size
            val pop = pop(titleId, region)
            Scene(pop, GameData.economy(region), 57 + 19 * ((0.6 * pop + 0.4 * scene) / 100)).also { of[region] = it }
        }
    }

    fun expectedSalary(p: Player, titleId: String = p.titleId, region: String): Double {
        val t = Catalogue.get(titleId)
        val s = scene(titleId, region)
        val econ = s.economy
        val caF = exp((p.ca - s.refCA - 1) / 12)
        val raw = t.baseSalary * (0.4 + 0.6 * s.pop / 100) * econ * caF * (0.9 + p.rep / 100 * 0.25) * (0.9 + p.pers[4] / 100.0 * 0.25)
        return (max(4000 * econ + 2000, raw) / 500).roundToInt() * 500.0
    }

    fun regionOfPlayer(w: World, p: Player) = if (p.teamId >= 0) w.teams[p.teamId].region else GameData.regionOf(p.nat)

    fun marketValue(w: World, p: Player): Double =
        if (p.retired) 0.0 else valueWith(w, p, regionOfPlayer(w, p), if (p.teamId >= 0) max(0, p.contractEnd - w.season) else -1)

    /** The value with [yearsLeft] seasons after this one left on a contract (-1: a free agent), at a club in [region]. */
    fun valueWith(w: World, p: Player, region: String, yearsLeft: Int): Double {
        val age = Dates.ageAt(p.birth, w.day)
        val sal = expectedSalary(p, region = region)
        val head = max(0.0, p.pa - p.ca)
        val youth = if (age <= 21) 1 + head / 12 else if (age <= 25) 1 + head / 25 else max(0.35, 1 - (age - 25) * 0.08)
        val contract = if (yearsLeft >= 0) 0.6 + minOf(1.4, (yearsLeft + 0.5) * 0.45) else 0.25
        return (sal * 1.4 * youth * contract / 1000).roundToInt() * 1000.0
    }

    fun staffSalary(s: Staff, region: String, role: String = s.role): Double {
        val base = Catalogue.BY_ID[s.titleId]?.baseSalary ?: 150000.0
        val q = if (role == s.role || s.attrs.size != Staffing.ATTRS.size) s.quality else Staffing.qualityOf(role, s.attrs)
        return (max(4000.0, base * 0.11 * (0.4 + GameData.economy(region) * 0.6) * exp((q - 55) / 15) * Staffing.def(role).wage * (0.85 + s.rep / 300)) / 500).roundToInt() * 500.0
    }

    fun ledger(w: World, org: Org, kind: String, amount: Double, note: String = "") {
        if (!amount.isFinite()) return
        org.balance += amount
        // The same few notes ("Fan event", a prize's name) are written for thousands of clubs: one text for all of them.
        org.ledger.add(LedgerLine(w.day, kind, amount.roundToInt().toDouble(), if (note.length <= 48) note.intern() else note))
        val max = if (org.id == w.userOrg) 300 else 30
        if (org.ledger.size > max + 20) org.ledger.subList(0, org.ledger.size - max).clear()
    }

    fun divisionValue(w: World, team: Team): Double {
        if (!team.active) return 0.0
        // (An amateur club is worth a small part of a professional team to sponsors and media.)
        return value(team.titleId, team.region) * (if (AmateurJobs.amateur(team)) AmateurJobs.SHARE else 1.0)
    }

    /** What a professional team of a game is worth a year in a region: wages usual in the game, how rich the region is and how many follow the game there. */
    fun value(titleId: String, region: String): Double {
        val t = Catalogue.get(titleId)
        return t.baseSalary * (t.teamSize + 2) * GameData.economy(region) * (0.4 + 0.6 * pop(titleId, region) / 100)
    }

    /** What a team's players earn a season: those under contract (an amateur club's players without one are not paid). */
    fun wages(w: World, team: Team) = team.roster.sumOf { val p = w.players[it]; if (p.teamId == team.id) p.salary else 0.0 }

    /** Wages of players and staff. */
    fun payroll(w: World, team: Team) = wages(w, team) + team.staffIds.sumOf { w.staff[it].salary }

    class Breakdown(val revenue: Map<String, Double>, val expenses: Map<String, Double>) {
        val income get() = revenue.values.sum()
        val costs get() = expenses.values.sum()
    }

    // Wages of the players each team has out on loan (it pays half). Worked out once a day instead of going through every
    // player for every team of every organisation each month (the month's books were a few percent of a season).
    private var loanWorld = java.lang.ref.WeakReference<World>(null); private var loanKey = ""; private var loanSums: Map<Int, Double> = emptyMap()
    @Synchronized private fun loanWages(w: World): Map<Int, Double> {
        val key = "${w.day}|${w.players.size}|${w.transfers.size}"
        if (loanWorld.get() !== w || loanKey != key) {
            val m = HashMap<Int, Double>(); for (p in w.players) if (p.loanFrom >= 0) m.merge(p.loanFrom, p.salary, Double::plus)
            loanWorld = java.lang.ref.WeakReference(w); loanKey = key; loanSums = m
        }
        return loanSums
    }

    /** Sponsor expiry used by both Finances and the read-only transfer scenarios. */
    fun forecastNet(w: World, org: Org, net: Double, months: Int): Double {
        val season = w.season + (Dates.month(w.day) - 1 + months) / 12
        return net - org.sponsors.filter { it.untilSeason < season }.sumOf { it.perMonth }
    }

    /** What the media pay for one team in a month. */
    internal fun media(w: World, org: Org, team: Team) = divisionValue(w, team) * 0.75 * (0.5 + org.rep / 100) / 12 * Audience.team(w,team)
    /** What one team costs in a month beside the wages. */
    internal fun running(w: World, team: Team) = divisionValue(w, team) * 0.06 / 12 + (if (AmateurJobs.amateur(team)) 150 else 1500) * (0.4 + GameData.economy(team.region))

    fun monthly(w: World, org: Org): Breakdown {
        val econ = GameData.economy(org.region)
        var media = 0.0
        var salaries = 0.0
        var staff = 0.0
        var ops = 0.0
        for (tid in org.teams) {
            val team = w.teams[tid]
            if (!team.active) continue
            media += media(w, org, team)
            for (pid in team.roster) salaries += w.players[pid].salary / 12 * (if (w.players[pid].loanFrom >= 0) 0.5 else 1.0)
            salaries += loanWages(w)[tid]?.let { it / 12 * 0.5 } ?: 0.0
            for (sid in team.staffIds) staff += w.staff[sid].salary / 12
            ops += running(w, team)
        }
        val sponsor = org.sponsors.filter { it.untilSeason >= w.season }.sumOf { it.perMonth }
        val merch = Supporters.merchandise(org, econ) * Commerce.merchFactor(org) *
            (if (Brands.blocked(w,org,"Apparel")) 1.08 else 1.0) * Shirts.share(w, org)
        val streaming = Commerce.streaming(w, org)
        val facilities = org.facilities.sumOf { Math.pow(it.toDouble(), 1.5) * 350 } * (0.4 + econ)
        val rev = linkedMapOf("Sponsorship" to sponsor, "Media" to media, "Merchandise" to merch, "Streaming" to streaming)
        // The shirt of the season has books of its own while it is in the shops.
        Shirts.expected(w, org).let { if (it > 0) rev["Shirts"] = it }
        // An amateur club lives on its members as well, small scenes most of all.
        org.teams.count { w.teams[it].active && AmateurJobs.amateur(w.teams[it]) }.let { if (it > 0) rev["Membership fees"] = it * AmateurJobs.DUES }
        val exp = linkedMapOf("Player salaries" to salaries, "Staff salaries" to staff, "Facilities" to facilities, "Operations" to ops, "Merchandise operations" to Commerce.merchCost(org))
        // Content creators and the venue (see Business).
        if (org.creators.isNotEmpty()) { rev["Content creators"] = Business.creatorRevenue(org); exp["Content creators"] = Business.creatorCost(org) }
        if (org.venue > 0) { rev["Venue (rentals, hospitality)"] = Business.VENUES[org.venue].capacity * 6.0 * (0.4 + econ); exp["Venue upkeep"] = Business.venueUpkeep(org) }
        return Breakdown(rev, exp)
    }

    /** Monthly share of an AI organisation's cash above its reserve that the owners take out. */
    const val OWNER_SHARE = 0.03

    /** First day of each month: every organisation's finances. */
    fun monthTick(w: World) {
        val mk = Dates.year(w.day) * 12 + Dates.month(w.day)
        if (w.lastMonth == mk) return
        w.lastMonth = mk
        val rng = Rng.derive(w.seed, "finance", mk)
        Commerce.expire(w)
        Business.monthTick(w, Rng.derive(w.seed, "business", mk))
        for (org in w.orgs) {
            if (org.teams.none { w.teams[it].active && w.teams[it].nationalOf.isEmpty() }) continue
            // Amateur organisations live on their supporters, as the clubs of the national leagues do (before 24 Dec 2026 they
            // earned the media money of a professional team).
            if (org.id != w.userOrg && dev.uem.em.gen.PastTeams.small(w, org)) { org.balance += AmateurJobs.month(org, Rng.derive(w.seed, "am-finance", mk, org.id)); continue }
            renewSponsors(w, org, rng)
            val user = org.id == w.userOrg
            // (What the shirt really brought in since the last month, not what a month like the last weeks would.)
            val b = monthly(w, org).let { x -> if (!user || Shirts.onSale(w) == null) x else Breakdown(LinkedHashMap(x.revenue).also { it["Shirts"] = Shirts.month(w, org) }, x.expenses) }
            if (user) {
                val inc = Extras.incomeFactor(w)
                for ((k, v) in b.revenue) if (v > 0) ledger(w, org, k.lowercase(), if (k == "Shirts") v else v * inc, k)
                Shirts.booked(w, org)
                for ((k, v) in b.expenses) if (v > 0) ledger(w, org, k.lowercase(), -v, k)
                org.months.add(MonthFin(mk, b.income, b.costs, org.balance, b.revenue + b.expenses.mapValues { -it.value }))
                if (org.months.size > 36) org.months.removeAt(0)
            } else org.balance += b.income - b.costs
            ClubProjects.distribute(w,org,b.income-b.costs)
            Divisions.month(w,org,b.costs)
            // AI owners take money out of a club sitting on far more than it needs (two years of costs and a margin):
            // a small share of the surplus each month, so a successful organisation no longer piles up cash forever.
            if (!user) {
                val reserve = b.costs * 24 + 2_000_000 * (0.4 + GameData.economy(org.region))
                if (org.balance > reserve) { val take = (org.balance - reserve) * OWNER_SHARE; org.balance -= take; org.withdrawn += take }
            }
        }
    }

    private fun renewSponsors(w: World, org: Org, rng: Rng) {
        org.sponsors.removeAll { it.untilSeason < w.season }
        // Your organisation negotiates its own deals (unless commercial work is delegated).
        if (org.id == w.userOrg && !Roles.delegated(w, "sponsors")) { Commerce.offers(w, org, rng); return }
        val target = (if (org.rep >= 70) 4 else if (org.rep >= 45) 3 else 2) - (if (org.distress>=2) 1 else 0)
        val value = org.teams.sumOf { divisionValue(w, w.teams[it]) } * 0.065 * (0.5 + org.rep / 100)
        while (org.sponsors.size < target) {
            val per = (value / target * rng.float(0.8, 1.2) / 100).roundToInt() * 100.0
            val name = "${rng.pick(COMPANY_A)} ${rng.pick(COMPANY_B)}"
            org.sponsors.add(Sponsor(name, per, Market.firstSeason(w) + rng.int(0, 2)))
            if (org.id == w.userOrg) w.inbox.add(Message(w.day, "Commercial", "New sponsor: $name", "$name signs a deal worth ${dev.uem.em.core.formatMoney(per)} per month until the end of ${org.sponsors.last().untilSeason}."))
        }
    }

    private val COMPANY_A = listOf("Nexa", "Volta", "Orion", "Helix", "Kairo", "Vanta", "Lumen", "Strata", "Quanta", "Zentra", "Arcus", "Polaris", "Meridian", "Atlas", "Cobalt", "Vertex", "Northwind", "Pinnacle", "Summit", "Bluewave")
    internal val COMPANY_B = listOf("Energy", "Telecom", "Bank", "Motors", "Mobile", "Cloud", "Foods", "Drinks", "Apparel", "Hardware", "Peripherals", "Airlines", "Insurance", "Labs", "Games", "Media", "Pay")

    /** Share of the prize pool by final placing in the old 12-place split (kept for reference in old saves). */
    val PRIZE_SPLIT = listOf(0.35, 0.2, 0.12, 0.08, 0.06, 0.05, 0.04, 0.03, 0.02, 0.02, 0.015, 0.015)

    /**
     * Share of the prize pool for each of `n` final placings: every team is paid, the champion about two and a half to
     * three times the last place (weights 1 + 2 × 0.72^place, normalised), so the money is spread rather than
     * concentrated at the top. The pool itself still moves with popularity and prestige (comp.Prizes).
     */
    fun prizeShares(n: Int): List<Double> {
        if (n <= 0) return emptyList()
        val wts = List(n) { 1 + 2 * Math.pow(0.72, it.toDouble()) }
        val sum = wts.sum()
        return wts.map { it / sum }
    }

    /** Prize money and reputation when a competition ends. */
    fun onCompetitionFinished(w: World, c: Competition) {
        if (c.prizePool <= 0) return
        val shares = prizeShares(c.placements.size)
        c.placements.forEachIndexed { i, tid ->
            val share = shares.getOrNull(i) ?: return@forEachIndexed
            val team = w.teams[tid]
            val org = w.orgs[team.orgId]
            ledger(w, org, "prize", c.prizePool * share, "${dev.uem.em.titles.Catalogue.get(c.titleId).short} ${c.short}: ${dev.uem.em.core.ordinal(i + 1)} place (${team.short})")
            val repGain = when (c.tier) { CompTier.WORLDS -> 6.0; CompTier.INTERNATIONAL -> 3.5; CompTier.LEAGUE -> 1.5; else -> 0.5 } * (if (i == 0) 1.0 else if (i < 4) 0.4 else 0.1)
            org.rep = clamp(org.rep + repGain, 1.0, 99.0)
            if (i == 0) { org.prestige += c.prestige / 10.0; Commerce.trophyBonus(w, org, c.name) }
        }
    }

    // ------------------------------------------------------------------------- staff

    val STAFF_ROLES get() = Staffing.ROLES.map { it.id }
    val ROLE_LABEL get() = Staffing.ROLES.associate { it.id to it.label }

    fun newStaff(w: World, rng: Rng, role: String, nat: String, titleId: String, quality: Double): Staff = Staffing.create(w, rng, role, nat, titleId, quality)

    fun hire(w: World, s: Staff, team: Team, years: Int = 2, salary: Double = staffSalary(s, team.region)) = Staffing.hire(w, s, team, s.role, years, salary, quiet = true)

    fun fire(w: World, s: Staff) = Staffing.release(w, s, "released")

    fun staffOf(w: World, team: Team, role: String) = Staffing.members(w, team).filter { it.role == role }

    /** Head coach level for team contexts (see Staffing.coachLevel). */
    fun coachQuality(w: World, team: Team): Double = Staffing.coachLevel(w, team)

    /** Preparation: analysts, assistant, draft coach and the analytics facility. */
    fun prepFactor(w: World, team: Team): Double = Staffing.prepFactor(w, team)

    /** Older saves and new worlds: staff (real where known), sponsors and salaries for every team. */
    fun ensureSetup(w: World, src: dev.uem.em.data.DataSource? = null) {
        Nations.migrate(w)
        Holds.migrate(w)
        MaleOnly.migrate(w)
        RealNames.migrate(w)
        SplitAwards.complete(w)
        // Older saves: every real team of the past is a team of its own (once); they play in the amateur leagues (see Amateur.ensure).
        if (w.histTeams < 2) dev.uem.em.gen.PastTeams.apply(w)
        // Players know the heroes the role metas already ask for in another position (once, see titles.LaneFit).
        dev.uem.em.titles.LaneFit.begin(w)
        // World championships played before the game had MVP skins get theirs (without sales).
        ChampionshipSkins.backfill(w)
        // Clubs over their import limit in a save from before the season of grace get it now (see Imports).
        if (w.staff.isNotEmpty()) { Staffing.migrate(w, src); SalaryCap.plan(w, w.season); Imports.review(w); return }
        val rng = Rng.derive(w.seed, "staff-setup")
        Staffing.setup(w, src)
        for (team in w.teams) {
            if (!team.active) continue
            for (pid in team.roster) { val p = w.players[pid]; if (p.salary <= 0) p.salary = expectedSalary(p, region = team.region) }
        }
        for (p in w.players) if (p.teamId >= 0) p.salary = expectedSalary(p, region = w.teams[p.teamId].region) * rng.float(0.85, 1.15)
        // Each league's salary cap for the first season (set from the wages just agreed).
        SalaryCap.plan(w, w.season)
    }
}
