package dev.uem.em

import dev.uem.em.model.*
import dev.uem.em.persist.ChunkedSave
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.protobuf.ProtoBuf
import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayOutputStream

@OptIn(ExperimentalSerializationApi::class)
class TransferLogTest {
    private fun row(i:Int)=Transfer(300+i,2027+i/500,i,-1,i%7,
        when (i%4) { 0->0.0; 1->-0.0; 2->i+.125; else->i*500.0 },"kind${i%9}")
    private fun bytes(rows:List<Transfer>)=ProtoBuf.encodeToByteArray(ListSerializer(Transfer.serializer()),rows)
    @Test fun oldWireAndEdits() {
        val source=List(2000) { row(it) }+row(300)
        val data=bytes(source)
        val log=ProtoBuf.decodeFromByteArray(TransferLogSerializer,data) as TransferLog
        assertArrayEquals(data,bytes(log))
        assertEquals(501,log.season(2027).count())
        assertArrayEquals(bytes(source.forPlayer(300)), bytes(log.forPlayer(300)))
        assertArrayEquals(bytes(source.forTeam(2)), bytes(log.forTeam(2)))
        val outgoing = Transfer(100, 2028, 0, 2, -1, 99.0, "release")
        log.add(outgoing)
        assertEquals("release", log.forTeam(2).last().kind)
        log.removeAt(log.lastIndex)
        assertEquals(0,log.season(2033).count())
        assertEquals((-0.0).toRawBits(),log[1].fee.toRawBits())
        assertTrue(log.payloadBytes<source.size*24)
        println("transfer payload: "+log.payloadBytes+" bytes for "+log.size+" rows including offsets")
        log.removeAt(17)
        log.add(17,row(17))
        log[23]=row(23)
        assertArrayEquals(data,bytes(log))
    }
    @Test fun chunkedOldAndNew() {
        val source=ArrayList(List(5000) { row(it) })
        for (rows in listOf(source,TransferLog().apply { addAll(source) })) {
            val w=World("x","test",100,2039,listOf("lol"),transfers=rows)
            val out=ByteArrayOutputStream()
            ChunkedSave.write(w,emptyList(),out,1)
            val copy=ChunkedSave.read(out.toByteArray().inputStream()).first
            assertTrue(copy.transfers is TransferLog)
            assertArrayEquals(bytes(source),bytes(copy.transfers))
        }
    }
}
