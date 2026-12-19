package dev.uem.em.mgmt

import dev.uem.em.comp.Prizes
import dev.uem.em.core.Rng
import dev.uem.em.data.GameData
import dev.uem.em.model.*

/** National interest relative to the game's current global audience. 1 = launch level. */
object Audience {
    fun index(w:World, title:String, country:String):Double =
        (Prizes.pop(w,title)*(w.gamePop["$title:$country"] ?: 1.0)).coerceIn(.65,1.55)

    fun team(w:World,t:Team) = index(w,t.titleId,t.country.ifEmpty { w.orgs.getOrNull(t.orgId)?.country.orEmpty() })

    fun rollover(w:World) {
        val interest=HashMap<String,Double>()
        for(c in w.comps) {
            if (c.season!=w.season || !c.done || c.defKey.endsWith(":playin")) continue
            val major=c.tier==CompTier.WORLDS || c.tier==CompTier.INTERNATIONAL
            if (!major && c.tier!=CompTier.LEAGUE) continue
            fun boost(cc:String,amount:Double) {
                val key="${c.titleId}:$cc"
                interest[key]=((interest[key] ?: 0.0)+amount).coerceAtMost(.07)
            }
            if (major && c.host.isNotBlank()) boost(c.host.substringAfterLast(", "),.016)
            for ((place,id) in c.placements.take(if (major) 4 else 1).withIndex()) {
                val t=w.teams.getOrNull(id) ?: continue
                val country=t.nationalOf.ifEmpty { t.country.ifEmpty { w.orgs.getOrNull(t.orgId)?.country.orEmpty() } }
                boost(country,if (major) .045/(place+1) else .006)
            }
        }
        for(title in w.titles) for (cc in GameData.countries.keys) {
            val key="$title:$cc"
            val old=w.gamePop[key] ?: 1.0
            val swing=Rng.derive(w.seed,"audience",w.season,key).normal(-.008,.04)
            w.gamePop[key]=(old+.15*(1-old)+swing+(interest[key] ?: 0.0)).coerceIn(.70,1.4)
        }
    }
}
