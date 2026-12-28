package dev.uem.v3

data class Turn(val after: Career, val results: List<Score>)

object Calendar {
    private val pairs = arrayOf(intArrayOf(0, 3, 1, 2), intArrayOf(2, 0, 3, 1), intArrayOf(0, 1, 2, 3))
    private val default = Plan.entries.map { Orders(it) }

    fun table(w: Universe, c: Career, sport: Sport, club: Int = c.mine) =
        w.domestic(club).sortedWith(compareByDescending<Int> { c.tables[sport.ordinal][it] }
            .thenBy { Rng.hash32("${c.seed}|$sport|${c.year}|draw|$it") }.thenBy { it })

    // All 250 domestic champions qualify. Six seeded byes reduce 250 to 128 after the play-in.
    fun fixtures(c: Career, sport: Sport): List<Fixture> {
        if (c.week == 14) return emptyList()
        if (c.week < 6) {
            val p = pairs[c.week % 3]
            return List(500) { i ->
                val first = i / 2 * 4
                val slot = i % 2 * 2
                val reverse = c.week / 3
                Fixture(sport, c.year, c.week, first + p[slot + reverse], first + p[slot + 1 - reverse])
            }
        }
        val contenders = c.brackets[sport.ordinal]
        return contenders.drop(if (c.week == 6) 6 else 0).chunked(2).map { (a, b) ->
            Fixture(sport, c.year, c.week, a, b)
        }
    }

    fun advance(w: Universe, c: Career, progress: ((Int,Int)->Unit)? = null): Turn {
        require(w.seed == c.seed && w.start == c.start && c.week < 14)
        val results = ArrayList<Score>()
        val schedule = Sport.entries.map { fixtures(c, it) }
        val total = schedule.sumOf { it.size }
        val tables = c.tables.map { it.toMutableList() }
        val brackets = Sport.entries.map { game ->
            val k = game.ordinal
            fun select(id: Int): Orders {
                if (id == c.mine) return c.orders[k]
                val pick = Rng.derive(w.seed, "coach", id, game, c.year, c.week).int(0, 2)
                return default[pick]
            }
            val winners = schedule[k].map { f ->
                val score = Engine.play(w, f, select(f.home), select(f.away), false).score
                results.add(score)
                if (results.size==total || results.size%25==0) progress?.invoke(results.size,total)
                if (c.week < 6) tables[k][score.winner]++
                score.winner
            }
            when (c.week) {
                in 0..4 -> emptyList()
                5 -> {
                    val domestic = c.copy(tables = tables)
                    val champs = w.geo.countries.indices.map { table(w, domestic, game, it * 4).first() }.toMutableList()
                    Rng.derive(w.seed, game, c.year, "world-draw").shuffle(champs)
                }
                6 -> c.brackets[k].take(6) + winners
                else -> winners
            }
        }
        return Turn(c.copy(week = c.week + 1, tables = tables, brackets = brackets), results)
    }
}
