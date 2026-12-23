package dev.uem.em.ui

import dev.uem.em.TestData
import dev.uem.em.core.Dates
import dev.uem.em.data.Words
import dev.uem.em.gen.WorldGen
import org.junit.Assert.assertEquals
import org.junit.Test

/** Sentences link the people and clubs they name, not the ordinary words, heroes, maps and places that a player's name can also be. */
class LinkWordsTest {
    @Test
    fun wordsAreNoNames() {
        TestData.init()
        val w = WorldGen.create(TestData.source, "linkwords", "Words", Dates.day(2026, 11, 21))
        val taken = w.players.filter { !it.real && it.handle.lowercase() in Words.reserved }.map { it.handle }
        assertEquals("generated players named like a word of the game", emptyList<String>(), taken)

        // An older career's players may have such names.
        val names = listOf("They", "beat", "Beat", "Viktor", "Mirage", "Chi", "Atlas", "Roamer", "Rift", "SEN", "Huifan", "Smoky")
        val free = w.players.filter { !it.real && it.teamId >= 0 }.take(names.size)
        free.forEachIndexed { i, p -> p.handle = names[i] }
        val coach = w.staff.first { it.teamId >= 0 && it.handle.isEmpty() && it.first.isNotBlank() && it.last.isNotBlank() }
        // A club whose short name is also a position's ("LRK" is the lurker).
        val club = w.teams.first { it.active && it.titleId == "cs2" }.also { it.short = "LRK" }
        fun named(text: String, help: Boolean = false) = Links.find(w, text, help).map { (a, b, t) -> text.substring(a, b) to t }
        fun words(text: String, help: Boolean = false) = named(text, help).map { it.first }
        assertEquals(emptyList<String>(), words("They led the unsigned Roamer field and can beat a stronger side."))
        assertEquals(listOf("Beat"), words("Beat joins the squad for $24K a month."))
        assertEquals(listOf("Smoky"), words("Smoky: 13/0/6 on Viktor against them, game 1 of the final, won"))
        assertEquals(emptyList<String>(), words("38 kills, 2 clutches (Mirage) · Viktor: nerfed, cooldowns lengthened"))
        assertEquals(listOf("Viktor"), words("Viktor signs a new contract."))
        assertEquals(emptyList<String>(), words("Minor patch Wild Rift 27.1, played in Ho Chi Minh City, shown by Atlas Apparel."))
        assertEquals("a position, then a name", listOf("Smoky"), words("All-Pro 1st Team: LRK Smoky"))
        assertEquals("the club", Links.T(club.id).screen, named("Finals: LRK, then the rest").singleOrNull()?.second?.screen)
        assertEquals("a coach's page", Screen.Staff(coach.id), named("Head coach ${coach.name()} stays.").singleOrNull()?.second?.screen)
        assertEquals("help sentences name no one", emptyList<String>(), words("Beat the best and play with Smoky.", help = true))
    }
}
