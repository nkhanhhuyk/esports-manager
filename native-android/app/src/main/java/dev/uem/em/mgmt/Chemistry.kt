package dev.uem.em.mgmt

import dev.uem.em.core.clamp
import dev.uem.em.data.GameData
import dev.uem.em.model.Player
import dev.uem.em.model.Team
import dev.uem.em.model.World
import dev.uem.em.titles.Catalogue

/**
 * Chemistry between teammates: time played together, a shared language (or a language barrier),
 * personalities (two big egos clash, loyal players bond), settled lane / site partners. A lineup's
 * chemistry mixes its pairs with the team's drilled cohesion (scrims, a settled roster) and changes
 * how well the team plays together in matches.
 */
object Chemistry {
    class Pair(val a: Int, val b: Int, val value: Double, val reasons: List<String>)

    private fun langs(nat: String) = GameData.countries[nat]?.langs ?: emptyList()

    fun pair(w: World, a: Player, b: Player): Pair {
        val reasons = ArrayList<String>()
        var v = 50.0
        if (a.teamId >= 0 && a.teamId == b.teamId) {
            val days = w.day - maxOf(a.joinedDay, b.joinedDay)
            v += minOf(22.0, days / 15.0)
            if (days > 300) reasons.add("a year together") else if (days < 45) reasons.add("new together")
        }
        val la = langs(a.nat); val lb = langs(b.nat)
        when {
            a.nat == b.nat -> { v += 12.0; reasons.add("same country") }
            la.any { it in lb } -> { v += 8.0; reasons.add("shared language") }
            "en" in la && "en" in lb -> v += 2.0
            else -> { v -= 12.0; reasons.add("language barrier") }
        }
        val egoA = a.pers.getOrElse(3) { 50 }; val egoB = b.pers.getOrElse(3) { 50 }
        if (egoA > 75 && egoB > 75) { v -= 10.0; reasons.add("big egos") }
        if (a.pers.getOrElse(2) { 50 } > 82 || b.pers.getOrElse(2) { 50 } > 82) { v -= 4.0; reasons.add("short temper") }
        if (a.pers.getOrElse(1) { 50 } > 70 && b.pers.getOrElse(1) { 50 } > 70) { v += 3.0; reasons.add("loyal pair") }
        // Settled duo (bot lane carry and support; in shooters any pair counts through the team value).
        val t = Catalogue.get(a.titleId)
        if (t.isMoba) {
            val duo = setOf(a.mainRole, b.mainRole)
            val lanes = t.moba?.lanes ?: emptyList()
            if (lanes.any { it.second.size > 1 && duo.containsAll(it.second.take(2)) } && w.day - maxOf(a.joinedDay, b.joinedDay) > 120) { v += 5.0; reasons.add("settled duo") }
        }
        return Pair(a.id, b.id, clamp(v, 10.0, 95.0), reasons)
    }

    /** Chemistry of a lineup (0..100): its pairs and the team's drilled cohesion. */
    fun lineup(w: World, team: Team, lineup: List<Int>): Double {
        val ps = lineup.filter { it >= 0 }.map { w.players[it] }
        if (ps.size < 2) return team.chemistry
        var sum = 0.0; var n = 0
        for (i in ps.indices) for (j in i + 1 until ps.size) { sum += pair(w, ps[i], ps[j]).value; n++ }
        return clamp(0.55 * (sum / n) + 0.45 * team.chemistry, 5.0, 99.0)
    }

    /** Best and worst pairs of the starting lineup (for the team page). */
    fun pairs(w: World, team: Team): List<Pair> {
        val ps = (team.lineup.filter { it >= 0 }.ifEmpty { team.roster }).map { w.players[it] }
        val out = ArrayList<Pair>()
        for (i in ps.indices) for (j in i + 1 until ps.size) out.add(pair(w, ps[i], ps[j]))
        return out.sortedByDescending { it.value }
    }
}

/**
 * League rules for imports: a league allows a number of players from outside its region on a roster, substitutes
 * included (2, 3, 4, 5 or no limit; by game and region, changed by the league's yearly rule reviews announced a season
 * ahead, or by the commissioner). A player is local when one of their nationalities is of the league's region: years
 * abroad count toward a nationality (five seasons in a country, see [Naturalise]) but no longer make a player local on
 * their own. Imports need a work visa after they join a team from another region, so they cannot play for the first weeks.
 * A club over the limit after a stricter rule keeps the contracts it has (as under a hard salary cap) but cannot sign or
 * renew another import, and only the limit's number of imports can be in a lineup.
 */
object Imports {
    fun leagueOf(w: World, team: Team) = w.leagues.getOrNull(team.leagueId)

    /** The limits a league review may set (-1: no limit). */
    val STEPS = listOf(2, 3, 4, 5, -1)

    /** Imports allowed on the roster (-1: no limit). */
    fun cap(w: World, team: Team): Int {
        if (team.nationalOf.isNotEmpty() || team.kind.isNotEmpty()) return -1
        val lg = leagueOf(w, team) ?: return -1
        return leagueCap(w, lg)
    }

    /**
     * A league's limit this season: its rules for the season, else the commissioner's setting, else the default. An
     * academy league follows the league above it (its clubs' first teams play there).
     */
    fun leagueCap(w: World, lg: dev.uem.em.model.League, depth: Int = 0): Int {
        w.importRules[lg.id]?.takeIf { lg.academy }?.let { return it }
        if (lg.academy && depth < 3) w.leagues.getOrNull(lg.upperId)?.let { return leagueCap(w, it, depth + 1) }
        SalaryCap.rules(w, lg.id, w.season)?.let { return it.imports }
        w.importRules[lg.id]?.let { return it }
        return defaultCap(lg.titleId, lg.region)
    }

    fun defaultCap(titleId: String, region: String): Int = when {
        titleId == "cs2" -> -1
        region.startsWith("INT") -> -1
        else -> 2
    }

    /** The regions whose nationals are local in this team's league (null: no league, nobody is an import). */
    private fun localRegions(w: World, team: Team): Set<String>? {
        val lg = leagueOf(w, team) ?: return null
        val regions = GameData.expand(lg.region).ifEmpty { GameData.expand(team.region) }
        return if (regions.isEmpty()) null else regions.toSet()
    }

    // Any of the player's nationalities (up to five) of the league's region makes them local.
    private fun local(p: Player, regions: Set<String>) = p.nats().any { GameData.regionOf(it) in regions }

    /** Whether a player counts as an import in this team's league. */
    fun isImport(w: World, p: Player, team: Team): Boolean {
        val regions = localRegions(w, team) ?: return false
        return !local(p, regions)
    }

    /** Imports on a club's roster (everyone under contract there, substitutes and loanees included). */
    fun onRoster(w: World, team: Team, except: Collection<Int> = emptyList()): Int =
        team.roster.count { it !in except && w.players[it].let { p -> !p.retired && p.teamId == team.id && isImport(w, p, team) } }

    /**
     * Why [p] cannot join [team] under its league's import limit (null: the move is allowed). [leaving] are players the
     * club lets go in the same deal (a trade). A player already on the roster (a renewal) keeps a place while the
     * roster is within the limit.
     */
    fun blocks(w: World, team: Team, p: Player, leaving: Collection<Int> = emptyList()): String? {
        val cap = cap(w, team)
        if (cap < 0 || !isImport(w, p, team)) return null
        val others = onRoster(w, team, leaving + p.id)
        if (others < cap) return null
        val lg = leagueOf(w, team)?.short ?: "The league"
        return if (p.teamId == team.id) "$lg now allows $cap import${if (cap == 1) "" else "s"} on a roster and ${team.name} have $others others: ${p.handle} (an import) cannot be given a new contract."
        else "$lg allows $cap import${if (cap == 1) "" else "s"} on a roster, substitutes included: ${team.name} already have $others. ${p.handle} would be an import there."
    }

    /** Whether the club may take [p] without breaking the limit. */
    fun room(w: World, team: Team, p: Player): Boolean = blocks(w, team, p) == null

    /** Imports over the limit (0 within it). */
    fun over(w: World, team: Team): Int { val cap = cap(w, team); return if (cap < 0) 0 else maxOf(0, onRoster(w, team) - cap) }

    /** Visa wait for a player joining a team (days; 0 when none is needed). */
    fun onJoin(w: World, p: Player, team: Team) {
        p.visaUntil = if (isImport(w, p, team) && GameData.regionOf(p.nat) != (GameData.expand(team.region).firstOrNull() ?: "")) w.day + 14 else 0
        // Joining a club ends any development-club registration the same day.
        Circuits.leaveClubs(w, p, team)
    }

    /** The commissioner sets a league's limit from now on (this season's rules included, until a review changes it). */
    fun setByCommissioner(w: World, leagueId: Int, v: Int) {
        w.importRules[leagueId] = v
        SalaryCap.rules(w, leagueId, w.season)?.let { r ->
            if (r.imports == v) return@let
            r.note = (r.note + " Imports on a roster: ${capText(r.imports)} → ${capText(v)}, set by the commissioner.").trim()
            r.imports = v; r.importsNext = -2
        }
    }

    fun capText(c: Int) = if (c < 0) "no limit" else "at most $c import${if (c == 1) "" else "s"} on the roster"

    fun ruleText(w: World, team: Team): String = capText(cap(w, team)) + if (cap(w, team) >= 0) " (substitutes included)" else ""

    /**
     * The same test as [room] for many candidates at once (the roster is counted once): whether each could join
     * [team] now. Build a new one after every signing.
     */
    fun fitter(w: World, team: Team): (Player) -> Boolean {
        val cap = cap(w, team)
        if (cap < 0) return { true }
        val regions = localRegions(w, team) ?: return { true }
        val n = onRoster(w, team)
        return { p -> (if (p.teamId == team.id) n - 1 else n) < cap || local(p, regions) }
    }
}
