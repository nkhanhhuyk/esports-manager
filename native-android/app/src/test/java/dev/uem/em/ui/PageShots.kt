package dev.uem.em.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.getAllSemanticsNodes
import dev.uem.em.model.World
import java.io.File

/**
 * What a page test looks at on the way: with UEM_SHOTS=1 a picture of the page as it is (build/owner-shots/NAME.png), to look at
 * (UEM_SHOTS_THEME=light: in the light theme, NAME-light.png), and always the questions of [PageAudit], answered by [tidy] at the test's end.
 */
internal object PageShots {
    val on = System.getenv("UEM_SHOTS") == "1"
    private val theme: String? = System.getenv("UEM_SHOTS_THEME")
    private var vm: GameVm? = null
    private var audit: PageAudit? = null
    private var of: Pair<World, Int>? = null
    private val reports = ArrayList<String>()

    /** The start of a page test with its own [vm]: the theme the pictures are wanted in. */
    fun theme(vm: GameVm) { this.vm = vm; audit = null; of = null; reports.clear(); theme?.let { vm.setTheme(it) } }

    fun of(view: View, name: String) {
        val v = view.rootView
        look(v, name)
        if (!on) return
        val bmp = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
        v.draw(Canvas(bmp))
        File("build/owner-shots").apply { mkdirs() }.resolve("$name${theme?.let { "-$it" } ?: ""}.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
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
        if (!a.tidy) reports.add("$name (${vm.screen})\n" + a.report().lines().filter { it.isNotBlank() && !it.startsWith("0 ") }.joinToString("\n") { "    $it" })
    }

    /** The names a page is about: its own title is no link. */
    private fun own(w: World, s: Screen): Set<String> = when (s) {
        is Screen.Team -> w.teams[s.id].let { setOf(it.name, it.short) }
        is Screen.Comp -> w.comps[s.id].let { c -> setOf(c.name, c.short) + w.leagues.getOrNull(c.leagueId)?.let { listOf(it.name, it.short) }.orEmpty() }
        is Screen.Player -> w.players[s.id].let { setOf(it.handle, it.name()) + it.name().split(' ') }
        else -> emptySet()
    }

    /** The end of a page test. */
    fun tidy() {
        val all = reports.toList(); reports.clear(); vm = null; audit = null; of = null
        if (all.isNotEmpty()) throw AssertionError("pages with names that cannot be tapped, squeezed labels, texts over each other, without a gap or cut off without a sign:\n" + all.joinToString("\n"))
    }
}
