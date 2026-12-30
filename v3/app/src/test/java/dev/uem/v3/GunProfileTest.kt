package dev.uem.v3

import java.io.File
import org.junit.Assert.*
import org.junit.Test

/** Compare the same fixtures across revisions. Targets and definitions in MATCH_BENCHMARKS.md. */
class GunProfileTest {
    private enum class Family(val share:Double,val tolerance:Double,val heads:Double?) {
        RIFLE(73.2,5.0,53.2), SCOPE(8.0,3.0,11.8), PISTOL(12.0,4.5,74.5),
        SMG(5.1,3.0,55.8), SHOTGUN(.46,1.0,null), OTHER(1.2,1.5,null)
    }

    @Test fun onlyCinnabarsNewRetakesGetAnExtraSecond() {
        for(d in District.venues) {
            assertEquals(d.relayTicks(32),d.relayTicks(34))
            assertEquals(if(d==District.CINNABAR) 4 else 0,d.relayTicks(36)-d.relayTicks(34))
        }
    }

    @Test fun contactSeparatesLimbTorsoAndHead() {
        val t=Pattern.ASSAULT
        val ranks=listOf(ContactZone.LEG,ContactZone.ARM,ContactZone.CHEST,ContactZone.STOMACH,ContactZone.HEAD)
        val damage=ranks.map { Gunplay.damage(t,it,18,false) }
        assertTrue(damage.zipWithNext().all { it.first<it.second })
        assertEquals(ContactZone.HEAD,Gunplay.zone(t,.30,.15))
        assertEquals(ContactZone.CHEST,Gunplay.zone(Pattern.SNIPER,.30,.15))
        assertTrue(Gunplay.damage(Pattern.SNIPER,ContactZone.CHEST,108,false)>=100)
    }

    @Test fun opposingKillsAcrossAllSixteenVenues() {
        val counts=IntArray(Family.entries.size)
        val heads=IntArray(counts.size)
        val zones=IntArray(ContactZone.entries.size)
        val weapons=Depot.models.associate { it.name to it.type }
        var taps=0
        var full=0
        var rounds=0
        var plants=0
        for ((j,seed) in listOf("field-check","rally","mirror","lantern").withIndex()) {
            val w=Universe(Geography { File("src/main/assets",it).readText() },seed,2027)
            for ((i,venue) in District.venues.withIndex()) {
                val f=Fixture(Sport.WIRE,2027,i%8,2*i,2*i+1,venue.name)
                val m=Engine.play(w,f,Orders(Plan.entries[(i+j)%3]),Orders(Plan.entries[(i/3+j+1)%3]),true)
                for (s in m.scenes) {
                    rounds++
                    if(s.frames.any { it.fuse>0 }) plants++
                    for (e in s.casts) {
                        if (!e.lethal) continue
                        assertNotEquals(e.from/6,e.to/6)
                        if(e.type!=Effect.FIRE) {
                            counts[Family.OTHER.ordinal]++
                            continue
                        }
                        val v=requireNotNull(e.volley)
                        val zone=requireNotNull(v.lastZone)
                        assertEquals(zone==ContactZone.HEAD,v.lastHead)
                        if(!v.lastHead) assertEquals(zone.name,e.shotLabel)
                        val type=if(e.name==Gun.FLICK.title) Pattern.PISTOL else weapons.getValue(e.name)
                        val family=when(type) {
                            Pattern.PISTOL,Pattern.AUTO_PISTOL -> Family.PISTOL
                            Pattern.SNIPER,Pattern.DMR -> Family.SCOPE
                            Pattern.SMG -> Family.SMG
                            Pattern.SHOTGUN -> Family.SHOTGUN
                            else -> Family.RIFLE
                        }
                        zones[zone.ordinal]++
                        counts[family.ordinal]++
                        if(v.lastHead) heads[family.ordinal]++
                        if(v.oneTap) {
                            taps++
                            if(e.amount==100) full++
                        }
                    }
                }
            }
        }
        val total=counts.sum()
        println("Rounds $rounds, plants $plants, kills $total, zones head/chest/stomach/arm/leg ${zones.toList()}, taps $taps, from 100 $full")
        assertTrue(total>5000 && zones.all { it>0 } && full in 1 until taps)
        assertEquals(51.9,100.0*heads.sum()/total,4.5)
        for (family in Family.entries) {
            val n=counts[family.ordinal]
            val h=heads[family.ordinal]
            println("$family kills $n, head finishes $h")
            assertTrue(n>0)
            assertEquals(family.name,family.share,100.0*n/total,family.tolerance)
            if(family.heads!=null) assertEquals(family.name,family.heads,100.0*h/n,8.0)
        }
    }
}
