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
        val p=Player(0,"A","B","P",0,"KR","lol",t.lineup,dev.uem.em.model.Skills(DoubleArray(86){60.0}),DoubleArray(3){90.0})
        val a=Ratings.base(p,t,t.lineupRoles.first())
        Ratings.base(p,t,t.lineupRoles.last())
        assertSame(a,Ratings.base(p,t,t.lineupRoles.first()))
        p.attrs.fill(80.0)
        p.attrVersion++
        val b=Ratings.base(p,t,t.lineupRoles.first())
        assertTrue(b.c>a.c)
        assertNull(b.next)
        p.ratingCache=null
        val before=Ratings.phases(p,t,t.lineupRoles.first())
        assertSame("made once an attribute version",before,Ratings.phases(p,t,t.lineupRoles.first()))
        p.ratingCache=null
        assertArrayEquals(before,Ratings.phases(p,t,t.lineupRoles.first()),0.0)
    }

    /** The counter tables of the patches that are over are not kept: two a game, and an old one asked for again is the same as before. */
    @Test fun counterTablesOfOldPatchesGo() {
        TestData.init()
        dev.uem.em.sim.Counters.trim()
        val patches=List(6) { dev.uem.em.sim.Patch(emptyMap(),emptyMap(),seedKey="counters",n=it) }
        for(id in listOf("lol","mlbb")) {
            val t=Catalogue.get(id)
            val some=t.characters.map { it.id }.shuffled(java.util.Random(4)).take(12)
            fun all(p:dev.uem.em.sim.Patch)=some.flatMap { a -> some.map { b -> dev.uem.em.sim.Counters.score(t,p,a,b) } }
            val first=all(patches[0])
            assertTrue("a patch moves matchups",first!=all(patches[1]))
            val view=dev.uem.em.sim.Counters.view(t,patches[1])
            for(p in patches) dev.uem.em.sim.Counters.view(t,p)
            assertEquals("the same answers after its table was dropped",first,all(patches[0]))
            assertEquals("a page that still holds an old view reads on",all(patches[1]),some.flatMap { a -> some.map { b -> view.score(a,b) } })
            assertSame("the patch used last is not made again",dev.uem.em.sim.Counters.view(t,patches[1]),dev.uem.em.sim.Counters.view(t,patches[1]))
        }
        assertEquals("two patches a game",4,dev.uem.em.sim.Counters.kept())
        dev.uem.em.sim.Counters.trim()
        assertEquals(0,dev.uem.em.sim.Counters.kept())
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
        for(i in 0 until n) compact[i]=Ratings.Base(1.0,2.0,65536L+i)
        val end=used()
        println("Index comparison for $n single-role caches: map ${mid-baseline} bytes, compact ${end-mid} bytes")
        assertEquals(n,old.count { it!=null })
        assertEquals(n,compact.count { it!=null })
    }
}
