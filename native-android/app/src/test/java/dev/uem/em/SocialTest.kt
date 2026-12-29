package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.game.Advance
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Social
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Fan social media: every network has posts about this world's results, matches to come, transfers and patches; the same each time. */
class SocialTest {
    @Test
    fun fansTalkAboutWhatHappens() {
        TestData.init(); BoxStore.clear()
        val w = WorldGen.create(TestData.source, "social", "S", Dates.day(2026, 11, 21))
        Advance.run(w, 62)
        val t0 = System.nanoTime()
        val feed = Social.feed(w, null)
        val ms = (System.nanoTime() - t0) / 1e6
        val sb = StringBuilder("feed: ${feed.size} posts in %.0f ms\n".format(ms))
        for (pf in Social.PLATFORMS) {
            val mine = feed.filter { it.platform == pf }
            sb.appendLine("${Social.PLATFORM_NAME[pf]}: ${mine.size} posts, tones ${mine.groupingBy { Social.toneLabel(it.tone) }.eachCount()}")
            for (p in mine.take(3)) sb.appendLine("  [${p.author.handle}] ${p.title ?: ""} ${p.text}  (${p.comments.size} comments)")
            assertTrue("$pf has posts", mine.isNotEmpty())
        }
        val tones = feed.map { Social.toneLabel(it.tone) }.toSet()
        for (needed in listOf("Reactions", "Ratings", "Debates", "Appreciation", "Overreactions", "Predictions", "News")) assertTrue("tone $needed in $tones", needed in tones)
        assertTrue(feed.any { it.ratings.isNotEmpty() } && feed.any { it.poll.isNotEmpty() })
        // Comment threads argue: some comments have replies.
        assertTrue(feed.any { p -> p.comments.any { it.replies.isNotEmpty() } })
        // Posts are about real events: post-match threads name the series' teams.
        val pm = feed.first { it.key.startsWith("pm") }
        assertTrue(pm.teams.all { id -> pm.title!!.contains(w.teams[id].short) })
        // The same world gives the same feed.
        val again = Social.feed(w, null)
        assertEquals(feed.map { it.key + it.text + it.score }, again.map { it.key + it.text + it.score })
        // No guesses about anyone's gender, no unfilled templates.
        val all = feed.flatMap { p -> listOf(p.title ?: "", p.text) + p.comments.flatMap { c -> listOf(c.text) + c.replies.map { it.text } } }
        val bad = all.filter { Regex("""\b(he|his|him|she|her)\b""", RegexOption.IGNORE_CASE).containsMatchIn(it) || it.contains("null") || it.contains("\${") }
        assertTrue("bad texts: ${bad.take(5)}", bad.isEmpty())
        // A hero can be played by both teams of a series: it still is in no more games than there were ("in 4 of 2 maps here").
        val shares = all.flatMap { Regex("""(\d+) of (\d+) (?:games|maps) here""").findAll(it).map { m -> m.groupValues[1].toInt() to m.groupValues[2].toInt() } }
        assertTrue("shares of a series: $shares", shares.isNotEmpty() && shares.all { (n, of) -> n in 2..of })
        // Different series are talked about differently: few comments repeat word for word across post-match threads.
        val pmtComments = feed.filter { it.key.startsWith("pm") }.flatMap { p -> p.comments.map { it.text } }
        val repeats = pmtComments.size - pmtComments.toSet().size
        println("post-match threads: ${feed.count { it.key.startsWith("pm") }}, comments ${pmtComments.size}, repeated word for word $repeats")
        assertTrue("comments repeat across threads: $repeats of ${pmtComments.size}", pmtComments.isNotEmpty() && repeats * 10 <= pmtComments.size)
        // Nowhere in the feed is a comment or reply written twice word for word, and the phrasings
        // themselves (names and numbers masked) vary: most comments use a phrasing no other comment uses.
        fun flat(cs: List<Social.Comment>): List<String> = cs.flatMap { listOf(it.text) + flat(it.replies) }
        val every = feed.flatMap { flat(it.comments) }
        val twice = every.groupingBy { it }.eachCount().filter { it.value > 1 }
        assertTrue("comments written twice: ${twice.entries.take(5)}", twice.isEmpty())
        val names = (w.teams.map { it.short } + w.teams.map { it.name } + w.players.map { it.handle }).filter { it.length >= 2 }.sortedByDescending { it.length }
        val nameRx = Regex("\\b(" + names.take(4000).joinToString("|") { Regex.escape(it) } + ")\\b")
        fun skeleton(t: String) = nameRx.replace(t, "#").replace(Regex("[0-9][0-9.,:/–-]*"), "9").lowercase()
        val sk = every.map(::skeleton)
        val counts = sk.groupingBy { it }.eachCount()
        val unique = sk.count { counts[it] == 1 }
        println("feed comments: ${every.size}, phrasings used once: $unique; most repeated: " + counts.entries.sortedByDescending { it.value }.take(6).joinToString(" | ") { "${it.value}× ${it.key.take(60)}" })
        assertTrue("phrasings repeat: only $unique of ${every.size} are unique", unique * 10 >= every.size * 6)
        // A game filter and a team filter narrow the feed.
        val lol = Social.feed(w, "lol")
        assertTrue(lol.isNotEmpty() && lol.all { it.titleId == "lol" })
        // A team that played recently (from a post-match thread).
        val team = w.teams[pm.teams[0]]
        val mine = Social.feed(w, null, setOf(team.id))
        val off = mine.filter { team.id !in it.teams && it.teams.isNotEmpty() }
        assertTrue("team feed: ${mine.size} posts, not about ${team.short}: ${off.take(3).map { it.key + " " + it.text }}", mine.isNotEmpty() && off.isEmpty())
        println(sb); java.io.File("build/social.txt").writeText(sb.toString())
        // A knockout keeps no table, the rows of its stage stay at 0–0: the thread of such a series tells no record.
        val series = w.fixtures[pm.key.removePrefix("pm").toInt()]
        assertTrue("a record from the table: ${pm.text}", Regex(""": \d+–\d+ in """).containsMatchIn(pm.text))
        w.comps[series.compId].stages[series.stageIdx].standings.forEach { it.w = 0; it.l = 0 }
        val silent = Social.feed(w, null).first { it.key == pm.key }
        assertTrue("no record: ${silent.text}", " in " !in silent.text.lines().last())
        assertTrue("feed took $ms ms", ms < 3000)
    }
}
