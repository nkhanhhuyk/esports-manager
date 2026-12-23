package dev.uem.em.mgmt

import dev.uem.em.core.formatMoney
import dev.uem.em.game.BoxStore
import dev.uem.em.model.*
import dev.uem.em.sim.Weapons
import dev.uem.em.titles.Catalogue
import kotlin.math.roundToInt

/**
 * Skins of a world championship, released when its main event ends: the champions' bundle (one signature skin for every
 * champion who played, in position order) and, as a category of their own, the MVP skins: one for the event's MVP and one
 * for the MVP of the final (the owner, 23 Dec 2026).
 */
object ChampionshipSkins {
    /** Counter-Strike guns of a player's best weapon class, first choice first. */
    private val GUNS = mapOf("Sniper" to listOf("awp", "ssg08", "deagle"), "Pistol" to listOf("deagle", "usp", "glock"), "SMG" to listOf("mp9", "mac10", "p90"),
        "Heavy" to listOf("negev", "xm1014", "ak47"), "Shotgun" to listOf("nova", "xm1014", "mag7"))
    private val RIFLES = listOf("ak47", "m4a1s", "m4a4", "aug")

    /**
     * What a player's skin is made for: a character of [wanted] (best first), else the player's best characters (guns in
     * Counter-Strike), leaving out [used] ones; the club's crest when the player knows none.
     */
    private fun design(p: Player, title: String, wanted: List<String> = emptyList(), used: Set<String> = emptySet()): SignatureSkin {
        if (title == "cs2") {
            val category = p.profWeapon.keys.minWithOrNull(
                compareByDescending<String> { p.profWeapon[it] }.thenBy { it })
            val ids = (GUNS[category].orEmpty() + RIFLES).distinct()
            val gun = Weapons.byId(title, ids.firstOrNull { "cs2|$it" !in used } ?: ids.first())
            return SignatureSkin(p.id, p.handle, "cs2|${gun.id}", gun.name)
        }
        val t = Catalogue.get(title)
        val best = p.profChar.keys.filter { it in t.charIndex }.sortedWith(compareByDescending<String> { p.profChar[it] }.thenBy { it })
        val hero = (wanted + best).firstOrNull { it in t.charIndex && it !in used }?.let { t.charIndex[it] }
        return SignatureSkin(p.id, p.handle, hero?.id.orEmpty(), hero?.name ?: "Club crest")
    }

    /** A game's world championship (its main event) that has been played. */
    private fun worlds(c: Competition) = c.done && c.tier == CompTier.WORLDS && c.customId < 0 &&
        c.defKey == "${c.titleId}:worlds" && !c.name.endsWith("(cancelled)")

    /** Launch at the main event's finish only. No page reads or extra simulation draws. */
    fun launch(w: World, c: Competition) {
        if (!worlds(c) || c.skinLine != null) return
        launchMvp(w, c, sell = true)
        val team = w.teams.getOrNull(c.placements.firstOrNull() ?: -1) ?: return
        if (team.nationalOf.isNotEmpty() || team.parentId >= 0) return
        val org = w.orgs.getOrNull(team.orgId) ?: return
        // Everyone who played for the champions, in position order (the substitutes after the starting five).
        val designs = Champions.squad(w, c, team.id).all.map { design(w.players[it], c.titleId) }
        if (designs.isEmpty()) return
        // One bundle per buyer, regardless of the number of substitutes who played.
        val sold = buyers(org)
        val revenue = 3 * sold
        val gained = fans(w, org, sold)
        c.skinLine = ChampionshipLine(team.id, designs, sold, revenue, gained)
        if (revenue > 0) Economy.ledger(w, org, "championship-skins", revenue.toDouble(),
            "${c.season} · ${Catalogue.get(c.titleId).short} · $sold championship bundles")
        w.news.add(News(w.day, "Championship skins released",
            "${designs.size} signature skins launched together. Fans bought $sold bundles, earning the club ${formatMoney(revenue.toDouble())}.",
            listOf(team.id)))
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
     * The MVP skins of a finished world championship. The event MVP's is made for the character they won most with at the
     * event, the final MVP's for the one of their best game in the final; never the one of their champions' skin, and two
     * different ones when one player won both. Sold by the club they played for, at half the bundle's buyers and 5 a skin.
     */
    private fun launchMvp(w: World, c: Competition, sell: Boolean) {
        if (c.mvpSkins.isNotEmpty()) return
        val final = c.stages.flatMap { it.bracket }.lastOrNull { it.isFinal && it.fixtureId >= 0 }?.fixtureId ?: -1
        val used = HashMap<Int, MutableSet<String>>()
        val out = ArrayList<MvpSkin>()
        for ((kind, pid) in listOf("worlds" to c.mvp, "finals" to (w.fixtures.getOrNull(final)?.mvp ?: -1))) {
            val p = w.players.getOrNull(pid) ?: continue
            val team = w.teams.getOrNull(c.pstats[pid]?.teamId ?: p.teamId) ?: continue
            if (team.nationalOf.isNotEmpty()) continue
            val org = w.orgs.getOrNull(team.orgId) ?: continue
            val taken = used.getOrPut(pid) { mutableSetOf(c.skinLine?.designs?.firstOrNull { it.player == pid }?.target ?: design(p, c.titleId).target) }
            val played = if (kind == "finals") heroes(w, listOf(final), pid) { it.maxOf { g -> g } }
                else heroes(w, c.stages.flatMap { it.fixtureIds }, pid) { it.sum() }
            val skin = design(p, c.titleId, played, taken)
            taken.add(skin.target)
            val sold = if (sell) buyers(org) / 2 else 0
            val revenue = 5 * sold
            val gained = if (sold > 0) fans(w, org, sold) else 0
            out.add(MvpSkin(kind, pid, team.id, p.handle, skin.target, skin.name, sold, revenue, gained))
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

    /** Careers from before 23 Dec 2026: the world championships already played get their MVP skins too, without sales. */
    fun backfill(w: World) { for (c in w.comps) if (c.tier == CompTier.WORLDS && c.mvpSkins.isEmpty() && worlds(c)) launchMvp(w, c, sell = false) }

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
