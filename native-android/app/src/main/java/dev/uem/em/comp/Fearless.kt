package dev.uem.em.comp

import dev.uem.em.core.Rng
import dev.uem.em.model.CompTier
import dev.uem.em.model.Competition
import dev.uem.em.model.World
import dev.uem.em.titles.TitleDef

/**
 * Draft rules of a series (MOBAs with a ban / pick draft): blind pick, and the Fearless rules across its games:
 * - none: a normal draft every game;
 * - blind: no bans, and both teams pick without seeing each other, so both can play the same champion (the owner,
 *   23 Dec 2026); every game is picked from the full pool;
 * - soft: a team cannot play a champion it played earlier in the series (its opponent may);
 * - hard: nobody can play a champion either team played earlier in the series;
 * - insane: as hard, and champions banned earlier stay banned too.
 * Each game sets its own rules per event type; a major patch can change them.
 */
object Fearless {
    const val BLIND = "blind"
    val MODES = listOf("none", BLIND, "soft", "hard", "insane")
    val LABEL = mapOf("none" to "Normal draft", BLIND to "Blind pick", "soft" to "Soft Fearless", "hard" to "Fearless", "insane" to "Insane Fearless")
    val DESC = mapOf(
        "none" to "every game is drafted from the full pool",
        BLIND to "no bans, and both teams pick without seeing each other's picks, so both can play the same champion",
        "soft" to "a team cannot play the champions it played in earlier games; its opponent still can",
        "hard" to "champions picked by either team in earlier games cannot be played again in the series",
        "insane" to "champions picked or banned in earlier games cannot be played again in the series",
    )
    /** A rule in the game's own words: heroes in Mobile Legends, Honor of Kings and Dota 2, champions in the others. */
    fun desc(mode: String, t: TitleDef) = DESC[mode]!!.replace("champions", t.charsLabel.lowercase()).replace("champion", t.charLabel.lowercase())
    val SCOPES = listOf("league", "firststand", "msi", "worlds", "nations")
    val SCOPE_LABEL = mapOf("league" to "Leagues", "firststand" to "First Stand", "msi" to "Mid-Season Invitational", "worlds" to "World Championship", "nations" to "Nations Cup")

    fun default(scope: String) = when (scope) { "firststand" -> "hard"; "msi" -> "insane"; else -> "none" }

    /**
     * Fearless needs a deep pool (long best-of-sevens use up many characters): Soft Fearless from
     * 100 characters, Fearless from 120, Insane Fearless from 150. Below 100 a game plays normal
     * drafts or blind pick; new releases can lift it over a line.
     */
    val POOL_FOR = mapOf("soft" to 100, "hard" to 120, "insane" to 150)

    /** Whether the game drafts with bans and picks, so that it can have another draft rule than its own (the MOBAs). */
    fun applies(t: TitleDef) = t.draft.mode == "sequential" && t.characters.isNotEmpty()

    /** Whether the game can play this rule (Fearless: whether its pool is deep enough). */
    fun allows(t: TitleDef, mode: String) = mode == "none" || (applies(t) && (mode == BLIND || t.characters.size >= (POOL_FOR[mode] ?: Int.MAX_VALUE)))

    /** The rules that take champions away for the rest of a series. */
    fun locksPicks(mode: String) = mode in POOL_FOR

    /** The rule actually played: a rule the pool is too small for steps down to the strongest one it allows. */
    fun effective(t: TitleDef, mode: String): String {
        var m = mode
        while (m != "none" && !allows(t, m)) m = when (m) { "insane" -> "hard"; "hard" -> "soft"; else -> "none" }
        return m
    }

    /** The modes this game's pool allows. */
    fun modesFor(t: TitleDef) = MODES.filter { allows(t, it) }

    fun rule(w: World, t: TitleDef, scope: String): String = if (!applies(t)) "none" else effective(t, w.fearlessRules["${t.id}:$scope"] ?: default(scope))

    fun scopeOf(c: Competition): String = when {
        c.tier == CompTier.WORLDS -> "worlds"
        // An event's play-in plays under the event's rule (its entrants come from the main event's routes).
        c.tier == CompTier.INTERNATIONAL && c.defKey.endsWith(":worlds:playin") -> "worlds"
        c.tier == CompTier.INTERNATIONAL && c.defKey.endsWith(":msi") || c.defKey.endsWith(":msi:playin") -> "msi"
        c.tier == CompTier.INTERNATIONAL && (c.defKey.endsWith(":fs") || c.defKey.endsWith(":fs:playin")) -> "firststand"
        c.entrants.any { it.startsWith("nations:") || it.startsWith("qual:") || it.startsWith("continent:") } -> "nations"
        c.tier == CompTier.INTERNATIONAL && (c.short.contains("FST") || c.name.contains("First Stand")) -> "firststand"
        c.tier == CompTier.INTERNATIONAL -> "msi"
        else -> "league"
    }

    /** The rule a competition's series are actually drafted with in this game. */
    fun played(t: TitleDef, c: Competition?): String = if (c == null || !applies(t)) "none" else effective(t, modeOf(c))
    fun blind(t: TitleDef, c: Competition?) = played(t, c) == BLIND

    /** Shared by live play and preparation. */
    fun locks(mode: String, a: Set<String>, b: Set<String>, bans: Set<String>): Array<Set<String>> = when (mode) {
        "soft" -> arrayOf(HashSet(a), HashSet(b))
        "hard" -> (a + b).let { arrayOf(it, it) }
        "insane" -> (a + b + bans).let { arrayOf(it, it) }
        else -> arrayOf(emptySet(), emptySet())
    }

    /** The rule a competition plays with (old saves: the boolean flag means hard Fearless). */
    fun modeOf(c: Competition): String = c.fearlessMode.ifBlank { if (c.fearless) "hard" else "none" }

    /** Set a new competition's rule from the game's current rules. */
    fun assign(w: World, t: TitleDef, c: Competition) {
        c.fearlessMode = rule(w, t, scopeOf(c))
        c.fearless = locksPicks(c.fearlessMode)
    }

    /** An event type's rule from now on: its events that have not started play under it too, those under way keep theirs. */
    fun set(w: World, t: TitleDef, scope: String, mode: String) {
        w.fearlessRules["${t.id}:$scope"] = effective(t, mode)
        for (c in w.comps) if (c.titleId == t.id && c.status == 0 && c.tier != CompTier.CUSTOM && scopeOf(c) == scope) assign(w, t, c)
    }

    /** Major patch: each event type may switch to another rule (games evolve independently). Returns patch notes. */
    fun evolve(w: World, t: TitleDef, rng: Rng): List<String> {
        if (!applies(t)) return emptyList()
        val notes = ArrayList<String>()
        for (scope in SCOPES) {
            if (!rng.chance(0.3)) continue
            val old = rule(w, t, scope)
            val opts = modesFor(t).filter { it != old }
            if (opts.isEmpty()) continue
            val next = rng.weighted(opts) { when (it) { "none" -> 3.0; "soft" -> 2.5; "hard" -> 3.0; "insane" -> 1.5; else -> 1.0 } }
            set(w, t, scope, next)
            notes.add("Draft rules — ${SCOPE_LABEL[scope]}: ${LABEL[next]} (was ${LABEL[old]}): ${desc(next, t)}.")
        }
        return notes
    }
}
