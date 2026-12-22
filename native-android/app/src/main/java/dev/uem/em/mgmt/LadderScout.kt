package dev.uem.em.mgmt

import dev.uem.em.core.Rng
import dev.uem.em.model.*
import kotlinx.serialization.Serializable

@Serializable
class LadderDuel(val day: Int, val pro: Int, val win: Boolean, val pick: String, val gap: Int)

object LadderScout {
    /** Explicit individual challenge alongside the weekly aggregate. No fabricated head-to-head from a rank. */
    fun challenges(w: World, ladder: List<Player>) {
        val pros=ladder.filter { it.teamId>=0 && it.soloGames>0 && !it.retired }
            .groupBy { SoloQueue.server(w,it) to it.mainRole }
        for (p in ladder.asSequence().filter { it.teamId<0 && !it.retired && it.soloGames>=20 }.take(10)) {
            val key=SoloQueue.server(w,p) to p.mainRole
            val field=pros[key] ?: continue
            val rng=Rng.derive(w.seed,"ladder-challenge",w.day,p.id)
            val other=field[rng.int(0,minOf(field.size,5)-1)]
            val pick=p.profChar.maxByOrNull { it.value }?.key.orEmpty()
            val gap=(other.soloMmr-p.soloMmr).toInt()
            val win=rng.chance((.5-gap/1800.0+(SoloQueue.soloSkill(w,p)-SoloQueue.soloSkill(w,other))*.006).coerceIn(.05,.95))
            val path=p.path ?: PlayerPath().also { p.path=it }
            if (path.duels.lastOrNull()?.day==w.day) continue
            path.duels.add(LadderDuel(w.day,other.id,win,pick,gap))
            if (win && gap>=100 && w.userOrg>=0) w.scouting[p.id]=maxOf(50,w.scouting[p.id] ?: 0)
        }
    }

    fun peak(w: World,p: Player,season: Int): Pair<Int,Int>? {
        var best=Int.MAX_VALUE
        var week=0
        for (s in SoloArchive.weeks(w,p.titleId,season)) {
            val i=s.ids.indexOf(p.id)
            if (i<0) continue
            val place=(0 until i).count { s.server(it)==s.server(i) }+1
            if (place<best) { best=place; week=s.week }
        }
        return if (week==0) null else best to week
    }
}
