package dev.uem.em.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.uem.em.data.Words
import dev.uem.em.gen.PastTeams
import dev.uem.em.model.Org
import dev.uem.em.model.Player
import dev.uem.em.model.Team
import dev.uem.em.model.World

/**
 * Tappable names everywhere: any text that mentions a team, organisation, competition or player of
 * the world links to its page. Explicit links ([PlayerLink], [TeamLink], [OrgLink], [CompLink]) are
 * used where the id is known; free text (news, inbox, history lines, descriptions, info rows) is
 * scanned against an index of the world's names.
 */
object Links {
    /** Navigation (set by the app shell; off while a live match is on screen). */
    @Volatile var go: ((Screen) -> Unit)? = null

    sealed class Target { abstract val screen: Screen }
    class T(val id: Int) : Target() { override val screen get() = Screen.Team(id) }
    class O(val id: Int) : Target() { override val screen get() = Screen.Org(id) }
    class C(val id: Int) : Target() { override val screen get() = Screen.Comp(id) }
    class P(val id: Int) : Target() { override val screen get() = Screen.Player(id) }
    class S(val id: Int) : Target() { override val screen get() = Screen.Staff(id) }
    /** A country's amateur league in a game, and its open cup. */
    class A(val titleId: String, val country: String) : Target() { override val screen get() = Screen.Amateur(titleId, country) }
    class N(val titleId: String, val country: String) : Target() { override val screen get() = Screen.OpenCup(titleId, country) }
    /** A phrase that names no one ([Words.phrases]): read as a whole, never a link. */
    private object Plain : Target() { override val screen get() = Screen.Home }

    /** Month names in dates ("3 Mar 2001", "25 May – 20 Jun"): never a player called Mar, May or Jun. */
    private val MONTHS = "Jan Feb Mar Apr May Jun Jul Aug Sep Oct Nov Dec January February March April June July August September October November December".split(' ').toHashSet()

    /** The word at [i]..[j] is the month of a date: a day before it, or a year or a day after it. */
    private fun inDate(text: String, i: Int, j: Int): Boolean {
        if (text.substring(i, j).trimEnd(',', '.', ')', ':', ';') !in MONTHS) return false
        var a = i - 1
        while (a >= 0 && text[a] == ' ') a--
        if (a >= 0 && a < i - 1 && text[a].isDigit()) return true
        var b = j
        while (b < text.length && text[b] == ' ') b++
        return b > j && b < text.length && text[b].isDigit()
    }

    /** A character or a map is meant where a player could have its name: "on Viktor", "(Mirage)", "Kayn: nerfed", "back to Ashe 2 times". */
    private val CHAR_BEFORE = Regex("(?:\\(|\\bMap \\d+ — |\\b(?:on|back to|their|nerfed|buffed|banned|ban|pick|picked|how|playing|Hero|Agent|hero|agent)[: ] ?|\\b[CQEXR]: )$")
    private val CHAR_AFTER = Regex("^(?:: (?:buffed|nerfed|reworked|adjusted)| in \\d+ of | \\d+ times| \\d+[–-]\\d+| ×\\d| going \\d+[–-]\\d+| keeps showing| nerf| buff)")
    /** Lee "Faker" Sang-hyeok: the words of a real name before and after the quoted in-game name (other people can be called "Lee"). */
    private val QUOTED = Regex("((?:\\p{Lu}[\\p{L}.'’-]*\\s){1,3})\"[^\"\\n]{1,24}\"((?:\\s\\p{Lu}[\\p{L}'’-]*){1,3}(?=$|[\\s]*[,;()·–|])|\\s\\p{Lu}[\\p{L}'’-]*)?")
    /** What a patch does to a thing of the game, behind its name. */
    private const val CHANGED = "(?:buffed|nerfed|reworked|adjusted|now playable|no longer played|reward increased|reward reduced|price lowered|recoil increased)\\b"
    /** Where a note begins: on a line of its own, or in a row ("…; Kayn: nerfed", "… · Kayn: nerfed", "Biggest changes: Kayn: nerfed"). */
    private const val NOTE = "(?:^(?:• )?|(?<=; |· |: ))"
    /** What a patch brings to a game ("New agent: Naedek (Duelist) — C: Dash; Q: Flare"), up to the next note: the words made up for it are nobody's name. */
    private val BROUGHT = Regex("(?m)${NOTE}New (?:champion|hero|agent|item|spell|weapon|map|objective|keystone|core talent|arcana|facet|elemental drake)\\b.*?(?=; [^:;\\n]{2,60}: $CHANGED|; New |$)")
    /** What a note is about ("Spell — Flash: buffed", "Ares: nerfed — price raised", "Kayn: now playable in the mid lane too"): a thing of the game, whoever is called like it. */
    private val ABOUT = Regex("(?m)$NOTE(?:[^:;·\\n]{2,60}(?=: $CHANGED)|Spell — [^:;·\\n]{2,60}(?= removed from the game| returns to the game))")
    /** The maps of a new season ("Lotus, Sunset, Summit — Ascent in, Abyss out; Breeze in, Bind out"). */
    private val POOL = Regex("(?m)^(?:[^,;:—\\n]{2,30}, ){2,}[^,;:—\\n]{2,30} — (?:[^,;:—\\n]{2,30} in, [^,;:—\\n]{2,30} out(?:; )?)+")
    /** A map that takes another one's place ("Map pool: Haven returns to the competitive pool from season 2028, replacing Abyss."). */
    private val SWAPPED = Regex("Map pool: [^\\n;]{2,40}? (?:joins|returns to) the competitive pool from season \\d+, replacing [^.;\\n]{2,40}")
    /** A rank of the ladder: "(19, Iron 4)". */
    private val RANK_BEHIND = Regex(" [1-5]\\b")
    private val NOTE_WORDS = listOf("buffed", "nerfed", " playable ", " no longer played ", "reworked", "adjusted", "reward ", "price lowered", "recoil increased", "Spell — ")

    /** The games' short names, which stand before a position ("CS2 SUP"). Asked for when a text needs them: the first screen touches this object before the games are loaded. */
    private val GAMES by lazy { dev.uem.em.titles.Catalogue.IDS.map { dev.uem.em.titles.Catalogue.get(it).short } }

    private fun aroundHandles(text: String): List<IntRange> = QUOTED.findAll(text).flatMap { m -> listOfNotNull(m.groups[1]?.range, m.groups[2]?.range) }.toList()

    private fun ofCharacter(text: String, a: Int, b: Int) =
        CHAR_BEFORE.containsMatchIn(text.substring(maxOf(0, a - 12), a)) || CHAR_AFTER.containsMatchIn(text.substring(b, minOf(text.length, b + 16)))

    /** The world's names: what each opens, how well known it is (of two alike the better known one counts), and all by first word. */
    private class Index(w: World) {
        val world = System.identityHashCode(w)
        var players = 0
        private var teams = w.teams.size
        private var orgs = w.orgs.size
        private val others = sizes(w)
        val names = HashMap<String, Target>()
        val weight = HashMap<String, Double>()
        val byFirst = HashMap<String, MutableList<Pair<String, Target>>>()
        /** The national teams by game and country ("lol|KR"). */
        val nations = HashMap<String, Int>()

        fun nation(t: Team) { if (t.nationalOf.isNotEmpty()) nations.putIfAbsent(t.titleId + "|" + t.nationalOf, t.id) }

        fun fits(w: World) = world == System.identityHashCode(w) && players <= w.players.size && teams <= w.teams.size && orgs <= w.orgs.size && others == sizes(w) &&
            (teams until w.teams.size).all { aside(w.teams[it]) } && (orgs until w.orgs.size).all { i -> w.orgs[i].teams.let { l -> l.isNotEmpty() && l.all { aside(w.teams[it]) } } }
        private fun sizes(w: World) = listOf(w.comps.size, w.staff.size)

        /**
         * Players and coaches whom their name alone does not tell: it is an ordinary word, a number or very short, or someone or something better
         * known has it. With their club behind it ("Career (DK)") it does, see [byClub].
         */
        val hard = HashMap<String, MutableList<Target>>()

        /** The leagues whose tag does not tell by itself, see [shortLeague]. */
        val tags = HashMap<String, C>()
        private fun hard(name: String, who: Target) { hard.getOrPut(name) { ArrayList(1) }.add(who) }

        /** The name as it is listed, or null if a better known one has it (or it is no name to look for). */
        fun put(name: String, t: Target, wt: Double): String? {
            val n = name.trim()
            if (n.length < 2 || n.all { it.isDigit() }) return null
            val prev = weight[n]
            if (prev != null && wt <= prev) return null
            names[n]?.let { if (it is P || it is S) hard(n, it) }
            names[n] = t; weight[n] = wt
            return n
        }

        /** Active and real (or famous) players' in-game names; one that several have goes to the best known of them. */
        fun put(p: Player): String? {
            if (p.retired && !p.real && p.awards.isEmpty()) return null
            val n = if (p.handle.length < 3 || !tells(p)) null else put(p.handle, P(p.id), p.ca + (if (p.retired) -40.0 else 0.0) + (if (p.real) 10.0 else 0.0))
            if (n == null) hard(p.handle, P(p.id))
            return n
        }

        /** A coach known by an in-game name (a player of the same name comes first). */
        fun put(s: dev.uem.em.model.Staff) {
            if (s.handle.isEmpty()) return
            val told = s.handle.length >= 3 && s.handle !in Words.LOWER && !Words.common(s.handle) && (s.real || !Words.own(s.handle))
            if (!told || put(s.handle, S(s.id), if (s.teamId >= 0) 20.0 else 1.0) == null) hard(s.handle, S(s.id))
        }

        /** A club without a full team (a team of the past in an amateur league, or an amateur club whose page was opened). */
        private fun aside(t: Team) = !t.active && t.trophies.isEmpty() && t.nationalOf.isEmpty()

        /** It comes after everyone else of its name, and only by a name that is no ordinary word. */
        fun put(t: Team): String? = if (aside(t) && t.kind != PastTeams.ALIAS && Words.telling(t.name)) put(t.name, T(t.id), 5.0) else null

        /** The same for an organisation that has only such clubs. */
        fun put(w: World, o: Org): String? {
            val clubs = o.teams.filter { w.teams[it].kind != PastTeams.ALIAS }
            return if (clubs.isNotEmpty() && Words.telling(o.name)) put(o.name, if (clubs.size == 1) T(clubs[0]) else O(o.id), 6.0) else null
        }

        private fun list(n: String?) {
            if (n == null) return
            val l = byFirst.getOrPut(n.substringBefore(' ')) { ArrayList(1) }
            l.removeAll { it.first == n }; l.add(n to names.getValue(n)); l.sortByDescending { it.first.length }
        }

        /** The players and amateur clubs that came into the world since: while the game simulates, the screens redraw every second. */
        fun grow(w: World) {
            while (players < w.players.size) list(put(w.players[players++]))
            while (teams < w.teams.size) w.teams[teams++].let { nation(it); list(put(it)) }
            while (orgs < w.orgs.size) list(w.orgs[orgs++].let { o -> if (o.joined >= 0 || o.name.isBlank() || Words.spoken(o.name)) null else put(w, o) })
        }
    }
    @Volatile private var index: Index? = null

    private fun build(w: World): Index {
        val idx = Index(w)
        fun put(name: String, t: Target, wt: Double) { idx.put(name, t, wt) }
        for (p in w.players) idx.put(p)
        idx.players = w.players.size
        // Staff by full name; a coach known by an in-game name also by that.
        for (s in w.staff) if (!s.retired || s.real) {
            if (' ' in s.name()) put(s.name(), S(s.id), 600.0)
            idx.put(s)
        }
        for (p in Words.phrases) put(p, Plain, 0.5)
        // Competitions (unique names), organisations, teams (a name shared by an organisation's teams in several games opens the organisation).
        for (c in w.comps) put(c.name, C(c.id), 1000.0 + c.season)
        for (t in w.teams) { idx.nation(t); idx.put(t) }
        val teamsByName = w.teams.filter { it.active || it.trophies.isNotEmpty() }.groupBy { it.name }
        for ((name, ts) in teamsByName) {
            if (Words.unclear(name)) continue
            val orgs = ts.map { it.orgId }.distinct()
            if (ts.size == 1) put(name, T(ts[0].id), 2000.0) else if (orgs.size == 1) put(name, O(orgs[0]), 2000.0) else put(name, T(ts.maxBy { it.elo }.id), 2000.0)
        }
        val shorts = HashMap<String, Int>()
        for (t in w.teams) if (t.active) shorts[t.short] = (shorts[t.short] ?: 0) + 1
        for (t in w.teams) if (t.active && shorts[t.short] == 1 && t.short.length >= 3 && t.short.lowercase() !in Words.COMMON && t.short != t.name) put(t.short, T(t.id), 1500.0)
        // Leagues open their current (or latest) competition.
        val comps = w.comps.groupBy { it.leagueId }
        for (l in w.leagues) {
            val c = comps[l.id]?.maxWithOrNull(compareBy({ it.season }, { if (it.status > 0) 1 else 0 }, { it.startDay })) ?: continue
            put(l.name, C(c.id), 900.0); if (l.short.length >= 3) put(l.short, C(c.id), 800.0)
            if (l.short.length == 2 || idx.names[l.short]?.let { it !is C } == true) idx.tags[l.short] = C(c.id)
        }
        // The countries' amateur leagues, and their open cups once one was drawn (the edition you play in is a competition too).
        for (s in w.amScenes) {
            if (s.status == dev.uem.em.model.AmScene.AMATEUR || s.past.isNotEmpty()) put(dev.uem.em.mgmt.Amateur.leagueName(s), A(s.titleId, s.country), 700.0)
            if (s.cups.isNotEmpty()) put(dev.uem.em.mgmt.OpenCups.name(w, s), N(s.titleId, s.country), 700.0)
        }
        // An organisation whose name is an ordinary word ("TOP") reads as the word ("BLG · TOP" is a position).
        for (o in w.orgs) if (o.joined < 0 && o.name.isNotBlank() && !Words.spoken(o.name)) {
            val active = o.teams.filter { w.teams[it].active }
            if (active.isEmpty() && o.teams.isNotEmpty() && o.teams.all { w.teams[it].trophies.isEmpty() }) { idx.put(w, o); continue }
            put(o.name, if (active.size == 1 && w.teams[active[0]].name == o.name) T(active[0]) else O(o.id), 2500.0)
        }
        for ((n, t) in idx.names) idx.byFirst.getOrPut(n.substringBefore(' ')) { ArrayList(1) }.add(n to t)
        for (l in idx.byFirst.values) if (l.size > 1) l.sortByDescending { it.first.length }
        return idx
    }

    private fun indexFor(w: World): Index {
        index?.let { if (it.fits(w)) { it.grow(w); return it } }
        return build(w).also { index = it }
    }

    /** Reads the names of a career that is being opened, before its first page needs them (on the loading thread). */
    fun prepare(w: World) { index = build(w) }

    /** Someone or something was renamed, or the career is closed: the names are read again when a page needs them. */
    fun forget() { index = null; booked = null; clubs.clear() }

    /** The real clubs of a game by name and by short name, letters and digits only. */
    private class Clubs(val world: Int) { var size = 0; val names = HashMap<String, Int>(); val shorts = HashMap<String, Int>(); val rests = HashMap<String, Int>() }
    /** What is left of many a club's name without its first word: it names nobody. */
    private val ANYBODY = setOf("esports", "esport", "gaming", "team", "club", "academy", "challengers", "youth", "esportsclub", "esportsacademy", "gamingacademy")
    private val clubs = java.util.concurrent.ConcurrentHashMap<String, Clubs>()

    /** The club of a game that a record of real events means by [name] ("KT Rolster" is kt Rolster here, "LNG Esports" is Suzhou LNG Esports), or -1. */
    @Synchronized fun club(w: World, titleId: String, name: String): Int {
        if (name.isBlank()) return -1
        val here = System.identityHashCode(w)
        val c = clubs[titleId]?.takeIf { it.world == here && it.size <= w.teams.size } ?: Clubs(here).also { clubs[titleId] = it }
        while (c.size < w.teams.size) {
            val t = w.teams[c.size++]
            if (t.titleId != titleId || !t.real || t.nationalOf.isNotEmpty()) continue
            c.names.putIfAbsent(dev.uem.em.mgmt.HistoryBook.norm(t.name), t.id)
            c.shorts.putIfAbsent(dev.uem.em.mgmt.HistoryBook.norm(t.short), t.id)
            // (Without the city or sponsor in front, unless two clubs are the same then.)
            val rest = dev.uem.em.mgmt.HistoryBook.norm(t.name.substringAfter(' ', ""))
            if (rest.length > 2 && rest !in ANYBODY) c.rests.merge(rest, t.id) { a, b -> if (a == b) a else -1 }
        }
        val n = dev.uem.em.mgmt.HistoryBook.norm(name)
        return c.names[n] ?: c.shorts[n] ?: c.rests[n] ?: -1
    }

    /** Whether an in-game name can be told from the words of a sentence ("Bo5" and "Mid" cannot). */
    internal fun tells(handle: String) = handle !in Words.LOWER && !Words.common(handle) && handle.lowercase() !in Words.positions
    private fun tells(p: Player) = tells(p.handle) && (p.real || !Words.own(p.handle))

    /** The clubs (by name and tag) and players of a rebuilt amateur season. */
    private fun names(b: dev.uem.em.mgmt.Book): List<Pair<String, Target>> = booked?.takeIf { it.first === b }?.second ?: run {
        val all = b.world.teams.flatMap { listOf(it.name to T(it.id), it.short to T(it.id)) } + b.world.players.filter { tells(it) }.map { it.handle to P(it.id) }
        all.filter { it.first.length >= 2 }.distinctBy { it.first }.sortedByDescending { it.first.length }.also { booked = b to it }
    }
    @Volatile private var booked: Pair<dev.uem.em.mgmt.Book, List<Pair<String, Target>>>? = null

    private fun startsPlayer(idx: Index, text: String, at: Int): Boolean {
        var j = at
        while (j < text.length && !text[j].isWhitespace()) j++
        val word = text.substring(at, j).trimEnd(',', '.', ';')
        return idx.byFirst[word]?.any { it.second is P } == true || text.startsWith(" (", j) && idx.hard[word]?.any { it is P } == true
    }

    /**
     * Whether a club's tag that is also a position's stands for the position: "SEN yosemite" in a list of positions is the sentinel, "LoL · SUP · T1" and "CS2 SUP · MOUZ"
     * the support; so it is alone in a table's cell, at the head of a line ("SUP · rating 1.32") and in "plays SUP usually". (A club meant there is handed over, see [find].)
     */
    private fun asPosition(idx: Index, text: String, i: Int, end: Int): Boolean =
        text.startsWith(" ", end) && startsPlayer(idx, text, end + 1) || text.startsWith("· ", i - 2) || i > 3 && GAMES.any { text.startsWith("$it ", i - it.length - 1) } ||
            text.startsWith("plays ", i - 6) || (0 until i).all { text[it].isWhitespace() } && (text.startsWith(" · ", end) || (end until text.length).all { text[it].isWhitespace() })

    /**
     * The club in brackets behind the name of a player or coach ("Faker (T1)", "Perkz (G2 Esports)", "TOP Zeus (KR)" for a national team): one they are
     * or were with, so that a namesake of another game leads nobody to a wrong club. By itself such a tag can be too short to tell, or clubs of
     * several games share it.
     */
    private fun clubAfter(w: World, idx: Index, text: String, end: Int, who: Target): Triple<Int, Int, Target>? {
        if (!text.startsWith(" (", end)) return null
        val a = end + 2; val b = text.indexOf(')', a)
        if (b - a !in 1..40) return null
        val said = text.substring(a, b)
        fun named(id: Int) = id.takeIf { w.teams.getOrNull(it)?.let { t -> t.short == said || t.name == said } == true }
        val club = when (who) {
            is P -> w.players.getOrNull(who.id)?.let { p ->
                named(p.teamId) ?: (if (said in p.nats()) idx.nations[p.titleId + "|" + said] else null) ?: p.career.asReversed().firstNotNullOfOrNull { named(it.teamId) }
            }
            is S -> w.staff.getOrNull(who.id)?.let { s -> named(s.teamId) ?: s.spells.asReversed().firstNotNullOfOrNull { named(it.teamId) } }
            else -> null
        } ?: return null
        return Triple(a, b, T(club))
    }

    /**
     * The person at [i]..[end] and their club, where only the club behind the name tells who it is: "SUP Career (DK)", "ROM Buzz (GP)" with a better
     * known Buzz in another game, "Coach of the Split: Score (kt Rolster)", who once played there. Null: the name does.
     */
    private fun byClub(w: World, idx: Index, text: String, i: Int, end: Int): Pair<Target, Triple<Int, Int, Target>>? {
        if (!text.startsWith(" (", end)) return null
        val name = text.substring(i, end)
        val others = idx.hard[name] ?: return null
        val known = idx.names[name]?.takeIf { it is P || it is S }
        val coach = text.startsWith("Coach of the Split: ", i - 20) || text.startsWith("oach ", i - 5)
        val best = (others + listOfNotNull(known)).mapNotNull { who -> clubAfter(w, idx, text, end, who)?.let { who to it } }.maxWithOrNull(compareBy(
            { (it.first is S) == coach },
            { (who, club) -> (club.third as T).id == (if (who is S) w.staff[who.id].teamId else w.players[(who as P).id].teamId) },
            { it.first === known }, { (who, _) -> if (who is P) w.players[who.id].ca else 50.0 }))
        return best?.takeIf { it.first !== known }
    }

    /** Where the club's tag ends that stands at [i] in "9/0/11 on Swain against KBG, game 1 of the final", or -1. (A player there has numbers behind them.) */
    private fun against(text: String, i: Int): Int {
        if (!text.startsWith("against ", i - 8)) return -1
        var j = i
        while (j < text.length && text[j].isLetterOrDigit()) j++
        return if (j > i && (j == text.length || text[j] in ",.;)")) j else -1
    }

    /** The club of that tag, in the game of the person named last ([found]). */
    private fun clubAgainst(w: World, idx: Index, text: String, i: Int, found: List<Triple<Int, Int, Target>>): Triple<Int, Int, Target>? {
        val j = against(text, i)
        if (j < 0) return null
        val game = when (val who = found.lastOrNull { it.third is P || it.third is S }?.third) {
            is P -> w.players.getOrNull(who.id)?.titleId
            is S -> w.staff.getOrNull(who.id)?.titleId
            else -> null
        } ?: return null
        val said = text.substring(i, j)
        val clubs = w.teams.filter { it.active && it.titleId == game && it.short == said }
        val nation = idx.nations["$game|$said"]
        // The team named last tells: a national team plays national teams, and of two clubs with that tag it is the one of their league.
        val last = (found.lastOrNull { it.third is T }?.third as? T)?.let { w.teams.getOrNull(it.id) }
        val club = clubs.singleOrNull() ?: clubs.filter { last != null && last.leagueId >= 0 && it.leagueId == last.leagueId }.singleOrNull()
        return (if (clubs.isEmpty() || nation != null && last?.nationalOf?.isNotEmpty() == true) nation else club?.id)?.let { Triple(i, j, T(it)) }
    }

    /**
     * A league's tag that is too short to tell by itself, or that a club has as well ("CD", "AL"), where the words around it tell: "relegated to CD",
     * "RL playoffs: 4 → 6 teams", "over 39 games (RL S1, RL S2)", "RL 2028 Split 3 awards".
     */
    private fun shortLeague(w: World, idx: Index, text: String, i: Int): Triple<Int, Int, Target>? {
        var j = i
        while (j < text.length && text[j].isLetterOrDigit()) j++
        if (j - i !in 2..6) return null
        val league = idx.tags[text.substring(i, j)] ?: return null
        val behind = text.startsWith(" playoffs", j) || text.startsWith(") earned a place", j) || SPLIT_BEHIND.matchesAt(text, j)
        if (!behind && BEFORE_LEAGUE.none { text.startsWith(it, i - it.length) }) return null
        val e = edition(w, league.id, text, j)
        return if (e != null) Triple(i, e.second, C(e.first)) else Triple(i, j, league)
    }

    /** "LPL 2028 Split 3" is that very edition, not the league's latest: its competition and where the words end ([at]: behind the league's name). */
    private fun edition(w: World, comp: Int, text: String, at: Int): Pair<Int, Int>? {
        val m = EDITION.matchAt(text, at) ?: return null
        val league = w.comps.getOrNull(comp)?.leagueId?.takeIf { it >= 0 } ?: return null
        val year = m.groupValues[1].toInt(); val split = m.groupValues[2].toInt()
        return w.comps.firstOrNull { it.leagueId == league && it.season == year && it.split == split }?.let { it.id to m.range.last + 1 }
    }
    private val EDITION = Regex(" (20\\d\\d) Split (\\d)\\b")
    private val SPLIT_BEHIND = Regex(" (?:20\\d\\d )?S(?:plit )?\\d\\b")
    private val BEFORE_LEAGUE = listOf("relegated to ", "promoted to ", " leave ")

    /** Whether the word at [i] ends the name of a made-up club that is no more ("Tema Sharks fold"): it is not the player called Sharks. */
    private fun endsClub(text: String, i: Int, name: String): Boolean {
        if (name !in dev.uem.em.mgmt.Amateur.WORDS || i < 2 || text[i - 1] != ' ') return false
        var a = i - 1
        while (a > 0 && text[a - 1].isLetter()) a--
        return text[a].isUpperCase() && (a until i - 1).any { text[it].isLowerCase() }
    }

    /** Whether the word before [end] begins such a name ("Summit Stags fold", "Iron Lions join the …"): it is not the player called Summit. */
    private fun startsClub(text: String, end: Int): Boolean {
        var a = end
        repeat(3) {
            if (a + 1 >= text.length || text[a] != ' ' || !text[a + 1].isUpperCase()) return false
            var b = a + 1
            while (b < text.length && text[b].isLetter()) b++
            if (text.substring(a + 1, b) in dev.uem.em.mgmt.Amateur.WORDS) return true
            a = b
        }
        return false
    }

    /**
     * Spans of the text that name something: start, end, target. A [help] sentence names no one: only competitions count there.
     * [clubs] and [people]: whose tags and in-game names the text holds ("Head coach, DK"); they open exactly those. On its own a
     * text opens a tag only when one club of all games has it and it is longer than two letters, and the best known of namesakes.
     * [book]: the text is on the page of a rebuilt amateur season: its own clubs and players come first.
     * [leagues]: leagues the text names by their tags, short ones too ("promotion and relegation with CD").
     */
    fun find(w: World, text: String, help: Boolean = false, clubs: List<Int> = emptyList(), people: List<Int> = emptyList(), book: dev.uem.em.mgmt.Book? = null, leagues: List<Int> = emptyList()): List<Triple<Int, Int, Target>> {
        if (text.length < 2) return emptyList()
        val idx = indexFor(w)
        val out = ArrayList<Triple<Int, Int, Target>>()
        var i = 0
        val n = text.length
        val around = if ('"' in text) aroundHandles(text) else null
        val brought = (if ("New " in text) BROUGHT.findAll(text).map { it.range }.toList() else emptyList()) +
            (if (NOTE_WORDS.any { it in text }) ABOUT.findAll(text).map { it.range }.toList() else emptyList()) +
            (if (" in, " in text && " — " in text) POOL.findAll(text).map { it.range }.toList() else emptyList()) +
            (if ("Map pool: " in text) SWAPPED.findAll(text).map { it.range }.toList() else emptyList())
        val given: List<Pair<String, Target>> = if (book != null) (if (help) emptyList() else names(book)) else if (clubs.isEmpty() && people.isEmpty() && leagues.isEmpty()) emptyList() else
            (clubs.mapNotNull { w.teams.getOrNull(it) }.map { it.short to T(it.id) } + people.mapNotNull { w.players.getOrNull(it) }.map { it.handle to P(it.id) } +
                leagues.mapNotNull { l -> w.leagues.getOrNull(l)?.let { x -> w.comps.lastOrNull { it.leagueId == l }?.let { x.short to C(it.id) } } })
                .filter { it.first.isNotEmpty() }.sortedByDescending { it.first.length }
        // (A club that was handed over is found by itself.)
        fun clubBehind(who: Target) { if (book == null && given.none { text.startsWith(it.first + ")", i + 2) }) clubAfter(w, idx, text, i, who)?.let { out.add(it); i = it.second } }
        while (i < n) {
            // The real name around an in-game name: only the in-game name is a link.
            if (around != null) { val skip = around.firstOrNull { i in it }; if (skip != null) { i = skip.last + 1; continue } }
            // (An amount of money is no name: "$24K".)
            if (!text[i].isLetterOrDigit() || (i > 0 && (text[i - 1].isLetterOrDigit() || text[i - 1] == '$'))) { i++; continue }
            var j = i
            while (j < n && !text[j].isWhitespace()) j++
            if (inDate(text, i, j)) { i = j; continue }
            val known = given.firstOrNull { (name, _) -> text.startsWith(name, i) && (i + name.length == n || !text[i + name.length].isLetterOrDigit()) }
            if (known != null) { out.add(Triple(i, i + known.first.length, known.second)); i += known.first.length; clubBehind(known.second); continue }
            val other = if (book == null) shortLeague(w, idx, text, i) ?: clubAgainst(w, idx, text, i, out) else null
            if (other != null) { out.add(other); i = other.second; continue }
            val person = if (book == null && !help) byClub(w, idx, text, i, j) else null
            if (person != null) { out.add(Triple(i, j, person.first)); out.add(person.second); i = person.second.second; continue }
            var word = text.substring(i, j)
            var cands = idx.byFirst[word]
            if (cands == null) {
                word = word.removeSuffix("'s").removeSuffix("’s").trimEnd(',', '.', ';', ':', '!', '?', ')', '"', '\'', '’', '”')
                cands = idx.byFirst[word]
            }
            var matched = false
            if (cands != null) for ((name, t) in cands) {
                if (!text.startsWith(name, i) || ((help || brought.any { i in it }) && t !is C && t !is A && t !is N && t !== Plain)) continue
                var end = i + name.length
                if (end < n && text[end].isLetterOrDigit()) continue
                if ((t is P || t is S || name != name.uppercase()) && name.lowercase() in Words.characters && ofCharacter(text, i, end)) break
                if (t is P && name in Words.cities && (i > 0 || end < n)) break
                if (t is T && name.lowercase() in Words.positions && asPosition(idx, text, i, end)) break
                // A club's tag in brackets or behind "against" is never the player called like it ("TOP MrNiboma (BOOM)").
                if (t is P && (text.startsWith("(", i - 1) && text.startsWith(")", end) || against(text, i) == end) && w.teams.any { it.active && it.short == name }) break
                if (t is P && (endsClub(text, i, name) || startsClub(text, end) || name in dev.uem.em.mgmt.SoloQueue.RANKS && RANK_BEHIND.matchesAt(text, end))) break
                val e = if (t is C && book == null) edition(w, t.id, text, end) else null
                if (e != null) end = e.second
                if (t !== Plain) out.add(Triple(i, end, if (e != null) C(e.first) else t))
                i = end; matched = true
                clubBehind(t)
                break
            }
            if (!matched) i = j
        }
        return out
    }

    /** Only these people, by their in-game names: for a text whose other words are heroes or maps (see [NoNames]). */
    fun only(w: World, text: String, people: List<Int>): List<Triple<Int, Int, Target>> {
        val who = people.mapNotNull { w.players.getOrNull(it) }.filter { it.handle.length > 1 && it.handle.lowercase() !in Words.characters }.sortedByDescending { it.handle.length }
        val out = ArrayList<Triple<Int, Int, Target>>()
        var i = 0
        while (i < text.length) {
            val p = if (i > 0 && text[i - 1].isLetterOrDigit()) null else
                who.firstOrNull { text.startsWith(it.handle, i) && text.getOrNull(i + it.handle.length)?.isLetterOrDigit() != true }
            if (p == null) i++ else { out.add(Triple(i, i + p.handle.length, P(p.id))); i += p.handle.length }
        }
        return out
    }
}

/** The colour of names that open a page inside text (free-text links and [PlayerNames]): light on the dark theme, deep on the light one, where the light blue is hardly readable. */
val LINK_COLOR: Color get() = if (arena) Ui.accent2 else if (Ui.palette.dark) Color(0xFF8DB4FF) else Color(0xFF2A5FC8)

/**
 * Players named in a list, each an explicit link by id. Free text links only the names it can tell apart from
 * ordinary words and numbers, so a handle like "ON", "13", "Viper" or "Hope" stays plain there: any list of players
 * whose ids are known goes through here. [label] first (its competition and team names link as in free text),
 * [extra] after each name, [tail] at the end.
 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun PlayerNames(w: World, ids: List<Int>, label: String = "", tail: String = "", color: Color = Ui.muted, size: TextUnit = 11.sp, beside: Boolean = false, extra: (Int) -> String = { "" }) {
    // ([beside]: the value of a KV row, at its right end; the label keeps its place.)
    androidx.compose.foundation.layout.FlowRow(if (beside) Modifier.widthIn(max = 230.dp) else Modifier.fillMaxWidth(),
        horizontalArrangement = if (beside) androidx.compose.foundation.layout.Arrangement.End else androidx.compose.foundation.layout.Arrangement.Start) {
        if (label.isNotEmpty()) LinkedText(label, color, size)
        ids.forEachIndexed { j, pid ->
            PlayerLink(w, pid, color = LINK_COLOR, size = size)
            val x = extra(pid)
            if (x.isNotEmpty()) Text(x, color = color, fontSize = size)
            if (j < ids.size - 1) Text(", ", color = color, fontSize = size)
        }
        if (tail.isNotEmpty()) LinkedText(tail, color, size)
    }
}

/** Text whose names of teams, organisations, competitions and players are tappable ([help]: a fixed help sentence, see [Note]; [clubs], [people]: whom it names, see [Links.find]). */
@Composable
fun LinkedText(text: String, color: Color = Ui.text, size: TextUnit = 13.sp, weight: FontWeight? = null, maxLines: Int = Int.MAX_VALUE, align: TextAlign? = null, modifier: Modifier = Modifier, help: Boolean = false, clubs: List<Int> = emptyList(), people: List<Int> = emptyList(), leagues: List<Int> = emptyList()) {
    val w = Sheets.world
    val go = Links.go
    val book = LocalBook.current
    val plain = LocalPlain.current
    val spans = remember(text, w, clubs, people, book, leagues, plain) { if (w == null || go == null) emptyList() else if (plain) Links.only(w, text, people) else Links.find(w, text, help, clubs, people, book, leagues) }
    if (spans.isEmpty()) { Text(text, color = color, fontSize = size, fontWeight = weight, maxLines = maxLines, overflow = TextOverflow.Ellipsis, textAlign = align, modifier = modifier); return }
    Text(linked(text, spans), color = color, fontSize = size, fontWeight = weight, maxLines = maxLines, overflow = TextOverflow.Ellipsis, textAlign = align, modifier = modifier)
}

@Composable
private fun linked(text: String, spans: List<Triple<Int, Int, Links.Target>>): AnnotatedString {
    val linkStyle = TextLinkStyles(SpanStyle(color = LINK_COLOR))
    return buildAnnotatedString {
        var at = 0
        for ((a, b, t) in spans) {
            if (a > at) append(text.substring(at, a))
            withLink(LinkAnnotation.Clickable("l$a", linkStyle) { Links.go?.invoke(t.screen) }) { append(text.substring(a, b)) }
            at = b
        }
        if (at < text.length) append(text.substring(at))
    }
}

/** A page's title whose names are links; like a [FitText] it takes a second line or a smaller size, and is not cut off ("MOUZ vs F…"). */
@Composable
internal fun LinkedTitle(text: String, size: TextUnit, weight: FontWeight, clubs: List<Int> = emptyList()) {
    val w = Sheets.world
    val go = Links.go
    val spans = remember(text, w, clubs, go == null) { if (w == null || go == null) emptyList() else Links.find(w, text, false, clubs) }
    androidx.compose.foundation.text.BasicText(linked(text, spans),
        style = androidx.compose.ui.text.TextStyle(color = Ui.text, fontSize = size, fontWeight = weight, lineHeight = TextUnit(1.15f, androidx.compose.ui.unit.TextUnitType.Em)),
        overflow = TextOverflow.Ellipsis, maxLines = 2, autoSize = remember(size) { WholeWords(10.sp, size) })
}

/** Pages about the game itself (items, runes, spells, objectives): their words name nobody, although a player is called "Magic" or "Flash". */
internal val LocalPlain = androidx.compose.runtime.staticCompositionLocalOf { false }

/** Rows that name nobody: a rank ("Divine"), a kind of character ("Fighter"), the labels of an editor ("Skin"). A [LinkedText] in it links only the people it is given. */
@Composable
internal fun NoNames(content: @Composable () -> Unit) = androidx.compose.runtime.CompositionLocalProvider(LocalPlain provides true, content = content)

@Composable
internal fun LinkName(label: String, screen: Screen?, color: Color, size: TextUnit, weight: FontWeight?, maxLines: Int, modifier: Modifier) {
    Text(label, color = color, fontSize = size, fontWeight = weight, maxLines = maxLines, overflow = TextOverflow.Ellipsis,
        modifier = if (screen != null) modifier.clickable { Links.go?.invoke(screen) } else modifier)
}

/** Opens a page when tapped, if there is one to open. */
internal fun Modifier.opens(screen: Screen?): Modifier = if (screen != null) clickable { Links.go?.invoke(screen) } else this

/** A club as a record of real events names it: it opens the club this world has for it. */
@Composable
internal fun RecordedClub(w: World, titleId: String, name: String, size: TextUnit = 11.sp) {
    val id = remember(titleId, name, w.teams.size) { Links.club(w, titleId, name) }
    val said = dev.uem.em.mgmt.Careers.called(titleId, name)
    if (id >= 0) TeamLink(w, id, label = said, color = LINK_COLOR, size = size) else LinkedText(said, color = Ui.muted, size = size)
}

@Composable
fun PlayerLink(w: World, id: Int, label: String? = null, color: Color = Ui.text, size: TextUnit = 13.sp, weight: FontWeight? = null, maxLines: Int = 1, modifier: Modifier = Modifier) {
    val p = w.players.getOrNull(id)
    LinkName(label ?: p?.handle ?: "—", if (p != null) Screen.Player(id) else null, color, size, weight, maxLines, modifier)
}

@Composable
fun TeamLink(w: World, id: Int, short: Boolean = false, label: String? = null, color: Color = Ui.text, size: TextUnit = 13.sp, weight: FontWeight? = null, maxLines: Int = 1, modifier: Modifier = Modifier) {
    val t = w.teams.getOrNull(id)
    LinkName(label ?: (if (short) t?.short else t?.name) ?: "TBD", if (t != null) Screen.Team(id) else null, color, size, weight, maxLines, modifier)
}

/** A nation by its flag and name: opens its national team in the game ([titleId]) the page is about. */
@Composable
internal fun NationLink(titleId: String, code: String, label: String? = null, color: Color = Ui.text, size: TextUnit = 13.sp, weight: FontWeight? = null, modifier: Modifier = Modifier) {
    val c = dev.uem.em.data.GameData.countries[code]
    LinkName(label ?: "${flag(code)} ${c?.name ?: code}", if (c != null && code !in dev.uem.em.mgmt.Extras.UNINHABITED) Screen.Nation(titleId, code) else null, color, size, weight, 1, modifier)
}

@Composable
fun OrgLink(w: World, id: Int, label: String? = null, color: Color = Ui.text, size: TextUnit = 13.sp, weight: FontWeight? = null, maxLines: Int = 1, modifier: Modifier = Modifier) {
    val o = w.orgs.getOrNull(id)
    LinkName(label ?: o?.name ?: "—", if (o != null) Screen.Org(id) else null, color, size, weight, maxLines, modifier)
}

@Composable
fun CompLink(w: World, id: Int, label: String? = null, color: Color = Ui.text, size: TextUnit = 13.sp, weight: FontWeight? = null, maxLines: Int = 1, modifier: Modifier = Modifier) {
    val c = w.comps.getOrNull(id)
    LinkName(label ?: c?.name ?: "—", if (c != null) Screen.Comp(id) else null, color, size, weight, maxLines, modifier)
}
