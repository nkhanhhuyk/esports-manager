package dev.uem.em

import dev.uem.em.game.BoxStore
import dev.uem.em.model.World
import dev.uem.em.persist.SaveStore
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class BackupHistoryTest {
    @Test fun restoreIntoSeparateSlot() {
        val dir=java.nio.file.Files.createTempDirectory("backup-history").toFile()
        val store=SaveStore(dir)
        val w=World("abc","test",100,2028,listOf("lol"))
        BoxStore.clear()
        repeat(5) { w.day++; store.save("slot",w) }
        assertEquals(3,store.history("slot").size)
        val source=File(dir,"slot.uem")
        val before=source.readBytes()
        val (copy,old)=store.recoverCopy("slot",2)
        assertNotEquals("slot",copy)
        assertEquals(103,old.day)
        assertArrayEquals(before,source.readBytes())
        assertEquals(103,store.load(copy).day)
        source.writeText("broken")
        File(dir,"slot.bak").writeText("broken")
        File(dir,"slot.bak2").writeText("broken")
        assertEquals(102,store.load("slot").day)
        assertEquals("backup 3",store.lastLoad?.source)
        assertEquals("broken",source.readText())
    }
}
