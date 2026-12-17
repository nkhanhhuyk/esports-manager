package dev.uem.em.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.test.core.app.ApplicationProvider
import dev.uem.em.TestData
import dev.uem.em.core.Dates
import dev.uem.em.faces.FaceConfig
import dev.uem.em.faces.FaceParts
import dev.uem.em.gen.WorldGen
import dev.uem.em.model.CareerEntry
import dev.uem.em.model.Player
import dev.uem.em.model.StaffSpell
import dev.uem.em.model.World
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Faces through the years: one face a season, at that age and in that season's club colours, from the career (moves,
 * games, staff jobs); the face of this season is the face shown everywhere else; an edited face keeps its look; the Hall
 * of Fame's face is the player's peak season; players with a photo keep it. Screenshot: build/screens/face-years.png.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w392dp-h900dp-xhdpi")
class FaceYearsTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    @After fun restore() { FaceArt.mode = "auto"; FaceArt.inline = false }

    private fun world(): World {
        TestData.init(); Pics.init(TestData.source); Pics.online = false
        FaceParts.init(TestData.source); assertTrue("face parts load", FaceParts.ready)
        return WorldGen.create(TestData.source, "faceyears", "FY", Dates.day(2026, 11, 21), titles = listOf("lol"))
    }

    private fun orgOf(w: World, teamId: Int) = w.teams.getOrNull(teamId)?.let { w.orgs[it.orgId] }

    /** A fictional player with a made-up career: club A for years, club B, a trial elsewhere, released, back at A. */
    private fun career(w: World): Triple<Player, Int, Int> {
        // A real-data world's clubs hold real players: a generated player (an amateur's) is put on a club, aged 27.
        val p = w.players.firstOrNull { !it.real && !it.retired && it.teamId >= 0 && Dates.ageAt(it.birth, w.day) in 24..30 && w.teams[it.teamId].nationalOf.isEmpty() }
            ?: w.players.first { !it.real && !it.retired && it.teamId < 0 }.also { q ->
                val club = w.teams.first { it.titleId == q.titleId && it.active && it.nationalOf.isEmpty() && it.kind.isEmpty() && it.parentId < 0 }
                w.teams.filter { q.id in it.roster }.forEach { it.roster.remove(q.id) }
                q.teamId = club.id; club.roster.add(q.id); q.birth = Dates.day(Dates.year(w.day) - 27, 3, 1)
            }
        val a = w.teams[p.teamId]
        val b = w.teams.first { it.titleId == p.titleId && it.orgId != a.orgId && it.nationalOf.isEmpty() && TeamColors.of(w.orgs[it.orgId]) != TeamColors.of(w.orgs[a.orgId]) }
        val c = w.teams.first { it.titleId == p.titleId && it.orgId != a.orgId && it.orgId != b.orgId && it.nationalOf.isEmpty() }
        val s0 = w.season
        p.career.clear(); p.stats.clear()
        p.career.add(CareerEntry(s0 - 8, w.day, a.id, "signed"))
        p.career.add(CareerEntry(s0 - 3, w.day, a.id, "transferred"))
        p.career.add(CareerEntry(s0 - 3, w.day, b.id, "transferred"))
        p.career.add(CareerEntry(s0 - 1, w.day, c.id, "trial"))
        p.career.add(CareerEntry(s0 - 1, w.day, b.id, "released"))
        p.career.add(CareerEntry(s0, w.day, a.id, "signed"))
        return Triple(p, a.id, b.id)
    }

    @Test fun facesFollowTheCareer() {
        val w = world()
        val (p, a, b) = career(w)
        val s0 = w.season
        val list = FaceYears.player(w, p)
        assertEquals("one face a season", (s0 - 8..s0).toList(), list.map { it.season })
        val clubs = list.map { it.teamId }
        assertEquals("the club of each season (a trial is not a move; released: no club)", List(5) { a } + List(2) { b } + listOf(-1, a), clubs)
        assertTrue("this season is now", list.last().now && list.dropLast(1).none { it.now })
        // Ages: one more a season (the last one is today's), the face of their age.
        // (The season just over may end after today: its face is today's age, as this season's.)
        for (i in 1 until list.size - 2) assertEquals("ages go up a year a season", list[i - 1].age + 1, list[i].age)
        assertTrue(list[list.size - 2].age - list[list.size - 3].age in 0..1)
        assertTrue(list.last().age - list[list.size - 2].age in 0..1)
        assertEquals("today's face is the face shown everywhere", FaceArt.player(w, p).toJsonString(), list.last().face.toJsonString())
        for (t in list) {
            val org = orgOf(w, t.teamId)
            assertEquals("${t.season}: the club's colours", TeamColors.of(org), t.face.teamColors)
            FaceArt.jersey(org)?.let { assertEquals("${t.season}: the club's shirt", it, t.face["jersey"]!!.id) }
        }
        assertNotEquals("eight years change a face", FaceArt.dress(list.first().face, null).also { it.parts["jersey"]?.id = "" }.toJsonString(),
            FaceArt.dress(list.last().face, null).also { it.parts["jersey"]?.id = "" }.toJsonString())
        // A season with games: the club played for most decides, not the moves.
        w.players[p.id].stats.add(dev.uem.em.model.SeasonLine(s0 - 5, p.titleId, b, gp = 20))
        assertEquals(b, FaceYears.clubIn(w, p, s0 - 5))
        p.stats.clear()

        // An edited face keeps its look; only the shirt follows the club.
        val own = FaceConfig.parse(FaceArt.player(w, p).toJsonString())!!
        w.faces[FaceArt.playerKey(p)] = own.toJsonString()
        val edited = FaceYears.player(w, p)
        // The look without the shirt and the club colours (FaceArt.dress(face, null) keeps the shirt: no club, no kit).
        fun look(f: FaceConfig) = FaceArt.dress(f, null).also { it.parts["jersey"]?.id = "" }.toJsonString()
        assertEquals("the edited face every season", 1, edited.map { look(it.face) }.distinct().size)
        assertEquals(TeamColors.of(orgOf(w, b)), edited.first { it.teamId == b }.face.teamColors)
        w.faces.remove(FaceArt.playerKey(p))

        // The Hall of Fame face: the peak season (the highest ability on a roster), at that age, in that club's colours.
        p.peaks = byteArrayOf((s0 - 4 - 2000).toByte(), 70, (s0 - 2 - 2000).toByte(), 84, (s0 - 1 - 2000).toByte(), 77)
        assertEquals(s0 - 2, FaceYears.peakSeason(w, p))
        val peak = FaceYears.peakFace(w, p)
        assertEquals(TeamColors.of(orgOf(w, b)), peak.teamColors)
        assertEquals(list.first { it.season == s0 - 2 }.face.toJsonString(), peak.toJsonString())
        // Without season peaks: the best end-of-season rating (one a season, the last for last season), or now if better.
        p.peaks = ByteArray(0)
        p.caHistory.clear(); p.caHistory.addAll(listOf(60f, 72f, 65f)); p.ca = 50.0
        assertEquals(s0 - 2, FaceYears.peakSeason(w, p))
        p.ca = 90.0
        assertEquals(s0, FaceYears.peakSeason(w, p))

        // Retired: the playing seasons, then today's face (no club).
        p.retiredSeason = s0 - 1
        val retired = FaceYears.player(w, p)
        assertEquals(s0 - 1, retired[retired.size - 2].season)
        assertTrue(retired.last().now && retired.last().teamId < 0)
        p.retiredSeason = 0
    }

    @Test fun staffSeasonsAndWhoGetsTheCard() {
        val w = world()
        val (p, a, b) = career(w)
        val s0 = w.season
        // A coach who played (the player above, retired after last season's first half) and coaches at A now.
        val s = w.staff.firstOrNull { !it.real && !it.retired && it.playerId < 0 } ?: w.staff.first { !it.retired && it.playerId < 0 }.also { it.real = false }
        s.playerId = p.id; s.birth = p.birth; p.retiredSeason = s0 - 1
        s.spells.clear()
        s.spells.add(StaffSpell(a, "assistant-coach", Dates.day(s0, 1, 6)))
        s.teamId = a
        val list = FaceYears.staff(w, s)
        assertEquals((s0 - 8..s0).toList(), list.map { it.season })
        assertEquals("playing seasons, then the job", List(5) { a } + List(2) { b } + listOf(-1, a), list.map { it.teamId })
        assertEquals("the face is the former player's", FaceArt.staff(w, s).toJsonString(), list.last().face.toJsonString())
        assertEquals("the Hall of Fame face: the last job", FaceArt.staff(w, s).toJsonString(), FaceYears.lastJobFace(w, s).toJsonString())
        p.retiredSeason = 0

        // Who gets the card: drawn faces only; a photo stays a photo.
        val photo = w.players.firstOrNull { it.real && Pics.player(it) != null }
        if (photo != null) {
            assertFalse("a player with a photo keeps it", FaceYears.drawn(photo))
            FaceArt.mode = "cartoon"
            assertTrue("faces for everyone", FaceYears.drawn(photo))
        }
        FaceArt.mode = "painted"
        assertFalse("painted portraits are not faces", FaceYears.drawn(p))
        FaceArt.mode = "auto"
        assertTrue(FaceYears.drawn(p))
    }

    @Test fun theCardShowsEverySeason() {
        val w = world()
        val (p, a, _) = career(w)
        FaceArt.inline = true
        val vm = GameVm(ApplicationProvider.getApplicationContext())
        vm.setWorldForTest(w)
        rule.setContent { Column(Modifier.background(Ui.bg)) { PlayerYearsCard(vm, w, p) } }
        rule.waitForIdle()
        assertTrue(rule.onAllNodesWithText("Through the years").fetchSemanticsNodes().isNotEmpty())
        assertTrue("this season's face", rule.onAllNodesWithText("${w.season} (now)").fetchSemanticsNodes().isNotEmpty())
        assertTrue("the club, a link", rule.onAllNodesWithText(w.teams[a].short).fetchSemanticsNodes().isNotEmpty())
        val v = rule.activity.window.decorView
        val bmp = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
        v.draw(Canvas(bmp))
        File("build/screens").mkdirs()
        File("build/screens/face-years.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
