package dev.uem.em.mgmt

import dev.uem.em.core.Rng
import dev.uem.em.data.GameData
import dev.uem.em.data.NameBank
import dev.uem.em.model.Message
import dev.uem.em.model.Player
import dev.uem.em.model.Staff
import dev.uem.em.model.World
import java.text.Normalizer

/**
 * Names for real people whose real name the data does not have (the owner, 17 Dec 2026: "some players dont have a real
 * name ... its just their ign"). The rosters of past seasons list handles only, and so do most MLBB, Dota 2 and VALORANT
 * rosters; without a name the game showed the handle alone.
 *
 * Such a person gets a name of their country made by the game ([GameData.personName], men's names only), the same in every
 * world: it is seeded by game and handle, so a player and a coach with the same handle in the same game and country get the
 * same name. [Player.nameGen] / [Staff.nameGen] mark it, the player's page says it is generated (Data provenance), and faces
 * ignore it (`ui.FaceArt`), so nobody's face changes. A real name in the data always wins: [give] runs after the facts
 * snapshot was applied, and only to people still without a name. A name typed in the database spreadsheet is the user's
 * own and clears the mark.
 *
 * [migrate] gives older saves the same names once.
 */
object RealNames {
    private const val LEVEL = 1

    private fun norm(s: String) = Normalizer.normalize(s.lowercase(), Normalizer.Form.NFKD).replace(Regex("[^a-z0-9]"), "")

    private fun rng(titleId: String, handle: String) = Rng.of("realname|$titleId|${norm(handle)}")

    /** A name for a real player who has none; nothing for anyone else. */
    fun give(p: Player) {
        if (!p.real || p.first.isNotBlank() || p.last.isNotBlank() || p.handle.isBlank()) return
        val (f, l) = GameData.personName(rng(p.titleId, p.handle), p.nat)
        p.first = f; p.last = l; p.nameGen = true
    }

    /** A name for a real staff member who has none (a former player's comes with them, see Staffing.fromPlayer). */
    fun give(s: Staff) {
        if (!s.real || s.first.isNotBlank() || s.last.isNotBlank() || s.handle.isBlank()) return
        val (f, l) = GameData.personName(rng(s.titleId, s.handle), s.nat)
        s.first = f; s.last = l; s.nameGen = true
    }

    /**
     * Two real organisations of one name (ONIC and Team Liquid each have an Indonesian and a Philippine MLBB club, and careers
     * from before 23 Dec 2026 gave both the organisation's name): the later one takes its club's name, "ONIC PH".
     */
    fun clubs(w: World): Int {
        val seen = HashSet<String>()
        var n = 0
        for (o in w.orgs) {
            if (!o.real || o.teams.none { w.teams[it].active } || seen.add(o.name.lowercase())) continue
            val club = o.teams.map { w.teams[it] }.firstOrNull { it.active && it.real && it.parentId < 0 && it.nationalOf.isEmpty() } ?: continue
            if (seen.add(club.name.lowercase())) { o.name = club.name; n++ }
        }
        // A generated club that is one word twice ("Esports Esports"): a name of its own.
        for (o in w.orgs) {
            val old = o.name
            if (o.real || old.split(' ').let { it.size != 2 || !it[0].equals(it[1], true) }) continue
            val words = w.orgs.mapTo(HashSet()) { GameData.clubWord(it.name) }
            o.name = GameData.makeOrgName(Rng.of("double|${w.seed}|$old"), w.orgs.mapTo(HashSet()) { it.name }, words).first
            for (t in o.teams.map { w.teams[it] }) if (t.name.startsWith(old)) t.name = o.name + t.name.removePrefix(old)
            n++
        }
        return n
    }

    fun migrate(w: World) {
        clubs(w)
        if (w.nameFix >= LEVEL) return
        // Without the name bank the names would come from the older, smaller lists: try again on the next load.
        if (!NameBank.loaded) return
        w.nameFix = LEVEL
        var players = 0
        for (p in w.players) if (p.real && p.first.isBlank() && p.last.isBlank()) { give(p); if (p.nameGen) players++ }
        var staff = 0
        for (s in w.staff) {
            if (s.first.isNotBlank() || s.last.isNotBlank()) continue
            val pl = w.players.getOrNull(s.playerId)
            if (pl != null && pl.nameGen) { s.first = pl.first; s.last = pl.last; s.nameGen = true; staff++; continue }
            give(s)
            if (s.nameGen) staff++
        }
        if (players + staff == 0) return
        w.inbox.add(Message(w.day, "Game", "Names for real players and staff",
            "$players real players and $staff real staff members whose real name is not in the game's data now have a name " +
                "of their country made by the game, so they are no longer shown by their in-game name alone. Their page says " +
                "the name is generated (Data provenance); a name you type in the database spreadsheet replaces it. Handles, " +
                "careers, stats, honours, photos and faces are unchanged."))
    }
}
