package dev.uem.em.mgmt

import dev.uem.em.core.Dates
import dev.uem.em.core.Rng
import dev.uem.em.core.counted
import dev.uem.em.data.GameData
import dev.uem.em.model.Message
import dev.uem.em.model.Player
import dev.uem.em.model.Team
import dev.uem.em.model.World
import dev.uem.em.sim.Ratings
import dev.uem.em.titles.Catalogue
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlinx.serialization.Serializable

/** Somebody at an open trial: the position they played, their marks (times ten) in the two scrims, and whether they signed. */
@Serializable
class TrialGuest(val playerId: Int, val role: String, val first: Int, val second: Int, var signed: Boolean = false)

/** An open trial weekend of an amateur club of yours: booked for a Saturday, for one position ("" every position); nobody is on the list before the day. */
@Serializable
class OpenTrial(val teamId: Int, val titleId: String, val booked: Int, val day: Int, val role: String, val cost: Double, var guests: List<TrialGuest> = emptyList())

/**
 * Open trials (one of the suggestions of 25 Dec 2026): an amateur club of yours rents a room for a Saturday and invites
 * whoever wants to come. The local prospects without a club turn up, and a few nobody had heard of; they play two scrims in
 * mixed teams, your coaches mark them, and until the next Saturday you can sign whom you like on the spot. Two scrims say
 * something, not everything: a good mark can be a good day.
 */
object OpenTrials {
    /** Days between two trials of a club, and how long the guests wait for an answer. */
    const val PAUSE = 56
    const val STAY = 7

    /** The first Saturday at least [ahead] days from now. */
    private fun saturday(from: Int, ahead: Int): Int { var d = from + ahead; while (Dates.dow(d) != 6) d++; return d }
    /** This weekend's Saturday (at least two days to spread the word), and the one two weeks later. */
    fun days(w: World): List<Int> = saturday(w.day, 2).let { listOf(it, it + 14) }

    fun last(w: World, team: Team): OpenTrial? = w.openTrials.lastOrNull { it.teamId == team.id }
    /** A trial still to come, or whose guests still wait for an answer. */
    fun current(w: World, team: Team): OpenTrial? = last(w, team)?.takeIf { w.day <= it.day + STAY }
    fun waiting(w: World, t: OpenTrial): Boolean = t.guests.isNotEmpty() && w.day <= t.day + STAY

    /** Room, posters and drinks: more for a club people know. */
    fun cost(w: World, team: Team): Double {
        val org = w.orgs[team.orgId]
        return (((400 + (org.fans * 0.03).coerceAtMost(2_600.0)) * (0.5 + 0.5 * GameData.economy(team.region))) / 50).roundToInt() * 50.0
    }

    /** Why this club cannot hold a trial now; null: it can. */
    fun blocked(w: World, team: Team): String? {
        if (!AmateurJobs.runs(w, team)) return "Open trials are held by amateur clubs."
        val l = last(w, team)
        if (l != null && l.guests.isEmpty() && l.day >= w.day) return "The next trial is on ${Dates.format(l.day)}."
        if (l != null && w.day < l.day + PAUSE) return "The last trial was on ${Dates.format(l.day)}: the next one can be announced from ${Dates.format(l.day + PAUSE)}."
        if (w.orgs[team.orgId].balance < cost(w, team)) return "The club cannot pay for the room."
        return null
    }

    fun book(w: World, team: Team, role: String, day: Int): Boolean {
        if (blocked(w, team) != null || day !in days(w)) return false
        val price = cost(w, team)
        Economy.ledger(w, w.orgs[team.orgId], "facility", -price, "Open trial: ${team.name}")
        w.openTrials.add(OpenTrial(team.id, team.titleId, w.day, day, role, price))
        while (w.openTrials.size > 12) w.openTrials.removeAt(0)
        return true
    }

    fun daily(w: World) {
        for (i in w.openTrials.indices) { val t = w.openTrials[i]; if (t.guests.isEmpty() && t.day <= w.day && t.day > w.day - 3) hold(w, t) }
    }

    private fun hold(w: World, trial: OpenTrial) {
        val team = w.teams[trial.teamId]
        val t = Catalogue.get(trial.titleId)
        // (The club turned professional or was left in the meantime: no trial, the money is gone.)
        if (!AmateurJobs.runs(w, team)) return
        val rng = Rng.derive(w.seed, "open-trial", team.id, trial.day)
        val fans = w.orgs[team.orgId].fans
        // Two weeks' notice bring a few more; so does a name.
        val n = (t.teamSize * 2 + ln(1 + fans / 1_500.0) * 2 + (if (trial.day - trial.booked >= 14) 3 else 0) + rng.int(-1, 2)).roundToInt().coerceIn(t.teamSize * 2, t.teamSize * 2 + 8)
        val came = ArrayList<Pair<Player, String>>()
        for (k in 0 until n) {
            val role = if (trial.role.isNotEmpty() && (k % 5 < 3)) trial.role else t.lineup[k % t.lineup.size]
            guest(w, team, role, came.mapTo(HashSet()) { it.first.id }, rng)?.let { came.add(it to role) }
        }
        if (came.isEmpty()) return
        val level = came.associate { (p, r) -> p.id to Ratings.effectiveness(p, t, t.role(r)) }
        val mean = level.values.average()
        fun mark(id: Int) = (10 * (6.4 + (level.getValue(id) - mean) * 0.13 + rng.normal(0.0, 0.75))).roundToInt().coerceIn(30, 99)
        trial.guests = came.map { (p, r) ->
            w.scouting[p.id] = maxOf(w.scouting[p.id] ?: 0, 60)
            TrialGuest(p.id, r, mark(p.id), mark(p.id))
        }.sortedByDescending { it.first + it.second }
        val best = trial.guests.take(3).joinToString(", ") { g -> "${w.players[g.playerId].handle} (${t.role(g.role).name}, ${text(g)})" }
        w.inbox.add(Message(w.day, "Head coach", "Open trial: ${counted(came.size, "player")} came", "They played two scrims in mixed teams. The best marks: $best. " +
            "You can sign any of them until ${Dates.format(trial.day + STAY)}, on the page of the trial (Squad, Open trial)."))
    }

    fun wrote(m: Message): Boolean = m.from == "Head coach" && m.subject.startsWith("Open trial: ")

    /** The mean of the two marks, as the coaches write it. */
    fun text(g: TrialGuest): String = "%.1f".format((g.first + g.second) / 20.0)

    /** Somebody without a club from the neighbourhood: one the scene knows, or a new face. */
    private fun guest(w: World, team: Team, role: String, taken: Set<Int>, rng: Rng): Player? {
        val t = Catalogue.get(team.titleId)
        val at = Amateur.clubOf(w, team)
        val slot = t.lineup.indexOf(role).coerceAtLeast(0)
        if (at != null) {
            val pool = Amateur.pool(w, team.titleId)
            val known = (0 until pool.size).filter { i ->
                pool.scene[i] == at.first && pool.club[i] == -1 && pool.role[i] == slot && pool.pid[i] != -2 && Dates.ageAt(pool.birth[i], w.day) in t.minAge..23 &&
                    (pool.pid[i] < 0 || w.players[pool.pid[i]].let { free(w, it) && it.id !in taken && it.id !in team.roster })
            }
            if (known.isNotEmpty() && rng.chance(0.6)) return Amateur.materialize(w, pool, rng.pick(known))
            return Amateur.materialize(w, pool, Amateur.walkIn(w, at.first, at.second, slot, rng))
        }
        // (A club without a national league of its own: the region's circuit. Its free agents, or somebody new from its country.)
        val home = Amateur.home(w, team)
        val known = w.players.filter { it.titleId == team.titleId && it.mainRole == role && home in it.nats() && free(w, it) && it.id !in taken && it.ca < 64 && Dates.ageAt(it.birth, w.day) in t.minAge..23 }
        if (known.isNotEmpty() && rng.chance(0.6)) return rng.pick(known)
        val ctx = dev.uem.em.gen.GenCtx(w, rng).also { g -> for (p in w.players) g.handles.add(p.handle.lowercase()) }
        return dev.uem.em.gen.PlayerGen.generate(ctx, team.titleId, role, home, rng.int(maxOf(15, t.minAge), 20), dev.uem.em.core.clamp(44 + rng.normal(0.0, 6.0), 24.0, 62.0), rng.float(2.0, 20.0)).also { it.amateur = true; it.salary = 0.0; it.contractEnd = 0 }
    }

    private fun free(w: World, p: Player) = !p.retired && p.teamId < 0 && p.preContractTeam < 0 && p.injuryUntil <= w.day && AmateurJobs.blocks(w, p) == null

    /** What a guest asks for, and for how long they sign. */
    fun years(w: World, p: Player) = if (Dates.ageAt(p.birth, w.day) <= 18) 3 else 2
    fun sign(w: World, trial: OpenTrial, g: TrialGuest): Market.Reply {
        if (!waiting(w, trial)) return Market.Reply(false, "The trial is over: the guests have gone home.")
        val p = w.players[g.playerId]; val team = w.teams[trial.teamId]
        val r = Market.offerContract(w, p.id, team.id, Market.asking(w, team, p), years(w, p), keen = true)
        if (r.ok) g.signed = true
        return r
    }
}
