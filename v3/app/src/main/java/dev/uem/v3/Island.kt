package dev.uem.v3

import kotlin.math.*

/** Two harbour promontories. The playable coast, wave paths and towers use
 * the same control points. Rotation by half a turn exchanges the sides. */
internal object Island27 {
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


// Widen the playable cells, including entrances, cover and the distance between
// landmarks. The old coordinate system stays available for replays.
internal class WiderGrid(private val cols:Int, rows:Int, private val stride:Int) {
    private fun axis(n:Int):IntArray {
        val grow=(n/2)/stride
        return IntArray(n) { i ->
            if(i<n/2) i+i/stride else i+2*grow-(n-1-i)/stride
        }
    }
    private val x=axis(cols)
    private val y=axis(rows)
    val width=x.last()+1
    val height=y.last()+1
    fun lift(n:Int)=y[n/cols]*width+x[n%cols]
    private fun inverse(axis:IntArray)=IntArray(axis.last()+1) { i ->
        val j=axis.binarySearch(i)
        if(j>=0) j else if(i<=axis.last()/2) -j-2 else -j-1
    }
    fun tiles(old:CharArray):CharArray {
        val a=inverse(x)
        val b=inverse(y)
        return CharArray(width*height){ n->old[b[n/width]*cols+a[n%width]] }
    }
}

internal object Island {
    private val space=WiderGrid(Island27.W,Island27.H,4)
    val W=space.width
    val H=space.height
    val homes=Island27.homes.map(space::lift).toIntArray()
    fun mirror(n:Int)=W*H-1-n
    fun cell(x:Int,y:Int)=space.lift(Island27.cell(x,y))
    fun lift(old:Int)=space.lift(Island27.lift(old))
    private fun path(old:IntArray):IntArray {
        val route=ArrayList<Int>()
        for(i in 1..old.lastIndex) {
            val a=space.lift(old[i-1]); val b=space.lift(old[i])
            route.add(a)
            if(max(abs(a%W-b%W),abs(a/W-b/W))==2)
                route.add(((a/W+b/W)/2)*W+(a%W+b%W)/2)
        }
        route.add(space.lift(old.last()))
        return route.toIntArray()
    }
    private val north=path(Island27.roads[0])
    private val half=path(Island27.roads[1].take(Island27.roads[1].size/2+1).toIntArray())
    val roads=arrayOf(north,half+half.dropLast(1).asReversed().map(::mirror).toIntArray(),
        north.reversed().map(::mirror).toIntArray())
    private val ranks=roads.map { route -> IntArray(W*H){-1}.apply { route.forEachIndexed { i,n -> this[n]=i } } }
    fun next(l:Int,s:Int,n:Int):Int {
        val i=ranks[l][n]
        check(i>=0)
        return roads[l][(i+1-2*s).coerceIn(roads[l].indices)]
    }
    fun tiles(b:Basin):CharArray {
        val out=space.tiles(Island27.tiles(b))
        // Leave room for two ranks around bends and keep diagonal steps legal.
        for(road in roads) for(n in road) for(off in intArrayOf(0,1,-1,W,-W))
            if(out[n+off]=='#') out[n+off]='.'
        return out
    }
}

/** v33. Author one bank in playable grid coordinates. Opposing nests, cover
 * and approaches are exact half-turns, including on the three basin variants.
 * The lanes retain their v31 lengths and defence positions. */
internal object Riverlands {
    private val w=Island.W
    private val h=Island.H
    private fun at(x:Int,y:Int)=y*w+x
    val northPit=at(20,18)
    // Buff first, then the three lesser packs in that quadrant.
    val nests=intArrayOf(at(16,28),at(13,20),at(21,25),at(13,34),
        at(30,40),at(23,42),at(31,34),at(40,42))
    fun tiles(b:Basin):CharArray {
        val cells=Island.tiles(b)
        fun paint(n:Int,c:Char) {
            cells[n]=c
            cells[Island.mirror(n)]=c
        }
        fun oval(x:Int,y:Int,rx:Int,ry:Int,c:Char) {
            for(i in -rx..rx) for(j in -ry..ry)
                if(i*i*ry*ry+j*j*rx*rx<=rx*rx*ry*ry) paint(at(x+i,y+j),c)
        }
        // Retain the island coast, replace the old upscaled interior. Close
        // asymmetric seams at the shoreline before carving the paired trails.
        for(n in cells.indices) {
            val inside=n%w in 10..50 && n/w in 10..44
            if(inside || cells[n]!='#') paint(n,'.')
        }
        // Eight clearings per half, separated by staggered ridges. No walls
        // over roads, the pit centres, or the camp arrival cells.
        for((x,y) in arrayOf(13 to 24,18 to 20,16 to 32,21 to 29,23 to 38,27 to 35,
            34 to 38,35 to 43,43 to 39)) {
            val long=when(b) { Basin.ESTUARY->2; Basin.CALDERA->3; Basin.SHOALS->if(x%2==0) 2 else 1 }
            if((x+y)%2==1) oval(x,y,long,1,'#') else oval(x,y,1,long,'#')
        }
        for((x,y) in arrayOf(11 to 26,16 to 22,19 to 30,22 to 34,27 to 43,37 to 40,44 to 36))
            oval(x,y,1,1,'*')
        for(n in nests) oval(n%w,n/w,2,2,'.')
        for(road in Island.roads) for(n in road) oval(n%w,n/w,1,1,'.')

        // River centreline passes through the midpoint and both pits.
        val width=when(b) { Basin.ESTUARY->27; Basin.CALDERA->22; Basin.SHOALS->19 }
        for(x in 12..30) for(y in 9..30) if(abs(10*y-9*x)<=width) paint(at(x,y),'~')
        oval(20,18,4,4,'~')
        // Brush on both banks at each side-lane mouth and mid entrance.
        // Leave an open channel down the middle and a dry path around each patch.
        for((x,y) in arrayOf(14 to 15,17 to 12,24 to 24,27 to 21)) oval(x,y,1,1,'*')
        return cells
    }
}
