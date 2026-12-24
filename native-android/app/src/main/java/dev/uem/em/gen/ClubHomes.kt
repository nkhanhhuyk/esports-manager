package dev.uem.em.gen

import dev.uem.em.data.GameData
import dev.uem.em.mgmt.Naturalise
import dev.uem.em.model.Org
import dev.uem.em.model.World

/**
 * Where real organisations are based. The rosters' sources name a country for some clubs only; a club without one got a country
 * picked from its league's region or the country of its organisation's first team in another game, so Fnatic was at home in
 * Saudi Arabia, G2 Esports in Poland and Natus Vincere in Indonesia. That shows on a club's page, and since 24 Dec 2026 it
 * decides whose open cup the club plays in (see mgmt.OpenCups).
 */
object ClubHomes {
    /** By the organisation's key ([WorldGen.orgKey]; "nemesis.dota2" is a club that only shares its name with another game's). */
    private val HOMES: Map<String, String> = (
        "natusvincere UA, liquid NL, aurora RS, falcons SA, twistedminds SA, geekfam MY, secret GB, fnatic GB, g2 DE, vitality FR, karminecorp FR, koi ES, " +
        "giantx ES, sk DE, heretics ES, shifters CH, gentlemates FR, losratones GB, gamerlegion DE, heroic NO, ninjasinpyjamas SE, spirit RU, yandex RU, " +
        "lyon MX, shopifyrebellion CA, leviatan AR, estral MX, groundzero AU, flashwolves TW, ahq TW, nemesis.dota2 PH, legacy.cs2 BR, resilience CN, rrq ID, godsent SE, malvinas AR, wip FR, ramboot ES, qlashspain ES, " +
        "anubis EG, baam EG, pyramidiv EG, onemore EG, 3blgalaxy EG, gngamazigh MA, jskgamefy TN"
        ).split(", ").associate { it.substringBefore(' ') to it.substringAfter(' ') }

    /** An organisation's club that is at home elsewhere in one game. */
    private val GAMES = mapOf("lol|liquid" to "US", "cs2|liquid" to "US", "cs2|aurora" to "TR", "wildrift|secret" to "PH", "wildrift|rrq" to "PH", "dota2|nemesis.dota2" to "PH", "dota2|resilience" to "CN", "valorant|secret" to "PH", "valorant|shopifyrebellion" to "US",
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

    /**
     * Clubs that only share their name with another game's were one organisation with it ([WorldGen.namesake]). Each gets one of its own,
     * with the part of the supporters and the money that its teams stand for (a team that no longer plays counts little). Not in yours.
     */
    private fun apart(w: World) {
        for (t in w.teams) {
            if (!t.real || t.parentId >= 0 || t.nationalOf.isNotEmpty() || !WorldGen.namesake(t.titleId, t.name)) continue
            val o = w.orgs.getOrNull(t.orgId) ?: continue
            val its = o.teams.filter { it == t.id || w.teams[it].parentId == t.id }
            if (o.id == w.userOrg || its.size == o.teams.size) continue
            fun weight(l: List<Int>) = l.sumOf { if (w.teams[it].active) 1.0 else 0.1 }
            val part = weight(its) / weight(o.teams)
            // The old one may have been called after this club: it takes the name of the one that stays.
            val stays = o.teams.map { w.teams[it] }.filter { it.id !in its && it.parentId < 0 }.maxWithOrNull(compareBy({ it.active }, { it.elo }))
            if (stays != null && o.name.equals(t.name, ignoreCase = true) && w.orgs.none { it !== o && it.name.equals(stays.name, ignoreCase = true) }) { o.name = stays.name; o.short = stays.short }
            val name = if (w.orgs.none { it.name.equals(t.name, ignoreCase = true) }) t.name else "${t.name} ${dev.uem.em.titles.Catalogue.get(t.titleId).short}"
            val home = t.country.ifEmpty { o.country }
            val own = Org(w.orgs.size, name, t.short, home, GameData.regionOf(home), rep = o.rep, fans = o.fans * part, balance = o.balance * part, prestige = o.prestige, real = true,
                facilities = o.facilities.copyOf(), strategy = o.strategy)
            o.fans -= own.fans; o.balance -= own.balance
            w.orgs.add(own)
            for (id in its) {
                val x = w.teams[id]
                o.teams.remove(id); own.teams.add(id); x.orgId = own.id
                for (s in x.staffIds) w.staff.getOrNull(s)?.orgId = own.id
            }
        }
    }

    /** Once for a career from before 24 Dec 2026: its real organisations and their clubs get their homes. */
    fun correct(w: World) {
        if (w.clubHomes > 0) return
        w.clubHomes = 1
        if (w.fictional) return
        apart(w)
        PastTeams.modest(w)
        val seen = HashSet<String>()
        for (o in w.orgs) {
            if (!o.real) continue
            val key = o.teams.map { w.teams[it] }.firstOrNull { it.real && it.parentId < 0 && WorldGen.namesake(it.titleId, it.name) }?.let { WorldGen.orgKey(it.titleId, it.name) } ?: WorldGen.orgKey(o.name)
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
