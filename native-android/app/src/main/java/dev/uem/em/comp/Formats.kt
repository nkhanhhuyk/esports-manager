package dev.uem.em.comp

import dev.uem.em.core.Rng
import dev.uem.em.model.Competition
import dev.uem.em.model.EventFormat
import dev.uem.em.model.FormatChange
import dev.uem.em.model.League
import dev.uem.em.model.Message
import dev.uem.em.model.News
import dev.uem.em.model.Stage
import dev.uem.em.model.StageType
import dev.uem.em.model.TitleFormat
import dev.uem.em.model.World
import dev.uem.em.titles.Catalogue
import dev.uem.em.titles.TitleDef
import kotlin.math.ceil
import kotlin.math.ln
import kotlin.math.roundToInt

/**
 * Competition formats that evolve (LoL, MLBB, HoK, Wild Rift): how many seeds each league has at First
 * Stand, MSI and Worlds (reviewed on the regions' international results), play-ins before the main
 * events (a two-team decider, a four-team group, eight teams in groups then a knockout, a sixteen-team
 * Swiss, a straight knockout), main-stage formats (Swiss or groups, single or double elimination),
 * best-of lengths, Worlds places by playoff placings or by circuit points, the mid-season champion's
 * direct place, regional finals, the best-of-the-rest invitational, and promotion / relegation versus
 * franchising. Nothing changes mid-season: changes come only with a major patch (after the world
 * championship), at most once every two seasons and not every time, and apply from the next season.
 * Every change is announced in the patch notes and the news, and discussed on social media.
 */
object Formats {
    val TITLES = setOf("lol", "mlbb", "hok", "wildrift")
    val KEYS = listOf("fs", "msi", "worlds")

    fun applies(titleId: String) = titleId in TITLES
    fun of(w: World, titleId: String): TitleFormat = w.formats.getOrPut(titleId) { TitleFormat(titleId) }
    fun event(w: World, titleId: String, key: String): EventFormat? = w.formats[titleId]?.events?.get(key)

    fun tier1(w: World, titleId: String): List<League> = w.leagues.filter { it.titleId == titleId && it.tier == 1 && it.until == 0 }.sortedByDescending { Season.leagueStrength(it) }

    /** An event's short name in a game (MSC, M-Series, KIC...). */
    fun eventName(titleId: String, key: String): String = Season.REAL_EVENTS[titleId]?.get(key)?.second ?: when (key) { "fs" -> "First Stand"; "msi" -> "MSI"; Wildcard.KEY -> "IWC"; else -> "Worlds" }

    // ------------------------------------------------------------------ seeds

    /** The calendar's allocation before any change: First Stand split 1 winners (and runners-up), MSI split 2, Worlds by league strength. */
    fun defaultSeeds(titleId: String, key: String, tier1: List<League>): IntArray {
        val lol = titleId == "lol"
        return when (key) {
            "fs" -> IntArray(tier1.size) { i -> if (i >= 8) 0 else if (lol) (if (tier1[i].short in setOf("LCK", "LPL")) 2 else 1) else if (tier1.size <= 3 || i < 2) 2 else 1 }
            "msi" -> IntArray(tier1.size) { i -> if (lol) (if (tier1[i].short != "CBLOL") 2 else 1) else if (tier1.size <= 2 || i < 2 || tier1.size <= 4) 2 else 1 }
            else -> {
                val target = maxOf(4, minOf(16, tier1.size * 4))
                val s = Season.allocate(tier1.map { Season.leagueStrength(it) }, if (lol && target >= 8) target - 2 else target, 4)
                IntArray(tier1.size) { minOf(s[it], tier1[it].teamIds.size) }
            }
        }
    }

    /** Seeds per league (in [tier1] order) at an event this season. */
    fun seeds(w: World, titleId: String, key: String, tier1: List<League>, format: TitleFormat? = w.formats[titleId]): IntArray {
        val def = defaultSeeds(titleId, key, tier1)
        val tf = format ?: return fair(def, tier1, key)
        return fair(IntArray(tier1.size) { i -> (tf.seeds["$key:${tier1[i].id}"] ?: def[i]).coerceIn(0, tier1[i].teamIds.size) }, tier1, key)
    }

    /**
     * A new top league: one place at each international to start with, from the league with the most places when it has more
     * than one (the event keeps its size); from then on the two-year coefficient decides.
     */
    fun joins(w: World, league: League) {
        val tf = of(w, league.titleId)
        for (key in KEYS) {
            // Among the leagues with the most places, the lowest-ranked gives one.
            val donor = tf.rank.reversed().mapNotNull { w.leagues.getOrNull(it) }.filter { it.until == 0 && it.tier == 1 && it.id != league.id }
                .maxByOrNull { tf.seeds["$key:${it.id}"] ?: 0 }
            val have = donor?.let { tf.seeds["$key:${it.id}"] } ?: 0
            if (donor != null && have > 1) tf.seeds["$key:${donor.id}"] = have - 1
            tf.seeds["$key:${league.id}"] = 1
        }
        tf.rank = tf.rank + league.id
    }

    /** Most seeds a league can hold at an event (world championship: half its clubs, one more for a play-in seed). */
    fun cap(key: String, l: League): Int = when (key) { "fs" -> 2; "msi" -> minOf(3, maxOf(1, l.teamIds.size / 3)); else -> minOf(6, maxOf(1, l.teamIds.size / 2 + 1)) }

    /**
     * Fair seeds: the leagues at an event are at most three seeds apart (stronger leagues may have more, never far more;
     * three since 22 Dec 2026, when the owner asked for allocations such as four, two and one from the coefficient).
     */
    fun isFair(s: IntArray): Boolean { val v = s.filter { it > 0 }; return v.isEmpty() || v.max() - v.min() <= 3 }

    /** Moves seeds from the league with the most (the weakest of them) to the one with the fewest (the strongest of them) until fair. */
    fun fair(s0: IntArray, tier1: List<League>, key: String): IntArray {
        val s = s0.copyOf()
        var guard = 0
        while (!isFair(s) && guard++ < 50) {
            val pos = s.indices.filter { s[it] > 0 }
            val hi = pos.filter { s[it] == pos.maxOf { j -> s[j] } }.last()
            val lo = pos.filter { s[it] == pos.minOf { j -> s[j] } && s[it] < cap(key, tier1[it]) }.firstOrNull() ?: break
            s[hi]--; s[lo]++
        }
        return s
    }

    /** Indices of [tier1] by recent international results, best first (leagues without results by strength). */
    fun rankIdx(w: World, titleId: String, tier1: List<League>): List<Int> {
        val order = w.formats[titleId]?.rank.orEmpty()
        return tier1.indices.sortedWith(compareBy<Int> { order.indexOf(tier1[it].id).let { r -> if (r < 0) 99 else r } }.thenBy { it })
    }

    /** Main-event seeds when [direct] places go straight in: every league's first seed (by rank), then second seeds, and so on. */
    fun mainSeeds(seeds: IntArray, rank: List<Int>, direct: Int): IntArray {
        val main = IntArray(seeds.size)
        var left = direct
        var level = 0
        while (left > 0 && level < 12) {
            for (i in rank) { if (left == 0) break; if (seeds[i] > level) { main[i]++; left-- } }
            level++
        }
        return main
    }

    /** World championship places decided directly (by playoff placings or the points table): 1 → 1, 2–3 → 2, 4+ → 4. */
    /**
     * Places a league's playoffs decide (the rest: its regional finals, or circuit points when it plays none). Two places:
     * the finalists. Three or more: all but one by playoff placement (finalists; then the third-place match; then the
     * semi-finalists; then the fifth- and seventh-place matches...) and the last one through the regional finals.
     */
    fun direct(places: Int) = if (places <= 2) places else places - 1

    /** Short form for qualification notes: "finalists qualify", "semi-finalists + fifth-place winner qualify"... */
    fun directShort(d: Int) = when (d) {
        0 -> "no playoff places"; 1 -> "champion qualifies"; 2 -> "finalists qualify"; 3 -> "finalists + third-place winner qualify"
        4 -> "semi-finalists qualify"; 5 -> "semi-finalists + fifth-place winner qualify"; else -> "top $d of the playoffs qualify"
    }

    /** "the finalists", "the finalists and the third-place match winner", "the four semi-finalists"... */
    fun directText(d: Int) = when (d) {
        0 -> "no playoff places"; 1 -> "the champion"; 2 -> "the two finalists"; 3 -> "the two finalists and the third-place match winner"
        4 -> "the four semi-finalists"; 5 -> "the four semi-finalists and the fifth-place match winner"; 6 -> "the semi-finalists and the fifth- and sixth-placed teams"
        else -> "the top $d of the playoffs (placement matches decide fifth to eighth)"
    }

    /** The mid-season champion qualifies directly for Worlds / its runner-up's region gets an extra seed. */
    fun winnerSpot(titleId: String, ef: EventFormat?) = ef?.winner?.takeIf { it >= 0 }?.let { it == 1 } ?: (titleId == "lol")
    fun runnerSeed(titleId: String, ef: EventFormat?) = ef?.runner?.takeIf { it >= 0 }?.let { it == 1 } ?: (titleId == "lol")

    /** Promotion and relegation for a top league: null = the calendar's default (only independent lower leagues other than its own division). */
    fun proRel(w: World, upper: League): Boolean? = w.formats[upper.titleId]?.proRel?.get(upper.id)

    /** Lower leagues that could send teams up: independent (not academy), at least four clubs. */
    fun independentLowers(w: World, upper: League): List<League> =
        w.leagues.filter { l -> l.tier == 2 && l.upperId == upper.id && !l.academy && l.teamIds.count { w.teams[it].parentId < 0 } >= 4 }.sortedByDescending { Season.leagueStrength(it) }

    /** Whether a league currently plays promotion / relegation. */
    fun hasProRel(w: World, upper: League): Boolean = when (proRel(w, upper)) {
        true -> independentLowers(w, upper).isNotEmpty()
        false -> false
        null -> independentLowers(w, upper).any { it.id != upper.lowerId }
    }

    /** The lower leagues in this season's promotion tournament. */
    fun promotionLowers(w: World, upper: League): List<League> = when (proRel(w, upper)) {
        true -> independentLowers(w, upper)
        false -> emptyList()
        null -> independentLowers(w, upper).filter { it.id != upper.lowerId }
    }

    // ------------------------------------------------------------------ stages

    private val ALL = listOf(0, 1, 2, 3, 4, 5, 6)

    private fun bracketDefault(key: String) = if (key == "msi") "double" else "single"

    /** The first stage an event plays by default with [n] teams. */
    private fun groupDefault(key: String, n: Int) = when (key) {
        "msi" -> if (n > 8) "groups" else "none"
        else -> if (n >= 16) "swiss" else if (n >= 7) "groups" else "none"
    }

    fun effGroup(key: String, ef: EventFormat?, n: Int) = ef?.group?.takeIf { it.isNotEmpty() } ?: groupDefault(key, n)
    fun effBracket(key: String, ef: EventFormat?) = ef?.bracket?.takeIf { it.isNotEmpty() } ?: bracketDefault(key)
    fun effBo(t: TitleDef, ef: EventFormat?) = ef?.bo?.takeIf { it > 0 } ?: t.formats.second.n
    fun effGroupBo(t: TitleDef, ef: EventFormat?) = ef?.groupBo?.takeIf { it > 0 } ?: t.formats.first.n

    /** A main event's stages under its format ([default] when the format was never changed). */
    fun mainStages(t: TitleDef, key: String, ef: EventFormat?, n: Int, start: Int, default: List<Stage>): List<Stage> {
        if (ef == null || (ef.group.isEmpty() && ef.bracket.isEmpty() && ef.bo == 0 && ef.groupBo == 0)) return default
        val gbo = effGroupBo(t, ef)
        val bo = effBo(t, ef)
        var group = effGroup(key, ef, n)
        if (group == "swiss" && (n < 8 || n % 2 == 1)) group = if (n >= 7) "groups" else "none"
        if (group == "groups" && n < 6) group = "none"
        var bracket = effBracket(key, ef)
        val out = ArrayList<Stage>()
        var ko = start
        var koN = n
        when (group) {
            "swiss" -> {
                val wins = if (n >= 16) 3 else 2
                val adv = if (n >= 16) 8 else 4
                out.add(Stage("Swiss Stage", StageType.SWISS, start, gbo, ALL, advance = adv, daysBetween = 1, swissWins = wins, swissLosses = wins))
                ko = start + 2 * wins + 3; koN = adv
            }
            "groups" -> {
                var g = maxOf(2, (n / 4.0).roundToInt())
                if (bracket == "double") g = minOf(g, 4)
                val per = ceil(n.toDouble() / g).toInt()
                val adv = if (bracket == "double") maxOf(1, 8 / g) else 2
                out.add(Stage("Group Stage", StageType.GROUPS, start, gbo, ALL, groups = g, advance = adv, daysBetween = 1))
                ko = start + per + 2; koN = adv * g
            }
        }
        if (bracket == "double" && koN > 8) bracket = "single"
        out.add(if (bracket == "double") Stage("Bracket Stage", StageType.DOUBLE_ELIM, ko, bo, listOf(5, 6), daysBetween = 2)
            else Stage("Knockout Stage", StageType.SINGLE_ELIM, ko, bo, listOf(5, 6), daysBetween = 3))
        return out
    }

    /** What a game calls its play-in: the M-Series and The International have a wildcard stage. */
    fun playInLabel(titleId: String) = when (titleId) { "mlbb" -> "Wildcard"; "dota2" -> "Wild Card"; else -> "Play-In" }

    /** A play-in's stages: [n] teams, the top [adv] go to the main event. */
    fun playInStages(t: TitleDef, kind: String, n: Int, adv: Int, start: Int): List<Stage> {
        val std = t.formats.first.n
        val po = t.formats.second.n
        val l = playInLabel(t.id)
        val k = when { kind == "decider" && n > 2 -> "knockout"; kind == "swiss16" && (n < 10 || n % 2 == 1) -> "group8"; kind == "group8" && n < 6 -> "group4"; else -> kind }
        return when (k) {
            "decider" -> listOf(Stage("$l Decider", StageType.SINGLE_ELIM, start, 5, ALL, daysBetween = 1))
            "group4" -> listOf(Stage("$l Group", StageType.GROUPS, start, std, ALL, groups = 1, advance = adv, daysBetween = 1))
            "group8" -> listOf(Stage("$l Groups", StageType.GROUPS, start, std, ALL, groups = 2, advance = 2, daysBetween = 1),
                Stage("$l Knockout", StageType.SINGLE_ELIM, start + ceil(n / 2.0).toInt() + 1, po, ALL, daysBetween = 1))
            "swiss16" -> listOf(Stage("$l Swiss", StageType.SWISS, start, std, ALL, advance = adv, daysBetween = 1))
            else -> listOf(Stage("$l Knockout", StageType.SINGLE_ELIM, start, po, ALL, daysBetween = 1))
        }
    }

    /**
     * Every game's world championship has a play-in (a wildcard in MLBB and Dota 2) by default; after that only the
     * game's reviews change it (major patches here, see [evolve]). LoL: a best-of-five decider for one place (the
     * regions of the First Stand and MSI winners send their extra seeds to it); MLBB, Honor of Kings, Wild Rift: a four-team group for
     * two places. The main event keeps its size: the play-in's extra teams are seeds given to the best-ranked leagues.
     * Applied once per save, when a season's calendar is drawn up (an older save: announced, from that season).
     */
    fun defaultWorldPlayIn(w: World, titleId: String, season: Int) {
        if (!applies(titleId)) return
        val tf = of(w, titleId)
        if (tf.worldPlayIn) { regrowWorldMain(w, titleId, season); return }
        val tier1 = tier1(w, titleId)
        if (tier1.size < 2) return
        tf.worldPlayIn = true
        tf.worldPlayInFix = true
        val ef = tf.events.getOrPut("worlds") { EventFormat() }
        if (ef.playIn.isNotEmpty()) return
        val t = Catalogue.get(titleId)
        val x = Ctx(w, t, tf, tier1, Rng.derive(w.seed, "default-playin", titleId), emptyMap())
        val n = x.mainSize("worlds")
        val (kind, p, a) = if (titleId == "lol") Triple("decider", 2, 1) else Triple("group4", 4, 2)
        // Teams beyond the main event's direct places: the extra mid-season seeds (LoL) play it, the rest are new seeds.
        val extra = (if (x.win("worlds")) 1 else 0) + (if (x.run("worlds")) 1 else 0)
        val need = (n - a) + p - extra - x.seedsOf("worlds").sum()
        val before = x.seedsOf("worlds")
        // The leagues take the extra seeds when they can; otherwise (every league at its most seeds) the main event
        // gives its last places to the play-in instead.
        val grown = if (need == 0) before else x.adjust("worlds", need)
        val size = if (grown != null) n else n - need
        if (grown != null && need != 0) x.set("worlds", grown)
        if (size - a < 4) return
        ef.playIn = kind; ef.playInAdvance = a; ef.size = size
        // An older save: announced like any format change (Rule changes, news).
        if (w.comps.any { it.titleId == titleId && it.season < season }) {
            val ev = eventName(titleId, "worlds")
            val label = playInLabel(titleId)
            val text = "$ev adds a ${label.lowercase()}: ${playInText(kind, p, a)}; the main event has $size places" + x.diff("worlds", before, x.seedsOf("worlds")).let { if (it.isEmpty()) "" else " (new seeds: $it)" }
            tf.log.add(FormatChange(season, w.day, "playin+", "worlds", text, "Every game's world championship now opens with a ${label.lowercase()} for the last places.",
                x.changed(before, x.seedsOf("worlds"), true), x.changed(before, x.seedsOf("worlds"), true), "$titleId-$season-pi", season, "effective"))
            w.news.add(dev.uem.em.model.News(w.day, "$ev adds a ${label.lowercase()}", "From $season: $text."))
        }
    }

    /**
     * Saves where the first default play-in took two main-event places (the leagues had no room for more seeds then):
     * the main event gets them back, as two more seeds for the play-in (announced).
     */
    private fun regrowWorldMain(w: World, titleId: String, season: Int) {
        val tf = of(w, titleId)
        if (tf.worldPlayInFix) return
        tf.worldPlayInFix = true
        val ef = tf.events["worlds"] ?: return
        if (ef.playIn.isEmpty() || ef.size !in 1 until 16) return
        if (tf.log.any { it.event == "worlds" && it.kind in setOf("shrink", "expand", "playin~", "pisize", "pidirect") }) return
        val tier1 = tier1(w, titleId)
        if (tier1.size < 2) return
        val x = Ctx(w, Catalogue.get(titleId), tf, tier1, Rng.derive(w.seed, "regrow-playin", titleId), emptyMap())
        val k = 16 - ef.size
        val before = x.seedsOf("worlds")
        val after = x.adjust("worlds", k) ?: return
        x.set("worlds", after)
        val n0 = ef.size
        ef.size = 16
        val ev = eventName(titleId, "worlds")
        val text = "$ev main event back to 16 teams (from $n0): the ${playInLabel(titleId).lowercase()} now adds seeds (${x.diff("worlds", before, after)})"
        tf.log.add(FormatChange(season, w.day, "expand", "worlds", text, "The play-in should bring more teams to the event, not take places from the main stage.", x.changed(before, after, true), x.changed(before, after, true), "$titleId-$season-pi2", season, "effective"))
        w.news.add(News(w.day, "$ev main event back to 16 teams", "From $season: $text."))
    }

    /**
     * VALORANT, Counter-Strike and Dota 2 (outside the evolving formats): whether this season's world championship
     * has its play-in / wild card. On by default; each new season there is a small chance the organiser drops it (or
     * brings it back), announced in the news and on the Rule changes tab.
     */
    /** A world championship's shape outside the evolving formats: main-event teams, and its play-in (teams, places through). */
    class WorldShape(val main: Int, val playIn: Boolean, val teams: Int, val adv: Int)

    /**
     * VALORANT, Counter-Strike and Dota 2: this season's world championship shape. The play-in is on by default; each
     * new season the organiser may review one thing (about one season in six): drop or bring back the play-in, two more
     * or fewer play-in teams, one more or one fewer through it, or a main event of 12, 16 or 20 teams. Announced in the
     * news and on the Rule changes tab.
     */
    fun simpleWorld(w: World, titleId: String, season: Int, defTeams: Int, defAdv: Int): WorldShape {
        val tf = of(w, titleId)
        val ef = tf.events.getOrPut("worlds") { EventFormat() }
        val label = playInLabel(titleId).lowercase()
        val ev = eventName(titleId, "worlds")
        fun shape() = WorldShape(ef.size.takeIf { it > 0 } ?: 16, ef.playIn.isNotEmpty(), ef.playInTeams.takeIf { it > 0 } ?: defTeams, ef.playInAdvance.takeIf { it > 0 } ?: defAdv)
        fun log(kind: String, text: String, why: String) {
            tf.log.add(FormatChange(season, w.day, kind, "worlds", text, why, id = "$titleId-$season-pi", effective = season, status = "effective"))
            w.news.add(News(w.day, text, "From $season: ${text.replaceFirstChar { it.lowercase() }}. $why"))
        }
        if (!tf.worldPlayIn) {
            tf.worldPlayIn = true; tf.worldPlayInFix = true
            ef.playIn = "group4"
            if (w.comps.any { it.titleId == titleId && it.season < season })
                log("playin+", "$ev adds a $label: the qualifiers' next teams play for the last places", "Every game's world championship now opens with a $label.")
            return shape()
        }
        if (tf.log.any { it.season == season && it.id == "$titleId-$season-pi" } || w.comps.none { it.titleId == titleId && it.season == season - 1 }) return shape()
        val rng = Rng.derive(w.seed, "world-review", titleId, season)
        if (!rng.chance(0.16)) return shape()
        val cur = shape()
        val opts = ArrayList<String>()
        opts.add("toggle")
        if (cur.playIn) { opts.add("teams"); opts.add("adv") }
        opts.add("main")
        when (rng.pick(opts)) {
            "toggle" -> {
                val on = ef.playIn.isEmpty()
                ef.playIn = if (on) "group4" else ""
                log(if (on) "playin+" else "playin-", if (on) "$ev brings back its $label" else "$ev drops its $label: every qualified team goes straight to the main event",
                    if (on) "More teams get a shot at the world stage." else "A shorter event with every qualified team in the main event.")
            }
            "teams" -> {
                val n = if (cur.teams >= 6) cur.teams - 2 else cur.teams + 2
                if (n <= cur.adv) return shape()
                ef.playInTeams = n
                log("pisize", "$ev $label: ${cur.teams} → $n teams for ${cur.adv} place${if (cur.adv > 1) "s" else ""}", if (n > cur.teams) "More of each region's teams get a shot through the $label." else "A shorter $label.")
            }
            "adv" -> {
                val a = if (cur.adv >= 3 || (cur.adv > 1 && rng.chance(0.5))) cur.adv - 1 else cur.adv + 1
                if (a < 1 || a >= cur.teams) return shape()
                ef.playInAdvance = a
                log("pidirect", "$ev: the $label sends ${cur.adv} → ${dev.uem.em.core.counted(a, "team")} to the main event (${cur.main - cur.adv} → ${cur.main - a} go straight in)",
                    if (a > cur.adv) "More of the main event's places are earned in the $label." else "More teams go straight to the main event.")
            }
            else -> {
                val m = when (cur.main) { 12 -> 16; 20 -> 16; else -> if (rng.chance(0.5)) 20 else 12 }
                ef.size = m
                log(if (m > cur.main) "expand" else "shrink", "$ev ${if (m > cur.main) "expands" else "shrinks"} from ${cur.main} to $m teams in the main event",
                    if (m > cur.main) "More of every region's teams at the world championship." else "Fewer, stronger teams at the world championship.")
            }
        }
        return shape()
    }

    /** A league's format: regular season ("drr" / "rr"), playoff format ("single", "double", "gauntlet"), playoff teams and best-of. */
    class LeagueFmt(val rs: String, val po: String, val teams: Int, val bo: Int) {
        fun code() = "$rs|$po|$teams|$bo"
        fun text(): String = "${if (rs == "drr") "double round robin" else "single round robin"}, then $teams-team ${when (po) { "double" -> "double elimination"; "gauntlet" -> "gauntlet"; else -> "single elimination" }} playoffs (Bo$bo)"
        companion object { fun parse(s: String): LeagueFmt? = s.split('|').takeIf { it.size == 4 }?.let { p -> LeagueFmt(p[0], p[1], p[2].toIntOrNull() ?: 6, p[3].toIntOrNull() ?: 5) } }
    }

    /** The calendar's league format before any review. */
    fun defaultLeagueFmt(t: TitleDef, l: League, size: Int): LeagueFmt = when {
        l.tier == 2 || size < 8 -> LeagueFmt("drr", "single", 4, t.formats.second.n)
        !t.isMoba -> LeagueFmt("drr", "double", 8, t.formats.second.n)
        else -> LeagueFmt("drr", "single", 6, t.formats.second.n)
    }

    /**
     * A league's format this season. Every game, every league: now and then (one top league in eight a season, lower
     * leagues less) its organiser changes one thing — single or double round robin, the playoffs' size (4, 6 or 8 teams),
     * their format (single or double elimination, or a gauntlet) or their best-of — announced in the news and on the
     * league's Rule changes tab.
     */
    fun leagueFormat(w: World, t: TitleDef, l: League, season: Int, size: Int): LeagueFmt {
        val tf = of(w, t.id)
        val def = defaultLeagueFmt(t, l, size)
        val cur = tf.leagueFmt[l.id]?.let { LeagueFmt.parse(it) } ?: def
        if (tf.log.any { it.season == season && it.kind == "leaguefmt" && l.id in it.leagues } || w.comps.none { it.leagueId == l.id && it.season == season - 1 }) return cur.fit(size)
        val rng = Rng.derive(w.seed, "league-format", l.id, season)
        if (!rng.chance(if (l.tier == 1) 0.12 else 0.06)) return cur.fit(size)
        val maxTeams = minOf(8, size - 2)
        val opts = ArrayList<String>()
        opts.add("rs"); opts.add("po"); opts.add("bo")
        if (maxTeams >= 6) opts.add("teams")
        val (next, what, why) = when (rng.pick(opts)) {
            "rs" -> { val rs = if (cur.rs == "drr") "rr" else "drr"; Triple(LeagueFmt(rs, cur.po, cur.teams, cur.bo), "regular season: ${if (cur.rs == "drr") "double" else "single"} → ${if (rs == "drr") "double" else "single"} round robin",
                if (rs == "drr") "Every team plays every other twice: fewer upsets decide the table." else "A shorter regular season leaves room for more events.") }
            "po" -> { val po = rng.pick(listOf("single", "double", "gauntlet").filter { it != cur.po }); val name = { p: String -> when (p) { "double" -> "double elimination"; "gauntlet" -> "a gauntlet"; else -> "single elimination" } }
                Triple(LeagueFmt(cur.rs, po, cur.teams, cur.bo), "playoffs: ${name(cur.po)} → ${name(po)}", when (po) { "gauntlet" -> "The regular season's top seeds wait at the top of the ladder."; "double" -> "One bad series no longer ends a season."; else -> "Every series is win or go home." }) }
            "teams" -> { val n = rng.pick(listOf(4, 6, 8).filter { it != cur.teams && it <= maxTeams }.ifEmpty { listOf(cur.teams) }); Triple(LeagueFmt(cur.rs, cur.po, n, cur.bo), "playoffs: ${cur.teams} → $n teams",
                if (n > cur.teams) "More teams stay in contention to the end of the regular season." else "Only the best of the regular season make the playoffs.") }
            else -> { val bo = if (cur.bo >= 5) 3 else 5; Triple(LeagueFmt(cur.rs, cur.po, cur.teams, bo), "playoff series: best of ${cur.bo} → best of $bo", if (bo > cur.bo) "Longer series: the better team wins more often." else "Shorter series: more room for upsets.") }
        }
        if (next.code() == cur.code()) return cur.fit(size)
        tf.leagueFmt[l.id] = next.code()
        val text = "${l.short} $what"
        tf.log.add(FormatChange(season, w.day, "leaguefmt", "league", text, why, listOf(l.id), emptyList(), "${t.id}-$season-L${l.id}", season, "effective"))
        w.news.add(News(w.day, text.replaceFirstChar { it.uppercase() }, "From $season: $text. $why", l.teamIds.take(12)))
        return next.fit(size)
    }

    private fun LeagueFmt.fit(size: Int) = LeagueFmt(rs, po, minOf(teams, maxOf(2, size)).let { if (po == "gauntlet") minOf(it, 6) else it }, bo)

    /** [total] places over [n] regions, best-ranked first, at most two apart (a little more for the best-ranked). */
    fun fairSplit(total: Int, n: Int): IntArray {
        if (n <= 0) return IntArray(0)
        val s = IntArray(n) { total / n }
        for (i in 0 until total % n) s[i]++
        // A small edge for the strongest regions while staying within two places.
        var i = n - 1
        while (i > 0 && s[0] + 1 - (s[i] - 1) <= 2 && s[i] > 1) { s[0]++; s[i]--; i-- }
        return s
    }

    /** Days a play-in takes before the main event starts. */
    fun playInDays(kind: String, n: Int): Int = when (kind) {
        "decider" -> if (n > 2) ceil(ln(n.toDouble()) / ln(2.0)).toInt() + 2 else 2
        "group4" -> n + 1
        "group8" -> ceil(n / 2.0).toInt() + 4
        "swiss16" -> 7
        else -> ceil(ln(maxOf(2, n).toDouble()) / ln(2.0)).toInt() + 2
    }

    /** Teams and places of a play-in kind: (teams, advance) options. */
    private fun playInShapes(kind: String): List<Pair<Int, Int>> = when (kind) {
        "decider" -> listOf(2 to 1)
        "group4" -> listOf(4 to 1, 4 to 2)
        "group8" -> listOf(8 to 2)
        "swiss16" -> listOf(16 to 8)
        else -> listOf(4 to 1, 8 to 2, 8 to 4)
    }

    private val PLAYIN_TEXT = mapOf("decider" to "a two-team decider for the last place", "group4" to "a four-team group", "group8" to "eight teams in two groups, then a knockout",
        "swiss16" to "a sixteen-team Swiss stage", "knockout" to "a straight knockout")

    fun playInText(kind: String, n: Int, adv: Int): String = "${PLAYIN_TEXT[kind] ?: kind} ($n teams, ${if (adv == 1) "the winner goes" else "the top $adv go"} to the main event)"

    /** A competition's stages in words: "Swiss Stage (Bo3, 3 wins) → Knockout Stage (single elimination, Bo5)". */
    fun stagesText(c: Competition): String = c.stages.joinToString(" → ") { s ->
        val bo = "Bo${s.bestOf}"
        when (s.type) {
            StageType.SWISS -> "${s.name} ($bo, ${s.swissWins} wins to advance)"
            StageType.GROUPS -> "${s.name} (${if (s.groups <= 1) "one group" else "${s.groups} groups"}, $bo, top ${s.advance}${if (s.groups > 1) " of each" else ""})"
            StageType.SINGLE_ELIM -> "${s.name} (single elimination, ${if (s.variant == dev.uem.em.mgmt.OpenCups.SHAPE) "first round Bo1, then " else ""}$bo)"
            StageType.DOUBLE_ELIM -> "${s.name} (double elimination, $bo)"
            StageType.RR -> "${s.name} (round robin, $bo)"
            StageType.DRR -> "${s.name} (double round robin, $bo)"
        }
    }

    // ------------------------------------------------------------------ the current structure in words

    /** Next season's international structure of a game, one line per event and rule. */
    fun summary(w: World, titleId: String): List<String> {
        if (!applies(titleId)) return emptyList()
        val tier1 = tier1(w, titleId)
        if (tier1.isEmpty()) return emptyList()
        val tf = w.formats[titleId]
        val t = Catalogue.get(titleId)
        val out = ArrayList<String>()
        for (key in KEYS) {
            val s = seeds(w, titleId, key, tier1)
            val ef = tf?.events?.get(key)
            val win = key == "worlds" && winnerSpot(titleId, ef)
            val run = key == "worlds" && runnerSeed(titleId, ef)
            val total = s.sum() + (if (win) 1 else 0) + (if (run) 1 else 0)
            val pi = ef?.playIn.orEmpty()
            val head = "${eventName(titleId, key)}: " + tier1.indices.filter { s[it] > 0 }.joinToString { "${tier1[it].short} ${s[it]}" } +
                (if (run) ", +1 for the ${eventName(titleId, "fs")} winner's region" else "") + (if (win) ", +1 for the ${eventName(titleId, "msi")} winner's region" else "")
            val size = if (pi.isNotEmpty() && ef != null && ef.size > 0) "main event ${ef.size} teams after a play-in — ${playInText(pi, total - ef.size + ef.playInAdvance, ef.playInAdvance)}" else "$total teams"
            val stage = "${effGroup(key, ef, if (pi.isNotEmpty() && ef != null && ef.size > 0) ef.size else total).let { if (it == "none") "straight to the bracket" else if (it == "swiss") "Swiss stage" else "group stage" }} (Bo${effGroupBo(t, ef)}), " +
                "${effBracket(key, ef)} elimination (Bo${effBo(t, ef)})"
            out.add("$head · $size · $stage")
        }
        val wef = tf?.events?.get("worlds")
        out.add("Worlds places: " + (if (wef?.qual == "points") "the best of each league on circuit points" else "the last split's playoffs (two places: the finalists; three or more: all but one by playoff placement — third-place, fifth-place matches — and the last through regional finals)") +
            (if (tf?.lastChance != false) "; other places through regional finals (the next six on circuit points)" else "; other places on circuit points"))
        out.add(if (tf?.invitational != false) "Best-of-the-rest invitational for teams that miss Worlds (2–4 per league on circuit points)" else "No best-of-the-rest invitational")
        for (l in tier1) out.add("${l.short}: " + if (hasProRel(w, l)) "promotion and relegation with ${promotionLowers(w, l).joinToString { it.short }}" else "franchised (no relegation)")
        return out
    }

    // ------------------------------------------------------------------ impact preview (read-only)

    /** About how many series a stage set plays with [n] teams (estimate for previews). */
    private fun estMatches(key: String, ef: EventFormat?, n: Int): Int {
        if (n < 2) return 0
        val g = effGroup(key, ef, n); val b = effBracket(key, ef)
        var m = 0; var ko = n
        when (g) {
            "swiss" -> { m += (n * (if (n >= 16) 33 else 10)) / (if (n >= 16) 16 else 8); ko = if (n >= 16) 8 else 4 }
            "groups" -> { val gs = maxOf(2, (n / 4.0).roundToInt()); val per = ceil(n.toDouble() / gs).toInt(); m += gs * per * (per - 1) / 2; ko = gs * 2 }
        }
        m += if (b == "double") 2 * ko - 1 else ko - 1
        return m
    }

    /** Teams at an event under a format: (main event, play-in). */
    private fun sizes(w: World, titleId: String, key: String, tier1: List<League>, tf: TitleFormat?): Pair<Int, Int> {
        val s = seeds(w, titleId, key, tier1, tf).sum()
        val ef = tf?.events?.get(key)
        val win = if (key == "worlds" && winnerSpot(titleId, ef)) 1 else 0
        val run = if (key == "worlds" && runnerSeed(titleId, ef)) 1 else 0
        if (ef != null && ef.playIn.isNotEmpty() && ef.size > 0) return ef.size to (s - (ef.size - ef.playInAdvance - win) + run)
        return (s + win + run) to 0
    }

    /**
     * Old vs proposed for an announced format, and — illustrative only — which teams today's points table would
     * move in or out of the Worlds places. Pure: nothing in the world changes.
     */
    fun preview(w: World, titleId: String, next: TitleFormat): List<String> {
        val cur = w.formats[titleId]
        val tier1 = tier1(w, titleId)
        val out = ArrayList<String>()
        for (key in KEYS) {
            val ev = eventName(titleId, key)
            val (ma, pa) = sizes(w, titleId, key, tier1, cur); val (mb, pb) = sizes(w, titleId, key, tier1, next)
            val ea = cur?.events?.get(key); val eb = next.events[key]
            val sa = seeds(w, titleId, key, tier1, cur); val sb = seeds(w, titleId, key, tier1, next)
            val lines = ArrayList<String>()
            if (ma != mb || pa != pb) lines.add("teams ${ma + pa} → ${mb + pb} (main event $ma → $mb, play-in $pa → $pb)")
            val moved = tier1.indices.filter { sa[it] != sb[it] }
            if (moved.isNotEmpty()) lines.add("seeds " + moved.joinToString { "${tier1[it].short} ${sa[it]} → ${sb[it]}" })
            if (effGroup(key, ea, ma) != effGroup(key, eb, mb) || effBracket(key, ea) != effBracket(key, eb)) lines.add("format ${effGroup(key, ea, ma)} + ${effBracket(key, ea)} → ${effGroup(key, eb, mb)} + ${effBracket(key, eb)}")
            if ((ea?.bo ?: 0) != (eb?.bo ?: 0) || (ea?.groupBo ?: 0) != (eb?.groupBo ?: 0)) lines.add("best-of: first stage Bo${effGroupBo(Catalogue.get(titleId), ea)} → Bo${effGroupBo(Catalogue.get(titleId), eb)}, bracket Bo${effBo(Catalogue.get(titleId), ea)} → Bo${effBo(Catalogue.get(titleId), eb)}")
            if ((ea?.playIn ?: "") != (eb?.playIn ?: "")) lines.add("play-in: ${ea?.playIn?.ifEmpty { null } ?: "none"} → ${eb?.playIn?.ifEmpty { null } ?: "none"}")
            if (key == "worlds" && (ea?.qual ?: "") != (eb?.qual ?: "")) lines.add("league places by ${if (ea?.qual == "points") "circuit points" else "playoff placings"} → by ${if (eb?.qual == "points") "circuit points" else "playoff placings"}")
            if (key == "worlds" && (winnerSpot(titleId, ea) != winnerSpot(titleId, eb) || runnerSeed(titleId, ea) != runnerSeed(titleId, eb))) lines.add("Extra seed for the ${eventName(titleId, "msi")} winner's region ${if (winnerSpot(titleId, ea)) "yes" else "no"} → ${if (winnerSpot(titleId, eb)) "yes" else "no"}, for the ${eventName(titleId, "fs")} winner's region ${if (runnerSeed(titleId, ea)) "yes" else "no"} → ${if (runnerSeed(titleId, eb)) "yes" else "no"}")
            if (lines.isNotEmpty()) out.add("$ev: " + lines.joinToString("; ") + " · about ${estMatches(key, ea, ma) + (if (pa > 1) pa else 0)} → ${estMatches(key, eb, mb) + (if (pb > 1) pb else 0)} series")
            if (key == "worlds" && moved.isNotEmpty()) {
                val pts = Progress.circuitPoints(w, w.season, titleId)
                for (i in moved) {
                    val order = tier1[i].teamIds.sortedByDescending { pts[it] ?: 0.0 }.map { w.teams[it].short }
                    val (lo, hi) = minOf(sa[i], sb[i]) to maxOf(sa[i], sb[i])
                    val who = order.subList(minOf(lo, order.size), minOf(hi, order.size))
                    if (who.isNotEmpty()) out.add("Illustrative (today's points table as if final): ${tier1[i].short} — ${who.joinToString()} would ${if (sb[i] > sa[i]) "gain" else "lose"} a Worlds place")
                }
            }
        }
        if (cur?.lastChance != next.lastChance) out.add("Regional finals: ${if (next.lastChance) "added" else "removed"}")
        if (cur?.invitational != next.invitational) out.add("Best-of-the-rest invitational: ${if (next.invitational) "added" else "removed"}")
        if (cur?.academyCup != next.academyCup) out.add("Continental Academy Champions League: ${if (next.academyCup) "added" else "removed"}")
        return out.ifEmpty { listOf("No structural difference from the current format.") }
    }

    // ------------------------------------------------------------------ results by region

    /**
     * How well each league's teams did at the internationals of [from]..[to]: the average of their finishing
     * positions (1 for a title, 0 for last; a team out in a play-in counts as last), weighted by event (First
     * Stand 0.7, MSI 1, Worlds 1.4). League id → (score, entries).
     */
    fun performance(w: World, titleId: String, from: Int, to: Int): Map<Int, Pair<Double, Int>> {
        val sum = HashMap<Int, Double>(); val wt = HashMap<Int, Double>(); val cnt = HashMap<Int, Int>()
        fun add(c: Competition, team: Int, score: Double, weight: Double) {
            val l = w.leagues.getOrNull(Coefficients.origin(w, c, team)) ?: return
            sum.merge(l.id, score * weight, Double::plus); wt.merge(l.id, weight, Double::plus); cnt.merge(l.id, 1, Int::plus)
        }
        for (c in w.comps) {
            if (c.titleId != titleId || c.season !in from..to || !c.done || c.placements.isEmpty()) continue
            val base = c.defKey.removePrefix("$titleId:")
            val key = base.removeSuffix(":playin")
            val weight = when (key) { "fs" -> 0.7; "msi" -> 1.0; "worlds" -> 1.4; else -> continue }
            if (base.endsWith(":playin")) {
                val adv = w.comps.firstOrNull { it.season == c.season && it.defKey == "$titleId:$key" }?.entrants?.firstOrNull { it.startsWith("qual:${c.id}:") }?.substringAfterLast(':')?.toIntOrNull() ?: 1
                for (tid in c.placements.drop(adv)) add(c, tid, 0.0, weight)
                continue
            }
            val n = c.placements.size
            c.placements.forEachIndexed { i, tid -> add(c, tid, 1.0 - i.toDouble() / maxOf(1, n - 1), weight) }
        }
        return sum.keys.associateWith { (sum[it]!! / wt[it]!!) to (cnt[it] ?: 0) }
    }

    private fun pct(score: Double) = "${((1 - score) * 100).roundToInt().coerceIn(1, 100)}%"

    /**
     * Each top league's standing at a format review: its teams' results at the internationals over the last two seasons
     * ([perf], the main part; 0.35 without enough of them), its strength now (its four best teams' rating against the
     * other top leagues', 0..1) and its prestige (titles and finals at the internationals over the last six seasons, the
     * world championship counting most, 0..1). Regions gain and lose places on it.
     */
    fun standing(w: World, titleId: String, tier1: List<League>, perf: Map<Int, Pair<Double, Int>>,
                 components: ((Int, Double, Double) -> Unit)? = null): Map<Int, Double> {
        if (tier1.isEmpty()) return emptyMap()
        val elo = tier1.associate { l -> l.id to (l.teamIds.map { w.teams[it] }.filter { it.active }.map { it.elo }.sortedDescending().take(4).takeIf { it.isNotEmpty() }?.average() ?: 1500.0) }
        val lo = elo.values.min(); val hi = elo.values.max()
        val titles = HashMap<Int, Double>()
        for (c in w.comps) {
            if (c.titleId != titleId || !c.done || c.season < w.season - 6 || c.placements.isEmpty()) continue
            val wgt = when (c.defKey.removePrefix("$titleId:")) { "worlds" -> 3.0; "msi" -> 2.0; "fs" -> 1.0; else -> continue }
            w.teams.getOrNull(c.placements[0])?.let { titles.merge(Coefficients.origin(w, c, it.id), wgt, Double::plus) }
            c.placements.getOrNull(1)?.let { w.teams.getOrNull(it) }?.let { titles.merge(Coefficients.origin(w, c, it.id), wgt * 0.4, Double::plus) }
        }
        val top = titles.values.maxOrNull()?.takeIf { it > 0 } ?: 1.0
        return tier1.associate { l ->
            val p = perf[l.id]?.takeIf { it.second >= 2 }?.first ?: 0.35
            val strength = if (hi > lo) (elo[l.id]!! - lo) / (hi - lo) else 0.5
            components?.invoke(l.id, strength, (titles[l.id] ?: 0.0) / top)
            l.id to (p + 0.2 * strength + 0.15 * (titles[l.id] ?: 0.0) / top)
        }
    }

    // ------------------------------------------------------------------ evolution (major patches)

    private class Ctx(val w: World, val t: TitleDef, val tf: TitleFormat, val tier1: List<League>, val rng: Rng, val perf: Map<Int, Pair<Double, Int>>,
                      val standing: Map<Int, Double> = emptyMap()) {
        val rank: List<Int> get() = rankIdx(w, t.id, tier1)
        fun seedsOf(key: String) = seeds(w, t.id, key, tier1)
        fun set(key: String, s: IntArray) { tier1.forEachIndexed { i, l -> tf.seeds["$key:${l.id}"] = s[i] } }
        fun ef(key: String) = tf.events.getOrPut(key) { EventFormat() }
        fun win(key: String) = key == "worlds" && winnerSpot(t.id, tf.events[key])
        fun run(key: String) = key == "worlds" && runnerSeed(t.id, tf.events[key])
        /** Teams in the main event. */
        fun mainSize(key: String): Int { val ef = tf.events[key]; return if (ef != null && ef.playIn.isNotEmpty() && ef.size > 0) ef.size else seedsOf(key).sum() + (if (win(key)) 1 else 0) + (if (run(key)) 1 else 0) }
        /** Play-in teams (0: none). */
        fun playInSize(key: String): Int { val ef = tf.events[key] ?: return 0; if (ef.playIn.isEmpty() || ef.size <= 0) return 0
            val direct = ef.size - ef.playInAdvance - (if (win(key)) 1 else 0); return seedsOf(key).sum() - direct + (if (run(key)) 1 else 0) }
        /** Add (delta > 0, best-ranked first) or remove (worst first) seeds; null if the leagues cannot take it. */
        fun adjust(key: String, delta: Int): IntArray? {
            val s = seedsOf(key).copyOf()
            var left = kotlin.math.abs(delta)
            var guard = 0
            while (left > 0 && guard++ < 40) {
                var moved = false
                for (i in if (delta > 0) rank else rank.reversed()) {
                    if (left == 0) break
                    // Never more than two seeds between leagues.
                    if (delta > 0 && s[i] < cap(key, tier1[i])) { s[i]++; if (isFair(s)) { left--; moved = true } else s[i]-- }
                    else if (delta < 0 && s[i] > 1) { s[i]--; if (isFair(s)) { left--; moved = true } else s[i]++ }
                }
                if (!moved) break
            }
            return if (left == 0) s else null
        }
        fun diff(key: String, before: IntArray, after: IntArray): String = tier1.indices.filter { before[it] != after[it] }.joinToString { "${tier1[it].short} ${before[it]} → ${after[it]}" }
        fun changed(before: IntArray, after: IntArray, up: Boolean) = tier1.indices.filter { if (up) after[it] > before[it] else after[it] < before[it] }.map { tier1[it].id }
    }

    /**
     * Major patch: a review of the game's competitions, at most once every two seasons and only some of the
     * time. One to three changes for next season, written to the log (news, inbox, social media read it).
     * [force] > 0 makes that many changes now (tests, the commissioner).
     */
    fun evolve(w: World, t: TitleDef, rng: Rng, force: Int = 0, ahead: Boolean? = null): List<String> {
        if (!applies(t.id)) return emptyList()
        val tier1 = tier1(w, t.id)
        if (tier1.size < 2) return emptyList()
        val tf = of(w, t.id)
        if (force <= 0) {
            if (tf.lastReview == 0) { tf.lastReview = if (w.firstSeason > 0) w.firstSeason else w.season; if (w.season - tf.lastReview < 2) return emptyList() }
            if (w.season - tf.lastReview < 2) return emptyList()
            if (!rng.chance(0.5)) return emptyList()
        }
        tf.lastReview = w.season
        val x = review(w, t, tf, tier1, rng)
        val kinds = arrayListOf<Pair<String, Double>>(
"size:worlds" to 1.1, "size:msi" to 0.9, "size:fs" to 0.5,
            "playin:worlds" to 1.6, "playin:msi" to 1.0, "stage:worlds" to 1.2, "stage:msi" to 0.9, "stage:fs" to 0.6,
            "pisize:worlds" to 0.9, "pisize:msi" to 0.4, "pidirect:worlds" to 0.8, "pidirect:msi" to 0.4,
            "bo:worlds" to 0.8, "bo:msi" to 0.6, "qual" to 0.8, "winner" to 0.4, "runner" to 0.4, "lcq" to 0.5, "dcgi" to 0.35, "prorel" to 1.0,
            "rfsize" to 0.5, "rfpick" to 0.5, "rfformat" to 0.5,
            "promofmt" to 0.5, "cacl" to 0.25,
        )
        // The scene keeps growing: a league expansion at most every three seasons; other league reforms (recognition,
        // association) are rarer still, at most one every five seasons. (Leagues join and part for reasons of their own: Unions.)
        if (tf.log.none { it.kind == "expandleague" && w.season - it.season < 3 }) kinds.add("expandleague" to 0.8)
        if (tf.log.none { it.kind in LEAGUE_KINDS && it.kind != "expandleague" && w.season - it.season < 5 }) { kinds.add("recognize" to 0.3); kinds.add("associate" to 0.2) }
        kinds.add("hostpolicy" to 0.3); kinds.add("allstar" to 0.2)
        val want = if (force > 0) force else rng.int(1, 3)
        // Most reforms apply from next season; some are announced a season further ahead (time to plan rosters and budgets).
        val longNotice = ahead ?: (force <= 0 && rng.chance(0.3))
        val effective = w.season + if (longNotice) 2 else 1
        val before = if (longNotice) snapshot(tf) else ""
        val made = ArrayList<FormatChange>()
        var guard = 0
        while (made.size < want && kinds.isNotEmpty() && guard++ < 40) {
            val k = rng.weighted(kinds) { it.second }
            kinds.remove(k)
            change(x, k.first, effective)?.let { made.add(it) }
        }
        if (made.isEmpty()) return emptyList()
        val n0 = tf.log.count { it.season == w.season }
        val ids = made.mapIndexed { i, _ -> "${t.id}-${w.season}-${n0 + i + 1}" }
        val logged = made.mapIndexed { i, c -> FormatChange(c.season, c.day, c.kind, c.event, (if (longNotice) "From $effective: " else "") + c.text, c.why, c.leagues, c.gain, ids[i], effective, "announced") }
        tf.log.addAll(logged)
        for (c in logged) if (c.kind in LEAGUE_KINDS) tf.pending.lastOrNull { it.kind == c.kind && it.ids.isEmpty() }?.ids = listOf(c.id)
        // Advance notice: the new format is stored and the current one restored until its season (league reforms are already pending).
        if (longNotice) {
            val formatIds = logged.filter { it.kind !in LEAGUE_KINDS }.map { it.id }
            if (formatIds.isNotEmpty()) {
                val after = snapshot(tf)
                restore(tf, before)
                tf.pending.add(dev.uem.em.model.PendingChange("format", effective, w.day, logged.filter { it.id in formatIds }.joinToString("; ") { it.text.removePrefix("From $effective: ") }, "", state = after, ids = formatIds))
            }
        }
        val head = "${t.short} competition changes for $effective"
        w.news.add(News(w.day, head, (if (longNotice) "Announced now, in effect from the $effective season: " else "In effect from next season: ") + made.joinToString(" ") { it.text + "." }))
        if (w.userOrg >= 0 && w.orgs[w.userOrg].teams.any { w.teams[it].titleId == t.id }) w.inbox.add(Message(w.day, "Competition office", head, logged.joinToString("\n\n") { "${it.text}. ${it.why}" }))
        return logged.map { "Competitions — ${it.text}" }
    }

    val LEAGUE_KINDS = setOf("expandleague", "merge", "split", "recognize", "associate") + Unions.KINDS

    private val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true; encodeDefaults = true }

    /** The structural part of a game's format as JSON (log, announcements and review dates left out). */
    private fun snapshot(tf: TitleFormat): String = json.encodeToString(TitleFormat.serializer(),
        TitleFormat(tf.titleId, HashMap(tf.events), HashMap(tf.seeds), tf.rank, HashMap(tf.proRel), tf.lastChance, tf.invitational, 0, ArrayList(), HashMap(tf.promo), tf.academyCup, ArrayList(), HashMap(tf.hosts), tf.allStar))

    private fun restore(tf: TitleFormat, state: String) {
        val s = json.decodeFromString(TitleFormat.serializer(), state)
        tf.events.clear(); tf.events.putAll(s.events)
        tf.seeds.clear(); tf.seeds.putAll(s.seeds)
        tf.rank = s.rank
        tf.proRel.clear(); tf.proRel.putAll(s.proRel)
        tf.lastChance = s.lastChance; tf.invitational = s.invitational
        tf.promo.clear(); tf.promo.putAll(s.promo)
        tf.academyCup = s.academyCup
        tf.hosts.clear(); tf.hosts.putAll(s.hosts)
        tf.allStar = s.allStar
    }

    /** The game's format as an announcement will make it (for the preview), or null. */
    fun pendingFormat(p: dev.uem.em.model.PendingChange): TitleFormat? = if (p.kind == "format" && p.state.isNotEmpty()) json.decodeFromString(TitleFormat.serializer(), p.state) else null

    /**
     * Before a season's calendar is drawn up: announcements for this season take effect (a new format, or a league
     * expanded, merged or split), and the season's log entries become effective. A league reform that can no
     * longer be carried out (a league too small or gone) is rejected, with the reason in the news.
     */
    fun applyPending(w: World, titleId: String, season: Int) {
        val tf = w.formats[titleId] ?: return
        // A new format first, then league reforms (so seeds a merger or split moves are not overwritten).
        for (p in tf.pending.sortedBy { if (it.kind == "format") 0 else 1 }) {
            if (p.status != "announced" || p.effective > season) continue
            val ok = when (p.kind) {
                "format" -> { restore(tf, p.state); true }
                else -> Leagues.apply(w, tf, p, season)
            }
            p.status = if (ok) "effective" else "rejected"
            for (c in tf.log) if (c.id in p.ids) c.status = p.status
            if (!ok) w.news.add(News(w.day, "${Catalogue.get(titleId).short} reform not carried out", "${p.text} — rejected: the leagues no longer meet the conditions it was announced under."))
            else if (p.effective > p.announced.let { dev.uem.em.core.Dates.year(it) }) w.news.add(News(w.day, "${Catalogue.get(titleId).short}: now in effect", p.text))
        }
        for (c in tf.log) if (c.status == "announced" && c.effective in 1..season && tf.pending.none { c.id in it.ids }) c.status = "effective"
    }

    /** Before changes: seeds written out (the calendar's allocation becomes explicit) and leagues ranked on recent results. */
    private fun review(w: World, t: TitleDef, tf: TitleFormat, tier1: List<League>, rng: Rng): Ctx {
        for (key in KEYS) { val s = seeds(w, t.id, key, tier1); tier1.forEachIndexed { i, l -> tf.seeds.putIfAbsent("$key:${l.id}", s[i]) } }
        val perf = performance(w, t.id, w.season - 1, w.season)
        // Results, strength and prestige, and a little of the game's following in the region.
        val st = standing(w, t.id, tier1, perf)
        tf.rank = tier1.sortedByDescending { l -> (st[l.id] ?: 0.35) + Season.leagueStrength(l) / 700.0 }.map { it.id }
        return Ctx(w, t, tf, tier1, rng, perf, st)
    }

    /**
     * One change of [kind] now ("playin:worlds", "stage:msi", "qual", "prorel", ...; see [evolve]), logged like
     * a major patch's. For tests and the commissioner; null when that change is not possible.
     */
    fun force(w: World, t: TitleDef, kind: String, rng: Rng): FormatChange? {
        if (!applies(t.id)) return null
        val tier1 = tier1(w, t.id)
        if (tier1.size < 2) return null
        val tf = of(w, t.id)
        val c = change(review(w, t, tf, tier1, rng), kind) ?: return null
        val ch = FormatChange(c.season, c.day, c.kind, c.event, c.text, c.why, c.leagues, c.gain, "${t.id}-${w.season}-${tf.log.count { it.season == w.season } + 1}", w.season + 1, "announced")
        tf.log.add(ch)
        if (ch.kind in LEAGUE_KINDS) tf.pending.lastOrNull { it.kind == ch.kind && it.ids.isEmpty() }?.ids = listOf(ch.id)
        return ch
    }

    private fun change(x: Ctx, kind: String, effective: Int = x.w.season + 1): FormatChange? {
        val w = x.w; val rng = x.rng
        val key = kind.substringAfter(':', "worlds")
        val ev = eventName(x.t.id, key)
        fun fc(k: String, text: String, why: String, leagues: List<Int> = emptyList(), gain: List<Int> = emptyList()) = FormatChange(w.season, w.day, k, key, text, why, leagues, gain)
        when (kind.substringBefore(':')) {
            // Seeds follow results: a league that clearly did better at the internationals than one with as many or more seeds takes a seed from it.
            "seeds" -> {
                val s = x.seedsOf(key)
                var best: Pair<Int, Int>? = null
                var gap = 0.0
                for (a in x.tier1.indices) for (b in x.tier1.indices) {
                    if (a == b) continue
                    // Both with results to go on; the standing adds their strength and prestige to the results.
                    if ((x.perf[x.tier1[a].id]?.second ?: 0) < 2 || (x.perf[x.tier1[b].id]?.second ?: 0) < 2) continue
                    val pa = x.standing[x.tier1[a].id] ?: continue
                    val pb = x.standing[x.tier1[b].id] ?: continue
                    if (pa - pb > 0.15 && s[a] <= s[b] && s[a] < cap(key, x.tier1[a]) && s[b] > 1 && pa - pb > gap) { gap = pa - pb; best = a to b }
                }
                val (a, b) = best ?: return null
                val after = s.copyOf().also { it[a]++; it[b]-- }
                if (!isFair(after)) return null
                x.set(key, after)
                val la = x.tier1[a]; val lb = x.tier1[b]
                return fc("seeds", "$ev seeds: ${la.short} ${s[a]} → ${after[a]}, ${lb.short} ${s[b]} → ${after[b]}",
                    "Over the last two seasons' internationals ${la.short} teams finished in the top ${pct(x.perf[la.id]!!.first)} on average, ${lb.short} teams in the top ${pct(x.perf[lb.id]!!.first)}" +
                        " (their teams' strength now and their titles of the last six seasons counted too).",
                    listOf(la.id, lb.id), listOf(la.id))
            }
            // Expansion or reduction of an event.
            "size" -> {
                val n = x.mainSize(key)
                val (lo, hi) = when (key) { "fs" -> 4 to 10; "msi" -> 6 to 16; else -> 8 to 24 }
                val step = if (key == "fs") 2 else rng.pick(listOf(2, 4))
                val grow = when { n + step > hi -> false; n - step < lo -> true; else -> rng.chance(0.55) }
                val before = x.seedsOf(key)
                val after = x.adjust(key, if (grow) step else -step) ?: return null
                x.set(key, after)
                x.tf.events[key]?.let { if (it.playIn.isNotEmpty() && it.size > 0) it.size += if (grow) step else -step }
                val m = x.mainSize(key)
                return fc(if (grow) "expand" else "shrink", "$ev ${if (grow) "expands" else "shrinks"} from $n to $m teams (${x.diff(key, before, after)})",
                    if (grow) "More regions' contenders get a stage; the extra places go to the leagues with the best recent results." else "Fewer, stronger teams: the places come off the leagues with the weakest recent results.",
                    x.changed(before, after, grow), if (grow) x.changed(before, after, true) else emptyList())
            }
            // Play-ins: added, removed or reshaped. The main event keeps its size; its lowest seeds move to the play-in.
            "playin" -> {
                val ef = x.ef(key)
                val win = if (x.win(key)) 1 else 0; val run = if (x.run(key)) 1 else 0
                val before = x.seedsOf(key)
                if (ef.playIn.isEmpty()) {
                    val n = x.mainSize(key)
                    val kinds = listOf("decider", "group4", "group8", "swiss16", "knockout").filter { key != "fs" || it in setOf("decider", "group4") }.filter { it != "swiss16" || n >= 16 }
                    for (k in rng.shuffle(kinds.toMutableList())) {
                        val (p, a) = rng.pick(playInShapes(k))
                        if (a >= n - win - 1) continue
                        val after = x.adjust(key, p - a) ?: continue
                        x.set(key, after)
                        ef.playIn = k; ef.playInAdvance = a; ef.size = n
                        return fc("playin+", "$ev adds a play-in: ${playInText(k, p, a)}; the main event keeps $n places" + (if (p - a > 0) " (new seeds: ${x.diff(key, before, after)})" else ""),
                            "The lowest seeds now have to earn their place in the main event${if (p - a > 0) ", and more teams get to travel" else ""}.", x.changed(before, after, true), x.changed(before, after, true))
                    }
                    return null
                }
                val p0 = x.playInSize(key)
                if (rng.chance(0.4)) {
                    val n = ef.size
                    val after = x.adjust(key, (n - win - run) - before.sum()) ?: return null
                    x.set(key, after)
                    val old = ef.playIn
                    ef.playIn = ""; ef.playInAdvance = 0; ef.size = 0
                    return fc("playin-", "$ev drops its play-in (${PLAYIN_TEXT[old] ?: old}); every seed goes straight to the $n-team main event" + x.diff(key, before, after).let { if (it.isEmpty()) "" else " ($it)" },
                        "Every qualified team plays the main event; the play-in's extra places are gone.", x.changed(before, after, false))
                }
                val n = ef.size
                for (k in rng.shuffle(listOf("decider", "group4", "group8", "swiss16", "knockout").filter { it != ef.playIn && (key != "fs" || it in setOf("decider", "group4")) && (it != "swiss16" || n >= 16) }.toMutableList())) {
                    val (p, a) = rng.pick(playInShapes(k))
                    if (a >= n - win - 1) continue
                    val delta = (p + n - a - win - run) - before.sum()
                    val after = if (delta == 0) before else x.adjust(key, delta) ?: continue
                    x.set(key, after)
                    val old = ef.playIn
                    ef.playIn = k; ef.playInAdvance = a
                    return fc("playin~", "$ev play-in: ${PLAYIN_TEXT[old] ?: old} ($p0 teams) becomes ${playInText(k, p, a)}" + x.diff(key, before, after).let { if (it.isEmpty()) "" else " ($it)" },
                        "A new route into the main event for the lower seeds.", x.changed(before, after, delta > 0) + x.changed(before, after, delta < 0), x.changed(before, after, true))
                }
                return null
            }
            // Play-in size: more (or fewer) seeds, all of them in the play-in; the main event keeps its places.
            "pisize" -> {
                val ef = x.tf.events[key]?.takeIf { it.playIn.isNotEmpty() && it.size > 0 } ?: return null
                val p0 = x.playInSize(key)
                val grow = when { p0 + 2 > 16 -> false; p0 - 2 <= ef.playInAdvance -> true; else -> rng.chance(0.55) }
                val before = x.seedsOf(key)
                val after = x.adjust(key, if (grow) 2 else -2) ?: return null
                x.set(key, after)
                val label = playInLabel(x.t.id).lowercase()
                return fc("pisize", "$ev $label: $p0 → ${x.playInSize(key)} teams for ${ef.playInAdvance} place${if (ef.playInAdvance > 1) "s" else ""} in the main event (${x.diff(key, before, after)})",
                    if (grow) "More of each region's teams get a shot at the main event through the $label." else "A shorter $label: fewer extra seeds.",
                    x.changed(before, after, grow), if (grow) x.changed(before, after, true) else emptyList())
            }
            // How many go through the play-in: the main event keeps its size, so it has one direct place fewer (or more).
            "pidirect" -> {
                val ef = x.tf.events[key]?.takeIf { it.playIn.isNotEmpty() && it.size > 0 } ?: return null
                val p = x.playInSize(key)
                val a = ef.playInAdvance
                val up = when { a + 1 >= p + 1 || a >= 8 || ef.size - (a + 1) < 4 -> false; a <= 1 -> true; else -> rng.chance(0.5) }
                if (!up && a <= 1) return null
                ef.playInAdvance = a + if (up) 1 else -1
                val label = playInLabel(x.t.id).lowercase()
                return fc("pidirect", "$ev: ${ef.size - a} → ${ef.size - ef.playInAdvance} teams straight into the main event, the $label ($p → ${x.playInSize(key)} teams) sends $a → ${ef.playInAdvance} on",
                    if (up) "More of the main event's places are earned in the $label." else "More teams go straight to the main event.")
            }
            // Main-stage format: Swiss ↔ groups, single ↔ double elimination.
            "stage" -> {
                val ef = x.ef(key)
                val n = x.mainSize(key)
                val g = effGroup(key, ef, n); val b = effBracket(key, ef)
                val opts = ArrayList<String>()
                if (n >= 8 && n % 2 == 0 && g != "swiss") opts.add("swiss")
                if (n >= 7 && g != "groups") opts.add("groups")
                if (n <= 8 && g != "none") opts.add("none")
                opts.add(if (b == "single") "double" else "single")
                val pick = rng.pick(opts)
                fun gText(v: String) = when (v) { "swiss" -> "a Swiss stage"; "groups" -> "a group stage"; else -> "no first stage" }
                return if (pick == "single" || pick == "double") {
                    ef.bracket = pick; if (ef.group.isEmpty()) ef.group = g
                    fc("bracket", "$ev bracket: ${b} → $pick elimination", if (pick == "double") "One bad series no longer ends a team's run before the final rounds." else "Every bracket series is win-or-go-home.")
                } else {
                    ef.group = pick; if (ef.bracket.isEmpty()) ef.bracket = b
                    fc("group", "$ev main stage: ${gText(g)} → ${gText(pick)}", when (pick) { "swiss" -> "Teams meet opponents with the same record; three wins to advance."; "groups" -> "Fixed groups, everyone plays everyone in their group."; else -> "Straight into the bracket." })
                }
            }
            // Series lengths.
            "bo" -> {
                val ef = x.ef(key)
                val t = x.t
                return if (rng.chance(0.5)) {
                    val old = effGroupBo(t, ef); val nb = if (old <= 1) 3 else 1
                    ef.groupBo = nb; if (ef.bracket.isEmpty()) ef.bracket = effBracket(key, ef)
                    fc("bo", "$ev first stage series: Bo$old → Bo$nb", if (nb == 1) "Faster, more chaotic group days." else "Longer series in the first stage: fewer upsets, more drafts.")
                } else {
                    val old = effBo(t, ef); val nb = if (old >= 5) 3 else 5
                    ef.bo = nb; if (ef.bracket.isEmpty()) ef.bracket = effBracket(key, ef)
                    fc("bo", "$ev bracket series: Bo$old → Bo$nb", if (nb == 5) "Every knockout series is a best of five." else "Shorter knockout series (the final keeps its length).")
                }
            }
            "qual" -> {
                val ef = x.ef("worlds")
                val next = rng.pick(listOf("placings", "points", "season").filter { it != ef.qual.ifEmpty { "placings" } })
                ef.qual = next
                return fc("qual", when (next) {
                    "points" -> "Worlds places from the leagues go to the best on circuit points over the whole season"
                    "season" -> "Worlds places from the leagues go to the best in the last split's regular season (the playoffs decide the title only)"
                    else -> "Worlds places from the leagues go back to the last split's playoff placings"
                }, when (next) { "points" -> "A whole year of results counts, not one playoff run."; "season" -> "Consistency over a whole split is rewarded."; else -> "Playoff runs and upsets decide who goes." })
            }
            // Regional finals: how many play, who, and in what format.
            "rfsize" -> {
                if (!x.tf.lastChance || x.tf.rfPick == "all") return null
                val cur = x.tf.rfTeams.takeIf { it > 0 } ?: 6
                val next = rng.pick(listOf(4, 6, 8).filter { it != cur })
                x.tf.rfTeams = next
                return fc("rfsize", "Regional finals: $cur → $next teams", if (next > cur) "More teams get a last chance at Worlds." else "A shorter last-chance event.")
            }
            "rfpick" -> {
                if (!x.tf.lastChance) return null
                val next = rng.pick(listOf("", "season", "all").filter { it != x.tf.rfPick })
                x.tf.rfPick = next
                return fc("rfpick", when (next) {
                    "season" -> "Regional finals: the teams just below the Worlds places in the last split's regular season play them"
                    "all" -> "Regional finals: every team of the league without a direct Worlds place plays them"
                    else -> "Regional finals: the next teams on circuit points play them"
                }, when (next) { "season" -> "The regular season counts for more."; "all" -> "Every club keeps a road to Worlds until the very end."; else -> "A whole season's results decide who gets the last chance." })
            }
            "rfformat" -> {
                if (!x.tf.lastChance) return null
                val next = rng.pick(listOf("", "single", "double", "gauntlet").filter { it != x.tf.rfFormat })
                x.tf.rfFormat = next
                return fc("rfformat", "Regional finals format: " + when (next) { "single" -> "single elimination"; "double" -> "double elimination"; "gauntlet" -> "a gauntlet (the lowest seeds play first, the winner climbs to the top seed)"; else -> "two groups, then a knockout" },
                    when (next) { "gauntlet" -> "The best-placed teams get the reward of waiting at the top of the ladder."; "double" -> "One bad series no longer ends a season."; else -> "A tighter last-chance event." })
            }
            "winner", "runner" -> {
                val ef = x.ef("worlds")
                val on = if (kind == "winner") x.win("worlds") else x.run("worlds")
                val before = x.seedsOf("worlds")
                val after = x.adjust("worlds", if (on) 1 else -1) ?: return null
                x.set("worlds", after)
                if (kind == "winner") ef.winner = if (on) 0 else 1 else ef.runner = if (on) 0 else 1
                val msi = eventName(x.t.id, "msi"); val fs = eventName(x.t.id, "fs")
                return if (kind == "winner") fc("winner", if (on) "No more extra Worlds seed for the $msi winner's region (${x.diff("worlds", before, after)})" else "The $msi winner's region gets an extra Worlds seed (${x.diff("worlds", before, after)})",
                    if (on) "Every Worlds place is earned in the leagues." else "Winning $msi earns the whole region a place.")
                else fc("runner", if (on) "No more extra Worlds seed for the $fs winner's region (${x.diff("worlds", before, after)})" else "The $fs winner's region gets an extra Worlds seed (${x.diff("worlds", before, after)})",
                    if (on) "Seeds come from the leagues only." else "The season's first international counts for the whole region.")
            }
            "lcq" -> {
                x.tf.lastChance = !x.tf.lastChance
                return fc("lcq", if (x.tf.lastChance) "Regional finals return: the Worlds places not decided by placings go to a last-chance qualifier of the next six teams on circuit points" else "Regional finals are scrapped: the remaining Worlds places go straight to the best on circuit points",
                    if (x.tf.lastChance) "One more chance for the teams that fell short in the playoffs." else "Fewer matches at the end of a long season.")
            }
            "dcgi" -> {
                x.tf.invitational = !x.tf.invitational
                val name = if (x.t.id == "lol") "the Demacia Cup Global Invitational" else "the ${x.t.short} Global Invitational"
                return fc("dcgi", if (x.tf.invitational) "Back next season: $name for the teams that miss Worlds" else "$name is cancelled", if (x.tf.invitational) "Teams that miss Worlds get an international stage." else "The calendar after Worlds gets lighter.")
            }
            "promofmt" -> {
                val l = x.tier1.filter { hasProRel(w, it) }.let { if (it.isEmpty()) null else rng.pick(it) } ?: return null
                val now = x.tf.promo[l.id] ?: "rr"
                val next = rng.pick(listOf("rr", "playoff", "survival").filter { it != now })
                x.tf.promo[l.id] = next
                return fc("promofmt", when (next) {
                    "playoff" -> "${l.short} promotion becomes playoffs: its bottom two against the lower leagues' best two, cross-seeded; the semi-final winners take the places"
                    "survival" -> "${l.short} promotion becomes a survival series: the last place goes down and the lower leagues' best comes up directly; the second-last plays the next-best in one series for the last place"
                    else -> "${l.short} promotion goes back to a round robin of the bottom two and the lower leagues' best" },
                    when (next) { "playoff" -> "Win-or-go-home series for a top-flight place."; "survival" -> "A clear rule at both ends of the table, and one series that decides everything."; else -> "Every candidate plays every other: fewer upsets." }, listOf(l.id))
            }
            "cacl" -> {
                x.tf.academyCup = !x.tf.academyCup
                return fc("cacl", if (x.tf.academyCup) "The Continental Academy Champions League returns: each academy league's top two after the season" else "The Continental Academy Champions League is discontinued",
                    if (x.tf.academyCup) "Academy prospects get international games against other regions." else "The academy calendar ends with the domestic leagues.")
            }
            "expandleague", "merge", "split", "recognize", "associate" -> return Leagues.propose(x.w, x.t, x.tf, x.tier1, kind, rng, effective)?.let { (text, why, leagues) -> fc(kind, text, why, leagues, if (kind == "associate") leagues.drop(1) else leagues.take(1)) }
            "hostpolicy" -> {
                val ev = rng.pick(listOf("worlds", "msi"))
                val now = x.tf.hosts[ev] ?: "rotation"
                val next = rng.pick(listOf("rotation", "champion", "fixed").filter { it != now })
                x.tf.hosts[ev] = next
                val name = eventName(x.t.id, ev)
                return FormatChange(w.season, w.day, "hostpolicy", ev, when (next) {
                    "champion" -> "$name hosting: the region of the last champion hosts the next edition"
                    "fixed" -> "$name hosting: a permanent home — the next host city keeps the event"
                    else -> "$name hosting: back to rotation across continents" },
                    when (next) { "champion" -> "Winning brings the event home: fans of the champion's region get the next one."; "fixed" -> "One home every year: lower costs and a venue built around the event."; else -> "Every continent gets its turn." })
            }
            "allstar" -> {
                x.tf.allStar = !x.tf.allStar
                return FormatChange(w.season, w.day, "allstar", "", if (x.tf.allStar) "The all-star event returns: every top league's all-stars (two per position) in a best-of-seven bracket" else "The all-star event is discontinued",
                    if (x.tf.allStar) "Regional pride with the best players of each league side by side." else "Players get their off-season back.")
            }
            // A league switches between promotion / relegation and franchising (rarely: not within three seasons of its last switch).
            "prorel" -> {
                val cands = x.tier1.filter { l -> independentLowers(w, l).isNotEmpty() && x.tf.log.none { it.kind.startsWith("prorel") && l.id in it.leagues && w.season - it.season < 3 } }
                val l = cands.randomOrNull(rng) ?: return null
                val open = hasProRel(w, l)
                if (!rng.chance(if (open) 0.6 else 0.5)) return null
                x.tf.proRel[l.id] = !open
                val lows = independentLowers(w, l)
                return if (open) fc("prorel-", "${l.short} becomes a franchised league: no more promotion or relegation with ${lows.joinToString { it.short }} from ${w.season + 1}",
                    "Clubs get a permanent place to invest in; this season's promotion tournament is the last.", listOf(l.id))
                else fc("prorel+", "${l.short} opens up: promotion and relegation with ${lows.joinToString { it.short }} from ${w.season + 1} (its bottom two against the lower leagues' best)",
                    "Every place has to be defended, and the lower leagues have something to play for.", listOf(l.id) + lows.map { it.id }, lows.map { it.id })
            }
        }
        return null
    }

    private fun <T> List<T>.randomOrNull(rng: Rng): T? = if (isEmpty()) null else rng.pick(this)
}
