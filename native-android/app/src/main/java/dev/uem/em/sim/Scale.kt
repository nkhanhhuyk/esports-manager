package dev.uem.em.sim

import java.util.Locale

/**
 * Ratings as shown (the owner, 22 Dec 2026: "more like BBGM kinda ratings and attributes spread"). Current ability,
 * potential and attributes stay on the engines' internal scale (every engine and statistic is calibrated on it) and are
 * shown through this curve, so that the numbers read like Basketball GM's:
 *
 *  85+    generational, an all-time great
 *  75–84  MVP / All-Pro level
 *  65–74  All-Star level, a top starter
 *  55–64  a good starter
 *  45–54  a role player
 *  under 45  the fringe: bench, amateurs, prospects
 *
 * Anchors (RatingScaleProbe, 22 Dec 2026, a new world and the same world a season later): the median tier-1 starter
 * (internal 73–75) shows 55–58; their top 5 % (internal 84–88) 71–76; their top 1 % (89–92) 78–82; internal 94 and
 * up, a handful of players in all seven games, 85+. Monotonic and piecewise linear, so orderings and differences keep
 * their sense; [raw] turns a shown value back (the editor).
 */
object Scale {
    private val RAW = doubleArrayOf(0.0, 40.0, 55.0, 65.0, 70.0, 75.0, 80.0, 85.0, 88.0, 91.0, 94.0, 97.0, 100.0)
    private val SHOW = doubleArrayOf(0.0, 22.0, 35.0, 45.0, 51.0, 58.0, 65.0, 72.0, 76.0, 80.5, 85.0, 90.0, 95.0)

    private fun lerp(xs: DoubleArray, ys: DoubleArray, x: Double): Double {
        if (x.isNaN()) return x
        if (x <= xs[0]) return ys[0]
        for (i in 1 until xs.size) if (x <= xs[i]) return ys[i - 1] + (ys[i] - ys[i - 1]) * (x - xs[i - 1]) / (xs[i] - xs[i - 1])
        return ys.last()
    }

    /** The shown rating of an internal ability, potential or attribute value. */
    fun show(raw: Double): Double = lerp(RAW, SHOW, raw)

    /** The internal value of a shown rating. */
    fun raw(shown: Double): Double = lerp(SHOW, RAW, shown)

    fun show(raw: Float): Float = show(raw.toDouble()).toFloat()

    /** A shown rating as text ("57" or "57.4"). */
    fun text(raw: Double, digits: Int = 0): String = String.format(Locale.ROOT, "%.${digits}f", show(raw))

    /** A change of an internal value as a change of the shown rating ("+2.1"). */
    fun delta(from: Double, to: Double): Double = show(to) - show(from)

    val BANDS = listOf(85.0 to "Generational", 75.0 to "MVP / All-Pro", 65.0 to "All-Star", 55.0 to "Starter", 45.0 to "Role player", 35.0 to "Fringe", Double.NEGATIVE_INFINITY to "Far off")

    /** The band of a shown rating. */
    fun band(shown: Double): String = BANDS.first { shown >= it.first }.second

    /** The band's index (0 = the top) of a shown rating. */
    fun tier(shown: Double): Int = BANDS.indexOfFirst { shown >= it.first }
}
