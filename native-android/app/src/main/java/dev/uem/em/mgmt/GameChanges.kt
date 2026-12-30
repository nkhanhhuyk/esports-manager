package dev.uem.em.mgmt

import dev.uem.em.core.Dates
import dev.uem.em.core.Rng
import dev.uem.em.core.aOrAn
import dev.uem.em.data.GameData
import dev.uem.em.model.*
import dev.uem.em.sim.Ratings
import dev.uem.em.titles.Catalogue
import kotlinx.serialization.Serializable

/** Keep title-specific skills separate so they cannot inflate the new game's ratings. */
@Serializable
class GameChange(val day: Int, val from: String, val roles: List<String>, val role: String,
    val characters: Map<String,Double>, val maps: Map<String,Double>, val weapons: Map<String,Double>,
    val previousMmr: Double,
    /** The day they went back to the game they came from (0: they have not), and the game they were in meanwhile. */
    var back: Int = 0, var to: String = "")

object GameChanges {
    /**
     * The game a player's real-life records are kept under (photo, career, honours, past rosters): the one they came
     * from once they have changed games, else the one they play.
     */
    fun home(p: Player): String = p.path?.gameChange?.from ?: p.titleId

    /** The game a player played on [day] (a deal or a match without a club that says which). */
    fun gameOn(p: Player, day: Int): String {
        val c = p.path?.gameChange ?: return p.titleId
        return if (day < c.day || c.back > 0 && day >= c.back) c.from else c.to.ifEmpty { p.titleId }
    }

    /** How near two games are to each other: what a player knows of the one helps in the other. */
    private fun kinship(a: String, b: String): Double {
        val pair = setOf(a, b)
        return when {
            pair == setOf("lol", "wildrift") || pair == setOf("mlbb", "hok") || pair == setOf("valorant", "cs2") -> 3.0
            pair == setOf("mlbb", "wildrift") || pair == setOf("hok", "wildrift") -> 2.2
            pair == setOf("lol", "dota2") -> 1.2
            else -> 0.6
        }
    }

    /** A player who may start again in another game this winter: the seasons without a match, and how much it draws them. */
    internal class Case(val p: Player, val idle: Int, val weight: Double)

    /**
     * Players without a club whom the clubs of their own game are not about to sign: below the level these ask for, or seasons away from the stage.
     * (Until 30 Dec 2026 each game took the best free agent of all the others, on the day contracts ended and before any club had signed anybody:
     * a star like Peyz or Massu whose contract had just run out changed games in one career after the other.)
     */
    internal fun cases(w: World, asked: Map<String, Double> = asked(w)): List<Case> {
        val reserved = HashSet<Int>()
        for (o in w.offers) if (BidRace.active(o)) reserved.add(o.playerId)
        for (plan in w.devPlans) if (plan.trialTeam >= 0 && plan.trialUntil >= w.day) reserved.add(plan.playerId)
        for (team in w.teams) reserved.addAll(team.roster)
        val out = ArrayList<Case>()
        for (p in w.players) {
            if (p.teamId >= 0 || p.retired || p.path?.gameChange != null || (p.path?.returnSeason ?: 0) != 0 || p.loanFrom >= 0 || p.preContractTeam >= 0 || p.callUpFrom >= 0 ||
                p.injuryUntil > w.day || p.lockUntil > w.day || p.id in reserved || p.enrolled.isNotEmpty() || p.ca < 45 || Dates.ageAt(p.birth, w.day) !in 18..26 ||
                p.pers.getOrElse(1) { 50 } < 50 || p.stats.any { it.season == w.season && it.gp > 0 }) continue
            // Whole seasons without a match (a career starts with nobody's matches on record: a year then).
            val played = p.stats.filter { it.gp > 0 }.maxOfOrNull { it.season }
            val idle = if (played != null) w.season - 1 - played else if (p.caHistory.size >= 2) 2 else 1
            val short = (asked[p.titleId] ?: 100.0) - p.ca
            if (short < 0 && idle < 2 || short < 3 && idle < 1) continue
            // Someone with a name in the game stays with it unless it has long forgotten them.
            if (idle < 3 && (p.awards.isNotEmpty() || p.rep >= 60)) continue
            out.add(Case(p, idle, (1 + 0.6 * idle.coerceAtMost(3)) * (0.5 + p.pers.getOrElse(1) { 50 } / 100.0) * (1 + short.coerceIn(0.0, 15.0) / 15)))
        }
        return out
    }

    /** What a club of each game asks for: the level of the weakest quarter of its leagues' first teams. */
    private fun asked(w: World): Map<String, Double> {
        val out = HashMap<String, Double>()
        for ((id, ts) in w.teams.filter { it.active && it.leagueId >= 0 && it.parentId < 0 && it.nationalOf.isEmpty() && it.kind.isEmpty() }.groupBy { it.titleId }) {
            val levels = ts.flatMap { t -> t.roster.map { w.players[it].ca }.sortedDescending().take(Catalogue.get(id).teamSize) }.sorted()
            if (levels.isNotEmpty()) out[id] = levels[levels.size / 4]
        }
        return out
    }

    /**
     * Whoever changed games and is still clearly better at the old one goes back to it once they are without a club; a club of the new game lets
     * someone go who is far better there (not yours: that is for you to decide). So the stars whom the old rule sent away come home.
     */
    private fun returns(w: World, asked: Map<String, Double>) {
        for (p in w.players) {
            val c = p.path?.gameChange ?: continue
            if (c.back > 0 || p.retired || p.titleId == c.from || w.day - c.day < 200 || c.from !in asked || p.loanFrom >= 0 || p.preContractTeam >= 0 || p.callUpFrom >= 0) continue
            val club = w.teams.getOrNull(p.teamId)
            if (club != null && w.isUserTeam(club.id)) continue
            val years = maxOf(1, (w.day - c.day + 60) / 365)
            val was = Kept(p)
            val here = p.ca - (asked[p.titleId] ?: p.ca)
            take(p, c.from, c.roles, c.characters, c.maps, c.weapons)
            val known = p.profTitle[c.from]
            if (known != null) p.profTitle[c.from] = known * Math.pow(0.97, years.toDouble())
            p.ca = Ratings.computeCA(p, Catalogue.get(c.from))
            val gain = p.ca - asked.getValue(c.from) - here
            if (gain < (if (club == null) 3.0 else 12.0)) { was.restore(p); if (known != null) p.profTitle[c.from] = known; continue }
            // (The club belongs to the game they leave: the deal ends there.)
            if (club != null) { was.restore(p); Market.leave(w, p, "released"); take(p, c.from, c.roles, c.characters, c.maps, c.weapons); p.ca = Ratings.computeCA(p, Catalogue.get(c.from)) }
            c.to = was.titleId; c.back = w.day
            p.pa = maxOf(p.pa, p.ca)
            p.soloMmr = c.previousMmr
            SoloQueue.restart(p)
            CareerChoices.stop(p)
            w.news.add(News(w.day, "Back in their game", "After ${dev.uem.em.core.counted(years, "season")} in ${Catalogue.get(c.to).name} they return to ${Catalogue.get(c.from).name} as " +
                "${aOrAn(Catalogue.get(c.from).role(p.mainRole).who)}. They are available to sign.", milestonePlayer = p.id))
        }
    }

    /** What a player is in the game they play now, to put back after a look at the other one. */
    private class Kept(p: Player) {
        val titleId = p.titleId; private val roles = p.roles; private val chars = p.profChar; private val maps = p.profMap; private val weapons = p.profWeapon; private val ca = p.ca
        fun restore(p: Player) { take(p, titleId, roles, chars, maps, weapons); p.ca = ca }
    }

    private fun take(p: Player, titleId: String, roles: List<String>, chars: Map<String, Double>, maps: Map<String, Double>, weapons: Map<String, Double>) {
        p.titleId = titleId; p.roles = roles
        p.profChar = StrDoubleMap().also { it.putAll(chars) }; p.profMap = StrDoubleMap().also { it.putAll(maps) }; p.profWeapon = StrDoubleMap().also { it.putAll(weapons) }
        p.attrVersion++; p.prefCache = null; p.ratingCache = null
    }

    /** Which game they turn to: near to their own, played where they live, and with the devices they are good at. */
    private fun destination(w: World, p: Player, clubs: Map<String, Map<String, Double>>, full: Map<String, Int>, rng: Rng): String? {
        val from = Catalogue.get(p.titleId)
        val ids = w.titles.filter { it != p.titleId && it in clubs && (full[it] ?: 0) < PER_GAME && Catalogue.get(it).engine == from.engine && Ratings.inputProf(p, Catalogue.get(it)) >= 55 }
        if (ids.isEmpty()) return null
        val home = GameData.regionOf(p.nat)
        return ids[rng.weightedIndex(DoubleArray(ids.size) { i -> kinship(p.titleId, ids[i]) * Ratings.inputProf(p, Catalogue.get(ids[i])) / 70 * (0.25 + 3 * (clubs.getValue(ids[i])[home] ?: 0.0)) })]
    }

    /** No game takes in more newcomers than this in one winter, and with all seven games so many change in all. */
    private const val PER_GAME = 2
    private const val FEWEST = 2
    private const val MOST = 6

    /** Every winter a handful of players without a club start again in another game, before the clubs fill their rosters. Who it is differs from career to career. */
    fun winter(w: World) {
        if (Market.frozen(w) || w.titles.size < 2) return
        // Each game's clubs by the region they come from (shares).
        val clubs = w.teams.filter { it.active && it.nationalOf.isEmpty() && it.kind.isEmpty() }.groupBy { it.titleId }
            .mapValues { (_, l) -> l.groupingBy { GameData.regionOf(it.country.ifEmpty { w.orgs.getOrNull(it.orgId)?.country ?: "" }) }.eachCount().mapValues { it.value.toDouble() / l.size } }
        val taken = HashMap<String, Int>()
        val rng = Rng.derive(w.seed, "new game", w.season)
        val asked = asked(w)
        returns(w, asked)
        val open = cases(w, asked).toMutableList()
        var left = rng.int(FEWEST, MOST) * w.titles.size / 7
        while (left > 0 && open.isNotEmpty()) {
            val case = open.removeAt(rng.weightedIndex(DoubleArray(open.size) { open[it].weight }))
            val id = destination(w, case.p, clubs, taken, rng) ?: continue
            taken[id] = (taken[id] ?: 0) + 1
            change(w, case.p, id, case.idle)
            left--
        }
    }

    /** The move itself: what they knew of the old game is kept aside ([GameChange]), in the new one they begin near the start. */
    internal fun change(w: World, p: Player, id: String, idle: Int) {
        val t = Catalogue.get(id)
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
        SoloQueue.restart(p)
        val why = when { idle >= 2 -> "After $idle seasons without a match in ${old.name} they try"; idle == 1 -> "After a season without a match in ${old.name} they try"; else -> "With no club in ${old.name} asking for them, they try" }
        w.news.add(News(w.day,"A new game","$why ${t.name} as ${aOrAn(role.who)}. They are available to sign.",milestonePlayer=p.id))
    }
}
