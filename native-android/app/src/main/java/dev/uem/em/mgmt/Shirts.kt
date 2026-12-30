package dev.uem.em.mgmt

import dev.uem.em.core.Dates
import dev.uem.em.core.Rng
import dev.uem.em.core.clamp
import dev.uem.em.core.counted
import dev.uem.em.core.formatMoney
import dev.uem.em.core.ordinal
import dev.uem.em.data.GameData
import dev.uem.em.model.Message
import dev.uem.em.model.News
import dev.uem.em.model.Org
import dev.uem.em.model.Player
import dev.uem.em.model.Sponsor
import dev.uem.em.model.World
import dev.uem.em.ui.TeamColors
import kotlinx.serialization.Serializable
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * What a shirt looks like: a pattern in the second colour on the main one, sleeves, a collar, the colour of name and number, and where a company's name goes.
 * Kept in the save as a short text, like a crest ("v1|p=3|s=1|k=0|w=0|a=#C8102E|b=#111111|c=#FFFFFF").
 */
class Kit(var pattern: Int = 0, var sleeves: Int = 0, var collar: Int = 0, var place: Int = 0, var c1: String = "#1D4ED8", var c2: String = "#FFFFFF", var c3: String = "#F4C14E") {
    fun copy() = Kit(pattern, sleeves, collar, place, c1, c2, c3)
    fun encode() = "v1|p=$pattern|s=$sleeves|k=$collar|w=$place|a=$c1|b=$c2|c=$c3"
    override fun equals(other: Any?) = other is Kit && other.encode() == encode()
    override fun hashCode() = encode().hashCode()

    companion object {
        val PATTERNS = listOf("Plain", "Stripes", "Thin stripes", "Hoops", "Halves", "Sash", "Chest band", "Chevrons", "Fade", "Shards", "Circuit", "Checks")
        val SLEEVES = listOf("Like the body", "Second colour", "Third colour", "Striped", "Wide cuffs")
        val COLLARS = listOf("Round collar", "V-neck", "Polo collar", "Zip")
        val PLACES = listOf("Across the chest", "Small, on the chest", "On the sleeve")

        fun valid(s: String) = s.length == 7 && s[0] == '#' && s.drop(1).all { it.isDigit() || it.lowercaseChar() in 'a'..'f' }
        fun parse(s: String?): Kit? {
            if (s == null || !s.startsWith("v1|")) return null
            val kv = s.split('|').drop(1).mapNotNull { x -> x.indexOf('=').takeIf { it > 0 }?.let { x.substring(0, it) to x.substring(it + 1) } }.toMap()
            fun int(k: String, n: Int) = kv[k]?.toIntOrNull()?.takeIf { it in 0 until n } ?: 0
            fun col(k: String, def: String) = kv[k]?.takeIf { valid(it) } ?: def
            return Kit(int("p", PATTERNS.size), int("s", SLEEVES.size), int("k", COLLARS.size), int("w", PLACES.size), col("a", "#1D4ED8"), col("b", "#FFFFFF"), col("c", "#F4C14E"))
        }
    }
}

/** The shirt of one season of an organisation you run: its look, its price, and how it sells ([Shirts]). */
@Serializable
class Shirt(
    val season: Int,
    val orgId: Int,
    var kit: String,
    /** How it is made: index into [Shirts.CLOTHS]. */
    var cloth: Int = 1,
    var price: Double = 0.0,
    /** The company on it, "" for none. */
    var sponsor: String = "",
    /** The first batch: index into [Shirts.BATCHES]. */
    var batch: Int = 2,
    /** The staff order more when it is nearly sold out. */
    var again: Boolean = true,
    var status: Int = Shirts.DRAFT,
    /** The first day in the shops. */
    var from: Int = 0,
    /** What the supporters gave it, of 100. */
    var look: Int = 0,
    var made: Int = 0,
    var sold: Int = 0,
    /** A batch on its way, and the day it comes. */
    var coming: Int = 0,
    var comes: Int = 0,
    /** Shirts sold in each week since the first day. */
    val weeks: MutableList<Int> = ArrayList(),
    /** What it cost and brought in. */
    val book: MutableList<CupLine> = ArrayList(),
    /** Income of the weeks since the last day the month's books were made. */
    var open: Double = 0.0,
    /** Shirts with a player's name on the back. */
    val names: MutableMap<Int, Int> = HashMap(),
    /** The staff chose the design. */
    var staff: Boolean = false,
    /** Its place in the supporters' vote of the season, and among how many clubs. */
    var vote: Int = 0,
    var voters: Int = 0,
) {
    val left get() = made - sold
    val income get() = book.filter { it.sum > 0 }.sumOf { it.sum }
    val costs get() = -book.filter { it.sum < 0 }.sumOf { it.sum }
}

/**
 * This season's shirt. Every club has one: you design your own, once a season. How it sells depends on what supporters think of it (your colours, whether the name can be read,
 * how the colours go together, something new, the fashion of the year), on its price and cloth, on the company on it, and on the season: results, titles and the
 * players whose names people want on the back. It is made in batches: too few are gone in a month, too many end in the sale.
 *
 * Money: shirts are four tenths of what a club earns with merchandise. While yours is in the shops, that part of the income is what it really sells ([share], [month]).
 */
object Shirts {
    const val DRAFT = 0
    const val ON_SALE = 1
    const val OVER = 2
    const val FROM = "Club shop"
    private const val LEDGER = "shirts"

    /** The part of a club's merchandise that is shirts. */
    const val PART = 0.4
    /** A look that sells as well as any other ([rate]). */
    const val USUAL = 76

    /** How a shirt is made: what one costs, and what supporters find a fair price. */
    class Cloth(val name: String, val about: String, val cost: Double, val fair: Double)
    val CLOTHS = listOf(
        Cloth("Simple", "Cotton with a print. Cheap, and everybody can afford it.", 10.0, 40.0),
        Cloth("Sports shirt", "Light sports cloth, the crest sewn on.", 22.0, 65.0),
        Cloth("As the players wear it", "The shirt from the stage. Your most loyal supporters want it, others find it dear.", 42.0, 100.0),
    )
    /** The first batch, as a part of what the staff expect to sell in the season. */
    val BATCHES = listOf(.4 to "Careful", .7 to "A little less", 1.0 to "As expected", 1.4 to "Bold", 2.0 to "Very bold")
    /** What a company pays for its place, and what the place costs in sales. */
    private val PAYS = doubleArrayOf(2.5, 1.4, .8)
    private val LOSES = doubleArrayOf(.90, .96, .99)
    /** The day your staff bring out a shirt of their own if you have not. */
    fun latest(season: Int) = Dates.day(season, 1, 15)
    /** The supporters' vote on the shirts of the season. */
    fun voteDay(season: Int) = Dates.day(season, 2, 10)

    private fun e(o: Org) = ((0.4 + GameData.economy(o.region)) / 1.4).coerceIn(.4, 1.15)
    fun cost(o: Org, cloth: Int): Double = max(3.0, (CLOTHS[cloth].cost * e(o)).roundToInt().toDouble())
    fun fair(o: Org, cloth: Int): Double = five(CLOTHS[cloth].fair * e(o))
    private fun five(x: Double) = max(10.0, (x / 5).roundToInt() * 5.0)

    // ------------------------------------------------------------------ which shirt

    /** The season a new shirt is for: the next one once the season is over (22 November). */
    fun season(w: World): Int = if (w.day >= Dates.day(w.season, 11, 22)) w.season + 1 else w.season
    fun of(w: World, orgId: Int, season: Int): Shirt? = w.shirts.lastOrNull { it.orgId == orgId && it.season == season }
    /** Your shirt that is in the shops. */
    fun onSale(w: World, orgId: Int = w.userOrg): Shirt? = w.shirts.lastOrNull { it.orgId == orgId && it.status == ON_SALE }
    /** What you can design now: the draft of [season], a new one that begins with the staff's idea; null when that season's shirt is out. */
    fun draft(w: World): Shirt? {
        val o = w.orgs.getOrNull(w.userOrg) ?: return null
        val s = season(w)
        of(w, o.id, s)?.let { return if (it.status == DRAFT) it else null }
        return Shirt(s, o.id, design(w, o, s).encode(), price = fair(o, 1)).also { x -> x.sponsor = companies(w, o, s).firstOrNull()?.name.orEmpty(); w.shirts.add(x) }
    }
    /** What a club wears in a season: what you designed, or what its staff did. */
    fun kit(w: World, o: Org, season: Int): Kit = of(w, o.id, season)?.takeIf { it.status != DRAFT }?.let { Kit.parse(it.kit) } ?: design(w, o, season)
    /** The company on it. */
    fun company(w: World, o: Org, season: Int): String = of(w, o.id, season).let { s -> if (s != null && s.status != DRAFT) s.sponsor else if (season == w.season) companies(w, o, season).firstOrNull()?.name.orEmpty() else "" }
    /** Whose name can be on it: companies that pay your club that season, the best payer first. */
    fun companies(w: World, o: Org, season: Int): List<Sponsor> = o.sponsors.filter { it.untilSeason >= season && it.industry != "Naming rights" }.sortedByDescending { it.perMonth }

    /** What a club's own staff would bring out: its colours (now and then something quite different), a pattern it has worn before or one that is in fashion. */
    fun design(w: World, o: Org, season: Int): Kit {
        val house = Rng.derive(w.seed, "shirt-house", o.id, o.name); val r = Rng.derive(w.seed, "shirt", o.id, season)
        val c = TeamColors.of(o).map { it.uppercase() }; val f = fashion(w, season)
        val own = listOf(house.int(0, Kit.PATTERNS.size - 1), house.int(0, Kit.PATTERNS.size - 1))
        val pattern = when { r.chance(.35) -> own[r.int(0, 1)]; r.chance(.4) -> r.pick(f.patterns); else -> r.int(0, Kit.PATTERNS.size - 1) }
        val main = if (r.chance(.78)) 0 else 1
        // One club in six leaves its colours for a year.
        val bold = r.chance(.16)
        val c1 = if (bold) r.pick(BOLD.filter { b -> c.all { near(b, it) < .75 } }.ifEmpty { BOLD }) else c[main]
        val c2 = (if (bold) c[0] else c[1 - main]).let { x -> if (contrast(c1, x) < 1.35) c[2] else x }
        // The name and number in the club's third colour, or white or black when that cannot be read.
        val c3 = (listOf(c[2], c[1 - main]) + listOf("#FFFFFF", "#111111")).filter { it != c1 }.let { l -> l.firstOrNull { reads(it, c1, c2, pattern) >= 4.0 } ?: l.maxBy { reads(it, c1, c2, pattern) } }
        val sleeves = if (r.chance(.4)) 0 else if (r.chance(.4)) f.sleeves else r.int(0, Kit.SLEEVES.size - 1)
        return Kit(pattern, sleeves, if (r.chance(.4)) f.collar else r.int(0, Kit.COLLARS.size - 1), 0, c1, c2, c3)
    }

    private val BOLD = listOf("#111111", "#F8FAFC", "#F472B6", "#FACC15", "#22C55E", "#7C3AED", "#F97316", "#0EA5E9")

    // ------------------------------------------------------------------ what supporters think

    /** What people like in a season. [tone]: 0 dark shirts, 1 light ones, 2 bright colours. */
    class Fashion(val patterns: List<Int>, val collar: Int, val sleeves: Int, val tone: Int) {
        val says get() = "${patterns.joinToString(" and ") { if (it == 0) "plain shirts" else Kit.PATTERNS[it].lowercase() }}, ${NECKS[collar]}, ${ARMS[sleeves]} and ${TONES[tone]}"
    }
    fun fashion(w: World, season: Int): Fashion {
        val r = Rng.derive(w.seed, "fashion", season)
        val p = Kit.PATTERNS.indices.toMutableList().also { r.shuffle(it) }.take(2)
        return Fashion(p, r.int(0, Kit.COLLARS.size - 1), r.int(0, Kit.SLEEVES.size - 1), r.int(0, 2))
    }

    /** One thing supporters look at: points, and what they say. */
    class Part(val name: String, val got: Int, val of: Int, val says: String)
    class Look(val parts: List<Part>) { val total get() = parts.sumOf { it.got } }

    fun rate(w: World, o: Org, kit: Kit, season: Int): Look {
        val club = TeamColors.of(o)
        val out = ArrayList<Part>(5)
        // Your colours: the main colour counts most, and the club's own main colour more than its others.
        val weights = doubleArrayOf(1.0, .85, .6)
        val main = club.indices.maxBy { near(kit.c1, club[it]) * weights[it] }
        val second = club.indices.filter { it != main }.maxOf { near(kit.c2, club[it]) }
        val yours = (25 * (.65 * near(kit.c1, club[main]) * weights[main] + .35 * second)).roundToInt().coerceIn(0, 25)
        out += Part("Your colours", yours, 25, if (yours >= 20) "Everybody sees at once whose shirt it is." else if (yours >= 13) "It takes a second look to see whose shirt it is." else "Hardly anybody would guess that it is yours.")
        val c = reads(kit.c3, kit.c1, kit.c2, kit.pattern)
        val read = (20 * ((c - 1) / 6).coerceIn(0.0, 1.0).pow(.7)).roundToInt()
        out += Part("Name and number", read, 20, if (read >= 16) "Easy to read from the last row." else if (read >= 10) "Readable from the front rows." else "Nobody can read who it is.")
        // Two colours of the same darkness cannot be told apart; two loud ones of very different kinds fight.
        val together = contrast(kit.c1, kit.c2); val plain = kit.pattern == 0 && kit.sleeves in listOf(0, 2)
        var go = 15.0; if (!plain && together < 1.5) go -= 8 * (1.5 - together) / .5
        val clash = clash(kit.c1, kit.c2) || clash(kit.c1, kit.c3) && contrast(kit.c1, kit.c3) < 3; if (clash) go -= 7
        out += Part("Colours together", go.roundToInt().coerceIn(0, 15), 15, if (clash) "These colours fight each other." else if (go < 11) "The pattern can hardly be seen." else "The colours go well together.")
        val last = kit(w, o, season - 1)
        val fresh = 2 + (if (last.pattern != kit.pattern) 6 else 0) + (if (last.collar != kit.collar) 2 else 0) + (if (last.sleeves != kit.sleeves) 2 else 0) + (if (near(last.c1, kit.c1) < .7 || near(last.c2, kit.c2) < .7) 3 else 0)
        out += Part("Something new", fresh, 15, if (fresh >= 10) "Quite different from last year's." else if (fresh >= 6) "A little different from last year's." else "It could be last year's shirt.")
        val f = fashion(w, season); val l = lum(kit.c1); val s = sat(kit.c1)
        val tone = when (f.tone) { 0 -> l < .07; 1 -> l > .55; else -> s > .6 && l > .07 }
        val inn = (if (kit.pattern in f.patterns) 11 else 0) + (if (kit.collar == f.collar) 5 else 0) + (if (kit.sleeves == f.sleeves) 4 else 0) + (if (tone) 5 else 0)
        out += Part("In fashion", inn, 25, if (inn >= 16) "Just what people like this year." else if (inn >= 9) "It has something of what people like this year." else "Not what people like this year.")
        return Look(out)
    }

    private fun rgb(c: String): IntArray { val v = c.removePrefix("#").toIntOrNull(16) ?: 0x808080; return intArrayOf(v shr 16 and 255, v shr 8 and 255, v and 255) }
    /** How bright a colour is to the eye, 0 to 1 (linear light). */
    private fun lum(c: String): Double = rgb(c).map { x -> (x / 255.0).let { if (it <= .04045) it / 12.92 else ((it + .055) / 1.055).pow(2.4) } }.let { .2126 * it[0] + .7152 * it[1] + .0722 * it[2] }
    private fun sat(c: String): Double = rgb(c).let { x -> val a = x.max(); if (a == 0) 0.0 else (a - x.min()).toDouble() / a }
    private fun hue(c: String): Double {
        val (r, g, b) = rgb(c).map { it / 255.0 }; val a = maxOf(r, g, b); val d = a - minOf(r, g, b)
        if (d == 0.0) return 0.0
        return ((when (a) { r -> (g - b) / d; g -> 2 + (b - r) / d; else -> 4 + (r - g) / d }) * 60 + 360) % 360
    }
    /** The contrast of two colours, 1 (the same) to 21 (black and white). */
    fun contrast(a: String, b: String): Double { val x = lum(a) + .05; val y = lum(b) + .05; return max(x, y) / min(x, y) }
    /** How alike two colours are, 1 the same, 0 quite another. */
    private fun near(a: String, b: String): Double { val x = rgb(a); val y = rgb(b); return (1 - sqrt((0..2).sumOf { (x[it] - y[it]).toDouble().pow(2) }) / 200).coerceIn(0.0, 1.0) }
    private fun clash(a: String, b: String): Boolean {
        if (sat(a) < .55 || sat(b) < .55 || lum(a) < .04 || lum(b) < .04) return false
        val d = abs(hue(a) - hue(b)).let { min(it, 360 - it) }
        return d in 70.0..200.0 && contrast(a, b) < 2.6
    }
    /** How well letters in [c] can be read on a shirt: on the main colour, and in a loud pattern on both. */
    private fun reads(c: String, c1: String, c2: String, pattern: Int): Double {
        val a = contrast(c, c1); if (pattern !in listOf(1, 3, 4, 6, 9, 11)) return a
        val b = contrast(c, c2); return .5 * a + .5 * min(a, b)
    }

    // ------------------------------------------------------------------ how it sells

    /** Shirts a club would sell in a season like any other: an average look at a fair price. (Friends and families buy a few of every club's.) */
    private fun usual(w: World, o: Org): Double =
        12 * Supporters.merchandise(o, GameData.economy(o.region)) * Commerce.merchFactor(o) * PART / (43 * e(o)) + 25.0 * o.teams.count { w.teams[it].active }.coerceIn(1, 4)

    /** What the look, the price, the cloth and the company on it do to the sales; 1 for an average shirt. */
    fun pull(o: Org, s: Shirt, look: Int = s.look): Double {
        Supporters.ensure(o)
        val fair = CLOTHS[s.cloth].fair * e(o)
        val core = o.fanSeg[0] / o.fanSeg.sum().coerceAtLeast(1.0)
        val cloth = when (s.cloth) { 0 -> 1.12 - core * .5; 1 -> 1.0; else -> .42 + core * 1.1 }
        val place = Kit.parse(s.kit)?.place ?: 0
        return (look / USUAL.toDouble()).coerceAtLeast(.15).pow(1.3) * exp(-1.6 * (s.price / fair - 1)).coerceAtMost(2.6) * cloth * (if (s.sponsor.isEmpty()) 1.0 else LOSES[place])
    }
    /** The part of the season's sales in the [k]th week: a rush at first, then a steady trickle. (A shirt from January to November sells 1 in all.) */
    private fun week(k: Int): Double = when (k) { 1 -> 4.0; 2 -> 2.6; 3 -> 1.9; 4 -> 1.5; else -> .72 + .6 * exp(-(k - 5) / 6.0) } / 43.5
    private fun weeks(from: Int, until: Int): Double = (1..max(1, (until - from) / 7)).sumOf { week(it) }
    /** The last day it is sold at its price: the end of the season. */
    private fun ends(s: Shirt) = Dates.day(s.season, 11, 22)
    /** The first day a shirt presented today would be in the shops: never before the year it is for. */
    fun first(w: World, s: Shirt): Int = max(w.day + 1, Dates.day(s.season, 1, 2))

    class Forecast(val low: Int, val usual: Int, val high: Int, val first: Int, val batch: Double, val pays: Double, val left: Double)
    /** What the staff expect of a draft: how many are sold, what the first batch costs, what the company pays, and what is left at the end of a season like any other. */
    fun forecast(w: World, s: Shirt): Forecast {
        val o = w.orgs[s.orgId]
        val look = rate(w, o, Kit.parse(s.kit)!!, s.season).total
        val n = usual(w, o) * pull(o, s, look) * weeks(first(w, s), ends(s))
        val first = batch(n * BATCHES[s.batch].first); val pays = pays(w, s, look)
        val sold = if (s.again) n else min(n, first.toDouble())
        return Forecast((n * .55).roundToInt(), n.roundToInt(), (n * 1.7).roundToInt(), first, first * cost(o, s.cloth), pays,
            sold * s.price + pays - first * cost(o, s.cloth) - max(0.0, sold - first) * cost(o, s.cloth) * MORE + max(0.0, first - sold) * .6 * s.price * SALE)
    }
    /** A later batch is small and in a hurry, so it is dearer. */
    private const val MORE = 1.2
    /** What is left at the end goes in the sale, for a third of its price. */
    private const val SALE = .35
    private fun batch(n: Double): Int = max(10, if (n < 100) (n / 10).roundToInt() * 10 else if (n < 1000) (n / 50).roundToInt() * 50 else (n / 100).roundToInt() * 100)
    fun pays(w: World, s: Shirt, look: Int): Double {
        val x = companies(w, w.orgs[s.orgId], s.season).firstOrNull { it.name == s.sponsor } ?: return 0.0
        return (x.perMonth * PAYS[Kit.parse(s.kit)?.place ?: 0] * (.65 + look / 200.0) / 100).roundToInt() * 100.0
    }

    /** What the season does to the week's sales: results of the last four weeks, titles since the last months, and stars people know. */
    fun mood(w: World, o: Org): Double {
        val mine = o.teams.filter { w.teams[it].active && w.teams[it].parentId < 0 }.toHashSet()
        var games = 0; var won = 0
        for (d in w.day - 28..w.day) for (id in w.schedule[d].orEmpty()) w.fixtures[id].let { f ->
            if (f.done && f.winner >= 0) { if (f.a in mine) { games++; if (f.winner == f.a) won++ }; if (f.b in mine) { games++; if (f.winner == f.b) won++ } }
        }
        val form = if (games == 0) 0.0 else (won.toDouble() / games - .5) * min(1.0, games / 6.0)
        val titles = mine.sumOf { id -> w.teams[id].trophies.count { t -> w.comps.getOrNull(t.compId)?.let { c -> c.customId < 0 && w.day - c.endDay in 0..60 } == true } }
        val best = mine.maxOfOrNull { id -> w.teams[id].roster.maxOfOrNull { w.players[it].rep } ?: 0.0 } ?: 0.0
        return clamp((1 + form * .9) * (1 + min(titles, 3) * .45) * (1 + (best - o.rep) / 220), .4, 3.0)
    }

    // ------------------------------------------------------------------ through the season

    class Result(val ok: Boolean, val text: String)
    private fun may(w: World) = Roles.can(w, "finance")

    /** The shirt is shown to everybody: the first batch is paid, the company pays, and it is in the shops from [first] on. */
    fun present(w: World, s: Shirt, staff: Boolean = false): Result {
        if (s.status != DRAFT) return Result(false, "This shirt is out already.")
        val o = w.orgs[s.orgId]; val kit = Kit.parse(s.kit)!!
        val look = rate(w, o, kit, s.season).total; val f = forecast(w, s)
        if (!staff && !may(w)) return Result(false, Roles.denyReason(w, "finance"))
        if (!staff && f.batch > o.balance) return Result(false, "The first batch costs ${formatMoney(f.batch)}, and the club has ${formatMoney(o.balance)}.")
        s.from = first(w, s); s.look = look; s.staff = staff; s.made = f.first; s.status = ON_SALE
        book(w, s, "First batch: ${f.first} shirts", -f.batch)
        val pays = pays(w, s, look); if (pays > 0) book(w, s, "${s.sponsor} for the place on the shirt", pays) else s.sponsor = ""
        w.shirts.filter { it !== s && it.orgId == s.orgId && it.status == ON_SALE }.forEach { over(w, it) }
        val says = rate(w, o, kit, s.season).parts
        w.news.add(News(w.day, "${o.name} show their shirt for ${s.season}", "${describe(kit)}${if (s.sponsor.isNotEmpty()) ", with ${s.sponsor} ${WHERE[kit.place]}" else ", with no company on it"}. What supporters say: ${verdict(says)} It costs ${formatMoney(s.price)}.", o.teams.filter { w.teams[it].active }.take(3)))
        return Result(true, "In the shops from ${Dates.short(s.from)}.")
    }
    private val WHERE = listOf("across the chest", "in small letters on the chest", "on the sleeve")
    /** The two things that stand out most, good or bad. */
    private fun verdict(parts: List<Part>): String = parts.sortedByDescending { abs(it.got.toDouble() / it.of - .55) }.take(2).joinToString(" ") { it.says }
    fun describe(k: Kit): String = "${if (k.pattern == 0) "A plain shirt" else Kit.PATTERNS[k.pattern]}, ${NECKS[k.collar]}, ${ARMS[k.sleeves]}"
    private val NECKS = listOf("a round collar", "a V-neck", "a polo collar", "a zip at the neck")
    private val ARMS = listOf("sleeves like the body", "sleeves in the second colour", "sleeves in the third colour", "striped sleeves", "wide cuffs")
    private val TONES = listOf("dark shirts", "light shirts", "bright colours")

    private fun book(w: World, s: Shirt, what: String, sum: Double) {
        s.book.add(CupLine(what, sum)); Economy.ledger(w, w.orgs[s.orgId], LEDGER, sum, "$what (shirt ${s.season})")
    }

    /** Every day: the week's sales on Mondays, batches that arrive, the staff's shirt when you made none, the supporters' vote. Before the matches. */
    fun daily(w: World) {
        val o = w.orgs.getOrNull(w.userOrg)
        if (o != null) {
            if (w.day == latest(w.season) && of(w, o.id, w.season)?.status.let { it == null || it == DRAFT }) byStaff(w, o)
            if (w.day == Dates.day(w.season, 11, 22) && of(w, o.id, w.season) != null) ask(w, o)
        }
        for (s in w.shirts) if (s.status == ON_SALE) {
            if (s.coming > 0 && w.day >= s.comes) { s.made += s.coming; s.coming = 0 }
            if (w.day >= s.from + 7 && (w.day - s.from) % 7 == 0 && w.day <= ends(s)) sell(w, s)
        }
        if (w.day == voteDay(w.season)) vote(w)
    }

    /** One week in the shops. */
    private fun sell(w: World, s: Shirt) {
        val o = w.orgs[s.orgId]; val k = s.weeks.size + 1
        val want = usual(w, o) * pull(o, s) * mood(w, o) * week(k) * Rng.derive(w.seed, "shirt-week", s.orgId, w.day).float(.85, 1.15) * (if (s.vote == 1) 1.15 else 1.0)
        val whole = want.toInt() + if (Rng.derive(w.seed, "shirt-rest", s.orgId, w.day).chance(want - want.toInt())) 1 else 0
        val n = min(whole, s.left)
        s.weeks.add(n); s.sold += n; s.open += n * s.price
        if (n > 0) line(s, "Shirts sold", n * s.price)
        print(w, o, s, n)
        if (k == 1) tell(w, s, "The first week of the new shirt", "$n sold in the first week${if (n < whole) ", and it is sold out" else ""}. ${named(w, s)}The staff expected about ${(usual(w, o) * pull(o, s) * week(1)).roundToInt()}.")
        // Nearly sold out: more are ordered, or the shops stay empty.
        val rest = usual(w, o) * pull(o, s) * mood(w, o) * (0 until max(0, (ends(s) - w.day) / 7)).sumOf { week(k + 1 + it) }
        if (s.again && s.coming == 0 && s.left < want * 2 && rest > s.left + 5) {
            val more = batch(rest - s.left); val price = more * cost(o, s.cloth) * MORE
            if (price <= o.balance) { s.coming = more; s.comes = w.day + 10; book(w, s, "Another batch: $more shirts", -price); tell(w, s, "More shirts ordered", "The shirt for ${s.season} is nearly sold out after ${s.sold}. $more more arrive on ${Dates.short(s.comes)} and cost ${formatMoney(price)}.") }
        } else if (!s.again && s.left == 0 && n > 0) tell(w, s, "The shirt is sold out", "All ${s.made} shirts for ${s.season} are gone after ${counted(k, "week")}. No more are made.")
    }
    /** The sales are one line in the accounts, whatever the number of weeks. */
    private fun line(s: Shirt, what: String, sum: Double) { val i = s.book.indexOfFirst { it.what == what }; if (i < 0) s.book.add(CupLine(what, sum)) else s.book[i] = CupLine(what, s.book[i].sum + sum) }

    /** Three of four shirts have a name on the back: the best known players' most of all. */
    private fun print(w: World, o: Org, s: Shirt, n: Int) {
        val who = o.teams.map { w.teams[it] }.filter { it.active && it.parentId < 0 && it.nationalOf.isEmpty() }.flatMap { t -> t.roster.map { w.players[it] to (.3 + Economy.pop(t.titleId, t.region) / 100) } }
        if (who.isEmpty()) return
        val sum = who.sumOf { (p, g) -> fame(w, p) * g }; val named = n * .75
        val r = Rng.derive(w.seed, "shirt-names", s.orgId, w.day)
        for ((p, g) in who) { val x = named * fame(w, p) * g / sum; val k = x.toInt() + if (r.chance(x - x.toInt())) 1 else 0; if (k > 0) s.names.merge(p.id, k, Int::plus) }
    }
    private fun fame(w: World, p: Player): Double = (p.rep / 50).pow(3.0).coerceAtLeast(.02) * (1 + min(5, max(0, w.season - Dates.year(p.joinedDay))) * .08)
    /** Whose names are on the shirts, the most wanted first. */
    fun names(s: Shirt): List<Pair<Int, Int>> = s.names.entries.map { it.key to it.value }.sortedByDescending { it.second }
    private fun named(w: World, s: Shirt): String = names(s).firstOrNull()?.takeIf { it.second > 1 }?.let { (id, n) -> "The name most want on the back: ${w.players[id].handle} ($n). " } ?: ""

    /** Income of the month so far, for the month's books ([Economy.monthTick]). */
    fun month(w: World, o: Org): Double = onSale(w, o.id)?.open ?: 0.0
    fun booked(w: World, o: Org) { onSale(w, o.id)?.open = 0.0 }
    /** What a month brings in as things are: the last four weeks. */
    fun expected(w: World, o: Org): Double = onSale(w, o.id)?.let { s -> s.weeks.takeLast(4).let { l -> if (l.isEmpty()) 0.0 else l.average() * 4.3 * s.price } } ?: 0.0
    /** The part of the usual merchandise that goes on beside a shirt with books of its own. */
    fun share(w: World, o: Org): Double = if (onSale(w, o.id) != null) 1 - PART else 1.0

    /** You brought out no shirt: the staff do, with your draft's design if you began one. */
    private fun byStaff(w: World, o: Org) {
        val began = of(w, o.id, w.season); val s = began ?: draft(w) ?: return
        s.cloth = 1; s.price = fair(o, 1); s.batch = 2; s.again = true
        // (A club without the money has fewer made.)
        while (s.batch > 0 && forecast(w, s).batch > max(0.0, o.balance) * .5) s.batch--
        present(w, s, staff = true)
        tell(w, s, "The shirt for ${s.season}", (if (began != null) "Nobody had brought the shirt out by today, so the staff did, with the design you began" else "You have not designed a shirt this year, so the staff did") +
            ". It costs ${formatMoney(s.price)}, and ${s.made} are made. What it looks like and how it sells is on its page.")
    }
    /** The season is over: what the shirt brought, and time for the next. */
    private fun ask(w: World, o: Org) {
        val s = of(w, o.id, w.season)?.takeIf { it.status == ON_SALE } ?: return
        tell(w, s, "Time for a new shirt", "${s.sold} of ${s.made} shirts for ${s.season} are sold. ${named(w, s)}The shirt for ${s.season + 1} can be designed now: it is in the shops from ${Dates.short(Dates.day(s.season + 1, 1, 2))}, and if nobody has brought one out by ${Dates.short(latest(s.season + 1))}, the staff do.")
    }

    /** The new year: what is left of the old shirt goes in the sale. */
    fun newYear(w: World) { for (s in w.shirts) if (s.status == ON_SALE && s.season < w.season) over(w, s) }
    private fun over(w: World, s: Shirt) {
        val n = (s.left * .6).toInt()
        if (n > 0) { s.sold += n; book(w, s, "The sale: $n shirts", n * s.price * SALE) }
        // (What the last weeks brought and no month has booked yet.)
        if (s.open > 0) { Economy.ledger(w, w.orgs[s.orgId], LEDGER, s.open, "Shirts sold (shirt ${s.season})"); s.open = 0.0 }
        s.status = OVER
        if (s.orgId == w.userOrg) tell(w, s, "The shirt of ${s.season} in numbers", "${s.sold} of ${s.made} sold${if (n > 0) ", $n of them in the sale" else ""}. ${named(w, s)}It cost ${formatMoney(s.costs)} and brought in ${formatMoney(s.income)}.")
    }

    /** Supporters choose the shirt of the season among all professional clubs of the games in this career. */
    private fun vote(w: World) {
        val l = voters(w).map { o -> o to votes(w, o) }.sortedByDescending { it.second }
        if (l.size < 3) return
        val top = l.take(3).map { it.first }
        for (s in w.shirts) if (s.season == w.season && s.status == ON_SALE) { s.vote = l.indexOfFirst { it.first.id == s.orgId } + 1; s.voters = l.size }
        val own = onSale(w)
        w.news.add(News(w.day, "${top[0].name} have the shirt of the season", "Supporters have chosen among ${l.size} clubs: ${top[0].name} before ${top[1].name} and ${top[2].name}. ${describe(kit(w, top[0], w.season))}.${if (own != null && own.vote > 3) " ${w.orgs[own.orgId].name} come ${ordinal(own.vote)}." else ""}", top.mapNotNull { o -> o.teams.firstOrNull { w.teams[it].active } }))
        if (own != null && own.vote > 0) {
            val o = w.orgs[own.orgId]
            if (own.vote == 1) { o.rep = min(99.0, o.rep + .5); Supporters.scale(w, o, .01) }
            tell(w, own, if (own.vote == 1) "Your shirt is the shirt of the season" else "The vote on the shirts", if (own.vote == 1) "Supporters have voted for it among ${l.size} clubs. More people want one now, and the club has won new supporters." else "Yours is ${ordinal(own.vote)} of ${l.size}. The winner: ${top[0].name}.")
        }
    }
    /** Clubs whose shirts are voted on: everybody with a professional first team. */
    fun voters(w: World): List<Org> = w.orgs.filter { o -> o.teams.any { id -> Expansion.senior(w.teams[id]) } }
    /** Mostly what the shirt looks like; a big club has more people who vote. */
    fun votes(w: World, o: Org): Double = rate(w, o, kit(w, o, w.season), w.season).total + o.rep * .12 + Rng.derive(w.seed, "shirt-vote", o.id, w.season).normal(0.0, 4.0)

    private fun tell(w: World, s: Shirt, subject: String, body: String) { if (s.orgId == w.userOrg) w.inbox.add(Message(w.day, FROM, subject, body)) }
    fun wrote(m: Message): Boolean = m.from == FROM
}
