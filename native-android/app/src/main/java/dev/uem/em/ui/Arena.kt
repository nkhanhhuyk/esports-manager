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

internal const val arena = BuildConfig.ARENA
internal val ink = Color(0xFF09142A)
internal val sea = Color(0xFF65F5D0)
internal val cobalt = Color(0xFF304DE4)
internal val coral = Color(0xFFFF855E)

internal object ArenaStyle {
    val night = Palette(true, Color(0xFF080F20), Color(0xFF101C32), Color(0xFF192943), Color(0xFF253753),
        Color(0xFF2A3B56), Color(0xFFF4F8FF), Color(0xFFADBFDB), Color(0xFF8196B9), sea, Color(0xFF96B7FF),
        Color(0xFFFFC375), Color(0xFF57ECC1), Color(0xFFFF8B92), Color(0xFFFF727D))
    val day = Palette(false, Color(0xFFE8EDF6), Color.White, Color(0xFFF3F6FC), Color(0xFFDCE6FA),
        Color(0xFFC7D2E7), Color(0xFF0B1A37), Color(0xFF455975), Color(0xFF5F708B), Color(0xFF144DCC),
        Color(0xFF006C70), Color(0xFF924000), Color(0xFF007451), Color(0xFFB82041), Color(0xFFBC1939))
    val hero = Brush.linearGradient(listOf(cobalt, Color(0xFF172983), ink))
    val club = Brush.linearGradient(listOf(Color(0xFF174060), Color(0xFF132345), ink))
}

/** A folded pennant with three terraces. Drawn at the destination density. */
@Composable
internal fun ArenaMark(side: Dp, color: Color = sea) {
    Canvas(Modifier.size(side)) {
        val d = size.minDimension / 32f
        for (i in 0..2) {
            val x = 2f + 4f*i
            val y = 5f + 8f*i
            drawPath(Path().apply {
                moveTo(x*d,y*d); lineTo((32-x)*d,y*d)
                lineTo((29-x)*d,(y+6)*d); lineTo((x+3)*d,(y+6)*d); close()
            }, if (i == 2) coral else color)
        }
    }
}

internal fun Modifier.arenaLines(color: Color = sea): Modifier = if (!arena) this else drawBehind {
    val x = size.width
    val y = size.height
    val tint = color.copy(alpha = .10f)
    repeat(9) { i ->
        val p = x - i * 14.dp.toPx()
        drawLine(tint, Offset(p,0f), Offset(p-y*.55f,y), if (i<3) 8.dp.toPx() else 1.dp.toPx())
    }
}

/** Floodlights, tiers of seats and the perspective stage. No images fetched on the home path. */
internal fun Modifier.stadium() = drawBehind {
    val w = size.width
    val h = size.height
    val mid = Offset(w*.5f,h*.43f)
    drawRect(Brush.radialGradient(listOf(Color(0xFF4564F6), Color(0xFF1A348D), ink), mid, w*.62f))
    val glow = Color.White.copy(alpha = .22f)
    for (side in listOf(-1,1)) {
        val x = w*(.5f + side*.47f)
        drawPath(Path().apply {
            moveTo(x,0f); lineTo(x-side*w*.21f,0f); lineTo(mid.x+side*w*.05f,h*.64f); close()
        }, Color.White.copy(alpha=.045f))
        repeat(12) { i ->
            val lamp = Offset(x-side*i*w*.016f,h*(.19f+i*.004f))
            drawCircle(glow, 2.6.dp.toPx(),lamp)
            drawCircle(Color.White, 1.dp.toPx(),lamp)
        }
    }
    for (i in 0..4) {
        val b = h*(.63f+i*.038f)
        drawPath(Path().apply { moveTo(0f,b-h*.13f); quadraticTo(w*.5f,b+h*.16f,w,b-h*.13f) },
            Color.White.copy(alpha = .14f), style=Stroke(1.dp.toPx()))
    }
    for (i in -6..6) drawLine(glow,Offset(mid.x+i*w*.025f,h*.81f),Offset(mid.x+i*w*.12f,h))
    drawRect(Brush.verticalGradient(listOf(ink.copy(alpha=.5f),Color.Transparent,ink.copy(alpha=.96f))))
}

@Composable
internal fun Kicker(text: String, modifier: Modifier = Modifier, tint: Color = Ui.muted) {
    Text(text.uppercase(), modifier, color=tint, fontFamily=FontFamily.Monospace,
        fontWeight=FontWeight.Bold, letterSpacing=.7.sp, fontSize=10.sp, lineHeight=13.sp)
}

@Composable
internal fun ArenaCover(modifier: Modifier, expanded: Boolean) {
    Column(modifier.stadium().padding(24.dp),
        horizontalAlignment=Alignment.CenterHorizontally, verticalArrangement=Arrangement.Center) {
        ArenaMark(if (expanded) 84.dp else 54.dp)
        Kicker("Esports Manager", tint=Color.White)
        Text("ARENA", fontSize=if (expanded) 70.sp else 52.sp, fontStyle=FontStyle.Italic, fontWeight=FontWeight.Black,
            letterSpacing=(-3).sp, color=Color.White)
        Text("Seven games · One career", color=sea, fontSize=14.sp, fontWeight=FontWeight.Bold)
        Gap(24)
        Row(Modifier.horizontalScroll(rememberScrollState())) { for (id in Catalogue.IDS) TitleTag(id) }
    }
}

private val toolsPane = staticCompositionLocalOf { false }

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ArenaTabs(items: List<String>, selected: Int, modifier: Modifier, onSelect: (Int) -> Unit) {
    val tabs = rememberTabStrip(items.size, selected)
    @Composable fun options() {
        items.forEachIndexed { i, title ->
            val on = i == selected
            Box(Modifier.testTag("tab:$title").then(tabs.place(i)).clip(RoundedCornerShape(22.dp)).background(if (on) Ui.accent else Ui.card2)
                .selectable(on,role=Role.Tab,onClick={ onSelect(i) }).heightIn(min=40.dp).padding(horizontal=16.dp),
                contentAlignment=Alignment.Center) {
                Text(title,color=if (on) Ui.onAccent else Ui.text,fontWeight=if (on) FontWeight.Black else FontWeight.Medium,
                    fontSize=13.sp,maxLines=1)
            }
        }
    }
    val strip = modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 5.dp)
    if (toolsPane.current) FlowRow(strip, horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)) { options() }
    else Row(strip.horizontalScroll(tabs.scroll), horizontalArrangement = Arrangement.spacedBy(4.dp)) { options() }
}

@Composable
internal fun StudioPanel(title: String?, modifier: Modifier, right: (@Composable () -> Unit)?, onTitle: (() -> Unit)?, body: @Composable () -> Unit) {
    Column(modifier.fillMaxWidth().padding(horizontal=10.dp,vertical=5.dp).clip(Ui.shape).background(Ui.card)) {
        if (title != null) Row(Modifier.fillMaxWidth().background(Ui.card2).padding(start=14.dp,end=10.dp,top=9.dp,bottom=9.dp),
            verticalAlignment=Alignment.CenterVertically) {
            if (onTitle == null) LinkedText(title, Ui.text,16.sp,FontWeight.ExtraBold,modifier=Modifier.weight(1f))
            else Text(title,color=Ui.text,fontSize=16.sp,fontWeight=FontWeight.ExtraBold,modifier=Modifier.weight(1f).clickable { onTitle() })
            HGap(6)
            right?.invoke()
        }
        Column(Modifier.fillMaxWidth().padding(13.dp)) { body() }
    }
}

@Composable
internal fun StudioMetrics(tiles: List<Tile>, perRow: Int) {
    if (tiles.isEmpty()) return
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal=10.dp,vertical=5.dp).clip(Ui.shape).background(Ui.card)) {
        val n = (maxWidth / 130.dp).toInt().coerceIn(1, if (perRow>0) perRow else 5)
        val whole = maxWidth
        Column {
            for ((index,group) in evenRows(tiles,n).withIndex()) {
                if (index > 0) HorizontalDivider(color=Ui.line)
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                    for ((i,t) in group.withIndex()) {
                        if (i>0) Box(Modifier.width(1.dp).fillMaxHeight().background(Ui.line))
                        Column(Modifier.weight(1f).then(t.go?.let { Modifier.clickable { Links.go?.invoke(it) } } ?: Modifier).padding(12.dp)) {
                            Caption(t.label, whole / group.size - 25.dp)
                            // The whole value on one line: a long name gets a smaller font (FitText), not a broken word.
                            FitText(t.value,t.color,21.sp,weight=FontWeight.Black,lines=2,
                                decoration=if(t.go!=null) TextDecoration.Underline else null)
                            if(t.sub!=null) {
                                if(t.subGo!=null) Text(t.sub,color=Ui.accent,fontSize=11.sp,modifier=Modifier.clickable { Links.go?.invoke(t.subGo) })
                                else LinkedText(t.sub,Ui.muted,11.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** A dossier always keeps its tools next to its data on a large display. */
@Composable
internal fun DetailPage(summary:LazyListScope.()->Unit,details:LazyListScope.()->Unit) {
    if (!arena) LazyColumn(Modifier.fillMaxSize()) { summary(); details() }
    else StudioSpread(left=summary,right=details)
}

@Composable
internal fun StudioSpread(fraction:Float=.40f, left: LazyListScope.()->Unit, right: LazyListScope.()->Unit) {
    val main=rememberLazyListState()
    val side=rememberLazyListState()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val pane=(maxWidth*fraction).coerceIn(312.dp,500.dp)
        if(maxWidth<680.dp) {
            LazyColumn(Modifier.fillMaxSize(),state=main,contentPadding=PaddingValues(bottom=24.dp)) { left(); right() }
        } else Row(Modifier.fillMaxSize()) {
            CompositionLocalProvider(toolsPane provides true) {
                LazyColumn(Modifier.width(pane).fillMaxHeight().background(Ui.card2.copy(alpha=.55f)).testTag("arena:summary"),
                    state=main,contentPadding=PaddingValues(top=6.dp,bottom=24.dp),content=left)
            }
            Box(Modifier.width(1.dp).fillMaxHeight().background(Ui.line))
            LazyColumn(Modifier.weight(1f).fillMaxHeight().testTag("arena:details"),state=side,
                contentPadding=PaddingValues(top=6.dp,bottom=24.dp),content=right)
        }
    }
}
