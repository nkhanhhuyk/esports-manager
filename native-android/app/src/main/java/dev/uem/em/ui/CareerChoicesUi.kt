package dev.uem.em.ui

import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import dev.uem.em.core.Dates
import dev.uem.em.mgmt.CareerChoices
import dev.uem.em.mgmt.Roles
import dev.uem.em.model.*
import dev.uem.em.titles.Catalogue

@Composable
internal fun RoleTraining(vm: GameVm, w: World, p: Player) {
    @Suppress("UNUSED_EXPRESSION") vm.version
    if (!w.isUserTeam(p.teamId) || p.retired || p.loanFrom >= 0 || p.callUpFrom >= 0 || !Roles.can(w,"tactics")) return
    val t = Catalogue.get(p.titleId)
    val plan = p.path
    var choosing by rememberSaveable(p.id,p.teamId,p.mainRole) { mutableStateOf(false) }
    if (plan != null && plan.trainingTeam == p.teamId && plan.target.isNotEmpty()) {
        KV("Learning " + t.role(plan.target).name, "${plan.sessions}/${CareerChoices.WEEKS} weeks")
        if (p.injuryUntil > w.day || p.visaUntil > w.day) Instructions("Training resumes when available.")
        Pill("Cancel position change") { CareerChoices.stop(p); vm.edit() }
    } else if (!choosing) {
        Pill("Change position") { choosing = true }
    } else {
        val roles = t.lineup.filter { it != p.mainRole }
        var target by rememberSaveable(p.id,p.mainRole) { mutableStateOf(roles.first()) }
        Select("New position",roles.map { t.role(it).name },roles.indexOf(target)) { target=roles[it] }
        Instructions("Four training weeks. ${t.role(p.mainRole).name} becomes secondary. Your manual lineup stays as set.")
        if (w.teams[p.teamId].roster.none { it != p.id && p.mainRole in w.players[it].roles })
            Instructions("Nobody else on the roster covers their current position.")
        Pill("Start training") {
            if (CareerChoices.train(w,p,target)) { choosing=false; vm.edit() }
        }
        Pill("Cancel") { choosing=false }
    }
}

@Composable
internal fun PlayerChapters(w: World, p: Player) {
    val path = p.path ?: return
    path.gameChange?.let { move ->
        val old = Catalogue.get(move.from)
        val t = Catalogue.get(move.to.ifEmpty { p.titleId })
        Card("Changed games") {
            KV(Dates.format(move.day), "${old.short} → ${t.short}")
            KV("Positions", "${old.role(move.roles.first()).name} → ${t.role(move.role).name}")
            if (move.back > 0) KV(Dates.format(move.back), "back to ${old.short}")
            Note("They kept their individual skills and started a new competitive pool." + (if (move.back > 0) " Back in ${old.name} they picked up what they had known there." else ""))
        }
    }
    if (path.moves.isNotEmpty()) Card("Position history") {
        for (move in path.moves.asReversed()) {
            val game = Catalogue.get(w.teams.getOrNull(move.team)?.titleId ?: p.titleId)
            KV(Dates.format(move.day), "${game.role(move.old).name} → ${game.role(move.new).name}")
            TeamLink(w,move.team,color=Ui.accent)
        }
    }
    if (path.chapter.isNotEmpty()) Card("Career decisions") {
        if (path.breakSeason > 0) KV("Season away",path.breakSeason.toString())
        if (path.breakSeason > 0 && path.returnSeason == 0) KV("Returned",(path.breakSeason+1).toString())
        if (path.returnSeason > 0) KV("Planned return",path.returnSeason.toString())
        Instructions(path.chapter)
    }
}
