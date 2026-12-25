package dev.uem.em.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.uem.em.mgmt.Social
import dev.uem.em.model.World
import dev.uem.em.titles.Catalogue

/**
 * Social media (More tab): fan culture on four fictional networks, about what happened, is happening
 * and is coming up in this world — post-match threads, player ratings, polls, hot takes, overreactions,
 * appreciation, criticism, memes, transfer and patch talk, streaks and titles.
 */
@Composable
fun SocialScreen(vm: GameVm, w: World) {
    var platform by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(0) }
    val mineTeams = remember(vm.version) {
        (w.orgs.getOrNull(w.userOrg)?.teams.orEmpty() + w.followed).toSet()
    }
    val games = listOf<String?>(null) + w.titles
    var game by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(0) }
    var mine by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    var tone by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(0) }
    val filter = if (mine) mineTeams else emptySet()
    val selected = games[game]
    // (Posts about a result you have not seen wait: see mgmt.Spoilers.)
    val all = report(vm, w, Triple(w.day, selected, filter) to w.covered.size) { Social.feed(w, selected, filter).partition { !dev.uem.em.mgmt.Spoilers.held(w, it) } }
    val feed = all?.first
    val pf = Social.PLATFORMS[platform]
    val tones = if (pf == Social.CHIRP || pf == Social.AGORA) Social.TONES else Social.TONES.filterNot { it == "Rumours" || it == "Deadline day" }
    val selectedTone = tone.takeIf { it in tones.indices } ?: 0
    val shown = feed.orEmpty().filter { it.platform == pf && (selectedTone == 0 || Social.toneLabel(it.tone) == tones[selectedTone]) }
    Workspace(vm, "Channels", "Posts", listOf(Screen.World, Screen.Comps), .4f, summary = {
        item {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                Note("What fans, analysts, the press and team accounts are saying about the last ten days and the matches coming up. Fictional networks and fans; it changes with every result, transfer and patch.", 11)
            }
        }
        item { Tabs(Social.PLATFORMS.map { Social.PLATFORM_NAME[it]!! }, platform) { platform = it } }
        item { Aside("${Social.PLATFORM_NAME[pf]} — ${Social.PLATFORM_DESC[pf]}") }
        item { Tabs(games.map { it?.let { id -> Catalogue.get(id).short } ?: "All games" }, game) { game = it } }
        item {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (mineTeams.isNotEmpty()) Toggle("my & followed teams only", mine) { mine = it }
            }
        }
        item { Tabs(tones, selectedTone) { tone = it } }
        if (mineTeams.isNotEmpty() && (pf == Social.FANBASE)) item { FanMood(w, mineTeams) }
    }) {
        if (all != null && all.second.isNotEmpty()) item(key = "held") { Card { HeldNote(all.second.size, "post", "posts") } }
        if (feed == null) item { EmptyNote("Reading posts when simulation is idle…") }
        else if (shown.isEmpty() && tones[selectedTone] == "Deadline day") item {
            EmptyNote("Follow live bids on the last two days of a window, and the moves completed on its last day: the day before a league's first match in January, and 30 June.")
        }
        else if (shown.isEmpty() && tones[selectedTone] == "Rumours") item {
            EmptyNote(if (dev.uem.em.mgmt.Market.inWindow(w)) "No current rumours for these teams." else "Transfer talk returns when the market opens.")
        }
        else if (shown.isEmpty()) item { Card { Note("Quiet here. Play some matches (or pick another network or filter) and the fans will have plenty to say.") } }
        items(shown, key = { it.key + it.platform }) { p ->
            when (p.platform) {
                Social.AGORA -> AgoraPost(w, p)
                Social.CHIRP -> ChirpPost(w, p)
                Social.LENS -> LensPost(w, p)
                else -> FanbasePost(w, p)
            }
        }
        item { Gap(16) }
    }
}

@Composable
private fun FanMood(w: World, teams: Set<Int>) {
    Card("Fan mood") {
        for (id in teams) {
            val t = w.teams.getOrNull(id) ?: continue
            val m = Social.mood(w, id)
            val (face, label) = when { m > 0.5 -> "🤩" to "Buzzing"; m > 0.15 -> "🙂" to "Happy"; m > -0.15 -> "😐" to "Nervous"; m > -0.5 -> "😟" to "Frustrated"; else -> "😡" to "Furious" }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 3.dp)) {
                TeamPic(t, 22.dp); HGap(6)
                TeamLink(w, t.id, size = 13.sp, modifier = Modifier.weight(1f))
                Text("$face $label", color = if (m >= 0) Ui.win else Ui.loss, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        Note("From recent results; Fanbase groups get louder (and angrier) with losing streaks.", 10)
    }
}

// ------------------------------------------------------------------------------- pieces

@Composable
private fun Avatar(w: World, a: Social.Author, size: Int = 34) {
    val team = w.teams.getOrNull(a.teamId)
    when {
        a.kind == "team" && team != null -> TeamPic(team, size.dp, round = true)
        else -> {
            val col = GenArt.hue(a.handle.hashCode(), if (a.kind == "fan") 0.5f else 0.7f, 0.55f)
            Box(Modifier.size(size.dp).background(col, CircleShape), contentAlignment = Alignment.Center) {
                Text(a.name.filter { it.isLetterOrDigit() }.take(2).uppercase(), color = Color.White, fontSize = (size * 0.36).sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

private fun badge(a: Social.Author) = when (a.kind) { "team" -> " ✔"; "analyst" -> " · analyst"; "press" -> " · press"; "meme" -> " · memes"; else -> "" }

@Composable
private fun Comments(w: World, list: List<Social.Comment>, unit: String, depth: Int = 0) {
    for (c in list) {
        Row(Modifier.padding(start = (depth * 14).dp, top = 6.dp)) {
            if (depth > 0) Box(Modifier.width(2.dp).height(28.dp).background(Ui.card2)); if (depth > 0) HGap(6)
            Column(Modifier.weight(1f)) {
                Text("${c.author.handle}${badge(c.author)}", color = Ui.muted, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                LinkedText(c.text, Ui.text, 12.sp)
                Muted("${Social.count(c.score)} $unit", 9)
            }
        }
        if (c.replies.isNotEmpty()) Comments(w, c.replies, unit, depth + 1)
    }
}

private fun commentCount(list: List<Social.Comment>): Int = list.sumOf { 1 + commentCount(it.replies) }

@Composable
internal fun TransferRumour(w: World, p: Social.Post) {
    Text("Transfer rumour", color = Ui.gold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    PlayerLink(w, p.players.first(), color = Ui.accent)
    TeamLink(w, p.teams.first(), label = "From · " + w.teams[p.teams.first()].name, color = Ui.accent)
    TeamLink(w, p.teams.last(), label = "Linked with · " + w.teams[p.teams.last()].name, color = Ui.accent)
    Instructions(p.text)
}

@Composable
private fun StoryLinks(w: World, p: Social.Post) {
    if (!p.key.startsWith("story-")) return
    if (p.platform == Social.CHIRP) p.title?.let { Text(it,color=Ui.gold,fontSize=13.sp,fontWeight=FontWeight.Bold) }
    if (p.forecastComp in w.comps.indices) {
        ForecastTable(w,p.forecastComp,p.teams,p.title == dev.uem.em.mgmt.Expectations.REVIEW)
        return
    }
    for (id in p.players) PlayerLink(w,id,color=Ui.accent)
    for ((i,id) in p.teams.withIndex()) {
        val name = w.teams[id].name
        val label = when {
            p.key.startsWith("story-reunion-") -> if (i == 0) "Current club · $name" else "Former club · $name"
            p.key.startsWith("story-bid-") -> if (i == 0) "Seller · $name" else "Bidder · $name"
            p.key.startsWith("story-deal-") -> if (i == 0) "Joined · $name" else "From · $name"
            else -> name
        }
        TeamLink(w,id,label=label,color=Ui.accent)
    }
}

/** Club after club: who left, who has the position now, and how sure that is (see mgmt.MoveChain). */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun ChainSteps(w: World, c: dev.uem.em.mgmt.MoveChain.Chain) {
    Gap(4)
    for (l in c.links) Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        TeamPic(w.teams[l.club], 26.dp); HGap(8)
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TeamLink(w, l.club, size = 12.sp, weight = FontWeight.SemiBold, maxLines = 1, modifier = Modifier.weight(1f, fill = false))
                Text(" after ", color = Ui.muted, fontSize = 11.sp); PlayerLink(w, l.gone, color = Ui.muted, size = 11.sp)
            }
            androidx.compose.foundation.layout.FlowRow(verticalArrangement = Arrangement.Center) {
                if (l.by < 0) Text("nobody for the position yet", color = Ui.text, fontSize = 12.sp)
                else {
                    PlayerLink(w, l.by, size = 12.sp)
                    val what = when (l.how) { "academy" -> " up from the academy"; "bench" -> " up from the bench"; "loan" -> " on loan from "; else -> if (l.from >= 0) " from " else " as a free agent" }
                    Text(what, color = Ui.text, fontSize = 12.sp)
                    if (l.from >= 0 && l.how != "academy" && l.how != "bench") TeamLink(w, l.from, size = 12.sp, maxLines = 1)
                    if (l.fee > 0) Text(" for ${dev.uem.em.core.formatMoney(l.fee)}", color = Ui.text, fontSize = 12.sp)
                }
            }
        }
        HGap(6)
        Tag(dev.uem.em.mgmt.MoveChain.mark(l.proof), when (l.proof) { dev.uem.em.mgmt.MoveChain.Proof.PLAYED -> Ui.win; dev.uem.em.mgmt.MoveChain.Proof.LINEUP -> Ui.accent; dev.uem.em.mgmt.MoveChain.Proof.LIKELY -> Ui.gold; else -> Ui.loss }.copy(alpha = 0.25f))
    }
}

@Composable
private fun AgoraPost(w: World, p: Social.Post) {
    var open by androidx.compose.runtime.saveable.rememberSaveable(p.key) { androidx.compose.runtime.mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp).background(Ui.card, RoundedCornerShape(10.dp)).clickable { open = !open }.padding(10.dp)) {
        Column(Modifier.width(42.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("▲", color = Color(0xFFFF8B3D), fontSize = 14.sp)
            Text(Social.count(p.score), color = Ui.text, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Text("▼", color = Ui.muted, fontSize = 14.sp)
        }
        Column(Modifier.weight(1f)) {
            Muted("${p.place} · ${p.author.handle}${badge(p.author)} · ${Social.ago(w, p.day)}", 10)
            p.title?.let { LinkedText(it, Ui.text, 14.sp, FontWeight.Bold) }
            Gap(2)
            StoryLinks(w,p)
            if (p.tone == "rumour") TransferRumour(w,p) else LinkedText(p.text, Ui.text, 12.sp)
            p.chain?.let { ChainSteps(w, it) }
            if (p.ratings.isNotEmpty()) RatingsTable(w, p)
            if (p.poll.isNotEmpty()) Poll(p.poll)
            Gap(4)
            Text("💬 ${count(commentCount(p.comments), "comment")} · ${Social.toneLabel(p.tone)}${if (open) " ▲" else " ▼"}", color = Ui.accent, fontSize = 11.sp)
            if (open) Comments(w, p.comments, "points")
        }
    }
}

@Composable
private fun RatingsTable(w: World, p: Social.Post) {
    Column(Modifier.padding(top = 6.dp).fillMaxWidth().background(Ui.card2, RoundedCornerShape(8.dp)).padding(6.dp)) {
        for ((pid, r) in p.ratings) {
            val pl = w.players.getOrNull(pid) ?: continue
            val team = w.teams.firstOrNull { pid in it.roster }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 1.dp)) {
                PlayerPic(pl, 18.dp); HGap(6)
                PlayerLink(w, pid, size = 12.sp, modifier = Modifier.weight(1f))
                team?.let { Muted(it.short, 10); HGap(8) }
                Box(Modifier.width(80.dp).height(6.dp).background(Color(0x33000000), RoundedCornerShape(3.dp))) {
                    Box(Modifier.fillMaxWidth((r / 10.0).toFloat().coerceIn(0.05f, 1f)).height(6.dp).background(if (r >= 7) Ui.win else if (r >= 5) Ui.gold else Ui.loss, RoundedCornerShape(3.dp)))
                }
                Text(" %.1f".format(r), color = Ui.text, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(34.dp), textAlign = TextAlign.End)
            }
        }
    }
}

@Composable
private fun Poll(poll: List<Pair<String, Int>>) {
    val tot = poll.sumOf { it.second }.coerceAtLeast(1)
    Column(Modifier.padding(top = 6.dp)) {
        for ((label, v) in poll) {
            val f = v.toFloat() / tot
            Box(Modifier.fillMaxWidth().padding(vertical = 2.dp).height(24.dp).background(Ui.card2, RoundedCornerShape(6.dp))) {
                Box(Modifier.fillMaxWidth(f.coerceIn(0.02f, 1f)).height(24.dp).background(Ui.accent.copy(alpha = 0.35f), RoundedCornerShape(6.dp)))
                Row(Modifier.fillMaxSize().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(label, color = Ui.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    Text("${kotlin.math.round(f * 100).toInt()}%", color = Ui.text, fontSize = 12.sp)
                }
            }
        }
        Muted("${Social.count(tot)} votes", 9)
    }
}

@Composable
private fun ChirpPost(w: World, p: Social.Post) {
    var open by androidx.compose.runtime.saveable.rememberSaveable(p.key) { androidx.compose.runtime.mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 3.dp).background(Ui.card, RoundedCornerShape(10.dp)).clickable { open = !open }.padding(10.dp)) {
        Avatar(w, p.author); HGap(8)
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(p.author.name + badge(p.author), color = Ui.text, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                HGap(4); Muted("@${p.author.handle} · ${Social.ago(w, p.day)}", 10)
            }
            if (p.key.startsWith("milestone-")) {
                PlayerLink(w, p.players.first(), color = Ui.accent, weight = FontWeight.Bold)
                TeamLink(w, p.teams.first(), color = Ui.accent)
            }
            StoryLinks(w,p)
            if (p.tone == "rumour") TransferRumour(w,p) else LinkedText(p.text, Ui.text, 13.sp)
            Gap(4)
            Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                Muted("💬 ${commentCount(p.comments)}", 11); Muted("🔁 ${Social.count(p.reposts)}", 11); Muted("♥ ${Social.count(p.score)}", 11)
            }
            if (open) Comments(w, p.comments, "likes")
        }
    }
}

@Composable
private fun LensPost(w: World, p: Social.Post) {
    var open by androidx.compose.runtime.saveable.rememberSaveable(p.key) { androidx.compose.runtime.mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 5.dp).background(Ui.card, RoundedCornerShape(12.dp)).clickable { open = !open }) {
        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Avatar(w, p.author, 28); HGap(8)
            Text(p.author.handle + badge(p.author), color = Ui.text, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Muted(Social.ago(w, p.day), 10)
        }
        p.image?.let { LensImage(w, it) }
        Column(Modifier.padding(10.dp)) {
            Text("♥ ${Social.count(p.score)} likes", color = Ui.text, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            LinkedText("${p.author.handle}  ${p.text}", Ui.text, 12.sp)
            if (p.comments.isNotEmpty()) Muted(if (open) "Comments" else commentCount(p.comments).let { if (it == 1) "View the comment" else "View all $it comments" }, 11)
            if (open) Comments(w, p.comments, "likes")
        }
    }
}

@Composable
private fun LensImage(w: World, img: Social.Image) {
    val a = w.teams.getOrNull(img.teamA); val b = w.teams.getOrNull(img.teamB)
    val col = a?.let { w.orgs.getOrNull(it.orgId) }?.let { TeamColors.of(it)[0] }?.let { runCatching { Color(android.graphics.Color.parseColor(it)) }.getOrNull() } ?: Ui.accent
    Box(Modifier.fillMaxWidth().aspectRatio(1.25f).background(Brush.linearGradient(listOf(col.copy(alpha = 0.85f), Color(0xFF0B0F14)))), contentAlignment = Alignment.Center) {
        when (img.kind) {
            "score" -> Row(verticalAlignment = Alignment.CenterVertically) {
                if (a != null) TeamPic(a, 72.dp)
                Text("  ${img.caption}  ", color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Black)
                if (b != null) TeamPic(b, 72.dp)
            }
            "player" -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                w.players.getOrNull(img.playerId)?.let { PlayerPic(it, 120.dp) }
                Gap(6)
                Text(w.players.getOrNull(img.playerId)?.handle ?: "", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Black)
                if (a != null) Text(a.name, color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp)
            }
            else -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (a != null) TeamPic(a, 110.dp)
                Gap(6)
                Text("🏆 ${img.caption}", color = Ui.gold, fontSize = 22.sp, fontWeight = FontWeight.Black)
            }
        }
    }
}

@Composable
private fun FanbasePost(w: World, p: Social.Post) {
    var open by androidx.compose.runtime.saveable.rememberSaveable(p.key) { androidx.compose.runtime.mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp).background(Ui.card, RoundedCornerShape(10.dp)).clickable { open = !open }.padding(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Avatar(w, p.author, 30); HGap(8)
            Column(Modifier.weight(1f)) {
                Text(p.place.ifBlank { "Fanbase" }, color = Ui.accent, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Muted("${p.author.name}${badge(p.author)} · ${Social.ago(w, p.day)}", 10)
            }
        }
        Gap(4)
        LinkedText(p.text, Ui.text, 13.sp)
        Gap(6)
        val total = p.reactions.sum()
        Row(verticalAlignment = Alignment.CenterVertically) {
            val top = p.reactions.indices.sortedByDescending { p.reactions[it] }.take(3).filter { p.reactions[it] > 0 }
            Text(top.joinToString("") { Social.REACTIONS[it] }, fontSize = 14.sp)
            HGap(4); Muted(Social.count(total), 11)
            Box(Modifier.weight(1f))
            Muted(count(commentCount(p.comments), "comment"), 11)
        }
        if (open) {
            Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                for (i in Social.REACTIONS.indices) if (p.reactions[i] > 0) Text("${Social.REACTIONS[i]} ${Social.count(p.reactions[i])}", color = Ui.muted, fontSize = 11.sp)
            }
            Comments(w, p.comments, "likes")
        }
    }
}
