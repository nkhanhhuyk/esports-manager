package dev.uem.em.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.uem.em.core.Dates
import dev.uem.em.faces.FaceConfig
import dev.uem.em.faces.FaceGen
import dev.uem.em.mgmt.Careers
import dev.uem.em.mgmt.HistoryBook
import dev.uem.em.model.Player
import dev.uem.em.model.Staff
import dev.uem.em.model.World
import dev.uem.em.model.firstSeason
import dev.uem.em.model.forEachHead

/**
 * Faces through the years (17 Dec 2026): a person's drawn face at each season of their career: their own face at that
 * age (faces change with age, FaceGen.person), in the shirt and colours of that season's club. Shown on player and staff
 * pages, and the Hall of Fame shows each player at their peak. Only for people whose picture is a drawn face (no photo,
 * or "Faces for all" in Settings): real photos stay. Nothing is saved: the seasons come from the career (moves, games
 * played, staff jobs and, for real people, the career before the save) as the face of today comes from the age.
 */
object FaceYears {
    /** A season of a life: the year, the age at its end, the club (-1: none) or the name of a club the world has no team for. */
    class Then(val season: Int, val age: Int, val teamId: Int, val teamName: String, val face: FaceConfig, val now: Boolean = false)

    /** The most seasons shown (the latest ones). */
    const val MAX = 30

    /** Moves that leave a player without a club. */
    private val LEAVES = setOf("released", "contract ended", "amateur", "retired")
    /** Entries that are not moves (a trial at another club). A "pre-contract" entry is the move itself, at the season's end. */
    private val SKIP = setOf("trial")

    /** Whether a player's picture is a drawn face: no photo ("Photos, else faces") or faces for everyone. */
    fun drawn(p: Player) = when (FaceArt.mode) { "cartoon" -> true; "auto" -> Pics.player(p) == null; else -> false }

    /** A staff member's picture is their face unless they are a former player with a photo (in photo mode). */
    fun drawn(w: World, s: Staff): Boolean {
        val former = if (s.playerId >= 0) w.players.getOrNull(s.playerId) else null
        return !(FaceArt.mode == "auto" && former != null && Pics.player(former) != null)
    }

    private fun isClub(w: World, teamId: Int) = w.teams.getOrNull(teamId)?.nationalOf?.isEmpty() == true

    /** Where a player's moves left them at the end of a season (-1: no club). */
    fun careerClub(p: Player, season: Int): Int {
        var cur = -1
        // Oldest first; entries of one season keep the order they happened in.
        for (e in p.career.sortedBy { it.season }) {
            if (e.season > season) break
            when {
                e.type in SKIP -> {}
                e.type in LEAVES || e.teamId < 0 -> cur = -1
                else -> cur = e.teamId
            }
        }
        return cur
    }

    /**
     * The club a player played for in a season: the club with the most games that season (not a national team), else
     * the club their moves left them at; this season, the club they are at now.
     */
    fun clubIn(w: World, p: Player, season: Int): Int {
        if (season >= w.season && !p.retired) return p.teamId
        var best = -1; var bestGp = 0; var any = -1
        p.stats.forEachHead { s, _, tid, gp ->
            if (s == season && isClub(w, tid)) { if (any < 0) any = tid; if (gp > bestGp) { bestGp = gp; best = tid } }
        }
        if (best >= 0) return best
        return careerClub(p, season).takeIf { it >= 0 } ?: any
    }

    /** A real person's club in a year before the save, from their real career: the team, or its name if the world has none. */
    private fun realClub(w: World, titleId: String, spells: List<Careers.Spell>, year: Int, saveStart: Int): Pair<Int, String>? {
        fun y(s: String) = s.take(4).toIntOrNull()
        val on = spells.filter { sp -> val a = y(sp.from) ?: return@filter false; val b = y(sp.to) ?: (saveStart - 1); year in a..b }
        if (on.isEmpty()) return null
        // A move in the year: the club joined by mid-year, else the first one.
        val sp = on.lastOrNull { it.from.take(7) <= "%04d-07".format(year) } ?: on.first()
        val n = HistoryBook.norm(sp.team)
        val team = w.teams.firstOrNull { it.titleId == titleId && (HistoryBook.norm(it.name) == n || HistoryBook.norm(it.short) == n) }
        return if (team != null) team.id to "" else -1 to sp.team
    }

    private fun firstYear(spells: List<Careers.Spell>) = spells.mapNotNull { it.from.take(4).toIntOrNull() }.minOrNull()

    private fun saveStart(w: World, p: Player?) = if (w.firstSeason > 0) w.firstSeason else (p?.stats?.firstSeason() ?: w.season)

    /** The day a season's face is drawn at: its end (30 November), or today for this season and one not over yet. */
    private fun seasonEnd(w: World, season: Int) = if (season >= w.season) w.day else minOf(Dates.day(season, 11, 30), w.day)

    private fun face(id: FaceGen.Identity, edited: FaceConfig?, age: Int, w: World, teamId: Int): FaceConfig {
        val org = w.teams.getOrNull(teamId)?.let { w.orgs.getOrNull(it.orgId) }
        return edited?.let { FaceArt.dress(it, org) } ?: FaceGen.person(id, age, TeamColors.of(org), FaceArt.jersey(org))
    }

    /**
     * A life season by season, oldest first, from [first] to [last] (at most [MAX], the latest): the age at each
     * season's end (today for this season), the club [club] gives and the face then.
     */
    private fun life(w: World, birth: Int, id: FaceGen.Identity, edited: FaceConfig?, first: Int, last: Int, club: (Int) -> Pair<Int, String>): List<Then> {
        val from = maxOf(first, last - MAX + 1, Dates.year(birth) + 12)
        val out = ArrayList<Then>()
        for (s in from..last) {
            val now = s == w.season
            val age = Dates.ageAt(birth, seasonEnd(w, s))
            val (tid, name) = club(s)
            out.add(Then(s, age, tid, name, face(id, edited, age, w, tid), now))
        }
        return out
    }

    /** The club and name of a player's season: the real career before the save, the save's records after. */
    private fun playerClub(w: World, p: Player, spells: List<Careers.Spell>, start: Int): (Int) -> Pair<Int, String> = { s ->
        (if (s < start) realClub(w, dev.uem.em.mgmt.GameChanges.home(p), spells, s, start) else null) ?: (clubIn(w, p, s) to "")
    }

    private fun spellsOf(p: Player) = if (p.real) Careers.of(dev.uem.em.mgmt.GameChanges.home(p), p.handle).filter { !it.isStaff } else emptyList()

    private fun firstOf(w: World, p: Player, spells: List<Careers.Spell>, last: Int): Int {
        var first = last
        p.career.minOfOrNull { it.season }?.let { first = minOf(first, it) }
        p.stats.firstSeason()?.let { first = minOf(first, it) }
        firstYear(spells)?.let { first = minOf(first, it) }
        return first
    }

    /**
     * A player's seasons, oldest first: the real career before the save, then every season in it; a retired player's
     * last playing season, then today's face.
     */
    fun player(w: World, p: Player): List<Then> {
        val id = FaceArt.identity(p)
        val edited = FaceArt.edited(w, FaceArt.playerKey(p))
        val last = if (p.retired) p.retiredSeason.coerceIn(1, w.season) else w.season
        val spells = spellsOf(p)
        val start = saveStart(w, p)
        val out = life(w, p.birth, id, edited, firstOf(w, p, spells, last), last, playerClub(w, p, spells, start)).toMutableList()
        if (p.retired && w.season > last) out.add(Then(w.season, Dates.ageAt(p.birth, w.day), -1, "", FaceArt.player(w, p), now = true))
        return out
    }

    /**
     * A staff member's seasons, oldest first: a former player's playing seasons, then the jobs (the club of the job
     * held at mid-season), and for real people the career before the save.
     */
    fun staff(w: World, s: Staff): List<Then> {
        val former = if (s.playerId >= 0) w.players.getOrNull(s.playerId) else null
        val id = if (former != null) FaceArt.identity(former) else FaceArt.identity(s)
        val edited = FaceArt.edited(w, FaceArt.staffKey(s)) ?: former?.let { FaceArt.edited(w, FaceArt.playerKey(it)) }
        val last = if (s.retired && s.retiredSeason > 0) s.retiredSeason.coerceAtMost(w.season) else w.season
        val real = if (s.real) Careers.of(s.titleId, s.handle.ifEmpty { s.name() }) else emptyList()
        val start = saveStart(w, former)
        val playing = former?.let { spellsOf(it) } ?: emptyList()
        fun job(y: Int): Int {
            val mid = Dates.day(y, 6, 30)
            val end = Dates.day(y, 11, 30)
            // The job held at mid-season, else the last one held during the season (January to November).
            s.spells.lastOrNull { it.from <= mid && (it.to < 0 || it.to >= mid) }?.let { return it.teamId }
            return s.spells.lastOrNull { it.from <= end && (it.to < 0 || it.to >= Dates.day(y, 1, 1)) }?.teamId ?: -1
        }
        var first = last
        s.spells.minOfOrNull { Dates.year(it.from) }?.let { first = minOf(first, it) }
        firstYear(real)?.let { first = minOf(first, it) }
        if (former != null) first = minOf(first, firstOf(w, former, playing, last))
        val club: (Int) -> Pair<Int, String> = { y ->
            val j = job(y)
            when {
                j >= 0 -> j to ""
                y < start -> realClub(w, s.titleId, real, y, start) ?: former?.let { playerClub(w, it, playing, start)(y) } ?: (-1 to "")
                former != null && (!former.retired || y <= former.retiredSeason) -> playerClub(w, former, playing, start)(y)
                else -> -1 to ""
            }
        }
        val out = life(w, s.birth, id, edited, first, last, club).toMutableList()
        if (s.retired && w.season > last) out.add(Then(w.season, Dates.ageAt(s.birth, w.day), -1, "", FaceArt.staff(w, s), now = true))
        return out
    }

    /**
     * The season of a player's peak: their highest ability on a club roster in any season (mgmt.Peaks), else their best
     * end-of-season rating; this season if they are better now.
     */
    fun peakSeason(w: World, p: Player): Int {
        var best = -1; var bestCa = -1
        var i = 0
        while (i + 1 < p.peaks.size) {
            val ca = p.peaks[i + 1].toInt()
            if (ca > bestCa) { bestCa = ca; best = 2000 + p.peaks[i] }
            i += 2
        }
        if (best > 0) return best
        // One rating at the end of every season played (the last one: the season before this one, or before retiring).
        val end = (if (p.retired) p.retiredSeason else w.season) - 1
        val k = p.caHistory.indices.maxByOrNull { p.caHistory[it] }
        if (k == null || (!p.retired && p.ca >= p.caHistory[k])) return if (p.retired) p.retiredSeason else w.season
        return end - (p.caHistory.size - 1 - k)
    }

    /** A coach's face in their last job: their age when it ended (today while in it), in that club's colours. */
    fun lastJobFace(w: World, s: Staff): FaceConfig {
        val sp = s.spells.lastOrNull() ?: return FaceArt.staff(w, s)
        val former = if (s.playerId >= 0) w.players.getOrNull(s.playerId) else null
        val id = if (former != null) FaceArt.identity(former) else FaceArt.identity(s)
        val edited = FaceArt.edited(w, FaceArt.staffKey(s)) ?: former?.let { FaceArt.edited(w, FaceArt.playerKey(it)) }
        return face(id, edited, Dates.ageAt(s.birth, if (sp.to < 0) w.day else sp.to), w, sp.teamId)
    }

    /** A player's face at their peak: their age then, in that season's club colours. */
    fun peakFace(w: World, p: Player): FaceConfig {
        val season = peakSeason(w, p)
        if (season >= w.season && !p.retired) return FaceArt.player(w, p)
        val spells = spellsOf(p)
        val start = saveStart(w, p)
        val age = Dates.ageAt(p.birth, seasonEnd(w, season))
        val tid = playerClub(w, p, spells, start)(season).first
        return face(FaceArt.identity(p), FaceArt.edited(w, FaceArt.playerKey(p)), age, w, tid)
    }
}

/** A row of faces, one a season, oldest on the left; opens at the latest. */
@Composable
fun FacesThroughYearsCard(vm: GameVm, w: World, list: List<FaceYears.Then>, edited: Boolean) {
    if (list.size < 2) return
    Card("Through the years") {
        Note(if (edited) "The face set in the face editor keeps its look; the shirt is each season's club." else "Their face at the end of each season, at that age and in that season's club colours.", 11)
        Gap(6)
        val state = rememberLazyListState(initialFirstVisibleItemIndex = list.size - 1)
        LazyRow(state = state, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(list.size) { i ->
                val t = list[i]
                Column(Modifier.width(74.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(64.dp).clip(CircleShape).background(FaceArt.BG)) { FaceImage(t.face, 64.dp) }
                    Gap(3)
                    Text(if (t.now) "${t.season} (now)" else "${t.season}", color = if (t.now) Ui.gold else Ui.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    Muted("Age ${t.age}", 10)
                    when {
                        t.teamId >= 0 -> w.teams.getOrNull(t.teamId)?.let { team ->
                            Text(team.short, color = Ui.accent, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.clip(RoundedCornerShape(4.dp)).clickable { vm.go(Screen.Team(team.id)) })
                        }
                        t.teamName.isNotEmpty() -> LinkedText(t.teamName, Ui.muted, 11.sp, maxLines = 1)
                        else -> Muted("No club", 10)
                    }
                }
            }
        }
    }
}

/** The "Through the years" card of a player (only when their picture is a drawn face). */
@Composable
fun PlayerYearsCard(vm: GameVm, w: World, p: Player) {
    if (!FaceYears.drawn(p)) return
    val edited = w.faces[FaceArt.playerKey(p)]
    val list = remember(p.id, w.season, w.day / 7, p.teamId, p.career.size, edited) { FaceYears.player(w, p) }
    FacesThroughYearsCard(vm, w, list, edited != null)
}

/** The "Through the years" card of a staff member. */
@Composable
fun StaffYearsCard(vm: GameVm, w: World, s: Staff) {
    if (!FaceYears.drawn(w, s)) return
    val edited = w.faces[FaceArt.staffKey(s)] ?: if (s.playerId >= 0) w.faces[FaceArt.playerKey(w.players[s.playerId])] else null
    val list = remember(s.id, w.season, w.day / 7, s.teamId, s.spells.size, edited) { FaceYears.staff(w, s) }
    FacesThroughYearsCard(vm, w, list, edited != null)
}

/** A player's name with their face at their peak (the Hall of Fame); a photo stays a photo. */
@Composable
fun PeakChip(p: Player, vm: GameVm, size: Dp) {
    val w = Sheets.world
    if (w == null || !FaceYears.drawn(p)) { PlayerChip(p, vm, size); return }
    val edited = w.faces[FaceArt.playerKey(p)]
    val face = remember(p.id, w.season, p.retired, edited) { FaceYears.peakFace(w, p) }
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable { vm.go(Screen.Player(p.id)) }) {
        Pic(null, p.handle, size, round = true, color = FaceArt.BG, fallback = { FaceImage(face, size) })
        Spacer(Modifier.width(7.dp))
        Text(p.handle, color = Ui.text, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** A coach's picture in the Hall of Fame: their face in their last job (a former player's photo stays a photo). */
@Composable
fun LastJobPic(s: Staff, size: Dp) {
    val w = Sheets.world
    if (w == null || !FaceYears.drawn(w, s)) { StaffPic(s, size); return }
    val edited = w.faces[FaceArt.staffKey(s)]
    val face = remember(s.id, w.season, s.spells.size, s.retired, edited) { FaceYears.lastJobFace(w, s) }
    Pic(null, s.name(), size, round = true, color = FaceArt.BG, fallback = { FaceImage(face, size) })
}
