package dev.uem.em.ui

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import dev.uem.em.PerfLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * Settings → Performance log: recording on or off, the summary of what was recorded, sharing the summary or saving the
 * whole log as a CSV file, and the fifteen-minute test that measures heat and lag on the player's own phone
 * (docs/DEVICE_PROFILING.md).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PerfLogCard(vm: GameVm) {
    val ctx = LocalContext.current
    var on by remember { mutableStateOf(PerfLog.on) }
    var summary by remember { mutableStateOf("…") }
    var refresh by remember { mutableIntStateOf(0) }
    // The summary reads the log file (off the main thread), again every ten seconds while recording.
    LaunchedEffect(on, refresh) {
        while (true) {
            summary = withContext(Dispatchers.IO) { PerfLog.summary() }
            if (!on) break
            delay(10_000)
        }
    }
    val saver = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("text/csv")) { uri -> if (uri != null) vm.exportPerfLog(uri) }
    Card("Performance log") {
        Instructions("For reporting heat or lag from your phone. While recording, the game notes how long each simulated day takes and the rest after it, the phone's thermal status and throttling forecast, the battery temperature, processor and memory use, and how smoothly the screen draws. It changes nothing in the game, and the log stays on the phone until you share it.", 11)
        Gap(6)
        Tabs(listOf("Off", "Recording"), if (on) 1 else 0) { on = it == 1; PerfLog.setOn(ctx, on) }
        Gap(6)
        Muted(summary, 11)
        FlowRow(Modifier.fillMaxWidth()) {
            TextButton(onClick = { share(ctx, summary) }) { Text("Share summary", color = Ui.accent) }
            TextButton(onClick = { saver.launch("esports-manager-performance-${java.time.LocalDate.now()}.csv") }) { Text("Save as file…", color = Ui.accent) }
            TextButton(onClick = { PerfLog.clear(ctx); refresh++ }) { Text("Clear", color = Ui.muted) }
        }
        Instructions("The 15-minute test: charge to at least half and unplug; close other apps; leave Simulation speed on Auto; switch Recording on. In a career, simulate a few months (Sim to a date) for 10 minutes with the screen on, opening a few screens while it runs, then 3 more minutes with the screen off. Stop, then Share summary or Save as file and send it. Running it again on Full speed shows the difference.", 10)
    }
}

private fun share(ctx: Context, text: String) {
    runCatching {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Esports Manager performance log")
            putExtra(Intent.EXTRA_TEXT, text)
        }
        ctx.startActivity(Intent.createChooser(send, "Share the performance summary").apply { if (ctx !is android.app.Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) })
    }
}
