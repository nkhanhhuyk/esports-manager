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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.uem.em.faces.FaceConfig
import dev.uem.em.faces.FacePart
import dev.uem.em.faces.FaceParts
import dev.uem.em.model.World

/**
 * The face editor page (Screen.Face): change a face part by part (facesjs's parts), its skin and hair colours and
 * build, draw a new random one, or bring one from the zengm face editor (zengm.com/facesjs/editor) by pasting the
 * editor's link; any face can be opened there too. A saved face is kept in the save (World.faces, under the key
 * "p:<player id>" or "s:<staff id>"); the shirt always takes the club's colours and style. Reset goes back to the
 * face the person's seed makes.
 *
 * A page rather than a dialog: a dialog's window is measured at more than one width every frame, which made its
 * scrolling content measure itself again and again (FaceShotTest). The face stays at the top while the parts scroll.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FaceEditorScreen(vm: GameVm, w: World, key: String) {
    val who = remember(key, w) { FaceArt.subject(w, key) }
    if (who == null) { Card { Note("There is no one to edit here.") }; return }
    var face by remember(key) { mutableStateOf(FaceArt.dress(who.face, who.org)) }
    var link by remember(key) { mutableStateOf("") }
    var error by remember(key) { mutableStateOf<String?>(null) }
    var seed by remember(key) { mutableStateOf(System.nanoTime()) }
    val uri = LocalUriHandler.current
    val clip = LocalClipboardManager.current
    val saved = key in w.faces
    fun change(edit: (FaceConfig) -> Unit) { face = FaceArt.dress(face.copy().also(edit), who.org) }
    Workbench("Face studio", preview = {
        // The face and the main actions stay at the top while the parts scroll under them.
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp).clip(RoundedCornerShape(20.dp)).background(Ui.heroSoft).padding(12.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.clip(RoundedCornerShape(14.dp)).background(Color(0xFFE9EDF3))) { FaceImage(face, 104.dp, FaceArt.FULL) }
            HGap(12)
            Column(Modifier.weight(1f)) {
                Text(who.name, color = Ui.text, fontWeight = FontWeight.Bold, fontSize = 18.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Note(if (saved) "A face you set. Reset brings back the one the game made." else "The face the game made.", 12)
                Gap(6)
                FlowRow {
                    Pill("Save", Ui.accent, Color.White) { w.faces[key] = face.toJsonString(); vm.edit(); vm.toast = "Face saved."; vm.back() }
                    if (saved) Pill("Reset") { w.faces.remove(key); vm.edit(); vm.toast = "Face reset."; vm.back() }
                    Pill("Cancel") { vm.back() }
                }
            }
        }
    }) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Card("New face") {
                FlowRow {
                    Pill("Random face") { seed = seed * 6364136223846793005L + 1442695040888963407L; face = FaceArt.dress(who.random(seed), who.org) }
                    Pill("Open in zengm editor") { runCatching { uri.openUri(face.editorLink()) }.onFailure { error = "No browser to open the editor." } }
                    Pill("Copy editor link") { clip.setText(AnnotatedString(face.editorLink())); vm.toast = "Editor link copied." }
                }
            }
            Card("Parts") {
                for ((feature, label) in PARTS) PartRow(label, feature, face[feature]?.id) { id -> change { f -> (f.parts[feature] ?: FacePart(id).also { f.parts[feature] = it }).id = id } }
            }
            Card("Colours and build") {
                Instructions("Skin", 12)
                Swatches(SKINS, face["body"]?.color) { c -> change { f -> f.parts["body"]?.color = c } }
                Gap(4)
                Instructions("Hair colour", 12)
                Swatches(HAIRS, face["hair"]?.color) { c -> change { f -> f.parts["hair"]?.color = c } }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Build", color = Ui.text, fontSize = 13.sp, modifier = Modifier.width(92.dp))
                    TextButton(onClick = { change { f -> f.fatness = (Math.round((f.fatness - 0.1) * 10) / 10.0).coerceIn(0.0, 1.0) } }) { Text("◀") }
                    Text("%.0f%%".format(face.fatness * 100), color = Ui.muted, fontSize = 12.sp)
                    TextButton(onClick = { change { f -> f.fatness = (Math.round((f.fatness + 0.1) * 10) / 10.0).coerceIn(0.0, 1.0) } }) { Text("▶") }
                }
            }
            Card("From the zengm face editor") {
                Note("Make a face there (Open in zengm editor), copy the page's address and paste it here.", 12)
                OutlinedTextField(link, { link = it.trim(); error = null }, label = { Text("Editor link") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Gap(6)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Pill("Use this face", if (link.isNotEmpty()) Ui.accent else Ui.card2, if (link.isNotEmpty()) Color.White else Ui.muted) {
                        if (link.isNotEmpty()) {
                            val f = FaceConfig.fromEditorLink(link)
                            if (f == null) error = "That is not a face editor link." else { face = FaceArt.dress(f, who.org); link = "" }
                        }
                    }
                }
                error?.let { Text(it, color = Ui.loss, fontSize = 12.sp) }
            }
            Note("The shirt always takes the club's colours and style. Faces are drawn on the phone, without internet; only the zengm editor's own page needs a connection. Save keeps the face in this save.", 11)
            Gap(16)
        }
    }
}

/** The features the editor changes, with their names. */
private val PARTS = listOf(
    "hair" to "Hair", "hairBg" to "Long hair", "facialHair" to "Beard", "head" to "Head", "eye" to "Eyes", "eyebrow" to "Eyebrows",
    "nose" to "Nose", "mouth" to "Mouth", "ear" to "Ears", "eyeLine" to "Eye lines", "smileLine" to "Smile lines",
    "miscLine" to "Face lines", "glasses" to "Glasses", "accessories" to "Headwear", "body" to "Body",
)

// The tones and hair colours faces are made with (dev.uem.em.faces.Looks): light to dark; natural, dyed, grey.
private val SKINS get() = dev.uem.em.faces.Looks.SKIN_SWATCHES
private val HAIRS get() = dev.uem.em.faces.Looks.HAIR_SWATCHES

@Composable
private fun PartRow(label: String, feature: String, id: String?, set: (String) -> Unit) {
    val ids = FaceParts.maleIds(feature)
    if (ids.isEmpty()) return
    val i = ids.indexOf(id)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Ui.text, fontSize = 13.sp, modifier = Modifier.width(92.dp))
        TextButton(onClick = { set(ids[if (i <= 0) ids.size - 1 else i - 1]) }) { Text("◀") }
        Text(if (id == "none") "none" else if (i >= 0) "${i + 1} of ${ids.size}" else id ?: "—", color = Ui.muted, fontSize = 12.sp)
        TextButton(onClick = { set(ids[if (i < 0 || i >= ids.size - 1) 0 else i + 1]) }) { Text("▶") }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Swatches(colors: List<String>, current: String?, set: (String) -> Unit) {
    // A face's own colour comes first when it is not one of the swatches (tones are mixed within a range).
    val shown = if (current != null && colors.none { it.equals(current, ignoreCase = true) }) listOf(current) + colors else colors
    FlowRow(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        for (c in shown) {
            val on = c.equals(current, ignoreCase = true)
            val col = GenArt.parse(c) ?: Color.Gray
            Box(Modifier.padding(3.dp).size(26.dp).clip(CircleShape).background(col)
                .border(if (on) 3.dp else 1.dp, if (on) Ui.accent else Color(0x66FFFFFF), CircleShape).clickable { set(c) })
        }
    }
}
