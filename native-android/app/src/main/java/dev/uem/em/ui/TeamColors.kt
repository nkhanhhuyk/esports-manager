package dev.uem.em.ui

import dev.uem.em.model.Org

/**
 * A club's colours: primary, secondary and accent, for its shirts (player faces) and its drawn logo. Colours set in
 * the database editor are kept as they are. Every organisation starts with the same two colours, so a club that still
 * has them gets a kit of its own: a few well-known clubs their real colours, the others one of [SCHEMES], picked by the
 * club's id and name so it never changes (a rebrand to a new name brings a new kit).
 */
object TeamColors {
    /** The colours every organisation is created with ([Org.colors]'s default). */
    val DEFAULT = listOf("#3a86ff", "#ffd166")
    /** People without a club wear grey. */
    val FREE = listOf("#8a939c", "#3e4650", "#d9dde2")

    /** Kit colour schemes: primary (the shirt), secondary (collar, sleeves, stripes) and accent. */
    val SCHEMES: List<List<String>> = listOf(
        listOf("#c8102e", "#111111", "#ffffff"), listOf("#0b2a5b", "#ffffff", "#f2a900"), listOf("#151515", "#d4a017", "#ffffff"),
        listOf("#ff6a13", "#161616", "#ffffff"), listOf("#00843d", "#ffffff", "#111111"), listOf("#5b2c83", "#f2c75c", "#ffffff"),
        listOf("#6cace4", "#0b2545", "#ffffff"), listOf("#f4f4f4", "#c8102e", "#0b2545"), listOf("#1b1b1b", "#e10600", "#ffffff"),
        listOf("#00808a", "#ffffff", "#0b2545"), listOf("#d6006f", "#1d1d1b", "#ffd100"), listOf("#002b5c", "#e31837", "#ffffff"),
        listOf("#ffcd00", "#111111", "#ffffff"), listOf("#6f263d", "#a2aaad", "#ffffff"), listOf("#006b3f", "#f2c75c", "#ffffff"),
        listOf("#1d4ed8", "#ffffff", "#f97316"), listOf("#e35205", "#0c2340", "#ffffff"), listOf("#9e1b32", "#ffb81c", "#ffffff"),
        listOf("#00a3e0", "#ffffff", "#111111"), listOf("#2b2b2b", "#a3e635", "#ffffff"), listOf("#ec4899", "#111111", "#ffffff"),
        listOf("#3a86ff", "#ffd166", "#0b1f44"), listOf("#f5f5f5", "#111111", "#d4a017"), listOf("#8a8d8f", "#c8102e", "#111111"),
        listOf("#84cc16", "#111111", "#ffffff"), listOf("#7c3aed", "#22d3ee", "#ffffff"), listOf("#14532d", "#0a0a0a", "#eab308"),
        listOf("#7dd3fc", "#ffffff", "#dc2626"), listOf("#0f1d3a", "#5fb4ff", "#ffffff"), listOf("#d71920", "#ffffff", "#f2c75c"),
        listOf("#0d0d0d", "#00e5ff", "#ffffff"), listOf("#34d399", "#0b2545", "#ffffff"), listOf("#7a1319", "#07364f", "#89bfd3"),
        listOf("#d4a017", "#0b2a5b", "#ffffff"), listOf("#3730a3", "#ffffff", "#f472b6"), listOf("#b91c1c", "#f5f5f5", "#111111"),
    )

    /** Real colours of some well-known clubs (names in lower case, letters and digits only). */
    private val REAL: Map<String, List<String>> = buildMap {
        fun put(c: List<String>, vararg names: String) { for (n in names) this[n] = c }
        put(listOf("#e2012d", "#111111", "#ffffff"), "t1", "sktt1", "sktelecomt1")
        put(listOf("#aa8a00", "#111111", "#ffffff"), "geng", "gengesports")
        put(listOf("#f37321", "#111111", "#ffffff"), "hanwhalifeesports", "hanwhalife")
        put(listOf("#e4002b", "#111111", "#ffffff"), "ktrolster", "kt")
        put(listOf("#111111", "#ed1c24", "#ffffff"), "g2esports", "g2")
        put(listOf("#ff5900", "#111111", "#ffffff"), "fnatic")
        put(listOf("#0c223f", "#ffffff", "#7fa7d8"), "teamliquid", "liquid")
        put(listOf("#00aeef", "#ffffff", "#0b2545"), "cloud9", "c9")
        put(listOf("#d6001c", "#111111", "#ffffff"), "100thieves")
        put(listOf("#00a651", "#ffffff", "#111111"), "flyquest")
        put(listOf("#ffe600", "#111111", "#ffffff"), "teamvitality", "vitality")
        put(listOf("#c8102e", "#ffffff", "#111111"), "jdgaming", "jdg", "jdgintelesports")
        put(listOf("#ce0037", "#111111", "#ffffff"), "sentinels")
        put(listOf("#2be22b", "#111111", "#ffffff"), "loud")
        put(listOf("#ffee00", "#111111", "#ffffff"), "natusvincere", "navi")
        put(listOf("#e43d30", "#111111", "#ffffff"), "fazeclan", "faze")
        put(listOf("#e2001a", "#ffffff", "#0b2545"), "astralis")
        put(listOf("#ffc400", "#111111", "#ffffff"), "onic", "onicesports", "onicph")
        put(listOf("#111111", "#ffffff", "#8a939c"), "teamsecret", "blacklistinternational")
    }

    private fun key(s: String) = s.lowercase().filter { it.isLetterOrDigit() }
    private fun hex(c: String) = Regex("^#[0-9a-fA-F]{6}$").matches(c)

    /** The club's three colours ([FREE] without a club). */
    fun of(org: Org?): List<String> {
        if (org == null) return FREE
        val own = org.colors.filter { hex(it) }
        if (own.isNotEmpty() && own != DEFAULT) return complete(own)
        // (The club's own word last: "Team Liquid PH" and "Liquid" wear Team Liquid's colours.)
        if (org.real) (REAL[key(org.name)] ?: REAL[key(org.short)] ?: REAL[dev.uem.em.gen.WorldGen.orgKey(org.name)])?.let { return it }
        val h = (org.look * 0x9E3779B1.toInt()) xor org.name.hashCode()
        return SCHEMES[((h xor (h ushr 16)) and 0x7fffffff) % SCHEMES.size]
    }

    /** Two colours become three: the accent is white or near-black, whichever stands out on the shirt. */
    private fun complete(c: List<String>): List<String> {
        val p = c[0]
        val s = c.getOrNull(1) ?: shade(p, 0.55)
        val a = c.getOrNull(2) ?: if (lum(p) > 0.6) "#1b1b1b" else "#f5f5f5"
        return listOf(p, s, a)
    }

    /** Relative brightness 0..1 of "#rrggbb". */
    fun lum(c: String): Double {
        val v = c.removePrefix("#").toIntOrNull(16) ?: return 0.5
        return (0.299 * (v shr 16 and 255) + 0.587 * (v shr 8 and 255) + 0.114 * (v and 255)) / 255.0
    }

    private fun shade(c: String, k: Double): String {
        val v = c.removePrefix("#").toIntOrNull(16) ?: return "#333333"
        fun ch(x: Int) = (x * k).toInt().coerceIn(0, 255)
        return "#%02x%02x%02x".format(ch(v shr 16 and 255), ch(v shr 8 and 255), ch(v and 255))
    }
}
