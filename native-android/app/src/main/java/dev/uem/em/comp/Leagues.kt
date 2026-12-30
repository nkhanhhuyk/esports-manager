package dev.uem.em.comp

import dev.uem.em.core.Rng
import dev.uem.em.core.whose
import dev.uem.em.data.GameData
import dev.uem.em.model.League
import dev.uem.em.model.News
import dev.uem.em.model.PendingChange
import dev.uem.em.model.Team
import dev.uem.em.model.TitleFormat
import dev.uem.em.model.World
import dev.uem.em.titles.TitleDef

/**
 * League reforms (rare, with a major patch, carried out before the season they are announced for):
 * an expansion (two more clubs, from below the league), a merger of two small leagues into one, and a
 * split of a large multi-region league into two by the clubs' home regions. Organisations and teams stay
 * the same (they change league membership, never get copied); old leagues end with their history and
 * point to their successors; seeds move with the clubs (a merged league keeps both leagues' seeds up to
 * its cap, split seeds are shared out). Academy leagues follow (Academies.ensureLeagues).
 */
object Leagues {
    private fun clubs(w: World, l: League) = l.teamIds.map { w.teams[it] }.filter { it.active && it.parentId < 0 }

    /** Clubs that could join a league: the best of its independent lower leagues, then unaffiliated clubs of its region. */
    fun candidates(w: World, l: League, n: Int): List<Team> {
        val below = Formats.independentLowers(w, l).flatMap { clubs(w, it) }.sortedByDescending { it.elo }
        val free = w.teams.filter { it.titleId == l.titleId && it.active && it.parentId < 0 && it.leagueId < 0 && it.nationalOf.isEmpty() && it.kind.isEmpty() &&
            it.roster.size >= dev.uem.em.titles.Catalogue.get(it.titleId).teamSize && Ecosystem.inRegion(w, it, l) }.sortedByDescending { it.elo }
        return (below + free).distinct().take(n)
    }

    /** Names of former second teams (academies, youth and development sides): they do not return as top-flight clubs. */
    private val SECOND = Regex("(?i)\\b(academy|youth|junior|juniors|prodigies|rising|blue|white|next|young|progressive|challengers|ii|2|b)\\b")

    /** Teams of the history database (or clubs that folded) that could return in an expansion: no players, no league. */
    fun dormant(w: World, l: League): List<Team> {
        val active = w.teams.filter { it.titleId == l.titleId && it.active && it.nationalOf.isEmpty() }
        val names = active.map { it.name.lowercase() }.filter { it.length >= 3 }.toSet()
        val live = names + active.map { w.orgs[it.orgId].name.lowercase() }.filter { it.length >= 3 }
        // A team of the past is a team of its own, also beside another squad of its organisation ([dev.uem.em.gen.Brands]: SK Telecom T1 K and S).
        fun own(t: Team) = dev.uem.em.gen.PastTeams.find(t) != null
        // The same club under another spelling plays already ("KaBuM!" is "KaBuM! Esports").
        val liveKeys = active.mapTo(HashSet()) { dev.uem.em.gen.WorldGen.orgKey(it.name) }
        return w.teams.filter {
            it.titleId == l.titleId && !it.active && it.leagueId < 0 && it.nationalOf.isEmpty() && it.kind.isEmpty() && it.parentId < 0 && it.squadFor < 0 &&
                it.roster.isEmpty() && !w.isUserTeam(it.id) && Ecosystem.inRegion(w, it, l) && !SECOND.containsMatchIn(baseName(it.name)) &&
                !it.name.contains("(archived)", true) && baseName(it.name).lowercase().let { b -> (if (own(it)) names else live).let { taken -> b !in taken && taken.none { n -> b.startsWith("$n ") } } } &&
                dev.uem.em.gen.WorldGen.orgKey(baseName(it.name)) !in liveKeys &&
                (own(it) || w.orgs[it.orgId].teams.none { o -> o != it.id && w.teams[o].titleId == l.titleId && w.teams[o].active })
        }.map { it to it.trophies.size * 5 + it.history.size * 2 + (if (it.real) 3 else 0) + (dev.uem.em.gen.PastTeams.find(it)?.fame ?: 0) / 20.0 }
            .sortedWith(compareByDescending<Pair<Team, Double>> { it.second }.thenBy { it.first.id }).map { it.first }.distinctBy { baseName(it.name).lowercase() }
    }

    /** A team name without a wiki-style disambiguation ("Griffin (Korean Team)" → "Griffin"). */
    fun baseName(name: String) = name.replace(Regex("\\s*\\([^)]*\\)"), "").trim().ifEmpty { name }

    /** Organisations of the league's region with a professional team in another game and none in this one. */
    fun newDivisionOrgs(w: World, l: League): List<dev.uem.em.model.Org> {
        val regs = GameData.expand(l.region) + l.region
        return w.orgs.filter { o ->
            (o.region in regs || GameData.lies(o.country, regs)) && o.balance > 0 && o.teams.none { w.isUserTeam(it) } &&
                o.teams.any { val t = w.teams[it]; t.active && t.nationalOf.isEmpty() && t.kind.isEmpty() && t.parentId < 0 && t.leagueId >= 0 } &&
                o.teams.none { w.teams[it].titleId == l.titleId }
        }.sortedWith(compareByDescending<dev.uem.em.model.Org> { it.rep }.thenBy { it.id })
    }

    /** The least an organisation has to pay for a new place in the league. */
    fun entryFee(l: League): Double = dev.uem.em.titles.Catalogue.get(l.titleId).let { it.baseSalary * it.teamSize * .35 }

    /** What the organisations that would like a new place in the league offer for it (yours: [dev.uem.em.mgmt.ExpansionDraft.offer]). */
    fun bids(w: World, l: League): Map<dev.uem.em.model.Org, Double> = entryFee(l).let { least ->
        newDivisionOrgs(w, l).filter { it.ownerOrg < 0 && it.closedSeason == 0 }.associateWith { dev.uem.em.mgmt.Divisions.price(w, it, l.titleId, least) }.filterValues { it >= least }
    }

    private fun macroOf(region: String) = if ('-' in region) region.substringBefore('-') else GameData.regions[region]?.macro ?: region

    /** A club's home sub-region within a league's region list (by its organisation's region or country). */
    private fun home(w: World, t: Team, subs: List<String>): String? {
        val org = w.orgs[t.orgId]
        return subs.firstOrNull { s -> org.region == s || org.region in GameData.expand(s) || GameData.lies(org.country, GameData.expand(s) + s) || t.region == s }
    }

    /** A split of a league by home regions into two parts of at least six clubs each, or null. */
    private fun splitPlan(w: World, l: League): Pair<List<String>, List<String>>? {
        if ('-' !in l.region) return null
        val subs = l.region.substringAfter('-').split('.').filter { it.isNotBlank() }
        if (subs.size < 2) return null
        val cs = clubs(w, l)
        val count = subs.associateWith { s -> cs.count { home(w, it, subs) == s } }
        // Greedy: the largest sub-regions alternately, then the rest to the smaller side.
        val a = ArrayList<String>(); val b = ArrayList<String>(); var na = 0; var nb = 0
        for (s in subs.sortedByDescending { count[it] ?: 0 }) if (na <= nb) { a.add(s); na += count[s] ?: 0 } else { b.add(s); nb += count[s] ?: 0 }
        val unknown = cs.count { home(w, it, subs) == null }
        if (minOf(na, nb) + (if (na < nb) unknown else 0) < 6 || maxOf(na, nb) < 6) return null
        return a to b
    }

    /** A proposal for [kind] ("expandleague", "merge", "split"): its text, reasons and leagues; the reform is stored as pending. */
    fun propose(w: World, t: TitleDef, tf: TitleFormat, tier1: List<League>, kind: String, rng: Rng, effective: Int): Triple<String, String, List<Int>>? {
        when (kind) {
            "expandleague" -> {
                val l = tier1.filter { clubs(w, it).size in 6..11 && candidates(w, it, 2).size + dormant(w, it).size + newDivisionOrgs(w, it).size >= 2 }.let { if (it.isEmpty()) return null else rng.pick(it) }
                tf.pending.add(PendingChange("expandleague", effective, w.day, "${l.short} expands to ${clubs(w, l).size + 2} teams", state = "l=${l.id}"))
                dev.uem.em.mgmt.ExpansionDraft.announce(w, l, effective)
                return Triple("${l.short} expands from ${clubs(w, l).size} to ${clubs(w, l).size + 2} teams from $effective",
                    "The region has grown: two more clubs get a top-flight place when the season starts — a club from below, a team returning from the history books, or an organisation starting a team in this game. New and returning teams start without players: on 1 January $effective they pick from the other clubs in an expansion draft and sign the rest on the market. Its Worlds places stay as they are.", listOf(l.id))
            }
            "merge" -> {
                if (tier1.size < 3) return null
                val small = tier1.filter { clubs(w, it).size in 4..8 }.sortedBy { Season.leagueStrength(it) }
                val pair = small.flatMap { a -> small.filter { it.id != a.id && macroOf(it.region) == macroOf(a.region) }.map { a to it } }.firstOrNull()
                    ?: small.take(2).takeIf { it.size == 2 }?.let { it[0] to it[1] } ?: return null
                val (a, b) = pair
                if (clubs(w, a).size + clubs(w, b).size > 16) return null
                tf.pending.add(PendingChange("merge", effective, w.day, "${a.short} and ${b.short} merge into one league", state = "a=${a.id};b=${b.id}"))
                return Triple("${a.short} and ${b.short} merge into one league from $effective (${clubs(w, a).size + clubs(w, b).size} teams)",
                    "Neither scene can sustain a full league on its own; together they make one stronger competition. Both leagues' histories are kept; the merged league carries their Worlds seeds (up to its cap).", listOf(a.id, b.id))
            }
            // A lower league whose best clubs match the bottom of its top league becomes a top league of its own.
            "recognize" -> {
                // A new region only: a lower league of the same region as a top league is a second division, not a new scene.
                val cand = tier1.flatMap { up -> Formats.independentLowers(w, up).map { up to it } }.filter { (up, low) ->
                    if (tier1.any { it.region == low.region } || low.region == up.region) return@filter false
                    val lc = clubs(w, low); val uc = clubs(w, up)
                    lc.size >= 6 && uc.size >= 4 && lc.sortedByDescending { it.elo }.take(4).map { it.elo }.average() >= uc.sortedBy { it.elo }.take(4).map { it.elo }.average()
                }
                val (up, low) = if (cand.isEmpty()) return null else rng.pick(cand)
                tf.pending.add(PendingChange("recognize", effective, w.day, "${low.short} becomes a top league", state = "l=${low.id};u=${up.id}"))
                return Triple("${low.short} becomes a top league of its own from $effective, with its own Worlds place (it leaves ${whose(up.short)} promotion)",
                    "Its best clubs now match the bottom of ${up.short}: the scene has the teams, audience and results for its own representation.", listOf(low.id, up.id))
            }
            // A small top league with weak results becomes an associate (lower) league of a larger one; its places go to the strongest leagues.
            "associate" -> {
                if (tier1.size < 3) return null
                val order = tf.rank
                val weak = tier1.filter { clubs(w, it).size <= 8 }.maxByOrNull { l -> order.indexOf(l.id).let { if (it < 0) 99 else it } * 100 - Season.leagueStrength(l) } ?: return null
                if (order.isNotEmpty() && order.lastOrNull() != weak.id) return null
                // Only into a league of the same macro-region (a European scene never joins an Asian pyramid).
                val host = tier1.filter { it.id != weak.id && macroOf(it.region) == macroOf(weak.region) }.maxByOrNull { Season.leagueStrength(it) } ?: return null
                tf.pending.add(PendingChange("associate", effective, w.day, "${weak.short} becomes an associate league of ${host.short}", state = "l=${weak.id};h=${host.id}"))
                return Triple("${weak.short} becomes an associate league of ${host.short} from $effective: its clubs reach the top flight through ${whose(host.short)} promotion, and its Worlds places go to the strongest leagues",
                    "Results and audience no longer carry a separate top league; the scene keeps its league as a qualifier and its clubs keep their history.", listOf(weak.id, host.id))
            }
            "split" -> {
                val l = tier1.filter { clubs(w, it).size >= 14 && splitPlan(w, it) != null }.let { if (it.isEmpty()) return null else rng.pick(it) }
                val (sa, sb) = splitPlan(w, l)!!
                tf.pending.add(PendingChange("split", effective, w.day, "${l.short} splits into two leagues", state = "l=${l.id};a=${sa.joinToString(".")};b=${sb.joinToString(".")}"))
                return Triple("${l.short} splits into two leagues from $effective: ${sa.joinToString("/") { GameData.regionShort(it) }} and ${sb.joinToString("/") { GameData.regionShort(it) }}",
                    "A large multi-region circuit becomes two regional leagues; every club plays where its home region is. The league's history is kept and its Worlds seeds are shared out.", listOf(l.id))
            }
        }
        return null
    }

    /** The league's entry backing for a new or returning team: enough to sign a starting roster. */
    private fun expansionBacking(w: World, team: Team, t: TitleDef) {
        val org = w.orgs[team.orgId]
        dev.uem.em.mgmt.Economy.ledger(w, org, "expansion", t.baseSalary * t.teamSize * 2.5, "League expansion backing: ${team.name}")
    }

    /** A former team returns for a league's expansion: on the page it always had, without players (see [dev.uem.em.mgmt.ExpansionDraft]). */
    internal fun revive(w: World, team: Team, l: League, season: Int, elo: Double) {
        val last = team.history.lastOrNull()?.season
        // A real team of the past usually plays its country's amateur league until then (it leaves it, see Amateur.enroll).
        val amateur = dev.uem.em.mgmt.Amateur.placeOf(w, team)?.let { (si, _) -> dev.uem.em.mgmt.Amateur.name(w, w.amScenes[si]) }
        team.active = true
        team.name = baseName(team.name)
        team.roster.clear(); team.lineup = ArrayList()
        team.elo = elo
        team.dataNote = "Returned for ${whose(l.short)} $season expansion" + (if (last != null) " (last season played: $last)" else if (amateur != null) " (from the $amateur)" else " (a team from the history books)") + "; it built its roster in the expansion draft and on the market"
        Season.moveTeam(w, team, l)
        expansionBacking(w, team, dev.uem.em.titles.Catalogue.get(l.titleId))
        w.news.add(News(w.day, "${team.name} return in ${l.short}", "${team.name} are back: ${l.short} expands for $season and the ${if (team.real) "historic" else "former"} club takes one of the new places" +
            (if (amateur != null) ", up from the $amateur" else "") + ". Its ${if (amateur != null) "amateur" else "old"} players are not part of it — the roster comes from the expansion draft and the market.", listOf(team.id)))
    }

    private fun param(p: PendingChange, k: String) = p.state.split(';').firstOrNull { it.startsWith("$k=") }?.substringAfter('=')

    private fun live(l: League?) = l != null && l.tier == 1 && l.until == 0

    /** How likely a game takes a league's growth up in a year in which one could grow (a draft every five or six seasons a game). */
    private const val GROWS = 0.3

    /**
     * 22 November: a top league that is not full and has its audience takes in two more clubs from the next season on. At most every three seasons a game,
     * and not while leagues join or part.
     */
    fun grow(w: World, id: String) {
        if (!Formats.applies(id)) return
        val tf = Formats.of(w, id)
        if (tf.pending.any { it.status == "announced" && it.kind in Formats.LEAGUE_KINDS } || tf.log.any { it.kind == "expandleague" && w.season - it.season < 3 }) return
        val rng = dev.uem.em.core.Rng.derive(w.seed, "league growth", w.season, id)
        if (!rng.chance(GROWS)) return
        val top = Formats.tier1(w, id).filter { live(it) }
        val seen = top.associateWith { Unions.following(w, it) }
        val mean = seen.values.average()
        val (text, why, leagues) = propose(w, dev.uem.em.titles.Catalogue.get(id), tf, top.filter { seen.getValue(it) >= mean * .8 }, "expandleague", rng, w.season + 1) ?: return
        val change = dev.uem.em.model.FormatChange(w.season, w.day, "expandleague", "", text, why, leagues, leagues, "$id-${w.season}-${tf.log.count { it.season == w.season } + 1}", w.season + 1, "announced")
        tf.log.add(change)
        tf.pending.last { it.kind == "expandleague" }.ids = listOf(change.id)
        w.news.add(News(w.day, text, why, clubs(w, w.leagues[leagues.first()]).map { it.id }.take(8)))
    }

    /** Carry out a pending league reform before [season]'s calendar; false when it can no longer be done. */
    fun apply(w: World, tf: TitleFormat, p: PendingChange, season: Int): Boolean {
        if (p.kind in Unions.KINDS) return Unions.apply(w, tf, p, season)
        val done = change(w, tf, p, season)
        if (!done && p.kind == "expandleague") param(p, "l")?.toIntOrNull()?.let { dev.uem.em.mgmt.ExpansionDraft.off(w, it, season) }
        return done
    }

    private fun change(w: World, tf: TitleFormat, p: PendingChange, season: Int): Boolean {
        val t = dev.uem.em.titles.Catalogue.get(tf.titleId)
        // Seeds written out first, so the other leagues keep theirs when the number of leagues changes.
        val t1 = Formats.tier1(w, tf.titleId)
        for (key in Formats.KEYS) { val s = Formats.seeds(w, tf.titleId, key, t1); t1.forEachIndexed { i, l -> tf.seeds.putIfAbsent("$key:${l.id}", s[i]) } }
        when (p.kind) {
            "expandleague" -> {
                val l = w.leagues.getOrNull(param(p, "l")?.toIntOrNull() ?: -1)?.takeIf { live(it) } ?: return false
                // Each new place goes to a club from below, a team revived from the history database, or an existing
                // organisation's new division in this game (chosen now; new and revived teams start without players).
                val rng = dev.uem.em.core.Rng.derive(w.seed, "expansion", season, l.id)
                val below = candidates(w, l, 4).toMutableList()
                val dorm = dormant(w, l).take(6).toMutableList()
                val bids = bids(w, l)
                val orgs = bids.keys.sortedByDescending { bids.getValue(it) }.toMutableList()
                val picks = ArrayList<Pair<String, Any>>()
                // Your organisation's bid (ExpansionDraft.bid): one of the two places then goes to whoever offers most.
                val yours = dev.uem.em.mgmt.ExpansionDraft.settle(w, l, season, bids)
                if (yours != null) picks.add("division" to (yours.first.also { orgs.remove(it) }))
                repeat(2 - picks.size) {
                    // A brand-new club now and then, and whenever nothing else is left (it starts without players too).
                    val opts = buildList { if (dorm.isNotEmpty()) add("revive" to 0.32); if (orgs.isNotEmpty()) add("division" to 0.3); if (below.isNotEmpty()) add("below" to 0.28); add("founded" to if (isEmpty()) 1.0 else 0.1) }
                    when (rng.weighted(opts) { it.second }.first) {
                        "revive" -> rng.pick(dorm).let { dorm.remove(it); picks.add("revive" to it) }
                        "division" -> picks.add("division" to orgs.removeAt(0))
                        "founded" -> picks.add("founded" to Unit)
                        else -> below.removeAt(0).let { picks.add("below" to it) }
                    }
                }
                if (picks.size < 2) return false
                val bottom = clubs(w, l).map { it.elo }.sorted().take(3).ifEmpty { listOf(1450.0) }.average()
                // The new clubs, which pick from the others before the season (ExpansionDraft).
                val fresh = ArrayList<Team>()
                val sources = picks.mapNotNull { (k, v) -> if (k == "below") w.leagues.getOrNull((v as Team).leagueId) else null }.distinct().associate { it.id to it.teamIds.size }
                for ((kind, v) in picks) {
                    when (kind) {
                        "below" -> {
                            val team = v as Team
                            val from = w.leagues.getOrNull(team.leagueId)
                            Season.moveTeam(w, team, l); fresh.add(team)
                            w.news.add(News(w.day, "${team.name} join ${l.short}", "${l.short} expands for $season: ${team.name}${from?.let { " (from ${it.short})" } ?: ""} take one of the two new places.", listOf(team.id)))
                        }
                        "revive" -> (v as Team).let { revive(w, it, l, season, bottom - 40); fresh.add(it) }
                        "founded" -> {
                            val used = w.orgs.mapTo(HashSet()) { it.name.lowercase() }
                            val (oname, oshort) = GameData.makeOrgName(rng, used, w.orgs.mapTo(HashSet()) { GameData.clubWord(it.name) })
                            val country = GameData.pickCountry(rng, l.region)
                            val org = dev.uem.em.model.Org(w.orgs.size, oname, oshort, country, GameData.countries[country]?.region ?: l.region, rep = 25.0)
                            org.balance = 1_500_000.0 * GameData.economy(org.region)
                            w.orgs.add(org)
                            val team = Team(w.teams.size, org.id, l.titleId, oname, oshort, l.region, style = rng.pick(t.styles), elo = bottom - 50,
                                dataNote = "New club founded for ${whose(l.short)} $season expansion; it built its roster in the expansion draft and on the market", foundedDay = w.day)
                            w.teams.add(team); org.teams.add(team.id)
                            Season.moveTeam(w, team, l); fresh.add(team)
                            expansionBacking(w, team, t)
                            w.news.add(News(w.day, "${team.name} founded", "A new club, ${team.name}, takes one of the new places in ${l.short} for $season. It starts from nothing: its players come from the expansion draft and the market.", listOf(team.id)))
                        }
                        else -> {
                            val org = v as dev.uem.em.model.Org
                            val fee = if (yours?.first === org) yours.second else bids.getValue(org)
                            dev.uem.em.mgmt.Economy.ledger(w,org,"expansion",-fee,"Winning league entry bid")
                            val name = if (w.teams.any { it.titleId == l.titleId && it.name.equals(org.name, true) }) "${org.name} ${t.short}" else org.name
                            val team = Team(w.teams.size, org.id, l.titleId, name, org.short, l.region, style = rng.pick(t.styles), elo = bottom - 40,
                                dataNote = "New ${t.short} division of ${org.name}, founded for ${whose(l.short)} $season expansion; it built its roster in the expansion draft and on the market", foundedDay = w.day)
                            w.teams.add(team); org.teams.add(team.id)
                            Season.moveTeam(w, team, l); fresh.add(team)
                            expansionBacking(w, team, t)
                            w.news.add(News(w.day, "${org.name} enter ${t.short}", "${org.name} win a new place in ${l.short} for $season with a bid of ${dev.uem.em.core.formatMoney(fee)}. The team starts from nothing: its players come from the expansion draft and the market.", listOf(team.id)))
                        }
                    }
                }
                // The leagues the clubs from below leave keep their number of clubs: the best amateur clubs of their region move up.
                if (sources.isNotEmpty()) dev.uem.em.mgmt.Circuits.rebalance(w, sources)
                dev.uem.em.mgmt.ExpansionDraft.hold(w, l, fresh, season)
            }
            "merge" -> {
                val a = w.leagues.getOrNull(param(p, "a")?.toIntOrNull() ?: -1)?.takeIf { live(it) } ?: return false
                val b = w.leagues.getOrNull(param(p, "b")?.toIntOrNull() ?: -1)?.takeIf { live(it) } ?: return false
                val subs = (GameData.expand(a.region).ifEmpty { listOf(a.region) } + GameData.expand(b.region).ifEmpty { listOf(b.region) }).distinct()
                val c = League(w.leagues.size, a.titleId, "${macroOf(a.region)}-${subs.joinToString(".")}", 1, "${a.name} & ${b.name}", "${a.short}+${b.short}", since = season)
                c.predecessors.add(a.id); c.predecessors.add(b.id)
                c.lowerId = a.lowerId.takeIf { it >= 0 } ?: b.lowerId
                w.leagues.add(c)
                for (team in clubs(w, a) + clubs(w, b)) Season.moveTeam(w, team, c)
                for (l in listOf(a, b)) {
                    for (low in w.leagues.filter { it.upperId == l.id }) low.upperId = c.id
                    l.until = season - 1; l.successors.add(c.id)
                }
                // One academy league: the second one's teams join the first.
                val acads = w.leagues.filter { it.academy && it.upperId == c.id && it.until == 0 }
                for (extra in acads.drop(1)) { for (tid in extra.teamIds.toList()) { w.teams[tid].leagueId = acads[0].id; acads[0].teamIds.add(tid) }; extra.teamIds.clear(); extra.until = season - 1; extra.successors.add(acads[0].id) }
                for (key in Formats.KEYS) {
                    val s = (tf.seeds["$key:${a.id}"] ?: 0) + (tf.seeds["$key:${b.id}"] ?: 0)
                    if (s > 0) tf.seeds["$key:${c.id}"] = minOf(s, Formats.cap(key, c))
                }
                tf.rank = tf.rank.map { if (it == a.id) c.id else it }.filter { it != b.id }
                tf.proRel[a.id]?.let { tf.proRel[c.id] = it }; tf.promo[a.id]?.let { tf.promo[c.id] = it }
                w.news.add(News(w.day, "${c.short} begins", "${a.name} and ${b.name} play as one league from $season: ${c.teamIds.size} teams. Their past seasons stay in each league's history."))
            }
            "split" -> {
                val l = w.leagues.getOrNull(param(p, "l")?.toIntOrNull() ?: -1)?.takeIf { live(it) } ?: return false
                val sa = param(p, "a")?.split('.') ?: return false
                val sb = param(p, "b")?.split('.') ?: return false
                val subs = sa + sb
                val parts = listOf(sa, sb).map { part -> League(w.leagues.size, l.titleId, "${macroOf(l.region)}-${part.joinToString(".")}", 1,
                    "${l.name} ${part.joinToString("/") { GameData.regionShort(it) }}", "${l.short} ${GameData.regionShort(part.first())}", since = season).also { it.predecessors.add(l.id); w.leagues.add(it) } }
                // Each club to the part of its home region (clubs without one: the smaller part).
                for (team in clubs(w, l)) {
                    val h = home(w, team, subs)
                    val to = if (h != null && h in sa) parts[0] else if (h != null) parts[1] else parts.minBy { it.teamIds.size }
                    Season.moveTeam(w, team, to)
                }
                if (parts.any { it.teamIds.size < 4 }) {
                    // Not enough clubs on one side any more: undo (clubs back to the league).
                    for (pt in parts) { for (tid in pt.teamIds.toList()) Season.moveTeam(w, w.teams[tid], l); pt.until = season - 1 }
                    return false
                }
                for (low in w.leagues.filter { it.upperId == l.id }) low.upperId = parts[0].id
                parts[0].lowerId = l.lowerId
                l.until = season - 1; l.successors.addAll(parts.map { it.id })
                for (key in Formats.KEYS) {
                    val s = tf.seeds["$key:${l.id}"] ?: continue
                    tf.seeds["$key:${parts[0].id}"] = maxOf(1, (s + 1) / 2); tf.seeds["$key:${parts[1].id}"] = maxOf(1, s / 2)
                }
                tf.rank = tf.rank.flatMap { if (it == l.id) parts.map { p2 -> p2.id } else listOf(it) }
                w.news.add(News(w.day, "${l.short} splits", "From $season, ${parts[0].name} (${parts[0].teamIds.size} teams) and ${parts[1].name} (${parts[1].teamIds.size} teams). Past seasons stay in ${whose(l.short)} history."))
            }
            "recognize" -> {
                val low = w.leagues.getOrNull(param(p, "l")?.toIntOrNull() ?: -1)?.takeIf { it.tier == 2 && it.until == 0 } ?: return false
                val up = w.leagues.getOrNull(param(p, "u")?.toIntOrNull() ?: -1)
                if (clubs(w, low).size < 4) return false
                val c = League(w.leagues.size, low.titleId, low.region, 1, low.name, low.short, since = season, real = low.real, realSrc = low.realSrc, country = low.country)
                c.predecessors.add(low.id)
                w.leagues.add(c)
                for (team in low.teamIds.map { w.teams[it] }.toList()) {
                    if (team.parentId >= 0) { low.teamIds.remove(team.id); team.leagueId = -1 } else Season.moveTeam(w, team, c)
                }
                for (l2 in w.leagues.filter { it.upperId == low.id }) l2.upperId = c.id
                low.until = season - 1; low.successors.add(c.id)
                // Its own places: one at each event (Worlds keeps its size when its former top league can give one).
                for (key in Formats.KEYS) {
                    tf.seeds["$key:${c.id}"] = 1
                    if (key == "worlds" && up != null && (tf.seeds["worlds:${up.id}"] ?: 0) > 1) tf.seeds["worlds:${up.id}"] = tf.seeds["worlds:${up.id}"]!! - 1
                }
                tf.rank = tf.rank + c.id
                w.news.add(News(w.day, "${c.short} is a top league", "From $season, ${c.name} is a top league with its own international places (${c.teamIds.size} teams). Its seasons as a lower league stay in its history."))
            }
            "associate" -> {
                val weak = w.leagues.getOrNull(param(p, "l")?.toIntOrNull() ?: -1)?.takeIf { live(it) } ?: return false
                val host = w.leagues.getOrNull(param(p, "h")?.toIntOrNull() ?: -1)?.takeIf { live(it) } ?: return false
                val c = League(w.leagues.size, weak.titleId, weak.region, 2, weak.name, weak.short, upperId = host.id, since = season, real = weak.real, realSrc = weak.realSrc, country = weak.country)
                c.predecessors.add(weak.id)
                w.leagues.add(c)
                for (team in clubs(w, weak)) Season.moveTeam(w, team, c)
                for (l2 in w.leagues.filter { it.upperId == weak.id }) { if (l2.academy) { for (tid in l2.teamIds.toList()) if (w.teams[tid].parentId < 0) Season.moveTeam(w, w.teams[tid], c) else w.teams[tid].leagueId = -1; l2.teamIds.clear(); l2.until = season - 1 } else l2.upperId = host.id }
                weak.until = season - 1; weak.successors.add(c.id)
                // Its places go to the best-ranked leagues with room (the events keep their size).
                for (key in Formats.KEYS) {
                    var give = tf.seeds["$key:${weak.id}"] ?: 0
                    tf.seeds["$key:${weak.id}"] = 0
                    for (lid in tf.rank) {
                        if (give <= 0) break
                        val l = w.leagues.getOrNull(lid)?.takeIf { live(it) && it.id != weak.id } ?: continue
                        val have = tf.seeds["$key:${l.id}"] ?: 0
                        val room = Formats.cap(key, l) - have
                        if (room > 0) { val n = minOf(room, give); tf.seeds["$key:${l.id}"] = have + n; give -= n }
                    }
                }
                tf.rank = tf.rank.filter { it != weak.id }
                w.news.add(News(w.day, "${weak.short} joins ${whose(host.short)} pyramid", "From $season, ${c.name} is an associate league of ${host.name}: its clubs go up through ${whose(host.short)} promotion. Its top-league seasons stay in its history."))
            }
            else -> return false
        }
        dev.uem.em.mgmt.Academies.ensureLeagues(w)
        @Suppress("UNUSED_VARIABLE") val unused = t
        return true
    }
}
