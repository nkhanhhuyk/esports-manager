package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.data.GameData
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.CareerRows
import dev.uem.em.mgmt.Circuits
import dev.uem.em.model.CareerEntry
import dev.uem.em.model.Player
import dev.uem.em.model.SeasonLine
import dev.uem.em.model.World
import dev.uem.em.sim.Subs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The career timeline shows every club, academy and amateur side a player played for: a day's stand-in records no
 * move, so its team gets a "stand-in" row with the games (the bug: teams in the Clubs table but not on the timeline).
 * Stand-ins come from around the team: the country of a country's amateur side, else the region; anybody only when
 * nobody around plays the position.
 */
class CareerRowsTest {
    private fun world(): World {
        TestData.init()
        return WorldGen.create(TestData.source, "rows", "CR", Dates.day(2026, 11, 21), titles = listOf("lol"))
    }

    private fun clubs(w: World) = w.teams.filter { it.titleId == "lol" && it.active && it.nationalOf.isEmpty() && it.kind.isEmpty() && it.parentId < 0 }

    @Test fun standInGamesAreOnTheTimeline() {
        val w = world()
        val s0 = w.season
        val p = w.players.first { it.titleId == "lol" && it.teamId < 0 && !it.retired }
        val (x, y, z) = clubs(w).take(3)
        val academy = w.teams.firstOrNull { it.titleId == "lol" && it.parentId >= 0 }
        p.career.clear(); p.stats.clear()
        p.career.add(CareerEntry(s0 - 1, Dates.day(s0 - 1, 2, 1), x.id, "signed"))
        p.career.add(CareerEntry(s0 - 1, Dates.day(s0 - 1, 11, 20), x.id, "released"))
        p.career.add(CareerEntry(s0, w.day, z.id, "signed"))
        // Games last season for the club they were at: no extra row.
        p.stats.add(SeasonLine(s0 - 1, "lol", x.id, gp = 12))
        // This season: a day's stand-in for X (released last season) and for Y, and games for Z (signed): rows for X and Y.
        p.stats.add(SeasonLine(s0, "lol", x.id, gp = 2))
        p.stats.add(SeasonLine(s0, "lol", y.id, gp = 7))
        p.stats.add(SeasonLine(s0, "lol", z.id, gp = 20))
        academy?.let { p.stats.add(SeasonLine(s0, "lol", it.id, gp = 36)) }
        // Before the first move in the save: not a stand-in (no record of where they were).
        p.stats.add(SeasonLine(s0 - 5, "lol", y.id, gp = 30))
        // A national or all-star squad is not a club.
        w.teams.firstOrNull { it.nationalOf.isNotEmpty() }?.let { p.stats.add(SeasonLine(s0, "lol", it.id, gp = 3)) }
        val rows = CareerRows.of(w, p)
        val stand = rows.filter { it.type == CareerRows.STAND_IN }
        assertEquals("stand-in rows: ${stand.map { w.teams[it.teamId].name to it.games }}",
            listOfNotNull(x.id to 2, y.id to 7, academy?.let { it.id to 36 }).toSet(), stand.map { it.teamId to it.games }.toSet())
        assertTrue("dated in their season", stand.all { it.season == s0 && it.day == Dates.day(s0, 1, 1) })
        assertEquals("the moves stay", 3, rows.count { it.type != CareerRows.STAND_IN })
        assertEquals("in date order", rows.map { it.day }.sorted(), rows.map { it.day })
        // A stand-in dated by the event they played it in.
        val c = w.comps.first { it.season == s0 }
        c.pstats[p.id] = dev.uem.em.model.CompStats(y.id, gp = 7, v = DoubleArray(0))
        assertEquals(c.startDay, CareerRows.of(w, p).first { it.teamId == y.id && it.type == CareerRows.STAND_IN }.day)
        // The team they belong to now is never a stand-in, even without a move this season.
        p.career.clear(); p.career.add(CareerEntry(s0 - 2, Dates.day(s0 - 2, 1, 5), z.id, "signed")); p.teamId = z.id
        p.stats.clear(); p.stats.add(SeasonLine(s0, "lol", z.id, gp = 9)); p.stats.add(SeasonLine(s0 - 1, "lol", z.id, gp = 9))
        assertTrue(CareerRows.of(w, p).none { it.type == CareerRows.STAND_IN })
        p.teamId = -1
        // A player with no move at all: every team played for is a stand-in.
        p.career.clear(); p.stats.clear(); p.stats.add(SeasonLine(s0, "lol", y.id, gp = 1))
        assertEquals(listOf(y.id), CareerRows.of(w, p).map { it.teamId })
    }

    @Test fun standInsComeFromAroundTheTeam() {
        val w = world()
        val club = clubs(w).first()
        val regs = GameData.expand(club.region).toSet()
        val home = GameData.countries.entries.first { it.value.region in regs }.key
        val away = GameData.countries.entries.first { it.value.region !in regs && GameData.expand(it.value.region).none { r -> r in regs } }.key
        val free = w.players.filter { it.titleId == "lol" && it.teamId < 0 && !it.retired }.take(4)
        fun fictional(p: Player, nat: String, ca: Double) { p.nat = nat; p.nat2 = ""; p.natMore = ""; p.career.clear(); p.ca = ca }
        val (star, local, rostered, other) = free
        fictional(star, away, 80.0); fictional(local, home, 50.0); fictional(rostered, home, 75.0); fictional(other, away, 60.0)
        // An amateur side holds `rostered`: theirs, not a stand-in for anybody else.
        val side = w.teams.firstOrNull { it.kind.isNotEmpty() && it.active } ?: w.teams.first { it.titleId == "lol" && it.id != club.id && it.active }
        if (side.kind.isEmpty()) side.kind = Circuits.AMATEUR
        side.roster.add(rostered.id)
        val pool = sequenceOf(star, local, rostered, other)
        assertEquals("the best player around the team, not the better foreigner", local.id, Subs.standInFor(w, club, pool) { it.ca }?.id)
        // Last at a club of the region counts as around (a foreigner who played there).
        other.career.add(CareerEntry(w.season, w.day, club.id, "released"))
        assertEquals(other.id, Subs.standInFor(w, club, pool) { it.ca }?.id)
        // Nobody around plays it: the best anywhere.
        assertEquals(star.id, Subs.standInFor(w, club, sequenceOf(star, rostered)) { it.ca }?.id)
        // A country's amateur side: its own country first, even before the region.
        val country = w.teams.firstOrNull { it.kind == Circuits.COUNTRY }
        if (country != null) {
            val c = w.orgs[country.orgId].country
            val neighbour = GameData.countries.entries.firstOrNull { it.key != c && it.value.region == GameData.regionOf(c) }?.key
            if (neighbour != null) {
                fictional(star, neighbour, 80.0); fictional(local, c, 40.0)
                assertEquals(local.id, Subs.standInFor(w, country, sequenceOf(star, local)) { it.ca }?.id)
            }
        }
    }
}
