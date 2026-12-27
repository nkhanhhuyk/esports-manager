package dev.uem.v3

/** Stable content keys. Prices are total prices, including the component consumed on upgrade. */
enum class Relic(val title:String, val cost:Int, val family:Int, val power:Int, val purpose:String) {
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
    BEACON("Dawn beacon",385,5,1,"Sight radius and faster roaming");

    val part get()=if (ordinal<6) null else entries[family]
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
                     val casts:List<Int>,val stage:Int,val clears:Int,val history:List<String>,val cs:Int=-1)

internal class TideKit(private val role:Int,orders:Orders,private val style:Int,private val record:Boolean) {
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
    val stats=IntArray(6)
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
    fun view(now:Int,cs:Int=-1)=TideBuild(items,gold,spells,ready.map { maxOf(0,it-now) },casts.toList(),stage,clears,history,cs)

    private fun update(list:List<Relic>,entry:String,now:Int) {
        items=list
        stats.fill(0)
        for (i in items) stats[i.family]+=i.power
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
                    if (value>high) { high=value; next=r }
                }
            }
        }
        val target=next ?: return
        val base=requireNotNull(target.part)
        if (!has(base)) buy(base,now)
        if (buy(target,now)) next=null
    }
}
