package dev.uem.em.ui

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import dev.uem.em.mgmt.*
import dev.uem.em.model.*
import dev.uem.em.sim.Subs
import dev.uem.em.titles.Catalogue

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PlaybookCard(vm: GameVm, w: World, f: Fixture, team: Team, plan: PrepPlan?, locked: Boolean) {
    val t = Catalogue.get(team.titleId)
    val c = w.comps[f.compId]
    var open by rememberSaveable(f.id, team.id) { mutableStateOf(false) }
    var slot by rememberSaveable(f.id, team.id) { mutableIntStateOf(0) }
    var status by remember(f.id) { mutableStateOf("") }
    val book = team.playbooks.firstOrNull { it.slot == slot+1 }
    val current = plan?.starters?.ifEmpty { team.lineup } ?: team.lineup
    Card("Tactical playbooks") {
        Muted("Save starters, emphasis, style and draft priorities together. Loading applies to this series only.")
        if (team.surprisePick.isNotEmpty()) t.charIndex[team.surprisePick]?.let {
            KV("Private pick",it.name)
        }
        if (team.surpriseStyle.isNotEmpty()) KV("Private style",team.surpriseStyle)
        if (team.surprisePick.isNotEmpty() || team.surpriseStyle.isNotEmpty())
            Muted("A rehearsed surprise helps in game one. Showing it in competition ends the advantage.")
        Study.previous(w,team,if (team.id==f.a) f.b else f.a)?.let { read ->
            KV("Last loss to this opponent",t.charIndex[read.pick]?.name ?: t.mapName(read.map))
        }
        Pill(if (open) "Close playbooks" else "Show playbooks") { open = !open }
        if (!open) return@Card
        Tabs((1..3).map { "Plan $it" },slot) { slot=it; status="" }
        if (book != null) {
            Muted(listOf(Prep.LABEL[book.emphasis] ?: book.emphasis,book.style, t.mapName(book.map)).filter { it.isNotBlank() }.joinToString(" · "))
            PlayerNames(w,book.starters)
        } else Muted("Empty slot")
        if (!locked) {
            FlowRow {
                if (book != null) Pill("Use for series",Ui.accent) {
                    status = if (Playbooks.apply(w,f,team,book)) "Loaded for this match." else "A starter is unavailable or ineligible. Save a fresh lineup."
                    vm.edit()
                }
                Pill(if (book == null) "Save current" else "Replace with current") {
                    status = if (Playbooks.save(team,slot+1,plan)) "Saved plan ${slot+1}." else "Choose a complete lineup first."
                    vm.edit()
                }
                if (book != null) Pill("Clear slot") {
                    team.playbooks = team.playbooks.filterNot { it.slot == slot+1 }
                    status = ""
                    vm.edit()
                }
            }
            if (status.isNotEmpty()) Muted(status)
        }
        Muted("Series starters")
        PlayerNames(w,current.filter { it >= 0 })
        if (!locked && current.size == t.teamSize) {
            var pos by rememberSaveable(f.id,team.id) { mutableIntStateOf(0) }
            Select("Position", t.lineupRoles.map { it.name },pos) { pos=it }
            for (id in team.roster) {
                val p = w.players[id]
                if (id in current || !Subs.plays(p,t.lineup[pos]) || !Subs.canPlay(w,c,team,p) ||
                    !Subs.importsAllow(w,team,current,pos,p)) continue
                FlowRow {
                    PlayerLink(w,id)
                    Pill("Start instead") {
                        Prep.edit(w,f.id,team.id)?.starters = current.toMutableList().also { it[pos]=id }
                        status = ""
                        vm.edit()
                    }
                }
            }
            if (!plan?.starters.isNullOrEmpty()) Pill("Use normal lineup") {
                plan?.starters = emptyList()
                vm.edit()
            }
            if (!Playbooks.valid(w,team,c,current)) Muted("If these starters are ineligible on match day, the usual lineup and cover rules apply.")
        }
        if (t.isMoba && t.characters.isNotEmpty()) {
            val b = plan?.board ?: DraftBoard()
            val pool = remember(t.characters) { t.characters.sortedBy { it.name } }
            val labels = remember(pool) { listOf("Coach decides") + pool.map { it.name } }
            Muted("Draft board · automatic picks only. Counters take priority once a threat appears. Flex picks can fill another open role. Unavailable picks are skipped.")
            @Composable fun choice(label: String, id: String, change: (String) -> DraftBoard) {
                val index = pool.indexOfFirst { it.id == id }+1
                if (locked) KV(label,labels[index])
                else SearchSelect(label,labels,index) { i ->
                    Prep.edit(w,f.id,team.id)?.board = change(pool.getOrNull(i-1)?.id.orEmpty())
                    vm.edit()
                }
            }
            choice("First choice",b.priority) { b.copy(priority=it) }
            if (t.draft.mode == "sequential") {
                choice("Ban",b.ban) { b.copy(ban=it) }
                choice("If they pick",b.threat) { b.copy(threat=it) }
                choice("Answer with",b.counter) { b.copy(counter=it) }
            }
            choice("Flex pick",b.flex) { b.copy(flex=it) }
            choice("Fallback",b.backup) { b.copy(backup=it) }
        }
    }
}
