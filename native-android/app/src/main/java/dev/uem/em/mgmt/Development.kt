package dev.uem.em.mgmt

import dev.uem.em.core.Dates
import dev.uem.em.core.Rng
import dev.uem.em.core.clamp
import dev.uem.em.model.AttrGroup
import dev.uem.em.model.Attrs
import dev.uem.em.model.World
import dev.uem.em.sim.Ratings
import dev.uem.em.titles.Catalogue
import kotlin.math.abs
import kotlin.math.max

/**
 * Player development and team life: monthly growth toward potential (before the peak age) or
 * decline (after it), shaped by the team's training focus and intensity, coaches and facilities;
 * weekly morale (playing time, results) and chemistry.
 */
object Development {
    val FOCUS = listOf("balanced", "mechanics", "macro", "teamwork", "mental", "characters")
    val FOCUS_LABEL = mapOf("balanced" to "Balanced", "mechanics" to "Mechanics & combat", "macro" to "Macro & game knowledge", "teamwork" to "Teamwork & communication", "mental" to "Mentality", "characters" to "Character pool")

    private fun groupWeight(focus: String, g: AttrGroup): Double = when (focus) {
        "mechanics" -> if (g == AttrGroup.Mechanical || g == AttrGroup.Combat || g == AttrGroup.MOBA || g == AttrGroup.Shooter) 1.6 else 0.7
        "macro" -> if (g == AttrGroup.Tactical || g == AttrGroup.Knowledge) 1.7 else 0.75
        "teamwork" -> if (g == AttrGroup.Teamwork) 1.9 else 0.85
        "mental" -> if (g == AttrGroup.Mental) 1.9 else 0.85
        "characters" -> 0.9
        else -> 1.0
    }

    fun monthly(w: World) { for (st in monthlySteps(w)) st() }

    /** Players developed per step of [monthlySteps]. */
    const val CHUNK = 2500

    /**
     * The month's development in parts of [CHUNK] players, in the same order and on the same random stream as one
     * pass (the first part draws the month's context), so the app can pause between them: the whole pass was the
     * longest single main-thread step of an ordinary simulated day.
     */
    fun monthlySteps(w: World): List<() -> Unit> {
        var rng: Rng? = null
        var ctx: Growth.Ctx? = null
        val n = maxOf(1, (w.players.size + CHUNK - 1) / CHUNK)
        return List(n) { k -> {
            val r = rng ?: Rng.derive(w.seed, "dev", w.day).also { rng = it }
            val c = ctx ?: Growth.monthCtx(w).also { ctx = it; Standard.measure(w) }
            val from = k * CHUNK
            val to = if (k == n - 1) w.players.size else minOf(w.players.size, (k + 1) * CHUNK)
            for (i in from until to) developMonth(w, w.players[i], r, c)
        } }
    }

    private fun developMonth(w: World, p: dev.uem.em.model.Player, rng: Rng, ctx: Growth.Ctx) {
        if (p.retired) return
        val t = Catalogue.get(p.titleId)
        val team = w.teams.getOrNull(p.teamId)
        val age = Dates.ageFloat(p.birth, w.day)
        val focus = team?.focus ?: "balanced"
        val intensity = team?.intensity ?: 45
        // Training staff: the head coach and assistant teach everyone, a positional coach the players of that position.
        val (coachQ, assist, posCoach) = team?.let { Staffing.teaching(w, it, p.mainRole) } ?: Triple(35.0, 30.0, 0.0)
        // Academy players train with the academy facility and develop a little faster (more with an academy director).
        val academy = team != null && team.parentId >= 0
        val facility = team?.let { w.orgs[it.orgId].facilities[if (academy) 2 else 0] } ?: 2
        val director = if (academy) (Staffing.academy(w, team!!.orgId) - 25).coerceAtLeast(0.0) / 400 else 0.0
        val academyBoost = if (academy) team?.academyPlan?.let { .015*it.coaching + .02*it.training } ?: 0.0 else 0.0
        val trainMult = (0.75 + intensity / 200.0) * (0.85 + coachQ / 300 + assist / 600 + posCoach / 500 + facility / 50.0 + director + academyBoost) * (if (team != null) 1.0 else 0.6) * (if (academy) 1.1 else 1.0)
        // The month's outlook (fourteen factors, see Growth) speeds or slows growth and decline and moves the potential.
        val g = Growth.outlook(w, p, ctx, trainMult).score
        var delta = 0.0
        if (age < p.dev.peakAge) delta = max(0.0, p.pa - p.ca) * 0.05 * p.dev.growthRate * (0.6 + p.attrs[Attrs.LEARNING] / 125) * trainMult * Growth.growthMult(g)
        else if (age > p.dev.declineAge) delta = -0.22 * p.dev.declineRate * (1 + (age - p.dev.declineAge) * 0.25) * (1.15 - min1(trainMult) * 0.15) * Growth.declineMult(g)
        // Month-to-month noise; at the ceiling only downwards (a lucky month there used to raise the ceiling for good).
        val noise = rng.normal(0.0, 0.15)
        if (noise < 0 || p.ca + delta + noise < p.pa) delta += noise
        p.pa = clamp(p.pa + Growth.paDrift(p, age, g - ctx.mean), maxOf(p.ca, 1.0), 99.0)
        if (team != null) {
            p.fatigue = clamp(p.fatigue + (intensity - 60) * 0.15, 0.0, 100.0)
            // A positional coach widens and deepens the player's character pool.
            if (posCoach > 0 && t.characters.isNotEmpty()) {
                for (e in p.profChar.entries.sortedByDescending { it.value }.take(4)) p.profChar[e.key] = clamp(e.value + 0.25 * posCoach / 100 * trainMult, 0.0, 99.0)
                if (rng.chance(posCoach / 100 * 0.12)) {
                    val role = t.role(p.mainRole)
                    val fresh = dev.uem.em.titles.LaneFit.now(w, t).pool(role).filter { it.id !in p.profChar }.let { if (it.isEmpty()) null else rng.pick(it) }
                    if (fresh != null) p.profChar[fresh.id] = 30.0
                }
            }
            if (focus == "characters") {
                val top = p.profChar.entries.sortedByDescending { it.value }.take(6)
                for (e in top) p.profChar[e.key] = clamp(e.value + 0.8 * trainMult, 0.0, 99.0)
                if (t.characters.isNotEmpty() && rng.chance(0.25)) {
                    val role = t.role(p.mainRole)
                    val fresh = dev.uem.em.titles.LaneFit.now(w, t).pool(role).filter { it.id !in p.profChar }.let { if (it.isEmpty()) null else rng.pick(it) }
                    if (fresh != null) p.profChar[fresh.id] = 30.0
                }
            }
        }
        if (abs(delta) < 0.05) return
        val step = delta / 0.66
        var wsum = 0.0
        var n = 0
        for (a in Attrs.ALL) if (a.group != AttrGroup.Development) { wsum += groupWeight(focus, a.group); n++ }
        val norm = n / wsum
        for (a in Attrs.ALL) if (a.group != AttrGroup.Development) p.attrs[a.index] = clamp(p.attrs[a.index] + Growth.attrStep(p.attrs[a.index], step * groupWeight(focus, a.group) * norm * a.trainability.coerceAtLeast(0.3)), 1.0, 99.0)
        p.attrVersion++
        p.ca = Ratings.computeCA(p, t)
        if (p.ca > p.pa) p.pa = p.ca
    }

    private fun min1(x: Double) = if (x > 1) 1.0 else x

    /** Weekly: morale from playing time and recent results; chemistry grows with a settled roster. */
    fun weekly(w: World) {
        // Last week's results per team, in one pass over the fixtures.
        val wins = IntArray(w.teams.size)
        val losses = IntArray(w.teams.size)
        // What the results do to the mood: a win everybody expected less than one nobody did (LeagueBalance.mood).
        val results = DoubleArray(w.teams.size)
        for (f in w.fixtures) {
            if (!f.done || f.day <= w.day - 7) continue
            val aWon = f.winner == f.a
            if (aWon) { wins[f.a]++; losses[f.b]++ } else { wins[f.b]++; losses[f.a]++ }
            val chance = 1 / (1 + Math.pow(10.0, (w.teams[f.b].elo - w.teams[f.a].elo) / 400))
            results[f.a] += LeagueBalance.mood(aWon, chance); results[f.b] += LeagueBalance.mood(!aWon, 1 - chance)
        }
        for (team in w.teams) {
            if (!team.active || team.nationalOf.isNotEmpty()) continue
            val wn = wins[team.id]
            val ls = losses[team.id]
            // The psychologist, the head coach's man management and the team manager (see Staffing.moraleCare).
            val psych = Staffing.moraleCare(w, team)
            val calm = 1.15 - 0.5 * Staffing.discipline(w, team) / 100
            val teamMood = Morale.team(w, team)
            val support = Leadership.support(w,team,ls - wn)
            for (pid in team.roster) {
                val p = w.players[pid]
                if (p.path != null) CareerChoices.practice(w,team,p)
                val starter = pid in team.lineup
                var d = results[team.id] * 1.5 + (if (starter) 0.8 else -1.2 + (if (p.ca < 60) 0.8 else 0.0))
                d += (65 - p.morale) * 0.05 * (0.5 + psych / 100)
                // The dressing room: moods spread, chemistry lifts, an unsettled or underpaid player sulks.
                d += (teamMood - p.morale) * 0.04 + support
                d += (team.chemistry - 60) * 0.01
                d -= p.unhappy * 0.015 + (if (p.wantsOutDay > 0) 0.8 else 0.0)
                if (p.pers.getOrElse(4) { 50 } > 65 && p.salary > 0 && p.salary < Economy.expectedSalary(p, p.titleId, team.region) * 0.75) d -= 0.5
                p.morale = clamp(p.morale + d, 5.0, 100.0)
                p.unhappy = clamp(p.unhappy + (if (!starter && p.ca >= 65 && p.pers[0] > 60) 2.0 * calm else -1.0), 0.0, 100.0)
            }
            val settled = team.roster.count { w.day - w.players[it].joinedDay > 120 }
            team.chemistry = clamp(team.chemistry + (settled - team.roster.size / 2.0) * 0.15 + 0.1, 20.0, 99.0)
        }
    }
}
