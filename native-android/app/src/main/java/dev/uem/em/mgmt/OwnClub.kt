package dev.uem.em.mgmt

import dev.uem.em.core.Dates
import dev.uem.em.core.Rng
import dev.uem.em.core.clamp
import dev.uem.em.core.formatMoney
import dev.uem.em.data.Cities
import dev.uem.em.data.GameData
import dev.uem.em.gen.GenCtx
import dev.uem.em.gen.PlayerGen
import dev.uem.em.model.AmScene
import dev.uem.em.model.AttrGroup
import dev.uem.em.model.Attrs
import dev.uem.em.model.CareerEntry
import dev.uem.em.model.Message
import dev.uem.em.model.News
import dev.uem.em.model.Org
import dev.uem.em.model.Player
import dev.uem.em.model.Team
import dev.uem.em.model.World
import dev.uem.em.sim.Lineups
import dev.uem.em.sim.Ratings
import dev.uem.em.titles.Catalogue
import dev.uem.em.titles.TitleDef
import kotlinx.serialization.Serializable
import kotlin.math.abs
import kotlin.math.roundToInt

/** A club you founded: when, in which game, and the first five (players, in the order of the positions). */
@Serializable
class FoundedClub(val orgId: Int, val day: Int, val titleId: String, val first: List<Int> = emptyList(), val town: String = "")

/**
 * Your own club (number 1 of the owner's choice of 30 Dec 2026): a name, a crest, a home town and a first five of friends, who start in the last division of
 * their country's amateur league.
 *
 * * It is an organisation like every other, run like an amateur club ([AmateurJobs]): matches played for real, the same way up.
 * * It enters its league at once while the year's league has not begun, otherwise with the next season's draw ([Amateur.welcome], [Amateur.enroll]).
 * * It has no board: nobody can dismiss you there ([Roles.hasBoard]).
 */
object OwnClub {
    /** What you know about a friend before the first match. [now]: better or worse today than the others; [tilt]: what they are better and worse at. */
    enum class Gift(val label: String, val about: String, internal val now: Double = 0.0, internal val tilt: Map<AttrGroup, Double> = emptyMap()) {
        ALL_ROUND("All-rounder", "Can do a bit of everything."),
        HANDS("Fast hands", "Wins duels and forgets the map.", tilt = mapOf(AttrGroup.Mechanical to 9.0, AttrGroup.Combat to 5.0, AttrGroup.Tactical to -8.0, AttrGroup.Knowledge to -5.0)),
        HEAD("The brain", "Knows every timing; the hands are slower.", tilt = mapOf(AttrGroup.Tactical to 9.0, AttrGroup.Knowledge to 7.0, AttrGroup.Mechanical to -8.0, AttrGroup.Combat to -4.0)),
        HEART("The captain", "Stays calm and keeps the others together.", tilt = mapOf(AttrGroup.Teamwork to 9.0, AttrGroup.Mental to 8.0, AttrGroup.Mechanical to -5.0, AttrGroup.Combat to -3.0)),
        OLD_HAND("Old hand", "The best of you today, and as good as it gets.", now = 4.0),
        TALENT("Rough diamond", "Still raw, but could go very far.", now = -4.0);

        /** There is one of these among five friends, not more. */
        val once: Boolean get() = this == OLD_HAND || this == TALENT
    }

    /** The money the club starts with (times what a country's money is worth). */
    enum class Purse(val label: String, val about: String, internal val money: Double) {
        POCKET("Pocket money", "Every dollar counts from the first month.", 4_000.0),
        SAVINGS("Our savings", "What most amateur clubs have.", 16_000.0),
        BACKER("A generous relative", "Enough for a coach, a better room and a signing.", 90_000.0),
    }

    /** One of the first five. [face]: which drawn face they have (their number among the amateurs, see Player.amSeed). */
    data class Friend(val first: String, val last: String, val handle: String, val nat: String, val age: Int, val gift: Gift, val face: Long) {
        val name: String get() = if (first.isEmpty()) last else "$first $last"
    }

    /** Everything the founding page asks for. [crest]: the crest as the crest editor saves it, [colors]: the club's colours. */
    data class Plan(
        val titleId: String, val country: String, val town: String, val name: String, val short: String,
        val crest: String, val colors: List<String>, val purse: Purse, val friends: List<Friend>,
    )

    const val NAME_MAX = 24
    const val SHORT_MAX = 5
    const val HANDLE_MAX = 14
    /** How long the friends have played together already, in days. */
    private const val TOGETHER = 900
    private const val OLDEST = 35

    /** The club you run now is your own. */
    fun mine(w: World): Boolean = w.userOrg >= 0 && w.ownClubs.any { it.orgId == w.userOrg }
    fun of(w: World, orgId: Int): FoundedClub? = w.ownClubs.lastOrNull { it.orgId == orgId }

    // ------------------------------------------------------------------ suggestions

    /** The countries that have an amateur league in a game, by name. */
    fun countries(w: World, titleId: String): List<String> =
        w.amScenes.filter { it.titleId == titleId && it.status == AmScene.AMATEUR }.map { it.country }.distinct().sortedBy { GameData.countries[it]?.name ?: it }

    /** Names a club from there could have, none of them taken. */
    fun names(w: World, country: String, town: String, seed: Long, n: Int = 3): List<String> {
        val rng = Rng.derive("own-names", country, seed)
        val known = Known(w).clubs
        val out = LinkedHashSet<String>()
        repeat(60) {
            if (out.size >= n) return@repeat
            val place = town.trim().ifEmpty { rng.pick(Cities.of(country)) }
            val name = "$place ${rng.pick(Amateur.WORDS)}"
            if (name.length <= NAME_MAX && name.lowercase() !in known) out.add(name)
        }
        return out.toList()
    }

    /** "Busan Falcons" → BUFA, "Zenith" → ZENI. */
    fun shortOf(name: String): String = clean(name).split(' ').filter { it.isNotEmpty() }.let { l ->
        when (l.size) { 0 -> ""; 1 -> l[0].take(4); 2 -> l[0].take(2) + l[1].take(2); else -> l.take(4).joinToString("") { it.take(1) } }
    }.uppercase()

    private fun clean(s: String) = java.text.Normalizer.normalize(s.replace('đ', 'd').replace('Đ', 'D').replace('ł', 'l').replace('Ł', 'L').replace('ø', 'o').replace('Ø', 'O'), java.text.Normalizer.Form.NFKD)
        .filter { it in 'a'..'z' || it in 'A'..'Z' || it in '0'..'9' || it == ' ' }

    private fun handles(w: World): HashSet<String> = w.players.mapTo(HashSet(w.players.size * 2)) { it.handle.lowercase() }

    /** Five friends for a game: one in every position, their ages and what they are like drawn by [seed]. */
    fun friends(w: World, titleId: String, country: String, seed: Long): List<Friend> {
        val rng = Rng.derive("own-five", titleId, country, seed)
        val used = handles(w)
        val gifts = listOf(Gift.HANDS, Gift.HEAD, Gift.HEART, Gift.ALL_ROUND, if (rng.chance(0.5)) Gift.TALENT else Gift.OLD_HAND).let { g -> rng.sample(g, g.size) }
        return Catalogue.get(titleId).lineup.indices.map { k -> friend(w, titleId, country, gifts[k % gifts.size], rng, used) }
    }

    /** Somebody else instead of one of the five. */
    fun other(w: World, titleId: String, country: String, gift: Gift, seed: Long): Friend = friend(w, titleId, country, gift, Rng.derive("own-other", titleId, country, seed), handles(w))

    private fun friend(w: World, titleId: String, country: String, gift: Gift, rng: Rng, used: MutableSet<String>): Friend {
        val (first, last) = GameData.personName(rng, country)
        var handle = GameData.makeHandle(rng, used, country, first, last)
        repeat(20) { if (handle.length > HANDLE_MAX) handle = GameData.makeHandle(rng, used, country, first, last) }
        used.add(handle.lowercase())
        val age = when (gift) { Gift.OLD_HAND -> rng.int(24, 28); Gift.TALENT -> rng.int(16, 17); else -> rng.int(17, 22) }
        return Friend(first, last, handle.take(HANDLE_MAX), country, maxOf(age, Catalogue.get(titleId).minAge), gift, face(rng))
    }

    /** A number no amateur of the pools has (they are below 2^38). */
    private fun face(rng: Rng): Long = (1L shl 45) + rng.int(1, Int.MAX_VALUE).toLong()
    fun face(seed: Long): Long = face(Rng.derive("own-face", seed))

    /** What a purse holds, before what a country's money is worth. */
    fun money(p: Purse): Double = p.money

    /** A complete plan to start from. */
    fun suggest(w: World, titleId: String, country: String, seed: Long): Plan {
        val town = Rng.derive("own-town", country, seed).pick(Cities.of(country))
        val name = names(w, country, town, seed, 1).firstOrNull() ?: town
        return Plan(titleId, country, town, name, shortOf(name), "", emptyList(), Purse.SAVINGS, friends(w, titleId, country, seed))
    }

    // ------------------------------------------------------------------ checks

    /** The names that are taken, read once for a page that checks every letter: organisations, teams and amateur clubs of all countries, and who plays today. */
    class Known(w: World) {
        val clubs = HashSet<String>()
        val players = HashSet<String>()
        init {
            for (o in w.orgs) if (o.joined < 0) clubs.add(o.name.lowercase())
            for (t in w.teams) clubs.add(t.name.lowercase())
            for (s in w.amScenes) for (c in s.clubs) clubs.add(c.name.lowercase())
            for (p in w.players) if (!p.retired) players.add(p.handle.lowercase())
        }
    }

    /** Why the club cannot be founded like this, or null. */
    fun problem(w: World, p: Plan, known: Known = Known(w)): String? {
        val t = Catalogue.get(p.titleId)
        val name = p.name.trim()
        val s = w.amScenes.getOrNull(Amateur.scene(w, p.titleId, p.country))
        return when {
            s == null || s.status != AmScene.AMATEUR -> "There is no amateur league in ${GameData.countryInText(p.country)} for ${t.short}."
            name.length < 3 -> "The club needs a name with at least three letters."
            name.length > NAME_MAX -> "The name can have $NAME_MAX letters at most."
            name.lowercase() in known.clubs -> "There is a club called $name already."
            p.short.length !in 2..SHORT_MAX || !p.short.all { it.isLetterOrDigit() } -> "The short name needs two to five letters or digits."
            else -> five(p, known)
        }
    }

    /** Why the first five cannot play like this, or null. */
    private fun five(p: Plan, known: Known): String? {
        val t = Catalogue.get(p.titleId)
        val seen = HashSet<String>()
        for ((k, f) in p.friends.withIndex()) {
            val role = t.role(t.lineup[k]).name
            val h = f.handle.trim()
            when {
                h.length < 2 -> return "$role: a player name needs at least two letters."
                !seen.add(h.lowercase()) -> return "Two of the five are called $h."
                h.lowercase() in known.players -> return "There is a player called $h already."
                f.age < t.minAge -> return "$role: ${t.short} asks for players of at least ${t.minAge}."
                f.age > OLDEST -> return "$role: nobody starts at ${f.age}."
            }
        }
        for (g in Gift.entries) if (g.once && p.friends.count { it.gift == g } > 1) return "Only one of the five can be the ${g.label.lowercase()}."
        return null
    }

    /** The ages a friend can have in a game. */
    fun ages(titleId: String): IntRange = Catalogue.get(titleId).minAge..OLDEST

    // ------------------------------------------------------------------ founding

    /**
     * Founds the club: organisation, team, the first five and a head coach; its place in the league; and you run it from today. The caller has checked the
     * plan ([problem]).
     */
    fun found(w: World, plan: Plan): Team {
        val t = Catalogue.get(plan.titleId)
        val c = GameData.countries.getValue(plan.country)
        val rng = Rng.derive(w.seed, "own-club", w.orgs.size, w.day)
        val name = plan.name.trim()
        val org = Org(w.orgs.size, name, plan.short.uppercase(), c.code, c.region, rep = 5.0, balance = (plan.purse.money * (0.4 + GameData.economy(c.region)) / 100).roundToInt() * 100.0,
            colors = plan.colors.ifEmpty { listOf("#3a86ff", "#ffd166") })
        org.facilities = intArrayOf(0, 0, 0); org.merchLevel = 0
        // Family, school friends and the people next door.
        Supporters.setTotal(org, rng.float(120.0, 260.0))
        w.orgs.add(org)
        if (plan.crest.isNotEmpty()) w.crests[org.id] = plan.crest
        val town = plan.town.trim()
        val team = Team(w.teams.size, org.id, t.id, name, org.short, c.region, style = rng.pick(t.styles), elo = 1500.0 - rng.float(330.0, 420.0), active = true, country = c.code,
            dataNote = "Founded by you on ${Dates.format(w.day)}" + if (town.isEmpty()) "" else " in $town")
        team.aggression = rng.float(40.0, 65.0); team.chemistry = 66.0; team.metaAdapt = 50.0; team.coach = rng.float(25.0, 40.0)
        w.teams.add(team); org.teams.add(team.id)
        team.kind = if (Circuits.circuitOf(w, team) != null) Circuits.AMATEUR else Circuits.COUNTRY
        val level = level(w, Amateur.scene(w, t.id, c.code), team)
        val ctx = GenCtx(w, rng).also { it.handles.addAll(handles(w)) }
        val five = plan.friends.mapIndexed { k, f -> player(w, ctx, t, t.lineup[k], f, level, name) }
        for (p in five) { team.roster.add(p.id); p.career.add(CareerEntry(w.season, w.day, team.id, team.kind)) }
        team.lineup = Lineups.auto(w, team)
        w.ownClubs.add(FoundedClub(org.id, w.day, t.id, five.map { it.id }, town))
        val now = Amateur.welcome(w, team)
        Staffing.fill(w, team, rng)
        w.spectator = false
        Career.takeJob(w, org.id)
        // They have played together for years: nothing to get used to.
        for (p in five) { p.joinedDay = w.day - TOGETHER; p.morale = maxOf(p.morale, 75.0) }
        tell(w, team, town, now)
        return team
    }

    /** What every player has in every game (the other groups belong to a kind of game, or to how somebody develops). */
    private val SIDES = setOf(AttrGroup.Mechanical, AttrGroup.Combat, AttrGroup.Tactical, AttrGroup.Mental, AttrGroup.Teamwork, AttrGroup.Knowledge)

    /**
     * What the last division's clubs are worth, or a little less where the clubs of the region's own cups are hardly better than that: a new club can win
     * a match from the first week on, and has some way to go before it wins the region's championship and with it a place among the professionals.
     */
    private fun level(w: World, si: Int, team: Team): Double {
        val s = w.amScenes.getOrNull(si) ?: return 40.0
        val last = Amateur.divisions(s) - 1
        val l = Amateur.active(s).filter { s.clubs[it].div == last }.map { Amateur.strength(w, s, it) }.sorted()
        if (l.isEmpty()) return 40.0
        val usual = l[l.size / 2] - 1.0
        val circuit = Circuits.circuitOf(w, team) ?: return usual
        val rivals = w.teams.filter { it.active && it.titleId == team.titleId && it.kind == Circuits.AMATEUR && it.id != team.id && Circuits.circuitOf(w, it) == circuit }.map { Lineups.strength(w, it) }
        return if (rivals.isEmpty()) usual else clamp(rivals.average() - BEHIND, usual - 2.0, usual)
    }

    /** How far a new club starts behind the clubs of its region's cups. */
    private const val BEHIND = 6.0

    private fun player(w: World, ctx: GenCtx, t: TitleDef, role: String, f: Friend, level: Double, club: String): Player {
        val rng = ctx.rng
        val target = clamp(level + f.gift.now + (f.age - 19).coerceIn(-3, 4) * 0.7 + rng.normal(0.0, 1.0), 24.0, 66.0)
        val p = PlayerGen.generate(ctx, t.id, role, f.nat, f.age, target)
        ctx.handles.remove(p.handle.lowercase())
        p.handle = f.handle.trim(); ctx.handles.add(p.handle.lowercase())
        val first = f.first.trim(); val last = f.last.trim()
        if (first.isNotEmpty() || last.isNotEmpty()) { p.first = first; p.last = last }
        if (f.gift.tilt.isNotEmpty()) {
            // What they are known for stands out whatever their position asks for (a mid laner's hands are fast anyway, and a captain who plays mid
            // is one for all that): a strong side ends clearly above the rest of the player, a weak one below it.
            val whole = Attrs.ALL.filter { it.group in SIDES }.map { p.attrs[it.index] }.average()
            for ((group, d) in f.gift.tilt) {
                val side = Attrs.ALL.filter { it.group == group }
                val gap = whole + d - side.map { p.attrs[it.index] }.average()
                val shift = if (d > 0) maxOf(gap, d / 2) else minOf(gap, d / 2)
                for (a in side) p.attrs[a.index] = clamp(p.attrs[a.index] + shift, 1.0, 99.0).roundToInt().toDouble()
            }
            // Better at some things and worse at others, not better or worse as a player.
            for (step in 0 until 4) {
                p.attrVersion++
                val off = (target - Ratings.effectiveness(p, t, t.role(role))) / 0.66
                if (abs(off) < 0.6) break
                for (i in 0 until Attrs.COUNT) if (Attrs.ALL[i].group != AttrGroup.Development) p.attrs[i] = clamp(p.attrs[i] + off, 1.0, 99.0).roundToInt().toDouble()
            }
            p.attrVersion++
            p.ca = Ratings.computeCA(p, t)
        }
        p.pa = when (f.gift) {
            Gift.TALENT -> clamp(p.ca + rng.float(26.0, 36.0), p.ca, 92.0)
            Gift.OLD_HAND -> p.ca + rng.float(0.0, 1.0)
            // Friends, not prodigies: each gets somewhat better, and one day the club may have outgrown them.
            else -> clamp(p.pa, p.ca, p.ca + rng.float(6.0, 13.0))
        }.let { (it * 10).roundToInt() / 10.0 }
        if (p.caHistory.size > 0) p.caHistory[0] = p.ca.toFloat()
        p.pers[1] = rng.int(76, 95)
        if (f.gift == Gift.HEART) { p.pers[2] = rng.int(8, 25); p.pers[3] = rng.int(10, 35); p.pers[6] = rng.int(75, 92) }
        p.amateur = true; p.salary = 0.0; p.contractEnd = 0
        p.realSrc = "one of the five $club began with"
        p.amSeed = f.face
        return p
    }

    private fun tell(w: World, team: Team, town: String, now: Boolean) {
        val org = w.orgs[team.orgId]
        val si = Amateur.scene(w, team.titleId, org.country)
        val s = w.amScenes[si]
        val t = Catalogue.get(team.titleId)
        val league = Amateur.leagueName(s)
        val div = Amateur.divisions(s)
        val from = if (now) "You play the $league" + (if (div > 1) ", in Division $div" else "") + (if (w.day < Amateur.leagueDays(w.season).first) ", from February to June, one match a week." else ", one match a week until the end of June.")
            else "This year's $league has begun without you: you enter it with the next season. Until then there is time for scrims and trials."
        val wages = team.roster.sumOf { w.players[it].salary }
        w.inbox.add(Message(w.day, team.name, "${team.name} is founded", "The papers are signed, the crest is painted on the door" + (if (town.isEmpty()) "" else " in $town") + ", and the club has ${formatMoney(org.balance)}. " +
            "The five of you have an agreement each: ${formatMoney(wages)} a year together, because nobody is here for the money.\n\n$from\n\n" +
            "What helps a new club: a sixth player for bad days (anybody without a club can join at any time), an open trial on a Saturday, a training plan for the week, scrims against clubs of your level, and a first sponsor.\n\n" +
            "The way up: ${RoadToPro.sentence(w, si)}\n\nIt is your club: there is no board that could dismiss you."))
        w.news.add(News(w.day, "A new club in ${if (town.isEmpty()) GameData.countryInText(org.country) else town}: ${team.name}", "${w.managerName} and five friends start ${team.name}, a ${t.short} club that begins in the $league: " +
            "${team.roster.joinToString(", ") { w.players[it].handle }}.", listOf(team.id)))
    }
}
