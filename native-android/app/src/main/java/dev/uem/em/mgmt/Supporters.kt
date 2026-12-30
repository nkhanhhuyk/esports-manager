package dev.uem.em.mgmt

import dev.uem.em.core.clamp
import dev.uem.em.model.CompTier
import dev.uem.em.model.Competition
import dev.uem.em.model.Message
import dev.uem.em.model.Org
import dev.uem.em.model.Registration
import dev.uem.em.model.Team
import dev.uem.em.model.World
import dev.uem.em.titles.Catalogue

/**
 * Supporters by segment (as in the web version's fan segments): core fans are loyal and buy
 * merchandise, casual fans follow results, local fans follow the league, international fans follow
 * international events. Also competition registration: rosters are registered when a competition
 * starts; later signings use one of two amendments per competition.
 */
object Supporters {
    val SEGMENTS = listOf("Core", "Casual", "Local", "International")

    fun ensure(org: Org) {
        if (org.fanSeg.size == 4) return
        val f = org.fans
        org.fanSeg = doubleArrayOf(f * 0.25, f * 0.5, f * 0.15, f * 0.10)
    }

    private fun sync(org: Org) { org.fans = org.fanSeg.sum() }

    /**
     * How many supporters an organisation's market holds: its reputation and its region's economy (the scale new
     * organisations start on, about two and a half times it), how popular its games are there and how many divisions it
     * runs. Fan bases grow toward it, more slowly as they near it, and drift back down when above it, so a dominant
     * club's following (and the merchandise, events and streams that follow it) no longer compounds for ever: before,
     * a club winning most of its games gained about a third more casual fans every year without end.
     */
    fun market(w: World, org: Org): Double {
        var divisions = 0
        var pop = 0.0
        for (tid in org.teams) {
            val t = w.teams[tid]
            if (!t.active || t.nationalOf.isNotEmpty() || t.parentId >= 0) continue
            divisions++; pop += Economy.pop(t.titleId, t.region)
        }
        val avg = if (divisions == 0) 40.0 else pop / divisions
        val base = Math.pow(org.rep.coerceIn(1.0, 99.0), 2.2) * 40 * dev.uem.em.data.GameData.economy(org.region)
        return (base * 2.5 + 60_000) * (0.5 + avg / 100) * (1 + 0.4 * maxOf(0, divisions - 1))
    }

    /** Room left in the organisation's market: 1 when empty, 0 when full, below 0 when over it (down to -1). */
    fun room(w: World, org: Org): Double = (1 - org.fans / market(w, org).coerceAtLeast(1.0)).coerceIn(-1.0, 1.0)

    /** Every segment changes by the fraction [g]: gains shrink as the market fills (none above it), losses apply in full. */
    fun scale(w: World, org: Org, g: Double) {
        ensure(org)
        val f = 1 + (if (g > 0) g * room(w, org).coerceAtLeast(0.0) else g)
        for (i in org.fanSeg.indices) org.fanSeg[i] *= f
        sync(org)
    }

    /** New supporters into segment [i] (0 core, 1 casual, 2 local, 3 international), fewer as the market fills. */
    fun add(w: World, org: Org, i: Int, n: Double) {
        ensure(org)
        org.fanSeg[i] += n * room(w, org).coerceAtLeast(0.0)
        sync(org)
    }

    /** The fan base set to [total] (database editor), keeping its mix of segments. */
    /** Two organisations become one: so do their supporters. */
    fun join(into: Org, from: Org) {
        ensure(into); ensure(from)
        for (i in into.fanSeg.indices) { into.fanSeg[i] += from.fanSeg[i]; from.fanSeg[i] = 0.0 }
        sync(into); sync(from)
    }

    fun setTotal(org: Org, total: Double) {
        ensure(org)
        val s = org.fanSeg.sum()
        if (s > 0) for (i in org.fanSeg.indices) org.fanSeg[i] *= total / s else org.fanSeg = doubleArrayOf(total * 0.25, total * 0.5, total * 0.15, total * 0.10)
        sync(org)
    }

    /** Monthly: segments follow last month's results and reputation. */
    fun monthly(w: World) {
        val since = w.day - 31
        // Each organisation's results last month, in one pass over the fixtures (was one pass per organisation).
        val wins = HashMap<Int, Int>(); val games = HashMap<Int, Int>()
        for (f in w.fixtures) {
            if (!f.done || f.day <= since || f.winner < 0) continue
            val oa = w.teams[f.a].orgId; val ob = w.teams[f.b].orgId
            games.merge(oa, 1, Int::plus); if (ob != oa) games.merge(ob, 1, Int::plus)
            wins.merge(w.teams[f.winner].orgId, 1, Int::plus)
        }
        for (org in w.orgs) {
            if (org.teams.none { w.teams[it].active && w.teams[it].nationalOf.isEmpty() }) continue
            val g = games[org.id] ?: 0
            val form=if (g==0) 0.0 else (wins[org.id] ?: 0).toDouble()/g-.5
            monthlyFor(w,org,form)
            if (g>=3) Identity.results(w,org,form)
        }
    }

    /**
     * One organisation's month with last month's form (share of games won minus a half): core fans grow with
     * reputation, casual fans follow results, local fans the league, international fans fade between international
     * events. Gains slow as the market fills and turn into a slow decline above it; losses apply in full.
     */
    fun monthlyFor(w: World, org: Org, form: Double) {
        ensure(org)
        val market = market(w, org).coerceAtLeast(1.0)
        val room = (1 - org.fans / market).coerceIn(-1.0, 1.0)
        fun grow(i: Int, g: Double) { org.fanSeg[i] *= 1 + (if (g > 0) g * room else g) }
        grow(0, 0.004 + org.rep / 40000)
        grow(1, clamp(form * 0.08, -0.1, 0.1))
        grow(2, form * 0.03)
        grow(3, -0.005)
        // Far above the market (careers from before the ceiling): the excess fades by up to 3% a month.
        val over = org.fans / market - 1
        if (over > 0) { val f = 1 - 0.03 * minOf(1.0, over); for (i in org.fanSeg.indices) org.fanSeg[i] *= f }
        sync(org)
    }

    fun onCompetitionFinished(w: World, c: Competition) {
        c.placements.forEachIndexed { i, tid ->
            if (i > 7) return@forEachIndexed
            val org = w.orgs[w.teams[tid].orgId]
            ensure(org)
            val boost = (if (i == 0) 1.0 else if (i < 4) 0.4 else 0.15) * room(w, org).coerceAtLeast(0.0)
            when (c.tier) {
                CompTier.WORLDS, CompTier.INTERNATIONAL -> org.fanSeg[3] *= 1 + 0.12 * boost
                CompTier.LEAGUE -> { org.fanSeg[2] *= 1 + 0.06 * boost; org.fanSeg[0] *= 1 + 0.02 * boost }
                else -> {}
            }
            sync(org)
        }
    }

    /** Merchandise per month from the segments. */
    fun merchandise(org: Org, econ: Double): Double {
        ensure(org)
        return (org.fanSeg[0] * 0.03 + org.fanSeg[1] * 0.006 + org.fanSeg[2] * 0.012 + org.fanSeg[3] * 0.008) * (0.4 + econ) * (0.6 + org.rep / 250)
    }

    // ------------------------------------------------------------------ registration

    fun register(w: World, c: Competition) {
        // (Nobody is registered for a farewell match: players who have stopped take part.)
        if (Farewells.isMatch(c)) return
        val t = Catalogue.get(c.titleId)
        for (tid in c.teamIds) {
            val team = w.teams[tid]
            // Only players eligible under the event's rules (amateur status, enrolment, age, specialized circuit) are registered.
            // All-star squads register every all-star (they all play: see comp.AllStars.rotation).
            val cap = if (team.nationalOf.startsWith("*")) team.roster.size else t.teamSize + 4
            c.registrations[tid] = Registration(team.roster.filter { !w.players[it].retired && Circuits.eligible(w, c, w.players[it]) == null }.sortedByDescending { w.players[it].ca }.take(cap).let { dev.uem.em.model.IntList.of(it) })
        }
    }

    /** The lineup a team may field in a competition: unregistered players are replaced by registered ones, or registered with an amendment. */
    fun lineupFor(w: World, c: Competition, team: Team, lineup: List<Int>): List<Int> {
        val reg = c.registrations[team.id] ?: return lineup
        if (lineup.all { it < 0 || it in reg.players }) return lineup
        val t = Catalogue.get(team.titleId)
        val out = lineup.toMutableList()
        for (i in out.indices) {
            val pid = out[i]
            if (pid < 0 || pid in reg.players) continue
            // A registered substitute who plays the position (main, then second); one out of position only as a last resort.
            val role = t.lineupRoles[i]
            val subs = reg.players.filter { it in team.roster && it !in out && dev.uem.em.sim.Lineups.available(w, w.players[it], team) && Circuits.eligible(w, c, w.players[it]) == null }
                .sortedWith(compareBy<Int>({ dev.uem.em.sim.Subs.tier(w.players[it], role.id) }, { -dev.uem.em.sim.Ratings.effectiveness(w.players[it], t, role) }))
            val inPos = subs.firstOrNull { dev.uem.em.sim.Subs.plays(w.players[it], role.id) }
            val sub = inPos ?: subs.firstOrNull()
            if (inPos != null && (reg.amendments >= 2 || w.players[inPos].ca >= w.players[pid].ca - 3 || Circuits.eligible(w, c, w.players[pid]) != null)) out[i] = inPos
            else if (reg.amendments < 2 && Circuits.eligible(w, c, w.players[pid]) == null) {
                reg.players.add(pid)
                reg.amendments++
                if (w.isMine(team.id)) w.inbox.add(Message(w.day, c.short, "Registration amended: ${w.players[pid].handle}", "${w.players[pid].handle} was registered for ${c.name} (amendment ${reg.amendments} of 2)."))
            } else if (sub != null) out[i] = sub
        }
        return out
    }
}
