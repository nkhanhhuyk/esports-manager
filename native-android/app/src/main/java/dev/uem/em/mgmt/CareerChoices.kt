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

    /** What the ones who never found a club (or no new one) do next. */
    val MOVED_ON = listOf("Back to studies", "A job outside esports", "Plays for fun only")

    /**
     * How likely it is that a player without a club stops looking for one this winter. Until 30 Dec 2026 only players of 33 and older ever did: after
     * seven seasons 29,500 of a career's 41,300 players had no club, 14,000 of them no amateur club either, and every one of them trained, queued and was
     * looked at by the market every week. Most people who find no club for two or three years do something else; the good ones hold on longer.
     */
    internal fun movesOn(age: Int, years: Double, level: Double, playsSomewhere: Boolean, noticed: Boolean): Double {
        if (playsSomewhere) {
            // In an amateur or university club: they play beside work or studies, and give it up in their late twenties.
            return if (age < 26) 0.0 else (0.08 + (age - 26) * 0.07) * (if (noticed) 0.3 else 1.0)
        }
        val base = when { years < 1.0 -> return 0.0; years < 2.0 -> 0.08; years < 3.0 -> 0.25; years < 4.0 -> 0.4; else -> 0.55 }
        val byAge = when { age < 18 -> 0.0; age < 20 -> 0.25; age < 22 -> 0.6; age < 24 -> 0.9; age < 27 -> 1.05; else -> 1.3 }
        val byLevel = when { level >= 62 -> 0.25; level >= 55 -> 0.5; level >= 48 -> 0.8; else -> 1.05 }
        return (base * byAge * byLevel * (if (noticed) 0.35 else 1.0)).coerceAtMost(0.8)
    }

    /** Players without a contract who play for an amateur, community or university club. */
    private fun playing(w: World): HashSet<Int> {
        val out = HashSet<Int>()
        for (t in w.teams) if (t.active && t.kind.isNotEmpty() && t.nationalOf.isEmpty()) out.addAll(t.roster)
        for (pool in w.prospects) for (i in 0 until pool.size) if (pool.pid[i] >= 0 && pool.club[i] >= 0) out.add(pool.pid[i])
        return out
    }

    /** Players the world still looks at: on your shortlist, in a national squad of the last two years, or with a following from the ladder. */
    private fun noticed(w: World): HashSet<Int> {
        val out = HashSet<Int>()
        for (s in w.squads) if (Dates.year(s.day) >= w.season - 2) out.addAll(s.players)
        for (p in w.players) if (p.path?.breakout != null) out.add(p.id)
        return out
    }

    /** Unsigned veterans decide to leave, and so do players who found no club for years. Keep active contracts, existing retirements and staff intact. */
    fun winter(w: World, rng: Rng) {
        val staff = w.staff.asSequence().map { it.playerId }.filter { it >= 0 }.toHashSet()
        val playing by lazy { playing(w) }
        val noticed by lazy { noticed(w) }
        val yours = w.shortlist.toHashSet()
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
            if (age < 33) {
                // (Players on your shortlist keep going, so that nobody you follow disappears overnight.)
                if (age < 18 || p.id in yours) continue
                val last = p.career.lastOrNull { it.teamId >= 0 }?.day ?: p.career.firstOrNull()?.day ?: Dates.day(w.season - 4, 1, 1)
                val plays = p.id in playing
                val own = Rng.derive(w.seed, "moves-on", p.id, w.season)
                if (!own.chance(movesOn(age, (w.day - last) / 365.25, p.ca, plays, p.id in noticed))) continue
                stop(p)
                p.retiredSeason = w.season
                path(p).chapter = when {
                    p.rep >= 45 || p.path?.breakout != null -> "Streaming"
                    plays -> MOVED_ON[2]
                    age <= 22 -> MOVED_ON[0]
                    else -> MOVED_ON[if (own.chance(0.7)) 1 else 2]
                }
                if (p.path?.chapter == "Streaming") announce(w, p, "Streaming")
                continue
            }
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
