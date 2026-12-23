package dev.uem.em.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import dev.uem.em.TestData
import dev.uem.em.core.Dates
import dev.uem.em.game.Advance
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.model.CompTier
import dev.uem.em.persist.SaveStore
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Opt-in (UEM_SHOTS=1): pictures of the pages the owner's requests of 22 and 23 Dec 2026 changed, in a career played past
 * MSI: awards with clubs and three All-Pro teams, the new national leagues, amateur leagues, ratings, places by league, a
 * coach's page (UEM_SHOTS_COACH=<handle>), tier lists, a team of the past. For reading with the eyes; writes
 * build/owner-shots. UEM_SHOTS_TITLE (lol) and UEM_SHOTS_DAYS choose the game and length. UEM_SHOTS_SAVE=<folder of a
 * save, slot1> shows a copy of that career instead, played on for UEM_SHOTS_DAYS (30): how a career of an older version
 * looks in this one.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h1900dp-port-xhdpi")
class OwnerShotsProbe {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    // Tabs of a competition's page (CompScreen: COMP_TABS; a league has Circuit points before Awards).
    private val TEAMS = 4
    private val AWARDS = 7

    private val wide = System.getenv("UEM_SHOTS_WIDE") == "1"

    @Test
    fun pages() { assumeTrue("set UEM_SHOTS=1", System.getenv("UEM_SHOTS") == "1" && !wide); draw("") }

    /** UEM_SHOTS_WIDE=1: the same pages on the inner screen of the owner's phone (a foldable), as "wide-…". */
    @Test @Config(qualifiers = "w860dp-h946dp-port-xhdpi")
    fun unfolded() { assumeTrue("set UEM_SHOTS=1", System.getenv("UEM_SHOTS") == "1" && wide); draw("wide-") }

    private fun draw(prefix: String) {
        TestData.init(); Pics.init(TestData.source); Pics.online = false; Maps.init(TestData.source)
        dev.uem.em.faces.FaceParts.init(TestData.source); FaceArt.inline = true
        BoxStore.clear()
        val id = System.getenv("UEM_SHOTS_TITLE") ?: "lol"
        val save = System.getenv("UEM_SHOTS_SAVE")
        val w = if (save != null) {
            val copy = File("build/owner-shots-save").apply { deleteRecursively(); mkdirs() }
            File(save).copyRecursively(copy, overwrite = true)
            val store = SaveStore(copy); BoxStore.store = store.pages()
            // As the app opens it (GameVm.load).
            store.load("slot1").also { dev.uem.em.titles.Catalogue.applyCustom(it); dev.uem.em.mgmt.Economy.ensureSetup(it, TestData.source) }
        } else WorldGen.create(TestData.source, "ownershots", "Shots", Dates.day(2026, 11, 21), titles = listOf(id))
        w.simDetail = "fast"
        if (save == null) {
            w.userOrg = w.teams.first { it.titleId == id && it.leagueId >= 0 && w.leagues[it.leagueId].tier == 1 }.orgId
            dev.uem.em.mgmt.Career.setupBoard(w)
        }
        Advance.run(w, System.getenv("UEM_SHOTS_DAYS")?.toInt() ?: if (save != null) 30 else 260)
        val vm = GameVm(ApplicationProvider.getApplicationContext())
        vm.setWorldForTest(w)
        val out = File("build/owner-shots").apply { mkdirs() }
        fun shot(name: String) {
            rule.waitForIdle()
            val v = rule.activity.window.decorView
            val bmp = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
            v.draw(Canvas(bmp))
            File(out, "$prefix$id-$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        vm.tab(Screen.Home)
        rule.setContent { AppRoot(vm) {} }
        fun open(name: String, s: Screen, tab: Int = 0) {
            UiDefaults.tab = tab
            rule.runOnIdle { vm.tab(Screen.Home) }; rule.waitForIdle()
            rule.runOnIdle { vm.go(s) }
            // Pages that work something out on another thread first.
            repeat(6) { rule.waitForIdle(); Thread.sleep(150) }
            shot(name)
        }
        val event = w.comps.filter { it.titleId == id && it.done && it.tier == CompTier.INTERNATIONAL && it.circuit.isBlank() }.maxByOrNull { it.prestige }
        val lg = w.comps.filter { it.titleId == id && it.done && it.leagueId >= 0 && it.split > 0 && w.leagues[it.leagueId].tier == 1 }.maxByOrNull { it.prestige }
        val low = w.comps.lastOrNull { it.titleId == id && it.leagueId >= 0 && it.split > 0 && w.leagues[it.leagueId].tier == 2 && !w.leagues[it.leagueId].academy && w.leagues[it.leagueId].upperId >= 0 }
        event?.let { open("event", Screen.Comp(it.id)); open("event-teams", Screen.Comp(it.id), TEAMS); open("event-awards", Screen.Comp(it.id), AWARDS) }
        lg?.let { open("league", Screen.Comp(it.id)); open("league-awards", Screen.Comp(it.id), AWARDS + 1) }
        low?.let { open("national-league", Screen.Comp(it.id)); open("national-league-teams", Screen.Comp(it.id), TEAMS) }
        val star = w.players.filter { it.titleId == id && !it.retired && it.teamId >= 0 }.maxBy { it.ca }
        open("player", Screen.Player(star.id)); open("player-attributes", Screen.Player(star.id), 1); open("player-awards", Screen.Player(star.id), 8); open("player-ratings", Screen.Player(star.id), 9)
        open("regions", Screen.Regions)
        open("teams", Screen.Teams)
        open("stats", Screen.Stats)
        open("events-pro", Screen.Comps)
        rule.onAllNodes(hasText("Pro"), useUnmergedTree = true)[0].performClick(); rule.waitForIdle()
        shot("events-dropdown")
        rule.onAllNodes(hasText("Amateur"), useUnmergedTree = true).let { it[it.fetchSemanticsNodes().size - 1] }.performClick()
        repeat(10) { rule.waitForIdle(); Thread.sleep(150) }
        shot("events-amateur")
        w.amScenes.filter { it.titleId == id }.maxByOrNull { s -> s.clubs.size }?.let { s ->
            open("amateur-league", Screen.Amateur(id, s.country))
            s.clubs.filter { it.past >= 0 && it.folded == 0 }.maxByOrNull { it.fans }?.let { open("team-of-the-past", Screen.Team(it.past)) }
        }
        // The owner's requests of 23 Dec 2026: every tab of a head coach's page (UEM_SHOTS_COACH=<handle>, else the best one), positions, skins.
        val coaches = w.staff.filter { it.titleId == id && !it.retired }
        (coaches.firstOrNull { it.handle == System.getenv("UEM_SHOTS_COACH") } ?: coaches.filter { it.role == "head-coach" && it.teamId >= 0 }.maxByOrNull { it.quality })
            ?.let { c -> for (k in 0..6) open("coach-$k", Screen.Staff(c.id), k) }
        open("tiers", Screen.Tiers)
        w.comps.lastOrNull { it.titleId == id && it.skinLine != null }?.let { open("worlds-skins", Screen.Comp(it.id)); println("skins: " + it.skinLine!!.designs.joinToString { d -> "${d.handle} ${d.name}" } + " | MVP " + it.mvpSkins.joinToString { m -> "${m.kind} ${m.handle} ${m.name}" }) }
        open("home", Screen.Home)
        println("pictures in ${out.absolutePath}: ${out.list()?.size}")
        BoxStore.store = null; BoxStore.clear()
    }
}
