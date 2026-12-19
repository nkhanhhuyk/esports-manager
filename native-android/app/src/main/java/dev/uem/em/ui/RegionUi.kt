package dev.uem.em.ui

import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.layout.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import dev.uem.em.comp.Formats
import dev.uem.em.comp.RegionReport
import dev.uem.em.data.GameData
import dev.uem.em.model.World
import dev.uem.em.titles.Catalogue

@Composable
internal fun <T : Any> report(vm: GameVm, w: World, id: Any, read: () -> T): T? {
    val running = vm.sim != null || vm.busy != null
    return key(w, id, vm.version, running) {
        produceState<T?>(null) { if (!running) value = vm.readReport(w, read) }.value
    }
}

@Composable
internal fun RegionsScreen(vm: GameVm, w: World) {
    var title by rememberSaveable { mutableStateOf(w.titles.first()) }
    val data = report(vm, w, title) { RegionReport.read(w, title) }
    val labels = listOf("First Stand", "MSI", "Worlds")
    @Composable fun league(row: RegionReport.Row) {
        val l = w.leagues[row.league]
        CompLink(w, row.link, label = GameData.regionName(l.region) + " · " + l.name,
            color = Ui.accent, weight = FontWeight.Bold, maxLines = 3)
    }
    Workspace(vm, "Region standings", "Top leagues", listOf(Screen.World, Screen.Comps), summary = {
        item { Tabs(w.titles.map { Catalogue.get(it).short }, w.titles.indexOf(title)) { title = w.titles[it] } }
        item { Card("Game popularity") {
            val countries=remember { GameData.countries.values.sortedBy { it.name } }
            var selected by rememberSaveable { mutableIntStateOf(countries.indexOfFirst {
                it.code == w.orgs.getOrNull(w.userOrg)?.country
            }.coerceAtLeast(0)) }
            KV("Worldwide","%.0f%%".format(dev.uem.em.comp.Prizes.pop(w,title)*100))
            if (countries.isNotEmpty()) {
                Select("Country",countries.map { it.name },selected) { selected=it }
                KV("National audience","%.0f%%".format(dev.uem.em.mgmt.Audience.index(w,title,countries[selected].code)*100))
            }
            Muted("100% is the starting audience. Results and hosting affect local interest, media rights, youth intake and academy investment.")
        } }
        item { Card("How to read the table") {
            Muted("Results cover ${w.season - 1} and ${w.season}. Below two entries the review uses 35 points. Top-four Elo adds up to 20 and international titles and finals add up to 15.")
            Muted("Places include regional play-in entries and earned bonuses. Global invitations and shared qualifier slots are unallocated.")
            data?.events?.forEachIndexed { i, id -> if (id >= 0) CompLink(w, id, label = labels[i] + " · " + w.comps[id].name, color = Ui.accent, maxLines = 3) }
        } }
        item { Card("Next review") {
            if (!Formats.applies(title)) Muted("This game does not redistribute regional seeds by standing.")
            else if (data == null) Muted("Waiting for results…")
            else if (data.moves.isEmpty()) Muted("No eligible exchange yet. Both leagues need two entries and the event must stay within its seed limits.")
            else for (m in data.moves) {
                val diff = m.gap * 100
                CompLink(w, data.events[m.event], label = labels[m.event], color = Ui.accent)
                Muted(if (diff > 15) "Eligible now, no guarantee" else "Needs over %.2f more points".format(15 - diff))
                KV("Gap", "%.2f / 15".format(diff))
                Muted("Could gain one")
                league(data.rows.first { it.league == m.to })
                Muted("Could lose one")
                league(data.rows.first { it.league == m.from })
                Gap(8)
            }
        } }
    }) {
        if (data == null) item { EmptyNote("Loading standings when simulation is idle…") }
        else for ((rank, row) in data.rows.withIndex()) item {
            Card("Rank ${rank + 1} · %.2f points".format(100 * row.score)) {
                league(row)
                KV("Transfers",dev.uem.em.comp.RegionalCalendar.dates(title,w.leagues[row.league].region))
                KV("International results", row.results?.let { "%.1f%% · %d entries".format(it.first * 100, it.second) } ?: "No entries")
                KV("Strength", "%.1f / 100".format(row.strength * 100))
                KV("Prestige", "%.1f / 100".format(row.prestige * 100))
                for ((i, event) in data.events.withIndex()) if (event >= 0) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        CompLink(w, event, label = labels[i], color = Ui.accent, modifier = Modifier.weight(1f))
                        Num(row.places[i].toString())
                    }
                }
                for (id in row.bonuses) CompLink(w, id, label = "Bonus from " + w.comps[id].name, color = Ui.win, maxLines = 3)
                if (row.finishes.isNotEmpty()) Muted("Best finishes")
                for ((id, place) in row.finishes) CompLink(w, id, label = "$place · " + w.comps[id].name, color = Ui.accent, maxLines = 3)
            }
        }
    }
}
