package dev.uem.em.mgmt

import dev.uem.em.core.Dates
import dev.uem.em.model.AmScene
import dev.uem.em.model.CupEdition
import dev.uem.em.model.Fixture
import dev.uem.em.model.MatchRecord
import dev.uem.em.model.News
import dev.uem.em.model.Player
import dev.uem.em.model.World
import dev.uem.em.titles.TitleDef

/**
 * Scouting a cup upset (idea NF125, approved 25 Dec 2026): when an amateur club knocks a professional one out of its country's open
 * cup, who made the difference? Every amateur beside the opponent of their position, from the match's own box score. A cup nobody of
 * yours plays in is rebuilt like a book ([AmateurBooks]), whose players have numbers of their own: [identity] says who they are in
 * the career, and nothing is done to a player before that is known.
 */
object CupScout {
    /** A player of the amateur side over the match: rating, kills, deaths and assists, whom they played with, and the opponent of the position. */
    class Line(val id: Int, val role: String, val rating: Double, val k: Int, val d: Int, val a: Int, val chars: List<String>, val vs: Int, val vsRating: Double) {
        /** How far ahead of the direct opponent. */
        val edge: Double get() = rating - vsRating
        /** What they stood out by: their own play first, then the duel. */
        val worth: Double get() = rating + 0.5 * edge
    }
    class Report(val games: Int, val lines: List<Line>) {
        /** The two who stood out most. */
        val best: List<Line> = lines.sortedByDescending { it.worth }.take(2)
    }

    /** The two sides of a match compared, position by position; [side]: the amateur club's (0 or 1). */
    fun read(t: TitleDef, rec: MatchRecord, side: Int): Report {
        class Sum { var n = 0; var rating = 0.0; var k = 0.0; var d = 0.0; var a = 0.0; val chars = ArrayList<String>() }
        val ki = t.statIndex["k"]; val di = t.statIndex["d"]; val ai = t.statIndex["a"]
        // (Two players share a position in some games: the first against the first, the second against the second.)
        val seats = HashMap<Pair<String, Int>, Array<LinkedHashMap<Int, Sum>>>()
        for (g in rec.games) for (s in 0..1) {
            val seen = HashMap<String, Int>()
            for (l in g.lines) if (l.team == s) {
                val nth = seen.merge(l.roleId, 1, Int::plus)!! - 1
                val x = seats.getOrPut(l.roleId to nth) { Array(2) { LinkedHashMap() } }[s].getOrPut(l.playerId) { Sum() }
                x.n++; x.rating += l.rating
                if (ki != null) x.k += l.s.getOrElse(ki) { 0.0 }; if (di != null) x.d += l.s.getOrElse(di) { 0.0 }; if (ai != null) x.a += l.s.getOrElse(ai) { 0.0 }
                if (l.charId.isNotEmpty() && l.charId !in x.chars) x.chars.add(l.charId)
            }
        }
        val order = t.lineup
        val lines = seats.entries.sortedWith(compareBy({ order.indexOf(it.key.first) }, { it.key.second })).flatMap { (key, both) ->
            // (With a substitute: whoever played most of the match across from them.)
            val other = both[1 - side].entries.maxByOrNull { it.value.n }
            both[side].map { (id, x) -> Line(id, key.first, x.rating / x.n, x.k.toInt(), x.d.toInt(), x.a.toInt(), x.chars, other?.key ?: -1, other?.let { it.value.rating / it.value.n } ?: 0.0) }
        }
        return Report(rec.games.size, lines)
    }

    /** A player over all of these matches: games and mean rating. */
    fun over(recs: Collection<MatchRecord>, id: Int): Pair<Int, Double> {
        var n = 0; var sum = 0.0
        for (r in recs) for (g in r.games) for (l in g.lines) if (l.playerId == id) { n++; sum += l.rating }
        return n to (if (n == 0) 0.0 else sum / n)
    }

    /** A country's cup of a December, with its scene. */
    fun edition(w: World, titleId: String, country: String, season: Int): Pair<AmScene, CupEdition>? {
        val s = w.amScenes.getOrNull(Amateur.scene(w, titleId, country)) ?: return null
        return s.cups.lastOrNull { it.season == season }?.let { s to it }
    }

    /** The match of a book's cup between the two sides of [m]. */
    fun fixture(book: Book, m: OpenCups.Match): Fixture? {
        fun at(id: Int, side: Int?): Boolean = side != null && book.sides[id]?.let { if (it.scene < 0) side >= 0 && it.team == side else side < 0 && it.club == -1 - side } == true
        return book.world.fixtures.lastOrNull { it.done && (at(it.a, m.a) && at(it.b, m.b) || at(it.a, m.b) && at(it.b, m.a)) }
    }

    /** The match of a cup your own club plays in, which is a real competition of the career. */
    fun fixture(w: World, s: AmScene, e: CupEdition, m: OpenCups.Match): Fixture? {
        fun team(side: Int?): Int = if (side == null) -1 else if (side >= 0) side else OpenCups.team(w, s, side)?.id ?: -1
        val a = team(m.a); val b = team(m.b)
        return if (a < 0 || b < 0) null else w.fixtures.lastOrNull { it.compId == e.comp && it.done && (it.a == a && it.b == b || it.a == b && it.b == a) }
    }

    /** The career's player behind a book's: by their record at the time, else by their number as a prospect. Null: nobody knows them (any more). */
    fun identity(w: World, book: Book, id: Int): Player? {
        val x = book.people[id] ?: return null
        w.players.getOrNull(x.pid)?.let { return it }
        if (x.seed == 0L) return null
        val pool = w.prospects.firstOrNull { it.titleId == book.key.titleId }
        if (pool != null) for (i in 0 until pool.size) if (pool.seed[i] == x.seed) return w.players.getOrNull(pool.pid[i])
        return w.players.firstOrNull { it.amSeed == x.seed }
    }

    /** The upset a story tells of: country, season and the match's place in the cup's list. */
    fun story(w: World, n: News): Triple<AmScene, Int, Int>? {
        if (!n.title.startsWith("Cup upset: ") || n.teamIds.size < 2) return null
        val pro = w.teams.getOrNull(n.teamIds[1]) ?: return null
        for (s in w.amScenes) {
            if (s.titleId != pro.titleId) continue
            val e = s.cups.lastOrNull { it.season == Dates.year(n.day) } ?: continue
            val i = OpenCups.matches(e).indexOfFirst { it.upset && it.loser == pro.id && it.day == n.day }
            if (i >= 0) return Triple(s, e.season, i)
        }
        return null
    }
}
