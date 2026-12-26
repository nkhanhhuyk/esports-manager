package dev.uem.v3

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*

val Mint = Color(0xff48efc3)
val Coral = Color(0xffff736f)
val Navy = Color(0xff08111f)
val Night = darkColorScheme(primary = Mint, onPrimary = Navy, background = Navy,
    surface = Color(0xff121f31), surfaceVariant = Color(0xff1b2d44), onSurface = Color(0xffeef5ff),
    onSurfaceVariant = Color(0xffafc3dc), outlineVariant = Color(0xff253951))
val Day = lightColorScheme(primary = Color(0xff00725c), onPrimary = Color.White, background = Color(0xffe7eff5),
    surface = Color.White, surfaceVariant = Color(0xffd7e7f0), onSurface = Navy,
    onSurfaceVariant = Color(0xff40546b), outlineVariant = Color(0xffccdae6))
val ink @Composable get() = MaterialTheme.colorScheme
val cut = RoundedCornerShape(8.dp)
val Condensed = FontFamily(android.graphics.Typeface.create("sans-serif-condensed", android.graphics.Typeface.BOLD))
val gap = Arrangement.spacedBy(10.dp)
val colours = listOf(Mint, Coral, Color(0xff82b6ff), Color(0xffffc95d), Color(0xffcc9fff),
    Color(0xffff95d0), Color(0xffadf26e))

@Composable
fun Heading(label: String, size: Int = 19, color: Color = ink.onSurface, modifier: Modifier = Modifier) =
    Text(label.uppercase(), modifier, color, size.sp, fontFamily = Condensed, fontWeight = FontWeight.Black,
        lineHeight = (size + 3).sp, maxLines = 2, overflow = TextOverflow.Ellipsis)

@Composable
fun Small(text: String, modifier: Modifier = Modifier, color: Color = ink.onSurfaceVariant) =
    Text(text, modifier, color, 12.sp, fontWeight = FontWeight.Medium, lineHeight = 16.sp)

@Composable
fun Strong(text: String, modifier: Modifier = Modifier, color: Color = ink.onSurface) =
    Text(text, modifier, color, 14.sp, fontWeight = FontWeight.Bold, lineHeight = 18.sp,
        maxLines = 2, overflow = TextOverflow.Ellipsis)

@Composable
fun Panel(title: String, tag: String = "", content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().clip(cut).background(ink.surface).border(1.dp, ink.outlineVariant, cut)) {
        Row(Modifier.fillMaxWidth().background(ink.surfaceVariant).padding(12.dp, 9.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Heading(title, 16, modifier = Modifier.weight(1f))
            if (tag.isNotEmpty()) Small(tag, color = ink.primary)
        }
        content()
    }
}

@Composable
fun Split(first: @Composable ColumnScope.() -> Unit, second: @Composable ColumnScope.() -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        if (maxWidth >= 660.dp) {
            Row(Modifier.fillMaxSize().padding(horizontal = 12.dp), gap) {
                for (part in listOf(first, second)) Column(Modifier.weight(1f).verticalScroll(rememberScrollState())
                    .padding(vertical = 12.dp), gap, content = part)
            }
        } else Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(12.dp), gap) {
            first()
            second()
        }
    }
}

@Composable
fun ActionButton(label: String, modifier: Modifier = Modifier, enabled: Boolean = true, run: () -> Unit) {
    Button(run, modifier.heightIn(min = 44.dp), enabled, shape = cut, contentPadding = PaddingValues(13.dp, 7.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Mint, contentColor = Navy)) {
        Strong(label, color = Navy)
    }
}

@Composable
fun Flat(label: String, selected: Boolean, modifier: Modifier = Modifier, run: () -> Unit) {
    val fg = if (selected) ink.primary else ink.onSurfaceVariant
    Box(modifier.background(if (selected) ink.primary.copy(alpha = .10f) else Color.Transparent)
        .clickable(onClick = run).heightIn(min = 46.dp), contentAlignment = Alignment.Center) {
        Text(label, Modifier.padding(5.dp), fg, 13.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        if (selected) Spacer(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(2.dp).background(fg))
    }
}

// Angular crests. A club's seed selects the shield, cut-outs, inner emblem and accent.
@Composable
fun Crest(c: Club, dp: Int = 26) {
    Canvas(Modifier.size(dp.dp)) {
        scale(size.width / 64f, pivot = Offset.Zero) {
            val colour = colours[c.colour]
            val n = c.badge
            fun polygon(fill: Color, vararg xy: Int) {
                drawPath(Path().apply {
                    moveTo(xy[0].toFloat(), xy[1].toFloat())
                    for (i in 2 until xy.size step 2) lineTo(xy[i].toFloat(), xy[i+1].toFloat())
                    close()
                }, fill)
            }
            val tip = 2 + (n / 4 % 4) * 4
            polygon(Navy, 0,0, 32,6, 64,0, 57,42, 32,64, 7,42)
            polygon(colour, 3,tip, 32,9, 61,tip, 54,41, 32,60, 10,41)
            polygon(Navy, 8,tip+5, 32,13, 56,tip+5, 51,38, 32,55, 13,38)
            when (n % 4) {
                0 -> polygon(colour, 13,18, 31,30, 51,18, 44,35, 32,49, 20,35)
                1 -> polygon(colour, 31,16, 48,16, 36,27, 46,27, 22,51, 29,34, 18,34)
                2 -> { drawCircle(colour, 13f, Offset(32f,31f), style = Stroke(5f))
                    polygon(colour, 9,39, 52,19, 45,30, 22,40) }
                else -> polygon(colour, 15,20, 26,29, 32,15, 38,29, 49,20, 45,36, 32,46, 19,36)
            }
            if (n / 16 % 2 == 0) polygon(Navy, 26,32, 32,28, 38,32, 32,38)
            if (n / 32 % 2 == 0) polygon(Color.White, 22,6, 32,1, 42,6, 32,10)
        }
    }
}

@Composable
fun GameMark(g: Sport) {
    Canvas(Modifier.size(20.dp)) {
        scale(size.width/20f, pivot = Offset.Zero) {
            if (g == Sport.TIDE) {
                for (i in 0..1) {
                    val d = i * 6f
                    drawPath(Path().apply {
                        moveTo(0f,10f+d); lineTo(9f,1f+d); lineTo(19f,9f+d)
                        lineTo(10f,6f+d); lineTo(3f,13f+d); close()
                    }, Mint)
                }
            } else {
                for (i in 0..1) {
                    val d = i * 10f
                    drawPath(Path().apply {
                        moveTo(d,1f); lineTo(d+10f,10f); lineTo(d,19f); lineTo(d,13f)
                        lineTo(d+3f,10f); lineTo(d,7f); close()
                    }, Coral)
                }
            }
        }
    }
}

@Composable
fun ClubLink(vm: Manager, team: Club, mod: Modifier = Modifier, active: Boolean = false) {
    Row(mod.clickable { vm.club = team.id }.heightIn(min = 42.dp).padding(horizontal = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Crest(team)
        Strong(team.name, color = if (active) ink.primary else ink.onSurface)
    }
}
