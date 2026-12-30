package dev.uem.v3

import kotlin.math.*

/** Positions in 600 x 320 world units. Each step is one quarter second of an engagement. */
data class Pose(val x: Int, val y: Int, val hp: Int, val maxHp: Int, val shield: Int, val resource: Int,
                val gun: Gun, val focus: Int, val stun: Int, val smoke: Int, val reload: Int, val scan: Int,
                val kills: Int, val deaths: Int, val assists: Int, val level: Int, val present: Boolean)
data class Frame(val units: List<Pose>, val left: Int, val right: Int, val fuse: Int, val cut: Int,
                 val carrier: Int, val siteX: Int, val siteY: Int, val field: Field? = null)
// The weapon rig can differ from the purchased model after a sidearm switch.
internal fun Frame.weaponLabel(id:Int):String {
    val gun=units[id].gun
    return field?.loads?.getOrNull(id)?.model?.takeIf { it.gun==gun }?.name ?: gun.name
}

data class Strike(val tick: Int, val from: Int, val to: Int, val type: Effect, val name: String,
                  val amount: Int, val absorbed: Int, val lethal: Boolean, val ultimate: Boolean = false, val origin: Int = -1, val impact: Int = -1,
                  val intercepted:Int = 0, val volley:BallisticReport? = null) {
    val shotLabel get()=when {
        volley==null -> ""
        volley.lastHead && lethal && volley.oneTap -> "ONE TAP"
        volley.lastHead && lethal -> "HEADSHOT"
        !lethal && volley.heads>0 -> "HEAD HIT"
        lethal && volley.lastZone!=null -> volley.lastZone.name
        volley.hits==0 && intercepted>0 -> "COVER"
        volley.hits==0 -> "MISS"
        else -> ""
    }
}
// One frame can contain multiple rounds. Intercepted rounds do not count as hits.
data class BallisticReport(val rounds:Int,val hits:Int,val heads:Int,val lastHead:Boolean,val oneTap:Boolean,
                           val lastZone:ContactZone?=null)
data class Scene(val index: Int, val time: Int, val zone: Int, val attack: Int, val frames: List<Frame>,
                 val casts: List<Strike>, val goldA: Int, val goldB: Int, val outcome: String)

internal class UnitState(val id: Int, val skill: Skills) {
    val role = id % 6
    val side = id / 6
    var kills = 0
    var deaths = 0
    var assists = 0
    var level = 1
    var present = true
    var x = 0
    var y = 0
    var row = 0
    var max = 100
    var hp = max
    var shield = 0
    var focus = -1
    var resource = 0
    var gun = Gun.FLICK
    var stun = 0
    var smoke = 0
    var scan = 0
    var reload = 0
    var next = 0
    var spell = 0
    var aide = -1
    val alive get() = present && hp > 0
    fun distance(u: UnitState) = hypot((x-u.x).toDouble(),(y-u.y).toDouble()).toInt()
    fun pose() = Pose(x,y,hp,max,shield,resource,gun,focus,stun,smoke,reload,scan,kills,deaths,assists,level,present)
}

internal class Battle(world: Universe, val f: Fixture, val a: Orders, val b: Orders, val record: Boolean, private val version: Int = 3) {
    private val rng = Rng.derive(world.seed, "arena-v2", f.year, f.week, f.game, f.home, f.away)
    private val tide = f.game == Sport.TIDE
    private val plans = arrayOf(a.plan,b.plan)
    private val units = (world.lineup(f.home,f.game,a) + world.lineup(f.away,f.game,b)).mapIndexed(::UnitState)
    private val beats = mutableListOf<Beat>()
    private val scenes = mutableListOf<Scene>()
    private val frames = mutableListOf<Frame>()
    private val casts = mutableListOf<Strike>()
    private val score = IntArray(2)
    private val money = IntArray(2) { if (tide) 0 else 800 }
    private val pushes = Array(2) { IntArray(3) }
    private val swell = IntArray(2)
    private var encounter = 0
    private var tick = 0
    private var start = 0
    private var zone = 0
    private var attack = 0
    private var fuse = -1
    private var defuse = 0
    private var carrier = -1
    private var siteX = 300
    private var siteY = 160
    private var winner = -1
    private var outcome = ""

    private fun event(action: Action, actor: Int, victim: Int = -1, assist: Int = -1) {
        if (record) beats.add(Beat(start + tick/4, if (tide) 0 else encounter, zone, action,
            actor, victim, assist, score[0], score[1]))
    }
    private fun snap() {
        if (record) frames.add(Frame(units.map { it.pose() },score[0],score[1],fuse,defuse,carrier,siteX,siteY))
    }
    private fun mark(p: UnitState, q: UnitState, e: Effect, name: String, amount: Int = 0,
                     block: Int = 0, lethal: Boolean = false, ult: Boolean = false) {
        if (record) casts.add(Strike(tick,p.id,q.id,e,name,amount,block,lethal,ult))
    }

    fun play(): Match {
        while (winner < 0) {
            encounter++
            start += if (tide) rng.int(33,53) else if (encounter == 1) 0 else tick/4+12
            tick = 0
            zone = if (!tide) rng.int(0,1) else if (encounter % 4 == 0) 3 else rng.int(0,2)
            attack = if (tide) -1 else if (encounter <= 24) (encounter-1)/12 else encounter%2
            if (!tide && encounter == 13) money.fill(800)
            if (!tide && encounter > 24) money.fill(4100)
            fuse = -1; defuse = 0; carrier = -1
            siteX = 300; siteY = 160
            frames.clear(); casts.clear()
            val walletA = money[0]
            val walletB = money[1]
            setup()
            snap()
            val first = rng.int(0,11)
            while (true) {
                tick++
                for (j in 0..11) {
                    val p = units[(first + j*5 + tick) % 12]
                    if (p.alive) step(p)
                }
                val done = if (tide) push() else relay()
                snap()
                if (done) break
            }
            if (record) scenes.add(Scene(encounter,start,zone,attack,frames.toList(),casts.toList(),walletA,walletB,outcome))
        }
        return Match(Score(f,f.club(winner),score[0],score[1],a,b,version),beats,scenes)
    }

    // Offset front and back lines. Keep the three running routes between the two stacks of crates.
    private val forward = intArrayOf(246,232,88,110,124,219)
    private val routes = intArrayOf(78,171,90,241,162,266)
    private fun setup() {
        val lane = when(zone) { 0 -> 0; 1 -> 2; else -> 3 }
        val flank = if (lane == 3) 4 else 1
        val spend = IntArray(2)
        for (p in units) {
            val s = p.side
            val role = p.role
            p.present = !tide || zone == 3 || role == lane || role == flank || role == 5
            p.level = if (tide) min(18,1+encounter/2+money[s]/1800) else 1
            p.max = if (tide) 148 + (if (role == 0) 32 else 0) + p.level*4 else 100
            p.hp = p.max
            p.gun = if (tide) Gun.FLICK else Arsenal.buy(role,money[s],plans[s])
            spend[s] += p.gun.price
            p.shield = if (tide) (if (role == 5) 19 else 0) else if (money[s]-p.gun.price >= 600) 26 else 0
            if (!tide && p.shield > 0) spend[s] += 600
            p.resource = if (tide) (if (role == 2) 120 else 100) else p.gun.capacity
            p.stun = 0; p.scan = 0; p.smoke = 0; p.reload = 0; p.spell = 0
            p.aide = -1; p.focus = -1
            val col = if (tide && zone != 3) when (role) { lane -> 0; flank -> 1; else -> 2 }
                else when (role) { 2 -> 0; 0 -> 1; 4 -> 2; 1 -> 3; 5 -> 4; else -> 5 }
            p.row = if (tide && zone != 3) 96+71*col else 78+78*(col/2) + (col%2)*24
            p.x = if (s == 0) 60+col%2*71 else 540-col%2*71
            if (!tide && version >= 3) {
                p.row = routes[role]
                val opening = if (forward[role] > 160) 139 + role*6 else 58 + role*4
                p.x = if (s == 0) opening else 600-opening
            }
            p.y = p.row + rng.int(-7,7)
            p.next = 4 + rng.int(0,3) + role%2
        }
        if (!tide) for (s in 0..1) money[s] -= spend[s]/6
    }

    private fun step(p: UnitState) {
        if (p.scan > 0) p.scan--
        if (p.smoke > 0) p.smoke--
        if (p.stun > 0) { p.stun--; return }
        if (p.reload > 0 && --p.reload == 0) p.resource = p.gun.capacity
        var target: UnitState? = null
        var best = Int.MAX_VALUE
        for (q in units) if (q.side != p.side && q.alive) {
            val d = abs(p.x-q.x) + abs(p.y-q.y)*2 + q.hp/3 + if (q.smoke > 0 && p.scan == 0) 85 else 0
            if (d < best) { best = d; target = q }
        }
        val q = target ?: return
        p.focus = q.id
        val rush = plans[p.side] == Plan.RUSH
        val speed = 6 + (if (tide && p.role == 1) 4 else 0) + (if (rush) 3 else 0)
        val advance = if (tide) when(p.role) { 0,1,5 -> 247; 4 -> 88; else -> 132 }
            else if (version >= 3) {
                val retake = fuse>0 && attack != p.side && p.role in 0..1
                forward[p.role] + (if (retake) 36 else 0) + (if (p.gun == Gun.KNELL) 30 else 0)
            } else when (p.gun) { Gun.SURVEY -> 86; Gun.KNELL -> 251; Gun.GALE -> 218; else -> 149 }
        val sign = if (p.side == 0) 1 else -1
        val dest = if (p.side == 0) advance else 600-advance
        val line = if (p.side == 0) min(q.x-42,dest) else max(q.x+42,dest)
        val x = (line + sign * (if (rush) 14 else 0)).coerceIn(58,542)
        p.x += (x-p.x).coerceIn(-speed,speed)
        val y = if (!tide && version >= 3) {
            val strafe = (tick+p.id*3)%16
            p.row + (8 - abs(8-strafe))*2 - 8
        } else (p.row + (tick%12 - 6) * (if (p.role%2 == 1) 2 else -2)).coerceIn(72,276)
        p.y += (y-p.y).coerceIn(-3,3)
        if (tick < p.next || p.reload > 0) return
        if (tide) cast(p,q) else fire(p,q)
    }

    private fun hurt(p: UnitState, q: UnitState, damage: Int, type: Effect, name: String, ult: Boolean = false) {
        val block = min(q.shield,damage)
        q.shield -= block
        val lost = min(q.hp,damage-block)
        q.hp -= lost
        mark(p,q,type,name,lost,block,q.hp == 0,ult)
        if (q.hp > 0) {
            if (lost+block > 0) q.aide = p.id
            return
        }
        val help = if (q.aide != p.id) q.aide else -1
        if (help >= 0) units[help].assists++
        p.kills++; q.deaths++
        if (tide) { score[p.side]++; money[p.side] += 160 }
        event(Action.KILL,p.id,q.id,help)
    }

    private fun aid(p: UnitState, art: Art, all: Boolean) {
        var target = p
        for (q in units) if (q.side == p.side && q.alive && q.hp+q.shield < target.hp+target.shield) target = q
        for (q in units) if (q.side == p.side && q.alive && (all || q == target)) {
            val amount = if (art.kind == Effect.HEAL) min(q.max-q.hp,art.power + 10) else art.power
            if (art.kind == Effect.HEAL) q.hp += amount else q.shield += amount
            mark(p,q,art.kind,art.title,amount,ult=all)
        }
    }
    private fun cast(p: UnitState, q: UnitState) {
        val i = p.spell++
        val ult = i == 3
        val art = Arsenal.heroes[p.id].skills.getOrNull(i)
        p.next = tick + if (i < 3) 6 else 4
        if (art == null || p.resource < 20) {
            val ranged = p.role in 2..4 || p.distance(q) > 110
            hurt(p,q,(if (p.role == 3) 29 else 21) + p.level, if (ranged) Effect.ARROW else Effect.SLASH, "Strike")
            return
        }
        p.resource -= if (ult) 40 else 20
        if (art.kind == Effect.SHIELD || art.kind == Effect.HEAL) { aid(p,art,ult); return }
        val damage = (art.power*(.53 + (p.skill.precision+p.skill.macro+p.skill.teamwork)/335.0) +
            p.level*1.2 + rng.int(-4,5) + if (zone == 3 && plans[p.side] == Plan.CONTROL) 5 else 0).toInt()
        when (art.kind) {
            Effect.DASH -> p.x += (q.x-p.x)/3
            Effect.HOOK -> q.x += (p.x-q.x)/4
            Effect.ROOT -> q.stun = 3
            Effect.ICE -> q.stun = 2
            else -> Unit
        }
        hurt(p,q,damage,art.kind,art.title,ult)
        if (art.kind in area) for (other in units) {
            if (other.alive && other.side == q.side && q != other && q.distance(other) < (if (ult) 115 else 73)) {
                hurt(p,other,damage/2,art.kind,art.title,ult)
            }
        }
    }
    private fun fire(p: UnitState, q: UnitState) {
        val tool = Arsenal.tools[p.id]
        if (p.spell == 0 && tick >= 5+p.role%3*2) {
            p.spell = 1
            p.next = tick + 2
            when (tool.kind) {
                Effect.SHIELD -> aid(p,tool,false)
                Effect.SMOKE, Effect.DRONE -> {
                    for (mate in units) if (mate.side == p.side && mate.alive) {
                        if (tool.kind == Effect.DRONE) mate.scan = tool.power
                        else if (mate.distance(p) < 124) mate.smoke = tool.power
                    }
                    mark(p,p,tool.kind,tool.title)
                }
                Effect.FLASH -> { q.stun = tool.power; mark(p,q,tool.kind,tool.title) }
                Effect.FRAG -> {
                    // Primary impact first. Splash victims share the same trajectory.
                    if (version >= 3) hurt(p,q,tool.power,tool.kind,tool.title)
                    for (enemy in units) if ((version == 2 || enemy != q) && enemy.alive &&
                        enemy.side == q.side && enemy.distance(q) < 90)
                        hurt(p,enemy,if (q == enemy) tool.power else tool.power/2,tool.kind,tool.title)
                }
                else -> error("Invalid operator tool")
            }
            return
        }
        val gun = p.gun
        if (p.resource == 0) {
            p.reload = gun.reload
            mark(p,p,Effect.RELOAD,"Reload")
            return
        }
        val n = if (gun == Gun.KNELL) 1 else min(p.resource,gun.burst)
        p.resource -= n
        p.next = tick + gun.interval
        val distance = p.distance(q)
        val protectedByCover = if (version == 2) behindCover(q.x,q.y) else
            (q.x in 93..150 || q.x in 450..507) && (q.y in 84..142 || q.y in 193..259)
        val cover = if (protectedByCover) .17 else 0.0
        val odds = (.24 + p.skill.precision*.005 + p.skill.teamwork*.0015 + p.skill.macro*.001 +
            (if (p.scan > 0) .17 else 0.0) - max(0,distance-gun.range)*.0017 -
            (if (q.smoke > 0 && p.scan == 0) .41 else 0.0) - cover +
            (if (plans[p.side] == Plan.CONTROL && fuse > 0) .08 else 0.0)).coerceIn(.09,.94)
        var damage = 0
        repeat(if (gun == Gun.KNELL) gun.burst else n) { if (rng.chance(odds-it*.025)) damage += gun.damage }
        hurt(p,q,damage,Effect.FIRE,gun.title)
    }

    private fun push(): Boolean {
        if (tick < 33 && units.any { it.alive && it.side == 0 } && units.any { it.alive && it.side == 1 }) return false
        var strength = 0
        for (p in units) if (p.alive) strength += (p.hp + p.shield + p.skill.macro/2) * (if (p.side == 0) 1 else -1)
        val s = if (strength + rng.int(-5,5) >= 0) 0 else 1
        val lead = units.first { it.side == s && it.alive }
        money[s] += 155
        if (zone == 3) {
            swell[s] = 3
            event(Action.SURGE,lead.id)
            outcome = "Swell secured"
            mark(lead,lead,Effect.SURGE,outcome)
        } else {
            val before = pushes[s][zone]
            pushes[s][zone] += (if (encounter > 24) 6 else 2) + (if (swell[s] > 0) 1 else 0) +
                (if (plans[s] == Plan.RUSH && encounter < 10) 1 else 0)
            if (swell[s] > 0) swell[s]--
            val after = pushes[s][zone]
            outcome = "Lane push  $after / 14"
            if ((before < 5 && after >= 5) || (before < 10 && after >= 10)) {
                outcome = "Tower down"; event(Action.TOWER,lead.id)
            }
            if (after >= 14) { winner = s; outcome = "Heart shattered"; event(Action.CORE,lead.id) }
            mark(lead,lead,Effect.BREACH,outcome)
        }
        return true
    }

    private fun relay(): Boolean {
        val attackers = units.firstOrNull { it.side == attack && it.alive }
        val defenders = units.firstOrNull { it.side != attack && it.alive }
        fun finish(p: UnitState, action: Action): Boolean {
            score[p.side]++
            event(action,p.id)
            outcome = action.text
            for (s in 0..1) money[s] = min(8500,money[s]+if (s == p.side) 3200 else 2150)
            if (score[p.side] >= 13 && (abs(score[0]-score[1]) >= 2 || encounter >= 35)) winner = p.side
            return true
        }
        if (fuse < 0) {
            if (attackers == null) return finish(defenders!!,Action.CLEAR)
            if (defenders == null) return finish(attackers,Action.CLEAR)
            if (tick >= 13 && attackers.stun == 0) {
                carrier = attackers.id
                fuse = 24
                event(Action.INSTALL,carrier)
                mark(attackers,attackers,Effect.PLANT,"Relay planted")
            } else if (tick >= 42) return finish(defenders,Action.HOLD)
        } else {
            if (defenders == null) return finish(attackers!!,Action.CLEAR)
            if (attackers == null) {
                defuse++
                if (defuse >= 6) {
                    mark(defenders,defenders,Effect.DISARM,"Link severed")
                    return finish(defenders,Action.CUT)
                }
            }
            if (--fuse == 0) {
                val planter = units[carrier]
                mark(planter,planter,Effect.BOMB,"Detonation")
                return finish(planter,Action.BLAST)
            }
        }
        return false
    }
    companion object {
        private val area = setOf(Effect.STORM,Effect.NOVA,Effect.FLAME,Effect.ARC)
        fun behindCover(x: Int,y: Int) = (x in 146..191 || x in 409..454) && (y in 92..135 || y in 196..240)
    }
}
