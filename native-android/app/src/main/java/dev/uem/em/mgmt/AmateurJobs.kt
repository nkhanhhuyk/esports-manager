package dev.uem.em.mgmt

import dev.uem.em.core.Dates
import dev.uem.em.core.Rng
import dev.uem.em.core.clamp
import dev.uem.em.data.GameData
import dev.uem.em.gen.PastTeams
import dev.uem.em.model.AmScene
import dev.uem.em.model.CareerEntry
import dev.uem.em.model.League
import dev.uem.em.model.Message
import dev.uem.em.model.Org
import dev.uem.em.model.Player
import dev.uem.em.model.Team
import dev.uem.em.model.World
import dev.uem.em.sim.Lineups
import dev.uem.em.titles.Catalogue
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Running an amateur club (the owner, 24 Dec 2026: choose an amateur club (SK Telecom T1, Moscow Five, a club of your home
 * town) as your job, sign its prospects, win its country's amateur league and climb to a professional league and the world
 * championship).
 *
 * * **The matches are real.** The club's division is a competition between full teams, week by week, and so are its
 *   continent's finals when it is its country's champion ([Amateur.goLive]). Where its region has a top league it also plays
 *   that league's Community Cups and Amateur Championship ([Circuits]), elsewhere its continent's Amateur Circuit.
 * * **The players** sign an agreement with the club: a contract with an allowance instead of a salary ([pay]), near a real
 *   salary only for someone who could play professionally. Other clubs pay a fee for them. Unsigned players can join on any
 *   day, in a career's first season too; the players of other amateur clubs from July to January ([between]).
 * * **The money** is an amateur club's ([SHARE] of what a professional division earns): results bring supporters, sponsors
 *   and prize money.
 * * **The way up**: see [Circuits.seasonEndParts].
 */
object AmateurJobs {
    /** What an amateur club's team is worth to sponsors and media, next to a professional team of its region. */
    const val SHARE = 0.03
    /** Below this ability a player asks for an allowance only ([ALLOWANCE] of a salary); from [PRO] on, for what a professional gets. */
    private const val NOVICE = 56.0
    private const val PRO = 72.0
    private const val ALLOWANCE = 0.06
    /** Players this good do not stay when a professional club drops to the amateur leagues. */
    private const val LEAVES = 64.0

    /** A full team that plays as an amateur club (an amateur circuit's club or a country's community club). */
    fun amateur(team: Team): Boolean = team.active && (team.kind == Circuits.AMATEUR || team.kind == Circuits.COUNTRY) && team.nationalOf.isEmpty()

    /** An amateur club you run. */
    fun runs(w: World, team: Team): Boolean = w.isUserTeam(team.id) && amateur(team)

    /** Whether your organisation plays only as an amateur club (no professional team in any game). */
    fun only(w: World): Boolean = w.orgs.getOrNull(w.userOrg)?.let { o -> PastTeams.small(w, o) && o.teams.any { amateur(w.teams[it]) } } == true

    // ------------------------------------------------------------------ taking a club over

    /** Whether you can take over a club: it plays its country's amateur league and its organisation has no professional team. */
    fun open(w: World, si: Int, ci: Int): Boolean {
        val s = w.amScenes.getOrNull(si) ?: return false
        val c = s.clubs.getOrNull(ci) ?: return false
        if (s.status != AmScene.AMATEUR || c.folded != 0) return false
        val team = w.teams.getOrNull(if (c.teamId >= 0) c.teamId else c.past) ?: return true
        if (c.teamId < 0 && team.active) return false
        return PastTeams.small(w, w.orgs[team.orgId]) && (team.orgId != w.userOrg || !team.active)
    }

    /**
     * The club as a full team, ready to be run: in its region's amateur circuit when there is one, with a head coach and the
     * money of an amateur club. Null when it cannot be (see [open]). The caller makes its organisation yours (see [begin]).
     */
    fun prepare(w: World, si: Int, ci: Int): Team? {
        if (!open(w, si, ci)) return null
        val team = Amateur.clubTeam(w, si, ci) ?: return null
        if (team.kind == Circuits.COUNTRY && Circuits.circuitOf(w, team) != null) {
            team.kind = Circuits.AMATEUR
            for (pid in team.roster) if (w.players[pid].career.lastOrNull()?.type == Circuits.COUNTRY) w.players[pid].career.add(CareerEntry(w.season, w.day, team.id, Circuits.AMATEUR))
        }
        // (Clubs of careers from before 24 Dec 2026 earned like professional ones, and a club that played professionally had
        // the rooms and people of one: an amateur club has a room to train in.)
        val org = w.orgs[team.orgId]
        val econ = GameData.economy(team.region)
        org.balance = org.balance.coerceIn(15_000.0 * (0.4 + econ), max(60_000.0, org.fans * 12) * (0.4 + econ))
        for (i in org.facilities.indices) org.facilities[i] = minOf(org.facilities[i], if (i == 0) 1 else 0)
        org.merchLevel = 0
        Staffing.trim(w, team, "released")
        if (Staffing.members(w, team).isEmpty()) Staffing.fill(w, team, Rng.derive(w.seed, "am-job", team.id, w.season), real = PastTeams.find(team) == null)
        return team
    }

    /**
     * You run your organisation from today: its amateur players sign with the club, and its league is played for real. An
     * amateur club you left goes on as before you came: its players are registered with it, without agreements.
     */
    fun begin(w: World) {
        for (team in w.teams) {
            if (!amateur(team) || w.isUserTeam(team.id)) continue
            for (pid in team.roster) {
                val p = w.players[pid]
                if (p.teamId != team.id) continue
                Contracts.ended(w, p, team.id, "agreement ended")
                p.teamId = -1; p.contractEnd = 0; p.salary = 0.0
            }
        }
        for (tid in w.orgs.getOrNull(w.userOrg)?.teams.orEmpty()) if (runs(w, w.teams[tid])) agreements(w, w.teams[tid])
        Amateur.goLive(w)
    }

    /**
     * Players registered with an amateur club of yours without an agreement sign one: two seasons, three for the young. They
     * play there already and take what the club can pay ([means]).
     */
    fun agreements(w: World, team: Team) {
        val new = team.roster.map { w.players[it] }.filter { it.teamId < 0 && !it.retired }
        if (new.isEmpty()) return
        val asked = new.associateWith { asking(w, team, it) }
        val left = means(w, team) - team.roster.sumOf { w.players[it].let { p -> if (p.teamId == team.id) p.salary else 0.0 } }
        val share = clamp(left / asked.values.sum(), 0.15, 1.0)
        for (p in new) {
            val age = Dates.ageAt(p.birth, w.day)
            // Not everybody's ends in the same year.
            val years = (if (age <= 18) 3 else 2) - (if (Rng.derive(w.seed, "am-agree", p.id, w.season).chance(0.35)) 1 else 0)
            p.teamId = team.id
            p.salary = max(200.0, (asked.getValue(p) * share / 100).roundToInt() * 100.0); p.contractEnd = Market.firstSeason(w) + years - 1
            Holds.onJoin(w, p, team)
            Contracts.record(w, p, "amateur agreement", Clauses.Terms.NONE)
        }
        if (!team.manualLineup || team.lineup.any { it >= 0 && it !in team.roster }) team.lineup = Lineups.auto(w, team)
    }

    /** What an amateur club's members pay it each month. */
    const val DUES = 450.0

    /** What an amateur club can pay its players in a season: most of what it earns, sponsors it can expect included, after its other costs. */
    fun means(w: World, team: Team): Double {
        val org = w.orgs[team.orgId]
        val b = Economy.monthly(w, org)
        val sponsors = max(b.revenue["Sponsorship"] ?: 0.0, Commerce.value(w, org) * 2)
        val income = b.income - (b.revenue["Sponsorship"] ?: 0.0) + sponsors
        return max(1_500.0, (income - (b.costs - (b.expenses["Player salaries"] ?: 0.0))) * 12 * 0.9)
    }

    // ------------------------------------------------------------------ up and down

    /** What a league gives an amateur club that joins it for its first contracts: half a season of what its clubs pay their players. */
    internal fun backing(w: World, team: Team, league: League) {
        val pay = league.teamIds.filter { it != team.id }.map { w.teams[it].roster.sumOf { pid -> w.players[pid].salary } }.sorted()
        if (pay.isEmpty()) return
        val sum = (pay[pay.size / 2] * 0.5 / 1000).roundToInt() * 1000.0
        if (sum > 0) Economy.ledger(w, w.orgs[team.orgId], "expansion", sum, "Backing for a promoted club: ${team.name} (${league.name})")
        if (w.isUserTeam(team.id)) wentUp(w, team, league, sum)
    }

    private const val PRO_NOW = "are a professional club"
    /** Whether a message is the board's about going up (see [wentUp]). */
    fun wroteUp(m: Message): Boolean = m.from == "Board" && m.subject.endsWith(PRO_NOW)

    /** Your amateur club joined a professional league. */
    internal fun wentUp(w: World, team: Team, league: League, sum: Double) {
        FirstPro.note(w, team, league, sum, amateur = true)
        w.inbox.add(Message(w.day, "Board", "${team.name} $PRO_NOW", "From ${w.season + 1} you play in ${league.name}, which gives ${dev.uem.em.core.formatMoney(sum)} towards your first contracts. " +
            "The agreements of your players run on. New signings ask for a professional's salary from now on, and transfers wait for the windows. Check your lineup, your staff and your budget before the season starts."))
    }

    /**
     * Your professional club plays amateur from the next season on: everybody's contract has ended. Who could play professionally
     * elsewhere leaves; the others stay for an amateur's agreement ([agreements]). The rooms, shops and staff of a professional
     * club go with its income, unless your organisation has a professional team in another game.
     */
    internal fun wentDown(w: World, team: Team, from: League) {
        if (!w.isUserTeam(team.id)) return
        if (team.kind == Circuits.COUNTRY && Circuits.circuitOf(w, team) != null) team.kind = Circuits.AMATEUR
        val gone = team.roster.map { w.players[it] }.filter { it.teamId < 0 && !it.retired && it.ca >= LEAVES }.sortedByDescending { it.ca }
        for (p in gone) { team.roster.remove(p.id); p.amateur = false }
        Staffing.trim(w, team, "released")
        val org = w.orgs[team.orgId]
        val alone = PastTeams.small(w, org)
        if (alone) { for (i in org.facilities.indices) org.facilities[i] = minOf(org.facilities[i], if (i == 0) 1 else 0); org.merchLevel = 0 }
        team.lineup = Lineups.auto(w, team)
        val names = gone.map { it.handle }.let { l -> if (l.size < 2) l.joinToString("") else l.dropLast(1).joinToString(", ") + " and " + l.last() }
        w.inbox.add(Message(w.day, "Board", "${team.name} play amateur next season", "${team.name} lost their place in ${from.name}, and every contract has ended. " +
            (if (gone.isEmpty()) "Your players stay on amateur agreements. " else "$names ${if (gone.size == 1) "leaves" else "leave"} to look for a professional club; the others stay on amateur agreements. ") +
            "The coaching staff around the head coach leave" + (if (alone) ", and the club gives up the facilities and shops it can no longer pay for" else "") + ". " +
            (Academies.of(w, team)?.let { "${it.name} carry on, and so do the wages: you can close the academy on the Squad page. " } ?: "") + "Win the Amateur Championship to come back."))
    }

    // ------------------------------------------------------------------ players

    /** What an amateur club pays a player a season, before what they think of the club: an allowance, up to a professional's salary. */
    fun pay(p: Player, team: Team): Double = Economy.expectedSalary(p, team.titleId, team.region) *
        (ALLOWANCE + (1 - ALLOWANCE) * clamp((p.ca - NOVICE) / (PRO - NOVICE), 0.0, 1.0).let { it * it })

    /** What a player asks an amateur club of yours for (see [Market.asking]). */
    fun asking(w: World, team: Team, p: Player): Double =
        max(200.0, (pay(p, team) * Ambitions.askFactor(w, p, team) * Staffing.wageFactor(w, team) / 100).roundToInt() * 100.0)

    /** July to January: the amateur leagues are over (or have not begun), and players change clubs. */
    fun between(w: World): Boolean = Dates.month(w.day).let { it >= 7 || it == 1 }

    /** The other amateur club a player is registered with (a full team, or a club of a national league), or null. */
    fun clubOf(w: World, p: Player): String? {
        w.teams.firstOrNull { it.active && it.kind.isNotEmpty() && it.nationalOf.isEmpty() && !w.isUserTeam(it.id) && p.id in it.roster }?.let { return it.name }
        val pool = w.prospects.firstOrNull { it.titleId == p.titleId } ?: return null
        for (i in 0 until pool.size) if (pool.pid[i] == p.id && pool.club[i] >= 0) return w.amScenes[pool.scene[i]].clubs.getOrNull(pool.club[i])?.name
        return null
    }

    /** Why an unsigned player cannot join a team of yours today, or null. */
    fun blocks(w: World, p: Player): String? {
        if (between(w)) return null
        val club = clubOf(w, p) ?: return null
        return "${p.handle} plays for $club: amateurs change clubs when the leagues are over (July to January)."
    }

    // ------------------------------------------------------------------ money

    /** The money an amateur organisation you do not run makes in a month: as the clubs of the national leagues, by its supporters. */
    fun month(org: Org, rng: Rng): Double = ((org.fans * 6 - 9_000) * GameData.economy(org.region) + rng.normal(0.0, 2_000.0)) / 12

    // ------------------------------------------------------------------ the board

    /** What an amateur club's board expects of it: a place in its division (null: it plays none). */
    fun objective(w: World, team: Team): dev.uem.em.model.BoardObjective? {
        val (si, ci) = Amateur.clubOf(w, team) ?: return null
        val s = w.amScenes[si]
        if (s.status != AmScene.AMATEUR || s.clubs[ci].folded != 0) return null
        val div = Amateur.active(s).filter { s.clubs[it].div == s.clubs[ci].div }
        val str = div.associateWith { Amateur.strength(w, s, it) }
        val rank = div.sortedByDescending { str.getValue(it) }.indexOf(ci) + 1
        val target = (if (rank <= 2) rank else rank - 1).coerceIn(1, maxOf(1, div.size - 1))
        val where = Amateur.name(w, s) + if (Amateur.divisions(s) > 1) " (Division ${s.clubs[ci].div + 1})" else ""
        return dev.uem.em.model.BoardObjective("${Catalogue.get(team.titleId).short}: " + (if (target == 1) "win the $where" else "finish top $target in the $where"), "amleague", team.id, target)
    }

    /** This season's league of an amateur club as a competition (only when its division is played for real, see [Amateur.goLive]), or null. */
    fun event(w: World, team: Team): dev.uem.em.model.Competition? {
        if (!amateur(team)) return null
        val (si, ci) = Amateur.clubOf(w, team) ?: return null
        val s = w.amScenes[si]
        return Amateur.live(w, s)?.takeIf { s.clubs[ci].div == s.liveDiv }
    }

    /** Where an amateur club finished in its division this season (99: it did not play). */
    fun place(w: World, team: Team): Int =
        Amateur.clubOf(w, team)?.let { (si, ci) -> w.amScenes[si].clubs[ci].seasons.lastOrNull { it.season == w.season }?.place } ?: 99
}
