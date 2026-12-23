package dev.uem.em.mgmt

import dev.uem.em.core.counted
import dev.uem.em.model.GameRecord
import dev.uem.em.sim.*
import dev.uem.em.titles.TitleDef

/** Review only evidence kept with the game. Never read today's ability or patch into a past loss. */
object LossReview {
    class Finding(val label: String, val detail: String, val player: Int = -1)

    fun read(t: TitleDef, g: GameRecord): List<Finding> {
        val side = 1-g.winner
        val team = g.lines.filter { it.team == side }
        if (team.isEmpty()) return emptyList()
        val out = ArrayList<Finding>()
        val draft = team.mapNotNull { line -> t.charIndex[line.charId]?.let { line to it } }
        val unusual = draft.firstOrNull { (line,c) -> line.roleId != "flex" && !c.fits(t.role(line.roleId)) }
        if (unusual != null) {
            val (line,c) = unusual
            out.add(Finding("Draft","Unusual assignment · ${c.name} in ${t.role(line.roleId).name}. Check the matchup before repeating it.",line.playerId))
        } else if (draft.isNotEmpty()) {
            val repeated = draft.groupingBy { it.second.cls }.eachCount().maxByOrNull { it.value }
            if (repeated != null && repeated.value >= 3)
                out.add(Finding("Draft","${repeated.value} picks shared the ${repeated.key} class. Review coverage against counters."))
        }
        if (t.isMoba) {
            t.statIndex["gold"]?.let { k ->
                val gap = g.lines.sumOf { it.s.getOrElse(k){0.0} * (if (it.team==side) -1 else 1) }.toInt()
                if (gap > 0) out.add(Finding("Economy","Finished $gap gold behind. Check lanes and resource access before the next fight."))
            }
            if (g.objs.isNotEmpty()) {
                val taken = g.objs.count { (it and 1) == side }
                if (taken*2 < g.objs.size) out.add(Finding("Objectives","Secured $taken of ${g.objs.size}. Review vision and recall timings."))
            }
            val rp = g.replay
            if (rp != null && rp.step > 0 && ReplayPos.samples(rp) > 0) {
                val slots = team.associate { it.playerId to rp.pids.indexOf(it.playerId) }.filterValues { it >= 0 }
                val alone = HashMap<Int,Int>()
                for (e in ReplayCodec.events(rp,t)) {
                    if (e.kind != "kill" || e.b !in slots || slots.size < 2) continue
                    val index = ((e.t-1).coerceAtLeast(0)/rp.step).coerceAtMost(ReplayPos.samples(rp)-1)
                    val v = ReplayPos.unit(rp,index,slots.getValue(e.b))
                    if (MobaEngine.unitHp(v) == 0) continue
                    val nearby = slots.any { (id,i) ->
                        val u = ReplayPos.unit(rp,index,i)
                        val dx = MobaEngine.unitX(u)-MobaEngine.unitX(v)
                        val dy = MobaEngine.unitY(u)-MobaEngine.unitY(v)
                        id != e.b && MobaEngine.unitHp(u)>0 && dx*dx+dy*dy <= 150*150
                    }
                    if (!nearby) alone[e.b] = (alone[e.b] ?: 0)+1
                }
                alone.maxByOrNull { it.value }?.let {
                    out.add(Finding("Positioning","No live ally within 15% of map width at the sample before ${counted(it.value,"death")}. Check isolation and cover.",it.key))
                }
            }
        } else {
            ShooterEconomy.EconLog.parse(g.econ)?.rounds?.let { rounds ->
                val poor = rounds.filter { (if (side == 0) it.buyA else it.buyB) in 2..3 }
                if (poor.isNotEmpty()) out.add(Finding("Economy","Lost ${poor.count { it.winner != side }} of ${poor.size} force or eco rounds. Review buy timing."))
                val sites = rounds.count { it.winner != side && it.how in 1..2 }
                if (sites>0) out.add(Finding("Site control","Lost ${counted(sites,"round")} to detonations or defuses. Review post-plant positions and retakes."))
            }
        }
        t.statIndex["d"]?.let { k ->
            val worst = team.maxByOrNull { it.s.getOrElse(k){0.0} } ?: return@let
            val count = worst.s.getOrElse(k){0.0}.toInt()
            if (count > 0) out.add(Finding("Individual review","${counted(count,"death")}. Check whether teammates were in position to trade or protect them.",worst.playerId))
        }
        return out
    }
}
