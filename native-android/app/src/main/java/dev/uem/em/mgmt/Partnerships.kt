package dev.uem.em.mgmt

import dev.uem.em.game.BoxStore
import dev.uem.em.model.*
import dev.uem.em.titles.*

/** Group actual teammates by the roles played in each retained game. */
class Partnerships(private val t: TitleDef) {
    data class Pairing(val a: Int, val b: Int, val group: String)
    class Totals {
        var games = 0
        var wins = 0
        var kills = 0
        var deaths = 0
        var assists = 0
        val kda get() = (kills + assists).toDouble() / maxOf(1, deaths)
    }
    val rows = mutableMapOf<Pairing, Totals>()
    var retained = 0
    var missingSeries = 0
    private val k = t.statIndex.getValue("k")
    private val d = t.statIndex.getValue("d")
    private val a = t.statIndex.getValue("a")

    fun add(game: GameRecord, side: Int) {
        val lines = game.lines.filter { it.team == side && it.playerId >= 0 }.distinctBy { it.playerId }
        if (lines.size < 2) return
        retained++
        for (i in lines.indices) for (j in i + 1 until lines.size) {
            val x = lines[i]
            val y = lines[j]
            val group = if (!t.isMoba) "Shooter pairs" else {
                val roles = setOf(RoleMeta.pos(x.roleId), RoleMeta.pos(y.roleId))
                when (roles) {
                    setOf(RoleMeta.BOT, RoleMeta.SUPPORT) -> RoleMeta.botLane(t.id) + " + support"
                    setOf(RoleMeta.MID, RoleMeta.JUNGLE) -> if (t.id == "dota2") "Mid + position 4" else "Mid + jungle"
                    else -> continue
                }
            }
            val key = Pairing(minOf(x.playerId,y.playerId), maxOf(x.playerId,y.playerId), group)
            val totals = rows.getOrPut(key) { Totals() }
            totals.games++
            if (side == game.winner) totals.wins++
            for (line in listOf(x, y)) {
                totals.kills += line.s.getOrElse(k) { 0.0 }.toInt()
                totals.deaths += line.s.getOrElse(d) { 0.0 }.toInt()
                totals.assists += line.s.getOrElse(a) { 0.0 }.toInt()
            }
        }
    }

    companion object {
        fun read(w: World, team: Team, season: Int): Partnerships {
            val report = Partnerships(Catalogue.get(team.titleId))
            val series = w.fixtures.filter { f -> f.done && (f.a == team.id || f.b == team.id) &&
                w.comps.getOrNull(f.compId)?.season == season }.sortedBy { it.page }
            for (f in series) {
                val record = BoxStore.get(w, f.id)
                if (record == null) report.missingSeries++
                else for (g in record.games) report.add(g, if (f.a == team.id) 0 else 1)
            }
            return report
        }
    }
}
