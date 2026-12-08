package dev.uem.em.mgmt

import dev.uem.em.data.GameData
import dev.uem.em.model.MAX_NATS
import dev.uem.em.model.Player
import dev.uem.em.model.World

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
}
