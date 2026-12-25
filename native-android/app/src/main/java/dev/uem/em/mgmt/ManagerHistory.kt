package dev.uem.em.mgmt

import dev.uem.em.core.Dates
import dev.uem.em.core.counted
import dev.uem.em.mgmt.CareerBook.Entry
import dev.uem.em.model.*
import kotlin.math.roundToInt
import kotlinx.serialization.Serializable

@Serializable
class Tenure(val org:Int,val day:Int,val season:Int,var until:Int = -1)

object ManagerHistory {
    fun note(w:World) {
        val current=w.tenures.lastOrNull()?.takeIf { it.until<0 }
        val org=if(w.sacked || w.spectator) -1 else w.userOrg
        if(current?.org==org) return
        if(current!=null) current.until=w.day
        if(org>=0) w.tenures.add(Tenure(org,w.day,w.season))
    }

    fun legacy(w:World,title:String):List<Entry> = buildList {
        for(period in w.tenures.asReversed()) {
            val end=period.until.takeIf { it>=0 } ?: w.day
            val ids=w.orgs[period.org].teams.filter { w.teams[it].titleId==title }
            if(ids.isEmpty()) continue
            val counts=ids.toHashSet()
            val games=w.fixtures.filter { it.done && it.day in period.day..end && (it.a in counts || it.b in counts) }
            val wins=games.count { it.winner in counts }
            val coaches=w.staff.filter { s -> s.spells.any { it.teamId in counts && it.role.contains("coach") &&
                it.from<=end && (it.to<0 || it.to>=period.day) } }
            val promoted=w.players.filter { p -> p.career.any { it.teamId in counts && it.day in period.day..end && it.type=="promoted" } }
            val trophies=games.groupBy { it.compId }.count { (id,fs) ->
                val c=w.comps[id]
                Milestones.counts(c) && c.placements.firstOrNull() in counts && c.stages.lastOrNull()?.fixtureIds?.lastOrNull() in fs.map { it.id }
            }
            add(Entry("${Dates.format(period.day)} – ${Dates.format(end)}",
                "${counted(wins,"win")} in ${games.size} series · ${counted(trophies,"title")} · ${counted(coaches.size,"coach","coaches")} · ${counted(promoted.size,"promotion")}",
                promoted.map { it.id },ids))
            for(s in coaches) add(Entry("Coaching staff",Staffing.label(s),staff=s.id))
        }
    }

    /** Reuse the closing season's list. No daily world scan. */
    fun watch(w:World,title:String,players:List<Player>) {
        var record=0
        val best=mutableListOf<Pair<Int,Int>>()
        for(p in players) {
            if(p.titleId!=title) continue
            val games=p.stats.totalGames()
            if(games>record) record=games
            if(!p.retired) best.add(p.id to games)
        }
        if(record<100) return
        val chase=best.filter { record-it.second in 1..10 }.maxByOrNull { it.second } ?: return
        w.news.add(News(w.day,"Career games record in sight","They are ${counted(record-chase.second,"game")} from the ${dev.uem.em.titles.Catalogue.get(title).name} record of $record in this save.",
            milestonePlayer=chase.first))
    }

    fun story(w:World,p:Player):List<Entry> = buildList {
        val played=p.stats.filter { it.gp>0 }.groupBy { it.season }.toSortedMap()
        val peak=played.maxByOrNull { (_,lines) -> lines.sumOf { it.ratingSum } / lines.sumOf { it.gp } }?.key
        val awards=w.awards.filter { it.playerId==p.id }.groupBy { it.season }
        val cups=Legacy.honours(w,p).filter { it.trophy && !it.past }.groupBy { it.season }
        val moves=p.career.groupBy { it.season }
        for(y in (played.keys + awards.keys + moves.keys + cups.keys).sorted()) {
            val lines=played[y].orEmpty()
            val gp=lines.sumOf { it.gp }
            val chapter=when { gp>0 && y==peak -> "Peak rating"; !cups[y].isNullOrEmpty() -> "Champion"
                y==played.keys.firstOrNull() -> "First recorded games"
                moves[y].orEmpty().any { it.type=="transferred" } -> "A new team"
                else -> "Season in review" }
            val honours=awards[y].orEmpty().size
            val narrative=buildString {
                if(gp>0) append("They won ${lines.sumOf { it.w }} of ${counted(gp,"game")} and averaged %.2f. ".format(lines.sumOf { it.ratingSum }/gp))
                if(honours>0) append("They earned ${dev.uem.em.core.counted(honours, "individual honour")}. ")
                if(!cups[y].isNullOrEmpty()) append("They lifted ${counted(cups[y]!!.size,"trophy","trophies")}. ")
                append(moves[y].orEmpty().joinToString(" · ") { it.type })
            }
            add(Entry("$y · $chapter",narrative,teams=(lines.map { it.teamId } + moves[y].orEmpty().map { it.teamId }).distinct()))
            for(c in cups[y].orEmpty()) add(Entry("Trophy","",event=c.compId))
        }
        if(p.retired) add(Entry("${p.path?.chapter?.takeIf { it.isNotEmpty() } ?: "Retirement"} · ${p.retiredSeason}","${dev.uem.em.core.counted(p.stats.totalGames(), "recorded appearance")}."))
        w.staff.firstOrNull { it.playerId==p.id }?.let {
            add(Entry("After playing",Staffing.label(it),teams=listOf(it.teamId),staff=it.id))
        }
    }
}

internal fun CareerBook.archive(topic:String):List<Entry> = when(topic) {
    "Yearbook" -> buildList {
        for(c in events.sortedByDescending { it.prestige }) {
            val winner=c.placements.firstOrNull() ?: continue
            if(!include(winner) && club !in c.teamIds) continue
            add(Entry("$year · Champions",if(c.mvp>=0) "Event MVP shown above" else "",listOfNotNull(c.mvp.takeIf { it>=0 }),listOf(winner),c.id))
        }
        for(a in w.awards) if(a.titleId==title && a.season==year && a.playerId>=0 && (club<0 || a.teamId==club))
            add(Entry("Individual honour",a.name,listOf(a.playerId),event=a.compId))
    }
    "Historical database" -> clubs.filter { include(it.id) }.mapNotNull { team ->
        val s=team.history.firstOrNull { it.season==year } ?: return@mapNotNull null
        val league=events.firstOrNull { it.leagueId>=0 && it.leagueId==s.leagueId }
        Entry("Season $year","${s.w}–${s.l} · Elo ${s.elo.toInt()} · place ${s.position.takeIf { it>0 } ?: "—"}",
            s.roster.filter { it>=0 },listOf(team.id),league?.id ?: -1)
    }
    "Where are they now?" -> {
        val past=clubs.filter { if(club<0) w.isUserTeam(it.id) else include(it.id) }.flatMap { it.history }
            .filter { it.season==year }.flatMap { it.roster.toList() }.distinct()
        val staff=w.staff.filter { it.playerId>=0 }.associateBy { it.playerId }
        past.mapNotNull { id ->
            val p=w.players.getOrNull(id) ?: return@mapNotNull null
            val s=staff[id]
            Entry(if(s!=null) Staffing.label(s) else if(p.retired) p.path?.chapter?.takeIf { it.isNotEmpty() } ?: "Retired" else if(p.teamId<0) "Free agent" else "Playing",
                "${counted(p.stats.totalGames(),"game")} · ${counted(Milestones.titles(w,p),"title")}",listOf(id),listOf(s?.teamId ?: p.teamId),staff=s?.id ?: -1)
        }
    }
    "Dream teams" -> {
        val groups=linkedMapOf<String,MutableMap<String,Pair<Int,Double>>>()
        val leagues=mutableMapOf<String,Int>()
        val orgs=mutableMapOf<String,Int>()
        val people=w.players.filter { it.titleId==title && it.stats.totalGames()>=30 }
        for(p in people) {
            val teams=mutableSetOf<Int>()
            p.stats.forEachHead { _,id,team,gp -> if(id==title && gp>0 && team>=0) teams.add(team) }
            if(club>=0 && club !in teams) continue
            val score=Legacy.of(w,p).total
            fun add(group:String) {
                val row=groups.getOrPut(group){ mutableMapOf() }
                if(score>(row[p.mainRole]?.second ?: -1.0)) row[p.mainRole]=p.id to score
            }
            add("All-time");add("Country · ${p.nat}")
            for(id in teams) {
                val tm=w.teams[id]
                if(tm.orgId>=0 && tm.nationalOf.isEmpty()) {
                    val key="Organisation · ${tm.orgId}"
                    orgs[key]=id;add(key)
                }
                if(tm.leagueId>=0) {
                    val key="League · ${tm.leagueId}"
                    leagues[key]=tm.leagueId;add(key)
                }
            }
        }
        val links=w.comps.filter { it.titleId==title && it.leagueId>=0 }.associate { it.leagueId to it.id }
        groups.map { (label,slots) ->
            val roles=t.lineup.filter { it in slots }
            Entry(if(label in orgs || label in leagues) label.substringBefore(" ·") else label,
                roles.joinToString(" · ") { t.role(it).short },roles.map { slots.getValue(it).first },
                listOfNotNull(orgs[label]),leagues[label]?.let { links[it] } ?: -1)
        }
    }
    "Second careers" -> w.staff.filter { it.titleId==title && it.playerId>=0 && include(it.teamId) }.map {
        Entry(Staffing.label(it), "Staff ability ${it.quality.roundToInt()} · ${ClubProjects.schools[ClubProjects.school(it)]}",
            listOf(it.playerId),listOf(it.teamId),staff=it.id)
    }
    "Manager legacy" -> ManagerHistory.legacy(w,title)
    else -> international(topic)
}
