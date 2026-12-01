package dev.uem.em.mgmt

import dev.uem.em.core.Dates
import dev.uem.em.core.clamp
import dev.uem.em.model.Attrs
import dev.uem.em.model.CompTier
import dev.uem.em.model.Player
import dev.uem.em.model.World

/**
 * What drives a player's development right now: fourteen factors, each from -1 (holding the player back) to +1
 * (pushing them on), weighted into one outlook. Each month (see [Development.monthly]) the outlook speeds up or
 * slows growth toward potential, slows or hastens the decline of older players, and moves the potential itself:
 * a young player who plays, performs, trains well and keeps their head up raises their ceiling; one who sits on
 * a bench, is injured, burnt out or unhappy lowers it. Older players' potential closes in on their ability.
 */
object Growth {
    class Factor(val name: String, val value: Double, val weight: Double, val note: String)
    class Outlook(val factors: List<Factor>, val score: Double)

    /** Season facts computed once per monthly pass: games each team played, teams at international events, mentees. */
    class Ctx(val teamGames: IntArray, val bigStage: BooleanArray, val mentored: Set<Int>)

    fun ctx(w: World): Ctx {
        val games = IntArray(w.teams.size)
        val start = Dates.day(w.season, 1, 1)
        for (f in w.fixtures) if (f.done && f.day >= start) { if (f.a in games.indices) games[f.a]++; if (f.b in games.indices) games[f.b]++ }
        val big = BooleanArray(w.teams.size)
        for (c in w.comps) if (c.season == w.season && (c.tier == CompTier.WORLDS || c.tier == CompTier.INTERNATIONAL)) for (s in c.stages) for (r in s.standings) if (r.teamId in big.indices) big[r.teamId] = true
        val mentored = w.mentorships.filter { it.active }.map { it.menteeId }.toHashSet()
        return Ctx(games, big, mentored)
    }

    /** Training environment (as in [Development.monthly]): intensity, head and assistant coaches, positional coach, facility. */
    fun trainMult(w: World, p: Player): Double {
        val team = w.teams.getOrNull(p.teamId) ?: return 0.6 * (0.75 + 45 / 200.0) * (0.85 + 35.0 / 300 + 30.0 / 600 + 2 / 50.0)
        val (coachQ, assist, posCoach) = Staffing.teaching(w, team, p.mainRole)
        val academy = team.parentId >= 0
        val facility = w.orgs[team.orgId].facilities[if (academy) 2 else 0]
        val director = if (academy) (Staffing.academy(w, team.orgId) - 25).coerceAtLeast(0.0) / 400 else 0.0
        return (0.75 + team.intensity / 200.0) * (0.85 + coachQ / 300 + assist / 600 + posCoach / 500 + facility / 50.0 + director) * (if (academy) 1.1 else 1.0)
    }

    fun outlook(w: World, p: Player, ctx: Ctx = ctx(w), train: Double = trainMult(w, p)): Outlook {
        val f = ArrayList<Factor>(14)
        val age = Dates.ageFloat(p.birth, w.day)
        val team = w.teams.getOrNull(p.teamId)
        f.add(Factor("Age", when { age < 19 -> 1.0; age < 21.5 -> 0.6; age < 23.5 -> 0.2; age < 26.5 -> 0.0; age < 28.5 -> -0.4; else -> -0.8 }, 0.8, "%.0f years old".format(age)))
        var gp = 0; var rsum = 0.0
        for (l in p.stats) if (l.season == w.season) { gp += l.gp; rsum += l.ratingSum }
        val tg = team?.let { ctx.teamGames.getOrElse(it.id) { 0 } } ?: 0
        val share = if (tg >= 4) gp.toDouble() / tg else -1.0
        f.add(Factor("Playing time", when { team == null -> -0.6; share < 0 -> 0.0; else -> clamp((share - 0.45) * 2.2, -1.0, 1.0) }, 1.2,
            if (team == null) "no club" else if (share < 0) "season just started" else "$gp of $tg games"))
        f.add(Factor("Match performance", if (gp >= 3) clamp((rsum / gp - 1.0) / 0.22, -1.0, 1.0) else 0.0, 1.0, if (gp >= 3) "average rating %.2f".format(rsum / gp) else "too few games"))
        val tier = team?.let { tm -> if (tm.kind.isNotEmpty()) 4 else if (tm.parentId >= 0) 3 else w.leagues.getOrNull(tm.leagueId)?.tier ?: 2 } ?: 5
        f.add(Factor("Level of competition", when (tier) { 1 -> 0.6; 2 -> 0.0; 3 -> if (age <= 20.5) 0.3 else -0.3; 4 -> -0.4; else -> -0.6 }, 0.8,
            when (tier) { 1 -> "top division"; 2 -> "second division"; 3 -> "academy"; 4 -> "development circuit"; else -> "unsigned" }))
        val big = team != null && ctx.bigStage.getOrElse(team.id) { false }
        f.add(Factor("Big-stage experience", if (big) 1.0 else 0.0, 0.5, if (big) "international event this season" else "none this season"))
        f.add(Factor("Training environment", clamp((train - 1.0) / 0.3, -1.0, 1.0), 1.0, "coaching, facilities and intensity ×%.2f".format(train)))
        f.add(Factor("Morale", clamp((p.morale - 65) / 30, -1.0, 1.0), 0.8, "%.0f".format(p.morale)))
        val ambition = p.pers.getOrElse(0) { 50 }; val controversy = p.pers.getOrElse(5) { 50 }
        val learning = p.attrs[Attrs.LEARNING]
        f.add(Factor("Professionalism", clamp(((ambition - 50) - (controversy - 50) * 0.6) / 60 * 0.5 + (learning - 55) / 40 * 0.5, -1.0, 1.0), 1.0, "ambition $ambition, learning %.0f".format(learning)))
        f.add(Factor("Fatigue", if (p.fatigue > 45) -clamp((p.fatigue - 45) / 45, 0.0, 1.0) else 0.15, 0.5, "%.0f".format(p.fatigue)))
        val injuredFor = p.injuryUntil - w.day
        f.add(Factor("Injuries", if (injuredFor > 30) -1.0 else if (injuredFor > 0) -0.5 else 0.1, 0.6, if (injuredFor > 0) "out for $injuredFor days" else "fit"))
        f.add(Factor("Mentoring", if (p.id in ctx.mentored) 0.8 else 0.0, 0.5, if (p.id in ctx.mentored) "has a mentor" else "no mentor"))
        f.add(Factor("Solo queue practice", clamp(p.soloGrind * 0.6 + (p.soloGames - 50) / 160.0, -1.0, 1.0), 0.4, "${p.soloGames} ranked games this season"))
        f.add(Factor("Team environment", team?.let { clamp((it.chemistry - 60) / 30, -1.0, 1.0) } ?: -0.2, 0.4, team?.let { "chemistry %.0f".format(it.chemistry) } ?: "no team"))
        f.add(Factor("Contract & happiness", if (p.wantsOutDay > 0) -0.8 else -clamp(p.unhappy / 60, 0.0, 1.0) + 0.1, 0.4, if (p.wantsOutDay > 0) "wants to leave" else if (p.unhappy > 20) "unsettled" else "settled"))
        var num = 0.0; var den = 0.0
        for (x in f) { num += x.value * x.weight; den += x.weight }
        return Outlook(f, if (den > 0) num / den else 0.0)
    }

    /** Growth speed multiplier (before the peak age). */
    fun growthMult(g: Double) = (1 + 0.6 * g).coerceAtLeast(0.25)

    /** Decline speed multiplier (after the decline age): a good environment slows it, a poor one hastens it. */
    fun declineMult(g: Double) = (1 - 0.45 * g).coerceIn(0.4, 1.6)

    /** The month's change to potential. */
    fun paDrift(p: Player, age: Double, g: Double): Double = when {
        age <= 22.5 -> g * 0.30 * clamp((24 - age) / 8, 0.2, 1.0)
        age <= 26.5 -> if (g < 0) g * 0.12 else if (g > 0.45) 0.04 else 0.0
        else -> -maxOf(0.0, p.pa - p.ca) * 0.04
    }
}

/**
 * Team morale: the mood of the lineup (the regulars count double). It changes how the team plays together
 * (see [dev.uem.em.sim.TeamContexts.build]): a confident group plays above its ratings, a low one below them;
 * each player's own morale changes their individual performance (see [dev.uem.em.sim.Ratings.conditionMultiplier]).
 */
object Morale {
    fun team(w: World, team: dev.uem.em.model.Team): Double {
        var sum = 0.0; var n = 0.0
        for (pid in team.roster) {
            val p = w.players.getOrNull(pid) ?: continue
            if (p.retired) continue
            val wt = if (pid in team.lineup) 2.0 else 1.0
            sum += p.morale * wt; n += wt
        }
        return if (n > 0) sum / n else 65.0
    }

    fun lineup(w: World, lineup: List<Int>): Double {
        var sum = 0.0; var n = 0
        for (pid in lineup) if (pid >= 0) { sum += w.players[pid].morale; n++ }
        return if (n > 0) sum / n else 65.0
    }

    fun label(v: Double) = when { v >= 85 -> "Superb"; v >= 72 -> "Good"; v >= 58 -> "Steady"; v >= 42 -> "Low"; else -> "Very low" }

    /** Team-play multiplier from the lineup's morale (all phases): about ±4% between very low and superb. */
    fun teamFactor(m: Double) = 1 + (m - 65) * 0.0008

    /** Individual multiplier from a player's morale: about -7% at rock bottom to +4% at its best. */
    fun playerFactor(m: Double) = 1.009 + (m - 65) * 0.0012

    /** Team-phase multiplier from lineup chemistry (teamfights, rotations, utility, objectives, shotcalling), as calibrated. */
    fun chemFactor(c: Double) = 0.93 + 0.14 * (c / 100)

    /**
     * Chemistry's weight on the whole game (every phase, like morale): about -5% to +4% between a team that does
     * not gel and one that does. It sits on top of the team-phase effect above; applied to every phase it changes
     * who wins without changing how a game plays out (the engines' kill and death calibration holds).
     */
    fun chemAll(c: Double) = (1 + (c - 60) * 0.0012).coerceIn(0.95, 1.045)
}
