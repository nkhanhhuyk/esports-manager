package dev.uem.em.sim

/** Locked series instructions. Missing keys always leave that decision to the coach. */
object MatchCalls {
    class Option(val key:String,val label:String,vararg choices:String) {
        val choices=listOf("Coach")+choices
    }
    private val league=listOf(
        Option("draft","Draft focus","Signature picks"),
        Option("path","First clear","Fast gank","Full clear","Invade"),
        Option("lane","Lane priority","Top","Mid","Bot"),
        Option("split","Side lane","Top splits","Mid splits","Group"),
        Option("setup","Objectives","Set up early","Trade for towers")
    )
    fun options(title:String):List<Option> = when(title) {
        "lol" -> league
        "valorant" -> SiteCalls.valorant
        "cs2" -> SiteCalls.counterStrike
        "dota2" -> DotaCalls.options
        "wildrift","hok" -> listOf(
            Option("route","Early rotation","Mid roams","Support roams","Mid and support","Hold lanes"),
            Option("lane","Pressure route","Top","Mid","Bot"),
            Option("setup","Objective setup","Set up early","Trade for towers")
        ) + if (title=="wildrift") listOf(Option("curve","Composition","Short game","Late game")) else emptyList()
        "mlbb" -> listOf(
            Option("shape","Composition","Funnel jungle","Double support","Mage gold lane"),
            Option("path","Opening","Fast gank","Full clear","Invade")
        )
        else -> emptyList()
    }

    fun roam(calls:Map<String,String>,mid:Boolean,support:Boolean,auto:Boolean) = when(calls["route"]) {
        "Mid roams" -> mid
        "Support roams" -> support
        "Mid and support" -> mid || support
        "Hold lanes" -> false
        else -> auto
    }
    fun style(calls:Map<String,String>,default:String) = when(calls["curve"]) {
        "Short game" -> "early"
        "Late game" -> "scaling"
        else -> default
    }
    fun lane(calls:Map<String,String>,auto:Int) = when(calls["lane"]) {
        "Top" -> 0
        "Mid" -> 1
        "Bot" -> 2
        else -> auto
    }
    fun interval(calls:Map<String,String>,auto:Int) = when(calls["path"]) {
        "Fast gank" -> 3
        "Full clear" -> 12
        else -> auto
    }
    fun split(calls:Map<String,String>,lane:Int,slot:Int,profile:Double) = when(calls["split"]) {
        "Top splits" -> lane==0 && slot==0
        "Mid splits" -> lane==1
        "Group" -> false
        else -> lane==0 && slot==0 && profile>6
    }
    fun signature(pool:Map<String,Double>):String? =
        pool.maxByOrNull { it.value }?.takeIf { it.value>=85.0 }?.key
}
