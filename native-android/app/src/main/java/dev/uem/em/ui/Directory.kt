package dev.uem.em.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.uem.em.core.Dates
import dev.uem.em.core.formatMoney
import dev.uem.em.data.GameData
import dev.uem.em.mgmt.PlayerFilter
import dev.uem.em.mgmt.DirectoryWatch
import dev.uem.em.mgmt.Economy
import dev.uem.em.mgmt.Extras
import dev.uem.em.mgmt.Legacy
import dev.uem.em.mgmt.LegacyFilter
import dev.uem.em.model.AttrGroup
import dev.uem.em.model.Attrs
import dev.uem.em.model.CompTier
import dev.uem.em.model.Player
import dev.uem.em.model.Team
import dev.uem.em.model.World
import dev.uem.em.sim.Lineups
import dev.uem.em.titles.Catalogue
import dev.uem.em.model.ofSeason
import dev.uem.em.model.anyLine
import dev.uem.em.model.totalGames
import kotlin.math.roundToInt

private val ALL_TITLES get() = listOf("All") + Catalogue.IDS.map { Catalogue.get(it).short }
private fun titleAt(i: Int) = if (i == 0) null else Catalogue.IDS[i - 1]
private fun idxOf(id: String?) = if (id == null) 0 else Catalogue.IDS.indexOf(id) + 1

// ------------------------------------------------------------------------------------------ teams

@Composable
fun TeamsScreen(vm: GameVm, w: World) {
    var title by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf<String?>(w.teams.firstOrNull { w.isUserTeam(it.id) }?.titleId) }
    var mode by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(0) }
    var q by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf("") }
    val table = rememberTableState(5)
    // (The teams of the past that play amateur leagues come up when you search for them.)
    val found = if (mode == 0) emptyList() else remember(title, q, w.teams.size, vm.version) {
        w.teams.filter { (it.active || it.trophies.isNotEmpty() || q.trim().length >= 2) && it.kind != dev.uem.em.gen.PastTeams.ALIAS && (title == null || it.titleId == title) && (q.isBlank() || it.name.contains(q, true) || it.short.contains(q, true)) }
    }
    Workspace(vm, "Team search", "Clubs and divisions", listOf(Screen.Players, Screen.Rankings), .36f, summary = {
        item {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                Note("Your divisions and every active team", 12)
            }
        }
        item { Tabs(ALL_TITLES, idxOf(title)) { title = titleAt(it) } }
        item { Tabs(listOf("By league", "Directory"), mode) { mode = it } }
        item {
            // Follow every team shown (the game filter above) in one tap.
            val shown = w.teams.filter { it.active && !w.isUserTeam(it.id) && it.nationalOf.isEmpty() && (title == null || it.titleId == title) }
            Row(Modifier.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Pill("☆ Follow all (${shown.size})", Ui.accent.copy(alpha = 0.3f)) { for (tm in shown) if (tm.id !in w.followed) w.followed.add(tm.id); vm.edit() }
                Pill("Unfollow all") { w.followed.removeAll(shown.map { it.id }.toSet()); vm.edit() }
                Muted("following ${w.followed.size}", 11)
            }
        }
    }) {
        if (mode == 0) {
            val mine = w.teams.filter { w.isUserTeam(it.id) && (title == null || it.titleId == title) }
            if (mine.isNotEmpty()) item {
                Card("Your divisions") {
                    for (tm in mine) Row(Modifier.fillMaxWidth().clickable { vm.go(Screen.Team(tm.id)) }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        TitleTag(tm.titleId)
                        Column(Modifier.weight(1f)) { TeamChip(w, tm.id, vm, 18.dp); Muted("${tm.leagueId.takeIf { it >= 0 }?.let { w.leagues[it].name } ?: "no league"} · Elo ${tm.elo.toInt()}", 10) }
                        Ovr(Lineups.strength(w, tm), 1)
                    }
                }
            }
            // Leagues that run now; the ones that merged, split up or closed are listed after them.
            val (live, ended) = w.leagues.filter { title == null || it.titleId == title }.partition { it.until == 0 }
            for (l in live.sortedWith(compareBy({ it.titleId }, { it.tier }))) item(key = "l${l.id}") {
                Card(l.name, onTitle = { w.comps.lastOrNull { it.leagueId == l.id }?.let { vm.go(Screen.Comp(it.id)) } }, right = { Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { w.comps.lastOrNull { it.leagueId == l.id }?.let { vm.go(Screen.Comp(it.id)) } }) { TitleTag(l.titleId); w.comps.lastOrNull { it.leagueId == l.id }?.let { CompPic(w, it, 22.dp) } ?: Pic(Pics.league(l), l.short, 22.dp, logo = true) } }) {
                    Muted("${GameData.regionName(l.region)} · tier ${l.tier} · ${l.teamIds.size} teams${if (l.real) " · real league" else ""}", 11)
                    for (tid in l.teamIds.sortedByDescending { w.teams[it].elo }) Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) { TeamChip(w, tid, vm) }
                        Muted("str ", 10); Ovr(Lineups.strength(w, w.teams[tid]), 1, 12); Muted("  Elo ${w.teams[tid].elo.toInt()}", 11)
                    }
                }
            }
            if (ended.isNotEmpty()) item(key = "ended") {
                Card("Former leagues", right = { Muted("${ended.size}", 11) }) {
                    for (l in ended.sortedWith(compareByDescending<dev.uem.em.model.League> { it.until }.thenBy { it.name })) {
                        val last = w.comps.lastOrNull { it.leagueId == l.id && !it.neverPlayed }
                        Row(Modifier.fillMaxWidth().then(if (last != null) Modifier.clickable { vm.go(Screen.Comp(last.id)) } else Modifier).padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                            TitleTag(l.titleId)
                            Column(Modifier.weight(1f)) {
                                Text(l.name, color = if (last != null) Ui.accent else Ui.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                val next = l.successors.mapNotNull { w.leagues.getOrNull(it)?.short }
                                Muted("Last season ${l.until}" + if (next.isNotEmpty()) " · became ${next.joinToString(" and ")}" else "", 11)
                            }
                        }
                    }
                }
            }
        } else {
            item {
                OutlinedTextField(q, { q = it }, label = { Text("Search teams") }, singleLine = true, modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp))
            }
            longTable("teams", count(found.size, "team"), table, found, listOf(
                SCol<Team>("Team", 140.dp, false) { tm -> TeamChip(w, tm.id, vm, 18.dp) },
                SCol("Title", 56.dp, false) { tm -> TitleTag(tm.titleId) },
                SCol("Region", 70.dp, false) { tm -> Muted(GameData.regionName(tm.region), 11) },
                SCol("League", 64.dp, false) { tm -> Muted(whereabouts(w, tm), 11) },
                SCol("Str", 44.dp, key = { strengthOf(w, it) }) { tm -> Ovr(strengthOf(w, tm), 1) },
                SCol("Elo", 46.dp, key = { it.elo }) { tm -> Num("${tm.elo.toInt()}") },
                SCol("Trophies", 58.dp, key = { it.trophies.size.toDouble() }) { tm -> Num("${tm.trophies.size}", Ui.gold) },
                SCol("Payroll", 70.dp, key = { tm -> dev.uem.em.mgmt.Economy.wages(w, tm) }) { tm -> Num(formatMoney(dev.uem.em.mgmt.Economy.wages(w, tm)), Ui.muted) },
            ), key = { it.id }, onRow = { vm.go(Screen.Team(it.id)) }, highlight = { w.isUserTeam(it.id) })
        }
    }
}

// ---------------------------------------------------------------------------------------- players

@Composable
fun PlayersScreen(vm: GameVm, w: World) {
    var q by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf("") }
    var title by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf<String?>(w.teams.firstOrNull { w.isUserTeam(it.id) }?.titleId) }
    var status by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(0) }
    var role by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(-1) }
    var maxAge by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(0) }
    val sel = remember { mutableStateListOf<Int>() }
    val table = rememberTableState(6)
    val ages = listOf(99, 19, 21, 23, 26, 30)
    val t = title?.let { Catalogue.get(it) }
    var country by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf("") }
    var ability by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(0) }
    var salary by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(0) }
    var advanced by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    val filter=PlayerFilter(q,title.orEmpty(),t?.lineup?.getOrNull(role).orEmpty(),status,ages[maxAge],country,ability,salary)
    val result=report(vm,w,filter) { DirectoryWatch.scan(w,filter) }
    val list=result?.top.orEmpty()
    fun applyFilter(f:PlayerFilter) {
        q=f.text
        title=f.title.takeIf { it.isNotEmpty() }
        role=title?.let { Catalogue.get(it).lineup.indexOf(f.role) } ?: -1
        maxAge=ages.indexOf(f.maxAge).coerceAtLeast(0)
        status=f.status
        country=f.country
        ability=f.ability
        salary=f.salary
    }
    Workspace(vm, "Player search", "Player directory", listOf(Screen.Teams, Screen.SoloQ), .36f, summary = {
        item {
            Row(Modifier.padding(horizontal = 16.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Muted(if (result==null) (if (vm.sim!=null) "Results update after simulation." else "Searching…")
                        else "${count(result.count, "player")} found"+(if (result.count>400) " · top 400" else "")+" · tick two to compare",12)
                }
                if (sel.size >= 2) Pill("Compare ${sel.size}", Ui.accent, Color.White) { vm.go(Screen.Compare(sel[0], sel[1])) }
            }
        }
        item { OutlinedTextField(q, { q = it }, label = { Text("Search name or real name") }, singleLine = true, modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) }
        item { Tabs(ALL_TITLES, idxOf(title)) { title = titleAt(it); role = -1 } }
        if (t != null) item { Tabs(listOf("All roles") + t.lineup.map { t.role(it).short }, role + 1) { role = it - 1 } }
        item {
            Row(Modifier.padding(horizontal = 12.dp)) {
                Select("Show", listOf("Everyone", "Free agents", "Expiring contracts", "Real players"), status) { status = it }
                Select("Age", listOf("any", "≤19", "≤21", "≤23", "≤26", "≤30"), maxAge) { maxAge = it }
            }
        }
        item {
            Card("Saved searches") {
                Pill(if (advanced) "Close filters" else "Advanced filters · ${w.directoryWatches.size} saved") { advanced=!advanced }
                if (advanced) {
                    val countries=remember { GameData.countries.values.sortedBy { it.name } }
                    val levels=listOf(0,40,50,60,70,80,90)
                    val wages=listOf(0,25000,50000,100000,250000,500000,1000000)
                    Select("Nationality",listOf("Any")+countries.map { it.name },1+countries.indexOfFirst { it.code==country }) {
                        country=countries.getOrNull(it-1)?.code.orEmpty()
                    }
                    Select("Minimum ability",levels.map { if (it==0) "Any" else it.toString() },levels.indexOf(ability).coerceAtLeast(0)) { ability=levels[it] }
                    Select("Maximum current salary",wages.map { if (it==0) "Any" else formatMoney(it.toDouble()) },wages.indexOf(salary).coerceAtLeast(0)) { salary=wages[it] }
                    Note("Includes all nationalities. Free agents have no current salary. Weekly alerts go to the inbox.")
                    Pill("Clear filters") { applyFilter(PlayerFilter()) }
                    if (result!=null && w.directoryWatches.none { it.filter==filter }) Pill("Save search") {
                        w.directoryWatches.add(DirectoryWatch(filter,seen=result.ids))
                        vm.edit()
                    }
                    for ((i,watch) in w.directoryWatches.withIndex()) {
                        val f=watch.filter
                        Muted("Search ${i+1} · "+listOf(f.title,f.role,f.country,f.text,
                            listOf("Everyone","Free","Expiring","Real")[f.status],"Age ≤${f.maxAge}","Ability ≥${f.ability}",
                            if (f.salary>0) formatMoney(f.salary.toDouble()) else "").filter { it.isNotBlank() }.joinToString(" · "))
                        if (f!=filter) Pill("Load search") { applyFilter(f) }
                        else if (result!=null) {
                            Pill(if (watch.alerts) "Turn alerts off" else "Enable alerts") {
                                watch.seen=result.ids
                                watch.alerts=!watch.alerts
                                vm.edit()
                            }
                            if (watch.recent.isNotEmpty()) {
                                Muted("Last alert · ${count(watch.recent.size, "new match", "new matches")}")
                                PlayerNames(w,watch.recent.take(20))
                                if (watch.recent.size>20) Note("First 20 shown. The table shows current matches.")
                            }
                        }
                        if (vm.sim==null && vm.busy==null) Pill("Remove search") { w.directoryWatches.remove(watch); vm.edit() }
                    }
                }
            }
        }
    }) {
        lazySortTable(table, list, listOf(
                    SCol<Player>("✓", 30.dp, false) { p -> Text(if (p.id in sel) "☑" else "☐", color = if (p.id in sel) Ui.accent else Ui.muted, fontSize = 15.sp, modifier = Modifier.clickable { if (p.id in sel) sel.remove(p.id) else { sel.add(p.id); if (sel.size > 2) sel.removeAt(0) } }) },
                    SCol("Player", 130.dp, false) { p -> Row(verticalAlignment = Alignment.CenterVertically) { natFlags(p).takeIf { it.isNotEmpty() }?.let { Text(it, fontSize = 12.sp); HGap(3) }; PlayerChip(p, vm, 20.dp) } },
                    SCol("Age", 34.dp, key = { Dates.ageAt(it.birth, w.day).toDouble() }) { p -> Num("${Dates.ageAt(p.birth, w.day)}") },
                    SCol("Title", 52.dp, false) { p -> TitleTag(p.titleId) },
                    SCol("Role", 40.dp, false) { p -> Instructions(Catalogue.get(p.titleId).role(p.mainRole).short, 11) },
                    SCol("Team", 56.dp, false) { p -> if (p.teamId>=0) TeamLink(w,p.teamId,short=true,size=11.sp) else Muted("FA",11) },
                    SCol("CA", 38.dp, key = { it.ca }) { p -> Ovr(p.ca) },
                    SCol("PA", 54.dp, key = { it.pa }) { p -> Num(if (w.userOrg >= 0) Extras.potentialText(w, p) else dev.uem.em.sim.Scale.text(p.pa), Ui.muted) },
                    SCol("Value", 64.dp, key = { Economy.marketValue(w, it) }) { p -> Num(formatMoney(Economy.marketValue(w, p))) },
                    SCol("Salary", 64.dp, key = { it.salary }) { p -> Num(if (p.teamId >= 0) formatMoney(p.salary) else "—", Ui.muted) },
                    SCol("Until", 42.dp, key = { it.contractEnd.toDouble() }) { p -> Num(if (p.teamId >= 0) "${p.contractEnd}" else "FA", Ui.muted) },
                    SCol("Fame", 42.dp, key = { it.rep }) { p -> Num("${p.rep.roundToInt()}", Ui.muted) },
                    SCol("Season", 56.dp, key = { p -> p.stats.ofSeason(w.season).let { l -> if (l.sumOf { it.gp } > 0) l.sumOf { it.ratingSum } / l.sumOf { it.gp } else null } }) { p ->
                        val l = p.stats.ofSeason(w.season)
                        Num(if (l.sumOf { it.gp } > 0) "%.2f".format(l.sumOf { it.ratingSum } / l.sumOf { it.gp }) else "—")
                    },
                ), key = { it.id }, onRow = { vm.go(Screen.Player(it.id)) }, highlight = { it.id in sel })
    }
}

@Composable
fun CompareScreen(vm: GameVm, w: World, a: Int, b: Int) {
    val ps = listOf(w.players[a], w.players[b])
    val cols = listOf(Ui.blue, Ui.red)
    Workspace(vm, "Head to head", "Player comparison", listOf(Screen.Players, Screen.Stats), .42f, summary = {
        item {
            Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                for ((i, p) in ps.withIndex()) Column(Modifier.weight(1f).clickable { vm.go(Screen.Player(p.id)) }, horizontalAlignment = Alignment.CenterHorizontally) {
                    PlayerPic(p, 60.dp, round = true)
                    Text(p.handle, color = cols[i], fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Muted("${Catalogue.get(p.titleId).short} ${Catalogue.get(p.titleId).role(p.mainRole).short} · ${p.teamId.takeIf { it >= 0 }?.let { w.teams[it].short } ?: "FA"} · ${Dates.ageAt(p.birth, w.day)}", 11, listOf(p.teamId))
                }
            }
        }
        item {
            Card("Development (current ability by season)") {
                LineChart(ps.mapIndexed { i, p ->
                    val start = w.season - p.caHistory.size
                    Series(p.handle, cols[i], p.caHistory.mapIndexed { k, v -> (start + k).toFloat() to dev.uem.em.sim.Scale.show(v) } + (w.season.toFloat() to dev.uem.em.sim.Scale.show(p.ca).toFloat()), Screen.Player(p.id))
                }, 30f, 100f)
            }
        }
    }) {
        item {
            Card("Summary") {
                @Composable fun row(label: String, f: (Player) -> String) = Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Text(f(ps[0]), color = Ui.text, fontSize = 13.sp, modifier = Modifier.weight(1f))
                    Text(label, color = Ui.muted, fontSize = 12.sp, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    Text(f(ps[1]), color = Ui.text, fontSize = 13.sp, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.End)
                }
                row("Current ability") { dev.uem.em.sim.Scale.text(it.ca, 1) }
                row("Potential") { if (w.userOrg >= 0) Extras.potentialText(w, it) else dev.uem.em.sim.Scale.text(it.pa) }
                row("Value") { formatMoney(Economy.marketValue(w, it)) }
                row("Salary") { if (it.teamId >= 0) formatMoney(it.salary) else "—" }
                row("Fame") { "${it.rep.roundToInt()}" }
                row("Career games") { "${it.stats.sumOf { s -> s.gp }}" }
                row("Career rating") { p -> p.stats.sumOf { it.gp }.let { g -> if (g > 0) "%.2f".format(p.stats.sumOf { it.ratingSum } / g) else "—" } }
                row("Legacy") { "%.0f".format(Legacy.of(w, it).total) }
                for ((k, _) in Attrs.summaries(ps[0].attrs)) row(k) { p -> dev.uem.em.sim.Scale.text(Attrs.summaries(p.attrs).first { it.first == k }.second) }
            }
        }
        item {
            Card("All 86 attributes") {
                for (g in AttrGroup.entries) {
                    Text(g.name, color = Ui.text, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
                    for (i in Attrs.group(g)) {
                        val va = ps[0].attrs[i]
                        val vb = ps[1].attrs[i]
                        Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(dev.uem.em.sim.Scale.text(va), color = if (va > vb) Ui.win else Ui.muted, fontWeight = if (va > vb) FontWeight.Bold else FontWeight.Normal, fontSize = 12.sp, modifier = Modifier.width(36.dp))
                            Text(Attrs.ALL[i].name, color = Ui.muted, fontSize = 11.sp, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(dev.uem.em.sim.Scale.text(vb), color = if (vb > va) Ui.win else Ui.muted, fontWeight = if (vb > va) FontWeight.Bold else FontWeight.Normal, fontSize = 12.sp, modifier = Modifier.width(36.dp), textAlign = androidx.compose.ui.text.style.TextAlign.End)
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------- history

private val HISTORY_TABS = listOf("Champions by season", "GOAT rankings", "Hall of Fame", "Dynasties", "Retired archive", "Before the save", "Coach GOAT", "Coach Hall of Fame")

private const val HOF_THRESHOLD = Legacy.HOF

/**
 * The Filter of the GOAT rankings and Halls of Fame: a button that opens three dropdowns, League, Nation and
 * Competition, each starting at "None" (not used). The choices are listed for the game tab that is open.
 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun LegacyFilterBar(w: World, title: String?, open: Boolean, onOpen: (Boolean) -> Unit, f: LegacyFilter.Filter,
                            onLeague: (LegacyFilter.Option?) -> Unit, onNation: (String) -> Unit, onComp: (LegacyFilter.Option?) -> Unit, onClear: () -> Unit) {
    Column(Modifier.padding(horizontal = 12.dp, vertical = 2.dp)) {
        val on = (if (f.leagueId >= 0) 1 else 0) + (if (f.nation.isNotEmpty()) 1 else 0) + (if (f.series.isNotEmpty()) 1 else 0)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Pill(if (on > 0) "Filter · $on on" else "Filter", if (on > 0 || open) Ui.accent else Ui.card2, if (on > 0 || open) Color.White else Ui.text) { onOpen(!open) }
            if (on > 0) Pill("Clear", onClick = onClear)
        }
        if (!open) return@Column
        // Listed off the main thread (every player's nationalities, every competition), again when a season turns over.
        val opts = rememberOffMain(title, w.season, w.comps.size, w.leagues.size) {
            Triple(LegacyFilter.leagues(w, title), LegacyFilter.nations(w, title), LegacyFilter.competitions(w, title))
        }
        if (opts == null) { Note("Listing leagues, nations and competitions…", 11); return@Column }
        val (leagues, nations0, comps) = opts
        // A nation chosen on another game's tab stays chosen (nationality is not per game).
        val nations = if (f.nation.isNotEmpty() && f.nation !in nations0) listOf(f.nation) + nations0 else nations0
        androidx.compose.foundation.layout.FlowRow {
            SearchSelect("League", listOf("None") + leagues.map { it.label }, leagues.indexOfFirst { it.key == "${f.leagueId}" } + 1) { i -> onLeague(leagues.getOrNull(i - 1)) }
            SearchSelect("Nation", listOf("None") + nations.map { "${flag(it)} ${GameData.countries[it]?.name ?: it}".trim() }, nations.indexOf(f.nation) + 1) { i -> onNation(nations.getOrNull(i - 1) ?: "") }
            SearchSelect("Competition", listOf("None") + comps.map { it.label }, comps.indexOfFirst { it.key == f.series } + 1) { i -> onComp(comps.getOrNull(i - 1)) }
        }
        Muted("League: only what was won and played in that league counts. Competition: only that competition, every edition. " +
            "Nation: players from that country with their whole careers. Combine them: Nation + League (e.g. Vietnamese players in the LCK), " +
            "League + Competition (that league's clubs at the competition, e.g. LCK players at Worlds).", 11)
    }
}

@Composable
fun HistoryScreen(vm: GameVm, w: World) {
    var title by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf<String?>(w.teams.firstOrNull { w.isUserTeam(it.id) }?.titleId) }
    var tab by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(0) }
    // Champions by season: the season shown (-1 the latest, 0 every season).
    var champYear by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(-1) }
    // The GOAT / Hall of Fame filter (players and coaches): League, Nation, Competition; -1 / "" = None.
    var fOpen by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    var fLeague by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(-1) }
    var fLeagueTitle by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf("") }
    var fNation by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf("") }
    var fComp by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf("") }
    var fCompTitle by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf("") }
    var fCompName by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf("") }
    // A league or competition of another game is not applied while one game's tab is open (it comes back on its tab).
    val filter = LegacyFilter.Filter(if (fLeague >= 0 && (title == null || fLeagueTitle == title)) fLeague else -1, fNation,
        if (fComp.isNotEmpty() && (title == null || fCompTitle == title)) fComp else "")
    val compName = fCompName.takeIf { filter.series.isNotEmpty() }
    val filterBar: @Composable () -> Unit = {
        LegacyFilterBar(w, title, fOpen, { fOpen = it }, filter,
            onLeague = { o -> fLeague = o?.key?.toIntOrNull() ?: -1; fLeagueTitle = o?.titleId ?: "" },
            onNation = { fNation = it },
            onComp = { o -> fComp = o?.key ?: ""; fCompTitle = o?.titleId ?: ""; fCompName = o?.name ?: "" },
            onClear = { fLeague = -1; fLeagueTitle = ""; fNation = ""; fComp = ""; fCompTitle = ""; fCompName = "" })
    }
    // The GOAT rankings and Halls of Fame, worked out off the main thread (every player's honours over every finished
    // competition; the coaches' over every fixture), again when a week has passed, new awards are given or the filter
    // changes; the last table stays on screen meanwhile.
    val greatTable = rememberTableState(11)
    val coachTable = rememberTableState(7)
    val retiredTable = rememberTableState(3)
    val hof = tab == 2 || tab == 7
    val greatKey = "$title|$tab|${filter.leagueId}|${filter.nation}|${filter.series}"
    val great = if (tab == 1 || tab == 2) rememberOffMain(title, tab, w.season, w.awards.size, w.day / 7, filter.leagueId, filter.nation, filter.series) {
        greatKey to LegacyFilter.players(w, title, filter, if (hof) HOF_THRESHOLD else null)
    } else null
    val coaches = if (tab == 6 || tab == 7) rememberOffMain(title, tab, w.season, w.day / 7, filter.leagueId, filter.nation, filter.series) {
        greatKey to LegacyFilter.coaches(w, title, filter, if (hof) COACH_HOF else null)
    } else null
    val retired = if (tab == 4) remember(title, w.season, vm.step(20)) {
        // (People who gave up looking for a club without ever playing for one are no retired pros.)
        w.players.filter { it.retired && (title == null || it.titleId == title) && (it.stats.isNotEmpty() || it.path?.chapter !in dev.uem.em.mgmt.CareerChoices.MOVED_ON) }.sortedByDescending { it.retiredSeason * 1000 + it.stats.totalGames() }.take(300)
    } else emptyList()
    Workspace(vm, "Trophy room", "Honours and records", listOf(Screen.Rankings, Screen.Stats), .36f, summary = {
        item {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                Muted("${count(w.comps.map { it.season }.distinct().size, "season")} · ${count(w.comps.count { it.done }, "competition")} finished", 12)
            }
        }
        item { Tabs(ALL_TITLES, idxOf(title)) { title = titleAt(it) } }
        item { Tabs(HISTORY_TABS, tab) { tab = it } }
    }) {
        when (tab) {
            0 -> {
                // What a season's card lists; lower competitions alone made a card without a line in a career's first weeks.
                val finished = w.comps.filter { (title == null || it.titleId == title) && dev.uem.em.mgmt.Spoilers.settled(w, it) && it.placements.isNotEmpty() && it.tier != CompTier.CHALLENGER }
                val seasons = finished.map { it.season }.distinct().sortedDescending()
                if (seasons.isEmpty()) item { Card { Note("No finished competitions yet.") } }
                // One season at a time, chosen in a Year dropdown (the owner, 22 Dec 2026: no scrolling to find a year);
                // "All seasons" lists them all, the latest first. -1 = the latest season.
                if (seasons.isNotEmpty()) item {
                    Row(Modifier.padding(horizontal = 12.dp, vertical = 2.dp)) {
                        SearchSelect("Year", listOf("All seasons") + seasons.map { "$it" }, if (champYear == 0) 0 else (seasons.indexOf(champYear.takeIf { it > 0 } ?: seasons.first()) + 1).coerceAtLeast(1)) { i ->
                            champYear = if (i == 0) 0 else seasons[i - 1]
                        }
                    }
                }
                val shown = when { champYear == 0 -> seasons; champYear > 0 && champYear in seasons -> listOf(champYear); else -> seasons.take(1) }
                for (s in shown) item(key = "s$s") {
                    Card("Season $s") {
                        val comps = finished.filter { it.season == s }.sortedWith(compareByDescending<dev.uem.em.model.Competition> { it.tier.ordinal }.thenBy { it.titleId }.thenBy { it.startDay })
                        for (c in comps) Row(Modifier.fillMaxWidth().clickable { vm.go(Screen.Comp(c.id)) }.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (title == null) TitleTag(c.titleId)
                            Text(c.short, color = if (c.tier == CompTier.WORLDS) Ui.gold else Ui.muted, fontSize = 12.sp, modifier = Modifier.width(110.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Column(Modifier.weight(1f)) { TeamChip(w, c.placements[0], vm, 18.dp) }
                            if (c.placements.size > 1) Muted("def. ${w.teams[c.placements[1]].short}", 10, listOf(c.placements[1]))
                        }
                        val aw = w.awards.filter { it.season == s && (title == null || it.titleId == title) && !dev.uem.em.mgmt.SplitAwards.isListedWithComp(it.name) }
                        if (aw.isNotEmpty()) {
                            Gap(6)
                            Text("Awards", color = Ui.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            for (a in aw) Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                                LinkedText(a.name, Ui.muted, 12.sp, modifier = Modifier.weight(1f).padding(end = 8.dp))
                                if (a.playerId in w.players.indices) AwardWinner(w, a.playerId, a.teamId, weight = null)
                                else if (a.teamId in w.teams.indices) TeamLink(w, a.teamId, short = true, size = 12.sp) else Muted("—", 12)
                            }
                        }
                    }
                }
            }
            1, 2 -> {
                item { filterBar() }
                val rows = great?.second
                val described = LegacyFilter.describe(w, filter, compName, coaches = false)
                longTable("great", when {
                    described != null -> if (hof) "Hall of Fame · $described" else described
                    !hof -> title?.let { "${Catalogue.get(it).name} all-time greats" } ?: "Greatest of all time (prestige-weighted)"
                    else -> "Hall of Fame (retired, legacy ≥ ${HOF_THRESHOLD.toInt()})"
                }, greatTable, rows.orEmpty(), listOf(
                    SCol<LegacyFilter.Row>("Player", 130.dp, false) { r -> if (r.p != null) Row(verticalAlignment = Alignment.CenterVertically) { natFlags(r.p).takeIf { it.isNotEmpty() }?.let { Text(it, fontSize = 12.sp); HGap(3) }; PeakChip(r.p, vm, 18.dp) } else Text(r.name, color = Ui.text, fontSize = 14.sp, fontWeight = FontWeight.Medium) },
                    SCol("Title", 52.dp, false) { r -> TitleTag(r.titleId) },
                    SCol("Trophies", 56.dp, key = { it.trophies.toDouble() }) { r -> Num("${r.trophies}", Ui.gold) },
                    SCol("Awards", 50.dp, key = { it.awards.toDouble() }) { r -> Num("${r.awards}") },
                    SCol("Games", 50.dp, key = { it.games.toDouble() }) { r -> Num(if (r.games > 0) "${r.games}" else "—", Ui.muted) },
                    SCol("Win %", 48.dp, key = { it.winPct }) { r -> Num(if (r.games > 0) "%.0f".format(r.winPct) else "—") },
                    SCol("Rating", 50.dp, key = { it.rating }) { r -> Num(if (r.games > 0) "%.2f".format(r.rating) else "—") },
                    SCol("Achieve.", 58.dp, key = { it.score.achievements }) { Num("%.1f".format(it.score.achievements)) },
                    SCol("Real past", 58.dp, key = { it.score.pastPts }) { Num(if (it.score.pastPts > 0) "%.1f".format(it.score.pastPts) else "—", Ui.muted) },
                    SCol("Peak", 44.dp, key = { it.score.peak }) { Num("%.1f".format(it.score.peak)) },
                    SCol("Longev.", 52.dp, key = { it.score.longevity }) { Num("%.1f".format(it.score.longevity)) },
                    SCol("Legacy", 52.dp, key = { it.score.total }) { Num("%.1f".format(it.score.total), Ui.gold, bold = true) },
                    SCol("Status", 150.dp, false) { r -> Muted(r.status, 11) },
                ), key = { r -> r.p?.id ?: "${r.titleId}|${r.name}|${r.legend?.firstYear}" }, onRow = { r -> r.p?.let { vm.go(Screen.Player(it.id)) } }, head = {
                    Muted(if (filter.scoped) "Only what was won and played in the chosen league / competition counts: its trophies, awards, games and seasons make the score (real titles before the save count where the records name the event)." +
                            (if (hof) " Hall of Fame members stay the same; the filter ranks them by this score." else "")
                        else "Real careers before the save count (League of Legends events since 2011, CS Majors, The International, VCT internationals); legends who retired before it are inducted on their real records." +
                            (if (filter.nation.isNotEmpty()) " Legends who retired before the save have no nationality on record and are left out." else ""), 11)
                    Gap(4)
                    if (great != null && great.first != greatKey) Muted("Updating…", 11)
                    if (rows == null) Note("Working out every career's legacy…")
                    else if (rows.isEmpty()) Muted(when {
                        filter.active -> "Nobody matches this filter yet."
                        hof -> "Nobody has been inducted yet: players enter when they retire with a legacy of ${HOF_THRESHOLD.toInt()}+."
                        else -> "No players yet."
                    })
                })
            }
            3 -> item {
                Card("Most decorated organisations (worlds ×3, internationals ×2, leagues ×1)") {
                    val pts = HashMap<Int, IntArray>()
                    for (c in w.comps) if (c.done && c.placements.isNotEmpty() && (title == null || c.titleId == title)) {
                        val org = w.teams[c.placements[0]].orgId
                        val a = pts.getOrPut(org) { IntArray(3) }
                        when (c.tier) { CompTier.WORLDS -> a[0]++; CompTier.INTERNATIONAL -> a[1]++; CompTier.LEAGUE -> a[2]++; else -> {} }
                    }
                    val rows = pts.entries.map { (o, a) -> Triple(o, a, a[0] * 3 + a[1] * 2 + a[2]) }.filter { it.third > 0 }.sortedByDescending { it.third }.take(30)
                    if (rows.isEmpty()) Note("No titles won yet.")
                    rows.forEachIndexed { i, (o, a, total) ->
                        val org = w.orgs[o]
                        Row(Modifier.fillMaxWidth().clickable { vm.go(Screen.Org(o)) }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("${i + 1}", color = if (i == 0) Ui.gold else Ui.muted, fontSize = 12.sp, modifier = Modifier.width(24.dp))
                            OrgPic(w, org, 20.dp); HGap(6)
                            Column(Modifier.weight(1f)) { Text(org.name, color = if (o == w.userOrg) Ui.gold else Ui.text, fontSize = 13.sp); Muted("${a[0]} Worlds · ${count(a[1], "international")} · ${count(a[2], "league")}", 10) }
                            Text("$total", color = Ui.gold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }
                }
            }
            6, 7 -> {
                item { filterBar() }
                coachLegacy(vm, w, title, hof, filter, compName, coachTable, coaches?.second, updating = coaches != null && coaches.first != greatKey)
            }
            5 -> {
                val evs = dev.uem.em.mgmt.HistoryBook.champions(title)
                item {
                    Card("Real history before the save") {
                        Muted(dev.uem.em.mgmt.HistoryBook.coverage, 11)
                        for ((k, v) in dev.uem.em.mgmt.HistoryBook.sources) Muted("• $v", 10)
                    }
                }
                if (evs.isEmpty()) item { Card { EmptyNote("No real history recorded for this game.") } }
                for ((year, list) in evs.groupBy { it.year }) item(key = "rh$year") {
                    Card("$year") {
                        for (e in list) Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (title == null) TitleTag(e.titleId)
                                LinkedText(e.name, if (e.tier == "worlds") Ui.gold else Ui.text, 13.sp, if (e.tier == "worlds") FontWeight.Bold else FontWeight.Medium, maxLines = 1, modifier = Modifier.weight(1f))
                            }
                            RecordedFinal(w, e)
                            if (e.winners.isNotEmpty()) Muted(e.winners.joinToString(", "), 11)
                        }
                    }
                }
            }
            else -> longTable("retired", "Retired players (${retired.size})", retiredTable, retired, listOf(
                SCol<Player>("Player", 130.dp, false) { p -> PlayerChip(p, vm, 18.dp) },
                SCol("Name", 130.dp, false) { p -> OwnName(realName(p), 11) },
                SCol("Title", 52.dp, false) { p -> TitleTag(p.titleId) },
                SCol("Retired", 52.dp, key = { it.retiredSeason.toDouble() }) { p -> Num("${p.retiredSeason}") },
                SCol("Games", 50.dp, key = { p -> p.stats.totalGames().toDouble() }) { p -> Num("${p.stats.totalGames()}") },
                SCol("Legacy", 52.dp, key = { Legacy.of(w, it).total }) { p -> Num("%.0f".format(Legacy.of(w, p).total), Ui.gold) },
            ), key = { it.id }, onRow = { vm.go(Screen.Player(it.id)) }, head = { if (retired.isEmpty()) Note("Nobody has retired since the save began.") })
        }
        item { Gap(16) }
    }
}

// ------------------------------------------------------------------------------------------ world

private val WORLD_TABS = listOf("Titles", "Countries & scenes", "Global rankings", "Organisations")

@Composable
fun WorldScreen(vm: GameVm, w: World) {
    var tab by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(0) }
    var title by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(w.teams.firstOrNull { w.isUserTeam(it.id) }?.titleId ?: "lol") }
    val countryTable = rememberTableState(4)
    val orgTable = rememberTableState(3)
    // The players of every country, best first (listed again every week).
    val byCountry = if (tab == 1) remember(w.season, w.day / 7, w.players.size) { w.players.filter { !it.retired }.groupBy { it.nat }.mapValues { (_, l) -> l.sortedByDescending { it.ca } } } else emptyMap()
    val countries = remember(byCountry) { GameData.countries.values.filter { it.code in byCountry } }
    val orgs = if (tab == 3) remember(w.orgs.size, vm.version) { w.orgs.filter { o -> o.teams.any { w.teams[it].active } } } else emptyList()
    // The strongest clubs (with their line-up's rating) and the best players of the game chosen.
    val clubs = if (tab == 2) remember(title, vm.version) { w.teams.filter { it.active && it.titleId == title }.sortedByDescending { it.elo }.take(60).map { it to Lineups.strength(w, it) } } else emptyList()
    val best = if (tab == 2) remember(title, vm.version) { w.players.filter { !it.retired && it.titleId == title }.sortedByDescending { it.ca }.take(30) } else emptyList()
    Workspace(vm, "International scene", "World report", listOf(Screen.Circuits, Screen.Comps), .36f, summary = {
        item {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                Note("Games, national scenes, rankings and organisations", 12)
                CardLink("Career centre") { vm.go(Screen.Centre) }
                CardLink("Region standings") { vm.go(Screen.Regions) }
            }
        }
        item { Tabs(WORLD_TABS, tab) { tab = it } }
    }) {
        when (tab) {
            0 -> item {
                Card("Games") {
                    SortTable(w.titles.map { Catalogue.get(it) }, listOf(
                        SCol<dev.uem.em.titles.TitleDef>("Title", 120.dp, false) { t -> Text(t.name, color = Ui.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) },
                        SCol("Type", 70.dp, false) { t -> Muted(if (t.isMoba) "MOBA" else "Tactical FPS", 11) },
                        SCol("Input", 90.dp, false) { t -> Muted(if (t.inputMkb) "Mouse & keyboard" else "Touch", 11) },
                        SCol("Team", 40.dp, key = { it.teamSize.toDouble() }) { t -> Num("${t.teamSize}") },
                        SCol("Leagues", 54.dp, key = { t -> w.leagues.count { it.titleId == t.id && it.until == 0 }.toDouble() }) { t -> Num("${w.leagues.count { it.titleId == t.id && it.until == 0 }}") },
                        SCol("Teams", 48.dp, key = { t -> w.teams.count { it.titleId == t.id && it.active }.toDouble() }) { t -> Num("${w.teams.count { it.titleId == t.id && it.active }}") },
                        SCol("Players", 54.dp, key = { t -> w.players.count { it.titleId == t.id && !it.retired }.toDouble() }) { t -> Num("${w.players.count { it.titleId == t.id && !it.retired }}") },
                        SCol("Patch", 60.dp, false) { t -> Muted(w.patches.lastOrNull { it.titleId == t.id }?.version ?: "—", 11) },
                        SCol("Formats", 100.dp, false) { t -> Muted("${t.formats.first.label} / ${t.formats.second.label} / ${t.formats.third.label}", 11) },
                        SCol("Roster", 60.dp, key = { it.characters.size.toDouble() }) { t -> Num("${t.characters.size}", Ui.muted) },
                    ), onRow = { title = it.id; tab = 2 })
                    Note("Roster = number of champions / heroes / agents.", 10)
                }
            }
            1 -> longTable("countries", "Countries & scenes (${countries.size})", countryTable, countries, listOf(
                SCol<dev.uem.em.data.Country>("Country", 140.dp, false) { c -> Text("${flag(c.code)} ${c.name}", color = Ui.text, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                SCol("Region", 80.dp, false) { c -> Muted(GameData.regionName(c.region), 11) },
                SCol("MOBA", 46.dp, key = { it.moba.toDouble() }) { c -> Rating(c.moba.toDouble()) },
                SCol("FPS", 40.dp, key = { it.shooter.toDouble() }) { c -> Rating(c.shooter.toDouble()) },
                SCol("Players", 54.dp, key = { (byCountry[it.code]?.size ?: 0).toDouble() }) { c -> Num("${byCountry[c.code]?.size ?: 0}") },
                SCol("Best", 100.dp, false) { c -> byCountry[c.code]?.firstOrNull()?.let { PlayerChip(it, vm, 16.dp) } },
                SCol("Avg CA", 52.dp, key = { c -> byCountry[c.code]?.take(10)?.map { it.ca }?.average() }) { c -> Num(dev.uem.em.sim.Scale.text(byCountry[c.code]?.take(10)?.map { it.ca }?.average() ?: 0.0, 1)) },
            ), key = { it.code }, head = { Note("Avg CA = the country's ten best players. MOBA / FPS = how strong the scene is.", 10) })
            2 -> {
                item { Tabs(w.titles.map { Catalogue.get(it).short }, w.titles.indexOf(title)) { title = w.titles[it] } }
                longCard("clubs", "Global ranking · ${Catalogue.get(title).name}", clubs.size, { clubs[it].first.id }) { i ->
                    val (tm, strength) = clubs[i]
                    Row(Modifier.fillMaxWidth().clickable { vm.go(Screen.Team(tm.id)) }.background(if (w.isUserTeam(tm.id)) Ui.card2 else Color.Transparent).padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("${i + 1}", color = if (i < 3) Ui.gold else Ui.muted, fontSize = 12.sp, modifier = Modifier.width(26.dp))
                        Column(Modifier.weight(1f)) { TeamChip(w, tm.id, vm, 18.dp); Muted("${GameData.regionName(tm.region)} · ${tm.leagueId.takeIf { it >= 0 }?.let { w.leagues[it].short } ?: "—"}", 10) }
                        Ovr(strength, 1, 12)
                        Text("  ${tm.elo.toInt()}", color = Ui.text, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
                longCard("best", "Top players · ${Catalogue.get(title).short}", best.size, { best[it].id }) { i ->
                    val p = best[i]
                    Row(Modifier.fillMaxWidth().clickable { vm.go(Screen.Player(p.id)) }.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("${i + 1}", color = if (i < 3) Ui.gold else Ui.muted, fontSize = 12.sp, modifier = Modifier.width(26.dp))
                        Column(Modifier.weight(1f)) { PlayerChip(p, vm, 18.dp); Muted("${Catalogue.get(title).role(p.mainRole).short} · ${p.teamId.takeIf { it >= 0 }?.let { w.teams[it].short } ?: "FA"}", 10, listOf(p.teamId)) }
                        Ovr(p.ca, 1)
                    }
                }
            }
            else -> longTable("orgs", "Organisations (${orgs.size})", orgTable, orgs, listOf(
                SCol<dev.uem.em.model.Org>("Organisation", 140.dp, false) { o ->
                    Row(verticalAlignment = Alignment.CenterVertically) { OrgPic(w, o, 18.dp); HGap(4); Text(o.name, color = if (o.id == w.userOrg) Ui.gold else Ui.text, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                },
                SCol("Country", 56.dp, false) { o -> Text(flag(o.country).ifEmpty { o.country }, fontSize = 13.sp) },
                SCol("Divisions", 80.dp, false) { o -> Row { for (game in gamesOf(w, o)) TitleTag(game) } },
                SCol("Rep", 40.dp, key = { it.rep }) { o -> Rating(o.rep) },
                SCol("Fans", 64.dp, key = { it.fans }) { o -> Num("%,.0f".format(o.fans), Ui.muted) },
                SCol("Trophies", 56.dp, key = { o -> o.teams.sumOf { w.teams[it].trophies.size }.toDouble() }) { o -> Num("${o.teams.sumOf { w.teams[it].trophies.size }}", Ui.gold) },
            ), key = { it.id }, onRow = { o -> o.teams.firstOrNull { w.teams[it].active }?.let { vm.go(Screen.Team(it)) } }, highlight = { it.id == w.userOrg })
        }
        item { Gap(16) }
    }
}

/** "🏆 T1 · def. KT Rolster" from the records, each with the page of its club. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun RecordedFinal(w: World, e: dev.uem.em.mgmt.HistoryBook.Event) = androidx.compose.foundation.layout.FlowRow(itemVerticalAlignment = Alignment.CenterVertically) {
    Text("🏆 ", fontSize = 12.sp)
    RecordedClub(w, e.titleId, e.winner, 12.sp)
    if (e.runnerUp.isNotBlank()) { Text("  ·  def. ", color = Ui.muted, fontSize = 12.sp); RecordedClub(w, e.titleId, e.runnerUp, 12.sp) }
}
