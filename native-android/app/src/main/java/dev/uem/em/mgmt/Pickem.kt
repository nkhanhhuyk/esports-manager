package dev.uem.em.mgmt

import dev.uem.em.core.Rng
import dev.uem.em.core.counted
import dev.uem.em.model.CompTier
import dev.uem.em.model.Competition
import dev.uem.em.model.IntList
import dev.uem.em.model.IntListSerializer
import dev.uem.em.model.Message
import dev.uem.em.model.StageType
import dev.uem.em.model.World
import kotlinx.serialization.Serializable

/** The teams called for one round of a world championship. */
@Serializable
class PickRound(@Serializable(with = IntListSerializer::class) val teams: MutableList<Int> = IntList())

/** Somebody's call of a world championship: the rounds from the widest to the champion, and the points it made (-1: not over yet). */
@Serializable
class PickCall(val rounds: List<PickRound> = emptyList(), var points: Int = -1)

/** Your call of one world championship, beside those of the fans, the experts and your own staff. */
@Serializable
class PickemEntry(val compId: Int, val season: Int, val titleId: String, var day: Int, var yours: PickCall, val fans: PickCall, val experts: PickCall, val staff: PickCall)

/**
 * Pick'em (25 Dec 2026, one of the suggestions of 25 Dec): before a world championship begins you call who reaches the
 * knockout stage, the top four, the final, and who wins. The fans (who go by names), the experts (ratings and form) and
 * your staff (the better your analysts, the closer to the experts) make their calls at the same moment. Every round is
 * worth eight points in all; the points are counted when the champion is crowned and kept year after year.
 */
object Pickem {
    const val YOU = 0; const val FANS = 1; const val EXPERTS = 2; const val STAFF = 3
    val WHO = listOf("You", "Fans", "Experts", "Your staff")

    fun calls(e: PickemEntry) = listOf(e.yours, e.fans, e.experts, e.staff)

    /** A world championship itself (not its play-in). */
    fun championship(c: Competition) = c.tier == CompTier.WORLDS && c.leagueId < 0 && !c.defKey.endsWith(":playin")

    /** How many teams each round has, the widest first: those who leave the opening stage, then eight, four, two, one. */
    fun sizes(c: Competition): List<Int> {
        val field = c.teamIds.size
        val first = c.stages.firstOrNull()
        val through = if (c.stages.size < 2 || first == null) 0 else if (first.type == StageType.GROUPS) first.advance * maxOf(1, first.groups) else first.advance
        return (listOf(through) + listOf(8, 4, 2, 1).filter { through == 0 && it * 2 <= field || it < through }).filter { it in 1 until field }
    }

    /** A round in words. */
    fun label(c: Competition, i: Int): String = sizes(c).let { s ->
        when (val n = s[i]) { 1 -> "Champion"; 2 -> "Final"; else -> if (i == 0 && c.stages.size > 1) c.stages[1].name else "Top " + when (n) { 4 -> "four"; 8 -> "eight"; else -> "$n" } }
    }

    /** What one right team of a round is worth: eight points for the champion, four for a finalist, two for the top four, one for the rounds before. */
    fun worth(size: Int) = when (size) { 1 -> 8; 2 -> 4; 4 -> 2; else -> 1 }
    fun most(c: Competition) = sizes(c).sumOf { it * worth(it) }

    /** Calls are taken from the day the field is known (three days before the first match) until the first match begins. */
    fun open(w: World, c: Competition): Boolean = championship(c) && c.status == 1 && c.stages.firstOrNull()?.fixtureIds?.none { w.fixtures[it].done } == true && sizes(c).size >= 3

    fun entry(w: World, c: Competition): PickemEntry? = w.pickems.lastOrNull { it.compId == c.id }

    /** The world championships that can be called today: those of the games your club plays, or every game's without a club. */
    fun openNow(w: World): List<Competition> {
        val mine = w.orgs.getOrNull(w.userOrg)?.teams.orEmpty().map { w.teams[it] }.filter { it.active }.map { it.titleId }.toSet()
        return w.comps.filter { it.season == w.season && (mine.isEmpty() || it.titleId in mine) && open(w, it) }
    }

    /** Why a call is not complete or not possible yet; null: it can be made. */
    fun problem(c: Competition, rounds: List<Collection<Int>>): String? {
        val sizes = sizes(c)
        for ((i, n) in sizes.withIndex()) {
            val r = rounds.getOrNull(i).orEmpty()
            if (r.size != n) return "${label(c, i)}: ${r.size} of $n chosen"
            if (r.any { it !in c.teamIds }) return "Only teams of the event can be chosen"
            if (i > 0 && r.any { it !in rounds[i - 1] }) return "Everybody in \"${label(c, i)}\" must be in the round before"
        }
        val group = groupOf(c)
        if (group.isNotEmpty()) for ((g, n) in rounds[0].groupingBy { group[it] }.eachCount()) if (g != null && n > c.stages[0].advance) return "Only ${c.stages[0].advance} of group ${'A' + g} go through"
        return null
    }

    /** The opening groups (empty for any other opening stage, and where nobody is cut by group). */
    fun groupOf(c: Competition): Map<Int, Int> = c.stages.firstOrNull()?.takeIf { c.stages.size > 1 && it.type == StageType.GROUPS }?.standings?.associate { it.teamId to it.group }.orEmpty()

    /** Makes or changes your call. False: not possible (any more). */
    fun call(w: World, c: Competition, rounds: List<Collection<Int>>): Boolean {
        if (!open(w, c) || problem(c, rounds) != null) return false
        val yours = PickCall(rounds.map { PickRound(IntList.of(it.toList())) })
        val old = entry(w, c)
        if (old != null) { old.yours = yours; old.day = w.day }
        else w.pickems.add(PickemEntry(c.id, c.season, c.titleId, w.day, yours, guess(w, c, FANS), guess(w, c, EXPERTS), guess(w, c, STAFF)))
        return true
    }

    // ------------------------------------------------------------------------------------- the others

    /** What the others go by, for every team: names (fans), rating and form (experts), the same seen through your staff's eyes. */
    private fun marks(w: World, c: Competition, who: Int): Map<Int, Double> {
        val rng = Rng.derive(w.seed, "pickem", c.id, who)
        val quality = if (who == STAFF) w.orgs.getOrNull(w.userOrg)?.teams?.firstOrNull { w.teams[it].titleId == c.titleId && w.teams[it].active }?.let { Staffing.staffScore(w, w.teams[it]) } ?: 45.0 else 0.0
        val lately = form(w, c)
        return c.teamIds.associateWith { id ->
            val t = w.teams[id]
            val form = lately[id] ?: 0.0
            when (who) {
                FANS -> kotlin.math.ln(1 + (w.orgs[t.orgId].fans.coerceAtLeast(0.0))) * 26 + t.elo * .55 + rng.normal(0.0, 22.0)
                EXPERTS -> t.elo + form + rng.normal(0.0, 14.0)
                // (Weak staff: a spread of about 60 rating points; the best: about 15. They know their own players a little better.)
                else -> t.elo + form * .7 + rng.normal(0.0, 15 + (100 - quality).coerceIn(0.0, 100.0) * .55) + if (w.isUserTeam(id)) 12 else 0
            }
        }
    }

    /** The field's results of the last four months, as rating points: 30 for winning everything, -30 for losing everything. */
    private fun form(w: World, c: Competition): Map<Int, Double> {
        val field = c.teamIds.toSet()
        val series = HashMap<Int, IntArray>()
        for (x in w.comps) if (x.titleId == c.titleId && x.season == c.season) for (st in x.stages) for (fid in st.fixtureIds) {
            val f = w.fixtures[fid]
            if (!f.done || f.day < w.day - 120) continue
            for (id in intArrayOf(f.a, f.b)) if (id in field) series.getOrPut(id) { IntArray(2) }.let { it[0]++; if (f.winner == id) it[1]++ }
        }
        return series.mapValues { (_, n) -> (n[1].toDouble() / n[0] - .5) * 60 }
    }

    /** A full call by [marks]: round after round the best that can still be there (two of a group go through, where groups open the event). */
    fun by(c: Competition, marks: Map<Int, Double>): PickCall {
        val group = groupOf(c)
        val order = c.teamIds.sortedWith(compareByDescending<Int> { marks[it] ?: 0.0 }.thenBy { it })
        val rounds = ArrayList<PickRound>()
        var from = order
        for ((i, n) in sizes(c).withIndex()) {
            from = if (i == 0 && group.isNotEmpty()) { val left = HashMap<Int, Int>(); order.filter { t -> val g = group[t] ?: -1; (left[g] ?: 0) < c.stages[0].advance && true.also { left.merge(g, 1, Int::plus) } }.take(n) } else from.take(n)
            rounds.add(PickRound(IntList.of(from)))
        }
        return PickCall(rounds)
    }

    private fun guess(w: World, c: Competition, who: Int) = by(c, marks(w, c, who))

    /** A call by today's ratings: a start for your own. */
    fun byRating(w: World, c: Competition) = by(c, c.teamIds.associateWith { w.teams[it].elo })

    // ------------------------------------------------------------------------------------- what happened

    /** The teams that really reached each round, as far as it is settled (null: still open). */
    fun reached(w: World, c: Competition): List<Set<Int>?> {
        val sizes = sizes(c)
        val ko = c.stages.lastOrNull()
        return sizes.mapIndexed { i, n ->
            when {
                c.done -> if (i == 0 && c.stages.size > 1) ko!!.teamIds.toSet() else c.placements.take(n).toSet()
                ko == null || ko.status == 0 -> null
                i == 0 && c.stages.size > 1 -> ko.teamIds.toSet()
                n == 2 -> ko.bracket.firstOrNull { it.isFinal }?.takeIf { it.teamA >= 0 && it.teamB >= 0 }?.let { setOf(it.teamA, it.teamB) }
                n == 1 -> null
                else -> {
                    // Everybody beaten for good below this round is out; settled once only [n] are left.
                    val out = ko.bracket.filter { it.loser >= 0 && it.elimPlace > n }.map { it.loser }.toSet()
                    ko.teamIds.filter { it !in out }.takeIf { it.size == n }?.toSet()
                }
            }
        }
    }

    /** Points of a call by what is settled so far. */
    fun points(c: Competition, call: PickCall, reached: List<Set<Int>?>): Int =
        sizes(c).withIndex().sumOf { (i, n) -> reached.getOrNull(i)?.let { r -> call.rounds.getOrNull(i)?.teams.orEmpty().count { it in r } * worth(n) } ?: 0 }

    fun wrote(m: dev.uem.em.model.Message): Boolean = m.from == "Pick'em"

    /** The championship is over: the points are counted, and you hear how you did. */
    fun settle(w: World, c: Competition) {
        val e = entry(w, c) ?: return
        val r = reached(w, c)
        val all = calls(e)
        for (x in all) x.points = points(c, x, r)
        // A result of it that you asked not to be told waits, and so do the points: the page has both once you have seen it.
        if (Spoilers.inComp(w, c.id).isNotEmpty()) {
            w.inbox.add(Message(w.day, "Pick'em", "${c.short}: the points of your call are counted", "${c.name} is over. How your call did is on the Pick'em page once you have seen the covered results."))
            return
        }
        val best = all.drop(1).maxOf { it.points }
        val years = w.pickems.count { it.titleId == e.titleId && it.yours.points >= 0 }
        val champ = c.placements.firstOrNull()?.let { w.teams[it].name } ?: return
        val right = e.yours.rounds.lastOrNull()?.teams?.firstOrNull() == c.placements.firstOrNull()
        w.inbox.add(Message(w.day, "Pick'em", "${c.short}: ${counted(e.yours.points, "point")} for your call",
            "$champ won the championship${if (right) ", as you called it" else ""}. You made ${e.yours.points} of ${most(c)} points; the fans ${e.fans.points}, the experts ${e.experts.points}, your staff ${e.staff.points}. " +
                when { e.yours.points > best -> "Nobody called it better."; e.yours.points == best -> "Only level with the best of them."; e.yours.points > all.drop(1).minOf { it.points } -> "Not the worst call of the four."; else -> "The others knew better this time." } +
                if (years > 1) " It was your call number $years in this game." else ""))
    }

    /** Your years: for each of the four, the points of the championships that are over (newest first); one with covered results waits. */
    fun history(w: World): List<PickemEntry> = w.pickems.filter { it.yours.points >= 0 && w.comps.getOrNull(it.compId)?.let { c -> Spoilers.settled(w, c) } != false }.sortedByDescending { it.day }
}
