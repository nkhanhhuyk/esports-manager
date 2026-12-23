package dev.uem.em

import dev.uem.em.mgmt.ChampionshipSkins
import dev.uem.em.model.*
import dev.uem.em.titles.Catalogue
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.protobuf.ProtoBuf
import org.junit.Assert.*
import org.junit.Test

@OptIn(ExperimentalSerializationApi::class)
class ChampionshipSkinsTest {
    @Test fun onlyParticipantsAndOneLaunchEvenAfterReload() {
        TestData.init()
        for (title in listOf("lol","cs2","valorant","mlbb","hok","wildrift","dota2")) {
            val w = World("skins","test",20,2027,listOf(title))
            val org = Org(0,"Home","H","KR","KR",teams=mutableListOf(0))
            w.orgs.add(org)
            w.teams.add(Team(0,0,title,"Home","H","KR"))
            val t = Catalogue.get(title)
            repeat(4) { id ->
                val p = Player(id,"A","B","P$id",0,"KR",title,t.lineup,dev.uem.em.model.Skills(86),DoubleArray(3))
                t.characters.firstOrNull()?.let { p.profChar[it.id] = 96.0 }
                w.players.add(p)
            }
            val c = Competition(0,"Final","F",title,2027,CompTier.WORLDS,entrants=emptyList(),stages=ArrayList(),
                status=2,placements=mutableListOf(0),defKey="$title:worlds:playin")
            w.comps.add(c)
            c.pstats[0] = CompStats(0,gp=6)
            c.pstats[1] = CompStats(0,gp=1)
            c.pstats[2] = CompStats(0,gp=0)
            c.pstats[3] = CompStats(1,gp=5)
            val money = org.balance
            val fans = org.fans
            ChampionshipSkins.launch(w,c)
            assertNull(c.skinLine)
            assertTrue(org.ledger.isEmpty())
            c.defKey = "$title:worlds"
            fun copy() = ProtoBuf.decodeFromByteArray(Competition.serializer(),ProtoBuf.encodeToByteArray(Competition.serializer(),c))
            assertNull(copy().skinLine)
            ChampionshipSkins.launch(w,c)
            val line = c.skinLine!!
            assertEquals(listOf(0,1),line.designs.map { it.player })
            assertTrue(line.designs.all { it.target.isNotEmpty() })
            assertTrue(line.revenue>0 && line.fans>0)
            assertEquals(money + line.revenue,org.balance,0.001)
            assertEquals(line.fans.toDouble(),org.fans-fans,0.51)
            assertEquals(1,ChampionshipSkins.history(w,null,1).size)
            assertTrue(ChampionshipSkins.history(w,null,2).isEmpty())
            w.players[0].handle = "renamed"
            val restored = copy()
            assertEquals(line,restored.skinLine)
            assertEquals("P0",restored.skinLine!!.designs.first().handle)
            ChampionshipSkins.launch(w,restored)
            assertEquals(1,org.ledger.size)
            assertEquals(1,w.news.size)
        }
    }

    /** Two teams of five in one game: the first five win every world championship asked for. */
    private fun world(title: String, known: (Int) -> List<String>): World {
        TestData.init()
        val w = World("skins", "test", 20, 2027, listOf(title)); val t = Catalogue.get(title)
        for (k in 0..1) {
            w.orgs.add(Org(k, "Club $k", "C$k", "KR", "KR", teams = mutableListOf(k)))
            w.teams.add(Team(k, k, title, "Club $k", "C$k", "KR"))
            t.lineup.forEachIndexed { i, role ->
                val id = k * 5 + i
                val p = Player(id, "A", "B", "P$id", 0, "KR", title, listOf(role), dev.uem.em.model.Skills(86), DoubleArray(3), teamId = k)
                known(id).forEachIndexed { n, c -> p.profChar[c] = 95.0 - 5 * n - i * 0.1 }
                w.players.add(p)
            }
        }
        return w
    }

    private fun worlds(w: World, season: Int, mvp: Int, finalsMvp: Int, finals: List<GameRecord> = emptyList()): Competition {
        val title = w.titles.single(); val id = w.comps.size
        val fx = Fixture(w.fixtures.size, id, 0, title, 100 * id, 0, 1, 5, done = true, scoreA = 3).also { it.mvp = finalsMvp }
        w.fixtures.add(fx)
        if (finals.isNotEmpty()) dev.uem.em.game.BoxStore.put(w, MatchRecord(fx.id, fx.day, finals))
        val stage = Stage("Playoffs", StageType.SINGLE_ELIM, fx.day, 5).also { it.fixtureIds.add(fx.id) }
        stage.bracket.add(BracketNode("F", 0, "Final", "", "", 2, true, 5, fixtureId = fx.id))
        val c = Competition(id, "Worlds $season", "W", title, season, CompTier.WORLDS, entrants = emptyList(), stages = arrayListOf(stage),
            status = 2, placements = mutableListOf(0, 1), defKey = "$title:worlds")
        c.mvp = mvp
        for (p in w.players) c.pstats[p.id] = CompStats(p.teamId, gp = 5)
        w.comps.add(c)
        return c
    }

    /** The owner's rules of 23 Dec 2026: nobody of the winners has the same skin, the MVPs' differ too, and nobody chooses what they already have. */
    @Test fun noTwoSkinsTheSame() {
        for (title in listOf("lol", "mlbb", "valorant", "cs2")) {
            TestData.init(); dev.uem.em.game.BoxStore.clear()
            val t = Catalogue.get(title)
            // Everyone is best on the same characters: without the rules, five champions would choose the first one.
            val pool = t.characters.map { it.id }.take(12)
            val w = world(title) { pool }
            val chosen = HashMap<Int, MutableList<String>>()
            // The event's MVP: a champion, then a player of the beaten finalists, then the same champion who is the final's MVP.
            for ((k, m) in listOf(2 to 4, 7 to 4, 4 to 4).withIndex()) {
                val c = worlds(w, 2027 + k, m.first, m.second)
                ChampionshipSkins.launch(w, c)
                val line = c.skinLine!!.designs
                assertEquals("$title: five skins", 5, line.map { it.target }.distinct().size)
                assertTrue(line.all { it.target.isNotEmpty() })
                val (event, final) = c.mvpSkins
                assertEquals(listOf("worlds", "finals"), listOf(event.kind, final.kind))
                assertTrue("$title: the final MVP's is none of the champions' (${final.name})", line.none { it.target == final.target })
                if (event.team == 0) assertTrue("$title: nor the event MVP's (${event.name})", line.none { it.target == event.target } && event.target != final.target)
                else if (title != "cs2") assertEquals("$title: another team's MVP is free to choose a champion's", pool.first(), event.target)
                for (d in line) chosen.getOrPut(d.player) { ArrayList() }.add(d.target)
                for (s in c.mvpSkins) chosen.getOrPut(s.player) { ArrayList() }.add(s.target)
            }
            for ((p, l) in chosen) assertEquals("$title: P$p never chooses the same twice: $l", l.size, l.distinct().size)
            assertEquals("$title: three championships, three finals and one event MVP", 7, chosen.getValue(4).size)
        }
        dev.uem.em.game.BoxStore.clear()
    }

    /** Who is better on a character both want keeps it, and a character played in the final makes the final MVP's skin. */
    @Test fun theBetterPlayerKeepsAContestedOne() {
        TestData.init(); dev.uem.em.game.BoxStore.clear()
        val t = Catalogue.get("lol"); val pool = t.characters.map { it.id }
        val w = world("lol") { id -> if (id == 3) listOf(pool[0], pool[1], pool[2]) else listOf(pool[0], pool[10 + id], pool[20 + id]) }
        w.players[3].profChar[pool[0]] = 99.0
        val lines = listOf(pool[40], pool[41])
        val game = { n: Int, hero: String, rating: Double -> GameRecord(0, 1800, "", lines = listOf(Line(1, 0, "jungle", hero, s = DoubleArray(t.stats.size)).also { it.rating = rating })) }
        val c = worlds(w, 2027, mvp = 3, finalsMvp = 1, finals = listOf(game(0, lines[0], 6.0), game(1, lines[1], 9.5)))
        ChampionshipSkins.launch(w, c)
        val by = c.skinLine!!.designs.associate { it.player to it.target }
        assertEquals("the best on it", pool[0], by[3])
        // P1 played two characters at the event: the skin is made for one of them, the final MVP's for the other one.
        assertEquals(lines[1], by[1])
        assertEquals(lines[0], c.mvpSkins.single { it.kind == "finals" }.target)
        assertTrue("news names the skins", w.news.any { n -> "P3 – ${t.charIndex.getValue(pool[0]).name}" in n.body })
        dev.uem.em.game.BoxStore.clear()
    }

    /** A collection of an older version with one character twice gets corrected once, and nothing else of it changes. */
    @Test fun olderCollectionsAreCorrected() {
        TestData.init(); dev.uem.em.game.BoxStore.clear()
        val t = Catalogue.get("lol"); val pool = t.characters.map { it.id }
        val w = world("lol") { id -> listOf(pool[id], pool[10 + id], pool[20 + id]) }
        val c = worlds(w, 2027, mvp = 0, finalsMvp = 2)
        val old = (0..4).map { SignatureSkin(it, "old$it", if (it == 3) pool[2] else pool[it], "x") }
        c.skinLine = ChampionshipLine(0, old, 1234, 3702, 9)
        ChampionshipSkins.backfill(w)
        val line = c.skinLine!!
        assertEquals("sales stay", listOf(1234, 3702, 9), listOf(line.sold, line.revenue, line.fans))
        assertEquals("the player who is best on it keeps it", old.filter { it.player != 3 }, line.designs.filter { it.player != 3 })
        assertEquals(SignatureSkin(3, "old3", pool[3], t.charIndex.getValue(pool[3]).name), line.designs[3])
        assertTrue(c.mvpSkins.size == 2 && c.mvpSkins.none { s -> line.designs.any { it.target == s.target } })
        assertNotEquals(c.mvpSkins[0].target, c.mvpSkins[1].target)
        val mvps = c.mvpSkins
        ChampionshipSkins.backfill(w)
        assertEquals("only once", line, c.skinLine); assertEquals(mvps, c.mvpSkins)
        assertTrue(w.orgs.all { it.ledger.isEmpty() } && w.news.isEmpty())
    }

    /**
     * The owner's picture of Worlds 2028 (a career of the first build of 23 Dec 2026): the event's MVP, the champions' mid
     * laner, had the Ekko of their own jungler. When the career is opened they get another skin and nothing else changes; a
     * championship played with these players gives them one of their own at once.
     */
    @Test fun theWorldsMvpOfTheChampionsHasTheirOwnSkin() {
        TestData.init(); dev.uem.em.game.BoxStore.clear()
        val t = Catalogue.get("lol")
        fun id(name: String) = t.characters.single { it.name == name }.id
        val five = listOf("Tahm Kench", "Ekko", "Irelia", "Ezreal", "Thresh")
        // The mid laner is at their best on the jungler's champion, then on the one of their own championship skin.
        fun players() = world("lol") { p -> when (p) { 2 -> listOf(id("Irelia"), id("Ekko"), id("Ahri")); 4 -> listOf(id("Thresh"), id("Shaco"), id("Nautilus")); in 0..4 -> listOf(id(five[p]), id("Ornn"), id("Jax")); else -> listOf(id("Azir")) } }
        val w = players()
        val c = worlds(w, 2028, mvp = 2, finalsMvp = 4)
        val line = ChampionshipLine(0, five.mapIndexed { i, n -> SignatureSkin(i, "P$i", id(n), n) }, 43_287, 129_861, 1_100)
        val final = MvpSkin("finals", 4, 0, "P4", id("Shaco"), "Shaco", 21_632, 108_160, 550)
        val event = MvpSkin("worlds", 2, 0, "P2", id("Ekko"), "Ekko", 21_621, 108_105, 550)
        c.skinLine = line; c.mvpSkins = listOf(event, final)
        ChampionshipSkins.backfill(w)
        assertEquals("the champions' five stay", line, c.skinLine)
        assertEquals("only the event MVP's skin is another one", listOf(event.copy(target = id("Ahri"), name = "Ahri"), final), c.mvpSkins)
        // The same players win it with the rules in place.
        val v = players(); val d = worlds(v, 2028, mvp = 2, finalsMvp = 4)
        ChampionshipSkins.launch(v, d)
        assertEquals(five.toSet(), d.skinLine!!.designs.map { it.name }.toSet())
        assertEquals(listOf("Ahri", "Shaco"), d.mvpSkins.map { it.name })
        // An event MVP of the beaten finalists may have a champion's.
        val u = players(); u.players[7].profChar[id("Ekko")] = 99.0
        val e = worlds(u, 2028, mvp = 7, finalsMvp = 4)
        ChampionshipSkins.launch(u, e)
        assertEquals(listOf("Ekko", "Shaco"), e.mvpSkins.map { it.name })
    }

    /** The first build of 23 Dec 2026 gave out MVP skins before the rules were there: only what breaks them changes, once. */
    @Test fun mvpSkinsFromBeforeTheRulesAreCorrected() {
        TestData.init(); dev.uem.em.game.BoxStore.clear()
        val t = Catalogue.get("lol"); val pool = t.characters.map { it.id }
        val w = world("lol") { id -> listOf(pool[id], pool[10 + id], pool[20 + id]) }
        fun name(id: String) = t.charIndex.getValue(id).name
        fun mvp(kind: String, p: Int, id: String) = MvpSkin(kind, p, w.players[p].teamId, "old$p", id, name(id), 500, 2500, 7)
        // 2027: two champions with one skin, the final's MVP with a champion's, the event's MVP with the final MVP's.
        val a = worlds(w, 2027, mvp = 4, finalsMvp = 2)
        a.skinLine = ChampionshipLine(0, (0..4).map { SignatureSkin(it, "old$it", if (it == 3) pool[2] else pool[it], "x") }, 1234, 3702, 9)
        a.mvpSkins = listOf(mvp("worlds", 4, pool[2]), mvp("finals", 2, pool[2]))
        // 2028: all as it should be, with an event MVP of another team who has a champion's.
        val b = worlds(w, 2028, mvp = 7, finalsMvp = 0)
        b.skinLine = ChampionshipLine(0, (0..4).map { SignatureSkin(it, "old$it", pool[10 + it], "x") }, 10, 30, 1)
        b.mvpSkins = listOf(mvp("worlds", 7, pool[10]), mvp("finals", 0, pool[20]))
        val fine = b.skinLine to b.mvpSkins
        ChampionshipSkins.backfill(w)
        val line = a.skinLine!!.designs.map { it.target }
        assertEquals("five skins", 5, line.distinct().size)
        val (event, final) = a.mvpSkins
        assertEquals("both MVP skins are nobody else's", 7, (line + event.target + final.target).distinct().size)
        for (s in a.mvpSkins) assertEquals("sales and names stay", mvp(s.kind, s.player, s.target), s)
        assertTrue("nothing they already have", final.target !in listOf(pool[2], pool[12]) && event.target !in listOf(pool[4], pool[14]))
        assertEquals("a collection within the rules stays", fine, b.skinLine to b.mvpSkins)
        val after = a.skinLine to a.mvpSkins
        ChampionshipSkins.backfill(w)
        assertEquals("only once", after, a.skinLine to a.mvpSkins)
        assertTrue(w.orgs.all { it.ledger.isEmpty() } && w.news.isEmpty())
    }
}
