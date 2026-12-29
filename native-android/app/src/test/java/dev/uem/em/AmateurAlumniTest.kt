package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.game.BoxStore
import dev.uem.em.mgmt.AmateurAlumni
import dev.uem.em.model.*
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.protobuf.ProtoBuf
import org.junit.Assert.*
import org.junit.Test

/** Two teams, two played rounds. A previously unscouted starter becomes a pro, and a replacement joins mid-season. */
@OptIn(ExperimentalSerializationApi::class)
internal fun recordedClub(w: World, team: Team, index: Int, scene: Int, year: Int, laterPro: Player) {
    val side = w.amScenes[scene].clubs[index]
    side.addSeason(AmClub.Season(year, 0, 1, 2, 0))
    val other = w.amScenes[scene].clubs.indices.first { it != index }
    val seeds = LongArray(15)
    for (i in 0..4) { seeds[i] = 930001L + i; seeds[10 + i] = seeds[i] }
    seeds[10] = 930006L
    val people = YearSquad(seeds, IntArray(15), IntArray(15) { Dates.day(2007, 1, 1) }, IntArray(15) { 550 })
    val league = LeagueYear(scene, intArrayOf(index, other), intArrayOf(2), people, changes = intArrayOf(0,1),
        results = intArrayOf(1,0), rounds = 2)
    val book = Yearbook(team.titleId, year, mutableListOf(league), complete = true)
    BoxStore.putFile(w.pagesName(), "amateur/${team.titleId}-$year.yb", ProtoBuf.encodeToByteArray(Yearbook.serializer(), book))
    laterPro.amSeed = seeds[0]
}

class AmateurAlumniTest {
    @Test fun allLineupsResolveToTheLaterPlayerWithNoNewPlayerRecords() {
        TestData.init(); BoxStore.clear(); BoxStore.store = null
        val w = World("test", "alumni", Dates.day(2030, 1, 1), 2030, listOf("lol"))
        val team = Team(0, 0, "lol", "Unsigned", "UN", "KR", active = false, country = "KR")
        w.teams.add(team)
        w.teams.add(Team(1, 1, "lol", "Pros", "PR", "KR", country = "KR"))
        w.teams.add(Team(2, 1, "lol", "Academy", "AC", "KR", parentId = 1, country = "KR"))
        w.teams.add(Team(3, 1, "lol", "Korea", "KR", "KR", nationalOf = "KR"))
        val scene = AmScene("lol", "KR")
        w.amScenes.add(scene)
        scene.clubs.add(AmClub(team.name, team.short, 1.0, 1.0, 2026, past = team.id))
        scene.clubs.add(AmClub("Other", "OT", 1.0, 1.0, 2026))
        val p = Player(0, "Test", "One", "Former", Dates.day(2007, 1, 1), "KR", "lol", listOf("top"), Skills(86), DoubleArray(3))
        w.players.add(p)
        recordedClub(w, team, 0, 0, 2027, p)
        scene.clubs[0].addSeason(AmClub.Season(2026, 0, 1, 2, 0))
        // Before yearbooks, the winner's lineup was sometimes the only surviving record.
        scene.past = intArrayOf(2026, 0, 2, 0, 1)
        scene.winners = longArrayOf(-1,0,0,0,0)
        p.stats.add(SeasonLine(2028, "lol", 2, gp = 30))
        p.stats.add(SeasonLine(2028, "lol", 3, gp = 10))
        assertTrue(AmateurAlumni.read(w, team, emptyMap()).alumni.isEmpty())
        p.stats.add(SeasonLine(2029, "lol", 1, gp = 11))
        val record = AmateurAlumni.read(w, team, mapOf(2027 to mapOf(0 to 2)))
        assertEquals(6, record.years.getValue(2027).size)
        assertEquals(1, record.years.getValue(2027).count { it.pid == 0 })
        assertEquals(listOf(2026, 2027), record.alumni.single().years)
        assertEquals(2029, record.alumni.single().debut)
        assertEquals(11, record.alumni.single().games)
        assertEquals(1, w.players.size)
        assertTrue(w.prospects.isEmpty())
        // In a small country the whole scene can turn pro. No transfer or team ID change.
        scene.status = AmScene.PRO
        scene.since = 2028
        team.active = true
        team.leagueId = 0
        p.stats.add(SeasonLine(2028, "lol", team.id, gp = 5))
        val same = AmateurAlumni.read(w, team, mapOf(2028 to mapOf(0 to 5)))
        assertFalse(2028 in same.years)
        assertEquals(team.id, same.alumni.single().club)
        assertEquals(2028, same.alumni.single().debut)
        assertEquals(16, same.alumni.single().games)
    }

    @Test fun noAppearancesDuringByesOrBeforeADebut() {
        val y = LeagueYear(0, intArrayOf(5,6,7), intArrayOf(3), YearSquad(), intArrayOf(0,1, 0,2), rounds = 2)
        val used = ArrayList<Int>()
        AmateurAlumni.lineups(y, 5) { used.add(it) }
        assertEquals(listOf(3), used)
    }
}
