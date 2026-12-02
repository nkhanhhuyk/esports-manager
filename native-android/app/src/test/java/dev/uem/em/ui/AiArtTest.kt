package dev.uem.em.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import dev.uem.em.TestData
import dev.uem.em.core.Dates
import dev.uem.em.gen.WorldGen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Base64

/**
 * Optional AI pictures: the requests for both providers, reading their answers (as the providers document them),
 * keeping a 256 px picture, and the list of fictional entities still without one. No real provider is called here
 * (no key in this environment).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class AiArtTest {
    private fun png(): ByteArray {
        val b = Bitmap.createBitmap(1024, 1024, Bitmap.Config.ARGB_8888).apply { eraseColor(android.graphics.Color.rgb(200, 80, 30)) }
        return ByteArrayOutputStream().also { b.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
    }

    @Test fun requestsAndAnswers() {
        val o = AiArt.openAiBody("gpt-image-1", "a fire drake", "low")
        assertTrue(o.contains("\"model\":\"gpt-image-1\"") && o.contains("\"size\":\"1024x1024\"") && o.contains("\"quality\":\"low\""))
        val g = AiArt.geminiBody("a fire drake")
        assertTrue(g.contains("\"contents\"") && g.contains("\"parts\"") && g.contains("\"text\":\"a fire drake\""))
        val b64 = Base64.getEncoder().encodeToString(png())
        assertTrue(AiArt.parseOpenAi("""{"created":1,"data":[{"b64_json":"$b64"}]}""").size > 100)
        assertTrue(AiArt.parseGemini("""{"candidates":[{"content":{"parts":[{"text":"Here it is"},{"inlineData":{"mimeType":"image/png","data":"$b64"}}]}}]}""").size > 100)
        assertTrue(AiArt.parseGemini("""{"candidates":[{"content":{"parts":[{"inline_data":{"mime_type":"image/png","data":"$b64"}}]}}]}""").size > 100)
        val err = runCatching { AiArt.parseOpenAi("""{"error":{"message":"Incorrect API key provided"}}""") }.exceptionOrNull()?.message
        assertEquals("Incorrect API key provided", err)
        val p = AiArt.prompt("char", "Emberclaw", "League of Legends", "fighter champion")
        assertTrue(p.contains("Emberclaw") && p.contains("original design") && p.contains("No text"))
    }

    @Test fun keepsSmallPicturesAndListsWhatIsMissing() {
        val dir = File("build/ai-art").apply { deleteRecursively(); mkdirs() }
        AiArt.dir = dir
        TestData.init(); Pics.init(TestData.source)
        val w = WorldGen.create(TestData.source, "aiart", "A", Dates.day(2026, 11, 21), fictional = true)
        val all = AiArt.missing(w, AiArt.KINDS.map { it.first }.toSet())
        val byKind = all.groupingBy { it.kind }.eachCount()
        println("ai art missing (fictional world): $byKind")
        assertTrue(all.isNotEmpty())
        val job = all.first()
        AiArt.save(job.kind, job.id, png())
        val f = AiArt.file(job.kind, job.id)!!
        val bmp = BitmapFactory.decodeFile(f.path)
        assertEquals(256, bmp.width)
        assertTrue("small", f.length() < 60_000)
        assertEquals("drawn once", all.size - 1, AiArt.missing(w, AiArt.KINDS.map { it.first }.toSet()).size)
        AiArt.clear()
        assertEquals(0, AiArt.stored().first)
    }
}
