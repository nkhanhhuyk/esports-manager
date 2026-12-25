package dev.uem.em.mgmt

import dev.uem.em.core.Rng
import dev.uem.em.core.clamp
import dev.uem.em.model.Attrs
import dev.uem.em.model.World
import dev.uem.em.sim.Patch
import dev.uem.em.titles.CharDef
import dev.uem.em.titles.RoleDef
import dev.uem.em.titles.TitleDef
import kotlin.math.roundToInt

/**
 * The overpowered characters of a patch: the tier above S (the owner, 24 Dec 2026: "on top of S can u add an op tier. and in that tier shld
 * have very few heroes only like legit very few maybe sometimes 0 op heroes. op are usually those ban or pick kinda heroes thats why there
 * shld be very few and not every role/class needs to have an op hero every patch it can just range. ofc maybe once in awhile there can be
 * many op heroes … op heroes will usually get nerfed whether big or small in a bigger patch. and usually the op heroes could form the meta").
 *
 * A patch makes a character overpowered: it goes too far with one, and its strength ends above a line that no other character reaches
 * ([fresh] says how many; see [Patches.make]). Once the patch has been played, the drafts have to agree: picked or banned in most games.
 * Counted per patch, about a third have none, most of the others one or two.
 */
object Overpowered {
    /** The strength on a patch (-10..10) from which a character is overpowered, and the most that a patch gives any other. */
    const val LINE = 6.0
    const val OTHERS = 5.4
    /** A strong one that is not over the line is overpowered all the same when nobody dares to leave it open. */
    private const val NEAR = 4.8
    /** Games on a patch before its drafts have a say. */
    private const val GAMES = 25
    /** The same two lines for the guns of the shooters (a patch changes them less). */
    const val GUN_LINE = 3.6
    const val GUN_OTHERS = 3.1

    /**
     * [presence] and [bans]: the part of the patch's games it was picked or banned in, and banned in (0..1; -1 while there are too few games).
     * [free]: a draft without bans where both teams may play the same one (VALORANT, blind pick); [presence] is then the part of the teams that played it.
     */
    class Hero(val id: String, val strength: Double, val presence: Double, val bans: Double, val free: Boolean = false) {
        /** "picked or banned in 96% of games, banned in 61%", "played by 74% of the teams". */
        fun text(): String = if (presence < 0) "" else if (free) "played by ${(presence * 100).roundToInt()}% of the teams"
            else "picked or banned in ${(presence * 100).roundToInt()}% of games" + (if (bans >= 0.01) ", banned in ${(bans * 100).roundToInt()}%" else "")
    }

    /** The overpowered characters now, or on the past patch [at], the strongest first. */
    fun of(w: World, t: TitleDef, at: TierList.View? = null): Map<String, Hero> {
        if (t.characters.isEmpty()) return emptyMap()
        val meta = (at?.patch ?: Patch.of(w, t)).charMeta
        val use = at?.use ?: PatchState.usage(w, null, t.id)
        val games = if (at != null && at.games > 0) at.games.toDouble() else games(t, use)
        val free = free(use)
        return t.characters.mapNotNull { c ->
            val m = meta[c.id] ?: 0.0
            if (m < NEAR) return@mapNotNull null
            if (games < GAMES) return@mapNotNull if (m >= LINE) Hero(c.id, m, -1.0, -1.0) else null
            val u = use[c.id]
            val seen = minOf(1.0, ((u?.get(0) ?: 0) + (u?.get(2) ?: 0)) / (if (free) games * 2 else games)); val bans = minOf(1.0, (u?.get(2) ?: 0) / games)
            // (Under Fearless rules a character is gone for the rest of a series once it was picked: half of all games is nearly all it can reach there.)
            if ((m >= LINE && seen >= 0.5) || (seen >= 0.95 && bans >= 0.5)) Hero(c.id, m, seen, bans, free) else null
        }.sortedByDescending { it.strength }.associateBy { it.id }
    }

    /**
     * The games a patch's draft counts stand for. (Patches archived before 24 Dec 2026 kept only their 40 most played characters: at least as many
     * games as the most seen of them was in.)
     */
    fun games(t: TitleDef, use: Map<String, IntArray>): Double {
        var picks = 0; var most = 0
        for ((k, v) in use) if ('|' !in k && '@' !in k) { picks += v[0]; most = maxOf(most, v[0] + v[2]) }
        return maxOf(picks / (2.0 * t.teamSize), most / (if (free(use)) 2.0 else 1.0))
    }

    /** No bans at all in these counts: both teams could play the same character. */
    private fun free(use: Map<String, IntArray>) = use.values.none { it[2] > 0 }

    /** Is an overpowered character one in this position too? Where it belongs, or where it is really played: at least a fifth of its picks. */
    fun inRole(c: CharDef, role: RoleDef, use: Map<String, IntArray>): Boolean {
        val all = use[c.id]?.get(0) ?: 0
        val here = use["${c.id}@${role.id}"]?.get(0) ?: 0
        return if (all >= 10 && use.keys.any { '@' in it }) here >= all * 0.2 else c.fits(role)
    }

    /** The overpowered guns, now or on a past patch: mostly none. */
    fun guns(w: World, t: TitleDef, at: TierList.View? = null): Set<String> =
        (at?.patch ?: Patch.of(w, t)).charMeta.entries.filter { it.key.startsWith("w:") && it.value >= GUN_LINE }.mapTo(HashSet()) { it.key.removePrefix("w:") }

    // ------------------------------------------------------------------ what a new patch does

    /** How many characters a patch overshoots with: often none, mostly one or two, once in a while a whole handful. */
    internal fun fresh(kind: String, rng: Rng): Int {
        val x = rng.next()
        return when (kind) {
            "major" -> if (x < 0.20) 0 else if (x < 0.52) 1 else if (x < 0.76) 2 else if (x < 0.90) 3 else rng.int(4, 6)
            "medium" -> if (x < 0.34) 0 else if (x < 0.70) 1 else if (x < 0.88) 2 else if (x < 0.96) 3 else rng.int(4, 5)
            else -> if (x < 0.86) 0 else if (x < 0.99) 1 else 2
        }
    }

    /** What a patch takes off an overpowered character: 0 (left alone), a small nerf or a big one. The bigger patches rarely leave one alone. */
    internal fun nerf(kind: String, rng: Rng): Double = when {
        kind == "minor" -> if (rng.chance(0.38)) rng.float(0.9, 1.9) else 0.0
        !rng.chance(if (kind == "major") 0.92 else 0.88) -> 0.0
        rng.chance(0.55) -> rng.float(3.2, 6.5)
        else -> rng.float(1.2, 2.8)
    }

    /**
     * How far apart the characters are on a patch (it multiplies their strengths): it moves slowly from patch to patch. Until 24 Dec 2026 it
     * was drawn anew each time, so a character could become the strongest of a game without a word in the notes.
     */
    internal fun spread(before: Double, rng: Rng): Double {
        val want = (before + rng.normal(0.0, 0.07)).coerceIn(0.85, 1.12)
        return before + (want - before).coerceIn(-0.2, 0.2)
    }

    /**
     * Professionals take up what a patch brings to their position: a new release, and a character that became overpowered. Quick learners first,
     * and more of them the stronger it is. (A release nobody had learned was never picked or banned, however strong it was.)
     */
    internal fun learn(w: World, t: TitleDef, heroes: Map<CharDef, Double>, rng: Rng) {
        if (heroes.isEmpty()) return
        for (team in w.teams) if (team.active && team.titleId == t.id) for (pid in team.roster) {
            val p = w.players[pid]
            val role = t.role(p.mainRole)
            val best = p.profChar.values.maxOrNull() ?: 60.0
            for ((c, strength) in heroes) if (c.fits(role) && rng.chance((0.1 + 0.3 * p.attrs[Attrs.LEARNING] / 100 + 0.035 * strength).coerceIn(0.05, 0.7)))
                p.profChar[c.id] = maxOf(p.profChar[c.id] ?: 0.0, clamp(best - rng.float(3.0, 20.0), 25.0, 97.0).toInt().toDouble())
        }
    }

    /** Releases of earlier patches that hardly anybody can play (careers from before 24 Dec 2026 have some). */
    internal fun unlearned(w: World, t: TitleDef): List<CharDef> {
        val new = w.customChars.filter { it.titleId == t.id }.mapNotNull { t.charIndex[it.id] }
        if (new.isEmpty()) return emptyList()
        val pros = w.teams.filter { it.active && it.titleId == t.id }.flatMap { it.roster }.map { w.players[it] }
        return new.filter { c -> val mine = pros.filter { c.fits(t.role(it.mainRole)) }; mine.isNotEmpty() && mine.count { (it.profChar[c.id] ?: 0.0) >= 45 } < mine.size * 0.04 }
    }
}
