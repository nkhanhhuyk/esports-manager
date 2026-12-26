package dev.uem.em.mgmt

import dev.uem.em.core.Dates
import dev.uem.em.core.Rng
import dev.uem.em.model.*
import dev.uem.em.sim.Lineups
import dev.uem.em.sim.Ratings
import dev.uem.em.titles.Catalogue
import kotlinx.serialization.Serializable

@Serializable
class RoleChange(val day: Int, val team: Int, val old: String, val new: String)

@Serializable
class PlayerPath(
    var trainingTeam: Int = -1,
    var target: String = "",
    var sessions: Int = 0,
    val moves: MutableList<RoleChange> = ArrayList(),
    var chapter: String = "",
    var returnSeason: Int = 0,
    var breakSeason: Int = 0,
    var gameChange: GameChange? = null,
    var breakout: Breakout? = null,
    val duels: MutableList<LadderDuel> = ArrayList(),
)

object CareerChoices {
    private fun path(p: Player) = p.path ?: PlayerPath().also { p.path = it }
    const val WEEKS = 4

    fun train(w: World, p: Player, role: String): Boolean {
        if (!w.isUserTeam(p.teamId) || !Roles.can(w, "tactics") || p.retired || p.loanFrom >= 0 || p.callUpFrom >= 0 ||
            p.id !in w.teams[p.teamId].roster || role == p.mainRole || role !in Catalogue.get(p.titleId).lineup) return false
        begin(p, role)
        return true
    }

    private fun begin(p: Player, role: String) {
        path(p).apply { target = role; trainingTeam = p.teamId; sessions = 0 }
    }

    fun stop(p: Player) {
        p.path?.apply { target = ""; trainingTeam = -1; sessions = 0 }
    }

    /** Once per new season, convert a spare at their established second position to cover a gap. */
    fun consider(w: World, team: Team) {
        if (Market.frozen(w) || team.parentId >= 0 || team.kind.isNotEmpty() || team.nationalOf.isNotEmpty() ||
            !team.active || w.isUserTeam(team.id) || team.manualLineup) return
        val roster = team.roster.map { w.players[it] }.filter { !it.retired && it.teamId == team.id }
        if (roster.any { !it.path?.target.isNullOrEmpty() }) return
        for (role in Catalogue.get(team.titleId).lineup) {
            if (roster.any { it.mainRole == role }) continue
            val spare = roster.filter { p ->
                p.loanFrom < 0 && p.callUpFrom < 0 && p.id !in team.lineup && p.roles.getOrNull(1) == role &&
                    (p.profRole["${team.titleId}:$role"] ?: 0.0) >= 55 &&
                    p.path?.moves.isNullOrEmpty() && roster.any { it !== p && it.mainRole == p.mainRole }
            }.maxByOrNull { it.ca } ?: continue
            begin(spare, role)
            return
        }
    }

    fun practice(w: World, team: Team, p: Player) {
        val plan = p.path ?: return
        val target = plan.target
        if (target.isEmpty()) return
        val t = Catalogue.get(p.titleId)
        if (plan.trainingTeam != p.teamId || p.loanFrom >= 0 || p.callUpFrom >= 0 || p.retired ||
            p.mainRole == target || target !in t.lineup || team.titleId != p.titleId) {
            stop(p)
            return
        }
        if (team.id != p.teamId || !Lineups.available(w,p)) return
        val key = "${t.id}:$target"
        val prof = p.profRole[key] ?: 0.0
        if (prof < 75) p.profRole[key] = minOf(75.0, prof + 6)
        p.attrVersion++
        plan.sessions++
        if (plan.sessions < WEEKS) return
        plan.moves.add(RoleChange(w.day,team.id,p.mainRole,target))
        p.roles = listOf(target,p.mainRole)
        stop(p)
        p.prefCache = null
        p.ratingCache = null
        p.ca = Ratings.computeCA(p,t)
        p.pa = maxOf(p.pa,p.ca)
        team.lineupSig = 0
        if (w.isUserTeam(team.id) || p.rep >= 60)
            w.news.add(News(w.day, "Position change", "They now play as ${dev.uem.em.core.aOrAn(t.role(target).who)}. Their former position stays secondary.", listOf(team.id), p.id))
    }

    fun openToRotation(w: World, p: Player) = Dates.ageAt(p.birth,w.day) >= 30 &&
        p.pers.getOrElse(3) { 50 } <= 55 && p.pers.getOrElse(1) { 50 } >= 45

    /** Only unsigned veterans decide to leave. Keep active contracts, existing retirements and staff intact. */
    fun winter(w: World, rng: Rng) {
        val staff = w.staff.asSequence().map { it.playerId }.filter { it >= 0 }.toHashSet()
        for (p in w.players) {
            val state = p.path
            if (p.retired) {
                if (state != null && state.returnSeason == w.season && p.id !in staff && p.teamId < 0) {
                    p.retiredSeason = 0
                    state.returnSeason = 0
                    state.chapter = "Returned to competition"
                    p.fatigue = 0.0
                    announce(w,p,state.chapter)
                }
                continue
            }
            if (p.teamId >= 0 || p.loanFrom >= 0 || p.preContractTeam >= 0 || p.id in staff) continue
            val age = Dates.ageAt(p.birth,w.day)
            if (age < 33) continue
            val busy = p.stats.ofSeason(w.season - 1).sumOf { it.gp } >= 20
            val chance = (.4 + (age - 33) * .07 + (if (busy) -.15 else .05) +
                (p.fatigue - 50) / 500).coerceIn(.15,1.0)
            if (!rng.chance(chance)) continue
            stop(p)
            p.retiredSeason = w.season
            val choice = path(p)
            val roll = Rng.derive(w.seed,"veteran",p.id,w.season).next()
            choice.chapter = when {
                age <= 35 && choice.breakSeason == 0 && p.stats.totalGames() > 0 && roll < .12 -> {
                    choice.breakSeason = w.season
                    choice.returnSeason = w.season + 1
                    "Taking a season off"
                }
                p.rep >= 45 && roll >= .12 && roll < .37 -> "Streaming"
                else -> "Retired"
            }
            if (choice.chapter != "Retired") announce(w,p,choice.chapter)
        }
    }

    fun announce(w: World, p: Player, label: String) {
        val last = p.career.lastOrNull { it.teamId in w.teams.indices }?.teamId ?: return
        if (w.isUserTeam(last) || p.rep >= 45) w.news.add(News(w.day,label,when(label) {
            "Streaming" -> "They are leaving competition to stream full time."
            "Taking a season off" -> "They plan to return next season."
            "Returned to competition" -> "They are ready to play again after a season away."
            "Staff" -> "They are moving into a staff role."
            else -> "They have retired from competition."
        },listOf(last),p.id))
    }
}
