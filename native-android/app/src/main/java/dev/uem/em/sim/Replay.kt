package dev.uem.em.sim

import dev.uem.em.model.Replay
import dev.uem.em.titles.TitleDef

/**
 * The authoritative event stream of one game. The engines write every event that changes the game
 * (kills with assists and respawn times, fights, structures, objectives, buybacks; rounds with
 * buys, kills with location and assister, plants, defuses) plus state snapshots, while they
 * simulate. Recording never draws random numbers, so a recorded game is identical to an
 * unrecorded one; the 2D view and the box score both read the same game.
 */
class Recorder {
    val events = ArrayList<Ev>()
    val snapT = ArrayList<Int>()
    val snap = ArrayList<Int>()
    var pids: IntArray = IntArray(0)
    /** Snapshot values per player (MOBA v2: gold, cs, level, deadUntil, item gold/100, ultimate cooldown). */
    var per = ReplayCodec.PER_PLAYER
    /** Position samples (MOBA v2): every `step` seconds, `posN` ints (heroes then lane waves). */
    var step = 0
    var posN = 0
    val pos = ArrayList<Int>()
    /** Shooters: the game second of each position sample (rounds are separate). */
    val posT = ArrayList<Int>()

    fun add(e: Ev) { events.add(e) }

    fun snapshot(t: Int, values: IntArray) {
        snapT.add(t)
        for (v in values) snap.add(v)
    }

    /** The state at the end of a game: replaces a snapshot already taken in the same second (gold paid after it). */
    fun finalSnapshot(t: Int, values: IntArray) {
        if (snapT.lastOrNull() == t && snap.size >= values.size) {
            snapT.removeAt(snapT.size - 1)
            repeat(values.size) { snap.removeAt(snap.size - 1) }
        }
        snapshot(t, values)
    }
}

object ReplayCodec {
    /** v1: events + snapshots; v2 (MOBA): + positions, casts, structure HP, wards, waves. */
    const val VERSION = 2

    /** Event kinds (index = code). */
    val KINDS = listOf("kill", "fight", "tower", "base", "core", "obj", "end", "round", "plant", "defuse", "roundEnd", "buyback",
        "cast", "shp", "ward", "unward", "spawn", "recall", "item", "aegis", "steal", "duel", "util", "move", "timeout", "comms", "soul", "spell", "camp")
    private val KIND_CODE = KINDS.withIndex().associate { it.value to it.index }

    /** Shooter buy types (index = code). */
    val BUYS = listOf("pistol", "full", "force", "eco")

    /** Kill location codes for shooters (event m): approach / entry, on the site, after the plant. */
    const val LOC_APPROACH = 0
    const val LOC_SITE = 1
    const val LOC_POSTPLANT = 2

    fun encode(rec: Recorder): Replay {
        val ev = IntArray(rec.events.size * 9)
        rec.events.forEachIndexed { i, e ->
            val o = i * 9
            ev[o] = e.t; ev[o + 1] = KIND_CODE[e.kind] ?: -1; ev[o + 2] = e.team; ev[o + 3] = e.a; ev[o + 4] = e.b; ev[o + 5] = e.x; ev[o + 6] = e.m; ev[o + 7] = e.n
        }
        return Replay(if (rec.step > 0) VERSION else 1, ev, rec.pids, rec.snapT.toIntArray(), rec.snap.toIntArray(), rec.per, rec.step, rec.posN, rec.pos.toIntArray(), rec.posT.toIntArray())
    }

    /** Events with names restored (objective names, buy types). */
    fun events(r: Replay, t: TitleDef, w: dev.uem.em.model.World? = null): List<Ev> {
        val n = r.ev.size / 9
        val kinds = if (t.isMoba) dev.uem.em.titles.Neutrals.of(w, t.id) else emptyList()
        return List(n) { i ->
            val o = i * 9
            val kind = KINDS.getOrElse(r.ev[o + 1]) { "?" }
            val text = when (kind) {
                // The kind spawned / slain (an elemental drake's element) when the replay recorded one.
                "obj", "spawn" -> kinds.getOrNull(r.ev[o + 6] - 1)?.name ?: t.moba?.objectives?.getOrNull(r.ev[o + 5])?.name ?: ""
                "steal" -> t.moba?.objectives?.getOrNull(r.ev[o + 5])?.name ?: ""
                "soul" -> kinds.getOrNull(r.ev[o + 6] - 1)?.soulName ?: "Dragon Soul"
                // A spell cast (x: the spell's code), an item bought (m: the item's code).
                "spell" -> dev.uem.em.titles.Spells.all(w, t.id).getOrNull(r.ev[o + 5] - 1)?.id ?: ""
                "item" -> if (r.ev[o + 6] > 0) dev.uem.em.titles.Items.of(w, t.id).getOrNull(r.ev[o + 6] - 1)?.id ?: "" else ""
                "round" -> BUYS.getOrElse(r.ev[o + 6] / 4) { "" } + "|" + BUYS.getOrElse(r.ev[o + 6] % 4) { "" }
                else -> ""
            }
            Ev(r.ev[o], kind, r.ev[o + 2], r.ev[o + 3], r.ev[o + 4], r.ev[o + 5], text, r.ev[o + 6], r.ev[o + 7])
        }
    }

    /** Values per player per snapshot. */
    const val PER_PLAYER = 4

    /** Snapshot index at or before time t (MOBA: seconds; shooters: round). */
    fun snapAt(r: Replay, t: Int): Int {
        var lo = -1
        for (i in r.snapT.indices) if (r.snapT[i] <= t) lo = i else break
        return lo
    }

    fun value(r: Replay, snapIdx: Int, pid: Int, field: Int): Int {
        if (snapIdx < 0) return 0
        val pi = r.pids.indexOf(pid)
        if (pi < 0 || field >= r.per) return 0
        return r.snap.getOrElse((snapIdx * r.pids.size + pi) * r.per + field) { 0 }
    }
}

/** Position samples of a v2 replay. */
object ReplayPos {
    fun samples(r: Replay) = if (r.posN <= 0) 0 else r.pos.size / r.posN
    /** Packed unit value of player index `pi` at sample `s`. */
    fun unit(r: Replay, s: Int, pi: Int) = r.pos.getOrElse(s * r.posN + pi) { 0 }
    /** Packed wave value: lane 0..2, side 0..1. */
    fun wave(r: Replay, s: Int, lane: Int, side: Int) = r.pos.getOrElse(s * r.posN + r.pids.size + lane * 2 + side) { 0 }
}
