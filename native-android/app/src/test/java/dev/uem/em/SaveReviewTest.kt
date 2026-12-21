package dev.uem.em

import dev.uem.em.game.BoxStore
import dev.uem.em.model.World
import dev.uem.em.persist.SaveStore
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.*
import java.util.zip.*

class SaveReviewTest {
    @get:Rule val temp = TemporaryFolder()
    private val w = World("seed", "Source", 100, 2028, listOf("lol"))

    private fun source(): SaveStore {
        BoxStore.clear()
        val store = SaveStore(temp.root)
        w.pagesKey = store.newPagesKey("Source", w)
        File(store.pagesDir(w.pagesName()), "1.bin").writeText("history")
        store.save("Source", w)
        return store
    }

    @Test(timeout = 5000) fun inaccessibleRootDoesNotLoop() {
        val store = SaveStore(temp.newFile())
        assertTrue(runCatching { store.newPagesKey("slot", w) }.exceptionOrNull() is IOException)
    }

    @Test fun failedSaveAsKeepsOriginalPagesAndDoesNotPublishAnOrphan() {
        val store = source()
        val original = w.pagesKey
        temp.newFolder("Copy.meta.tmp")
        assertTrue(runCatching { store.saveAs("Copy", w) }.exceptionOrNull() is IOException)
        assertEquals(original, w.pagesKey)
        assertEquals(listOf("Source"), store.list().map { it.slot })
        assertEquals("history", File(store.pagesDir(original), "1.bin").readText())
        assertEquals(1, temp.root.listFiles()!!.count { it.extension == "pages" })
    }

    @Test fun interruptedFirstSaveIsVisibleAndSurvivesAnotherFailedWrite() {
        val store = source()
        val pending = File(temp.root, "Source.tmp")
        assertTrue(File(temp.root, "Source.uem").renameTo(pending))
        temp.newFile("other.meta.tmp")
        assertEquals("Source", store.list().single().slot)
        temp.newFolder("Source.writing")
        w.day++
        assertTrue(runCatching { store.save("Source", w) }.isFailure)
        assertEquals(100, store.load("Source").day)
        assertEquals("unfinished save", store.lastLoad?.source)
        store.save("Source", w)
        assertEquals(101, store.load("Source").day)
    }

    @Test fun failedImportLeavesNoWorldAndRetryKeepsHistory() {
        val bytes = ByteArrayOutputStream().also { source().export("Source", it) }.toByteArray()
        val root = temp.newFolder("destination")
        val destination = SaveStore(root)
        val block = File(root, "Source.meta.tmp")
        assertTrue(block.mkdir())
        assertTrue(runCatching { destination.import(bytes.inputStream()) }.exceptionOrNull() is IOException)
        assertTrue(destination.list().isEmpty())
        assertTrue(block.delete())
        val slot = destination.import(bytes.inputStream()).slot
        val copy = destination.load(slot)
        assertEquals("history", File(destination.pagesDir(copy.pagesName()), "1.bin").readText())
    }

    @Test fun archiveMustAccountForEachPage() {
        val bytes = ByteArrayOutputStream().also { source().export("Source", it) }.toByteArray()
        val extra = ByteArrayOutputStream()
        ZipOutputStream(extra).use { out ->
            ZipInputStream(bytes.inputStream()).use { input ->
                while (true) {
                    val entry = input.nextEntry ?: break
                    out.putNextEntry(ZipEntry(entry.name))
                    input.copyTo(out)
                    out.closeEntry()
                }
            }
            out.putNextEntry(ZipEntry("pages/extra.bin"))
            out.write(1)
        }
        val destination = SaveStore(temp.newFolder("destination"))
        assertTrue(runCatching { destination.import(extra.toByteArray().inputStream()) }.exceptionOrNull() is IllegalArgumentException)
        assertTrue(destination.list().isEmpty())
    }
}
