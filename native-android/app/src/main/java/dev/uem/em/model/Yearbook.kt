package dev.uem.em.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.protobuf.ProtoPacked

/**
 * One game's amateur season as it was played (the owner, 24 Dec 2026: "i can look through each year and see the results and what
 * happened"): the clubs, their line-ups and every result. Kept in a file beside the box scores (about 0.1 MB a season and game), not in
 * memory. A season's pages, statistics and box scores are worked out again from it when somebody opens them (see mgmt.AmateurBooks).
 */
@Serializable
class Yearbook(
    val titleId: String,
    val season: Int,
    /** The leagues that were played, in the order of World.amScenes. */
    val leagues: MutableList<LeagueYear> = ArrayList(),
    /** The continents' Amateur Finals. */
    val finals: MutableList<FinalsYear> = ArrayList(),
    /** The season is over: results, changes and finals are in it. */
    var complete: Boolean = false,
    /** The national open cups of a December (in a file of their own, see mgmt.Yearbooks.cupsBegin). */
    val cups: MutableList<CupYear> = ArrayList(),
)

/** A country's open cup in one December: who its clubs played with. (The bracket and its results are in the career, see [CupEdition].) */
@Serializable
class CupYear(
    /** The country's place in World.amScenes. */
    val scene: Int,
    /** The clubs as they were drawn: whose line-ups these are (see [CupEdition.seeds]). */
    @ProtoPacked val seeds: IntArray,
    /** Their line-ups on the day of the first round in the same order, one player for each position. */
    val people: YearSquad,
)

/** A country's league in one season. While the season is played only the clubs and the first line-ups count: the rest is in the career. */
@Serializable
class LeagueYear(
    /** The country's place in World.amScenes. */
    val scene: Int,
    /** The clubs (index in the scene's clubs), division after division, each in the order of the draw. */
    @ProtoPacked val clubs: IntArray,
    /** How many clubs play in each division. */
    @ProtoPacked val sizes: IntArray,
    /** The line-ups at the start, club after club in the order of [clubs], one player for each position; then those of [changes]. */
    val people: YearSquad,
    /** Line-ups that changed during the season, two numbers each: whose (place in [clubs]) and from which round. Their players follow in [people]. */
    @ProtoPacked var changes: IntArray = IntArray(0),
    /** The results, as AmScene.results keeps them. */
    @ProtoPacked var results: IntArray = IntArray(0),
    /** Rounds played. */
    var rounds: Int = 0,
    /** The competition one of the divisions was played as because you ran one of its clubs (-1: none), and that division. */
    val comp: Int = -1,
    val compDiv: Int = 0,
)

/** A continent's Amateur Finals in one season. */
@Serializable
class FinalsYear(
    val continent: String,
    /** The clubs by seed, two numbers each: the country's place in World.amScenes and the club's in its scene. */
    @ProtoPacked val clubs: IntArray,
    /** Their line-ups in the same order, one player for each position. */
    val people: YearSquad,
    /** How many groups there were (0: only a bracket) and each club's group. */
    val groups: Int = 0,
    @ProtoPacked val group: IntArray = IntArray(0),
    /** Every series, four numbers each: the round (-1 - match day in the groups, then 0, 1, … in the bracket), both clubs (place in [clubs]) and the maps they won (first × 8 + second). */
    @ProtoPacked val series: IntArray = IntArray(0),
)

/** Players as they were, in packed columns: an amateur who is no full player by their number ([seed]), a full player by their record. */
@Serializable
class YearSquad(
    @ProtoPacked var seed: LongArray = LongArray(0),
    /** World.players index + 1 (0: no full player at the time). */
    @ProtoPacked var pid: IntArray = IntArray(0),
    @ProtoPacked var birth: IntArray = IntArray(0),
    /** Ability at the time, in tenths. */
    @ProtoPacked var ca: IntArray = IntArray(0),
    /** What the full players among them played best, in their order: "character:proficiency", comma-separated. */
    var heroes: List<String> = emptyList(),
) {
    val size: Int get() = ca.size

    /** Nobody in this place. */
    fun none(i: Int): Boolean = i !in ca.indices || (seed[i] == 0L && pid[i] == 0)

    /** The players of [other] after these. */
    fun plus(other: YearSquad) = YearSquad(seed + other.seed, pid + other.pid, birth + other.birth, ca + other.ca, heroes + other.heroes)

    /** The first [n] of them. */
    fun first(n: Int): YearSquad = if (n >= size) this else YearSquad(seed.copyOf(n), pid.copyOf(n), birth.copyOf(n), ca.copyOf(n), heroes.take((0 until n).count { pid[it] > 0 }))
}
