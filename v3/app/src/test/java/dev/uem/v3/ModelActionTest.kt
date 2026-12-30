package dev.uem.v3

import org.junit.Assert.*
import org.junit.Test

class ModelActionTest {
    private val player=Pose(0,0,100,100,0,0,Gun.FLICK,-1,0,0,0,0,0,0,0,1,true)
    private val live=Frame(listOf(player,player),0,0,0,0,-1,0,0)
    private fun beat(t:Int,kind:Effect,actor:Int=0)=Strike(t,actor,actor,kind,"Action",0,0,false)
    private val scene=Scene(0,0,0,0,List(10){ live }, listOf(
        beat(1,Effect.FIRE),beat(2,Effect.SLASH,1),beat(3,Effect.ARC).copy(absorbed=9),
        beat(4,Effect.BOMB),beat(5,Effect.SLASH),beat(9,Effect.RELOAD)),0,0,"")

    @Test fun seekOnlyMovesToThisPlayersEventsAndWraps() {
        assertEquals(1.12f,scene.nextModelAction(0,0f)!!,.001f)
        assertEquals(5.86f,scene.nextModelAction(0,1.12f)!!,.001f)
        assertEquals(9f,scene.nextModelAction(0,5.86f)!!,.001f)
        assertEquals(1.12f,scene.nextModelAction(0,9f)!!,.001f)
        assertEquals(2.86f,scene.nextModelAction(1,0f)!!,.001f)
        assertNull(scene.nextModelAction(2,0f))
    }

    @Test fun noActionForAnEliminatedPlayer() {
        val gone=live.copy(units=listOf(player.copy(hp=0),player))
        assertNull(scene.copy(frames=List(10){gone}).nextModelAction(0,0f))
        assertNull(scene.copy(casts=emptyList()).nextModelAction(0,0f))
    }
}
