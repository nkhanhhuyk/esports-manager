package dev.uem.v3

/** Stable content keys. Prices are total prices, including the component consumed on upgrade. */
enum class Relic(val title:String, val cost:Int, val family:Int, val power:Int, val purpose:String, val group:String="", private val recipe:Int=-1, val secondary:Int=-1) {
    EDGE("Reef knife",90,0,2,"Attack"),
    GLASS("Tinted prism",95,1,2,"Skill power"),
    MAIL("Iron scale",95,2,1,"Armour"),
    SEED("Sun seed",80,3,1,"Healing and shielding"),
    CLAW("Marsh talon",90,4,3,"Monster damage"),
    LENS("Pilot light",85,5,1,"Sight radius"),
    LANCE("Stormlance",360,0,7,"Attack"),
    FANG("Gale fang",395,0,5,"Attack and every third strike heals 9"),
    HAMMER("Crag hammer",370,0,4,"Attack and +8 siege power"),
    QUILL("Frost quill",370,1,8,"Skill power"),
    ORBIT("Moon orbit",395,1,5,"Skill power and faster mana recovery"),
    TORCH("Witchlight",365,1,4,"Skill power and +10 damage to impaired targets"),
    BASTION("Hull plate",380,2,4,"Armour"),
    VEIL("Mist mantle",355,2,2,"Armour and -4 skill damage taken"),
    BUCKLER("Haven wall",340,2,2,"Armour and +3 against turrets"),
    FLOWER("Rose of dawn",360,3,9,"Healing and shielding"),
    BELL("Mercy chime",345,3,5,"Healing and shielding, +12 on low allies"),
    TIDE("Salt spring",375,3,4,"Healing and shielding, restore 4 HP every 3s"),
    BLADE("Wild cleaver",340,4,10,"Monster and Subjugate damage"),
    TUSK("Gilded tusk",350,4,6,"Monster damage and +45 per camp"),
    COMPASS("Glass compass",350,5,2,"Sight radius"),
    BEACON("Dawn beacon",385,5,1,"Sight radius and faster roaming"),
    R022("Coral pin",60,0,1,"attack","Basic",-1,-1),
    R023("Iris chip",65,1,1,"skill power","Basic",-1,-1),
    R024("Deep stud",70,2,1,"armour","Basic",-1,-1),
    R025("Flint thread",75,3,1,"aid","Basic",-1,-1),
    R026("Black bone",80,4,1,"monster damage","Basic",-1,-1),
    R027("Storm wick",85,5,1,"sight","Basic",-1,-1),
    R028("Iron pin",70,0,1,"attack","Basic",-1,-1),
    R029("Ash chip",75,1,1,"skill power","Basic",-1,-1),
    R030("Tide stud",80,2,1,"armour","Basic",-1,-1),
    R031("Grey thread",85,3,1,"aid","Basic",-1,-1),
    R032("Gold bone",90,4,1,"monster damage","Basic",-1,-1),
    R033("Sun wick",95,5,1,"sight","Basic",-1,-1),
    R034("Moon pin",80,0,2,"attack","Basic",-1,-1),
    R035("Glass chip",85,1,2,"skill power","Basic",-1,-1),
    R036("Emerald stud",90,2,2,"armour","Basic",-1,-1),
    R037("Frost thread",95,3,2,"aid","Basic",-1,-1),
    R038("Moss bone",100,4,2,"monster damage","Basic",-1,-1),
    R039("Opal wick",105,5,2,"sight","Basic",-1,-1),
    R040("Coral blade",146,0,2,"attack","Intermediate",0,1),
    R041("Coral rod",154,1,2,"skill power","Intermediate",1,2),
    R042("Iris plate",162,2,2,"armour","Intermediate",2,3),
    R043("Iris leaf",170,3,2,"aid","Intermediate",3,4),
    R044("Deep claw",178,4,2,"monster damage","Intermediate",4,5),
    R045("Deep mirror",146,5,2,"sight","Intermediate",5,0),
    R046("Flint blade",159,0,2,"attack","Intermediate",28,1),
    R047("Flint rod",167,1,2,"skill power","Intermediate",29,2),
    R048("Black plate",175,2,2,"armour","Intermediate",30,3),
    R049("Black leaf",183,3,2,"aid","Intermediate",31,4),
    R050("Storm claw",151,4,2,"monster damage","Intermediate",32,5),
    R051("Storm mirror",159,5,2,"sight","Intermediate",33,0),
    R052("Iron blade",172,0,2,"attack","Intermediate",34,1),
    R053("Iron rod",180,1,2,"skill power","Intermediate",35,2),
    R054("Ash plate",188,2,2,"armour","Intermediate",36,3),
    R055("Ash leaf",156,3,2,"aid","Intermediate",37,4),
    R056("Tide claw",164,4,2,"monster damage","Intermediate",38,5),
    R057("Tide mirror",172,5,2,"sight","Intermediate",39,0),
    R058("Grey blade",185,0,3,"attack","Intermediate",22,2),
    R059("Grey rod",193,1,3,"skill power","Intermediate",23,3),
    R060("Gold plate",161,2,3,"armour","Intermediate",24,4),
    R061("Gold leaf",169,3,3,"aid","Intermediate",25,5),
    R062("Sun claw",177,4,3,"monster damage","Intermediate",26,0),
    R063("Sun mirror",185,5,3,"sight","Intermediate",27,1),
    R064("Moon blade",198,0,3,"attack","Intermediate",28,2),
    R065("Moon rod",166,1,3,"skill power","Intermediate",29,3),
    R066("Glass plate",174,2,3,"armour","Intermediate",30,4),
    R067("Glass leaf",182,3,3,"aid","Intermediate",31,5),
    R068("Emerald claw",190,4,3,"monster damage","Intermediate",32,0),
    R069("Emerald mirror",198,5,3,"sight","Intermediate",33,1),
    R070("Frost blade",171,0,3,"attack","Intermediate",34,2),
    R071("Frost rod",179,1,3,"skill power","Intermediate",35,3),
    R072("Moss plate",187,2,3,"armour","Intermediate",36,4),
    R073("Moss leaf",195,3,3,"aid","Intermediate",37,5),
    R074("Opal claw",203,4,3,"monster damage","Intermediate",38,0),
    R075("Opal mirror",171,5,3,"sight","Intermediate",39,1),
    R076("Coral spear",275,0,4,"attack","Physical",40,1),
    R077("Iris spear",289,0,5,"attack","Physical",46,2),
    R078("Deep spear",303,0,6,"attack","Physical",52,3),
    R079("Flint spear",317,0,4,"attack","Physical",58,1),
    R080("Black spear",331,0,5,"attack","Physical",64,2),
    R081("Storm spear",345,0,6,"attack","Physical",70,3),
    R082("Iron spear",359,0,4,"attack","Physical",40,1),
    R083("Ash spear",373,0,5,"attack","Physical",46,2),
    R084("Tide spear",284,0,6,"attack","Physical",52,3),
    R085("Grey spear",298,0,4,"attack","Physical",58,1),
    R086("Gold spear",312,0,5,"attack","Physical",64,2),
    R087("Sun spear",326,0,6,"attack","Physical",70,3),
    R088("Moon spear",340,0,4,"attack","Physical",40,1),
    R089("Glass spear",354,0,5,"attack","Physical",46,2),
    R090("Emerald spear",368,0,6,"attack","Physical",52,3),
    R091("Coral stave",275,1,5,"skill power","Magic",41,2),
    R092("Iris stave",289,1,6,"skill power","Magic",47,3),
    R093("Deep stave",303,1,7,"skill power","Magic",53,4),
    R094("Flint stave",317,1,5,"skill power","Magic",59,2),
    R095("Black stave",331,1,6,"skill power","Magic",65,3),
    R096("Storm stave",345,1,7,"skill power","Magic",71,4),
    R097("Iron stave",359,1,5,"skill power","Magic",41,2),
    R098("Ash stave",373,1,6,"skill power","Magic",47,3),
    R099("Tide stave",284,1,7,"skill power","Magic",53,4),
    R100("Grey stave",298,1,5,"skill power","Magic",59,2),
    R101("Gold stave",312,1,6,"skill power","Magic",65,3),
    R102("Sun stave",326,1,7,"skill power","Magic",71,4),
    R103("Moon stave",340,1,5,"skill power","Magic",41,2),
    R104("Glass stave",354,1,6,"skill power","Magic",47,3),
    R105("Emerald stave",368,1,7,"skill power","Magic",53,4),
    R106("Coral carapace",275,2,2,"armour","Defence",42,3),
    R107("Iris carapace",289,2,3,"armour","Defence",48,4),
    R108("Deep carapace",303,2,4,"armour","Defence",54,5),
    R109("Flint carapace",317,2,2,"armour","Defence",60,3),
    R110("Black carapace",331,2,3,"armour","Defence",66,4),
    R111("Storm carapace",345,2,4,"armour","Defence",72,5),
    R112("Iron carapace",359,2,2,"armour","Defence",42,3),
    R113("Ash carapace",373,2,3,"armour","Defence",48,4),
    R114("Tide carapace",284,2,4,"armour","Defence",54,5),
    R115("Grey carapace",298,2,2,"armour","Defence",60,3),
    R116("Gold carapace",312,2,3,"armour","Defence",66,4),
    R117("Sun carapace",326,2,4,"armour","Defence",72,5),
    R118("Moon carapace",340,2,2,"armour","Defence",42,3),
    R119("Glass carapace",354,2,3,"armour","Defence",48,4),
    R120("Emerald carapace",368,2,4,"armour","Defence",54,5),
    R121("Coral repeater",275,0,4,"attack","Tempo",40,0),
    R122("Iris repeater",289,0,5,"attack","Tempo",46,0),
    R123("Deep repeater",303,0,6,"attack","Tempo",52,0),
    R124("Flint repeater",317,0,4,"attack","Tempo",58,0),
    R125("Black repeater",331,0,5,"attack","Tempo",64,0),
    R126("Storm repeater",345,0,6,"attack","Tempo",70,0),
    R127("Iron repeater",359,0,4,"attack","Tempo",40,0),
    R128("Ash repeater",373,0,5,"attack","Tempo",46,0),
    R129("Tide repeater",284,0,6,"attack","Tempo",52,0),
    R130("Grey repeater",298,0,4,"attack","Tempo",58,0),
    R131("Gold repeater",312,0,5,"attack","Tempo",64,0),
    R132("Sun repeater",326,0,6,"attack","Tempo",70,0),
    R133("Coral gauntlet",275,0,4,"attack","Hybrid",40,2),
    R134("Iris gauntlet",289,1,6,"skill power","Hybrid",47,2),
    R135("Deep gauntlet",303,0,6,"attack","Hybrid",52,2),
    R136("Flint gauntlet",317,1,5,"skill power","Hybrid",59,2),
    R137("Black gauntlet",331,0,5,"attack","Hybrid",64,2),
    R138("Storm gauntlet",345,1,7,"skill power","Hybrid",71,2),
    R139("Iron gauntlet",359,0,4,"attack","Hybrid",40,2),
    R140("Ash gauntlet",373,1,6,"skill power","Hybrid",47,2),
    R141("Tide gauntlet",284,0,6,"attack","Hybrid",52,2),
    R142("Grey gauntlet",298,1,5,"skill power","Hybrid",59,2),
    R143("Gold gauntlet",312,0,5,"attack","Hybrid",64,2),
    R144("Sun gauntlet",326,1,7,"skill power","Hybrid",71,2),
    R145("Coral censer",275,3,5,"aid","Aid",43,4),
    R146("Iris censer",289,3,6,"aid","Aid",49,5),
    R147("Deep censer",303,3,7,"aid","Aid",55,0),
    R148("Flint censer",317,3,5,"aid","Aid",61,4),
    R149("Black censer",331,3,6,"aid","Aid",67,5),
    R150("Storm censer",345,3,7,"aid","Aid",73,0),
    R151("Iron censer",359,3,5,"aid","Aid",43,4),
    R152("Ash censer",373,3,6,"aid","Aid",49,5),
    R153("Tide censer",284,3,7,"aid","Aid",55,0),
    R154("Coral fang",275,4,6,"monster damage","Jungle",44,0),
    R155("Iris fang",289,4,7,"monster damage","Jungle",50,0),
    R156("Deep fang",303,4,8,"monster damage","Jungle",56,0),
    R157("Flint fang",317,4,6,"monster damage","Jungle",62,0),
    R158("Black fang",331,4,7,"monster damage","Jungle",68,0),
    R159("Storm fang",345,4,8,"monster damage","Jungle",74,0),
    R160("Coral sextant",275,5,1,"sight","Vision",45,0),
    R161("Iris sextant",289,5,1,"sight","Vision",51,1),
    R162("Deep sextant",303,5,1,"sight","Vision",57,2),
    R163("Flint sextant",317,5,1,"sight","Vision",63,0),
    R164("Black sextant",331,5,1,"sight","Vision",69,1),
    R165("Storm sextant",345,5,1,"sight","Vision",75,2),
    R166("Coral striders",275,2,2,"armour","Boots",42,5),
    R167("Iris striders",289,2,3,"armour","Boots",48,5),
    R168("Deep striders",303,2,4,"armour","Boots",54,5),
    R169("Flint striders",317,2,2,"armour","Boots",60,5),
    R170("Black striders",331,2,3,"armour","Boots",66,5),
    R171("Storm striders",345,2,4,"armour","Boots",72,5),
    R172("Iron striders",359,2,2,"armour","Boots",42,5),
    R173("Ash striders",373,2,3,"armour","Boots",48,5),
    R174("Coral tonic",65,0,2,"attack","Consumable",-1,-1),
    R175("Iris tonic",71,1,2,"skill power","Consumable",-1,-1),
    R176("Deep tonic",77,2,2,"armour","Consumable",-1,-1),
    R177("Flint tonic",83,3,2,"aid","Consumable",-1,-1),
    R178("Black tonic",89,4,2,"monster damage","Consumable",-1,-1),
    R179("Storm tonic",95,5,2,"sight","Consumable",-1,-1);

    val part get()=when { ordinal<6 -> null; ordinal<22 -> entries[family]; else -> entries.getOrNull(recipe) }
    val category get()=if (group.isNotEmpty()) group else if (ordinal<6) "Basic" else
        listOf("Physical","Magic","Defence","Aid","Jungle","Vision")[family]
    val icon get()=if (ordinal<22) ordinal else ordinal+18
    fun allowed(role:Int)=family!=4 || role==1
}

/** Clock values are ticks. Spell choices are independent of native skills. */
enum class Spell(val title:String,val cooldown:Int,val info:String,val fx:Effect) {
    SUBJUGATE("Subjugate",32,"Secure a neutral within 2 tiles. Clears advance its damage at 2 and 5.",Effect.SURGE),
    BLINK("Blink",44,"Escape up to 3 tiles toward base, including over terrain.",Effect.DASH),
    SURGE("Surge",48,"Sprint through units for 2s.",Effect.DASH),
    RESTORE("Restore",64,"Heal yourself and a wounded ally within 5 tiles.",Effect.HEAL),
    AEGIS("Aegis",60,"Absorb a burst for 3s.",Effect.SHIELD),
    PURIFY("Purify",48,"Break a bind or freeze. Resist control for 2s.",Effect.ICE),
    EXECUTE("Execute",52,"Finish a wounded enemy within 3 tiles. Scales with missing HP.",Effect.SLASH),
    SUPPRESS("Suppress",52,"Slow an enemy within 4 tiles and weaken attacks for 3s.",Effect.ROOT),
    WARP("Warp",96,"Channel 1s from base to a friendly lane wave. Damage interrupts.",Effect.ARC),
    OVERDRIVE("Overdrive",56,"Accelerate and empower basic attacks for 4s.",Effect.FLAME),
    PETRIFY("Petrify",56,"Bind nearby enemies for 0.75s.",Effect.NOVA),
    STASIS("Stasis",76,"Become invulnerable and unable to act for 1s.",Effect.SHIELD),
    REVEAL("Reveal",52,"Scout a 5-tile area for 4s, including through cover.",Effect.DRONE),
    FORTIFY("Fortify",60,"Halve incoming damage on a nearby threatened turret for 4s.",Effect.SHIELD),
    DISPEL("Dispel",56,"Strip an enemy shield, haste and temporary jungle buffs within 5 tiles.",Effect.ARC),
    REPLENISH("Replenish",52,"Recover 65 mana when below 40.",Effect.HEAL);

    fun eligible(role:Int,slot:Int) = (this==SUBJUGATE)==(role==1 && slot==0)
    companion object {
        private val picks=listOf(
            listOf(AEGIS,FORTIFY,EXECUTE,WARP,STASIS),
            listOf(SUBJUGATE,BLINK,EXECUTE,SURGE,PURIFY),
            listOf(REPLENISH,BLINK,STASIS,DISPEL,OVERDRIVE),
            listOf(OVERDRIVE,BLINK,PURIFY,RESTORE,EXECUTE),
            listOf(RESTORE,SUPPRESS,REPLENISH,FORTIFY,DISPEL),
            listOf(REVEAL,PETRIFY,SURGE,AEGIS,SUPPRESS)
        )
        fun select(role:Int,orders:Orders,style:Int): List<Spell> {
            val pool=picks[role]
            val start=(style+orders.plan.ordinal)%pool.size
            val first=orders.spells.getOrNull(role*2)?.let { entries.getOrNull(it) }
            val second=orders.spells.getOrNull(role*2+1)?.let { entries.getOrNull(it) }
            fun pick(slot:Int,avoid:Spell?):Spell {
                for (k in pool.indices) {
                    val s=pool[(start+k+slot)%pool.size]
                    if (s!=avoid && s.eligible(role,slot)) return s
                }
                error("No legal Spell")
            }
            val left=first ?: pick(0,second)
            return listOf(left,second ?: pick(1,left))
        }
    }
}

data class TideBuild(val items:List<Relic>,val gold:Int,val spells:List<Spell>,val ready:List<Int>,
                     val casts:List<Int>,val stage:Int,val clears:Int,val history:List<String>,val cs:Int=-1,val page:List<Sigil> = emptyList(),val tonic:String="")

internal class TideKit(private val role:Int,orders:Orders,private val style:Int,private val record:Boolean,private val hero:Int=-1) {
    private val plan=orders.plan
    val spells=Spell.select(role,orders,style)
    val ready=IntArray(2)
    val casts=IntArray(2)
    private var history=emptyList<String>()
    var gold=110
    var clears=0
    val stage get()=when { clears>=5 -> 3; clears>=2 -> 2; else -> 1 }
    var items=emptyList<Relic>()
        private set
    val page=if (hero<0) emptyList() else Sigil.page(role,hero,orders)
    val stats=IntArray(7)
    var tempo=0
        private set
    var boots=false
        private set
    private var tonic:Relic?=null
    private var expiry=0
    private var mask=-1
    fun refresh(now:Int,low:Boolean,level:Int) {
        if (hero<0 && tonic==null) return
        if (tonic!=null && now>=expiry) { tonic=null; mask=-1 }
        val state=(if (low) 1 else 0)+(if (level>=5) 2 else 0)
        if (state==mask) return
        mask=state
        rebuild()
    }
    private fun rebuild() {
        stats.fill(0)
        boots=false
        tempo=0
        for (r in items) {
            if (r.group=="Boots") boots=true
            if (r.group=="Tempo") tempo++
            stats[r.family]+=r.power
            if (r.secondary>=0 && r.secondary!=r.family) stats[r.secondary]++
        }
        for (s in page) if (s.rank!=1 && s.rank!=2 || s.rank==1 && mask and 1!=0 || s.rank==2 && mask and 2!=0)
            stats[s.stat]+=s.power
        tonic?.let { stats[it.family]+=it.power }
    }
    var sprint=0
    var overdrive=0
    var stasis=0
    var resist=0
    var slow=0
    var blinkWard=0
    var wardUntil=0
    var channel=0
    var channelHp=0
    var warpLane=0
    var strikes=0
    var lastKills=0
    private var next:Relic?=null
    fun has(item:Relic)=item in items
    fun view(now:Int,cs:Int=-1)=TideBuild(items,gold,spells,ready.map { maxOf(0,it-now) },casts.toList(),stage,clears,history,cs,page,tonic?.title.orEmpty())

    private fun update(list:List<Relic>,entry:String,now:Int) {
        items=list
        rebuild()
        if (record) history=history+("${now/4}s"+" · "+entry)
    }
    fun sell(item:Relic,now:Int):Boolean {
        if (!has(item)) return false
        gold+=item.cost*3/5
        update(items-item,"Sold "+item.title,now)
        return true
    }
    fun buy(item:Relic,now:Int):Boolean {
        if (!item.allowed(role) || has(item)) return false
        if (item.group=="Consumable") {
            if (gold<item.cost || tonic!=null) return false
            gold-=item.cost
            tonic=item
            expiry=now+36
            update(items,item.title,now)
            return true
        }
        if (item.group=="Boots" && items.any { it.group=="Boots" }) return false
        val part=item.part
        if (part!=null && !has(part) || part==null && items.size==6) return false
        val due=item.cost-(part?.cost ?: 0)
        if (gold<due) return false
        gold-=due
        update(if (part==null) items+item else items.map { if (it==part) item else it },item.title,now)
        return true
    }
    // Decide on a recipe only when opening a slot. Never pay twice for an upgrade.
    fun shop(now:Int,behind:Boolean,magicThreat:Boolean) {
        if (hero>=0 && now>=120 && tonic==null && gold>=150 && (behind || items.size==6))
            buy(Relic.entries[174+(role+style+now/36)%6],now)
        if (next==null) {
            if (items.size==6) {
                if (behind && magicThreat && !has(Relic.VEIL) && gold>=Relic.VEIL.cost) {
                    val replace=items.firstOrNull { it.family!=2 && it.family!=4 } ?: return
                    sell(replace,now)
                    next=Relic.VEIL
                } else return
            }
            if (next==null) {
                var high=Int.MIN_VALUE
                for (r in Relic.entries) {
                    if (hero<0 && r.ordinal>=22) break
                    if (r.group=="Boots" && boots || r.group=="Intermediate") continue
                    if (r.part==null || has(r) || !r.allowed(role)) continue
                    val value=when (r.family) {
                        0 -> if (role==3) 58 else if (role in 0..1) 35 else 10
                        1 -> if (role==2) 58 else 22
                        2 -> (if (role==0 || role==5) 37 else 16)+(if (behind) 24 else 0)
                        3 -> if (role==4) 62 else if (role==5 || r==Relic.TIDE) 25 else 0
                        4 -> if (items.none { it.family==4 }) 70 else 5
                        else -> if (role==5) 55 else 12
                    } + (if (magicThreat && r==Relic.VEIL) 18 else 0) +
                        (if (plan==Plan.RUSH && r.family==0 || plan==Plan.CONTROL && r.family==5) 12 else 0) +
                        ((style*17+r.ordinal*13+items.size*5)%19) - stats[r.family]*3
                    val fit=if (hero<0) value else value+Math.floorMod(hero*31+r.ordinal*37+style,23)+
                        (if (r.family==Cast.heroes[hero].preference) 24 else 0)+
                        (if (r.group=="Boots" && items.size==2) 32 else 0)+
                        (if (r.group=="Tempo" && role==3) 7 else 0)+(if (r.group=="Boots" && role==5) 13 else 0)
                    if (fit>high) { high=fit; next=r }
                }
            }
        }
        val target=next ?: return
        val base=requireNotNull(target.part)
        if (!has(base)) {
            base.part?.let { if (!has(it)) buy(it,now) }
            buy(base,now)
        }
        if (buy(target,now)) next=null
    }
}
