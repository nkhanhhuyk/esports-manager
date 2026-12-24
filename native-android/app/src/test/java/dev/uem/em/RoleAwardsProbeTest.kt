package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.game.Advance
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.model.CompTier
import dev.uem.em.model.ofSeason
import dev.uem.em.sim.Lineups
import dev.uem.em.sim.Patch
import dev.uem.em.titles.Catalogue
import dev.uem.em.titles.RoleMeta
import org.junit.Test
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Tuning aid (UEM_AWARDS_PROBE=1; UEM_AWARDS_DAYS days, default a whole season): one season of the default
 * simulation, then
 *  - game ratings by position (average, spread, how often 1.30+ and 1.50+) and the series MVPs by position;
 *  - every other MVP-type award by the winner's position: stage, competition and finals MVPs, Season MVP,
 *    league Player of the Year (each position should take about a fifth);
 *  - how often the weaker team wins, by the Elo gap just before the match and by the line-up strength gap,
 *    against what the Elo gap predicts; and each tier-1 league's best and worst regular-season records.
 * build/role-awards.txt.
 */
class RoleAwardsProbeTest {
    @Test
    fun probe() {
        if (System.getenv("UEM_AWARDS_PROBE") == null) return
        TestData.init(); BoxStore.clear()
        val w = WorldGen.create(TestData.source, "awards", "Awards", Dates.day(2026, 11, 21))
        val days = System.getenv("UEM_AWARDS_DAYS")?.toIntOrNull() ?: 368
        // Upsets: [title] -> per Elo-gap bucket: series, favourite series wins, games, favourite game wins, expected favourite game wins.
        val eloB = HashMap<String, Array<DoubleArray>>()
        val strB = HashMap<String, Array<DoubleArray>>()
        fun eloBucket(g: Double) = when { g < 50 -> 0; g < 100 -> 1; g < 200 -> 2; g < 300 -> 3; else -> 4 }
        fun strBucket(g: Double) = when { g < 2 -> 0; g < 4 -> 1; g < 7 -> 2; g < 11 -> 3; else -> 4 }
        val seen = HashSet<Int>()
        // [title|kind] kind: "playoff" (bracket series) / "regular", "full" / "quick" engine: series, favourite series
        // wins, games, favourite game wins, expected favourite game wins (Elo).
        val kinds = HashMap<String, DoubleArray>()
        // National squads as named (players' clubs at the time): nation's team id|event -> (academy players' "handle CA", squad size, best left-out tier-1 CA).
        val squads = LinkedHashMap<String, Triple<List<String>, Int, Double>>()
        // National teams are created when their first event is set up: looked up every day.
        fun natTeams() = w.teams.filter { it.nationalOf.isNotEmpty() && !it.nationalOf.startsWith("*") }
        // Every player's ability at the start (academy players who grew past the main team's starters).
        val ca0 = w.players.associate { it.id to it.ca }
        // Academies, sampled on the 1st of every month, per title: players old enough for the main team and clearly
        // better (CA 3+) than every senior player of their position at the main club; of them, those listed for sale;
        // and those the main club's import limit keeps out.
        val stuckMonthly = HashMap<String, ArrayList<String>>()
        // Academy signings (free agents or players of other clubs), per title: signings, and those at or above the senior
        // bar (Academies.seniorBar) on the day.
        val acadSign = HashMap<String, IntArray>()
        val acadSignEx = HashMap<String, ArrayList<String>>()
        var prevTeam = IntArray(w.players.size) { w.players[it].teamId }
        // National call-ups of academy players, per title: call-ups, and those for which a tier-1 player of the same
        // nation and position with a higher CA was left out.
        val acadJust = HashMap<String, IntArray>()
        // Meta: does the draft follow the patch? Each character's place among the game's characters on the patch in
        // force (0 weakest, 1 strongest; random drafting averages 0.5).
        // [title] -> picks, picks' place sum, picks in the patch's top 10, top 5, bottom 20%, bans, bans' place sum, bans in the top 10.
        val metaAcc = HashMap<String, DoubleArray>()
        val fitPos = HashMap<String, DoubleArray>() // "title|position" -> picks, picks fitting the role meta, the pool's fitting share summed
        val presence = HashMap<String, HashMap<String, Int>>() // "title|patch" -> character -> games picked or banned
        val patchGames = HashMap<String, Int>()
        val pctCache = HashMap<String, Map<String, Double>>()
        val poolFitCache = HashMap<String, Double>()
        val seenMeta = HashSet<Int>()
        // Fixtures the quick model played (the rest: the full engines).
        val quickIds = HashSet<Int>()
        // Tier lists sampled on the 1st of every month: S+A's mean place on the patch; by position, S+A that fit the role meta and the pool's share.
        val tierAcc = HashMap<String, DoubleArray>()
        // The rating calibration on the 1st of every month: the levels' average (full engines / quick model), the largest level, the largest spread.
        val calMonths = HashMap<String, ArrayList<String>>()
        val tierPos = HashMap<String, DoubleArray>()
        class MetaNow(val key: String, val pct: Map<String, Double>, val top10: Set<String>, val top5: Set<String>, val drafting: String, val bot: String)
        fun metaNow(t: dev.uem.em.titles.TitleDef): MetaNow {
            val p = Patch.of(w, t)
            val key = "${t.id}|${p.n}"
            val pct = pctCache.getOrPut(key) {
                val vals = t.characters.map { it.id to (p.charMeta[it.id] ?: 0.0) }
                val sorted = vals.map { it.second }.sorted()
                vals.associate { (cid, v) -> cid to (sorted.count { it < v } + 0.5 * sorted.count { it == v }) / sorted.size }
            }
            val ranked = pct.entries.sortedByDescending { it.value }.map { it.key }
            return MetaNow(key, pct, ranked.take(10).toSet(), ranked.take(5).toSet(), RoleMeta.drafting(w, t.id), RoleMeta.bot(w, t.id))
        }
        fun poolFit(t: dev.uem.em.titles.TitleDef, roleId: String, m: MetaNow): Double = poolFitCache.getOrPut("${m.key}|$roleId|${m.drafting}|${m.bot}") {
            val pool = t.characters.filter { it.fits(t.role(roleId)) }
            if (pool.isEmpty()) 0.0 else pool.count { RoleMeta.fitsMeta(m.drafting, m.bot, RoleMeta.pos(roleId), it) }.toDouble() / pool.size
        }
        for (d in 0 until days) {
            for (nt in natTeams()) {
                if (nt.squadFor < 0 || nt.roster.isEmpty()) continue
                val key = "${nt.id}|${nt.squadFor}"
                if (key in squads) continue
                val squad = nt.roster.mapNotNull { w.players.getOrNull(it) }
                // Each academy call-up against the best tier-1 player of the nation left out in the same position, and the
                // starter in that position at the academy's main team (why the player is still in the academy).
                fun tier1(p: dev.uem.em.model.Player) = w.teams.getOrNull(p.teamId)?.let { it.parentId < 0 && it.leagueId >= 0 && w.leagues.getOrNull(it.leagueId)?.tier == 1 } == true
                val acad = squad.filter { p -> (w.teams.getOrNull(p.teamId)?.parentId ?: -1) >= 0 }.map { a ->
                    val same = w.players.filter { p -> p.titleId == nt.titleId && p.nat == nt.nationalOf && p.id !in nt.roster && !p.retired && tier1(p) && p.mainRole == a.mainRole }.maxOfOrNull { it.ca }
                    acadJust.getOrPut(nt.titleId) { IntArray(2) }.let { it[0]++; if (same != null && same > a.ca) it[1]++ }
                    val main = w.teams.getOrNull(w.teams[a.teamId].parentId)
                    val starter = main?.let { m -> dev.uem.em.sim.Lineups.auto(w, m).mapNotNull { w.players.getOrNull(it) }.firstOrNull { it.mainRole == a.mainRole } }
                    "${a.handle} CA %.0f %s (same position, tier 1 left out: %s; main team's starter: %s)".format(a.ca, a.mainRole,
                        same?.let { "CA %.0f".format(it) } ?: "none", starter?.let { "CA %.0f".format(it.ca) } ?: "none")
                }
                val left = w.players.filter { p -> p.titleId == nt.titleId && p.nat == nt.nationalOf && p.id !in nt.roster && !p.retired &&
                    (w.teams.getOrNull(p.teamId)?.let { it.parentId < 0 && it.leagueId >= 0 && w.leagues.getOrNull(it.leagueId)?.tier == 1 } == true) }.maxOfOrNull { it.ca } ?: 0.0
                squads[key] = Triple(acad, squad.size, left)
            }
            val elo = w.teams.associate { it.id to it.elo }
            val str = HashMap<Int, Double>()
            // Advance.run plays the next day (it moves the date first).
            val today = w.fixtures.filter { !it.done && (it.day == w.day || it.day == w.day + 1) }
            val quick = today.associate { it.id to Advance.usesQuick(w, it) }
            for ((fid, q) in quick) if (q) quickIds.add(fid)
            for (f in today) for (tid in f.teams) if (tid >= 0 && tid !in str) str[tid] = Lineups.strength(w, w.teams[tid])
            val metas = w.titles.map { Catalogue.get(it) }.filter { it.isMoba }.associate { it.id to metaNow(it) }
            Advance.run(w, 1)
            for (p in w.players) {
                val before = prevTeam.getOrElse(p.id) { -1 }
                if (p.teamId < 0 || p.teamId == before) continue
                val to = w.teams.getOrNull(p.teamId) ?: continue
                // Into an academy, not down from its own main team.
                if (to.parentId < 0 || before == to.parentId) continue
                val bar = dev.uem.em.mgmt.Academies.seniorBar(w, to)
                acadSign.getOrPut(to.titleId) { IntArray(2) }.let { it[0]++; if (p.ca >= bar) it[1]++ }
                if (p.ca >= bar) acadSignEx.getOrPut(to.titleId) { ArrayList() }.takeIf { it.size < 6 }?.add(
                    "${p.handle} CA %.0f (bar %.0f) age %d, %s, from %s".format(p.ca, bar, Dates.ageAt(p.birth, w.day), Dates.format(w.day),
                        if (before >= 0) w.teams.getOrNull(before)?.short ?: "?" else if (p.id >= prevTeam.size) "new" else "free agency"))
            }
            prevTeam = IntArray(w.players.size) { w.players[it].teamId }
            if (Dates.dom(w.day) == 1) for (tid in w.titles) {
                val tt = Catalogue.get(tid)
                if (tt.lineup.size < 2) continue
                var stuck = 0; var listed = 0; var blocked = 0
                for (at in w.teams) {
                    if (at.titleId != tid || at.parentId < 0 || !at.active) continue
                    val parent = w.teams.getOrNull(at.parentId) ?: continue
                    val fits = dev.uem.em.mgmt.Imports.fitter(w, parent)
                    for (pid in at.roster) {
                        val p = w.players.getOrNull(pid) ?: continue
                        if (p.retired || Dates.ageAt(p.birth, w.day) < tt.minAge) continue
                        val best = parent.roster.mapNotNull { w.players.getOrNull(it) }.filter { it.mainRole == p.mainRole && !it.retired }.maxOfOrNull { it.ca } ?: continue
                        if (p.ca <= best + 3) continue
                        if (!fits(p)) blocked++ else { stuck++; if (p.listed) listed++ }
                    }
                }
                stuckMonthly.getOrPut(tid) { ArrayList() }.add("${Dates.format(w.day).takeLast(8)} $stuck/$listed/$blocked")
            }
            if (Dates.dom(w.day) == 1) for (tid in w.titles) {
                fun mean(k: String) = w.ratingCal[k]?.average()?.let { "%+.2f".format(it) } ?: "-"
                fun big(k: String) = w.ratingCal[k]?.maxOfOrNull { kotlin.math.abs(it) }?.let { "%.2f".format(it) } ?: "-"
                calMonths.getOrPut(tid) { ArrayList() }.add("${mean(tid)}/${mean("$tid|q")} (${big(tid)}/${big("$tid|q")}) sd ${big("$tid|sd")}")
            }
            if (Dates.dom(w.day) == 1) for (t in w.titles.map { Catalogue.get(it) }.filter { it.isMoba }) {
                val m = metaNow(t)
                val sa = dev.uem.em.mgmt.TierList.characters(w, t, null).filter { it.first == "S" || it.first == "A" }.flatMap { it.second }
                if (sa.isNotEmpty()) tierAcc.getOrPut(t.id) { DoubleArray(2) }.let { it[0] += sa.map { e -> m.pct[e.id] ?: 0.5 }.average(); it[1] += 1.0 }
                for (role in t.lineup) {
                    val rl = dev.uem.em.mgmt.TierList.characters(w, t, t.role(role)).filter { it.first == "S" || it.first == "A" }.flatMap { it.second }.mapNotNull { t.charIndex[it.id] }
                    if (rl.isEmpty()) continue
                    tierPos.getOrPut("${t.id}|$role") { DoubleArray(4) }.let {
                        it[0] += rl.count { c -> RoleMeta.fitsMeta(m.drafting, m.bot, RoleMeta.pos(role), c) }.toDouble() / rl.size
                        it[1] += poolFit(t, role, m); it[2] += 1.0
                        it[3] += rl.map { c -> m.pct[c.id] ?: 0.5 }.average()
                    }
                }
            }
            for (f in today) {
                if (!f.done || f.id in seenMeta) continue
                val m = metas[f.titleId] ?: continue
                seenMeta.add(f.id)
                val rec = BoxStore.get(w, f.id) ?: continue
                val t = Catalogue.get(f.titleId)
                val acc = metaAcc.getOrPut(f.titleId) { DoubleArray(8) }
                for (g in rec.games) {
                    patchGames.merge(m.key, 1, Int::plus)
                    val pres = presence.getOrPut(m.key) { HashMap() }
                    for (l in g.lines) {
                        val v = m.pct[l.charId] ?: continue
                        acc[0] += 1.0; acc[1] += v
                        if (l.charId in m.top10) acc[2] += 1.0
                        if (l.charId in m.top5) acc[3] += 1.0
                        if (v < 0.2) acc[4] += 1.0
                        pres.merge(l.charId, 1, Int::plus)
                        val c = t.charIndex[l.charId] ?: continue
                        val pos = RoleMeta.pos(l.roleId)
                        fitPos.getOrPut("${f.titleId}|$pos") { DoubleArray(3) }.let {
                            it[0] += 1.0; if (RoleMeta.fitsMeta(m.drafting, m.bot, pos, c)) it[1] += 1.0; it[2] += poolFit(t, l.roleId, m)
                        }
                    }
                    for (b in g.bans) {
                        val v = m.pct[b] ?: continue
                        acc[5] += 1.0; acc[6] += v
                        if (b in m.top10) acc[7] += 1.0
                        pres.merge(b, 1, Int::plus)
                    }
                }
            }
            for (f in today) {
                if (!f.done || f.id in seen || f.a < 0 || f.b < 0 || f.winner < 0) continue
                seen.add(f.id)
                val c = w.comps.getOrNull(f.compId) ?: continue
                if (c.circuit.isNotBlank() || c.customId >= 0) continue
                if (w.teams[f.a].kind.isNotEmpty() || w.teams[f.b].kind.isNotEmpty()) continue // all-star squads
                val ea = elo[f.a] ?: continue; val eb = elo[f.b] ?: continue
                val favA = ea >= eb
                val favWon = (f.winner == f.a) == favA
                val games = f.scoreA + f.scoreB
                val favGames = if (favA) f.scoreA else f.scoreB
                val gap = kotlin.math.abs(ea - eb)
                val exp = 1.0 / (1.0 + 10.0.pow(-gap / 400.0))
                eloB.getOrPut(f.titleId) { Array(5) { DoubleArray(5) } }[eloBucket(gap)].let { it[0] += 1.0; it[1] += if (favWon) 1.0 else 0.0; it[2] += games; it[3] += favGames; it[4] += exp * games }
                if (gap >= 50) for (k in listOf(if (f.nodeId.isNotEmpty()) "playoff" else "regular", if (quick[f.id] == true) "quick" else "full"))
                    kinds.getOrPut("${f.titleId}|$k") { DoubleArray(5) }.let { it[0] += 1.0; it[1] += if (favWon) 1.0 else 0.0; it[2] += games; it[3] += favGames; it[4] += exp * games }
                val sa = str[f.a] ?: continue; val sb = str[f.b] ?: continue
                val sFavA = sa >= sb
                strB.getOrPut(f.titleId) { Array(5) { DoubleArray(4) } }[strBucket(kotlin.math.abs(sa - sb))].let { it[0] += 1.0; it[1] += if ((f.winner == f.a) == sFavA) 1.0 else 0.0; it[2] += games; it[3] += if (sFavA) f.scoreA else f.scoreB }
            }
        }
        val out = StringBuilder()
        // The last season played to its end (its Worlds done): a run past the turn of the season has only a few
        // events of the new one.
        val season = w.comps.filter { it.done && it.tier == CompTier.WORLDS }.maxOfOrNull { it.season } ?: (w.comps.filter { it.done }.maxOfOrNull { it.season } ?: w.season)
        out.appendLine("${days} days from 21 Nov 2026 (sim detail ${w.simDetail}); last finished season $season")
        for (id in w.titles) {
            val t = Catalogue.get(id)
            if (t.lineup.size < 2) continue
            val n = t.lineup.size
            out.appendLine("== ${t.short}")
            // Game ratings and series MVPs by the position played (box scores).
            val r = HashMap<String, DoubleArray>() // sum, sumsq, n, >=1.3, >=1.5, top-rated of the game
            val smvp = HashMap<String, Int>()
            for (f in w.fixtures) {
                if (!f.done || f.titleId != id) continue
                val rec = BoxStore.get(w, f.id) ?: continue
                for (g in rec.games) {
                    for (l in g.lines) r.getOrPut(l.roleId) { DoubleArray(6) }.let { it[0] += l.rating; it[1] += l.rating * l.rating; it[2] += 1.0; if (l.rating >= 1.3) it[3] += 1.0; if (l.rating >= 1.5) it[4] += 1.0 }
                    g.lines.maxByOrNull { it.rating }?.let { top -> r.getOrPut(top.roleId) { DoubleArray(6) }[5] += 1.0 }
                }
                if (f.mvp >= 0) rec.games.flatMap { it.lines }.firstOrNull { it.playerId == f.mvp }?.let { smvp.merge(it.roleId, 1, Int::plus) }
            }
            val games = r.values.firstOrNull()?.get(2) ?: 0.0
            out.appendLine("  game ratings (${games.toInt()} player-games a position): " + t.lineup.joinToString(" | ") { role ->
                r[role]?.let { s -> val m = s[0] / s[2]; "%s %.2f±%.2f 1.3+ %.0f%% 1.5+ %.1f%% top %.0f%%".format(t.role(role).short, m, sqrt(maxOf(0.0, s[1] / s[2] - m * m)), 100 * s[3] / s[2], 100 * s[4] / s[2], 100 * s[5] / (r.values.sumOf { it[5] }).coerceAtLeast(1.0)) } ?: "${t.role(role).short} -" })
            fun shares(label: String, m: Map<String, Int>) {
                val tot = m.values.sum()
                out.appendLine("  $label ($tot): " + t.lineup.joinToString(" | ") { role -> "%s %.0f%%".format(t.role(role).short, 100.0 * (m[role] ?: 0) / tot.coerceAtLeast(1)) })
            }
            shares("series MVPs", smvp)
            // Awards by the winner's main position.
            fun roleOf(pid: Int) = w.players.getOrNull(pid)?.mainRole ?: ""
            val comp = HashMap<String, Int>(); val stage = HashMap<String, Int>(); val finals = HashMap<String, Int>()
            for (c in w.comps) {
                if (c.titleId != id || !c.done) continue
                if (c.mvp >= 0) comp.merge(roleOf(c.mvp), 1, Int::plus)
                if (c.stages.size > 1) for (si in c.stages.indices) dev.uem.em.comp.Progress.stageMvp(w, c, si).takeIf { it >= 0 }?.let { stage.merge(roleOf(it), 1, Int::plus) }
                c.stages.flatMap { it.bracket }.lastOrNull { it.isFinal && it.fixtureId >= 0 }?.let { w.fixtures.getOrNull(it.fixtureId)?.mvp }?.takeIf { it >= 0 }?.let { finals.merge(roleOf(it), 1, Int::plus) }
            }
            shares("competition MVPs", comp); shares("stage MVPs", stage); shares("finals MVPs", finals)
            val seasonAw = HashMap<String, Int>()
            for (a in w.awards) if (a.titleId == id && a.playerId >= 0 && (a.name.endsWith("Season MVP") || a.name.endsWith("Player of the Year") || a.name.endsWith(" MVP"))) seasonAw.merge(roleOf(a.playerId), 1, Int::plus)
            shares("season awards with MVP / Player of the Year", seasonAw)
            // Season averages of regular senior players by position: the spread decides who tops the award lists.
            val avg = HashMap<String, ArrayList<Double>>()
            val gpMax = w.players.maxOfOrNull { p -> p.stats.ofSeason(season).filter { it.titleId == id }.sumOf { it.gp } } ?: 0
            for (p in w.players) {
                val s = p.stats.ofSeason(season).filter { it.titleId == id && (w.teams.getOrNull(it.teamId)?.parentId ?: -1) < 0 }
                val gp = s.sumOf { it.gp }
                if (gp < gpMax * 0.5 || gp < 10) continue
                avg.getOrPut(p.mainRole) { ArrayList() }.add(s.sumOf { it.ratingSum } / gp)
            }
            out.appendLine("  season averages of regulars: " + t.lineup.joinToString(" | ") { role ->
                avg[role]?.takeIf { it.isNotEmpty() }?.let { v -> val m = v.average(); "%s n%d %.3f±%.3f max %.2f".format(t.role(role).short, v.size, m, sqrt(v.sumOf { (it - m) * (it - m) } / v.size), v.max()) } ?: "${t.role(role).short} -" })
            // How much each position's rating rides on the result: average rating in won and lost games, and how much a
            // regular's season average rises with the team's win rate (per 10 points of win rate).
            val wl = HashMap<String, DoubleArray>()
            for (f in w.fixtures) {
                if (!f.done || f.titleId != id) continue
                val rec = BoxStore.get(w, f.id) ?: continue
                for (g in rec.games) if (g.winner >= 0) for (l in g.lines) wl.getOrPut(l.roleId) { DoubleArray(4) }.let { if (l.team == g.winner) { it[0] += l.rating; it[1] += 1.0 } else { it[2] += l.rating; it[3] += 1.0 } }
            }
            out.appendLine("  rating in wins / losses: " + t.lineup.joinToString(" | ") { role -> wl[role]?.let { "%s %.3f / %.3f".format(t.role(role).short, it[0] / it[1].coerceAtLeast(1.0), it[2] / it[3].coerceAtLeast(1.0)) } ?: "${t.role(role).short} -" })
            // The same by engine (full engines / quick model) and by level (tier-1 leagues and internationals / the rest).
            val eng = HashMap<String, DoubleArray>()
            for (f in w.fixtures) {
                if (!f.done || f.titleId != id) continue
                val rec = BoxStore.get(w, f.id) ?: continue
                val q = f.id in quickIds
                val c = w.comps.getOrNull(f.compId)
                val top = c != null && (c.tier == CompTier.INTERNATIONAL || c.tier == CompTier.WORLDS || (c.tier == CompTier.LEAGUE && c.leagueId >= 0 && w.leagues[c.leagueId].tier == 1 && !w.leagues[c.leagueId].academy))
                for (g in rec.games) if (g.winner >= 0) for (l in g.lines) eng.getOrPut(l.roleId) { DoubleArray(16) }.let {
                    val o = (if (q) 4 else 0) + (if (l.team == g.winner) 0 else 2)
                    it[o] += l.rating; it[o + 1] += 1.0
                    val o2 = 8 + (if (top) 0 else 4) + (if (l.team == g.winner) 0 else 2)
                    it[o2] += l.rating; it[o2 + 1] += 1.0
                }
            }
            fun av(e: DoubleArray, o: Int) = e[o] / e[o + 1].coerceAtLeast(1.0)
            out.appendLine("  ratings W/L by engine (full | quick): " + t.lineup.joinToString(" | ") { role -> eng[role]?.let { e -> "%s %.2f/%.2f (%.3f) | %.2f/%.2f (%.3f)".format(t.role(role).short, av(e, 0), av(e, 2), (e[0] + e[2]) / (e[1] + e[3]).coerceAtLeast(1.0), av(e, 4), av(e, 6), (e[4] + e[6]) / (e[5] + e[7]).coerceAtLeast(1.0)) } ?: "-" } +
                "; games full %.0f%%".format(100 * (eng.values.firstOrNull()?.let { e -> (e[1] + e[3]) / (e[1] + e[3] + e[5] + e[7]).coerceAtLeast(1.0) } ?: 0.0)))
            // The running calibration at the end: each slot's level (full engines | quick model), spread, and won / lost averages.
            fun arr(k: String) = w.ratingCal[k]?.joinToString(" ") { "%.3f".format(it) } ?: "-"
            out.appendLine("  calibration: level full [${arr(id)}] quick [${arr("$id|q")}]; spread [${arr("$id|sd")}]; W/L full [${arr("$id|wl")}] quick [${arr("$id|wl|q")}]")
            out.appendLine("  calibration by month (levels' average full/quick, largest level full/quick, largest spread): " + (calMonths[id]?.joinToString(" | ") ?: "-"))
            out.appendLine("  ratings W/L by level (tier 1 + internationals | rest): " + t.lineup.joinToString(" | ") { role -> eng[role]?.let { e -> "%s %.2f/%.2f (%.3f) | %.2f/%.2f (%.3f)".format(t.role(role).short, av(e, 8), av(e, 10), (e[8] + e[10]) / (e[9] + e[11]).coerceAtLeast(1.0), av(e, 12), av(e, 14), (e[12] + e[14]) / (e[13] + e[15]).coerceAtLeast(1.0)) } ?: "-" })
            val slope = HashMap<String, ArrayList<Pair<Double, Double>>>()
            for (p in w.players) {
                val s = p.stats.ofSeason(season).filter { it.titleId == id && (w.teams.getOrNull(it.teamId)?.parentId ?: -1) < 0 }
                val gp = s.sumOf { it.gp }
                if (gp < gpMax * 0.5 || gp < 10) continue
                val wr = s.sumOf { it.w }.toDouble() / (s.sumOf { it.w } + s.sumOf { it.l }).coerceAtLeast(1)
                slope.getOrPut(p.mainRole) { ArrayList() }.add(wr to s.sumOf { it.ratingSum } / gp)
            }
            out.appendLine("  season average per 10 points of the team's win rate: " + t.lineup.joinToString(" | ") { role -> slope[role]?.takeIf { it.size >= 5 }?.let { v ->
                val mx = v.sumOf { it.first } / v.size; val my = v.sumOf { it.second } / v.size
                val b = v.sumOf { (it.first - mx) * (it.second - my) } / v.sumOf { (it.first - mx) * (it.first - mx) }.coerceAtLeast(1e-9)
                "%s %+.3f (at 50%%: %.3f)".format(t.role(role).short, b * 0.1, my + b * (0.5 - mx)) } ?: "${t.role(role).short} -" })
            val all = avg.flatMap { (role, v) -> v.map { role to it } }.sortedByDescending { it.second }
            for (k in listOf(10, 30)) {
                val top = all.take(k).groupingBy { it.first }.eachCount()
                out.appendLine("  top $k season averages: " + t.lineup.joinToString(" | ") { role -> "${t.role(role).short} ${top[role] ?: 0}" })
            }
            // Upsets.
            eloB[id]?.let { b ->
                out.appendLine("  by Elo gap before the match (<50 / 50-100 / 100-200 / 200-300 / 300+): favourite wins series " +
                    b.joinToString(" / ") { if (it[0] < 1) "-" else "%.0f%% (%d)".format(100 * it[1] / it[0], it[0].toInt()) } +
                    "; games " + b.joinToString(" / ") { if (it[2] < 1) "-" else "%.0f%% (Elo says %.0f%%)".format(100 * it[3] / it[2], 100 * it[4] / it[2]) })
            }
            strB[id]?.let { b ->
                out.appendLine("  by line-up strength gap (<2 / 2-4 / 4-7 / 7-11 / 11+): favourite wins series " +
                    b.joinToString(" / ") { if (it[0] < 1) "-" else "%.0f%% (%d)".format(100 * it[1] / it[0], it[0].toInt()) } +
                    "; games " + b.joinToString(" / ") { if (it[2] < 1) "-" else "%.0f%%".format(100 * it[3] / it[2]) })
            }
            out.appendLine("  Elo gap 50+, favourite wins (series; games against Elo): " + listOf("regular", "playoff", "full", "quick").joinToString(" | ") { k ->
                kinds["$id|$k"]?.let { v -> "%s %.0f%% of %d (games %.0f%%, Elo %.0f%%)".format(k, 100 * v[1] / v[0], v[0].toInt(), 100 * v[3] / v[2].coerceAtLeast(1.0), 100 * v[4] / v[2].coerceAtLeast(1.0)) } ?: "$k -" })
            // Meta: picks and bans against the patch in force; presence of each patch's strongest characters; tier lists.
            metaAcc[id]?.let { a ->
                val nChars = t.characters.size.toDouble()
                out.appendLine("  meta (patch strength): picks' mean place %.2f (random 0.50); picks from the patch's top 10 %.0f%% (random %.0f%%), top 5 %.0f%% (random %.0f%%), bottom fifth %.0f%% (random 20%%); bans' mean place %.2f, from the top 10 %.0f%%".format(
                    a[1] / a[0], 100 * a[2] / a[0], 100 * 10 / nChars, 100 * a[3] / a[0], 100 * 5 / nChars, 100 * a[4] / a[0], a[6] / a[5].coerceAtLeast(1.0), 100 * a[7] / a[5].coerceAtLeast(1.0)))
                val pres = presence.filterKeys { it.startsWith("$id|") && (patchGames[it] ?: 0) >= 30 }
                if (pres.isNotEmpty()) {
                    // Presence (games picked or banned) of each patch's 5 strongest, and where the 5 most present stand.
                    val top5 = pres.map { (k, m) -> val g = patchGames[k]!!.toDouble(); val pct = pctCache[k]!!
                        pct.entries.sortedByDescending { it.value }.take(5).sumOf { (m[it.key] ?: 0) / g } / 5 }
                    val most = pres.map { (k, m) -> val pct = pctCache[k]!!; m.entries.sortedByDescending { it.value }.take(5).sumOf { pct[it.key] ?: 0.5 } / 5 }
                    out.appendLine("    patches with 30+ games: ${pres.size}; the 5 strongest characters' presence %.0f%% of games; the 5 most present characters' mean place %.2f".format(100 * top5.average(), most.average()))
                }
                out.appendLine("    role metas (picks that fit the position's meta, against the position's pool): " + t.lineup.joinToString(" | ") { role ->
                    fitPos["$id|${RoleMeta.pos(role)}"]?.let { v -> "%s %.0f%% (pool %.0f%%)".format(t.role(role).short, 100 * v[1] / v[0], 100 * v[2] / v[0]) } ?: "${t.role(role).short} -" })
                val m = metaNow(t)
                val tl = dev.uem.em.mgmt.TierList.characters(w, t, null)
                val sa = tl.filter { it.first == "S" || it.first == "A" }.flatMap { it.second }
                out.appendLine("    tier list (all positions): S+A %d characters, mean place on the patch %.2f; S %s".format(sa.size, sa.map { m.pct[it.id] ?: 0.5 }.average(),
                    tl.first { it.first == "S" }.second.take(6).joinToString { "${it.name} %.2f".format(m.pct[it.id] ?: 0.5) }))
                tierAcc[id]?.let { a -> out.appendLine("    tier list (all positions), sampled monthly: S+A mean place on the patch %.2f (%d months)".format(a[0] / a[1], a[1].toInt())) }
                out.appendLine("    tier lists by position, sampled monthly (S+A that fit the role meta, against the pool; S+A mean place): " + t.lineup.joinToString(" | ") { role ->
                    tierPos["$id|$role"]?.let { v -> "%s %.0f%% (pool %.0f%%; %.2f)".format(t.role(role).short, 100 * v[0] / v[2], 100 * v[1] / v[2], v[3] / v[2]) } ?: "${t.role(role).short} -" })
                out.appendLine("    tier lists by position (S+A that fit the role meta, against the pool): " + t.lineup.joinToString(" | ") { role ->
                    val rl = dev.uem.em.mgmt.TierList.characters(w, t, t.role(role)).filter { it.first == "S" || it.first == "A" }.flatMap { it.second }.mapNotNull { t.charIndex[it.id] }
                    "%s %.0f%% (pool %.0f%%)".format(t.role(role).short, 100.0 * rl.count { RoleMeta.fitsMeta(m.drafting, m.bot, RoleMeta.pos(role), it) } / rl.size.coerceAtLeast(1), 100 * poolFit(t, role, m))
                })
            }
            // National squads named this season: academy players called up, for the biggest player pools.
            val pool = w.players.filter { p -> p.titleId == id && p.teamId >= 0 && !p.retired }.groupingBy { it.nat }.eachCount()
            val mine = squads.filterKeys { k -> w.teams.getOrNull(k.substringBefore('|').toInt())?.titleId == id }
            val totalAcad = mine.values.sumOf { it.first.size }; val totalPlayers = mine.values.sumOf { it.second }
            out.appendLine("    national squads named: ${mine.size}, players ${totalPlayers}, from academy teams $totalAcad")
            // The biggest player pools, and the United States in every game (a big nation whose clubs field many imports).
            val shown = natTeams().filter { it.titleId == id }.sortedByDescending { pool[it.nationalOf] ?: 0 }.let { l -> (l.take(6) + l.filter { it.nationalOf == "US" }).distinct() }
            for (nt in shown) {
                val named = mine.filterKeys { it.startsWith("${nt.id}|") }.values
                if (named.isEmpty()) continue
                out.appendLine("    national ${nt.nationalOf} (pool ${pool[nt.nationalOf] ?: 0}): squads ${named.size}, academy call-ups ${named.sumOf { it.first.size }}" +
                    named.flatMap { it.first }.distinct().take(4).joinToString(prefix = " (", postfix = ")").takeIf { named.any { it.first.isNotEmpty() } }.orEmpty() +
                    "; best tier-1 player left out CA %.0f".format(named.maxOf { it.third }))
            }
            // Academy teams: players at or above the senior bar of their main team's league.
            val acadTeams = w.teams.filter { it.titleId == id && it.parentId >= 0 && it.active }
            val strong = acadTeams.flatMap { at -> at.roster.mapNotNull { w.players.getOrNull(it) }.filter { p ->
                val parent = w.teams.getOrNull(at.parentId) ?: return@filter false
                val senior = parent.roster.mapNotNull { w.players.getOrNull(it) }.filter { it.mainRole == p.mainRole }
                senior.isNotEmpty() && p.ca > senior.maxOf { it.ca } + 3 } }
            out.appendLine("    academy players clearly better than their main team's starter in their position: ${strong.size} of ${acadTeams.sumOf { it.roster.size }}" +
                strong.take(6).joinToString(prefix = " (", postfix = ")") { p ->
                    val joined = p.career.lastOrNull { it.teamId == p.teamId }
                    val parent = w.teams.getOrNull(w.teams[p.teamId].parentId)
                    val flags = listOfNotNull("under age".takeIf { Dates.ageAt(p.birth, w.day) < t.minAge }, "import-blocked".takeIf { parent != null && !dev.uem.em.mgmt.Imports.fitter(w, parent)(p) })
                    "${p.handle} CA %.0f (start %s) age %d, joined %s %s%s".format(p.ca, ca0[p.id]?.let { "%.0f".format(it) } ?: "new", Dates.ageAt(p.birth, w.day),
                        joined?.type ?: "?", joined?.let { Dates.format(it.day) } ?: "?", if (flags.isEmpty()) "" else " [" + flags.joinToString() + "]") })
            out.appendLine("    academy players old enough and clearly better than every senior player of their position at the main club, on the 1st of each month (eligible / of them listed / import-blocked): " +
                (stuckMonthly[id]?.joinToString(" | ") ?: "-"))
            acadSign[id]?.let { out.appendLine("    academy signings (free agents or other clubs' players): ${it[0]}; at or above the senior bar on the day: ${it[1]}" +
                (acadSignEx[id]?.joinToString("; ", " (", ")") ?: "")) }
            acadJust[id]?.let { out.appendLine("    national call-ups of academy players: ${it[0]}; with a tier-1 player of the same nation and position and a higher CA left out: ${it[1]}") }
            val promoted = w.transfers.filter { it.kind == "promoted" && w.teams.getOrNull(it.toTeam)?.titleId == id }
            out.appendLine("    academy players promoted during the run: ${promoted.size}" + promoted.groupingBy { Dates.format(it.day).takeLast(8) }.eachCount().entries.joinToString(prefix = " (", postfix = ")") { "${it.key}: ${it.value}" })
            for (c in w.comps.filter { it.titleId == id && it.tier == CompTier.LEAGUE && it.season == season && it.done && it.split > 0 && it.leagueId >= 0 && w.leagues[it.leagueId].tier == 1 && !w.leagues[it.leagueId].academy }) {
                val st = c.stages.firstOrNull()?.standings ?: continue
                if (st.isEmpty()) continue
                val pct = st.map { s -> s.w.toDouble() / (s.w + s.l).coerceAtLeast(1) }.sortedDescending()
                out.appendLine("    ${c.name}: best %d-%d (%.0f%%), 2nd %.0f%%, worst %.0f%%; champion %s (Elo rank %d of %d)".format(
                    st.maxByOrNull { it.w.toDouble() / (it.w + it.l).coerceAtLeast(1) }!!.w, st.maxByOrNull { it.w.toDouble() / (it.w + it.l).coerceAtLeast(1) }!!.l,
                    100 * pct[0], 100 * pct.getOrElse(1) { 0.0 }, 100 * pct.last(), w.teams[c.placements[0]].short,
                    c.teamIds.sortedByDescending { w.teams[it].elo }.indexOf(c.placements[0]) + 1, c.teamIds.size))
            }
        }
        println(out)
        java.io.File("build/role-awards.txt").writeText(out.toString())
    }
}
