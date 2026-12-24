package dev.uem.em.sim

import dev.uem.em.model.Player
import dev.uem.em.model.SynergyRef
import dev.uem.em.model.Team
import dev.uem.em.model.World
import dev.uem.em.titles.Catalogue
import dev.uem.em.titles.TitleDef

/**
 * What a player would change in a team's lineup (the owner, 24 Dec 2026: sort transfer lists and scouting results by how much
 * a player would lift the lineup's synergy, and let rival clubs sign for it too). The player takes the place of whoever plays
 * their main position there, and the lineup's synergy is worked out again the way the team page and the matches do it
 * ([Composites.score]): a skill nobody in the lineup stands out at counts most, one that is covered already hardly at all.
 *
 * It only reads the world, and only while it is asked: one object can rate a whole transfer list, off the main thread.
 */
class LineupFit private constructor(private val w: World, val teamId: Int, private val t: TitleDef, private val ref: SynergyRef, lineup: List<Int>) {
    /**
     * A player in the lineup: [replaces] whom (-1: nobody plays there), how much the synergy moves ([synergy], in percent of
     * the lineup's play in a match, as on the team page; [score]: the cover score behind it), the skill the lineup is short of
     * that they bring ([covers]) and one nobody would stand out at any more ([opens]), and what the lineup gains in all, their
     * own play and the synergy together, in points of team strength ([strength]). [level]: their ability against the player
     * they replace.
     */
    class Change(val replaces: Int, val score: Double, val synergy: Double, val covers: String?, val opens: String?, val strength: Double, val level: Double)

    private val names = Composites.skills(t).map { it.name }
    private val nk = names.size
    /** Who plays in each position now (-1: nobody). */
    val seats: List<Int> = t.lineupRoles.indices.map { i -> lineup.getOrElse(i) { -1 }.takeIf { it in w.players.indices } ?: -1 }
    /** Each position's skills against what its players usually have, and how well it is played (nobody there: null and 0). */
    private val rows: Array<DoubleArray?> = Array(seats.size) { i -> w.players.getOrNull(seats[i])?.let { stand(it, i) } }
    private val play = DoubleArray(seats.size) { i -> w.players.getOrNull(seats[i])?.let { effect(it, i) } ?: 0.0 }
    private val coverNow: List<Composites.Cover>? = covers(rows)
    private val scoreNow: Double? = scoreOf(rows)

    /** The skills nobody in the lineup stands out at, the widest gap first. */
    val gaps: List<String> = coverNow.orEmpty().filter { it.stand < -Composites.HOLE }.sortedBy { it.stand }.map { it.skill }
    /** The lineup's synergy now, in percent of its play in a match. */
    val synergy: Double = scoreNow?.let { (Composites.factorOf(ref, it) - 1) * 100 } ?: 0.0

    private fun stand(p: Player, slot: Int): DoubleArray {
        val c = Composites.of(p, t, t.lineupRoles[slot].id)
        return DoubleArray(nk) { k -> c[k] - ref.peers[slot * nk + k] }
    }

    private fun effect(p: Player, slot: Int): Double = Ratings.effectiveness(p, t, t.lineupRoles[slot])

    private fun scoreOf(rows: Array<DoubleArray?>): Double? = there(rows)?.let { Composites.score(it, ref.lead) }
    private fun covers(rows: Array<DoubleArray?>): List<Composites.Cover>? = there(rows)?.let { Composites.cover(t, it, ref.lead) }
    /** The players there are, as an array (fewer than two make no lineup). */
    private fun there(rows: Array<DoubleArray?>): Array<DoubleArray>? = rows.filterNotNull().let { if (it.size < 2) null else it.toTypedArray() }

    /** What [p] would change here; null for someone who plays in the lineup already, of another game, or whose position its lineups do not have. */
    fun change(p: Player): Change? {
        if (p.titleId != t.id || p.id in seats) return null
        // (A position two players share: the place where they help more.)
        return t.lineupRoles.indices.filter { t.lineupRoles[it].id == p.mainRole }.mapNotNull { at(p, it) }.maxByOrNull { it.strength }
    }

    private fun at(p: Player, slot: Int): Change? {
        val with = rows.copyOf().also { it[slot] = stand(p, slot) }
        val after = scoreOf(with) ?: return null
        val c = covers(with) ?: return null
        // Where they are among the players there are (an empty seat has no line).
        val me = (0 until slot).count { with[it] != null }
        val out = w.players.getOrNull(seats[slot])
        val base = scoreNow ?: after
        val f0 = Composites.factorOf(ref, base)
        val f1 = Composites.factorOf(ref, after)
        val s0 = play.sum() / play.size
        val s1 = s0 + (effect(p, slot) - play[slot]) / play.size
        val before = coverNow
        val brings = if (before == null) null else (0 until nk).filter { k -> c[k].leader == me && before[k].stand < 0 && c[k].stand - before[k].stand >= BRINGS }.maxByOrNull { c[it].stand - before[it].stand }
        val opens = if (before == null) null else (0 until nk).filter { k -> before[k].stand >= -Composites.HOLE && c[k].stand < -Composites.HOLE }.minByOrNull { c[it].stand }
        return Change(seats[slot], after - base, (f1 - f0) * 100, brings?.let { names[it] }, opens?.let { names[it] }, s1 * f1 - s0 * f0, p.ca - (out?.ca ?: 0.0))
    }

    private val plain = arrayOfNulls<Double>(seats.size)

    /** The match factor with somebody in [slot] who stands out at nothing: what the others make together. */
    private fun without(slot: Int): Double = plain[slot] ?: run {
        val others = rows.filterIndexed { i, _ -> i != slot }.filterNotNull()
        val mean = if (others.isEmpty()) 0.0 else others.sumOf { it.sum() } / (others.size * nk)
        (scoreOf(rows.copyOf().also { it[slot] = DoubleArray(nk) { mean } })?.let { Composites.factorOf(ref, it) } ?: 1.0).also { plain[slot] = it }
    }

    /**
     * What a player's skills are worth to the others in a position, in points of one player's ability: how much better the lineup plays
     * together with them than with somebody who stands out at nothing. Clubs add it to the ability of their starters and of the
     * players they could sign when they compare them (one percent of synergy is worth about three points at one position).
     */
    fun worth(p: Player, slot: Int): Double {
        val with = scoreOf(rows.copyOf().also { it[slot] = if (seats[slot] == p.id) rows[slot] else stand(p, slot) }) ?: return 0.0
        val there = play.filter { it > 0 }
        return (Composites.factorOf(ref, with) - without(slot)) * (if (there.isEmpty()) 0.0 else there.average()) * play.size
    }

    companion object {
        /** A player brings a skill when the lineup would be at least this much better covered there. */
        private const val BRINGS = 0.75

        /** For a team's lineup as it stands (or the best one its players make). Null before the game's first synergy reference. */
        fun of(w: World, team: Team): LineupFit? {
            val t = Catalogue.get(team.titleId)
            val lineup = team.lineup.takeIf { it.size == t.lineupRoles.size && it.all { id -> id >= 0 } } ?: Lineups.auto(w, team)
            return of(w, team, lineup)
        }

        fun of(w: World, team: Team, lineup: List<Int>): LineupFit? {
            val t = Catalogue.get(team.titleId)
            val ref = Composites.ref(w, t.id)?.takeIf { Composites.ready(it, t) } ?: return null
            return LineupFit(w, team.id, t, ref, lineup)
        }

        /** "+0.8%", as synergy is shown on the team page. */
        fun percent(v: Double): String = (if (v >= 0.05) "+" else "") + "%.1f%%".format(v).let { if (it.trimStart('-').none { c -> c in '1'..'9' }) it.trimStart('-') else it }
    }
}
