package dev.uem.v3

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import java.util.Locale
import kotlin.math.*

// Jump to the contact pose, on the same chapter clock as the viewer.
// Prefer a named action to a simultaneous lane attack. No scene writes.
internal fun Scene.nextModelAction(id:Int,time:Float):Float? {
    val events=casts.asSequence().filter { it.from==id && it.type!=Effect.BOMB &&
        !(it.type==Effect.ARC && it.from==it.to && it.absorbed>0) }.associateBy { it.tick }
    for(step in 1..frames.size) {
        val tick=(time.toInt()+step)%frames.size
        val frame=frames[tick]
        if((frame.units.getOrNull(id)?.hp ?: 0)<=0) continue
        val kind=events[tick]?.type ?: frame.field?.attacks?.lastOrNull { it.attacker==id }?.let {
            if(it.melee) Effect.SLASH else Effect.ARROW
        } ?: continue
        val contact=when(kind) {
            Effect.FIRE -> .12f
            Effect.SLASH -> .86f
            Effect.ARROW -> .84f
            else -> .94f
        }
        return (tick+contact).coerceAtMost(frames.lastIndex.toFloat())
    }
    return null
}

private val slate = Color(0xff132239)
private val muted = Color(0xffb0c2d8)
private fun side(id: Int) = if (id < 6) Mint else Coral

@Composable
private fun Label(s: String, m: Modifier = Modifier, col: Color = Color.White, size: Int = 13) {
    Text(s, m, color = col, fontSize = size.sp, lineHeight = (size + 2).sp, maxLines = 1,
        fontWeight = FontWeight.Bold, fontFamily = Condensed, textAlign = TextAlign.Center, overflow = TextOverflow.Ellipsis)
}

@Composable
private fun Portrait(pic: ImageBitmap, row: Int, mod: Modifier, field:Field?,step: Int = 0) {
    val index=field?.draft?.getOrNull(row%12)
    if(index!=null) {
        Figurine(index,row<12,mod,row%12/6)
        return
    }
    Canvas(mod) {
        drawImage(pic, IntOffset(step*52,row*52), IntSize(52,52), IntOffset.Zero,
            IntSize(size.width.toInt(),size.height.toInt()),filterQuality = FilterQuality.None)
    }
}

@Composable
private fun LoadoutIcon(pic: ImageBitmap, item: Int, width: Int) {
    Canvas(Modifier.size(width.dp,(width*32/52).dp)) {
        drawImage(pic, IntOffset(0,item*32), IntSize(52,32), IntOffset.Zero,
            IntSize(size.width.toInt(),size.height.toInt()),filterQuality = FilterQuality.None)
    }
}

@Composable
private fun Readout(vm: Manager, s: Session, m: Match, scene: Scene, frame: Frame, time: Float, wide: Boolean) {
    val f = m.score.fixture
    val tide = f.game == Sport.TIDE
    val second = scene.time + time.toInt()/4
    val stamp = String.format(Locale.ROOT,"%02d:%02d",second/60,second%60)
    Row(Modifier.fillMaxWidth().background(Navy).padding(end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(41.dp).testTag("close-replay").clickable { vm.closeShow() },Alignment.Center) {
            Label("‹",size = 28)
        }
        @Composable fun Team(n: Int, mod: Modifier) {
            val c = s.world.club(f.club(n))
            Row(mod.clickable { vm.club = c.id },horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically) {
                Crest(c,if (wide) 30 else 22)
                Label(c.name.uppercase(),Modifier.weight(1f).padding(horizontal = 3.dp),size = if (wide) 18 else 12)
                if (wide && tide && m.score.version>=11) {
                    val builds=frame.field!!.builds
                    val cs=(n*6 until n*6+6).sumOf { builds[it].cs }
                    Label("$cs CS  ",col=muted,size=11)
                }
                if (wide) Label(if (tide) "◆ " + (if (n==0) frame.field?.goldA ?: scene.goldA else frame.field?.goldB ?: scene.goldB)
                    else if (n == scene.attack) "ATK" else "DEF",col = side(n*6))
            }
        }
        Team(0,Modifier.weight(1f))
        Label("${frame.left}",Modifier.width(if(wide) 60.dp else 32.dp),Mint,if(wide) 26 else 20)
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Label(if (tide) "KILLS" else "R${scene.index}",col = muted,size = 10)
            Label(if (frame.fuse > 0 && frame.cut<6) "⚠ ${(frame.fuse+3)/4}s" else stamp,
                col = if (frame.fuse > 0) Coral else Color.White,size = 14)
        }
        Label("${frame.right}",Modifier.width(if(wide) 60.dp else 32.dp),Coral,if(wide) 26 else 20)
        Team(1,Modifier.weight(1f))
    }
}

@Composable
private fun SideBoard(squad: Int, people: List<Player>, frame: Frame, sprites: ImageBitmap, tide: Boolean,
                      focus: Int, mod: Modifier, gear: ImageBitmap, expanded: Boolean,
                      scene: Scene, tick: Int, vision:Int, onTap: (Int)->Unit) {
    val bomb=if(!tide && frame.field?.district!=null) scene.bombStatus(frame) else null
    Column(mod.background(Navy)) {
        for (i in squad*6 until squad*6+6) {
            val u=frame.units[i]
            val last = scene.casts.lastOrNull { it.from==i && it.tick<=tick && it.tick>=tick-6 }
            val status = when {
                u.hp <= 0 && tide && frame.field!=null -> "BACK IN "+((frame.field.respawns[i]+3)/4)+"s"
                u.hp <= 0 -> "OUT"
                bomb!=null && bomb.actor(frame,vision)==i -> "${bomb.label} · ${frame.weaponLabel(i)}"
                bomb==null && i==frame.carrier && frame.fuse<0 -> "RELAY"
                bomb==null && frame.field?.cutting==i -> "CUTTING"
                !u.present -> "OFF LANE"
                u.reload>0 -> "RELOAD"
                u.stun>0 -> if (tide) "BOUND" else "FLASH"
                last != null && last.type != Effect.FIRE -> last.name
                tide -> "L${u.level}   ${u.kills}/${u.deaths}/${u.assists}"
                else -> "${frame.weaponLabel(i)}   ${u.resource}"
            }
            Row(Modifier.weight(1f).fillMaxWidth().background(if (i == focus) side(i).copy(.18f)
                else if (i%2 == 0) slate else Navy).testTag("unit-$i").clickable { onTap(i) }
                .padding(horizontal=2.dp),verticalAlignment=Alignment.CenterVertically) {
                Portrait(sprites,i+if(tide) 0 else 12,Modifier.size(if (expanded) 46.dp else 34.dp),frame.field)
                Column(Modifier.weight(1f).padding(end = 4.dp)) {
                    Label(people[i].handle, col = if(u.hp<=0) muted else Color.White)
                    Box(Modifier.fillMaxWidth().height(4.dp).background(Color(0xff31415a))) {
                        Spacer(Modifier.fillMaxWidth(u.hp.toFloat()/u.maxHp).fillMaxHeight().background(side(i)))
                        if (u.shield>0) Spacer(Modifier.align(Alignment.CenterEnd).fillMaxWidth(min(.4f,u.shield/200f))
                            .fillMaxHeight().background(Color(0xff7be7fc)))
                    }
                    Label(status, col = if(u.reload>0 || u.stun>0) Coral else if(last!=null) side(i) else muted,size=11)
                    if (expanded) {
                        val reserve=frame.field?.reserve?.getOrNull(i)
                        Label(if (tide) "${u.hp}  /  ${u.resource} MP" else if (reserve!=null)
                            "${u.hp}+${u.shield}   ·  ${u.resource}/$reserve" else "${u.hp} HP  ·  ${u.resource} ammo",col=muted,size=11)
                    }
                }
                val build=frame.field?.builds?.getOrNull(i)
                if (build!=null) GearStrip(build,if (expanded) 16 else 11)
                else if (frame.field?.spent?.isNotEmpty()==true) {
                    Column(horizontalAlignment=Alignment.CenterHorizontally) {
                        LoadoutIcon(gear,u.gun.ordinal,if (expanded) 33 else 24)
                        if (expanded) Label(frame.field.tool(i).kind.name,col=if (frame.field.spent[i]) muted else Mint,size=10)
                    }
                }
                else if(expanded || !tide) LoadoutIcon(gear,if(tide) i+5 else u.gun.ordinal,if(expanded) 40 else 27)
            }
        }
    }
}

@Composable
private fun PlayerInspector(vm: Manager, id: Int, p: Player, game: Sport, sprites: ImageBitmap, revision: Int,
                            frame: Frame, scene: Scene, t: Float, close: ()->Unit, pov:()->Unit, follow: ()->Unit) {
    val u = frame.units[id]
    val tide = game == Sport.TIDE
    val gun = u.gun
    Dialog(onDismissRequest = close) {
        Column(Modifier.background(Navy,cut).verticalScroll(rememberScrollState()).padding(14.dp),gap) {
            Row(verticalAlignment=Alignment.CenterVertically) {
                Portrait(sprites,id+if(tide) 0 else 12,Modifier.size(75.dp),frame.field,4)
                Column(Modifier.weight(1f)) {
                    Heading(frame.field?.alias(game,id) ?: Arsenal.name(game,id),22,side(id))
                    Label("${game.roles[id%6]}  ·  ${u.kills}/${u.deaths}/${u.assists}",col=muted)
                    Label(p.handle,Modifier.clickable { close(); vm.player=p }.padding(vertical=6.dp), Mint,16)
                }
            }
            Label("${u.hp}/${u.maxHp} HP    +${u.shield} shield    " +
                if(tide) "${u.resource} mana" else "${u.resource}/${gun.capacity} ammo")
            if (tide) {
                frame.field?.builds?.getOrNull(id)?.let { BuildDetails(it) }
                val kit = frame.field?.kit(id) ?: Arsenal.heroes[id]
                Small(kit.passive,color=muted)
                frame.field?.draft?.getOrNull(id)?.let { picked ->
                    Small(Cast.heroes[picked].specialty,color=Mint)
                }
                if (frame.field!=null) Label(if (frame.field.draft.getOrNull(id)?.let { Cast.heroes[it].reach>2 } ?: (id%6 in 2..4)) "Ranged basic attack" else "Melee · contact only",col=Mint)
                kit.skills.forEachIndexed { j, art ->
                    val cast = scene.casts.firstOrNull { it.from==id && it.name==art.title && it.tick<=t }
                    Row(Modifier.fillMaxWidth().background(slate).padding(6.dp),
                        verticalAlignment=Alignment.CenterVertically) {
                        Label(if(j==3) "ULT" else "S${j+1}",Modifier.width(34.dp),if(j==3) Coral else Mint)
                        Column(Modifier.weight(1f)) {
                            Label(art.title)
                            Label("${art.kind}   ·   ${art.power} power",col=muted,size=11)
                        }
                        Label(if (cast != null) "CAST" else if (j==3) "40 MP" else "20 MP",col=muted)
                    }
                }
            } else {
                if (revision>=10) {
                    ActionButton("First-person POV",Modifier.testTag("eyes")) { pov() }
                    val status=if (frame.field!!.spent[id]) "Spent" else "Ready"
                    Small("Operative ability · $status   /   Reserve ${frame.field.reserve[id]}",color=muted)
                }
                LoadoutIcon(requireNotNull(vm.book).gear.asImageBitmap(),gun.ordinal,112)
                val load=frame.field?.loads?.getOrNull(id)
                val model=load?.model?.takeIf { it.gun==gun }
                if (load!=null) {
                    Small(load.label,color=Mint)
                    if (revision>=18) {
                        val panel=frame.field?.cover?.firstOrNull { it.owner==id }
                        if (panel!=null) Small("${panel.label}   ·   ${panel.life}/${panel.max} cover   ·   " +
                            if (panel.carried) "Carried" else "Placed",color=muted)
                        load.guard?.let { Small(it.description,color=muted) }
                    }
                    val op=Cast.operatives[frame.field!!.draft[id]]
                    Small(op.actions.joinToString("  ·  ") { it.title },color=muted)
                }
                Heading(model?.name ?: gun.title,18,Color.White)
                Label("${model?.damage ?: gun.damage} damage × ${gun.burst}   ·   ${(model?.interval ?: gun.interval)*.25f}s interval")
                Label("Magazine ${gun.capacity}   ·   Reload ${(model?.reload ?: gun.reload)*.25f}s   ·   Range ${model?.range ?: gun.range}")
                val tool=frame.field?.tool(id) ?: Arsenal.tools[id]
                Label("${tool.title}   /   ${tool.kind}",col=Mint)
                Small(when (tool.kind) {
                    Effect.DRONE -> if (frame.field!=null) "Helps the squad aim at visible opponents." else "Scans for the team, overcoming smoke and improving accuracy."
                    Effect.SMOKE -> if (frame.field!=null) "Blocks sight and gunfire across the cloud for both sides." else "Conceals nearby allies. A scan can reveal them."
                    Effect.SHIELD -> if (id%6==5 && revision>=5) "Protects a teammate and adds 20 shield to nearby allies in sight."
                        else "Protects a vulnerable teammate before the next volley."
                    Effect.FRAG -> "Deals blast damage to the target and nearby enemies."
                    else -> "Interrupts a target's movement and attacks."
                },color=muted)
            }
            Row(Modifier.fillMaxWidth(),Arrangement.SpaceEvenly) {
                ActionButton("Follow",Modifier.testTag("follow")) { follow() }
                TextButton(close) { Label("Close") }
            }
        }
    }
}

@Composable
internal fun Broadcast(vm: Manager, s: Session, m: Match, art: ArtBook) {
    val g = m.score.fixture.game
    val tide = g == Sport.TIDE
    val players = remember { m.lineup(s.world) }
    val painter = remember { PixelStage(art,tide,players) }
    val sprites = remember { art.sprites.asImageBitmap() }
    val gear = remember { art.gear.asImageBitmap() }
    val spatial=m.score.version>=4
    val terrain=m.scenes.first().frames.first().field?.terrain
    val centerX=(terrain?.width ?: Battlefield.WIDTH)/2f
    val centerY=(terrain?.height ?: Battlefield.HEIGHT)/2f
    var panX by rememberSaveable { mutableFloatStateOf(centerX) }
    var panY by rememberSaveable { mutableFloatStateOf(centerY) }
    var vision by rememberSaveable { mutableIntStateOf(-1) }
    var part by rememberSaveable { mutableIntStateOf(0) }
    var t by rememberSaveable { mutableFloatStateOf(if(vm.autoplay) 0f else if (spatial) (if (tide) 19.5f else 12.4f).coerceAtMost(m.scenes.first().frames.lastIndex.toFloat()) else if(tide) 5.8f else 8.9f) }
    var playing by rememberSaveable { mutableStateOf(vm.autoplay) }
    var speed by rememberSaveable { mutableFloatStateOf(1f) }
    var zoom by rememberSaveable { mutableFloatStateOf(1f) }
    var focus by rememberSaveable { mutableIntStateOf(-1) }
    var pov by rememberSaveable { mutableIntStateOf(-1) }
    val firstPerson=if (pov>=0 && art.hands!=null) remember(art) { Visor(art,players) } else null
    var autoCam by rememberSaveable { mutableStateOf(false) }
    var equipment by rememberSaveable { mutableStateOf(false) }
    var objectives by rememberSaveable { mutableStateOf(false) }
    var inspect by rememberSaveable { mutableIntStateOf(-1) }
    var characters by rememberSaveable { mutableStateOf(false) }
    var names by rememberSaveable { mutableStateOf(true) }
    var detailed by rememberSaveable { mutableStateOf(true) }
    var sight by rememberSaveable { mutableStateOf(false) }
    var full by rememberSaveable { mutableStateOf(false) }
    var studio by rememberSaveable { mutableStateOf(false) }
    var lens by rememberSaveable { mutableStateOf("auto") }
    var studioPan by remember { mutableStateOf(StudioPan()) }
    var rotation by rememberSaveable { mutableIntStateOf(7) } // diagonal, one tap back to north
    var quality by rememberSaveable { mutableIntStateOf(1) }
    var fps by rememberSaveable { mutableIntStateOf(30) }
    var scale by rememberSaveable { mutableFloatStateOf(1f) }
    var lettering by rememberSaveable { mutableFloatStateOf(1f) }
    var effects by rememberSaveable { mutableFloatStateOf(.85f) }
    var contrast by rememberSaveable { mutableStateOf(false) }
    var outlines by rememberSaveable { mutableStateOf(true) }
    var subject by rememberSaveable { mutableIntStateOf(0) }
    var objective by rememberSaveable { mutableIntStateOf(0) }
    var studioError by remember { mutableStateOf<String?>(null) }
    val scene = m.scenes[part]
    val dimensional=studio && pov<0
    val modelling=dimensional && focus<0 && !autoCam && (lens=="model" || lens=="pose")
    val modelId=if(vision<0) subject else vision*6+subject%6
    val immersive=dimensional && !tide && focus<0 && !autoCam && (lens=="first" || lens=="third")
    var loading by remember(part,dimensional) { mutableStateOf(dimensional) }
    val director=if (spatial && autoCam) remember(part) { Director(scene) } else null
    val end = scene.frames.lastIndex
    val atEnd = part == m.scenes.lastIndex && t>=end
    val frame = scene.frames[min(end,t.toInt())]
    val bomb=if(!tide && frame.field?.district!=null) scene.bombStatus(frame) else null
    val bombAgent=bomb?.actor(frame,if(pov>=0) pov/6 else if(immersive) subject/6 else vision) ?: -1
    val lifecycle = LocalLifecycleOwner.current
    val blocked = dimensional && loading || equipment || objectives || inspect >= 0 || vm.club != null || vm.player != null
    LaunchedEffect(playing,blocked,speed,lifecycle) {
        if (playing && !blocked) lifecycle.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            var prev = withFrameNanos { it }
            while (playing) {
                val now = withFrameNanos { it }
                val dt = ((now-prev)*1e-9f).coerceIn(0f,.12f)
                prev=now
                val max = m.scenes[part].frames.lastIndex
                t += dt*4f*speed
                if (t >= max + (if (spatial && tide && part<m.scenes.lastIndex) 0f else 4f)) {
                    if (part == m.scenes.lastIndex) { playing=false; t=max+2f }
                    else { t=0f;part++ }
                }
            }
        }
    }
    fun whole() { studioPan=StudioPan(); rotation=7; lens="map"; pov=-1; autoCam=false; focus=-1; zoom=1f; panX=centerX; panY=centerY }
    fun watchAgent(view:String,next:Boolean=false) {
        val selected=when {
            focus>=0 -> focus
            immersive -> subject
            else -> frame.units.indices.firstOrNull { frame.units[it].hp>0 && frame.units[it].focus>=0 &&
                (vision<0 || it/6==vision) } ?: (if(vision<0) scene.attack else vision)*6
        }
        val offset=if(next) 1 else 0
        subject=(offset until offset+12).map { (selected+it)%12 }.firstOrNull {
            frame.units[it].hp>0 && (vision<0 || it/6==vision)
        } ?: selected
        whole()
        lens=view
    }
    fun enterPov(id:Int) { whole(); pov=id; inspect=-1 }
    fun cyclePov() {
        for (j in 1..12) {
            val other=(pov+j)%12
            if (frame.units[other].hp>0) { pov=other; return }
        }
    }
    BackHandler { if (modelling || immersive || pov>=0 || spatial && zoom>1f) whole() else if(full) full=false else vm.closeShow() }
    fun jump(index: Int, at: Float = 0f) { playing=false;part=index;t=at }
    val label = if (m.score.fixture.practice.isNotEmpty()) "Practice" else if (spatial) (if (tide) "WAVE" else art.district?.title ?: "ROUND") else if(tide) listOf("TOP","MID","BOT","RIVER")[scene.zone] else if(scene.zone==0) "SITE A" else "SITE B"
    val action = scene.casts.lastOrNull { it.tick<=t && it.type!=Effect.FIRE && t-it.tick<3 }
        ?: scene.casts.lastOrNull { it.tick<=t }
    val detail = when {
        t >= end -> scene.outcome
        action == null -> if (tide) "Lane approach" else "Approach"
        else -> players[action.from].handle+"   /   "+action.name +
            (if(action.shotLabel.isEmpty()) "" else " · "+action.shotLabel) +
            (if (action.lethal) "   ×   "+players[action.to].handle else "")
    }
    BoxWithConstraints(Modifier.fillMaxSize().background(Navy).testTag("playback")) {
        val broad = maxWidth>=700.dp
        val optionWidth=(maxWidth-590.dp).coerceAtLeast(308.dp)
        val wide = maxWidth>=700.dp && maxWidth > maxHeight*1.34f
        val roomy = !wide && maxHeight >= 760.dp
        val board = if (wide && spatial && zoom==1f)
            ((maxWidth-(maxHeight-112.dp)*1.35f)/2).coerceIn(128.dp,maxWidth*.29f)
            else (maxWidth*.155f).coerceIn(110.dp,154.dp)
        val fieldHeight = if (wide) (maxHeight-112.dp).coerceAtMost(maxWidth*.54f)
            else if (spatial) (maxWidth*.742f).coerceAtMost((maxHeight-120.dp)*.625f)
            else (maxWidth*.534f).coerceAtMost((maxHeight-115.dp)*.59f)
        @Composable fun Field(mod: Modifier) {
            Box(mod,contentAlignment=Alignment.Center) {
                val gestures=if (firstPerson!=null) Modifier.clickable { cyclePov() }
                    else if (!spatial) Modifier else Modifier.pointerInput(painter) {
                    detectTapGestures(onTap={ spot ->
                        val (x,y)=painter.locate(spot.x,spot.y,size.width,size.height)
                        autoCam=false
                        focus=-1
                        panX=x
                        panY=y
                        if (zoom==1f) zoom=2.45f
                    })
                }.pointerInput(painter) {
                    detectTransformGestures { center,pan,factor,_ ->
                        val (x,y)=if (zoom==1f) painter.locate(center.x,center.y,size.width,size.height)
                            else painter.pan(pan.x,pan.y)
                        autoCam=false
                        zoom=(zoom*factor).coerceIn(1f,4f)
                        if (zoom==1f) whole() else { panX=x; panY=y; focus=-1 }
                    }
                }
                if(dimensional) {
                    val mode=when {
                        focus>=0 -> "follow"
                        autoCam -> "auto"
                        else -> lens
                    }
                    StudioSurface(scene,players,t,mode,if(modelling) modelId else if(immersive) subject else if(focus>=0) focus else objective,
                        vision,zoom,studioPan,rotation,quality,fps,scale,lettering,effects,names,characters,
                        sight,outlines,contrast,detailed) { problem ->
                        loading=false
                        if(problem!=null) { studio=false; studioError=problem }
                    }
                    if(mode=="map" || mode=="free") {
                        // Keep the pointer target stable during a pinch. Compose owns the
                        // lens so pause, playback and WebView updates cannot undo a gesture.
                        Box(Modifier.matchParentSize().testTag("map-gestures").pointerInput(Unit) {
                            detectTapGestures { spot ->
                                val next=if(zoom<=1f) 3.4f else 1f
                                studioPan=studioPan.at(zoom,next,spot.x/size.width,spot.y/size.height,0f,0f)
                                zoom=next
                                lens=if(next==1f) "map" else "free"
                            }
                        }.pointerInput(Unit) {
                            detectTransformGestures { center,pan,factor,_ ->
                                val next=(zoom*factor).coerceIn(1f,11f)
                                studioPan=studioPan.at(zoom,next,center.x/size.width,center.y/size.height,
                                    pan.x/size.width,pan.y/size.height)
                                zoom=next
                                lens=if(next==1f) "map" else "free"
                            }
                        })
                    }
                } else Canvas(Modifier.fillMaxSize().testTag("arena").then(gestures)) {
                    if (firstPerson!=null) {
                        drawIntoCanvas {
                            val c=it.nativeCanvas
                            // In tall expanded mode use the spare space for the selected team's view.
                            val split=size.height>size.width
                            val h=if (split) size.width*.80f else size.height
                            firstPerson.render(c,size.width,h,scene,t,pov)
                            if (split) {
                                c.save()
                                c.translate(0f,h)
                                painter.render(c,size.width,size.height-h,scene,t,pov,1f,names,sight,vision=pov/6,characters=characters,showMeter=false)
                                c.restore()
                            }
                        }
                        return@Canvas
                    }
                    val shot=director?.at(t)
                    drawIntoCanvas { painter.render(it.nativeCanvas,size.width,size.height,scene,t,focus,zoom,names,sight,
                        shot?.x ?: panX,shot?.y ?: panY,vision,characters) }
                }
                studioError?.let { reason ->
                    Text(reason,Modifier.align(Alignment.TopCenter).background(Navy).clickable { studioError=null }.padding(8.dp),color=Color.White)
                }
                if (atEnd) {
                    val club=s.world.club(m.score.winner)
                    Row(Modifier.align(Alignment.BottomCenter).testTag("winner").background(Navy.copy(.92f),cut)
                        .clickable { vm.club=club.id }.padding(8.dp),gap,Alignment.CenterVertically) {
                        Crest(club)
                        Label(club.name+"  ·  WINNER",col=Mint,size=16)
                    }
                }
            }
        }
        @Composable fun Squad(n:Int,mod:Modifier) {
            SideBoard(n,players,frame,sprites,tide,focus,mod,gear,roomy && (!broad || maxHeight>=920.dp) || wide && board>=200.dp,scene,t.toInt(),if(pov>=0) pov/6 else if(immersive) subject/6 else vision) { inspect=it }
        }
        @Composable fun ButtonLabel(value:String,tag:String,run:()->Unit) {
            Box(Modifier.heightIn(min=38.dp).testTag(tag).clickable(onClick=run).padding(horizontal=if(wide) 5.dp else 8.dp),
                Alignment.Center) { Label(value,size=14) }
        }
        @Composable fun ViewOptions(mod:Modifier) {
            if (spatial) {
                val field=frame.field!!
                Row(mod.background(Navy).height(32.dp),
                    verticalAlignment=Alignment.CenterVertically) {
                    Box(Modifier.weight(1f).fillMaxHeight().background(Mint.copy(.11f)).testTag("whole")
                        .clickable { if (dimensional || pov>=0 || zoom>1) whole() else zoom=2.45f }, Alignment.Center) {
                        Label(if (dimensional || pov>=0 || zoom>1) "Whole map" else "Zoom in",col=Mint,size=13)
                    }
                    val site='A'+field.pad
                    val call=when(bomb) {
                        null -> if(tide || frame.fuse>=0) field.call else "$site  ·  "+field.call
                        BombStatus.CARRIED -> if(vision<0) "$site  ·  "+field.call else field.call
                        BombStatus.DEFUSING -> if(bombAgent>=0) "$site · Defusing ${frame.cut}/6" else "$site · Bomb planted"
                        BombStatus.PLANTING -> if(bombAgent>=0) "$site · Planting ${field.ready}/4" else "In play"
                        BombStatus.PLANTED, BombStatus.DEFUSED, BombStatus.EXPLODED -> "$site · ${bomb.label}"
                        else -> bomb.label
                    }
                    if (field.captures.isNotEmpty() || field.district!=null) {
                        Box(Modifier.weight(1.45f).fillMaxHeight().testTag("objectives")
                            .clickable { objectives=true },Alignment.Center) {
                            Label("$call  ›",size=12)
                        }
                    } else Label(call, Modifier.weight(1.45f),size=12)
                    Box(Modifier.weight(1f).fillMaxHeight().background(slate).testTag("vision")
                        .clickable { if (immersive) watchAgent(lens,true) else if (pov>=0) cyclePov() else { if (autoCam) whole(); vision=if (vision==1) -1 else vision+1 } },Alignment.Center) {
                        Label(if (immersive) "Next agent" else if (pov>=0) "Next POV" else when(vision) { 0->if(dimensional) "Team 1 vision" else "Mint vision"; 1->if(dimensional) "Team 2 vision" else "Coral vision"; else->"All vision" },
                            col=if (vision<0) Color.White else side(vision*6))
                    }
                }
            }
        }
        @Composable fun AutoCamera() {
            if (spatial) ButtonLabel(if (autoCam) "Auto ✓" else "Auto cam","director") {
                if (autoCam) whole() else {
                    pov=-1
                    vision=-1
                    focus=-1
                    zoom=if(dimensional) 1f else if (art.district==null) 2.1f else 2.75f
                    autoCam=true
                }
            }
        }
        @Composable fun Controls() {
            if (!wide) ViewOptions(Modifier.fillMaxWidth())
            Row(Modifier.fillMaxWidth().height(32.dp).background(slate).padding(horizontal=6.dp),
                verticalAlignment=Alignment.CenterVertically) {
                Label("$label  ${part+1}/${m.scenes.size}",col=Mint,size=12)
                Slider(t.coerceAtMost(end.toFloat()),{ if(modelling) lens="pose"; jump(part,it) },Modifier.weight(1f).padding(horizontal=6.dp)
                    .testTag("timeline"),valueRange=0f..end.toFloat(),
                    colors=SliderDefaults.colors(thumbColor=Mint,activeTrackColor=Mint,inactiveTrackColor=Navy))
                Label(detail,Modifier.weight(1.3f).clickable(enabled=action!=null) {
                    action?.let { inspect=it.from }
                },size=12)
            }
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal=2.dp),
                verticalAlignment=Alignment.CenterVertically) {
                ButtonLabel("Prev","prev") { jump(max(0,part-1)) }
                Box(Modifier.padding(horizontal=2.dp).background(Mint,cut).testTag("play").clickable {
                    if(modelling) lens="pose"
                    if(atEnd) jump(0)
                    playing=!playing
                }.padding(12.dp,7.dp)) { Label(if(playing) "Pause" else "Play",col=Navy,size=14) }
                if (m.score.version>=21) ButtonLabel(if(dimensional) "Exit 3D" else "3D","studio") {
                    studioError=null
                    val activate=!dimensional
                    whole()
                    studio=activate
                    if (activate) { lens="auto"; characters=true }
                }
                if(dimensional) {
                    if(!tide) {
                        ButtonLabel(if(immersive && lens=="first") "First person ✓" else "First person","studio-first") { watchAgent("first") }
                        ButtonLabel(if(immersive && lens=="third") "Third person ✓" else "Third person","studio-third") { watchAgent("third") }
                    }
                    ButtonLabel("Camera · ${if(focus>=0) "follow" else if(autoCam) "auto" else lens}","camera-mode") {
                        val modes=listOf("map","auto","fight","objective","free","lineup")
                        val next=if(focus>=0) 0 else (modes.indexOf(if(autoCam) "auto" else lens)+1)%modes.size
                        whole()
                        lens=modes[next]
                        if(lens=="free") zoom=2f
                    }
                    ButtonLabel(if(modelling) "Back to map" else "Model","show-model") {
                        if(modelling) whole() else {
                            subject=if(focus>=0) focus else subject
                            if(vision>=0) subject=vision*6+subject%6
                            playing=false
                            whole()
                            rotation=0
                            lens="model"
                        }
                    }
                    if(modelling) {
                        ButtonLabel(if(lens=="model") "Match pose" else "Stand","model-pose") {
                            if(lens=="model") lens="pose" else { playing=false; lens="model" }
                        }
                        if(remember(part,modelId) { scene.nextModelAction(modelId,0f)!=null }) {
                            ButtonLabel("Next action","next-model-action") {
                                scene.nextModelAction(modelId,t.coerceAtMost(end.toFloat()))?.let {
                                    lens="pose"
                                    jump(part,it)
                                }
                            }
                        } else Label("No actions in this chapter",col=muted,size=12)
                        ButtonLabel("Next model","next-model") {
                            subject=if(vision<0) (subject+1)%12 else vision*6+(subject+1)%6
                        }
                        ButtonLabel(if(zoom>1.2f) "Full body" else "Close up","model-zoom") {
                            zoom=if(zoom>1.2f) 1f else 2f
                        }
                    }
                    if(lens=="objective") ButtonLabel(if(tide) "Next pit" else "Next site","cycle-site") { objective++ }
                    if(!immersive) ButtonLabel("Rotate","rotate") { studioPan=StudioPan(); rotation=(rotation+1)%8 }
                    ButtonLabel("Size ${(scale*100).toInt()}%","models") { scale=if(scale>=1.25f) .75f else scale+.25f }
                    ButtonLabel(listOf("Low","Medium","High","Ultra")[quality],"quality") { quality=(quality+1)%4 }
                    ButtonLabel("$fps fps","fps") { fps=90-fps }
                    ButtonLabel(if(contrast) "Teal / gold" else "Blue / red","contrast") { contrast=!contrast }
                    ButtonLabel(if(outlines) "Outlines ✓" else "Outlines","outline") { outlines=!outlines }
                    ButtonLabel("Type ${(lettering*100).toInt()}%","tag-size") { lettering=if(lettering>=1.5f) 1f else lettering+.25f }
                    ButtonLabel("Effects ${(effects*100).toInt()}%","fx") { effects=when(effects){ 1f->.45f; .45f->.85f; else->1f } }
                }
                if (m.score.version>=9) ButtonLabel(if (tide) "Builds" else "Gear","show-gear") {
                    equipment=true
                }
                if (art.hands!=null) ButtonLabel(if (pov>=0) "Map" else "POV","pov") {
                    if (pov>=0) whole() else enterPov(if (focus>=0) focus else
                        frame.units.indices.firstOrNull { it/6==scene.attack && frame.units[it].hp>0 } ?: 0)
                }
                if (!wide) AutoCamera()
                ButtonLabel("Next","step") { if (part==m.scenes.lastIndex) jump(part,end+1f) else jump(part+1) }
                ButtonLabel(if(speed==.5f) "½×" else "${speed.toInt()}×","speed") {
                    speed=if(speed==4f) .5f else speed*2
                }
                ButtonLabel("End","end") { jump(m.scenes.lastIndex,m.scenes.last().frames.lastIndex+.7f) }
                ButtonLabel(if (focus>=0) "Unfollow" else if(zoom==1f) "Zoom +" else "Zoom −","zoom") {
                    if (immersive || pov>=0 || focus>=0 || zoom>1f) whole()
                    else if(dimensional) { whole(); lens="free"; zoom=2.3f }
                    else zoom=if (spatial) 2.3f else 1.5f
                }
                ButtonLabel(if (full) "Panels" else "Expand","expand") { full=!full }
                if(dimensional) ButtonLabel(if(detailed) "Names only" else "Show actions","detail-tags") {
                    detailed=!detailed
                    names=true
                }
                ButtonLabel(if (names) "Hide tags" else "Show tags","labels") { names=!names }
                if(m.score.version>=15) ButtonLabel(if(characters) "Player tags" else if(tide) "Hero tags" else "Agent tags","characters") {
                    characters=!characters
                    names=true
                }
                ButtonLabel(if (sight) "Hide aim" else "Show aim","sight") { sight=!sight }
                if (wide) {
                    ViewOptions(Modifier.width(optionWidth))
                    AutoCamera()
                }
            }
        }
        Column(Modifier.fillMaxSize()) {
            Readout(vm,s,m,scene,frame,t,broad)
            if (wide) {
                Row(Modifier.fillMaxWidth().weight(1f),verticalAlignment=Alignment.CenterVertically) {
                    if(!full) Squad(0,Modifier.width(board).height(fieldHeight.coerceAtLeast(216.dp)))
                    Field(Modifier.weight(1f).fillMaxHeight())
                    if(!full) Squad(1,Modifier.width(board).height(fieldHeight.coerceAtLeast(216.dp)))
                }
            } else Field(if (full) Modifier.weight(1f).fillMaxWidth() else Modifier.height(fieldHeight).fillMaxWidth())
            Controls()
            if (!wide && !full) {
                if (roomy && !broad) {
                    val feed = scene.casts.lastOrNull { it.tick<=t && it.lethal }
                    Row(Modifier.fillMaxWidth().height(36.dp).background(slate),
                        Arrangement.SpaceEvenly,Alignment.CenterVertically) {
                        if (feed != null) {
                            Label(players[feed.from].handle,Modifier.clickable { inspect=feed.from },side(feed.from))
                            Label(feed.name,col=muted)
                            Label(players[feed.to].handle,Modifier.clickable { inspect=feed.to },side(feed.to))
                        } else Label("Tap a player to inspect their kit or follow them",col=muted)
                    }
                }
                Row(Modifier.weight(1f).fillMaxWidth()) {
                    Squad(0,Modifier.weight(1f).fillMaxHeight())
                    Squad(1,Modifier.weight(1f).fillMaxHeight())
                }
            }
        }
    }
    if (equipment) EquipmentBoard(vm,s,m,players,frame,sprites,gear,scene,t.toInt(),{ equipment=false }) {
        equipment=false
        inspect=it
    }
    if (objectives) frame.field?.let { field ->
        Dialog(onDismissRequest={ objectives=false }) {
            Column(Modifier.background(Navy,cut).verticalScroll(rememberScrollState()).padding(14.dp),gap) {
                val district=field.district
                if (district!=null) {
                    Heading("${district.title} · ${district.exits} sites",20,Color.White)
                    Small(district.briefing,color=Color.White)
                    val detail=when {
                        bombAgent>=0 -> "${field.alias(Sport.WIRE,bombAgent)} · ${bomb?.label}"
                        bomb==BombStatus.DEFUSING -> "Bomb planted"
                        bomb==BombStatus.PLANTING || bomb==BombStatus.CARRIED -> "In play"
                        else -> bomb?.label ?: field.call
                    }
                    Label(if(vision<0 || frame.fuse>=0) "Site ${'A'+field.pad} · $detail" else detail,col=Mint)
                    val report=when {
                        bomb==BombStatus.DEFUSED || bomb==BombStatus.EXPLODED || bomb==BombStatus.ENDED -> bomb.label
                        frame.fuse>=0 -> "Plant confirmed at ${'A'+field.pad}"
                        field.contact>=0 -> "Contact near ${'A'+field.contact}"
                        else -> "No recent contact near a site"
                    }
                    Small("Defence · $report",color=muted)
                    if(field.moves.isNotEmpty()) {
                        if(m.score.version>=32 && vision<0) {
                        val shots=scene.casts.filter { it.tick<=t && it.volley!=null && it.lethal }
                        Small("Gun kills ${shots.size}   ·   Headshots ${shots.count { it.volley?.lastHead==true }}   ·   One-taps ${shots.count { it.volley?.oneTap==true }}",color=Color.White)
                    }
                    if(m.score.version>=24) {
                            Small("Footsteps and gunfire give a short bearing. The listener can hold that angle. Walls and smoke still block shots.",color=muted)
                            Small("Cover ally protects a vulnerable teammate. Trade follows a recent elimination. Set up, Flash entry and Smoke flank show linked abilities.",color=Color.White)
                        }
                        Small("Aim lines show the corner each Operative is checking. Two rifles pressing the same target from separate angles can set up a crossfire.",color=muted)
                        for(side in 0..1) {
                            Label(if(side==scene.attack) "Attacking" else "Defending",col=if(side==0) Mint else Coral)
                            for(i in side*6 until side*6+6) if(frame.units[i].hp>0) {
                                val unit=frame.units[i]
                                val job=when {
                                    unit.stun>0 -> "Blinded"
                                    bombAgent==i -> bomb?.label ?: "Bomb"
                                    unit.reload>0 -> "Reload"
                                    field.moves[i]!=Entry.MOVE -> field.moves[i].title
                                    unit.focus>=0 -> "Contact"
                                    else -> "On route or holding"
                                }
                                Small(field.alias(Sport.WIRE,i)+" · "+job,color=Color.White)
                            }
                        }
                    }
                    Small("Plant 1s   /   Fuse ${district.relayTicks(m.score.version)/4f}s   /   Defuse 1.5s",color=Color.White)
                } else {
                    Heading(field.basin.title+" · River & jungle",20,Color.White)
                    if(field.riverlands) Small("Flame buffs boost attacks. Blue buffs restore mana. An eye marks a ward. A crossed eye means a sweep has blocked its vision.",color=muted)
                    field.tideState?.let { s ->
                        Label("${if(s.night) "Night" else "Day"} · ${s.weather.title} · ${s.river.title}",col=Mint)
                        Small(s.weather.rule+" "+s.river.rule,color=Color.White)
                        if(s.broken) Small("Cinders opened permanent shortcuts through both jungle banks.",color=Mint)
                        Small("28s day / 22s night. At night sight shrinks, melee minions hit harder and monsters resist damage and strike harder. Ward reach now ${if(s.wardRange==25) 5 else 3} tiles.",color=muted)
                        if(m.score.version>=23) {
                            Small("New waves every 7s. Clock rings warn of pit attacks. Avoid the shaded ground or stand in the clear eye.",color=Color.White)
                            for(warning in s.warnings) Label(warning.pattern.title+" · "+(warning.left*.25f)+"s",col=Coral)
                            Small("Steals ${s.steals}   ·   Wards cleared ${s.denied}   ·   Ambushes ${s.ambushes}",color=Mint)
                            Small("Support and Roamer disable enemy wards with the first hit and destroy them on the second. A lined-out eye has no vision.",color=muted)
                        }
                        Small("Pits recover when left alone. Subjugate can finish through night resistance.",color=muted)
                    }
                    if (m.score.version>=15) Small(field.basin.notes+" A blue shield on the health bar marks backdoor protection.",color=muted)
                    if (m.score.version>=11) {
                        val timers=if (m.score.version>=13) "0:22 and 0:27" else "0:28 and 0:33"
                        Small("Buffs 0:06   /   Camps 0:08   /   Pits $timers",color=Color.White)
                        if (m.score.version>=13) Small("Without a nearby wave, structures resist 80% of hero damage. Attacking an enemy under their turret draws escalating shots.",color=muted)
                        Small("CS counts lane minions finished by that hero. Last hits pay gold and every six add a level.",color=muted)
                    }
                }
                for ((side,order) in listOf(m.score.planA,m.score.planB).withIndex()) {
                    val team=if (side==0) "Mint" else "Coral"
                    val role=if (tide) "" else if (scene.attack==side) " attack" else " defence"
                    val priority=if (tide) listOf("Top","Mid","Bot").getOrNull(order.focus)
                        else order.focus.takeIf { it in 0 until (district?.exits ?: 0) }?.let { "Site "+('A'+it) }
                    Label("$team$role · ${order.plan.label} · ${priority ?: "Auto"}",col=if (side==0) Mint else Coral)
                    field.tideState?.let { s ->
                        if(s.raids[side]>=0) Label("Jungle invasion · jungler and roamer",col=Mint)
                        Small((0..2).joinToString("   /   ") { listOf("Top","Mid","Bot")[it]+" "+s.lanes[3*side+it].title },color=Color.White)
                    }
                    if (!tide) Small(order.plan.note(g),color=muted)
                    else if (field.jobs.isNotEmpty()) for (r in if (m.score.version>=11) (0..5) else listOf(1,5)) {
                        val id=side*6+r
                        val job=field.jobs[id]
                        val task=when {
                            frame.units[id].hp==0 -> "Respawning"
                            job in 0..2 -> listOf("Top","Mid","Bot")[job]
                            else -> field.pieces.firstOrNull { it.lane==job && it.creature!=null }?.creature?.title ?: "Regroup"
                        }
                        val cs=field.builds.getOrNull(id)?.cs ?: -1
                        val line=if (cs<0) task else "$task  ·  $cs CS"
                        Small("${g.roles[r]}   →   $line",color=muted)
                    }
                }
                for (obj in field.pieces.filter { it.kind==Piece.LEVIATHAN }) {
                    val index=if (obj.lane==3) 0 else 1
                    val location=if (index==0) "Northwest" else "Southeast"
                    val creature=requireNotNull(obj.creature)
                    val status=if (obj.hp>0) "${obj.hp} HP" else "in ${(obj.readyIn+3)/4}s"
                    Label("$location · ${creature.title} · $status",col=Color(creature.color))
                    Small(creature.reward,color=Color.White)
                    Label("Captures     Mint ${field.captures[index]}   /   Coral ${field.captures[index+2]}",col=muted)
                }
                if (tide) for (creature in field.pieces.filter { it.kind==Piece.CAMP }.mapNotNull { it.creature }.distinct()) {
                    Label(creature.title,col=Color(creature.color))
                    Small(creature.reward,color=muted)
                }
                TextButton({ objectives=false },Modifier.testTag("dismiss-objectives")) { Label("Close") }
            }
        }
    }
    if(inspect>=0) PlayerInspector(vm,inspect,players[inspect],g,sprites,m.score.version,frame,scene,t,{ inspect=-1 },{ enterPov(inspect) }) {
        pov=-1; autoCam=false; lens="map"; focus=inspect; zoom=if (dimensional) 1f else if (spatial) 2.65f else 1.68f; inspect=-1
    }
}

/** Snapshot of the visible tick. No final match statistics can leak into earlier frames. */
@Composable
private fun EquipmentBoard(vm:Manager,s:Session,match:Match,people:List<Player>,frame:Frame,sprites:ImageBitmap,
                           gear:ImageBitmap,scene:Scene,tick:Int,close:()->Unit,inspect:(Int)->Unit) {
    val field=requireNotNull(frame.field)
    val f=match.score.fixture
    val tide=f.game==Sport.TIDE
    Dialog(onDismissRequest=close,properties=androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth=false)) {
        BoxWithConstraints(Modifier.fillMaxSize().background(Navy).safeDrawingPadding().testTag("equipment-board")) {
            val wide=maxWidth>=740.dp
            val expanded=wide && maxHeight>=710.dp
            val unit=when {
                maxWidth<370.dp || wide && maxWidth<800.dp -> 19
                expanded -> 28
                else -> 24
            }
            @Composable fun TeamSheet(squad:Int,modifier:Modifier) {
                val club=s.world.club(f.club(squad))
                val accent=side(squad*6)
                Column(modifier) {
                    Row(Modifier.fillMaxWidth().background(accent.copy(.12f)).padding(8.dp,6.dp),
                        verticalAlignment=Alignment.CenterVertically) {
                        Crest(club,23)
                        Label(club.name,Modifier.weight(1f).clickable { close(); vm.club=club.id },accent,16)
                        val teamGold=if (squad==0) field.goldA else field.goldB
                        Label(if (tide) "Team  ${teamGold}g" else if (squad==scene.attack) "ATTACK" else "DEFENCE",col=accent)
                    }
                    for (i in squad*6 until squad*6+6) {
                        val u=frame.units[i]
                        val build=field.builds.getOrNull(i)
                        Column(Modifier.fillMaxWidth().background(if(i%2==0) slate else Navy)
                            .testTag("gear-$i").clickable { inspect(i) }.padding(7.dp,5.dp)) {
                            Row(Modifier.fillMaxWidth().heightIn(min=if (expanded) 54.dp else 44.dp),
                                verticalAlignment=Alignment.CenterVertically) {
                                Portrait(sprites,i+if(tide) 0 else 12,Modifier.size(if (expanded) 46.dp else 37.dp),field)
                                Column(Modifier.weight(1f).padding(horizontal=4.dp)) {
                                    Label(people[i].handle,col=if (u.hp<=0) muted else Color.White,size=15)
                                    Label(field.alias(f.game,i),col=accent,size=12)
                                }
                                Column(Modifier.padding(end=6.dp),horizontalAlignment=Alignment.End) {
                                    Label("${u.kills}/${u.deaths}/${u.assists}",size=12)
                                    if (build!=null && build.cs>=0) Label("${build.cs} CS",col=Mint,size=11)
                                    Label(if (build!=null) "${build.gold}g" else "+${u.shield} SH",col=muted,size=12)
                                }
                                if (build!=null) {
                                    for (slot in 0..5) {
                                        val item=build.items.getOrNull(slot)
                                        if (item==null) Spacer(Modifier.size(unit.dp).padding(1.dp).background(Color(0xff25354a)))
                                        else Glyph(item.icon,unit,item.title)
                                    }
                                    Spacer(Modifier.width(7.dp))
                                    for ((index,spell) in build.spells.withIndex()) {
                                        Box(contentAlignment=Alignment.Center) {
                                            val cd=build.ready[index]
                                            Glyph(24+spell.ordinal,unit,spell.title,cd>0)
                                            if (cd>0) Label("${(cd+3)/4}",size=12)
                                            else if (spell==Spell.SUBJUGATE) Label("${build.stage}",Modifier.align(Alignment.BottomEnd)
                                                .background(Navy),Mint,10)
                                        }
                                    }
                                } else {
                                    LoadoutIcon(gear,u.gun.ordinal,unit*2)
                                    Column(Modifier.width(62.dp),horizontalAlignment=Alignment.CenterHorizontally) {
                                        Label(frame.weaponLabel(i),size=12)
                                        Label("${u.resource}/${field.reserve[i]}",col=muted,size=12)
                                    }
                                    Column(Modifier.width(64.dp),horizontalAlignment=Alignment.CenterHorizontally) {
                                        Label(field.tool(i).kind.name,size=12)
                                        if (field.spent[i]) Label("USED",col=muted,size=11)
                                        else Label(if (u.hp>0) "READY" else "OUT",col=accent,size=11)
                                    }
                                }
                            }
                            if (expanded) {
                                Row(Modifier.fillMaxWidth().padding(start=5.dp,end=5.dp,bottom=5.dp),
                                    Arrangement.SpaceBetween) {
                                    Label(f.game.roles[i%6],col=muted,size=13)
                                    Label("${u.hp} / ${u.maxHp} HP",col=if (u.hp==0) Coral else muted)
                                    if (build!=null) {
                                        Label("Lv ${u.level}",col=muted)
                                        Label(build.spells.joinToString("  /  ") { it.title },col=accent)
                                    } else Label(field.tool(i).title,col=accent)
                                }
                                Row(Modifier.fillMaxWidth().padding(bottom=4.dp).height(3.dp).background(Color(0xff31415a))) {
                                    Spacer(Modifier.fillMaxWidth(u.hp.toFloat()/u.maxHp).fillMaxHeight().background(accent))
                                }
                            }
                        }
                    }
                }
            }
            Column {
                Row(Modifier.fillMaxWidth().padding(horizontal=12.dp),verticalAlignment=Alignment.CenterVertically) {
                    val clock=scene.time+tick/4
                    Heading(if(tide) "Builds" else "Gear",21,Color.White)
                    Label(if (tide) String.format(Locale.ROOT,"%02d:%02d",clock/60,clock%60)
                        else "Round ${scene.index}",Modifier.padding(start=12.dp),Mint)
                    Spacer(Modifier.weight(1f))
                    TextButton(close,Modifier.testTag("dismiss-gear")) { Label("Back to match",col=Mint) }
                }
                Label(if(tide) "K/D/A   ·   Unspent gold   ·   Items   /   Spells"
                    else "K/D/A   ·   Shield   ·   Weapon   /   Ammo   /   Ability",
                    Modifier.fillMaxWidth().padding(bottom=10.dp),muted,12)
                Column(Modifier.weight(1f,false).verticalScroll(rememberScrollState())) {
                    if (wide) Row(Modifier.fillMaxWidth(),Arrangement.spacedBy(8.dp)) {
                        TeamSheet(0,Modifier.weight(1f))
                        TeamSheet(1,Modifier.weight(1f))
                    } else {
                        TeamSheet(0,Modifier.fillMaxWidth())
                        TeamSheet(1,Modifier.fillMaxWidth())
                    }
                    Label(if (tide) "Tap any row for purchase history and Spell details"
                        else "Tap any row for weapon stats or first-person POV",
                        Modifier.fillMaxWidth().padding(vertical=10.dp),muted,12)
                }
            }
        }
    }
}
