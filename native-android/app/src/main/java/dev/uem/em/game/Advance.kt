package dev.uem.em.game

import dev.uem.em.comp.Progress
import dev.uem.em.comp.Season
import dev.uem.em.core.Dates
import dev.uem.em.core.Pace
import dev.uem.em.core.clamp
import dev.uem.em.core.runAll
import dev.uem.em.model.Attrs
import dev.uem.em.model.AttrGroup
import dev.uem.em.model.CareerEntry
import dev.uem.em.model.CompStats
import dev.uem.em.model.Fixture
import dev.uem.em.model.News
import dev.uem.em.model.Player
import dev.uem.em.model.SeasonLine
import dev.uem.em.model.Team
import dev.uem.em.model.TeamSeason
import dev.uem.em.model.World
import dev.uem.em.sim.Lineups
import dev.uem.em.sim.Ratings
import dev.uem.em.sim.SeriesOutcome
import dev.uem.em.sim.SeriesSim
import dev.uem.em.titles.Catalogue
import java.util.concurrent.Callable
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import kotlin.math.pow
import kotlin.math.roundToInt
import dev.uem.em.model.openLine

/**
 * Time advance. Each day: competitions start when their entrants are known, then all of the day's
 * series are simulated in parallel on every CPU core and their results applied in fixture order;
 * daily recovery, monthly development, weekly box-score paging and the season rollover follow.
 */
object Advance {
    private val allCores = maxOf(1, Runtime.getRuntime().availableProcessors())
    /**
     * Simulation speed against heat: "auto" (default) half the cores, fewer and with rests between days as the phone
     * warms up; "full" every core (slows down only when the phone is very hot); "cool" two cores with a rest after
     * every day. ("balanced", the old default, is read as "auto".)
     */
    @Volatile var speedMode: String = "auto"
        set(v) { field = if (v == "balanced") "auto" else v; retune() }
    /**
     * How warm the phone is, from Android's thermal status and forecast (0 cool, 1 warm, 2 hot: the phone is
     * throttling, 3+ very hot), set by the app while it simulates. Results never depend on it, only the pace does.
     */
    @Volatile var heat: Int = 0
        set(v) { if (v != field) { field = v; retune() } }
    private fun threadsFor(mode: String) = when (mode) { "full" -> allCores; "cool" -> minOf(2, allCores); "single" -> 1; else -> maxOf(1, (allCores + 1) / 2) }

    /** Simulation threads for a mode at a heat level: the mode's, fewer as the phone warms up. */
    fun threadsNow(mode: String = speedMode, h: Int = heat): Int {
        val base = threadsFor(mode)
        val cap = when {
            h >= 3 -> 1
            h >= 2 -> 2
            h >= 1 && mode != "full" -> maxOf(2, base - 1)
            else -> base
        }
        return minOf(base, cap).coerceAtLeast(1)
    }

    /**
     * A rest after a simulated day that took `workMs` (wall time), so the processor idles and the phone sheds heat:
     * none in Auto while the phone is cool, half the day's time in Cool, as long as the day itself once the phone is
     * hot (half the time idle) and three times as long when it is very hot. At most three seconds.
     */
    fun restAfter(workMs: Long, mode: String = speedMode, h: Int = heat): Long {
        val f = when (mode) {
            "full" -> if (h >= 3) 1.0 else 0.0
            "cool" -> when { h >= 3 -> 3.0; h >= 2 -> 1.5; else -> 0.5 }
            else -> when { h >= 3 -> 3.0; h >= 2 -> 1.0; h >= 1 -> 0.25; else -> 0.0 }
        }
        return (workMs * f).toLong().coerceIn(0, 3000)
    }

    @Volatile private var cores = threadsFor("auto")
    private fun newPool(n: Int): ExecutorService = Executors.newFixedThreadPool(n) { r -> Thread(r, "sim").apply { isDaemon = true; priority = Thread.NORM_PRIORITY - 1 } }
    @Volatile private var pool: ExecutorService = newPool(cores)
    @Synchronized private fun retune() { val n = threadsNow(); if (n != cores) { val old = pool; cores = n; pool = newPool(n); old.shutdown() } }
    /** Threads the simulation uses now. */
    fun threads() = cores

    class Result(val days: Int, val stoppedForUser: Boolean)

    /** Advance up to `days` days (or until the user's team plays, when `stopForUser`). */
    fun run(w: World, days: Int, stopForUser: Boolean = false, onDay: (Int) -> Unit = {}, cancelled: () -> Boolean = { false }): Result {
        var done = 0
        while (done < days && !cancelled()) {
            if (stopForUser && done > 0 && userPlaysOn(w, w.day + 1)) return Result(done, true)
            day(w)
            done++
            onDay(done)
        }
        return Result(done, false)
    }

    /** The user's next unplayed series due today or tomorrow (from the calendar: the top bar of every page asks). */
    fun userFixtureDue(w: World): Fixture? {
        if (w.userOrg < 0) return null
        var due: Fixture? = null
        for (d in w.day - 30..w.day + 1) for (id in w.schedule[d].orEmpty()) {
            val f = w.fixtures[id]
            if (!f.done && (w.isMine(f.a) || w.isMine(f.b)) && f.id > (due?.id ?: -1)) due = f
        }
        return due
    }

    fun userPlaysOn(w: World, day: Int): Boolean {
        val ids = w.schedule[day] ?: return false
        if (w.userOrg >= 0) return ids.any { fid -> w.fixtures[fid].let { !it.done && (w.isMine(it.a) || w.isMine(it.b)) } }
        // Spectator career: stop before a followed team plays.
        return w.stopForFollowed && w.followed.isNotEmpty() && ids.any { fid -> w.fixtures[fid].let { !it.done && (it.a in w.followed || it.b in w.followed) } }
    }

    /** The games of your teams and of the teams you follow (empty: none, every game counts as yours). */
    fun myTitles(w: World): Set<String> {
        val out = HashSet<String>()
        if (w.userOrg >= 0) for (tid in w.orgs.getOrNull(w.userOrg)?.teams.orEmpty()) w.teams.getOrNull(tid)?.let { out.add(it.titleId) }
        for (tid in w.followed) w.teams.getOrNull(tid)?.let { out.add(it.titleId) }
        return out
    }

    /** Tests and diagnostics only: record a 2D replay of every simulated series. */
    @Volatile var recordAll = false

    /**
     * Whether a simulated (background) series records a 2D replay: never. Recording and storing replays of
     * simulated matches heated phones and slowed long simulations, so the 2D engines are watched live only
     * (a series watched live drops its replay when you leave it: GameVm.endLive). `w.replays`, the old setting, is no longer read.
     */
    @Suppress("UNUSED_PARAMETER")
    fun shouldRecord(w: World, f: Fixture): Boolean = recordAll

    /** Whether a background series uses the quick model (see Simulation detail and [important]). */
    fun usesQuick(w: World, f: Fixture, mine: Set<String> = myTitles(w)): Boolean = w.simDetail != "full" && !important(w, f) &&
        (w.simDetail == "fast" || dev.uem.em.comp.Season.isEncQualifier(w.comps[f.compId]) ||
            (w.simDetail == "balanced" && w.comps[f.compId].tier.let { tier -> tier == dev.uem.em.model.CompTier.CHALLENGER ||
                (tier == dev.uem.em.model.CompTier.LEAGUE && mine.isNotEmpty() && f.titleId !in mine) }))

    /**
     * Series that always play on the full match engines (whatever Simulation detail says), as before replays were
     * dropped: your and followed teams' matches, World Championships, international events (their finals and every
     * stage but Nations Cup qualifiers) and league finals. These were the series that kept a replay, and recording
     * one needed the full engine; they keep the full engine without the replay.
     */
    fun important(w: World, f: Fixture): Boolean {
        if (w.isMine(f.a) || w.isMine(f.b) || f.a in w.followed || f.b in w.followed) return true
        val c = w.comps[f.compId]
        if (dev.uem.em.mgmt.Farewells.isMatch(c)) return dev.uem.em.mgmt.Farewells.of(w, c)?.orgId == w.userOrg
        val final = f.nodeId.isNotEmpty() && c.stages.getOrNull(f.stageIdx)?.bracket?.firstOrNull { it.id == f.nodeId }?.isFinal == true
        // (The leagues without a place at the world championship: their event's final only. It is played beside the world championship.)
        if (dev.uem.em.comp.Wildcard.isIt(c)) return final
        return c.tier == dev.uem.em.model.CompTier.WORLDS || (c.tier == dev.uem.em.model.CompTier.INTERNATIONAL && (final || !dev.uem.em.comp.Season.isEncQualifier(c))) ||
            (final && c.tier == dev.uem.em.model.CompTier.LEAGUE) || c.defKey.endsWith(":rivalry")
    }

    /** Time spent per part of the day (nanoseconds), for profiling. */
    val timing = LongArray(6)

    private inline fun timed(i: Int, f: () -> Unit) { val t = System.nanoTime(); f(); timing[i] += System.nanoTime() - t }
    /** Monthly and weekly steps one by one (profiling): development, economy, staff, deals, supporters, amateur ladders | paging, development, mentoring, ambitions, breaks, scouting, scrims, solo queue, commerce. */
    val subTiming = LongArray(15)
    private inline fun sub(i: Int, f: () -> Unit) { val t = System.nanoTime(); f(); subTiming[i] += System.nanoTime() - t }
    /** Start-of-day steps (profiling): call-ups, circuits, ecosystem, nations, events starting, patches; total and the longest single day. */
    val startTiming = LongArray(6); val startMax = LongArray(6)
    private inline fun startSub(i: Int, f: () -> Unit) { val t = System.nanoTime(); f(); val e = System.nanoTime() - t; startTiming[i] += e; if (e > startMax[i]) startMax[i] = e }

    fun day(w: World) {
        val r = DayRun(w)
        r.start()
        while (true) { val b = r.nextBatch() ?: break; r.applyBatch(b, sims(b)) }
        r.finish()
    }

    /** A day's series to simulate (read-only on the world; any thread) and the live series among them that go on from their saved games. */
    class Batch(val calls: List<Callable<SeriesOutcome>>, val resumed: Set<Int> = emptySet())

    /**
     * What makes the next day longer than most, if anything: the season's end, New Year, or national squads being named. The app
     * shows it on the simulation bar while that day runs (in steps, like every other day, so you can keep browsing).
     * Null for an ordinary day.
     */
    fun heavyDay(w: World): String? = when {
        w.day + 1 == Season.endDay(w.season) -> "Closing season ${w.season} (awards, the board's review)…"
        w.day + 1 == Season.newYear(w.season) -> "Season ${w.season + 1} begins (contracts, transfers, calendar)…"
        dev.uem.em.mgmt.Nations.selectionDue(w, w.day + 1) -> "National teams are naming their squads…"
        else -> null
    }

    /** Run read-only jobs on the simulation threads, results in job order (e.g. the week's scrim blocks). */
    fun <T> parallel(jobs: List<Callable<T>>): List<T> = if (jobs.size <= 1 || cores == 1) jobs.map { it.call() } else pool.invokeAll(jobs).map { it.get() }

    /** Simulate a batch on the simulation threads (the series only read the world). */
    fun sims(b: Batch): List<SeriesOutcome> = if (b.calls.size == 1 || cores == 1) b.calls.map { it.call() } else pool.invokeAll(b.calls).map { it.get() }

    /**
     * One day in steps, so a caller can change the world on one thread and simulate the series elsewhere: [start]
     * (competitions start, management), then [nextBatch] / [applyBatch] until no series are left (lineups are settled
     * and results applied on the calling thread; [sims] may run anywhere), then [finish] (daily, weekly and monthly
     * management, the market, the season's end). [day] runs them in a row; the app runs the world-changing steps on
     * the main thread so every screen can be browsed while it simulates.
     */
    class DayRun(val w: World) {
        private var guard = 0
        // A player plays one series a day: club fixtures first, then national teams, then development clubs
        // (a free agent on an amateur roster called up by his country plays for the country).
        private val busy = HashSet<Int>()
        private var d = 0

        fun start() { for (st in startSteps()) { st.compute?.invoke(); st.work() } }

        /**
         * The start of the day (the date moves on, on 1 January the season changes, then call-ups, circuits, ecosystem, nations,
         * events, patches) as steps, like [finishSteps]. National squads are named in a step per nation ([dev.uem.em.mgmt.Nations.dailySteps]);
         * steps are made as the sequence is read, each after the one before has run.
         */
        fun startSteps(): Sequence<Step> = sequence {
            // (An expansion draft that waited for you goes on without you.)
            yield(Step({ dev.uem.em.mgmt.ExpansionDraft.close(w); dev.uem.em.mgmt.ManagerHistory.note(w); w.day++; d = w.day }, name = "a new day"))
            // New Year: contracts ended the evening before, and the next season begins. The day then goes on as the new season's first.
            if (d == Season.newYear(w.season)) for (s in newYearSteps(w)) yield(turning("new year", s))
            yield(Step({ timed(0) { startSub(0) { dev.uem.em.mgmt.Academies.callUpsDaily(w) } } }, name = "call-ups"))
            yield(Step({ timed(0) { startSub(1) { dev.uem.em.mgmt.Circuits.ensure(w) } } }, name = "circuits"))
            yield(Step({ timed(0) { startSub(1) { dev.uem.em.mgmt.Circuits.ensureCountries(w) } } }, name = "circuits"))
            yield(Step.inParts("circuits") { counted(dev.uem.em.mgmt.Circuits.dailyParts(w)) { timing[0] += it; startTiming[1] += it } })
            yield(Step({ timed(0) { startSub(1) { dev.uem.em.mgmt.PastPlaces.ensure(w); dev.uem.em.mgmt.Amateur.ensure(w) } } }, name = "circuits"))
            yield(Step.inParts("amateur leagues") { counted(dev.uem.em.mgmt.Amateur.dailyParts(w)) { timing[0] += it; startTiming[1] += it } })
            yield(Step({ timed(0) { startSub(2) { dev.uem.em.comp.Ecosystem.daily(w) } } }, name = "ecosystem"))
            for (s in dev.uem.em.mgmt.Nations.dailySteps(w)) {
                val c = s.compute
                yield(Step({ timed(0) { startSub(3) { s.work() } } }, if (c == null) null else ({ timed(0) { startSub(3) { c() } } }), s.name))
            }
            // The nation you coach: offers, the squad made public before its event registers it, the federation's review.
            yield(Step({ timed(0) { startSub(3) { dev.uem.em.mgmt.NationalJobs.daily(w) } } }, name = "national team job"))
            if (w.openTrials.isNotEmpty()) yield(Step({ timed(0) { dev.uem.em.mgmt.OpenTrials.daily(w) } }, name = "open trial"))
            if (Dates.date(w.day).dayOfMonth == 1) yield(Step({ timed(0) { dev.uem.em.mgmt.LoanCheck.daily(w); if (Dates.month(w.day) == 1) w.covered.clear() } }, name = "loans"))
            // Your own cup: answers to the invitations, and the field.
            if (w.ownCups.isNotEmpty()) yield(Step({ timed(0) { dev.uem.em.mgmt.OwnCups.daily(w) } }, name = "own cup"))
            // Farewell matches: decisions, the teams a week before, and who cannot play today.
            if (w.farewells.isNotEmpty()) yield(Step({ timed(0) { dev.uem.em.mgmt.Farewells.daily(w) } }, name = "farewell matches"))
            // The week's sales of your shirt, batches that arrive, the supporters' vote.
            if (w.userOrg >= 0) yield(Step({ timed(0) { dev.uem.em.mgmt.Shirts.daily(w) } }, name = "club shop"))
            // Nobody is due twice today (settled the evening before; again here for a save made by an older version).
            yield(Step.inParts("events starting") { counted(Progress.startParts(w, d)) { timing[0] += it; startTiming[4] += it } })
            yield(Step({ timed(0) { startSub(4) { dev.uem.em.comp.Clashes.settle(w, d) } } }, name = "fixture clashes"))
            yield(Step({ timed(0) { startSub(5) { dev.uem.em.mgmt.Patches.daily(w) } } }, name = "patches"))
            yield(Step({ timed(0) { startSub(5) { dev.uem.em.sim.Composites.refresh(w) } } }, name = "lineup synergy"))
        }

        /** The next series to play today (brackets can schedule follow-ups the same day), or null when the day's play is over. */
        fun nextBatch(): Batch? { var b: Batch? = null; for (x in batchParts()) if (x != null) b = x; return b }

        /**
         * [nextBatch] in parts of a few milliseconds: null after each part, the batch at the end (or nothing at all when the
         * day's play is over). On a day with hundreds of series the lineups took a phone most of a second; the app lets
         * frames and taps in between the parts.
         */
        fun batchParts(): Sequence<Batch?> = sequence {
            var t0 = System.nanoTime()
            if (guard++ < 8) {
                val ids = w.schedule[d].orEmpty().filter { !w.fixtures[it].done }
                if (ids.isEmpty()) return@sequence
                val fixtures = ids.map { w.fixtures[it] }
                // Lineups are settled first (this writes to teams), then series run in parallel read-only.
                // Academies after the main teams (a main team may call an academy player up for the day).
                fun prio(f: Fixture): Int { val a = w.teams[f.a]; val b = w.teams[f.b]; return when { a.kind.isNotEmpty() || b.kind.isNotEmpty() || w.comps[f.compId].circuit.isNotBlank() -> 2; a.nationalOf.isNotEmpty() || b.nationalOf.isNotEmpty() || a.parentId >= 0 || b.parentId >= 0 -> 1; else -> 0 } }
                val lineups = HashMap<Int, Array<List<Int>>>()
                val notes = HashMap<Int, List<String>>()
                val others = dev.uem.em.sim.Subs.Amateurs(w)
                for (f in fixtures.sortedBy { prio(it) }) {
                    if (System.nanoTime() - t0 > Pace.PART_NS) { timing[1] += System.nanoTime() - t0; yield(null); t0 = System.nanoTime() }
                    val c = w.comps[f.compId]
                    val n = ArrayList<String>()
                    // Nobody out of position while someone who plays it is free: a roster player, else a stand-in for the day.
                    val la = dev.uem.em.sim.Subs.standIns(w, c, w.teams[f.a], withoutBusy(w, w.teams[f.a], dev.uem.em.mgmt.Supporters.lineupFor(w, c, w.teams[f.a], dev.uem.em.mgmt.Playbooks.lineup(w,f,w.teams[f.a],Lineups.ensure(w, w.teams[f.a]).toList())), busy), busy, 0, others).let { n.addAll(it.second); it.first }
                    busy.addAll(la.filter { it >= 0 })
                    val lb = dev.uem.em.sim.Subs.standIns(w, c, w.teams[f.b], withoutBusy(w, w.teams[f.b], dev.uem.em.mgmt.Supporters.lineupFor(w, c, w.teams[f.b], dev.uem.em.mgmt.Playbooks.lineup(w,f,w.teams[f.b],Lineups.ensure(w, w.teams[f.b]).toList())), busy), busy, 1, others).let { n.addAll(it.second); it.first }
                    busy.addAll(lb.filter { it >= 0 })
                    lineups[f.id] = arrayOf(la, lb)
                    notes[f.id] = n
                    // Both sides' match preparation is locked now (AI coaches plan theirs); a resumed live series was locked when it began.
                    dev.uem.em.mgmt.Prep.lock(w, f)
                }
                // Each side's bench for between-game substitutions: nobody who plays another series today, nobody on two benches.
                val benches = HashMap<Int, Array<List<Int>>>()
                val benched = HashSet<Int>()
                for (f in fixtures.sortedBy { prio(it) }) {
                    val c = w.comps[f.compId]
                    benches[f.id] = Array(2) { si ->
                        val team = w.teams[if (si == 0) f.a else f.b]
                        dev.uem.em.sim.Subs.bench(w, c, team, lineups[f.id]!![si]).filter { it !in busy && benched.add(it) }
                    }
                }
                // Series the user started live and left unfinished continue from their saved games.
                val resumed = fixtures.mapNotNull { f -> f.id.takeIf { w.unfinished(it) != null } }.toSet()
                // Full: every match on the full engines, Nations Cup qualifiers included (slowest, warmest).
                // Balanced (the default): second-tier leagues (Challengers, academies, LJL / PCS / VCS...), the regular
                // leagues of games you neither manage nor follow and Nations Cup qualifiers (hundreds of nations) use the
                // quick model; your games' top leagues, every international event and every match of your or a followed
                // team play on the full engines. Fast: the quick model for everything but the important series.
                // Important series (see [important]) are on the full engines in every mode, exactly as before replays
                // were dropped.
                val mine = myTitles(w)
                fun quick(f: Fixture) = usesQuick(w, f, mine)
                val calls = fixtures.map { f ->
                    val rec = shouldRecord(w, f); val q = quick(f); val lu = lineups[f.id]!!; val bn = benches[f.id]; val nt = notes[f.id] ?: emptyList()
                    val rs = w.unfinished(f.id)
                    Callable { SeriesSim.run(w, f, lu, record = rec, resume = rs, quick = q, bench = bn, notes = nt) }
                }
                timing[1] += System.nanoTime() - t0
                yield(Batch(calls, resumed))
            }
        }

        fun applyBatch(b: Batch, outcomes: List<SeriesOutcome>) { for (x in applyParts(b, outcomes)) Unit }

        /** [applyBatch] in parts of a few milliseconds (see [batchParts]): the results in their order, a pause wherever the caller takes one. */
        fun applyParts(b: Batch, outcomes: List<SeriesOutcome>): Sequence<Unit> = sequence {
            var t0 = System.nanoTime()
            // All of them were rated with the calibration as it is now (see StatBook.calibrate).
            val used = dev.uem.em.sim.StatBook.Used(w)
            val perTitle = HashMap<String, Int>()
            for (o in outcomes) perTitle.merge(o.fixture.titleId, 1, Int::plus)
            for (o in outcomes) {
                if (System.nanoTime() - t0 > Pace.PART_NS) { timing[1] += System.nanoTime() - t0; yield(Unit); t0 = System.nanoTime() }
                apply(w, o, used, perTitle[o.fixture.titleId] ?: 1)
            }
            if (b.resumed.isNotEmpty()) {
                if (w.beside?.fixtureId in b.resumed) w.beside = null
                if (w.live?.fixtureId in b.resumed) { w.live = w.beside; w.beside = null }
            }
            timing[1] += System.nanoTime() - t0
        }

        /**
         * One step of the end of the day. `work` changes the world (the app's main thread); `compute`, when there is
         * one, only reads it and runs first, on any thread (the app: the simulation threads, so the screens keep
         * responding while it runs). A long step has its work in [parts] too (see core.Pace): the app goes through them
         * with a pause after each; [work] does them in a row.
         */
        class Step(val work: () -> Unit, val compute: (() -> Unit)? = null, val name: String = "", val parts: (() -> Sequence<Unit>)? = null) {
            companion object {
                fun inParts(name: String, parts: () -> Sequence<Unit>) = Step({ parts().runAll() }, null, name, parts)
            }
        }

        /** [parts], with the time each takes handed to [add] (profiling). */
        private fun counted(parts: Sequence<Unit>, add: (Long) -> Unit): Sequence<Unit> = sequence {
            val all = parts.iterator()
            while (true) {
                val t = System.nanoTime(); val more = all.hasNext(); add(System.nanoTime() - t)
                if (!more) break
                yield(all.next())
            }
        }

        /**
         * The end of the day as separate steps (daily, then each monthly and weekly part, the market, the season's
         * end), in the order [finish] runs them. The app pauses between them so no single step holds the screens for
         * long; on a weekly day that used to be one block of several hundred milliseconds on a phone.
         */
        fun finishSteps(): List<Step> {
            val out = ArrayList<Step>()
            fun step(name: String, f: () -> Unit) = out.add(Step(f, name = name))
            step("daily") { timed(2) { daily(w) } }
            if (w.ownCups.isNotEmpty()) step("own cup") { timed(2) { dev.uem.em.mgmt.OwnCups.evening(w) } }
            for (job in w.missions.asReversed()) {
                if (job.complete || job.due>d) continue
                var ids = emptyList<Int>()
                out.add(Step(work={ dev.uem.em.mgmt.Missions.deliver(w,job,ids) },
                    compute={ ids=dev.uem.em.mgmt.Missions.search(w,job) },name="scouting assignment"))
            }
            if (Dates.month(d)==7 && Dates.dom(d)==1) {
                var cups = emptyList<dev.uem.em.mgmt.YouthCup>()
                out.add(Step(work={ dev.uem.em.mgmt.YouthNations.publish(w,cups) },
                    compute={ cups=dev.uem.em.mgmt.YouthNations.play(w) },name="youth championships"))
            }
            if (Dates.month(d)==4 && Dates.dom(d)==1) {
                var rows = emptyList<dev.uem.em.mgmt.TrialResult>()
                out.add(Step(work={ dev.uem.em.mgmt.YouthTrials.publish(w,rows) },
                    compute={ rows=dev.uem.em.mgmt.YouthTrials.evaluate(w) },name="youth trials"))
            }
            if (Dates.dom(d) == 1) {
                for (part in dev.uem.em.mgmt.Development.monthlySteps(w)) step("development") { timed(3) { sub(0) { part() } } }
                step("economy") { timed(3) { sub(1) { dev.uem.em.mgmt.Economy.monthTick(w) } } }
                out.add(Step.inParts("staff") { counted(dev.uem.em.mgmt.Staffing.monthlyParts(w)) { timing[3] += it; subTiming[2] += it } })
                if ((Dates.month(d) == 9 || Dates.month(d) == 12) && Dates.year(d) == w.season) step("staff") { timed(3) { dev.uem.em.mgmt.Market.contractReminders(w); dev.uem.em.mgmt.Staffing.reminders(w) } }
                step("deals") { timed(3) { sub(3) { dev.uem.em.mgmt.Deals.monthly(w); dev.uem.em.mgmt.Imports.monthly(w) } } }
                step("supporters") { timed(3) { sub(4) { dev.uem.em.mgmt.Supporters.monthly(w) } } }
                step("amateur ladders") { timed(3) { sub(5) { dev.uem.em.mgmt.SoloQueue.monthlyAmateurs(w) } } }
            }
            if (Dates.dow(d) == 1) {
                var page: BoxStore.NewPage? = null
                out.add(Step(work = { timed(3) { sub(6) { page?.let { BoxStore.settle(w, it) } } } },
                    compute = { timed(3) { sub(6) { page = BoxStore.writePage(w) } } }, name = "box score paging"))
                step("weekly development") { timed(3) { sub(7) { dev.uem.em.mgmt.Development.weekly(w); dev.uem.em.mgmt.Peaks.weekly(w) } } }
                out.add(Step.inParts("mentoring") { counted(dev.uem.em.mgmt.Mentoring.weeklyParts(w)) { timing[3] += it; subTiming[8] += it } })
                step("ambitions") { timed(3) { sub(9) { dev.uem.em.mgmt.Ambitions.ensure(w) } } }
                out.add(Step.inParts("ambitions") { counted(dev.uem.em.mgmt.Ambitions.weeklyParts(w)) { timing[3] += it; subTiming[9] += it } })
                step("import limits") { timed(3) { sub(9) { dev.uem.em.mgmt.Imports.review(w) } } }
                step("breaks") { timed(3) { sub(10) { dev.uem.em.mgmt.Extras.weeklyBreaks(w) } } }
                step("scouting") { timed(3) { sub(11) { dev.uem.em.mgmt.Extras.weeklyScouting(w) } } }
                // Scrims: the teams' week and the pairings, then the blocks played (reading the world only), then
                // their results applied: the same as Deals.weeklyScrims in one go.
                var week: dev.uem.em.mgmt.Scrims.Week? = null
                step("scrims") { timed(3) { sub(12) { dev.uem.em.mgmt.Deals.scrimLoads(w); week = dev.uem.em.mgmt.Scrims.plan(w) } } }
                out.add(Step(work = {}, compute = { timed(3) { sub(12) { week?.let { dev.uem.em.mgmt.Scrims.play(w, it) } } } }, name = "scrims (played)"))
                out.add(Step.inParts("scrims (results)") { counted(week?.let { dev.uem.em.mgmt.Scrims.applyParts(w, it) } ?: emptySequence()) { timing[3] += it; subTiming[12] += it } })
                out.add(Step.inParts("solo queue") { counted(dev.uem.em.mgmt.SoloQueue.weeklyParts(w)) { timing[3] += it; subTiming[13] += it } })
                step("solo queue") { timed(3) { sub(13) { Caches.week(w) } } }
                step("commerce") { timed(3) { sub(14) { dev.uem.em.mgmt.Commerce.weekly(w) } } }
            }
            out.add(Step.inParts("market") { counted(dev.uem.em.mgmt.Market.dailyParts(w)) { timing[4] += it } })
            step("market") { timed(4) { dev.uem.em.mgmt.Roles.daily(w); dev.uem.em.mgmt.Mentoring.trials(w) } }
            // Every club's lineup follows its roster of today.
            out.add(Step.inParts("club lineups") { counted(dev.uem.em.mgmt.Extras.lineupParts(w)) { timing[4] += it } })
            if (Dates.dow(d) == 1) {
                var alerts=emptyList<dev.uem.em.mgmt.DirectoryWatch.Update>()
                if (w.directoryWatches.any { it.alerts }) out.add(Step(
                    work={ dev.uem.em.mgmt.DirectoryWatch.apply(w,alerts) },
                    compute={ alerts=dev.uem.em.mgmt.DirectoryWatch.changes(w) },name="search alerts"))
                var stories = emptyList<News>()
                out.add(Step({ w.news.addAll(stories) }, compute = { stories = dev.uem.em.mgmt.Headlines.weekly(w) }, name = "weekly recap"))
            }
            // The first win, title or world championship of a club of yours that came up from the amateur leagues.
            for (up in dev.uem.em.mgmt.Pioneers.due(w)) {
                var seen: dev.uem.em.mgmt.Pioneers.View? = null
                out.add(Step(work = { dev.uem.em.mgmt.Pioneers.note(w, up, seen) }, compute = { seen = dev.uem.em.mgmt.Pioneers.read(w, w.teams[up.teamId]) }, name = "club firsts"))
            }
            // Tomorrow's series are all drawn now: no team plays two of them.
            step("fixture clashes") { timed(5) { dev.uem.em.comp.Clashes.settle(w, d + 1) } }
            // The season's end, in its own steps. The season itself changes on 1 January (see [startSteps]).
            if (d == Season.endDay(w.season)) for (s in seasonEndSteps(w)) out.add(turning("season end", s))
            return out
        }

        /** A step of the season's end or of New Year, named and timed as such. */
        private fun turning(label: String, s: Step): Step {
            val c = s.compute; val ps = s.parts
            return if (ps != null) Step.inParts("$label: ${s.name}") { counted(ps()) { timing[5] += it } }
                else Step({ timed(5) { s.work() } }, if (c == null) null else ({ timed(5) { c() } }), "$label: ${s.name}")
        }

        fun finish() { for (st in finishSteps()) { st.compute?.invoke(); st.work() } }
    }

    /** A lineup without players already playing another series today: each is replaced by the best free roster player for the position. */
    private fun withoutBusy(w: World, team: dev.uem.em.model.Team, lineup: List<Int>, busy: Set<Int>): List<Int> {
        if (lineup.none { it in busy }) return lineup
        val t = Catalogue.get(team.titleId)
        val out = lineup.toMutableList()
        for (i in out.indices) {
            if (out[i] !in busy) continue
            val role = t.lineupRoles.getOrNull(i) ?: continue
            // Someone who plays the position (main, then second) first; only then anyone else on the roster.
            out[i] = team.roster.filter { it !in busy && it !in out && Lineups.available(w, w.players[it], team) }
                .minWithOrNull(compareBy<Int>({ posTier(w.players[it], role.id) }, { -dev.uem.em.sim.Ratings.effectiveness(w.players[it], t, role) }))
                ?: standIn(w, team, role, busy, out) ?: -1
        }
        return out
    }

    private fun posTier(p: dev.uem.em.model.Player, role: String) = if (p.roles.firstOrNull() == role) 0 else if (p.roles.getOrNull(1) == role) 1 else 2

    /**
     * No free roster player: an available unsigned player stands in for the day, one who plays the position
     * first. A national team only ever takes a player of its nationality (first or second).
     */
    private fun standIn(w: World, team: dev.uem.em.model.Team, role: dev.uem.em.titles.RoleDef, busy: Set<Int>, taken: List<Int>): Int? {
        val t = Catalogue.get(team.titleId)
        val nat = team.nationalOf
        val pool = w.players.filter { it.titleId == team.titleId && it.teamId < 0 && !it.retired && it.id !in busy && it.id !in taken && Lineups.available(w, it) &&
            (nat.isEmpty() || nat in it.nats()) }
        return pool.minWithOrNull(compareBy<dev.uem.em.model.Player>({ posTier(it, role.id) }, { -dev.uem.em.sim.Ratings.effectiveness(it, t, role) }))?.id
    }

    /** Apply one series: fixture result, player and competition stats, learning, Elo, competition progress. */
    /** Apply a series result (also used for a series you played live). */
    fun apply(w: World, o: SeriesOutcome, used: dev.uem.em.sim.StatBook.Used? = null, batch: Int = 1) {
        val f = o.fixture
        // A result is applied once: stats, prize money, Elo and progress are never counted twice.
        if (f.done) return
        val t = Catalogue.get(f.titleId)
        val c = w.comps[f.compId]
        val teamIds = intArrayOf(f.a, f.b)
        f.done = true
        f.winner = teamIds[o.winner]
        f.scoreA = o.wins[0]
        f.scoreB = o.wins[1]
        f.mvp = o.mvp
        val nStats = t.stats.size
        c.unpackStats()
        if (dev.uem.em.mgmt.Farewells.isMatch(c)) { farewell(w, o, f, c, t); return }
        dev.uem.em.mgmt.Spoilers.cover(w, f)
        val restricted=t.id=="hok" && dev.uem.em.comp.Fearless.locksPicks(dev.uem.em.comp.Fearless.played(t,c))
        for (g in o.record.games) for ((li, l) in g.lines.withIndex()) {
            val p = w.players[l.playerId]
            val tid = teamIds[l.team]
            val won = l.team == g.winner
            val sl = p.stats.openLine(w.season, t.id, tid) ?: SeasonLine(w.season, t.id, tid, s = DoubleArray(nStats)).also { p.stats.add(it) }
            sl.gp++
            if (won) sl.w++ else sl.l++
            sl.ratingSum += l.rating
            for (i in 0 until nStats) sl.s[i] += l.s[i]
            dev.uem.em.mgmt.Milestones.played(w, p, tid, won,
                l.s.getOrNull(t.statIndex["k"] ?: -1)?.toInt() ?: 0, sl.gp == 1)
            // Early-game and objective totals after the game's statistics (MOBAs, see sim.Early).
            if (t.isMoba) sl.s = dev.uem.em.sim.Early.add(t, g, li, sl.s)
            tally(c, f, t, g, li, tid)
            if (g.grenade.isNotEmpty()) p.utilityTotals=dev.uem.em.sim.UtilityLedger.add(p.utilityTotals,g.grenade,li,
                l.s.getOrNull(t.statIndex["util"] ?: -1)?.toInt() ?: 0)
            if (g.duels.isNotEmpty()) p.riverDuels=dev.uem.em.sim.River.read(p.riverDuels,g.duels,p.id)
            // Learning by playing.
            val learn = 0.5 + p.attrs[Attrs.LEARNING] / 100
            p.profTitle[t.id] = clamp((p.profTitle[t.id] ?: 0.0) + 0.12 * learn * (1 - (p.profTitle[t.id] ?: 0.0) / 105), 0.0, 100.0)
            val rk = "${t.id}:${l.roleId}"
            p.profRole[rk] = clamp((p.profRole[rk] ?: 0.0) + 0.15 * learn * (1 - (p.profRole[rk] ?: 0.0) / 105), 0.0, 100.0)
            val specialist=t.id=="valorant" && l.charId.isNotEmpty() &&
                dev.uem.em.mgmt.Prep.effective(w,f,l.team)?.calls?.get("agent/${g.mapId}/${t.lineup.indexOf(l.roleId)}")==l.charId
            if (l.charId.isNotEmpty()) p.profChar[l.charId] = clamp((p.profChar[l.charId] ?: 10.0) + (if (specialist || (restricted && g !== o.record.games.first())) .9 else .6) * learn * (1 - (p.profChar[l.charId] ?: 10.0) / 105), 0.0, 100.0)
            if (t.maps.size > 1) p.profMap[g.mapId] = clamp((p.profMap[g.mapId] ?: 20.0) + 0.4 * learn * (1 - (p.profMap[g.mapId] ?: 20.0) / 105), 0.0, 100.0)
            p.form = clamp(p.form * 0.85 + (l.rating - 1) * 6, -10.0, 10.0)
            p.fatigue = clamp(p.fatigue + (4 - p.attrs[Attrs.STAMINA] / 50) * (if (g.duration > 2400) 1.4 else 1.0), 0.0, 100.0)
        }
        // The edition's play of the split / event: its standout single-game performance so far.
        dev.uem.em.mgmt.Plays.consider(w, c, f, o.record.games, teamIds)
        // Rounds by map (map library) and team records by map.
        dev.uem.em.mgmt.Study.remember(w,f,o.record.games)
        dev.uem.em.mgmt.MapPools.record(w, t, o.record.games, teamIds)
        // Character usage this season (tier lists): games, wins, bans; per map for shooters.
        for (g in o.record.games) {
            for (l in g.lines) if (l.charId.isNotEmpty()) {
                for (key in listOfNotNull("${w.season}|${l.charId}", if (!t.isMoba) "${w.season}|${g.mapId}|${l.charId}" else null)) {
                    val a = w.charStats.getOrPut(key) { IntArray(3) }
                    a[0]++
                    if (l.team == g.winner) a[1]++
                }
            }
            for (b in g.bans) w.charStats.getOrPut("${w.season}|$b") { IntArray(3) }[2]++
            // The same on the game's current patch (archived into the patch when the next one comes).
            for (l in g.lines) if (l.charId.isNotEmpty()) for (key in listOfNotNull(l.charId, "${l.charId}@${l.roleId}", if (!t.isMoba) "${g.mapId}|${l.charId}" else null)) {
                val a = w.patchRun.getOrPut("${t.id}|$key") { IntArray(3) }
                a[0]++
                if (l.team == g.winner) a[1]++
            }
            for (b in g.bans) w.patchRun.getOrPut("${t.id}|$b") { IntArray(3) }[2]++
        }
        // Ratings: every position's average stays level through meta changes.
        dev.uem.em.sim.StatBook.calibrate(w, t, o.record.games, o.quick, used)
        // Series MVPs: every position near an equal share over a season.
        dev.uem.em.sim.StatBook.tallyMvp(w, t, o.record.games, o.mvp, batch)
        // What each team showed: the next opponents' drafts read it (MOBAs with a ban / pick draft).
        if (t.isMoba && t.draft.mode == "sequential") for (s in 0..1) if (teamIds[s] >= 0) dev.uem.em.sim.SeriesIntel.remember(w.teams[teamIds[s]].shown, o.record.games, s)
        if (o.mvp >= 0) {
            w.players[o.mvp].stats.openLine(w.season, t.id)?.let { it.mvps++ }
            tallyMvp(c, f, o.mvp)
        }
        // Elo.
        val ta = w.teams[f.a]
        val tb = w.teams[f.b]
        val ea = 1 / (1 + 10.0.pow((tb.elo - ta.elo) / 400))
        f.winnerOdds = (1000 * (if (o.winner == 0) ea else 1-ea)).roundToInt().coerceIn(1,999)
        dev.uem.em.mgmt.ManagerRecord.win(w,f)
        val margin = kotlin.math.abs(o.wins[0] - o.wins[1]).toDouble() / maxOf(1, o.wins[0] + o.wins[1])
        val dlt = 24 * (1 + margin * 0.3) * ((if (o.winner == 0) 1.0 else 0.0) - ea)
        ta.elo = (ta.elo + dlt).roundToInt().toDouble()
        tb.elo = (tb.elo - dlt).roundToInt().toDouble()
        BoxStore.put(w, o.record)
        // Your coach's substitutions in a series you did not play live.
        for ((gn, g) in o.record.games.withIndex()) for (n in g.subs.mapNotNull { dev.uem.em.sim.Subs.parse(it) }) {
            if (n.reason == "coach" || n.reason in dev.uem.em.sim.Subs.BEFORE || !w.isMine(teamIds[n.side])) continue
            w.inbox.add(dev.uem.em.model.Message(w.day, "Head coach", "Substitution: ${w.players[n.inPid].handle}",
                "Game ${gn + 1} against ${w.teams[teamIds[1 - n.side]].name}: " + dev.uem.em.sim.Subs.describe(w, t, n) + "."))
        }
        dev.uem.em.mgmt.Extras.afterSeries(w, f.id, o.record.games.flatMap { g -> g.lines.map { it.playerId } }.toSet())
        dev.uem.em.mgmt.Deals.afterSeries(w, f)
        Progress.onFixtureDone(w, f)
    }

    /** A player's game in the competition's totals and in the stage's own (stage MVPs, the stats range). */
    private fun tally(c: dev.uem.em.model.Competition, f: Fixture, t: dev.uem.em.titles.TitleDef, g: dev.uem.em.model.GameRecord, li: Int, team: Int) {
        val l = g.lines[li]; val n = t.stats.size
        for (cs in listOf(c.pstats.getOrPut(l.playerId) { CompStats(team, v = DoubleArray(n)) }, c.stageStats.getOrPut(f.stageIdx * dev.uem.em.model.STAGE_KEY + l.playerId) { CompStats(team, v = DoubleArray(n)) })) {
            cs.gp++
            if (l.team == g.winner) cs.w++
            cs.r += l.rating
            cs.teamId = team
            for (i in 0 until n) cs.v[i] += l.s[i]
            if (t.isMoba) cs.v = dev.uem.em.sim.Early.add(t, g, li, cs.v)
        }
    }
    private fun tallyMvp(c: dev.uem.em.model.Competition, f: Fixture, mvp: Int) {
        c.pstats[mvp]?.let { it.m++ }
        c.stageStat(f.stageIdx, mvp)?.let { it.m++ }
    }

    /**
     * A farewell match (mgmt.Farewells): its result, its own statistics and the box score, and nothing else. No career statistics, no Elo, nothing learnt, nobody
     * tired or hurt, and the season's hero statistics do not know it.
     */
    private fun farewell(w: World, o: SeriesOutcome, f: Fixture, c: dev.uem.em.model.Competition, t: dev.uem.em.titles.TitleDef) {
        for (g in o.record.games) for (li in g.lines.indices) tally(c, f, t, g, li, if (g.lines[li].team == 0) f.a else f.b)
        if (o.mvp >= 0) tallyMvp(c, f, o.mvp)
        BoxStore.put(w, o.record)
        Progress.onFixtureDone(w, f)
    }

    private fun daily(w: World) {
        // Performance coaches: faster recovery (up to about +0.8 a day).
        val extra = DoubleArray(w.teams.size)
        for (team in w.teams) if (team.active) {
            if (team.staffIds.isNotEmpty()) extra[team.id] = 0.012 * (dev.uem.em.mgmt.Staffing.fitness(w, team) - 30).coerceAtLeast(0.0)
            if (team.parentId>=0) extra[team.id] += (team.academyPlan?.housing ?: 0)*.12
        }
        for (p in w.players) {
            if (p.retired) continue
            if (p.fatigue > 0) p.fatigue = maxOf(0.0, p.fatigue - (2.5 + p.attrs[Attrs.idxRecovery] / 40 + (if (p.teamId >= 0) extra[p.teamId] else 0.0)))
            p.form *= 0.98
        }
    }

    /**
     * 22 November, the competitions are over: the season's awards, its review and the board's verdict. Nobody joins or leaves a
     * club until New Year ([newYearSteps]), so every page still shows the rosters that played the season.
     */
    fun seasonEndSteps(w: World): List<DayRun.Step> {
        val out = ArrayList<DayRun.Step>()
        fun step(name: String, f: () -> Unit) = out.add(DayRun.Step(f, name = name))
        out.add(DayRun.Step.inParts("awards") { dev.uem.em.mgmt.Career.awardParts(w) })
        step("season review") {
            dev.uem.em.mgmt.Extras.seasonReview(w)
            w.news.add(News(w.day, "The ${w.season} season is over", "The rosters stay as they are until the year ends. Contracts end on 31 December; on 1 January the ${w.season + 1} season and the transfer window begin."))
        }
        step("board") { dev.uem.em.mgmt.Career.seasonEnd(w) }
        // Organisations with several teams look at each of them; some give one up at the end of the year.
        out.add(DayRun.Step.inParts("teams given up") { dev.uem.em.mgmt.Exits.reviewParts(w) })
        // Countries that could have a league of their own, leagues that need each other: talks, and what is agreed for 1 January.
        for (id in w.titles) step("league talks") { dev.uem.em.comp.Unions.review(w, id); dev.uem.em.comp.Leagues.grow(w, id) }
        return out
    }

    /**
     * 1 January, the next season begins (history, promotions, contracts, roster upkeep, the calendar), as steps in their order:
     * the app runs them between frames like the rest of a day, so every screen stays usable (it used to be one block of a few
     * seconds on a phone, behind a page that blocked the game). Run in a row they do what the one block did; the shared draws
     * ([rng]) and the leagues' sizes are taken in the first step. (Until 24 Dec 2026 all of this happened on 22 November.)
     */
    fun newYearSteps(w: World): List<DayRun.Step> {
        val out = ArrayList<DayRun.Step>()
        fun step(name: String, f: () -> Unit) = out.add(DayRun.Step(f, name = name))
        fun parts(name: String, f: () -> Sequence<Unit>) = out.add(DayRun.Step.inParts(name, f))
        lateinit var rng: dev.uem.em.core.Rng
        lateinit var seats: HashMap<Int, Int>
        step("coaching trees") { dev.uem.em.mgmt.CoachingTree.teach(w) }
        step("team histories") {
            // This season's competitions of each league, in their order (one pass, not one per team).
            val byLeague = HashMap<Int, ArrayList<dev.uem.em.model.Competition>>()
            for (c in w.comps) if (c.season == w.season && c.leagueId >= 0) byLeague.getOrPut(c.leagueId) { ArrayList() }.add(c)
            for (team in w.teams) {
                if (!team.active) continue
                // Every active team keeps its end-of-season roster (team page → Past rosters).
                if (team.leagueId < 0) { team.history.add(TeamSeason(w.season, -1, 0, 0, 0, team.elo, team.roster.toIntArray())); continue }
                val comps = byLeague[team.leagueId].orEmpty()
                val split3 = comps.lastOrNull()
                val pos = split3?.placements?.indexOf(team.id)?.plus(1) ?: 0
                val lines = comps.flatMap { it.stages.flatMap { s -> s.standings.filter { r -> r.teamId == team.id } } }
                team.history.add(TeamSeason(w.season, team.leagueId, pos, lines.sumOf { it.w }, lines.sumOf { it.l }, team.elo, team.roster.toIntArray()))
            }
            rng = dev.uem.em.core.Rng.derive(w.seed, "rollover", w.season)
            seats = w.leagues.associateTo(HashMap()) { it.id to it.teamIds.size }
        }
        // The luxury tax of the season (before clubs move between leagues).
        step("luxury tax") { dev.uem.em.mgmt.SalaryCap.seasonEnd(w) }
        step("promotions") { Season.applyPromotions(w) }
        parts("circuits") { dev.uem.em.mgmt.Circuits.seasonEndParts(w) }
        // National amateur leagues: prospects grow, clubs fold or are founded, scenes move towards turning professional (or back).
        parts("amateur seasons on file") { dev.uem.em.mgmt.Yearbooks.closeParts(w) }
        parts("amateur leagues") { dev.uem.em.mgmt.Amateur.seasonEndParts(w) }
        step("residency") { dev.uem.em.mgmt.Extras.residency(w) }
        // A relegation may cost you the job even after the board's review.
        step("board") { dev.uem.em.mgmt.Career.verdict(w) }
        // Expensive rosters that failed may be blown up (by each organisation's strategy).
        step("ambitions") { dev.uem.em.mgmt.Ambitions.ensure(w); dev.uem.em.mgmt.Ambitions.seasonReview(w, rng) }
        // The season's last peak (club rosters), before the off-season swing.
        step("peaks") { dev.uem.em.mgmt.Peaks.weekly(w) }
        // The schedule is built before market and youth moves run. The last chunk
        // therefore includes any entries added since we built it.
        fun chunks(label: String, size: () -> Int, block: Int, work: (IntRange) -> Unit) {
            val planned = maxOf(1, size())
            for (first in 0 until planned step block) step(label) {
                val end = if (first + block >= planned) size() else minOf(first + block, size())
                work(first until end)
            }
        }
        chunks("yearly ratings", { w.players.size }, 800) { ids ->
            for (i in ids) {
                val p = w.players[i]
                if (!p.retired) { p.caHistory.add(p.ca.toFloat()); dev.uem.em.mgmt.Yearly.snapshot(w, p) }
            }
        }
        step("yearly staff ratings") { for (s in w.staff) dev.uem.em.mgmt.StaffYearly.snapshot(w, s) }
        val swing by lazy { dev.uem.em.mgmt.Swings.SeasonPass(w) }
        chunks("swing outlook", { w.players.size }, 800) { swing.measure(it) }
        chunks("rating swings", { w.players.size }, 800) { swing.applyChanges(it) }
        step("rating news") { swing.publish() }
        step("annual valuation") { dev.uem.em.mgmt.Planning.capture(w) }
        step("regional youth development") { dev.uem.em.mgmt.Pipeline.review(w) }
        step("prestige") { dev.uem.em.comp.Prestige.update(w, w.season) }
        step("prize money") { dev.uem.em.comp.Prizes.rollover(w); dev.uem.em.mgmt.Audience.rollover(w) }
        step("new season") {
            w.season++
            if (w.yearStart == 0) w.yearStart = w.season
            // The new season's ratings after the swing: its first peak.
            dev.uem.em.mgmt.Peaks.weekly(w)
            // Each league's salary cap and rules for the new season (renewals below already follow them).
            dev.uem.em.mgmt.SalaryCap.plan(w, w.season)
        }
        // Old box scores and 2D replays the settings no longer keep (Settings → Save old box scores).
        var old: BoxRetention.Plan? = null
        out.add(DayRun.Step(work = { old?.let { BoxRetention.settle(w, it) } },
            compute = { old = runCatching { BoxRetention.plan(w).also { BoxRetention.edit(w, it) } }.getOrNull() }, name = "box scores"))
        // Map pool changes announced by last season's major patches come into force.
        step("map pools") { dev.uem.em.mgmt.MapPools.rollover(w); dev.uem.em.mgmt.MapPools.prune(w) }
        step("solo queue") { dev.uem.em.mgmt.SoloQueue.rollover(w) }
        step("loans and pre-contracts") { dev.uem.em.mgmt.Deals.returnLoans(w); dev.uem.em.mgmt.Deals.executePreContracts(w) }
        step("division sales") { dev.uem.em.mgmt.Divisions.settle(w) }
        // Organisations with the means start teams in games they were not in.
        parts("new divisions") { dev.uem.em.mgmt.Expansion.winterParts(w, seats) }
        // What nobody bought closes, or goes to a team of the past.
        step("teams given up") { dev.uem.em.mgmt.Exits.settle(w) }
        step("academies given up") { dev.uem.em.mgmt.Academies.giveUp(w) }
        parts("contracts") { dev.uem.em.mgmt.Market.seasonEndParts(w, rng) }
        // Clubs whose season of grace is over and still over their import limit lose the extra imports.
        step("import limits") { dev.uem.em.mgmt.Imports.enforce(w) }
        step("retirements") { dev.uem.em.mgmt.CareerChoices.winter(w, rng) }
        // Staff: growth, reputation, contracts, the coaching carousel; retired players may join the staff.
        step("cross-game moves") { dev.uem.em.mgmt.GameChanges.winter(w) }
        step("staff contracts") { dev.uem.em.mgmt.Staffing.staffContracts(w, rng) }
        parts("coaching moves") { dev.uem.em.mgmt.Staffing.coachingMoves(w, rng) }
        chunks("staff hiring", { w.teams.size }, 80) { dev.uem.em.mgmt.Staffing.fillClubs(w, rng, it) }
        step("staff pool") { dev.uem.em.mgmt.Staffing.pool(w, rng) }
        // Everybody who stops has said so: clubs plan a last evening with the ones who meant most to them.
        step("farewell matches") { dev.uem.em.mgmt.Farewells.winter(w) }
        step("club shop") { dev.uem.em.mgmt.Shirts.newYear(w) }
        parts("youth intake") { dev.uem.em.mgmt.Career.youthParts(w) }
        // The most promising amateurs of each game become full players (scouts, academies and national teams can see them).
        parts("amateur showcase") { dev.uem.em.mgmt.Amateur.showcaseParts(w) }
        step("academies founded") { dev.uem.em.mgmt.Academies.aiFound(w) }
        // National and regional leagues that came with a later version join an older career, once.
        parts("new leagues") { dev.uem.em.gen.WorldGen.joinLeagues(w) }
        step("new teams' first players") { dev.uem.em.mgmt.Expansion.squads(w, rng) }
        parts("rosters") { fillParts(w) }
        // Your teams too: a lineup left short by contracts ending (or a hard salary cap) is covered at once.
        step("your rosters") { dev.uem.em.mgmt.Market.coverUserRosters(w) }
        step("succession") { dev.uem.em.mgmt.Mentoring.aiSuccession(w) }
        // Second teams follow their clubs between leagues (academy leagues).
        chunks("position training", { w.teams.size }, 100) { ids ->
            for (i in ids) dev.uem.em.mgmt.CareerChoices.consider(w, w.teams[i])
        }
        step("academy leagues") { dev.uem.em.mgmt.Academies.ensureLeagues(w) }
        // Lower leagues keep their number of clubs (promotion across several lower leagues, second teams moving).
        step("lower leagues") { dev.uem.em.mgmt.Circuits.rebalance(w, seats) }
        // Amateur scenes that turn professional (or back) do so before the calendar is drawn.
        step("amateur reforms") { dev.uem.em.mgmt.Amateur.reform(w) }
        // Countries leave a shared league, leagues join or part again, as agreed in November.
        for (id in w.titles) step("leagues join and part") { dev.uem.em.comp.Unions.carryOut(w, id) }
        // Academies left short by contracts ending refill from the solo queue ladders (young players only), once it is known which clubs go on.
        val scouting by lazy { dev.uem.em.mgmt.Academies.scoutPass(w, rng, perDay = 8) }
        chunks("academy scouting", { w.teams.size }, 80) { scouting(it) }
        parts("calendar") { Season.planParts(w, w.season) }
        step("league rules") { dev.uem.em.mgmt.SalaryCap.plan(w, w.season) }
        step("circuit calendar") { dev.uem.em.mgmt.Circuits.plan(w, w.season) }
        step("amateur enrolment") { dev.uem.em.mgmt.Amateur.enroll(w) }
        for (id in w.titles) step("amateur calendar") { dev.uem.em.mgmt.Amateur.plan(w, id, w.season) }
        step("custom competitions") { dev.uem.em.comp.CustomComps.rollover(w) }
        // Clubs over their import limit as the season begins (new limits, promotions) get the season to get within it.
        step("import review") { dev.uem.em.mgmt.Imports.review(w) }
        step("preview") {
            // A club of yours that came down to the amateur leagues plays on with the players who stay, on agreements.
            for (id in w.orgs.getOrNull(w.userOrg)?.teams.orEmpty()) w.teams[id].let { if (dev.uem.em.mgmt.AmateurJobs.runs(w, it)) dev.uem.em.mgmt.AmateurJobs.agreements(w, it) }
            if (!w.sacked) dev.uem.em.mgmt.Career.setupBoard(w)
            dev.uem.em.mgmt.Extras.seasonPreview(w)
            w.news.add(News(w.day, "Season ${w.season} begins", "The ${w.season} calendar is out: three splits, First Stand, MSI and Worlds. The transfer window is open until the day before each league's first match."))
        }
        step("schedule") { w.rebuildSchedule() }
        // Events, news, solo queue weeks and national squads from two seasons ago are packed from now on; players' lines of the season
        // just finished at once (only this season's lines change).
        chunks("season lines", { w.players.size }, 800) { dev.uem.em.model.SeasonLines.packAll(w, it) }
        step("packing") { dev.uem.em.model.CompPacking.packOld(w); dev.uem.em.model.NewsArchive.packOld(w); dev.uem.em.model.SoloArchive.packOld(w); dev.uem.em.model.SquadArchive.packOld(w) }
        return out
    }

    /** Teams short of players sign the best available free agents of their title (stage-1 market). */
    fun fillRosters(w: World) = fillParts(w).runAll()

    /**
     * The free agent a club takes for a position nobody on its roster plays: the best one, or one hardly weaker whose skills complete
     * the players it has (see LineupFit.worth). [pool] is the game's free agents, the best first.
     */
    private fun completing(w: World, team: Team, role: String, pool: List<Player>, fits: (Player) -> Boolean): Player? {
        val best = ArrayList<Player>()
        for (p in pool) {
            if (best.size >= 6 || (best.isNotEmpty() && p.ca < best[0].ca - 2.5)) break
            if (p.roles[0] == role && fits(p)) best.add(p)
        }
        if (best.size < 2) return best.firstOrNull()
        val t = Catalogue.get(team.titleId)
        val left = team.roster.mapNotNull { w.players.getOrNull(it) }.sortedByDescending { it.ca }.toMutableList()
        val lineup = t.lineupRoles.map { r -> left.firstOrNull { it.roles[0] == r.id }?.also { left.remove(it) }?.id ?: -1 }
        val fit = dev.uem.em.sim.LineupFit.of(w, team, lineup) ?: return best[0]
        val slot = lineup.indices.firstOrNull { lineup[it] < 0 && t.lineupRoles[it].id == role } ?: return best[0]
        return best.maxByOrNull { it.ca + fit.worth(it, slot) }
    }

    /** [fillRosters] in parts (see [Pace]): team by team. */
    private fun fillParts(w: World): Sequence<Unit> = sequence {
        val pace = Pace()
        val free = w.players.filter { dev.uem.em.mgmt.Deals.free(it) }.groupBy { it.titleId }.mapValues { (_, v) -> v.sortedByDescending { it.ca }.toMutableList() }
        for (i in w.teams.indices) {
            val team = w.teams[i]
            if (pace.due()) { yield(Unit); pace.go() }
            // Academies are not filled from the free agents (players whose contracts just ended): they sign young
            // players off the solo queue ladders (Academies.scoutDaily).
            if (!team.active || w.isUserTeam(team.id) || team.nationalOf.isNotEmpty() || team.kind.isNotEmpty() || team.parentId >= 0) continue
            val t = Catalogue.get(team.titleId)
            val pool = free[team.titleId] ?: continue
            // Every position covered by a player whose main role it is first, then one substitute: a backup at the
            // thinnest position who is content to be one (never a star signed to sit behind a weaker starter).
            while (pool.isNotEmpty()) {
                val have = team.roster.map { w.players[it].roles[0] }.toSet()
                val need = t.lineup.firstOrNull { it !in have }
                if (need == null && team.roster.size >= t.teamSize + 1) break
                if (need != null && team.roster.size >= t.teamSize + 4) break
                if (need != null && dev.uem.em.mgmt.Academies.aiPromote(w, team)) continue
                // Only players the league's import limit allows (the whole roster counts).
                val fits = dev.uem.em.mgmt.Imports.fitter(w, team)
                val pick = if (need != null) completing(w, team, need, pool, fits) ?: pool.firstOrNull { it.roles.getOrNull(1) == need && fits(it) } ?: pool.firstOrNull { fits(it) } ?: break
                else {
                    val depth = t.lineup.minByOrNull { r -> team.roster.count { w.players[it].roles[0] == r } * 100 + (team.lineup.getOrNull(t.lineup.indexOf(r))?.let { w.players.getOrNull(it)?.ca } ?: 0.0) } ?: t.lineup[0]
                    val starter = team.lineup.getOrNull(t.lineup.indexOf(depth))?.let { w.players.getOrNull(it) }
                    pool.firstOrNull { it.roles[0] == depth && (starter == null || it.ca <= starter.ca + 1) && fits(it) && dev.uem.em.mgmt.Ambitions.benchRefusal(w, it, team) == null }
                        ?: pool.firstOrNull { (it.roles[0] == depth || it.roles.getOrNull(1) == depth) && fits(it) && dev.uem.em.mgmt.Ambitions.benchRefusal(w, it, team) == null } ?: break
                }
                pool.remove(pick)
                pick.teamId = team.id
                dev.uem.em.mgmt.Imports.onJoin(w, pick, team)
                pick.contractEnd = w.season + 1
                pick.salary = (t.baseSalary * Math.pow(maxOf(20.0, pick.ca) / 70, 4.0) / 100).roundToInt() * 100.0
                team.roster.add(pick.id)
                dev.uem.em.mgmt.Holds.onJoin(w, pick, team)
                dev.uem.em.mgmt.Contracts.record(w, pick, "signed")
                pick.career.add(CareerEntry(w.season, w.day, team.id, "signed"))
                w.transfers.add(dev.uem.em.model.Transfer(w.day, w.season, pick.id, -1, team.id, 0.0, "free agent"))
            }
        }
    }
}
