package dev.uem.em.sim

import dev.uem.em.core.Rng
import dev.uem.em.core.clamp
import dev.uem.em.model.Line
import dev.uem.em.model.Player
import dev.uem.em.model.Team
import dev.uem.em.model.World
import dev.uem.em.titles.CharDef
import dev.uem.em.titles.Phase
import dev.uem.em.titles.RoleDef
import dev.uem.em.titles.TitleDef
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** A player in one game: ratings by phase after condition, form and day-to-day noise. */
class PlayerCtx(val p: Player, val role: RoleDef, val charId: String?, val char: CharDef?, val mult: Double, val phase: DoubleArray) {
    val roleId get() = role.id
    // Fight weightings depend only on position and character: worked out once per game.
    val dmgW: Double
    val tankW: Double
    val healW: Double

    init {
        var d = 1.0
        if (role.isCarry) d *= 1.45
        if (role.isSupport) d *= 0.6
        if (role.isAnchor) d *= 0.95
        if (char?.dmgClass == true) d *= 1.2
        if (char?.tankyClass == true) d *= 0.7
        dmgW = d
        var t = 1.0
        if (role.isAnchor || role.isEntry) t *= 1.35
        if (role.isCarry) t *= 0.85
        if (char?.frontClass == true) t *= 1.6
        tankW = t
        healW = if (char?.healClass == true) 1.0 else if (role.isSupport) 0.35 else 0.03
    }

    fun ph(p: Phase) = phase[p.ordinal]

    /** For one evening as good as this (mgmt.Farewells: somebody who has stopped comes back as they were); 0: as they are. */
    var best = 0.0
        private set
    /** An attribute, for what the engines read beside the phases. */
    fun attr(i: Int): Double = p.attrs.getOrElse(i) { 60.0 }.let { if (it < best * .9) best * .9 else it }
    /**
     * Everything rises to the level of [level]. What they lose with the years is not the same everywhere (aim goes first, the eye for the game last), so the
     * phases move close to each other again; a trace of today's strengths stays.
     */
    fun revive(level: Double) {
        best = level
        val mean = phase.average().coerceAtLeast(1.0)
        for (i in phase.indices) phase[i] = maxOf(phase[i], level * LIKE_NOW * mult * Math.pow(maxOf(1.0, phase[i]) / mean, 0.1))
    }
}
/** A player's phases average this much of their ability in matches. */
private const val LIKE_NOW = 1.0

class TeamCtx(val team: Team, val idx: Int, val players: List<PlayerCtx>, val phase: DoubleArray, val overall: Double, val aggression: Double, val calls:Map<String,String> = emptyMap()) {
    fun ph(p: Phase) = phase[p.ordinal]
}

/** Draft composition quality (as in the web version). */
class CompEval(val total: Double, val counter: Double, val profile: Map<String, Double>) {
    fun prof(k: String, alt: String? = null) = profile[k] ?: alt?.let { profile[it] } ?: 5.0

    companion object {
        val NEUTRAL = CompEval(0.0, 0.0, emptyMap())
    }
}

/**
 * The balance patch of a title in a season: character meta strength (−10..10) and style weights,
 * derived from the world seed (stage 1 of the native app: one patch per title per season).
 */
class Patch(val charMeta: Map<String, Double>, val styles: Map<String, Double>, val obj: Map<String, Double> = emptyMap(), val seedKey: String = "", val n: Int = 0,
            /** Positions that patches opened to characters of other positions ("character@role" to how much it raised the fit; see titles.LaneFit). */
            val lanes: Map<String, Double> = emptyMap()) {
    /** This object's number in the process: caches kept on players compare it instead of holding on to old patches. */
    val serial: Long = SERIALS.incrementAndGet()
    fun objValue(id: String) = obj[id] ?: 1.0
    fun objRespawn(id: String) = obj["$id@respawn"] ?: 1.0

    companion object {
        private val SERIALS = java.util.concurrent.atomic.AtomicLong()
        private val cache = ConcurrentHashMap<String, Patch>()

        /** The title's current balance state: base meta plus every patch so far (see mgmt.Patches). */
        fun of(w: World, t: TitleDef): Patch {
            val n = w.patches.count { it.titleId == t.id }
            val game = "${System.identityHashCode(w)}|${w.seed}|${t.id}|"
            if (cache.size > 256) cache.clear()
            return cache["$game$n"] ?: cache.getOrPut("$game$n") {
                // Patches only go forward: the states before this one are not asked for again.
                cache.keys.removeIf { it.startsWith(game) && it != "$game$n" }
                val styles = HashMap<String, Double>()
                for (s in t.styles) styles[s] = 1.0
                val obj = HashMap<String, Double>()
                for (p in w.patches) if (p.titleId == t.id) {
                    for ((k, v) in p.styleDelta) styles[k] = clamp((styles[k] ?: 1.0) + v, 0.7, 1.3)
                    for ((k, v) in p.objMods) obj[k] = if (k == "defender") (obj[k] ?: 0.0) + v else clamp((obj[k] ?: 1.0) * v, 0.5, 2.0)
                }
                Patch(dev.uem.em.mgmt.PatchState.metaOf(w, t), styles, obj, w.gameSeed, n, dev.uem.em.mgmt.PatchState.lanesAt(w, t))
            }
        }
    }
}

object TeamContexts {
    /** A team's form from game to game (team phases). */
    private const val TEAM_FORM_SD = 0.025
    /**
     * Form on the day, the same in every game of a series (see [LiveSeries]), through every player like morale and staff:
     * a team that is better on the day tends to stay better, so 2-0 leads are rarely thrown (about 5-7% of them in
     * professional play) and fewer series go the distance.
     */
    const val DAY_FORM_SD = 0.015
    /**
     * Momentum in a series: per game of lead (at most two), for the side ahead and against the side behind. 0.02 since
     * December 2026 (was 0.01): over four simulated seasons 7.8 % of 2-0 leads were reversed (professional play: about
     * 5-7 %), 6.7 % with 0.02 and 4.6 % with 0.03 (`ComebackProbeTest`; tuning probe UEM_MOMENTUM).
     */
    @JvmField var MOMENTUM = System.getenv("UEM_MOMENTUM")?.toDoubleOrNull() ?: 0.02
    /** Lineup synergy in matches (UEM_SYNERGY=0 turns it off, for measurements). */
    @JvmField var SYNERGY = System.getenv("UEM_SYNERGY") != "0"
    private val TEAM_PHASES = setOf(Phase.TEAMFIGHT, Phase.UTILITY, Phase.SUPPORT, Phase.OBJECTIVE, Phase.IGL, Phase.MACRO)

    /** [fit]: how well the character can be played in the position on this patch (see titles.LaneFit; 1 at home). */
    fun player(w: World, t: TitleDef, playerId: Int, role: RoleDef, charId: String?, mapId: String?, pressure: Double, rng: Rng?, fit: Double = 1.0): PlayerCtx =
        player(w.players[playerId], w.day, t, role, charId, mapId, pressure, rng, fit)

    /** Five players who met in a ranked game: no staff, no chemistry, no team form (see mgmt.SoloMatches). */
    fun strangers(t: TitleDef, team: Team, idx: Int, players: List<PlayerCtx>): TeamCtx {
        val phase = DoubleArray(Phase.entries.size) { i ->
            val den = players.sumOf { it.role.phaseArr[i] }
            if (den > 0) players.sumOf { it.role.phaseArr[i] * it.phase[i] } / den else players.sumOf { it.phase[i] } / maxOf(1, players.size)
        }
        val ws = t.phaseWeights.values.sum()
        return TeamCtx(team, idx, players, phase, if (ws > 0) t.phaseWeights.entries.sumOf { (ph, x) -> phase[ph.ordinal] * x } / ws else 0.0, team.aggression)
    }

    fun player(p: Player, day: Int, t: TitleDef, role: RoleDef, charId: String?, mapId: String?, pressure: Double, rng: Rng?, fit: Double = 1.0): PlayerCtx {
        val mix = Ratings.phases(p, t, role)
        val (tt, r) = Ratings.familiarity(p, t, role)
        val pp = Ratings.charProf(p, t, role, charId)
        var mult = Ratings.conditionMultiplier(p, day) * dev.uem.em.titles.LaneFit.factor(fit)
        if (mapId != null && t.maps.size > 1) mult *= 0.965 + 0.06 * ((p.profMap[mapId] ?: 40.0) / 100)
        if (pressure > 0) mult *= 1 + pressure * ((p.attrs[dev.uem.em.model.Attrs.COMPOSURE] + p.pers[6]) / 200.0 - 0.55) * 0.05
        if (rng != null) mult *= 1 + rng.normal(0.0, Ratings.consistencySd(p))
        val phase = DoubleArray(Phase.entries.size) { Ratings.phaseRating(mix, it, tt, r, pp) * mult }
        return PlayerCtx(p, role, charId, charId?.let { t.charIndex[it] }, mult, phase)
    }

    fun build(w: World, team: Team, lineup: List<Int>, idx: Int, chars: Map<Int, String>?, mapId: String?, pressure: Double, rng: Rng?, day: Double = 1.0, calls: Map<String,String> = emptyMap()): TeamCtx {
        val t = dev.uem.em.titles.Catalogue.get(team.titleId)
        val lanes = if (chars == null) null else dev.uem.em.titles.LaneFit.now(w, t)
        val players = lineup.mapIndexedNotNull { i, pid ->
            if (pid < 0) return@mapIndexedNotNull null
            val role = t.lineupRoles[i]
            val fit = chars?.get(pid)?.let { t.charIndex[it] }?.let { c -> if (lanes == null || dev.uem.em.titles.LaneFit.called(t, calls, role, c)) 1.0 else lanes.of(c, role) } ?: 1.0
            player(w, t, pid, role, chars?.get(pid), mapId, pressure, rng, fit)
        }
        if (dev.uem.em.mgmt.Farewells.isSide(team)) for (pc in players) dev.uem.em.mgmt.Farewells.level(pc.p).let { if (it > pc.p.ca) pc.revive(it) }
        // The staff: head coach, preparation (analysts, assistant, draft coach), positional coaches (see Staffing).
        // It works through every player (the engines play from the players' ratings), centred on a typical
        // staff so the overall level, and the kill and death calibration, stay where they were.
        val staff = dev.uem.em.mgmt.Staffing.matchFactor(w, team)
        // Chemistry and team morale matter beyond the ratings: chemistry shapes the team phases (about ±7%, below) and
        // the whole game (about -5% to +4%), the lineup's morale every phase (about ±4%). Whole-team effects work
        // through every player, like the staff's, so fights and results stay consistent.
        val chemistry = dev.uem.em.mgmt.Chemistry.lineup(w, team, lineup)
        val mood = dev.uem.em.mgmt.Morale.teamFactor(dev.uem.em.mgmt.Morale.lineup(w, lineup)) * dev.uem.em.mgmt.Morale.chemAll(chemistry)
        // Lineup synergy (see Composites.score): specialists who cover every phase of the game lift the whole lineup,
        // a phase nobody stands out at holds it back; centred on the game's league lineups, at most ±3 %.
        val synergy = if (SYNERGY && players.size >= 2) Composites.factor(w, t, players.map { it.phase }, DoubleArray(players.size) { players[it].mult },
            IntArray(players.size) { i -> t.lineupRoles.indexOf(players[i].role).coerceAtLeast(0) }) else 1.0
        val whole = staff * mood * day * synergy
        for (pc in players) for (i in pc.phase.indices) pc.phase[i] *= whole
        val coach = 1 + (team.scrims.coerceIn(0, 6) - 2) * 0.002
        val chem = dev.uem.em.mgmt.Morale.chemFactor(chemistry) * dev.uem.em.mgmt.Leadership.coordination(w,team,lineup)
        val meta = 0.97 + 0.04 * (team.metaAdapt / 100)
        val form = if (rng != null) 1 + rng.normal(0.0, TEAM_FORM_SD) else 1.0
        val n = Phase.entries.size
        val phase = DoubleArray(n)
        for (pi in 0 until n) {
            var num = 0.0
            var den = 0.0
            for (pc in players) {
                val inv = pc.role.phaseArr[pi]
                num += inv * pc.phase[pi]
                den += inv
            }
            var v = if (den > 0) num / den else players.sumOf { it.phase[pi] } / maxOf(1, players.size)
            if (Phase.entries[pi] == Phase.IGL && players.isNotEmpty()) v = 0.6 * players.maxOf { it.phase[pi] } + 0.4 * players.sumOf { it.phase[pi] } / players.size
            var m = coach * meta * form
            if (Phase.entries[pi] in TEAM_PHASES) m *= chem
            phase[pi] = v * m
        }
        var overall = 0.0
        var ws = 0.0
        for ((ph, wt) in t.phaseWeights) { overall += phase[ph.ordinal] * wt; ws += wt }
        overall = if (ws > 0) overall / ws else 0.0
        if (players.size < t.teamSize) overall *= players.size.toDouble() / t.teamSize
        return TeamCtx(team, idx, players, phase, overall, team.aggression,calls)
    }
}

/** Box-score book for one game: per-player stat values in the title's stat order. */
class StatBook(teams: List<TeamCtx>, val t: TitleDef) {
    /** The world whose role metas tilt ratings toward its carries (null: the game's starting meta). */
    var metaWorld: dev.uem.em.model.World? = null
    /** The quick model made this box score: its ratings use the quick model's own calibration (see [calibrate]). */
    var quick = false

    /** A copy of a world's rating calibration, taken before a batch of series is applied (see [calibrate]). */
    class Used(w: dev.uem.em.model.World) {
        private val all = w.ratingCal.mapValues { it.value.copyOf() }
        fun get(key: String, size: Int): DoubleArray? = all[key]?.takeIf { it.size == size }
    }

    companion object {
        /**
         * What each lineup slot's raw game impact averages relative to the team (from league games on
         * the full engines, `RoleDeathsTest`): ratings divide by it.
         */
        val ROLE_NORM = mapOf(
            "lol" to doubleArrayOf(1.06, 1.07, 1.1, 1.17, 0.75),
            "wildrift" to doubleArrayOf(1.05, 1.01, 1.13, 1.23, 0.74),
            "mlbb" to doubleArrayOf(1.01, 1.0, 1.15, 1.26, 0.76),
            "hok" to doubleArrayOf(1.11, 1.02, 1.16, 1.21, 0.66),
            "dota2" to doubleArrayOf(1.43, 1.37, 0.79, 1.08, 0.68),
        )

        /**
         * Each lineup slot's usual share of the raw impact: measured for the MOBAs, level for the shooters (their
         * running calibration finds each role's level: a Valorant controller's utility and assists out-rated the
         * duelists by a fifth before it).
         */
        fun normFor(t: TitleDef): DoubleArray? = ROLE_NORM[t.id] ?: if (t.lineup.size >= 2 && t.tactical != null) DoubleArray(t.lineup.size) { 1.0 } else null

        /**
         * The rating level a lineup slot should average: the same for every position (a carry's bigger share of
         * the kills already makes its best games stand out; a higher average on top made it the series MVP four
         * times in ten).
         */
        @Suppress("UNUSED_PARAMETER")
        fun target(w: dev.uem.em.model.World?, t: TitleDef, slot: Int): Double = 1.0

        /**
         * After a series is applied (in order, between game days, so results stay reproducible): each slot's
         * calibration moves toward its target, so a meta that hands one position more kills or more of the
         * game does not leave that position on top of the ratings and the MVP lists for a whole patch.
         *
         * The full engines and the quick model keep their own level and result gap ([quick]: which of [games] the
         * quick model played). Their box scores differ by position, so one shared calibration left every position at
         * 1.00 over all games but not within either: League of Legends supports averaged 1.06 and top laners 0.97 in
         * the full-engine games (the top leagues and every international event, where the season's regulars play), and
         * 0.99 and 1.01 in the quick model's, so supports led the season tables.
         *
         * [used]: the calibration these games were rated with (null: the world's present one). A day's series are all
         * rated before any of them is applied, so each one has to be measured against that calibration and not against
         * one the day's earlier series already moved. Until 22 Dec 2026 every game added its full step: a day of 200
         * games corrected the same error four times over, the levels swung to their limits, and League of Legends
         * supports averaged 1.13 and took 28 % of the series MVPs.
         */
        fun calibrate(w: dev.uem.em.model.World, t: TitleDef, games: List<dev.uem.em.model.GameRecord>, quick: BooleanArray? = null, used: Used? = null) {
            if (normFor(t) == null) return
            val n = t.lineup.size
            val calFull = w.ratingCal.getOrPut(t.id) { DoubleArray(n) }
            if (calFull.size != n) return
            w.ratingCal.remove("${t.id}|win") // older saves: the winners' rating spread, no longer used
            // Each position's spread of ratings before scaling (see [spreadScale]).
            val sd = w.ratingCal["${t.id}|sd"]?.takeIf { it.size == n } ?: DoubleArray(n) { SD0 }.also { w.ratingCal["${t.id}|sd"] = it }
            // (A key the world did not have when the games were rated counted as nothing: see [rate].)
            val sc = spreadScale(if (used == null) sd else used.get("${t.id}|sd", n)) ?: DoubleArray(n) { 1.0 }
            // Each position's average rating in won and lost games (before the correction of [resultShift]).
            val wlFull = w.ratingCal["${t.id}|wl"]?.takeIf { it.size == 2 * n } ?: DoubleArray(2 * n) { if (it < n) 1.0 + WIN_BONUS else 1.0 - WIN_BONUS }.also { w.ratingCal["${t.id}|wl"] = it }
            val anyQuick = CAL_BY_ENGINE && quick != null && quick.any { it }
            // The quick model's own (older saves: starting from the shared calibration).
            val calQuick = if (anyQuick) w.ratingCal["${t.id}$QUICK"]?.takeIf { it.size == n } ?: calFull.copyOf().also { w.ratingCal["${t.id}$QUICK"] = it } else calFull
            val wlQuick = if (anyQuick) w.ratingCal["${t.id}|wl$QUICK"]?.takeIf { it.size == 2 * n } ?: wlFull.copyOf().also { w.ratingCal["${t.id}|wl$QUICK"] = it } else wlFull
            // The levels the ratings were made with (the quick model's own, else the full engines').
            val ratedFull = if (used == null) calFull.copyOf() else used.get(t.id, n) ?: DoubleArray(n)
            val ratedQuick = if (!anyQuick) ratedFull else if (used == null) calQuick.copyOf() else used.get("${t.id}$QUICK", n) ?: ratedFull
            val wlRated = if (used == null) wlFull else used.get("${t.id}|wl", 2 * n)
            val shiftFull = resultShift(wlRated, n)
            val shiftQuick = if (anyQuick) resultShift(if (used == null) wlQuick else used.get("${t.id}|wl$QUICK", 2 * n) ?: wlRated, n) else shiftFull
            for ((gi, g) in games.withIndex()) {
                val q = anyQuick && quick?.getOrNull(gi) == true
                val cal = if (q) calQuick else calFull
                val rated = if (q) ratedQuick else ratedFull
                val wl = if (q) wlQuick else wlFull
                val shift = if (q) shiftQuick else shiftFull
                for (l in g.lines) {
                    val slot = t.lineup.indexOf(l.roleId)
                    if (slot < 0) continue
                    // The level at which this game's rating would have been on target, a hundredth of the way.
                    val level = rated[slot] + (l.rating - target(w, t, slot)) / (0.65 * sc[slot])
                    cal[slot] = (cal[slot] + 0.01 * (level - cal[slot])).coerceIn(-0.5, 0.5)
                    val bonus = if (g.winner >= 0) (if (l.team == g.winner) WIN_BONUS else -WIN_BONUS) else 0.0
                    val dev = (l.rating - 1.0 - bonus) / sc[slot]
                    sd[slot] = (sd[slot] + 0.01 * (dev * dev - sd[slot])).coerceIn(0.002, 0.5)
                    if (g.winner >= 0) {
                        val won = l.team == g.winner
                        val j = if (won) slot else n + slot
                        val before = l.rating + (if (won) shift[slot] else -shift[slot])
                        wl[j] += 0.01 * (before - wl[j])
                    }
                }
                if (ANCHOR) { val m = cal.average(); for (s in 0 until n) cal[s] -= 0.05 * m }
            }
        }

        /**
         * Moving every position's level by the same amount leaves the average rating where it is and only widens or
         * narrows the spread of ratings, so nothing held that common part in place: losers' ratings that stop at the
         * floor (0.15) kept the average a little above 1.00, every level crept up to pull it back, ratings spread wider
         * and more of them hit the floor. After each game the levels' average is pulled a twentieth of the way back to
         * zero, so the spread stays as designed. On by default; UEM_CAL_ANCHOR=0 turns it off (measurements).
         */
        @JvmField var ANCHOR = System.getenv("UEM_CAL_ANCHOR")?.let { it != "0" } ?: true

        /** The suffix of the quick model's calibration keys in [dev.uem.em.model.World.ratingCal] (see [calibrate]). */
        private const val QUICK = "|q"

        /**
         * Measurements only: UEM_CAL_ENGINE=0 rates the quick model's games with the full engines' calibration (and
         * leaves the quick keys alone), as before each engine had its own.
         */
        @JvmField var CAL_BY_ENGINE = System.getenv("UEM_CAL_ENGINE")?.let { it != "0" } ?: true

        /**
         * Every position's rating rides on the result by the same amount. A support's rating fell less in defeats than
         * other positions' (League of Legends without this: supports 1.28 in wins and 0.76 in losses, the others about
         * 1.30 and 0.70), so on a team that lost more than it won the support out-rated the rest of the lineup over a
         * season. Each position's gap between won and lost games is brought to the average gap: half the difference comes
         * off its wins and is added to its losses, or the other way round (its average stays the same). On by default;
         * UEM_WL_EQ=0 turns it off (measurements).
         */
        @JvmField var WL_EQ = System.getenv("UEM_WL_EQ")?.let { it != "0" } ?: true

        private fun resultShift(wl: DoubleArray?, n: Int): DoubleArray {
            if (!WL_EQ || wl == null || wl.size != 2 * n) return DoubleArray(n)
            val gaps = DoubleArray(n) { wl[it] - wl[n + it] }
            val g = gaps.average()
            return DoubleArray(n) { ((gaps[it] - g) / 2).coerceIn(-0.08, 0.08) }
        }

        private const val SD0 = 0.04
        /** The most a day's series together move the MVP correction (times how far a position is from its share). */
        private const val MVP_BATCH = 0.6
        private const val WIN_BONUS = 0.06

        /**
         * Each position's rating spread is brought to the average spread: a carry's ratings swung far more from
         * game to game than a support's, so a carry's big game out-rated a support's great one and carries took
         * most series MVPs. A 1.40 is now as rare for a support as for a carry.
         */
        private fun spreadScale(sd: DoubleArray?): DoubleArray? {
            if (sd == null || sd.isEmpty()) return null
            val sds = DoubleArray(sd.size) { sqrt(sd[it]) }
            val mean = sds.average()
            return DoubleArray(sd.size) { (mean / sds[it].coerceAtLeast(1e-3)).coerceIn(0.6, 1.6) }
        }

        /**
         * A series MVP score: the player's average rating in the series, plus the position's running correction
         * (see [tallyMvp]) that keeps every position near an equal share of series MVPs over a season.
         */
        fun mvpScore(w: dev.uem.em.model.World, t: TitleDef, roleId: String?, avg: Double): Double {
            val slot = t.lineup.indexOf(roleId)
            if (slot < 0) return avg
            val off = mvpOffsets(w, t) ?: return avg
            return avg + off[slot]
        }

        private fun mvpOffsets(w: dev.uem.em.model.World, t: TitleDef): DoubleArray? =
            w.ratingCal["${t.id}|mvp"]?.takeIf { it.size == t.lineup.size + 1 }

        /**
         * After a series is applied: the MVP's position gives up a little of its correction and the others gain,
         * so a position that wins more than its share of MVPs (1 in 5 in a five-player game) needs a clearly
         * better series the next time. The step is larger for the first series of a save, then settles. [batch]: how
         * many of the game's series were played with the same correction (a day's); together they move it by a limited
         * amount, so a day with a hundred series does not hand the next day's MVPs to another position.
         */
        fun tallyMvp(w: dev.uem.em.model.World, t: TitleDef, games: List<dev.uem.em.model.GameRecord>, mvp: Int, batch: Int = 1) {
            val n = t.lineup.size
            if (mvp < 0 || n < 2) return
            val slot = games.firstNotNullOfOrNull { g -> g.lines.firstOrNull { it.playerId == mvp } }?.let { t.lineup.indexOf(it.roleId) } ?: -1
            if (slot < 0) return
            val off = mvpOffsets(w, t) ?: DoubleArray(n + 1).also { w.ratingCal["${t.id}|mvp"] = it }
            val gain = minOf(0.004 + 0.04 / (1 + off[n] / 50), MVP_BATCH / maxOf(1, batch))
            for (s in 0 until n) off[s] = (off[s] - gain * ((if (s == slot) 1.0 else 0.0) - 1.0 / n)).coerceIn(-0.3, 0.3)
            off[n] += 1.0
        }
    }
    val lines = ArrayList<Line>()
    private val byPlayer = HashMap<Int, Line>()

    init {
        teams.forEachIndexed { ti, tc ->
            for (pc in tc.players) {
                val l = Line(pc.p.id, ti, pc.roleId, pc.charId ?: "", 1.0, DoubleArray(t.stats.size))
                lines.add(l)
                byPlayer[pc.p.id] = l
            }
        }
    }

    fun idx(key: String) = t.statIndex[key] ?: -1
    fun add(pid: Int, k: Int, v: Double) { if (k >= 0) byPlayer[pid]?.let { it.s[k] += v } }
    fun get(l: Line, k: Int) = if (k >= 0) l.s[k] else 0.0
    fun value(pid: Int, k: Int) = if (k >= 0) byPlayer[pid]?.s?.get(k) ?: 0.0 else 0.0

    fun finalise() { for (l in lines) for (i in l.s.indices) l.s[i] = l.s[i].roundToInt().toDouble() }

    fun rate(winner: Int, impact: (Line) -> Double) {
        // Each MOBA position is rated against what that position usually produces: top laners (towers,
        // damage, assists) no longer out-rate everyone and take most MVPs; supports are not always last.
        val norm = normFor(t)
        // ...while the meta's carries still stand out a little more often than the support (target 0.97-1.03 by kill priority).
        val prio = if (norm != null && t.tactical == null) dev.uem.em.titles.RoleMeta.killPriority(metaWorld, t.id) else emptyMap()
        // The position's usual level is shifted (not scaled): a support's big-assist games no longer turn into 9.5s.
        val raw = lines.map { maxOf(0.01, impact(it)) }
        val rawAvg = raw.sum() / maxOf(1, raw.size)
        // The running calibration of each slot (see [calibrate]) keeps every position's average where it should be,
        // in each engine.
        val rc = metaWorld?.ratingCal
        val q = quick && CAL_BY_ENGINE
        val cal = (if (q) rc?.get("${t.id}$QUICK") else null) ?: rc?.get(t.id)
        val vals = lines.mapIndexed { i, l ->
            val slot = t.lineup.indexOf(l.roleId)
            val n0 = norm?.getOrNull(slot)
            if (n0 == null) raw[i] else {
                val pos = dev.uem.em.titles.RoleMeta.pos(l.roleId)
                val n = n0 + (cal?.getOrNull(slot) ?: 0.0)
                maxOf(0.01, raw[i] + rawAvg * ((0.97 + 0.06 * (prio[pos] ?: 0.5)) - n))
            }
        }
        val avg = vals.sum() / maxOf(1, vals.size)
        // Every position's spread of ratings is the same (see [spreadScale]).
        val sc = if (norm != null) spreadScale(metaWorld?.ratingCal?.get("${t.id}|sd")?.takeIf { it.size == t.lineup.size }) else null
        // The same dependence on the result for every position (see [WL_EQ]).
        val shift = if (norm != null && winner >= 0) resultShift((if (q) rc?.get("${t.id}|wl$QUICK") else null) ?: rc?.get("${t.id}|wl"), t.lineup.size) else null
        lines.forEachIndexed { i, l ->
            val slot = t.lineup.indexOf(l.roleId)
            val bonus = if (winner >= 0) (if (l.team == winner) WIN_BONUS else -WIN_BONUS) else 0.0
            val k = sc?.getOrNull(slot) ?: 1.0
            val sh = shift?.getOrNull(slot)?.let { if (l.team == winner) -it else it } ?: 0.0
            l.rating = (clamp(1.0 + 0.65 * (vals[i] / avg - 1) * k + bonus + sh, 0.15, 2.8) * 100).roundToInt() / 100.0
        }
    }
}

fun Rng.pickCtx(list: List<PlayerCtx>, w: (PlayerCtx) -> Double): PlayerCtx = weighted(list) { maxOf(0.001, w(it)) }
