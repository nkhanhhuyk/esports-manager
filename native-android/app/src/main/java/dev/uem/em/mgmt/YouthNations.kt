package dev.uem.em.mgmt

import dev.uem.em.core.Dates
import dev.uem.em.core.Rng
import dev.uem.em.model.*
import dev.uem.em.sim.Ratings
import dev.uem.em.titles.Catalogue
import kotlinx.serialization.Serializable
import kotlinx.serialization.protobuf.ProtoPacked

/** A junior event has no senior caps, club contracts, box scores or senior trophies. */
@Serializable
class YouthCup(val season: Int,val title: String,val age: Int,val countries: List<String>,
    @ProtoPacked val squads: IntArray, @ProtoPacked val wins: IntArray, @ProtoPacked val results: IntArray) {
    fun players(i: Int): List<Int> {
        val size=squads.size/countries.size
        return squads.slice(i*size until (i+1)*size)
    }
    fun order()=countries.indices.sortedWith(compareByDescending<Int> { wins[it] }.thenBy { it })
}

object YouthNations {
    private class Squad(val country: String,val players: List<Int>,val rating: Double)

    /** The strongest eight complete squads in each age group play a single round robin. */
    fun play(w: World): List<YouthCup> {
        val cups=ArrayList<YouthCup>()
        val eligible=w.players.filter { !it.retired && it.injuryUntil <= w.day &&
            Dates.ageAt(it.birth,w.day) in 15..20 && it.titleId in w.titles }.groupBy { it.titleId }
        for ((title,pool) in eligible) {
            val t=Catalogue.get(title)
            val countries=pool.groupBy { it.nat }
            for (age in listOf(18,21)) {
                val sides=ArrayList<Squad>()
                for ((cc,local) in countries) {
                    val field=local.filter { Dates.ageAt(it.birth,w.day)<age }
                    if (field.size<t.teamSize) continue
                    val ids=ArrayList<Int>()
                    var total=0.0
                    val slots=t.lineupRoles.sortedBy { r -> field.count { r.id in it.roles } }
                    for (r in slots) {
                        val p=field.filter { it.id !in ids && (r.id in it.roles || r.id=="flex") }
                            .maxByOrNull { Ratings.effectiveness(it,t,r) } ?: break
                        ids.add(p.id)
                        total+=Ratings.effectiveness(p,t,r)
                    }
                    if (ids.size==t.teamSize) sides.add(Squad(cc,ids,total/t.teamSize))
                }
                val entrants=sides.sortedByDescending { it.rating }.take(8)
                val n=entrants.size
                if (n<2) continue
                val rng=Rng.derive(w.seed,"junior-cup",w.season,title,age)
                val wins=IntArray(n)
                val results=IntArray(n*n)
                for (a in entrants.indices) for (b in a+1 until n) {
                    val chance=1.0/(1+kotlin.math.exp((entrants[b].rating-entrants[a].rating)/6))
                    while (results[a*n+b]<2 && results[b*n+a]<2) {
                        if (rng.chance(chance)) results[a*n+b]++ else results[b*n+a]++
                    }
                    wins[if (results[a*n+b]==2) a else b]++
                }
                cups.add(YouthCup(w.season,title,age,entrants.map { it.country },
                    entrants.flatMap { it.players }.toIntArray(),wins,results))
            }
        }
        return cups
    }

    fun publish(w: World,cups: List<YouthCup>) {
        for (cup in cups) {
            if (w.youthCups.any { it.season==cup.season && it.title==cup.title && it.age==cup.age }) continue
            w.youthCups.add(cup)
            val winner=cup.order().first()
            for (i in cup.countries.indices) for (id in cup.players(i)) {
                val p=w.players[id]
                // Short national development programme for selected players.
                p.profTitle[cup.title]=minOf(100.0,(p.profTitle[cup.title] ?: 0.0)+.5)
                p.attrVersion++
                p.ca=Ratings.computeCA(p,Catalogue.get(cup.title))
                p.pa=maxOf(p.pa,p.ca)
            }
            w.news.add(News(w.day,"U${cup.age} international champions",
                "${cup.countries[winner]} took first place in ${Catalogue.get(cup.title).short}. See Club projects for the squads and results."))
        }
    }
}
