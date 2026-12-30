package dev.uem.v3

import dev.uem.v3.Battlefield as Map
import kotlin.math.*

/** A single continuous battlefield. Chapters are seek points only, never combat resets. */
internal class Sundertide(world: Universe,f: Fixture,a: Orders,b: Orders,record: Boolean,revision: Int=33) :
    Spatial(world,f,a,b,record,revision) {
    private val tides=revision>=23
    private val wide=revision>=21
    private val island=revision>=27
    private val expanded=revision>=31
    private fun waveStep(l:Int,s:Int,n:Int)=if(expanded) Island.next(l,s,n) else if(island) Island27.next(l,s,n) else Reach.next(l,s,n)
    private val homes=if(expanded) Island.homes else if(island) Island27.homes else if(wide) Reach.homes else Map.hearts
    private fun landmark(x:Int,y:Int)=if(expanded) Island.cell(x,y) else if(island) Island27.cell(x,y) else if(wide) Reach.cell(x,y) else Map.cell(x,y)
    private fun oppositeCell(n:Int)=grid.cols*grid.rows-1-n
    private val weather=if(wide) Rng.derive(world.seed,"weather",f.year,f.week,f.home,f.away).pick(Weather.entries) else null
    private var river=River.STILL
    private var broken=false
    private val night get()=wide && TideState.night(now)
    private val wardRange get()=if(night && weather!=Weather.STARS) 9 else 25
    private val wards=IntArray(4) { -1 }
    private val expires=IntArray(4)
    private val laneOrders=Array(6) { WaveOrder.FARM }
    private val raids=IntArray(2) { -1 }
    private val raidingUntil=IntArray(2)
    private val siegeMode=revision>=9
    private val laning=revision>=11
    private val fronts=revision>=13
    private val champions=draft.map { Cast.heroes[it] }
    private fun trait(p:UnitState)=champions.getOrNull(p.id)?.trait ?: -1
    private val firstPit=if (fronts) 88 else 112
    private val opening get()=laning && now<firstPit
    private val farm=IntArray(12)
    private val tradeReady=IntArray(12)
    private val ambushUntil=IntArray(2)
    private val gankLane=IntArray(2) { -1 }
    private val kits=if (!siegeMode) emptyArray() else Array(12) { i ->
        val p=units[i]
        TideKit(p.role,if (p.side==0) a else b,p.skill.macro+p.skill.precision*3+f.week,record,draft.getOrElse(i){-1})
    }
    private val reveal=IntArray(2) { -1 }
    private val revealedUntil=IntArray(2)
    private val wild=revision>=6
    private val forest=revision>=8
    private val south=if (forest) 20 else 12
    private val focus=intArrayOf(a.focus,b.focus)
    private val decision=IntArray(12) { -1 }
    private val review=IntArray(12)
    private class Entity(val kind: Piece,val side: Int,val lane: Int,var cell: Int,var max: Int,
                         var creature: Creature?=null, val pack: Formation?=null) {
        var hp=max
        var wake=0
        var engaged=false
        var lastContact=0
        var fortify=0
        var aggro=-1
        var chain=0
        var expiry=0
        fun token(now: Int)=Token(kind,side,lane,cell,hp,max,pack?.hp?.toList().orEmpty(),creature,max(0,wake-now))
        fun take(amount: Int) {
            hp=max(0,hp-(pack?.take(amount) ?: amount))
        }
    }
    private fun cohort(i:Int):Entity {
        val pack=if(wild) Formation(expanded) else null
        return Entity(Piece.WAVE,i/3,i%3,homes[i/3],pack?.total ?: 128,pack=pack)
    }
    private val waves=Array(6,::cohort)
    // The oldest surviving cohort in each queue is the frontline for AI and turrets.
    // Keep the replay slot of each formation stable, even when its predecessor dies.
    private val column=if(tides) Array(6) { arrayListOf(waves[it]) } else emptyArray()
    private val slots=waves.toList()
    private val reserves=ArrayList<Entity>()
    private fun reinforce(i:Int) {
        val queue=column[i]
        val fresh=if(slots[i].hp==0 && slots[i].wake<=now) slots[i] else
            reserves.firstOrNull { it.hp==0 && it.side==i/3 && it.lane==i%3 && it.wake<=now }
            ?: cohort(i).also { reserves.add(it) }
        fresh.pack!!.reset()
        fresh.hp=fresh.max
        fresh.wake=0
        fresh.cell=homes[i/3]
        queue.add(fresh)
        if(queue.size==1) waves[i]=fresh
    }
    private fun retire(w:Entity) {
        w.wake=now+6
        if(!tides) return
        val i=w.side*3+w.lane
        val queue=column[i]
        queue.remove(w)
        waves[i]=queue.firstOrNull() ?: w
    }
    private val perLane=if (siegeMode) 3 else 2
    private fun outer(side:Int,l:Int)=(side*3+l)*perLane
    private fun corner(side:Int,tile:Int)=if (side==0) tile else oppositeCell(tile)
    private val spires=if (siegeMode) Array(18) {
        val side=it/9
        val l=it%9/3
        val tier=it%3
        val cell=when(if (side==0) l else 2-l) {
            0 -> landmark(2,intArrayOf(5,10,14)[tier])
            1 -> intArrayOf(landmark(11,14),landmark(9,15),landmark(7,17))[tier]
            else -> landmark(intArrayOf(18,13,9)[tier],20)
        }
        Entity(Piece.SPIRE,side,l,corner(side,cell),if (fronts) 183+tier*39 else 165+tier*25)
    } else Array(12) {
        val lane=it%6/2
        val inner=it%2==1
        val c=when (if (it<6) lane else 2-lane) {
            0 -> landmark(2,if (inner) 12 else 5)
            1 -> if (inner) landmark(7,17) else landmark(11,14)
            else -> landmark(if (inner) 9 else 18,20)
        }
        Entity(Piece.SPIRE,it/6,lane,if (it<6) c else oppositeCell(c),if (inner) 215 else 175)
    }
    private val inhibitors=Array(if (siegeMode) 6 else 0) {
        val side=it/3
        val home=arrayOf(landmark(2,17),landmark(5,18),landmark(6,20))
        Entity(Piece.INHIBITOR,side,it%3,corner(side,home[if (side==0) it else 5-it]),145)
    }
    private val guards=Array(if (siegeMode) 4 else 0) {
        Entity(Piece.GUARD,it/2,-1,corner(it/2,if (it%2==0) landmark(2,19) else landmark(4,20)),if (fronts) 260 else 185)
    }
    private val hearts=Array(2) { Entity(Piece.HEART,it,-1,homes[it],320) }
    private val camps=if (forest) Array(16) {
        val mob=if (revision>=15) basin.inhabitant(it%8,f.week/3+f.year%4) else Creature.route[it%8]
        // Leave room between the river objective and the adjacent crab.
        // Preserve the old tile for recorded matches.
        val spot=if(revision>=33) Riverlands.nests[it%8] else if(expanded) Island.lift(basin.nests[it%8]) else if(island) Island27.lift(basin.nests[it%8]) else if(wide) Reach.lift(basin.nests[it%8]) else if (revision>=15) basin.nests[it%8] else if (laning && it%8==7) landmark(21,16) else Creature.forest[it%8]
        Entity(Piece.CAMP,-1,4+it,if (it<8) spot else oppositeCell(spot),mob.life,mob)
    } else if (!wild) Array(2) { Entity(Piece.CAMP,-1,3,Map.camps[it],90) } else
        Array(8) {
            val creature=Creature.camps[it%4]
            val home=Creature.nests[it%4]
            Entity(Piece.CAMP,-1,4+it,if (it<4) home else oppositeCell(home),creature.life,creature)
        }
    private val boss=Entity(Piece.LEVIATHAN,-1,3,if(revision>=33) Riverlands.northPit else if(expanded) Island.lift(basin.pit) else if(island) Island27.lift(basin.pit) else if(wide) Reach.lift(basin.pit) else basin.pit,320).apply { hp=0; wake=60 }
    private val shoalStart=if (wild) rng.int(0,2) else 0
    private val pits=if (!wild) arrayOf(boss) else arrayOf(boss,
        Entity(Piece.LEVIATHAN,-1,south,oppositeCell(boss.cell),0))
    private val structures=arrayOf(spires,inhibitors,guards,hearts,camps,pits)
    private val rounds=IntArray(2)
    private class PitFight {
        val dealt=IntArray(2)
        var cast:Warning?=null
        var ready=0
        var phase=0
        fun reset() { dealt.fill(0); cast=null; ready=0; phase=0 }
    }
    private val fights=Array(2) { PitFight() }
    private var steals=0
    private val wardHits=IntArray(4)
    private val swept=IntArray(4)
    private var denied=0
    private var ambushes=0
    private val lurking=IntArray(12)
    private val hunt=IntArray(12) { -1 }
    private val waiting=IntArray(12)
    private val waitAgain=IntArray(12)
    private val captures=IntArray(4)
    private val ember=IntArray(12)
    private val spring=IntArray(12)
    private val brood=IntArray(2)
    private val ram=IntArray(2)
    private val attackBonus=IntArray(2)
    private val armour=IntArray(2)
    private val rain=IntArray(2)
    private var lastCall=""
    private var callUntil=0
    private val towers=Array(6) { spires[it*perLane] }
    private val shots=ArrayList<Volley>()
    private val revival=IntArray(12)
    private val lane=IntArray(12)
    private val surge=IntArray(2)
    private val retreat=BooleanArray(12)
    private var now=0
    private val order=rng.int(0,11)

    init {
        if (laning) {
            for ((i,c) in camps.withIndex()) {
                c.hp=0
                c.wake=if (i%4==0) 24 else 32
            }
            schedule(0,firstPit)
            schedule(1,firstPit+20)
        } else if (wild) {
            schedule(0,38)
            schedule(1,51)
        }
    }

    private fun schedule(index: Int,delay: Int) {
        val creature=if (revision>=15) basin.boss(index,rounds[index],f.week/3+f.year-2027,shoalStart) else if (index==0) Creature.vault[min(rounds[0],2)]
            else Creature.shoals[(shoalStart+rounds[1])%3]
        val pit=pits[index]
        pit.creature=creature
        // Three or four sustained volleys, with room to contest the execute.
        pit.max=if(wide) creature.life*3+85+min(180,rounds[index]*42) else creature.life
        pit.hp=0
        pit.engaged=false
        pit.wake=now+delay
    }

    private fun reward(obj: Entity,p: UnitState) {
        val mob=requireNotNull(obj.creature)
        val s=p.side
        when (mob) {
            Creature.TOAD,Creature.EEL -> { recover(p,12); p.resource=min(100,p.resource+24) }
            Creature.FINCH,Creature.GULL,Creature.TEMPEST -> {
                if (mob==Creature.TEMPEST) attackBonus[s]+=2
                reveal[s]=obj.cell
                revealedUntil[s]=now+26
                recover(p,18)
            }
            Creature.BRIAR -> { recover(p,14); ember[p.id]=now+64 }
            Creature.WOLF,Creature.LYNX -> { recover(p,16); kits[p.id].gold+=18 }
            Creature.BEETLE,Creature.YAK,Creature.TURTLE,Creature.HYDRA,Creature.WELL -> {
                val group=mob==Creature.HYDRA || mob==Creature.TURTLE
                if (mob==Creature.HYDRA) { brood[s]+=2; surge[s]=now+36 }
                if (mob==Creature.WELL) spring[p.id]=now+64
                for (ally in units) if (ally.alive && ally.side==s && (group || ally==p)) {
                    val shield=if (group) 24 else 13
                    ally.shield+=shield
                    mark(p,ally,Effect.SHIELD,mob.title,shield)
                }
            }
            Creature.PIKE -> surge[s]=now+26
            Creature.OTTER -> for (ally in units) if (ally.side==s) kits[ally.id].gold+=64
            Creature.SWARM -> {
                brood[s]++
                for (ally in units) if (ally.side==s) ally.resource=min(100,ally.resource+30)
            }
            Creature.BELL -> for (enemy in units) if (enemy.side!=s) kits[enemy.id].slow=now+10
            Creature.EMBER -> ember[p.id]=now+80
            Creature.SPRING -> spring[p.id]=now+80
            Creature.MOTH,Creature.BOAR,Creature.CRAB -> recover(p,24)
            Creature.BROOD -> brood[s]++
            Creature.RAM -> ram[s]=now+80
            Creature.LEVIATHAN -> surge[s]=now+64
            Creature.FLARE -> attackBonus[s]+=3
            Creature.STONE -> armour[s]+=2
            Creature.RAIN -> {
                rain[s]++
                for (ally in units) if (ally.side==s && ally.alive) recover(ally,32)
            }
        }
        if (obj.kind==Piece.CAMP) {
            if(weather==Weather.BLOOM) recover(p,10)
            obj.wake=now+(if(weather==Weather.BLOOM) 68 else 84)
            obj.engaged=false
        } else {
            val pit=if (obj===boss) 0 else 1
            if(wide) {
                river=TideState.current(mob)
                if(!broken && river==River.FORGE) {
                    broken=true
                    grid=banks!!.broken
                }
            }
            captures[s*2+pit]++
            rounds[pit]++
            val stolen=tides && fights[pit].dealt[1-s]>fights[pit].dealt[s]
            if(stolen) steals++
            if(tides) fights[pit].reset()
            lastCall=(if (s==0) "Mint" else "Coral")+(if(stolen) " stole " else " · ")+mob.title
            outcome=lastCall
            callUntil=now+14
            zone=3
            event(Action.SURGE,p.id)
            mark(p,p,Effect.SURGE,mob.title)
            schedule(pit,if (pit==0) 44 else 40)
        }
    }

    private fun recover(p: UnitState,amount: Int) {
        val gain=min(p.max-p.hp,amount)
        if (gain>0) {
            p.hp+=gain
            mark(p,p,Effect.HEAL,"Wild renewal",gain)
        }
    }

    private fun spawn(p: UnitState) {
        val home=homes[p.side]
        place(p,home + (if (p.side==0) 1 else -1)*intArrayOf(-grid.cols,1-grid.cols,0,1,grid.cols,2)[p.role])
        if (siegeMode) {
            val k=kits[p.id]
            k.blinkWard=0
            k.channel=0
            k.stasis=0
            k.slow=0
        }
        p.max=champions.getOrNull(p.id)?.hp ?: if (p.role==0) 220 else if (p.role==1 || p.role==5) 198 else 168
        p.hp=p.max
        p.shield=(if (p.role==5) 22 else 0)+(if (trait(p)==1) 18 else 0)
        p.resource=if (p.role==2) 120 else 100
        p.stun=0
        p.focus=-1
        p.aide=-1
        p.next=now+1
        review[p.id]=0
        retreat[p.id]=false
        revival[p.id]=0
    }
    override fun prepare() {
        if (chapter==1) for (p in units) {
            spawn(p)
            if (laning) { lane[p.id]=assignment(p); decision[p.id]=lane[p.id] }
            if (siegeMode) kits[p.id].shop(0,false,false)
        }
        shots.clear()
        zone=if (pits.any { it.hp>0 }) 3 else 1
        outcome="Wave $chapter"
    }
    override fun field(vision: List<Int>)=Field(
        buildList {
            for(w in slots) add(w.token(now))
            for(group in structures) for(obj in group) add(obj.token(now))
            for(w in reserves) add(w.token(now))
        },shots.toList(),emptyList(),
        when {
            now<callUntil -> lastCall
            revision>=25 && rally.any { it>=0 } -> if(rally[0]>=0 && rally[0]==rally[1]) "Contest the pit" else "River rotation"
            revision>=25 && opening && ambushUntil.any { now<it } -> "Jungle gank"
            opening -> if (now<firstPit-32) "Laning" else "First rotations"
            surge[0]>now -> "Mint surge"
            surge[1]>now -> "Coral surge"
            wild && pits.any { it.hp>0 } -> "River contest"
            boss.hp>0 -> "Leviathan live"
            now>320 -> "High tide"
            else -> "Three lanes"
        },money[0],money[1],0,vision,revival.map { max(0,it-now) },
        blessings=if (wild) List(12) { (if (ember[it]>now) 1 else 0) + (if (spring[it]>now) 2 else 0) } else emptyList(),
        draft=draft,basin=basin,visionRadius=if (revision>=15) units.map { sight(it) } else emptyList(),captures=if (wild) captures.toList() else emptyList(),
        extended=island,expanded=expanded,riverlands=revision>=33,tideState=weather?.let { TideState(it,night,river,broken,laneOrders.toList(),wards.toList(),raids.toList(),
            if(tides) fights.mapNotNull { it.cast } else emptyList(),steals,denied,
            if(tides) swept.indices.fold(0) { bits,i -> if(swept[i]>now) bits or (1 shl i) else bits } else 0,ambushes,
            wards.indices.map { if(wards[it]<0) 0 else max(0,expires[it]-now) }) },
        jobs=if (forest) decision.toList() else emptyList(),
        builds=kits.mapIndexed { i,k -> k.view(now,if (laning) farm[i] else -1) },scouts=if (siegeMode) List(2) { if (revealedUntil[it]>now) reveal[it] else -1 } else emptyList())

    // Score available jobs using friendly lane calls, distance and the coach's priorities.
    // Commit to a path for several steps, but abandon a camp as soon as someone else clears it.
    private fun rotate(p: UnitState): Int {
        val id=p.id
        val s=p.side
        val at=pos[id]
        val job=decision[id]
        if (job>=0 && now<review[id] && (job<3 || target(s,job).hp>0)) return job
        val pressure=plans[s]==Plan.RUSH
        val control=plans[s]==Plan.CONTROL
        var best=Int.MIN_VALUE
        var choice=1
        val jungler=p.role==1
        for (l in 0..2) {
            val partner=units[s*6+when(l) { 0->0; 1->2; else->3 }]
            val enemy=waves[(1-s)*3+l]
            val defend=enemy.hp>0 && grid.d2(enemy.cell,homes[s])<60
            // A laner can request help only on sighted targets.
            val contact=partner.alive && partner.focus>=0 && units[partner.focus].alive &&
                sees(partner,partner.focus) || siegeMode && units.any { it.alive && it.side!=s && scout(s,it.id)
                    && grid.d2(pos[it.id],pos[partner.id])<=49 }
            val priority=(if (defend) 42 else 0)+(if (l==focus[s]) 34 else 0)+
                (if (contact) 21+partner.skill.teamwork/6 else 0)+(if (pressure) 20 else 0)+
                (if (p.role==2 && l==1) 50 else 0)+(if (p.role==5 && l==2) 8 else 0)-
                grid.d2(at,if (partner.alive) pos[partner.id] else enemy.cell)/12+rng.int(0,9)
            if (priority>best) { choice=l; best=priority }
        }
        if (p.role!=2 && (jungler || now<40 || now%90<16)) {
            for (i in camps.indices) {
                val camp=camps[i]
                if (camp.hp<=0) continue
                val distance=grid.d2(at,camp.cell)
                val invade=i/8!=s
                // An invasion requires local vision and support, not global knowledge of enemy camps.
                if (invade && (wide && distance>sight(p) || !pressure || distance>36 || !grid.clear(at,camp.cell) ||
                    units.none { it!=p && it.alive && it.side==s && grid.d2(pos[it.id],at)<=49 })) continue
                val buff=i%4==0
                val priority=(if (buff) 96 else if (jungler) 59 else 32) -
                    distance/5+(if (camp.engaged) 15 else 0)+(if (invade) 14 else 0)-
                    (if (!jungler && i%8<4) 40 else 0)+rng.int(0,7)
                if (priority>best) { best=priority; choice=4+i }
            }
        }
        for (i in pits.indices) {
            val pit=pits[i]
            if (pit.hp<=0) continue
            val priority=115+(if (control) 35 else 0)+(if (i==0 && jungler || i==1 && !jungler) 26 else 0)-
                grid.d2(at,pit.cell)/8+(if (pit.engaged) 12 else 0)
            if (priority>best) { best=priority; choice=pit.lane }
        }
        decision[id]=choice
        review[id]=now+10+p.skill.macro/12
        return choice
    }

    private val firstCamp=IntArray(2) { s->
        val route=when {
            revision<15 || focus[s] in 0..2 -> focus[s]
            plans[s]==Plan.RUSH -> 2
            else -> {
                // Start on the side that needs cover. The coach only compares
                // the public draft and the team's own opening assignments.
                fun pressure(side:Int,r:Int):Int {
                    val hero=champions[side*6+r]
                    return hero.hp/12 + hero.reach/4 + hero.kit.skills.first().power/6
                }
                val upper=pressure(1-s,0)-pressure(s,0)
                val lower=pressure(1-s,3)+pressure(1-s,4)-pressure(s,3)-pressure(s,4)
                if (lower>=upper) 2 else 0
            }
        }
        4+s*8+if (route==2-s*2) 4 else 0
    }

    // Path to a friendly buff before it wakes, clear nearby camps, then
    // consider a gank. Do not read the uptime of any unseen enemy camp.
    private fun clearRoute(p:UnitState):Int {
        val s=p.side
        if (now<ambushUntil[s]) return gankLane[s]
        val home=s*8
        val held=decision[p.id]-4
        if (now<=24) return firstCamp[s]
        if (held in home..home+7 && camps[held].hp>0) return held+4
        // Look for a lane partner who can see an exposed enemy. Pressure
        // can leave after two camps. Control finishes a longer farm route.
        val minimum=when(plans[s]) { Plan.RUSH->2; Plan.BALANCED->4; Plan.CONTROL->6 }
        if (revision<25 && kits[p.id].clears>=minimum && gankLane[s]<0) {
            var best=0
            for (l in 0..2) {
                val partner=units[s*6+when(l) { 0->0; 1->2; else->3 }]
                val id=partner.focus
                if (!partner.alive || id<0 || !units[id].alive || !sees(partner,id)) continue
                val enemy=units[id]
                val distance=grid.d2(pos[id],pos[p.id])
                if (distance>225 || grid.d2(pos[id],towers[(1-s)*3+l].cell)<=36) continue
                val exposed=grid.d2(pos[id],towers[s*3+l].cell)<64
                val appeal=(if (l==focus[s]) 42 else 0)+(if (exposed) 32 else 0)+
                    (if (plans[s]==Plan.RUSH) 28 else 0)+(100-100*enemy.hp/enemy.max)-distance/8
                if (appeal>best) { best=appeal; gankLane[s]=l }
            }
            if (best>0) {
                ambushUntil[s]=now+20
                return gankLane[s]
            }
        }
        var best=Int.MAX_VALUE
        var pick=-1
        for (i in home..home+7) if (camps[i].hp>0) {
            val cost=grid.d2(pos[p.id],camps[i].cell)-(if (i%4==0) 28 else 0)
            if (cost<best) { pick=i; best=cost }
        }
        return if (pick<0) rotate(p) else pick+4
    }

    // Teams can plan around published spawn times. A wave threatening home
    // takes precedence, and a losing squad can concede instead of trickling in.
    private val rally=IntArray(2) { -1 }
    private val commitUntil=IntArray(2)
    private val regroup=IntArray(2)
    private val nextLook=IntArray(2)
    private fun calls() {
        for(s in 0..1) {
            val start=6*s
            if (now<firstPit-12) {
                val j=units[start+1]
                if(now<36 || now>=80 || now<nextLook[s] || !j.alive || j.hp*3<j.max ||
                    kits[j.id].clears < (if(plans[s]==Plan.CONTROL) 2 else 1)) continue
                nextLook[s]=now+4
                var best=0
                var pick=-1
                for(l in 0..2) {
                    val mate=units[start+if(l==0) 0 else l+1]
                    if(!mate.alive || retreat[mate.id]) continue
                    for(i in (1-s)*6 until (2-s)*6) {
                        val cell=pos[i]
                        if(!units[i].alive || !sees(mate,i) || grid.d2(pos[mate.id],cell)>49 ||
                            grid.d2(towers[(1-s)*3+l].cell,cell)<=36) continue
                        val d=grid.d2(pos[j.id],cell)
                        if(d>400) continue
                        val weight=34+(if(l==focus[s]) 28 else 0)+(if(plans[s]==Plan.RUSH) 15 else 0)+
                            50-units[i].hp*50/units[i].max-d/9
                        if(weight>best) { best=weight; pick=l }
                    }
                }
                if(pick>=0) {
                    gankLane[s]=pick
                    ambushUntil[s]=now+22
                    nextLook[s]=now+27
                }
                continue
            }
            val active=rally[s]
            if(active>=0) {
                if((pits[active].hp>0 || pits[active].wake-now in 1..16) && now<commitUntil[s]) continue
                rally[s]=-1
                // The new banks take longer to cross. Reassess in time to walk
                // to the next spawn (40 or 44 ticks, including setup), while
                // keeping the four healthy members and lane defence checks.
                regroup[s]=now+when {
                    expanded -> 20 // Leave eight more ticks for the longer approach.
                    revision>=29 -> 28
                    else -> 48
                }
            }
            if(now>=304 || now<regroup[s] || (0..5).count {
                    val u=units[start+it]; u.alive && u.hp*3>=u.max && !retreat[u.id]
                }<4) continue
            val pick=pits.indices.filter { pits[it].hp>0 || pits[it].wake-now in 1..16 }.minByOrNull {
                grid.d2(pos[start+1],pits[it].cell) - (if(it==focus[s]) 64 else 0)
            } ?: continue
            rally[s]=pick
            commitUntil[s]=now+if(plans[s]==Plan.CONTROL) 52 else 40
        }
    }

    private fun join(p:UnitState):Int {
        val s=p.side
        val pit=pits.getOrNull(rally[s]) ?: return -1
        if((pit.hp<=0 && pit.wake-now !in 1..16) || p.hp*3<p.max || retreat[p.id]) return -1
        if(p.role==0 || p.role==3) {
            val l=if(p.role==0) 0 else 2
            if(now<142 && (plans[s]==Plan.RUSH || plans[s]==Plan.BALANCED && l==2)) return -1
            val enemy=waves[(1-s)*3+l]
            if(enemy.hp>0 && grid.d2(enemy.cell,homes[s])<90) return -1
            // Side pressure earns a trade only if the enemy tower can actually be hit.
            val own=waves[s*3+l]
            if(plans[s]!=Plan.CONTROL && own.hp>0 && grid.d2(own.cell,target(s,l).cell)<=36 &&
                (plans[s]==Plan.RUSH || focus[s]==l)) return -1
        }
        return pit.lane
    }

    private fun assignment(p: UnitState): Int {
        val s=p.side
        val r=p.role
        if(revision>=25) {
            val job=join(p)
            if(job>=0) return job
            if(opening && r==1 && now<ambushUntil[s]) return gankLane[s]
        }
        if(tides && r==1) for(pit in pits) {
            // A nearby jungler abandons a camp for a visible steal window.
            if(pit.hp in 1..pit.max/3 && touching(pos[p.id],pit.cell,sight(p))) return pit.lane
        }
        if(wide && (r==1 || r==5) && raids[s]>=0) return 4+raids[s]
        if (opening) {
            val priority=focus[s].takeIf { it in 0..2 } ?: if (plans[s]==Plan.RUSH) 1 else 0
            return when (r) {
                0 -> 0
                1 -> if (now<80 || now<ambushUntil[s]) clearRoute(p) else rotate(p)
                2 -> 1
                3,4 -> 2
                else -> if (now<60) priority else rotate(p)
            }
        }
        if (forest && now<310 && (r==1 || r==5 || r==2 && plans[s]==Plan.CONTROL)) {
            return rotate(p)
        }
        if (!wild) {
            if (r==1 && camps[s].hp>0 && boss.hp==0 && now<240) return 4
            if (boss.hp>0 && (r==1 || r==5 || plans[s]==Plan.CONTROL && r==2)) return 3
        } else if (now<310) {
            val jungle=r==1
            val roamer=r==5
            val control=plans[s]==Plan.CONTROL
            if (jungle || roamer || control && r==2) {
                // Split pressure across the two banks. Control also sends mid to secure a pit.
                val prefer=if (jungle || (control && r==2)) 0 else 1
                val pit=if (pits[prefer].hp>0) prefer else 1-prefer
                if (pits[pit].hp>0 && (jungle || roamer || control))
                    return if (pit==0) 3 else 12
                if (jungle || roamer && now<36) {
                    val start=if (jungle) 0 else 2
                    for (i in 0..3) {
                        val idx=s*4+(start+i)%4
                        if (camps[idx].hp>0) return 4+idx
                    }
                }
            }
        }
        if (r==0) return 0
        if (r==2) return 1
        if (r==3 || r==4) return 2
        if (plans[s]==Plan.RUSH && now<85) return 1
        if (r==5 && plans[s]!=Plan.RUSH) {
            for (i in 0..2) if (grid.d2(waves[(1-s)*3+i].cell,homes[s])<64) return i
        }
        // Look for a breached lane, otherwise change gank route each wave.
        for (i in 0..2) if (towers[(1-s)*3+i].kind==Piece.HEART) return i
        return (s+now/44+if (r==5) 1 else 0)%3
    }

    private fun target(s: Int,l: Int): Entity {
        if (l==south) return pits[1]
        if (l>=4) return camps[if (wild) l-4 else s]
        if (l==3) return boss
        return towers[(1-s)*3+l]
    }

    private fun touching(a: Int,b: Int,reach: Int)=grid.d2(a,b)<=reach && grid.clear(a,b)
    private fun basicReach(p: UnitState)=champions.getOrNull(p.id)?.reach ?: when(p.role) { 3->36; 2,4->25; else->2 }

    // A wave is the front line. Ranged laners hold behind it and melee
    // laners step up to the minions. Never dive a tower without an escort.
    private fun followWave(p:UnitState,l:Int,goal:Entity) {
        val at=pos[p.id]
        val s=p.side
        val own=waves[s*3+l]
        val foe=waves[(1-s)*3+l]
        val reach=basicReach(p)
        val escorted=own.hp>0 && touching(own.cell,goal.cell,36)
        val safe=towers[s*3+l].cell
        if (!escorted && grid.d2(at,goal.cell)<=36) {
            walk(p,safe)
            return
        }
        if (foe.hp>0 && touching(at,foe.cell,reach)) return
        if (escorted && touching(at,goal.cell,reach)) return
        if (own.hp<=0 || grid.d2(own.cell,homes[s])<36 && now>16) {
            if (foe.hp>0 && touching(foe.cell,safe,36)) walk(p,foe.cell)
            else if (grid.d2(at,safe)>2) walk(p,safe)
            return
        }
        val clash=foe.hp>0 && touching(own.cell,foe.cell,9)
        val dest=when {
            clash -> foe.cell
            escorted -> goal.cell
            reach>2 && touching(at,own.cell,if (p.role==4) 4 else 9) -> return
            else -> own.cell
        }
        if (at!=dest) walk(p,dest)
    }

    // During the first pit fights, side laners still collect an incoming
    // wave unless the play is close enough to join or their tower is gone.
    private fun workLane(p:UnitState,l:Int):Boolean {
        if (l !in 0..2 || !laning) return false
        if (opening) return true
        if (now>=220 || p.role!=0 && p.role!=3 || towers[p.side*3+l].kind!=Piece.SPIRE) return false
        if (pits.any { it.hp>0 && it.engaged && grid.d2(it.cell,pos[p.id])<=49 }) return false
        val wave=waves[(1-p.side)*3+l]
        return wave.hp>0 && grid.d2(wave.cell,pos[p.id])<=64
    }

    private fun move(p: UnitState) {
        val s=p.side
        val at=pos[p.id]
        val l=assignment(p)
        lane[p.id]=l
        if (laning) decision[p.id]=l
        val goal=target(s,l)
        if (p.hp<p.max/5 && now<290 && goal.kind!=Piece.HEART) retreat[p.id]=true
        if (retreat[p.id]) {
            if (grid.d2(at,homes[s])>2) walk(p,homes[s])
            else {
                val gain=min(p.max-p.hp,40)
                p.hp+=gain
                mark(p,p,Effect.HEAL,"Fountain",gain)
                if (p.hp==p.max) { retreat[p.id]=false; p.aide=-1 }
            }
            return
        }
        if(tides && (dodge(p) || stalk(p))) return
        if (fronts && l<3 && now<315 && goal.kind==Piece.SPIRE &&
            grid.d2(at,goal.cell)<=40 && !protectedByWave(s,l,goal.cell) && goal.hp>25) {
            val own=waves[s*3+l]
            walk(p,if (own.hp>0 && grid.d2(own.cell,goal.cell)>49) own.cell else towers[s*3+l].cell)
            return
        }
        if (workLane(p,l)) {
            if (p.role==1 && now<ambushUntil[s]) {
                val partner=units[s*6+when(l) { 0->0; 1->2; else->3 }]
                val q=find(p)
                val dest=if (q!=null && grid.d2(pos[q.id],pos[partner.id])<64) pos[q.id] else pos[partner.id]
                if (grid.d2(at,dest)>2 && grid.d2(dest,goal.cell)>36) walk(p,dest)
                return
            }
            return followWave(p,l,goal)
        }
        val q=find(p)
        val reach=basicReach(p)
        if(revision>=25 && l==pits.getOrNull(rally[s])?.lane && grid.d2(at,goal.cell)>25 &&
            (q==null || !touching(at,pos[q.id],reach))) {
            walk(p,goal.cell)
            return
        }
        if(wide && raids[s]>=0 && l==raids[s]+4 && p.role==5) {
            // The second player screens the entry instead of stacking on the camp.
            if(q!=null && touching(at,pos[q.id],reach)) return
            if(!touching(at,goal.cell,9)) walk(p,goal.cell)
            return
        }
        if (wild && l>=3 && (q==null || p.role==1 || goal.hp*3<goal.max)) {
            if (!touching(at,goal.cell,reach)) walk(p,goal.cell)
            return
        }
        if (q!=null && now<360) {
            if (grid.d2(at,pos[q.id])>reach) walk(p,pos[q.id])
            return
        }
        if (touching(at,goal.cell,reach)) return
        if (l>=3) { walk(p,goal.cell); return }
        val convoy=waves[s*3+l]
        val enemy=waves[(1-s)*3+l]
        if (enemy.hp>0 && touching(at,enemy.cell,reach)) return
        if (goal.kind==Piece.SPIRE && !touching(convoy.cell,goal.cell,36) && now<300 &&
            grid.d2(at,goal.cell)<27 && convoy.hp>0) {
            walk(p,convoy.cell)
            return
        }
        // Stay with the wave on an outer lane, then turn the corner for the base.
        val outer=l==0 || l==2
        val corner=if (l==0) landmark(2,2) else landmark(28,20)
        val before=if(expanded) {
            val u=if(l==0) at else oppositeCell(at)
            if(s==l/2) u/grid.cols>12 && u%grid.cols<=12 else u%grid.cols>13 && u/grid.cols<=12
        } else if(island) {
            val x=at%grid.cols; val y=at/grid.cols
            if(l==0) (if(s==0) y>10 && x<=10 else x>11 && y<=10)
            else (if(s==0) x<37 && y>=34 else y<34 && x>=38)
        } else when (l) {
            0 -> if (s==0) at/grid.cols>3 && at%grid.cols<6 else at%grid.cols>3 && at/grid.cols<5
            else -> if (s==0) at%grid.cols<27 && at/grid.cols>17 else at/grid.cols<19 && at%grid.cols>24
        }
        val dest=if (outer && before && goal.kind==Piece.SPIRE && goal==spires[outer(1-s,l)]) corner else goal.cell
        if (p.role!=1 && now%4==0 && !nearHome(at,s)) return
        walk(p,dest)
    }
    private fun nearHome(at: Int,s: Int)=grid.d2(at,homes[s])<16

    override fun phase(p:UnitState)=siegeMode && kits[p.id].sprint>now
    override fun brush(at:Int)=super.brush(at) || river==River.GROVE && banks!!.reeds[at]
    override fun scout(side:Int,id:Int):Boolean {
        if(siegeMode && revealedUntil[side]>now && grid.d2(pos[id],reveal[side])<=25) return true
        if(wide) for(i in side*2..side*2+1) if(wards[i]>=0 && now>=swept[i] && grid.clearDistance2(pos[id],wards[i])<=wardRange) return true
        return false
    }
    override fun sight(p:UnitState):Int {
        val reach=if (siegeMode) 7+kits[p.id].stats[5]+(if (trait(p)==9) 1 else 0) else 7
        val range=reach+(if(weather==Weather.STARS) 1 else 0)-(if(night) 2 else 0)
        return range*range
    }
    override fun onBlock(q:UnitState,amount:Int) {
        if (siegeMode) kits[q.id].blinkWard=max(0,kits[q.id].blinkWard-amount)
    }
    override fun incoming(p:UnitState,q:UnitState,damage:Int,type:Effect):Int {
        if (fronts && p.side!=q.side && damage>0 && now<320) {
            // Diving a champion under their turret draws fire, even behind a wave.
            for (tower in spires) if (tower.side==q.side && tower.hp>0 &&
                grid.d2(tower.cell,pos[q.id])<=36 && touching(tower.cell,pos[p.id],25)) {
                if (tower.aggro<0 || tower.expiry<now) {
                    tower.aggro=p.id
                    tower.chain=0
                    tower.expiry=now+6
                }
            }
        }
        if (!siegeMode) return damage
        val defender=kits[q.id]
        if (defender.stasis>now) return 0
        var applied=if (kits[p.id].slow>now) damage*2/3 else damage
        if(tides && lurking[p.id]>=now && !sees(q,p.id) && !scout(q.side,p.id)) {
            lurking[p.id]=0
            ambushes++
            applied+=7
            lastCall="Brush ambush"
            callUntil=now+5
        }
        return max(1,applied-defender.stats[2]-(if (trait(q)==5 && type in basics) 3 else 0)-(if (type!=Effect.SLASH && type!=Effect.ARROW &&
            defender.has(Relic.VEIL)) 4 else 0))
    }
    private val basics=setOf(Effect.SLASH,Effect.ARROW)
    private fun unshield(p:UnitState,q:UnitState,amount:Int,reason:String) {
        val removed=min(amount,q.shield)
        if (removed>0) {
            q.shield-=removed
            onBlock(q,removed)
            mark(p,q,Effect.ARC,reason,block=removed)
        }
    }
    private fun mend(p:UnitState,q:UnitState,power:Int,source:String) {
        val k=kits[p.id]
        val points=min(q.max-q.hp,power+k.stats[3]+if (q.hp*2<q.max && k.has(Relic.BELL)) 12 else 0)
        if (points>0) {
            q.hp+=points
            mark(p,q,Effect.HEAL,source,points)
        }
    }
    private fun bind(q:UnitState,steps:Int) {
        if (!siegeMode || (kits[q.id].resist<=now && kits[q.id].stasis<=now)) q.stun=steps
    }

    // Resolve at most one universal Spell per player per tick. Always check range before spending it.
    private fun cast(p:UnitState,k:TideKit,slot:Int):Boolean {
        val spell=k.spells[slot]
        if (p.stun>0 && spell!=Spell.PURIFY) return false
        val at=pos[p.id]
        val s=p.side
        val danger=p.hp*2<p.max
        var target=p
        var logged=false
        fun enemy(reach:Int)=find(p)?.takeIf { touching(at,pos[it.id],reach) && kits[it.id].stasis<=now }
        when (spell) {
            Spell.SUBJUGATE -> {
                if (lane[p.id]<3) return false
                val mob=this.target(s,lane[p.id])
                if (mob.creature==null || mob.hp<=0 || !touching(at,mob.cell,4)) return false
                val power=26+k.stage*14+p.level*2+k.stats[4]
                val contest=units.any { it.side!=s && it.alive && sees(p,it.id) && grid.d2(pos[it.id],mob.cell)<=16 }
                if (mob.hp>power && (contest || mob.kind==Piece.LEVIATHAN || pits.any { it.hp>0 })) return false
                if (contest && rng.int(0,110)>p.skill.macro+35) return false
                if (record) shots.add(Volley(at,mob.cell,s,false))
                val stage=k.stage
                damage(mob,power,p,execute=true)
                if (stage==3) mend(p,p,16,"Jungle siphon")
            }
            Spell.BLINK -> {
                if (!danger || enemy(16)==null) return false
                val dx=(homes[s]%grid.cols-at%grid.cols).coerceIn(-3,3)
                val dy=(homes[s]/grid.cols-at/grid.cols).coerceIn(-3,3)
                val dest=at+dx+dy*grid.cols
                if (dest==at || !grid.open(dest)) return false
                place(p,dest)
            }
            Spell.SURGE -> {
                if (!danger && enemy(49)==null && pits.none { it.hp>0 }) return false
                k.sprint=now+8
            }
            Spell.RESTORE -> {
                val friend=units.filter { it!=p && it.side==s && it.alive && touching(at,pos[it.id],25) }
                    .maxByOrNull { it.max-it.hp }
                if (!danger && (friend==null || friend.hp*2>=friend.max)) return false
                mend(p,p,26+p.level,spell.title)
                if (friend!=null) mend(p,friend,26+p.level,spell.title)
                logged=true
            }
            Spell.AEGIS -> {
                if (p.hp*3>p.max*2 || enemy(36)==null) return false
                k.blinkWard=28+2*p.level+k.stats[3]
                k.wardUntil=now+12
                p.shield+=k.blinkWard
                mark(p,p,Effect.SHIELD,spell.title,k.blinkWard)
                logged=true
            }
            Spell.PURIFY -> {
                if (p.stun==0 && k.slow<=now) return false
                p.stun=0
                k.slow=0
                k.resist=now+8
            }
            Spell.EXECUTE -> {
                val q=enemy(9) ?: return false
                if (q.hp*3>q.max) return false
                hurt(p,q,9+(q.max-q.hp)/4,spell.fx,spell.title)
                logged=true
            }
            Spell.SUPPRESS -> {
                target=enemy(16) ?: return false
                if (kits[target.id].resist>now) return false
                kits[target.id].slow=now+12
            }
            Spell.WARP -> {
                if (now<30 || !nearHome(at,s) || danger) return false
                val wave=waves[s*3+p.role.coerceAtMost(2)]
                if (wave.hp<=0 || grid.d2(at,wave.cell)<49) return false
                k.channelHp=p.hp
                k.channel=now+4
                k.warpLane=wave.lane
            }
            Spell.OVERDRIVE -> {
                target=enemy(basicReach(p)) ?: return false
                k.overdrive=now+16
            }
            Spell.PETRIFY -> {
                target=enemy(5) ?: return false
                for (q in units) if (q.alive && q.side!=s && touching(at,pos[q.id],5)) bind(q,3)
            }
            Spell.STASIS -> {
                if (p.hp*3>p.max || enemy(36)==null) return false
                k.stasis=now+4
                p.stun=0
            }
            Spell.REVEAL -> {
                val pit=pits.firstOrNull { it.hp>0 && grid.d2(at,it.cell)<=100 }
                if (pit==null && enemy(36)==null) return false
                reveal[s]=pit?.cell ?: at
                revealedUntil[s]=now+16
            }
            Spell.FORTIFY -> {
                val tower=towers.firstOrNull { it.side==s && it.engaged && it.hp in 1 until it.max &&
                    it.kind in listOf(Piece.SPIRE,Piece.GUARD) && it.fortify<=now && touching(at,it.cell,36) }
                    ?: return false
                tower.fortify=now+16
            }
            Spell.DISPEL -> {
                target=enemy(25) ?: return false
                val rival=kits[target.id]
                if (target.shield==0 && rival.overdrive<=now && rival.sprint<=now &&
                    ember[target.id]<=now && spring[target.id]<=now) return false
                unshield(p,target,target.shield,spell.title)
                rival.overdrive=0
                rival.sprint=0
                ember[target.id]=0
                spring[target.id]=0
            }
            Spell.REPLENISH -> {
                if (p.resource>=40) return false
                p.resource=min(if (p.role==2) 120 else 100,p.resource+65)
            }
        }
        if (!logged) mark(p,target,spell.fx,spell.title)
        k.ready[slot]=now+spell.cooldown
        k.casts[slot]++
        return true
    }

    private fun preparation(p:UnitState):Boolean {
        val k=kits[p.id]
        if (k.wardUntil==now) unshield(p,p,k.blinkWard,"Aegis ends")
        if (!p.alive) return false
        if (k.has(Relic.ORBIT)) p.resource=min(if (p.role==2) 120 else 100,p.resource+2)
        if (now%12==0 && k.has(Relic.TIDE)) mend(p,p,4,"Salt spring")
        if (k.channel>0) {
            val wave=waves[p.side*3+k.warpLane]
            if (p.stun>0 || p.hp<k.channelHp || wave.hp==0) k.channel=0
            else if (k.channel==now) { place(p,wave.cell); k.channel=0 }
            else return false
        }
        if (k.stasis>now) return false
        if(tides && p.role==1 && p.stun==0) {
            for(pit in pits) if(pit.hp in 1..pit.max/3 && touching(pos[p.id],pit.cell,4)) lane[p.id]=pit.lane
        }
        for (i in 0..1) if (k.ready[i]<=now && cast(p,k,i)) break
        return k.stasis<=now && k.channel==0
    }

    private fun hit(p: UnitState,q: UnitState) {
        val kit=kits.getOrNull(p.id)
        val hero=champions.getOrNull(p.id)
        val delta=attackBonus[p.side]-armour[q.side]+(if (ember[p.id]>now) 6 else 0)+
            (if (trait(p)==2 && q.hp*3<q.max) 7 else 0)+(hero?.perLevel ?: 0)*(p.level-1)/4
        val index=p.spell%5
        val skill=(hero?.kit ?: Arsenal.heroes[p.id]).skills.getOrNull(index)
        val distance=grid.d2(pos[p.id],pos[q.id])
        val ult=index==3
        val cost=if (ult) 40 else 20
        val reach=when (skill?.kind) {
            Effect.DASH, Effect.HOOK -> 25
            Effect.SLASH -> 2
            Effect.NOVA -> 5
            else -> if (p.role in 2..4) 36 else 9
        }
        if (skill==null || p.resource<cost || distance>reach) {
            if (distance>basicReach(p)) return
            if (skill==null || hero!=null && distance>reach) p.spell++
            val rapid=kit!=null && kit.overdrive>now
            p.next=now+if (rapid) 2 else 3
            if (kit!=null && ++kit.strikes%3==0 && kit.has(Relic.FANG)) mend(p,p,9,"Gale fang")
            when(trait(p)) {
                0 -> if (p.hp*2<p.max) mend(p,p,5,"Lifeline")
                4 -> p.resource=min(100,p.resource+9)
                6 -> if (kit!!.strikes%3==0) p.next=now+2
            }
            if (hero!=null && kit!=null) {
                if (hero.signature==2 && q.stun>0) p.resource=min(100,p.resource+12)
                if (kit.tempo>0 && kit.strikes%(5-min(3,kit.tempo))==0) p.next=now+2
            }
            hurt(p,q,(if (p.role==3) 26 else 18)+p.level+delta+(kit?.stats?.get(0) ?: 0)+(if (rapid) 8 else 0),
                if (basicReach(p)>2) Effect.ARROW else Effect.SLASH,"Strike")
            return
        }
        p.spell++
        p.next=now+if (spring[p.id]>now) 3 else 4
        p.resource-=cost
        val type=skill.kind
        if (hero!=null && kit!=null) when (hero.signature) {
            0 -> if (ult) {
                p.shield+=14
                mark(p,p,Effect.SHIELD,"Breakwater",14)
            }
            1 -> if (index==1 && kits[q.id].resist<=now) kits[q.id].slow=now+3
            4 -> if (index==0 && q.shield>0) unshield(p,q,12,"Piercer")
            5 -> if (index==2) kit.sprint=now+3
            6 -> if (ult) { reveal[p.side]=pos[q.id]; revealedUntil[p.side]=now+10 }
            7 -> if (index==2) p.resource=min(100,p.resource+16)
        }
        when (type) {
            Effect.SHIELD,Effect.HEAL -> {
                val extra=if (kit==null) 0 else kit.stats[3]+(if (trait(p)==3) 8 else 0)+(if (kit.has(Relic.BELL) && p.hp*2<p.max) 12 else 0)
                aid(p,if (extra==0) skill else skill.copy(power=skill.power+extra),ult)
                return
            }
            Effect.DASH,Effect.HOOK -> if (!siegeMode || kits[q.id].stasis<=now &&
                (type==Effect.DASH || kits[q.id].resist<=now)) {
                val mover=if (type==Effect.DASH) p else q
                val destination=pos[if (type==Effect.DASH) q.id else p.id]
                repeat(4) {
                    if (grid.d2(pos[mover.id],destination)>2)
                        place(mover,grid.step(pos[mover.id],destination))
                }
            }
            Effect.ROOT -> bind(q,3)
            Effect.ICE -> bind(q,2)
            else -> Unit
        }
        val damage=(skill.power*(.54+(p.skill.precision+p.skill.macro+p.skill.teamwork)/340.0) +
            p.level+rng.int(-4,5)).toInt()+delta+(kit?.stats?.get(1) ?: 0)+
            (if (kit!=null && kit.has(Relic.TORCH) && q.stun>0) 10 else 0)
        val before=q.hp
        hurt(p,q,damage,type,skill.title,ult)
        if (hero?.signature==3 && ult && q.hp<before) mend(p,p,(before-q.hp)/4,"Leech")
        if (type==Effect.NOVA || type==Effect.STORM || type==Effect.FLAME || type==Effect.ARC) {
            for (other in units) if (other.alive && other!=q && other.side==q.side &&
                touching(pos[other.id],pos[q.id],if (ult) 10 else 4))
                hurt(p,other,damage/2,type,skill.title,ult)
        }
    }

    // Minion damage, including allied projectiles, competes for the last hit.
    // Supports leave uncontested farm to a nearby carry. Trades cost time
    // that could have been spent on a minion or a plate.
    private fun laneAction(p:UnitState,q:UnitState?) {
        val l=lane[p.id]
        val at=pos[p.id]
        val own=waves[p.side*3+l]
        val foe=waves[(1-p.side)*3+l]
        val reach=basicReach(p)
        if (p.role==1 && now<ambushUntil[p.side]) {
            if (q!=null && grid.d2(pos[q.id],target(p.side,l).cell)>36) hit(p,q)
            return
        }
        val inReach=foe.hp>0 && touching(at,foe.cell,reach)
        val yieldFarm=(p.role==4 || p.role==5 || p.role==1) && units.any { other ->
            other.side==p.side && other.alive && other.role in 0..3 && other.role!=1 &&
                lane[other.id]==l && touching(pos[other.id],foe.cell,basicReach(other)) }
        val front=foe.pack!!
        val strike=13+p.skill.macro/8+p.level+kits[p.id].stats[0]/2
        val finish=inReach && !yieldFarm && front.hp[front.front]<=strike+
            (if(expanded) attackBonus[p.side]+(if(p.role==3) 7 else 0)+(if(ember[p.id]>now) 6 else 0) else 0)
        // Secure the push before rotating. Set up the last hit on full
        // melee minions while still allowing a trade against a weak rival.
        val trim=expanded && inReach && !yieldFarm && when(laneOrders[p.side*3+l]) {
            WaveOrder.CRASH -> true
            WaveOrder.FARM -> front.hp[front.front]>strike*3/2
            else -> false
        }
        if(trim && (q==null || q.hp*5>=q.max)) return siege(p)
        if (!finish && q!=null && touching(at,pos[q.id],reach) && (q.hp<q.max/5 ||
                now>=tradeReady[p.id] && own.hp>0 && grid.d2(own.cell,at)<=36)) {
            hit(p,q)
            tradeReady[p.id]=now+when (plans[p.side]) { Plan.RUSH->if (fronts) 7 else 9; Plan.BALANCED->if (fronts) 9 else 12; Plan.CONTROL->if (fronts) 12 else 15 }
            return
        }
        if (inReach) {
            if(wide) {
                val order=laneOrders[p.side*3+l]
                // Give the advancing enemy pack a small numerical edge while
                // holding. On a slow push trim gradually to keep our archers.
                if(order==WaveOrder.FREEZE && (!finish || front.hp[front.front]>9 && own.hp>0)) return
                if(order==WaveOrder.BUILD && !finish && now%6!=p.id%6) return
            }
            if (!yieldFarm) siege(p)
        } else if (own.hp>0 && touching(own.cell,target(p.side,l).cell,36)) siege(p)
    }

    private fun protectedByWave(s:Int,l:Int,cell:Int):Boolean {
        for (n in 0..2) if (n==l || l<0) {
            val wave=waves[s*3+n]
            if (wave.hp>0 && touching(wave.cell,cell,36)) return true
        }
        return false
    }

    // A final blow can remove an entire cohort before the frame is captured.
    // Keep its replay slot and victim, even when the next cohort takes over.
    private fun shot(from:Int,obj:Entity,s:Int,melee:Boolean,power:Int,hero:Int=-1,archer:Int=-1) {
        val pack=obj.pack
        if(!expanded || pack==null) {
            shots.add(Volley(from,obj.cell,s,melee,attacker=hero,firingMember=archer))
            return
        }
        val id=obj.side*3+obj.lane
        val slot=if(slots[id]===obj) id else slots.size+structures.sumOf { it.size }+reserves.indexOf(obj)
        val health=pack.hp[pack.front]
        val loss=min(health,if(now<obj.fortify) max(1,power/2) else power)
        shots.add(Volley(from,obj.cell,s,melee,damage=loss,attacker=hero,wave=slot,
            member=pack.front,lastHit=loss==health,firingMember=archer))
    }

    private fun siege(p: UnitState) {
        val l=lane[p.id]
        val s=p.side
        val goal=target(s,l)
        val at=pos[p.id]
        val reach=basicReach(p)
        val enemy=if (l<3) waves[(1-s)*3+l] else null
        val obj=when {
            laning && enemy!=null && enemy.hp>0 && touching(at,enemy.cell,reach) -> enemy
            goal.hp>0 && touching(at,goal.cell,reach) -> goal
            enemy!=null && enemy.hp>0 && touching(at,enemy.cell,reach) -> enemy
            else -> return
        }
        val boost=(if (ember[p.id]>now) 6 else 0) + attackBonus[s] +
            (if (ram[s]>now && (obj.kind==Piece.SPIRE || obj.kind==Piece.HEART)) 12 else 0)
        val gear=kits.getOrNull(p.id)
        val weapon=if (gear==null) 0 else gear.stats[0]/2+when {
            obj.creature!=null -> gear.stats[4]+(if (trait(p)==8) 6 else 0)
            obj.kind!=Piece.WAVE -> gear.stats[6]+(if (trait(p)==7) 4 else 0)+(if (gear.has(Relic.HAMMER)) 8 else 0)
            else -> 0
        }
        val power=13+weapon+boost+p.skill.macro/8+p.level+(if (surge[s]>now) 10 else 0)+
            (if (p.role==3 || p.role==1 && l>=3) 7 else 0)+(if (now>320) 40 else 0)
        if (record) shot(at,obj,s,reach==2,power,hero=p.id)
        p.next=now+3
        damage(obj,power,p)
    }

    private fun damage(obj: Entity, amount: Int,p: UnitState,byWave: Boolean=false,execute:Boolean=false) {
        val front=obj.pack?.front
        val structure=fronts && obj.side>=0 && front==null
        val escort=if (!structure || byWave) true else protectedByWave(p.side,obj.lane,obj.cell)
        val incoming=when {
            structure -> LaneRoad.impact(amount,escort,opening,obj.kind==Piece.SPIRE)
            wide && obj.kind==Piece.LEVIATHAN -> {
                obj.lastContact=now
                if(execute) amount else max(1, amount*((if(night) 80 else 100)-
                    (if(weather==Weather.FROST) 10 else 0))/100)
            }
            night && obj.kind==Piece.CAMP -> max(1,amount*4/5)
            else -> amount
        }
        if(tides && obj.kind==Piece.LEVIATHAN) {
            val fight=fights[if(obj===boss) 0 else 1]
            if(!obj.engaged) fight.ready=now+2
            fight.dealt[p.side]+=min(obj.hp,incoming)
        }
        obj.take(if (now<obj.fortify) max(1,incoming/2) else incoming)
        obj.engaged=true
        if (laning && front!=null) {
            if (!byWave && obj.pack.front>front) {
                farm[p.id]++
                val bounty=if (front<3) 17 else 12
                kits[p.id].gold+=bounty
                money[p.side]+=bounty
            }
            if (obj.hp==0) retire(obj)
            return
        }
        if (obj.hp>0) return
        val s=p.side
        money[s]+=when (obj.kind) {
            Piece.WAVE -> 65
            Piece.CAMP -> 95
            else -> 155
        }
        if (siegeMode) {
            val kit=kits[p.id]
            kit.gold+=when(obj.kind) {
                Piece.CAMP -> 85+if (kit.has(Relic.TUSK)) 45 else 0
                Piece.WAVE -> 32
                else -> 65
            }
            if (obj.creature!=null && p.role==1) kit.clears++
            if (obj.kind==Piece.SPIRE || obj.kind==Piece.GUARD || obj.kind==Piece.INHIBITOR) {
                val side=obj.side
                // Recompute all three lanes because the two guardians are shared.
                for (l in 0..2) {
                    val offset=outer(side,l)
                    val inhib=inhibitors[side*3+l]
                    val near=side*2+if (l==2 && side==0 || l==0 && side==1) 1 else 0
                    towers[side*3+l]=(offset..offset+2).firstOrNull { spires[it].hp>0 }?.let { spires[it] }
                        ?: inhib.takeIf { it.hp>0 } ?: guards[near].takeIf { it.hp>0 }
                        ?: guards[near xor 1].takeIf { it.hp>0 } ?: hearts[side]
                }
                zone=if (obj.lane>=0) obj.lane else 1
                outcome=when(obj.kind) {
                    Piece.INHIBITOR -> "Inhibitor down"
                    Piece.GUARD -> "Base turret down"
                    else -> "Tower down"
                }
                lastCall=outcome
                callUntil=now+8
                event(if (obj.kind==Piece.INHIBITOR) Action.INHIBITOR else Action.TOWER,p.id)
                if (!byWave) mark(p,p,Effect.BREACH,outcome)
                return
            }
        }
        if (obj.creature!=null) { reward(obj,p); return }
        when (obj.kind) {
            Piece.WAVE -> obj.wake=now+6
            Piece.CAMP -> obj.wake=now+90
            Piece.LEVIATHAN -> {
                obj.wake=now+96
                surge[s]=now+64
                zone=3
                outcome="Swell secured"
                event(Action.SURGE,p.id)
                mark(p,p,Effect.SURGE,outcome)
            }
            Piece.GUARD,Piece.INHIBITOR -> error("Invalid legacy defence")
            Piece.SPIRE -> {
                val inner=spires[obj.side*6+2*obj.lane+1]
                towers[obj.side*3+obj.lane]=if (inner.hp==0) hearts[obj.side] else inner
                zone=obj.lane
                outcome="Tower down"
                event(Action.TOWER,p.id)
                if (!byWave) mark(p,p,Effect.BREACH,outcome)
            }
            Piece.HEART -> {
                winner=s
                outcome="Heart shattered"
                event(Action.CORE,p.id)
                if (!byWave) mark(p,p,Effect.BREACH,outcome)
            }
        }
    }

    private fun wave(w: Entity, leader:Entity?=null) {
        val s=w.side
        val l=w.lane
        if (w.hp<=0) {
            if (now>=w.wake) { w.hp=w.max; w.pack?.reset(); w.cell=homes[s] }
            return
        }
        val obj=target(s,l)
        val opposite=waves[(1-s)*3+l]
        if (w.pack!=null) {
            val victim=when {
                touching(w.cell,obj.cell,9) -> obj
                opposite.hp>0 && touching(w.cell,opposite.cell,9) -> opposite
                else -> null
            }
            if (victim!=null) {
                val close=grid.d2(w.cell,victim.cell)<=2
                for (i in w.pack.front..4) {
                    if ((now+i)%3!=0 || (i<3 && !close)) continue
                    val power=(if (i<3) (if(night) 4 else 3) else if(weather==Weather.FROST) 5 else 4)+(if (siegeMode && inhibitors[(1-s)*3+l].hp==0) 6 else 0)+brood[s]+(if (surge[s]>now || now>280) 4 else 0)
                    if (record) shot(w.cell,victim,s,i<3,power,archer=i)
                    damage(victim,power,units[s*6+when(l) { 0->0;1->2;else->3 }],byWave=true)
                    if (victim.hp==0) return
                }
                if (close || w.pack.front>=3) return
            }
        }
        val inRange=touching(w.cell,obj.cell,4)
        val vsWave=opposite.hp>0 && touching(w.cell,opposite.cell,5)
        if (!wild && (vsWave || inRange)) {
            if (now%3==0) {
                val victim=if (inRange) obj else opposite
                if (record) shots.add(Volley(w.cell,victim.cell,s,false))
                // The wave belongs to its lane's starter, who receives its last hits.
                damage(victim,if (surge[s]>now || now>280) 30 else 13,units[s*6+when(l) { 0->0;1->2;else->3 }],byWave=true)
            }
        } else if (opening || weather==Weather.WIND || fronts && now%3!=0 || now%2==0 || now>280) {
            if (fronts) {
                // A controlled push lets the lane partner catch up before
                // the crash. A freeze never stops a wave outside combat.
                if(wide && laneOrders[s*3+l]==WaveOrder.BUILD && opposite.hp>0 &&
                    grid.d2(w.cell,opposite.cell)<=36 && now%2==0) return
                // Rear ranks can shoot over the front. They never walk through it.
                if(leader!=null && waveStep(l,s,w.cell)==leader.cell) return
                w.cell=if(wide) waveStep(l,s,w.cell) else LaneRoad.next(l,s,w.cell)
                return
            }
            val x=w.cell%grid.cols
            val y=w.cell/grid.cols
            val dest=when {
                l==0 && (if (s==0) y>2 && x<=3 else x>2 && y<=3) && obj==spires[outer(1-s,0)] -> landmark(2,2)
                l==2 && (if (s==0) x<28 && y>=19 else y<20 && x>=27) && obj==spires[outer(1-s,2)] -> landmark(28,20)
                else -> obj.cell
            }
            w.cell=grid.step(w.cell,dest)
        }
    }

    private fun defend(obj: Entity) {
        if (obj.hp==0 || obj.creature!=null && !obj.engaged) return
        val s=obj.side
        if (s>=0) {
            val wave=if (obj.kind==Piece.GUARD) {
                val first=(1-s)*3
                waves[(first..first+2).minBy { if (waves[it].hp>0) grid.d2(obj.cell,waves[it].cell) else Int.MAX_VALUE }]
            } else waves[(1-s)*3+obj.lane]
            if (fronts && obj.aggro>=0 && (obj.expiry<now || !units[obj.aggro].alive ||
                !touching(obj.cell,pos[obj.aggro],36))) {
                obj.aggro=-1
                obj.chain=0
            }
            if (obj.aggro<0 && wave.hp>0 && touching(obj.cell,wave.cell,36)) {
                val power=if(expanded) 24 else 16
                if (record) shot(obj.cell,wave,s,false,power)
                wave.take(power)
                if (wave.hp==0) retire(wave)
                return
            }
        }
        var nearest: UnitState?=null
        val pit=wide && obj.kind==Piece.LEVIATHAN
        var best=if(pit) 36 else if (s<0) 9 else 25
        for (p in units) if (p.side!=s && p.alive) {
            val d=grid.d2(pos[p.id],obj.cell)
            if (d<=best && grid.clear(obj.cell,pos[p.id])) { best=d; nearest=p }
        }
        val q=if (obj.aggro>=0) units[obj.aggro] else nearest ?: return
        if (fronts && s>=0) {
            obj.chain=if (obj.aggro==q.id) min(3,obj.chain+1) else 0
            obj.aggro=q.id
            obj.expiry=now+5
        }
        if (siegeMode && kits[q.id].stasis>now) return
        val reduction=if (!siegeMode) 0 else kits[q.id].stats[2]+
            (if (s>=0 && kits[q.id].has(Relic.BUCKLER)) 3 else 0)
        val damage=max(1,(if (pit) (if(night) 30 else 23) else if (s<0) (if(night) 15 else 11) else if (fronts) 30+obj.chain*11 else 24)-reduction)
        environmentHit(obj,q,damage)
    }

    private fun environmentHit(obj:Entity,q:UnitState,damage:Int) {
        val s=obj.side
        val block=min(q.shield,damage)
        onBlock(q,block)
        q.shield-=block
        val lost=min(q.hp,damage-block)
        q.hp-=lost
        if (record) shots.add(Volley(obj.cell,pos[q.id],s,false,q.id,lost,block))
        if (q.hp==0) {
            // Neutral and tower finishes credit the last aggressor, otherwise their opposing role.
            kill(units[if (q.aide>=0) q.aide else (1-q.side)*6+q.role],q)
        }
    }

    // Resolve the same area shown by the telegraph. The marked tile never follows a dodging hero.
    private fun pitAttacks() {
        for(i in pits.indices) {
            val pit=pits[i]
            val fight=fights[i]
            if(!pit.engaged || pit.hp<=0) continue
            val cast=fight.cast
            if(cast!=null) {
                if(cast.left>1) { fight.cast=cast.copy(left=cast.left-1); continue }
                for(p in units) if(p.alive && kits[p.id].stasis<=now &&
                    cast.pattern.hits(grid.clearDistance2(pos[p.id],cast.cell))) {
                    val raw=(if(night) 34 else 27)+if(pit.hp*3<pit.max) 8 else 0
                    environmentHit(pit,p,max(3,raw-kits[p.id].stats[2]))
                }
                fight.cast=null
                fight.ready=now+if(pit.hp*3<pit.max) 4 else 8
            } else if(now>=fight.ready) {
                var centre=pit.cell
                var distance=49
                for(p in units) if(p.alive) {
                    val d=grid.clearDistance2(pos[p.id],pit.cell)
                    if(d<=distance) { distance=d; centre=pos[p.id] }
                }
                if(centre==pit.cell && units.none { it.alive && pos[it.id]==pit.cell }) continue
                val pattern=SurgePattern.entries[(pit.creature!!.ordinal+fight.phase++)%3]
                fight.cast=Warning(pit.cell,if(pattern==SurgePattern.HUNT) centre else pit.cell,
                    pattern,if(pit.hp*3<pit.max) 4 else 6)
            }
        }
    }
    private fun dodge(p:UnitState):Boolean {
        for(fight in fights) {
            val cast=fight.cast ?: continue
            val at=pos[p.id]
            if(!touching(at,cast.cell,49)) continue
            // Stay for a possible execute or delay reacting if macro is poor.
            if(p.role==1 && pits.any { it.cell==cast.source && it.hp in 1..95 }) continue
            if(cast.left>2+p.skill.macro/25) continue
            val d=grid.d2(at,cast.cell)
            if(!cast.pattern.hits(d)) {
                if(cast.left==1 && grid.d2(pos[p.id],cast.source)<=36) return true
                continue
            }
            val inward=cast.pattern==SurgePattern.EYE && d<13
            var best=at
            for(delta in grid.steps) {
                val cell=at+delta
                if(!grid.open(cell) || !grid.clear(at,cell) || units.any { it.alive && pos[it.id]==cell }) continue
                val gain=grid.d2(cell,cast.cell)-grid.d2(best,cast.cell)
                if(if(inward) gain<0 else gain>0) best=cell
            }
            if(best!=at) { place(p,best); return true }
        }
        return false
    }

    // Place from within three unobstructed tiles. Avoid stacking both
    // allied wards on one crossing and favour brush overlooking the river.
    private fun wardSite(at:Int,slot:Int):Int {
        val ally=wards[slot xor 1]
        var best=-1
        var value=Int.MIN_VALUE
        for(y in -3..3) for(x in -3..3) {
            val d=x*x+y*y
            if(d>9) continue
            val n=at+y*grid.cols+x
            if(n !in 0 until grid.cols*grid.rows || grid.d2(at,n)!=d || !grid.open(n) || !grid.clear(at,n) ||
                ally>=0 && grid.d2(n,ally)<16 || n in wards || pits.any { grid.d2(n,it.cell)<6 }) continue
            val riverDistance=abs(10*(n/grid.cols)-9*(n%grid.cols))
            val score=(if(brush(n)) 65 else if(grid.tile(n)=='~') 20 else 0) -
                riverDistance/3 + d - (if(units.any { it.alive && pos[it.id]==n }) 45 else 0)
            if(score>value) { best=n; value=score }
        }
        return best
    }

    // Support and Roamer trade two attacks for vision denial. Scanning itself
    // suppresses sight briefly. The original placement cooldown still applies.
    private fun sweep(p:UnitState):Boolean {
        if(p.role !in 4..5 || p.hp*3<p.max) return false
        for(i in (1-p.side)*2..(1-p.side)*2+1) {
            val cell=wards[i]
            if(cell<0 || !touching(pos[p.id],cell,9)) continue
            swept[i]=now+5
            if(record) shots.add(Volley(pos[p.id],cell,p.side,false))
            p.next=now+2
            if(++wardHits[i]==2) {
                wards[i]=-1
                swept[i]=0
                denied++
                kits[p.id].gold+=12
                lastCall="Ward cleared"
                callUntil=now+5
            }
            return true
        }
        return false
    }

    // An allied ward or teammate can set up a short interception from nearby brush.
    private fun stalk(p:UnitState):Boolean {
        if(p.role!=1 && p.role!=5 || now<36 || now>295 || p.hp*2<p.max) return false
        val id=p.id
        val at=pos[id]
        if(brush(at) && !scout(1-p.side,id)) lurking[id]=now+2
        if(hunt[id]>=0) {
            if(waiting[id]<=now || scout(1-p.side,id) || find(p)!=null) hunt[id]=-1
            else {
                if(hunt[id]!=at) walk(p,hunt[id])
                return true
            }
        }
        if(now<waitAgain[id] || now%4!=0 || pits.any { it.engaged && it.hp>0 && grid.d2(at,it.cell)<=64 }) return false
        for(q in units) {
            if(!q.alive || q.side==p.side || !scout(p.side,q.id) || sees(p,q.id)) continue
            val dest=pos[q.id]
            if(grid.d2(at,dest)>100) continue
            var best=Int.MAX_VALUE
            for(dx in -3..3) for(dy in -3..3) {
                val x=at%grid.cols+dx
                val y=at/grid.cols+dy
                if(x !in 1 until grid.cols-1 || y !in 1 until grid.rows-1) continue
                val cell=y*grid.cols+x
                if(!grid.open(cell) || !brush(cell)) continue
                val cost=grid.d2(at,cell)+grid.clearDistance2(cell,dest)
                if(cost<best && cost<=49) { best=cost; hunt[id]=cell }
            }
            if(hunt[id]>=0) {
                waiting[id]=now+9
                waitAgain[id]=now+32
                walk(p,hunt[id])
                return true
            }
        }
        return false
    }

    private fun conditions() {
        for(obj in pits) if(obj.hp in 1 until obj.max && now-obj.lastContact>12 && now%4==0) {
            // Disengaging gives the monster time to recover before a second attempt.
            obj.hp=min(obj.max,obj.hp+obj.max/8)
            if(obj.hp==obj.max) {
                obj.engaged=false
                if(tides) fights[if(obj===boss) 0 else 1].reset()
            }
        }
        for(i in wards.indices) {
            if(now>=expires[i]) wards[i]=-1
            val s=i/2
            val p=units[s*6+4+i%2]
            val at=pos[p.id]
            if(now>=expires[i]+16 && p.alive && !nearHome(at,s) &&
                (grid.tile(at)=='~' || pits.any { grid.d2(it.cell,at)<=49 } || now%48==0)) {
                val spot=if(revision>=33) wardSite(at,i) else at
                if(spot<0) continue
                wardHits[i]=0
                wards[i]=spot
                expires[i]=now+72
            }
        }
        for(s in 0..1) {
            val j=units[s*6+1]
            val escort=units[s*6+5]
            val current=raids[s]
            if(current>=0 && (!j.alive || !escort.alive || now>=raidingUntil[s] ||
                        j.hp*3<j.max || escort.hp*3<escort.max ||
                        grid.clearDistance2(pos[j.id],camps[current].cell)<=sight(j) && camps[current].hp<=0)) {
                raids[s]=-1
                review[j.id]=now
                review[escort.id]=now
            }
            if(now%4!=0) continue
            for(l in 0..2) {
                val i=s*3+l
                val own=waves[i]
                val foe=waves[(1-s)*3+l]
                val starter=units[s*6+when(l){0->0;1->2;else->3}]
                val distance=grid.d2(towers[i].cell,foe.cell)
                val unsafe=starter.hp*3<starter.max*2 || plans[s]==Plan.CONTROL
                val prepare=now in firstPit-28 until firstPit || pits.any { it.wake-now in 1..22 }
                laneOrders[i]=when {
                    !starter.alive || now>=220 || !workLane(starter,l) -> WaveOrder.FARM
                    foe.hp<=0 || distance<=36 || prepare && now>=firstPit-10 || plans[s]==Plan.RUSH -> WaveOrder.CRASH
                    unsafe && distance<=144 && own.hp<=foe.hp+32 -> WaveOrder.FREEZE
                    own.hp>0 && (prepare || own.hp>foe.hp || plans[s]==Plan.CONTROL) -> WaveOrder.BUILD
                    else -> WaveOrder.FARM
                }
            }
            // A duo can cross into a neighbouring jungle on a pushed wave.
            // Pick a *location*, not a live camp from the opponent's fog.
            if(raids[s]<0 && now in 40..265 && now !in 75..111 && now>=raidingUntil[s]+28 &&
                j.alive && escort.alive && j.hp*2>=j.max && escort.hp*2>=escort.max &&
                kits[j.id].clears>=2 && plans[s]!=Plan.CONTROL && grid.d2(pos[j.id],pos[escort.id])<=196 &&
                !pits.any { it.engaged && it.hp>0 }) {
                val laneLead=(0..2).any { l ->
                    val own=waves[s*3+l]
                    val enemy=waves[(1-s)*3+l]
                    own.hp>0 && (enemy.hp==0 || own.hp>enemy.hp+25) && grid.d2(own.cell,pos[escort.id])<=144
                }
                if(laneLead) {
                    val start=(1-s)*8
                    val camp=(start..start+7).minBy {
                        val cell=camps[it].cell
                        grid.d2(pos[j.id],cell)+grid.d2(pos[escort.id],cell)/2-(if(it%4==0) 24 else 0)
                    }
                    if(grid.d2(pos[j.id],camps[camp].cell)<=196) {
                        raids[s]=camp
                        raidingUntil[s]=now+26
                    }
                }
            }
        }
    }

    override fun advance(): Boolean {
        now++
        if (record) shots.clear()
        if(wide) conditions()
        for (pit in pits) if (pit.wake==now) { pit.hp=pit.max; zone=3 }
        for (c in camps) if (c.wake==now) c.hp=c.max
        if(tides && now%28==0) for(i in 0..5) reinforce(i)
        for (i in 0..5) {
            val index=(i+now)%6
            if(tides) {
                val queue=column[index]
                for(k in queue.indices) {
                    wave(queue[k],queue.getOrNull(k-1))
                    if(winner>=0) return true
                }
            } else wave(waves[index])
            if (winner>=0) return true
        }
        if (siegeMode) for (p in units) {
            val k=kits[p.id]
            k.refresh(now,p.hp*2<p.max,p.level)
            if (now%4==0) {
                k.gold+=(if (opening) (if (p.role==4 || p.role==5) 20 else 12) else 29)+65*(p.kills-k.lastKills)
                k.lastKills=p.kills
                if (now%8==0) k.shop(now,score[p.side]<score[1-p.side] || p.deaths>p.kills,
                    units[(1-p.side)*6+2].kills>=2 || kits[(1-p.side)*6+2].stats[1]>6)
            }
            if (!p.alive) preparation(p)
        }
        if(revision>=25) calls()
        // Alternate which side sees the other squad's latest movement.
        for (seat in units.indices) {
            val p=units[if (revision>=15) (seat+6*((now+order)%2))%12 else seat]
            if (!p.alive) continue
            p.level=min(15,1+now/30+money[p.side]/700+farm[p.id]/6+(if (siegeMode && p.role==1) kits[p.id].stage-1 else 0))
            val burn=if(river==River.FORGE && grid.tile(pos[p.id])=='~') 2 else 0
            p.resource=min(if (p.role==2) 120 else 100,p.resource+3-burn+rain[p.side]+if (spring[p.id]>now) 3 else 0)
            if (!siegeMode) {
                if (p.stun==0) move(p)
            } else if (preparation(p) && p.stun==0) {
                val k=kits[p.id]
                if (k.slow<=now || now%2==0) {
                    val old=pos[p.id]
                    move(p)
                    if (old!=pos[p.id] && (k.sprint>now ||
                            (river==River.RUSH || weather==Weather.WIND) && now%3==0 && grid.tile(old)=='~' || k.boots && now%8==0 || k.has(Relic.BEACON) && now%5==0)) move(p)
                }
            }
        }
        for (i in 0..11) {
            val p=units[(i*5+order+now)%12]
            if (!p.alive) continue
            if (p.stun>0) { p.stun--; continue }
            if (siegeMode && (kits[p.id].stasis>now || kits[p.id].channel>now)) continue
            if (now<p.next || retreat[p.id] && now<290) continue
            val q=find(p)
            val goal=target(p.side,lane[p.id])
            val secure=wild && lane[p.id]>=3 && goal.hp>0 &&
                (p.role==1 && (!forest || q==null || !touching(pos[p.id],pos[q.id],2) || now%7>=3) ||
                    goal.hp*3<goal.max)
            if(tides && (q==null || !touching(pos[p.id],pos[q.id],9)) && sweep(p)) continue
            if (workLane(p,lane[p.id])) laneAction(p,q)
            else if (q!=null && now<360 && !secure) hit(p,q) else siege(p)
            if (winner>=0) return true
        }
        if(tides) pitAttacks()
        if(wide && now>=320 && now%4==0) for(pit in pits) defend(pit)
        if (now%4==0 && now<320) {
            for (obj in spires) defend(obj)
            for (obj in guards) defend(obj)
            for (obj in camps) defend(obj)
            for (pit in pits) defend(pit)
        }
        for (p in units) if (!p.alive) {
            if (revival[p.id]==0) revival[p.id]=now+28+2*p.level
            if (revival[p.id]<=now) spawn(p)
        }
        return tick==64
    }
}
