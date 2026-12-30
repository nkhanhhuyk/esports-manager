package dev.uem.em.sim

import dev.uem.em.core.Rng
import dev.uem.em.model.CompTier
import dev.uem.em.model.Fixture
import dev.uem.em.model.GameRecord
import dev.uem.em.model.Line
import dev.uem.em.model.MatchRecord
import dev.uem.em.model.World
import dev.uem.em.titles.Catalogue
import dev.uem.em.titles.Engine

/**
 * A series: simulated whole for background matches (from a frozen view of the world, so many run in
 * parallel on all CPU cores and are applied afterwards in a fixed order), or played game by game
 * when you play a match live (your draft or map veto, then each game watched on the 2D map).
 */
/** [quick]: which of the record's games the quick model played (their ratings are calibrated apart; see StatBook.calibrate). */
class SeriesOutcome(val fixture: Fixture, val winner: Int, val wins: IntArray, val record: MatchRecord, val mvp: Int, val quick: BooleanArray? = null)

/**
 * A match event (stored compactly in [dev.uem.em.model.Replay]). Teams are series team indexes once
 * a game is recorded. MOBA kill: a killer, b victim, x location, m assist bits (killer side's player
 * order), n respawn second. Shooter kill: x 1 after the plant, m location code, n assister id.
 */
class Ev(val t: Int, val kind: String, val team: Int, val a: Int = -1, val b: Int = -1, val x: Int = 0, val text: String = "", val m: Int = 0, val n: Int = -1)

class LiveSeries(val w: World, val f: Fixture, lineups0: Array<List<Int>>, prepPlans: Array<dev.uem.em.model.PrepPlan?>? = null, bench0: Array<List<Int>>? = null, notes0: List<String> = emptyList()) {
    val t = Catalogue.get(f.titleId)
    /** Each side's lineup for the next game (substitutions between games change it). */
    val lineups: Array<MutableList<Int>> = Array(2) { lineups0[it].toMutableList() }
    /** The lineups the series started with. */
    val starting: Array<List<Int>> = Array(2) { lineups0[it].toList() }
    /** Each side's locked match preparation (Prepare for Match), read by the draft and the veto. */
    val prep: Array<dev.uem.em.model.PrepPlan?> = prepPlans ?: Array(2) { dev.uem.em.mgmt.Prep.effective(w, f, it) }
    val comp = w.comps[f.compId]
    val teams = arrayOf(w.teams[f.a], w.teams[f.b])
    /** Each side's substitutes for this series (registered, available, not playing another series today). */
    val bench: Array<MutableList<Int>> = Array(2) { si -> (bench0?.getOrNull(si) ?: Subs.bench(w, comp, teams[si], lineups0[si])).filter { it !in lineups0[si] }.toMutableList() }
    /** Sides whose coach makes the substitutions (not yours when you play live). */
    val aiSides = booleanArrayOf(true, true)
    /** Substitutions made for the next game (Subs notes), written on that game's record. */
    private val pendingSubs = ArrayList<String>(notes0)
    /** Substitutions so far per side (a coach makes at most two in a series). */
    private val subsMade = IntArray(2)
    val patch = Patch.of(w, t)
    private val isFinal = f.nodeId.isNotEmpty() && comp.stages[f.stageIdx].bracket.firstOrNull { it.id == f.nodeId }?.isFinal == true
    val pressure = if (isFinal) 1.0 else if (f.nodeId.isNotEmpty()) 0.5 else if (comp.tier == CompTier.WORLDS || comp.tier == CompTier.INTERNATIONAL) 0.4 else 0.0
    val need = f.bestOf / 2 + 1
    val wins = IntArray(2)
    val games = ArrayList<GameRecord>()
    val calls = Array(2) { prep[it]?.calls.orEmpty() }
    val fearless = HashSet<String>()
    /** Fearless rule of this series and what each team played / what was banned in earlier games. */
    val fearlessMode = if (dev.uem.em.comp.Fearless.applies(t)) dev.uem.em.comp.Fearless.effective(t, dev.uem.em.comp.Fearless.modeOf(comp)) else "none"
    val playedBy = arrayOf(HashSet<String>(), HashSet<String>())
    val bannedBefore = HashSet<String>()
    var players: Array<List<dev.uem.em.model.Player>> = Array(2) { s -> lineups[s].filter { it >= 0 }.map { w.players[it] } }
        private set
    var maps: List<String> = emptyList()
    var lastLoser = -1
    var gi = 0
    var lastEvents: List<Ev> = emptyList()
        private set

    val done get() = wins[0] >= need || wins[1] >= need || gi >= 9

    class Setup(val chooser: Int, val blue: Int, val firstPick: Int, val choice: Int, val byLoser: Boolean, val mapId: String, val rng: Rng)

    fun rngFor(game: Int) = Rng.derive(w.seed, f.id, "g", game)

    /** Sides for the next game: coin toss first, then the previous game's loser chooses. */
    fun setup(): Setup {
        val rng = rngFor(gi)
        val mapId = if (maps.isNotEmpty()) maps[minOf(gi, maps.size - 1)] else t.maps[0].id
        // Between games, each coach may bring in a substitute (a bad game, the next map, the Fearless pool left).
        if (!done) for (side in 0..1) {
            if (allStar[side]) {
                if (gi>0) rotate(side)
                continue
            }
            var planned=false
            if (t.id=="valorant" && calls[side].isNotEmpty() && w.isMine(teams[side].id)) {
                for (slot in lineups[side].indices) {
                    val request=calls[side]["starter/$mapId/$slot"]?.toIntOrNull()
                    val prior=games.lastOrNull()?.mapId
                    val id=request ?: if (prior!=null && calls[side]["starter/$prior/$slot"]?.toIntOrNull()==lineups[side][slot])
                        starting[side].getOrNull(slot) ?: continue else continue
                    if (id==lineups[side][slot]) { planned=true; continue }
                    if (gi>0 && subsMade[side]>=2) break
                    if (pending().any { it.side==side && it.slot==slot }) continue
                    if (substitute(side,slot,id,if (gi==0) "map-start" else "map")) {
                        if (gi==0) subsMade[side]--
                        planned=true
                    }
                }
            }
            if (gi>0 && !planned) aiSub(side,mapId)
        }
        val byLoser = lastLoser >= 0
        val chooser = if (byLoser) lastLoser else if (rng.chance(0.5)) 0 else 1
        var blue = chooser
        var firstPick = chooser
        var choice = 0
        if (fearlessMode == dev.uem.em.comp.Fearless.BLIND) choice = BLIND_PICK
        else if (t.isMoba && t.id in SPLIT_SELECTION) {
            if (rng.chance(0.6)) { blue = chooser; firstPick = if (rng.chance(0.7)) 1 - chooser else chooser }
            else { choice = 1; firstPick = chooser; blue = if (rng.chance(0.7)) 1 - chooser else chooser }
        }
        return Setup(chooser, blue, firstPick, choice, byLoser, mapId, rng)
    }

    /** The map of the next game. */
    fun nextMap(): String = if (maps.isNotEmpty()) maps[minOf(gi, maps.size - 1)] else t.maps[0].id

    /** Substitutions waiting for the next game. */
    fun pending(): List<Subs.Note> = pendingSubs.mapNotNull { Subs.parse(it) }

    /**
     * Bring `inPid` from the bench into `slot` for the next game (the player there goes to the bench).
     * Swapping a player straight back cancels the pending substitution. False when not allowed.
     */
    fun substitute(side: Int, slot: Int, inPid: Int, reason: String): Boolean {
        if (done || slot !in lineups[side].indices || inPid !in bench[side]) return false
        val role = t.lineupRoles.getOrNull(slot) ?: return false
        val q = w.players[inPid]
        if (!Subs.plays(q, role.id) || !Subs.importsAllow(w, teams[side], lineups[side], slot, q)) return false
        val out = lineups[side][slot]
        bench[side].remove(inPid)
        if (out >= 0) bench[side].add(out)
        lineups[side][slot] = inPid
        players[side] = lineups[side].filter { it >= 0 }.map { w.players[it] }
        val prev = pendingSubs.indexOfFirst { n -> Subs.parse(n)?.let { it.side == side && it.slot == slot } == true }
        if (prev >= 0) {
            val first = Subs.parse(pendingSubs[prev])!!
            if (first.out == inPid) { pendingSubs.removeAt(prev); subsMade[side]--; return true }
            pendingSubs[prev] = "$side|$slot|${first.out}|$inPid|$reason"
        } else { pendingSubs.add("$side|$slot|$out|$inPid|$reason"); subsMade[side]++ }
        return true
    }

    /** All-star squads in an all-star event: they rotate between games, whatever the results, so every all-star plays. */
    private val allStar = BooleanArray(2) { si -> dev.uem.em.comp.AllStars.isEvent(comp) && teams[si].nationalOf.startsWith("*") }

    private fun rotate(side: Int) {
        val squad = teams[side].roster.filter { it in lineups[side] || it in bench[side] }.map { w.players[it] }
        val want = dev.uem.em.comp.AllStars.rotation(t, squad, lineups[side], gi) ?: return
        for (slot in want.indices) if (want[slot] != lineups[side][slot] && want[slot] in bench[side]) substitute(side, slot, want[slot], "allstar")
    }

    private fun aiSub(side: Int, mapId: String) {
        if (bench[side].isEmpty() || subsMade[side] >= 2) return
        val rule = prep[side]?.change
        if (rule != null && w.isMine(teams[side].id)) {
            if (rule.slot !in lineups[side].indices || pending().any { it.side==side } ||
                games.any { g -> g.subs.any { it.startsWith("$side|") && it.endsWith("|planned") } }) return
            if (rule.matches(games.last(),side,wins,lineups[side][rule.slot],mapId))
                substitute(side,rule.slot,rule.player,"planned")
            return
        }
        if (!aiSides[side]) return
        val team = teams[side]
        // Your own lineup, when you pick it yourself, only changes when you change it.
        if (w.isMine(team.id) && team.manualLineup) return
        val pick = Subs.suggest(this, side, mapId) ?: return
        if (Rng.derive(w.seed, f.id, "sub", gi, side).chance(Subs.chance(pick))) substitute(side, pick.slot, pick.inPid, pick.reason)
    }

    /** Champions each team may not pick in the next game under the series' Fearless rule. */
    fun locked(): Array<Set<String>> = dev.uem.em.comp.Fearless.locks(fearlessMode, playedBy[0], playedBy[1], bannedBefore)

    private fun remember(g: GameRecord) {
        for (l in g.lines) if (l.charId.isNotEmpty()) { playedBy[l.team].add(l.charId); fearless.add(l.charId) }
        bannedBefore.addAll(g.bans)
    }

    /** The composition identity each side drafts toward: the prepared style, else the team's own. */
    fun styleOf(i: Int) = MatchCalls.style(calls[i],prep[i]?.style?.takeIf { it.isNotBlank() } ?: teams[i].style)

    fun draftSession(s: Setup) = DraftSession(t, patch, players, arrayOf(styleOf(0), styleOf(1)), s.firstPick, locked(), s.rng,
        DoubleArray(2) { i -> (Draft.knowledge(w, teams[i]) + dev.uem.em.mgmt.Prep.knowledgeBonus(prep[i]) +
            (if (t.id=="dota2") DotaCalls.draft(w,teams[i],lineups[i],calls[i]["draft"]) else 0.0)).coerceIn(0.0,1.0) }, IntArray(2) { i -> Draft.banTendency(w, teams[i]) },
        Array(2) { i -> dev.uem.em.mgmt.Prep.comfort(prep[i], players[i], dev.uem.em.mgmt.Scrims.bonus(w, teams[i])) }, dev.uem.em.titles.RoleMeta.bot(w, t.id), intel(), dev.uem.em.titles.RoleMeta.drafting(w, t.id), s.mapId,
        if (prep[0]?.board == null && prep[1]?.board == null) null else Array(2) { prep[it]?.board }, calls, fearlessMode == dev.uem.em.comp.Fearless.BLIND)

    /** What the earlier games of this series, and each team's recent matches, showed (the draft adapts to it). */
    fun intel() = SeriesIntel.of(games, arrayOf(teams[0].shown, teams[1].shown))

    /** Simulate one game with a finished draft; `record` keeps events for the 2D view. */
    /** Tactical timeouts allowed per team per map in this series' competition. */
    val timeoutsAllowed: Int get() = comp.timeouts.takeIf { it >= 0 } ?: TacticalEngine.defaultTimeouts(t.id)
    /** Coach comms in MOBA fights under this competition's rules. */
    val coachComms: Boolean get() = t.isMoba && (comp.coachComms == 1 || (comp.coachComms == -1 && t.id in w.coachCommsTitles))
    fun coachQ(i: Int) = dev.uem.em.mgmt.Staffing.inGame(w, teams[i])
    private var lastLoserBefore = -1
    /** Each team's form on the day: the same in every game of the series (see [TeamContexts.DAY_FORM_SD]). */
    private val dayForm = DoubleArray(2) { si -> 1 + Rng.derive(w.seed, f.id, "day", si).normal(0.0, TeamContexts.DAY_FORM_SD) }
        .also { d -> dev.uem.em.mgmt.Farewells.even(w, comp, teams, lineups)?.let { x -> d[0] *= x[0]; d[1] *= x[1] } }
    /** Fast simulation: games that keep no replay use the quick model. */
    var quick = false
    /** Who won each game (series team), when the result is known already (quick model only; see mgmt.AmateurBooks). */
    var known: IntArray? = null
    /** The games the quick model played (by identity; see [SeriesOutcome.quick]). */
    private val quickGames = java.util.Collections.newSetFromMap(java.util.IdentityHashMap<GameRecord, Boolean>())

    /** Undo the last game (to replay it, e.g. with a timeout the user called). */
    fun undoLast() {
        val g = games.removeLastOrNull() ?: return
        wins[g.winner]--
        gi--
        lastLoser = lastLoserBefore
        // The game is played again with the same lineups: its substitutions wait for it again.
        pendingSubs.addAll(0, g.subs)
    }

    fun play(s: Setup, draft: Draft.Result, record: Boolean = false, timeouts: TimeoutPlan? = null, mobaCalls: List<Triple<Int, Int, String>> = emptyList()): GameRecord {
        lastLoserBefore = lastLoser
        // The game's own random stream: the same game can be replayed exactly (with a different timeout).
        val grng = Rng.derive(w.seed, f.id, "play", gi)
        val rec = if (record) Recorder() else null
        if (players[0].isEmpty() || players[1].isEmpty()) {
            val wnr = if (players[0].isEmpty()) 1 else 0
            wins[wnr] = need
            return GameRecord(wnr, 0, s.mapId, lines = emptyList()).also { it.subs = takeSubs(); games.add(it); gi++ }
        }
        val chars = draft.assign
        val evals = Array(2) { si ->
            val mine = lineups[si].filter { it >= 0 }.mapNotNull { pid -> chars[si][pid]?.let { t.charIndex[it] } }
            Draft.evaluate(t, patch, mine, draft.picks[1 - si].mapNotNull { t.charIndex[it] }, players[si], styleOf(si))
        }
        val ctx = Array(2) { si -> TeamContexts.build(w, teams[si], lineups[si], si, chars[si], s.mapId, pressure, grng,
            dayForm[si] * (1 + dev.uem.em.mgmt.Study.bonus(teams[si],draft.picks[si],styleOf(si),gi==0) +
                Confidence.adjustment(si,players[si],games.lastOrNull(),w.season) + TeamContexts.MOMENTUM * (wins[si] - wins[1 - si]).coerceIn(-2, 2)),calls[si]) }
        val g: GameRecord
        val winnerSeries: Int
        if (t.isMoba) {
            // Map-side order: the blue team is simulated as side 0.
            val order = if (s.blue == 0) intArrayOf(0, 1) else intArrayOf(1, 0)
            val sideCtx = order.mapIndexed { si, sx -> TeamCtx(ctx[sx].team, si, ctx[sx].players, ctx[sx].phase, ctx[sx].overall, ctx[sx].aggression, calls[sx]) }
            val out = if (quick && rec == null) QuickSim.moba(t, sideCtx, arrayOf(evals[order[0]], evals[order[1]]), grng, w, known?.getOrNull(gi)?.let { order.indexOf(it) } ?: -1)
                else MobaEngine.simulate(t, sideCtx, arrayOf(evals[order[0]], evals[order[1]]), grng, patch, rec,
                MobaEngine.Opts(coachComms, doubleArrayOf(coachQ(order[0]), coachQ(order[1])), w, mobaCalls.map { (sec, team, call) -> Triple(sec, order.indexOf(team), call) }))
            winnerSeries = order[out.winner]
            // Recorded events use series team indexes.
            if (rec != null) {
                val mapped = rec.events.map { e -> Ev(e.t, e.kind, if (e.team >= 0) order[e.team] else -1, e.a, e.b, e.x, e.text, e.m, e.n) }
                rec.events.clear(); rec.events.addAll(mapped)
            }
            val lines = out.book.lines.map { l -> Line(l.playerId, order[l.team], l.roleId, l.charId, l.rating, l.s, l.items, l.runes, l.spells) }
            // Neutral objectives taken (code * 2 + side), in series team order.
            val objs = IntArray(out.objs.size) { i -> (out.objs[i] shr 1) * 2 + order[out.objs[i] and 1] }
            val score = if (s.blue == 0) out.score else intArrayOf(out.score[1], out.score[0])
            g = GameRecord(winnerSeries, out.duration, s.mapId, s.blue, intArrayOf(s.chooser, s.choice, if (s.byLoser) 1 else 0, s.firstPick), draft.bans, draft.picks[0] + draft.picks[1], score, lines, draftOrder = draft.order, objs = objs, draftNotes = draft.notes,
                early = Early.mapSides(out.early, order),duels=out.duels)
        } else {
            val firstAttack = if (grng.chance(0.5)) 0 else 1
            val out = if (quick && rec == null) QuickSim.shooter(t, ctx.toList(), evals, firstAttack, grng, w, known?.getOrNull(gi) ?: -1)
                else TacticalEngine.simulate(t, ctx.toList(), evals, firstAttack, grng, patch, rec, s.mapId, timeouts ?: TimeoutPlan(timeoutsAllowed, booleanArrayOf(true, true), emptyList(), doubleArrayOf(coachQ(0), coachQ(1))), world = w)
            winnerSeries = out.winner
            g = GameRecord(winnerSeries, out.duration, s.mapId, firstAttack, IntArray(0), emptyList(), draft.picks[0] + draft.picks[1], out.score, out.book.lines, econ = out.econ, grenade=out.grenade)
        }
        if (rec != null) g.replay = ReplayCodec.encode(rec)
        if (quick && rec == null) quickGames.add(g)
        g.subs = takeSubs()
        if (teams.any { w.isUserTeam(it.id) || it.id in w.followed }) g.tactics = dev.uem.em.mgmt.StageCheck.code(t, styleOf(0), styleOf(1))
        lastEvents = rec?.events ?: emptyList()
        games.add(g)
        remember(g)
        wins[winnerSeries]++
        lastLoser = 1 - winnerSeries
        gi++
        return g
    }

    private fun takeSubs(): List<String> = pendingSubs.toList().also { pendingSubs.clear() }

    /** Continue a series from a saved live state (games already played, maps, Fearless pool, lineups after substitutions). */
    fun restore(st: dev.uem.em.model.LiveState) {
        maps = st.maps
        fearless.addAll(st.fearless)
        for (g in st.games) {
            games.add(g)
            remember(g)
            wins[g.winner]++
            lastLoser = 1 - g.winner
            gi++
            for (n in g.subs) Subs.parse(n)?.let { if (it.reason !in Subs.BEFORE) subsMade[it.side]++ }
        }
        val n = lineups[0].size
        if (st.lineups.size == n + lineups[1].size) {
            val pool = Array(2) { si -> (bench[si] + lineups[si]).distinct() }
            for (si in 0..1) {
                val now = st.lineups.subList(if (si == 0) 0 else n, if (si == 0) n else st.lineups.size)
                lineups[si].clear(); lineups[si].addAll(now)
                bench[si].clear(); bench[si].addAll(pool[si].filter { it !in now })
                players[si] = lineups[si].filter { it >= 0 }.map { w.players[it] }
            }
        }
        pendingSubs.clear(); pendingSubs.addAll(st.subs)
        for (x in st.subs) Subs.parse(x)?.let { if (it.reason !in Subs.BEFORE) subsMade[it.side]++ }
    }

    fun liveState(spectator: Boolean) = dev.uem.em.model.LiveState(f.id, games.toMutableList(), maps, fearless.toList(), spectator, lineups[0] + lineups[1], pendingSubs.toList())

    fun outcome(): SeriesOutcome {
        val winner = if (wins[0] >= wins[1]) 0 else 1
        // Series MVP: best average rating on the winning team, measured against how that position usually rates
        // in wins (a carry's good game is not automatically better than a support's great one).
        val sums = HashMap<Int, Pair<Double, Int>>()
        val slotOf = HashMap<Int, String>()
        for (g in games) for (l in g.lines) if (l.team == winner) { sums[l.playerId] = (sums[l.playerId]?.let { it.first + l.rating to it.second + 1 } ?: (l.rating to 1)); slotOf[l.playerId] = l.roleId }
        val tdef = dev.uem.em.titles.Catalogue.get(f.titleId)
        // Only a player who played most of the series can be its MVP (about 70% of the games: 2 of 3, 3 of 4, 4 of 5,
        // 5 of 7), not a substitute who came in for one or two of them.
        val need = mvpGames(games.size)
        val mvp = (sums.filter { it.value.second >= need }.ifEmpty { sums })
            .maxByOrNull { (pid, v) -> dev.uem.em.sim.StatBook.mvpScore(w, tdef, slotOf[pid], v.first / v.second) }?.key ?: -1
        return SeriesOutcome(f, winner, wins, MatchRecord(f.id, f.day, games), mvp, BooleanArray(games.size) { games[it] in quickGames })
    }

    companion object {
        /** The games a series MVP must have played, of the [played] ones (about 70%: 2 of 2 or 3, 3 of 4, 4 of 5, 5 of 7). */
        fun mvpGames(played: Int): Int = if (played <= 0) 0 else kotlin.math.ceil(played * 0.7 - 0.15).toInt().coerceIn(1, played)

        /** Titles where the side chooser picks either a side or the pick order. */
        val SPLIT_SELECTION = setOf("lol", "dota2")
        /** The mark of a blind pick in a game's side choice (0 a side, 1 the pick order): a side was chosen, nobody picked first. */
        const val BLIND_PICK = 2
    }
}

object SeriesSim {
    /**
     * A whole series with AI decisions on both sides. It takes exactly the same path as a series
     * watched live (the same map veto, draft session and engine), so watching a match never changes
     * its result; `record` keeps every game's replay.
     */
    fun run(w: World, f: Fixture, lineups: Array<List<Int>>, record: Boolean = false, resume: dev.uem.em.model.LiveState? = null, quick: Boolean = false, prep: Array<dev.uem.em.model.PrepPlan?>? = null,
            bench: Array<List<Int>>? = null, notes: List<String> = emptyList()): SeriesOutcome {
        val s = LiveSeries(w, f, lineups, prep, bench, if (resume != null) emptyList() else notes)
        s.quick = quick && !record
        if (resume != null) s.restore(resume)
        else if (s.t.engine == Engine.TACTICAL) { val v = VetoSession(s); while (!v.done) v.aiAct() }
        while (!s.done) {
            val setup = s.setup()
            s.play(setup, s.draftSession(setup).runAll(), record)
        }
        return s.outcome()
    }
}

/**
 * Shooter map veto played step by step. Team 0 is the series' first team. Bo1: bans until one map
 * is left; Bo3: ban, ban, pick, pick, ban, ban, decider; Bo5: ban, ban, then picks, decider.
 */
class VetoSession(val s: LiveSeries) {
    val pool = s.t.maps.map { it.id }.toMutableList()
    val picks = ArrayList<String>()
    val log = ArrayList<String>()
    private val steps: List<Pair<Int, Boolean>> = when (s.f.bestOf) {
        1 -> List(pool.size - 1) { (it % 2) to true }
        3 -> listOf(0 to true, 1 to true, 0 to false, 1 to false, 0 to true, 1 to true)
        else -> listOf(0 to true, 1 to true, 0 to false, 1 to false, 0 to false, 1 to false)
    }
    var step = 0
        private set

    fun current(): Pair<Int, Boolean>? = steps.getOrNull(step)?.takeIf { pool.size > 1 }
    val done get() = current() == null

    fun act(map: String): Boolean {
        val cur = current() ?: return false
        if (map !in pool) return false
        pool.remove(map)
        if (!cur.second) picks.add(map)
        log.add("${s.teams[cur.first].short} ${if (cur.second) "ban" else "pick"} ${s.t.mapName(map)}")
        step++
        if (done) finish()
        return true
    }

    fun aiAct() {
        val cur = current() ?: return
        val me = cur.first
        val plan = s.prep[me]
        val oppBest = if (plan?.emphasis == "counter" && plan.map in pool) plan.map else if (plan?.emphasis == "counter") s.lineups[1 - me].filter { it >= 0 }.let { opp -> pool.maxByOrNull { m -> opp.sumOf { s.w.players[it].profMap[m] ?: 40.0 } } } else null
        val pref = pool.associateWith { m ->
            var v = s.lineups[me].filter { it >= 0 }.sumOf { s.w.players[it].profMap[m] ?: 40.0 } + ((m.hashCode() xor s.f.id) % 17)
            // Prepared map: kept (picked early, never banned); counter study: the opponent's best map goes.
            if (plan?.emphasis == "map" && plan.map == m) v += 120 * plan.effect
            if (oppBest == m) v -= 90 * plan!!.effect
            if (s.t.id=="cs2" && plan?.calls?.containsKey("veto")==true) {
                fun poolOf(side:Int)=s.lineups[side].filter { it>=0 }.map { s.w.players[it].profMap[m] ?: 40.0 }
                v+=UtilityLedger.veto(plan.calls["veto"],poolOf(me),poolOf(1-me))
            }
            v
        }
        act(if (cur.second) pool.minBy { pref[it]!! } else pool.maxBy { pref[it]!! })
    }

    private fun finish() {
        if (pool.isNotEmpty() && picks.size < s.f.bestOf) { picks.add(pool[0]); log.add("Decider: ${s.t.mapName(pool[0])}") }
        s.maps = picks.toList()
    }
}
