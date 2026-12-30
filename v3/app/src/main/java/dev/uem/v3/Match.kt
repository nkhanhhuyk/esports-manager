package dev.uem.v3

import kotlinx.serialization.Serializable
import kotlin.math.abs

/** Slot numbers 0–5 belong to the first team and 6–11 to the second. */
@Serializable
data class Fixture(val game: Sport, val year: Int, val week: Int, val home: Int, val away: Int, val practice:String="") {
    init { require(home != away) }
    fun contains(id: Int) = home == id || away == id
    fun club(side: Int) = if (side == 0) home else away
}

@Serializable
data class Score(val fixture: Fixture, val winner: Int, val left: Int, val right: Int,
                 val planA: Orders, val planB: Orders, val version: Int = 1)

enum class Action(val text: String) {
    KILL("Elimination"), SURGE("Captured a swell"), TOWER("Tower down"), INHIBITOR("Inhibitor down"), CORE("Heart shattered"),
    INSTALL("Relay installed"), CUT("Relay cut"), UPLOAD("Upload complete"), CLEAR("Squad wiped"), BLAST("Relay detonated"), HOLD("Site held")
}

data class Beat(val time: Int, val round: Int, val zone: Int, val action: Action, val actor: Int,
                val victim: Int = -1, val help: Int = -1, val left: Int, val right: Int)
data class Match(val score: Score, val beats: List<Beat>, val scenes: List<Scene> = emptyList())

object Engine {
    fun play(world: Universe, f: Fixture, first: Orders, second: Orders, record: Boolean): Match =
        if (f.game==Sport.TIDE) Sundertide(world,f,first,second,record).play()
        else Breachwire(world,f,first,second,record).play()

    internal fun legacy(world: Universe, f: Fixture, first: Orders, second: Orders, record: Boolean): Match {
        val rng = Rng.derive(world.seed, "match-v1", f.year, f.week, f.game, f.home, f.away)
        val people = world.lineup(f.home, f.game, first) + world.lineup(f.away, f.game, second)
        val plans = listOf(first.plan, second.plan)
        val log = if (record) ArrayList<Beat>() else null
        val score = IntArray(2)
        var clock = 0
        var round = 0
        var zone = 0
        fun event(act: Action, actor: Int, victim: Int = -1, help: Int = -1) {
            log?.add(Beat(clock, round, zone, act, actor, victim, help, score[0], score[1]))
        }
        fun win(a: Double, b: Double) = if (rng.chance((0.5 + (a - b) / 115.0).coerceIn(.12, .88))) 0 else 1

        fun tide(): Int {
            val towers = Array(2) { IntArray(3) }
            val swell = IntArray(2)
            val gold = IntArray(2)
            val laneRoles = intArrayOf(0, 2, 3)
            var wave = 0
            while (true) {
                wave++
                clock += rng.int(26, 47)
                val river = wave % 5 == 0
                val lane = rng.int(0, 2)
                zone = if (river) 3 else lane
                val main = if (river) 1 else laneRoles[lane]
                val flank = if (river) 5 else if (lane == 2) 4 else if (rng.chance(.5)) 1 else 5
                fun force(s: Int): Double {
                    val p = people[s * 6 + main]
                    val q = people[s * 6 + flank]
                    val stance = when (plans[s]) {
                        Plan.RUSH -> if (wave <= 12) 6 else -2
                        Plan.CONTROL -> if (river) 9 else -2
                        else -> 0
                    }
                    val escort = people[s * 6 + 4]
                    return .40 * p.precision + .25 * p.macro + .18 * q.teamwork + .10 * q.macro +
                        .07 * escort.teamwork + stance + (gold[s] / 900.0).coerceAtMost(9.0)
                }
                val side = win(force(0), force(1))
                val lead = side * 6 + main
                val assist = side * 6 + flank
                val actor = if (rng.chance(.72)) lead else assist
                gold[side] += 155
                if (rng.chance(if (river) .84 else .58)) {
                    val victim = (1 - side) * 6 + (if (rng.chance(.64)) main else flank)
                    score[side]++
                    event(Action.KILL, actor, victim, if (actor == lead) assist else lead)
                    gold[side] += 230
                }
                if (river) {
                    swell[side] = 3
                    event(Action.SURGE, side * 6 + 5)
                } else {
                    // A surge empowers the next three winning pushes. After wave 40 the tide
                    // exposes every defence. A victory still requires an actual lane breach.
                    val damage = (if (wave > 40) 4 else 1) + (if (swell[side] > 0) 1 else 0) +
                        (if (plans[side] == Plan.RUSH && wave <= 12) 1 else 0)
                    if (swell[side] > 0) swell[side]--
                    val before = towers[side][lane]
                    towers[side][lane] += damage
                    if (before / 5 < towers[side][lane] / 5 && before < 10) event(Action.TOWER, lead)
                    if (towers[side][lane] >= 14) {
                        event(Action.CORE, lead)
                        return side
                    }
                }
            }
        }

        fun wire(): Int {
            val wallet = intArrayOf(800, 800)
            while (true) {
                round++
                val attack = if (round <= 24) (round - 1) / 12 else round % 2
                zone = rng.int(0, 1)
                val living = Array(2) { s -> MutableList(6) { it + 6 * s } }
                val buy = IntArray(2) { s ->
                    if (round == 13) wallet[s] = 800
                    if (round > 24) wallet[s] = 4100
                    val spent = when {
                        wallet[s] >= 3600 -> 3600
                        wallet[s] >= 1700 && plans[s] != Plan.CONTROL -> 1700
                        else -> minOf(500, wallet[s])
                    }
                    wallet[s] -= spent
                    spent / 300
                }
                var planted = false
                var terminal = Action.CLEAR
                var duels = 0
                while (living.all { it.isNotEmpty() }) {
                    duels++
                    clock += rng.int(4, 10)
                    val fighters = IntArray(2) { s ->
                        val role = if (s == attack) 0 else 5
                        if (duels == 1 && rng.chance(.6)) s * 6 + role else rng.pick(living[s])
                    }
                    fun duel(s: Int): Double {
                        val p = people[fighters[s]]
                        val style = when (plans[s]) {
                            Plan.RUSH -> if (duels < 4) 7 else -3
                            Plan.CONTROL -> if (planted) 6 else -2
                            else -> 0
                        }
                        return .56 * p.precision + .25 * p.macro + .19 * p.teamwork + buy[s] +
                            style + (if (s == attack) 0 else 2) + living[s].size * .7
                    }
                    val s = win(duel(0), duel(1))
                    val victim = fighters[1 - s]
                    living[1 - s].remove(victim)
                    val help = living[s].firstOrNull { it != fighters[s] } ?: -1
                    event(Action.KILL, fighters[s], victim, help)
                    if (s == attack && !planted && duels >= 4 && living[1 - attack].isNotEmpty()) {
                        planted = true
                        event(Action.INSTALL, fighters[attack])
                    }
                    if (planted && duels >= 9 && living[attack].isNotEmpty()) break
                }
                val winner = when {
                    planted && living[attack].isEmpty() -> { terminal = Action.CUT; 1 - attack }
                    planted -> { terminal = Action.UPLOAD; attack }
                    living[0].isEmpty() -> 1
                    else -> 0
                }
                score[winner]++
                clock += 5
                event(terminal, living[winner].first())
                for (s in 0..1) wallet[s] = minOf(8500, wallet[s] + if (s == winner) 3200 else 2150)
                if (score[winner] >= 13 && (abs(score[0] - score[1]) >= 2 || round >= 35)) return winner
            }
        }

        val winner = if (f.game == Sport.TIDE) tide() else wire()
        return Match(Score(f, f.club(winner), score[0], score[1], first, second), log.orEmpty())
    }

    fun replay(world: Universe, score: Score): Match {
        val match = when (score.version) {
            1 -> legacy(world, score.fixture, score.planA, score.planB, true)
            2, 3 -> Battle(world, score.fixture, score.planA, score.planB, true, score.version).play()
            4 -> if (score.fixture.game==Sport.WIRE)
                Breachwire(world,score.fixture,score.planA,score.planB,true,4).play()
                else Sundertide(world,score.fixture,score.planA,score.planB,true,4).play()
            5 -> {
                require(score.fixture.game==Sport.WIRE)
                Breachwire(world,score.fixture,score.planA,score.planB,true,5).play()
            }
            6 -> {
                require(score.fixture.game==Sport.TIDE)
                Sundertide(world,score.fixture,score.planA,score.planB,true,6).play()
            }
            7 -> {
                require(score.fixture.game==Sport.WIRE)
                Breachwire(world,score.fixture,score.planA,score.planB,true,7).play()
            }
            8 -> {
                require(score.fixture.game==Sport.TIDE)
                Sundertide(world,score.fixture,score.planA,score.planB,true,8).play()
            }
            9,11,13,15,21,23,25,27,29,31,33 -> {
                require(score.fixture.game==Sport.TIDE)
                Sundertide(world,score.fixture,score.planA,score.planB,true,score.version).play()
            }
            10,12,14,16,18,20,22,24,26,28,32,34,36 -> {
                require(score.fixture.game==Sport.WIRE)
                Breachwire(world,score.fixture,score.planA,score.planB,true,score.version).play()
            }
            else -> error("Unsupported match revision ${score.version}")
        }
        check(match.score == score) { "This replay needs its original simulation version." }
        return match
    }
}
