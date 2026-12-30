package dev.uem.em.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.uem.em.model.Fixture
import dev.uem.em.model.GameRecord
import dev.uem.em.model.World
import dev.uem.em.sim.MatchStory
import dev.uem.em.sim.ReplayCodec
import dev.uem.em.titles.TitleDef

/*
 * The written commentary of a match: the "Commentary" tab of the match page and of the live viewer. A game that was watched is told from its recorded events
 * (Commentary), every other one from its box score (sim.MatchStory).
 */
internal object CommentaryPage {
    /** A game from the draft to the last word. */
    fun game(w: World, t: TitleDef, f: Fixture, gi: Int, games: List<GameRecord>): List<MatchStory.Chapter> {
        val g = games[gi]
        val rp = g.replay ?: return MatchStory.tell(w, t, f, gi, games)
        val teams = arrayOf(w.teams[f.a], w.teams[f.b])
        val ev = ReplayCodec.events(rp, t, w)
        val (before, after) = MatchStory.frame(w, t, f, gi, games)
        fun told(l: Commentary.Line, mark: String) = MatchStory.Told(l.t, mark, l.text, l.side, l.big)
        val middle = if (t.isMoba) {
            val lines = Commentary.moba(w, t, g, ev, teams)
            val (a, b) = if (t.id == "lol" || t.id == "dota2") 15 * 60 to 27 * 60 else 6 * 60 to 12 * 60
            listOf("Early game" to lines.filter { it.t <= a }, "Middle game" to lines.filter { it.t in a + 1..b }, "Late game" to lines.filter { it.t > b })
                .filter { it.second.isNotEmpty() }.map { (h, l) -> MatchStory.Chapter(h, l.map { told(it, MatchStory.clock(it.t)) }) }
        } else {
            val half = t.tactical?.half ?: 12; val most = ((t.tactical?.roundsToWin ?: 13) - 1) * 2
            var round = 0
            Commentary.shooter(w, t, ev, teams).map { l -> val head = l.text.startsWith("Round "); if (head) round++; round to told(l, if (head) "R$round" else "") }
                .groupBy { (n, _) -> if (n > most) "Overtime" else if (n > half) "Second half" else "First half" }.map { (h, l) -> MatchStory.Chapter(h, l.map { it.second }) }
        }
        return listOf(before) + middle + after
    }

    /** A series in short: of every game the moments a caster shouts and how it ended. */
    fun series(w: World, t: TitleDef, f: Fixture, games: List<GameRecord>): List<MatchStory.Chapter> = games.indices.map { gi ->
        val all = game(w, t, f, gi, games)
        val g = games[gi]
        val end = if (t.isMoba) "in ${MatchStory.clock(g.duration)}" else "${maxOf(g.score[0], g.score[1])}–${minOf(g.score[0], g.score[1])}"
        MatchStory.Chapter("${if (t.isMoba) "Game" else t.mapName(g.mapId)}${if (t.isMoba) " ${gi + 1}" else ""}: ${w.teams[if (g.winner == 0) f.a else f.b].short} $end",
            all.first().lines.take(1) + all.drop(1).dropLast(1).flatMap { it.lines }.filter { it.big } + all.last().lines.drop(1))
    }
}

/** One line: when, for whom, what. */
@Composable
private fun ToldRow(w: World, f: Fixture, l: MatchStory.Told, wide: Boolean, first: Boolean, colors: List<Color>) =
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.Top) {
        if (wide) Text(l.mark, color = Ui.muted, fontSize = 12.sp, modifier = Modifier.width(44.dp).padding(top = 1.dp))
        Box(Modifier.padding(top = 6.dp).size(7.dp).background(if (l.side in 0..1) colors[l.side] else Color.Transparent, CircleShape))
        HGap(8)
        LinkedText(l.text, Ui.text, if (l.big) 14.sp else 13.sp, if (l.big) FontWeight.Bold else null, clubs = listOf(f.a, f.b))
    }

/** A game's chapters as cards of the page's list; only the lines on screen exist. */
internal fun LazyListScope.commentary(w: World, f: Fixture, g: GameRecord?, chapters: List<MatchStory.Chapter>) {
    // (The first team is blue on the page of a game it plays on the blue side.)
    val colors = if (g != null && g.blue == 1) listOf(Ui.red, Ui.blue) else listOf(Ui.blue, Ui.red)
    for ((c, chapter) in chapters.withIndex()) {
        val marks = chapter.lines.any { it.mark.isNotEmpty() }
        longCard("told-$c", chapter.title, chapter.lines.size, { it }) { i -> ToldRow(w, f, chapter.lines[i], marks, i == 0, colors) }
    }
    if (g == null || g.replay == null) item(key = "told-note") {
        Box(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
            Note(if (g == null) "The big moments of every game. Each game's own tab tells all of it."
                else "Written from the box score: the firsts, the gold, the objectives, the rounds and everybody's numbers are the real ones, the minutes in between are told as they can have been. Matches you watch are told from what was seen.", 11)
        }
    }
}

/** The live viewer's commentary: everything said so far, the newest line on top. */
@Composable
internal fun RunningCommentary(lines: List<Commentary.Line>, said: Int, side: (Int) -> Color) = Card("Commentary") {
    Box(Modifier.testTag("running-commentary"))
    if (said == 0) Note("Welcome to the broadcast…")
    for (i in said - 1 downTo maxOf(0, said - 60)) key(i) {
        val l = lines[i]; val newest = i == said - 1
        Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.Top) {
            Text(MatchStory.clock(l.t), color = Ui.muted, fontSize = 11.sp, modifier = Modifier.width(38.dp).padding(top = 1.dp))
            Box(Modifier.padding(top = 5.dp).size(7.dp).background(if (l.side in 0..1) side(l.side) else Color.Transparent, CircleShape))
            HGap(6)
            LinkedText(l.text, if (newest) Ui.text else Ui.muted, if (l.big || newest) 14.sp else 13.sp, if (l.big) FontWeight.Bold else null)
        }
    }
}
