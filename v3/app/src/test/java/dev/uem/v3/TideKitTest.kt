package dev.uem.v3

import java.io.File
import org.junit.Assert.*
import org.junit.Test
import kotlinx.serialization.json.Json

class TideKitTest {
    private val world=Universe(Geography { File("src/main/assets",it).readText() },"compass",2027)
    @Test fun recipesTradeAndCompetitiveEligibility() {
        assertEquals(16,Spell.entries.size)
        assertTrue(Json.decodeFromString<Orders>("{}").spells.isEmpty())
        assertThrows(IllegalArgumentException::class.java) { Orders(spells=List(12){ 0 }) }
        for (r in Relic.entries) {
            val k=TideKit(1,Orders(),50,true)
            k.gold=r.cost
            r.part?.let {
                assertFalse(k.buy(r,1))
                generateSequence(it) { part->part.part }.toList().asReversed().forEach { part->assertTrue(k.buy(part,2)) }
            }
            assertTrue(k.buy(r,3))
            if (r.group=="Consumable") {
                assertEquals(r.title,k.view(3).tonic)
                assertFalse(k.buy(r,4))
                k.refresh(39,false,1)
                assertTrue(k.view(39).tonic.isEmpty())
                assertEquals(0,k.stats.sum())
                continue
            }
            assertEquals(listOf(r),k.items)
            assertEquals(0,k.gold)
            assertEquals(r.power,k.stats[r.family])
            assertFalse(k.buy(r,4))
            assertTrue(k.sell(r,5))
            assertEquals(r.cost*3/5,k.gold)
            assertEquals(0,k.stats.sum())
        }
    }

    @Test fun siegesSpellsAndShoppingAffectCompleteMatches() {
        val used=mutableSetOf<Spell>()
        val equipped=mutableSetOf<Relic>()
        var changed=0
        var stage3=0
        repeat(48) { i ->
            val f=Fixture(Sport.TIDE,2027,i%14,i*2,i*2+1)
            val a=Orders(Plan.entries[i%3])
            val b=Orders(Plan.entries[i/3%3])
            val game=Engine.play(world,f,a,b,true)
            val fields=game.scenes.flatMap { it.frames }.map { it.field!! }
            val start=fields.first().pieces
            for (side in 0..1) {
                val own=start.filter { it.side==side }
                for (l in 0..2) {
                    assertEquals(3,own.count { it.lane==l && it.kind==Piece.SPIRE })
                    assertEquals(1,own.count { it.lane==l && it.kind==Piece.INHIBITOR })
                }
                assertEquals(2,own.count { it.kind==Piece.GUARD })
            }
            val structures=start.filter { it.kind in listOf(Piece.SPIRE,Piece.INHIBITOR,Piece.GUARD,Piece.HEART) }
            assertTrue(structures.all { fields.first().basin.grid.open(it.cell) })
            assertEquals(30,structures.map { it.cell }.distinct().size)
            for (field in fields) {
                for (o in field.pieces) if (o.hp<o.max && o.kind in listOf(Piece.INHIBITOR,Piece.GUARD,Piece.HEART)) {
                    val own=field.pieces.filter { it.side==o.side }
                    when(o.kind) {
                        Piece.HEART -> assertFalse(own.any { it.kind==Piece.GUARD && it.hp>0 })
                        Piece.GUARD -> assertTrue(own.any { it.kind==Piece.INHIBITOR && it.hp==0 })
                        else -> assertFalse(own.any { it.kind==Piece.SPIRE && it.lane==o.lane && it.hp>0 })
                    }
                }
            }
            for ((id,k) in fields.last().builds.withIndex()) {
                assertTrue(k.items.size in 1..6 && k.gold>=0 && k.items.distinct()==k.items)
                equipped.addAll(k.items)
                assertEquals(2,k.spells.distinct().size)
                assertEquals(id%6==1,k.spells.contains(Spell.SUBJUGATE))
                if (k.stage==3) stage3++
                for (slot in k.spells.indices) if (k.casts[slot]>0) used.add(k.spells[slot])
            }
            val override=List(12) { if (it==0) Spell.OVERDRIVE.ordinal else -1 }
            if (Engine.play(world,f,a.copy(spells=override),b,true).beats!=game.beats) changed++
            assertEquals(game.score,Engine.play(world,f,a,b,false).score)
        }
        println("48 games: spells=$used final items=$equipped stage III=$stage3 changed=$changed")
        assertEquals(Spell.entries.toSet(),used)
        assertTrue(changed>0 && stage3>0)
    }
}
