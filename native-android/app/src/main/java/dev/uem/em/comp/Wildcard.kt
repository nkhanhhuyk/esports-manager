package dev.uem.em.comp

import dev.uem.em.model.Competition
import dev.uem.em.model.League
import dev.uem.em.model.News
import dev.uem.em.model.World
import dev.uem.em.titles.Catalogue
import dev.uem.em.titles.TitleDef
import java.util.Locale

/**
 * The season's second international: the International Wildcard Championship, for the professional leagues without a place at the world championship
 * (the owner, 30 Dec 2026: "if they dont have places in like the main tournaments, can u make like a secondary competition for these regions just for the end of
 * season to gain coefficients. obv by region standings, the regions in both tournaments can change by coefficient and reputation and skill level all that").
 *
 * Before it, a league below the top division had no way to score: the places go to the leagues with points, and only a league with places could win
 * points. In a career checked in its fourth season, 19 of League of Legends' 25 leagues stood at 0.0 after every season.
 *
 * Every league that the season's places left out of the world championship sends at least its champion, the best of them (coefficient, strength and
 * reputation, see [Coefficients]) one or two clubs more. The results count for the league coefficient at [WEIGHT], and the league of the club that wins has
 * a place at the next world championship, as the winner of UEFA's Europa League has one in the Champions League ([promoted]). A league that does well here
 * in two seasons running comes up on its points, and a league that lost its place at the world championship plays here.
 */
object Wildcard {
    const val KEY = "iwc"
    /** Against First Stand's 1, MSI's 1.25 and the world championship's 1.5. */
    const val WEIGHT = 0.2
    /** The most clubs of one league. */
    const val CAP = 3

    fun isIt(c: Competition): Boolean = c.defKey.endsWith(":$KEY")

    fun of(w: World, titleId: String, season: Int): Competition? = w.comps.firstOrNull { it.season == season && it.defKey == "$titleId:$KEY" }

    fun names(t: TitleDef, season: Int): Pair<String, String> =
        if (t.id == "lol") "International Wildcard Championship $season" to "IWC" else "${t.short} International Wildcard Championship $season" to "${t.short} IWC"

    /** Clubs in an event of so many leagues (0: too few leagues for one). */
    fun size(leagues: Int): Int = when {
        leagues < 2 -> 0; leagues == 2 -> 6; leagues <= 8 -> 8
        else -> minOf(32, (leagues + 3) / 4 * 4)
    }

    /** The leagues with a place of their own at a world championship as it is planned, the places in its play-in counted. */
    fun direct(w: World, worlds: Competition): Set<Int> {
        val out = HashSet<Int>()
        val playIn = w.comps.firstOrNull { it.season == worlds.season && it.defKey == worlds.defKey + ":playin" }
        for (rule in worlds.entrants + playIn?.entrants.orEmpty()) {
            val p = rule.split(':')
            val (league, places) = when (p[0]) {
                "circuit", "points" -> p[1].removePrefix("L").toIntOrNull() to p.getOrNull(2)
                "pseed" -> p.getOrNull(2)?.toIntOrNull() to p.getOrNull(4)
                "invite" -> p.getOrNull(2)?.removePrefix("L")?.toIntOrNull() to p.getOrNull(3)
                // A territory's event, or a region's own qualifier (its key ends with the league).
                "top", "qual" -> w.comps.getOrNull(p[1].toIntOrNull() ?: -1).let { s -> (s?.defKey?.substringAfterLast(":L", "")?.toIntOrNull() ?: s?.leagueId) to p.getOrNull(2) }
                else -> continue
            }
            if (league != null && league in w.leagues.indices && (places?.toIntOrNull() ?: 0) > 0) out.add(league)
        }
        return out
    }

    /** The league whose club won the edition of [season]: it has a place at the next world championship (-1: no edition, or the league is gone). */
    fun promoted(w: World, titleId: String, season: Int): Int {
        val c = of(w, titleId, season)?.takeIf { it.done } ?: return -1
        val id = c.placements.firstOrNull()?.let { Coefficients.origin(w, c, it) } ?: return -1
        return w.leagues.getOrNull(id)?.takeIf { it.until == 0 && !it.academy }?.id ?: -1
    }

    /** Gives [league] a place among a world championship's [places] when the points gave it none; the place comes from the league that earned its last one with the least. */
    fun seat(places: IntArray, leagues: List<League>, score: DoubleArray, league: Int): IntArray {
        val i = leagues.indexOfFirst { it.id == league }
        if (i < 0 || places[i] > 0) return places
        val from = places.indices.filter { places[it] > 0 }.minByOrNull { score[it] / places[it] } ?: return places
        return places.copyOf().also { it[i] = 1; it[from]-- }
    }

    /** Clubs per league: one for every league not [there], then more for the best by [score] until the event is full. */
    fun places(w: World, leagues: List<League>, score: DoubleArray, there: Set<Int>): IntArray {
        val room = IntArray(leagues.size) { i -> if (leagues[i].id in there) 0 else minOf(CAP, leagues[i].teamIds.count { Coefficients.senior(w, it) }) }
        val total = size(room.count { it > 0 })
        if (total == 0) return IntArray(leagues.size)
        return Coefficients.allocate(score, total, 1, room)
    }

    /** The leagues' clubs at a season's edition (league id → clubs), as they were shared out. */
    fun seats(w: World, titleId: String, season: Int): Map<Int, Int> {
        val pre = "$season:$KEY:"
        return w.formats[titleId]?.seats.orEmpty().entries.filter { it.key.startsWith(pre) && it.value > 0 }.associate { it.key.removePrefix(pre).toInt() to it.value }
    }

    /** After the event: what it was worth, and where the leagues would stand next season (news). */
    internal fun finished(w: World, c: Competition) {
        val season = c.season
        val pts = Coefficients.season(w, c.titleId, season)
        val mine = c.teamIds.map { Coefficients.origin(w, c, it) }.filter { it >= 0 }.distinct().sortedByDescending { pts[it] ?: 0.0 }
        if (mine.isEmpty()) return
        fun name(id: Int) = w.leagues[id].short
        val champ = c.placements.firstOrNull() ?: return
        val home = Coefficients.origin(w, c, champ)
        val best = mine.take(4).joinToString(", ") { "${name(it)} ${String.format(Locale.ROOT, "%.1f", pts[it] ?: 0.0)}" }
        val worlds = Formats.eventName(c.titleId, "worlds")
        val sb = StringBuilder("${w.teams[champ].name} win it" + (if (home >= 0) " for ${name(home)}, which has a place at $worlds next season" else "") + ". League coefficient points this season: $best.")
        if (Formats.applies(c.titleId)) {
            val rows = RegionReport.read(w, c.titleId).rows
            val up = rows.filter { it.league in mine && it.league != home && it.next.getOrElse(2) { 0 } > 0 }
            val down = rows.filter { it.league !in mine && it.places.getOrElse(2) { 0 } > 0 && it.next.getOrElse(2) { 0 } == 0 }
            if (up.isNotEmpty()) sb.append(" As it stands, ${list(up.map { name(it.league) })} would come up on points.")
            if (down.isNotEmpty()) sb.append(" ${list(down.map { name(it.league) })} would lose ${if (down.size > 1) "their places" else "its place"} and play here.")
        }
        w.news.add(News(w.day, "${Catalogue.get(c.titleId).short}: what ${c.short} was worth", sb.toString(), listOf(champ)))
    }

    private fun list(names: List<String>) = if (names.size < 2) names.joinToString() else names.dropLast(1).joinToString(", ") + " and " + names.last()
}
