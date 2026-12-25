package dev.uem.em.ui

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import dev.uem.em.mgmt.*
import dev.uem.em.model.*
import dev.uem.em.sim.Subs
import dev.uem.em.titles.Catalogue

@Composable
internal fun RotationCard(vm: GameVm, w: World, f: Fixture, team: Team, plan: PrepPlan?) {
    val t = Catalogue.get(team.titleId)
    var open by rememberSaveable(f.id) { mutableStateOf(false) }
    Card("Rotation and substitutions") {
        Pill(if (open) "Close" else "Plan changes") { open = !open }
        if (!open) return@Card
        if (team.playbooks.isNotEmpty()) {
            Note("Starting lineup only · first matching rule wins. Bracket series count as deciders. Weaker means 150 Elo below. A series lineup always takes priority.")
            val slots = listOf(0) + team.playbooks.map { it.slot }.sorted()
            val options = slots.map { if (it == 0) "Off" else "Plan $it" }
            for ((i,label) in Rotation.groups.withIndex()) {
                Select(label,options,slots.indexOf(team.rotation.getOrNull(i) ?: 0).coerceAtLeast(0)) { index ->
                    team.rotation = List(4) { if (it == i) slots[index] else team.rotation.getOrNull(it) ?: 0 }
                    vm.edit()
                }
            }
            val slot = Rotation.matching(w,f,team)
            if (slot != 0 && plan?.starters.isNullOrEmpty()) team.playbooks.find { it.slot == slot }?.let {
                Muted("Automatic lineup · plan $slot")
                PlayerNames(w,it.starters)
            }
        } else Note("Save a playbook to rotate starters by opponent and competition.")
        if (f.bestOf <= 1) return@Card
        Note("One substitution rule for this series. The substitute must be on the match bench. A poor game means a rating below 0.80.")
        plan?.change?.let { rule ->
            val target = t.charIndex[rule.target]?.name ?: if (rule.target.isBlank()) "" else t.mapName(rule.target)
            NoNames { KV(t.lineupRoles[rule.slot].name,rule.trigger + " " + target) }
            PlayerLink(w,rule.player)
            Pill("Clear rule") { plan.change=null; vm.edit() }
        }
        val triggers = listOf("Behind","Ahead","Poor game") +
            (if (t.characters.isNotEmpty()) listOf("Enemy pick") else emptyList()) +
            (if (!t.isMoba && t.maps.isNotEmpty()) listOf("Next map") else emptyList())
        var trigger by rememberSaveable(f.id) { mutableIntStateOf(0) }
        var pos by rememberSaveable(f.id) { mutableIntStateOf(0) }
        Select("Condition",triggers,trigger) { trigger=it }
        val options = when(triggers[trigger]) {
            "Enemy pick" -> t.characters.sortedBy { it.name }.map { it.id to it.name }
            "Next map" -> t.maps.map { it.id to it.name }
            else -> emptyList()
        }
        var target by remember(trigger) { mutableIntStateOf(0) }
        if (options.isNotEmpty()) SearchSelect("Target",options.map { it.second },target) { target=it }
        Select("Position",t.lineupRoles.map { it.name },pos) { pos=it }
        val starters = Playbooks.lineup(w,f,team,team.lineup)
        val subs = team.roster.filter { it !in starters && Subs.plays(w.players[it],t.lineup[pos]) &&
            Subs.canPlay(w,w.comps[f.compId],team,w.players[it]) && Subs.importsAllow(w,team,starters,pos,w.players[it]) }
        if (subs.isEmpty()) Note("No eligible reserve at this position.")
        for (id in subs) {
            PlayerLink(w,id)
            Pill("Use as substitute") {
                Prep.edit(w,f.id,team.id)?.change = ChangeRule(triggers[trigger],pos,id,options.getOrNull(target)?.first.orEmpty())
                vm.edit()
            }
        }
    }
}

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
        Note("Save starters, emphasis, style and draft priorities together. Loading applies to this series only.")
        if (team.surprisePick.isNotEmpty()) t.charIndex[team.surprisePick]?.let {
            NoNames { KV("Private pick",it.name) }
        }
        if (team.surpriseStyle.isNotEmpty()) KV("Private style",team.surpriseStyle)
        if (team.surprisePick.isNotEmpty() || team.surpriseStyle.isNotEmpty())
            Note("A rehearsed surprise helps in game one. Showing it in competition ends the advantage.")
        Study.previous(w,team,if (team.id==f.a) f.b else f.a)?.let { read ->
            val pick=t.charIndex[read.pick]?.name
            NoNames { KV(if (pick!=null) "Strongest against you last time" else "Map of your last defeat","${pick ?: t.mapName(read.map)} · ${dev.uem.em.core.Dates.short(read.day)}") }
        }
        Pill(if (open) "Close playbooks" else "Show playbooks") { open = !open }
        if (!open) return@Card
        Tabs((1..3).map { "Plan $it" },slot) { slot=it; status="" }
        if (book != null) {
            Instructions(listOf(Prep.LABEL[book.emphasis] ?: book.emphasis,book.style, t.mapName(book.map)).filter { it.isNotBlank() }.joinToString(" · "))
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
                    team.rotation = team.rotation.map { if (it==slot+1) 0 else it }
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
            if (!Playbooks.valid(w,team,c,current)) Note("If these starters are ineligible on match day, the usual lineup and cover rules apply.")
        }
        if (t.isMoba && t.characters.isNotEmpty()) {
            val b = plan?.board ?: DraftBoard()
            val pool = remember(t.characters) { t.characters.sortedBy { it.name } }
            val labels = remember(pool) { listOf("Coach decides") + pool.map { it.name } }
            Note("Draft board · automatic picks only. Counters take priority once a threat appears. Flex picks can fill another open role. Unavailable picks are skipped.")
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
