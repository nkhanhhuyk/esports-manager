package dev.uem.em

import dev.uem.em.comp.Formats
import dev.uem.em.core.Dates
import dev.uem.em.core.Rng
import dev.uem.em.game.Advance
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.titles.Catalogue
import dev.uem.em.ui.RuleBook
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Format changes take effect one season after they are announced: a review after this season's Worlds (the major
 * patch) changes next season's Worlds, never this one's; next season's Worlds is drawn with the new size and play-in;
 * the Rule changes tab lists the change under the year it applies to (and under the year it was announced, apart).
 */
class FormatTimingTest {
    @Test
    fun changesApplyTheSeasonAfter() {
        TestData.init(); BoxStore.clear()
        val w = WorldGen.create(TestData.source, "fmt-timing", "T", Dates.day(2026, 11, 21), titles = listOf("lol"))
        w.simDetail = "fast"
        val t = Catalogue.get("lol")
        val s0 = w.season
        fun worlds(season: Int) = w.comps.first { it.season == season && it.defKey == "lol:worlds" }
        fun playIn(season: Int) = w.comps.firstOrNull { it.season == season && it.defKey == "lol:worlds:playin" }
        // To the end of this season's Worlds (the major patch's review comes the day after its final).
        while (!worlds(s0).done) Advance.run(w, 7)
        val drawn0 = worlds(s0).teamIds.size
        val pi0 = playIn(s0)?.teamIds?.size ?: 0
        // The review: a new main-event size and a reshaped play-in, for next season.
        val tf = Formats.of(w, "lol")
        val made = ArrayList<dev.uem.em.model.FormatChange>()
        for (k in listOf("size:worlds", "playin:worlds", "pisize:worlds")) {
            var i = 0
            while (i < 12) { val c = Formats.force(w, t, k, Rng.of("timing-$k-$i")); i++; if (c != null) { made.add(c); break } }
        }
        assertTrue("some changes made: ${made.map { it.text }}", made.size >= 2)
        val ef = tf.events["worlds"]!!
        val wantMain = ef.size; val wantAdv = ef.playInAdvance; val wantKind = ef.playIn
        val out = StringBuilder("$s0 Worlds: $drawn0 teams, play-in $pi0 → changes for ${s0 + 1}: ${made.joinToString(" | ") { it.text }}\n")
        // This season's Worlds is not touched.
        assertEquals(drawn0, worlds(s0).teamIds.size)
        // Into next season: its calendar follows the new format.
        while (w.season == s0) Advance.run(w, 7)
        val main = worlds(s0 + 1)
        val pi = playIn(s0 + 1)
        if (wantKind.isNotEmpty()) {
            assertTrue("a play-in next season", pi != null)
            assertEquals("places through the play-in", wantAdv, main.entrants.first { it.startsWith("qual:${pi!!.id}:") }.substringAfterLast(':').toInt())
        }
        // Played out: the main event has the announced size.
        while (main.teamIds.isEmpty()) Advance.run(w, 7)
        out.appendLine("${s0 + 1} Worlds: ${main.teamIds.size} teams (want $wantMain), play-in ${pi?.teamIds?.size ?: 0} (${pi?.let { Formats.stagesText(it) }})")
        if (wantKind.isNotEmpty()) assertEquals("main event size as announced", wantMain, main.teamIds.size)
        // The Rule changes tab: in effect in the new season, announced (for later) in the old one.
        val inEffect = RuleBook.inEffect(w, main, s0 + 1).map { it.id }
        val announced = RuleBook.announcedFor(w, worlds(s0), s0).map { it.id }
        out.appendLine("in effect ${s0 + 1}: $inEffect; announced in $s0 for later: $announced; in effect $s0: ${RuleBook.inEffect(w, worlds(s0), s0).map { it.id }}")
        for (c in made) {
            assertTrue("${c.id} in effect in ${s0 + 1}", c.id in inEffect)
            assertTrue("${c.id} announced in $s0", c.id in announced)
            assertTrue("${c.id} not listed as in effect in $s0", c.id !in RuleBook.inEffect(w, worlds(s0), s0).map { it.id })
        }
        println(out)
    }
}

/**
 * The rule book's team count before an event is drawn (from its entry rules) matches the teams that then play it:
 * no event appears to shrink or grow between the announcement and the draw.
 */
class RuleBookCountTest {
    @Test
    fun countsBeforeTheDrawMatchTheDraw() = check(listOf("lol", "valorant", "mlbb"), 1, "rb-count")

    /** Every game, two seasons, with format reviews forced after the first season's world championships (opt-in: UEM_RULES_ALL=1). */
    @Test
    fun everyGameAfterFormatChanges() {
        if (System.getenv("UEM_RULES_ALL") == null) return
        check(listOf("lol", "valorant", "mlbb", "hok", "wildrift", "cs2", "dota2"), 2, "rb-all")
    }

    private fun check(titles: List<String>, seasons: Int, seed: String) {
        TestData.init(); BoxStore.clear()
        val w = WorldGen.create(TestData.source, seed, "R", Dates.day(2026, 11, 21), titles = titles)
        w.simDetail = "fast"
        val s0 = w.season
        val before = HashMap<Int, Int>()
        // As an older save sees it: events planned before the planned team count was kept.
        val legacy = HashMap<Int, Int>()
        fun note() { for (c in w.comps) if (c.season < s0 + seasons && c.teamIds.isEmpty() && c.stages.firstOrNull()?.teamIds.isNullOrEmpty()) {
            RuleBook.teamsOf(w, c)?.let { before[c.id] = it }
            val keep = c.plannedTeams; c.plannedTeams = 0
            RuleBook.teamsOf(w, c)?.let { legacy[c.id] = it }
            c.plannedTeams = keep
        } }
        val reviewed = HashSet<String>()
        val changes = StringBuilder()
        note()
        while (w.season < s0 + seasons) {
            Advance.run(w, 5); note()
            // The first season's world championship over: a review with several changes for the next season.
            if (seasons > 1) for (t in titles) if (t !in reviewed && w.season == s0 && w.comps.any { it.season == s0 && it.titleId == t && it.tier == dev.uem.em.model.CompTier.WORLDS && it.done }) {
                reviewed.add(t)
                val made = Formats.evolve(w, Catalogue.get(t), Rng.of("rb-review-$t"), force = 5, ahead = false)
                changes.appendLine("$t: ${made.joinToString(" | ")}")
            }
        }
        val bad = ArrayList<String>()
        var checked = 0
        for ((id, n) in before) {
            val c = w.comps[id]
            if (c.teamIds.isEmpty() || c.name.endsWith("(cancelled)")) continue
            checked++
            if (c.teamIds.size != n) bad.add("${c.name}: rule book $n, drawn ${c.teamIds.size} (${c.entrants})")
        }
        val oldBad = legacy.filter { (id, n) -> val c = w.comps[id]; c.teamIds.isNotEmpty() && !c.name.endsWith("(cancelled)") && c.teamIds.size != n }
            .map { (id, n) -> "${w.comps[id].name}: rule book $n, drawn ${w.comps[id].teamIds.size} (${w.comps[id].entrants})" }
        println("changes:\n$changes")
        println("checked $checked events; mismatches ${bad.size}:\n" + bad.joinToString("\n") + "\nolder saves: ${oldBad.size} mismatches:\n" + oldBad.joinToString("\n"))
        assertTrue("checked some events", checked > 20)
        // Withdrawn or declined teams can leave an event a team short; not more than a few in a season.
        assertTrue("rule book counts match the draw (${bad.size} of $checked differ)", bad.size <= maxOf(2, checked / 20))
        assertTrue("older saves' counts match the draw (${oldBad.size})", oldBad.size <= maxOf(3, checked / 15))
    }
}
