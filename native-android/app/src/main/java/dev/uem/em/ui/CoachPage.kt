package dev.uem.em.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.uem.em.core.Dates
import dev.uem.em.core.ordinal
import dev.uem.em.mgmt.Careers
import dev.uem.em.mgmt.ClubProjects
import dev.uem.em.mgmt.CoachBook
import dev.uem.em.mgmt.GameChanges
import dev.uem.em.mgmt.HistoryBook
import dev.uem.em.mgmt.Legacy
import dev.uem.em.mgmt.StaffYearly
import dev.uem.em.mgmt.Staffing
import dev.uem.em.model.Staff
import dev.uem.em.model.World
import dev.uem.em.titles.Catalogue
import kotlin.math.abs
import kotlin.math.roundToInt

/** The tabs of a coach's (or another staff member's) page, like a player's (the owner, 23 Dec 2026). */
internal object StaffTabs {
    const val OVERVIEW = "Overview"
    const val CAREER = "Career"
    const val RECORD = "Record"
    const val STYLE = "Style of play"
    const val RATINGS = "Ratings by year"
    const val HONOURS = "Honours"
    const val PLAYED = "Playing career"

    fun of(coach: Boolean, played: Boolean) = listOfNotNull(OVERVIEW, CAREER, RECORD.takeIf { coach }, STYLE.takeIf { coach }, RATINGS, HONOURS, PLAYED.takeIf { played })
}

private fun pct(t: CoachBook.Tally) = if (t.series == 0) "—" else "${t.rate.roundToInt()}%"
private fun wl(t: CoachBook.Tally) = "${t.w}–${t.l}"
private fun rateColor(v: Double) = if (v >= 55) Ui.win else if (v <= 45) Ui.loss else Ui.text
/** "2033", "2033–35 (3)": the seasons at a club. */
private fun span(seasons: Collection<Int>): String {
    val s = seasons.distinct().sorted()
    return if (s.isEmpty()) "—" else if (s.size == 1) "${s[0]}" else "${s.first()}–${"%02d".format(s.last() % 100)} (${s.size})"
}
/** "2 years 3 months", "5 weeks": how long a job lasted. */
internal fun stay(days: Int): String {
    val months = (days / 30.44).roundToInt()
    return when {
        days < 14 -> dev.uem.em.core.counted(maxOf(1, days), "day")
        months < 2 -> dev.uem.em.core.counted(days / 7, "week")
        months < 12 -> dev.uem.em.core.counted(months, "month")
        else -> dev.uem.em.core.counted(months / 12, "year") + (if (months % 12 > 0) " " + dev.uem.em.core.counted(months % 12, "month") else "")
    }
}

/** The real career of a staff member before the save: the jobs, and the years as a player. */
internal class PastLife(w: World, s: Staff) {
    private val all = if (s.real) Careers.of(s.titleId, s.handle.ifEmpty { s.name() }) else emptyList()
    val jobs = all.filter { it.isStaff }
    /** A former player of this world keeps their own records on their own page; these are for real coaches. */
    val playing = all.filter { !it.isStaff }
    /** Titles and finals as a player: those of the years the records have them playing. */
    val honours: List<HistoryBook.Past> = if (w.fictional || playing.isEmpty()) emptyList() else {
        fun year(v: String) = v.take(4).toIntOrNull()
        val from = playing.mapNotNull { year(it.from) }.minOrNull() ?: 0
        val to = playing.mapNotNull { year(it.to.ifEmpty { it.from }) }.maxOrNull() ?: 9999
        HistoryBook.legend(s.titleId, s.handle)?.honours.orEmpty().filter { it.year in from..to }
    }
    /** The coach's own honours at a club of the real career ("year|event|team|tier|prestige|won|head coach"). */
    private fun at(s: Staff, sp: Careers.Spell): List<List<String>> {
        val club = HistoryBook.norm(sp.team)
        val from = sp.from.take(4).toIntOrNull() ?: return emptyList()
        val to = sp.to.take(4).toIntOrNull() ?: 9999
        return s.past.map { it.split('|') }.filter { f -> (f[0].toIntOrNull() ?: 0) in from..to && HistoryBook.norm(Careers.called(s.titleId, f.getOrElse(2) { "" })) == club }
    }
    fun won(s: Staff, sp: Careers.Spell): List<String> = at(s, sp).filter { it.getOrNull(5) == "1" }.mapNotNull { f -> f.getOrElse(1) { "" }.takeUnless { HistoryBook.qualifier(it) } }

    /** A stay as head coach at last, some of whose events they had in another place on the bench: "Coaching staff, head coach in 2023 and 2026". Null: as the stay says. */
    fun role(s: Staff, sp: Careers.Spell): String? {
        if (sp.role != "head-coach") return null
        val (head, other) = at(s, sp).partition { it.getOrNull(6) == "1" }
        if (other.isEmpty()) return null
        val years = head.map { it[0] }.distinct().sorted()
        return "Coaching staff" + if (years.isEmpty()) "" else ", head coach in " + years.joinToString(", ").let { t -> if (years.size == 1) t else t.substringBeforeLast(", ") + " and " + years.last() }
    }
}

// ---------------------------------------------------------------------------------------------- career

@Composable
internal fun CoachCareer(vm: GameVm, w: World, s: Staff, past: PastLife, book: CoachBook?) {
    StaffYearsCard(vm, w, s)
    Card(if (past.jobs.isNotEmpty() || past.playing.isNotEmpty()) "Career in the save" else "Career") {
        if (s.spells.isEmpty()) Note(if (s.past.isNotEmpty() || past.jobs.isNotEmpty()) "No club in the save yet." else "No clubs yet.")
        for ((i, sp) in s.spells.withIndex().reversed()) Column(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
            TeamChip(w, sp.teamId, vm, 18.dp, bold = sp.to < 0)
            val end = if (sp.to < 0) w.day else sp.to
            Text(Staffing.roleLabel(sp.role, w.teams.getOrNull(sp.teamId)?.titleId ?: s.titleId, if (sp.role == "position-coach") s.spec else ""), color = Ui.text, fontSize = 12.sp)
            Text("${Dates.format(sp.from)} – ${if (sp.to < 0) "now" else Dates.format(sp.to)} · ${stay(end - sp.from)}", color = Ui.muted, fontSize = 11.sp)
            val t = book?.spells?.getOrNull(i)
            if (t != null && t.series > 0) Text("${wl(t)} in series · ${pct(t)} won", color = rateColor(t.rate), fontSize = 11.sp)
            if (sp.why.isNotEmpty()) Muted("Left: ${sp.why}", 11)
        }
    }
    if (past.jobs.isNotEmpty()) Card("Career before the save") {
        CareerSpells(vm, w, s.titleId, past.jobs, { past.role(s, it) }) { sp -> past.won(s, sp).let { if (it.isNotEmpty()) LinkedText("🏆 " + it.joinToString(", "), color = Ui.gold, size = 11.sp) } }
    }
    val pupils = steadyReport(vm, w, "pupils-${s.id}") { w.staff.filter { it.mentorId == s.id } }.orEmpty()
    if (s.mentorId >= 0 || pupils.isNotEmpty()) Card("Coaching tree") {
        w.staff.getOrNull(s.mentorId)?.let { mentor ->
            Muted("Learned from · " + ClubProjects.schools[ClubProjects.school(s)])
            StaffChip(mentor, vm)
        }
        if (pupils.isNotEmpty()) Muted("Coaches mentored")
        for (pupil in pupils) StaffChip(pupil, vm)
    }
}

// ---------------------------------------------------------------------------------------------- record

/** "1st of 10 · LCK S2", tappable; what became of an event. */
@Composable
private fun EventLine(w: World, ev: CoachBook.Event) {
    val c = w.comps[ev.comp]
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            CompLink(w, c.id, color = if (ev.title) Ui.gold else Ui.text, size = 13.sp, weight = if (ev.title) FontWeight.SemiBold else null, maxLines = 2)
            Row { TeamLink(w, ev.team, short = true, size = 11.sp, color = Ui.accent); Text(" · ${wl(ev.all)} in series", color = Ui.muted, fontSize = 11.sp) }
        }
        val place = when {
            !c.done -> "running"
            !ev.stayed -> "left before the end"
            ev.place < 0 -> "—"
            else -> ordinal(ev.place + 1) + (if (ev.of > 0) " of ${ev.of}" else "")
        }
        Text((if (ev.title) "🏆 " else "") + place, color = if (ev.title) Ui.gold else if (ev.final) Ui.text else Ui.muted, fontSize = 12.sp)
    }
}

/** A table of won and lost series by some name: kinds of event, series lengths. */
@Composable
private fun TallyTable(head: String, rows: List<Pair<String, CoachBook.Tally>>, width: Int = 150) =
    Table(listOf(Col(head, width.dp, false), Col("Series", 60.dp), Col("Won", 44.dp), Col("Games", 66.dp)), rows.size) { r, c ->
        val (label, t) = rows[r]
        when (c) { 0 -> Text(label, color = Ui.text, fontSize = 12.sp, maxLines = 1, softWrap = false); 1 -> Num(wl(t)); 2 -> Num(pct(t), rateColor(t.rate), bold = true); else -> Num("${t.gw}–${t.gl}") }
    }

@Composable
internal fun CoachRecord(vm: GameVm, w: World, s: Staff, book: CoachBook?, filter: @Composable () -> Unit) {
    val days = { a: Int, b: Int -> if (Dates.year(a) == Dates.year(b)) "${Dates.short(a)} – ${Dates.format(b)}" else "${Dates.format(a)} – ${Dates.format(b)}" }
    Card("Coaching record", right = filter) {
        if (book == null) { Note("Reading the results…"); return@Card }
        val t = book.total
        if (t.series == 0) { Note("No series in the save yet. Results are counted from the start of the save."); return@Card }
        KV("Series", "${wl(t)} · ${pct(t)} won", rateColor(t.rate))
        KV("Games", "${t.gw}–${t.gl} · ${t.gameRate.roundToInt()}% won")
        KV("Titles", "${book.titles}" + (if (book.finals > 0) " · ${dev.uem.em.core.counted(book.finals, "time", "times")} in the top two" else ""), if (book.titles > 0) Ui.gold else Ui.text)
        if (book.rated >= 5) {
            val d = book.ratedWon - book.expected
            KV("Against expectation", "${dev.uem.em.core.plusMinus(d)} series".replace('-', '−'), if (d >= 1) Ui.win else if (d <= -1) Ui.loss else Ui.text)
            KV("Against the odds", "${dev.uem.em.core.counted(book.upsets, "upset won", "upsets won")} · ${book.slips} lost as clear favourites")
        }
        if (book.deciders.series > 0) KV("Series that went the distance", "${wl(book.deciders)} · ${pct(book.deciders)} won")
        if (book.sweeps > 0) KV("Clean sweeps", "${book.sweeps}")
        book.bestRun?.takeIf { it.n > 1 }?.let { KV("Longest winning run", "${it.n} series\n${days(it.from, it.to)}", Ui.win) }
        book.worstRun?.takeIf { it.n > 1 }?.let { KV("Longest losing run", "${it.n} series\n${days(it.from, it.to)}", Ui.loss) }
        Note("Every series their teams played while they were on the staff, since the save began. Expectation: what the strength of the two teams said before each series.", 11)
    }
    if (book == null || book.total.series == 0) { if (book != null) National(w, book); return }
    Card("By season") {
        val rows = book.lines
        Table(listOf(Col("Season", 52.dp, false), Col("Club", 58.dp, false), Col("Won", 44.dp), Col("", 64.dp, false), Col("Series", 56.dp), Col("Games", 64.dp), Col("Titles", 42.dp), Col("Table", 46.dp), Col("Best result", 150.dp, false)), rows.size) { r, c ->
            val ln = rows[r]
            when (c) {
                0 -> Num("${ln.season}", bold = true)
                1 -> TeamLink(w, ln.team, short = true, size = 12.sp, color = Ui.accent)
                2 -> Num(pct(ln.all), rateColor(ln.all.rate), bold = true)
                3 -> Bar(ln.all.rate, color = rateColor(ln.all.rate).let { if (it == Ui.text) Ui.accent else it }, modifier = Modifier.width(56.dp))
                4 -> Num(wl(ln.all))
                5 -> Num("${ln.all.gw}–${ln.all.gl}")
                6 -> Num(if (ln.titles > 0) "${ln.titles}" else "—", if (ln.titles > 0) Ui.gold else Ui.muted, bold = ln.titles > 0)
                7 -> Num(if (ln.league > 0) ordinal(ln.league) else "—", if (ln.league > 0) Ui.text else Ui.muted)
                else -> ln.best?.let { ev -> Row {
                    Text(ordinal(ev.place + 1) + " ", color = if (ev.title) Ui.gold else Ui.muted, fontSize = 12.sp, maxLines = 1, softWrap = false)
                    CompLink(w, ev.comp, label = w.comps[ev.comp].short, color = if (ev.title) Ui.gold else Ui.text, size = 12.sp)
                } } ?: Muted("—", 11)
            }
        }
        Note("Table: the club's place in its league at the end of the season.", 11)
    }
    Card("By club") {
        val rows = book.clubs
        Table(listOf(Col("Club", 58.dp, false), Col("Seasons", 76.dp, false), Col("Won", 44.dp), Col("Series", 60.dp), Col("Games", 68.dp), Col("Titles", 42.dp), Col("Top two", 50.dp)), rows.size) { r, c ->
            val x = rows[r]
            when (c) {
                0 -> TeamLink(w, x.team, short = true, size = 12.sp, color = Ui.accent, weight = FontWeight.SemiBold)
                1 -> Text(span(x.seasons), color = Ui.muted, fontSize = 11.sp, maxLines = 1, softWrap = false)
                2 -> Num(pct(x.all), rateColor(x.all.rate), bold = true)
                3 -> Num(wl(x.all))
                4 -> Num("${x.all.gw}–${x.all.gl}")
                5 -> Num(if (x.titles > 0) "${x.titles}" else "—", if (x.titles > 0) Ui.gold else Ui.muted, bold = x.titles > 0)
                else -> Num(if (x.finals > 0) "${x.finals}" else "—")
            }
        }
    }
    Card("By kind of event") { TallyTable("Event", book.kinds, 156) }
    if (book.lengths.size > 1) Card("By series length") { TallyTable("Length", book.lengths, 90) }
    CoachEvents(w, book)
    if (book.foes.isNotEmpty()) Card("Opponents") {
        val often = book.foes.filter { it.second.series >= 5 }
        val best = often.maxWithOrNull(compareBy({ it.second.rate }, { it.second.series }))
        val worst = often.minWithOrNull(compareBy({ it.second.rate }, { -it.second.series }))
        if (best != null && worst != null && best.first != worst.first) {
            KV("Favourite opponent") { Row { TeamLink(w, best.first, short = true, color = Ui.accent, weight = FontWeight.SemiBold); Text(" ${wl(best.second)}", color = Ui.win, fontSize = 13.sp) } }
            KV("Hardest opponent") { Row { TeamLink(w, worst.first, short = true, color = Ui.accent, weight = FontWeight.SemiBold); Text(" ${wl(worst.second)}", color = Ui.loss, fontSize = 13.sp) } }
            Gap(4)
        }
        val rows = book.foes.take(10)
        Table(listOf(Col("Met most", 150.dp, false), Col("Series", 60.dp), Col("Won", 44.dp), Col("Games", 66.dp)), rows.size) { r, c ->
            val (id, t) = rows[r]
            when (c) { 0 -> TeamLink(w, id, size = 12.sp); 1 -> Num(wl(t)); 2 -> Num(pct(t), rateColor(t.rate), bold = true); else -> Num("${t.gw}–${t.gl}") }
        }
    }
    val rivals = book.rivals.filter { it.first in w.staff.indices }.take(10)
    if (rivals.isNotEmpty()) Card("Against other head coaches") {
        Table(listOf(Col("Coach", 150.dp, false), Col("Series", 60.dp), Col("Won", 44.dp), Col("Games", 66.dp)), rivals.size) { r, c ->
            val (id, t) = rivals[r]
            when (c) { 0 -> StaffChip(w.staff[id], vm); 1 -> Num(wl(t)); 2 -> Num(pct(t), rateColor(t.rate), bold = true); else -> Num("${t.gw}–${t.gl}") }
        }
    }
    National(w, book)
}

/** Every event of a season (newest first), with the place of their team. */
@Composable
private fun CoachEvents(w: World, book: CoachBook) {
    val seasons = remember(book) { book.events.map { it.season }.distinct().sortedDescending() }
    if (seasons.isEmpty()) return
    var si by rememberSaveable(book.head) { mutableIntStateOf(0) }
    val season = seasons[si.coerceIn(0, seasons.size - 1)]
    Card("Events", right = { if (seasons.size > 1) Select("", seasons.map { "$it" }, si.coerceIn(0, seasons.size - 1)) { si = it } else Muted("$season", 12) }) {
        for (ev in book.events) if (ev.season == season) EventLine(w, ev)
    }
}

@Composable
private fun National(w: World, book: CoachBook) {
    if (book.national.isEmpty()) return
    Card("With national teams") {
        val t = CoachBook.Tally(); for (ev in book.national) t.add(ev.all)
        KV("Series", "${wl(t)} · ${pct(t)} won", rateColor(t.rate))
        for (ev in book.national.take(20)) EventLine(w, ev)
    }
}

// ---------------------------------------------------------------------------------------------- style of play

private val SCHOOL_NOTE = listOf("Reads the game and its tactics: prepares plans and in-game calls.", "Wins drafts: reads patches and opponents.", "Makes players better: training and teaching first.", "Gets the most out of people: morale and discipline.")

@Composable
internal fun CoachStyle(vm: GameVm, w: World, s: Staff, book: CoachBook?, filter: @Composable () -> Unit) {
    val t = Catalogue.get(s.titleId)
    Card("Approach", right = filter) {
        val k = ClubProjects.school(s)
        KV("Coaching school", ClubProjects.schools[k])
        Muted(SCHOOL_NOTE.getOrElse(k) { "" }, 11)
        val team = w.teams.getOrNull(s.teamId)
        if (team != null && s.role == "head-coach" && team.style.isNotEmpty()) {
            KV("Game plan now", team.style.replaceFirstChar { it.uppercase() } + " · aggression ${team.aggression.roundToInt()}")
            val before = StaffYearly.rows(s).filter { it.style.isNotEmpty() }.takeLast(6).reversed()
            for (r in before) KV("${r.season}", r.style.replaceFirstChar { it.uppercase() } + " · aggression ${r.aggression}")
        }
        if (book == null) Note("Reading the results…")
        else {
            val says = book.traits.filter { abs(it.weight) >= 0.8 && it.says.isNotEmpty() }.sortedByDescending { abs(it.weight) }.take(5)
            if (says.isNotEmpty()) { Gap(6); Text("What stands out", color = Ui.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
            for (x in says) Text("• ${x.says}", color = Ui.text, fontSize = 12.sp, modifier = Modifier.padding(vertical = 2.dp))
            if (says.isEmpty()) Muted(if (book.measured < 5) "Their teams have not played enough games to measure a style." else "Their teams play much like the others at the same events.", 11)
        }
    }
    if (book == null) return
    if (book.traits.isNotEmpty()) Card("How their teams play") {
        val rows = book.traits
        Table(listOf(Col(if (t.isMoba) "Per game" else "Per map", 160.dp, false), Col("Theirs", 62.dp), Col("Others", 62.dp), Col("Difference", 70.dp)), rows.size) { r, c ->
            val x = rows[r]
            when (c) {
                0 -> Text(x.label, color = Ui.text, fontSize = 12.sp, maxLines = 1, softWrap = false)
                1 -> Num(x.own, bold = true)
                2 -> Num(x.field, Ui.muted)
                else -> Num(x.diff, when { abs(x.weight) < 0.35 || x.good == null -> Ui.muted; (x.weight > 0) == x.good -> Ui.win; else -> Ui.loss })
            }
        }
        Note("From ${dev.uem.em.core.counted(book.measured, if (t.isMoba) "game" else "map")} at events where they were on the staff for at least half of the team's series, beside the other teams of the same events.", 11)
    }
    if (book.shares.isNotEmpty()) Card("Where the damage comes from") {
        val rows = book.shares
        Table(listOf(Col("Position", 100.dp, false), Col("Theirs", 56.dp), Col("Others", 56.dp), Col("", 90.dp, false)), rows.size) { r, c ->
            val x = rows[r]
            when (c) {
                0 -> Text(t.role(x.role).name, color = Ui.text, fontSize = 12.sp, maxLines = 1, softWrap = false)
                1 -> Num("%.1f%%".format(x.own), if (x.own - x.field >= 1.5) Ui.win else Ui.text, bold = true)
                2 -> Num("%.1f%%".format(x.field), Ui.muted)
                else -> Bar(x.own, max = 45.0, modifier = Modifier.width(82.dp))
            }
        }
        Note("Each position's share of the team's damage, by the players' main positions now.", 11)
    }
    book.growth?.let { g ->
        Card("Player development") {
            KV("Their players, a season", dev.uem.em.core.plusMinus(g.own).replace('-', '−'), if (g.own > g.field) Ui.win else Ui.text)
            KV("Players of the same age", dev.uem.em.core.plusMinus(g.field).replace('-', '−'))
            Note("Change in ability from one season's end to the next, over ${dev.uem.em.core.counted(g.n, "player season")} at their clubs.", 11)
        }
    }
    SeasonDrafts(vm, w, s, book)
    if (book.players.isNotEmpty()) Card("Players they worked with") {
        val rows = book.players.take(12)
        Table(listOf(Col("Player", 120.dp, false), Col("Pos", 44.dp, false), Col("Games", 46.dp), Col("Won", 44.dp), Col("Rating", 48.dp), Col("MVP", 38.dp)), rows.size) { r, c ->
            val m = rows[r]; val p = w.players[m.id]
            when (c) {
                0 -> PlayerLink(w, m.id, size = 12.sp)
                1 -> Instructions(t.roles.firstOrNull { it.id == p.roles.firstOrNull() }?.short ?: "—", 11)
                2 -> Num("${m.gp}")
                3 -> Num("${(100.0 * m.w / maxOf(1, m.gp)).roundToInt()}%")
                4 -> Num("%.2f".format(m.r / maxOf(1, m.gp)), bold = true)
                else -> Num(if (m.m > 0) "${m.m}" else "—")
            }
        }
        if (book.players.size > rows.size) Muted("${book.players.size} players in all", 11)
    }
}

/** A season's drafts, maps, sides and game lengths, read from its box scores when the tab is open. */
@Composable
private fun SeasonDrafts(vm: GameVm, w: World, s: Staff, book: CoachBook) {
    val t = Catalogue.get(s.titleId)
    val seasons = remember(book) { book.seasons() }
    if (seasons.isEmpty()) return
    var si by rememberSaveable(s.id, book.head) { mutableIntStateOf(0) }
    val season = seasons[si.coerceIn(0, seasons.size - 1)]
    val d = steadyReport(vm, w, "drafts-${s.id}-$season-${book.head}") { book.detail(w, season) }
    Card(if (t.characters.isNotEmpty()) "Drafts and games" else "Maps and games", right = { if (seasons.size > 1) Select("", seasons.map { "$it" }, si.coerceIn(0, seasons.size - 1)) { si = it } else Muted("$season", 12) }) {
        if (d == null) { Note("Reading the box scores…"); return@Card }
        if (d.read == 0) { Note("No box scores kept for this season. Check box-score retention in Settings."); return@Card }
        Muted("${d.games} ${if (t.isMoba) "games" else "maps"} from ${d.read} of ${dev.uem.em.core.counted(d.of, "series", "series")} · ${dev.uem.em.core.counted(d.used, "player")} used", 11)
        if (t.isMoba && d.winLen > 0) KV("Average win", clock(d.winLen))
        if (t.isMoba && d.lossLen > 0) KV("Average defeat", clock(d.lossLen))
        if (t.isMoba && d.quickest > 0) KV("Quickest win", clock(d.quickest))
        val sides = if (t.id == "dota2") "Radiant" to "Dire" else if (t.isMoba) "Blue side" to "Red side" else "Attack first" to "Defence first"
        for ((label, x) in listOf(sides.first to d.first, sides.second to d.second)) if (x.series > 0) KV(label, "${wl(x)} · ${pct(x)} won")
        if (t.maps.size > 1 && d.maps.isNotEmpty()) {
            Gap(6)
            Table(listOf(Col("Map", 120.dp, false), Col("Won–lost", 66.dp), Col("Won", 44.dp)), d.maps.size) { r, c ->
                val (id, x) = d.maps[r]
                when (c) { 0 -> Text(t.mapName(id), color = Ui.text, fontSize = 12.sp, maxLines = 1, softWrap = false); 1 -> Num(wl(x)); else -> Num(pct(x), rateColor(x.rate), bold = true) }
            }
        }
        if (d.heroes.isNotEmpty()) {
            Gap(6)
            val rows = d.heroes.take(12)
            Table(listOf(Col("Most picked", 140.dp, false), Col("Pos", 44.dp, false), Col("Games", 46.dp), Col("Won", 44.dp)), rows.size) { r, c ->
                val h = rows[r]; val name = t.charIndex[h.id]?.name ?: h.id
                when (c) {
                    0 -> Row(verticalAlignment = Alignment.CenterVertically) { CharPic(h.id, name, 20.dp, true); HGap(6); Text(name, color = Ui.text, fontSize = 12.sp, maxLines = 1, softWrap = false) }
                    1 -> Instructions(h.roles.maxByOrNull { it.value }?.key?.let { id -> t.roles.firstOrNull { it.id == id }?.short } ?: "—", 11)
                    2 -> Num("${h.gp}")
                    else -> Num("${(100.0 * h.w / maxOf(1, h.gp)).roundToInt()}%", rateColor(100.0 * h.w / maxOf(1, h.gp)), bold = true)
                }
            }
            if (d.bans.isNotEmpty()) { Gap(4); Instructions("Banned most: " + d.bans.take(6).joinToString(", ") { (id, n) -> "${t.charIndex[id]?.name ?: id} $n" }, 11) }
        }
    }
}

// ---------------------------------------------------------------------------------------------- ratings by year

/** Ability, reputation and attributes at the end of every season, with this season's values on top and the changes. */
@Composable
internal fun StaffRatings(w: World, s: Staff) {
    class R(val season: Int, val ability: Int, val rep: Int, val role: String, val attrs: IntArray, val now: Boolean, val about: Boolean = false)
    val n = Staffing.ATTRS.size
    val rows = listOf(R(w.season, s.quality.roundToInt(), s.rep.roundToInt(), s.role, IntArray(n) { Staffing.attr(s, it).roundToInt() }, true)) +
        remember(s.id, s.yearly.size) { StaffYearly.rows(s) }.filter { it.season < w.season || s.retired }.map { R(it.season, it.ability, it.rep, it.role, it.attrs, false) }.sortedByDescending { it.season } +
        remember(s.id, s.yearly.size, w.season) { StaffYearly.before(w, s).asReversed() }.map { R(it.season, it.ability, it.rep, it.role, it.attrs, false, about = true) }
    val shown = if (s.retired && rows.size > 1) rows.drop(1) else rows
    Card("Ratings by year") {
        Muted("End-of-season ratings (this season: now). The small numbers are the change from the year before." +
            (if (shown.any { it.about }) " ≈: not recorded at the time but worked out from the later ratings, by how staff grow with age and by their titles, coach awards and sackings." else "") +
            (if (shown.none { !it.now }) " The first full row is added when this season ends." else ""), 11)
        Gap(4)
        Table(listOf(Col("Season", 72.dp, false), Col("Age", 34.dp), Col("Club", 58.dp, false), Col("Role", 96.dp, false), Col("Ability", 54.dp), Col("Reputation", 74.dp)) + Staffing.ATTRS.map { Col(it, 74.dp) }, shown.size, highlight = { shown[it].now }) { r, c ->
            val row = shown[r]; val prev = shown.getOrNull(r + 1)?.takeIf { !it.about }
            @Composable fun cell(v: Int, before: Int?) {
                val d = if (before != null) v - before else 0
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(if (row.about) "≈ $v" else "$v", color = Rate.color(v.toDouble()), fontSize = 12.sp, fontWeight = if (row.about) FontWeight.Normal else FontWeight.SemiBold, maxLines = 1, softWrap = false)
                    if (d != 0) Text(if (d > 0) " +$d" else " −${-d}", color = if (d > 0) Ui.win else Ui.loss, fontSize = 10.sp, maxLines = 1, softWrap = false)
                }
            }
            when (c) {
                0 -> Text(if (row.now) "${row.season} (now)" else "${row.season}", color = Ui.text, fontSize = 12.sp, maxLines = 1, softWrap = false)
                1 -> Num("${Dates.ageAt(s.birth, if (row.now) w.day else Dates.day(row.season, 11, 21))}")
                2 -> {
                    val day = if (row.now) w.day else Dates.day(row.season, 11, 21)
                    val club = s.spells.lastOrNull { it.from <= day && (it.to < 0 || it.to >= day) }?.teamId ?: -1
                    if (club >= 0) TeamLink(w, club, short = true, size = 12.sp, color = Ui.accent) else Muted("—", 11)
                }
                3 -> Text(Staffing.roleLabel(row.role, s.titleId), color = Ui.muted, fontSize = 11.sp, maxLines = 1, softWrap = false)
                4 -> cell(row.ability, prev?.ability?.takeIf { prev.role == row.role })
                5 -> cell(row.rep, prev?.rep)
                else -> cell(row.attrs[c - 6], prev?.attrs?.getOrNull(c - 6))
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------- honours

@Composable
internal fun StaffHonours(vm: GameVm, w: World, s: Staff, hs: List<Legacy.Honour>?, lg: Legacy.Score?) {
    if (CoachBook.coached(s)) ReputationCard(vm, w, coach = s.id)
    Card("Honours") {
        if (hs == null || lg == null) { Note("Reading the results…"); return@Card }
        if (hs.isEmpty()) Note("No titles yet.")
        var all by rememberSaveable(s.id) { mutableIntStateOf(40) }
        for (h in hs.take(all)) Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(if (h.trophy) "🏆" else if (h.label.contains("runner-up")) "🥈" else "🎖", fontSize = 13.sp, modifier = Modifier.width(24.dp))
            Text("${h.year}", color = Ui.muted, fontSize = 12.sp, modifier = Modifier.width(40.dp))
            Column(Modifier.weight(1f)) {
                val color = if (h.trophy) Ui.gold else Ui.text
                if (h.compId >= 0) CompLink(w, h.compId, label = h.label, color = color, size = 12.sp, maxLines = 2) else LinkedText(h.label, color = color, size = 12.sp)
                if (h.teamId in w.teams.indices) TeamLink(w, h.teamId, size = 11.sp, color = LINK_COLOR) else if (h.team.isNotEmpty()) RecordedClub(w, h.titleId, h.team)
            }
        }
        if (hs.size > all) CardLink("Show all ${hs.size}") { all = hs.size }
        Gap(4)
        KV("Legacy", "%.1f (honours %.1f%s · years %.1f · peak %.1f)".format(lg.total, lg.achievements, if (lg.pastPts > 0) ", %.1f of it from before the save".format(lg.pastPts) else "", lg.longevity, lg.peak))
        if (s.past.isNotEmpty()) Muted("Titles before the save: " + if (s.realSrc == "compiled") "compiled from public records." else "Leaguepedia tournament rosters.", 10)
        // (Not a link to someone else of that name.)
        if (s.nameGen) Text("Real name not in the data: ${s.fullName()} is a name made by the game.", color = Ui.muted, fontSize = 10.sp)
    }
}

// ---------------------------------------------------------------------------------------------- playing career

/** A former player's years as a player: this world's records when they played in it, and the real career before the save. */
@Composable
internal fun PlayingCareer(vm: GameVm, w: World, s: Staff, past: PastLife) {
    val p = w.players.getOrNull(s.playerId)
    if (p != null) {
        val t = Catalogue.get(p.titleId)
        val club = remember(p.id, p.stats.size) { p.stats.filter { w.teams.getOrNull(it.teamId)?.nationalOf?.isEmpty() == true } }
        val honours = steadyReport(vm, w, "played-${p.id}") { Legacy.honours(w, p) }
        Card("As a player") {
            KV("Player page") { PlayerLink(w, p.id, color = Ui.accent, weight = FontWeight.SemiBold) }
            KV("Position", p.roles.take(2).joinToString(" / ") { t.role(it).name })
            val seasons = p.stats.filter { it.gp > 0 }.map { it.season }.distinct().sorted()
            if (seasons.isNotEmpty()) KV("Seasons in the save", span(seasons))
            if (p.retired && p.retiredSeason > 0) KV("Retired", "${p.retiredSeason}")
            val gp = p.stats.sumOf { it.gp }; val won = p.stats.sumOf { it.w }
            if (gp > 0) {
                KV("Games", "$won–${gp - won} · ${(100.0 * won / gp).roundToInt()}% won")
                // The table by team below lists the clubs only.
                val natGp = gp - club.sumOf { it.gp }; val natWon = won - club.sumOf { it.w }
                if (natGp > 0) KV("of them for the national team", "$natWon–${natGp - natWon}")
                KV("Average rating", "%.2f".format(p.stats.sumOf { it.ratingSum } / gp))
                KV("Series MVPs", "${p.stats.sumOf { it.mvps }}")
            }
            val peak = maxOf(p.ca, p.caHistory.maxOrNull()?.toDouble() ?: 0.0)
            KV("Best ability") { Ovr(peak) }
            KV("Titles as a player", if (honours == null) "…" else "${honours.count { it.trophy }}", Ui.gold)
        }
        val before = remember(p.id) { if (p.real) Careers.of(GameChanges.home(p), p.handle).filter { !it.isStaff } else emptyList() }
        if (before.isNotEmpty()) Card("Clubs before the save") { CareerSpells(vm, w, p.titleId, before) }
        for ((title, lines) in club.groupBy { it.titleId }) StatsByTeam(vm, w, Catalogue.get(title), lines)
        PlayerYearly(vm, w, p, 100)
        if (!honours.isNullOrEmpty()) Card("Honours as a player") {
            var all by rememberSaveable(s.id) { mutableIntStateOf(30) }
            for (h in honours.take(all)) Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("${h.year}", color = Ui.muted, fontSize = 12.sp, modifier = Modifier.width(44.dp))
                Column(Modifier.weight(1f)) {
                    val color = if (h.trophy) Ui.gold else Ui.text
                    if (h.compId >= 0) CompLink(w, h.compId, label = h.label, color = color, size = 12.sp, maxLines = 2) else LinkedText(h.label, color = color, size = 12.sp)
                    if (h.teamId in w.teams.indices) TeamLink(w, h.teamId, size = 11.sp, color = LINK_COLOR) else if (h.team.isNotEmpty()) RecordedClub(w, h.titleId, h.team)
                }
            }
            if (honours.size > all) CardLink("Show all ${honours.size}") { all = honours.size }
        }
        return
    }
    if (past.playing.isNotEmpty()) Card("As a player") {
        Muted("They played professionally before they coached.", 11)
        Gap(4)
        CareerSpells(vm, w, s.titleId, past.playing)
    }
    if (past.honours.isNotEmpty()) Card("Honours as a player") {
        for (h in past.honours.take(40)) Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("${h.year}", color = Ui.muted, fontSize = 12.sp, modifier = Modifier.width(44.dp))
            Column(Modifier.weight(1f)) {
                LinkedText(h.label, color = if (h.trophy) Ui.gold else Ui.text, size = 12.sp)
                if (h.team.isNotEmpty()) RecordedClub(w, s.titleId, h.team)
            }
        }
    }
}
