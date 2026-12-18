package dev.uem.em

import dev.uem.em.sim.Ratings
import dev.uem.em.model.Player
import dev.uem.em.titles.Catalogue
import org.junit.Assert.*
import org.junit.Test
import java.util.concurrent.ConcurrentHashMap

class RatingMemoryTest {
    private class OldBase(val c:Double,val s:Double,val phaseC:DoubleArray,val phaseS:DoubleArray)
    @Test fun replacesStaleEntries() {
        TestData.init()
        val t=Catalogue.get("lol")
        val p=Player(0,"A","B","P",0,"KR","lol",t.lineup,DoubleArray(86){60.0},DoubleArray(3){90.0})
        val a=Ratings.base(p,t,t.lineupRoles.first())
        Ratings.base(p,t,t.lineupRoles.last())
        assertSame(a,Ratings.base(p,t,t.lineupRoles.first()))
        p.attrs.fill(80.0)
        p.attrVersion++
        val b=Ratings.base(p,t,t.lineupRoles.first())
        assertTrue(b.c>a.c)
        assertNull(b.next)
        p.ratingCache=null
        assertArrayEquals(b.phaseC,Ratings.base(p,t,t.lineupRoles.first()).phaseC,0.0)
    }

    // Measure only the index overhead. Both layouts hold identical shared phase arrays.
    @Test fun compareIndexes() {
        if(System.getenv("UEM_INDEX")!="1") return
        val rt=Runtime.getRuntime()
        fun used():Long { repeat(3){System.gc();Thread.sleep(70)};return rt.totalMemory()-rt.freeMemory() }
        val values=DoubleArray(8)
        val n=50000
        val old=arrayOfNulls<Any>(n)
        val compact=arrayOfNulls<Any>(n)
        val baseline=used()
        for(i in 0 until n) {
            val map=ConcurrentHashMap<Long,Any>()
            map[-1L]=1L
            map[65536L+i]=OldBase(1.0,2.0,values,values)
            old[i]=map
        }
        val mid=used()
        for(i in 0 until n) compact[i]=Ratings.Base(1.0,2.0,values,values,65536L+i)
        val end=used()
        println("Index comparison for $n single-role caches: map ${mid-baseline} bytes, compact ${end-mid} bytes")
        assertEquals(n,old.count { it!=null })
        assertEquals(n,compact.count { it!=null })
    }
}
