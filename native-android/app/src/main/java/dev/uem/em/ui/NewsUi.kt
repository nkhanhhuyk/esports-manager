package dev.uem.em.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.uem.em.core.Dates
import dev.uem.em.model.News
import dev.uem.em.model.World

@Composable
internal fun ForecastTable(w: World, comp:Int, order:List<Int>, review:Boolean) {
    val c=w.comps.getOrNull(comp) ?: return
    CompLink(w,c.id,color=Ui.accent,maxLines=2)
    Note(if (review) "Predicted → Final" else "Predicted finish")
    for ((i,id) in order.withIndex()) {
        val team=w.teams.getOrNull(id) ?: continue
        val pos=if (review) c.placements.indexOf(id) else -1
        val change=when {
            pos<0 -> ""
            pos==i -> " → ${pos+1}"
            pos<i -> " → ${pos+1}  (+${i-pos})"
            else -> " → ${pos+1}  (${i-pos})"
        }
        TeamLink(w,id,label="${i+1}$change · ${team.name}",color=if (pos in 0 until i) Ui.win else Ui.accent,maxLines=2)
    }
}

/** One news story in a list: its headline, a line of it and the date; tapping it opens the article. */
@Composable
fun NewsItem(vm: GameVm, w: World, index: Int, n: News, preview: Boolean = true, more: String = "") {
    Column(Modifier.fillMaxWidth().clickable { vm.go(Screen.NewsArticle(index)) }.padding(vertical = 2.dp)) {
        if (n.milestonePlayer >= 0) PlayerLink(w, n.milestonePlayer, color = Ui.accent, weight = FontWeight.Bold)
        if (n.forecastComp in w.comps.indices) CompLink(w,n.forecastComp,color=Ui.accent,maxLines=3)
        if (n.title == dev.uem.em.mgmt.Headlines.WEEK) n.teamIds.firstOrNull()?.let { TeamLink(w,it,color=Ui.accent) }
        Text(n.title, color = Ui.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        if (preview && n.body.isNotBlank() && n.body != n.title) Text(n.body, color = Ui.muted, fontSize = 12.sp, lineHeight = 16.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Muted(Dates.format(n.day) + if (more.isEmpty()) "" else " · $more", 10)
    }
}

/** A news article: the full story, the teams it is about, and the other news of those days. */
@Composable
fun NewsScreen(vm: GameVm, w: World, index: Int) {
    // Numbered over the whole history (older news is packed; see NewsArchive).
    val n = dev.uem.em.model.NewsArchive.at(w, index)
    val total = dev.uem.em.model.NewsArchive.count(w)
    Workspace(vm, "Headlines", "Related stories", listOf(Screen.Social), .56f, summary = summary@{
        if (n == null) { item { Card { Note("This story is no longer available.") } }; return@summary }
        if (dev.uem.em.mgmt.Spoilers.held(w, n)) { item { CoveredList(vm, w, dev.uem.em.mgmt.Spoilers.series(w).filter { it.day <= n.day && (it.a in n.teamIds || it.b in n.teamIds) }.ifEmpty { dev.uem.em.mgmt.Spoilers.series(w) }, "This story waits", "It is about a result you have not seen.") }; return@summary }
        item {
            Card {
                if (n.milestonePlayer >= 0) PlayerLink(w, n.milestonePlayer, color = Ui.accent, weight = FontWeight.Bold)
                LinkedText(n.title, Ui.text, 20.sp, FontWeight.Bold)
                Muted(Dates.format(n.day), 11)
                Gap(8)
                LinkedText(n.body.ifBlank { n.title }, Ui.text, 14.sp)
                remember(w, vm.version, index) { dev.uem.em.mgmt.CupScout.story(w, n) }?.let { (scene, season, match) -> CardLink("Who made the difference?") { vm.go(Screen.CupScout(scene.titleId, scene.country, season, match)) } }
                if (n.forecastComp in w.comps.indices) {
                    ForecastTable(w,n.forecastComp,n.teamIds,n.title == dev.uem.em.mgmt.Expectations.REVIEW)
                } else if (n.teamIds.isNotEmpty()) {
                    Gap(10)
                    Note("Teams in this story", 11)
                    androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        for (tid in n.teamIds.distinct()) if (tid in w.teams.indices) TeamChip(w, tid, vm, 18.dp)
                    }
                }
            }
        }
    }) {
        if (n != null) item {
            Card("More news") {
                // The stories around it (newest first), and the latest ones.
                val around = (maxOf(0, index - 12) until minOf(total, index + 13)).filter { it != index }.reversed()
                val latest = (total - 1 downTo maxOf(0, total - 15)).filter { it != index && it !in around }
                // A league's expectations: those of the other leagues one by one. Elsewhere a day's are one entry.
                val list = if (dev.uem.em.mgmt.Headlines.kind(w, n) != null) (around + latest).mapNotNull { i -> dev.uem.em.model.NewsArchive.at(w, i)?.let { dev.uem.em.mgmt.Headlines.Item(i, it) } }
                    else dev.uem.em.mgmt.Headlines.fold(w, (around + latest).asSequence(), around.size + latest.size)
                for ((k, item) in list.withIndex()) {
                    NewsItem(vm, w, item.index, item.news, more = item.more)
                    if (k < list.size - 1) Box(Modifier.padding(vertical = 6.dp).fillMaxWidth().height(0.5.dp).background(Ui.line))
                }
            }
        }
    }
}
