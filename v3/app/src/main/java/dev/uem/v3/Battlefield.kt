package dev.uem.v3

import kotlin.math.*

/** One authored grid per title. The scenery baker reads these same tiles. */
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
    class Grid(input: String) {
        private val map = input.trim().replace("\n","")
        val cells = map.indices.filter { open(it) }.toIntArray()
        private val count = W*H
        private val routes = ShortArray(count*count)
        // Reuse precomputed clear distances for visibility, targeting and gun ranges.
        private val sight = ShortArray(count*count) { Short.MAX_VALUE }
        fun open(i: Int) = map[i]=='.' || map[i]=='~'
        fun step(a: Int, b: Int) = routes[b*count+a].toInt()
        fun clear(a: Int, b: Int) = sight[a*count+b]!=Short.MAX_VALUE
        fun clearDistance2(a: Int,b: Int)=sight[a*count+b].toInt()
        init {
            require(map.length == count)
            val neighbours = Array(count) { a ->
                if (!open(a)) intArrayOf() else intArrayOf(-W, W, -1, 1, -W-1, W+1, -W+1, W-1)
                    .map { a+it }.filter { open(it) && ray(a,it) }.toIntArray()
            }
            val queue = IntArray(count)
            for (a in cells) {
                val base = a*count
                for (b in cells) if (ray(a,b)) sight[base+b] = d2(a,b).toShort()
                routes[base+a] = a.toShort()
                queue[0] = a
                var size = 1
                var at = 0
                while (at<size) {
                    val b = queue[at++]
                    for (n in neighbours[b]) if (routes[base+n].toInt()==0) {
                        routes[base+n] = b.toShort()
                        queue[size++] = n
                    }
                }
                check(size==cells.size)
            }
        }
        private fun ray(a: Int, b: Int): Boolean {
            val dx = b%W-a%W
            val dy = b/W-a/W
            val h = dx.sign
            val v = dy.sign*W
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
    fun obscured(a: Int,b: Int,c: Int): Boolean {
        if (c<0) return false
        val dx = b%W-a%W
        val dy = b/W-a/W
        val u = c%W-a%W
        val v = c/W-a/W
        val t = u*dx+v*dy
        val len = dx*dx+dy*dy
        if (t<=0) return d2(a,c)<=3
        if (t>=len) return d2(b,c)<=3
        val cross = u*dy-v*dx
        return cross*cross*4<=len*13
    }
}

enum class Piece { WAVE, SPIRE, HEART, CAMP, LEVIATHAN }
data class Token(val kind: Piece, val side: Int, val lane: Int, val cell: Int, val hp: Int, val max: Int,
                 val members: List<Int> = emptyList(), val creature: Creature? = null, val readyIn: Int = 0)
data class Volley(val from: Int, val to: Int, val side: Int, val melee: Boolean, val target: Int = -1,
                  val damage: Int = 0, val absorbed: Int = 0)
data class Field(val pieces: List<Token>, val attacks: List<Volley>, val clouds: List<Int>,
                 val call: String, val goldA: Int, val goldB: Int, val ready: Int, val vision: List<Int>,
                 val respawns: List<Int>, val dropped: Int = -1, val cutting: Int = -1,
                 val blessings: List<Int> = emptyList(), val captures: List<Int> = emptyList())
