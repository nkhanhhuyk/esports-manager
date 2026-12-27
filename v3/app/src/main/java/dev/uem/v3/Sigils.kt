package dev.uem.v3

/** A primary cornerstone, two minors and one off-path minor. Effects are
 * evaluated once at the start of a match and on hitting an active threshold. */
data class Sigil(val id:Int,val name:String) {
    val path get()=id/10
    val rank get()=id%10
    val keystone get()=rank<3
    val trigger get()=if (keystone) listOf("Always","Below half HP","Level 5+")[rank] else "Always"
    val stat get()=if (keystone) paths[path] else (rank-3+path)%7
    val power get()=if (keystone) (if (rank==0) 2 else 3) else 1
    val text get()="${schools[path]} · $trigger · +$power ${stats[stat]}"
    companion object {
        val schools=listOf("Ferocity","Precision","Arcana","Resolve","Instinct","Harmony")
        private val paths=intArrayOf(0,6,1,2,4,3)
        private val stats=listOf("attack","spell power","armour","aid","jungle damage","sight","siege")
        val all=listOf(
            "Bloodwake Laststand Pyre Talon Soot Shell Bark Prowl Beacon Shatter",
            "Deadeye Crosswind Zenith Farshot Rivet Bolt Reach Lantern Fuse String",
            "Starlight Eclipse Cascade Orb Glass Quasar Comet Frost Flare Ember",
            "Granite Lifeline Citadel Ivy Flint Slate Graniteheart Hedge Rampart Iron",
            "Hunter Flight Apex Tracks Moonrise Fangs Scale Torrent Bounty Sunrise",
            "Chorus Shelter Symphony Echo Lyre Refrain Coda Verse Unison Chime"
        ).flatMap { it.split(' ') }.mapIndexed(::Sigil)
        fun page(role:Int,hero:Int,order:Orders):List<Sigil> {
            val style=hero+order.plan.ordinal*3+role
            val primary=order.sigil.takeIf { it in 0..5 } ?: when {
                order.plan==Plan.CONTROL && role==5 -> 5
                order.plan==Plan.RUSH && role==0 -> 0
                else -> intArrayOf(3,4,2,1,5,0)[role]
            }
            val secondary=(primary+1+style%5)%6
            return listOf(all[10*primary+(hero/6+order.plan.ordinal)%3],all[10*primary+3+style%7],
                all[10*primary+3+(style+3)%7],all[10*secondary+3+(style+1)%7])
        }
    }
}
