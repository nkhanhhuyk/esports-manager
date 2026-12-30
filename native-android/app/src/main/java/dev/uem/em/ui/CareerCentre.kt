package dev.uem.em.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.uem.em.mgmt.CareerBook
import dev.uem.em.model.World
import dev.uem.em.titles.Catalogue

internal val topics = linkedMapOf(
    "Academy classes" to "First recorded intake per academy. Senior appearances and sales measured since intake. Intake potential is available for new youth signings. Older records show the year-end snapshot.",
    "Qualification" to "Current round robins with an advancement cut. 240 Elo trials per event. Try a sweep by your selected club or by the first team shown. Clinches use strict win bounds before your scenario.",
    "Transfer grades" to "Arrival season and the next. Prior season versus destination, current primary role. Grades combine rating above role average, appearances, titles and value versus fee. Five games minimum.",
    "Roster eras" to "Retained games through the selected year. First and last appearances can include gaps. Three closing lineups earn dynasty status.",
    "Coefficients" to "Annual international placement scores through this year. Main events weighted 0.7, 1 and 1.4 like format reviews. The league link opens its latest completed event.",
    "Game analysis" to "Retained games in the selected season. Round events, position samples and objective timings need replays. Missing metrics mean no usable samples.",
    "Big games" to "Average rating and sample sizes from retained games this year. Categories overlap. Facing exit means a loss would eliminate the team.",
    "Finals" to "Team conversion in completed bracket finals through this year.",
    "Upsets" to "Lowest pre-match Elo expectations first. Top 200 under 40% through this year. Only newly simulated matches store these odds.",
    "Predictions" to "Illustrative title shares based on relative Elo among the entered teams. Not a bracket simulation.",
    "Golden Road" to "World champions who won every completed domestic top league event they entered and every international major that season.",
    "Championship sets" to "International majors won with a recorded appearance through this year. Play-ins do not count.",
    "Rank history" to "Season-end league club Elo ranks. Current year uses live Elo. Higher on the chart is better.",
    "Rivalries" to "Club rivalries weigh four seasons of finals, upsets, paid moves and local competition. Older seasons fade. International series below cover all years through the selected year.",
    "Succession" to "Current starters, expiry risk and three-year age projection. Choose a club or leave All to view your teams.",
    "Club projects" to "Ownership and training are live decisions. Coach philosophies follow their strongest coaching attribute.",
    "Club legends" to "30 games minimum. Each appearance adds one, each season 22 and each title 35. Current following adds up to 20. Icons need 175, legends 300.",
    "Trophy cabinet" to "Champions and runners-up, winning lineups and awards for this season. Open the event for its complete record.",
    "Greatest matches" to "Top 100 through this year for stakes, a deciding game and upset odds. Retained scores add 25 per opening game lost by the eventual winner.",
    "Compare eras" to "Compare archived teams, lineups and player ratings across seasons. Strongest seasons come first. A club filter applies to the first side.",
    "Record watch" to "Through this year. Record holder first, then the closest active challenger. Transfers use the largest single fee.",
    "Generations" to "Decade through this year. Best player seasons with 20 games, five-year birth groups and team peaks.",
    "Esports museum" to "Champions, transfers and patches from the year, plus legends and rosters through that season.",
    "Career challenges" to "Optional club achievements. Select a club or use All for the clubs you currently manage.",
    "Manager reputation" to "Live across all games. Regional, title and specialty fit can extend the job offer ceiling by up to ten and reduce wage requests by up to 2%. Starts tracking with this update.",
    "Manager hall" to "Dated tenures through this year. A series win earns one point and each title 25. Uses current division ownership. Your tenures take priority over employed general managers.",
    "Yearbook" to "Champions, MVPs and honours for the selected season and game.",
    "Historical database" to "Archived rosters, league results and Elo at season close. Follow links for current profiles.",
    "Where are they now?" to "Former teammates from the selected season. All uses the teams you manage.",
    "Dream teams" to "Best career legacy in each primary role with 30 recorded appearances. League and organisation eligibility use the current affiliations of clubs played for.",
    "Second careers" to "Retired players now on the staff database. Open the staff link for their career after playing.",
    "Manager legacy" to "Appointments and promotions observed since tracking began. Records before this update are not inferred.",
    "Career turns" to "Year-on-year rating changes of at least 0.03. At least ten games in each season. Charts show qualifying seasons.",
)

@Composable
internal fun CareerCentre(vm: GameVm,w: World) {
    var title by rememberSaveable { mutableStateOf(Follow.game(vm, w)) }
    var topic by rememberSaveable { mutableStateOf(topics.keys.first()) }
    var year by rememberSaveable { mutableIntStateOf(w.season) }
    var club by rememberSaveable(title) { mutableIntStateOf(-1) }
    var scenario by rememberSaveable(year,club) { mutableIntStateOf(0) }
    var page by rememberSaveable(topic,year,title,club) { mutableIntStateOf(0) }
    val names=topics.keys.toList()
    val report=report(vm,w,listOf(title,year,club,topic,scenario)) {
        CareerBook(w,title,year,club).entries(topic,scenario)
    }
    val teams=report(vm,w,title) { w.teams.filter { it.titleId==title && it.nationalOf.isEmpty() && it.kind.isEmpty() }
        .sortedWith(compareByDescending<dev.uem.em.model.Team> { w.isUserTeam(it.id) }.thenBy { it.name }).map { it.id } }
    Workspace(vm,"Career centre","Reports",listOf(Screen.World,Screen.Regions),summary={
        item { Tabs(w.titles.map { Catalogue.get(it).short },w.titles.indexOf(title)) { title=w.titles[it] } }
        item { Card("Explore") {
            SearchSelect("Report",names,names.indexOf(topic)) { topic=names[it] }
            Row {
                if(year>maxOf(1,w.firstSeason.takeIf { it>0 } ?: w.season-100)) Pill("‹ ${year-1}") { year-- }
                Pill("$year") { year=w.season }
                if(year<w.season) Pill("${year+1} ›") { year++ }
            }
            if (!teams.isNullOrEmpty()) {
                SearchSelect("Club",listOf("All") + teams.map { w.teams[it].short + " · " + w.teams[it].region },teams.indexOf(club)+1) {
                    club=teams.getOrNull(it-1) ?: -1
                }
                if (club>=0) TeamLink(w,club,color=Ui.accent)
            }
            if(topic=="Qualification") Tabs(listOf("Baseline","Win","Lose"),scenario) { scenario=it }
            Instructions(topics.getValue(topic))
            if(topic=="Game analysis") Instructions(when(title) {
                "lol" -> "Side choice and champion wins. Swaps require reversed top and carry lanes in most paired samples from 1–4 minutes."
                "mlbb" -> "Lord conversion measures game wins after taking Lord. Enemy camp clear tracking starts with new replays."
                "hok" -> "Rotations count lane changes from minutes 1–8. Presence measures time near lane paths while alive."
                "wildrift" -> "Lead at five and objective replies within 45 seconds."
                "dota2" -> "Versatility, Roshan and buyback survival. Recovery uses earned gold as a proxy for net worth."
                else -> "Clutches ranked by count. Map and composition figures show game wins. Five-second trades need timed replays. Uses the game's own rating."
            })
        } }
    }) {
        if (topic=="Compare eras") item { Exhibition(vm,w,title,year,club) }
        if(topic=="Club projects") item { Projects(vm,w,title) }
        if(topic=="Club legends" && w.userOrg>=0) item { FarewellsCard(vm,w,w.userOrg) }
        when {
            topic=="Compare eras" -> Unit
            report==null -> item { EmptyNote("Reading records when simulation is idle…") }
            report.isEmpty() -> item { EmptyNote("No qualifying records. Try a different year or club.") }
            else -> {
                val start=minOf(page*25,(report.size-1)/25*25)
                item { Row(Modifier.padding(horizontal=12.dp)) {
                    if(start>0) Pill("Previous") { page=start/25-1 }
                    Pill("${start+1}–${minOf(start+25,report.size)} of ${report.size}") { page=0 }
                    if(start+25<report.size) Pill("Next") { page=start/25+1 }
                } }
                for ((n, entry) in report.drop(start).take(25).withIndex()) item {
                    if (entry.rows.isNotEmpty()) AcademyClass(vm, w, entry, n == 0)
                    else Card(entry.label) {
                        if(entry.event>=0) CompLink(w,entry.event,color=Ui.gold,maxLines=3)
                        for (id in entry.teams) if(id>=0) TeamLink(w,id,color=Ui.accent,maxLines=2)
                        if(entry.players.isNotEmpty()) PlayerNames(w,entry.players,color=Ui.text)
                        if (topic=="Club legends" && entry.teams.isNotEmpty() && entry.players.isNotEmpty()) {
                            val team=w.teams[entry.teams.first()]
                            val person=w.players[entry.players.first()]
                            val honour=w.orgs.getOrNull(team.orgId)?.honours?.firstOrNull { it.player==person.id }
                            if (honour!=null) {
                                Muted("Handle retired · ${honour.year}")
                                PlayerLink(w,person.id,label=honour.handle)
                            } else if (entry.label=="Club legend" && year==w.season && person.retired &&
                                (person.path?.returnSeason ?: 0)==0 && w.isUserTeam(team.id)) {
                                Pill("Retire handle") {
                                    dev.uem.em.mgmt.ClubHonours.honour(w,team,person)
                                    vm.edit()
                                }
                            }
                        }
                        if (topic=="Trophy cabinet" && entry.event>=0) {
                            val cup=w.comps[entry.event]
                            if (cup.mvp>=0) Row(verticalAlignment=Alignment.CenterVertically) {
                                Note("Event MVP · ",13)
                                AwardWinner(w,cup.mvp,teamInComp(w,cup,cup.mvp),size=13.sp,weight=null)
                            }
                            cup.skinLine?.let { line ->
                                for (design in line.designs) PlayerLink(w,design.player,label="★ "+design.name)
                            }
                        }
                        if(entry.staff>=0) CardLink(w.staff[entry.staff].name()) { vm.go(Screen.Staff(entry.staff)) }
                        if(topic=="Qualification" || topic=="Yearbook") LinkedText(entry.text) else Instructions(entry.text)
                        if(entry.trend.size>1) SparkTrend(entry.trend)
                        if(entry.fixture>=0) CardLink("Match details") { vm.go(Screen.Match(entry.fixture)) }
                    }
                }
            }
        }
    }
}

/** A year's intake at one academy: who came, what has become of them. */
@Composable private fun AcademyClass(vm: GameVm, w: World, e: CareerBook.Entry, first: Boolean) {
    var open by androidx.compose.runtime.saveable.rememberSaveable(e.label, e.teams.first()) { mutableStateOf(first) }
    FoldCard(open, { open = !open }, "class:${e.teams.first()}", head = {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) { Muted(e.label.substringBefore(" ·"), 12); HGap(6); TeamLink(w, e.teams.first(), color = Ui.accent, weight = FontWeight.SemiBold) }
            Muted(e.text, 11)
        }
        HGap(8)
    }) {
        for (r in e.rows) Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            val p = w.players[r.players.first()]
            PlayerPic(p, 26.dp); HGap(8)
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PlayerLink(w, p.id, color = Ui.text, weight = FontWeight.SemiBold)
                    if (r.teams.first() >= 0) { HGap(6); TeamLink(w, r.teams.first(), short = true, size = 11.sp, color = Ui.muted) }
                }
                Muted(r.text, 11)
            }
            HGap(6)
            Muted(r.label, 11)
        }
    }
}

@Composable private fun SparkTrend(series: List<Double>) {
    val color=Ui.accent
    Canvas(Modifier.fillMaxWidth().height(58.dp).padding(5.dp)) {
        val bottom=series.min()
        val span=(series.max()-bottom).coerceAtLeast(.001)
        fun point(i:Int)=Offset(size.width*i/series.lastIndex, size.height*(1-((series[i]-bottom)/span).toFloat()))
        for(i in series.indices) {
            drawCircle(color,3.dp.toPx(),point(i))
            if(i>0) drawLine(color,point(i-1),point(i),2.dp.toPx())
        }
    }
}
