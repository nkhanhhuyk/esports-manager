package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.model.Blob
import dev.uem.em.model.SquadPick
import dev.uem.em.persist.SaveStore
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.protobuf.ProtoBuf
import org.junit.Assume
import org.junit.Test
import java.io.File

/**
 * Opt-in (`UEM_SQUADSIZE=<save dir>`): how many national squad selections a career records a year, what they hold and
 * how much memory they take, kept as they are or packed per game and year (to keep every season's selections without
 * the heap growing much).
 */
@OptIn(ExperimentalSerializationApi::class)
class SquadSizeProbeTest {
    private fun live(): Long { repeat(3) { System.gc(); Thread.sleep(200) }; val r = Runtime.getRuntime(); return r.totalMemory() - r.freeMemory() }

    @Test fun squads() {
        val dir = System.getenv("UEM_SQUADSIZE"); Assume.assumeTrue(dir != null)
        TestData.init()
        val store = SaveStore(File(dir!!)); dev.uem.em.game.BoxStore.clear(); dev.uem.em.game.BoxStore.store = store.pages()
        val w = store.load("slot1")
        val sb = StringBuilder("world ${Dates.format(w.day)}: ${w.squads.size} squads recorded (kept: the last 730 days)\n")
        for ((y, l) in w.squads.groupBy { Dates.year(it.day) }.toSortedMap()) sb.appendLine("  $y: ${l.size} squads, ${l.sumOf { it.players.size }} call-ups; by game ${l.groupingBy { it.titleId }.eachCount()}")
        val noteChars = w.squads.sumOf { sp -> sp.notes.sumOf { it.length } + sp.coachNotes.sumOf { it.length } }
        val ints = w.squads.sumOf { it.players.size + it.coaches.size + it.newIn.size + it.dropped.size + it.snubs.size }
        sb.appendLine("note characters $noteChars (${noteChars / maxOf(1, w.squads.size)} a squad), ids $ints")
        val nat = w.teams.filter { it.nationalOf.isNotEmpty() && !it.nationalOf.startsWith("*") }
        sb.appendLine("national teams ${nat.size}; their event entries ${nat.sumOf { t -> t.history.count { it.compId >= 0 } }} over ${w.season - w.firstSeason + 1} seasons")
        for ((s, n) in nat.flatMap { t -> t.history.filter { it.compId >= 0 }.map { it.season } }.groupingBy { it }.eachCount().toSortedMap()) sb.append("$s:$n ")
        sb.appendLine()
        // The memory they take: drop them and measure again.
        val before = live()
        val kept = ArrayList(w.squads); w.squads.clear()
        val after = live()
        sb.appendLine("memory of the recorded squads: %.2f MB (%.0f bytes a squad)".format((before - after) / 1048576.0, (before - after).toDouble() / maxOf(1, kept.size)))
        // Packed per game and year, as an archive would keep them.
        val ser = ListSerializer(SquadPick.serializer())
        val t0 = System.nanoTime()
        val packs = kept.groupBy { it.titleId to Dates.year(it.day) }.mapValues { (_, l) -> Blob.compress(ProtoBuf.encodeToByteArray(ser, l)) }
        val t1 = System.nanoTime()
        val withPacked = live()
        sb.appendLine("packed per game and year: ${packs.size} packs, %d bytes in all (%.0f a squad), %.2f MB measured; packing took %d ms".format(
            packs.values.sumOf { it.size }, packs.values.sumOf { it.size }.toDouble() / maxOf(1, kept.size), (withPacked - after) / 1048576.0, (t1 - t0) / 1_000_000))
        val t2 = System.nanoTime()
        val back = packs.values.flatMap { ProtoBuf.decodeFromByteArray(ser, Blob.decompress(it)) }
        val t3 = System.nanoTime()
        sb.appendLine("unpacking all took %d ms (%.1f ms a pack); %d squads back".format((t3 - t2) / 1_000_000, (t3 - t2) / 1e6 / maxOf(1, packs.size), back.size))
        println(sb); File("build/squad-size.txt").writeText(sb.toString())
        w.squads.addAll(kept)
    }
}
