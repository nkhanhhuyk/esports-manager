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

import dev.uem.em.model.Player
import dev.uem.em.model.Team
import dev.uem.em.titles.TitleDef

/** Arena page templates. Each route supplies its own tools, result stream and related destinations.
 * The compact and expanded layouts invoke the same slots, including options restricted by a job. */
@Composable
internal fun Workspace(vm:GameVm, title:String, results:String, related:List<Screen>,
    fraction:Float=.37f, bottom:Int=0, summary:LazyListScope.()->Unit, details:LazyListScope.()->Unit) {
    if(!arena){
        LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(bottom=bottom.dp)){summary();details()}
        return
    }
    val world=vm.world
    StudioSpread(fraction,left={
        item {
            Column(Modifier.fillMaxWidth().padding(10.dp).clip(Ui.shape).background(ArenaStyle.hero).arenaLines().padding(14.dp)) {
                Text(title,fontSize=21.sp,lineHeight=24.sp,fontWeight=FontWeight.Black,letterSpacing=(-.5).sp,color=Color.White)
                if(world!=null && related.isNotEmpty()) {
                    Gap(8)
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                        for(page in related) Text(screenTitle(world,page)+"  ↗",color=Color.White,fontSize=12.sp,fontWeight=FontWeight.Bold,
                            modifier=Modifier.clip(RoundedCornerShape(18.dp)).background(Color.White.copy(.15f))
                                .clickable { vm.go(page) }.padding(horizontal=12.dp,vertical=9.dp))
                    }
                }
            }
        }
        summary()
    },right={
        item {
            Row(Modifier.fillMaxWidth().padding(horizontal=14.dp,vertical=10.dp),verticalAlignment=Alignment.CenterVertically){
                Box(Modifier.size(8.dp).background(Ui.accent,CircleShape))
                HGap(8)
                Kicker(results,tint=Ui.text)
                HGap(12)
                HorizontalDivider(Modifier.weight(1f),color=Ui.line)
            }
        }
        details()
    })
}

/** Editors and job selection need the current preview kept next to the active controls. */
@Composable
internal fun Workbench(label:String,modifier:Modifier=Modifier.fillMaxSize(),preview:@Composable ColumnScope.()->Unit,
    tools:@Composable ColumnScope.()->Unit) {
    if(!arena) {
        Column(modifier){preview();tools()}
        return
    }
    BoxWithConstraints(modifier) {
        val previewPanel:@Composable ColumnScope.()->Unit={
            BenchTitle(label)
            preview()
        }
        if(maxWidth>=660.dp) Row(Modifier.fillMaxSize()){
            Column(Modifier.fillMaxHeight().weight(.43f).background(Ui.card2).verticalScroll(rememberScrollState()),content=previewPanel)
            Column(Modifier.fillMaxHeight().weight(.57f),content=tools)
        } else Column(Modifier.fillMaxSize()) {
            // Both groups must still scroll at a large system font or with an open keyboard.
            val limit=this@BoxWithConstraints.maxHeight*.48f
            Column(Modifier.fillMaxWidth().heightIn(max=limit).verticalScroll(rememberScrollState()),content=previewPanel)
            Column(Modifier.fillMaxWidth().weight(1f),content=tools)
        }
    }
}

@Composable
private fun BenchTitle(label:String) {
    Row(Modifier.fillMaxWidth().background(ArenaStyle.hero).arenaLines().padding(14.dp),verticalAlignment=Alignment.CenterVertically){
        ArenaMark(28.dp)
        HGap()
        Kicker(label,tint=Color.White)
    }
}

/**
 * A long introduction above a list: both in one list, so that everything in it is seen and reached on a small or folded screen and with large letters. Only [choice] stays at the top while the list
 * scrolls. (The unfolded screen of the Arena edition has the introduction beside the list.)
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ListWithHead(label:String,modifier:Modifier=Modifier.fillMaxSize(),head:@Composable ColumnScope.()->Unit,choice:@Composable ()->Unit,rows:LazyListScope.()->Unit) {
    BoxWithConstraints(modifier) {
        if(arena && maxWidth>=660.dp) Row(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxHeight().weight(.43f).background(Ui.card2).verticalScroll(rememberScrollState())) { BenchTitle(label); head() }
            Column(Modifier.fillMaxHeight().weight(.57f)) {
                choice()
                LazyColumn(Modifier.fillMaxWidth().weight(1f),contentPadding=PaddingValues(bottom=16.dp),content=rows)
            }
        } else LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(bottom=16.dp)) {
            item(key="head") { Column { if(arena) BenchTitle(label); head() } }
            stickyHeader(key="choice") { Box(Modifier.fillMaxWidth().background(Ui.bg)) { choice() } }
            rows()
        }
    }
}

/** Quick side by side inspection without disturbing the existing sort, filters or offer sheet. */
@Composable
internal fun ScoutBench(vm:GameVm,w:World,pool:List<Player>,book:FitBook?=null){
    if(pool.isEmpty()) return
    var a by rememberSaveable { mutableIntStateOf(-1) }
    var b by rememberSaveable { mutableIntStateOf(-1) }
    val first=w.players.getOrNull(a)
    val second=w.players.getOrNull(b)
    Card("Compare",right={
        if(first!=null && second!=null) CardLink("Full report"){vm.go(Screen.Compare(a,b))}
    }) {
        Text("Pin two players. Tap a name to open their profile.",fontSize=12.sp,color=Ui.muted)
        Gap(6)
        LazyRow(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){
            items(pool,key={it.id}) {p->
                val on=p.id==a || p.id==b
                Column(Modifier.width(100.dp).clip(Ui.shape).background(if(on) Ui.accentSoft else Ui.card2).padding(7.dp),
                    horizontalAlignment=Alignment.CenterHorizontally){
                    PlayerPic(p,40.dp)
                    PlayerLink(w,p.id,size=12.sp,weight=FontWeight.Bold,maxLines=2)
                    Text(if(on) "Unpin" else "Pin",fontWeight=FontWeight.Bold,fontSize=12.sp,color=Ui.accent,
                        modifier=Modifier.fillMaxWidth().clickable {
                            when(p.id) {
                                a -> {a=b;b=-1}
                                b -> b=-1
                                else -> if(a<0) a=p.id else b=p.id
                            }
                        }.padding(vertical=8.dp),textAlign=TextAlign.Center)
                }
            }
        }
        if(first!=null) {
            Gap(10)
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                for(p in listOfNotNull(first,second)) Column(Modifier.weight(1f).background(Ui.card2,Ui.shape).padding(10.dp)){
                    PlayerLink(w,p.id,size=14.sp,weight=FontWeight.Black,maxLines=2)
                    Text("CA ${dev.uem.em.sim.Scale.text(p.ca,1)}",color=OvrStyle.color(p.ca),fontSize=14.sp)
                    Text("Age ${Dates.ageAt(p.birth,w.day)}",fontSize=12.sp,color=Ui.text)
                    Text(formatMoney(dev.uem.em.mgmt.Economy.marketValue(w,p)),fontSize=12.sp,color=Ui.muted)
                    book?.get(p.id)?.let { c ->
                        Text("Lineup synergy ${dev.uem.em.sim.LineupFit.percent(c.synergy)}",fontSize=12.sp,color=fitColor(c.synergy))
                        c.covers?.let { Text("Brings ${it.lowercase()}",fontSize=12.sp,color=Ui.gold) }
                    }
                    Text("Remove",color=Ui.accent,fontSize=12.sp,modifier=Modifier.clickable {
                        if(p.id==a) a=b
                        b=-1
                    }.padding(vertical=6.dp))
                }
            }
        }
    }
}

@Composable
internal fun PositionBoard(w:World,team:Team,t:TitleDef,pick:(Int)->Unit) {
    for ((slot,role) in t.lineupRoles.withIndex()){
        val p=w.players.getOrNull(team.lineup.getOrNull(slot) ?: -1)
        Row(Modifier.fillMaxWidth().padding(vertical=3.dp).clip(Ui.shape).background(Ui.card2)
            .clickable {pick(slot)}.padding(10.dp),verticalAlignment=Alignment.CenterVertically){
            Column(horizontalAlignment=Alignment.CenterHorizontally){
                Kicker(role.short,tint=Ui.accent)
                if(p!=null) PlayerPic(p,52.dp)
            }
            HGap(12)
            if(p==null) Text("Choose player",fontSize=14.sp,color=Ui.accent)
            else Column(Modifier.weight(1f)){
                PlayerLink(w,p.id,size=16.sp,weight=FontWeight.Black,maxLines=2)
                if(p.mainRole!=role.id) Text("Usually ${t.role(p.mainRole).short}",color=Ui.gold,fontSize=11.sp)
                val fit=dev.uem.em.sim.Ratings.effectiveness(p,t,role)
                Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                    @Composable fun measure(label:String,value:String,color:Color) {
                        Column { Kicker(label); Text(value,color=color,fontSize=14.sp,fontWeight=FontWeight.Bold) }
                    }
                    measure("Fit","%.1f".format(fit),Rate.color(fit))
                    measure("CA",dev.uem.em.sim.Scale.text(p.ca),Ui.text)
                    measure("Form",dev.uem.em.core.plusMinus(p.form),if(p.form>=0) Ui.win else Ui.loss)
                    measure("Fatigue","%.0f".format(p.fatigue),if(p.fatigue>60) Ui.loss else Ui.text)
                }
                if(p.injuryUntil>w.day) Text("Injured",color=Ui.loss,fontSize=12.sp)
                Gap(4)
                Bar(fit,color=Rate.color(fit),h=4.dp)
            }
        }
    }
}
