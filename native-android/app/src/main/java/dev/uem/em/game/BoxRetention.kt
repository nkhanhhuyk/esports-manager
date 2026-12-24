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
        Kind("development", "Amateur and university circuits", "Community Cups, the national open cups you play in, amateur finals and University Leagues", ALL),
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
     * What the settings remove: the series whose box score goes and those whose 2D replay goes, by page. [whole]:
     * pages that hold nothing else, deleted without being read.
     */
    class Plan(val drop: Map<Int, Set<Int>>, val strip: Map<Int, Set<Int>>, val whole: Set<Int>, val prunedTo: Int) {
        val pages get() = drop.size + strip.keys.count { it !in drop }
        /** Pages whose file could not be read or written (they stay as they are), and why. */
        val failed = java.util.TreeMap<Int, Exception>()
    }

    /** Reads the career only (any thread while it stands still). */
    fun plan(w: World): Plan {
        val now = w.season
        val drop = HashMap<Int, MutableSet<Int>>()            // page -> fixture ids to delete
        val strip = HashMap<Int, MutableSet<Int>>()           // page -> fixture ids whose 2D replay goes
        val inPage = HashMap<Int, Int>()
        val holds = HashMap<Int, Boolean>()
        val replayKeep = keep(w, REPLAYS.key)
        // Replays are stripped page by page, oldest first, and never looked at again (w.replayPrunedPage).
        var firstRecentPage = Int.MAX_VALUE; var lastOldPage = 0
        for (f in w.fixtures) {
            if (!f.done || f.page <= 0) continue
            inPage.merge(f.page, 1, Int::plus)
            val season = w.comps.getOrNull(f.compId)?.season ?: continue
            if (!kept(w, f, season, now)) drop.getOrPut(f.page) { HashSet() }.add(f.id)
            else if (replayKeep != ALL && season < now - replayKeep) {
                if (f.page > lastOldPage) lastOldPage = f.page
                // Matches stopped keeping replays in December 2026: only pages that can hold one are opened. (Going
                // through a season's pages for replays that are not there took a phone nine seconds at the season's end.)
                if (holds.getOrPut(f.page) { BoxStore.mayHoldReplay(w, f.page) }) strip.getOrPut(f.page) { HashSet() }.add(f.id)
            }
            else if (f.page < firstRecentPage) firstRecentPage = f.page
        }
        val whole = drop.keys.filterTo(HashSet()) { drop.getValue(it).size == inPage[it] }
        return Plan(drop, strip, whole, if (replayKeep == ALL) 0 else minOf(lastOldPage, firstRecentPage - 1))
    }

    /** The files' part of a [plan] (slow: any thread but the screens'), page by page and record by record. */
    fun edit(w: World, plan: Plan, progress: (Int, Int) -> Unit = { _, _ -> }): Result {
        val store = BoxStore.store ?: return Result(0, 0, 0, 0)
        var deleted = 0; var rewritten = 0; var removed = 0; var cleared = 0; var done = 0
        for (page in (plan.drop.keys + plan.strip.keys).toSortedSet()) {
            progress(done++, plan.pages)
            val gone = plan.drop[page] ?: emptySet()
            val bare = plan.strip[page] ?: emptySet()
            try {
                val e = if (page in plan.whole) { store.delete(w.pagesName(), page); BoxStore.Edited(0, gone.size, 0) }
                    else store.edit(w.pagesName(), page, { it.fixtureId !in gone }, { if (it.fixtureId in bare) BoxStore.bare(it) else 0 }) ?: continue
                deleted += gone.size; cleared += e.games
                if (e.removed == 0 && e.games == 0) continue
                if (e.left == 0) removed++ else rewritten++
                BoxStore.forget(page)
            } catch (e: Exception) { plan.failed[page] = e }
        }
        return Result(deleted, rewritten, removed, cleared)
    }

    /** The career's part of a [plan], on the thread that changes it. */
    fun settle(w: World, plan: Plan) {
        for ((page, ids) in plan.drop) if (page !in plan.failed) for (id in ids) w.fixtures.getOrNull(id)?.page = DELETED
        w.replayPrunedPage = maxOf(w.replayPrunedPage, minOf(plan.prunedTo, (plan.failed.keys.firstOrNull() ?: Int.MAX_VALUE) - 1))
        w.replayPages.removeAll { it <= w.replayPrunedPage }
    }

    /** Delete the box scores the settings no longer keep and the 2D replays older than their setting; everything kept stays as it was. */
    fun apply(w: World, progress: (Int, Int) -> Unit = { _, _ -> }): Result {
        if (BoxStore.store == null) return Result(0, 0, 0, 0)
        val p = plan(w)
        val r = edit(w, p, progress)
        settle(w, p)
        p.failed.values.firstOrNull()?.let { throw it }
        return r
    }

    /** Fixture page value of a box score deleted by these settings. */
    const val DELETED = -2
}
