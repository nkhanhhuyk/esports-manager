package dev.uem.em.comp

import kotlin.math.sqrt

/**
 * Position-fair award picks (event, stage and season MVPs, Player of the Year): a candidate's average rating is
 * measured against the regulars of their own position, as how far above them the player is in their spread, so each
 * position of a five-player game wins about a fifth of these awards over time.
 *
 * Game ratings are fair by position, and series MVPs keep each position near a fifth (StatBook.tallyMvp), but over
 * a season the averages of supports and junglers ran higher than mid laners' (League of Legends regulars: supports
 * 1.05, mid laners 0.99), and the raw best average gave them the event and season awards (in the measured season,
 * LoL top laners 41% of the season awards and bot laners none; Dota 2 position 2 a third of the event MVPs).
 *
 * Measuring against the position evens out each position's average and spread, not the shape of its best
 * results: a position whose best players stand further out (Dota 2 mid laners) still won a third of the event MVPs
 * and the hard supports one in twelve. A running correction per game, like the series MVPs' (see [BALANCE]), keeps
 * every position near an equal share over time.
 */
object FairAward {
    /**
     * The running correction: the position of each award's winner gives up a little and the others gain, so a
     * position that wins more than its share needs a clearly better season the next time. On by default
     * (UEM_AWARD_BALANCE=0 turns it off, for measurements).
     */
    @JvmField var BALANCE = System.getenv("UEM_AWARD_BALANCE")?.let { it != "0" } ?: true

    /** A player in the running: their position (role id, null when unknown), average rating and any placement bonus. */
    class Cand(val id: Int, val pos: String?, val avg: Double, val bonus: Double = 0.0)

    /**
     * The winner among [cands], measured against [ref] (the regulars the standard of each position comes from; the
     * candidates when empty). Positions with fewer than three regulars are measured against everyone. -1 when no one.
     * With a world and a game ([w], [titleId]), the game's running correction by position counts, and the winner's
     * position is tallied: pass them only where the award is given (not to show a provisional leader).
     */
    fun pick(cands: List<Cand>, ref: List<Cand> = cands, w: dev.uem.em.model.World? = null, titleId: String? = null): Int {
        if (cands.isEmpty()) return -1
        val st = standards(ref.ifEmpty { cands })
        val lineup = if (BALANCE && w != null && titleId != null) dev.uem.em.titles.Catalogue.get(titleId).lineup.takeIf { it.size >= 2 } else null
        val off = lineup?.let { l -> w!!.ratingCal.getOrPut("$titleId|award") { DoubleArray(l.size + 1) }.takeIf { it.size == l.size + 1 } }
        fun slot(c: Cand) = lineup?.indexOf(c.pos) ?: -1
        val best = cands.maxByOrNull { c -> score(c, st) + (off?.let { o -> slot(c).takeIf { it >= 0 }?.let { o[it] * st.sd } } ?: 0.0) } ?: return -1
        if (off != null && lineup != null) slot(best).takeIf { it >= 0 }?.let { tally(off, it, lineup.size) }
        return best.id
    }

    /** The same, for several picks over one pool (sorted, best first; no running correction). */
    fun rank(cands: List<Cand>, ref: List<Cand> = cands): List<Cand> {
        val st = standards(ref.ifEmpty { cands })
        return cands.sortedByDescending { score(it, st) }
    }

    /** The winner's position gives up a little of its correction (in standard scores), the others gain; larger steps at first. */
    private fun tally(off: DoubleArray, slot: Int, n: Int) {
        val gain = 0.03 + 0.3 / (1 + off[n] / 30)
        for (s in 0 until n) off[s] = (off[s] - gain * ((if (s == slot) 1.0 else 0.0) - 1.0 / n)).coerceIn(-1.5, 1.5)
        off[n] += 1.0
    }

    private class Standards(val mean: Double, val sd: Double, val byPos: Map<String, DoubleArray>)

    private fun standards(ref: List<Cand>): Standards {
        if (ref.isEmpty()) return Standards(1.0, 0.1, emptyMap())
        val mean = ref.sumOf { it.avg } / ref.size
        val sd = sqrt(ref.sumOf { (it.avg - mean) * (it.avg - mean) } / ref.size).coerceAtLeast(0.01)
        val byPos = HashMap<String, DoubleArray>()
        for ((pos, l) in ref.groupBy { it.pos }) {
            if (pos == null || l.size < 3) continue
            val m = l.sumOf { it.avg } / l.size
            val s = sqrt(l.sumOf { (it.avg - m) * (it.avg - m) } / l.size)
            // A position whose few regulars happen to sit close together does not hand its best a huge lead.
            byPos[pos] = doubleArrayOf(m, s.coerceIn(sd * 0.5, sd * 2.0))
        }
        return Standards(mean, sd, byPos)
    }

    /** On the scale of ratings: the overall average plus the player's lead over their position, in the overall spread. */
    private fun score(c: Cand, st: Standards): Double {
        val p = c.pos?.let { st.byPos[it] } ?: return c.avg + c.bonus
        return st.mean + (c.avg - p[0]) / p[1] * st.sd + c.bonus
    }
}
