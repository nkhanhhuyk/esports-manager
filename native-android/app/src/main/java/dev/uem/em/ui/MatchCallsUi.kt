package dev.uem.em.ui

import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import dev.uem.em.model.*
import dev.uem.em.mgmt.Prep
import dev.uem.em.sim.MatchCalls
import dev.uem.em.titles.Catalogue
import kotlin.math.roundToInt

@Composable
internal fun MatchCallsCard(vm:GameVm,w:World,f:Fixture,team:Team,plan:PrepPlan?,locked:Boolean) {
    val options=MatchCalls.options(team.titleId)
    if (options.isEmpty()) return
    var open by rememberSaveable(f.id,team.id) { mutableStateOf(false) }
    val calls=plan?.calls.orEmpty()
    Card(Catalogue.get(team.titleId).short+" · match calls") {
        Pill(if (open) "Close" else if (calls.isEmpty()) "Coach decides" else "Review calls") { open=!open }
        if (!open) return@Card
        Note("Optional for this series. Save a playbook to reuse your choices.")
        if (team.titleId=="mlbb") {
            Muted("Regional opening · "+dev.uem.em.sim.River.identity(team.region,w.season)+" · changes every two seasons")
            Note("Funnelling shifts income toward jungle. Double support drafts a support mid alongside roam. The draft board comes first.")
        }
        if (team.titleId=="dota2") {
            Note("Captain leadership affects draft reads. Flex favours heroes with several role fits. Farm calls divide shared waves. Keep gold reserves buyback after minute 25 when available.")
            Note("Smoke hides a Roshan approach from distant vision until contact. Waiting for Aegis still allows a push with a two-player advantage.")
        }
        if (team.titleId=="hok") {
            val mode=dev.uem.em.comp.Fearless.played(Catalogue.get(team.titleId),w.comps[f.compId])
            Muted("Draft rule · ${dev.uem.em.comp.Fearless.LABEL[mode]}. Under the Fearless rules, games after the opener give 50% more hero mastery growth.")
        }
        if (team.titleId=="wildrift") Note("Short game favours early pressure. Late game favours scaling. This overrides the draft style for this series.")
        if (team.titleId=="cs2") {
            val t=Catalogue.get(team.titleId)
            val ids=dev.uem.em.mgmt.MapPools.poolIds(w,t.id)
            Note("The veto weighs opponent strength, the weakest starter or your strongest specialist. Tap a player for their complete map pool.")
            for (pid in plan?.starters.orEmpty().ifEmpty { team.lineup }) {
                val p=w.players.getOrNull(pid) ?: continue
                val top=ids.sortedByDescending { p.profMap[it] ?: 40.0 }.take(3)
                PlayerLink(w,pid)
                Muted(top.joinToString(" · ") { t.mapName(it)+" "+(p.profMap[it]?.roundToInt() ?: 40) })
            }
        }
        if (team.titleId=="valorant") MapCalls(vm,w,f,team,plan,locked)
        for (option in options) {
            val key=option.key
            if (locked) KV(option.label,calls[key] ?: "Coach")
            else Select(option.label,option.choices,option.choices.indexOf(calls[key]).coerceAtLeast(0)) { i ->
                val edit=Prep.edit(w,f.id,team.id) ?: return@Select
                edit.calls=if (i==0) edit.calls-key else edit.calls+(key to option.choices[i])
                vm.edit()
            }
        }
    }
}
