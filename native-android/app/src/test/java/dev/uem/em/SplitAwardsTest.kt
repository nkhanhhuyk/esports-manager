package dev.uem.em

import dev.uem.em.comp.Invariants
import dev.uem.em.core.Dates
import dev.uem.em.game.Advance
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Legacy
import dev.uem.em.mgmt.Levels
import dev.uem.em.mgmt.SplitAwards
import dev.uem.em.mgmt.Staffing
import dev.uem.em.model.Award
import dev.uem.em.game.BoxStore
import dev.uem.em.model.CompStats
import dev.uem.em.titles.Catalogue
import kotlinx.serialization.protobuf.ProtoBuf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * League awards per split (mgmt.SplitAwards, CF1): every finished split of a professional league names All-Pro first,
 * second and third teams (one player of each position, each player in one team), a Rookie of the Split who is a young
 * newcomer, a Most Improved Player who gained over the previous split and a Coach of the Split; academy leagues give
 * none; giving again adds nothing; the awards reach the players' and coaches' honours, the legacy points and the news,
 * and a save keeps the coach's award.
 */
class SplitAwardsTest {
    @Test
    fun splitsNameAllProTeamsRookieImprovedAndCoachOnce() {
        TestData.init(); BoxStore.clear()
        val w = WorldGen.create(TestData.source, TestData.seed("splitawards"), "S", Dates.day(2026, 11, 21))
        w.simDetail = "fast"
        val season = w.season
        // Play until the second splits are over in most leagues.
        while (w.season == season && w.day < Dates.day(season, 8, 10)) Advance.run(w, 20)
        val splits = w.comps.filter { it.season == season && it.done && it.leagueId >= 0 && it.split > 0 }
        val pro = splits.filter { w.leagues[it.leagueId].let { l -> !l.academy } }
        assertTrue("finished league splits: ${pro.size}", pro.size >= 10)
        assertTrue("second splits finished", pro.any { it.split == 2 })
        var allPro = 0; var rookies = 0; var improved = 0; var coaches = 0; var withAwards = 0
        for (c in splits) {
            val lg = w.leagues[c.leagueId]
            val aw = SplitAwards.of(w, c)
            if (lg.academy) { assertTrue("${c.name}: academy leagues keep their season awards only", aw.isEmpty()); continue }
            if (aw.isEmpty()) continue
            withAwards++
            val t = Catalogue.get(c.titleId)
            val rows: Map<Int, CompStats> = (if (c.stages.size >= 2) c.stageRows(0) else emptyMap()).ifEmpty { HashMap(c.pstats) }
            val teamGp = HashMap<Int, Int>(); for (st in rows.values) teamGp[st.teamId] = maxOf(teamGp[st.teamId] ?: 0, st.gp)
            fun regular(pid: Int) = rows[pid]?.let { it.gp > 0 && it.gp * 10 >= (teamGp[it.teamId] ?: 0) * 6 } ?: false
            fun avg(pid: Int) = rows[pid]!!.let { it.r / it.gp }
            // All-Pro teams: one player per position in each, each player once, regulars of the regular season.
            val teams = SplitAwards.TEAMS.map { n -> aw.filter { it.name.contains(n) } }
            assertTrue("${c.name}: an All-Pro first team", teams[0].isNotEmpty())
            val inTeams = teams.flatten().map { it.playerId }
            assertEquals("${c.name}: each player in one All-Pro team", inTeams.size, inTeams.toSet().size)
            for ((i, tm) in teams.withIndex()) {
                val roles = tm.map { a -> t.lineup.first { a.name.endsWith("· ${t.role(it).short}") } }
                assertEquals("${c.name} ${SplitAwards.TEAMS[i]}: one player per position", roles.size, roles.toSet().size)
                for (a in tm) {
                    assertTrue("${c.name}: ${a.name} went to a regular", regular(a.playerId))
                    assertEquals(c.id, a.compId); assertEquals(c.season, a.season)
                    val p = w.players[a.playerId]
                    assertTrue("${p.handle}: the award on the player's list", p.awards.contains("${c.season} ${a.name}"))
                    allPro++
                }
            }
            // At each position the first team is at least as good as the second, give or take the standings bonus (0.06).
            for (role in t.lineup) {
                val suffix = "· ${t.role(role).short}"
                val first = teams[0].firstOrNull { it.name.endsWith(suffix) } ?: continue
                val second = teams[1].firstOrNull { it.name.endsWith(suffix) } ?: continue
                assertTrue("${c.name} $role: first team ${avg(first.playerId)} against second ${avg(second.playerId)}", avg(first.playerId) + 0.06 + 1e-9 >= avg(second.playerId))
            }
            // Rookie of the Split: 22 or younger, a regular, no earlier split in a league of this level or higher.
            aw.firstOrNull { it.name.endsWith(SplitAwards.ROOKIE) }?.let { a ->
                val p = w.players[a.playerId]
                assertTrue("${c.name}: rookie ${p.handle} aged ${Dates.ageAt(p.birth, c.endDay)}", Dates.ageAt(p.birth, c.endDay) <= 23)
                assertTrue(regular(a.playerId))
                for (o in w.comps) if (o.id != c.id && o.titleId == c.titleId && o.leagueId >= 0 && o.split > 0 && o.startDay < c.startDay) {
                    val ol = w.leagues[o.leagueId]
                    if (!ol.academy && ol.tier <= lg.tier) assertEquals("${p.handle} played ${o.name} before", 0, o.pstats[p.id]?.gp ?: 0)
                }
                rookies++
            }
            // Most Improved Player: a regular of both splits whose average rating rose by 0.06 or more.
            aw.firstOrNull { it.name.endsWith(SplitAwards.IMPROVED) }?.let { a ->
                val prev = w.comps.filter { it.leagueId == c.leagueId && it.split > 0 && it.done && it.id != c.id && it.startDay < c.startDay }.maxByOrNull { it.startDay }
                assertTrue("${c.name}: most improved needs a previous split", prev != null); prev!!
                val before = (if (prev.stages.size >= 2) prev.stageRows(0) else emptyMap()).ifEmpty { HashMap(prev.pstats) }[a.playerId]
                assertTrue("${c.name}: most improved played the previous split", before != null && before.gp > 0); before!!
                assertTrue("${c.name}: a gain of 0.06 or more", avg(a.playerId) - before.r / before.gp >= 0.06 - 1e-9)
                improved++
            }
            // Coach of the Split: a staff award of a team of the split, on the coach's honours.
            aw.firstOrNull { it.name.endsWith(SplitAwards.COACH) }?.let { a ->
                assertTrue(a.staffId >= 0); assertEquals(-1, a.playerId)
                assertTrue("${c.name}: the coach's team played the split", a.teamId in c.teamIds)
                val s = w.staff[a.staffId]
                assertTrue("${s.name()}: the award among the coach's honours", Staffing.honours(w, s).any { it.label == a.name && it.compId == c.id })
                coaches++
            }
            // The news.
            assertTrue("${c.name}: awards news", w.news.any { it.title == "${lg.short} ${c.season} Split ${c.split} awards" })
        }
        println("Split awards: $withAwards splits, $allPro All-Pro places, $rookies rookies, $improved most improved, $coaches coaches")
        assertTrue("splits with awards: $withAwards of ${pro.size}", withAwards * 10 >= pro.size * 9)
        assertTrue(rookies > 0); assertTrue(improved > 0); assertTrue(coaches * 10 >= withAwards * 9)
        // Given once: a second call adds nothing.
        val n = w.awards.size
        for (c in splits) SplitAwards.give(w, c)
        assertEquals(n, w.awards.size)
        // Legacy points: small, from SplitAwards.pts, in a player's honours.
        val any = w.awards.first { it.playerId >= 0 && it.name.contains(SplitAwards.TEAMS[0]) && Levels.of(w, it) == Levels.TOP }
        assertEquals(1.0, Legacy.awardPts(w, any), 1e-9)
        assertTrue(Legacy.honours(w, w.players[any.playerId]).any { it.label == any.name && it.pts == 1.0 })
        assertEquals(2.5, Legacy.awardPts(w, Award(season, "lol", "LoL All-Pro Mid", any.playerId)), 1e-9) // the season All-Pro team keeps its points
        // A second division's award is worth a part of a top league's.
        val low = w.awards.first { it.playerId >= 0 && it.name.contains(SplitAwards.TEAMS[0]) && Levels.of(w, it) == Levels.LOWER }
        assertEquals(Levels.weight(Levels.LOWER), Legacy.awardPts(w, low), 1e-9)
        // A career of the first 22 Dec 2026 build, whose events named one All-Pro team (two with twelve teams or more): the
        // missing ones are added when it is opened, the same players as if they had been named on the day, and once.
        fun teamsOf(c: dev.uem.em.model.Competition) = w.awards.filter { it.compId == c.id && SplitAwards.isEventTeam(it.name) }
            .map { "${SplitAwards.eventTeam(it.name)} ${it.name.substringAfter("· ")} ${it.playerId} ${it.teamId} ${it.season}" }.sorted()
        val events = w.comps.filter { c -> c.done && c.titleId == "lol" && w.awards.any { it.compId == c.id && SplitAwards.isEventTeam(it.name) } }
        assertTrue("events with All-Pro teams", events.isNotEmpty())
        val named = events.associate { it.id to teamsOf(it) }
        val paid = w.awards.last().let { it.season.toString() + it.name + it.playerId }
        w.bonusAwards = w.awards.size - 1 // the last award's bonus is still to be paid
        for (c in events) {
            for (a in w.awards.filter { it.compId == c.id && SplitAwards.isEventTeam(it.name) }) {
                val team = SplitAwards.eventTeam(a.name); val at = w.awards.indexOf(a)
                if (team == 0) { w.awards[at] = Award(a.season, a.titleId, a.name.replace("All-Pro First Team ·", "All-Pro Team ·"), a.playerId, a.teamId, a.compId); continue }
                if (team == 1 && c.teamIds.size >= 12) continue
                w.awards.removeAt(at); if (at < w.bonusAwards) w.bonusAwards--
                w.players[a.playerId].awards.remove("${a.season} ${a.name}")
            }
        }
        val fewer = w.awards.size
        val added = SplitAwards.complete(w)
        println("All-Pro teams of ${events.size} events completed: $added places")
        assertEquals(fewer + added, w.awards.size); assertTrue(added > 0)
        for (c in events) assertEquals("${c.name}: the same teams as named on the day", named[c.id], teamsOf(c))
        assertEquals("completed once", 0, SplitAwards.complete(w))
        assertEquals("only the last award's bonus is left to pay", w.awards.size - 1, w.bonusAwards)
        assertEquals(paid, w.awards[w.bonusAwards].let { it.season.toString() + it.name + it.playerId })
        for (a in w.awards.filter { it.compId in named && SplitAwards.eventTeam(it.name) > 0 }) assertTrue("${a.name} on the player's list", "${a.season} ${a.name}" in w.players[a.playerId].awards)
        // The world stays consistent (no award twice, and the rest of the checks).
        val r = Invariants.world(w)
        assertTrue(r.violations.take(5).toString(), r.violations.isEmpty())
        // A save keeps the coach's award; an award saved before the field existed reads as a player's (-1).
        val coach = w.awards.first { it.staffId >= 0 }
        val back = ProtoBuf.decodeFromByteArray(Award.serializer(), ProtoBuf.encodeToByteArray(Award.serializer(), coach))
        assertEquals(coach.staffId, back.staffId); assertEquals(coach.name, back.name)
        assertEquals(-1, Award(2027, "lol", "x", 5).staffId)
    }
}
