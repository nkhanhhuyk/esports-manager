package dev.uem.em.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.uem.em.model.World

/**
 * The crest editor page (Screen.Crest, the crest maker): a club's crest by shape, field, pattern, emblem (a drawn motif
 * or up to three letters), border and colours (the club's own first), a random one, or the logo the game draws. Saved
 * in the save under the organisation (World.crests) and used by all its teams without a real logo; Reset goes back to
 * the game's logo (and a fictional club's painted emblem). A page like the face editor (see FaceEditorScreen).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CrestEditorScreen(vm: GameVm, w: World, orgId: Int) {
    val org = w.orgs.getOrNull(orgId)
    if (org == null || !Crest.editable(org, w)) { Card { Note("This club shows a real logo or a picture you linked: it stays as it is.") }; return }
    val kit = remember(orgId) { TeamColors.of(org) }
    val saved = orgId in w.crests
    var crest by remember(orgId) { mutableStateOf(Crest.saved(w, orgId) ?: Crest.defaultFor(w, org)) }
    var seed by remember(orgId) { mutableStateOf(System.nanoTime()) }
    fun change(edit: (Crest) -> Unit) { crest = crest.copy().also(edit) }
    Workbench("Crest studio", preview = {
        // The crest and the main actions stay at the top while the choices scroll under them.
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp).clip(RoundedCornerShape(20.dp)).background(Ui.heroSoft).padding(12.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.clip(RoundedCornerShape(14.dp)).background(Color(0xFF1B2233)).padding(6.dp)) { CrestLogo(crest, 104.dp, org.name) }
            HGap(12)
            Column(Modifier.weight(1f)) {
                Text(org.name, color = Ui.text, fontWeight = FontWeight.Bold, fontSize = 18.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Note(if (saved) "A crest you made. Reset brings back the logo the game draws." else "The logo the game draws for the club.", 12)
                Gap(6)
                FlowRow {
                    Pill("Save", Ui.accent, Color.White) { w.crests[orgId] = crest.encode(); vm.edit(); vm.toast = "Crest saved."; vm.back() }
                    if (saved) Pill("Reset") { w.crests.remove(orgId); vm.edit(); vm.toast = "Crest reset."; vm.back() }
                    Pill("Cancel") { vm.back() }
                }
            }
        }
    }) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Card("New crest") {
                FlowRow {
                    Pill("Random crest") { seed = seed * 6364136223846793005L + 1442695040888963407L; crest = Crest.random(seed, kit, org.short) }
                    Pill("The game's logo") { crest = Crest.defaultFor(w, org) }
                }
            }
            CrestChoices(crest, kit, ::change)
            Note("A crest you save is used by every team of the club without a real logo, in every game; real logos stay. It is kept in this save.", 11)
            Gap(16)
        }
    }
}

/** What a crest is made of, a card for each: shape, emblem, field and border, colours (the club's own first). */
@Composable
internal fun CrestChoices(crest: Crest, kit: List<String>, change: ((Crest) -> Unit) -> Unit) {
    Card("Shape") {
        Gallery(Crest.SHAPES.indices.toList(), { i -> crest.copy().also { it.shape = i } }, { Crest.SHAPES[it] }, crest.shape) { i -> change { it.shape = i } }
    }
    Card("Emblem") {
        Gallery(Crest.CHARGES.indices.toList(), { i -> crest.copy().also { it.charge = Crest.CHARGES[i].first } }, { Crest.CHARGES[it].second },
            Crest.CHARGES.indexOfFirst { it.first == crest.charge }) { i -> change { it.charge = Crest.CHARGES[i].first } }
        if (crest.charge == Crest.LETTERS) {
            Gap(4)
            OutlinedTextField(crest.text, { t -> change { it.text = Crest.cleanText(t) } }, label = { Text("Letters (up to three)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        }
    }
    Card("Field and border") {
        StepChoice("Field", Crest.DIVISIONS, crest.div) { i -> change { it.div = i } }
        StepChoice("Pattern", Crest.PATTERNS, crest.pattern) { i -> change { it.pattern = i } }
        StepChoice("Border", Crest.BORDERS, crest.border) { i -> change { it.border = i } }
    }
    Card("Colours") {
        Muted("Main colour", 12)
        ColourDots(kit, crest.c1) { c -> change { it.c1 = c } }
        Gap(4)
        Note("Second colour (a split field)", 12)
        ColourDots(kit, crest.c3) { c -> change { it.c3 = c } }
        Gap(4)
        Note("Emblem, pattern and border", 12)
        ColourDots(kit, crest.c2) { c -> change { it.c2 = c } }
    }
}

/** Small crests to tap, one per option. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Gallery(options: List<Int>, preview: (Int) -> Crest, name: (Int) -> String, current: Int, set: (Int) -> Unit) {
    FlowRow(Modifier.fillMaxWidth()) {
        for (i in options) {
            val on = i == current
            Column(Modifier.padding(3.dp).width(62.dp).clip(RoundedCornerShape(10.dp)).background(if (on) Ui.accent.copy(alpha = 0.18f) else Color.Transparent)
                .border(if (on) 2.dp else 0.dp, if (on) Ui.accent else Color.Transparent, RoundedCornerShape(10.dp)).clickable { set(i) }.padding(4.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                CrestLogo(remember(i, preview(i).encode()) { preview(i) }, 40.dp, name(i))
                Text(name(i), color = if (on) Ui.text else Ui.muted, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** One of a few, a step at a time. */
@Composable
internal fun StepChoice(label: String, names: List<String>, i: Int, set: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Ui.text, fontSize = 13.sp, modifier = Modifier.width(76.dp))
        TextButton(onClick = { set(if (i <= 0) names.size - 1 else i - 1) }) { Text("◀") }
        Text(names.getOrElse(i) { "—" }, color = Ui.muted, fontSize = 12.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        TextButton(onClick = { set(if (i >= names.size - 1) 0 else i + 1) }) { Text("▶") }
    }
}

/** The club's colours, then the palette; the crest's own colour first when it is neither. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ColourDots(kit: List<String>, current: String, set: (String) -> Unit) {
    val list = (kit.filter { Crest.validColor(it) }.map { it.uppercase() } + Crest.PALETTE).distinct()
    val shown = if (list.none { it.equals(current, ignoreCase = true) }) listOf(current.uppercase()) + list else list
    FlowRow(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        for (c in shown) {
            val on = c.equals(current, ignoreCase = true)
            Box(Modifier.padding(3.dp).size(26.dp).clip(CircleShape).background(Crest.color(c))
                .border(if (on) 3.dp else 1.dp, if (on) Ui.accent else Color(0x66FFFFFF), CircleShape).semantics { contentDescription = c }.clickable { set(c) })
        }
    }
}
