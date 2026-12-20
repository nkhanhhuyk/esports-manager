package dev.uem.em
import dev.uem.em.model.World
import dev.uem.em.ui.*
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.protobuf.ProtoBuf
import org.junit.Assert.*
import org.junit.Test

class DashboardTest {
    @OptIn(ExperimentalSerializationApi::class)
    @Test fun preferences() {
        val w=World("x","test",100,2028,listOf("lol"))
        assertTrue(widget(w,"guide"))
        w.dashboard=listOf("hide/guide","Teams","Calendar")
        val copy=ProtoBuf.decodeFromByteArray(World.serializer(),ProtoBuf.encodeToByteArray(World.serializer(),w))
        assertFalse(widget(copy,"guide"))
        assertEquals(listOf(Screen.Teams,Screen.Schedule),copy.dashboard.mapNotNull { favouritePages[it] })
    }
}
