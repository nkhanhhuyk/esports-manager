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
import dev.uem.em.mgmt.ChampionshipSkins
import dev.uem.em.model.World

@Composable
internal fun ChampionshipCard(vm: GameVm, w: World, team: Int? = null, player: Int? = null) {
    val lines = report(vm, w, team to player) { ChampionshipSkins.history(w, team, player) }
    if (lines.isNullOrEmpty()) return
    var index by rememberSaveable(team,player) { mutableIntStateOf(0) }
    val pos = index.coerceIn(lines.indices)
    val (event, line) = lines[pos]
    val club = w.teams[line.team]
    val colors = TeamColors.of(w.orgs.getOrNull(club.orgId))
    val shape = RoundedCornerShape(10.dp)
    Card("Championship skins") {
        if (lines.size > 1) Select("Collection", lines.map { (id, _) ->
            "${w.comps[id].season} · ${dev.uem.em.titles.Catalogue.get(w.comps[id].titleId).short}"
        }, pos) { index = it }
        CompLink(w, event, color = Ui.gold, maxLines = 3)
        TeamLink(w, line.team, color = Ui.accent)
        Instructions("${w.comps[event].season} · ${line.designs.size} signature skins")
        for (skin in line.designs) {
            if (player == null || player == skin.player) {
                Gap(6)
                Row(Modifier.fillMaxWidth().background(Ui.card2,shape).border(1.dp, Ui.gold.copy(alpha=.45f),shape)
                    .padding(8.dp),verticalAlignment=Alignment.CenterVertically) {
                    Box(Modifier.background(Brush.linearGradient(colors.take(2).map { GenArt.parse(it) ?: Ui.gold }),shape)
                        .padding(6.dp)) {
                        when {
                            skin.target.isEmpty() -> TeamPic(club,38.dp)
                            skin.target.startsWith("cs2|") -> WeaponPic(skin.target,skin.name,"",38.dp)
                            else -> CharPic(skin.target,skin.name,38.dp)
                        }
                    }
                    HGap(10)
                    Column(Modifier.weight(1f)) {
                        PlayerLink(w,skin.player,label=skin.handle + " · " + skin.name,color=Ui.gold,maxLines=3)
                        Instructions("Signature edition · ${w.comps[event].season}", 11)
                    }
                }
            }
        }
        Gap(8)
        KV("Bundles sold", "%,d".format(line.sold))
        KV("Club income", formatMoney(line.revenue.toDouble()), Ui.win)
        KV("New international fans", "+%,d".format(line.fans))
    }
}
