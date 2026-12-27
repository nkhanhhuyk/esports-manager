package dev.uem.v3

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

@Composable
internal fun Figurine(id:Int,tide:Boolean,mod:Modifier,team:Int=2) {
    val pic=remember(id,tide,team) {
        Diorama.image(tide,id,team,1,0,Gun.TRESTLE,false).asImageBitmap()
    }
    Canvas(mod) {
        drawImage(pic,IntOffset(14,9),IntSize(52,52),IntOffset.Zero,IntSize(size.width.toInt(),size.height.toInt()),
            filterQuality=FilterQuality.None)
    }
}

private fun facts(h:Champion,orders:Orders):String {
    val kit=h.kit
    val opener=kit.skills.first()
    val items=when(h.school) {
        School.TANK,School.BRUISER -> "Hull plate / Haven wall"
        School.MAGE,School.ENCHANTER -> "Witchlight / Mercy chime"
        else -> "Gale fang / Wild cleaver"
    }
    return buildString {
        appendLine("${h.hp} HP  ·  ${if (h.reach==2) "Melee" else "Ranged"}  ·  ${h.perLevel} growth  ·  Mana")
        appendLine(kit.passive)
        for ((i,a) in kit.skills.withIndex()) appendLine("${if (i==3) "Ultimate" else "S"+(i+1)}   ${a.title}  ·  ${a.kind}  ${a.power}")
        appendLine("Opens with ${opener.kind.name.lowercase()}  ·  With ${Cast.heroes[h.partner].kit.name}  ·  Against ${Cast.heroes[h.counter].kit.name}")
        appendLine(items)
        append(Sigil.page(h.role,h.id,orders).joinToString(" / ") { it.name })
    }
}

@Composable
internal fun DraftBook(vm:Manager,s:Session,g:Sport,o:Orders) {
    val tide=g==Sport.TIDE
    var open by rememberSaveable(g) { mutableStateOf(false) }
    val picks=o.draft.ifEmpty { List(6){-1} }
    fun name(id:Int)=if (tide) Cast.heroes.getOrNull(id)?.kit?.name else Cast.operatives.getOrNull(id)?.name
    Panel("Match preparation") {
        Column(Modifier.padding(12.dp),gap) {
            Strong(picks.mapIndexed { i,id -> g.roles[i]+" · "+(name(id) ?: "Auto") }.joinToString("   /   "))
            ActionButton(if (tide) "Draft  ·  Heroes, Sigils & shop" else "Draft  ·  Operatives & armoury",
                Modifier.testTag("open-draft")) { open=true }
        }
    }
    if (!open) return
    val tabs=if(tide) listOf("Heroes","Sigils","Items","Spells","Wilds")
        else listOf("Operatives","Weapons","Grenades","Armour","Gadgets")
    var tab by rememberSaveable(g) { mutableIntStateOf(0) }
    var slot by rememberSaveable(g) { mutableIntStateOf(0) }
    Dialog({open=false},properties=DialogProperties(usePlatformDefaultWidth=false)) {
        Surface(Modifier.fillMaxWidth(.96f).fillMaxHeight(.94f),shape=cut) {
            Column(Modifier.padding(10.dp)) {
                Row(verticalAlignment=Alignment.CenterVertically) {
                    Heading("Match book",modifier=Modifier.weight(1f))
                    TextButton({ vm.edit(s,g,o.copy(draft=emptyList(),sigil=-1)) }) { Text("Reset picks") }
                    TextButton({open=false}) { Text("Done") }
                }
                Row(Modifier.horizontalScroll(rememberScrollState())) {
                    tabs.forEachIndexed { index,title -> Flat(title,tab==index,Modifier.testTag("book-$index")){tab=index} }
                }
                if (tab==0) Row(Modifier.horizontalScroll(rememberScrollState())) {
                    g.roles.take(6).forEachIndexed { i,label -> Flat(label,slot==i) { slot=i } }
                }
                if (tab==1 && tide) Row(Modifier.horizontalScroll(rememberScrollState())) {
                    for (i in -1..5) Flat(Sigil.schools.getOrNull(i) ?: "Auto",i==o.sigil) { vm.edit(s,g,o.copy(sigil=i)) }
                }
                key(tab,slot) {
                    LazyColumn(Modifier.weight(1f).testTag("book-list"),verticalArrangement=gap) {
                        if (tab==0) {
                            item { Small("Choose a preference for ${g.roles[slot]}. Tap again to clear. If contested, your coach can pivot. Recommended picks appear first.") }
                            val ids=(0 until if(tide) 120 else 72).sortedBy { if (it%6==slot) 0 else 1 }
                            items(ids,key={it}) { id ->
                                val h=if(tide) Cast.heroes[id] else null
                                val op=if (!tide) Cast.operatives[id] else null
                                val active=picks[slot]==id
                                var more by rememberSaveable(id){ mutableStateOf(false) }
                                Column(Modifier.fillMaxWidth().background(ink.surfaceVariant.copy(alpha=.44f),cut).padding(8.dp)) {
                                    Row(verticalAlignment=Alignment.CenterVertically) {
                                        Figurine(id,tide,Modifier.size(50.dp))
                                        Column(Modifier.weight(1f).clickable { more=!more }) {
                                            Strong(name(id).orEmpty()+"  "+if (more) "−" else "+")
                                            Small("${h?.school ?: op!!.corps} · ${g.roles[id%6]}")
                                        }
                                        TextButton({
                                            val change=picks.mapIndexed { i,n -> when {
                                                i==slot -> if (active) -1 else id
                                                n==id -> -1
                                                else -> n
                                            } }
                                            vm.edit(s,g,o.copy(draft=change))
                                        },Modifier.testTag("pick-$id")) { Text(if(active) "Clear" else "Pick") }
                                    }
                                    if(more) Small(if (h!=null) facts(h,o) else op!!.actions.mapIndexed { i,a ->
                                        listOf("S1","S2","Signature","Special")[i]+"  ·  "+a.title+"  ·  "+a.kind+"  "+a.power
                                    }.joinToString("\n"))
                                }
                            }
                        } else if (tide) when(tab) {
                            1 -> items(Sigil.all) { Strong(it.name);Small(it.text) }
                            2 -> items(Relic.entries) { r ->
                                Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=gap) {
                                    Glyph(r.icon,36,r.title)
                                    Column { Strong("${r.title}   ·   ${r.cost}g")
                                        Small(r.category+"  ·  +"+r.power+" "+r.purpose+(r.part?.let { "  ·  From "+it.title } ?: "")) }
                                }
                            }
                            3 -> items(Spell.entries) { Strong(it.title);Small(it.info) }
                            else -> items(Creature.entries) { Strong(it.title+"  ·  "+it.life+" HP");Small(it.reward) }
                        } else when(tab) {
                            1 -> {
                                items(Depot.models) { Strong(it.name); Small(it.line) }
                                items(Depot.blades) { Strong(it); Small("Melee  ·  Backup at contact range") }
                            }
                            2 -> items(Canister.entries) { Strong(it.name+" · "+it.cost+" cr"); Small(it.description) }
                            3 -> {
                                items(Rig.entries) { Strong(it.title+" · "+it.name);Small("${it.guard} armour   ·   ${it.cost} cr") }
                                items(Guard.entries) { Strong(it.title+" · "+it.name);Small("${it.life} shield   ·   ${it.cost} cr") }
                            }
                            else -> items(Depot.modules) { Strong(it.title+" · "+it.kind.label); Small(it.kind.benefit+" · "+it.strength+" · "+it.cost+" cr") }
                        }
                    }
                }
            }
        }
    }
}
