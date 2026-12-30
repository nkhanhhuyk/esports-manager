package dev.uem.em.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.uem.em.mgmt.Spoilers
import dev.uem.em.model.Fixture
import dev.uem.em.model.World

internal const val ANOTHER = "Second match"

/**
 * The live view: one series, or two side by side where there is room (an unfolded phone, a tablet). Folded again, one is shown
 * at a time and the other stands still. Each keeps its place in the game when the screen changes.
 */
@Composable
fun LiveStage(vm: GameVm, w: World) {
    val first = vm.live ?: return
    val second = vm.beside
    val kept = rememberSaveableStateHolder()
    var choosing by remember { mutableStateOf(false) }
    var shown by rememberSaveable { mutableStateOf(0) }
    // Movable: what a match remembers is found again wherever it stands, side by side, alone or behind a tab. (Anywhere else the keys of
    // rememberSaveable belong to the place on the screen, and the game would start again when the phone is folded.)
    val screens = remember(vm, w) { HashMap<Int, @Composable (LiveMatch, (() -> Unit)?) -> Unit>() }
    @Composable fun match(m: LiveMatch, another: (() -> Unit)? = null) =
        screens.getOrPut(m.f.id) { movableContentOf { x: LiveMatch, more: (() -> Unit)? -> kept.SaveableStateProvider("live ${x.f.id}") { LiveScreen(vm, w, x, more) } } }(m, another)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val room = maxWidth >= 600.dp && maxHeight >= 480.dp
        when {
            second == null -> match(first, if (room && first.stage != "result") ({ choosing = true }) else null)
            room -> Row(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f).fillMaxHeight().testTag("live:left")) { match(first) }
                Box(Modifier.fillMaxHeight().width(1.dp).background(Ui.muted))
                Box(Modifier.weight(1f).fillMaxHeight().testTag("live:right")) { match(second) }
            }
            else -> Column(Modifier.fillMaxSize()) {
                val both = listOf(first, second)
                Tabs(both.map { m -> m.series.teams.joinToString(" – ") { it.short } }, shown) { shown = it }
                Box(Modifier.weight(1f)) { match(both[shown.coerceIn(0, 1)]) }
            }
        }
        if (choosing && second == null) SecondMatch(vm, w, first) { choosing = false }
    }
}

/** Matches of today and tomorrow that can run beside the one on the screen. */
@Composable
private fun SecondMatch(vm: GameVm, w: World, first: LiveMatch, close: () -> Unit) {
    val list = remember(first, vm.version) {
        val busy = setOf(first.f.a, first.f.b)
        w.fixtures.filter { !it.done && it.day <= w.day + 1 && it.a >= 0 && it.b >= 0 && it.a !in busy && it.b !in busy && !Spoilers.tells(w, it) }
            .sortedWith(compareByDescending<Fixture> { w.unfinished(it.id) != null }.thenByDescending { watchWeight(w, it) }).take(60)
    }
    AlertDialog(onDismissRequest = close, containerColor = Ui.card2,
        title = { Text("A second match", color = Ui.text) },
        text = {
            if (list.isEmpty()) Note("Nobody else plays today or tomorrow.")
            else LazyColumn(Modifier.fillMaxWidth().heightIn(max = 460.dp)) {
                items(list, key = { it.id }) { f ->
                    val c = w.comps[f.compId]
                    Row(Modifier.fillMaxWidth().testTag("beside:${f.id}").clickable { close(); vm.startBeside(f.id) }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        TitleTag(f.titleId); HGap(8)
                        Column(Modifier.weight(1f)) {
                            Text("${w.teams[f.a].name} – ${w.teams[f.b].name}", color = Ui.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            Muted("${c.short.ifBlank { c.name }} · best of ${f.bestOf} · ${if (f.day <= w.day) "today" else "tomorrow"}" + (w.unfinished(f.id)?.let { s -> " · goes on after ${count(s.games.size, "game")}" } ?: ""), 11)
                        }
                        if (w.isMine(f.a) || w.isMine(f.b)) Text("Play", color = Ui.accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = close) { Text("Close", color = Ui.accent) } })
}
