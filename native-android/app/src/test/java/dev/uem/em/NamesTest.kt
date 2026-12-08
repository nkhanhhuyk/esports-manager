package dev.uem.em

import dev.uem.em.core.Rng
import dev.uem.em.data.GameData
import dev.uem.em.data.NameBank
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Fictional names come from each country's own pools (every country and territory has a mix), combine first, middle and
 * double-barrelled names, put the family name first where the person's tradition does, and in-game names are varied
 * and unique. Prints samples per country.
 */
class NamesTest {
    @Test
    fun everyCountryHasItsOwnNames() {
        TestData.init()
        assertTrue("name bank loaded", NameBank.loaded)
        val rng = Rng.of("names-test")
        val out = StringBuilder()
        for (c in GameData.countries.values.sortedBy { it.code }) {
            val names = (1..400).map { GameData.personName(rng, c.code) }
            assertTrue("${c.code} names", names.all { it.first.isNotBlank() && it.second.isNotBlank() })
            val distinct = names.toSet().size
            assertTrue("${c.code}: varied (${distinct} of 400)", distinct >= 300)
            out.appendLine("${c.code} ${c.name}: " + names.take(6).joinToString("; ") { (f, l) -> if (GameData.isEastern(c.code, l)) "$l $f" else "$f $l" })
        }
        // Patterns: middle names, two surnames, hyphenated names.
        val es = (1..2000).map { GameData.personName(rng, "ES") }
        assertTrue("Spanish two surnames", es.count { it.second.contains(' ') } > 600)
        val fr = (1..2000).map { GameData.personName(rng, "FR") }
        assertTrue("French compound first names", fr.count { it.first.contains('-') } > 100)
        val us = (1..2000).map { GameData.personName(rng, "US") }
        assertTrue("American middle names", us.count { it.first.contains(' ') } > 150)
        val ru = (1..2000).map { GameData.personName(rng, "RU") }
        assertTrue("Russian patronymics", ru.count { it.first.contains(Regex("(ovich|evich|ovna|evna|ichna)$")) } > 100)
        // Gendered surnames match the first name: Ivanova with a female name, never with a male one.
        val femaleRu = setOf("Anastasia", "Maria", "Daria", "Anna", "Polina", "Sofia", "Alina", "Yulia", "Olga", "Irina")
        assertTrue("Russian female surnames", ru.filter { it.first.substringBefore(' ') in femaleRu }.all { it.second.endsWith("a") || it.second.endsWith("aya") || !it.second.matches(Regex(".*(ov|ev|in)$")) })
        // Icelandic: -son / -dóttir.
        assertTrue("Icelandic patronymics", (1..300).map { GameData.personName(rng, "IS") }.count { it.second.endsWith("son") || it.second.endsWith("dóttir") } > 250)
        // Family name first: everyone in Korea; Chinese Malaysians but not Malay Malaysians; nobody in the United States.
        assertTrue((1..200).all { val (_, l) = GameData.personName(rng, "KR"); GameData.isEastern("KR", l) })
        val my = (1..2000).map { GameData.personName(rng, "MY") }
        val myEast = my.count { GameData.isEastern("MY", it.second) }
        assertTrue("some Chinese Malaysian names family-first ($myEast)", myEast in 200..900)
        assertFalse(GameData.isEastern("MY", "Rahman"))
        assertTrue(GameData.isEastern("MY", "Lee"))
        assertFalse("Asian-American names in American order", GameData.isEastern("US", "Kim"))
        assertTrue("Singapore: Chinese names family-first", GameData.isEastern("SG", "Tan"))
        assertFalse("Singapore: Malay names given-name first", GameData.isEastern("SG", "Rahman"))
        // Older saves' names keep their order.
        assertTrue(GameData.isEastern("CN", "Wang") && GameData.isEastern("JP", "Sato") && !GameData.isEastern("BR", "Silva"))

        // In-game names: unique, varied, mostly plain letters and digits, flavoured by country.
        val used = HashSet<String>()
        val handles = ArrayList<String>()
        for (i in 0 until 6000) {
            val nat = listOf("KR", "CN", "US", "BR", "RU", "VN", "PH", "DE", "SE", "TR", "JP", "SA")[i % 12]
            val (f, l) = GameData.personName(rng, nat)
            handles.add(GameData.makeHandle(rng, used, nat, f, l))
        }
        assertEquals("unique", handles.size, handles.map { it.lowercase() }.toSet().size)
        assertTrue("short enough", handles.all { it.length in 2..14 })
        assertTrue("letters, digits and the odd hyphen", handles.all { it.matches(Regex("[A-Za-z0-9-]+")) })
        val lower = handles.count { it == it.lowercase() && it.any { ch -> ch.isLetter() } }
        val digits = handles.count { it.any(Char::isDigit) }
        out.appendLine("IGNs: ${lower * 100 / handles.size}% lower case, ${digits * 100 / handles.size}% with digits; e.g. " + handles.shuffled(java.util.Random(3)).take(80).joinToString(", "))
        assertTrue("some lower case", lower > handles.size / 20)
        assertTrue("some digits", digits > handles.size / 30)
        println(out)
    }
}
