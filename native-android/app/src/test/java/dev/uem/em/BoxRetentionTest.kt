package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.game.Advance
import dev.uem.em.game.BoxRetention
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.persist.SaveStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Save old box scores (Settings): with top-flight leagues on None, world championships on All, 2D replays on None and
 * a followed team's games kept for good, the season's end removes exactly the box scores the settings drop — the
 * results and statistics stay — keeps the rest, strips old replays, and the choice survives a save and load.
 */
class BoxRetentionTest {
    @Test
    fun oldBoxScoresFollowTheSettings() {
        TestData.init()
        val dir = File("build/box-retention").apply { deleteRecursively(); mkdirs() }
        val store = SaveStore(dir)
        BoxStore.clear(); BoxStore.store = store.pages()
        try {
            val w = WorldGen.create(TestData.source, "retention", "Ret", Dates.day(2026, 11, 21), titles = listOf("lol", "valorant"))
            val followed = w.teams.first { it.titleId == "lol" && it.active && it.leagueId >= 0 && w.leagues[it.leagueId].tier == 1 && !w.leagues[it.leagueId].academy && it.parentId < 0 }
            w.followed.add(followed.id)
            w.boxKeep["league"] = 0
            w.boxKeep["worlds"] = BoxRetention.ALL
            w.boxKeep["mine"] = BoxRetention.ALL
            w.boxKeep["replays"] = 0
            val start = w.season
            while (w.season == start) Advance.run(w, 30)
            val out = StringBuilder()
            fun kindOf(f: dev.uem.em.model.Fixture) = BoxRetention.kindOf(w, w.comps[f.compId])
            val last = w.fixtures.filter { it.done && w.comps[it.compId].season == start }
            val league = last.filter { kindOf(it) == "league" && it.a != followed.id && it.b != followed.id }
            val mine = last.filter { kindOf(it) == "league" && (it.a == followed.id || it.b == followed.id) }
            val worlds = last.filter { kindOf(it) == "worlds" }
            out.appendLine("last season: ${league.size} league games, ${mine.size} of the followed team, ${worlds.size} world championship games")
            assertTrue(league.isNotEmpty() && mine.isNotEmpty() && worlds.isNotEmpty())
            // League box scores went (the result stays); the followed team's and the world championship's stayed.
            assertTrue("league box scores removed", league.all { it.page == BoxRetention.DELETED && BoxStore.get(w, it.id) == null })
            assertTrue("results stay", league.all { it.winner >= 0 && it.scoreA + it.scoreB > 0 })
            assertTrue("followed team's box scores kept", mine.all { BoxStore.get(w, it.id) != null })
            val wr = worlds.mapNotNull { BoxStore.get(w, it.id) }
            assertEquals("world championship box scores kept", worlds.size, wr.size)
            assertTrue("old 2D replays stripped", wr.all { r -> r.games.all { it.replay == null } })
            // Running it again removes nothing more.
            val again = BoxRetention.apply(w)
            assertEquals(0, again.deleted)
            out.appendLine("pages on disk: %.1f MB".format(store.pages().bytes(w.pagesName()) / 1_048_576.0))
            // The settings survive a save and load.
            store.save("ret", w)
            val back = store.load("ret")
            assertEquals(0, back.boxKeep["league"]); assertEquals(BoxRetention.ALL, back.boxKeep["worlds"])
            assertEquals(BoxRetention.DELETED, back.fixtures[league.first().id].page)
            assertNotNull(BoxStore.get(back, worlds.first().id))
            assertNull(BoxStore.get(back, league.first().id))
            println(out); File("build/box-retention.txt").writeText(out.toString())
        } finally { BoxStore.store = null; BoxStore.clear() }
    }
}
