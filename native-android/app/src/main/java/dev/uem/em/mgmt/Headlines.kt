package dev.uem.em.mgmt

import dev.uem.em.core.Dates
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
                    append("$wins wins, ${games.size-wins} losses. Last result ")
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
        fun publish(id:String, day:Int, heading:String, copy:String, clubs:List<Int>, players:List<Int> = emptyList(), tone:String="news") {
            val club = w.teams.getOrNull(clubs.firstOrNull() ?: -1) ?: return
            if (title != null && club.titleId != title || teams.isNotEmpty() && clubs.none { it in teams }) return
            for (network in listOf(Social.AGORA,Social.CHIRP)) {
                out.add(Social.Post("story-$id",network,day,day*10.0+8,Social.Author("Esports Wire","esportswire","press"),
                    heading,copy,tone,club.titleId,clubs,players,20,4,IntArray(6),emptyList(),place="Around the league"))
            }
        }
        for (n in w.news.asReversed()) {
            if (n.day < since) break
            if (n.title == WEEK) publish("week-${n.day}-${n.teamIds.firstOrNull()}",n.day,n.title,n.body,n.teamIds)
        }

        // The window closes at the end of 12 January or 20 June. Keep confirmed deals after it shuts.
        if (!Market.frozen(w)) {
            val close = BidRace.closes(w.day)
            if (Market.inWindow(w) && close-w.day in 0..1) {
                val offers = w.offers.filter { BidRace.active(it) && it.kind in listOf("bid","race") &&
                    w.players.getOrNull(it.playerId)?.teamId == it.toTeam && it.fromTeam in w.teams.indices &&
                    it.toTeam in w.teams.indices && (title == null || w.teams[it.toTeam].titleId == title) &&
                    (teams.isEmpty() || it.toTeam in teams || it.fromTeam in teams) }
                if (offers.isEmpty()) {
                    val focus = teams.ifEmpty { (w.orgs.getOrNull(w.userOrg)?.teams.orEmpty() + w.followed).toSet() }
                    val clubs = focus.mapNotNull { w.teams.getOrNull(it) }.ifEmpty { w.teams.filter { it.active && it.parentId < 0 } }
                    for (club in clubs.distinctBy { it.titleId }) {
                        publish("window-${club.id}",w.day,if (close==w.day) "Deadline day" else "Deadline tomorrow",
                            "The window closes on ${Dates.short(close)}. No public bids to report.",listOf(club.id),tone="deadline")
                    }
                }
                for (o in offers.sortedByDescending { it.fee }.take(8)) {
                    val stage = if (o.status == "accepted") "Fee agreed. Personal terms still to settle." else "Bid pending."
                    publish("bid-${o.id}",w.day,if (close==w.day) "Deadline day" else "Deadline tomorrow",
                        "$stage Offer · ${formatMoney(o.fee)}",listOf(o.toTeam,o.fromTeam),listOf(o.playerId),"deadline")
                }
            }
            for ((i,tr) in w.transfers.asReversed().withIndex()) {
                if (tr.day < since) break
                if (tr.toTeam < 0 || tr.fromTeam == tr.toTeam || tr.kind in listOf("release","retire")) continue
                if (tr.day != BidRace.closes(tr.day)) continue
                val clubs = listOf(tr.toTeam,tr.fromTeam).filter { it in w.teams.indices }
                publish("deal-${w.transfers.lastIndex-i}",tr.day,"Deadline day · Confirmed",
                    if (tr.fee > 0) "Deal completed for ${formatMoney(tr.fee)}." else "Move completed with no fee.",
                    clubs,listOf(tr.playerId),"deadline")
            }
        }
        return out
    }
}
