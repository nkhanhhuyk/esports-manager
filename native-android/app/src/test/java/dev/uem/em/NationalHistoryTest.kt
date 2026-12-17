package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Extras
import dev.uem.em.mgmt.NationalRosters
import dev.uem.em.model.SquadArchive
import dev.uem.em.model.SquadPick
import dev.uem.em.model.TeamSeason
import dev.uem.em.model.World
import dev.uem.em.persist.ChunkedSave
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The owner's reports of 17 Dec 2026 about national team pages: the squad selections showed only this year and the
 * year before ("can u keep for all seasons"; older selections were deleted after two years), and a season's past
 * roster showed only its last event's squad ("put all the players that were called up for each yr").
 */
class NationalHistoryTest {
    private fun world(): World {
        TestData.init()
        return WorldGen.create(TestData.source, "nathist", "N", Dates.day(2026, 11, 21), titles = listOf("lol"))
    }

    /** A nation with enough players, its team and twelve of its players. */
    private fun nation(w: World): Triple<String, dev.uem.em.model.Team, List<dev.uem.em.model.Player>> {
        val nat = w.players.filter { it.titleId == "lol" && !it.retired }.groupingBy { it.nat }.eachCount().maxBy { it.value }.key
        val team = Extras.nationalTeam(w, "lol", nat)
        return Triple(nat, team, w.players.filter { it.titleId == "lol" && !it.retired && nat in it.nats() }.take(12))
    }

    private fun line(sp: SquadPick) = "${sp.day}|${sp.compId}|${sp.players}|${sp.roles}|${sp.notes}|${sp.coaches}|${sp.coachNotes}|${sp.newIn}|${sp.dropped}|${sp.snubs}"

    @Test fun everyYearsSquadsAreKept() {
        val w = world()
        val (_, team, players) = nation(w)
        val comp = w.comps.first { it.titleId == "lol" }
        val coach = w.staff.first { it.titleId == "lol" }
        // Two squads a year from 2027 to 2032, each with the selectors' reasons, a coach, changes and snubs.
        for (y in 2027..2032) for (k in 0..1) {
            val ids = players.drop((y + k) % 6).take(5).map { it.id }
            w.squads.add(SquadPick(Dates.day(y, 2 + 5 * k, 10), team.id, comp.id, "lol", ids, ids.map { "mid" }, ids.map { "reason $y-$k for $it" },
                listOf(coach.id), listOf("coach note $y-$k"), listOf(ids[0]), listOf(players.last().id), listOf(players[11].id)))
        }
        val before = w.squads.map(::line)
        w.season = 2032
        val packed = SquadArchive.packOld(w)
        assertEquals("2027 to 2030 packed (two years kept as they are)", 8, packed)
        assertTrue("the kept squads are 2031's and 2032's", w.squads.all { Dates.year(it.day) >= 2031 } && w.squads.size == 4)
        assertEquals("every year is listed", (2032 downTo 2027).toList(), SquadArchive.years(w, team.id))
        assertEquals("every squad reads back the same, in order", before, SquadArchive.all(w, team.id).map(::line))
        assertEquals("one year's squads", before.filter { it.startsWith("${Dates.day(2028, 2, 10)}|") || it.startsWith("${Dates.day(2028, 7, 10)}|") }, SquadArchive.of(w, team.id, 2028).map(::line))
        // Packing again changes nothing; another nation has none.
        assertEquals(0, SquadArchive.packOld(w))
        assertEquals(emptyList<Int>(), SquadArchive.years(w, team.id + 1))
        // Through a save and a load.
        val bytes = java.io.ByteArrayOutputStream().also { ChunkedSave.write(w, emptyList(), it) }.toByteArray()
        SquadArchive.clear()
        val w2 = ChunkedSave.read(java.io.ByteArrayInputStream(bytes)).first
        assertEquals("the same after a save and a load", before, SquadArchive.all(w2, team.id).map(::line))
        println("12 squads over 6 years: ${w2.squadArchive.size} packs (${w2.squadArchive.sumOf { it.bytes.size }} bytes) and ${w2.squads.size} kept")
    }

    @Test fun pastRostersListEveryoneCalledUp() {
        val w = world()
        val (_, team, p) = nation(w)
        val comps = w.comps.filter { it.titleId == "lol" }.take(2)
        // Season 2027: a squad named for the first event (p0..p4, p5 named but replaced before it ended by p6), a
        // second event with p7 and p8 in; p9 played for the team without being in a squad (an older save).
        val ids1 = p.take(6).map { it.id }
        w.squads.add(SquadPick(Dates.day(2027, 3, 1), team.id, comps[0].id, "lol", ids1, ids1.map { "mid" }, ids1.map { "" }, emptyList(), emptyList(), emptyList(), emptyList()))
        val season = comps[0].season
        team.history.add(TeamSeason(season, -1, 3, 2, 2, team.elo, (p.take(5) + p[6]).map { it.id }.toIntArray(), comps[0].id))
        team.history.add(TeamSeason(season, -1, 1, 4, 0, team.elo, (p.take(3) + p[7] + p[8]).map { it.id }.toIntArray(), comps[1].id))
        val calls = NationalRosters.bySeason(w, team, mapOf(season to listOf(p[9].id)))[season]!!.associateBy { it.playerId }
        for (i in 0..9) assertTrue("player $i is listed", p[i].id in calls)
        assertEquals("p0 named once, in both events' squads", listOf(1, 2), calls.getValue(p[0].id).let { listOf(it.named, it.events) })
        assertEquals("p5 named, never on an event's final roster", listOf(1, 0), calls.getValue(p[5].id).let { listOf(it.named, it.events) })
        assertEquals("p6 a stand-in during the first event", listOf(0, 1), calls.getValue(p[6].id).let { listOf(it.named, it.events) })
        assertTrue("p9 played", calls.getValue(p[9].id).played)
        // Before, the season showed the last event's roster only: five players.
        println("season $season: ${calls.size} players called up (the last event's roster: 5)")
    }
}
