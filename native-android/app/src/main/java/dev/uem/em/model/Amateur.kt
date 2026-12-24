package dev.uem.em.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.protobuf.ProtoPacked

/**
 * A country's amateur scene in one game (see mgmt.Amateur): its national amateur league and clubs. When the scene
 * turns professional, [leagueId] names the league it became; when that league drops back, the scene is amateur again.
 * (A scene with enough clubs left over keeps its amateur league below the new professional one.)
 */
@Serializable
class AmScene(
    val titleId: String,
    val country: String,
    /** [AMATEUR]: the country's amateur league is played; [PRO]: the scene is professional and has none. */
    var status: Int = AMATEUR,
    /** The professional league the scene became (-1: none). */
    var leagueId: Int = -1,
    /** Season of the last change of status (0: amateur from the start). */
    var since: Int = 0,
    /** The scene's last score (popularity, economy, prestige, fans, money; 0–100) and the seasons in a row past a threshold. */
    var score: Double = 0.0,
    var streak: Int = 0,
    /** International amateur results (continental and world finals), decaying each season. */
    var prestige: Double = 0.0,
    val clubs: MutableList<AmClub> = ArrayList(),
    /** Past seasons, oldest first, five numbers each: season, champion (index in [clubs]), its wins, its losses, runner-up. */
    @ProtoPacked var past: IntArray = IntArray(0),
    /** This season's table: wins and losses of each club, in pairs ([clubs] order). */
    @ProtoPacked var table: IntArray = IntArray(0),
    /** Rounds played this season. */
    var round: Int = 0,
    /**
     * The champions' line-ups: for each season in [past], one player per position (the game's lineup), as a prospect's
     * seed or −id − 1 of a full player; 0: not known (seasons before 23 Dec 2026).
     */
    @ProtoPacked var winners: LongArray = LongArray(0),
    /**
     * This season's results: one number for each round and division (round after round), a bit for each series in the
     * order of the draw, set when the club named first won. -1: not known (rounds played before 24 Dec 2026, or a
     * division that is played for real, see [live]).
     */
    @ProtoPacked var results: IntArray = IntArray(0),
    /**
     * The division played as a competition of its own because you run one of its clubs: the competition (-1: none; it
     * belongs to the season it is of) and the division.
     */
    var live: Int = -1,
    var liveDiv: Int = 0,
    /** The country's open cups, oldest first; this season's is the last one from its draw on (see mgmt.OpenCups). */
    val cups: MutableList<CupEdition> = ArrayList(),
    /**
     * Clubs whose line-up changed during this season, two numbers each: the club and the round from which. Their new line-ups follow one
     * another in [came], a player for each position (the line-ups the season began with are in its file, see mgmt.Yearbooks).
     */
    @ProtoPacked var changes: IntArray = IntArray(0),
    var came: YearSquad? = null,
) {
    /** What decided each club's line-up a week ago (see mgmt.Yearbooks.watch; not saved). */
    @kotlinx.serialization.Transient
    internal var seen: IntArray? = null

    companion object { const val AMATEUR = 0; const val PRO = 1 }
}

/**
 * One edition of a country's open cup in one game (see mgmt.OpenCups): a knockout between its professional clubs and the best
 * clubs of its amateur league. A club is a team (its id) or, when it plays in the amateur league, -1 - its index in the scene's clubs.
 */
@Serializable
class CupEdition(
    val season: Int,
    /** The clubs by seed: the first meets the last, and so on; the first seeds go through without a match when places stay free. */
    @ProtoPacked var seeds: IntArray = IntArray(0),
    /**
     * One number for each match, round after round in the order of the bracket, the match for third place last: maps won by
     * the first club × 8 + maps won by the second (0: not played yet).
     */
    @ProtoPacked var scores: IntArray = IntArray(0),
    /** Prize money. */
    var prize: Double = 0.0,
    /** The competition it is played as because a club of yours takes part (-1: only its results are kept). */
    var comp: Int = -1,
    /** The winner's line-up, as [AmScene.winners] keeps one. */
    @ProtoPacked var five: LongArray = LongArray(0),
)

/**
 * A club of an amateur scene: its players are prospects of the game's pool, or a full team once it has one. Many are real
 * teams of the past (see gen.PastTeams).
 */
@Serializable
class AmClub(
    var name: String,
    var short: String,
    var fans: Double,
    var cash: Double,
    val founded: Int,
    /** Season it left the amateur league: it folded, or its team went up to a professional league (0: it plays). */
    var folded: Int = 0,
    /** Its full team (-1: none yet): made when the club plays a real event or its league turns professional. */
    var teamId: Int = -1,
    /** Prospects (indices in the game's [Prospects]) on the club's roster while it has no full team. */
    @ProtoPacked var roster: IntArray = IntArray(0),
    var titles: Int = 0,
    /**
     * Its team record while it has no full team (-1: none): a real team of the past has one from the start, a made-up club
     * from the day someone opens its page.
     */
    var past: Int = -1,
    /** Division of the amateur league it plays in (0: the first). */
    var div: Int = 0,
    /** Its seasons in the amateur league, oldest first, one number each (see [Season]). */
    @ProtoPacked var log: IntArray = IntArray(0),
    /** The season its head coach came (the coach's name follows from it), and their staff record once there is one (-1). */
    var coachSince: Int = 0,
    var coachId: Int = -1,
) {
    /** One season of [log]: division from 0, place from 1, series won and lost. */
    class Season(val season: Int, val division: Int, val place: Int, val wins: Int, val losses: Int)

    fun addSeason(s: Season) {
        log = log + (((s.season - 2000).coerceIn(0, 255) shl 23) or (s.division.coerceIn(0, 63) shl 17) or (s.place.coerceIn(0, 31) shl 12) or (s.wins.coerceIn(0, 63) shl 6) or s.losses.coerceIn(0, 63))
    }

    val seasons: List<Season> get() = log.map { x -> Season(2000 + (x ushr 23), (x ushr 17) and 63, (x ushr 12) and 31, (x ushr 6) and 63, x and 63) }
}

/**
 * The amateur players of one game, in packed columns (a few bytes each instead of a full player record). A prospect
 * becomes a full [Player] ([pid]) when the wider game needs one: a national call-up, a signing, a real event.
 */
@Serializable
class Prospects(
    val titleId: String,
    @ProtoPacked var seed: LongArray = LongArray(0),
    @ProtoPacked var birth: IntArray = IntArray(0),
    /** Position (index in the game's lineup). */
    @ProtoPacked var role: IntArray = IntArray(0),
    @ProtoPacked var ca: FloatArray = FloatArray(0),
    @ProtoPacked var pa: FloatArray = FloatArray(0),
    /** The scene (index in World.amScenes): the prospect's country and league. */
    @ProtoPacked var scene: IntArray = IntArray(0),
    /** Club index in the scene (-1: none, between clubs). */
    @ProtoPacked var club: IntArray = IntArray(0),
    /** The full player (-1: still a prospect; -2: stopped playing). */
    @ProtoPacked var pid: IntArray = IntArray(0),
    var size: Int = 0,
) {
    /** Adds a prospect and returns its index (columns grow by half when full). */
    fun add(seed0: Long, birth0: Int, role0: Int, ca0: Float, pa0: Float, scene0: Int, club0: Int): Int {
        if (size == seed.size) {
            val n = maxOf(64, size + size / 2)
            seed = seed.copyOf(n); birth = birth.copyOf(n); role = role.copyOf(n); ca = ca.copyOf(n); pa = pa.copyOf(n)
            scene = scene.copyOf(n); club = club.copyOf(n); pid = pid.copyOf(n)
        }
        val i = size++
        seed[i] = seed0; birth[i] = birth0; role[i] = role0; ca[i] = ca0; pa[i] = pa0; scene[i] = scene0; club[i] = club0; pid[i] = -1
        return i
    }
}
