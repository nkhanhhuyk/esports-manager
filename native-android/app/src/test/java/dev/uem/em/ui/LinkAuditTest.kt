package dev.uem.em.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.text.AnnotatedString
import androidx.test.core.app.ApplicationProvider
import dev.uem.em.TestData
import dev.uem.em.core.Dates
import dev.uem.em.game.Advance
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.model.World
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Every name is a link: renders the main pages (each tab, scrolled through) of a played world and lists every text
 * that shows a player, team, organisation, competition, league or staff member's name and cannot be tapped (not a
 * link, not inside something tappable). A page's own name (its title) is not counted. build/link-audit.txt.
 *
 * With UEM_LINKS_SAVE=<folder of a save "slot1"> the pages of that career are walked instead (T1's; with
 * UEM_LINKS_TITLE=<game> the best club's of that game): only listed, not judged, since its older players may be called like
 * a label. Both write every text to build/page-texts.txt (…-<game>.txt).
 *
 * UEM_LINKS_CONTRAST=1 also compares the colours each text is written in with what is drawn behind it and lists those below 3 : 1
 * (build/contrast.txt); UEM_LINKS_THEME=light walks the light theme, UEM_LINKS_PAGES=<folder> keeps pictures of the pages with such texts.
 * UEM_SHOTS_WIDE=1 walks the pages on the unfolded screen of a foldable phone.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h1400dp-port-xxhdpi")
class LinkAuditTest {
    @get:Rule(order = 0) val window = PageWindow()
    // Queue report continuations on the test clock so they cannot interrupt row layout.
    @OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)
    @get:Rule(order = 1) val rule = createAndroidComposeRule<ComponentActivity>(
        effectContext = kotlinx.coroutines.test.StandardTestDispatcher()
    )

    /** The height of a phone's screen in dp, and from how many of them on a card is too tall to be one item of its page. */
    private val PHONE = 850f
    private val TALL = 3

    @Test
    fun everyNameIsALink() {
        if (System.getenv("UEM_LINKS") == null && System.getProperty("uem.links") == null) return
        TestData.init(); Pics.init(TestData.source); Pics.online = false; Maps.init(TestData.source); BoxStore.clear()
        val save = System.getenv("UEM_LINKS_SAVE")
        val w = if (save == null) WorldGen.create(TestData.source, "links", "Links", Dates.day(2026, 11, 21)) else {
            val copy = File("build/links-save-${System.getenv("UEM_LINKS_TITLE") ?: ""}").apply { deleteRecursively(); mkdirs() }
            File(save).copyRecursively(copy, overwrite = true)
            val store = dev.uem.em.persist.SaveStore(copy); BoxStore.store = store.pages()
            store.load("slot1").also { dev.uem.em.titles.Catalogue.applyCustom(it); dev.uem.em.mgmt.Economy.ensureSetup(it, TestData.source) }
        }
        val game = System.getenv("UEM_LINKS_TITLE")
        val title = game ?: "lol"
        val t1 = if (game == null) w.teams.first { it.titleId == "lol" && it.name == "T1" }
            else w.teams.filter { it.titleId == game && it.active && it.parentId < 0 && it.kind.isEmpty() && it.nationalOf.isEmpty() && w.leagues.getOrNull(it.leagueId)?.tier == 1 }.maxBy { it.elo }
        if (game != null) w.userOrg = t1.orgId
        if (save == null) {
            w.userOrg = t1.orgId
            dev.uem.em.mgmt.Career.setupBoard(w)
            Advance.run(w, 75)
        }
        val vm = GameVm(ApplicationProvider.getApplicationContext())
        vm.setWorldForTest(w)
        System.getenv("UEM_LINKS_THEME")?.let { vm.setTheme(it) }
        val audit = PageAudit(w, rule.density.density)
        val comp = w.comps.first { it.leagueId == t1.leagueId && it.season == w.season }
        val match = w.fixtures.last { it.done && it.titleId == title }
        val faker = if (game == null) w.players.first { it.handle == "Faker" } else t1.roster.map { w.players[it] }.maxBy { it.ca }
        val coach = w.staff.first { it.teamId == t1.id }
        val nat = dev.uem.em.mgmt.Extras.nationalTeam(w, title, if (game == null) "KR" else faker.nat)
        val academy = dev.uem.em.mgmt.Academies.of(w, t1) ?: t1
        // The tier catalog and format tile can match handles. Only exclude their exact labels
        // on the relevant page, after checking layout. Audit those names elsewhere as usual.
        val catalogLabels = buildSet {
            for (id in listOf("valorant", "cs2")) {
                val t = dev.uem.em.titles.Catalogue.get(id)
                for ((_, entries) in dev.uem.em.mgmt.TierList.weapons(w, t)) for (entry in entries) {
                    add(entry.name)
                    add(entry.note)
                }
            }
        }
        val stageLengths = comp.stages.joinToString(" / ") { "Bo${it.bestOf}" }
        val played = w.staff.firstOrNull { s -> s.titleId == title && s.real && s.role == "head-coach" && s.teamId >= 0 && dev.uem.em.mgmt.Careers.of(title, s.handle.ifEmpty { s.name() }).any { !it.isStaff } }
        val scene = w.amScenes.filter { it.titleId == title }.maxByOrNull { sc -> sc.clubs.count { it.past >= 0 } }
        val old = scene?.clubs?.firstOrNull { it.past >= 0 }?.let { w.teams[it.past] }
        // A draft of your league, as announced for next season.
        val draft = w.leagues[t1.leagueId].let { l -> dev.uem.em.mgmt.ExpansionDraft.near(w, l) ?: dev.uem.em.mgmt.ExpansionDraft.announce(w, l, w.season + 1).let { dev.uem.em.mgmt.ExpansionDraft.near(w, l)!! } }
        // A cup of your own whose clubs have been asked.
        val cup = dev.uem.em.mgmt.OwnCups.let { x -> x.mine(w).firstOrNull() ?: x.plan(w)?.also { c -> x.leaveToStaff(w, c) } }
        // Organisations that give a team up at the end of the year, with their reasons.
        if (w.orgMoves.isEmpty()) dev.uem.em.mgmt.Exits.reviewParts(w).forEach { }
        // A farewell match for somebody of your club who has stopped, if there is anybody.
        val bye = w.players.filter { it.retired && it.titleId == title && w.season - it.retiredSeason <= 1 }.sortedByDescending { it.rep }.take(200).firstNotNullOfOrNull { dev.uem.em.mgmt.Farewells.plan(w, it) }
        println("WALK farewell: ${bye?.let { w.players[it.playerId].handle } ?: "nobody of the club has stopped"}")
        val awards = dev.uem.em.model.NewsArchive.let { a -> (a.count(w) - 1 downTo 0).firstOrNull { a.at(w, it)?.title?.endsWith(" awards") == true } } ?: 0
        val screens = listOf(
            "home" to Screen.Home, "regions" to Screen.Regions, "planner" to Screen.Planner,
            "prepare" to Screen.Prepare(w.fixtures.first { it.done && (it.a == t1.id || it.b == t1.id) }.id),
            "comps" to Screen.Comps, "comp" to Screen.Comp(comp.id), "team" to Screen.Team(t1.id), "org" to Screen.Org(t1.orgId),
            "player" to Screen.Player(faker.id), "staff" to Screen.Staff(coach.id), "match" to Screen.Match(match.id), "stats" to Screen.Stats,
            "rankings" to Screen.Rankings, "players" to Screen.Players, "teams" to Screen.Teams, "history" to Screen.History, "world" to Screen.World,
            "staffdir" to Screen.StaffDir, "market" to Screen.Market, "squad" to Screen.Squad, "inbox" to Screen.Inbox, "social" to Screen.Social,
            "soloq" to Screen.SoloQ, "tiers" to Screen.Tiers, "schedule" to Screen.Schedule, "board" to Screen.Board, "finances" to Screen.Finances,
            "circuits" to Screen.Circuits, "national" to Screen.Team(nat.id), "academy" to Screen.Team(academy.id),
            "road" to Screen.Road(t1.id), "business" to Screen.Business, "transfers" to Screen.Transfers,
            "compare-hub" to Screen.CompareHub, "amateur" to Screen.Amateur(title, nat.nationalOf),
            "patches" to Screen.Patches, "centre" to Screen.Centre, "watch" to Screen.Watch, "more" to Screen.More, "whats-new" to Screen.New, "found-club" to Screen.Found, "expansion-draft" to Screen.ExpansionDraft(draft.leagueId, draft.season), "own-cup" to Screen.OwnCup(cup?.id ?: -1), "farewell" to (bye?.let { Screen.Farewell(it.id) } ?: Screen.Board),
            "shirt" to Screen.Shirt(), "shirt-other" to Screen.Shirt(w.teams.first { it.titleId == title && it.leagueId == t1.leagueId && it.active && it.orgId != t1.orgId }.orgId, w.season), "settings" to Screen.Settings,
            "compare" to Screen.Compare(faker.id, t1.roster.first { it != faker.id }), "news" to Screen.NewsArticle(0), "awards-news" to Screen.NewsArticle(awards), "maps" to Screen.MapBook(),
            "national-job" to Screen.National, "pickem" to Screen.Pickem(), "practice" to Screen.Practice(), "loans" to Screen.Loans(), "loan-club" to Screen.Loans(t1.roster.minBy { w.players[it].ca }),
            "open-trials" to Screen.OpenTrials(t1.id), "first-season" to Screen.FirstPro(t1.id), "final-day" to Screen.FinalDay(comp.id, 0), "cup-scout" to Screen.CupScout(title, nat.nationalOf, w.season, 0), "team-history" to Screen.Team(t1.id, TEAM_HISTORY),
        ) + listOfNotNull(w.comps.lastOrNull { x -> x.titleId == title && x.stages.any { it.balls.isNotEmpty() } }?.let { "draw" to Screen.Draw(it.id) }) + listOfNotNull(played?.let { "ex-player" to Screen.Staff(it.id) }, old?.let { "past-club" to Screen.Team(it.id) }, scene?.let { "past-league" to Screen.Amateur(title, it.country) }) + (if (save == null) emptyList() else {
            val y = w.season - 1
            listOf("open-cups" to Screen.OpenCups(title, y), "open-cup" to Screen.OpenCup(title, nat.nationalOf, y), "amateur-finals" to Screen.AmateurFinals(title, "Asia", y), "amateur-before" to Screen.Amateur(title, nat.nationalOf, y))
        }) + listOf("event" to dev.uem.em.model.CompTier.INTERNATIONAL, "worlds" to dev.uem.em.model.CompTier.WORLDS).mapNotNull { (page, tier) ->
            w.comps.lastOrNull { it.done && it.titleId == title && it.tier == tier }?.let { page to Screen.Comp(it.id) }
        }
        fun titleOf(page: String) = screens.firstOrNull { it.first == page }?.let { (it.second as? Screen.Comp)?.id }?.let { setOf(w.comps[it].name, w.comps[it].short) }.orEmpty()
        val self = mapOf(
            "comp" to setOf(comp.name, comp.short, w.leagues.getOrNull(comp.leagueId)?.name.orEmpty(), w.leagues.getOrNull(comp.leagueId)?.short.orEmpty()),
            "team" to setOf(t1.name, t1.short), "team-history" to setOf(t1.name, t1.short), "org" to setOf(w.orgs[t1.orgId].name), "player" to setOf(faker.handle, faker.name()) + faker.name().split(' '), "staff" to setOf(coach.name(), coach.handle, coach.fullName()) + coach.name().split(' ') + coach.fullName().split(' '),
            "ex-player" to played?.let { setOf(it.name(), it.handle, it.fullName()) + it.fullName().split(' ') }.orEmpty(), "past-club" to old?.let { setOf(it.name, it.short, w.orgs[it.orgId].name) }.orEmpty(),
            "national" to setOf(nat.name, nat.short), "academy" to setOf(academy.name, academy.short), "event" to titleOf("event"), "worlds" to titleOf("worlds"),
            "open-cup" to w.amScenes.firstOrNull { it.titleId == title && it.country == nat.nationalOf }?.let { dev.uem.em.mgmt.OpenCups.name(w, it) }.orEmpty().let { setOf(it, "$it ${w.season - 1}") },
        )
        vm.tab(Screen.Home)
        rule.setContent { AppRoot(vm) {} }
        rule.waitForIdle()
        // Pages with a list item of several phone screens' height, and how many screens it is.
        val tall = LinkedHashMap<String, Int>()
        val dp = rule.density.density
        // Texts that hardly stand out from what is behind them, from the drawn pixels (UEM_LINKS_CONTRAST=1; UEM_LINKS_THEME=light for the light colours).
        val faint = LinkedHashMap<String, Pair<Double, MutableSet<String>>>()
        val judged = HashSet<String>()
        val shades = IntArray(1 shl 15)
        var canvas: android.graphics.Bitmap? = null
        fun light(c: Int): Double {
            fun part(v: Int): Double = (v / 255.0).let { if (it <= 0.03928) it / 12.92 else Math.pow((it + 0.055) / 1.055, 2.4) }
            return 0.2126 * part(c shr 16 and 255) + 0.7152 * part(c shr 8 and 255) + 0.0722 * part(c and 255)
        }
        fun contrast(where: String, all: List<SemanticsNode>, pics: List<androidx.compose.ui.geometry.Rect>) {
            // Only a page with texts not looked at yet is drawn (a text in the same size and colours stands on the same ground elsewhere).
            class Text(val text: String, val at: androidx.compose.ui.geometry.Rect, val inks: Map<androidx.compose.ui.graphics.Color, String>, val key: String)
            val new = all.mapNotNull { n ->
                val b = n.boundsInRoot
                if (b.width < 6f || b.height < 8f || b.height < n.size.height - 2 || pics.any { it.overlaps(b) }) return@mapNotNull null
                val laid = ArrayList<androidx.compose.ui.text.TextLayoutResult>()
                n.config.getOrNull(androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult)?.action?.invoke(laid)
                val input = laid.firstOrNull()?.layoutInput ?: return@mapNotNull null
                val s = input.text.text
                if (s.none { it.isLetterOrDigit() }) return@mapNotNull null
                val inks = LinkedHashMap<androidx.compose.ui.graphics.Color, String>()
                val own = BooleanArray(s.length)
                fun ink(c: androidx.compose.ui.graphics.Color, from: Int, to: Int) { if (c.isSpecified && to > from) { inks.putIfAbsent(c, s.substring(from, to)); for (i in from until to) own[i] = true } }
                for (x in input.text.spanStyles) ink(x.item.color, x.start, x.end)
                for (x in input.text.getLinkAnnotations(0, s.length)) x.item.styles?.style?.color?.let { ink(it, x.start, x.end) }
                if (own.any { !it } && input.style.color.isSpecified) inks.putIfAbsent(input.style.color, s)
                val key = "$s ${b.width.toInt()} ${b.height.toInt()} ${inks.keys}"
                if (inks.isEmpty() || key in judged) null else Text(s, b, inks, key)
            }
            if (new.isEmpty()) return
            val v = rule.activity.window.decorView
            // (One picture for all pages: a new one each time takes the machine's memory.)
            val page = canvas?.takeIf { it.width == v.width && it.height == v.height } ?: android.graphics.Bitmap.createBitmap(v.width, v.height, android.graphics.Bitmap.Config.ARGB_8888).also { canvas = it }
            v.draw(android.graphics.Canvas(page))
            val before = faint.size
            for (x in new) {
                if (!judged.add(x.key)) continue
                val x0 = x.at.left.toInt().coerceIn(0, page.width); val x1 = x.at.right.toInt().coerceIn(0, page.width); val y0 = x.at.top.toInt().coerceIn(0, page.height); val y1 = x.at.bottom.toInt().coerceIn(0, page.height)
                if (x1 - x0 < 6 || y1 - y0 < 8 || (x1 - x0) * (y1 - y0) > 900_000) continue
                val px = IntArray((x1 - x0) * (y1 - y0)); page.getPixels(px, 0, x1 - x0, x0, y0, x1 - x0, y1 - y0)
                // Behind the text: the most frequent colour (of 32 steps each).
                shades.fill(0)
                for (c in px) shades[(c shr 19 and 31 shl 10) or (c shr 11 and 31 shl 5) or (c shr 3 and 31)]++
                fun full(k: Int): Int = ((k shr 10 and 31) * 255 / 31 shl 16) or ((k shr 5 and 31) * 255 / 31 shl 8) or ((k and 31) * 255 / 31)
                // (On a gradient the letters are the most frequent colour: then the next one that is not theirs, unless they fill the place.)
                fun near(a: Int, b: Int) = (0..16 step 8).all { kotlin.math.abs((a shr it and 255) - (b shr it and 255)) <= 12 }
                val letters = x.inks.keys.map { ((it.red * 255).toInt() shl 16) or ((it.green * 255).toInt() shl 8) or (it.blue * 255).toInt() }
                val top = shades.indices.maxBy { shades[it] }
                val behind = full(if (shades[top] > px.size * 6 / 10 || letters.none { near(it, full(top)) }) top else shades.indices.filter { k -> letters.none { near(it, full(k)) } }.maxBy { shades[it] })
                val l = light(behind)
                for ((ink, part) in x.inks) {
                    fun mix(c: Float, shift: Int) = ((c * ink.alpha + (behind shr shift and 255) / 255f * (1 - ink.alpha)) * 255).toInt().coerceIn(0, 255)
                    val c = (mix(ink.red, 16) shl 16) or (mix(ink.green, 8) shl 8) or mix(ink.blue, 0)
                    val o = light(c); val ratio = (maxOf(o, l) + 0.05) / (minOf(o, l) + 0.05)
                    if (ratio < 3.0) faint.getOrPut("\"${part.take(50)}\" #" + "%06x on #%06x".format(c, behind)) { ratio to LinkedHashSet() }.second.add(where + "@" + x.at.top.toInt())
                }
            }
            if (faint.size > before) System.getenv("UEM_LINKS_PAGES")?.let { dir -> File(dir).mkdirs(); File(dir, where.replace('/', '_') + ".png").outputStream().use { page.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) } }
            File("build/contrast.txt").writeText(faint.entries.sortedBy { it.value.first }.joinToString("\n") { (k, y) -> "${(y.first * 10).toInt() / 10.0} : 1  $k  — ${y.second.take(3).joinToString()}" })
        }
        val tabM = SemanticsMatcher("tab") { it.config.getOrNull(SemanticsProperties.TestTag)?.startsWith("tab:") == true }
        val scrollM = SemanticsMatcher("scrolls down") { it.config.getOrNull(SemanticsProperties.VerticalScrollAxisRange) != null }
        // The frames of this rule's test clock are drawn only when it moves: without that the page before stays on the
        // screen (from 20 to 23 Dec 2026 the pages between Home and Players were never looked at). A page's numbers are
        // worked out on another thread first ("Reading the results…").
        fun words() = rule.onAllNodes(SemanticsMatcher("any") { true }, useUnmergedTree = true).fetchSemanticsNodes().flatMap { n -> audit.texts(n).map { it.text } }
        val loading = Regex("[A-Z][a-z]+ing\\b[^.]*…")
        val still = hashSetOf("Everything else…")
        fun draw() {
            repeat(3) { rule.mainClock.advanceTimeByFrame(); rule.waitForIdle() }
            val end = System.currentTimeMillis() + 20_000
            fun waiting() = words().filter { loading.matches(it) && it !in still }
            while (waiting().isNotEmpty()) {
                if (System.currentTimeMillis() > end) { for (x in waiting()) { still.add(x); println("still loading on ${vm.screen}: $x") }; break }
                Thread.sleep(20); rule.mainClock.advanceTimeByFrame(); rule.waitForIdle()
            }
        }
        fun collect(where: String, own: Set<String>) {
            draw()
            val all = rule.onAllNodes(SemanticsMatcher("any") { true }, useUnmergedTree = true).fetchSemanticsNodes()
            val page = where.substringBefore('/')
            audit.look(where, all, own) { (page == "tiers" && it in catalogLabels) || (page == "comp" && it == stageLengths) }
            if (System.getenv("UEM_LINKS_CONTRAST") != null) contrast(where, all, audit.pictures(all))
        }
        val same = ArrayList<String>()
        // UEM_LINKS_ONLY=team,practice walks these pages alone (to look at one place again).
        val only = System.getenv("UEM_LINKS_ONLY")?.split(',')
        for ((name, screen) in screens) {
            if (only != null && name !in only) continue
            val before = words().toSet()
            rule.runOnIdle { vm.go(screen) }
            rule.awaitDirectoryData(screen)
            draw()
            if (screen != Screen.Home && words().toSet() == before) same.add(name)
            val own = self[name].orEmpty()
            val seen = HashSet<String>(); val queue = ArrayDeque<String>()
            fun tabs() = rule.onAllNodes(tabM, useUnmergedTree = true).fetchSemanticsNodes().mapNotNull { it.config.getOrNull(SemanticsProperties.TestTag) }
            fun visit(where: String) {
                collect(where, own)
                repeat(3) {
                    val lists = rule.onAllNodes(scrollM).fetchSemanticsNodes().sortedByDescending { it.boundsInRoot.height }
                    if (lists.isEmpty()) return
                    // A card far taller than the screen is one item of the list: all of it is laid out at once, and scrolling
                    // jumps (the amateur page's table of 243 rows, 23 Dec 2026). Listed in build/page-tall.txt.
                    for (l in lists) for (x in l.children) (x.size.height / dp / PHONE).toInt().let { if (it >= TALL) tall.merge(where, it, ::maxOf) }
                    runCatching { rule.onAllNodes(scrollM)[rule.onAllNodes(scrollM).fetchSemanticsNodes().indexOf(lists[0])].performTouchInput { swipeUp(bottom - 20f, top + 20f, 200) } }
                    collect(where, own)
                }
            }
            visit(name)
            tabs().forEach { if (seen.add(it)) queue.add(it) }
            var n = 0
            while (queue.isNotEmpty() && n++ < 24) {
                val tag = queue.removeFirst()
                val nodes = rule.onAllNodes(SemanticsMatcher("tag") { it.config.getOrNull(SemanticsProperties.TestTag) == tag }, useUnmergedTree = true)
                if (nodes.fetchSemanticsNodes().isEmpty()) continue
                runCatching { nodes[0].performClick() }
                visit("$name/${tag.removePrefix("tab:")}")
                tabs().forEach { if (seen.add(it)) queue.add(it) }
            }
        }
        val sb = StringBuilder(audit.report())
        if (System.getenv("UEM_LINKS_CONTRAST") != null) {
            sb.appendLine("${faint.size} texts that hardly stand out from what is behind them")
            for ((k, v) in faint.entries.sortedBy { it.value.first }.take(120)) sb.appendLine("${(v.first * 10).toInt() / 10.0} : 1  $k  — ${v.second.take(3).joinToString()}")
        }
        val tail = if (game == null) "" else "-$game"
        File("build/link-audit$tail.txt").writeText(sb.toString())
        File("build/page-texts$tail.txt").writeText(audit.shown.entries.joinToString("\n") { "${it.value}\t${it.key.replace('\n', '⏎').replace('\t', ' ')}" })
        File("build/page-links$tail.txt").writeText(audit.linked.entries.joinToString("\n") { (k, v) -> "$k\t${v.size}\t" + v.entries.take(3).joinToString("  |  ") { "${it.value}: ${it.key.replace('\n', '⏎').take(90)}" } })
        File("build/page-tall$tail.txt").writeText(tall.entries.sortedByDescending { it.value }.joinToString("\n") { "${it.value} phone screens\t${it.key}" })
        val known = audit.names.keys + audit.names0 + audit.labels
        val (withName, other) = audit.cut.entries.partition { (k, _) -> audit.clean(k) in known || Links.find(w, k).isNotEmpty() }
        File("build/page-cut$tail.txt").writeText((withName + listOf(null) + other).joinToString("\n") { if (it == null) "---" else "${it.value.take(4).joinToString()}\t${it.key.replace('\n', '⏎')}" })
        sb.appendLine("${withName.size} names cut off (…), ${other.size} other texts: build/page-cut$tail.txt")
        println(sb)
        org.junit.Assert.assertEquals("pages that did not open", emptyList<String>(), same)
        if (save == null) assertTrue("names that cannot be tapped, squeezed labels, texts over each other, names without a gap or texts cut off without a sign:\n$sb",
            audit.tidy)
        if (save == null) assertTrue("cards of $TALL phone screens or more in one piece, which make scrolling lag (longCard and longTable draw only what is on screen): $tall", tall.isEmpty())
    }
}
