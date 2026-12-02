package dev.uem.em

import dev.uem.em.comp.Formats
import dev.uem.em.comp.Season
import dev.uem.em.core.Dates
import dev.uem.em.game.Advance
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.model.CompTier
import dev.uem.em.ui.RuleBook
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Every game's world championship opens with a play-in (a wildcard in MLBB and Dota 2) by default: planned, played
 * before the main event, its top teams (and only they) go on to the main event, which keeps its size; the play-in has
 * its own MVP; the rule book lists it; an older save gets it announced; the organisers can drop it later.
 */
class WorldPlayInTest {
    @Test
    fun everyGameHasAWorldPlayIn() {
        TestData.init(); BoxStore.clear()
        val w = WorldGen.create(TestData.source, "worldpi", "P", Dates.day(2026, 11, 21))
        w.simDetail = "fast"
        val season = w.season
        val out = StringBuilder()
        for (id in w.titles) {
            val main = w.comps.firstOrNull { it.season == season && it.defKey == "$id:worlds" }
            assertNotNull("$id: a world championship", main); main!!
            val pi = w.comps.firstOrNull { it.season == season && it.defKey == "$id:worlds:playin" }
            assertNotNull("$id: a play-in for ${main.name}", pi); pi!!
            assertTrue("$id: named ${Formats.playInLabel(id)}", pi.name.endsWith(Formats.playInLabel(id)) && pi.stages.all { it.name.startsWith(Formats.playInLabel(id)) })
            assertTrue("$id: played before the main event", pi.startDay < main.startDay)
            assertTrue("$id: the main event takes its top teams", main.entrants.any { it.startsWith("qual:${pi.id}:") })
            out.appendLine("$id: ${pi.name} ${pi.entrants} → ${main.entrants.last()} | ${Formats.stagesText(pi)}")
        }
        while (w.season == season) Advance.run(w, 30)
        for (id in w.titles) {
            val main = w.comps.first { it.season == season && it.defKey == "$id:worlds" }
            val pi = w.comps.first { it.season == season && it.defKey == "$id:worlds:playin" }
            val adv = main.entrants.first { it.startsWith("qual:${pi.id}:") }.substringAfterLast(':').toInt()
            assertTrue("$id: both played", pi.done && main.done)
            assertTrue("$id: the play-in has more teams than places (${pi.teamIds.size} for $adv)", pi.teamIds.size > adv)
            assertTrue("$id: its top $adv in the main event", pi.placements.take(adv).all { it in main.teamIds })
            assertTrue("$id: its others not", pi.placements.drop(adv).none { it in main.teamIds })
            assertEquals("$id: nobody twice in the main event", main.teamIds.size, main.teamIds.toSet().size)
            assertTrue("$id: a play-in MVP", pi.mvp >= 0)
            val lines = RuleBook.lines(w, listOf(main))
            assertTrue("$id: the rule book lists the play-in", lines.any { it.key == "pi:teams" } && lines.any { it.key.startsWith("stage:pi:") })
            out.appendLine("$id: ${pi.teamIds.size} teams → ${pi.placements.take(adv).map { w.teams[it].short }} to ${main.name} (${main.teamIds.size} teams); MVP ${w.players[pi.mvp].handle}")
        }
        // An older save (no default applied yet): the play-in comes with the next calendar, announced.
        val tf = Formats.of(w, "lol")
        tf.worldPlayIn = false; tf.events.remove("worlds"); tf.seeds.clear()
        val first = w.comps.size
        Season.plan(w, w.season + 1)
        val next = w.comps.drop(first)
        assertTrue("LoL next season has its play-in", next.any { it.defKey == "lol:worlds:playin" })
        assertTrue("announced", tf.log.any { it.kind == "playin+" && it.season == w.season + 1 })
        assertTrue(next.filter { it.tier == CompTier.WORLDS && it.titleId == "lol" }.size == 1)
        println(out)
    }
}
