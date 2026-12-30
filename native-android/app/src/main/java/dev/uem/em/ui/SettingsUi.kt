package dev.uem.em.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.uem.em.core.Dates
import dev.uem.em.model.World
import dev.uem.em.titles.Catalogue

/** The settings by subject (one page of eighteen cards until 30 Dec 2026). */
internal val SETTINGS_TABS = listOf("Playing", "Your job", "Look", "Saves", "Tools")

/**
 * Settings: how the world is simulated and what stops it, the job and what the staff do for you, theme and pictures, what is saved, and tools
 * (performance log, database editor).
 */
@Composable
fun SettingsScreen(vm: GameVm, w: World) {
    var tab by rememberSaveable { mutableIntStateOf(UiDefaults.start(SETTINGS_TABS)) }
    Workspace(vm, "Settings", SETTINGS_TABS[tab], listOf(Screen.More), .36f, summary = {
        item(key = "tabs") { Tabs(SETTINGS_TABS, tab) { tab = it } }
    }) {
        when (tab) {
            0 -> playing(vm, w)
            1 -> job(vm, w)
            2 -> look(vm, w)
            3 -> saves(vm, w)
            else -> tools(vm, w)
        }
        item(key = "end") { Gap(16) }
    }
}

private fun LazyListScope.playing(vm: GameVm, w: World) {
    item {
        Card("Simulation detail") {
            Instructions("How much of the world is played out in full. Your own and followed teams, world championships, international events and league finals always are.")
            Gap(4)
            val modes = listOf("full", "balanced", "fast")
            Tabs(listOf("Full", "Balanced", "Fast"), modes.indexOf(w.simDetail).coerceAtLeast(0)) { w.simDetail = modes[it]; vm.edit() }
            Instructions(when (w.simDetail) {
                "full" -> "Full: every match in the world on the full match engines, Nations Cup qualifiers included. The most detailed, the slowest and the warmest."
                "fast" -> "Fast: a quick model for everything else."
                else -> "Balanced: also the top leagues of the games you manage or follow; second-tier leagues, the other games' regular leagues and Nations Cup qualifiers on a quick model."
            }, 11)
            Gap(8)
            SpeedSetting(vm)
            Gap(8)
            NoticeSetting()
        }
    }
    item {
        Card("Followed teams") {
            if (w.userOrg < 0) {
                Tabs(listOf("Stop before followed teams play", "Do not stop"), if (w.stopForFollowed) 0 else 1) { w.stopForFollowed = it == 0; vm.edit() }
                Instructions("Stopping lets you watch your followed teams' matches live.", 10)
                Gap(6)
            }
            SpoilerSetting(vm, w)
        }
    }
    item {
        Card("Difficulty") {
            Tabs(listOf("Easy", "Normal", "Hard"), listOf("easy", "normal", "hard").indexOf(w.difficulty).coerceAtLeast(0)) { w.difficulty = listOf("easy", "normal", "hard")[it]; vm.edit() }
            Instructions("Easy: 25% more income and a more patient board. Hard: 15% less income and a stricter board.")
        }
    }
}

private fun LazyListScope.job(vm: GameVm, w: World) {
    item {
        Card("Manager") {
            var name by remember { mutableStateOf(w.managerName) }
            OutlinedTextField(name, { name = dev.uem.em.core.typedName(it.take(30)); w.managerName = name }, label = { Text("Your name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        }
    }
    if (w.userOrg >= 0) item {
        Card("Your job") {
            val R = dev.uem.em.mgmt.Roles
            Text(R.LABEL[w.role] ?: w.role, color = Ui.text, fontWeight = FontWeight.SemiBold)
            Muted(R.DESC[w.role] ?: "", 12)
            Gap(4)
            for ((perm, label) in R.PERM_LABEL) Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (R.can(w, perm)) "✓" else "—", color = if (R.can(w, perm)) Ui.win else Ui.muted, fontSize = 13.sp, modifier = Modifier.width(22.dp))
                Muted(label, 12)
            }
            Gap(6)
            Instructions("Change job (the club's staff take over what you no longer control):", 11)
            Tabs(listOf("Coach & GM", "Head coach", "General manager", "Sporting director", "Owner", "Commissioner"), R.IDS.indexOf(w.role).coerceAtLeast(0)) {
                w.role = R.IDS[it]
                if (!R.hasBoard(w)) w.board = null else if (w.board == null) dev.uem.em.mgmt.Career.setupBoard(w)
                vm.edit()
            }
        }
    }
    if (w.userOrg >= 0) item {
        Card("Delegation") {
            val R = dev.uem.em.mgmt.Roles
            Instructions("Hand any area you control to your staff. Areas outside your job are always run by the staff.", 11)
            Gap(4)
            for (a in R.AREAS) {
                val allowed = R.can(w, a.perm)
                val on = !allowed || R.delegated(w, a.id)
                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(a.label, color = Ui.text, fontSize = 13.sp)
                        Muted(if (!allowed) "${a.staff} (not your job) · ${a.desc}" else if (on) "${a.staff}: ${a.desc}" else "You", 11)
                    }
                    androidx.compose.material3.Switch(checked = on, enabled = allowed, onCheckedChange = { v ->
                        w.delegation[a.id] = v
                        if (a.id == "sales") w.delegateBids = v
                        if (a.id == "renewals") w.delegateRenewals = v
                        vm.edit()
                    })
                }
            }
            Instructions("On = staff handle it. When you simulate several seasons at once the staff run every area until it ends.", 10)
        }
    }
}

private fun LazyListScope.look(vm: GameVm, w: World) {
    item { AppearanceCard(vm) }
    item { WidgetCard(vm) }
    item {
        Card("Pictures") {
            Tabs(listOf("Online pictures on", "Off (badges only)"), if (Pics.online) 0 else 1) { Pics.online = it == 0; vm.setPicturesOnline(it == 0); vm.touch() }
            Instructions("Pictures load from their owners' servers, large ones as small copies through the public picture service wsrv.nl. Without a connection the game shows its own badges.")
        }
    }
    item {
        Card("Faces") {
            Tabs(FaceArt.MODE_LABELS, FaceArt.MODES.indexOf(FaceArt.mode).coerceAtLeast(0)) { vm.setFaceMode(FaceArt.MODES[it]) }
            Instructions("Players and staff without a photo get cartoon faces made on the phone with facesjs (the zengm face editor's faces), without internet: a face of their own, in their club's colours and shirt, that changes as they age. Photos, else faces (the default): real players and coaches keep their photos. Faces for all: cartoon faces instead of photos. Painted: the painted portraits of earlier versions. Tap the picture of someone without a photo on their page to change their face or bring one from the zengm face editor.", 11)
        }
    }
    item {
        Card("Pictures offline") {
            Instructions("Pictures you have seen stay on the phone (up to 400 MB). Download them all now to see them without internet:", 11)
            val mine = w.orgs.getOrNull(w.userOrg)?.teams?.map { w.teams[it].titleId }?.toSet() ?: w.followed.mapNotNull { w.teams.getOrNull(it)?.titleId }.toSet()
            Row {
                if (mine.isNotEmpty()) androidx.compose.material3.TextButton(onClick = { vm.downloadPictures(mine) }) { Text("My games", color = Ui.accent) }
                androidx.compose.material3.TextButton(onClick = { vm.downloadPictures(w.titles.toSet()) }) { Text("All seven games", color = Ui.accent) }
            }
        }
    }
    item { AiPicturesCard(vm, w) }
}

private fun LazyListScope.saves(vm: GameVm, w: World) {
    item {
        Card("Autosave") {
            val opts = listOf("advance" to "Every change and every Continue", "off" to "Off")
            Tabs(opts.map { it.second }, if (w.autosave == "off") 1 else 0) { w.autosave = opts[it].first; vm.edit() }
            Instructions("Every change you make (signings, lineups, tactics, settings, staff…) is saved a few seconds later — at most every 15 seconds, so several quick changes go in one save — and every Continue saves when it ends, whatever its length (a day, a month, to a date, seasons, infinite); long runs also save every two months (three on endless and multi-season runs) and at each season's end. The game also saves when you leave the app.")
        }
    }
    item {
        val exporter = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/zip")) { uri -> if (uri != null) vm.exportSave(uri) }
        Card("Back up this career") {
            Instructions("Exports the save and its box scores / replays as one file (with checksums) that you can keep or move to another phone; import it from the title screen. Useful before reinstalling or updating the app.", 11)
            TextButton(onClick = { exporter.launch("${w.name.replace(Regex("[^A-Za-z0-9_-]"), "_")}-S${w.season}.uemsave.zip") }) { Text("Export save…", color = Ui.accent) }
        }
    }
    item { BoxScoreSettings(vm, w) }
    item {
        Card("2D matches") {
            Instructions("No 2D replays are kept, to save storage and memory: matches are simulated exactly as before (the same engines; Simulation detail in the first tab chooses which use the full ones), but only their box scores, drafts and statistics are stored. To see a match on the 2D engine, watch it live (Watch, or a fixture's Watch live); its replay goes when you leave the result screen. Replays saved before this change go on 1 January (Save old box scores below), or now:", 11)
            TextButton(onClick = { vm.deleteAllReplays() }) { Text("Delete all stored 2D replays now", color = Ui.accent) }
        }
    }
}

private fun LazyListScope.tools(vm: GameVm, w: World) {
    item { PerfLogCard(vm) }
    item { DatabaseEditorCard(vm, w) }
    item {
        Card("Career") {
            KV("Career name", w.name)
            KV("Seed", w.seed)
            KV("Season", "${w.season} · ${Dates.format(w.day)}")
            KV("World", "${w.players.size} players · ${w.teams.count { it.active }} active teams · ${w.leagues.size} leagues")
            KV("Competitions", "${w.comps.size} (${w.comps.count { it.done }} finished)")
            KV("Transfers", "${w.transfers.size}")
            KV("Games", w.titles.joinToString { Catalogue.get(it).short })
        }
    }
}

/** The widget for the phone's home screen (widget.CareerWidget). */
@Composable
private fun WidgetCard(vm: GameVm) {
    val context = androidx.compose.ui.platform.LocalContext.current
    Card("Home screen widget") {
        Instructions("Your next match, your last result and the messages that wait, on the phone's home screen. A tap opens the match.")
        if (dev.uem.em.widget.CareerWidget.canAdd(context)) androidx.compose.material3.TextButton(onClick = {
            vm.refreshWidget(always = true)
            if (!dev.uem.em.widget.CareerWidget.add(context)) vm.toast = "Hold a free spot of the home screen and choose Widgets."
        }) { Text("Add it", color = Ui.accent) }
        else Note("Hold a free spot of the home screen and choose Widgets to add it.", 12)
    }
}
