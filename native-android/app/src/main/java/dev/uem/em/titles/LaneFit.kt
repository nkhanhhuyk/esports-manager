package dev.uem.em.titles

import dev.uem.em.core.Rng
import dev.uem.em.core.clamp
import dev.uem.em.mgmt.PatchState
import dev.uem.em.model.Attrs
import dev.uem.em.model.World
import dev.uem.em.sim.Patch
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.exp
import kotlin.math.sqrt

/**
 * How well a hero can be played in a position on a patch: a soft lane lock. A hero's profile lists its own positions, and
 * there it is at home (1). Everywhere else it starts from what heroes like it can do in the position ([base]: a fighter
 * in the jungle is halfway there, an enchanter in the jungle is far off), and the patches do the rest: a change to a hero
 * opens another position to it for a while (PatchRec.laneDelta, with its own line in the patch notes), and the role
 * metas in force pull the kind of hero they ask for into a position (every mage into the bot lane of a mage APC meta, two
 * more tanks into support when supports engage). From [PLAYABLE] on teams draft it there; below, it is in the position's
 * "Unplayable" tier, and whoever plays it there anyway plays worse for it ([factor]).
 */
object LaneFit {
    const val PLAYABLE = 0.55
    /** What a player loses on a hero with no business in the position: this share of every phase rating. */
    private const val COST = 0.16
    /** How many heroes of other positions a role meta brings into the one it is about (the bot lane's own metas bring in the whole class). */
    private const val ASKED = 2

    /** A hero played in a position that is not one of its own: how well, and the role meta that asks for it ("": a patch opened the position). */
    class Guest(val fit: Double, val meta: String)

    /** One patch's positions (with the role metas in force). */
    class Table internal constructor(private val t: TitleDef, private val heroes: List<CharDef>, private val seed: String, private val open: Map<String, Map<String, Guest>>) {
        fun of(c: CharDef, role: RoleDef): Double = if (c.fits(role)) 1.0 else open[role.id]?.get(c.id)?.fit ?: base(t, c, role, seed, heroes)
        fun plays(c: CharDef, role: RoleDef): Boolean = c.fits(role) || open[role.id]?.containsKey(c.id) == true
        fun guest(c: CharDef, role: RoleDef): Guest? = if (c.fits(role)) null else open[role.id]?.get(c.id)
        /** The heroes of other positions played in [role] on this patch, the best suited first. */
        fun guests(role: RoleDef): List<CharDef> = open[role.id]?.entries?.sortedWith(compareByDescending<Map.Entry<String, Guest>> { it.value.fit }.thenBy { it.key })?.mapNotNull { t.charIndex[it.key] }.orEmpty()
        /** Every hero played in [role] on this patch: its own and the guests. */
        fun pool(role: RoleDef): List<CharDef> = heroes.filter { plays(it, role) }
    }

    private val tables = ConcurrentHashMap<String, Table>()

    /**
     * The positions of a patch under role metas as the draft knows them ([drafting]: RoleMeta.drafting, [bot]: the bot
     * lane's). [heroes]: the game's heroes on that patch (for an earlier patch without those released since: every hero
     * counts in how near its kind is to a position).
     */
    fun table(t: TitleDef, patch: Patch, drafting: String = "", bot: String = "bot-marksman", heroes: List<CharDef> = t.characters): Table {
        if (tables.size > 96) tables.clear()
        return tables.getOrPut("${t.id}|${patch.serial}|${heroes.size}|$drafting|$bot") { build(t, patch, drafting, bot, heroes) }
    }

    /** The positions as they are now. */
    fun now(w: World, t: TitleDef): Table = table(t, Patch.of(w, t), RoleMeta.drafting(w, t.id), RoleMeta.bot(w, t.id))

    private fun build(t: TitleDef, patch: Patch, drafting: String, bot: String, heroes: List<CharDef>): Table {
        val open = HashMap<String, HashMap<String, Guest>>()
        for ((key, v) in patch.lanes) {
            val c = t.charIndex[key.substringBefore('@')] ?: continue
            val role = t.roles.firstOrNull { it.id == key.substringAfter('@') } ?: continue
            if (c.fits(role)) continue
            // Rounded, so that adding up the patches in another order gives the same list.
            val fit = Math.round(clamp(base(t, c, role, patch.seedKey, heroes) + v, 0.0, 0.95) * 1000) / 1000.0
            if (fit >= PLAYABLE) open.getOrPut(role.id) { HashMap() }[c.id] = Guest(fit, "")
        }
        if (t.isMoba) for (role in t.lineupRoles.distinctBy { it.id }) {
            val pos = RoleMeta.pos(role.id)
            val atBot = pos == RoleMeta.BOT
            val here = open.getOrPut(role.id) { HashMap() }
            // A mage APC or bruiser bot lane takes the whole class in, as at home (measured metas, see RoleMeta.botExtra).
            if (atBot) for (c in heroes) if (!c.fits(role) && RoleMeta.botExtra(t, bot, c)) here[c.id] = Guest(1.0, bot)
            if (!atBot && drafting.isEmpty()) continue
            fun bias(metas: String, c: CharDef) = if (atBot) RoleMeta.botBias(bot, c, t.id) else RoleMeta.posBias(metas, pos, c)
            heroes.filter { !it.fits(role) && it.id !in here && RoleMeta.fitsMeta(drafting, bot, pos, it) }
                // The strong ones first: a role meta makes a hero of another position worth a try when the patch is good to it.
                // Rounded, so that adding up the metas in another order gives the same two.
                .map { it to Math.round((base(t, it, role, patch.seedKey, heroes) + bias(drafting, it) + (patch.charMeta[it.id] ?: 0.0) * 0.04) * 1e6) }
                .sortedWith(compareByDescending<Pair<CharDef, Long>> { it.second }.thenBy { it.first.id }).take(ASKED)
                .forEachIndexed { k, (c, _) ->
                    val meta = if (atBot) bot else drafting.split(',').filterNot { RoleMeta.isPace(it) }.maxByOrNull { bias(it, c) }.orEmpty()
                    here[c.id] = Guest(0.72 - 0.06 * k, meta)
                }
        }
        return Table(t, heroes, patch.seedKey, open)
    }

    /** VALORANT's roles are its agents' classes: how near each class is to another role. */
    private val NEAR = mapOf(
        "duelist|initiator" to 0.35, "duelist|sentinel" to 0.15, "duelist|controller" to 0.04,
        "initiator|duelist" to 0.2, "initiator|controller" to 0.2, "initiator|sentinel" to 0.3,
        "controller|initiator" to 0.15, "controller|sentinel" to 0.35, "controller|duelist" to 0.02,
        "sentinel|controller" to 0.45, "sentinel|initiator" to 0.35, "sentinel|duelist" to 0.05,
    )
    private val shares = ConcurrentHashMap<String, Map<String, Double>>()

    /** "position|class" → the share of the class's heroes that have the position in their profile. */
    private fun near(t: TitleDef, heroes: List<CharDef>): Map<String, Double> = if (!t.isMoba) NEAR else shares.getOrPut("${t.id}|${heroes.size}") {
        val out = HashMap<String, Double>()
        for ((family, l) in heroes.groupBy { RoleMeta.classFamily(it.cls) }) for (role in t.roles) out["${role.id}|$family"] = l.count { it.fits(role) }.toDouble() / l.size
        out
    }

    /**
     * A hero's fit in a position without any help from a patch: 1 in its own; elsewhere at most a half, by how many of its
     * kind are played there, with a small knack for some positions that differs from career to career.
     */
    fun base(t: TitleDef, c: CharDef, role: RoleDef, seed: String, heroes: List<CharDef> = t.characters): Double {
        if (c.fits(role)) return 1.0
        val near = near(t, heroes)
        var a = 0.0
        for ((k, cls) in c.classes.ifEmpty { listOf(c.cls) }.withIndex()) a = maxOf(a, (near["${role.id}|${RoleMeta.classFamily(cls)}"] ?: 0.0) * (if (k == 0) 1.0 else 0.8))
        return clamp(0.08 + 0.36 * sqrt(a) + Rng.derive(seed, "lane-knack", c.id, role.id).float(-0.06, 0.06), 0.02, 0.5)
    }

    /** What a hero's fit does to the player's ratings in a match: nothing from 0.9 on, down to -16 % for one with no business there. */
    fun factor(fit: Double): Double = 1.0 - COST * clamp((0.9 - fit) / 0.9, 0.0, 1.0)

    /** A lineup the coach called (MLBB's second support in mid, a mage in the Gold lane) counts as the hero's own position. */
    fun called(t: TitleDef, calls: Map<String, String>, role: RoleDef, c: CharDef): Boolean = t.id == "mlbb" && when (calls["shape"]) {
        "Double support" -> role.id == "mid" && c.healClass
        "Mage gold lane" -> role.id == "gold" && ("Mage" in c.classes || c.cls == "Mage")
        else -> false
    }

    // ------------------------------------------------------------------ patches

    /**
     * What a new patch does to the positions: it closes some that patches opened before (a strong pick sooner) and opens
     * a few new ones, mostly to heroes whose kind is near the position and first of all to those that are strong or that
     * it buffs, now and then to one nobody expects. Returns the changes ("hero@role" → shift of the fit) and their patch notes.
     */
    fun shift(w: World, t: TitleDef, kind: String, rng: Rng, buffs: Map<String, Double>, meta: Map<String, Double>): Pair<Map<String, Double>, List<String>> {
        val roles = t.lineupRoles.filter { it.id != "flex" }.distinctBy { it.id }
        if (t.characters.isEmpty() || roles.size < 2) return emptyMap<String, Double>() to emptyList()
        val open = PatchState.lanesAt(w, t)
        val out = LinkedHashMap<String, Double>()
        val notes = ArrayList<String>()
        val close = (when (kind) { "major" -> 0.4; "medium" -> 0.2; else -> 0.08 }) * (if (open.size > 2 * roles.size) 1.5 else 1.0)
        for ((key, v) in open.toSortedMap()) {
            val c = t.charIndex[key.substringBefore('@')] ?: continue
            val role = roles.firstOrNull { it.id == key.substringAfter('@') } ?: continue
            if (!rng.chance(close * (if ((meta[c.id] ?: 0.0) > 2.5) 1.4 else 1.0))) continue
            out[key] = -v
            notes.add("${c.name}: no longer played ${where(t, role)} — ${why(t, role, false, rng)}")
        }
        val n = when (kind) { "major" -> rng.int(2, 4); "medium" -> rng.int(1, 2); else -> if (rng.chance(0.45)) 1 else 0 }
        repeat(n) {
            val role = rng.pick(roles)
            val pool = t.characters.filter { c -> !c.fits(role) && "${c.id}@${role.id}" !in open && out.keys.none { it.startsWith("${c.id}@") } }
            if (pool.isEmpty()) return@repeat
            val fits = pool.map { base(t, it, role, w.seed) }
            val k = rng.weightedIndex(DoubleArray(pool.size) { fits[it] * fits[it] * (if ((buffs[pool[it].id] ?: 0.0) > 0) 3.0 else if ((buffs[pool[it].id] ?: 0.0) < 0) 0.3 else 1.0) *
                exp((meta[pool[it].id] ?: 0.0).coerceIn(-6.0, 6.0) / 2.5) })
            out["${pool[k].id}@${role.id}"] = rng.float(0.66, 0.92) - fits[k]
            notes.add("${pool[k].name}: now playable ${where(t, role)} too — ${why(t, role, true, rng)}")
        }
        return out to notes
    }

    /**
     * Players take up what a patch made playable in their position ([before]: the positions until then): about a quarter
     * of them practise a new hero at once, quick learners first and more of them when it is strong. They get nearly as
     * good on it as on their own best ones.
     */
    fun practise(w: World, t: TitleDef, before: Table?, rng: Rng) {
        if (t.characters.isEmpty()) return
        val now = now(w, t)
        val fresh = t.lineupRoles.filter { it.id != "flex" }.distinctBy { it.id }
            .associate { role -> role.id to now.guests(role).filter { c -> (now.guest(c, role)?.fit ?: 1.0) < 1.0 && before?.plays(c, role) != true }.map { it.id } }.filterValues { it.isNotEmpty() }
        if (fresh.isEmpty()) return
        val meta = Patch.of(w, t).charMeta
        for (team in w.teams) if (team.active && team.titleId == t.id) for (pid in team.roster) {
            val p = w.players[pid]
            val best = p.profChar.values.maxOrNull() ?: 60.0
            for (hero in fresh[p.mainRole] ?: continue) if (rng.chance(0.1 + 0.25 * p.attrs[Attrs.LEARNING] / 100 + 0.02 * (meta[hero] ?: 0.0).coerceIn(-5.0, 8.0)))
                p.profChar[hero] = maxOf(p.profChar[hero] ?: 0.0, clamp(best - rng.float(4.0, 24.0), 25.0, 97.0).toInt().toDouble())
        }
    }

    /** A new career, and one from before positions were soft: players know the heroes that the role metas already ask for elsewhere. */
    fun begin(w: World) {
        if (w.softLanes > 0) return
        w.softLanes = 1
        for (id in w.titles) { val t = Catalogue.get(id); if (t.characters.isNotEmpty()) practise(w, t, null, Rng.derive(w.seed, "lanes-begin", id)) }
    }

    /** Where a position is played, in the game's own words: "in the jungle", "in the EXP lane", "as a roamer", "as an initiator". */
    fun where(t: TitleDef, role: RoleDef): String {
        if (!t.isMoba) return (if (role.name.first().lowercaseChar() in "aeiou") "as an " else "as a ") + role.name.lowercase()
        return when (RoleMeta.pos(role.id)) {
            RoleMeta.JUNGLE -> if (t.id == "dota2") "as a soft support (pos 4)" else "in the jungle"
            RoleMeta.SUPPORT -> when (t.id) { "mlbb", "hok" -> "as a roamer"; "dota2" -> "as a hard support (pos 5)"; else -> "as a support" }
            RoleMeta.TOP -> when (t.id) { "mlbb" -> "in the EXP lane"; "hok" -> "in the Clash lane"; "wildrift" -> "in the Baron lane"; "dota2" -> "in the offlane (pos 3)"; else -> "in the top lane" }
            RoleMeta.BOT -> when (t.id) { "mlbb" -> "in the Gold lane"; "hok" -> "in the Farm lane"; "wildrift" -> "in the Dragon lane"; "dota2" -> "in the safe lane (pos 1)"; else -> "in the bot lane" }
            else -> if (t.id == "dota2") "in the mid lane (pos 2)" else "in the mid lane"
        }
    }

    private fun why(t: TitleDef, role: RoleDef, opens: Boolean, rng: Rng): String = rng.pick(if (!t.isMoba) when (role.id) {
        "duelist" -> if (opens) listOf("entry utility faster to use", "movement ability recharges sooner") else listOf("entry utility slower", "movement ability costs more")
        "controller" -> if (opens) listOf("smokes last longer", "can block two lines of sight at once") else listOf("smokes shorter", "fewer smokes a round")
        "sentinel" -> if (opens) listOf("traps stay active at any distance", "slows and barriers last longer") else listOf("traps switch off at a distance", "barriers weaker")
        else -> if (opens) listOf("reveals a wider area", "flashes recharge sooner") else listOf("reveal range reduced", "flashes shorter")
    } else when (RoleMeta.pos(role.id)) {
        RoleMeta.JUNGLE -> if (t.id == "dota2") (if (opens) listOf("early roams stronger", "strong without farm now") else listOf("early roams weaker", "needs farm again"))
            else if (opens) listOf("damage to monsters up", "first clear faster and healthier", "camps restore more mana") else listOf("damage to monsters down", "first clear slower")
        RoleMeta.SUPPORT -> if (opens) listOf("crowd control longer at low levels", "strong without gold now", "roams faster") else listOf("crowd control shorter at low levels", "needs gold to matter again")
        RoleMeta.TOP -> if (opens) listOf("sustain in lane up", "wins longer trades now", "base armour up") else listOf("sustain in lane down", "loses longer trades again")
        RoleMeta.BOT -> if (opens) listOf("range up", "scales better with items", "wave clear up") else listOf("range down", "item scaling reduced")
        else -> if (opens) listOf("wave clear improved", "mana costs down", "roams faster after a wave") else listOf("wave clear reduced", "mana costs up")
    })
}
