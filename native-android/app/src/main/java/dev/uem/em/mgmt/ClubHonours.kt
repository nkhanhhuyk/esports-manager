package dev.uem.em.mgmt

import dev.uem.em.core.counted
import dev.uem.em.model.*
import dev.uem.em.mgmt.CareerBook.Entry
import dev.uem.em.game.BoxStore
import kotlinx.serialization.Serializable

@Serializable
class RetiredHandle(val player: Int,val handle: String,val year: Int)

object ClubHonours {
    fun grade(w: World,p: Player,team: Team,through: Int): Pair<Int,String>? {
        val lines=p.stats.filter { it.teamId==team.id && it.season<=through && it.gp>0 }
        val games=lines.sumOf { it.gp }
        if (games<30) return null
        val years=lines.map { it.season }.distinct().size
        val titles=team.trophies.count { tr ->
            tr.season<=through && w.comps.getOrNull(tr.compId)?.let { c ->
                Milestones.counts(c) && c.placements.firstOrNull()==team.id &&
                    c.pstats[p.id]?.let { it.teamId==team.id && it.gp>0 }==true
            }==true
        }
        val following=if (through==w.season) minOf(20,p.followers/5000) else 0
        val score=games+years*22+titles*35+following
        return score to "${counted(games,"appearance")} · ${counted(years,"season")} · ${counted(titles,"title")} · ${counted(score,"point")}"
    }

    fun honour(w: World,team: Team,p: Player): Boolean {
        val org=w.orgs.getOrNull(team.orgId) ?: return false
        if (!w.isUserTeam(team.id) || !p.retired || (p.path?.returnSeason ?: 0)>0 ||
            (grade(w,p,team,w.season)?.first ?: 0)<300 || org.honours.any { it.player==p.id || it.handle.equals(p.handle,true) })
            return false
        org.honours.add(RetiredHandle(p.id,p.handle,w.season))
        return true
    }

    fun reserved(w: World,p: Player,handle: String): Boolean {
        val org=w.teams.getOrNull(p.teamId)?.orgId ?: return false
        return w.orgs.getOrNull(org)?.honours.orEmpty().any { it.player!=p.id && it.handle.equals(handle.trim(),true) }
    }
}

internal fun CareerBook.legends():List<Entry> {
    val rows=ArrayList<Pair<Int,Entry>>()
    for (p in w.players) {
        for (id in p.stats.asSequence().filter { it.titleId==title && it.season<=year && include(it.teamId) }.map { it.teamId }.distinct()) {
            val team=w.teams.getOrNull(id) ?: continue
            if (team.kind.isNotEmpty() || team.nationalOf.isNotEmpty()) continue
            val (score,detail)=ClubHonours.grade(w,p,team,year) ?: continue
            val label=when { score>=300 -> "Club legend"; score>=175 -> "Club icon"; else -> "Fan favourite" }
            rows.add(score to Entry(label,detail,listOf(p.id),listOf(id)))
        }
    }
    return rows.sortedByDescending { it.first }.map { it.second }
}

internal fun CareerBook.cabinet():List<Entry> = events.filter {
    it.placements.isNotEmpty() && include(it.placements.first())
}.map { c ->
    val memory=ChampionshipMemory.read(w,c)
    val f=memory.final
    val teams=listOf(memory.winner)+listOfNotNull(c.placements.getOrNull(1))
    val score=if (f==null) "Final score unavailable" else "Final ${maxOf(f.scoreA,f.scoreB)}–${minOf(f.scoreA,f.scoreB)}"
    val lineup=if (memory.lineup.isEmpty()) "Event participants" else "Deciding lineup"
    Entry("🏆 $year · champions", "$score · $lineup",memory.lineup.ifEmpty { memory.participants },
        teams,c.id,f?.id ?: -1)
}

internal fun CareerBook.greatest():List<Entry> {
    val finals=w.comps.filter { it.titleId==title && it.season<=year && it.done && (club<0 || club in it.teamIds) }
        .mapNotNull { ChampionshipMemory.final(w,it)?.id }.toSet()
    return w.fixtures.asSequence().filter { f ->
        f.done && f.titleId==title && (include(f.a)||include(f.b)) && w.comps[f.compId].season<=year
    }.map { f ->
        val c=w.comps[f.compId]
        val upset=f.winnerOdds in 1..300
        val close=f.scoreA+f.scoreB==f.bestOf && f.bestOf>1
        val stakes=c.prestige+(if (f.id in finals) 80 else if (f.nodeId.isNotEmpty()) 30 else 0)
        val base=stakes+(if (close) 45 else 0)+(if (upset) 45 else 0)
        base to f
    }.sortedByDescending { it.first }.take(100).map { (base,f) ->
        val games=BoxStore.get(w,f.id)?.games.orEmpty()
        val side=if (f.a==f.winner) 0 else 1
        val comeback=games.takeWhile { it.winner!=side }.size
        val score=base+comeback*25
        val tags=listOfNotNull(if (f.id in finals) "Final" else null,if(f.winnerOdds in 1..300) "Upset" else null,
            if (comeback>0) "Came back from 0–$comeback" else null).joinToString(" · ")
        score to Entry("${w.comps[f.compId].season} · ${f.scoreA}–${f.scoreB}","${counted(score,"point")} · $tags".trimEnd(' ','·'),teams=listOf(f.a,f.b),event=f.compId,fixture=f.id)
    }.sortedByDescending { it.first }.map { it.second }.toList()
}
