package dev.uem.em.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.AnnotatedString
import androidx.test.core.app.ApplicationProvider
import dev.uem.em.TestData
import dev.uem.em.comp.Invariants
import dev.uem.em.core.Dates
import dev.uem.em.game.Advance
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.model.World
import dev.uem.em.persist.SaveStore
import kotlinx.coroutines.test.StandardTestDispatcher
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog
import org.robolectric.shadows.ShadowLooper
import java.io.File
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.ProxySelector
import java.net.SocketAddress
import java.net.URI
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit

/**
 * Taps, scrolls and types all over the app like somebody exploring it (23 Dec 2026): whatever crashes a page, stops a
 * simulation or leaves the career damaged is found here first. The walk prefers what it has tapped least, so buttons come
 * before the hundredth player's name; every choice comes from the seed, and a failure is reported with the steps that led
 * to it. The normal run is short. UEM_TAPS=<steps> makes it long, UEM_TAPS_SEED=<n> walks another way,
 * UEM_TAPS_SAVE=<folder of a save "slot1"> walks through a copy of a played career. Nothing goes to the internet.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-port-xhdpi")
class TapAroundTest {
    @OptIn(ExperimentalTestApi::class)
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>(effectContext = StandardTestDispatcher())

    /** How long a page may take to rest, for every test of this JVM. (Espresso comes with the test library but is not offered by name.) */
    private fun patience(seconds: Long) {
        Class.forName("androidx.test.espresso.IdlingPolicies").getMethod("setMasterPolicyTimeout", Long::class.javaPrimitiveType, TimeUnit::class.java).invoke(null, seconds, TimeUnit.SECONDS)
    }

    /** The usual minute again: the tests that follow in this JVM would fail on a busy machine. */
    @After
    fun usualPatience() = patience(60)

    private val steps = System.getenv("UEM_TAPS")?.toIntOrNull() ?: 90
    private var seed = System.getenv("UEM_TAPS_SEED")?.toLongOrNull() ?: 1L
    private var rng = java.util.Random(seed)

    /** What a finger can do on a page. */
    private val touchable = SemanticsMatcher("something to touch") { n ->
        SemanticsProperties.Disabled !in n.config && (SemanticsActions.OnClick in n.config || SemanticsActions.SetText in n.config || SemanticsActions.ScrollBy in n.config || SemanticsActions.SetProgress in n.config)
    }

    /** Typed into fields: names, numbers that fit and numbers that do not. */
    private val words = listOf("", "a", "T1", "Faker", "zzzz", "12", "0", "-5", "7.5", "2030", "99999999999999999999", "  ", "é ü 한국 中文", "Real Name With Many Letters And No End In Sight", "1,000,000", "%s \\n <b>", "SK Telecom")

    private fun roots(v: View?): List<RootForTest> = when (v) { is RootForTest -> listOf(v); is ViewGroup -> (0 until v.childCount).flatMap { roots(v.getChildAt(it)) }; else -> emptyList() }

    private fun dialogs(): List<View> = ShadowDialog.getShownDialogs().filter { it.isShowing }.mapNotNull { it.window?.decorView }

    /** What the window in front has to touch, read without the test library's wait for the page to come to rest. */
    private fun nodesNow(): List<SemanticsNode> = roots(dialogs().lastOrNull() ?: rule.activity.window.decorView)
        .flatMap { it.semanticsOwner.getAllSemanticsNodes(mergingEnabled = true) }.filter { x -> touchable.matches(x) && x.boundsInRoot.let { it.width > 1f && it.height > 1f && it.left >= -1f && it.top >= -1f } }

    /** A dialog with a text field: the test library never sees one come to rest, not even a bare AlertDialog with an OutlinedTextField. */
    private fun fieldWindow() = dialogs().isNotEmpty() && nodesNow().any { SemanticsActions.SetText in it.config }

    private fun restless(e: Throwable) = e.javaClass.simpleName == "AppNotIdleException"

    private var sheet: Bitmap? = null
    /** Really draws what is on the screen (a test otherwise only lays it out): a drawing that fails is a crash on a phone. */
    private fun paint() {
        for (v in listOf(rule.activity.window.decorView) + dialogs()) {
            if (v.width <= 0 || v.height <= 0) continue
            val b = sheet?.takeIf { it.width == v.width && it.height == v.height } ?: Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888).also { sheet = it }
            v.draw(Canvas(b))
        }
    }

    private companion object { var made = false }

    /** A new career with a club of a top league, played into February: transfers done, leagues being played. Both walks start from its save. */
    private fun start(folder: File) {
        folder.deleteRecursively(); folder.mkdirs()
        val store = SaveStore(folder); BoxStore.store = store.pages()
        val w = WorldGen.create(TestData.source, "taps$seed", "Taps", Dates.day(2026, 11, 21), titles = listOf("lol", "valorant", "cs2"))
        w.simDetail = "fast"
        val club = w.teams.filter { it.titleId == "lol" && it.active && it.parentId < 0 && it.leagueId >= 0 && w.leagues[it.leagueId].tier == 1 }.let { it[rng.nextInt(it.size)] }
        w.userOrg = club.orgId; dev.uem.em.mgmt.Career.setupBoard(w)
        Advance.run(w, 75)
        store.save("slot1", w)
    }

    private fun career(): World {
        val save = System.getenv("UEM_TAPS_SAVE")?.let { File(it) } ?: File("build/taps-new").also { if (!made) { start(it); made = true } }
        val copy = File("build/taps-save-$seed").apply { deleteRecursively(); mkdirs() }
        save.copyRecursively(copy, overwrite = true)
        val store = SaveStore(copy); BoxStore.store = store.pages()
        val w = store.load("slot1")
        dev.uem.em.titles.Catalogue.applyCustom(w); dev.uem.em.mgmt.Economy.ensureSetup(w, TestData.source)
        dev.uem.em.mgmt.PastPlaces.open(w)
        w.sacked = false // (a dismissed manager sees only the job offers)
        return w
    }

    @Test fun nothingBreaksWhateverIsTapped() = walk()

    /** An unfolded phone: two columns, wide tables. */
    @Test @Config(sdk = [35], qualifiers = "w840dp-h780dp-land-xhdpi") fun norOnAnUnfoldedPhone() { seed += 1_000; rng = java.util.Random(seed); walk() }

    private fun walk() {
        TestData.init(); Pics.init(TestData.source); Pics.online = false; Maps.init(TestData.source)
        dev.uem.em.faces.FaceParts.init(TestData.source); FaceArt.inline = true; BoxStore.clear()
        // A picture or anything else asked for on the internet finds a closed door on this machine.
        val proxies = ProxySelector.getDefault()
        ProxySelector.setDefault(object : ProxySelector() {
            override fun select(uri: URI?) = listOf(Proxy(Proxy.Type.HTTP, InetSocketAddress("127.0.0.1", 9)))
            override fun connectFailed(uri: URI?, sa: SocketAddress?, ioe: java.io.IOException?) = Unit
        })
        val faults = CopyOnWriteArrayList<String>(); val trail = ArrayDeque<String>()
        fun note(what: String, e: Throwable?) {
            val text = "$what\n" + (e?.let { java.io.StringWriter().also { s -> it.printStackTrace(java.io.PrintWriter(s)) }.toString().lines().take(45).joinToString("\n") } ?: "")
            if (faults.none { it.substringBefore("\n\tat org.") == text.substringBefore("\n\tat org.") }) { faults.add(text); println("FAULT $text\nafter:\n  " + trail.joinToString("\n  ")) }
        }
        // (A coroutine that fails reports to the thread's handler, and the test would go on without a word.)
        val before = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e -> note("uncaught in ${t.name}", e) }
        val first = career()
        val oldFaults = Invariants.world(first).violations.toSet()
        Links.prepare(first)
        val vm = GameVm(ApplicationProvider.getApplicationContext())
        fun open(w: World) { vm.setWorldForTest(w); vm.tab(Screen.Home) }
        open(first)
        // A simulation is stopped after a few seconds, from another thread as in SimLoopTest: the walk goes on.
        var over = false
        val watch = Thread {
            var since = 0L
            while (!over) {
                if (vm.sim == null) since = 0L
                else if (since == 0L) since = System.currentTimeMillis()
                else if (System.currentTimeMillis() - since > 5_000) vm.stop()
                Thread.sleep(40)
            }
        }.apply { isDaemon = true; start() }
        rule.setContent { AppRoot(vm) {} }

        /** The next frames, each until the page rests: half a minute on a busy machine. (A field in front never rests, see [dialog].) */
        fun draw(frames: Int = 3) = repeat(frames) {
            rule.mainClock.advanceTimeByFrame()
            for (again in 0..8) try { rule.waitForIdle(); break } catch (e: Throwable) { if (again == 8 || !restless(e) || fieldWindow()) throw e }
        }
        /** The same without waiting for rest. */
        fun tick() = repeat(3) { rule.mainClock.advanceTimeByFrame(); ShadowLooper.idleMainLooper() }
        fun label(n: SemanticsNode): String = (n.config.getOrNull(SemanticsProperties.TestTag)?.let { "$it " } ?: "") +
            (n.config.getOrNull(SemanticsProperties.Text)?.joinToString(" | ") { it.text } ?: "") +
            (n.config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString(" | ", " (", ")") ?: "")
        patience(4)
        var dialogs = 0; var matches = 0
        // Names of players, clubs, staff and events count as one kind of thing each page has, not as thousands of buttons.
        val names = HashSet<String>(first.players.size * 3)
        fun learn(w: World) {
            for (p in w.players) { names.add(p.handle); names.add(p.name()) }
            for (t in w.teams) { names.add(t.name); names.add(t.short) }
            for (o in w.orgs) names.add(o.name)
            for (s in w.staff) names.add(s.name())
            for (c in w.comps) names.add(c.name)
        }
        learn(first)
        val visits = HashMap<String, Int>(); val pages = LinkedHashMap<String, Int>(); val toasts = LinkedHashMap<String, Int>()
        fun kind(page: String, n: SemanticsNode): String {
            val what = when { SemanticsActions.SetText in n.config -> "field"; SemanticsActions.SetProgress in n.config -> "slider"; SemanticsActions.OnClick in n.config -> "tap"; else -> "scroll" }
            val text = label(n)
            val parts = text.split('|', '·', '\n', '(', ')', ',').map { it.trim() }
            return "$page $what " + if (what == "tap" && parts.any { it in names }) "a name" else text.replace(Regex("[0-9.,–+%$€-]+"), "#").take(40)
        }

        /** One of the things on the page, the kinds tapped least first: weights fall with the square of the visits. */
        fun choose(page: String, all: List<IndexedValue<SemanticsNode>>): IndexedValue<SemanticsNode> {
            val byKind = all.groupBy { kind(page, it.value) }.toList()
            val weights = byKind.map { (k, _) -> 1.0 / ((1 + (visits[k] ?: 0)).let { it * it }) * (if (" scroll " in k) 0.6 else 1.0) }
            var x = rng.nextDouble() * weights.sum(); var at = 0
            while (at < weights.lastIndex && x >= weights[at]) { x -= weights[at]; at++ }
            val (k, nodes) = byKind[at]; visits.merge(k, 1, Int::plus)
            return nodes[rng.nextInt(nodes.size)]
        }
        /** Types, drags, taps or scrolls; [touch] puts a real finger on it, else its own action is called. */
        fun act(page: String, node: SemanticsNode, touch: ((twice: Boolean) -> Unit)? = null) {
            val c = node.config
            when {
                SemanticsActions.SetText in c -> { val t = words[rng.nextInt(words.size)]; trail.addLast("$page: type \"$t\" in ${label(node).take(60)}"); c[SemanticsActions.SetText].action?.invoke(AnnotatedString(t)) }
                SemanticsActions.SetProgress in c && rng.nextInt(3) > 0 -> {
                    val r = c.getOrNull(SemanticsProperties.ProgressBarRangeInfo)?.range ?: 0f..1f
                    val v = r.start + rng.nextFloat() * (r.endInclusive - r.start)
                    trail.addLast("$page: slider to $v (${label(node).take(60)})"); c[SemanticsActions.SetProgress].action?.invoke(v)
                }
                SemanticsActions.OnClick in c -> {
                    // (Now and then twice in a hurry: the second tap meets the page as it was before the first.)
                    val twice = rng.nextInt(8) == 0
                    trail.addLast("$page: tap ${if (twice) "twice " else ""}${label(node).take(90)}")
                    if (touch != null) touch(twice) else repeat(if (twice) 2 else 1) { c[SemanticsActions.OnClick].action?.invoke() }
                }
                SemanticsActions.ScrollBy in c -> {
                    val far = (if (rng.nextInt(4) == 0) -1 else 1) * (300f + rng.nextInt(2500)); val across = SemanticsProperties.HorizontalScrollAxisRange in c
                    trail.addLast("$page: scroll ${far.toInt()}${if (across) " sideways" else ""}"); c[SemanticsActions.ScrollBy].action?.invoke(if (across) far else 0f, if (across) 0f else far)
                }
            }
        }
        fun trim() { while (trail.size > 25) trail.removeFirst() }
        /** The fields and buttons of a dialog, until one of them closes it (or Back does). */
        fun dialog() {
            var tries = 0
            while (fieldWindow() && tries++ < 9) {
                dialogs++; trim()
                if (tries == 9) { trail.addLast("dialog: Back"); ShadowDialog.getShownDialogs().last { it.isShowing }.onBackPressed() }
                else nodesNow().let { if (it.isNotEmpty()) act("dialog", it[rng.nextInt(it.size)]) }
                tick(); paint()
            }
            draw(1)
        }
        /** A match played or watched live: draft, 2D view, result. It never stands still, so nothing waits for rest until it is left. */
        fun match() {
            var k = 0; matches++
            while (vm.live != null && k++ < 240) {
                rule.mainClock.advanceTimeBy(200L); ShadowLooper.idleMainLooper(); trim(); pages.merge("Live", 1, Int::plus)
                if (k % 4 == 0) paint()
                val on = vm.live
                if (k == 190) { trail.addLast("Live: the coaches play it to its end"); on?.simRest() }
                // The app is closed in the middle of it, and the series goes on from where it was saved.
                else if (k % 60 == 59 && on != null && on.stage != "result") { trail.addLast("Live: closed and resumed (${on.stage})"); vm.endLive(); (vm.world ?: first).live?.let { vm.startLive(it.fixtureId, it.spectator) } }
                else if (rng.nextInt(40) == 0) { trail.addLast("Live: Back"); rule.activity.onBackPressedDispatcher.onBackPressed() }
                else nodesNow().withIndex().toList().let { if (it.isNotEmpty()) act("Live", choose("Live ${vm.live?.stage}", it).value) }
            }
            if (vm.live != null) { trail.addLast("Live: left"); vm.endLive() }
            dialogs().forEach { _ -> ShadowDialog.getShownDialogs().lastOrNull { it.isShowing }?.onBackPressed() }
            tick(); draw(1)
        }

        var n = 0; var done = 0; var alive = true
        val watched = HashMap<String, Int>()
        var here = ""; var stay = 0
        while (n++ < steps && alive) {
            val w = vm.world ?: first
            if (vm.live != null) try { match() } catch (e: Throwable) { note("live match", e); if (vm.live != null) vm.endLive() }
            try {
                // The title screen (and a new career's long preparation) has tests of its own: back into the career.
                if (vm.screen == Screen.Start || vm.world == null) rule.runOnIdle { open(w) }
                draw()
            } catch (e: Throwable) {
                try { if (restless(e) && fieldWindow()) dialog() else throw e } catch (e: Throwable) { note("drawing ${vm.screen}", e); alive = false; break }
            }
            Pics.online = false
            vm.toast?.let { t -> toasts.merge(t, 1, Int::plus); if (Regex("stopped:|failed|Could not|exception", RegexOption.IGNORE_CASE).containsMatchIn(t) && "downloaded" !in t && "plays tomorrow" !in t) note("message: $t", null) }
            val page = if (w.sacked) "JobOffers" else vm.screen.javaClass.simpleName
            pages.merge(page, 1, Int::plus)
            // (A page full of switches can hold a walk that chooses at random for its whole length: after a dozen steps it goes elsewhere.)
            stay = if (page == here) stay + 1 else 0; here = page
            val roll = if (stay >= 12) 10 else rng.nextInt(100)
            try {
                if (n % 5 == 0) paint()
                if (n % 40 == 0) { ShadowLooper.idleMainLooper(4, TimeUnit.SECONDS); draw(1) } // (the automatic save after a change)
                // A series of today or of the coming week ("Go to match day & watch"), in the game watched least so far, your own first.
                fun game(f: dev.uem.em.model.Fixture) = w.comps[f.compId].titleId
                val next = if (n % 60 != 30 || vm.sim != null) null else w.fixtures.filter { !it.done && it.day <= w.day + 8 && it.a >= 0 && it.b >= 0 }
                    .minWithOrNull(compareBy({ 2 * (watched[game(it)] ?: 0) - if (w.isUserTeam(it.a) || w.isUserTeam(it.b)) 1 else 0 }, { it.day }))
                if (next != null) {
                    watched.merge(game(next), 1, Int::plus)
                    trail.addLast("$page: live match ${w.teams[next.a].short} - ${w.teams[next.b].short} (${game(next)}, in ${next.day - 1 - w.day} days)")
                    rule.runOnIdle { if (next.day <= w.day + 1) vm.startLive(next.id, spectate = rng.nextInt(4) == 0) else vm.advanceAndWatch(next.id) }
                }
                else if (roll < 7) { trail.addLast("$page: Back"); rule.runOnIdle { rule.activity.onBackPressedDispatcher.onBackPressed() } }
                else if (roll < 11) {
                    fun <T> List<T>.any(): T = this[rng.nextInt(size)]
                    val mine = w.orgs.getOrNull(w.userOrg)?.teams.orEmpty()
                    val to = listOf(Screen.Comp(w.comps.any().id), Screen.Team(w.teams.any().id), Screen.Team(mine.ifEmpty { listOf(0) }.any()), Screen.Player(w.players.any().id), Screen.Staff(w.staff.any().id), Screen.Org(w.orgs.any().id),
                        Screen.Match(w.fixtures.any().id), Screen.Road(w.teams.any().id), Screen.Squad, Screen.Market, Screen.Planner, Screen.Inbox, Screen.Finances, Screen.Board, Screen.Patches, Screen.Schedule, Screen.Stats, Screen.Settings,
                        Screen.World, Screen.Centre, Screen.New, Screen.Found, Screen.Regions, w.drafts.lastOrNull()?.let { Screen.ExpansionDraft(it.leagueId, it.season) } ?: Screen.Market, Screen.OwnCup(dev.uem.em.mgmt.OwnCups.mine(w).lastOrNull()?.id ?: -1), w.farewells.lastOrNull { it.orgId == w.userOrg }?.let { Screen.Farewell(it.id) } ?: Screen.Board, Screen.Shirt(), Screen.Shirt(w.orgs.any().id, w.season), Screen.CompareHub, Screen.Watch, Screen.Tiers, Screen.CompEditor, Screen.SoloQ, Screen.Rankings, Screen.Library("items"), Screen.MapBook(), Screen.Social, Screen.Circuits,
                        Screen.Amateur(w.titles.toList().any(), w.amScenes.ifEmpty { null }?.any()?.country ?: "KR"), Screen.Search, Screen.Business, Screen.StaffDir, Screen.Transfers, Screen.History, Screen.Comps, Screen.Teams, Screen.Players, Screen.More, Screen.Home).any()
                    trail.addLast("$page: go to $to"); rule.runOnIdle { vm.go(to) }
                } else {
                    // Only the window in front can be touched: a dialog or a menu before the page behind it.
                    val all = rule.onAllNodes(touchable).fetchSemanticsNodes()
                    val front = rule.onAllNodes(SemanticsMatcher("window") { SemanticsProperties.IsDialog in it.config || SemanticsProperties.IsPopup in it.config }, useUnmergedTree = true).fetchSemanticsNodes().lastOrNull()?.root
                    val shown = all.withIndex().filter { (_, x) -> (front == null || x.root === front) && x.boundsInRoot.let { b -> b.width > 1f && b.height > 1f && b.left >= -1f && b.top >= -1f } }
                    if (shown.isEmpty()) { trail.addLast("$page: nothing to touch, Back"); rule.runOnIdle { rule.activity.onBackPressedDispatcher.onBackPressed() } }
                    else {
                        val (index, node) = choose(page, shown)
                        act(page, node) { twice -> rule.onAllNodes(touchable)[index].performTouchInput { click(); if (twice) { advanceEventTime(70); click() } } }
                    }
                }
                done++
            } catch (e: Throwable) {
                note("step on $page: ${trail.lastOrNull()}", e)
                // Still alive? Then the walk goes on: there may be more to find.
                try { draw(1) } catch (x: Throwable) { if (!restless(x) || !fieldWindow()) { note("drawing after it", x); alive = false } }
            }
            trim()
            if (n % 500 == 0) println("$n steps, ${pages.size} pages, ${visits.size} kinds, ${Dates.format((vm.world ?: first).day)}, $matches live matches, ${faults.size} faults")
        }
        // The career is still whole: it can be checked, played on, saved and read.
        vm.stop()
        val end = System.currentTimeMillis() + 60_000
        while (alive && (vm.sim != null || vm.busy != null) && System.currentTimeMillis() < end) { ShadowLooper.idleMainLooper(); Thread.sleep(20) }
        over = true; watch.join(1_000)
        val w = vm.world ?: first
        println("$done steps on ${pages.size} pages (${pages.entries.sortedByDescending { it.value }.joinToString { "${it.key} ${it.value}" }}), ${visits.size} kinds of buttons, $dialogs steps in dialogs with fields, $matches live matches $watched; ${Dates.format(w.day)}")
        println("messages: " + toasts.entries.sortedByDescending { it.value }.take(60).joinToString(" / ") { "${it.key.take(90)} ×${it.value}" })
        val damaged = Invariants.world(w).violations.filter { it !in oldFaults }
        val later = runCatching { Advance.run(w, 21) }.exceptionOrNull()
        if (later != null) note("three weeks later", later)
        val store = SaveStore(File("build/taps-end-$seed").apply { deleteRecursively(); mkdirs() })
        val again = runCatching { store.save("end", w); store.load("end") }
        again.exceptionOrNull()?.let { note("saving and reading", it) }
        Thread.setDefaultUncaughtExceptionHandler(before); ProxySelector.setDefault(proxies)
        File("build/taps-save-$seed").deleteRecursively(); File("build/taps-end-$seed").deleteRecursively()
        assertEquals("faults:\n" + faults.joinToString("\n\n") { it.take(1500) }, 0, faults.size)
        assertEquals("the career after it: ${damaged.take(10)}", 0, damaged.size)
        assertEquals("read again", w.day, again.getOrThrow().day)
        assertTrue("$done steps on ${pages.size} pages", done > steps / 2 && pages.size > minOf(8, steps / 12))
    }
}
