package dev.uem.em.sim

import dev.uem.em.mgmt.Leadership
import dev.uem.em.model.Team
import dev.uem.em.model.World

object DotaCalls {
    val options=listOf(
        MatchCalls.Option("draft","Draft","Captain leads","Flex heroes"),
        MatchCalls.Option("build","Item plan","Damage","Counter damage","Durability"),
        MatchCalls.Option("buyback","Buyback","Keep gold","Spend on items"),
        MatchCalls.Option("pit","Roshan","Set up early","Smoke approach"),
        MatchCalls.Option("siege","High ground","Wait for Aegis","Push the lead")
    ) + (1..5).map { MatchCalls.Option("farm$it","Farm · position $it","Priority","Yield") }

    // When two heroes share a wave, divide the contested last hits by their calls.
    fun weight(call:String?) = when(call) { "Priority" -> 3f; "Yield" -> .5f; else -> 1f }
    fun reserve(call:String?,now:Int,ready:Boolean):Float =
        if (call=="Keep gold" && now>=1500 && ready) 601f+now else 0f
    fun draft(w:World,team:Team,lineup:List<Int>,choice:String?):Double {
        if (choice!="Captain leads") return 0.0
        val captain=Leadership.pick(w,team,lineup,true) ?: return 0.0
        return (Leadership.skill(captain,true)-45.0)/350.0
    }
    fun response(plan:String?,magic:Double,behind:Double):Double = when(plan) {
        "Counter damage" -> maxOf(behind,.45+kotlin.math.abs(.5-magic))
        "Durability" -> maxOf(behind,.95)
        "Damage" -> -.45
        else -> behind
    }
}
