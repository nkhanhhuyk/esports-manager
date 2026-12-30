package dev.uem.v3

/** Uppercase letters are pads, lowercase letters the outer approaches, digits the connectors.
 * These layouts and the rotation are match inputs for revision 7. Never reorder or edit in place. */
enum class District(val title: String, val exits: Int, layout: String,
    val art:Int=0,val theme:Int=-1,private val summary:String="",private val fuse:Int=0) {
    SUNBREAK("Sunbreak",2,"""
#########################################
#.......................................#
#.......................................#
#.................#####.........+.......#
#####....#######..#####..#######....#####
#####....#######..#####..#######....#####
#.........##.................##.........#
#.....A.+.##.................##.+.B.....#
#....+..+.##.......###.......##.+..+....#
#............####..###..####............#
#..######....####..###..####....######..#
#..######....0.....###.....1....######..#
#...........+...............+...........#
#.a......###....++...........###......b.#
#........###.......###....##.###........#
#####.##.....##....###....##.....##.#####
#####.##.....##...........##.....##.#####
#.....##...######.....++######...##.....#
#..++.##...######.......######...##.++..#
#.....##.+.....................+.##.....#
#........+........#####........+........#
#.........##...++.#####.++...##.........#
#..######.##.................##.######..#
#..######.##..###.......###..##.######..#
#.........##.....#######.....##.........#
#.......................................#
#.......................................#
#.......................................#
#########################################
"""),
    CANOPY("Canopy",3,"""
#############################################
#...........................................#
#...........................................#
#...........................................#
#........##########.......##########........#
######...##########.......##########...######
######...###.......+..B..+.......###...######
#........###..+###.+....++.###+..###........#
#.............+###.........###+.............#
#.....A.+......###..#####..###......+.C.....#
#....+....##...###..#####..###...##....+....#
#.........##........#####........##.........#
#..#####..##......+..###..+......##..#####..#
#..#####..##......+..###.1+......##..#####..#
#...........0.###....###....###.2...........#
#..a..........###.b.........###..........c..#
#......######.###......++...###.######......#
######.######..................#######.######
######..............#####......#.......######
#.....##.........###########...#.....##.....#
#.....##..######.###########.######..##.....#
#.+...##..######.............######..##...+.#
#.+...##......##.............##......##...+.#
#........++...##.............##...++........#
#.............##..##.###.##..##.............#
#...########..##..##.###.##..##..########...#
#...########.....................########...#
#...........................................#
#...........................................#
#...........................................#
#############################################
"""),
    FROSTLINE("Frostline",4,"""
#################################################
#...............................................#
#...............................................#
#.....................#####.....................#
#####....#####........#####........#####....#####
#####....#####........#####........#####....#####
#....+....##.........................##....+....#
#.....A...##..######.........######..##...D.....#
#......+..##..######.........######..##..+......#
#......+..##..........#####..........##..+......#
#...#####.....##......#####......##.....#####...#
#...#####..+..##....+.#####.+....##..+..#####...#
#...#####..+0.##..B.+..###..+.C..##.3+..#####...#
#.............##.+.....###.....+.##.............#
#......................###......................#
#...++...####..........###..........####...++...#
#.a......####..+.####..###..####.+..####......d.#
#........####..+.####.......####.+..####........#
#######...................................#######
#######......b......+1.###.2+......c.##...#######
#....##.+.....####.....###.....####.....+.##....#
#....##..###..####.###.###.###.####..###..##....#
#....##..###..####.###.....###.####..###..##....#
#....##...................................##....#
#......++#......+.....#####.....+.......++......#
#........#........##..#####..##.................#
#..........#####..##..#####..##..#####..........#
########...#####..##.........##..#####...########
########.................................########
#.....................#####.....................#
#............#######.........#######............#
#...............................................#
#...............................................#
#...............................................#
#################################################
"""),
    KEELWATER("Keelwater",2,VenueTiles.KEELWATER,R.drawable.keelwater,4,
        "A long pier looks over the cargo yard. Slip around the ferry to contest the north dock.",24),
    CINNABAR("Cinnabar",3,VenueTiles.CINNABAR,R.drawable.cinnabar,3,
        "The middle shrine sits above two canyon mouths. Trade a long flank for a short approach through the bazaar.",37),
    KILN("Kiln",4,VenueTiles.KILN,R.drawable.kiln,0,
        "Four foundries span staggered yards. Cut through the casting hall or use the outer conveyors.",40),
    NIGHT_ARCADE("Night Arcade",2,VenueTiles.NIGHT_ARCADE,R.drawable.night_arcade,1,
        "The elevated plaza overlooks a crooked service street. A switchback below B conceals a late push.",26),
    HELIX("Helix",3,VenueTiles.HELIX,R.drawable.helix,2,
        "The ring corridor circles two labs. A third pad guards the east service airlock.",23),
    GLASSHOUSE("Glasshouse",2,VenueTiles.GLASSHOUSE,R.drawable.glasshouse,5,
        "Fight through a hotel courtyard and a walled garden. Both connect to the west gallery.",25),
    WHITECAP("Whitecap",4,VenueTiles.WHITECAP,R.drawable.whitecap,6,
        "Separated ridge paths reach the relay towers. The lower weather station has a second entrance behind the ridge.",35),
    DOWNSHAFT("Downshaft",3,VenueTiles.DOWNSHAFT,R.drawable.downshaft,7,
        "Branching tunnels meet at the pump room. Break sight around the ore lifts to enter the deep vault.",22),
    RIVET_WORKS("Rivet Works",3,VenueTiles.RIVET_WORKS,R.drawable.rivet_works,0,
        "A fork at the smelter divides the pipe room from the loading docks.",26),
    HILL_MARKET("Hill Market",4,VenueTiles.HILL_MARKET,R.drawable.hill_market,1,
        "The tram station and market stalls offer diagonal approaches. A short passage links the two inner sites.",38),
    PRISM_ARRAY("Prism Array",2,VenueTiles.PRISM_ARRAY,R.drawable.prism_array,2,
        "Reach the reactor through the coolant loop or fight for the optics wing.",18),
    SALT_CROWN("Salt Crown",3,VenueTiles.SALT_CROWN,R.drawable.salt_crown,3,
        "The cliff path loops behind a fort above two street sites.",26),
    TIDE_ENGINE("Tide Engine",3,VenueTiles.TIDE_ENGINE,R.drawable.tide_engine,4,
        "Customs controls the centre of the dry docks. Watch the quay behind the ferry terminal.",23),
    LANTERN_ROW("Lantern Row",4,VenueTiles.LANTERN_ROW,R.drawable.lantern_row,5,
        "Split between residential alleys, the library and the gardens above the arcade.",39),
    AURORA_RELAY("Aurora Relay",2,VenueTiles.AURORA_RELAY,R.drawable.aurora_relay,6,
        "Cross the glacier to reach a recessed station or rotate through the cabin trail.",26),
    FAULT_CHAMBER("Fault Chamber",3,VenueTiles.FAULT_CHAMBER,R.drawable.fault_chamber,7,
        "The archive lies behind a circular access tunnel. Two side vaults offer tight corners.",26);

    private val rows=layout.trim().lines()
    internal val annex26 by lazy { Annex(this,rows,false) }
    internal val annex by lazy { Annex(this,rows) }
    val cols=rows.first().length
    val height=rows.size
    private fun markers(first: Char): IntArray {
        val cells=rows.joinToString("")
        return IntArray(exits) { cells.indexOf(first+it).also { n->require(n>0) } }
    }
    fun spawn(attack:Boolean,role:Int):Int {
        val origin=if (attack) entry else defence
        return origin + intArrayOf(-3,-2,-1,1,2,3)[role]
    }
    private val entry=layout.trim().replace("\n","").indexOf('@')
    private val defence=layout.trim().replace("\n","").indexOf('!')
    val sites=markers('A')
    val main=markers('a')
    val split=markers('0')
    val grid by lazy { Battlefield.Grid(rows.joinToString("\n") { line ->
        line.map { c -> if (c=='#' || c=='+') c else '.' }.joinToString("")
    },cols,height) }

    // More travel between pads leaves more time for a retake. Four ticks per second.
    val fuseTicks get()=when(this) { SUNBREAK->18; CANOPY->22; FROSTLINE->24; else->fuse }
    // Offset for the extra rotation through the ridge or tunnel after contact.
    fun relayTicks(version:Int):Int {
        val offset=if (version<14) 0 else when(this) { WHITECAP->4; DOWNSHAFT->2; else->0 }
        val utility=if(version>=16) when(this) {
            PRISM_ARRAY -> 4
            AURORA_RELAY -> 1
            GLASSHOUSE -> 3
            DOWNSHAFT -> 1
            CINNABAR -> 4
            KILN, HELIX, KEELWATER -> 1
            else -> 0
        } else 0
        // The last pair now plays nearer the relay. Allow the long retake
        // through Glasshouse's gallery and the two pipe room connectors.
        val retake=if (version<20) 0 else when(this) {
            GLASSHOUSE -> 3
            RIVET_WORKS -> 2
            else -> 0
        }
        // The extra walk to a planted site varies with the approaches.
        val travel=if(version<28) 0 else when(this) {
            CINNABAR -> 10
            NIGHT_ARCADE, DOWNSHAFT -> 6
            GLASSHOUSE -> 1
            else -> 4
        }
        // Cinnabar needs an extra second to cross the canyon and finish a cut
        // after v34 made a rifle hold at the shrine much more common.
        val canyon=if(version>=36 && this==CINNABAR) 4 else 0
        return fuseTicks+offset-utility+retake+travel+canyon
    }
    val briefing get()=when(this) {
        SUNBREAK -> "Two outer sites. Watch the long flanks and use the market lanes to split the defence."
        CANOPY -> "Three sites. Control the central crossing to rotate quickly between the wings."
        FROSTLINE -> "Four sites at different depths. Draw defenders toward one depot and strike another."
        else -> summary
    }

    fun nearest(cell: Int): Int {
        var best=0
        for (i in 1 until exits)
            if (grid.d2(cell,sites[i])<grid.d2(cell,sites[best])) best=i
        return best
    }
    companion object {
        val venues=entries.drop(3)
        val active=venues.take(8)
        fun legacy(year:Int,week:Int)=entries[Math.floorMod(year-2027+week,3)]
        fun calendar(year:Int,week:Int)=active[Math.floorMod(year-2027+week,active.size)]
        fun pool(year:Int)=if (Math.floorMod(year-2027,2)==0) active else venues.takeLast(8)
        fun choose(f:Fixture,a:Orders,b:Orders,seasonal:Boolean=false):District {
            val selected=if (seasonal) pool(f.year) else active
            if (f.practice.isNotEmpty()) return venues.first { it.name==f.practice }
            val first=if ((f.week+f.year)%2==0) a else b
            for (i in listOf(first.preference,if (first===a) b.preference else a.preference)) {
                if (i in venues.indices && venues[i] in selected && i!=a.veto && i!=b.veto) return venues[i]
            }
            for (shift in 0..2) {
                val map=selected[Math.floorMod(f.year-2027+f.week+shift,8)]
                if (map.ordinal-3!=a.veto && map.ordinal-3!=b.veto) return map
            }
            error("Two vetoes cannot exclude three venues")
        }
    }
}
