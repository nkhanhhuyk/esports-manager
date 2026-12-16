package dev.uem.em.faces

import kotlin.math.floor
import kotlin.math.roundToLong

/**
 * Men's faces from facesjs's parts. [person] makes each player's and staff member's own face (December 2026): a build
 * no one else has ([structure]), the looks of their background ([Looks]: skin, hair colour and texture, beards,
 * baldness, greying) and the changes of a life (hairstyles, beards, dyed hair, grey hair, lines, weight, glasses),
 * worked out from their id, seed and age, so nothing is saved and the face moves on as the game does. [generate] is
 * facesjs's own `generate()` (src/generate.ts: the same part lists, number ranges, odds and colour palettes) from a seed
 * instead of `Math.random()`.
 */
object FaceGen {
    /** facesjs's colour palettes (`colors` in generate.ts). */
    class Palette(val skin: List<String>, val hair: List<String>)

    val PALETTES = mapOf(
        "white" to Palette(listOf("#f2d6cb", "#ddb7a0"), listOf("#272421", "#3D2314", "#5A3825", "#CC9966", "#2C1608", "#B55239", "#e9c67b", "#D7BF91")),
        "asian" to Palette(listOf("#fedac7", "#f0c5a3", "#eab687"), listOf("#272421", "#0f0902")),
        "brown" to Palette(listOf("#bb876f", "#aa816f", "#a67358"), listOf("#272421", "#1c1008")),
        "black" to Palette(listOf("#ad6453", "#74453d", "#5c3937"), listOf("#272421")),
    )
    const val WHITE_SKIN = "#f2d6cb"
    const val WHITE_HAIR = "#272421"
    /** Grey and white hair for older staff (not in facesjs's palettes). */
    val GREY = listOf("#8d8d8d", "#a9a9a9", "#c8c8c8", "#6e6a66")

    /** Esports shirts: facesjs's sleeved jerseys (football, hockey, baseball) look like team shirts; the vests do not. */
    val JERSEYS = listOf("football", "football2", "football3", "football4", "football5", "hockey", "hockey2", "hockey3", "hockey4", "baseball", "baseball2", "baseball3", "baseball4")
    /** Caps and headbands; the sports-only ones (eye black, Santa hat) are left out. */
    private val ACCESSORIES = listOf("hat", "hat2", "hat3", "headband", "headband-high")
    /** Glasses without the sports face mask. */
    private val GLASSES = listOf("glasses1-primary", "glasses1-secondary", "glasses2-black", "glasses2-primary", "glasses2-secondary")

    /** SplitMix64: small, fast and the same on every device and version. */
    class Rand(seed: Long) {
        private var s = seed
        fun next(): Long {
            s += -7046029254386353131L
            var z = s
            z = (z xor (z ushr 30)) * -4658895280553007687L
            z = (z xor (z ushr 27)) * -7723592293110705685L
            return z xor (z ushr 31)
        }
        /** Uniform in [0, 1). */
        fun d(): Double = (next() ushr 11) * (1.0 / (1L shl 53))
        fun int(a: Int, b: Int): Int = floor(d() * (1 + b - a)).toInt() + a
        fun <T> pick(xs: List<T>): T = xs[floor(d() * xs.size).toInt().coerceIn(0, xs.size - 1)]
        /** facesjs's getRandUniform: uniform, rounded to two decimals. */
        fun u2(a: Double, b: Double): Double = (((d() * (b - a)) + a) * 100).roundToLong() / 100.0
    }

    /** A stable 64-bit seed from text (FNV-1a, then mixed). */
    fun seed(vararg parts: Any): Long {
        var h = -3750763034362895579L
        for (p in parts) {
            for (c in p.toString()) { h = h xor c.code.toLong(); h *= 1099511628211L }
            h = h xor 0x1f; h *= 1099511628211L
        }
        return Rand(h).next()
    }

    /**
     * A random man's face the way facesjs's `generate()` makes one (its four palettes). The game's people get their own
     * faces from [person]; this one is kept as the faithful port (tests compare it with facesjs). [race] picks the
     * palette; [jersey] the shirt (a team's style, or null for a random one); [age] greys some older people's hair;
     * [teamColors] the shirt colours.
     */
    fun generate(seed: Long, race: String, teamColors: List<String> = FaceConfig.DEFAULT_COLORS, jersey: String? = null, age: Int = 25): FaceConfig {
        val r = Rand(seed)
        val palette = PALETTES[race] ?: PALETTES.getValue("white")
        val skin = r.pick(palette.skin)
        var hairColor = r.pick(palette.hair)
        fun id(feature: String): String = FaceParts.maleIds(feature).let { if (it.isEmpty()) "none" else r.pick(it) }

        val parts = LinkedHashMap<String, FacePart>()
        val fatness = r.u2(0.0, 1.0)
        parts["hairBg"] = FacePart(if (r.d() < 0.1) id("hairBg") else "none")
        parts["body"] = FacePart(id("body"), color = skin, size = r.u2(0.95, 1.05))
        val randomJersey = r.pick(JERSEYS)
        parts["jersey"] = FacePart(jersey ?: randomJersey)
        parts["ear"] = FacePart(id("ear"), size = r.u2(0.5, 1.5))
        val shaveRoll = r.d()
        val shaveAmount = r.u2(0.0, 0.2)
        parts["head"] = FacePart(id("head"), shave = "rgba(0,0,0,${jsNum(if (shaveRoll < 0.25) shaveAmount else 0.0)})")
        parts["eyeLine"] = FacePart(if (r.d() < 0.75) id("eyeLine") else "none")
        parts["smileLine"] = FacePart(if (r.d() < 0.75) id("smileLine") else "none", size = r.u2(0.25, 2.25))
        parts["miscLine"] = FacePart(if (r.d() < 0.5) id("miscLine") else "none")
        parts["facialHair"] = FacePart(if (r.d() < 0.5) id("facialHair") else "none")
        parts["eye"] = FacePart(id("eye"), angle = r.int(-10, 15).toDouble())
        parts["eyebrow"] = FacePart(id("eyebrow"), angle = r.int(-15, 20).toDouble())
        var hair = id("hair")
        // Older people (staff, mostly): some go grey, some lose their hair. The draws are made at every age, so the rest
        // of the face never changes with age, and once grey or bald a person stays so.
        val greyRoll = r.d()
        val baldRoll = r.d()
        val grey = r.pick(GREY)
        val bald = r.pick(listOf("bald", "short-bald", "short-bald"))
        if (age >= 45 && greyRoll < (age - 40) / 40.0) hairColor = grey
        if (age >= 45 && baldRoll < (age - 40) / 80.0) hair = bald
        parts["hair"] = FacePart(hair, color = hairColor, flip = r.d() < 0.5)
        parts["mouth"] = FacePart(id("mouth"), flip = r.d() < 0.5)
        parts["nose"] = FacePart(id("nose"), flip = r.d() < 0.5, size = r.u2(0.5, 1.25))
        parts["glasses"] = FacePart(if (r.d() < 0.15) r.pick(GLASSES) else "none")
        parts["accessories"] = FacePart(if (r.d() < 0.1) r.pick(ACCESSORIES) else "none")
        return FaceConfig(fatness, teamColors, parts)
    }

    // ------------------------------------------------------------------ everyone's own face (December 2026)

    /**
     * Whose face it is: [index] (the player's or staff member's id: ids are never reused, so no two people of a kind
     * share one), [staff], [seed] (the rest of their looks) and their look [profile] ([Looks]).
     */
    class Identity(val index: Int, val staff: Boolean, val seed: Long, val profile: Looks.Profile)

    /** The five features that make up a face's build, in the order [structure] gives them. */
    val BUILD = listOf("head", "eye", "nose", "mouth", "eyebrow")

    @Volatile private var multFor = 0L
    @Volatile private var multVal = 1L

    /** A multiplier with no factor in common with [per] (so multiplying by it shuffles 0 until per one to one). */
    private fun mult(per: Long): Long {
        if (multFor == per) return multVal
        var a = (per * 0.6180339887).toLong().coerceAtLeast(1)
        fun gcd(x: Long, y: Long): Long { var p = x; var q = y; while (q != 0L) { val t = p % q; p = q; q = t }; return p }
        while (gcd(a, per) != 1L) a++
        multVal = a; multFor = per
        return a
    }

    /**
     * A face's build for the [index]-th person of a kind: indices into the men's heads, eyes, noses, mouths and eyebrows
     * (FaceParts.maleIds), given how many there are ([n], in that order). People come in layers of
     * n0 · n1 · n2 · n3 (98,838 with facesjs 5.0.4): within a layer the head, eyes, nose and mouth are a shuffled count,
     * one to one, and the eyebrows a check on them (their sum and the layer, modulo the number of eyebrows, which is the
     * largest list), so any two people of a layer differ in at least two of the five features; people of different
     * layers differ in the check. No two people share a build. Players fill the layers from the bottom, staff from the
     * top.
     */
    fun structure(index: Int, staff: Boolean, n: IntArray): IntArray {
        val per = n[0].toLong() * n[1] * n[2] * n[3]
        if (per <= 0 || n[4] <= 0) return IntArray(5)
        val i = index.toLong().coerceAtLeast(0)
        val layer0 = ((i / per) % n[4]).toInt()
        val layer = if (staff) n[4] - 1 - layer0 else layer0
        var q = Math.floorMod((i % per) * mult(per) + layer * 7919L, per)
        val m = (q % n[3]).toInt(); q /= n[3]
        val no = (q % n[2]).toInt(); q /= n[2]
        val e = (q % n[1]).toInt(); q /= n[1]
        val h = (q % n[0]).toInt()
        return intArrayOf(h, e, no, m, (h + e + no + m + layer) % n[4])
    }

    /** The build's part ids for a person (head, eye, nose, mouth, eyebrow). */
    fun buildIds(index: Int, staff: Boolean): List<String> {
        val lists = BUILD.map { FaceParts.maleIds(it) }
        val b = structure(index, staff, IntArray(5) { lists[it].size })
        return List(5) { lists[it].getOrNull(b[it]) ?: "none" }
    }

    /** Hairstyles by hair texture, with how common they are. */
    val STRAIGHT = mapOf("short" to 8.0, "short2" to 6.0, "short3" to 6.0, "crop" to 6.0, "crop-fade" to 6.0, "crop-fade2" to 4.0, "short-fade" to 6.0,
        "short-fade-2" to 4.0, "parted" to 6.0, "middle-part" to 4.0, "messy-short" to 5.0, "messy" to 4.0, "shortBangs" to 3.0, "spike" to 2.0,
        "spike2" to 2.0, "spike3" to 1.0, "spike4" to 1.0, "faux-hawk" to 2.0, "fauxhawk-fade" to 3.0, "hair" to 3.0, "emo" to 1.5, "shaggy1" to 1.5,
        "shaggy2" to 1.5, "longHair" to 1.0)
    /** Straight hair as East and Southeast Asian men often wear it (fringes, middle parts, soft layers). */
    val EAST = mapOf("shortBangs" to 9.0, "middle-part" to 8.0, "emo" to 4.0, "messy-short" to 6.0, "messy" to 5.0, "parted" to 5.0, "short" to 5.0,
        "short2" to 4.0, "short3" to 4.0, "crop" to 3.0, "crop-fade" to 3.0, "fauxhawk-fade" to 3.0, "spike" to 2.0, "spike2" to 2.0, "hair" to 3.0,
        "longHair" to 1.0, "shaggy1" to 1.0, "shaggy2" to 1.0)
    val WAVY = mapOf("curly" to 4.0, "curly2" to 3.0, "curly3" to 1.0, "curlyFade1" to 3.0, "curlyFade2" to 3.0, "short" to 6.0, "short2" to 5.0,
        "short3" to 5.0, "crop" to 5.0, "crop-fade" to 6.0, "crop-fade2" to 3.0, "short-fade" to 6.0, "short-fade-2" to 4.0, "parted" to 5.0, "messy" to 4.0,
        "messy-short" to 4.0, "hair" to 4.0, "faux-hawk" to 2.0, "fauxhawk-fade" to 3.0, "middle-part" to 3.0, "shaggy1" to 1.5, "shaggy2" to 1.5)
    val COILY = mapOf("short-fade" to 9.0, "short-fade-2" to 7.0, "crop-fade" to 5.0, "crop-fade2" to 3.0, "curlyFade1" to 5.0, "curlyFade2" to 5.0,
        "high" to 3.0, "tall-fade" to 4.0, "blowoutFade" to 3.0, "afro" to 2.0, "afro2" to 2.0, "cornrows" to 3.0, "dreads" to 3.0, "juice" to 2.0,
        "curly3" to 3.0, "short" to 4.0, "bald" to 3.0)
    /** Styles older men wear less (a third as often from 35). */
    private val YOUTHFUL = setOf("emo", "spike", "spike2", "spike3", "spike4", "faux-hawk", "fauxhawk-fade", "longHair", "shaggy1", "shaggy2", "afro", "afro2",
        "high", "tall-fade", "blowoutFade", "juice", "dreads", "cornrows", "messy", "shortBangs")
    /** Light facial hair, which young men wear more; every other men's beard counts as a full one. */
    val THIN_BEARDS = setOf("goatee-thin", "goatee-thin-stache", "mustache-thin", "soul", "soul-stache", "chin-strap", "chin-strapStache", "sideburns1",
        "sideburns2", "sideburns3", "goatee1", "goatee1-stache", "goatee2", "goatee3", "mustache1")
    /** Grey hair: salt and pepper, then silver, then white. */
    val GREY_RAMP = listOf("#8f8b86", "#c2c2c2", "#e8e8e8")

    private fun rgb(hex: String): Int = hex.removePrefix("#").toInt(16)
    private fun hex(c: Int) = "#%06x".format(c and 0xffffff)
    /** Between two colours ([t] from 0 to 1). */
    fun mixHex(a: String, b: String, t: Double): String {
        val x = rgb(a); val y = rgb(b); val k = t.coerceIn(0.0, 1.0)
        fun ch(s: Int) = (((x shr s) and 255) * (1 - k) + ((y shr s) and 255) * k).toInt().coerceIn(0, 255)
        return hex((ch(16) shl 16) or (ch(8) shl 8) or ch(0))
    }

    /** A hair colour going grey ([g] from 0, none, to 1, white). */
    fun greyed(natural: String, g: Double): String = when {
        g <= 0 -> natural
        g < 0.5 -> mixHex(natural, GREY_RAMP[0], g * 2)
        else -> mixHex(GREY_RAMP[1], GREY_RAMP[2], (g - 0.5) * 2)
    }

    private fun <K> pickWeighted(r: Rand, w: Map<K, Double>): K {
        var x = r.d() * w.values.sum()
        for ((k, v) in w) { x -= v; if (x < 0) return k }
        return w.keys.last()
    }

    /** A random stream for one part of a life (a hairstyle period, a beard period...), the same every time. */
    private fun sub(seed: Long, tag: Int, k: Int) = Rand(Rand(seed xor (tag.toLong() * 0x2545F4914F6CDD1DL) xor (k.toLong() * -0x604de39ae16720dbL)).next())

    /**
     * A person's face at [age] (years). The build ([structure]) and the skin, natural hair colour and texture never
     * change; what changes in a life is worked out from the age: a new hairstyle every two to four years (some keep
     * theirs), beards that come and go (fewer before 21), dyed hair now and then for young players of the places where
     * that is common, hair going grey from the thirties to the fifties and thinning, then going, for some, lines around the
     * eyes and mouth and on the forehead, weight that drifts after 24, and glasses (for some from the start, for more
     * after 44). [jersey]: the club's shirt (null: the person's own pick); [teamColors]: its colours.
     */
    fun person(id: Identity, age: Int, teamColors: List<String> = FaceConfig.DEFAULT_COLORS, jersey: String? = null): FaceConfig {
        val prof = id.profile
        val r = Rand(id.seed)
        fun ids(f: String) = FaceParts.maleIds(f)
        fun pickId(rr: Rand, f: String) = ids(f).let { if (it.isEmpty()) "none" else rr.pick(it) }
        val build = buildIds(id.index, id.staff)
        // What the person is born with (drawn in a fixed order: a draw added later goes at the end).
        val tone = (r.d() + r.d()) / 2
        val skin = mixHex(prof.light, prof.dark, tone)
        val texture = pickWeighted(r, mapOf(0 to prof.texture[0], 1 to prof.texture[1], 2 to prof.texture[2]))
        val natural = r.pick(Looks.HAIR[pickWeighted(r, prof.hair)] ?: Looks.HAIR.getValue("black"))
        val fat0 = r.d()
        val fatDrift = r.d() * 0.5 - 0.1
        val eyeAngle = r.int(-10, 15).toDouble()
        val browAngle = r.int(-15, 20).toDouble()
        val noseSize = r.u2(0.5, 1.25); val noseFlip = r.d() < 0.5
        val mouthFlip = r.d() < 0.5
        val ear = pickId(r, "ear"); val earSize = r.u2(0.5, 1.5)
        val body = pickId(r, "body"); val bodySize = r.u2(0.95, 1.05)
        val ownJersey = r.pick(JERSEYS)
        val hairLen = 2 + r.int(0, 2); val hairPhase = r.int(0, hairLen - 1)
        val beardLen = 1 + r.int(0, 2); val beardPhase = r.int(0, beardLen - 1)
        val beardLike = r.d(); val dyeLike = r.d(); val stubbleLike = r.d()
        val baldRoll = r.d(); val baldStyle = if (r.d() < 0.6) "short-bald" else "bald"
        val greyStart = 31 + 27 * Math.pow(r.d(), 0.8) / prof.grey
        val eyeLineAge = 24 + 18 * r.d(); val eyeLineId = pickId(r, "eyeLine")
        val smileAge = 20 + 22 * r.d(); val smileId = r.pick(ids("smileLine").filter { it != "none" }.ifEmpty { listOf("none") })
        val foreheadAge = 33 + 20 * r.d(); val foreheadId = r.pick(listOf("forehead1", "forehead2", "forehead3", "forehead4", "forehead5"))
        val chin = if (r.d() < 0.22) r.pick(listOf("chin1", "chin2")) else null
        val freckles = if (r.d() < prof.freckles) r.pick(listOf("freckles1", "freckles2")) else null
        val myopic = r.d() < 0.2; val glassesId = r.pick(GLASSES); val readRoll = r.d()

        // Hair: a style for each period of two to four years, kept into the next period now and then.
        val epoch = Math.floorDiv(age + hairPhase, hairLen)
        var styleEpoch = epoch
        for (i in 0 until 6) if (sub(id.seed, 1, styleEpoch).d() < 0.4) styleEpoch-- else break
        val sr = sub(id.seed, 2, styleEpoch)
        val base = when (texture) { 2 -> COILY; 1 -> WAVY; else -> if (prof.east) EAST else STRAIGHT }
        val styles = if (age >= 35) base.mapValues { (k, v) -> if (k in YOUTHFUL) v / 3 else v } else base
        var style = pickWeighted(sr, styles)
        val flip = sr.d() < 0.5
        val bgRoll = sr.d()
        // Thinning, then bald, for some (more often and earlier where that is common).
        fun baldP(a: Double) = (prof.bald * (a - 27) / 50.0).coerceIn(0.0, 0.72)
        if (baldRoll < baldP(age.toDouble())) style = baldStyle
        else if (baldRoll < baldP(age + 6.0) && style !in COILY.keys) style = if (sr.d() < 0.5) "crop" else "short-fade"
        val hairBg = when (style) {
            "longHair" -> if (bgRoll < 0.7) "longHair" else "none"
            "shaggy1", "shaggy2" -> if (bgRoll < 0.5) "shaggy" else "none"
            "emo", "middle-part", "messy", "dreads" -> if (bgRoll < 0.12) "longHair" else "none"
            else -> "none"
        }
        // Colour: natural, a dye now and then while young, grey with the years.
        val g = ((age - greyStart) / 22.0).coerceIn(0.0, 1.0)
        var hairColor = natural
        if (age <= 27 && g <= 0.0 && sub(id.seed, 3, epoch).d() < prof.dye * (0.3 + 1.4 * dyeLike)) hairColor = sub(id.seed, 4, epoch).pick(Looks.DYES)
        if (g > 0) hairColor = greyed(natural, g)
        // Facial hair: periods of one to three years; more men wear it as they get older.
        val bk = Math.floorDiv(age + beardPhase, beardLen)
        val br = sub(id.seed, 5, bk)
        val ageF = when { age < 18 -> 0.1; age < 21 -> 0.45; age < 25 -> 0.75; age < 40 -> 1.0; else -> 1.1 }
        val pBeard = (prof.beard * ageF * (0.35 + 1.3 * beardLike)).coerceIn(0.0, 0.95)
        val beards = ids("facialHair").filter { it != "none" }
        val facialHair = if (beards.isNotEmpty() && br.d() < pBeard) {
            val thin = br.d() < (if (age < 24) 0.7 else if (age < 35) 0.4 else 0.25)
            br.pick(beards.filter { (it in THIN_BEARDS) == thin }.ifEmpty { beards })
        } else "none"
        val shave = when {
            facialHair != "none" -> br.u2(0.0, 0.12)
            br.d() < prof.beard * 0.5 * (0.5 + stubbleLike) && age >= 18 -> br.u2(0.05, 0.18)
            else -> 0.0
        }
        // Lines and freckles with the years.
        val misc = when {
            age >= foreheadAge -> foreheadId
            chin != null -> chin
            freckles != null && age < 32 -> freckles
            else -> "none"
        }
        val fatness = (fat0 * 0.9 + fatDrift * ((age - 24).coerceAtLeast(0) / 30.0)).coerceIn(0.0, 1.0)
        val glasses = if ((myopic && sub(id.seed, 6, epoch).d() < 0.75) || (age >= 44 && readRoll < (age - 44) / 26.0)) glassesId else "none"
        val accessories = if (age < 30 && sub(id.seed, 7, epoch).d() < 0.04) sub(id.seed, 8, epoch).pick(ACCESSORIES) else "none"

        val parts = LinkedHashMap<String, FacePart>()
        parts["hairBg"] = FacePart(if (FaceParts.part("hairBg", hairBg) != null) hairBg else "none")
        parts["body"] = FacePart(body, color = skin, size = bodySize)
        parts["jersey"] = FacePart(jersey ?: ownJersey)
        parts["ear"] = FacePart(ear, size = earSize)
        parts["head"] = FacePart(build[0], shave = "rgba(0,0,0,${jsNum(shave)})")
        parts["eyeLine"] = FacePart(if (age >= eyeLineAge) eyeLineId else "none")
        parts["smileLine"] = FacePart(if (age >= smileAge) smileId else "none", size = (0.5 + (age - smileAge) * 0.05).coerceIn(0.25, 2.25).let { Math.round(it * 100) / 100.0 })
        parts["miscLine"] = FacePart(if (FaceParts.part("miscLine", misc) != null) misc else "none")
        parts["facialHair"] = FacePart(facialHair)
        parts["eye"] = FacePart(build[1], angle = eyeAngle)
        parts["eyebrow"] = FacePart(build[4], angle = browAngle)
        parts["hair"] = FacePart(if (FaceParts.part("hair", style) != null) style else "short", color = hairColor, flip = flip)
        parts["mouth"] = FacePart(build[3], flip = mouthFlip)
        parts["nose"] = FacePart(build[2], flip = noseFlip, size = noseSize)
        parts["glasses"] = FacePart(glasses)
        parts["accessories"] = FacePart(accessories)
        return FaceConfig(Math.round(fatness * 100) / 100.0, teamColors, parts)
    }
}
