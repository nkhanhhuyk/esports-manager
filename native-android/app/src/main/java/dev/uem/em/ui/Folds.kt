package dev.uem.em.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** The arrow of something that opens and closes in place. */
@Composable
internal fun FoldArrow(open: Boolean, modifier: Modifier = Modifier) =
    Icon(Icons.Rounded.KeyboardArrowDown, null, tint = Ui.muted, modifier = modifier.size(20.dp).rotate(if (open) 180f else 0f))

/** Something that opens and closes with a tap on this row. */
@Composable
internal fun Modifier.folds(open: Boolean, toggle: () -> Unit): Modifier =
    clickable(role = Role.Button) { toggle() }.semantics { stateDescription = if (open) "open" else "closed" }

/** Explanations that would push the numbers off the screen: one line to tap, closed at first. */
@Composable
internal fun Explain(label: String = "How it works", content: @Composable ColumnScope.() -> Unit) {
    var open by rememberSaveable(label) { mutableStateOf(false) }
    Row(Modifier.testTag("explain:$label").folds(open) { open = !open }.heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Ui.accent, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        FoldArrow(open)
    }
    if (open) Column(Modifier.fillMaxWidth().padding(bottom = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp), content = content)
}

/** A card whose first lines are always there; a tap on them opens the rest. */
@Composable
internal fun FoldCard(open: Boolean, toggle: () -> Unit, tag: String, head: @Composable RowScope.() -> Unit, content: @Composable () -> Unit) = Card {
    Row(Modifier.fillMaxWidth().testTag(tag).folds(open, toggle).heightIn(min = 44.dp), verticalAlignment = Alignment.CenterVertically) {
        head()
        FoldArrow(open)
    }
    if (open) { Gap(6); content() }
}
