package dev.uem.em.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.uem.em.core.Dates
import dev.uem.em.core.counted
import dev.uem.em.mgmt.*
import dev.uem.em.model.Fixture
import dev.uem.em.model.Player
import dev.uem.em.model.World
import dev.uem.em.sim.LineupFit
import dev.uem.em.titles.Catalogue

/** Who made a cup upset (see mgmt.CupScout): two amateurs who stood out, their opponents, and what they would change in your squad. */
@Composable
internal fun CupScoutScreen(vm: GameVm, w: World, s: Screen.CupScout) {
    val x = remember(w, vm.version, s) { CupScout.edition(w, s.titleId, s.country, s.season)?.let { (scene, e) -> OpenCups.matches(e).getOrNull(s.match)?.takeIf { it.upset }?.let { Triple(scene, e, it) } } }
    if (x == null) { DetailPage(summary = { item { Card { EmptyNote("Nothing is known of this match any more.") } } }) {}; return }
    val (scene, e, m) = x
    if (w.comps.getOrNull(e.comp)?.let { it.status > 0 } == true) {
        val f = remember(w, vm.version, s) { CupScout.fixture(w, scene, e, m) }
        UpsetReport(vm, w, null, w, f, if (f != null && OpenCups.team(w, scene, m.winner!!)?.id == f.a) 0 else 1, s)
    } else BookPage(vm, w, BookKey(s.titleId, s.country, s.season, BookKey.CUP), null, "The upset") { book ->
        val f = remember(book, s) { CupScout.fixture(book, m) }
        UpsetReport(vm, w, book, book.world, f, if (f != null && book.sides[f.a]?.let { it.scene >= 0 } == true) 0 else 1, s)
    }
}

/** [at]: the world the match belongs to (the career, or a book's), with its own numbers for the players. */
@Composable
private fun UpsetReport(vm: GameVm, w: World, book: Book?, at: World, f: Fixture?, side: Int, s: Screen.CupScout) {
    val t = Catalogue.get(s.titleId)
    val rec = f?.let { matchPage(at, it).record }
    val r = remember(rec, side) { rec?.let { CupScout.read(t, it, side) } }
    /** The player as the career knows them, else as the book has them: only to compare, never by number. */
    fun person(id: Int): Player = (if (book == null) null else CupScout.identity(w, book, id)) ?: at.players[id]
    val team = w.orgs.getOrNull(w.userOrg)?.teams?.map { w.teams[it] }?.firstOrNull { it.active && it.titleId == s.titleId && it.parentId < 0 }
    val fits = if (r == null || team == null) emptyMap() else remember(r, team.id, team.lineup.toList(), w.day, vm.version) {
        LineupFit.of(w, team)?.let { fit -> r.lines.mapNotNull { l -> person(l.id).takeIf { p -> !p.retired && p.id !in team.roster }?.let { p -> fit.change(p) }?.let { l.id to it } }.toMap() }.orEmpty()
    }
    Workspace(vm, "The upset", "Scouting", listOf(Screen.OpenCups(s.titleId, s.season), Screen.Market), .44f, summary = {
        item(key = "match") {
            Card("Cup upset") {
                if (f == null) { EmptyNote("The match was not kept."); return@Card }
                val a = if (side == 0) f.scoreA else f.scoreB; val b = if (side == 0) f.scoreB else f.scoreA
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TeamLink(at, if (side == 0) f.a else f.b, color = Ui.gold, size = 16.sp, weight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Text("$a–$b", color = Ui.text, fontSize = 20.sp, fontWeight = FontWeight.Black)
                }
                Row(verticalAlignment = Alignment.CenterVertically) { Facts("beat "); TeamLink(at, if (side == 0) f.b else f.a, size = 14.sp, weight = FontWeight.SemiBold) }
                Facts("${Dates.format(f.day)} · best of ${f.bestOf}")
                Gap(4)
                CardLink("Box score") { vm.go(Screen.Match(f.id)) }
                CardLink("The whole cup") { vm.go(Screen.OpenCup(s.titleId, s.country, s.season)) }
                if (r != null) Text(if (r.games == 1) "One ${if (t.isMoba) "game" else "map"} only: a hint, not proof. Watch them again before you spend money." else "${counted(r.games, if (t.isMoba) "game" else "map")}: more than a lucky day, but still one opponent.", color = Ui.gold, fontSize = 13.sp)
            }
        }
        if (r != null && r.lines.isNotEmpty()) item(key = "all") {
            Card("Position by position", right = { Facts("rating", 11) }) {
                Table(listOf(Col("", 34.dp, false), Col("Amateur", 96.dp, false), Col("", 42.dp), Col("", 42.dp), Col("Opponent", 96.dp, false)), r.lines.size) { i, k ->
                    val l = r.lines[i]
                    when (k) {
                        0 -> Facts(t.role(l.role).short)
                        1 -> PlayerLink(at, l.id, color = if (l in r.best) Ui.gold else Ui.text)
                        2 -> Num("%.2f".format(l.rating), if (l.edge > 0) Ui.win else Ui.text, true)
                        3 -> Num(if (l.vs < 0) "" else "%.2f".format(l.vsRating), if (l.edge < 0) Ui.win else Ui.muted)
                        else -> if (l.vs >= 0) PlayerLink(at, l.vs, color = Ui.muted)
                    }
                }
            }
        }
    }) {
        if (r == null || r.lines.isEmpty()) { item(key = "none") { Card { EmptyNote(if (book != null) bookWait(book) else "There is no box score of this match.") } }; return@Workspace }
        for ((i, l) in r.best.withIndex()) item(key = "best-$i") { Standout(vm, w, book, at, l, person(l.id), fits[l.id], team != null, i == 0, r.games) }
        val rest = r.lines.filter { it !in r.best && (fits[it.id]?.strength ?: -1.0) > 0 }
        if (rest.isNotEmpty()) item(key = "rest") {
            Card("Also a gain for your squad") {
                for (l in rest) Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    Facts(t.role(l.role).short); HGap(8)
                    PlayerLink(at, l.id, size = 14.sp, weight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    Text("strength ${gainText(fits.getValue(l.id).strength)}", color = Ui.win, fontSize = 12.sp)
                }
            }
        }
        item(key = "others") { OtherUpsets(vm, w, book, at, s) }
    }
}

@Composable
private fun Standout(vm: GameVm, w: World, book: Book?, at: World, l: CupScout.Line, p: Player, fit: LineupFit.Change?, squad: Boolean, first: Boolean, games: Int) {
    val t = Catalogue.get(p.titleId)
    Card(if (first) "Stood out most" else "Stood out too") {
        Row(verticalAlignment = Alignment.CenterVertically) {
            PlayerPic(at.players[l.id], 48.dp); HGap(10)
            Column(Modifier.weight(1f)) {
                PlayerLink(at, l.id, size = 17.sp, weight = FontWeight.Bold)
                Facts("${t.role(l.role).name} · ${Dates.ageAt(p.birth, w.day)} years old")
            }
            for (id in l.chars.take(3)) { CharPic(id, t.charIndex[id]?.name ?: id, 32.dp); HGap(4) }
        }
        Gap(6)
        KV("Rating", "%.2f".format(l.rating), if (l.rating >= 1.1) Ui.win else Ui.text)
        KV("Kills / deaths / assists", "${l.k} / ${l.d} / ${l.a}")
        if (book != null) remember(book, l.id) { CupScout.over(book.records.values, l.id) }.let { (n, rating) -> if (n > games) KV("The whole cup", "%.2f in ${counted(n, if (t.isMoba) "game" else "map")}".format(rating)) }
        if (l.vs >= 0) KV("Across from") { Row(verticalAlignment = Alignment.CenterVertically) { PlayerLink(at, l.vs, weight = FontWeight.SemiBold); Text("  %.2f".format(l.vsRating), color = Ui.muted, fontSize = 13.sp) } }
        if (fit != null) {
            KV("In place of") { if (fit.replaces >= 0) PlayerLink(w, fit.replaces, weight = FontWeight.SemiBold) else Text("nobody plays there", color = Ui.muted, fontSize = 13.sp) }
            KV("Team strength", gainText(fit.strength), color = fitColor(fit.strength))
            KV("Lineup synergy", LineupFit.percent(fit.synergy), color = fitColor(fit.synergy))
            fit.covers?.let { Text("Brings ${it.lowercase()}: nobody in your lineup stands out at it now.", color = Ui.gold, fontSize = 13.sp) }
            if (fit.strength <= 0) Facts("Not better than who you have today: one for the future, if at all.")
        } else if (squad) Facts("They would not take a place in your lineup.")
        if (w.userOrg < 0) return@Card
        Gap(6)
        /** Who they are in the career (somebody without a page gets one now); null: nobody knows them any more. */
        fun known(): Int? = if (book == null) l.id else (BookPages.resolve(vm, Screen.Player(l.id)) as? Screen.Player)?.id.also { if (it == null && vm.sim == null && vm.busy == null) vm.toast = "They have stopped playing since." }
        val who = if (book == null) l.id else CupScout.identity(w, book, l.id)?.id ?: -1
        Row {
            val on = who >= 0 && who in w.shortlist
            Pill(if (on) "★ Shortlisted" else "☆ Shortlist", if (on) Ui.gold else Ui.card2, if (on) Color.Black else Ui.text) { known()?.let { id -> if (on) w.shortlist.remove(id) else if (id !in w.shortlist) w.shortlist.add(id); vm.edit() } }
            val watched = who >= 0 && who in w.scoutQueue
            Pill(if (watched) "Being watched ✓" else "Watch") { if (!watched) known()?.let { id -> Extras.scout(w, id); vm.toast = "${w.players[id].handle}: your scouts will watch them."; vm.edit() } }
        }
    }
}

/** The best amateur of each other upset of the same cup, to compare with. */
@Composable
private fun OtherUpsets(vm: GameVm, w: World, book: Book?, at: World, s: Screen.CupScout) {
    val t = Catalogue.get(s.titleId)
    val list = remember(w, book, vm.version, s) {
        val (scene, e) = CupScout.edition(w, s.titleId, s.country, s.season) ?: return@remember emptyList()
        OpenCups.matches(e).withIndex().filter { (i, m) -> m.upset && i != s.match }.mapNotNull { (i, m) ->
            val f = (if (book != null) CupScout.fixture(book, m) else CupScout.fixture(w, scene, e, m)) ?: return@mapNotNull null
            val rec = (if (book != null) book.records[f.id] else dev.uem.em.game.BoxStore.cached(w, f.id)) ?: return@mapNotNull null
            val side = if (book != null) (if (book.sides[f.a]?.let { it.scene >= 0 } == true) 0 else 1) else if (OpenCups.team(w, scene, m.winner!!)?.id == f.a) 0 else 1
            CupScout.read(t, rec, side).best.firstOrNull()?.let { Triple(i, f, it) }
        }.sortedByDescending { it.third.worth }.take(6)
    }
    if (list.isEmpty()) return
    Card("The other upsets of this cup") {
        for ((i, f, l) in list) Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) { PlayerLink(at, l.id, size = 14.sp, weight = FontWeight.SemiBold); Facts("  ${t.role(l.role).short}") }
                Row(verticalAlignment = Alignment.CenterVertically) { Facts("against "); if (l.vs >= 0) PlayerLink(at, l.vs, color = Ui.muted, size = 12.sp); Facts(" · ${counted(f.scoreA + f.scoreB, if (t.isMoba) "game" else "map")}") }
            }
            Text("%.2f".format(l.rating), color = Ui.text, fontSize = 14.sp, fontWeight = FontWeight.Bold); HGap(8)
            Pill("Scout") { vm.replace(Screen.CupScout(s.titleId, s.country, s.season, i)) }
        }
    }
}
