package dev.uem.em.mgmt

import dev.uem.em.model.*

object Affiliates {
    const val GRANT = 12000.0

    fun eligible(w: World, pro: Team, club: Team): Boolean {
        if (pro.titleId != club.titleId || pro.orgId == club.orgId || !pro.active || !club.active ||
            pro.orgId !in w.orgs.indices || club.orgId !in w.orgs.indices ||
            pro.kind.isNotEmpty() || pro.parentId >= 0 || pro.nationalOf.isNotEmpty() ||
            club.nationalOf.isNotEmpty() || club.parentId >= 0) return false
        return ClubProjects.amateur(club) || (w.leagues.getOrNull(club.leagueId)?.tier ?: 0) >
            (w.leagues.getOrNull(pro.leagueId)?.tier ?: 1)
    }

    fun connect(w: World, pro: Team, club: Team): Boolean {
        if (!eligible(w,pro,club) || pro.partnerUntil >= w.season ||
            w.teams.any { it.partnerUntil >= w.season && it.affiliate == club.id }) return false
        val owner = w.orgs[pro.orgId]
        if (owner.balance < GRANT) return false
        Economy.ledger(w,owner,"development",-GRANT,"Affiliate grant · ${club.name}")
        Economy.ledger(w,w.orgs[club.orgId],"development",GRANT,"Affiliate grant · ${pro.name}")
        pro.affiliate = club.id
        pro.partnerUntil = w.season
        observe(w,pro,club)
        return true
    }

    private fun observe(w: World, pro: Team, club: Team) {
        if (w.isUserTeam(pro.id)) for (id in club.roster)
            w.scouting[id] = maxOf(w.scouting[id] ?: 0,65)
    }

    fun weekly(w: World) {
        for (pro in w.teams) {
            if (pro.affiliate < 0 || pro.partnerUntil != w.season) continue
            val club = w.teams.getOrNull(pro.affiliate) ?: continue
            if (!eligible(w,pro,club)) continue
            observe(w,pro,club)
            club.chemistry = minOf(99.0,club.chemistry + .1)
            pro.chemistry = minOf(99.0,pro.chemistry + .05)
        }
    }
}
