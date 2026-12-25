package dev.uem.em.mgmt

import dev.uem.em.core.formatMoney
import dev.uem.em.game.BoxStore
import dev.uem.em.model.*
import dev.uem.em.sim.Weapons
import dev.uem.em.titles.Catalogue
import dev.uem.em.titles.CharDef
import kotlin.math.roundToInt

/**
 * Skins of a world championship, released when its main event ends: the champions' bundle (one signature skin for every
 * champion who played, in position order) and, as a category of their own, the MVP skins: one for the event's MVP and one
 * for the MVP of the final. The rules (the owner, 23 Dec 2026): no two champions choose the same character; the final's
 * MVP takes none of the champions' and the event's MVP neither one of those nor the final MVP's, unless they played for
 * another team; and whoever already has skins, of either kind, tries not to choose one of those characters again.
 */
object ChampionshipSkins {
    /** Counter-Strike guns by weapon class, the best known of each first. */
    private val GUNS = mapOf("Rifle" to listOf("ak47", "m4a1s", "m4a4", "aug", "sg553", "galil", "famas"), "Sniper" to listOf("awp", "ssg08"),
        "Pistol" to listOf("deagle", "usp", "glock", "p250", "fiveseven", "tec9", "cz75"), "SMG" to listOf("mp9", "mac10", "p90", "mp7", "ump45", "mp5sd", "bizon"),
        "Shotgun" to listOf("xm1014", "nova", "mag7", "sawedoff"), "Heavy" to listOf("negev"))

    /** What a player would have a skin made for, the most wanted first, and how good they are on each. */
    private class Wishes(val ids: List<String>, val worth: Map<String, Double>)

    /**
     * The characters (guns in Counter-Strike) of [p]: those they did best with at the event ([played]), then their best
     * ones; what they already have a skin of ([mine]) after everything else they play; last the rest of their position.
     */
    private fun wishes(p: Player, title: String, played: List<String>, mine: Set<String>): Wishes {
        val before = p.path?.gameChange?.takeIf { p.titleId != title && it.from == title }
        val worth = HashMap<String, Double>()
        val rest: List<String>
        if (title == "cs2") {
            val classes = before?.weapons ?: p.profWeapon
            for ((category, guns) in GUNS) guns.forEachIndexed { i, gun -> worth["cs2|$gun"] = (classes[category] ?: 0.0) - 6 * i }
            rest = emptyList()
        } else {
            val t = Catalogue.get(title)
            for ((id, v) in before?.characters ?: p.profChar) if (id in t.charIndex) worth[id] = v
            val roles = Champions.rolesIn(p, title).map { t.role(it) }
            rest = t.characters.sortedWith(compareByDescending<CharDef> { c -> roles.any { c.fits(it) } }.thenBy { it.id }).map { it.id }
        }
        val known = (played + worth.keys.sortedWith(compareByDescending<String> { worth[it] }.thenBy { it })).distinct()
        return Wishes((known.filter { it !in mine } + known + rest).distinct(), worth)
    }

    /**
     * One for each, never the same twice: everyone asks for what they want most, and what two want goes to the one who is
     * better on it (then to the earlier position); the other one asks for their next.
     */
    private fun share(wishes: List<Wishes>): List<String> {
        val holder = HashMap<String, Int>(); val next = IntArray(wishes.size)
        for (first in wishes.indices) {
            var i = first
            while (true) {
                val id = wishes[i].ids.getOrNull(next[i]++) ?: break
                val j = holder.putIfAbsent(id, i) ?: break
                val a = wishes[i].worth[id] ?: 0.0; val b = wishes[j].worth[id] ?: 0.0
                if (a > b || (a == b && i < j)) { holder[id] = i; i = j }
            }
        }
        val got = Array(wishes.size) { "" }
        for ((id, i) in holder) got[i] = id
        return got.toList()
    }

    /** What is shown for a skin; the club's crest when a game has neither characters nor guns. */
    private fun nameOf(title: String, id: String) = when {
        id.isEmpty() -> "Club crest"
        title == "cs2" -> Weapons.byId(title, id.substringAfter('|')).name
        else -> Catalogue.get(title).charIndex.getValue(id).name
    }

    /** The championships that have skins, for what a player already has. */
    private fun released(w: World) = w.comps.filter { it.skinLine != null || it.mvpSkins.isNotEmpty() }

    /** What [pid] already has a skin of. */
    private fun has(released: List<Competition>, pid: Int): MutableSet<String> {
        val out = HashSet<String>()
        for (c in released) {
            c.skinLine?.designs?.forEach { if (it.player == pid) out.add(it.target) }
            for (s in c.mvpSkins) if (s.player == pid) out.add(s.target)
        }
        return out
    }

    /** A game's world championship (its main event) that has been played. */
    private fun worlds(c: Competition) = c.done && c.tier == CompTier.WORLDS && c.customId < 0 &&
        c.defKey == "${c.titleId}:worlds" && !c.name.endsWith("(cancelled)")

    /** Launch at the main event's finish only. No page reads or extra simulation draws. */
    fun launch(w: World, c: Competition) {
        if (!worlds(c) || c.skinLine != null) return
        val team = w.teams.getOrNull(c.placements.firstOrNull() ?: -1)
        val org = team?.takeIf { it.nationalOf.isEmpty() && it.parentId < 0 }?.let { w.orgs.getOrNull(it.orgId) }
        // The champions choose first: everyone who played for them, in position order (the substitutes after the starting five).
        val designs = if (team == null || org == null) emptyList() else champions(w, c, Champions.squad(w, c, team.id).all)
        launchMvp(w, c, designs, released(w), sell = true)
        if (team == null || org == null || designs.isEmpty()) return
        // One bundle per buyer, regardless of the number of substitutes who played.
        val sold = buyers(org)
        val revenue = 3 * sold
        val gained = fans(w, org, sold)
        c.skinLine = ChampionshipLine(team.id, designs, sold, revenue, gained)
        if (revenue > 0) Economy.ledger(w, org, "championship-skins", revenue.toDouble(),
            "${c.season} · ${Catalogue.get(c.titleId).short} · ${dev.uem.em.core.counted(sold, "championship bundle")}")
        w.news.add(News(w.day, "Championship skins released",
            "${dev.uem.em.core.counted(designs.size, "signature skin")} launched together: ${designs.joinToString { "${it.handle} – ${it.name}" }}. Fans bought ${"%,d".format(sold)} bundles, earning the club ${formatMoney(revenue.toDouble())}.",
            listOf(team.id)))
    }

    /** The champions' skins, all different (see [share]). */
    private fun champions(w: World, c: Competition, squad: List<Int>): List<SignatureSkin> {
        val before = released(w); val series = c.stages.flatMap { it.fixtureIds }
        val got = share(squad.map { wishes(w.players[it], c.titleId, heroes(w, series, it) { l -> l.sum() }, has(before, it)) })
        return squad.mapIndexed { i, pid -> SignatureSkin(pid, w.players[pid].handle, got[i], nameOf(c.titleId, got[i])) }
    }

    private fun buyers(org: Org): Int {
        Supporters.ensure(org)
        val buyers = org.fanSeg[0] * 0.08 + org.fanSeg[1] * 0.01 + org.fanSeg[2] * 0.025 + org.fanSeg[3] * 0.04
        return (buyers * Commerce.merchFactor(org)).coerceIn(0.0, 250000.0).toInt()
    }

    /** New international fans from skins sold. */
    private fun fans(w: World, org: Org, sold: Int): Int {
        val before = org.fans
        Supporters.add(w, org, 3, sold * 0.04)
        return (org.fans - before).roundToInt()
    }

    /**
     * The MVP skins of a finished world championship. The final MVP's is made for the character of their best game in the
     * final, the event MVP's for the one they won most with at the event. Nothing of the champions' [bundle] comes twice,
     * nor the final MVP's skin; only an event MVP of another team is free to have the same. Sold by the club they played
     * for, at half the bundle's buyers and 5 a skin.
     */
    private fun launchMvp(w: World, c: Competition, bundle: List<SignatureSkin>, released: List<Competition>, sell: Boolean) {
        if (c.mvpSkins.isNotEmpty()) return
        val final = c.stages.flatMap { it.bracket }.lastOrNull { it.isFinal && it.fixtureId >= 0 }?.fixtureId ?: -1
        val winners = c.placements.firstOrNull() ?: -1
        val taken = bundle.mapTo(HashSet()) { it.target }
        val chosen = HashMap<Int, MutableSet<String>>().also { m -> for (d in bundle) m.getOrPut(d.player) { HashSet() }.add(d.target) }
        val out = ArrayList<MvpSkin>()
        for ((kind, pid) in listOf("finals" to (w.fixtures.getOrNull(final)?.mvp ?: -1), "worlds" to c.mvp)) {
            val p = w.players.getOrNull(pid) ?: continue
            val team = w.teams.getOrNull(c.pstats[pid]?.teamId ?: p.teamId) ?: continue
            if (team.nationalOf.isNotEmpty()) continue
            val org = w.orgs.getOrNull(team.orgId) ?: continue
            val played = if (kind == "finals") heroes(w, listOf(final), pid) { it.maxOf { g -> g } }
                else heroes(w, c.stages.flatMap { it.fixtureIds }, pid) { it.sum() }
            val own = chosen.getOrPut(pid) { HashSet() }
            val free = kind == "worlds" && team.id != winners
            val id = wishes(p, c.titleId, played, has(released, pid) + own).ids.firstOrNull { free || it !in taken }.orEmpty()
            taken.add(id); own.add(id)
            val sold = if (sell) buyers(org) / 2 else 0
            val revenue = 5 * sold
            val gained = if (sold > 0) fans(w, org, sold) else 0
            // The event's MVP first in the record.
            out.add(0, MvpSkin(kind, pid, team.id, p.handle, id, nameOf(c.titleId, id), sold, revenue, gained))
            if (revenue > 0) Economy.ledger(w, org, "mvp-skins", revenue.toDouble(), "${c.season} · ${Catalogue.get(c.titleId).short} · ${label(kind)} skin of ${p.handle}: $sold sold")
        }
        if (out.isEmpty()) return
        c.mvpSkins = out
        if (sell) w.news.add(News(w.day, "MVP skins released: ${out.map { it.handle }.distinct().joinToString(" and ")}",
            out.joinToString(" ") { "${label(it.kind)} ${it.handle}: ${it.name}, ${"%,d".format(it.sold)} sold." }, out.map { it.team }.distinct()))
    }

    fun label(kind: String) = if (kind == "finals") "Finals MVP" else "Worlds MVP"

    /** The characters a player played in these series (box scores in memory), best first by [worth] of their winning games' ratings. */
    private fun heroes(w: World, fixtures: List<Int>, pid: Int, worth: (List<Double>) -> Double): List<String> {
        val by = HashMap<String, MutableList<Double>>()
        for (f in fixtures) for (g in BoxStore.cached(w, f)?.games.orEmpty()) for (l in g.lines)
            if (l.playerId == pid && l.charId.isNotEmpty()) by.getOrPut(l.charId) { ArrayList() }.add(l.rating + if (l.team == g.winner) 1.0 else 0.0)
        return by.entries.sortedWith(compareByDescending<Map.Entry<String, List<Double>>> { worth(it.value) }.thenBy { it.key }).map { it.key }
    }

    /**
     * Careers from before these rules (23 Dec 2026): the world championships already played get MVP skins if they have
     * none yet, without sales. Where two champions of one team had been given the same skin, the one who is better on it
     * keeps it and the other one gets their next choice; an MVP skin that repeats what it may not changes likewise
     * (names, sales and everything else of the record stay).
     */
    fun backfill(w: World) {
        val open = w.comps.filter { worlds(it) && (it.mvpSkins.isEmpty() || mixed(it)) }
        if (open.isEmpty()) return
        val released = released(w).toMutableList()
        for (c in open) {
            c.skinLine?.let { line -> c.skinLine = line.copy(designs = apart(w, c, line.designs, released)) }
            if (c.mvpSkins.isEmpty()) launchMvp(w, c, c.skinLine?.designs.orEmpty(), released, sell = false) else settle(w, c, released)
            if (c !in released && c.mvpSkins.isNotEmpty()) released.add(c)
        }
    }

    /** Whether a collection breaks the rules: two champions with one skin, or an MVP skin that somebody else has. */
    private fun mixed(c: Competition): Boolean {
        val line = c.skinLine?.designs.orEmpty().map { it.target }.filter { it.isNotEmpty() }
        val final = c.mvpSkins.firstOrNull { it.kind == "finals" }?.target.orEmpty()
        val event = c.mvpSkins.firstOrNull { it.kind == "worlds" && it.team == c.placements.firstOrNull() }?.target.orEmpty()
        return line.distinct().size < line.size || final in line || event in line || (event.isNotEmpty() && event == final)
    }

    /** The MVP skins with every repetition that [launchMvp] would not allow replaced by the player's next choice. */
    private fun settle(w: World, c: Competition, released: List<Competition>) {
        val taken = c.skinLine?.designs.orEmpty().mapTo(HashSet()) { it.target }
        val now = HashMap<String, MvpSkin>()
        for (kind in listOf("finals", "worlds")) {
            var s = c.mvpSkins.firstOrNull { it.kind == kind } ?: continue
            val free = kind == "worlds" && s.team != c.placements.firstOrNull()
            if (!free && s.target.isNotEmpty() && s.target in taken) w.players.getOrNull(s.player)?.let { p ->
                val id = wishes(p, c.titleId, emptyList(), has(released, s.player)).ids.firstOrNull { it !in taken }
                if (id != null) s = s.copy(target = id, name = nameOf(c.titleId, id))
            }
            taken.add(s.target); now[kind] = s
        }
        c.mvpSkins = c.mvpSkins.map { now[it.kind] ?: it }
    }

    /** The same collection with every skin once. */
    private fun apart(w: World, c: Competition, designs: List<SignatureSkin>, released: List<Competition>): List<SignatureSkin> {
        fun worth(d: SignatureSkin) = wishes(w.players[d.player], c.titleId, emptyList(), emptySet()).worth[d.target] ?: 0.0
        val taken = designs.mapTo(HashSet()) { it.target }
        val order = Champions.squad(w, c, c.skinLine!!.team).all
        val keeps = designs.filter { it.target.isNotEmpty() }.groupBy { it.target }.mapValues { (_, same) ->
            same.minWith(compareByDescending<SignatureSkin> { worth(it) }.thenBy { d -> order.indexOf(d.player).let { if (it < 0) order.size else it } }.thenBy { it.player }) }
        return designs.map { d ->
            if (d.target.isEmpty() || keeps[d.target] === d) return@map d
            val id = wishes(w.players[d.player], c.titleId, emptyList(), has(released, d.player)).ids.firstOrNull { it !in taken } ?: return@map d
            taken.add(id)
            d.copy(target = id, name = nameOf(c.titleId, id))
        }
    }

    fun history(w: World, team: Int?, player: Int?, comp: Int? = null) = w.comps.asReversed().mapNotNull { c ->
        val line = c.skinLine ?: return@mapNotNull null
        if (comp != null && c.id != comp) return@mapNotNull null
        if (team != null && line.team != team) return@mapNotNull null
        if (player != null && line.designs.none { it.player == player }) return@mapNotNull null
        // In position order (lines from before 23 Dec 2026 were kept in the order the players came into the game).
        val order = Champions.squad(w, c, line.team).all
        c.id to line.copy(designs = line.designs.sortedBy { d -> order.indexOf(d.player).let { if (it < 0) order.size else it } })
    }

    /** The MVP skins of a team, a player or an event, newest event first. */
    fun mvpHistory(w: World, team: Int?, player: Int?, comp: Int? = null): List<Pair<Int, List<MvpSkin>>> = w.comps.asReversed().mapNotNull { c ->
        if (c.mvpSkins.isEmpty() || (comp != null && c.id != comp)) return@mapNotNull null
        c.mvpSkins.filter { (team == null || it.team == team) && (player == null || it.player == player) }.takeIf { it.isNotEmpty() }?.let { c.id to it }
    }
}
