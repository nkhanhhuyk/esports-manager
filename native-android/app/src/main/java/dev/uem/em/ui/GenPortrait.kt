package dev.uem.em.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * The look of each game's generated art (the games' own art direction, described in general terms):
 * League of Legends painted high fantasy, Wild Rift the same but cleaner and brighter, Dota 2 gritty dark fantasy,
 * Mobile Legends vivid and glossy, Honor of Kings eastern fantasy (jade, gold, clouds), Valorant flat cel-shaded
 * near-future, Counter-Strike realistic military.
 */
enum class ArtStyle {
    PAINTED, POLISHED, GRITTY, VIVID, EASTERN, FLAT, REALISTIC;

    val fantasy get() = this != FLAT && this != REALISTIC

    companion object {
        fun of(titleId: String?) = when (titleId) {
            "wildrift" -> POLISHED; "dota2" -> GRITTY; "mlbb" -> VIVID; "hok" -> EASTERN; "valorant" -> FLAT; "cs2" -> REALISTIC; else -> PAINTED
        }
    }
}

private enum class Role { TANK, MAGE, MARKSMAN, ASSASSIN, SUPPORT, FIGHTER }

private fun roleOf(cls: String): Role {
    val l = cls.lowercase()
    return when {
        Regex("tank|guardian|vanguard|sentinel|defender|front|str").containsMatchIn(l) -> Role.TANK
        Regex("mage|controller|nuker|caster|int|artillery").containsMatchIn(l) -> Role.MAGE
        Regex("marksman|sniper|hunter|sharpshooter|carry|duelist|archer|shooter|awp|rifler").containsMatchIn(l) -> Role.MARKSMAN
        Regex("assassin|agi|flank|speedster|lurker|entry").containsMatchIn(l) -> Role.ASSASSIN
        Regex("support|initiator|healer|enchanter|strategist|igl").containsMatchIn(l) -> Role.SUPPORT
        else -> Role.FIGHTER
    }
}

private val SKIN_REAL = listOf(0xFFF3D2B8, 0xFFEBC09E, 0xFFD9A47F, 0xFFC08562, 0xFF9A6446, 0xFF6F4632, 0xFFF6DCC6)
private val SKIN_FANTASY = listOf(0xFFB9CBE8, 0xFFA9D8C0, 0xFFD6C0EC, 0xFFCFD3D9)
private val HAIR_REAL = listOf(0xFF17161A, 0xFF2E221B, 0xFF4A3426, 0xFF7A5634, 0xFFB08A56, 0xFFD9C9A3, 0xFF8C8C90)
private val HAIR_FANTASY = listOf(0xFFE9E6F2, 0xFF8E1F2C, 0xFF243E7A, 0xFF5A2E8A, 0xFFC94F2A)
private val HAIR_VIVID = listOf(0xFFFF7AB6, 0xFF6BC8FF, 0xFFB9F0FF, 0xFFA77BFF, 0xFFFFE08A, 0xFF2B2B33, 0xFFFF6B4A)
private val IRIS = listOf(0xFF5B3A22, 0xFF3F6E9E, 0xFF4E7A44, 0xFF7A6A3A, 0xFF5E6670, 0xFF2E2A26)
private fun c(l: Long) = Color(l)

private fun Color.mul(f: Float) = Color((red * f).coerceIn(0f, 1f), (green * f).coerceIn(0f, 1f), (blue * f).coerceIn(0f, 1f), alpha)
private fun Color.mix(o: Color, t: Float) = Color(red + (o.red - red) * t, green + (o.green - green) * t, blue + (o.blue - blue) * t, alpha)
private fun Color.desat(t: Float): Color { val g = red * 0.3f + green * 0.59f + blue * 0.11f; return Color(red + (g - red) * t, green + (g - green) * t, blue + (g - blue) * t, alpha) }

/** Everything a portrait is drawn from, decided once per character. */
private class Look(private val seed: Int, cls: String, name: String, val style: ArtStyle) {
    val role = roleOf(cls)
    val theme = ArtTheme.of(seed, listOf(name)).takeIf { it.matched && style.fantasy }
    private fun pick(k: Int, n: Int) = GenArt.mix(seed, k) % n
    val skin = when {
        style.fantasy && pick(41, 9) == 0 -> c(SKIN_FANTASY[pick(42, SKIN_FANTASY.size)])
        else -> c(SKIN_REAL[pick(43, SKIN_REAL.size)])
    }
    val hair = when (style) {
        ArtStyle.VIVID -> c(HAIR_VIVID[pick(44, HAIR_VIVID.size)])
        ArtStyle.EASTERN -> listOf(c(0xFF141318), c(0xFF141318), c(0xFFE8E6EE), c(0xFF3A2A22))[pick(45, 4)]
        ArtStyle.REALISTIC -> c(HAIR_REAL[pick(46, 5)])
        ArtStyle.FLAT -> if (pick(47, 4) == 0) c(HAIR_VIVID[pick(48, HAIR_VIVID.size)]) else c(HAIR_REAL[pick(49, HAIR_REAL.size)])
        else -> if (pick(50, 4) == 0) c(HAIR_FANTASY[pick(51, HAIR_FANTASY.size)]) else c(HAIR_REAL[pick(52, HAIR_REAL.size)])
    }
    val iris = if (style.fantasy && (role == Role.MAGE || role == Role.SUPPORT || theme != null) && pick(53, 2) == 0) (theme?.glow ?: GenArt.hue(seed + 57, 0.7f, 1f)) else c(IRIS[pick(54, IRIS.size)])
    val glowEyes = style.fantasy && iris.red + iris.green + iris.blue > 1.9f
    /** Outfit colours: the element's when the name has one, else seeded (muted in the realistic styles). */
    val main: Color = when (style) {
        ArtStyle.REALISTIC -> listOf(c(0xFF4B5236), c(0xFF6B5E45), c(0xFF2C2F33), c(0xFF4A5560), c(0xFF5C4B3A))[pick(55, 5)]
        ArtStyle.FLAT -> listOf(c(0xFFE8455A), c(0xFF2E3A59), c(0xFF46C6B7), c(0xFFF2B33D), c(0xFF8A5CF0), c(0xFFEDEAE4))[pick(56, 6)]
        ArtStyle.EASTERN -> theme?.c1?.mul(1.4f) ?: listOf(c(0xFF1F6F5C), c(0xFF7A1E2C), c(0xFF27406E), c(0xFFE8E2D4), c(0xFF4A2A6A))[pick(57, 5)]
        ArtStyle.GRITTY -> (theme?.c1?.mul(1.2f) ?: GenArt.hue(seed, 0.5f, 0.55f)).desat(0.35f)
        ArtStyle.VIVID -> theme?.c1?.mul(1.6f) ?: GenArt.hue(seed, 0.75f, 0.9f)
        else -> theme?.c1?.mul(1.4f) ?: GenArt.hue(seed, 0.6f, 0.72f)
    }
    val second: Color = when (style) {
        ArtStyle.REALISTIC -> c(0xFF1E2124)
        ArtStyle.FLAT -> listOf(c(0xFF1B1E2B), c(0xFFF4F1EA), c(0xFFFF5A5F))[pick(58, 3)]
        ArtStyle.EASTERN -> c(0xFFE0B85A)
        else -> theme?.c2 ?: GenArt.hue(seed + 101, 0.45f, 0.92f)
    }
    val glow: Color = theme?.glow ?: when (style) { ArtStyle.REALISTIC -> c(0xFFFFE2B0); ArtStyle.FLAT -> c(0xFFFF5A5F); else -> GenArt.hue(seed + 57, 0.8f, 1f) }
    val hairStyle = pick(59, 6)
    val female = pick(60, 2) == 0
    val variant = pick(61, 4)
}

/**
 * A generated portrait in its game's art style: a lit, shaded head and shoulders (skin, eyes with irises, brows,
 * nose, lips, hair), class gear and outfit, the game's background and frame; an element in the name colours it.
 */
@Composable
fun GenPortrait(seed: Int, size: Dp, cls: String, name: String, style: ArtStyle) {
    val look = remember(seed, cls, name, style) { Look(seed, cls, name, style) }
    Canvas(Modifier.size(size).clipToBounds()) {
        val w = this.size.width
        background(look, w, seed)
        if (look.theme != null) {
            drawIntoCanvas { it.saveLayer(Rect(0f, 0f, w, w), androidx.compose.ui.graphics.Paint().apply { alpha = 0.22f }) }
            drawGlyph(look.theme.glyph, w, look.theme, seed)
            drawIntoCanvas { it.restore() }
        }
        behindGear(look, w)
        if (look.hairStyle == 2 || look.hairStyle == 4) backHair(look, w)
        torso(look, w)
        neck(look, w)
        head(look, w)
        hair(look, w)
        headgear(look, w, seed)
        lighting(look, w)
        frame(look, w)
    }
}

// ---------------------------------------------------------------------------------------------- background

private fun DrawScope.background(l: Look, w: Float, seed: Int) {
    fun rnd(k: Int) = (GenArt.mix(seed, k) % 1000) / 1000f
    when (l.style) {
        ArtStyle.PAINTED, ArtStyle.POLISHED -> {
            drawRect(Brush.radialGradient(listOf(l.main.mix(Color.White, 0.25f), l.main.mul(0.7f), Color(0xFF0D1018)), center = Offset(w * 0.42f, w * 0.32f), radius = w * 0.95f))
            // Brush strokes and floating light.
            for (k in 0 until 9) drawArc(l.glow.copy(alpha = 0.07f), rnd(70 + k) * 360, 70f + rnd(80 + k) * 80, false, Offset(w * (rnd(90 + k) - 0.3f), w * (rnd(100 + k) - 0.3f)), Size(w * 0.9f, w * 0.9f), style = Stroke(w * 0.05f))
            for (k in 0 until 10) drawCircle(l.glow.copy(alpha = 0.18f + rnd(110 + k) * 0.25f), w * (0.006f + rnd(120 + k) * 0.014f), Offset(w * rnd(130 + k), w * rnd(140 + k) * 0.75f))
            if (l.style == ArtStyle.POLISHED) for (k in 0 until 5) rotate(-20f + k * 9f, Offset(w * 0.2f, 0f)) { drawRect(Color.White.copy(alpha = 0.035f), Offset(w * 0.2f, -w * 0.2f), Size(w * 0.08f, w * 1.6f)) }
        }
        ArtStyle.GRITTY -> {
            drawRect(Brush.radialGradient(listOf(l.main.mul(0.8f), Color(0xFF1A120E), Color(0xFF070505)), center = Offset(w * 0.5f, w * 0.35f), radius = w * 0.85f))
            for (k in 0 until 60) drawCircle(if (k % 2 == 0) Color.Black.copy(alpha = 0.18f) else Color(0xFFB89A7A).copy(alpha = 0.06f), w * (0.004f + rnd(150 + k) * 0.012f), Offset(w * rnd(220 + k), w * rnd(290 + k)))
            for (k in 0 until 14) drawCircle(Color(0xFFFF8A3D).copy(alpha = 0.35f + rnd(360 + k) * 0.5f), w * (0.004f + rnd(380 + k) * 0.007f), Offset(w * rnd(400 + k), w * (0.2f + rnd(420 + k) * 0.6f)))
        }
        ArtStyle.VIVID -> {
            val a = GenArt.hue(seed + 3, 0.6f, 1f); val b = GenArt.hue(seed + 97, 0.7f, 0.85f)
            drawRect(Brush.linearGradient(listOf(a, b), Offset.Zero, Offset(w, w)))
            for (k in 0 until 12) rotate(k * 30f, Offset(w * 0.5f, w * 0.42f)) { drawPath(Path().apply { moveTo(w * 0.5f, w * 0.42f); lineTo(w * 0.47f, -w * 0.3f); lineTo(w * 0.53f, -w * 0.3f); close() }, Color.White.copy(alpha = 0.08f)) }
            for (k in 0 until 8) { val x = w * rnd(440 + k); val y = w * rnd(460 + k) * 0.6f; val r = w * (0.012f + rnd(480 + k) * 0.02f)
                drawPath(Path().apply { moveTo(x, y - r); lineTo(x + r * 0.25f, y - r * 0.25f); lineTo(x + r, y); lineTo(x + r * 0.25f, y + r * 0.25f); lineTo(x, y + r); lineTo(x - r * 0.25f, y + r * 0.25f); lineTo(x - r, y); lineTo(x - r * 0.25f, y - r * 0.25f); close() }, Color.White.copy(alpha = 0.75f)) }
        }
        ArtStyle.EASTERN -> {
            drawRect(Brush.verticalGradient(listOf(c(0xFFF3E3C0), c(0xFFB9D4CC), c(0xFF3E6B66)), 0f, w))
            for ((i, y) in listOf(0.55f, 0.62f, 0.7f).withIndex()) {
                val p = Path().apply { moveTo(0f, w); lineTo(0f, w * y); for (k in 0..6) { val x = w * k / 6f; lineTo(x, w * (y - 0.08f * ((GenArt.mix(seed, 500 + i * 10 + k) % 100) / 100f))) }; lineTo(w, w); close() }
                drawPath(p, c(0xFF2F5552).copy(alpha = 0.25f + i * 0.15f))
            }
            for (k in 0 until 4) { val x = w * rnd(540 + k); val y = w * (0.1f + rnd(560 + k) * 0.3f)
                for (j in 0..2) drawArc(c(0xFFE0B85A).copy(alpha = 0.55f), 180f, 180f, false, Offset(x + j * w * 0.05f, y), Size(w * 0.06f, w * 0.05f), style = Stroke(w * 0.008f)) }
        }
        ArtStyle.FLAT -> {
            val base = listOf(c(0xFFEDE7DD), c(0xFF1C2333), c(0xFFFF4655), c(0xFF0F1923))[GenArt.mix(seed, 580) % 4]
            drawRect(base)
            val acc1 = if (base.red + base.green + base.blue > 1.5f) c(0xFFFF4655) else c(0xFFEDE7DD)
            drawPath(Path().apply { moveTo(w * 0.55f, 0f); lineTo(w, 0f); lineTo(w, w * 0.55f); close() }, acc1.copy(alpha = 0.85f))
            drawPath(Path().apply { moveTo(0f, w * 0.7f); lineTo(w * 0.35f, w); lineTo(0f, w); close() }, l.main.copy(alpha = 0.7f))
            drawRect(Color.Black.copy(alpha = 0.12f), Offset(w * 0.08f, w * 0.08f), Size(w * 0.18f, w * 0.03f))
        }
        ArtStyle.REALISTIC -> {
            drawRect(Brush.radialGradient(listOf(c(0xFF6E6A62), c(0xFF3A3834), c(0xFF161514)), center = Offset(w * 0.4f, w * 0.3f), radius = w))
            for (k in 0 until 80) drawCircle(if (k % 2 == 0) Color.Black.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.04f), w * (0.002f + rnd(600 + k) * 0.006f), Offset(w * rnd(700 + k), w * rnd(800 + k)))
            for (k in 0 until 4) drawCircle(Color.White.copy(alpha = 0.04f), w * (0.2f + rnd(900 + k) * 0.2f), Offset(w * rnd(910 + k), w * (0.1f + rnd(920 + k) * 0.5f)))
        }
    }
}

// ---------------------------------------------------------------------------------------------- body

private fun DrawScope.behindGear(l: Look, w: Float) {
    val metal = Brush.linearGradient(listOf(Color(0xFFE8EDF4), Color(0xFF8C97A8), Color(0xFF4A5262)), Offset(w * 0.4f, 0f), Offset(w * 0.6f, w))
    if (l.style == ArtStyle.REALISTIC) return // gear is on the vest (a rifle sling), not behind the head
    if (l.style == ArtStyle.FLAT) return
    when (l.role) {
        Role.FIGHTER -> rotate(-35f, Offset(w * 0.5f, w * 0.5f)) {
            drawPath(Path().apply { moveTo(w * 0.5f, w * -0.02f); lineTo(w * 0.55f, w * 0.08f); lineTo(w * 0.55f, w * 0.7f); lineTo(w * 0.45f, w * 0.7f); lineTo(w * 0.45f, w * 0.08f); close() }, metal)
            drawRect(l.second, Offset(w * 0.35f, w * 0.68f), Size(w * 0.3f, w * 0.05f))
        }
        Role.ASSASSIN -> for (a in listOf(-32f, 32f)) rotate(a, Offset(w * 0.5f, w * 0.6f)) {
            drawPath(Path().apply { moveTo(w * 0.5f, w * 0.0f); quadraticTo(w * 0.56f, w * 0.2f, w * 0.53f, w * 0.42f); lineTo(w * 0.47f, w * 0.42f); close() }, metal)
        }
        Role.MARKSMAN -> {
            drawArc(l.second.mul(0.8f), 115f, 130f, false, Offset(w * 0.02f, w * 0.06f), Size(w * 0.5f, w * 0.9f), style = Stroke(w * 0.03f, cap = StrokeCap.Round))
            drawLine(Color.White.copy(alpha = 0.5f), Offset(w * 0.2f, w * 0.12f), Offset(w * 0.2f, w * 0.9f), strokeWidth = w * 0.004f)
        }
        Role.MAGE -> { drawCircle(Brush.radialGradient(listOf(l.glow.copy(alpha = 0.55f), Color.Transparent), Offset(w * 0.5f, w * 0.4f), w * 0.42f), w * 0.42f, Offset(w * 0.5f, w * 0.4f))
            drawCircle(l.glow.copy(alpha = 0.5f), w * 0.33f, Offset(w * 0.5f, w * 0.4f), style = Stroke(w * 0.008f)) }
        Role.SUPPORT -> { drawLine(c(0xFFE8D7A8), Offset(w * 0.84f, w), Offset(w * 0.84f, w * 0.16f), strokeWidth = w * 0.025f)
            drawCircle(Brush.radialGradient(listOf(Color.White, l.glow, Color.Transparent), Offset(w * 0.84f, w * 0.13f), w * 0.08f), w * 0.08f, Offset(w * 0.84f, w * 0.13f)) }
        Role.TANK -> drawRoundRect(Brush.linearGradient(listOf(l.second, l.main.mul(0.6f)), Offset(0f, w * 0.4f), Offset(w * 0.3f, w * 0.9f)), Offset(w * 0.0f, w * 0.42f), Size(w * 0.28f, w * 0.5f), CornerRadius(w * 0.08f))
    }
}

private fun torsoPath(w: Float) = Path().apply {
    moveTo(w * 0.02f, w); cubicTo(w * 0.04f, w * 0.84f, w * 0.16f, w * 0.76f, w * 0.36f, w * 0.72f)
    lineTo(w * 0.64f, w * 0.72f); cubicTo(w * 0.84f, w * 0.76f, w * 0.96f, w * 0.84f, w * 0.98f, w); close()
}

private fun DrawScope.torso(l: Look, w: Float) {
    val body = torsoPath(w)
    val lit = Brush.linearGradient(listOf(l.main.mix(Color.White, 0.18f), l.main, l.main.mul(0.45f)), Offset(w * 0.1f, w * 0.7f), Offset(w * 0.9f, w))
    when (l.style) {
        ArtStyle.REALISTIC -> {
            drawPath(body, Brush.linearGradient(listOf(c(0xFF55585C), c(0xFF2A2C2F)), Offset(0f, w * 0.7f), Offset(w, w)))
            // Plate carrier with pouches and a radio.
            val vest = Path().apply { moveTo(w * 0.2f, w); lineTo(w * 0.24f, w * 0.78f); lineTo(w * 0.36f, w * 0.74f); lineTo(w * 0.64f, w * 0.74f); lineTo(w * 0.76f, w * 0.78f); lineTo(w * 0.8f, w); close() }
            drawPath(vest, lit)
            for (k in 0..2) drawRoundRect(l.main.mul(0.75f), Offset(w * (0.3f + k * 0.14f), w * 0.86f), Size(w * 0.11f, w * 0.12f), CornerRadius(w * 0.01f))
            for (k in 0..2) drawLine(Color.Black.copy(alpha = 0.3f), Offset(w * (0.3f + k * 0.14f), w * 0.88f), Offset(w * (0.41f + k * 0.14f), w * 0.88f), strokeWidth = w * 0.006f)
            drawRect(Color(0xFF1C1E21), Offset(w * 0.25f, w * 0.79f), Size(w * 0.05f, w * 0.08f)); drawLine(Color(0xFF1C1E21), Offset(w * 0.27f, w * 0.79f), Offset(w * 0.25f, w * 0.68f), strokeWidth = w * 0.008f)
            drawRect(c(0xFF8A9A6A), Offset(w * 0.6f, w * 0.78f), Size(w * 0.07f, w * 0.04f))
            // The rifle's sling across the chest.
            drawLine(Color(0xFF1A1B1D), Offset(w * 0.7f, w * 0.74f), Offset(w * 0.34f, w), strokeWidth = w * 0.025f)
        }
        ArtStyle.FLAT -> {
            drawPath(body, l.main)
            // Hard cel shadow on the far side, a colour block and the collar; bold outline.
            clipPath(body) { drawPath(Path().apply { moveTo(w * 0.62f, w * 0.72f); lineTo(w, w * 0.8f); lineTo(w, w); lineTo(w * 0.56f, w); close() }, Color.Black.copy(alpha = 0.22f))
                drawPath(Path().apply { moveTo(w * 0.1f, w); lineTo(w * 0.32f, w * 0.8f); lineTo(w * 0.4f, w * 0.8f); lineTo(w * 0.2f, w); close() }, l.second) }
            drawPath(Path().apply { moveTo(w * 0.38f, w * 0.7f); lineTo(w * 0.5f, w * 0.84f); lineTo(w * 0.62f, w * 0.7f); lineTo(w * 0.6f, w * 0.66f); lineTo(w * 0.5f, w * 0.76f); lineTo(w * 0.4f, w * 0.66f); close() }, l.second.mul(0.9f))
            drawPath(body, Color(0xFF111111), style = Stroke(w * 0.012f))
        }
        ArtStyle.EASTERN -> {
            drawPath(body, lit)
            // Crossed collar (right over left) with gold trim, a sash and cloud embroidery.
            drawPath(Path().apply { moveTo(w * 0.36f, w * 0.72f); lineTo(w * 0.6f, w); lineTo(w * 0.5f, w); lineTo(w * 0.3f, w * 0.75f); close() }, c(0xFFF2ECE0))
            drawPath(Path().apply { moveTo(w * 0.64f, w * 0.72f); lineTo(w * 0.42f, w); lineTo(w * 0.52f, w); lineTo(w * 0.7f, w * 0.75f); close() }, l.second)
            drawRect(l.second.mul(0.8f), Offset(w * 0.2f, w * 0.93f), Size(w * 0.6f, w * 0.04f))
            for (k in 0..2) drawArc(l.second.copy(alpha = 0.7f), 180f, 200f, false, Offset(w * (0.12f + k * 0.05f), w * 0.86f), Size(w * 0.06f, w * 0.05f), style = Stroke(w * 0.006f))
            for (k in 0..2) drawArc(l.second.copy(alpha = 0.7f), 180f, 200f, false, Offset(w * (0.74f + k * 0.05f), w * 0.88f), Size(w * 0.06f, w * 0.05f), style = Stroke(w * 0.006f))
        }
        else -> {
            drawPath(body, lit)
            when (l.role) {
                Role.TANK, Role.FIGHTER -> { // pauldrons and a chest plate
                    val metal = Brush.linearGradient(listOf(l.second.mix(Color.White, 0.4f), l.second, l.second.mul(0.45f)), Offset(w * 0.05f, w * 0.68f), Offset(w * 0.3f, w * 0.9f))
                    for (x in listOf(0.03f, 0.67f)) { drawOval(metal, Offset(w * x, w * 0.7f), Size(w * 0.3f, w * 0.2f)); drawOval(Color.Black.copy(alpha = 0.25f), Offset(w * x, w * 0.7f), Size(w * 0.3f, w * 0.2f), style = Stroke(w * 0.006f))
                        for (k in 0..2) drawCircle(l.glow.copy(alpha = 0.8f), w * 0.008f, Offset(w * (x + 0.07f + k * 0.08f), w * 0.79f)) }
                    drawPath(Path().apply { moveTo(w * 0.38f, w * 0.78f); lineTo(w * 0.62f, w * 0.78f); lineTo(w * 0.58f, w); lineTo(w * 0.42f, w); close() }, metal)
                    drawCircle(l.glow, w * 0.022f, Offset(w * 0.5f, w * 0.86f))
                }
                Role.MAGE, Role.SUPPORT -> { // robe with a trimmed V collar
                    drawPath(Path().apply { moveTo(w * 0.36f, w * 0.72f); lineTo(w * 0.5f, w * 0.95f); lineTo(w * 0.64f, w * 0.72f) }, l.second, style = Stroke(w * 0.03f))
                    drawCircle(l.glow, w * 0.02f, Offset(w * 0.5f, w * 0.95f))
                }
                Role.ASSASSIN -> { // leathers with straps
                    drawLine(Color.Black.copy(alpha = 0.5f), Offset(w * 0.25f, w * 0.76f), Offset(w * 0.7f, w), strokeWidth = w * 0.04f)
                    drawLine(l.second.copy(alpha = 0.8f), Offset(w * 0.25f, w * 0.76f), Offset(w * 0.7f, w), strokeWidth = w * 0.012f)
                }
                Role.MARKSMAN -> { // a quiver strap and a buckle
                    drawLine(c(0xFF5A3B22), Offset(w * 0.7f, w * 0.74f), Offset(w * 0.3f, w), strokeWidth = w * 0.035f)
                    drawRect(l.second, Offset(w * 0.47f, w * 0.85f), Size(w * 0.05f, w * 0.04f))
                }
            }
            if (l.style == ArtStyle.VIVID) drawPath(body, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.18f), Color.Transparent), w * 0.72f, w * 0.82f))
        }
    }
}

private fun DrawScope.neck(l: Look, w: Float) {
    val p = Path().apply { moveTo(w * 0.43f, w * 0.58f); lineTo(w * 0.57f, w * 0.58f); lineTo(w * 0.585f, w * 0.75f); quadraticTo(w * 0.5f, w * 0.78f, w * 0.415f, w * 0.75f); close() }
    drawPath(p, Brush.verticalGradient(listOf(l.skin.mul(0.62f), l.skin.mul(0.92f)), w * 0.6f, w * 0.72f))
    if (l.style == ArtStyle.FLAT) drawPath(p, Color(0xFF111111), style = Stroke(w * 0.01f))
}

// ---------------------------------------------------------------------------------------------- head

private fun headPath(w: Float, female: Boolean): Path = Path().apply {
    val jaw = if (female) 0.615f else 0.635f
    val chin = if (female) 0.665f else 0.675f
    moveTo(w * 0.5f, w * 0.2f)
    cubicTo(w * 0.66f, w * 0.2f, w * 0.695f, w * 0.32f, w * 0.685f, w * 0.43f)
    cubicTo(w * 0.68f, w * 0.52f, w * jaw, w * 0.6f, w * 0.565f, w * 0.65f)
    quadraticTo(w * 0.5f, w * chin + w * 0.01f, w * 0.435f, w * 0.65f)
    cubicTo(w * (1 - jaw), w * 0.6f, w * 0.32f, w * 0.52f, w * 0.315f, w * 0.43f)
    cubicTo(w * 0.305f, w * 0.32f, w * 0.34f, w * 0.2f, w * 0.5f, w * 0.2f)
    close()
}

private fun DrawScope.head(l: Look, w: Float) {
    val hp = headPath(w, l.female)
    val flat = l.style == ArtStyle.FLAT
    // Ears.
    for (x in listOf(0.285f, 0.665f)) drawOval(l.skin.mul(if (x > 0.5f) 0.72f else 0.9f), Offset(w * x, w * 0.39f), Size(w * 0.05f, w * 0.1f))
    if (flat) {
        drawPath(hp, l.skin)
        clipPath(hp) { drawPath(Path().apply { moveTo(w * 0.56f, w * 0.18f); lineTo(w * 0.72f, w * 0.2f); lineTo(w * 0.72f, w * 0.7f); lineTo(w * 0.5f, w * 0.7f); lineTo(w * 0.58f, w * 0.5f); close() }, Color.Black.copy(alpha = 0.16f)) }
    } else {
        // Key light from the left, the far side in shadow, warmth on the cheeks.
        drawPath(hp, Brush.linearGradient(listOf(l.skin.mix(Color.White, 0.18f), l.skin, l.skin.mul(0.68f)), Offset(w * 0.33f, w * 0.32f), Offset(w * 0.7f, w * 0.5f)))
        clipPath(hp) {
            drawOval(l.skin.mul(0.6f).copy(alpha = 0.35f), Offset(w * 0.57f, w * 0.44f), Size(w * 0.16f, w * 0.2f))
            drawOval(Color(0xFFE06A5A).copy(alpha = if (l.style == ArtStyle.VIVID) 0.22f else 0.1f), Offset(w * 0.36f, w * 0.48f), Size(w * 0.08f, w * 0.05f))
            drawOval(Color(0xFFE06A5A).copy(alpha = if (l.style == ArtStyle.VIVID) 0.22f else 0.07f), Offset(w * 0.56f, w * 0.48f), Size(w * 0.08f, w * 0.05f))
            drawRect(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.0f), Color.Black.copy(alpha = 0.12f)), w * 0.55f, w * 0.68f), Offset(0f, w * 0.55f), Size(w, w * 0.15f))
        }
    }
    face(l, w)
    if (flat) drawPath(hp, Color(0xFF111111), style = Stroke(w * 0.012f))
}

private fun DrawScope.face(l: Look, w: Float) {
    val vivid = l.style == ArtStyle.VIVID
    val flat = l.style == ArtStyle.FLAT
    val ew = w * if (vivid) 0.085f else 0.07f
    val eh = w * if (vivid) 0.045f else 0.03f
    val ey = w * 0.44f
    val brow = l.hair.mul(0.7f)
    val stern = l.role == Role.ASSASSIN || l.role == Role.FIGHTER || l.role == Role.TANK
    for ((i, cx0) in listOf(0.43f, 0.57f).withIndex()) {
        val cx = w * cx0
        val eye = Path().apply { moveTo(cx - ew / 2, ey); quadraticTo(cx, ey - eh, cx + ew / 2, ey); quadraticTo(cx, ey + eh * 0.85f, cx - ew / 2, ey); close() }
        drawPath(eye, if (l.glowEyes) l.iris.copy(alpha = 0.35f).mix(Color.White, 0.6f) else Color(0xFFF4F1EC))
        clipPath(eye) {
            val r = eh * if (vivid) 0.9f else 0.62f
            drawCircle(Brush.radialGradient(listOf(l.iris.mix(Color.White, 0.25f), l.iris, l.iris.mul(0.5f)), Offset(cx, ey), r), r, Offset(cx, ey))
            drawCircle(Color(0xFF0B0B0E), r * 0.45f, Offset(cx, ey))
            drawRect(Color.Black.copy(alpha = 0.18f), Offset(cx - ew, ey - eh * 1.2f), Size(ew * 2, eh * 0.55f))
        }
        drawCircle(Color.White.copy(alpha = 0.9f), eh * 0.2f, Offset(cx - eh * 0.25f, ey - eh * 0.25f))
        if (vivid) drawCircle(Color.White.copy(alpha = 0.7f), eh * 0.1f, Offset(cx + eh * 0.3f, ey + eh * 0.25f))
        if (l.glowEyes) drawCircle(Brush.radialGradient(listOf(l.iris.copy(alpha = 0.5f), Color.Transparent), Offset(cx, ey), eh * 2.2f), eh * 2.2f, Offset(cx, ey))
        // Upper lid and lashes.
        drawPath(Path().apply { moveTo(cx - ew / 2, ey); quadraticTo(cx, ey - eh, cx + ew / 2, ey) }, Color(0xFF1A1414), style = Stroke(w * (if (flat || vivid) 0.008f else 0.005f), cap = StrokeCap.Round))
        // Brow (lower at the nose for stern faces).
        val inner = if (i == 0) cx + ew * 0.55f else cx - ew * 0.55f
        val outer = if (i == 0) cx - ew * 0.6f else cx + ew * 0.6f
        val innerY = ey - w * (if (stern) 0.032f else 0.045f)
        drawPath(Path().apply { moveTo(outer, ey - w * 0.04f); quadraticTo(cx, ey - w * 0.062f, inner, innerY) }, brow, style = Stroke(w * (if (l.female) 0.009f else 0.014f), cap = StrokeCap.Round))
    }
    // Nose: a shadow down the far side and the nostrils.
    if (!flat) {
        drawPath(Path().apply { moveTo(w * 0.51f, w * 0.45f); quadraticTo(w * 0.535f, w * 0.52f, w * 0.52f, w * 0.535f) }, l.skin.mul(0.6f).copy(alpha = 0.7f), style = Stroke(w * 0.009f, cap = StrokeCap.Round))
        drawOval(l.skin.mul(0.55f).copy(alpha = 0.6f), Offset(w * 0.48f, w * 0.528f), Size(w * 0.016f, w * 0.01f)); drawOval(l.skin.mul(0.55f).copy(alpha = 0.6f), Offset(w * 0.505f, w * 0.528f), Size(w * 0.016f, w * 0.01f))
        drawOval(Color.White.copy(alpha = 0.18f), Offset(w * 0.488f, w * 0.48f), Size(w * 0.012f, w * 0.03f))
    } else drawLine(Color.Black.copy(alpha = 0.35f), Offset(w * 0.505f, w * 0.48f), Offset(w * 0.515f, w * 0.53f), strokeWidth = w * 0.008f)
    // Mouth.
    val lip = if (l.female && l.style != ArtStyle.REALISTIC) Color(0xFFC0505A) else l.skin.mul(0.6f).mix(Color(0xFF9A4A44), 0.4f)
    val my = w * 0.585f
    drawPath(Path().apply { moveTo(w * 0.46f, my); quadraticTo(w * 0.48f, my - w * 0.012f, w * 0.5f, my - w * 0.006f); quadraticTo(w * 0.52f, my - w * 0.012f, w * 0.54f, my); quadraticTo(w * 0.5f, my + w * 0.004f, w * 0.46f, my); close() }, lip.mul(0.85f))
    drawPath(Path().apply { moveTo(w * 0.465f, my + w * 0.002f); quadraticTo(w * 0.5f, my + w * 0.024f, w * 0.535f, my + w * 0.002f); close() }, lip)
    drawLine(Color(0xFF3A1E1E).copy(alpha = 0.6f), Offset(w * 0.465f, my + w * 0.002f), Offset(w * 0.535f, my + w * 0.002f), strokeWidth = w * 0.004f)
}

// ---------------------------------------------------------------------------------------------- hair & headgear

private fun DrawScope.hairFill(l: Look, w: Float, p: Path) {
    drawPath(p, Brush.verticalGradient(listOf(l.hair.mix(Color.White, if (l.style == ArtStyle.VIVID) 0.35f else 0.18f), l.hair, l.hair.mul(0.6f)), w * 0.12f, w * 0.6f))
    if (l.style == ArtStyle.FLAT) drawPath(p, Color(0xFF111111), style = Stroke(w * 0.01f))
}

private fun DrawScope.backHair(l: Look, w: Float) {
    if (helmeted(l)) return
    val p = Path().apply { moveTo(w * 0.3f, w * 0.35f); cubicTo(w * 0.24f, w * 0.55f, w * 0.26f, w * 0.72f, w * 0.3f, w * 0.8f); lineTo(w * 0.7f, w * 0.8f); cubicTo(w * 0.74f, w * 0.72f, w * 0.76f, w * 0.55f, w * 0.7f, w * 0.35f); close() }
    hairFill(l, w, p)
}

/** Whether the character wears something that covers the hair. */
private fun helmeted(l: Look) = when (l.style) {
    ArtStyle.REALISTIC -> l.variant != 3
    ArtStyle.FLAT -> false
    else -> l.role == Role.TANK || (l.role == Role.MAGE && l.variant % 2 == 0) || l.role == Role.ASSASSIN
}

private fun DrawScope.hair(l: Look, w: Float) {
    if (helmeted(l)) return
    val cap = Path().apply {
        moveTo(w * 0.31f, w * 0.44f); cubicTo(w * 0.29f, w * 0.2f, w * 0.42f, w * 0.13f, w * 0.52f, w * 0.14f)
        cubicTo(w * 0.67f, w * 0.15f, w * 0.72f, w * 0.27f, w * 0.69f, w * 0.44f); lineTo(w * 0.665f, w * 0.36f)
        cubicTo(w * 0.6f, w * 0.27f, w * 0.46f, w * 0.26f, w * 0.38f, w * 0.31f); lineTo(w * 0.33f, w * 0.44f); close()
    }
    if (l.style == ArtStyle.REALISTIC) { // short crop
        val buzz = Path().apply { moveTo(w * 0.31f, w * 0.38f); cubicTo(w * 0.3f, w * 0.2f, w * 0.42f, w * 0.15f, w * 0.52f, w * 0.16f); cubicTo(w * 0.66f, w * 0.17f, w * 0.71f, w * 0.26f, w * 0.69f, w * 0.38f); cubicTo(w * 0.6f, w * 0.26f, w * 0.4f, w * 0.26f, w * 0.31f, w * 0.38f); close() }
        hairFill(l, w, buzz); return
    }
    hairFill(l, w, cap)
    when (l.hairStyle) {
        1, 5 -> { // swept fringe
            hairFill(l, w, Path().apply { moveTo(w * 0.36f, w * 0.3f); cubicTo(w * 0.46f, w * 0.26f, w * 0.6f, w * 0.3f, w * 0.64f, w * 0.38f); cubicTo(w * 0.55f, w * 0.31f, w * 0.45f, w * 0.33f, w * 0.38f, w * 0.38f); close() })
        }
        3 -> { // spiky
            val sp = Path().apply { moveTo(w * 0.3f, w * 0.3f); for (k in 0..6) { val x = w * (0.3f + k * 0.065f); lineTo(x + w * 0.03f, w * (0.04f + (k % 2) * 0.05f)); lineTo(x + w * 0.065f, w * 0.22f) }; lineTo(w * 0.7f, w * 0.3f); close() }
            hairFill(l, w, sp)
        }
        4 -> { // bun / topknot (the eastern style ties it with a pin)
            drawCircle(l.hair.mul(0.85f), w * 0.065f, Offset(w * 0.5f, w * 0.12f))
            drawCircle(l.hair.mix(Color.White, 0.2f).copy(alpha = 0.5f), w * 0.065f, Offset(w * 0.5f, w * 0.12f), style = Stroke(w * 0.006f))
            if (l.style == ArtStyle.EASTERN) { drawLine(c(0xFFE0B85A), Offset(w * 0.4f, w * 0.1f), Offset(w * 0.62f, w * 0.15f), strokeWidth = w * 0.012f); drawCircle(c(0xFF4FB39A), w * 0.015f, Offset(w * 0.62f, w * 0.15f)) }
        }
        else -> {}
    }
    // Strands catching the light.
    for (k in 0..3) drawPath(Path().apply { moveTo(w * (0.38f + k * 0.07f), w * 0.17f); quadraticTo(w * (0.36f + k * 0.07f), w * 0.24f, w * (0.34f + k * 0.08f), w * 0.31f) }, l.hair.mix(Color.White, 0.45f).copy(alpha = 0.35f), style = Stroke(w * 0.005f, cap = StrokeCap.Round))
}

private fun DrawScope.headgear(l: Look, w: Float, seed: Int) {
    val metal = Brush.linearGradient(listOf(l.second.mix(Color.White, 0.45f), l.second, l.second.mul(0.4f)), Offset(w * 0.3f, w * 0.15f), Offset(w * 0.7f, w * 0.5f))
    when (l.style) {
        ArtStyle.REALISTIC -> when (l.variant) {
            0, 1 -> { // ballistic helmet with goggles (variant 1: and a balaclava)
                if (l.variant == 1) drawPath(Path().apply { moveTo(w * 0.32f, w * 0.5f); lineTo(w * 0.68f, w * 0.5f); cubicTo(w * 0.68f, w * 0.6f, w * 0.6f, w * 0.69f, w * 0.5f, w * 0.69f); cubicTo(w * 0.4f, w * 0.69f, w * 0.32f, w * 0.6f, w * 0.32f, w * 0.5f); close() }, Color(0xFF1C1D1F))
                drawPath(Path().apply { moveTo(w * 0.28f, w * 0.42f); cubicTo(w * 0.26f, w * 0.16f, w * 0.74f, w * 0.16f, w * 0.72f, w * 0.42f); lineTo(w * 0.68f, w * 0.36f); cubicTo(w * 0.6f, w * 0.3f, w * 0.4f, w * 0.3f, w * 0.32f, w * 0.36f); close() }, Brush.verticalGradient(listOf(l.main.mix(Color.White, 0.2f), l.main.mul(0.6f)), w * 0.15f, w * 0.42f))
                drawRoundRect(Color(0xFF222326), Offset(w * 0.36f, w * 0.24f), Size(w * 0.28f, w * 0.06f), CornerRadius(w * 0.02f))
                drawRoundRect(Brush.linearGradient(listOf(c(0xFFFFC36B), c(0xFF6B4A1E))), Offset(w * 0.38f, w * 0.25f), Size(w * 0.24f, w * 0.04f), CornerRadius(w * 0.015f))
                drawCircle(Color(0xFF2A2C2F), w * 0.04f, Offset(w * 0.3f, w * 0.43f)) // headset cup
            }
            2 -> { // cap and headset
                drawPath(Path().apply { moveTo(w * 0.3f, w * 0.34f); cubicTo(w * 0.3f, w * 0.16f, w * 0.7f, w * 0.16f, w * 0.7f, w * 0.34f); close() }, l.main)
                drawRoundRect(l.main.mul(0.7f), Offset(w * 0.3f, w * 0.31f), Size(w * 0.48f, w * 0.05f), CornerRadius(w * 0.02f))
                drawCircle(Color(0xFF2A2C2F), w * 0.045f, Offset(w * 0.3f, w * 0.43f)); drawLine(Color(0xFF2A2C2F), Offset(w * 0.3f, w * 0.43f), Offset(w * 0.42f, w * 0.57f), strokeWidth = w * 0.008f)
            }
            else -> drawCircle(Color(0xFF2A2C2F), w * 0.04f, Offset(w * 0.3f, w * 0.43f)) // bare-headed, headset only
        }
        ArtStyle.FLAT -> when (l.variant) {
            0 -> { drawPath(Path().apply { moveTo(w * 0.3f, w * 0.33f); cubicTo(w * 0.3f, w * 0.14f, w * 0.7f, w * 0.14f, w * 0.7f, w * 0.33f); close() }, l.second); drawPath(Path().apply { moveTo(w * 0.3f, w * 0.33f); cubicTo(w * 0.3f, w * 0.14f, w * 0.7f, w * 0.14f, w * 0.7f, w * 0.33f); close() }, Color(0xFF111111), style = Stroke(w * 0.01f)) }
            1 -> { drawRoundRect(l.glow.copy(alpha = 0.85f), Offset(w * 0.34f, w * 0.405f), Size(w * 0.32f, w * 0.06f), CornerRadius(w * 0.01f)); drawRoundRect(Color(0xFF111111), Offset(w * 0.34f, w * 0.405f), Size(w * 0.32f, w * 0.06f), CornerRadius(w * 0.01f), style = Stroke(w * 0.008f)) }
            2 -> { drawRoundRect(Color(0xFF111111), Offset(w * 0.665f, w * 0.38f), Size(w * 0.035f, w * 0.08f), CornerRadius(w * 0.01f)); drawCircle(l.glow, w * 0.01f, Offset(w * 0.682f, w * 0.4f)) }
            else -> { drawLine(l.glow, Offset(w * 0.36f, w * 0.5f), Offset(w * 0.4f, w * 0.53f), strokeWidth = w * 0.012f); drawLine(l.glow, Offset(w * 0.37f, w * 0.53f), Offset(w * 0.41f, w * 0.56f), strokeWidth = w * 0.012f) }
        }
        ArtStyle.EASTERN -> {
            if (l.role == Role.TANK) { drawPath(Path().apply { moveTo(w * 0.29f, w * 0.44f); cubicTo(w * 0.27f, w * 0.14f, w * 0.73f, w * 0.14f, w * 0.71f, w * 0.44f); lineTo(w * 0.66f, w * 0.36f); cubicTo(w * 0.6f, w * 0.28f, w * 0.4f, w * 0.28f, w * 0.34f, w * 0.36f); close() }, metal)
                drawPath(Path().apply { moveTo(w * 0.5f, w * 0.17f); lineTo(w * 0.47f, w * 0.04f); lineTo(w * 0.53f, w * 0.04f); close() }, c(0xFFC8283A)) }
            else { // a small crown with a jade
                drawPath(Path().apply { moveTo(w * 0.42f, w * 0.2f); lineTo(w * 0.44f, w * 0.12f); lineTo(w * 0.5f, w * 0.17f); lineTo(w * 0.56f, w * 0.12f); lineTo(w * 0.58f, w * 0.2f); close() }, c(0xFFE0B85A))
                drawCircle(c(0xFF4FB39A), w * 0.014f, Offset(w * 0.5f, w * 0.18f))
                drawCircle(c(0xFFC8283A), w * 0.008f, Offset(w * 0.5f, w * 0.32f)) // forehead mark
            }
        }
        else -> when (l.role) {
            Role.TANK -> { // full helm with a visor slit
                drawPath(Path().apply { moveTo(w * 0.28f, w * 0.5f); cubicTo(w * 0.26f, w * 0.12f, w * 0.74f, w * 0.12f, w * 0.72f, w * 0.5f); lineTo(w * 0.66f, w * 0.62f); lineTo(w * 0.34f, w * 0.62f); close() }, metal)
                drawRoundRect(Color(0xFF0B0D12), Offset(w * 0.35f, w * 0.41f), Size(w * 0.3f, w * 0.05f), CornerRadius(w * 0.01f))
                drawCircle(l.glow, w * 0.016f, Offset(w * 0.43f, w * 0.435f)); drawCircle(l.glow, w * 0.016f, Offset(w * 0.57f, w * 0.435f))
                drawPath(Path().apply { moveTo(w * 0.47f, w * 0.17f); lineTo(w * 0.5f, w * 0.04f); lineTo(w * 0.53f, w * 0.17f); close() }, l.main)
            }
            Role.MAGE -> if (l.variant % 2 == 0) { // hood
                drawPath(Path().apply { moveTo(w * 0.25f, w * 0.6f); quadraticTo(w * 0.26f, w * 0.16f, w * 0.5f, w * 0.08f); quadraticTo(w * 0.74f, w * 0.16f, w * 0.75f, w * 0.6f); lineTo(w * 0.69f, w * 0.6f); quadraticTo(w * 0.66f, w * 0.27f, w * 0.5f, w * 0.24f); quadraticTo(w * 0.34f, w * 0.27f, w * 0.31f, w * 0.6f); close() }, Brush.linearGradient(listOf(l.main.mix(Color.White, 0.15f), l.main.mul(0.5f)), Offset(w * 0.25f, w * 0.1f), Offset(w * 0.75f, w * 0.6f)))
                drawCircle(l.glow, w * 0.022f, Offset(w * 0.5f, w * 0.28f))
            } else { drawArc(l.second, 200f, 140f, false, Offset(w * 0.32f, w * 0.25f), Size(w * 0.36f, w * 0.12f), style = Stroke(w * 0.018f)); drawCircle(l.glow, w * 0.022f, Offset(w * 0.5f, w * 0.26f)) }
            Role.ASSASSIN -> { // hood and mask
                drawPath(Path().apply { moveTo(w * 0.26f, w * 0.62f); quadraticTo(w * 0.24f, w * 0.14f, w * 0.5f, w * 0.12f); quadraticTo(w * 0.76f, w * 0.14f, w * 0.74f, w * 0.62f); lineTo(w * 0.68f, w * 0.62f); quadraticTo(w * 0.68f, w * 0.28f, w * 0.5f, w * 0.27f); quadraticTo(w * 0.32f, w * 0.28f, w * 0.32f, w * 0.62f); close() }, Brush.verticalGradient(listOf(c(0xFF2C2F3A), c(0xFF12141A)), w * 0.1f, w * 0.6f))
                drawPath(Path().apply { moveTo(w * 0.33f, w * 0.5f); lineTo(w * 0.67f, w * 0.5f); cubicTo(w * 0.66f, w * 0.6f, w * 0.58f, w * 0.68f, w * 0.5f, w * 0.68f); cubicTo(w * 0.42f, w * 0.68f, w * 0.34f, w * 0.6f, w * 0.33f, w * 0.5f); close() }, c(0xFF1E2029))
                drawLine(l.second, Offset(w * 0.34f, w * 0.505f), Offset(w * 0.66f, w * 0.505f), strokeWidth = w * 0.008f)
            }
            Role.SUPPORT -> { if (l.variant % 2 == 0) drawOval(l.glow.copy(alpha = 0.85f), Offset(w * 0.33f, w * 0.06f), Size(w * 0.34f, w * 0.07f), style = Stroke(w * 0.016f))
                drawArc(l.second, 200f, 140f, false, Offset(w * 0.32f, w * 0.25f), Size(w * 0.36f, w * 0.12f), style = Stroke(w * 0.016f)); drawCircle(l.glow, w * 0.02f, Offset(w * 0.5f, w * 0.26f)) }
            Role.FIGHTER -> if (l.variant % 2 == 0) { // horned circlet
                drawArc(metal, 190f, 160f, false, Offset(w * 0.31f, w * 0.24f), Size(w * 0.38f, w * 0.14f), style = Stroke(w * 0.022f))
                for (s in listOf(-1f, 1f)) drawPath(Path().apply { moveTo(w * (0.5f + s * 0.16f), w * 0.28f); quadraticTo(w * (0.5f + s * 0.3f), w * 0.2f, w * (0.5f + s * 0.27f), w * 0.04f); quadraticTo(w * (0.5f + s * 0.22f), w * 0.18f, w * (0.5f + s * 0.12f), w * 0.25f); close() }, Brush.verticalGradient(listOf(c(0xFFF2EADA), c(0xFF9C8E74)), w * 0.04f, w * 0.28f))
            } else drawRect(l.main.mul(0.8f), Offset(w * 0.31f, w * 0.31f), Size(w * 0.38f, w * 0.035f))
            Role.MARKSMAN -> { drawRoundRect(l.second, Offset(w * 0.34f, w * 0.2f), Size(w * 0.32f, w * 0.06f), CornerRadius(w * 0.03f))
                drawRoundRect(Brush.linearGradient(listOf(l.glow, l.glow.mul(0.5f))), Offset(w * 0.37f, w * 0.21f), Size(w * 0.11f, w * 0.04f), CornerRadius(w * 0.02f)); drawRoundRect(Brush.linearGradient(listOf(l.glow, l.glow.mul(0.5f))), Offset(w * 0.52f, w * 0.21f), Size(w * 0.11f, w * 0.04f), CornerRadius(w * 0.02f)) }
        }
    }
}

// ---------------------------------------------------------------------------------------------- light & frame

private fun DrawScope.lighting(l: Look, w: Float) {
    when (l.style) {
        ArtStyle.FLAT -> return
        ArtStyle.GRITTY -> { drawRect(c(0xFF2A1A10).copy(alpha = 0.22f)); clipRect(left = w * 0.55f) { drawPath(headPath(w, l.female), c(0xFFFF6A3A).copy(alpha = 0.45f), style = Stroke(w * 0.012f)) } }
        ArtStyle.REALISTIC -> drawRect(Color.Black.copy(alpha = 0.08f))
        else -> clipRect(left = w * 0.55f) { drawPath(headPath(w, l.female), l.glow.copy(alpha = 0.5f), style = Stroke(w * 0.012f)) }
    }
    drawRect(Brush.radialGradient(listOf(Color.Transparent, Color.Black.copy(alpha = if (l.style == ArtStyle.GRITTY) 0.6f else 0.35f)), Offset(w * 0.5f, w * 0.45f), w * 0.8f))
}

private fun DrawScope.frame(l: Look, w: Float) {
    when (l.style) {
        ArtStyle.PAINTED -> { drawRect(Brush.linearGradient(listOf(c(0xFFF0D18A), c(0xFF8A6A2E), c(0xFFF0D18A)), Offset.Zero, Offset(w, w)), style = Stroke(w * 0.04f)); drawRect(Color.Black.copy(alpha = 0.6f), Offset(w * 0.03f, w * 0.03f), Size(w * 0.94f, w * 0.94f), style = Stroke(w * 0.008f)) }
        ArtStyle.POLISHED -> drawRect(Brush.linearGradient(listOf(c(0xFF7FE3E8), c(0xFFE8D08A)), Offset.Zero, Offset(w, w)), style = Stroke(w * 0.025f))
        ArtStyle.GRITTY -> { drawRect(c(0xFF5A3A22), style = Stroke(w * 0.05f)); drawRect(Color.Black, Offset(w * 0.025f, w * 0.025f), Size(w * 0.95f, w * 0.95f), style = Stroke(w * 0.01f)) }
        ArtStyle.VIVID -> { drawRect(Brush.linearGradient(listOf(Color.White, c(0xFFFFE08A), c(0xFFB28CFF)), Offset.Zero, Offset(w, w)), style = Stroke(w * 0.035f)); drawRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.22f), Color.Transparent), 0f, w * 0.3f), size = Size(w, w * 0.3f)) }
        ArtStyle.EASTERN -> { drawRect(c(0xFFE0B85A), style = Stroke(w * 0.03f))
            for ((x, y) in listOf(0.06f to 0.06f, 0.94f to 0.06f, 0.06f to 0.94f, 0.94f to 0.94f)) { drawCircle(c(0xFFE0B85A), w * 0.025f, Offset(w * x, w * y)); drawCircle(c(0xFF4FB39A), w * 0.012f, Offset(w * x, w * y)) } }
        ArtStyle.FLAT -> { drawRect(Color(0xFF111111), style = Stroke(w * 0.02f)); drawRect(c(0xFFFF4655), Offset(0f, w * 0.94f), Size(w * 0.3f, w * 0.06f)) }
        ArtStyle.REALISTIC -> drawRect(c(0xFF2A2A2A), style = Stroke(w * 0.02f))
    }
}

/** Sample of the angle helper kept for glyph drawings in other files. */
@Suppress("unused") private fun ring(n: Int, k: Int) = Offset(cos(2 * PI * k / n).toFloat(), sin(2 * PI * k / n).toFloat())
