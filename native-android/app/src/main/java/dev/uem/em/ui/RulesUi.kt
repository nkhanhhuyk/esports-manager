package dev.uem.em.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.uem.em.comp.Stages
import dev.uem.em.core.formatMoney
import dev.uem.em.mgmt.SalaryCap
import dev.uem.em.model.Competition
import dev.uem.em.model.StageType
import dev.uem.em.model.World
import dev.uem.em.titles.Catalogue

/**
 * A competition's (or a league's) rules year by year: the draft method, every stage's format and series length,
 * third-place matches, coach comms or tactical timeouts, prize money, and for a league its salary cap, luxury tax,
 * import and roster limits. Each year shows what changed from the year before, and the game's announced format changes.
 */
object RuleBook {
    class Line(val key: String, val label: String, val value: String)

    private fun draft(mode: String, moba: Boolean) = if (!moba) "Map veto, agents picked freely each map" else when (mode) {
        "soft" -> "Soft Fearless (a team cannot repeat its own picks within a series)"
        "hard" -> "Hard Fearless (no champion picked earlier in the series, by either team)"
        "insane" -> "Insane Fearless (no pick or ban repeated within the series)"
        else -> "Standard draft (picks free every game)"
    }

    private fun format(st: dev.uem.em.model.Stage, teams: Int): String {
        val type = when (st.type) {
            StageType.RR -> "Round robin"
            StageType.DRR -> "Double round robin"
            StageType.GROUPS -> "Groups (${st.groups.coerceAtLeast(1)})"
            StageType.SWISS -> "Swiss (${st.swissWins} wins to advance, ${st.swissLosses} losses out)"
            StageType.SINGLE_ELIM -> if (st.variant == "gauntlet") "Gauntlet (lowest seeds first, the winner climbs)" else "Single elimination"
            StageType.DOUBLE_ELIM -> "Double elimination"
        }
        val extra = buildList {
            if (st.advance > 0 && (st.type == StageType.GROUPS || st.type == StageType.SWISS || st.type == StageType.RR || st.type == StageType.DRR)) add("top ${st.advance} advance")
            val fin = st.bracket.firstOrNull { it.isFinal }?.bestOf
            if (fin != null && fin != st.bestOf) add("final Bo$fin")
        }
        return "$type · Bo${st.bestOf}" + (if (extra.isNotEmpty()) " · " + extra.joinToString(" · ") else "")
    }

    /** Whether a knockout stage plays a third-place match (a drawn bracket tells; an undrawn one follows today's rule). */
    private fun third(st: dev.uem.em.model.Stage, teams: Int): Boolean? = when {
        st.type != StageType.SINGLE_ELIM || st.variant == "gauntlet" -> null
        st.bracket.isNotEmpty() -> st.bracket.any { it.id == Stages.THIRD }
        else -> teams >= 4
    }

    /** The rules of one year's editions (a league's splits together). */
    fun lines(w: World, eds: List<Competition>): List<Line> {
        val c = eds.firstOrNull() ?: return emptyList()
        val t = Catalogue.get(c.titleId)
        val out = ArrayList<Line>()
        val multi = eds.size > 1
        fun lbl(e: Competition, s: String) = if (multi) "${if (e.split > 0) "Split ${e.split}" else e.short}: $s" else s
        for (e in eds) {
            // The event's play-in / wildcard (its own competition, played first).
            val pi = if (e.defKey.isEmpty()) null else w.comps.firstOrNull { it.season == e.season && it.defKey == e.defKey + ":playin" }
            if (pi != null) {
                val adv = e.entrants.firstOrNull { it.startsWith("qual:${pi.id}:") }?.substringAfterLast(':')?.toIntOrNull() ?: 0
                val n = pi.teamIds.size.takeIf { it > 0 } ?: pi.stages.firstOrNull()?.teamIds?.size?.takeIf { it > 0 } ?: pi.entrants.size
                val label = dev.uem.em.comp.Formats.playInLabel(e.titleId)
                out.add(Line("pi:teams", label, "$n teams; ${if (adv == 1) "the winner joins" else "the top $adv join"} the main event"))
                pi.stages.forEachIndexed { i, st -> out.add(Line("stage:pi:$i", st.name, format(st, n))) }
            }
            // Before the draw: the league's clubs, else the entrant rules' count.
            val teams = e.teamIds.size.takeIf { it > 0 } ?: e.stages.firstOrNull()?.teamIds?.size?.takeIf { it > 0 }
                ?: w.leagues.getOrNull(e.leagueId)?.teamIds?.size ?: e.entrants.size
            if (teams > 0) out.add(Line("teams:${e.split}", lbl(e, "Teams"), "$teams"))
            e.stages.forEachIndexed { i, st ->
                out.add(Line("stage:${e.split}:$i", lbl(e, st.name), format(st, teams)))
                // Teams in this stage: drawn, else what the stage before sends on.
                val n = st.teamIds.size.takeIf { it > 0 } ?: (if (i > 0) e.stages[i - 1].advance.takeIf { it > 0 } else null) ?: teams
                third(st, n)?.let { out.add(Line("third:${e.split}:$i", lbl(e, "${st.name}: third-place match"), if (it) "Yes" else "No")) }
            }
            if (e.finalBo > 0) out.add(Line("final:${e.split}", lbl(e, "Grand final"), "Bo${e.finalBo}"))
        }
        // Draft and match rules (the same for a league's splits unless a patch changed them).
        val modes = eds.map { dev.uem.em.comp.Fearless.modeOf(it) }.distinct()
        out.add(Line("draft", "Draft", modes.joinToString(" → ") { draft(it, t.isMoba) }))
        if (t.isMoba) out.add(Line("comms", "Coach comms in fights", eds.map { e -> when (e.coachComms) { 1 -> "allowed"; 0 -> "not allowed"; else -> if (e.titleId in w.coachCommsTitles) "allowed (game rule)" else "not allowed (game rule)" } }.distinct().joinToString(" → ")))
        else out.add(Line("timeouts", "Tactical timeouts per map", eds.map { e -> "${e.timeouts.takeIf { it >= 0 } ?: dev.uem.em.sim.TacticalEngine.defaultTimeouts(t.id)}" }.distinct().joinToString(" → ")))
        // A world championship: how the leagues' places are decided, and the regional finals that year.
        if (c.tier == dev.uem.em.model.CompTier.WORLDS) {
            val modes = c.entrants.filter { it.startsWith("circuit:") }.map { it.split(':').getOrElse(5) { "placings" } }.distinct()
            if (modes.isNotEmpty()) out.add(Line("qual", "League places decided by", modes.joinToString(" / ") { when (it) { "points" -> "circuit points over the season"; "season" -> "the last split's regular season"; else -> "the last split's playoffs" } }))
            val rfs = w.comps.filter { it.season == c.season && it.titleId == c.titleId && it.defKey.startsWith("${c.titleId}:rf:") && !it.name.endsWith("(cancelled)") }
            out.add(Line("rf", "Regional finals", if (rfs.isEmpty()) "None" else rfs.joinToString("; ") { rf ->
                val p = rf.entrants.firstOrNull()?.split(':').orEmpty()
                val who = when (p.getOrNull(6).orEmpty()) { "season" -> "regular season"; "all" -> "every team left"; else -> "circuit points" }
                "${rf.short}: ${p.getOrNull(3) ?: "?"} teams ($who), " + rf.stages.joinToString(" → ") { format(it, 0).substringBefore(" · ") }
            }))
        }
        out.add(Line("prize", "Prize money", formatMoney(eds.sumOf { it.prizePool }) + " (every team is paid; see Placements & prizes)"))
        out.add(Line("prestige", "Prestige", eds.map { it.prestige }.distinct().joinToString(" → ")))
        // League rules: salary cap, luxury tax, imports, roster.
        if (c.leagueId >= 0) SalaryCap.rules(w, c.leagueId, c.season)?.let { r ->
            out.add(Line("cap", "Salary cap", when (r.cap) { SalaryCap.NONE -> "None"; SalaryCap.SOFT -> "Soft: ${formatMoney(r.capAmount)} in player wages"; else -> "Hard: ${formatMoney(r.capAmount)} in player wages" }))
            out.add(Line("tax", "Luxury tax", if (r.taxRate <= 0) "None" else "${(r.taxRate * 100).toInt()}% of wages above ${formatMoney(r.taxLine)}, shared by the clubs under it"))
            out.add(Line("imports", "Imports in a lineup", if (r.imports < 0) "No limit" else "${r.imports}"))
            out.add(Line("roster", "Roster limit", "${r.roster} players"))
        }
        return out
    }

    /** The game's announced format changes that concern this event or league in a season. */
    fun announced(w: World, c: Competition, season: Int): List<dev.uem.em.model.FormatChange> {
        val log = w.formats[c.titleId]?.log ?: return emptyList()
        val ev = c.defKey.substringAfter(':', "")
        return log.filter { ch -> (ch.season == season || ch.effective == season) && (
            (c.leagueId >= 0 && c.leagueId in ch.leagues) || (c.leagueId < 0 && ev.isNotEmpty() && ch.event == ev)) }
    }
}

@Composable
fun RuleChanges(vm: GameVm, w: World, c: Competition) {
    val family = remember(c.id, vm.version) { w.comps.filter { seriesKey(it) == seriesKey(c) } }
    val years = remember(family) { family.map { it.season }.distinct().sortedDescending() }
    var yi by rememberSaveable(c.id) { androidx.compose.runtime.mutableStateOf(years.indexOf(c.season).coerceAtLeast(0)) }
    val year = years.getOrElse(yi) { c.season }
    val eds = family.filter { it.season == year }.sortedBy { it.split }
    val prevYear = years.filter { it < year }.maxOrNull()
    val now = remember(year, vm.version) { RuleBook.lines(w, eds) }
    val before = remember(prevYear, vm.version) { prevYear?.let { y -> RuleBook.lines(w, family.filter { it.season == y }.sortedBy { it.split }) }?.associateBy { it.key } ?: emptyMap() }
    Card("Rule changes") {
        Row { Select("Year", years.map { "$it" }, yi) { yi = it } }
        // A rule that differs from last year, or a stage that is new (rules not recorded last year, as in older saves, are not changes).
        val changed = now.filter { l -> before[l.key]?.let { it.value != l.value } ?: (prevYear != null && before.isNotEmpty() && (l.key.startsWith("stage") || l.key.startsWith("third") || l.key.startsWith("final") || l.key.startsWith("pi"))) }
        val removed = if (prevYear == null) emptyList() else before.values.filter { b -> (b.key.startsWith("stage") || b.key.startsWith("pi")) && now.none { it.key == b.key } }
        Gap(4)
        Text(if (prevYear == null) "First edition in the save" else "Changes from $prevYear", color = Ui.text, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        val notes = buildList {
            if (c.leagueId >= 0) SalaryCap.rules(w, c.leagueId, year)?.note?.takeIf { it.isNotBlank() }?.let { add(it) }
            for (ch in RuleBook.announced(w, c, year)) add(ch.text + (if (ch.why.isNotBlank()) " (${ch.why})" else "") + (if (ch.status.isNotBlank()) " · ${ch.status}" else ""))
        }
        if (prevYear != null && changed.isEmpty() && removed.isEmpty() && notes.isEmpty()) Muted("No rule changes: the same rules as $prevYear.")
        for (l in removed) Text("${l.label}: dropped (was ${l.value})", color = Ui.text, fontSize = 12.sp, modifier = Modifier.padding(vertical = 2.dp))
        for (l in changed) Column(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
            Text(l.label, color = Ui.gold, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            val was = before[l.key]?.value
            Text(if (was != null) "$was → ${l.value}" else "New: ${l.value}", color = Ui.text, fontSize = 12.sp)
        }
        for (n in notes) Text("• $n", color = Ui.text, fontSize = 12.sp, modifier = Modifier.padding(vertical = 2.dp))
        Gap(6)
        Text("Rules in $year", color = Ui.text, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        for (l in now) Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
            Text(l.label, color = Ui.muted, fontSize = 12.sp, modifier = Modifier.width(150.dp))
            Text(l.value, color = if (l in changed) Ui.gold else Ui.text, fontSize = 12.sp, modifier = Modifier.weight(1f))
        }
        // The commissioner sets the league's salary cap for the season being played.
        if (w.role == "commissioner" && c.leagueId >= 0 && year == w.season) {
            Gap(6)
            Muted("Commissioner: salary cap for $year", 11)
            Row { for (k in listOf(SalaryCap.NONE, SalaryCap.SOFT, SalaryCap.HARD)) Pill(SalaryCap.label(k)) { SalaryCap.setByCommissioner(w, c.leagueId, k); vm.edit() } }
        }
        Muted("Formats and series lengths come from the year's editions; caps and taxes from the league's rules that season. The game's own format changes (seeds, play-ins, hosts) are on the Ecosystem page.", 10)
    }
}
