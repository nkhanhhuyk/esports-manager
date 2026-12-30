package dev.uem.em.comp

import dev.uem.em.core.Rng
import dev.uem.em.model.CompTier
import dev.uem.em.model.Competition
import dev.uem.em.model.Message
import dev.uem.em.model.News
import dev.uem.em.model.Stage
import dev.uem.em.model.StageType
import dev.uem.em.model.World

/**
 * The draw of an international event's opening stage: First Stand, the mid-season event, the world championship (and
 * the play-ins of all three), the Esports World Cup and the Nations Cup, in every game. The field is seeded into pots by
 * rating; the balls of a pot go into the groups one after another, each to the first group that is still without a team
 * of the pot and keeps the clubs of one league apart, as far as the numbers allow. A Swiss opening round is drawn the
 * same way: the top pot against the bottom pot, the second against the third.
 *
 * It is made once, when the stage starts, from the career's own random numbers, and the order of the balls is kept
 * ([Stage.balls]); the page of the draw (ui.DrawUi) shows it ball by ball. Stages that started before there was a draw,
 * and those of every other competition, are set by the seeding (no balls).
 */
object Draw {
    /** A ball: the team, its pot (0 = the top seeds) and where it went: a group, or a match of a Swiss opening round. */
    class Ball(val team: Int, val pot: Int, val place: Int)

    /** The teams of a pot, in seed order, and the places they are drawn into. */
    class Pot(val index: Int, val teams: List<Int>, val places: IntRange)

    /** What is drawn: the pots in drawing order, the number of places, how many clubs of a league may share one. */
    class Plan(val pots: List<Pot>, val places: Int, private val league: Map<Int, Int>, private val slack: Int) {
        private val clubs = pots.flatMap { it.teams }.groupingBy { league[it] ?: -1 }.eachCount()
        fun league(team: Int): Int = league[team] ?: -1
        /** The most clubs of [team]'s league in one place: one, or more where the league has more clubs than there are places. */
        fun cap(team: Int): Int = league(team).let { l -> if (l < 0) 99 else (((clubs[l] ?: 0) + places - 1) / places) + slack }
        fun loosened() = Plan(pots, places, league, slack + 1)
    }

    /** Where every ball stands so far. */
    private class Table(val plan: Plan) {
        val at = List(plan.places) { ArrayList<Int>() }
        val pots = List(plan.places) { HashSet<Int>() }
        fun put(b: Ball) { at[b.place].add(b.team); pots[b.place].add(b.pot) }
        fun lift(b: Ball) { at[b.place].remove(b.team); pots[b.place].remove(b.pot) }
        fun free(pot: Pot, team: Int, place: Int) = pot.index !in pots[place] && at[place].count { plan.league(it) == plan.league(team) } < plan.cap(team)
    }

    /** Is there a way to place every ball that is still in the pots? (Given up as "yes" after [budget] tries: a dead end is rare and only loosens the rule.) */
    private fun fits(t: Table, left: List<Pair<Pot, Int>>, budget: IntArray): Boolean {
        if (left.isEmpty()) return true
        if (budget[0]-- <= 0) return true
        // The team with the fewest places first, within the pot that is being drawn.
        val pot = left[0].first
        val (i, options) = left.indices.asSequence().filter { left[it].first === pot }.map { k -> k to pot.places.filter { t.free(pot, left[k].second, it) } }.minByOrNull { it.second.size }!!
        val rest = left.filterIndexed { k, _ -> k != i }
        for (p in options) {
            val b = Ball(left[i].second, pot.index, p)
            t.put(b)
            val ok = fits(t, rest, budget)
            t.lift(b)
            if (ok) return true
        }
        return false
    }

    /** Draws on from [done] to the last ball. */
    internal fun run(plan: Plan, rng: Rng, done: List<Ball> = emptyList()): List<Ball> {
        val t = Table(plan)
        for (b in done) t.put(b)
        val out = ArrayList(done)
        val gone = done.mapTo(HashSet()) { it.team }
        for ((k, pot) in plan.pots.withIndex()) {
            val balls = pot.teams.filter { it !in gone }.toMutableList()
            while (balls.isNotEmpty()) {
                val team = balls.removeAt(rng.int(0, balls.size - 1))
                val left = balls.map { pot to it } + plan.pots.drop(k + 1).flatMap { p -> p.teams.map { p to it } }
                val free = pot.places.filter { t.free(pot, team, it) }
                val place = free.firstOrNull { p -> val b = Ball(team, pot.index, p); t.put(b); val ok = fits(t, left, intArrayOf(400)); t.lift(b); ok }
                    // (No way round it: the free group with the fewest clubs of the league.)
                    ?: free.firstOrNull() ?: pot.places.filter { pot.index !in t.pots[it] }.minByOrNull { p -> t.at[p].count { plan.league(it) == plan.league(team) } } ?: pot.places.first
                Ball(team, pot.index, place).let { t.put(it); out.add(it) }
            }
        }
        return out
    }

    /** The clubs of one league are kept apart; nations only have themselves. */
    private fun sides(w: World, teams: List<Int>): Map<Int, Int> = teams.associateWith { w.teams[it].leagueId }

    /** The pots of a stage: as many teams in a pot as there are groups; a Swiss field in four quarters (or two halves). Null: nothing to draw. */
    fun plan(w: World, stage: Stage): Plan? {
        val teams = stage.teamIds.toList()
        val pots: List<Pot>; val places: Int
        when (stage.type) {
            StageType.GROUPS -> {
                val g = stage.groups
                if (g < 2 || teams.size < g * 2) return null
                pots = teams.chunked(g).mapIndexed { i, ts -> Pot(i, ts, 0 until g) }; places = g
            }
            StageType.SWISS -> {
                val n = teams.size
                if (n < 4 || n % 2 != 0) return null
                if (n % 4 == 0) {
                    val q = teams.chunked(n / 4); val m = n / 4
                    pots = listOf(Pot(0, q[0], 0 until m), Pot(3, q[3], 0 until m), Pot(1, q[1], m until 2 * m), Pot(2, q[2], m until 2 * m)); places = 2 * m
                } else { val h = teams.chunked(n / 2); pots = listOf(Pot(0, h[0], 0 until n / 2), Pot(1, h[1], 0 until n / 2)); places = n / 2 }
            }
            else -> return null
        }
        // A Swiss match has two places, so one club of a league at most; the cap follows from the numbers in groups.
        var p = Plan(pots, places, sides(w, teams), 0)
        val all = pots.flatMap { pot -> pot.teams.map { pot to it } }
        repeat(3) { if (!fits(Table(p), all, intArrayOf(4000))) p = p.loosened() }
        return p
    }

    private val KEYS = listOf("fs", "msi", "worlds", "ewc", "enc", Wildcard.KEY)

    /** Is this competition's opening stage drawn by lot? */
    fun drawn(c: Competition): Boolean {
        if (c.tier != CompTier.INTERNATIONAL && c.tier != CompTier.WORLDS || c.leagueId >= 0) return false
        val key = c.defKey.split(':')
        return key.size in 2..3 && key[0] == c.titleId && key[1] in KEYS && (key.size == 2 || key[2] == "playin")
    }

    /** Draws the opening stage [si] of [c] (its teams are set, in seed order) and keeps the order of the balls; null when it is set by the seeding. */
    fun make(w: World, c: Competition, si: Int): List<Ball>? {
        if (si != 0 || !drawn(c)) return null
        val stage = c.stages[si]
        val plan = plan(w, stage) ?: return null
        val balls = run(plan, Rng.derive(w.seed, "draw", c.id, si))
        stage.balls = dev.uem.em.model.IntList.of(balls.map { it.team })
        tell(w, c, stage, balls)
        return balls
    }

    /** The draw in the news, and a word to you when a team of yours is in it. */
    private fun tell(w: World, c: Competition, stage: Stage, balls: List<Ball>) {
        fun name(id: Int) = w.teams[id].name
        val swiss = stage.type == StageType.SWISS
        val places = balls.groupBy { it.place }.toSortedMap()
        fun line(k: Int, bs: List<Ball>) = if (swiss) bs.sortedBy { it.pot }.joinToString(" – ") { name(it.team) } else "Group ${'A' + k}: " + bs.sortedBy { it.pot }.joinToString(", ") { name(it.team) }
        w.news.add(News(w.day, "The draw for ${c.short}", (if (swiss) "Round one: " else "") + places.map { (k, bs) -> line(k, bs) }.joinToString(". ") + ".", balls.sortedBy { it.pot }.map { it.team }.take(8)))
        for (id in c.teamIds.filter { w.isMine(it) }) {
            val at = balls.first { it.team == id }.place
            val with = places.getValue(at).filter { it.team != id }.sortedBy { it.pot }.map { name(it.team) }
            w.inbox.add(Message(w.day, "Competition office", "${c.short}: the draw", (if (swiss) "${name(id)} start against ${with.joinToString()}." else "${name(id)} are in group ${'A' + at} with ${with.joinToString()}.") +
                " You can watch the draw ball by ball on the event's page. The first match day is ${dev.uem.em.core.Dates.format(stage.startDay)}."))
        }
    }

    /** The pairs of a Swiss opening round, the higher pot first. */
    fun pairs(balls: List<Ball>): List<Pair<Int, Int>> = balls.groupBy { it.place }.toSortedMap().values.filter { it.size == 2 }.map { (a, b) -> if (a.pot <= b.pot) a.team to b.team else b.team to a.team }

    /** The draw of a stage as it was made: every ball in its order, where it went read from the groups or the first round's matches. Empty: set by the seeding. */
    fun of(w: World, stage: Stage): List<Ball> {
        if (stage.balls.isEmpty()) return emptyList()
        val plan = plan(w, stage) ?: return emptyList()
        val pot = plan.pots.flatMap { p -> p.teams.map { it to p.index } }.toMap()
        val place: Map<Int, Int> = if (stage.type == StageType.GROUPS) stage.standings.associate { it.teamId to it.group }
            else stage.fixtureIds.map { w.fixtures[it] }.filter { it.round == 0 }.flatMapIndexed { i, f -> listOf(f.a to i, f.b to i) }.toMap()
        return stage.balls.map { Ball(it, pot[it] ?: 0, place[it] ?: return emptyList()) }
    }

    /**
     * Who shares a place with [team] once the draw that stands at [done] is finished: how often in [n] ways it could go on.
     * (In groups the chance to be in its group; in a Swiss opening round the chance to be its first opponent.)
     */
    fun chances(plan: Plan, done: List<Ball>, team: Int, seed: String, n: Int = 300): Map<Int, Double> {
        val hits = HashMap<Int, Int>()
        val rng = Rng.derive(seed, "chances", team, done.size)
        repeat(n) {
            val all = run(plan, rng, done)
            val at = all.firstOrNull { it.team == team }?.place ?: return emptyMap()
            for (b in all) if (b.place == at && b.team != team) hits.merge(b.team, 1, Int::plus)
        }
        return hits.mapValues { it.value.toDouble() / n }
    }

    /** The groups a ball had to pass over because a club of its league was there already: (place, that club). */
    fun passed(plan: Plan, before: List<Ball>, ball: Ball): List<Pair<Int, Int>> {
        val pot = plan.pots.firstOrNull { it.index == ball.pot } ?: return emptyList()
        return pot.places.filter { it < ball.place && before.none { b -> b.place == it && b.pot == ball.pot } }
            .mapNotNull { p -> before.firstOrNull { it.place == p && plan.league(it.team) >= 0 && plan.league(it.team) == plan.league(ball.team) }?.let { p to it.team } }
    }
}
