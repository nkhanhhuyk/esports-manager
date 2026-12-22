package dev.uem.em.mgmt

import dev.uem.em.model.*

object Identity {
    val choices=linkedMapOf("development" to "Youth development","domestic" to "Domestic talent",
        "brand" to "Global stars","moneyball" to "Financial sustainability",
        "win-now" to "Win now","contender" to "Contend","patient" to "Patient rebuild")

    fun choose(w: World,org: Org,strategy: String): Boolean {
        if (!Roles.can(w,"finance") || org.id!=w.userOrg || org.identitySeason==w.season || strategy !in choices) return false
        org.strategy=strategy
        org.identitySeason=w.season
        return true
    }

    private fun react(w: World,org: Org,reason: String,delta: Double,player: Int = -1) {
        Supporters.scale(w,org,delta)
        if (org.id==w.userOrg) {
            org.reaction=reason
            org.reactionDay=w.day
            org.reactionPlayer=player
        }
    }

    fun promote(w: World,t: Team,p: Player) {
        val o=w.orgs.getOrNull(t.orgId) ?: return
        ManagerRecord.promote(w,t,p)
        val youth=o.strategy=="development"
        react(w,o,if (youth) "Supporters welcome a homegrown promotion." else "Fans applaud an academy graduate.",
            if (youth) .004 else .001,p.id)
    }

    fun move(w: World,p: Player,seller: Team?,buyer: Team,fee: Double) {
        if (seller!=null && seller.orgId==buyer.orgId) return
        val org=w.orgs.getOrNull(buyer.orgId) ?: return
        val expensive=fee>=100000
        val local=p.nats().contains(org.country)
        when {
            org.strategy=="domestic" && local -> react(w,org,"Local supporters welcome a domestic signing.",.003,p.id)
            org.strategy=="domestic" && !local && expensive -> react(w,org,"Supporters question the investment outside the domestic scene.",-.002,p.id)
            expensive && org.strategy=="moneyball" -> react(w,org,"The transfer fee worries budget-conscious supporters.",-.004,p.id)
            expensive || org.strategy=="brand" && p.rep>=70 -> react(w,org,"A headline signing attracts new supporters.",if (org.strategy=="brand") .005 else .002,p.id)
        }
        if (seller!=null && p.stats.filter { it.teamId==seller.id }.sumOf { it.gp } >= 150)
            react(w,w.orgs[seller.orgId],"Supporters are disappointed to lose a long-serving starter.",-.008,p.id)
    }

    fun results(w: World,org: Org,form: Double) {
        if (form >= -.15) return
        val high=org.strategy in listOf("brand","win-now","contender")
        react(w,org,if (high) "The losing run falls short of title ambitions." else "Supporters want results to improve.",
            if (high) -.005 else -.0015)
    }
}
