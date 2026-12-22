package dev.uem.em

import dev.uem.em.mgmt.Generations
import org.junit.Assert.*
import org.junit.Test

class GenerationsTest {
    @Test fun repeatableExhibitionEndsAtThree() {
        fun team(id: Int,rating: Double)=Generations.Season(id,2025+id,1500.0,8,2,listOf(0,1),listOf(rating,rating))
        val a=team(0,1.1)
        val b=team(1,1.0)
        assertTrue(Generations.chance(a,b)>.5)
        repeat(20) {
            val score=Generations.exhibition(a,b,"test",it)
            assertEquals(3,maxOf(score.first,score.second))
            assertEquals(score,Generations.exhibition(a,b,"test",it))
        }
    }
}
