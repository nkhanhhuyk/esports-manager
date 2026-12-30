package dev.uem.em.ui

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.uem.em.model.World

/**
 * What an update brought (the owner asked for it, 30 Dec 2026): each new thing in a line or two, with a button that opens it in the career that is open. A card
 * on Home points to the page once after an update; it stays in More and in the side menu.
 */
internal object WhatsNew {
    /** A new thing. [where]: opens it in the open career; false when this career has nothing to show yet, then [later] says when it will. */
    class Thing(val title: String, val text: String, val icon: ImageVector, val button: String = "", val later: String = "", val where: ((GameVm, World) -> Boolean)? = null)

    class Release(val name: String, val things: List<Thing>)

    /** Goes up with every build that has something new to show: the last one somebody looked at is remembered. */
    const val RELEASE = 2

    private const val KEY = "whatsNewSeen"
    private fun prefs(c: Context) = c.getSharedPreferences("uem", Context.MODE_PRIVATE)
    fun seen(c: Context): Int = prefs(c).getInt(KEY, 0)
    fun see(c: Context) = prefs(c).edit().putInt(KEY, RELEASE).apply()
    /** Whether Home should mention it: something came with an update (after a first installation everything is new). */
    fun waits(c: Context): Boolean = seen(c) < RELEASE && try { c.packageManager.getPackageInfo(c.packageName, 0).let { it.lastUpdateTime > it.firstInstallTime } } catch (e: Exception) { false }

    private fun page(s: Screen): (GameVm, World) -> Boolean = { vm, _ -> vm.go(s); true }
    private fun part(s: Screen, name: String): (GameVm, World) -> Boolean = { vm, _ -> vm.openAt(s, name); true }
    /** A finished match of the clubs that are yours (or followed) whose box score is on the phone. */
    private fun lastMatch(vm: GameVm, w: World): Int? {
        val mine = Follow.choices(w).toSet(); val now = Follow.current(vm, w)
        return (w.fixtures.size - 1 downTo 0).asSequence().map { w.fixtures[it] }.filter { it.done && (it.a in mine || it.b in mine) && !dev.uem.em.mgmt.Spoilers.hidden(w, it.id) }
            .take(60).sortedByDescending { it.a == now || it.b == now }.firstOrNull()?.id
    }

    val RELEASES: List<Release> = listOf(
        Release("December 2026", listOf(
            Thing("Found your own club", "Your name, your crest, your colours and a first five of friends, at the bottom of your country's amateur league. In a new career, or leave your job for it. No board can dismiss you there.",
                Icons.Rounded.Home, "Plan a club") { vm, w -> if (dev.uem.em.mgmt.OwnClub.mine(w)) vm.go(Screen.Org(w.userOrg)) else vm.openFounding(); true },
            Thing("Two live matches at once", "On the unfolded screen \"$ANOTHER\" in the live view puts another match beside the one you watch or play, with its own draft, map and coach calls. Folded again, you switch between the two.",
                Icons.Rounded.PlayArrow, "Match centre") { vm, _ -> vm.go(Screen.Watch); true },
            Thing("This season's shirt", "Design what your club wears: pattern, cut, colours, and a company that pays for its place. You set the price and how many are made. Sales depend on what supporters think of it and on your season. In February they vote for the shirt of the year.",
                Icons.Rounded.ShoppingCart, "Shirt") { vm, w -> (w.userOrg >= 0).also { if (it) vm.go(Screen.Shirt()) } },
            Thing("Farewell matches", "Call a legend of your club back for one evening when they have stopped: old teammates beside them, today's team or old rivals against them. You choose the evening, the hall, who plays and where the money goes. Other clubs do it for their greatest too.",
                Icons.Rounded.Favorite, "Club legends", "From 1 January on, when somebody who meant a lot to your club has stopped. The way to one is on their page.") { vm, w ->
                w.farewells.lastOrNull { it.orgId == w.userOrg && it.status != dev.uem.em.mgmt.Farewells.OFF }?.let { vm.go(Screen.Farewell(it.id)); true } ?: false },
            Thing("Organisations come and go", "They start teams in new games by themselves, and now they also give single teams up: for money, results, supporters, a game they like better and more. Others take over the place, or the players are free. " +
                "Every winter has its list, with the reasons.",
                Icons.Rounded.Refresh, "Comings and goings", where = part(Screen.Transfers, "Organisations")),
            Thing("A cup of your own", "Invite clubs to a tournament on a free weekend. You choose the hall, the price of a ticket and the prize money, companies pay for their name on it, and a good cup is better known the next year.",
                Icons.Rounded.Star, "Plan a cup", "When you run a club that plays.") { vm, w -> dev.uem.em.mgmt.OwnCups.let { x -> if (x.mine(w).isEmpty() && x.blocked(w) != null) false else { vm.openAt(Screen.Business, "Venue and events"); true } } },
            Thing("Expansion drafts", "When a top league takes in two clubs, the others name whom they keep and the new ones pick from the rest on New Year's Day. Name your own list, or offer for a place and build a team from the picks.",
                Icons.Rounded.Person, "Open the draft", "Leagues announce their growth on 22 November. Your inbox says so when your league is one of them.") { vm, w ->
                w.drafts.lastOrNull { it.status != dev.uem.em.mgmt.ExpansionDraft.OFF }?.let { vm.go(Screen.ExpansionDraft(it.leagueId, it.season)); true } ?: false },
            Thing("Leagues split and join", "A country with enough strong clubs can leave the league it shares and start its own, which counts for the coefficient by itself. Two weak leagues can become one, and part again when both have grown. The Teams tab of a league shows how close it is.",
                Icons.Rounded.Refresh, "Events", where = page(Screen.Comps)),
            Thing("Pro or amateur, and from where", "A label under the name of every team and organisation says whether it is professional or amateur, and flags show where the clubs of a competition come from.",
                Icons.Rounded.Star, "Teams", where = page(Screen.Teams)),
            Thing("Coaches on the move", "Clubs buy coaches out, sack them, extend their contracts or let them go when a contract ends. A list of every move, and of the coaches who have to fear for their job.",
                Icons.Rounded.Person, "Coaching market", where = part(Screen.Transfers, "Coaches")),
            Thing("Every match told in writing", "The match page has a tab that tells what happened: kills, objectives, fights and rounds, minute by minute.",
                Icons.Rounded.Create, "Your last match", "After your first match.") { vm, w -> lastMatch(vm, w)?.let { vm.openAt(Screen.Match(it), COMMENTARY) } != null },
            Thing("A second world event", "Leagues without a place at the world championship send their champions to the International Wildcard Championship in October. Every region can score points for its coefficient there.",
                Icons.Rounded.Place, "Region standings", where = page(Screen.Regions)),
            Thing("Ranked matches", "Tap a player on the solo queue ladder: the last ten games with both teams' picks, a box score of each, the most played heroes and positions.",
                Icons.Rounded.Star, "Solo queue", where = page(Screen.SoloQ)),
            Thing("A word when simulating is done", "A notification drops down when a longer run ends, also while you use another app.",
                Icons.Rounded.Notifications, "Settings", where = part(Screen.Settings, "Playing")),
            Thing("A widget for the home screen", "Your next match, your last result and the messages that wait, without opening the game. A tap leads to the match.",
                Icons.Rounded.Home, "Settings", where = part(Screen.Settings, "Look")),
            Thing("Clubs start more teams", "Organisations with the money and the wish build a team in a game they do not play. The strong and the popular also have a second one in a game they play, in another country, like ONIC PH. So can you, on your organisation's page.",
                Icons.Rounded.AddCircle, "Your organisation", "When you run a club.") { vm, w -> if (w.userOrg >= 0) { vm.go(Screen.Org(w.userOrg)); true } else false },
            Thing("Shorter pages", "Settings, training and the match overview are split into tabs, region standings fold.", Icons.Rounded.Menu, "Training", "When you run a club.") { vm, w ->
                if (w.userOrg >= 0) { vm.openAt(Screen.Squad, "Training"); true } else false },
        )),
    )
}

/** The page: this update first, older ones folded. */
@Composable
internal fun WhatsNewScreen(vm: GameVm, w: World?) {
    val context = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(Unit) { WhatsNew.see(context) }
    LazyColumn(Modifier.fillMaxSize()) {
        for ((k, r) in WhatsNew.RELEASES.withIndex()) release(vm, w, r, k == 0)
        item(key = "end") { Gap(24) }
    }
}

private fun LazyListScope.release(vm: GameVm, w: World?, r: WhatsNew.Release, now: Boolean) {
    item(key = "r-${r.name}") { SectionLabel(if (now) "This update · ${r.name}" else r.name) }
    for (x in r.things) item(key = "${r.name}-${x.title}") { ThingCard(vm, w, x) }
}

@Composable
private fun ThingCard(vm: GameVm, w: World?, x: WhatsNew.Thing) = Card {
    Row(verticalAlignment = Alignment.Top) {
        Box(Modifier.size(36.dp).background(Ui.accentSoft, CircleShape), contentAlignment = Alignment.Center) { Icon(x.icon, null, tint = Ui.accent, modifier = Modifier.size(20.dp)) }
        HGap(12)
        Column(Modifier.weight(1f)) {
            Text(x.title, color = Ui.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Instructions(x.text)
            var none by rememberSaveable(x.title) { mutableStateOf(false) }
            if (x.where != null && w != null) {
                if (none) Text(x.later, color = Ui.gold, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
                else TextButton(onClick = { none = !x.where.invoke(vm, w) }, contentPadding = PaddingValues(horizontal = 0.dp, vertical = 4.dp), modifier = Modifier.testTag("new:${x.title}")) {
                    Text(x.button + "  ›", color = Ui.accent, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

/** On Home, once after an update. */
@Composable
internal fun WhatsNewCard(vm: GameVm) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var show by remember { mutableStateOf(WhatsNew.waits(context)) }
    if (!show) return
    val things = WhatsNew.RELEASES.first().things
    Card("New in this update", right = { Muted("${things.size} things", 11) }) {
        Instructions(things.take(3).joinToString(", ") { it.title.replaceFirstChar { c -> c.lowercase() } }.replaceFirstChar { it.uppercase() } + " and more.")
        Row {
            TextButton(onClick = { vm.go(Screen.New) }, modifier = Modifier.testTag("whats-new")) { Text("Have a look", color = Ui.accent, fontWeight = FontWeight.SemiBold) }
            TextButton(onClick = { WhatsNew.see(context); show = false }) { Text("Not now", color = Ui.muted) }
        }
    }
}
