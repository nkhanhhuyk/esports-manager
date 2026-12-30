package dev.uem.em.ui

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.uem.em.core.Dates
import dev.uem.em.core.counted
import dev.uem.em.core.formatMoney
import dev.uem.em.core.ordinal
import dev.uem.em.mgmt.Kit
import dev.uem.em.mgmt.Roles
import dev.uem.em.mgmt.Shirt
import dev.uem.em.mgmt.Shirts
import dev.uem.em.model.Org
import dev.uem.em.model.World
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

// ---------------------------------------------------------------------- the picture

/**
 * A shirt drawn from its design ([Kit]): the front with the company's name ([word]) and the crest ([logo]), or the back with a [name] and [number].
 * It is a picture: what is written on it is no text to read or tap.
 */
@Composable
internal fun ShirtPicture(kit: Kit, width: Dp, label: String, back: Boolean = false, word: String = "", name: String = "", number: Int = 0, logo: (@Composable (Dp) -> Unit)? = null) {
    val small = width < 70.dp
    Box(Modifier.size(width).clearAndSetSemantics { contentDescription = label; role = Role.Image }) {
        Canvas(Modifier.size(width)) { shirt(kit, back, if (small) "" else word, name, number) }
        // The crest is on the wearer's left, over the heart. A company across the chest stands under it.
        if (!back && logo != null) Box(Modifier.offset(width * .575f, width * .235f)) { logo(width * .115f) }
    }
}

private fun DrawScope.shirt(kit: Kit, back: Boolean, word: String, name: String, number: Int) {
    val k = size.width / 100f
    val a = Crest.color(kit.c1); val b = Crest.color(kit.c2); val c = Crest.color(kit.c3)
    fun p(x: Float, y: Float) = Offset(x * k, y * k)
    fun Path.to(x: Float, y: Float) = lineTo(x * k, y * k)
    fun Path.curve(x1: Float, y1: Float, x: Float, y: Float) = quadraticTo(x1 * k, y1 * k, x * k, y * k)
    fun Path.bend(x1: Float, y1: Float, x2: Float, y2: Float, x: Float, y: Float) = cubicTo(x1 * k, y1 * k, x2 * k, y2 * k, x * k, y * k)
    // The neck: from the right shoulder to the left one.
    fun Path.neck() { when { back -> curve(50f, 13f, 38f, 9f); kit.collar == 1 -> { to(50f, 22f); to(38f, 9f) }; kit.collar == 2 -> { to(50f, 23f); to(38f, 9f) }; kit.collar == 3 -> curve(50f, 13.5f, 38f, 9f); else -> curve(50f, 20f, 38f, 9f) } }
    val body = Path().apply {
        moveTo(38f * k, 9f * k); to(25f, 14f); bend(24f, 22f, 25f, 30f, 25.5f, 38f); bend(26.5f, 55f, 25.5f, 75f, 24.5f, 92f); curve(50f, 97.5f, 75.5f, 92f)
        bend(74.5f, 75f, 73.5f, 55f, 74.5f, 38f); bend(75f, 30f, 76f, 22f, 75f, 14f); to(62f, 9f); neck(); close()
    }
    val sleeve = Path().apply { moveTo(25f * k, 14f * k); bend(16f, 17f, 11f, 22f, 9f, 29f); to(2.5f, 46f); curve(9f, 51f, 17.5f, 51.5f); to(25.5f, 38f); bend(25f, 30f, 24f, 22f, 25f, 14f); close() }
    val hem = Path().apply { moveTo(2.9f * k, 45f * k); curve(9.4f, 50f, 17.9f, 50.3f) }
    // On halves the sleeve on that side has the other colour as well.
    val arms = when (kit.sleeves) { 1 -> b to b; 2 -> c to c; else -> a to (if (kit.pattern == 4) b else a) }
    // (Seen from behind, left and right change places.)
    val sides = if (back) listOf(false to arms.second, true to arms.first) else listOf(false to arms.first, true to arms.second)
    for ((mirrored, colour) in sides) scale(if (mirrored) -1f else 1f, 1f, p(50f, 0f)) {
        drawPath(sleeve, colour)
        clipPath(sleeve) {
            when (kit.sleeves) {
                3 -> for (i in 0..2) { val x = Path().apply { moveTo((26f - i * 4.6f) * k, (11f + i * 1.6f) * k); bend(17f - i * 3.4f, 18f + i * 2f, 15.5f - i * 3.6f, 27f + i * 1f, 13.5f - i * 4.2f, 30f + i * 1.4f); to(6.5f - i * 4.4f, 50f) }; drawPath(x, b, style = Stroke(1.7f * k)) }
                4 -> drawPath(hem, b, style = Stroke(15f * k))
            }
            // The sleeve lies in the shade of the body.
            drawRect(Brush.linearGradient(listOf(Color.Transparent, Color.Black.copy(alpha = .26f)), p(8f, 30f), p(27f, 38f)))
        }
        drawPath(hem, if (colour == b) a else b, style = Stroke(2f * k))
        drawPath(sleeve, edge(colour), style = Stroke(.7f * k, join = StrokeJoin.Round))
    }
    drawPath(body, a)
    clipPath(body) {
        // The whole shirt's pattern runs around it: from behind it is seen the other way round.
        scale(if (back) -1f else 1f, 1f, p(50f, 0f)) { pattern(kit.pattern, k, a, b, c) }
        drawRect(Brush.horizontalGradient(0f to Color.Black.copy(alpha = .30f), .14f to Color.Black.copy(alpha = .08f), .34f to Color.Transparent, .5f to Color.White.copy(alpha = .07f), .66f to Color.Transparent, .86f to Color.Black.copy(alpha = .08f), 1f to Color.Black.copy(alpha = .30f), startX = 24f * k, endX = 76f * k))
        for ((x, y) in listOf(30f to 46f, 70f to 46f)) drawPath(Path().apply { moveTo(x * k, (y - 6f) * k); bend(x + (50f - x) * .25f, y + 8f, x + (50f - x) * .1f, y + 26f, x + (50f - x) * .3f, 94f) }, Color.Black.copy(alpha = .09f), style = Stroke(1.6f * k, cap = StrokeCap.Round))
    }
    drawPath(body, edge(a), style = Stroke(.7f * k, join = StrokeJoin.Round))
    // The collar, in the second colour unless that is the shirt's own.
    val trim = if (Shirts.contrast(kit.c1, kit.c2) < 1.4) c else b
    if (back) drawPath(Path().apply { moveTo(38f * k, 9f * k); curve(50f, 13f, 62f, 9f) }, trim, style = Stroke((if (kit.collar == 3) 4.4f else 2.8f) * k, cap = StrokeCap.Round))
    else {
        // Inside of the neck.
        drawPath(Path().apply { moveTo(38f * k, 9f * k); curve(50f, 12f, 62f, 9f); neck(); close() }, Crest.dark(a, .45f))
        when (kit.collar) {
            0 -> drawPath(Path().apply { moveTo(38f * k, 9f * k); curve(50f, 20f, 62f, 9f) }, trim, style = Stroke(2.8f * k, cap = StrokeCap.Round))
            1 -> drawPath(Path().apply { moveTo(38f * k, 9f * k); to(50f, 22f); to(62f, 9f) }, trim, style = Stroke(2.8f * k, cap = StrokeCap.Round, join = StrokeJoin.Miter))
            2 -> { for (m in listOf(1f, -1f)) scale(m, 1f, p(50f, 0f)) { val flap = Path().apply { moveTo(38.5f * k, 7.4f * k); to(33.5f, 12.4f); to(45f, 23.5f); to(50f, 18.4f); close() }; drawPath(flap, trim); drawPath(flap, edge(trim), style = Stroke(.6f * k)) }
                drawLine(edge(a), p(50f, 21f), p(50f, 32f), .7f * k); for (y in listOf(24.5f, 29f)) drawCircle(trim, .9f * k, p(50f, y)) }
            else -> { val high = Path().apply { moveTo(37.6f * k, 9.6f * k); to(39f, 4.8f); curve(50f, 8.6f, 61f, 4.8f); to(62.4f, 9.6f); curve(50f, 15.4f, 37.6f, 9.6f); close() }
                drawPath(high, trim); drawPath(high, edge(trim), style = Stroke(.6f * k)); drawLine(c, p(50f, 7f), p(50f, 29f), 1.1f * k); drawCircle(c, 1.4f * k, p(50f, 29.6f)) }
        }
    }
    if (back) {
        if (name.isNotEmpty()) print(name.uppercase(), 50f, 28.5f, 42f, 7.2f, c, a, k)
        if (number > 0) print("$number", 50f, 62f, 40f, 31f, c, a, k)
    } else if (word.isNotEmpty()) when (kit.place) {
        0 -> print(word.uppercase(), 50f, 49f, 42f, 8.4f, c, a, k)
        1 -> print(word.uppercase(), 36.6f, 31f, 15f, 4.2f, c, a, k)
        else -> { val on = when (kit.sleeves) { 1 -> kit.c2; 2 -> kit.c3; else -> kit.c1 }; val ink = listOf(kit.c3, kit.c2, kit.c1).maxBy { Shirts.contrast(it, on) }
            drawContext.canvas.save(); drawContext.canvas.translate(13.4f * k, 36f * k); drawContext.canvas.rotate(-69f); print(word.uppercase(), 0f, 0f, 19f, 4.4f, Crest.color(ink), Crest.color(on), k); drawContext.canvas.restore() }
    }
}

/** A thin line around a part: light on dark cloth and dark on light cloth, so a shirt stands out on every page. */
private fun edge(c: Color): Color = if (.299f * c.red + .587f * c.green + .114f * c.blue < .3f) Color.White.copy(alpha = .30f) else Color.Black.copy(alpha = .38f)

private val print = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD); textAlign = Paint.Align.CENTER }
/** Letters printed on the cloth, their middle at ([x], [y]): as high as [high], smaller when they would be wider than [wide], with a thin line around them for loud patterns. */
private fun DrawScope.print(s: String, x: Float, y: Float, wide: Float, high: Float, ink: Color, cloth: Color, k: Float) = drawIntoCanvas { canvas ->
    synchronized(print) {
        print.textSize = high * 1.36f * k; val w = print.measureText(s); if (w > wide * k) print.textSize *= wide * k / w
        val base = y * k + print.textSize * .355f
        print.style = Paint.Style.STROKE; print.strokeWidth = print.textSize * .16f; print.strokeJoin = Paint.Join.ROUND; print.color = cloth.toArgb(); canvas.nativeCanvas.drawText(s, x * k, base, print)
        print.style = Paint.Style.FILL; print.color = ink.toArgb(); canvas.nativeCanvas.drawText(s, x * k, base, print)
    }
}

/** The second colour's pattern over the body (inside its outline). */
private fun DrawScope.pattern(n: Int, k: Float, a: Color, b: Color, c: Color) {
    fun p(x: Float, y: Float) = Offset(x * k, y * k)
    fun bar(x: Float, y: Float, w: Float, h: Float, col: Color = b) = drawRect(col, p(x, y), Size(w * k, h * k))
    fun shape(vararg q: Float, col: Color = b) = drawPath(Path().apply { moveTo(q[0] * k, q[1] * k); for (i in 2 until q.size step 2) lineTo(q[i] * k, q[i + 1] * k); close() }, col)
    when (n) {
        1 -> for (i in -3..3) bar(50f + i * 10.4f - 2.6f, 0f, 5.2f, 100f)
        2 -> for (i in -7..7) bar(50f + i * 3.9f - .45f, 0f, .9f, 100f)
        3 -> for (i in 0..7) bar(0f, 12f + i * 12.4f, 100f, 6.2f)
        4 -> bar(50f, 0f, 50f, 100f)
        5 -> { shape(20f, 6f, 37f, 6f, 82f, 76f, 82f, 104f); shape(17.4f, 6f, 19f, 6f, 82f, 107f, 82f, 109.4f, col = c) }
        6 -> { bar(0f, 39f, 100f, 20f); bar(0f, 36.6f, 100f, 1.2f, c); bar(0f, 60.2f, 100f, 1.2f, c) }
        7 -> for (i in 0..4) drawPath(Path().apply { moveTo(18f * k, (22f + i * 15f) * k); lineTo(50f * k, (40f + i * 15f) * k); lineTo(82f * k, (22f + i * 15f) * k) }, b.copy(alpha = 1f - i * .13f), style = Stroke(4.6f * k, join = StrokeJoin.Miter))
        8 -> drawRect(Brush.verticalGradient(0f to b.copy(alpha = 0f), 1f to b, startY = 34f * k, endY = 97f * k))
        9 -> {
            shape(20f, 98f, 20f, 58f, 38f, 98f); shape(24f, 98f, 34f, 66f, 52f, 98f, col = b.copy(alpha = .72f)); shape(20f, 66f, 41f, 52f, 34f, 82f, col = b.copy(alpha = .4f))
            shape(80f, 98f, 80f, 62f, 60f, 98f); shape(76f, 98f, 68f, 70f, 46f, 98f, col = b.copy(alpha = .72f)); shape(80f, 70f, 60f, 58f, 66f, 86f, col = b.copy(alpha = .4f))
            shape(24f, 12f, 40f, 8f, 25f, 34f, col = b.copy(alpha = .85f)); shape(76f, 12f, 60f, 8f, 75f, 34f, col = b.copy(alpha = .85f)); shape(38f, 98f, 47f, 78f, 54f, 98f, col = c.copy(alpha = .9f))
        }
        10 -> {
            val line = Stroke(1.05f * k, cap = StrokeCap.Round, join = StrokeJoin.Round)
            for (m in listOf(1f, -1f)) scale(m, 1f, p(50f, 0f)) {
                for (q in listOf(floatArrayOf(22f, 20f, 33f, 31f, 33f, 40f), floatArrayOf(22f, 34f, 29f, 41f, 29f, 60f, 37f, 68f), floatArrayOf(22f, 52f, 26f, 56f, 26f, 74f, 40f, 88f, 40f, 99f), floatArrayOf(33f, 99f, 33f, 88f, 22f, 77f), floatArrayOf(47f, 99f, 47f, 80f, 41f, 74f)))
                    { drawPath(Path().apply { moveTo(q[0] * k, q[1] * k); for (i in 2 until q.size step 2) lineTo(q[i] * k, q[i + 1] * k) }, b, style = line); drawCircle(b, 1.7f * k, p(q[q.size - 2], q[q.size - 1])); drawCircle(a, .8f * k, p(q[q.size - 2], q[q.size - 1])) }
            }
        }
        11 -> for (i in 0..6) for (j in 0..10) if ((i + j) % 2 == 0) bar(22f + i * 8f, 6f + j * 8.6f, 8f, 8.6f)
    }
}

// ---------------------------------------------------------------------- the page

/** The shirt of a season: the studio while you can still design it, how it sells once it is out, and what other clubs wear. */
@Composable
fun ShirtScreen(vm: GameVm, w: World, orgId: Int, season: Int) {
    @Suppress("UNUSED_EXPRESSION") vm.version
    val o = w.orgs.getOrNull(if (orgId < 0) w.userOrg else orgId)
    if (o == null) { Card("Shirt") { EmptyNote("Spectator careers have no club to design a shirt for.") }; return }
    val mine = o.id == w.userOrg
    // Yours first opens at the shirt that can be designed; every other one, and an older one of yours, is looked at.
    val draft = if (mine) remember(w, vm.version) { Shirts.draft(w) } else null
    var year by rememberSaveable(o.id, season) { mutableIntStateOf(if (season > 0) season else draft?.season ?: w.season) }
    if (draft != null && year == draft.season) Studio(vm, w, o, draft) { year = it } else Look(vm, w, o, year, draft) { year = it }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Studio(vm: GameVm, w: World, o: Org, s: Shirt, show: (Int) -> Unit) {
    val kit = remember(s.kit) { Kit.parse(s.kit)!! }
    val colours = remember(o.id) { TeamColors.of(o).map { it.uppercase() } }
    val look = remember(s.kit, s.season) { Shirts.rate(w, o, kit, s.season) }
    val f = remember(w, vm.version) { Shirts.forecast(w, s) }
    val money = Roles.can(w, "finance")
    val star = remember(w, o.id) { star(w, o) }
    var say by rememberSaveable { mutableStateOf("") }
    fun change(edit: (Kit) -> Unit) { s.kit = kit.copy().also(edit).encode(); say = ""; vm.edit() }
    Workbench("Shirt studio", preview = {
        Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp).clip(RoundedCornerShape(20.dp)).background(Ui.heroSoft).padding(12.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                ShirtPicture(kit, 138.dp, "The front of the shirt", word = s.sponsor) { OrgPic(w, o, it) }
                ShirtPicture(kit, 138.dp, "The back of the shirt", back = true, name = star?.first ?: o.short, number = star?.second ?: 1)
            }
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    LinkedText("${o.name} ${s.season}", Ui.text, 16.sp, FontWeight.Bold, maxLines = 1)
                    Facts("Supporters give it ${look.total} of 100")
                }
                HGap(8)
                PrimaryButton("Bring it out") { Shirts.present(w, s).let { say = it.text; vm.toast = it.text }; vm.edit() }
            }
            if (say.isNotEmpty()) Text(say, color = Ui.gold, fontSize = 12.sp)
        }
    }) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Card("What supporters will say") {
                for (x in look.parts) Opinion(x)
                Note("In fashion in ${s.season}: ${Shirts.fashion(w, s.season).says}.")
            }
            Card("Pattern") {
                FlowRow(Modifier.fillMaxWidth()) {
                    for (i in Kit.PATTERNS.indices) {
                        val on = i == kit.pattern
                        Column(Modifier.padding(2.dp).width(74.dp).clip(RoundedCornerShape(10.dp)).background(if (on) Ui.accent.copy(alpha = .18f) else Color.Transparent)
                            .border(if (on) 2.dp else 0.dp, if (on) Ui.accent else Color.Transparent, RoundedCornerShape(10.dp)).clickable { change { it.pattern = i } }.padding(4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            ShirtPicture(remember(s.kit, i) { kit.copy().also { it.pattern = i } }, 54.dp, "")
                            Text(Kit.PATTERNS[i], color = if (on) Ui.text else Ui.muted, fontSize = 10.sp, maxLines = 1)
                        }
                    }
                }
            }
            Card("Cut") {
                StepChoice("Collar", Kit.COLLARS, kit.collar) { i -> change { it.collar = i } }
                StepChoice("Sleeves", Kit.SLEEVES, kit.sleeves) { i -> change { it.sleeves = i } }
            }
            Card("Colours") {
                Muted("Shirt", 12); ColourDots(colours, kit.c1) { x -> change { it.c1 = x } }; Gap(4)
                Note("Pattern, cuffs and collar", 12); ColourDots(colours, kit.c2) { x -> change { it.c2 = x } }; Gap(4)
                Note("Name, number and company", 12); ColourDots(colours, kit.c3) { x -> change { it.c3 = x } }; Gap(6)
                Pill("The staff's idea") { s.kit = Shirts.design(w, o, s.season).encode(); vm.edit() }
            }
            if (money) {
                Card("A company on the shirt") {
                    val all = remember(w, vm.version) { Shirts.companies(w, o, s.season) }
                    if (all.isEmpty()) Note("No company pays your club in ${s.season}. Sponsors you sign before the shirt is out can be on it.")
                    else {
                        Select("Company", listOf("No company") + all.map { it.name }, all.indexOfFirst { it.name == s.sponsor } + 1) { i -> s.sponsor = if (i == 0) "" else all[i - 1].name; vm.edit() }
                        if (s.sponsor.isNotEmpty()) StepChoice("Where", Kit.PLACES, kit.place) { i -> change { it.place = i } }
                        KV("They pay once", formatMoney(f.pays))
                        Note("The bigger the name, the more they pay and the fewer people buy the shirt.")
                    }
                }
                Card("In the shops") {
                    Select("Cloth", Shirts.CLOTHS.map { it.name }, s.cloth) { i -> s.cloth = i; s.price = Shirts.fair(o, i); vm.edit() }
                    Note(Shirts.CLOTHS[s.cloth].about)
                    KV("One costs the club", formatMoney(Shirts.cost(o, s.cloth)))
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Price", color = Ui.text, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        Pill("−5") { s.price = max(5.0, s.price - 5); vm.edit() }
                        Text(formatMoney(s.price), color = Ui.text, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        HGap(6); Pill("+5") { s.price = min(400.0, s.price + 5); vm.edit() }
                    }
                    Note("People find ${formatMoney(Shirts.fair(o, s.cloth))} fair for it. Dearer means fewer sold, and more earned with each.")
                    Select("First batch", Shirts.BATCHES.map { it.second }, s.batch) { i -> s.batch = i; vm.edit() }
                    KV("Made at first", "${"%,d".format(f.first)} for ${formatMoney(f.batch)}")
                    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(s.again, role = Role.Checkbox) { s.again = it; vm.edit() }, verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(s.again, null); HGap(8)
                        Column(Modifier.weight(1f)) {
                            Text("Have more made when it sells out", color = Ui.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            Facts("Later batches cost a fifth more. What is left in November goes in the sale.")
                        }
                    }
                }
                Card("What the staff expect") {
                    KV("Sold in the season", "about ${"%,d".format(f.usual)}")
                    KV("In a bad or a great one", "${"%,d".format(f.low)} to ${"%,d".format(f.high)}")
                    KV("Left for the club", formatMoney(f.left), if (f.left < 0) Ui.loss else Ui.win)
                    Note("Results, titles and stars decide. It is in the shops from ${Dates.format(Shirts.first(w, s))} to 22 November.")
                }
            } else Card("In the shops") { Note("${Roles.denyReason(w, "finance")} They choose the company, the price and how many are made on ${Dates.format(Shirts.latest(s.season))}. The design is yours.") }
            Card("Later") {
                Note("Once it is out, the design stands for the season. If nothing is out by ${Dates.format(Shirts.latest(s.season))}, the staff bring out your draft.")
                Pill("The shirt of ${s.season - 1}") { show(s.season - 1) }
            }
            Gap(16)
        }
    }
}

/** What supporters think of one thing: points as a bar, and in words. */
@Composable
private fun Opinion(x: Shirts.Part) = Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
    Row { Text(x.name, color = Ui.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f)); Facts("${x.got} of ${x.of}") }
    Box(Modifier.fillMaxWidth().padding(vertical = 3.dp).height(5.dp).clip(RoundedCornerShape(3.dp)).background(Ui.line)) {
        Box(Modifier.fillMaxWidth(x.got.toFloat() / x.of).height(5.dp).background(if (x.got >= x.of * .7) Ui.win else if (x.got >= x.of * .4) Ui.gold else Ui.loss))
    }
    Facts(x.says)
}

/** The name and number for the back: the best known player of the club's first teams. */
private fun star(w: World, o: Org, id: Int = -1): Pair<String, Int>? {
    val p = w.players.getOrNull(id) ?: o.teams.map { w.teams[it] }.filter { it.active && it.parentId < 0 && it.nationalOf.isEmpty() }.flatMap { it.roster }.map { w.players[it] }.maxByOrNull { it.rep } ?: return null
    return p.handle to (p.look and 0x7fffffff) % 98 + 1
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Look(vm: GameVm, w: World, o: Org, year: Int, draft: Shirt?, show: (Int) -> Unit) {
    val s = Shirts.of(w, o.id, year)?.takeIf { it.status != Shirts.DRAFT }
    val kit = remember(w, o.id, year, s?.kit) { Shirts.kit(w, o, year) }
    val word = remember(w, o.id, year, s?.sponsor) { Shirts.company(w, o, year) }
    val top = s?.let { Shirts.names(it) }.orEmpty()
    val star = remember(w, o.id, year, top.firstOrNull()?.first) { if (year >= w.season || top.isNotEmpty()) star(w, o, top.firstOrNull()?.first ?: -1) else null }
    val look = remember(w, o.id, year, s?.kit) { Shirts.rate(w, o, kit, year) }
    Workspace(vm, "Club shop", "The shirt of a season", listOf(Screen.Org(o.id), Screen.Business), .46f, bottom = 16, summary = {
        item {
            Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp).clip(RoundedCornerShape(20.dp)).background(Ui.heroSoft).padding(12.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    ShirtPicture(kit, 150.dp, "The front of the shirt", word = word) { OrgPic(w, o, it) }
                    ShirtPicture(kit, 150.dp, "The back of the shirt", back = true, name = star?.first ?: o.short, number = star?.second ?: 1)
                }
                Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) { OrgLink(w, o.id, size = 16.sp, weight = FontWeight.Bold); HGap(6); Text("$year", color = Ui.text, fontSize = 16.sp, fontWeight = FontWeight.Bold) }
                        Facts(Shirts.describe(kit) + if (word.isNotEmpty()) ". Company: $word" else "")
                    }
                    if (draft != null) { HGap(8); PrimaryButton("Design ${draft.season}") { show(draft.season) } }
                }
            }
        }
        if (s != null) item {
            Tiles(listOf(
                Tile("Sold", "%,d".format(s.sold), if (s.status == Shirts.ON_SALE) "${"%,d".format(s.left)} in the shops" else "of ${"%,d".format(s.made)} made"),
                Tile("Price", formatMoney(s.price), Shirts.CLOTHS[s.cloth].name), Tile("Supporters", "${s.look} of 100", if (s.vote > 0) "${ordinal(s.vote)} of ${s.voters} in the vote" else null, Ui.accent),
                Tile("Result so far", formatMoney(s.income - s.costs), "costs ${formatMoney(s.costs)}", if (s.income < s.costs) Ui.loss else Ui.win),
            ))
            if (s.coming > 0) Note("${"%,d".format(s.coming)} more arrive on ${Dates.short(s.comes)}.")
        }
    }) {
        if (s != null && s.weeks.isNotEmpty()) item { Card("Sold week by week", right = { Muted(counted(s.weeks.size, "week")) }) { Weeks(s) } }
        if (top.isNotEmpty()) item {
            Card("Names on the back") {
                for ((id, n) in top.take(8)) Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    PlayerPic(w.players[id], 28.dp); HGap(8); PlayerLink(w, id, size = 14.sp, weight = FontWeight.SemiBold, modifier = Modifier.weight(1f)); Num("%,d".format(n))
                }
                Note("Three of four shirts have a name on them, mostly those of the best known players.")
            }
        }
        if (s != null) item { Card("Accounts") { AccountLines(s.book) } }
        item {
            Card("What supporters say") {
                for (x in look.parts) Opinion(x)
                if (year <= w.season + 1) Note("In fashion in $year: ${Shirts.fashion(w, year).says}.")
            }
        }
        item { Earlier(w, o, year, show) }
        if (year == w.season) item { Rivals(vm, w, o) }
    }
}

/** Shirts sold in each week, as bars. */
@Composable
private fun Weeks(s: Shirt) {
    val most = max(1, s.weeks.max()); val bar = Ui.accent; val base = Ui.line
    Canvas(Modifier.fillMaxWidth().height(90.dp).clearAndSetSemantics { contentDescription = "Shirts sold in each week, at most $most" }) {
        val n = max(12, s.weeks.size); val step = size.width / n
        for ((i, x) in s.weeks.withIndex()) { val h = max(2f, size.height * x / most); drawRect(bar, Offset(i * step + step * .12f, size.height - h), Size(step * .76f, h)) }
        drawLine(base, Offset(0f, size.height), Offset(size.width, size.height), 2f)
    }
    Row { Facts("First week ${"%,d".format(s.weeks.first())}"); Box(Modifier.weight(1f)); Facts("Last week ${"%,d".format(s.weeks.last())}") }
}

/** What the club wore before, and what it wears now. */
@Composable
private fun Earlier(w: World, o: Org, year: Int, show: (Int) -> Unit) {
    val years = remember(w, o.id) { val first = max(w.firstSeason - 1, o.joined.takeIf { it > 0 } ?: 0); (max(first, w.season - 11)..w.season).toList().reversed() }
    if (years.size < 2) return
    Card("The shirts so far") {
        Row(Modifier.horizontalScroll(rememberScrollState())) {
            for (y in years) Column(Modifier.padding(end = 6.dp).clip(RoundedCornerShape(10.dp)).background(if (y == year) Ui.accent.copy(alpha = .18f) else Color.Transparent).clickable { show(y) }.padding(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                ShirtPicture(remember(w, o.id, y) { Shirts.kit(w, o, y) }, 66.dp, "The shirt of $y"); Text("$y", color = if (y == year) Ui.text else Ui.muted, fontSize = 12.sp)
            }
        }
    }
}

/** The shirts the supporters like best this season, and yours among them. */
@Composable
private fun Rivals(vm: GameVm, w: World, o: Org) {
    val all = remember(w, w.season) { Shirts.voters(w).map { it to Shirts.votes(w, it) }.sortedByDescending { it.second }.map { it.first } }
    if (all.size < 3) return
    val at = all.indexOfFirst { it.id == o.id }
    val open = w.day < Shirts.voteDay(w.season)
    Card("Best liked this season", right = { Muted("${all.size} clubs") }) {
        if (open) Note("Supporters vote on ${Dates.format(Shirts.voteDay(w.season))}. This is how it stands.")
        for ((i, x) in all.withIndex()) if (i < 10 || i == at) Row(Modifier.fillMaxWidth().clickable { vm.go(Screen.Shirt(x.id, w.season)) }.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("${i + 1}", color = Ui.muted, fontSize = 13.sp, modifier = Modifier.width(30.dp))
            ShirtPicture(remember(w, x.id) { Shirts.kit(w, x, w.season) }, 46.dp, "Their shirt"); HGap(8)
            Column(Modifier.weight(1f)) { OrgLink(w, x.id, size = 14.sp, weight = if (x.id == o.id) FontWeight.Bold else FontWeight.SemiBold); Facts(Shirts.describe(remember(w, x.id) { Shirts.kit(w, x, w.season) })) }
        }
    }
}

/** On a club's page and in the commercial office: what it wears this season, and the way to its page. */
@Composable
internal fun ShirtCard(vm: GameVm, w: World, o: Org) {
    @Suppress("UNUSED_EXPRESSION") vm.version
    if (o.teams.none { w.teams[it].active && w.teams[it].nationalOf.isEmpty() }) return
    val mine = o.id == w.userOrg; val next = Shirts.season(w)
    val s = Shirts.of(w, o.id, next); val ready = mine && (s == null || s.status == Shirts.DRAFT)
    // (This season's own is not in the shops yet: what the staff would bring out, or the design you began.)
    val open = ready && next == w.season
    val kit = remember(w, o.id, w.season, s?.kit, vm.version) { if (open && s != null) Kit.parse(s.kit)!! else Shirts.kit(w, o, w.season) }
    Card("The shirt of ${w.season}") {
        Row(Modifier.fillMaxWidth().clickable { vm.go(Screen.Shirt(o.id, w.season)) }, verticalAlignment = Alignment.CenterVertically) {
            ShirtPicture(kit, 92.dp, "The shirt of ${w.season}", word = remember(w, o.id, w.season, vm.version) { Shirts.company(w, o, w.season) }) { OrgPic(w, o, it) }
            HGap(10)
            Column(Modifier.weight(1f)) {
                Facts(Shirts.describe(kit) + ".")
                if (open) Facts(if (s == null) "Not in the shops yet. The staff bring this one out on ${Dates.format(Shirts.latest(next))} unless you design your own." else "Your draft. It is brought out on ${Dates.format(Shirts.latest(next))} at the latest.")
                else Shirts.of(w, o.id, w.season)?.takeIf { it.status != Shirts.DRAFT }?.let { Text("${"%,d".format(it.sold)} sold at ${formatMoney(it.price)}", color = Ui.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold) }
                    ?: Facts("Supporters give it ${remember(w, o.id, w.season) { Shirts.rate(w, o, kit, w.season).total }} of 100.")
            }
        }
        Row {
            if (!open) { SecondaryButton("Open") { vm.go(Screen.Shirt(o.id, w.season)) }; HGap(8) }
            if (ready) PrimaryButton("Design the one for $next") { vm.go(Screen.Shirt(o.id, next)) }
        }
    }
}
