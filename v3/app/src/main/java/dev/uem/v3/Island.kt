package dev.uem.v3

import kotlin.math.*

/** Two harbour promontories. The playable coast, wave paths and towers use
 * the same control points. Rotation by half a turn exchanges the sides. */
internal object Island {
    const val W=49
    const val H=45
    private fun at(x:Int,y:Int)=y*W+x
    fun mirror(n:Int)=W*H-1-n
    val homes=intArrayOf(at(3,41),at(45,3))
    private fun path(vararg stops:Int):IntArray {
        val route=ArrayList<Int>()
        for(i in 1..stops.lastIndex) {
            val a=stops[i-1]; val b=stops[i]
            val dx=b%W-a%W; val dy=b/W-a/W
            val count=max(abs(dx),abs(dy))
            for(k in 0 until count) route.add(at(a%W+(dx*k.toFloat()/count).roundToInt(),a/W+(dy*k.toFloat()/count).roundToInt()))
        }
        route.add(stops.last())
        return route.toIntArray()
    }
    private val north=path(homes[0],at(7,35),at(7,14),at(10,9),at(15,7),at(38,7),homes[1])
    val roads=arrayOf(north,path(homes[0],at(24,22),homes[1]),north.reversed().map(::mirror).toIntArray())
    private val ranks=roads.map { path -> IntArray(W*H){-1}.apply { path.forEachIndexed { i,n -> this[n]=i } } }
    fun next(l:Int,s:Int,n:Int):Int {
        val i=ranks[l][n]
        check(i>=0)
        return roads[l][(i+1-2*s).coerceIn(roads[l].indices)]
    }
    fun cell(x:Int,y:Int):Int {
        if(x==18 && y==20) return at(32,37)
        if(x>15) return mirror(cell(30-x,22-y))
        return when {
            x==2 && y==20 -> homes[0]
            x==2 && y==19 -> north[2]
            x==2 && y==17 -> north[5]
            x==2 && y==14 -> at(7,30)
            x==2 && y==10 -> at(7,22)
            x==2 && y==5 -> at(7,14)
            x==2 && y==2 -> at(10,9)
            y==20 && x==4 -> roads[2][2]
            y==20 && x==6 -> roads[2][5]
            y==20 && x==9 -> at(16,37)
            y==20 && x==13 -> at(23,37)
            y==18 && x==5 -> roads[1][5]
            y==17 && x==7 -> roads[1][8]
            y==15 && x==9 -> roads[1][12]
            y==14 && x==11 -> roads[1][15]
            else -> at(24+((x-15)*1.27).roundToInt(),22+((y-11)*1.65).roundToInt())
        }
    }
    fun lift(old:Int)=cell(old%31,old/31)
    fun tiles(b:Basin):CharArray {
        val tiles=CharArray(W*H) { n ->
            val x=abs(n%W-24); val y=abs(n/W-22)
            val along=n%W-n/W-2
            val head=abs(along)>=31 && abs(n%W+n/W-46)<=6 && x<=23 && y<=21 && abs(along)<=41
            val coast=x<=19 && y<=17 && x+y<=30
            if(head) '.' else if(!coast) '#' else {
                val a=(15+(n%W-24)/1.27).roundToInt().coerceIn(1,29)
                val c=(11+(n/W-22)/1.65).roundToInt().coerceIn(1,21)
                b.grid.tile(c*31+a)
            }
        }
        fun open(n:Int) { if(tiles[n]=='#') tiles[n]='.' }
        for(road in roads) for(n in road) for(off in intArrayOf(0,1,-1,W,-W)) open(n+off)
        for(n in b.nests+b.pit) for(k in listOf(lift(n),mirror(lift(n)))) open(k)
        // An isolated pocket of decorative coastline must never enter navigation.
        val seen=BooleanArray(tiles.size)
        val q=ArrayDeque<Int>()
        q.add(homes[0]); seen[homes[0]]=true
        while(q.isNotEmpty()) {
            val n=q.removeFirst()
            for(k in intArrayOf(n+1,n-1,n+W,n-W)) if(tiles[k]!='#' && !seen[k]) { seen[k]=true; q.add(k) }
        }
        for(n in tiles.indices) if(!seen[n]) tiles[n]='#'
        return tiles
    }
}
