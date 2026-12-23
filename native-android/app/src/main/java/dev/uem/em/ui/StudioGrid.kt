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

/** Keep the identity column in sight as the numbers slide under it. Use the existing width
 * measurements for every cell. On a very small viewport allow the whole row to scroll. */
@Composable
internal fun StudioRow(scroll:ScrollState,fit:FitWidths,widths:List<Dp>,ends:List<Boolean>,
    index:Int,highlight:Boolean=false,onTap:(()->Unit)?=null,cell:@Composable (Int)->Unit){
    if(widths.isEmpty()) return
    val head=index<0
    val bg=when { head->Ui.card3; highlight->Ui.rowHi; index%2==0->Ui.card; else->Ui.card2 }
    @Composable fun field(i:Int,anchor:Boolean) {
        Box(Modifier.width(fit.width(i,widths[i])).then(if(anchor) Modifier.background(Ui.accentSoft) else Modifier)
            .padding(horizontal=4.dp,vertical=if(head) 10.dp else 8.dp),
            contentAlignment=if(ends[i]) Alignment.CenterEnd else Alignment.CenterStart){
            Box(Modifier.fitReport(fit,i)) {cell(i)}
        }
    }
    BoxWithConstraints(Modifier.fillMaxWidth().background(bg).then(if(onTap!=null) Modifier.clickable{onTap()} else Modifier)){
        val freeze=widths.size>1 && fit.width(0,widths[0])<maxWidth*.56f
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
            if(freeze) field(0,true)
            Row(Modifier.weight(1f).horizontalScroll(scroll),verticalAlignment=Alignment.CenterVertically) {
                for(i in (if(freeze) 1 else 0)..widths.lastIndex) field(i,false)
            }
        }
    }
    HorizontalDivider(color=Ui.line,thickness=.5.dp)
}

@Composable
internal fun GridLabel(text:String,active:Boolean=false,desc:Boolean=false,sort:(()->Unit)?=null,link:Screen?=null) {
    Text(text.uppercase() + if(active) (if(desc) " ↓" else " ↑") else "",
        color=if(active||link!=null) Ui.accent else Ui.text,fontSize=11.sp,fontWeight=FontWeight.Bold,
        fontFamily=FontFamily.Monospace,maxLines=1,softWrap=false,
        modifier=if(sort==null) Modifier.opens(link) else Modifier.clickable { sort() })
}

@Composable
internal fun <T> StudioSortedRow(scroll:ScrollState,fit:FitWidths,cols:List<SCol<T>>,index:Int,
    highlight:Boolean=false,onTap:(()->Unit)?=null,cell:@Composable (Int)->Unit) {
    StudioRow(scroll,fit,cols.map{it.width},cols.map{it.alignEnd},index,highlight,onTap,cell)
}
