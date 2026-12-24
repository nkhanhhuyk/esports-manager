package dev.uem.em.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.RectF
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.uem.em.core.Dates
import dev.uem.em.data.NameBank
import dev.uem.em.faces.FaceConfig
import dev.uem.em.faces.FaceGen
import dev.uem.em.faces.FaceParts
import dev.uem.em.faces.FaceSvg
import dev.uem.em.faces.Looks
import dev.uem.em.faces.MiniSvg
import dev.uem.em.model.Org
import dev.uem.em.model.Player
import dev.uem.em.model.Staff
import dev.uem.em.model.World
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/**
 * Cartoon faces for players and staff, made on the phone with facesjs's parts and rules (see dev.uem.em.faces), for
 * the people the game has no photo of: real players and coaches with a photo keep it ("auto" mode, the default).
 * Everyone's face is their own (FaceGen.person): a build no one else has (from their id), the looks of their background
 * (the pool their names come from, else their country: dev.uem.em.faces.Looks) and the changes of a life, worked out
 * from their age, so faces are made as people enter the game and move on with the career, and nothing is saved. The
 * shirt is their club's, in its colours ([TeamColors]). A face set in the face editor ([FaceEditorScreen], kept in
 * World.faces) replaces the game's. Faces are drawn once per size into a small bitmap cache, off the main thread.
 */
object FaceArt {
    /**
     * Pictures of people: "auto" (real photos where the game has them, cartoon faces for everyone else), "cartoon"
     * (cartoon faces for everyone) or "painted" (the painted portraits and drawn badges of earlier versions).
     */
    @Volatile var mode = "auto"
    val MODES = listOf("auto", "cartoon", "painted")
    val MODE_LABELS = listOf("Photos, else faces", "Faces for all", "Painted")

    /** The square of the face round pictures show (face units; the face is 400 × 600): the head and the top of the shirt. */
    val HEAD = RectF(-50f, 40f, 450f, 540f)
    /** The whole face. */
    val FULL = RectF(0f, 0f, 400f, 600f)
    /** Behind a face in a round picture. */
    val BG = Color(0xFF2B3550)

    /** Draw faces while composing instead of on a background thread (tests, so screenshots show them). */
    @Volatile var inline = false

    private val cache = object : LruCache<String, Bitmap>(
        (Runtime.getRuntime().maxMemory() / 10).coerceIn(4L shl 20, 24L shl 20).toInt()) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }

    // ------------------------------------------------------------------ faces

    fun playerKey(p: Player) = "p:${p.id}"
    fun staffKey(s: Staff) = "s:${s.id}"

    /** The face set in the editor for a key ("p:12", "s:3"), if any. */
    fun edited(w: World?, key: String): FaceConfig? = w?.faces?.get(key)?.let { FaceConfig.parse(it) }

    /** The club someone plays or works for (null: none, or retired). */
    fun orgOf(w: World?, teamId: Int, retired: Boolean): Org? =
        if (w == null || retired) null else w.teams.getOrNull(teamId)?.let { w.orgs.getOrNull(it.orgId) }

    /** A club's shirt: one of facesjs's sleeved jerseys, the same for everyone at the club. */
    fun jersey(org: Org?): String? = org?.let { FaceGen.JERSEYS[((FaceGen.seed("kit", it.id, it.name) ushr 1) % FaceGen.JERSEYS.size).toInt()] }

    /** A person's look profile: from the pool their names come from, else their country's mix ([Looks]). */
    fun profile(seed: Long, nat: String, first: String, last: String): Looks.Profile {
        val pool = runCatching { NameBank.origin(nat, first, last)?.pool }.getOrNull()
        return Looks.pick(seed, Looks.mix(nat, pool))
    }

    /** A player's seed: real players by game and handle, who came from the amateur pool by their number there (the same face before they were ever scouted), others by id and birthday. */
    fun seed(p: Player): Long = if (p.real) FaceGen.seed("real", p.titleId, p.handle.lowercase()) else if (p.amSeed != 0L) FaceGen.seed("amateur", p.amSeed) else FaceGen.seed("player", p.id, p.birth)

    fun seed(s: Staff): Long = if (s.real) FaceGen.seed("real-staff", s.titleId, s.name().lowercase()) else FaceGen.seed("staff", s.id, s.birth)

    /** Who a player's face belongs to: their id (their own build), seed and look profile. */
    fun identity(p: Player): FaceGen.Identity = seed(p).let { FaceGen.Identity(if (p.amSeed != 0L && !p.real) p.look else p.id, false, it, profile(it, p.nat, if (p.nameGen) "" else p.first, if (p.nameGen) "" else p.last)) }

    /** A name the game made for a real person (mgmt.RealNames) says nothing about their looks: the country decides, as before. */
    fun identity(s: Staff): FaceGen.Identity = seed(s).let { FaceGen.Identity(s.id, true, it, profile(it, s.nat, if (s.nameGen) "" else s.first, if (s.nameGen) "" else s.last)) }

    /** A player's face now: the editor's or their own at their age, in their club's colours and shirt. */
    fun player(w: World?, p: Player): FaceConfig {
        val org = orgOf(w, p.teamId, p.retired)
        edited(w, playerKey(p))?.let { return dress(it, org) }
        return FaceGen.person(identity(p), if (w != null) Dates.ageAt(p.birth, w.day) else 25, TeamColors.of(org), jersey(org))
    }

    /** A staff member's face: a former player keeps their player face (and ages), others have their own. */
    fun staff(w: World?, s: Staff): FaceConfig {
        val org = orgOf(w, s.teamId, s.retired)
        val age = if (w != null) Dates.ageAt(s.birth, w.day) else 40
        edited(w, staffKey(s))?.let { return dress(it, org) }
        val p = if (s.playerId >= 0) w?.players?.getOrNull(s.playerId) else null
        if (p != null) {
            edited(w, playerKey(p))?.let { return dress(it, org) }
            return FaceGen.person(identity(p), age, TeamColors.of(org), jersey(org))
        }
        return FaceGen.person(identity(s), age, TeamColors.of(org), jersey(org))
    }

    /**
     * Whether the face editor is offered for a player: only for people the game has no photo of (generated players,
     * real players without one). Players with a photo keep it; "painted" mode shows no cartoon faces.
     */
    fun editable(p: Player): Boolean = mode != "painted" && Pics.player(p) == null

    /** For staff: a former player with a photo keeps it (staff pictures are their faces otherwise). */
    fun editable(w: World?, s: Staff): Boolean {
        val former = if (s.playerId >= 0) w?.players?.getOrNull(s.playerId) else null
        return former == null || Pics.player(former) == null
    }

    /** Whose face a key is ([playerKey], [staffKey]): their name, face now, club, and random faces for them. */
    class Subject(val name: String, val face: FaceConfig, val org: Org?, val random: (Long) -> FaceConfig)

    /** A random face for the editor: another build, in the person's looks and at their age. */
    private fun randomFace(k: Long, who: FaceGen.Identity, age: Int, org: Org?) =
        FaceGen.person(FaceGen.Identity(((k ushr 1) % 1_900_000L).toInt(), false, k, who.profile), age, TeamColors.of(org), jersey(org))

    fun subject(w: World, key: String): Subject? {
        val id = key.substringAfter(':').toIntOrNull() ?: return null
        return when (key.substringBefore(':')) {
            "p" -> w.players.getOrNull(id)?.let { p ->
                val org = orgOf(w, p.teamId, p.retired)
                val age = Dates.ageAt(p.birth, w.day)
                Subject(p.handle, player(w, p), org) { k -> randomFace(k, identity(p), age, org) }
            }
            "s" -> w.staff.getOrNull(id)?.let { s ->
                val org = orgOf(w, s.teamId, s.retired)
                val age = Dates.ageAt(s.birth, w.day)
                Subject(s.name(), staff(w, s), org) { k -> randomFace(k, identity(s), age, org) }
            }
            else -> null
        }
    }

    /** A face in the club's colours and shirt; without a club, in grey and its own shirt. */
    fun dress(f: FaceConfig, org: Org?): FaceConfig {
        val c = f.copy()
        c.teamColors = TeamColors.of(org)
        jersey(org)?.let { j -> c.parts["jersey"]?.id = j }
        return c
    }

    // ------------------------------------------------------------------ drawing

    fun key(f: FaceConfig, px: Int, crop: RectF) = "${f.toJsonString()}|$px|${crop.left},${crop.top},${crop.right},${crop.bottom}"

    fun cached(key: String): Bitmap? = cache.get(key)

    /** The face drawn [px] pixels wide (the crop's shape), or null before the parts are read. */
    fun draw(f: FaceConfig, px: Int, crop: RectF, key: String = key(f, px, crop)): Bitmap? {
        if (!FaceParts.ready) return null
        cache.get(key)?.let { return it }
        val h = (px * crop.height() / crop.width()).roundToInt().coerceAtLeast(1)
        val bmp = Bitmap.createBitmap(px, h, Bitmap.Config.ARGB_8888)
        val ok = runCatching { MiniSvg.draw(MiniSvg.parse(FaceSvg.compose(f)), Canvas(bmp), RectF(0f, 0f, px.toFloat(), h.toFloat()), crop) }.isSuccess
        if (!ok) return null
        cache.put(key, bmp)
        return bmp
    }

    fun clearCache() = cache.evictAll()
}

/** A face [size] wide, in the crop's shape; drawn off the main thread, with [placeholder] until it is in. */
@Composable
fun FaceImage(face: FaceConfig, size: Dp, crop: RectF = FaceArt.HEAD, modifier: Modifier = Modifier, placeholder: @Composable () -> Unit = {}) {
    val px = with(LocalDensity.current) { size.roundToPx() }.coerceIn(8, 1200)
    val key = remember(face, px, crop) { FaceArt.key(face, px, crop) }
    var bmp by remember(key) { mutableStateOf(FaceArt.cached(key) ?: if (FaceArt.inline) FaceArt.draw(face, px, crop, key) else null) }
    if (bmp == null) LaunchedEffect(key) {
        // The parts are read when the app starts; a face asked for before then waits for them (a few seconds at most).
        var waits = 0
        while (!FaceParts.ready && waits++ < 50) delay(100)
        bmp = withContext(Dispatchers.Default) { FaceArt.draw(face, px, crop, key) }
    }
    val h = size * (crop.height() / crop.width())
    Box(modifier.size(size, h)) {
        val b = bmp
        if (b != null) {
            val img = remember(b) { b.asImageBitmap() }
            Image(img, contentDescription = null, modifier = Modifier.size(size, h), contentScale = ContentScale.FillBounds)
        } else placeholder()
    }
}

/** A player's face (the editor's or their own), kept while they, their club, age and editor face stay the same. */
@Composable
fun rememberPlayerFace(p: Player): FaceConfig {
    val w = LocalBook.current?.world?.takeIf { p.id >= dev.uem.em.mgmt.AmateurBooks.PLAYERS } ?: Sheets.world
    val org = FaceArt.orgOf(w, p.teamId, p.retired)
    val age = w?.let { Dates.ageAt(p.birth, it.day) } ?: 25
    val edited = w?.faces?.get(FaceArt.playerKey(p))
    return remember(p.id, p.amSeed, p.handle, p.real, p.nat, p.first, p.last, p.birth, org?.id, org?.name, org?.colors, age, edited) { FaceArt.player(w, p) }
}

@Composable
fun rememberStaffFace(s: Staff): FaceConfig {
    val w = Sheets.world
    val org = FaceArt.orgOf(w, s.teamId, s.retired)
    val age = w?.let { Dates.ageAt(s.birth, it.day) } ?: 40
    val edited = w?.faces?.get(FaceArt.staffKey(s))
    val asPlayer = if (s.playerId >= 0) w?.faces?.get("p:${s.playerId}") else null
    return remember(s.id, s.nat, s.first, s.last, s.birth, s.playerId, org?.id, org?.name, org?.colors, age, edited, asPlayer) { FaceArt.staff(w, s) }
}

/**
 * A staff member's picture: a former player's photo where there is one (photo mode; their initials while it loads,
 * their face only if it cannot be shown), else their face.
 */
@Composable
fun StaffPic(s: Staff, size: Dp = 28.dp) {
    val face = rememberStaffFace(s)
    val former = if (s.playerId >= 0) Sheets.world?.players?.getOrNull(s.playerId) else null
    if (arena && FaceArt.mode != "cartoon" && former != null) {
        Pics.player(former)?.let {
            Pic(it, s.name(), size, round = true, color = FaceArt.BG)
            return
        }
    }
    val url = if (FaceArt.mode == "auto" && former != null) Pics.player(former) else null
    Pic(url, s.name(), size, round = true, color = FaceArt.BG, fallback = { FaceImage(face, size) }, loading = if (url != null) ({ Initials(s.name(), size) }) else null)
}
