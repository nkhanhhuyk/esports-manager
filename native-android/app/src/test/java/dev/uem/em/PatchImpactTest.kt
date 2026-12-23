package dev.uem.em

import dev.uem.em.mgmt.PatchImpact
import dev.uem.em.model.*
import dev.uem.em.titles.*
import org.junit.Assert.*
import org.junit.Test

class PatchImpactTest {
    @Test fun comparesTheRightPatchAndNextOpponent() {
        TestData.init()
        val w = World("patch", "Patch", 10, 2027, listOf("lol"))
        val chars = Catalogue.get("lol").characters
        repeat(2) { i ->
            w.teams.add(Team(i,i,"lol","Team$i","T$i","KR",roster=mutableListOf(i)))
            val p = Player(i,"A","B","P$i",0,"KR","lol",listOf("mid"),dev.uem.em.model.Skills(86),DoubleArray(3))
            p.profChar[chars[i].id] = 90.0
            w.players.add(p)
        }
        w.fixtures.add(Fixture(0,0,0,"lol",11,1,0,5))
        val base = RoleMeta.current(null,"lol")
        w.patches.add(PatchRec("lol","1",5,"minor",emptyList(),roleMetas=base.joinToString(",")))
        w.patches.add(PatchRec("lol","2",9,"major",emptyList(),mapOf(chars[0].id to 2.0,chars[1].id to -1.0),
            roleMetas=(base.dropLast(1) + if (base.last()=="bot-mage") "bot-marksman" else "bot-mage").joinToString(",")))
        val data = PatchImpact.read(w,w.teams.first(),0)!!
        assertEquals(2.0,data.ours.single().delta,0.0)
        assertEquals(-1.0,data.theirs.single().delta,0.0)
        assertTrue(data.shifts.single().contains("→"))
        assertEquals("1",PatchImpact.read(w,w.teams.first(),1)!!.patch.version)
    }
}
