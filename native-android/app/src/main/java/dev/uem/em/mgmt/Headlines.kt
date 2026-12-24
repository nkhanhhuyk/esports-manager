package dev.uem.em.mgmt

import dev.uem.em.comp.RegionalCalendar
import dev.uem.em.core.Dates
import dev.uem.em.core.counted
import dev.uem.em.core.formatMoney
import dev.uem.em.model.*

/** Reuse archived news and the existing social feed. No new save fields or simulation draws. */
internal object Headlines {
    const val WEEK = "Weekly recap"

    fun weekly(w: World): List<News> {
        val watched = (w.orgs.getOrNull(w.userOrg)?.teams.orEmpty() + w.followed).toSet()
        // The pending schedule drops played fixtures on load. Read the results on the worker.
        val recent = w.fixtures.filter { it.done && it.day in w.day-6..w.day && it.winner >= 0 }
        val moves = w.transfers.asReversed().takeWhile { it.day >= w.day-6 }
        val focus = watched.ifEmpty {
            // With no favourites, spotlight the most successful side of the week per game.
            recent.groupBy { it.titleId }.values.mapNotNull { games ->
                games.groupingBy { it.winner }.eachCount().maxByOrNull { it.value }?.key
            }.toSet()
        }
        return focus.mapNotNull { id ->
            val team = w.teams.getOrNull(id) ?: return@mapNotNull null
            if (!team.active) return@mapNotNull null
            val games = recent.filter { it.a == id || it.b == id }
            val wins = games.count { it.winner == id }
            val last = games.maxByOrNull { it.day }
            val arrivals = moves.count { it.toTeam == id && it.fromTeam != id }
            val exits = moves.count { it.fromTeam == id && it.toTeam != id }
            val next = (1..7).firstOrNull { n -> w.schedule[w.day+n].orEmpty().any { fid ->
                val f=w.fixtures[fid]
                !f.done && (f.a == id || f.b == id)
            } }
            val body = buildString {
                append("${Dates.short(w.day-6)} – ${Dates.short(w.day)} · ")
                if (last == null) append("No series played.") else {
                    append("${counted(wins,"win")}, ${counted(games.size-wins,"loss","losses")}. Last result ")
                    append(if (last.a == id) "${last.scoreA}–${last.scoreB}." else "${last.scoreB}–${last.scoreA}.")
                }
                if (arrivals+exits > 0) append(" Roster moves · $arrivals in, $exits out.")
                if (next != null) append(" Next match · ${Dates.short(w.day+next)}.")
            }
            News(w.day,WEEK,body,listOf(id))
        }
    }

    fun posts(w: World, title: String?, teams: Set<Int>): List<Social.Post> {
        val out = ArrayList<Social.Post>()
        val since = w.day - 10
        fun publish(id:String, day:Int, heading:String, copy:String, clubs:List<Int>, players:List<Int> = emptyList(), tone:String="news", forecastComp:Int=-1) {
            val club = w.teams.getOrNull(clubs.firstOrNull() ?: -1) ?: return
            if (title != null && club.titleId != title || teams.isNotEmpty() && clubs.none { it in teams }) return
            for (network in listOf(Social.AGORA,Social.CHIRP)) {
                out.add(Social.Post("story-$id",network,day,day*10.0+8,Social.Author("Esports Wire","esportswire","press"),
                    heading,copy,tone,club.titleId,clubs,players,20,4,IntArray(6),emptyList(),place="Around the league",forecastComp=forecastComp))
            }
        }
        for (n in w.news.asReversed()) {
            if (n.day < since) break
            if (n.forecastComp in w.comps.indices) {
                publish("forecast-${n.forecastComp}-${n.title}",n.day,n.title,n.body,n.teamIds,forecastComp=n.forecastComp)
            }
            if (n.title == WEEK) publish("week-${n.day}-${n.teamIds.firstOrNull()}",n.day,n.title,n.body,n.teamIds)
        }

        // The window closes on a league's own day in January and on 30 June. Keep confirmed deals after it shuts.
        if (!Market.frozen(w)) {
            fun closes(club: Int, day: Int = w.day) = w.teams.getOrNull(club)?.let { RegionalCalendar.closes(w, it, day) } ?: -1
            if (Market.inWindow(w)) {
                val offers = w.offers.filter { BidRace.active(it) && it.kind in listOf("bid","race") &&
                    w.players.getOrNull(it.playerId)?.teamId == it.toTeam && it.fromTeam in w.teams.indices &&
                    it.toTeam in w.teams.indices && closes(it.fromTeam)-w.day in 0..1 && (title == null || w.teams[it.toTeam].titleId == title) &&
                    (teams.isEmpty() || it.toTeam in teams || it.fromTeam in teams) }
                if (offers.isEmpty()) {
                    val focus = teams.ifEmpty { (w.orgs.getOrNull(w.userOrg)?.teams.orEmpty() + w.followed).toSet() }
                    val clubs = focus.mapNotNull { w.teams.getOrNull(it) }.ifEmpty { w.teams.filter { it.active && it.parentId < 0 } }
                    for (club in clubs.filter { closes(it.id)-w.day in 0..1 }.distinctBy { it.titleId }) {
                        val close = closes(club.id)
                        publish("window-${club.id}",w.day,if (close==w.day) "Deadline day" else "Deadline tomorrow",
                            "The window closes on ${Dates.short(close)}. No public bids to report.",listOf(club.id),tone="deadline")
                    }
                }
                for (o in offers.sortedByDescending { it.fee }.take(8)) {
                    val stage = if (o.status == "accepted") "Fee agreed. Personal terms still to settle." else "Bid pending."
                    publish("bid-${o.id}",w.day,if (closes(o.fromTeam)==w.day) "Deadline day" else "Deadline tomorrow",
                        "$stage Offer · ${formatMoney(o.fee)}",listOf(o.toTeam,o.fromTeam),listOf(o.playerId),"deadline")
                }
            }
            for ((i,tr) in w.transfers.asReversed().withIndex()) {
                if (tr.day < since) break
                if (tr.toTeam < 0 || tr.fromTeam == tr.toTeam || tr.kind in listOf("release","retire")) continue
                if (tr.day != closes(tr.toTeam, tr.day)) continue
                val clubs = listOf(tr.toTeam,tr.fromTeam).filter { it in w.teams.indices }
                publish("deal-${w.transfers.lastIndex-i}",tr.day,"Deadline day · Confirmed",
                    if (tr.fee > 0) "Deal completed for ${formatMoney(tr.fee)}." else "Move completed with no fee.",
                    clubs,listOf(tr.playerId),"deadline")
            }
        }
        fun former(p:Player, id:Int, before:Int) = p.career.any { it.teamId==id && it.day < before } &&
            w.teams.getOrNull(id)?.let { it.nationalOf.isEmpty() && it.kind.isEmpty() } == true
        for ((i,tr) in w.transfers.asReversed().withIndex()) {
            if (tr.day < since) break
            if (tr.toTeam < 0 || tr.fromTeam==tr.toTeam || tr.kind in listOf("release","retire","renewed")) continue
            val p=w.players.getOrNull(tr.playerId) ?: continue
            if (!former(p,tr.toTeam,tr.day)) continue
            val appearances = p.stats.filter { it.teamId==tr.toTeam && it.season < tr.season }.sumOf { it.gp }
            publish("return-${w.transfers.lastIndex-i}",tr.day,"Back at the club",
                if (appearances>0) "A familiar shirt. They played ${counted(appearances,"game")} here in earlier seasons." else "They have rejoined a former club.",
                listOf(tr.toTeam),listOf(p.id))
        }
        // Use scheduled fixtures and a current player from each side. Never infer a reunion from a stand-in game.
        val flagged=HashSet<Pair<Int,Int>>()
        for (day in w.day+1..w.day+5) for (fid in w.schedule[day].orEmpty()) {
            val f=w.fixtures[fid]
            if (f.done || title!=null && title!=f.titleId || teams.isNotEmpty() && f.a !in teams && f.b !in teams) continue
            for ((club,rival) in listOf(f.a to f.b,f.b to f.a)) {
                val squad=w.teams.getOrNull(club) ?: continue
                if (squad.kind.isNotEmpty() || squad.nationalOf.isNotEmpty()) continue
                for (pid in squad.lineup) {
                    val p=w.players.getOrNull(pid) ?: continue
                    if (p.teamId != club || p.retired || !former(p,rival,w.day+1) || !flagged.add(pid to rival)) continue
                    publish("reunion-$fid-$pid",w.day,"Facing a former club",
                        "A reunion on ${Dates.short(day)}. Will they get the better of their old team?",
                        listOf(club,rival),listOf(pid))
                }
            }
        }
        val winter=dev.uem.em.comp.Season.turn(w,w.season)
        if (winter in since..w.day) for (p in w.players) {
            if (p.retiredSeason != w.season || title != null && title != p.titleId ||
                p.path?.chapter !in listOf("Staff","Retired","Streaming")) continue
            val club = p.career.lastOrNull { it.teamId in w.teams.indices }?.teamId
                ?: p.stats.lastOrNull { it.teamId in w.teams.indices }?.teamId ?: continue
            if (teams.isNotEmpty() && club !in teams) continue
            val stats=Milestones.totals(p)
            if (stats[Milestones.GAMES]==0) continue
            val chapter = when(p.path?.chapter) {
                "Staff" -> "Their next chapter is on staff."
                "Streaming" -> "Their next chapter is streaming."
                else -> "Thank you for the memories."
            }
            publish("tribute-$winter-${p.id}",winter,"Retirement tribute",
                "In this career · ${counted(stats[Milestones.GAMES],"game")}, ${counted(stats[Milestones.WINS],"win")}, ${counted(Milestones.titles(w,p),"title")} and ${counted(p.stats.sumOf { it.mvps },"series MVP")}. $chapter",
                listOf(club),listOf(p.id))
        }
        return out
    }
}
