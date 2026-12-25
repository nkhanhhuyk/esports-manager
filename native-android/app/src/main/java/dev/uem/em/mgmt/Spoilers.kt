package dev.uem.em.mgmt

import dev.uem.em.model.Competition
import dev.uem.em.model.Fixture
import dev.uem.em.model.News
import dev.uem.em.model.Team
import dev.uem.em.model.Trophy
import dev.uem.em.model.World

/**
 * Matchday without spoilers (idea NF134, approved 25 Dec 2026; off until you switch it on in Settings): the result of a simulated
 * series of a team you follow stays covered in the match lists, the news and the social feed until you have gone through it game
 * by game or ask for the score. Simulated series keep no 2D replay, so the box score tells the story. Your own matches and
 * series you watched live are never covered, and on New Year's Day nothing stays covered.
 */
object Spoilers {
    /** With more than this many the oldest ones are opened. */
    private const val MOST = 300

    /** A series has been simulated. */
    internal fun cover(w: World, f: Fixture) {
        if (w.spoilers == 0 || f.a < 0 || f.b < 0 || w.isMine(f.a) || w.isMine(f.b) || (f.a !in w.followed && f.b !in w.followed)) return
        w.covered.add(f.id)
        while (w.covered.size > MOST) w.covered.removeAt(0)
    }

    fun hidden(w: World, fixture: Int): Boolean = w.covered.isNotEmpty() && fixture in w.covered
    /** The covered series, the oldest first. */
    fun series(w: World): List<Fixture> = if (w.covered.isEmpty()) emptyList() else w.covered.mapNotNull { w.fixtures.getOrNull(it) }.filter { it.done }.sortedWith(compareBy({ it.day }, { it.id }))
    fun inComp(w: World, comp: Int): List<Fixture> = series(w).filter { it.compId == comp }
    fun ofTeam(w: World, team: Int): List<Fixture> = series(w).filter { it.a == team || it.b == team }
    fun reveal(w: World, fixture: Int) { w.covered.remove(fixture) }
    fun reveal(w: World, list: Collection<Fixture>) { for (f in list) w.covered.remove(f.id) }

    /** A pairing that gives a covered result away: a later round one of its teams could only reach by it. Its teams stay unnamed. */
    fun tells(w: World, f: Fixture): Boolean = w.covered.isNotEmpty() && w.covered.any { id -> val g = w.fixtures.getOrNull(id)
        g != null && g.compId == f.compId && (g.day < f.day || g.day == f.day && g.id < f.id) && (f.nodeId.isNotEmpty() || f.stageIdx > g.stageIdx) && (f.a == g.a || f.a == g.b || f.b == g.a || f.b == g.b) }

    /** Those of [list] that can be looked at now. That a club has a series in the next round tells how the last one ended: it is listed once that is seen. */
    fun open(w: World, list: List<Fixture>): List<Fixture> = if (w.covered.isEmpty()) list else list.filter { !tells(w, it) }

    /** An event that is over and of which no result waits: its winner can be named. */
    fun settled(w: World, c: Competition): Boolean = c.done && (w.covered.isEmpty() || w.covered.none { w.fixtures.getOrNull(it)?.compId == c.id })
    /** A club's trophies, but for one whose event has results that wait. */
    fun trophies(w: World, team: Team): List<Trophy> = if (w.covered.isEmpty()) team.trophies else team.trophies.filter { t -> w.comps.getOrNull(t.compId)?.let { settled(w, it) } != false }

    /** Moves, contracts and the like say nothing about a result. */
    private val OTHER = Regex("\\b(moves? to|joins?|signs?|renews?|appoints?|release clause|wants out|Trade|loan|retires?|citizenship|naturalised|founded|folds?|injur\\w*|calendar is out|preview)\\b", RegexOption.IGNORE_CASE)

    /** A story of the days since a covered series about one of its teams. */
    fun held(w: World, n: News): Boolean {
        if (w.covered.isEmpty()) return false
        return series(w).any { g -> n.day >= g.day && (g.a in n.teamIds || g.b in n.teamIds || listOf(g.a, g.b).any { id -> w.teams[id].name.let { it in n.title || it in n.body } }) } && !OTHER.containsMatchIn(n.title)
    }
    /** The latest stories that wait. */
    fun heldNews(w: World): Int { val first = series(w).firstOrNull()?.day ?: return 0; var n = 0; for (i in w.news.indices.reversed()) { val x = w.news[i]; if (x.day < first) break; if (held(w, x)) n++ }; return n }

    private val MOVES = listOf("tw", "ta", "tl", "rumour-", "chain-")
    fun held(w: World, p: Social.Post): Boolean = w.covered.isNotEmpty() && MOVES.none { p.key.startsWith(it) } && series(w).any { g -> p.day >= g.day && (g.a in p.teams || g.b in p.teams) }
}
