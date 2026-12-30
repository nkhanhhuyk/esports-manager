package dev.uem.v3

import kotlin.math.*

/** Navigation and sight on authored grids. The scenery baker reads these same tiles. */
object Battlefield {
    const val W = 31
    const val H = 23
    const val TILE = 32
    const val WIDTH = W*TILE
    const val HEIGHT = H*TILE
    fun cell(x: Int, y: Int) = y*W+x
    fun x(cell: Int) = cell%W*TILE+TILE/2
    fun y(cell: Int) = cell/W*TILE+TILE/2
    fun id(p: Pose) = cell(p.x/TILE,p.y/TILE)
    fun mirror(i: Int) = W*H-1-i
    fun d2(a: Int,b: Int): Int {
        val dx = a%W-b%W
        val dy = a/W-b/W
        return dx*dx+dy*dy
    }
    val hearts = intArrayOf(cell(2,20),cell(28,2))
    val camps = intArrayOf(cell(8,13),cell(22,9))
    val pit = cell(12,7)
    val sites = intArrayOf(cell(5,6),cell(25,6))
    val tide = Grid("""
###############################
#.............................#
#.~~~.........................#
#..~~~~.......................#
#....~~~.............#........#
#....####..###..####.#........#
#....####~~~~~................#
#........~~~............##....#
#....##...~~~~..........##....#
#....##..##~~~~...............#
#....##..##..~~~..............#
#....##..##...~~~...##..##....#
#..............~~~..##..##....#
#...............~~~~##..##....#
#....##..........~~~~...##....#
#....##............~~~........#
#................~~~~~####....#
#........#.####..###..####....#
#........#.............~~~....#
#.......................~~~~..#
#.........................~~~.#
#.............................#
###############################
""")
    val caldera by lazy { Grid("""
###############################
#.............................#
#~~...........................#
#.~~..........................#
#..~~~......#####.##..........#
#...####........#.............#
#...#.~~~.#.....#..*..........#
#...#...~~#..**...............#
#...#.....#~##..........**....#
#...#..##.#~~~................#
#.....*##....~~...............#
#.....*##.....~~~.....##*.....#
#...............~~....##*.....#
#................~~~#.##..#...#
#....**..........##~#.....#...#
#...............**..#~~...#...#
#..........*..#.....#.~~~.#...#
#.............#........####...#
#..........##.#####......~~~..#
#..........................~~.#
#...........................~~#
#.............................#
###############################
""") }
    val shoals by lazy { Grid("""
###############################
#.............................#
#......~~.....................#
#.......~~....................#
#....#..~~~....#####..........#
#...*#...~~~##................#
#...*#.####~##................#
#....#...#.~~..#..............#
#.......*#..~**#..............#
#.......*....~~...............#
#...##..###..~~~.........##...#
#...##.....*..~~~..*.....##...#
#...##.........~~~..###..##...#
#...............~~....*.......#
#..............#**~..#*.......#
#..............#..~~.#...#....#
#................##~####.#*...#
#................##~~~...#*...#
#..........#####....~~~..#....#
#....................~~.......#
#.....................~~......#
#.............................#
###############################
""") }
    val wire = Grid("""
###############################
#.............................#
#.............###.............#
#.............................#
####.....####.....####.....####
####...+.####.....####.+...####
#......+...##.....##...+......#
#..........##.###.##..........#
#..####..+.##.###.##.+..####..#
#..####.................####..#
#.............................#
##......###.+.###.+.###......##
##..##........###........##..##
#...##...................##...#
#...##..#####.....#####..##...#
#...##..#####..+..#####..##...#
#.............................#
#....++..##.........##...++...#
######...##..#####..##...######
#.............................#
#.............................#
#.............................#
###############################
""")

    /** Reverse flood per destination. No search or ray allocation in the inner simulation loop.
     * A centre ray crossing an exact corner touches both adjacent tiles. */
    class Grid(input: String, val cols: Int=W, val rows: Int=H) {
        val width=cols*TILE
        val height=rows*TILE
        fun cell(x: Int,y: Int)=y*cols+x
        fun x(n: Int)=n%cols*TILE+TILE/2
        fun y(n: Int)=n/cols*TILE+TILE/2
        fun id(p: Pose)=cell(p.x/TILE,p.y/TILE)
        fun d2(a: Int,b: Int): Int {
            val dx=a%cols-b%cols
            val dy=a/cols-b/cols
            return dx*dx+dy*dy
        }
        fun obscured(a: Int,b: Int,c: Int)=Battlefield.obscured(a,b,c,cols)
        val steps=intArrayOf(1,-1,cols,-cols,cols-1,cols+1,-cols-1,1-cols)
        private val map = input.trim().replace("\n","")
        val cells = map.indices.filter { open(it) }.toIntArray()
        // Only walkable origins and destinations need entries. One signed offset per first step.
        private val count=cells.size
        private val rank=IntArray(cols*rows) { -1 }.apply {
            for (i in cells.indices) this[cells[i]]=i
        }
        private val routes=ByteArray(count*count)
        // The distance is fixed by the two cell coordinates. Store only the
        // one bit of information that requires a ray through the scenery.
        private val sight = LongArray((count*count+63)/64)
        private val col=IntArray(map.length) { it%cols }
        private val row=IntArray(map.length) { it/cols }
        private fun visible(index:Int)=(sight[index ushr 6] and (1L shl (index and 63)))!=0L
        fun tile(i:Int)=map[i]
        fun open(i: Int) = map[i]=='.' || map[i]=='~' || map[i]=='*'
        fun step(a: Int, b: Int) = a+routes[rank[b]*count+rank[a]]
        fun clear(a: Int, b: Int) = rank[a]>=0 && rank[b]>=0 && visible(rank[a]*count+rank[b])
        fun clearDistance2(a: Int,b: Int): Int {
            if(!clear(a,b)) return Short.MAX_VALUE.toInt()
            val dx=col[a]-col[b]
            val dy=row[a]-row[b]
            return dx*dx+dy*dy
        }
        init {
            require(map.length==cols*rows && cols<126)
            val neighbours = Array(map.length) { a ->
                if (!open(a)) intArrayOf() else intArrayOf(-cols, cols, -1, 1, -cols-1, cols+1, -cols+1, cols-1)
                    .map { a+it }.filter { open(it) && ray(a,it) }.toIntArray()
            }
            val queue = IntArray(count)
            for (a in cells) {
                val base = rank[a]*count
                for (b in cells) if (ray(a,b)) {
                    val index=base+rank[b]
                    val word=index ushr 6
                    sight[word]=sight[word] or (1L shl (index and 63))
                }
                queue[0] = a
                var size = 1
                var at = 0
                while (at<size) {
                    val b = queue[at++]
                    for (n in neighbours[b]) if (n!=a && routes[base+rank[n]].toInt()==0) {
                        routes[base+rank[n]] = (b-n).toByte()
                        queue[size++] = n
                    }
                }
                check(size==cells.size)
            }
        }
        private fun ray(a: Int, b: Int): Boolean {
            val dx = b%cols-a%cols
            val dy = b/cols-a/cols
            val h = dx.sign
            val v = dy.sign*cols
            var p = a
            var ix = abs(dy)
            var iy = abs(dx)
            while (p!=b) {
                if (ix==iy && (!open(p+h) || !open(p+v))) return false
                val horizontal = ix<=iy
                if (iy<=ix) { p+=v; iy+=2*abs(dx) }
                if (horizontal) { p+=h; ix+=2*abs(dy) }
                if (!open(p)) return false
            }
            return true
        }
    }

    // Smoke is a fixed disc in the alley, independent of the operator who deployed it.
    fun obscured(a: Int,b: Int,c: Int,cols: Int=W): Boolean {
        if (c<0) return false
        val dx = b%cols-a%cols
        val dy = b/cols-a/cols
        val u = c%cols-a%cols
        val v = c/cols-a/cols
        val t = u*dx+v*dy
        val len = dx*dx+dy*dy
        if (t<=0) return u*u+v*v<=3
        if (t>=len) return (u-dx)*(u-dx)+(v-dy)*(v-dy)<=3
        val cross = u*dy-v*dx
        return cross*cross*4<=len*13
    }
}

enum class Piece { WAVE, SPIRE, HEART, CAMP, LEVIATHAN, INHIBITOR, GUARD }
data class Token(val kind: Piece, val side: Int, val lane: Int, val cell: Int, val hp: Int, val max: Int,
                 val members: List<Int> = emptyList(), val creature: Creature? = null, val readyIn: Int = 0)
data class Volley(val from: Int, val to: Int, val side: Int, val melee: Boolean, val target: Int = -1,
                  val damage: Int = 0, val absorbed: Int = 0,
                  val attacker:Int = -1, val wave:Int = -1, val member:Int = -1,
                  val lastHit:Boolean = false, val firingMember:Int = -1)
data class Field(val pieces: List<Token>, val attacks: List<Volley>, val clouds: List<Int>,
                 val call: String, val goldA: Int, val goldB: Int, val ready: Int, val vision: List<Int>,
                 val respawns: List<Int>, val dropped: Int = -1, val cutting: Int = -1,
                 val blessings: List<Int> = emptyList(), val captures: List<Int> = emptyList(),
                 val district: District? = null, val pad: Int = -1, val contact: Int = -1,
                 val jobs: List<Int> = emptyList(),val builds: List<TideBuild> = emptyList(),
                 val scouts: List<Int> = emptyList(),
                 val reserve:List<Int> = emptyList(),val spent:List<Boolean> = emptyList(),
                 val draft:List<Int> = emptyList(),val loads:List<Load> = emptyList(),
                 val toolIndex:List<Int> = emptyList(),val zones:List<Hazard> = emptyList(),val basin:Basin=Basin.ESTUARY,
                 val visionRadius:List<Int> = emptyList(),val cover:List<Cover> = emptyList(),val tideState:TideState?=null,
                 val angles:List<Int> = emptyList(),val moves:List<Entry> = emptyList(),val extended:Boolean=false,val expanded:Boolean=false,val riverlands:Boolean=false) {
    internal val banks get()=if(riverlands) basin.riverlands else if(expanded) basin.island else if(extended) basin.island27 else basin.banks
    val sites get()=district?.let { if(expanded) it.annex.sites else if(extended) it.annex26.sites else it.sites }
    val terrain get()=district?.let { if(expanded) it.annex.grid else if(extended) it.annex26.grid else it.grid } ?: when {
        tideState==null -> basin.grid
        tideState.broken -> banks.broken
        else -> banks.grid
    }
    fun tool(id:Int)=draft.getOrNull(id)?.let { Cast.operatives[it].actions[toolIndex[id].coerceIn(0,3)] } ?: Arsenal.tools[id]
    fun kit(id:Int)=draft.getOrNull(id)?.let { Cast.heroes[it].kit } ?: Arsenal.heroes[id]
    fun alias(game:Sport,id:Int)=when {
        draft.isEmpty() -> Arsenal.name(game,id)
        game==Sport.TIDE -> kit(id).name
        else -> Cast.operatives[draft[id]].name
    }
}
