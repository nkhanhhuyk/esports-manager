package dev.uem.em.ui

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.uem.em.comp.Unions
import dev.uem.em.core.counted
import dev.uem.em.core.ordinal
import dev.uem.em.data.GameData
import dev.uem.em.mgmt.Amateur
import dev.uem.em.model.Competition
import dev.uem.em.model.World
import dev.uem.em.titles.Catalogue
import kotlin.math.roundToInt

/**
 * Where a league's clubs come from, how close a country is to a league of its own, which league it could join and when a joint league parts again
 * ([Unions]). Nothing for a league of one country about which nobody talks.
 */
@Composable
internal fun LeagueTiesCard(vm: GameVm, w: World, c: Competition) {
    val l = w.leagues.getOrNull(c.leagueId)?.takeIf { c.season == w.season && it.until == 0 && !it.academy } ?: return
    val v = steadyReport(vm, w, "ties:${l.id}") { Unions.view(w, l) } ?: return
    if (v.shares.isEmpty() && v.talks.isEmpty() && v.announced == null && v.sides == null) return
    val game = Catalogue.get(l.titleId).short
    Card(if (v.shares.isEmpty()) "The league's future" else "Where its clubs come from") {
        for (s in v.shares) Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
            NationLink(l.titleId, s.country, modifier = Modifier.weight(1f))
            Muted(counted(s.clubs.size, "club"), 12)
        }
        v.announced?.let { Gap(6); LinkedText("From ${it.effective}: ${if (it.text.startsWith("The clubs")) it.text.replaceFirstChar { x -> x.lowercase() } else it.text}.", Ui.accent, 13.sp); Note(it.why) }
        v.sides?.let { (a, b) ->
            Gap(6); Heading("One league since ${l.since}")
            Note("${a.name} and ${b.name} play together. They part again when more people watch than when they joined, on both sides, two seasons in a row: the audience was ${v.then.roundToInt()} then and is ${v.now.roundToInt()} now.")
        }
        // The countries with clubs enough: what else it takes.
        if (v.announced == null) for (s in v.shares.filter { it.enough && it.country in v.open }.sortedByDescending { it.ready }.take(2)) {
            Gap(6); Heading("A league for ${GameData.countryInText(s.country)}?")
            val more = Amateur.scene(w, l.titleId, s.country).takeIf { it >= 0 }?.let { Amateur.active(w.amScenes[it]).size } ?: 0
            Condition(true, "Enough clubs: ${s.clubs.size} of ${s.of} here" + if (more > 0) ", ${counted(more, "amateur club")} behind them" else "")
            Condition(s.strong, if (s.strong && s.gap < 20) "Its clubs win the league" else "Its three best clubs are ${kotlin.math.abs(s.gap).toInt()} Elo ${if (s.gap >= 0) "above" else "below"} the three best others" + if (s.strong) "" else " (it takes 20, or most of the last titles)")
            Condition(s.popular, "$game has an audience of ${s.following.toInt()} there" + if (s.popular) "" else " (it takes ${s.needed.toInt()})")
            if (s.years > 0 && s.ready) Note(if (s.years == 1) "All three hold since this season. If they still do at the end of the next one, the clubs can start their own league."
                else "All three hold for the ${ordinal(s.years)} season in a row: the clubs can start their own league any year now.")
        }
        if (v.announced == null) for (t in v.talks) if (t.kind == Unions.JOIN && t.other != null) {
            Gap(6); Heading("Talks with ${t.other.short}")
            Note("Both are weaker and have fewer viewers than the other leagues (${counted(t.years, "season")} so far). After two in a row, ${l.name} and ${t.other.name} can become one league.")
        }
        Explain("How leagues split and join") {
            Note("A country leaves the league it shares when it has enough of the clubs, they are stronger than the others and the game has its audience there, two seasons in a row. The new league stands on the same level and counts for the coefficient by itself; the old one fills up with other clubs of its region.")
            Note("Two neighbouring leagues that are weaker than the rest and have fewer viewers can become one. When both sides have grown, they go back to their old leagues.")
        }
    }
}

@Composable
private fun Heading(text: String) = LinkedText(text, Ui.text, 13.sp, FontWeight.Bold, modifier = Modifier.padding(vertical = 2.dp))

@Composable
private fun Condition(met: Boolean, text: String) = Row(Modifier.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
    Icon(if (met) Icons.Rounded.Check else Icons.Rounded.Close, if (met) "yes" else "not yet", tint = if (met) Ui.win else Ui.muted, modifier = Modifier.size(16.dp))
    HGap(6)
    Text(text, color = if (met) Ui.text else Ui.muted, fontSize = 12.sp)
}
