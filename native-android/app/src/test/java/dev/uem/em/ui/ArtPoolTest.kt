package dev.uem.em.ui

import androidx.compose.ui.graphics.Color
import dev.uem.em.TestData
import dev.uem.em.core.Dates
import dev.uem.em.core.Rng
import dev.uem.em.data.NameBank
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Release
import dev.uem.em.model.Org
import dev.uem.em.model.Player
import dev.uem.em.titles.Catalogue
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Bundled painted pictures for fictional content (ArtPool): which picture each fictional champion, item, rune, spell,
 * drake, gun, player and club gets, that real players and clubs never get one, and that the pictures shipped in
 * assets/art cover every name the game's patches and world generation can make.
 */
class ArtPoolTest {
    private val sample = listOf(
        "char/lol/mage-1.webp", "char/lol/mage-2.webp", "char/lol/mage-3.webp", "char/lol/mage-4.webp", "char/lol/tank-1.webp",
        "char/dota2/agility-carry-1.webp", "char/dota2/agility-carry-2.webp",
        "item/fantasy/physical-cleaver.webp", "item/fantasy/physical-edge.webp", "item/fantasy/magical-orb.webp", "item/vivid/physical-cleaver.webp",
        "rune/keystone/covenant.webp", "rune/keystone/onslaught.webp", "spell/rift-step.webp", "spell/hex-lock.webp",
        "obj/drake/glacial.webp", "weapon/valorant/rifle-harrow.webp", "weapon/valorant/smg-wasp.webp", "weapon/cs2/rifle-harrow.webp",
        "face/korea/m-1.webp", "face/korea/m-2.webp", "face/korea/f-1.webp", "face/europe/m-1.webp", "face/europe/f-1.webp",
        "logo/wolves.webp", "logo/phoenix.webp", "logo/emblem-01.webp", "logo/emblem-02.webp", "logo/emblem-03.webp")

    private fun player(id: Int, first: String, last: String, nat: String, real: Boolean = false) =
        Player(id, first, last, "h$id", 2004, nat, "lol", listOf("mid"), dev.uem.em.model.Skills(DoubleArray(86) { 50.0 }), DoubleArray(3) { 50.0 }).also { it.real = real }

    @Test fun picksByKindAndKeepsThem() {
        TestData.init()
        ArtPool.load(sample)
        // A game's new characters of one class take its portraits in turn; a class without its own takes the game's others.
        assertEquals(listOf(1, 2, 3, 4, 1).map { "char/lol/mage-$it.webp" }, (0..4).map { ArtPool.char("lol", "lol-new-$it", "Mage", it) })
        assertEquals("char/dota2/agility-carry-2.webp", ArtPool.char("dota2", "dota2-new-9", "Agility Carry", 1))
        assertTrue(ArtPool.char("lol", "lol-new-7", "Enchanter", 0)!!.startsWith("char/lol/"))
        assertNull(ArtPool.char("hok", "hok-new-1", "Mage", 0))
        assertEquals(ArtPool.char("lol", "lol-new-3", "Mage"), ArtPool.char("lol", "lol-new-3", "Mage"))
        // Items by the object their name ends with, in their game's look; otherwise one of their kind.
        assertEquals("item/fantasy/physical-cleaver.webp", ArtPool.item("lol", "lol-new-1", "Storm Cleaver", "physical"))
        assertEquals("item/vivid/physical-cleaver.webp", ArtPool.item("mlbb", "mlbb-new-1", "Ember Cleaver", "physical"))
        assertTrue(ArtPool.item("dota2", "dota2-new-2", "Brass Talon", "physical")!!.matches(Regex("item/fantasy/physical-.*")))
        assertEquals("item/fantasy/magical-orb.webp", ArtPool.item("wildrift", "wildrift-new-3", "Void Orb", "magical"))
        // Runes, spells, drakes and guns by name.
        assertEquals("rune/keystone/onslaught.webp", ArtPool.rune("keystone", "lol-rune-1", "Molten Onslaught"))
        assertEquals("spell/hex-lock.webp", ArtPool.spell("lol-spell-1", "Hex Lock"))
        assertEquals("obj/drake/glacial.webp", ArtPool.drake("Glacial Drake"))
        assertEquals("obj/drake/glacial.webp", ArtPool.drake("Glacial Dragon Soul"))
        assertNull(ArtPool.drake("Infernal Drake"))
        assertNull(ArtPool.drake("Baron Nashor"))
        assertEquals("weapon/valorant/rifle-harrow.webp", ArtPool.weapon("valorant", "valorant|new1", "Harrow", "Rifle"))
        assertEquals("weapon/valorant/rifle-harrow.webp", ArtPool.weapon("valorant", "valorant|new4", "Harrow Mk 5", "Rifle"))
        assertEquals("weapon/valorant/smg-wasp.webp", ArtPool.weapon("valorant", "valorant|new2", "Hornet", "SMG"))
        assertEquals("weapon/cs2/rifle-harrow.webp", ArtPool.weapon("cs2", "cs2|new1", "Harrow", "Rifle"))
    }

    @Test fun facesAndEmblemsOnlyForFictionalOnes() {
        TestData.init()
        ArtPool.load(sample)
        // Real people never get a painted face, real clubs never a painted emblem.
        assertNull(ArtPool.face(player(1, "Sang-hyeok", "Lee", "KR", real = true)))
        assertNull(ArtPool.logo(Org(1, "T1", "T1", "KR", "KR").also { it.real = true }))
        // Fictional players: their origin's men's faces (mirrored for some, so twice the variety). The game's people are
        // men: no generated name is a woman's (NameBank.FEMALE), and even a woman's name in an older save shows a man's face.
        val rng = Rng.of("faces")
        repeat(400) { i ->
            val (first, last) = NameBank.person(rng, "KR")!!
            assertTrue("$first $last", NameBank.origin("KR", first, last)?.female == false)
            val f = ArtPool.face(player(1000 + i, first, last, "KR"))!!
            assertTrue(f.path, f.path.startsWith("face/korea/m-"))
        }
        assertTrue(NameBank.origin("KR", "Seo-yeon", "Kim")?.female == true)
        assertTrue(ArtPool.face(player(2000, "Seo-yeon", "Kim", "KR"))!!.path.startsWith("face/korea/m-"))
        assertEquals("korea", ArtPool.regionOf(player(5, "Min-jun", "Kim", "KR")))
        // An organisation named after an animal shows that animal; others a general emblem, consecutive clubs different ones.
        assertEquals("logo/wolves.webp", ArtPool.logo(Org(2, "Crimson Wolves", "CW", "KR", "KR")))
        assertEquals("logo/phoenix.webp", ArtPool.logo(Org(3, "Storm Phoenix Esports", "SPE", "KR", "KR")))
        val generic = (10..12).map { ArtPool.logo(Org(it, "Apex Gaming $it", "AG", "KR", "KR"))!! }
        assertTrue(generic.all { it.startsWith("logo/emblem-") })
        assertEquals(3, generic.toSet().size)
    }

    @Test fun emblemColours() {
        val dark = Color(0.1f, 0.05f, 0.2f); val light = Color(1f, 0.8f, 0.2f)
        val m = ArtPool.duotoneMatrix(dark, light)
        fun apply(r: Float, g: Float, b: Float) = (0..2).map { row -> (m[row * 5] * r + m[row * 5 + 1] * g + m[row * 5 + 2] * b + m[row * 5 + 4]) / 255f }
        val black = apply(0f, 0f, 0f); val white = apply(255f, 255f, 255f)
        assertEquals(listOf(dark.red, dark.green, dark.blue).map { (it * 1000).toInt() }, black.map { (it * 1000).toInt() })
        assertEquals(listOf(light.red, light.green, light.blue).map { (it * 1000).toInt() }, white.map { (it * 1000).toInt() })
        // A club whose colours are both dark still gets a readable emblem.
        val (d, l) = ArtPool.logoColors(Color(0.1f, 0.1f, 0.12f), Color(0.05f, 0.05f, 0.05f))
        assertTrue(0.299f * l.red + 0.587f * l.green + 0.114f * l.blue - (0.299f * d.red + 0.587f * d.green + 0.114f * d.blue) > 0.3f)
    }

    /** The pictures shipped with the app cover every name and kind the game can create. */
    @Test fun bundledPicturesCoverEverything() {
        TestData.init()
        val index = File("src/main/assets/art/index.txt")
        assertTrue("art/index.txt is missing", index.exists())
        val paths = index.readLines().filter { it.isNotBlank() }
        for (p in paths) assertTrue("listed but missing: $p", File("src/main/assets/art/$p").exists())
        // Nothing in the folder that the list leaves out (a stale picture would ship without ever being shown).
        val onDisk = File("src/main/assets/art").walkTopDown().filter { it.isFile && it.name.endsWith(".webp") }
            .map { it.relativeTo(File("src/main/assets/art")).invariantSeparatorsPath }.toSet()
        assertEquals("pictures not in the list", emptySet<String>(), onDisk - paths.toSet())
        ArtPool.load(paths)
        println("bundled pictures: ${paths.size}, ${paths.sumOf { File("src/main/assets/art/$it").length() } / 1024} KB")
        fun slug(s: String) = s.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-')
        // Every game's every class has portraits of its own.
        for (t in Catalogue.ALL) if (t.characters.isNotEmpty()) for (cls in t.charClasses) {
            val p = ArtPool.char(t.id, "${t.id}-new-1", cls, 0)
            assertNotNull("${t.id} $cls", p)
            assertTrue("${t.id} $cls: $p", p!!.substringAfterLast('/').startsWith(slug(cls) + "-"))
        }
        // Every item object in every look; every rune word; every spell, drake and gun.
        for ((type, nouns) in Release.ITEM_B) for (noun in nouns) for (tid in listOf("lol", "mlbb", "hok")) {
            assertEquals("$tid $noun", "item/${ArtPool.itemFamily(tid)}/$type-${noun.lowercase()}.webp", ArtPool.item(tid, "x", "Gilded $noun", type))
        }
        for ((slot, words) in Release.RUNE_B) for (wd in words) assertEquals("rune/$slot/${wd.lowercase()}.webp", ArtPool.rune(slot, "x", "Astral $wd"))
        for ((name, _, _) in Release.SPELL_NEW) assertEquals("spell/${slug(name)}.webp", ArtPool.spell("x", name))
        for ((el, _) in Release.ELEMENT) assertNotNull(el, ArtPool.drake("$el Drake"))
        for (tid in listOf("valorant", "cs2")) for ((cat, names) in Release.GUN_NAMES) for (nm in names)
            assertEquals("weapon/$tid/${slug(cat)}-${slug(nm)}.webp", ArtPool.weapon(tid, "x", nm, cat))
        // Men's faces for every origin and no women's (never shown: the game's people are men); an emblem for every word
        // clubs are named after.
        for (r in listOf("korea", "china", "japan", "sea", "south-asia", "mena", "europe", "latam", "africa"))
            assertTrue("face/$r/m", paths.any { it.startsWith("face/$r/m-") })
        assertTrue(paths.none { it.startsWith("face/") && it.substringAfterLast('/').startsWith("f-") })
        val words = Json.parseToJsonElement(TestData.source.read("gamedata.json")).jsonObject["orgWords"]!!.jsonObject["b"]!!.jsonArray.map { it.jsonPrimitive.content.lowercase() }
        val generic = setOf("esports", "gaming", "squad", "unit")
        for (wd in words) if (wd !in generic) assertTrue("logo/$wd", "logo/$wd.webp" in paths)
        assertTrue(paths.count { it.startsWith("logo/emblem-") } >= 8)
        // In a fictional world every player and club gets one.
        val w = WorldGen.create(TestData.source, "artpool", "A", Dates.day(2026, 11, 21), fictional = true)
        val faces = w.players.filter { !it.real }.take(3000).mapNotNull { ArtPool.face(it) }
        assertEquals(minOf(3000, w.players.count { !it.real }), faces.size)
        println("distinct faces over ${faces.size} players: ${faces.map { it.path to it.mirror }.toSet().size}")
        assertTrue(w.orgs.filter { !it.real }.all { ArtPool.logo(it) != null })
        // In a world of real teams, no real player gets a painted face and no real club a painted emblem.
        val real = WorldGen.create(TestData.source, "artpool-real", "A", Dates.day(2026, 11, 21), fictional = false)
        assertTrue(real.players.any { it.real } && real.orgs.any { it.real })
        assertTrue(real.players.filter { it.real }.none { ArtPool.face(it) != null })
        assertTrue(real.orgs.filter { it.real }.none { ArtPool.logo(it) != null })
    }
}
