package dev.uem.em.ui

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.uem.em.model.Fixture
import dev.uem.em.model.GameRecord
import dev.uem.em.model.World
import dev.uem.em.model.linesWhere
import dev.uem.em.sim.Early
import dev.uem.em.titles.TitleDef

/*
 * Early-game and objective numbers (sim.Early) on the match page: the game's firsts, then every player's gold,
 * creep score and level at the two marks against the lane opponent (the other team's player in the same position).
 */

private fun big(v: Int) = if (v >= 10_000) "%.1fk".format(v / 1000.0) else "$v"
private fun signed(v: Int, k: Boolean = false) = if (k && kotlin.math.abs(v) >= 1000) "%+.1fk".format(v / 1000.0) else "%+d".format(v)

@Composable
internal fun EarlyGameCard(vm: GameVm, w: World, f: Fixture, t: TitleDef, g: GameRecord) {
    if (!t.isMoba || !Early.has(g)) return
    val e = g.early
    val teams = intArrayOf(f.a, f.b)
    val order = if (g.blue == 1) intArrayOf(1, 0) else intArrayOf(0, 1)
    val ma = e[Early.H_MA] / 60; val mb = e[Early.H_MB] / 60
    Card("Early game", right = { Muted("at $ma and $mb min", 11) }) {
        // The firsts: who drew first blood (and on whom), took the first tower and the first neutral objective.
        val fb = e[Early.H_FB]
        KV("First blood") {
            if (fb !in 0..1) Muted("none") else Row(verticalAlignment = Alignment.CenterVertically) {
                TeamLink(w, teams[fb], short = true, color = if (fb == order[0]) Ui.blue else Ui.red, weight = FontWeight.Bold, size = 12.sp)
                g.lines.getOrNull(e[Early.H_FBK])?.let { Text(" · ", color = Ui.muted, fontSize = 12.sp); PlayerLink(w, it.playerId, size = 12.sp) }
                g.lines.getOrNull(e[Early.H_FBV])?.let { Text(" on ", color = Ui.muted, fontSize = 12.sp); PlayerLink(w, it.playerId, size = 12.sp) }
                if (e[Early.H_FBT] >= 0) Text(" · ${clock(e[Early.H_FBT])}", color = Ui.muted, fontSize = 12.sp)
            }
        }
        val ft = e[Early.H_FT]
        KV("First tower") {
            if (ft !in 0..1) Muted("none") else Row(verticalAlignment = Alignment.CenterVertically) {
                TeamLink(w, teams[ft], short = true, color = if (ft == order[0]) Ui.blue else Ui.red, weight = FontWeight.Bold, size = 12.sp)
                if (e[Early.H_FTT] >= 0) Text(" · ${clock(e[Early.H_FTT])}", color = Ui.muted, fontSize = 12.sp)
            }
        }
        val fo = e[Early.H_FO]
        KV("First objective") {
            if (fo !in 0..1) Muted("none") else Row(verticalAlignment = Alignment.CenterVertically) {
                TeamLink(w, teams[fo], short = true, color = if (fo == order[0]) Ui.blue else Ui.red, weight = FontWeight.Bold, size = 12.sp)
                ObjTally.name(w, t, e[Early.H_FOC])?.let { LinkName(" · $it", Screen.Library("objectives", t.id), Ui.accent, 12.sp, null, 3, Modifier) }
                if (e[Early.H_FOT] >= 0) Text(" · ${clock(e[Early.H_FOT])}", color = Ui.muted, fontSize = 12.sp)
            }
        }
        // Team gold at each mark.
        for ((m, min) in listOf(0 to ma, 1 to mb)) {
            val gold = IntArray(2)
            var reached = true
            for ((li, l) in g.lines.withIndex()) { val v = e[Early.HEAD + Early.PER * li + m * 3]; if (v < 0) reached = false else gold[l.team] += v }
            if (!reached) { KV("Gold at $min min", "the game was over", Ui.muted); continue }
            KV("Gold at $min min") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TeamLink(w, teams[order[0]], short = true, color = Ui.blue, size = 12.sp)
                    Text(" ${big(gold[order[0]])}", color = Ui.blue, fontSize = 12.sp)
                    Text(" – ", color = Ui.muted, fontSize = 12.sp)
                    Text("${big(gold[order[1]])} ", color = Ui.red, fontSize = 12.sp)
                    TeamLink(w, teams[order[1]], short = true, color = Ui.red, size = 12.sp)
                    val d = gold[order[0]] - gold[order[1]]
                    Text("  (${signed(d, true)})", color = if (d > 0) Ui.blue else if (d < 0) Ui.red else Ui.muted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        Gap(4)
        Muted("Each player against the other team's player in the same position: gold, creep score and level at $ma and $mb minutes; the differences are theirs minus the opponent's.", 10)
        for (side in order) {
            val idx = g.lines.indices.filter { g.lines[it].team == side }.sortedBy { t.lineup.indexOf(g.lines[it].roleId).let { i -> if (i < 0) 9 else i } }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)) {
                TeamLink(w, teams[side], short = false, color = if (side == order[0]) Ui.blue else Ui.red, weight = FontWeight.Bold, size = 12.sp)
                if (side == g.winner) Text(" 🏆", fontSize = 12.sp)
            }
            val cols = listOf(Col("Player", 120.dp, false), Col("Gold@$ma", 58.dp), Col("CS@$ma", 50.dp), Col("Lvl@$ma", 48.dp), Col("GD@$ma", 58.dp), Col("CSD@$ma", 56.dp), Col("XPD@$ma", 56.dp),
                Col("Gold@$mb", 58.dp), Col("CS@$mb", 50.dp), Col("GD@$mb", 58.dp), Col("CSD@$mb", 56.dp))
            Table(cols, idx.size, onRow = { vm.go(Screen.Player(g.lines[idx[it]].playerId)) }) { r, c ->
                val li = idx[r]; val l = g.lines[li]
                val o = Early.opponent(g.lines, li)
                val p = Early.HEAD + Early.PER * li; val q = if (o >= 0) Early.HEAD + Early.PER * o else -1
                fun mine(k: Int) = e[p + k]
                fun diff(k: Int): Int? = if (q < 0 || e[p + k] < 0 || e[q + k] < 0) null else e[p + k] - e[q + k]
                @Composable fun diffCell(d: Int?, k: Boolean = false, lvl: Boolean = false) = if (d == null) Num("—", Ui.muted)
                    else Num(if (lvl) dev.uem.em.core.plusMinus(d / 10.0) else signed(d, k), if (d > 0) Ui.win else if (d < 0) Ui.loss else Ui.muted, bold = true)
                when (c) {
                    0 -> Row(verticalAlignment = Alignment.CenterVertically) { Instructions(t.role(l.roleId).short + " ", 10); PlayerLink(w, l.playerId, size = 12.sp) }
                    1 -> Num(if (mine(0) < 0) "—" else big(mine(0)))
                    2 -> Num(if (mine(1) < 0) "—" else "${mine(1)}")
                    3 -> Num(if (mine(2) < 0) "—" else "%.1f".format(mine(2) / 10.0))
                    4 -> diffCell(diff(0), k = true)
                    5 -> diffCell(diff(1))
                    6 -> diffCell(diff(2), lvl = true)
                    7 -> Num(if (mine(3) < 0) "—" else big(mine(3)))
                    8 -> Num(if (mine(4) < 0) "—" else "${mine(4)}")
                    9 -> diffCell(diff(3), k = true)
                    else -> diffCell(diff(4))
                }
            }
        }
    }
}

/** A short line of the firsts for the game's overview card ("First blood T1 3:12 · first tower T1 11:40 · ..."). */
internal fun earlyLine(w: World, f: Fixture, t: TitleDef, g: GameRecord): String? {
    if (!t.isMoba || !Early.has(g)) return null
    val e = g.early
    val teams = intArrayOf(f.a, f.b)
    val parts = ArrayList<String>()
    if (e[Early.H_FB] in 0..1) parts.add("first blood ${w.teams[teams[e[Early.H_FB]]].short}" + (if (e[Early.H_FBT] >= 0) " ${clock(e[Early.H_FBT])}" else ""))
    if (e[Early.H_FT] in 0..1) parts.add("first tower ${w.teams[teams[e[Early.H_FT]]].short}" + (if (e[Early.H_FTT] >= 0) " ${clock(e[Early.H_FTT])}" else ""))
    if (e[Early.H_FO] in 0..1) parts.add("first objective ${w.teams[teams[e[Early.H_FO]]].short}" + (ObjTally.name(w, t, e[Early.H_FOC])?.let { " ($it)" } ?: ""))
    return parts.joinToString(" · ").replaceFirstChar { it.uppercase() }.ifEmpty { null }
}

/**
 * A team's early game in one season, all competitions or one: first blood / tower / objective rates, the average team
 * gold difference at the two marks, objective control, and each player's lane differences (from the players' running
 * totals with this team: [Early] slots, so games before these numbers existed are left out).
 */
@Composable
internal fun TeamEarlyCard(vm: GameVm, w: World, team: dev.uem.em.model.Team, t: TitleDef, season: Int) {
    if (!t.isMoba) return
    val comps = w.comps.filter { it.season == season && team.id in it.teamIds && it.titleId == t.id }.sortedBy { it.startDay }
    var ci by androidx.compose.runtime.saveable.rememberSaveable(team.id, season) { androidx.compose.runtime.mutableStateOf(0) }
    val comp = comps.getOrNull(ci - 1)
    // Each player's totals with this team in the chosen range.
    val rows: List<Pair<dev.uem.em.model.Player, DoubleArray>> = androidx.compose.runtime.remember(team.id, season, ci, vm.version) {
        if (comp == null) w.players.mapNotNull { p ->
            val ls = p.stats.linesWhere { s, ti, te -> s == season && ti == t.id && te == team.id }
            if (ls.isEmpty()) null else p to DoubleArray(t.stats.size + Early.N).also { a -> for (l in ls) for (i in a.indices) a[i] += l.s.getOrElse(i) { 0.0 } }
        } else ArrayList<Pair<dev.uem.em.model.Player, DoubleArray>>().also { out ->
            val keys = ArrayList<Int>()
            comp.pstats.let { ps -> (ps as? dev.uem.em.model.StatMap)?.forEachHead { k, te, _ -> if (te == team.id) keys.add(k) } ?: ps.forEach { (k, v) -> if (v.teamId == team.id) keys.add(k) } }
            for (k in keys) { val cs = comp.pstats[k] ?: continue; w.players.getOrNull(k)?.let { out.add(it to cs.v) } }
        }
    }
    fun sum(slot: Int) = rows.sumOf { Early.at(it.second, t, slot) }
    val n = t.teamSize.coerceAtLeast(1)
    val ge = sum(Early.G_E)
    Card("Early game & objectives", right = { if (comps.size > 1 || comp != null) Select("", listOf("All competitions") + comps.map { it.short }, ci.coerceIn(0, comps.size)) { ci = it } }) {
        if (ge <= 0) { Note("No games with early-game numbers in this range yet (they are recorded for games played from this version on)."); return@Card }
        val mk = Early.marks(t.id)
        KV("Games", "%.0f".format(ge / n))
        KV("First blood", "%.0f%%".format(100 * sum(Early.T_FB) / ge))
        KV("First tower", "%.0f%%".format(100 * sum(Early.T_FT) / ge))
        KV("First objective", "%.0f%%".format(100 * sum(Early.T_FO) / ge))
        val all = sum(Early.ALL_OBJ)
        if (all > 0) KV("Objective control", "%.0f%% of the neutral objectives taken".format(100 * sum(Early.T_OBJ) / all))
        for ((slot, games, m) in listOf(Triple(Early.GD_A, Early.G_A, mk[0]), Triple(Early.GD_B, Early.G_B, mk[1]))) {
            val g = sum(games)
            if (g > 0) { val v = sum(slot) / g * n; KV("Gold difference at $m min", "${dev.uem.em.core.plusMinus(v, 0)} a game", if (v > 0) Ui.win else if (v < 0) Ui.loss else Ui.text) }
        }
        Gap(4)
        val shown = rows.filter { Early.at(it.second, t, Early.G_A) > 0 }.sortedBy { t.lineup.indexOf(it.first.roles.firstOrNull() ?: "").let { i -> if (i < 0) 9 else i } }
        if (shown.isNotEmpty()) {
            Note("Lane differences against the opponent in the same position (per game):", 10)
            fun per(r: DoubleArray, slot: Int, games: Int, scale: Double = 1.0) = Early.at(r, t, games).takeIf { it > 0 }?.let { Early.at(r, t, slot) / it / scale }
            Table(listOf(Col("Player", 120.dp, false), Col("GP", 34.dp), Col("GD@${mk[0]}", 58.dp), Col("CSD@${mk[0]}", 56.dp), Col("XPD@${mk[0]}", 56.dp), Col("GD@${mk[1]}", 58.dp), Col("FB%", 44.dp)), shown.size,
                onRow = { vm.go(Screen.Player(shown[it].first.id)) }) { r, c ->
                val (p, a) = shown[r]
                @Composable fun cell(v: Double?, f: String) = if (v == null) Num("—", Ui.muted) else Num(dev.uem.em.core.signedAs(f, v), if (v > 0.05) Ui.win else if (v < -0.05) Ui.loss else Ui.muted)
                when (c) {
                    0 -> PlayerLink(w, p.id, size = 12.sp)
                    1 -> Num("%.0f".format(Early.at(a, t, Early.G_E)))
                    2 -> cell(per(a, Early.GD_A, Early.G_A), "%+.0f")
                    3 -> cell(per(a, Early.CSD_A, Early.G_A), "%+.1f")
                    4 -> cell(per(a, Early.LVD_A, Early.G_A, 10.0), "%+.2f")
                    5 -> cell(per(a, Early.GD_B, Early.G_B), "%+.0f")
                    else -> Num(Early.at(a, t, Early.G_E).takeIf { it > 0 }?.let { "%.0f".format(100 * Early.at(a, t, Early.FB_KILL) / it) } ?: "—")
                }
            }
        }
    }
}

@Composable
internal fun EarlyComparison(w: World, t: TitleDef, teams: List<dev.uem.em.mgmt.LaneScout>) {
    Card("Early-game scouting") {
        Note("This season · firsts from running totals. Lanes use retained games at each mark. A win means more gold than the same position across the lane.", 11)
        for ((i, team) in teams.withIndex()) {
            TeamLink(w, team.team, label = (if (i == 0) "Us · " else "Opponent · ") +
                w.teams[team.team].name + " · ${count(team.games, "game")}", color = Ui.accent, maxLines = 2)
        }
        fun rate(i: Int, slot: Int) = teams[i].rate(slot)?.let { "%.1f%%".format(it) } ?: "—"
        for ((label, slot) in listOf("First blood" to Early.T_FB, "First tower" to Early.T_FT, "First objective" to Early.T_FO))
            KV(label, rate(0, slot) + "  /  " + rate(1, slot))
        for ((m, minute) in teams.first().marks.withIndex()) {
            Muted("$minute min · average differences and lane wins", 12)
            if (teams.all { it.lanes[m].all { lane -> lane.n == 0 } }) {
                Note("No retained games with this mark.", 11)
            } else {
                Table(listOf(Col("Position", 86.dp, false), Col("Side", 54.dp, false),
                    Col("Gold", 58.dp), Col("CS", 48.dp), Col("Wins", 55.dp)), t.lineup.size * 2) { r, c ->
                    val lane = teams[r % 2].lanes[m][r / 2]
                    when {
                        c == 0 -> Num(t.lineupRoles[r / 2].short)
                        c == 1 -> Num(if (r % 2 == 0) "Us" else "Them")
                        lane.n == 0 -> Num("—", Ui.muted)
                        c == 4 -> Num("${lane.ahead}/${lane.n}", if (lane.ahead * 2 > lane.n) Ui.win else Ui.text)
                        else -> {
                            val value = (if (c == 2) lane.gold else lane.cs) / lane.n
                            Num(dev.uem.em.core.plusMinus(value, if (c == 2) 0 else 1),
                                if (value > 0) Ui.win else if (value < 0) Ui.loss else Ui.muted)
                        }
                    }
                }
            }
        }
    }
}
