package dev.uem.em.game

import dev.uem.em.model.CompTier
import dev.uem.em.model.Competition
import dev.uem.em.model.Fixture
import dev.uem.em.model.World

/**
 * Which old box scores to keep (like Basketball GM's "Save Old Box Scores"): for each kind of event, All (kept for
 * good), None (only this season's: deleted when the season ends) or a number of past seasons. Games of your teams
 * and the teams you follow can be kept longer than their event's setting. 2D replays (watching a past game again)
 * have their own setting. Results, tables, statistics, awards and history are never touched: only the per-game box
 * score pages (stored on the phone beside the save) shrink. Applied at each season's end, or at once from Settings.
 */
object BoxRetention {
    const val ALL = -1
    class Kind(val key: String, val label: String, val note: String, val default: Int)

    val KINDS = listOf(
        Kind("worlds", "World Championships", "each game's world championship", ALL),
        Kind("international", "International events", "MSI, First Stand, the Esports World Cup, rivalry cups and other events between regions", ALL),
        Kind("nations", "National teams", "Nations Cup and national team events", ALL),
        Kind("league", "Top-flight leagues", "splits and playoffs of the first divisions", ALL),
        Kind("other", "Other professional events", "second divisions, academy leagues, qualifiers, regional finals and your own competitions", ALL),
        Kind("development", "Amateur and university circuits", "Community Cups, amateur finals and University Leagues", ALL),
        Kind("mine", "Your teams and followed teams", "their games are kept at least this long, whatever the event", ALL),
    )
    /** 2D replays: the existing default keeps them about two seasons. */
    val REPLAYS = Kind("replays", "Old 2D replays", "saved before matches stopped keeping them (none are kept now); by default they go when this season ends — the box score itself follows the settings above", 0)

    fun keep(w: World, key: String): Int = w.boxKeep[key] ?: (KINDS.firstOrNull { it.key == key } ?: REPLAYS).default

    fun kindOf(w: World, c: Competition): String = when {
        c.circuit.isNotBlank() -> "development"
        c.tier == CompTier.WORLDS -> "worlds"
        c.tier == CompTier.INTERNATIONAL -> if (c.teamIds.any { w.teams.getOrNull(it)?.nationalOf?.isNotEmpty() == true }) "nations" else "international"
        c.tier == CompTier.LEAGUE -> w.leagues.getOrNull(c.leagueId)?.let { if (it.tier == 1 && !it.academy) "league" else "other" } ?: "other"
        else -> "other"
    }

    private fun mine(w: World, f: Fixture) = w.isUserTeam(f.a) || w.isUserTeam(f.b) || f.a in w.followed || f.b in w.followed

    /** Does the box score of [f] (an event of [season]) stay, by the settings, in season [now]? */
    fun kept(w: World, f: Fixture, season: Int, now: Int): Boolean {
        val c = w.comps.getOrNull(f.compId) ?: return true
        fun ok(k: Int) = k == ALL || season >= now - k
        return ok(keep(w, kindOf(w, c))) || (mine(w, f) && ok(keep(w, "mine")))
    }

    class Result(val deleted: Int, val pagesRewritten: Int, val pagesRemoved: Int, val replaysCleared: Int)

    /**
     * Delete the box scores the settings no longer keep (and 2D replays older than their setting). Reads only the
     * pages that hold such games; everything kept stays as it was.
     */
    fun apply(w: World, progress: (Int, Int) -> Unit = { _, _ -> }): Result {
        val store = BoxStore.store ?: return Result(0, 0, 0, 0)
        val now = w.season
        val drop = HashMap<Int, MutableSet<Int>>()            // page -> fixture ids to delete
        val strip = HashMap<Int, MutableSet<Int>>()           // page -> fixture ids whose 2D replay goes
        val replayKeep = keep(w, REPLAYS.key)
        // Replays are stripped page by page, oldest first, and never looked at again (w.replayPrunedPage).
        var firstRecentPage = Int.MAX_VALUE
        for (f in w.fixtures) {
            if (!f.done || f.page <= 0) continue
            val season = w.comps.getOrNull(f.compId)?.season ?: continue
            if (!kept(w, f, season, now)) drop.getOrPut(f.page) { HashSet() }.add(f.id)
            else if (replayKeep != ALL && season < now - replayKeep) { if (f.page > w.replayPrunedPage) strip.getOrPut(f.page) { HashSet() }.add(f.id) }
            else if (f.page < firstRecentPage) firstRecentPage = f.page
        }
        var deleted = 0; var rewritten = 0; var removed = 0; var cleared = 0
        val pages = (drop.keys + strip.keys).toSortedSet()
        var done = 0
        for (page in pages) {
            progress(done++, pages.size)
            val list = store.read(w.pagesName(), page) ?: continue
            val gone = drop[page] ?: emptySet()
            val bare = strip[page] ?: emptySet()
            val left = list.filter { it.fixtureId !in gone }
            var changed = left.size != list.size
            for (r in left) if (r.fixtureId in bare) for (g in r.games) if (g.replay != null) { g.replay = null; changed = true; cleared++ }
            for (r in list) if (r.fixtureId in gone) { w.fixtures.getOrNull(r.fixtureId)?.page = DELETED; deleted++ }
            if (!changed) continue
            if (left.isEmpty()) { store.delete(w.pagesName(), page); removed++ } else { store.write(w.pagesName(), page, left); rewritten++ }
            BoxStore.forget(page)
        }
        if (replayKeep != ALL && strip.isNotEmpty()) w.replayPrunedPage = maxOf(w.replayPrunedPage, minOf(strip.keys.max(), firstRecentPage - 1))
        return Result(deleted, rewritten, removed, cleared)
    }

    /** Fixture page value of a box score deleted by these settings. */
    const val DELETED = -2
}
