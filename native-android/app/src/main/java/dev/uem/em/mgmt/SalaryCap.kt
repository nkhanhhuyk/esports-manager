package dev.uem.em.mgmt

import dev.uem.em.core.Rng
import dev.uem.em.core.formatMoney
import dev.uem.em.model.League
import dev.uem.em.model.LeagueRules
import dev.uem.em.model.Message
import dev.uem.em.model.News
import dev.uem.em.model.Team
import dev.uem.em.model.World
import kotlin.math.max
import kotlin.math.roundToLong

/**
 * Salary caps by league and season. Every league picks its rule each year when its calendar is drawn up:
 * - none: clubs pay what they like;
 * - soft: a club may go over the cap but pays the luxury tax on every dollar above it;
 * - hard: no signing or renewal may take the payroll over the cap (contracts signed before it are kept), and a
 *   luxury tax is charged above a line below the cap.
 * The tax is collected at the end of the season and shared equally by the league's clubs under the line.
 * Leagues change their rule now and then (a dominant club, wages running away, owners wanting stars), with news.
 * Only the players' wages count (not the staff); signings to reach the minimum roster are allowed over a hard cap.
 */
object SalaryCap {
    const val NONE = "none"
    const val SOFT = "soft"
    const val HARD = "hard"

    fun label(kind: String) = when (kind) { SOFT -> "Soft cap"; HARD -> "Hard cap"; else -> "No salary cap" }

    /** Leagues with their own rules: professional leagues still running (not academy leagues). */
    fun applies(w: World, lg: League, season: Int) = !lg.academy && (lg.until == 0 || lg.until >= season) && lg.teamIds.isNotEmpty()

    /** Player wages that count against the cap. */
    fun payroll(w: World, team: Team): Double = team.roster.sumOf { val p = w.players[it]; if (p.teamId == team.id && !p.retired) p.salary else 0.0 }

    fun rules(w: World, leagueId: Int, season: Int): LeagueRules? {
        val list = w.leagueRules
        for (i in list.indices.reversed()) { val r = list[i]; if (r.leagueId == leagueId && r.season == season) return r }
        return null
    }

    /** The rules a club plays under this season (null: no league, a national or development team, or none recorded). */
    fun current(w: World, team: Team): LeagueRules? =
        if (team.leagueId < 0 || team.nationalOf.isNotEmpty() || team.kind.isNotEmpty()) null else rules(w, team.leagueId, w.season)

    /**
     * Why a signing at [salary] breaks the league's hard cap (null: it fits). [replacing] is the wage coming off
     * (a renewal's old salary): a deal that does not raise the payroll is always allowed.
     */
    fun blocks(w: World, team: Team, salary: Double, replacing: Double = 0.0): String? {
        val r = current(w, team) ?: return null
        if (r.cap != HARD || r.capAmount <= 0) return null
        val before = payroll(w, team)
        val after = before - replacing + salary
        if (after <= r.capAmount || salary <= replacing) return null
        val lg = w.leagues.getOrNull(team.leagueId)?.short ?: "The league"
        return "$lg has a hard salary cap of ${formatMoney(r.capAmount)}: ${team.name}'s player wages would be ${formatMoney(after)} (now ${formatMoney(before)}). Free up ${formatMoney(after - r.capAmount)} first."
    }

    /**
     * The most a club under a hard cap can pay a player ([replacing]: his current wage when it is a renewal); null
     * without a hard cap. A renewal can always keep the wage he has.
     */
    fun maxSalary(w: World, team: Team, replacing: Double = 0.0): Double? {
        val r = current(w, team) ?: return null
        if (r.cap != HARD || r.capAmount <= 0) return null
        return max(replacing, r.capAmount - (payroll(w, team) - replacing))
    }

    /** Luxury tax this deal adds at the end of the season (payroll above the line × the rate). */
    fun taxCost(w: World, team: Team, salary: Double, replacing: Double = 0.0): Double {
        val r = current(w, team) ?: return 0.0
        if (r.taxRate <= 0 || r.taxLine <= 0) return 0.0
        val before = payroll(w, team)
        val after = before - replacing + salary
        return (max(0.0, after - r.taxLine) - max(0.0, before - r.taxLine)) * r.taxRate
    }

    /** One line for a team page or an offer: the league's rule and where the payroll stands. */
    fun status(w: World, team: Team): String? {
        val r = current(w, team) ?: return null
        val pay = payroll(w, team)
        return when (r.cap) {
            NONE -> "No salary cap this season (player wages ${formatMoney(pay)})."
            SOFT -> "Soft cap ${formatMoney(r.capAmount)}: wages ${formatMoney(pay)}" + (if (pay > r.taxLine) ", ${formatMoney(pay - r.taxLine)} over (luxury tax about ${formatMoney((pay - r.taxLine) * r.taxRate)} at the end of the season)." else ", ${formatMoney(r.taxLine - pay)} of room.")
            else -> "Hard cap ${formatMoney(r.capAmount)}: wages ${formatMoney(pay)}" + (if (pay > r.capAmount) " (over: contracts from before the cap are kept, but no signing may add wages)." else ", ${formatMoney(r.capAmount - pay)} of room") +
                (if (r.taxRate > 0 && pay > r.taxLine) " Luxury tax above ${formatMoney(r.taxLine)}: about ${formatMoney((pay - r.taxLine) * r.taxRate)}." else if (r.taxRate > 0) " Luxury tax above ${formatMoney(r.taxLine)}." else "")
        }
    }

    private fun round(x: Double, step: Double = 10_000.0) = (x / step).roundToLong() * step

    /** Payroll the cap is measured against: the league's middle club's wages. */
    private fun median(w: World, lg: League): Double {
        val pays = lg.teamIds.mapNotNull { w.teams.getOrNull(it) }.filter { it.active }.map { payroll(w, it) }.filter { it > 0 }.sorted()
        return if (pays.isEmpty()) 0.0 else pays[pays.size / 2]
    }

    /** The rule a league starts the save with (the LCK and LPL have soft caps with a luxury tax, as in real life). */
    private fun initial(lg: League, rng: Rng): String = when {
        lg.short == "LCK" || lg.short == "LPL" -> SOFT
        lg.tier == 1 -> rng.weighted(listOf(NONE, SOFT, HARD)) { when (it) { NONE -> 0.5; SOFT -> 0.32; else -> 0.18 } }
        else -> rng.weighted(listOf(NONE, SOFT, HARD)) { when (it) { NONE -> 0.75; SOFT -> 0.13; else -> 0.12 } }
    }

    /** Sets every league's rules for [season] (once): carried over, now and then changed, with news. */
    fun plan(w: World, season: Int) {
        for (lg in w.leagues) {
            if (!applies(w, lg, season) || rules(w, lg.id, season) != null) continue
            val prev = rules(w, lg.id, season - 1)
            val rng = Rng.derive(w.seed, "salary-cap", lg.id, season)
            val mid = median(w, lg)
            if (lg.teamIds.none { w.teams.getOrNull(it) != null }) continue
            // The import limit: as last season, or the change announced then (reviews are announced a season ahead).
            val imports = prev?.importsNext?.takeIf { it != -2 } ?: prev?.imports ?: (w.importRules[lg.id] ?: Imports.defaultCap(lg.titleId, lg.region))
            val r = LeagueRules(lg.id, season, imports = imports, roster = Deals.maxRoster(lg.titleId))
            if (prev == null) {
                r.cap = initial(lg, rng)
                setAmounts(r, mid, rng, null)
                w.leagueRules.add(r)
                reviewImports(w, lg, r, null)
                continue
            }
            r.cap = prev.cap; r.capAmount = prev.capAmount; r.taxLine = prev.taxLine; r.taxRate = prev.taxRate
            // A club that won the last three titles, or wages running far past the cap, push the owners to act.
            val dominant = lg.teamIds.any { tid -> w.teams.getOrNull(tid)?.let { Market.leagueDominance(w, it) >= 3 } == true }
            val runaway = prev.cap != NONE && mid > prev.capAmount * 1.15
            val chance = (if (lg.tier == 1) 0.16 else 0.08) + (if (dominant) 0.3 else 0.0) + (if (runaway) 0.2 else 0.0)
            val notes = ArrayList<String>()
            if (rng.chance(chance)) {
                val (kind, why) = when (prev.cap) {
                    NONE -> if (rng.chance(0.65)) SOFT to (if (dominant) "one club has won three titles in a row, and the owners want a more even league" else "wages keep climbing, so the owners bring in a soft cap with a luxury tax")
                            else HARD to (if (dominant) "one club has won three titles in a row: a hard cap is meant to spread the talent" else "the owners want wages under control and the talent spread out")
                    SOFT -> if (dominant || runaway || rng.chance(0.45)) HARD to (if (dominant) "the luxury tax did not stop one club from dominating" else "the luxury tax did not slow wages down")
                            else NONE to "the owners scrap the cap to attract the world's best players"
                    else -> if (rng.chance(0.6)) SOFT to "clubs asked for room to keep their stars together" else NONE to "the owners scrap the cap to attract the world's best players"
                }
                if (kind != prev.cap) {
                    r.cap = kind
                    notes.add("${label(prev.cap)} → ${label(kind)}: $why.")
                    setAmounts(r, mid, rng, null)
                } else setAmounts(r, mid, rng, prev)
            } else setAmounts(r, mid, rng, prev)
            // The tax rate moves on its own now and then.
            if (r.cap != NONE && r.cap == prev.cap && rng.chance(0.12)) {
                val rate = (r.taxRate + if (rng.chance(0.6)) 0.25 else -0.25).coerceIn(0.25, 2.0)
                if (rate != r.taxRate) { notes.add("Luxury tax ${pct(r.taxRate)} → ${pct(rate)} of every dollar over the line."); r.taxRate = rate }
            }
            if (r.cap != NONE && r.cap == prev.cap && prev.capAmount > 0 && kotlin.math.abs(r.capAmount / prev.capAmount - 1) >= 0.04)
                notes.add("The cap moves with wages: ${formatMoney(prev.capAmount)} → ${formatMoney(r.capAmount)}.")
            if (r.imports != prev.imports) notes.add("Imports on a roster (substitutes included): ${imp(prev.imports)} → ${imp(r.imports)}, as announced in ${season - 1}.")
            r.note = notes.joinToString(" ")
            w.leagueRules.add(r)
            if (notes.isNotEmpty() && (r.cap != prev.cap || r.taxRate != prev.taxRate)) announce(w, lg, r, prev)
            if (r.imports != prev.imports) importsInForce(w, lg, r, prev.imports)
            reviewImports(w, lg, r, prev)
        }
    }

    private fun pct(x: Double) = "${(x * 100).roundToLong()}%"
    private fun imp(n: Int) = if (n < 0) "no limit" else "$n"

    /** Share of the roster places of a league's clubs held by imports. */
    fun importShare(w: World, lg: League): Double {
        var imp = 0; var all = 0
        for (tid in lg.teamIds) {
            val t = w.teams.getOrNull(tid) ?: continue
            if (!t.active || t.leagueId != lg.id) continue
            for (pid in t.roster) { val p = w.players[pid]; if (p.retired || p.teamId != t.id) continue; all++; if (Imports.isImport(w, p, t)) imp++ }
        }
        return if (all == 0) 0.0 else imp.toDouble() / all
    }

    /**
     * The league reviews its import limit now and then (2, 3, 4, 5 or no limit, one step at a time), and announces the
     * change a season ahead so the clubs can plan: stricter when imports crowd out the region's own players, looser
     * when the league wants stars from abroad to raise its level (a region well below the best) or has too few players
     * of its own.
     */
    private fun reviewImports(w: World, lg: League, r: LeagueRules, prev: LeagueRules?) {
        if (lg.academy) return
        val rng = Rng.derive(w.seed, "import-review", lg.id, r.season)
        val share = importShare(w, lg)
        val steps = Imports.STEPS
        val at = steps.indexOf(r.imports).let { if (it < 0) steps.indexOf(if (r.imports < 0) -1 else 2).coerceAtLeast(0) else it }
        val crowded = r.imports !in 0..2 && share >= (if (r.imports < 0) 0.3 else 0.25)
        val gap = lg.teamIds.firstNotNullOfOrNull { w.teams.getOrNull(it)?.takeIf { t -> t.active } }?.let { Nations.regionGap(w, it) } ?: 0.0
        val wantsStars = gap <= -4.0
        val chance = (if (lg.tier == 1) 0.08 else 0.05) + (if (crowded) 0.12 else 0.0) + (if (wantsStars && at < steps.size - 1) 0.05 else 0.0)
        if (prev?.importsNext?.let { it != -2 } == true || !rng.chance(chance)) return
        val tighten = when {
            at == 0 -> false
            at == steps.size - 1 -> true
            crowded -> true
            wantsStars -> rng.chance(0.25)
            else -> rng.chance(0.5)
        }
        val next = steps[if (tighten) at - 1 else at + 1]
        val why = if (tighten) (if (crowded) "imports hold ${(share * 100).roundToLong()}% of the roster places, and the league wants room for players from its own region" else "the owners want the region's own talent to develop")
            else (if (wantsStars) "the league wants players from abroad to raise its level against the strongest regions" else "the clubs asked for a wider choice of players")
        r.importsNext = next
        r.note = (r.note + " From ${r.season + 1}: imports on a roster ${imp(r.imports)} → ${imp(next)} ($why).").trim()
        val title = "${lg.short} ${if (next < 0) "scraps its import limit" else if (tighten) "cuts its import limit to $next" else "raises its import limit to $next"} from ${r.season + 1}"
        val body = "Announced for ${r.season + 1}: ${Imports.capText(next)}${if (next >= 0) " (substitutes included)" else ""}, after ${Imports.capText(r.imports)} in ${r.season}: $why. A player counts as local with a nationality of the region (five seasons at clubs in a country earn its nationality)." +
            (if (tighten) " Clubs over the new limit keep their contracts but cannot sign or renew another import until they are under it." else "")
        w.news.add(News(w.day, title, body, lg.teamIds.take(12)))
        for (tid in lg.teamIds) if (w.isUserTeam(tid)) { w.inbox.add(Message(w.day, lg.short, title, body)); break }
    }

    /**
     * A new import limit takes effect: the user hears where their roster stands, and AI clubs over a stricter limit list
     * the imports they can spare (not in the lineup, the weakest first) so other clubs can buy them.
     */
    private fun importsInForce(w: World, lg: League, r: LeagueRules, before: Int) {
        if (r.imports < 0) return
        for (tid in lg.teamIds) {
            val team = w.teams.getOrNull(tid) ?: continue
            if (!team.active || team.leagueId != lg.id) continue
            val over = Imports.onRoster(w, team) - r.imports
            if (over <= 0) continue
            if (w.isUserTeam(team.id)) {
                w.inbox.add(Message(w.day, lg.short, "Over the import limit", "${lg.short} now allows ${r.imports} import${if (r.imports == 1) "" else "s"} on a roster (${imp(before)} last season) and ${team.name} have ${r.imports + over}. " +
                    "The contracts stand, but only ${r.imports} can play in a lineup and no import can be signed or renewed until the roster is within the limit."))
                continue
            }
            val spare = team.roster.map { w.players[it] }.filter { !it.retired && it.teamId == team.id && it.id !in team.lineup && Imports.isImport(w, it, team) }.sortedBy { it.ca }.take(over)
            for (p in spare) p.listed = true
        }
    }

    private fun setAmounts(r: LeagueRules, mid: Double, rng: Rng, prev: LeagueRules?) {
        if (r.cap == NONE || mid <= 0) { r.capAmount = 0.0; r.taxLine = 0.0; r.taxRate = 0.0; return }
        val target = when (r.cap) { SOFT -> mid * 1.3; else -> mid * 1.45 }
        // A cap follows the league's wages, a few percent a year at most.
        r.capAmount = round(if (prev != null && prev.capAmount > 0 && prev.cap == r.cap) prev.capAmount * (target / prev.capAmount).coerceIn(0.95, 1.1) else target)
        if (prev == null || prev.cap != r.cap || r.taxRate <= 0) r.taxRate = when (r.cap) { SOFT -> rng.pick(listOf(0.5, 0.75, 1.0, 1.5)); else -> rng.pick(listOf(0.5, 0.75)) }
        r.taxLine = if (r.cap == SOFT) r.capAmount else round(r.capAmount * 0.88)
    }

    /** The commissioner changes a league's cap for the season being played (amounts from the league's wages). */
    fun setByCommissioner(w: World, leagueId: Int, kind: String) {
        val lg = w.leagues.getOrNull(leagueId) ?: return
        val r = rules(w, leagueId, w.season) ?: run { plan(w, w.season); rules(w, leagueId, w.season) } ?: return
        if (r.cap == kind) return
        val prev = LeagueRules(r.leagueId, r.season, r.cap, r.capAmount, r.taxLine, r.taxRate, r.imports, r.roster)
        r.cap = kind
        setAmounts(r, median(w, lg), Rng.derive(w.seed, "salary-cap-commissioner", leagueId, w.season, w.day), null)
        r.note = (r.note + " ${label(prev.cap)} → ${label(kind)}: set by the commissioner.").trim()
        announce(w, lg, r, prev)
    }

    private fun announce(w: World, lg: League, r: LeagueRules, prev: LeagueRules) {
        val title = when {
            r.cap != prev.cap && r.cap == NONE -> "${lg.short} scraps its salary cap"
            r.cap != prev.cap -> "${lg.short} brings in a ${if (r.cap == HARD) "hard" else "soft"} salary cap"
            else -> "${lg.short} changes its luxury tax"
        }
        val body = "${r.note} " + when (r.cap) {
            NONE -> "From ${r.season}, clubs may pay what they like."
            SOFT -> "From ${r.season}: a soft cap of ${formatMoney(r.capAmount)} in player wages; clubs over it pay ${pct(r.taxRate)} of the excess as luxury tax, shared by the clubs under it."
            else -> "From ${r.season}: a hard cap of ${formatMoney(r.capAmount)} in player wages (contracts signed before stay), with a ${pct(r.taxRate)} luxury tax above ${formatMoney(r.taxLine)}."
        }
        w.news.add(News(w.day, title, body.trim(), lg.teamIds.take(12)))
        for (tid in lg.teamIds) if (w.isUserTeam(tid)) { w.inbox.add(Message(w.day, lg.short, title, body.trim())); break }
    }

    /** End of the season: the luxury tax is collected and shared by the clubs under the line. */
    fun seasonEnd(w: World) {
        val season = w.season
        for (lg in w.leagues) {
            val r = rules(w, lg.id, season) ?: continue
            if (r.cap == NONE || r.taxRate <= 0 || r.taxLine <= 0 || r.taxCollected > 0) continue
            val teams = lg.teamIds.mapNotNull { w.teams.getOrNull(it) }.filter { it.active && it.leagueId == lg.id }
            val payers = ArrayList<Pair<Team, Double>>()
            for (t in teams) {
                val over = payroll(w, t) - r.taxLine
                if (over > 0) payers.add(t to over * r.taxRate)
            }
            if (payers.isEmpty()) continue
            val total = payers.sumOf { it.second }
            val under = teams.filter { t -> payers.none { it.first.id == t.id } }
            for ((t, tax) in payers) {
                Economy.ledger(w, w.orgs[t.orgId], "luxury-tax", -tax, "${lg.short} luxury tax $season")
                w.capTax["$season:${t.id}"] = tax
            }
            if (under.isNotEmpty()) {
                val share = total / under.size
                for (t in under) {
                    Economy.ledger(w, w.orgs[t.orgId], "tax-share", share, "${lg.short} luxury tax share $season")
                    w.capTax["$season:${t.id}"] = -share
                }
            }
            r.taxCollected = total
            val names = payers.sortedByDescending { it.second }.joinToString { "${it.first.name} ${formatMoney(it.second)}" }
            w.news.add(News(w.day, "${lg.short} luxury tax: ${payers.size} club${if (payers.size > 1) "s" else ""} pay ${formatMoney(total)}", "Over the ${formatMoney(r.taxLine)} line in $season: $names." +
                (if (under.isNotEmpty()) " The ${under.size} clubs under it get ${formatMoney(total / under.size)} each." else ""), payers.map { it.first.id }))
        }
    }
}
