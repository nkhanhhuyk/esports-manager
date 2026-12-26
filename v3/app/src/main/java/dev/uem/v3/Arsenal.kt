package dev.uem.v3

enum class Effect {
    SLASH, FLAME, ICE, HEAL, SHIELD, ROOT, ARC, DASH, ARROW, STORM, HOOK, NOVA,
    SMOKE, FLASH, FRAG, DRONE, RELOAD, FIRE, PLANT, DISARM, BOMB, SURGE, BREACH
}

enum class Gun(val title: String, val damage: Int, val interval: Int, val capacity: Int, val reload: Int,
               val burst: Int, val range: Int, val price: Int) {
    FLICK("Flick · pistol", 23, 3, 5, 5, 1, 220, 0),
    GALE("Gale · SMG", 12, 1, 12, 6, 2, 190, 1350),
    TRESTLE("Trestle · rifle", 18, 2, 15, 7, 3, 290, 2850),
    SURVEY("Survey · sniper", 108, 7, 3, 9, 1, 550, 3550),
    KNELL("Knell · shotgun", 17, 4, 3, 6, 7, 155, 1600)
}

data class Art(val title: String, val kind: Effect, val power: Int)
data class Kit(val name: String, val passive: String, val skills: List<Art>)

object Arsenal {
    private fun hero(name: String, passive: String, vararg moves: Art) = Kit(name, passive, moves.toList())
    private fun a(name: String, e: Effect, power: Int) = Art(name, e, power)
    // Each side has a different six. Positional pairings stay stable for a saved fixture.
    val heroes = run {
        listOf(
            hero("Brannoc", "Ironhide · +32 HP", a("Anvil sweep",Effect.SLASH,32),a("Stone guard",Effect.SHIELD,38),
                a("Fault line",Effect.ROOT,21),a("Caldera",Effect.NOVA,52)),
            hero("Vesper", "Pursuit · faster steps", a("Shadow step",Effect.DASH,25),a("Twin crescent",Effect.SLASH,35),
                a("Snare wire",Effect.HOOK,24),a("Nightfall",Effect.STORM,51)),
            hero("Solvi", "Conduit · +20 mana", a("Glacier",Effect.ICE,30),a("Blue coil",Effect.ARC,26),
                a("Cold snap",Effect.ROOT,24),a("Whiteout",Effect.STORM,55)),
            hero("Larkin", "Longshot · stronger attacks", a("Sunbolt",Effect.ARROW,32),a("Backdraft",Effect.FLAME,28),
                a("Tangle",Effect.ROOT,18),a("Sun shower",Effect.ARROW,68)),
            hero("Mirel", "Sanctuary · stronger heals", a("Pearl veil",Effect.SHIELD,37),a("Reef bloom",Effect.HEAL,44),
                a("Undertow",Effect.HOOK,23),a("Harbour light",Effect.HEAL,56)),
            hero("Tovan", "Pathfinder · starts guarded", a("Towline",Effect.HOOK,21),a("Current",Effect.DASH,33),
                a("Wake",Effect.ICE,24),a("Breaker",Effect.NOVA,53)),
            hero("Cairn", "Ironhide · +32 HP", a("Forge fist",Effect.DASH,29),a("Molten edge",Effect.FLAME,28),
                a("Bastion",Effect.SHIELD,42),a("Earthsplit",Effect.SLASH,58)),
            hero("Syl", "Pursuit · faster steps", a("Briar",Effect.ROOT,25),a("Wild leap",Effect.DASH,29),
                a("Talon",Effect.SLASH,31),a("Thornfield",Effect.NOVA,51)),
            hero("Pyra", "Conduit · +20 mana", a("Comet",Effect.FLAME,30),a("Rift lance",Effect.ARC,24),
                a("Ash bind",Effect.ROOT,24),a("Sunstorm",Effect.STORM,55)),
            hero("Kest", "Longshot · stronger attacks", a("Wind needle",Effect.ARROW,33),a("Ricochet",Effect.ARC,27),
                a("Cold string",Effect.ICE,23),a("Pierce",Effect.ARROW,68)),
            hero("Auri", "Sanctuary · stronger heals", a("Aurora",Effect.SHIELD,39),a("Dawn dew",Effect.HEAL,42),
                a("Halo",Effect.ROOT,21),a("Daybreak",Effect.SHIELD,48)),
            hero("Nacre", "Pathfinder · starts guarded", a("Chain tide",Effect.HOOK,22),a("Foam rush",Effect.DASH,31),
                a("Backwash",Effect.ICE,24),a("Maelstrom",Effect.STORM,50))
        )
    }
    private val calls = listOf("Sable","Latch","Pip","Mako","Splice","Bulwark","Rivet","Slate","Lynx","Flint","Wisp","Gate")
    val tools = listOf(a("Sunspot",Effect.FLASH,4),a("Shatter",Effect.FRAG,44),a("Spotter",Effect.DRONE,12),
        a("Vapour",Effect.SMOKE,10),a("Pulse mesh",Effect.SHIELD,39),a("Riot plate",Effect.SHIELD,47),
        a("Afterglow",Effect.FLASH,4),a("Cluster",Effect.FRAG,42),a("Echo",Effect.DRONE,12),
        a("Blackout",Effect.SMOKE,10),a("Shell",Effect.SHIELD,41),a("Blast pack",Effect.FRAG,45))
    fun name(game: Sport, i: Int) = if (game == Sport.TIDE) heroes[i].name else calls[i]
    fun buy(role: Int, funds: Int, plan: Plan): Gun {
        val primary = when (role) {
            0 -> Gun.GALE
            2 -> Gun.SURVEY
            5 -> Gun.KNELL
            else -> Gun.TRESTLE
        }
        return when {
            funds >= primary.price -> primary
            funds >= Gun.GALE.price && plan != Plan.CONTROL -> Gun.GALE
            else -> Gun.FLICK
        }
    }
}
