package dev.uem.em.mgmt

import dev.uem.em.core.Rng
import dev.uem.em.data.GameData
import dev.uem.em.model.ContractRec
import dev.uem.em.model.MAX_NATS
import dev.uem.em.model.Player
import dev.uem.em.model.Team
import dev.uem.em.model.World
import dev.uem.em.model.forEachHead

/**
 * Naturalisation: every season a player ends at a club of a country counts toward its nationality, over the whole
 * career (leaving pauses the count, coming back continues it; nothing resets). After [SEASONS] seasons the player
 * becomes a national of that country (up to five nationalities): no longer an import in its leagues, and free to
 * play for its national team. Kept on the player as "KR:3,CN:2" ([Player.natSeasons]).
 */
object Naturalise {
    /** Seasons at clubs of a country (counted over the career, not only straight ones) that earn its nationality. */
    const val SEASONS = 5

    /** Seasons counted in each country, in the order the player first played there. */
    fun seasons(p: Player): LinkedHashMap<String, Int> {
        val out = LinkedHashMap<String, Int>()
        if (p.natSeasons.isEmpty()) return out
        for (part in p.natSeasons.split(',')) {
            val i = part.indexOf(':')
            if (i <= 0) continue
            val n = part.substring(i + 1).toIntOrNull() ?: continue
            out[part.substring(0, i)] = n
        }
        return out
    }

    fun seasonsIn(p: Player, country: String): Int = seasons(p)[country] ?: 0

    private fun store(p: Player, m: Map<String, Int>) {
        p.natSeasons = if (m.isEmpty()) "" else m.entries.joinToString(",") { "${it.key}:${it.value}" }
    }

    /** One more season in [country]; returns the new count. */
    fun addSeason(p: Player, country: String): Int {
        val m = seasons(p)
        val n = (m[country] ?: 0) + 1
        m[country] = n
        store(p, m)
        return n
    }

    /** Sets a count (older saves: what they recorded). Never lowers one already kept. */
    fun atLeast(p: Player, country: String, n: Int) {
        if (country.isBlank() || n <= 0) return
        val m = seasons(p)
        if ((m[country] ?: 0) >= n) return
        m[country] = n
        store(p, m)
    }

    /** Seasons counted for a wrong country (the club is at home in [to], see gen.ClubHomes). */
    fun move(p: Player, from: String, to: String) {
        val m = seasons(p)
        if (from in p.nats()) return
        val n = m.remove(from) ?: return
        m[to] = (m[to] ?: 0) + n
        store(p, m)
        if (p.resCountry == from) p.resCountry = to
        if (p.residency == from) p.residency = to
    }

    /** Records how a nationality was gained ("n": naturalised, "h": family heritage). */
    fun note(p: Player, country: String, kind: Char, season: Int) {
        val keep = p.natVia.split(';').filter { it.isNotBlank() && !it.startsWith("$country:") }
        p.natVia = (keep + "$country:$kind$season").joinToString(";")
    }

    /** How the player holds a nationality, in words. */
    fun how(p: Player, country: String): String {
        if (country == p.nat) return "by birth"
        val rec = p.natVia.split(';').firstOrNull { it.startsWith("$country:") }?.substringAfter(':')
        return when {
            rec == null -> "second nationality"
            rec.startsWith("n") -> "naturalised in ${rec.drop(1)}"
            rec.startsWith("h") -> "family heritage (${rec.drop(1)})"
            else -> "second nationality"
        }
    }

    /**
     * Season end, for one player at a club in [country]: the season counts, and the fifth earns the nationality
     * (false when it changed nothing). A player who already holds five nationalities keeps counting.
     */
    fun season(w: World, p: Player, country: String): Boolean {
        val n = addSeason(p, country)
        // The older fields follow the latest country (older code and saves read them).
        p.resCountry = country; p.resYears = n
        if (n < SEASONS || country in p.nats() || p.nats().size >= MAX_NATS) return false
        if (!p.addNat(country)) return false
        note(p, country, 'n', w.season)
        return true
    }

    /** Countries the player is on the way to (not yet a national), with the seasons counted, most first. */
    fun progress(p: Player): List<Pair<String, Int>> =
        seasons(p).entries.filter { it.key !in p.nats() }.sortedByDescending { it.value }.map { it.key to it.value }

    /** Older saves: the straight seasons they counted, and residency (three straight seasons), carried into the new count. */
    fun migrate(w: World) {
        for (p in w.players) {
            if (p.resCountry.isNotBlank() && p.resYears > 0) atLeast(p, p.resCountry, p.resYears)
            if (p.residency.isNotBlank()) atLeast(p, p.residency, 3)
        }
    }

    fun countryName(cc: String) = GameData.countries[cc]?.name ?: cc

    /**
     * The country a club's seasons count toward: where the club is based. One organisation can field teams in several
     * regions (NAVI in the LEC and in Indonesia's MPL, Team Liquid in the LCS and the Philippines), and its own country
     * comes from whichever of its teams was made first, so it named the wrong country for many clubs. The club's country
     * is worked out once and kept: an academy's is its main team's; then the organisation's when that lies in the region
     * the club plays in; else the region's main country (for a league of several regions, one picked for the club). None
     * for national teams.
     */
    fun clubCountry(w: World, team: Team): String? {
        if (team.nationalOf.isNotEmpty()) return null
        if (team.country.isNotEmpty()) return team.country.takeIf { it in GameData.countries }
        val c = homeCountry(w, team) ?: return null
        team.country = c
        return c
    }

    private fun homeCountry(w: World, team: Team): String? {
        w.teams.getOrNull(team.parentId)?.takeIf { it.id != team.id && it.parentId < 0 }?.let { main -> clubCountry(w, main)?.let { return it } }
        val league = w.leagues.getOrNull(team.leagueId)
        val regions = HashSet<String>()
        league?.let { regions.addAll(GameData.expand(it.region)) }
        regions.addAll(GameData.expand(team.region))
        val oc = w.orgs.getOrNull(team.orgId)?.country?.takeIf { it in GameData.countries }
        if (oc != null && (regions.isEmpty() || GameData.regionOf(oc) in regions)) return oc
        val region = league?.region?.takeIf { GameData.expand(it).isNotEmpty() } ?: team.region.takeIf { GameData.expand(it).isNotEmpty() } ?: return oc
        return GameData.pickCountry(Rng.of("club-country|${team.titleId}|${team.id}"), region)
    }

    /**
     * Older saves counted seasons toward the organisation's country ([clubCountry] says why that was wrong): players at
     * an organisation's team in another region earned seasons, and after five a nationality, of a country they never
     * played in. Every player's count is redone from where they were when each season of the save ended (contract
     * records, else the club they played most for that season), and a nationality gained by naturalisation that the new
     * count does not reach is taken back; the games already played for that nation stay in the records. Returns the
     * players who lost a nationality, with it.
     */
    fun repair(w: World): List<Pair<Player, String>> {
        val lost = ArrayList<Pair<Player, String>>()
        for (p in w.players) {
            val earned = p.natVia.split(';').filter { it.substringAfter(':', "").startsWith("n") }.map { it.substringBefore(':') }
            if (p.natSeasons.isEmpty() && earned.isEmpty() && p.residency.isEmpty() && p.resCountry.isEmpty()) continue
            val counts = recount(w, p)
            store(p, counts)
            for (c in earned) {
                if (c == p.nat || (counts[c] ?: 0) >= SEASONS) continue
                if (dropNat(p, c)) lost.add(p to c)
                p.natVia = p.natVia.split(';').filter { it.isNotBlank() && !it.startsWith("$c:") }.joinToString(";")
            }
            if (p.residency.isNotEmpty() && (counts[p.residency] ?: 0) < 3) p.residency = ""
            val here = w.teams.getOrNull(p.teamId)?.let { clubCountry(w, it) }
            p.resCountry = here ?: counts.keys.lastOrNull() ?: ""
            p.resYears = counts[p.resCountry] ?: 0
        }
        return lost
    }

    /** Seasons at clubs of each country over the save, from where the player was when each season ended. */
    fun recount(w: World, p: Player): LinkedHashMap<String, Int> {
        val counts = LinkedHashMap<String, Int>()
        val recs = p.contracts
        val first = if (w.firstSeason > 0) w.firstSeason else (recs.firstOrNull()?.season ?: w.season)
        if (first >= w.season) return counts
        // The club played for most in each season (club lines only), for seasons before the first contract record.
        val played = HashMap<Int, IntArray>()
        p.stats.forEachHead { s, _, teamId, gp ->
            if (gp > 0 && w.teams.getOrNull(teamId)?.nationalOf?.isEmpty() == true) {
                val cur = played[s]
                if (cur == null || cur[1] < gp) played[s] = intArrayOf(teamId, gp)
            }
        }
        var ri = 0
        var last: ContractRec? = null
        for (s in first until w.season) {
            if (p.retiredSeason in 1..s) break
            while (ri < recs.size && recs[ri].season <= s) last = recs[ri++]
            val tid: Int? = when {
                last != null -> if (last.type in Contracts.ENDS) null else last.teamId
                recs.isNotEmpty() && recs[0].type in Contracts.ENDS -> recs[0].teamId
                played[s] != null -> played[s]!![0]
                recs.isEmpty() && p.teamId >= 0 -> p.teamId
                else -> null
            }
            val team = tid?.let { w.teams.getOrNull(it) } ?: continue
            val c = clubCountry(w, team) ?: continue
            counts[c] = (counts[c] ?: 0) + 1
        }
        return counts
    }

    /** Takes a nationality off a player (never the first); the ones after it move up. */
    private fun dropNat(p: Player, c: String): Boolean {
        if (c == p.nat) return false
        val more = p.natMore.split(',').map { it.trim() }.filter { it.isNotBlank() }
        if (p.nat2 == c) { p.nat2 = more.firstOrNull() ?: ""; p.natMore = more.drop(1).joinToString(","); return true }
        if (c !in more) return false
        p.natMore = (more - c).joinToString(",")
        return true
    }
}
