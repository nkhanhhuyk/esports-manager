package dev.uem.v3

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Dialog

@Composable
internal fun Glyph(id:Int,size:Int,description:String,dim:Boolean=false) {
    val sheet=ImageBitmap.imageResource(R.drawable.loadouts)
    Canvas(Modifier.size(size.dp).semantics { contentDescription=description }) {
        drawImage(sheet,IntOffset(id%8*24,id/8*24),IntSize(24,24),
            dstSize=IntSize(this.size.width.toInt(),this.size.height.toInt()),
            alpha=if (dim) .37f else 1f,filterQuality=FilterQuality.None)
    }
}

@Composable
internal fun GearStrip(build:TideBuild,unit:Int) {
    Column {
        repeat(2) { row ->
            Row {
                repeat(3) { col ->
                    val item=build.items.getOrNull(row*3+col)
                    if (item==null) Spacer(Modifier.size(unit.dp).padding(1.dp).background(Color(0xff25354a)))
                    else Glyph(item.icon,unit,item.title)
                }
                Spacer(Modifier.width(2.dp))
                val s=build.spells[row]
                Glyph(24+s.ordinal,unit,s.title,build.ready[row]>0)
            }
        }
    }
}

@Composable
internal fun BuildDetails(build:TideBuild) {
    val farm=if (build.cs>=0) "   ·   ${build.cs} CS" else ""
    Heading("Build   ·   ${build.gold} gold$farm",18,Mint)
    for (item in build.items) Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=gap) {
        Glyph(item.icon,32,item.title)
        Small("${item.title}   ·   ${item.cost}g\n+${item.power} ${item.purpose}",color=Color.White)
    }
    if (build.page.isNotEmpty()) Small("Sigils   ·   "+build.page.joinToString(" / ") { it.name },color=Mint)
    if (build.tonic.isNotEmpty()) Small("Active   ·   "+build.tonic,color=Mint)
    Small(build.history.joinToString("  →  "),color=Color.LightGray)
    for ((i,s) in build.spells.withIndex()) Row(horizontalArrangement=gap,verticalAlignment=Alignment.CenterVertically) {
        Glyph(s.ordinal+24,32,s.title,build.ready[i]>0)
        val state=if (build.ready[i]==0) "Ready" else "${(build.ready[i]+3)/4}s"
        val stage=if (s==Spell.SUBJUGATE) " ${listOf("I","II","III")[build.stage-1]} · ${build.clears} clears" else ""
        Small("${s.title}$stage  ·  $state  ·  ${build.casts[i]} casts\n${s.info}",color=Color.White)
    }
}

@Composable
internal fun SpellPanel(vm:Manager,session:Session,orders:Orders) {
    val slots=orders.spells.ifEmpty { List(12) { -1 } }
    var choosing by rememberSaveable { mutableIntStateOf(-1) }
    Panel("Spells","Two per starter") {
        Small("Auto lets the coach decide. Jungle always takes Subjugate.",Modifier.padding(12.dp))
        for (r in 0..5) Row(Modifier.fillMaxWidth().padding(horizontal=8.dp),
            verticalAlignment=Alignment.CenterVertically) {
            Strong(Sport.TIDE.roles[r],Modifier.weight(1f))
            for (index in 2*r..2*r+1) {
                val s=if (index==2) Spell.SUBJUGATE else Spell.entries.getOrNull(slots[index])
                Row(Modifier.weight(1.3f).heightIn(min=44.dp).testTag("spell-$index")
                    .clickable(enabled=index!=2 && !vm.busy) { choosing=index },
                    verticalAlignment=Alignment.CenterVertically) {
                    if (s!=null) Glyph(24+s.ordinal,20,s.title)
                    Small(s?.title ?: "Auto ▾",color=ink.primary)
                }
            }
        }
    }
    if (choosing>=0) Dialog(onDismissRequest={ choosing=-1 }) {
        fun select(id:Int) {
            val chosen=slots.toMutableList()
            chosen[choosing]=id
            choosing=-1
            vm.edit(session,Sport.TIDE,orders.copy(spells=chosen))
        }
        Column(Modifier.background(ink.surface,cut).verticalScroll(rememberScrollState()).padding(14.dp),gap) {
            Heading("${Sport.TIDE.roles[choosing/2]} · Spell ${choosing%2+1}",19)
            TextButton({ select(-1) }) { Text("Auto · let the coach choose") }
            for (s in Spell.entries) if (s.eligible(choosing/2,choosing%2) && slots[choosing xor 1]!=s.ordinal) {
                Row(Modifier.fillMaxWidth().testTag("choose-${s.name}").clickable { select(s.ordinal) }.padding(5.dp),
                    gap,Alignment.CenterVertically) {
                    Glyph(24+s.ordinal,30,s.title)
                    Column { Strong("${s.title}   ·   ${s.cooldown/4}s"); Small(s.info) }
                }
            }
        }
    }
}
