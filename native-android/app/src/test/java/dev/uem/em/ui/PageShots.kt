package dev.uem.em.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.test.junit4.ComposeTestRule
import dev.uem.em.model.World
import java.io.File

/** The window a page test starts in ([PageShots.wide]): a rule that comes before the one that starts the activity. */
class PageWindow : org.junit.rules.ExternalResource() {
    override fun before() { if (PageShots.wide) org.robolectric.RuntimeEnvironment.setQualifiers("w860dp-h1900dp-port-xhdpi") }
}

/**
 * What a page test looks at on the way: with UEM_SHOTS=1 a picture of the page as it is (build/owner-shots/NAME.png), to look at
 * (UEM_SHOTS_THEME=light: in the light theme, NAME-light.png; UEM_SHOTS_WIDE=1: on an unfolded screen), and always the questions of [PageAudit], answered by [tidy] at the test's end.
 */
internal object PageShots {
    val on = System.getenv("UEM_SHOTS") == "1"
    /** UEM_SHOTS_WIDE=1: the page tests on the inner screen of a foldable (the owner's phone), pictures as wide-NAME.png. */
    val wide = System.getenv("UEM_SHOTS_WIDE") == "1"
    private val theme: String? = System.getenv("UEM_SHOTS_THEME")
    private var vm: GameVm? = null
    private var audit: PageAudit? = null
    private var of: Pair<World, Int>? = null
    private val reports = ArrayList<String>()

    /** The start of a page test with its own [vm]: the theme the pictures are wanted in. */
    fun theme(vm: GameVm) { this.vm = vm; audit = null; of = null; reports.clear(); theme?.let { vm.setTheme(it) } }

    /** [map]: a live map is on it, where the names of players who stand together lie over each other as the players do; it is not looked over. */
    fun of(view: View, name: String, map: Boolean = false) {
        val v = view.rootView
        if (!map) look(v, name)
        if (!on) return
        val bmp = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
        v.draw(Canvas(bmp))
        File("build/owner-shots").apply { mkdirs() }.resolve("${if (wide) "wide-" else ""}$name${theme?.let { "-$it" } ?: ""}.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /** Is every name on the page a link, and nothing squeezed, over each other or cut off? */
    private fun look(root: View, name: String) {
        val vm = vm ?: return; val w = vm.world ?: return
        // (The names of a world change with the day: players and clubs come and go.)
        if (of?.let { it.first === w && it.second == w.day } != true) { audit = PageAudit(w, root.resources.displayMetrics.density); of = w to w.day }
        val a = PageAudit(w, root.resources.displayMetrics.density, audit)
        val nodes = ArrayList<androidx.compose.ui.semantics.SemanticsNode>()
        fun walk(v: View) { if (v is RootForTest) nodes.addAll(v.semanticsOwner.getAllSemanticsNodes(mergingEnabled = false)); if (v is ViewGroup) for (i in 0 until v.childCount) walk(v.getChildAt(i)) }
        walk(root)
        a.look(name, nodes, own(w, vm.screen))
        if (a.narrow.isNotEmpty()) File("build/page-narrow.txt").appendText(a.narrow.entries.joinToString("") { (k, v) -> "$k\t${v.first()}\n" })
        if (!a.tidy) reports.add("$name (${vm.screen})\n" + a.report().lines().filter { it.isNotBlank() && !it.startsWith("0 ") }.joinToString("\n") { "    $it" })
    }

    /**
     * Until nothing is worked out for a page in the background any more. A test that plays days itself waits for this first: a report
     * that is ready while the test keeps the main thread busy would be put on the screen from the background thread (Compose's test
     * clock does that; the app's own hands everything to the main thread), and it would read a world that is changing.
     */
    fun quiet(rule: ComposeTestRule) {
        var calm = 0
        rule.waitUntil(120_000) {
            rule.waitForIdle()
            val busy = Thread.getAllStackTraces().any { (t, s) -> t.name.startsWith("DefaultDispatcher") && s.any { it.className.startsWith("dev.uem.") } }
            calm = if (busy) 0 else calm + 1
            calm >= 10
        }
    }

    /** The names a page is about: its own title is no link. */
    private fun own(w: World, s: Screen): Set<String> = when (s) {
        is Screen.Team -> w.teams[s.id].let { setOf(it.name, it.short) }
        is Screen.Comp -> w.comps[s.id].let { c -> setOf(c.name, c.short) + w.leagues.getOrNull(c.leagueId)?.let { listOf(it.name, it.short) }.orEmpty() }
        is Screen.Player -> w.players[s.id].let { setOf(it.handle, it.name()) + it.name().split(' ') }
        is Screen.Org -> w.orgs[s.id].let { setOf(it.name, it.short) }
        // Before a career begins no page can be opened yet.
        is Screen.PickOrg -> HashSet<String>().also { n -> for (o in w.orgs) { n.add(o.name); n.add(o.short) }; for (t in w.teams) { n.add(t.name); n.add(t.short) }; for (l in w.leagues) { n.add(l.name); n.add(l.short) } }
        else -> emptySet()
    }

    /** The end of a page test. */
    fun tidy() {
        val all = reports.toList(); reports.clear(); vm = null; audit = null; of = null
        if (all.isNotEmpty()) throw AssertionError("pages with names that cannot be tapped, squeezed labels, texts over each other, without a gap or cut off without a sign:\n" + all.joinToString("\n"))
    }
}
