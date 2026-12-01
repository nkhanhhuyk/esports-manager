package dev.uem.em.comp

import dev.uem.em.core.Rng
import dev.uem.em.core.clamp
import dev.uem.em.data.GameData
import dev.uem.em.model.CompTier
import dev.uem.em.model.Competition
import dev.uem.em.model.League
import dev.uem.em.model.News
import dev.uem.em.model.World
import dev.uem.em.titles.Catalogue
import dev.uem.em.titles.TitleDef

/**
 * Dynamic prize pools. Each edition's pool is set when it is scheduled, from the event's designed pool and:
 *  - the game's global popularity, which moves every season (esports growth, a competitive season with many
 *    different winners, a gripping world championship, and chance; see [rollover]);
 *  - the event's reputation (its prestige, which follows the quality of its field over the years);
 *  - the local market for a regional league or qualifier (how popular the game is in that region);
 *  - the size of the field;
 *  - crowdfunding for the Dota 2 world championship (it follows the game's popularity more strongly).
 */
object Prizes {
    class Factor(val name: String, val mult: Double)

    fun pop(w: World, titleId: String) = w.gamePop[titleId] ?: 1.0

    /** The game's popularity in a region (0-100), or its world average. */
    fun localPop(titleId: String, region: String): Double {
        val table = Catalogue.POPULARITY[titleId] ?: return 50.0
        val regs = GameData.expand(region).mapNotNull { r -> table[r] ?: GameData.regions[r]?.macro?.let { table[it] } }
        return if (regs.isEmpty()) table.values.average() else regs.average()
    }

    fun factors(w: World, t: TitleDef, tier: CompTier, league: League?, defKey: String, prestige: Int, entrants: Int): List<Factor> {
        val out = ArrayList<Factor>()
        out.add(Factor("Game popularity", pop(w, t.id)))
        val designed = if (defKey.isEmpty()) prestige else w.comps.firstOrNull { it.defKey == defKey }?.prestige ?: prestige
        out.add(Factor("Event reputation", (0.7 + 0.6 * prestige / 100.0) / (0.7 + 0.6 * designed / 100.0)))
        if (league != null) {
            val mean = Catalogue.POPULARITY[t.id]?.values?.average() ?: 50.0
            out.add(Factor("Local market", clamp(0.8 + 0.4 * localPop(t.id, league.region) / maxOf(10.0, mean), 0.75, 1.35)))
        }
        if (entrants > 0 && tier != CompTier.LEAGUE) out.add(Factor("Field size", clamp(0.9 + entrants / 160.0, 0.9, 1.15)))
        if (t.id == "dota2" && tier == CompTier.WORLDS) out.add(Factor("Crowdfunding", 1 + 0.4 * pop(w, t.id)))
        return out
    }

    /** The pool for a new edition (rounded to the thousand). */
    fun pool(w: World, t: TitleDef, tier: CompTier, league: League?, defKey: String, prestige: Int, entrants: Int, base: Double): Double {
        var p = base
        for (f in factors(w, t, tier, league, defKey, prestige, entrants)) p *= f.mult
        return (p / 1000).toInt() * 1000.0
    }

    /** For the competition page: what the pool is made of. */
    fun explain(w: World, c: Competition): String {
        val t = Catalogue.get(c.titleId)
        val fs = factors(w, t, c.tier, w.leagues.getOrNull(c.leagueId), c.defKey, c.prestige, c.teamIds.size)
        return fs.joinToString(" · ") { "${it.name} ×%.2f".format(it.mult) }
    }

    /**
     * Season end: each game's popularity moves — about 2% esports growth a year, more when the season was open
     * (many different league champions), a little when the world final went the distance, plus chance; pulled
     * gently back toward where it started so no game runs away. Big moves make the news.
     */
    fun rollover(w: World) {
        val rng = Rng.derive(w.seed, "game-pop", w.season)
        for (t in Catalogue.IDS.map { Catalogue.get(it) }) {
            if (w.teams.none { it.titleId == t.id && it.active }) continue
            val old = pop(w, t.id)
            val leagueTitles = w.comps.filter { it.titleId == t.id && it.season == w.season && it.tier == CompTier.LEAGUE && it.done && it.placements.isNotEmpty() && (w.leagues.getOrNull(it.leagueId)?.tier ?: 9) == 1 }
            val open = if (leagueTitles.size >= 3) leagueTitles.map { w.teams[it.placements[0]].orgId }.distinct().size.toDouble() / leagueTitles.size else 0.5
            val worlds = w.comps.lastOrNull { it.titleId == t.id && it.season == w.season && it.tier == CompTier.WORLDS && it.done }
            val epicFinal = worlds?.let { c -> w.fixtures.lastOrNull { it.compId == c.id && it.done }?.let { f -> minOf(f.scoreA, f.scoreB) * 2 + 1 >= f.bestOf } } == true
            val growth = 0.02 + (open - 0.5) * 0.05 + (if (epicFinal) 0.015 else 0.0) + rng.normal(0.0, 0.035) - (old - 1.0) * 0.08
            val next = clamp(old * (1 + growth), 0.5, 2.5)
            w.gamePop[t.id] = next
            val change = next / old - 1
            if (kotlin.math.abs(change) >= 0.06) w.news.add(News(w.day, "${t.short} ${if (change > 0) "booms" else "cools"}: audiences ${if (change > 0) "up" else "down"} ${"%.0f".format(kotlin.math.abs(change) * 100)}%",
                "${t.name} ${if (change > 0) "grew" else "shrank"} this season${if (open > 0.7) " after an open season with many different champions" else ""}${if (epicFinal) " and a world final that went the distance" else ""}. Prize pools for next season follow."))
        }
    }
}
