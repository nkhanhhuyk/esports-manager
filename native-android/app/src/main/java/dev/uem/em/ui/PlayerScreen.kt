package dev.uem.em.ui

import dev.uem.em.model.forPlayer

import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.uem.em.core.Dates
import dev.uem.em.core.formatMoney
import dev.uem.em.data.GameData
import dev.uem.em.mgmt.Economy
import dev.uem.em.mgmt.Extras
import dev.uem.em.mgmt.Legacy
import dev.uem.em.mgmt.Market
import dev.uem.em.model.AttrGroup
import dev.uem.em.model.Attrs
import dev.uem.em.model.Player
import dev.uem.em.model.World
import dev.uem.em.sim.Patch
import dev.uem.em.sim.Ratings
import dev.uem.em.titles.Catalogue
import kotlin.math.roundToInt
import dev.uem.em.titles.TitleDef
import dev.uem.em.model.ofSeason

private val PLAYER_TABS = listOf("Overview", "Attributes", "Proficiencies", "Career", "Statistics", "Contract", "Development", "History", "Awards", "Ratings by year", "Eligibility", "Form")
private val INPUT_LABEL = listOf("Touch", "Mouse & keyboard", "Controller")

internal fun inputOf(t: TitleDef) = if (t.inputMkb) 1 else 0

private fun personality(p: Player, knowledge: Int): String {
    if (knowledge < 40) return "Unknown (scout to reveal)"
    val x = p.pers
    val traits = ArrayList<String>()
    if (x[0] > 70) traits.add("ambitious")
    if (x[1] > 70) traits.add("loyal")
    if (x[2] < 30) traits.add("volatile")
    if (x[3] > 75) traits.add("big ego")
    if (x[4] > 75) traits.add("money-motivated")
    if (x[6] > 72) traits.add("big-game player")
    if (x[6] < 28) traits.add("nervous under pressure")
    if (x[5] > 65) traits.add("controversial")
    return if (traits.isEmpty()) "balanced" else traits.joinToString(", ")
}

/** Real name in the player's naming order. */
/** Someone's own name on their page or in their row: plain, so that "Kim" in it is no link to a player called Kim. */
@Composable
internal fun OwnName(name: String, size: Int) {
    if (name.isNotEmpty()) Text(name, color = Ui.muted, fontSize = size.sp)
}

internal fun realName(p: Player) = if (p.first.isBlank() && p.last.isBlank()) "" else if (GameData.isEastern(p.nat, p.last)) "${p.last} ${p.first}".trim() else "${p.first} ${p.last}".trim()

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlayerScreen(vm: GameVm, w: World, id: Int) {
    val p = w.players[id]
    val t = Catalogue.get(p.titleId)
    var tab by androidx.compose.runtime.saveable.rememberSaveable(id) { androidx.compose.runtime.mutableStateOf(UiDefaults.tab) }
    val honours = remember(id, vm.version, w.season) { Legacy.honours(w, p).let { l -> if (w.covered.isEmpty()) l else l.filter { h -> w.comps.getOrNull(h.compId)?.let { dev.uem.em.mgmt.Spoilers.settled(w, it) } != false } } }
    val lg = Legacy.of(w, p, honours)
    val know = if (w.userOrg >= 0) Extras.knowledge(w, p) else 100
    val own = w.isUserTeam(p.teamId)
    val seasonLines = p.stats.ofSeason(w.season)
    val sgp = seasonLines.sumOf { it.gp }
    // The face editor (tap the picture, or Face): FaceEditorScreen. Only for players without a photo: those with one keep it.
    val faceEditable = FaceArt.editable(p)
    // Somebody without a contract may play for an amateur club or a university.
    val plays = remember(w, id, vm.version) { if (p.teamId >= 0 || p.retired) null else dev.uem.em.mgmt.Amateur.homes(w, p.titleId)[p.id] }
    val editFace = { vm.go(Screen.Face(FaceArt.playerKey(p))) }
    DetailPage(summary = {
        item {
            Passport("Player", Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp).clip(if (arena) Ui.shape else androidx.compose.foundation.shape.RoundedCornerShape(20.dp)).background(if (own) Ui.heroGoldSoft else Ui.heroSoft).arenaLines(Ui.accent).padding(if (arena) 12.dp else 16.dp), portrait = {
                Box(Modifier.clip(androidx.compose.foundation.shape.CircleShape).then(if (faceEditable) Modifier.clickable { editFace() } else Modifier)) { PlayerPic(p, if(arena) 96.dp else 76.dp, round = true) }
            }) {
                // The original nationality before the name; the ones gained later after it, in the order they came.
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val ns = p.nats()
                    if (ns.isNotEmpty()) NationLink(p.titleId, ns[0], "${flag(ns[0])} ", size = 18.sp)
                    if(arena) PlayerLink(w,p.id,size=24.sp,weight=FontWeight.Black,modifier=Modifier.weight(1f,fill=false)) else Text(p.handle, color = Ui.text, fontWeight = FontWeight.Bold, fontSize = 22.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    if (ns.size > 1) { HGap(4); for (n in ns.drop(1)) NationLink(p.titleId, n, flag(n), size = 18.sp) }
                }
                OwnName(realName(p), 13)
                FlowRow(verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center) {
                    TitleTag(t.id)
                    Text("${t.role(p.roles[0]).name}${p.roles.getOrNull(1)?.let { " / " + t.role(it).name } ?: ""}", color = Ui.text, fontSize = 12.sp)
                }
                Gap(2)
                if (p.teamId >= 0) TeamChip(w, p.teamId, vm, 18.dp)
                else if (plays != null) FlowRow { AmateurHome(vm, w, p.titleId, plays, 18.dp); Muted(if (plays.university) "  student, no contract" else "  amateur, no contract", 12) }
                else Muted(if (p.retired) p.path?.chapter?.takeIf { it.isNotEmpty() } ?: "Retired ${p.retiredSeason}" else "Free agent")
                // A retired player who moved into staff work.
                w.staff.firstOrNull { it.playerId == p.id }?.let { s -> Text("Now: ${dev.uem.em.mgmt.Staffing.label(s).lowercase()}${w.teams.getOrNull(s.teamId)?.let { " at ${it.name}" } ?: " (free agent)"} ›", color = Ui.accent, fontSize = 12.sp, modifier = Modifier.clickable { vm.go(Screen.Staff(s.id)) }) }
                // (Each nationality opens its national team.)
                FlowRow {
                    Muted("Age ${Dates.ageAt(p.birth, w.day)} (born ${Dates.format(p.birth)}) · ", 12)
                    p.nats().forEachIndexed { i, n -> if (i > 0) Muted(" / ", 12); NationLink(p.titleId, n, GameData.countries[n]?.name ?: n, Ui.accent, 12.sp) }
                }
                if (p.resCountry.isNotEmpty() && p.resCountry !in p.nats() && p.nats().size < dev.uem.em.model.MAX_NATS && p.resYears in 1 until dev.uem.em.mgmt.Extras.NATURALISE_YEARS)
                    Muted("${p.resYears} of ${dev.uem.em.mgmt.Extras.NATURALISE_YEARS} seasons in ${GameData.countryInText(p.resCountry)} toward naturalisation${if (p.resYears < 3) " (a local player after 3)" else ""}", 11)
                if (p.nats().size > 1) Muted("May play for any of ${p.nats().size} national teams (no cap-tying)", 11)
                val notes = buildList {
                    if (p.injuryUntil > w.day) add("Injured (${p.injury}) until ${Dates.format(p.injuryUntil)}")
                    if (p.loanFrom >= 0) add("On loan from ${w.teams[p.loanFrom].name} until 31 December ${p.loanUntil}")
                    if (p.preContractTeam >= 0) add("Pre-contract: joins ${w.teams[p.preContractTeam].name} on 1 January ${w.season + 1}")
                    if (p.listed) add("Transfer listed")
                    if (p.unhappy > 60) add("Unhappy at the club")
                }
                for (n in notes) Text(n, color = Ui.gold, fontSize = 12.sp)
            }
            var editing by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
            FlowRow(Modifier.padding(horizontal = 12.dp)) {
                if (w.userOrg >= 0 && !own) Pill("Scout") { Extras.scout(w, p.id); vm.toast = "${p.handle} added to scouting focus."; vm.edit() }
                Pill(if (p.id in w.shortlist) "★ Shortlisted" else "☆ Shortlist", if (p.id in w.shortlist) Ui.gold else Ui.card2, if (p.id in w.shortlist) Color.Black else Ui.text) {
                    if (p.id in w.shortlist) w.shortlist.remove(p.id) else w.shortlist.add(p.id); vm.edit()
                }
                Pill("Edit") { editing = true }
                if (faceEditable) Pill("Face") { editFace() }
                if (p.teamId >= 0) Pill("Team page") { vm.go(Screen.Team(p.teamId)) }
            }
            if (editing) EditPlayerDialog(vm, w, p) { editing = false }
            Row(Modifier.padding(horizontal = 12.dp)) { Column(Modifier.weight(1f)) { ScoutLine(vm, w, p) } }
        }
        item {
            Tiles(listOf(
                Tile("Current ability", dev.uem.em.sim.Scale.text(p.ca, 1), OvrStyle.band(p.ca), OvrStyle.color(p.ca)),
                Tile("Potential (scouted)", if (w.userOrg >= 0) Extras.potentialText(w, p) else dev.uem.em.sim.Scale.text(p.pa), "knowledge $know%"),
                Tile("Market value", formatMoney(Economy.marketValue(w, p))),
                Tile("Salary", if (p.teamId >= 0) formatMoney(p.salary) else if (plays != null) "None" else "Free agent", if (p.teamId >= 0) "until 31 Dec ${p.contractEnd}" else if (plays != null) "free to sign" else null),
                Tile("Form / Morale", "%s / %.0f".format(dev.uem.em.core.plusMinus(p.form), p.morale), "fatigue %.0f".format(p.fatigue)),
                Tile("${w.season} season", if (sgp > 0) "%.2f".format(seasonLines.sumOf { it.ratingSum } / sgp) else "—", "${count(sgp, "game")}, ${count(seasonLines.sumOf { it.mvps }, "MVP")}"),
                Tile("Legacy", "%.0f".format(lg.total), count(honours.size, "honour")),
                Tile("Career", count(p.stats.sumOf { it.gp }, "game"), "${count(p.stats.map { it.season }.distinct().size, "season")} · ${count(p.stats.sumOf { it.mvps }, "MVP")}"),
                Tile("Trophies", "${honours.count { it.trophy }}", honours.firstOrNull { it.trophy }?.let { "last: ${it.year}" } ?: "none yet"),
            ))
        }
    }) {
        item { Tabs(PLAYER_TABS, tab) { tab = it } }
        item {
            when (tab) {
                0 -> {
                    if (p.visaUntil > w.day) Card { Text("Waiting for a work visa: can play for the club from ${dev.uem.em.core.Dates.format(p.visaUntil)} (national team matches do not need it)", color = Ui.gold, fontSize = 12.sp) }
                    if (arena) ScoutingChart(p, t.isMoba) { tab = PLAYER_TABS.indexOf("Attributes") }
                    PlayerOverview(vm, w, p, t, know); LineupFitCard(w, p); AmbitionsCard(w, p, know); PlayerDevelopmentCard(vm, w, p); SoloQueueCard(vm, w, p); CircuitEvidenceCard(w, p)
                }
                1 -> { SpecialitiesCard(w, p, t); PlayerAttributes(p, t) }
                2 -> PlayerProficiency(w, p, t)
                3 -> PlayerCareer(vm, w, p)
                4 -> PlayerStatistics(vm, w, p)
                5 -> PlayerContract(vm, w, p, own)
                6 -> PlayerDevelopment(w, p, know)
                7 -> PlayerHistory(vm, w, p)
                8 -> PlayerAwards(vm, w, p, honours, lg)
                9 -> PlayerYearly(vm, w, p, know)
                11 -> SeasonFormCard(vm, w, p)
                else -> PlayerEligibility(w, p)
            }
            Gap(16)
        }
    }
}

@Composable
private fun PlayerOverview(vm: GameVm, w: World, p: Player, t: TitleDef, know: Int) {
    val labels=report(vm,w,"reputation-${p.id}") { dev.uem.em.mgmt.Reputation.labels(w,p) }
    Card("Profile") {
        if (!labels.isNullOrEmpty()) KV("Reputation",labels.joinToString("\n"))
        KV("Position", t.role(p.roles[0]).name + (p.roles.getOrNull(1)?.let { " (also ${t.role(it).name})" } ?: ""))
        KV("Preferred input", INPUT_LABEL[p.input.indices.maxByOrNull { p.input[it] } ?: 0])
        KV("Fame") { Rating(p.rep) }
        KV("Personality", personality(p, know))
        KV("Development profile", if (know >= 70) "${p.dev.trajectory} developer" else "Scout further to assess")
        KV("Morale") { Rating(p.morale) }
        KV("Form", dev.uem.em.core.plusMinus(p.form), if (p.form >= 0) Ui.win else Ui.loss)
        KV("Fatigue", "%.0f".format(p.fatigue), if (p.fatigue > 60) Ui.loss else Ui.text)
        KV("Unhappiness", "%.0f".format(p.unhappy), if (p.unhappy > 50) Ui.loss else Ui.text)
        KV("Transfer listed", if (p.listed) "Yes" else "No")
        if (p.teamId >= 0 && p.joinedDay > 0) KV("At the club since", remember(p.id, p.career.size, p.teamId) { realSince(w, p) } ?: Dates.format(p.joinedDay))
    }
    ProvenanceCard(w, p)
    PlayerActions(vm, w, p)
    Card("Derived summaries") {
        for ((label, v) in Attrs.summaries(p.attrs).filter { (k, _) -> if (t.isMoba) k != "Shooter" else k != "MOBA" }) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 3.dp)) {
                Text(label, color = Ui.muted, fontSize = 12.sp, modifier = Modifier.width(92.dp))
                Bar(dev.uem.em.sim.Scale.show(v), color = OvrStyle.color(v), modifier = Modifier.weight(1f))
                Column(Modifier.width(40.dp), horizontalAlignment = Alignment.End) { Ovr(v) }
            }
        }
    }
    val comps = w.comps.filter { it.season == w.season && (it.pstats[p.id]?.gp ?: 0) > 0 }.sortedBy { it.startDay }
    if (comps.isNotEmpty()) Card("This season") {
        val k = t.statIndex["k"] ?: 0
        val d = t.statIndex["d"] ?: 1
        val a = t.statIndex["a"] ?: 2
        Table(listOf(Col("Competition", 140.dp, false), Col("GP", 34.dp), Col("W-L", 48.dp), Col("Rating", 50.dp), Col("KDA", 44.dp), Col("MVP", 36.dp)), comps.size, onRow = { vm.go(Screen.Comp(comps[it].id)) }) { r, c ->
            val s = comps[r].pstats[p.id]!!
            when (c) {
                0 -> Text(comps[r].short, color = Ui.text, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                1 -> Num("${s.gp}")
                2 -> Num("${s.w}-${s.gp - s.w}")
                3 -> Num("%.2f".format(s.r / maxOf(1, s.gp)), bold = true)
                4 -> Num("%.2f".format((s.v[k] + s.v[a]) / maxOf(1.0, s.v[d])))
                else -> Num("${s.m}")
            }
        }
    }
}

/**
 * The player's composite skills in their main position and their specialities against players of the same position
 * (the owner, 22 Dec 2026: "add their specialities under the attributes tab of the player page").
 */
@Composable
private fun SpecialitiesCard(w: World, p: Player, t: TitleDef) {
    val roleId = p.roles.firstOrNull() ?: return
    val skills = dev.uem.em.sim.Composites.skills(t)
    // (Read anew each time: they follow the comfort picks and the familiarity with the game too, which a match changes without touching an attribute.)
    val mine = dev.uem.em.sim.Composites.of(p, t, roleId)
    val peers = androidx.compose.runtime.remember(t.id, roleId, w.day) { dev.uem.em.sim.Composites.peers(w, t, roleId) }
    val (strong, weak) = dev.uem.em.sim.Composites.specialities(mine, peers, t)
    Card("Specialities", right = { Muted("as ${t.role(roleId).name}", 11) }) {
        Text(if (strong.isEmpty()) "No clear speciality: an all-rounder for the position" else strong.joinToString(" · "), color = if (strong.isEmpty()) Ui.muted else Ui.gold, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        if (weak.isNotEmpty()) Muted("Weaker at: " + weak.joinToString(" · "), 11)
        Gap(4)
        for (r in skills.indices) Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(skills[r].name, color = if (skills[r].name in strong) Ui.gold else Ui.text, fontSize = 12.sp, fontWeight = if (skills[r].name in strong) FontWeight.SemiBold else null)
                Instructions(skills[r].what, 10)
            }
            HGap(8)
            Muted("position avg. " + if (peers[r] > 0) dev.uem.em.sim.Scale.text(peers[r]) else "–", 10)
            Box(Modifier.width(38.dp), contentAlignment = Alignment.CenterEnd) { Ovr(mine[r], size = 14) }
        }
        Note("Composite skills mix the attributes into what the matches are played with (the engines read these phases, not the overall rating), so a lineup whose skills complement each other can beat one of higher overall ratings.", 10)
    }
}

@Composable
private fun PlayerAttributes(p: Player, t: TitleDef) {
    var adjusted by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    val ip = Ratings.inputProf(p, t)
    fun rel(i: Int): Double {
        val a = Attrs.ALL[i]
        if (a.group != AttrGroup.MOBA && a.group != AttrGroup.Shooter) return 1.0
        return t.specRelevance[a.key] ?: if (t.isMoba == (a.group == AttrGroup.MOBA)) 1.0 else 0.0
    }
    Column(Modifier.padding(horizontal = 12.dp)) {
        Text((if (adjusted) "☑ " else "☐ ") + "Show input-adjusted values for ${t.short} (${INPUT_LABEL[inputOf(t)]} proficiency ${dev.uem.em.sim.Scale.text(ip)})", color = Ui.text, fontSize = 13.sp, modifier = Modifier.clickable { adjusted = !adjusted }.padding(vertical = 6.dp))
        Muted("Faded specialist attributes have little or no relevance in ${t.short}.", 11)
    }
    Tiles(Attrs.summaries(p.attrs).map { (k, v) -> Tile(k, dev.uem.em.sim.Scale.text(v), OvrStyle.band(v), OvrStyle.color(v)) })
    val groups = AttrGroup.entries.toList()
    for (pair in groups.chunked(2)) Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp)) {
        for (g in pair) Column(Modifier.weight(1f).padding(4.dp).background(Ui.card, RoundedCornerShape(10.dp)).padding(8.dp)) {
            Text(g.name, color = Ui.text, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Gap(4)
            for (i in Attrs.group(g)) {
                val v = if (adjusted) Attrs.effective(p.attrs, i, ip) else p.attrs[i]
                Row(Modifier.fillMaxWidth().alpha(if (rel(i) < 0.3) 0.4f else 1f).padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(Attrs.ALL[i].name, color = Ui.muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Ovr(v, size = 12)
                }
            }
        }
        if (pair.size == 1) Column(Modifier.weight(1f)) {}
    }
}

@Composable
private fun PlayerProficiency(w: World, p: Player, t: TitleDef) {
    Card("Input proficiencies (separate from attributes)") {
        for (i in 0..2) KV(INPUT_LABEL[i] + if (inputOf(t) == i) "  · required by ${t.short}" else "") { Ovr(p.input[i]) }
        Gap(4)
        Note("Full proficiency with the game's input lets the mechanics count in full; without any, two thirds of them. Mental attributes are not affected.", 11)
    }
    Card("Title familiarity") {
        if (p.profTitle.isEmpty()) Muted("—")
        for ((tid, v) in p.profTitle.entries.sortedByDescending { it.value }) KV(Catalogue.get(tid).name) { Rating(v) }
    }
    Card("Role proficiency & effectiveness (${t.short})") {
        Table(listOf(Col("Role", 110.dp, false), Col("Class", 120.dp, false), Col("Prof.", 46.dp), Col("E", 46.dp)), t.roles.size, highlight = { t.roles[it].id == p.roles[0] }) { r, c ->
            val role = t.roles[r]
            when (c) {
                0 -> Text(role.name, color = Ui.text, fontSize = 13.sp, maxLines = 1)
                1 -> Text(role.fclass.joinToString(", "), color = Ui.muted, fontSize = 11.sp, lineHeight = 14.sp, maxLines = 2)
                2 -> Rating(p.profRole["${t.id}:${role.id}"] ?: 0.0)
                else -> Ovr(Ratings.effectiveness(p, t, role), 1)
            }
        }
        Muted("E = 0.4 core + 0.3 specialist + 0.15 title + 0.1 role + 0.05 ${t.charLabel.lowercase()} / weapon proficiency.", 11)
    }
    if (t.characters.isNotEmpty()) {
        val patch = Patch.of(w, t)
        val chars = p.profChar.entries.sortedByDescending { it.value }.take(20)
        Card("${t.charLabel} proficiency") {
            if (t.id=="valorant") {
                val id=dev.uem.em.sim.MatchCalls.signature(p.profChar)
                NoNames { KV("Agent specialist",id?.let { t.charIndex[it]?.name } ?: "Highest mastery needs 85") }
                Note("Playing the agent assigned for the map gives 50% extra mastery growth.")
            }
            if (t.id=="lol") {
                val signature=dev.uem.em.sim.MatchCalls.signature(p.profChar)
                NoNames { KV("Signature pick",signature?.let { t.charIndex[it]?.name } ?: "Highest mastery needs 85") }
                Note("Match experience, practice and solo queue build mastery. Prioritise signatures in match calls.")
            }
            if (chars.isEmpty()) Note("No comfort picks yet.")
            for ((cid, v) in chars) {
                val c = t.charIndex[cid]
                val meta = patch.charMeta[cid] ?: 0.0
                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    CharPic(cid, c?.name ?: cid, 28.dp, round = true)
                    HGap(8)
                    Column(Modifier.weight(1f)) {
                        Text(c?.name ?: cid, color = Ui.text, fontSize = 13.sp)
                        Instructions(c?.cls ?: "", 10)
                    }
                    Text("meta ${dev.uem.em.core.plusMinus(meta)}", color = if (meta >= 0) Ui.win else Ui.loss, fontSize = 11.sp, modifier = Modifier.width(70.dp))
                    Column(Modifier.width(32.dp), horizontalAlignment = Alignment.End) { Rating(v) }
                }
            }
        }
    }
    if (t.id=="cs2") Card("Utility impact") {
        val totals=p.utilityTotals
        if (totals.isEmpty()) Note("No tracked full games yet.")
        else {
            KV("Opponents flashed",totals[0].toString())
            KV("Flash assists",totals[1].toString())
            KV("HE and fire damage","%.1f".format(totals[2]/10.0))
            KV("Damage per utility use",if (totals[3]>0) "%.2f".format(totals[2]/10.0/totals[3]) else "—")
            Note("Full games since tracking began. Flash assists count teammate kills during the blind.")
        }
    }
    if (t.id=="mlbb") Card("Retribution contests") {
        val stats=p.riverDuels
        if (stats.isEmpty()) Note("No contested Retribution attempts recorded yet.")
        else for (i in listOf(0,3)) KV(if (i==0) "Turtle" else "Lord",
            "${stats[i+1]}/${stats[i]} won · ${count(stats[i+2], "steal")}")
        Note("Full simulations since tracking began. Counts challengers and defenders in range.")
    }
    if (p.profWeapon.isNotEmpty()) Card("Weapons & equipment") {
        for ((k, v) in p.profWeapon.entries.sortedByDescending { it.value }) KV(k) { Rating(v) }
    }
    if (p.profMap.isNotEmpty()) Card("Maps & modes") {
        for ((k, v) in p.profMap.entries.sortedByDescending { it.value }) KV(t.mapName(k)) { Rating(v) }
    }
    Card("Cross-title projection (if switched today)") {
        val rows = w.titles.filter { it != t.id }.map { x ->
            val tx = Catalogue.get(x)
            val sim = Legacy.similarity(t.id, x)
            val famT = p.profTitle[x] ?: ((p.profTitle[t.id] ?: 0.0) * sim)
            val roleProf = (p.profRole["${t.id}:${p.roles[0]}"] ?: 0.0) * sim
            val charP = Ratings.charProf(p, t, t.role(p.roles[0])) * sim * 0.8
            val best = tx.roles.maxByOrNull { r -> Ratings.base(p, tx, r).let { b -> Ratings.WC * b.c + Ratings.WS * b.s } }!!
            val b = Ratings.base(p, tx, best)
            Triple(tx, sim, Ratings.WC * b.c + Ratings.WS * b.s + Ratings.WT * famT + Ratings.WR * roleProf + Ratings.WP * charP) to best.name
        }.sortedByDescending { it.first.third }
        for ((r, role) in rows) Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            TitleTag(r.first.id)
            Column(Modifier.weight(1f).padding(start = 4.dp)) {
                Text(role, color = Ui.text, fontSize = 12.sp)
                Muted("${kotlin.math.round(r.second * 100).toInt()}% similar · ${Legacy.similarityLabel(r.second)}", 10)
            }
            Muted("E ", 11); Ovr(r.third, 1)
        }
        Gap(4)
        Muted("Projection keeps all permanent attributes; title, role and ${t.charLabel.lowercase()} familiarity transfer by title similarity and must be rebuilt through training and play.", 11)
    }
}

@Composable
private fun PlayerCareer(vm: GameVm, w: World, p: Player) {
    PlayerChapters(w,p)
    if (p.followers>0) Card("Streaming") {
        KV("Followers","%,d".format(p.followers))
        val org=w.orgs.getOrNull(w.userOrg)
        if (p.retired && p.followers>=1000 && org!=null && dev.uem.em.mgmt.Roles.can(w,"finance")) {
            if (org.creators.any { it.playerId==p.id }) Note("Creating content for your organisation.")
            else Pill("Hire for content · ${dev.uem.em.core.formatMoney(dev.uem.em.mgmt.Streamers.fee(p))}/month") {
                if (!dev.uem.em.mgmt.Streamers.sign(w,org,p)) vm.toast="Check the creator limit, existing deals and retirement plans."
                vm.edit()
            }
        }
    }
    MilestoneCard(vm, w, p)
    var reviews by androidx.compose.runtime.saveable.rememberSaveable(p.id) { androidx.compose.runtime.mutableStateOf(false) }
    Card("Transfer reviews") {
        Pill(if(reviews) "Close reviews" else "Review deals") { reviews=!reviews }
        if(reviews) {
            val deals=report(vm,w,p.id) { dev.uem.em.mgmt.dealReview(w,p) }
            Instructions("Retained appearances, average rating and estimated wages plus signing fees, through departure or 24 months. Missing wages show —.")
            if(deals==null) Instructions("Reading contracts…")
            else if(deals.isEmpty()) Instructions("No recorded permanent moves.")
            else for(deal in deals) {
                Gap(8)
                Instructions(deal.label)
                for(id in deal.teams) if(id>=0) TeamLink(w,id,color=Ui.accent)
                Instructions(deal.text)
            }
        }
    }
    var chapters by androidx.compose.runtime.saveable.rememberSaveable(p.id) { androidx.compose.runtime.mutableStateOf(false) }
    Card("Career documentary") {
        Pill(if(chapters) "Close story" else "Read the story") { chapters=!chapters }
        if(chapters) {
            val story=report(vm,w,p.id) { dev.uem.em.mgmt.ManagerHistory.story(w,p) }
            if(story==null) Instructions("Reading the career…")
            else if(story.isEmpty()) Instructions("Waiting for their first recorded season.")
            else for(row in story) {
                Gap(8)
                Instructions(row.label)
                for(id in row.teams) if(id>=0) TeamLink(w,id,color=Ui.accent)
                if(row.event>=0) CompLink(w,row.event,color=Ui.gold)
                if(row.staff>=0) CardLink(w.staff[row.staff].name()) { vm.go(Screen.Staff(row.staff)) }
                if(row.text.isNotEmpty()) Instructions(row.text)
            }
        }
    }
    // Their face season by season (a drawn face only: a photo stays a photo).
    PlayerYearsCard(vm, w, p)
    // Before the save: the real career (team spells with months and positions where the wikis record them).
    val before = remember(p.id) { if (p.real) dev.uem.em.mgmt.Careers.of(dev.uem.em.mgmt.GameChanges.home(p), p.handle) else emptyList() }
    if (before.isNotEmpty()) Card("Career before the save") {
        CareerSpells(vm, w, p.titleId, before)
    }
    // A long career: one season at a time (or all of it). The moves, and every team played for without a move (a day's
    // stand-in for a club, an academy or an amateur side), so each team of the Clubs table is on the timeline.
    val rows = remember(p.id, w.day, p.career.size, p.stats.size) { dev.uem.em.mgmt.CareerRows.of(w, p) }
    val fees = report(vm, w, p.id) {
        // Reverse first so the earliest matching row wins, as it did in the timeline.
        w.transfers.forPlayer(p.id).asReversed().associate { (it.day to it.toTeam) to it.fee }
    }
    val seasons = listOf(0) + rows.map { it.season }.distinct().sortedDescending()
    var si by androidx.compose.runtime.saveable.rememberSaveable(p.id) { androidx.compose.runtime.mutableStateOf(0) }
    Card(if (before.isNotEmpty()) "Moves in the save" else "Career timeline", right = { if (seasons.size > 2) Select("", seasons.map { if (it == 0) "All seasons" else "$it" }, si) { si = it } }) {
        if (rows.isEmpty()) Note("No moves recorded.")
        for (e in rows.reversed().filter { si == 0 || it.season == seasons[si.coerceIn(0, seasons.size - 1)] }) {
            val fee = if (e.games > 0) 0.0 else fees?.get(e.day to e.teamId) ?: 0.0
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(Dates.format(e.day), color = Ui.text, fontSize = 12.sp, maxLines = 1, softWrap = false, modifier = Modifier.width(88.dp))
                e.teamId.takeIf { it >= 0 }?.let { TitleTag(w.teams[it].titleId) }
                Tag(e.type)
                Column(Modifier.weight(1f)) { if (e.teamId >= 0) TeamChip(w, e.teamId, vm, 16.dp) else Muted("—") }
                if (fee > 0) Text(formatMoney(fee), color = Ui.gold, fontSize = 12.sp)
                if (e.games > 0) Text("${e.games} game${if (e.games == 1) "" else "s"}", color = Ui.muted, fontSize = 12.sp, maxLines = 1, softWrap = false)
            }
        }
        if (rows.any { it.games > 0 }) Note("Stand-in: games that season for a team the player never joined (filling a seat for the day while unsigned, or short of players there).", 11)
    }
    val teams = p.stats.groupBy { it.teamId }
    if (teams.isNotEmpty()) Card("Clubs") {
        Table(listOf(Col("Team", 150.dp, false), Col("Seasons", 92.dp), Col("GP", 44.dp), Col("W-L", 64.dp), Col("Rating", 62.dp)), teams.size) { r, c ->
            val (tid, lines) = teams.entries.toList()[r]
            when (c) {
                0 -> if (tid >= 0) TeamChip(w, tid, vm, 16.dp) else Muted("—")
                1 -> Num(lines.map { it.season }.distinct().sorted().let { if (it.size == 1) "${it[0]}" else "${it.first()}–${it.last()}" })
                2 -> Num("${lines.sumOf { it.gp }}")
                3 -> Num("${lines.sumOf { it.w }}-${lines.sumOf { it.l }}")
                else -> Num("%.2f".format(lines.sumOf { it.ratingSum } / maxOf(1, lines.sumOf { it.gp })), bold = true)
            }
        }
    }
}

@Composable
private fun PlayerStatistics(vm: GameVm, w: World, p: Player) {
    val all = w.comps.filter { (it.pstats[p.id]?.gp ?: 0) > 0 }.sortedWith(compareByDescending<dev.uem.em.model.Competition> { it.season }.thenBy { it.startDay })
    if (all.isNotEmpty()) {
        val seasons = all.map { it.season }.distinct()
        var si by androidx.compose.runtime.saveable.rememberSaveable(p.id) { androidx.compose.runtime.mutableStateOf(0) }
        var gi by androidx.compose.runtime.saveable.rememberSaveable(p.id) { androidx.compose.runtime.mutableStateOf(0) }
        val rows = all.filter { it.season == seasons[si.coerceIn(0, seasons.size - 1)] }
        val tt = Catalogue.get(rows.firstOrNull()?.titleId ?: p.titleId)
        val gs = groups(tt)
        val cols = gs[gi.coerceIn(0, gs.size - 1)].second
        val idx: (String) -> Int = { tt.statIndex[it] ?: -1 }
        Card("By competition") {
            Row { Select("Season", seasons.map { "$it" }, si) { si = it }; Select("Stats", gs.map { it.first }, gi) { gi = it } }
            Table(listOf(Col("Competition", 130.dp, false), Col("Team", 48.dp, false)) + cols.map { Col(it.title, 56.dp) }, rows.size, onRow = { vm.go(Screen.Comp(rows[it].id)) }) { r, c ->
                val s = rows[r].pstats[p.id]!!
                when (c) {
                    0 -> Text(rows[r].short, color = Ui.text, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    1 -> if (s.teamId in w.teams.indices) TeamLink(w, s.teamId, short = true, color = Ui.muted, size = 12.sp) else Muted("—", 12)
                    else -> { val col = cols[c - 2]; Num(col.v(s.gp, s.w, s.r, s.m, s.v, idx)?.let { col.fmt(it) } ?: "—") }
                }
            }
        }
    }
    val titles = p.stats.map { it.titleId }.distinct()
    for (tid in titles) {
        val tt = Catalogue.get(tid)
        val lines = p.stats.filter { it.titleId == tid }.sortedBy { it.season }
        val gp = lines.sumOf { it.gp }
        val tot = DoubleArray(tt.stats.size).also { a -> for (l in lines) for (i in a.indices) a[i] += l.s.getOrElse(i) { 0.0 } }
        fun kda(s: DoubleArray) = (s.getOrElse(tt.statIndex["k"] ?: 0) { 0.0 } + s.getOrElse(tt.statIndex["a"] ?: 2) { 0.0 }) / maxOf(1.0, s.getOrElse(tt.statIndex["d"] ?: 1) { 0.0 })
        Card("${tt.name} by season") {
            Note("Achievements stay with the title they were earned in.", 11)
            val cols = listOf(Col("Season", 52.dp, false), Col("Team", 48.dp, false), Col("GP", 34.dp), Col("W-L", 52.dp), Col("Rating", 48.dp), Col("KDA", 44.dp)) + tt.stats.map { Col(it.label + "/g", 58.dp) } + Col("MVP", 38.dp)
            Table(cols, lines.size + 1, highlight = { it == lines.size }) { r, c ->
                val total = r == lines.size
                val l = lines.getOrNull(r)
                val g = if (total) gp else l!!.gp
                val s = if (total) tot else l!!.s
                when {
                    c == 0 -> Num(if (total) "Career" else "${l!!.season}", bold = total)
                    c == 1 -> if (total) Muted("") else if (l!!.teamId in w.teams.indices) TeamLink(w, l.teamId, short = true, color = Ui.muted, size = 12.sp) else Muted("—", 12)
                    c == 2 -> Num("$g", bold = total)
                    c == 3 -> Num(if (total) "${lines.sumOf { it.w }}-${lines.sumOf { it.l }}" else "${l!!.w}-${l.l}", bold = total)
                    c == 4 -> Num("%.2f".format((if (total) lines.sumOf { it.ratingSum } else l!!.ratingSum) / maxOf(1, g)), bold = true)
                    c == 5 -> Num("%.2f".format(kda(s)), bold = total)
                    c < cols.size - 1 -> Num("%.1f".format(s.getOrElse(c - 6) { 0.0 } / maxOf(1, g)), bold = total)
                    else -> Num("${if (total) lines.sumOf { it.mvps } else l!!.mvps}", bold = total)
                }
            }
        }
        StatsByTeam(vm, w, tt, lines)
    }
    if (titles.isEmpty() && all.isEmpty()) Card { Note("No competitive games played yet.") }
}

/**
 * A game's statistics by team: every season with each team added up (club, academy, all-star and national squads
 * each on their own line, in the order they were first played for), per game or as totals, then the career.
 * Rating and KDA are always averages over the games; games, wins and MVPs always totals.
 */
@Composable
internal fun StatsByTeam(vm: GameVm, w: World, tt: dev.uem.em.titles.TitleDef, lines: List<dev.uem.em.model.SeasonLine>) {
    var perGame by androidx.compose.runtime.saveable.rememberSaveable(tt.id) { androidx.compose.runtime.mutableStateOf(0) }
    val groups = remember(lines) { lines.groupBy { it.teamId }.entries.sortedBy { e -> e.value.minOf { it.season } }.map { it.key to it.value } }
    if (groups.isEmpty()) return
    fun sum(ls: List<dev.uem.em.model.SeasonLine>) = DoubleArray(tt.stats.size).also { a -> for (l in ls) for (i in a.indices) a[i] += l.s.getOrElse(i) { 0.0 } }
    fun kda(s: DoubleArray) = (s.getOrElse(tt.statIndex["k"] ?: 0) { 0.0 } + s.getOrElse(tt.statIndex["a"] ?: 2) { 0.0 }) / maxOf(1.0, s.getOrElse(tt.statIndex["d"] ?: 1) { 0.0 })
    fun big(v: Double) = when { v >= 1_000_000 -> "%.2fM".format(v / 1_000_000); v >= 10_000 -> "%.1fk".format(v / 1000); else -> "%.0f".format(v) }
    fun span(ls: List<dev.uem.em.model.SeasonLine>): String {
        val ss = ls.map { it.season }.distinct().sorted()
        return if (ss.size == 1) "${ss[0]}" else "${ss.first()}–${ss.last() % 100}".let { "$it (${ss.size})" }
    }
    Card("${tt.name} by team", right = { Select("", listOf("Per game", "Totals"), perGame) { perGame = it } }) {
        Note(if (perGame == 0) "Each team's seasons added up: statistics per game." else "Each team's seasons added up: statistics as totals.", 11)
        val cols = listOf(Col("Team", 48.dp, false), Col("Seasons", 70.dp, false), Col("GP", 34.dp), Col("W-L", 56.dp), Col("Win%", 42.dp), Col("Rating", 48.dp), Col("KDA", 44.dp)) +
            tt.stats.map { Col(if (perGame == 0) it.label + "/g" else it.label, 58.dp) } + Col("MVP", 38.dp)
        val rows = groups.size + 1
        Table(cols, rows, highlight = { it == groups.size }) { r, c ->
            val total = r == groups.size
            val ls = if (total) lines else groups[r].second
            val g = ls.sumOf { it.gp }
            val wins = ls.sumOf { it.w }; val losses = ls.sumOf { it.l }
            val s = sum(ls)
            when {
                c == 0 -> if (total) Num("Career", bold = true) else Text(w.teams.getOrNull(groups[r].first)?.short ?: "—", color = Ui.accent, fontSize = 12.sp, maxLines = 1, softWrap = false,
                    modifier = Modifier.clickable { if (groups[r].first >= 0) vm.go(Screen.Team(groups[r].first)) })
                c == 1 -> Muted(span(ls), 11)
                c == 2 -> Num("$g", bold = total)
                c == 3 -> Num("$wins-$losses", bold = total)
                c == 4 -> Num(if (wins + losses > 0) "${(100.0 * wins / (wins + losses)).roundToInt()}" else "—", bold = total)
                c == 5 -> Num("%.2f".format(ls.sumOf { it.ratingSum } / maxOf(1, g)), bold = true)
                c == 6 -> Num("%.2f".format(kda(s)), bold = total)
                c < cols.size - 1 -> { val v = s.getOrElse(c - 7) { 0.0 }; Num(if (perGame == 0) "%.1f".format(v / maxOf(1, g)) else big(v), bold = total) }
                else -> Num("${ls.sumOf { it.mvps }}", bold = total)
            }
        }
    }
}

@Composable
private fun PlayerContract(vm: GameVm, w: World, p: Player, own: Boolean) {
    Card("Current contract") {
        val plays = remember(w, p.id, vm.version) { if (p.teamId >= 0 || p.retired) null else dev.uem.em.mgmt.Amateur.homes(w, p.titleId)[p.id] }
        if (plays != null) {
            KV("Plays for") { AmateurHome(vm, w, p.titleId, plays, 16.dp) }
            Muted("No contract: clubs can sign ${p.handle} without a fee while their transfer window is open.")
        } else if (p.teamId < 0) Muted("Free agent.") else {
            KV("Club") { TeamChip(w, p.teamId, vm, 16.dp) }
            KV("Salary", formatMoney(p.salary) + " / season")
            KV("Expires", "31 December ${p.contractEnd}")
            KV("Seasons left", (p.contractEnd - w.season).let { if (it <= 0) "this season only" else "$it after this one" })
            KV("Market value", formatMoney(Economy.marketValue(w, p)))
            KV("Expected salary (market)", formatMoney(Economy.expectedSalary(p, p.titleId, w.teams[p.teamId].region)))
            if (own) KV("Release cost", formatMoney(Market.releaseCost(w, p)), Ui.loss)
            // Clauses (mgmt.Clauses): any club may pay the release clause in a window; the bonus is paid per trophy or award.
            KV("Release clause", if (p.buyout > 0) formatMoney(p.buyout) else "none", if (p.buyout > 0) Ui.gold else Ui.muted)
            if (p.perfBonus > 0) KV("Performance bonus", formatMoney(p.perfBonus) + " per trophy or award")
            if (p.loanFrom >= 0) KV("On loan from") { TeamChip(w, p.loanFrom, vm, 16.dp) }
            if (p.loanFrom >= 0) KV("Loan ends", "31 December ${p.loanUntil}")
            if (p.preContractTeam >= 0) { KV("Pre-contract") { TeamChip(w, p.preContractTeam, vm, 16.dp) }; KV("From 1 January ${w.season + 1}", formatMoney(p.preContractSalary) + (p.preTerms?.let { ", until 31 December ${w.season + it.years}" } ?: "")) }
            KV("Transfer listed", if (p.listed) "Yes" else "No")
            // (The buyer's window counts: your club's in this game, or this club's for its own business.)
            KV("Transfer window", Market.windowLabel(w, w.orgs.getOrNull(w.userOrg)?.teams?.map { w.teams[it] }?.firstOrNull { it.active && it.titleId == p.titleId } ?: w.teams[p.teamId]))
        }
    }
    PlayerActions(vm, w, p)
    ContractsByYear(vm, w, p)
}

/** Each season's contract (a dropdown of years, like a salary history), then every contract signed in the save. */
@Composable
private fun ContractsByYear(vm: GameVm, w: World, p: Player) {
    val seasons = remember(p.id, p.contracts.size, p.contractEnd) { dev.uem.em.mgmt.Contracts.seasons(w, p) }
    var si by androidx.compose.runtime.saveable.rememberSaveable(p.id) { androidx.compose.runtime.mutableStateOf(seasons.indexOf(w.season).coerceAtLeast(0)) }
    val season = seasons.getOrElse(si) { w.season }
    Card("Contract by season", right = { Select("", seasons.map { if (it > w.season) "$it (signed ahead)" else "$it" }, si.coerceIn(0, seasons.lastIndex.coerceAtLeast(0))) { si = it } }) {
        val shown = dev.uem.em.mgmt.Contracts.inSeason(w, p, season)
        if (shown.isEmpty()) Muted(if (season > w.season) "No contract for $season yet." else "No contract in $season (free agent, or before contracts were recorded in this save).")
        for ((i, s) in shown.withIndex()) {
            if (i > 0) Gap(6)
            val r = s.rec
            KV("Club") { if (r.teamId >= 0) TeamChip(w, r.teamId, vm, 16.dp) else Muted("—") }
            KV("Salary in $season", formatMoney(r.salary) + " / season")
            KV("Contract", if (s.fromStart) "held when the save began" else r.type)
            if (!s.fromStart) KV("Signed", Dates.format(r.day))
            KV("Runs until", "end of ${r.until}")
            KV("Year", "${(season - r.season + 1).coerceAtLeast(1)} of ${(r.until - r.season + 1).coerceAtLeast(1)}")
            if (r.signing > 0) KV("Signing bonus", formatMoney(r.signing))
            if (r.perf > 0) KV("Performance bonus", formatMoney(r.perf) + " per trophy or award")
            if (r.buyout > 0) KV("Release clause", formatMoney(r.buyout))
            s.endedDay?.let { if (it > r.day) KV("Ended", Dates.format(it), Ui.muted) }
        }
    }
    val recs = p.contracts.asReversed()
    if (recs.isNotEmpty()) Card("Contract history") {
        for (r in recs) Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(Dates.format(r.day), color = Ui.text, fontSize = 12.sp, maxLines = 1, softWrap = false, modifier = Modifier.width(88.dp))
            Column(Modifier.weight(1f)) {
                if (r.teamId >= 0) TeamChip(w, r.teamId, vm, 14.dp) else Muted("—")
                Muted(if (r.type in dev.uem.em.mgmt.Contracts.ENDS) r.type else "${r.type} · until ${r.until}" + (if (r.buyout > 0) " · clause ${formatMoney(r.buyout)}" else "") + (if (r.perf > 0) " · bonus ${formatMoney(r.perf)}" else ""), 11)
            }
            if (r.salary > 0) Text(formatMoney(r.salary), color = Ui.gold, fontSize = 12.sp, maxLines = 1, softWrap = false)
        }
    }
}

/**
 * Ratings at the end of every season (Basketball GM's ratings table): ability, potential and the attribute
 * summaries, with this season's live values on top and each change from the year before.
 */
@Composable
internal fun PlayerYearly(vm: GameVm, w: World, p: Player, know: Int) {
    val t = Catalogue.get(p.titleId)
    val rows = remember(p.id, p.yearly.size) { dev.uem.em.mgmt.Yearly.rows(p) }
    val live = Attrs.summaries(p.attrs).map { dev.uem.em.sim.Scale.show(it.second).roundToInt() }.toIntArray()
    // Only the relevant specialist summary (MOBA or shooter).
    val spec = if (t.isMoba) 7 else 8
    val cols = (0 until 7) + spec
    class R(val season: Int, val ca: Int, val pa: Int, val g: IntArray?, val current: Boolean)
    // Stored yearly rows keep internal values (negative: unknown): shown on the scale.
    fun sh(v: Int) = if (v < 0) v else dev.uem.em.sim.Scale.show(v.toDouble()).roundToInt()
    val start = w.season - p.caHistory.size
    val fromCa = p.caHistory.mapIndexedNotNull { i, v -> val s = start + i; if (rows.any { it.season == s }) null else R(s, dev.uem.em.sim.Scale.show(v.toDouble()).roundToInt(), -1, null, false) }
    val all = (listOf(R(w.season, dev.uem.em.sim.Scale.show(p.ca).roundToInt(), dev.uem.em.sim.Scale.show(p.pa).roundToInt(), live, true)) + rows.map { R(it.season, sh(it.ca), sh(it.pa), it.groups.let { g -> IntArray(g.size) { k -> sh(g[k]) } }, false) } + fromCa)
        .filter { it.current || it.season < w.season }.sortedByDescending { it.season }
    val showPa = w.userOrg < 0 || know >= 80
    Card("Ratings by year") {
        Muted("End-of-season ratings (this season: now). Arrows show the change from the year before. Between seasons every player's ratings swing once (age, the season played and chance), so a big year can be followed by a step back and a poor one by a jump.${if (!showPa) " Potential needs more scouting." else ""}", 11)
        Gap(4)
        val heads = listOf(Col("Season", 56.dp, false), Col("Age", 34.dp), Col("Team", 64.dp, false), Col("CA", 54.dp), Col("PA", 54.dp)) + cols.map { Col(dev.uem.em.mgmt.Yearly.LABELS[it], 50.dp) }
        Table(heads, all.size, highlight = { all[it].current }) { r, c ->
            val row = all[r]
            val prev = all.getOrNull(r + 1)
            @Composable fun cell(v: Int?, before: Int?) {
                if (v == null || v < 0) { Muted("—", 11); return }
                val d = if (before != null && before >= 0) v - before else 0
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("$v", color = OvrStyle.color(dev.uem.em.sim.Scale.raw(v.toDouble())), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                    if (d != 0) Text(if (d > 0) " +$d" else " $d", color = if (d > 0) Ui.win else Ui.loss, fontSize = 10.sp, maxLines = 1, softWrap = false)
                }
            }
            when (c) {
                0 -> Text(if (row.current) "${row.season} (now)" else "${row.season}", color = Ui.text, fontSize = 12.sp, maxLines = 1, softWrap = false)
                1 -> Num("${Dates.ageAt(p.birth, if (row.current) w.day else Dates.day(row.season, 11, 30))}")
                2 -> {
                    // The club played for that season (the one with the most games): not a national team or an all-star squad.
                    fun club(tid: Int) = w.teams.getOrNull(tid)?.nationalOf?.isEmpty() == true
                    val tid = if (row.current) p.teamId else p.stats.filter { it.season == row.season && club(it.teamId) }.let { ls -> ls.filter { it.gp > 0 }.maxByOrNull { it.gp } ?: ls.lastOrNull() }?.teamId ?: -1
                    if (tid >= 0) Text(w.teams[tid].short, color = Ui.accent, fontSize = 12.sp, maxLines = 1, softWrap = false, modifier = Modifier.clickable { vm.go(Screen.Team(tid)) }) else Muted("—", 11)
                }
                3 -> cell(row.ca, prev?.ca)
                4 -> if (showPa) cell(row.pa, prev?.pa) else Muted("?", 11)
                else -> { val gi = cols[c - 5]; cell(row.g?.get(gi), prev?.g?.get(gi)) }
            }
        }
    }
}

@Composable
private fun PlayerDevelopment(w: World, p: Player, know: Int) {
    Card("Current Ability by season") {
        val start = w.season - p.caHistory.size
        val pts = p.caHistory.mapIndexed { i, v -> (start + i).toFloat() to dev.uem.em.sim.Scale.show(v) } + (w.season.toFloat() to dev.uem.em.sim.Scale.show(p.ca).toFloat())
        val series = buildList {
            add(Series("Current ability", Ui.accent, pts))
            if (know >= 80) add(Series("Potential", Ui.gold.copy(alpha = 0.6f), listOf(pts.first().first to dev.uem.em.sim.Scale.show(p.pa).toFloat(), pts.last().first to dev.uem.em.sim.Scale.show(p.pa).toFloat())))
        }
        LineChart(series, 30f, 100f, { "%.0f".format(it) })
        Gap(6)
        Note("Training focus, coaching, facilities, work ethic, learning speed, age and the hidden trajectory all shape development. Proficiencies grow faster than permanent attributes.", 11)
    }
    // What drives development this month (the fourteen factors of mgmt.Growth).
    val outlook = remember(p.id, w.day) { dev.uem.em.mgmt.Growth.outlook(w, p) }
    Card("What drives development now", right = { Text(dev.uem.em.core.plusMinus(outlook.score, 2), color = if (outlook.score >= 0) Ui.win else Ui.loss, fontWeight = FontWeight.Bold, fontSize = 13.sp) }) {
        Note("Each month the outlook speeds up or slows growth, slows or hastens decline after the peak, and raises or lowers potential (young players most). Older players' potential closes in on their ability.", 11)
        Gap(4)
        for (f in outlook.factors) Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(f.name, color = Ui.text, fontSize = 12.sp, maxLines = 1)
                Muted(f.note, 10)
            }
            Box(Modifier.width(70.dp).height(6.dp).background(Ui.card2, RoundedCornerShape(3.dp))) {
                val v = f.value.coerceIn(-1.0, 1.0).toFloat()
                Box(Modifier.fillMaxWidth(kotlin.math.abs(v) / 2).height(6.dp).offset(x = if (v >= 0) 35.dp else (35 * (1 + v)).dp).background(if (v >= 0) Ui.win else Ui.loss, RoundedCornerShape(3.dp)))
            }
            Text(dev.uem.em.core.plusMinus(f.value), color = if (f.value >= 0) Ui.win else Ui.loss, fontSize = 11.sp, maxLines = 1, softWrap = false, modifier = Modifier.width(40.dp).padding(start = 6.dp))
        }
    }
    Card("Development profile") {
        val age = Dates.ageAt(p.birth, w.day)
        KV("Age", "$age")
        KV("Trajectory", if (know >= 70) p.dev.trajectory else "Scout further to assess")
        KV("Expected peak", if (know >= 70) "around ${p.dev.peakAge}" else "?")
        KV("Decline from", if (know >= 70) "around ${p.dev.declineAge}" else "?")
        KV("Potential", if (w.userOrg >= 0) Extras.potentialText(w, p) else dev.uem.em.sim.Scale.text(p.pa))
        KV("Room to grow", if (know >= 80) "%.1f".format(dev.uem.em.sim.Scale.delta(p.ca, maxOf(p.ca, p.pa))) else "?")
        if (p.swingSeason > 0) KV("Last off-season", "%s current ability after %d%s".format(dev.uem.em.core.plusMinus(dev.uem.em.sim.Scale.delta(p.ca - p.swing, p.ca)), p.swingSeason, when (p.swingKind) { "breakout" -> " (breakout)"; "slump" -> " (slump)"; "surge" -> " (dramatic rise)"; "collapse" -> " (collapse)"; else -> "" }))
        for (i in Attrs.group(AttrGroup.Development)) KV(Attrs.ALL[i].name) { Ovr(p.attrs[i]) }
    }
}

@Composable
private fun PlayerHistory(vm: GameVm, w: World, p: Player) {
    Card("Transfer history") {
        val list = report(vm, w, p.id) { w.transfers.forPlayer(p.id).asReversed() }
        if (list == null) {
            Instructions(if (vm.sim != null) "History updates after simulation." else "Reading transfers…")
            return@Card
        }
        if (list.isEmpty()) Note("No transfers since the save began.")
        for (x in list) Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(Dates.format(x.day), color = Ui.text, fontSize = 12.sp, maxLines = 1, softWrap = false, modifier = Modifier.width(88.dp))
            Tag(x.kind)
            Column(Modifier.weight(1f)) {
                if (x.fromTeam >= 0) TeamChip(w, x.fromTeam, vm, 14.dp) else Muted("—")
                Row(verticalAlignment = Alignment.CenterVertically) { Muted("→ ", 12); if (x.toTeam >= 0) TeamChip(w, x.toTeam, vm, 14.dp) else Muted(if (x.kind == "retired") "retired" else "free agent") }
            }
            if (x.fee > 0) Text(formatMoney(x.fee), color = Ui.gold, fontSize = 12.sp)
        }
    }
}

@Composable
private fun PlayerAwards(vm: GameVm, w: World, p: Player, honours: List<Legacy.Honour>, lg: Legacy.Score) {
    // Every MVP the player won in the save: competition, each stage (Regular Season, Playoffs, Swiss Stage…), finals, play-ins.
    val mvps = remember(p.id, vm.version) { mvpAwards(w, p.id) }
    ChampionshipCard(vm, w, player = p.id)
    ReputationCard(vm, w, player = p.id)
    Card("MVP awards") {
        val series = p.stats.sumOf { it.mvps }
        if (series > 0) Muted("Match MVP ×$series", 11)
        if (mvps.isEmpty()) Note(if (series > 0) "No event or stage MVP award yet." else "No MVP awards yet.")
        else Muted(mvps.groupingBy { it.second }.eachCount().entries.sortedByDescending { it.value }.joinToString(" · ") { "${it.key} ×${it.value}" }, 11)
        for ((c, label) in mvps) Row(Modifier.fillMaxWidth().clickable { vm.go(Screen.Comp(c.id)) }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("⭐", fontSize = 15.sp, modifier = Modifier.width(24.dp))
            Text("${Legacy.yearOf(c.name, c.season)}", color = Ui.muted, fontSize = 12.sp, modifier = Modifier.width(40.dp))
            TitleTag(c.titleId)
            Column(Modifier.weight(1f)) {
                Text(label, color = Ui.gold, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                val club = teamInComp(w, c, p.id)
                Muted((if (c.leagueId >= 0 && c.split > 0) "${leagueYearName(c)} · Split ${c.split}" else c.name) + (w.teams.getOrNull(club)?.let { " · ${it.short}" } ?: ""), 11, listOf(club))
            }
        }
    }
    Card("Honours") {
        if (honours.isEmpty()) Note("No honours yet.")
        val inGame = honours.filter { !it.past }; val past = honours.filter { it.past }
        @Composable fun row(h: Legacy.Honour) = Row(Modifier.fillMaxWidth().clickable(enabled = h.compId >= 0) { vm.go(Screen.Comp(h.compId)) }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(if (h.trophy) "🏆" else if (h.label.contains("runner-up")) "🥈" else "🎖", fontSize = 15.sp, modifier = Modifier.width(24.dp))
            Text("${h.year}", color = Ui.muted, fontSize = 12.sp, modifier = Modifier.width(40.dp))
            TitleTag(h.titleId)
            Column(Modifier.weight(1f)) {
                Text(h.label, color = if (h.trophy) Ui.gold else Ui.text, fontSize = 13.sp)
                if (h.team.isNotBlank()) RecordedClub(w, h.titleId, h.team)
                else if (h.teamId in w.teams.indices) TeamLink(w, h.teamId, size = 11.sp, color = LINK_COLOR)
            }
            Muted("+%.1f".format(h.pts), 11)
        }
        for (h in inGame) row(h)
        if (past.isNotEmpty()) {
            if (inGame.isNotEmpty()) Gap(8)
            Text("Before the save (real career): ${count(past.count { it.trophy }, "title")}, ${count(past.count { it.label.contains("runner-up") }, "other final")}", color = Ui.muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            for (h in past.take(60)) row(h)
            if (past.size > 60) Muted("… and ${past.size - 60} more", 11)
        }
    }
    Card("Legacy (GOAT score)") {
        KV("Achievements (prestige-weighted)", "%.1f".format(lg.achievements))
        KV("Peak ability", "%.1f".format(lg.peak))
        KV("Longevity", "%.1f".format(lg.longevity))
        KV("Volume", "%.1f".format(lg.volume))
        if (lg.pastPts > 0) KV("of which before the save (real career)", "%.1f".format(lg.pastPts))
        KV("Total", "%.1f".format(lg.total), Ui.gold)
        for ((tid, v) in lg.byTitle) KV(Catalogue.get(tid).name, "%.1f achievement pts".format(v))
    }
    val cabinet = if (p.teamId >= 0) dev.uem.em.mgmt.Spoilers.trophies(w, w.teams[p.teamId]) else emptyList()
    if (cabinet.isNotEmpty()) Card("${w.teams[p.teamId].name} trophy cabinet") {
        for (tr in cabinet.reversed().take(12)) {
            if (tr.compId in w.comps.indices) CompLink(w,tr.compId,label="🏆 ${tr.name}",color=Ui.gold,size=12.sp)
            else trophyScreen(w, tr).let { to -> Text("🏆 ${tr.name}", color = Ui.gold, fontSize = 12.sp, modifier = if (to != null) Modifier.clickable { vm.go(to) } else Modifier) }
        }
    }
}

/** Which facts about a player are verified, estimated or generated (never presenting ratings as measured). */
@Composable
private fun ProvenanceCard(w: World, p: Player) {
    val est = p.realEst.joinToString(" ").lowercase()
    val verified = Ui.win
    val estimated = Ui.gold
    Card("Data provenance") {
        if (!p.real) {
            KV("Identity", p.realEst.firstOrNull { it.startsWith("generated") } ?: "Fictional player (generated by the game)", estimated)
            KV("Ratings & attributes", "Game simulation", Ui.muted)
            return@Card
        }
        val host = Regex("https?://([^/]+)").find(p.realSrc)?.groupValues?.get(1) ?: "snapshot"
        if (p.nameGen) {
            KV("Handle", "Verified · $host", verified)
            KV("Real name", "Not in the data: made by the game", estimated)
        } else KV("Identity (handle, real name)", "Verified · $host", verified)
        KV("Nationality", when { "nationality (from the real name)" in est -> "Estimated from the real name"; "nationality" in est -> "Estimated by the game"; else -> "Verified" }, if ("nationality" in est) estimated else verified)
        KV("Birth date", when { "birthday (year known)" in est -> "Year verified, day estimated"; "age" in est -> "Estimated by the game"; else -> "Verified" }, if ("age" in est || "year known" in est) estimated else verified)
        KV("Position", when {
            "role (compiled)" in est -> "Commonly known (compiled by hand)"; "role (from recent matches)" in est -> "Estimated from recent matches"
            "role" in est -> "Estimated (game assignment)"; else -> "Verified"
        }, if ("role" in est) estimated else verified)
        KV("Team at the start", if ("free agent" in est) "Free agent (historical record)" else w.teams.getOrNull(p.career.firstOrNull()?.teamId ?: -1)?.let { noteOf(it) }?.ifBlank { null } ?: "Snapshot", Ui.text)
        KV("Ratings & attributes", "Game estimates, not real measurements", Ui.muted)
        if (p.realSrc.isNotBlank()) Muted("Source: ${p.realSrc}", 10)
    }
}


/** When a real player came to the club they began the save at ("Nov 2020", the records' month), as long as they have not moved since; null where nobody knows. */
internal fun realSince(w: World, p: Player): String? {
    if (!p.real || p.teamId < 0 || p.career.any { it.type != "start" && it.type != "renewed" }) return null
    val stay = dev.uem.em.mgmt.Careers.of(dev.uem.em.mgmt.GameChanges.home(p), p.handle).lastOrNull { it.since != null } ?: return null
    return stay.since.takeIf { Links.club(w, p.titleId, stay.team) == p.teamId }
}

/** Real team spells before the save, newest first; a team in this world opens its page. [extra] is shown under a spell (what a coach won there). */
@Composable
fun CareerSpells(vm: GameVm, w: World, titleId: String, spells: List<dev.uem.em.mgmt.Careers.Spell>, label: (dev.uem.em.mgmt.Careers.Spell) -> String? = { null }, extra: (@Composable (dev.uem.em.mgmt.Careers.Spell) -> Unit)? = null) {
    val t = Catalogue.get(titleId)
    // A stay that was still going on is told up to the start of the save: from there on the save's own career goes on.
    val until = if (w.firstSeason > 0) "${w.firstSeason - 1}-11" else ""
    for (sp in spells.reversed()) {
        val team = remember(sp.team, titleId) { w.teams.getOrNull(Links.club(w, titleId, sp.team)) }
        Row(Modifier.fillMaxWidth().then(if (team != null) Modifier.clickable { vm.go(Screen.Team(team.id)) } else Modifier).padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(sp.period(until), color = Ui.muted, fontSize = 11.sp, modifier = Modifier.width(128.dp))
            Column(Modifier.weight(1f)) {
                if (team != null) Text(sp.team, color = Ui.accent, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                else LinkedText(sp.team, size = 13.sp, maxLines = 1) // a former name: the club it became, when the world has it
                val role = label(sp) ?: when {
                    sp.role.isEmpty() -> ""
                    sp.isStaff -> dev.uem.em.mgmt.Staffing.roleLabel(if (sp.role == "coach") "assistant-coach" else if (sp.role == "positional-coach") "position-coach" else if (sp.role == "manager") "team-manager" else sp.role, titleId).let { if (sp.role == "coach") "Coach" else it }
                    sp.role == "sub" -> "Substitute"
                    else -> t.lineupRoles.firstOrNull { it.id == sp.role || dev.uem.em.titles.RoleMeta.pos(it.id) == sp.role }?.name ?: sp.role.replaceFirstChar { it.uppercase() }
                }
                if (role.isNotEmpty()) Muted(role, 10)
                extra?.invoke(sp)
            }
        }
    }
    Gap(4)
    Muted(dev.uem.em.mgmt.Careers.sourceNote(spells), 10)
}


/** Every MVP a player won in the save, newest first: (competition, award). */
internal fun mvpAwards(w: World, pid: Int): List<Pair<dev.uem.em.model.Competition, String>> {
    val out = ArrayList<Pair<dev.uem.em.model.Competition, String>>()
    for (c in w.comps.asReversed()) {
        if (!dev.uem.em.mgmt.Spoilers.settled(w, c) || pid !in c.pstats) continue
        val pi = c.defKey.endsWith(":playin")
        val label = dev.uem.em.comp.Formats.playInLabel(c.titleId)
        val multi = c.stages.size >= 2 || (!pi && c.defKey.isNotEmpty() && w.comps.any { it.season == c.season && it.defKey == c.defKey + ":playin" })
        if (c.mvp == pid) out.add(c to if (pi) "$label MVP" else if (multi) "Competition MVP" else "MVP")
        if (c.stages.size >= 2) for (si in c.stages.indices) if (dev.uem.em.comp.Progress.stageMvp(w, c, si) == pid) out.add(c to "${c.stages[si].name} MVP")
        if (finalsMvp(w, c) == pid) out.add(c to "Finals MVP")
    }
    return out
}

/**
 * Eligibility: the nationalities a player holds (and how each was gained), the seasons counted toward others (five at
 * clubs in a country earn it; the count pauses abroad and never resets), whether they are an import in their league,
 * how their nations compare when more than one plays an event, and where they have played for a national team.
 */
@Composable
private fun PlayerEligibility(w: World, p: Player) {
    val nats = p.nats()
    val counts = dev.uem.em.mgmt.Naturalise.seasons(p)
    fun name(cc: String) = dev.uem.em.mgmt.Naturalise.countryName(cc)
    val need = dev.uem.em.mgmt.Naturalise.SEASONS
    Card("Nationalities") {
        // (A nation opens its national team.)
        for (n in nats) Row(Modifier.fillMaxWidth().opens(Screen.Nation(p.titleId, n)).padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("${flag(n)} ${name(n)}", color = Ui.accent, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(end = 8.dp))
            Text(dev.uem.em.mgmt.Naturalise.how(p, n) + (counts[n]?.takeIf { it > 0 }?.let { " · $it season${if (it == 1) "" else "s"} at clubs there" } ?: ""), color = Ui.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                textAlign = androidx.compose.ui.text.style.TextAlign.End, maxLines = 3, modifier = Modifier.weight(1.4f))
        }
        Muted("Up to ${dev.uem.em.model.MAX_NATS} nationalities. Each one makes the player local in the leagues of its region (not an import) and eligible for its national team.", 11)
    }
    val club = w.teams.getOrNull(p.teamId)?.takeIf { it.nationalOf.isEmpty() }
    val clubCountry = club?.let { dev.uem.em.mgmt.Naturalise.clubCountry(w, it) }
    val progress = dev.uem.em.mgmt.Naturalise.progress(p)
    Card("Toward a nationality") {
        if (progress.isEmpty()) Note("No seasons counted toward another nationality yet.")
        for ((cc, n) in progress) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 3.dp)) {
                NationLink(p.titleId, cc, color = Ui.accent, size = 12.sp, modifier = Modifier.width(132.dp))
                Bar(n.toDouble(), need.toDouble(), color = if (n >= need - 1) Ui.gold else Ui.accent, modifier = Modifier.weight(1f))
                Text(" $n / $need", color = Ui.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.width(48.dp))
            }
            if (n < need && nats.size < dev.uem.em.model.MAX_NATS) Muted("${need - n} more season${if (need - n == 1) "" else "s"} at clubs in ${name(cc)}" + (if (cc == clubCountry) ", this one included when it ends" else ""), 11)
        }
        if (club != null && clubCountry != null && clubCountry !in nats && progress.none { it.first == clubCountry })
            Muted("This season at ${club.name} is the first toward ${name(clubCountry)} when it ends.", 11)
        if (nats.size >= dev.uem.em.model.MAX_NATS) Note("Already holds five nationalities: seasons still count, but no further nationality can be gained.", 11)
        Muted("A season counts when it ends with the player at a club in the country. Leaving pauses the count and coming back continues it: it never starts over. $need seasons earn the nationality.", 11)
    }
    if (club != null && club.leagueId >= 0 && club.kind.isEmpty()) {
        val lg = w.leagues.getOrNull(club.leagueId)
        if (lg != null) Card("Import status") {
            val imp = dev.uem.em.mgmt.Imports.isImport(w, p, club)
            val cap = dev.uem.em.mgmt.Imports.cap(w, club)
            KV("In ${lg.short}", if (imp) "Import" else "Local", if (imp) Ui.gold else Ui.win, named = true)
            KV("Imports at ${club.short}", "${dev.uem.em.mgmt.Imports.onRoster(w, club)} on the roster" + if (cap >= 0) " (limit $cap, substitutes included)" else " (no limit)", named = true)
            if (dev.uem.em.mgmt.Imports.inGrace(w, club)) Muted("${club.short} are over the limit, with until the end of ${club.importGrace} to get within it.${if (imp && dev.uem.em.mgmt.Imports.outlook(w, club)?.released?.any { it.id == p.id } == true) " As things stand, ${p.handle} would be released then." else ""}", 11)
            if (imp) {
                val regions = GameData.expand(lg.region).ifEmpty { GameData.expand(club.region) }
                val near = progress.filter { (cc, _) -> GameData.regionOf(cc) in regions }.maxByOrNull { it.second }
                if (near != null && nats.size < dev.uem.em.model.MAX_NATS) Muted("Local in ${lg.short} after ${need - near.second} more season${if (need - near.second == 1) "" else "s"} at clubs in ${name(near.first)}.", 11)
                else if (clubCountry != null && GameData.regionOf(clubCountry) in regions && nats.size < dev.uem.em.model.MAX_NATS) Muted("Local in ${lg.short} after $need seasons at clubs in ${name(clubCountry)}.", 11)
            }
        }
    }
    val outlook = remember(p.id, w.day) { runCatching { dev.uem.em.mgmt.Nations.outlook(w, p) }.getOrDefault(emptyList()) }
    if (nats.size > 1 && outlook.isNotEmpty()) Card("Choosing a nation") {
        Muted("When more than one of these nations plays an event, ${p.handle} chooses one of them for it and may choose another next time: a starting place first, then the stronger squad (the chance of winning), the nation's record in the game and the size of its scene, and a little loyalty to the country of birth.", 11)
        Gap(4)
        Table(listOf(Col("Nation", 128.dp, false), Col("Place", 86.dp, false), Col("Squad", 50.dp), Col("Standing", 64.dp)), outlook.size, highlight = { it == 0 }) { r, c ->
            val o = outlook[r]
            when (c) {
                0 -> NationLink(p.titleId, o.nat, color = Ui.accent)
                1 -> Text(when (o.seat) { 0 -> "Starter"; 1 -> "Substitute"; else -> "Left out" }, color = when (o.seat) { 0 -> Ui.win; 1 -> Ui.text; else -> Ui.muted }, fontSize = 13.sp)
                2 -> Num(dev.uem.em.sim.Scale.text(o.strength))
                else -> Num("%.1f".format(o.standing))
            }
        }
        Muted("Today's choice: ${name(outlook[0].nat)}. Tap a nation for its team. Squad: the strength of the squad the nation would name (each position's best); standing: its titles in ${Catalogue.get(p.titleId).short} and the size of its scene.", 11)
    }
    val caps = remember(p.id, w.day) { runCatching { dev.uem.em.mgmt.Nations.represented(w, p) }.getOrDefault(emptyList()) }
    Card("National team appearances") {
        if (caps.isEmpty()) Note("Not called up yet.")
        for ((season, compId, team) in caps.take(30)) Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 2.dp)) {
            Text("$season", color = Ui.muted, fontSize = 12.sp, modifier = Modifier.width(44.dp))
            TeamLink(w, team.id, label = "${flag(team.nationalOf)} ${team.name}".trim(), modifier = Modifier.width(126.dp))
            CompLink(w, compId, size = 12.sp, maxLines = 4, modifier = Modifier.weight(1f))
        }
        if (caps.size > 30) Muted("and ${count(caps.size - 30, "earlier event")}", 11)
    }
}
