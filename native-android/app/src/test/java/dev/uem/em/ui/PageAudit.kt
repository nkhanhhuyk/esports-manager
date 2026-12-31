package dev.uem.em.ui

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.AnnotatedString
import dev.uem.em.model.World

/**
 * What is wrong with a page as it is drawn: names that cannot be tapped, labels squeezed letter by letter, texts over each other, without a gap
 * or cut off without a sign. [LinkAuditTest] asks it of every main page, [PageShots] of the pages that need a career in a certain state.
 * [dp] is the number of pixels of a dp; [like] another look at the same day of the same world, whose lists of names are used again.
 */
internal class PageAudit(private val w: World, private val dp: Float, like: PageAudit? = null) {
    /** Words of the pages that are also someone's name (a label "Carry", the club Legacy): what they stand for is clear where they are. */
    val labels: HashSet<String> = like?.labels ?: HashSet()

    private fun namesOf(w: World): Map<String, String> {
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
        // (The Arena edition's side menu is headed "ARENA  /  MENU".)
        other.add("Tap"); other.add("Data"); other.add("Pot"); other.addAll(listOf("GAME", "THEM", "MENU")); other.addAll(listOf("Bo1", "Bo3", "Bo5", "Bo7"))
        // Column heads, answers and statistics that are also someone's handle or a club's short name: creep score, games
        // played, "Potential", "Damage a game".
        other.addAll(listOf("No", "Yes", "CS", "GP", "PA", "Potential", "Damage", "RTG", "BEST"))
        // Groups of attributes, kinds of characters, goals on the map and parts of a player's summary.
        dev.uem.em.model.AttrGroup.entries.forEach { other.add(it.name) }
        other.addAll(listOf("Carry", "Lord", "Turtle", "Pace", "Macro", "Map", "Clutch", "Flash", "Age", "AGE", "LEGACY", "to"))
        dev.uem.em.data.GameData.regions.values.forEach { other.add(it.name) }
        // Weapons and weapon classes, and each word of a weapon's name ("Desert Eagle", "SSG 08", "Nova", "SMG · $1250" on the
        // Arena tier lists): they name the weapon, also when a generated handle or a team's short name is the same word.
        for (wp in dev.uem.em.sim.Weapons.CS2 + dev.uem.em.sim.Weapons.VAL) { other.add(wp.name); wp.name.split(' ').forEach { other.add(it) } }
        for (id in w.titles) dev.uem.em.titles.Catalogue.get(id).let { t -> t.weaponClasses.forEach { other.add(it) }; t.roles.forEach { r -> r.weapons?.forEach { other.add(it) } } }
        // Dates, positions' short names and words of game names that are also someone's handle ("Jan", "Sat", "CLS", "Rift").
        other.addAll(listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun", "Rift", "ADC", "veto").flatMap { listOf(it, it.uppercase()) })
        for (id in w.titles) dev.uem.em.titles.Catalogue.get(id).roles.forEach { other.add(it.short) }
        // Country names (a national side's organisation is named after its country) label a country, not a club.
        dev.uem.em.data.GameData.countries.values.forEach { other.add(it.name) }
        return m.filterKeys { k -> k !in other && !k.all { it.isDigit() } }
    }

    val names: Map<String, String> = like?.names ?: namesOf(w)
    // Character, attribute and other non-entity labels (a hero called "Arc Warden" holds a player's handle).
    val names0: HashSet<String> = like?.names0 ?: HashSet<String>().apply {
        for (id in w.titles) { val t = dev.uem.em.titles.Catalogue.get(id); t.characters.forEach { add(it.name) }; t.allMaps.forEach { add(it.name) } }
        dev.uem.em.model.Attrs.ALL.forEach { add(it.name) }
    }
    // A real club in another spelling: the records say "KT Rolster", the game kt Rolster.
    private val spelt: HashMap<String, String> = like?.spelt ?: HashMap()
    init {
        if (like == null) {
        for (t in w.teams) if (t.real && t.nationalOf.isEmpty()) dev.uem.em.mgmt.HistoryBook.norm(t.name).let { if (it.length >= 5) spelt.putIfAbsent(it, t.name) }
        for (n in names0 + labels) spelt.remove(dev.uem.em.mgmt.HistoryBook.norm(n))
        }
    }

    private fun notice(n: SemanticsNode): Boolean { var x: SemanticsNode? = n; while (x != null) { if (x.config.getOrNull(SemanticsProperties.TestTag) == "toast") return true; x = x.parent }; return false }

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

    private val MARKS = Regex("[WL?•]{1,6}")

    fun texts(n: SemanticsNode): List<AnnotatedString> = n.config.getOrNull(SemanticsProperties.Text).orEmpty()

    fun clean(s: String) = s.trim().removePrefix("🏆").trim().trimStart('★', ' ').trimEnd(' ', '›', '★', '·').trim()

    val found = LinkedHashMap<String, MutableSet<String>>()
    val path = HashMap<String, String>()
    // Every text shown and the first page it was seen on: build/page-texts.txt, for scripts/qa/text_lint.py.
    val shown = LinkedHashMap<String, String>()
    // Every name made a link inside a text, with the texts (build/page-links.txt): an ordinary word among them is a fault.
    val linked = java.util.TreeMap<String, LinkedHashMap<String, String>>()
    // Squeezed layouts: a label left (almost) no width wraps letter by letter into a tall column (a big empty gap).
    val squeezed = LinkedHashMap<String, MutableSet<String>>()
    // Short labels on several lines ("28 / Nov / 2026" in a picker, "Step / down" on a button, up to 29 Dec 2026). A list to look at, no fault by
    // itself: a name under a picture and the head of a narrow column may take two lines.
    val narrow = LinkedHashMap<String, MutableSet<String>>()
    // Texts over each other: parts of a page stacked instead of standing under each other (the squad's playstyle and
    // training settings lay under another card, out of reach, from 21 Nov to 23 Dec 2026).
    val stacked = LinkedHashMap<String, MutableSet<String>>()
    private fun layouts(n: SemanticsNode) = ArrayList<androidx.compose.ui.text.TextLayoutResult>().also { n.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(it) }
    private fun shortened(n: SemanticsNode): Boolean = layouts(n).any { r -> (0 until r.lineCount).any { r.isLineEllipsized(it) } }
    // Texts that end in "…" since there was no room for the rest: build/page-cut.txt, those with a name first.
    val cut = LinkedHashMap<String, MutableSet<String>>()
    private fun clipped(n: SemanticsNode): Boolean = !shortened(n) && layouts(n).any { r ->
        val s = r.layoutInput.text.text
        s.isNotBlank() && (r.getLineEnd(r.lineCount - 1) < s.trimEnd().length || (0 until r.lineCount).any { r.getLineRight(it) - r.getLineLeft(it) > n.size.width + 1.5f * dp })
    }
    // Texts that stop without a "…" where there was no room for the rest ("Wild Rift SEA Icon Series — Philippines &", up to 25 Dec 2026).
    private val clipped = LinkedHashMap<String, MutableSet<String>>()
    private fun touch(where: String, all: List<SemanticsNode>, pics: List<androidx.compose.ui.geometry.Rect>) {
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
            touching.getOrPut("\"${p.text.takeLast(30).ifEmpty { "(picture)" }}\" and \"${q.text.take(30).ifEmpty { "(picture)" }}\"") { LinkedHashSet() }.add(where + "@" + p.at.top.toInt() + " x " + p.at.right.toInt() + "/" + q.at.left.toInt())
        }
    }
    // A name and the next one, or its picture, side by side without a gap ("BILIBILI GAMING" and the badge of TOP ESPORTS, up to 25 Dec 2026).
    private val touching = LinkedHashMap<String, MutableSet<String>>()

    fun pictures(all: List<SemanticsNode>) = all.filter { it.config.getOrNull(SemanticsProperties.Role) == androidx.compose.ui.semantics.Role.Image }.map { it.boundsInRoot }

    /** Looks at the page [where], given as all its nodes (unmerged). [own]: the names the page is about, which are no links there. [skip]: labels of this page that are also names. */
    fun look(where: String, page: List<SemanticsNode>, own: Set<String>, skip: (String) -> Boolean = { false }) {
        // (A list keeps rows ready that it has not placed yet; the short notice at the bottom lies over the page and is gone after a moment.)
        val all = page.filter { it.layoutInfo.isPlaced && !notice(it) }
        // (The closed side menu lies beside the screen, on its left: its counts are next to nothing one can see.)
        val seen = all.filter { it.boundsInRoot.right > 0f }
        // Pictures (logos, photos) are one image each: a placeholder's initials are part of it, not a name.
        val pics = pictures(all)
        val boxes = seen.map { n -> n.boundsInRoot to texts(n).joinToString(" ") { it.text }.trim() }.filter { (b, a) -> a.isNotEmpty() && b.width > 0f && b.height > 0f }.sortedBy { it.first.top }
        for (i in boxes.indices) for (j in i + 1 until boxes.size) {
            val (p, a) = boxes[i]; val (q, b) = boxes[j]
            if (q.top >= p.bottom) break
            val o = p.intersect(q)
            if (o.width > 0f && o.height > 0f && o.width * o.height > 0.3f * minOf(p.width * p.height, q.width * q.height)) stacked.getOrPut("\"${a.take(40)}\" and \"${b.take(40)}\"") { LinkedHashSet() }.add(where + "@" + o.top.toInt())
        }
        touch(where, seen, pics)
        for (n in all) {
            for (a in texts(n)) if (a.text.isNotBlank()) shown.putIfAbsent(a.text, where)
            if (n.config.getOrNull(SemanticsProperties.TestTag)?.startsWith("tab:") == true) continue
            val b = n.boundsInRoot
            if (pics.any { b.left >= it.left - 1 && b.right <= it.right + 1 && b.top >= it.top - 1 && b.bottom <= it.bottom + 1 }) continue
            if (n.boundsInRoot.height <= 0f) continue
            if (shortened(n)) cut.getOrPut(texts(n).joinToString(" ") { it.text }.take(110)) { LinkedHashSet() }.add(where)
            if (clipped(n)) clipped.getOrPut(texts(n).joinToString(" ") { it.text }.take(110)) { LinkedHashSet() }.add(where + "@" + n.boundsInRoot.top.toInt())
            for (a in texts(n)) if (a.text.trim().length >= 3 && b.width < 24 * dp && b.height > 48 * dp)
                squeezed.getOrPut("\"${a.text.take(30)}\" ${(b.width / dp).toInt()}×${(b.height / dp).toInt()} dp") { LinkedHashSet() }.add(where + "@" + b.top.toInt())
            for (r in layouts(n)) r.layoutInput.text.text.trim().let { s ->
                if (s.length in 3..20 && '\n' !in s && (r.lineCount >= 3 || r.lineCount == 2 && s.length <= 12))
                    narrow.getOrPut("\"$s\" on ${r.lineCount} lines, ${(b.width / dp).toInt()} dp wide") { LinkedHashSet() }.add(where + "@" + b.top.toInt())
            }
            for (a in texts(n)) for (l in a.getLinkAnnotations(0, a.length)) if (l.end - l.start < a.length || a.length <= 12)
                linked.getOrPut(a.text.substring(l.start, l.end)) { LinkedHashMap() }.putIfAbsent(a.text, where)
            for (a in texts(n)) {
                val s = clean(a.text)
                if (tappable(n) || a.getLinkAnnotations(0, a.length).isNotEmpty()) continue
                // (The schedule's marks of a day, "WL" or "LL" for two results: a made-up player may be called that.)
                if (skip(s) || MARKS.matches(s)) continue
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

    val tidy get() = found.isEmpty() && squeezed.isEmpty() && stacked.isEmpty() && touching.isEmpty() && clipped.isEmpty()

    fun report(): String {
        val sb = StringBuilder("${found.size} names shown that cannot be tapped\n")
        for ((k, v) in found.entries.sortedBy { it.key }) sb.appendLine("$k  — ${v.take(6).joinToString()}${if (v.size > 6) " …" else ""}${path[k]?.let { "\n    in: $it" } ?: ""}")
        sb.appendLine("${squeezed.size} squeezed labels (no width: wraps letter by letter)")
        for ((k, v) in squeezed) sb.appendLine("$k  — ${v.take(6).joinToString()}")
        sb.appendLine("${stacked.size} pairs of texts over each other")
        for ((k, v) in stacked.entries.take(60)) sb.appendLine("$k  — ${v.take(6).joinToString()}")
        sb.appendLine("${touching.size} names and pictures without a gap between them")
        for ((k, v) in touching.entries.take(80)) sb.appendLine("$k  — ${v.take(4).joinToString()}")
        sb.appendLine("${clipped.size} texts cut off without a sign")
        for ((k, v) in clipped.entries.take(80)) sb.appendLine("\"$k\"  — ${v.take(4).joinToString()}")
        if (narrow.isNotEmpty()) sb.appendLine("(To look at: ${narrow.size} short labels on several lines)")
        for ((k, v) in narrow.entries.take(120)) sb.appendLine("$k  — ${v.take(3).joinToString()}")
        return sb.toString()
    }
}
