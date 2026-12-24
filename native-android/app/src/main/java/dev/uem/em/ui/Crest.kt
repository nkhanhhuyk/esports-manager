package dev.uem.em.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import dev.uem.em.model.Org
import dev.uem.em.model.World
import kotlin.math.cos
import kotlin.math.sin

/**
 * A club crest (the crest maker, December 2026): a shape, a field split in two colours, a pattern, an emblem (one of
 * the game's drawn motifs, or up to three letters) and a border. The generated logo of every club without a real one is
 * a crest made from the club's seed and name ([default]); a crest you make in the crest editor (Screen.Crest) is kept
 * in the save under the organisation ([World.crests], as [encode]) and replaces the drawn logo and the painted emblem
 * on all its teams. Real logos and picture links stay.
 */
class Crest(
    var shape: Int = 0,
    var div: Int = 0,
    var pattern: Int = 0,
    /** A motif's name (Motif) or [LETTERS]. */
    var charge: String = LETTERS,
    var text: String = "",
    /** Field, emblem and border, second field colour: "#RRGGBB". */
    var c1: String = "#1D4ED8",
    var c2: String = "#F4C14E",
    var c3: String = "#0B1F4B",
    var border: Int = 2,
) {
    fun copy() = Crest(shape, div, pattern, charge, text, c1, c2, c3, border)

    /** Saved form: "v1|s=0|d=0|p=1|m=WOLF|t=|a=#..|b=#..|c=#..|r=2". */
    fun encode() = "v1|s=$shape|d=$div|p=$pattern|m=$charge|t=$text|a=$c1|b=$c2|c=$c3|r=$border"

    override fun equals(other: Any?) = other is Crest && other.encode() == encode()
    override fun hashCode() = encode().hashCode()

    companion object {
        const val LETTERS = "LETTERS"
        val SHAPES = listOf("Shield", "Hexagon", "Round", "Rounded square", "Diamond", "Badge", "Pennant", "Octagon")
        val DIVISIONS = listOf("Plain", "Halves, side by side", "Halves, top and bottom", "Diagonal", "Diagonal, other way", "Quarters", "Top band", "Chevron")
        val PATTERNS = listOf("None", "Diagonal stripes", "Stripes", "Bars", "Checks", "Dots", "Rays", "Waves")
        val BORDERS = listOf("None", "Thin", "Normal", "Thick", "Double")
        /** Emblems in the editor's order, with their names. */
        val CHARGES: List<Pair<String, String>> = listOf(LETTERS to "Letters") + Motif.entries.filter { it != Motif.NONE }.map { it.name to it.label }
        /** The editor's colours (the club's own colours come first there). */
        val PALETTE = listOf("#C8102E", "#E4572E", "#F4C14E", "#FFE066", "#2E7D32", "#2A9D8F", "#00A6ED", "#1D4ED8", "#0B1F4B", "#6D28D9",
            "#C026D3", "#EC4899", "#7C2D12", "#B08D57", "#111827", "#6B7280", "#E5E7EB", "#FFFFFF")

        fun parse(s: String?): Crest? {
            if (s.isNullOrBlank() || !s.startsWith("v1|")) return null
            val kv = s.split('|').drop(1).mapNotNull { p -> p.indexOf('=').takeIf { it > 0 }?.let { p.substring(0, it) to p.substring(it + 1) } }.toMap()
            fun int(k: String, n: Int, def: Int) = kv[k]?.toIntOrNull()?.takeIf { it in 0 until n } ?: def
            fun col(k: String, def: String) = kv[k]?.takeIf { validColor(it) } ?: def
            val d = Crest()
            return Crest(int("s", SHAPES.size, 0), int("d", DIVISIONS.size, 0), int("p", PATTERNS.size, 0),
                kv["m"]?.takeIf { m -> m == LETTERS || Motif.entries.any { it.name == m && it != Motif.NONE } } ?: LETTERS,
                cleanText(kv["t"] ?: ""), col("a", d.c1), col("b", d.c2), col("c", d.c3), int("r", BORDERS.size, 2))
        }

        /** Up to three letters or digits, upper case. */
        fun cleanText(s: String) = s.filter { it.isLetterOrDigit() }.take(3).uppercase()

        fun validColor(s: String) = s.length == 7 && s[0] == '#' && s.drop(1).all { it.isDigit() || it.lowercaseChar() in 'a'..'f' }

        fun hex(c: Color) = "#%06X".format(c.toArgb() and 0xFFFFFF)

        fun color(hex: String): Color = runCatching { Color(0xFF000000L or hex.removePrefix("#").toLong(16)) }.getOrDefault(Color.Gray)

        /** Relative brightness 0..1 (for picking colours that stand apart). */
        fun light(hex: String): Double = color(hex).let { 0.299 * it.red + 0.587 * it.green + 0.114 * it.blue }.toDouble()

        /**
         * The crest the game draws for a club without a logo: the shape and stripes from its seed, an emblem from its
         * name (wolves, dragons, crowns…) or its letters, in its colours (as the generated logos have always been drawn).
         */
        fun default(seed: Int, name: String, short: String, c1: Color?, c2: Color?): Crest {
            val m = motifOf(name)
            val a = c1 ?: GenArt.hue(seed, 0.6f, 0.7f)
            val b = c2 ?: GenArt.hue(seed + 7, 0.35f, 0.95f)
            return Crest(shape = GenArt.mix(seed, 2) % 4, div = 0, pattern = if (GenArt.mix(seed, 4) % 2 == 0) 1 else 0,
                charge = if (m == Motif.NONE) LETTERS else m.name, text = cleanText(short),
                c1 = hex(a), c2 = hex(b), c3 = hex(dark(a, 0.6f)), border = 2)
        }

        /** A random crest in the club's colours ([kit]) or the palette's, with an emblem colour that stands out. */
        fun random(seed: Long, kit: List<String>, short: String): Crest {
            val r = java.util.Random(seed)
            val cols = (kit.filter { validColor(it) } + PALETTE).distinct()
            val a = if (kit.isNotEmpty() && r.nextInt(3) > 0) cols[0] else cols[r.nextInt(cols.size)]
            val far = cols.filter { kotlin.math.abs(light(it) - light(a)) > 0.35 }.ifEmpty { listOf(if (light(a) > 0.5) "#111827" else "#FFFFFF") }
            val b = if (kit.size > 1 && kotlin.math.abs(light(kit[1]) - light(a)) > 0.35 && r.nextBoolean()) kit[1] else far[r.nextInt(far.size)]
            val c = cols.filter { it != a && it != b }.let { it[r.nextInt(it.size)] }
            val charge = CHARGES[r.nextInt(CHARGES.size)].first
            return Crest(r.nextInt(SHAPES.size), if (r.nextInt(3) == 0) 0 else r.nextInt(DIVISIONS.size), if (r.nextInt(3) == 0) 0 else r.nextInt(PATTERNS.size),
                charge, cleanText(short), a, b, c, 1 + r.nextInt(BORDERS.size - 1))
        }

        /** The crest the game draws for [org] (its first active team's, as the organisation page shows). */
        fun defaultFor(w: World, org: Org): Crest {
            val kit = TeamColors.of(org)
            val c1 = color(kit[0]); val c2 = color(kit[1])
            val first = org.teams.firstOrNull { w.teams[it].active } ?: org.teams.firstOrNull()
            return if (first != null) w.teams[first].let { t -> default(org.look * 17 + t.name.hashCode(), t.name, t.short, c1, c2) }
            else default(org.look * 17 + org.name.hashCode(), org.name, org.short, c1, c2)
        }

        /** The crest you made for [org], or null. */
        fun saved(w: World?, orgId: Int): Crest? = w?.crests?.get(orgId)?.let { parse(it) }

        /**
         * Can [org]'s crest be made in the editor: one of its teams (or the organisation itself, without teams) shows a
         * drawn logo. Teams with a real logo or a picture link, and national teams, keep their pictures.
         */
        fun editable(org: Org, w: World): Boolean =
            if (org.teams.isEmpty()) w.images["org:${org.id}"] == null
            else org.teams.any { tid -> w.teams[tid].let { it.nationalOf.isEmpty() && Pics.team(it) == null } }

        internal fun dark(c: Color, f: Float) = c.copy(red = c.red * f, green = c.green * f, blue = c.blue * f)
    }
}

/** Draws [c] at [size] (a picture: its letters are part of the logo, not a text to read or tap). */
@Composable
fun CrestLogo(c: Crest, size: Dp, name: String) {
    val a = Crest.color(c.c1); val b = Crest.color(c.c2); val d = Crest.color(c.c3)
    val m = Motif.entries.firstOrNull { it.name == c.charge && it != Motif.NONE }
    Box(Modifier.size(size).clearAndSetSemantics { contentDescription = name; role = androidx.compose.ui.semantics.Role.Image }, contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val w = this.size.width
            val shape = crestShape(c.shape, w)
            drawPath(shape, Brush.linearGradient(listOf(a, Crest.dark(a, 0.6f)), Offset(0f, 0f), Offset(w, w)))
            clipPath(shape) {
                division(c.div, w, d)
                pattern(c.pattern, w, b)
            }
            when (c.border) {
                0 -> {}
                1 -> drawPath(shape, b, style = Stroke(w * 0.03f))
                3 -> drawPath(shape, b, style = Stroke(w * 0.09f))
                4 -> { drawPath(shape, b, style = Stroke(w * 0.04f)); scale(0.84f, Offset(w / 2, w / 2)) { drawPath(shape, b, style = Stroke(w * 0.03f)) } }
                else -> drawPath(shape, b, style = Stroke(w * 0.055f))
            }
            if (m != null) motif(m, w, b)
        }
        if (m == null && c.text.isNotEmpty()) Text(c.text, color = b, fontWeight = FontWeight.Black, fontSize = (size.value * (if (c.text.length <= 2) 0.36f else 0.27f)).sp)
    }
}

/** The outline of crest shape [k] in a square of side [w]. */
internal fun crestShape(k: Int, w: Float): Path = when (k) {
    0 -> Path().apply { moveTo(w * 0.08f, w * 0.08f); lineTo(w * 0.92f, w * 0.08f); lineTo(w * 0.92f, w * 0.55f); quadraticTo(w * 0.92f, w * 0.86f, w * 0.5f, w * 0.98f); quadraticTo(w * 0.08f, w * 0.86f, w * 0.08f, w * 0.55f); close() }
    1 -> polygon(6, w, 0.47f, -90.0)
    2 -> Path().apply { addOval(Rect(w * 0.03f, w * 0.03f, w * 0.97f, w * 0.97f)) }
    3 -> Path().apply { addRoundRect(RoundRect(w * 0.06f, w * 0.06f, w * 0.94f, w * 0.94f, CornerRadius(w * 0.22f))) }
    4 -> Path().apply { moveTo(w * 0.5f, w * 0.03f); lineTo(w * 0.97f, w * 0.5f); lineTo(w * 0.5f, w * 0.97f); lineTo(w * 0.03f, w * 0.5f); close() }
    5 -> Path().apply { moveTo(w * 0.1f, w * 0.06f); lineTo(w * 0.9f, w * 0.06f); lineTo(w * 0.9f, w * 0.62f); lineTo(w * 0.5f, w * 0.96f); lineTo(w * 0.1f, w * 0.62f); close() }
    6 -> Path().apply { moveTo(w * 0.14f, w * 0.04f); lineTo(w * 0.86f, w * 0.04f); lineTo(w * 0.86f, w * 0.96f); lineTo(w * 0.5f, w * 0.76f); lineTo(w * 0.14f, w * 0.96f); close() }
    else -> polygon(8, w, 0.48f, -112.5)
}

private fun polygon(n: Int, w: Float, r: Float, start: Double) = Path().apply {
    for (k in 0 until n) {
        val ang = Math.toRadians(start + 360.0 * k / n)
        val x = w / 2 + w * r * cos(ang).toFloat(); val y = w / 2 + w * r * sin(ang).toFloat()
        if (k == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

/** The second colour's part of the field (inside the crest's clip). */
private fun DrawScope.division(k: Int, w: Float, d: Color) {
    val brush = Brush.linearGradient(listOf(d, Crest.dark(d, 0.65f)), Offset(0f, 0f), Offset(w, w))
    when (k) {
        1 -> drawRect(brush, Offset(w / 2, 0f), androidx.compose.ui.geometry.Size(w / 2, w))
        2 -> drawRect(brush, Offset(0f, w / 2), androidx.compose.ui.geometry.Size(w, w / 2))
        3 -> drawPath(Path().apply { moveTo(0f, 0f); lineTo(w, w); lineTo(0f, w); close() }, brush)
        4 -> drawPath(Path().apply { moveTo(w, 0f); lineTo(w, w); lineTo(0f, w); close() }, brush)
        5 -> { drawRect(brush, Offset(w / 2, 0f), androidx.compose.ui.geometry.Size(w / 2, w / 2)); drawRect(brush, Offset(0f, w / 2), androidx.compose.ui.geometry.Size(w / 2, w / 2)) }
        6 -> drawRect(brush, Offset(0f, 0f), androidx.compose.ui.geometry.Size(w, w * 0.3f))
        7 -> drawPath(Path().apply { moveTo(0f, w * 0.78f); lineTo(w / 2, w * 0.38f); lineTo(w, w * 0.78f); lineTo(w, w * 0.98f); lineTo(w / 2, w * 0.58f); lineTo(0f, w * 0.98f); close() }, brush)
        else -> {}
    }
}

/** A light pattern over the field in the emblem colour (inside the crest's clip). */
private fun DrawScope.pattern(k: Int, w: Float, b: Color) {
    when (k) {
        1 -> for (i in -2..6) drawLine(b.copy(alpha = 0.12f), Offset(i * w * 0.18f, 0f), Offset(i * w * 0.18f + w * 0.5f, w), strokeWidth = w * 0.05f)
        2 -> for (i in 0 until 7) if (i % 2 == 1) drawRect(b.copy(alpha = 0.14f), Offset(i * w / 7, 0f), androidx.compose.ui.geometry.Size(w / 7, w))
        3 -> for (i in 0 until 7) if (i % 2 == 1) drawRect(b.copy(alpha = 0.14f), Offset(0f, i * w / 7), androidx.compose.ui.geometry.Size(w, w / 7))
        4 -> for (i in 0 until 6) for (j in 0 until 6) if ((i + j) % 2 == 0) drawRect(b.copy(alpha = 0.13f), Offset(i * w / 6, j * w / 6), androidx.compose.ui.geometry.Size(w / 6, w / 6))
        5 -> for (i in 0 until 8) for (j in 0 until 8) drawCircle(b.copy(alpha = 0.2f), w * 0.022f, Offset((i + 0.5f + (j % 2) * 0.5f) * w / 8, (j + 0.5f) * w / 8))
        6 -> for (i in 0 until 16) if (i % 2 == 0) drawPath(Path().apply {
                val a0 = Math.toRadians(i * 22.5); val a1 = Math.toRadians((i + 1) * 22.5)
                moveTo(w / 2, w / 2); lineTo(w / 2 + w * cos(a0).toFloat(), w / 2 + w * sin(a0).toFloat()); lineTo(w / 2 + w * cos(a1).toFloat(), w / 2 + w * sin(a1).toFloat()); close()
            }, b.copy(alpha = 0.11f))
        7 -> for (i in 0 until 6) drawPath(Path().apply {
                val y = w * (0.1f + i * 0.17f); moveTo(-w * 0.05f, y)
                var x = -w * 0.05f
                while (x < w) { quadraticTo(x + w * 0.09f, y - w * 0.06f, x + w * 0.18f, y); quadraticTo(x + w * 0.27f, y + w * 0.06f, x + w * 0.36f, y); x += w * 0.36f }
            }, b.copy(alpha = 0.16f), style = Stroke(w * 0.03f))
        else -> {}
    }
}
