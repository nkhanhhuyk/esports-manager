package dev.uem.em.mgmt

import dev.uem.em.model.*

object Streamers {
    fun grow(w: World,org: Org) {
        if (org.streamPolicy<=0) return
        for (id in org.teams) {
            val t=w.teams[id]
            if (!t.active || t.nationalOf.isNotEmpty() || t.kind.isNotEmpty()) continue
            for (pid in t.roster) {
                val p=w.players[pid]
                if (p.retired || p.teamId!=id) continue
                val audience=maxOf(p.followers,p.path?.breakout?.audience ?: 0)
                val gained=(Commerce.streamValue(w,p,1.0)*.08*org.streamPolicy).toInt()
                p.followers=(audience.toLong()+gained).coerceAtMost(100000000L).toInt()
            }
        }
    }

    fun fee(p: Player) = maxOf(100.0,p.followers*.05)

    fun sign(w: World,org: Org,p: Player): Boolean {
        if (!p.retired || (p.path?.returnSeason ?: 0)>0 || p.followers<1000 || org.id!=w.userOrg ||
            !Roles.can(w,"finance") || org.creators.size>=Business.maxCreators(org) ||
            org.creators.any { it.name==p.handle } || w.orgs.any { it.creators.any { c -> c.playerId==p.id } }) return false
        org.creators.add(CreatorDeal(p.handle,"Live",p.followers.toDouble(),fee(p),w.season+1,p.titleId,"former-pro",w.day,p.id))
        Supporters.add(w,org,1,p.followers*.006)
        return true
    }
}
