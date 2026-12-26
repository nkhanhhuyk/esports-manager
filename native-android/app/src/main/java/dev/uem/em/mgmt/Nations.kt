package dev.uem.em.mgmt

import dev.uem.em.core.Dates
import dev.uem.em.core.Rng
import dev.uem.em.core.clamp
import dev.uem.em.core.counted
import dev.uem.em.data.GameData
import dev.uem.em.game.Advance
import dev.uem.em.model.Competition
import dev.uem.em.model.Message
import dev.uem.em.model.News
import dev.uem.em.model.Player
import dev.uem.em.model.SquadPick
import dev.uem.em.model.Staff
import dev.uem.em.model.Team
import dev.uem.em.model.TeamSeason
import dev.uem.em.model.World
import dev.uem.em.sim.Lineups
import dev.uem.em.titles.Catalogue
import kotlin.math.roundToInt

/**
 * National teams. A nation has no squad between events: selectors name one [SELECT_DAYS] days before
 * each event its team plays (an Esports Nations Cup qualifier, the Nations Cup), it plays the event,
 * and it steps down when the event ends (the squad is kept in the team's history).
 *
 * Selection: only players of the nationality (any of up to five; seasons at clubs abroad count toward a nationality,
 * see [Naturalise]). A player with several nationalities whose nations play the same event chooses one of them for it
 * ([choose]: a seat, the chance of winning, the nation's standing) and may choose another at the next event. Every
 * position goes to the player in the best form there — recent match ratings (the latest split and the
 * internationals of the last six months, not the whole year), trusted more the more the player played and the
 * higher the division (tier 1 far above the rest) and, more mildly, the stronger the region (by the elo of its top
 * league: a player abroad counts by where he plays, not where he is from), then ability — a player whose second position it is when
 * nobody plays it as his main one, an amateur of the position when the nation has nobody; two
 * substitutes who play a position. The head coach is the nation's coach with the best record and
 * results this season (a foreign coach when the nation has none), with an analyst. Each pick comes
 * with the selectors' reason, in the news, the inbox (your players and staff) and on social media.
 */
object Nations {
    const val SELECT_DAYS = 10

    // --------------------------------------------------------------------------------- eligibility

    /**
     * Older saves: a nationality earned by residency becomes residency (import status only); empty squads between events;
     * seasons counted again by the clubs' countries. [upTo] stops after that level (tests of an older level).
     */
    fun migrate(w: World, upTo: Int = 3) {
        if (w.natFix < 1) {
            for (p in w.players) if (p.nat2.isNotEmpty() && p.nat2 == p.resCountry && p.resYears >= 3) { p.residency = p.nat2; p.nat2 = "" }
            for (team in w.teams) if (team.nationalOf.isNotEmpty() && !team.active) stepDown(w, team, -1)
            // National teams no longer keep staff of their own: coaches are named with each squad.
            for (s in w.staff) w.teams.getOrNull(s.teamId)?.takeIf { it.nationalOf.isNotEmpty() }?.let { Staffing.release(w, s, "national team staff named per event", severance = false) }
            w.natFix = 1
        }
        // Seasons toward a nationality are counted over the career (five earn it); residency no longer makes a local.
        if (w.natFix < 2 && upTo >= 2) { Naturalise.migrate(w); w.natFix = 2 }
        // Seasons were counted toward the organisation's country, not the club's (see Naturalise.clubCountry): counted again.
        if (w.natFix < 3 && upTo >= 3) {
            val lost = Naturalise.repair(w)
            if (lost.isNotEmpty()) {
                val names = lost.sortedByDescending { it.first.rep }.take(15).joinToString(", ") { (p, c) -> "${p.handle} (${Naturalise.countryName(c)})" }
                w.inbox.add(Message(w.day, "Game", "Nationalities corrected",
                    "Seasons at clubs were counted toward the home country of the club's organisation instead of the country the club plays in " +
                    "(an organisation with teams in several regions, such as NAVI or Team Liquid, counted all of them as one country). " +
                    "Every player's seasons were counted again from their clubs, and ${lost.size} player${if (lost.size == 1) "" else "s"} lost a nationality " +
                    "gained that way: $names${if (lost.size > 15) " and others" else ""}. Their games for those nations stay in the records."))
            }
            w.natFix = 3
        }
    }

    /**
     * Whether a player may be called up: any of their nationalities (up to five). There is no cap-tying: a player who
     * played for one of their nations may play for another at a later event. At one time a player is in one national
     * squad only (see [busy]): when several of their nations name squads together, the stronger nations choose first.
     */
    @Suppress("UNUSED_PARAMETER")
    fun eligible(w: World, p: Player, nat: String, pools: Map<String, List<Player>>?): Boolean = nat in p.nats()

    /** Players already in another nation's current squad (one national squad at a time). */
    fun busy(w: World, titleId: String, except: Int): Set<Int> =
        w.teams.filter { it.nationalOf.isNotEmpty() && it.id != except && it.titleId == titleId && it.squadFor >= 0 && it.roster.isNotEmpty() && w.comps.getOrNull(it.squadFor)?.done != true }.flatMap { it.roster }.toHashSet()

    /** Players grouped by each of their nationalities after the first (for squads that also look at dual nationals). */
    fun byOtherNats(all: List<Player>): Map<String, List<Player>> {
        val out = HashMap<String, MutableList<Player>>()
        for (p in all) if (p.nat2.isNotEmpty() || p.natMore.isNotEmpty()) for (n in p.nats().drop(1)) out.getOrPut(n) { ArrayList() }.add(p)
        return out
    }

    // --------------------------------------------------------------------------------- selection

    /** A player's recent form for national selection (see [recentForm]). */
    class Recent(var gp: Int = 0, var rSum: Double = 0.0, var perf: Double = 0.0, var lvl: Double = 0.0, val comps: MutableList<String> = ArrayList())

    private val rfCache = HashMap<String, Pair<String, Map<Int, Recent>>>()
    private var rfWorld = java.lang.ref.WeakReference<World>(null)

    /**
     * Recent form, by player, for one game: the latest league split each player played (with what came after it, such
     * as regional finals; and the split before while the latest has fewer than 10 games), and the international events
     * of the last six months: not the whole year. Weighted by the level played at: a tier-1 league or an international
     * counts far more than a second division, an academy league or a community circuit, and a strong region a little
     * more than a weaker one ([tierLevel]).
     */
    /** Forget the recent-form tables (after competition stats were changed by hand: the editor, tests). */
    @Synchronized fun forgetForm() { rfCache.clear(); regCache.clear() }

    @Synchronized fun recentForm(w: World, titleId: String): Map<Int, Recent> {
        if (rfWorld.get() !== w) { rfCache.clear(); rfWorld = java.lang.ref.WeakReference(w) }
        val key = "${w.day}|${w.comps.size}"
        rfCache[titleId]?.takeIf { it.first == key }?.let { return it.second }
        val byP = HashMap<Int, MutableList<Pair<Competition, dev.uem.em.model.CompStats>>>()
        for (c in w.comps) {
            if (c.titleId != titleId || c.season < w.season - 1 || c.pstats.isEmpty() || c.startDay > w.day) continue
            for ((pid, cs) in c.pstats) {
                if (cs.gp <= 0) continue
                // National teams and all-star squads are not the player's form at a club.
                if (w.teams.getOrNull(cs.teamId)?.nationalOf?.isNotEmpty() == true) continue
                byP.getOrPut(pid) { ArrayList() }.add(c to cs)
            }
        }
        val out = HashMap<Int, Recent>()
        for ((pid, list) in byP) {
            val intl = { c: Competition -> c.tier == dev.uem.em.model.CompTier.INTERNATIONAL || c.tier == dev.uem.em.model.CompTier.WORLDS }
            val splits = list.filter { (c, _) -> !intl(c) && c.split > 0 }.sortedByDescending { it.first.startDay }
            // From the latest split on (and the split before while there are few games yet); no split: the last 120 days.
            var from = w.day - 120
            if (splits.isNotEmpty()) {
                from = splits[0].first.startDay
                val since = list.filter { (c, _) -> !intl(c) && c.startDay >= from }.sumOf { it.second.gp }
                if (since < 10 && splits.size > 1) from = splits[1].first.startDay
            }
            val r = Recent()
            for ((c, cs) in list) {
                val use = if (intl(c)) c.startDay >= w.day - 180 else c.startDay >= from
                if (!use) continue
                val (gap, trust) = if (intl(c)) 2.0 to 1.0 else tierLevel(w, w.teams.getOrNull(cs.teamId))
                r.gp += cs.gp; r.rSum += cs.r
                r.perf += (cs.r / cs.gp - 1.0) * 50.0 * trust * cs.gp
                r.lvl += gap * cs.gp
                r.comps.add(c.short.ifBlank { c.name })
            }
            if (r.gp > 0) out[pid] = r
        }
        rfCache[titleId] = key to out
        return out
    }

    /**
     * Level gap (ability points) and how much form counts: by the club's division (tier 1 far above the rest) and, more
     * mildly, by how strong the region is (the elo of its top league against the strongest top league in the game). A
     * player who plays clearly better in a slightly weaker region can still be preferred: a region 150 elo below the
     * best (LCS against LCK) costs about 3 ability points on the level and a fifth of the weight of the form.
     */
    fun tierLevel(w: World, team: Team?): Pair<Double, Double> {
        val (gap, trust) = when {
            team == null -> -4.0 to 0.6
            team.kind.isNotEmpty() -> -12.0 to 0.3
            // An academy: big scores against other second teams say little (a strong nation calls academy players only when
            // they are clearly better than its tier-1 players at the position).
            team.parentId >= 0 -> -11.0 to 0.3
            else -> when (w.leagues.getOrNull(team.leagueId)?.tier ?: 3) { 1 -> 0.0 to 1.0; 2 -> -6.0 to 0.5; else -> -9.0 to 0.4 }
        }
        val reg = team?.let { regionGap(w, it) } ?: 0.0
        return (gap + REGION_LEVEL * reg) to trust * (1.0 + reg / REGION_TRUST)
    }

    /** About this many elo points a team makes per ability point of its lineup (fresh worlds: LCK 1830 at 83, LCS 1670 at 74). */
    const val ELO_PER_POINT = 18.0
    /** How much of a region's elo gap (in ability points) counts on the level, and the gap that halves the form's weight. */
    const val REGION_LEVEL = 0.35
    const val REGION_TRUST = 24.0

    private val regCache = HashMap<String, Pair<String, Map<Int, Double>>>()
    private var regWorld = java.lang.ref.WeakReference<World>(null)

    /**
     * How far the region a team plays in is below the strongest region of its game, in ability points (0 for the best,
     * at most 12 below): the mean elo of the six best clubs of the region's top league. A second division, an academy
     * or a community team is in the region of the top league above it (an academy: its parent's).
     */
    @Synchronized fun regionGap(w: World, team: Team): Double {
        if (regWorld.get() !== w) { regCache.clear(); regWorld = java.lang.ref.WeakReference(w) }
        val key = "${w.day}|${w.leagues.size}"
        val byLeague = regCache[team.titleId]?.takeIf { it.first == key }?.second ?: run {
            val tops = HashMap<Int, Double>()
            for (l in w.leagues) {
                if (l.titleId != team.titleId || l.tier != 1 || l.academy || l.until != 0) continue
                val clubs = l.teamIds.mapNotNull { w.teams.getOrNull(it) }.filter { it.active && it.parentId < 0 && it.kind.isEmpty() && it.nationalOf.isEmpty() }
                if (clubs.size < 4) continue
                tops[l.id] = clubs.map { it.elo }.sortedDescending().take(6).average()
            }
            val best = tops.values.maxOrNull() ?: 0.0
            val m = tops.mapValues { (_, e) -> ((e - best) / ELO_PER_POINT).coerceIn(-12.0, 0.0) }
            regCache[team.titleId] = key to m
            m
        }
        val home = w.teams.getOrNull(team.parentId)?.takeIf { team.parentId >= 0 } ?: team
        var l = w.leagues.getOrNull(home.leagueId) ?: return 0.0
        var hops = 0
        while (l.tier > 1 && hops++ < 4) l = w.leagues.getOrNull(l.upperId) ?: break
        return byLeague[l.id] ?: 0.0
    }

    /**
     * How strongly a nation's selectors rate a player: ability, recent form (the level it was played at counting, a
     * tier-1 league far more than a second division, a strong region a little more than a weaker one).
     */
    fun nationalScore(w: World, p: Player, rf: Map<Int, Recent> = recentForm(w, p.titleId)): Double {
        val club = tierLevel(w, w.teams.getOrNull(p.teamId)?.takeIf { it.nationalOf.isEmpty() }).first
        val f = rf[p.id]
        if (f == null || f.gp <= 0) return p.ca - 3.0 + club
        val conf = f.gp / (f.gp + 8.0)
        return p.ca + conf * (f.perf / f.gp) + 0.5 * (f.lvl / f.gp) + 0.5 * club
    }

    private fun form(w: World, p: Player): Pair<Int, Double> {
        val f = recentForm(w, p.titleId)[p.id] ?: return 0 to 0.0
        return f.gp to f.rSum / f.gp
    }

    private fun why(w: World, p: Player, roleName: String, second: Boolean, sub: Boolean, best: Boolean): String {
        val (gp, r) = form(w, p)
        val club = w.teams.getOrNull(p.teamId)?.takeIf { it.nationalOf.isEmpty() }?.name ?: "free agent"
        val parts = ArrayList<String>()
        parts.add(if (sub) "substitute ($roleName)" else roleName + if (second) " — a second position: nobody plays it as a main one" else "")
        parts.add(club)
        val where = recentForm(w, p.titleId)[p.id]?.comps?.distinct()?.take(3)?.joinToString(", ").orEmpty()
        parts.add(if (gp > 0) "recent form: rating %.2f over %s (%s)".format(r, counted(gp, "game"), where) else "no recent games (ability ${dev.uem.em.sim.Scale.text(p.ca)})")
        if (best && gp >= 8) parts.add("the best form at the position")
        if (p.career.lastOrNull()?.type?.startsWith("amateur") == true) parts.add("an amateur: nobody else plays the position")
        return parts.joinToString(" · ")
    }

    /** A squad named: everything the announcement needs ([chose]: the nation choices of players with several nationalities). */
    class Result(val team: Team, val compId: Int, val picked: List<Player>, val roleOf: Map<Int, String>, val second: Set<Int>, val starters: Int,
                 val coaches: List<Pair<Staff, String>>, val newIn: List<Int>, val dropped: List<Int>, val snubs: List<Int>, val chose: Map<Int, Choice> = emptyMap())

    // --------------------------------------------------------------------------------- nation choice

    /** A nation chosen for one event: the others it was chosen over, and why. */
    class Choice(val nat: String, val over: List<String>, val reasons: List<String>)

    /** What a nation offers a player at an event: [seat] 0 a starting place, 1 the bench, 2 left out; the squad's strength; the nation's standing. */
    class Pref(val nat: String, val seat: Int, val strength: Double, val standing: Double, val total: Double)

    /**
     * What each nation of a game offers its players at an event: the squad it would name (each position's best by
     * [nationalScore]), so its strength and who would start, and its standing (titles in the game, the size of its scene).
     */
    class Outlook(private val w: World, private val titleId: String, all: List<Player>) {
        private val t = Catalogue.get(titleId)
        private val rf = recentForm(w, titleId)
        private val elsewhere = busy(w, titleId, -1)
        private val score = HashMap<Int, Double>()
        private fun sc(p: Player) = score.getOrPut(p.id) { nationalScore(w, p, rf) }
        fun available(p: Player) = !p.retired && p.injuryUntil <= w.day && p.id !in elsewhere && Dates.ageAt(p.birth, w.day) >= t.minAge
        private val byNat = HashMap<String, MutableList<Player>>().also { m -> for (p in all) if (p.titleId == titleId && available(p)) for (n in p.nats()) m.getOrPut(n) { ArrayList() }.add(p) }
        private val roles = HashMap<String, Map<String, List<Player>>>()
        private fun byRole(nat: String) = roles.getOrPut(nat) { byNat[nat].orEmpty().groupBy { it.mainRole }.mapValues { (_, v) -> v.sortedByDescending { sc(it) } } }
        private val strengths = HashMap<String, Double>()
        private val standings = HashMap<String, Double>()

        /** The squad's strength: each position's best (a second-position player, a little weaker, where nobody plays it as a main one). */
        fun strength(nat: String): Double = strengths.getOrPut(nat) {
            val m = byRole(nat)
            t.lineup.map { r -> m[r]?.firstOrNull()?.let { sc(it) } ?: byNat[nat].orEmpty().filter { it.roles.getOrNull(1) == r }.maxOfOrNull { sc(it) - 3.0 } ?: 35.0 }.average()
        }

        /** For each place of the lineup the player the selectors rate highest, and once a position their second choice. */
        fun squad(nat: String): List<Likely> {
            val seen = HashMap<String, Int>()
            return t.lineup.map { r ->
                val k = seen.merge(r, 1, Int::plus)!! - 1
                val of = byRole(nat)[r].orEmpty()
                Likely(r, of.getOrNull(k)?.id ?: -1, if (k == 0) of.getOrNull(t.lineup.count { it == r })?.id ?: -1 else -1)
            }
        }

        fun seat(p: Player, nat: String): Int = when (byRole(nat)[p.mainRole].orEmpty().indexOf(p)) { 0 -> 0; 1 -> 1; else -> 2 }

        /** Titles the national team won in the game (at most five count) and the size of the country's scene. */
        fun standing(nat: String): Double = standings.getOrPut(nat) {
            val titles = w.teams.firstOrNull { it.nationalOf == nat && it.titleId == titleId }?.trophies?.size ?: 0
            val country = GameData.countries[nat]
            minOf(titles, 5) * 2.0 + ((if (t.isMoba) country?.moba else country?.shooter) ?: 15) * 0.05
        }

        fun pref(p: Player, nat: String): Pref {
            val seat = seat(p, nat)
            val s = strength(nat); val st = standing(nat)
            return Pref(nat, seat, s, st, (when (seat) { 0 -> 25.0; 1 -> 8.0; else -> -40.0 }) + s + st + (if (nat == p.nat) 3.0 else 0.0))
        }
    }

    /**
     * Each player with several nationalities among [nats] (the nations of one event still to name their squads) chooses
     * one of them for the event: a seat first (a starting place, else the bench; never a nation whose selectors would
     * leave them out), then the chance of winning (the squad's strength), the nation's standing in the game (titles, the
     * size of its scene) and a little loyalty to the country of birth. The next event is a new choice.
     */
    fun choose(w: World, titleId: String, nats: Set<String>, all: List<Player>): Map<Int, Choice> {
        val multi = all.filter { p -> p.titleId == titleId && (p.nat2.isNotEmpty() || p.natMore.isNotEmpty()) && p.nats().count { it in nats } >= 2 }
        if (multi.isEmpty()) return emptyMap()
        val ol = Outlook(w, titleId, all)
        val out = HashMap<Int, Choice>()
        for (p in multi) {
            if (!ol.available(p)) continue
            val prefs = p.nats().filter { it in nats }.map { ol.pref(p, it) }.sortedByDescending { it.total }
            out[p.id] = Choice(prefs[0].nat, prefs.drop(1).map { it.nat }, reasons(p, prefs[0], prefs.getOrNull(1)))
        }
        return out
    }

    private fun reasons(p: Player, best: Pref, alt: Pref?): List<String> {
        if (alt == null) return emptyList()
        val out = ArrayList<String>()
        if (best.seat < alt.seat) out.add(if (best.seat == 0) "a starting place" else "a place in the squad")
        if (best.strength >= alt.strength + 1.5) out.add("a stronger squad")
        if (best.standing >= alt.standing + 2.0) out.add("the nation's record in the game")
        if (out.isEmpty()) out.add(if (best.nat == p.nat) "the country of birth" else "a close call")
        return out
    }

    /** A place in a squad named today: who would start and who would be on the bench (-1: nobody plays there professionally). */
    class Likely(val role: String, val starter: Int, val bench: Int)

    /** Who a nation's selectors would name today, by the same marks as before an event (its team's page between events). */
    fun today(w: World, titleId: String, nat: String): List<Likely> =
        Outlook(w, titleId, w.players.filter { it.titleId == titleId && !it.retired && nat in it.nats() }).squad(nat)

    /** How a player's nations compare for them now (the Eligibility tab): best first. */
    fun outlook(w: World, p: Player): List<Pref> {
        val nats = p.nats()
        val all = w.players.filter { it.titleId == p.titleId && it.nats().any { n -> n in nats } }
        val ol = Outlook(w, p.titleId, all)
        return nats.map { ol.pref(p, it) }.sortedByDescending { it.total }
    }

    /** National call-ups across games (season, event, team), latest first, including upcoming events. */
    fun represented(w: World, p: Player): List<Triple<Int, Int, Team>> {
        val out = ArrayList<Triple<Int, Int, Team>>()
        val home = GameChanges.home(p)
        for (team in w.teams) {
            if (team.nationalOf.isEmpty() || (team.titleId != p.titleId && team.titleId != home)) continue
            if (team.squadFor >= 0 && p.id in team.roster) out.add(Triple(w.comps.getOrNull(team.squadFor)?.season ?: w.season, team.squadFor, team))
            for (h in team.history) if (h.compId >= 0 && h.roster.contains(p.id)) out.add(Triple(h.season, h.compId, team))
        }
        return out.distinctBy { it.second to it.third.id }.sortedWith(compareByDescending<Triple<Int, Int, Team>> { it.first }.thenByDescending { it.second })
    }

    /**
     * Name a nation's squad (and coaches) for a competition; [announce] records it and tells the news, inbox and fans.
     * [pass]: the day's squad naming this belongs to (tables shared by its nations).
     */
    fun select(w: World, team: Team, compId: Int, pool0: List<Player>? = null, pools: Map<String, List<Player>>? = null, announce: Boolean = true, chose: Map<Int, Choice> = emptyMap(), pass: Pass? = null): Result {
        val t = Catalogue.get(team.titleId)
        val nat = team.nationalOf
        val base = pool0 ?: w.players.filter { nat in it.nats() && it.titleId == team.titleId && !it.retired }
        val elsewhere = busy(w, team.titleId, team.id)
        // Old enough to play on the day the squad is named (its lineup is set then): a 15-year-old picked at a
        // position could not take the seat, and the lineup put someone else there out of position.
        val wishes = NationalJobs.wishes(w, team)
        val pool = base.filter { !it.retired && it.injuryUntil <= w.day && it.id !in elsewhere && Dates.ageAt(it.birth, w.day) >= t.minAge && eligible(w, it, nat, pools) && (wishes == null || it.id !in wishes.leave) }.distinctBy { it.id }
        val score = HashMap<Int, Double>()
        // Recent form and ability: the division and (more mildly) the region the player plays in count (see nationalScore).
        val rf = recentForm(w, team.titleId)
        // (The nation you coach: whom you want comes first, see NationalJobs.wishes.)
        fun sc(p: Player) = score.getOrPut(p.id) { nationalScore(w, p, rf) + if (wishes != null && p.id in wishes.call) 1000.0 else 0.0 }
        val picked = ArrayList<Player>()
        val roleOf = HashMap<Int, String>()
        val second = HashSet<Int>()
        // Every position: the main-position player in the best form; then a second-position player.
        for (role in t.lineup) pool.filter { it.mainRole == role && it !in picked }.maxByOrNull { sc(it) }?.let { picked.add(it); roleOf[it.id] = role }
        for (role in t.lineup) if (roleOf.values.none { it == role }) pool.filter { it !in picked && it.roles.getOrNull(1) == role }.maxByOrNull { sc(it) }?.let { picked.add(it); roleOf[it.id] = role; second.add(it.id) }
        // Nobody plays the position: an amateur of the position (created once and kept, so he can be scouted and signed).
        val country = GameData.countries[nat]
        val scene = (if (t.isMoba) country?.moba else country?.shooter) ?: 15
        for ((k, role) in t.lineup.filter { r -> roleOf.values.none { it == r } }.withIndex()) {
            // The nation's players of this game when the caller has them grouped (the same players, in the same order,
            // without going through every player of every game for each missing position of each small nation).
            val existing = (if (pools != null) pools[nat].orEmpty() else w.players).firstOrNull { it.nat == nat && it.titleId == t.id && !it.retired && it.mainRole == role && it.career.any { c -> c.type == "amateur (national call-up)" } && it !in picked }
            val p = existing ?: run {
                val rng = Rng.derive(w.seed, "national", team.titleId, nat, role, k, w.season)
                val ctx = dev.uem.em.gen.GenCtx(w, rng)
                dev.uem.em.gen.PlayerGen.generate(ctx, team.titleId, role, nat, rng.int(17, 26), clamp(20.0 + scene * 0.36 + rng.normal(0.0, 3.5), 18.0, 58.0), rng.float(0.0, 8.0)).also {
                    it.career.add(dev.uem.em.model.CareerEntry(w.season, w.day, -1, "amateur (national call-up)"))
                }
            }
            picked.add(p); roleOf[p.id] = role
        }
        val starters = picked.toList()
        // Two substitutes who play a position (main or second), the weakest starter's position first.
        val weakest = starters.minByOrNull { sc(it) }?.let { roleOf[it.id] }
        repeat(2) {
            pool.filter { it !in picked && (it.mainRole in t.lineup || it.roles.getOrNull(1) in t.lineup) }
                .maxByOrNull { sc(it) + (if (it.mainRole == weakest || it.roles.getOrNull(1) == weakest) 3.0 else 0.0) }?.let { picked.add(it); roleOf[it.id] = it.mainRole.takeIf { r -> r in t.lineup } ?: it.roles[1] }
        }
        val before = team.roster.toSet()
        // Compared with the last squad (announced, or the last one to play an event).
        val prevSquad = w.squads.lastOrNull { it.teamId == team.id }?.players?.toSet() ?: team.history.lastOrNull { it.compId >= 0 }?.roster?.toSet() ?: before
        team.roster.clear()
        team.roster.addAll(picked.map { it.id })
        team.active = true
        team.manualLineup = false
        team.squadFor = compId
        team.lineup = Lineups.auto(w, team)
        val squadElo = 1500 + (starters.map { it.ca }.average() - 65) * 18
        team.elo = if (team.elo == 1500.0 && team.trophies.isEmpty()) squadElo else team.elo * 0.5 + squadElo * 0.5
        val coaches = appointCoaches(w, team, pass)
        val newIn = picked.map { it.id }.filter { it !in prevSquad }
        val dropped = prevSquad.filter { it !in team.roster }
        // Notable players of the nationality left out (in the conversation and the news).
        val snubs = pool.filter { it !in picked && it.teamId >= 0 && w.teams[it.teamId].nationalOf.isEmpty() }.sortedByDescending { it.ca }.take(2).map { it.id }
        val res = Result(team, compId, picked, roleOf, second, starters.size, coaches, newIn, dropped, snubs, picked.mapNotNull { p -> chose[p.id]?.takeIf { it.over.isNotEmpty() }?.let { p.id to it } }.toMap())
        if (announce) record(w, res)
        Extras.lastChanges = newIn to dropped
        return res
    }

    /**
     * What one day's squad naming shares between its nations (no match is played in between): each game's series won
     * and lost by club in the last 200 days, and the titles index for the coaches' honours. Each is built once a pass;
     * both went through every fixture of the save, once for each of some 200 nations.
     */
    class Pass(private val w: World) {
        private val tallies = HashMap<String, HashMap<Int, IntArray>>()
        private var titles: Staffing.Titles? = null
        private val staff = HashMap<String, Map<String, List<Staff>>>()
        private val teams = ArrayList<Team>()
        private var seen = 0
        /** A game's working staff by nationality, in the order of the world's list (nobody joins, leaves or retires during a pass, but for the coaches made here for a nation without one: each is only ever that nation's). */
        @Synchronized fun staff(titleId: String, nat: String): List<Staff> =
            staff.getOrPut(titleId) { w.staff.filter { !it.retired && it.titleId == titleId }.groupBy { it.nat } }[nat].orEmpty()
        /** The world's national teams (a nation's first event adds its team). */
        @Synchronized fun national(): List<Team> { while (seen < w.teams.size) { val t = w.teams[seen++]; if (t.nationalOf.isNotEmpty()) teams.add(t) }; return teams }
        @Synchronized fun tally(titleId: String): HashMap<Int, IntArray> = tallies.getOrPut(titleId) { seriesTally(w, titleId) }
        @Synchronized fun titles(): Staffing.Titles = titles ?: Staffing.titles(w).also { titles = it }
    }

    private fun seriesTally(w: World, titleId: String): HashMap<Int, IntArray> {
        val season = HashMap<Int, IntArray>()
        for (f in w.fixtures) if (f.done && f.titleId == titleId && f.day > w.day - 200 && f.a >= 0 && f.b >= 0) {
            season.getOrPut(f.a) { IntArray(2) }[if (f.winner == f.a) 0 else 1]++
            season.getOrPut(f.b) { IntArray(2) }[if (f.winner == f.b) 0 else 1]++
        }
        return season
    }

    /** The head coach (best record and results this season among the nation's coaches) and an analyst; they keep their clubs. */
    private fun appointCoaches(w: World, team: Team, pass: Pass?): List<Pair<Staff, String>> {
        val nat = team.nationalOf
        val idx = pass?.titles() ?: Staffing.titles(w)
        // Series won and lost in the last 200 days by club (shared by every nation of one daily pass, see [Pass]).
        val season = pass?.tally(team.titleId) ?: seriesTally(w, team.titleId)
        fun winRate(s: Staff) = season[s.teamId]?.let { if (it.sum() >= 4) it[0].toDouble() / it.sum() else null }
        fun coachScore(s: Staff): Double {
            val titles = Staffing.honours(w, s, idx).filter { !it.past && it.season >= w.season - 1 }.sumOf { it.pts }
            return s.quality + s.rep * 0.25 + (winRate(s)?.let { (it - 0.5) * 30 } ?: 0.0) + titles * 0.8
        }
        val out = ArrayList<Pair<Staff, String>>()
        // One national job at a time: coaches already named by another nation for an upcoming or current event are out.
        val busy = (pass?.national() ?: w.teams.filter { it.nationalOf.isNotEmpty() }).filter { it.id != team.id && it.squadFor >= 0 }.flatMap { it.staffIds }.toSet()
        val own = pass?.staff(team.titleId, nat) ?: w.staff.filter { !it.retired && it.titleId == team.titleId && it.nat == nat }
        // The nation's own head coaches; else a national-team coach of the country (created once, kept between events).
        val hc = own.filter { it.role == "head-coach" && it.id !in busy }.maxByOrNull { coachScore(it) }
            ?: "national:$nat:${team.titleId}".let { key -> w.staff.firstOrNull { it.realSrc == key && !it.retired } }
            ?: run {
                val country = GameData.countries[nat]
                val scene = (if (Catalogue.get(team.titleId).isMoba) country?.moba else country?.shooter) ?: 15
                Staffing.create(w, Rng.derive(w.seed, "national-coach", nat, team.titleId), "head-coach", nat, team.titleId, clamp(28.0 + scene * 0.4, 25.0, 62.0)).also { it.realSrc = "national:$nat:${team.titleId}" }
            }
        run {
            val wr = winRate(hc)
            val note = listOfNotNull(
                w.teams.getOrNull(hc.teamId)?.let { "head coach of ${it.name}" } ?: if (hc.realSrc.startsWith("national:")) "the federation's own coach" else "free agent",
                wr?.let { "won %d%% of series this season".format((it * 100).roundToInt()) },
                hc.past.count { it.split('|').getOrNull(5) == "1" && it.split('|').getOrNull(6) == "1" }.takeIf { it > 0 }?.let { "${counted(it, "title")} as head coach before the save" },
                "reputation ${hc.rep.roundToInt()}",
            ).joinToString(" · ")
            out.add(hc to note)
        }
        own.filter { it.role in setOf("analyst", "strategic-coach") && it.id != hc.id && it.id !in busy }.maxByOrNull { it.quality + it.rep * 0.2 }
            ?.let { a -> out.add(a to "${Staffing.label(a).lowercase()}${w.teams.getOrNull(a.teamId)?.let { " at ${it.name}" } ?: ""} · ability ${a.quality.roundToInt()}") }
        team.staffIds.clear()
        team.staffIds.addAll(out.map { it.first.id })
        Staffing.epoch++
        return out
    }

    fun record(w: World, r: Result) {
        val team = r.team; val compId = r.compId; val picked = r.picked; val roleOf = r.roleOf; val second = r.second; val starters = r.starters
        val coaches = r.coaches; val newIn = r.newIn; val dropped = r.dropped; val snubs = r.snubs
        val t = Catalogue.get(team.titleId)
        val c = w.comps.getOrNull(compId)
        val bestByRole = HashMap<String, Int>()
        val notes = picked.mapIndexed { i, p ->
            val role = roleOf[p.id] ?: p.mainRole
            val isBest = i < starters && bestByRole.putIfAbsent(role, p.id) == null
            why(w, p, t.role(role).name, p.id in second, i >= starters, isBest) +
                (r.chose[p.id]?.let { ch -> " · chose ${GameData.countryInText(ch.nat)} over ${ch.over.joinToString(" and ") { GameData.countryInText(it) }} (${ch.reasons.joinToString(", ")})" } ?: "")
        }
        // Squads worth announcing: the stronger nations of each event, yours and followed ones. Every squad is kept for
        // the national team's page (until 22 Dec 2026 the others were not recorded at all: the owner found Singapore's
        // League of Legends page showing one squad in nine years); years two or more back are packed at the season's
        // end (model.SquadArchive), about 100 bytes a squad.
        val rank = c?.let { cc -> w.teams.filter { it.titleId == team.titleId && it.nationalOf.isNotEmpty() && it.squadFor == cc.id }.sortedByDescending { it.elo }.indexOf(team) } ?: 0
        val mine = picked.any { w.isUserTeam(it.teamId) } || coaches.any { w.isUserTeam(it.first.teamId) } || team.id in w.followed
        val notable = rank in 0 until 12 || mine || (c != null && c.entrants.none { it.startsWith("continent:") })
        w.squads.add(SquadPick(w.day, team.id, compId, team.titleId, picked.map { it.id }, picked.map { roleOf[it.id] ?: it.mainRole }, notes,
            coaches.map { it.first.id }, coaches.map { it.second }, newIn, dropped, snubs, minor = !notable))
        if (!notable) return
        val event = c?.short ?: "the next event"
        val lines = picked.mapIndexed { i, p -> "${p.handle}: ${notes[i]}" } + coaches.map { (s, n) -> "${Staffing.label(s)} ${s.name()}: $n" }
        val changes = if (newIn.isEmpty() && dropped.isEmpty()) "Unchanged from the last squad." else
            "In: ${newIn.joinToString { w.players[it].handle }.ifEmpty { "none" }}; out: ${dropped.joinToString { w.players[it].handle }.ifEmpty { "none" }}."
        w.news.add(News(w.day, "${team.name} name their ${t.short} squad for $event", "$changes\n" + lines.joinToString("\n"), listOf(team.id)))
        // Your players and staff hear it first.
        for ((i, p) in picked.withIndex()) if (w.isUserTeam(p.teamId))
            w.inbox.add(Message(w.day, "${team.name} selectors", "${p.handle} called up by ${team.name}", "${p.handle} joins ${team.name} for $event: ${notes[i]}. Back with you when the event ends."))
        for ((s, n) in coaches) if (w.isUserTeam(s.teamId))
            w.inbox.add(Message(w.day, "${team.name} selectors", "${s.name()} named ${Staffing.label(s).lowercase()} of ${team.name}", "${s.name()} works with ${team.name} for $event ($n) and keeps the club job."))
    }

    /** The event is over: the squad steps down (kept in the history) and the team is empty until the next one. */
    fun stepDown(w: World, team: Team, compId: Int, record: Map<Int, IntArray> = eventRecord(w, compId)) {
        if (team.roster.isNotEmpty() && compId >= 0) {
            val c = w.comps[compId]
            val place = c.placements.indexOf(team.id).let { if (it >= 0) it + 1 else 0 }
            val (wn, ls) = record[team.id] ?: IntArray(2)
            team.history.add(TeamSeason(c.season, -1, place, wn, ls, team.elo, team.roster.toIntArray(), compId))
            NationalJobs.over(w, team, c, place, wn, ls)
        }
        team.roster.clear()
        team.lineup = ArrayList()
        team.staffIds.clear()
        team.squadFor = -1
        team.active = false
        Staffing.epoch++
    }

    /** An event's series won and lost, by team (one pass through the fixtures for all of its teams). */
    internal fun eventRecord(w: World, compId: Int): Map<Int, IntArray> {
        val out = HashMap<Int, IntArray>()
        if (compId >= 0) for (f in w.fixtures) if (f.compId == compId && f.done) for (t in intArrayOf(f.a, f.b)) out.getOrPut(t) { IntArray(2) }[if (f.winner == t) 0 else 1]++
        return out
    }

    // --------------------------------------------------------------------------------- the window

    private fun national(c: Competition) = c.entrants.any { it.startsWith("continent:") || it.startsWith("nations:") || it.startsWith("qual:") }

    /** The nations an upcoming event will have (null while a qualifier is still being played). */
    private fun nationsFor(w: World, c: Competition): List<Team>? {
        val out = LinkedHashSet<Team>()
        for (rule in c.entrants) {
            val p = rule.split(':')
            when (p[0]) {
                "continent" -> Extras.nationsOf(p.drop(2).joinToString(":")).forEach { out.add(Extras.nationalTeam(w, p[1], it)) }
                "nations" -> Extras.strongestNations(w, p[1], p[2].toInt()).forEach { out.add(Extras.nationalTeam(w, p[1], it)) }
                "qual" -> {
                    val src = w.comps.getOrNull(p[1].toIntOrNull() ?: -1) ?: continue
                    if (!src.done) return null
                    src.placements.map { w.teams[it] }.filter { it.nationalOf.isNotEmpty() }.take(p[2].toInt()).forEach { out.add(it) }
                }
            }
        }
        return out.toList()
    }

    /** Daily: selectors name squads for national events starting within [SELECT_DAYS] days. */
    /** Whether national squads are named on this day (the longest start-of-day step: every nation of a game is picked). */
    fun selectionDue(w: World, day: Int): Boolean = w.comps.any { c ->
        !c.done && national(c) && c.status == 0 && c.startDay - day in 0..SELECT_DAYS && (nationsFor(w, c)?.any { it.squadFor != c.id } ?: false)
    }

    fun daily(w: World) { for (s in dailySteps(w)) { s.compute?.invoke(); s.work() } }

    /**
     * The day's squad naming in short steps, so the app can run it between frames like the rest of a day (it used to
     * take a second or two in one go, behind a page that blocked the game): for each national event naming squads
     * today, the players' nation choices and the form tables (read-only: any thread), one step per nation, strongest
     * first, then the announcements. Steps are made as the sequence is read, each after the one before has run (an
     * event's nations depend on the squads named for the events before it). Run in a row they do what one pass did.
     */
    fun dailySteps(w: World): Sequence<Advance.DayRun.Step> = sequence {
        val pass = Pass(w)
        val n = w.comps.size
        for (i in 0 until n) {
            val c = w.comps[i]
            if (c.done || !national(c) || (c.status == 0 && c.startDay - w.day !in 0..SELECT_DAYS)) continue
            val teams = nationsFor(w, c) ?: continue
            // An event already under way (an older save, a late entrant) names any squad it is missing at once.
            val todo = teams.filter { it.squadFor != c.id && (c.status == 0 || it.roster.isEmpty()) }
            yieldAll(nameSquadSteps(w, c.titleId, c.id, todo, pass))
        }
    }

    /**
     * Name the squads of [todo] for one event. Players with several nationalities among these nations choose theirs
     * first ([choose]) and are left out of the others' pools; every squad is selected (the stronger nations first, so a
     * player in two pools all the same joins the stronger one), then recorded and announced.
     */
    fun nameSquads(w: World, titleId: String, compId: Int, todo: List<Team>) {
        for (s in nameSquadSteps(w, titleId, compId, todo, Pass(w))) { s.compute?.invoke(); s.work() }
    }

    private fun nameSquadSteps(w: World, titleId: String, compId: Int, todo: List<Team>, pass: Pass): Sequence<Advance.DayRun.Step> = sequence {
        if (todo.isEmpty()) return@sequence
        var byNat: Map<String, List<Player>> = emptyMap()
        var dual: Map<String, List<Player>> = emptyMap()
        var chose: Map<Int, Choice> = emptyMap()
        var last: Map<Int, String> = emptyMap()
        val nats = todo.map { it.nationalOf }.toSet()
        // Each nation's best amateurs (national amateur leagues) who would be among its three best in a position become full players first.
        yield(Advance.DayRun.Step(work = { dev.uem.em.mgmt.Amateur.forNations(w, titleId, nats) }, name = "national squads (amateur call-ups)"))
        // Reading only (the simulation threads in the app): the game's players by nationality, who chooses which nation,
        // the nations each player last played for, and the tables every nation's selection reads.
        yield(Advance.DayRun.Step(work = {}, compute = {
            val all = w.players.filter { it.titleId == titleId && !it.retired }
            byNat = all.groupBy { it.nat }
            dual = byOtherNats(all)
            chose = choose(w, titleId, nats, all)
            last = if (chose.isEmpty()) emptyMap() else lastNations(w, titleId)
            recentForm(w, titleId); pass.tally(titleId); pass.titles()
        }, name = "national squads (pools)"))
        val res = ArrayList<Result>()
        for (team in todo.sortedByDescending { it.elo }) yield(Advance.DayRun.Step(work = {
            val nat = team.nationalOf
            val pool = (byNat[nat].orEmpty() + dual[nat].orEmpty()).filter { p -> chose[p.id]?.let { it.nat == nat } ?: true }
            res.add(select(w, team, compId, pool, byNat, announce = false, chose = chose, pass = pass))
        }, name = "national squad"))
        yield(Advance.DayRun.Step(work = { announce(w, compId, res, last) }, name = "national squads (news)"))
    }

    /** The squads named for one event recorded and announced, strongest nation first, with notable players' switches of nation. */
    private fun announce(w: World, compId: Int, res: List<Result>, last: Map<Int, String>) {
        for (r in res.sortedByDescending { it.team.elo }) {
            // The nation you coach: a proposal, announced when you settle it (or when the squads are registered).
            if (r.team.id == w.nationalTeam) NationalJobs.proposed(w, r) else record(w, r)
            // A notable player switching nations is news.
            for ((pid, ch) in r.chose) {
                val p = w.players[pid]
                val before = last[pid] ?: continue
                if (before == ch.nat || (p.rep < 55 && !w.isUserTeam(p.teamId))) continue
                val event = w.comps.getOrNull(compId)?.short ?: "the next event"
                w.news.add(News(w.day, "${p.handle} switches to ${r.team.name}", "${p.handle} played for ${GameData.countryInText(before)} last time and represents ${GameData.countryInText(ch.nat)} at $event: ${ch.reasons.joinToString(", ")}.", listOf(r.team.id)))
                if (w.isUserTeam(p.teamId)) w.inbox.add(Message(w.day, "${r.team.name} selectors", "${p.handle} represents ${GameData.countryInText(ch.nat)}", "${p.handle} chose ${GameData.countryInText(ch.nat)} over ${ch.over.joinToString(" and ") { GameData.countryInText(it) }} for $event (${ch.reasons.joinToString(", ")})."))
            }
        }
    }

    /** The nation each player last played for in a game (national teams' past squads, by event). */
    private fun lastNations(w: World, titleId: String): Map<Int, String> {
        val best = HashMap<Int, Pair<Int, String>>()
        for (team in w.teams) {
            if (team.nationalOf.isEmpty() || team.titleId != titleId) continue
            for (h in team.history) if (h.compId >= 0) for (pid in h.roster) {
                val cur = best[pid]
                if (cur == null || h.compId > cur.first) best[pid] = h.compId to team.nationalOf
            }
        }
        return best.mapValues { it.value.second }
    }
}
