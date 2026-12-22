package dev.uem.em.mgmt

import dev.uem.em.model.*
import dev.uem.em.titles.Catalogue
import dev.uem.em.titles.RoleMeta

object PatchImpact {
    data class Change(val player: Int, val name: String, val delta: Double)
    data class Report(val patch: PatchRec, val opponent: Int?, val ours: List<Change>,
        val theirs: List<Change>, val shifts: List<String>, val older: Boolean)

    fun read(w: World, team: Team, back: Int): Report? {
        val t = Catalogue.get(team.titleId)
        val patches = w.patches.asReversed().asSequence().filter { it.titleId == t.id }.drop(back).take(2).toList()
        val patch = patches.firstOrNull() ?: return null
        val previous = patches.getOrNull(1)
        val before = if (previous == null) RoleMeta.current(null, t.id) else previous.roleMetas.split(',')
        val after = patch.roleMetas.split(',')
        val shifts = when {
            !t.isMoba -> emptyList()
            before.size != RoleMeta.GROUPS.size || after.size != RoleMeta.GROUPS.size ->
                listOf("Earlier role snapshot unavailable")
            else -> after.indices.filter { before[it] != after[it] }.map {
                RoleMeta.label(t.id, before[it]) + " → " + RoleMeta.label(t.id, after[it])
            }.ifEmpty { listOf("No role changes") }
        }
        val next = w.fixtures.asSequence().filter { !it.done && it.day >= w.day &&
            (it.a == team.id || it.b == team.id) }.minByOrNull { it.day }
        val opponent = next?.let { w.teams.getOrNull(if (it.a == team.id) it.b else it.a) }
        val guns = if (t.isMoba) emptyList() else Release.weaponsOf(w, t.id)
        fun affected(side: Team) = side.roster.flatMap { pid ->
            val p = w.players[pid]
            val best = p.profChar.keys.filter { it in t.charIndex }
                .sortedByDescending { p.profChar[it] }.take(5)
            val changes = best.mapNotNull { id ->
                patch.charDelta[id]?.takeIf { it != 0.0 }?.let { Change(pid, t.charIndex.getValue(id).name, it) }
            }
            val categories = p.profWeapon.keys.sortedByDescending { p.profWeapon[it] }.take(2)
            changes + guns.filter { it.category in categories }.mapNotNull { gun ->
                patch.charDelta["w:${gun.id}"]?.takeIf { it != 0.0 }?.let { Change(pid, gun.name, it) }
            }
        }
        return Report(patch, opponent?.id, affected(team), opponent?.let(::affected).orEmpty(), shifts, previous != null)
    }
}
