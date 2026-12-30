package dev.uem.em.mgmt

import dev.uem.em.core.Dates
import dev.uem.em.core.Rng
import dev.uem.em.model.CompTier
import dev.uem.em.model.Message
import dev.uem.em.model.News
import dev.uem.em.model.PatchRec
import dev.uem.em.model.World
import dev.uem.em.titles.Catalogue
import dev.uem.em.titles.CharDef
import dev.uem.em.titles.LaneFit
import dev.uem.em.titles.RoleMeta
import dev.uem.em.titles.TitleDef
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Balance patches (as in the web version): minor patches every few weeks (a handful of buffs and
 * nerfs), medium patches ten days before First Stand, MSI and Worlds (meta-shifting), and a major
 * patch the day after Worlds that also changes the game itself (objectives, economy). Every patch
 * has written notes; the cumulative effect drives the draft meta and the match engines.
 */
object Patches {
    /** Minutes from which an objective's respawn time stands for "never again" (the Rift Herald: 99). */
    const val ONCE = 60.0
    /** How the notes begin that let coaches onto the team voice in fights, and that end it (see [PatchState.comms]). */
    internal const val COMMS_ON = "Competitive rules: coaches may now join team voice during fights"
    internal const val COMMS_OFF = "Competitive rules: coach comms during fights are withdrawn"
    /** A note without the respawn time of an objective that never comes back (patches made before 24 Dec 2026 had one). */
    fun tidy(note: String) = note.indexOf(", respawn 99").let { if (it > 0) note.substring(0, it) else note }

    private fun count(w: World, t: String) = w.patches.count { it.titleId == t && it.version.substringAfterLast(' ').startsWith("${w.season % 100}.") }

    fun daily(w: World) {
        for (id in w.titles) {
            val t = Catalogue.get(id)
            val last = w.patches.lastOrNull { it.titleId == id }
            val rng = Rng.derive(w.seed, "patch", id, w.day)
            val major = w.comps.any { it.titleId == id && it.tier == CompTier.WORLDS && it.done && (it.season == w.season || it.season == w.season - 1) && it.stages.last().fixtureIds.maxOfOrNull { f -> w.fixtures[f].day }?.let { d -> d + 1 == w.day } == true }
            val medium = w.comps.any { it.titleId == id && it.season == w.season && (it.tier == CompTier.INTERNATIONAL || it.tier == CompTier.WORLDS) && !dev.uem.em.comp.Season.isEncQualifier(it) && it.startDay - 10 == w.day &&
                // One patch per event: an event with a play-in gets it before the play-in; none before the events played beside the world championship.
                !it.defKey.endsWith(":dcgi") && !dev.uem.em.comp.Wildcard.isIt(it) && w.comps.none { o -> o.season == it.season && o.defKey == it.defKey + ":playin" } }
            val minor = !major && !medium && (last == null || w.day - last.day >= 24) && rng.chance(1.0 / 9)
            if (major) make(w, t, "major", rng) else if (medium) make(w, t, "medium", rng) else if (minor) make(w, t, "minor", rng)
        }
    }

    internal fun make(w: World, t: TitleDef, kind: String, rng: Rng) {
        val n = count(w, t.id) + 1
        val version = "${w.season % 100}.$n"
        val notes = ArrayList<String>()
        val delta = HashMap<String, Double>()
        val style = HashMap<String, Double>()
        val obj = HashMap<String, Double>()
        val current = PatchState.metaOf(w, t)
        val (nChars, size) = when (kind) { "major" -> rng.int(14, 22) to 3.0; "medium" -> rng.int(9, 14) to 2.4; else -> rng.int(3, 7) to 1.4 }
        // The overpowered characters of the patch that ends (what it made of them and what the drafts did), and those this one goes too far
        // with (its own random stream).
        val opRng = Rng.derive(w.seed, "op", t.id, w.day)
        val was = Overpowered.of(w, t)
        val unlearned = Overpowered.unlearned(w, t)
        val spreadNow = PatchState.spread(w, t)
        val rawNow = PatchState.raw(w, t)
        // (Nobody the notes do not name crosses the line because the characters move apart.)
        val spread = Overpowered.spread(spreadNow, opRng).let { x -> if (t.characters.any { it.id !in was && (rawNow[it.id] ?: 0.0) * x > Overpowered.OTHERS }) minOf(x, spreadNow) else x }
        var fresh = if (t.characters.isEmpty()) 0 else Overpowered.fresh(kind, opRng)
        val stars = ArrayList<CharDef>()
        if (t.characters.isNotEmpty()) {
            val raw = rawNow
            fun note(c: CharDef, d: Double, more: String = "") = notes.add("${c.name}: ${if (d > 0) "buffed" else "nerfed"} — ${detail(t, c.cls, d > 0, rng)} (${if (d > 0) "+" else ""}${"%.1f".format(d)} meta)$more")
            // The overpowered ones first: a bigger patch nearly always takes them on, a little or a lot; a small one sometimes.
            for (h in was.values) {
                val c = t.charIndex[h.id] ?: continue
                val d = -Overpowered.nerf(kind, opRng)
                if (d < 0) { delta[c.id] = d; note(c, d, if (h.presence >= 0) ". It was ${h.text()}." else ". It was overpowered.") }
                if (((raw[c.id] ?: 0.0) * (if (d < 0) PatchState.KEPT else 1.0) + d) * spread >= Overpowered.LINE) stars.add(c)
            }
            // (The ones that stay overpowered count among the few a patch has, but for the rare one with a whole handful.)
            if (fresh in 1..3) fresh = maxOf(0, fresh - stars.size)
            // Strong picks tend to be nerfed, weak ones buffed (with surprises).
            val pool = t.characters.filter { it.id !in was }.map { it to abs(current[it.id] ?: 0.0) + rng.next() * 4 }.sortedByDescending { it.second }.take(nChars).map { it.first }
            for (c in pool) {
                val m = current[c.id] ?: 0.0
                val dir = if (rng.chance(0.75)) (if (m > 0) -1 else 1) else (if (rng.chance(0.5)) 1 else -1)
                delta[c.id] = dir * size * rng.float(0.5, 1.2)
            }
            // Who the patch goes too far with: characters somebody plays, not far from the top already, nobody it has just nerfed.
            val known = HashMap<String, Int>()
            for (team in w.teams) if (team.active && team.titleId == t.id) for (pid in team.roster) for ((k, v) in w.players[pid].profChar) if (v >= 60) known.merge(k, 1, Int::plus)
            val able = t.characters.filter { it.id !in was && (raw[it.id] ?: 0.0) > -1.5 }.associateWith { c -> (1.0 + minOf(12, known[c.id] ?: 0)) * (3.0 + (raw[c.id] ?: 0.0)).let { it * it } }
            val left = able.toMutableMap()
            // (A release can be the one: see below.)
            val release = kind != "minor" && fresh > 0 && opRng.chance(0.25)
            if (release) fresh--
            repeat(fresh) {
                val c = left.keys.toList().takeIf { it.isNotEmpty() }?.let { l -> opRng.weighted(l) { left.getValue(it) } } ?: return@repeat
                left.remove(c)
                delta[c.id] = opRng.float(6.3, 8.6) / spread - (raw[c.id] ?: 0.0) * PatchState.KEPT
                stars.add(c)
            }
            fresh = if (release) 1 else 0
            // Nobody else reaches the line: a buff goes less far, and what grew too strong unnoticed is brought back.
            for (c in t.characters) if (c.id !in was && c !in stars) {
                val r = raw[c.id] ?: 0.0; val d = delta[c.id]
                val now = (if (d == null) r else r * PatchState.KEPT + d) * spread
                if (now > Overpowered.OTHERS) delta[c.id] = (Overpowered.OTHERS - opRng.float(0.0, 1.2)) / spread - r * PatchState.KEPT
            }
            for (c in (stars.filter { it.id !in was } + pool + t.characters.filter { it.id in delta && it.id !in was })) if (c.id !in was && notes.none { it.startsWith("${c.name}:") }) {
                val d = delta[c.id] ?: continue
                if (abs(d) < 0.05) { delta.remove(c.id); continue }
                note(c, d)
            }
        } else {
            for (wc in rng.sample(t.weaponClasses, if (kind == "minor") 1 else 2)) notes.add("$wc: ${if (rng.chance(0.5)) "price lowered, damage falloff reduced" else "recoil increased, price raised"}")
        }
        // Weapon balance in shooters (the tier lists and gun picks read these).
        if (!t.isMoba) {
            val guns = Release.weaponsOf(w, t.id)
            val broken = Overpowered.guns(w, t)
            if (guns.isNotEmpty()) for (g in (rng.sample(guns, minOf(guns.size, if (kind == "minor") 1 else rng.int(2, 4))) + guns.filter { it.id in broken && (kind != "minor" || opRng.chance(0.4)) }).distinct()) {
                var d = (if (rng.chance(0.5)) 1 else -1) * size * rng.float(0.3, 0.8)
                val r = rawNow["w:${g.id}"] ?: 0.0
                // An overpowered gun is nerfed; now and then a patch makes one, else a buff ends below the line.
                if (r * spreadNow >= Overpowered.GUN_LINE) d = -abs(d) - rng.float(0.5, 2.0)
                else if (d > 0 && r > -0.5 && opRng.chance(0.10)) d = opRng.float(3.8, 5.2) / spread - r * PatchState.KEPT
                else if ((r * PatchState.KEPT + d) * spread > Overpowered.GUN_OTHERS) d = Overpowered.GUN_OTHERS / spread - r * PatchState.KEPT
                delta["w:${g.id}"] = d
                notes.add("${g.name}: ${if (d > 0) "buffed — " + rng.pick(listOf("damage falloff reduced", "price lowered", "recoil reduced", "fire rate up")) else "nerfed — " + rng.pick(listOf("price raised", "recoil increased", "damage reduced at range", "movement accuracy reduced"))}")
            }
        }
        // New fictional releases: characters (medium and major patches) and weapons (shooters).
        val released = ArrayList<CharDef>()
        if (kind != "minor") {
            val newChars = if (kind == "major") 1 + (if (rng.chance(0.4)) 1 else 0) else if (rng.chance(0.3)) 1 else 0
            // (A new release starts strong; now and then too strong.)
            repeat(newChars) { i ->
                val strong = fresh > 0 && i == 0
                Release.character(w, t, rng, delta, if (strong) opRng.float(6.3, 8.6) / spread else 0.0)?.let { notes.add(0, it) }
                val c = w.customChars.lastOrNull()?.let { t.charIndex[it.id] }
                if (c != null) { released.add(c); if (strong) stars.add(c) }
            }
            if (!t.isMoba && rng.chance(if (kind == "major") 0.6 else 0.25)) Release.weapon(w, t, rng)?.let { notes.add(0, it) }
        }
        // Positions: some heroes become playable where they were not, others lose a position a patch gave them (its own random stream).
        val before = LaneFit.now(w, t)
        val laneRng = Rng.derive(w.seed, "lanes", t.id, w.day)
        val (lanes, laneNotes) = LaneFit.shift(w, t, kind, laneRng, delta, current)
        laneNotes.asReversed().forEach { notes.add(0, it) }
        // Role metas: who the carry is, how junglers / supports / mids / tops play, the pace of games.
        if (t.isMoba) dev.uem.em.titles.RoleMeta.shift(w, t, kind, rng, stars, opRng).asReversed().forEach { notes.add(0, it) }
        // Items: buffs and nerfs (scale of the item's stats), a new item now and then on a major patch.
        if (t.isMoba && dev.uem.em.titles.Items.hasItems(t.id)) {
            // Items without stats in the data (pure actives) are not patched: the note could show no change.
            val items = dev.uem.em.titles.Items.of(w, t.id).filter { it.type != "movement" && it.stats.values.any { v -> v != 0.0 } }
            val n = when (kind) { "major" -> rng.int(4, 8); "medium" -> rng.int(2, 4); else -> if (rng.chance(0.4)) 1 else 0 }
            for (it in rng.sample(items, minOf(n, items.size))) {
                val old = w.itemMods[it.id] ?: 1.0
                val d = rng.float(0.04, 0.12) * (if (old > 1.15) -1 else if (old < 0.85) 1 else if (rng.chance(0.5)) 1 else -1)
                val now = (old * (1 + d)).coerceIn(0.7, 1.35)
                w.itemMods[it.id] = now
                val pct = ((now / old - 1) * 100).roundToInt()
                notes.add("Item — ${it.name}: ${if (now > old) "buffed" else "nerfed"} (${if (pct > 0) "+" else ""}$pct% stats; ${itemStatText(it, old, now)})")
            }
            if (kind == "major" && rng.chance(0.35)) Release.item(w, t, rng)?.let { notes.add(0, it) }
        }
        // Runes / emblems / arcana / talents: some raised or lowered, a new fictional one now and then.
        if (t.isMoba) {
            val rs = dev.uem.em.titles.Runes.of(w, t.id).filter { (t.id != "dota2" || it.slot == "facet" || rng.chance(0.02)) && dev.uem.em.titles.Neutrals.scalable(it.stats) }
            val n = when (kind) { "major" -> rng.int(2, 5); "medium" -> rng.int(1, 3); else -> if (rng.chance(0.3)) 1 else 0 }
            for (r in rng.sample(rs, minOf(n, rs.size))) {
                val old = w.runeMods[r.id] ?: 1.0
                val d = rng.float(0.1, 0.3) * (if (old > 1.2) -1 else if (old < 0.8) 1 else if (rng.chance(0.5)) 1 else -1)
                val now = (old * (1 + d)).coerceIn(0.5, 1.6)
                w.runeMods[r.id] = now
                notes.add("${dev.uem.em.titles.Runes.KIND[t.id]?.removeSuffix("s") ?: "Rune"} — ${r.name}: ${if (now > old) "buffed" else "nerfed"} (${dev.uem.em.titles.Neutrals.changeText(r.stats, old, now)})")
            }
            if (kind == "major" && rng.chance(0.35)) Release.rune(w, t, rng)?.let { notes.add(0, it) }
        }
        // Spells: buffs and nerfs (cooldown and strength), a spell taken out of the game or brought back, a new fictional one.
        if (t.isMoba && dev.uem.em.titles.Spells.slots(t.id) > 0) {
            val S = dev.uem.em.titles.Spells
            val pool = S.of(w, t.id)
            val n = when (kind) { "major" -> rng.int(1, 3); "medium" -> if (rng.chance(0.6)) 1 else 0; else -> if (rng.chance(0.15)) 1 else 0 }
            for (sp in rng.sample(pool, minOf(n, pool.size))) {
                val old = w.spellMods[sp.id] ?: 1.0
                val d = rng.float(0.08, 0.2) * (if (old > 1.15) -1 else if (old < 0.85) 1 else if (rng.chance(0.5)) 1 else -1)
                val now = (old * (1 + d)).coerceIn(0.6, 1.5)
                w.spellMods[sp.id] = now
                val pct = ((now / old - 1) * 100).roundToInt()
                notes.add("Spell — ${sp.name}: ${if (now > old) "buffed" else "nerfed"} (cooldown ${(sp.cd / old).roundToInt()} s → ${(sp.cd / now).roundToInt()} s; strength ${if (pct > 0) "+" else ""}$pct%)")
            }
            if (kind == "major") {
                // Never Flash / Flicker or the jungle spell: the game would not be playable.
                val removable = pool.filter { it.effect != "blink" && it.effect != "smite" }
                if (removable.size > S.slots(t.id) + 2 && rng.chance(0.12)) rng.pick(removable).let { sp -> w.removedSpells.add(sp.id); notes.add("Spell — ${sp.name} removed from the game.") }
                else if (w.removedSpells.any { id -> S.all(w, t.id).any { it.id == id } } && rng.chance(0.4)) {
                    val back = w.removedSpells.first { id -> S.all(w, t.id).any { it.id == id } }
                    w.removedSpells.remove(back); notes.add("Spell — ${S.get(w, back)?.name ?: back} returns to the game.")
                }
                if (rng.chance(0.25)) Release.spell(w, t, rng)?.let { notes.add(0, it) }
            }
        }
        // Neutral objectives: a kind's buff raised or lowered (every number of it), a new fictional kind now and then.
        if (t.isMoba) {
            val kinds = dev.uem.em.titles.Neutrals.of(w, t.id).filter { dev.uem.em.titles.Neutrals.scalable(it.stats) }
            val n = when (kind) { "major" -> rng.int(1, 3); "medium" -> if (rng.chance(0.6)) 1 else 0; else -> 0 }
            for (k in rng.sample(kinds, minOf(n, kinds.size))) {
                val old = w.neutralMods[k.id] ?: 1.0
                val d = rng.float(0.1, 0.25) * (if (old > 1.2) -1 else if (old < 0.8) 1 else if (rng.chance(0.5)) 1 else -1)
                val now = (old * (1 + d)).coerceIn(0.6, 1.5)
                w.neutralMods[k.id] = now
                notes.add("Objective — ${k.name}: ${if (now > old) "buffed" else "nerfed"} (${dev.uem.em.titles.Neutrals.changeText(k.stats, old, now)})")
            }
            if (kind == "major" && rng.chance(0.3)) Release.neutral(w, t, rng)?.let { notes.add(0, it) }
        }
        // (The strategy the overpowered characters are best at gains: teams build around them.)
        val theirs = stars.firstOrNull()?.takeIf { opRng.chance(0.7) }?.let { c -> t.styles.maxByOrNull { s -> stars.sumOf { it.styles[s] ?: 5.0 } + (c.styles[s] ?: 5.0) } }
        if (kind != "minor") for (s in (listOfNotNull(theirs) + rng.sample(t.styles, if (kind == "major") 3 else 2)).distinct().take(if (kind == "major") 3 else 2)) {
            val d = rng.float(0.03, 0.12) * (if (rng.chance(0.5) || s == theirs) 1 else -1)
            style[s] = d
            notes.add("Meta: ${s} strategies ${if (d > 0) "stronger" else "weaker"} (${if (d > 0) "+" else ""}${(d * 100).roundToInt()}%)")
        }
        if (kind == "major") {
            if (t.moba != null) for (o in rng.sample(t.moba.objectives, rng.int(1, 3))) {
                val v = rng.float(0.75, 1.35)
                val r = rng.float(0.7, 1.3)
                obj[o.id] = v
                val back = o.respawn < ONCE
                if (back) obj["${o.id}@respawn"] = r
                notes.add("${o.name}: reward ${if (v > 1) "increased" else "reduced"} ${(abs(v - 1) * 100).roundToInt()}%" + if (back) ", respawn ${"%.1f".format(o.respawn)} → ${"%.1f".format(o.respawn * r)} min" else "")
            }
            if (t.tactical != null) {
                val e = rng.float(-0.04, 0.04)
                obj["defender"] = e
                notes.add("Round balance: defenders ${if (e > 0) "gain" else "lose"} a small edge (${if (e > 0) "+" else ""}${"%.2f".format(e)})")
                val b = rng.float(0.9, 1.12)
                obj["fullbuy"] = b
                notes.add("Economy: full buy costs ${if (b > 1) "rise" else "fall"} ${(abs(b - 1) * 100).roundToInt()}%")
            }
        }
        if (kind == "major") notes.addAll(dev.uem.em.comp.Fearless.evolve(w, t, rng))
        // Competition formats (seeds, play-ins, stages, qualification, franchising): reviewed every few seasons, never mid-season.
        if (kind == "major") notes.addAll(dev.uem.em.comp.Formats.evolve(w, t, Rng.derive(w.seed, "formats", t.id, w.season)))
        // Shooter map pools: a map may leave, a real one return or a new fictional map arrive (from next season).
        if (kind == "major" && !t.isMoba) MapPools.patch(w, t, "${t.short} $version", Rng.derive(w.seed, "mappool", t.id, w.season)).asReversed().forEach { notes.add(0, it) }
        // Competitive ruleset: coach comms in fights (MOBAs), introduced or withdrawn with a major patch.
        if (kind == "major" && t.isMoba) {
            if (t.id !in w.coachCommsTitles && rng.chance(0.4)) {
                w.coachCommsTitles.add(t.id)
                notes.add(0, "$COMMS_ON — three times per game, 45 seconds each. Each competition decides whether to allow it.")
            } else if (t.id in w.coachCommsTitles && rng.chance(0.15)) {
                w.coachCommsTitles.remove(t.id)
                notes.add(0, "$COMMS_OFF (competitions can still allow them).")
            }
        }
        // The patch that ends now keeps what was played on it; the new one starts counting.
        w.patches.lastOrNull { it.titleId == t.id }?.let { prev -> if (prev.usage.isEmpty()) { prev.games = Overpowered.games(t, PatchState.usage(w, null, t.id)).roundToInt(); prev.usage = PatchState.usageOf(w, t.id) } }
        w.patchRun.keys.removeAll { it.startsWith("${t.id}|") }
        w.patches.add(PatchRec(t.id, "${t.short} $version", w.day, kind, notes, delta, style, obj, roleMetas = RoleMeta.current(w, t.id).joinToString(","), laneDelta = lanes, spread = spread))
        LaneFit.practise(w, t, before, laneRng)
        PatchState.metaOf(w, t).let { m -> Overpowered.learn(w, t, (released + stars + unlearned).distinct().associateWith { m[it.id] ?: 0.0 }, opRng) }
        // Every team has to relearn part of the game; good analysts and draft coaches lose less.
        val drop = when (kind) { "major" -> 8.0; "medium" -> 4.0; else -> 1.5 }
        for (team in w.teams) if (team.active && team.titleId == t.id) team.metaAdapt = dev.uem.em.core.clamp(team.metaAdapt - drop * (1.15 - 0.6 * Staffing.adaptLevel(w, team) / 100), 30.0, 99.0)
        val label = when (kind) { "major" -> "Major patch"; "medium" -> "Patch"; else -> "Minor patch" }
        w.news.add(News(w.day, "$label ${t.short} $version", notes.take(3).joinToString("; ") + if (notes.size > 3) "; …" else ""))
        val broken = stars.filter { it.id !in was }
        if (broken.isNotEmpty()) w.news.add(News(w.day, "${t.short} $version: ${broken.joinToString(", ") { it.name }} ${if (broken.size == 1) "looks" else "look"} overpowered",
            "Players and analysts expect ${if (broken.size == 1) "it" else "them"} to be picked or banned in almost every draft until the next bigger patch."))
        if (w.userOrg >= 0 && w.orgs[w.userOrg].teams.any { w.teams[it].titleId == t.id }) w.inbox.add(Message(w.day, "${t.short} patch notes", "$label ${t.short} $version", notes.joinToString("\n")))
    }

    private val STAT_LABEL = mapOf("ad" to "physical attack", "ap" to "magic power", "hp" to "health", "armor" to "armour", "mr" to "magic resistance", "as" to "attack speed",
        "crit" to "critical chance", "haste" to "ability haste", "pen" to "penetration", "ls" to "life steal", "ms" to "move speed", "mspct" to "move speed", "mana" to "mana")

    /** The item's main stats before and after a change, e.g. "physical attack 75 → 81" (with earlier patches included). */
    private fun itemStatText(it: dev.uem.em.titles.ItemDef, old: Double, now: Double): String =
        it.stats.entries.sortedByDescending { e -> e.value }.take(2).joinToString(", ") { (k, v) ->
            val a = v * old; val b = v * now
            fun f(x: Double) = if (abs(x) >= 10) x.roundToInt().toString() else "%.1f".format(x)
            "${STAT_LABEL[k] ?: k} ${f(a)} → ${f(b)}"
        }

    private fun detail(t: TitleDef, cls: String, buff: Boolean, rng: Rng): String {
        val c = cls.lowercase()
        val opts = when {
            c.contains("mage") || c.contains("nuker") -> if (buff) listOf("ability damage up", "mana costs reduced", "cooldowns shortened") else listOf("ability damage down", "cooldowns lengthened", "scaling reduced")
            c.contains("marksman") || c.contains("carry") -> if (buff) listOf("attack speed up", "early damage up", "range increased") else listOf("attack damage down", "late-game scaling reduced", "mobility reduced")
            c.contains("tank") || c.contains("guardian") -> if (buff) listOf("base armour up", "crowd control longer", "health growth up") else listOf("crowd control shorter", "resistances down", "engage cooldown longer")
            c.contains("assassin") -> if (buff) listOf("burst damage up", "dash cooldown reduced") else listOf("burst damage down", "escape cooldown longer")
            c.contains("support") || c.contains("enchanter") || c.contains("healer") -> if (buff) listOf("heals and shields stronger", "utility cooldowns shortened") else listOf("shields weaker", "heal ratios reduced")
            else -> if (buff) listOf("base stats up", "core ability stronger") else listOf("base stats down", "core ability weaker")
        }
        return rng.pick(opts)
    }
}

/** Cumulative patch state of a title (what the draft and engines read). */
object PatchState {
    private val baseCache = java.util.concurrent.ConcurrentHashMap<String, Map<String, Double>>()

    // (A rebuilt amateur season is played on its career's patches: World.gameSeed.)
    // (By how many characters the game has: a new one gets its place in the meta on the day it comes out, not when the app is opened next.)
    private fun base(w: World, t: TitleDef): Map<String, Double> = baseCache.getOrPut("${w.gameSeed}|${t.id}|${t.characters.size}|${w.metaRule}") {
        val rng = Rng.derive(w.gameSeed, "meta", t.id)
        val m = t.characters.associateTo(LinkedHashMap()) { it.id to (rng.normal(0.0, 2.6)).coerceIn(-10.0, 10.0) }
        if (w.metaRule == 0) return@getOrPut m
        // The balance a career starts with has as few overpowered characters as any patch: the strongest of the draw, the next ones end below
        // the line. (What a patch adds later starts from the middle: the draw stays the same with it.)
        val spread = launch(w, t)
        val r = Rng.derive(w.gameSeed, "op", t.id)
        val real = t.characters.map { it.id }.filter { "-new-" !in it }
        val top = real.sortedByDescending { m[it] }.take(Overpowered.fresh("medium", r)).toSet()
        for (id in m.keys.toList()) {
            if (id in top) m[id] = r.float(6.3, 8.4) / spread
            else if (id !in real) m[id] = m.getValue(id).coerceIn(-2.0, 2.0)
            else if (m.getValue(id) * spread > Overpowered.OTHERS) m[id] = (Overpowered.OTHERS - (m.getValue(id) * spread - Overpowered.OTHERS) * 0.5).coerceAtLeast(2.0) / spread
        }
        m
    }

    /** How far apart the characters are at a career's start. */
    private fun launch(w: World, t: TitleDef): Double = Rng.derive(w.gameSeed, "spread", t.id, 0).next().let { if (w.metaRule == 0) 0.55 + 0.9 * it else 0.88 + 0.22 * it }

    /** How far apart the characters are after the title's first [k] patches: some patches are more balanced than others. */
    fun spread(w: World, t: TitleDef, k: Int = Int.MAX_VALUE): Double {
        var i = 0; var last: dev.uem.em.model.PatchRec? = null
        for (p in w.patches) if (p.titleId == t.id) { if (i >= k) break; last = p; i++ }
        return if (last == null) launch(w, t) else if (last.spread > 0) last.spread else 0.55 + 0.9 * Rng.derive(w.gameSeed, "spread", t.id, i).next()
    }

    /** The characters' strengths before [spread], after the title's first [k] patches. */
    fun raw(w: World, t: TitleDef, k: Int = Int.MAX_VALUE): HashMap<String, Double> {
        val m = HashMap(base(w, t))
        val out = HashSet<String>()
        var i = 0
        for (p in w.patches) if (p.titleId == t.id) {
            if (i++ < k) for ((key, v) in p.charDelta) { m[key] = ((m[key] ?: 0.0) * KEPT + v).coerceIn(-10.0, 10.0); if ("-new-" in key) out.add(key) }
            // (A character that a later patch brought was not there yet.)
            else for (key in p.charDelta.keys) if ("-new-" in key && key !in out) m.remove(key)
        }
        return m
    }

    /** What is left of a strength once a patch changes it (then the change is added). */
    const val KEPT = 0.97

    fun metaOf(w: World, t: TitleDef): Map<String, Double> = metaAt(w, t, Int.MAX_VALUE)

    fun current(w: World, t: TitleDef) = w.patches.lastOrNull { it.titleId == t.id }

    /** The positions open to characters of other positions after the title's first [k] patches: "character@role" to how much the patches raised the fit. */
    fun lanesAt(w: World, t: TitleDef, k: Int = Int.MAX_VALUE): Map<String, Double> {
        val m = HashMap<String, Double>()
        var i = 0
        for (p in w.patches) if (p.titleId == t.id) { if (i++ >= k) break; for ((key, v) in p.laneDelta) m[key] = (m[key] ?: 0.0) + v }
        return m.filterValues { it > 0.001 }
    }

    /**
     * The balance state after the title's first [k] patches (0 = launch): the same computation as [metaOf]
     * on the patches up to then, so a past patch's meta is reproduced from the saved patch records.
     */
    fun metaAt(w: World, t: TitleDef, k: Int): Map<String, Double> {
        val m = raw(w, t, k)
        val spread = spread(w, t, k)
        for (key in m.keys.toList()) m[key] = (m[key]!! * spread).coerceIn(-10.0, 10.0)
        return m
    }

    /** Styles and objective modifiers after the first [k] patches. */
    fun patchAt(w: World, t: TitleDef, k: Int): dev.uem.em.sim.Patch {
        val styles = HashMap<String, Double>(); for (s in t.styles) styles[s] = 1.0
        val obj = HashMap<String, Double>()
        var i = 0
        for (p in w.patches) if (p.titleId == t.id) {
            if (i++ >= k) break
            for ((key, v) in p.styleDelta) styles[key] = dev.uem.em.core.clamp((styles[key] ?: 1.0) + v, 0.7, 1.3)
            for ((key, v) in p.objMods) obj[key] = if (key == "defender") (obj[key] ?: 0.0) + v else dev.uem.em.core.clamp((obj[key] ?: 1.0) * v, 0.5, 2.0)
        }
        return dev.uem.em.sim.Patch(metaAt(w, t, k), styles, obj, w.gameSeed, k, lanesAt(w, t, k))
    }

    /**
     * The current patch's usage, most played first: "key:games:wins:bans;..." The top 40 characters, then the dozen most
     * played in a position that is not one of their own ("character@role").
     */
    fun usageOf(w: World, titleId: String): String {
        val t = Catalogue.get(titleId)
        val mine = w.patchRun.entries.filter { it.key.startsWith("$titleId|") }.map { it.key.substringAfter('|') to it.value }.sortedByDescending { it.second[0] + it.second[2] }
        val guests = mine.filter { (k, _) -> '@' in k && t.charIndex[k.substringBefore('@')]?.fits(t.role(k.substringAfter('@'))) == false }.take(12)
        return (mine.filter { '@' !in it.first }.take(40) + guests).joinToString(";") { (k, v) -> "$k:${v[0]}:${v[1]}:${v[2]}" }
    }

    /** A patch's usage as key → games, wins, bans (the live counter for the game's current patch). */
    fun usage(w: World, rec: dev.uem.em.model.PatchRec?, titleId: String): Map<String, IntArray> {
        val cur = w.patches.lastOrNull { it.titleId == titleId }
        if (rec == null || rec === cur) return w.patchRun.entries.filter { it.key.startsWith("$titleId|") }.associate { it.key.substringAfter('|') to it.value }
        return rec.usage.split(';').filter { it.isNotBlank() }.mapNotNull { e -> val x = e.split(':'); if (x.size < 4) null else x.dropLast(3).joinToString(":") to intArrayOf(x[x.size - 3].toInt(), x[x.size - 2].toInt(), x[x.size - 1].toInt()) }.toMap()
    }

    /** The season a patch belongs to (its version "27.3" → 2027). */
    /** Were coaches allowed on a MOBA's team voice in fights on a day? From the patches that changed the rule. */
    fun comms(w: World, titleId: String, day: Int): Boolean {
        val rules = w.patches.filter { it.titleId == titleId }.mapNotNull { p -> p.notes.firstNotNullOfOrNull { if (it.startsWith(Patches.COMMS_ON)) true else if (it.startsWith(Patches.COMMS_OFF)) false else null }?.let { p.day to it } }
        return rules.lastOrNull { it.first <= day }?.second ?: rules.firstOrNull()?.second?.not() ?: (titleId in w.coachCommsTitles)
    }

    fun seasonOf(rec: dev.uem.em.model.PatchRec): Int = rec.version.substringAfterLast(' ').substringBefore('.').toIntOrNull()?.let { 2000 + it } ?: dev.uem.em.core.Dates.year(rec.day)
}
