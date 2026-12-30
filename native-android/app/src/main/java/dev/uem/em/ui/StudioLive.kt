package dev.uem.em.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.List
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import dev.uem.em.BuildConfig
import dev.uem.em.core.Dates
import dev.uem.em.core.formatMoney
import dev.uem.em.model.World
import dev.uem.em.titles.Catalogue
import kotlinx.coroutines.launch

/** The displayed series score excludes the current game until the replay reaches its end. */
@Composable
internal fun SeriesDesk(w: World, ids:List<Int>, score:IntArray, event:Int, info:String, stage:String, skip:String?, action:()->Unit){
    Row(Modifier.fillMaxWidth().background(ArenaStyle.hero).arenaLines().padding(horizontal=12.dp,vertical=6.dp),
        verticalAlignment=Alignment.CenterVertically) {
        Column(Modifier.weight(1f)){
            Row(Modifier.horizontalScroll(rememberScrollState()),verticalAlignment=Alignment.CenterVertically){
                Kicker(when(stage){"watch"->"Live";"result"->"Final";else->stage},tint=sea)
                HGap(12)
                TeamPic(w.teams[ids[0]],22.dp)
                HGap(6)
                TeamLink(w,ids[0],short=true,color=Color.White,size=16.sp,weight=FontWeight.Black,modifier=Modifier.testTag("arena:live-team"))
                Text(" ${score[0]} – ${score[1]} ",fontWeight=FontWeight.Black,color=sea,fontSize=18.sp)
                TeamLink(w,ids[1],short=true,color=Color.White,size=16.sp,weight=FontWeight.Black)
                HGap(6)
                TeamPic(w.teams[ids[1]],22.dp)
            }
            Row(Modifier.horizontalScroll(rememberScrollState()),verticalAlignment=Alignment.CenterVertically) {
                CompLink(w,event,color=Color.White,size=11.sp)
                Text(info,color=Color(0xFFCAD7F6),fontSize=11.sp)
            }
        }
        if(skip!=null) TextButton(onClick=action) { Text(skip,color=Color.White) }
    }
}

@Composable
internal fun StudioBroadcast(header:@Composable ColumnScope.()->Unit,map:@Composable ()->Unit,rest:@Composable ColumnScope.()->Unit){
    BoxWithConstraints(Modifier.fillMaxSize().background(Ui.bg)){
        val width=maxWidth
        val height=maxHeight
        when {
            width>=650.dp && width>height*1.55f -> {
                val side=minOf(height,width-310.dp)
                Row(Modifier.fillMaxSize()){
                    Box(Modifier.width(side).fillMaxHeight().background(ink),contentAlignment=Alignment.Center){map()}
                    Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState())){
                        header()
                        HorizontalDivider(color=Ui.line)
                        rest()
                    }
                }
            }
            width>=650.dp -> Column(Modifier.fillMaxSize()){
                // Put the broadcast across the full top edge, then separate field and desk.
                Column(Modifier.fillMaxWidth().heightIn(max=height*.34f).background(Ui.card)
                    .verticalScroll(rememberScrollState()).padding(vertical=6.dp),content=header)
                Row(Modifier.weight(1f).fillMaxWidth()){
                    val side=minOf(width*.55f,width-300.dp)
                    Box(Modifier.fillMaxHeight().width(side).background(ink).verticalScroll(rememberScrollState()),
                        contentAlignment=Alignment.TopCenter){map()}
                    Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),content=rest)
                }
            }
            else -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())){
                Column(Modifier.fillMaxWidth().background(Ui.card).padding(vertical=6.dp),content=header)
                Box(Modifier.fillMaxWidth().background(ink).padding(6.dp)){map()}
                rest()
            }
        }
    }
}


/** Inspect without changing the career back stack, exposing transfer actions or simulating time. */
@Composable
internal fun LiveProfile(w: World, live: LiveMatch, page: Screen, close: () -> Unit) {
    androidx.compose.ui.window.Dialog(onDismissRequest = close) {
        Column(Modifier.fillMaxWidth().clip(Ui.shape).background(Ui.card).testTag("arena:inspection")) {
            Row(Modifier.fillMaxWidth().background(ArenaStyle.hero).arenaLines().padding(start = 14.dp),
                verticalAlignment = Alignment.CenterVertically) {
                ArenaMark(22.dp)
                HGap(6)
                Kicker("Match centre", Modifier.weight(1f), sea)
                TextButton(onClick = close) { Text("Close", color = Color.White) }
            }
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                when (page) {
                    is Screen.Player -> {
                        val p = w.players[page.id]
                        val title = Catalogue.get(p.titleId)
                        PlayerPic(p, 64.dp)
                        PlayerLink(w, p.id, size = 22.sp, weight = FontWeight.Black, maxLines = 2)
                        if (p.teamId >= 0) TeamLink(w, p.teamId, color = Ui.accent, maxLines = 2)
                        Text(p.roles.joinToString(" / ") { title.role(it).name }, color = Ui.text)
                        KV("Age", Dates.ageAt(p.birth, w.day).toString())
                        KV("Current ability", dev.uem.em.sim.Scale.text(p.ca, 1))
                    }
                    is Screen.Team -> {
                        val team = w.teams[page.id]
                        TeamPic(team, 56.dp)
                        TeamLink(w, team.id, size = 20.sp, weight = FontWeight.Black, maxLines = 3)
                        if (team.orgId >= 0) OrgLink(w, team.orgId, color = Ui.accent, maxLines = 2)
                        KV("Elo", team.elo.toInt().toString())
                        val side = live.series.teams.indexOfFirst { it.id == team.id }
                        val lineup = if (side >= 0) live.series.lineups[side].toList() else team.lineup.toList()
                        StudioLineup(w, team, lineup)
                    }
                    is Screen.Org -> {
                        val at = dev.uem.em.gen.Brands.now(w, page.id)
                        OrgLink(w, at, size = 20.sp, weight = FontWeight.Black, maxLines = 3)
                        for (id in w.orgs[at].teams) Row(verticalAlignment = Alignment.CenterVertically) {
                            TitleTag(w.teams[id].titleId)
                            HGap(8)
                            TeamLink(w, id, color = Ui.accent, maxLines = 2)
                        }
                    }
                    is Screen.Comp -> {
                        val c = w.comps[page.id]
                        TitleTag(c.titleId)
                        CompLink(w, c.id, size = 20.sp, weight = FontWeight.Black, maxLines = 3)
                        Kicker("Season ${dev.uem.em.mgmt.Legacy.yearOf(c.name, c.season)}")
                        for (stage in c.stages) Text(stage.name, color = Ui.text, fontSize = 13.sp)
                    }
                    else -> Text(screenTitle(w, page), color = Ui.text)
                }
            }
        }
    }
}

@Composable
internal fun StudioLineup(w: World, team: dev.uem.em.model.Team, lineup: List<Int>) {
    for ((slot, role) in Catalogue.get(team.titleId).lineupRoles.withIndex()) {
        val player = w.players.getOrNull(lineup.getOrNull(slot) ?: -1) ?: continue
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Kicker(role.short, Modifier.width(52.dp))
            PlayerPic(player, 30.dp)
            HGap(8)
            PlayerLink(w, player.id, size = 14.sp, weight = FontWeight.Bold, maxLines = 2, modifier = Modifier.weight(1f))
            Ovr(player.ca, 1, 12)
        }
    }
}

@Composable
internal fun FixtureScore(w: World, f: dev.uem.em.model.Fixture) {
    Column(Modifier.fillMaxWidth().clip(Ui.shape).background(ArenaStyle.club).arenaLines().padding(12.dp)) {
        val covered = dev.uem.em.mgmt.Spoilers.hidden(w, f.id)
        Kicker(if (covered) "Result covered" else if (f.done) "Final" else "VS   /   " + Dates.short(f.day), tint = sea)
        for ((side, id) in listOf(f.a, f.b).withIndex()) {
            if (side > 0) HorizontalDivider(color = Color.White.copy(alpha = .23f))
            Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                val team = w.teams.getOrNull(id)
                val tint = if (f.done && !covered && f.winner == id) sea else Color.White
                if (team == null) Text("TBD", Modifier.weight(1f), color = Color.White)
                else {
                    Box(Modifier.clickable { Links.go?.invoke(Screen.Team(id)) }) { TeamPic(team, 40.dp) }
                    HGap(10)
                    Column(Modifier.weight(1f)) {
                        TeamLink(w, id, color = tint, weight = FontWeight.Black, size = 16.sp, maxLines = 3)
                        val strength = dev.uem.em.sim.Scale.text(dev.uem.em.sim.Lineups.strength(w, team), 1)
                        TeamLink(w, id, label = "Strength $strength · Elo ${team.elo.toInt()}",
                            color = Color.White, size = 11.sp, maxLines = 2)
                    }
                }
                if (f.done) Text(if (covered) "?" else (if (side == 0) f.scoreA else f.scoreB).toString(), color = tint,
                    fontSize = 30.sp, fontWeight = FontWeight.Black)
            }
        }
    }
}

/** Only the name opens a profile. The row and portrait retain their camera controls. */
@Composable
internal fun BroadcastTeam(
    w: World, id: Int, label: String, color: Color, fontSize: TextUnit = TextUnit.Unspecified,
    fontWeight: FontWeight? = null, modifier: Modifier = Modifier,
) {
    if (arena) TeamLink(w, id, label = label, color = color, size = fontSize, weight = fontWeight,
        maxLines = Int.MAX_VALUE, modifier = modifier)
    else Text(label, color = color, fontSize = fontSize, fontWeight = fontWeight, modifier = modifier)
}

@Composable
internal fun BroadcastPlayer(
    w: World, id: Int, label: String, color: Color, fontSize: TextUnit, fontWeight: FontWeight? = null,
    modifier: Modifier = Modifier, maxLines: Int = Int.MAX_VALUE, overflow: TextOverflow = TextOverflow.Clip,
) {
    if (arena) PlayerLink(w, id, label = label, color = color, size = fontSize, weight = fontWeight,
        maxLines = maxLines, modifier = modifier)
    else Text(label, color = color, fontSize = fontSize, fontWeight = fontWeight, modifier = modifier,
        maxLines = maxLines, overflow = overflow)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RoundElimination(w: World, killer: Int, victim: Int, assist: Int, weapon: String, color: Color) {
    FlowRow(Modifier.fillMaxWidth()) {
        PlayerLink(w, killer, color = color, size = 12.sp)
        Text(" [$weapon] ", color = color, fontSize = 12.sp)
        PlayerLink(w, victim, color = color, size = 12.sp)
        if (assist >= 0) {
            Text(" (assist ", color = color, fontSize = 12.sp)
            PlayerLink(w, assist, color = color, size = 12.sp)
            Text(")", color = color, fontSize = 12.sp)
        }
    }
}
