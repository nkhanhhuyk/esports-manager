package dev.uem.em.comp

import dev.uem.em.core.Dates
import dev.uem.em.data.GameData
import dev.uem.em.model.Team

/** Three opening groups. Shared closing dates keep cross-border bid races unambiguous. */
object RegionalCalendar {
    fun offset(title:String,region:String):Int {
        val area=when(if(region in listOf("NA","KR","CN","EU","BR","SA","OCE")) region else GameData.regions[region]?.macro ?: region) {
            "EU","Europe","EMEA","CIS","CN" -> 1
            "NA","SA","Americas","BR","LATAM","OCE","Oceania" -> 2
            else -> 0
        }
        val game=when(title) {
            "mlbb","hok","valorant" -> 1
            "cs2","dota2","wildrift" -> 2
            else -> 0
        }
        return (area+game)%3
    }
    fun starts(team:Team,day:Int):Boolean {
        val shift=offset(team.titleId,team.region)
        return when(Dates.month(day)) {
            11 -> Dates.dom(day)>=23+shift
            5 -> Dates.dom(day)>=25+shift
            else -> true
        }
    }
    fun dates(title:String,region:String):String {
        val shift=offset(title,region)
        return "${23+shift} Nov – 12 Jan · ${25+shift} May – 20 Jun"
    }
}
