package dev.uem.v3

import kotlin.math.*
import dev.uem.v3.Annex.Cut.*

/** Outer routes in the live pool. Splice the old atrium into a wider board,
 * keeping the original fixture code and the original pads. A wing has two
 * mouths, hard cover at the elbow and a waypoint for the wide attacker. */
internal class Annex(private val d:District,rows:List<String>, wide:Boolean=true) {
    enum class Cut { PIER, CRESCENT, FORK, ELBOW, STEPS, VAULT, NONE }
    private val cuts=when(d) {
        District.KEELWATER -> PIER to NONE
        District.CINNABAR -> NONE to STEPS
        District.KILN -> ELBOW to FORK
        District.NIGHT_ARCADE -> STEPS to NONE
        District.HELIX -> CRESCENT to CRESCENT
        District.GLASSHOUSE -> NONE to VAULT
        District.WHITECAP -> FORK to NONE
        District.DOWNSHAFT -> NONE to ELBOW
        District.RIVET_WORKS -> VAULT to PIER
        District.HILL_MARKET -> STEPS to ELBOW
        District.PRISM_ARRAY -> NONE to CRESCENT
        District.SALT_CROWN -> CRESCENT to FORK
        District.TIDE_ENGINE -> NONE to PIER
        District.LANTERN_ROW -> FORK to STEPS
        District.AURORA_RELAY -> VAULT to NONE
        District.FAULT_CHAMBER -> ELBOW to NONE
        else -> error("Historical districts have no annex")
    }
    private val left=if(cuts.first==Cut.NONE) 0 else 11
    private val w=d.cols+left+if(cuts.second==Cut.NONE) 0 else 11
    private val space=if(wide) WiderGrid(w,d.height,5) else null
    private fun raw(n:Int)=n/d.cols*w+left+n%d.cols
    fun lift(n:Int)=space?.lift(raw(n)) ?: raw(n)
    fun spawn(attacking:Boolean,role:Int)=lift(d.spawn(attacking,role))
    val sites=d.sites.map(::raw).toIntArray()
    val main=d.main.map(::raw).toIntArray()
    val split=d.split.map(::raw).toIntArray()
    val flank=IntArray(d.exits){-1}
    private fun carve(map:CharArray,cut:Cut,side:Int) {
        if(cut==Cut.NONE) return
        val pad=if(side==0) sites.indices.minBy { sites[it]%w } else sites.indices.maxBy { sites[it]%w }
        val a=sites[pad]
        val end=main[pad]
        val z=a/w
        val bottom=max(end/w,z+9).coerceAtMost(d.height-4)
        val top=max(3,z-2)
        val mid=(bottom+top)/2
        fun edge(x:Int,y:Int)=(if(side==0) x else w-1-x)+y.coerceIn(3,d.height-4)*w
        val path=when(cut) {
            Cut.PIER -> listOf(edge(6,top),edge(4,top+3),edge(4,bottom+3),edge(12,bottom+3))
            Cut.CRESCENT -> listOf(edge(10,top-3),edge(4,mid-3),edge(3,mid+3),edge(12,bottom+4))
            Cut.FORK -> listOf(edge(6,top+2),edge(6,mid+2),edge(3,bottom+1),edge(11,bottom+4))
            Cut.ELBOW -> listOf(edge(3,top),edge(3,mid+1),edge(10,mid+1),edge(10,bottom))
            Cut.STEPS -> listOf(edge(10,top),edge(10,mid-1),edge(4,mid-1),edge(4,bottom+2))
            Cut.VAULT -> listOf(edge(5,top),edge(5,mid),edge(11,mid),edge(5,bottom+3))
            else -> error("Unreachable")
        }
        fun corridor(from:Int,to:Int,r:Int=1) {
            val dx=to%w-from%w; val dy=to/w-from/w
            val steps=max(1,max(abs(dx),abs(dy)))
            for(i in 0..steps) {
                val n=from+(dx*i.toDouble()/steps).roundToInt()+w*(dy*i.toDouble()/steps).roundToInt()
                for(y in -r..r) for(x in -r..r) {
                    val k=n+y*w+x
                    if(k%w in 1 until w-1 && k/w in 1 until d.height-1 && map[k]=='#') map[k]='.'
                }
            }
        }
        (listOf(a)+path+end).zipWithNext().forEach { (x,y)->corridor(x,y) }
        val turn=path[1]
        corridor(turn,turn,2)
        map[turn+1]='+'
        map[turn+1+w]='+'
        if(cut==Cut.FORK) corridor(turn,split[pad])
        if(cut==Cut.PIER || cut==Cut.STEPS) corridor(path.last(),raw(d.spawn(true,if(side==0) 0 else 5)))
        if(cut==Cut.VAULT) corridor(path.first(),path.last())
        flank[pad]=turn
    }
    val grid:Battlefield.Grid
    init {
        val map=CharArray(w*d.height){'#'}
        for((y,row) in rows.withIndex()) for((x,c) in row.withIndex())
            map[y*w+x+left]=if(c=='#'||c=='+') c else '.'
        carve(map,cuts.first,0)
        carve(map,cuts.second,1)
        if(space==null) grid=Battlefield.Grid(map.concatToString(),w,d.height)
        else {
            for(path in listOf(sites,main,split,flank)) for(i in path.indices)
                if(path[i]>=0) path[i]=space.lift(path[i])
            grid=Battlefield.Grid(space.tiles(map).concatToString(),space.width,space.height)
        }
    }
}
