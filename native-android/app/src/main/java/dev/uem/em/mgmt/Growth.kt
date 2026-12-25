package dev.uem.em.mgmt

import dev.uem.em.core.Dates
import dev.uem.em.core.clamp
import dev.uem.em.model.Attrs
import dev.uem.em.model.CompTier
import dev.uem.em.model.Player
import dev.uem.em.model.World
import dev.uem.em.model.ofSeason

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

    /**
     * Season facts computed once per monthly pass: games each team played, teams at international events, mentees, and
     * the average outlook of players with a club ([mean]): potentials move with how much better or worse a player's
     * circumstances are than everybody else's, so they do not all rise together.
     */
    class Ctx(val teamGames: IntArray, val bigStage: BooleanArray, val mentored: Set<Int>, var mean: Double = 0.0)

    fun ctx(w: World): Ctx {
        // Games of the season, as a player's statistics count them (until 24 Dec 2026 a series counted as one: two games of a player's
        // were a full series, so somebody who played one game in three passed for a regular).
        val games = IntArray(w.teams.size)
        for (f in w.fixtures) if (w.comps[f.compId].season == w.season && f.done) { val n = f.scoreA + f.scoreB; if (f.a in games.indices) games[f.a] += n; if (f.b in games.indices) games[f.b] += n }
        val big = BooleanArray(w.teams.size)
        for (c in w.comps) if (c.season == w.season && (c.tier == CompTier.WORLDS || c.tier == CompTier.INTERNATIONAL)) for (s in c.stages) for (r in s.standings) if (r.teamId in big.indices) big[r.teamId] = true
        val mentored = w.mentorships.filter { it.active }.map { it.menteeId }.toHashSet()
        return Ctx(games, big, mentored)
    }

    /** The month's context with the average outlook, from every eighth signed player (a few hundred). */
    fun monthCtx(w: World): Ctx {
        val c = ctx(w)
        var sum = 0.0; var n = 0; var k = 0
        for (p in w.players) if (p.teamId >= 0 && !p.retired && k++ % 8 == 0) { sum += outlook(w, p, c).score; n++ }
        if (n > 0) c.mean = sum / n
        return c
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
        f.add(Factor("Age", when { age < 19 -> 1.0; age < 21.5 -> 0.6; age < 23.5 -> 0.2; age < 26.5 -> 0.0; age < 28.5 -> -0.4; else -> -0.8 }, 0.8, "${age.toInt()} years old"))
        var gp = 0; var rsum = 0.0
        for (l in p.stats.ofSeason(w.season)) { gp += l.gp; rsum += l.ratingSum }
        val tg = team?.let { ctx.teamGames.getOrElse(it.id) { 0 } } ?: 0
        val share = if (tg >= 10) gp.toDouble() / tg else -1.0
        f.add(Factor("Playing time", when { team == null -> -0.6; share < 0 -> 0.0; else -> clamp((share - 0.45) * 2.2, -1.0, 1.0) }, 1.2,
            if (team == null) "no club" else if (share < 0) "season just started" else "${minOf(gp, tg)} of ${dev.uem.em.core.counted(tg, "game")}"))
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
        f.add(Factor("Injuries", if (injuredFor > 30) -1.0 else if (injuredFor > 0) -0.5 else 0.1, 0.6, if (injuredFor > 0) "out for ${dev.uem.em.core.counted(injuredFor, "day")}" else "fit"))
        f.add(Factor("Mentoring", if (p.id in ctx.mentored) 0.8 else 0.0, 0.5, if (p.id in ctx.mentored) "has a mentor" else "no mentor"))
        f.add(Factor("Solo queue practice", clamp(p.soloGrind * 0.6 + (p.soloGames - 50) / 160.0, -1.0, 1.0), 0.4, "${dev.uem.em.core.counted(p.soloGames, "ranked game")} this season"))
        f.add(Factor("Team environment", team?.let { clamp((it.chemistry - 60) / 30, -1.0, 1.0) } ?: -0.2, 0.4, team?.let { "cohesion %.0f".format(it.chemistry) } ?: "no team"))
        f.add(Factor("Contract & happiness", if (p.wantsOutDay > 0) -0.8 else -clamp(p.unhappy / 60, 0.0, 1.0) + 0.1, 0.4, if (p.wantsOutDay > 0) "wants to leave" else if (p.unhappy > 20) "unsettled" else "settled"))
        var num = 0.0; var den = 0.0
        for (x in f) { num += x.value * x.weight; den += x.weight }
        return Outlook(f, if (den > 0) num / den else 0.0)
    }

    /** Growth speed multiplier (before the peak age). */
    fun growthMult(g: Double) = (1 + 0.6 * g).coerceAtLeast(0.25)

    /** Decline speed multiplier (after the decline age): a good environment slows it, a poor one hastens it. */
    fun declineMult(g: Double) = (1 - 0.45 * g).coerceIn(0.4, 1.6)

    /**
     * The month's change to potential. A rise slows as the potential nears the top ([TOP_ROOM]): a good environment
     * keeps lifting a prospect's ceiling, but the top of the scale stays for the few (22 Dec 2026: potentials of 90+
     * multiplied season after season).
     */
    fun paDrift(p: Player, age: Double, g: Double): Double {
        val d = when {
            age <= 22.5 -> g * 0.30 * clamp((24 - age) / 8, 0.2, 1.0)
            age <= 26.5 -> if (g < 0) g * 0.12 else if (g > 0.45) 0.04 else 0.0
            else -> -maxOf(0.0, p.pa - p.ca) * 0.04
        }
        return if (d > 0) d * clamp((97 - p.pa) / TOP_ROOM, 0.1, 1.0) else d
    }

    /** Points below 97 under which a rise in potential is not slowed. */
    const val TOP_ROOM = 22.0

    /**
     * A rise of [step] to an attribute now at [cur]: smaller as the attribute nears the top of the scale, so attributes
     * approach 99 instead of piling up there (BBGM-like spreads; the owner, 22 Dec 2026: "so many players have 90+
     * attributes"). Falls are not damped. Full gains up to 75, 60 % at 85, 40 % at 90, never less than 15 %.
     */
    fun attrStep(cur: Double, step: Double): Double = if (step <= 0) step else step * clamp((100 - cur) / 25, 0.15, 1.0)
}

/**
 * Each game's standard of play. Ratings only mean something against each other: when every generation comes out a little
 * better than the last, everybody ends up at 90 (the owner, 22 Dec 2026: "there is so many 90+ rated and 90+
 * potentials"). The standard is the mean ability of a game's [TOP] best signed players, and it is held near the level
 * the world started at. How far it stands above that level ([gap], measured every month) lowers the level of the
 * prospects academies find and takes a little off every season's swings and off the ceilings ([hold]): a new career
 * stays where it began, and an inflated one comes back over some seasons instead of overnight.
 */
object Standard {
    /** Players the standard is the mean of. */
    const val TOP = 100

    private fun levels(w: World): Map<String, Double> {
        val by = HashMap<String, ArrayList<Double>>()
        for (p in w.players) if (p.teamId >= 0 && !p.retired) by.getOrPut(p.titleId) { ArrayList() }.add(p.ca)
        return by.filter { it.value.size >= TOP / 2 }.mapValues { (_, l) -> l.sortDescending(); l.take(TOP).average() }
    }

    /** A game's standard now (NaN with too few players). */
    fun level(w: World, titleId: String): Double = levels(w)[titleId] ?: Double.NaN

    /** A new world: its own level is the reference. */
    fun start(w: World) { for ((id, v) in levels(w)) w.standards[id] = doubleArrayOf(v, 0.0) }

    /** Every month, and before the season-end swings. Saves from before 22 Dec 2026 are held to a new world's level. */
    fun measure(w: World) {
        for ((id, v) in levels(w)) {
            val ref = w.standards[id]?.getOrNull(0) ?: (if (w.fictional) START_FICTIONAL else START)[id] ?: v
            w.standards[id] = doubleArrayOf(ref, v - ref)
        }
    }

    /** How far a game's best players stand above the level it is held to (negative: below). */
    fun gap(w: World, titleId: String): Double = w.standards[titleId]?.getOrNull(1) ?: 0.0

    /** Points taken off a player's season-end swing and ceiling: all of it near the top, less further down, none for the fringe. */
    fun hold(w: World, p: Player): Double {
        val s = w.standards[p.titleId] ?: return 0.0
        return clamp(s[1] * 0.4, -0.5, 1.8) * clamp((p.ca - (s[0] - 30)) / 30, 0.0, 1.2)
    }

    /** The standards of new worlds, with real players and made up (measured 22 Dec 2026, RatingScaleProbe). */
    private val START = mapOf("lol" to 82.2, "mlbb" to 78.1, "hok" to 73.3, "wildrift" to 71.5, "dota2" to 76.9, "valorant" to 80.2, "cs2" to 82.1)
    private val START_FICTIONAL = mapOf("lol" to 79.3, "mlbb" to 78.6, "hok" to 76.5, "wildrift" to 76.8, "dota2" to 79.1, "valorant" to 76.3, "cs2" to 79.6)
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

/**
 * The off-season swing (BBGM style). Between seasons every player's ratings move once by a random amount: its
 * centre comes from age and the season just played (the outlook: playing time, match performance, morale,
 * training, level...), its spread is wide, and now and then a player breaks out or slumps. Last season's swing has
 * no say, so a big year can be followed by a step back and a poor one by a jump. Attributes move unevenly (each
 * group by its own random share, some even the other way), so the profile changes and not only the headline number.
 * The potential follows: a breakout past it raises it, a young player's ceiling moves with the swing, an older
 * player's never sits below the ability.
 */
object Swings {
    /** Average swing by age, in current-ability points (on top of the monthly growth or decline). */
    fun ageMean(age: Double) = when {
        age < 19 -> 0.9; age < 21 -> 0.55; age < 23 -> 0.2; age < 25.5 -> -0.1; age < 27.5 -> -0.45; age < 29.5 -> -0.9
        else -> -1.4 - (age - 29.5) * 0.3
    }

    /** What [draw] comes to on average at an age, breakouts and slumps included (the outlook averages out). */
    fun expected(age: Double) = ageMean(age) + if (age < 24.5) 0.33 else -0.06

    /** The swing to current ability and its kind ("breakout", "slump" or ""). */
    fun draw(age: Double, outlook: Double, ca: Double, rng: dev.uem.em.core.Rng): Pair<Double, String> {
        var d = ageMean(age) + outlook * 1.4 + rng.normal(0.0, if (age < 23) 2.2 else 1.7)
        var kind = ""
        val young = age < 24.5
        // Now and then a dramatic season either way, at any level (a star who jumps a class, a regular who loses it):
        // rarer than an ordinary breakout or slump, and much bigger.
        if (rng.chance(if (young) 0.018 else 0.01)) { d = maxOf(d, 0.0) + rng.float(if (young) 7.0 else 5.0, if (young) 14.0 else 10.0); kind = "surge" }
        else if (rng.chance(if (age >= 26) 0.02 else 0.01)) { d = minOf(d, 0.0) - rng.float(6.0, 13.0); kind = "collapse" }
        else if (rng.chance(if (young) 0.06 else 0.025)) { d = maxOf(d, 0.0) + rng.float(if (young) 3.5 else 2.0, if (young) 8.0 else 5.0); kind = "breakout" }
        else if (rng.chance(if (age >= 27) 0.06 else 0.03)) { d = minOf(d, 0.0) - rng.float(2.5, 6.0); kind = "slump" }
        // Gains get harder near the top of the scale (a surge less so: the best can still take a big step). Damped from
        // 77 up (was 85: the top of every game grew season after season).
        if (d > 0) d *= if (kind == "surge") clamp((99 - ca) / 12, 0.3, 1.0) else clamp((99 - ca) / 22, 0.12, 1.0)
        return d to kind
    }

    /** Move a player's attributes so that the current ability changes by about [d]. */
    fun apply(p: Player, d: Double, rng: dev.uem.em.core.Rng) {
        if (kotlin.math.abs(d) < 0.05) return
        val t = dev.uem.em.titles.Catalogue.get(p.titleId)
        val before = p.ca
        val share = DoubleArray(dev.uem.em.model.AttrGroup.entries.size) { 1 + rng.normal(0.0, 0.7) }
        val step = d / 0.66
        for (a in Attrs.ALL) if (a.group != dev.uem.em.model.AttrGroup.Development)
            p.attrs[a.index] = clamp(p.attrs[a.index] + Growth.attrStep(p.attrs[a.index], step * share[a.group.ordinal] * a.trainability.coerceAtLeast(0.3)) + rng.normal(0.0, 0.5), 1.0, 99.0)
        p.attrVersion++
        p.ca = dev.uem.em.sim.Ratings.computeCA(p, t)
        // Land near the drawn swing: a uniform correction for what the uneven shares missed.
        repeat(2) {
            val miss = before + d - p.ca
            if (kotlin.math.abs(miss) < 0.3) return@repeat
            for (a in Attrs.ALL) if (a.group != dev.uem.em.model.AttrGroup.Development) p.attrs[a.index] = clamp(p.attrs[a.index] + Growth.attrStep(p.attrs[a.index], miss / 0.66), 1.0, 99.0)
            p.attrVersion++
            p.ca = dev.uem.em.sim.Ratings.computeCA(p, t)
        }
    }

    /** Every active player's swing at the end of the season (before the season number moves on). */
    fun offSeason(w: World) {
        val pass = SeasonPass(w)
        pass.measure(w.players.indices)
        pass.applyChanges(w.players.indices)
        pass.publish()
    }

    /** Keep the original two passes and summation order even when the UI yields between chunks. */
    internal class SeasonPass(private val w: World) {
        private val ctx = Growth.ctx(w)
        private val big = ArrayList<Pair<Player, Double>>()
        private val outlook = DoubleArray(w.players.size)
        private var sum = 0.0
        private var signed = 0

        fun measure(indices: IntRange) {
            if (indices.first == 0) Standard.measure(w)
            for (i in indices) {
                val p = w.players[i]
                if (p.retired) continue
                outlook[i] = Growth.outlook(w, p, ctx).score
                if (p.teamId >= 0) { sum += outlook[i]; signed++ }
            }
        }

        fun applyChanges(indices: IntRange) {
            val mean = if (signed == 0) 0.0 else sum / signed
            for (i in indices) {
                val p = w.players[i]
                if (p.retired) continue
                val rng = dev.uem.em.core.Rng.derive(w.seed, "swing", w.season, p.id)
                val age = Dates.ageFloat(p.birth, w.day)
                val g = outlook[p.id] - mean
                val (drawn, kind) = draw(age, g, p.ca, rng)
                val hold = Standard.hold(w, p)
                val ca0 = p.ca
                apply(p, drawn - hold, rng)
                val got = p.ca - ca0
                // What the swing says about this player and not about their age: only that moves the ceiling, or every
                // young player's potential would climb with the usual gains of their age.
                val luck = got + hold - expected(age)
                // The potential: a breakout lifts the ceiling, a young player's moves with the swing, an older one's
                // never drops below the ability.
                p.pa = when {
                    age <= 23.5 -> clamp(p.pa + luck * 0.5 - hold + rng.normal(0.0, 1.0), p.ca, 99.0)
                    kind == "breakout" || kind == "surge" -> maxOf(p.pa - hold, p.ca + rng.float(0.0, 2.0)).coerceAtMost(99.0)
                    // A step back is mostly for good (it used to be undone by the next season's growth, while a step forward stayed).
                    else -> clamp(p.pa + minOf(got, 0.0) * 0.6 - maxOf(0.0, hold), p.ca, 99.0)
                }
                p.swing = got.toFloat(); p.swingSeason = w.season; p.swingKind = kind
                if (kotlin.math.abs(got) >= 4 && p.teamId >= 0) big.add(p to got)
            }
        }

        fun publish() {
            // News: the biggest moves among players of note, and every big move on the user's or followed teams.
            for ((p, got) in big.sortedByDescending { kotlin.math.abs(it.second) }) {
                val team = w.teams[p.teamId]
                val mine = w.isUserTeam(team.id) || team.id in w.followed
                if (!mine && (p.rep < 55 || w.news.count { it.day == w.day && it.title.contains("off-season") } >= 12)) continue
                val up = got > 0
                w.news.add(dev.uem.em.model.News(w.day,
                    if (up) "${p.handle} takes a big step forward in the off-season" else "${p.handle} drops off in the off-season",
                    if (up) "${p.handle} (${team.name}) comes into ${w.season + 1} rated %.0f, up %.1f on last season%s.".format(dev.uem.em.sim.Scale.show(p.ca), dev.uem.em.sim.Scale.delta(p.ca - got, p.ca), when (p.swingKind) { "breakout" -> " — a breakout"; "surge" -> " — a dramatic rise"; else -> "" })
                    else "${p.handle} (${team.name}) comes into ${w.season + 1} rated %.0f, down %.1f on last season%s.".format(dev.uem.em.sim.Scale.show(p.ca), -dev.uem.em.sim.Scale.delta(p.ca - got, p.ca), when (p.swingKind) { "slump" -> " — a real slump"; "collapse" -> " — a collapse in form"; else -> "" }),
                    listOf(team.id)))
            }
        }
    }
}
