package dev.uem.em.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.uem.em.model.World
import dev.uem.em.titles.Catalogue
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.Normalizer

/** One search hit: what it is, its name, a detail line, where it leads, and a key no other hit in the list has. */
class Hit(val kind: String, val name: String, val detail: String, val score: Int, val open: () -> Unit, val pic: (@Composable () -> Unit)? = null, val key: String = "$kind|$name|$detail")

/**
 * The names search looks through, copied from the world by [Search.index] and made lower case without accents by
 * [ready] (off the main thread: the game changes the world on the main thread, so the copy is taken there first).
 * One group per kind: ids, a first and an optional second name each (the second scores [Group.bPenalty] less) and a
 * boost each. Made once per visit to the search page instead of once per letter typed.
 */
class SearchIndex internal constructor(internal val groups: List<Group>, internal val chars: List<Pair<String, dev.uem.em.titles.CharDef>>, internal val pages: List<Page> = emptyList()) {
    /** A competition of the amateur scene: it is in no list of the career (its page works it out), so it is found by its page. */
    internal class Page(val name: String, val detail: String, val screen: Screen)
    internal class Group(val kind: Int, val ids: IntArray, val a: Array<String>, val b: Array<String>?, val bPenalty: Int, val boost: IntArray)
    @Volatile private var normalised = false

    /** Lower case without accents (once; on a worker thread). */
    fun ready(): SearchIndex {
        if (!normalised) {
            for (g in groups) { for (i in g.a.indices) g.a[i] = Search.norm(g.a[i]); g.b?.let { b -> for (i in b.indices) b[i] = Search.norm(b[i]) } }
            normalised = true
        }
        return this
    }

    /** A hit before it is drawn: its kind ([Search.KINDS]), the id (or the screen's or character's index) and its score. */
    class Found(val kind: Int, val id: Int, val score: Int)

    /** The best [limit] matches for [raw], best first (ties in the order screens, players, staff, teams, organisations, competitions, characters, amateur competitions). */
    fun rank(raw: String, limit: Int = 60): List<Found> {
        ready()
        val q = Search.norm(raw.trim())
        if (q.length < 2) return emptyList()
        val qSep = q.any { it in Search.SEPS }
        val out = ArrayList<Found>()
        for ((i, s) in Search.SCREENS.withIndex()) {
            val sc = maxOf(Search.scoreNorm(Search.norm(s.first), q, qSep), if (s.second.split(' ').any { it.startsWith(q) }) 55 else 0)
            if (sc > 0) out.add(Found(0, i, sc + 15))
        }
        for (g in groups) {
            val a = g.a; val b = g.b
            for (i in a.indices) {
                var sc = Search.scoreNorm(a[i], q, qSep)
                if (b != null) sc = maxOf(sc, Search.scoreNorm(b[i], q, qSep) - g.bPenalty)
                if (sc > 0) out.add(Found(g.kind, g.ids[i], sc + g.boost[i]))
            }
        }
        // Stable: equal scores keep the order above.
        return out.sortedByDescending { it.score }.take(limit)
    }
}

object Search {
    private val MARKS = Regex("\\p{M}+")
    internal const val SEPS = " -_."
    /** The kinds of hits, in the order they are listed when scores are equal. */
    val KINDS = listOf("Screen", "Player", "Staff", "Team", "Organisation", "Competition", "Character", "Amateur competition", "Amateur club")

    /** Lower case without accents, so "faker" finds "Faker" and "jose" finds "José" (plain ASCII skips the decomposition). */
    fun norm(s: String): String {
        for (ch in s) if (ch.code >= 128) return MARKS.replace(Normalizer.normalize(s, Normalizer.Form.NFD), "").lowercase()
        return s.lowercase()
    }

    /**
     * [n] and [q] already through [norm]: 100 the same, 80 [n] starts with [q], 60 a word of [n] (words split at
     * space, '-', '_' and '.') starts with [q] (never when [q] has one of those: [qSep]), 40 [q] inside [n], 0 not found.
     */
    internal fun scoreNorm(n: String, q: String, qSep: Boolean): Int {
        var i = n.indexOf(q)
        if (i < 0) return 0
        if (i == 0) return if (n.length == q.length) 100 else 80
        if (!qSep) while (i > 0) { if (SEPS.indexOf(n[i - 1]) >= 0) return 60; i = n.indexOf(q, i + 1) }
        return 40
    }

    /** Screens and menu destinations by name and keywords. */
    val SCREENS = listOf(
        Triple("Home", "home dashboard next match", Screen.Home), Triple("Squad, tactics, training, staff", "squad lineup tactics training staff contracts", Screen.Squad),
        Triple("Market (players and staff)", "market transfer free agents sign buy sell scout staff coach hire", Screen.Market), Triple("Inbox", "inbox messages mail offers", Screen.Inbox),
        Triple("Finances & facilities", "finances money budget facilities sponsors", Screen.Finances), Triple("Business", "business sponsors sponsorship creators streaming venue arena fan events merch", Screen.Business),
        Triple("This season's shirt", "shirt kit jersey design shop merch", Screen.Shirt()),
        Triple("Board", "board objectives confidence job", Screen.Board), Triple("Events", "events competitions leagues standings brackets amateur cups", Screen.Comps),
        Triple("Match centre", "watch live match replays", Screen.Watch), Triple("Schedule", "schedule calendar fixtures", Screen.Schedule),
        Triple("Teams", "teams directory", Screen.Teams), Triple("Players", "players search compare", Screen.Players), Triple("Staff", "staff coaches analysts scouts directory", Screen.StaffDir), Triple("Transfers", "transfers transfer history moves signings free agents contract ended released loans", Screen.Transfers),Triple("Stats hub", "stats leaderboards records", Screen.Stats),
        Triple("Tier lists", "tier list meta champions heroes agents", Screen.Tiers), Triple("Patch notes", "patch notes meta balance", Screen.Patches),
        Triple("History & awards", "history awards hall of fame goat champions", Screen.History), Triple("World rankings", "rankings world ranking", Screen.Rankings),
        Triple("World & nations", "world nations countries", Screen.World), Triple("Solo queue ladders", "solo queue ranked ladder", Screen.SoloQ),
        Triple("Social media", "social fans posts threads", Screen.Social), Triple("Development circuits", "amateur collegiate university game changers circuits", Screen.Circuits),
        Triple("Create a competition", "create custom competition editor", Screen.CompEditor), Triple("Items", "items builds", Screen.Library("items")),
        Triple("Runes, emblems & arcana", "runes emblems arcana talents", Screen.Library("runes")), Triple("Spells", "spells summoner battle", Screen.Library("spells")),
        Triple("Neutral objectives", "objectives dragon baron lord turtle roshan", Screen.Library("objectives")), Triple("Maps", "maps map pool layouts sites valorant cs2", Screen.MapBook()), Triple("Settings", "settings theme light dark delegation difficulty save export", Screen.Settings),
    )

    /**
     * The names to search, copied from the world. Call it where the world is changed (the main thread); then
     * [SearchIndex.ready] and [SearchIndex.rank] can run on a worker thread.
     */
    fun index(w: World): SearchIndex {
        val groups = ArrayList<SearchIndex.Group>()
        run {
            val n = w.players.size
            val ids = IntArray(n); val a = arrayOfNulls<String>(n); val b = arrayOfNulls<String>(n); val boost = IntArray(n)
            for (i in 0 until n) {
                val p = w.players[i]
                ids[i] = p.id; a[i] = p.handle; b[i] = "${p.first} ${p.last}"; boost[i] = (if (p.retired) 0 else 6) + (p.ca / 20).toInt()
            }
            groups.add(SearchIndex.Group(1, ids, a.requireNoNulls(), b.requireNoNulls(), 10, boost))
        }
        run {
            val st = w.staff.filter { !(it.retired && it.past.isEmpty()) }
            groups.add(SearchIndex.Group(2, IntArray(st.size) { st[it].id }, Array(st.size) { st[it].name() }, Array(st.size) { st[it].fullName() }, 10,
                IntArray(st.size) { (if (st[it].real) 6 else 0) + (st[it].rep / 25).toInt() }))
        }
        run {
            val ts = w.teams.filter { it.kind != dev.uem.em.gen.PastTeams.ALIAS }
            groups.add(SearchIndex.Group(3, IntArray(ts.size) { ts[it].id }, Array(ts.size) { ts[it].name }, Array(ts.size) { ts[it].short }, 0, IntArray(ts.size) { if (ts[it].active) 8 else 0 }))
        }
        run {
            // (Not the owner of nothing but another name of a club.)
            val os = w.orgs.filter { o -> o.joined < 0 && (o.teams.isEmpty() || o.teams.any { w.teams[it].kind != dev.uem.em.gen.PastTeams.ALIAS }) }
            groups.add(SearchIndex.Group(4, IntArray(os.size) { os[it].id }, Array(os.size) { os[it].name }, Array(os.size) { os[it].short }, 0, IntArray(os.size) { -5 }))
        }
        run {
            // Competitions: the newest edition of each name.
            val cs = w.comps.sortedByDescending { it.season }.distinctBy { it.name }
            groups.add(SearchIndex.Group(5, IntArray(cs.size) { cs[it].id }, Array(cs.size) { cs[it].name }, Array(cs.size) { cs[it].short }, 0, IntArray(cs.size) { -2 }))
        }
        val chars = Catalogue.IDS.flatMap { id -> Catalogue.get(id).characters.map { id to it } }
        groups.add(SearchIndex.Group(6, IntArray(chars.size) { it }, Array(chars.size) { chars[it].second.name }, null, 0, IntArray(chars.size) { -4 }))
        val pages = amateurPages(w)
        groups.add(SearchIndex.Group(7, IntArray(pages.size) { it }, Array(pages.size) { pages[it].name }, null, 0, IntArray(pages.size) { -3 }))
        run {
            // Clubs of the amateur leagues without a team record (made-up ones, until somebody opens their page).
            val at = ArrayList<Int>(); val names = ArrayList<String>(); val shorts = ArrayList<String>()
            for ((si, s) in w.amScenes.withIndex()) if (s.status == dev.uem.em.model.AmScene.AMATEUR) for ((ci, c) in s.clubs.withIndex())
                if (c.folded == 0 && c.teamId < 0 && c.past < 0) { at.add(si * CLUBS + ci); names.add(c.name); shorts.add(c.short) }
            groups.add(SearchIndex.Group(8, at.toIntArray(), names.toTypedArray(), shorts.toTypedArray(), 0, IntArray(at.size) { -2 }))
        }
        return SearchIndex(groups, chars, pages)
    }
    /** An amateur club as one number: its scene × this + its place among the scene's clubs. */
    private const val CLUBS = 10_000

    /** The national amateur leagues and cups and the continents' finals: your games first, then the biggest scenes (a word like "amateur" finds hundreds). */
    private fun amateurPages(w: World): List<SearchIndex.Page> {
        val mine = w.orgs.getOrNull(w.userOrg)?.teams.orEmpty().mapTo(HashSet()) { w.teams[it].titleId }
        val scenes = w.amScenes.sortedWith(compareByDescending<dev.uem.em.model.AmScene> { it.titleId in mine }.thenByDescending { it.score })
        val out = ArrayList<SearchIndex.Page>()
        for (id in scenes.map { it.titleId }.distinct()) {
            val t = Catalogue.get(id).short
            out.add(SearchIndex.Page("$t open cups", "$t · every national cup", Screen.OpenCups(id)))
            for (c in dev.uem.em.mgmt.Amateur.CONTINENTS) out.add(SearchIndex.Page("$t $c Amateur Finals", "$t · continental finals", Screen.AmateurFinals(id, c)))
        }
        for (s in scenes) {
            val t = Catalogue.get(s.titleId).short
            if (s.cups.isNotEmpty()) out.add(SearchIndex.Page(dev.uem.em.mgmt.OpenCups.name(w, s), "$t · national cup in December", Screen.OpenCup(s.titleId, s.country)))
            val pro = s.status == dev.uem.em.model.AmScene.PRO
            if (s.past.isNotEmpty() || !pro && s.clubs.any { it.folded == 0 })
                out.add(SearchIndex.Page(dev.uem.em.mgmt.Amateur.leagueName(s), if (pro) "$t · professional since ${s.since}, its amateur seasons" else "$t · amateur league", Screen.Amateur(s.titleId, s.country)))
        }
        return out
    }

    /** The hits to draw for [found] (on the main thread: the detail lines read the world). One hit per key. */
    fun hits(vm: GameVm, w: World, ix: SearchIndex, found: List<SearchIndex.Found>): List<Hit> {
        // (Where a game's unsigned players play is only worked out when one of them is found.)
        val homes = HashMap<String, Map<Int, dev.uem.em.mgmt.Amateur.Home>>()
        return found.mapNotNull { f ->
            when (f.kind) {
                0 -> SCREENS.getOrNull(f.id)?.let { (name, _, s) -> Hit("Screen", name, "Open", f.score, { vm.go(s) }, key = "screen:${f.id}") }
                1 -> w.players.getOrNull(f.id)?.let { p ->
                    val team = w.teams.getOrNull(p.teamId)
                    Hit("Player", p.handle, listOfNotNull(Catalogue.get(p.titleId).short, team?.name ?: if (p.retired) "retired" else homes.getOrPut(p.titleId) { dev.uem.em.mgmt.Amateur.homes(w, p.titleId) }[p.id]?.name ?: "free agent", realName(p).takeIf { it.isNotBlank() }).joinToString(" · "),
                        f.score, { vm.go(Screen.Player(p.id)) }, { PlayerPic(p, 30.dp) }, key = "player:${p.id}")
                }
                2 -> w.staff.getOrNull(f.id)?.let { s ->
                    Hit("Staff", s.name(), listOfNotNull(Catalogue.get(s.titleId).short, dev.uem.em.mgmt.Staffing.label(s), w.teams.getOrNull(s.teamId)?.name ?: if (s.retired) "retired" else "free agent").joinToString(" · "),
                        f.score, { vm.go(Screen.Staff(s.id)) }, key = "staff:${s.id}")
                }
                3 -> w.teams.getOrNull(f.id)?.let { t ->
                    Hit("Team", t.name, listOfNotNull(Catalogue.get(t.titleId).short, whereabouts(w, t).takeIf { it != "—" }).joinToString(" · "),
                        f.score, { vm.go(Screen.Team(t.id)) }, { TeamPic(t, 30.dp) }, key = "team:${t.id}")
                }
                4 -> w.orgs.getOrNull(f.id)?.let { o -> Hit("Organisation", o.name, "${count(o.teams.size, "team")} · reputation ${o.rep.roundToInt()}", f.score, { vm.go(Screen.Org(o.id)) }, key = "org:${o.id}") }
                5 -> w.comps.getOrNull(f.id)?.let { c ->
                    Hit("Competition", c.name, "${Catalogue.get(c.titleId).short} · ${dev.uem.em.mgmt.Legacy.yearOf(c.name, c.season)}${if (c.done) " · finished" else if (c.status == 1) " · in progress" else ""}", f.score, { vm.go(Screen.Comp(c.id)) }, key = "comp:${c.id}")
                }
                6 -> ix.chars.getOrNull(f.id)?.let { (tid, ch) ->
                    Hit("Character", ch.name, "${Catalogue.get(tid).short} · ${ch.cls}", f.score, { Sheets.openChar(ch.id) }, { CharPic(ch.id, ch.name, 30.dp, round = true, tap = false) }, key = "char:$tid:${ch.id}")
                }
                7 -> ix.pages.getOrNull(f.id)?.let { p -> Hit("Competition", p.name, p.detail, f.score, { vm.go(p.screen) }, key = "am:${f.id}") }
                8 -> w.amScenes.getOrNull(f.id / CLUBS)?.let { s ->
                    val at = f.id % CLUBS
                    s.clubs.getOrNull(at)?.let { c -> Hit("Team", c.name, "${Catalogue.get(s.titleId).short} · ${dev.uem.em.data.GameData.countries[s.country]?.name ?: s.country} · amateur club", f.score,
                        { openClub(vm, w, s.titleId, s.country, at) }, { ClubPic(w, f.id / CLUBS, at, 30.dp) }, key = "amclub:${f.id}") }
                }
                else -> null
            }
        }.distinctBy { it.key }
    }

    /** Everything matching [raw], best first, in one go (the search page does the same in steps, off the main thread). */
    fun find(vm: GameVm, w: World, raw: String, limit: Int = 60): List<Hit> {
        val ix = index(w).ready()
        return hits(vm, w, ix, ix.rank(raw, limit))
    }
}

/** Search everything from the top bar. */
@Composable
fun SearchScreen(vm: GameVm, w: World) {
    var q by rememberSaveable { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    // The names are copied here (the main thread) and made searchable on a worker, once per visit; each query then
    // runs on a worker too, so typing never waits for a pass over every player. The page does not search again while
    // the game runs (the hits' lines are read when they are shown).
    var index by remember(w) { mutableStateOf<SearchIndex?>(null) }
    LaunchedEffect(w) { val copy = Search.index(w); index = withContext(Dispatchers.Default) { copy.ready() } }
    var shown by remember(w) { mutableStateOf("" to emptyList<Hit>()) }
    LaunchedEffect(q, index) {
        val ix = index ?: return@LaunchedEffect
        val asked = q
        if (asked.trim().length < 2) { shown = asked to emptyList(); return@LaunchedEffect }
        val found = withContext(Dispatchers.Default) { ix.rank(asked) }
        shown = asked to Search.hits(vm, w, ix, found)
    }
    val hits = shown.second
    val current = shown.first == q
    Workspace(vm, "Find in career", "Results", listOf(Screen.Teams, Screen.Players), .39f, bottom = 16, summary = {
        item(key = "field") {
            OutlinedTextField(
                value = q, onValueChange = { q = it.take(40) }, singleLine = true, placeholder = { Text("Players, teams, events, characters, screens…") },
                leadingIcon = { Icon(Icons.Rounded.Search, null, tint = Ui.muted) },
                modifier = Modifier.fillMaxWidth().padding(12.dp).focusRequester(focus), shape = RoundedCornerShape(14.dp),
            )
        }
    }) {
        if (q.trim().length < 2) item(key = "note") { EmptyNote("Type at least two letters. Accents and case do not matter.") }
        else if (!current && hits.isEmpty()) item(key = "note") { EmptyNote("Searching…") }
        else if (current && hits.isEmpty()) item(key = "note") { EmptyNote("Nothing found for “${q.trim()}”.") }
        if (q.trim().length >= 2) for ((kind, group) in hits.groupBy { it.kind }) {
            item(key = "h:$kind") { SectionLabel("$kind (${group.size})") }
            items(group, key = { it.key }) { h ->
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp).clip(RoundedCornerShape(12.dp)).clickable { h.open() }.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val pic = h.pic
                    if (pic != null) { pic(); HGap(10) }
                    Column(Modifier.weight(1f)) {
                        Text(h.name, color = Ui.text, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(h.detail, color = Ui.muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}
