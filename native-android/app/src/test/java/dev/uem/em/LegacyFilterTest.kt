package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.HistoryBook
import dev.uem.em.mgmt.Legacy
import dev.uem.em.mgmt.LegacyFilter
import dev.uem.em.mgmt.LegacyFilter.Filter
import dev.uem.em.model.CompStats
import dev.uem.em.model.CompTier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The Filter of the GOAT rankings and the Halls of Fame: no filter keeps the old ranking; a nation keeps only that
 * nation's players; a league or a competition counts only what was won and played there; both together count the
 * competition while at a club of that league (real titles before the save included); coaches the same way.
 */
class LegacyFilterTest {
    @Test
    fun filters() {
        TestData.init(); BoxStore.clear()
        val w = WorldGen.create(TestData.source, TestData.seed("legacy-filter"), "LF", Dates.day(2026, 11, 21))
        val lck = w.leagues.first { it.titleId == "lol" && it.short == "LCK" }
        val worldsKey = LegacyFilter.series(w.comps.first { it.titleId == "lol" && it.tier == CompTier.WORLDS && !it.defKey.endsWith(":playin") })
        val sb = StringBuilder()

        // The dropdowns: leagues of the game, competitions without leagues' own splits, nations with players.
        val comps = LegacyFilter.competitions(w, "lol")
        assertTrue("Worlds is a choice", comps.any { it.key == worldsKey })
        assertTrue("one choice per competition", comps.map { it.key }.toSet().size == comps.size && comps.map { it.label }.toSet().size == comps.size)
        assertTrue("no league splits among the competitions", comps.none { o -> w.comps.any { it.leagueId >= 0 && it.tier == CompTier.LEAGUE && LegacyFilter.series(it) == o.key } })
        assertTrue("no years in the names", comps.none { Regex("\\b20\\d\\d\\b").containsMatchIn(it.label) })
        assertTrue("LCK is a choice", LegacyFilter.leagues(w, "lol").any { it.key == "${lck.id}" })
        val nations = LegacyFilter.nations(w, "lol")
        assertTrue("nations: KR and VN", "KR" in nations && "VN" in nations)
        sb.appendLine("LoL competitions: " + comps.joinToString { it.label })

        // No filter: the ranking as before (whole careers, best legacy first).
        val all = LegacyFilter.players(w, "lol", Filter(), null)
        assertTrue("rows: ${all.size}", all.size in 100..200)
        assertTrue("best first", all.zipWithNext().all { (a, b) -> a.score.total >= b.score.total })
        for (r in all.take(40)) r.p?.let { assertEquals("${it.handle}'s whole legacy", Legacy.of(w, it).total, r.score.total, 1e-9) }
        assertEquals("Faker is the LoL GOAT", "Faker", all.first().name)
        val fakerAll = all.first()
        sb.appendLine("unfiltered: " + all.take(8).joinToString { "${it.name} %.0f (${it.trophies} titles)".format(it.score.total) })

        // Nation: only players from that country (whole careers).
        val vn = LegacyFilter.players(w, "lol", Filter(nation = "VN"), null)
        assertTrue("Vietnamese players: ${vn.size}", vn.isNotEmpty() && vn.all { r -> r.p != null && "VN" in LegacyFilter.origins(r.p!!) })
        for (r in vn.take(10)) assertEquals(Legacy.of(w, r.p!!).total, r.score.total, 1e-9)
        sb.appendLine("VN: " + vn.take(5).joinToString { "${it.name} %.0f".format(it.score.total) })

        // League: its own titles (real ones before the save) count, Worlds does not.
        val inLck = LegacyFilter.players(w, "lol", Filter(leagueId = lck.id), null)
        val fakerLck = inLck.first { it.name == "Faker" }
        assertTrue("Faker's LCK titles: ${fakerLck.trophies}", fakerLck.trophies >= 5 && fakerLck.trophies < fakerAll.trophies)
        assertTrue("LCK legacy below the whole career", fakerLck.score.total < fakerAll.score.total)
        // The LCK's records: LCK and its earlier name (Champions).
        assertEquals("only LCK titles", HistoryBook.of(w, fakerAll.p!!).count { it.trophy && it.ev?.tier == "league" && it.ev.name.split(' ').first().uppercase() in setOf("LCK", "CHAMPIONS") }, fakerLck.trophies)
        sb.appendLine("LCK: " + inLck.take(8).joinToString { "${it.name} %.0f (${it.trophies})".format(it.score.total) })

        // Competition: every Worlds, nothing else.
        val atWorlds = LegacyFilter.players(w, "lol", Filter(series = worldsKey), null)
        val fakerWorlds = atWorlds.first { it.name == "Faker" }
        val fakerRealWorlds = HistoryBook.of(w, fakerAll.p!!).count { it.trophy && it.ev?.tier == "worlds" }
        assertEquals("Faker's world titles", fakerRealWorlds, fakerWorlds.trophies)
        assertTrue(fakerWorlds.trophies >= 5)
        sb.appendLine("Worlds: " + atWorlds.take(8).joinToString { "${it.name} %.0f (${it.trophies})".format(it.score.total) })

        // League + competition: Worlds while at an LCK club. A world title with a club of another league does not count.
        val lckAtWorlds = LegacyFilter.players(w, "lol", Filter(leagueId = lck.id, series = worldsKey), null)
        assertEquals("Faker first among LCK players at Worlds", "Faker", lckAtWorlds.first().name)
        // 2018 Invictus Gaming, 2019 FunPlus Phoenix, 2021 EDward Gaming (LPL clubs).
        val lpl = setOf(2018, 2019, 2021)
        val elsewhere = HistoryBook.events.filter { it.titleId == "lol" && it.tier == "worlds" && it.year in lpl }
        assertEquals("LPL world champions on record", 3, elsewhere.size)
        var checked = 0
        for (e in elsewhere) for (h in e.winners) {
            val p = w.players.firstOrNull { it.titleId == "lol" && HistoryBook.norm(it.handle) == HistoryBook.norm(h) } ?: continue
            val worldsRow = atWorlds.firstOrNull { it.p === p } ?: continue
            val lckRow = lckAtWorlds.firstOrNull { it.p === p }
            val lckTitles = HistoryBook.of(w, p).count { it.trophy && it.ev?.tier == "worlds" && it.ev.year !in lpl && it.ev.year > 2012 }
            assertTrue("${p.handle}: ${e.year} ${e.winner} is not an LCK club (${lckRow?.trophies} vs ${worldsRow.trophies})", (lckRow?.trophies ?: 0) <= lckTitles && (lckRow?.trophies ?: 0) < worldsRow.trophies)
            checked++
        }
        assertTrue("champions with other leagues checked: $checked", checked >= 5)
        // Clubs renamed since are the same club: Samsung White (2014) and Samsung Galaxy (2017) are today's Gen.G.
        val mata = w.players.firstOrNull { it.titleId == "lol" && it.handle == "Mata" }
        if (mata != null) assertTrue("Mata's 2014 world title with Samsung White counts for the LCK", (lckAtWorlds.firstOrNull { it.p === mata }?.trophies ?: 0) >= 1)
        sb.appendLine("LCK at Worlds: " + lckAtWorlds.take(8).joinToString { "${it.name} %.0f (${it.trophies})".format(it.score.total) })

        // Nation + league + competition.
        val krLckWorlds = LegacyFilter.players(w, "lol", Filter(leagueId = lck.id, nation = "KR", series = worldsKey), null)
        assertTrue(krLckWorlds.isNotEmpty() && krLckWorlds.all { "KR" in LegacyFilter.origins(it.p!!) } && krLckWorlds.first().name == "Faker")

        // The names of the tables.
        assertEquals(null, LegacyFilter.describe(w, Filter(), null, false))
        assertEquals("Best players from Vietnam", LegacyFilter.describe(w, Filter(nation = "VN"), null, false))
        assertEquals("Best players in the LCK", LegacyFilter.describe(w, Filter(leagueId = lck.id), null, false))
        assertEquals("Best players at Worlds", LegacyFilter.describe(w, Filter(series = worldsKey), "Worlds", false))
        assertEquals("Best LCK players at Worlds", LegacyFilter.describe(w, Filter(leagueId = lck.id, series = worldsKey), "Worlds", false))
        assertEquals("Best players from Vietnam in the LCK", LegacyFilter.describe(w, Filter(leagueId = lck.id, nation = "VN"), null, false))
        assertEquals("Best coaches from Vietnam of LCK clubs at Worlds", LegacyFilter.describe(w, Filter(leagueId = lck.id, nation = "VN", series = worldsKey), "Worlds", true))

        // Coaches: kkOma, the greatest LoL coach, also leads LCK coaches at Worlds; a nation keeps only its coaches.
        val coachesAll = LegacyFilter.coaches(w, "lol", Filter(), null)
        assertEquals("kkOma", coachesAll.first().s.handle)
        val coachesLckWorlds = LegacyFilter.coaches(w, "lol", Filter(leagueId = lck.id, series = worldsKey), null)
        assertEquals("kkOma first among LCK coaches at Worlds", "kkOma", coachesLckWorlds.first().s.handle)
        val kk = coachesLckWorlds.first()
        assertTrue("kkOma: ${kk.titles} world titles in ${kk.seasons} seasons with a final", kk.titles >= 3 && kk.seasons in kk.titles..10)
        assertTrue(LegacyFilter.coaches(w, "lol", Filter(nation = "KR"), null).all { it.s.nat == "KR" })
        sb.appendLine("coaches, LCK at Worlds: " + coachesLckWorlds.take(5).joinToString { "${it.s.handle} %.0f (${it.titles})".format(it.score.total) })

        // A title in the save: a finished LCK split won by T1 counts in the LCK, not at Worlds; its games count too.
        val t1 = w.teams.first { it.name == "T1" && it.titleId == "lol" }
        val split = w.comps.first { it.titleId == "lol" && it.tier == CompTier.LEAGUE && it.leagueId == lck.id }
        val roster = w.players.filter { it.teamId == t1.id }.take(5)
        val before = roster.associateWith { p -> inLck.firstOrNull { it.p === p }?.trophies ?: 0 }
        val st0 = split.status
        split.status = 2; split.placements = mutableListOf(t1.id)
        for (p in roster) split.pstats[p.id] = CompStats(t1.id, gp = 20, w = 15, r = 20 * 7.5)
        try {
            val after = LegacyFilter.players(w, "lol", Filter(leagueId = lck.id), null)
            for (p in roster) {
                val r = after.first { it.p === p }
                assertEquals("${p.handle}: 20 LCK games in the save", 20, r.games)
                assertEquals(75.0, r.winPct, 1e-9)
                assertEquals("${p.handle}: the split title counts", before.getValue(p) + 1, r.trophies)
            }
            val worldsAfter = LegacyFilter.players(w, "lol", Filter(series = worldsKey), null)
            assertTrue("a league title does not count at Worlds", roster.all { p -> (worldsAfter.firstOrNull { it.p === p }?.games ?: 0) == 0 })
            val hc = w.staff.first { it.teamId == t1.id && it.role == "head-coach" }
            val coachRow = LegacyFilter.coaches(w, "lol", Filter(leagueId = lck.id), null).first { it.s === hc }
            assertTrue("${hc.handle}: the split counts for T1's head coach (${coachRow.titles} titles, ${coachRow.seasons} seasons)", coachRow.seasons >= 1 && coachRow.titles >= 1)
        } finally {
            split.status = st0; split.placements = ArrayList(); for (p in roster) split.pstats.remove(p.id)
        }

        // Hall of Fame: members only (retired, legacy 60+), the filter narrows them.
        val hof = LegacyFilter.players(w, "lol", Filter(), Legacy.HOF)
        assertTrue("Hall of Fame members: ${hof.size}", hof.isNotEmpty() && hof.all { it.score.total >= Legacy.HOF })
        val hofKr = LegacyFilter.players(w, "lol", Filter(nation = "KR"), Legacy.HOF)
        assertTrue(hofKr.all { r -> hof.any { it.name == r.name && it.p === r.p } })
        println(sb); java.io.File("build/legacy-filter.txt").writeText(sb.toString())
    }
}
