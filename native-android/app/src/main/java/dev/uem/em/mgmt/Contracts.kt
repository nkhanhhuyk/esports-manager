package dev.uem.em.mgmt

import dev.uem.em.model.Attrs
import dev.uem.em.model.ContractRec
import dev.uem.em.model.Player
import dev.uem.em.model.World
import kotlin.math.roundToInt
import dev.uem.em.model.firstSeason

/** Every contract a player signs (and every departure), kept on the player for the contract history by year. */
object Contracts {
    /** Departures: the contract in force ends here. */
    val ENDS = setOf("released", "contract ended", "released (club relegated)", Exits.TYPE)
    private const val KEEP = 60

    /** Contract types that continue the contract in force: its clauses stay unless new terms are given. */
    private val KEEPS_CLAUSES = setOf("renewed", "traded", PastPlaces.TYPE, Abroad.MOVED, ExpansionDraft.TAKEN)

    /**
     * Record the player's current contract (call after the club, salary and expiry are set) with its clauses: the
     * agreed [terms] (see Clauses), else the clauses in force for a renewal or a trade, else none.
     */
    fun record(w: World, p: Player, type: String, terms: Clauses.Terms? = null) {
        if (p.teamId < 0) return
        if (terms != null) Clauses.apply(p, terms) else if (type !in KEEPS_CLAUSES) Clauses.clear(p)
        p.contracts.add(ContractRec(w.day, w.season, p.teamId, p.salary, p.contractEnd, type, terms?.signing ?: 0.0, p.buyout, p.perfBonus))
        if (p.contracts.size > KEEP) p.contracts.removeAt(0)
    }

    /** Record a departure to free agency from [teamId] (the contract's clauses end with it). */
    fun ended(w: World, p: Player, teamId: Int, type: String) {
        Clauses.clear(p)
        p.contracts.add(ContractRec(w.day, w.season, teamId, 0.0, w.season, type))
        if (p.contracts.size > KEEP) p.contracts.removeAt(0)
    }

    /** A contract as shown for a season: the record and whether it is the one the save started with (no record). */
    class Shown(val rec: ContractRec, val fromStart: Boolean, val endedDay: Int?)

    /**
     * The contracts in force at any time during [season] (a player who moved mid-season had two). A player
     * without records (a save older than contract records, or the contract the save started with) shows the
     * current contract for the seasons it covers.
     */
    fun inSeason(w: World, p: Player, season: Int): List<Shown> {
        val recs = p.contracts
        val out = ArrayList<Shown>()
        for (i in recs.indices) {
            val r = recs[i]
            if (r.type in ENDS) continue
            val next = recs.getOrNull(i + 1)
            val lastSeason = minOf(r.until, next?.season ?: Int.MAX_VALUE)
            if (season in r.season..lastSeason) out.add(Shown(r, false, next?.day))
        }
        if (out.isEmpty() && p.teamId >= 0 && season <= p.contractEnd) {
            val first = recs.firstOrNull()
            if (first == null || season < first.season) {
                if (first == null && season >= startSeason(w, p)) out.add(Shown(ContractRec(p.joinedDay, startSeason(w, p), p.teamId, p.salary, p.contractEnd, "contract at the start of the save"), true, null))
            }
        }
        return out
    }

    private fun startSeason(w: World, p: Player) = if (w.firstSeason > 0) w.firstSeason else (p.stats.firstSeason() ?: w.season).coerceAtLeast(w.season - 30)

    /** Seasons for the contract year picker: from the first recorded (or started) contract to the last year signed. */
    fun seasons(w: World, p: Player): List<Int> {
        val first = p.contracts.firstOrNull()?.season?.let { minOf(it, startSeason(w, p)) } ?: if (p.teamId >= 0) startSeason(w, p) else w.season
        val last = maxOf(w.season, p.contracts.maxOfOrNull { it.until } ?: 0, if (p.teamId >= 0) p.contractEnd else 0)
        return (first..last).toList().reversed()
    }
}

/** End-of-season ratings for the yearly ratings table (BBGM style). */
/**
 * Each season's peak current ability (the Past rosters tab): noted every week for players on a club roster, at the
 * season's end and when a season starts (after the off-season swing). Two bytes a season, only for seasons on a roster.
 */
object Peaks {
    fun note(season: Int, p: Player) {
        val ca = p.ca.roundToInt().coerceIn(0, 127).toByte()
        val s = (season - 2000).coerceIn(0, 127).toByte()
        val n = p.peaks.size
        if (n >= 2 && p.peaks[n - 2] == s) { if (ca > p.peaks[n - 1]) p.peaks[n - 1] = ca; return }
        p.peaks = p.peaks + byteArrayOf(s, ca)
    }

    /** Every club roster's players (national teams' call-ups are noted through their clubs). */
    fun weekly(w: World) {
        for (t in w.teams) if (t.active && t.nationalOf.isEmpty()) for (pid in t.roster) w.players.getOrNull(pid)?.let { note(w.season, it) }
    }

    /** The season's peak, or null when it was not recorded (seasons before this was kept). */
    fun of(p: Player, season: Int): Int? {
        val s = (season - 2000).toByte()
        var i = p.peaks.size - 2
        while (i >= 0) { if (p.peaks[i] == s) return p.peaks[i + 1].toInt(); i -= 2 }
        return null
    }
}

object Yearly {
    const val STRIDE = 12
    val LABELS = listOf("Mech", "Comb", "Macro", "Sense", "Ment", "Team", "Strat", "MOBA", "Shoot")

    fun snapshot(w: World, p: Player) {
        val s = Attrs.summaries(p.attrs).map { it.second }
        val rec = ByteArray(STRIDE)
        rec[0] = (w.season - 2000).coerceIn(0, 127).toByte()
        rec[1] = p.ca.roundToInt().coerceIn(0, 127).toByte()
        rec[2] = p.pa.roundToInt().coerceIn(0, 127).toByte()
        for (i in 0 until 9) rec[3 + i] = (s.getOrElse(i) { 0.0 }).roundToInt().coerceIn(0, 127).toByte()
        // One row per season (a season simulated twice in a test keeps the last).
        val n = p.yearly.size / STRIDE
        if (n > 0 && p.yearly[(n - 1) * STRIDE] == rec[0]) { System.arraycopy(rec, 0, p.yearly, (n - 1) * STRIDE, STRIDE); return }
        p.yearly = p.yearly + rec
    }

    class Row(val season: Int, val ca: Int, val pa: Int, val groups: IntArray)

    fun rows(p: Player): List<Row> {
        val out = ArrayList<Row>()
        var i = 0
        while (i + STRIDE <= p.yearly.size) {
            val b = p.yearly
            out.add(Row(2000 + b[i], b[i + 1].toInt(), b[i + 2].toInt(), IntArray(9) { b[i + 3 + it].toInt() }))
            i += STRIDE
        }
        return out
    }
}
