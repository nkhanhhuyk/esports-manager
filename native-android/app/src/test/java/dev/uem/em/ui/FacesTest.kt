package dev.uem.em.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.RectF
import dev.uem.em.TestData
import dev.uem.em.core.Dates
import dev.uem.em.gen.WorldGen
import dev.uem.em.model.Org
import dev.uem.em.faces.FaceConfig
import dev.uem.em.faces.FaceGen
import dev.uem.em.faces.FaceParts
import dev.uem.em.faces.FaceSvg
import dev.uem.em.faces.Looks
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
 * editor link comes back the same, faces are the same every time for a seed, people's looks follow their background
 * and players with a photo keep it (FaceLooksTest checks the looks themselves). Writes sample pictures to build/faces/
 * for a look (and for comparison with facesjs itself in a browser).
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
        assertEquals("-5.684341886080802e-14", jsNum(-Math.scalb(1.0, -44)))
        assertEquals("1e+21", jsNum(1e21))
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

    /** Sample faces for a look, and their configs for a comparison with facesjs in a browser (scripts/faces/README.md). */
    @Test fun sampleSheet() {
        load()
        val kit = listOf("#1f6feb", "#0b1f44", "#f5f5f5")
        val faces = ArrayList<FaceConfig>()
        FaceConfig.fromEditorLink(ownerLink)?.let { faces += it }
        // People of many backgrounds and ages, as the game makes them (FaceGen.person).
        val profiles = Looks.PROFILES.values.toList()
        for (i in 0 until 23) {
            val prof = profiles[(i * 7) % profiles.size]
            val who = FaceGen.Identity(1000 + i * 37, false, FaceGen.seed("sample", i, prof.id), prof)
            faces += FaceGen.person(who, if (i % 5 == 4) 58 else 19 + i % 9, kit, FaceGen.JERSEYS[i % FaceGen.JERSEYS.size])
        }
        // Every profile at 24, and one person through the years: 17 to 72.
        val all = Bitmap.createBitmap(120 * 12, 180 * ((profiles.size + 11) / 12), Bitmap.Config.ARGB_8888)
        Canvas(all).also { c ->
            c.drawColor(0xFFFFFFFF.toInt())
            profiles.forEachIndexed { i, prof ->
                val f = FaceGen.person(FaceGen.Identity(500 + i, false, FaceGen.seed("profile", prof.id), prof), 24, kit, "football")
                c.drawBitmap(render(f, 120), (i % 12) * 120f, (i / 12) * 180f, null)
            }
        }
        save(all, "profiles.png")
        val ages = listOf(17, 20, 23, 26, 29, 33, 37, 42, 47, 53, 60, 72)
        val life = Bitmap.createBitmap(120 * ages.size, 180 * 3, Bitmap.Config.ARGB_8888)
        Canvas(life).also { c ->
            c.drawColor(0xFFFFFFFF.toInt())
            for ((row, prof) in listOf("westeuro", "eastasian", "westafrican").withIndex()) {
                val who = FaceGen.Identity(77 + row, false, FaceGen.seed("life", row), Looks.PROFILES.getValue(prof))
                ages.forEachIndexed { k, a -> c.drawBitmap(render(FaceGen.person(who, a, kit, "football"), 120), k * 120f, row * 180f, null) }
            }
        }
        save(life, "ages.png")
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
        // Round pictures: the app's crop (FaceArt.HEAD) and two others, on the dark picture background and a light one.
        val crops = listOf(FaceArt.HEAD, RectF(-25f, 60f, 425f, 510f), RectF(-75f, 20f, 475f, 570f))
        val px = 72
        val heads = Bitmap.createBitmap(px * 12, px * crops.size * 2, Bitmap.Config.ARGB_8888)
        val hc = Canvas(heads)
        hc.drawColor(0xFF10141C.toInt())
        val clip = android.graphics.Path()
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
        for ((ci, crop) in crops.withIndex()) for (bg in 0..1) for (i in 0 until 12) {
            val x = i * px.toFloat(); val y = (ci * 2 + bg) * px.toFloat()
            hc.save()
            clip.reset(); clip.addCircle(x + px / 2f, y + px / 2f, px / 2f - 2, android.graphics.Path.Direction.CW)
            hc.clipPath(clip)
            paint.color = if (bg == 0) 0xFF2B3550.toInt() else 0xFFE9EDF3.toInt()
            hc.drawRect(x, y, x + px, y + px, paint)
            hc.drawBitmap(render(faces[i], px, crop), x, y, null)
            hc.restore()
        }
        save(heads, "heads.png")
    }

    @Test fun teamColours() {
        val kits = (0 until 60).map { TeamColors.of(Org(it, "Club $it", "C$it", "KR", "KR")) }
        assertTrue("clubs that keep the default colours get kits of their own: ${kits.distinct().size}", kits.distinct().size >= 25)
        assertEquals("the same club, the same kit", kits[7], TeamColors.of(Org(7, "Club 7", "C7", "KR", "KR")))
        assertTrue(kits.all { k -> k.size == 3 && k.all { FaceSvg.validColor(it) } })
        val edited = Org(1, "Edited", "E", "KR", "KR").also { it.colors = listOf("#112233", "#445566") }
        assertEquals("colours set in the database editor stay", listOf("#112233", "#445566", "#f5f5f5"), TeamColors.of(edited))
        assertEquals("#e2012d", TeamColors.of(Org(2, "T1", "T1", "KR", "KR").also { it.real = true })[0])
        assertNotEquals("a fictional club named like a real one is not dressed as it", "#e2012d", TeamColors.of(Org(3, "T1", "T1", "KR", "KR"))[0])
        assertEquals(TeamColors.FREE, TeamColors.of(null))
    }

    @Test fun facesFollowThePerson() {
        TestData.init(); load()
        val w = WorldGen.create(TestData.source, "faces", "Faces", Dates.day(2026, 11, 21))
        val p = w.players.first { it.real && it.teamId >= 0 && !it.retired && it.handle == "Faker" }
        val f1 = FaceArt.player(w, p)
        assertEquals("the same face every time", f1.toJsonString(), FaceArt.player(w, p).toJsonString())
        val org = FaceArt.orgOf(w, p.teamId, p.retired)!!
        assertEquals("club colours", TeamColors.of(org), f1.teamColors)
        assertEquals("club shirt", FaceArt.jersey(org), f1["jersey"]!!.id)
        assertEquals("a Korean player looks East Asian", "eastasian", FaceArt.identity(p).profile.id)
        // Another club: another shirt, the same face.
        val other = w.teams.first { it.orgId != org.id && it.titleId == p.titleId }
        val old = p.teamId
        p.teamId = other.id
        val f2 = FaceArt.player(w, p)
        p.teamId = old
        for (k in FaceConfig.FEATURES - "jersey") assertEquals(k, f1.toJson()[k], f2.toJson()[k])
        assertEquals(TeamColors.of(w.orgs[other.orgId]), f2.teamColors)
        // A face from the editor replaces it, dressed in the club's kit; reset brings the seed's back.
        val mine = FaceConfig.fromEditorLink(ownerLink)!!
        w.faces[FaceArt.playerKey(p)] = mine.toJsonString()
        val f3 = FaceArt.player(w, p)
        assertEquals("curlyFade2", f3["hair"]!!.id)
        assertEquals(TeamColors.of(org), f3.teamColors)
        w.faces.remove(FaceArt.playerKey(p))
        assertEquals(f1.toJsonString(), FaceArt.player(w, p).toJsonString())
        // A coach who played keeps the player's face: the same build and skin (hair, beard and lines move on with age).
        val s = w.staff.first { it.playerId < 0 }
        s.playerId = p.id
        val fs = FaceArt.staff(w, s)
        s.playerId = -1
        for (k in FaceGen.BUILD + "ear") assertEquals(k, f1[k]!!.id, fs[k]!!.id)
        assertEquals(f1["body"]!!.color, fs["body"]!!.color)
        // Real players: the same face in another save (seed by game and handle).
        val w2 = WorldGen.create(TestData.source, "faces2", "Faces 2", Dates.day(2026, 11, 21))
        val p2 = w2.players.first { it.real && it.handle == "Faker" && it.titleId == p.titleId }
        assertEquals(FaceArt.seed(p), FaceArt.seed(p2))
        // The editor's faces are saved with the world.
        w.faces["p:${p.id}"] = mine.toJsonString()
        val bytes = java.io.ByteArrayOutputStream().also { dev.uem.em.persist.ChunkedSave.write(w, emptyList(), it) }.toByteArray()
        val back = dev.uem.em.persist.ChunkedSave.read(bytes.inputStream()).first
        assertEquals(mine.toJsonString(), back.faces["p:${p.id}"])
        // Drawn into a picture.
        val bmp = FaceArt.draw(f1, 96, FaceArt.HEAD)!!
        assertTrue("the round picture is filled", coverage(bmp) > 0.4)
        // Most generated players of a nation have its people's looks.
        val kr = w.players.filter { it.nat == "KR" && !it.real }.take(200).map { FaceArt.identity(it).profile.id }
        assertTrue("Korean players look East Asian (${kr.size})", kr.isEmpty() || kr.count { it == "eastasian" } >= kr.size * 0.95)
        // Everyone's face is their own: no two players or staff of the world share a build.
        val builds = HashSet<List<String>>()
        var people = 0
        for (q in w.players) { builds += FaceGen.buildIds(q.id, false); people++ }
        for (st in w.staff) if (st.playerId < 0) { builds += FaceGen.buildIds(st.id, true); people++ }
        assertEquals("one build per person", people, builds.size)
        // Players with a photo keep it (photos mode): the face editor is for the others.
        Pics.init(TestData.source)
        val mode = FaceArt.mode
        try {
            FaceArt.mode = "auto"
            assertTrue("Faker has a photo in the data", Pics.player(p) != null)
            assertTrue("no face editor for a player with a photo", !FaceArt.editable(p))
            assertTrue("a generated player's face can be edited", FaceArt.editable(w.players.first { !it.real }))
            val coach = w.staff.first { it.playerId < 0 }
            assertTrue("a coach who never played: their face can be edited", FaceArt.editable(w, coach))
            coach.playerId = p.id
            assertTrue("a coach who played and has a photo keeps it", !FaceArt.editable(w, coach))
            coach.playerId = -1
        } finally { FaceArt.mode = mode }
    }
}
