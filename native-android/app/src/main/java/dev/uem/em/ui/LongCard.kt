package dev.uem.em.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * A card of many rows whose rows are single items of the page's list, so that only the rows on screen exist.
 *
 * As one item, a card of 243 rows was built in full before the page showed anything, and again each time it came back into
 * view, with the list jumping meanwhile (the owner, 23 Dec 2026: "take a while to show up and when i scroll it lags
 * sometimes and goes straight to the bottom or the top of the page"). Use it for any list that can pass about thirty rows.
 *
 * [id] names the card in its page; [key] gives each row a name of its own that stays when the order changes.
 */
internal fun LazyListScope.longCard(id: String, title: String, rows: Int, key: (Int) -> Any, right: (@Composable () -> Unit)? = null, head: (@Composable () -> Unit)? = null, row: @Composable (Int) -> Unit) {
    item(key = "$id-top", contentType = "card-top") { CardTop(title, right, rows == 0, head) }
    items(rows, key = { "$id-${key(it)}" }, contentType = { "$id-row" }) { i -> CardPart(i == rows - 1) { row(i) } }
}

/**
 * A [SortTable] in a card whose rows are single items of the page's list (see [longCard]): its titles sort it, all rows
 * scroll sideways together. [state] is the page's ([rememberTableState]); [rows] is the same list until its rows change.
 * [head] stands above the titles, also while there is no row.
 */
internal fun <T> LazyListScope.longTable(id: String, title: String, state: TableState, rows: List<T>, cols: List<SCol<T>>, key: (T) -> Any, right: (@Composable () -> Unit)? = null,
                                         onRow: ((T) -> Unit)? = null, highlight: (T) -> Boolean = { false }, head: (@Composable () -> Unit)? = null) {
    val sorted = state.sorted(rows, cols)
    val keys = state.keys(sorted, key)
    longCard(id, title, sorted.size, { keys[it] }, right, { head?.invoke(); if (sorted.isNotEmpty()) TableTitles(state, cols, inCard = true) }) { i ->
        TableLine(state, sorted[i], cols, onRow, highlight, i, inCard = true)
    }
}

private val top = RoundedCornerShape(topStart = Ui.radius, topEnd = Ui.radius)
private val bottom = RoundedCornerShape(bottomStart = Ui.radius, bottomEnd = Ui.radius)
private val side = if (arena) 10.dp else 12.dp

@Composable
private fun CardTop(title: String, right: (@Composable () -> Unit)?, alone: Boolean, head: (@Composable () -> Unit)?) =
    Column(Modifier.fillMaxWidth().padding(start = side, end = side, top = 5.dp, bottom = if (alone) 5.dp else 0.dp).clip(if (alone) Ui.shape else top).background(Ui.card).edges()) {
        Row(Modifier.fillMaxWidth().background(if (arena) Ui.card2 else Ui.card).padding(horizontal = 14.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
            if (!arena) { Box(Modifier.size(width = 3.dp, height = 15.dp).background(Ui.accent, RoundedCornerShape(2.dp))); HGap(8) }
            LinkedText(title, Ui.text, if (arena) 16.sp else 15.sp, if (arena) FontWeight.ExtraBold else FontWeight.SemiBold, maxLines = 2, modifier = Modifier.weight(1f))
            right?.invoke()
        }
        if (head != null) Column(Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = if (arena) 10.dp else 0.dp, bottom = 4.dp)) { head() }
    }

@Composable
private fun CardPart(last: Boolean, content: @Composable () -> Unit) =
    Box(Modifier.fillMaxWidth().padding(start = side, end = side, bottom = if (last) 5.dp else 0.dp).then(if (last) Modifier.clip(bottom) else Modifier).background(Ui.card).edges()
        .padding(start = 14.dp, end = 14.dp, bottom = if (last) 8.dp else 0.dp)) { content() }

/** The hairline down both sides that the Original edition's cards have. */
@Composable
private fun Modifier.edges(): Modifier {
    if (arena) return this
    val line = Ui.line.copy(alpha = 0.7f)
    return drawBehind {
        drawLine(line, Offset(0f, 0f), Offset(0f, size.height), 1.dp.toPx())
        drawLine(line, Offset(size.width, 0f), Offset(size.width, size.height), 1.dp.toPx())
    }
}
