package dev.uem.v3

import kotlin.math.*
import dev.uem.v3.Battlefield as Map

/** Spatial resolvers. A frame is captured only when watching. Off-screen fixtures use identical rules. */
internal abstract class Spatial(world: Universe, val f: Fixture, val a: Orders, val b: Orders, val record: Boolean, protected val revision: Int=4) {
    protected val rng = Rng.derive(world.seed, "spatial-v4", f.year, f.week, f.game, f.home, f.away)
    protected val tide = f.game == Sport.TIDE
    protected val district=when(revision) {
        7 -> District.legacy(f.year,f.week)
        10,12,14,16,18,20,22,24,26,28,32,34,36 -> District.choose(f,a,b,revision>=14)
        else -> null
    }
    protected val basin=if(tide && revision>=15) Basin.from(f) else Basin.ESTUARY
    protected val annex=when(revision) { 26 -> district!!.annex26; 28,32,34,36 -> district!!.annex; else -> null }
    protected val banks=when {
        !tide || revision<21 -> null
        revision>=33 -> basin.riverlands
        revision>=31 -> basin.island
        revision>=27 -> basin.island27
        else -> basin.banks
    }
    protected var grid = banks?.grid ?: if(tide) basin.grid else annex?.grid ?: district?.grid ?: Map.wire
    protected val plans = arrayOf(a.plan,b.plan)
    protected val units = (world.lineup(f.home,f.game,a) + world.lineup(f.away,f.game,b)).mapIndexed(::UnitState).toTypedArray()
    protected val draft=if (revision>=15) Cast.select(tide,f,a,b,units.map { it.skill }) else emptyList()
    protected val pos = IntArray(12)
    protected val score = IntArray(2)
    protected val money = IntArray(2) { if (tide) 0 else 800 }
    private val beats = ArrayList<Beat>()
    private val scenes = ArrayList<Scene>()
    private var frames = ArrayList<Frame>()
    private var casts = ArrayList<Strike>()
    protected var chapter = 0
    protected var tick = 0
    private var start = 0
    protected var zone = 0
    protected var attack = -1
    protected var fuse = -1
    protected var cut = 0
    protected var carrier = -1
    protected var site = Map.sites[0]
    protected var winner = -1
    protected var outcome = ""
    protected val cloud = intArrayOf(-1,-1)

    protected abstract fun prepare()
    protected abstract fun advance(): Boolean
    protected abstract fun field(vision: List<Int>): Field
    protected fun event(action: Action, actor: Int, victim: Int = -1, assist: Int = -1) {
        if (record) beats.add(Beat(start + tick/4, if (tide) 0 else chapter, zone, action,
            actor, victim, assist, score[0], score[1]))
    }
    protected fun mark(p: UnitState, q: UnitState, e: Effect, name: String, amount: Int = 0,
                       block: Int = 0, lethal: Boolean = false, ult: Boolean = false, intercepted:Int = 0, volley:BallisticReport? = null) {
        if (record) casts.add(Strike(tick,p.id,q.id,e,name,amount,block,lethal,ult,pos[p.id],pos[q.id],intercepted,volley))
    }

    fun play(): Match {
        while (winner<0) {
            chapter++
            tick = 0
            val bankA = money[0]
            val bankB = money[1]
            prepare()
            snap()
            do {
                tick++
                val done = advance()
                snap()
            } while (!done)
            if (record) {
                scenes.add(Scene(chapter,start,zone,attack,frames,casts,bankA,bankB,outcome))
                frames = ArrayList()
                casts = ArrayList()
            }
            start += if (tide) tick/4 else tick/4+10
        }
        return Match(Score(f,f.club(winner),score[0],score[1],a,b,revision),beats,scenes)
    }

    private fun snap() {
        if (!record) return
        val seen = List(2) { side ->
            var mask = 0
            for (p in units) if (p.side==side && p.alive) {
                mask = mask or (1 shl p.id)
                for (i in (1-side)*6 until (2-side)*6)
                    if (units[i].alive && (sees(p,i) || scout(side,i))) mask = mask or (1 shl i)
            }
            mask
        }
        frames.add(Frame(units.map { it.pose() },score[0],score[1],fuse,cut,carrier,grid.x(site),grid.y(site),field(seen)))
    }

    protected fun place(p: UnitState, cell: Int) {
        pos[p.id] = cell
        p.x = grid.x(cell)
        p.y = grid.y(cell)
    }
    protected fun walk(p: UnitState, goal: Int) {
        val here = pos[p.id]
        if (here==goal) return
        var dest = grid.step(here,goal)
        if (phase(p)) { place(p,dest); return }
        // Don't stack a whole squad on a single pixel. Seek an open adjoining path.
        for (other in units) if (other.alive && other!=p && pos[other.id]==dest) {
            val offset = if ((p.id+tick)%2==0) 1 else -1
            for (i in 0..7) {
                val n = here + grid.steps[(i+p.id)%8]*offset
                if (grid.open(n) && grid.clear(here,n) && grid.d2(n,goal)<=grid.d2(here,goal)+1 &&
                    units.none { it.alive && pos[it.id]==n }) { dest=n; break }
            }
            if (dest==pos[other.id] && dest==goal) return
            break
        }
        if (revision>=14 && !tide && units.any { it.alive && it!==p && pos[it.id]==dest }) return
        place(p,dest)
    }

    protected fun sees(p: UnitState, id: Int): Boolean {
        val a = pos[p.id]
        val b = pos[id]
        if (grid.clearDistance2(a,b) > (if (tide) sight(p) else if (p.gun==Gun.SURVEY) 289 else 121)) return false
        if (tide && brush(b) && grid.d2(a,b)>4 && !scout(p.side,id)) return false
        return tide || (!grid.obscured(a,b,cloud[0]) && !grid.obscured(a,b,cloud[1]))
    }

    protected fun find(p: UnitState): UnitState? {
        var best = Int.MAX_VALUE
        var target: UnitState? = null
        for (i in (1-p.side)*6 until (2-p.side)*6) {
            val q = units[i]
            if (!q.alive || !sees(p,i)) continue
            val priority = grid.clearDistance2(pos[p.id],pos[i])*8 + q.hp/6 - (if (i==p.focus) 6 else 0)
            if (priority<best) { best=priority; target=q }
        }
        p.focus = target?.id ?: -1
        return target
    }

    protected open fun brush(at:Int)=grid.tile(at)=='*'
    protected open fun incoming(p:UnitState,q:UnitState,damage:Int,type:Effect)=damage
    protected open fun onBlock(q:UnitState,amount:Int) {}
    protected open fun phase(p:UnitState)=false
    protected open fun scout(side:Int,id:Int)=false
    protected open fun sight(p:UnitState)=49
    protected fun hurt(p: UnitState, q: UnitState, damage: Int, type: Effect, name: String, ult: Boolean = false, intercepted:Int = 0, volley:BallisticReport? = null) {
        if(revision>=26) check(p.side!=q.side) { "Allied damage from $name" }
        val hit=incoming(p,q,damage,type).coerceAtLeast(0)
        val block = min(q.shield,hit)
        if (block>0) onBlock(q,block)
        q.shield -= block
        val lost = min(q.hp,hit-block)
        q.hp -= lost
        mark(p,q,type,name,lost,block,q.hp==0,ult,intercepted,volley)
        if (q.hp==0) kill(p,q) else if (lost+block>0) q.aide = p.id
    }

    protected open fun kill(p: UnitState,q: UnitState) {
        val help = if (q.aide!=p.id) q.aide else -1
        if (help>=0) units[help].assists++
        p.kills++
        q.deaths++
        if (tide) { score[p.side]++; money[p.side]+=160 }
        event(Action.KILL,p.id,q.id,help)
    }

    protected fun aid(p: UnitState, art: Art, all: Boolean) {
        var target = p
        for (q in units) if (q.side==p.side && q.alive && q.hp+q.shield < target.hp+target.shield &&
            grid.d2(pos[p.id],pos[q.id])<=25 && grid.clear(pos[p.id],pos[q.id])) target=q
        for (q in units) if (q.side==p.side && q.alive && (all || q==target) &&
            grid.d2(pos[p.id],pos[q.id])<=25 && grid.clear(pos[p.id],pos[q.id])) {
            val amount = if (art.kind==Effect.HEAL) min(q.max-q.hp,art.power+10) else art.power
            if (art.kind==Effect.HEAL) q.hp+=amount else q.shield+=amount
            mark(p,q,art.kind,art.title,amount,ult=all)
        }
    }
}
