package dev.uem.em.mgmt

import dev.uem.em.model.*
import dev.uem.em.sim.Subs
import dev.uem.em.titles.Catalogue
import kotlinx.serialization.Serializable

@Serializable
data class DraftBoard(
    val priority: String = "", val ban: String = "", val threat: String = "",
    val counter: String = "", val flex: String = "", val backup: String = "",
) {
    fun choices(enemy: Collection<String>): List<String> = buildList {
        if (threat in enemy) add(counter)
        add(priority)
        add(flex)
        add(backup)
    }.filter { it.isNotEmpty() }.distinct()
}

@Serializable
class Playbook(val slot: Int, val starters: List<Int>, val emphasis: String, val style: String,
    val map: String, val board: DraftBoard?, val calls: Map<String,String> = emptyMap())

object Playbooks {
    fun valid(w: World, team: Team, c: Competition?, ids: List<Int>): Boolean {
        val t = Catalogue.get(team.titleId)
        if (ids.size != t.teamSize || ids.distinct().size != ids.size) return false
        var imports = 0
        for ((slot,id) in ids.withIndex()) {
            val p = w.players.getOrNull(id) ?: return false
            if (id !in team.roster || !Subs.canPlay(w,c,team,p) || !Subs.plays(p,t.lineup[slot])) return false
            if (Imports.isImport(w,p,team)) imports++
        }
        val cap = Imports.lineupCap(w,team)
        return cap < 0 || imports <= cap
    }

    fun save(team: Team, slot: Int, plan: PrepPlan?): Boolean {
        if (slot !in 1..3 || plan?.locked == true) return false
        val ids = plan?.starters?.ifEmpty { team.lineup } ?: team.lineup
        if (ids.size != Catalogue.get(team.titleId).teamSize || ids.any { it !in team.roster }) return false
        val book = Playbook(slot, ids.toList(), plan?.emphasis ?: "balanced", plan?.style.orEmpty(),
            plan?.map.orEmpty(),plan?.board,plan?.calls.orEmpty())
        team.playbooks = team.playbooks.filterNot { it.slot == slot } + book
        return true
    }

    fun apply(w: World, f: Fixture, team: Team, book: Playbook): Boolean {
        if (f.done || team.id != f.a && team.id != f.b || !valid(w,team,w.comps[f.compId],book.starters)) return false
        val plan = Prep.edit(w,f.id,team.id) ?: return false
        plan.starters = book.starters
        plan.emphasis = book.emphasis
        plan.style = book.style
        plan.map = book.map.takeIf { id -> Catalogue.get(team.titleId).maps.any { it.id == id } }.orEmpty()
        if (plan.emphasis == "map" && plan.map.isEmpty()) plan.emphasis = "balanced"
        plan.board = book.board
        plan.calls = book.calls
        plan.by = "playbook ${book.slot}"
        return true
    }

    fun lineup(w: World, f: Fixture, team: Team, regular: List<Int>): List<Int> {
        if (!w.isUserTeam(team.id)) return regular
        val ids = Prep.planFor(w,f.id,team.id)?.starters.orEmpty().ifEmpty {
            if (team.rotation.isEmpty()) return regular
            val slot = Rotation.matching(w,f,team)
            team.playbooks.firstOrNull { it.slot == slot }?.starters.orEmpty()
        }
        return if (ids.isNotEmpty() && valid(w,team,w.comps[f.compId],ids)) ids else regular
    }
}
