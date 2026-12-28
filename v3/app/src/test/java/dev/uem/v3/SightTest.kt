package dev.uem.v3

import org.junit.Assert.*
import org.junit.Test

class SightTest {
    @Test fun packedSightMatchesLineSegmentsIncludingCornerContacts() {
        // A 104-cell interior crosses a word boundary mid-row. Compare every
        // direction to a geometric segment test against the closed centre tile.
        val grid=Battlefield.Grid("""
            #################
            #...............#
            #...............#
            #...............#
            #.......#.......#
            #...............#
            #...............#
            #...............#
            #################
        """.trimIndent(),17,9)
        assertEquals(104,grid.cells.size)
        val wall=grid.cell(8,4)
        for(a in grid.cells) {
            assertFalse(grid.clear(a,wall))
            assertFalse(grid.clear(wall,a))
            for(b in grid.cells) {
                var low=0.0
                var high=1.0
                fun overlap(start:Int,end:Int,centre:Int):Boolean {
                    if(start==end) return start==centre
                    val left=(centre-.5-start)/(end-start)
                    val right=(centre+.5-start)/(end-start)
                    low=maxOf(low,minOf(left,right))
                    high=minOf(high,maxOf(left,right))
                    return low<=high
                }
                val blocked=overlap(a%17,b%17,8) && overlap(a/17,b/17,4)
                assertEquals(!blocked,grid.clear(a,b))
                assertEquals(if(blocked) Short.MAX_VALUE.toInt() else grid.d2(a,b),grid.clearDistance2(a,b))
            }
        }
    }
}
