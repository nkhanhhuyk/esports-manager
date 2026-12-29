package dev.uem.em.game

import dev.uem.em.model.World

/**
 * Speed caches that fill again by themselves when used: the maps' walking distances, the counter tables, and each
 * player's rating parts and draft preferences. Nothing depends on them but speed, so they are dropped when memory is
 * short: between simulated days when little room is left ([relieve]), before a page's report that finds little room
 * ([room]), before a save that does (a long career at a season's end), and when Android says memory is low.
 */
object Caches {
    /** The career open in the app, for [trim] on Android's memory warnings (not kept alive by this). */
    @Volatile var open: java.lang.ref.WeakReference<World>? = null

    /** How many times [relieve] dropped the caches (for the soak test's report). */
    @Volatile var relieved = 0

    /** The day [relieve] last collected: at most once a week, unless memory is very short. */
    @Volatile private var reliefDay = -1_000_000

    fun trim(w: World? = open?.get()) {
        dev.uem.em.sim.MobaMap.trimAll()
        dev.uem.em.sim.Counters.trim()
        BoxStore.trimPages()
        dev.uem.em.model.NewsArchive.clear()
        dev.uem.em.model.SoloArchive.clear()
        dev.uem.em.model.SquadArchive.clear()
        dev.uem.em.mgmt.Yearbooks.trim()
        dev.uem.em.mgmt.AmateurBooks.trim()
        if (w == null) return
        // By index, not with an iterator: the simulation may be adding players meanwhile.
        val ps = w.players
        var i = 0
        while (i < ps.size) {
            runCatching { ps[i] }.getOrNull()?.let { it.ratingCache = null; it.prefCache = null }
            i++
        }
    }

    /**
     * After the week's training, scrims and solo queue: they change what every player is comfortable on, so the draft
     * preference lists made before are never read again (about 15 MB in a long career, most of them of players whose
     * club has no match for a while).
     */
    fun week(w: World) {
        val ps = w.players
        for (i in ps.indices) ps[i].prefCache = null
    }

    /**
     * Called between simulated days. When less than a sixth of the app's memory is free, it collects once and, if
     * room is still short, drops the speed caches before the next day: late in a season a long career runs close to
     * the phone's limit (512 MB in the crash reports), and the room goes to the day's work instead. Results never
     * change. Returns true when the caches were dropped.
     */
    fun relieve(w: World): Boolean {
        val rt = Runtime.getRuntime()
        val max = rt.maxMemory()
        fun free() = max - (rt.totalMemory() - rt.freeMemory())
        if (free() >= max / 6) return false
        if (w.day - reliefDay in 0..6 && free() >= max / 12) return false
        reliefDay = w.day
        rt.gc()
        if (free() >= max / 5) return false
        trim(w)
        relieved++
        return true
    }

    /** Less than a sixth of the app's memory is free. */
    fun tight(): Boolean {
        val rt = Runtime.getRuntime()
        val max = rt.maxMemory()
        return max - (rt.totalMemory() - rt.freeMemory()) < max / 6
    }

    /**
     * Before a page's report is read: [relieve] looks between simulated days only, and a report over a whole career wants
     * room of its own (a phone ran out of its 512 MB on a coach's page). True when the caches were dropped.
     */
    fun room(w: World): Boolean {
        if (!tight()) return false
        trim(w)
        // (An amateur season on file is a world of its own: the career's go too.)
        open?.get()?.let { if (it !== w) trim(it) }
        return true
    }

    /** Reports the pages keep (see GameVm.keepReport), for [census]. */
    @Volatile var reports = 0

    /**
     * What is in memory, for the report of a crash that ran out of it. The numbers come first and then the caches go: without
     * that there may be no room for the text.
     */
    fun census(): String {
        val rt = Runtime.getRuntime()
        val used = (rt.totalMemory() - rt.freeMemory()) shr 20
        val max = rt.maxMemory() shr 20
        val decoded = BoxStore.decoded()
        val waiting = BoxStore.waiting()
        val kept = reports
        val w = open?.get()
        trim(w)
        return "Memory: $used of $max MB in use" + (if (w == null) "" else "\nCareer: ${w.season}, ${w.players.size} players, ${w.staff.size} staff, ${w.teams.size} teams, " +
            "${w.comps.size} competitions, ${w.fixtures.size} matches, ${w.news.size} news, ${w.prospects.sumOf { it.size }} prospects") +
            "\nIn memory: $waiting box scores not on disk yet, $decoded read from disk, $kept page reports"
    }
}
