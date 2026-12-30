package dev.uem.em.mgmt

import dev.uem.em.comp.Formats
import dev.uem.em.comp.Season
import dev.uem.em.comp.Stages
import dev.uem.em.core.Dates
import dev.uem.em.core.counted
import dev.uem.em.core.ordinal
import dev.uem.em.data.GameData
import dev.uem.em.model.AmScene
import dev.uem.em.model.CompTier
import dev.uem.em.model.Competition
import dev.uem.em.model.League
import dev.uem.em.model.StageType
import dev.uem.em.model.Team
import dev.uem.em.model.World
import dev.uem.em.titles.Catalogue

/**
 * The way from an amateur club to a professional league (idea NF126, approved 25 Dec 2026): what the takeover dialog says in one sentence,
 * kept up to date for the whole career. What is behind the club this season, what comes next and the finish it takes, and where it
 * leads as the leagues stand today; and apart from it the country's scene, which can turn professional as a whole. Nothing is kept:
 * it is read from the calendar and the leagues every time, so it follows every reform. The rules are [Circuits.seasonEndParts]'s
 * and [Amateur.reform]'s.
 */
object RoadToPro {
    enum class State { DONE, NOW, NEXT, MISSED }

    /**
     * A stop on the way. [need]: the finish it takes; [stands]: how it went, or how it stands; [day]: when it begins; [comp]: its page (-1: none yet);
     * [left]: the club's matches still to play in it as drawn (-1: not drawn yet); [must]: without it nobody goes up.
     */
    class Step(val name: String, val need: String, val stands: String, val state: State, val day: Int, val comp: Int = -1, val left: Int = -1, val must: Boolean = true)
    class Points(val team: Int, val points: Int)

    /**
     * The country's scene as a whole: its score and the [bar] it needs two seasons in a row ([above]: seasons in a row so far). [own]: the professional
     * league the country has already (it gets no other); [first]: the first season another league of the game may turn professional; [rank]: the
     * club's place among those that would be taken along (the best [TAKEN], a club of yours always).
     */
    class National(val name: String, val score: Double, val bar: Double, val above: Int, val own: League?, val clubs: Int, val first: Int, val rank: Int) {
        val possible: Boolean get() = own == null && clubs >= 6
    }

    class Road(val scene: Int, val club: Int, val team: Team?, val season: Int,
               /** The top league over the club's region; null: no league of the game covers the country. */
               val upper: League?,
               /** The league the way leads to; null with [series]: the champion plays the last club of [upper] ([rival], when it is known) for its place; null without: the way is closed. */
               val to: League?, val series: Boolean, val rival: Team?,
               val steps: List<Step>, val points: List<Points>, val national: National) {
        val next: Step? get() = if (gone) null else steps.firstOrNull { it.state == State.NOW } ?: steps.firstOrNull { it.state == State.NEXT }
        /** Nothing leads up any more this season. */
        val gone: Boolean get() = steps.any { it.must && it.state == State.MISSED }
        val closed: Boolean get() = to == null && !series
    }
    const val TAKEN = 8
    private const val GAP = 3

    /** The way up of a club of an amateur scene, or null (the scene is professional, the club folded). */
    fun read(w: World, si: Int, ci: Int): Road? {
        val s = w.amScenes.getOrNull(si) ?: return null
        val club = s.clubs.getOrNull(ci) ?: return null
        if (s.status != AmScene.AMATEUR || club.folded != 0) return null
        val team = w.teams.getOrNull(club.teamId)?.takeIf { it.active }
        // (From 22 November the season is over: the way is the next season's.)
        val year = if (Season.over(w)) w.season + 1 else w.season
        val upper = upper(w, s, team)
        val to = if (upper == null) Circuits.nearest(w, s.titleId, s.country) else Circuits.above(w, upper, team ?: w.teams.getOrNull(club.past))
        val series = upper != null && to == null && Formats.proRel(w, upper) != false
        val last = if (series) w.comps.lastOrNull { it.season == w.season && it.leagueId == upper!!.id && it.tier == CompTier.LEAGUE && it.status > 0 } else null
        val rival = last?.let { c -> (if (c.done) c.placements.lastOrNull() else c.stages.firstOrNull { it.standings.isNotEmpty() }?.let { Stages.sortStandings(w, it.standings).lastOrNull()?.teamId }) }?.let { w.teams.getOrNull(it) }
        val steps = if (upper == null) worldSteps(w, s, si, ci, team, year, to) else circuitSteps(w, s, team, year, upper, to, series)
        val points = if (upper == null) emptyList() else Circuits.amateurPoints(w, year, s.titleId).let { pts ->
            Circuits.teamsOf(w, s.titleId, upper, Circuits.AMATEUR).filter { (pts[it.id] ?: 0.0) > 0 || it.id == team?.id }.sortedWith(compareByDescending<Team> { pts[it.id] ?: 0.0 }.thenByDescending { it.elo }).map { Points(it.id, (pts[it.id] ?: 0.0).toInt()) }
        }
        return Road(si, ci, team, year, upper, to, series, rival, steps, points, national(w, s, ci))
    }

    /** The way up of a full amateur team. */
    fun read(w: World, team: Team): Road? = Amateur.clubOf(w, team)?.let { (si, ci) -> read(w, si, ci) }

    private fun upper(w: World, s: AmScene, team: Team?): League? = Circuits.ownerLeague(w, s.titleId, team?.region ?: GameData.regionOf(s.country), s.country)

    /** The way up in one sentence, for somebody who has not chosen the club yet. */
    fun sentence(w: World, si: Int): String {
        val s = w.amScenes[si]
        val upper = upper(w, s, null)
        if (upper == null) {
            val to = Circuits.nearest(w, s.titleId, s.country)
            return "win your country's league, reach your continent's final and win the World Amateur Finals" + (to?.let { ": its champion joins ${it.name}" } ?: "") + ". A scene that grows can also turn professional."
        }
        val to = Circuits.above(w, upper)
        return if (to != null) "win the ${short(upper)} Amateur Championship in November: its champion joins ${to.name}, below ${upper.name}."
            else if (Formats.proRel(w, upper) != false) "win the ${short(upper)} Amateur Championship in November: its champion plays the last club of ${upper.name} for its place."
            else "${upper.name} has no league below it and takes nobody up at the moment. A scene that grows can turn professional."
    }

    private fun short(l: League) = l.short.removePrefix("VCT ").trim()

    // ------------------------------------------------------------------ the region's circuit

    private val CUPS = listOf(Triple(2, 16, "Winter"), Triple(4, 27, "Spring"), Triple(8, 18, "Summer"), Triple(10, 19, "Autumn"))

    private fun circuitSteps(w: World, s: AmScene, team: Team?, year: Int, upper: League, to: League?, series: Boolean): List<Step> {
        val key = "${s.titleId}:L${upper.id}:"
        val events = w.comps.filter { it.season == year && it.titleId == s.titleId && it.defKey.startsWith(key) }.associateBy { it.defKey.removePrefix(key) }
        val base = short(upper)
        val pts = Circuits.amateurPoints(w, year, s.titleId)
        val out = ArrayList<Step>()
        for ((i, cup) in CUPS.withIndex()) {
            val (m, d, label) = cup
            val c = events["cup${i + 1}"]
            val day = c?.startDay ?: Dates.day(year, m, d)
            // (A cup from before the career, or before the league was founded, was not played.)
            if (c == null && day <= w.day) continue
            out.add(event(w, team, c, "$base $label Community Cup $year", "Points for the draw of the championship", day, 0, false) { place -> listOf(100, 70, 45, 45, 20, 20, 20, 20).getOrElse(place - 1) { 5 }.let { "${ordinal(place)}, ${counted(it, "point")}" } })
        }
        val c = events["amchamp"]
        val mine = team?.let { pts[it.id] }?.toInt() ?: 0
        out.add(event(w, team, c, "$base Amateur Championship $year", "Win it", c?.startDay ?: Dates.day(year, 11, 3), 1, true) { ordinal(it) }
            .let { if (it.state == State.NEXT && mine > 0) Step(it.name, it.need, "${counted(mine, "point")} so far", it.state, it.day, it.comp, it.left, it.must) else it })
        if (series) out.add(event(w, team, events["promo"], "${upper.short} Promotion Series $year", "Beat the last club of ${upper.name}", events["promo"]?.startDay ?: Dates.day(year, 11, 16), 1, true) { if (it == 1) "won" else "lost" })
        return out
    }

    /** A real event on the way: [goal]: the last place that is good enough (0: every place is). */
    private fun event(w: World, team: Team?, c: Competition?, name: String, need: String, day: Int, goal: Int, must: Boolean, text: (Int) -> String): Step {
        if (c == null || c.status == 0) return Step(c?.name ?: name, need, "", State.NEXT, day, c?.id ?: -1, must = must)
        val id = team?.id ?: -1
        if (id !in c.teamIds) return Step(c.name, need, "not in it", State.MISSED, c.startDay, c.id, 0, must)
        if (c.done) { val place = c.placements.indexOf(id) + 1; return Step(c.name, need, if (place > 0) text(place) else "", if (goal == 0 || place in 1..goal) State.DONE else State.MISSED, c.startDay, c.id, 0, must) }
        val open = c.stages.flatMap { it.fixtureIds }.count { w.fixtures[it].let { f -> !f.done && (f.a == id || f.b == id) } }
        val alive = alive(c, id)
        return Step(c.name, need, if (!alive) "knocked out" else c.stages.lastOrNull { it.status > 0 && id in it.teamIds }?.name.orEmpty(), if (alive) State.NOW else if (goal == 0) State.DONE else State.MISSED, c.startDay, c.id, open, must)
    }

    /** Whether a team that plays in an event can still win it, as far as the bracket says (a table that is not finished leaves everybody in). */
    fun alive(c: Competition, id: Int): Boolean {
        if (c.done) return c.placements.firstOrNull() == id
        val st = c.stages.lastOrNull { it.status > 0 } ?: return true
        if (id !in st.teamIds) return false
        if (st.type == StageType.SINGLE_ELIM || st.type == StageType.DOUBLE_ELIM) return st.bracket.none { it.elimPlace > 0 && it.winner >= 0 && it.winner != id && (it.teamA == id || it.teamB == id) }
        // (A finished table: who goes on is known before the next stage begins.)
        val n = if (st.advance <= 0) return true else st.advance * maxOf(1, st.standings.map { it.group }.distinct().size)
        return st.status < 2 || st.placements.indexOf(id) in 0 until n
    }

    // ------------------------------------------------------------------ a country without a league

    private fun worldSteps(w: World, s: AmScene, si: Int, ci: Int, team: Team?, year: Int, to: League?): List<Step> {
        val out = ArrayList<Step>()
        val club = s.clubs[ci]
        val live = Amateur.live(w, s)?.takeIf { it.season == year && club.div == s.liveDiv }
        val (from, end) = Amateur.leagueDays(year)
        val names = Amateur.leagueName(s) + if (Amateur.divisions(s) > 1) " (Division ${club.div + 1})" else ""
        val need = if (club.div == 0) "Win the league" else "Finish in the top ${Amateur.MOVES} to go up: only the winner of Division 1 goes on"
        val row = club.seasons.lastOrNull { it.season == year }
        val state: State; var stands = ""; var left = -1
        val table = Amateur.standings(w, s).filter { s.clubs[it].div == club.div }; val place = table.indexOf(ci) + 1
        if (row != null) { stands = ordinal(row.place); state = if (club.div == 0 && row.place == 1) State.DONE else State.MISSED; left = 0 }
        else if (year == w.season && w.day >= from && s.round > 0) {
            val rounds = Amateur.rounds(table.size)
            state = State.NOW; stands = "${ordinal(place)} of ${table.size}"
            left = live?.stages?.flatMap { it.fixtureIds }?.count { w.fixtures[it].let { f -> !f.done && (f.a == team?.id || f.b == team?.id) } } ?: (rounds - s.round).coerceAtLeast(0)
        } else state = if (year == w.season && w.day > end) State.MISSED else State.NEXT
        out.add(Step(names, need, stands, state, from, live?.id ?: -1, left))
        // (From a lower division nobody reaches this season's finals.)
        val on = club.div == 0 && state != State.MISSED
        val cont = GameData.continentOf(s.country)
        val t = Catalogue.get(s.titleId)
        val c = Amateur.finals(w, s.titleId, year, cont)
        val raw = w.amFinals["${s.titleId}|$year|$cont"]
        val me = "$si.$ci"
        val name = "${t.short} $cont Amateur Finals $year"; val reach = "Reach the final"
        val continental = when {
            !on -> Step(name, reach, "", State.MISSED, Amateur.finalsDay(year))
            raw != null -> { val won = raw.split(';').take(2).map { it.substringAfter(':') }.indexOf(me); Step(name, reach, if (won == 0) "won" else if (won == 1) "runner-up" else "knocked out", if (won >= 0) State.DONE else State.MISSED, Amateur.finalsDay(year), c?.id ?: -1, 0) }
            else -> event(w, team, c, name, reach, Amateur.finalsDay(year), 2, true) { ordinal(it) }
        }
        out.add(continental)
        val world = w.comps.lastOrNull { it.season == year && it.defKey == "${s.titleId}:amworld" }
        val win = "Win it"; val wname = "${t.short} World Amateur Finals $year"
        out.add(if (continental.state == State.MISSED) Step(wname, win, "", State.MISSED, Amateur.worldDay(year), world?.id ?: -1) else event(w, team, world, wname, win, Amateur.worldDay(year), 1, true) { ordinal(it) })
        return if (to == null) out.map { Step(it.name, it.need, it.stands, it.state, it.day, it.comp, it.left, false) } else out
    }

    // ------------------------------------------------------------------ the scene as a whole

    private fun national(w: World, s: AmScene, ci: Int): National {
        val pro = Formats.of(w, s.titleId).log.filter { it.kind == "pro" }.maxOfOrNull { it.season + 1 }
        return National(Amateur.leagueName(s), Amateur.score(w, s), Amateur.proScore(w, s.titleId), s.streak, Amateur.ownLeague(w, s), Amateur.active(s).size,
            if (pro == null) 0 else pro + GAP, Amateur.standingsAllTime(s).indexOf(ci) + 1)
    }
}
