package dev.uem.em.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.uem.em.model.World
import dev.uem.em.titles.ItemDef
import dev.uem.em.titles.Items
import kotlin.math.roundToInt

/** An item's picture: the real icon, or generated art for items added by patches. */
@Composable
fun ItemPic(w: World?, id: String, size: Dp = 20.dp) {
    val it = Items.get(w, id)
    // Fictional items (from patches) have a bundled painted icon by the object their name ends with.
    val pool = remember(id, it?.name) { it?.takeIf { d -> d.custom }?.let { d -> ArtPool.item(d.titleId, id, d.name, d.type) } }
    Pic(it?.img, it?.name ?: id, size, fallback = { AiOr("item", id, size, pool) { GenItemArt(id, it?.name, it?.type ?: "physical", size, it?.titleId) } })
}

/** Generated item icon: a glyph for its kind (blade, orb, shield, boot, charm, claw) in colours from its id. */
@Composable
fun GenItemArt(id: String, name: String?, type: String, size: Dp, titleId: String? = null) {
    // The item's name picks the element and glyph ("Frostfang" a frost blade); its type decides when the name says nothing.
    val byType = when (type) {
        "physical" -> ArtTheme.Glyph.BLADE
        "magical" -> ArtTheme.Glyph.ORB
        "defense" -> ArtTheme.Glyph.SHIELD
        "movement" -> ArtTheme.Glyph.BOOT
        "jungle" -> ArtTheme.Glyph.CLAW
        else -> ArtTheme.Glyph.HEART
    }
    // Framed and lit in the look of the item's own game.
    GenIcon(id, listOf(name ?: id), size, IconFrame.SQUARE, byType, ArtStyle.of(titleId ?: id.substringBefore('-', "lol")))
}

/** A build: the items in order of purchase. */
@Composable
fun ItemRow(w: World?, ids: List<String>, size: Dp = 18.dp) {
    Row(verticalAlignment = Alignment.CenterVertically) { for (id in ids) { ItemPic(w, id, size); HGap(2) } }
}

private val TYPES = listOf("physical", "magical", "defense", "movement", "support", "jungle")
private val TYPE_LABEL = mapOf("physical" to "Physical", "magical" to "Magic", "defense" to "Defence", "movement" to "Boots", "support" to "Support", "jungle" to "Jungle")
private val STAT_SHORT = mapOf("ad" to "Phys", "ap" to "Magic", "hp" to "HP", "armor" to "Armour", "mr" to "MR", "as" to "AS%", "crit" to "Crit%", "haste" to "Haste", "pen" to "Pen",
    "ls" to "Steal%", "ms" to "MS", "mspct" to "MS%", "mana" to "Mana")

/** Every item of a game: icon, price, stats, its patch state (buffed / nerfed), new items marked. */
@Composable
fun ItemsCard(w: World, titleId: String) {
    val all = Items.of(w, titleId)
    if (all.isEmpty()) return
    var type by androidx.compose.runtime.saveable.rememberSaveable(titleId) { androidx.compose.runtime.mutableStateOf(0) }
    val types = TYPES.filter { t -> all.any { it.type == t } }
    Card("Items (${all.size})") {
        Muted("The real items of the game; patches buff and nerf them and new ones are released. Heroes build them during the match.", 11)
        Tabs(types.map { TYPE_LABEL[it] ?: it }, type.coerceAtMost(types.size - 1)) { type = it }
        val shown = all.filter { it.type == types.getOrNull(type) }.sortedByDescending { it.cost }
        for (it in shown) ItemLine(w, it)
    }
}

@Composable
private fun ItemLine(w: World, it: ItemDef) {
    val m = Items.mod(w, it.id)
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        ItemPic(w, it.id, 28.dp); HGap(8)
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(it.name, color = Ui.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (it.custom) { HGap(4); Text("NEW", color = Ui.gold, fontSize = 9.sp, fontWeight = FontWeight.Bold) }
                if (m > 1.005) { HGap(4); Text("buffed +${((m - 1) * 100).roundToInt()}%", color = Ui.win, fontSize = 10.sp) }
                if (m < 0.995) { HGap(4); Text("nerfed ${((m - 1) * 100).roundToInt()}%", color = Ui.loss, fontSize = 10.sp) }
            }
            Muted(it.stats.entries.joinToString(" · ") { (k, v) -> "${STAT_SHORT[k] ?: k} ${(v * m).roundToInt()}" }.ifEmpty { "—" }, 10)
        }
        Text("${it.cost}", color = Ui.gold, fontSize = 12.sp, modifier = Modifier.width(46.dp))
    }
}
