package dev.uem.v3

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.*
import java.time.LocalDate

enum class Sport(val title: String, val genre: String, val roles: List<String>, val championship: String) {
    TIDE("Sundertide", "6v6 MOBA", listOf("Top", "Jungle", "Mid", "Bot", "Support", "Roamer"), "The Coral Crown"),
    WIRE("Breachwire", "6v6 FPS", listOf("Entry Fragger", "Secondary Fragger", "Sniper", "Lurker", "Utility Support", "Anchor"), "Switchpoint Masters")
}

enum class Plan(val label: String) {
    BALANCED("Balanced"), RUSH("Pressure"), CONTROL("Control");
    fun note(game: Sport) = when (this) {
        BALANCED -> if (game==Sport.WIRE) "Split through mid and send a flanker. Cover every site." else "Keep the lanes spread. Rotate to support a push."
        RUSH -> if (game == Sport.TIDE) "Force early skirmishes and push towers." else "Rush one site. Push the alleys on defence."
        CONTROL -> if (game == Sport.TIDE) "Trade lane pressure for stronger river contests." else "Fake one site and rotate. Play deep for retakes."
    }
}

data class Territory(val code: String, val name: String, val region: String, val continent: String)
data class Club(val id: Int, val name: String, val home: Territory, val badge: Int, val colour: Int)
data class Skills(val precision: Int, val macro: Int, val teamwork: Int, val potential: Int) {
    val current get() = (precision + macro + teamwork + 1) / 3
}
data class Player(val id: Int, val handle: String, val name: String, val born: LocalDate, val skills: Skills, val role: Int)

class Geography(read: (String) -> String) {
    val countries = read("places.tsv").lineSequence().filter { it.isNotBlank() }.map {
        val c = it.split('\t')
        Territory(c[0], c[1], c[2], c[3])
    }.toList()
    private val pools = Json.parseToJsonElement(read("names.json")).jsonObject
    private val words = pools.getValue("lists").jsonObject.mapValues { it.value.jsonPrimitive.content.split('|') }
    private val mixes = pools.getValue("countries").jsonObject.mapValues { (_, spec) ->
        spec.jsonPrimitive.content.split(',').map { it.substringBefore(':') to it.substringAfter(':').toDouble() }
    }
    init {
        require(countries.size == 250 && countries.map { it.code }.toSet() == mixes.keys)
    }
    fun person(r: Rng, code: String): String {
        val pool = r.weighted(mixes.getValue(code)) { it.second }.first
        val bank = pools.getValue("pools").jsonObject.getValue(pool).jsonObject
        fun part(k: String) = r.pick(words.getValue(bank.getValue(k).jsonPrimitive.content))
        val given = part("fm")
        val family = part("lm")
        return if (bank["e"]?.jsonPrimitive?.int == 1) "$family $given" else "$given $family"
    }
}

@Serializable
data class Orders(val plan: Plan = Plan.BALANCED, val slots: List<Int> = (0..7).toList(),
                  val focus: Int = -1, val spells: List<Int> = emptyList(),
                  val preference:Int=-1,val veto:Int=-1,
                  val draft:List<Int> = emptyList(),val sigil:Int=-1) {
    // Existing career and score JSON defaults to coach-selected targets.
    init { require(slots.sorted() == (0..7).toList() && focus in -1..3) }
    init {
        require(draft.isEmpty() || draft.size==6 && draft.all { it in -1..119 } &&
            draft.filter { it>=0 }.let { it.size==it.distinct().size })
        require(sigil in -1..5)
        require(preference in -1..15 && veto in -1..15 && (veto==-1 || veto!=preference))
        require(spells.isEmpty() || spells.size==12)
        for ((i,n) in spells.withIndex()) if (n!=-1) {
            require(Spell.entries[n].eligible(i/2,i%2))
            require(n!=spells[i xor 1])
        }
    }
    fun swap(a: Int, b: Int): Orders = copy(slots = slots.toMutableList().apply {
        set(a, slots[b]); set(b, slots[a])
    })
}

/** Version one uses sorted, append-only territory ordinals. IDs never depend on a display name. */
class Universe(val geo: Geography, val seed: String, val start: Int) {
    init { require(seed.isNotBlank() && seed.length <= 64 && start in 2000..2200) }
    val size = geo.countries.size * 4
    private val prefixes = "Amber Arctic Ash Astral Azure Brisk Cinder Cloud Copper Crimson Dawn Dusk Echo Ember Fallen Feral Frost Glass Gold Hollow Indigo Iron Jade Lunar Marble Mist Neon Night Nova Onyx Opal Pale Pearl Polar Radiant Red Royal Sable Silver Solar Steel Storm Tidal Velvet Violet White Wild Winter".split(' ')
    private val emblems = "Aces Arrows Beacons Bears Blades Bolts Comets Corsairs Cranes Crowns Drakes Falcons Fang Foxes Giants Guards Hawks Hornets Hunters Jackals Kings Kites Lynx Mantas Owls Peaks Pilots Ravens Reapers Regents Rooks Sharks Sparks Stars Strikers Tigers Titans Vipers Wardens Waves Wings Wolves".split(' ')
    private val identities = Rng.derive(seed, "clubs").shuffle((0 until prefixes.size * emblems.size).toMutableList())
    private val levels = IntArray(size) { Rng.derive(seed, "org", it).int(42, 69) }
    private val roots = "Air Apex Ash Arc Beam Bell Bolt Brim Clay Coil Crow Dawn Drift Dune Echo Fenn Fuse Glint Glitch Haze Hex Ion Isle Jolt Kai Kite Koi Lux Moss Neo Nova Oak Pike Prism Quill Rain Reed Reef Rune Sable Shard Slate Sky Snow Sol Stone Tide Vale Void Volt West Wing Zen".split(' ')
    private val endings = listOf("", "ix", "o", "en", "er", "a", "is", "io", "ez", "ar", "on", "X")
    fun club(id: Int): Club {
        val n = identities[id]
        return Club(id, prefixes[n / emblems.size] + " " + emblems[n % emblems.size],
            geo.countries[id / 4], n / 7, n % 7)
    }
    fun domestic(home: Int) = (home / 4 * 4 until home / 4 * 4 + 4).toList()
    private fun skills(org: Int, game: Sport, slot: Int): Skills {
        val r = Rng.derive(seed, game, org, "skill", slot)
        val ca = r.normal(levels[org].toDouble() - if (slot >= 6) 6 else 0, 8.0).toInt().coerceIn(16, 94)
        fun stat() = (ca + r.int(-12, 12)).coerceIn(1, 99)
        val a = stat(); val b = stat(); val c = stat()
        return Skills(a, b, c, ((a + b + c + 1) / 3 + r.int(0, 18)).coerceAtMost(99))
    }
    fun role(org: Int, game: Sport, slot: Int) = if (slot < 6) slot else (org + game.ordinal + (slot - 6) * 3) % 6

    /** Materialise personal details only when somebody opens a club. */
    fun players(org: Int, game: Sport): List<Player> {
        val used = HashSet<String>()
        return List(8) { slot ->
            val id = org * 16 + game.ordinal * 8 + slot
            val r = Rng.derive(seed, "identity", id)
            var tag: String
            do { tag = r.pick(roots) + r.pick(endings) } while (!used.add(tag))
            val year = start - r.int(18, 29)
            Player(id, tag, geo.person(r, geo.countries[org / 4].code),
                LocalDate.ofYearDay(year, r.int(1, 365)), skills(org, game, slot), role(org, game, slot))
        }
    }
    internal fun lineup(id: Int, game: Sport, orders: Orders) = List(6) { position ->
        val slot = orders.slots[position]
        val p = skills(id, game, slot)
        if (role(id, game, slot) == position) p else p.copy(macro = (p.macro - 9).coerceAtLeast(1))
    }
}

@Serializable
data class Career(
    val seed: String, val start: Int, val mine: Int, val year: Int = start,
    val week: Int = 0, val orders: List<Orders> = List(2) { Orders() },
    val tables: List<List<Int>> = List(2) { List(1000) { 0 } },
    val brackets: List<List<Int>> = listOf(emptyList(), emptyList())
) {
    init {
        require(mine in 0..999 && week in 0..14 && year >= start)
        require(tables.size == 2 && tables.all { it.size == 1000 && it.all { n -> n in 0..6 } })
        require(orders.size == 2 && brackets.size == 2)
        val expected = when { week < 6 -> 0; week == 6 -> 250; else -> 1 shl (14 - week) }
        require(brackets.all { b -> b.size == expected && b.distinct().size == b.size && b.all { it in 0..999 } })
    }
    fun withOrders(game: Sport, order: Orders) = copy(orders = orders.toMutableList().apply { set(game.ordinal, order) })
    fun nextYear() = Career(seed, start, mine, year + 1, orders = orders).also { require(week == 14) }
    fun competition(game: Sport) = if (week < 6) "Premier circuit" else game.championship
    val stage get() = when (week) {
        in 0..5 -> "League · Week ${week + 1} of 6"
        6 -> "World play-in"
        in 7..10 -> "Round of ${1 shl (14 - week)}"
        11 -> "Quarterfinals"
        12 -> "Semifinals"
        13 -> "World final"
        else -> "Season complete"
    }
}
