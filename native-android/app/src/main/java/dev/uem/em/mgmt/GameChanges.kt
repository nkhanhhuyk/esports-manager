package dev.uem.em.mgmt

import dev.uem.em.core.Dates
import dev.uem.em.model.*
import dev.uem.em.sim.Ratings
import dev.uem.em.titles.Catalogue
import kotlinx.serialization.Serializable

/** Keep title-specific skills separate so they cannot inflate the new game's ratings. */
@Serializable
class GameChange(val day: Int, val from: String, val roles: List<String>, val role: String,
    val characters: Map<String,Double>, val maps: Map<String,Double>, val weapons: Map<String,Double>,
    val previousMmr: Double)

object GameChanges {
    /**
     * The game a player's real-life records are kept under (photo, career, honours, past rosters): the one they came
     * from once they have changed games, else the one they play.
     */
    fun home(p: Player): String = p.path?.gameChange?.from ?: p.titleId

    /** One unsigned player per destination per winter, before clubs fill their rosters. */
    fun winter(w: World) {
        if (Market.frozen(w) || w.titles.size < 2) return
        val reserved = HashSet<Int>()
        for (o in w.offers) if (BidRace.active(o)) reserved.add(o.playerId)
        for (plan in w.devPlans) if (plan.trialTeam >= 0 && plan.trialUntil >= w.day) reserved.add(plan.playerId)
        for (team in w.teams) reserved.addAll(team.roster)
        val candidates = w.players.filter { p ->
            p.teamId < 0 && !p.retired && p.path?.gameChange == null && (p.path?.returnSeason ?: 0) == 0 &&
                p.loanFrom < 0 && p.preContractTeam < 0 && p.callUpFrom < 0 && p.injuryUntil <= w.day &&
                p.lockUntil <= w.day && p.id !in reserved && p.enrolled.isEmpty() &&
                p.ca >= 45 && Dates.ageAt(p.birth,w.day) in 18..26 && p.pers.getOrElse(1){50} >= 50 &&
                p.stats.none { it.season == w.season && it.gp > 0 }
        }
        for (id in w.titles) {
            val t = Catalogue.get(id)
            if (w.teams.none { it.active && it.titleId == id && it.nationalOf.isEmpty() }) continue
            val p = candidates.asSequence().filter {
                it.path?.gameChange == null && it.titleId != id && Catalogue.get(it.titleId).engine == t.engine &&
                    Ratings.inputProf(it,t) >= 55
            }.maxByOrNull { it.ca + Ratings.inputProf(it,t)*.2 + it.pers.getOrElse(1){50}*.1 } ?: continue
            val old = Catalogue.get(p.titleId)
            val role = t.lineupRoles.maxBy { r ->
                val b = Ratings.base(p,t,r)
                b.c + b.s + (if (r.id == p.mainRole) 6 else 0)
            }
            val state = p.path ?: PlayerPath().also { p.path = it }
            state.gameChange = GameChange(w.day,old.id,p.roles,role.id,p.profChar,p.profMap,p.profWeapon,p.soloMmr)
            CareerChoices.stop(p)
            p.titleId = id
            p.roles = listOf(role.id)
            val familiarity = ((p.profTitle[old.id] ?: p.ca)*.6).coerceIn(30.0,55.0)
            p.profTitle[id] = maxOf(p.profTitle[id] ?: 0.0, familiarity)
            val key = "$id:${role.id}"
            p.profRole[key] = maxOf(p.profRole[key] ?: 0.0, familiarity)
            p.profChar = StrDoubleMap()
            p.profMap = StrDoubleMap()
            p.profWeapon = StrDoubleMap()
            for (hero in t.characters.asSequence().filter { it.fits(role) }.sortedBy { it.difficulty }.take(3))
                p.profChar[hero.id] = familiarity * .8
            for (weapon in role.weapons ?: t.weaponClasses) p.profWeapon[weapon] = familiarity
            p.attrVersion++
            p.prefCache = null
            p.ratingCache = null
            p.ca = Ratings.computeCA(p,t)
            p.pa = maxOf(p.pa,p.ca)
            p.soloMmr = 2000.0
            p.soloPeak = p.soloMmr
            w.news.add(News(w.day,"A new game","They are moving from ${old.name} to ${t.name} as ${dev.uem.em.core.aOrAn(role.who)}. They are available to sign.",milestonePlayer=p.id))
        }
    }
}
