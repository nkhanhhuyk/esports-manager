package dev.uem.em.mgmt

import dev.uem.em.game.BoxStore
import dev.uem.em.model.GameRecord
import dev.uem.em.model.Team
import dev.uem.em.model.World
import dev.uem.em.sim.Lineups
import dev.uem.em.sim.Patch
import dev.uem.em.titles.Catalogue
import dev.uem.em.titles.TitleDef
import kotlin.math.abs
import kotlin.math.exp

/**
 * Scrims versus stage (idea NF129, approved 25 Dec 2026): what a team did with a pick, a map or a strategy in practice beside
 * what it did with it in official games, on the current patch (or the last few), with how many games there were and how strong the
 * opponents are. A pick that wins in scrims and has hardly been shown can be rehearsed in the next practice block.
 */
object StageCheck {
    const val PICK = "pick"; const val MAP = "map"; const val STYLE = "style"

    /** Games with an option. [level]: how strong the opponents' lineups are on average (as they stand today; 0: no games). */
    class Side { var games = 0; var wins = 0; internal var sum = 0.0
        val level: Double get() = if (games == 0) 0.0 else sum / games
        internal fun add(won: Boolean, level: Double) { games++; if (won) wins++; sum += level } }
    /** One option. [slots]: the positions that played it, the most frequent first (picks only). */
    class Row(val kind: String, val key: String, val scrims: Side, val stage: Side, val slots: List<Int>) { val games: Int get() = scrims.games + stage.games }
    /** An option worth rehearsing: with whom and when. */
    class Offer(val row: Row, val day: Int, val partner: Int)
    /**
     * [since]: the patch's day; [unread]: official series whose box score is gone; [cut]: the scrim log no longer goes back to the
     * patch's first day; [untold]: official games from before strategies were written down.
     */
    class View(val since: Int, val version: String, val rows: List<Row>, val blocks: Int, val series: Int, val unread: Int, val cut: Boolean, val untold: Int, val offer: Offer?)

    /** Both sides' strategies of a game in one number (0: unknown), as [GameRecord.tactics] keeps them. */
    fun code(t: TitleDef, a: String, b: String): Int = (t.styles.indexOf(a) + 1) * 32 + t.styles.indexOf(b) + 1
    fun style(t: TitleDef, g: GameRecord, side: Int): String? = t.styles.getOrNull((if (side == 0) g.tactics / 32 else g.tactics % 32) - 1)

    /** [patches]: how many patches back it goes; 1: the current one only. */
    fun read(w: World, team: Team, patches: Int = 1): View {
        val t = Catalogue.get(team.titleId)
        val patch = w.patches.lastOrNull { it.titleId == t.id }; val since = w.patches.filter { it.titleId == t.id }.let { it.getOrNull(it.size - patches)?.day ?: 0 }
        class Acc(val scrims: Side = Side(), val stage: Side = Side(), val slots: HashMap<Int, Int> = HashMap())
        val all = LinkedHashMap<Pair<String, String>, Acc>()
        val level = HashMap<Int, Double>(); fun level(id: Int) = level.getOrPut(id) { w.teams.getOrNull(id)?.let { Lineups.strength(w, it) } ?: 0.0 }
        fun note(kind: String, key: String, stage: Boolean, won: Boolean, opp: Int, slot: Int = -1) {
            if (key.isBlank()) return
            val a = all.getOrPut(kind to key) { Acc() }; (if (stage) a.stage else a.scrims).add(won, level(opp)); if (slot >= 0) a.slots.merge(slot, 1, Int::plus)
        }
        val blocks = team.scrimLog.filter { it.day >= since }
        for (b in blocks) for (g in 0 until b.won + b.lost) {
            val won = b.results.getOrNull(g)?.let { it == 'W' } ?: continue
            if (t.characters.isNotEmpty()) b.picks.getOrNull(g)?.split(',')?.forEachIndexed { i, c -> note(PICK, c, false, won, b.opp, i) }
            b.maps.getOrNull(g)?.let { note(MAP, it, false, won, b.opp) }
            if (b.styles.size > g) note(STYLE, b.styles[g].ifEmpty { team.style }, false, won, b.opp)
        }
        var series = 0; var unread = 0; var untold = 0
        for (c in w.comps) {
            if (c.titleId != t.id || c.season < w.season - 1 || team.id !in c.teamIds) continue
            for (st in c.stages) for (id in st.fixtureIds) {
                val f = w.fixtures[id]
                if (!f.done || f.day < since || (f.a != team.id && f.b != team.id)) continue
                val rec = BoxStore.get(w, id); if (rec == null) { unread++; continue }
                series++
                val side = if (f.a == team.id) 0 else 1; val opp = if (side == 0) f.b else f.a
                for (g in rec.games) {
                    if (g.lines.isEmpty()) continue
                    val won = g.winner == side
                    if (t.characters.isNotEmpty()) for (l in g.lines) if (l.team == side) note(PICK, l.charId, true, won, opp, t.lineup.indexOf(l.roleId))
                    if (!t.isMoba) note(MAP, g.mapId, true, won, opp)
                    val s = style(t, g, side); if (s == null) untold++ else note(STYLE, s, true, won, opp)
                }
            }
        }
        val rows = all.entries.map { (k, a) -> Row(k.first, k.second, a.scrims, a.stage, a.slots.entries.sortedByDescending { it.value }.map { it.key }) }
            .sortedWith(compareByDescending<Row> { it.scrims.games > 0 && it.stage.games > 0 }.thenByDescending { it.games }.thenBy { it.key })
        return View(since, patch?.version ?: "", rows, blocks.size, series, unread, team.scrimLog.size >= Scrims.KEEP_OWN && team.scrimLog.first().day > since, untold, offer(w, t, team, rows))
    }

    /** Official games from which an option has been shown often enough. */
    private const val SHOWN = 3

    /**
     * How promising an option is: more wins in scrims than a team of this strength wins against such opponents, and hardly
     * shown on stage. Null: too few scrims, or shown already.
     */
    internal fun promise(own: Double, width: Double, r: Row): Double? {
        val least = if (r.kind == PICK) 3 else 4
        if (r.scrims.games < least || r.stage.games > SHOWN) return null
        val usual = 1 / (1 + exp(-(own - r.scrims.level) / width))
        val n = r.scrims.games.toDouble()
        // (A few games say little: the more there are, the more their result counts.)
        return (r.scrims.wins / n - usual) * n / (n + 4) - r.stage.games * 0.02
    }

    private fun offer(w: World, t: TitleDef, team: Team, rows: List<Row>): Offer? {
        if (!w.isUserTeam(team.id) || team.nationalOf.isNotEmpty()) return null
        val day = Practice.dates(w).firstOrNull { d -> team.practice.none { it.day == d } } ?: return null
        val own = Lineups.strength(w, team); val patch = Patch.of(w, t)
        val row = rows.filter { r -> !Practice.booked(team, r.kind, r.key) && (r.kind != MAP || t.maps.any { it.id == r.key }) && (r.kind != STYLE || r.key != team.style) }
            .mapNotNull { r -> promise(own, Scrims.width(t), r)?.let { v -> r to v + (if (r.kind == STYLE) ((patch.styles[r.key] ?: 1.0) - 1) * 0.3 else 0.0) } }.maxByOrNull { it.second }?.takeIf { it.second > 0.05 }?.first ?: return null
        // A club of about the same strength that has the day free: not one it has just practised with, nor one it plays soon.
        val met = team.scrimLog.takeLast(6).map { it.opp }.toSet()
        val soon = (w.day..w.day + 14).flatMap { d -> w.schedule[d].orEmpty() }.map { w.fixtures[it] }.filter { it.a == team.id || it.b == team.id }.map { if (it.a == team.id) it.b else it.a }.toSet()
        val partner = w.teams.filter { Practice.partner(team, it) && it.id !in soon && it.practice.none { p -> p.day == day } && it.roster.size >= t.teamSize }
            .minByOrNull { abs(Lineups.strength(w, it) - own) + (if (it.id in met) 6 else 0) + (if (Scrims.server(it) != Scrims.server(team)) 8 else 0) } ?: return null
        return Offer(row, day, partner.id)
    }

    /** What an option is called: a character, a map or a strategy. */
    fun name(t: TitleDef, kind: String, key: String): String = when (kind) { PICK -> t.charIndex[key]?.name ?: key; MAP -> t.mapName(key); else -> key.ifBlank { "balanced" } }
}
