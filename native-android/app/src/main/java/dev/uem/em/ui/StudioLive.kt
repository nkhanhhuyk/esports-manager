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
                TeamLink(w,ids[0],short=true,color=Color.White,size=16.sp,weight=FontWeight.Black)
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
