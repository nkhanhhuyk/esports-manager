package dev.uem.em.mgmt

import dev.uem.em.core.Dates
import dev.uem.em.core.formatMoney
import dev.uem.em.model.*

internal fun CareerBook.succession(): List<CareerBook.Entry> = buildList {
    val targets=w.shortlist.mapNotNull { w.players.getOrNull(it) }.filter { it.titleId==title && !it.retired }
    for(team in clubs) {
        if(!team.active || team.parentId>=0 || !(if(club<0) w.isUserTeam(team.id) else include(team.id))) continue
        val academy=Academies.of(w,team)
        for((i,role) in t.lineup.withIndex()) {
            val p=team.lineup.getOrNull(i)?.let { w.players.getOrNull(it) }
            val age=p?.let { Dates.ageAt(it.birth,w.day) } ?: 0
            val priority=when {
                p==null -> "Vacant"
                p.contractEnd<=w.season -> "Renew or replace"
                age>=28 -> "Veteran cover"
                p.contractEnd<=w.season+2 -> "Plan ahead"
                else -> "Covered"
            }
            val backups=(team.roster + academy?.roster.orEmpty()).map { w.players[it] }
                .filter { it!=p && !it.retired && role in it.roles }.sortedByDescending { it.ca }.take(2)
            val signing=targets.filter { role in it.roles && it.teamId!=team.id && it.teamId!=academy?.id && Imports.room(w,team,it) }.maxByOrNull { it.ca }
            val note=if(p==null) "No starter" else "Age $age · contract ${p.contractEnd} · age ${age+3} in three years"
            add(CareerBook.Entry("${t.role(role).short} · $priority",note+
                "\n${dev.uem.em.core.counted(backups.size, "internal candidate")} after starter"+
                if(signing!=null) " · shortlist last, value ${formatMoney(Economy.marketValue(w,signing))}" else "",
                listOfNotNull(p?.id)+backups.map { it.id }+listOfNotNull(signing?.id),listOf(team.id)))
        }
    }
}
