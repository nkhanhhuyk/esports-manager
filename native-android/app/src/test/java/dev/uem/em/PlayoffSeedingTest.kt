package dev.uem.em

import dev.uem.em.comp.Stages
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/**
 * Group stage → knockout (the owner, 22 Dec 2026): no first-round match between two teams of one group, group winners
 * never meet in the first round while there are runners-up to face, and a group's teams in different halves where the
 * draw allows. Seen before the fix at First Stand 2028: KC (A1) met FURIA (A2) and T1 (B1) met BLG (B2) in the semis.
 */
class PlayoffSeedingTest {
    /** The standard seed order the brackets use (1 v n, then the halves). */
    private fun seeding(size: Int): List<Int> {
        var order = listOf(1, 2)
        while (order.size < size) { val n = order.size * 2; order = order.flatMap { listOf(it, n + 1 - it) } }
        return order
    }

    private fun firstRound(seeds: List<Int>, slots: List<Int>): List<Pair<Int, Int>> =
        (0 until seeds.size / 2).mapNotNull { i -> slots.getOrNull(seeds[2 * i] - 1)?.let { a -> slots.getOrNull(seeds[2 * i + 1] - 1)?.let { b -> a to b } } }

    @Test fun firstStand2028() {
        // Placements after the groups: the winners by record (KC 3-0, T1 2-1), then the runners-up (BLG +2, FURIA +1).
        val kc = 1; val t1 = 2; val blg = 3; val fur = 4
        val group = mapOf(kc to 0, fur to 0, t1 to 1, blg to 1)
        val out = Stages.crossGroups(listOf(kc, t1, blg, fur), group, seeding(4))
        assertEquals(listOf(kc, t1, fur, blg), out)
        val semis = firstRound(seeding(4), out).map { setOf(it.first, it.second) }
        assertEquals(listOf(setOf(kc, blg), setOf(t1, fur)), semis)
    }

    @Test fun fourGroupsOfTwoAndTwoGroupsOfFour() {
        // Four groups, top two: winners keep seeds 1-4, each meets another group's runner-up, groups split across halves.
        val order8 = listOf(10, 20, 30, 40, 11, 21, 31, 41) // team id / 10 = group; first digit order = tier order
        val group8 = order8.associateWith { it / 10 }
        val seeds8 = seeding(8)
        val out = Stages.crossGroups(order8, group8, seeds8)
        assertEquals(order8.take(4), out.take(4))
        for ((a, b) in firstRound(seeds8, out)) {
            assertTrue("same group in round one: $a v $b", group8[a] != group8[b])
            assertTrue("winners meet in round one: $a v $b", !(a % 10 == 0 && b % 10 == 0))
        }
        val halfOf = HashMap<Int, Int>().also { m -> seeds8.forEachIndexed { i, s -> m[out[s - 1]] = if (i < 4) 0 else 1 } }
        for (g in 1..4) assertTrue("group $g in one half", halfOf[g * 10] != halfOf[g * 10 + 1])
        // Two groups, top four into an eight-team bracket (MSI-style play-in groups).
        val orderTwo = listOf(10, 20, 11, 21, 12, 22, 13, 23)
        val groupTwo = orderTwo.associateWith { it / 10 }
        val outTwo = Stages.crossGroups(orderTwo, groupTwo, seeds8)
        for ((a, b) in firstRound(seeds8, outTwo)) assertTrue("same group in round one: $a v $b", groupTwo[a] != groupTwo[b])
    }

    @Test fun neverWorseThanTheBestPossibleDraw() {
        // Random group sizes and tiers: the result has as few same-group first-round matches as any arrangement that
        // keeps the winners' seeds and every tier in its own seeds (checked by brute force on small brackets).
        val rnd = Random(22)
        repeat(300) {
            val groups = 2 + rnd.nextInt(3)
            val advance = 1 + rnd.nextInt(3)
            val order = ArrayList<Int>()
            for (tier in 0 until advance) order.addAll((0 until groups).shuffled(rnd).map { g -> g * 10 + tier })
            if (order.size < 3) return@repeat
            val size = Integer.highestOneBit(order.size - 1) shl 1
            val seeds = seeding(size)
            val group = order.associateWith { it / 10 }
            val out = Stages.crossGroups(order, group, seeds)
            assertEquals(order.sorted(), out.sorted())
            assertEquals(order.take(groups), out.take(groups))
            fun clashes(slots: List<Int>) = firstRound(seeds, slots).count { (a, b) -> group[a] == group[b] }
            var best = Int.MAX_VALUE
            fun tiers(i: Int, acc: List<Int>) {
                if (i == advance) { best = minOf(best, clashes(acc)); return }
                val tier = order.subList(i * groups, (i + 1) * groups)
                fun perms(rest: List<Int>, cur: List<Int>) { if (rest.isEmpty()) tiers(i + 1, acc + cur) else for (t in rest) perms(rest - t, cur + t) }
                if (i == 0) tiers(1, tier) else perms(tier, emptyList())
            }
            tiers(0, emptyList())
            assertEquals("groups=$groups advance=$advance order=$order out=$out", best, clashes(out))
        }
    }

    @Test fun bigKnockoutsAreDrawnQuickly() {
        // Found by FormatTimingTest: a format review that drew a big knockout from many groups sent the exhaustive
        // search into billions of arrangements (the game would freeze). Sixteen groups' top two and eight groups' top
        // four now take milliseconds, still with no first-round match inside a group and no two winners in one.
        for ((groups, advance) in listOf(16 to 2, 8 to 4, 12 to 2, 6 to 5, 32 to 2)) {
            val order = ArrayList<Int>()
            for (tier in 0 until advance) order.addAll((0 until groups).map { g -> g * 10 + tier })
            val size = Integer.highestOneBit(order.size - 1) shl 1
            val seeds = seeding(size)
            val group = order.associateWith { it / 10 }
            val t0 = System.nanoTime()
            val out = Stages.crossGroups(order, group, seeds)
            val ms = (System.nanoTime() - t0) / 1e6
            assertTrue("$groups groups × $advance took $ms ms", ms < 3_000)
            assertEquals(order.sorted(), out.sorted())
            assertEquals(order.take(groups), out.take(groups))
            val first = firstRound(seeds, out)
            assertTrue("$groups × $advance: same group in round one: ${first.filter { (a, b) -> group[a] == group[b] }}", first.none { (a, b) -> group[a] == group[b] })
            if (advance >= 2 && order.size * 2 > size) assertTrue("$groups × $advance: winners meet in round one", first.none { (a, b) -> a % 10 == 0 && b % 10 == 0 })
        }
    }
}
