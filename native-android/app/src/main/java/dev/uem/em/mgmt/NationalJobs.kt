package dev.uem.em.mgmt

import dev.uem.em.comp.Season
import dev.uem.em.core.Dates
import dev.uem.em.core.Rng
import dev.uem.em.core.clamp
import dev.uem.em.core.counted
import dev.uem.em.core.ordinal
import dev.uem.em.data.GameData
import dev.uem.em.model.Competition
import dev.uem.em.model.Fixture
import dev.uem.em.model.Message
import dev.uem.em.model.News
import dev.uem.em.model.Player
import dev.uem.em.model.Staff
import dev.uem.em.model.Team
import dev.uem.em.model.World
import dev.uem.em.sim.Lineups
import dev.uem.em.titles.Catalogue
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlinx.serialization.Serializable

/** One event with your nation: the place the federation asked for and what came of it. */
@Serializable
class NationalRun(val compId: Int, val season: Int, val goal: Int, var place: Int = 0, var won: Int = 0, var lost: Int = 0)

/** Your job with a national team, beside the club. */
@Serializable
class NationalJob(
    val teamId: Int,
    val titleId: String,
    val day: Int,
    val season: Int,
    /** The contract's last season. */
    var until: Int,
    /** How content the federation is (0–100; below [NationalJobs.LOW] on 1 December it looks for somebody else). */
    var trust: Double = 50.0,
    val runs: MutableList<NationalRun> = ArrayList(),
    /** Players you call up at the next naming whatever the selectors think, and players you leave out. */
    val call: MutableList<Int> = ArrayList(),
    val leave: MutableList<Int> = ArrayList(),
    /** The event whose squad is yours to change still: the staff's proposal stands, nothing is announced (-1: none). */
    var naming: Int = -1,
    /** How your nation plays (blank: the staff's choice). */
    var style: String = "",
    /** The day the job ended (0: it is yours), and why. */
    var ended: Int = 0,
    var why: String = "",
)

/** A federation that wants you as its head coach. */
@Serializable
class NationalOffer(val teamId: Int, val titleId: String, val day: Int, val until: Int)

/**
 * Coaching a national team beside your club (the owner, 25 Dec 2026). A federation offers its job on 1 February, or you ask
 * for one that is open to you; one job at a time. [Nations] still proposes the squad ten days before an event: for your
 * nation the proposal goes by your wishes ([NationalJob.call], [NationalJob.leave]) and is yours to change until the squads
 * are registered; then it is announced as it stands, so Continue never waits for you. The matches are played like your club's
 * (World.isMine). The federation asks for a place at each event, and looks at its coach once a year.
 */
object NationalJobs {
    const val LOW = 25.0
    /** Substitutes in a squad. */
    const val SUBS = 2
    /** Seasons of a contract. */
    const val YEARS = 2

    /** The job you hold (null: none). */
    fun now(w: World): NationalJob? = w.nationalJobs.lastOrNull()?.takeIf { it.ended == 0 }

    /** Whether you play this series yourself: your nation's always, your club's when your job there has the tactics. */
    fun mayPlay(w: World, f: Fixture): Boolean {
        val nat = w.nationalTeam
        if (nat >= 0 && (f.a == nat || f.b == nat)) return true
        return (w.isUserTeam(f.a) || w.isUserTeam(f.b)) && Roles.can(w, "tactics")
    }

    // --------------------------------------------------------------------------------- standing

    /** Your standing with federations in a game (0–100): your club's name, your results in the game and abroad, your work with nations. */
    fun level(w: World, titleId: String): Double {
        val org = w.orgs.getOrNull(w.userOrg)
        val plays = org?.teams?.any { w.teams[it].titleId == titleId } == true
        val runs = w.nationalJobs.flatMap { it.runs }.filter { it.place > 0 }
        return (org?.rep ?: 30.0) * (if (plays) 0.72 else 0.55) + (w.managerStanding["Game · $titleId"] ?: 0) / 8.0 +
            (w.managerStanding["Specialty · international"] ?: 0) / 12.0 +
            minOf(12.0, runs.count { it.place <= it.goal } * 3.0) - minOf(6.0, runs.count { it.place > it.goal } * 1.5)
    }

    /** What the federation of the [rank]th strongest nation of a game (0: the strongest) asks of its coach. */
    fun demand(rank: Int): Double = 86.0 - 13.0 * ln(1.0 + rank)

    /** A nation's job as you see it: how strong it is, the standing it asks for, and yours for it (a little more in your club's country). */
    class Post(val nat: String, val rank: Int, val strength: Double, val demand: Double, val standing: Double) { val open get() = standing >= demand }

    /** Every nation that can field a team in a game, strongest first (reads the world only). */
    fun posts(w: World, titleId: String): List<Post> {
        val t = Catalogue.get(titleId)
        val all = w.players.filter { it.titleId == titleId && !it.retired }
        val nats = all.groupingBy { it.nat }.eachCount().filter { it.value >= t.teamSize && it.key in GameData.countries }.keys
        val ol = Nations.Outlook(w, titleId, all)
        val mine = level(w, titleId)
        val home = w.orgs.getOrNull(w.userOrg)?.country.orEmpty()
        return nats.map { it to ol.strength(it) }.sortedWith(compareByDescending<Pair<String, Double>> { it.second }.thenBy { it.first })
            .mapIndexed { i, (nat, s) -> Post(nat, i, s, demand(i), mine + if (nat == home) 6.0 else 0.0) }
    }

    // --------------------------------------------------------------------------------- taking and leaving a job

    /** Why you cannot take a nation's job today (null: you can). */
    fun blocked(w: World, titleId: String, nat: String): String? {
        if (w.spectator || w.userOrg < 0) return "A job with a national team goes with a career at a club."
        if (now(w) != null) return "You coach a national team already. Step down there first."
        val team = w.nationalTeams.of(w.teams, titleId, nat) ?: return null
        if (w.comps.getOrNull(team.squadFor)?.status == 1) return "${team.name} are playing ${w.comps[team.squadFor].short}. Ask again after it."
        return null
    }

    fun take(w: World, titleId: String, nat: String): NationalJob? {
        if (blocked(w, titleId, nat) != null) return null
        val team = Extras.nationalTeam(w, titleId, nat)
        val job = NationalJob(team.id, titleId, w.day, w.season, w.season + YEARS - 1 + if (Season.over(w)) 1 else 0)
        w.nationalJobs.add(job)
        w.nationalOffers.clear()
        // (A squad named already is yours to change until its event registers it.)
        if (team.squadFor >= 0 && w.comps.getOrNull(team.squadFor)?.status == 0) open(w, job, team.squadFor)
        val t = Catalogue.get(titleId)
        w.news.add(News(w.day, "${team.name} appoint ${w.managerName}", "${w.managerName} takes charge of the ${t.name} national team until the end of ${job.until}, beside the job at ${w.orgs[w.userOrg].name}.", listOf(team.id)))
        w.inbox.add(Message(w.day, from(team), "Welcome to ${team.name}",
            "Your contract runs until the end of ${job.until}. The continental qualifiers are played in spring, the Nations Cup in November.\n" +
                "Your staff propose a squad ${Nations.SELECT_DAYS} days before each event, by your wishes. You can change it until the squads are registered, three days before the first match. " +
                "Nobody waits for you: a squad you leave alone is announced as it stands."))
        return job
    }

    /** An open job asked for: the answer in words, and whether it is yours. */
    fun apply(w: World, titleId: String, post: Post): Pair<Boolean, String> {
        blocked(w, titleId, post.nat)?.let { return false to it }
        val name = GameData.countryInText(post.nat)
        if (!post.open) return false to "The federation of $name looks for a coach with a bigger name (standing ${post.demand.roundToInt()}, yours is ${post.standing.roundToInt()})."
        val job = take(w, titleId, post.nat) ?: return false to "The job is not free."
        return true to "You coach $name until the end of ${job.until}."
    }

    fun decline(w: World, o: NationalOffer) { w.nationalOffers.remove(o) }

    /** You step down, or the federation lets you go. */
    fun end(w: World, why: String) {
        val job = now(w) ?: return
        if (job.naming >= 0) announce(w)
        job.ended = maxOf(1, w.day)
        job.why = why
        val team = w.teams[job.teamId]
        team.manualLineup = false; team.lineupSig = 0
        w.news.add(News(w.day, "${w.managerName} leaves ${team.name}", "${record(job)}. ${why.replaceFirstChar { it.uppercase() }}.", listOf(team.id)))
    }

    /** "5–2 in series over 3 events". */
    fun record(job: NationalJob): String = "${job.runs.sumOf { it.won }}–${job.runs.sumOf { it.lost }} in series over ${counted(job.runs.count { it.place > 0 }, "event")}"

    private fun from(team: Team) = team.name + FEDERATION
    private const val FEDERATION = " federation"
    /** A message of a national federation (it leads to the page of the job). */
    fun wrote(m: Message) = m.from.endsWith(FEDERATION)

    // --------------------------------------------------------------------------------- the year

    /** Daily: offers on 1 February, the squad announced when its event registers, the federation's review on 1 December. */
    fun daily(w: World) {
        val job = now(w)
        if (job != null && job.naming >= 0) w.comps.getOrNull(job.naming).let { c -> if (c == null || c.status != 0 || c.startDay <= w.day + 3) announce(w) }
        if (w.nationalOffers.isNotEmpty()) w.nationalOffers.removeAll { it.until < w.day }
        if (Dates.dom(w.day) != 1) return
        when (Dates.month(w.day)) {
            2 -> if (job == null && !w.autopilot && !w.sacked) offers(w)
            12 -> if (job != null) review(w, job)
        }
    }

    /** The strongest nations that would have you, in your club's games: two at most, and your club's country among them when it would. */
    private fun offers(w: World) {
        val org = w.orgs.getOrNull(w.userOrg) ?: return
        val rng = Rng.derive(w.seed, "national-offers", w.season)
        val seen = HashSet<String>()
        val picks = ArrayList<Pair<String, Post>>()
        for (titleId in org.teams.map { w.teams[it] }.filter { it.active }.map { it.titleId }.distinct()) {
            val open = posts(w, titleId).filter { it.open && blocked(w, titleId, it.nat) == null }
            open.firstOrNull { it.nat == org.country }?.let { picks.add(titleId to it) }
            // (One of the best six: the same nation does not write every year.)
            open.filter { it.nat != org.country }.take(6).let { if (it.isNotEmpty()) picks.add(titleId to it[rng.int(0, it.size - 1)]) }
        }
        for ((titleId, post) in picks.sortedByDescending { (_, p) -> p.strength + if (p.nat == org.country) 100.0 else 0.0 }) {
            if (w.nationalOffers.size >= 2 || !seen.add(post.nat)) continue
            val team = Extras.nationalTeam(w, titleId, post.nat)
            w.nationalOffers.add(NationalOffer(team.id, titleId, w.day, w.day + 27))
            val t = Catalogue.get(titleId)
            w.inbox.add(Message(w.day, from(team), "${team.name} want you as head coach",
                "The federation offers you its ${t.name} national team, beside your job at ${org.name}: you name the squad, choose its style and play its matches, from the qualifiers in spring to the Nations Cup in November. " +
                    "It is the ${ordinal(post.rank + 1)} strongest nation of the game today. The offer stands until ${Dates.format(w.day + 27)}. Answer on the National team page (Menu)."))
        }
    }

    private fun review(w: World, job: NationalJob) {
        val team = w.teams[job.teamId]
        if (job.trust < LOW) {
            w.inbox.add(Message(w.day, from(team), "${team.name} look for a new head coach", "The federation thanks you for your work (${record(job)}) and goes another way: its trust in you is ${job.trust.roundToInt()} of 100."))
            end(w, "the federation looks for a new head coach")
        } else if (job.until <= w.season) {
            if (job.trust >= 40) {
                job.until = w.season + YEARS
                w.inbox.add(Message(w.day, from(team), "Contract extended", "${team.name} extend your contract until the end of ${job.until} (${record(job)})."))
            } else {
                w.inbox.add(Message(w.day, from(team), "Contract not extended", "Your contract with ${team.name} ends and is not extended (${record(job)})."))
                end(w, "the contract was not extended")
            }
        }
    }

    // --------------------------------------------------------------------------------- the squad

    /** The marks your wishes add to (or take from) the selectors' at the naming of your nation (null: another nation). */
    fun wishes(w: World, team: Team): NationalJob? = now(w)?.takeIf { it.teamId == team.id && (it.call.isNotEmpty() || it.leave.isNotEmpty()) }

    /** The staff's proposal is in: yours to change, nothing is announced yet. */
    fun proposed(w: World, r: Nations.Result) {
        val job = now(w) ?: return
        open(w, job, r.compId)
        val c = w.comps.getOrNull(r.compId) ?: return
        w.inbox.add(Message(w.day, from(r.team), "Name your squad for ${c.short}",
            "Your staff propose ${r.picked.joinToString(", ") { it.handle }}. Change the squad on the National team page until ${Dates.format(lastDay(c))}, or leave it as it is.\n" +
                "The federation asks you to ${goalText(c, job.runs.last().goal)}."))
    }

    /** The last day a squad can be changed: the day before its event registers the squads. */
    fun lastDay(c: Competition) = c.startDay - 4

    private fun open(w: World, job: NationalJob, compId: Int) {
        job.naming = compId
        val c = w.comps.getOrNull(compId) ?: return
        val team = w.teams[job.teamId]
        if (job.style.isNotEmpty()) team.style = job.style
        if (job.runs.none { it.compId == compId }) job.runs.add(NationalRun(compId, c.season, goal(w, c, team)))
    }

    /**
     * The place the federation asks for: what the nation's strength among the entrants gives, to be reached or bettered (the
     * final for one of the two strongest, the last four for the next two, then the last eight and so on).
     */
    fun goal(w: World, c: Competition, team: Team): Int {
        val field = w.teams.filter { it.titleId == c.titleId && it.nationalOf.isNotEmpty() && it.squadFor == c.id }.sortedByDescending { it.elo }
        val rank = field.indexOf(team).let { if (it < 0) field.size else it } + 1
        var g = if (rank == 1 && !Season.isEncQualifier(c)) 1 else 2
        while (g < rank) g *= 2
        return minOf(g, maxOf(2, field.size))
    }

    fun goalText(c: Competition, goal: Int): String = when (goal) {
        1 -> "win it"
        2 -> if (Season.isEncQualifier(c)) "reach the final, which is a place at the Nations Cup" else "reach the final"
        4 -> "reach the semi-finals"
        8 -> "reach the quarter-finals"
        else -> "finish in the top $goal"
    }

    /** Whether you can change the squad now (until it is registered), and its lineup (until the event is over). */
    fun canName(w: World, job: NationalJob) = job.naming >= 0 && w.teams[job.teamId].let { it.squadFor == job.naming && w.comps[job.naming].status == 0 }
    fun canField(w: World, job: NationalJob) = w.teams[job.teamId].let { it.squadFor >= 0 && it.roster.isNotEmpty() && w.comps.getOrNull(it.squadFor)?.done == false }

    /** A player you could call up: the selectors' mark, the position, and what stands against it (blank: nothing). */
    class Candidate(val player: Player, val score: Double, val main: Boolean, val hindrance: String)

    /**
     * Everybody who could play [role] for your nation, best first by the selectors' marks (reads the world only). While a squad
     * is being named, players who chose another of their nations for the event (or are in its squad) say so.
     */
    fun candidates(w: World, job: NationalJob, role: String, max: Int = 30): List<Candidate> {
        val team = w.teams[job.teamId]; val nat = team.nationalOf; val t = Catalogue.get(job.titleId)
        val rf = Nations.recentForm(w, job.titleId)
        val away = HashMap<Int, String>()
        for (o in w.teams) if (o.nationalOf.isNotEmpty() && o.id != team.id && o.titleId == job.titleId && o.squadFor >= 0 && w.comps.getOrNull(o.squadFor)?.done != true) for (id in o.roster) away[id] = o.name
        return w.players.filter { it.titleId == job.titleId && !it.retired && nat in it.nats() && (it.mainRole == role || it.roles.getOrNull(1) == role) }
            .map { p ->
                val why = when {
                    p.id in away -> "plays for ${away[p.id]}"
                    p.injuryUntil > w.day -> "out until ${Dates.short(p.injuryUntil)}"
                    Dates.ageAt(p.birth, w.day) < t.minAge -> "too young (${t.minAge} and older)"
                    else -> ""
                }
                Candidate(p, Nations.nationalScore(w, p, rf) - if (p.mainRole == role) 0.0 else 3.0, p.mainRole == role, why)
            }.sortedByDescending { it.score }.take(max)
    }

    /** [inId] joins the squad in the place of [outId] (their lineup place too when they start). False: not possible now. */
    fun swap(w: World, outId: Int, inId: Int): Boolean {
        val job = now(w) ?: return false
        val team = w.teams[job.teamId]
        val p = w.players.getOrNull(inId) ?: return false
        if (!canName(w, job) || outId !in team.roster || inId in team.roster || team.nationalOf !in p.nats() || p.titleId != job.titleId ||
            !Lineups.available(w, p, team) || inId in Nations.busy(w, job.titleId, team.id)) return false
        team.roster[team.roster.indexOf(outId)] = inId
        val slot = team.lineup.indexOf(outId)
        if (slot >= 0) team.lineup = team.lineup.toMutableList().also { it[slot] = inId }
        settled(team)
        return true
    }

    /** A player of the squad starts in the lineup's place [slot]; whoever had it takes theirs. */
    fun field(w: World, slot: Int, id: Int): Boolean {
        val job = now(w) ?: return false
        val team = w.teams[job.teamId]
        if (!canField(w, job) || id !in team.roster || slot !in team.lineup.indices) return false
        val line = team.lineup.toMutableList()
        val from = line.indexOf(id)
        if (from == slot) return false
        if (from >= 0) line[from] = line[slot]
        line[slot] = id
        team.lineup = line
        settled(team)
        return true
    }

    private fun settled(team: Team) { team.manualLineup = true; team.lineupSig = 0 }

    /** The staff's proposal again (by your wishes, see [NationalJob.call]). */
    fun reset(w: World): Boolean {
        val job = now(w)?.takeIf { canName(w, it) } ?: return false
        val team = w.teams[job.teamId]
        // (Naming a squad moves the team's rating towards the squad's: once an event.)
        val elo = team.elo
        Nations.select(w, team, job.naming, announce = false)
        team.elo = elo
        if (job.style.isNotEmpty()) team.style = job.style
        return true
    }

    fun style(w: World, style: String) {
        val job = now(w) ?: return
        job.style = style
        val team = w.teams[job.teamId]
        if (style.isNotEmpty()) team.style = style
    }

    /** A player to call up ([yes]) or to leave out at the next naming; a second tap takes the wish back. */
    fun wish(w: World, id: Int, yes: Boolean) {
        val job = now(w) ?: return
        val on = if (yes) job.call else job.leave
        val off = if (yes) job.leave else job.call
        off.remove(id)
        if (!on.remove(id)) on.add(id)
    }

    /** The squad as it stands is made public: news, call-ups, the social feed. */
    fun announce(w: World) {
        val job = now(w) ?: return
        val compId = job.naming
        job.naming = -1
        val team = w.teams[job.teamId]
        if (compId < 0 || team.squadFor != compId || team.roster.isEmpty()) return
        val t = Catalogue.get(job.titleId)
        // (A squad the federation had announced before you came: yours stands in its place.)
        w.squads.removeAll { it.teamId == team.id && it.compId == compId }
        val line = team.lineup.filter { it >= 0 }
        val picked = (line + team.roster.filter { it !in line }).map { w.players[it] }
        val roleOf = HashMap<Int, String>()
        team.lineup.forEachIndexed { i, id -> if (id >= 0) roleOf[id] = t.lineupRoles[i].id }
        for (p in picked) if (p.id !in roleOf) roleOf[p.id] = p.mainRole.takeIf { it in t.lineup } ?: p.roles.getOrNull(1)?.takeIf { it in t.lineup } ?: t.lineup.first()
        val prev = w.squads.lastOrNull { it.teamId == team.id }?.players?.toSet() ?: team.history.lastOrNull { it.compId >= 0 }?.roster?.toSet().orEmpty()
        val busy = Nations.busy(w, job.titleId, team.id)
        val rf = Nations.recentForm(w, job.titleId)
        val snubs = w.players.filter { it.titleId == job.titleId && !it.retired && it.teamId >= 0 && team.nationalOf in it.nats() && it.id !in team.roster && it.id !in busy && it.injuryUntil <= w.day && it.mainRole in t.lineup }
            .sortedByDescending { Nations.nationalScore(w, it, rf) }.take(2).map { it.id }
        Nations.record(w, Nations.Result(team, compId, picked, roleOf, picked.filter { it.mainRole != roleOf[it.id] }.map { it.id }.toSet(), line.size,
            team.staffIds.map { w.staff[it] }.map { it to assistant(it) }, picked.map { it.id }.filter { it !in prev }, prev.filter { it !in team.roster }, snubs))
    }

    private fun assistant(s: Staff) = if (s.role == "head-coach") "assists you as head coach" else Staffing.label(s).lowercase()

    /** An event with your nation is over: its place, the federation's verdict. */
    fun over(w: World, team: Team, c: Competition, place: Int, won: Int, lost: Int) {
        val job = now(w)?.takeIf { it.teamId == team.id } ?: return
        val run = job.runs.firstOrNull { it.compId == c.id } ?: return
        if (run.place > 0 || place <= 0) return
        run.place = place; run.won = won; run.lost = lost
        val met = place <= run.goal
        val before = job.trust
        job.trust = clamp(job.trust + if (met) 12.0 + (if (place == 1) 12.0 else 0.0) + (if (place * 2 <= run.goal) 6.0 else 0.0)
            else -(10.0 + 5.0 * ln(place.toDouble() / run.goal) / ln(2.0)), 0.0, 100.0)
        val next = when {
            Season.isEncQualifier(c) && place <= 2 -> " You are at the Nations Cup in November."
            Season.isEncQualifier(c) -> " The Nations Cup is played without you unless a place is left over for one of the strongest nations."
            else -> ""
        }
        w.inbox.add(Message(w.day, from(team), "${c.short}: ${ordinal(place)}",
            "${team.name} finish ${ordinal(place)} ($won–$lost in series). The federation had asked you to ${goalText(c, run.goal)}: ${if (met) "done" else "missed"}. Its trust in you is ${job.trust.roundToInt()} of 100 (${dev.uem.em.core.signedAs("%+.0f", job.trust - before)}).$next"))
        // (The wishes were for that event.)
        job.call.clear(); job.leave.clear()
    }
}
