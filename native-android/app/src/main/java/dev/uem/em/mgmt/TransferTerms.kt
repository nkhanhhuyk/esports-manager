package dev.uem.em.mgmt

import dev.uem.em.core.formatMoney
import dev.uem.em.model.*
import kotlinx.serialization.Serializable

@Serializable
class SaleRights(val seller:Int, val buyer:Int, val fee:Double,val season:Int,val kind:Int,var paid:Boolean=false)

object TransferTerms {
    val labels=listOf("Cash only","15% of next sale","Buy back at 150%","20% on first title")
    fun describe(r: SaleRights) = labels[r.kind] + when(r.kind) {
        2 -> " · ${formatMoney(r.fee*1.5)} through ${r.season+2}"
        3 -> if(r.paid) " · paid" else " · ${formatMoney(r.fee*.2)}"
        else -> ""
    }
    fun pay(w:World,r:SaleRights,amount:Double) {
        if(amount<=0 || r.paid) return
        val a=w.orgs[w.teams[r.seller].orgId]
        val b=w.orgs[w.teams[r.buyer].orgId]
        Economy.ledger(w,b,"transfer-out",-amount,labels[r.kind])
        Economy.ledger(w,a,"transfer-in",amount,labels[r.kind])
        r.paid=true
    }
    fun trophy(w:World,team:Team) {
        for(pid in team.roster) {
            val r=w.players[pid].saleRights ?: continue
            if(r.buyer==team.id && r.kind==3) pay(w,r,r.fee*.2)
        }
    }
    fun repurchase(w:World,p:Player):String {
        val r=p.saleRights ?: return "No repurchase right."
        if(!w.isUserTeam(r.seller) || !Roles.can(w,"transfers") || r.kind!=2 || r.buyer!=p.teamId || !Market.inWindow(w,w.teams[r.seller]) || w.season>r.season+2 ||
            p.loanFrom>=0 || !Market.settled(w,p) || p.retired) return "Outside the option window."
        val team=w.teams[r.seller]
        val salary=Market.asking(w,team,p)
        val bid=Offer(-1,w.day,p.id,r.seller,r.buyer,"option",r.fee*1.5,salary,2)
        if(!BidRace.eligible(w,bid,salary)) return "Check cash, cap and roster space."
        Ambitions.refusal(w,p,team,salary,false)?.let { return it }
        Market.transfer(w,p,team,bid.fee,salary,2)
        return "Repurchase completed."
    }

    /** Exercise after normal loan return, before the season begins. */
    fun exercise(w:World,p:Player,hostId:Int,fee:Double) {
        val host=w.teams.getOrNull(hostId) ?: return
        if(fee<=0 || p.retired || w.isUserTeam(hostId) || !Market.wouldStart(w,host,p)) return
        val salary=Market.asking(w,host,p)
        if(!BidRace.eligible(w,Offer(-1,w.day,p.id,host.id,p.teamId,"option",fee,salary,2),salary) ||
            Ambitions.refusal(w,p,host,salary,false)!=null || fee>Economy.marketValue(w,p)*1.25) return
        Market.transfer(w,p,host,fee,salary,2)
    }
}
