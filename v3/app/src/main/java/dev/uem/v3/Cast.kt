package dev.uem.v3

/** IDs are slot-independent, zero based, append-only. The first twelve profiles
 * preserve the founding cast. Composition order belongs to the fixture. */
enum class School { TANK, BRUISER, FIGHTER, MAGE, ASSASSIN, MARKSMAN, ENCHANTER }
enum class Corps { ASSAULT, RECON, CONTROL, SENTINEL, BREACH, UTILITY }

data class Champion(val id:Int,val kit:Kit,val school:School,val role:Int,val trait:Int,val reach:Int,
                    val hp:Int,val perLevel:Int,val partner:Int,val counter:Int) {
    val preference=when(school) {
        School.ENCHANTER -> 3
        School.MAGE -> 1
        School.TANK -> 2
        else -> 0
    }
    val signature=(id*7+id/6)%8
    val specialty get()=when(signature) {
        0 -> "Breakwater · gain a shield on the ultimate"
        1 -> "Undertow · the second skill slows a target"
        2 -> "Riposte · basic attacks restore mana after a control effect"
        3 -> "Leech · recover health on a damaging ultimate"
        4 -> "Piercer · opener strips shields"
        5 -> "Tailwind · a third skill grants a short sprint"
        6 -> "Spotter · an ultimate reveals the impact area"
        else -> "Confluence · a third skill refunds mana"
    }
    val style get()=when(school) {
        School.TANK -> "Hold a narrow pass. Vulnerable to ranged poke."
        School.BRUISER -> "Trade in a long lane. Keep a route out of control effects."
        School.FIGHTER -> "Finish wounded targets. Avoid open ground."
        School.ASSASSIN -> "Flank an isolated carry. Retreat before reinforcements."
        School.MAGE -> "Poke from behind the wave. Conserve mana for rotations."
        School.ENCHANTER -> "Stay within aid range. Avoid a solo push."
        School.MARKSMAN -> "Scale with farm. Keep a front line between you and a diver."
    }
}
data class Operative(val id:Int,val name:String,val corps:Corps,val role:Int,val actions:List<Art>)

object Cast {
    private val names=listOf(
        "Brannoc Cairn Thava Ruln Korven Yorre Volka Maelo Grann Orso Jarek Teyr Olven Croma Veldan Suro Karsa Glain Harkon Renna",
        "Vesper Syl Ziven Jael Olen Myro Keslin Arbor Hessa Savra Mirok Ilyr Kenzo Tulan Pasha Noli Iven Koru Zala Tycho",
        "Solvi Pyra Alwen Orith Vinta Kiri Aksil Veila Nores Echoa Fynn Zuri Taren Idra Pella Kelm Nira Ilai Rimna Selin",
        "Larkin Kest Eloy Xai Suri Nyssa Yven Lokki Ciren Faron Hali Nerra Petra Kessia Kaito Rusa Soren Ellin Quorin Somra",
        "Mirel Auri Willow Odel Eira Halva Jori Elow Nelu Shaya Airin Ezren Vireo Luma Sastri Alna Dulce Remi Belva Tali",
        "Tovan Nacre Yaro Iro Senni Makoen Orlan Vanja Rooken Vena Solan Kesta Ezri Zipha Lilac Brin Tovin Silas Orris Fera"
    ).map { it.split(' ') }
    // Primary class counts follow from these six role affinities.
    private val schools=listOf(
        "TTTTTTTTBBBBBBFFFFMA","AAAABBBBFFFFFAAAAMTF","MMMMMMMMMMMMMMMAAAFF",
        "RRRRRRRRRRRRRRRRMFFB","EEEEEEEEEEEETTTTMMBB","TTTTTBBBBBFFAAAAFFEE")
    private val types="TBFMARE"
    private val calls=listOf(
        "Sable Rivet Saber Apex Wick Krait Amp Ink Cinder Haste Switch Razor",
        "Latch Slate Finch Orbit Teller Choir Moth Sweep Lens Echo Kite Trace",
        "Pip Lynx Gaze Kilo Line Spur Fadeout Tide Frame Bore Salt Quill",
        "Mako Flint Vise Wax Kitefin Cairnwood Sentry Arc Coil Ladle Lockbeam Banner",
        "Splice Wisp Grit Torque Ram Roar Smelt Crank Cutter Valve Hush Quarry",
        "Bulwark Gate Hive Shade Delta Cradle Vane Belt Drift Pin Ghostlight Hook"
    ).map { it.split(' ') }
    private val moves=arrayOf(Effect.SLASH,Effect.DASH,Effect.NOVA,Effect.HOOK,Effect.ROOT,Effect.ICE,
        Effect.FLAME,Effect.ARC,Effect.STORM,Effect.ARROW,Effect.HEAL,Effect.SHIELD)
    private val verbs="Cleave Vault Wake Snare Briars Rime Kindle Circuit Tempest Javelin Bloom Ward".split(' ')
    private val themes="Rust Sun Pearl Pine Star Dune Flint Salt Coral Snow Moon Rain Copper Kelp Bronze Dawn Mist Rose Tide Glass".split(' ')
    private val styles=arrayOf(
        intArrayOf(3,11,2,4,0,5),intArrayOf(1,0,6,2,11,3),intArrayOf(0,1,3,4,2,6),
        intArrayOf(7,6,5,8,4,2),intArrayOf(1,0,3,7,5,6),intArrayOf(9,4,6,7,8,5),
        intArrayOf(10,11,4,5,7,8))
    val passives=listOf("Lifeline · heal on strikes while wounded","Bastion · open with a barrier",
        "Pursuit · extra damage against wounded targets","Hearth · stronger ally aid",
        "Torrent · mana on strikes","Anchor · resist basic attacks","Swell · faster third attack",
        "Fault · extra siege damage","Hunt · stronger neutral attacks","Glimmer · longer sight")
    val heroes=List(120) { id ->
        val role=id%6
        val col=id/6
        val school=School.entries[types.indexOf(schools[role][col])]
        val pool=styles[school.ordinal]
        val trait=(col+role*3)%10
        val order=listOf(0,1,2,3,4,5).sortedBy { ((it+3)*(id*37+19)+it*it*11)%101 }
        val moveset=List(4) { k->
            val fx=pool[order[k]]
            Art(themes[(col+role*3+k*7)%20]+" "+verbs[fx],moves[fx],
                (if (k==3) 52 else 26)+(id*3+k*5)%12)
        }
        val kit=Arsenal.heroes.getOrNull(id)?.copy(passive=passives[trait]) ?: Kit(names[role][col],passives[trait],moveset)
        val range=when(school) {
            School.MAGE,School.ENCHANTER -> 25
            School.MARKSMAN -> 36
            else -> 2
        }
        Champion(id,kit,school,role,trait,range,when(school) {
            School.TANK -> 226
            School.BRUISER -> 208
            School.FIGHTER -> 192
            else -> 161
        }+id%9,1+col%3,(id+1+6*(id%4))%120,(id+5+6*(id%5))%120)
    }
    private val utilities=listOf(Effect.FLASH,Effect.FRAG,Effect.DRONE,Effect.SHIELD,Effect.SMOKE)
    private val functions="Glare Scatter Pulse Guard Fog".split(' ')
    val operatives=List(72) { id->
        val index=id/6
        val role=id%6
        val corps=Corps.entries[(role+index/2)%6]
        val name=calls[role][index]
        val acts=List(4) { k ->
            val u=(corps.ordinal+index+k*(index%4+1))%5
            val power=intArrayOf(2,24,6,21,6)[u]+(if (k==3) intArrayOf(1,13,5,15,4)[u] else k)
            if (id<12 && k==2) Arsenal.tools[id] else Art("$name "+functions[u],utilities[u],power)
        }
        Operative(id,name,corps,role,acts)
    }

    fun select(tide:Boolean,f:Fixture,a:Orders,b:Orders,skills:List<Skills>):List<Int> {
        val chosen=ArrayList<Int>(12)
        val width=if (tide) 20 else 12
        // Pick for matched roles in alternating order to avoid a permanent first pick.
        val picks=IntArray(12){ -1 }
        for (r in 0..5) for (seat in 0..1) {
            val side=(seat+f.week+r)%2
            val i=side*6+r
            val coach=if (side==0) a else b
            val skill=skills[i]
            val preset=coach.draft.getOrNull(r) ?: -1
            var best=Int.MIN_VALUE
            var winner=-1
            for (id in 0 until width*6) {
                if (id in chosen || id%6!=r && id!=preset || id!=preset && id in coach.draft) continue
                val mastery=if (tide) (skill.teamwork+f.club(side)*3+id*31)*(id+17) else 0
                val taste=Math.floorMod(id*37+id*id*11+f.week*13+skill.precision*3+skill.macro+f.club(side)+mastery,97)
                val lean=if (tide) heroes[id].school.ordinal else operatives[id].corps.ordinal
                val affinity=if (lean%3==coach.plan.ordinal) 15 else 0
                val combo=if (tide) {
                    (if ((side*6..side*6+5).any { picks[it]==heroes[id].partner }) 19 else 0)+
                        (if (((1-side)*6..(1-side)*6+5).any { picks[it]==heroes[id].counter }) 20 else 0)
                } else if ((side*6..side*6+5).none { picks[it]>=0 && operatives[picks[it]].corps.ordinal==lean }) 18 else 0
                val weight=taste+affinity+combo+if (id==preset) 500 else 0
                if (weight>best) { best=weight; winner=id }
            }
            picks[i]=winner
            chosen+=winner
        }
        return picks.toList()
    }
}
