package dev.uem.em.sim

import dev.uem.em.core.Rng
import dev.uem.em.core.clamp
import dev.uem.em.core.logistic
import dev.uem.em.titles.Phase
import dev.uem.em.titles.TitleDef
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Fast simulation (Settings → Simulation detail → Fast): matches no one is watching and that keep
 * no replay are played by a quick statistical model instead of the 2D engines. The winner comes
 * from the teams' strength, draft and form; kills, gold, damage, rounds and the other box-score
 * numbers are drawn to match each game's typical values from the full engines. No replay exists for
 * these games. Your matches, followed teams and everything you watch always use the full engines.
 */
object QuickSim {
    /** Share of a hero's ability damage that is magic (its kit). */
    fun magicShareOf(pc: PlayerCtx): Double {
        var mg = 0.0; var all = 0.0
        for (a in Abilities.kit(pc.charId, pc.char).actives) for (f in a.fx) if (f.k == Abilities.DMG && f.dmgType != 2) { all += f.p.toDouble(); if (f.dmgType == 1) mg += f.p.toDouble() }
        val cls = (pc.char?.cls ?: "").lowercase()
        if (MobaEngine.RX_MARKSMAN.containsMatchIn(cls) || pc.role.isCarry) all += maxOf(1.0, all * 0.6)
        return if (all <= 0.0) (if (MobaEngine.RX_MAGE.containsMatchIn(cls)) 1.0 else 0.0) else mg / all
    }

    /**
     * How strongly the quick model follows the strength gap, per game, so that a favourite wins about as often as on the
     * full engines (measured by QuickCalibrationTest: the same series on both). 1 = the model's base curve.
     */
    val SLOPE = HashMap(mapOf("mlbb" to 0.85, "hok" to 1.9, "dota2" to 0.9, "lol" to 1.1, "wildrift" to 0.8, "valorant" to 0.36, "cs2" to 0.18))
    fun slope(titleId: String) = SLOPE[titleId] ?: 1.0
    /**
     * Kills of an average game where the full engine's number moves with the patches: League of Legends has 23 in a new career and 28 in its third season
     * (31 in 211 professional games of 2024 and 2025), Honor of Kings 20 and 24. The other games stay within one kill of QuickTables.
     */
    private val KILL_LEVEL = mapOf("lol" to 26.0, "hok" to 21.0)

    /** Typical kills per game in the full engines (both teams). */
    private val KILLS = mapOf("mlbb" to 28.0, "wildrift" to 30.0, "hok" to 27.0, "lol" to 30.0, "dota2" to 42.0)

    /**
     * The winners' usual share of a game's kills in this model (the average of `share` in [moba]: 0.62 plus a little
     * for a gap in strength): the farm and gold tilt ([farmRate]) is centred on it, so a game as one-sided as most gets
     * the tables' winner and loser rates.
     */
    const val FARM_SHARE = 0.656
    /** Honor of Kings' winners end a little less far ahead in gold for their share of the kills than its table says (59 % in the middle third of the full engine's games). */
    private val GOLD_LEAD = mapOf("hok" to 0.88)
    /** Gold a minute (as shown) that few players of the full engines' games pass; a quarter more is the most they reach, there and here. */
    private val GOLD_PACE = mapOf("lol" to 520.0, "dota2" to 850.0, "mlbb" to 740.0, "hok" to 840.0, "wildrift" to 540.0)

    /**
     * Creep score and gold per minute for one side, by how one-sided the game was (December 2026): the full engines'
     * winners out-farm the losers little in close games and by far in stomps, since the team behind gives up last hits to
     * the side that controls the map (MobaEngine.MAP_PRESSURE). [lead]: relative lead in kills for gold, or in gold for creep score
     * (0: even kills, 1: as one-sided as most games, 2: twice as much). The two sides' total stays the tables', and the winners' lead over the losers
     * grows evenly with [lead].
     */
    fun farmRate(r: QuickTables.Rate, winner: Boolean, lead: Double): Double {
        val both = r.win + r.lose
        if (r.lose <= 0.0) return if (winner) both else 0.0
        val gap = maxOf(0.0, r.win / r.lose - 1) * lead
        return both * (if (winner) 1 + gap else 1.0) / (2 + gap)
    }

    /**
     * Which neutral objectives a fast-simulated game's teams took (the same codes as the full engine):
     * spawned ones only, weighted by how often each is taken, League's drake rule and souls.
     */
    fun quickObjectives(t: TitleDef, world: dev.uem.em.model.World?, count: IntArray, dur: Int, rng: Rng): IntArray {
        val cfg = t.moba ?: return IntArray(0)
        val kinds = dev.uem.em.titles.Neutrals.of(world, t.id)
        val minutes = dur / 60.0
        val avail = cfg.objectives.withIndex().filter { (_, o) -> o.spawn < minutes }
        if (avail.isEmpty()) return IntArray(0)
        fun weight(id: String) = when (id) { "drake", "turtle", "tyrant", "wisdom" -> 3.0; "baron", "lord", "overlord", "shadow", "shadowtyrant", "tormentor" -> 1.5; "roshan" -> 1.2; "elder", "tempest" -> 0.35; else -> 1.0 }
        val drakeKinds = kinds.filter { it.objId == "drake" && !it.killerOnly }
        val seq = ArrayList<dev.uem.em.titles.NeutralDef>()
        if (drakeKinds.isNotEmpty()) {
            val pool = drakeKinds.toMutableList()
            repeat(minOf(3, pool.size)) { seq.add(pool.removeAt(rng.int(0, pool.size - 1))) }
        }
        var drakesTaken = 0
        val drakesBy = IntArray(2); val souls = BooleanArray(2)
        val out = ArrayList<Int>()
        for (side in 0..1) repeat(count[side]) {
            val (idx, o) = rng.weighted(avail) { weight(it.value.id) }
            val kind = when {
                o.id == "drake" && seq.isNotEmpty() -> seq[minOf(drakesTaken++, seq.size - 1)]
                else -> kinds.firstOrNull { it.objId == o.id && !it.killerOnly && it.fromKill <= 1 }
            }
            out.add((if (kind != null) kinds.indexOf(kind) + 1 else 500 + idx) * 2 + side)
            if (o.id == "drake") {
                drakesBy[side]++
                val soulDef = seq.lastOrNull()
                if (soulDef != null && soulDef.soulAt > 0 && drakesBy[side] >= soulDef.soulAt && !souls[side] && !souls[1 - side]) { souls[side] = true; out.add((1000 + kinds.indexOf(soulDef) + 1) * 2 + side) }
            }
        }
        return out.toIntArray()
    }

    /** The minute from which an objective of [GameRecord.objs] can be taken, by its code (without the side); null for the experience runes, which are no first objective in the full engine either. */
    internal fun spawnOf(t: TitleDef, kinds: List<dev.uem.em.titles.NeutralDef>, code: Int): Double? {
        val all = t.moba?.objectives ?: return null
        val o = if (code >= 500) all.getOrNull(code - 500) else kinds.getOrNull(code - 1)?.let { k -> all.firstOrNull { it.id == k.objId } }
        return o?.takeIf { it.kind != "xp" }?.spawn
    }

    /**
     * [won]: the side that won the game, when that is known already (see mgmt.AmateurBooks); -1: the game decides. [bloody]: how many kills such a
     * game has when it is not a professional one (0: as professionals play; see mgmt.SoloMatches).
     */
    fun moba(t: TitleDef, teams: List<TeamCtx>, comp: Array<CompEval>, rng: Rng, world: dev.uem.em.model.World? = null, won: Int = -1, bloody: Double = 0.0): GameOutcome {
        val cfg = t.moba!!
        val book = StatBook(teams, t)
        fun idx(k: String) = book.idx(k)
        val K = idx("k"); val D = idx("d"); val A = idx("a"); val GOLD = idx("gold"); val CS = idx("cs"); val DMG = idx("dmg"); val TAKEN = idx("taken")
        val HEAL = idx("heal"); val VISION = idx("vision"); val OBJ = idx("obj"); val TOWERS = idx("towers"); val DN = idx("dn")
        val diff = ((teams[0].overall - teams[1].overall) + (comp[0].total - comp[1].total) * 8) * slope(t.id) + rng.normal(0.0, 3.5)
        val p0 = logistic(diff / 5.0)
        val winner = (if (rng.chance(p0)) 0 else 1).let { if (won >= 0) won else it }
        val dominance = abs(p0 - 0.5) * 2
        // Game length and kills as the full engines play them (QuickTables), a lopsided game a little shorter.
        val tab = QuickTables.T[t.id]
        val dur = ((tab?.len?.times(1.05) ?: (cfg.avgLength * 60.0)) * clamp(rng.normal(1.0, 0.15) * (1 - dominance * 0.12), 0.6, 1.6)).roundToInt()
        // How bloody and how one-sided games are varies as on the full engines and in professional games (211 games of 2024 and 2025: 31 kills give or take
        // 8.6, a gap of 15 kills or more in a quarter of them; now and then the winners have fewer kills than the losers).
        val total = max(6, ((if (bloody > 0) bloody else KILL_LEVEL[t.id] ?: tab?.kills ?: KILLS[t.id] ?: 28.0) * min(1.9, lognormal(if (bloody > 0) 0.22 else 0.26, rng))).roundToInt())
        val share = clamp(0.61 + dominance * 0.1 + rng.normal(0.0, 0.085), 0.44, 0.86)
        val kills = IntArray(2)
        kills[winner] = (total * share).roundToInt(); kills[1 - winner] = total - kills[winner]
        val sk = Phase.SKIRMISH.ordinal; val tf = Phase.TEAMFIGHT.ordinal; val sv = Phase.SURVIVAL.ordinal
        fun jungler(pc: PlayerCtx) = pc.roleId in cfg.junglers
        // Kill share by position from the patch's role meta (the carry first, the support last).
        val prio = dev.uem.em.titles.RoleMeta.killPriority(world, t.id)
        // Each position's share of the kills and deaths as on the full engines, tilted by this patch's role meta (against the
        // starting one) and the player's skill.
        val prio0 = dev.uem.em.titles.RoleMeta.killPriority(null, t.id)
        fun posOf(pc: PlayerCtx) = dev.uem.em.titles.RoleMeta.pos(pc.roleId)
        // What the hero is matters as well as where it plays (a tank in mid takes fewer kills than a mage there, a marksman
        // in the top lane more than a fighter): each class against its position, as measured on the full engines (the class
        // it plays there: Senna in the bot lane is a marksman, see RoleMeta.playFamily).
        val clsAdj = HashMap<PlayerCtx, QuickTables.Cls?>()
        fun cls(pc: PlayerCtx) = clsAdj.getOrPut(pc) { QuickTables.cls(tab, pc.roleId, dev.uem.em.titles.RoleMeta.playFamily(pc.char, pc.roleId)) }
        fun killW(pc: PlayerCtx): Double {
            val r = tab?.roles?.get(pc.roleId) ?: return (0.25 + 1.3 * (prio[posOf(pc)] ?: 0.6)) * (pc.phase[sk] / 70).let { it * it }
            val meta = (prio[posOf(pc)] ?: 0.6) / (prio0[posOf(pc)] ?: 0.6)
            return maxOf(0.005, r.killShare) * meta * (pc.phase[sk] / 70).let { it * it } * (cls(pc)?.k ?: 1.0)
        }
        fun deathW(pc: PlayerCtx): Double {
            val r = tab?.roles?.get(pc.roleId) ?: return (if (pc.role.isSupport) 1.3 else 1.0) * (70 / pc.phase[sv].coerceAtLeast(20.0))
            return maxOf(0.01, r.deathShare) * (70 / pc.phase[sv].coerceAtLeast(20.0)) * (cls(pc)?.d ?: 1.0)
        }
        fun assistP(pc: PlayerCtx): Double {
            val r = tab?.roles?.get(pc.roleId) ?: return clamp(0.35 + pc.phase[tf] / 250 + (if (pc.role.isSupport) 0.15 else 0.0), 0.2, 0.85)
            // (In a ranked game people die alone more often: more kills, fewer hands in each.)
            return clamp(r.assist * (0.8 + pc.phase[tf] / 350) * (cls(pc)?.a ?: 1.0) * (if (bloody > 0) 0.75 else 1.0), 0.02, 0.97)
        }
        for (side in 0..1) {
            val mine = teams[side].players; val theirs = teams[1 - side].players
            if (mine.isEmpty() || theirs.isEmpty()) continue
            // The weights hold for the whole game: worked out once, not for every kill.
            val us = mine.indices.toList(); val them = theirs.indices.toList()
            val kw = DoubleArray(mine.size) { maxOf(0.001, killW(mine[it])) }
            // (No player is worth more than twice their share of the kills, however strong the hero, the position and the hands on it.)
            val fair = kw.average(); for (i in kw.indices) kw[i] = min(kw[i], fair * 2.1)
            val dw = DoubleArray(theirs.size) { maxOf(0.001, deathW(theirs[it])) }
            // Position, hero and skill together: nobody is caught more than 1.7 times as often as the average of their team.
            val even = dw.average(); for (i in dw.indices) dw[i] = dw[i].coerceIn(even * 0.5, even * 1.7)
            // Who has died often plays safer, as on the full engines (MobaEngine.Rules.safer): a losing team's deaths spread over it.
            val died = IntArray(theirs.size); val often = max(2.0, kills[side] * 0.7 / theirs.size)
            fun exposed(i: Int) = dw[i] * (if (died[i] <= often) 1.0 else max(0.2, Math.pow(if (bloody > 0) 0.88 else if (t.id == "dota2") 0.68 else 0.76, died[i] - often)))
            val ap = DoubleArray(mine.size) { assistP(mine[it]) }
            val own = IntArray(mine.size)
            repeat(kills[side]) { n ->
                var k = rng.weighted(us) { kw[it] }
                // Teams share kills, as on the full engines (MobaEngine's kill credit): a player who already has a big share
                // of them often leaves the last hit to a teammate. With every kill drawn afresh one player ended with 60 % or
                // more of the team's kills in 11-12 % of the games, against 2-3 % there.
                if (own[k] >= 4 && mine.size > 1) {
                    val had = own[k].toDouble() / n
                    if (had > 0.38 && rng.chance(((had - 0.38) * 2.2 + 0.12).coerceAtMost(0.7))) { val first = k; k = rng.weighted(us.filter { it != first }) { kw[it] } }
                }
                own[k]++
                val v = rng.weighted(them) { exposed(it) }
                died[v]++
                book.add(mine[k].p.id, K, 1.0); book.add(theirs[v].p.id, D, 1.0)
                for (i in us) if (i != k && rng.chance(ap[i])) book.add(mine[i].p.id, A, 1.0)
            }
        }
        val minutes = dur / 60.0
        // How one-sided the game was: the farm and gold follow it (farmRate).
        val lead = clamp((share - 0.5) / (FARM_SHARE - 0.5), 0.0, 1.7) * (GOLD_LEAD[t.id] ?: 1.0)
        // Every other statistic per minute by position, for a winning or a losing team, as on the full engines.
        val tabled = tab != null && teams.all { tc -> tc.players.all { tab.roles.containsKey(it.roleId) } }
        val objCount = IntArray(2)
        val avgSk = teams.flatMap { it.players }.map { it.phase[sk] }.average().takeIf { !it.isNaN() } ?: 68.0
        if (tabled) for (side in 0..1) for (pc in teams[side].players) {
            val role = tab!!.roles[pc.roleId]!!
            // A better player in the game gets a little more (centred on the game's players, so averages stay as measured).
            val skill = 1 + (pc.phase[sk] - avgSk) / 400
            val ca = cls(pc)
            for ((key, r) in role.stats) {
                val i = idx(key); if (i < 0) continue
                // Small leads leave both teams free to farm. Once one side controls
                // the map, its opponents lose access to waves much more quickly.
                val rate = when (key) {
                    "cs" -> farmRate(r, side == winner, 0.0)
                    "gold" -> farmRate(r, side == winner, lead)
                    else -> if (side == winner) r.win else r.lose
                }
                val mean = rate * minutes * skill * (ca?.stats?.get(key) ?: 1.0)
                val v = if (mean < 4) poisson(mean, rng).toDouble() else mean * lognormal(minOf(r.cv, 1.5), rng)
                book.add(pc.p.id, i, v)
                if (i == OBJ) objCount[side] += v.roundToInt()
            }
        }
        // Split access to waves by simulated economy: in a game with two fifths of the usual gold gap (the tables') neither side gives up any, with the
        // usual gap as much as usual. Keep each player's individual roll above, without another draw or a forced lane win.
        if (tabled && CS >= 0 && GOLD >= 0) {
            fun economy(side: Int) = teams[side].players.sumOf { book.value(it.p.id, GOLD) }
            val gap = economy(winner) / maxOf(1.0, economy(1 - winner)) - 1.0
            val usual = tab!!.roles.values.sumOf { it.stats["gold"]?.win ?: 0.0 } / maxOf(1.0, tab.roles.values.sumOf { it.stats["gold"]?.lose ?: 0.0 }) - 1.0
            val pressure = clamp((gap - usual * 0.4) / maxOf(0.05, usual * 0.6), 0.0, 2.0)
            for (side in 0..1) for (pc in teams[side].players) {
                val rate = tab.roles.getValue(pc.roleId).stats["cs"] ?: continue
                val base = farmRate(rate, side == winner, 0.0)
                if (base > 0) {
                    val factor = farmRate(rate, side == winner, pressure) / base
                    book.add(pc.p.id, CS, book.value(pc.p.id, CS) * (factor - 1.0))
                }
            }
        }
        // Within what a player can do: the rolls above have long tails (856 creeps in 39 minutes, 22 a minute), the full
        // engines' games do not. Up to the usual best nothing changes, beyond it the rest is squeezed in below the limit.
        if (tabled) for (side in 0..1) for (pc in teams[side].players) {
            fun within(i: Int, usual: Double, more: Double) {
                if (i < 0) return
                val v = book.value(pc.p.id, i); val knee = usual * minutes
                if (v > knee) { val room = knee * more; book.add(pc.p.id, i, knee + room * (1 - kotlin.math.exp(-(v - knee) / room)) - v) }
            }
            within(CS, (MobaEngine.CS_PACE[t.id] ?: 1000f).toDouble(), 0.2)
            within(GOLD, GOLD_PACE[t.id] ?: 1e9, 0.25)
        }
        if (!tabled) for (side in 0..1) for (pc in teams[side].players) {
            val win = side == winner
            val csPerMin = if (pc.role.isSupport) 1.4 else if (jungler(pc)) (if (t.id == "lol" || t.id == "dota2") 5.6 else 2.2) else if (pc.role.isCarry) 8.6 else 7.6
            val cs = csPerMin * minutes * (0.85 + pc.phase[Phase.LANING.ordinal] / 450) * (if (win) 1.05 else 0.93) * rng.normal(1.0, 0.07)
            book.add(pc.p.id, CS, cs * (MobaEngine.SHOW_CS[t.id] ?: 1f))
            val gold = cfg.gpm * minutes * (if (pc.role.isSupport) 0.62 else if (pc.role.isCarry) 1.2 else 1.0) * (if (win) 1.1 else 0.9) + book.value(pc.p.id, K) * 280 + book.value(pc.p.id, A) * 110
            book.add(pc.p.id, GOLD, gold * MobaEngine.showGold(t.id))
            book.add(pc.p.id, DMG, gold * (if (pc.role.isSupport) 0.55 else if (pc.role.isCarry) 1.25 else 1.0) * rng.normal(1.0, 0.12) * 1.4)
            book.add(pc.p.id, TAKEN, gold * (if (pc.role.isSupport) 0.9 else 1.1) * rng.normal(1.0, 0.15) * 1.2)
            if (HEAL >= 0 && pc.role.isSupport) book.add(pc.p.id, HEAL, minutes * 180 * rng.normal(1.0, 0.3))
            if (MobaEngine.hasWards(t.id)) book.add(pc.p.id, VISION, minutes * (if (pc.role.isSupport) 2.2 else if (jungler(pc)) 1.2 else 0.6))
            if (DN >= 0 && !pc.role.isSupport && !jungler(pc)) book.add(pc.p.id, DN, minutes * 0.4 * rng.normal(1.0, 0.3))
        }
        // Structures and objectives: the winner takes most (from the tables above when the game has them).
        if (!tabled) for (side in 0..1) {
            val ps = teams[side].players; if (ps.isEmpty()) continue
            val towers = (if (side == winner) rng.int(6, 10) else rng.int(0, 4)).toDouble()
            repeat(towers.toInt()) { book.add(rng.pickCtx(ps) { if (it.role.isSupport) 0.5 else 1.0 }.p.id, TOWERS, 1.0) }
            val objs = if (side == winner) rng.int(2, 5) else rng.int(0, 2)
            repeat(objs) { book.add((ps.firstOrNull { jungler(it) } ?: ps[0]).p.id, OBJ, 1.0) }
            objCount[side] = objs
        }
        val objTakes = quickObjectives(t, world, objCount, dur, Rng.derive("qobj", t.id, dur, winner, teams[0].players.firstOrNull()?.p?.id ?: 0))
        // Item builds as the game's gold allows (fast mode: no item-by-item decisions, same build logic).
        if (dev.uem.em.titles.Items.hasItems(t.id)) {
            val magic = DoubleArray(2) { s -> teams[s].players.map { magicShareOf(it) }.average().takeIf { v -> !v.isNaN() } ?: 0.3 }
            val itemTable = dev.uem.em.titles.Items.table(world, t.id)
            for ((side, tc) in teams.withIndex()) for (pc in tc.players) {
                val brng = Rng.derive("qbuild", t.id, pc.p.id, pc.charId ?: "", dur)
                val cls = pc.char?.cls ?: ""
                val prof = dev.uem.em.titles.Items.profile(cls, pc.role.isSupport, magicShareOf(pc), tc.players.none { MobaEngine.RX_TANK.containsMatchIn((it.char?.cls ?: "").lowercase()) }, brng)
                // (Half an item more: boots and support items cost less than the typical item.)
                val n = (book.value(pc.p.id, GOLD) / MobaEngine.showGold(t.id) / (cfg.gpm * MobaEngine.itemMinutes(t.id)) + 0.5).toInt().coerceIn(1, 6)
                val items = dev.uem.em.titles.Items.quickBuild(world, t.id, n, prof, magic[1 - side], brng, jungler(pc), itemTable)
                book.lines.firstOrNull { it.playerId == pc.p.id }?.items?.addAll(items.map { it.id })
            }
        }
        // Rune pages (runes, emblems, arcana, talents) and spells for the box score; the same choices as the full engine makes.
        for (tc in teams) for (pc in tc.players) {
            val line = book.lines.firstOrNull { it.playerId == pc.p.id } ?: continue
            val pg = dev.uem.em.titles.Runes.page(world, t.id, pc.charId ?: "", pc.char?.cls ?: "", pc.role.isSupport, magicShareOf(pc), Rng.derive("qrunes", t.id, pc.p.id, pc.charId ?: ""))
            if (pg != null) line.runes.addAll(pg.entries.map { it.id })
            val laneIdx = if (t.lineup.indexOf(pc.role.id) == 0) 0 else 1
            line.spells.addAll(dev.uem.em.titles.Spells.choose(world, t.id, jungler(pc), laneIdx, pc.role.isSupport, pc.role.isCarry, pc.char?.cls ?: "", Rng.derive("qspells", t.id, pc.p.id, pc.charId ?: "")).map { it.id })
        }
        book.finalise()
        book.metaWorld = world
        book.quick = true
        book.rate(winner) { l ->
            val kk = book.get(l, K); val d = book.get(l, D); val a = book.get(l, A)
            (kk * 3 + a * 1.5 + 1) / (d * 2 + 2) + book.get(l, GOLD) / MobaEngine.showGold(t.id) / 1000 * 0.25 + book.get(l, DMG) / 15000 + book.get(l, HEAL) / 20000 + book.get(l, OBJ) * 0.4 + book.get(l, TOWERS) * 0.3 + book.get(l, VISION) / 40
        }
        // Early-game numbers consistent with this box score (its own random stream: the game itself is unchanged).
        val byPid = HashMap<Int, PlayerCtx>(); for (tc in teams) for (pc in tc.players) byPid[pc.p.id] = pc
        val kinds = dev.uem.em.titles.Neutrals.of(world, t.id)
        val early = Early.quick(t, book.lines, winner, dur, objTakes, { spawnOf(t, kinds, it) }, { l -> byPid[l.playerId]?.let { killW(it) } ?: 0.0 }, { l -> byPid[l.playerId]?.let { deathW(it) } ?: 0.0 },
            Rng.derive("qearly", t.id, dur, winner, teams[0].players.firstOrNull()?.p?.id ?: 0))
        return GameOutcome(winner, dur, kills, book, objs = objTakes, early = early)
    }

    /** A game that side [won] is known to have won: played again with a little more for that side each time until it does. */
    fun shooter(t: TitleDef, teams: List<TeamCtx>, comp: Array<CompEval>, firstAttack: Int, rng: Rng, world: dev.uem.em.model.World? = null, won: Int = -1): GameOutcome {
        var more = 0.0
        while (true) {
            val g = shooter(t, teams, comp, firstAttack, rng, world, if (won < 0) null else DoubleArray(2) { if (it == won) more else -more })
            if (won < 0 || g.winner == won) return g
            more += 1.5
        }
    }

    private fun shooter(t: TitleDef, teams: List<TeamCtx>, comp: Array<CompEval>, firstAttack: Int, rng: Rng, world: dev.uem.em.model.World?, extra: DoubleArray?): GameOutcome {
        val cfg = t.tactical!!
        val book = StatBook(teams, t)
        fun idx(k: String) = book.idx(k)
        val K = idx("k"); val D = idx("d"); val A = idx("a"); val DMG = idx("dmg"); val FK = idx("fk"); val FD = idx("fd"); val CLUTCH = idx("clutch")
        val PLANT = idx("plant"); val DEFUSE = idx("defuse"); val KAST = idx("kast"); val HS = idx("hs"); val MK = idx("mk"); val UTIL = idx("util")
        val str = DoubleArray(2) { teams[it].overall + comp[it].total * 6 + rng.normal(0.0, 2.0) + (extra?.get(it) ?: 0.0) }
        val aim = Phase.AIM.ordinal; val entry = Phase.ENTRY.ordinal; val ut = Phase.UTILITY.ordinal
        val score = IntArray(2)
        var attack = firstAttack
        var round = 0
        var ot = false
        val defEdge = if (t.id == "cs2") 0.08 else 0.0
        val tab = QuickTables.T[t.id]
        // Headshots per kill and assists per teammate kill as on the full engines.
        val hsPerKill = tab?.let { tb -> val hs = tb.roles.values.map { r -> r.stats["hs"]?.let { (it.win + it.lose) / 2 } ?: 0.0 }.average(); val kpr = tb.kills / 10 / maxOf(1.0, tb.rounds); if (kpr > 0) clamp(hs / kpr, 0.1, 0.95) else 0.45 } ?: 0.45
        // The same economy as the full engine: who bought what each round (for the box score).
        val bank = ShooterEconomy.Bank(t, t.teamSize, "quick|${rng.next()}")
        val ult = Array(2) { IntArray(t.teamSize) }
        // The agent's class as well as the position (a flex player on a duelist frags like one), as on the full engines.
        val clsAdj = HashMap<PlayerCtx, QuickTables.Cls?>()
        fun cls(pc: PlayerCtx) = clsAdj.getOrPut(pc) { QuickTables.cls(tab, pc.roleId, dev.uem.em.titles.RoleMeta.classFamily(pc.char?.cls ?: "")) }
        while (true) {
            val def = 1 - attack
            val pistol = (round == 0 || round == cfg.half) && !ot
            val buys = Array(2) { s -> bank.teamBuy(s, pistol, teams[s].phase[Phase.ECONOMY.ordinal] / 100, teams[s].aggression / 100, cfg.fullBuy.toDouble(), rng, s == attack).second }
            val purchases = bank.buyRound(round, attack, buys, teams, ult, rng)
            val pAtk = logistic((str[attack] - str[def]) / 6.0 * slope(t.id) - defEdge + rng.normal(0.0, 0.25))
            val rw = if (rng.chance(pAtk)) attack else def
            val rl = 1 - rw
            val alive = arrayOf(teams[0].players.toMutableList(), teams[1].players.toMutableList())
            val roundKills = HashMap<Int, Int>()
            var first = true
            // Kills until the loser is wiped (or time / plant leaves a few alive).
            val loserKills = rng.int(0, 4).coerceAtMost(alive[rl].size - 1).coerceAtLeast(0)
            val winnerKills = if (rng.chance(0.78)) alive[rl].size else rng.int(2, alive[rl].size)
            var lk = 0; var wk = 0
            while ((wk < winnerKills || lk < loserKills) && alive[0].isNotEmpty() && alive[1].isNotEmpty()) {
                val ks = if (lk >= loserKills) rw else if (wk >= winnerKills) rl else if (rng.chance(winnerKills.toDouble() / (winnerKills + loserKills))) rw else rl
                // Kills and deaths by position as on the full engines (an entry fragger opens more rounds), then the player's aim.
                val killer = rng.pickCtx(alive[ks]) { (tab?.roles?.get(it.roleId)?.killShare ?: 0.2) * (it.phase[aim] / 70).let { a -> Math.pow(a, 1.4) } * (if (first && it.role.phaseArr[entry] > 0) 1.6 else 1.0) * (cls(it)?.k ?: 1.0) }
                val victim = rng.pickCtx(alive[1 - ks]) { (tab?.roles?.get(it.roleId)?.deathShare ?: 1.0) * (cls(it)?.d ?: 1.0) }
                alive[1 - ks].remove(victim)
                teams[ks].players.indexOf(killer).let { ki -> if (ki >= 0) { bank.onKill(ks, ki, purchases[ks].getOrNull(ki)?.weapon?.id); ult[ks][ki]++ } }
                book.add(killer.p.id, K, 1.0); book.add(victim.p.id, D, 1.0)
                if (tab == null) book.add(killer.p.id, DMG, 100.0 + rng.int(0, 60))
                if (rng.chance(hsPerKill)) book.add(killer.p.id, HS, 1.0)
                if (first) { book.add(killer.p.id, FK, 1.0); book.add(victim.p.id, FD, 1.0); first = false }
                if (tab != null) { for (m in teams[ks].players) if (m !== killer && rng.chance(clamp((tab.roles[m.roleId]?.assist ?: 0.15) * (0.8 + m.phase[ut] / 350) * (cls(m)?.a ?: 1.0), 0.01, 0.9))) book.add(m.p.id, A, 1.0) }
                else alive[ks].filter { it !== killer }.takeIf { it.isNotEmpty() && rng.chance(0.42) }?.let { m -> val a = rng.pickCtx(m) { it.phase[ut] }; book.add(a.p.id, A, 1.0); book.add(a.p.id, KAST, 0.0) }
                roundKills[killer.p.id] = (roundKills[killer.p.id] ?: 0) + 1
                if (ks == rw) wk++ else lk++
            }
            val planted = (rw == attack && rng.chance(if (tab != null) 0.7 else 0.55)) || (rw == def && rng.chance(if (tab != null) 0.1 else 0.25))
            val defused = rw == def && planted
            if (planted) { val pl = rng.pickCtx(teams[attack].players) { 1.0 }; book.add(pl.p.id, PLANT, 1.0); bank.onPlant(attack, teams[attack].players.indexOf(pl)) }
            if (defused) book.add(rng.pickCtx(teams[def].players) { 1.0 }.p.id, DEFUSE, 1.0)
            bank.endRound(rw, attack, Array(2) { s -> teams[s].players.indices.filter { teams[s].players[it] in alive[s] }.toSet() }, planted, (rw == attack && planted) || defused,
                how = if (defused) 2 else if (planted && rw == attack) 1 else 0)
            if (alive[rw].size == 1 && loserKills >= 3) book.add(alive[rw][0].p.id, CLUTCH, 1.0)
            for (s in 0..1) for (pc in teams[s].players) {
                val k = roundKills[pc.p.id] ?: 0
                if (tab == null && (k > 0 || pc in alive[s] || rng.chance(0.25))) book.add(pc.p.id, KAST, 1.0)
                if (k >= 3) book.add(pc.p.id, MK, 1.0)
                if (tab == null && rng.chance(if (t.id == "cs2") 0.6 else 0.35)) book.add(pc.p.id, UTIL, 1.0)
            }
            score[rw]++
            round++
            val target = cfg.roundsToWin
            if (!ot) {
                if (score[0] >= target || score[1] >= target) break
                if (score[0] == target - 1 && score[1] == target - 1) { ot = true; bank.fill(if (t.id == "cs2") 12500.0 else 5000.0) }
                if (round == cfg.half) { attack = 1 - attack; bank.resetHalf() }
            } else {
                attack = 1 - attack
                bank.fill(if (t.id == "cs2") 12500.0 else 5000.0)
                if (abs(score[0] - score[1]) >= 2 || round > 80) break
            }
        }
        val winner = if (score[0] > score[1]) 0 else 1
        val rounds = score[0] + score[1]
        // Damage, KAST and utility per round by position, for the winners and the losers, as on the full engines (damage
        // follows the player's kills).
        if (tab != null) for (s in 0..1) for (pc in teams[s].players) {
            val role = tab.roles[pc.roleId] ?: continue
            // Two players of each position in a game: its share of the kills is shared by them.
            val ca = cls(pc)
            val expK = role.killShare * (ca?.k ?: 1.0) * tab.kills / 2 * rounds / maxOf(1.0, tab.rounds)
            val myK = book.value(pc.p.id, K)
            fun rate(key: String) = (role.stats[key]?.let { if (s == winner) it.win else it.lose } ?: 0.0) * (ca?.stats?.get(key) ?: 1.0)
            if (DMG >= 0) book.add(pc.p.id, DMG, rate("dmg") * rounds * (0.45 + 0.55 * myK / maxOf(1.0, expK)) * maxOf(0.2, rng.normal(1.0, 0.12)))
            if (KAST >= 0) book.add(pc.p.id, KAST, minOf(rounds.toDouble(), (rate("kast") * rounds * maxOf(0.3, rng.normal(1.0, 0.08))).roundToInt().toDouble()))
            if (UTIL >= 0) book.add(pc.p.id, UTIL, poisson(rate("util") * rounds, rng).toDouble())
        }
        book.finalise()
        book.metaWorld = world
        book.quick = true
        book.rate(winner) { l ->
            0.4 + book.get(l, K) - book.get(l, D) * 0.55 + book.get(l, A) * 0.3 + book.get(l, KAST) / maxOf(1, rounds) * 2.2 + book.get(l, FK) * 0.4 - book.get(l, FD) * 0.2 + book.get(l, CLUTCH) * 0.9 + book.get(l, MK) * 0.5 + book.get(l, DMG) / 1200
        }
        return GameOutcome(winner, (rounds * (tab?.let { it.len / maxOf(1.0, it.rounds) } ?: 105.0)).roundToInt(), score, book, bank.econ())
    }

    /** A Poisson count with this mean (rare events: objectives, towers, utility). */
    fun poisson(mean: Double, rng: Rng): Int {
        if (mean <= 0) return 0
        if (mean > 30) return maxOf(0, rng.normal(mean, kotlin.math.sqrt(mean)).roundToInt())
        val l = kotlin.math.exp(-mean); var k = 0; var p = 1.0
        do { k++; p *= rng.next() } while (p > l)
        return k - 1
    }

    /** A multiplier with mean 1 and this coefficient of variation (never negative). */
    fun lognormal(cv: Double, rng: Rng): Double {
        if (cv <= 0) return 1.0
        val sg = kotlin.math.sqrt(kotlin.math.ln(1 + cv * cv))
        return kotlin.math.exp(rng.normal(0.0, sg) - sg * sg / 2)
    }
}
