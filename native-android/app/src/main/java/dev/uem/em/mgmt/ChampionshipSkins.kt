package dev.uem.em.mgmt

import dev.uem.em.model.*
import dev.uem.em.sim.Weapons
import dev.uem.em.titles.Catalogue
import kotlin.math.roundToInt

object ChampionshipSkins {
    private fun design(p: Player, title: String): SignatureSkin {
        if (title == "cs2") {
            val category = p.profWeapon.keys.minWithOrNull(
                compareByDescending<String> { p.profWeapon[it] }.thenBy { it })
            val gun = Weapons.byId(title, when (category) {
                "Sniper" -> "awp"
                "Pistol" -> "deagle"
                "SMG" -> "mp9"
                "Heavy" -> "negev"
                "Shotgun" -> "nova"
                else -> "ak47"
            })
            return SignatureSkin(p.id, p.handle, "cs2|${gun.id}", gun.name)
        }
        val t = Catalogue.get(title)
        val best = p.profChar.keys.filter { it in t.charIndex }
            .minWithOrNull(compareByDescending<String> { p.profChar[it] }.thenBy { it })
        val hero = best?.let { t.charIndex[it] }
        return SignatureSkin(p.id, p.handle, hero?.id.orEmpty(), hero?.name ?: "Club crest")
    }

    /** Launch at the main event's finish only. No page reads or extra simulation draws. */
    fun launch(w: World, c: Competition) {
        if (!c.done || c.skinLine != null || c.tier != CompTier.WORLDS || c.customId >= 0 ||
            c.defKey != "${c.titleId}:worlds" || c.name.endsWith("(cancelled)")) return
        val team = w.teams.getOrNull(c.placements.firstOrNull() ?: -1) ?: return
        if (team.nationalOf.isNotEmpty() || team.parentId >= 0) return
        val org = w.orgs.getOrNull(team.orgId) ?: return
        val designs = mutableListOf<SignatureSkin>()
        c.pstats.forEachHead { id, club, games ->
            if (club == team.id && games > 0) w.players.getOrNull(id)?.let { designs.add(design(it, c.titleId)) }
        }
        if (designs.isEmpty()) return
        // One bundle per buyer, regardless of the number of substitutes who played.
        Supporters.ensure(org)
        val buyers = org.fanSeg[0] * 0.08 + org.fanSeg[1] * 0.01 + org.fanSeg[2] * 0.025 + org.fanSeg[3] * 0.04
        val sold = (buyers * Commerce.merchFactor(org)).coerceIn(0.0, 250000.0).toInt()
        val revenue = 3 * sold
        val before = org.fans
        Supporters.add(w, org, 3, sold * 0.04)
        val gained = (org.fans - before).roundToInt()
        c.skinLine = ChampionshipLine(team.id, designs.sortedBy { it.player }, sold, revenue, gained)
        if (revenue > 0) Economy.ledger(w, org, "championship-skins", revenue.toDouble(),
            "${c.season} · ${Catalogue.get(c.titleId).short} · $sold championship bundles")
        w.news.add(News(w.day, "Championship skins released",
            "${designs.size} signature skins launched together. Fans bought $sold bundles, earning the club ${dev.uem.em.core.formatMoney(revenue.toDouble())}.",
            listOf(team.id)))
    }

    fun history(w: World, team: Int?, player: Int?) = w.comps.asReversed().mapNotNull { c ->
        val line = c.skinLine ?: return@mapNotNull null
        if (team != null && line.team != team) return@mapNotNull null
        if (player != null && line.designs.none { it.player == player }) return@mapNotNull null
        c.id to line
    }
}
