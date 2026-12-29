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

/**
 * Something a page reads from the whole world, off the main thread; null while it is read or a simulation runs.
 *
 * A card that leaves the screen is thrown away by its list and made again when it comes back. What it had read is kept for
 * this version of the world: it used to come back empty for a moment, and the shorter list jumped to its top or its end
 * (the owner, 23 Dec 2026). Kept by the place in the page, as several cards read something of the same player.
 */
@Composable
internal fun <T : Any> report(vm: GameVm, w: World, id: Any, read: () -> T): T? = readKept(vm, w, id, currentCompositeKeyHash to id, false, read)

/** [report] that keeps its last result on screen while a newer one is read or a simulation runs. [id] names it in the whole app. */
@Composable
internal fun <T : Any> steadyReport(vm: GameVm, w: World, id: String, read: () -> T): T? {
    val last = remember(w, id) { arrayOf(vm.keptReport(id, w)?.value) }
    val fresh = readKept(vm, w, id, id, true, read)
    if (fresh != null) last[0] = fresh
    @Suppress("UNCHECKED_CAST")
    return fresh ?: last[0] as T?
}

@Composable
private fun <T : Any> readKept(vm: GameVm, w: World, id: Any, place: Any, steady: Boolean, read: () -> T): T? {
    val running = vm.sim != null || vm.busy != null
    val version = vm.version
    return key(w, id, version, running) {
        @Suppress("UNCHECKED_CAST")
        val before = remember { if (running) null else vm.keptReport(place, w)?.takeIf { it.version == version }?.value as T? }
        produceState(before) {
            if (!running && before == null) value = vm.readReport(w, read)?.also { if (vm.version == version) vm.keepReport(place, version, steady, it, w) }
        }.value
    }
}

@Composable
internal fun RegionsScreen(vm: GameVm, w: World) {
    var title by rememberSaveable { mutableStateOf(w.titles.first()) }
    val data = report(vm, w, title) { RegionReport.read(w, title) }
    // The game's own names: Major I and Major II in Counter-Strike, Masters and Champions in VALORANT …
    val labels = listOf("fs", "msi", "worlds").map { dev.uem.em.comp.Formats.eventName(title, it) }
    @Composable fun league(row: RegionReport.Row) {
        val l = w.leagues[row.league]
        CompLink(w, row.link, label = GameData.regionName(l.region) + " · " + l.name,
            color = Ui.accent, weight = FontWeight.Bold, maxLines = 3)
    }
    Workspace(vm, "Region standings", "Professional leagues", listOf(Screen.World, Screen.Comps), summary = {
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
            Note("100% is the starting audience. Results and hosting affect local interest, media rights, youth intake and academy investment.")
        } }
        item { Card("League coefficient", right = { Muted("two seasons", 11) }) {
            Muted("International places are shared out again before every season on each league's two-year coefficient (UEFA style): its teams' points at ${labels[0]}, ${labels[1]} and ${labels[2]} (play-ins included) per team sent — 2 a series won, half a point a game won in a loss, 1 for getting through a play-in, 1 for each later stage, and 3 / 2 / 1 more for the champion, the runner-up and the other semi-finalists; ${labels[2]} counts 1.5 times, ${labels[1]} 1.25 times.", 10)
            Note("Professional leagues below the top division earn points of their own, and any league can end up without a place. So that a league that never scored still gets its chance, the strongest of them (the average Elo of its best four clubs) counts as 95% of the average coefficient when the places go out; no points are added to its record.", 10)
            val rows = data?.rows.orEmpty()
            if (rows.isEmpty()) Note(if (data == null) "Waiting for results…" else "No professional leagues.")
            else Table(listOf(Col("League", 92.dp, false), Col("Coef.", 48.dp), Col("${w.season}", 44.dp), Col("Next", 44.dp), Col("${w.season - 1}", 44.dp), Col("${w.season - 2}", 44.dp)), rows.size) { r, col ->
                val row = rows[r]
                fun n(v: Double?) = v?.let { "%.1f".format(it) } ?: "–"
                when (col) {
                    0 -> CompLink(w, row.link, label = w.leagues[row.league].short, color = Ui.accent, weight = FontWeight.SemiBold)
                    1 -> Num(n(row.coef), color = Ui.gold)
                    2 -> Num(n(row.live))
                    3 -> Num(n(row.nextCoef))
                    4 -> Num(n(row.last))
                    else -> Num(n(row.prev))
                }
            }
            Note("Coef.: ${w.season - 2} and ${w.season - 1}, the seasons this season's places came from. ${w.season}: the season so far. Next: ${w.season - 1} and ${w.season} so far, which decide next season's places.", 10)
        } }
        item { Card("Places by event") {
            val rows = data?.rows.orEmpty()
            if (rows.isNotEmpty()) {
                val next = rows.first().next.isNotEmpty()
                Table(listOf(Col("League", 72.dp, false)) + labels.mapIndexed { i, l -> Col(l, 52.dp, to = data?.events?.getOrNull(i)?.takeIf { it >= 0 }?.let { Screen.Comp(it) }) } + (if (next) listOf(Col("Next season", 86.dp)) else emptyList()), rows.size) { r, col ->
                    val row = rows[r]
                    when {
                        col == 0 -> CompLink(w, row.link, label = w.leagues[row.league].short, color = Ui.accent, weight = FontWeight.SemiBold)
                        col <= labels.size -> Num(row.places.getOrElse(col - 1) { 0 }.toString())
                        else -> Muted(row.next.joinToString(" · ").ifEmpty { "–" }, 11)
                    }
                }
                if (next) Muted("Next season: ${labels.joinToString(" · ")} places if the coefficient stood as it does now (each event keeps its size; the regions of the year's international winners also earn an extra world championship place).", 10)
            }
            data?.events?.forEachIndexed { i, id -> if (id >= 0) CompLink(w, id, label = labels[i] + " · " + w.comps[id].name, color = Ui.accent, maxLines = 3) }
        } }
        item { Card("How to read the cards") {
            Muted("Results cover ${w.season - 1} and ${w.season}. Top-four Elo adds up to 20 and international titles and finals add up to 15 (the format review's standing). Places include regional play-in entries and earned bonuses; global invitations and shared qualifier slots are unallocated.")
        } }
    }) {
        if (data == null) item { EmptyNote("Loading standings when simulation is idle…") }
        else for ((rank, row) in data.rows.withIndex()) item {
            Card("Rank ${rank + 1} · coefficient %.1f".format(row.coef)) {
                league(row)
                KV("Division", if (w.leagues[row.league].tier == 1) "Top league" else "Professional · tier 2")
                if (row.next.isNotEmpty()) KV("Next seeding score", "%.2f".format(row.seedScore))
                KV("Coefficient", "%.1f (${w.season - 2}: %s, ${w.season - 1}: %s) · ${w.season} so far %.1f".format(row.coef, row.prev?.let { "%.1f".format(it) } ?: "–", row.last?.let { "%.1f".format(it) } ?: "–", row.live))
                KV("Transfers",dev.uem.em.comp.RegionalCalendar.dates(w,w.leagues[row.league]))
                KV("International results", row.results?.let { "%.1f%% · %s".format(it.first * 100, dev.uem.em.core.counted(it.second, "entry", "entries")) } ?: "No entries")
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
