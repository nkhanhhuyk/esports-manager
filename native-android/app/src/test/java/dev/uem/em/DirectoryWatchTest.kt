package dev.uem.em
import dev.uem.em.core.Dates
import dev.uem.em.mgmt.*
import dev.uem.em.model.*
import org.junit.Assert.*
import org.junit.Test

class DirectoryWatchTest {
    @Test fun alertsOnlyForNewMatches() {
        val w=World("x","test",Dates.day(2028,6,1),2028,listOf("lol"))
        repeat(65) {
            w.players.add(Player(it,"A","B","P$it",Dates.day(2008,1,1),"KR","lol",listOf("mid"),
                dev.uem.em.model.Skills(86),DoubleArray(3),ca=65.0,nat2="SG"))
        }
        val f=PlayerFilter(title="lol",role="mid",status=1,maxAge=21,country="SG",ability=70)
        val watch=DirectoryWatch(f,true,DirectoryWatch.scan(w,f).ids)
        w.directoryWatches.add(watch)
        for (id in listOf(0,31,32,64)) w.players[id].ca=80.0
        DirectoryWatch.apply(w,DirectoryWatch.changes(w))
        assertArrayEquals(intArrayOf(0,31,32,64),watch.recent)
        assertEquals(1,w.inbox.size)
        DirectoryWatch.apply(w,DirectoryWatch.changes(w))
        assertEquals(1,w.inbox.size)
        w.players[2].ca=85.0
        watch.alerts=false
        assertTrue(DirectoryWatch.changes(w).isEmpty())
        assertEquals(5,DirectoryWatch.scan(w,f).count)
        assertEquals(0,DirectoryWatch.scan(w,f.copy(maxAge=19)).count)
    }
}
