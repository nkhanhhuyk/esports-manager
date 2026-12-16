package dev.uem.em.faces

import kotlin.math.floor
import kotlin.math.roundToLong

/**
 * Men's faces the way facesjs's `generate()` makes them (src/generate.ts: the same part lists, number ranges, odds and
 * colour palettes), from a seed instead of `Math.random()`, so a player always gets the same face without anything
 * being saved. The palette (facesjs's four "races") follows the pool the person's names come from ([poolWeights]),
 * else their nationality ([weights]).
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
     * The palette ("white", "asian", "brown" or "black") for a nationality, picked with the weights below. [continent]
     * and [culture] come from the country table (GameData); unknown countries use the world mix.
     */
    fun race(r: Rand, nat: String, continent: String, culture: String): String = pick(r, weights(nat, continent, culture))

    /** One palette from weights. */
    fun pick(r: Rand, w: Map<String, Double>): String {
        var x = r.d() * w.values.sum()
        for ((k, v) in w) { x -= v; if (x < 0) return k }
        return w.keys.last()
    }

    /**
     * The palette weights for a name pool (data/NameBank: the pool a person's names come from says more about their
     * looks than their passport: a Korean-American's names come from the Asian-American pool). Null for the pools of
     * Europe and the rest, which use the country's weights ([weights]).
     */
    fun poolWeights(pool: String): Map<String, Double>? = when (pool) {
        "ko", "zh", "tw", "hk", "mn", "ja" -> mix(asian = 1.0)
        "vi", "th", "kh", "la", "mm" -> mix(asian = 0.9, brown = 0.1)
        "sg" -> mix(asian = 0.8, brown = 0.2)
        "ph" -> mix(asian = 0.75, brown = 0.25)
        "id", "my" -> mix(asian = 0.55, brown = 0.45)
        "kz", "uz_uz" -> mix(asian = 0.5, white = 0.3, brown = 0.2)
        "pac_poly", "pac_mel" -> mix(brown = 0.75, black = 0.25)
        "in", "pk", "bd", "lk", "mv" -> mix(brown = 1.0)
        "np", "bt" -> mix(brown = 0.6, asian = 0.4)
        "ar_eg", "ar_gulf", "ar_lev", "maghreb", "fa", "afg" -> mix(brown = 0.65, white = 0.35)
        "tr_tr", "az_az", "hy_am" -> mix(white = 0.55, brown = 0.45)
        "ka_ge" -> mix(white = 0.8, brown = 0.2)
        "he" -> mix(white = 0.7, brown = 0.3)
        "es_ar" -> mix(white = 0.75, brown = 0.25)
        "es_cl" -> mix(white = 0.55, brown = 0.45)
        "es_co" -> mix(brown = 0.55, white = 0.35, black = 0.1)
        "es_mx" -> mix(brown = 0.6, white = 0.35, black = 0.05)
        "pt_br" -> mix(white = 0.45, brown = 0.35, black = 0.2)
        "cw" -> mix(black = 0.6, brown = 0.3, white = 0.1)
        "asam" -> mix(asian = 0.95, brown = 0.05)
        "en_us" -> mix(white = 0.62, black = 0.17, brown = 0.16, asian = 0.05)
        "en_gb" -> mix(white = 0.8, brown = 0.12, black = 0.08)
        "af_za" -> mix(white = 0.6, brown = 0.4)
        "so", "et" -> mix(black = 0.7, brown = 0.3)
        "km_com", "mg" -> mix(black = 0.55, brown = 0.45)
        "affr", "pt_af" -> mix(black = 0.85, brown = 0.15)
        "gh", "ke", "namibia", "ng", "rw", "shona", "sotho", "ss", "sw", "ug", "za_zu", "zm_mw", "ht" -> mix(black = 0.95, brown = 0.05)
        else -> null
    }

    private fun mix(white: Double = 0.0, asian: Double = 0.0, brown: Double = 0.0, black: Double = 0.0) =
        linkedMapOf("white" to white, "asian" to asian, "brown" to brown, "black" to black).filterValues { it > 0 }

    private val EAST_ASIA = setOf("korean", "japanese", "chinese", "cantonese", "taiwanese", "vietnamese", "thai", "khmer", "burmese", "mongolian")
    private val CARIBBEAN = setOf("AG", "AI", "BB", "BS", "DM", "GD", "JM", "KN", "LC", "MS", "TC", "TT", "VC", "VG", "VI", "HT", "GP", "MQ", "BL", "MF", "AW", "BQ", "CW", "SX", "KY", "BM")

    fun weights(nat: String, continent: String, culture: String): Map<String, Double> = when {
        culture in EAST_ASIA -> mix(asian = 1.0)
        nat == "SG" -> mix(asian = 0.8, brown = 0.2)
        culture == "filipino" -> mix(asian = 0.8, brown = 0.2)
        culture == "malay" || culture == "indonesian" -> mix(asian = 0.6, brown = 0.4)
        culture == "central_asian" -> mix(asian = 0.5, white = 0.3, brown = 0.2)
        culture == "indian" || culture == "bengali" || culture == "pakistani" -> mix(brown = 1.0)
        culture == "arabic" || culture == "persian" -> mix(brown = 0.65, white = 0.35)
        culture == "turkish" || culture == "caucasus" -> mix(white = 0.55, brown = 0.45)
        nat == "ZA" -> mix(black = 0.7, white = 0.15, brown = 0.15)
        continent == "Africa" && culture in setOf("french", "english") -> mix(black = 0.5, brown = 0.4, asian = 0.1)
        continent == "Africa" -> mix(black = 0.95, brown = 0.05)
        nat in CARIBBEAN -> mix(black = 0.8, brown = 0.15, white = 0.05)
        nat == "US" -> mix(white = 0.58, black = 0.14, brown = 0.13, asian = 0.15)
        nat == "CA" -> mix(white = 0.65, asian = 0.2, brown = 0.08, black = 0.07)
        nat == "BR" -> mix(white = 0.45, brown = 0.35, black = 0.2)
        continent == "North America" || continent == "South America" -> mix(white = 0.4, brown = 0.48, black = 0.12)
        nat == "AU" || nat == "NZ" -> mix(white = 0.75, asian = 0.15, brown = 0.1)
        continent == "Oceania" -> mix(brown = 0.8, black = 0.2)
        continent == "Europe" -> mix(white = 0.88, brown = 0.07, black = 0.05)
        else -> mix(white = 0.35, asian = 0.35, brown = 0.2, black = 0.1)
    }

    /**
     * A man's face. [race] picks the palette; [jersey] the shirt (a team's style, or null for a random one);
     * [age] greys some older people's hair; [teamColors] the shirt colours.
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
}
