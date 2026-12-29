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

/** Arena uses one persistent page host even when the device changes posture. */
@Composable
internal fun StudioShell(vm: GameVm, w: World, openMenu: () -> Unit, tabs: List<NavItem>, content: @Composable () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize().background(Ui.bg).windowInsetsPadding(WindowInsets.safeDrawing)) {
        val wide = maxWidth >= 690.dp
        val short = maxHeight < 500.dp
        val destinations = tabs + buildList {
            add(NavItem("Schedule", Icons.Rounded.DateRange, Screen.Schedule))
            if (w.userOrg>=0) add(NavItem("Inbox", Icons.Rounded.Email, Screen.Inbox, w.inbox.count { !it.read }))
            add(NavItem("Stats", Icons.AutoMirrored.Rounded.List, Screen.Stats))
            add(NavItem("Transfers", Icons.Rounded.ShoppingCart, Screen.Transfers))
            add(NavItem("Settings", Icons.Rounded.Settings, Screen.Settings))
        }
        Column(Modifier.fillMaxSize()) {
            DeskHeader(vm,w,openMenu,wide,short)
            if (wide && !short) Destinations(vm,destinations, true)
            Row(Modifier.weight(1f).fillMaxWidth()) {
                if (wide && short) Column(Modifier.width(64.dp).fillMaxHeight().background(Ui.card).verticalScroll(rememberScrollState())) {
                    destinations.forEach { Destination(vm,it,Modifier.fillMaxWidth(),false) }
                }
                Box(Modifier.weight(1f).fillMaxHeight().clipToBounds().testTag("arena:page")) { content() }
            }
            // Keep the results ribbon beside navigation, away from the page's filters and tabs.
            Ribbon(vm,w)
            if (!wide) Destinations(vm,tabs,false)
        }
    }
}

@Composable
private fun DeskHeader(vm: GameVm,w: World,openMenu: () -> Unit,wide: Boolean,short: Boolean) {
    @Suppress("UNUSED_EXPRESSION") vm.version // the date and the match that is due
    val due=dev.uem.em.game.Advance.userFixtureDue(w)
    Column(Modifier.fillMaxWidth().background(Ui.card)) {
        Row(Modifier.fillMaxWidth().heightIn(min=if(short) 48.dp else 56.dp).padding(horizontal=4.dp),
            verticalAlignment=Alignment.CenterVertically) {
            IconButton(onClick=openMenu) { Icon(Icons.Rounded.Menu,"Menu",tint=Ui.text) }
            if (wide) Row(Modifier.clickable { vm.visit(Screen.Home) }.padding(end=18.dp),verticalAlignment=Alignment.CenterVertically) {
                ArenaMark(31.dp,Ui.accent)
                HGap(6)
                Text("ARENA",fontSize=20.sp,letterSpacing=(-1).sp,fontStyle=FontStyle.Italic,fontWeight=FontWeight.Black,color=Ui.text)
            }
            if (vm.canGoBack) IconButton(onClick={ vm.back() }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack,"Back",tint=Ui.accent) }
            Column(Modifier.weight(1f)) {
                // Letters a line holds at the smallest size (see [barTitle]).
                val letters=((androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp-(if(wide) 520 else 250))/5.8f).toInt().coerceAtLeast(16)
                when(val s=vm.screen) {
                    Screen.Home -> Text(if (w.userOrg>=0) "Club desk" else "Spectator",fontWeight=FontWeight.Black,fontSize=19.sp,color=Ui.text)
                    // A long name (an event, a full club name) takes a second line or a smaller size, never "…".
                    is Screen.Player, is Screen.Team, is Screen.Comp, is Screen.Org, is Screen.Staff ->
                        FitText(barTitle(w,s,letters),Ui.text,18.sp,Modifier.clickable { vm.go(s) },min=10.sp,weight=FontWeight.Black,lines=2)
                    is Screen.Match -> {
                        val f=w.fixtures[s.id]
                        Row(Modifier.horizontalScroll(rememberScrollState())) {
                            TeamLink(w,f.a,short=true,size=17.sp,weight=FontWeight.Black)
                            Text(" vs ",color=Ui.muted)
                            TeamLink(w,f.b,short=true,size=17.sp,weight=FontWeight.Black)
                        }
                    }
                    is Screen.Road -> LinkedTitle(screenTitle(w,s),18.sp,FontWeight.Black)
                    else -> FitText(barTitle(w,s,letters),Ui.text,18.sp,min=10.sp,weight=FontWeight.Black,lines=2)
                }
                if (!wide) Text(Dates.format(w.day) + if (vm.unsaved) " •" else "",color=if(vm.unsaved) Ui.gold else Ui.muted,fontSize=11.sp,maxLines=1)
            }
            IconButton(onClick={vm.go(Screen.Search)}) { Icon(Icons.Rounded.Search,"Search",tint=Ui.text) }
            if (wide) Column(Modifier.padding(horizontal=10.dp),horizontalAlignment=Alignment.End) {
                Kicker(Dates.format(w.day,true),tint=Ui.text)
                if(vm.unsaved) Text("Unsaved",color=Ui.gold,fontSize=10.sp)
            }
            val playing=vm.sim!=null
            Row(Modifier.clip(RoundedCornerShape(14.dp)).background(if(playing) Ui.loss else Ui.accent)
                .clickable { if(playing) vm.stop() else vm.advance(GameVm.Span.NEXT_MATCH) }
                .heightIn(min=44.dp).padding(horizontal=if(wide) 16.dp else 12.dp),
                verticalAlignment=Alignment.CenterVertically) {
                val fg=Ui.onAccent
                if(playing) Box(Modifier.size(14.dp).background(fg))
                else Icon(Icons.Rounded.PlayArrow,"Continue to next match",tint=fg)
                if(wide || playing) {
                    // (The play icon has a margin of its own, the stop square has none.)
                    Spacer(Modifier.width(if(playing) 7.dp else 3.dp))
                    Text(if(playing) "Stop" else "Continue",color=fg,fontWeight=FontWeight.Black,fontSize=14.sp)
                }
            }
            SimMenu(vm,w)
        }
        vm.sim?.let { SimBanner(vm,w,it) }
        if(due!=null && vm.sim==null) Row(Modifier.fillMaxWidth().background(Ui.accentSoft).clickable { vm.go(Screen.Match(due.id)) }
            .padding(horizontal=14.dp,vertical=3.dp),verticalAlignment=Alignment.CenterVertically) {
            Kicker(if(due.day<=w.day) "Match day" else "Match tomorrow",tint=Ui.accent)
            HGap(12)
            Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()),verticalAlignment=Alignment.CenterVertically) {
                TeamLink(w,due.a,short=true,size=12.sp,weight=FontWeight.Bold)
                Text("  /  ",color=Ui.muted,fontSize=11.sp)
                TeamLink(w,due.b,short=true,size=12.sp,weight=FontWeight.Bold)
                HGap(10)
                CompLink(w,due.compId,color=Ui.muted,size=11.sp)
            }
        }
    }
}

@Composable
private fun Destinations(vm:GameVm,items:List<NavItem>,wide:Boolean) {
    Row(Modifier.fillMaxWidth().background(Ui.card).then(if(wide) Modifier.horizontalScroll(rememberScrollState()) else Modifier)) {
        for (item in items) Destination(vm,item,if(wide) Modifier else Modifier.weight(1f),wide)
    }
}

@Composable
private fun Destination(vm:GameVm,item:NavItem,mod:Modifier,wide:Boolean) {
    val on=vm.stack.firstOrNull()==item.screen
    val color=if(on) Ui.accent else Ui.muted
    val target=mod.selectable(on, role=Role.Tab, onClick={ vm.visit(item.screen) })
        .background(if(on) Ui.accentSoft else Color.Transparent)
        .drawBehind { if(on) drawRect(color, size=Size(size.width,3.dp.toPx())) }
        .heightIn(min=if(wide) 44.dp else 56.dp)
    @Composable fun glyph(){
        Box {
            Icon(item.icon,null,tint=color,modifier=Modifier.size(if(wide) 17.dp else 21.dp))
            if (!wide && item.badge>0) Box(Modifier.align(Alignment.TopEnd).offset(x=12.dp,y=(-7).dp)){CountBubble(item.badge)}
        }
    }
    @Composable fun label() { Text(item.label,color=color,fontSize=if(wide) 13.sp else 11.sp,fontWeight=FontWeight.Bold) }
    if(wide) Row(target.padding(horizontal=10.dp),verticalAlignment=Alignment.CenterVertically) {
        glyph(); HGap(6); label()
        if (item.badge > 0) { HGap(4); CountBubble(item.badge) }
    } else Column(target,horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center) {
        glyph(); Gap(2); label()
    }
}

@Composable
private fun Ribbon(vm: GameVm,w: World) {
    val team=Follow.current(vm,w) ?: return
    val choices=Follow.choices(w)
    val (past,next)=remember(vm.version,team){ Follow.schedule(w,team) }
    if(past.isEmpty() && next.isEmpty() && choices.size<=1) return
    HorizontalDivider(color=Ui.line)
    Row(Modifier.fillMaxWidth().background(Ui.card).padding(start=8.dp),verticalAlignment=Alignment.CenterVertically) {
        FollowSwitch(vm,w,choices,team)
        Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()),verticalAlignment=Alignment.CenterVertically) {
            if (past.isEmpty() && next.isEmpty()) Text("No recent or scheduled matches",Modifier.padding(8.dp),fontSize=12.sp,color=Ui.muted)
            for (f in past+next) {
                val a=f.a==team
                val other=if(a) f.b else f.a
                Row(Modifier.clickable {vm.go(if(f.done) Screen.Match(f.id) else Screen.Team(other))}.heightIn(min=42.dp)
                    .padding(horizontal=10.dp),verticalAlignment=Alignment.CenterVertically) {
                    val won=f.winner==team
                    if(f.done && dev.uem.em.mgmt.Spoilers.hidden(w,f.id)) CoveredMark(12)
                    else if(f.done) Kicker((if(won) "W " else "L ")+(if(a) "${f.scoreA}–${f.scoreB}" else "${f.scoreB}–${f.scoreA}"),tint=if(won) Ui.win else Ui.loss)
                    else Kicker(Dates.short(f.day))
                    HGap(6)
                    TeamPic(w.teams[other],18.dp)
                    HGap(4)
                    TeamLink(w,other,short=true,size=12.sp,weight=FontWeight.Bold)
                }
                Box(Modifier.size(1.dp,16.dp).background(Ui.line))
            }
        }
    }
}
