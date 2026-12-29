package dev.uem.em.sim

import dev.uem.em.core.Rng
import dev.uem.em.core.clamp
import dev.uem.em.model.Player
import dev.uem.em.titles.CharDef
import dev.uem.em.titles.TitleDef

/**
 * Drafts (ported from the web version's quick draft): each player has a short preference list for
 * the patch (comfort, meta, team style, role fit); teams ban the opponents' favourites and pick
 * through the title's real step order. Same rules as a full draft: bans, uniqueness, Fearless.
 * Valorant agents are chosen per team (no bans); CS2 has no characters.
 */
object Draft {
    /** Weight of the patch (character strength −10..10, per 10) in a player's preference list; comfort weighs 1.1. */
    @JvmField var META_PREF = System.getenv("UEM_META_PREF")?.toDoubleOrNull() ?: 1.3
    /** Weight of the patch in a pick (per standard score of strength, times how well the team reads the patch). */
    @JvmField var META_PICK = System.getenv("UEM_META_PICK")?.toDoubleOrNull() ?: 0.55
    /**
     * What a character played outside its own positions costs in a draft (times how far it is from home, see
     * titles.LaneFit): a patch or a role meta makes it playable there, but most players stay with the characters of the
     * position unless it is strong or they have practised it. Tuning probe: UEM_OFF_ROLE.
     */
    @JvmField var OFF_ROLE = System.getenv("UEM_OFF_ROLE")?.toDoubleOrNull() ?: 1.0
    /** Weight of taking away what an enemy player still to pick is good on and wants (deny picks). */
    @JvmField var DENY = System.getenv("UEM_DENY")?.toDoubleOrNull() ?: 0.6
    /**
     * Weight of the role metas the patch notes announce (RoleMeta.posBias, botBias for the bot slot) in a pick, on top
     * of their place in each player's list: with the patch's strong characters counting more in picks, the teams
     * followed the announced metas less than the tier list.
     */
    @JvmField var ROLE_META = System.getenv("UEM_ROLE_META")?.toDoubleOrNull() ?: 1.5

    /**
     * Weight of the same role metas in each player's list of characters (1.0 before; the patch's strong characters
     * count 1.3 there, [META_PREF]). The mage APC meta's bot laners are measured in MetaTest and BotMetaScanProbeTest:
     * 80-90 % of them play a mage in League, Wild Rift and Honor of Kings, a third in Mobile Legends.
     */
    @JvmField var ROLE_PREF = System.getenv("UEM_ROLE_PREF")?.toDoubleOrNull() ?: 1.3
    /**
     * Blind pick: how much less a character is worth to a team that has played it in every one of its recent games (times
     * its share of them), because the other side expects it. Tuning probe: UEM_EXPECTED.
     */
    @JvmField var EXPECTED = System.getenv("UEM_EXPECTED")?.toDoubleOrNull() ?: 1.8
    /**
     * Weight of the patch's power picks in a ban, per standard score of strength above +0.8 (about the strongest fifth),
     * on top of the outright overpowered ones (above +4.5 of ±10): the first bans take what the patch made strongest.
     */
    @JvmField var META_BAN = System.getenv("UEM_META_BAN")?.toDoubleOrNull() ?: 0.6

    /** `order`: the draft step by step ("b|team|character" or "p|team|character|player"), team = series team. */
    class Result(val picks: Array<ArrayList<String>>, val bans: List<String>, val assign: Array<HashMap<Int, String>>, val firstPick: Int, val order: List<String> = emptyList(),
                 /** Why steps happened when earlier games shaped them (see [DraftNotes]). */
                 val notes: List<String> = emptyList())

    private val FRONT = Regex("tank|guardian|vanguard|front|defender|fighter|warrior|bruiser|captain")
    private val DAMAGE = Regex("marksman|mage|assassin|sniper|hunter|sharpshooter|damage|duelist|attacker|carry|nuker|caster|energy")
    private val SUPPORT = Regex("support|enchanter|healer|supporter|strategist|captain")

    fun evaluate(t: TitleDef, patch: Patch, chars: List<CharDef>, enemy: List<CharDef>, players: List<Player>, teamStyle: String): CompEval {
        if (chars.isEmpty()) {
            val profile = t.styles.associateWith { if (it == teamStyle) 7.0 else 5.0 }
            val style = ((patch.styles[teamStyle] ?: 1.0) - 1) * 0.8
            return CompEval(style * 0.4, 0.0, profile)
        }
        val meta = chars.sumOf { patch.charMeta[it.id] ?: 0.0 } / chars.size / 10
        val profile = t.styles.associateWith { s -> chars.sumOf { it.styles[s] ?: 5.0 } / chars.size }
        var ws = 0.0
        var ss = 0.0
        for (s in t.styles) { val w = patch.styles[s] ?: 1.0; ws += w; ss += profile[s]!! * w }
        val style = clamp((ss / maxOf(0.01, ws) - 5) / 3, -1.0, 1.0) * 0.6 + clamp(((profile[teamStyle] ?: 5.0) - 5) / 5, -1.0, 1.0) * 0.4
        val hasFront = chars.any { FRONT.containsMatchIn(it.cls.lowercase()) }
        val dmg = chars.count { DAMAGE.containsMatchIn(it.cls.lowercase()) }
        val sup = chars.any { SUPPORT.containsMatchIn(it.cls.lowercase()) }
        val coverage = (if (hasFront) 0.25 else -0.35) + (if (dmg >= minOf(2, chars.size - 1)) 0.2 else -0.3) + (if (sup) 0.1 else -0.15)
        // Matchups on this patch (lane opponents count double), synergy and kit strength.
        val cv = Counters.view(t, patch)
        var counter = 0.0
        if (enemy.isNotEmpty()) {
            var wsum = 0.0
            for ((i, c) in chars.withIndex()) for ((j, e) in enemy.withIndex()) { val wt = if (i == j) 2.0 else 1.0; counter += cv.score(c.id, e.id) * wt; wsum += wt }
            counter = clamp(counter / maxOf(1.0, wsum) * 2.2, -1.0, 1.0)
        }
        var syn = 0.0
        if (chars.size > 1) { var n = 0; for (i in chars.indices) for (j in i + 1 until chars.size) { syn += cv.synergy(chars[i].id, chars[j].id); n++ }; syn /= maxOf(1, n) }
        val power = chars.sumOf { cv.power(it.id) } / chars.size
        val comfort = if (players.isEmpty()) 0.5 else players.indices.sumOf { i -> chars.getOrNull(i)?.let { (players[i].profChar[it.id] ?: 25.0) / 100 } ?: 0.0 } / players.size
        val total = 0.30 * meta + 0.18 * style + 0.16 * coverage + 0.16 * counter + 0.10 * (comfort - 0.6) * 2 + 0.06 * (syn - 0.3) * 2 + 0.04 * (power - 0.5) * 2
        return CompEval(total, counter, profile)
    }

    internal fun comfort(t: TitleDef, p: Player): (CharDef) -> Double {
        val byClass = HashMap<String, Double>()
        for ((cid, v) in p.profChar) t.charIndex[cid]?.let { c -> if (v > (byClass[c.cls] ?: 0.0)) byClass[c.cls] = v }
        return { c -> p.profChar[c.id] ?: (byClass[c.cls] ?: 0.0) * 0.45 }
    }

    /**
     * A player's preference list for one lineup slot, style and lane metas on one patch (its [Patch.serial], so a player
     * who stops playing does not keep old patches in memory), with the character comfort and the number of characters
     * it was made from. Kept on the player object, at most [PREF_SLOTS], the latest first.
     * The lists used to sit in one map per patch keyed by the comfort itself; every scrim changes a player's comfort, so
     * each player left a new list behind every few days and the map grew by tens of MB a season. Everything a list
     * depends on is checked before it is used, so clearing it, saving and loading, or playing another world in the same
     * process never changes a draft.
     */
    private class PrefSlot(val patch: Long, val role: Int, val style: String, val bot: String, val top: String, val comfort: Int, val chars: Int, val list: List<CharDef>)
    private const val PREF_SLOTS = 3

    private fun preferred(t: TitleDef, patch: Patch, p: Player, roleIdx: Int, style: String, bot: String = "bot-marksman", top: String = ""): List<CharDef> {
        val comfort = p.profChar.hashCode()
        val chars = t.characters.size
        @Suppress("UNCHECKED_CAST") val slots = p.prefCache as Array<PrefSlot?>?
        if (slots != null) for (s in slots) if (s != null && s.patch == patch.serial && s.role == roleIdx && s.style == style && s.bot == bot && s.top == top && s.comfort == comfort && s.chars == chars) return s.list
        val list = computePreferred(t, patch, p, roleIdx, style, bot, top)
        // The new list first; an older one for the same slot, style and metas (another comfort or patch) goes, then the
        // oldest when every slot is used. Threads that race here only lose a list, never use a wrong one.
        val next = arrayOfNulls<PrefSlot>(PREF_SLOTS)
        next[0] = PrefSlot(patch.serial, roleIdx, style, bot, top, comfort, chars, list)
        var k = 1
        if (slots != null) for (s in slots) if (s != null && k < PREF_SLOTS && !(s.role == roleIdx && s.style == style && s.bot == bot && s.top == top)) next[k++] = s
        p.prefCache = next
        return list
    }

    /** A player's preferred characters for the patch (top 14). */
    private fun computePreferred(t: TitleDef, patch: Patch, p: Player, roleIdx: Int, style: String, bot: String, top: String = ""): List<CharDef> {
        val role = t.lineupRoles[roleIdx]
        val cf = comfort(t, p)
        val fitAny = t.characters.any { it.lanes.isNotEmpty() || it.classes.isNotEmpty() }
        // Each position follows its role meta (see RoleMeta.posBias: junglers, supports, mids, tops and the pace of
        // games); the bot-side carry slot follows the bot-lane meta (marksmen, mage APCs, bruisers...).
        val pos = if (t.isMoba) dev.uem.em.titles.RoleMeta.pos(role.id) else ""
        val isBot = t.isMoba && pos == dev.uem.em.titles.RoleMeta.BOT
        // In a mage APC or bruiser bot meta, bot laners practise those characters: part of their carry comfort carries over.
        val best = if (isBot && (bot == "bot-mage" || bot == "bot-bruiser")) t.characters.filter { it.fits(role) }.maxOfOrNull { cf(it) } ?: 0.0 else 0.0
        fun comfortIn(c: CharDef) = if (isBot && !c.fits(role) && dev.uem.em.titles.RoleMeta.botExtra(t, bot, c)) maxOf(cf(c), best * 0.4) else cf(c)
        // Characters of other positions that this patch or the role metas made playable here (see titles.LaneFit).
        val lanes = dev.uem.em.titles.LaneFit.table(t, patch, top, bot)
        fun away(c: CharDef) = if (c.fits(role)) 0.0 else Draft.OFF_ROLE * (1.0 - lanes.of(c, role))
        // The strategies the patch made stronger or weaker ("teamfight strategies stronger"): characters built for them.
        fun styleMeta(c: CharDef): Double { var v = 0.0; for ((k, m) in patch.styles) v += (m - 1.0) * ((c.styles[k] ?: 5.0) - 5.0) / 5.0; return v }
        // The patch counts for more than it did (0.8): pro players practise what is strong, and the comfort pick only
        // beats the meta pick when the player is clearly better on it.
        return t.characters.asSequence().filter { !fitAny || lanes.plays(it, role) }
            .map { it to ((patch.charMeta[it.id] ?: 0.0) / 10 * META_PREF + comfortIn(it) / 100 * 1.1 + ((it.styles[style] ?: 5.0) - 5) / 10 + styleMeta(it) * 0.8 +
                ROLE_PREF * ((if (isBot) dev.uem.em.titles.RoleMeta.botBias(bot, it, t.id) else 0.0) + (if (t.isMoba) dev.uem.em.titles.RoleMeta.posBias(top, pos, it) else 0.0)) - away(it)) }
            .sortedByDescending { it.second }.take(14).map { it.first }.toList()
    }

    fun run(t: TitleDef, patch: Patch, lineups: Array<List<Player>>, styles: Array<String>, firstPick: Int, locked: Array<Set<String>>, rng: Rng, know: DoubleArray = doubleArrayOf(0.7, 0.7), banPref: IntArray? = null): Result =
        DraftSession(t, patch, lineups, styles, firstPick, locked, rng, know, banPref).runAll()

    /** How well a team reads the patch: meta adaptation and the head coach. */
    fun knowledge(w: dev.uem.em.model.World, team: dev.uem.em.model.Team) = clamp((team.metaAdapt * 0.6 + dev.uem.em.mgmt.Staffing.draftRead(w, team) * 0.4) / 100.0, 0.3, 1.0)

    /** A team's usual ban approach this season (meta threats, comfort targeting, balanced, handshake): scouts can read it. */
    fun banTendency(w: dev.uem.em.model.World, team: dev.uem.em.model.Team) = Math.floorMod(team.id * 7 + w.season * 3 + team.style.length, 4)
    val BAN_TENDENCY = listOf("bans the meta threats", "targets the opponents' comfort picks", "mixes meta and comfort bans", "leaves power picks open to trade them (handshake)")

    internal fun prefs(t: TitleDef, patch: Patch, p: Player, roleIdx: Int, style: String, bot: String = "bot-marksman", top: String = "") = preferred(t, patch, p, roleIdx, style, bot, top)
}

/** No value and no note. */
private val NOTHING: Pair<Double, String?> = 0.0 to null

/**
 * A draft played step by step (the title's real ban/pick order). The AI acts for a team with
 * [aiStep]; the user acts with [ban] / [pick]. Same rules for both: bans, uniqueness, Fearless.
 * Valorant agents are chosen per team without bans; CS2 has no characters.
 */
class DraftSession(
    val t: TitleDef, val patch: Patch, val lineups: Array<List<Player>>, val styles: Array<String>, val firstPick: Int, val locked: Array<Set<String>>, val rng: Rng,
    /** How well each team reads the patch (coaches and analysts, 0.3..1): weight of counters, synergy and kit strength. */
    val know: DoubleArray = doubleArrayOf(0.7, 0.7),
    /** Each team's usual ban approach this season (-1: none), see [banStyle]. */
    banPref: IntArray? = null,
    /** What each team learned in scrims on this patch (character → -0.5 failed .. +0.5 works). */
    val scrimBonus: Array<Map<String, Double>>? = null,
    /** The bot-lane meta in force (see RoleMeta): what the bot-side carry slot drafts. */
    val botMeta: String = "bot-marksman",
    /** What the earlier games of the series (and recent matches) showed: the draft adapts to it. */
    val intel: SeriesIntel = SeriesIntel.NONE,
    /** The top-lane metas in force (see RoleMeta.top): what the top laner drafts. */
    val topLane: String = "",
    /** The map of this game (VALORANT: agents are chosen for it). */
    val mapId: String = "",
    val boards: Array<dev.uem.em.mgmt.DraftBoard?>? = null,
    val calls: Array<Map<String,String>>? = null,
    /**
     * Blind pick: no bans, and neither team sees the other's picks before both are done, so both can play the same
     * champion. The AI uses nothing of the other side's picks.
     */
    val blind: Boolean = false,
) {
    /** The order of bans and picks: the game's own, or in a blind pick one team's picks and then the other's. */
    private val steps = if (blind) maxOf(lineups[0].size, lineups[1].size, 1).let { n -> List(2 * n) { dev.uem.em.titles.DraftStep(it / n, false) } } else t.draft.steps
    /** What [team] can see of the other side's picks. */
    private fun seen(team: Int): List<String> = if (blind) emptyList() else picks[1 - team]
    val picks = arrayOf(ArrayList<String>(), ArrayList<String>())
    /** Who can be played where on this patch: a character's own positions, and those a patch or a role meta opened to it. */
    val lanes = dev.uem.em.titles.LaneFit.table(t, patch, topLane, botMeta)
    /** How well a character suits lineup slot [i]: 1 in its own position. */
    fun fit(i: Int, c: CharDef): Double = t.lineupRoles.getOrNull(i)?.let { lanes.of(c, it) } ?: 0.0
    private fun plays(i: Int, c: CharDef): Boolean = t.lineupRoles.getOrNull(i)?.let { lanes.plays(c, it) } == true
    // Each lineup slot's position and what the role metas in force ask of it (see Draft.ROLE_META).
    private val slotPos = t.lineupRoles.map { dev.uem.em.titles.RoleMeta.pos(it.id) }
    private fun roleMeta(i: Int, c: CharDef): Double {
        if (!t.isMoba) return 0.0
        val pos = slotPos.getOrNull(i) ?: return 0.0
        return if (pos == dev.uem.em.titles.RoleMeta.BOT) dev.uem.em.titles.RoleMeta.botBias(botMeta, c, t.id) else dev.uem.em.titles.RoleMeta.posBias(topLane, pos, c)
    }
    val assign = arrayOf(HashMap<Int, String>(), HashMap<Int, String>())
    val bans = ArrayList<String>()
    /** Every ban and pick in order (see [Draft.Result.order]). */
    val order = ArrayList<String>()
    /** Why steps happened when the series shaped them ("step|kind|n|character", see [DraftNotes]). */
    val notes = ArrayList<String>()
    val banned = HashSet<String>()
    val picked = HashSet<String>()
    val open = arrayOf(lineups[0].indices.toMutableList(), lineups[1].indices.toMutableList())
    var step = 0
        private set
    private val prefs = Array(2) { s ->
        val bonus = scrimBonus?.getOrNull(s)?.takeIf { it.isNotEmpty() }
        lineups[s].mapIndexed { i, p ->
            val base = Draft.prefs(t, patch, p, i, styles[s], botMeta, topLane)
            // Scrims move a team's priorities toward what worked for it on this patch.
            if (bonus == null) base else base.withIndex().sortedByDescending { (k, c) -> (base.size - k).toDouble() / base.size + (bonus[c.id] ?: 0.0) * 1.2 }.map { it.value }
        }
    }
    val sequential = t.draft.mode == "sequential" && t.characters.isNotEmpty()
    val none = t.characters.isEmpty() || t.draft.mode == "none"

    /** Series team acting now and whether it bans (null when the draft is over). */
    fun current(): Pair<Int, Boolean>? {
        if (!sequential) return null
        val st = steps.getOrNull(step) ?: return null
        return (if (st.team == 0) firstPick else 1 - firstPick) to st.ban
    }

    val done get() = none || (sequential && current() == null) || (!sequential && picks[0].size >= lineups[0].size && picks[1].size >= lineups[1].size)

    // ------------------------------------------------------------------ ban planning
    /** How a team bans in this draft: 0 meta threats, 1 target the opponents' comfort picks, 2 balanced, 3 handshake (leave power picks to trade). */
    val banStyle = IntArray(2) { s -> val pref = banPref?.getOrNull(s) ?: -1; if (pref >= 0 && rng.chance(0.65)) pref else rng.int(0, 3) }
    val BAN_STYLE_NAMES = listOf("meta threats", "target comfort picks", "balanced", "handshake")
    /** Patch strength as standard scores: only characters clearly above the field count as overpowered (0 to several per patch). */
    private val metaZ: Map<String, Double> by lazy {
        val vals = t.characters.map { patch.charMeta[it.id] ?: 0.0 }
        val mean = vals.average(); val sd = kotlin.math.sqrt(vals.sumOf { (it - mean) * (it - mean) } / maxOf(1, vals.size)).coerceAtLeast(0.5)
        t.characters.associate { it.id to ((patch.charMeta[it.id] ?: 0.0) - mean) / sd }
    }
    private val comfortOf = Array(2) { s -> lineups[s].map { Draft.comfort(t, it) } }
    /** How comfortable a team's player is on a character in a lineup slot, as the draft weighs it. */
    fun comfort(team: Int, slot: Int, c: CharDef): Double = comfortOf[team][slot](c)
    /** The patch's ten strongest characters (ban candidates), sorted once per draft. */
    private val topMeta: List<CharDef> by lazy { t.characters.sortedByDescending { patch.charMeta[it.id] ?: 0.0 }.take(10) }
    private val cv = Counters.view(t, patch)

    /**
     * How much each team's draft reacts to what earlier games showed: its analysts' read, more after
     * losing the last game (the winner mostly keeps what works), more again when behind in the series.
     */
    val adapt = DoubleArray(2) { s ->
        if (!intel.any) 0.0
        else (0.55 + 0.45 * know[s]) * (if (intel.lastWinner == s) 0.7 else 1.0) * (if (intel.wins[s] < intel.wins[1 - s]) 1.15 else 1.0)
    }

    /** The enemy's best-working character this series that [team] could still ban (the heart of their comp). */
    private fun keyThreat(team: Int): String? {
        if (intel.games == 0) return null
        val enemy = 1 - team
        return intel.played[enemy].keys.filter { (intel.won[enemy][it] ?: 0) > 0 && legal(team, true, it) }
            .maxWithOrNull(compareBy<String> { intel.threat(team, it) }.thenBy { it })
    }

    /**
     * The series part of a ban's value for [team], with the note that explains it: what the enemy
     * played and won with (its key character most), minus bans that did not stop us losing (their slot
     * goes to what beat us; an overpowered character stays banned), plus a little for bans in games won.
     */
    private fun seriesBan(team: Int, c: CharDef, op: Double, key: String?): Pair<Double, String?> {
        val a = adapt[team]
        if (a <= 0.0) return 0.0 to null
        val enemy = 1 - team
        val th = intel.threat(team, c.id)
        var v = a * th * 0.7 + (if (c.id == key) 0.35 * a else 0.0)
        val lostBan = intel.bannedLost[team][c.id] ?: 0
        val keptBan = (intel.bannedBy[team][c.id] ?: 0) - lostBan
        if (lostBan > 0 || keptBan > 0) v -= a * (0.6 * lostBan - 0.1 * keptBan) * (1 - 0.6 * minOf(1.0, op))
        val pl = intel.played[enemy][c.id] ?: 0
        val wn = intel.won[enemy][c.id] ?: 0
        val note = when {
            th < 0.5 -> null
            c.id == key && !keyBanned[team] -> "bk|$wn"
            wn > 0 -> "bw|$wn"
            pl > 0 -> "bp|$pl"
            intel.recent[enemy].wins(c.id) >= 1f -> "br|0"
            else -> null
        }
        return v to note
    }

    /**
     * The series part of a pick's value for slot [i] of [team], with its note: keep what won (more
     * when the player did well on it), move off what lost (less for a signature pick), take away what
     * the enemy won with, take what the enemy banned before and left open, answer what they keep playing.
     */
    private fun seriesPick(team: Int, i: Int, c: CharDef): Pair<Double, String?> {
        val a = adapt[team]
        if (a <= 0.0 || intel.games == 0) return 0.0 to null
        val enemy = 1 - team
        var v = 0.0
        var note: String? = null; var nv = 0.3
        val (pl, wn, r) = intel.own(team, c.id)
        val cf = comfortOf[team][i](c)
        if (pl > 0) {
            val rf = r.coerceIn(0.5, 1.8)
            val sig = ((cf - 70) / 30).coerceIn(0.0, 0.7)
            val keep = 0.8 * wn * (rf - 0.3).coerceAtLeast(0.0)
            val drop = 0.55 * (pl - wn) * (1.6 - rf).coerceAtLeast(0.25) * (1 - sig)
            v += keep - drop
            if (keep - drop > nv) { nv = keep - drop; note = "pk|$wn" }
        }
        // (Nothing is taken away from the other side in a blind pick.)
        val ew = if (blind) 0 else intel.won[enemy][c.id] ?: 0
        if (ew > 0) { val d = 0.35 * ew * (cf / 100).coerceIn(0.3, 1.0); v += d; if (d > nv) { nv = d; note = "pd|$ew" } }
        val eb = intel.bannedBy[enemy][c.id] ?: 0
        if (eb > 0) { val o = 0.2 * minOf(eb, 2) * (cf / 100).coerceIn(0.3, 1.0); v += o; if (o > nv) { nv = o; note = "po|$eb" } }
        var ans = 0.0; var ref = ""; var refN = 0
        for ((e, n) in intel.played[enemy]) {
            if (e == c.id || e in seen(team) || (!blind && !legal(enemy, false, e))) continue
            val sc = cv.score(c.id, e) * minOf(n, 3) * (if ((intel.won[enemy][e] ?: 0) > 0) 1.3 else 0.8)
            if (sc > ans) { ans = sc; ref = e; refN = n }
        }
        if (ans > 0) { val av = know[team] * 0.35 * minOf(ans, 2.0); v += av; if (av > nv) { nv = av; note = "pa|$refN|$ref" } }
        return a * v to note
    }

    /**
     * Blind pick: the share of its recent games (its latest official matches and this series, 0..1) in which each side
     * played a champion. Counted with one game more than were played: a team that has hardly played has shown nothing yet.
     */
    private val habits: Array<Map<String, Double>> = Array(2) { s ->
        if (!blind) emptyMap() else {
            val m = LinkedHashMap<String, Double>()
            val l = intel.recent[s]
            for (i in 0 until l.size) m[l.keyAt(i)] = l.gamesAt(i).toDouble()
            for (c in intel.played[s].keys.sorted()) m.merge(c, (intel.played[s][c] ?: 0).toDouble(), Double::plus)
            val games = m.values.sum() / maxOf(1, lineups[s].size) + 1.0
            m.mapValues { it.value / games }
        }
    }
    /** [blindPick] of a team's slot and champion: nothing of it changes during a draft. */
    private val blindWorth = Array(2) { s -> Array(if (blind) lineups[s].size else 0) { HashMap<String, Pair<Double, String?>>() } }

    /**
     * What a champion is worth in a blind pick beyond the pick itself, with its note. Without bans, and with nothing of
     * the other side to see, a team's best five would come out of every game (some brought the same three heroes to every
     * match of a season). But both sides know what the other has been playing: a team's usual champions are expected and
     * worth less to it ([Draft.EXPECTED]), and what does well against the opponents' usual champions, those of the same
     * position above all, is worth more.
     */
    private fun blindPick(team: Int, i: Int, c: CharDef): Pair<Double, String?> {
        if (!blind) return NOTHING
        return blindWorth[team][i].getOrPut(c.id) {
            val role = t.lineupRoles.getOrNull(i)
            var all = 0.0; var lane = 0.0; var faced = 0.0
            var most = 0.0; var ref = ""
            for ((e, share) in habits[1 - team]) {
                val v = cv.score(c.id, e) * share
                all += v
                if (role != null && t.charIndex[e]?.fits(role) == true) { lane += v; faced += share }
                if (v > most) { most = v; ref = e }
            }
            val answer = know[team] * (1.3 * lane / maxOf(1.0, faced) + 0.9 * all / maxOf(1, lineups[1 - team].size))
            (answer - Draft.EXPECTED * (habits[team][c.id] ?: 0.0)) to (if (answer > 0.3 && ref.isNotEmpty()) "pl|0|$ref" else null)
        }
    }

    /** Bans this team made last game and dropped this game, each paired with the new ban that took its slot. */
    private fun dropNotes(): List<String> {
        if (intel.games == 0) return emptyList()
        val out = ArrayList<String>()
        for (team in 0..1) {
            val mine = order.withIndex().filter { it.value.startsWith("b|$team|") }.map { it.index to it.value.split('|')[2] }
            val now = mine.map { it.second }.toSet()
            val dropped = intel.lastBans[team].filter { it !in now && it !in locked[1 - team] }
            // Only a new ban the series explains (what beat us) is paired with the ban it replaced.
            val reasoned = notes.mapNotNull { DraftNotes.parse(it) }.filter { it.kind[0] == 'b' }.map { it.step }.toSet()
            val fresh = mine.filter { it.second !in intel.lastBans[team] && it.first in reasoned }
            for (k in 0 until minOf(dropped.size, fresh.size)) out.add(DraftNotes.encode(fresh[k].first, "bd", 0, dropped[k]))
        }
        return out
    }

    private fun nextPickIsMine(team: Int): Boolean {
        var k = step + 1
        while (true) {
            val st = steps.getOrNull(k) ?: return false
            if (!st.ban) return (if (st.team == 0) firstPick else 1 - firstPick) == team
            k++
        }
    }

    /**
     * Ban choice: the patch's power picks (its strongest fifth, most in the first bans; the overpowered ones well
     * above the patch on every patch that has them), the opponents' comfort
     * picks (weighted by the player's level), what the opponents already showed in earlier games
     * through `locked`, minus "handshake" picks this team wants to take itself next.
     */
    private var banNote: String? = null
    /** Whether a team already banned the enemy's key character this draft (the note names one per team). */
    private val keyBanned = BooleanArray(2)

    private fun chooseBan(team: Int): CharDef? {
        val enemy = 1 - team
        // Deep in a long Fearless series the pool runs low: bans stop while both teams still need picks from it.
        val need = open[0].size + open[1].size + 4
        if ((locked[0].isNotEmpty() || locked[1].isNotEmpty() || t.characters.size < 60) &&
            minOf(t.characters.count { legal(0, false, it.id) }, t.characters.count { legal(1, false, it.id) }) <= need) return null
        val style = banStyle[team]
        val wMeta = when (style) { 0 -> 1.6; 1 -> 0.5; else -> 1.0 }
        val wTarget = when (style) { 1 -> 1.7; 0 -> 0.5; else -> 1.0 }
        val cand = LinkedHashSet<CharDef>()
        // Each slot's preference lists, taken once (this runs for every ban of every draft of a season).
        val enemySlots = open[enemy].ifEmpty { lineups[enemy].indices.toList() }
        val ePref6 = enemySlots.map { prefs[enemy][it].take(6) }
        val mySlots = open[team]
        val mPref4 = mySlots.map { prefs[team][it].take(4) }
        val mPref8 = mySlots.map { prefs[team][it].take(8) }
        for (l in ePref6) cand.addAll(l)
        cand.addAll(topMeta)
        // What the enemy showed in earlier games and recent matches.
        if (adapt[team] > 0) {
            for (cid in intel.played[enemy].keys.sorted()) t.charIndex[cid]?.let { cand.add(it) }
            for (cid in intel.recent[enemy].shown().keys.sorted()) t.charIndex[cid]?.let { cand.add(it) }
        }
        val key = keyThreat(team)
        banNote = null
        if (know[team] > 0.5) for (i in open[team]) prefs[team][i].firstOrNull()?.let { mp -> cv.countersTo(mp.id, 2).forEach { cid -> t.charIndex[cid]?.let { cand.add(it) } } }
        val mineNext = nextPickIsMine(team)
        // How far the draft is (0 before the first pick, 1 after the last): the first bans take the patch's power picks,
        // the later ones what the enemy still needs.
        val banPhase = (picks[0].size + picks[1].size).toDouble() / maxOf(1, lineups[0].size + lineups[1].size)
        // Everything below that does not depend on the candidate, worked out once per ban (it was worked out again for
        // every candidate: a tenth of a season's simulation). The same values and the same order, so the same bans.
        // Who the enemy wants (their comfort on it, by how good the player is) and what we want.
        val targetOf = HashMap<String, Double>()
        for ((k, i) in enemySlots.withIndex()) { val pl = lineups[enemy][i]; for (x in ePref6[k]) { val v = comfortOf[enemy][i](x) / 100 * (0.6 + pl.ca / 200); if (v > (targetOf[x.id] ?: 0.0)) targetOf[x.id] = v } }
        val mineOf = HashMap<String, Double>()
        for ((k, i) in mySlots.withIndex()) for (x in mPref4[k]) { val v = comfortOf[team][i](x) / 100; if (v > (mineOf[x.id] ?: 0.0)) mineOf[x.id] = v }
        // Our counters still open (with our comfort on them), and each open slot's first two open preferences.
        val answers = mySlots.withIndex().map { (k, i) -> mPref8[k].filter { legal(team, false, it.id) }.map { x -> x to comfortOf[team][i](x) } }
        val firstTwo = open[team].map { i -> prefs[team][i].asSequence().filter { legal(team, false, it.id) }.take(2).map { mp -> mp to comfortOf[team][i](mp) }.toList() }
        var best: CharDef? = null; var bv = -9.0
        for (c in cand) {
            if (!legal(team, true, c.id)) continue
            // Overpowered by the patch's absolute strength (meta above +4.5 of ±10): a balanced patch has
            // none, a broken one several — the count changes with every patch.
            // The patch's power picks by rank (standard score above +0.8): banned first on any patch, the overpowered
            // ones (above) on every patch that has them.
            val op = maxOf((((patch.charMeta[c.id] ?: 0.0) - 4.5) / 2.5).coerceAtLeast(0.0),
                Draft.META_BAN * (((metaZ[c.id] ?: 0.0).coerceAtMost(2.5)) - 0.8).coerceAtLeast(0.0) * (1.0 - 0.5 * banPhase))
            val target = targetOf[c.id] ?: 0.0
            val mine = mineOf[c.id] ?: 0.0
            // A counter we are comfortable on: the overpowered pick can stay open (we answer it).
            var answer = 0.0
            if (op > 0.0) for (slot in answers) for ((x, cf) in slot) if (x.id != c.id) answer = maxOf(answer, cv.score(x.id, c.id) * cf / 100)
            // It counters what we want to play: ban it to protect our comfort picks.
            var threat = 0.0
            for (two in firstTwo) (if (two.isNotEmpty() && two[0].first.id != c.id) two[0] else two.getOrNull(1))?.let { (mp, cf) -> threat = maxOf(threat, cv.score(c.id, mp.id) * cf / 100) }
            var v = wMeta * op + wTarget * target * 1.4 + know[team] * (threat * 0.9 - answer * 0.8 * minOf(1.0, op)) + rng.normal(0.0, 0.3)
            // Earlier games: ban what is beating us, drop bans that did not help.
            val (sv, sn) = seriesBan(team, c, op, key)
            v += sv
            // Handshake: a power pick we can take with our next pick stays open.
            if (mineNext && (style == 3 || style == 2) && mine > 0.45 && op > 0.3) v -= 1.2 + mine
            if (v > bv) { bv = v; best = c; banNote = if (sn != null && sv > 0.5 && sv >= wMeta * op && sv >= wTarget * target * 1.4) sn else null }
        }
        return best ?: t.characters.firstOrNull { legal(team, true, it.id) }
    }

    /**
     * The draft assistant for [team]'s turn: up to [n] characters with the reasons behind each —
     * for a pick: the player's comfort, the patch, counters to what the enemy showed, synergy with our
     * picks, the bot-lane meta; for a ban: the enemy's comfort picks, the patch's strongest, threats to
     * our picks. Read from the same numbers the AI drafts with (no hidden information beyond them).
     */
    fun suggest(team: Int, ban: Boolean, n: Int = 3): List<Pair<CharDef, List<String>>> {
        val enemy = 1 - team
        val out = ArrayList<Triple<CharDef, Double, List<String>>>()
        fun meta(c: CharDef) = patch.charMeta[c.id] ?: 0.0
        if (!ban) {
            val shown = seen(team)
            val enemyBySlot = HashMap<Int, String>()
            if (!blind) for ((pid, cid) in assign[enemy]) { val slot = lineups[enemy].indexOfFirst { it.id == pid }; if (slot >= 0) enemyBySlot[slot] = cid }
            val phase = picks[team].size.toDouble() / maxOf(1, lineups[team].size - 1)
            val deny = denyTargets(team)
            for (i in open[team]) for ((idx, c) in prefs[team][i].withIndex()) {
                if (!legal(team, false, c.id) || idx > 7) continue
                val why = ArrayList<String>()
                val cf = comfortOf[team][i](c)
                var v = (14 - idx) / 14.0 * 3.0
                why.add("${lineups[team][i].handle}: comfort %.0f".format(cf))
                val z = (metaZ[c.id] ?: 0.0).coerceIn(-2.5, 2.5)
                v += Draft.META_PICK * z * (1.0 - 0.4 * phase)
                if (z < -1.0 && cf < 85.0) v -= 0.5 * (-1.0 - z)
                if (meta(c) >= 2.5) why.add("strong this patch (%+.1f)".format(meta(c))) else if (z < -1.0) why.add("weak this patch (%+.1f)".format(meta(c)))
                enemyBySlot[i]?.let { e -> val sc = cv.score(c.id, e); v += 1.6 * (1.0 + 0.3 * phase) * sc; if (sc > 0.15) why.add("counters ${t.charIndex[e]?.name ?: e} in lane") else if (sc < -0.15) why.add("weak into ${t.charIndex[e]?.name ?: e}") }
                if (picks[team].isNotEmpty()) { val syn = picks[team].sumOf { cv.synergy(c.id, it) } / picks[team].size; v += 0.7 * syn; if (syn > 0.15) why.add("fits your picks") }
                if (shown.isNotEmpty()) { val ctr = shown.sumOf { cv.score(c.id, it) } / shown.size; v += 0.9 * (1.0 + 0.3 * phase) * ctr; if (ctr > 0.15) why.add("good against their comp") }
                deny[c.id]?.let { (d, who) -> v += Draft.DENY * d; if (d > 0.15) why.add("denies ${who.handle} a comfort pick") }
                v += Draft.ROLE_META * roleMeta(i, c)
                lanes.guest(c, t.lineupRoles[i])?.let { g -> if (g.fit < 1.0) { v -= Draft.OFF_ROLE * (1.0 - g.fit); why.add("not a usual ${t.lineupRoles[i].who}, playable there on this patch") } }
                if (t.isMoba) {
                    val pos = dev.uem.em.titles.RoleMeta.pos(t.lineupRoles[i].id)
                    if (pos == dev.uem.em.titles.RoleMeta.BOT) { if (botMeta != "bot-marksman" && dev.uem.em.titles.RoleMeta.botBias(botMeta, c, t.id) > 0.1) why.add("fits the bot-lane meta") }
                    else if (dev.uem.em.titles.RoleMeta.fitsMeta(topLane, botMeta, pos, c)) why.add("fits the ${dev.uem.em.titles.RoleMeta.posName(t.id, pos)} meta")
                }
                // Earlier games of the series.
                val (sv, sn) = seriesPick(team, i, c)
                v += sv
                sn?.let { DraftNotes.advice(t, it) }?.let { why.add(it) }
                // A blind pick: what both sides know of each other's recent games.
                val (hv, hn) = blindPick(team, i, c)
                v += hv
                hn?.let { DraftNotes.advice(t, it) }?.let { why.add(it) }
                if ((habits[team][c.id] ?: 0.0) >= 0.5) why.add("in most of your recent games, so they expect it")
                val (pl, wn, _) = intel.own(team, c.id)
                if (pl > wn && sv < 0) why.add("you lost with it ${if (pl - wn == 1) "once" else "${pl - wn} times"} this series")
                out.add(Triple(c, v, why))
            }
        } else {
            val enemySlots = open[enemy].ifEmpty { lineups[enemy].indices.toList() }
            val cand = LinkedHashSet<CharDef>()
            for (i in enemySlots) cand.addAll(prefs[enemy][i].take(5)); cand.addAll(topMeta)
            for (cid in intel.played[enemy].keys.sorted()) t.charIndex[cid]?.let { cand.add(it) }
            val key = keyThreat(team)
            for (c in cand) {
                if (!legal(team, true, c.id)) continue
                val why = ArrayList<String>()
                val z = metaZ[c.id] ?: 0.0
                val banPhase = (picks[0].size + picks[1].size).toDouble() / maxOf(1, lineups[0].size + lineups[1].size)
                val op = maxOf(((meta(c) - 4.5) / 2.5).coerceAtLeast(0.0), Draft.META_BAN * (z.coerceAtMost(2.5) - 0.8).coerceAtLeast(0.0) * (1.0 - 0.5 * banPhase))
                if (meta(c) >= dev.uem.em.mgmt.Overpowered.LINE) why.add("overpowered this patch (%+.1f)".format(meta(c))) else if (z >= 1.2 || meta(c) >= 4.5) why.add("one of the patch's strongest (%+.1f)".format(meta(c)))
                var target = 0.0; var who = ""
                for (i in enemySlots) if (c in prefs[enemy][i].take(5)) { val v = comfortOf[enemy][i](c) / 100 * (0.6 + lineups[enemy][i].ca / 200); if (v > target) { target = v; who = lineups[enemy][i].handle } }
                if (target > 0.3) why.add("$who's comfort pick")
                var threat = 0.0
                for (i in open[team]) prefs[team][i].firstOrNull { legal(team, false, it.id) && it.id != c.id }?.let { mp -> val th = cv.score(c.id, mp.id); if (th > threat) threat = th; if (th > 0.2) why.add("counters your ${mp.name}") }
                val (sv, sn) = seriesBan(team, c, op, key)
                sn?.let { DraftNotes.advice(t, it) }?.let { why.add(0, it) }
                if ((intel.bannedLost[team][c.id] ?: 0) > 0) why.add("you banned it before and still lost")
                if (why.isEmpty()) continue
                out.add(Triple(c, 1.6 * op + 1.4 * target + 0.9 * threat + sv, why.distinct()))
            }
        }
        return out.sortedByDescending { it.second }.distinctBy { it.first.id }.take(n).map { it.first to it.third }
    }

    /**
     * A ban only counts on a champion the opponent could still pick: under Fearless rules the
     * champions locked for the opponent are already out, so banning them would waste the ban.
     * In a blind pick a champion is only taken for the team that picked it.
     */
    fun legal(team: Int, ban: Boolean, id: String) = if (blind) !ban && id !in picks[team] && id !in locked[team]
        else id !in banned && id !in picked && (if (ban) id !in locked[1 - team] else id !in locked[team])

    fun ban(id: String): Boolean {
        val cur = current() ?: return false
        if (!cur.second || !legal(cur.first, true, id)) return false
        banned.add(id); bans.add(id); order.add("b|${cur.first}|$id"); step++
        return true
    }

    /** Pick for the acting team; the character goes to the open player it suits best (or `playerIdx`). */
    fun pick(id: String, playerIdx: Int = -1): Boolean {
        val cur = current() ?: return false
        val team = cur.first
        if (cur.second || !legal(team, false, id) || open[team].isEmpty()) return false
        val c = t.charIndex[id] ?: return false
        val idx = if (playerIdx in open[team]) playerIdx else open[team].maxBy { i -> 200.0 * fit(i, c) + (lineups[team][i].profChar[id] ?: 0.0) }
        place(team, idx, id)
        step++
        return true
    }

    private fun place(team: Int, idx: Int, id: String) {
        picked.add(id); picks[team].add(id); assign[team][lineups[team][idx].id] = id; open[team].remove(idx)
        order.add("p|$team|$id|${lineups[team][idx].id}")
    }

    /**
     * What the enemy players still to pick want and are good on (their comfort, by how good the player is), above a
     * floor: taking one of these away is a deny pick (pro teams first-pick or counter-pick the opponents' signatures).
     */
    private fun denyTargets(team: Int): Map<String, Pair<Double, Player>> {
        val enemy = 1 - team
        if (blind || open[enemy].isEmpty()) return emptyMap()
        val out = HashMap<String, Pair<Double, Player>>()
        for (j in open[enemy]) {
            val pl = lineups[enemy][j]
            var seen = 0
            for (x in prefs[enemy][j]) {
                if (!legal(enemy, false, x.id)) continue
                if (++seen > 4) break
                val v = comfortOf[enemy][j](x) / 100 * (0.6 + pl.ca / 200) - 0.3
                if (v > 0 && v > (out[x.id]?.first ?: 0.0)) out[x.id] = v to pl
            }
        }
        return out
    }

    /** The AI acts for whichever team's turn it is. */
    fun aiStep() {
        val cur = current() ?: return
        val team = cur.first
        val board = boards?.get(team)
        if (board != null && t.isMoba) {
            if (cur.second) {
                if (board.ban in t.charIndex && ban(board.ban)) return
            } else for (id in board.choices(seen(team))) {
                val ch = t.charIndex[id] ?: continue
                val slot = open[team].filter { plays(it, ch) || id == board.flex }
                    .maxByOrNull { 200.0 * fit(it, ch) + (lineups[team][it].profChar[id] ?: 0.0) } ?: continue
                if (pick(id,slot)) return
            }
        }
        if (!cur.second && t.id=="mlbb") {
            val shape=calls?.get(team)?.get("shape")
            val role=when(shape) { "Double support" -> "mid"; "Mage gold lane" -> "gold"; else -> "" }
            if (role.isNotEmpty()) {
                val slot=open[team].firstOrNull { t.lineup[it]==role }
                if (slot!=null) {
                    val player=lineups[team][slot]
                    val choice=t.characters.asSequence().filter {
                        legal(team,false,it.id) && if (role=="mid") it.healClass else "Mage" in it.classes || it.cls=="Mage"
                    }.maxByOrNull { (player.profChar[it.id] ?: 0.0) + (patch.charMeta[it.id] ?: 0.0) }
                    if (choice!=null && pick(choice.id,slot)) return
                }
            }
        }
        if (cur.second) {
            val c = chooseBan(team)
            if (c != null) {
                banned.add(c.id); bans.add(c.id); order.add("b|$team|${c.id}")
                banNote?.let { notes.add("${order.size - 1}|$it"); if (it.startsWith("bk|")) keyBanned[team] = true }
            }
            step++
            return
        }
        if (open[team].isEmpty()) { step++; return }
        var best = -99.0
        var bc: CharDef? = null
        var bi = -1
        var bn: String? = null
        val enemy = 1 - team
        val k = know[team]
        // Lane opponents already shown by the enemy (their character by lineup slot).
        val shown = seen(team)
        val enemyBySlot = HashMap<Int, String>()
        if (!blind) for ((pid, cid) in assign[enemy]) { val slot = lineups[enemy].indexOfFirst { it.id == pid }; if (slot >= 0) enemyBySlot[slot] = cid }
        // How far into its picks the team is (0 first pick .. 1 last): the first picks secure the patch's power picks
        // before the enemy can, the last ones answer what the enemy showed.
        val phase = picks[team].size.toDouble() / maxOf(1, lineups[team].size - 1)
        val deny = denyTargets(team)
        for (i in open[team]) {
            val list = prefs[team][i]
            val signature=if (calls?.get(team)?.get("draft")=="Signature picks")
                MatchCalls.signature(lineups[team][i].profChar) else null
            var legalSeen = 0
            for ((idx, c) in list.withIndex()) {
                if (!legal(team, false, c.id)) continue
                if (++legalSeen > (if (blind) 8 else 6)) break
                var v = (14 - idx) / 14.0 * 3.0
                if (signature==c.id) v+=1.6
                if (calls?.get(team)?.get("draft")=="Flex heroes") {
                    val fits=open[team].count { plays(it, c) }
                    if (fits>1) v+=.4*minOf(3,fits-1)
                }
                // The patch: what is strong is picked first, what is weak only by a player who is clearly best on it.
                val z = (metaZ[c.id] ?: 0.0).coerceIn(-2.5, 2.5)
                v += k * Draft.META_PICK * z * (1.0 - 0.4 * phase)
                if (z < -1.0 && comfortOf[team][i](c) < 85.0) v -= k * 0.5 * (-1.0 - z)
                // Counter-pick: the lane opponent first, then the rest of their picks (worth more the later the pick).
                enemyBySlot[i]?.let { v += k * 1.6 * (1.0 + 0.3 * phase) * cv.score(c.id, it) }
                if (shown.isNotEmpty()) v += k * 0.9 * (1.0 + 0.3 * phase) * shown.sumOf { cv.score(c.id, it) } / shown.size
                if (picks[team].isNotEmpty()) v += k * 0.7 * picks[team].sumOf { cv.synergy(c.id, it) } / picks[team].size
                v += k * 0.5 * (cv.power(c.id) - 0.5)
                // Deny: what an enemy player still to pick is good on and wants is taken away from him.
                deny[c.id]?.let { v += k * Draft.DENY * it.first }
                // The role metas the patch notes announce (the bot lane's, each position's).
                v += k * Draft.ROLE_META * roleMeta(i, c)
                // A character of another position: worth less than one at home, the further from its own.
                if (!c.fits(t.lineupRoles[i])) v -= Draft.OFF_ROLE * (1.0 - fit(i, c))
                // Earlier games of the series: keep what won, move off what lost, deny, answer.
                val (sv, sn) = seriesPick(team, i, c)
                v += sv
                val (hv, hn) = blindPick(team, i, c)
                v += hv
                v += rng.next() * 0.45
                if (v > best) { best = v; bc = c; bi = i; bn = if (sv > 0.45) sn else hn }
            }
        }
        if (bc == null) {
            bi = open[team][0]
            bc = t.characters.filter { legal(team, false, it.id) }.maxByOrNull { patch.charMeta[it.id] ?: 0.0 } ?: exhausted(team)
        }
        if (bc != null) {
            place(team, bi, bc.id)
            val at = order.size - 1
            bn?.let { notes.add("$at|$it") }
            // The player lost the last game on another character still open to them: a switch.
            val prev = intel.lastChar[team][lineups[team][bi].id]
            if (intel.games > 0 && intel.lastWinner != team && prev != null && prev != bc.id && legal(team, false, prev) &&
                t.charIndex[prev]?.let { seriesPick(team, bi, it).first < -0.25 } == true) notes.add(DraftNotes.encode(at, "ps", 0, prev))
        }
        step++
    }

    /** Per-team agent choice (Valorant): each player takes his best available preferred agent. */
    fun autoTeam(s: Int) {
        if (t.id == "valorant" && mapId.isNotEmpty()) { mapTeam(s); return }
        val taken = HashSet(picks[s])
        val board = boards?.get(s)
        if (board != null && t.isMoba) for (id in board.choices(emptyList())) {
            val ch = t.charIndex[id] ?: continue
            if (id in locked[s] || id in taken) continue
            val slot = open[s].firstOrNull { ch.fits(t.lineupRoles[it]) } ?: open[s].firstOrNull { plays(it, ch) }
                ?: open[s].firstOrNull()?.takeIf { id == board.flex } ?: continue
            taken.add(id)
            place(s,slot,id)
        }
        lineups[s].indices.filter { it in open[s] }.sortedBy { (it * 7919 + s * 31 + step) % 11 }.forEach { i ->
            val c = prefs[s][i].firstOrNull { it.id !in taken && it.id !in locked[s] } ?: t.characters.firstOrNull { it.id !in taken && it.id !in locked[s] } ?: t.characters.first { it.id !in taken }
            taken.add(c.id)
            place(s, i, c.id)
        }
    }

    /**
     * VALORANT: each player's agent for this map. A player weighs their own agent pool (comfort), the patch,
     * the agents the map's compositions are built around, what worked in the team's scrims, and a little
     * game-to-game variety; the flex player picks last and fills the class the map asks for, or the one the
     * composition still lacks (always a controller and an initiator).
     */
    private fun mapTeam(s: Int) {
        val taken = HashSet(picks[s])
        val bonus = scrimBonus?.getOrNull(s)
        // Reserve the named agents before the remaining slots choose.
        for (i in open[s].toList()) {
            val id=calls?.get(s)?.get("agent/$mapId/$i") ?: continue
            val c=t.charIndex[id] ?: continue
            if (id in taken || id in locked[s] || !(t.lineupRoles[i].id=="flex" || plays(i, c))) continue
            taken.add(id)
            place(s,i,id)
        }
        val flexCls = dev.uem.em.titles.MapMeta.flexClass(mapId)
        val order = lineups[s].indices.filter { it in open[s] }.sortedBy { if (t.lineupRoles.getOrNull(it)?.id == "flex") 1 else 0 }
        for (i in order) {
            val role = t.lineupRoles.getOrNull(i) ?: continue
            val flex = role.id == "flex"
            val have = picks[s].mapNotNull { t.charIndex[it]?.cls }.toSet()
            val cf = comfortOf[s][i]
            val c = t.characters.filter { it.id !in taken && it.id !in locked[s] && (flex || lanes.plays(it, role)) }.maxByOrNull { c ->
                cf(c) / 100 * 1.1 + (patch.charMeta[c.id] ?: 0.0) / 10 * 0.8 + dev.uem.em.titles.MapMeta.fit(mapId, c.id) + (bonus?.get(c.id) ?: 0.0) * 0.5 -
                    (if (flex || c.fits(role)) 0.0 else Draft.OFF_ROLE * (1.0 - lanes.of(c, role))) +
                    (if (flex && c.cls == flexCls) 0.2 else 0.0) + (if (flex && c.cls in setOf("Controller", "Initiator") && c.cls !in have) 0.6 else 0.0) +
                    rng.float(0.0, 0.08)
            } ?: t.characters.firstOrNull { it.id !in taken } ?: continue
            taken.add(c.id)
            place(s, i, c.id)
        }
    }

    /** Valorant: set one player's agent (unique within the team). */
    fun setAgent(s: Int, idx: Int, id: String): Boolean {
        if (picks[s].contains(id)) return false
        lineups[s][idx].id.let { pid -> assign[s][pid]?.let { old -> picks[s].remove(old); picked.remove(old) } }
        picks[s].add(id); assign[s][lineups[s][idx].id] = id; open[s].remove(idx)
        return true
    }

    fun runAll(): Draft.Result {
        if (none) return result()
        if (!sequential) { autoTeam(0); autoTeam(1); return result() }
        var guard = 0
        while (!done && guard++ < 200) aiStep()
        // Anyone left without a pick (short drafts) takes the best legal option.
        for (s in 0..1) for (i in open[s].toList()) {
            val c = prefs[s][i].firstOrNull { legal(s, false, it.id) } ?: t.characters.firstOrNull { legal(s, false, it.id) } ?: exhausted(s) ?: continue
            place(s, i, c.id)
        }
        return result()
    }

    /** The Fearless pool is used up (a very long series): champions locked by earlier games come back, best meta first. */
    private fun exhausted(team: Int): CharDef? =
        t.characters.filter { it.id !in (if (blind) picks[team] else picked) && it.id !in banned }.maxByOrNull { patch.charMeta[it.id] ?: 0.0 }

    fun result() = Draft.Result(picks, bans, assign, firstPick, order, notes + dropNotes())
}
