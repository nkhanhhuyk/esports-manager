package dev.uem.em.mgmt

import dev.uem.em.comp.Stages
import dev.uem.em.core.Dates
import dev.uem.em.core.counted
import dev.uem.em.core.formatMoney
import dev.uem.em.game.BoxStore
import dev.uem.em.model.*
import dev.uem.em.titles.Catalogue
import kotlin.math.*

/** Only one visible topic is computed, under GameVm.readReport. No saved duplicate history. */
class CareerBook(val w: World, val title: String, val year: Int, val club: Int = -1) {
    data class Entry(val label: String, val text: String, val players: List<Int> = emptyList(),
        val teams: List<Int> = emptyList(), val event: Int = -1, val fixture: Int = -1,
        val trend: List<Double> = emptyList(), val staff: Int = -1,
        /** The parts of an entry that opens and closes: the players of an academy class. */
        val rows: List<Entry> = emptyList())
    val t = Catalogue.get(title)
    val clubs by lazy { w.teams.filter { it.titleId == title && it.kind.isEmpty() && it.nationalOf.isEmpty() } }
    val competitions by lazy { w.comps.filter { it.titleId == title && it.season == year } }
    val events by lazy { competitions.filter { Milestones.counts(it) } }
    fun include(team: Int) = club < 0 || team == club
    fun entries(topic: String, scenario: Int = 0): List<Entry> = when(topic) {
        "Club legends" -> legends()
        "Trophy cabinet" -> cabinet()
        "Greatest matches" -> greatest()
        "Compare eras" -> emptyList()
        "Record watch" -> records()
        "Generations" -> eras()
        "Esports museum" -> museum()
        "Career challenges" -> challenges()
        "Manager hall" -> ManagerRecord.hall(w,title,year,club)
        "Manager reputation" -> w.managerStanding.toSortedMap().map { (key,value) -> Entry(key,"$value / 100") }
        "Academy classes" -> classes()
        "Qualification" -> qualification(scenario)
        "Transfer grades" -> grades()
        "Roster eras" -> rosters()
        "Career turns" -> turns()
        "Club projects" -> clubs.filter { it.active && include(it.id) }.mapNotNull { team ->
            ClubProjects.head(w,team)?.let { s ->
                val k=ClubProjects.school(s)
                Entry(ClubProjects.schools[k],listOf("Reads draft tactics","Improves draft preparation","Develops players","Improves morale care")[k],
                    listOfNotNull(s.playerId.takeIf { it>=0 }), listOf(team.id),staff=s.id)
            }
        }
        "Succession" -> succession()
        "Game analysis" -> tactics()
        else -> archive(topic)
    }

    fun classes(): List<Entry> {
        val groups = mutableMapOf<Int,MutableList<Player>>()
        for (p in w.players) {
            if (p.titleId != title) continue
            val seen = mutableSetOf<Int>()
            for (e in p.career) {
                val a = w.teams.getOrNull(e.teamId) ?: continue
                if (a.parentId < 0 || e.type == "trial" || !seen.add(a.id) || e.season != year) continue
                if (include(a.parentId) || include(a.id)) groups.getOrPut(a.id){ mutableListOf() }.add(p)
            }
        }
        val fees = w.transfers.asSequence().filter { it.season >= year && it.fee > 0 }
            .groupBy { it.playerId }
        fun sales(a: Team,p: Player) = fees[p.id].orEmpty().filter { it.fromTeam == a.id || it.fromTeam == a.parentId }.sumOf { it.fee }
        fun senior(p: Player) = p.stats.any { s -> s.season >= year && s.gp > 0 && w.teams.getOrNull(s.teamId)?.let {
            it.parentId < 0 && it.kind.isEmpty() && it.nationalOf.isEmpty() } == true }
        val result = mutableListOf<Entry>()
        val ranked = groups.mapValues { (_,ps) -> ps.count { senior(it) } }.entries.sortedByDescending { it.value }
        for ((i, item) in ranked.withIndex()) {
            val a = w.teams[item.key]
            val ps = groups.getValue(item.key)
            val rows = mutableListOf<Entry>(); val received = ps.sumOf { sales(a,it) }
            for (p in ps.sortedByDescending { it.ca }) {
                val initial = p.career.firstOrNull { it.teamId==a.id && it.season==year }?.intakePotential ?: 0
                val pa = Yearly.rows(p).firstOrNull { it.season == year }?.pa
                val national = p.stats.filter { it.season >= year && w.teams.getOrNull(it.teamId)?.nationalOf?.isNotEmpty() == true }.sumOf { it.gp }
                val status = when { p.retired -> "Retired"; p.loanFrom >= 0 -> "On loan"; p.teamId < 0 -> "Free agent"; senior(p) -> "Senior games"; else -> "Developing" }
                val moves = p.career.filter { it.season >= year && it.type in listOf("promoted","loan","transferred","released","called up") }
                fun shown(v: Int) = dev.uem.em.sim.Scale.text(v.toDouble())
                rows.add(Entry(status, listOfNotNull(initial.takeIf { it > 0 }?.let { "potential ${shown(it)} at intake" }, pa?.let { "${shown(it)} at the end of the year" }, "ability ${dev.uem.em.sim.Scale.text(p.ca)} now",
                    national.takeIf { it > 0 }?.let { counted(it, "national game") }, Milestones.titles(w, p).takeIf { it > 0 }?.let { counted(it, "career title") }, sales(a, p).takeIf { it > 0 }?.let { "fees ${formatMoney(it)}" }).joinToString(" · ") +
                    moves.joinToString("") { " · ${it.season} ${it.type}" }, listOf(p.id), listOf(p.teamId)))
            }
            result.add(Entry("#${i+1} · Intake $year","${item.value} of ${ps.size} played senior games" + (if (received > 0) " · fees received ${formatMoney(received)}" else ""),teams=listOf(a.id),rows=rows))
        }
        return result
    }

    fun grades(): List<Entry> {
        val deals = w.transfers.filter { it.season == year && it.kind in listOf("transfer","signed","trade","pre-contract") &&
            it.toTeam >= 0 && w.teams[it.toTeam].titleId == title && (club < 0 || club == it.toTeam || club == it.fromTeam) }
        val byRole = mutableMapOf<String,DoubleArray>()
        for (p in w.players) if (p.titleId == title) for (s in p.stats) if (s.season in year..year+1 && s.titleId == title) {
            val a = byRole.getOrPut(p.mainRole){DoubleArray(2)}
            a[0]+=s.ratingSum
            a[1]+=s.gp.toDouble()
        }
        val incoming = w.transfers.filter { it.season in year..year+1 && it.toTeam>=0 && it.kind in listOf("transfer","signed","pre-contract","trade") }.groupBy { it.toTeam }
        return deals.map { d ->
            val p = w.players[d.playerId]
            val after = p.stats.filter { it.teamId == d.toTeam && it.season in year..year+1 && it.titleId == title }
            val before = p.stats.filter { it.season == year-1 && it.titleId == title }
            val gp = after.sumOf { it.gp }
            val avg = after.sumOf { it.ratingSum } / max(1,gp)
            val base = byRole[p.mainRole]?.let { it[0]/max(1.0,it[1]) } ?: 1.0
            val cost = p.contracts.firstOrNull { it.teamId == d.toTeam && it.day == d.day }
            val value = Economy.marketValue(w,p)
            val trophies = w.teams[d.toTeam].trophies.count { tr -> tr.season in year..year+1 && w.comps.getOrNull(tr.compId)?.let { c ->
                Milestones.counts(c) && c.pstats[p.id]?.let { it.teamId==d.toTeam && it.gp>0 } == true } == true }
            val score = (avg-base)*100 + min(15,gp/4) + min(10,5*trophies) + ((value-d.fee)/max(1.0,value+d.fee))*8
            val grade = when { gp<5 -> "Pending"; score>=26 -> "S+"; score>=20 -> "S"; score>=14 -> "A"; score>=8 -> "B"; score>=0 -> "C"; score>=-8 -> "D"; else -> "F" }
            val replace = incoming[d.fromTeam]?.firstOrNull { it.day>=d.day && it.playerId != p.id && w.players[it.playerId].mainRole == p.mainRole }
            val previous = if (before.sumOf { it.gp }>0) "%.2f".format(before.sumOf { it.ratingSum }/before.sumOf { it.gp }) else "—"
            val tag = when { gp<5 -> "Provisional"; d.fee==0.0 && score>=14 -> "Free signing"; value>1.5*d.fee && score>=14 -> "Bargain"; d.fee>value && score<0 -> "Underperforming"; else -> "Review" }
            val detail = "$tag · Fee ${formatMoney(d.fee)} · annual wage ${cost?.let { formatMoney(it.salary) } ?: "—"} · value now ${formatMoney(value)}\n${counted(gp,"game")} · rating $previous → ${if(gp>0) "%.2f".format(avg) else "—"} · role %.2f · ${counted(trophies,"title")}".format(base)
            val replacement = replace?.let { r ->
                val stats = w.players[r.playerId].stats.filter { it.teamId==r.toTeam && it.season in year..year+1 }
                val games = stats.sumOf { it.gp }
                "\nNext same-role signing below · ${counted(games,"game")} · " + if(games>0) "%.2f".format(stats.sumOf { it.ratingSum }/games) else "—"
            }.orEmpty()
            (if (gp<5) -1000.0 else score) to Entry("$grade · ${Dates.short(d.day)}",detail+replacement,listOfNotNull(p.id,replace?.playerId),listOf(d.fromTeam,d.toTeam))
        }.sortedByDescending { it.first }.map { it.second }
    }

    fun turns(): List<Entry> = w.players.asSequence().filter { it.titleId==title && (club<0 || it.stats.any { s -> s.teamId==club && s.season==year }) }.mapNotNull { p ->
        val seasons = p.stats.filter { it.titleId==title && it.season<=year }.groupBy { it.season }
            .filterValues { it.sumOf { s -> s.gp } >= 10 }.mapValues { (_,rows) -> rows.sumOf { it.ratingSum }/rows.sumOf { it.gp } }.toSortedMap()
        val current = seasons[year] ?: return@mapNotNull null
        val prev = seasons[year-1] ?: return@mapNotNull null
        val peak = seasons.maxBy { it.value }
        val shift = current-prev
        if (abs(shift)<.03) return@mapNotNull null
        val age = Dates.ageAt(p.birth,Dates.day(year,12,31))
        val label = when {
            shift<0 -> "Decline"
            (seasons[year-2] ?: 0.0) > prev+.03 -> "Comeback"
            age>=25 && peak.key==year -> "Late peak"
            p.career.any { it.season==year && it.type=="transferred" } -> "New club bounce"
            else -> "Breakthrough"
        }
        shift to Entry(label,"%+.2f rating · peak %.2f in %d".format(shift,peak.value,peak.key),listOf(p.id),trend=seasons.values.toList())
    }.sortedByDescending { it.first }.map { it.second }.toList()

    fun rosters(): List<Entry> {
        class Record(val team: Int,val ids: List<Int>) {
            var games=0; var wins=0; var first=Int.MAX_VALUE; var last=Int.MIN_VALUE
            val cups=mutableSetOf<Int>()
            val worlds=mutableSetOf<Int>()
        }
        val records=mutableMapOf<Pair<Int,List<Int>>,Record>()
        val prior=mutableMapOf<Int,Record>()
        val lengths=mutableMapOf<Record,Int>()
        val current=mutableMapOf<Int,Int>()
        val schedule=w.fixtures.filter { it.done && it.titleId==title && (include(it.a)||include(it.b)) && w.comps[it.compId].season<=year }
            .sortedBy { it.day }
        for (f in schedule) {
            val c=w.comps[f.compId]
            val games=BoxStore.get(w,f.id)?.games
            if(games.isNullOrEmpty()){ prior.remove(f.a);prior.remove(f.b);continue }
            for (side in 0..1) {
                val team=if(side==0) f.a else f.b
                if (!include(team)) continue
                for (g in games) {
                    val ids=g.lines.filter { it.team==side && it.playerId>=0 }.map { it.playerId }.distinct().sorted()
                    if (ids.size!=t.teamSize) { prior.remove(team); continue }
                    val r=records.getOrPut(team to ids) { Record(team,ids) }
                    current[team]=if(prior.put(team,r)===r) (current[team] ?: 0)+1 else 1
                    lengths[r]=maxOf(lengths[r] ?: 0,current.getValue(team))
                    r.games++
                    if (g.winner==side) r.wins++
                    r.first=min(r.first,f.day);r.last=max(r.last,f.day)
                    if (Milestones.counts(c) && c.placements.firstOrNull()==team &&
                        c.stages.lastOrNull()?.fixtureIds?.lastOrNull()==f.id && g===games.last() && f.winner==team) {
                        r.cups.add(c.id)
                        if (c.tier==CompTier.WORLDS) r.worlds.add(c.id)
                    }
                }
            }
        }
        return records.values.sortedWith(compareByDescending<Record>{it.worlds.size}.thenByDescending { it.cups.size }.thenByDescending { it.wins }).map {
            val name = when { it.worlds.size>=2 -> "World dynasty"; it.cups.size>=3 -> "Title dynasty"; else -> "Lineup" }
            Entry("$name · ${Dates.format(it.first)} – ${Dates.format(it.last)}",
                "${counted(it.games,"game")} · longest unchanged run ${lengths[it]} · %.1f%% won · ${counted(it.cups.size,"closing lineup")} · ${it.worlds.size} Worlds".format(100.0*it.wins/it.games), it.ids,listOf(it.team))
        }
    }
    /** Conditional estimates, using the exact RR comparator. Only strict win bounds certify a place. */
    fun qualification(scenario: Int): List<Entry> = buildList {
        if (club>=0 && year==w.season) {
            for(path in dev.uem.em.comp.Ecosystem.road(w,w.teams[club])) {
                val c=path.comp
                if(c.tier==CompTier.INTERNATIONAL || c.tier==CompTier.WORLDS || c.promoLeague>=0)
                    add(Entry(path.status,path.detail,teams=listOf(club),event=c.id))
            }
        }
        for (c in competitions.filter { it.status==1 }) {
            val st = c.stages.getOrNull(c.current) ?: continue
            if (st.type!=StageType.RR && st.type!=StageType.DRR) continue
            if (club>=0 && st.standings.none { it.teamId==club }) continue
            val fs = st.fixtureIds.map { w.fixtures[it] }.filter { !it.done && it.a>=0 && it.b>=0 }.sortedBy { it.day }
            val cut = st.advance.takeIf { it>0 } ?: continue
            val next = fs.firstOrNull { include(it.a)||include(it.b) }
            val focus = if (club>=0) club else next?.a
            if(next!=null) add(Entry("Next series · first team is home","Top $cut advance · ties use game difference, games won, losses, Elo and team ID.",teams=listOf(next.a,next.b),event=c.id,fixture=next.id))
            val rng=java.util.Random(c.id.toLong()*31+w.day)
            val count=mutableMapOf<Int,Int>()
            val slots=mutableMapOf<Int,Int>()
            repeat(240) {
                val sim=st.standings.associate { it.teamId to Standing(it.teamId,it.w,it.l,it.gw,it.gl) }
                for (f in fs) {
                    val a=sim[f.a] ?: continue
                    val b=sim[f.b] ?: continue
                    val need=f.bestOf/2+1
                    var x=0;var y=0
                    val chance=1/(1+10.0.pow((w.teams[f.b].elo-w.teams[f.a].elo)/400))
                    while(x<need && y<need) if (rng.nextDouble()<chance) x++ else y++
                    if(f===next && scenario!=0) {
                        x=if((focus==f.a)==(scenario==1)) need else 0
                        y=if(x==0) need else 0
                    }
                    if(x>y){ a.w++; b.l++ } else { b.w++; a.l++ }
                    a.gw+=x; a.gl+=y; b.gw+=y; b.gl+=x
                }
                Stages.sortStandings(w,sim.values.toList()).forEachIndexed { i,r ->
                    slots[r.teamId]=(slots[r.teamId] ?: 0)+i+1
                    if(i<cut) count[r.teamId]=(count[r.teamId] ?: 0)+1
                }
            }
            val maxWins=st.standings.associate { row -> row.teamId to row.w+fs.count { it.a==row.teamId || it.b==row.teamId } }
            for ((i,r) in Stages.sortStandings(w,st.standings).withIndex()) {
                val status=when {
                    maxWins.count { it.key!=r.teamId && it.value>=r.w }<cut -> "Clinched"
                    st.standings.count { it.w>maxWins.getValue(r.teamId) }>=cut -> "Eliminated"
                    else -> "In contention"
                }
                add(Entry("#${i+1} · $status","${r.w}–${r.l} · ${r.gw}–${r.gl} games · %.1f%% advance · mean place %.1f".format((count[r.teamId] ?: 0)/2.4,slots.getValue(r.teamId)/240.0),teams=listOf(r.teamId),event=c.id))
            }
        }
    }
}
