package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.mgmt.CareerPositions
import dev.uem.em.mgmt.GameChange
import dev.uem.em.mgmt.Nations
import dev.uem.em.mgmt.PlayerPath
import dev.uem.em.mgmt.RoleChange
import dev.uem.em.model.CareerEntry
import dev.uem.em.model.Player
import dev.uem.em.model.SeasonLine
import dev.uem.em.model.Skills
import dev.uem.em.model.SquadArchive
import dev.uem.em.model.SquadPick
import dev.uem.em.model.Team
import dev.uem.em.model.TeamSeason
import dev.uem.em.model.World
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Two teams named India, one for each of the player's games, and two swaps at the same club. */
internal fun switchedCareer(): World {
    val w = World("career", "History", Dates.day(2034, 1, 1), 2034, listOf("lol", "dota2"))
    w.teams.add(Team(0, -1, "lol", "India", "IND", "IN", nationalOf = "IN"))
    w.teams.add(Team(1, -1, "dota2", "India", "IND", "IN", nationalOf = "IN"))
    w.teams.add(Team(2, 0, "lol", "Kinetic Titans", "KT", "KR"))
    w.teams.add(Team(3, 1, "dota2", "Gangneung Apex", "GA", "KR"))
    val p = Player(0, "A", "B", "Jag", Dates.day(2006, 1, 1), "IN", "dota2", listOf("pos3"),
        Skills(86), DoubleArray(3), teamId = 3)
    w.players.add(p)
    val day = Dates.day(2031, 1, 1)
    p.path = PlayerPath(moves = mutableListOf(RoleChange(Dates.day(2028, 5, 1), 2, "mid", "top"),
        RoleChange(Dates.day(2030, 1, 1), 2, "top", "mid"), RoleChange(Dates.day(2032, 1, 1), 3, "pos2", "pos3")),
        gameChange = GameChange(day, "lol", listOf("mid"), "pos2", emptyMap(), emptyMap(), emptyMap(), 0.0))
    p.career.add(CareerEntry(2027, Dates.day(2027, 1, 1), 2, "start"))
    p.career.add(CareerEntry(2029, Dates.day(2029, 1, 1), 2, "renewed"))
    p.career.add(CareerEntry(2031, day, 2, "contract ended"))
    p.career.add(CareerEntry(2031, day, 3, "signed"))
    p.stats.add(SeasonLine(2027, "lol", 0, gp = 27, w = 19, l = 8, ratingSum = 189.0))
    p.stats.add(SeasonLine(2031, "dota2", 1, gp = 14, w = 9, l = 5, ratingSum = 98.0))
    w.squads.add(SquadPick(Dates.day(2027, 6, 1), 0, 0, "lol", listOf(0), listOf("jungle"),
        emptyList(), emptyList(), emptyList(), emptyList(), emptyList()))
    return w
}

class CareerPositionsTest {
    @Test fun theSameDayCanBelongToTwoGames() {
        val w = switchedCareer()
        val history = CareerPositions(w, w.players[0])
        val events = history.events.filter { it.row.day == Dates.day(2031, 1, 1) }
        assertEquals(listOf("lol" to "mid", "dota2" to "pos2"), events.map { it.title to it.roles.single() })
        assertEquals(listOf("top"), history.events.single { it.row.type == "renewed" }.roles)
        assertEquals(listOf("mid", "top", "mid", "pos2", "pos3"), history.stints.map { it.role })
        assertEquals(history.stints.drop(1).map { it.start }, history.stints.dropLast(1).map { it.end })
        assertEquals(null, history.stints.last().end)
        assertEquals(listOf("mid", "top"), history.roles("lol", 2, (2027..2030).toList(), emptyMap()))
        assertEquals(listOf("mid"), history.roles("lol", 2, listOf(2030), emptyMap()))
    }

    @Test fun theSelectedRoleSurvivesArchivingAndOlderSavesCanUseTheMainRole() {
        val w = switchedCareer()
        assertEquals(1, SquadArchive.packOld(w))
        val history = CareerPositions(w, w.players[0])
        val squads = history.squadRoles()
        assertEquals(listOf("jungle"), history.roles("lol", 0, listOf(2027), squads))
        assertEquals(listOf("pos2"), history.roles("dota2", 1, listOf(2031), squads))
        val p = w.players[0]
        p.path = null
        val old = CareerPositions(w, p)
        assertEquals(null, old.at("lol", w.day))
        assertEquals("pos3", old.at("dota2", w.day))
    }

    @Test fun nationalAppearancesIncludeTheFormerGameAndLinkToTheRightTeams() {
        val w = switchedCareer()
        w.teams[0].history.add(TeamSeason(2027, -1, 1, 3, 1, 1500.0, intArrayOf(0), compId = 9))
        w.teams[1].history.add(TeamSeason(2031, -1, 2, 3, 2, 1500.0, intArrayOf(0), compId = 11))
        assertEquals(listOf(11 to 1, 9 to 0), Nations.represented(w, w.players[0]).map { it.second to it.third.id })
    }

    @Test fun aTransferAndAReleaseAreNotExtraStints() {
        val w = switchedCareer()
        w.teams.add(Team(4, 2, "dota2", "New Club", "NC", "KR"))
        val p = w.players[0]
        val day = Dates.day(2031, 6, 5)
        p.career.add(CareerEntry(2031, day, 3, "transferred"))
        p.career.add(CareerEntry(2031, day, 4, "transferred"))
        p.path!!.moves.clear()
        p.path!!.moves.add(RoleChange(day + 3, 4, "pos2", "pos3"))
        p.career.add(CareerEntry(2033, Dates.day(2033, 1, 1), -1, "released (club relegated)"))
        p.teamId = -1
        val history = CareerPositions(w, p)
        assertEquals(listOf(2, 3, 4, 4), history.stints.map { it.team })
        assertTrue(history.stints.all { it.end != null })
        assertEquals(listOf("pos2"), history.roles("dota2", 3, listOf(2031), emptyMap()))
    }
}
