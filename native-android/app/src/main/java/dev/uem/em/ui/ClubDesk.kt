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

import dev.uem.em.model.Team
import dev.uem.em.model.Player
import dev.uem.em.mgmt.Roles
import dev.uem.em.mgmt.Prep

/** Career, creation and archive are separate sections, with the last game first. */
@Composable
internal fun CareerLibrary(play:LazyListScope.()->Unit,create:LazyListScope.()->Unit,archive:LazyListScope.()->Unit) {
    Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
        if (!arena) {
            LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(bottom=24.dp)) { play(); create(); archive() }
        } else StudioSpread(.46f,left={
            item { ArenaCover(Modifier.fillMaxWidth(),false) }
            play()
        },right={create(); archive()})
    }
}

@Composable
internal fun ClubDesk(vm: GameVm, w: World, teams: List<Team>,
    figures:@Composable ()->Unit, road:@Composable ()->Unit, calendar:@Composable ()->Unit,
    division:@Composable (Team)->Unit, board:@Composable ()->Unit, inbox:@Composable ()->Unit, news:@Composable ()->Unit) {
    val org=w.orgs[w.userOrg]
    val lead=teams.firstOrNull()
    val brief:LazyListScope.()->Unit={
        item("identity") {
            Row(Modifier.fillMaxWidth().padding(14.dp),verticalAlignment=Alignment.CenterVertically) {
                if(lead!=null) Box(Modifier.clickable { vm.go(Screen.Org(org.id)) }) { OrgPic(w,org,46.dp) }
                HGap(10)
                Column(Modifier.weight(1f)) {
                    Kicker("Season ${w.season}    /    ${Roles.LABEL[w.role] ?: "Manager"}",tint=Ui.accent)
                    OrgLink(w,org.id,size=26.sp,weight=FontWeight.Black,maxLines=2)
                    Row(Modifier.horizontalScroll(rememberScrollState())) {
                        for (team in teams.distinctBy { it.titleId }) TitleTag(team.titleId)
                    }
                }
                Column(Modifier.clickable {vm.go(Screen.Finances)},horizontalAlignment=Alignment.End){
                    Kicker("Balance")
                    Text(formatMoney(org.balance),fontSize=18.sp,fontWeight=FontWeight.Black,color=if(org.balance<0) Ui.loss else Ui.text)
                }
            }
        }
        item("resume") { ResumeLiveCard(vm,w) }
        item("new") { WhatsNewCard(vm) }
        item("fixture") { MatchTicket(vm,w) }
        item("shortcuts") { QuickActions(vm,w) }
        if (w.covered.isNotEmpty()) item("covered") { CoveredHomeCard(vm,w) }
        item("national") { NationalCard(vm,w) }
        item("pickem") { PickemCard(vm,w,null) }
        for (team in teams) if (dev.uem.em.mgmt.AmateurJobs.runs(w,team)) item("road-${team.id}") { RoadHomeCard(vm,w,team) }
        for (team in teams) if (dev.uem.em.mgmt.FirstPro.open(w,team)!=null) item("first-${team.id}") { FirstProCard(vm,w,team) }
        for (team in teams) if (dev.uem.em.mgmt.Pioneers.fresh(w,team)!=null) item("pioneers-${team.id}") { PioneerHomeCard(vm,w,team) }
        item("custom") { DashboardPanel(vm,w) }
        if (widget(w,"impact")) item("impact") { PatchImpactCard(vm, w, teams) }
    }
    val matches:LazyListScope.()->Unit={
        if (widget(w,"upcoming")) item("upcoming") { calendar() }
        if (widget(w,"road")) item("road") { road() }
        for(t in teams) item("club-${t.id}") { division(t) }
        if (widget(w,"followed")) item("followed") {FollowedCard(vm,w)}
    }
    val office:LazyListScope.()->Unit={
        if (widget(w,"figures")) item("figures") {figures()}
        if (widget(w,"messages")) item("messages") {inbox()}
        if (widget(w,"board")) item("board") {board()}
        if (widget(w,"headlines")) item("headlines") {news()}
        if (widget(w,"guide")) item("guide") { TipCard(vm,w) }
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        if(maxWidth>=680.dp) StudioSpread(.52f,left={brief(); if(lead!=null) item { StartingFive(w,lead) }; matches()},right=office)
        else LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(bottom=24.dp)) {
            brief()
            if(lead!=null) item { StartingFive(w,lead) }
            office()
            matches()
        }
    }
}

@Composable
private fun MatchTicket(vm:GameVm,w:World) {
    val f=nextUserFixture(w)
    Column(Modifier.padding(horizontal=10.dp).fillMaxWidth().clip(Ui.shape).stadium().padding(14.dp)) {
        if (f==null && dev.uem.em.comp.Season.over(w)) {
            Kicker("Season ${w.season}",tint=sea)
            Text("The season is over",color=Color.White,fontSize=24.sp,fontWeight=FontWeight.Black)
            Text(offSeasonText(w),color=Color.White,fontSize=13.sp)
            Gap()
            PrimaryButton("Go to 1 January",Icons.Rounded.PlayArrow,container=sea,content=ink){vm.advance(GameVm.Span.SEASON_END)}
            return@Column
        }
        if (f==null) {
            Kicker("Next fixture",tint=sea)
            Text("Waiting for the draw",color=Color.White,fontSize=24.sp,fontWeight=FontWeight.Black)
            Text("No match scheduled. Continue the calendar or check your qualification route.",color=Color.White,fontSize=13.sp)
            Gap()
            PrimaryButton("Continue",Icons.Rounded.PlayArrow,container=sea,content=ink){vm.advance(GameVm.Span.NEXT_MATCH)}
            return@Column
        }
        val mine=if(w.isMine(f.a)) f.a else f.b
        val due=f.day<=w.day+1
        val coach=dev.uem.em.mgmt.NationalJobs.mayPlay(w,f)
        val plan=Prep.planFor(w,f.id,mine)
        Row(verticalAlignment=Alignment.CenterVertically) {
            TitleTag(w.teams[mine].titleId)
            HGap(6)
            CompLink(w,f.compId,color=Color.White,size=12.sp,weight=FontWeight.Bold,maxLines=2,modifier=Modifier.weight(1f))
            HGap(8)
            Kicker(whenText(w,f.day),tint=sea)
        }
        @Composable fun opponent(id:Int,mod:Modifier) {
            Column(mod.clickable(enabled=id>=0){vm.go(Screen.Team(id))},horizontalAlignment=Alignment.CenterHorizontally){
                val t=w.teams.getOrNull(id)
                if(t!=null) {
                    TeamPic(t,62.dp)
                    Gap(6)
                    Text(t.name,color=Color.White,fontSize=16.sp,lineHeight=18.sp,fontWeight=FontWeight.Black,textAlign=TextAlign.Center)
                    Kicker("Elo ${t.elo.toInt()}",tint=Color(0xFFB9D1FF))
                } else Text("TBD",color=Color.White)
            }
        }
        Row(Modifier.fillMaxWidth().padding(vertical=17.dp),verticalAlignment=Alignment.CenterVertically) {
            opponent(f.a,Modifier.weight(1f))
            Column(Modifier.padding(horizontal=8.dp).clickable {vm.go(Screen.Match(f.id))},horizontalAlignment=Alignment.CenterHorizontally) {
                Text("VS",color=sea,fontStyle=FontStyle.Italic,fontSize=32.sp,fontWeight=FontWeight.Black)
                Kicker("BO${f.bestOf}",tint=Color.White)
            }
            opponent(f.b,Modifier.weight(1f))
        }
        Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
            PrimaryButton(if(!due) "Go to match day" else if(coach) "Play live" else "Watch live",Icons.Rounded.PlayArrow,Modifier.weight(1f),sea,ink){
                if(due) vm.startLive(f.id) else vm.advance(GameVm.Span.NEXT_MATCH)
            }
            if(due) SecondaryButton("Simulate",color=Color.White) {vm.advance(GameVm.Span.DAY)}
        }
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
            TextButton(onClick={vm.go(Screen.Prepare(f.id))}){Text("Prepare",color=sea,fontWeight=FontWeight.Bold)}
            Text("Plan · "+(plan?.let{Prep.LABEL[it.emphasis]} ?: "none yet"),fontSize=12.sp,color=Color.White)
        }
        Text(if(coach) "Play live to draft or veto maps and watch each game in 2D." else "Your head coach drafts and plays. Watch from the box in 2D.",
            fontSize=11.sp,lineHeight=14.sp,color=Color(0xFFCBD9FA))
    }
}

@Composable
internal fun StartingFive(w:World,team:Team) {
    val t=Catalogue.get(team.titleId)
    Column(Modifier.padding(10.dp).fillMaxWidth().clip(Ui.shape).background(Ui.card)) {
        Row(Modifier.fillMaxWidth().padding(12.dp),verticalAlignment=Alignment.CenterVertically){
            TeamPic(team,24.dp)
            HGap(8)
            TeamLink(w,team.id,size=16.sp,weight=FontWeight.Black,modifier=Modifier.weight(1f))
            TitleTag(t.id)
        }
        BoxWithConstraints(Modifier.fillMaxWidth().background(Ui.card2).arenaLines(Ui.accent)) {
        // (Where they do not fit side by side, as in the narrow column of a club's page on a wide screen, one under the other: the last was out of sight.)
        if (maxWidth < (74 * t.lineupRoles.size + 10).dp) Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)) {
            for ((i, r) in t.lineupRoles.withIndex()) {
                val p = w.players.getOrNull(team.lineup.getOrNull(i) ?: -1)
                Row(Modifier.fillMaxWidth().then(if (p != null) Modifier.clickable { Links.go?.invoke(Screen.Player(p.id)) } else Modifier).padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Kicker(r.short, Modifier.width(44.dp), Ui.accent)
                    if (p == null) Text("Vacant", color = Ui.muted, fontSize = 12.sp)
                    else {
                        PlayerPic(p, 30.dp)
                        HGap(8)
                        PlayerLink(w, p.id, size = 13.sp, weight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Ovr(p.ca, 1, 12)
                    }
                }
            }
        } else Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(6.dp),
            horizontalArrangement=Arrangement.spacedBy(2.dp)) {
            for ((i,r) in t.lineupRoles.withIndex()) {
                val p=w.players.getOrNull(team.lineup.getOrNull(i) ?: -1)
                Column(Modifier.width(72.dp).then(if(p!=null) Modifier.clickable {Links.go?.invoke(Screen.Player(p.id))} else Modifier).padding(vertical=5.dp),
                    horizontalAlignment=Alignment.CenterHorizontally) {
                    Kicker(r.short,tint=Ui.accent)
                    Gap(3)
                    if(p==null) Text("Vacant",color=Ui.muted,fontSize=11.sp)
                    else {
                        PlayerPic(p,46.dp)
                        PlayerLink(w,p.id,size=11.sp,weight=FontWeight.Bold,maxLines=2)
                        Ovr(p.ca,1,12)
                    }
                }
            }
        }
        }
    }
}

@Composable
internal fun DirectoryIndex(vm:GameVm,sections:List<Pair<String,List<MoreEntry>>>,gameActions:LazyListScope.()->Unit) {
    val state=rememberLazyListState()
    val scope=rememberCoroutineScope()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val across = if (maxWidth >= 680.dp) 2 else 1
        Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(10.dp)) {
            for((i,section) in sections.withIndex()) {
                val target=sections.take(i).sumOf { (it.second.size + across - 1) / across + 1 }
                Pill(section.first,Ui.accentSoft,Ui.accent){scope.launch {state.scrollToItem(target)}}
            }
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth(),state=state,contentPadding=PaddingValues(bottom=16.dp)){
            sections.forEachIndexed { i,(name,entries) ->
                item { Kicker("0${i+1}   /   $name",Modifier.padding(16.dp),Ui.accent) }
                items(entries.chunked(across)) { group ->
                    Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        for (e in group) DirectoryEntry(vm, e, Modifier.weight(1f))
                        if (group.size < across) Spacer(Modifier.weight(1f))
                    }
                }
            }
            gameActions()
        }
        }
    }
}

@Composable
private fun DirectoryEntry(vm: GameVm, e: MoreEntry, modifier: Modifier) {
    Row(modifier.clip(Ui.shape).background(Ui.card).clickable {vm.go(e.screen)}.padding(14.dp),
        verticalAlignment=Alignment.CenterVertically){
        IconBadge(e.icon,e.tint,38.dp)
        HGap(14)
        Column(Modifier.weight(1f)){
            Text(e.title,fontSize=16.sp,fontWeight=FontWeight.Bold,color=Ui.text)
            Text(e.sub,fontSize=12.sp,color=Ui.muted)
        }
        CountBubble(e.badge)
        Text(" ›",fontSize=24.sp,color=Ui.accent)
    }
}

/** The portrait stays independent of the editor permission and photo policy at its call site. */
@Composable
internal fun Passport(category:String, classic:Modifier, portrait:@Composable ()->Unit, info:@Composable ColumnScope.()->Unit) {
    if (!arena) {
        Row(classic,verticalAlignment=if(category=="Club" || category=="Competition") Alignment.CenterVertically else Alignment.Top){
            portrait()
            HGap(if(category=="Club"||category=="Competition")12 else 14)
            Column(Modifier.weight(1f),content=info)
        }
        return
    }
    Column(Modifier.fillMaxWidth().padding(10.dp).clip(Ui.shape).background(Ui.card)) {
        Box(Modifier.fillMaxWidth().stadium().padding(vertical=12.dp),contentAlignment=Alignment.Center) {
            Kicker(category,Modifier.align(Alignment.TopStart).padding(start=12.dp),sea)
            Box(Modifier.background(Color.White.copy(.15f),CircleShape).padding(5.dp)
                .border(1.dp,Color.White.copy(.55f),CircleShape).padding(4.dp)) {portrait()}
        }
        Column(Modifier.fillMaxWidth().padding(14.dp),verticalArrangement=Arrangement.spacedBy(3.dp),content=info)
    }
}

@Composable
internal fun ScoutingChart(p: Player, moba:Boolean, showAttributes: () -> Unit) {
    val skills=dev.uem.em.model.Attrs.summaries(p.attrs).filter { it.first != (if (moba) "Shooter" else "MOBA") }
    val accent=Ui.accent
    val line=Ui.line
    Card("Skill profile", right = { CardLink("Attributes", showAttributes) }) {
        Row(Modifier.clickable(onClickLabel = "View attributes", onClick = showAttributes),
            verticalAlignment=Alignment.CenterVertically) {
            Canvas(Modifier.weight(.9f).aspectRatio(1f).padding(5.dp)) {
                val r=size.minDimension/2
                fun point(i:Int,scale:Float):Offset {
                    val a=i*Math.PI*2/skills.size - Math.PI/2
                    return center+Offset(kotlin.math.cos(a).toFloat(),kotlin.math.sin(a).toFloat())*(r*scale)
                }
                fun polygon(value:(Int)->Float)=Path().apply {
                    for(i in skills.indices){
                        val pt=point(i,value(i))
                        if(i==0) moveTo(pt.x,pt.y) else lineTo(pt.x,pt.y)
                    }
                    close()
                }
                for(i in 1..4) drawPath(polygon {i/4f},line,style=Stroke(1.dp.toPx()))
                for(i in skills.indices) drawLine(line,center,point(i,1f),1.dp.toPx())
                val area=polygon { (skills[it].second/100).toFloat().coerceIn(0f,1f) }
                drawPath(area,accent.copy(.26f))
                drawPath(area,accent,style=Stroke(1.5.dp.toPx()))
                for(i in skills.indices) drawCircle(accent,2.5.dp.toPx(),point(i,skills[i].second.toFloat()/100))
            }
            HGap(10)
            Column(Modifier.weight(1.1f)){
                for((name,v) in skills) Row(verticalAlignment=Alignment.CenterVertically) {
                    Text(name,color=Ui.muted,fontSize=11.sp,modifier=Modifier.weight(1f))
                    Ovr(v,size=12)
                }
            }
        }
    }
}
