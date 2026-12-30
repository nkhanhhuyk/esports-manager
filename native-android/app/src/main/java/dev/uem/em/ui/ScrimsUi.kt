package dev.uem.em.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.uem.em.core.Dates
import dev.uem.em.mgmt.Development
import dev.uem.em.mgmt.Economy
import dev.uem.em.mgmt.Scrims
import dev.uem.em.model.Team
import dev.uem.em.model.World
import dev.uem.em.sim.Patch
import dev.uem.em.titles.Catalogue

/**
 * Training and scrims of any team (your own, or any team as a spectator): its practice settings and
 * condition, recent scrim blocks with results (and the picks, for your and followed teams), what has
 * worked for it on this patch, and what its scrim partners like to pick.
 *
 * Each card and each scrim block is a single item of the page's list ([longCard]): a block shows thirty champion pictures.
 * [part]: one of [SCRIM_PARTS] (the page was twelve cards long until 30 Dec 2026). [locked]: the practice plan can be looked at, not changed.
 */
internal fun LazyListScope.teamScrims(vm: GameVm, w: World, team: Team, part: Int, showTraining: Boolean = true, locked: Boolean = false) {
    val t = Catalogue.get(team.titleId)
    when (part) {
        SCRIM_PLAN -> scrimPlan(w, team, showTraining)
        SCRIM_GAMES -> scrimGames(vm, w, team, t, locked)
        SCRIM_LESSONS -> scrimLessons(vm, w, team, t)
    }
}

/** What the training part of a club's page is split into: the plan for the week, the practice games, and what they taught. */
internal val SCRIM_PARTS = listOf("Plan", "Scrims", "Lessons")
internal const val SCRIM_PLAN = 0
internal const val SCRIM_GAMES = 1
internal const val SCRIM_LESSONS = 2

private fun LazyListScope.scrimPlan(w: World, team: Team, showTraining: Boolean) {
    val roster = team.roster.map { w.players[it] }
    if (showTraining) item(key = "s-training") {
        Card("Training") {
            KV("Focus", Development.FOCUS_LABEL[team.focus] ?: team.focus)
            KV("Intensity", "${team.intensity}")
            KV("Scrims per week", "${team.scrims} block${if (team.scrims == 1) "" else "s"}")
            KV("Solo queue practice", listOf("Light", "Normal", "Heavy")[team.soloFocus.coerceIn(0, 2)])
            KV("Coaching quality", "%.0f".format(Economy.coachQuality(w, team)))
            if (roster.isNotEmpty()) {
                KV("Average fatigue", "%.0f".format(roster.map { it.fatigue }.average()), if (roster.map { it.fatigue }.average() > 50) Ui.loss else Ui.text)
                KV("Cohesion") { Rating(team.chemistry) }
                KV("Meta adaptation") { Rating(team.metaAdapt) }
            }
        }
    }
}

/** The practice games: what they say beside the official ones, every block, and the clubs they were played against. */
private fun LazyListScope.scrimGames(vm: GameVm, w: World, team: Team, t: dev.uem.em.titles.TitleDef, locked: Boolean) {
    val log = team.scrimLog.asReversed()
    // (Above the results: what they add up to beside the official games.)
    if (w.isUserTeam(team.id) || team.id in w.followed) item(key = "s-stage") { StageCheckCard(vm, w, team, locked) }
    item(key = "s-plan") { Locked(locked) { PracticePlanner(vm, w, team) } }
    longCard("s-log", "Scrim results", log.size, { log.size - it }, right = { if (log.isNotEmpty()) Muted("${log.sumOf { it.won }}–${log.sumOf { it.lost }} in games", 11) }, head = {
        if (log.isEmpty()) Note("No scrims yet: blocks are played every week (a few after the season starts).", 11)
        else {
            Muted("Practice blocks against partners from nearby servers and of a similar level (${if (t.isMoba) "three games" else "two maps"} a block): clubs it has not met lately, and not the one it plays in a match that week. Picks are kept for your and followed teams.", 10)
            val used = log.flatMap { b -> b.picks.flatMap { it.split(',') } }.filter { it.isNotBlank() }
            val tests = log.sumOf { b -> b.tests.sumOf { it.length } }
            // (Blocks from before 23 Dec 2026 repeat their picks.)
            val once = t.isMoba && log.all { b -> t.lineup.indices.all { i -> b.picks.mapNotNull { g -> g.split(',').getOrNull(i)?.takeIf { it.isNotBlank() } }.let { it.toSet().size == it.size } } }
            if (used.isNotEmpty()) Muted("${count(used.toSet().size, "different pick")} in ${count(log.count { it.picks.isNotEmpty() }, "block")}" +
                (if (once) "; nobody played one twice in a block" else "") + (if (tests > 0) ". Gold frame: a test, something outside the player's usual picks ($tests of ${used.size})." else "."), 10)
            if (log.any { b -> b.styles.any { it.isNotEmpty() } }) Muted("A word in gold behind the picks: the strategy they tried that game instead of their usual one.", 10)
        }
    }) { i -> ScrimBlockRow(vm, w, t, log[i]) }
    // What the team learned about the teams it scrimmed: their level and their habits (every partner of the blocks it remembers).
    val partners = team.scrimLog.groupBy { it.opp }.entries.sortedByDescending { e -> e.value.maxOf { it.day } }
    if (partners.isNotEmpty()) longCard("s-partners", "Scrim partners (scouting)", partners.size, { partners[it].key }, right = { Muted("${count(partners.size, "club")} in ${count(team.scrimLog.size, "block")}", 11) }, head = {
        Note("Each partner's record against this team in practice and the picks it showed (picks are kept for your and followed teams).", 10)
    }) { i ->
        val (opp, blocks) = partners[i]
        val won = blocks.sumOf { it.won }; val lost = blocks.sumOf { it.lost }
        val their = HashMap<String, Int>()
        for (bl in blocks) for (g in bl.oppPicks) for (c in g.split(',')) if (c.isNotBlank()) their[c] = (their[c] ?: 0) + 1
        Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                TeamChip(w, opp, vm, 16.dp)
                Muted(if (won + lost == 0) "—" else if (won > lost * 1.5) "practice edge: this team" else if (lost > won * 1.5) "practice edge: ${w.teams[opp].short}" else "even in practice", 10, listOf(opp))
            }
            Text("$won–$lost", color = if (won > lost) Ui.win else if (won < lost) Ui.loss else Ui.text, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(44.dp))
            Row(Modifier.width(110.dp).horizontalScroll(rememberScrollState())) { for ((c, _) in their.entries.sortedByDescending { it.value }.take(4)) { CharPic(c, t.charIndex[c]?.name ?: c, 20.dp); HGap(1) } }
        }
    }
}

/** What the practice taught: the summary first, then picks, tiers, strategies, positions, and what the partners showed. */
private fun LazyListScope.scrimLessons(vm: GameVm, w: World, team: Team, t: dev.uem.em.titles.TitleDef) {
    val log = team.scrimLog.asReversed()
    val patch = Patch.of(w, t)
    val current = team.scrimPatch == patch.n
    val rows = team.scrimStats.scrims().entries.filter { current && it.value.g > 0 }
    val chars = rows.filter { !it.key.startsWith("map:") && !it.key.startsWith("style:") }.sortedWith(compareByDescending<Map.Entry<String, dev.uem.em.model.ScrimStat>> { Scrims.bonusOf(it.value) }.thenByDescending { it.value.g })
    val maps = rows.filter { it.key.startsWith("map:") }.sortedByDescending { Scrims.bonusOf(it.value) }
    val styles = rows.filter { it.key.startsWith("style:") }.sortedByDescending { Scrims.bonusOf(it.value) }
    val known = chars.filter { it.value.g >= 3 }
    // Strengths, weaknesses and priorities read off the scrim record.
    if (known.isNotEmpty() || maps.isNotEmpty() || styles.isNotEmpty()) item(key = "s-strengths") {
        Card("Strengths, weaknesses and priorities") {
            val pri = known.filter { Scrims.bonusOf(it.value) > 0.05 }.take(4)
            val avoid = known.filter { Scrims.bonusOf(it.value) < -0.05 }.sortedBy { Scrims.bonusOf(it.value) }.take(4)
            val testing = chars.filter { it.value.g < 3 }.take(6)
            val strongMaps = maps.filter { it.value.g >= 2 && Scrims.bonusOf(it.value) > 0.05 }
            val weakMaps = maps.filter { it.value.g >= 2 && Scrims.bonusOf(it.value) < -0.05 }
            val bestStyle = styles.firstOrNull { it.value.g >= 4 }
            @Composable fun picks(label: String, list: List<Map.Entry<String, dev.uem.em.model.ScrimStat>>) {
                if (list.isEmpty()) return
                Row(Modifier.fillMaxWidth().padding(vertical = 2.dp).horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
                    Text(label, color = Ui.muted, fontSize = 11.sp, modifier = Modifier.width(92.dp))
                    for ((k, _) in list) { CharPic(k, t.charIndex[k]?.name ?: k, 22.dp); HGap(2) }
                }
            }
            if (t.characters.isNotEmpty()) { picks("Prioritise", pri); picks("Avoid", avoid); picks("Still testing", testing) }
            if (strongMaps.isNotEmpty()) KV("Strong maps", strongMaps.joinToString { t.mapName(it.key.removePrefix("map:")) }, Ui.win)
            if (weakMaps.isNotEmpty()) KV("Weak maps", weakMaps.joinToString { t.mapName(it.key.removePrefix("map:")) }, Ui.loss)
            bestStyle?.let { KV("Best strategy", it.key.removePrefix("style:").ifBlank { "balanced" } + " (${it.value.w}–${it.value.g - it.value.w})") }
            if (pri.isEmpty() && avoid.isEmpty() && strongMaps.isEmpty() && weakMaps.isEmpty() && bestStyle == null) Note("Not enough scrims on this patch to tell yet.", 11)
        }
    }
    item(key = "s-works") {
        Card("What works on this patch (scrims)") {
            if (chars.isEmpty() && maps.isEmpty()) { Note("Nothing tried on this patch yet.", 11); return@Card }
            Muted("The team's scrim record by ${if (t.characters.isEmpty()) "map" else if (t.id == "valorant") "agent and map" else "champion / hero"}: picks that win in scrims move up its draft priorities, the ones that fail move down. A new patch halves the old record.", 10)
            for ((k, st) in chars.take(14)) Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                CharPic(k, t.charIndex[k]?.name ?: k, 22.dp); HGap(6)
                Text(t.charIndex[k]?.name ?: k, color = Ui.text, fontSize = 12.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${st.w}–${st.g - st.w}", color = Ui.muted, fontSize = 11.sp, modifier = Modifier.width(44.dp))
                val b = Scrims.bonusOf(st)
                Text(if (b > 0.08) "works" else if (b < -0.08) "struggles" else "testing", color = if (b > 0.08) Ui.win else if (b < -0.08) Ui.loss else Ui.muted, fontSize = 11.sp, modifier = Modifier.width(62.dp))
            }
            for ((k, st) in maps) Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                val id = k.removePrefix("map:")
                Text(t.mapName(id), color = Ui.text, fontSize = 12.sp, modifier = Modifier.weight(1f))
                Text("${st.w}–${st.g - st.w}", color = Ui.muted, fontSize = 11.sp, modifier = Modifier.width(44.dp))
                val b = Scrims.bonusOf(st)
                Text(if (b > 0.08) "strong" else if (b < -0.08) "weak" else "even", color = if (b > 0.08) Ui.win else if (b < -0.08) Ui.loss else Ui.muted, fontSize = 11.sp, modifier = Modifier.width(62.dp))
            }
        }
    }
    // The team's own tier list from scrims: what it learned works for it on this patch.
    if (t.characters.isNotEmpty() && known.isNotEmpty()) item(key = "s-tiers") {
        Card("Scrim tier list (this patch)") {
            Note("Built from the team's own scrim games: the more a pick is tried, the surer the verdict. Untried picks stay off the list.", 10)
            for ((tier, range) in listOf("S" to (0.15..9.0), "A" to (0.05..0.15), "B" to (-0.05..0.05), "C" to (-9.0..-0.05))) {
                val inTier = known.filter { Scrims.bonusOf(it.value) in range }
                if (inTier.isEmpty()) continue
                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp).horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
                    Text(tier, color = when (tier) { "S" -> Ui.gold; "A" -> Ui.win; "B" -> Ui.text; else -> Ui.loss }, fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.width(22.dp))
                    for ((k, st) in inTier) Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(42.dp)) {
                        CharPic(k, t.charIndex[k]?.name ?: k, 26.dp)
                        Text("${st.w}–${st.g - st.w}", color = Ui.muted, fontSize = 9.sp, maxLines = 1)
                    }
                }
            }
        }
    }
    if (styles.isNotEmpty()) item(key = "s-styles") {
        val games = styles.sumOf { it.value.g }
        val own = styles.firstOrNull { it.key == "style:${team.style}" }?.value?.g ?: 0
        Card("Strategies tested (this patch)", right = { Muted("${styles.size} of ${t.styles.size}", 11) }) {
            Note("Scrims are where teams experiment: about half the games try another strategy, a different one every game of a block. AI teams switch to the one that works best.", 10)
            if (games >= 6) Muted("Its own strategy in ${dev.uem.em.core.percent(own, games)}% of $games games." + Scrims.next(w, team).take(2).let { n -> if (n.isEmpty()) "" else " Next to test: ${n.joinToString(" and ")}." }, 10)
            for ((k, st) in styles) Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                val name = k.removePrefix("style:")
                Text(name.ifBlank { "balanced" } + if (name == team.style) "  (current)" else "", color = if (name == team.style) Ui.accent else Ui.text, fontSize = 12.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${st.w}–${st.g - st.w}", color = Ui.muted, fontSize = 11.sp, modifier = Modifier.width(44.dp))
                val b = Scrims.bonusOf(st)
                Text(if (st.g < 4) "testing" else if (b > 0.08) "works" else if (b < -0.08) "struggles" else "even", color = if (st.g >= 4 && b > 0.08) Ui.win else if (st.g >= 4 && b < -0.08) Ui.loss else Ui.muted, fontSize = 11.sp, modifier = Modifier.width(62.dp))
            }
        }
    }
    if (t.characters.isNotEmpty() && log.any { it.picks.isNotEmpty() }) item(key = "s-positions") {
        Card("Practised by position") {
            Muted("What each position played in these blocks, the most practised first.", 10)
            for ((i, r) in t.lineupRoles.withIndex()) {
                val n = LinkedHashMap<String, Int>()
                for (b in log) for (g in b.picks) g.split(',').getOrNull(i)?.takeIf { it.isNotBlank() }?.let { n.merge(it, 1, Int::plus) }
                if (n.isEmpty()) continue
                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.width(64.dp)) {
                        Text(r.short, color = Ui.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        Muted("${n.size} tried", 10)
                    }
                    Row(Modifier.weight(1f).horizontalScroll(rememberScrollState())) {
                        for ((c, k) in n.entries.sortedByDescending { it.value }) Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(30.dp)) {
                            CharPic(c, t.charIndex[c]?.name ?: c, 24.dp)
                            Text("×$k", color = Ui.muted, fontSize = 9.sp)
                        }
                    }
                }
            }
        }
    }
    val seen = Scrims.seen(w, team)
    if (seen.isNotEmpty()) item(key = "s-seen") {
        Card("Seen from scrim partners") {
            Note("What the teams this one scrimmed liked to pick against it (useful before you face them).", 10)
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(top = 4.dp)) {
                for ((c, n) in seen.take(16)) Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(48.dp)) {
                    CharPic(c, t.charIndex[c]?.name ?: c, 30.dp)
                    Text("×$n", color = Ui.muted, fontSize = 10.sp)
                }
            }
        }
    }
}

/** One scrim block: day, result, partner, and each game's picks. */
@Composable
private fun ScrimBlockRow(vm: GameVm, w: World, t: dev.uem.em.titles.TitleDef, b: dev.uem.em.model.ScrimBlock) {
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(Dates.format(b.day), color = Ui.muted, fontSize = 11.sp, modifier = Modifier.width(78.dp))
            Text("${b.won}–${b.lost}", color = if (b.won > b.lost) Ui.win else if (b.won < b.lost) Ui.loss else Ui.text, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.width(40.dp))
            Text("vs ", color = Ui.muted, fontSize = 12.sp)
            TeamChip(w, b.opp, vm, 16.dp)
        }
        val games = maxOf(b.picks.size, b.maps.size)
        for (g in 0 until games) Row(Modifier.padding(start = 78.dp, top = 2.dp).horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
            val won = b.results.getOrNull(g) == 'W'
            Text(if (won) "W" else "L", color = if (won) Ui.win else Ui.loss, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(14.dp))
            b.maps.getOrNull(g)?.let { m -> Text(t.mapName(m), color = Ui.muted, fontSize = 10.sp, modifier = Modifier.padding(end = 4.dp)) }
            val tried = b.tests.getOrNull(g).orEmpty()
            b.picks.getOrNull(g)?.split(',').orEmpty().forEachIndexed { i, c ->
                if (c.isNotBlank()) { Box(if ('0' + i in tried) Modifier.border(1.5.dp, Ui.gold, RoundedCornerShape(3.dp)) else Modifier) { CharPic(c, t.charIndex[c]?.name ?: c, 18.dp) }; HGap(1) }
            }
            if (b.oppPicks.getOrNull(g)?.isNotBlank() == true) { Text(" vs ", color = Ui.muted, fontSize = 9.sp); for (c in b.oppPicks[g].split(',')) if (c.isNotBlank()) { CharPic(c, t.charIndex[c]?.name ?: c, 18.dp); HGap(1) } }
            // A strategy it tried instead of its usual one (the head of the card says so: "tried teamfight" did not fit beside ten pictures).
            b.styles.getOrNull(g)?.takeIf { it.isNotEmpty() }?.let { Text("  $it", color = Ui.gold, fontSize = 10.sp, maxLines = 1, softWrap = false) }
        }
    }
}

/** A part the manager may look at but not change: paler, and taps do nothing. */
@Composable
internal fun Locked(locked: Boolean, content: @Composable () -> Unit) {
    if (!locked) { content(); return }
    Box {
        Column(Modifier.alpha(0.6f)) { content() }
        Box(Modifier.matchParentSize().clickable(enabled = true) {})
    }
}
