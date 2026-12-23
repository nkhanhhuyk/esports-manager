package dev.uem.em.sim

import dev.uem.em.model.Player
import dev.uem.em.model.SynergyRef
import dev.uem.em.model.World
import dev.uem.em.titles.Catalogue
import dev.uem.em.titles.Phase
import dev.uem.em.titles.TitleDef

/**
 * Composite skills (the owner, 22 Dec 2026, after ZenGM's composite ratings): a player's attributes combined into the
 * skills a game is played with — for the MOBAs laning phase, teamfighting, objective control, late-game macro,
 * skirmishing and enabling allies; for the shooters firepower, entry, utility, clutch, shot-calling and discipline.
 * Each is a weighted mix of the phase ratings the engines play from (see [Ratings.phaseRating]), in the player's main
 * position with their comfort picks. A speciality is a composite clearly above what players of the same position
 * usually have.
 */
object Composites {
    class Skill(val name: String, val parts: List<Pair<Phase, Double>>, val what: String)

    val MOBA = listOf(
        Skill("Laning phase", listOf(Phase.LANING to 0.7, Phase.SKIRMISH to 0.2, Phase.ECONOMY to 0.1), "wins lanes, trades and farms"),
        Skill("Teamfighting", listOf(Phase.TEAMFIGHT to 0.65, Phase.SURVIVAL to 0.2, Phase.CLUTCH to 0.15), "positions and executes in five-versus-five fights"),
        Skill("Objective control", listOf(Phase.OBJECTIVE to 0.5, Phase.JUNGLE to 0.25, Phase.VISION to 0.25), "sets up and secures the map's neutral objectives"),
        Skill("Late-game macro", listOf(Phase.MACRO to 0.6, Phase.IGL to 0.25, Phase.ECONOMY to 0.15), "rotates, splits the map and closes games"),
        Skill("Skirmishing", listOf(Phase.SKIRMISH to 0.6, Phase.MOVEMENT to 0.2, Phase.CLUTCH to 0.2), "picks fights and wins small engagements"),
        Skill("Enabling", listOf(Phase.SUPPORT to 0.6, Phase.VISION to 0.4), "protects carries, wards and enables allies"),
    )
    val SHOOTER = listOf(
        Skill("Firepower", listOf(Phase.AIM to 0.7, Phase.MOVEMENT to 0.3), "wins duels"),
        Skill("Entry", listOf(Phase.ENTRY to 0.7, Phase.AIM to 0.3), "opens sites and takes first contact"),
        Skill("Utility", listOf(Phase.UTILITY to 0.7, Phase.SUPPORT to 0.3), "lands smokes, flashes and abilities for the team"),
        Skill("Clutch", listOf(Phase.CLUTCH to 0.7, Phase.SURVIVAL to 0.3), "wins rounds alone"),
        Skill("Shot-calling", listOf(Phase.IGL to 0.7, Phase.MACRO to 0.3), "reads the opponent and calls the round"),
        Skill("Discipline", listOf(Phase.ECONOMY to 0.5, Phase.VISION to 0.5), "manages money, holds angles and keeps information"),
    )

    fun skills(t: TitleDef) = if (t.isMoba) MOBA else SHOOTER

    /** Each skill's phases and weights as arrays (the engines read them every game). */
    private class Parts(list: List<Skill>) {
        val ph: Array<IntArray> = Array(list.size) { k -> list[k].parts.map { it.first.ordinal }.toIntArray() }
        val wt: Array<DoubleArray> = Array(list.size) { k -> val tot = list[k].parts.sumOf { it.second }; list[k].parts.map { it.second / tot }.toDoubleArray() }
    }
    private val MOBA_PARTS = Parts(MOBA)
    private val SHOOTER_PARTS = Parts(SHOOTER)

    /** Composite skills from a player's phase ratings (as the engines hold them; [scale] takes a multiplier back off). */
    fun fromPhases(t: TitleDef, phase: DoubleArray, scale: Double = 1.0): DoubleArray {
        val parts = if (t.isMoba) MOBA_PARTS else SHOOTER_PARTS
        return DoubleArray(parts.ph.size) { k ->
            var v = 0.0
            val ph = parts.ph[k]; val wt = parts.wt[k]
            for (j in ph.indices) v += wt[j] * phase[ph[j]]
            v / scale
        }
    }

    /** The player's composite skills in a position (default: their main one), 1..99 like the attributes. */
    fun of(p: Player, t: TitleDef, roleId: String = p.roles.firstOrNull() ?: t.lineup.first()): DoubleArray {
        val role = t.role(roleId)
        val mix = Ratings.phases(p, t, role)
        val (tt, r) = Ratings.familiarity(p, t, role)
        val pp = Ratings.charProf(p, t, role)
        return skills(t).map { s -> s.parts.sumOf { (ph, wt) -> wt * Ratings.phaseRating(mix, ph.ordinal, tt, r, pp) } / s.parts.sumOf { it.second } }.toDoubleArray()
    }

    /** What the players of a position in a game usually have: the mean composites of the active league players there. */
    fun peers(w: World, t: TitleDef, roleId: String): DoubleArray {
        val n = skills(t).size
        // The month's reference (the one lineup synergy uses), when the game has one.
        val ri = t.lineupRoles.indexOfFirst { it.id == roleId }
        ref(w, t.id)?.let { r -> if (ri >= 0 && r.peers.size == t.lineupRoles.size * n) return r.peers.copyOfRange(ri * n, ri * n + n) }
        val sum = DoubleArray(n)
        var count = 0
        for (team in w.teams) {
            if (team.titleId != t.id || team.nationalOf.isNotEmpty() || team.leagueId < 0) continue
            for (pid in team.roster) {
                val p = w.players.getOrNull(pid) ?: continue
                if (p.retired || p.roles.firstOrNull() != roleId) continue
                val c = of(p, t, roleId)
                for (i in 0 until n) sum[i] += c[i]
                count++
            }
        }
        return DoubleArray(n) { if (count > 0) sum[it] / count else 0.0 }
    }

    /**
     * The player's specialities: composites at least four points above the position's usual level (up to three, the
     * clearest first), and the composites well below it.
     */
    fun specialities(mine: DoubleArray, peers: DoubleArray, t: TitleDef): Pair<List<String>, List<String>> {
        val sk = skills(t)
        val diff = mine.indices.map { it to mine[it] - peers[it] }
        val strong = diff.filter { it.second >= 4.0 && peers[it.first] > 0 }.sortedByDescending { it.second }.take(3).map { sk[it.first].name }
        val weak = diff.filter { it.second <= -6.0 && peers[it.first] > 0 }.sortedBy { it.second }.take(2).map { sk[it.first].name }
        return strong to weak
    }

    // ---- Lineup synergy ----

    /** How far synergy can move a lineup's play either way, and how much per point of synergy score (see [score]). */
    const val SYNERGY_MAX = 0.03
    const val SYNERGY_PER = 0.012
    /** A skill's stand-out counts up to this much; a hole counts one and a half times its shortfall, down to minus this. */
    private const val STAND_CAP = 6.0

    /** One skill in a lineup: who stands out most at it (lineup index, -1 none) and by how much above the lineup's level. */
    class Cover(val skill: String, val leader: Int, val stand: Double)

    /**
     * Lineup synergy (the owner, 22 Dec 2026: "so roster synergy matters more than stacking five high-ovr stars"): every
     * composite skill wants someone in the lineup who stands out at it. [stand] holds each player's composites minus what
     * players of their position usually have; the lineup's own level (the mean of all of them) is taken off, so five stars
     * with the same strengths gain nothing for being stars: the score is about cover. Each skill scores its best player's
     * stand-out (at most +6) or, for a hole (nobody above the lineup's level), one and a half times the shortfall; the
     * score is the mean over the skills.
     */
    fun score(stand: Array<DoubleArray>): Double {
        val n = stand.size
        if (n == 0) return 0.0
        val nk = stand[0].size
        var m = 0.0
        for (row in stand) for (v in row) m += v
        m /= (n * nk)
        var s = 0.0
        for (k in 0 until nk) {
            var best = Double.NEGATIVE_INFINITY
            for (i in 0 until n) if (stand[i][k] > best) best = stand[i][k]
            val c = best - m
            s += if (c >= 0) minOf(c, STAND_CAP) else 1.5 * maxOf(c, -STAND_CAP)
        }
        return s / nk
    }

    /** Each skill's cover in a lineup (for the team page): see [score]. */
    fun cover(t: TitleDef, stand: Array<DoubleArray>): List<Cover> {
        val sk = skills(t)
        val n = stand.size
        if (n == 0) return sk.map { Cover(it.name, -1, 0.0) }
        var m = 0.0
        for (row in stand) for (v in row) m += v
        m /= (n * sk.size)
        return sk.indices.map { k ->
            var best = Double.NEGATIVE_INFINITY; var bi = -1
            for (i in 0 until n) if (stand[i][k] > best) { best = stand[i][k]; bi = i }
            Cover(sk[k].name, bi, best - m)
        }
    }

    fun ref(w: World, titleId: String): SynergyRef? = w.synergy.firstOrNull { it.titleId == titleId }

    /** The match factor for a synergy score in a game: about ±1.2 % a point from the league average, at most ±3 %. */
    fun factorOf(ref: SynergyRef, score: Double): Double = (1 + SYNERGY_PER * (score - ref.avg)).coerceIn(1 - SYNERGY_MAX, 1 + SYNERGY_MAX)

    /** Stand-outs for a lineup from its composites ([comps], one per player) and the positions they play ([slots]). */
    fun stand(ref: SynergyRef, nk: Int, comps: List<DoubleArray>, slots: IntArray): Array<DoubleArray>? {
        if (comps.size < 2) return null
        val rows = ref.peers.size / maxOf(1, nk)
        return Array(comps.size) { i ->
            val slot = slots[i].coerceIn(0, maxOf(0, rows - 1))
            DoubleArray(nk) { k -> comps[i][k] - ref.peers.getOrElse(slot * nk + k) { comps[i][k] } }
        }
    }

    /**
     * A lineup's synergy factor in a game (1 before the game has a reference): [phases] are the players' phase ratings
     * with [scales] their own multipliers (taken back off), [slots] the lineup positions they play.
     */
    fun factor(w: World, t: TitleDef, phases: List<DoubleArray>, scales: DoubleArray, slots: IntArray): Double {
        val ref = ref(w, t.id) ?: return 1.0
        val nk = skills(t).size
        if (ref.peers.size != t.lineupRoles.size * nk) return 1.0
        val st = stand(ref, nk, phases.mapIndexed { i, ph -> fromPhases(t, ph, scales[i].takeIf { it > 0 } ?: 1.0) }, slots) ?: return 1.0
        return factorOf(ref, score(st))
    }

    /** A team's lineup synergy now (score, match factor, each skill's cover), for the team page; null without a reference. */
    fun ofLineup(w: World, t: TitleDef, lineup: List<Int>): Triple<Double, Double, List<Cover>>? {
        val ref = ref(w, t.id) ?: return null
        val nk = skills(t).size
        if (ref.peers.size != t.lineupRoles.size * nk) return null
        val comps = ArrayList<DoubleArray>(); val slots = ArrayList<Int>()
        lineup.forEachIndexed { i, pid ->
            val p = w.players.getOrNull(pid) ?: return@forEachIndexed
            if (i >= t.lineupRoles.size) return@forEachIndexed
            comps.add(of(p, t, t.lineupRoles[i].id)); slots.add(i)
        }
        val st = stand(ref, nk, comps, slots.toIntArray()) ?: return null
        val sc = score(st)
        return Triple(sc, factorOf(ref, sc), cover(t, st))
    }

    /**
     * Each game's synergy reference, worked out on the first of the month (and whenever a game has none): the composite
     * skills of the league players of each lineup position, and the average synergy score of the league teams' lineups,
     * so the match factor is centred: synergy moves teams against each other, not the game's overall level.
     */
    fun refresh(w: World, force: Boolean = false) {
        val monthly = dev.uem.em.core.Dates.dom(w.day) == 1
        for (titleId in w.titles) {
            val have = ref(w, titleId)
            if (!force && have != null && !(monthly && have.day != w.day)) continue
            val t = Catalogue.get(titleId)
            val nk = skills(t).size
            val roles = t.lineupRoles
            val teams = w.teams.filter { it.titleId == titleId && it.nationalOf.isEmpty() && it.leagueId >= 0 && it.roster.isNotEmpty() }
            val sum = DoubleArray(roles.size * nk); val cnt = IntArray(roles.size)
            for (team in teams) for (pid in team.roster) {
                val p = w.players.getOrNull(pid) ?: continue
                if (p.retired) continue
                val ri = roles.indexOfFirst { it.id == p.mainRole }
                if (ri < 0) continue
                val c = of(p, t, roles[ri].id)
                for (k in 0 until nk) sum[ri * nk + k] += c[k]
                cnt[ri]++
            }
            val ref = have ?: SynergyRef(titleId).also { w.synergy.add(it) }
            ref.day = w.day
            ref.peers = DoubleArray(sum.size) { val ri = it / nk; if (cnt[ri] > 0) sum[it] / cnt[ri] else 0.0 }
            var tot = 0.0; var nt = 0
            for (team in teams) {
                val ids = team.lineup.takeIf { it.size == roles.size && it.all { pid -> pid >= 0 } } ?: Lineups.auto(w, team)
                val comps = ArrayList<DoubleArray>(); val slots = ArrayList<Int>()
                ids.forEachIndexed { i, pid ->
                    val p = w.players.getOrNull(pid) ?: return@forEachIndexed
                    if (i >= roles.size) return@forEachIndexed
                    comps.add(of(p, t, roles[i].id)); slots.add(i)
                }
                val st = stand(ref, nk, comps, slots.toIntArray()) ?: continue
                tot += score(st); nt++
            }
            ref.avg = if (nt > 0) tot / nt else 0.0
        }
    }
}
