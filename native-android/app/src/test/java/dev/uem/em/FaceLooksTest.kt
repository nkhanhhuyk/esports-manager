package dev.uem.em

import dev.uem.em.data.GameData
import dev.uem.em.faces.FaceConfig
import dev.uem.em.faces.FaceGen
import dev.uem.em.faces.FaceParts
import dev.uem.em.faces.Looks
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Everyone's own face (FaceGen.person and Looks, December 2026): every country, territory and name pool of the game has
 * its people's looks; no two people share a build, and two people of a layer differ in at least two features; faces
 * move on with age the way lives do (grey hair and baldness never go back) while the build, skin and ears stay.
 */
class FaceLooksTest {
    private fun load() { TestData.init(); FaceParts.init(TestData.source); assertTrue("face parts load", FaceParts.ready) }

    private fun share(nat: String, pool: String?, id: String, n: Int = 2000) =
        (0 until n).count { Looks.pick(FaceGen.seed("share", it), Looks.mix(nat, pool)).id == id } / n.toDouble()

    @Test fun everyPlaceAndPoolHasLooks() {
        load()
        val missing = GameData.countries.keys.filter { it !in Looks.COUNTRY }
        assertTrue("countries and territories without looks: $missing", missing.isEmpty())
        val pools = Json.parseToJsonElement(TestData.source.read("names.json")).jsonObject["pools"]!!.jsonObject.keys
        val noPool = pools.filter { it !in Looks.POOL }
        assertTrue("name pools without looks: $noPool", noPool.isEmpty())
        val used = (Looks.COUNTRY.values + Looks.POOL.values).flatMap { it.keys }.toSet()
        assertTrue("mixes name profiles that do not exist: ${used - Looks.PROFILES.keys}", (used - Looks.PROFILES.keys).isEmpty())
        assertTrue("profiles no place uses: ${Looks.PROFILES.keys - used}", (Looks.PROFILES.keys - used).isEmpty())
        for (p in Looks.PROFILES.values) {
            assertEquals(p.id, 3, p.texture.size)
            assertTrue("${p.id}: hair colours ${p.hair.keys}", p.hair.keys.all { it in Looks.HAIR })
        }
        assertTrue(share("KR", null, "eastasian") > 0.95)
        assertTrue(share("NG", null, "westafrican") > 0.65)
        assertTrue(share("SE", null, "nordic") > 0.7)
        assertTrue(share("MX", null, "mestizo") > 0.55)
        assertTrue("the names' pool comes before the passport", share("SE", "ko", "eastasian") > 0.95)
        assertTrue("a place the table does not know: the world's mix", share("ZZ", null, "eastasian") in 0.12..0.28)
        assertTrue("editor swatches", Looks.SKIN_SWATCHES.size >= 16 && Looks.HAIR_SWATCHES.size >= 25)
    }

    @Test fun noTwoPeopleShareABuild() {
        load()
        val n = IntArray(5) { FaceParts.maleIds(FaceGen.BUILD[it]).size }
        // The eyebrows are the check on the other four: the list must be at least as long as each of them.
        assertTrue("feature counts ${n.toList()}", n.all { it > 1 } && n[4] >= n.take(4).max())
        val per = n[0] * n[1] * n[2] * n[3]
        val seen = HashSet<Long>()
        fun key(b: IntArray) = b.fold(0L) { acc, x -> acc * 64 + x }
        for (i in 0 until 120_000) assertTrue("player $i", seen.add(key(FaceGen.structure(i, false, n))))
        for (i in 0 until 20_000) assertTrue("staff $i", seen.add(key(FaceGen.structure(i, true, n))))
        // Within a layer (the first $per players; the first $per staff) any two people differ in two features at least:
        // leaving out any one feature still tells everyone apart.
        for (staff in listOf(false, true)) {
            val builds = (0 until per).map { FaceGen.structure(it, staff, n) }
            for (skip in 0 until 5) {
                val keys = HashSet<Long>()
                for (b in builds) assertTrue("staff=$staff: two people differ only in ${FaceGen.BUILD[skip]}",
                    keys.add(key(IntArray(5) { if (it == skip) 0 else b[it] })))
            }
        }
        val ids = FaceGen.buildIds(12345, false)
        for ((k, f) in FaceGen.BUILD.withIndex()) assertTrue("${f}: ${ids[k]}", FaceParts.part(f, ids[k]) != null)
    }

    private fun isWhiteGrey(hex: String?): Boolean {
        val c = hex?.removePrefix("#")?.toIntOrNull(16) ?: return false
        val r = c shr 16 and 255; val g = c shr 8 and 255; val b = c and 255
        return r == g && g == b && r >= 0xc2
    }

    private fun inRange(hex: String, a: String, b: String): Boolean {
        val x = hex.removePrefix("#").toInt(16); val p = a.removePrefix("#").toInt(16); val q = b.removePrefix("#").toInt(16)
        return listOf(16, 8, 0).all { s -> val v = x shr s and 255; val lo = minOf(p shr s and 255, q shr s and 255); val hi = maxOf(p shr s and 255, q shr s and 255); v in lo - 1..hi + 1 }
    }

    @Test fun facesMoveOnWithAge() {
        load()
        val profiles = Looks.PROFILES.values.toList()
        var restyled = 0; var greyAt60 = 0; var greyAt22 = 0; var beardAt19 = 0; var beardAt35 = 0; var glassesAt60 = 0; var people = 0
        val bald = setOf("bald", "short-bald")
        for (i in 0 until 460) {
            val prof = profiles[i % profiles.size]
            val who = FaceGen.Identity(i * 13, i % 4 == 0, FaceGen.seed("life", i), prof)
            val young = FaceGen.person(who, 18)
            assertEquals("the same face for the same age", young.toJsonString(), FaceGen.person(who, 18).toJsonString())
            assertTrue("${prof.id}: skin within the range", inRange(young["body"]!!.color!!, prof.light, prof.dark))
            var wasWhite = false; var wasBald = false
            val styles = HashSet<String>()
            for (age in 16..72) {
                val f = FaceGen.person(who, age)
                for (k in FaceGen.BUILD + "ear" + "body") assertEquals("$k stays", young[k]!!.id, f[k]!!.id)
                assertEquals("skin stays", young["body"]!!.color, f["body"]!!.color)
                val hair = f["hair"]!!
                if (age <= 40) styles += hair.id
                val white = isWhiteGrey(hair.color)
                assertTrue("${prof.id} $i: white hair came back dark at $age", white || !wasWhite)
                wasWhite = wasWhite || white
                // Coily styles include a shaved head by choice; for everyone else, bald is for good.
                if (prof.texture[2] == 0.0) {
                    assertTrue("${prof.id} $i: hair grew back at $age", hair.id in bald || !wasBald)
                    wasBald = wasBald || hair.id in bald
                }
                when (age) {
                    19 -> if (f["facialHair"]!!.id != "none") beardAt19++
                    22 -> if (hair.color != FaceGen.person(who, 16)["hair"]!!.color && isWhiteGrey(hair.color)) greyAt22++
                    35 -> if (f["facialHair"]!!.id != "none") beardAt35++
                    60 -> { if (hair.color != FaceGen.person(who, 30)["hair"]!!.color || hair.id in bald) greyAt60++; if (f["glasses"]!!.id != "none") glassesAt60++ }
                }
            }
            if (styles.size >= 3) restyled++
            people++
        }
        println("faces through the years ($people people): restyled 3+ times by 40 ${restyled * 100 / people}%, beard at 19 ${beardAt19 * 100 / people}%, at 35 ${beardAt35 * 100 / people}%, grey or bald at 60 ${greyAt60 * 100 / people}%, glasses at 60 ${glassesAt60 * 100 / people}%")
        assertTrue("hairstyles change over the years", restyled > people * 0.6)
        assertTrue("more beards at 35 than at 19", beardAt35 > beardAt19)
        assertTrue("most men are grey or bald at 60", greyAt60 > people * 0.6)
        assertEquals("no one is white-haired at 22", 0, greyAt22)
        assertTrue("reading glasses come with the years", glassesAt60 > people * 0.3)
        // Hair textures follow the background: West African men's styles are coily ones.
        val wa = Looks.PROFILES.getValue("westafrican")
        val coily = (0 until 200).count { FaceGen.person(FaceGen.Identity(it, false, FaceGen.seed("wa", it), wa), 25)["hair"]!!.id in FaceGen.COILY.keys }
        assertTrue("West African hairstyles: $coily of 200 coily", coily >= 190)
        // East Asian men: few beards at 22, black or dark brown hair unless dyed.
        val ea = Looks.PROFILES.getValue("eastasian")
        val eaFaces = (0 until 300).map { FaceGen.person(FaceGen.Identity(it, false, FaceGen.seed("ea", it), ea), 22) }
        assertTrue("East Asian beards at 22", eaFaces.count { it["facialHair"]!!.id != "none" } < 300 * 0.2)
        val natural = (Looks.HAIR.getValue("black") + Looks.HAIR.getValue("darkbrown")).toSet()
        assertTrue("East Asian hair colours", eaFaces.count { it["hair"]!!.color in natural || it["hair"]!!.color in Looks.DYES } == 300)
    }

    @Test fun manyFacesQuickly() {
        load()
        val prof = Looks.PROFILES.values.toList()
        val t0 = System.nanoTime()
        var h = 0
        for (i in 0 until 50_000) h += FaceGen.person(FaceGen.Identity(i, false, i * 7919L, prof[i % prof.size]), 18 + i % 40).parts.size
        val ms = (System.nanoTime() - t0) / 1_000_000
        println("50,000 faces in $ms ms")
        assertEquals(50_000 * FaceConfig.FEATURES.size, h)
        assertTrue("50,000 faces in $ms ms", ms < 20_000)
    }
}
