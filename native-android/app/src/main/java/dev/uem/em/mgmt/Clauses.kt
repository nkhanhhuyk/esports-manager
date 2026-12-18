package dev.uem.em.mgmt

import dev.uem.em.core.Rng
import dev.uem.em.core.clamp
import dev.uem.em.model.Player
import dev.uem.em.model.Team
import dev.uem.em.model.World
import kotlin.math.roundToInt

/**
 * Contract clauses (the owner's 17 Dec 2026 batch): a signing bonus paid when the contract is signed, a performance
 * bonus paid for each trophy the club wins and each individual award the player wins while the contract runs, and a
 * release clause: a fee for which any club may sign the player in a transfer window without the selling club's
 * agreement (the player must still agree personal terms, and a player who joined less than a season ago cannot be
 * bought out yet).
 *
 * Players weigh the terms: a bigger signing bonus is worth its extra spread over the contract's seasons, a
 * performance bonus about half of it each season (about one trophy or award every two seasons), and a low release
 * clause makes a player accept a little less salary (up to 8%, most for players who want development or money: a
 * low clause lets them move on). AI clubs agree clauses too: a performance bonus in about 40% of their contracts and
 * a release clause in about 30%, which other clubs, the user's included, can trigger.
 */
object Clauses {
    /** The usual signing bonus, a share of a season's salary (every signing cost this before clauses existed). */
    const val USUAL_SIGNING = 0.05
    /** Trophies and individual awards a player counts on each season when weighing a performance bonus. */
    const val EXPECTED_BONUSES = 0.5
    /** The most a low release clause takes off the salary a player asks. */
    const val CLAUSE_DISCOUNT = 0.08
    /** AI clubs pay a release clause of at most this many times the player's value. */
    const val CLAUSE_MAX_VALUE = 1.6

    /** Agreed terms besides salary and length: signing bonus (paid once), performance bonus (per trophy or award), release clause (0: none). */
    data class Terms(val signing: Double, val perf: Double = 0.0, val buyout: Double = 0.0) {
        companion object {
            /** The terms every contract had before clauses: the usual signing bonus and nothing else. */
            fun usual(salary: Double) = Terms(salary * USUAL_SIGNING)
            val NONE = Terms(0.0)
        }
    }

    /** What the extras are worth to the player each season beyond the salary (the usual signing bonus counts as nothing extra). */
    fun extraPerSeason(salary: Double, years: Int, t: Terms, usualSigning: Double = salary * USUAL_SIGNING): Double =
        (t.signing - usualSigning) / maxOf(1, years) + t.perf * EXPECTED_BONUSES

    /** How much less salary a release clause of [buyout] makes the player accept (a share of what they ask; 0 without a clause). */
    fun clauseDiscount(w: World, p: Player, value: Double, buyout: Double): Double {
        if (buyout <= 0 || value <= 0) return 0.0
        val low = clamp((3 * value - buyout) / (2 * value), 0.0, 1.0)
        val keen = clamp((Ambitions.weight(w, p, "growth") + Ambitions.weight(w, p, "money")) / 40.0, 0.25, 1.0)
        return CLAUSE_DISCOUNT * low * keen
    }

    /** The player's market value once signed to [team] for [years] seasons: release clauses are set against it. */
    fun valueSigned(w: World, p: Player, team: Team, years: Int): Double = Economy.valueWith(w, p, team.region, maxOf(0, years - 1))

    /**
     * How the player sees an offer: salary plus what the extras are worth each season, against what they ask less the
     * release clause's discount (1.0: exactly what they ask). [usualSigning] is the signing bonus they expect anyway
     * (none after a transfer, whose fee goes to the selling club).
     */
    fun ratio(w: World, p: Player, team: Team, salary: Double, years: Int, ask: Double, t: Terms, usualSigning: Double = salary * USUAL_SIGNING): Double {
        val worth = salary + extraPerSeason(salary, years, t, usualSigning)
        val discount = clauseDiscount(w, p, valueSigned(w, p, team, years), t.buyout)
        return worth / maxOf(1.0, ask * (1 - discount))
    }

    /** The agreed clauses go on the player (with the contract's salary and length). */
    fun apply(p: Player, t: Terms) { p.buyout = t.buyout; p.perfBonus = t.perf }

    /** A departure or a new contract without clauses. */
    fun clear(p: Player) { p.buyout = 0.0; p.perfBonus = 0.0 }

    /** An AI club's terms: the usual signing bonus; a performance bonus in about 40% of contracts, a release clause in about 30%. */
    fun ai(w: World, p: Player, team: Team, salary: Double, years: Int): Terms {
        val rng = Rng.derive(w.seed, "terms", p.id, team.id, w.day)
        val perf = if (rng.chance(0.4)) (salary * rng.float(0.02, 0.10) / 500).roundToInt() * 500.0 else 0.0
        val buyout = if (rng.chance(0.3)) (valueSigned(w, p, team, years) * rng.float(1.6, 3.0) / 10000).roundToInt().coerceAtLeast(1) * 10000.0 else 0.0
        return Terms(salary * USUAL_SIGNING, perf, buyout)
    }

    /** A release clause [buyer] may pay for [p] (0: none, or not one an AI club would pay: too dear or beyond its budget). */
    fun aiWouldPay(w: World, p: Player, budget: Double): Double {
        if (p.buyout <= 0 || p.buyout > budget) return 0.0
        return if (p.buyout <= Economy.marketValue(w, p) * CLAUSE_MAX_VALUE) p.buyout else 0.0
    }

    /** Performance bonuses for a club trophy (call when [champ] wins a competition): every player on its roster with one is paid. */
    fun onTrophy(w: World, champ: Team, compName: String) {
        TransferTerms.trophy(w,champ)
        if (champ.nationalOf.isNotEmpty() || champ.kind.isNotEmpty()) return
        val org = w.orgs.getOrNull(champ.orgId) ?: return
        for (pid in champ.roster) {
            val p = w.players.getOrNull(pid) ?: continue
            if (p.perfBonus <= 0 || p.retired || p.teamId != champ.id) continue
            Economy.ledger(w, org, "bonus", -p.perfBonus, "Performance bonus: ${p.handle} ($compName)")
        }
    }

    /**
     * Daily: performance bonuses for the individual awards given since the last check, each paid once by the club the
     * player is at. An older save starts counting from now (no back pay for awards given before clauses existed).
     */
    fun daily(w: World) {
        if (w.bonusAwards < 0 || w.bonusAwards > w.awards.size) { w.bonusAwards = w.awards.size; return }
        while (w.bonusAwards < w.awards.size) {
            val a = w.awards[w.bonusAwards++]
            val p = w.players.getOrNull(a.playerId) ?: continue
            if (p.perfBonus <= 0 || p.retired) continue
            if (w.teams.getOrNull(a.teamId)?.nationalOf?.isNotEmpty() == true) continue
            val team = w.teams.getOrNull(p.teamId) ?: continue
            if (team.kind.isNotEmpty() || team.nationalOf.isNotEmpty()) continue
            Economy.ledger(w, w.orgs[team.orgId], "bonus", -p.perfBonus, "Performance bonus: ${p.handle} (${a.name})")
        }
    }

    /** The clauses of the contract in force, in words ("" without any). */
    fun describe(p: Player, money: (Double) -> String): String = listOfNotNull(
        if (p.buyout > 0) "release clause ${money(p.buyout)}" else null,
        if (p.perfBonus > 0) "performance bonus ${money(p.perfBonus)} per trophy or award" else null,
    ).joinToString(" · ")
}
