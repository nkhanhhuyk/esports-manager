package dev.uem.em.ui

import androidx.activity.ComponentActivity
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
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h1400dp-port-xxhdpi")
class LinkAuditTest {
    // Queue report continuations on the test clock so they cannot interrupt row layout.
    @OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>(
        effectContext = kotlinx.coroutines.test.StandardTestDispatcher()
    )

    /** The height of a phone's screen in dp, and from how many of them on a card is too tall to be one item of its page. */
    private val PHONE = 850f
    private val TALL = 3

    /** Words of the pages that are also someone's name (a label "Carry", the club Legacy): what they stand for is clear where they are. */
    private val labels = HashSet<String>()

    private fun names(w: World): Map<String, String> {
        val m = HashMap<String, String>()
        for (o in w.orgs) if (o.name.length >= 2) m[o.name] = "org"
        for (t in w.teams) if (t.active) { m[t.name] = "team"; if (t.short.length >= 2) m.putIfAbsent(t.short, "team") }
        for (l in w.leagues) { m.putIfAbsent(l.name, "league"); if (l.short.length >= 3) m.putIfAbsent(l.short, "league") }
        for (c in w.comps) { m.putIfAbsent(c.name, "comp"); if (c.short.length >= 3) m.putIfAbsent(c.short, "comp") }
        for (s in w.staff) if (s.teamId >= 0 || s.real) { m.putIfAbsent(s.name(), "staff"); if (s.handle.length >= 3) m.putIfAbsent(s.handle, "staff") }
        for (p in w.players) if ((!p.retired || p.real) && p.handle.length >= 2) m.putIfAbsent(p.handle, "player")
        // Words that are also a name but read as something else on the page: characters, maps, attributes, numbers.
        val other = labels
        for (id in w.titles) { val t = dev.uem.em.titles.Catalogue.get(id); t.characters.forEach { other.add(it.name); other.add(it.cls) }; t.roles.forEach { other.add(it.name) } }
        dev.uem.em.model.Attrs.ALL.forEach { other.add(it.name) }
        for (id in w.titles) dev.uem.em.titles.Catalogue.get(id).allMaps.forEach { other.add(it.name) }
        other.addAll(listOf("Career", "Elite", "Core", "Focus", "Legacy", "Tactical", "Mental", "Touch", "Echo", "VS", "CA", "WW", "ban", "Summit", "Abyss"))
        // Labels of a competition's page and of its past.
        other.addAll(listOf("MVP", "Winner"))
        // The highest tier of the tier lists, also a club's short name.
        other.add("OP")
        // An instruction's first word that a generated handle can also be (the Arena home tip: "Tap the play arrow…"), and
        // the "Data" label of an organisation's page.
        other.add("Tap"); other.add("Data"); other.addAll(listOf("Bo1", "Bo3", "Bo5", "Bo7"))
        // Column heads, answers and statistics that are also someone's handle or a club's short name: creep score, games
        // played, "Potential", "Damage a game".
        other.addAll(listOf("No", "Yes", "CS", "GP", "PA", "Potential", "Damage"))
        // Groups of attributes, kinds of characters, goals on the map and parts of a player's summary.
        dev.uem.em.model.AttrGroup.entries.forEach { other.add(it.name) }
        other.addAll(listOf("Carry", "Lord", "Turtle", "Pace", "Macro", "Map", "Clutch", "Flash", "Age", "AGE", "LEGACY", "to"))
        dev.uem.em.data.GameData.regions.values.forEach { other.add(it.name) }
        // Weapons and weapon classes, and each word of a weapon's name ("Desert Eagle", "SSG 08", "Nova", "SMG · $1250" on the
        // Arena tier lists): they name the weapon, also when a generated handle or a team's short name is the same word.
        for (wp in dev.uem.em.sim.Weapons.CS2 + dev.uem.em.sim.Weapons.VAL) { other.add(wp.name); wp.name.split(' ').forEach { other.add(it) } }
        for (id in w.titles) dev.uem.em.titles.Catalogue.get(id).let { t -> t.weaponClasses.forEach { other.add(it) }; t.roles.forEach { r -> r.weapons?.forEach { other.add(it) } } }
        // Dates, positions' short names and words of game names that are also someone's handle ("Jan", "Sat", "CLS", "Rift").
        other.addAll(listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun", "Rift", "ADC", "veto"))
        for (id in w.titles) dev.uem.em.titles.Catalogue.get(id).roles.forEach { other.add(it.short) }
        // Country names (a national side's organisation is named after its country) label a country, not a club.
        dev.uem.em.data.GameData.countries.values.forEach { other.add(it.name) }
        return m.filterKeys { k -> k !in other && !k.all { it.isDigit() } }
    }

    private fun tappable(n: SemanticsNode): Boolean {
        var x: SemanticsNode? = n
        while (x != null) { if (x.config.contains(SemanticsActions.OnClick)) return true; x = x.parent }
        return false
    }

    /** The node and its ancestors (tag, role, text), to find where an unlinked name is drawn. */
    private fun chain(n: SemanticsNode): String {
        val out = ArrayList<String>(); var x: SemanticsNode? = n
        while (x != null && out.size < 8) {
            val c = x.config
            out.add(listOfNotNull(c.getOrNull(SemanticsProperties.TestTag), c.getOrNull(SemanticsProperties.Role)?.toString(), c.getOrNull(SemanticsProperties.ContentDescription)?.joinToString(),
                c.getOrNull(SemanticsProperties.Text)?.joinToString { it.text.take(24) }, "${x.boundsInRoot.top.toInt()}-${x.boundsInRoot.bottom.toInt()}").joinToString("/"))
            x = x.parent
        }
        return out.joinToString(" < ")
    }

    private fun texts(n: SemanticsNode): List<AnnotatedString> = n.config.getOrNull(SemanticsProperties.Text).orEmpty()

    private fun clean(s: String) = s.trim().removePrefix("🏆").trim().trimStart('★', ' ').trimEnd(' ', '›', '★', '·').trim()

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
        val names = names(w)
        // Character, attribute and other non-entity labels (a hero called "Arc Warden" holds a player's handle).
        val names0 = HashSet<String>().apply {
            for (id in w.titles) { val t = dev.uem.em.titles.Catalogue.get(id); t.characters.forEach { add(it.name) }; t.allMaps.forEach { add(it.name) } }
            dev.uem.em.model.Attrs.ALL.forEach { add(it.name) }
        }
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
        // A real club in another spelling: the records say "KT Rolster", the game kt Rolster.
        val spelt = HashMap<String, String>()
        for (t in w.teams) if (t.real && t.nationalOf.isEmpty()) dev.uem.em.mgmt.HistoryBook.norm(t.name).let { if (it.length >= 5) spelt.putIfAbsent(it, t.name) }
        for (n in names0 + labels) spelt.remove(dev.uem.em.mgmt.HistoryBook.norm(n))
        val played = w.staff.firstOrNull { s -> s.titleId == title && s.real && s.role == "head-coach" && s.teamId >= 0 && dev.uem.em.mgmt.Careers.of(title, s.handle.ifEmpty { s.name() }).any { !it.isStaff } }
        val scene = w.amScenes.filter { it.titleId == title }.maxByOrNull { sc -> sc.clubs.count { it.past >= 0 } }
        val old = scene?.clubs?.firstOrNull { it.past >= 0 }?.let { w.teams[it.past] }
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
            "patches" to Screen.Patches, "centre" to Screen.Centre, "watch" to Screen.Watch, "more" to Screen.More, "settings" to Screen.Settings,
            "compare" to Screen.Compare(faker.id, t1.roster.first { it != faker.id }), "news" to Screen.NewsArticle(0), "awards-news" to Screen.NewsArticle(awards), "maps" to Screen.MapBook(),
        ) + listOfNotNull(played?.let { "ex-player" to Screen.Staff(it.id) }, old?.let { "past-club" to Screen.Team(it.id) }, scene?.let { "past-league" to Screen.Amateur(title, it.country) }) + (if (save == null) emptyList() else {
            val y = w.season - 1
            listOf("open-cups" to Screen.OpenCups(title, y), "open-cup" to Screen.OpenCup(title, nat.nationalOf, y), "amateur-finals" to Screen.AmateurFinals(title, "Asia", y), "amateur-before" to Screen.Amateur(title, nat.nationalOf, y))
        }) + listOf("event" to dev.uem.em.model.CompTier.INTERNATIONAL, "worlds" to dev.uem.em.model.CompTier.WORLDS).mapNotNull { (page, tier) ->
            w.comps.lastOrNull { it.done && it.titleId == title && it.tier == tier }?.let { page to Screen.Comp(it.id) }
        }
        fun titleOf(page: String) = screens.firstOrNull { it.first == page }?.let { (it.second as? Screen.Comp)?.id }?.let { setOf(w.comps[it].name, w.comps[it].short) }.orEmpty()
        val self = mapOf(
            "comp" to setOf(comp.name, comp.short, w.leagues.getOrNull(comp.leagueId)?.name.orEmpty(), w.leagues.getOrNull(comp.leagueId)?.short.orEmpty()),
            "team" to setOf(t1.name, t1.short), "org" to setOf(w.orgs[t1.orgId].name), "player" to setOf(faker.handle, faker.name()) + faker.name().split(' '), "staff" to setOf(coach.name(), coach.handle, coach.fullName()) + coach.name().split(' ') + coach.fullName().split(' '),
            "ex-player" to played?.let { setOf(it.name(), it.handle, it.fullName()) + it.fullName().split(' ') }.orEmpty(), "past-club" to old?.let { setOf(it.name, it.short, w.orgs[it.orgId].name) }.orEmpty(),
            "national" to setOf(nat.name, nat.short), "academy" to setOf(academy.name, academy.short), "event" to titleOf("event"), "worlds" to titleOf("worlds"),
            "open-cup" to w.amScenes.firstOrNull { it.titleId == title && it.country == nat.nationalOf }?.let { dev.uem.em.mgmt.OpenCups.name(w, it) }.orEmpty().let { setOf(it, "$it ${w.season - 1}") },
        )
        vm.tab(Screen.Home)
        rule.setContent { AppRoot(vm) {} }
        rule.waitForIdle()
        val found = LinkedHashMap<String, MutableSet<String>>()
        val path = HashMap<String, String>()
        // Every text shown and the first page it was seen on: build/page-texts.txt, for scripts/qa/text_lint.py.
        val shown = LinkedHashMap<String, String>()
        // Every name made a link inside a text, with the texts (build/page-links.txt): an ordinary word among them is a fault.
        val linked = java.util.TreeMap<String, LinkedHashMap<String, String>>()
        // Squeezed layouts: a label left (almost) no width wraps letter by letter into a tall column (a big empty gap).
        val squeezed = LinkedHashMap<String, MutableSet<String>>()
        // Texts over each other: parts of a page stacked instead of standing under each other (the squad's playstyle and
        // training settings lay under another card, out of reach, from 21 Nov to 23 Dec 2026).
        val stacked = LinkedHashMap<String, MutableSet<String>>()
        // Pages with a list item of several phone screens' height, and how many screens it is.
        val tall = LinkedHashMap<String, Int>()
        // Texts that end in "…" since there was no room for the rest: build/page-cut.txt, those with a name first.
        val cut = LinkedHashMap<String, MutableSet<String>>()
        fun layouts(n: SemanticsNode) = ArrayList<androidx.compose.ui.text.TextLayoutResult>().also { n.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(it) }
        fun shortened(n: SemanticsNode): Boolean = layouts(n).any { r -> (0 until r.lineCount).any { r.isLineEllipsized(it) } }
        val dp = rule.density.density
        // A name and the next one, or its picture, side by side without a gap ("BILIBILI GAMING" and the badge of TOP ESPORTS, up to 25 Dec 2026).
        val touching = LinkedHashMap<String, MutableSet<String>>()
        fun touch(where: String, all: List<SemanticsNode>, pics: List<androidx.compose.ui.geometry.Rect>) {
            class Thing(val at: androidx.compose.ui.geometry.Rect, val text: String)
            val things = ArrayList<Thing>()
            for (n in all) {
                val b = n.boundsInRoot
                if (b.width <= 0f || b.height <= 0f || pics.any { b.left >= it.left - 1 && b.right <= it.right + 1 && b.top >= it.top - 1 && b.bottom <= it.bottom + 1 }) continue
                val o = n.positionInRoot
                for (r in layouts(n)) for (l in 0 until r.lineCount) {
                    val s = r.layoutInput.text.text.substring(r.getLineStart(l), r.getLineEnd(l))
                    // (The layout handed out here is as wide as the text might have been: a line at the right end or in the middle is put into the text's own width.)
                    val wide = r.getLineRight(l) - r.getLineLeft(l); val room = maxOf(0f, n.size.width - wide)
                    val x = o.x + when (r.layoutInput.style.textAlign) { androidx.compose.ui.text.style.TextAlign.End -> room; androidx.compose.ui.text.style.TextAlign.Center -> room / 2; else -> 0f }
                    val at = androidx.compose.ui.geometry.Rect(x, o.y + r.getLineTop(l), x + wide, o.y + r.getLineBottom(l))
                    if (s.isNotBlank() && at.width > 0f && at.top >= b.top - 1 && at.bottom <= b.bottom + 1) things.add(Thing(at, s))
                }
            }
            for (p in pics) if (p.width > 0f && p.height > 0f) things.add(Thing(p, ""))
            for (p in things) for (q in things) {
                if (p === q || q.at.left < p.at.right - 1f * dp || q.at.left > p.at.right + 2.5f * dp || p.text.isEmpty() && q.text.isEmpty()) continue
                if (minOf(p.at.bottom, q.at.bottom) - maxOf(p.at.top, q.at.top) < 0.5f * minOf(p.at.height, q.at.height)) continue
                // (Words and signs that belong together: "Age 33 · " and "South Korea", ", " between two names, "(" before one.)
                if (p.text.isNotEmpty() && !p.text.last().isLetterOrDigit() || q.text.isNotEmpty() && !q.text.first().isLetterOrDigit()) continue
                touching.getOrPut("\"${p.text.takeLast(30).ifEmpty { "(picture)" }}\" and \"${q.text.take(30).ifEmpty { "(picture)" }}\"") { LinkedHashSet() }.add(where + "@" + p.at.top.toInt())
            }
        }
        val tabM = SemanticsMatcher("tab") { it.config.getOrNull(SemanticsProperties.TestTag)?.startsWith("tab:") == true }
        val scrollM = SemanticsMatcher("scrolls down") { it.config.getOrNull(SemanticsProperties.VerticalScrollAxisRange) != null }
        // The frames of this rule's test clock are drawn only when it moves: without that the page before stays on the
        // screen (from 20 to 23 Dec 2026 the pages between Home and Players were never looked at). A page's numbers are
        // worked out on another thread first ("Reading the results…").
        fun words() = rule.onAllNodes(SemanticsMatcher("any") { true }, useUnmergedTree = true).fetchSemanticsNodes().flatMap { n -> texts(n).map { it.text } }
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
            // Pictures (logos, photos) are one image each: a placeholder's initials are part of it, not a name.
            val pics = all.filter { it.config.getOrNull(SemanticsProperties.Role) == androidx.compose.ui.semantics.Role.Image }.map { it.boundsInRoot }
            val boxes = all.map { n -> n.boundsInRoot to texts(n).joinToString(" ") { it.text }.trim() }.filter { (b, a) -> a.isNotEmpty() && b.width > 0f && b.height > 0f }.sortedBy { it.first.top }
            for (i in boxes.indices) for (j in i + 1 until boxes.size) {
                val (p, a) = boxes[i]; val (q, b) = boxes[j]
                if (q.top >= p.bottom) break
                val o = p.intersect(q)
                if (o.width > 0f && o.height > 0f && o.width * o.height > 0.3f * minOf(p.width * p.height, q.width * q.height)) stacked.getOrPut("\"${a.take(40)}\" and \"${b.take(40)}\"") { LinkedHashSet() }.add(where + "@" + o.top.toInt())
            }
            touch(where, all, pics)
            for (n in all) {
                for (a in texts(n)) if (a.text.isNotBlank()) shown.putIfAbsent(a.text, where)
                if (n.config.getOrNull(SemanticsProperties.TestTag)?.startsWith("tab:") == true) continue
                val b = n.boundsInRoot
                if (pics.any { b.left >= it.left - 1 && b.right <= it.right + 1 && b.top >= it.top - 1 && b.bottom <= it.bottom + 1 }) continue
                if (n.boundsInRoot.height <= 0f) continue
                if (shortened(n)) cut.getOrPut(texts(n).joinToString(" ") { it.text }.take(110)) { LinkedHashSet() }.add(where)
                for (a in texts(n)) if (a.text.trim().length >= 3 && b.width < 24 * dp && b.height > 48 * dp)
                    squeezed.getOrPut("\"${a.text.take(30)}\" ${(b.width / dp).toInt()}×${(b.height / dp).toInt()} dp") { LinkedHashSet() }.add(where + "@" + b.top.toInt())
                for (a in texts(n)) for (l in a.getLinkAnnotations(0, a.length)) if (l.end - l.start < a.length || a.length <= 12)
                    linked.getOrPut(a.text.substring(l.start, l.end)) { LinkedHashMap() }.putIfAbsent(a.text, where)
                for (a in texts(n)) {
                    val s = clean(a.text)
                    if (tappable(n) || a.getLinkAnnotations(0, a.length).isNotEmpty()) continue
                    val page = where.substringBefore('/')
                    if ((page == "tiers" && s in catalogLabels) || (page == "comp" && s == stageLengths)) continue
                    val kind = names[s]
                    if (kind != null) {
                        if (s !in own) {
                            found.getOrPut("$kind \"$s\"") { LinkedHashSet() }.add(where + "@" + n.boundsInRoot.top.toInt())
                            path.putIfAbsent("$kind \"$s\"", chain(n))
                        }
                        continue
                    }
                    val club = if (s in names0 || s in own) null else spelt[dev.uem.em.mgmt.HistoryBook.norm(s)]
                    if (club != null && club !in own) { found.getOrPut("$club written \"$s\"") { LinkedHashSet() }.add(where + "@" + n.boundsInRoot.top.toInt()); continue }
                    // A name inside a longer plain text (a sentence, "T1: S1 2nd"): it should be a LinkedText.
                    if (s.length > 3 && s !in names0) for ((x, y, _) in Links.find(w, s, help = n.config.getOrNull(SemanticsProperties.TestTag) == "note")) {
                        val nm = s.substring(x, y)
                        if (nm in own || names[nm] == null) continue
                        found.getOrPut("in text \"${s.take(70)}\" [$nm: ${names[nm]}]") { LinkedHashSet() }.add(where + "@" + n.boundsInRoot.top.toInt())
                        break
                    }
                }
            }
        }
        val same = ArrayList<String>()
        for ((name, screen) in screens) {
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
        val sb = StringBuilder("${found.size} names shown that cannot be tapped\n")
        for ((k, v) in found.entries.sortedBy { it.key }) sb.appendLine("$k  — ${v.take(6).joinToString()}${if (v.size > 6) " …" else ""}${path[k]?.let { "\n    in: $it" } ?: ""}")
        sb.appendLine("${squeezed.size} squeezed labels (no width: wraps letter by letter)")
        for ((k, v) in squeezed) sb.appendLine("$k  — ${v.take(6).joinToString()}")
        sb.appendLine("${stacked.size} pairs of texts over each other")
        for ((k, v) in stacked.entries.take(60)) sb.appendLine("$k  — ${v.take(6).joinToString()}")
        sb.appendLine("${touching.size} names and pictures without a gap between them")
        for ((k, v) in touching.entries.take(80)) sb.appendLine("$k  — ${v.take(4).joinToString()}")
        val tail = if (game == null) "" else "-$game"
        File("build/link-audit$tail.txt").writeText(sb.toString())
        File("build/page-texts$tail.txt").writeText(shown.entries.joinToString("\n") { "${it.value}\t${it.key.replace('\n', '⏎').replace('\t', ' ')}" })
        File("build/page-links$tail.txt").writeText(linked.entries.joinToString("\n") { (k, v) -> "$k\t${v.size}\t" + v.entries.take(3).joinToString("  |  ") { "${it.value}: ${it.key.replace('\n', '⏎').take(90)}" } })
        File("build/page-tall$tail.txt").writeText(tall.entries.sortedByDescending { it.value }.joinToString("\n") { "${it.value} phone screens\t${it.key}" })
        val known = names.keys + names0 + labels
        val (withName, other) = cut.entries.partition { (k, _) -> clean(k) in known || Links.find(w, k).isNotEmpty() }
        File("build/page-cut$tail.txt").writeText((withName + listOf(null) + other).joinToString("\n") { if (it == null) "---" else "${it.value.take(4).joinToString()}\t${it.key.replace('\n', '⏎')}" })
        sb.appendLine("${withName.size} names cut off (…), ${other.size} other texts: build/page-cut$tail.txt")
        println(sb)
        org.junit.Assert.assertEquals("pages that did not open", emptyList<String>(), same)
        if (save == null) assertTrue("names that cannot be tapped, squeezed labels, texts over each other or names without a gap:\n$sb", found.isEmpty() && squeezed.isEmpty() && stacked.isEmpty() && touching.isEmpty())
        if (save == null) assertTrue("cards of $TALL phone screens or more in one piece, which make scrolling lag (longCard and longTable draw only what is on screen): $tall", tall.isEmpty())
    }
}
