package dev.uem.em.sim

import dev.uem.em.core.Dates
import dev.uem.em.model.Player
import dev.uem.em.model.Team
import dev.uem.em.model.World
import dev.uem.em.model.openLine
import dev.uem.em.titles.Catalogue

/** Lineup selection: greedy maximum-effectiveness assignment of available players to positions. */
object Lineups {
    /**
     * Whether [p] can play today. A work visa is for the country of a player's club: for their nation ([team] a national team) they
     * play while it is under way, but not for a league's or a region's all-stars ("*…"), who stand for their clubs.
     */
    fun available(w: World, p: Player, team: Team? = null) = (!p.retired || team != null && dev.uem.em.mgmt.Farewells.isSide(team)) && p.injuryUntil <= w.day && (p.visaUntil <= w.day || team != null && team.nationalOf.isNotEmpty() && !team.nationalOf.startsWith("*"))

    /**
     * The coach's lineup: every position goes to a player whose main position it is, else one who lists
     * it as his second; a player out of position only when nobody available plays it at all. Within
     * those, the best fit for the position (ability there, character pool, freshness); the league's
     * import limit holds throughout. Between players of one position the one who completes the lineup may start
     * ahead of a slightly better one: synergy counts in every match (see [LineupFit]).
     */
    fun auto(w: World, team: Team): MutableList<Int> {
        val t = Catalogue.get(team.titleId)
        var players = team.roster.map { w.players[it] }.filter { available(w, it, team) && Dates.ageAt(it.birth, w.day) >= t.minAge }
        if (players.size < t.teamSize) players = team.roster.map { w.players[it] }.filter { !it.retired }
        return choose(w, team, players)
    }

    /** From so many games for the team in a season a coach reads how somebody plays. */
    private const val SEEN = 5

    /**
     * What somebody's games for the team this season say beyond their ability, in points of it: the better they played, the oftener they were a series' MVP and the
     * more games it was, the more. Null before [SEEN] games.
     */
    fun merit(w: World, team: Team, p: Player): Double? {
        val l = p.stats.openLine(w.season, team.titleId, team.id)?.takeIf { it.gp >= SEEN } ?: return null
        return (l.gp / (l.gp + 12.0) * ((l.ratingSum / l.gp - 1) * 60 + 25.0 * l.mvps / l.gp)).coerceIn(-10.0, 20.0)
    }

    /**
     * Two who have both played a position for the team this season are compared by how they played too (30 Dec 2026, the owner: an academy player came up, won the
     * MSI as its MVP and lost the place again to somebody with the bigger number). Somebody who has not played yet counts like the average of those who have.
     */
    private fun merits(w: World, team: Team, players: List<Player>): Map<Int, Double> {
        if (players.size < 2) return emptyMap()
        var out: HashMap<Int, Double>? = null
        for ((_, rivals) in players.groupBy { it.roles[0] }) {
            if (rivals.size < 2) continue
            val seen = rivals.map { merit(w, team, it) }
            if (seen.count { it != null } < 2) continue
            val mean = seen.filterNotNull().average()
            val all = out ?: HashMap<Int, Double>().also { out = it }
            for ((i, p) in rivals.withIndex()) all[p.id] = (seen[i] ?: mean) - mean
        }
        return out ?: emptyMap()
    }

    /** The lineup a coach would make of these players for the team (theirs today, or the ones it will have: see mgmt.NewYear). */
    fun choose(w: World, team: Team, players: List<Player>): MutableList<Int> {
        val t = Catalogue.get(team.titleId)
        val roles = t.lineupRoles
        class Pair(val p: Player, val ri: Int, val e: Double, val tier: Int)
        val pairs = ArrayList<Pair>(players.size * roles.size)
        val merits = merits(w, team, players)
        for (p in players) {
            val pp = if (t.characters.isNotEmpty()) Ratings.charProf(p, t, roles[0]) else null
            for (i in roles.indices) {
                val role = roles[i]
                // 0: main position, 1: second position, 2: out of position.
                val tier = if (p.roles[0] == role.id) 0 else if (p.roles.getOrNull(1) == role.id) 1 else 2
                pairs.add(Pair(p, i, Ratings.effectiveness(p, t, role, null, pp) - p.fatigue * 0.03 + (merits[p.id] ?: 0.0), tier))
            }
        }
        val slots = IntArray(roles.size) { -1 }
        val used = HashSet<Int>()
        // League import limit: once the lineup holds the allowed number of imports, other imports are skipped (a club
        // in its season of grace fields all the imports it had).
        val cap = dev.uem.em.mgmt.Imports.lineupCap(w, team)
        var imports = 0
        // Main positions first, then second positions, then (only for a slot nobody can play) anyone.
        fun pass(tier: Int) {
            for (pr in pairs.filter { it.tier <= tier }.sortedWith(compareBy<Pair> { it.tier }.thenByDescending { it.e })) {
                if (slots[pr.ri] >= 0 || pr.p.id in used) continue
                val imp = cap >= 0 && dev.uem.em.mgmt.Imports.isImport(w, pr.p, team)
                if (imp && imports >= cap) continue
                slots[pr.ri] = pr.p.id
                used.add(pr.p.id)
                if (imp) imports++
            }
        }
        pass(0); pass(1)
        // A slot still empty: move a placed player who also plays it (main or second position) and refill his
        // slot the same way, before anyone is put out of position (a second-position pick taking a main
        // player's slot left the main player's partner position to an out-of-position player).
        if (slots.any { it < 0 }) {
            val byId = players.associateBy { it.id }
            fun plays(p: Player, ri: Int) = p.roles[0] == roles[ri].id || p.roles.getOrNull(1) == roles[ri].id
            fun eff(p: Player, ri: Int) = pairs.firstOrNull { it.p.id == p.id && it.ri == ri }?.e ?: 0.0
            fun fill(ri: Int, seen: BooleanArray): Boolean {
                val free = players.filter { it.id !in used && plays(it, ri) && !(cap >= 0 && imports >= cap && dev.uem.em.mgmt.Imports.isImport(w, it, team)) }.maxByOrNull { eff(it, ri) }
                if (free != null) {
                    slots[ri] = free.id; used.add(free.id)
                    if (cap >= 0 && dev.uem.em.mgmt.Imports.isImport(w, free, team)) imports++
                    return true
                }
                for (j in slots.indices) {
                    val pid = slots[j]
                    if (j == ri || seen[j] || pid < 0 || !plays(byId[pid] ?: continue, ri)) continue
                    seen[j] = true
                    slots[ri] = pid; slots[j] = -1
                    if (fill(j, seen)) return true
                    slots[j] = pid; slots[ri] = -1
                }
                return false
            }
            for (i in slots.indices) if (slots[i] < 0) fill(i, BooleanArray(slots.size))
        }
        pass(2)
        // A slot nobody local can fill still gets the best remaining player (an empty seat is worse).
        for (i in slots.indices) if (slots[i] < 0) pairs.filter { it.ri == i && it.p.id !in used }.minWithOrNull(compareBy<Pair> { it.tier }.thenByDescending { it.e })?.let { slots[i] = it.p.id; used.add(it.p.id) }
        // Who completes the lineup best. The bench may only change it for a clear gain, so it does not go back and forth.
        val bench = players.filter { it.id !in used && t.lineup.contains(it.roles[0]) }
        if (bench.isNotEmpty() && slots.none { it < 0 }) {
            var fit = LineupFit.of(w, team, slots.toList())
            for (p in bench.sortedByDescending { it.ca }) {
                val c = fit?.change(p) ?: continue
                val out = w.players[c.replaces]
                if (c.strength + ((merits[p.id] ?: 0.0) - (merits[out.id] ?: 0.0) - (p.fatigue - out.fatigue) * 0.03) / slots.size < BENCH_GAIN) continue
                if (cap >= 0 && dev.uem.em.mgmt.Imports.isImport(w, p, team) && !dev.uem.em.mgmt.Imports.isImport(w, out, team)) {
                    if (imports >= cap) continue
                    imports++
                }
                slots[slots.indexOf(out.id)] = p.id
                fit = LineupFit.of(w, team, slots.toList())
            }
        }
        return slots.toMutableList()
    }

    /** What a substitute must add to the lineup's strength, synergy included, to start ahead of a player of the same position. */
    private const val BENCH_GAIN = 0.1

    /** Who is on the roster and can play today, as one number: when it is another than at the last look, the coach looks again (see mgmt.Extras.lineupToday). */
    fun squad(w: World, team: Team): Int {
        var x = 17
        for (id in team.roster) x = (x * 31 + id) * 2 + (if (available(w, w.players[id], team)) 1 else 0)
        return if (x == 0) 1 else x
    }

    /** Keep the lineup unless it is broken or the coach's automatic choice could have changed. */
    fun ensure(w: World, team: Team): List<Int> {
        val t = Catalogue.get(team.titleId)
        team.squadSig = squad(w, team)
        val valid = team.lineup.size == t.teamSize && team.lineup.all { it >= 0 && it in team.roster && available(w, w.players[it], team) }
        var sig = 17
        for (id in team.roster) {
            val p = w.players[id]
            sig = sig * 31 + id
            sig = sig * 31 + p.attrVersion
            sig = sig * 31 + (if (available(w, p, team)) 0 else 1)
            sig = sig * 31 + (p.fatigue / 25).toInt()
        }
        if (team.manualLineup && valid) return team.lineup
        if (!valid || sig != team.lineupSig) {
            team.lineup = auto(w, team)
            team.lineupSig = sig
        }
        return team.lineup
    }

    /** Team strength: mean effectiveness of the lineup in its positions. */
    fun strength(w: World, team: Team): Double {
        val t = Catalogue.get(team.titleId)
        val ids = team.lineup.ifEmpty { auto(w, team) }
        // (The sides of a farewell match: as well as they play for that one evening.)
        val evening = dev.uem.em.mgmt.Farewells.isSide(team)
        val vals = ids.mapIndexedNotNull { i, id -> if (id < 0) null else if (evening) dev.uem.em.mgmt.Farewells.level(w.players[id]) else Ratings.effectiveness(w.players[id], t, t.lineupRoles[i]) }
        return if (vals.isEmpty()) 40.0 else vals.sum() / t.teamSize
    }
}
