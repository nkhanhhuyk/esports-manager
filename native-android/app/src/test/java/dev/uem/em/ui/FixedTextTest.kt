package dev.uem.em.ui

import dev.uem.em.TestData
import dev.uem.em.core.Dates
import dev.uem.em.gen.WorldGen
import dev.uem.em.titles.Catalogue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Every sentence and label of more than one word in the app's own code, read as a page reads it in a new career of all seven games: a
 * word of theirs that is also somebody's name ("Flash assists", "Hall of Fame", "Scout the solo queue") must not open that page. What
 * fails here belongs in data/Words.kt (a word that is never a name, or a phrase read as a whole).
 */
class FixedTextTest {
    /** Lists of names of the games themselves and of generated names, shown as names and not as sentences; the game library, whose pages have no such links; the linker. */
    private val lists = setOf("MapForge.kt", "Meta.kt", "Neutrals.kt", "Runes.kt", "Items.kt", "GameData.kt", "Weapons.kt", "Words.kt", "Cities.kt", "ClubHomes.kt", "RealNames.kt", "NameBank.kt",
        "AiArt.kt", "GenLogos.kt", "Abilities.kt", "Plays.kt", "ShooterRound.kt", "Formats.kt", "WorldGen.kt", "Catalogue.kt", "PastTeams.kt", "LibraryUi.kt", "Links.kt")
    /** Clubs that a sentence really means. */
    private val meant = setOf("NAVI", "Team Liquid", "SK Telecom T1", "Moscow Five")

    @Test
    fun sentencesOfTheAppNameNobody() {
        TestData.init()
        val w = WorldGen.create(TestData.source, "fixedtexts", "Fixed", Dates.day(2026, 12, 25), titles = Catalogue.IDS)
        Links.forget()
        val texts = LinkedHashMap<String, String>()
        File("src/main/java").walkTopDown().filter { it.extension == "kt" && it.name !in lists }.sortedBy { it.name }.forEach { f ->
            for (s in strings(f.readText())) if (' ' in s.trim() && s.count { it.isLetter() } > 3) texts.putIfAbsent(s, f.name)
        }
        assertTrue("the app's sentences: ${texts.size}", texts.size > 5000)
        val wrong = texts.flatMap { (s, f) ->
            Links.find(w, s).filter { it.third is Links.P || it.third is Links.S || it.third is Links.T || it.third is Links.O }.map { s.substring(it.first, it.second) }.filter { it !in meant }.map { "$it in $f: ${s.take(90)}" }
        }
        assertEquals("words of the app that open somebody's page", "", wrong.joinToString("\n"))
    }

    /** The text literals of a source file; what a template fills in is a number here. */
    private fun strings(t: String): List<String> {
        val out = ArrayList<String>()
        fun string(from: Int): Int {
            val b = StringBuilder(); var j = from + 1
            while (j < t.length) when {
                t[j] == '\\' -> { b.append(when (t.getOrNull(j + 1)) { 'n', 't' -> ' '; 'u' -> { j += 4; ' ' }; else -> t.getOrNull(j + 1) }); j += 2 }
                t[j] == '"' -> { out.add(b.toString()); return j + 1 }
                t[j] == '\n' -> return j
                t.startsWith("\${", j) -> {
                    var depth = 1; j += 2
                    while (j < t.length && depth > 0) { if (t[j] == '"') { j = string(j); continue }; if (t[j] == '{') depth++ else if (t[j] == '}') depth--; j++ }
                    b.append('3')
                }
                t[j] == '$' && t.getOrNull(j + 1)?.let { it.isLetter() || it == '_' } == true -> { j++; while (t[j].isLetterOrDigit() || t[j] == '_') j++; b.append('3') }
                else -> b.append(t[j++])
            }
            return j
        }
        var i = 0
        while (i < t.length) i = when {
            t.startsWith("//", i) -> t.indexOf('\n', i).let { if (it < 0) t.length else it }
            t.startsWith("/*", i) -> t.indexOf("*/", i) + 2
            t.startsWith("\"\"\"", i) -> t.indexOf("\"\"\"", i + 3) + 3
            t[i] == '\'' -> t.indexOf('\'', i + if (t.getOrNull(i + 1) == '\\') 3 else 2) + 1
            t[i] == '"' -> string(i)
            else -> i + 1
        }
        return out
    }
}
