package dev.uem.em.mgmt

import dev.uem.em.comp.Season
import dev.uem.em.comp.Stages
import dev.uem.em.core.Dates
import dev.uem.em.core.Pace
import dev.uem.em.core.Rng
import dev.uem.em.core.clamp
import dev.uem.em.core.counted
import dev.uem.em.core.formatMoney
import dev.uem.em.core.runAll
import dev.uem.em.data.GameData
import dev.uem.em.model.AmScene
import dev.uem.em.model.CompTier
import dev.uem.em.model.Competition
import dev.uem.em.model.CupEdition
import dev.uem.em.model.Fixture
import dev.uem.em.model.Message
import dev.uem.em.model.News
import dev.uem.em.model.Stage
import dev.uem.em.model.StageType
import dev.uem.em.model.Team
import dev.uem.em.model.Trophy
import dev.uem.em.model.World
import dev.uem.em.sim.Lineups
import dev.uem.em.titles.Catalogue
import kotlin.math.exp

/**
 * National open cups (24 Dec 2026): in December, between the season's end and New Year, every country with professional
 * and amateur clubs in a game plays a knockout for all of them (8, 16 or 32 places). The best clubs of its amateur league get at
 * least a quarter of the places; the favourites are kept apart and the others are drawn against them. The first round is a
 * single map, which is where amateurs knock professionals out; then best of three, the final best of five.
 *
 * Prize money goes to everyone who takes part. An amateur club that beats a professional one wins supporters, and its country's
 * scene prestige, which counts in the score that turns a scene professional (see [Amateur.score]).
 *
 * About two hundred cups are played every season, so they are kept as a bracket with results ([CupEdition], in the country's
 * [AmScene]). The cup your own club plays in is a real competition ([CupEdition.comp]) with fixtures, matches and statistics;
 * its amateur clubs become full teams. Its results are copied into the same bracket.
 *
 * An edition is known by its calendar year ([CupEdition.season]): the season that has just ended. (Only in a career's first
 * weeks is it the year before the first season.)
 */
object OpenCups {
    /** The circuit of a cup that is played as a competition: open to professional and amateur clubs. */
    const val CIRCUIT = "open"
    /** Its knockout's shape (see [Stage.variant]): the first round is one map. */
    const val SHAPE = "cup"
    private const val KEY = ":opencup:"
    /** Days between two rounds. */
    private const val GAP = 3
    internal const val PRESTIGE = 14
    /** What a win of an amateur club over a professional one, a final and a cup add to the prestige of its country's scene. */
    private const val FELLED = 0.4
    private const val FINAL = 1.0
    private const val CUP = 2.0
    /** The form of a day, in points of strength. */
    private const val FORM = 1.5
    /**
     * How much a point of lineup strength decides on one map: the match engine's odds of an amateur club against a professional
     * one, measured game by game (24 Dec 2026, 1,400 matches each), so that a cup without your club goes as one with it.
     */
    private val POINT = mapOf("mlbb" to 6.0, "wildrift" to 6.1, "hok" to 3.0, "lol" to 3.9, "dota2" to 5.2, "valorant" to 3.1, "cs2" to 6.8)
    /** Real national cups of the winter, by game and country. */
    private val REAL = mapOf("lol|KR" to "KeSPA Cup", "lol|CN" to "Demacia Cup")

    fun drawDay(year: Int) = Dates.day(year, 12, 1)

    /** Every cup ends on the Sunday between 15 and 21 December. */
    fun finalDay(year: Int): Int { var d = Dates.day(year, 12, 15); while (Dates.dow(d) != 0) d++; return d }

    /** The year of the last draw so far (played or not: a career may be younger). */
    fun lastYear(w: World): Int = Dates.year(w.day).let { if (w.day >= drawDay(it)) it else it - 1 }
    /** The day of the next draw. */
    fun nextDraw(w: World): Int = Dates.year(w.day).let { drawDay(if (w.day <= drawDay(it)) it else it + 1) }

    fun name(w: World, s: AmScene): String = REAL["${s.titleId}|${s.country}"]?.takeIf { !w.fictional }
        ?: "${GameData.countries[s.country]?.name ?: s.country} ${Catalogue.get(s.titleId).short} Open Cup"

    /** The scene a trophy without a competition was won in (see [Trophy.compId]), or null. */
    fun sceneOf(w: World, tr: Trophy): AmScene? = if (tr.compId <= -2) w.amScenes.getOrNull(-2 - tr.compId) else null

    // ------------------------------------------------------------------ the bracket

    /** Places in a bracket of [n] clubs. */
    private fun places(n: Int): Int { var s = 8; while (s < n) s *= 2; return s }
    private fun rounds(places: Int) = Integer.numberOfTrailingZeros(places)
    private fun day(year: Int, places: Int, round: Int) = finalDay(year) - GAP * (rounds(places) - 1 - round)
    /** The day of a cup's first round. */
    fun first(e: CupEdition) = day(e.season, size(e), 0)

    internal fun defKey(s: AmScene) = "${s.titleId}$KEY${s.country}"
    internal fun entrants(s: AmScene) = "opencup:${s.titleId}:${s.country}"
    internal fun knockout(e: CupEdition) = Stage("Knockout", StageType.SINGLE_ELIM, first(e), 3, listOf(0, 1, 2, 3, 4, 5, 6), daysBetween = GAP, variant = SHAPE)
    /** What makes a competition one of these cups: open to all, the first round one map, the final best of five. */
    internal fun rules(c: Competition, clubs: Int) { c.circuit = CIRCUIT; c.rules = "open-cup-preset"; c.finalBo = 5; c.plannedTeams = clubs }
    /** How a club got its place. */
    internal fun how(s: AmScene, side: Int) = if (side >= 0) "professional club of the country" else "best of the ${Amateur.leagueName(s)}"
    /** A cup's short name. */
    internal fun short(w: World, s: AmScene) = if ("${s.titleId}|${s.country}" in REAL && !w.fictional) name(w, s) else "${s.country} ${Catalogue.get(s.titleId).short} Cup"

    /**
     * One match of a bracket: round from 0, both clubs (null: not known yet) and the maps they won. [bye]: the first club goes
     * through without a match.
     */
    class Match(val round: Int, val a: Int?, val b: Int?, val wonA: Int, val wonB: Int, val day: Int, val bestOf: Int, val bye: Boolean, val third: Boolean) {
        val played get() = wonA != wonB
        val winner: Int? get() = if (bye) a else if (!played) null else if (wonA > wonB) a else b
        val loser: Int? get() = if (bye || !played) null else if (wonA > wonB) b else a
        /** An amateur club knocked a professional one out. */
        val upset get() = played && winner!! < 0 && loser!! >= 0
    }

    /** The whole bracket, round after round, the match for third place last (the order of [CupEdition.scores]). */
    fun matches(e: CupEdition): List<Match> {
        if (e.seeds.isEmpty()) return emptyList()
        val n = places(e.seeds.size); val rounds = rounds(n)
        val order = Stages.seeding(n)
        val out = ArrayList<Match>(n)
        fun add(round: Int, a: Int?, b: Int?, bye: Boolean = false, third: Boolean = false) {
            val x = e.scores.getOrElse(out.size) { 0 }
            out.add(Match(round, a, b, x shr 3, x and 7, day(e.season, n, round), if (third) 3 else bestOf(round, rounds), bye, third))
        }
        fun seed(k: Int): Int? = e.seeds.getOrNull(order[k] - 1)
        for (i in 0 until n / 2) add(0, seed(2 * i), seed(2 * i + 1), bye = seed(2 * i + 1) == null)
        var from = 0
        for (r in 1 until rounds) {
            val before = out.subList(from, out.size).toList()
            from = out.size
            for (i in before.indices step 2) add(r, before[i].winner, before[i + 1].winner)
            if (r == rounds - 1) add(r, before[0].loser, before[1].loser, third = true)
        }
        return out
    }

    private fun bestOf(round: Int, rounds: Int) = if (round == rounds - 1) 5 else if (round == 0) 1 else 3

    fun roundName(m: Match, places: Int): String = if (m.third) "Third place" else when (val left = places shr m.round) { 2 -> "Final"; 4 -> "Semi-finals"; 8 -> "Quarter-finals"; else -> "Round of $left" }
    fun size(e: CupEdition) = places(e.seeds.size)

    fun over(e: CupEdition) = winner(e) != null
    fun winner(e: CupEdition): Int? = matches(e).let { it.getOrNull(it.size - 2) }?.winner

    /** The clubs in the order they finished: the two finalists, the match for third place, then who went out round by round (better seeds first). */
    fun placings(e: CupEdition): List<Int> {
        val all = matches(e)
        if (all.isEmpty()) return emptyList()
        val rank = e.seeds.withIndex().associate { (k, x) -> x to k }
        val out = LinkedHashSet<Int>()
        for (m in listOf(all[all.size - 2], all.last())) { m.winner?.let { out.add(it) }; m.loser?.let { out.add(it) } }
        for (r in all.last().round downTo 0) out.addAll(all.filter { it.round == r && !it.third }.mapNotNull { it.loser }.sortedBy { rank[it] ?: 99 })
        out.addAll(e.seeds.toList())
        return out.toList()
    }

    /** The last cup of a country, from its draw to the next one's. */
    fun now(w: World, s: AmScene): CupEdition? = s.cups.lastOrNull()?.takeIf { it.season == lastYear(w) }

    /** The team page of a club in the bracket: a professional team, or an amateur club's full team or team record (null: it has none yet). */
    fun team(w: World, s: AmScene, side: Int): Team? =
        if (side >= 0) w.teams.getOrNull(side) else s.clubs.getOrNull(-1 - side)?.let { w.teams.getOrNull(if (it.teamId >= 0) it.teamId else it.past) }
    fun name(w: World, s: AmScene, side: Int): String = if (side >= 0) w.teams.getOrNull(side)?.name ?: "—" else s.clubs.getOrNull(-1 - side)?.name ?: "—"

    // ------------------------------------------------------------------ the draw

    /** How many professional and amateur clubs a cup has: at most three quarters professionals; null when a country has too few clubs. */
    internal fun shape(pros: Int, clubs: Int): Pair<Int, Int>? {
        for ((size, least) in listOf(32 to 14, 16 to 4, 8 to 1)) {
            val p = minOf(pros, size * 3 / 4)
            val a = minOf(clubs, size - p)
            if (p >= least && a >= 2 && p + a >= (if (size == 8) 5 else size * 3 / 4)) return p to a
        }
        return null
    }

    /** The professional clubs' first teams by game and country. */
    private fun pros(w: World): Map<String, List<Team>> =
        w.teams.filter { it.active && it.kind.isEmpty() && it.parentId < 0 && it.nationalOf.isEmpty() && it.leagueId >= 0 }.groupBy { "${it.titleId}|${Amateur.home(w, it)}" }

    /** The amateur league's clubs by the year's tables, then by strength. */
    private fun clubs(w: World, s: AmScene, year: Int): List<Int> {
        val size = Catalogue.get(s.titleId).lineup.size
        class Row(val ci: Int, val div: Int, val place: Int, val strength: Double)
        return Amateur.active(s).filter { ci -> s.clubs[ci].let { c -> (w.teams.getOrNull(c.teamId)?.roster?.size ?: c.roster.size) >= size } }.map { ci ->
            val c = s.clubs[ci]
            // (A club without a season there, new or come down from a professional league, stands among its division's best.)
            val last = c.seasons.lastOrNull()?.takeIf { it.season == year }
            Row(ci, last?.division ?: c.div, last?.place ?: 3, Amateur.strength(w, s, ci))
        }.sortedWith(compareBy<Row> { it.div }.thenBy { it.place }.thenByDescending { it.strength }).map { it.ci }
    }

    private fun draw(w: World, si: Int, year: Int, pros: List<Team>) {
        val s = w.amScenes[si]
        val t = Catalogue.get(s.titleId)
        val ready = pros.filter { tm -> tm.roster.count { !w.players[it].retired } >= t.lineup.size }.sortedWith(compareByDescending<Team> { it.elo }.thenBy { it.id })
        val clubs = clubs(w, s, year)
        val (np, na) = shape(ready.size, clubs.size) ?: return
        // (A club of yours always gets in: the last of the others makes room.)
        fun <T> best(all: List<T>, n: Int, mine: (T) -> Boolean): List<T> = all.take(n).let { top -> all.drop(n).firstOrNull(mine)?.let { top.dropLast(1) + it } ?: top }
        val field = best(ready.map { it.id }, np) { w.isUserTeam(it) } + best(clubs, na) { ci -> s.clubs[ci].teamId.let { it >= 0 && w.isUserTeam(it) } }.map { -1 - it }
        val n = places(field.size); val half = n / 2
        val rng = Rng.derive(w.seed, "open-cup", si, year)
        // The first half of the field is kept apart by its rank (first and second in different halves, third and fourth by lot, …), the others are drawn.
        val top = field.take(half).toMutableList()
        var at = 2
        while (at < half) { val part = shuffled(rng, top.subList(at, at * 2).toList()); for ((k, x) in part.withIndex()) top[at + k] = x; at *= 2 }
        val c = GameData.countries[s.country]
        val economy = GameData.regions[c?.region ?: ""]?.economy ?: 0.3
        val prize = maxOf(3_000.0, (10_000.0 + 6_000.0 * np) * economy * clamp(dev.uem.em.comp.Prizes.pop(w, s.titleId), 0.5, 2.0))
        val e = CupEdition(year, (top + shuffled(rng, field.drop(half))).toIntArray(), IntArray(n), (prize / 1000).toInt() * 1000.0)
        s.cups.add(e)
        val mine = field.firstOrNull { x -> team(w, s, x)?.let { w.isUserTeam(it.id) } == true } ?: return
        real(w, si, e, mine)
    }

    private fun <T> shuffled(rng: Rng, list: List<T>): List<T> = list.map { it to rng.next() }.sortedBy { it.second }.map { it.first }

    /** The cup of a club of yours: a competition of the season the world is in, with the same bracket and days. */
    private fun real(w: World, si: Int, e: CupEdition, mine: Int) {
        val s = w.amScenes[si]
        val t = Catalogue.get(s.titleId)
        val n = size(e)
        val name = name(w, s)
        val c = Season.mk(w, t, w.season, "$name ${e.season}", short(w, s), CompTier.CHALLENGER, null, listOf(entrants(s)), listOf(knockout(e)), e.prize, PRESTIGE, emptyList(), key = defKey(s))
        rules(c, e.seeds.size); c.prizePool = e.prize
        e.comp = c.id
        val m = matches(e).first { it.round == 0 && (it.a == mine || it.b == mine) }
        val other = if (m.a == mine) m.b else m.a
        val first = if (other == null) "go through the first round without a match and start on ${Dates.format(day(e.season, n, 1))}."
            else "play ${name(w, s, other)}${if (other < 0 && mine >= 0) " of the amateur league" else ""} on ${Dates.format(m.day)}: a single ${if (t.isMoba) "game" else "map"}, and the loser is out."
        w.inbox.add(Message(w.day, "League office", "$name: the draw", "${name(w, s, mine)} $first ${counted(e.seeds.count { it >= 0 }, "professional club")} and " +
            "${counted(e.seeds.count { it < 0 }, "amateur club")} take part. Later rounds are best of three, the final on ${Dates.format(finalDay(e.season))} is best of five. Prize money: ${formatMoney(e.prize)}."))
    }

    // ------------------------------------------------------------------ the days

    fun daily(w: World) = dailyParts(w).runAll()

    /** The draws on 1 December (a career opened later: up to the 6th), then the rounds. In parts (see [Pace]), one country after another. */
    fun dailyParts(w: World): Sequence<Unit> = sequence {
        val year = lastYear(w)
        if (w.amScenes.isEmpty() || w.day > finalDay(year) + 21) return@sequence
        val pace = Pace()
        if (w.day <= drawDay(year) + 5) {
            var pros: Map<String, List<Team>>? = null
            for ((si, s) in w.amScenes.withIndex()) {
                if (s.status != AmScene.AMATEUR || now(w, s) != null) continue
                if (pace.due()) { yield(Unit); pace.go() }
                val by = pros ?: pros(w).also { pros = it }
                by["${s.titleId}|${s.country}"]?.let { draw(w, si, year, it) }
            }
            if (w.day == drawDay(year)) missing(w)
        }
        // Who plays is on file before a cup's first match, for its box scores (see [AmateurBooks]).
        val begin = w.amScenes.indices.filter { si -> now(w, w.amScenes[si])?.let { it.comp < 0 && it.five.isEmpty() && it.scores.all { x -> x == 0 } && first(it) <= w.day } == true }
        for ((id, list) in begin.groupBy { w.amScenes[it].titleId }) { if (pace.due()) { yield(Unit); pace.go() }; Yearbooks.cupsBegin(w, id, list.toSet()) }
        val upsets = HashMap<String, Upset>()
        val ended = ArrayList<Int>()
        for ((si, s) in w.amScenes.withIndex()) {
            val e = now(w, s) ?: continue
            if (e.comp >= 0) {
                // The amateur clubs of the cup you play in become full teams in time for its first day.
                if (w.comps.getOrNull(e.comp)?.status == 0) for (x in e.seeds) if (x < 0) { if (pace.due()) { yield(Unit); pace.go() }; Amateur.clubTeam(w, si, -1 - x) }
                continue
            }
            if (e.five.isNotEmpty()) continue
            if (pace.due()) { yield(Unit); pace.go() }
            for (r in 0..rounds(size(e)) - 1) if (day(e.season, size(e), r) <= w.day) play(w, si, e, r)?.let { x -> if ((upsets[s.titleId]?.gap ?: 0.0) < x.gap) upsets[s.titleId] = x }
            if (over(e)) { finish(w, si, e); ended.add(si) }
        }
        for (x in upsets.values) story(w, x)
        if (ended.isNotEmpty()) for (id in w.titles) summary(w, id, ended.filter { w.amScenes[it].titleId == id })
    }

    /** A club of yours that could not field a line-up on the day of the draw stays out, and you are told why (once). */
    private fun missing(w: World) {
        for (tid in w.orgs.getOrNull(w.userOrg)?.teams.orEmpty()) {
            val team = w.teams[tid]
            if (!team.active || team.parentId >= 0 || team.nationalOf.isNotEmpty()) continue
            val s = w.amScenes.getOrNull(Amateur.scene(w, team.titleId, Amateur.home(w, team))) ?: continue
            val e = now(w, s) ?: continue
            if (e.comp >= 0 || team.roster.count { !w.players[it].retired } >= Catalogue.get(team.titleId).lineup.size) continue
            w.inbox.add(Message(w.day, "League office", "${name(w, s)}: ${team.short} are not in the draw", "${team.name} did not have a full line-up on the day of the draw, so the cup is played without them."))
        }
    }

    private class Upset(val si: Int, val winner: Int, val loser: Int, val match: Match, val gap: Double)

    private fun strength(w: World, s: AmScene, side: Int): Double =
        if (side < 0) Amateur.strength(w, s, -1 - side) else w.teams.getOrNull(side)?.takeIf { it.active && it.roster.isNotEmpty() }?.let { Lineups.strength(w, it) } ?: 30.0

    /** One round of a cup nobody of yours plays in. Returns its biggest upset. */
    private fun play(w: World, si: Int, e: CupEdition, round: Int): Upset? {
        val s = w.amScenes[si]
        val rng = Rng.derive(w.seed, "open-cup-round", si, e.season, round)
        var big: Upset? = null
        for ((k, m) in matches(e).withIndex()) {
            if (m.round != round || m.bye || m.played) continue
            val a = m.a ?: continue; val b = m.b ?: continue
            val sa = strength(w, s, a); val sb = strength(w, s, b)
            val p = 1.0 / (1.0 + exp(-(sa + rng.normal(0.0, FORM) - sb - rng.normal(0.0, FORM)) / (POINT[s.titleId] ?: 5.0)))
            var x = 0; var y = 0
            while (maxOf(x, y) * 2 <= m.bestOf) if (rng.chance(p)) x++ else y++
            e.scores[k] = x * 8 + y
            val win = if (x > y) a else b; val out = if (x > y) b else a
            if (win < 0 && out >= 0) {
                felled(w, s, win)
                val gap = kotlin.math.abs(sa - sb) + (if (w.leagues.getOrNull(w.teams[out].leagueId)?.tier == 1) 5.0 else 0.0)
                if (gap > (big?.gap ?: 5.0)) big = Upset(si, win, out, m, gap)
            }
        }
        return big
    }

    /** An amateur club beat a professional one: supporters for the club, prestige for the country's scene. */
    private fun felled(w: World, s: AmScene, side: Int) { s.prestige += FELLED; cheer(w, s, side, 1.06) }

    private fun cheer(w: World, s: AmScene, side: Int, times: Double) {
        val club = s.clubs.getOrNull(-1 - side) ?: return
        club.fans *= times
        val org = w.teams.getOrNull(club.teamId)?.let { w.orgs.getOrNull(it.orgId) } ?: return
        Supporters.setTotal(org, org.fans * times)
    }

    /** The page of a club for a story's link (an amateur club gets its page now when it has none). */
    private fun page(w: World, si: Int, side: Int): Int = if (side >= 0) side else Amateur.clubRecord(w, si, -1 - side).id

    private fun story(w: World, x: Upset) {
        val s = w.amScenes[x.si]
        val pro = w.teams[x.loser]
        val league = w.leagues.getOrNull(pro.leagueId)
        val club = name(w, s, x.winner)
        val round = if (x.match.third) "in the match for third place" else "in the ${roundName(x.match, size(now(w, s) ?: return)).replaceFirstChar { it.lowercase() }}"
        w.news.add(News(w.day, "Cup upset: $club knock ${pro.name} out", "$club, an amateur club of the ${Amateur.name(w, s)}, beat ${pro.name}${league?.let { if (it.name.startsWith("La ")) " of ${it.name}" else " of the ${it.name}" } ?: ""} $round of the ${name(w, s)}.",
            listOf(page(w, x.si, x.winner), pro.id)))
    }

    // ------------------------------------------------------------------ the end

    /** Who won, prize money, supporters and prestige; the money and the trophy of a cup played as a competition come with it. */
    private fun finish(w: World, si: Int, e: CupEdition) {
        val s = w.amScenes[si]
        val t = Catalogue.get(s.titleId)
        val order = placings(e)
        val champ = order.first()
        val title = "${name(w, s)} ${e.season}"
        e.five = if (champ >= 0) Amateur.five(w, w.teams[champ], t.lineup.size) else Amateur.champions(w, s, -1 - champ)
        if (e.comp < 0) {
            val shares = Economy.prizeShares(order.size)
            for ((i, x) in order.withIndex()) {
                val sum = e.prize * shares[i]
                val team = if (x >= 0) w.teams[x] else w.teams.getOrNull(s.clubs[-1 - x].teamId)
                if (team == null) { s.clubs[-1 - x].cash += sum; continue }
                val org = w.orgs[team.orgId]
                Economy.ledger(w, org, "prize", sum, "$title: ${dev.uem.em.core.ordinal(i + 1)} place (${team.short})")
                org.rep = clamp(org.rep + 0.5 * (if (i == 0) 1.0 else if (i < 4) 0.4 else 0.1), 1.0, 99.0)
                if (i == 0) { org.prestige += PRESTIGE / 10.0; Commerce.trophyBonus(w, org, title) }
            }
            w.teams[page(w, si, champ)].trophies.add(Trophy(e.season, -2 - si, title))
        }
        for (x in order.take(2)) if (x < 0) { s.prestige += if (x == champ) CUP else FINAL; cheer(w, s, x, if (x == champ) 1.25 else 1.12) }
        if (champ >= 0 && e.comp < 0) return
        val second = order[1]
        w.news.add(News(w.day, "${name(w, s, champ)} win the ${name(w, s)}", "${name(w, s, champ)}${if (champ < 0) ", an amateur club," else ""} beat ${name(w, s, second)} in the final of the $title" +
            " (${counted(e.seeds.size, "club")}, ${formatMoney(e.prize)} in prize money).", listOf(page(w, si, champ), page(w, si, second))))
    }

    /** One story for each game with the winners of its biggest cups. */
    private fun summary(w: World, titleId: String, ended: List<Int>) {
        val rows = ended.sortedByDescending { si -> now(w, w.amScenes[si])!!.seeds.count { it >= 0 } }.take(12)
        if (rows.isEmpty()) return
        val won = rows.map { si -> val s = w.amScenes[si]; s to winner(now(w, s)!!)!! }
        val beaten = ended.sumOf { si -> matches(now(w, w.amScenes[si])!!).count { it.upset } }
        w.news.add(News(w.day, "The ${Catalogue.get(titleId).short} open cups have their winners", won.joinToString("; ") { (s, x) -> "${GameData.countries[s.country]?.name ?: s.country}: ${name(w, s, x)}" } +
            ". ${counted(ended.size, "national cup")} ended today; amateur clubs beat professional ones ${counted(beaten, "time")}.", won.mapNotNull { (s, x) -> team(w, s, x)?.id }))
    }

    // ------------------------------------------------------------------ the cup you play in

    /** The clubs of a cup that is played as a competition, as full teams in the order of their seeds; one that is gone is replaced by the next amateur club. */
    internal fun field(w: World, titleId: String, country: String, compId: Int): List<Pair<Int, String>> {
        val si = Amateur.scene(w, titleId, country)
        val s = w.amScenes.getOrNull(si) ?: return emptyList()
        val e = s.cups.lastOrNull { it.comp == compId } ?: return emptyList()
        val next = clubs(w, s, e.season).map { -1 - it }.filter { it !in e.seeds }.toMutableList()
        fun full(x: Int): Team? = (if (x >= 0) w.teams.getOrNull(x) else Amateur.clubTeam(w, si, -1 - x))?.takeIf { it.active }
        val out = ArrayList<Pair<Int, String>>(); val seeds = ArrayList<Int>()
        for (seed in e.seeds) {
            var x = seed
            var tm = full(x)
            while (tm == null && next.isNotEmpty()) { x = next.removeAt(0); tm = full(x) }
            if (tm == null || x in seeds) continue
            seeds.add(x)
            out.add(tm.id to how(s, x))
        }
        e.seeds = seeds.toIntArray()
        return out
    }

    private fun editionOf(w: World, c: Competition): Pair<Int, CupEdition>? {
        if (KEY !in c.defKey) return null
        val si = Amateur.scene(w, c.titleId, c.defKey.substringAfterLast(':'))
        return w.amScenes.getOrNull(si)?.cups?.lastOrNull { it.comp == c.id }?.let { si to it }
    }

    /** The calendar year of a cup that is played as a competition (null: not a cup). In a career's first weeks it is the year before the season. */
    internal fun yearOf(w: World, c: Competition): Int? = editionOf(w, c)?.second?.season

    /** A series of the cup you play in: into the bracket. */
    internal fun onSeries(w: World, c: Competition, f: Fixture) {
        val (si, e) = editionOf(w, c) ?: return
        val s = w.amScenes[si]
        val all = matches(e)
        fun side(tid: Int) = e.seeds.firstOrNull { team(w, s, it)?.id == tid }
        val a = side(f.a) ?: return; val b = side(f.b) ?: return
        val k = all.indexOfFirst { !it.played && !it.bye && setOf(it.a, it.b) == setOf(a, b) }
        if (k < 0) return
        if (e.scores.size != all.size) e.scores = e.scores.copyOf(all.size)
        e.scores[k] = if (all[k].a == a) f.scoreA * 8 + f.scoreB else f.scoreB * 8 + f.scoreA
        val win = if (f.winner == f.a) a else b; val out = if (win == a) b else a
        if (win < 0 && out >= 0) {
            felled(w, s, win)
            story(w, Upset(si, win, out, all[k], 0.0))
        }
    }

    internal fun onFinished(w: World, c: Competition) {
        val (si, e) = editionOf(w, c) ?: return
        if (e.five.isEmpty() && over(e)) finish(w, si, e)
    }
}
