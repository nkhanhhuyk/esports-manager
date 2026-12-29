package dev.uem.em.mgmt

import dev.uem.em.model.*
import dev.uem.em.titles.Catalogue

/** One club's history. Read on the report worker, without creating players, clubs or reconstructed seasons. */
internal object AmateurAlumni {
    class Member(val pid: Int, val seed: Long, val birth: Int, val role: String, val country: String)
    class Pro(val player: Int, val years: List<Int>, val debut: Int, val club: Int, val games: Int)
    class Record(val years: Map<Int, List<Member>>, val alumni: List<Pro>)

    fun eligible(w: World, team: Team) = team.kind == Circuits.AMATEUR || team.kind == Circuits.COUNTRY ||
        Amateur.clubOf(w, team) != null

    /** The opening five and each replacement only count if this club actually played a round with them. */
    internal fun lineups(y: LeagueYear, ci: Int, take: (Int) -> Unit) {
        val index = y.clubs.indexOf(ci)
        if (index < 0) return
        var start = 0
        val div = y.sizes.indexOfFirst { n -> if (index < start + n) true else { start += n; false } }
        if (div < 0 || (y.comp >= 0 && div == y.compDiv)) return // use actual full-team appearances
        val count = y.sizes[div]
        if (count < 2) return
        val local = index - start
        var lineup = index
        var last = -1
        var change = 0
        for (round in 0 until minOf(y.rounds, Amateur.rounds(count))) {
            while (change < y.changes.size / 2 && y.changes[change * 2 + 1] <= round) {
                if (y.changes[change * 2] == index) lineup = y.clubs.size + change
                change++
            }
            if (last == lineup || Amateur.pairs(count, round).none { it.first == local || it.second == local }) continue
            take(lineup)
            last = lineup
        }
    }

    fun read(w: World, team: Team, played: Map<Int, Map<Int, Int>>): Record {
        val title = team.titleId
        val roles = Catalogue.get(title).lineup
        val rows = sortedMapOf<Int, LinkedHashMap<Long, Member>>(reverseOrder())
        val made = HashMap<Long, Int>()
        for (p in w.players) if (p.amSeed != 0L) made[p.amSeed] = p.id
        val pool = w.prospects.firstOrNull { it.titleId == title }
        if (pool != null) for (i in 0 until pool.size) if (pool.pid[i] >= 0) made[pool.seed[i]] = pool.pid[i]

        fun add(year: Int, pid: Int, seed: Long, birth: Int, role: String, country: String) {
            val id = if (pid in w.players.indices) pid else made[seed] ?: -1
            if (id < 0 && seed == 0L) return
            val key = if (id >= 0) -1L - id else seed
            rows.getOrPut(year) { LinkedHashMap() }.putIfAbsent(key, Member(id, seed, birth, role, country))
        }
        val origin = Amateur.clubOf(w, team)
        val scene = origin?.let { w.amScenes[it.first] }
        val club = origin?.let { w.amScenes[it.first].clubs[it.second] }
        val amateurYears = club?.seasons.orEmpty().associateBy { it.season }

        if (origin != null && scene != null && club != null) {
            val (si, ci) = origin
            fun squad(year: Int, q: YearSquad, index: Int) {
                for (r in roles.indices) {
                    val i = index * roles.size + r
                    if (!q.none(i)) add(year, q.pid[i] - 1, q.seed[i], q.birth[i], roles[r], scene.country)
                }
            }
            fun kept(year: Int, five: LongArray, offset: Int = 0) {
                for (r in roles.indices) {
                    val x = five.getOrNull(offset + r) ?: continue
                    if (x != 0L) add(year, if (x < 0) (-x - 1).toInt() else -1, if (x > 0) x else 0, 0, roles[r], scene.country)
                }
            }
            val years = amateurYears.keys + w.season
            for (year in years) {
                val season = amateurYears[year]
                if (season != null && season.wins + season.losses > 0) rows.getOrPut(year) { LinkedHashMap() }
                val league = if (year == w.season && scene.round == 0) null else Yearbooks.league(w, si, year)
                if (league != null && (year == w.season || AmateurBooks.own(scene, league,
                        BookKey(title, scene.country, year, season?.division ?: club.div)))) {
                    lineups(league, ci) { squad(year, league.people, it) }
                }
                for (f in Yearbooks.read(w, title, year)?.finals.orEmpty()) {
                    if ("$title|$year|${f.continent}" !in w.amFinals) continue
                    for (k in 0 until f.clubs.size / 2) {
                        if (f.clubs[2*k] != si || f.clubs[2*k+1] != ci) continue
                        if ((0 until f.series.size / 4).any { f.series[it*4+1] == k || f.series[it*4+2] == k }) squad(year, f.people, k)
                    }
                }
            }
            // Older careers sometimes kept only the winner's five.
            for (k in 0 until scene.past.size / 5) if (scene.past[k * 5 + 1] == ci) {
                kept(scene.past[k * 5], scene.winners, k * roles.size)
            }
            val side = -1 - ci
            for (cup in scene.cups) {
                val i = cup.seeds.indexOf(side)
                if (i < 0 || cup.comp >= 0 || OpenCups.matches(cup).none { it.played && (it.a == side || it.b == side) }) continue
                Yearbooks.cup(w, si, cup)?.let { squad(cup.season, it, i) }
                if (OpenCups.winner(cup) == side) kept(cup.season, cup.five)
            }
        }

        fun wasAmateur(year: Int): Boolean {
            if (year in amateurYears) return true
            // A whole scene can turn pro without folding its clubs. Its players may make their
            // professional debut for exactly the same team they played for the year before.
            if (team.history.any { it.season == year && it.leagueId >= 0 }) return false
            if (scene != null && scene.status == AmScene.PRO && year >= scene.since) return false
            if (year == w.season && team.leagueId >= 0 && team.kind.isEmpty()) return false
            return if (club == null) team.kind.isNotEmpty()
                else year >= club.founded && (club.folded == 0 || year <= club.folded)
        }
        for ((year, games) in played) if (wasAmateur(year)) for ((id, gp) in games) if (gp > 0) {
            add(year, id, 0L, 0, "", "")
        }
        val years = rows.mapValues { it.value.values.toList() }
        val careers = HashMap<Int, MutableList<Int>>()
        for ((year, members) in years) for (m in members) if (m.pid >= 0) careers.getOrPut(m.pid) { ArrayList() }.add(year)
        val graduates = careers.mapNotNull { (id, seasons) ->
            var first = Int.MAX_VALUE
            var firstClub = -1
            var games = 0
            w.players[id].stats.forEachHead { year, _, tid, gp ->
                val t = w.teams.getOrNull(tid) ?: return@forEachHead
                if (gp <= 0 || t.parentId >= 0 || t.nationalOf.isNotEmpty()) return@forEachHead
                if (tid == team.id && wasAmateur(year)) return@forEachHead
                // A promoted club can be professional now but was still amateur in the player's season.
                val old = Amateur.clubOf(w, t)?.let { (si, ci) -> w.amScenes[si].clubs[ci] }
                if (old != null && old.seasons.any { it.season == year }) return@forEachHead
                if (t.kind.isNotEmpty() && t.history.none { it.season == year && it.leagueId >= 0 }) return@forEachHead
                games += gp
                if (year < first) { first = year; firstClub = tid }
            }
            if (firstClub < 0 || first < seasons.last()) null else Pro(id, seasons.reversed(), first, firstClub, games)
        }.sortedWith(compareByDescending<Pro> { it.games }.thenBy { it.player })
        return Record(years, graduates)
    }
}
