package dev.uem.em.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import dev.uem.em.core.formatMoney
import dev.uem.em.mgmt.Champions
import dev.uem.em.mgmt.ChampionshipSkins
import dev.uem.em.model.World
import dev.uem.em.titles.Catalogue

/** One skin: the character (or gun, or crest) on the club's colours, the player's name as a link, and what the skin is. */
@Composable
private fun SkinRow(w: World, team: Int, player: Int, handle: String, target: String, name: String, what: String, sales: String = "") {
    val club = w.teams[team]
    val colors = TeamColors.of(w.orgs.getOrNull(club.orgId))
    val shape = RoundedCornerShape(10.dp)
    Gap(6)
    Row(Modifier.fillMaxWidth().background(Ui.card2, shape).border(1.dp, Ui.gold.copy(alpha = .45f), shape).padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.background(Brush.linearGradient(colors.take(2).map { GenArt.parse(it) ?: Ui.gold }), shape).padding(6.dp)) {
            when {
                target.isEmpty() -> TeamPic(club, 38.dp)
                target.startsWith("cs2|") -> WeaponPic(target, name, "", 38.dp)
                else -> CharPic(target, name, 38.dp)
            }
        }
        HGap(10)
        Column(Modifier.weight(1f)) {
            PlayerLink(w, player, label = "$handle · $name", color = Ui.gold, maxLines = 3)
            Instructions(what, 11)
            if (sales.isNotEmpty()) Muted(sales, 11)
        }
    }
}

private fun eventLabel(w: World, comp: Int) = "${w.comps[comp].season} · ${Catalogue.get(w.comps[comp].titleId).short}"

/** The champions' skins of a team, a player or one event, in position order. */
@Composable
internal fun ChampionshipCard(vm: GameVm, w: World, team: Int? = null, player: Int? = null, comp: Int? = null) {
    val lines = report(vm, w, Triple(team, player, comp)) { ChampionshipSkins.history(w, team, player, comp) }
    if (!lines.isNullOrEmpty()) {
        var index by rememberSaveable(team, player, comp) { mutableIntStateOf(0) }
        val pos = index.coerceIn(lines.indices)
        val (event, line) = lines[pos]
        val title = w.comps[event].titleId
        Card("Championship skins") {
            if (lines.size > 1) Select("Collection", lines.map { (id, _) -> eventLabel(w, id) }, pos) { index = it }
            if (comp == null) CompLink(w, event, color = Ui.gold, maxLines = 3)
            TeamLink(w, line.team, color = Ui.accent)
            Instructions("${w.comps[event].season} · ${count(line.designs.size, "signature skin")}")
            for (skin in line.designs) if (player == null || player == skin.player) {
                val role = Champions.rolesIn(w.players[skin.player], title).firstOrNull()?.let { Catalogue.get(title).role(it).short }
                SkinRow(w, line.team, skin.player, skin.handle, skin.target, skin.name, "${role?.let { "$it · " } ?: ""}signature edition · ${w.comps[event].season}")
            }
            Gap(8)
            KV("Bundles sold", "%,d".format(line.sold))
            KV("Club income", formatMoney(line.revenue.toDouble()), Ui.win)
            KV("New international fans", "+%,d".format(line.fans))
        }
    }
    MvpSkinsCard(vm, w, team, player, comp)
}

/** The MVP skins of the world championships: the event's MVP and the final's MVP (a category of their own). */
@Composable
private fun MvpSkinsCard(vm: GameVm, w: World, team: Int?, player: Int?, comp: Int?) {
    val lines = report(vm, w, "mvpskins|$team|$player|$comp") { ChampionshipSkins.mvpHistory(w, team, player, comp) }
    if (lines.isNullOrEmpty()) return
    var index by rememberSaveable(team, player, comp) { mutableIntStateOf(0) }
    val pos = index.coerceIn(lines.indices)
    val (event, skins) = lines[pos]
    Card("MVP skins") {
        if (lines.size > 1) Select("Collection", lines.map { (id, _) -> eventLabel(w, id) }, pos) { index = it }
        if (comp == null) CompLink(w, event, color = Ui.gold, maxLines = 3)
        for (s in skins) SkinRow(w, s.team, s.player, s.handle, s.target, s.name, "${ChampionshipSkins.label(s.kind)} edition · ${w.comps[event].season}",
            if (s.sold > 0) "${"%,d".format(s.sold)} sold · club income ${formatMoney(s.revenue.toDouble())} · +${"%,d".format(s.fans)} fans" else "")
        if (skins.all { it.sold == 0 }) { Gap(4); Note("This championship was decided before MVP skins were sold: no sales on record.", 11) }
    }
}
