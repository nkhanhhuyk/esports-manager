package dev.uem.em.sim

import dev.uem.em.core.Rng
import dev.uem.em.titles.Phase
import dev.uem.em.titles.TitleDef
import dev.uem.em.ui.Maps
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/** Weapons (public values, approximate; patches can change them): damage per body / head hit, rounds per second. */
class Weapon(val id: String, val name: String, val cost: Int, val rof: Float, val body: Float, val head: Float, val range: Float, val armorPen: Float, val spread: Float, val sniper: Boolean = false)

object Weapons {
    val VAL = listOf(
        Weapon("classic", "Classic", 0, 6.75f, 26f, 78f, 0.30f, 1f, 0.55f), Weapon("ghost", "Ghost", 500, 6.75f, 30f, 105f, 0.32f, 1f, 0.6f),
        Weapon("sheriff", "Sheriff", 800, 4f, 55f, 159f, 0.36f, 1f, 0.55f), Weapon("spectre", "Spectre", 1600, 13.3f, 26f, 78f, 0.30f, 1f, 0.6f),
        Weapon("bulldog", "Bulldog", 2050, 10f, 35f, 116f, 0.40f, 1f, 0.62f), Weapon("vandal", "Vandal", 2900, 9.75f, 40f, 160f, 0.50f, 1f, 0.66f),
        Weapon("phantom", "Phantom", 2900, 11f, 39f, 156f, 0.42f, 1f, 0.68f), Weapon("operator", "Operator", 4700, 0.6f, 150f, 255f, 0.65f, 1f, 0.86f, true),
        // The rest of the arsenal (real prices; appended so recorded games keep their indexes).
        Weapon("shorty", "Shorty", 150, 3.33f, 60f, 110f, 0.10f, 1f, 0.42f), Weapon("frenzy", "Frenzy", 450, 10f, 26f, 78f, 0.22f, 1f, 0.5f),
        Weapon("stinger", "Stinger", 1100, 16f, 27f, 67f, 0.25f, 1f, 0.55f), Weapon("bucky", "Bucky", 850, 1.1f, 100f, 180f, 0.14f, 1f, 0.45f),
        Weapon("judge", "Judge", 1850, 3.5f, 70f, 120f, 0.15f, 1f, 0.48f), Weapon("guardian", "Guardian", 2250, 5.25f, 65f, 195f, 0.55f, 1f, 0.72f),
        Weapon("marshal", "Marshal", 950, 1.5f, 101f, 202f, 0.60f, 1f, 0.8f, true), Weapon("outlaw", "Outlaw", 2400, 2.75f, 140f, 238f, 0.62f, 1f, 0.82f, true),
        Weapon("ares", "Ares", 1600, 13f, 30f, 72f, 0.38f, 1f, 0.55f), Weapon("odin", "Odin", 3200, 15.6f, 38f, 95f, 0.42f, 1f, 0.58f),
    )
    val CS2 = listOf(
        Weapon("glock", "Glock-18", 200, 6.6f, 30f, 116f, 0.28f, 0.47f, 0.5f), Weapon("usp", "USP-S", 200, 5.9f, 35f, 140f, 0.30f, 0.505f, 0.58f),
        Weapon("deagle", "Desert Eagle", 700, 3.7f, 53f, 212f, 0.38f, 0.93f, 0.5f), Weapon("mp9", "MP9", 1250, 14.3f, 26f, 104f, 0.28f, 0.6f, 0.58f),
        Weapon("galil", "Galil AR", 1800, 11.1f, 30f, 120f, 0.40f, 0.775f, 0.6f), Weapon("famas", "FAMAS", 2050, 11.1f, 30f, 120f, 0.40f, 0.7f, 0.6f),
        Weapon("ak47", "AK-47", 2700, 10f, 36f, 143f, 0.52f, 0.775f, 0.65f), Weapon("m4a1s", "M4A1-S", 2900, 10f, 38f, 152f, 0.50f, 0.7f, 0.68f),
        Weapon("awp", "AWP", 4750, 0.68f, 115f, 459f, 0.70f, 0.975f, 0.88f, true),
        // The rest of the arsenal (real prices; appended so recorded games keep their indexes).
        Weapon("p250", "P250", 300, 4f, 38f, 152f, 0.30f, 0.64f, 0.55f), Weapon("fiveseven", "Five-SeveN", 500, 4f, 32f, 128f, 0.32f, 0.91f, 0.58f),
        Weapon("tec9", "Tec-9", 500, 8f, 33f, 132f, 0.28f, 0.9f, 0.5f), Weapon("cz75", "CZ75-Auto", 500, 10f, 31f, 124f, 0.26f, 0.78f, 0.48f),
        Weapon("mac10", "MAC-10", 1050, 13.3f, 29f, 116f, 0.25f, 0.57f, 0.52f), Weapon("mp7", "MP7", 1500, 11.7f, 29f, 116f, 0.30f, 0.625f, 0.58f),
        Weapon("ump45", "UMP-45", 1200, 11.1f, 35f, 140f, 0.30f, 0.65f, 0.55f), Weapon("p90", "P90", 2350, 14.3f, 26f, 104f, 0.30f, 0.69f, 0.58f),
        Weapon("mp5sd", "MP5-SD", 1500, 12.5f, 27f, 108f, 0.28f, 0.625f, 0.58f), Weapon("bizon", "PP-Bizon", 1400, 12.5f, 27f, 108f, 0.26f, 0.575f, 0.52f),
        Weapon("nova", "Nova", 1050, 1.1f, 150f, 300f, 0.12f, 0.5f, 0.45f), Weapon("xm1014", "XM1014", 2000, 2.9f, 110f, 220f, 0.12f, 0.8f, 0.45f),
        Weapon("mag7", "MAG-7", 1300, 1.2f, 170f, 340f, 0.12f, 0.75f, 0.45f), Weapon("sawedoff", "Sawed-Off", 1100, 1.1f, 170f, 340f, 0.10f, 0.75f, 0.42f),
        Weapon("ssg08", "SSG 08", 1700, 0.8f, 88f, 352f, 0.68f, 0.85f, 0.86f, true), Weapon("sg553", "SG 553", 3000, 10f, 30f, 120f, 0.52f, 1f, 0.66f),
        Weapon("aug", "AUG", 3300, 10f, 28f, 112f, 0.52f, 0.9f, 0.68f), Weapon("m4a4", "M4A4", 3100, 11.1f, 33f, 132f, 0.50f, 0.7f, 0.66f),
        Weapon("negev", "Negev", 1700, 13.3f, 35f, 140f, 0.35f, 0.71f, 0.45f),
    )
    fun of(t: String) = if (t == "cs2") CS2 else VAL
    fun byId(t: String, id: String) = of(t).first { it.id == id }
}

/**
 * One shooter round on the map's node graph (assets/maps.json + maps_topology.json): players walk
 * legal paths (one-way drops, teleporters, vents), see each other only with line of sight through
 * the map's walls (smokes and walls block it), and shoot with their weapon's fire rate, damage,
 * range and accuracy. Utility changes the round: smokes and walls block sight, flashes blind,
 * recon reveals, mollies burn, slows/stuns/traps slow and reveal. Attackers pick a site and a plan
 * (execute, split, default, lurk) from their IGL; defenders hold, rotate on information and
 * retake. The spike / bomb is planted, ticks and is defused in real time.
 */
class ShooterRound(
    val t: TitleDef, val map: Maps.Shooter, val teams: List<TeamCtx>, val attack: Int, val rng: Rng,
    val weapons: Array<Array<Weapon>>, val armor: Array<IntArray>, val utility: Array<Array<MutableList<String>>>, val kit: Array<BooleanArray>,
    val timeBase: Int, val rec: Recorder?, val host: Host,
) {
    /** First-shot edge of a defender holding an angle (Valorant's abilities give attackers more ways to clear angles). */
    // CS2 maps are CT-sided (pros win about 47 % of T rounds): the hold matters more there.
    private val holdEdge = (if (t.id == "valorant") 0.34f else 0.68f) * map.holdScale
    interface Host {
        fun kill(ks: Int, killer: PlayerCtx, victim: PlayerCtx, assister: PlayerCtx?, headshot: Boolean, where: Int, damage: Double)
        fun plant(p: PlayerCtx)
        fun defuse(p: PlayerCtx)
        fun utility(p: PlayerCtx)
        fun utilityResult(slot:Int,metric:Int,value:Int) {}
        fun damage(p: PlayerCtx, d: Double)
    }

    /** [how]: 0 elimination, 1 detonation, 2 defused, 3 time ran out. */
    class Result(val winner: Int, val planted: Boolean, val defused: Boolean, val seconds: Int, val site: Int, val how: Int = 0)

    val cs = t.id == "cs2"
    val ROUND = if (cs) 115f else 100f
    val BOMB = if (cs) 40f else 45f
    val PLANT = if (cs) 3.2f else 4f
    val DT = 0.5f
    val SPEED = 0.042f
    /** Valorant: how long after the entry each agent class follows onto a site, and who anchors the sites on defence. */
    val ENTRY_DELAY = mapOf("duelist" to 0f, "initiator" to 0.5f, "controller" to 0.8f, "sentinel" to 1f)
    val DEF_ORDER = mapOf("sentinel" to 0, "controller" to 1, "initiator" to 2, "duelist" to 3)
    val def = 1 - attack

    inner class U(val side: Int, val i: Int, val pc: PlayerCtx) {
        // Index in [units] (side 0 first), also for a side with fewer than five players.
        val gi = if (side == 0) i else teams[0].players.size + i
        var x = 0f; var y = 0f
        var node = 0
        /** The agent's class (Valorant): duelists lead the way onto a site, sentinels anchor and lurk. */
        val family = dev.uem.em.titles.RoleMeta.classFamily(pc.char?.cls ?: "")
        /** Stays put until then (the attackers' execute goes in behind the entry). */
        var holdUntil = 0f
        /**
         * A duelist's entry tools (dashes, flashes) win first duels on attack, while a controller is busy smoking the site
         * then; a sentinel's traps and cameras win duels on a held site.
         */
        val atkEdge = when (family) { "duelist" -> 0.12f; "controller" -> -0.04f; else -> 0f }
        val defEdge = if (family == "sentinel") 0.05f else 0f
        var path: List<Int> = emptyList(); var pathIdx = 0
        var hp = 100f; var arm = armor[side].getOrElse(i) { 0 }.toFloat()
        var alive = true
        var wait = 0f
        var flashedBy = -1
        var blindUntil = -1f; var slowUntil = -1f; var revealedUntil = -1f
        var holding = side != attack
        var seenEnemyAt = -9f
        var target = -1
        var channel = 0f // planting / defusing progress
        var opT = 0f // operating a door / breaking a wall before going through
        val w get() = weapons[side][i]
        val util get() = utility[side][i]
        fun z(p: Phase) = ((pc.phase[p.ordinal] - 68.0) / 14.0 * skillOf(t.id)).toFloat().coerceIn(-3f, 3f)
        val aim = 0.5f + 0.08f * z(Phase.AIM)
        val hsSkill = ((pc.p.attrs.getOrElse(74) { 60.0 } - 60.0) / 100.0).toFloat()
        val move = 0.04f * z(Phase.MOVEMENT)
        val utilSkill = 1f + 0.1f * z(Phase.UTILITY)
        val entry = 0.05f * z(Phase.ENTRY)
        val clutch = 0.05f * z(Phase.CLUTCH)
    }

    val units = (0..1).flatMap { s -> teams[s].players.mapIndexed { i, pc -> U(s, i, pc) } }
    val bySide = arrayOf(units.filter { it.side == 0 }, units.filter { it.side == 1 })
    var now = 0f
    var planted = false; var plantAt = 0f; var plantX = 0f; var plantY = 0f
    var defused = false
    var site = 0
    val siteNode get() = map.sites[site].node
    val dmgBy = HashMap<Int, HashMap<Int, Float>>() // victim gi -> attacker gi -> damage
    var firstKill = true

    /** Areas that block sight (smokes, walls) and hurt (mollies): x, y, r, until, kind(0 smoke 1 molly 2 wall), side. */
    val areas = ArrayList<FloatArray>()

    // Map mechanisms (only where the map has them, see assets/maps_topology.json): a breakable wall is closed until
    // someone breaks it (it stays open for the rest of the round); a door has to be operated (it then stays open for
    // DOOR_OPEN seconds, for both sides); a utility wall standing across a link closes it while it lasts.
    val broken = HashSet<Maps.Link>()
    val doorOpen = HashMap<Int, Float>()
    val DOOR_TIME = 2.5f; val DOOR_OPEN = 10f; val BREAK_TIME = 3f
    private val hasLevels = map.nodes.any { it.level != 0f }
    private val doorNodes = map.links.filter { it.type == "door" }.map { doorNode(it) }.toSet()
    fun doorNode(l: Maps.Link): Int = if (map.nodes[l.to].name.contains("Door", true)) l.to else if (map.nodes[l.from].name.contains("Door", true)) l.from else l.to
    fun wallOn(l: Maps.Link): Boolean {
        if (areas.isEmpty()) return false
        val a = pos(l.from); val b = pos(l.to)
        for (ar in areas) if (ar[4] == 2f && ar[3] > now && segDist(ar[0], ar[1], a.x, a.y, b.x, b.y) < ar[2]) return true
        return false
    }
    fun closed(l: Maps.Link) = (l.type == "breakable" && l !in broken) || wallOn(l)

    /** Height of a unit: its node's level, or between two levels on a ramp / stairs / ladder. */
    fun levelOf(u: U): Float {
        val l0 = map.nodes[u.node].level
        if (u.path.size < 2 || atEnd(u)) return l0
        val na = u.path[u.pathIdx]; val nb = u.path[u.pathIdx + 1]
        val pa = pos(na); val pb = pos(nb)
        val tot = dist(pa.x, pa.y, pb.x, pb.y)
        if (tot < 1e-5f) return map.nodes[nb].level
        val f = (1f - dist(u.x, u.y, pb.x, pb.y) / tot).coerceIn(0f, 1f)
        return map.nodes[na].level + (map.nodes[nb].level - map.nodes[na].level) * f
    }
    private fun nearNode(u: U): Int {
        if (u.path.size < 2 || atEnd(u)) return u.node
        val nb = u.path[u.pathIdx + 1]; val pa = pos(u.path[u.pathIdx]); val pb = pos(nb)
        return if (dist(u.x, u.y, pb.x, pb.y) < dist(u.x, u.y, pa.x, pa.y)) nb else u.path[u.pathIdx]
    }

    fun ev(e: Ev) { rec?.events?.add(e) }
    fun T() = timeBase + now.toInt()
    fun pos(n: Int) = map.nodes[n].pos
    fun dist(ax: Float, ay: Float, bx: Float, by: Float): Float { val dx = ax - bx; val dy = ay - by; return sqrt(dx * dx + dy * dy) }
    fun packed(x: Float, y: Float) = MobaEngine.packPos(x * 1000f, y * 1000f)

    // Line of sight: floors (a level apart, unless one overlooks the other by stairs, a ladder or a drop), the
    // map's walls (cell by cell along the line), closed doors, an intact breakable wall and sight-blocking utility.
    fun los(a: U, b: U): Boolean {
        if (hasLevels && !ShooterGrid.levelsSee(map, nearNode(a), levelOf(a), nearNode(b), levelOf(b))) return false
        val d = dist(a.x, a.y, b.x, b.y)
        if (d < 0.035f) return true
        for (ar in areas) if (ar[3] > now && (ar[4] == 0f || ar[4] == 2f)) {
            if (segDist(ar[0], ar[1], a.x, a.y, b.x, b.y) < ar[2]) return false
        }
        for (dn in doorNodes) if ((doorOpen[dn] ?: -1f) < now) {
            val p = pos(dn)
            if (segDist(p.x, p.y, a.x, a.y, b.x, b.y) < 0.012f && dist(p.x, p.y, a.x, a.y) > 0.03f && dist(p.x, p.y, b.x, b.y) > 0.03f) return false
        }
        return ShooterGrid.clear(map, a.x, a.y, b.x, b.y, broken)
    }
    fun segDist(px: Float, py: Float, ax: Float, ay: Float, bx: Float, by: Float): Float {
        val dx = bx - ax; val dy = by - ay; val l2 = dx * dx + dy * dy
        if (l2 < 1e-6f) return dist(px, py, ax, ay)
        val tt = (((px - ax) * dx + (py - ay) * dy) / l2).coerceIn(0f, 1f)
        return dist(px, py, ax + tt * dx, ay + tt * dy)
    }

    // ---------------------------------------------------------------------------------- setup
    fun setup() {
        val igl = teams[attack].phase[Phase.IGL.ordinal]
        // Site choice: weaker defended sites slightly favoured; better IGLs vary more.
        val calls=teams[attack].calls
        site = SiteCalls.site(calls["site"],map.sites.size,rng.int(0, map.sites.size - 1))
        val plan = when(calls["attack"]) {
            "Execute" -> 0
            "Split" -> 1
            "Default" -> 2
            else -> rng.weighted(listOf(0, 1, 2)) { when (it) { 0 -> 0.45; 1 -> 0.3 + (igl - 60) / 200; else -> 0.25 } } // execute, split, default
        }
        val atkSpawn = map.atk; val defSpawn = map.def
        // Spread around the spawn point, never inside a wall (then on the spawn point itself).
        fun place(u: U, n: Int) {
            u.node = n; val p = pos(n)
            val x = p.x + (u.i - 2) * 0.018f; val y = p.y + (u.i % 2) * 0.018f
            if (!ShooterGrid.blocked(map, x, y) && ShooterGrid.clear(map, p.x, p.y, x, y)) { u.x = x; u.y = y } else { u.x = p.x; u.y = p.y }
        }
        for (u in bySide[attack]) place(u, atkSpawn)
        for (u in bySide[def]) place(u, defSpawn)
        // Defenders: anchors on each site (site node and its approach), the rest mid / rotating.
        val holds = ArrayList<Int>()
        for (s in map.sites) { holds.add(s.node); map.links.filter { it.from == s.node || it.to == s.node }.map { if (it.from == s.node) it.to else it.from }.minByOrNull { pathLen(it, atkSpawn) }?.let { holds.add(it) } }
        val mid = map.nodes.indices.filter { map.nodes[it].sup.equals("Mid", true) }.minByOrNull { pathLen(it, atkSpawn) + pathLen(it, defSpawn) }
        if (mid != null) holds.add(mid)
        // Sentinels anchor the sites first, controllers next; duelists take the contested spots (mid, rotations).
        val defence=teams[def].calls["defence"]
        bySide[def].sortedBy { DEF_ORDER[it.family] ?: 2 }.forEachIndexed { k, u ->
            val regular=holds[(k*2+(if (k>=3) 1 else 0))%holds.size]
            val goal=when {
                k>=2 && defence=="Stack A" -> map.sites.first().node
                k>=2 && defence=="Stack B" -> map.sites.getOrNull(1)?.node ?: regular
                k>=2 && defence=="Play retake" -> mid ?: defSpawn
                else -> regular
            }
            go(u,goal)
        }
        // Attackers: by plan.
        val siteN = siteNode
        val staging = staging(siteN)
        val other = (site + 1) % map.sites.size
        bySide[attack].forEachIndexed { k, u ->
            val lurk = (u.pc.roleId == "lurker" || u.pc.roleId == "sentinel" || u.family == "sentinel") && map.sites.size > 1 && rng.chance(0.5)
            when {
                lurk -> go(u, staging(map.sites[other].node))
                plan == 1 && k >= 3 && mid != null -> { go(u, mid); u.wait = 0f }
                plan == 2 -> go(u, if (k % 2 == 0) staging else staging(map.sites[other].node))
                else -> go(u, staging)
            }
            u.holding = false
        }
    }

    fun pathLen(a: Int, b: Int): Float { val p = map.path(a, b); var l = 0f; for (k in 1 until p.size) l += dist(pos(p[k - 1]).x, pos(p[k - 1]).y, pos(p[k]).x, pos(p[k]).y); return if (p.isEmpty()) 9f else l }
    /** The node just before the site on the attackers' path (where they gather and use utility). */
    fun staging(siteN: Int): Int { val p = map.path(map.atk, siteN); return if (p.size >= 3) p[p.size - 2] else siteN }
    /** A route over the graph: through open links if there is one, otherwise through a closed one (to break / wait at it). */
    private fun route(from: Int, to: Int): List<Int> = if (from == to) listOf(from) else map.path(from, to) { closed(it) }.ifEmpty { map.path(from, to) }
    private fun routeLen(p: List<Int>): Float { var l = 0f; for (k in 1 until p.size) l += dist(pos(p[k - 1]).x, pos(p[k - 1]).y, pos(p[k]).x, pos(p[k]).y); return if (p.isEmpty()) 9f else l }

    /**
     * Head for a node along the graph. A unit part-way along a link first finishes it or turns back along it (whichever
     * is shorter; never back up a one-way drop), so it never cuts across to the new route. No route: it stays put.
     */
    fun go(u: U, target: Int) {
        u.opT = 0f
        val midway = u.path.size >= 2 && !atEnd(u) && (u.x != pos(u.node).x || u.y != pos(u.node).y)
        if (midway) {
            val a = u.path[u.pathIdx]; val b = u.path[u.pathIdx + 1]
            val link = map.linkBetween(a, b)
            val ahead = route(b, target)
            val back = if (link != null && !link.oneWay) route(a, target) else emptyList()
            val costAhead = if (ahead.isEmpty()) Float.MAX_VALUE else dist(u.x, u.y, pos(b).x, pos(b).y) + routeLen(ahead)
            val costBack = if (back.isEmpty()) Float.MAX_VALUE else dist(u.x, u.y, pos(a).x, pos(a).y) + routeLen(back)
            u.path = when {
                costBack < costAhead -> listOf(b) + back
                ahead.isNotEmpty() -> listOf(a) + ahead
                else -> listOf(a, b) // nowhere to go from here: finish the link and stop
            }
            u.pathIdx = 0
            return
        }
        // Standing off the node (spread around a spawn point): back to the node first, then along the graph.
        val off = u.x != pos(u.node).x || u.y != pos(u.node).y
        u.path = (if (off) listOf(u.node) else emptyList()) + route(u.node, target).ifEmpty { listOf(u.node) }
        u.pathIdx = 0
    }
    fun atEnd(u: U) = u.pathIdx >= u.path.size - 1

    fun step(u: U) {
        if (u.path.isEmpty() || atEnd(u) || now < u.holdUntil) return
        var left = SPEED * DT * (if (u.slowUntil > now) 0.5f else 1f) * (1f + u.move)
        while (left > 0f && !atEnd(u)) {
            val a = u.path[u.pathIdx]; val b = u.path[u.pathIdx + 1]
            val link = map.linkBetween(a, b)
            // Mechanisms are dealt with at the start of the link: break the wall, operate the door, wait for a utility wall.
            if (link != null && u.x == pos(a).x && u.y == pos(a).y) {
                if (link.type == "breakable" && link !in broken) { u.opT += DT; if (u.opT < BREAK_TIME) return; broken.add(link); u.opT = 0f }
                if (wallOn(link)) return
                if (link.type == "door" && (doorOpen[doorNode(link)] ?: -1f) < now) { u.opT += DT; if (u.opT < DOOR_TIME) return; doorOpen[doorNode(link)] = now + DOOR_OPEN; u.opT = 0f }
            }
            if (link?.type == "teleport") { val p = pos(b); u.x = p.x; u.y = p.y; u.node = b; u.pathIdx++; continue }
            val pb = pos(b)
            val d = dist(u.x, u.y, pb.x, pb.y)
            val slow = when (link?.type) { "ladder", "vent" -> 0.6f; "stairs" -> 0.85f; else -> 1f }
            if (d <= left * slow) { u.x = pb.x; u.y = pb.y; u.node = b; u.pathIdx++; left -= d / slow }
            else { u.x += (pb.x - u.x) / d * left * slow; u.y += (pb.y - u.y) / d * left * slow; left = 0f }
        }
    }

    // -------------------------------------------------------------------------------- utility
    val KIND_CODES = listOf("smoke", "flash", "molly", "recon", "wall", "trap", "concuss", "slow", "heal", "mobility", "decoy", "nearsight", "suppress", "revive", "weapon", "he")
    fun useUtil(u: U, kind: String, x: Float, y: Float) {
        if (!u.util.remove(kind)) return
        host.utility(u.pc)
        val q = u.utilSkill
        when (kind) {
            "smoke" -> areas.add(floatArrayOf(x, y, 0.035f, now + (if (cs) 18f else 15f), 0f, u.side.toFloat()))
            "wall" -> areas.add(floatArrayOf(x, y, 0.03f, now + 10f, 2f, u.side.toFloat()))
            "molly", "he" -> areas.add(floatArrayOf(x, y, 0.03f, now + (if (kind == "he") 0.6f else 6f), 1f, u.side.toFloat(),u.gi.toFloat()))
            "flash", "concuss", "nearsight", "suppress" -> for (e in bySide[1 - u.side]) if (e.alive && dist(e.x, e.y, x, y) < 0.06f && rng.chance((0.55 * q).toDouble().coerceIn(0.2, 0.9))) {
                if (cs && kind=="flash") {
                    e.flashedBy=u.gi
                    host.utilityResult(u.gi,0,1)
                }
                e.blindUntil = max(e.blindUntil, now + (if (kind == "flash") 1.8f else 1.4f)); e.revealedUntil = now + 2f; credit(u, e, 0f)
            }
            "recon", "trap" -> for (e in bySide[1 - u.side]) if (e.alive && dist(e.x, e.y, x, y) < (if (kind == "recon") 0.12f else 0.05f)) { e.revealedUntil = now + 3.5f; if (kind == "trap") e.slowUntil = now + 2f; credit(u, e, 0f) }
            "slow" -> for (e in bySide[1 - u.side]) if (e.alive && dist(e.x, e.y, x, y) < 0.05f) e.slowUntil = now + 3f
            "heal" -> bySide[u.side].filter { it.alive && it.hp < 70f }.minByOrNull { it.hp }?.let { it.hp = min(100f, it.hp + 50f) }
            "mobility", "decoy" -> u.seenEnemyAt = now // the next duel starts with the initiative
        }
        ev(Ev(T(), "util", u.side, u.pc.p.id, x = KIND_CODES.indexOf(kind).coerceAtLeast(0), m = (if (kind == "smoke") 15 else 3), n = packed(x, y)))
    }

    fun credit(by: U, victim: U, d: Float) { dmgBy.getOrPut(victim.gi) { HashMap() }.merge(by.gi, max(d, 0.1f)) { a, b -> a + b } }

    // ------------------------------------------------------------------------------- the round
    fun play(): Result {
        setup()
        val instruction=teams[attack].calls["midround"]
        var rotated=false
        var executeAt = when(instruction) {
            "Early hit" -> 14f
            "Late hit" -> 49f
            else -> if (rng.chance(0.4)) 20f else 32f + rng.int(0, 18)
        }
        var sampleAt = 0f
        sample()
        while (true) {
            now += DT
            val aAlive = bySide[attack].count { it.alive }; val dAlive = bySide[def].count { it.alive }
            if (aAlive == 0 && !planted) return end(def)
            if (dAlive == 0) return end(attack)
            if (aAlive == 0 && planted) { // defenders go and defuse
                if (now - plantAt >= BOMB) return end(attack, explode = true)
                val d = bySide[def].filter { it.alive }.minByOrNull { dist(it.x, it.y, plantX, plantY) }!!
                if (d.node != siteNode || !atEnd(d)) { if (d.path.lastOrNull() != siteNode) go(d, siteNode); step(d) } else if (defuseTick(d)) return end(def, defuse = true)
                tickSample(); continue
            }
            if (!planted && now >= ROUND) return end(def, time = true)
            if (planted && now - plantAt >= BOMB) return end(attack, explode = true)
            if (!rotated && instruction=="Rotate on losses" && !planted && now<executeAt && aAlive<dAlive && map.sites.size>1) {
                site=(site+1)%map.sites.size
                rotated=true
                for (u in bySide[attack]) if (u.alive) go(u,staging(siteNode))
                executeAt=min(55f,executeAt+6f)
            }
            // Attackers: gather at the staging node, use utility, then go onto the site.
            val staged = bySide[attack].filter { it.alive && atEnd(it) }
            if (!planted && now >= executeAt && staged.isNotEmpty()) {
                val stg = staged.first()
                val sp = pos(siteNode)
                for (u in bySide[attack]) if (u.alive) {
                    // Utility on the site before entering.
                    if ("smoke" in u.util && rng.chance(0.7)) useUtil(u, "smoke", sp.x + (rng.float(-1.0, 1.0) * 0.02).toFloat(), sp.y + (rng.float(-1.0, 1.0) * 0.02).toFloat())
                    for (k in listOf("recon", "flash", "concuss", "he", "molly")) if (k in u.util && rng.chance(0.6)) { useUtil(u, k, sp.x, sp.y); break }
                    if (u.path.lastOrNull() != siteNode) go(u, siteNode)
                    // The entry goes first, the rest of the team behind (a duelist leads; a sentinel comes last).
                    u.holdUntil = now + (ENTRY_DELAY[u.family] ?: 0f)
                }
                executeAt = Float.MAX_VALUE
                ev(Ev(T(), "move", attack, x = site, n = packed(stg.x, stg.y)))
            }
            // Defenders rotate on information (seen attackers near a site).
            for (s in map.sites.indices) {
                val sp = pos(map.sites[s].node)
                val seen = bySide[attack].count { it.alive && dist(it.x, it.y, sp.x, sp.y) < 0.14f && (it.revealedUntil > now || bySide[def].any { d -> d.alive && dist(d.x, d.y, it.x, it.y) < 0.3f && los(d, it) }) }
                val retake=teams[def].calls["defence"]=="Play retake"
                if (if (retake) planted && s==site else seen >= 2 || planted) {
                    val delay = if (retake) .5f else 2f - teams[def].phase[Phase.IGL.ordinal].toFloat() / 60f
                    for (d in bySide[def]) if (d.alive && d.path.lastOrNull() != map.sites[s].node && d.wait <= 0f && rng.chance((0.35 / max(0.5f, delay)).toDouble().coerceIn(0.05, 0.9))) {
                        if (planted) { if ("smoke" in d.util && rng.chance(0.5)) useUtil(d, "smoke", sp.x, sp.y); if ("flash" in d.util) useUtil(d, "flash", sp.x, sp.y) }
                        else if (dist(d.x, d.y, sp.x, sp.y) > 0.1f) { for (k in listOf("slow", "molly", "wall", "trap")) if (k in d.util && rng.chance(0.5)) { useUtil(d, k, sp.x, sp.y); break } }
                        go(d, map.sites[s].node); d.holding = false
                    }
                }
            }
            for (u in units) if (u.alive) step(u)
            combat()
            // Molly / HE damage.
            for (ar in areas) if (ar[4] == 1f && ar[3] > now) for (u in bySide[1 - ar[5].toInt()]) if (u.alive && dist(u.x, u.y, ar[0], ar[1]) < ar[2]) {
                val source=units[ar[6].toInt()]
                val dealt=min(u.hp,12f*DT)
                if (cs) host.utilityResult(source.gi,2,(dealt*10+.5f).toInt())
                u.hp-=dealt
                if (u.hp<=0f) die(u,source,false)
            }
            // Plant.
            if (!planted) for (u in bySide[attack]) if (u.alive && u.node == siteNode && atEnd(u)) {
                val contested = bySide[def].any { it.alive && dist(it.x, it.y, u.x, u.y) < 0.2f && los(it, u) }
                if (contested) { u.channel = 0f; continue }
                u.channel += DT
                if (u.channel >= PLANT) {
                    planted = true; plantAt = now; plantX = u.x; plantY = u.y; host.plant(u.pc)
                    ev(Ev(T(), "plant", attack, u.pc.p.id, x = site, n = packed(u.x, u.y)))
                    // Attackers take post-plant positions around the site.
                    for (a in bySide[attack]) if (a.alive && a !== u) { val nb = map.links.filter { it.from == siteNode || it.to == siteNode }.map { if (it.from == siteNode) it.to else it.from }; if (nb.isNotEmpty()) go(a, nb[rng.int(0, nb.size - 1)]) }
                    for (a in bySide[attack]) if (a.alive && "molly" in a.util && rng.chance(0.4)) useUtil(a, "molly", plantX, plantY)
                }
                break
            }
            // Defuse when planted and the site is clear.
            if (planted) for (d in bySide[def]) if (d.alive && d.node == siteNode && atEnd(d)) {
                if (bySide[attack].any { it.alive && dist(it.x, it.y, d.x, d.y) < 0.25f && los(it, d) }) { d.channel = 0f; continue }
                if (defuseTick(d)) return end(def, defuse = true)
                break
            }
            tickSample()
        }
    }

    fun defuseTick(d: U): Boolean {
        d.channel += DT
        val need = if (cs) (if (kit[def].getOrElse(d.i) { false }) 5f else 10f) else 7f
        if (now - plantAt + (need - d.channel) > BOMB) return false
        if (d.channel >= need) { defused = true; host.defuse(d.pc); ev(Ev(T(), "defuse", def, d.pc.p.id, x = site, n = packed(d.x, d.y))); return true }
        return false
    }

    fun tickSample() { if (rec != null && now - lastSample >= 1f) { sample(); lastSample = now } }
    var lastSample = 0f

    fun sample() {
        val r = rec ?: return
        for (u in units) {
            val flags = (if (!u.alive) 1 else 0) or (if (u.blindUntil > now) 2 else 0) or (if (u.channel > 0f) 4 else 0) or (if (u.revealedUntil > now) 8 else 0)
            r.pos.add(MobaEngine.packUnit(u.x * 1000f, u.y * 1000f, u.hp.toInt().coerceIn(0, 100), flags))
        }
        r.pos.add(if (planted) packed(plantX, plantY) or (1 shl 21) else 0)
        r.posT.add(T())
    }

    fun combat() {
        // Everyone picks a visible enemy in range; damage this half-second is applied simultaneously.
        val pending = FloatArray(units.size)
        val shooterOf = IntArray(units.size) { -1 }
        val bestShot = FloatArray(units.size)
        val head = BooleanArray(units.size)
        for (u in units) {
            if (!u.alive || u.channel > 0f && rng.chance(0.5)) continue
            var tgt: U? = null; var td = 9f
            for (e in bySide[1 - u.side]) {
                if (!e.alive) continue
                val d = dist(u.x, u.y, e.x, e.y)
                if (d > u.w.range || d >= td) continue
                if (!los(u, e)) continue
                tgt = e; td = d
            }
            if (tgt == null) { u.target = -1; continue }
            val fresh = u.target != tgt.gi
            u.target = tgt.gi
            // Initiative: holding an angle, information (recon/flash) or an entry ability wins the first shot.
            var acc = u.w.spread * (u.aim + (if (u.holding && fresh) holdEdge else if (u.holding) 0.1f else 0f) + (if (tgt.revealedUntil > now) 0.1f else 0f) + (if (now - u.seenEnemyAt < 2f) 0.12f else 0f) +
                (if (u.side == attack && !planted) u.entry + u.atkEdge else 0f) + (if (u.side != attack && u.holding) u.defEdge else 0f) +
                (if (bySide[u.side].count { it.alive } == 1) u.clutch else 0f) - tgt.move)
            if (u.blindUntil > now) acc *= 0.12f
            if (!u.holding && !atEnd(u)) acc *= 0.72f // shooting on the move
            acc *= (1f - td / (u.w.range * 1.6f))
            acc = acc.coerceIn(0.02f, 0.92f)
            val shots = max(1, (u.w.rof * DT + rng.float(0.0, 0.99).toFloat()).toInt())
            var dmg = 0f
            var hs = false
            for (k in 0 until shots) {
                if (!rng.chance(acc.toDouble())) continue
                val headshot = rng.chance((0.18 + u.hsSkill * 0.3 + (if (u.w.sniper) 0.1 else 0.0)).coerceIn(0.05, 0.6))
                var d = if (headshot) u.w.head else u.w.body
                if (cs && tgt.arm > 0f) d *= u.w.armorPen
                dmg += d; if (headshot) hs = true
            }
            if (dmg > 0f) { pending[tgt.gi] += dmg; credit(u, tgt, dmg); host.damage(u.pc, dmg.toDouble()); if (dmg > bestShot[tgt.gi]) { bestShot[tgt.gi] = dmg; shooterOf[tgt.gi] = u.gi; head[tgt.gi] = hs } }
            tgt.seenEnemyAt = max(tgt.seenEnemyAt, now - 1f) // the target knows now
        }
        for (v in units) {
            if (!v.alive || pending[v.gi] <= 0f) continue
            var d = pending[v.gi]
            if (!cs && v.arm > 0f) { val a = min(v.arm, d * 0.66f); v.arm -= a; d -= a } // Valorant shields absorb
            v.hp -= d
            v.channel = 0f
            if (v.hp <= 0f) die(v, units[shooterOf[v.gi]], head[v.gi])
        }
    }

    fun die(v: U, killer: U, hs: Boolean) {
        if (!v.alive) return
        v.alive = false; v.hp = 0f
        val ks = killer.side
        if (cs && v.flashedBy>=0 && v.blindUntil>now && v.flashedBy!=killer.gi && units[v.flashedBy].side==ks)
            host.utilityResult(v.flashedBy,1,1)
        val assist = dmgBy[v.gi]?.entries?.filter { it.key != killer.gi && units[it.key].side == ks }?.maxByOrNull { it.value }?.key?.let { units[it] }
        val where = if (planted) ReplayCodec.LOC_POSTPLANT else if (dist(v.x, v.y, pos(siteNode).x, pos(siteNode).y) < 0.12f) ReplayCodec.LOC_SITE else ReplayCodec.LOC_APPROACH
        host.kill(ks, killer.pc, v.pc, assist?.pc, hs, where, (dmgBy[v.gi]?.get(killer.gi) ?: 0f).toDouble())
        ev(Ev(T(), "kill", ks, killer.pc.p.id, v.pc.p.id, Weapons.of(t.id).indexOf(killer.w).coerceAtLeast(0), m = where, n = assist?.pc?.p?.id ?: -1))
        firstKill = false
        // Trade: the victim's teammates now know where the killer is.
        killer.revealedUntil = now + 1.5f
    }

    fun end(winner: Int, explode: Boolean = false, defuse: Boolean = false, time: Boolean = false): Result {
        if (rec != null) sample()
        return Result(winner, planted, defuse, now.toInt(), site, when { defuse -> 2; explode -> 1; time -> 3; else -> 0 })
    }
}

/**
 * Walls of a shooter map as a grid for line-of-sight and position checks. The maps' walls are drawn on a 100 x 100
 * raster (rectangles of 10 map units), so a 100-cell grid reproduces them exactly (an earlier 80-cell grid missed
 * thin walls, which were then see-through).
 */
object ShooterGrid {
    const val N = 100
    private val grids = java.util.concurrent.ConcurrentHashMap<Maps.Shooter, BooleanArray>()
    private fun grid(m: Maps.Shooter) = grids.getOrPut(m) {
        val b = BooleanArray(N * N)
        for (c in 0 until N * N) { val cx = ((c % N) + 0.5f) / N; val cy = ((c / N) + 0.5f) / N; b[c] = m.walls.any { r -> cx >= r[0] && cx < r[0] + r[2] && cy >= r[1] && cy < r[1] + r[3] } }
        b
    }
    private fun cell(v: Float) = (v * N).toInt().coerceIn(0, N - 1)

    /**
     * Height and sight: two players a floor or more apart (level difference 0.75+) see each other only where one
     * overlooks the other — at the two ends of the same stairs, ladder or drop (Heaven over A on Nuke), or at the
     * same node. Floors and ceilings block everything else (Nuke's A site is above B).
     */
    fun levelsSee(m: Maps.Shooter, na: Int, la: Float, nb: Int, lb: Float): Boolean {
        if (kotlin.math.abs(la - lb) < 0.75f || na == nb) return true
        return m.links.any { l -> ((l.from == na && l.to == nb) || (l.from == nb && l.to == na)) && (l.type == "stairs" || l.type == "ladder" || l.type == "drop") }
    }
    fun blocked(m: Maps.Shooter, x: Float, y: Float): Boolean = grid(m)[cell(y) * N + cell(x)]

    /**
     * Whether the straight line from a to b crosses no wall cell (every cell it passes through is visited, so no
     * thin wall is skipped). [openings]: broken breakable walls, whose cells are open along their link.
     */
    fun clear(m: Maps.Shooter, ax: Float, ay: Float, bx: Float, by: Float, openings: Collection<Maps.Link> = emptyList()): Boolean {
        val g = grid(m)
        val x0 = cell(ax); val y0 = cell(ay)
        var x = x0; var y = y0
        val ex = cell(bx); val ey = cell(by)
        // Double precision: a line through a grid corner must not wander into a diagonal neighbour by rounding.
        val dx = (bx - ax).toDouble(); val dy = (by - ay).toDouble()
        val sx = if (dx > 0) 1 else -1; val sy = if (dy > 0) 1 else -1
        val inv = 1.0 / N
        var tMaxX = if (dx != 0.0) (((x + (if (sx > 0) 1 else 0)) * inv - ax) / dx) else Double.MAX_VALUE
        var tMaxY = if (dy != 0.0) (((y + (if (sy > 0) 1 else 0)) * inv - ay) / dy) else Double.MAX_VALUE
        val tdX = if (dx != 0.0) inv / kotlin.math.abs(dx) else Double.MAX_VALUE
        val tdY = if (dy != 0.0) inv / kotlin.math.abs(dy) else Double.MAX_VALUE
        var guard = 0
        while (guard++ < 4 * N) {
            // The segment ends in this cell once both next boundaries lie beyond its end (t > 1).
            val last = minOf(tMaxX, tMaxY) > 1.0 || (x == ex && y == ey)
            if (g[y * N + x] && !(x == x0 && y == y0) && !last && !opened(m, x, y, openings)) return false
            if (last) return true
            when {
                // Exactly through a corner: straight to the diagonal cell (the line touches the side cells at one point only).
                kotlin.math.abs(tMaxX - tMaxY) < 1e-9 -> { tMaxX += tdX; tMaxY += tdY; x += sx; y += sy }
                tMaxX < tMaxY -> { tMaxX += tdX; x += sx }
                else -> { tMaxY += tdY; y += sy }
            }
            if (x !in 0 until N || y !in 0 until N) return true
        }
        return true
    }

    private fun opened(m: Maps.Shooter, x: Int, y: Int, openings: Collection<Maps.Link>): Boolean {
        if (openings.isEmpty()) return false
        val cx = (x + 0.5f) / N; val cy = (y + 0.5f) / N
        for (l in openings) {
            val a = m.nodes[l.from].pos; val b = m.nodes[l.to].pos
            val ddx = b.x - a.x; val ddy = b.y - a.y; val l2 = ddx * ddx + ddy * ddy
            val t = if (l2 < 1e-9f) 0f else (((cx - a.x) * ddx + (cy - a.y) * ddy) / l2).coerceIn(0f, 1f)
            val px = a.x + t * ddx - cx; val py = a.y + t * ddy - cy
            if (px * px + py * py < 0.012f * 0.012f) return true
        }
        return false
    }
}

/**
 * How much the players' ratings count in a shooter round (the stronger team wins more often, not always): scales how
 * far a player's phases are from the average. Tuned with QuickCalibrationTest (favourite's game-win rate by gap).
 */
val SHOOTER_SKILL = HashMap(mapOf("valorant" to 1.8f, "cs2" to 2.4f))
fun skillOf(titleId: String) = SHOOTER_SKILL[titleId] ?: 1f
