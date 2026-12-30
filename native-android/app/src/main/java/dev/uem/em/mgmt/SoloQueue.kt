package dev.uem.em.mgmt

import dev.uem.em.core.Dates
import dev.uem.em.core.Pace
import dev.uem.em.core.Rng
import dev.uem.em.core.clamp
import dev.uem.em.core.runAll
import dev.uem.em.data.GameData
import dev.uem.em.gen.GenCtx
import dev.uem.em.gen.PlayerGen
import dev.uem.em.model.AttrGroup
import dev.uem.em.model.Attrs
import dev.uem.em.model.Message
import dev.uem.em.model.Player
import dev.uem.em.model.World
import dev.uem.em.sim.Ratings
import dev.uem.em.titles.Catalogue
import dev.uem.em.titles.Phase
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Solo queue: every player of the seven games has a ladder rating on his server. Solo queue rewards
 * individual skill (mechanics, laning, aim, clutch) and the hours put in; professional play also needs
 * teamwork, macro and shotcalling. So a ladder star is not always a good professional and a strong
 * professional who rarely queues can sit lower on the ladder. Amateurs who have never played
 * professionally appear at the top of the ladder: scouts find them there. Players' queue time is
 * practice (mechanics, character pool) at the cost of fatigue; teams set how much they ask for.
 */
object SoloQueue {
    /** Rating scale (internal): ~2750 is the top tier; displayed per game below. */
    private const val TOP = 2750.0

    private val TIERS = mapOf(
        "lol" to listOf("Iron" to 0, "Bronze" to 400, "Silver" to 800, "Gold" to 1150, "Platinum" to 1450, "Emerald" to 1700, "Diamond" to 1950, "Master" to 2250, "Grandmaster" to 2500, "Challenger" to 2700),
        "wildrift" to listOf("Iron" to 0, "Bronze" to 400, "Silver" to 800, "Gold" to 1150, "Platinum" to 1450, "Emerald" to 1700, "Diamond" to 1950, "Master" to 2250, "Grandmaster" to 2500, "Challenger" to 2700),
        "mlbb" to listOf("Warrior" to 0, "Elite" to 300, "Master" to 600, "Grandmaster" to 900, "Epic" to 1250, "Legend" to 1600, "Mythic" to 1950, "Mythical Honor" to 2250, "Mythical Glory" to 2500, "Mythical Immortal" to 2700),
        "hok" to listOf("Bronze" to 0, "Silver" to 400, "Gold" to 800, "Platinum" to 1150, "Diamond" to 1500, "Master" to 1850, "Grandmaster" to 2150, "Mythic" to 2450, "King" to 2700),
        "dota2" to listOf("Herald" to 0, "Guardian" to 450, "Crusader" to 850, "Archon" to 1200, "Legend" to 1550, "Ancient" to 1850, "Divine" to 2150, "Immortal" to 2450),
        "valorant" to listOf("Iron" to 0, "Bronze" to 350, "Silver" to 700, "Gold" to 1050, "Platinum" to 1400, "Diamond" to 1750, "Ascendant" to 2050, "Immortal" to 2350, "Radiant" to 2700),
        "cs2" to listOf("Grey" to 0, "Light blue" to 700, "Blue" to 1200, "Purple" to 1650, "Pink" to 2050, "Red" to 2400, "Gold" to 2650),
    )

    /** The names of the ranks ("Iron 4", "Divine 2"): a player can be called like one. */
    val RANKS: Set<String> = TIERS.values.flatMap { l -> l.map { it.first } }.toHashSet()

    /** The player's server (where their team plays, else their home region). */
    fun server(w: World, p: Player): String {
        val team = w.teams.getOrNull(p.teamId)
        val r = team?.region?.takeIf { it.isNotBlank() }?.let { GameData.expand(it).firstOrNull() } ?: GameData.regionOf(p.nat)
        return r
    }

    /** Individual skill for the ladder (0..100 scale like ratings). */
    fun soloSkill(w: World, p: Player): Double {
        val t = Catalogue.get(p.titleId)
        val role = t.role(p.mainRole)
        fun ph(x: Phase) = Ratings.core(p, t, role, x)
        val core = if (t.isMoba) 0.32 * ph(Phase.SKIRMISH) + 0.26 * ph(Phase.LANING) + 0.14 * ph(Phase.CLUTCH) + 0.12 * (if (p.mainRole.contains("jung")) ph(Phase.JUNGLE) else ph(Phase.MOVEMENT)) + 0.16 * ph(Phase.SURVIVAL)
        else 0.42 * ph(Phase.AIM) + 0.2 * ph(Phase.ENTRY) + 0.16 * ph(Phase.CLUTCH) + 0.12 * ph(Phase.MOVEMENT) + 0.1 * ph(Phase.SURVIVAL)
        // A personal knack for solo play (carry mentality, comfort playing alone): some are better there than their ratings say.
        val knack = Rng.derive(w.seed, "soloknack", p.id).normal(0.0, 3.0)
        return core + knack
    }

    /** Where a player's rating settles with his skill and effort. */
    fun target(w: World, p: Player, hours: Double): Double {
        val effort = clamp(hours / 12.0, 0.2, 1.4)
        val at = TOP + (soloSkill(w, p) - 70) * 42 - (1.2 - effort) * 160
        // The very best come close to the ladder's end and never sit on it together: the last points are the hardest.
        return if (at > HIGH) HIGH + (END - HIGH) * (1 - kotlin.math.exp((HIGH - at) / (END - HIGH))) else at
    }
    private const val HIGH = 3300.0
    private const val END = 3600.0

    private fun place(w: World, p: Player) {
        val rng = Rng.derive(w.seed, "soloplace", p.id)
        p.soloGrind = clamp(rng.normal(0.0, 0.45) + (if (p.pers.getOrElse(0) { 50 } > 70) 0.2 else 0.0), -1.0, 1.0)
        p.soloMmr = target(w, p, 12.0) + rng.normal(0.0, 60.0)
        p.soloPeak = p.soloMmr
    }

    private fun hoursOf(w: World, p: Player, busy: Boolean): Double {
        if (p.injuryUntil > w.day) return 0.0
        var h = 11.0 + 7.0 * p.soloGrind
        val team = w.teams.getOrNull(p.teamId)
        if (team != null) h *= listOf(0.55, 1.0, 1.55)[team.soloFocus.coerceIn(0, 2)] * (if (busy) 0.7 else 1.0)
        else h *= if (p.amateur) 1.6 else 1.2
        if (p.fatigue > 70) h *= 0.5
        team?.let { if (w.orgs[it.orgId].streamPolicy >= 2) h *= 1.25 } // streamers queue on stream
        return h.coerceAtLeast(0.0)
    }

    /** Weekly: everyone queues; ratings move toward skill and effort; practice and fatigue follow. */
    fun weekly(w: World) = weeklyParts(w).runAll()

    /** [weekly] in parts (see [Pace]): some thousands of players at a time, then the ladders game by game. */
    fun weeklyParts(w: World): Sequence<Unit> = sequence {
        val busyTeams = HashSet<Int>()
        for (f in w.fixtures) if (f.day in w.day - 3..w.day + 7) { busyTeams.add(f.a); busyTeams.add(f.b) }
        // Everyone's week is their own (their own draws, only their own numbers change): the simulation threads share it
        // out while this one waits, four blocks and then a pause.
        val n = w.players.size
        val played = ByteArray(n); val won = ByteArray(n)
        for (first in 0 until n step 4 * BLOCK) {
            dev.uem.em.game.Advance.parallel((first until minOf(n, first + 4 * BLOCK) step BLOCK).map { from -> java.util.concurrent.Callable { week(w, from until minOf(n, from + BLOCK), busyTeams, played, won) } })
            yield(Unit)
        }
        SoloMatches.note(w, played, won)
        yield(Unit)
        yieldAll(snapshotParts(w))
    }

    private const val BLOCK = 1500

    /** [played], [won]: the week's games and wins by player, for the record the single games are told from (see [SoloMatches]). */
    private fun week(w: World, ids: IntRange, busyTeams: Set<Int>, played: ByteArray, won: ByteArray) {
        for (i in ids) {
            val p = w.players[i]
            if (p.amateur && p.teamId >= 0) p.amateur = false // signed: a professional now
            if (p.retired || (p.teamId < 0 && !p.amateur && p.ca < 45)) continue
            if (p.soloMmr <= 0.0) place(w, p)
            val rng = Rng.derive(w.seed, "solo", p.id, w.day)
            val hours = hoursOf(w, p, p.teamId in busyTeams)
            val games = (hours * 1.3 * rng.float(0.7, 1.3)).roundToInt().coerceAtMost(100)
            val before = p.soloMmr
            if (games == 0) {
                if (p.soloMmr > 2250) p.soloMmr -= 12 // inactivity decay at the top
            } else {
                val tgt = target(w, p, hours)
                val k = minOf(1.0, games / 40.0) * 0.35
                p.soloMmr += (tgt - p.soloMmr) * k + rng.normal(0.0, 22.0 * sqrt(games / 20.0))
                val net = ((p.soloMmr - before) / 20.0).roundToInt()
                val wins = ((games + net) / 2).coerceIn(0, games)
                p.soloGames += games; p.soloWins += wins
                played[i] = games.toByte(); won[i] = wins.toByte()
                soloKda(Catalogue.get(p.titleId), p, games, wins, rng)?.let { (k, d, a) -> p.soloK += k; p.soloD += d; p.soloA += a }
                // Practice: character pool and a little mechanics; long sessions tire.
                if (p.teamId >= 0) p.fatigue = clamp(p.fatigue + games * 0.12, 0.0, 100.0)
                val t = Catalogue.get(p.titleId)
                if (t.characters.isNotEmpty() && p.profChar.isNotEmpty()) {
                    // Mostly what they climb with; one week in three it is something else they tried ([SoloMatches]), which can become a pick of its own.
                    val top = p.profChar.entries.sortedWith(compareByDescending<Map.Entry<String, Double>> { it.value }.thenBy { it.key }).let { l -> if (l.size > 3 && rng.chance(0.35)) l.drop(3) else l.take(3) }
                    val e = top[rng.int(0, top.size - 1)]
                    if (p.profChar[e.key]!! < 99) p.profChar[e.key] = minOf(99.0, e.value + games / 30.0)
                }
                if (games >= 25 && p.ca < p.pa && rng.chance(0.12)) {
                    for (i in 0 until Attrs.COUNT) if (Attrs.ALL[i].group == AttrGroup.Mechanical && rng.chance(0.3)) p.attrs[i] = minOf(99.0, p.attrs[i] + 1)
                    p.attrVersion++
                }
            }
            p.soloMmr = p.soloMmr.coerceIn(100.0, END)
            p.soloDelta = p.soloMmr - before
            if (p.soloMmr > p.soloPeak) p.soloPeak = p.soloMmr
        }
    }

    /** The week of the season a day falls in: week 1 = the season's first seven days (a season can have a 53rd). */
    fun weekOf(w: World, day: Int): Int = maxOf(1, (day - dev.uem.em.comp.Season.turn(w, w.season)) / 7 + 1)

    /**
     * This week's ladders, kept for history: each game's 60 best and every server's top 10, with rating, games,
     * wins, the week's change, server and team at the time. Seasons before the last one keep their top 30.
     */
    fun snapshot(w: World) = snapshotParts(w).runAll()

    private fun snapshotParts(w: World): Sequence<Unit> = sequence {
        val pace = Pace()
        val week = weekOf(w, w.day)
        val newWeek = w.soloWeeks.none { it.season == w.season && it.week == week }
        w.soloWeeks.removeAll { it.season == w.season && it.week == week }
        for (id in w.titles) {
            if (pace.due()) { yield(Unit); pace.go() }
            val all = ladder(w, id, null)
            if (newWeek) {
                Unsigned.weekly(w,all)
                LadderScout.challenges(w,all)
            }
            if (all.isEmpty()) continue
            val servers = all.associateWith { server(w, it) }
            val pick = LinkedHashSet(all.take(60))
            all.groupBy { servers[it]!! }.values.forEach { pick.addAll(it.take(10)) }
            val list = pick.sortedByDescending { it.soloMmr }
            val names = list.map { servers[it]!! }.distinct()
            w.soloWeeks.add(dev.uem.em.model.SoloWeek(id, w.season, week, w.day, list.map { it.id }.toIntArray(), list.map { it.soloMmr.roundToInt() }.toIntArray(),
                list.map { it.soloGames }.toIntArray(), list.map { it.soloWins }.toIntArray(), list.map { it.soloDelta.roundToInt() }.toIntArray(), list.map { it.teamId }.toIntArray(), emptyList(),
                names, list.map { names.indexOf(servers[it]!!) }.toIntArray()))
        }
        for (i in w.soloWeeks.indices) {
            val s = w.soloWeeks[i]
            if (s.season < w.season - 1 && s.ids.size > 30) w.soloWeeks[i] = dev.uem.em.model.SoloArchive.top(s, 30)
        }
    }

    /**
     * A week of ranked games in kills, deaths and assists: by position (carries kill, supports assist), by skill
     * (better players kill more and die less) and by the week's results. Games without a K/D/A have none.
     */
    private fun soloKda(t: dev.uem.em.titles.TitleDef, p: Player, games: Int, wins: Int, rng: Rng): Triple<Double, Double, Double>? {
        if (games <= 0 || t.statIndex["k"] == null || t.statIndex["d"] == null) return null
        val role = t.role(p.mainRole)
        val pos = dev.uem.em.titles.RoleMeta.pos(p.mainRole)
        val base = when {
            !t.isMoba -> doubleArrayOf(16.5, 15.0, 4.5)
            role.isSupport -> doubleArrayOf(2.6, 5.6, 13.0)
            pos == "jungle" -> doubleArrayOf(6.0, 5.2, 8.5)
            pos == "top" -> doubleArrayOf(5.6, 5.4, 5.5)
            else -> doubleArrayOf(7.4, 5.0, 6.5)
        }
        val len = if (t.id == "dota2") 1.35 else 1.0
        val wr = wins.toDouble() / games
        val skill = ((p.ca - 55) / 100.0).coerceIn(-0.25, 0.35)
        val k = base[0] * len * (1 + skill) * (0.8 + 0.4 * wr) * games * rng.float(0.9, 1.1)
        val d = base[1] * len * (1 - skill * 0.8) * (1.2 - 0.4 * wr) * games * rng.float(0.9, 1.1)
        val a = base[2] * len * (1 + skill * 0.5) * (0.8 + 0.4 * wr) * games * rng.float(0.9, 1.1)
        return Triple(k, d, a)
    }

    /** "6.1 / 4.0 / 7.2 · KDA 3.3" per game this season ("" without games or K/D/A). */
    fun kdaText(p: Player, short: Boolean = false): String {
        if (p.soloGames <= 0 || p.soloD + p.soloK <= 0.0) return ""
        val g = p.soloGames.toDouble()
        val ratio = (p.soloK + p.soloA) / maxOf(1.0, p.soloD)
        return if (short) "KDA %.1f".format(ratio) else "%.1f / %.1f / %.1f · KDA %.2f".format(p.soloK / g, p.soloD / g, p.soloA / g, ratio)
    }

    /** The season's numbers from the start (a new season, or a new game). */
    internal fun restart(p: Player) {
        p.soloGames = 0; p.soloWins = 0; p.soloPeak = p.soloMmr; p.soloDelta = 0.0
        p.soloK = 0.0; p.soloD = 0.0; p.soloA = 0.0
    }

    /** Season change: history line and a soft reset toward the middle of the top tiers. */
    fun rollover(w: World) {
        for (p in w.players) {
            if (p.soloMmr <= 0.0) continue
            if (p.soloGames > 0) p.soloHistory.add("${w.season - 1}|${p.soloMmr.roundToInt()}|${p.soloGames}|${p.soloWins}|${p.soloPeak.roundToInt()}|${p.soloK.roundToInt()}|${p.soloD.roundToInt()}|${p.soloA.roundToInt()}")
            if (p.soloHistory.size > 12) p.soloHistory.removeAt(0)
            p.soloMmr = p.soloMmr * 0.8 + 2000 * 0.2
            restart(p)
        }
    }

    /**
     * Monthly: amateurs break through on the ladder (strong mechanics, raw teamwork). A few per game
     * and region, never more than the scene can hold; your scouts tell you about the best ones.
     */
    fun monthlyAmateurs(w: World) {
        val rng = Rng.derive(w.seed, "amateurs", w.day)
        val ctx = GenCtx(w, rng)
        for (id in w.titles) {
            val have = w.players.count { it.amateur && it.teamId < 0 && !it.retired && it.titleId == id }
            if (have >= 36) continue
            val regions = w.teams.filter { it.titleId == id && it.active && it.leagueId >= 0 }.map { it.region }.filter { it.isNotBlank() }.distinct()
            if (regions.isEmpty()) continue
            repeat(rng.int(1, 3)) {
                val region = rng.pick(regions)
                val nat = GameData.countries.values.filter { c -> GameData.expand(region).contains(c.region) }.let { cs -> if (cs.isEmpty()) "KR" else rng.pick(cs).code }
                val p = PlayerGen.generate(ctx, id, null, nat, rng.int(16, 20), rng.float(44.0, 60.0), rng.float(2.0, 9.0))
                // Ladder profile: mechanics ahead of teamwork and game sense.
                for (i in 0 until Attrs.COUNT) when (Attrs.ALL[i].group) {
                    AttrGroup.Mechanical, AttrGroup.Combat -> p.attrs[i] = minOf(99.0, p.attrs[i] + rng.float(6.0, 14.0))
                    AttrGroup.Teamwork, AttrGroup.Tactical -> p.attrs[i] = maxOf(1.0, p.attrs[i] - rng.float(4.0, 12.0))
                    else -> {}
                }
                p.attrVersion++
                p.ca = Ratings.computeCA(p, Catalogue.get(id))
                p.pa = maxOf(p.pa, p.ca + 4)
                p.amateur = true
                p.soloGrind = rng.float(0.4, 1.0)
                p.soloMmr = target(w, p, 20.0) + rng.normal(0.0, 50.0)
                p.soloPeak = p.soloMmr
                p.career.add(dev.uem.em.model.CareerEntry(w.season, w.day, -1, "amateur"))
            }
        }
        // The best new amateur near the top of a ladder of your games reaches your inbox.
        val mine = w.orgs.getOrNull(w.userOrg)?.teams?.map { w.teams[it].titleId }?.toSet() ?: return
        val star = w.players.filter { it.amateur && it.teamId < 0 && !it.retired && it.titleId in mine && w.day - it.career.lastOrNull()?.day.let { d -> d ?: 0 } < 31 }.maxByOrNull { it.soloMmr } ?: return
        val place = ladder(w, star.titleId, server(w, star)).indexOf(star) + 1
        if (place in 1..50) w.inbox.add(Message(w.day, "Scouting", "Ladder talent: ${star.handle}", "${star.handle} (${Catalogue.get(star.titleId).short}, age ${Dates.ageAt(star.birth, w.day)}, ${GameData.countries[star.nat]?.name ?: star.nat}) is #$place on the ${GameData.regionName(server(w, star))} ladder (${rank(star.titleId, star.soloMmr, place)}) and has never played professionally. Solo queue skill does not always carry over: scout them before signing."))
    }

    /** A server's ladder, best first (all servers when `server` is null). */
    fun ladder(w: World, titleId: String, server: String?): List<Player> =
        w.players.filter { !it.retired && it.titleId == titleId && it.soloMmr > 0 && (server == null || server(w, it) == server) }.sortedByDescending { it.soloMmr }

    /** The rank shown for a rating (top tier by ladder place where the game does so). */
    fun rank(titleId: String, mmr: Double, place: Int = 0): String {
        val tiers = TIERS[titleId] ?: TIERS["lol"]!!
        val tier = tiers.lastOrNull { mmr >= it.second } ?: tiers.first()
        val idx = tiers.indexOf(tier)
        val top = idx >= tiers.size - 2
        return when (titleId) {
            "dota2" -> "${tier.first}${if (tier.first == "Immortal" && place > 0) " #$place" else ""} · ${(mmr * 4.3).roundToInt()} MMR"
            "cs2" -> "Premier ${"%,d".format((mmr * 11).roundToInt())}${if (place in 1..100) " · top 100 (#$place)" else ""}"
            "mlbb" -> if (mmr >= 1950) "${tier.first} · ${dev.uem.em.core.counted(((mmr - 1950) / 9).roundToInt(), "star")}" else tier.first
            "hok" -> if (mmr >= 2150) "${tier.first} · ${dev.uem.em.core.counted(((mmr - 2150) / 10).roundToInt(), "star")}" else tier.first
            "valorant" -> if (top) "${tier.first} · ${((mmr - tiers[tiers.size - 2].second) / 2).roundToInt()} RR${if (place > 0) " (#$place)" else ""}" else "${tier.first} ${3 - ((mmr - tier.second) / ((tiers.getOrNull(idx + 1)?.second ?: (tier.second + 350)) - tier.second) * 3).toInt().coerceIn(0, 2)}"
            else -> if (mmr >= 2250) "${tier.first} · ${((mmr - 2250) * 0.9).roundToInt()} LP" else "${tier.first} ${4 - ((mmr - tier.second) / ((tiers.getOrNull(idx + 1)?.second ?: (tier.second + 300)) - tier.second) * 4).toInt().coerceIn(0, 3)}"
        }
    }

    /** How the ladder compares with professional level: "solo queue star", "plays below their level" or "in line". */
    fun comparison(w: World, p: Player): String {
        if (p.soloMmr <= 0) return ""
        val expected = TOP + (p.ca - 70) * 42
        val gap = p.soloMmr - expected
        return when {
            gap > 180 -> "Solo queue star: ranks well above their professional level (mechanics ahead of teamwork and game sense)"
            gap < -180 -> "Ranks below their professional level (queues little, or their strength is teamwork and shotcalling)"
            else -> "Ladder rank in line with their professional level"
        }
    }
}
