package dev.uem.em.mgmt

import dev.uem.em.core.Dates
import dev.uem.em.model.*

/** Reuse offers so a race survives saving mid-window. */
object BidRace {
    fun closes(day: Int): Int {
        val month = Dates.month(day)
        return Dates.day(Dates.year(day) + if (month >= 11) 1 else 0,
            if (month in 5..6) 6 else 1, if (month in 5..6) 20 else 12)
    }

    fun active(o: Offer) = o.status == "pending" || o.status == "accepted"

    fun eligible(w: World, o: Offer, salary: Double): Boolean {
        val p = w.players[o.playerId]
        val t = w.teams[o.fromTeam]
        return p.teamId == o.toTeam && p.loanFrom < 0 && !p.retired && t.active &&
            t.titleId == p.titleId && t.orgId != w.teams[o.toTeam].orgId &&
            t.roster.size < Deals.maxRoster(t.titleId) && o.fee >= 0 &&
            w.orgs[t.orgId].balance >= o.fee + SalaryCap.taxCost(w,t,salary) &&
            SalaryCap.blocks(w,t,salary) == null && Imports.room(w,t,p)
    }

    fun submit(w: World, p: Player, buyer: Team, fee: Double, salary: Double, years: Int) {
        val existing = w.offers.filter { it.playerId == p.id && active(it) && it.toTeam == p.teamId }
        if (existing.any { it.fromTeam == buyer.id }) return
        val deadline = existing.firstOrNull { it.kind == "race" }?.expiresDay
            ?: minOf(closes(w.day), w.day + if (p.listed) 2 else 3)
        w.offers.add(Offer(Market.newOfferId(w), w.day, p.id, buyer.id, p.teamId, "race", fee, salary, years, expiresDay = deadline))
        if (existing.any { w.isUserTeam(it.fromTeam) })
            w.inbox.add(Message(w.day, buyer.name, "Rival bid for ${p.handle}",
                "Review competing bids in Market before ${Dates.short(deadline)}."))
    }

    fun raise(w: World, o: Offer): String {
        if (!Market.inWindow(w,w.teams[o.fromTeam]) || !w.isUserTeam(o.fromTeam) || o !in w.offers || !active(o) || o.kind != "bid")
            return "Bid unavailable."
        val amount = o.fee + maxOf(1000.0, o.fee * .1)
        if (amount > w.orgs[w.teams[o.fromTeam].orgId].balance) return "Insufficient funds."
        o.fee = amount
        return "Improved bid sent."
    }

    /** A listed or in-demand starter can attract a second club when a buyer goes public. */
    fun challenge(w:World) {
        if(w.day>=closes(w.day)) return
        val newBids=w.offers.filter { it.day==w.day-1 && it.kind=="bid" && it.status=="accepted" && w.isUserTeam(it.fromTeam) }
        for(o in newBids) {
            val p=w.players[o.playerId]
            if(p.teamId!=o.toTeam || !Market.settled(w,p) || p.buyout>0 && o.fee>=p.buyout ||
                (!p.listed && p.rep<65) || w.offers.any { it.kind=="race" && it.playerId==p.id && active(it) }) continue
            val fee=o.fee*1.05
            if(fee>Economy.marketValue(w,p)*1.35) continue
            val contenders=w.teams.filter { t -> t.active && Market.inWindow(w,t) && t.titleId==p.titleId && t.kind.isEmpty() &&
                t.nationalOf.isEmpty() && t.parentId<0 && !w.isUserTeam(t.id) && t.orgId!=w.teams[p.teamId].orgId &&
                t.roster.size<Deals.maxRoster(t.titleId) && Market.wouldStart(w,t,p) &&
                w.orgs[t.orgId].balance*Ambitions.budgetShare(w,t)>=fee && Imports.room(w,t,p) }
            for(t in contenders.sortedByDescending { it.elo }.take(4)) {
                val salary=Market.asking(w,t,p)
                if(SalaryCap.blocks(w,t,salary)!=null || Ambitions.refusal(w,p,t,salary,false)!=null) continue
                submit(w,p,t,fee,salary,2)
                break
            }
        }
    }

    fun resolve(w: World, settle: (Offer) -> Unit) {
        for ((pid, offers) in w.offers.filter { active(it) }.groupBy { it.playerId }) {
            val races = offers.filter { it.kind == "race" }
            if (races.isEmpty() || races.minOf { it.expiresDay } > w.day) continue
            val p = w.players[pid]
            val human = offers.filter { it.toTeam == p.teamId && w.isUserTeam(it.fromTeam) && it.status == "accepted" }
            val viable = races.filter { !Market.frozen(w) && eligible(w,it,it.salary) &&
                Ambitions.refusal(w,p,w.teams[it.fromTeam],it.salary,false) == null }
            val options = viable + human.filter { eligible(w,it,Market.asking(w,w.teams[it.fromTeam],p)) }
            val high = options.maxOfOrNull { it.fee } ?: 0.0
            val winner = human.firstOrNull { it.kind == "clause" || p.buyout > 0 && it.fee >= p.buyout }
                ?: options.filter { it.fee >= high * .93 }.maxWithOrNull(compareBy<Offer> {
                    val t = w.teams[it.fromTeam]
                    Ambitions.fit(w,p,t,if (it.kind == "race") it.salary else Market.asking(w,t,p)).total
                }.thenBy { it.fee })
            races.forEach { it.status = "withdrawn" }
            if (winner != null && winner.kind == "race") {
                settle(winner)
                winner.status = "done"
                if (human.isNotEmpty()) w.inbox.add(Message(w.day, w.teams[winner.fromTeam].name,
                    "Outbid for ${p.handle}", "The player agreed terms with another club."))
            }
        }
    }
}
