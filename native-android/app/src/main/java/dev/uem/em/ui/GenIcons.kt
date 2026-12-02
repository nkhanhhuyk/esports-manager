package dev.uem.em.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Themes for generated art of fictional content (items, runes / emblems / arcana / talents / facets, spells,
 * neutral objectives, characters): the words of a name (and its description or type) pick an element — fire,
 * frost, storm, nature, shadow, light, water, earth… — with its colours, and a glyph to draw (a flame, a blade, a
 * shield, an eye, a beast…). The same name always gives the same art.
 */
object ArtTheme {
    enum class Glyph { FLAME, FROST, BOLT, LEAF, SKULL, SHIELD, BLADE, ARROW, EYE, HEART, WING, MOON, SUN, STAR, GEM, WAVE, ROCK, CROWN, HOURGLASS, FIST, COIN, BOOT, BEAST, ORB, SPIRAL, CROSSHAIR, BOMB, CLAW, POTION, TOWER }

    class Theme(val glyph: Glyph, val c1: Color, val c2: Color, val glow: Color, val matched: Boolean, val creature: Int = 0)

    /** A creature's kind from its name: 0 drake / dragon, 1 turtle, 2 golem / stone beast, 3 lord / baron / tyrant, 4 herald / eye beast. */
    fun creatureOf(text: String): Int {
        val t = text.lowercase()
        return when {
            Regex("turtle|tortoise|shell|crab").containsMatchIn(t) -> 1
            Regex("golem|krug|stone|rock|titan|behemoth|giant").containsMatchIn(t) -> 2
            Regex("lord|baron|nashor|tyrant|overlord|king|atakhan|roshan|tormentor").containsMatchIn(t) -> 3
            Regex("herald|eye|watcher|seer|sentinel").containsMatchIn(t) -> 4
            else -> 0
        }
    }

    private fun c(hex: Long) = Color(hex)

    /** Keywords (stems) to glyphs, most specific first. */
    private val WORDS: List<Pair<Glyph, List<String>>> = listOf(
        Glyph.BEAST to listOf("dragon", "drake", "wyrm", "baron", "nashor", "herald", "turtle", "tyrant", "overlord", "roshan", "lord", "golem", "crab", "beast", "wolf", "raptor", "serpent", "hydra", "titan", "behemoth", "tormentor", "voidgrub", "grub", "atakhan", "brambleback", "gromp", "krug"),
        Glyph.FLAME to listOf("fire", "flame", "blaze", "burn", "ember", "inferno", "infern", "magma", "lava", "ignit", "pyre", "scorch", "=ash", "ashen", "phoenix", "heat", "smolder"),
        Glyph.FROST to listOf("frost", "=ice", "icebo", "icicle", "=icy", "glaci", "cryo", "snow", "winter", "freez", "chill", "rime", "cold"),
        Glyph.BOLT to listOf("storm", "thunder", "lightning", "shock", "volt", "spark", "static", "electr", "zap", "surge", "tempest", "smite"),
        Glyph.LEAF to listOf("leaf", "grove", "thorn", "verdan", "bloom", "vine", "nature", "forest", "root", "seed", "wild", "jungle", "herb", "moss"),
        Glyph.SKULL to listOf("death", "doom", "reaper", "soul", "grave", "bone", "skull", "necro", "plague", "curse", "dread", "wraith", "ghost", "haunt", "execut", "malice", "rotten", "decay"),
        Glyph.MOON to listOf("moon", "lunar", "night", "shadow", "dusk", "umbra", "shade", "dark", "eclipse", "void", "abyss", "veil"),
        Glyph.SUN to listOf("=sun", "sunf", "sunb", "solar", "dawn", "radian", "light", "holy", "divine", "bless", "glory", "zenith", "sanct", "aura", "purif", "cleans"),
        Glyph.STAR to listOf("=star", "starf", "starl", "stard", "starb", "astral", "cosm", "celest", "comet", "nova", "galax", "meteor", "orbit"),
        Glyph.WAVE to listOf("tide", "wave", "aqua", "ocean", "=sea", "flow", "water", "rain", "river", "torrent", "mist", "drown", "current"),
        Glyph.ROCK to listOf("stone", "earth", "quake", "terra", "rock", "boulder", "granite", "mountain", "bedrock", "tremor", "iron"),
        Glyph.WING to listOf("wind", "gale", "swift", "flight", "feather", "wing", "zephyr", "gust", "=sky", "cyclone", "breeze", "aerial", "haste", "fleet"),
        Glyph.HOURGLASS to listOf("time", "chrono", "hour", "temporal", "eternal", "patience", "momentum", "tempo"),
        Glyph.CROWN to listOf("king", "royal", "regal", "crown", "queen", "emperor", "throne", "majest", "noble", "conqueror", "domina", "sovereign", "lead"),
        Glyph.COIN to listOf("gold", "coin", "greed", "fortune", "treasure", "bounty", "wealth", "plunder", "tribute", "relic", "midas"),
        Glyph.GEM to listOf("crystal", "gem", "prism", "jewel", "diamond", "shard", "mana", "arcan", "rune", "sigil", "glyph", "focus", "insight"),
        Glyph.ORB to listOf("orb", "sphere", "magic", "spell", "sorcer", "mystic", "ether", "essence", "power", "rod", "staff", "tome", "codex", "wand", "ability"),
        Glyph.SPIRAL to listOf("chaos", "warp", "twist", "vortex", "spiral", "rift", "portal", "phase", "blink", "flash", "teleport", "dimension"),
        Glyph.EYE to listOf("=eye", "eyes", "sight", "vision", "seer", "watch", "ward", "scout", "oracle", "sense", "reveal", "detect", "perception", "intel"),
        Glyph.HEART to listOf("life", "heal", "vital", "mend", "blood", "heart", "regen", "restor", "renew", "cure", "salve", "nurtur", "spirit", "revit"),
        Glyph.SHIELD to listOf("guard", "aegis", "bulwark", "shield", "fortif", "armor", "armour", "plate", "bastion", "protect", "resolve", "barrier", "defen", "endur", "tough", "steadfast", "unyield"),
        Glyph.TOWER to listOf("tower", "turret", "citadel", "fort", "keep", "spire", "outpost", "siege", "demolish", "structure"),
        Glyph.FIST to listOf("fury", "rage", "might", "strength", "brawl", "fist", "punch", "power", "titanic", "wrath", "berserk", "unleash", "domina"),
        Glyph.CLAW to listOf("claw", "fang", "hunt", "predator", "savage", "maul", "rend", "ravage", "tooth", "feral"),
        Glyph.ARROW to listOf("arrow", "=bow", "shot", "quiver", "volley", "pierc", "precis", "range", "longshot", "dart", "lethal tempo"),
        Glyph.CROSSHAIR to listOf("sniper", "scope", "=aim", "crosshair", "headshot", "marksman", "rifle", "pistol", "smg", "shotgun", "=gun", "bullet", "operator"),
        Glyph.BOMB to listOf("bomb", "blast", "explo", "grenade", "mine", "detonat", "burst", "spike", "charge", "molly", "molotov", "nade"),
        Glyph.BLADE to listOf("blade", "edge", "cleave", "slash", "sword", "sabre", "saber", "dagger", "knife", "=axe", "scythe", "spear", "lance", "=cut", "sever", "duel", "assassin", "katana", "glaive"),
        Glyph.BOOT to listOf("boot", "greave", "tread", "march", "step", "stride", "sprint", "move", "speed", "walk", "=run"),
        Glyph.POTION to listOf("potion", "elixir", "flask", "brew", "tonic", "draught", "vial", "alchem", "poison", "venom", "toxic"),
    )

    /** Colours of each glyph's element: main, accent, glow. */
    private val COLORS: Map<Glyph, Triple<Long, Long, Long>> = mapOf(
        Glyph.FLAME to Triple(0xFFB33A1A, 0xFFFFB347, 0xFFFFD27A), Glyph.FROST to Triple(0xFF1F5C8A, 0xFFB8ECFF, 0xFFE6FBFF),
        Glyph.BOLT to Triple(0xFF3B2F8F, 0xFFFFE45C, 0xFFFFF4B0), Glyph.LEAF to Triple(0xFF1F6B3A, 0xFF9BE36B, 0xFFD8FFB8),
        Glyph.SKULL to Triple(0xFF3A2147, 0xFFC9B8D9, 0xFF9DFF9A), Glyph.SHIELD to Triple(0xFF26416B, 0xFFD9C27A, 0xFFFFF0B8),
        Glyph.BLADE to Triple(0xFF5A1E24, 0xFFD8DEE8, 0xFFFF8A80), Glyph.ARROW to Triple(0xFF3E5A2B, 0xFFE0C38A, 0xFFF4FFB8),
        Glyph.EYE to Triple(0xFF14505A, 0xFF7CF0E0, 0xFFCFFFF8), Glyph.HEART to Triple(0xFF7A1630, 0xFFFF6F8A, 0xFFFFC4D0),
        Glyph.WING to Triple(0xFF2C5D86, 0xFFE8F6FF, 0xFFBFE8FF), Glyph.MOON to Triple(0xFF1E1B4B, 0xFFC7CCF5, 0xFF9AA6FF),
        Glyph.SUN to Triple(0xFF8A5A12, 0xFFFFE08A, 0xFFFFF6C8), Glyph.STAR to Triple(0xFF2D1B5E, 0xFFFFD36E, 0xFFE2C8FF),
        Glyph.GEM to Triple(0xFF5A1A6B, 0xFF6EF0FF, 0xFFF7B8FF), Glyph.WAVE to Triple(0xFF103F73, 0xFF5EC8FF, 0xFFBDE9FF),
        Glyph.ROCK to Triple(0xFF4A3722, 0xFFC9A27A, 0xFFFFD9A8), Glyph.CROWN to Triple(0xFF4B1F5E, 0xFFFFD25E, 0xFFFFF0B0),
        Glyph.HOURGLASS to Triple(0xFF4E3B1E, 0xFFF0D59A, 0xFFFFF2CC), Glyph.FIST to Triple(0xFF6E1A14, 0xFFFF9466, 0xFFFFC2A8),
        Glyph.COIN to Triple(0xFF5E4410, 0xFFFFD447, 0xFFFFF1A8), Glyph.BOOT to Triple(0xFF4A3020, 0xFFD9A066, 0xFFFFE0B8),
        Glyph.BEAST to Triple(0xFF3A2A12, 0xFFFF9F43, 0xFFFFD97A), Glyph.ORB to Triple(0xFF1F2A7A, 0xFF8AA8FF, 0xFFD6E0FF),
        Glyph.SPIRAL to Triple(0xFF3E1460, 0xFFD27CFF, 0xFFF0C8FF), Glyph.CROSSHAIR to Triple(0xFF2A2F38, 0xFFFF5A4E, 0xFFFFB0A8),
        Glyph.BOMB to Triple(0xFF2B2B2B, 0xFFFF8C2E, 0xFFFFD08A), Glyph.CLAW to Triple(0xFF4A1414, 0xFFE8D8C8, 0xFFFF7A6A),
        Glyph.POTION to Triple(0xFF1E4A3A, 0xFFB8FF6E, 0xFFF0B8FF), Glyph.TOWER to Triple(0xFF3A3F4A, 0xFFC8CED8, 0xFFFFE6A8),
    )

    /** The glyph a word stem points to, or null. */
    fun glyphOf(text: String): Glyph? {
        val t = text.lowercase()
        val words = t.split(Regex("[^a-z]+")).filter { it.isNotEmpty() }
        // A stem matches the start of a word ("frost" in "Frostfire"); "=word" only the whole word ("ice", not "price").
        fun hit(stem: String) = when {
            stem.startsWith("=") -> stem.substring(1) in words
            ' ' in stem -> stem in t
            else -> words.any { it.startsWith(stem) }
        }
        return WORDS.firstOrNull { (_, ws) -> ws.any(::hit) }?.first
    }

    /**
     * The theme of an entity: the first of `texts` with a matching word decides (pass the name first, then its
     * description or type); `fallback` when none matches, else a glyph from the seed.
     */
    fun of(seed: Int, texts: List<String?>, fallback: Glyph? = null): Theme {
        val hit = texts.firstNotNullOfOrNull { it?.let(::glyphOf) }
        val g = hit ?: fallback ?: Glyph.entries[GenArt.mix(seed, 31) % Glyph.entries.size]
        // A creature takes the colours of the element in its name (an Ember Drake burns, a Tide Turtle is sea-blue).
        val element = if (g == Glyph.BEAST) texts.firstNotNullOfOrNull { t -> t?.let { glyphOf(it.lowercase().split(Regex("[^a-z]+")).filter { w -> glyphOf(w) != Glyph.BEAST }.joinToString(" ")) } } else null
        val (a, b, c) = COLORS.getValue(element ?: g)
        // A slight per-entity shift so two fire runes are not identical.
        val shift = ((GenArt.mix(seed, 32) % 21) - 10) / 100f
        return Theme(g, tint(c(a), shift), c(b), c(c), hit != null, if (g == Glyph.BEAST) creatureOf(texts.filterNotNull().joinToString(" ")) else 0)
    }

    private fun tint(c: Color, s: Float) = Color((c.red + s).coerceIn(0f, 1f), (c.green + s * 0.5f).coerceIn(0f, 1f), (c.blue - s * 0.5f).coerceIn(0f, 1f), c.alpha)
}

/** Frames of generated icons: runes and objectives round, emblems / arcana hexagonal, items / spells / talents square, facets diamond. */
enum class IconFrame { ROUND, HEX, SQUARE, DIAMOND }

/**
 * A generated icon for fictional content without official art: a framed, lit background in the theme's colours,
 * a soft glow and the glyph drawn with a gradient, an outline and a highlight.
 */
@Composable
fun GenIcon(key: String, texts: List<String?>, size: Dp, frame: IconFrame, fallback: ArtTheme.Glyph? = null, style: ArtStyle? = null) {
    val seed = key.hashCode()
    val th0 = remember(key, texts.joinToString("|"), fallback) { ArtTheme.of(seed, texts, fallback) }
    // A game's own icon look (items): Dota's are darker and weathered, Mobile Legends' brighter, and so on.
    val th = when (style) {
        ArtStyle.GRITTY -> ArtTheme.Theme(th0.glyph, th0.c1.darker(0.35f), th0.c2.darker(0.15f), th0.glow.darker(0.1f), th0.matched, th0.creature)
        ArtStyle.VIVID -> ArtTheme.Theme(th0.glyph, th0.c1.lighter(0.12f), th0.c2.lighter(0.08f), th0.glow, th0.matched, th0.creature)
        else -> th0
    }
    val fr = when (style) { ArtStyle.EASTERN -> IconFrame.ROUND; null -> frame; else -> IconFrame.SQUARE }
    Canvas(Modifier.size(size)) {
        val s = this.size.minDimension
        val shape = if (style == ArtStyle.PAINTED || style == ArtStyle.GRITTY) Path().apply { addRect(androidx.compose.ui.geometry.Rect(s * 0.03f, s * 0.03f, s * 0.97f, s * 0.97f)) } else framePath(fr, s)
        clipPath(shape) {
            // Background: the element's colour lit from above, dark at the edges, with faint rays.
            drawRect(Brush.radialGradient(listOf(th.c1.lighter(0.18f), th.c1, Color(0xFF0B0E18)), center = Offset(s * 0.5f, s * 0.38f), radius = s * 0.85f))
            if (style == ArtStyle.GRITTY) for (k in 0 until 30) drawCircle(Color.Black.copy(alpha = 0.2f), s * (0.006f + (GenArt.mix(seed, 600 + k) % 10) / 600f), Offset(s * (GenArt.mix(seed, 640 + k) % 100) / 100f, s * (GenArt.mix(seed, 680 + k) % 100) / 100f))
            if (style == ArtStyle.EASTERN) for (k in 0..2) drawArc(Color(0xFFE0B85A).copy(alpha = 0.3f), 180f, 200f, false, Offset(s * (0.1f + k * 0.28f), s * 0.72f), Size(s * 0.22f, s * 0.16f), style = Stroke(s * 0.02f))
            rotate(GenArt.mix(seed, 33) % 360f, Offset(s / 2, s / 2)) {
                for (k in 0 until 8) {
                    val a = k * PI.toFloat() / 4
                    drawLine(th.glow.copy(alpha = 0.06f), Offset(s / 2, s / 2), Offset(s / 2 + cos(a) * s, s / 2 + sin(a) * s), strokeWidth = s * 0.08f)
                }
            }
            // Glow behind the glyph.
            drawCircle(Brush.radialGradient(listOf(th.glow.copy(alpha = if (style == ArtStyle.GRITTY) 0.3f else 0.55f), Color.Transparent), center = Offset(s / 2, s / 2), radius = s * 0.42f), s * 0.42f, Offset(s / 2, s / 2))
            drawGlyph(th.glyph, s, th, seed)
            // Vignette (heavier in the weathered style); a glossy top in the bright one.
            drawRect(Brush.radialGradient(listOf(Color.Transparent, Color.Black.copy(alpha = if (style == ArtStyle.GRITTY) 0.65f else 0.45f)), center = Offset(s / 2, s / 2), radius = s * 0.75f))
            if (style == ArtStyle.VIVID) drawRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.35f), Color.Transparent), 0f, s * 0.45f), size = Size(s, s * 0.45f))
        }
        when (style) {
            // Painted fantasy: a thin dark line inside a gold-bronze frame.
            ArtStyle.PAINTED -> { drawPath(shape, Color.Black.copy(alpha = 0.8f), style = Stroke(s * 0.06f)); drawPath(shape, Brush.linearGradient(listOf(Color(0xFFE8C77A), Color(0xFF7A5A22), Color(0xFFE8C77A)), Offset.Zero, Offset(s, s)), style = Stroke(s * 0.03f)) }
            // Cleaner: a soft gold and teal rim.
            ArtStyle.POLISHED -> drawPath(shape, Brush.linearGradient(listOf(Color(0xFF8FE6E8), Color(0xFFE8D08A)), Offset.Zero, Offset(s, s)), style = Stroke(s * 0.035f))
            // Weathered: a hard black border.
            ArtStyle.GRITTY -> drawPath(shape, Color(0xFF050505), style = Stroke(s * 0.07f))
            // Bright: a thick glossy gold border.
            ArtStyle.VIVID -> { drawPath(shape, Brush.verticalGradient(listOf(Color(0xFFFFF1B8), Color(0xFFE0A030), Color(0xFF8A5A10)), 0f, s), style = Stroke(s * 0.07f)); drawPath(shape, Color.White.copy(alpha = 0.6f), style = Stroke(s * 0.012f)) }
            // Eastern: a gold ring around a jade one.
            ArtStyle.EASTERN -> { drawPath(shape, Color(0xFFE0B85A), style = Stroke(s * 0.06f)); drawCircle(Color(0xFF4FB39A), s * 0.43f, Offset(s / 2, s / 2), style = Stroke(s * 0.015f)) }
            else -> {
                // Bevelled frame: a dark line, then the accent.
                drawPath(shape, Color.Black.copy(alpha = 0.7f), style = Stroke(s * 0.07f))
                drawPath(shape, Brush.linearGradient(listOf(th.c2, th.c1.lighter(0.1f), th.c2), Offset.Zero, Offset(s, s)), style = Stroke(s * 0.035f))
            }
        }
    }
}

private fun Color.lighter(f: Float) = Color((red + f).coerceAtMost(1f), (green + f).coerceAtMost(1f), (blue + f).coerceAtMost(1f), alpha)
private fun Color.darker(f: Float) = Color(red * (1 - f), green * (1 - f), blue * (1 - f), alpha)

private fun framePath(f: IconFrame, s: Float): Path = Path().apply {
    val m = s * 0.03f
    when (f) {
        IconFrame.ROUND -> addOval(androidx.compose.ui.geometry.Rect(m, m, s - m, s - m))
        IconFrame.SQUARE -> addRoundRect(androidx.compose.ui.geometry.RoundRect(m, m, s - m, s - m, androidx.compose.ui.geometry.CornerRadius(s * 0.14f)))
        IconFrame.DIAMOND -> { moveTo(s / 2, m); lineTo(s - m, s / 2); lineTo(s / 2, s - m); lineTo(m, s / 2); close() }
        IconFrame.HEX -> { for (k in 0 until 6) { val a = (PI / 3 * k - PI / 2).toFloat(); val x = s / 2 + cos(a) * (s / 2 - m); val y = s / 2 + sin(a) * (s / 2 - m); if (k == 0) moveTo(x, y) else lineTo(x, y) }; close() }
    }
}

/** Fill a glyph path with the theme's gradient, outline it and add a highlight. */
private fun DrawScope.solid(p: Path, s: Float, th: ArtTheme.Theme) {
    drawPath(p, Color.Black.copy(alpha = 0.35f), style = Stroke(s * 0.06f))
    drawPath(p, Brush.linearGradient(listOf(th.glow, th.c2, th.c2.darker(0.35f)), Offset(s * 0.3f, s * 0.2f), Offset(s * 0.7f, s * 0.85f)))
    drawPath(p, Color.White.copy(alpha = 0.35f), style = Stroke(s * 0.012f))
}

private fun DrawScope.line(a: Offset, b: Offset, s: Float, th: ArtTheme.Theme, width: Float = 0.06f) {
    drawLine(Color.Black.copy(alpha = 0.35f), a, b, strokeWidth = s * (width + 0.03f), cap = StrokeCap.Round)
    drawLine(Brush.linearGradient(listOf(th.glow, th.c2), a, b), a, b, strokeWidth = s * width, cap = StrokeCap.Round)
}

private fun P(s: Float, vararg pts: Float): Path = Path().apply {
    moveTo(pts[0] * s, pts[1] * s)
    var i = 2
    while (i + 1 < pts.size) { lineTo(pts[i] * s, pts[i + 1] * s); i += 2 }
    close()
}

internal fun DrawScope.drawGlyph(g: ArtTheme.Glyph, s: Float, th: ArtTheme.Theme, seed: Int) {
    val o = Offset(s / 2, s / 2)
    when (g) {
        ArtTheme.Glyph.FLAME -> {
            val p = Path().apply {
                moveTo(s * 0.5f, s * 0.14f); cubicTo(s * 0.62f, s * 0.34f, s * 0.8f, s * 0.42f, s * 0.74f, s * 0.66f)
                cubicTo(s * 0.7f, s * 0.82f, s * 0.58f, s * 0.88f, s * 0.5f, s * 0.88f); cubicTo(s * 0.38f, s * 0.88f, s * 0.26f, s * 0.8f, s * 0.26f, s * 0.64f)
                cubicTo(s * 0.26f, s * 0.5f, s * 0.36f, s * 0.44f, s * 0.38f, s * 0.32f); cubicTo(s * 0.44f, s * 0.42f, s * 0.46f, s * 0.46f, s * 0.48f, s * 0.5f); cubicTo(s * 0.52f, s * 0.38f, s * 0.5f, s * 0.26f, s * 0.5f, s * 0.14f); close()
            }
            solid(p, s, th)
            drawOval(Color.White.copy(alpha = 0.55f), Offset(s * 0.43f, s * 0.6f), Size(s * 0.14f, s * 0.22f))
        }
        ArtTheme.Glyph.FROST -> for (k in 0 until 6) {
            rotate(k * 60f, o) { line(Offset(s / 2, s * 0.16f), Offset(s / 2, s / 2), s, th, 0.05f); line(Offset(s / 2, s * 0.28f), Offset(s * 0.42f, s * 0.2f), s, th, 0.035f); line(Offset(s / 2, s * 0.28f), Offset(s * 0.58f, s * 0.2f), s, th, 0.035f) }
        }
        ArtTheme.Glyph.BOLT -> solid(P(s, 0.56f, 0.1f, 0.28f, 0.54f, 0.47f, 0.54f, 0.4f, 0.9f, 0.74f, 0.42f, 0.54f, 0.42f), s, th)
        ArtTheme.Glyph.LEAF -> {
            val p = Path().apply { moveTo(s * 0.22f, s * 0.8f); cubicTo(s * 0.2f, s * 0.4f, s * 0.5f, s * 0.16f, s * 0.82f, s * 0.16f); cubicTo(s * 0.82f, s * 0.5f, s * 0.58f, s * 0.8f, s * 0.22f, s * 0.8f); close() }
            solid(p, s, th)
            line(Offset(s * 0.24f, s * 0.78f), Offset(s * 0.7f, s * 0.3f), s, th, 0.025f)
        }
        ArtTheme.Glyph.SKULL -> {
            val p = Path().apply { addOval(androidx.compose.ui.geometry.Rect(s * 0.24f, s * 0.16f, s * 0.76f, s * 0.66f)); addRect(androidx.compose.ui.geometry.Rect(s * 0.34f, s * 0.56f, s * 0.66f, s * 0.8f)) }
            solid(p, s, th)
            drawOval(Color(0xFF0B0E18), Offset(s * 0.32f, s * 0.36f), Size(s * 0.14f, s * 0.15f)); drawOval(Color(0xFF0B0E18), Offset(s * 0.54f, s * 0.36f), Size(s * 0.14f, s * 0.15f))
            drawCircle(th.glow, s * 0.025f, Offset(s * 0.39f, s * 0.44f)); drawCircle(th.glow, s * 0.025f, Offset(s * 0.61f, s * 0.44f))
            for (k in 0..2) drawLine(Color(0xFF0B0E18), Offset(s * (0.42f + 0.08f * k), s * 0.64f), Offset(s * (0.42f + 0.08f * k), s * 0.78f), strokeWidth = s * 0.02f)
        }
        ArtTheme.Glyph.SHIELD -> {
            val p = Path().apply { moveTo(s * 0.5f, s * 0.12f); lineTo(s * 0.8f, s * 0.24f); cubicTo(s * 0.8f, s * 0.56f, s * 0.7f, s * 0.76f, s * 0.5f, s * 0.9f); cubicTo(s * 0.3f, s * 0.76f, s * 0.2f, s * 0.56f, s * 0.2f, s * 0.24f); close() }
            solid(p, s, th)
            line(Offset(s * 0.5f, s * 0.22f), Offset(s * 0.5f, s * 0.78f), s, th, 0.03f); line(Offset(s * 0.3f, s * 0.42f), Offset(s * 0.7f, s * 0.42f), s, th, 0.03f)
        }
        ArtTheme.Glyph.BLADE -> {
            solid(P(s, 0.78f, 0.14f, 0.84f, 0.2f, 0.42f, 0.64f, 0.36f, 0.58f), s, th)
            line(Offset(s * 0.28f, s * 0.54f), Offset(s * 0.46f, s * 0.72f), s, th, 0.06f)
            line(Offset(s * 0.36f, s * 0.64f), Offset(s * 0.2f, s * 0.8f), s, th, 0.07f)
            drawCircle(th.glow, s * 0.04f, Offset(s * 0.18f, s * 0.82f))
        }
        ArtTheme.Glyph.ARROW -> {
            line(Offset(s * 0.2f, s * 0.8f), Offset(s * 0.74f, s * 0.26f), s, th, 0.045f)
            solid(P(s, 0.84f, 0.16f, 0.62f, 0.24f, 0.76f, 0.38f), s, th)
            solid(P(s, 0.2f, 0.8f, 0.16f, 0.62f, 0.28f, 0.7f), s, th); solid(P(s, 0.2f, 0.8f, 0.38f, 0.84f, 0.3f, 0.72f), s, th)
        }
        ArtTheme.Glyph.EYE -> {
            val p = Path().apply { moveTo(s * 0.12f, s * 0.5f); quadraticTo(s * 0.5f, s * 0.12f, s * 0.88f, s * 0.5f); quadraticTo(s * 0.5f, s * 0.88f, s * 0.12f, s * 0.5f); close() }
            solid(p, s, th)
            drawCircle(Color(0xFF0B0E18), s * 0.16f, o); drawCircle(th.glow, s * 0.1f, o); drawCircle(Color(0xFF0B0E18), s * 0.045f, o)
            drawCircle(Color.White.copy(alpha = 0.8f), s * 0.025f, Offset(s * 0.46f, s * 0.45f))
        }
        ArtTheme.Glyph.HEART -> {
            val p = Path().apply { moveTo(s * 0.5f, s * 0.84f); cubicTo(s * 0.1f, s * 0.56f, s * 0.14f, s * 0.2f, s * 0.36f, s * 0.2f); cubicTo(s * 0.46f, s * 0.2f, s * 0.5f, s * 0.3f, s * 0.5f, s * 0.32f); cubicTo(s * 0.5f, s * 0.3f, s * 0.54f, s * 0.2f, s * 0.64f, s * 0.2f); cubicTo(s * 0.86f, s * 0.2f, s * 0.9f, s * 0.56f, s * 0.5f, s * 0.84f); close() }
            solid(p, s, th)
            drawOval(Color.White.copy(alpha = 0.45f), Offset(s * 0.28f, s * 0.28f), Size(s * 0.12f, s * 0.08f))
        }
        ArtTheme.Glyph.WING -> for (k in 0 until 4) {
            val y = s * (0.3f + k * 0.11f); val x0 = s * (0.2f + k * 0.04f)
            solid(Path().apply { moveTo(s * 0.74f, s * 0.78f); quadraticTo(s * 0.5f, y + s * 0.02f, x0, y); quadraticTo(s * 0.5f, y + s * 0.12f, s * 0.74f, s * 0.78f); close() }, s, th)
        }
        ArtTheme.Glyph.MOON -> {
            val p = Path().apply { addOval(androidx.compose.ui.geometry.Rect(s * 0.18f, s * 0.18f, s * 0.82f, s * 0.82f)) }
            solid(p, s, th)
            drawCircle(th.c1.darker(0.2f), s * 0.3f, Offset(s * 0.64f, s * 0.42f))
            for (k in 0..2) drawCircle(th.glow.copy(alpha = 0.8f), s * 0.018f, Offset(s * (0.66f + 0.07f * k), s * (0.74f - 0.1f * k)))
        }
        ArtTheme.Glyph.SUN -> {
            for (k in 0 until 12) rotate(k * 30f, o) { solid(P(s, 0.47f, 0.24f, 0.53f, 0.24f, 0.5f, 0.08f), s, th) }
            solid(Path().apply { addOval(androidx.compose.ui.geometry.Rect(s * 0.3f, s * 0.3f, s * 0.7f, s * 0.7f)) }, s, th)
        }
        ArtTheme.Glyph.STAR -> {
            val p = Path(); for (k in 0 until 10) { val r = if (k % 2 == 0) 0.38f else 0.16f; val a = (PI / 5 * k - PI / 2).toFloat(); val x = s / 2 + cos(a) * s * r; val y = s / 2 + sin(a) * s * r; if (k == 0) p.moveTo(x, y) else p.lineTo(x, y) }; p.close()
            solid(p, s, th)
            for (k in 0..2) drawCircle(th.glow, s * 0.015f, Offset(s * (0.2f + 0.3f * k), s * (0.2f + (k % 2) * 0.6f)))
        }
        ArtTheme.Glyph.GEM -> {
            solid(P(s, 0.3f, 0.3f, 0.7f, 0.3f, 0.84f, 0.44f, 0.5f, 0.86f, 0.16f, 0.44f), s, th)
            drawPath(P(s, 0.3f, 0.3f, 0.5f, 0.44f, 0.7f, 0.3f), Color.White.copy(alpha = 0.35f)); line(Offset(s * 0.5f, s * 0.44f), Offset(s * 0.5f, s * 0.84f), s, th, 0.012f)
        }
        ArtTheme.Glyph.ORB -> {
            drawCircle(Brush.radialGradient(listOf(Color.White, th.glow, th.c2, th.c1), center = Offset(s * 0.42f, s * 0.4f), radius = s * 0.34f), s * 0.28f, o)
            drawCircle(th.c2, s * 0.36f, o, style = Stroke(s * 0.025f))
            rotate(35f, o) { drawOval(th.glow.copy(alpha = 0.7f), Offset(s * 0.12f, s * 0.44f), Size(s * 0.76f, s * 0.12f), style = Stroke(s * 0.02f)) }
        }
        ArtTheme.Glyph.SPIRAL -> {
            val p = Path(); for (k in 0..60) { val t = k / 60f * 3.2f * PI.toFloat(); val r = s * (0.04f + 0.34f * k / 60f); val x = s / 2 + cos(t) * r; val y = s / 2 + sin(t) * r; if (k == 0) p.moveTo(x, y) else p.lineTo(x, y) }
            drawPath(p, Color.Black.copy(alpha = 0.35f), style = Stroke(s * 0.09f, cap = StrokeCap.Round))
            drawPath(p, Brush.sweepGradient(listOf(th.glow, th.c2, th.glow), o), style = Stroke(s * 0.06f, cap = StrokeCap.Round))
        }
        ArtTheme.Glyph.WAVE -> for (k in 0..2) {
            val y = s * (0.34f + k * 0.16f)
            val p = Path().apply { moveTo(s * 0.14f, y); cubicTo(s * 0.3f, y - s * 0.12f, s * 0.42f, y + s * 0.1f, s * 0.58f, y - s * 0.02f); cubicTo(s * 0.7f, y - s * 0.12f, s * 0.8f, y, s * 0.86f, y - s * 0.04f) }
            drawPath(p, Color.Black.copy(alpha = 0.35f), style = Stroke(s * 0.08f, cap = StrokeCap.Round))
            drawPath(p, Brush.linearGradient(listOf(th.glow, th.c2), Offset(0f, y), Offset(s, y)), style = Stroke(s * 0.055f, cap = StrokeCap.Round))
        }
        ArtTheme.Glyph.ROCK -> { solid(P(s, 0.14f, 0.8f, 0.36f, 0.3f, 0.5f, 0.46f, 0.66f, 0.18f, 0.88f, 0.8f), s, th); drawPath(P(s, 0.6f, 0.3f, 0.66f, 0.18f, 0.72f, 0.32f), Color.White.copy(alpha = 0.6f)) }
        ArtTheme.Glyph.CROWN -> {
            solid(P(s, 0.18f, 0.72f, 0.14f, 0.3f, 0.34f, 0.48f, 0.5f, 0.22f, 0.66f, 0.48f, 0.86f, 0.3f, 0.82f, 0.72f), s, th)
            for (x in listOf(0.14f, 0.5f, 0.86f)) drawCircle(th.glow, s * 0.045f, Offset(s * x, s * (if (x == 0.5f) 0.2f else 0.28f)))
            drawRect(th.c2.darker(0.3f), Offset(s * 0.2f, s * 0.72f), Size(s * 0.6f, s * 0.08f))
        }
        ArtTheme.Glyph.HOURGLASS -> {
            solid(P(s, 0.28f, 0.16f, 0.72f, 0.16f, 0.54f, 0.5f, 0.72f, 0.84f, 0.28f, 0.84f, 0.46f, 0.5f), s, th)
            drawPath(P(s, 0.38f, 0.76f, 0.62f, 0.76f, 0.5f, 0.6f), th.c1.darker(0.3f))
            line(Offset(s * 0.22f, s * 0.14f), Offset(s * 0.78f, s * 0.14f), s, th, 0.04f); line(Offset(s * 0.22f, s * 0.86f), Offset(s * 0.78f, s * 0.86f), s, th, 0.04f)
        }
        ArtTheme.Glyph.FIST -> {
            val p = Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(s * 0.24f, s * 0.3f, s * 0.76f, s * 0.72f, androidx.compose.ui.geometry.CornerRadius(s * 0.1f))); addRect(androidx.compose.ui.geometry.Rect(s * 0.34f, s * 0.68f, s * 0.68f, s * 0.88f)) }
            solid(p, s, th)
            for (k in 1..3) drawLine(Color.Black.copy(alpha = 0.4f), Offset(s * (0.24f + 0.13f * k), s * 0.32f), Offset(s * (0.24f + 0.13f * k), s * 0.5f), strokeWidth = s * 0.02f)
            for (k in 0..2) drawLine(th.glow, Offset(s * (0.16f + 0.05f * k), s * (0.2f + 0.08f * k)), Offset(s * (0.06f + 0.05f * k), s * (0.14f + 0.08f * k)), strokeWidth = s * 0.02f)
        }
        ArtTheme.Glyph.COIN -> {
            solid(Path().apply { addOval(androidx.compose.ui.geometry.Rect(s * 0.2f, s * 0.2f, s * 0.8f, s * 0.8f)) }, s, th)
            drawCircle(th.c2.darker(0.25f), s * 0.22f, o, style = Stroke(s * 0.025f))
            solid(P(s, 0.5f, 0.36f, 0.6f, 0.5f, 0.5f, 0.64f, 0.4f, 0.5f), s, th)
        }
        ArtTheme.Glyph.BOOT -> {
            solid(P(s, 0.34f, 0.14f, 0.58f, 0.14f, 0.58f, 0.6f, 0.84f, 0.7f, 0.84f, 0.84f, 0.22f, 0.84f, 0.3f, 0.6f), s, th)
            for (k in 0..2) drawLine(th.glow.copy(alpha = 0.7f), Offset(s * 0.18f, s * (0.3f + 0.12f * k)), Offset(s * 0.06f, s * (0.3f + 0.12f * k)), strokeWidth = s * 0.025f)
        }
        ArtTheme.Glyph.BEAST -> when (th.creature) {
            1 -> { // turtle: domed shell with plates, head and feet
                solid(Path().apply { addOval(androidx.compose.ui.geometry.Rect(s * 0.66f, s * 0.42f, s * 0.9f, s * 0.62f)) }, s, th)
                for (x in listOf(0.24f, 0.62f)) solid(Path().apply { addOval(androidx.compose.ui.geometry.Rect(s * x, s * 0.66f, s * (x + 0.14f), s * 0.82f)) }, s, th)
                solid(Path().apply { moveTo(s * 0.12f, s * 0.7f); cubicTo(s * 0.12f, s * 0.2f, s * 0.78f, s * 0.2f, s * 0.78f, s * 0.7f); close() }, s, th)
                for ((x, y) in listOf(0.3f to 0.48f, 0.45f to 0.38f, 0.6f to 0.48f, 0.45f to 0.58f)) drawPath(P(s, x - 0.07f, y, x, y - 0.06f, x + 0.07f, y, x, y + 0.06f), th.c1.copy(alpha = 0.55f))
                drawCircle(th.glow, s * 0.022f, Offset(s * 0.83f, s * 0.49f))
            }
            2 -> { // golem: a blocky stone head with a glowing core
                solid(P(s, 0.24f, 0.24f, 0.76f, 0.2f, 0.82f, 0.62f, 0.66f, 0.84f, 0.34f, 0.84f, 0.18f, 0.62f), s, th)
                drawPath(P(s, 0.3f, 0.42f, 0.46f, 0.42f, 0.44f, 0.5f, 0.3f, 0.5f), th.glow); drawPath(P(s, 0.54f, 0.42f, 0.7f, 0.42f, 0.7f, 0.5f, 0.56f, 0.5f), th.glow)
                drawLine(Color.Black.copy(alpha = 0.45f), Offset(s * 0.4f, s * 0.68f), Offset(s * 0.6f, s * 0.68f), strokeWidth = s * 0.03f)
                drawLine(Color.Black.copy(alpha = 0.3f), Offset(s * 0.5f, s * 0.22f), Offset(s * 0.46f, s * 0.36f), strokeWidth = s * 0.015f)
            }
            3 -> { // lord: a crowned, many-horned head with a fanged jaw
                solid(P(s, 0.28f, 0.34f, 0.72f, 0.34f, 0.8f, 0.6f, 0.62f, 0.88f, 0.38f, 0.88f, 0.2f, 0.6f), s, th)
                for ((x0, x1) in listOf(0.3f to 0.1f, 0.38f to 0.24f, 0.62f to 0.76f, 0.7f to 0.9f)) solid(P(s, x0 - 0.04f, 0.36f, x1, 0.08f, x0 + 0.04f, 0.34f), s, th)
                drawPath(P(s, 0.34f, 0.5f, 0.46f, 0.54f, 0.36f, 0.58f), th.glow); drawPath(P(s, 0.66f, 0.5f, 0.54f, 0.54f, 0.64f, 0.58f), th.glow)
                for (k in 0..3) drawPath(P(s, 0.4f + 0.06f * k, 0.72f, 0.43f + 0.06f * k, 0.82f, 0.46f + 0.06f * k, 0.72f), Color.White.copy(alpha = 0.8f))
            }
            4 -> { // herald: a hooded beast with one great eye
                solid(Path().apply { moveTo(s * 0.5f, s * 0.12f); cubicTo(s * 0.86f, s * 0.2f, s * 0.86f, s * 0.7f, s * 0.5f, s * 0.88f); cubicTo(s * 0.14f, s * 0.7f, s * 0.14f, s * 0.2f, s * 0.5f, s * 0.12f); close() }, s, th)
                drawOval(Color(0xFF0B0E18), Offset(s * 0.34f, s * 0.38f), Size(s * 0.32f, s * 0.22f)); drawCircle(th.glow, s * 0.08f, Offset(s * 0.5f, s * 0.49f)); drawCircle(Color(0xFF0B0E18), s * 0.03f, Offset(s * 0.5f, s * 0.49f))
                for (k in 0..2) drawLine(Color.Black.copy(alpha = 0.35f), Offset(s * (0.4f + 0.1f * k), s * 0.68f), Offset(s * (0.4f + 0.1f * k), s * 0.8f), strokeWidth = s * 0.02f)
            }
            else -> { // drake: horned head, snout, glowing eyes and spread wings behind
                for (sx in listOf(-1f, 1f)) solid(Path().apply { moveTo(s * (0.5f + sx * 0.12f), s * 0.46f); lineTo(s * (0.5f + sx * 0.44f), s * 0.18f); lineTo(s * (0.5f + sx * 0.38f), s * 0.38f); lineTo(s * (0.5f + sx * 0.46f), s * 0.42f); lineTo(s * (0.5f + sx * 0.2f), s * 0.6f); close() }, s, th)
                solid(P(s, 0.34f, 0.32f, 0.66f, 0.32f, 0.72f, 0.56f, 0.58f, 0.86f, 0.42f, 0.86f, 0.28f, 0.56f), s, th)
                solid(P(s, 0.36f, 0.34f, 0.26f, 0.12f, 0.42f, 0.3f), s, th); solid(P(s, 0.64f, 0.34f, 0.74f, 0.12f, 0.58f, 0.3f), s, th)
                drawPath(P(s, 0.37f, 0.46f, 0.47f, 0.5f, 0.38f, 0.53f), th.glow); drawPath(P(s, 0.63f, 0.46f, 0.53f, 0.5f, 0.62f, 0.53f), th.glow)
                drawCircle(Color(0xFF0B0E18), s * 0.018f, Offset(s * 0.46f, s * 0.78f)); drawCircle(Color(0xFF0B0E18), s * 0.018f, Offset(s * 0.54f, s * 0.78f))
            }
        }
        ArtTheme.Glyph.CROSSHAIR -> {
            drawCircle(Color.Black.copy(alpha = 0.35f), s * 0.3f, o, style = Stroke(s * 0.08f)); drawCircle(th.c2, s * 0.3f, o, style = Stroke(s * 0.05f))
            line(Offset(s * 0.5f, s * 0.1f), Offset(s * 0.5f, s * 0.36f), s, th, 0.04f); line(Offset(s * 0.5f, s * 0.64f), Offset(s * 0.5f, s * 0.9f), s, th, 0.04f)
            line(Offset(s * 0.1f, s * 0.5f), Offset(s * 0.36f, s * 0.5f), s, th, 0.04f); line(Offset(s * 0.64f, s * 0.5f), Offset(s * 0.9f, s * 0.5f), s, th, 0.04f)
            drawCircle(th.glow, s * 0.04f, o)
        }
        ArtTheme.Glyph.BOMB -> {
            solid(Path().apply { addOval(androidx.compose.ui.geometry.Rect(s * 0.2f, s * 0.3f, s * 0.74f, s * 0.84f)) }, s, th)
            line(Offset(s * 0.6f, s * 0.34f), Offset(s * 0.72f, s * 0.2f), s, th, 0.035f)
            for (k in 0 until 6) rotate(k * 60f, Offset(s * 0.76f, s * 0.16f)) { drawLine(th.glow, Offset(s * 0.76f, s * 0.16f), Offset(s * 0.76f, s * 0.07f), strokeWidth = s * 0.02f) }
            drawOval(Color.White.copy(alpha = 0.4f), Offset(s * 0.3f, s * 0.4f), Size(s * 0.12f, s * 0.08f))
        }
        ArtTheme.Glyph.CLAW -> for (k in 0..2) {
            val x = s * (0.3f + 0.17f * k)
            solid(Path().apply { moveTo(x, s * 0.86f); quadraticTo(x + s * 0.02f, s * 0.4f, x + s * 0.16f, s * 0.14f); quadraticTo(x + s * 0.06f, s * 0.46f, x + s * 0.07f, s * 0.86f); close() }, s, th)
        }
        ArtTheme.Glyph.POTION -> {
            solid(Path().apply { addOval(androidx.compose.ui.geometry.Rect(s * 0.22f, s * 0.36f, s * 0.78f, s * 0.88f)); addRect(androidx.compose.ui.geometry.Rect(s * 0.42f, s * 0.16f, s * 0.58f, s * 0.42f)) }, s, th)
            drawRect(th.c2.darker(0.4f), Offset(s * 0.38f, s * 0.12f), Size(s * 0.24f, s * 0.07f))
            for (k in 0..2) drawCircle(Color.White.copy(alpha = 0.6f), s * (0.02f + 0.01f * k), Offset(s * (0.4f + 0.1f * k), s * (0.6f + 0.06f * (k % 2))))
        }
        ArtTheme.Glyph.TOWER -> {
            solid(P(s, 0.3f, 0.86f, 0.36f, 0.32f, 0.64f, 0.32f, 0.7f, 0.86f), s, th)
            solid(P(s, 0.26f, 0.32f, 0.26f, 0.2f, 0.34f, 0.2f, 0.34f, 0.26f, 0.46f, 0.26f, 0.46f, 0.2f, 0.54f, 0.2f, 0.54f, 0.26f, 0.66f, 0.26f, 0.66f, 0.2f, 0.74f, 0.2f, 0.74f, 0.32f), s, th)
            drawRect(Color(0xFF0B0E18), Offset(s * 0.45f, s * 0.68f), Size(s * 0.1f, s * 0.18f)); drawCircle(th.glow, s * 0.035f, Offset(s * 0.5f, s * 0.46f))
        }
    }
}
