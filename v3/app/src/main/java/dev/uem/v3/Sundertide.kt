package dev.uem.v3

import dev.uem.v3.Battlefield as Map
import kotlin.math.*

/** A single continuous battlefield. Chapters are seek points only, never combat resets. */
internal class Sundertide(world: Universe,f: Fixture,a: Orders,b: Orders,record: Boolean,revision: Int=8) :
    Spatial(world,f,a,b,record,revision) {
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
        fun token(now: Int)=Token(kind,side,lane,cell,hp,max,pack?.hp?.toList().orEmpty(),creature,max(0,wake-now))
        fun take(amount: Int) {
            hp=max(0,hp-(pack?.take(amount) ?: amount))
        }
    }
    private val waves=Array(6) { Entity(Piece.WAVE,it/3,it%3,Map.hearts[it/3],128,pack=if (wild) Formation() else null) }
    private val spires=Array(12) {
        val lane=it%6/2
        val inner=it%2==1
        val c=when (if (it<6) lane else 2-lane) {
            0 -> Map.cell(2,if (inner) 12 else 5)
            1 -> if (inner) Map.cell(7,17) else Map.cell(11,14)
            else -> Map.cell(if (inner) 9 else 18,20)
        }
        Entity(Piece.SPIRE,it/6,lane,if (it<6) c else Map.mirror(c),if (inner) 215 else 175)
    }
    private val hearts=Array(2) { Entity(Piece.HEART,it,-1,Map.hearts[it],320) }
    private val camps=if (forest) Array(16) {
        val mob=Creature.route[it%8]
        val spot=Creature.forest[it%8]
        Entity(Piece.CAMP,-1,4+it,if (it<8) spot else Map.mirror(spot),mob.life,mob)
    } else if (!wild) Array(2) { Entity(Piece.CAMP,-1,3,Map.camps[it],90) } else
        Array(8) {
            val creature=Creature.camps[it%4]
            val home=Creature.nests[it%4]
            Entity(Piece.CAMP,-1,4+it,if (it<4) home else Map.mirror(home),creature.life,creature)
        }
    private val boss=Entity(Piece.LEVIATHAN,-1,3,Map.pit,320).apply { hp=0; wake=60 }
    private val shoalStart=if (wild) rng.int(0,2) else 0
    private val pits=if (!wild) arrayOf(boss) else arrayOf(boss,
        Entity(Piece.LEVIATHAN,-1,south,Map.mirror(Map.pit),0))
    private val rounds=IntArray(2)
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
    private val towers=Array(6) { spires[it/3*6+it%3*2] }
    private val shots=ArrayList<Volley>()
    private val revival=IntArray(12)
    private val lane=IntArray(12)
    private val surge=IntArray(2)
    private val retreat=BooleanArray(12)
    private var now=0
    private val order=rng.int(0,11)

    init {
        if (wild) {
            schedule(0,38)
            schedule(1,51)
        }
    }

    private fun schedule(index: Int,delay: Int) {
        val creature=if (index==0) Creature.vault[min(rounds[0],2)]
            else Creature.shoals[(shoalStart+rounds[1])%3]
        val pit=pits[index]
        pit.creature=creature
        pit.max=creature.life
        pit.hp=0
        pit.engaged=false
        pit.wake=now+delay
    }

    private fun reward(obj: Entity,p: UnitState) {
        val mob=requireNotNull(obj.creature)
        val s=p.side
        when (mob) {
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
            obj.wake=now+84
            obj.engaged=false
        } else {
            val pit=if (obj===boss) 0 else 1
            captures[s*2+pit]++
            rounds[pit]++
            lastCall=(if (s==0) "Mint" else "Coral")+" · "+mob.title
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
        val home=Map.hearts[p.side]
        place(p,home + (if (p.side==0) 1 else -1)*intArrayOf(-Map.W,1-Map.W,0,1,Map.W,2)[p.role])
        p.max=if (p.role==0) 220 else if (p.role==1 || p.role==5) 198 else 168
        p.hp=p.max
        p.shield=if (p.role==5) 22 else 0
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
        if (chapter==1) for (p in units) spawn(p)
        shots.clear()
        zone=if (pits.any { it.hp>0 }) 3 else 1
        outcome="Wave $chapter"
    }
    override fun field(vision: List<Int>)=Field(
        (waves+spires+hearts+camps+pits).map { it.token(now) },shots.toList(),emptyList(),
        when {
            now<callUntil -> lastCall
            surge[0]>now -> "Mint surge"
            surge[1]>now -> "Coral surge"
            wild && pits.any { it.hp>0 } -> "River contest"
            boss.hp>0 -> "Leviathan live"
            now>320 -> "High tide"
            else -> "Three lanes"
        },money[0],money[1],0,vision,revival.map { max(0,it-now) },
        blessings=if (wild) List(12) { (if (ember[it]>now) 1 else 0) + (if (spring[it]>now) 2 else 0) } else emptyList(),
        captures=if (wild) captures.toList() else emptyList(),
        jobs=if (forest) decision.toList() else emptyList())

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
            val defend=enemy.hp>0 && Map.d2(enemy.cell,Map.hearts[s])<60
            // A laner can request help only on sighted targets.
            val contact=partner.alive && partner.focus>=0 && units[partner.focus].alive &&
                sees(partner,partner.focus)
            val priority=(if (defend) 42 else 0)+(if (l==focus[s]) 34 else 0)+
                (if (contact) 21+partner.skill.teamwork/6 else 0)+(if (pressure) 20 else 0)+
                (if (p.role==2 && l==1) 50 else 0)+(if (p.role==5 && l==2) 8 else 0)-
                Map.d2(at,if (partner.alive) pos[partner.id] else enemy.cell)/12+rng.int(0,9)
            if (priority>best) { choice=l; best=priority }
        }
        if (p.role!=2 && (jungler || now<40 || now%90<16)) {
            for (i in camps.indices) {
                val camp=camps[i]
                if (camp.hp<=0) continue
                val distance=Map.d2(at,camp.cell)
                val invade=i/8!=s
                // An invasion requires local vision and support, not global knowledge of enemy camps.
                if (invade && (!pressure || distance>36 || !grid.clear(at,camp.cell) ||
                    units.none { it!=p && it.alive && it.side==s && Map.d2(pos[it.id],at)<=49 })) continue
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
                Map.d2(at,pit.cell)/8+(if (pit.engaged) 12 else 0)
            if (priority>best) { best=priority; choice=pit.lane }
        }
        decision[id]=choice
        review[id]=now+10+p.skill.macro/12
        return choice
    }

    private fun assignment(p: UnitState): Int {
        val s=p.side
        val r=p.role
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
            for (i in 0..2) if (Map.d2(waves[(1-s)*3+i].cell,Map.hearts[s])<64) return i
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

    private fun touching(a: Int,b: Int,reach: Int)=Map.d2(a,b)<=reach && grid.clear(a,b)
    private fun basicReach(p: UnitState)=when(p.role) { 3->36; 2,4->25; else->2 }

    private fun move(p: UnitState) {
        val s=p.side
        val at=pos[p.id]
        val l=assignment(p)
        lane[p.id]=l
        val goal=target(s,l)
        if (p.hp<p.max/5 && now<290 && goal.kind!=Piece.HEART) retreat[p.id]=true
        if (retreat[p.id]) {
            if (Map.d2(at,Map.hearts[s])>2) walk(p,Map.hearts[s])
            else {
                val gain=min(p.max-p.hp,40)
                p.hp+=gain
                mark(p,p,Effect.HEAL,"Fountain",gain)
                if (p.hp==p.max) { retreat[p.id]=false; p.aide=-1 }
            }
            return
        }
        val q=find(p)
        val reach=basicReach(p)
        if (wild && l>=3 && (q==null || p.role==1 || goal.hp*3<goal.max)) {
            if (!touching(at,goal.cell,reach)) walk(p,goal.cell)
            return
        }
        if (q!=null && now<360) {
            if (Map.d2(at,pos[q.id])>reach) walk(p,pos[q.id])
            return
        }
        if (touching(at,goal.cell,reach)) return
        if (l>=3) { walk(p,goal.cell); return }
        val convoy=waves[s*3+l]
        val enemy=waves[(1-s)*3+l]
        if (enemy.hp>0 && touching(at,enemy.cell,reach)) return
        if (goal.kind==Piece.SPIRE && !touching(convoy.cell,goal.cell,36) && now<300 &&
            Map.d2(at,goal.cell)<27 && convoy.hp>0) {
            walk(p,convoy.cell)
            return
        }
        // Stay with the wave on an outer lane, then turn the corner for the base.
        val outer=l==0 || l==2
        val corner=if (l==0) Map.cell(2,2) else Map.cell(28,20)
        val before=when (l) {
            0 -> if (s==0) at/Map.W>3 && at%Map.W<6 else at%Map.W>3 && at/Map.W<5
            else -> if (s==0) at%Map.W<27 && at/Map.W>17 else at/Map.W<19 && at%Map.W>24
        }
        val dest=if (outer && before && goal.kind==Piece.SPIRE && goal==spires[(1-s)*6+l*2]) corner else goal.cell
        if (p.role!=1 && now%4==0 && !nearHome(at,s)) return
        walk(p,dest)
    }
    private fun nearHome(at: Int,s: Int)=Map.d2(at,Map.hearts[s])<16

    private fun hit(p: UnitState,q: UnitState) {
        val delta=attackBonus[p.side]-armour[q.side]+if (ember[p.id]>now) 6 else 0
        val index=p.spell%5
        val skill=Arsenal.heroes[p.id].skills.getOrNull(index)
        val distance=Map.d2(pos[p.id],pos[q.id])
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
            if (skill==null) p.spell++
            p.next=now+3
            hurt(p,q,(if (p.role==3) 26 else 18)+p.level+delta,
                if (p.role in 2..4) Effect.ARROW else Effect.SLASH,"Strike")
            return
        }
        p.spell++
        p.next=now+if (spring[p.id]>now) 3 else 4
        p.resource-=cost
        val type=skill.kind
        when (type) {
            Effect.SHIELD,Effect.HEAL -> { aid(p,skill,ult); return }
            Effect.DASH,Effect.HOOK -> {
                val mover=if (type==Effect.DASH) p else q
                val destination=pos[if (type==Effect.DASH) q.id else p.id]
                repeat(4) {
                    if (Map.d2(pos[mover.id],destination)>2)
                        place(mover,grid.step(pos[mover.id],destination))
                }
            }
            Effect.ROOT -> q.stun=3
            Effect.ICE -> q.stun=2
            else -> Unit
        }
        val damage=(skill.power*(.54+(p.skill.precision+p.skill.macro+p.skill.teamwork)/340.0) +
            p.level+rng.int(-4,5)).toInt()+delta
        hurt(p,q,damage,type,skill.title,ult)
        if (type==Effect.NOVA || type==Effect.STORM || type==Effect.FLAME || type==Effect.ARC) {
            for (other in units) if (other.alive && other!=q && other.side==q.side &&
                touching(pos[other.id],pos[q.id],if (ult) 10 else 4))
                hurt(p,other,damage/2,type,skill.title,ult)
        }
    }

    private fun siege(p: UnitState) {
        val l=lane[p.id]
        val s=p.side
        val goal=target(s,l)
        val at=pos[p.id]
        val reach=basicReach(p)
        val enemy=if (l<3) waves[(1-s)*3+l] else null
        val obj=when {
            goal.hp>0 && touching(at,goal.cell,reach) -> goal
            enemy!=null && enemy.hp>0 && touching(at,enemy.cell,reach) -> enemy
            else -> return
        }
        val boost=(if (ember[p.id]>now) 6 else 0) + attackBonus[s] +
            (if (ram[s]>now && (obj.kind==Piece.SPIRE || obj.kind==Piece.HEART)) 12 else 0)
        val power=13+boost+p.skill.macro/8+p.level+(if (surge[s]>now) 10 else 0)+
            (if (p.role==3 || p.role==1 && l>=3) 7 else 0)+(if (now>320) 40 else 0)
        if (record) shots.add(Volley(at,obj.cell,s,reach==2))
        p.next=now+3
        damage(obj,power,p)
    }

    private fun damage(obj: Entity, amount: Int,p: UnitState,byWave: Boolean=false) {
        obj.take(amount)
        obj.engaged=true
        if (obj.hp>0) return
        val s=p.side
        money[s]+=when (obj.kind) {
            Piece.WAVE -> 65
            Piece.CAMP -> 95
            else -> 155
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

    private fun wave(w: Entity) {
        val s=w.side
        val l=w.lane
        if (w.hp<=0) {
            if (now>=w.wake) { w.hp=w.max; w.pack?.reset(); w.cell=Map.hearts[s] }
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
                val close=Map.d2(w.cell,victim.cell)<=2
                for (i in w.pack.front..4) {
                    if ((now+i)%3!=0 || (i<3 && !close)) continue
                    val power=(if (i<3) 3 else 4)+brood[s]+(if (surge[s]>now || now>280) 4 else 0)
                    if (record) shots.add(Volley(w.cell,victim.cell,s,i<3))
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
        } else if (now%2==0 || now>280) {
            val x=w.cell%Map.W
            val y=w.cell/Map.W
            val dest=when {
                l==0 && (if (s==0) y>2 && x<=3 else x>2 && y<=3) && obj==spires[(1-s)*6] -> Map.cell(2,2)
                l==2 && (if (s==0) x<28 && y>=19 else y<20 && x>=27) && obj==spires[(1-s)*6+4] -> Map.cell(28,20)
                else -> obj.cell
            }
            w.cell=grid.step(w.cell,dest)
        }
    }

    private fun defend(obj: Entity) {
        if (obj.hp==0 || obj.creature!=null && !obj.engaged) return
        val s=obj.side
        if (s>=0) {
            val wave=waves[(1-s)*3+obj.lane]
            if (wave.hp>0 && touching(obj.cell,wave.cell,36)) {
                if (record) shots.add(Volley(obj.cell,wave.cell,s,false))
                wave.take(16)
                if (wave.hp==0) wave.wake=now+6
                return
            }
        }
        var nearest: UnitState?=null
        var best=if (s<0) 9 else 25
        for (p in units) if (p.side!=s && p.alive) {
            val d=Map.d2(pos[p.id],obj.cell)
            if (d<=best && grid.clear(obj.cell,pos[p.id])) { best=d; nearest=p }
        }
        val q=nearest ?: return
        val damage=if (s<0) 11 else 24
        val block=min(q.shield,damage)
        q.shield-=block
        val lost=min(q.hp,damage-block)
        q.hp-=lost
        if (record) shots.add(Volley(obj.cell,pos[q.id],s,false,q.id,lost,block))
        if (q.hp==0) {
            // Neutral and tower finishes credit the last aggressor, otherwise their opposing role.
            kill(units[if (q.aide>=0) q.aide else (1-q.side)*6+q.role],q)
        }
    }

    override fun advance(): Boolean {
        now++
        if (record) shots.clear()
        for (pit in pits) if (pit.wake==now) { pit.hp=pit.max; zone=3 }
        for (c in camps) if (c.wake==now) c.hp=c.max
        for (i in 0..5) {
            wave(waves[(i+now)%6])
            if (winner>=0) return true
        }
        for (p in units) if (p.alive) {
            p.level=min(15,1+now/30+money[p.side]/700)
            p.resource=min(if (p.role==2) 120 else 100,p.resource+3+rain[p.side]+if (spring[p.id]>now) 3 else 0)
            if (p.stun==0) move(p)
        }
        for (i in 0..11) {
            val p=units[(i*5+order+now)%12]
            if (!p.alive) continue
            if (p.stun>0) { p.stun--; continue }
            if (now<p.next || retreat[p.id] && now<290) continue
            val q=find(p)
            val goal=target(p.side,lane[p.id])
            val secure=wild && lane[p.id]>=3 && goal.hp>0 &&
                (p.role==1 && (!forest || q==null || !touching(pos[p.id],pos[q.id],2) || now%7>=3) ||
                    goal.hp*3<goal.max)
            if (q!=null && now<360 && !secure) hit(p,q) else siege(p)
            if (winner>=0) return true
        }
        if (now%4==0 && now<320) {
            for (obj in spires) defend(obj)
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
