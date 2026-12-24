package dev.uem.em.gen

import dev.uem.em.data.GameData
import dev.uem.em.mgmt.Naturalise
import dev.uem.em.model.World

/**
 * Where real organisations are based. The rosters' sources name a country for some clubs only; a club without one got a country
 * picked from its league's region or the country of its organisation's first team in another game, so Fnatic was at home in
 * Saudi Arabia, G2 Esports in Poland and Natus Vincere in Indonesia. That shows on a club's page, and since 24 Dec 2026 it
 * decides whose open cup the club plays in (see mgmt.OpenCups).
 */
object ClubHomes {
    /** By the organisation's key ([WorldGen.orgKey]). */
    private val HOMES: Map<String, String> = (
        "natusvincere UA, liquid NL, aurora RS, falcons SA, twistedminds SA, geekfam MY, secret GB, fnatic GB, g2 DE, vitality FR, karminecorp FR, koi ES, " +
        "giantx ES, sk DE, heretics ES, shifters CH, gentlemates FR, losratones GB, gamerlegion DE, heroic NO, ninjasinpyjamas SE, spirit RU, yandex RU, " +
        "lyon MX, shopifyrebellion CA, leviatan AR, estral MX, groundzero AU, flashwolves TW, ahq TW, wip FR, ramboot ES, qlashspain ES, " +
        "anubis EG, baam EG, pyramidiv EG, onemore EG, 3blgalaxy EG, gngamazigh MA, jskgamefy TN"
        ).split(", ").associate { it.substringBefore(' ') to it.substringAfter(' ') }

    /** An organisation's club that is at home elsewhere in one game. */
    private val GAMES = mapOf("lol|liquid" to "US", "cs2|liquid" to "US", "cs2|aurora" to "TR", "wildrift|secret" to "PH", "valorant|secret" to "PH", "valorant|shopifyrebellion" to "US",
        "lol|leviatan" to "AR", "lol|estral" to "MX", "lol|groundzero" to "AU")

    /** The home of most clubs of a league whose region's biggest country has a league of its own (Türkiye's TCL beside the Arabian League). */
    private val LEAGUES = mapOf("lol-al" to "EG")
    fun league(leagueId: String?): String? = LEAGUES[leagueId]

    /** Where an organisation is based, or null when it is not known here. */
    fun org(key: String): String? = HOMES[key]

    /**
     * The home of an organisation's club in one game, whose league covers these [regions], or null when the data and the region
     * decide: an organisation can field a club on another continent, and a country's own league is played by clubs at home there
     * (Natus Vincere in Indonesia's MPL).
     */
    fun club(titleId: String, key: String, regions: Collection<String>): String? {
        GAMES["$titleId|$key"]?.let { return it }
        val home = HOMES[key] ?: return null
        val lands = GameData.countries.values.filter { it.region in regions }
        if (lands.isEmpty()) return home
        if (lands.size == 1) return null
        return home.takeIf { lands.any { c -> c.code == home || (c.weight > 0 && c.continent == GameData.continentOf(home)) } }
    }

    /** Once for a career from before 24 Dec 2026: its real organisations and their clubs get their homes. */
    fun correct(w: World) {
        if (w.clubHomes > 0) return
        w.clubHomes = 1
        if (w.fictional) return
        val seen = HashSet<String>()
        for (o in w.orgs) {
            if (!o.real) continue
            val key = WorldGen.orgKey(o.name)
            // (The first organisation of a name is the one meant: Team Liquid, not Team Liquid PH.)
            val home = HOMES[key]?.takeIf { seen.add(key) } ?: continue
            if (o.country != home) { o.country = home; GameData.countries[home]?.region?.let { o.region = it } }
            for (tid in o.teams) {
                val team = w.teams[tid]
                if (!team.real || team.nationalOf.isNotEmpty() || team.parentId >= 0 || team.kind.isNotEmpty()) continue
                val now = club(team.titleId, key, GameData.expand(w.leagues.getOrNull(team.leagueId)?.region ?: team.region)) ?: continue
                val old = team.country
                if (old == now) continue
                team.country = now
                // The seasons that its players spent there count toward the right country's nationality.
                if (old.isNotEmpty()) for (pid in team.roster) Naturalise.move(w.players[pid], old, now)
            }
        }
    }
}
