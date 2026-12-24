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

    /** The schedule's calendar: results of the teams shown, and for all teams of a game the number of matches (it said "WWW" on every day). */
    @Test fun calendarSigns() {
        fun f(a: Int, b: Int, winner: Int = -1) = dev.uem.em.model.Fixture(0, 0, 0, "lol", 100, a, b, 3, done = winner >= 0, winner = winner)
        val mine = setOf(1, 2)
        assertEquals("W", dev.uem.em.ui.dayMark(listOf(f(1, 7, 1)), mine, false))
        assertEquals("L•", dev.uem.em.ui.dayMark(listOf(f(8, 1, 8), f(2, 9)), mine, false))
        assertEquals("both are shown: one won, one lost", "WL", dev.uem.em.ui.dayMark(listOf(f(1, 2, 1)), mine, false))
        assertEquals("more than three signs", "4", dev.uem.em.ui.dayMark(List(4) { f(1, 7 + it) }, mine, false))
        val all = (0..20).toSet()
        assertEquals("1", dev.uem.em.ui.dayMark(listOf(f(1, 7, 1)), all, true))
        assertEquals("12", dev.uem.em.ui.dayMark(List(12) { f(it, it + 1, it) }, all, true))
    }
}
