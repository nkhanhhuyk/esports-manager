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
import androidx.compose.ui.res.imageResource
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

private val ports=listOf("Saltwatch","the Bell Steps","Greylock","the Western Shoals","the Needle Isles",
    "Dusk Bay","Rookbridge","the Glass Quays","the Sunken Court","Scaffold Hill",
    "the Cinder Mines","the Sea Gate","the Last Reef","the Winding Marsh","Cloudbank",
    "Silent Harbour","the Pearl Library","Coldwater","the Deep Vault","the Black Arch")
private val emblems=listOf("Warden","Wayfarer","Oracle","Lookout","Lamplighter","Courier")
private val origins=listOf("kept a gate open through the siege of","charted a winter trail across",
    "decoded the tide calendar of","lit the last signal flare over","rescued a lost crew off","carried the truce to")
private val trades=listOf("ran emergency dispatch","surveyed old service ducts","calibrated relay switches",
    "guarded cargo convoys","cleared collapsed tunnels","repaired rescue drones")
private val tactics=listOf("Take first contact with a short burst. Hold until a teammate can trade.",
    "Watch a rotating squad's back. Use the next clear sightline to identify reinforcements.",
    "Delay incoming pressure. Keep a clear lane for the entry pair.",
    "Hold the last turn near a site. Heavy cover makes the next rotation slower.",
    "Force a stacked defence out of cover. Avoid separate duels on open ground.",
    "Cover the relay carrier. Save utility for the cut.")
private fun facts(op:Operative):String = buildString {
    val yard=District.venues[(op.id/6+op.role*3)%16]
    appendLine("${op.name} ${trades[op.role]} at ${yard.title} before the exchange went dark.")
    appendLine(tactics[op.corps.ordinal])
    val rig=Arsenal.buy(op.role,5200,Plan.BALANCED)
    val favourite=Depot.models.filter { it.gun==rig }.let { it[op.id%it.size] }
    val item=Depot.modules[4*op.corps.ordinal+op.id%4]
    appendLine("Suggested kit   ·   ${favourite.name} / ${item.title}")
    for ((i,a) in op.actions.withIndex()) {
        val slot=listOf("S1","S2","Signature","Special")[i]
        val units=when(a.kind) {
            Effect.FRAG -> "${a.power} damage"
            Effect.SHIELD -> "${a.power} shield"
            else -> "${a.power*.25f}s"
        }
        appendLine("$slot   ·   ${a.title}   ·   ${a.kind}   ·   $units")
    }
    append("Special ready at 5 charges. Gain one per round and firearm elimination.")
}

private fun facts(h:Champion,orders:Orders):String {
    val kit=h.kit
    val opener=kit.skills.first()
    val items=when(h.school) {
        School.TANK,School.BRUISER -> "Hull plate / Haven wall"
        School.MAGE,School.ENCHANTER -> "Witchlight / Mercy chime"
        else -> if (h.role==1) "Gale fang / Wild cleaver" else "Gale fang / Stormlance"
    }
    return buildString {
        val port=ports[h.id/6]
        appendLine("${emblems[h.role]} of $port")
        appendLine("${kit.name} ${origins[h.role]} $port during the Great Flood.")
        appendLine(h.style)
        appendLine("${h.hp} HP  ·  ${if (h.reach==2) "Melee" else "Ranged"}  ·  ${h.perLevel} growth  ·  Mana")
        appendLine(kit.passive)
        appendLine(h.specialty)
        for ((i,a) in kit.skills.withIndex()) appendLine("${if (i==3) "Ultimate" else "S"+(i+1)}   ${a.title}  ·  ${a.kind}  ${a.power}")
        appendLine("Opens with ${opener.kind.name.lowercase()}  ·  With ${Cast.heroes[h.partner].kit.name}  ·  Against ${Cast.heroes[h.counter].kit.name}")
        appendLine(items)
        appendLine(Spell.select(h.role,orders,h.id).joinToString(" / ") { it.title })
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
                                        Column(Modifier.weight(1f).testTag("facts-$id").clickable { more=!more }) {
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
                                    if(more) Small(if (h!=null) facts(h,o) else facts(requireNotNull(op)))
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
                            3 -> items(Spell.entries) { spell ->
                                Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=gap) {
                                    Glyph(spell.ordinal+24,36,spell.title)
                                    Column { Strong(spell.title);Small(spell.info) }
                                }
                            }
                            else -> items(Creature.entries) { Strong(it.title+"  ·  "+it.life+" HP");Small(it.reward) }
                        } else when(tab) {
                            1 -> {
                                items(Depot.models) { model ->
                                    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=gap) {
                                        EquipmentIcon(model)
                                        Column { Strong(model.name); Small(model.line)
                                            Small("Reload ${model.reload*.25f}s · Interval ${model.interval*.25f}s · Recoil ${model.recoil}")
                                        }
                                    }
                                }
                                items(Depot.blades) { Strong(it); Small("Melee  ·  Backup at contact range") }
                            }
                            2 -> items(Canister.entries) { Strong(it.name+" · "+it.cost+" cr"); Small(it.description) }
                            3 -> {
                                items(Rig.entries) { Strong(it.title+" · "+it.name);Small("${it.guard} armour   ·   ${it.cost} cr") }
                                items(Guard.entries) { Strong(it.title+" · "+it.name);Small("${it.life} shield   ·   ${it.cost} cr   ·   ${it.description}") }
                            }
                            else -> items(Depot.modules) { Strong(it.title+" · "+it.kind.label); Small(it.kind.benefit+" · "+it.strength+" · "+it.cost+" cr") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun EquipmentIcon(model:Weapon) {
    val sheet=ImageBitmap.imageResource(R.drawable.armory)
    Canvas(Modifier.size(64.dp,40.dp)) {
        drawImage(sheet,IntOffset(0,model.gun.ordinal*32),IntSize(52,32),IntOffset.Zero,
            IntSize(size.width.toInt(),size.height.toInt()),filterQuality=FilterQuality.None)
        val stripe=Color.hsv(model.id*137.5f%360f,.7f,.95f)
        drawRect(stripe,androidx.compose.ui.geometry.Offset(size.width*.47f,size.height*.45f),
            androidx.compose.ui.geometry.Size(size.width*.13f,size.height*.085f))
    }
}
