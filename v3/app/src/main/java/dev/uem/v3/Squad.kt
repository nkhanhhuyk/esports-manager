package dev.uem.v3

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.Period

@Composable
fun Squad(vm: Manager, s: Session, g: Sport) {
    val c = s.state
    val orders = c.orders[g.ordinal]
    var first by rememberSaveable { mutableIntStateOf(-1) }
    Split({
        Panel("Match roster", "Ability") {
            Roster(vm, s, g, c.mine, selected = first, choose = { slot ->
                if (first == -1) first = slot else {
                    if (slot != first) vm.edit(s, g, orders.swap(first, slot))
                    first = -1
                }
            })
        }
    }, {
        Panel("Game plan", "Autosaved") {
            Row {
                Plan.entries.forEach { plan ->
                    Flat(plan.label, orders.plan == plan, Modifier.weight(1f).testTag(plan.name)) {
                        vm.edit(s, g, orders.copy(plan = plan))
                    }
                }
            }
            Small(orders.plan.note(g), Modifier.padding(14.dp))
            val map=if (g==Sport.WIRE) District.choose(
                Fixture(g,c.year,c.week,0,1),orders,Orders(),true) else null
            val options=if (map==null) listOf("Top","Mid","Bot") else List(map.exits) { ('A'+it).toString() }
            val focus=orders.focus.takeIf { it in options.indices } ?: -1
            Strong(if (map==null) "Lane priority" else "${map.title} · preferred site",Modifier.padding(horizontal=14.dp))
            Row {
                for (i in -1..options.lastIndex) {
                    Flat(options.getOrNull(i) ?: "Auto", i==focus, Modifier.weight(1f).testTag("focus-$i")) {
                        vm.edit(s,g,orders.copy(focus=i))
                    }
                }
            }
            Small(if (map==null) "Jungle and Roamer weigh this lane against live threats and river timers."
                else "The team can switch on contact. Unavailable sites use Auto.",
                Modifier.padding(14.dp))
        }
        if (g==Sport.TIDE) SpellPanel(vm,s,orders) else VenuePanel(vm,s,orders)
        DraftBook(vm,s,g,orders)
        Panel("Rotation") {
            Column(Modifier.padding(12.dp), gap) {
                Strong(if (first < 0) "Choose a swap" else "Slot ${first + 1} selected", color = ink.primary)
                Small("Tap ⇄ on two rows to switch players. Tap a handle for their profile.")
                Small("An asterisk marks an off-role starter. They lose nine macro points during play.")
                OutlinedButton({ vm.edit(s, g, orders.copy(slots=Orders().slots)); first = -1 }, enabled = !vm.busy,
                    shape = cut) { Text("Restore starting six") }
            }
        }
    })
}

@Composable
fun Roster(vm: Manager, s: Session, g: Sport, id: Int, startersOnly: Boolean = false,
           selected: Int = -1, choose: ((Int) -> Unit)? = null) {
    val roster = remember(s.world, id, g) { s.world.players(id, g) }
    val order = if (id == s.state.mine) s.state.orders[g.ordinal] else Orders()
    order.slots.take(if (startersOnly) 6 else 8).forEachIndexed { i, slot ->
        if (i == 6) Heading("Reserves", 14, ink.onSurfaceVariant, Modifier.padding(12.dp, 8.dp))
        val p = roster[slot]
        Row(Modifier.fillMaxWidth().background(if (selected == i) ink.primary.copy(.15f)
            else androidx.compose.ui.graphics.Color.Transparent), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f).heightIn(min = 44.dp).testTag("player-$i").clickable { vm.player = p }
                .padding(10.dp, 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Small(g.roles[if (i < 6) i else p.role] + if (i < 6 && i != p.role) " *" else "",
                    Modifier.weight(1f))
                Strong(p.handle, Modifier.weight(1f), ink.primary)
                Strong("${p.skills.current}")
            }
            if (choose != null) TextButton({ choose(i) }, Modifier.width(48.dp).testTag("swap-$i"),
                enabled = !vm.busy, contentPadding = PaddingValues(0.dp)) {
                Text(if (selected == i) "✓" else "⇄", fontSize = 21.sp)
            }
        }
        HorizontalDivider(color = ink.outlineVariant)
    }
}

@Composable
fun ClubCard(vm: Manager, s: Session, id: Int) {
    val team = s.world.club(id)
    Dialog(onDismissRequest = { vm.club = null }) {
        Surface(shape = cut) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(12.dp), gap) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = gap) {
                    Crest(team, 45)
                    Column(Modifier.weight(1f)) {
                        Heading(team.name)
                        Small(team.home.name + "   /   " + vm.game.title)
                    }
                    TextButton({ vm.club = null }) { Text("Close") }
                }
                Panel("Squad", "8 players") { Roster(vm, s, vm.game, id) }
            }
        }
    }
}

@Composable
fun Profile(vm: Manager, s: Session, p: Player) {
    val ability = p.skills
    val age = Period.between(p.born, LocalDate.of(s.state.year, 1, 1).plusWeeks(s.state.week.toLong())).years
    val team = s.world.club(p.id / 16)
    Dialog(onDismissRequest = { vm.player = null }) {
        Surface(shape = cut) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), gap) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Heading(p.handle, 26, ink.primary, Modifier.weight(1f))
                    TextButton({ vm.player = null }) { Text("Close") }
                }
                Strong(p.name)
                Small("${team.home.name}   /   ${p.born}   /   $age years")
                Small(vm.game.title + "   /   " + vm.game.roles[p.role])
                Row(Modifier.clickable { vm.player = null; vm.club = team.id }.heightIn(min = 44.dp),
                    gap, Alignment.CenterVertically) {
                    Crest(team)
                    Strong(team.name, color = ink.primary)
                }
                Panel("Ability", "${ability.current}   /   100") {
                    for ((label, value) in listOf("Precision" to ability.precision, "Macro" to ability.macro,
                        "Teamwork" to ability.teamwork, "Potential" to ability.potential)) {
                        Row(Modifier.padding(10.dp), gap, Alignment.CenterVertically) {
                            Small(label, Modifier.width(80.dp))
                            LinearProgressIndicator({ value / 100f }, Modifier.weight(1f))
                            Strong("$value")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VenuePanel(vm:Manager,s:Session,orders:Orders) {
    val c=s.state
    var index by rememberSaveable { mutableIntStateOf(District.choose(
        Fixture(Sport.WIRE,c.year,c.week,0,1),orders,Orders(),true).ordinal-3) }
    val map=District.venues[index]
    Panel("Breachwire maps","${index+1} / 16") {
        Column(Modifier.padding(12.dp),gap) {
            Row(Modifier.fillMaxWidth(),Arrangement.SpaceBetween,Alignment.CenterVertically) {
                TextButton({ index=(index+15)%16 }) { Text("‹ Prev") }
                Strong(map.title,color=ink.primary)
                TextButton({ index=(index+1)%16 },Modifier.testTag("map-next")) { Text("Next ›") }
            }
            key(map) {
                val terrain by produceState<ImageBitmap?>(null) {
                    value=withContext(Dispatchers.Default) {
                        val layout=map.annex
                        boardTexture(layout.grid,false,layout).asImageBitmap()
                    }
                }
                Box(Modifier.fillMaxWidth().height(188.dp),contentAlignment=Alignment.Center) {
                    terrain?.let { Image(it,map.title,Modifier.fillMaxSize()) } ?: Small("Preparing layout…")
                }
            }
            Strong("${map.exits} sites   ·   ${map.relayTicks(26)/4f}s fuse   ·   "+
                if (map in District.pool(c.year)) "Pro pool" else "Practice now · pro next season")
            Small(map.briefing)
            if (map in District.pool(c.year)) {
                Row {
                    Flat("Prefer",orders.preference==index,Modifier.weight(1f).testTag("prefer")) {
                        vm.edit(s,Sport.WIRE,orders.copy(preference=if (orders.preference==index) -1 else index,
                            veto=if (orders.veto==index) -1 else orders.veto))
                    }
                    Flat("Veto",orders.veto==index,Modifier.weight(1f).testTag("veto")) {
                        vm.edit(s,Sport.WIRE,orders.copy(veto=if (orders.veto==index) -1 else index,
                            preference=if (orders.preference==index) -1 else orders.preference))
                    }
                }
            }
            Small("Preferred   ${District.venues.getOrNull(orders.preference)?.title ?: "Auto"}     /     Veto   ${District.venues.getOrNull(orders.veto)?.title ?: "None"}")
            ActionButton("Watch practice",Modifier.fillMaxWidth().testTag("practice"),!vm.busy) { vm.practice(s,map) }
            Small("Play a friendly against a local club. No time passes and the result stays out of your career.")
        }
    }
}
