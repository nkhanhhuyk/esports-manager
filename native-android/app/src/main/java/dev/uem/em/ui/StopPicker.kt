package dev.uem.em.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import dev.uem.em.game.StopEvent

@Composable
internal fun StopPicker(manager: Boolean, matches: Boolean, extra: Set<StopEvent>, close: () -> Unit, start: (Set<StopEvent>) -> Unit) {
    val options = StopEvent.entries.filter { when (it) {
        StopEvent.OPEN, StopEvent.CLOSE, StopEvent.PICKS -> true
        StopEvent.MATCH, StopEvent.MAJOR, StopEvent.DRAW -> matches
        StopEvent.SQUAD, StopEvent.TRIAL -> it in extra
        else -> manager
    } }
    var chosen by rememberSaveable(manager,matches) { mutableStateOf(options.filter {
        if (manager) it in listOf(StopEvent.BID,StopEvent.CONTRACT,StopEvent.INJURY,StopEvent.SQUAD,StopEvent.TRIAL) else it != StopEvent.DRAW && it != StopEvent.PICKS
    }.map { it.name }) }
    AlertDialog(onDismissRequest=close, containerColor=Ui.card,
        title={ Text("Sim until…",color=Ui.text) },
        text={ Column(Modifier.verticalScroll(rememberScrollState())) {
            Instructions("Stop at the first selected event or after one year. Unselected matches are simulated.")
            for (event in options) {
                val on = event.name in chosen
                Row(Modifier.fillMaxWidth().heightIn(min=48.dp).toggleable(on,role=Role.Checkbox) {
                    chosen = if (it) chosen + event.name else chosen - event.name
                }, verticalAlignment=Alignment.CenterVertically) {
                    Checkbox(on,null)
                    Spacer(Modifier.width(12.dp))
                    Text(event.label,color=Ui.text)
                }
            }
        } },
        confirmButton={ TextButton(enabled=chosen.isNotEmpty(),onClick={ start(chosen.map { StopEvent.valueOf(it) }.toSet()) }) { Text("Simulate") } },
        dismissButton={ TextButton(onClick=close) { Text("Cancel") } })
}
