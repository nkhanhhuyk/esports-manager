package dev.uem.em.mgmt

import dev.uem.em.core.Dates
import dev.uem.em.core.formatMoney
import dev.uem.em.model.*
import dev.uem.em.titles.Catalogue

object ClubProjects {
    const val INVESTMENT=400000.0
    fun price(a:Org) = 500000.0 + a.rep.coerceAtLeast(0.0)*25000 + a.balance.coerceAtLeast(0.0)*.5

    // Keep both organisations, their staff, accounts and records. No group may enter the same title twice.
    fun canJoin(w:World,a:Org,b:Org):Boolean {
        if(a===b || a.ownerOrg>=0 || b.ownerOrg>=0 || b.teams.isEmpty()) return false
        val games=mutableSetOf<String>()
        for(org in w.orgs) {
            if(org.ownerOrg==b.id) return false
            if(org.id==a.id || org.ownerOrg==a.id)
                for(id in org.teams) if(w.teams[id].active) games.add(w.teams[id].titleId)
        }
        return b.teams.any { w.teams[it].active } && b.teams.all { id ->
            val t=w.teams[id]
            t.nationalOf.isEmpty() && t.kind.isEmpty() && t.titleId !in games
        }
    }

    fun invest(w:World,a:Org):String {
        if(a.id!=w.userOrg || !Roles.can(w,"finance") || a.ownerOrg>=0 || a.backed) return "Unavailable."
        Economy.ledger(w,a,"equity",INVESTMENT,"External investment")
        a.backed=true
        return "Investment received. Investors take 12% of positive monthly operating profit."
    }

    fun acquire(w:World,a:Org,b:Org,merger:Boolean):String {
        if(a.id!=w.userOrg || !Roles.can(w,"expansion") || !canJoin(w,a,b)) return "This group cannot combine those clubs."
        val cost=price(b) * if(merger) .5 else 1.0
        if(a.balance<cost) return "Insufficient funds."
        Economy.ledger(w,a,"ownership",-cost,if(merger) "Merger" else "Acquisition")
        b.ownerOrg=a.id
        b.sharedOwnership=merger
        if(merger) Economy.ledger(w,b,"equity",cost,"Merger investment")
        w.news.add(News(w.day,if(merger) "New ownership group" else "Club takeover",
            "${a.name} and ${b.name} will share commercial returns. Both retain their teams and histories.",a.teams+b.teams))
        return "Agreement completed."
    }

    fun distribute(w:World,a:Org,profit:Double) {
        if(profit<=0 || a.balance<=0) return
        val base=minOf(a.balance,profit)
        if(a.backed) Economy.ledger(w,a,"equity",-base*.12,"Investor share")
        val parent=w.orgs.getOrNull(a.ownerOrg) ?: return
        val amount=base * if(a.sharedOwnership) .1 else .2
        Economy.ledger(w,a,"ownership",-amount,"Group distribution")
        Economy.ledger(w,parent,"ownership",amount,"Group distribution")
    }

    fun sponsorRival(w:World,o:SponsorOffer):Org? = w.orgs.getOrNull(o.rivalOrg)
    fun awardRival(w:World,o:SponsorOffer) {
        val rival=sponsorRival(w,o) ?: return
        if (Brands.blocked(w,rival,o.industry)) return
        if(rival.id==w.userOrg || rival.sponsors.any { it.name==o.name && it.untilSeason>=w.season }) return
        rival.sponsors.add(Sponsor(o.name,o.rivalPrice,Market.firstSeason(w)+o.seasons-1,o.bonus,o.industry))
        w.news.add(News(w.day,"Sponsorship signed","${rival.name} secured ${o.name} for ${formatMoney(o.rivalPrice)} per month.",rival.teams.toList()))
    }

    fun head(w:World,t:Team) = t.staffIds.asSequence().mapNotNull { w.staff.getOrNull(it) }
        .firstOrNull { it.teamId==t.id && it.role=="head-coach" && !it.retired }
    val schools=listOf("Tactician","Draft specialist","Developer","Motivator")
    fun school(s:Staff) = s.coachingSchool.takeIf { it in schools.indices } ?: (0..3).maxBy { s.attrs.getOrElse(it){0} }
    fun focus(w:World,t:Team,k:Int)=head(w,t)?.let { school(it)==k }==true

    fun amateur(t:Team)=t.kind in listOf(Circuits.AMATEUR,Circuits.COUNTRY,Circuits.COLLEGIATE)
    fun ready(w:World,t:Team)=t.active && t.nationalOf.isEmpty() &&
        t.lineup.count { it>=0 }==Catalogue.get(t.titleId).teamSize && t.lineup.all { it in w.players.indices }
    fun cost(t:Team)=if(amateur(t)) 6000.0 else 18000.0
    fun camp(w:World,team:Team,host:Team):String {
        if(!w.isUserTeam(team.id) || !Roles.can(w,"finance") || !Roles.can(w,"tactics")) return "Camp unavailable."
        return book(w,team,host)
    }

    /** On the first scrim week of each month, a visiting club funds practice for a development side.
     * Use a separate random stream and never commit the manager's teams or funds. */
    internal fun invite(w:World,title:String) {
        if(Dates.dom(w.day)>7) return
        val pool=w.teams.filter { it.titleId==title && !w.isUserTeam(it.id) && it.orgId in w.orgs.indices &&
            it.campUntil<w.day && ready(w,it) }
        val hosts=pool.filter { amateur(it) }
        if(hosts.isEmpty()) return
        val rng=dev.uem.em.core.Rng.derive(w.seed,"camp",title,w.day)
        val host=rng.pick(hosts)
        val guests=pool.filter { it.parentId<0 && it.kind.isEmpty() && it.region!=host.region &&
            it.orgId!=host.orgId && w.orgs[it.orgId].balance>=cost(host)*50 }
        if(guests.isNotEmpty()) book(w,rng.pick(guests),host)
    }

    private fun book(w:World,team:Team,host:Team):String {
        if(!ready(w,team) || !ready(w,host) || team.region==host.region || team.titleId!=host.titleId ||
            team.orgId==host.orgId || team.campUntil>=w.day || host.campUntil>=w.day) return "Camp unavailable."
        val org=w.orgs[team.orgId]
        if(org.balance<cost(host)) return "Insufficient funds."
        Economy.ledger(w,org,"training",-cost(host),"International bootcamp")
        if(amateur(host) && host.orgId in w.orgs.indices)
            Economy.ledger(w,w.orgs[host.orgId],"training",cost(host)*.5,"Amateur host grant")
        team.campHost=host.id
        team.campUntil=w.day+13
        host.campUntil=team.campUntil
        host.campHost=-1
        for(pid in team.lineup) {
            val p=w.players[pid]
            p.fatigue=minOf(100.0,p.fatigue+6)
        }
        return "Two weeks booked. Results appear in scrims."
    }
}
