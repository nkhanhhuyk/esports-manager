package dev.uem.em

import dev.uem.em.mgmt.SeasonForm
import dev.uem.em.model.*
import org.junit.Test
import org.junit.Assert.*

class SeasonFormTest {
    @Test fun benchGamesAreSkippedAndResultUsesSeriesSide() {
        fun game(id: Int, win: Int) = GameRecord(win, 55, "", blue = 1,
            lines = listOf(Line(id, 1, "mid", rating = 1.14, s = doubleArrayOf())))
        val record = MatchRecord(2, 31, listOf(game(9, 1), game(4, 1), game(9, 0)))
        val points = SeasonForm.points(record, 9)
        assertEquals(listOf(1, 3), points.map { it.game })
        assertEquals(listOf(true, false), points.map { it.win })
        assertEquals(1.14, points.first().rating, .00001)
        assertTrue(SeasonForm.points(record, 999).isEmpty())
    }
}
