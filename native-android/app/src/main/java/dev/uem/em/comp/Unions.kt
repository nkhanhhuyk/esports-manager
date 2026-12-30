package dev.uem.em.comp

import dev.uem.em.core.Rng
import dev.uem.em.data.GameData
import dev.uem.em.mgmt.Academies
import dev.uem.em.mgmt.Amateur
import dev.uem.em.mgmt.Audience
import dev.uem.em.mgmt.Circuits
import dev.uem.em.mgmt.Economy
import dev.uem.em.mgmt.PastPlaces
import dev.uem.em.model.FormatChange
import dev.uem.em.model.League
import dev.uem.em.model.Message
import dev.uem.em.model.News
import dev.uem.em.model.PendingChange
import dev.uem.em.model.Team
import dev.uem.em.model.TitleFormat
import dev.uem.em.model.World
import dev.uem.em.titles.Catalogue
import kotlin.math.roundToInt

/**
 * Countries that outgrow the league they share with others, and leagues that need each other (the owner, 30 Dec 2026: "a regional league can have teams from
 * one country split away from the league if they are strong enough, game is popular enough, enough teams from that country have joined and create their own
 * leagues for the country … and also leagues joining tgt cos they are not strong enough or popular enough … but end up spliting again cos they were popular
 * enough … just make it one league tgt").
 *
 * On the day the season ends ([review]) every professional league is looked at:
 * * **A country leaves** ([Share]): it has enough of the clubs, they are stronger than the others, and the game has a following there. The new league is
 *   the country's own, on the same level as the one it left, filled up with the country's next best clubs. The old league gets others from its region.
 * * **Two leagues join** ([needs]): both are weaker than the other leagues of the game, have less of an audience and no better coefficient. They play as one
 *   league. A country's own league goes back into the regional league that covers it instead, if there is one.
 * * **They part again**: the audience of both sides has grown since they joined, and both have clubs enough. The old leagues come back under their names.
 *
 * Each has to hold for two seasons in a row: after the first one there is talk of it, after the second it is announced, and it happens on 1 January
 * ([carryOut]). At most one of these in a game within two seasons. Only the games whose top leagues change by themselves ([Formats.applies]) can see it in
 * their top leagues, the second leagues of every game can. The points of the two-year coefficient go with the clubs that earned them ([Coefficients]).
 */
object Unions {
    const val OUT = "breakaway"
    const val JOIN = "together"
    const val APART = "apart"
    val KINDS = setOf(OUT, JOIN, APART)

    /** Clubs a new or joint league starts with at most, and a league needs at least. */
    private const val SIZE = 8
    private const val MOST = 12
    private const val LEAST = 6
    /** Seasons between two of these in one game. */
    private const val PAUSE = 2

    private fun clubs(w: World, l: League): List<Team> = l.teamIds.map { w.teams[it] }.filter { it.active && it.parentId < 0 && it.nationalOf.isEmpty() }
    private fun level(list: List<Team>, best: Int = 4): Double = list.map { it.elo }.sortedDescending().take(best).average().takeIf { it.isFinite() } ?: 0.0
    private fun live(w: World, titleId: String) = w.leagues.filter { it.titleId == titleId && it.until == 0 && !it.academy && it.tier in 1..2 && (it.tier == 2 || Formats.applies(titleId)) }

    /** How much of a following a game has in a country now (about 0–100: its popularity in the region and the country's own interest, see [Audience]). */
    fun following(w: World, titleId: String, country: String): Double = Economy.pop(titleId, GameData.regionOf(country)) * Audience.index(w, titleId, country)
    private fun following(w: World, titleId: String, list: List<Team>): Double = list.map { following(w, titleId, Amateur.home(w, it)) }.average().takeIf { it.isFinite() } ?: 0.0

    /** A league's audience: its game's following where its clubs are from. */
    internal fun following(w: World, l: League): Double = following(w, l.titleId, clubs(w, l))

    // ------------------------------------------------------------------ what speaks for it

    /** One country's part of a league it shares: what speaks for a league of its own. [years]: seasons in a row in which everything did. */
    class Share(val country: String, val clubs: List<Team>, val of: Int, val gap: Double, val following: Double, val needed: Double, val enough: Boolean, val strong: Boolean, val years: Int) {
        val popular get() = following >= needed
        val ready get() = enough && strong && popular
    }

    /** The countries of a league, the one with the most clubs first; empty when all its clubs come from one. */
    fun shares(w: World, l: League): List<Share> {
        val all = clubs(w, l)
        val by = all.groupBy { Amateur.home(w, it) }
        if (by.size < 2) return emptyList()
        val talks = w.formats[l.titleId]?.talks
        // Who won the league in the last three seasons.
        val won = w.comps.filter { it.leagueId == l.id && it.done && it.season > w.season - 3 }.mapNotNull { c -> c.placements.firstOrNull()?.let { Amateur.home(w, w.teams[it]) } }
        return by.map { (cc, own) ->
            val gap = level(own, 3) - level(all - own.toSet(), 3)
            val s = Amateur.scene(w, l.titleId, cc).takeIf { it >= 0 }?.let { w.amScenes[it] }
            val others = s?.let { Amateur.active(it).size } ?: 0
            Share(cc, own, all.size, gap, following(w, l.titleId, cc),
                // (A country with a lively scene of its own needs less of a following: clubs, supporters and money are there.)
                if (l.tier == 1) 50.0 else if (s != null && Amateur.score(w, s) >= 50) 25.0 else 40.0,
                enough = (own.size >= 4 || (l.tier == 2 && own.size == 3 && all.size <= SIZE)) && all.size - own.size >= 2 && own.size + others >= LEAST,
                strong = gap >= 20 || (gap >= 0 && won.size >= 2 && won.count { it == cc } * 3 >= won.size * 2),
                years = talks?.get("$OUT:${l.id}:$cc") ?: 0)
        }.sortedWith(compareByDescending<Share> { it.clubs.size }.thenBy { it.country })
    }

    /** A country's own league: by its name (France and the LFL), or as its region is nothing but this country (Vietnam and the VCS). */
    private fun isOwn(l: League, cc: String): Boolean = l.country == cc || l.country.isEmpty() && l.region == GameData.regionOf(cc) && GameData.countries.values.none { it.region == l.region && it.code != cc && it.weight > 0 }

    /** Whether a country can have a league beside [l] at all: not when this is its own already or it has one on this level, nor when it is what one side of a
     *  joint league is made of (the United States in a league of the Americas): that one parts instead ([grown]). */
    private fun apart(w: World, l: League, cc: String): Boolean {
        if (cc !in GameData.countries || l.tier == 1 && !Formats.applies(l.titleId)) return false
        val open = w.leagues.filter { it.titleId == l.titleId && it.until == 0 && !it.academy }
        if (isOwn(l, cc) || open.any { isOwn(it, cc) && it.tier <= l.tier }) return false
        val own = Amateur.scene(w, l.titleId, cc).takeIf { it >= 0 }?.let { Amateur.ownLeague(w, w.amScenes[it]) }
        if (own != null && (own.id == l.id || own.tier <= l.tier)) return false
        val s = sides(w, l) ?: return true
        val by = clubs(w, l).groupBy { side(w, it, s)?.id }
        return listOf(s.first, s.second).none { x -> isOwn(x, cc) || by[x.id].orEmpty().let { own2 -> own2.count { Amateur.home(w, it) == cc } * 2 >= maxOf(1, own2.size) } }
    }

    /** How a league stands among those of its level: below them in strength, in audience and no better in the coefficient means it needs another ([needs]). */
    class Standing(val strength: Double, val average: Double, val following: Double, val usual: Double, val coefficient: Double, val middle: Double, top: Boolean) {
        /** (There are many second leagues, and half of anything is below the average: those have to be further behind.) */
        val weak = strength < average - (if (top) 10 else 40) && coefficient <= middle
        val quiet = following < usual * (if (top) 0.9 else 0.8)
        val needs get() = weak && quiet
    }

    private fun peers(w: World, l: League) = live(w, l.titleId).filter { it.tier == l.tier && clubs(w, it).size >= 4 }

    /** [live]: this season's points so far ([Coefficients.live]); the last season's are on file. */
    fun standing(w: World, l: League, peers: List<League> = peers(w, l), live: Map<Int, Double> = Coefficients.live(w, l.titleId)): Standing {
        val file = w.formats[l.titleId]?.coef
        fun coef(x: League) = (live[x.id] ?: 0.0) + (file?.get("${w.season - 1}:${x.id}") ?: 0.0)
        return Standing(level(clubs(w, l)), peers.map { level(clubs(w, it)) }.average(), following(w, l.titleId, clubs(w, l)), peers.map { following(w, l.titleId, clubs(w, it)) }.average(),
            coef(l), peers.map { coef(it) }.average(), l.tier == 1)
    }

    private fun macros(l: League) = (GameData.expand(l.region).ifEmpty { listOf(l.region) }).mapNotNull { GameData.regions[it]?.macro }.toSet()

    /** Regions that lie next to each other: leagues join with their neighbours, not with the other end of the same part of the world. */
    private val NEAR = listOf("NA" to "LATN", "NA" to "BR", "LATN" to "LATS", "LATN" to "BR", "LATS" to "BR", "EUW" to "EUE", "EUE" to "CIS", "EUE" to "MENA", "CIS" to "MENA", "MENA" to "AFR", "MENA" to "SA",
        "KR" to "JP", "KR" to "CN", "KR" to "PCS", "CN" to "PCS", "JP" to "PCS", "PCS" to "VN", "PCS" to "PH", "VN" to "TH", "VN" to "ID", "VN" to "PH", "VN" to "MYSG", "TH" to "MYSG", "TH" to "ID", "TH" to "PH",
        "ID" to "MYSG", "ID" to "PH", "ID" to "OCE", "PH" to "MYSG", "PH" to "OCE", "MYSG" to "SA", "MYSG" to "OCE", "TH" to "SA", "SA" to "OCE").flatMap { (a, b) -> listOf(a to b, b to a) }.groupBy({ it.first }, { it.second })
    private fun parts(l: League) = GameData.expand(l.region).ifEmpty { listOf(l.region) }

    /** Whether two leagues are neighbours: they touch on the map, and are of one part of the world or not much more than their own countries. */
    private fun near(a: League, b: League): Boolean {
        val x = parts(a); val y = parts(b)
        return x.any { r -> y.any { s -> r == s || s in NEAR[r].orEmpty() } } && (macros(a).any { it in macros(b) } || x.size <= 3 && y.size <= 3)
    }

    /** The leagues [l] could join: neighbours on its level, under the same top league, not too many clubs together. */
    private fun partners(w: World, l: League, peers: List<League>): List<League> = peers.filter { o -> o.id != l.id && o.upperId == l.upperId && clubs(w, o).size + clubs(w, l).size <= 20 && near(l, o) }

    /** A joint league's sides: the leagues it was made of, both gone. Null for any other league. */
    fun sides(w: World, l: League): Pair<League, League>? = l.predecessors.takeIf { it.size == 2 }?.mapNotNull { w.leagues.getOrNull(it)?.takeIf { x -> x.until > 0 && x.tier == l.tier } }?.takeIf { it.size == 2 }?.let { it[0] to it[1] }

    /** The side of a joint league a club belongs to: its country's, else its region's (null: neither). */
    private fun side(w: World, t: Team, s: Pair<League, League>): League? {
        val cc = Amateur.home(w, t)
        return listOf(s.first, s.second).firstOrNull { it.isHome(cc) } ?: listOf(s.first, s.second).firstOrNull { PastPlaces.fits(it, cc) } ?: listOf(s.first, s.second).firstOrNull { t.region == it.region }
    }

    /** Whether two joined leagues would do better on their own again: more of an audience on both sides than when they joined, and clubs enough. */
    private fun grown(w: World, l: League): Boolean {
        val s = sides(w, l) ?: return false
        if (w.season - l.since < 1) return false
        val by = clubs(w, l).groupBy { side(w, it, s)?.id }
        // (A league that joined in an older version: its audience is noted at the first look.)
        val talks = Formats.of(w, l.titleId).talks
        val then = (talks["at:${l.id}"] ?: run { talks["at:${l.id}"] = (following(w, l.titleId, clubs(w, l)) * 10).roundToInt(); return false }) / 10.0
        return listOf(s.first, s.second).all { x -> val own = by[x.id].orEmpty(); own.size >= 3 && following(w, l.titleId, own) >= then * .96 } && following(w, l.titleId, clubs(w, l)) >= then * 1.04
    }

    // ------------------------------------------------------------------ for a league's page

    /** What is said about a league now. [other]: the league it talks to, or the country that could leave ([years] seasons in a row so far). */
    class Talk(val kind: String, val other: League?, val country: String, val years: Int)

    /** A league's countries ([open]: those that could have a league of their own), what is being talked about, what is announced, and of a joint league the two it
     *  was made of with the audience it had then and has now. */
    class View(val shares: List<Share>, val open: Set<String>, val talks: List<Talk>, val announced: PendingChange?, val sides: Pair<League, League>?, val then: Double, val now: Double)

    fun view(w: World, l: League): View {
        val tf = w.formats[l.titleId]
        val shares = shares(w, l)
        val talks = tf?.talks.orEmpty().mapNotNull { (k, n) ->
            val p = k.split(':')
            when (p[0]) {
                OUT -> if (p[1] == "${l.id}") Talk(OUT, null, p[2], n) else null
                APART -> if (p[1] == "${l.id}") Talk(APART, null, "", n) else null
                JOIN -> if ("${l.id}" in p.drop(1)) w.leagues.getOrNull((if (p[1] == "${l.id}") p[2] else p[1]).toInt())?.let { Talk(JOIN, it, "", n) } else null
                else -> null
            }
        }
        val s = sides(w, l)
        return View(shares, shares.filter { apart(w, l, it.country) }.mapTo(HashSet()) { it.country }, talks,
            tf?.pending?.lastOrNull { p -> p.kind in KINDS && p.status == "announced" && p.state.split(';').any { it == "l=${l.id}" || it == "a=${l.id}" || it == "b=${l.id}" } },
            s, if (s == null) 0.0 else (tf?.talks?.get("at:${l.id}") ?: 0) / 10.0, if (s == null) 0.0 else following(w, l.titleId, clubs(w, l)))
    }

    // ------------------------------------------------------------------ talks

    /** The season is over: what holds is counted, talked about after one season and announced after two. */
    fun review(w: World) { for (id in w.titles) review(w, id) }
    fun review(w: World, titleId: String) = review(w, titleId, Rng.derive(w.seed, "unions", titleId, w.season))

    private class Case(val key: String, val rate: Double, val talk: () -> News, val announce: () -> PendingChange?)

    private fun review(w: World, id: String, rng: Rng) {
        val tf = Formats.of(w, id)
        val t = Catalogue.get(id)
        val open = live(w, id)
        val points = Coefficients.live(w, id)
        val cases = ArrayList<Case>()
        for (l in open) {
            for (s in shares(w, l)) if (s.ready && apart(w, l, s.country)) cases.add(Case("$OUT:${l.id}:${s.country}", (if (l.tier == 1) 200 else 0) + s.clubs.size * 10 + s.gap + s.following, {
                val c = GameData.countryInText(s.country)
                News(w.day, "Talk of a league of its own for $c", "${s.clubs.size} of the ${s.of} clubs of ${l.name} come from $c, they are stronger than the others and ${t.short} has its audience there. If that is so again next season, they can start their own league.", s.clubs.map { it.id }.take(8))
            }) { leave(w, l, s) })
            if (grown(w, l)) sides(w, l)?.let { (a, b) -> cases.add(Case("$APART:${l.id}", if (l.tier == 1) 240.0 else 40.0, {
                News(w.day, "${a.short} and ${b.short} could come back", "More people watch ${l.name} than when the two leagues joined, on both sides. If that lasts, ${a.name} and ${b.name} can stand on their own again.", clubs(w, l).map { it.id }.take(8))
            }) { PendingChange(APART, w.season + 1, w.day, "${l.short} parts into ${a.short} and ${b.short} again", "Both sides have the audience and the clubs for a league of their own again.", state = "l=${l.id}") }) }
        }
        // The weakest pair of a level that needs each other.
        for (level in open.groupBy { it.tier }.values) {
            val peers = level.filter { clubs(w, it).size >= 4 }
            if (peers.size < 5) continue
            val needing = peers.filter { l -> standing(w, l, peers, points).needs }
            // (A country's own league that is weak goes back to the regional league that covers it, whether that one needs it or not.)
            needing.flatMap { a -> partners(w, a, peers).filter { o -> if (o in needing) o.id > a.id else hosts(a, o) === o }.map { a to it } }
                .minByOrNull { (a, b) -> level(clubs(w, a)) + level(clubs(w, b)) + (if (hosts(a, b) != null) -40 else 0) + 2 * maxOf(0, clubs(w, a).size + clubs(w, b).size - MOST) }
                ?.let { (a, b) -> cases.add(Case("$JOIN:${a.id}:${b.id}", if (a.tier == 1) 230.0 else 30.0, {
                    News(w.day, "${a.short} and ${b.short} talk about one league", "${a.name} and ${b.name} are among the weaker leagues of the game and have fewer viewers than the others. If nothing changes by the end of next season, they can join and play as one league.", (clubs(w, a) + clubs(w, b)).map { it.id }.take(8))
                }) { together(w, a, b) }) }
        }
        // Seasons in a row: what does not hold any more starts again from nothing.
        val now = cases.associateBy { it.key }
        tf.talks.keys.retainAll { it.startsWith("at:") || it in now }
        // (The two most likely ones make the news.)
        var told = 0
        for (c in cases.sortedByDescending { it.rate }) { val n = (tf.talks[c.key] ?: 0) + 1; tf.talks[c.key] = n; if (n == 1 && told++ < 2) w.news.add(c.talk()) }
        if (tf.pending.any { it.status == "announced" && it.kind in Formats.LEAGUE_KINDS && it.kind != "expandleague" }) return
        if (tf.log.any { it.kind in KINDS && w.season - it.season < PAUSE }) return
        // Every league more than there were at the start makes the next one harder to found: a career does not break up into country leagues.
        val first = w.leagues.count { it.titleId == id && !it.academy && it.since == 0 }
        val more = maxOf(0, w.leagues.count { it.titleId == id && !it.academy && it.until == 0 } - first)
        for (c in cases.filter { (tf.talks[it.key] ?: 0) >= 2 }.sortedByDescending { it.rate }) {
            // (An agreement can take another season: two leagues have to want it, a country only itself.)
            if (!rng.chance(if (c.key.startsWith(JOIN)) 0.45 else if (c.key.startsWith(APART)) 0.7 else 0.7 / (1 + 0.5 * more))) continue
            announce(w, tf, c.announce() ?: continue)
            tf.talks.remove(c.key)
            break
        }
    }

    private fun announce(w: World, tf: TitleFormat, p: PendingChange) {
        val t = Catalogue.get(tf.titleId)
        val ids = p.state.split(';').filter { it.substringBefore('=') in setOf("l", "a", "b") }.mapNotNull { it.substringAfter('=').toIntOrNull() }
        val id = "${t.id}-${w.season}-${tf.log.count { it.season == w.season } + 1}"
        p.ids = listOf(id)
        tf.pending.add(p)
        tf.log.add(FormatChange(w.season, w.day, p.kind, "", p.text, p.why, ids, if (p.kind == OUT) emptyList() else ids, id, p.effective, "announced"))
        val teams = ids.flatMap { clubs(w, w.leagues[it]) }
        w.news.add(News(w.day, p.text, "From ${p.effective}: ${p.why}", teams.map { it.id }.take(8)))
        teams.firstOrNull { w.isUserTeam(it.id) }?.let { mine ->
            w.inbox.add(Message(w.day, "Competition office", p.text, "From ${p.effective}: ${p.why} ${mine.name} are part of it. Contracts, players and staff stay as they are."))
        }
    }

    private fun leave(w: World, l: League, s: Share): PendingChange {
        val t = Catalogue.get(l.titleId)
        return PendingChange(OUT, w.season + 1, w.day, "The clubs of ${GameData.countryInText(s.country)} leave ${l.short} for a league of their own",
            "${s.clubs.size} of the ${s.of} clubs of ${l.name} come from ${GameData.countryInText(s.country)}: ${s.clubs.joinToString(", ") { it.name }}. " +
                "They are ${if (s.gap >= 20) "stronger than the others (${s.gap.toInt()} points of Elo)" else "the ones who win it"} and ${t.short} has its audience there, so they start the ${newName(s.country, t.short)}. It counts for the coefficient on its own.",
            state = "l=${l.id};c=${s.country}")
    }

    private fun newName(cc: String, game: String) = "${GameData.countries[cc]?.name ?: cc} $game League"

    /** Of two leagues, the regional one that covers the other's country and takes its clubs back; null: they become a new league. */
    private fun hosts(a: League, b: League): League? = when {
        a.country.isEmpty() && b.country.length == 2 && PastPlaces.fits(a, b.country) -> a
        b.country.isEmpty() && a.country.length == 2 && PastPlaces.fits(b, a.country) -> b
        else -> null
    }

    private fun together(w: World, a: League, b: League): PendingChange {
        val host = hosts(a, b)
        val why = "Neither has the clubs or the audience of the other leagues; together they are stronger."
        if (host != null) { val guest = if (host === a) b else a
            return PendingChange(JOIN, w.season + 1, w.day, "${guest.short} joins ${host.short}", "$why ${guest.name} ends and its best clubs play ${host.name}.", state = "a=${host.id};b=${guest.id}") }
        val (name, _) = jointName(w, a, b)
        return PendingChange(JOIN, w.season + 1, w.day, "${a.short} and ${b.short} become one league", "$why The new league is the $name. Both histories are kept, and the two can part again.", state = "a=${a.id};b=${b.id}")
    }

    /** What a joint league is called: two countries' leagues after both ("France & Spain LoL League"), others after the part of the world they cover together
     *  ("LoL Latin America League"), or after both leagues where that name is taken. */
    internal fun jointName(w: World, a: League, b: League): Pair<String, String> {
        val t = Catalogue.get(a.titleId)
        fun taken(n: Pair<String, String>) = w.leagues.any { it.titleId == a.titleId && !(it.until > 0 && it.predecessors.toSet() == setOf(a.id, b.id)) && (it.name.equals(n.first, true) || it.short.equals(n.second, true)) }
        val regions = (parts(a) + parts(b)).distinct()
        val two = listOf(a, b).sortedBy { GameData.countries[it.country]?.name ?: "" }
        val area = dev.uem.em.gen.WorldGen.areaName(regions)
        val names = listOfNotNull(
            if (two.all { it.country.length == 2 }) two.joinToString(" & ") { GameData.countries[it.country]?.name ?: it.country } + " ${t.short} League" to two.joinToString("+") { it.country } + " ${t.short}" else null,
            // (The LCS and the CBLOL did join, as the League of the Americas.)
            if (a.tier == 1 && a.titleId == "lol" && regions.all { GameData.regions[it]?.macro == "AMER" }) "League of The Americas" to "LTA" else null,
            "${t.short} ${area.first} League" to "${t.short} ${area.second}")
        return names.firstOrNull { !taken(it) } ?: ("${a.name} & ${b.name}" to "${a.short}+${b.short}")
    }

    // ------------------------------------------------------------------ 1 January

    /** What was announced for [season] happens, before its calendar is drawn. */
    fun carryOut(w: World) { for (id in w.titles) carryOut(w, id) }
    fun carryOut(w: World, titleId: String, season: Int = w.season) {
        val tf = w.formats[titleId] ?: return
        for (p in tf.pending.toList()) {
            if (p.kind !in KINDS || p.status != "announced" || p.effective > season) continue
            val ok = apply(w, tf, p, season)
            p.status = if (ok) "effective" else "rejected"
            for (c in tf.log) if (c.id in p.ids) c.status = p.status
            if (!ok) w.news.add(News(w.day, "${Catalogue.get(titleId).short}: no change after all", "${p.text}: this will not happen, the leagues have changed since it was announced."))
        }
    }

    internal fun apply(w: World, tf: TitleFormat, p: PendingChange, season: Int): Boolean {
        fun league(k: String) = p.state.split(';').firstOrNull { it.startsWith("$k=") }?.substringAfter('=')?.toIntOrNull()?.let { w.leagues.getOrNull(it) }?.takeIf { it.until == 0 }
        // The last season's points are on file before anybody moves.
        Coefficients.record(w, tf.titleId, season - 1)
        val ok = when (p.kind) {
            OUT -> breakAway(w, tf, league("l") ?: return false, p.state.substringAfter("c="), season)
            JOIN -> join(w, tf, league("a") ?: return false, league("b") ?: return false, season)
            APART -> part(w, tf, league("l") ?: return false, season)
            else -> false
        }
        if (ok) { Academies.ensureLeagues(w); Circuits.topUp(w, tf.titleId) }
        return ok
    }

    /** A league that existed before comes back with its history, or a new one begins. */
    private fun begin(w: World, titleId: String, region: String, tier: Int, name: String, short: String, upper: Int, country: String, season: Int): League {
        w.leagues.firstOrNull { it.titleId == titleId && it.tier == tier && it.until > 0 && it.name == name && it.country == country && it.region == region && it.teamIds.isEmpty() }?.let { it.until = 0; it.upperId = upper; return it }
        return League(w.leagues.size, titleId, region, tier, name, short, upperId = upper, since = season, country = country).also { w.leagues.add(it) }
    }

    /** A country's clubs leave [old] for a league of their own. */
    private fun breakAway(w: World, tf: TitleFormat, old: League, cc: String, season: Int): Boolean {
        val c = GameData.countries[cc] ?: return false
        val t = Catalogue.get(old.titleId)
        val own = clubs(w, old).filter { Amateur.home(w, it) == cc }
        val before = clubs(w, old).size
        if (own.size < 3 || before - own.size < 2 || !apart(w, old, cc)) return false
        val second = Amateur.scene(w, old.titleId, cc).takeIf { it >= 0 }?.let { Amateur.ownLeague(w, w.amScenes[it]) }
        val l = begin(w, old.titleId, c.region, old.tier, newName(cc, t.short), "$cc ${t.short}", old.upperId, cc, season)
        if (old.id !in l.predecessors) l.predecessors.add(old.id)
        if (l.id !in old.successors) old.successors.add(l.id)
        // Second teams that play here follow their club's country.
        val seconds = if (old.tier == 2) old.teamIds.map { w.teams[it] }.filter { it.parentId >= 0 && Amateur.home(w, it) == cc } else emptyList()
        shareCoefficient(w, tf, old, l, own.mapTo(HashSet()) { it.id }, season)
        for (team in own + seconds) Season.moveTeam(w, team, l)
        // What the country already had below the old top league goes below the new one.
        if (old.tier == 1) for (low in w.leagues.filter { it.upperId == old.id && it.until == 0 && !it.academy && (isOwn(it, cc) || it.id == second?.id) }) {
            low.upperId = l.id; l.lowerId = low.id
            if (old.lowerId == low.id) old.lowerId = w.leagues.firstOrNull { it.upperId == old.id && it.until == 0 && !it.academy }?.id ?: -1
        }
        // (All its clubs of the league below come along, as far as there is room: there is no way up for them in the league it left.)
        val more = if (old.tier == 1 && second == null) w.leagues.filter { it.upperId == old.id && it.until == 0 && !it.academy }.sumOf { x -> clubs(w, x).count { Amateur.home(w, it) == cc } } else 0
        fill(w, l, maxOf(SIZE, minOf(MOST, own.size + more)), season)
        val rest = remainder(w, tf, old, c.region, season)
        fill(w, rest, if (rest === old) maxOf(LEAST, before) else SIZE, season)
        if (l.tier == 2) scene(w, l, cc, season) else Formats.joins(w, l)
        w.news.add(News(w.day, "${l.name} begins", "${own.joinToString(", ") { it.name }} leave ${old.name} and play for the title of ${GameData.countryInText(cc)} from $season" +
            (l.teamIds.map { w.teams[it] }.filter { it.parentId < 0 && it !in own }.takeIf { it.isNotEmpty() }?.let { "; ${it.joinToString(", ") { x -> x.name }} join them" } ?: "") + ".", l.teamIds.take(8)))
        return true
    }

    /**
     * What a league of two countries is once one has left ([gone]: its region; the Philippines and Indonesia in Wild Rift): the other one's own league. It takes over
     * everything the shared one had, and that ends. Any other league stays what it was.
     */
    private fun remainder(w: World, tf: TitleFormat, old: League, gone: String, season: Int): League {
        val zone = parts(old).takeIf { it.size == 2 && old.country.isEmpty() }?.singleOrNull { it != gone } ?: return old
        val c = GameData.countries.values.filter { it.region == zone && it.weight > 0 }.singleOrNull() ?: return old
        val t = Catalogue.get(old.titleId)
        val l = begin(w, old.titleId, c.region, old.tier, newName(c.code, t.short), "${c.code} ${t.short}", old.upperId, c.code, season)
        if (old.id !in l.predecessors) l.predecessors.add(old.id)
        if (l.id !in old.successors) old.successors.add(l.id)
        for (tid in old.teamIds.toList()) Season.moveTeam(w, w.teams[tid], l)
        for (x in w.leagues) if (x.upperId == old.id && x.until == 0) x.upperId = l.id
        l.lowerId = old.lowerId; old.lowerId = -1
        for (y in 1..Coefficients.YEARS) tf.coef["${season - y}:${l.id}"] = tf.coef["${season - y}:${old.id}"] ?: 0.0
        for (key in Formats.KEYS) tf.seeds.remove("$key:${old.id}")?.let { tf.seeds["$key:${l.id}"] = it }
        tf.rank = tf.rank.map { if (it == old.id) l.id else it }
        tf.proRel.remove(old.id)?.let { tf.proRel[l.id] = it }; tf.promo.remove(old.id)?.let { tf.promo[l.id] = it }
        old.until = season - 1
        if (l.tier == 2) scene(w, l, c.code, season)
        w.news.add(News(w.day, "${old.short} is now ${l.short}", "With only the clubs of ${GameData.countryInText(c.code)} left, ${old.name} ends and ${l.name} takes its place from $season.", l.teamIds.take(8)))
        return l
    }

    /** The country's amateur scene has a professional league now ([Amateur.reform] watches over it), and goes on below it if it has clubs enough. */
    private fun scene(w: World, l: League, cc: String, season: Int) {
        val s = Amateur.scene(w, l.titleId, cc).takeIf { it >= 0 }?.let { w.amScenes[it] } ?: return
        s.leagueId = l.id; s.streak = 0; s.since = season
    }

    /** More clubs for a league: the best of the leagues below it, else its region's best amateur clubs. */
    private fun fill(w: World, l: League, want: Int, season: Int) {
        if (l.tier == 2) { Circuits.rebalance(w, mapOf(l.id to want + l.teamIds.count { w.teams[it].parentId >= 0 })); return }
        val need = want - clubs(w, l).size
        if (need <= 0) return
        // The leagues below it (never a country's clubs that has its own league here); for a country's new league its clubs in the region's second leagues too.
        val mates = if (l.country.isEmpty()) emptyList() else w.leagues.filter { it.titleId == l.titleId && it.tier == l.tier + 1 && it.until == 0 && !it.academy }.flatMap { clubs(w, it) }.filter { l.isHome(Amateur.home(w, it)) }
        val up = (Leagues.candidates(w, l, 99).filter { Circuits.takes(w, l, Amateur.home(w, it)) } + mates).distinct().sortedByDescending { it.elo }.take(need)
        val from = up.mapNotNull { w.leagues.getOrNull(it.leagueId) }.distinct().associate { it.id to it.teamIds.size }
        for (team in up) {
            val low = w.leagues.getOrNull(team.leagueId)
            Season.moveTeam(w, team, l)
            w.news.add(News(w.day, "${team.name} join ${l.short}", "${l.name} has places to fill for $season: ${team.name}${low?.let { " (from ${it.short})" } ?: ""} take one of them.", listOf(team.id)))
        }
        if (from.isNotEmpty()) Circuits.rebalance(w, from)
        var guard = 0
        while (clubs(w, l).size < maxOf(LEAST, minOf(want, SIZE)) && guard++ < SIZE) {
            val team = Amateur.riser(w, l) ?: break
            Circuits.toTop(w, team, l, "a free place in ${l.short}, $season")
            w.news.add(News(w.day, "${team.name} go up to ${l.short}", "${l.name} has places to fill for $season and nobody below it: ${team.name} come up from the amateur leagues.", listOf(team.id)))
        }
    }

    /** Two leagues play as one. */
    private fun join(w: World, tf: TitleFormat, a: League, b: League, season: Int): Boolean {
        if (a.tier != b.tier || a.upperId != b.upperId) return false
        val host = hosts(a, b)
        val sizes = listOf(a, b).map { clubs(w, it).size }
        if (sizes.any { it < 2 }) return false
        val ends = if (host != null) listOf(if (host === a) b else a) else listOf(a, b)
        val c = host ?: run {
            val (name, short) = jointName(w, a, b)
            val regions = (parts(a) + parts(b)).distinct()
            val region = regions.singleOrNull() ?: "${GameData.regions[regions.first()]?.macro ?: "AMER"}-${regions.joinToString(".")}"
            val country = if (a.country.isEmpty() || b.country.isEmpty()) "" else (a.country.split(' ') + b.country.split(' ')).distinct().joinToString(" ")
            begin(w, a.titleId, region, a.tier, name, short, a.upperId, country, season).also { l -> for (x in listOf(a, b)) if (x.id !in l.predecessors) l.predecessors.add(x.id) }
        }
        // The better record of the two counts for the joint league (the host of a returning country keeps its own).
        for (y in 1..Coefficients.YEARS) { val k = season - y; tf.coef["$k:${c.id}"] = listOf(a, b).maxOf { tf.coef["$k:${it.id}"] ?: 0.0 } }
        // The best clubs of both, at least four of each (never without yours).
        val all = clubs(w, a) + clubs(w, b)
        fun best(l: League) = clubs(w, l).sortedWith(compareByDescending<Team> { w.isUserTeam(it.id) }.thenByDescending { it.elo })
        val sure = (best(a).take(4) + best(b).take(4)).toSet()
        val stay = (sure + (all - sure).sortedWith(compareByDescending<Team> { w.isUserTeam(it.id) }.thenByDescending { it.elo })).take(maxOf(MOST, sure.size)).toSet()
        val lowers = w.leagues.filter { it.until == 0 && !it.academy && (it.upperId == a.id || it.upperId == b.id) }
        for (team in all) {
            if (team in stay) { if (team.leagueId != c.id) Season.moveTeam(w, team, c); continue }
            // Those who miss out go down: a top league's clubs to the league below theirs, a second league's to the amateurs (see [Circuits.rebalance]).
            val low = if (a.tier == 1) Season.lowerFor(lowers.filter { it.upperId == team.leagueId }.ifEmpty { lowers }, Amateur.home(w, team), team.region) else null
            Season.moveTeam(w, team, low ?: c)
            if (low != null) w.news.add(News(w.day, "${team.name} miss out on ${c.short}", "The joint league has ${stay.size} places. ${team.name} play in ${low.name} in $season.", listOf(team.id)))
        }
        for (l in ends) for (tid in l.teamIds.toList()) Season.moveTeam(w, w.teams[tid], c)
        // The leagues below both feed the joint one; of two academy leagues, one goes on.
        for (low in lowers) low.upperId = c.id
        if (c.lowerId < 0 || w.leagues.getOrNull(c.lowerId)?.until != 0) c.lowerId = listOf(a, b).map { it.lowerId }.firstOrNull { it >= 0 && w.leagues[it].until == 0 } ?: -1
        val schools = w.leagues.filter { it.academy && it.until == 0 && (it.upperId == a.id || it.upperId == b.id || it.upperId == c.id) }
        schools.firstOrNull()?.let { first ->
            first.upperId = c.id
            for (x in schools.drop(1)) {
                for (tid in x.teamIds.toList()) { w.teams[tid].leagueId = first.id; if (tid !in first.teamIds) first.teamIds.add(tid) }
                x.teamIds.clear(); x.until = season - 1; if (first.id !in x.successors) x.successors.add(first.id)
            }
        }
        for (l in ends) { l.until = season - 1; if (c.id !in l.successors) l.successors.add(c.id) }
        if (a.tier == 1) {
            for (key in Formats.KEYS) { val s = listOf(a, b).sumOf { tf.seeds["$key:${it.id}"] ?: 0 }; if (s > 0) tf.seeds["$key:${c.id}"] = minOf(s, Formats.cap(key, c)); for (l in ends) tf.seeds.remove("$key:${l.id}") }
            tf.rank = tf.rank.map { if (it in ends.map { e -> e.id }) c.id else it }.distinct()
            tf.proRel[a.id]?.let { tf.proRel.putIfAbsent(c.id, it) }; tf.promo[a.id]?.let { tf.promo.putIfAbsent(c.id, it) }
        } else fill(w, c, minOf(MOST, clubs(w, c).size), season)
        // (What its clubs draw on the first day: more than that, and the two can stand on their own again.)
        if (host == null) tf.talks["at:${c.id}"] = (following(w, c.titleId, clubs(w, c)) * 10).roundToInt()
        w.news.add(News(w.day, if (host != null) "${ends[0].short} is part of ${c.short}" else "${c.name} begins", if (host != null) "The clubs of ${ends[0].name} play ${c.name} from $season: ${clubs(w, c).size} clubs."
            else "${a.name} and ${b.name} are one league from $season, with ${clubs(w, c).size} clubs. Their past seasons stay in their own histories.", c.teamIds.take(8)))
        return true
    }

    /** A joint league's two sides are leagues of their own again, under their old names. */
    private fun part(w: World, tf: TitleFormat, l: League, season: Int): Boolean {
        val s = sides(w, l) ?: return false
        val (a, b) = s
        val all = clubs(w, l)
        val by = all.groupBy { side(w, it, s) }
        if (listOf(a, b).any { by[it].orEmpty().size < 2 }) return false
        for (x in listOf(a, b)) {
            x.until = 0; x.upperId = l.upperId
            if (l.id !in x.predecessors) x.predecessors.add(l.id)
            if (x.id !in l.successors) l.successors.add(x.id)
            for (y in 1..Coefficients.YEARS) tf.coef["${season - y}:${x.id}"] = tf.coef["${season - y}:${l.id}"] ?: 0.0
        }
        for (tid in l.teamIds.toList()) w.teams[tid].let { t -> Season.moveTeam(w, t, side(w, t, s) ?: listOf(a, b).minBy { it.teamIds.size }) }
        // What feeds each side is where it was.
        for (low in w.leagues.filter { it.until == 0 && it.upperId == l.id && !it.academy }) {
            val cc = low.country.split(' ').first()
            low.upperId = (cc.takeIf { it.isNotEmpty() }?.let { listOf(a, b).firstOrNull { x -> PastPlaces.fits(x, it) } } ?: listOf(a, b).firstOrNull { x -> GameData.expand(low.region).any { it in GameData.expand(x.region) } }
                ?: listOf(a, b).firstOrNull { it.lowerId == low.id } ?: listOf(a, b).minBy { x -> if (macros(x).any { it in macros(low) }) 0 else 1 }).id
        }
        for (x in listOf(a, b)) x.lowerId = w.leagues.firstOrNull { it.id == x.lowerId && it.until == 0 && it.upperId == x.id }?.id ?: w.leagues.firstOrNull { it.until == 0 && it.upperId == x.id && !it.academy }?.id ?: -1
        // The academy league that went on goes to the side it came from, the other side's comes back ([Academies.ensureLeagues] sorts the teams).
        for (x in w.leagues.filter { it.academy && it.upperId == l.id }) {
            val home = listOf(a, b).firstOrNull { it.region == x.region } ?: a
            for (tid in x.teamIds.toList()) if (w.teams[tid].leagueId == x.id && w.teams.getOrNull(w.teams[tid].parentId)?.leagueId != home.id) { x.teamIds.remove(tid); w.teams[tid].leagueId = -1 }
            x.upperId = home.id
        }
        for (x in listOf(a, b)) if (Academies.academyLeague(w, x) == null) w.leagues.lastOrNull { it.academy && it.until > 0 && it.upperId == x.id }?.let { it.until = 0 }
        l.until = season - 1
        if (l.tier == 1) {
            for (key in Formats.KEYS) { val n = tf.seeds.remove("$key:${l.id}") ?: continue; tf.seeds["$key:${a.id}"] = maxOf(1, (n + 1) / 2); tf.seeds["$key:${b.id}"] = maxOf(1, n / 2) }
            tf.rank = tf.rank.flatMap { if (it == l.id) listOf(a.id, b.id) else listOf(it) }.distinct()
        }
        for (x in listOf(a, b)) {
            fill(w, x, SIZE, season)
            if (x.tier == 2 && x.country.length == 2) scene(w, x, x.country, season)
        }
        tf.talks.remove("at:${l.id}")
        w.news.add(News(w.day, "${a.short} and ${b.short} are back", "${l.name} is history: ${a.name} (${clubs(w, a).size} clubs) and ${b.name} (${clubs(w, b).size} clubs) play on their own again from $season.", (a.teamIds.take(4) + b.teamIds.take(4))))
        return true
    }

    /** The points of the last two seasons go with the clubs that earned them. */
    private fun shareCoefficient(w: World, tf: TitleFormat, old: League, new: League, gone: Set<Int>, season: Int) {
        for (y in 1..Coefficients.YEARS) {
            val k = season - y
            if ((tf.coef["$k:${old.id}"] ?: 0.0) == 0.0) { tf.coef["$k:${new.id}"] = 0.0; continue }
            val pts = Coefficients.season(w, old.titleId, k) { tid, l -> if (l == old.id && tid in gone) new.id else l }
            tf.coef["$k:${new.id}"] = pts[new.id] ?: 0.0; tf.coef["$k:${old.id}"] = pts[old.id] ?: 0.0
        }
    }
}
