package dev.uem.em.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.uem.em.titles.Catalogue

/** Initial tab of the detail screens (tests render each tab). */
object UiDefaults {
    var tab = 0
    /** The tab a page replaced in place (a league's year or split) passes to the next one; -1: none. */
    var keepTab = -1
    /** The tab the page opened by [GameVm.openAt] starts with, once; null: its first. */
    var open: String? = null
    /** The first tab of a page with these tabs. */
    fun start(tabs: List<String>): Int = tabs.indexOf(open ?: "").takeIf { it >= 0 }?.also { open = null } ?: tab.coerceIn(0, tabs.size - 1)
}

/** The seven colours of ratings, from the lowest band up: bright ones on the dark theme, deep ones on the light theme (at least 4 : 1 against a card in both). */
internal object BandColors {
    private val BRIGHT = listOf(Color(0xFFD9534F), Color(0xFFE8743B), Color(0xFFD4B13A), Color(0xFF7FC65A), Color(0xFF2FC4A0), Color(0xFF3FA7FF), Color(0xFFC77DFF))
    private val DEEP = listOf(Color(0xFFBB3333), Color(0xFFB84E14), Color(0xFF8A6A00), Color(0xFF3B8118), Color(0xFF0B7F63), Color(0xFF1767C2), Color(0xFF8B2FCF))
    operator fun get(band: Int): Color = (if (Ui.palette.dark) BRIGHT else DEEP)[band.coerceIn(0, 6)]
}

/** Rating colours and bands, as in the web version (0..99). */
object Rate {
    fun tier(v: Double) = if (v >= 95) 6 else if (v >= 85) 5 else if (v >= 75) 4 else if (v >= 60) 3 else if (v >= 40) 2 else if (v >= 20) 1 else 0
    fun color(v: Double) = BandColors[tier(v)]
    fun band(v: Double) = listOf("Extremely poor", "Below average", "Average", "Good", "Excellent", "Elite", "World-class")[tier(v)]
}

/** Player ratings as shown (sim.Scale, a Basketball GM-like spread): colours and names of the bands. */
object OvrStyle {
    /** Colour of an internal ability, potential or attribute value, by its shown band. */
    fun color(raw: Double) = BandColors[6 - dev.uem.em.sim.Scale.tier(dev.uem.em.sim.Scale.show(raw)).coerceIn(0, 6)]
    fun band(raw: Double) = dev.uem.em.sim.Scale.band(dev.uem.em.sim.Scale.show(raw))
}

/** A player's ability, potential or attribute (internal value), shown on the Basketball GM-like scale. */
@Composable
fun Ovr(raw: Double, digits: Int = 0, size: Int = 13, bold: Boolean = true) =
    Text(dev.uem.em.sim.Scale.text(raw, digits), color = OvrStyle.color(raw), fontSize = size.sp, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal, maxLines = 1)

@Composable
fun Rating(v: Double, digits: Int = 0, size: Int = 13, bold: Boolean = true) =
    Text("%.${digits}f".format(v), color = Rate.color(v), fontSize = size.sp, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal, maxLines = 1)

/** A label / value row with a hairline under it (the web version's attr-row). */
@Composable
fun KV(label: String, value: String, color: Color = Ui.text, faded: Boolean = false, named: Boolean = false) = KV(label, faded, named) {
    LinkedText(value, color, 13.sp, FontWeight.SemiBold, maxLines = 3, align = TextAlign.End, modifier = Modifier.widthIn(max = 230.dp))
}

/** [named]: the label itself names a club, a league or a person ("Imports at T1"), who can be opened from it. */
@Composable
fun KV(label: String, faded: Boolean = false, named: Boolean = false, value: @Composable () -> Unit) {
    Column(Modifier.alpha(if (faded) 0.45f else 1f)) {
        Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
            if (named) LinkedText(label, Ui.muted, 13.sp, maxLines = 2, modifier = Modifier.weight(1f).padding(end = 8.dp))
            else Text(label, color = Ui.muted, fontSize = 13.sp, modifier = Modifier.weight(1f).padding(end = 8.dp), maxLines = 2, overflow = TextOverflow.Ellipsis)
            value()
        }
        HorizontalDivider(color = Ui.line.copy(alpha = 0.6f), thickness = 0.5.dp)
    }
}

/** A bar 0..max. */
@Composable
fun Bar(v: Double, max: Double = 100.0, color: Color = Ui.accent, modifier: Modifier = Modifier, h: Dp = 6.dp) {
    Box(modifier.height(h).background(Ui.card3, RoundedCornerShape(50))) {
        Box(Modifier.fillMaxWidth((v / max).toFloat().coerceIn(0.01f, 1f)).height(h).background(color, RoundedCornerShape(50)))
    }
}

/**
 * A text that keeps every word whole in its box: the font shrinks (down to [min]) when the text does not fit [lines]
 * lines at [max] without breaking a word, instead of cutting a name off or breaking it over two lines (the owner,
 * 22 Dec 2026: "ShowMaker" read "ShowMake r" in a Worlds MVP tile). Only a text that does not fit even at [min] ends
 * with an ellipsis.
 */
@Composable
fun FitText(text: String, color: Color, max: androidx.compose.ui.unit.TextUnit, modifier: Modifier = Modifier, min: androidx.compose.ui.unit.TextUnit = 10.sp,
            weight: FontWeight? = null, decoration: androidx.compose.ui.text.style.TextDecoration? = null, lines: Int = 1, spacing: androidx.compose.ui.unit.TextUnit = androidx.compose.ui.unit.TextUnit.Unspecified) =
    Fitted(text, modifier, androidx.compose.ui.text.TextStyle(color = color, fontWeight = weight, textDecoration = decoration, letterSpacing = spacing), max, min, lines)

/** (A text field of its own for each text and number of lines: one that is given another text keeps the lines of the text before.) */
@Composable
private fun Fitted(text: String, modifier: Modifier, style: androidx.compose.ui.text.TextStyle, max: androidx.compose.ui.unit.TextUnit, min: androidx.compose.ui.unit.TextUnit, lines: Int) =
    androidx.compose.runtime.key(text, lines) {
        androidx.compose.foundation.text.BasicText(
            text, modifier,
            style = style.copy(fontSize = max, lineHeight = androidx.compose.ui.unit.TextUnit(1.15f, androidx.compose.ui.unit.TextUnitType.Em)),
            overflow = TextOverflow.Ellipsis, maxLines = lines,
            autoSize = remember(min, max) { WholeWords(min, max) },
        )
    }

/** A tile's caption in capitals, on one line of [width]: a long one ("POTENTIAL (SCOUTED)") gets a smaller font, so the numbers of a row stand on one height. */
@Composable
internal fun Caption(text: String, width: Dp) {
    val fits = text.length * (7f * 0.6f * androidx.compose.ui.platform.LocalDensity.current.fontScale + 0.7f) <= width.value
    Fitted(text.uppercase(), Modifier, androidx.compose.ui.text.TextStyle(color = Ui.muted, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace, fontWeight = FontWeight.Bold, letterSpacing = 0.7.sp),
        10.sp, if (fits) 7.sp else 9.sp, if (fits) 1 else 2)
}

/** The name under a picture in a column of [width]: whole, a little smaller or on two lines where it is long ("Nunu & Willump", "Outworld Destroyer"). */
@Composable
fun NameUnder(text: String, color: Color, size: androidx.compose.ui.unit.TextUnit, width: Dp) {
    val scale = androidx.compose.ui.platform.LocalDensity.current.fontScale
    if (text.length * size.value * scale * 0.6f <= width.value) Text(text, color = color, fontSize = size, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
    else Box(Modifier.heightIn(min = 20.dp), contentAlignment = Alignment.Center) {
        Fitted(text, Modifier, androidx.compose.ui.text.TextStyle(color = color, textAlign = TextAlign.Center), size, 7.sp, if (' ' !in text || text.length * 4f * scale <= width.value) 1 else 2)
    }
}

/** [FitText]'s size: the largest step from [max] down to [min] at which the text fits its lines with no word broken. */
internal class WholeWords(val min: androidx.compose.ui.unit.TextUnit, val max: androidx.compose.ui.unit.TextUnit) : androidx.compose.foundation.text.TextAutoSize {
    override fun androidx.compose.foundation.text.modifiers.TextAutoSizeLayoutScope.getFontSize(
        constraints: androidx.compose.ui.unit.Constraints, text: androidx.compose.ui.text.AnnotatedString,
    ): androidx.compose.ui.unit.TextUnit {
        val s = text.text
        val steps = ((max.value - min.value) / 0.5f).toInt().coerceAtLeast(0)
        fun size(k: Int) = (max.value - k * 0.5f).sp
        fun fits(k: Int): Boolean {
            val r = performLayout(constraints, text, size(k))
            if (r.hasVisualOverflow) return false
            // A line may only end between words (a space) or after a hyphen or slash, never inside a word.
            for (i in 0 until r.lineCount - 1) {
                val e = r.getLineEnd(i)
                if (e in 1 until s.length && !s[e - 1].isWhitespace() && !s[e].isWhitespace() && s[e - 1] != '-' && s[e - 1] != '/') return false
            }
            return true
        }
        if (fits(0)) return max
        var lo = 1; var hi = steps
        while (lo < hi) { val mid = (lo + hi) / 2; if (fits(mid)) hi = mid else lo = mid + 1 }
        return size(lo)
    }
    override fun equals(other: Any?) = other is WholeWords && other.min == min && other.max == max
    override fun hashCode() = min.hashCode() * 31 + max.hashCode()
}

/** A headline tile; [go] opens the page of the team or player named in the value, [subGo] the one named under it. */
class Tile(val label: String, val value: String, val sub: String? = null, val color: Color = Ui.text, val go: Screen? = null, val subGo: Screen? = null)

/** A value of several words that is too long for one line of a tile stands on two ("Studio & content house"). */
internal val Tile.lines get() = if (value.length > 14 && ' ' in value) 2 else 1

/** Headline numbers in tiles (the web version's stat strip). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Tiles(tiles: List<Tile>, perRow: Int = 0) = androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
    // Three a row on phones, more when the screen is wide.
    if (arena) {
        StudioMetrics(tiles, perRow)
        return@BoxWithConstraints
    }
    val n = if (perRow > 0) perRow else if (maxWidth >= 840.dp) minOf(6, tiles.size.coerceAtLeast(1)) else if (maxWidth >= 600.dp) 4 else 3
    Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
        for (row in evenRows(tiles, n)) Row(Modifier.fillMaxWidth().height(androidx.compose.foundation.layout.IntrinsicSize.Min)) {
            for (t in row) Column(
                Modifier.weight(1f).fillMaxHeight().padding(4.dp).background(Ui.card, RoundedCornerShape(14.dp)).border(1.dp, Ui.line.copy(alpha = 0.7f), RoundedCornerShape(14.dp)).padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                FitText(t.label.uppercase(), Ui.muted, 9.sp, min = 6.5.sp, weight = FontWeight.Bold, spacing = 0.4.sp)
                FitText(t.value, t.color, 18.sp, weight = FontWeight.Bold, lines = t.lines,
                    decoration = if (t.go != null) androidx.compose.ui.text.style.TextDecoration.Underline else null,
                    modifier = Modifier.padding(top = 2.dp).then(if (t.go != null) Modifier.clickable { Links.go?.invoke(t.go) } else Modifier))
                if (t.sub != null) {
                    if (t.subGo != null) Text(t.sub, color = Ui.text, fontSize = 10.sp, lineHeight = 13.sp, maxLines = 8, overflow = TextOverflow.Ellipsis, modifier = Modifier.clickable { Links.go?.invoke(t.subGo) })
                    else LinkedText(t.sub, color = Ui.muted, size = 10.sp, maxLines = 8)
                }
            }
        }
    }
}

/** [all] in rows of at most [n], as even as they come (ten in threes: 3, 3, 2 and 2), so nothing stands alone in the last row. */
internal fun <T> evenRows(all: List<T>, n: Int): List<List<T>> {
    if (all.isEmpty()) return emptyList()
    val rows = (all.size + n - 1) / n
    var at = 0
    return List(rows) { r -> all.subList(at, at + all.size / rows + (if (r < all.size % rows) 1 else 0)).also { at += it.size } }
}

@Composable
fun Tag(text: String, color: Color = Ui.card2, fg: Color = Ui.text) =
    Text(text, color = fg, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.3.sp, maxLines = 1, modifier = Modifier.padding(end = 5.dp).background(color, RoundedCornerShape(5.dp)).padding(horizontal = 6.dp, vertical = 2.dp))

/** The games' label colours: white on them is easy to read (4 : 1 or more). */
private val TITLE_COLORS = mapOf("mlbb" to Color(0xFF3B6FD8), "wildrift" to Color(0xFF148585), "hok" to Color(0xFFA87614), "lol" to Color(0xFF197DA3), "dota2" to Color(0xFFB03A2E), "valorant" to Color(0xFFD43D50), "cs2" to Color(0xFFBF6A12))

@Composable
fun TitleTag(id: String) = Tag(Catalogue.get(id).short, TITLE_COLORS[id] ?: Ui.card2, Color.White)

/** A small select: shows the current choice; tap to pick another. */
@Composable
fun Select(label: String, options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    var open by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    Box(Modifier.padding(end = 6.dp, bottom = 6.dp)) {
        Row(Modifier.clip(if (arena) Ui.shape else RoundedCornerShape(10.dp)).background(if (arena) Ui.card else Ui.card2).border(1.dp, Ui.line, if (arena) Ui.shape else RoundedCornerShape(10.dp)).clickable { open = true }.padding(start = 12.dp, end = 8.dp, top = 7.dp, bottom = 7.dp), verticalAlignment = Alignment.CenterVertically) {
            if (label.isNotEmpty()) Text("$label  ", color = Ui.muted, fontSize = 12.sp)
            Text(options.getOrElse(selected) { "—" }, color = Ui.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Rounded.KeyboardArrowDown, null, tint = Ui.muted, modifier = Modifier.padding(start = 2.dp).size(16.dp))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, containerColor = Ui.card2) {
            options.forEachIndexed { i, o -> DropdownMenuItem(text = { Text(o, fontWeight = if (i == selected) FontWeight.Bold else FontWeight.Normal) }, onClick = { open = false; onSelect(i) }) }
        }
    }
}

/** An anchored, focusable menu keeps search fields out of a second dialog layout.
 * Bound the width, and let the menu scroll when the keyboard reduces the window. */
@Composable
internal fun SearchMenu(title: String, close: () -> Unit, extra: @Composable () -> Unit = {},
                        body: @Composable () -> Unit) {
    DropdownMenu(expanded = true, onDismissRequest = close, containerColor = Ui.card2,
        modifier = Modifier.width(340.dp)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, color = Ui.text, fontSize = 16.sp, modifier = Modifier.weight(1f))
                extra()
                androidx.compose.material3.TextButton(onClick = close) { Text("Close", color = Ui.accent) }
            }
            body()
        }
    }
}

/**
 * A select for long lists (nations, competitions): looks like [Select]; from [searchFrom] choices on it opens a list
 * with a search box (the first choice, e.g. "None", always stays at the top) instead of a dropdown menu.
 */
@Composable
fun SearchSelect(label: String, options: List<String>, selected: Int, searchFrom: Int = 16, onSelect: (Int) -> Unit) {
    if (options.size < searchFrom) { Select(label, options, selected, onSelect); return }
    var open by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    Box(Modifier.padding(end = 6.dp, bottom = 6.dp)) {
        Row(Modifier.clip(if (arena) Ui.shape else RoundedCornerShape(10.dp)).background(if (arena) Ui.card else Ui.card2).border(1.dp, Ui.line, if (arena) Ui.shape else RoundedCornerShape(10.dp)).clickable { open = true }.padding(start = 12.dp, end = 8.dp, top = 7.dp, bottom = 7.dp), verticalAlignment = Alignment.CenterVertically) {
            if (label.isNotEmpty()) Text("$label  ", color = Ui.muted, fontSize = 12.sp)
            Text(options.getOrElse(selected) { "—" }, color = Ui.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 220.dp))
            androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Rounded.KeyboardArrowDown, null, tint = Ui.muted, modifier = Modifier.padding(start = 2.dp).size(16.dp))
        }
        if (open) {
            var q by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
            SearchMenu(label, { open = false }) {
                androidx.compose.material3.OutlinedTextField(q, { q = it }, singleLine = true,
                    placeholder = { Text("Search") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                val needle = q.trim()
                val shown = options.indices.filter { it == 0 || needle.isEmpty() || options[it].contains(needle, ignoreCase = true) }
                for (i in shown.take(400)) Text(options[i], color = if (i == selected) Ui.accent else Ui.text, fontSize = 14.sp,
                    fontWeight = if (i == selected) FontWeight.Bold else FontWeight.Normal, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth().clickable { open = false; q = ""; onSelect(i) }.padding(vertical = 8.dp))
                if (shown.size == 1 && needle.isNotEmpty()) Text("Nothing matches “$needle”.", color = Ui.muted, fontSize = 12.sp, modifier = Modifier.padding(vertical = 8.dp))
            }
        }
    }
}

/** Country flag emoji from a two-letter code (blank when unknown). */
/** A player's flags for lists and tables: the first two nationalities, then "+n" for more. */
fun natFlags(p: dev.uem.em.model.Player): String { val n = p.nats(); return n.take(2).joinToString("") { flag(it) } + if (n.size > 2) "+${n.size - 2}" else "" }

fun flag(cc: String): String {
    val c = when (cc.uppercase()) { "UK" -> "GB"; else -> cc.uppercase() }
    if (c.length != 2 || !c.all { it in 'A'..'Z' }) return ""
    return String(Character.toChars(0x1F1E6 + (c[0] - 'A'))) + String(Character.toChars(0x1F1E6 + (c[1] - 'A')))
}

/** [to]: what the name in the legend opens (a player of a comparison). */
class Series(val name: String, val color: Color, val points: List<Pair<Float, Float>>, val to: Screen? = null)

/** A simple line chart with grid lines and labelled axes. */
@Composable
fun LineChart(series: List<Series>, yMin: Float, yMax: Float, xLabel: (Float) -> String = { "%.0f".format(it) }, height: Dp = 180.dp) {
    val all = series.flatMap { it.points }
    if (all.isEmpty()) { Note("No data yet."); return }
    val x0 = all.minOf { it.first }
    val x1 = all.maxOf { it.first }.let { if (it == x0) x0 + 1 else it }
    Column {
        Row {
            Column(Modifier.width(28.dp).height(height), verticalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceBetween) {
                for (k in 4 downTo 0) Text("%.0f".format(yMin + (yMax - yMin) * k / 4), color = Ui.muted, fontSize = 9.sp)
            }
            Canvas(Modifier.weight(1f).height(height)) {
                val W = size.width
                val H = size.height
                for (k in 0..4) { val y = H * k / 4; drawLine(Ui.line, Offset(0f, y), Offset(W, y), 1f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))) }
                for (s in series) {
                    if (s.points.isEmpty()) continue
                    val path = Path()
                    s.points.forEachIndexed { i, (x, y) ->
                        val px = (x - x0) / (x1 - x0) * W
                        val py = H - (y - yMin) / (yMax - yMin) * H
                        if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                    }
                    drawPath(path, s.color, style = Stroke(4f))
                    for ((x, y) in s.points) drawCircle(s.color, 5f, Offset((x - x0) / (x1 - x0) * W, H - (y - yMin) / (yMax - yMin) * H))
                }
            }
        }
        Row(Modifier.padding(start = 28.dp)) {
            Text(xLabel(x0), color = Ui.muted, fontSize = 9.sp, modifier = Modifier.weight(1f))
            Text(xLabel(x1), color = Ui.muted, fontSize = 9.sp)
        }
        if (series.size > 1) Row { for (s in series) { Text("■ ", color = s.color, fontSize = 11.sp); LinkName(s.name, s.to, Ui.muted, 11.sp, null, 1, Modifier.padding(end = 10.dp)) } }
    }
}

/** A sortable column: `key` gives the sort value (null sorts last), `cell` draws it. */
class SCol<T>(val title: String, val width: Dp, val alignEnd: Boolean = true, val key: ((T) -> Double?)? = null, val cell: @Composable (T) -> Unit)

/** A table whose column titles sort it (tap again to reverse); scrolls sideways when wide. */
@Composable
fun <T> SortTable(rows: List<T>, cols: List<SCol<T>>, initialSort: Int = -1, limit: Int = 400, onRow: ((T) -> Unit)? = null, highlight: (T) -> Boolean = { false }, initialDesc: Boolean = true) {
    var sort by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(initialSort) }
    var desc by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(initialDesc) }
    // (The values are a key of their own: the rows can be the same objects a week later, with other numbers.)
    val values = cols.getOrNull(sort)?.key?.let { k -> rows.map { k(it) } }
    val sorted = remember(rows, sort, desc, values) {
        if (values == null) rows else {
            val (has, none) = rows.indices.partition { values[it] != null }
            ((if (desc) has.sortedByDescending { values[it]!! } else has.sortedBy { values[it]!! }) + none).map { rows[it] }
        }
    }
    val fit = rememberFitWidths(cols.size)
    if (arena) {
        val scroll = rememberScrollState()
        Column {
            StudioSortedRow(scroll, fit, cols, -1) { i ->
                GridLabel(cols[i].title, i == sort, desc, cols[i].key?.let {
                    { if (sort == i) desc = !desc else { sort = i; desc = true } }
                })
            }
            sorted.take(limit).forEachIndexed { i, row ->
                StudioSortedRow(scroll, fit, cols, i, highlight(row), onRow?.let { action -> { action(row) } }) { col ->
                    cols[col].cell(row)
                }
            }
            if (sorted.size > limit) Muted("… and ${sorted.size - limit} more", 11)
        }
        return
    }
    Box(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
        Column {
            Row(Modifier.background(Ui.card2, RoundedCornerShape(8.dp)).padding(vertical = 6.dp)) {
                cols.forEachIndexed { i, c ->
                    Box(Modifier.width(fit.width(i, c.width)).let { m -> if (c.key != null) m.clickable { if (sort == i) desc = !desc else { sort = i; desc = true } } else m }.padding(horizontal = 4.dp), contentAlignment = if (c.alignEnd) Alignment.CenterEnd else Alignment.CenterStart) {
                        Text(
                            c.title.uppercase() + if (i == sort) (if (desc) " ▾" else " ▴") else "", color = if (i == sort) Ui.accent else Ui.muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.4.sp, maxLines = 1, softWrap = false,
                            textAlign = if (c.alignEnd) TextAlign.End else TextAlign.Start, modifier = Modifier.fitReport(fit, i),
                        )
                    }
                }
            }
            for ((index, r) in sorted.take(limit).withIndex()) {
                Row(
                    Modifier.background(if (highlight(r)) Ui.rowHi else if (arena && index % 2 == 1) Ui.card2.copy(alpha = 0.48f) else Color.Transparent, if (arena) RoundedCornerShape(2.dp) else RoundedCornerShape(8.dp)).let { if (onRow != null) it.clickable { onRow(r) } else it }.padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    cols.forEachIndexed { i, c -> Box(Modifier.width(fit.width(i, c.width)).padding(horizontal = 4.dp), contentAlignment = if (c.alignEnd) Alignment.CenterEnd else Alignment.CenterStart) { Box(Modifier.fitReport(fit, i)) { c.cell(r) } } }
                }
                Box(Modifier.height(0.5.dp).width(fit.total(cols.map { it.width })).background(Ui.line.copy(alpha = 0.5f)))
            }
            if (sorted.size > limit) Muted("… and ${sorted.size - limit} more", 11)
        }
    }
}

/**
 * Who chose what before a MOBA game: in LoL / Dota 2 the chooser takes a side or the pick order
 * and the other team gets the other choice; elsewhere the chooser takes a side (blue picks first).
 */
internal fun selectionText(t: dev.uem.em.titles.TitleDef, names: List<String>, chooser: Int, choice: Int, byLoser: Boolean, blue: Int, firstPick: Int): String {
    val sides = if (t.id == "dota2") "Radiant" to "Dire" else "Blue" to "Red"
    val other = 1 - chooser
    val how = if (byLoser) "lost the previous game" else "won the coin toss"
    fun side(team: Int) = if (team == blue) sides.first else sides.second
    fun order(team: Int) = if (firstPick < 0) "the other choice" else if (team == firstPick) "first pick" else "second pick"
    return if (choice == dev.uem.em.sim.LiveSeries.BLIND_PICK) "${names[chooser]} ($how) chose the ${side(chooser)} side; both teams pick blind"
    else if (t.id in dev.uem.em.sim.LiveSeries.SPLIT_SELECTION) {
        if (choice == 0) "${names[chooser]} ($how) chose the ${side(chooser)} side; ${names[other]} then took ${order(other)}"
        else "${names[chooser]} ($how) chose ${order(chooser)}; ${names[other]} then took the ${side(other)} side"
    } else "${names[chooser]} ($how) chose the ${side(chooser)} side (${order(chooser)})"
}

/** Sort state and shared sideways scroll of a [lazySortTable] or a [longTable]; kept when you come back to the page. */
class TableState(sort: Int, desc: Boolean, scroll: Int = 0) {
    var sort by mutableStateOf(sort)
    var desc by mutableStateOf(desc)
    val scroll = androidx.compose.foundation.ScrollState(scroll)
    /** Column widths fitted to the rows seen so far (see FitWidths). */
    var fit: FitWidths = FitWidths(0)
    private var cacheKey: Any? = null
    private var cache: List<Any?> = emptyList()

    /** A tap on a title: sort by it, again to reverse. */
    fun by(column: Int) { if (sort == column) desc = !desc else { sort = column; desc = true } }

    /** [rows] in the chosen order, worked out again only for another list or order. */
    @Suppress("UNCHECKED_CAST")
    internal fun <T> sorted(rows: List<T>, cols: List<SCol<T>>): List<T> {
        if (fit.size != cols.size) fit = FitWidths(cols.size)
        val ck = Triple(System.identityHashCode(rows), sort, desc)
        if (cacheKey != ck) {
            val k = cols.getOrNull(sort)?.key
            cache = if (k == null) rows else {
                val withVal = rows.map { it to k(it) }
                val (has, none) = withVal.partition { it.second != null }
                (if (desc) has.sortedByDescending { it.second!! } else has.sortedBy { it.second!! }).map { it.first } + none.map { it.first }
            }
            cacheKey = ck
        }
        return cache as List<T>
    }

    private var keyed: List<Any?>? = null
    private var keys: List<String> = emptyList()

    /** A key for every row of [sorted]: rows alike (two equal lines of a ledger) get one each too, the list stops with an error otherwise. */
    internal fun <T> keys(sorted: List<T>, key: (T) -> Any): List<String> {
        if (keyed !== sorted || keys.size != sorted.size) {
            val seen = HashSet<String>(sorted.size * 2)
            keys = sorted.map { r -> val k = "${key(r)}"; var name = k; var n = 2; while (!seen.add(name)) name = "$k#${n++}"; name }
            keyed = sorted
        }
        return keys
    }

    companion object {
        internal val saver = androidx.compose.runtime.saveable.listSaver<TableState, Int>({ listOf(it.sort, if (it.desc) 1 else 0, it.scroll.value) }, { TableState(it[0], it[1] == 1, it[2]) })
    }
}

@Composable
fun rememberTableState(sort: Int = -1, desc: Boolean = true) = androidx.compose.runtime.saveable.rememberSaveable(saver = TableState.saver) { TableState(sort, desc) }

/**
 * A sortable table inside a LazyColumn: only the rows on screen are composed (big lists stay
 * smooth); every row scrolls sideways together with the header.
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
fun <T> androidx.compose.foundation.lazy.LazyListScope.lazySortTable(state: TableState, rows: List<T>, cols: List<SCol<T>>, key: ((T) -> Any)? = null, onRow: ((T) -> Unit)? = null, highlight: (T) -> Boolean = { false }) {
    val sorted = state.sorted(rows, cols)
    if (arena) stickyHeader(key = "table-header") { TableTitles(state, cols) } else item(key = "table-header") { TableTitles(state, cols) }
    val keys = key?.let { state.keys(sorted, it) }
    items(sorted.size, key = keys?.let { k -> { i -> k[i] } }) { i -> TableLine(state, sorted[i], cols, onRow, highlight, i) }
}

/** The titles of a table whose rows are items of the page's list ([inCard]: inside a card's edges). */
@Composable
internal fun <T> TableTitles(state: TableState, cols: List<SCol<T>>, inCard: Boolean = false) {
    if (arena) {
        StudioSortedRow(state.scroll, state.fit, cols, -1) { i -> GridLabel(cols[i].title, i == state.sort, state.desc, cols[i].key?.let { { state.by(i) } }) }
        return
    }
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(if (inCard) 8.dp else 0.dp)).background(Ui.card2).horizontalScroll(state.scroll).padding(horizontal = if (inCard) 0.dp else 8.dp, vertical = if (inCard) 6.dp else 8.dp)) {
        cols.forEachIndexed { i, c ->
            Box(Modifier.width(state.fit.width(i, c.width)).let { m -> if (c.key != null) m.clickable { state.by(i) } else m }.padding(horizontal = 4.dp), contentAlignment = if (c.alignEnd) Alignment.CenterEnd else Alignment.CenterStart) {
                Text(
                    c.title.uppercase() + if (i == state.sort) (if (state.desc) " ▾" else " ▴") else "", color = if (i == state.sort) Ui.accent else Ui.muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.4.sp, maxLines = 1, softWrap = false,
                    textAlign = if (c.alignEnd) TextAlign.End else TextAlign.Start, modifier = Modifier.fitReport(state.fit, i),
                )
            }
        }
    }
}

/** One row of such a table. */
@Composable
internal fun <T> TableLine(state: TableState, r: T, cols: List<SCol<T>>, onRow: ((T) -> Unit)?, highlight: (T) -> Boolean, index: Int, inCard: Boolean = false) {
    if (arena) {
        StudioSortedRow(state.scroll, state.fit, cols, index, highlight(r), onRow?.let { action -> { action(r) } }) { i -> cols[i].cell(r) }
        return
    }
    Column {
        Row(
            Modifier.fillMaxWidth().background(if (highlight(r)) Ui.rowHi else Color.Transparent).let { if (onRow != null) it.clickable { onRow(r) } else it }.horizontalScroll(state.scroll).padding(horizontal = if (inCard) 0.dp else 8.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            cols.forEachIndexed { i, c -> Box(Modifier.width(state.fit.width(i, c.width)).padding(horizontal = 4.dp), contentAlignment = if (c.alignEnd) Alignment.CenterEnd else Alignment.CenterStart) { Box(Modifier.fitReport(state.fit, i)) { c.cell(r) } } }
        }
        HorizontalDivider(color = Ui.line.copy(alpha = 0.45f), thickness = 0.5.dp)
    }
}
