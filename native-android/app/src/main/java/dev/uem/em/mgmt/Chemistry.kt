package dev.uem.em.mgmt

import dev.uem.em.core.Dates
import dev.uem.em.core.clamp
import dev.uem.em.core.formatMoney
import dev.uem.em.core.whose
import dev.uem.em.data.GameData
import dev.uem.em.model.Message
import dev.uem.em.model.News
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
 *
 * A club over its limit (a stricter rule, a promotion, the commissioner's change, a new world's real rosters) gets one
 * season to get within it: until that season ends all its imports keep playing, but it cannot sign or renew another
 * import. AI clubs list the imports they would lose; the user hears the deadline, and again when the summer window opens
 * and in September. Imports still over the limit when the next season begins are released by the league: the
 * substitutes first, then the weakest, with their contracts paid off.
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
        // A club from elsewhere (a World Amateur Finals winner whose country has no league) keeps its own country's players as locals.
        val own = if (team.country.isEmpty()) "" else GameData.regionOf(team.country)
        return if (regions.isEmpty()) null else if (own.isEmpty() || own in regions) regions.toSet() else regions.toHashSet().also { it.add(own) }
    }

    // Any of the player's nationalities (up to five) of the league's region makes them local.
    private fun local(p: Player, regions: Set<String>) = p.nats().any { GameData.regionOf(it) in regions }

    /** Whether a player counts as an import in this team's league. */
    fun isImport(w: World, p: Player, team: Team): Boolean {
        val regions = localRegions(w, team) ?: return false
        return !local(p, regions)
    }

    /**
     * Imports a club counts toward the limit: its roster (substitutes and players on loan there included) and its own
     * players out on loan elsewhere, who come back when the season ends.
     */
    fun onRoster(w: World, team: Team, except: Collection<Int> = emptyList()): Int {
        val regions = localRegions(w, team) ?: return 0
        var n = 0
        for (id in team.roster) { val p = w.players[id]; if (id !in except && !p.retired && p.teamId == team.id && !local(p, regions)) n++ }
        for (id in loansOut(w, team)) { val p = w.players[id]; if (id !in except && !p.retired && p.loanFrom == team.id && !local(p, regions)) n++ }
        return n
    }

    private val NONE = IntArray(0)

    /** The club's players out on loan (an index of the world's loans, built again after a loan starts or ends). */
    internal fun loansOut(w: World, team: Team): IntArray {
        val idx = w.loansOut ?: HashMap<Int, IntArray>().also { m ->
            val by = HashMap<Int, ArrayList<Int>>()
            for (p in w.players) if (p.loanFrom >= 0 && !p.retired) by.getOrPut(p.loanFrom) { ArrayList() }.add(p.id)
            for ((k, v) in by) m[k] = v.toIntArray()
            w.loansOut = m
        }
        return idx[team.id] ?: NONE
    }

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
        val grace = if (inGrace(w, team)) " ${team.name} have until the end of ${team.importGrace} to get within the limit." else ""
        return if (p.teamId == team.id) "$lg now allows $cap import${if (cap == 1) "" else "s"} on a roster and ${team.name} have ${dev.uem.em.core.counted(others, "other")}: ${p.handle} (an import) cannot be given a new contract.$grace"
        else "$lg allows $cap import${if (cap == 1) "" else "s"} on a roster, substitutes included: ${team.name} already have $others. ${p.handle} would be an import there.$grace"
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
        // Clubs over the new limit get a season to get within it (academy leagues follow their league: all are checked).
        review(w)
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

    // ------------------------------------------------------------------ a season to get within the limit

    /** Whether [team] is in a grace season: over its limit, with until the end of [Team.importGrace] to get within it. */
    fun inGrace(w: World, team: Team): Boolean = team.importGrace > 0 && team.importGrace >= w.season

    /**
     * Imports allowed in a lineup: the limit, or in a grace season as many as the club had when it began (they all keep
     * playing until it ends).
     */
    fun lineupCap(w: World, team: Team): Int {
        val cap = cap(w, team)
        return if (cap >= 0 && inGrace(w, team)) maxOf(cap, team.importGraceCap) else cap
    }

    /**
     * The last season of a grace that begins today: a season with transfer windows to use. This season while its winter
     * window is open or still ahead, else the next (a new world's first season has no transfers: the next).
     */
    fun graceEnd(w: World): Int = if (!Market.frozen(w) && w.day < Dates.day(w.season, 1, 5)) w.season else w.season + 1

    /** The limit a club in a grace season has to meet when it ends (the one it was given for, or a looser one since). */
    private fun target(w: World, team: Team): Int {
        val cap = cap(w, team)
        return if (cap < 0) -1 else maxOf(cap, team.importGraceLimit)
    }

    /** Where a club over its limit stands for the end of its grace. */
    class Outlook(val limit: Int, val until: Int, val imports: Int, val leaving: List<Player>, val released: List<Player>)

    // The order a club over the limit loses imports in: the substitutes first, then the weakest.
    private val releaseOrder = compareBy<Pair<Player, Boolean>>({ it.second }, { it.first.ca })

    /**
     * How a club over its limit stands for the end of its grace (null: within the limit). Imports whose contracts end by
     * then leave, and so do players on loan there; the club's own players out on loan come back. Of the rest, the ones
     * over the limit would be released: the substitutes first, then the weakest.
     */
    fun outlook(w: World, team: Team): Outlook? {
        val limit = target(w, team)
        if (limit < 0) return null
        val regions = localRegions(w, team) ?: return null
        val until = if (inGrace(w, team)) team.importGrace else graceEnd(w)
        val all = ArrayList<Player>()
        for (id in team.roster) { val p = w.players[id]; if (!p.retired && p.teamId == team.id && !local(p, regions)) all.add(p) }
        for (id in loansOut(w, team)) { val p = w.players[id]; if (!p.retired && p.loanFrom == team.id && !local(p, regions)) all.add(p) }
        if (all.size <= limit) return null
        val leaving = all.filter { (it.loanFrom >= 0 && it.loanFrom != team.id) || it.contractEnd <= until }
        val stay = all.filter { it !in leaving }.map { it to (it.id in team.lineup) }.sortedWith(releaseOrder).map { it.first }
        return Outlook(limit, until, all.size, leaving, stay.take(maxOf(0, stay.size - limit)))
    }

    private fun imports(n: Int) = "$n import${if (n == 1) "" else "s"}"

    private fun names(ps: List<Player>): String = when (ps.size) {
        0 -> ""
        1 -> ps[0].handle
        else -> ps.dropLast(1).joinToString(", ") { it.handle } + " and " + ps.last().handle
    }

    /**
     * Each week, as a season begins and when the commissioner changes a limit: a club within its league's limit ends its
     * grace; a club over it without one (a stricter limit, a promotion, a new world's real rosters), or in a grace for a
     * looser limit, gets a season to get within it.
     */
    fun review(w: World) {
        for (team in w.teams) {
            if (!team.active) { if (team.importGrace != 0) clearGrace(team); continue }
            val cap = cap(w, team)
            if (cap < 0 || onRoster(w, team) <= cap) { if (team.importGrace != 0) endGrace(w, team, cap); continue }
            if (inGrace(w, team) && team.importGraceLimit <= cap) continue
            startGrace(w, team, cap)
        }
    }

    private fun clearGrace(team: Team) { team.importGrace = 0; team.importGraceLimit = -1; team.importGraceCap = -1 }

    /** A club back within its limit (or with no limit now): the grace ends, and the user hears it. */
    private fun endGrace(w: World, team: Team, cap: Int) {
        val was = inGrace(w, team)
        clearGrace(team)
        if (!was || !w.isUserTeam(team.id)) return
        val lg = leagueOf(w, team)?.short ?: "The league"
        w.inbox.add(Message(w.day, lg, "Within the import limit",
            if (cap < 0) "$lg has no import limit now: ${whose(team.name)} imports are safe, and the season of grace is over."
            else "${team.name} are within $lg's limit of ${imports(cap)} again: no import will be released, and imports can be signed and renewed while there is room."))
    }

    /**
     * A club over its limit gets a season to get within it (a stricter limit while in a grace starts it again): its
     * imports keep playing but none can be signed or renewed. AI clubs list the imports they would lose; the user hears
     * the deadline and who would go as things stand.
     */
    private fun startGrace(w: World, team: Team, cap: Int) {
        val n = onRoster(w, team)
        val again = inGrace(w, team)
        team.importGrace = if (again) maxOf(team.importGrace, graceEnd(w)) else graceEnd(w)
        team.importGraceLimit = cap
        team.importGraceCap = if (again) maxOf(team.importGraceCap, n) else n
        val o = outlook(w, team)
        if (!w.isUserTeam(team.id)) { o?.released?.forEach { it.listed = true }; return }
        val lg = leagueOf(w, team)?.short ?: "The league"
        val until = team.importGrace
        val onLoan = loansOut(w, team).count { id -> w.players[id].let { !it.retired && it.loanFrom == team.id && isImport(w, it, team) } }
        w.inbox.add(Message(w.day, lg, "Over the import limit: until the end of $until to fix it",
            "$lg allows ${imports(cap)} on a roster, substitutes included, and ${team.name} have $n" +
                (if (onLoan > 0) " ($onLoan out on loan: they come back on 1 January). " else ". ") +
                "You have until the end of the $until season to get within the limit. Until then all $n can play, but no import can be signed or renewed. " +
                "Imports whose contracts end by then leave anyway. Any import still over the limit when ${until + 1} begins is released by the league, the substitutes first and then the weakest, with their contracts paid off. " +
                if (o == null || o.released.isEmpty()) "As things stand, contracts ending bring the roster within the limit." else "As things stand, ${names(o.released)} would be released."))
    }

    /**
     * Each month: AI clubs in a grace season keep the imports they would lose on the market; the user's clubs hear where
     * they stand when the summer window is open (June) and in September.
     */
    fun monthly(w: World) {
        val month = Dates.month(w.day)
        for (team in w.teams) {
            if (!team.active || !inGrace(w, team)) continue
            val o = outlook(w, team) ?: continue
            if (!w.isUserTeam(team.id)) { for (p in o.released) p.listed = true; continue }
            if ((month != 6 && month != 9) || o.released.isEmpty()) continue
            val lg = leagueOf(w, team)?.short ?: "The league"
            val how = when {
                Market.inWindow(w) -> "The transfer window is open until 30 June: sell them, or release them from their pages."
                o.until > w.season || Dates.month(w.day) < 6 -> "Sell them in the next transfer window, or release them from their pages."
                else -> "No transfer window opens before then: release them from their pages, or the league will."
            }
            w.inbox.add(Message(w.day, lg, "Import limit: ${o.released.size} still too many",
                "${team.name} must be within $lg's limit of ${imports(o.limit)} when ${o.until + 1} begins. As things stand, ${names(o.released)} would be released then, with their contracts paid off. $how"))
        }
    }

    /**
     * As a season begins (after contracts end and loans return): a club whose grace is over and still over its limit
     * loses the extra imports, since the league registers only the limit. The substitutes go first, then the weakest,
     * released with their contracts paid off (as a release by the club).
     */
    fun enforce(w: World) {
        for (team in w.teams) {
            if (team.importGrace == 0 || team.importGrace >= w.season) continue
            val limit = target(w, team)
            clearGrace(team)
            if (!team.active || limit < 0) continue
            val regions = localRegions(w, team) ?: continue
            val imps = team.roster.map { w.players[it] }.filter { !it.retired && it.teamId == team.id && !local(it, regions) }
            if (imps.size <= limit) continue
            val out = imps.map { it to (it.id in team.lineup) }.sortedWith(releaseOrder).map { it.first }.take(imps.size - limit)
            var paid = 0.0
            for (p in out) { paid += p.salary * (maxOf(0, p.contractEnd - w.season) + 0.5) * 0.5; Market.release(w, p.id) }
            val lg = leagueOf(w, team)?.short ?: "The league"
            val who = names(out)
            w.news.add(News(w.day, "${team.name} release $who", "$lg's import limit: ${team.name} had a season to get within ${imports(limit)} and still had ${imps.size}. $who ${if (out.size == 1) "leaves" else "leave"} the club as ${if (out.size == 1) "a free agent" else "free agents"}.", listOf(team.id)))
            if (w.isUserTeam(team.id)) w.inbox.add(Message(w.day, lg, "Imports released: the import limit",
                "$lg registers at most ${imports(limit)} and ${whose(team.name)} season of grace is over: $who ${if (out.size == 1) "is" else "are"} released, with ${formatMoney(paid)} paid off. Sign a replacement from the free agents if the lineup is short."))
        }
    }
}
