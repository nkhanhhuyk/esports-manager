package dev.uem.em.mgmt

import dev.uem.em.core.counted
import dev.uem.em.game.BoxStore
import dev.uem.em.mgmt.CareerBook.Entry
import dev.uem.em.model.*
import dev.uem.em.sim.*
import dev.uem.em.titles.RoleMeta
import kotlin.math.hypot

/** One season, streamed by page. Never keep a replay in the returned rows. */
internal class TitleReview(private val book:CareerBook) {
    val t=book.t
    private class Rate {
        var n=0
        var wins=0
        fun count(win:Boolean) { n++; if(win) wins++ }
        fun summary()=if(n==0) "—" else "$wins/$n (%.0f%%)".format(100.0*wins/n)
    }
    private class Side {
        val rates=linkedMapOf<String,Rate>()
        fun record(metric:String,ok:Boolean) { rates.getOrPut(metric){Rate()}.count(ok) }
        var games=0
        var replays=0
        var rotations=0
        var samples=0
        var pressure=0
        var positions=0
        var deficit=0
        val comps=mutableMapOf<String,Rate>()
    }
    private class Person {
        var games=0
        var kills=0
        var deaths=0
        var assists=0
        var rounds=0
        var damage=0
        var kast=0
        var first=0
        var lost=0
        var clutch=0
        var rating=0.0
        val trades=Rate()
        val picks=mutableMapOf<String,Rate>()
        val maps=mutableMapOf<String,Rate>()
    }
    private val teams=mutableMapOf<Int,Side>()
    private val players=mutableMapOf<Int,Person>()
    private val duos=mutableMapOf<Pair<Int,Int>,Rate>()

    fun add(g:GameRecord,a:Int,b:Int) {
        val events=g.replay?.let { ReplayCodec.events(it,t,book.w) }.orEmpty()
        for (side in 0..1) {
            val team=if(side==0) a else b
            if(!book.include(team)) continue
            val lines=g.lines.filter { it.team==side && it.playerId>=0 }
            if(lines.isEmpty()) continue
            val s=teams.getOrPut(team){ Side() }
            val won=side==g.winner
            s.games++
            if(g.replay!=null) s.replays++
            for(l in lines) {
                val p=players.getOrPut(l.playerId){ Person() }
                p.games++
                p.rating+=l.rating
                if(l.charId.isNotEmpty()) p.picks.getOrPut(l.charId){Rate()}.count(won)
                if(!t.isMoba) {
                    fun stat(k:String)=l.s.getOrNull(t.statIndex[k] ?: -1)?.toInt() ?: 0
                    p.rounds+=g.score.sum()
                    p.kills+=stat("k");p.deaths+=stat("d");p.assists+=stat("a")
                    p.first+=stat("fk");p.lost+=stat("fd");p.clutch+=stat("clutch")
                    p.damage+=stat("dmg");p.kast+=stat("kast")
                    if(g.mapId.isNotEmpty()) p.maps.getOrPut(g.mapId){Rate()}.count(won)
                }
            }
            if(!t.isMoba) {
                if(t.id=="valorant") {
                    val comp=lines.mapNotNull { t.charIndex[it.charId]?.name }.sorted()
                    if(comp.size==t.teamSize) s.comps.getOrPut(comp.joinToString(" / ")){ Rate() }.count(won)
                }
                rounds(s,side,events,g.replay?.posT?.isNotEmpty()==true)
                continue
            }
            if(t.id=="lol") {
                s.record(if(side==g.blue) "Blue wins" else "Red wins",won)
                if(g.sel.size>=2 && g.sel[0]==side) s.record(if(g.sel[1]==1)"Chose pick order · wins" else "Chose side · wins",won)
            }
            if(t.id=="wildrift" && Early.has(g)) {
                val gold=IntArray(2)
                var valid=true
                g.lines.forEachIndexed { i,l ->
                    val v=g.early[Early.HEAD+Early.PER*i]
                    if(v<0) valid=false else gold[l.team]+=v
                }
                if(valid) {
                    val gap=gold[side]-gold[1-side]
                    if(gap>0) s.record("Ahead at 5 min · wins",won)
                    if(gap<0) s.record("Behind at 5 min · comebacks",won)
                }
            }
            if(t.id=="mlbb") {
                val roam=lines.firstOrNull { RoleMeta.pos(it.roleId)==RoleMeta.SUPPORT }
                val jungle=lines.firstOrNull { RoleMeta.pos(it.roleId)==RoleMeta.JUNGLE }
                if(roam!=null && jungle!=null) duos.getOrPut(roam.playerId to jungle.playerId){Rate()}.count(won)
            }
            val r=g.replay ?: continue
            if(t.id=="lol" || t.id=="hok") lanes(s,r,lines)
            val takes=events.filter { it.kind=="obj" && it.team>=0 }
            when(t.id) {
                "mlbb" -> {
                    for(e in events) if(e.kind=="camp" && e.team==side) s.record("Enemy camps / clears",e.x==1)
                    for(e in takes) if(e.team==side && e.text.contains("Lord",true)) s.record("Lord takes · game wins",won)
                }
                "hok" -> for(e in takes) if(e.team==side) s.record("Objective → structure within 60s",events.any {
                    it.team==side && it.kind in listOf("tower","base","core") && it.t in e.t..e.t+60 })
                "wildrift" -> for(e in takes) if(e.team!=side) s.record("Objective answered within 45s",takes.any {
                    it.team==side && it.t in e.t..e.t+45 })
                "dota2" -> {
                    for(e in takes) if(e.text.contains("Roshan",true)) {
                        s.record("Roshan control",e.team==side)
                        if(e.team==side) s.record("Roshan takes · game wins",won)
                    }
                    for(e in events) if(e.team==side && e.kind=="buyback" && g.duration>=e.t+60)
                        s.record("Buybacks · alive 60s later",g.duration>=e.t+60 && events.none { it.kind=="kill" && it.b==e.a && it.t in e.t+1..e.t+60 })
                    var low=0
                    for(i in r.snapT.indices) {
                        var diff=0
                        for(l in g.lines) diff+=ReplayCodec.value(r,i,l.playerId,0)*(if(l.team==side) 1 else -1)
                        low=minOf(low,diff)
                    }
                    if(won) s.deficit=maxOf(s.deficit,-low)
                }
            }
        }
    }

    private fun rounds(s:Side,side:Int,events:List<Ev>,seconds:Boolean) {
        var attack=-1
        var pistol=false
        var convert=false
        val kills=mutableListOf<Ev>()
        for(e in events) when(e.kind) {
            "round" -> { attack=e.team; pistol=e.text.startsWith("pistol"); kills.clear() }
            "kill" -> kills.add(e)
            "roundEnd" -> {
                s.record(if(attack==side) "Attack rounds" else "Defence rounds",e.team==side)
                if(convert && !pistol) s.record("Round after pistol win",e.team==side)
                convert=pistol && e.team==side
                if(pistol) s.record("Pistol wins",e.team==side)
                if(seconds) for((i,death) in kills.withIndex()) if(death.team==1-side)
                    players[death.b]?.trades?.count((i+1 until kills.size).any { j ->
                        val k=kills[j]
                        k.team==side && k.b==death.a && k.t-death.t in 0..5
                    })
            }
        }
    }

    private fun lanes(s:Side,r:Replay,lines:List<Line>) {
        if(r.step<=0 || r.posN<=0) return
        val map=MobaMap.of(t.id)
        val count=ReplayPos.samples(r)
        if(count==0) return
        s.positions++
        val previous=mutableMapOf<Int,Int>()
        var swap=0
        var paired=0
        for(i in 0 until count step maxOf(1,5/r.step)) {
            val now=i*r.step
            if(now<60 || now>480) continue
            var top=-1
            var bot=-1
            for(l in lines) {
                val pi=r.pids.indexOf(l.playerId)
                if(pi<0) continue
                val v=ReplayPos.unit(r,i,pi)
                if(MobaEngine.unitFlags(v) and 5 != 0) continue
                val x=MobaEngine.unitX(v);val y=MobaEngine.unitY(v)
                var nearest=-1;var dist=48f
                for((li,id) in map.laneIds.withIndex()) {
                    val lane=map.lanes.getValue(id)
                    val at=lane.fractionOf(x,y)
                    if(at !in 0.12f..0.88f) continue
                    val d=hypot(x-lane.x(at),y-lane.y(at))
                    if(d<dist) { dist=d;nearest=li }
                }
                s.samples++
                if(nearest<0) continue
                s.pressure++
                val last=previous.put(pi,nearest)
                if(last!=null && last!=nearest) s.rotations++
                when(RoleMeta.pos(l.roleId)) {
                    RoleMeta.TOP -> top=nearest
                    RoleMeta.BOT -> bot=nearest
                }
            }
            if(now<=240 && top>=0 && bot>=0) {
                paired++
                if(top==2 && bot==0) swap++
            }
        }
        if(paired>=3) s.record("Early top / bot swaps",swap*2>paired)
    }

    fun rows():List<Entry> = buildList {
        for((team,s) in teams) {
            val info=s.rates.entries.joinToString("\n") { it.key+" · "+it.value.summary() }
            val extra=when(t.id) {
                "hok" -> if(s.positions==0) "" else "\n%.1f lane changes per replay · %.1f%% lane presence".format(s.rotations.toDouble()/s.positions,100.0*s.pressure/maxOf(1,s.samples))
                "dota2" -> if(s.replays>0) "\nLargest winning gold recovery · ${s.deficit}" else ""
                else -> ""
            }
            add(Entry("${counted(s.games,"game")} · ${counted(s.replays,"replay")}",info+extra,teams=listOf(team)))
            for((line,rate) in s.comps.entries.sortedByDescending { it.value.n })
                add(Entry("Agent composition · ${rate.summary()}",line,teams=listOf(team)))
        }
        for((pair,rate) in duos) add(Entry("Roamer + jungle","Game wins · ${rate.summary()}",pair.toList()))
        if(t.id=="lol" || t.id=="dota2") for((id,p) in players.entries.sortedByDescending { it.value.games }) {
            add(Entry("${counted(p.picks.size,"distinct pick")} · ${counted(p.games,"game")}",p.picks.entries.sortedByDescending { it.value.n }.joinToString("\n") {
                (t.charIndex[it.key]?.name ?: it.key)+" · "+it.value.summary()
            },listOf(id)))
        }
        if(!t.isMoba) for((id,p) in players.entries.sortedByDescending { it.value.clutch }) {
            val rounds=maxOf(1,p.rounds)
            add(Entry("${counted(p.clutch,"clutch","clutches")} · %.2f rating".format(p.rating/p.games),
                "K/D/A ${p.kills}/${p.deaths}/${p.assists} · opening ${p.first}–${p.lost}\n"+
                "ADR %.1f · KAST %.1f%% · kills/round %.2f".format(p.damage.toDouble()/rounds,100.0*p.kast/rounds,p.kills.toDouble()/rounds)+
                "\nDeaths traded in 5s · ${p.trades.summary()}\n"+p.maps.entries.joinToString(" · ") { (map,rate) ->
                    (t.maps.firstOrNull { it.id==map }?.name ?: map)+" ${rate.summary()}"
                },listOf(id)))
        }
    }
}

internal fun CareerBook.tactics():List<Entry> {
    val review=TitleReview(this)
    for(f in w.fixtures) {
        if(!f.done || f.titleId!=title || !(include(f.a)||include(f.b)) || w.comps[f.compId].season!=year) continue
        val record=BoxStore.get(w,f.id) ?: continue
        for(g in record.games) review.add(g,f.a,f.b)
    }
    return review.rows()
}
