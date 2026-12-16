package dev.uem.em.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.RectF
import dev.uem.em.TestData
import dev.uem.em.faces.FaceConfig
import dev.uem.em.faces.FaceGen
import dev.uem.em.faces.FaceParts
import dev.uem.em.faces.FaceSvg
import dev.uem.em.faces.MiniSvg
import dev.uem.em.faces.PathData
import dev.uem.em.faces.PathSink
import dev.uem.em.faces.jsNum
import kotlinx.serialization.json.JsonArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Faces made with facesjs's parts and rules (the zengm face editor's), drawn offline: every part draws, a face from an
 * editor link comes back the same, faces are the same every time for a seed, and the palettes follow nationality.
 * Writes sample pictures to build/faces/ for a look (and for comparison with facesjs itself in a browser).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class FacesTest {
    /** The owner's example face from the zengm face editor (16 Dec 2026). */
    private val ownerLink = "https://zengm.com/facesjs/editor/#eyJmYXRuZXNzIjowLjk4LCJ0ZWFtQ29sb3JzIjpbIiM4OWJmZDMiLCIjN2ExMzE5IiwiIzA3MzY0ZiJdLCJoYWlyQmciOnsiaWQiOiJub25lIn0sImJvZHkiOnsiaWQiOiJib2R5NSIsImNvbG9yIjoiI2JiODc2ZiIsInNpemUiOjEuMDV9LCJqZXJzZXkiOnsiaWQiOiJmb290YmFsbCJ9LCJlYXIiOnsiaWQiOiJlYXIzIiwic2l6ZSI6MC45NH0sImhlYWQiOnsiaWQiOiJoZWFkNCIsInNoYXZlIjoicmdiYSgwLDAsMCwwKSJ9LCJleWVMaW5lIjp7ImlkIjoibGluZTIifSwic21pbGVMaW5lIjp7ImlkIjoibGluZTMiLCJzaXplIjoyLjIyfSwibWlzY0xpbmUiOnsiaWQiOiJmb3JlaGVhZDIifSwiZmFjaWFsSGFpciI6eyJpZCI6IndpbHQtc2lkZWJ1cm5zLXNob3J0In0sImV5ZSI6eyJpZCI6ImV5ZTEiLCJhbmdsZSI6LTR9LCJleWVicm93Ijp7ImlkIjoiZXllYnJvdzE2IiwiYW5nbGUiOjZ9LCJoYWlyIjp7ImlkIjoiY3VybHlGYWRlMiIsImNvbG9yIjoiIzI3MjQyMSIsImZsaXAiOmZhbHNlfSwibW91dGgiOnsiaWQiOiJtb3V0aCIsImZsaXAiOnRydWV9LCJub3NlIjp7ImlkIjoibm9zZTUiLCJmbGlwIjp0cnVlLCJzaXplIjowLjZ9LCJnbGFzc2VzIjp7ImlkIjoibm9uZSJ9LCJhY2Nlc3NvcmllcyI6eyJpZCI6Im5vbmUifX0="
    private val out = File("build/faces").apply { mkdirs() }

    private fun load() { FaceParts.init(TestData.source); assertTrue("face parts load", FaceParts.ready) }

    private fun render(face: FaceConfig, w: Int = 400, view: RectF? = null): Bitmap {
        val h = if (view == null) w * 3 / 2 else (w * view.height() / view.width()).toInt()
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        MiniSvg.draw(MiniSvg.parse(FaceSvg.compose(face)), Canvas(bmp), RectF(0f, 0f, w.toFloat(), h.toFloat()), view)
        return bmp
    }

    private fun save(b: Bitmap, name: String) = File(out, name).outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }

    /** Share of pixels that are not transparent. */
    private fun coverage(b: Bitmap): Double {
        var n = 0
        val px = IntArray(b.width * b.height)
        b.getPixels(px, 0, b.width, 0, 0, b.width, b.height)
        for (p in px) if ((p ushr 24) > 0) n++
        return n.toDouble() / px.size
    }

    @Test fun numbersPrintLikeJavaScript() {
        assertEquals("5", jsNum(5.0))
        assertEquals("-4", jsNum(-4.0))
        assertEquals("0", jsNum(-0.0))
        assertEquals("0.98", jsNum(0.98))
        assertEquals("-9.523810114179348", jsNum(-9.523810114179348))
        assertEquals("0.00001", jsNum(1e-5))
        assertEquals("0.000001", jsNum(1e-6))
        assertEquals("1e-7", jsNum(1e-7))
        assertEquals("5.684341886080802e-14", jsNum(5.684341886080802e-14))
        assertEquals("12345678.5", jsNum(12345678.5))
    }

    @Test fun pathDataReadsCompactSyntax() {
        val segs = ArrayList<String>()
        val sink = object : PathSink {
            override fun moveTo(x: Double, y: Double) { segs += "M${jsNum(x)},${jsNum(y)}" }
            override fun lineTo(x: Double, y: Double) { segs += "L${jsNum(x)},${jsNum(y)}" }
            override fun cubicTo(x1: Double, y1: Double, x2: Double, y2: Double, x: Double, y: Double) { segs += "C${jsNum(x)},${jsNum(y)}" }
            override fun quadTo(x1: Double, y1: Double, x: Double, y: Double) { segs += "Q${jsNum(x)},${jsNum(y)}" }
            override fun close() { segs += "Z" }
        }
        // Implicit separators, implicit lineto after moveto, relative commands, packed arc flags, closepath.
        PathData.parse("M1.5.5 2-1l1 1h2v-2a1 1 0 011 1z", sink)
        assertEquals(listOf("M1.5,0.5", "L2,-1", "L3,0", "L5,0", "L5,-2"), segs.take(5))
        assertTrue("arc ends where it should: $segs", segs[5].startsWith("C") && segs.last() == "Z" && segs[segs.size - 2] == "C6,-1")
    }

    @Test fun editorLinkRoundTrip() {
        load()
        val face = FaceConfig.fromEditorLink(ownerLink)
        assertNotNull(face)
        face!!
        assertEquals(0.98, face.fatness, 0.0)
        assertEquals("curlyFade2", face["hair"]!!.id)
        assertEquals(-4.0, face["eye"]!!.angle!!, 0.0)
        assertEquals(true, face["nose"]!!.flip)
        val again = FaceConfig.fromEditorLink(face.editorLink())!!
        assertEquals(face.toJsonString(), again.toJsonString())
        // Also from the code after '#', and from the JSON itself.
        assertEquals(face.toJsonString(), FaceConfig.fromEditorLink(ownerLink.substringAfter('#'))!!.toJsonString())
        assertEquals(face.toJsonString(), FaceConfig.fromEditorLink(face.toJsonString())!!.toJsonString())
        val bmp = render(face)
        save(bmp, "owner.png")
        assertTrue("the face is drawn", coverage(bmp) > 0.5)
        File(out, "owner.svg").writeText(FaceSvg.compose(face))
    }

    @Test fun everyPartDraws() {
        load()
        val base = FaceGen.generate(1L, "white")
        val tags = HashSet<String>()
        var parts = 0
        for (feature in FaceConfig.FEATURES) {
            for (id in (FaceParts.maleIds(feature) + listOf("none")).distinct()) {
                val part = FaceParts.part(feature, id) ?: continue
                Regex("<([a-zA-Z][\\w:-]*)").findAll(part.svg).forEach { tags += it.groupValues[1] }
                val f = base.copy()
                f.parts[feature] = f.parts[feature]!!.copy().also { it.id = id }
                val b = render(f, 100)
                assertTrue("$feature/$id draws", coverage(b) > 0.2)
                parts++
            }
        }
        val known = setOf("path", "g", "circle", "ellipse", "defs", "linearGradient", "stop", "rect", "line", "polyline", "polygon", "radialGradient")
        assertTrue("only tags the renderer knows: ${tags - known}", (tags - known).isEmpty())
        assertTrue("parts tried: $parts", parts > 200)
    }

    @Test fun sameSeedSameFace() {
        load()
        val a = FaceGen.generate(FaceGen.seed("player", 42, "Faker"), "asian")
        val b = FaceGen.generate(FaceGen.seed("player", 42, "Faker"), "asian")
        val c = FaceGen.generate(FaceGen.seed("player", 43, "Faker"), "asian")
        assertEquals(a.toJsonString(), b.toJsonString())
        assertNotEquals(a.toJsonString(), c.toJsonString())
        assertEquals(FaceSvg.compose(a), FaceSvg.compose(b))
        // Getting older changes the hair at most, never the rest of the face.
        val young = FaceGen.generate(7L, "white", age = 25)
        val old = FaceGen.generate(7L, "white", age = 70)
        for (k in FaceConfig.FEATURES - "hair") assertEquals(k, young.toJson()[k], old.toJson()[k])
        // A palette's skin colours only.
        assertTrue(a["body"]!!.color in FaceGen.PALETTES.getValue("asian").skin)
    }

    @Test fun palettesFollowNationality() {
        val r = FaceGen.Rand(5)
        assertEquals("asian", FaceGen.race(r, "KR", "Asia", "korean"))
        assertEquals("brown", FaceGen.race(r, "IN", "Asia", "indian"))
        val eu = (0 until 400).map { FaceGen.race(r, "DE", "Europe", "german") }
        assertTrue("mostly the white palette in Germany", eu.count { it == "white" } > 300)
        val ng = (0 until 400).map { FaceGen.race(r, "NG", "Africa", "african_west") }
        assertTrue("mostly the black palette in Nigeria", ng.count { it == "black" } > 340)
    }

    /** Sample faces for a look, and their configs for a comparison with facesjs in a browser (scripts/faces/README.md). */
    @Test fun sampleSheet() {
        load()
        val nats = listOf("KR" to "asian", "CN" to "asian", "VN" to "asian", "PH" to "asian", "US" to "white", "BR" to "brown", "DE" to "white", "TR" to "brown",
            "NG" to "black", "IN" to "brown", "SE" to "white", "MX" to "brown")
        val faces = ArrayList<FaceConfig>()
        FaceConfig.fromEditorLink(ownerLink)?.let { faces += it }
        for (i in 0 until 23) {
            val (nat, race) = nats[i % nats.size]
            faces += FaceGen.generate(FaceGen.seed("sample", i, nat), race, listOf("#1f6feb", "#0b1f44", "#f5f5f5"), FaceGen.JERSEYS[i % FaceGen.JERSEYS.size], age = if (i % 5 == 4) 58 else 24)
        }
        File(out, "samples.json").writeText(JsonArray(faces.map { it.toJson() }).toString())
        val cell = 160
        val sheet = Bitmap.createBitmap(cell * 6, cell * 3 / 2 * 4, Bitmap.Config.ARGB_8888)
        val c = Canvas(sheet)
        c.drawColor(0xFFFFFFFF.toInt())
        faces.forEachIndexed { i, f ->
            val b = render(f)
            save(b, "kt-$i.png")
            c.drawBitmap(Bitmap.createScaledBitmap(b, cell, cell * 3 / 2, true), (i % 6) * cell.toFloat(), (i / 6) * cell * 1.5f, null)
        }
        save(sheet, "sheet.png")
        // Heads cropped for round pictures.
        val heads = Bitmap.createBitmap(96 * 8, 96 * 3, Bitmap.Config.ARGB_8888)
        val hc = Canvas(heads)
        hc.drawColor(0xFF1B2233.toInt())
        faces.forEachIndexed { i, f -> hc.drawBitmap(render(f, 96, RectF(20f, 40f, 380f, 400f)), (i % 8) * 96f, (i / 8) * 96f, null) }
        save(heads, "heads.png")
    }
}
