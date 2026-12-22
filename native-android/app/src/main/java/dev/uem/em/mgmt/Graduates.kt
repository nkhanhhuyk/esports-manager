package dev.uem.em.mgmt

import dev.uem.em.model.*

object Graduates {
    /** A first pro registration grant, then a solidarity share of major sales paid by the seller. */
    fun pay(w: World,p: Player,buyer: Team,seller: Team?,fee: Double) {
        if (buyer.kind.isNotEmpty() || buyer.nationalOf.isNotEmpty()) return
        val training = p.career.asReversed().firstNotNullOfOrNull { e ->
            w.teams.getOrNull(e.teamId)?.takeIf { e.type in listOf(Circuits.AMATEUR,Circuits.COUNTRY,Circuits.COLLEGIATE) }
        } ?: return
        val beneficiary = w.orgs.getOrNull(training.orgId) ?: return
        val amount = when {
            seller != null && fee >= 100000 && seller.orgId != training.orgId -> {
                val share = kotlin.math.round(fee * .02)
                Economy.ledger(w,w.orgs[seller.orgId],"development",-share,"Training share · ${p.handle}")
                share
            }
            seller == null && p.contracts.isEmpty() && p.career.none {
                val team = w.teams.getOrNull(it.teamId)
                team != null && team.kind.isEmpty() && team.nationalOf.isEmpty()
            } -> 1500.0
            else -> return
        }
        Economy.ledger(w,beneficiary,"development",amount,"Development compensation · ${p.handle}")
    }

    class Row(val org: Int) {
        val players=ArrayList<Int>()
        var games=0
        var wins=0
        var mvps=0
        val points get()=players.size*10 + games + wins + mvps*3
    }

    /** Credit one academy per player, the last one before their first senior appearance. */
    fun ranking(w: World,title: String,season: Int): List<Row> {
        val byOrg=HashMap<Int,Row>()
        for (p in w.players) {
            val lines=p.stats.filter { l ->
                if (l.titleId != title || l.season > season || l.gp <= 0) return@filter false
                val t=w.teams.getOrNull(l.teamId) ?: return@filter false
                t.parentId < 0 && t.kind.isEmpty() && t.nationalOf.isEmpty()
            }
            if (lines.none { it.season == season }) continue
            val first=lines.minOf { it.season }
            val debut=p.career.firstOrNull { e -> e.season == first && lines.any { it.season==first && it.teamId==e.teamId } }
            val origin=p.career.asReversed().firstNotNullOfOrNull { e ->
                if (e.season>first || (debut!=null && e.day>debut.day)) null
                else w.teams.getOrNull(e.teamId)?.takeIf { it.titleId==title && it.parentId>=0 }
            } ?: continue
            val row=byOrg.getOrPut(origin.orgId) { Row(origin.orgId) }
            row.players.add(p.id)
            for (l in lines) if (l.season==season) {
                row.games+=l.gp
                row.wins+=l.w
                row.mvps+=l.mvps
            }
        }
        return byOrg.values.sortedWith(compareByDescending<Row> { it.points }.thenBy { it.org })
    }
}
