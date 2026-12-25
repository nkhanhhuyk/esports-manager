package dev.uem.em.mgmt

import dev.uem.em.core.Pace
import dev.uem.em.game.BoxStore
import dev.uem.em.model.AmScene
import dev.uem.em.model.CupEdition
import dev.uem.em.model.CupYear
import dev.uem.em.model.FinalsYear
import dev.uem.em.model.LeagueYear
import dev.uem.em.model.World
import dev.uem.em.model.YearSquad
import dev.uem.em.model.Yearbook
import dev.uem.em.titles.Catalogue
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.protobuf.ProtoBuf

/**
 * The amateur seasons on file (see [Yearbook]): one for each game and season beside the box scores. The clubs and their line-ups are
 * written before the first round; who came in later, and the results so far, are in the career ([AmScene.changes], [AmScene.results]);
 * everything together is written again when the season is complete, on the day of the continental finals.
 *
 * The national open cups of December have a file for each game and year too: the line-ups of the clubs on the first day of their cup.
 *
 * What a page shows of the season that is played comes from the career, so going back to an older save never shows results that have
 * not been played there; the file gives only the line-ups the season began with.
 */
@OptIn(ExperimentalSerializationApi::class)
object Yearbooks {
    private fun file(titleId: String, season: Int) = "amateur/$titleId-$season.yb"

    // The last books read (a page needs one, its neighbours are often opened next).
    private class Kept(val folder: String, val book: Yearbook)
    private val kept = LinkedHashMap<String, Kept>()

    /** A season on file, or null. For any thread. */
    fun read(w: World, titleId: String, season: Int): Yearbook? = load(w, file(titleId, season))

    private fun load(w: World, name: String): Yearbook? {
        val folder = w.pagesName()
        synchronized(kept) { kept[name]?.takeIf { it.folder == folder }?.let { return it.book } }
        val bytes = BoxStore.file(folder, name) ?: return null
        val book = runCatching { ProtoBuf.decodeFromByteArray(Yearbook.serializer(), bytes) }.getOrNull() ?: return null
        keep(folder, name, book)
        return book
    }

    private fun keep(folder: String, name: String, book: Yearbook) = synchronized(kept) {
        kept.remove(name); kept[name] = Kept(folder, book)
        while (kept.size > 2) kept.remove(kept.keys.first())
    }

    /** Forget what was read (another career, low memory). */
    fun trim() = synchronized(kept) { kept.clear() }

    private fun write(w: World, b: Yearbook, name: String = file(b.titleId, b.season)) {
        val folder = w.pagesName()
        BoxStore.putFile(folder, name, ProtoBuf.encodeToByteArray(Yearbook.serializer(), b))
        keep(folder, name, b)
    }

    // ------------------------------------------------------------------ line-ups

    /** Collects players as they are now. */
    internal class Squad {
        private val seed = ArrayList<Long>(); private val pid = ArrayList<Int>(); private val birth = ArrayList<Int>(); private val ca = ArrayList<Int>(); private val heroes = ArrayList<String>()
        val size get() = ca.size

        /** A club's line-up: a player for each position ([Amateur.lineup], or its full team's). */
        fun five(w: World, s: AmScene, ci: Int) {
            val n = Catalogue.get(s.titleId).lineup.size
            val club = s.clubs[ci]
            val team = w.teams.getOrNull(club.teamId)
            if (team != null) { for (id in Amateur.complete(w, team, n)) player(w, id, 0L); return }
            val pool = Amateur.pool(w, s.titleId)
            for (i in Amateur.lineup(w, s, ci)) {
                if (i < 0) player(w, -1, 0L)
                else if (pool.pid[i] >= 0) player(w, pool.pid[i], pool.seed[i])
                else { seed.add(pool.seed[i]); pid.add(0); birth.add(pool.birth[i]); ca.add((pool.ca[i] * 10).toInt()) }
            }
        }

        /** A professional club's line-up. */
        fun team(w: World, id: Int) { val t = w.teams[id]; for (r in Catalogue.get(t.titleId).lineup.indices) player(w, t.lineup.getOrElse(r) { -1 }, 0L) }

        private fun player(w: World, id: Int, was: Long) {
            val p = w.players.getOrNull(id)
            if (p == null) { seed.add(0L); pid.add(0); birth.add(0); ca.add(0); return }
            seed.add(if (was != 0L) was else p.amSeed); pid.add(id + 1); birth.add(p.birth); ca.add((p.ca * 10).toInt())
            heroes.add(p.profChar.entries.sortedWith(compareByDescending<Map.Entry<String, Double>> { it.value }.thenBy { it.key }).take(8).joinToString(",") { "${it.key}:${it.value.toInt()}" })
        }

        fun done() = YearSquad(seed.toLongArray(), pid.toIntArray(), birth.toIntArray(), ca.toIntArray(), heroes.toList())
    }

    // ------------------------------------------------------------------ the season

    /**
     * Before a Monday's rounds: the season's books of the games that have none yet. At a season's first round they are always written (a
     * file from a later point of the career this one was loaded from an older save of is replaced).
     */
    internal fun openParts(w: World): Sequence<Unit> = sequence {
        val pace = Pace()
        for (id in w.titles) {
            val scenes = w.amScenes.filter { it.titleId == id && it.status == AmScene.AMATEUR }
            if (scenes.isEmpty() || (scenes.any { it.round > 0 } && BoxStore.hasFile(w.pagesName(), file(id, w.season)))) continue
            if (pace.due()) { yield(Unit); pace.go() }
            write(w, now(w, id))
        }
    }

    /** The clubs of every league of a game, in the order of the draw, with today's line-ups. */
    private fun now(w: World, titleId: String): Yearbook {
        val b = Yearbook(titleId, w.season)
        for (si in Amateur.scenes(w, titleId)) {
            val s = w.amScenes[si]
            if (s.status != AmScene.AMATEUR) continue
            val divs = Amateur.active(s).groupBy { s.clubs[it].div }.toSortedMap().values
            val order = divs.flatten()
            val squad = Squad()
            for (ci in order) squad.five(w, s, ci)
            b.leagues.add(LeagueYear(si, order.toIntArray(), divs.map { it.size }.toIntArray(), squad.done()))
        }
        return b
    }

    /** What decides a club's line-up, as one number: it changes when somebody comes or goes (not when an amateur becomes a full player). */
    private fun mark(w: World, s: AmScene, ci: Int): Int {
        val c = s.clubs[ci]
        var h = 7
        val team = w.teams.getOrNull(c.teamId)
        if (team != null) for (p in Amateur.complete(w, team, Catalogue.get(s.titleId).lineup.size)) h = h * 31 + p else for (i in c.roster) h = h * 31 + i
        return h
    }

    /** Before a scene's round: clubs whose line-up is another one than a week ago. */
    internal fun watch(w: World, s: AmScene) {
        val before = s.seen
        val now = IntArray(s.clubs.size)
        for (ci in Amateur.active(s)) now[ci] = mark(w, s, ci)
        s.seen = now
        if (before == null || s.round == 0) return
        var squad: Squad? = null
        val changed = ArrayList<Int>()
        for (ci in Amateur.active(s)) if (before.getOrElse(ci) { now[ci] } != now[ci]) {
            (squad ?: Squad().also { squad = it }).five(w, s, ci)
            changed.add(ci); changed.add(s.round)
        }
        val more = squad?.done() ?: return
        s.changes = s.changes + changed.toIntArray()
        s.came = s.came?.plus(more) ?: more
    }

    /** A season is complete: the line-ups it began with, the changes, the results and the continental finals, all in its file. */
    internal fun close(w: World, titleId: String, finals: List<FinalsYear>) {
        val start = read(w, titleId, w.season) ?: now(w, titleId)
        val b = Yearbook(titleId, w.season, finals = finals.toMutableList())
        for (l in start.leagues) b.leagues.add(so(w, l) ?: continue)
        b.complete = true
        write(w, b)
        // (In the career, not in the file: a file may be from a later day than the save that was loaded.)
        w.amFinals["$titleId|${w.season}|$BOOK"] = "1"
    }
    private const val BOOK = "book"

    /** New Year: the seasons that are not on file yet (an older save opened after the finals). */
    internal fun closeParts(w: World): Sequence<Unit> = sequence {
        val pace = Pace()
        for (id in w.titles) {
            if ("$id|${w.season}|$BOOK" in w.amFinals || w.amScenes.none { it.titleId == id && it.status == AmScene.AMATEUR && it.round > 0 }) continue
            if (pace.due()) { yield(Unit); pace.go() }
            close(w, id, emptyList())
        }
    }

    /** The season that is played, as far as it is: the line-ups it began with ([start]) and what the career knows. Null: the country's league is not played. */
    private fun so(w: World, start: LeagueYear): LeagueYear? {
        val s = w.amScenes.getOrNull(start.scene) ?: return null
        if (s.status != AmScene.AMATEUR) return null
        val size = Catalogue.get(s.titleId).lineup.size
        val first = start.people.first(start.clubs.size * size)
        val at = HashMap<Int, Int>().also { m -> start.clubs.forEachIndexed { i, ci -> m[ci] = i } }
        val changes = ArrayList<Int>(); var people = first
        val came = s.came
        if (came != null) {
            // (Only of clubs that are in the book: the players of a change stay with it.)
            val all = (0 until s.changes.size / 2).all { s.changes[it * 2] in at }
            if (all) { for (k in 0 until s.changes.size / 2) { changes.add(at.getValue(s.changes[k * 2])); changes.add(s.changes[k * 2 + 1]) }; people = first.plus(came) }
        }
        return LeagueYear(start.scene, start.clubs, start.sizes, people, changes.toIntArray(), s.results.copyOf(), s.round, comp = Amateur.live(w, s)?.id ?: -1, compDiv = s.liveDiv)
    }

    // ------------------------------------------------------------------ the national cups

    private fun cupFile(titleId: String, year: Int) = "amateur/$titleId-cups-$year.yb"

    private fun cupNow(w: World, si: Int, e: CupEdition): CupYear {
        val squad = Squad()
        for (x in e.seeds) if (x >= 0) squad.team(w, x) else squad.five(w, w.amScenes[si], -1 - x)
        return CupYear(si, e.seeds.copyOf(), squad.done())
    }

    /**
     * Before a day's cup matches: the line-ups of a game's cups that [begin] (places in World.amScenes) go on file with those under way.
     * (Your own club's cup is a competition with matches and box scores of its own.)
     */
    internal fun cupsBegin(w: World, titleId: String, begin: Set<Int>) {
        val year = OpenCups.lastYear(w)
        val before = load(w, cupFile(titleId, year))?.cups.orEmpty()
        val b = Yearbook(titleId, year, complete = true)
        for (si in Amateur.scenes(w, titleId)) {
            val e = OpenCups.now(w, w.amScenes[si]) ?: continue
            if (si in begin) b.cups.add(cupNow(w, si, e))
            else if (e.scores.any { it != 0 }) before.firstOrNull { it.scene == si && it.seeds.contentEquals(e.seeds) }?.let { b.cups.add(it) }
        }
        write(w, b, cupFile(titleId, year))
    }

    /** Who played in a country's cup, by seed: from its file; before its first round the line-ups of today. Null: not known. Reads a file: not for the main thread. */
    fun cup(w: World, si: Int, e: CupEdition): YearSquad? {
        if (e.scores.any { it != 0 }) load(w, cupFile(w.amScenes[si].titleId, e.season))?.cups?.firstOrNull { it.scene == si && it.seeds.contentEquals(e.seeds) }?.let { return it.people }
        return if (OpenCups.over(e)) null else cupNow(w, si, e).people
    }

    // ------------------------------------------------------------------ for the pages

    /**
     * A country's league in a season: from its file, or, while the season is the career's own, as far as it is played (before its first
     * round: the draw and today's line-ups). Null: not known (seasons before 24 Dec 2026, a country without an amateur league that
     * year). Reads a file: not for the main thread.
     */
    fun league(w: World, si: Int, season: Int): LeagueYear? {
        val s = w.amScenes.getOrNull(si) ?: return null
        if (season == w.season) {
            if (s.status != AmScene.AMATEUR) return null
            val start = (if (s.round == 0) null else read(w, s.titleId, season)?.leagues?.firstOrNull { it.scene == si }) ?: today(w, si)
            return so(w, start)
        }
        return read(w, s.titleId, season)?.takeIf { it.complete }?.leagues?.firstOrNull { it.scene == si }
    }

    /** One league with today's line-ups (the season's file is written before its first round; this is for the day an older career is opened). */
    private fun today(w: World, si: Int): LeagueYear {
        val s = w.amScenes[si]
        val divs = Amateur.active(s).groupBy { s.clubs[it].div }.toSortedMap().values
        val squad = Squad(); for (ci in divs.flatten()) squad.five(w, s, ci)
        return LeagueYear(si, divs.flatten().toIntArray(), divs.map { it.size }.toIntArray(), squad.done())
    }

    /** A continent's Amateur Finals in a season, when they were played and are on file. */
    fun finals(w: World, titleId: String, season: Int, continent: String): FinalsYear? {
        if ("$titleId|$season|$continent" !in w.amFinals) return null
        return read(w, titleId, season)?.takeIf { it.complete }?.finals?.firstOrNull { it.continent == continent }
    }
}
