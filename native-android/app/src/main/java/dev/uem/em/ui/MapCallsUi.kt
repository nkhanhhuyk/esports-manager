package dev.uem.em.ui

import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import dev.uem.em.mgmt.MapPools
import dev.uem.em.mgmt.Prep
import dev.uem.em.model.*
import dev.uem.em.sim.Subs
import dev.uem.em.titles.Catalogue
import kotlin.math.roundToInt

@Composable
internal fun MapCalls(vm:GameVm,w:World,f:Fixture,team:Team,plan:PrepPlan?,locked:Boolean) {
    val t=Catalogue.get(team.titleId)
    val maps=MapPools.poolIds(w,t.id)
    if (maps.isEmpty()) return
    val calls=plan?.calls.orEmpty()
    var selected by rememberSaveable(f.id,team.id) { mutableIntStateOf(0) }
    val map=maps.getOrElse(selected) { maps.first() }
    Select("Map",maps.map { t.mapName(it) },maps.indexOf(map)) { selected=it }
    fun save(key:String,value:String?) {
        val p=Prep.edit(w,f.id,team.id) ?: return
        p.calls=if (value==null) p.calls-key else p.calls+(key to value)
        vm.edit()
    }
    Note("Only eligible players on the match bench can come in. Between maps the two-change series limit applies. Coach fills gaps or unavailable agents.")
    for ((i,role) in t.lineupRoles.withIndex()) {
        val key="starter/$map/$i"
        val agent="agent/$map/$i"
        val selectedId=calls[key]?.toIntOrNull()
        val regular=plan?.starters?.getOrNull(i) ?: team.lineup.getOrNull(i)
        val id=selectedId ?: regular
        KV(role.name) {
            if (id!=null && id in w.players.indices) PlayerLink(w,id) else Muted("Coach")
        }
        if (locked) {
            calls[agent]?.let { Instructions(t.charIndex[it]?.name ?: it) }
            continue
        }
        if (selectedId!=null) Pill("Use regular starter") { save(key,null) }
        for (pid in team.roster) {
            if (pid==id || pid==regular) continue
            val p=w.players[pid]
            if (!Subs.plays(p,role.id) || !Subs.canPlay(w,w.comps[f.compId],team,p)) continue
            if (t.lineup.indices.any { j -> j!=i && (calls["starter/$map/$j"]?.toIntOrNull()
                    ?: plan?.starters?.getOrNull(j) ?: team.lineup.getOrNull(j)) == pid }) continue
            KV("Alternative") { PlayerLink(w,pid) }
            Pill("Start in "+role.short) { save(key,pid.toString()) }
        }
        val lanes=dev.uem.em.titles.LaneFit.now(w,t)
        val choices=t.characters.filter { c -> (role.id=="flex" || lanes.plays(c,role)) &&
            t.lineup.indices.none { j -> j!=i && calls["agent/$map/$j"]==c.id } }.sortedBy { it.name }
        val p=id?.let { w.players.getOrNull(it) }
        val labels=listOf("Coach")+choices.map { it.name+" · "+(p?.profChar?.get(it.id)?.roundToInt()?.toString() ?: "—")+if (role.id!="flex" && !it.fits(role)) " · off-role" else "" }
        Select("Agent · mastery",labels,1+choices.indexOfFirst { it.id==calls[agent] }) { save(agent,choices.getOrNull(it-1)?.id) }
    }
}
