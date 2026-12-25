package dev.uem.em.ui

import dev.uem.em.mgmt.Market
import dev.uem.em.model.Message
import dev.uem.em.model.World

/**
 * Whom a message is about: the players its title names in a fixed place ("Offer for Hope", "na is back: keep Way?"). Free text links only names that
 * can be told from words, and of two players with one name the better known; here the place tells that it is a name, and the club whose player it is.
 */
internal object MessagePeople {
    private val FIRST = Regex("^(.+?)(?: is back| stays called up| returns from loan| takes a break| wants to leave| naturalised in | called up by | represents |'s contract ends on )")
    private val LAST = Regex("^(?:Academy signing|Bid accepted|Bid declined|Bid rejected|Called up|Emergency signing|Ladder talent|Mentorship review|New players|Pre-contract void|" +
        "Registration amended|Release clause met|Release clause paid|Renewal|Report|Stand-in|Substitution|Trial ended): (.+)$|^(?:Offer|Rival bid) for (.+)$")
    private val KEEP = Regex(": keep (.+)\\?$")

    /** The names in those places. */
    internal fun named(m: Message): List<String> {
        val s = m.subject
        val out = ArrayList<String>()
        FIRST.find(s)?.let { out.add(it.groupValues[1]) }
        LAST.find(s)?.let { x -> out.addAll(x.groupValues.drop(1).first { it.isNotEmpty() }.split(", ")) }
        KEEP.find(s)?.let { out.add(it.groupValues[1]) }
        if (m.from == "Medical staff") out.add(s.substringBefore(": "))
        return out.distinct()
    }

    /** Those players: the one of the offer, one who is or was with the player's own clubs, or the best known of that name. */
    fun of(w: World, m: Message): List<Int> {
        // A coach's contract ends with the same title as a player's; the text to a player's says "Offer … an extension".
        if (m.from == "Contracts" && !m.body.startsWith("Offer ")) return emptyList()
        val names = named(m)
        if (names.isEmpty()) return emptyList()
        val offer = Market.offerOf(w, m)?.playerId?.let { w.players.getOrNull(it) }
        val mine = w.orgs.getOrNull(w.userOrg)?.teams.orEmpty().toSet()
        return names.mapNotNull { n ->
            if (offer?.handle == n) offer.id
            else w.players.filter { it.handle == n }.maxWithOrNull(compareBy({ it.teamId in mine }, { p -> p.career.any { it.teamId in mine } }, { it.ca }))?.id
        }
    }

    /** Of [people] those whose name in the message's text is surely theirs: one that is no word, or stands there only once. */
    fun inBody(w: World, m: Message, people: List<Int>): List<Int> = people.filter { id ->
        val n = w.players[id].handle
        Links.tells(n) || Regex("(?<![\\p{L}\\p{N}])" + Regex.escape(n) + "(?![\\p{L}\\p{N}])").findAll(m.body).count() == 1
    }
}
