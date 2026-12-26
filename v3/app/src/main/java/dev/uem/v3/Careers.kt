package dev.uem.v3

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import java.util.UUID

@Composable
fun Library(vm: Manager) {
    var seed by rememberSaveable { mutableStateOf(UUID.randomUUID().toString().take(8)) }
    var year by rememberSaveable { mutableStateOf("2027") }
    @Composable fun Create() {
        Panel("New career", "Club manager") {
            Column(Modifier.padding(14.dp), gap) {
                Strong("Lead one organisation across both games.")
                Small("Each week advances both squads. Keep the suggested tactics or set your own.")
                Row(horizontalArrangement = gap) {
                    OutlinedTextField(seed, { seed = it.take(64) }, Modifier.weight(1.3f), singleLine = true,
                        label = { Text("World seed") })
                    OutlinedTextField(year, { year = it.filter(Char::isDigit).take(4) }, Modifier.weight(1f),
                        singleLine = true, label = { Text("Start year") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                }
                Small("Use the same seed to revisit a world. Start in 2000–2200.")
                ActionButton("Choose organisation", Modifier.fillMaxWidth().testTag("choose"),
                    !vm.busy && seed.isNotBlank() && year.toIntOrNull() in 2000..2200) {
                    vm.generate(seed.trim(), year.toInt())
                }
            }
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= 660.dp
        val tall = maxHeight >= 620.dp
        Column {
            if (wide && tall) Box(Modifier.padding(12.dp, 12.dp, 12.dp, 0.dp)) { Stadium() }
            Split({
                if (!wide || !tall) Stadium()
                if (wide && !tall) Slots(vm) else Create()
            }, {
                if (wide && !tall) Create() else Slots(vm)
            })
        }
    }
}

@Composable
private fun Slots(vm: Manager) {
    Panel("Local careers", "Autosaved") {
        if (vm.slots.isEmpty()) Small(if (vm.busy) "Reading careers…" else "Your saved clubs will appear here.",
            Modifier.padding(16.dp))
        for (slot in vm.slots) {
            Row(Modifier.fillMaxWidth().testTag("slot-${slot.id}").clickable(enabled = !vm.busy) {
                vm.open(slot.id)
            }.padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Strong(slot.club)
                    Small("${slot.year}   /   " + if (slot.week == 14) "Complete" else "Week ${slot.week + 1}")
                }
                Strong("Resume  ›", color = ink.primary)
            }
            HorizontalDivider(color = ink.outlineVariant)
        }
    }
}

@Composable
fun Choose(vm: Manager, w: Universe) {
    var territory by rememberSaveable { mutableIntStateOf(w.geo.countries.indexOfFirst { it.code == "SG" }.coerceAtLeast(0)) }
    var query by rememberSaveable { mutableStateOf("") }
    var selected by rememberSaveable { mutableIntStateOf(territory * 4) }
    val country = w.geo.countries[territory]
    BackHandler { vm.preview = null }
    Column {
        Row(Modifier.fillMaxWidth().background(ink.surface).padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically) {
            TextButton({ vm.preview = null }) { Text("‹ Back") }
            Heading("Choose organisation", 18, modifier = Modifier.weight(1f))
            Small("${w.start}  ")
        }
        Split({
            Panel("Home territory", "250") {
                OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth().padding(8.dp),
                    label = { Text("Find a country or territory") }, singleLine = true)
                val choices = remember(query, w) {
                    w.geo.countries.withIndex().filter { (_, c) ->
                        c.name.contains(query.trim(), true) || c.code.equals(query.trim(), true)
                    }.sortedBy { it.value.name }
                }
                if (choices.isEmpty()) Small("No matching territory", Modifier.padding(12.dp))
                else key(query) {
                    LazyColumn(Modifier.heightIn(max = 195.dp), state = rememberLazyListState(
                        choices.indexOfFirst { it.index == territory }.coerceAtLeast(0))) {
                        items(choices, key = { it.index }) { (i, c) ->
                            Row(Modifier.fillMaxWidth().background(if (territory == i)
                                ink.primary.copy(alpha = .10f) else Color.Transparent).clickable {
                                territory = i
                                selected = i * 4
                            }.padding(12.dp, 13.dp)) {
                                Strong(c.code, Modifier.width(40.dp), ink.primary)
                                Strong(c.name, Modifier.weight(1f))
                                Small(c.continent)
                            }
                        }
                    }
                }
            }
        }, {
            Panel(country.name, "Premier circuit") {
                for (id in w.domestic(territory * 4)) {
                    val c = w.club(id)
                    val rating = remember(w, id) { Sport.entries.map { sport ->
                        w.players(id, sport).take(6).sumOf { it.skills.current } / 6
                    } }
                    Row(Modifier.fillMaxWidth().background(if (id == selected) ink.primary.copy(.12f) else Color.Transparent)
                        .clickable { selected = id }.padding(12.dp), gap, Alignment.CenterVertically) {
                        Crest(c, 38)
                        Column(Modifier.weight(1f)) {
                            Strong(c.name, color = if (id == selected) ink.primary else ink.onSurface)
                            Small("Sundertide  ${rating[0]}    /    Breachwire  ${rating[1]}")
                        }
                        RadioButton(id == selected, null)
                    }
                }
            }
            Small("Ratings are the average ability of each starting six.")
            ActionButton("Start career", Modifier.fillMaxWidth().testTag("start"), !vm.busy) { vm.create(w, selected) }
        })
    }
}
