package dev.uem.em.mgmt

import dev.uem.em.model.*
import dev.uem.em.titles.Catalogue

/** Only appearances and titles recorded in the simulation. Imported biographical honours stay separate. */
object Milestones {
    const val GAMES = 0
    const val WINS = 1
    const val KILLS = 2
    fun totals(p: Player): IntArray {
        val result = IntArray(3)
        for (line in p.stats) {
            result[GAMES] += line.gp
            result[WINS] += line.w
            val k = Catalogue.get(line.titleId).statIndex["k"] ?: continue
            result[KILLS] += line.s.getOrNull(k)?.toInt() ?: 0
        }
        return result
    }

    private fun publish(w: World, p: Player, team: Int, label: String) {
        w.news.add(News(w.day, "Career milestone · $label", "They reached $label.", listOf(team), p.id))
    }

    fun clubSeasons(w: World, p: Player): Map<Int, Set<Int>> {
        val clubs = mutableMapOf<Int, MutableSet<Int>>()
        for (line in p.stats) {
            if (line.gp <= 0) continue
            val team = w.teams.getOrNull(line.teamId) ?: continue
            if (team.orgId < 0 || team.nationalOf.isNotEmpty()) continue
            clubs.getOrPut(team.orgId) { mutableSetOf() }.add(line.season)
        }
        return clubs
    }

    /** Called immediately after adding a game, once per line. On load, totals already include that game. */
    fun played(w: World, p: Player, team: Int, won: Boolean, kills: Int, firstOnTeam: Boolean) {
        val totals = p.milestoneTotals?.also {
            it[GAMES]++
            if (won) it[WINS]++
            it[KILLS] += kills
        } ?: totals(p).also { p.milestoneTotals = it }
        if (totals[GAMES] > 0 && totals[GAMES] % 100 == 0) publish(w, p, team, "${totals[GAMES]} games")
        if (won && totals[WINS] % 100 == 0) publish(w, p, team, "${totals[WINS]} wins")
        if (totals[KILLS] / 1000 > (totals[KILLS] - kills) / 1000)
            publish(w, p, team, "${totals[KILLS] / 1000 * 1000} kills")
        if (!firstOnTeam) return
        val seasons = p.stats.filter { it.gp > 0 }.map { it.season }.distinct().size
        if (seasons > 0 && seasons % 5 == 0 && p.stats.sumOf { if (it.season == w.season) it.gp else 0 } == 1)
            publish(w, p, team, "$seasons seasons")
        val club = w.teams[team].orgId
        val years = clubSeasons(w, p)[club]?.size ?: return
        if (years % 5 == 0 && p.stats.sumOf {
                if (it.season == w.season && w.teams.getOrNull(it.teamId)?.orgId == club) it.gp else 0
            } == 1) publish(w, p, team, "$years seasons at one club")
    }

    fun counts(c: Competition) = c.done && c.tier != CompTier.CHALLENGER &&
        !c.defKey.endsWith(":playin") && !c.name.endsWith("(cancelled)")

    fun titles(w: World, p: Player): Int = p.stats.map { it.teamId }.distinct().sumOf { team ->
        w.teams.getOrNull(team)?.trophies.orEmpty().count { trophy ->
            val c = w.comps.getOrNull(trophy.compId) ?: return@count false
            counts(c) && c.placements.firstOrNull() == team && c.pstats[p.id]?.let { it.teamId == team && it.gp > 0 } == true
        }
    }

    fun crowned(w: World, c: Competition, champion: Int) {
        if (!counts(c)) return
        c.pstats.forEachHead { pid, team, gp ->
            if (team == champion && gp > 0) {
                val p = w.players[pid]
                val count = titles(w, p)
                if (count == 1 || count > 0 && count % 5 == 0)
                    publish(w, p, team, if (count == 1) "their first title" else "$count titles")
            }
        }
    }
}
