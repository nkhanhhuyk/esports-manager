package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.game.Advance
import dev.uem.em.game.BoxStore
import dev.uem.em.gen.WorldGen
import dev.uem.em.mgmt.Supporters
import dev.uem.em.sim.Lineups
import dev.uem.em.sim.Subs
import dev.uem.em.titles.Catalogue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/**
 * Probe (opt-in, UEM_ACADSTAND=<days>, UEM_ACADSTAND_TITLES=lol,mlbb...): why academy (second) teams play unsigned
 * stand-ins. Before each day's academy fixtures it settles the lineups as the day would (registration, then
 * stand-ins) and, for every stand-in, records why nobody of the academy's own roster took the seat: nobody plays the
 * position, everyone who does is unavailable (injury, visa), everyone available is unregistered for the competition,
 * or something else (import limit, eligibility). Writes build/acad-standins.txt.
 */
class AcademyStandInProbeTest {
    @Test
    fun probe() {
        val days = System.getenv("UEM_ACADSTAND")?.toIntOrNull()
        assumeTrue("set UEM_ACADSTAND=<days> to run", days != null)
        val titles = (System.getenv("UEM_ACADSTAND_TITLES") ?: "lol").split(',').map { it.trim() }.filter { it.isNotEmpty() }
        TestData.init(); BoxStore.clear()
        val w = WorldGen.create(TestData.source, System.getenv("UEM_ACADSTAND_SEED") ?: "acadstand", "AS", Dates.day(2026, 11, 21), titles = titles)
        w.simDetail = "fast"
        val causes = HashMap<String, Int>()
        val perTeam = HashMap<Int, Int>()
        val perPlayer = HashMap<String, Int>()
        var academyGames = 0
        var standIns = 0
        val out = StringBuilder()
        repeat(days!!) {
            // Advance.run moves to the next day first, then plays it.
            val ids = w.schedule[w.day + 1].orEmpty().filter { !w.fixtures[it].done }
            for (fid in ids) {
                val f = w.fixtures[fid]
                val c = w.comps[f.compId]
                for (tid in listOf(f.a, f.b)) {
                    val team = w.teams[tid]
                    if (team.parentId < 0 || w.isUserTeam(tid)) continue
                    academyGames++
                    val t = Catalogue.get(team.titleId)
                    val lineup = Supporters.lineupFor(w, c, team, Lineups.ensure(w, team).toList())
                    val (_, notes) = Subs.standIns(w, c, team, lineup, emptySet(), 0)
                    for (n in notes) {
                        if (!n.endsWith("|stand-in")) continue
                        standIns++
                        val parts = n.split('|')
                        val slot = parts[1].toInt()
                        val pin = parts[3].toInt()
                        val role = t.lineupRoles[slot]
                        val who = team.roster.map { w.players[it] }.filter { Subs.plays(it, role.id) }
                        val reg = c.registrations[team.id]
                        // Players the line-up needs at another position do not count.
                        val free = who.filter { lineup.indexOf(it.id).let { k -> k < 0 || k == slot } }
                        val ready = free.filter { Lineups.available(w, it) }
                        val long = Subs.longGap(w, c, team, role.id, lineup, slot)
                        val cause = when {
                            who.isEmpty() -> "nobody plays it"
                            free.isEmpty() -> "only players needed at another position"
                            ready.isEmpty() -> "unavailable"
                            ready.none { Dates.ageAt(it.birth, w.day) >= t.minAge } -> "under age"
                            reg != null && ready.none { it.id in reg.players } -> "unregistered (amendments ${reg.amendments})"
                            ready.all { dev.uem.em.mgmt.Circuits.eligible(w, c, it) != null } -> "ineligible: " + dev.uem.em.mgmt.Circuits.eligible(w, c, ready.first())
                            ready.all { Subs.importsAllow(w, team, lineup, slot, it).not() } -> "import limit"
                            else -> "other"
                        } + if (long) " (for weeks)" else " (short)"
                        causes.merge(cause, 1, Int::plus)
                        perTeam.merge(tid, 1, Int::plus)
                        perPlayer.merge("${w.players[pin].handle} (${Dates.ageAt(w.players[pin].birth, w.day)}) for ${team.name}", 1, Int::plus)
                        fun desc(id: Int): String {
                            val q = w.players.getOrNull(id) ?: return "-"
                            val bits = ArrayList<String>()
                            bits.add(q.roles.joinToString("/"))
                            bits.add(Dates.ageAt(q.birth, w.day).toString())
                            if (!Lineups.available(w, q)) bits.add("out")
                            if (reg != null && id !in reg.players) bits.add("unreg")
                            return q.handle + "(" + bits.joinToString(",") + ")"
                        }
                        if (standIns <= 40 || cause.startsWith("other")) {
                            out.append(Dates.format(w.day) + " " + team.name + " " + role.id + ": " + w.players[pin].handle + ": " + cause + "; roster " + team.roster.size + "\n")
                            if (cause.startsWith("other")) {
                                out.append("   lineup " + lineup.withIndex().joinToString { (k, id) -> t.lineupRoles[k].id + "=" + desc(id) } + "\n")
                                out.append("   roster " + team.roster.joinToString { desc(it) } + " · team.lineup " + team.lineup.joinToString { desc(it) } + " manual " + team.manualLineup + "\n")
                            }
                        }
                    }
                }
            }
            Advance.run(w, 1)
        }
        val acads = w.teams.filter { it.parentId >= 0 && it.active }
        val acadFx = w.fixtures.filter { w.teams[it.a].parentId >= 0 || w.teams[it.b].parentId >= 0 }
        println("debug: day ${Dates.format(w.day)}, academies ${acads.size} (in a league ${acads.count { it.leagueId >= 0 }}, rosters ${acads.sumOf { it.roster.size }}), fixtures ${w.fixtures.size}, with academies ${acadFx.size} (done ${acadFx.count { it.done }}), comps " +
            acadFx.map { w.comps[it.compId].short }.distinct().take(8))
        val head = "academy appearances $academyGames · stand-ins $standIns (${"%.1f".format(100.0 * standIns / maxOf(1, academyGames * 5))}% of seats)\n" +
            "causes: " + causes.entries.sortedByDescending { it.value }.joinToString { "${it.key} ${it.value}" } + "\n" +
            "academies with stand-ins: ${perTeam.size}; most: " + perTeam.entries.sortedByDescending { it.value }.take(8).joinToString { "${w.teams[it.key].name} ${it.value}" } + "\n" +
            "players: " + perPlayer.entries.sortedByDescending { it.value }.take(10).joinToString { "${it.key} ${it.value}" } + "\n"
        println(head)
        File("build").mkdirs()
        File("build/acad-standins.txt").writeText(head + out)
    }
}
