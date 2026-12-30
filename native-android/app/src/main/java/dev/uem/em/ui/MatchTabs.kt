package dev.uem.em.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.uem.em.model.Fixture
import dev.uem.em.model.GameRecord
import dev.uem.em.model.Line
import dev.uem.em.model.World
import dev.uem.em.titles.TitleDef

/*
 * The match page's sections. "Overview" is the whole page in one scroll (as before); each other tab shows one
 * part with more detail: the draft with each pick's comfort and meta, the box score with per-minute numbers and
 * shares, the objectives with the timeline, the economy, what each hero / agent class did, and the analysis.
 */

/** The game (or the series) told in writing, see CommentaryUi. */
internal const val COMMENTARY = "Commentary"

/** The sections of one game's page (only those with something to show). */
internal fun gameSections(t: TitleDef, g: GameRecord): List<String> = buildList {
    add("Overview"); add(COMMENTARY)
    if (t.characters.isNotEmpty() && g.lines.any { it.charId.isNotEmpty() }) add("Draft")
    add("Box score")
    if (t.isMoba && dev.uem.em.sim.Early.has(g)) add("Early game")
    if (t.isMoba) { add("Objectives"); add("Economy") } else add("Rounds & economy")
    if (t.characters.isNotEmpty() && g.lines.any { it.charId.isNotEmpty() }) add("Classes")
    add("Analysis")
}

/** The sections of the series page. */
internal fun seriesSections(t: TitleDef): List<String> = buildList { add("Overview"); add(COMMENTARY); add("Players"); if (t.characters.isNotEmpty()) add("Classes") }

@Composable
internal fun GameSection(vm: GameVm, w: World, f: Fixture, t: TitleDef, g: GameRecord, gi: Int, section: String) {
    val order = if (t.isMoba && g.blue == 1) intArrayOf(1, 0) else intArrayOf(0, 1)
    when (section) {
        "Draft" -> { DraftCard(vm, w, f, t, g, gi); PicksDetail(vm, w, f, t, g, order) }
        "Box score" -> { BoxScoreCard(vm, w, f, t, g); RatesCard(vm, w, f, t, g, order) }
        "Early game" -> EarlyGameCard(vm, w, f, t, g)
        "Objectives" -> { ObjectivesCard(w, f, t, g); StructuresCard(vm, w, f, t, g, order); ObjTimeline(w, f, t, g) }
        "Economy" -> MobaEconomy(vm, w, f, t, g, order)
        "Rounds & economy" -> { EconomyCard(vm, w, t, f, g); RatesCard(vm, w, f, t, g, order) }
        "Classes" -> ClassCard(w, f, t, listOf(g), order)
        "Analysis" -> { TeamCompare(w, t, f, g.lines, order); if (t.isMoba) MobaAnalysisCard(vm, w, f, t, g, gi) else ShooterAnalysisCard(vm, w, f, t, g, gi) }
    }
}

@Composable
internal fun SeriesSection(vm: GameVm, w: World, f: Fixture, t: TitleDef, games: List<GameRecord>, section: String) {
    when (section) {
        "Players" -> SeriesPlayers(vm, w, f, t, games)
        "Classes" -> ClassCard(w, f, t, games, intArrayOf(0, 1))
        else -> SeriesTotals(vm, w, f, t, games)
    }
}

private fun st(t: TitleDef, l: Line, k: String) = t.statIndex[k]?.let { l.s.getOrElse(it) { 0.0 } } ?: 0.0
private fun sorted(t: TitleDef, lines: List<Line>) = lines.sortedBy { t.lineup.indexOf(it.roleId).let { i -> if (i < 0) 9 else i } }

@Composable
private fun SideHead(w: World, f: Fixture, t: TitleDef, g: GameRecord, side: Int, first: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)) {
        Box(Modifier.size(10.dp).background(if (first) Ui.blue else Ui.red, RoundedCornerShape(5.dp))); HGap(6)
        TeamLink(w, if (side == 0) f.a else f.b, short = false, color = if (first) Ui.blue else Ui.red, weight = FontWeight.Bold, size = 12.sp)
        if (side == g.winner) Text(" 🏆", fontSize = 12.sp)
    }
}

/** Each pick: the player's comfort on it, its standing on the patch, its class and how the game went. */
@Composable
private fun PicksDetail(vm: GameVm, w: World, f: Fixture, t: TitleDef, g: GameRecord, order: IntArray) {
    val k = w.patches.count { it.titleId == t.id && it.day <= f.day }
    val patch = remember(w, f.id, k) { dev.uem.em.mgmt.PatchState.patchAt(w, t, k) }
    val teams = intArrayOf(f.a, f.b)
    Card("Picks in detail") {
        Note("Comfort: the player's mastery of the pick (0–100). Meta: its strength on the patch of the day (−10 to +10). Draft score: the whole composition (meta, styles, coverage, counters, comfort, synergy).", 10)
        for (side in order) {
            val lines = sorted(t, g.lines.filter { it.team == side })
            val enemy = g.lines.filter { it.team != side }
            val ev = remember(w, f.id, g.hashCode(), side) {
                val chars = lines.mapNotNull { t.charIndex[it.charId] }
                dev.uem.em.sim.Draft.evaluate(t, patch, chars, sorted(t, enemy).mapNotNull { t.charIndex[it.charId] }, lines.map { w.players[it.playerId] }, w.teams[teams[side]].style)
            }
            SideHead(w, f, t, g, side, side == order[0])
            Muted("Draft score ${dev.uem.em.core.plusMinus(ev.total, 2)} · counters ${dev.uem.em.core.plusMinus(ev.counter, 2)}", 11)
            Table(listOf(Col("Player", 130.dp, false), Col(t.charLabel, 110.dp, false), Col("Class", 80.dp, false), Col("Comfort", 54.dp), Col("Meta", 46.dp), Col("K/D/A", 66.dp), Col("Rtg", 44.dp)), lines.size,
                onRow = { vm.go(Screen.Player(lines[it].playerId)) }) { r, c ->
                val l = lines[r]
                val ch = t.charIndex[l.charId]
                when (c) {
                    0 -> Row(verticalAlignment = Alignment.CenterVertically) { Instructions(t.role(l.roleId).short + " ", 10); PlayerLink(w, l.playerId, size = 12.sp) }
                    1 -> Row(verticalAlignment = Alignment.CenterVertically) { CharPic(l.charId, ch?.name ?: l.charId, 20.dp, round = true); HGap(4); Text(ch?.name ?: "—", color = Ui.text, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    2 -> Instructions(ch?.cls ?: "—", 11)
                    3 -> { val v = w.players[l.playerId].profChar[l.charId] ?: 0.0; Num("%.0f".format(v), if (v >= 70) Ui.win else if (v < 35) Ui.loss else Ui.text) }
                    4 -> { val m = patch.charMeta[l.charId] ?: 0.0; Num(dev.uem.em.core.plusMinus(m), if (m >= 2) Ui.win else if (m <= -2) Ui.loss else Ui.muted) }
                    5 -> Num("%.0f/%.0f/%.0f".format(st(t, l, "k"), st(t, l, "d"), st(t, l, "a")))
                    else -> Num("%.2f".format(l.rating), if (l.rating >= 1.2) Ui.win else if (l.rating < 0.85) Ui.loss else Ui.text, bold = true)
                }
            }
        }
    }
}

/** Per minute (MOBA) or per round (shooters) and each player's share of the team's totals. */
@Composable
private fun RatesCard(vm: GameVm, w: World, f: Fixture, t: TitleDef, g: GameRecord, order: IntArray) {
    val mins = (g.duration / 60.0).coerceAtLeast(1.0)
    val rounds = (g.score.getOrElse(0) { 0 } + g.score.getOrElse(1) { 0 }).coerceAtLeast(1).toDouble()
    Card(if (t.isMoba) "Per minute and shares" else "Per round") {
        Muted(if (t.isMoba) "KP: kill participation (kills + assists of the team's kills). Shares are of the team's totals. Dmg/gold: damage dealt per 1,000 gold earned."
        else "ADR: damage per round. KPR / DPR: kills and deaths per round. FK: first kills. KAST: rounds with a kill, assist, survival or trade.", 10)
        for (side in order) {
            val lines = sorted(t, g.lines.filter { it.team == side })
            val tk = lines.sumOf { st(t, it, "k") }.coerceAtLeast(1.0)
            val tg = lines.sumOf { st(t, it, "gold") }.coerceAtLeast(1.0)
            val td = lines.sumOf { st(t, it, "dmg") }.coerceAtLeast(1.0)
            val tt = lines.sumOf { st(t, it, "taken") }.coerceAtLeast(1.0)
            SideHead(w, f, t, g, side, side == order[0])
            val cols = if (t.isMoba) listOf(Col("Player", 120.dp, false), Col("KP", 44.dp), Col("K/min", 46.dp), Col("Gold/min", 58.dp), Col(if (t.id == "dota2") "LH/min" else "CS/min", 52.dp), Col("Dmg/min", 56.dp), Col("Dmg %", 48.dp), Col("Gold %", 50.dp), Col("Taken %", 54.dp), Col("Dmg/gold", 58.dp))
            else listOf(Col("Player", 120.dp, false), Col("ADR", 46.dp), Col("KPR", 44.dp), Col("DPR", 44.dp), Col("APR", 44.dp), Col("FK", 36.dp), Col("HS %", 44.dp), Col("KAST", 48.dp), Col("Multi", 44.dp), Col("Clutch", 48.dp))
            Table(cols, lines.size, onRow = { vm.go(Screen.Player(lines[it].playerId)) }) { r, c ->
                val l = lines[r]
                if (c == 0) { Row(verticalAlignment = Alignment.CenterVertically) { Instructions(t.role(l.roleId).short + " ", 10); PlayerLink(w, l.playerId, size = 12.sp) }; return@Table }
                val v: String = if (t.isMoba) when (c) {
                    1 -> "%.0f%%".format((st(t, l, "k") + st(t, l, "a")) / tk * 100)
                    2 -> "%.2f".format(st(t, l, "k") / mins)
                    3 -> "%.0f".format(st(t, l, "gold") / mins)
                    4 -> "%.1f".format(st(t, l, "cs") / mins)
                    5 -> "%.0f".format(st(t, l, "dmg") / mins)
                    6 -> "%.0f%%".format(st(t, l, "dmg") / td * 100)
                    7 -> "%.0f%%".format(st(t, l, "gold") / tg * 100)
                    8 -> if (t.statIndex.containsKey("taken")) "%.0f%%".format(st(t, l, "taken") / tt * 100) else "—"
                    else -> "%.0f".format(st(t, l, "dmg") / (st(t, l, "gold") / 1000).coerceAtLeast(0.1))
                } else when (c) {
                    1 -> "%.0f".format(st(t, l, "dmg") / rounds)
                    2 -> "%.2f".format(st(t, l, "k") / rounds)
                    3 -> "%.2f".format(st(t, l, "d") / rounds)
                    4 -> "%.2f".format(st(t, l, "a") / rounds)
                    5 -> "%.0f".format(st(t, l, "fk"))
                    6 -> "%.0f%%".format(st(t, l, "hs") / st(t, l, "k").coerceAtLeast(1.0) * 100)
                    7 -> "%.0f%%".format(st(t, l, "kast") / rounds * 100)
                    8 -> "%.0f".format(st(t, l, "mk"))
                    else -> "%.0f".format(st(t, l, "clutch"))
                }
                Num(v)
            }
        }
    }
}

/** Structures and objectives each player had a hand in. */
@Composable
private fun StructuresCard(vm: GameVm, w: World, f: Fixture, t: TitleDef, g: GameRecord, order: IntArray) {
    if (!t.statIndex.containsKey("towers")) return
    Card("Structures and objectives by player") {
        Row {
            for (side in order) {
                val lines = sorted(t, g.lines.filter { it.team == side })
                Column(Modifier.weight(1f).padding(end = 6.dp)) {
                    SideHead(w, f, t, g, side, side == order[0])
                    Muted("${count(lines.sumOf { st(t, it, "towers") }.toInt(), "structure")} · ${count(lines.sumOf { st(t, it, "obj") }.toInt(), "objective")}", 10)
                    for (l in lines) Row(Modifier.fillMaxWidth().clickable { vm.go(Screen.Player(l.playerId)) }.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (l.charId.isNotEmpty()) { CharPic(l.charId, t.charIndex[l.charId]?.name ?: l.charId, 18.dp, round = true); HGap(4) }
                        Text(w.players[l.playerId].handle, color = Ui.text, fontSize = 11.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${st(t, l, "towers").toInt()} · ${st(t, l, "obj").toInt()}", color = Ui.muted, fontSize = 11.sp)
                    }
                }
            }
        }
        Note("Per player: structures · objectives (last hit or a share of the take).", 10)
    }
}

/** When each objective and structure fell (from the recorded game; live-watched games keep one). */
@Composable
private fun ObjTimeline(w: World, f: Fixture, t: TitleDef, g: GameRecord) {
    val rp = g.replay
    Card("Timeline") {
        if (rp == null) { Note("No replay was kept for this game: the timeline is only recorded for games watched live (the totals above come from the box score).", 11); return@Card }
        val ev = remember(g) { dev.uem.em.sim.ReplayCodec.events(rp, t, w).filter { it.kind in setOf("obj", "tower", "base", "core", "soul", "steal") } }
        if (ev.isEmpty()) { Note("No objective was taken.", 11); return@Card }
        val names = arrayOf(w.teams[f.a].short, w.teams[f.b].short)
        for (e in ev) Row(Modifier.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("%d:%02d".format(e.t / 60, e.t % 60), color = Ui.muted, fontSize = 11.sp, modifier = Modifier.width(44.dp))
            Box(Modifier.size(8.dp).background(if ((e.team == 0) == (g.blue == 0)) Ui.blue else Ui.red, RoundedCornerShape(4.dp))); HGap(6)
            Text(names.getOrElse(e.team) { "?" } + " · " + when (e.kind) {
                "tower" -> "structure"; "base" -> "inhibitor / base structure"; "core" -> "the core"; "soul" -> e.text.ifBlank { "soul" }; "steal" -> "steal: ${e.text}"; else -> e.text.ifBlank { "objective" }
            }, color = Ui.text, fontSize = 12.sp)
        }
    }
}

/** Gold and farm: totals, the gap, each player's gold, farm and build. */
@Composable
private fun MobaEconomy(vm: GameVm, w: World, f: Fixture, t: TitleDef, g: GameRecord, order: IntArray) {
    val mins = (g.duration / 60.0).coerceAtLeast(1.0)
    val gold = DoubleArray(2) { s -> g.lines.filter { it.team == s }.sumOf { st(t, it, "gold") } }
    val cs = DoubleArray(2) { s -> g.lines.filter { it.team == s }.sumOf { st(t, it, "cs") } }
    val names = arrayOf(w.teams[f.a].short, w.teams[f.b].short)
    Card("Economy") {
        val lead = if (gold[0] >= gold[1]) 0 else 1
        Text("${names[lead]} ahead by ${"%,.0f".format(kotlin.math.abs(gold[0] - gold[1]))} gold at the end (%.1f%% of the total)".format(kotlin.math.abs(gold[0] - gold[1]) / (gold[0] + gold[1]).coerceAtLeast(1.0) * 100), color = Ui.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        Gap(4)
        Row(Modifier.fillMaxWidth().height(12.dp)) {
            val tot = (gold[0] + gold[1]).coerceAtLeast(1.0)
            Box(Modifier.weight((gold[order[0]] / tot).toFloat().coerceIn(0.02f, 0.98f)).height(12.dp).background(Ui.blue, RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp)))
            Box(Modifier.weight((gold[order[1]] / tot).toFloat().coerceIn(0.02f, 0.98f)).height(12.dp).background(Ui.red, RoundedCornerShape(topEnd = 6.dp, bottomEnd = 6.dp)))
        }
        Row {
            Text("${names[order[0]]} ${"%,.0f".format(gold[order[0]])} · ${"%.0f".format(gold[order[0]] / mins)}/min · ${cs[order[0]].toInt()} ${if (t.id == "dota2") "LH" else "CS"}", color = Ui.blue, fontSize = 11.sp, modifier = Modifier.weight(1f))
            Text("${cs[order[1]].toInt()} ${if (t.id == "dota2") "LH" else "CS"} · ${"%.0f".format(gold[order[1]] / mins)}/min · ${"%,.0f".format(gold[order[1]])} ${names[order[1]]}", color = Ui.red, fontSize = 11.sp, textAlign = TextAlign.End)
        }
    }
    Card("Gold, farm and builds by player") {
        for (side in order) {
            val lines = sorted(t, g.lines.filter { it.team == side })
            val tg = lines.sumOf { st(t, it, "gold") }.coerceAtLeast(1.0)
            SideHead(w, f, t, g, side, side == order[0])
            for (l in lines) Column(Modifier.fillMaxWidth().clickable { vm.go(Screen.Player(l.playerId)) }.padding(vertical = 3.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (l.charId.isNotEmpty()) { CharPic(l.charId, t.charIndex[l.charId]?.name ?: l.charId, 22.dp, round = true); HGap(6) }
                    Text(w.players[l.playerId].handle, color = Ui.text, fontSize = 12.sp, fontWeight = FontWeight.Medium, modifier = Modifier.width(92.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val share = (st(t, l, "gold") / tg).toFloat()
                    Box(Modifier.weight(1f).height(8.dp).background(Ui.card2, RoundedCornerShape(4.dp))) {
                        Box(Modifier.fillMaxWidth((share * 2.5f).coerceIn(0.02f, 1f)).height(8.dp).background(if (side == order[0]) Ui.blue else Ui.red, RoundedCornerShape(4.dp)))
                    }
                    HGap(6)
                    Text("${"%,.0f".format(st(t, l, "gold"))} (%.0f%%)".format(share * 100), color = Ui.muted, fontSize = 11.sp, modifier = Modifier.width(92.dp), textAlign = TextAlign.End)
                }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 28.dp)) {
                    Muted("${st(t, l, "cs").toInt()} ${if (t.id == "dota2") "LH" else "CS"} (%.1f/min) · ".format(st(t, l, "cs") / mins), 10)
                    if (l.items.isNotEmpty()) ItemRow(w, l.items, 16.dp)
                }
            }
        }
    }
}

/** Kills, deaths, assists and KDA by hero / agent class, for each side and both together. */
@Composable
internal fun ClassCard(w: World, f: Fixture, t: TitleDef, games: List<GameRecord>, order: IntArray) {
    val lines = games.flatMap { g -> g.lines.map { it to g } }
    if (lines.none { it.first.charId.isNotEmpty() }) return
    class Agg(var picks: Int = 0, var wins: Int = 0, var k: Double = 0.0, var d: Double = 0.0, var a: Double = 0.0, var dmg: Double = 0.0, var gold: Double = 0.0, var rating: Double = 0.0)
    fun table(filter: (Line) -> Boolean): List<Pair<String, Agg>> {
        val m = LinkedHashMap<String, Agg>()
        for ((l, g) in lines) if (filter(l)) {
            val cls = t.charIndex[l.charId]?.cls ?: continue
            val x = m.getOrPut(cls) { Agg() }
            x.picks++; if (l.team == g.winner) x.wins++
            x.k += st(t, l, "k"); x.d += st(t, l, "d"); x.a += st(t, l, "a"); x.dmg += st(t, l, "dmg"); x.gold += st(t, l, "gold"); x.rating += l.rating
        }
        return m.entries.map { it.key to it.value }.sortedByDescending { it.second.k / it.second.picks }
    }
    val totalK = lines.sumOf { st(t, it.first, "k") }.coerceAtLeast(1.0)
    Card("${t.charLabel} classes in ${if (games.size == 1) "this game" else "this series"}") {
        Note("What each class did: kills, deaths and assists per pick, KDA ((K + A) / D), its share of all kills, damage and rating. Classes drive the kills in the engine: carries and assassins finish fights, tanks and supports assist.", 10)
        for ((side, filter) in listOf<Pair<Int, (Line) -> Boolean>>(-1 to { _ -> true }, order[0] to { l -> l.team == order[0] }, order[1] to { l -> l.team == order[1] })) {
            val rows = table(filter)
            if (rows.isEmpty()) continue
            if (side < 0) Text("Both teams", color = Ui.text, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp, bottom = 2.dp))
            else TeamLink(w, if (side == 0) f.a else f.b, color = if (side == order[0]) Ui.blue else Ui.red, size = 12.sp, weight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp, bottom = 2.dp))
            Table(listOf(Col("Class", 92.dp, false), Col("Picks", 42.dp), Col("K", 40.dp), Col("D", 40.dp), Col("A", 40.dp), Col("KDA", 46.dp), Col("Kill %", 50.dp), Col("Dmg", 54.dp), Col("Win", 40.dp), Col("Rtg", 44.dp)), rows.size) { r, c ->
                val (cls, x) = rows[r]
                val n = x.picks.toDouble()
                when (c) {
                    0 -> Text(cls, color = Ui.text, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    1 -> Num("${x.picks}")
                    2 -> Num("%.1f".format(x.k / n))
                    3 -> Num("%.1f".format(x.d / n))
                    4 -> Num("%.1f".format(x.a / n))
                    5 -> Num("%.2f".format((x.k + x.a) / x.d.coerceAtLeast(1.0)), bold = true)
                    6 -> Num("%.0f%%".format(x.k / totalK * 100))
                    7 -> Num(if (x.dmg / n >= 10000) "%.1fk".format(x.dmg / n / 1000) else "%.0f".format(x.dmg / n))
                    8 -> Num("${x.wins}/${x.picks}")
                    else -> Num("%.2f".format(x.rating / n))
                }
            }
        }
        Note("Per pick (averages). Over a whole competition: Stats → Classes.", 10)
    }
}

/** Every player game by game: rating and K/D/A in each, and the series average. */
@Composable
private fun SeriesPlayers(vm: GameVm, w: World, f: Fixture, t: TitleDef, games: List<GameRecord>) {
    val by = games.flatMap { it.lines }.groupBy { it.playerId }.entries.sortedWith(compareBy<Map.Entry<Int, List<Line>>> { it.value[0].team }.thenBy { t.lineup.indexOf(it.value[0].roleId).let { i -> if (i < 0) 9 else i } })
    Card("Game by game") {
        Muted("Each game: ${t.charLabel.lowercase()}, K/D/A and rating. Gold = the series MVP.", 10)
        Row(Modifier.horizontalScroll(rememberScrollState())) {
            Column {
                for ((pid, ls) in by) Row(Modifier.clickable { vm.go(Screen.Player(pid)) }.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(8.dp).background(if (ls[0].team == 0) Ui.blue else Ui.red, RoundedCornerShape(4.dp))); HGap(4)
                    Text(w.players[pid].handle, color = if (pid == f.mvp) Ui.gold else Ui.text, fontSize = 12.sp, fontWeight = FontWeight.Medium, modifier = Modifier.width(96.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    games.forEachIndexed { gi, g ->
                        val l = g.lines.firstOrNull { it.playerId == pid }
                        Column(Modifier.width(78.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            if (l == null) Muted("—", 10) else {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (l.charId.isNotEmpty()) { CharPic(l.charId, t.charIndex[l.charId]?.name ?: l.charId, 16.dp, round = true); HGap(4) }
                                    Text("%.2f".format(l.rating), color = if (l.rating >= 1.2) Ui.win else if (l.rating < 0.85) Ui.loss else Ui.text, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                                Muted("%.0f/%.0f/%.0f".format(st(t, l, "k"), st(t, l, "d"), st(t, l, "a")), 9)
                            }
                        }
                    }
                    Text("%.2f".format(ls.map { it.rating }.average()), color = Ui.gold, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(48.dp), textAlign = TextAlign.End)
                }
            }
        }
    }
}

/** One hero / agent class over many games: averages per pick, by position too. */
internal class ClassRow(val cls: String, var picks: Int = 0, var wins: Int = 0, var k: Double = 0.0, var d: Double = 0.0, var a: Double = 0.0, var dmg: Double = 0.0, var rating: Double = 0.0,
    val byRole: HashMap<String, DoubleArray> = HashMap())

/** Kills, deaths, assists and KDA by class over a competition's box scores (read off the main thread). */
internal fun classTable(w: World, t: TitleDef, compId: Int): Pair<List<ClassRow>, Int> {
    val rows = LinkedHashMap<String, ClassRow>()
    var games = 0
    for (f in w.fixtures) {
        if (f.compId != compId || !f.done) continue
        val rec = dev.uem.em.game.BoxStore.get(w, f.id) ?: continue
        for (g in rec.games) {
            games++
            for (l in g.lines) {
                val cls = t.charIndex[l.charId]?.cls ?: continue
                val r = rows.getOrPut(cls) { ClassRow(cls) }
                r.picks++; if (l.team == g.winner) r.wins++
                val k = st(t, l, "k"); val d = st(t, l, "d"); val a = st(t, l, "a")
                r.k += k; r.d += d; r.a += a; r.dmg += st(t, l, "dmg"); r.rating += l.rating
                val br = r.byRole.getOrPut(l.roleId) { DoubleArray(4) }
                br[0]++; br[1] += k; br[2] += d; br[3] += a
            }
        }
    }
    return rows.values.sortedByDescending { it.k / maxOf(1, it.picks) } to games
}

@Composable
internal fun ClassStats(w: World, title: String) {
    val t = dev.uem.em.titles.Catalogue.get(title)
    if (t.characters.isEmpty()) { Card("Classes") { Muted("${t.name} has no ${t.charLabel.lowercase()} classes (every player buys the same weapons).", 11) }; return }
    val comps = remember(title, w.comps.size, w.day) { w.comps.filter { it.titleId == title && (it.status > 0) }.sortedByDescending { it.season * 1000 + it.startDay } }
    if (comps.isEmpty()) { Card("Classes") { Note("No games played yet.", 11) }; return }
    var ci by androidx.compose.runtime.saveable.rememberSaveable(title) { androidx.compose.runtime.mutableStateOf(0) }
    val c = comps[ci.coerceIn(0, comps.size - 1)]
    var data by androidx.compose.runtime.remember(c.id) { androidx.compose.runtime.mutableStateOf<Pair<List<ClassRow>, Int>?>(null) }
    androidx.compose.runtime.LaunchedEffect(c.id) { data = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { classTable(w, t, c.id) } }
    Row(Modifier.padding(horizontal = 12.dp)) { Select("Competition", comps.map { it.name }, ci.coerceIn(0, comps.size - 1)) { ci = it } }
    val d = data
    Card("${t.charLabel} classes · ${c.name}") {
        if (d == null) { Note("Reading the box scores…", 11); return@Card }
        val (rows, games) = d
        if (rows.isEmpty()) { Note("No box scores kept for this competition (Settings → Saves → Save old box scores).", 11); return@Card }
        val totalK = rows.sumOf { it.k }.coerceAtLeast(1.0)
        Muted("${count(games, "game")}. Per pick: kills, deaths, assists, KDA ((K + A) / D), share of all kills, damage, wins and rating. In the engine a hero's class (not the position) decides who finishes kills: carries and assassins take them, tanks and supports assist.", 10)
        Table(listOf(Col("Class", 92.dp, false), Col("Picks", 46.dp), Col("K", 40.dp), Col("D", 40.dp), Col("A", 40.dp), Col("KDA", 46.dp), Col("Kill %", 50.dp), Col("Dmg", 54.dp), Col("Win %", 50.dp), Col("Rtg", 44.dp)), rows.size) { r, col ->
            val x = rows[r]; val n = x.picks.coerceAtLeast(1).toDouble()
            when (col) {
                0 -> Text(x.cls, color = Ui.text, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                1 -> Num("${x.picks}")
                2 -> Num("%.1f".format(x.k / n))
                3 -> Num("%.1f".format(x.d / n))
                4 -> Num("%.1f".format(x.a / n))
                5 -> Num("%.2f".format((x.k + x.a) / x.d.coerceAtLeast(1.0)), bold = true)
                6 -> Num("%.0f%%".format(x.k / totalK * 100))
                7 -> Num(if (x.dmg / n >= 10000) "%.1fk".format(x.dmg / n / 1000) else "%.0f".format(x.dmg / n))
                8 -> Num("%.0f%%".format(x.wins / n * 100))
                else -> Num("%.2f".format(x.rating / n))
            }
        }
        Gap(8)
        Text("By position: kills / deaths / assists per pick", color = Ui.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Note("The same class in different positions (a mage in mid or bot, a fighter top or jungle). Picks in brackets.", 10)
        val roles = t.lineup.filter { r -> rows.any { it.byRole.containsKey(r) } }
        Table(listOf(Col("Class", 92.dp, false)) + roles.map { Col(t.role(it).short, 84.dp) }, rows.size) { r, col ->
            val x = rows[r]
            if (col == 0) { Text(x.cls, color = Ui.text, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis); return@Table }
            val br = x.byRole[roles[col - 1]]
            if (br == null || br[0] < 1) Muted("—", 11) else Num("%.1f/%.1f/%.1f (%d)".format(br[1] / br[0], br[2] / br[0], br[3] / br[0], br[0].toInt()))
        }
    }
}
