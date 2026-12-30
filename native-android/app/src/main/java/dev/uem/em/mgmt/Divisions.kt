package dev.uem.em.mgmt

import dev.uem.em.core.formatMoney
import dev.uem.em.data.GameData
import dev.uem.em.model.*

/** The league, its results, and the playing contracts stay with the division. */
object Divisions {
    data class Bid(val buyer:Org,val amount:Double)
    private fun senior(t:Team) = t.active && t.parentId<0 && t.kind.isEmpty() && t.nationalOf.isEmpty() && t.leagueId>=0
    private fun independent(w:World,o:Org) = o.ownerOrg<0 && o.closedSeason==0 && w.orgs.none { it.ownerOrg==o.id }

    fun month(w:World,o:Org,costs:Double) {
        if (o.teams.none { senior(w.teams[it]) }) {
            if (o.id!=w.userOrg && o.balance<0 && o.closedSeason==0) o.balance=200000*GameData.economy(o.region)
            return
        }
        if (o.balance>=0) {
            if (o.balance>costs*3) o.distress=(o.distress-1).coerceAtLeast(0)
            return
        }
        o.distress=(o.distress+1).coerceAtMost(12)
        val own=o.id==w.userOrg
        if (o.distress==1) {
            if (own) w.inbox.add(Message(w.day,"Board","Cash deficit","Review costs in Finances or seek outside investment in Club projects."))
            else {
                val funds=-o.balance+maxOf(50000.0,costs*2)
                Economy.ledger(w,o,"equity",funds,"Emergency funding")
                w.news.add(News(w.day,"Emergency investment","Owners have provided ${formatMoney(funds)} after a cash shortfall.",o.teams.toList()))
            }
        }
        if (o.distress==2) {
            val sponsor=o.sponsors.minByOrNull { it.perMonth }
            if (sponsor!=null) {
                o.sponsors.remove(sponsor)
                w.news.add(News(w.day,"Sponsor pulls out","A sponsor has withdrawn. Monthly income falls by ${formatMoney(sponsor.perMonth)}.",o.teams.toList()))
            }
        }
        // User decisions remain voluntary. A crisis never sells a human manager's club or lineup.
        if (!own && o.distress==3 && !Market.frozen(w)) {
            val spare=o.teams.asSequence().map { w.teams[it] }.filter { senior(it) }
                .flatMap { t -> t.roster.asSequence().filter { it !in t.lineup }.map { w.players[it] } }
                .filter { it.loanFrom<0 && !it.retired && it.callUpFrom<0 && it.preContractTeam<0 }
                .maxByOrNull { it.salary }
            spare?.listed=true
            w.news.add(News(w.day,"Division put up for sale","Persistent losses have forced the owners to seek a buyer before the new season.",o.teams.toList()))
        }
    }

    /** Strong balance sheet plus competitive results and demand determine the price an AI owner can afford. */
    fun price(w:World,o:Org,title:String,base:Double):Double {
        val core=o.teams.map { w.teams[it] }.filter { senior(it) }
        if (core.isEmpty() || o.distress>0 || o.closedSeason>0 || o.ownerOrg>=0) return 0.0
        if (w.orgs.any { it.ownerOrg==o.id && it.teams.any { tid -> w.teams[tid].active && w.teams[tid].titleId==title } }) return 0.0
        val strength=core.maxOf { it.elo }
        val wins=core.count { it.trophies.lastOrNull()?.season?.let { year -> year>=w.season-1 }==true }
        if (strength<1500 && wins==0 && o.rep<60) return 0.0
        val demand=Audience.index(w,title,o.country)
        val ceiling=base*demand*(.65+o.rep/150+(strength-1500).coerceIn(-250.0,400.0)/1000+.1*wins)
        return minOf(ceiling,o.balance*.18).coerceAtLeast(0.0)
    }

    fun reserve(w:World,t:Team) = maxOf(50000.0, Economy.divisionValue(w,t)*.65)
    private fun sale(w:World,o:Org):Team? {
        if (o.id==w.userOrg || o.ownerOrg>=0 || o.closedSeason>0 || Exits.leaves(w,o)) return null
        val clubs=o.teams.map { w.teams[it] }.filter { senior(it) }
        val weakest=clubs.minByOrNull { it.elo } ?: return null
        val weak=clubs.size>1 && weakest.elo<1380 && weakest.history.takeLast(2).count { it.l>it.w }==2
        return weakest.takeIf { o.distress>=3 || weak }
    }
    fun eligible(w:World,buyer:Org,t:Team):Boolean {
        if (Market.frozen(w) || buyer.id==t.orgId || buyer.distress>0 || !independent(w,buyer)) return false
        if (buyer.teams.any { w.teams[it].titleId==t.titleId } || buyer.teams.none { senior(w.teams[it]) }) return false
        val l=w.leagues.getOrNull(t.leagueId) ?: return false
        val regs=GameData.expand(l.region)+l.region
        return (buyer.region in regs || GameData.lies(buyer.country, regs)) && independent(w,w.orgs[t.orgId]) && sale(w,w.orgs[t.orgId])==t
    }
    fun offers(w:World,o:Org,title:String):List<Team> {
        if (o.teams.any { w.teams[it].titleId==title }) return emptyList()
        return w.orgs.mapNotNull { sale(w,it) }.filter { it.titleId==title && eligible(w,o,it) }
    }

    fun submit(w:World,b:Org,t:Team,fee:Double):Boolean {
        if (b.id!=w.userOrg || !Roles.can(w,"expansion") || !fee.isFinite() ||
            fee<reserve(w,t) || fee>b.balance || !eligible(w,b,t)) return false
        b.slotTarget=t.id
        b.slotBid=fee
        return true
    }
    fun withdraw(b:Org) { b.slotTarget=-1; b.slotBid=0.0 }

    /** One sale per owner per year. Competing bids are priced again at settlement. */
    fun settle(w:World) {
        if (Market.frozen(w)) return
        val sellers=w.orgs.mapNotNull { sale(w,it) }.sortedByDescending { w.orgs[it.orgId].distress }
        val owners=w.orgs.filter { it.ownerOrg>=0 }.mapTo(hashSetOf()) { it.ownerOrg }
        val buyers=w.orgs.filter { it.id !in owners && it.ownerOrg<0 && it.closedSeason==0 && it.distress==0 &&
            it.teams.any { id -> senior(w.teams[id]) } }.flatMap { org -> listOf(org.region,org.country).distinct().map { it to org } }.groupBy({it.first},{it.second})
        val won=hashSetOf<Int>()
        val withdrawing=sellers.mapTo(hashSetOf()) { it.orgId }
        for(t in sellers) {
            val seller=w.orgs[t.orgId]
            if (seller.id in owners || seller.id in won) continue
            val l=w.leagues.getOrNull(t.leagueId) ?: continue
            val regions=(GameData.expand(l.region)+l.region).toSet()
            val floor=reserve(w,t)
            val bids=regions.flatMap { buyers[it].orEmpty() }.distinctBy { it.id }.mapNotNull { o ->
                if (o.id in withdrawing || o.id in won || o.teams.any { w.teams[it].titleId==t.titleId }) return@mapNotNull null
                val amount=if(o.id==w.userOrg) {
                    if(o.slotTarget!=t.id || !Roles.can(w,"expansion")) return@mapNotNull null
                    o.slotBid
                } else price(w,o,t.titleId,floor)
                if (amount>=floor && amount<=o.balance) Bid(o,amount) else null
            }
            val best=bids.maxByOrNull { it.amount }
            if (best!=null) {
                move(w,t,seller,best.buyer,best.amount,bids.size)
                won.add(best.buyer.id)
            } else if (seller.distress>=8 && seller.teams.count { senior(w.teams[it]) }==1) {
                // The operating company fails. An independent replacement takes the intact division.
                val next=Org(w.orgs.size,t.name+" Sporting Club",t.short,seller.country,seller.region,
                    rep=seller.rep*.75,fans=seller.fans*.7,balance=maxOf(300000.0,floor*3))
                w.orgs.add(next)
                move(w,t,seller,next,0.0,0)
            }
        }
        for(o in w.orgs) if(o.slotTarget>=0) {
            if(o.id==w.userOrg && o.id !in won) w.inbox.add(Message(w.day,"Board","Division bid closed","The offer was outbid, unaffordable or the division left the market. No payment was made."))
            withdraw(o)
        }
    }

    private fun move(w:World,t:Team,seller:Org,buyer:Org,fee:Double,count:Int) {
        val ids=seller.teams.filter { it==t.id || w.teams[it].parentId==t.id }
        for (id in ids) {
            val team=w.teams[id]
            Naturalise.clubCountry(w,team)
            seller.teams.remove(id)
            buyer.teams.add(id)
            team.orgId=buyer.id
            for(sid in team.staffIds) w.staff[sid].orgId=buyer.id
        }
        if(fee>0) {
            Economy.ledger(w,buyer,"ownership",-fee,"Division purchase")
            Economy.ledger(w,seller,"ownership",fee,"Division sale")
        }
        val closed=seller.teams.none { w.teams[it].active }
        if (closed) seller.closedSeason=w.season
        if (seller.balance>0) seller.distress=0
        val heading=if (fee==0.0) "Owner collapses" else "Division sale"
        val terms=if (fee==0.0) "An independent operator takes over." else "${dev.uem.em.core.counted(count, "bid")} · ${formatMoney(fee)} paid."
        w.news.add(News(w.day,heading,"${seller.name} hands the division to ${buyer.name}. $terms The roster and league place stay together.",ids))
        if (buyer.id==w.userOrg) w.inbox.add(Message(w.day,"Board","Division acquired","You won with ${formatMoney(fee)}. Review the squad and wages."))
    }
}
