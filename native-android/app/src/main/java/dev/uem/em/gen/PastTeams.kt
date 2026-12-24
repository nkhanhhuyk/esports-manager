package dev.uem.em.gen

import dev.uem.em.comp.Leagues
import dev.uem.em.core.Rng
import dev.uem.em.core.clamp
import dev.uem.em.data.DataSource
import dev.uem.em.data.GameData
import dev.uem.em.mgmt.Careers
import dev.uem.em.mgmt.Circuits
import dev.uem.em.model.Org
import dev.uem.em.model.Team
import dev.uem.em.model.World
import dev.uem.em.titles.Catalogue
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.math.roundToInt

/**
 * The real teams of the past: disbanded, renamed or without a league place now (the owner, 23 Dec 2026: every past team of
 * the database plays in the amateur scene, before any club is made up). The list, src/data/real/pastTeams.json, was compiled
 * by hand from the rosters, careers and honours in that folder: name, tag, home country, years and fame.
 *
 * Every one is a team of its own beside what became of it (SK Telecom T1 and T1, Samsung Galaxy and Gen.G). It plays its
 * country's amateur league with generated players and staff ([dev.uem.em.mgmt.Amateur]); the amateur circuits take these
 * teams before they make up a club ([Circuits]), and a league that expands can bring one back ([Leagues.dormant]). Its real
 * rosters and titles are on its page.
 *
 * In [World.teams] a past team that has no full team now is a record without players (not [Team.active]).
 */
object PastTeams {
    /** [record]: the team's name in the records (rosters, careers, honours), where it can differ ("Griffin (Korean Team)"). */
    class Entry(val titleId: String, val name: String, val short: String, val country: String, val from: Int, val to: Int, val fame: Int, val record: String) {
        /** "2013–2019", "2016", or nothing when no source has the years. */
        val years: String get() = if (from <= 0) "" else if (from == to) "$from" else "$from–$to"
    }

    /** Kind of a team record in older careers that is only another name of a club (never active, hidden from lists and the search). */
    const val ALIAS = "alias"

    private class Data(val teams: Map<String, List<Entry>>, val byName: Map<String, Entry>, val others: Map<String, List<Pair<String, String>>>, val clubOf: Map<String, String>)

    @Volatile private var src: DataSource? = null
    @Volatile private var data: Data? = null

    fun init(s: DataSource) { src = s; data = null }

    private fun data(): Data = data ?: synchronized(this) { data ?: read().also { data = it } }

    private fun read(): Data {
        val root = runCatching { Json.parseToJsonElement(src!!.read("pastTeams.json")).jsonObject }.getOrNull() ?: return Data(emptyMap(), emptyMap(), emptyMap(), emptyMap())
        fun JsonArray.s(i: Int) = this[i].jsonPrimitive.content
        val teams = root["teams"]!!.jsonObject.mapValues { (title, l) ->
            l.jsonArray.map { e -> e.jsonArray.let { a -> Entry(title, a.s(0), a.s(1), a.s(2), a.s(3).toInt(), a.s(4).toInt(), a.s(5).toInt(), if (a.size > 6) a.s(6) else a.s(0)) } }
        }
        val byName = HashMap<String, Entry>()
        for (l in teams.values) for (e in l) { byName[key(e.titleId, e.name)] = e; byName.putIfAbsent(key(e.titleId, e.record), e) }
        val others = root["out"]!!.jsonObject.mapValues { (_, l) -> l.jsonArray.map { e -> e.jsonArray.let { it.s(0) to it.s(1) } } }
        val clubOf = HashMap<String, String>()
        for ((title, l) in others) for ((n, club) in l) clubOf[key(title, n)] = club
        return Data(teams, byName, others, clubOf)
    }

    private fun key(titleId: String, name: String) = "$titleId|${Careers.norm(name)}"

    /** A game's past teams, most famous first. */
    fun of(titleId: String): List<Entry> = data().teams[titleId].orEmpty()

    /** The past team of this name (as the game shows it, or as the records have it), or null. */
    fun find(titleId: String, name: String): Entry? = data().byName[key(titleId, name)]

    /** The past team a team of the world is, or null (a made-up club, a club of today, a second or a national team). */
    fun find(team: Team): Entry? {
        if (!team.real || team.nationalOf.isNotEmpty() || team.parentId >= 0) return null
        // (In an older career a generated club can have a past team's name already: the past team adds its country, see [apply].)
        return find(team.titleId, team.name) ?: find(team.titleId, team.name.dropLast(3)).takeIf { it != null && team.name.endsWith(" ${it.country}") }
    }

    /** The name the records know a team by. */
    fun record(titleId: String, name: String): String = find(titleId, name)?.record ?: name

    /** The past team a name in the records stands for: its own, or another name of it ("Suning Gaming" is Suning); null for a club of today. */
    fun behind(titleId: String, name: String): Entry? = find(titleId, name) ?: clubOf(titleId, name)?.takeIf { it.isNotEmpty() }?.let { find(titleId, it) }

    /**
     * The teams of a game under every name the records have for them, as [norm] writes names: their own, a past team's name
     * there, and another name of a club ("Cloud9" is Cloud9 Kia).
     */
    fun byRecord(w: World, titleId: String, norm: (String) -> String): Map<String, Int> {
        val out = HashMap<String, Int>()
        for (t in w.teams) if (t.titleId == titleId && t.real && t.nationalOf.isEmpty() && t.kind != ALIAS) {
            val k = norm(t.name)
            if (k !in out || t.active) out[k] = t.id
        }
        for (e in of(titleId)) if (e.record != e.name) out[norm(e.name)]?.let { out.putIfAbsent(norm(e.record), it) }
        for ((n, club) in data().others[titleId].orEmpty()) if (club.isNotEmpty()) out[norm(club)]?.let { out.putIfAbsent(norm(n), it) }
        return out
    }

    /** For a name in the records that is no team of its own: the club it belongs to ("" when it is none's); null for every other name. */
    fun clubOf(titleId: String, name: String): String? = data().clubOf[key(titleId, name)]

    /** The names in the records that are no team of their own, by game: name to the club it belongs to ("" when it is none's). */
    fun others(): Map<String, List<Pair<String, String>>> = data().others

    /** Whether a team record has no players, no league place and no other use: a past team that could play. */
    fun asleep(t: Team) = !t.active && t.real && t.leagueId < 0 && t.parentId < 0 && t.nationalOf.isEmpty() && t.squadFor < 0 && t.kind != ALIAS && t.roster.isEmpty()

    /** Whether the organisation has another team of its own in the game (MIBR Academy of VCL Brazil): it runs one full team there. */
    private fun beside(w: World, t: Team) = w.orgs[t.orgId].teams.any { id ->
        w.teams[id].let { it.id != t.id && it.titleId == t.titleId && it.active && it.parentId < 0 && it.nationalOf.isEmpty() }
    }

    /**
     * A game's past teams that have no full team now, with what the list knows of them, most famous first (never your own
     * organisation's). [full]: only those that can get one; the others play their country's amateur league all the same.
     */
    fun waiting(w: World, titleId: String, full: Boolean = true): List<Pair<Team, Entry>> =
        if (w.fictional) emptyList()
        else w.teams.mapNotNull { t -> if (t.titleId == titleId && asleep(t) && !w.isUserTeam(t.id) && !(full && beside(w, t))) find(t)?.let { t to it } else null }
            .sortedWith(compareByDescending<Pair<Team, Entry>> { it.second.fame }.thenBy { it.first.id })

    /** Supporters a past team starts its amateur life with: the better known, the more. */
    fun fans(e: Entry, rng: Rng): Double = 1_500.0 + e.fame * 50 + rng.float(0.0, 600.0)

    /**
     * An organisation of the records without a professional team has the supporters and the money of an amateur club. Its own were
     * drawn like a professional one's: until 24 Dec 2026 over a hundred kept them (Rascal Jester had 570,000 supporters).
     */
    private fun modest(o: Org, e: Entry) {
        val rng = Rng.of("past-means|${o.name}")
        dev.uem.em.mgmt.Supporters.setTotal(o, fans(e, rng))
        o.balance = minOf(o.balance, rng.float(8_000.0, 30_000.0))
    }

    /** The same for a career from before, once: clubs that never played professionally in it and have far more supporters than an amateur club gathers. */
    fun modest(w: World) {
        for (o in w.orgs) {
            if (!o.real || o.id == w.userOrg || !small(w, o) || o.teams.any { id -> w.teams[id].history.any { it.leagueId >= 0 } }) continue
            val e = o.teams.firstNotNullOfOrNull { id -> find(w.teams[id]) } ?: continue
            if (o.fans > 4 * (1_800.0 + e.fame * 50)) modest(o, e)
        }
    }

    fun note(e: Entry) = "Real team of the past${if (e.years.isEmpty()) "" else " (${e.years})"}: a team of its own in this game, with generated players and staff"

    /** A past team plays again as an amateur club (the caller gives it players). */
    fun wake(w: World, team: Team, kind: String, rng: Rng) {
        val e = find(team)
        team.active = true
        team.kind = kind
        team.region = GameData.regionOf(e?.country ?: w.orgs[team.orgId].country)
        team.elo = 1500.0 - rng.float(250.0, 420.0)
        team.aggression = rng.float(35.0, 70.0); team.chemistry = 48.0; team.metaAdapt = 50.0; team.coach = rng.float(25.0, 45.0)
        if (e != null) team.dataNote = note(e)
    }

    /** Whether an organisation has no professional team: its fans and money are then its amateur club's. */
    fun small(w: World, o: Org) = o.teams.none { w.teams[it].active && w.teams[it].kind.isEmpty() && w.teams[it].nationalOf.isEmpty() }

    /**
     * Every past team as a team record of its own: new worlds and older careers alike, once ([World.histTeams] 2). A record
     * the world has already (the history file's teams, earlier versions' "historical teams") gets the list's name, tag and
     * home; one that plays in a league keeps its place. Names that are no team of their own (a sponsor's version of a club's
     * name, an academy, a women's team) are set aside in older careers. Returns how many were added.
     */
    fun apply(w: World): Int {
        w.histTeams = 2
        if (w.fictional) return 0
        var added = 0
        fun norm(s: String) = Careers.norm(s)
        val orgByName = HashMap<String, Org>(); val orgsByKey = HashMap<String, MutableList<Org>>()
        fun know(o: Org) { if (o.teams.any { WorldGen.namesake(w.teams[it].titleId, w.teams[it].name) }) return; orgByName.putIfAbsent(norm(o.name), o); orgsByKey.getOrPut(WorldGen.orgKey(o.name)) { ArrayList(1) }.add(o) }
        for (o in w.orgs) know(o)
        // Records that turn out to be another name of a club: the players who left them left the club.
        val moved = HashMap<Int, Int>()
        for (id in w.titles) {
            val t = Catalogue.get(id)
            val here = HashMap<String, Team>()
            for (x in w.teams) if (x.titleId == id && x.nationalOf.isEmpty() && x.kind != ALIAS) {
                val k = norm(x.name)
                val prev = here[k]
                if (prev == null || (x.active && !prev.active)) here[k] = x
            }
            for ((name, club) in data().others[id].orEmpty()) {
                val x = here[norm(name)]?.takeIf { asleep(it) } ?: continue
                val home = if (club.isEmpty()) null else here[norm(club)] ?: find(id, club)?.let { here[norm(it.name)] ?: here[norm(it.record)] }
                if (home === x) continue
                x.kind = ALIAS
                x.dataNote = if (home != null) "Another name of ${home.name}, a team of its own in this game" else "A name from the records that is no club of its own: a second team, a national team or a passing roster"
                if (home != null) moved[x.id] = home.id
                here.remove(norm(name))
            }
            for (e in of(id)) {
                val listed = here[norm(e.name)]; val recorded = here[norm(e.record)]
                // It plays in a league under the list's name already (see WorldGen.createClub): a record under its other name is the same team.
                val plays = listed != null && recorded != null && listed !== recorded && listed.real && !asleep(listed) && asleep(recorded)
                if (plays) {
                    recorded!!.kind = ALIAS; recorded.dataNote = "Another name of ${listed!!.name}, a team of its own in this game"; moved[recorded.id] = listed.id; here.remove(norm(e.record))
                }
                val old = if (plays) listed else recorded ?: listed
                // A second record of the same team, under its other name (older careers): one page is enough.
                here[norm(e.name)]?.takeIf { old != null && it !== old && asleep(it) }?.let { x ->
                    x.kind = ALIAS; x.dataNote = "Another name of ${old!!.name}, a team of its own in this game"; moved[x.id] = old.id; here.remove(norm(e.name))
                }
                val region = GameData.regionOf(e.country)
                // A made-up club of an older career that has the name keeps it.
                val taken = here[norm(e.name)]?.takeIf { !it.real } != null
                val name = if (taken) "${e.name} ${e.country}" else e.name
                if (old != null && old.real) {
                    if (!asleep(old)) continue
                    val org = w.orgs[old.orgId]
                    if (org.teams.none { w.teams[it].active }) {
                        if (WorldGen.orgKey(org.name) == WorldGen.orgKey(old.name) && (norm(name) == norm(org.name) || norm(name) !in orgByName)) { org.name = name; org.short = e.short; know(org) }
                        org.country = e.country; org.region = region
                        modest(org, e)
                    }
                    old.name = name; old.short = e.short; old.region = region; old.country = e.country; old.kind = ""
                    old.dataNote = note(e)
                    continue
                }
                val rng = Rng.of("past|$id|${norm(e.record)}")
                // One organisation for a club's teams in several games: the same name, or the same club from the same country.
                fun free(o: Org) = o.teams.none { w.teams[it].titleId == id && w.teams[it].kind != ALIAS } && !(o.id == w.userOrg)
                val org = if (WorldGen.namesake(id, name)) null else orgByName[norm(name)]?.takeIf { free(it) } ?: orgsByKey[WorldGen.orgKey(name)]?.firstOrNull { it.country == e.country && it.real && free(it) }
                val its = org ?: run {
                    val own = if (norm(name) in orgByName) "$name ${t.short}" else name
                    val based = ClubHomes.org(WorldGen.orgKey(id, name)) ?: e.country
                    Org(w.orgs.size, own, e.short, based, GameData.regionOf(based), rep = clamp(12 + e.fame * 0.25 + rng.normal(0.0, 4.0), 6.0, 45.0).roundToInt().toDouble(),
                        fans = fans(e, rng), balance = rng.float(8_000.0, 30_000.0)).also { o -> o.real = true; w.orgs.add(o); know(o) }
                }
                val team = Team(w.teams.size, its.id, id, name, e.short, region, style = rng.pick(t.styles), elo = 1450.0, real = true, active = false, country = e.country, dataNote = note(e))
                w.teams.add(team); its.teams.add(team.id)
                here[norm(name)] = team
                added++
            }
        }
        if (moved.isNotEmpty()) for (p in w.players) {
            if (p.career.none { it.teamId in moved }) continue
            for (i in p.career.indices) p.career[i].let { c -> moved[c.teamId]?.let { to -> p.career[i] = dev.uem.em.model.CareerEntry(c.season, c.day, to, c.type, c.intakePotential) } }
        }
        return added
    }
}
