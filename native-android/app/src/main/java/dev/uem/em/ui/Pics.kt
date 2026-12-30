package dev.uem.em.ui

import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import dev.uem.em.data.DataSource
import dev.uem.em.gen.PastTeams
import dev.uem.em.model.League
import dev.uem.em.model.Player
import dev.uem.em.model.Team
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.URLEncoder
import java.text.Normalizer

/**
 * Picture links from the shared snapshot (src/data/real/images.json): loaded from the owners'
 * servers when online; hotlink-protected hosts and hosts with very large files go through the wsrv.nl
 * image proxy; a picture that fails is asked for at its other address (the proxy, or the owner's own
 * server), then the game's own badge is shown.
 */
object Pics {
    private var chars: Map<String, String> = emptyMap()
    private var players: Map<String, String> = emptyMap()
    private var teams: Map<String, String> = emptyMap()
    private var leagues: Map<String, String> = emptyMap()
    private var weapons: Map<String, String> = emptyMap()
    /**
     * Hotlink-protected hosts, and hosts whose pictures are very large: Valorant's agent icons have ~450 KB, League's player photos ~400 KB
     * and a few badges 3 MB (a team page's photos took many seconds to come in; a small copy has 9 KB).
     */
    private val PROXIED = setOf("owcdn.net", "media.valorant-api.com", "static.lolesports.com", "lolstatic-a.akamaihd.net")

    /** Online pictures on/off (off: the game's own badges only). */
    @Volatile var online = true

    fun init(src: DataSource) {
        if (chars.isNotEmpty()) return
        val j = Json.parseToJsonElement(src.read("images.json")).jsonObject
        fun m(k: String) = j[k]!!.jsonObject.mapValues { it.value.jsonPrimitive.content }
        chars = m("characters"); players = m("players"); teams = m("teams"); leagues = m("leagues"); weapons = m("weapons")
    }

    private fun norm(s: String) = Normalizer.normalize(s.lowercase(), Normalizer.Form.NFKD).replace(Regex("[^a-z0-9]"), "")
    /** A picture link set in the database editor (overrides the snapshot's). */
    private fun ov(key: String): String? = Sheets.world?.images?.get(key)
    fun char(id: String?) = id?.let { ov("char:$it") ?: chars[it] }
    fun weapon(id: String) = weapons[id]
    fun player(p: Player) = ov("player:${p.id}") ?: if (p.real) players["${dev.uem.em.mgmt.GameChanges.home(p)}|${norm(p.handle)}"] else null
    /** A real club's logo by its name in a game. */
    internal fun teamLink(titleId: String, name: String): String? = teams["$titleId|${norm(name)}"]
    /** Team logo; national teams show their country's flag (flagcdn.com). */
    fun team(t: Team) = ov("team:${t.id}") ?: Sheets.world?.let { w -> w.orgs.getOrNull(t.orgId)?.let { ov("org:${it.id}") } } ?: if (t.nationalOf.isNotEmpty()) flagUrl(t.nationalOf) else if (t.real) teams["${t.titleId}|${norm(t.name)}"] ?: PastTeams.find(t)?.takeIf { it.record != it.name }?.let { teams["${t.titleId}|${norm(it.record)}"] } ?: started(t) else null
    /** A team its organisation started in this career ([dev.uem.em.mgmt.Expansion]) wears the organisation's logo: the one its other teams have. */
    private fun started(t: Team): String? {
        if (t.foundedDay < 0 || t.parentId >= 0) return null
        val w = Sheets.world ?: return null
        return w.orgs.getOrNull(t.orgId)?.teams?.firstNotNullOfOrNull { id -> w.teams[id].takeIf { it.id != t.id && it.real && it.parentId < 0 && it.nationalOf.isEmpty() }?.let { teams["${it.titleId}|${norm(it.name)}"] } }
    }
    fun flagUrl(cc: String) = "https://flagcdn.com/w160/${cc.lowercase().let { if (it == "uk") "gb" else it }}.png"
    fun league(l: League) = ov("league:${l.id}") ?: if (l.real) leagues["${l.titleId}|${norm(l.name)}"] ?: leagues["${l.titleId}|${norm(l.short)}"] else null
    fun comp(c: dev.uem.em.model.Competition) = ov("comp:${c.id}")

    /** Every picture link the game knows (all games, flags, your database-editor links): for the full offline download. */
    fun everything(w: dev.uem.em.model.World?): List<String> {
        val out = LinkedHashSet<String>()
        out.addAll(chars.values); out.addAll(weapons.values); out.addAll(teams.values); out.addAll(leagues.values); out.addAll(players.values)
        for (cc in dev.uem.em.data.GameData.countries.keys) out.add(flagUrl(cc))
        if (w != null) out.addAll(w.images.values)
        for (id in WITH_ITEMS) for (it in dev.uem.em.titles.Items.of(null, id)) it.img?.let { out.add(it) }
        return out.toList()
    }

    private val WITH_ITEMS = listOf("lol", "wildrift", "mlbb", "hok", "dota2")

    /**
     * Every picture link of some games for the offline download: characters, weapons, items, logos (those of past teams, too), photos, and
     * what else this career shows of them (links of your own, national teams' flags, players who came from another game). The links
     * themselves, by which [PictureStore] keeps the pictures: until 24 Dec 2026 these were the image proxy's addresses for the hosts
     * that go through it, so VALORANT's pictures were stored and never found again.
     */
    fun allFor(w: dev.uem.em.model.World, titles: Set<String>): List<String> {
        val out = LinkedHashSet<String>()
        for ((k, v) in chars) if (k.substringBefore('-') in titles) out.add(v)
        for (part in listOf(weapons, teams, leagues, players)) for ((k, v) in part) if (k.substringBefore('|') in titles) out.add(v)
        for (id in WITH_ITEMS) if (id in titles) for (it in dev.uem.em.titles.Items.of(null, id)) it.img?.let { out.add(it) }
        for (l in w.leagues) if (l.titleId in titles) league(l)?.let { out.add(it) }
        for (t in w.teams) if (t.titleId in titles) team(t)?.let { out.add(it) }
        for (p in w.players) if (!p.retired && p.titleId in titles) player(p)?.let { out.add(it) }
        return out.toList()
    }

    /** A copy of a picture in its own shape, no larger than a phone shows it (never enlarged). */
    fun proxied(url: String) = "https://wsrv.nl/?url=${URLEncoder.encode(url, "UTF-8")}&w=384&h=256&fit=inside&we&output=webp"
    fun isProxy(url: String) = url.startsWith("https://wsrv.nl/")
    fun display(url: String) = if (PROXIED.any { url.startsWith("https://$it/") }) proxied(url) else url
    /** The address to ask when [display]'s does not answer. */
    fun other(url: String) = if (display(url) == url) proxied(url) else url
}

/** Pauses before a picture that could not be loaded is asked for again, for as long as it is on the screen. */
private val AGAIN_MS = longArrayOf(3_000, 12_000, 40_000)

/** The picture does not exist (any more), so there is no use in asking again; a missing signal, a slow or a busy server is another matter. */
internal fun pictureGone(e: Throwable?): Boolean = (e as? coil.network.HttpException)?.response?.code?.let { it in 400..499 && it != 408 && it != 425 && it != 429 } == true

/**
 * A picture with generated art (or the game's own badge: initials on a colour) as fallback; [loading], when given,
 * shows instead of the fallback while the picture loads (a photo's initials, so no drawn face flashes before it). A [logo] is
 * shown whole on the ground it needs ([LogoGround]).
 */
@Composable
fun Pic(url: String?, label: String, size: Dp = 28.dp, round: Boolean = false, color: Color = Color(0xFF2B3550), filter: androidx.compose.ui.graphics.ColorFilter? = null, fallback: (@Composable () -> Unit)? = null, loading: (@Composable () -> Unit)? = null, logo: Boolean = false) {
    val shape = if (round) CircleShape else RoundedCornerShape(6.dp)
    var attempt by remember(url) { mutableStateOf(0) }
    // A picture that failed is asked for again after a while. (It used to stay away until its list was left and opened again.)
    var rounds by remember(url) { mutableStateOf(0) }
    // (Both addresses must say that it does not exist: a protected host turns everybody away at its own one, also while the proxy is only busy.)
    var gone by remember(url) { mutableStateOf(false) }
    val failed: (coil.compose.AsyncImagePainter.State.Error) -> Unit = {
        val no = pictureGone(it.result.throwable)
        if (attempt == 0) gone = no else if (gone && no) rounds = AGAIN_MS.size
        attempt++
    }
    if (attempt > 1 && url != null && Pics.online && rounds < AGAIN_MS.size) androidx.compose.runtime.LaunchedEffect(url, rounds) { kotlinx.coroutines.delay(AGAIN_MS[rounds]); rounds++; attempt = 0 }
    // Until the picture is in, the game's own drawn one shows in its place (and stays if the picture never comes).
    var loaded by remember(url) { mutableStateOf(false) }
    var ground by remember(url) { mutableStateOf(if (logo) LogoGround.of(url) else null) }
    val seen: (coil.compose.AsyncImagePainter.State.Success) -> Unit = { if (logo && url != null) ground = LogoGround.learn(url, it.result.drawable); loaded = true }
    val scale = if (logo) ContentScale.Fit else ContentScale.Crop
    // (A plate leaves the logo a little room.)
    val inside = if (ground == LogoGround.PLATE) Modifier.size(size).padding(size * 0.06f) else Modifier.size(size)
    var stored by remember(url) { mutableStateOf(PictureStore.local(url)) }
    @Composable fun own() {
        if (fallback != null) fallback() else Initials(label, size)
    }
    @Composable fun wait() { if (loading != null && rounds == 0) loading() else own() }
    // One image for accessibility and tests: a placeholder's initials are part of the picture.
    Box(Modifier.size(size).clip(shape).background(ground?.takeIf { loaded } ?: color).clearAndSetSemantics { contentDescription = label; role = androidx.compose.ui.semantics.Role.Image }, contentAlignment = Alignment.Center) {
        if (stored != null) {
            // Downloaded for good (Settings → Pictures): shown with or without internet. (A file that is no picture: from the internet.)
            if (!loaded) wait()
            AsyncImage(model = stored, contentDescription = label, contentScale = scale, modifier = inside, colorFilter = filter, onSuccess = seen, onError = { stored = null })
        } else if (url == null || attempt > 1 || !Pics.online) {
            own()
        } else {
            // First try: the usual address (the proxy for hotlink-protected or very large pictures); second: the other one.
            val shown = if (attempt == 0) Pics.display(url) else Pics.other(url)
            if (!loaded) wait()
            AsyncImage(model = shown, contentDescription = label, contentScale = scale, modifier = inside, colorFilter = filter, onSuccess = seen, onError = failed)
        }
    }
}

/** The game's own badge: up to two letters of a name. */
@Composable
fun Initials(label: String, size: Dp) {
    Text(label.filter { it.isLetterOrDigit() }.take(2).uppercase(), color = Color(0xFFDDE3F0), fontSize = (size.value * 0.38).sp)
}

/**
 * A player's picture, by the Faces setting ([FaceArt.mode]): their photo where the game has one (their initials while
 * it loads; their cartoon face only if it cannot be shown), else their cartoon face (facesjs, made on the phone; see
 * [FaceArt]); or, in "painted" mode, the painted portrait of earlier versions.
 */
@Composable
fun PlayerPic(p: Player, size: Dp = 28.dp, round: Boolean = true) {
    val mode = FaceArt.mode
    // (Somebody of a rebuilt amateur season who has a page in the career: their picture there.)
    if (p.id >= dev.uem.em.mgmt.AmateurBooks.PLAYERS) BookPages.record(Sheets.world, LocalBook.current, p)?.let { PlayerPic(it, size, round); return }
    if (arena && mode != "cartoon") {
        Pics.player(p)?.let {
            Pic(it, p.handle, size, round, color = FaceArt.BG)
            return
        }
    }
    if (mode == "painted") { PaintedPlayerPic(p, size, round); return }
    val face = rememberPlayerFace(p)
    val url = if (mode == "auto") Pics.player(p) else null
    Pic(url, p.handle, size, round, color = FaceArt.BG, fallback = { FaceImage(face, size) }, loading = if (url != null) ({ Initials(p.handle, size) }) else null)
}

/** A player's photo; a fictional player's painted portrait (see [ArtPool]); else a drawn portrait in the team's colours. */
@Composable
private fun PaintedPlayerPic(p: Player, size: Dp, round: Boolean) {
    val jersey = FaceArt.orgOf(LocalBook.current?.world ?: Sheets.world, p.teamId, p.retired)?.let { GenArt.parse(TeamColors.of(it)[0]) } ?: GenArt.hue(p.look)
    val face = remember(p.id, p.first, p.last, p.nat, p.real) { ArtPool.face(p) }
    Pic(Pics.player(p), p.handle, size, round, fallback = {
        if (face != null) PoolPic(face.path, size, mirror = face.mirror) { GenFace(p.look * 31 + p.handle.hashCode(), size, jersey) }
        else GenFace(p.look * 31 + p.handle.hashCode(), size, jersey)
    })
}

/**
 * A team's logo (a flag for national teams); a crest made in the crest editor ([Crest]); a fictional club's painted
 * mascot emblem in its colours (see [ArtPool]); else a drawn crest in the organisation's colours.
 */
@Composable
fun TeamPic(t: Team, size: Dp = 28.dp, round: Boolean = false) {
    // (A club of a rebuilt amateur season looks as it does in the career.)
    val book = LocalBook.current?.takeIf { t.id >= dev.uem.em.mgmt.AmateurBooks.CLUBS }
    BookPages.record(Sheets.world, book, t.id)?.let { TeamPic(it, size, round); return }
    val org = (book?.world ?: Sheets.world)?.orgs?.getOrNull(t.orgId)
    val kit = org?.let { TeamColors.of(it) }
    val c1 = kit?.getOrNull(0)?.let { GenArt.parse(it) }
    val c2 = kit?.getOrNull(1)?.let { GenArt.parse(it) }
    // A crest made in the crest editor replaces the drawn logo and the painted emblem (not a real logo or a picture link).
    val spec = if (t.nationalOf.isEmpty()) Sheets.world?.crests?.get(t.orgId) else null
    val crest = remember(spec) { Crest.parse(spec) }
    val own: @Composable () -> Unit = { if (crest != null) CrestLogo(crest, size, t.name) else GenTeamLogo((org?.look ?: t.orgId) * 17 + t.name.hashCode(), size, t.name, t.short, c1, c2) }
    val logo = remember(org?.id, org?.name, org?.real, t.nationalOf, t.real) { if (t.nationalOf.isEmpty() && !t.real) ArtPool.logo(org) else null }
    Pic(Pics.team(t), t.short, size, round, fallback = { if (logo != null && crest == null) OrgEmblem(logo, size, c1, c2, own) else own() }, logo = t.nationalOf.isEmpty())
}

/** The logo of a made-up club that has no team record yet, as [TeamPic] shows it from then on: [org] stands in for its organisation. */
@Composable
internal fun MadeClubPic(org: dev.uem.em.model.Org, size: Dp) {
    val kit = TeamColors.of(org)
    val c1 = kit.getOrNull(0)?.let { GenArt.parse(it) }
    val c2 = kit.getOrNull(1)?.let { GenArt.parse(it) }
    val own: @Composable () -> Unit = { GenTeamLogo(org.look * 17 + org.name.hashCode(), size, org.name, org.short, c1, c2) }
    val logo = remember(org.look, org.name) { ArtPool.logo(org) }
    Pic(null, org.short, size, fallback = { if (logo != null) OrgEmblem(logo, size, c1, c2, own) else own() }, logo = true)
}

/** A fictional organisation's painted emblem in its two colours. */
@Composable
fun OrgEmblem(path: String, size: Dp, c1: Color?, c2: Color?, own: @Composable () -> Unit) {
    val filter = remember(c1, c2) { ArtPool.logoColors(c1, c2).let { (d, l) -> ArtPool.duotone(d, l) } }
    PoolPic(path, size, filter, own = own)
}

/** An organisation's logo: of its first team that has a real one, else as its first team shows it. */
@Composable
internal fun OrgPic(w: dev.uem.em.model.World, org: dev.uem.em.model.Org, size: Dp) {
    val t = remember(org.id, org.teams.size) { org.teams.map { w.teams[it] }.let { l -> l.firstOrNull { Pics.team(it) != null } ?: l.firstOrNull { it.active } ?: l.firstOrNull() } }
    if (t != null) TeamPic(t, size) else Pic(null, org.short, size)
}

/** A competition's logo: your picture link, the league's real logo, or a generated one by tier. */
@Composable
fun CompPic(w: dev.uem.em.model.World, c: dev.uem.em.model.Competition, size: Dp = 28.dp) {
    Pic(Pics.comp(c) ?: c.leagueId.takeIf { it >= 0 }?.let { w.leagues.getOrNull(it) }?.let { Pics.league(it) }, c.short, size, fallback = { GenCompLogo(c, size) }, logo = true)
}

/** A champion / hero / agent portrait (generated emblem when there is no official art); tap for its sheet. */
@Composable
fun CharPic(id: String?, label: String, size: Dp = 28.dp, round: Boolean = false, color: Color = Color(0xFF2B3550), tap: Boolean = true) {
    val cls = id?.let { Sheets.charClass(it) } ?: ""
    Box(if (tap && id != null) Modifier.clickable { Sheets.openChar(id) } else Modifier) {
        val pool = remember(id, Sheets.world?.customChars?.size) { ArtPool.char(Sheets.world, id) }
        Pic(Pics.char(id), label, size, round, color, fallback = { AiOr("char", id, size, pool) { GenPortrait((id ?: label).hashCode(), size, cls, label, ArtStyle.of(id?.let { Sheets.titleOf(it) })) } })
    }
}
