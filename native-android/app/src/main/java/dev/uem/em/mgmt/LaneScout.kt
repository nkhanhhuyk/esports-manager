package dev.uem.em.mgmt

import dev.uem.em.game.BoxStore
import dev.uem.em.model.*
import dev.uem.em.sim.Early
import dev.uem.em.titles.TitleDef

/** Team firsts survive box retention. Lane means use the actual position in each retained game. */
class LaneScout(val team: Int, val t: TitleDef) {
    class Lane {
        var n = 0
        var gold = 0.0
        var cs = 0.0
        var ahead = 0
        fun record(g: Int, c: Int) {
            n++
            gold += g.toDouble()
            cs += c.toDouble()
            if (g > 0) ahead++
        }
    }
    val marks = Early.marks(t.id)
    val lanes = List(2) { List(t.lineup.size) { Lane() } }
    private val totals = DoubleArray(Early.N)
    private val box = DoubleArray(Early.N)
    private val stats get() = if (totals[Early.G_E] > 0) totals else box
    val games get() = (stats[Early.G_E] / t.teamSize).toInt()
    fun rate(slot: Int): Double? = if (stats[Early.G_E] > 0) stats[slot] * 100 / stats[Early.G_E] else null

    fun add(g: GameRecord, side: Int) {
        if (!Early.has(g)) return
        val e = g.early
        box[Early.G_E] += t.teamSize.toDouble()
        if (e[Early.H_FB] == side) box[Early.T_FB] += t.teamSize.toDouble()
        if (e[Early.H_FT] == side) box[Early.T_FT] += t.teamSize.toDouble()
        if (e[Early.H_FO] == side) box[Early.T_FO] += t.teamSize.toDouble()
        for ((i, line) in g.lines.withIndex()) {
            if (line.team != side) continue
            val slot = t.lineup.indexOf(line.roleId)
            val j = Early.opponent(g.lines, i)
            if (slot < 0 || j < 0) continue
            for (m in marks.indices) {
                val offset = Early.HEAD + 3 * m
                val a = offset + Early.PER * i
                val b = offset + Early.PER * j
                if (e[m + Early.H_MA] == marks[m] * 60 && e[a] >= 0 && e[b] >= 0)
                    lanes[m][slot].record(e[a] - e[b], e[a + 1] - e[b + 1])
            }
        }
    }

    companion object {
        fun read(w: World, t: TitleDef, mine: Int, opponent: Int): List<LaneScout> {
            val sides = listOf(LaneScout(mine, t), LaneScout(opponent, t))
            for (p in w.players) if (p.titleId == t.id) {
                for (line in p.stats.linesWhere { season, title, id ->
                    season == w.season && title == t.id && (id == mine || id == opponent)
                }) {
                    val a = sides[if (line.teamId == mine) 0 else 1].totals
                    for (i in a.indices) a[i] += Early.at(line.s, t, i)
                }
            }
            for (f in w.fixtures.asSequence().filter { f ->
                f.done && f.titleId == t.id && (f.a == mine || f.a == opponent || f.b == mine || f.b == opponent) &&
                    w.comps.getOrNull(f.compId)?.season == w.season
            }.sortedBy { it.page }) {
                val games = BoxStore.get(w, f.id)?.games ?: continue
                for (side in sides) if (f.a == side.team || f.b == side.team)
                    for (g in games) side.add(g, if (f.a == side.team) 0 else 1)
            }
            return sides
        }
    }
}
