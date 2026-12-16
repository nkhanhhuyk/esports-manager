package dev.uem.em.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.uem.em.BuildConfig
import dev.uem.em.titles.Catalogue

// Two APK identities, a single navigation stack, simulation and save format.
internal const val arena = BuildConfig.ARENA
internal val lime = Color(0xFFC1FF55)
internal val ink = Color(0xFF10151C)

internal object ArenaStyle {
    val night = Palette(true, Color(0xFF0D1117), Color(0xFF171D25), Color(0xFF212A35), Color(0xFF303B49),
        Color(0xFF354251), Color(0xFFF3F6FA), Color(0xFFAFBDCB), Color(0xFF8594A6), lime, Color(0xFF77C6FF),
        Color(0xFFFFCE66), Color(0xFF51E3B1), Color(0xFFFF8588), Color(0xFFFF6474))
    val day = Palette(false, Color(0xFFEFF2F4), Color.White, Color(0xFFE6EBEE), Color(0xFFDCE4E7),
        Color(0xFFCBD5DB), Color(0xFF101820), Color(0xFF475767), Color(0xFF687887), Color(0xFF426900),
        Color(0xFF05619A), Color(0xFF885300), Color(0xFF006C51), Color(0xFFB62B40), Color(0xFFC22644))
    val hero = Brush.linearGradient(listOf(Color(0xFF15212D), Color(0xFF253C49), Color(0xFF15212D)))
    val club = Brush.linearGradient(listOf(Color(0xFF202F30), Color(0xFF243833), Color(0xFF16232B)))
}

/** Window shape, measured in dp after the window manager has sized a split or unfolded app. */
internal enum class ArenaLayout { PHONE, SHORT, BOOK, WIDE }

internal fun arenaLayout(width: Dp, height: Dp) = when {
    width < 600.dp && width <= height -> ArenaLayout.PHONE
    width > height * 1.55f || height < 500.dp -> ArenaLayout.SHORT
    width > height && width >= 820.dp -> ArenaLayout.WIDE
    else -> ArenaLayout.BOOK
}

@Composable
internal fun ArenaMark(side: Dp, color: Color = lime) {
    Canvas(Modifier.size(side)) {
        scale(size.width / 76f, pivot = Offset.Zero) {
            drawPath(Path().apply {
                moveTo(1f, 66f); lineTo(32f, 11f); lineTo(46f, 11f); lineTo(15f, 66f); close()
                moveTo(22f, 66f); lineTo(48f, 20f); lineTo(74f, 66f); lineTo(59f, 66f)
                lineTo(48f, 45f); lineTo(36f, 66f); close()
            }, color)
            drawPath(Path().apply { moveTo(42f, 66f); lineTo(48f, 55f); lineTo(54f, 66f); close() }, Color.White)
        }
    }
}

/** Static arena floor markings. Draw inside the clipped banner, behind the information. */
internal fun Modifier.arenaLines(color: Color = lime) = if (!arena) this else drawBehind {
    val x = size.width * 0.84f
    val y = size.height * 0.48f
    val c = color.copy(alpha = 0.12f)
    for (i in 0..4) drawCircle(c, size.minDimension * (0.28f + i * 0.09f), Offset(x, y), style = Stroke(1.dp.toPx()))
    for (i in 0..5) {
        val start = x + i * 12.dp.toPx()
        drawLine(c, Offset(start, 0f), Offset(start - size.height * 0.50f, size.height), 4.dp.toPx())
    }
}

@Composable
internal fun ArenaCover(modifier: Modifier, expanded: Boolean) {
    Box(modifier.clip(RoundedCornerShape(10.dp)).background(ArenaStyle.hero).arenaLines().padding(22.dp)) {
        Column(Modifier.align(Alignment.CenterStart), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ArenaMark(34.dp)
                HGap(10)
                Text("ESPORTS MANAGER", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
            }
            Text("ARENA", color = lime, fontSize = if (expanded) 62.sp else 46.sp, fontWeight = FontWeight.Black,
                fontStyle = FontStyle.Italic, letterSpacing = (-1).sp)
            Text("Seven games · One career", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            Gap(8)
            Row(Modifier.horizontalScroll(rememberScrollState())) { for (id in Catalogue.IDS) TitleTag(id) }
        }
    }
}

@Composable
internal fun ArenaBar(vm: GameVm, entries: List<NavItem>, layout: ArenaLayout) {
    val selected = vm.stack.first()
    val phone = layout == ArenaLayout.PHONE
    val wide = layout == ArenaLayout.WIDE
    val short = layout == ArenaLayout.SHORT
    @Composable fun destination(item: NavItem, mod: Modifier) {
        val on = selected == item.screen
        val fg = if (on) ink else Color(0xFFBAC6D4)
        val target = mod.clip(RoundedCornerShape(8.dp)).background(if (on) lime else Color.Transparent)
            .selectable(on, role = Role.Tab, onClick = { vm.tab(item.screen) })
        @Composable fun glyph() {
            Box(contentAlignment = Alignment.Center) {
                Icon(item.icon, null, tint = fg, modifier = Modifier.size(21.dp))
                if (item.badge > 0) Box(Modifier.align(Alignment.TopEnd).offset(x = 11.dp, y = (-6).dp)) { CountBubble(item.badge) }
            }
        }
        @Composable fun label() {
            Text(item.label, color = fg, fontSize = if (wide) 13.sp else 11.sp,
                fontWeight = if (on) FontWeight.Bold else FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (wide) Row(target.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            glyph(); HGap(12); label()
        } else Column(target, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            glyph(); Gap(2); label()
        }
    }
    if (phone) Row(Modifier.fillMaxWidth().background(ink).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
        .padding(horizontal = 8.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        for (entry in entries) destination(entry, Modifier.weight(1f).heightIn(min = 52.dp))
    } else Column(Modifier.fillMaxHeight().background(ink).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Start + WindowInsetsSides.Vertical))
        .width(if (wide) 148.dp else 76.dp).verticalScroll(rememberScrollState()).padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(if (short) 3.dp else 6.dp)) {
        Row(Modifier.height(if (short) 38.dp else 54.dp), verticalAlignment = Alignment.CenterVertically) {
            ArenaMark(30.dp)
            if (wide) { HGap(8); Text("ARENA", color = Color.White, fontSize = 18.sp, fontStyle = FontStyle.Italic, fontWeight = FontWeight.Black) }
        }
        entries.forEachIndexed { i, entry ->
            if (i == 5) Box(Modifier.padding(vertical = 5.dp).fillMaxWidth(0.85f).height(1.dp).background(Color.White.copy(alpha = 0.13f)))
            destination(entry, Modifier.fillMaxWidth().heightIn(min = if (wide || short) 48.dp else 58.dp))
        }
    }
}

@Composable
internal fun ArenaTabs(items: List<String>, selected: Int, modifier: Modifier, onSelect: (Int) -> Unit) {
    Row(modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp)) {
        items.forEachIndexed { i, title ->
            val on = i == selected
            val indicator = if (on) Ui.accent else Ui.line
            Box(Modifier.testTag("tab:$title").selectable(on, role = Role.Tab, onClick = { onSelect(i) })
                .drawBehind { drawLine(indicator, Offset(0f, size.height), Offset(size.width, size.height),
                    (if (on) 5.dp else 1.dp).toPx()) }.heightIn(min = 46.dp).padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center) {
                Text(title, color = if (on) Ui.text else Ui.muted, fontWeight = if (on) FontWeight.Bold else FontWeight.Medium, fontSize = 13.sp, maxLines = 1)
            }
        }
    }
}

@Composable
internal fun ArenaSlash() {
    val tint = Ui.accent
    Canvas(Modifier.size(13.dp, 16.dp)) {
        for (x in listOf(0f, size.width * 0.46f))
            drawLine(tint, Offset(x + size.width * 0.45f, 1f), Offset(x, size.height - 1f), 2.5.dp.toPx())
    }
}

/** One list on the cover. On larger windows both panes scroll independently. */
@Composable
internal fun DetailPage(summary: LazyListScope.() -> Unit, details: LazyListScope.() -> Unit) {
    if (!arena) {
        LazyColumn(Modifier.fillMaxSize()) { summary(); details() }
        return
    }
    val primary = rememberLazyListState()
    val secondary = rememberLazyListState()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        if (maxWidth >= 720.dp) Row(Modifier.fillMaxSize()) {
            val width = (this@BoxWithConstraints.maxWidth * 0.43f).coerceIn(330.dp, 420.dp)
            LazyColumn(Modifier.fillMaxHeight().width(width).testTag("arena:summary"), state = primary,
                contentPadding = PaddingValues(vertical = 6.dp), content = summary)
            Box(Modifier.fillMaxHeight().width(1.dp).background(Ui.line))
            LazyColumn(Modifier.weight(1f).fillMaxHeight().testTag("arena:details"), state = secondary,
                contentPadding = PaddingValues(vertical = 6.dp), content = details)
        } else LazyColumn(Modifier.fillMaxSize(), state = primary) { summary(); details() }
    }
}
