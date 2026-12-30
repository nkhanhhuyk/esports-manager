package dev.uem.v3

import dev.uem.v3.Battlefield as Map
import kotlin.math.*

enum class Entry(val title:String) {
    MOVE("On route"), CLEAR("Check corner"), WAIT("Hold for trade"), SWING("Entry window"),
    WIDE("Spread out"), CROSS("Crossfire"), FALL("Break sight"),
    STEP("Footsteps"), SHOT("Gunfire"), TRADE("Trade"), PROTECT("Cover ally"),
    OPEN("Set up"), POP("Flash entry"), SCREEN("Smoke flank")
}

/** All sites are live. The defence receives short-lived contact reports and a public plant signal.
 * No defender route can read the opening call, the relay's location in transit or a hidden enemy. */
internal class Breachwire(world: Universe,f: Fixture,a: Orders,b: Orders,record: Boolean,revision: Int=36) :
    Spatial(world,f,a,b,record,revision) {
    private val comms=revision>=24
    private val echo=IntArray(12) { -1 }
    private val heardUntil=IntArray(12)
    private val loud=BooleanArray(12)
    private val listenAgain=IntArray(12)
    private val avenge=IntArray(12) { -1 }
    private val respondBy=IntArray(12)
    private val report=IntArray(12) { -1 }
    private val signal=Array(12) { Entry.MOVE }
    private val linking=Array(2) { Combination() }
    private val squad=revision>=22
    private val angle=IntArray(12) { -1 }
    private val recentAngle=IntArray(12) { -1 }
    private val checked=IntArray(12)
    private val move=Array(12) { Entry.MOVE }
    private var rally=-1
    private var release=-1
    private val equipment=revision>=16
    private val cover=if (revision>=18) CoverLine(grid) else null
    private var loads=emptyList<Load>()
    private val active=ArrayList<Hazard>(4)
    private val thrown=BooleanArray(12)
    private val disabled=IntArray(12)
    private val silence=IntArray(12)
    private val slow=IntArray(12)
    private val gadgetUsed=BooleanArray(12)
    private val ready=IntArray(12)
    private val charge=IntArray(12)
    private val modern=revision>=10
    private val closeCombat=revision>=14
    private val duels=revision>=12
    private val attacker=IntArray(12) { -1 }
    private val dangerUntil=IntArray(12)
    private val lastOpponent=IntArray(12) { -1 }
    private val fired=IntArray(12)
    private val peek=IntArray(12)
    private val previous=IntArray(12)
    private val reserve=IntArray(12)
    private val recoil=IntArray(12)
    private val proficiency=IntArray(12) { i ->
        if (modern) Math.floorMod(Rng.hash32("${world.seed}/${f.club(i/6)}/${district!!.name}/${i%6}"),11) else 0
    }
    private val spawn = intArrayOf(11,12,14,16,18,19)
    private val life = IntArray(2)
    private var install = 0
    private var cutting = -1
    private var dropped = -1
    private var spotted = -1
    private var until = 0
    private var first = 0
    private var alternate=0
    private val approaches=annex?.main ?: district?.main
    private val splits=annex?.split ?: district?.split
    private fun nearest(n:Int)=if(annex==null) district!!.nearest(n) else pads.indices.minBy { grid.d2(n,pads[it]) }
    private val pads=annex?.sites ?: district?.sites ?: Map.sites
    private val focus=intArrayOf(a.focus,b.focus)
    private val resistance=IntArray(pads.size)
    private var hot=-1
    private var pressure=false
    private val through=BooleanArray(6)
    private var fake = false
    private var flank = false
    private var rotated = false
    private var started = 0
    private var order = 0

    override fun prepare() {
        attack = if (chapter<=24) (chapter-1)/12 else chapter%2
        if (chapter==13) money.fill(800)
        if (chapter>24) money.fill(4100)
        first = rng.int(0,pads.lastIndex)
        alternate=if (district!=null) (first+rng.int(1,pads.lastIndex))%pads.size else 1-first
        through.fill(false)
        fake = plans[attack]==Plan.CONTROL || plans[attack]==Plan.BALANCED && rng.chance(.2)
        flank = plans[attack]!=Plan.RUSH
        if (district!=null) {
            // Keep the opening uncertain. Failing repeatedly at a pad discourages another attempt.
            if (chapter==13) resistance.fill(0)
            var choice=-1
            for (i in pads.indices) {
                val weight=rng.int(0,12)-resistance[i]*2+(if (focus[attack]==i) 8 else 0)
                if (i==0 || weight>choice) { choice=weight; first=i }
            }
            alternate=(first+rng.int(1,pads.lastIndex))%pads.size
            if (fake) { val feint=alternate; alternate=first; first=feint }
            if (chapter==13) hot=-1
            pressure=false
        }
        rotated = false
        zone = first
        site = pads[zone]
        started = 0
        order = rng.int(0,11)
        carrier = attack*6+4
        install=0
        cut=0
        cutting=-1
        fuse=-1
        dropped=-1
        spotted=-1
        cloud.fill(-1)
        attacker.fill(-1)
        fired.fill(-1)
        lastOpponent.fill(-1)
        peek.fill(0)
        angle.fill(-1)
        recentAngle.fill(-1)
        checked.fill(0)
        move.fill(Entry.MOVE)
        if(comms) {
            echo.fill(-1)
            heardUntil.fill(0)
            listenAgain.fill(0)
            avenge.fill(-1)
            report.fill(-1)
            respondBy.fill(0)
            signal.fill(Entry.MOVE)
            for(plan in linking) plan.reset()
        }
        rally=-1
        release=-1
        val shopping=ArrayList<Load>(12)
        active.clear()
        cover?.reset(requireNotNull(district),annex)
        thrown.fill(false)
        gadgetUsed.fill(false)
        for (state in arrayOf(disabled,silence,slow,ready)) state.fill(0)
        loads=shopping
        val spend = IntArray(2)
        for (p in units) {
            val s = p.side
            if (revision>=34) {
                p.gun=Gunplay.purchase(p.role,money[s],plans[s],s==attack,district!!,proficiency[p.id],chapter)
            } else {
                p.gun = Arsenal.buy(p.role,money[s],plans[s])
                if (modern) {
                    val wide=district!!.exits<=2
                    if (p.role==0 && money[s]>=Gun.TRESTLE.price && (wide || plans[s]==Plan.CONTROL))
                        p.gun=Gun.TRESTLE
                    if (p.role==5 && wide && money[s]>=Gun.TRESTLE.price && proficiency[p.id]>=5) p.gun=Gun.TRESTLE
                    if (p.role==3 && !wide && plans[s]==Plan.RUSH && money[s]>=Gun.KNELL.price) p.gun=Gun.KNELL
                }
            }
            if (modern) {
                reserve[p.id]=p.gun.capacity*4
                recoil[p.id]=0
            }
            p.hp=100
            if (equipment) {
                val stuff=Depot.buy(Cast.operatives[draft[p.id]],p.gun,money[s],chapter,proficiency[p.id],district!!,plans[s],revision>=34)
                shopping+=stuff
                spend[s]+=stuff.cost
                p.gun=stuff.model.gun
                p.shield=stuff.armour - (if (cover==null) 0 else stuff.guard?.life ?: 0)
                reserve[p.id]=stuff.model.reserve+bonus(stuff,Module.SUPPORT)*2
                charge[p.id]=min(5,charge[p.id]+1)
            } else {
                spend[s]+=p.gun.price
                p.shield=if (money[s]-p.gun.price>=600) { spend[s]+=600; 23 } else 0
            }
            p.resource=p.gun.capacity
            p.focus=-1
            p.scan=0
            p.stun=0
            p.reload=0
            p.aide=-1
            p.spell=0
            p.next=0
            if (modern) place(p,annex?.spawn(s==attack,p.role) ?: district!!.spawn(s==attack,p.role))
            else if (district!=null) {
                val origin=if (s==attack) grid.cell(grid.cols/2+spawn[p.role]-15,grid.rows-3)
                    else grid.cell(4+p.role*(grid.cols-9)/5,2)
                place(p,origin)
            } else place(p,if (s==attack) Map.cell(spawn[p.role],20) else Map.cell(5+4*p.role,1))
        }
        for (s in 0..1) money[s]-=spend[s]/6
    }

    override fun field(vision: List<Int>) = Field(emptyList(),emptyList(),cloud.filter { it>=0 },
        when {
            cut>0 -> "Cutting relay  $cut/6"
            fuse>=0 -> "Retake " + ('A'+zone)
            dropped>=0 -> "Recover relay"
            install>0 -> "Planting  $install/4"
            pressure -> "Stack spotted · pivot"
            rotated -> "Rotate from " + ('A'+first)
            fake -> "Feint + rotate"
            flank -> "Split through mid"
            else -> "Fast execute"
        },money[0],money[1],install,vision,emptyList(),dropped,cutting,district=district,extended=annex!=null,expanded=revision>=28,pad=zone,contact=spotted,
        angles=if(comms) List(12) { replayBearing(it) } else if(squad) angle.toList() else emptyList(),
        moves=if(squad) move.toList() else emptyList(),
        reserve=if (modern) reserve.toList() else emptyList(),
        draft=draft,loads=loads,toolIndex=if (equipment) units.map { slot(it) } else emptyList(),
        zones=active.toList(),cover=cover?.snapshot().orEmpty(),spent=if (equipment) units.map { it.spell>=4 || tick<ready[it.id] } else if (modern) units.map { it.spell!=0 } else emptyList())

    private fun lane(n: Int,x: Int,y: Int) = Map.cell(if (n==0) x else 30-x,y)
    private fun goal(p: UnitState): Int {
        val r = p.role
        if (district!=null) return route(p,district)
        if (p.side!=attack) {
            if (fuse>=0) return site
            // Two anchors per site, with a pair of mid rotators. Pressure pushes the main alleys.
            val home = if (r<3) 0 else 1
            if (spotted>=0 && (r in 1..4 || tick>36)) return Map.sites[spotted]
            return when (r) {
                0,5 -> lane(home,if(plans[p.side]==Plan.RUSH) 2 else 6,if(plans[p.side]==Plan.RUSH) 12 else 7)
                1,4 -> lane(home,9,7)
                else -> lane(home,13,if(plans[p.side]==Plan.CONTROL) 5 else 9)
            }
        }
        if (dropped>=0) return dropped
        if (fuse>=0) return when(r) {
            0,5 -> lane(zone,4,6)
            1,4 -> lane(zone,8,7)
            else -> lane(zone,5,3)
        }
        if (fake && !rotated && r in 3..5) return lane(first,12,16)
        if (flank && r==3 && tick<19) return lane(1-first,8,10)
        if (flank && r==2 && tick<23) return lane(zone,13,10)
        if (tick-started<11 && (r==0 || r==1 || r==5)) return lane(zone,2,10)
        return site
    }

    private fun route(p: UnitState,d: District): Int {
        val r=p.role
        val n=pads.size
        if (p.side!=attack) {
            if (fuse>=0) return site
            // One anchor per pad. Remaining players contest connectors and rotate on reports.
            val home=when {
                r<n -> r
                r==n && focus[p.side] in pads.indices -> focus[p.side]
                r==n && hot>=0 -> hot
                else -> (r+chapter)%n
            }
            if(comms && spotted>=0 && grid.d2(pos[p.id],pads[spotted])<=81 && home==spotted &&
                units.count { it.side==p.side && it.alive && grid.d2(pos[it.id],pads[spotted])<=64 }==1 &&
                grid.clear(pos[p.id],pads[spotted]) && grid.d2(pos[p.id],pads[spotted])<=16)
                return pos[p.id]
            if (spotted>=0 && (closeCombat && tick>grid.rows*(if (n==2 || d==District.KILN) 5 else if (d.fuseTicks>=30) 8 else 10)/10 || r>=n || home==spotted ||
                    (tick>grid.rows && abs(home-spotted)==1))) return pads[spotted]
            return when {
                r>=n -> splits!![home]
                plans[p.side]==Plan.RUSH -> approaches!![home]
                else -> pads[home]
            }
        }
        if (dropped>=0) return dropped
        if (revision>=20 && fuse>=0) {
            // With just one partner left, stop splitting up to hunt the exits.
            // Keep a firing line to the planted relay. Do not track hidden defenders.
            var partners=0
            for (i in attack*6 until attack*6+6) if (i!=p.id && units[i].alive) partners++
            if (partners==1 || (partners==0 && p.id==carrier)) {
                val here=pos[p.id]
                val range=grid.d2(here,site)
                // Stop on a clear angle, leaving the pad itself open for a crossfire.
                if (range<=16 && grid.clear(here,site) && !grid.obscured(here,site,cloud[0]) &&
                    !grid.obscured(here,site,cloud[1])) return here
                return site
            }
        }
        if (closeCombat && fuse>=0) {
            // The planter and an anchor guard the relay. Other roles watch the entrances.
            if (p.id==carrier || r==5 && d.fuseTicks>=30) return site
            return if (r%2==0) splits!![zone] else approaches!![zone]
        }
        if (fuse>=0) return when (r) {
            2 -> splits!![zone]
            3 -> approaches!![zone]
            else -> site
        }
        if (fake && !rotated && r>=3) {
            // The carrier and their escort stage in a connector while the entry pair draw a rotate.
            return splits!![alternate]
        }
        if (p.id==carrier && tick-started>grid.rows/2) return site
        if (through[r]) return site
        val wing=annex?.flank?.get(zone) ?: -1
        val entry=when {
            wing>=0 && r==5 && p.id!=carrier && (flank || chapter%3==0) -> wing
            flank && r==3 && !fake -> splits!![alternate]
            flank && (r==2 || r==5) -> splits!![zone]
            else -> approaches!![zone]
        }
        if (grid.d2(pos[p.id],entry)<=2 || tick-started>=grid.rows-5) {
            through[r]=true
            return site
        }
        return entry
    }

    // Call off an execute only on a fresh, team-visible stack. Never read defenders through cover.
    private fun stacked(): Boolean {
        if (fake || rotated || fuse>=0 || install!=0 || carrier<0 || tick !in 8..grid.rows ||
            grid.d2(pos[carrier],site)<=9) return false
        var defenders=0
        for (q in units) if (q.side!=attack && q.alive && grid.d2(pos[q.id],site)<=121 &&
            units.any { it.side==attack && it.alive && it.stun==0 && sees(it,q.id) }) defenders++
        return defenders >= (if (flank) 3 else 4)
    }

    // A reloading or badly hurt rifler can break sight for a tick instead of walking into fire.
    private fun takeCover(p: UnitState,q: UnitState): Boolean {
        val here=pos[p.id]
        for (step in grid.steps) {
            val dest=here+step
            if (grid.open(dest) && grid.clear(here,dest) && !grid.clear(dest,pos[q.id]) &&
                units.none { it.alive && pos[it.id]==dest }) {
                place(p,dest)
                return true
            }
        }
        return false
    }

    // A muzzle flash is a short threat memory, not a tracking device. Re-check both
    // sight and reach each time, especially after utility resolves on this tick.
    private fun contact(p:UnitState):UnitState? {
        val id=p.id
        if (closeCombat) {
            var danger:UnitState?=null
            var best=Int.MAX_VALUE
            for (i in (1-p.side)*6 until (2-p.side)*6) {
                val q=units[i]
                if (!q.alive) continue
                val d=grid.d2(pos[id],pos[i])
                if (d>9 || !sees(p,i)) continue
                val score=(if (d<=2) 0 else 100)+d*4 -
                    (if (attacker[id]==i && dangerUntil[id]>=tick) 14 else 0) -
                    (if (p.focus==i) 3 else 0)
                if (score<best) { best=score; danger=q }
            }
            if (danger!=null) { p.focus=danger.id; return danger }
        }
        if (revision>=20 && p.side==attack && cutting>=0 && units[cutting].alive &&
            sees(p,cutting) && inRange(p,units[cutting])) {
            p.focus=cutting
            return units[cutting]
        }
        if(comms && tick<=respondBy[id] && avenge[id]>=0) {
            val threat=units[avenge[id]]
            if(threat.alive && sees(p,threat.id) && inRange(p,threat)) {
                p.focus=threat.id
                return threat
            }
        }
        if (duels && attacker[id]>=0 && tick<=dangerUntil[id]) {
            val enemy=units[attacker[id]]
            if (enemy.alive && sees(p,enemy.id) && inRange(p,enemy)) {
                p.focus=enemy.id
                return enemy
            }
        }
        return find(p)
    }
    private fun inRange(p:UnitState,q:UnitState)=
        grid.d2(pos[p.id],pos[q.id])*1024<=(weapon(p)?.range ?: p.gun.range).let { it*it }

    // Strafe across a return angle while the bolt cycles. Prefer a covered reload
    // (handled separately). Never push a planter or cutter off their channel.
    private fun sidestep(p:UnitState,q:UnitState) {
        val id=p.id
        if (tick<peek[id] || tick>=p.next || attacker[id]!=q.id || dangerUntil[id]<tick) return
        val a=pos[id]
        val b=pos[q.id]
        val dx=b%grid.cols-a%grid.cols
        val dy=b/grid.cols-a/grid.cols
        val step=if (abs(dx)>=abs(dy)) grid.cols else 1
        val sign=if ((chapter+tick+id)%2==0) 1 else -1
        for (dir in 0..1) {
            val n=a+if (dir==0) step*sign else -step*sign
            if (!grid.open(n) || !grid.clear(n,b) || units.any { it.alive && pos[it.id]==n }) continue
            if (grid.d2(n,b)*1024>(weapon(p)?.range ?: p.gun.range).let { it*it } ||
                grid.obscured(n,b,cloud[0]) || grid.obscured(n,b,cloud[1])) continue
            place(p,n)
            peek[id]=tick+4
            return
        }
    }

    private fun bonus(kit:Load,m:Module)=kit.gadget?.takeIf { it.kind==m }?.strength ?: 0
    private fun weapon(p:UnitState)=loads.getOrNull(p.id)?.model?.takeIf { it.gun==p.gun }
    private fun reload(p:UnitState):Int {
        val model=weapon(p) ?: return p.gun.reload
        return model.reload-if (disabled[p.id]<=tick && bonus(loads[p.id],Module.SUPPORT)>0) 1 else 0
    }
    // Start with a signature or standard. A special requires charge banked over rounds.
    private fun slot(p:UnitState)=if (p.spell==0 && charge[p.id]>=5 || p.spell>=3) 3
        else (p.spell+chapter+draft[p.id])%3
    private fun gear(p:UnitState,q:UnitState):Art? {
        val id=p.id
        val kit=loads[id]
        if (!gadgetUsed[id] && kit.gadget!=null && disabled[id]<=tick) {
            val g=kit.gadget
            gadgetUsed[id]=true
            when(g.kind) {
                Module.RECON -> p.scan=2+g.strength
                Module.TRAP -> slow[q.id]=tick+g.strength
                Module.JAM -> { q.scan=0; disabled[q.id]=tick+g.strength }
                else -> Unit
            }
        }
        val c=kit.grenade ?: return null
        if (thrown[id] || (chapter+id)%2!=p.spell%2 || grid.d2(pos[id],pos[q.id])<=2) return null
        val at=pos[q.id]
        thrown[id]=true
        val name=c.name.lowercase().replaceFirstChar { it.uppercase() }+" grenade"
        when(c) {
            Canister.FRAGMENT -> return Art(name,Effect.FRAG,33)
            Canister.SMOKE -> return Art(name,Effect.SMOKE,8)
            Canister.FLASH -> return Art(name,Effect.FLASH,3)
            Canister.BARRIER -> {
                if (cover==null) return Art(name,Effect.SHIELD,32)
                // Anchor the throw on an exposed teammate and face the observed threat.
                val ally=units.filter { it.alive && it.side==p.side && grid.d2(pos[id],pos[it.id])<=25 &&
                    grid.clear(pos[id],pos[it.id]) && grid.clear(pos[it.id],at) && pos[it.id]!=at }
                    .minByOrNull { it.hp+it.shield } ?: p
                cover.barrier(id,pos[ally.id],at,tick)
                mark(p,ally,Effect.SHIELD,name)
                return null
            }
            Canister.INCENDIARY,Canister.FOAM -> active.add(Hazard(at,tick+8,id,c==Canister.INCENDIARY))
            Canister.CONCUSSION -> { q.next=max(q.next,tick+2); slow[q.id]=tick+6 }
            Canister.EMP -> for (v in units) if (grid.d2(at,pos[v.id])<=4) {
                v.scan=0
                disabled[v.id]=tick+9
            }
            Canister.DECOY -> if (p.side==attack && spotted<0 && fuse<0) {
                spotted=(zone+1)%pads.size
                until=tick+4
            } else silence[q.id]=tick+5
            Canister.SENSOR -> for (v in units) if (p.side==v.side && disabled[v.id]<=tick &&
                grid.d2(at,pos[v.id])<=25 && grid.clear(at,pos[v.id])) v.scan=6
            Canister.BREACH -> {
                val destroyed=cover?.breach(at) ?: 0
                hurt(p,q,min(45,q.shield),Effect.BREACH,name,intercepted=destroyed)
                return null
            }
            Canister.DISRUPTION -> { silence[q.id]=tick+9; dangerUntil[q.id]=0 }
        }
        mark(p,q,when(c) {
            Canister.INCENDIARY -> Effect.FLAME
            Canister.FOAM -> Effect.ROOT
            Canister.CONCUSSION -> Effect.NOVA
            Canister.EMP -> Effect.ARC
            else -> Effect.DRONE
        },name)
        return null
    }
    private fun hazards() {
        active.removeAll { tick>it.end }
        for (h in active) for (q in units) {
            if (!q.alive || grid.d2(h.cell,pos[q.id])>2 || !grid.clear(h.cell,pos[q.id])) continue
            if (!h.fire) slow[q.id]=tick+2
            else if (q.side!=h.owner/6 && tick%2==0) hurt(units[h.owner],q,7,Effect.FLAME,"Incendiary")
        }
    }

    // Pre-aim a legal corner, with no access to enemy states. A side lane that
    // becomes visible one step into the doorway gets a brief check, then commit.
    private fun scan(p:UnitState,goal:Int):Boolean {
        val id=p.id
        val at=pos[id]
        if(checked[id]>tick || goal==at || fuse in 0..11 || tick<5 ||
            tick>grid.rows*2 || p.reload>0 || id==carrier || p.role==3) return false
        val next=grid.step(at,goal)
        if(next==at) return false
        val dx=next%grid.cols-at%grid.cols
        val dy=next/grid.cols-at/grid.cols
        for(sign in intArrayOf(1,-1)) {
            val axis=sign*(dx*grid.cols-dy)
            val near=at+axis
            if(grid.open(near)) continue
            var watch=next
            for(i in 1..6) {
                val n=watch+axis
                if(!grid.open(n) || !grid.clear(next,n) || grid.obscured(next,n,cloud[0]) ||
                    grid.obscured(next,n,cloud[1])) break
                watch=n
            }
            if(grid.d2(next,watch)<9) continue
            if(units.any { it.alive && it!==p && pos[it.id]==next }) return false
            place(p,next)
            angle[id]=watch
            move[id]=Entry.CLEAR
            checked[id]=tick+10
            return true
        }
        return false
    }

    // Release a pair together once they can cover the same entrance. The
    // carrier waits behind them but never waits forever for a dead teammate.
    private fun stage(p:UnitState):Boolean {
        if(p.side!=attack || fuse>=0 || dropped>=0 || fake && !rotated ||
            p.role !in 0..1 && p.id!=carrier || tick-started>grid.rows) return false
        val entry=approaches!![zone]
        val at=pos[p.id]
        if(release<0 && (grid.d2(at,entry)<=16 || grid.d2(at,site)<=49)) {
            if(rally<0) rally=tick
            val a=attack*6
            val together=units[a].alive && units[a+1].alive &&
                grid.d2(pos[a],pos[a+1])<=16 && grid.clear(pos[a],pos[a+1]) &&
                units[a].reload==0 && units[a+1].reload==0
            val limit=if(plans[attack]==Plan.RUSH) 1 else 3
            if(together || tick-rally>=limit || !units[a].alive || !units[a+1].alive) release=tick
            else {
                if(grid.clear(at,entry)) angle[p.id]=entry
                move[p.id]=Entry.WAIT
                return true
            }
        }
        if(release>=0 && tick-release<=3 && p.id!=carrier) move[p.id]=Entry.SWING
        return false
    }

    // A second rifle moves off the first rifle's line. Consider only allies
    // with the same visible enemy and a live weapon. Sight is retested after movement.
    private fun spread(p:UnitState,q:UnitState):Boolean {
        val id=p.id
        if(p.reload>0 || tick>=p.next || tick<peek[id] || id==carrier || id==cutting) return false
        val at=pos[id]
        val target=pos[q.id]
        val partner=units.firstOrNull { it!==p && it.side==p.side && it.alive && it.focus==q.id &&
            it.stun==0 && it.reload==0 && grid.d2(pos[it.id],at)<=16 && sees(it,q.id) } ?: return false
        val mate=pos[partner.id]
        val dx=mate%grid.cols-target%grid.cols
        val dy=mate/grid.cols-target/grid.cols
        fun width(n:Int)=abs(dx*(n/grid.cols-target/grid.cols)-dy*(n%grid.cols-target%grid.cols))
        var best=at
        val range=weapon(p)?.range ?: p.gun.range
        for(step in grid.steps) {
            val n=at+step
            if(!grid.open(n) || !grid.clear(at,n) || width(n)<=width(best) ||
                grid.d2(n,target)<grid.d2(at,target)-2 || grid.clearDistance2(n,target)*1024>range*range ||
                grid.obscured(n,target,cloud[0]) || grid.obscured(n,target,cloud[1]) ||
                units.any { it.alive && pos[it.id]==n }) continue
            best=n
        }
        if(best==at) return false
        place(p,best)
        peek[id]=tick+4
        move[id]=Entry.WIDE
        return true
    }

    private fun supportingAngle(p:UnitState,q:UnitState):Boolean {
        val target=pos[q.id]
        val at=pos[p.id]
        val dx=at%grid.cols-target%grid.cols
        val dy=at/grid.cols-target/grid.cols
        for(i in p.side*6 until p.side*6+6) {
            val ally=units[i]
            if(ally===p || !ally.alive || ally.reload>0 || ally.stun>0 || ally.resource==0 ||
                ally.focus!=q.id || !inRange(ally,q) || !sees(ally,q.id)) continue
            val a=pos[i]
            // At least 45 degrees between the two threat bearings.
            val x=a%grid.cols-target%grid.cols
            val y=a/grid.cols-target/grid.cols
            if(abs(dx*y-dy*x)>=dx*x+dy*y) return true
        }
        return false
    }

    // Reserve the actual next ability or purchased grenade, with different
    // throwers. No free casts. A lost line, a death or a flash can break a play.
    private class Combination {
        var pop=-1
        var screen=-1
        var setup=-1
        var next=0
        var end=0
        fun reset() { pop=-1; screen=-1; setup=-1; next=0; end=0 }
        fun reserved(i:Int)=pop==i || screen==i || setup==i
    }

    private fun canLink(p:UnitState):Boolean {
        val i=p.id
        return p.alive && p.reload==0 && p.stun==0 && ready[i]<=tick && disabled[i]<=tick &&
            silence[i]<=tick && i!=cutting && !(i==carrier && install>0)
    }
    private fun equipmentKind(p:UnitState):Effect? =
        if(p.spell>=3) null else Cast.operatives[draft[p.id]].actions[slot(p)].kind

    private fun hasTool(p:UnitState,kind:Effect):Boolean {
        val nade=if(thrown[p.id]) null else loads[p.id].grenade
        return equipmentKind(p)==kind || (kind==Effect.FLASH && nade==Canister.FLASH) ||
            (kind==Effect.SMOKE && nade==Canister.SMOKE)
    }

    private fun spendTool(p:UnitState,kind:Effect):Art {
        val id=p.id
        p.next=max(p.next,tick+1)
        ready[id]=tick+6
        if(equipmentKind(p)!=kind) {
            thrown[id]=true
            return if(kind==Effect.FLASH) Art("Flash grenade",kind,3) else Art("Smoke grenade",kind,8)
        }
        val index=slot(p)
        if(index==3) { charge[id]=0; p.spell=4 } else p.spell++
        return Cast.operatives[draft[id]].actions[index]
    }

    private fun coordinate(s:Int) {
        val call=linking[s]
        if(tick<call.next) return
        if(call.pop<0 && call.screen<0) {
            for(i in s*6..s*6+5) {
                val p=units[i]
                if(!canLink(p) || !hasTool(p,Effect.FLASH)) continue
                val q=contact(p) ?: continue
                if(grid.d2(pos[i],pos[q.id])<=9) continue
                // The thrower needs a partner in position to take the angle.
                if(units.none { it!==p && it.alive && it.side==s && it.stun==0 && it.reload==0 &&
                            grid.d2(pos[it.id],pos[i])<=36 && sees(it,q.id) }) continue
                for(j in s*6..s*6+5) {
                    val mate=units[j]
                    if(i==j || !canLink(mate) || grid.clearDistance2(pos[i],pos[j])>49) continue
                    val ability=equipmentKind(mate)
                    if((ability==Effect.SHIELD || ability==Effect.DRONE) && call.setup<0) call.setup=j
                    else if(hasTool(mate,Effect.SMOKE) && cloud[s]<0 && call.screen<0) call.screen=j
                }
                if(call.screen<0 && call.setup<0) continue
                call.pop=i
                call.end=tick+4
                break
            }
            if(call.pop<0) return
        }
        if(tick>call.end) { call.reset(); call.next=tick+4; return }
        if(call.setup>=0) {
            val p=units[call.setup]
            call.setup=-1
            val tool=spendTool(p,requireNotNull(equipmentKind(p)))
            if(tool.kind==Effect.DRONE) {
                for(mate in units) if(mate.side==s) mate.scan=max(mate.scan,tool.power)
                mark(p,p,tool.kind,tool.title)
            } else aid(p,tool,false)
            move[p.id]=Entry.OPEN
            call.next=tick+1
            return
        }
        val flash=call.pop>=0
        val p=units[if(flash) call.pop else call.screen]
        if(!canLink(p)) { call.reset(); call.next=tick+5; return }
        val q=contact(p) ?: return
        if(grid.d2(pos[p.id],pos[q.id])<=9) { call.reset(); call.next=tick+4; return }
        if(flash) {
            val tool=spendTool(p,Effect.FLASH)
            q.stun=max(q.stun,tool.power)
            mark(p,q,Effect.FLASH,tool.title)
            move[p.id]=Entry.POP
            call.pop=-1
            call.next=tick+1
            if(call.screen>=0) return
        } else {
            // Cut a second sight line without hiding the blinded opponent from the entry.
            if(cloud[s]>=0) { call.reset(); return }
            val flank=units.firstOrNull { it.alive && it.side!=s && it.stun==0 &&
                grid.d2(pos[p.id],pos[it.id])>9 && sees(p,it.id) &&
                units.none { v -> v.alive && v.side!=s && v.stun>0 && grid.d2(pos[v.id],pos[it.id])<=9 && sees(p,v.id) } }
                ?: return
            val tool=spendTool(p,Effect.SMOKE)
            cloud[s]=pos[flank.id]
            life[s]=tool.power
            mark(p,flank,Effect.SMOKE,tool.title)
            move[p.id]=Entry.SCREEN
        }
        call.reset()
        call.next=tick+10
    }

    // Sound reports point down a corridor, never at a hidden player's current cell.
    // Snapshot the sound where it happened. A corner muffles it and bends its bearing.
    // The player can move between hearing and responding. Keep their original
    // report for pre-aim. Only shorten the spectator pointer from the new position.
    private fun replayBearing(id:Int):Int {
        val cue=angle[id]
        val at=pos[id]
        if(cue<0 || move[id]!=Entry.STEP && move[id]!=Entry.SHOT || grid.d2(at,cue)<=18) return cue
        val dx=cue%grid.cols-at%grid.cols
        val dy=cue/grid.cols-at/grid.cols
        val length=max(abs(dx),abs(dy))
        for(step in 3 downTo 1) {
            val x=at%grid.cols+(dx*step.toFloat()/length).roundToInt()
            val y=at/grid.cols+(dy*step.toFloat()/length).roundToInt()
            val n=grid.cell(x,y)
            if(grid.clear(at,n)) return n
        }
        return grid.step(at,cue)
    }

    private fun approach(here:Int,origin:Int):Int {
        var n=here
        for(step in 1..3) {
            val next=grid.step(n,origin)
            if(!grid.clear(here,next) || grid.obscured(here,next,cloud[0]) ||
                grid.obscured(here,next,cloud[1])) break
            n=next
            if(n==origin) break
        }
        return n
    }

    private fun sound(source:UnitState,shot:Boolean) {
        val origin=pos[source.id]
        for(i in (1-source.side)*6 until (2-source.side)*6) {
            val listener=units[i]
            if(!listener.alive || listener.stun>0 || silence[i]>tick ||
                !shot && heardUntil[i]>=tick && loud[i]) continue
            val here=pos[i]
            val d=grid.d2(here,origin)
            val r=if(shot) 14 else if(plans[source.side]==Plan.CONTROL && source.role==3) 3 else 7
            if(d==0 || d>r*r || (!grid.clear(here,origin) && d>r*r/2)) continue
            if(!shot && sees(listener,source.id)) continue
            // Follow only the audible approach, up to three tiles from the listener.
            val n=approach(here,origin)
            if(n!=here) {
                echo[i]=n
                loud[i]=shot
                heardUntil[i]=tick+if(shot) 4 else 2
                // A defender hearing close fire can call for help even if smoke cuts vision.
                // Use the approach they heard, never the attacker's intended objective.
                if(listener.side!=attack && fuse<0 && d<=49 && spotted<0) {
                    val pad=nearest(n)
                    if(grid.d2(n,pads[pad])<=100) {
                        spotted=pad
                        until=tick+if(shot) 9 else 5
                    }
                }
            }
        }
    }

    override fun kill(p:UnitState,q:UnitState) {
        super.kill(p,q)
        if(!comms || !p.alive || p.side==q.side) return
        for(ally in units) {
            val i=ally.id
            if(!ally.alive || ally.side!=q.side || ally.stun>0 || silence[i]>tick ||
                grid.d2(pos[i],pos[q.id])>49) continue
            val seen=sees(ally,p.id) || q.stun==0 && silence[q.id]<=tick && sees(q,p.id)
            avenge[i]=if(seen) p.id else -1
            report[i]=if(seen) pos[p.id] else pos[q.id]
            respondBy[i]=tick+4+ally.skill.teamwork/35
            signal[i]=Entry.TRADE
        }
    }

    // A teammate under fire can request cover while vulnerable. Only a sighting
    // is shared, and every shot still requires the shooter's own clear line.
    private fun requestCover(p:UnitState,q:UnitState) {
        if(silence[q.id]>tick || q.stun>0 || !sees(q,p.id)) return
        if(q.reload==0 && q.hp>55 && q.id!=carrier && q.id!=cutting) return
        var best=37
        var helper=-1
        for(ally in units) {
            val i=ally.id
            if(ally===q || ally.side!=q.side || !ally.alive || ally.stun>0 || ally.reload>0 ||
                i==cutting || i==carrier || silence[i]>tick || respondBy[i]>=tick && signal[i]==Entry.TRADE) continue
            val d=grid.d2(pos[i],pos[q.id])
            if(d<best) { best=d; helper=i }
        }
        if(helper>=0) {
            avenge[helper]=p.id
            report[helper]=pos[p.id]
            respondBy[helper]=tick+4
            signal[helper]=Entry.PROTECT
        }
    }

    private fun respond(p:UnitState,objective:Boolean):Boolean {
        val id=p.id
        if(objective || p.reload>0 || silence[id]>tick || fuse in 0..12) return false
        val at=pos[id]
        // On a confirmed rotate, keep moving towards the attacked site.
        if(p.side!=attack && spotted>=0 && grid.d2(at,pads[spotted])>64) return false
        if(tick<=respondBy[id] && report[id]>=0) {
            val last=report[id]
            if(grid.d2(at,last)>2) walk(p,last)
            move[id]=signal[id]
            if(grid.clear(pos[id],last)) angle[id]=last
            if(pos[id]==last || grid.d2(pos[id],last)<=2) respondBy[id]=0
            return true
        }
        if(tick<=heardUntil[id] && tick>=listenAgain[id] && echo[id]!=at && echo[id]>=0 &&
            grid.clear(at,echo[id])) {
            angle[id]=echo[id]
            move[id]=if(loud[id]) Entry.SHOT else Entry.STEP
            listenAgain[id]=tick+if(plans[p.side]==Plan.RUSH) 12 else 8
            // Hold a short angle. Sound alone never creates a target or triggers a shot.
            return true
        }
        return false
    }

    override fun advance(): Boolean {
        if(squad) {
            angle.copyInto(recentAngle)
            angle.fill(-1)
            move.fill(Entry.MOVE)
        }
        cover?.expire(tick)
        if (equipment && active.isNotEmpty()) hazards()
        for (s in 0..1) if (cloud[s]>=0 && --life[s]<=0) cloud[s]=-1
        if (tick>until) spotted=-1
        if (district!=null && !rotated) pressure=stacked()
        if (!rotated && (pressure || fake && tick>=(if (district==null) 15 else grid.rows*2/3) && fuse<0 && install==0)) {
            zone=alternate
            through.fill(false)
            site=pads[zone]
            rotated=true
            started=tick
            release=-1
            rally=-1
        }
        // Alternate who peeks first. Fixed iteration let the second squad see
        // the entire first squad's movement on every frame.
        for (slot in units.indices) {
            val p=units[if (closeCombat) (slot+6*((tick+order)%2))%12 else slot]
            if (!p.alive) continue
            if (p.scan>0) p.scan--
            if (modern) {
                previous[p.id]=pos[p.id]
                recoil[p.id]=max(0,recoil[p.id]-2)
            }
            if (p.reload>0 && --p.reload==0) {
                if (modern) {
                    val n=min(p.gun.capacity-p.resource,reserve[p.id])
                    p.resource+=n
                    reserve[p.id]-=n
                } else p.resource=p.gun.capacity
            }
            if (p.stun>0) { p.focus=-1; continue }
            val q=contact(p)
            val objective = p.id==carrier && fuse<0 && (!fake || rotated) || fuse>=0 && p.side!=attack
            val canHold = q!=null && grid.clearDistance2(pos[p.id],pos[q.id])*1024<((weapon(p)?.range ?: p.gun.range)+1).let { it*it } && p.reload==0
            if (closeCombat && q!=null && grid.d2(pos[p.id],pos[q.id])<=5) {
                if (p.id==cutting) { cutting=-1; cut=0 }
                if (p.id==carrier) install=0
                if (p.reload>0 && p.resource>0) p.reload=0
                if (p.reload>0 || tick<p.next) takeCover(p,q)
                continue
            }
            // Interrupt a fresh, exposed cut to fight back when there is still time.
            if (revision>=20 && p.id==cutting && cut<=2 && fuse>=10 && q!=null &&
                attacker[p.id]==q.id && dangerUntil[p.id]>=tick && inRange(p,q) &&
                p.reload==0 && p.next<=tick && p.resource>0) {
                cutting=-1
                cut=0
                continue
            }
            if (p.id==cutting || p.id==carrier && install>0) continue
            if (equipment && (slow[p.id]>tick && tick%2==0 ||
                    (tick+p.id)%12==0 && (cover?.drag(p.id,loads[p.id]) ?: loads[p.id].drag)>=3)) continue
            if (modern && q==null && p.reload==0 && p.resource*3<=p.gun.capacity && reserve[p.id]>0 && !objective) {
                p.reload=reload(p)
                mark(p,p,Effect.RELOAD,"Cover reload")
            }
            if (modern && p.reload>0 && p.gun==Gun.SURVEY && tick%3==0 && !objective) continue
            if (district!=null && !objective && q!=null && (p.reload>0 || p.hp<25 && tick%4==0)
                && takeCover(p,q)) continue
            if(squad && q==null) {
                if(comms && respond(p,objective)) continue
                if(stage(p)) continue
                val dest=goal(p)
                if(move[p.id]!=Entry.SWING && scan(p,dest)) continue
                walk(p,dest)
                continue
            }
            if(squad && q!=null && canHold && !objective && spread(p,q)) continue
            if(squad && q!=null && !objective && tick<p.next && tick>=peek[p.id] &&
                units.count { it.side!=p.side && it.alive && it.focus==p.id && sees(p,it.id) && sees(it,p.id) }>=2 &&
                takeCover(p,q)) {
                move[p.id]=Entry.FALL
                peek[p.id]=tick+4
                continue
            }
            if (closeCombat && canHold && (grid.d2(pos[p.id],pos[q.id])<=9 || !objective && tick==p.next)) {
                if (tick<p.next) sidestep(p,q)
            } else if (objective || !canHold || p.id==carrier && fake) walk(p,goal(p))
            else if (duels) sidestep(p,q)
        }
        if(comms) for(p in units) if(p.alive && previous[p.id]!=pos[p.id] && (tick+p.id)%2==0) sound(p,false)
        // Orient equipment from current sight, before using utility. A placed
        // shield stays behind if its owner moves, is blinded or gets eliminated.
        if (cover!=null) for (p in units) {
            val g=loads[p.id].guard ?: continue
            if (!p.alive) {
                cover.fallen(p.id)
                continue
            }
            val target=if (p.stun>0 || p.id==cutting || p.id==carrier && install>0) null else contact(p)
            cover.ready(p.id,g,pos[p.id],if (target==null) -1 else pos[target.id],pos[p.id]==previous[p.id])
        }
        if(comms && tick>=4) {
            // Confirm contact before an opposing flash interrupts a radio call.
            for(def in units) if(def.alive && def.side!=attack && def.stun==0 && silence[def.id]<=tick && fuse<0) {
                val threat=contact(def) ?: continue
                val pad=nearest(pos[threat.id])
                if(grid.d2(pos[threat.id],pads[pad])<=144) { spotted=pad; until=tick+12 }
            }
            coordinate((order+tick)%2)
            coordinate(1-(order+tick)%2)
        }
        // Utility resolves before gunfire so a fresh smoke blocks both teams on this very tick.
        for (p in units) if (p.alive && p.stun==0 && (p.spell==0 || equipment && p.spell<3 && tick>=ready[p.id]) && p.id!=cutting && tick>=4) {
            if(comms && (ready[p.id]>tick || linking[p.side].reserved(p.id))) continue
            val q=contact(p) ?: continue
            if (duels) {
                if (p.reload>0 || p.id==carrier && install>0) continue
                // Take an available opening shot or answer an attacker instead of
                // having every player drop their weapon to use utility at first sight.
                if (p.resource>0 && inRange(p,q) && tick>=p.next &&
                    (closeCombat && grid.d2(pos[p.id],pos[q.id])<=9 ||
                    (fired[p.id]<0 || attacker[p.id]==q.id && dangerUntil[p.id]>=tick))) continue
                p.next=max(p.next,tick+1)
            } else p.next=tick+2
            val tool=if (equipment) {
                val was=thrown[p.id]
                val supply=gear(p,q)
                ready[p.id]=tick+6
                if (was!=thrown[p.id]) supply ?: continue
                else {
                    val choice=slot(p)
                    if (choice==3) charge[p.id]=0
                    else p.spell++
                    if (choice==3) p.spell=4
                    Cast.operatives[draft[p.id]].actions[choice]
                }
            } else { p.spell=1; Arsenal.tools[p.id] }
            when (tool.kind) {
                Effect.SHIELD -> {
                    aid(p,tool,false)
                    // Bulwark's plate counters Gate's splash only if teammates stay close and in sight.
                    if (revision>=5 && p.role==5) for (mate in units) {
                        if (mate.alive && mate.side==p.side && mate.distance(p)<=105 &&
                            grid.clear(pos[p.id],pos[mate.id])) {
                            mate.shield+=20
                            mark(p,mate,tool.kind,tool.title,20)
                        }
                    }
                }
                Effect.SMOKE -> {
                    cloud[p.side]=pos[q.id]
                    life[p.side]=tool.power
                    mark(p,q,tool.kind,tool.title)
                }
                Effect.DRONE -> {
                    for (mate in units) if (mate.side==p.side) mate.scan=tool.power
                    mark(p,p,tool.kind,tool.title)
                }
                Effect.FLASH -> { q.stun=tool.power; mark(p,q,tool.kind,tool.title) }
                Effect.FRAG -> {
                    val blast=if(revision>=34) tool.power*3/10 else tool.power
                    hurt(p,q,blast,tool.kind,tool.title)
                    for (other in units) if (other.side==q.side && other!=q && other.alive &&
                        other.distance(q)<90 && grid.clear(pos[q.id],pos[other.id]))
                        hurt(p,other,blast/2,tool.kind,tool.title)
                }
                else -> error("Invalid gadget")
            }
        }
        for (j in 0..11) {
            val p=units[(order+j*5+tick)%12]
            if (!p.alive) continue
            if (p.stun>0) { p.stun--; p.focus=-1; continue }
            val q=contact(p) ?: continue
            if (district!=null && p.side!=attack) {
                val contact=nearest(pos[q.id])
                if (grid.d2(pos[q.id],pads[contact])<=(if (closeCombat) 225 else 121)) {
                    spotted=contact
                    until=tick+10
                }
            } else if (p.side!=attack && q.x !in 380..610) {
                spotted=if (q.x<480) 0 else 1
                until=tick+8
            }
            if (p.id==cutting || p.id==carrier && install>0 || p.reload>0 || tick<p.next) continue
            val gun=p.gun
            val model=weapon(p)
            if (equipment && p.resource==0 && grid.d2(pos[p.id],pos[q.id])<=2) {
                val blade=loads[p.id].blade
                hurt(p,q,36+4*blade,Effect.SLASH,Depot.blades[blade])
                p.next=tick+2+blade/2
                continue
            }
            if (p.resource==0) {
                if (modern && reserve[p.id]==0) {
                    if (gun==Gun.FLICK) continue
                    p.gun=Gun.FLICK
                    p.resource=Gun.FLICK.capacity
                    reserve[p.id]=10
                    p.next=tick+2
                    continue
                }
                p.reload=reload(p)
                mark(p,p,Effect.RELOAD,"Reload")
                continue
            }
            val d=sqrt(grid.clearDistance2(pos[p.id],pos[q.id])*1024.0).toInt()
            if (d>(model?.range ?: gun.range)) continue
            val n=if (gun==Gun.KNELL) 1 else min(p.resource,gun.burst)
            if(revision<32) p.resource-=n
            val kick=recoil[p.id]
            p.next=tick+(model?.interval ?: gun.interval)
            val moving=previous[p.id]!=pos[p.id]
            val handling=if (!modern) 0.0 else (proficiency[p.id]-5)*.006-recoil[p.id]*.008-
                (if (moving) when(gun) { Gun.SURVEY->.19; Gun.TRESTLE->.08; else->.025 } else 0.0)
            if (modern && revision<32) recoil[p.id]=min(13,recoil[p.id]+n+(model?.recoil ?: 1))
            val fit=if (model==null) 0.0 else .005*model.accuracy-(if (moving) model.movement*.008 else 0.0)-
                (if (slow[p.id]>tick) .08 else 0.0)
            val cross=squad && supportingAngle(p,q)
            if(cross) move[p.id]=Entry.CROSS
            if(comms && respondBy[p.id]>=tick && avenge[p.id]==q.id) move[p.id]=signal[p.id]
            val preaim=squad && recentAngle[p.id]>=0 && grid.d2(recentAngle[p.id],pos[q.id])<=9
            val synergy=if(!squad) 0.0 else (if(cross) .015+p.skill.teamwork*.00065 else 0.0)+
                (if(preaim) .09 else 0.0)+(if(move[p.id]==Entry.SWING && units.any {
                    it!==p && it.side==p.side && it.alive && grid.d2(pos[it.id],pos[p.id])<=16 &&
                    it.stun==0 && sees(it,q.id) }) .04 else 0.0)
            val chance=(.28+fit+handling+synergy+p.skill.precision*.005+p.skill.teamwork*.0015+p.skill.macro*.001 -
                .18*d/gun.range + (if (p.scan>0) .13 else 0.0) +
                (if (plans[p.side]==Plan.CONTROL && fuse>=0) .07 else 0.0)).coerceIn(.15,.93)
            val aim=if (!closeCombat) chance else when {
                d<=46 -> (if (moving) .95 else .99) - recoil[p.id]*.002
                d<=96 -> max(chance,if (moving) .80 else .9)
                else -> chance-(if (moving) .03 else 0.0)
            }
            var damage=0
            var intercepted=0
            var volley:BallisticReport?=null
            if(revision>=32) {
                val type=model?.type ?: Pattern.PISTOL
                val shell=type==Pattern.SHOTGUN
                val fresh=lastOpponent[p.id]!=q.id || tick-fired[p.id]>=(model?.interval ?: gun.interval)+2
                lastOpponent[p.id]=q.id
                var rounds=0
                var hits=0
                var heads=0
                var lastHead=false
                var lastZone:ContactZone?=null
                for(index in 0 until if(shell) gun.burst else n) {
                    if(!shell || index==0) rounds++
                    if(!rng.chance(aim-index*.025)) continue
                    val probability=Placement.headChance(type,p.skill.precision,proficiency[p.id],
                        moving,preaim || p.scan>0,fresh,kick,index,d.toDouble()/(model?.range ?: gun.range))
                    val roll=rng.next()
                    val zone=if(revision>=34) Gunplay.zone(type,probability,roll) else null
                    val head=if(zone==null) roll<probability else zone==ContactZone.HEAD
                    val body=model?.damage ?: gun.damage
                    var impact=if(zone!=null) Gunplay.damage(type,zone,body,d<=96)
                        else if(head) Placement.headDamage(type,body) else if(d<=96) body+body/2 else body
                    if(gun!=Gun.SURVEY && d*2>gun.range)
                        impact-=impact*(2*d-gun.range)/(gun.range*if(shell) 3 else 6)
                    if(model!=null && damage<q.shield && hits==0) {
                        impact+=model.piercing+if(disabled[p.id]<=tick) bonus(loads[p.id],Module.ENTRY) else 0
                        if(loads[q.id].suit==Rig.SPECIALIST) impact=max(1,impact-3)
                    }
                    val stopped=cover!!.block(pos[p.id],pos[q.id],q.id,impact)
                    intercepted+=stopped
                    if(stopped==impact) continue
                    hits++
                    lastHead=head
                    lastZone=zone
                    if(head) heads++
                    damage+=impact-stopped
                    if(damage>=q.hp+q.shield) break
                }
                p.resource-=rounds
                recoil[p.id]=min(13,kick+rounds+(model?.recoil ?: 1))
                if(record) volley=BallisticReport(rounds,hits,heads,lastHead,
                    fresh && !shell && rounds==1 && lastHead && damage>=q.hp+q.shield,lastZone)
            } else {
                repeat(if (gun==Gun.KNELL) gun.burst else n) { if (rng.chance(aim-it*.025)) damage+=(model?.damage ?: gun.damage) }
                if (closeCombat && damage>0 && d<=96) damage+=damage/2
                if (modern && gun!=Gun.SURVEY && d*2>gun.range)
                    damage-=damage*(2*d-gun.range)/(gun.range*if (gun==Gun.KNELL) 3 else 6)
                if (model!=null && damage>0 && q.shield>0) {
                    damage+=model.piercing+if (disabled[p.id]<=tick) bonus(loads[p.id],Module.ENTRY) else 0
                    if (loads[q.id].suit==Rig.SPECIALIST) damage=max(1,damage-3)
                }
            }
            if (duels) {
                fired[p.id]=tick
                // A threat can also be a miss. No position is shared with teammates.
                attacker[q.id]=p.id
                dangerUntil[q.id]=if (silence[q.id]>tick) 0 else tick+6
            }
            if(comms) sound(p,true)
            if(revision<32) {
                intercepted=cover?.block(pos[p.id],pos[q.id],q.id,damage) ?: 0
                damage-=intercepted
            }
            hurt(p,q,damage,Effect.FIRE,model?.name ?: gun.title,intercepted=intercepted,volley=volley)
            if(comms && q.alive) requestCover(p,q)
            if (equipment && !q.alive) charge[p.id]=min(5,charge[p.id]+1)
        }
        if (cover!=null) for (p in units) if (!p.alive && loads[p.id].guard!=null) cover.fallen(p.id)
        return resolve()
    }

    private fun resolve(): Boolean {
        val def=units.firstOrNull { it.alive && it.side!=attack }
        val atk=units.firstOrNull { it.alive && it.side==attack }
        if (def==null && atk!=null) return finish(atk,Action.CLEAR)
        // Fire can outlive its thrower. With nobody alive a planted relay
        // still ticks down. Before a plant a mutual wipe leaves the site held.
        if (def==null && fuse<0) return finish(units[(1-attack)*6+5],Action.HOLD)
        if (fuse<0) {
            if (atk==null) return finish(requireNotNull(def),Action.CLEAR)
            if (carrier>=0 && !units[carrier].alive) {
                dropped=pos[carrier]
                carrier=-1
                install=0
            }
            if (dropped>=0) {
                val mate=units.firstOrNull { it.alive && it.side==attack && grid.d2(pos[it.id],dropped)<=1 }
                if (mate!=null) { carrier=mate.id; dropped=-1 }
            }
            if (carrier>=0 && units[carrier].stun==0 && grid.d2(pos[carrier],site)<=2 &&
                    (revision<20 || grid.clear(pos[carrier],site)) && (!fake || rotated)) {
                if (++install==4) {
                    fuse=when (revision) { 4 -> 20; 5 -> 25; else -> requireNotNull(district).relayTicks(revision) }
                    event(Action.INSTALL,carrier)
                    mark(units[carrier],units[carrier],Effect.PLANT,"Relay planted")
                    return false
                }
            } else install=0
            if (tick>=(if (district==null) 80 else grid.rows*3+10)) return finish(requireNotNull(def),Action.HOLD)
        } else {
            // A new defender starts their own uninterrupted cut. A surviving attacker can interrupt.
            if (cutting<0 || !units[cutting].alive || units[cutting].stun>0) {
                cut=0
                cutting=units.firstOrNull { it.side!=attack && it.alive && it.stun==0 &&
                    grid.d2(pos[it.id],site)<=2 && (revision<20 || grid.clear(pos[it.id],site)) }?.id ?: -1
            }
            if (cutting>=0 && ++cut==6) {
                val p=units[cutting]
                mark(p,p,Effect.DISARM,"Link severed")
                return finish(p,Action.CUT)
            }
            if (--fuse==0) {
                val p=units[carrier]
                mark(p,p,Effect.BOMB,"Detonation")
                return finish(p,Action.BLAST)
            }
        }
        return false
    }

    private fun finish(p: UnitState,action: Action): Boolean {
        if (district!=null) {
            if (fuse>=0 || spotted==zone) hot=zone
            resistance[zone]=(resistance[zone]+if (p.side==attack) -1 else 1).coerceIn(0,4)
        }
        score[p.side]++
        event(action,p.id)
        outcome=action.text
        for (s in 0..1) money[s]=min(8500,money[s]+if (s==p.side) 3200 else 2150)
        if (score[p.side]>=13 && (abs(score[0]-score[1])>=2 || chapter>=35)) winner=p.side
        return true
    }
}
