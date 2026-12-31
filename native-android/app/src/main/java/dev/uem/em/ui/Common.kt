package dev.uem.em.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Shapes
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.runtime.remember
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.uem.em.model.Player
import dev.uem.em.model.World

/** One colour set of the interface (dark or light). */
class Palette(
    val dark: Boolean, val bg: Color, val card: Color, val card2: Color, val card3: Color, val line: Color, val text: Color, val muted: Color, val faint: Color,
    val accent: Color, val accent2: Color, val gold: Color, val win: Color, val loss: Color, val red: Color,
)

/**
 * Design tokens. Dark "broadcast" palette (or a light one): a near-black navy canvas, two raised surface levels with
 * hairline borders, one blue accent (actions, selection), violet for highlights, gold for your club,
 * green / red for results. Every screen draws with these, so the whole app follows them.
 */
object Ui {
    val DARK = if (arena) ArenaStyle.night else Palette(true, Color(0xFF090D16), Color(0xFF121827), Color(0xFF1B2335), Color(0xFF232D43), Color(0xFF253049), Color(0xFFE9EDF5), Color(0xFF8C96AD), Color(0xFF76819B),
        Color(0xFF4F8CFF), Color(0xFF8B6CFF), Color(0xFFF5C451), Color(0xFF34D399), Color(0xFFFF6B6B), Color(0xFFFF5A6E))
    val LIGHT = if (arena) ArenaStyle.day else Palette(false, Color(0xFFF2F4F9), Color(0xFFFFFFFF), Color(0xFFEEF1F7), Color(0xFFE2E7F0), Color(0xFFD7DDE8), Color(0xFF131A2A), Color(0xFF5A6478), Color(0xFF6E788C),
        Color(0xFF2F6FEB), Color(0xFF6E52D9), Color(0xFF94690C), Color(0xFF0D7A4B), Color(0xFFC93434), Color(0xFFCC2F47))

    /** The colours in use; screens read them while composing, so switching redraws the whole app. */
    var palette by mutableStateOf(DARK)

    val bg: Color get() = palette.bg
    val card: Color get() = palette.card
    val card2: Color get() = palette.card2
    val card3: Color get() = palette.card3
    val line: Color get() = palette.line
    val text: Color get() = palette.text
    val muted: Color get() = palette.muted
    val faint: Color get() = palette.faint
    val accent: Color get() = palette.accent
    val accent2: Color get() = palette.accent2
    val accentSoft: Color get() = palette.accent.copy(alpha = if (palette.dark) 0.16f else 0.12f)
    /** Highlighted table rows (your team, your players). */
    val rowHi: Color get() = palette.accent.copy(alpha = if (palette.dark) 0.09f else 0.07f)
    val gold: Color get() = palette.gold
    val goldSoft: Color get() = palette.gold.copy(alpha = 0.15f)
    val win: Color get() = palette.win
    val loss: Color get() = palette.loss
    /** The first team of a match, or its blue side: blue in both themes (Arena's second accent is teal in the light one). */
    val blue: Color get() = if (arena && palette.dark) palette.accent2 else palette.accent
    val onAccent: Color get() = if (arena && palette.dark) ink else Color.White
    val red: Color get() = palette.red
    /** The 2D maps are dark in both themes: what stands on them takes the dark theme's colours. These are the first and the second team's. */
    val onMap: Array<Color> get() = arrayOf(if (arena) DARK.accent2 else DARK.accent, DARK.red)

    val radius = if (arena) 14.dp else 16.dp
    val shape = RoundedCornerShape(radius)
    /** Banner cards with white text (the same in both themes). */
    val hero = if (arena) ArenaStyle.hero else Brush.linearGradient(listOf(Color(0xFF1C3B7A), Color(0xFF3A2A7A), Color(0xFF151C2E)))
    val heroGold = if (arena) ArenaStyle.club else Brush.linearGradient(listOf(Color(0xFF5A4316), Color(0xFF2A2240), Color(0xFF151C2E)))
    /** Page headers drawn with the theme's text colours. */
    val heroSoft: Brush get() = if (palette.dark) hero else if (arena) Brush.horizontalGradient(listOf(card, card2)) else Brush.linearGradient(listOf(Color(0xFFDCE6FF), Color(0xFFE8E0FF), Color(0xFFF7F8FC)))
    val heroGoldSoft: Brush get() = if (palette.dark) heroGold else if (arena) Brush.horizontalGradient(listOf(card, goldSoft)) else Brush.linearGradient(listOf(Color(0xFFFFEBC2), Color(0xFFEDE6FF), Color(0xFFF7F8FC)))

    private val darkScheme = darkColorScheme(
        primary = DARK.accent, onPrimary = if (arena) ink else Color.White, primaryContainer = if (arena) Color(0xFF14355B) else Color(0xFF1E3A70), onPrimaryContainer = Color(0xFFD6E3FF),
        secondary = DARK.gold, onSecondary = Color(0xFF231A00), tertiary = DARK.accent2,
        background = DARK.bg, onBackground = DARK.text, surface = DARK.card, onSurface = DARK.text, surfaceVariant = DARK.card2, onSurfaceVariant = DARK.muted,
        surfaceContainer = DARK.card, surfaceContainerHigh = DARK.card2, surfaceContainerHighest = DARK.card3, surfaceContainerLow = DARK.card, surfaceContainerLowest = DARK.bg,
        outline = DARK.line, outlineVariant = DARK.line, error = DARK.loss, onError = Color.White,
    )
    private val lightScheme = lightColorScheme(
        primary = LIGHT.accent, onPrimary = Color.White, primaryContainer = Color(0xFFD9E4FF), onPrimaryContainer = Color(0xFF0B2A66),
        secondary = LIGHT.gold, onSecondary = Color.White, tertiary = LIGHT.accent2,
        background = LIGHT.bg, onBackground = LIGHT.text, surface = LIGHT.card, onSurface = LIGHT.text, surfaceVariant = LIGHT.card2, onSurfaceVariant = LIGHT.muted,
        surfaceContainer = LIGHT.card, surfaceContainerHigh = LIGHT.card2, surfaceContainerHighest = LIGHT.card3, surfaceContainerLow = LIGHT.card, surfaceContainerLowest = LIGHT.bg,
        outline = LIGHT.line, outlineVariant = LIGHT.line, error = LIGHT.loss, onError = Color.White,
    )
    val scheme: androidx.compose.material3.ColorScheme get() = if (palette.dark) darkScheme else lightScheme
    val typography = Typography(
        titleLarge = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.sp),
        titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
        titleSmall = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
        bodyLarge = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
        bodyMedium = TextStyle(fontSize = 13.sp, lineHeight = 18.sp),
        bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 16.sp),
        labelLarge = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.1.sp),
        labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium),
        labelSmall = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium),
    )
    val shapes = if (arena) Shapes(extraSmall = RoundedCornerShape(4.dp), small = RoundedCornerShape(6.dp), medium = shape, large = RoundedCornerShape(12.dp), extraLarge = RoundedCornerShape(16.dp)) else Shapes(extraSmall = RoundedCornerShape(6.dp), small = RoundedCornerShape(10.dp), medium = RoundedCornerShape(14.dp), large = RoundedCornerShape(18.dp), extraLarge = RoundedCornerShape(24.dp))
}

/** A content card: raised surface, hairline border, optional title with an accent mark and a right-hand action. */
@Composable
fun Card(title: String? = null, modifier: Modifier = Modifier, right: (@Composable () -> Unit)? = null, onTitle: (() -> Unit)? = null, content: @Composable () -> Unit) {
    if (arena) { StudioPanel(title, modifier, right, onTitle, content); return }
    Column(
        modifier.fillMaxWidth().padding(horizontal = if (arena) 10.dp else 12.dp, vertical = 5.dp).clip(Ui.shape).background(Ui.card)
            .border(1.dp, Ui.line.copy(alpha = 0.7f), Ui.shape).padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        if (title != null) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                Box(Modifier.size(width = 3.dp, height = 15.dp).background(Ui.accent, RoundedCornerShape(2.dp)))
                Spacer(Modifier.width(8.dp))
                // A title that names a team, player, league… opens its page ([onTitle], or the names in it as links).
                if (onTitle != null) Text(title, color = Ui.text, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, modifier = Modifier.weight(1f).clickable { onTitle() }, maxLines = 2, overflow = TextOverflow.Ellipsis)
                else LinkedText(title, color = Ui.text, weight = FontWeight.SemiBold, size = 15.sp, maxLines = 2, modifier = Modifier.weight(1f))
                right?.invoke()
            }
            if (arena) {
                Box(Modifier.fillMaxWidth().height(1.dp).background(Ui.line))
                Gap(10)
            }
        }
        content()
    }
}

/** A small uppercase section label between cards. */
@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) =
    Text(text.uppercase(), color = if (arena) Ui.accent else Ui.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, modifier = modifier.padding(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 4.dp))

/** "Open ›" style link used in card headers. */
@Composable
fun CardLink(text: String, onClick: () -> Unit) =
    Text("$text ›", color = Ui.accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { onClick() }.padding(horizontal = 6.dp, vertical = 4.dp))

/** A round icon badge (menus, quick actions). */
@Composable
fun IconBadge(icon: ImageVector, tint: Color = Ui.accent, size: Dp = 36.dp) {
    Box(Modifier.size(size).background(tint.copy(alpha = 0.16f), if (arena) Ui.shape else CircleShape), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(size * 0.55f))
    }
}

/** A count bubble (unread messages, pending offers). */
@Composable
fun CountBubble(n: Int, color: Color = if (!arena && Ui.palette.dark) Color(0xFFD92D45) else Ui.loss) {
    if (n <= 0) return
    Text(if (n > 99) "99+" else "$n", color = if (arena && Ui.palette.dark) ink else Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.background(color, RoundedCornerShape(50)).padding(horizontal = 6.dp, vertical = 1.dp))
}

/** Results as coloured squares, oldest first (W green, L red). */
@Composable
fun FormStrip(results: List<Boolean>, size: Dp = 18.dp) {
    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        for (won in results) Box(Modifier.size(size).background(if (won) Ui.win.copy(alpha = 0.22f) else Ui.loss.copy(alpha = 0.22f), RoundedCornerShape(5.dp)), contentAlignment = Alignment.Center) {
            Text(if (won) "W" else "L", color = if (won) Ui.win else Ui.loss, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
    }
}

/** Nothing to show yet: a short sentence in the muted colour, centred. */
@Composable
fun EmptyNote(text: String) = Text(text, color = Ui.muted, fontSize = 13.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp))

/** Small grey text; the tags of [clubs] in it open them (see [Links.find]). */
@Composable
fun Muted(text: String, size: Int = 12, clubs: List<Int> = emptyList()) = LinkedText(text, Ui.muted, size.sp, clubs = clubs)

/**
 * Small grey text of things and numbers that names nobody ("Phantom · Heavy shield", "MID · 64% HP"): the rifle opens no player called Phantom,
 * and a match on the 2D map does not search its scoreboard for names with every frame.
 */
@Composable
fun Facts(text: String, size: Int = 12) = Text(text, color = Ui.muted, fontSize = size.sp)

/** A fixed help sentence (no names filled in): its words stay plain when a player happens to be called "Beat" or "Swiss". */
@Composable
fun Note(text: String, size: Int = 12) = LinkedText(text, Ui.muted, size.sp, help = true, modifier = Modifier.testTag("note"))

/** A line of its own between cards and tabs, as far from the screen's edge as they are. */
@Composable
fun Aside(text: String, size: Int = 11, help: Boolean = false) = Box(Modifier.padding(horizontal = 16.dp, vertical = 2.dp)) { if (help) Note(text, size) else Muted(text, size) }

@Composable
fun TeamChip(w: World, teamId: Int, vm: GameVm, size: Dp = 22.dp, bold: Boolean = false, from: Boolean = false) {
    if (teamId < 0) { Muted("—"); return }
    val t = w.teams[teamId]
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable { vm.go(Screen.Team(teamId)) }) {
        TeamPic(t, size)
        Spacer(Modifier.width(7.dp))
        if (from) HomeFlag(w, teamId)
        val color = if (w.isMine(teamId)) Ui.gold else Ui.text; val weight = if (bold) FontWeight.Bold else FontWeight.Medium
        if (t.name.length < 18) Text(t.name, color = color, fontWeight = weight, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        else FitText(t.name, color, 14.sp, min = 9.sp, weight = weight)
    }
}

/** The flag of the country a club is at home in ("" for national teams and selections). */
internal fun homeFlag(w: World, teamId: Int): String = w.teams.getOrNull(teamId)?.takeIf { it.nationalOf.isEmpty() }?.let { flag(dev.uem.em.mgmt.Amateur.home(w, it)) } ?: ""

/** Where a club comes from, right before its name on the pages of competitions (the owner, 30 Dec 2026: "just so i can see easily which country is the club from"). */
@Composable
internal fun HomeFlag(w: World, teamId: Int, size: TextUnit = 13.sp) {
    val f = remember(w, teamId) { homeFlag(w, teamId) }
    if (f.isNotEmpty()) Text(f, fontSize = size, maxLines = 1, softWrap = false, modifier = Modifier.padding(end = 5.dp))
}

@Composable
fun PlayerChip(p: Player, vm: GameVm, size: Dp = 26.dp) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable { vm.go(Screen.Player(p.id)) }) {
        PlayerPic(p, size, round = true)
        Spacer(Modifier.width(7.dp))
        Text(p.handle, color = Ui.text, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** A table that scrolls sideways when its columns are wider than the screen (no clipped text). */
/** A column; a heading that names an event or a club opens it ([to]). */
class Col(val title: String, val width: Dp, val alignEnd: Boolean = true, val to: Screen? = null)

/**
 * Column widths that grow to fit what is shown: each header and cell reports its natural (one-line) width as it
 * is laid out, and a column widens to the widest seen (up to 2.5 times its planned width), so no number or
 * heading is ever cut off ("2028–2030", "RATING"). Widths only grow, so the table settles within a frame or two.
 */
class FitWidths(val size: Int) {
    private val extra = androidx.compose.runtime.mutableStateListOf<Float>().also { l -> repeat(this.size) { l.add(0f) } }
    fun width(i: Int, base: Dp): Dp = maxOf(base, extra.getOrElse(i) { 0f }.dp).coerceAtMost(base * 2.5f)
    fun report(i: Int, natural: Dp) { if (enabled && i in extra.indices && natural.value > extra[i] + 0.5f) { extra[i] = natural.value; writes++ } }

    companion object {
        /** Tests: switch fitting off; count of widenings (diagnostics). */
        @Volatile var enabled = true
        @Volatile var writes = 0L
    }
    fun total(bases: List<Dp>) = bases.indices.fold(0.dp) { s, i -> s + width(i, bases[i]) }
}

@Composable
fun rememberFitWidths(n: Int) = remember(n) { FitWidths(n) }

/** Reports the content's natural one-line width (plus the cell padding) to [fit] for column [i]. */
fun Modifier.fitReport(fit: FitWidths, i: Int, pad: Dp = 8.dp): Modifier = this.layout { m, c ->
    val natural = try { m.maxIntrinsicWidth(if (c.hasBoundedHeight) c.maxHeight else androidx.compose.ui.unit.Constraints.Infinity) } catch (_: Exception) { 0 }
    fit.report(i, natural.toDp() + pad + 1.dp)
    val p = m.measure(c.copy(minWidth = 0))
    layout(p.width, p.height) { p.place(0, 0) }
}

@Composable
fun Table(cols: List<Col>, rows: Int, onRow: ((Int) -> Unit)? = null, highlight: (Int) -> Boolean = { false }, cell: @Composable (row: Int, col: Int) -> Unit) {
    val scroll = rememberScrollState()
    val fit = rememberFitWidths(cols.size)
    if (arena) {
        val widths = cols.map { it.width }
        val ends = cols.map { it.alignEnd }
        Column {
            StudioRow(scroll, fit, widths, ends, -1) { i -> GridLabel(cols[i].title, link = cols[i].to) }
            for (r in 0 until rows) StudioRow(scroll, fit, widths, ends, r, highlight(r),
                onRow?.let { action -> { action(r) } }) { i -> cell(r, i) }
        }
        return
    }
    Box(Modifier.fillMaxWidth().horizontalScroll(scroll)) {
        Column {
            Row(Modifier.background(Ui.card2, RoundedCornerShape(8.dp)).padding(vertical = 5.dp)) {
                cols.forEachIndexed { ci, c ->
                    Box(Modifier.width(fit.width(ci, c.width)).padding(horizontal = 4.dp), contentAlignment = if (c.alignEnd) Alignment.CenterEnd else Alignment.CenterStart) {
                        Text(c.title.uppercase(), color = if (c.to != null) Ui.accent else Ui.muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.4.sp, modifier = Modifier.fitReport(fit, ci).opens(c.to), textAlign = if (c.alignEnd) TextAlign.End else TextAlign.Start, maxLines = 1, softWrap = false)
                    }
                }
            }
            for (r in 0 until rows) {
                Row(
                    Modifier.background(if (highlight(r)) Ui.rowHi else if (arena && r % 2 == 1) Ui.card2.copy(alpha = 0.48f) else Color.Transparent, if (arena) RoundedCornerShape(2.dp) else RoundedCornerShape(8.dp)).let { if (onRow != null) it.clickable { onRow(r) } else it }.padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    cols.forEachIndexed { ci, c -> Box(Modifier.width(fit.width(ci, c.width)).padding(horizontal = 4.dp), contentAlignment = if (c.alignEnd) Alignment.CenterEnd else Alignment.CenterStart) { Box(Modifier.fitReport(fit, ci)) { cell(r, ci) } } }
                }
                if (r < rows - 1) Box(Modifier.height(0.5.dp).width(fit.total(cols.map { it.width })).background(Ui.line.copy(alpha = 0.6f)))
            }
        }
    }
}

@Composable
fun Num(v: String, color: Color = Ui.text, bold: Boolean = false) = Text(v, color = color, fontSize = 13.sp, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal, maxLines = 1, softWrap = false)

/** A rounded chip: tappable when [onClick] is set. */
@Composable
fun Pill(text: String, color: Color = Ui.card2, fg: Color = Ui.text, onClick: (() -> Unit)? = null) {
    Text(
        text, color = if (color == Ui.accent && (fg == Color.White || fg == Ui.text)) Ui.onAccent else fg, fontSize = 12.sp, fontWeight = FontWeight.Medium,
        modifier = Modifier.padding(end = 6.dp, bottom = 6.dp).clip(if (arena) RoundedCornerShape(18.dp) else RoundedCornerShape(50)).background(color).let { if (onClick != null) it.clickable { onClick() } else it }.padding(horizontal = 12.dp, vertical = 6.dp),
    )
}

/** Where each tab of a sideways row lies, so that the row can show the chosen one. */
class TabStrip(val scroll: androidx.compose.foundation.ScrollState, n: Int) {
    private val from = IntArray(n); private val to = IntArray(n)
    fun place(i: Int) = Modifier.onPlaced { c -> if (i < from.size) { from[i] = c.positionInParent().x.toInt(); to[i] = from[i] + c.size.width } }
    /** Scrolls sideways only as far as it takes to show tab [i] whole. */
    suspend fun show(i: Int, margin: Int) {
        if (i !in from.indices || to[i] <= 0 || scroll.viewportSize <= 0) return
        if (from[i] - margin < scroll.value) scroll.scrollTo((from[i] - margin).coerceAtLeast(0))
        else if (to[i] + margin > scroll.value + scroll.viewportSize) scroll.scrollTo(to[i] + margin - scroll.viewportSize)
    }
}

/** A row of [n] tabs that shows its [selected] one when it appears and when the choice changes. */
@Composable
fun rememberTabStrip(n: Int, selected: Int): TabStrip {
    val scroll = rememberScrollState()
    val strip = remember(n) { TabStrip(scroll, n) }
    val margin = with(androidx.compose.ui.platform.LocalDensity.current) { 24.dp.roundToPx() }
    // After the first layout (the row knows its width then).
    androidx.compose.runtime.LaunchedEffect(selected, n, scroll.maxValue) { strip.show(selected, margin) }
    return strip
}

/** Segmented choice (screen tabs, filters): one row of chips that scrolls sideways when long. */
@Composable
fun Tabs(items: List<String>, selected: Int, modifier: Modifier = Modifier, onSelect: (Int) -> Unit) {
    if (arena) { ArenaTabs(items, selected, modifier, onSelect); return }
    // In a Row next to other things, pass Modifier.weight(1f): a full-width row of tabs leaves its neighbours no width
    // (a squeezed button then wraps letter by letter and opens a tall empty gap).
    val strip = rememberTabStrip(items.size, selected)
    Row(modifier.fillMaxWidth().horizontalScroll(strip.scroll).padding(horizontal = 12.dp, vertical = 5.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        items.forEachIndexed { i, s ->
            val on = i == selected
            Text(
                s, color = if (on) Color.White else Ui.muted, fontSize = 13.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium, maxLines = 1,
                modifier = Modifier.testTag("tab:$s").then(strip.place(i)).clip(RoundedCornerShape(50)).background(if (on) Ui.accent else Ui.card).border(1.dp, if (on) Ui.accent else Ui.line, RoundedCornerShape(50))
                    .clickable { onSelect(i) }.padding(horizontal = 14.dp, vertical = 7.dp),
            )
        }
    }
}

/**
 * A page's heavy table worked out off the main thread (history over every competition, every player's legacy): null
 * until the first result, then the latest one, kept on screen while a newer one is worked out. A read that meets the
 * simulation changing the world mid-way is tried again.
 */
@Composable
fun <T : Any> rememberOffMain(vararg keys: Any?, compute: () -> T): T? {
    val state = remember { mutableStateOf<T?>(null) }
    androidx.compose.runtime.LaunchedEffect(*keys) {
        val v = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            var out: T? = null
            for (attempt in 1..OFF_MAIN_TRIES) {
                out = try { compute() } catch (e: kotlinx.coroutines.CancellationException) { throw e
                } catch (e: ConcurrentModificationException) { null } catch (e: IndexOutOfBoundsException) { null } catch (e: NoSuchElementException) { null
                } catch (e: RuntimeException) { if (attempt == OFF_MAIN_TRIES) throw e; null } // (anything else that lasts is a fault of the table)
                if (out != null || attempt == OFF_MAIN_TRIES) break
                kotlinx.coroutines.delay(100L * attempt)
            }
            out
        }
        if (v != null) state.value = v
    }
    return state.value
}

private const val OFF_MAIN_TRIES = 6

/** "1 season", "2 seasons". */
fun count(n: Int, one: String, many: String = one + "s") = dev.uem.em.core.counted(n, one, many)

/** Settings instructions are ordinary text. An unrelated player may have a handle like “Save”. */
@Composable
internal fun Instructions(text: String, size: Int = 12) {
    Text(text, color = Ui.muted, fontSize = size.sp, lineHeight = (size + 5).sp)
}
