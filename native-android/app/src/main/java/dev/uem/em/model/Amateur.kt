package dev.uem.em.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.protobuf.ProtoPacked

/**
 * A country's amateur scene in one game (see mgmt.Amateur): its national amateur league and clubs. When the scene
 * turns professional, [leagueId] names the league it became; when that league drops back, the scene is amateur again.
 */
@Serializable
class AmScene(
    val titleId: String,
    val country: String,
    /** [AMATEUR] or [PRO]. */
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
) {
    companion object { const val AMATEUR = 0; const val PRO = 1 }
}

/** A club of an amateur scene: its players are prospects of the game's pool, or a full team once it has one. */
@Serializable
class AmClub(
    var name: String,
    var short: String,
    var fans: Double,
    var cash: Double,
    val founded: Int,
    /** Season it folded (0: active). */
    var folded: Int = 0,
    /** Its full team (-1: none yet): made when the club plays a real event or its league turns professional. */
    var teamId: Int = -1,
    /** Prospects (indices in the game's [Prospects]) on the club's roster while it has no full team. */
    @ProtoPacked var roster: IntArray = IntArray(0),
    var titles: Int = 0,
)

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
