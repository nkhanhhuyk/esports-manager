package dev.uem.v3

import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class CatalogueTest {
    @Test fun launchTablesAndPairedSpawns() {
        val heroes=Cast.heroes
        assertEquals(120,heroes.map { it.kit.name }.distinct().size)
        assertEquals(listOf(18,18,18,20,16,16,14),School.entries.map { s->heroes.count { it.school==s } })
        assertEquals(List(6){20},(0..5).map { role->heroes.count { it.role==role } })
        assertTrue(heroes.all { it.kit.skills.size==4 && it.kit.passive.isNotEmpty() && it.reach in listOf(2,25,36) })
        assertEquals(72,Cast.operatives.map { it.name }.distinct().size)
        assertTrue(Cast.operatives.all { it.actions.size==4 })
        assertEquals(List(6){12},Corps.entries.map { c-> Cast.operatives.count { it.corps==c } })
        assertEquals(180,Relic.entries.map { it.title }.distinct().size)
        val groups=listOf("Basic","Intermediate","Physical","Magic","Defence","Tempo","Hybrid","Aid","Jungle","Vision","Boots","Consumable")
        assertEquals(listOf(24,36,18,18,18,12,12,12,8,8,8,6),groups.map { n->Relic.entries.count { it.category==n } })
        assertTrue(Relic.entries.all { r-> r.part?.let { it.cost<r.cost && it.ordinal<r.ordinal } ?: true })
        assertEquals(60,Sigil.all.map { it.name }.distinct().size)
        assertEquals(18,Sigil.all.count { it.keystone })
        val selectable=Plan.entries.flatMap { plan ->
            heroes.flatMap { h->Sigil.page(h.role,h.id,Orders(plan)) }
        }
        assertEquals(Sigil.all.toSet(),selectable.toSet())
        assertEquals(16,Spell.entries.size)
        assertEquals(28,Creature.entries.size)
        val families=listOf(Creature.packs,Creature.buffs,Creature.river,Creature.minor,Creature.major,arrayOf(Creature.LEVIATHAN,Creature.HYDRA))
        assertEquals(listOf(10,4,4,4,4,2),families.map { it.size })
        assertEquals(Creature.entries.toSet(),families.flatMap { it.toList() }.toSet())
        for (map in Basin.entries) {
            // The calendar can start before the rotation epoch in 2027.
            for (side in 0..1) for (round in 0..5) for (variant in -28..-1)
                assertEquals(map.boss(side,round,variant+28,0),map.boss(side,round,variant,0))
            for (lane in LaneRoad.routes) for (k in 1..lane.lastIndex) assertTrue(map.grid.clear(lane[k-1],lane[k]))
            val sites=(map.nests+map.pit).flatMap { listOf(it,Battlefield.mirror(it)) }
            assertEquals(18,sites.distinct().size)
            assertTrue(sites.all { map.grid.open(it) })
        }
        assertEquals(16,District.venues.size)
        assertEquals(60,Depot.models.map { it.name }.distinct().size)
        assertEquals(listOf(10,4,10,12,5,4,5,6,4),Pattern.entries.map { p->Depot.models.count { it.type==p } })
        assertEquals(4,Depot.blades.size)
        assertEquals(24,Depot.modules.size)
        assertEquals(12,Canister.entries.size)
        assertEquals(6,Guard.entries.size)
        assertEquals(4,Rig.entries.size)
    }

    @Test fun budgetsAndKitAvailability() {
        val guns=mutableSetOf<Int>()
        val shields=mutableSetOf<Guard>()
        val utility=mutableSetOf<Canister>()
        val kits=mutableSetOf<Int>()
        for (op in Cast.operatives) for (round in 1..26) for (gun in Gun.entries) {
            val funds=if (round==1) 800 else 5600
            val gear=Depot.buy(op,gun,funds,round,round%11,District.venues[round%16],Plan.entries[round%3])
            assertTrue(gear.cost<=funds)
            assertTrue(gear.grenade==null || gear.guard==null)
            guns+=gear.model.id
            gear.grenade?.let { utility+=it }
            gear.guard?.let { shields+=it }
            gear.gadget?.let { kits+=it.id }
        }
        assertEquals(Canister.entries.toSet(),utility)
        assertEquals(Guard.entries.toSet(),shields)
        assertEquals(60,guns.size)
        assertEquals(24,kits.size)
    }

    @Test fun autoDraftAndConflictingPicksAreDeterministic() {
        val w=Universe(Geography { File("src/main/assets",it).readText() },"saffron",2027)
        assertEquals(Orders(),Json.decodeFromString<Orders>("{}"))
        val a=Orders(draft=listOf(15,14,13,12,11,10),sigil=3)
        assertEquals(a,Json.decodeFromString<Orders>(Json.encodeToString(a)))
        for (g in Sport.entries) for (week in 0..2) {
            val f=Fixture(g,2027,week,1,2)
            val m=Engine.play(w,f,a,a,true)
            val field=m.scenes.first().frames.first().field!!
            assertEquals(12,field.draft.distinct().size)
            assertTrue(a.draft.all { it in field.draft })
            assertEquals(m.score,Engine.play(w,f,a,a,false).score)
            assertEquals(m,Engine.replay(w,m.score))
            if (g==Sport.TIDE) {
                for (k in field.builds) {
                    assertEquals(4,k.page.distinct().size)
                    assertEquals(3,k.page.first().path)
                    assertTrue(k.page.first().keystone)
                    assertNotEquals(3,k.page.last().path)
                }
            } else assertEquals(12,field.loads.size)
        }
    }
}
