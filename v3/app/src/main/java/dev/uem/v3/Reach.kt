package dev.uem.v3

import kotlin.math.*

/** The old maps keep their own coordinates for historical results. The new
 * banks are authored in the same landmarks, with another 558 tactical cells. */
internal object Reach {
    const val W=41
    const val H=31
    fun cell(x:Int,y:Int)=((y*30+11)/22)*W+(x*40+15)/30
    fun lift(old:Int)=cell(old%31,old/31)
    fun mirror(cell:Int)=W*H-1-cell
    val homes=intArrayOf(cell(2,20),cell(28,2))
    val roads=Array(3) { lane ->
        if(lane==1) IntArray(35) { (27-(it*24+17)/34)*W+it+3 }
        else IntArray(59) { k ->
            if(lane==0) (27-min(k,24))*W+3+max(0,k-24)
            else (27-max(0,k-34))*W+3+min(k,34)
        }
    }
    private val index=Array(3) { l -> IntArray(W*H) { roads[l].indexOf(it) } }
    fun next(l:Int,s:Int,x:Int):Int {
        val road=roads[l]
        val k=index[l][x]
        check(k>=0)
        return road[(k+1-2*s).coerceIn(0,road.lastIndex)]
    }
    fun midY(x:Float)=880f-(x-112f)*24/34
    fun source(n:Int)=((n/W*22+15)/30)*31+(n%W*30+20)/40
}

/** Scenery is cached by basin. Breaking the banks only adds legal cells,
 * so existing units, wards, waves and targets can never become trapped. */
internal class Banks(val basin:Basin,val island:Boolean=false,val wide:Boolean=false,val riverlands:Boolean=false) {
    private val w=if(wide) Island.W else if(island) Island27.W else Reach.W
    private val h=if(wide) Island.H else if(island) Island27.H else Reach.H
    private val tiles=if(riverlands) Riverlands.tiles(basin) else if(wide) Island.tiles(basin) else if(island) Island27.tiles(basin) else CharArray(Reach.W*Reach.H) { basin.grid.tile(Reach.source(it)) }.apply {
        // Keep diagonals navigable at exact corners, also for the ranged line of sight.
        for(lane in Reach.roads) for(n in lane) {
            for(x in intArrayOf(n,n+1,n-1,n+Reach.W,n-Reach.W)) if(this[x]=='#') this[x]='.'
        }
        for(i in basin.nests+basin.pit) {
            val k=Reach.lift(i)
            for(c in intArrayOf(k,Reach.mirror(k))) if(this[c]=='#') this[c]='.'
        }
    }
    val grid=Battlefield.Grid(tiles.concatToString(),w,h)
    // Through-cuts between the outer jungle and river. Never open the border.
    val cuts=buildList {
        for(y in 4 until h/2) for(x in 5..w-7) {
            val n=y*w+x
            if(tiles[n]!='#') continue
            if(island && (x<9 || x>w-10 || y<9)) continue
            val along=if(x%8==0) w else if(y%6==0) 1 else continue
            if(tiles[n-along]=='#') continue
            var end=n
            while(tiles[end]=='#' && end<=n+3*along) end+=along
            if(end>n+3*along || tiles[end]=='#') continue
            for(p in n until end step along) {
                add(p)
                add(w*h-1-p)
            }
        }
    }.distinct().filter { tiles[it]=='#' }.toIntArray()
    val broken by lazy {
        val copy=tiles.copyOf()
        for(i in cuts) copy[i]='.'
        Battlefield.Grid(copy.concatToString(),w,h)
    }
    val shallows=grid.cells.filter { grid.tile(it)=='~' }.toIntArray()
    val reeds=BooleanArray(tiles.size) { n ->
        tiles[n]=='~' && n%w in 7..w-8 && abs(n%w-w/2)>2
    }
}

enum class Weather(val title:String,val rule:String) {
    BLOOM("Bloom","The jungle regrows four seconds faster and camps restore 10 extra health."),
    STARS("Starfall","Wards keep their full reach at night. Heroes see one tile farther."),
    FROST("Hoarfrost","River creatures resist another 10% damage. Minion archers hit harder."),
    WIND("Tailwind","Waves travel faster and heroes get a burst of speed along the river.")
}
enum class River(val title:String,val rule:String) {
    STILL("Still water","The first capture will change the river."),
    RUSH("Rapids","Moving through water gives a burst of speed."),
    GROVE("Reed beds","New brush on the banks hides distant heroes."),
    FORGE("Cinders","Standing in the hot river slows mana recovery.")
}
enum class WaveOrder(val title:String) { FARM("Farm"), FREEZE("Freeze"), BUILD("Slow push"), CRASH("Crash") }
enum class SurgePattern(val title:String,val radius2:Int) {
    CRASH("Crush",9), EYE("Hollow ring",25), HUNT("Marked strike",5);
    fun hits(distance2:Int)=distance2<=radius2 && (this!=EYE || distance2>4)
}
data class Warning(val source:Int,val cell:Int,val pattern:SurgePattern,val left:Int)
data class TideState(val weather:Weather,val night:Boolean,val river:River,val broken:Boolean,
                     val lanes:List<WaveOrder>,val wards:List<Int>,val raids:List<Int>,
                     val warnings:List<Warning> = emptyList(), val steals:Int=0,
                     val denied:Int=0,val spotted:Int=0,val ambushes:Int=0,val expiresIn:List<Int> = emptyList()) {
    val wardRange get()=if(night && weather!=Weather.STARS) 9 else 25
    companion object {
        fun night(now:Int)=now%200>=112
        fun current(m:Creature)=when(m) {
            Creature.FLARE,Creature.RAM,Creature.STONE,Creature.LEVIATHAN -> River.FORGE
            Creature.BROOD,Creature.SWARM,Creature.GULL,Creature.TURTLE,Creature.RAIN -> River.GROVE
            else -> River.RUSH
        }
    }
}
