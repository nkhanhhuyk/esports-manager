package dev.uem.em.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.uem.em.core.Dates
import dev.uem.em.mgmt.SeasonForm
import dev.uem.em.model.*

@Composable
internal fun SeasonFormCard(vm: GameVm, w: World, p: Player) {
    val points = report(vm, w, p.id) { SeasonForm.read(w, p) }
    val season = p.stats.ofSeason(w.season)
    val gp = season.sumOf { it.gp }
    Card("Form · ${w.season}") {
        if (gp == 0) { Note("No appearances this season."); return@Card }
        val avg = season.sumOf { it.ratingSum } / gp
        KV("Season average", "%.3f · %s".format(avg, count(gp, "game")))
        if (points == null) { Muted("Loading ratings…"); return@Card }
        if (points.isEmpty()) {
            Note("No box scores kept for this season. Check box-score retention in Settings.")
            return@Card
        }
        Muted("${points.size} of ${count(gp, "game")} retained. Oldest first. Circle = win, cross = loss. The horizontal line is the full season average.", 11)
        val low = minOf(avg, points.minOf { it.rating }) - .04
        val high = maxOf(avg, points.maxOf { it.rating }) + .04
        val good = Ui.win
        val bad = Ui.loss
        val guide = Ui.muted
        val accent = Ui.accent
        val scroll = rememberScrollState()
        var selected by androidx.compose.runtime.saveable.rememberSaveable(p.id, w.season) { mutableIntStateOf(-1) }
        val at = selected.takeIf { it in points.indices } ?: points.lastIndex
        Muted("%.2f".format(high), 10)
        Box(Modifier.fillMaxWidth().horizontalScroll(scroll)) {
            Column(Modifier.width((points.size * 44).dp)) {
                Canvas(Modifier.fillMaxWidth().height(140.dp)) {
                    val step = size.width / points.size
                    fun y(r: Double) = (size.height * (high - r) / (high - low)).toFloat()
                    fun pt(i: Int) = Offset((i + .5f) * step, y(points[i].rating))
                    drawLine(accent, Offset(0f, y(avg)), Offset(size.width, y(avg)), 1.dp.toPx())
                    for ((i, point) in points.withIndex()) {
                        val center = pt(i)
                        if (i > 0) drawLine(guide, pt(i - 1), center, 1.5.dp.toPx())
                        if (i == at) drawCircle(accent.copy(.2f), 10.dp.toPx(), center)
                        if (point.win) drawCircle(good, 4.dp.toPx(), center)
                        else for (sign in listOf(-1, 1)) {
                            val d = Offset(4.dp.toPx(), sign * 4.dp.toPx())
                            drawLine(bad, center - d, center + d, 2.dp.toPx())
                        }
                    }
                }
                Row {
                    points.forEachIndexed { i, point ->
                        Text((if (point.win) "W" else "L") + (i + 1), color = if (point.win) good else bad,
                            fontSize = 11.sp, modifier = Modifier.width(44.dp).clickable { selected = i }.padding(vertical = 12.dp))
                    }
                }
            }
        }
        Muted("%.2f".format(low), 10)
        val game = points[at]
        KV(Dates.format(game.day) + " · game ${game.game}", "%.3f".format(game.rating), if (game.win) good else bad)
        CardLink("Open match") { vm.go(Screen.Match(game.fixture)) }
    }
}
