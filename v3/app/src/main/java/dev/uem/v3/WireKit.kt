package dev.uem.v3

/** These families share animation rigs and ammunition rules with the original replay sets. */
enum class Pattern(val rig:Gun,val names:String,val cost:Int,val reach:Int,val recoil:Int,val impact:Int) {
    PISTOL(Gun.FLICK,"Flick Tap Snap Tiny Fox Plume Lilt Sleet Jack Dime",0,195,1,22),
    AUTO_PISTOL(Gun.GALE,"Tick Click Haze Trim",750,158,3,11),
    SMG(Gun.GALE,"Gale Vent Trace Purr Ripple Nook Bolt Dart Lure Spark",1150,175,1,12),
    ASSAULT(Gun.TRESTLE,"Trestle Vale Wrath Duke Iris Talon Delta Zenith Brisk Mire Fork Crest",2350,255,2,18),
    BATTLE(Gun.TRESTLE,"Lance Reef Reeve North Jasper",2700,270,4,20),
    DMR(Gun.SURVEY,"Ledger Finch Comet Summit",2560,436,2,85),
    SNIPER(Gun.SURVEY,"Survey Nightfall Faraway Glacier Zenithal",3150,525,4,108),
    SHOTGUN(Gun.KNELL,"Knell Clank Rumble Hammer Swell Blast",1320,133,3,17),
    LMG(Gun.TRESTLE,"Bulldog Rampart Crane Grind",2490,239,5,19)
}
data class Weapon(val id:Int,val name:String,val type:Pattern,val variant:Int) {
    val gun=type.rig
    val price=type.cost+variant*53
    val damage=type.impact+variant%3-1
    val range=minOf(gun.range,type.reach+variant*6)
    val recoil=type.recoil+(variant%2)
    val accuracy=3-variant%5
    val movement=if (type==Pattern.LMG || type==Pattern.BATTLE || gun==Gun.SURVEY) 8 else variant%4
    val piercing=if (type==Pattern.BATTLE || type==Pattern.DMR) 4 else variant%3
    val reserve=gun.capacity*(if (type==Pattern.LMG) 7 else 3+variant%3)
    val reload=gun.reload+(if (variant%4==3) -1 else 0)
    val interval=if (type==Pattern.DMR) 5 else gun.interval
    val line get()="${type.name} · ${damage} × ${gun.burst} · ${range/32} tiles · ${gun.capacity}/$reserve · $price cr"
}
enum class Canister(val cost:Int,val description:String) {
    FRAGMENT(260,"Blast with splash damage"),
    SMOKE(160,"Block sight for both teams"),
    FLASH(210,"Blind exposed opponents"),
    INCENDIARY(290,"Burn a doorway for two seconds"),
    CONCUSSION(195,"Slow movement, reaction and aim"),
    DECOY(115,"Draw a rotation to the wrong pad"),
    EMP(185,"Jam scanners and electronic kit"),
    SENSOR(225,"Sweep nearby exposed positions"),
    BREACH(215,"Break gate panels and shields within two tiles and strip plating"),
    FOAM(145,"Trap movement inside the patch"),
    DISRUPTION(120,"Mask the direction of return fire"),
    BARRIER(270,"Throw a 32 HP barrier in front of an ally for 3 seconds")
}
enum class Rig(val title:String,val cost:Int,val guard:Int,val weight:Int) {
    LIGHT("Fleet",295,11,0), STANDARD("Cinder",530,21,1),
    HEAVY("Keep",780,31,3), SPECIALIST("Sieve",645,18,1)
}
enum class Guard(val title:String,val cost:Int,val life:Int,val drag:Int) {
    HAND("Palm",205,10,0), BALLISTIC("Ironwood",600,31,3), EXTEND("Fanfold",420,16,2),
    DEPLOY("Tripod",430,19,1), CLEAR("Crystal",315,14,1), WALL("Breakwall",700,34,4)
}
enum class Module(val label:String,val gear:String,val benefit:String) {
    RECON("Recon","Owl Beacon Dial Aether","Scan on first contact"),
    ENTRY("Entry","Chisel Drill Axe Key","Shred plating on impact"),
    TRAP("Detection","Web Thread Chime Coil","Slow the first enemy to cross the line"),
    BRACE("Reinforcement","Beam Mantle Anchor Brace","Reinforce armour at round start"),
    JAM("Countermeasures","Silence Mirage Static Fader","Disrupt attacker scans"),
    SUPPORT("Support","Sling Stock Spring Grip","Faster reloads and more reserve")
}
data class Gadget(val id:Int,val title:String,val kind:Module,val strength:Int) {
    val cost=110+35*strength
}
data class Load(val model:Weapon,val blade:Int,val suit:Rig?,val guard:Guard?,val grenade:Canister?,val gadget:Gadget?) {
    val cost=model.price+(suit?.cost ?: 0)+(guard?.cost ?: 0)+(grenade?.cost ?: 0)+(gadget?.cost ?: 0)
    val armour=(suit?.guard ?: 0)+(guard?.life ?: 0)+(if (gadget?.kind==Module.BRACE) 3*gadget.strength else 0)
    val drag=(guard?.drag ?: 0)+(suit?.weight ?: 0)
    val label get()=listOfNotNull(model.name,Depot.blades[blade],suit?.title,guard?.title,grenade?.name,gadget?.title).joinToString(" · ")
}
data class Hazard(val cell:Int,val end:Int,val owner:Int,val fire:Boolean)
object Depot {
    val models=buildList {
        for (t in Pattern.entries) t.names.split(' ').forEachIndexed { i,n -> add(Weapon(size,n,t,i)) }
    }
    val blades=listOf("Fin","Pike","Tine","Billhook")
    val modules=buildList {
        for (k in Module.entries) k.gear.split(' ').forEachIndexed { i,n -> add(Gadget(size,n,k,i+1)) }
    }
    private val rack=Gun.entries.map { g-> models.filter { it.gun==g } }
    fun buy(op:Operative,gun:Gun,budget:Int,chapter:Int,skill:Int,venue:District,plan:Plan,competitive:Boolean=false):Load {
        val style=op.id*31+skill*5+venue.ordinal+chapter*7+plan.ordinal
        val group=rack[gun.ordinal]
        val target=style%group.size
        var best=models[0]
        for (i in group.indices) {
            val offer=group[(target+i)%group.size]
            // A heavy support gun needs a set hold. A close-entry specialist
            // prefers the full SMG when there is enough money for it.
            if(competitive) {
                if(offer.type==Pattern.LMG && (plan!=Plan.CONTROL || op.role!=5)) continue
                if(offer.type==Pattern.AUTO_PISTOL && op.role!=0 && budget>=Pattern.SMG.cost) continue
            }
            if (offer.price<=budget) { best=offer; break }
        }
        var cash=budget-best.price
        val armour=Rig.entries[(op.corps.ordinal+chapter+skill)%4].takeIf { it.cost<=cash }
            ?: Rig.LIGHT.takeIf { it.cost<=cash }
        cash-=armour?.cost ?: 0
        val shield=if (op.corps==Corps.SENTINEL || op.role==5) Guard.entries[style%6].takeIf {
            it.cost<=cash && best.gun!=Gun.SURVEY && (it!=Guard.BALLISTIC || best.gun==Gun.FLICK) } else null
        cash-=shield?.cost ?: 0
        val nade=Canister.entries[(style+op.corps.ordinal)%12].takeIf { it.cost<=cash && shield==null }
        cash-=nade?.cost ?: 0
        val gadget=modules[((op.corps.ordinal+chapter)%6)*4+style%4].takeIf { it.cost<=cash }
        return Load(best,style%4,armour,shield,nade,gadget)
    }
}

// Revision 32. This is conditional on a hit. A steady first shot has the best
// placement. A pellet spread is one shell and never qualifies as a rifle tap.
internal object Placement {
    fun headChance(type:Pattern, precision:Int, proficiency:Int, moving:Boolean, linedUp:Boolean,
                   fresh:Boolean, recoil:Int, index:Int, range:Double):Double {
        val base=when(type) {
            Pattern.BATTLE, Pattern.DMR -> .29
            Pattern.ASSAULT -> .265
            Pattern.PISTOL -> .235
            Pattern.SNIPER -> .25
            Pattern.SMG -> .145
            Pattern.AUTO_PISTOL, Pattern.LMG -> .12
            Pattern.SHOTGUN -> return (.065-.045*range).coerceIn(.015,.065)
        }
        return (base+(precision-65)*.0027+(proficiency-5)*.006+
            (if(linedUp) .075 else 0.0)+(if(fresh && index==0) .08 else 0.0)-
            (if(moving) .096 else 0.0)-.063*range-recoil*.008-index*.054).coerceIn(.035,.57)
    }
    fun headDamage(type:Pattern,body:Int)=when(type) {
        Pattern.SNIPER, Pattern.DMR -> body*2
        Pattern.BATTLE, Pattern.ASSAULT -> body*8
        Pattern.LMG -> body*6
        Pattern.SMG, Pattern.AUTO_PISTOL -> body*4
        Pattern.PISTOL -> body*5
        Pattern.SHOTGUN -> body*2
    }
}
