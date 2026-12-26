package dev.uem.v3

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import java.util.Locale

internal fun Match.lineup(w: Universe): List<Player> = (0..1).flatMap { side ->
    val f = score.fixture
    val team = w.players(f.club(side), f.game)
    (if (side == 0) score.planA else score.planB).slots.take(6).map { team[it] }
}

@Composable
fun Replay(vm: Manager, s: Session, m: Match) {
    if (m.scenes.isNotEmpty()) {
        Broadcast(vm,s,m,requireNotNull(vm.book))
        return
    }
    val f = m.score.fixture
    val players = remember(m) { m.lineup(s.world) }
    val last = m.beats.lastIndex
    var cursor by rememberSaveable { mutableIntStateOf(0) }
    var playing by rememberSaveable { mutableStateOf(false) }
    var speed by rememberSaveable { mutableIntStateOf(1) }
    val beat = m.beats[cursor]
    val tide = f.game == Sport.TIDE
    val zone = if (tide) listOf("Top", "Mid", "Bot", "River")[beat.zone] else "Site " + if (beat.zone == 0) "A" else "B"
    val stamp = String.format(Locale.ROOT, "%02d:%02d", beat.time / 60, beat.time % 60)
    BackHandler { vm.match = null }
    LaunchedEffect(playing, speed, vm.player, vm.club) {
        if (vm.player == null && vm.club == null && playing) {
            while (cursor < last) { delay(1150L / speed); cursor++ }
            playing = false
        }
    }
    Column(Modifier.fillMaxSize().testTag("playback")) {
        Row(Modifier.fillMaxWidth().background(ink.surface).padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically) {
            TextButton({ vm.match = null }, Modifier.testTag("close-replay")) { Text("‹ Back") }
            Heading(if (tide) "Sundertide" else "Breachwire", 17, modifier = Modifier.weight(1f))
            Small("REPLAY    /    ${f.year}    W${f.week + 1}   ")
        }
        val config = androidx.compose.ui.platform.LocalConfiguration.current
        val shortWide = config.screenHeightDp < 540 && config.screenWidthDp >= 660
        @Composable fun Controls() {
            Column(Modifier.clip(cut).background(ink.surface).padding(horizontal = 9.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Strong(players[beat.actor].handle, Modifier.clickable { vm.player = players[beat.actor] }
                        .padding(6.dp, 10.dp), ink.primary)
                    Small(beat.action.text, Modifier.weight(1f))
                    if (beat.victim >= 0) Strong(players[beat.victim].handle, Modifier.clickable {
                        vm.player = players[beat.victim]
                    }.padding(6.dp, 10.dp))
                }
                Slider(cursor.toFloat(), { playing = false; cursor = it.toInt() },
                    valueRange = 0f..last.toFloat(), modifier = Modifier.testTag("timeline"))
                Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), Arrangement.SpaceEvenly,
                    Alignment.CenterVertically) {
                    TextButton({ playing = false; cursor-- }, enabled = cursor > 0) { Text("Prev") }
                    ActionButton(if (playing) "Pause" else if (cursor == last) "Restart" else "Play",
                        Modifier.testTag("play")) {
                        if (cursor == last) cursor = 0
                        playing = !playing
                    }
                    TextButton({ playing = false; cursor++ }, Modifier.testTag("step"), enabled = cursor < last) {
                        Text("Next")
                    }
                    TextButton({ speed = if (speed == 4) 1 else speed * 2 }) { Text("$speed×") }
                    TextButton({ playing = false; cursor = last }, Modifier.testTag("end")) { Text("End") }
                }
            }
            if (cursor == last) Panel("Winner", if (tide) "Heart destroyed" else "Rounds won") {
                ClubLink(vm, s.world.club(m.score.winner), Modifier.fillMaxWidth().testTag("winner"), true)
            }
            Small("Tactical replay   /   Positions illustrate the current event.")
        }
        Split({
            Row(Modifier.clip(cut).background(ink.surface).padding(5.dp),
                verticalAlignment = Alignment.CenterVertically) {
                ClubLink(vm, s.world.club(f.home), Modifier.weight(1f))
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Heading("${beat.left} : ${beat.right}", 21, ink.primary)
                    Small(if (tide) "KILLS" else "ROUND ${beat.round}")
                }
                ClubLink(vm, s.world.club(f.away), Modifier.weight(1f))
            }
            Box(Modifier.fillMaxWidth().aspectRatio(1.68f).clip(cut).background(Navy)) {
                TacticalField(m, cursor)
                Small(" $stamp   /   $zone ", Modifier.padding(6.dp).background(Navy.copy(.92f)).padding(3.dp), Color.White)
                Small(" ${cursor + 1} / ${last + 1} ", Modifier.align(Alignment.BottomEnd)
                    .padding(6.dp).background(Navy.copy(.92f)).padding(3.dp), Color.White)
            }
            if (!shortWide) Controls()
        }, {
            if (shortWide) Controls()
            val line = remember(cursor, m) {
                val count = Array(12) { IntArray(3) }
                for (i in 0..cursor) {
                    val b = m.beats[i]
                    if (b.action == Action.KILL) {
                        count[b.actor][0]++
                        count[b.victim][1]++
                        if (b.help >= 0) count[b.help][2]++
                    }
                }
                count
            }
            repeat(2) { side ->
                val team = s.world.club(f.club(side))
                Panel(if (side == 0) "Cyan squad" else "Coral squad", "K   /   D   /   A") {
                    ClubLink(vm, team, Modifier.fillMaxWidth())
                    repeat(6) { pos ->
                        val i = side * 6 + pos
                        val p = players[i]
                        Row(Modifier.fillMaxWidth().background(if (beat.actor == i) ink.primary.copy(.12f)
                            else Color.Transparent).clickable { vm.player = p }.padding(10.dp, 11.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Small(f.game.roles[pos], Modifier.weight(1f))
                            Strong(p.handle, Modifier.weight(1f), ink.primary)
                            Strong(line[i].joinToString("  /  "))
                        }
                    }
                }
            }
        })
    }
}
