package dev.uem.em.titles

import dev.uem.em.core.Rng
import dev.uem.em.model.World

/**
 * Role metas: how each position plays on the current patch — who the team's carry is (bot / gold /
 * farm lane, mid, top / EXP / clash, or the jungle), how junglers, supports, mid and top laners
 * play, and the pace of games. A title always has one option of each group. Patches shift them
 * ([World.roleMetas]); the match engine reads them: kill priority (who the team lets take the last
 * hit), farm share, ganks and roams, peel and front lines.
 */
object RoleMeta {
    /** Positions: the five lineup slots of every MOBA, by what they do. */
    const val TOP = "top"; const val JUNGLE = "jungle"; const val MID = "mid"; const val BOT = "bot"; const val SUPPORT = "support"

    class Option(val id: String, val group: String, val desc: String)

    val OPTIONS = listOf(
        Option("bot-carry", "carry", "Resources go to the bot-side carry: it takes the farm and most of the kills, the team plays for it."),
        Option("mid-carry", "carry", "The mid laner is the main carry: farm and kills go mid, the bot side plays a lower-economy role."),
        Option("top-carry", "carry", "Top-side carries are strong: the top laner gets jungle attention, farm and kills."),
        Option("jungle-carry", "carry", "Carry junglers: the jungler takes camps, waves and kills and scales into the main threat."),
        Option("jungle-gank", "jungle", "Junglers path for early ganks: more lane kills and pressure, less farm for themselves."),
        Option("jungle-farm", "jungle", "Junglers farm their camps and scale; fewer early ganks."),
        Option("jungle-control", "jungle", "Junglers play around vision and the neutral objectives."),
        Option("support-roam", "support", "Supports leave lane to roam with the jungler and mid; more pressure elsewhere, a lonelier carry."),
        Option("support-babysit", "support", "Supports stay with their carry and peel for them; carries die less and farm more safely."),
        Option("support-engage", "support", "Supports are frontline engagers who start the fights."),
        Option("mid-roam", "mid", "Mid laners shove and roam to the side lanes for kills."),
        Option("mid-control", "mid", "Mid laners hold the lane and control the river."),
        Option("mid-support", "mid", "Mid laners pick utility and control heroes that set up their teammates."),
        Option("top-tank", "top", "Top laners play tanks that soak damage and protect the team; fewer kills, fewer deaths."),
        Option("top-bruiser", "top", "Top laners play bruisers who duel in lane and join fights."),
        Option("top-split", "top", "Top laners split-push side lanes while the team groups elsewhere."),
        Option("early-skirmish", "pace", "Teams fight early and often: more early kills, shorter games."),
        Option("scaling", "pace", "Teams farm and scale for late fights: fewer early kills, longer games."),
        Option("objective-control", "pace", "Teams trade around neutral objectives rather than chase kills."),
        // What the bot-side carry plays (Gold lane, Farm lane, Dragon lane, safe lane).
        Option("bot-marksman", "bot", "Classic marksmen hold the bot side: ranged physical damage that grows with items, protected by the support."),
        Option("bot-mage", "bot", "Mage APC: mages are played in the bot-side carry slot for burst, poke and wave clear; magic items, fewer auto-attacks, strong mid game."),
        Option("bot-hypercarry", "bot", "Hyper-carries: marksmen who are weak early and decide the late game; the team protects their farm and plays for later fights."),
        Option("bot-lethality", "bot", "Lethality / early-burst marksmen: bot lanes look for kills from the first levels and snowball before the enemy carry scales."),
        Option("bot-bruiser", "bot", "Bruisers in the bot lane: melee fighters and duelists take the carry slot; bloody lanes, more kills and more deaths."),
        Option("bot-utility", "bot", "Utility carries: marksmen chosen for crowd control, range and vision rather than damage; the kills spread over the team."),
    )
    private val byId = OPTIONS.associateBy { it.id }
    val GROUPS = listOf("carry", "jungle", "support", "mid", "top", "pace", "bot")
    val GROUP_LABEL = mapOf("carry" to "Carry", "jungle" to "Jungle", "support" to "Support", "mid" to "Mid", "top" to "Top side", "pace" to "Pace", "bot" to "Bot lane")

    /** The meta each game starts in (roughly its real competitive meta). */
    private val DEFAULTS = mapOf(
        "lol" to listOf("bot-carry", "jungle-control", "support-engage", "mid-control", "top-tank", "objective-control", "bot-marksman"),
        "wildrift" to listOf("bot-carry", "jungle-gank", "support-engage", "mid-control", "top-bruiser", "early-skirmish", "bot-marksman"),
        "mlbb" to listOf("bot-carry", "jungle-farm", "support-roam", "mid-control", "top-tank", "early-skirmish", "bot-marksman"),
        "hok" to listOf("bot-carry", "jungle-farm", "support-roam", "mid-control", "top-tank", "objective-control", "bot-marksman"),
        "dota2" to listOf("bot-carry", "jungle-gank", "support-babysit", "mid-control", "top-tank", "scaling", "bot-hypercarry"),
    )

    /** Which position a role plays (top / EXP / Baron / Clash / pos 3 are "top"; Dota's pos 4 is the roaming "jungle" slot). */
    fun pos(roleId: String): String = when (roleId) {
        "top", "baron", "exp", "clash", "pos3" -> TOP
        "jungle", "pos4" -> JUNGLE
        "mid", "pos2" -> MID
        "bot", "dragon", "gold", "farm", "pos1", "adc", "marksman" -> BOT
        else -> SUPPORT
    }

    /** The position's name in this game. */
    fun posName(titleId: String, pos: String): String = when (titleId) {
        "mlbb" -> mapOf(TOP to "EXP lane", JUNGLE to "Jungle", MID to "Mid lane", BOT to "Gold lane", SUPPORT to "Roam")
        "hok" -> mapOf(TOP to "Clash lane", JUNGLE to "Jungle", MID to "Mid lane", BOT to "Farm lane", SUPPORT to "Roaming")
        "wildrift" -> mapOf(TOP to "Baron lane", JUNGLE to "Jungle", MID to "Mid lane", BOT to "Dragon lane", SUPPORT to "Support")
        "dota2" -> mapOf(TOP to "Offlane (pos 3)", JUNGLE to "Soft support (pos 4)", MID to "Mid (pos 2)", BOT to "Safe-lane carry (pos 1)", SUPPORT to "Hard support (pos 5)")
        else -> mapOf(TOP to "Top lane", JUNGLE to "Jungle", MID to "Mid lane", BOT to "Bot lane (ADC)", SUPPORT to "Support")
    }[pos] ?: pos

    /** The bot-side carry lane's short name in this game. */
    fun botLane(titleId: String) = when (titleId) { "mlbb" -> "Gold lane"; "hok" -> "Farm lane"; "wildrift" -> "Dragon lane"; "dota2" -> "Safe lane (pos 1)"; else -> "Bot lane" }

    /** A meta's name in this game ("Gold lane carry meta", "Soft support (pos 4) gank meta"). */
    fun label(titleId: String, id: String): String {
        val (who, what) = id.split('-', limit = 2).let { it[0] to it.getOrElse(1) { "" } }
        return when (id) {
            "bot-marksman" -> "${botLane(titleId)} marksman meta"
            "bot-mage" -> if (titleId == "dota2") "${botLane(titleId)} magic-damage carry meta" else "${botLane(titleId)} mage APC meta"
            "bot-hypercarry" -> "${botLane(titleId)} hyper-carry meta"
            "bot-lethality" -> "${botLane(titleId)} lethality / early-burst meta"
            "bot-bruiser" -> "${botLane(titleId)} bruiser meta"
            "bot-utility" -> "${botLane(titleId)} utility carry meta"
            "early-skirmish" -> "Early skirmish meta"
            "scaling" -> "Late-game scaling meta"
            "objective-control" -> "Objective control meta"
            else -> {
                val p = when (who) { "bot" -> BOT; "mid" -> MID; "top" -> TOP; "jungle" -> JUNGLE; else -> SUPPORT }
                val w = when (what) { "babysit" -> "babysit (lane protection)"; "split" -> "split-push"; else -> what }
                "${posName(titleId, p)} $w meta"
            }
        }
    }

    fun desc(id: String) = byId[id]?.desc ?: ""

    /** The metas in force for a game (one per group). */
    fun current(w: World?, titleId: String): List<String> {
        val base = DEFAULTS[titleId] ?: return emptyList()
        val set = w?.roleMetas?.get(titleId)?.split(',')?.filter { it.isNotBlank() }
        if (set.isNullOrEmpty()) return base
        return GROUPS.mapIndexed { i, g -> set.firstOrNull { byId[it]?.group == g } ?: base[i] }
    }

    fun has(w: World?, titleId: String, id: String) = id in current(w, titleId)

    /** What the bot-side carry plays under the current meta (marksman, mage, hyper-carry...). */
    fun bot(w: World?, titleId: String): String = current(w, titleId).getOrNull(6) ?: "bot-marksman"

    /** The top-lane metas in force: the top group's option, plus "top-carry" when the top side is the carry. */
    fun top(w: World?, titleId: String): String {
        val m = current(w, titleId)
        return listOfNotNull(m.getOrNull(4)?.takeIf { it.startsWith("top-") }, if (m.firstOrNull() == "top-carry") "top-carry" else null).joinToString(",")
    }

    /** Every role meta in force for the draft (carry, jungle, support, mid, top, pace; the bot lane is passed apart): see [posBias]. */
    fun drafting(w: World?, titleId: String): String = current(w, titleId).dropLast(1).joinToString(",")

    // Dota 2's classes: its initiators are the front line (an "offlane tank meta" drafts them), its strength cores the
    // fighters and its agility carries the marksmen; no hero matched a tank, fighter or marksman meta before.
    private val TANK = Regex("tank|guardian|vanguard|defender|initiator", RegexOption.IGNORE_CASE)
    private val ASSASSIN = Regex("assassin", RegexOption.IGNORE_CASE)
    private val ENCHANTER = Regex("support|enchanter|healer|catalyst", RegexOption.IGNORE_CASE)

    /**
     * How much the role metas in force ([metas]: options, comma-separated, as [drafting] gives them) favour [c] in
     * position [pos] (added to the draft's preference score; the bot slot takes [botBias]). Junglers: gankers (assassins,
     * fighters; early and pick styles), farmers (damage dealers who scale), control junglers (tanks, fighters; teamfight),
     * carry junglers. Supports: engage tanks, enchanters who babysit, roamers (early, pick). Mids: roaming assassins,
     * control mages (poke, teamfight), utility picks, carries. Top: [topBias]. The pace of games favours early, scaling or
     * teamfight characters in every position. What the patch notes announce is what teams draft.
     */
    fun posBias(metas: String, pos: String, c: CharDef): Double {
        if (metas.isEmpty()) return 0.0
        val m = metas.split(',')
        fun st(k: String) = ((c.styles[k] ?: 5.0) - 5.0) / 10.0
        val tank = isA(c, TANK); val enchanter = isA(c, ENCHANTER) && !tank; val assassin = isA(c, ASSASSIN); val mage = isA(c, MAGE)
        val mm = isA(c, MARKSMAN); val fighter = isA(c, FIGHTER) && !assassin
        val damage = !tank && !enchanter && (assassin || mage || mm || fighter)
        var v = 0.0
        when (pos) {
            JUNGLE -> {
                if ("jungle-gank" in m) v += (if (assassin || fighter) 0.12 else 0.0) + (st("early") + st("pick")) * 0.4
                if ("jungle-farm" in m) v += (if (damage) 0.1 else 0.0) + st("scaling") * 0.5
                if ("jungle-control" in m) v += (if (tank || fighter) 0.12 else 0.0) + st("teamfight") * 0.4
                if ("jungle-carry" in m) v += if (damage) 0.18 else if (tank) -0.12 else 0.0
            }
            SUPPORT -> {
                if ("support-engage" in m) v += if (tank) 0.24 else if (enchanter) -0.06 else 0.0
                if ("support-babysit" in m) v += if (enchanter) 0.24 else if (tank) -0.04 else 0.0
                // Roamers: tanks, fighters and assassins first, then the supports with the most early and pick strength,
                // mages and the rest less often. Before, no Honor of Kings support and a tenth to a sixth of the other
                // games' fitted this meta, so a roaming patch changed nothing in the drafts; now 12 % (Honor of Kings,
                // mostly enchanters) to 64 % of a support pool do, like the engage and babysitting metas (20-66 %).
                if ("support-roam" in m) v += (if (tank || assassin || fighter) 0.16 else if (enchanter) 0.13 else 0.05) + (st("early") + st("pick")) * 0.8
            }
            MID -> {
                if ("mid-roam" in m) v += (if (assassin) 0.16 else 0.0) + (st("early") + st("pick")) * 0.35
                if ("mid-control" in m) v += (if (mage) 0.12 else 0.0) + (st("poke") + st("teamfight")) * 0.3
                if ("mid-support" in m) v += if (enchanter || tank) 0.24 else if (mage) 0.04 + st("teamfight") * 0.3 else -0.05
                if ("mid-carry" in m) v += (if (damage) 0.12 else 0.0) + st("scaling") * 0.3
            }
            TOP -> v += topBias(metas, c)
        }
        if ("early-skirmish" in m) v += st("early") * 0.25
        if ("scaling" in m) v += st("scaling") * 0.25
        if ("objective-control" in m) v += st("teamfight") * 0.2
        return v
    }

    /**
     * Whether [c] is the kind of character the role meta in force asks for in position [pos] (tier lists, draft notes):
     * in a marksman bot-lane meta, the marksmen.
     */
    fun fitsMeta(metas: String, botMeta: String, pos: String, c: CharDef): Boolean =
        if (pos == BOT && botMeta == "bot-marksman") isA(c, MARKSMAN)
        else (if (pos == BOT) botBias(botMeta, c) else posBias(metas, pos, c) - posBias(metas.split(',').filter { it in PACE }.joinToString(","), pos, c)) >= 0.1
    private val PACE = setOf("early-skirmish", "scaling", "objective-control")
    /** Whether a meta is about the pace of games (it favours no position). */
    fun isPace(id: String) = id in PACE

    /** What the top laner drafts under the top metas: carries when the top side carries, tanks, bruisers or split-pushers by the top meta. */
    fun topBias(top: String, c: CharDef): Double {
        if (top.isEmpty()) return 0.0
        val tank = isA(c, TANK); val fighter = isA(c, FIGHTER); val carry = !tank && (fighter || isA(c, MARKSMAN) || isA(c, MAGE))
        var v = 0.0
        if ("top-carry" in top) v += if (carry) 0.22 else if (tank) -0.15 else 0.0
        else if ("top-tank" in top) v += if (tank) 0.12 else 0.0
        if ("top-bruiser" in top) v += if (fighter && !tank) 0.14 else 0.0
        if ("top-split" in top) v += if (fighter) 0.12 else 0.0
        return v
    }

    private val MAGE = Regex("mage|nuker|caster|spell", RegexOption.IGNORE_CASE)
    private val MARKSMAN = Regex("marksman|ranged|archer|shooter|hunter|agility carry", RegexOption.IGNORE_CASE)
    private val FIGHTER = Regex("fighter|bruiser|warrior|duelist|assassin|juggernaut|slayer|diver|strength core", RegexOption.IGNORE_CASE)
    // Asked for every candidate in every draft: worked out once per character.
    private val isACache = java.util.concurrent.ConcurrentHashMap<Regex, java.util.concurrent.ConcurrentHashMap<String, Boolean>>()
    private fun isA(c: CharDef, rx: Regex) = isACache.getOrPut(rx) { java.util.concurrent.ConcurrentHashMap() }
        .getOrPut("${c.id}|${c.cls}") { rx.containsMatchIn(c.cls) || c.classes.any { rx.containsMatchIn(it) } }

    /**
     * May [c] be drafted in the bot-side carry slot under [botMeta]? Mid-lane mages are in a mage APC meta,
     * top / mid fighters in a bruiser meta (on top of the characters the game lists for the lane).
     */
    fun botExtra(t: TitleDef, botMeta: String, c: CharDef): Boolean = when (botMeta) {
        "bot-mage" -> isA(c, MAGE) && t.lineupRoles.any { pos(it.id) == MID && c.fits(it) }
        "bot-bruiser" -> isA(c, FIGHTER) && t.lineupRoles.any { (pos(it.id) == TOP || pos(it.id) == MID) && c.fits(it) }
        else -> false
    }

    /** How much the bot-side meta favours [c] in the bot slot (added to the draft's preference score). */
    /**
     * How strongly a mage or bruiser bot meta pulls those classes into the carry slot (probe: UEM_BOT_SWITCH). Half the
     * first pull: once hybrids stopped taking the slot, the full pull switched 96-100 % of the bot laners of three of the
     * four MOBAs (comfort, bans and counters keep some marksmen in reality).
     */
    @JvmField var BOT_SWITCH = System.getenv("UEM_BOT_SWITCH")?.toDoubleOrNull() ?: 0.5

    fun botBias(botMeta: String, c: CharDef, titleId: String = ""): Double {
        val mm = isA(c, MARKSMAN); val mage = isA(c, MAGE); val fighter = isA(c, FIGHTER)
        fun st(k: String) = ((c.styles[k] ?: 5.0) - 5.0) / 10.0
        return when (botMeta) {
            // The bot slot's lists hold some mages and fighters too; in a marksman meta the marksmen come first (a
            // fifth to a quarter of bot picks were other classes without this).
            "bot-marksman" -> if (mm) 0.12 else 0.0
            // Mages first by their main class: hybrids with a mage side (a support or tank that is also a mage) counted
            // in full put Faramis, Nunu or Galio in the bot lane of a mage APC meta whenever the patch made them strong.
            // MLBB gold laners compete with mid for a smaller pool of mages.
            "bot-mage" -> when {
                mm -> -0.05
                !mage -> 0.0
                else -> (if (MAGE.containsMatchIn(c.cls)) 0.32 else 0.12) * BOT_SWITCH *
                    (if (titleId == "mlbb") 2.0 else 1.0)
            }
            "bot-hypercarry" -> (if (mm) 0.1 else 0.0) + st("scaling") * 0.8
            "bot-lethality" -> (if (mm) 0.1 else 0.0) + (st("early") + st("poke")) * 0.5
            "bot-bruiser" -> if (fighter && !mm) (if (FIGHTER.containsMatchIn(c.cls)) 0.3 else 0.12) * BOT_SWITCH else if (mm) -0.05 else 0.0
            "bot-utility" -> (if (mm) 0.1 else 0.0) + (st("teamfight") + st("poke")) * 0.4
            else -> 0.0
        }
    }

    /** The carry position under the current meta. */
    fun carry(w: World?, titleId: String): String = when (current(w, titleId).firstOrNull()) { "mid-carry" -> MID; "top-carry" -> TOP; "jungle-carry" -> JUNGLE; else -> BOT }

    /**
     * A hero's class family, for kill shares: what the hero is, wherever it plays. MOBAs: assassin, marksman (Dota 2's
     * agility carries), mage (intelligence nukers), fighter (warriors), tank, support (enchanters), and Dota 2's strength
     * cores, initiators and pushers; Valorant: duelist, initiator, controller, sentinel.
     */
    fun classFamily(cls: String): String = families.getOrPut(cls) { familyOf(cls) }

    /**
     * The class family a hero plays as in this position, for kill shares: its first class's, except in the bot-side carry
     * lane, where a hero listed first as an enchanter, a tank or a fighter who also has a damage dealer's class plays that
     * class. Senna and Seraphine are enchanters by their first class in LoL's data (the Wild Rift data lists Senna as a
     * marksman first); in the bot lane they are the team's marksman or mage, and teams play for them as they would for
     * any carry (since December 2026; the first class alone was used before).
     */
    fun playFamily(c: CharDef?, roleId: String): String {
        val first = classFamily(c?.cls ?: "")
        if (c == null || c.classes.size < 2 || first !in BOT_SWAP || pos(roleId) != BOT) return first
        val fams = c.classes.map { classFamily(it) }
        return BOT_DAMAGE.firstOrNull { it in fams } ?: first
    }
    private val BOT_SWAP = setOf("support", "tank", "fighter")
    private val BOT_DAMAGE = listOf("marksman", "mage", "assassin")
    private val families = java.util.concurrent.ConcurrentHashMap<String, String>()
    private fun familyOf(cls: String): String {
        val c = cls.lowercase()
        return when {
            "assassin" in c -> "assassin"
            Regex("marksman|sniper|carry").containsMatchIn(c) -> "marksman"
            Regex("mage|nuker").containsMatchIn(c) -> "mage"
            Regex("tank|guardian").containsMatchIn(c) -> "tank"
            Regex("support|enchanter|healer").containsMatchIn(c) -> "support"
            Regex("fighter|warrior|bruiser|juggernaut|diver|skirmisher").containsMatchIn(c) -> "fighter"
            "strength" in c -> "core" // Dota 2's strength cores: carries in the safe lane, front-liners in the offlane
            c.isBlank() -> "other"
            else -> c.substringBefore(' ')
        }
    }

    /**
     * How readily a hero of this class family takes the last hit (with its position's kill priority): damage dealers
     * most, Dota 2's strength cores nearly as much, fighters less, Dota 2's initiators and pushers less again, tanks
     * and enchanters least.
     */
    fun classKill(family: String): Double = when (family) {
        "assassin" -> 1.15; "marksman" -> CK_MM; "mage" -> CK_MAGE; "core" -> 0.92; "fighter" -> 0.82
        "initiator" -> 0.7; "pusher" -> 0.75; "tank" -> 0.42; "support" -> 0.48
        else -> 0.75
    }

    /**
     * Marksmen's and mages' readiness to take the last hit (tuning probes: UEM_CK_MM, UEM_CK_MAGE). A mage's burst
     * finishes heroes by itself (in LoL games with random heroes the full engine gave mages 1.24 times the average
     * kills and marksmen 1.03), and once drafts followed the patch meta, LoL's mid laners were mostly mages and out-killed
     * the bot carry. Teams play for their marksman: since December 2026 marksmen take the last hit more readily (1.2, was
     * 1.1) and mages less (0.8, was 1.0). 1.3 and 0.9 with a looser cap on the carry's share were tried first: the carry
     * then took 39% of the team's kills in HoK and Dota 2 (KillSpreadTest allows 38%).
     */
    @JvmField var CK_MM = System.getenv("UEM_CK_MM")?.toDoubleOrNull() ?: 1.2
    @JvmField var CK_MAGE = System.getenv("UEM_CK_MAGE")?.toDoubleOrNull() ?: 0.8

    /** Mid's kill priority against its usual value: 0.85 since December 2026, was 1 (tuning probe: UEM_MID_PRIO). */
    @JvmField var MID_PRIO = System.getenv("UEM_MID_PRIO")?.toDoubleOrNull() ?: 0.85

    /**
     * How much a team lets each position take the kill when it helped (1 = the carry). The usual
     * order: the bot-side carry, then mid, then the jungler and top, the support last.
     */
    fun killPriority(w: World?, titleId: String): Map<String, Double> {
        val m = current(w, titleId)
        // Dota 2 mids reach high levels first and burst heroes alone: the safe-lane carry is still given the kills.
        // MLBB and Honor of Kings junglers are carries too (assassins and fighters who farm first and finish fights).
        val p = hashMapOf(BOT to 1.0, MID to (if (titleId == "dota2") 0.5 else 0.7) * MID_PRIO, TOP to 0.58, JUNGLE to (if (titleId == "mlbb" || titleId == "hok") 0.82 else 0.56), SUPPORT to 0.1)
        val carry = carry(w, titleId)
        if (carry != BOT) { p[carry] = 1.0; p[BOT] = 0.7 }
        if ("jungle-farm" in m) p[JUNGLE] = p[JUNGLE]!! + 0.08
        if ("jungle-gank" in m) p[JUNGLE] = p[JUNGLE]!! - 0.06
        if ("support-roam" in m) p[SUPPORT] = 0.18
        if ("support-babysit" in m) p[SUPPORT] = 0.06
        if ("mid-support" in m) p[MID] = minOf(p[MID]!!, 0.45)
        if ("mid-roam" in m) p[MID] = p[MID]!! + 0.06
        if ("top-tank" in m && carry != TOP) p[TOP] = 0.42
        if ("top-split" in m) p[TOP] = p[TOP]!! + 0.1
        // What the bot-side carry plays.
        if ("bot-lethality" in m) p[BOT] = p[BOT]!! + 0.05
        if ("bot-bruiser" in m) p[BOT] = p[BOT]!! + 0.03
        if ("bot-utility" in m) { p[BOT] = p[BOT]!! * 0.88; p[SUPPORT] = p[SUPPORT]!! + 0.04 }
        return p
    }

    /** Income (farm share) per position under the meta. */
    fun farm(w: World?, titleId: String): Map<String, Float> {
        val m = current(w, titleId)
        val f = hashMapOf(BOT to 1f, MID to 1f, TOP to 1f, JUNGLE to 1f, SUPPORT to 1f)
        val carry = carry(w, titleId)
        f[carry] = f[carry]!! * 1.06f
        if (carry != BOT) f[BOT] = f[BOT]!! * 0.95f
        if ("jungle-farm" in m) f[JUNGLE] = f[JUNGLE]!! * 1.05f
        if ("jungle-gank" in m) f[JUNGLE] = f[JUNGLE]!! * 0.97f
        if ("mid-support" in m) f[MID] = f[MID]!! * 0.95f
        if ("top-split" in m) f[TOP] = f[TOP]!! * 1.04f
        if ("top-tank" in m) f[TOP] = f[TOP]!! * 0.97f
        if ("support-roam" in m) f[SUPPORT] = f[SUPPORT]!! * 1.03f
        if ("bot-hypercarry" in m) f[BOT] = f[BOT]!! * 1.05f
        if ("bot-mage" in m) f[BOT] = f[BOT]!! * 0.98f
        if ("bot-utility" in m) f[BOT] = f[BOT]!! * 0.97f
        return f
    }

    /**
     * A patch moves the meta: one or two groups change (one in a medium patch, sometimes none in a
     * minor one). [stars]: the patch's overpowered characters, which the meta often forms around: their position is
     * played the way that suits them. Returns the patch-note lines.
     */
    fun shift(w: World, t: TitleDef, kind: String, rng: Rng, stars: List<CharDef> = emptyList(), starRng: Rng = rng): List<String> {
        if (!t.isMoba || DEFAULTS[t.id] == null) return emptyList()
        val n = when (kind) { "major" -> rng.int(1, 2); "medium" -> if (rng.chance(0.55)) 1 else 0; else -> if (rng.chance(0.12)) 1 else 0 }
        val now = current(w, t.id).toMutableList()
        val out = ArrayList<String>()
        val theirs = HashSet<String>()
        for (c in stars) {
            if (theirs.size >= 2 || !starRng.chance(if (kind == "minor") 0.3 else 0.65)) continue
            val at = pos((t.lineupRoles.firstOrNull { it.id != "flex" && c.fits(it) } ?: continue).id)
            val g = when (at) { TOP -> "top"; JUNGLE -> "jungle"; MID -> "mid"; BOT -> "bot"; else -> "support" }
            val i = GROUPS.indexOf(g)
            fun pull(id: String) = if (at == BOT) botBias(id, c, t.id) else posBias(id, at, c)
            val best = OPTIONS.filter { it.group == g }.maxByOrNull { pull(it.id) } ?: continue
            if (g in theirs || best.id == now[i] || pull(best.id) < 0.1 || pull(best.id) < pull(now[i]) + 0.05) continue
            out.add("Meta — ${label(t.id, best.id)} (was ${label(t.id, now[i]).replaceFirstChar { it.lowercase() }}), built around ${c.name}: ${best.desc}")
            now[i] = best.id; theirs.add(g)
        }
        if (n == 0) { if (out.isNotEmpty()) w.roleMetas[t.id] = now.joinToString(","); return out }
        // The carry group changes least often: most metas keep the bot-side carry.
        val groups = rng.sample(GROUPS.filter { (it != "carry" || rng.chance(0.35)) && it !in theirs }, n)
        for (g in groups) {
            val i = GROUPS.indexOf(g)
            val opts = OPTIONS.filter { it.group == g && it.id != now[i] }
            if (opts.isEmpty()) continue
            // Carry metas drift back toward the bot side.
            // Bot-lane metas drift back toward marksmen (mage APC, bruiser and other bot lanes come and go).
            val next = if (g == "carry" && now[i] != "bot-carry" && rng.chance(0.55)) byId["bot-carry"]!!
                else if (g == "bot" && now[i] != "bot-marksman" && t.id != "dota2" && rng.chance(0.4)) byId["bot-marksman"]!! else rng.pick(opts)
            out.add("Meta — ${label(t.id, next.id)} (was ${label(t.id, now[i]).replaceFirstChar { it.lowercase() }}): ${next.desc}")
            now[i] = next.id
        }
        w.roleMetas[t.id] = now.joinToString(",")
        return out
    }
}
