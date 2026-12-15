package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.game.Advance
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.model.World
import org.junit.Assume
import org.junit.Test
import java.io.File

/**
 * A fingerprint of the world after its first national squad naming and after its first season end (UEM_STEPS_EQ=1),
 * written to build/steps-eq.txt. Run on two versions of the code, the files show whether a change to how those
 * days are run (one block, or steps) changed anything they do.
 */
class StepsEquivalenceProbeTest {
    private fun fingerprint(w: World): String {
        var h = 17L
        for (p in w.players) { h = h * 31 + p.id; h = h * 31 + p.teamId; h = h * 31 + (p.ca * 1000).toLong(); h = h * 31 + p.retiredSeason; h = h * 31 + p.nats().hashCode() }
        var t = 17L
        for (team in w.teams) { t = t * 31 + team.roster.hashCode(); t = t * 31 + team.staffIds.hashCode(); t = t * 31 + (team.elo * 1000).toLong(); t = t * 31 + team.squadFor; t = t * 31 + team.history.size }
        var s = 17L
        for (st in w.staff) { s = s * 31 + st.id; s = s * 31 + st.teamId; s = s * 31 + st.role.hashCode() }
        val news = w.news.takeLast(40).joinToString("|") { it.title }.hashCode()
        val squads = w.squads.joinToString("|") { "${it.teamId}:${it.players}:${it.coaches}" }.hashCode()
        return "day ${Dates.format(w.day)} season ${w.season} comps ${w.comps.size} fixtures ${w.fixtures.size} players ${w.players.size} staff ${w.staff.size} " +
            "teams ${w.teams.size} squads ${w.squads.size} news ${w.news.size} inbox ${w.inbox.size}\nplayers $h\nteams $t\nstaff $s\nlast news $news\nsquads $squads"
    }

    @Test
    fun fingerprints() {
        Assume.assumeTrue(System.getenv("UEM_STEPS_EQ") == "1")
        TestData.init(); BoxStore.clear()
        val w = WorldGen.create(TestData.source, "stepseq", "Q", Dates.day(2026, 11, 21))
        w.simDetail = "fast"
        val out = StringBuilder()
        var guard = 0
        while (guard++ < 400 && !(Advance.heavyDay(w)?.startsWith("National") ?: false)) Advance.run(w, 1)
        Advance.run(w, 1)
        out.append("after the first squad naming\n").append(fingerprint(w)).append("\n\n")
        guard = 0
        val season = w.season
        while (guard++ < 400 && w.season == season) Advance.run(w, 1)
        out.append("after the season end\n").append(fingerprint(w)).append("\n")
        println(out)
        File("build/steps-eq.txt").writeText(out.toString())
    }
}
