package dev.uem.v3

/** Final unblocked contact of a burst. Null on misses and on old recordings. */
enum class ContactZone { HEAD, CHEST, STOMACH, ARM, LEG }

/** Breachwire 34. See docs/V3/MATCH_BENCHMARKS.md for the professional
 * hit and kill distributions. The simulation never consults a kill quota. */
internal object Gunplay {
    // Use the team bank before shopping. Save for rifles after a loss, with
    // an occasional close hold or entry force-buy. Keep scopes for specialists.
    fun purchase(role:Int, funds:Int, plan:Plan, attack:Boolean, venue:District, skill:Int, round:Int):Gun {
        val preference=(round*17+role*13+venue.ordinal*19+skill*7)%100
        if(funds<Gun.GALE.price) return Gun.FLICK
        if(funds>=Pattern.ASSAULT.cost) {
            if(role==2 && funds>=Pattern.SNIPER.cost &&
                (venue.exits<=2 || preference<if(plan==Plan.RUSH) 40 else 77)) return Gun.SURVEY
            if(role==0 && plan==Plan.RUSH && preference<10) return Gun.GALE
            return Gun.TRESTLE
        }
        if(!attack && role==5 && funds>=Gun.KNELL.price && preference<19) return Gun.KNELL
        val force=when(plan) { Plan.RUSH->48; Plan.BALANCED->33; Plan.CONTROL->19 }
        return if(role==0 || preference<force) Gun.GALE else Gun.FLICK
    }

    fun zone(type:Pattern, base:Double, roll:Double):ContactZone {
        // Starting from Placement's skill, movement and recoil result, allow
        // high-calibre scopes to aim for centre mass. A single draw assigns
        // each landed projectile to one hit group, including each pellet.
        val chance=when(type) {
            Pattern.SNIPER, Pattern.DMR -> base*.25
            Pattern.ASSAULT, Pattern.BATTLE -> base*.66
            Pattern.LMG -> base*1.40
            Pattern.PISTOL -> base*1.06
            Pattern.SMG, Pattern.AUTO_PISTOL -> base*2.18
            Pattern.SHOTGUN -> base*3.4
        }.coerceIn(.01,.68)
        val body=(roll-chance)/(1-chance)
        return when {
            roll<chance -> ContactZone.HEAD
            body<.565 -> ContactZone.CHEST
            body<.785 -> ContactZone.STOMACH
            body<.925 -> ContactZone.ARM
            else -> ContactZone.LEG
        }
    }

    fun damage(type:Pattern,zone:ContactZone,base:Int,close:Boolean):Int {
        if(zone==ContactZone.HEAD) return when(type) {
            Pattern.SHOTGUN -> base*6
            Pattern.PISTOL -> base*6
            Pattern.SMG,Pattern.AUTO_PISTOL -> base*6
            else -> Placement.headDamage(type,base)
        }
        val impact=when {
            type==Pattern.SNIPER -> base+24
            type==Pattern.DMR -> base+9
            close -> base+base/2
            else -> base
        }
        return when(zone) {
            ContactZone.STOMACH -> impact*5/4
            ContactZone.ARM -> impact*9/10
            ContactZone.LEG -> impact*7/10
            else -> impact
        }
    }
}
