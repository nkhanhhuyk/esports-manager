package dev.uem.em.sim

object SiteCalls {
    private val shared=listOf(
        MatchCalls.Option("attack","Attack","Execute","Split","Default"),
        MatchCalls.Option("site","Preferred site","A","B","C"),
        MatchCalls.Option("defence","Defence","Stack A","Stack B","Play retake"),
        MatchCalls.Option("eco","Purchases","Save together","Force together")
    )
    val counterStrike=shared+listOf(
        MatchCalls.Option("veto","Map veto","Target opponents","Protect weak links","Back specialists"),
        MatchCalls.Option("midround","Mid-round","Early hit","Late hit","Rotate on losses"),
        MatchCalls.Option("awp","AWP allocation","Entry","AWPer","Rifler","Support","Lurker","No AWP"),
        MatchCalls.Option("weapon","Force buys","Rifles","SMGs")
    )
    val valorant=shared+MatchCalls.Option("ult","Ultimates","One per round","Full buys only")
    fun site(choice:String?,size:Int,auto:Int):Int =
        listOf("A","B","C").indexOf(choice).takeIf { it in 0 until size } ?: auto
    fun buy(choice:String?,normal:Pair<Double,String>,avg:Double,full:Double):Pair<Double,String> {
        if (normal.second!="force" && normal.second!="eco") return normal
        return when(choice) {
            "Save together" -> .58 to "eco"
            "Force together" -> if (avg>=full*.45) .84 to "force" else normal
            else -> normal
        }
    }
    fun ultimate(policy:String?,buy:String,used:Boolean) = when(policy) {
        "One per round" -> !used
        "Full buys only" -> buy=="full"
        else -> true
    }
}
