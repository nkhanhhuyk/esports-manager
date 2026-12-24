package dev.uem.em.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.uem.em.comp.Stages
import dev.uem.em.core.Dates
import dev.uem.em.core.formatMoney
import dev.uem.em.data.GameData
import dev.uem.em.game.BoxStore
import dev.uem.em.model.CompTier
import dev.uem.em.model.Competition
import dev.uem.em.model.Fixture
import dev.uem.em.model.Line
import dev.uem.em.model.StageType
import dev.uem.em.model.World
import dev.uem.em.sim.Lineups
import dev.uem.em.titles.Catalogue
import dev.uem.em.titles.TitleDef

internal fun titleIdx0(id: String?) = if (id == null) 0 else Catalogue.IDS.indexOf(id) + 1

/** Stat groups for the player tables (as in the web version's dropdowns). */
internal class StatCol(val title: String, val v: (gp: Int, w: Int, r: Double, m: Int, s: DoubleArray, idx: (String) -> Int) -> Double?, val fmt: (Double) -> String)

/**
 * MOBA early-game and objective columns (sim.Early running totals after the game's statistics): differences to the
 * lane opponent at the two marks per game, first bloods, kill participation, damage share; then the player's team's
 * firsts and objective control in the player's games. "—" where no game had these numbers yet (older games).
 */
internal fun earlyGroups(t: TitleDef): List<Pair<String, List<StatCol>>> {
    val mk = dev.uem.em.sim.Early.marks(t.id)
    fun e(s: DoubleArray, slot: Int) = dev.uem.em.sim.Early.at(s, t, slot)
    fun avg(label: String, slot: Int, games: Int, scale: Double = 1.0, fmt: String = "%+.0f") =
        StatCol(label, { _, _, _, _, s, _ -> e(s, games).takeIf { it > 0 }?.let { e(s, slot) / it / scale } }, { dev.uem.em.core.signedAs(fmt, it) })
    fun pct(label: String, part: (DoubleArray, (String) -> Int) -> Double, whole: Int) =
        StatCol(label, { _, _, _, _, s, idx -> e(s, whole).takeIf { it > 0 }?.let { 100 * part(s, idx) / it } }, { "%.0f".format(it) })
    val ge = StatCol("GP", { _, _, _, _, s, _ -> e(s, dev.uem.em.sim.Early.G_E).takeIf { it > 0 } }, { "%.0f".format(it) })
    val E = dev.uem.em.sim.Early
    return listOf(
        "Early game" to listOf(ge,
            avg("GD@${mk[0]}", E.GD_A, E.G_A), avg("CSD@${mk[0]}", E.CSD_A, E.G_A, fmt = "%+.1f"), avg("XPD@${mk[0]}", E.LVD_A, E.G_A, 10.0, "%+.2f"),
            avg("GD@${mk[1]}", E.GD_B, E.G_B), avg("CSD@${mk[1]}", E.CSD_B, E.G_B, fmt = "%+.1f"), avg("CS@${mk[0]}", E.CS_A, E.G_A, fmt = "%.1f"),
            pct("KP%", { s, idx -> s.getOrElse(idx("k")) { 0.0 } + s.getOrElse(idx("a")) { 0.0 } }, E.T_K),
            pct("DMG%", { s, idx -> s.getOrElse(idx("dmg")) { 0.0 } }, E.T_DMG),
            pct("FB%", { s, _ -> e(s, E.FB_KILL) }, E.G_E), pct("FB died%", { s, _ -> e(s, E.FB_DEATH) }, E.G_E)),
        "Firsts & objectives" to listOf(ge,
            pct("Team FB%", { s, _ -> e(s, E.T_FB) }, E.G_E), pct("Team FT%", { s, _ -> e(s, E.T_FT) }, E.G_E), pct("Team FO%", { s, _ -> e(s, E.T_FO) }, E.G_E),
            pct("Obj ctrl%", { s, _ -> e(s, E.T_OBJ) }, E.ALL_OBJ)),
    )
}

internal fun groups(t: TitleDef): List<Pair<String, List<StatCol>>> {
    fun per(k: String) = StatCol(k, { gp, _, _, _, s, idx -> idx(k).takeIf { it >= 0 }?.let { s[it] / maxOf(1, gp) } }, { "%.1f".format(it) })
    fun tot(k: String, label: String) = StatCol(label, { _, _, _, _, s, idx -> idx(k).takeIf { it >= 0 }?.let { s[it] } }, { "%.0f".format(it) })
    val gp = StatCol("GP", { g, _, _, _, _, _ -> g.toDouble() }, { "%.0f".format(it) })
    val rating = StatCol("Rating", { g, _, r, _, _, _ -> r / maxOf(1, g) }, { "%.2f".format(it) })
    val wr = StatCol("Win%", { g, wn, _, _, _, _ -> 100.0 * wn / maxOf(1, g) }, { "%.0f".format(it) })
    val kda = StatCol("KDA", { _, _, _, _, s, idx -> (s[idx("k")] + s[idx("a")]) / maxOf(1.0, s[idx("d")]) }, { "%.2f".format(it) })
    val mvp = StatCol("MVP", { _, _, _, m, _, _ -> m.toDouble() }, { "%.0f".format(it) })
    return if (t.isMoba) listOf(
        "Overview" to listOf(gp, wr, rating, kda, per("k").let { StatCol("K/g", it.v, it.fmt) }, per("d").let { StatCol("D/g", it.v, it.fmt) }, per("a").let { StatCol("A/g", it.v, it.fmt) }, mvp),
        "Combat" to listOf(gp, StatCol("Dmg/g", per("dmg").v) { "%.0f".format(it) }, StatCol("Taken/g", per("taken").v) { "%.0f".format(it) }, StatCol("Heal/g", per("heal").v) { "%.0f".format(it) }, tot("k", "Kills"), tot("d", "Deaths"), tot("a", "Assists")),
        "Economy & map" to listOf(gp, StatCol("Gold/g", per("gold").v) { "%.0f".format(it) }, StatCol("CS/g", per("cs").v) { "%.0f".format(it) }, StatCol("Vision/g", per("vision").v) { "%.1f".format(it) }, tot("obj", "Obj"), tot("towers", "Struct")),
    ) + earlyGroups(t) else listOf(
        "Overview" to listOf(gp, wr, rating, kda, per("k").let { StatCol("K/map", it.v, it.fmt) }, per("d").let { StatCol("D/map", it.v, it.fmt) }, per("a").let { StatCol("A/map", it.v, it.fmt) }, mvp),
        "Duels" to listOf(gp, tot("fk", "FK"), tot("fd", "FD"), StatCol("HS%", { _, _, _, _, s, idx -> 100 * s[idx("hs")] / maxOf(1.0, s[idx("k")]) }) { "%.0f".format(it) }, tot("clutch", "Clutch"), tot("mk", "Multi"), StatCol("Dmg/map", per("dmg").v) { "%.0f".format(it) }),
        "Utility & site" to listOf(gp, tot("util", "Util"), tot("plant", "Plants"), tot("defuse", "Defuses"), tot("kast", "KAST rds")),
    )
}

