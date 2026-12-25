package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.game.Advance
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Extras
import dev.uem.em.mgmt.Nations
import dev.uem.em.mgmt.Social
import dev.uem.em.mgmt.Staffing
import dev.uem.em.sim.Lineups
import dev.uem.em.titles.Catalogue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * National teams: squads named in a window before each event, only players of the nationality, each
 * in a main or second position, coaches from the nation, empty again after the event; seasons abroad
 * count toward a nationality (five earn it) and never make a player eligible before; club lineups never
 * put a player out of position when someone plays it.
 */
class NationsTest {
    /**
     * A work visa is for the country of a player's club: who waits for one plays for their nation meanwhile. (In April 2027 Belarus put a
     * bot laner at support: its support had just joined a club abroad, was named in the squad and left out of the lineup.)
     */
    @Test
    fun aVisaForTheClubKeepsNobodyFromTheirNation() {
        TestData.init()
        val w = dev.uem.em.model.World("visa", "Visa", 9_900, 2027, listOf("lol"))
        val roles = Catalogue.get("lol").lineup
        fun player(id: Int, role: String, second: String) = dev.uem.em.model.Player(id, "A", "B", "p$id", Dates.day(2005, 1, 1), "BY", "lol", listOf(role, second), dev.uem.em.model.Skills(86).also { it.fill(60.0) }, DoubleArray(3))
        for ((i, r) in roles.withIndex()) w.players.add(player(i, r, roles[(i + 1) % roles.size]))
        w.players.add(player(5, "bot", "top"))
        w.day = Dates.day(2027, 4, 2)
        val support = w.players[roles.indexOf("support")]
        support.visaUntil = w.day + 9
        val club = dev.uem.em.model.Team(0, 0, "lol", "Club", "C", "HK").also { it.roster.addAll(0..5) }
        val nation = dev.uem.em.model.Team(1, 1, "lol", "Belarus", "BLR", "EU").also { it.roster.addAll(0..5); it.nationalOf = "BY" }
        w.teams.add(club); w.teams.add(nation)
        assertTrue("not for the club yet", support.id !in Lineups.auto(w, club))
        assertEquals("everybody at their own position for the nation", roles, Lineups.auto(w, nation).map { w.players[it].roles[0] })
        support.injuryUntil = w.day + 3
        assertTrue("an injury keeps them out of both", support.id !in Lineups.auto(w, nation))
    }

    @Test
    fun squadsNamedBeforeTheEventAndEmptyAfter() {
        TestData.init(); BoxStore.clear()
        val w = WorldGen.create(TestData.source, "nations", "N", Dates.day(2026, 11, 21))
        w.simDetail = "fast"
        // Before any event: no national squads.
        assertTrue("no squads at the start", w.teams.filter { it.nationalOf.isNotEmpty() }.all { it.roster.isEmpty() })
        var guard = 0
        while (w.squads.isEmpty() && guard++ < 200) Advance.run(w, 1)
        assertTrue("a squad was named", w.squads.isNotEmpty())
        val first = w.squads.first()
        val c = w.comps[first.compId]
        println("first squads named on ${Dates.format(w.day)} for ${c.name} (starts ${Dates.format(c.startDay)}): ${w.squads.size} recorded")
        assertTrue("named before the event starts", c.startDay - w.day in 0..Nations.SELECT_DAYS && c.status == 0)
        val named = w.teams.filter { it.nationalOf.isNotEmpty() && it.squadFor >= 0 }
        var outOfPos = 0; var slots = 0; var foreignCoach = 0; var withCoach = 0
        for (team in named) {
            val t = Catalogue.get(team.titleId)
            for (pid in team.roster) {
                val p = w.players[pid]
                assertTrue("${p.handle} (${p.nats()}) plays for ${team.name}", team.nationalOf in p.nats())
            }
            for ((i, pid) in team.lineup.withIndex()) {
                if (pid < 0) continue
                slots++
                val p = w.players[pid]
                if (p.roles[0] != t.lineup[i] && p.roles.getOrNull(1) != t.lineup[i]) outOfPos++
            }
            Staffing.members(w, team).firstOrNull { it.role == "head-coach" }?.let { hc -> withCoach++; if (hc.nat != team.nationalOf) foreignCoach++ }
        }
        println("${named.size} squads: $outOfPos of $slots lineup places out of position; head coaches $withCoach ($foreignCoach foreign)")
        assertEquals("nobody out of position in a national lineup", 0, outOfPos)
        assertEquals("every nation has a head coach", named.size, withCoach)
        val coachIds = named.flatMap { tm -> Staffing.members(w, tm).filter { it.role == "head-coach" }.map { it.id } }
        assertEquals("one national job per coach", coachIds.size, coachIds.toSet().size)
        val sp = w.squads.first { it.notes.isNotEmpty() }
        println("${w.teams[sp.teamId].name}: " + sp.players.indices.joinToString("; ") { "${w.players[sp.players[it]].handle} — ${sp.notes[it]}" } + " | coach " + sp.coachNotes.joinToString())
        assertTrue("every pick has a reason", sp.notes.size == sp.players.size && sp.notes.all { it.isNotBlank() })
        assertTrue("in the news", w.news.any { it.title.contains("name their") })
        assertTrue("on social media", Social.feed(w, null).any { it.title?.startsWith("[Squad]") == true || it.text.contains(" name their ") })
        // Play the event out: the squads step down, the history keeps them.
        guard = 0
        while (!c.done && guard++ < 60) Advance.run(w, 1)
        val played = c.teamIds.map { w.teams[it] }.filter { it.nationalOf.isNotEmpty() }
        assertTrue("event over", c.done)
        assertTrue("squads step down after the event", played.all { it.roster.isEmpty() && it.squadFor == -1 })
        assertTrue("the history keeps the squads", played.all { tm -> tm.history.any { it.compId == c.id && it.roster.isNotEmpty() } })
        // Nobody of another nationality ever played for a national team (no day stand-ins from elsewhere either).
        val foreign = w.players.filter { p -> p.stats.any { s -> w.teams.getOrNull(s.teamId)?.nationalOf?.let { n -> n.isNotEmpty() && n !in p.nats() } == true } }
        assertTrue("foreign players in national teams: " + foreign.take(5).joinToString { it.handle }, foreign.isEmpty())
    }

    @Test
    fun fiveSeasonsAbroadEarnANationality() {
        TestData.init(); BoxStore.clear()
        val w = WorldGen.create(TestData.source, "residency", "R", Dates.day(2026, 11, 21))
        val lpl = w.teams.first { it.name == "BILIBILI GAMING" && it.titleId == "lol" }
        val lck = w.teams.first { it.titleId == "lol" && it.active && it.nationalOf.isEmpty() && it.kind.isEmpty() && w.orgs[it.orgId].country == "KR" }
        val kr = w.players.first { it.titleId == "lol" && it.nat == "KR" && it.nat2.isEmpty() && it.natMore.isEmpty() && it.teamId >= 0 && it.teamId != lck.id }
        fun moveTo(team: dev.uem.em.model.Team) { w.teams.getOrNull(kr.teamId)?.roster?.remove(kr.id); kr.teamId = team.id; team.roster.add(kr.id) }
        moveTo(lpl)
        val season0 = w.season
        repeat(3) { w.season++; Extras.residency(w) }
        assertTrue("three seasons in China: still Korean only", "CN" !in kr.nats())
        assertTrue("an import in the LPL until naturalised", dev.uem.em.mgmt.Imports.isImport(w, kr, lpl))
        val china = Extras.nationalTeam(w, "lol", "CN")
        Nations.select(w, china, -1)
        assertTrue("not called up by China", kr.id !in china.roster)
        // Leaving pauses the count, coming back continues it: nothing starts over.
        moveTo(lck)
        repeat(2) { w.season++; Extras.residency(w) }
        assertEquals(3, dev.uem.em.mgmt.Naturalise.seasonsIn(kr, "CN"))
        moveTo(lpl)
        w.season++; Extras.residency(w)
        assertEquals(4, dev.uem.em.mgmt.Naturalise.seasonsIn(kr, "CN"))
        assertTrue("four seasons in China (not in a row): not yet", "CN" !in kr.nats())
        w.season++; Extras.residency(w)
        println("naturalised in China after ${dev.uem.em.mgmt.Naturalise.seasonsIn(kr, "CN")} seasons (${w.season - season0} in all): ${kr.nats()} · ${kr.natSeasons} · ${kr.natVia}")
        assertTrue("naturalised in China after the fifth season there", "CN" in kr.nats())
        assertEquals("naturalised in ${w.season}", dev.uem.em.mgmt.Naturalise.how(kr, "CN"))
        assertTrue("no longer an import in the LPL", !dev.uem.em.mgmt.Imports.isImport(w, kr, lpl))
        assertEquals(Extras.NATURALISE_YEARS, dev.uem.em.mgmt.Naturalise.SEASONS)

        // Older saves: a nationality that residency had become (three straight seasons) is residency again, and the
        // seasons the save counted carry into the new count (they never make a player local on their own any more).
        val old = w.players.first { it.titleId == "lol" && it.nat == "KR" && it.nat2.isEmpty() && it.natMore.isEmpty() && it.id != kr.id && it.natSeasons.isEmpty() }
        old.nat2 = "US"; old.resCountry = "US"; old.resYears = 3; w.natFix = 0
        val res = w.players.first { it.titleId == "lol" && it.nat == "BR" && it.nat2.isEmpty() && it.natMore.isEmpty() && it.natSeasons.isEmpty() }
        res.residency = "PT"
        // The levels before the clubs' countries (level 3 counts every season again from the clubs: ClubCountryTest).
        Nations.migrate(w, upTo = 2)
        assertEquals(2, w.natFix)
        assertTrue("older saves: residency again", old.nat2.isEmpty() && old.residency == "US")
        assertEquals(3, dev.uem.em.mgmt.Naturalise.seasonsIn(old, "US"))
        assertEquals(3, dev.uem.em.mgmt.Naturalise.seasonsIn(res, "PT"))
        // Up to five nationalities, and no cap-tying: every one of them is a nation the player may represent.
        val star = w.players.filter { it.titleId == "lol" && it.nat == "KR" && !it.retired && it.teamId >= 0 }.maxBy { it.ca }
        for (c in listOf("CN", "US", "VN", "BR", "FR", "DE")) star.addNat(c)
        assertEquals("five at most", dev.uem.em.model.MAX_NATS, star.nats().size)
        assertTrue(star.nats().all { Nations.eligible(w, star, it, null) })
        // One national squad at a time: a player named by one of their nations is not named by another for the same event.
        val ev = w.comps.first { !it.done && it.titleId == "lol" }
        val korea = Extras.nationalTeam(w, "lol", "KR")
        Nations.select(w, korea, ev.id, announce = false)
        val other = star.nats().drop(1).map { Extras.nationalTeam(w, "lol", it) }
        for (tm in other) Nations.select(w, tm, ev.id, announce = false)
        val squads = (listOf(korea) + other).count { star.id in it.roster }
        println("${star.handle} (${star.nats()}): in $squads squad(s); Korea picked: ${star.id in korea.roster}")
        assertTrue("in one squad at most", squads <= 1)
        // After the event the player may play for another of their nations (no cap-tying).
        Nations.stepDown(w, korea, -1)
        for (tm in other) Nations.stepDown(w, tm, -1)
        assertTrue("free to represent another nation later", Nations.busy(w, "lol", -1).none { it == star.id } && Nations.eligible(w, star, "US", null))
    }

    @Test
    fun clubLineupsKeepPositions() {
        TestData.init(); BoxStore.clear()
        val w = WorldGen.create(TestData.source, "lineups", "L", Dates.day(2026, 11, 21))
        var out = 0; var slots = 0; var avoidable = 0
        for (team in w.teams.filter { it.active && it.nationalOf.isEmpty() }) {
            val t = Catalogue.get(team.titleId)
            val lu = dev.uem.em.sim.Lineups.auto(w, team)
            for ((i, pid) in lu.withIndex()) {
                if (pid < 0) continue
                slots++
                val p = w.players[pid]
                if (p.roles[0] == t.lineup[i] || p.roles.getOrNull(1) == t.lineup[i]) continue
                out++
                // Out of position although someone on the roster (not in the lineup, not kept out by the import limit) plays it.
                val cap = dev.uem.em.mgmt.Imports.cap(w, team)
                val imports = lu.count { it >= 0 && dev.uem.em.mgmt.Imports.isImport(w, w.players[it], team) }
                if (team.roster.map { w.players[it] }.any { it.id !in lu && dev.uem.em.sim.Lineups.available(w, it) && (it.roles[0] == t.lineup[i] || it.roles.getOrNull(1) == t.lineup[i]) &&
                        !(cap >= 0 && imports >= cap && dev.uem.em.mgmt.Imports.isImport(w, it, team)) }) avoidable++
            }
        }
        println("club lineups: $out of $slots places out of position, $avoidable avoidable")
        assertEquals("never out of position when a roster player plays the position", 0, avoidable)
    }
}
