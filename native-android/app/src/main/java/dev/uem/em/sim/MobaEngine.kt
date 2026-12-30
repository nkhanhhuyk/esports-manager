package dev.uem.em.sim

import dev.uem.em.core.Rng
import dev.uem.em.titles.Objective
import dev.uem.em.titles.Phase
import dev.uem.em.titles.TitleDef
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** One simulated game's outcome. Team index 0/1 is the series' team order. */
class GameOutcome(val winner: Int, val duration: Int, val score: IntArray, val book: StatBook, val econ: IntArray = IntArray(0), val objs: IntArray = IntArray(0),
    /** MOBAs: the early-game numbers, map sides (see [Early]). */
    val early: IntArray = IntArray(0),val duels:IntArray=IntArray(0),val grenade:IntArray=IntArray(0))

/**
 * Positional, ability-aware MOBA simulation on the title's real map (1-second ticks).
 *
 * Ten heroes move over the map's walkability grid; minion waves push along the lanes and clash;
 * towers, base structures and the core have hit points and shoot; jungle camps and the title's
 * objectives (Turtle/Lord, Drakes/Baron, Tyrant/Overlord, Roshan…) spawn, are fought over and give
 * their real kinds of reward. Every hero casts its own kit (assets/abilities.json): damage, crowd
 * control, heals, shields, dashes, stealth and so on change health, position and status, under
 * cooldowns and mana. Teams decide (laning, ganks, objectives, sieges, defending) from their macro
 * rating; individual execution comes from each player's phase ratings. The game ends only when a
 * core is destroyed. Teams are given in map-side order (0 = blue / Radiant).
 *
 * Recording (Recorder) never draws random numbers, so watched and unwatched games are identical.
 */
object MobaEngine {
    /**
     * Damage taken by lineup slot (tuning, from the role-deaths diagnostic): evens out deaths across
     * positions (EXP / Clash laners died least, MLBB junglers and Dota mids most).
     */
    val DEATH_CAL = mapOf(
        // Pro seasons: carries (bot lane, mid) die least, supports most, top and jungle in between.
        // With heroes stepping out of tower range the divers (often the solo laner) stopped dying under towers:
        // the solo lane is calibrated up and the carry down to keep the order above (HoK's Clash lane less, as
        // more Clash-lane deaths made the winners die nearly as often as the losers there).
        // Supports a little less (pro supports die most, but not one game in five with 7+ deaths).
        // MLBB's EXP laner and jungler less (December 2026): EXP-lane deaths away from the fights followed nothing of the
        // result (the winners died 0.80-0.81 times as often as the losers) and the jungler died most; the roamer a little more.
        "mlbb" to floatArrayOf(1.3f, 0.9f, 0.82f, 0.64f, 1.02f),
        // HoK's roaming supports a little less (they sat on the 7+ death cap once the carries took the shared waves);
        // its mid a little less (its KDA sat below the Clash lane's).
        "hok" to floatArrayOf(1.18f, 0.97f, 0.8f, 0.64f, 0.95f),
        // LoL's supports a little less again once kills spread over the team (they sat on the 7+ death cap).
        // Its junglers a little more, mid and bot carry a little less (24 Dec 2026): over ten worlds the junglers' KDA (2.7-3.4)
        // was as good as the carries' (2.9-3.5), and in four of them junglers and top laners took 13 to 15 of the first 20 places; in pro
        // seasons the bot carry (about 4.5) and mid (4.0) stand above the jungler (3.5).
        // Mid and support a little less with the livelier lanes of 30 December 2026 (16 % of the losing mid laners had seven deaths or more).
        "lol" to floatArrayOf(1.28f, 1.17f, 0.75f, 0.61f, 0.7f),
        "wildrift" to floatArrayOf(1.3f, 1.04f, 0.82f, 0.66f, 0.74f),
        "dota2" to floatArrayOf(0.88f, 0.86f, 0.96f, 1.04f, 1.08f),
    )
    /**
     * Box-score units (LoL and Dota 2, whose creep score and gold per minute are well known): the engine moves minions in
     * packets (each stands for a few) and its gold is an internal unit, so the box score shows them scaled to pro
     * averages (a team ~33 creep score and ~1,840 gold a minute in LoL; ~24 last hits and ~2,280 gold in Dota 2). Only
     * what is shown changes: ratings and the fast model's item counts take the scale back out.
     */
    val SHOW_CS = mapOf("lol" to 2.28f, "dota2" to 2.39f)
    val SHOW_GOLD = mapOf("lol" to 1.61f, "dota2" to 1.63f)
    /**
     * Creeps a minute (as shown) that hardly any player keeps up over a game: from here on more and more last hits are
     * missed, since the waves are on three lanes and nobody is at all of them ([farmReach]). In 190 games of each game
     * one core in a hundred was above it, and the best LoL farmer had 14.8 a minute over 36 minutes (22 Dec 2026).
     */
    val CS_PACE = mapOf("lol" to 11.0f, "dota2" to 11.0f, "mlbb" to 4.2f, "hok" to 3.8f, "wildrift" to 4.4f)
    /**
     * The share of last hits kept by a hero farming at [pace] creeps a minute: 1 up to the game's [CS_PACE], half at 1.16 times it, an
     * eighth at 1.3 times it (a top laner alone on the map had 800 creeps in 53 minutes, 15.2 a minute, and with a gentler curve a carry
     * still had 780 in 51; no professional comes near that).
     */
    fun farmReach(pace: Double, limit: Float): Float = if (pace <= limit) 1f else ((pace / limit - 1.0) / 0.16).let { (1.0 / (1.0 + it * it * it)).toFloat() }
    /** Spread of a team's form on the day and of its minute-to-minute sharpness around it (see MobaSim.dayForm). */
    @JvmField var DAY_FORM = System.getenv("UEM_DAY_FORM")?.toDoubleOrNull() ?: 0.035
    @JvmField var MINUTE_FORM = System.getenv("UEM_MINUTE_FORM")?.toDoubleOrNull() ?: 0.02
    /**
     * How an item count turns into item power (below 1: each further item adds a little less; above 1, a little more, as
     * items multiply each other). 1.15 since December 2026: a team ahead on items closes games out sooner (the push-strength
     * waves of [SUP_MODE] had made games 1-2 minutes longer), with the farm and the fights' deaths as they were.
     */
    @JvmField var ITEM_EXP = System.getenv("UEM_ITEM_EXP")?.toDoubleOrNull() ?: 1.15
    /** Extra experience per level a hero trails the enemy team's average (catch-up). */
    @JvmField var CATCHUP_XP = System.getenv("UEM_CATCHUP_XP")?.toDoubleOrNull() ?: 0.05
    /** A jungler 8%+ ahead: the weight of the walk to an enemy camp (below 0, enemy camps are preferred). */
    @JvmField var INVADE = System.getenv("UEM_INVADE")?.toFloatOrNull() ?: 0.25f
    /** How close (map units of 1000) a visible enemy keeps a jungler that is ahead out of an enemy camp. */
    @JvmField var INVADE_SIGHT = System.getenv("UEM_INVADE_SIGHT")?.toFloatOrNull() ?: 230f
    /** The share of a wave's last hits its defenders keep under their own tower (the tower's shots take the rest). */
    @JvmField var UNDER_TOWER = System.getenv("UEM_UT")?.toFloatOrNull() ?: 0.65f
    /**
     * Map control after laning (December 2026): a team behind in gold gives up a share of its last hits that grows with
     * the square root of the enemy's lead ([MAP_EXP]; the lead is the enemy's gold over its own, less one, counted up to
     * [MAP_CAP]): 5% behind about an eighth, 20% behind a quarter, 60% behind and more about 43%. The team ahead holds
     * the vision, the river and the side waves, so the team behind farms looking over its shoulder: it backs off waves at
     * the first sight of an enemy, leaves the far side waves and clears late, under its towers. Without it the losing
     * team out-farmed the winners in close games and matched them in one-sided ones (on 200 games a game: creep score
     * of the winners against the losers in the most one-sided third of the games by gold lead MLBB +12%, Honor of Kings
     * +1%, Wild Rift +8%, LoL +5%, Dota 2 +12%; with it +40%, +30%, +32%, +22%, +33%; see FarmDiagTest). 0: off.
     */
    @JvmField var MAP_PRESSURE = System.getenv("UEM_MAPZ")?.toFloatOrNull() ?: 0.55f
    /** The largest gold lead (enemy gold over the farmer's team's, less one) that [MAP_PRESSURE] counts. */
    @JvmField var MAP_CAP = System.getenv("UEM_MAPZ_CAP")?.toFloatOrNull() ?: 0.6f
    /** The shape of [MAP_PRESSURE] (1: in step with the lead; 0.5, the square root: small leads count for more). */
    @JvmField var MAP_EXP = System.getenv("UEM_MAPZ_EXP")?.toFloatOrNull() ?: 0.5f
    /**
     * Map control from towers (17 Dec 2026): each lane tower a team has lost more than the enemy counts for [MAP_PRESSURE]
     * as this much gold behind (the larger of the two counts). With the outer towers gone the enemy's waves and vision
     * reach deeper, so the team farms nearer its base, in sight of the enemy. Gold alone left the losers of close games
     * in Honor of Kings and Wild Rift about 10% ahead in creep score: they cleared the waves the winners pushed into
     * their half while the winners took the towers and objectives. 0: off; below 0: by game ([TOWER_BY_TITLE]).
     */
    @JvmField var MAP_TOWER = System.getenv("UEM_MAPZ_TOWER")?.toFloatOrNull() ?: -1f
    /**
     * [MAP_TOWER] by game when it is below 0 (the default): only the mobile MOBAs whose close games needed it. Measured
     * 17 Dec 2026 (FarmDiagTest, 200 games a step; the creep score of the winners of the closest third against the
     * losers'): Honor of Kings -10% at 0, -3% at 0.1, +1% at 0.16, -1% at 0.2; Wild Rift -10%, -5%, -5%, -4%. The middle
     * and most one-sided thirds stayed about +10% and +30%. Wild Rift's last few percent are the waves the losers clear
     * in their own half while the winners take objectives, as in real close games.
     */
    val TOWER_BY_TITLE = mapOf("hok" to 0.16f, "wildrift" to 0.16f)
    fun towerWeight(titleId: String) = if (MAP_TOWER >= 0f) MAP_TOWER else TOWER_BY_TITLE[titleId] ?: 0f
    /** Wave catching (the team ahead): also while the team takes an objective, not only while it sieges. */
    @JvmField var CATCH_OBJ = System.getenv("UEM_CATCH_OBJ") != "0"
    /** How far into the enemy half (share of the lane) a side wave may be and still be caught. */
    @JvmField var CATCH_INTO = System.getenv("UEM_CATCH_INTO")?.toFloatOrNull() ?: 0.04f
    /** Two wave catchers at once for a team well ahead with all five up. */
    @JvmField var CATCH_TWO = System.getenv("UEM_CATCH_TWO") == "1"
    /**
     * Counter-jungling: how much nearer (map units of 1000) an enemy camp counts for a jungler whose team is 8%+ ahead
     * while the enemy jungler is dead or seen far from it. 0: no pull (the walk alone decides, so own camps always won).
     */
    @JvmField var INVADE_PULL = System.getenv("UEM_INV_PULL")?.toFloatOrNull() ?: 0f
    /** Extra power edge a team wants before it groups to siege after laning (0: any edge). */
    @JvmField var GROUP_EDGE = System.getenv("UEM_GROUP_EDGE")?.toFloatOrNull() ?: 0f
    /** Seconds a team that sieged a lane for a minute spends resetting (farming its waves and camps) before the next siege. */
    @JvmField var PUSH_REST = System.getenv("UEM_PUSH_REST")?.toIntOrNull() ?: 0
    /** Extra pushing strength (in minions) of each wave of a lane whose enemy base is broken (or with a push buff). */
    @JvmField var SUP_EXTRA = System.getenv("UEM_SUP_EXTRA")?.toIntOrNull() ?: 3
    /**
     * How a super wave gets that strength. 0: extra minions (as before: they were extra last hits for the defenders,
     * so the losing team out-farmed the winners whose waves it cleared); 1: tougher minions (same count, more health and
     * damage: they outlived the towers' shots and the defenders still farmed them); 2 (default): the normal count of
     * normal minions that hit structures as hard as the bigger wave would have (its damage grows with the square of its
     * size: more minions hitting for longer). The defenders farm a normal wave and the base still falls.
     */
    @JvmField var SUP_MODE = System.getenv("UEM_SUP_MODE")?.toIntOrNull() ?: 2
    /** After laning: below this share of health a hero shot by an enemy tower (no wave of his to take the shots) steps out. */
    @JvmField var TOWER_STEP = System.getenv("UEM_TOWER_STEP")?.toFloatOrNull() ?: 0.55f
    fun showGold(titleId: String) = SHOW_GOLD[titleId] ?: 1f

    // Class patterns, compiled once (they were compiled for every hero of every game).
    internal val RX_TANK = Regex("tank|guardian"); internal val RX_MARKSMAN = Regex("marksman|sniper|carry")
    internal val RX_MAGE = Regex("mage|nuker"); internal val RX_SUPPORT = Regex("support|enchanter|healer")
    /**
     * How strongly teams hand kills to their carry, per title (tuning): between damage dealers (kills are shared). Dota 2
     * was 0.5: after the December 2026 positioning changes its mid laners drew level with the position 1 carry in kills.
     * Every title 0.75 since mid-December 2026 (was 0.6): drafts that follow the patch meta put more mages in mid, and
     * mid laners out-killed the bot carries of LoL and Dota 2 (tuning probe UEM_CREDIT). LoL and HoK 0.55 since
     * 22 Dec 2026: without the kills on heroes who had just respawned (see [Sim.run]) their carries took 38-39 % of the
     * team's kills (60 series: 35-36 % now). Dota 2 too since 23 Dec 2026 (240 series: 37 % with 0.75, 35 % now).
     */
    val CREDIT = HashMap(mapOf("lol" to 0.55f, "wildrift" to 0.75f, "mlbb" to 0.75f, "hok" to 0.55f, "dota2" to 0.55f)).also { m ->
        System.getenv("UEM_CREDIT")?.toFloatOrNull()?.let { v -> for (k in m.keys) m[k] = v } }
    /**
     * Share of the team's kills above which the meta's carry starts leaving last hits to teammates (others: 0.38). The
     * same 0.38 as everyone else: 0.5 and 0.44 were tried in December 2026, and the carry position then took 39% of the
     * team's kills in HoK and Dota 2 (tuning probe UEM_HOG_CARRY).
     */
    @JvmField var HOG_CARRY = System.getenv("UEM_HOG_CARRY")?.toFloatOrNull() ?: 0.38f
    /**
     * Seconds away from base after which a hero who can afford its next item goes back to buy it when it is safe
     * (LoL and Wild Rift). Added in December 2026 because supports who rarely died or
     * dropped low stayed out with their gold (tuning probe UEM_SHOP_AWAY).
     */
    @JvmField var SHOP_AWAY = System.getenv("UEM_SHOP_AWAY")?.toIntOrNull() ?: 180
    /** How many times more readily a tank or a support leaves the last hit to a damage dealer (tuning). */
    val GIVE = HashMap(mapOf("lol" to 3f, "wildrift" to 3f, "mlbb" to 3f, "hok" to 3f, "dota2" to 3f))
    /** MLBB and Honor of Kings have no wards (vision comes from heroes, towers and bushes). */
    fun hasWards(titleId: String) = titleId != "mlbb" && titleId != "hok"
    /** Tuning counters (tests only): ganks per lane 0..2, hunts per lane 3..5. */
    @JvmField @Volatile var dbg: java.util.concurrent.atomic.AtomicIntegerArray? = null
    /** Tuning aid (FarmDiagTest, single-threaded): farm sources per side, [side * 16 + k]. */
    @JvmField @Volatile var farmAcc: DoubleArray? = null
    /**
     * Tuning aid (DeathDiagTest, single-threaded): each hero death by an enemy hero, as [0 victim side, 1 second, 2 depth
     * 0..100 (own fountain to the enemy's), 3 allies within reach, 4 enemies who hit within 6 s, 5 under an enemy tower
     * (0/1), 6 the victim's team plan, 7 the killers' plan, 8 the victim's task, 9 hunted in the last 25 s (0/1),
     * 10 position index, 11 player id, 12 the victim's team's gold lead in % of the average team's gold, 13 allies' power
     * near against enemies' (%), 14 health % of the hero it was fighting (-1 none), 15 seconds since it engaged, 16-17 heroes
     * alive on each side, 18 its team sieging the high ground (0/1), 19 team power ratio (%), 20 shot by a tower in the last
     * 4 s (0/1), 21-24 damage a second and effective health of both teams, 25 form ratio (%), 26-27 levels, 28-29 items,
     * 30 its level, 31 its death timer (s)].
     */
    @JvmField @Volatile var deathHook: java.util.function.Consumer<IntArray>? = null
    /** Tests: every minute, the game time, then each hero's shown level and its power level (10 + 10 values). */
    @JvmField @Volatile var levelHook: java.util.function.Consumer<IntArray>? = null
    /**
     * Wild Rift's published death timers (patch 4.2): 4-15 s in the first three minutes, then 15-20, 20-24, 24-28, 28-33,
     * 33-40, 40-46 and 46-52 s in each two-minute window to 17:00 (start of each window here, rising to the next);
     * later, 2.5 s a minute more up to 65 s.
     */
    private val WR_RESPAWN = doubleArrayOf(0.0, 4.0, 3.0, 15.0, 5.0, 20.0, 7.0, 24.0, 9.0, 28.0, 11.0, 33.0, 13.0, 40.0, 15.0, 46.0, 17.0, 52.0)
    fun wildRiftRespawn(m: Double): Double {
        val a = WR_RESPAWN
        if (m >= a[a.size - 2]) return min(65.0, a[a.size - 1] + (m - a[a.size - 2]) * 2.5)
        var i = 0
        while (i + 2 < a.size && a[i + 2] <= m) i += 2
        val t = (m - a[i]) / (a[i + 2] - a[i])
        return a[i + 1] + (a[i + 3] - a[i + 1]) * t
    }
    /**
     * Wild Rift with the champion's level: until 12:00 the timer is 10 % longer for each level above the game's average
     * level and 10 % shorter for each level below, at most 15 % either way (patch 3.1a lowered that cap from 25 %; the
     * 10 % a level and the 12 minutes are as players have measured them, not published).
     */
    fun wildRiftRespawn(m: Double, level: Int, avgLevel: Double): Double =
        wildRiftRespawn(m) * (if (m < 12.0) 1.0 + (0.10 * (level - avgLevel)).coerceIn(-0.15, 0.15) else 1.0)

    /** League of Legends' base respawn wait by champion level 1-18, seconds (the LoL wiki's Death page). */
    private val LOL_BRW = doubleArrayOf(10.0, 10.0, 12.0, 12.0, 14.0, 16.0, 20.0, 25.0, 28.0, 32.5, 35.0, 37.5, 40.0, 42.5, 45.0, 47.5, 50.0, 52.5)
    /**
     * LoL's time increase factor: nothing before 15:00, then every 30 s +0.425 % to 30:00 (12.75 %), +0.30 % to 45:00
     * (21.75 %) and +1.45 % to 55:00, at most 50 %.
     */
    fun lolTimeFactor(m: Double): Double = when {
        m < 15.0 -> 0.0
        m < 30.0 -> ceil(2 * (m - 15)) * 0.00425
        m < 45.0 -> 0.1275 + ceil(2 * (m - 30)) * 0.0030
        else -> 0.2175 + ceil(2 * (m - 45)) * 0.0145
    }.coerceAtMost(0.5)
    /** LoL: the level's base wait stretched by the time factor (level 18 at 55 minutes: 52.5 × 1.5 = 78.75 s). */
    fun lolRespawn(level: Int, m: Double): Double = LOL_BRW[level.coerceIn(1, 18) - 1] * (1 + lolTimeFactor(m))

    /**
     * Dota 2's respawn time by hero level, seconds: levels 1-5 from patch 7.24 (12/15/18/21/24), levels 6-25 from 7.13
     * (26 to 100); 100 s from level 25. Dota has no time factor: the clock counts only through the levels.
     */
    private val DOTA_RESPAWN = intArrayOf(12, 15, 18, 21, 24, 26, 28, 30, 32, 34, 36, 44, 46, 48, 50, 52, 54, 65, 70, 75, 80, 85, 90, 95, 100)
    fun dotaRespawn(level: Int): Double = DOTA_RESPAWN[level.coerceIn(1, 25) - 1].toDouble()

    /**
     * MLBB and Honor of Kings publish no tables; players describe timers that grow with the hero's level and the game
     * time, past a minute in long games. Here a base by level (6 s at level 1 to 42.5 s at 15), and after 15:00 4 % more a
     * minute, at most 60 % (68 s). A hero on the usual levelling pace gets about what the previous game-time formula gave
     * (6 + 2.25 s a minute: 28 s at 10 minutes, 40 s at 15, 51 s at 20); a hero ahead in levels waits longer, one behind
     * less. (Before that formula: 6 + 1.45 s a minute, which made a death cost little and let a losing team trade evenly.)
     */
    private val MOBILE_BASE = doubleArrayOf(6.0, 7.5, 9.0, 10.5, 12.5, 14.5, 17.0, 19.5, 22.0, 25.0, 28.5, 32.0, 35.5, 39.0, 42.5)
    fun mobileRespawn(level: Int, m: Double): Double = MOBILE_BASE[level.coerceIn(1, 15) - 1] * (1 + (0.04 * (m - 15)).coerceIn(0.0, 0.6))

    /** A hero's death timer in whole seconds (rounded up, as the games show it). */
    fun respawnSeconds(titleId: String, level: Int, m: Double, avgLevel: Double): Int = ceil(when (titleId) {
        "lol" -> lolRespawn(level, m)
        "dota2" -> dotaRespawn(level)
        "wildrift" -> wildRiftRespawn(m, level, avgLevel)
        else -> mobileRespawn(level, m)
    } - 1e-9).toInt()
    /** Title rules that differ between the five MOBAs (approximate values where marked in docs). */
    class Rules(
        val ms: Float, val firstWave: Int, val waveSize: Int, val recall: Int, val cap: Int, val capMin: Double, val vision: Float,
        val towerHp: Float, val coreHp: Float, val towerDps: Float, val campRespawn: Int, val ultLevels: IntArray, val smite: Boolean,
        val courier: Boolean, val ultCdScale: Float, val killMul: Double, val paceMul: Double, val skill: Float = 1f,
        /** Extra power advantage a team wants before committing to a fight (LoL teams fight less often). */
        val caution: Float = 0f,
        /** After laning: extra edge wanted for a skirmish away from objectives (back line ×1.6). */
        val lateCaution: Float = 0.38f,
        /** After laning: health share at which carries, mages and supports leave a losing fight. */
        val backFlee: Float = 0.4f,
        /** After laning: target value of a carry with its front line between him and the attacker. */
        val peel: Float = 0.45f,
        /** Laning: health lead (share) at which a solo laner goes all in. */
        val soloAllIn: Float = 0.3f,
        /** Laning: where a melee solo laner stands against his wave (share of the lane; negative = ahead of it). */
        val soloStance: Float = -0.04f,
        /** Damage taken by a hero caught alone by two or more enemies (no peel, chained crowd control, ignite). */
        val pickMul: Float = 1.8f,
        /** The same in the laning phase (a gank: the jungler's crowd control, flash and ignite on a lone laner). */
        val gankMul: Float = 1.8f,
        /** Damage between heroes at the start of the game, fading to 1 at the end of laning. */
        val earlyDmg: Float = 1.2f,
        /** After laning: of five 40-second spells, how many the top / EXP laner spends with the team (the rest split-pushing). */
        val topGroup: Int = 3,
        /** After laning: health share at which tanks and bruisers leave a fight. */
        val frontFlee: Float = 0.14f,
        /** After laning: skill shots miss carries and mages behind their front line more often. */
        val backDodge: Float = 0.08f,
        /** After laning: share of non-assassin damage that reaches a carry, mage or support. */
        val backGuard: Float = 0.78f,
        /**
         * Minutes of a solo laner's experience to the level cap for the level shown (and the death timer): set so the
         * shown levels follow pro games (LoL about 10 at 15 minutes and 15 at 30; MLBB 10-11 at 10 minutes and 15 by
         * 20; Dota 2's mid about 22 at 30 minutes). [capMin] stays the pace of the class power curves.
         */
        val showMin: Double = capMin,
        /** Share of that experience a support gets (shown level only): supports trail their team by one to two levels. */
        val supportXp: Double = 1.0,
        /** Dota 2's position 4 (the roaming support). */
        val pos4Xp: Double = 1.0,
        /** MLBB and Honor of Kings allow purchases in lane without waiting for a courier. */
        val shopAnywhere: Boolean = false,
        /**
         * Share of the damage that reaches a support after laning, where supports stand in front of their carries (LoL, Wild
         * Rift): engage supports open the fight like any tank, enchanters step in to save the carry. With the back line's
         * cover they died least of all (1.8 a game against the bot carry's 2.4, in pro play about 2.8 against 2) and took 18
         * of the first 20 places by KDA. LoL over a season (KdaTest): 1.0 still gave them the best KDA of all (3.14, 12 of the
         * first 20), 1.2 puts them between top laners and junglers as in real seasons, 1.6 last (2.20). 0: like the rest of
         * the back line.
         */
        val supportGuard: Float = 0f,
        /**
         * What a gold lead is worth in a fight beyond the items it buys (the exponent of the teams' gold ratio): the leading team also holds the vision, the
         * better ground and the cooldowns. Without it the winners of a professional-level game died 0.65-0.71 times as often as the losers; real
         * leagues sit near 0.5.
         */
        val leadWeight: Float = 0f,
        /** Laning: health share at which a laner walks out of an even fight. */
        val laneFlee: Float = 0.4f,
        /** The most a gold lead can count for in a fight (the leader's damage up to this much higher, see [leadWeight]). */
        val leadCap: Float = 1.67f,
        /**
         * How much a team far behind keeps to its own ground after laning: its laners wait near their towers for the wave, and it takes no fight away from
         * them (0: plays on as if nothing had happened). Without it the side that was losing was hunted down one by one in its own half: in 14.5 % of
         * LoL's games one team had twenty kills more than the other, and in 4.8 % somebody died ten times. In 211 professional games of 2024 and 2025 it was
         * 7.6 % and 1.9 %.
         */
        val careful: Float = 0f,
        /** The gold for a kill falls by this much for every death the victim has beyond their kills and one more (LoL pays 100 instead of 300 in the end). */
        val feedCut: Float = 0f,
        /** From the third death on each makes a player this much harder to catch, down to [safeFloor] (the others step up). */
        val safer: Float = 0.85f,
        val safeFloor: Float = 0.55f,
        /** Laning: how much of a target's health a lane expects to burst when it goes for the kill (1: exactly what the numbers say; above: it takes the chance). */
        val laneKill: Float = 1f,
        /** Laning: health lead at which a lane of two goes all in (0: only solo lanes do). */
        val duoAllIn: Float = 0f,
    )
    /**
     * Minutes of an average player's income that a typical finished item costs. Builds come together much sooner in the mobile MOBAs (four to five items after
     * a quarter of an hour), and a League of Legends player finishes four and boots in half an hour. The quick model counts items by the same clock.
     */
    fun itemMinutes(titleId: String): Float = dial("ITEMS", 1f) * when (titleId) { "mlbb", "hok" -> 2.2f; "wildrift" -> 2.3f; "lol" -> 3.8f; else -> 4.2f }
    /** A rule tried out from outside (tuning only): UEM_DIAL_<name>. */
    fun dial(name: String, value: Float) = System.getenv("UEM_DIAL_$name")?.toFloatOrNull() ?: value
    /** Health share a hero needs to stand in a tower's fire on purpose (see MobaSim.keepClear). */
    const val TANK_HEALTH = 0.65f
    @JvmField var SUP_GUARD = System.getenv("UEM_SUP_GUARD")?.toFloatOrNull() ?: -1f

    val RULES = mapOf(
        // MLBB front lines can finish defensive items without leaving lane. Let them screen the
        // back line a little better after laning, while assassins still bypass that protection.
        "mlbb" to Rules(27f, 25, 4, 6, 15, 16.0, 85f, 3000f, 4800f, 260f, 70, intArrayOf(4, 8, 12), true, false, 1f, 1.0, 1.8, 1f, 0.05f, lateCaution = 0.22f, backGuard = 0.80f, soloAllIn = 0.26f, soloStance = -0.075f, topGroup = 2, showMin = 10.0, supportXp = 0.8, shopAnywhere = true, leadWeight = 0.3f, leadCap = 1.4f, careful = 1f, feedCut = 0.12f, safer = 0.8f, safeFloor = 0.4f),
        "wildrift" to Rules(26f, 30, 5, 5, 15, 17.0, 80f, 2900f, 4400f, 270f, 90, intArrayOf(5, 9, 13), true, false, 1f, 1.0, 2.0, 1f, 0.05f, lateCaution = 0.22f, backGuard = 0.86f, soloStance = -0.06f, topGroup = 2, showMin = 11.5, supportXp = 0.85, supportGuard = 1f, laneFlee = 0.35f, laneKill = 1.2f, leadWeight = 0.05f, leadCap = 1.25f, careful = 1f, feedCut = 0.12f, safer = 0.8f, safeFloor = 0.4f),
        // HoK's structures: more health since 22 Dec 2026 (teams now finish a base they have opened, and mismatches
        // ended after 12.5 minutes on average; pro games take 15-17).
        "hok" to Rules(27f, 30, 4, 6, 15, 16.0, 85f, 4150f, 6750f, 260f, 75, intArrayOf(4, 8, 12), true, false, 1f, 1.2, 2.6, 1f, 0.12f, lateCaution = 0.12f, backGuard = 0.9f, peel = 0.3f, soloAllIn = 0.2f, soloStance = -0.1f, topGroup = 2, showMin = 9.5, supportXp = 0.8, shopAnywhere = true, leadWeight = 0.3f, laneFlee = 0.35f, laneKill = 1.2f, leadCap = 1.4f, careful = 0.7f, feedCut = 0.12f, safer = 0.8f, safeFloor = 0.4f),
        "lol" to Rules(22f, 65, 6, 8, 18, 34.0, 80f, 4700f, 6050f, 300f, 120, intArrayOf(6, 11, 16), true, false, 1f, 0.8, 2.0, 1f, 0.42f, showMin = 18.5, supportXp = 0.8, supportGuard = 1.2f, earlyDmg = 1.5f, laneFlee = 0.34f, laneKill = 1.15f, leadWeight = 0.6f, leadCap = 1.4f, careful = 1.2f, feedCut = 0.12f, safer = 0.75f, safeFloor = 0.3f),
        "dota2" to Rules(20f, 0, 4, 0, 30, 50.0, 100f, 4700f, 6400f, 290f, 60, intArrayOf(6, 12, 18), false, true, 1f, 1.4, 1.3, 2.3f, lateCaution = 0.15f, backGuard = 0.9f, showMin = 37.0, supportXp = 0.6, pos4Xp = 0.75, earlyDmg = 2.2f, laneFlee = 0.22f, laneKill = 1.5f, duoAllIn = 0.15f, careful = 0.7f, feedCut = 0.08f, safer = 0.8f, safeFloor = 0.4f),
    )

    /**
     * How much the players' ratings count, per game (overrides Rules.skill): the stronger team wins more often, never
     * always. Tuned with QuickCalibrationTest (the favourite's game-win rate by strength gap, Dota 2 as the reference).
     */
    val SKILL = HashMap(mapOf("lol" to 2.3f, "mlbb" to 1.6f, "hok" to 2.2f, "wildrift" to 2.3f, "dota2" to 2.6f))

    /** Section timings for profiling (off unless a test turns it on; single-threaded use only). */
    @JvmField var profile = false
    val prof = LongArray(8)
    val PROF_NAMES = listOf("waves", "objectives spawn", "plan", "vision", "heroes", "structures", "objectives", "fights")

    /** Match rules for the engine: coach comms allowed, and each side's head coach (0..100). */
    class Opts(val coachComms: Boolean = false, val coachQ: DoubleArray = doubleArrayOf(50.0, 50.0), val world: dev.uem.em.model.World? = null,
               /** Coach calls in a live game: (second, map side, call). Each holds for [CALL_SECONDS] from its second; nothing before it changes. */
               val calls: List<Triple<Int, Int, String>> = emptyList())

    /** How long a coach call holds. */
    const val CALL_SECONDS = 150
    /**
     * How far a fountain reaches (map units of 1000; every core is 92-113 from its own). Its team heals there, nobody is
     * followed into it and it shoots enemies who stray in. Until 22 Dec 2026 a team that won a fight in the enemy base
     * chased into the fountain and stayed: the losers healed or died again on every respawn (3/46/2 and 42/2/13 in one
     * game) and nobody touched the core until the time cap.
     */
    const val FOUNTAIN = 60f
    /**
     * Seconds two teams face each other over an objective before one of them has to act (see MobaSim.standOff): it goes in,
     * or the weaker side gives the objective up. LoL teams want a clear edge before they fight at an objective, so two
     * even teams waited at Baron from minute 20 to the 70-minute cap (9% of the full engine's LoL games).
     */
    const val STAND_OFF = 24
    /** The calls a coach can make during a live MOBA game, with what each changes. */
    val CALLS = listOf(
        "safe" to "Play safe: no fights without a clear edge, no dives, objectives only when ahead",
        "fight" to "Force a fight: group up and take fights even when it is close",
        "objective" to "Play for objectives: group on the next dragon / turtle / lord / Roshan and contest",
        "split" to "Split-push: put pressure on the weakest side lane",
        "end" to "Go for the end: push down the lane and dive the base with the numbers you have",
    )

    fun simulate(t: TitleDef, teams: List<TeamCtx>, comp: Array<CompEval>, rng: Rng, patch: Patch? = null, rec: Recorder? = null, opts: Opts = Opts()): GameOutcome =
        MobaSim(t, teams, comp, rng, patch, rec, opts).run()

    /** Map lane id for a title lane index (Dota 2 safe lanes are on opposite sides). */
    fun laneId(t: TitleDef, engineLane: Int, side: Int): String = when {
        engineLane == 1 -> "mid"
        t.id == "dota2" -> if ((engineLane == 0) == (side == 0)) "bot" else "top"
        engineLane == 0 -> "top"
        else -> "bot"
    }

    fun packPos(x: Float, y: Float) = (x.roundToInt().coerceIn(0, 1023) shl 10) or y.roundToInt().coerceIn(0, 1023)
    fun unpackX(p: Int) = ((p shr 10) and 1023).toFloat()
    fun unpackY(p: Int) = (p and 1023).toFloat()

    /** A position sample of one hero: x, y, HP %, and flags (1 dead, 2 crowd-controlled, 4 recalling, 8 stealthed). */
    fun packUnit(x: Float, y: Float, hpPct: Int, flags: Int) = (x.roundToInt().coerceIn(0, 1023)) or (y.roundToInt().coerceIn(0, 1023) shl 10) or (hpPct.coerceIn(0, 100) shl 20) or (flags shl 27)
    fun unitX(v: Int) = (v and 1023).toFloat()
    fun unitY(v: Int) = ((v shr 10) and 1023).toFloat()
    fun unitHp(v: Int) = (v shr 20) and 127
    fun unitFlags(v: Int) = (v shr 27) and 15
    /** A lane-wave sample: front (0..1000 along the lane from blue's base), minion count, super minions. */
    fun packWave(front: Float, count: Int, sup: Boolean) = (front * 1000).roundToInt().coerceIn(0, 1000) or (count.coerceIn(0, 63) shl 10) or (if (sup) 1 shl 16 else 0)
    const val SAMPLE_STEP = 2

    /** Tuning aid: called once a minute with a summary of every hero (null in the game). */
    @Volatile var debug: ((String) -> Unit)? = null
}

// Objective stats (titles.Neutrals keys) as indices of the per-hero / per-team arrays.
private const val AD = 0; private const val AP = 1; private const val ARM = 2; private const val MRS = 3; private const val REGEN = 4
private const val MSP = 5; private const val SLOWRES = 6; private const val HASTE = 7; private const val ASP = 8; private const val TEN = 9
private const val HEALP = 10; private const val DRS = 11; private const val DMGP = 12; private const val EXEC = 13; private const val STRUCT = 14
private const val LOWHP = 15; private const val SHARD = 16; private const val HPP = 17; private const val PENR = 18; private const val NS = 19
private val STAT_INDEX = mapOf("ad" to AD, "ap" to AP, "armor" to ARM, "mr" to MRS, "regen" to REGEN, "ms" to MSP, "slowres" to SLOWRES, "haste" to HASTE,
    "as" to ASP, "tenacity" to TEN, "heal" to HEALP, "dr" to DRS, "dmg" to DMGP, "execute" to EXEC, "struct" to STRUCT, "lowhp" to LOWHP, "shard" to SHARD, "hp" to HPP, "pen" to PENR)

/** A timed objective buff on one hero. */
private class HBuff(val id: String, val v: FloatArray, val until: Int, val endsOnDeath: Boolean)

/** A resistance share raised by a percentage of the underlying armour / magic resistance. */
private fun boostRes(r: Float, pct: Float): Float { val a = r / (1f - r).coerceAtLeast(0.05f) * (1f + pct); return (a / (1f + a)).coerceIn(0f, 0.75f) }

private class MobaSim(val t: TitleDef, val teams: List<TeamCtx>, val comp: Array<CompEval>, val rng: Rng, val patch: Patch?, val rec: Recorder?, val opts: MobaEngine.Opts = MobaEngine.Opts()) {
    /** Coach comms: three 45-second calls per game when the rules allow them. */
    val commsLeft = IntArray(2) { if (opts.coachComms) 3 else 0 }
    val commsUntil = IntArray(2)
    val commsMul = FloatArray(2) { 1.03f + 0.05f * (opts.coachQ.getOrElse(it) { 50.0 } / 100).toFloat() }
    val cfg = t.moba!!
    val R = MobaEngine.RULES[t.id] ?: MobaEngine.RULES["lol"]!!
    val map = MobaMap.of(t.id)
    val book = StatBook(teams, t)
    val K = book.idx("k"); val D = book.idx("d"); val A = book.idx("a"); val GOLD = book.idx("gold"); val CS = book.idx("cs"); val DMG = book.idx("dmg")
    val TAKEN = book.idx("taken"); val HEAL = book.idx("heal"); val VISION = book.idx("vision"); val OBJ = book.idx("obj"); val TOWERS = book.idx("towers"); val DN = book.idx("dn"); val BB = book.idx("bb")
    val ev = rec?.events
    /** Fight pacing: hero damage is scaled so that fights last several seconds, not one. */
    val DMG_PACE = 0.5f * R.killMul.toFloat()
    val laneEndS by lazy { (cfg.laneEnd * 60).toInt() }
    /** Simulation step in seconds (cooldowns, crowd control and timers stay in exact seconds). */
    val DT = 2
    val DTF = DT.toFloat()
    var tick = 0
    var nextWave = 0

    // ------------------------------------------------------------------------------------ heroes
    inner class Hero(val side: Int, val idx: Int, val pc: PlayerCtx) {
        val gi = side * 5 + idx
        val kit = Abilities.kit(pc.charId, pc.char)
        val acts = kit.actives
        val cdReady = FloatArray(4)
        val lane: Int = cfg.lanes.indexOfFirst { pc.roleId in it.second } // title lane index, -1 jungle/roam
        val jungler = pc.roleId in cfg.junglers && (lane < 0 || t.id == "dota2")
        val duoSecond = lane >= 0 && cfg.lanes[lane].second.size > 1 && cfg.lanes[lane].second.indexOf(pc.roleId) == 1
        val laneMap: String = if (lane >= 0) MobaEngine.laneId(t, lane, side) else "mid"
        val cls = (pc.char?.cls ?: "").lowercase()
        val tank = MobaEngine.RX_TANK.containsMatchIn(cls)
        val marksman = MobaEngine.RX_MARKSMAN.containsMatchIn(cls) || pc.role.isCarry
        val mage = MobaEngine.RX_MAGE.containsMatchIn(cls)
        val assassin = "assassin" in cls
        val supportCls = MobaEngine.RX_SUPPORT.containsMatchIn(cls) || pc.role.isSupport
        /**
         * What the hero is, wherever it plays (a mage at support is a mage, a tank in mid a tank): kills follow it. A hero
         * with a damage dealer's second class plays it in the bot-side carry lane ([dev.uem.em.titles.RoleMeta.playFamily]).
         */
        val family = dev.uem.em.titles.RoleMeta.playFamily(pc.char, pc.roleId)
        /** Tanks and enchanters leave kills to their damage dealers. */
        val giver = family == "tank" || family == "support"
        /**
         * How much more readily it leaves the last hit to a damage dealer: tanks and enchanters most; a damage dealer
         * played at support half as much (a support feeds the carries whatever it plays, but a mage there keeps more).
         */
        val giveMul: Float = (MobaEngine.GIVE[t.id] ?: 1f).let { g -> if (giver) g else if (pc.role.isSupport) 1f + (g - 1f) * 0.5f else 1f }
        val range = kit.basicRange.coerceIn(10f, 50f)
        val meta = 1f + ((patch?.charMeta?.get(pc.charId ?: "") ?: 0.0) * 0.008).toFloat()
        fun ph(p: Phase) = pc.phase[p.ordinal].toFloat()
        fun z(p: Phase) = ((ph(p) - 68f) / 14f * (MobaEngine.SKILL[t.id] ?: R.skill)).coerceIn(-3f, 3f)
        // Execution from the player's ratings (each mechanic reads one phase).
        val aim = 0.72f + 0.10f * z(Phase.SKIRMISH)
        val fightIq = 1f + 0.08f * z(Phase.TEAMFIGHT)
        var laning = 0.72f + 0.11f * z(Phase.LANING)
        /** Matchup edge against each enemy hero (index gi): damage multiplier from counters on this patch. */
        val vs = FloatArray(10) { 1f }
        /** Mechanical execution: damage actually landed from attacks and combos. */
        val execution = 1f + 0.07f * z(Phase.SKIRMISH) + 0.04f * z(Phase.TEAMFIGHT)
        val clutch = z(Phase.CLUTCH)
        val jungleSkill = 1f + 0.08f * z(Phase.JUNGLE)
        val visionSkill = 1f + 0.12f * z(Phase.VISION)
        val farmWeight = if (t.id=="dota2") DotaCalls.weight(teams[side].calls["farm${idx+1}"]) else 1f
        var econ = 1f + 0.04f * z(Phase.ECONOMY)
        /** Position (top / jungle / mid / bot / support) for the role metas. */
        val pos = dev.uem.em.titles.RoleMeta.pos(pc.roleId)
        /** How readily the team lets this hero take a kill it helped with (the meta's carry: 1). */
        var killPrio = 0.5f
        /** The item this hero is saving for (re-chosen every 30 s of game time or after a purchase). */
        var nextItem: dev.uem.em.titles.ItemDef? = null; var nextAt = -999
        /** Per-position calibration of damage taken (deaths about even across positions). */
        var takenMul = 1f
        /** The calibration before this game's deaths: a player who keeps dying plays safer (see [die]). */
        var takenBase = 1f
        val survive = 0.04f * z(Phase.SURVIVAL)

        var x = 0f; var y = 0f
        var hp = 1f; var maxHp = 1f
        var mana = 1f; var maxMana = 1f
        var gold = 0f; var spent = 0f; var earned = 0f
        var items = 0
        /** The level shown (scoreboard, replays) and the one the death timer reads: the game's real experience curve. */
        var xp = 0.0
        var level = 1
        /** The class power curves' level: the engine's own pace, the same for every position (what fights use). */
        var pxp = 0.0
        var plevel = 1
        var deadUntil = 0
        var stunUntil = 0f; var rootUntil = 0f; var silenceUntil = 0f; var slowUntil = 0f; var slowPct = 0f
        var shield = 0f; var shieldUntil = 0f; var stealthUntil = 0f; var immuneUntil = 0f; var reduceUntil = 0f; var reducePct = 0f
        var asUntil = 0f; var asPct = 0f; var msUntil = 0f; var msPct = 0f; var revealUntil = 0f
        var dotDps = 0f; var dotUntil = 0f; var dotBy = -1
        var flashReady = 0f; var smiteReady = 0f; var bbReady = 0f; var bkbReady = 0f; var tpReady = 0f
        /** Summoner / battle spells taken into the game and when each is ready again. */
        var spells: List<dev.uem.em.titles.SpellDef> = emptyList()
        val spellReady = FloatArray(2)
        /** Exhausted / weakened: this hero's damage is reduced until then. */
        var weakUntil = 0f
        /** The slot of a ready spell with this effect, or -1. */
        fun spellOf(effect: String): Int { for (i in spells.indices) if (spells[i].effect == effect && spellReady[i] <= nowF) return i; return -1 }
        var recallUntil = 0; var lastCombat = -99; var lastHitBy = -1; var engagedAt = 0
        /** Last second this hero was in its base (where it buys items, unless the title has a courier). */
        var baseAt = 0
        /** Last second an enemy tower shot this hero. */
        var towerAt = -99
        val dmgBy = IntArray(10) { -99 } // last time each enemy (gi) damaged or controlled this hero
        var targetX = 0f; var targetY = 0f
        var task = 0 // 0 lane, 1 jungle, 2 group, 3 objective, 4 recall, 5 roam/gank
        /** A collapse on an isolated enemy (after the laning phase): who and until when. */
        var huntTarget = -1; var huntUntil = 0
        /** Catching a side wave while the team sieges elsewhere: which lane and until when. */
        var catchLane = -1; var catchUntil = 0
        var focus = -1
        var camp = -1
        var aegis = false
        /** Alone and hit by two or more enemies (no one to peel, CC chained): picks finish such a hero. */
        var caught = false
        /** When this hero's gank / collapse opener (gap closer, crowd control) is ready again. */
        var openReady = 0f
        var huntedAt = -999
        /** Dota 2 Roshan drops held: an emergency full heal, a cooldown reset. */
        var cheese = false; var refresher = false
        /** Timed objective buffs on this hero (Baron, Elder, Turtle's Blessing...) and their summed stats. */
        val hbuffs = ArrayList<HBuff>()
        val tb = FloatArray(NS)
        /** An objective stat for this hero: the team's permanent ones (drakes, souls) plus its timed ones. */
        fun st(k: Int): Float = tPerm[side][k] + tb[k] + rs[k]
        /** Runes / emblems / arcana / talents: this hero's page and its stats for the whole game. */
        var runePage: dev.uem.em.titles.RunePage? = null
        val rs = FloatArray(NS)
        fun retally() { tb.fill(0f); for (b in hbuffs) for (i in 0 until NS) tb[i] += b.v[i] }
        var visible = false
        /** When this hero last came out of the fog (a gank from the fog is seen late). */
        var visSince = 0
        var kills = 0; var deaths = 0
        fun alive(now: Int) = deadUntil <= now
        fun cc(now: Float) = now < stunUntil
        fun hpPct() = hp / maxHp
        var atkV = 0f; var asV = 0f; var apV = 0f; var resV = 0f; var powV = 0f
        // Items: the inventory, the build it follows and the summed item units (see titles.Items).
        val inv = ArrayList<dev.uem.em.titles.ItemDef>()
        /** Share of this hero's ability damage that is magic (its kit), basic attacks counted as physical for marksmen. */
        val magicShare: Double = run {
            var mg = 0.0; var all = 0.0
            for (a in acts) for (f in a.fx) if (f.k == Abilities.DMG && f.dmgType != 2) { all += f.p.toDouble(); if (f.dmgType == 1) mg += f.p.toDouble() }
            if (MobaEngine.RX_MARKSMAN.containsMatchIn((pc.char?.cls ?: "").lowercase()) || pc.role.isCarry) all += maxOf(1.0, all * 0.6)
            if (all <= 0.0) (if (MobaEngine.RX_MAGE.containsMatchIn((pc.char?.cls ?: "").lowercase())) 1.0 else 0.0) else mg / all
        }
        var build: dev.uem.em.titles.Items.Profile? = null
        var sOffP = 0.0; var sOffM = 0.0; var sDef = 0.0; var sArm = 0.0; var sMr = 0.0; var sAs = 0.0; var sHaste = 0.0; var sMs = 0.0; var sLs = 0.0
        var resP = 0f; var resM = 0f
        /** Share of the target's armour / magic resistance ignored (penetration items, damage builds late). */
        var pen = 0f
        /** Expected offence / defence / attack speed per item for this class (the class power curves assume them). */
        private val expOff: Double get() = if (marksman) 1.0 else if (assassin || mage) 0.95 else if (tank) 0.2 else if (supportCls) 0.35 else 0.6
        private val expDef: Double get() = if (tank) 1.0 else if (supportCls) 0.5 else if (marksman) 0.12 else if (assassin || mage) 0.15 else 0.6
        fun ratio(have: Double, exp: Double, lo: Float, hi: Float): Float = if (inv.isEmpty()) 1f else (((have + 0.5) / (exp * inv.size + 0.5)).toFloat()).coerceIn(lo, hi)
        val physMain get() = magicShare < 0.5
        fun offPR() = if (inv.isEmpty()) 1f else ratio(sOffP, if (physMain) expOff else 0.2, 0.35f, 1.75f)
        fun offMR() = if (inv.isEmpty()) 1f else ratio(sOffM, if (!physMain) expOff else 0.2, 0.35f, 1.75f)
        fun defR() = ratio(sDef, expDef, 0.4f, 1.9f)
        fun asR() = ratio(sAs, if (marksman) 0.6 else 0.15, 0.5f, 1.6f)
        fun resistFor(type: Int): Float = if (type == 1) resM else resP
        /** Recompute combat stats (once per tick). */
        /** Item count with diminishing returns (a gold lead helps, but less and less). */
        private var ieItems = -1
        private var penItems = -1
        private var ieV = 0f
        val itemsEff: Float get() { if (items != ieItems) { ieItems = items; ieV = Math.pow(items.toDouble(), MobaEngine.ITEM_EXP).toFloat() }; return ieV }
        fun refresh() {
            val baseRes = (if (tank) 0.3f else if (assassin || mage || marksman) 0.14f else 0.2f) + 0.006f * plevel
            if (inv.isEmpty()) { resP = (baseRes + 0.025f * items).coerceAtMost(0.62f); resM = resP }
            else {
                // Item resistance follows the build (more for a tank build), split by armour / magic resistance bought.
                val itemRes = 0.025f * items * defR()
                val armShare = ((sArm + 0.3) / (sArm + sMr + 0.6)).toFloat()
                resP = (baseRes + itemRes * (2f * armShare).coerceIn(0.3f, 1.7f)).coerceAtMost(0.66f)
                resM = (baseRes + itemRes * (2f * (1f - armShare)).coerceIn(0.3f, 1.7f)).coerceAtMost(0.66f)
            }
            if (st(ARM) != 0f) resP = boostRes(resP, st(ARM))
            if (st(MRS) != 0f) resM = boostRes(resM, st(MRS))
            resV = (resP + resM) / 2f
            if (penItems != items) {
                penItems = items
                val penBought = inv.count { (it.stats["pen"] ?: 0.0) > 0.0 }
                pen = ((if (marksman || mage || assassin) 0.035f * items else 0.012f * items) + 0.09f * penBought + rs[PENR]).coerceAtMost(0.5f)
            }
            atkV = atkCalc(); asV = asCalc(); apV = apCalc()
            // How strong a hero looks in a fight: its damage, health and level; durability counts, but a
            // tank is not a damage threat twice its size (enemies kept away from tanky front-liners).
            powV = (atkV * asV * 1.4f + apV * 55f) * (0.35f + 0.65f * hpPct()) * (1f + 0.25f * plevel / R.cap) / (1f - resV * 0.55f)
        }
        fun power() = powV
        fun resist() = resV
        fun atk() = atkV
        fun attackSpeed() = asV
        fun apPower() = apV
        // Class power curves for a typical build of the class; the actual items scale the item part
        // (a full-damage fighter hits harder and is frailer, a tank build the reverse).
        fun atkCalc(): Float = ((if (marksman) 62f else if (assassin) 60f else if (tank) 42f else if (mage || supportCls) 38f else 56f) * (1f + 0.065f * (plevel - 1)) +
            itemsEff * (if (marksman) 34f else if (assassin) 26f else if (tank) 8f else if (mage || supportCls) 5f else 22f) * (if (physMain) offPR() else offPR().coerceAtMost(1f)) +
            (if (!physMain && inv.isNotEmpty()) itemsEff * 12f * (offPR() - 0.35f).coerceAtLeast(0f) else 0f)) * meta * buffDmg(side) * teamForm[side] * (1f + st(AD) + st(SHARD))
        fun asCalc(): Float = ((if (marksman) 0.85f else 0.72f) + items * (if (marksman) 0.07f else 0.025f) * asR()) * (1f + (if (asUntil > nowF) asPct else 0f) + st(ASP))
        fun apCalc(): Float = (1f + 0.07f * (plevel - 1)) * (1f + itemsEff * (if (mage) 0.34f else if (assassin) 0.24f else if (supportCls) 0.14f else if (tank) 0.08f else if (marksman) 0.1f else 0.15f) * offMR() +
            (if (physMain && inv.isNotEmpty()) itemsEff * 0.2f * (offMR() - 0.35f).coerceAtLeast(0f) else 0f)) * meta * buffDmg(side) * teamForm[side] * (1f + st(AP) + st(SHARD))
        fun baseHp(): Float = ((if (tank) 1000f else if (assassin) 720f else if (mage) 660f else if (marksman) 650f else if (supportCls) 700f else 840f) * (1f + 0.09f * (plevel - 1)) +
            items * (if (tank) 360f else if (assassin) 150f else if (mage) 130f else if (marksman) 120f else if (supportCls) 230f else 240f) * defR()) * meta * (1f + rs[HPP])
        fun speed(): Float {
            var s = R.ms * (if (slowUntil > nowF) 1f - slowPct * (1f - st(SLOWRES)).coerceAtLeast(0f) else 1f) * (if (msUntil > nowF) 1f + msPct else 1f) * (1f + 0.04f * sMs.toFloat().coerceAtMost(3f)) * (1f + st(MSP))
            // Ganks and collapses come out of the fog: the hunters close the gap a little faster.
            if (task == 5) s *= 1.12f
            if (rootUntil > nowF || stunUntil > nowF) s = 0f
            return s
        }
        fun rank(slot: Int): Int {
            val a = acts.getOrNull(slot) ?: return 0
            if (a.ult) return R.ultLevels.count { plevel >= it }
            val maxR = a.cd.size.coerceIn(1, 6)
            return ((plevel + (2 - slot)) * maxR / (R.cap * 0.75f)).toInt().coerceIn(if (plevel >= slot + 1) 1 else 0, maxR)
        }
    }

    val heroes: List<Hero> = (0..1).flatMap { s -> teams[s].players.mapIndexed { i, pc -> Hero(s, i, pc) } }.also { hs ->
        // Counters on this patch: a small damage edge in every fight, a laning edge against the lane opponent.
        if (patch != null) for (h in hs) for (e in hs) if (e.side != h.side) {
            val sc = Counters.score(t, patch, h.pc.charId ?: "", e.pc.charId ?: "").toFloat()
            h.vs[e.gi] = 1f + 0.07f * sc
            if (h.lane >= 0 && e.lane >= 0 && e.laneMap == h.laneMap && e.duoSecond == h.duoSecond) h.laning *= 1f + 0.06f * sc // same physical lane
        }
    }
    /** Box-score line of each hero (index gi), for direct stat updates. */
    val lineOf = arrayOfNulls<DoubleArray>(10).also { a -> for (h in heroes) a[h.gi] = book.lines.first { it.playerId == h.pc.p.id }.s }
    fun stat(h: Hero, k: Int, v: Double) { if (k >= 0) lineOf[h.gi]!![k] += v }
    val csShow = (MobaEngine.SHOW_CS[t.id] ?: 1f).toDouble()
    private val csPace = MobaEngine.CS_PACE[t.id] ?: 1000f
    /** Supports fight in front of their carries (Rules.supportGuard). */
    private val supFront = if (MobaEngine.SUP_GUARD >= 0f) MobaEngine.SUP_GUARD else R.supportGuard
    val goldShow = MobaEngine.showGold(t.id)
    val laneArr = Array(3) { map.lanes[map.laneIds[it]]!! }
    val bySide = arrayOf(heroes.filter { it.side == 0 }, heroes.filter { it.side == 1 })
    var now = 0
    var nowF = 0f
    var winner = -1

    // --------------------------------------------------------------------------- team state / buffs
    /** Permanent objective stats of each team (elemental drake stacks, souls, voidgrubs). */
    val tPerm = Array(2) { FloatArray(NS) }
    /** Kinds of neutral objectives (titles.Neutrals): what slaying each gives. */
    val neutrals = dev.uem.em.titles.Neutrals.of(opts.world, t.id)
    private val kindsBy = neutrals.groupBy { it.objId }
    /** A kind's code in replays (index in the title's kinds + 1; 0 = none). */
    fun kindCode(k: dev.uem.em.titles.NeutralDef?) = if (k == null) 0 else neutrals.indexOf(k) + 1
    fun kindsOf(objId: String): List<dev.uem.em.titles.NeutralDef> = kindsBy[objId] ?: emptyList()
    /** Elemental drakes: the kinds seen so far and the rift's element from the third drake on. */
    val drakeSeen = ArrayList<String>(); var riftKind: String? = null
    val soulTaken = BooleanArray(2)
    /** Elder after a soul (League of Legends rules: drakes with a soul and an Elder objective). */
    val soulGated by lazy { t.id == "lol" && kindsOf("drake").any { it.soulAt > 0 } && kindsOf("elder").isNotEmpty() }
    var objKills = HashMap<String, Int>()
    val spawnCount = HashMap<String, Int>()
    /** Objectives taken in order: code * 2 + side (kind code, 500 + objective index without a kind, 1000 + kind for a soul). */
    val objTakes = ArrayList<Int>()
    private val riverDuels = ArrayList<Int>()
    val stacks = Array(2) { HashMap<String, Int>() }
    val soul = FloatArray(2)
    val buffUntil = IntArray(2); val buffVal = FloatArray(2)
    val pushUntil = IntArray(2); val siegeUntil = IntArray(2)
    val executeUntil = IntArray(2)
    val kills = IntArray(2)
    val teamGold = FloatArray(2)
    /** Lane towers each side has lost (map control, [MobaEngine.MAP_TOWER]). */
    val towersLost = IntArray(2)
    val towerWeight = MobaEngine.towerWeight(t.id)
    /** Early-game numbers (see [Early]): every hero at the two marks (by hero index), and the game's firsts. */
    val marks = Early.marks(t.id)
    var markIdx = 0
    val markVals = IntArray(10 * Early.PER) { -1 }
    var fbTeam = -1; var fbAt = -1; var fbKiller = -1; var fbVictim = -1
    var ftTeam = -1; var ftAt = -1
    var foTeam = -1; var foAt = -1; var foCode = -1
    val sideBuff = floatArrayOf(1f, 1f)
    /** How sharp each team plays this minute (communication, focus): variance that lets games turn. */
    val teamForm = floatArrayOf(1f, 1f)
    /**
     * Each team's form on the day (a good or a bad game), drawn once per game; the minute-to-minute sharpness moves
     * around it. A swing of the size this had each minute (±7.5 %) outweighed a 10-15 % gold lead, so fights went back
     * and forth whatever the game's state and the eventual winners died almost as often as the losers.
     */
    // League's long games otherwise average away much of the teams' form.
    // Keep the same clutch modifier, caps and random draw count.
    val formDeviation = MobaEngine.DAY_FORM * (if (t.id == "lol") 1.5 else 1.0)
    val dayForm = FloatArray(2) { s -> (1.0 + rng.normal(0.0, formDeviation) * (1.2 - (teams[s].phase[Phase.CLUTCH.ordinal] - 60) / 100)).toFloat().coerceIn(0.88f, 1.12f) }
    fun buffDmg(side: Int) = sideBuff[side]
    fun computeBuff(side: Int): Float {
        var b = 1f + soul[side] + (if (buffUntil[side] > now) buffVal[side] else 0f) + (if (executeUntil[side] > now) 0.2f else 0f)
        for ((id, n) in stacks[side]) if (kindsOf(id).isEmpty()) cfg.objectives.firstOrNull { it.id == id }?.let { b += (n * it.value).toFloat() }
        val c = comp[side]
        val phaseT = (now / 60.0 / cfg.avgLength).coerceIn(0.0, 1.5)
        b *= (1 + ((c.prof("early") - 5) * (1 - phaseT) + (c.prof("scaling", "farm") - 5) * phaseT) * 0.01).toFloat()
        return b
    }

    // ------------------------------------------------------------------------------ structures
    inner class Struct(val s: MobaMap.Struct) {
        val laneIdx = if (s.lane != null) map.laneIds.indexOf(s.lane) else -1
        val f: Float = if (s.lane != null) map.lanes[s.lane]!!.fractionOf(s.x, s.y) else -1f
        var maxHp = when (s.kind) { "core" -> R.coreHp; "inhibitor", "barracks" -> R.towerHp * 0.8f; "base-tower" -> R.towerHp * 1.05f; else -> R.towerHp * (0.9f + 0.1f * s.tier) }
        var hp = maxHp
        var dead = false
        var deadAt = -1
        var lastPct = 100
        // The Nexus (LoL, Wild Rift) and the Ancient (Dota 2) do not attack; MLBB's and HoK's crystals do.
        val shoots = s.kind == "tower" || s.kind == "base-tower" || (s.kind == "core" && (t.id == "mlbb" || t.id == "hok"))
    }
    val structs = map.structs.map { Struct(it) }
    val laneStructs = Array(2) { side -> Array(3) { li -> structs.filter { it.s.team == side && it.laneIdx == li }.sortedBy { it.s.tier } } }
    val baseStructs = Array(2) { side -> structs.filter { it.s.team == side && it.s.lane == null && it.s.kind != "core" } }
    val cores = Array(2) { side -> structs.first { it.s.team == side && it.s.kind == "core" } }
    fun frontStruct(side: Int, li: Int) = laneStructs[side][li].firstOrNull { !it.dead }
    fun laneBroken(side: Int, li: Int) = laneStructs[side][li].all { it.dead }
    /** Standing structures that can be attacked (and that shoot): recomputed when one falls. */
    var active: List<Struct> = emptyList()
    fun refreshActive() { active = structs.filter { !it.dead && exposed(it) } }
    fun exposed(st: Struct): Boolean {
        val side = st.s.team
        return when {
            st.s.kind == "core" -> !st.dead && baseStructs[side].all { it.dead } && (0..2).any { laneBroken(side, it) }
            st.s.lane == null -> (0..2).any { laneBroken(side, it) }
            else -> frontStruct(side, st.laneIdx) === st
        }
    }

    // --------------------------------------------------------------------------------- waves
    /**
     * A minion packet walking a lane: position (0 = blue base, 1 = red base), minions, super minions, and each
     * minion's toughness (health and damage against normal minions; tougher super waves, see [MobaEngine.SUP_MODE]).
     */
    class Packet(var f: Float, var n: Float, val sup: Boolean, val hp: Float = 1f, val push: Float = 1f)
    val packets = Array(3) { Array(2) { ArrayList<Packet>() } }
    val minionHit = FloatArray(1) // reused
    val minionSpeed = 0.022f * (1000f / (map.lanes["mid"]?.length ?: 1000f)).coerceIn(0.6f, 1.6f) * (R.ms / 22f)
    /** Front packet per lane/side, cached once per tick after the waves move (index li * 2 + side). */
    val frontCache = arrayOfNulls<Packet>(6)
    fun cacheFronts() { for (li in 0..2) for (side in 0..1) frontCache[li * 2 + side] = findFront(li, side) }
    fun frontPacket(li: Int, side: Int): Packet? = frontCache[li * 2 + side]
    fun findFront(li: Int, side: Int): Packet? {
        val l = packets[li][side]
        var best: Packet? = null
        for (i in l.indices) { val p = l[i]; if (best == null || (if (side == 0) p.f > best.f else p.f < best.f)) best = p }
        return best
    }
    /** Where this side's lane presence is: its foremost minions, else its first standing tower. */
    fun laneFront(li: Int, side: Int): Float {
        frontPacket(li, side)?.let { return it.f }
        val st = frontStruct(side, li)
        return if (st != null) st.f + (if (side == 0) 0.04f else -0.04f) else if (side == 0) 0.06f else 0.94f
    }

    // ---------------------------------------------------------------------------- objectives
    /**
     * One objective instance at a pit. An objective with its own pits on each side (Dota 2 Wisdom
     * shrines, Tormentors) has one instance per pit; one that moves (Roshan between its two pits
     * with day and night) has one instance whose pit changes at each spawn.
     */
    inner class Obj(val o: Objective, val idx: Int, val k: Int, val pits: List<MobaMap.Pit>) {
        var pit = pits.firstOrNull() ?: map.pits.firstOrNull()
        var x = pit?.x ?: 500f; var y = pit?.y ?: 500f
        fun place() { if (pits.size > 1) { pit = pits[(now / 300) % pits.size]; x = pit!!.x; y = pit!!.y } }
        var alive = false
        var next = (o.spawn * 60 * (patch?.objRespawn(o.id)?.let { 1.0 } ?: 1.0)).toInt()
        val maxHp = when (o.kind) { "aegis" -> 9000f; "push" -> if (o.major) 11000f else 6000f; "execute" -> 12000f; "stack" -> 5200f; "siege" -> 3500f; "xp" -> 1f; else -> 4800f } * (1f + o.spawn.toFloat() / 60f)
        var hp = maxHp
        val dmgBy = FloatArray(2)
        val capture = o.kind == "xp"
        /** The kind spawned this time (an elemental drake's element), or null. */
        var kind: dev.uem.em.titles.NeutralDef? = null
    }
    val objs: List<Obj> = ArrayList<Obj>().also { list ->
        cfg.objectives.forEachIndexed { i, o ->
            val pits = map.pits.filter { o.id in it.objectives }
            val own = pits.filter { it.objectives.size == 1 }
            if (own.size >= 2) for (pt in own) list.add(Obj(o, i, list.size, listOf(pt)))
            else list.add(Obj(o, i, list.size, pits))
        }
    }

    // ---------------------------------------------------------------------------------- camps
    val campNext = IntArray(map.camps.size) { if (t.id == "dota2") 60 else 90 }
    val campHp = FloatArray(map.camps.size)
    val wards = ArrayList<FloatArray>() // x, y, side, until
    val wardsOn = MobaEngine.hasWards(t.id)

    // ---------------------------------------------------------------------------- recording
    fun ev(e: Ev) { ev?.add(e) }
    fun locCode(x: Float, y: Float): Int {
        for (o in objs) if (hypot(o.x - x, o.y - y) < 70f) return 10 + o.idx
        var best = 3; var bd = 55f
        for ((i, lid) in map.laneIds.withIndex()) {
            val l = map.lanes[lid] ?: continue
            val f = l.fractionOf(x, y)
            val d = hypot(l.x(f) - x, l.y(f) - y)
            if (d < bd) { bd = d; best = i }
        }
        return best
    }
    fun sample() {
        val r = rec ?: return
        for (h in heroes) {
            val flags = (if (!h.alive(now)) 1 else 0) or (if (h.cc(nowF) || h.rootUntil > nowF) 2 else 0) or (if (h.recallUntil > now) 4 else 0) or (if (h.stealthUntil > nowF) 8 else 0)
            r.pos.add(MobaEngine.packUnit(h.x, h.y, (h.hpPct() * 100).roundToInt(), flags))
        }
        for (li in 0..2) for (side in 0..1) {
            val p = frontPacket(li, side)
            val n = packets[li][side].sumOf { it.n.toDouble() }.toInt()
            r.pos.add(MobaEngine.packWave(p?.f ?: (if (side == 0) 0f else 1f), n, packets[li][side].any { it.sup }))
        }
    }
    fun snapshot(final: Boolean = false) {
        val r = rec ?: return
        val v = IntArray(heroes.size * 6)
        var k = 0
        for (h in heroes) {
            v[k++] = (h.earned * goldShow).roundToInt()
            v[k++] = book.value(h.pc.p.id, CS).roundToInt()
            v[k++] = h.level
            v[k++] = h.deadUntil
            v[k++] = (h.spent * goldShow / 100).roundToInt()
            v[k++] = h.acts.indexOfFirst { it.ult }.let { if (it < 0) 0 else max(0f, h.cdReady[it] - nowF).roundToInt() }
        }
        if (final) r.finalSnapshot(now, v) else r.snapshot(now, v)
    }

    // ------------------------------------------------------------------------------- helpers
    val tmp = FloatArray(2)
    fun dist(a: Hero, b: Hero) = hypot(a.x - b.x, a.y - b.y)
    fun fountain(side: Int) = map.fountains[side]
    /** Standing in [side]'s fountain. */
    fun inFountain(x: Float, y: Float, side: Int): Boolean { val f = map.fountains[side]; return abs(x - f[0]) < MobaEngine.FOUNTAIN && abs(y - f[1]) < MobaEngine.FOUNTAIN && hypot(x - f[0], y - f[1]) < MobaEngine.FOUNTAIN }
    fun laneXY(lane: String, f: Float, out: FloatArray) { val l = laneArr[laneIndex(lane)]; out[0] = l.x(f); out[1] = l.y(f) }
    fun laneIndex(lane: String) = when (lane) { "top" -> 0; "mid" -> 1; else -> 2 }
    fun gpmPerSec() = (cfg.gpm / 60.0).toFloat()
    /** Siege escalation in very long games (stalemates end): minions hit structures harder. */
    fun overtime(): Float {
        // League waves scale into late sieges from minute 25. Still requires a real
        // wave at the enemy structure, with the usual cap. Early pushes are unchanged.
        val start = if (t.id == "lol") 25f else cfg.avgLength.toFloat() * 1.4f
        return (1f + ((now / 60f - start) / 5f).coerceAtLeast(0f)).coerceAtMost(4f)
    }
    fun addGold(h: Hero, g: Float) { val v = g * h.econ; h.gold += v; h.earned += v }
    /** Average shown level per side (refreshed each step; Wild Rift's death timer reads it). */
    val avgLevel = DoubleArray(2) { 1.0 }
    /** Average power level per side, for catch-up experience. */
    val avgPLevel = DoubleArray(2) { 1.0 }
    /** A position's share of the experience in the shown level (supports trail; see [Rules.supportXp]). */
    fun xpShare(h: Hero): Double = when {
        t.id == "dota2" -> if (h.pc.roleId == "pos5") R.supportXp else if (h.pc.roleId == "pos4") R.pos4Xp else 1.0
        h.pos == dev.uem.em.titles.RoleMeta.SUPPORT -> R.supportXp
        else -> 1.0
    }
    private fun levelFor(xp: Double, capMin: Double) = (1 + (R.cap - 1) * Math.pow(min(1.0, xp / capMin), 0.72)).toInt().coerceIn(1, R.cap)
    fun addXp(h: Hero, minutes: Double) {
        if (!h.alive(now)) return
        val gain = minutes * (1.0 + MobaEngine.CATCHUP_XP * (avgPLevel[1 - h.side] - h.plevel).coerceIn(0.0, 4.0))
        h.pxp += gain
        h.xp += gain * xpShare(h)
        val nl = levelFor(h.xp, R.showMin)
        if (nl > h.level) h.level = nl
        val np = levelFor(h.pxp, R.capMin)
        if (np > h.plevel) {
            val frac = h.hpPct()
            h.plevel = np
            h.maxHp = h.baseHp(); h.hp = h.maxHp * frac
            h.maxMana = 300f + 40f * h.plevel
        }
    }

    private val earlyDmg = MobaEngine.dial("EARLY", R.earlyDmg)
    private val laneFlee = MobaEngine.dial("FLEE", R.laneFlee)
    private val laneKill = MobaEngine.dial("KILL", R.laneKill)
    private val duoAllIn = MobaEngine.dial("DUO", R.duoAllIn)
    private val leadWeight = MobaEngine.dial("LEAD", R.leadWeight)
    private val leadCap = MobaEngine.dial("CAP", R.leadCap).toDouble()
    private val careful = MobaEngine.dial("CAREFUL", R.careful)
    private val feedCut = MobaEngine.dial("FEED", R.feedCut)
    private val safer = MobaEngine.dial("SAFER", R.safer)
    private val safeFloor = MobaEngine.dial("FLOOR", R.safeFloor)
    /** How far each side is behind after laning: 0 (even or ahead) to 1 (a quarter less gold), times [Rules.careful]. */
    private val behind = FloatArray(2)
    private var leadAt = -1
    private var blueLead = 1f
    /** What the gold lead is worth to this side's damage right now (see Rules.leadWeight). */
    private fun leadEdge(side: Int): Float {
        if (leadAt != now) {
            leadAt = now
            blueLead = Math.pow((teamGold[0] / max(1f, teamGold[1])).toDouble().coerceIn(1 / leadCap, leadCap), leadWeight.toDouble()).toFloat()
        }
        return if (side == 0) blueLead else 1f / blueLead
    }

    // --------------------------------------------------------------------------- damage & death
    fun damage(src: Hero?, srcSide: Int, target: Hero, amount0: Float, type: Int) {
        if (!target.alive(now) || target.immuneUntil > nowF && type != 2) return
        var amount = amount0 * target.takenMul
        if (src != null && leadWeight > 0f) amount *= leadEdge(src.side)
        if (src != null) { amount *= src.vs[target.gi]; if (commsUntil[src.side] > now) amount *= commsMul[src.side] }
        // A babysitting support next to its carry peels for it.
        if (babysit && src != null && target.pos == dev.uem.em.titles.RoleMeta.BOT) for (a in bySide[target.side]) if (a.pos == dev.uem.em.titles.RoleMeta.SUPPORT && a.alive(now) && abs(a.x - target.x) < 60f && abs(a.y - target.y) < 60f) { amount *= 0.92f; break }
        if (type != 2) amount *= 1f - target.resistFor(type) * (1f - (src?.pen ?: 0f))
        if (src != null && target.caught) amount *= if (now < laneEndS) R.gankMul else R.pickMul
        if (src != null && src.weakUntil > nowF) amount *= 0.6f
        // Early fights are short and lethal (base stats against small health pools); the edge fades by the end of laning.
        if (src != null && now < laneEndS) amount *= 1f + (earlyDmg - 1f) * (1f - now.toFloat() / laneEndS)
        // After laning, carries, mages and supports fight from behind their front line at max range:
        // part of the damage aimed at them never lands (divers and assassins still reach them).
        if (src != null && now >= laneEndS) {
            if (supFront > 0f && target.pos == dev.uem.em.titles.RoleMeta.SUPPORT) amount *= supFront
            else if (!src.assassin && (target.marksman || target.mage || target.supportCls) && !target.tank) amount *= R.backGuard
        }
        if (target.reduceUntil > nowF) amount *= 1f - target.reducePct
        if (src != null) {
            var up = src.st(DMGP); if (src.st(LOWHP) > 0f && src.hpPct() < 0.5f) up += src.st(LOWHP)
            if (up != 0f) amount *= 1f + up
        }
        run { var dr = target.st(DRS); if (target.st(LOWHP) > 0f && target.hpPct() < 0.5f) dr += target.st(LOWHP); if (dr > 0f) amount *= 1f - dr.coerceAtMost(0.6f) }
        if (src != null && src.st(EXEC) > 0f && target.hpPct() < src.st(EXEC)) amount = target.hp + target.shield + 1f
        if (target.shield > 0f && target.shieldUntil > nowF) {
            val absorbed = min(target.shield, amount)
            target.shield -= absorbed; amount -= absorbed
        }
        if (amount <= 0f) return
        target.hp -= amount
        target.lastCombat = now
        // Dota 2 Cheese: eaten at low health.
        if (target.cheese && target.hp > 0f && target.hpPct() < 0.2f) { target.cheese = false; target.hp = target.maxHp }
        if (src != null) {
            // Attacking breaks stealth and reveals the attacker briefly.
            if (src.stealthUntil > nowF) src.stealthUntil = nowF
            src.revealUntil = max(src.revealUntil, nowF + 2f)
            if (!src.visible) src.visible = true
            target.dmgBy[src.gi] = now
            target.lastHitBy = src.gi
            // Life steal / vamp from items.
            if (src.sLs > 0.0) src.hp = min(src.maxHp, src.hp + amount * (0.035f * src.sLs.toFloat()).coerceAtMost(0.2f))
            src.lastCombat = now
            stat(src, DMG, amount.toDouble())
        } else target.lastHitBy = -1
        stat(target, TAKEN, amount.toDouble())
        if (target.hp <= 0f) die(target, src)
    }

    fun heal(src: Hero, target: Hero, amount: Float) {
        if (!target.alive(now)) return
        val v = min(amount * (1f + src.st(HEALP)), target.maxHp - target.hp)
        if (v <= 0f) return
        target.hp += v
        stat(src, HEAL, v.toDouble())
    }

    /** The dead hero's timer: its level and the game time, by each game's rules (see [MobaEngine.respawnSeconds]). */
    fun respawnTime(v: Hero): Int = MobaEngine.respawnSeconds(t.id, v.level, now / 60.0, (avgLevel[0] + avgLevel[1]) / 2)

    fun die(v: Hero, src: Hero?) {
        if (v.aegis) {
            v.aegis = false
            v.hp = v.maxHp * 0.6f; v.shield = 0f
            ev(Ev(now, "aegis", v.side, v.pc.p.id))
            return
        }
        v.hp = 0f
        v.deaths++
        lastDeath = now
        // Pro players behind in a game play safer (they wait for the team, give up the side waves): from the
        // third death each one makes them a little harder to catch, so a lost game's deaths spread over the team.
        // The team's exposure stays the same (the others step up), so a losing team still dies as often — spread out.
        if (v.deaths >= 3) {
            v.takenMul = maxOf(v.takenBase * safeFloor, v.takenMul * safer)
            val team = bySide[v.side]
            var base = 0f; var cur = 0f
            for (h in team) { base += h.takenBase; cur += h.takenMul }
            if (cur > 0f) { val k = base / cur; for (h in team) if (h !== v) h.takenMul = minOf(h.takenBase * 1.2f, h.takenMul * k) }
        }
        if (v.hbuffs.removeAll { it.endsOnDeath }) v.retally()
        val respawn = respawnTime(v)
        v.deadUntil = now + respawn
        v.recallUntil = 0
        stat(v, D, 1.0)
        val ks = 1 - v.side
        // The last enemy hero to hurt the victim within 10 s gets the kill; otherwise it is an execution.
        var killer = src ?: heroes.firstOrNull { it.gi == v.lastHitBy && it.side == ks && v.dmgBy[it.gi] >= now - 10 }
        if (killer == null) {
            var anyHero = false
            for (h in bySide[ks]) if (v.dmgBy[h.gi] >= now - 10) anyHero = true
            if (!anyHero) {
                if (ev != null) ev(Ev(now, "kill", -1, -1, v.pc.p.id, locCode(v.x, v.y), n = v.deadUntil))
                return
            }
        }
        MobaEngine.deathHook?.let { hook ->
            val f0 = fountain(v.side); val f1 = fountain(1 - v.side)
            val d0 = hypot(v.x - f0[0], v.y - f0[1]); val d1 = hypot(v.x - f1[0], v.y - f1[1])
            var al = 0; for (x in bySide[v.side]) if (x !== v && x.alive(now) && abs(x.x - v.x) < 110f && abs(x.y - v.y) < 110f) al++
            var en = 0; for (x in bySide[ks]) if (v.dmgBy[x.gi] >= now - 6) en++
            val tower = active.any { !it.dead && it.shoots && it.s.team == ks && hypot(it.s.x - v.x, it.s.y - v.y) < 75f }
            var g0 = 0f; var g1 = 0f; for (x in bySide[v.side]) g0 += x.earned; for (x in bySide[ks]) g1 += x.earned
            var ap = 0f; var ep = 0f
            for (x in bySide[v.side]) if (x !== v && x.alive(now) && abs(x.x - v.x) < 95f && abs(x.y - v.y) < 95f) ap += x.power()
            for (x in bySide[ks]) if (x.alive(now) && abs(x.x - v.x) < 95f && abs(x.y - v.y) < 95f) ep += x.power()
            val fh = heroes.getOrNull(v.focus)?.let { (100 * it.hpPct()).toInt() } ?: -1
            val tgt = frontStruct(ks, planLane[v.side]) ?: (baseStructs[ks].firstOrNull { !it.dead } ?: cores[ks])
            val hg = if (tgt.s.lane == null || tgt.s.tier >= 3) 1 else 0
            hook.accept(intArrayOf(v.side, now, (100 * d0 / (d0 + d1)).toInt(), al, en, if (tower) 1 else 0, plan[v.side], plan[ks], v.task, if (now - v.huntedAt <= 25) 1 else 0, v.idx, v.pc.p.id, (100 * (g0 - g1) / maxOf(1f, g0 + g1) * 2).toInt(),
                (100 * ap / maxOf(1f, ep)).toInt(), fh, now - v.engagedAt, bySide[v.side].count { it.alive(now) }, bySide[ks].count { it.alive(now) }, hg, (100 * pow[v.side] / maxOf(1f, pow[ks])).toInt(), if (v.towerAt >= now - 4) 1 else 0,
                gear(v.side, 0), gear(ks, 0), gear(v.side, 1), gear(ks, 1), (100 * teamForm[v.side] / teamForm[ks]).toInt(),
                bySide[v.side].sumOf { it.level }, bySide[ks].sumOf { it.level }, bySide[v.side].sumOf { it.items }, bySide[ks].sumOf { it.items }, v.level, respawn))
        }
        MobaEngine.dbg?.let { d -> if (d.length() >= 32 && now / 60.0 >= cfg.laneEnd) {
            var n = 0; for (x in heroes) if (x.alive(now) && x.lastCombat >= now - 3 && abs(x.x - v.x) < 110f && abs(x.y - v.y) < 110f) n++
            d.incrementAndGet(12 + min(9, n)); d.incrementAndGet(22 + v.task.coerceIn(0, 5)); if (v.huntUntil > now || bySide[ks].any { it.huntTarget == v.gi && it.huntUntil > now }) d.incrementAndGet(28)
            d.incrementAndGet(29 + plan[v.side].coerceIn(0, 2)) }
            if (d.length() >= 56 && now / 60.0 >= cfg.laneEnd) {
                val r = v.idx.coerceIn(0, 4)
                var al = 0; for (x in bySide[v.side]) if (x !== v && x.alive(now) && abs(x.x - v.x) < 70f && abs(x.y - v.y) < 70f) al++
                var en = 0; for (x in bySide[ks]) if (v.dmgBy[x.gi] >= now - 5) en++
                if (al == 0) d.incrementAndGet(40 + r)
                if (en >= 3) d.incrementAndGet(45 + r)
                if (v.task == 0) d.incrementAndGet(50 + r)
            }
            if (d.length() >= 60) {
                if (now - v.huntedAt <= 25) d.incrementAndGet(56 + (if (v.idx == 0) 0 else 1))
                if (v.huntTarget >= 0 && v.huntUntil > now) d.incrementAndGet(58)
            }
            if (d.length() >= 40 && now / 60.0 < cfg.laneEnd && v.jungler) {
                if (active.any { !it.dead && it.shoots && it.s.team != v.side && hypot(it.s.x - v.x, it.s.y - v.y) < 70f }) d.incrementAndGet(32)
                d.incrementAndGet(if (v.task == 5) 33 else if (v.task == 1) 34 else 35)
                var n = 0; for (x in bySide[ks]) if (v.dmgBy[x.gi] >= now - 10) n++
                d.incrementAndGet(36 + min(3, n))
            } }
        var mask = 0
        val assisters = ArrayList<Hero>()
        for (h in bySide[ks]) if (h !== killer && v.dmgBy[h.gi] >= now - 10) { assisters.add(h); mask = mask or (1 shl h.idx) }
        // Healers / shielders of the killer's team near the fight assist too.
        for (h in bySide[ks]) if (h !== killer && h !in assisters && h.alive(now) && h.supportCls && hypot(h.x - v.x, h.y - v.y) < 70f && h.lastCombat >= now - 6) { assisters.add(h); mask = mask or (1 shl h.idx) }
        // As the games count it, everyone fighting there takes part in the kill (crowd control, buffs, zoning).
        for (h in bySide[ks]) if (h !== killer && h !in assisters && h.alive(now) && h.lastCombat >= now - (if (h.supportCls) 9 else 6) && hypot(h.x - v.x, h.y - v.y) < (if (h.supportCls) 125f else 95f)) { assisters.add(h); mask = mask or (1 shl h.idx) }
        // Teams let their carry take the last hit when it helped (the patch's role meta says who the carry is).
        val k0 = killer
        if (k0 != null) {
            var best: Hero? = null; var near = false
            for (a in assisters) if (a.alive(now) && v.dmgBy[a.gi] >= now - 5 && a.killPrio > (best?.killPrio ?: k0.killPrio)) best = a
            // A carry standing in the fight who has not hit the victim yet can be left the last hit too.
            for (a in bySide[ks]) if (a !== k0 && a !in assisters && a.alive(now) && a.lastCombat >= now - 3 && abs(a.x - v.x) < 60f && abs(a.y - v.y) < 60f && a.killPrio > (best?.killPrio ?: k0.killPrio)) { best = a; near = true }
            // Tanks and supports leave kills to their damage dealers; damage dealers share them.
            val credit = (MobaEngine.CREDIT[t.id] ?: 1f) * k0.giveMul
            if (best != null && rng.chance(((best.killPrio - k0.killPrio) * credit * (if (near) 0.6f else 1f)).toDouble().coerceAtMost(0.85))) {
                assisters.remove(best); assisters.add(k0)
                mask = (mask and (1 shl best.idx).inv()) or (1 shl k0.idx)
                killer = best
            }
        }
        // Kills spread over a team: a player who already has a big share of the team's kills this game often leaves the
        // last hit to a teammate who hurt the victim (teams share kills; nobody takes nearly all of them).
        if (killer != null && killer.kills >= 4) {
            val teamKills = bySide[ks].sumOf { it.kills }
            val share = killer.kills.toFloat() / maxOf(1, teamKills)
            if (share > (if (killer.pos == carryPos) MobaEngine.HOG_CARRY else 0.38f)) {
                // A damage dealer with few kills first; a tank, an enchanter or the support only when no other damage dealer helped.
                val other = assisters.filter { it.alive(now) && v.dmgBy[it.gi] >= now - 8 }
                    .minWithOrNull(compareBy<Hero>({ it.giver || it.pc.role.isSupport }, { it.kills }))
                if (other != null && rng.chance(((share - 0.38f) * 2.2f + 0.12f).toDouble().coerceAtMost(0.7))) {
                    assisters.remove(other); assisters.add(killer)
                    mask = (mask and (1 shl other.idx).inv()) or (1 shl killer.idx)
                    killer = other
                }
            }
        }
        kills[ks]++
        if (fbTeam < 0) { fbTeam = ks; fbAt = now; fbVictim = v.gi; fbKiller = (killer ?: assisters.maxByOrNull { v.dmgBy[it.gi] })?.gi ?: -1 }
        if (killer == null) { // finished by a tower or monster after enemy heroes hurt him: the best assister scores
            val credit = assisters.maxByOrNull { v.dmgBy[it.gi] }
            if (credit != null) { assisters.remove(credit); mask = mask and (1 shl credit.idx).inv(); dieCredit(v, credit, assisters, mask, ks); return }
        }
        val bounty = (gpmPerSec() * 60f * 0.42f) * (1f + (v.kills - v.deaths).coerceIn(0, 6) * 0.12f) * (1f - feedCut * (v.deaths - v.kills - 2).coerceIn(0, 6)) * (if (teamGold[ks] < teamGold[v.side]) 1.2f else 1f)
        if (killer != null) {
            stat(killer, K, 1.0)
            killer.kills++
            addGold(killer, bounty)
            addXp(killer, 0.35)
        }
        for (h in assisters) { stat(h, A, 1.0); addGold(h, bounty * 0.35f / max(1, assisters.size)); addXp(h, 0.18) }
        if (ev != null) ev(Ev(now, "kill", ks, killer?.pc?.p?.id ?: -1, v.pc.p.id, locCode(v.x, v.y), m = mask, n = v.deadUntil))
        fightKill(ks, v.x, v.y)
    }

    private fun dieCredit(v: Hero, killer: Hero, assisters: List<Hero>, mask: Int, ks: Int) {
        val bounty = (gpmPerSec() * 60f * 0.42f) * (1f + (v.kills - v.deaths).coerceIn(0, 6) * 0.12f)
        stat(killer, K, 1.0); killer.kills++; addGold(killer, bounty); addXp(killer, 0.35)
        for (h in assisters) { stat(h, A, 1.0); addGold(h, bounty * 0.35f / max(1, assisters.size)); addXp(h, 0.18) }
        if (ev != null) ev(Ev(now, "kill", ks, killer.pc.p.id, v.pc.p.id, locCode(v.x, v.y), m = mask, n = v.deadUntil))
        fightKill(ks, v.x, v.y)
    }

    // ------------------------------------------------------------------------------ abilities
    fun ready(h: Hero, slot: Int): Boolean {
        val a = h.acts.getOrNull(slot) ?: return false
        if (h.rank(slot) <= 0) return false
        if (h.cdReady[slot] > nowF) return false
        if (h.silenceUntil > nowF || h.cc(nowF)) return false
        if (a.costAt(h.rank(slot)) * 0.6f > h.mana) return false
        return true
    }

    /** Use an ability on a target (enemy, ally or self). Returns true if cast. */
    fun cast(h: Hero, slot: Int, target: Hero?, allyTarget: Hero? = null): Boolean {
        val a = h.acts.getOrNull(slot) ?: return false
        if (!ready(h, slot)) return false
        val rank = h.rank(slot)
        val tgt = target ?: allyTarget
        val reach = if (a.target == Abilities.T_GLOBAL) 2000f else a.range.coerceIn(15f, 140f) + h.range * 0.2f
        if (tgt != null && a.target != Abilities.T_SELF && hypot(tgt.x - h.x, tgt.y - h.y) > reach + 6f) return false
        h.cdReady[slot] = nowF + a.cdAt(rank) * (if (a.ult) R.ultCdScale else 1f) * cdMult(h)
        h.mana -= a.costAt(rank) * 0.6f
        var mask = 0
        val power = h.apPower()
        val std = (if (a.ult) 110f + 60f * rank else 38f + 12f * rank) * DMG_PACE
        var hitAny = false
        // Who the ability lands on.
        val victims = ArrayList<Hero>(5)
        val enemyFx = a.fx.any { !it.ally && (it.k == Abilities.DMG || it.k == Abilities.DOT || Abilities.hard(it.k) || it.k == Abilities.ROOT || it.k == Abilities.SLOW || it.k == Abilities.SILENCE || it.k == Abilities.EXECUTE || it.k == Abilities.BLIND || it.k == Abilities.TERRAIN) }
        if (enemyFx && target != null) {
            when (a.target) {
                Abilities.T_UNIT, Abilities.T_GLOBAL -> victims.add(target)
                Abilities.T_LINE -> {
                    // Skillshot: aim against the target's dodging; blocked by walls.
                    val chance = (h.aim + (if (target.cc(nowF) || target.rootUntil > nowF) 0.35f else 0f) - 0.05f * ((target.pc.phase[Phase.MOVEMENT.ordinal].toFloat() - 68f) / 14f) - target.survive - (if ((target.marksman || target.mage) && now / 60.0 >= cfg.laneEnd) R.backDodge else 0f)).coerceIn(0.25f, 0.97f)
                    if (map.los(h.x, h.y, target.x, target.y) && rng.chance(chance.toDouble())) victims.add(target)
                    for (o in bySide[1 - h.side]) if (o !== target && o.alive(now) && victims.size < 3 && distToSeg(o.x, o.y, h.x, h.y, target.x, target.y) < 12f && rng.chance(0.5)) victims.add(o)
                }
                else -> {
                    val cx = if (a.target == Abilities.T_SELF_AOE) h.x else target.x
                    val cy = if (a.target == Abilities.T_SELF_AOE) h.y else target.y
                    val rad = if (a.target == Abilities.T_SELF_AOE) a.range.coerceIn(18f, 40f) else if (a.target == Abilities.T_CONE) 26f else 24f
                    val landChance = (h.aim + 0.12f).coerceIn(0.4f, 0.98f)
                    if (rng.chance(landChance.toDouble())) for (o in bySide[1 - h.side]) if (o.alive(now) && hypot(o.x - cx, o.y - cy) < rad && (o.visible || o === target)) victims.add(o)
                }
            }
        }
        val ally = allyTarget ?: lowestAlly(h, 60f)
        for (f in a.fx) {
            when (f.k) {
                Abilities.DMG -> for (v in victims) {
                    var d = std * f.p * power * h.fightIqFor(victims.size) * h.execution
                    if (a.fx.any { it.k == Abilities.EXECUTE }) d *= 1f + (1f - v.hpPct()) * 0.8f
                    damage(h, h.side, v, d, f.dmgType); hitAny = true
                }
                Abilities.DOT -> for (v in victims) { v.dotDps = std * 0.25f * power / max(1f, f.t); v.dotUntil = nowF + f.t.coerceIn(1f, 5f); v.dotBy = h.gi; hitAny = true }
                Abilities.STUN, Abilities.KNOCKUP, Abilities.SUPPRESS, Abilities.CHARM, Abilities.TAUNT, Abilities.FEAR, Abilities.KNOCKBACK -> for (v in victims) {
                    if (v.immuneUntil > nowF) continue
                    v.stunUntil = max(v.stunUntil, nowF + f.t.coerceIn(0.3f, 3f) * (1f - v.st(TEN))); v.recallUntil = 0; v.dmgBy[h.gi] = now; hitAny = true
                    if (f.k == Abilities.KNOCKBACK) { val dx = v.x - h.x; val dy = v.y - h.y; val d = max(1f, hypot(dx, dy)); push(v, v.x + dx / d * 18f, v.y + dy / d * 18f) }
                }
                Abilities.ROOT, Abilities.TERRAIN -> for (v in victims) { if (v.immuneUntil > nowF) continue; v.rootUntil = max(v.rootUntil, nowF + f.t.coerceIn(0.5f, 2.5f) * (1f - v.st(TEN))); v.dmgBy[h.gi] = now; hitAny = true }
                Abilities.SILENCE, Abilities.BLIND -> for (v in victims) { v.silenceUntil = max(v.silenceUntil, nowF + f.t.coerceIn(0.5f, 2.5f)); v.dmgBy[h.gi] = now; hitAny = true }
                Abilities.SLOW -> for (v in victims) { v.slowUntil = nowF + f.t.coerceIn(0.5f, 4f); v.slowPct = f.v.coerceIn(0.1f, 0.8f); v.dmgBy[h.gi] = now; hitAny = true }
                Abilities.HEAL -> { val tg = if (f.ally && ally != null) ally else h; heal(h, tg, (70f + 22f * rank) * f.p * power * (if (a.ult) 2.2f else 1f) * (1f + 0.05f * h.z(Phase.SUPPORT))); hitAny = true }
                Abilities.SHIELD -> { val tg = if (f.ally && ally != null) ally else h; val s = (90f + 28f * rank) * f.p * power * (if (a.ult) 2f else 1f) * (1f + h.st(HEALP)); tg.shield = s; tg.shieldUntil = nowF + 3f; stat(h, HEAL, s * 0.5); hitAny = true }
                Abilities.DASH -> {
                    val tg = target
                    if (tg != null && (a.ai == Abilities.AI_ENGAGE || a.ai == Abilities.AI_POKE || a.ai == Abilities.AI_BURST || a.ai == Abilities.AI_FINISH || h.hpPct() > 0.45f)) push(h, tg.x + (h.x - tg.x) * 0.15f, tg.y + (h.y - tg.y) * 0.15f, f.v.coerceIn(20f, 120f))
                    else { val fo = fountain(h.side); push(h, fo[0], fo[1], f.v.coerceIn(20f, 120f)) }
                    hitAny = true
                }
                Abilities.STEALTH -> { h.stealthUntil = nowF + f.t.coerceIn(1f, 5f); hitAny = true }
                Abilities.IMMUNE -> { h.immuneUntil = nowF + f.t.coerceIn(0.5f, 2.5f); hitAny = true }
                Abilities.BUFF_AS -> { h.asUntil = nowF + f.t.coerceIn(1f, 6f); h.asPct = f.v.coerceIn(0.1f, 0.8f); hitAny = true }
                Abilities.BUFF_MS -> { h.msUntil = nowF + f.t.coerceIn(1f, 4f); h.msPct = f.v.coerceIn(0.1f, 0.6f); hitAny = true }
                Abilities.DMG_REDUCE -> { h.reduceUntil = nowF + f.t.coerceIn(1f, 5f); h.reducePct = f.v.coerceIn(0.1f, 0.5f); hitAny = true }
                Abilities.SUMMON -> for (v in victims.take(1)) { damage(h, h.side, v, std * 0.45f * power, 1); hitAny = true }
                Abilities.REVEAL -> { for (o in bySide[1 - h.side]) if (hypot(o.x - h.x, o.y - h.y) < 120f) o.revealUntil = nowF + f.t.coerceIn(2f, 6f); hitAny = true }
                Abilities.GLOBAL, Abilities.EXECUTE, Abilities.REVIVE -> Unit
            }
            if (hitAny) mask = mask or (1 shl f.k)
        }
        if (rec != null) {
            val tp = tgt ?: h
            ev(Ev(now, "cast", h.side, h.pc.p.id, victims.firstOrNull()?.pc?.p?.id ?: (allyTarget?.pc?.p?.id ?: -1), slot, m = mask, n = MobaEngine.packPos(tp.x, tp.y)))
        }
        h.lastCombat = now
        return true
    }

    fun Hero.fightIqFor(n: Int) = if (n >= 2) fightIq else 1f
    fun readyCount(h: Hero): Int { var n = 0; for (i in h.acts.indices) if (ready(h, i) && h.acts[i].damage != null) n++; return n }
    fun cdMult(h: Hero) = (1f - 0.012f * h.items * (if (h.inv.isEmpty()) 1f else h.ratio(h.sHaste, 0.3, 0.5f, 1.8f))).coerceAtLeast(0.65f) / (1f + h.st(HASTE) / 100f)
    fun lowestAlly(h: Hero, r: Float): Hero? {
        var best: Hero? = null
        for (a in bySide[h.side]) if (a !== h && a.alive(now) && hypot(a.x - h.x, a.y - h.y) < r && (best == null || a.hpPct() < best.hpPct())) best = a
        return best
    }
    fun push(h: Hero, tx: Float, ty: Float, maxD: Float = 25f) {
        val dx = tx - h.x; val dy = ty - h.y
        val d = hypot(dx, dy)
        if (d < 0.5f) return
        val step = min(d, maxD)
        val nx = h.x + dx / d * step; val ny = h.y + dy / d * step
        if (map.walk[map.cellOf(nx, ny)]) { h.x = nx; h.y = ny } else { map.moveToward(h.x, h.y, nx, ny, step, tmp); h.x = tmp[0]; h.y = tmp[1] }
    }
    fun distToSeg(px: Float, py: Float, ax: Float, ay: Float, bx: Float, by: Float): Float {
        val dx = bx - ax; val dy = by - ay
        val l2 = dx * dx + dy * dy
        if (l2 < 1e-3f) return hypot(px - ax, py - ay)
        val tt = (((px - ax) * dx + (py - ay) * dy) / l2).coerceIn(0f, 1f)
        return hypot(px - (ax + tt * dx), py - (ay + tt * dy))
    }

    // -------------------------------------------------------------------------- fights (records)
    var fightStart = -1; var fightLast = -1; var fightX = 0f; var fightY = 0f; val fightKills = IntArray(2); var fightN = 0
    fun fightKill(side: Int, x: Float, y: Float) { if (fightStart >= 0) fightKills[side]++ }
    fun trackFights() {
        // A teamfight: at least six heroes (both teams) in combat within a small area.
        var n = 0; var sx = 0f; var sy = 0f; var s0 = 0; var s1 = 0
        for (h in heroes) if (h.alive(now) && h.lastCombat >= now - 2) { n++; sx += h.x; sy += h.y; if (h.side == 0) s0++ else s1++ }
        val cx = if (n > 0) sx / n else 0f; val cy = if (n > 0) sy / n else 0f
        var close = 0
        if (n > 0) for (h in heroes) if (h.alive(now) && h.lastCombat >= now - 2 && hypot(h.x - cx, h.y - cy) < 110f) close++
        if (close >= 6 && s0 >= 2 && s1 >= 2) {
            if (fightStart < 0) {
                fightStart = now; fightKills[0] = 0; fightKills[1] = 0; fightN = 0
                // Coaches may jump on comms for the big fights (objectives, late game, five against five).
                for (sd in 0..1) if (commsLeft[sd] > 0 && commsUntil[sd] <= now) {
                    val big = locCode(cx, cy) >= 10 || now / 60.0 > cfg.laneEnd * 1.5 || close >= 8
                    val q = opts.coachQ.getOrElse(sd) { 50.0 }
                    if (big && rng.chance((0.35 + q / 200) * (if (now / 60.0 > cfg.avgLength * 0.8) 1.3 else 1.0))) {
                        commsLeft[sd]--; commsUntil[sd] = now + 45
                        ev(Ev(now, "comms", sd, a = commsLeft[sd], n = MobaEngine.packPos(cx, cy)))
                    }
                }
            }
            fightLast = now; fightX = cx; fightY = cy; fightN = max(fightN, close)
        } else if (fightStart >= 0 && now - fightLast > 5) {
            if (fightKills[0] + fightKills[1] > 0) {
                val w = if (fightKills[0] >= fightKills[1]) 0 else 1
                if (ev != null) ev(Ev(fightStart, "fight", w, x = locCode(fightX, fightY), a = fightKills[w], b = fightKills[1 - w], m = fightLast - fightStart, n = MobaEngine.packPos(fightX, fightY)))
            }
            fightStart = -1
        }
    }

    // --------------------------------------------------------------------------------- vision
    fun updateVision() {
        for (side in 0..1) for (e in bySide[1 - side]) {
            var vis = e.revealUntil > nowF
            if (smokeUntil[e.side]>now && e.alive(now)) {
                if (vis || e.lastCombat>=now-1 || bySide[side].any { it.alive(now) && hypot(it.x-e.x,it.y-e.y)<80f })
                    smokeUntil[e.side]=now
                else { e.visible=false; continue }
            }
            if (!vis && e.alive(now) && e.stealthUntil <= nowF) {
                for (h in bySide[side]) if (h.alive(now) && abs(h.x - e.x) < R.vision && abs(h.y - e.y) < R.vision && hypot(h.x - e.x, h.y - e.y) < R.vision && map.los(h.x, h.y, e.x, e.y)) { vis = true; break }
                if (!vis) for (w in wards) if (w[2].toInt() == side && w[3] > nowF && hypot(w[0] - e.x, w[1] - e.y) < 75f) { vis = true; break }
                if (!vis) for (st in active) if (st.s.team == side && !st.dead && st.shoots && abs(st.s.x - e.x) < 95f && abs(st.s.y - e.y) < 95f) { vis = true; break }
                if (!vis && e.lane >= 0) { // near own minions
                    val lane = map.lanes[e.laneMap]!!
                    val f = laneFront(map.laneIds.indexOf(e.laneMap), side)
                    if (hypot(lane.x(f) - e.x, lane.y(f) - e.y) < 60f) vis = true
                }
            }
            if (vis && !e.visible) e.visSince = now
            e.visible = vis
        }
    }

    // ------------------------------------------------------------------------------- the game
    fun run(): GameOutcome {
        rec?.pids = heroes.map { it.pc.p.id }.toIntArray()
        rec?.per = 6
        rec?.step = MobaEngine.SAMPLE_STEP
        rec?.posN = heroes.size + 6
        for (h in heroes) {
            val f = fountain(h.side)
            h.x = f[0] + (h.idx - 2) * 6f; h.y = f[1] + (h.idx - 2) * -6f
            h.maxHp = h.baseHp(); h.hp = h.maxHp
            h.maxMana = 300f + 40f * h.plevel; h.mana = h.maxMana
            h.gold = (if (t.id == "lol") 500f else if (t.id == "dota2") 600f else 300f)
        }
        for (o in objs) if (o.next <= 0) o.alive = true
        teamForm[0] = dayForm[0]; teamForm[1] = dayForm[1]
        for (h in heroes) h.refresh()
        refreshActive()
        cacheFronts()
        snapshot(); sample()
        val hardCap = ((cfg.maxLength + 15) * 60).toInt()
        while (winner < 0) {
            now += DT
            tick++
            nowF = now.toFloat()
            // Death timers that ran out: back at the fountain before anybody acts. Until 22 Dec 2026 this waited for the
            // hero's own turn, so an enemy still standing at the place of the death hit a hero with no health there and
            // was credited with another kill, again after every timer (3/46/2 in the owner's game).
            for (h in heroes) if (h.hp <= 0f && h.deaths > 0 && h.alive(now)) respawn(h)
            sideBuff[0] = computeBuff(0); sideBuff[1] = computeBuff(1)
            // Momentum: a team's sharpness carries over from minute to minute (a team in form wins its fights
            // and the game), instead of being drawn afresh every minute.
            if (now % 60 < DT) for (sd in 0..1) teamForm[sd] = (dayForm[sd] + 0.75 * (teamForm[sd] - dayForm[sd]) + rng.normal(0.0, MobaEngine.MINUTE_FORM) * (1.2 - (teams[sd].phase[Phase.CLUTCH.ordinal] - 60) / 100)).toFloat().coerceIn(0.8f, 1.2f)
            for (sd in 0..1) {
                avgLevel[sd] = bySide[sd].sumOf { it.level }.toDouble() / max(1, bySide[sd].size)
                avgPLevel[sd] = bySide[sd].sumOf { it.plevel }.toDouble() / max(1, bySide[sd].size)
                var gsum = 0f; for (h in bySide[sd]) gsum += h.earned; teamGold[sd] = gsum
            }
            if (now % 60 < DT) MobaEngine.levelHook?.let { hk -> val a = IntArray(21); a[0] = now; for (h in heroes) { a[1 + h.gi] = h.level; a[11 + h.gi] = h.plevel }; hk.accept(a) }
            for (h in heroes) h.refresh()
            // Caught alone: a hero with no ally near him who is being hit by two or more enemies.
            for (h in heroes) {
                var ally = false
                if (h.alive(now)) for (a in bySide[h.side]) if (a !== h && a.alive(now) && abs(a.x - h.x) < 70f && abs(a.y - h.y) < 70f) { ally = true; break }
                var hitters = 0
                if (!ally) for (e in bySide[1 - h.side]) if (h.dmgBy[e.gi] >= now - 3) hitters++
                h.caught = !ally && hitters >= 2
            }
            val pf = MobaEngine.profile
            var t0 = if (pf) System.nanoTime() else 0L
            fun lap(i: Int) { if (pf) { val t1 = System.nanoTime(); MobaEngine.prof[i] += t1 - t0; t0 = t1 } }
            tickWaves(); lap(0)
            tickObjectivesSpawn(); lap(1)
            if (tick % 2 == 0) planTeams()
            lap(2)
            updateVision(); lap(3)
            // Alternate which team acts first each second (no first-strike bias).
            // Heroes act interleaved (blue, red, blue, …) with a seeded coin deciding who starts,
            // so neither side gets a systematic first strike within a step.
            val first = if (rng.chance(0.5)) 0 else 1
            val a = bySide[first]; val b = bySide[1 - first]
            for (k in 0 until max(a.size, b.size)) { if (k < a.size) tickHero(a[k]); if (k < b.size) tickHero(b[k]) }
            lap(4)
            tickStructures(); lap(5)
            tickObjectives(); lap(6)
            trackFights(); lap(7)
            if (markIdx < 2 && now >= marks[markIdx] * 60) { markEarly(markIdx); markIdx++ }
            if (now % MobaEngine.SAMPLE_STEP == 0) sample()
            MobaEngine.debug?.let { d -> if (now % 60 == 0) d("${now / 60}' plan ${plan.toList()} lane ${planLane.toList()} obj ${planObj.toList()}${if (standSecs > 0) " stand-off ${standSecs}s" else ""} | " + heroes.joinToString(" ") { h ->
                "${h.side}${h.pc.roleId.take(3)}@${h.x.toInt()},${h.y.toInt()} t${h.task} hp${(h.hpPct() * 100).toInt()} L${h.level} i${h.items} m${h.mana.toInt()}${if (!h.alive(now)) " DEAD" else ""}" }) }
            if (now % 10 == 0) snapshot()
            if (now >= hardCap && winner < 0) {
                // Sudden death: the side with more structures standing wins (never reached in normal play).
                val s0 = structs.count { it.s.team == 0 && !it.dead }; val s1 = structs.count { it.s.team == 1 && !it.dead }
                val blue = if (s0 != s1) s0 > s1 else teamGold[0] >= teamGold[1]
                destroy(cores[if (blue) 1 else 0], if (blue) 0 else 1, null)
            }
        }
        for (h in heroes) stat(h, GOLD, h.earned.toDouble() * goldShow)
        for (h in heroes) book.lines.firstOrNull { it.playerId == h.pc.p.id }?.let { l -> l.items.addAll(h.inv.map { it.id }); h.runePage?.let { pg -> l.runes.addAll(pg.entries.map { it.id }) }; l.spells.addAll(h.spells.map { it.id }) }
        // The final state (a snapshot earlier in this second may predate gold paid by the game's end).
        if (rec != null) snapshot(final = true)
        if (rec != null && now % MobaEngine.SAMPLE_STEP != 0) sample()
        book.finalise()
        book.metaWorld = world
        book.rate(winner) { l ->
            val k = book.get(l, K); val d = book.get(l, D); val a = book.get(l, A)
            (k * 3 + a * 1.5 + 1) / (d * 2 + 2) + book.get(l, GOLD) / goldShow / 1000 * 0.25 + book.get(l, DMG) / 15000 + book.get(l, HEAL) / 20000 + book.get(l, OBJ) * 0.4 + book.get(l, TOWERS) * 0.3 + book.get(l, VISION) / 40
        }
        ev(Ev(now, "end", winner))
        ev?.sortBy { it.t }
        return GameOutcome(winner, now, intArrayOf(kills[0], kills[1]), book, objs = objTakes.toIntArray(), early = earlyRecord(),duels=riverDuels.toIntArray())
    }

    /** Every hero's gold, creep score and exact level at early mark [m] (0 or 1). */
    fun markEarly(m: Int) {
        for (h in heroes) {
            val o = h.gi * Early.PER + m * 3
            markVals[o] = (h.earned * goldShow).roundToInt()
            markVals[o + 1] = book.value(h.pc.p.id, CS).roundToInt()
            markVals[o + 2] = (10 * (1 + (R.cap - 1) * Math.pow(min(1.0, h.xp / R.showMin), 0.72)).coerceIn(1.0, R.cap.toDouble())).roundToInt()
        }
    }

    /** The early-game numbers in box-score line order (see [Early]). */
    fun earlyRecord(): IntArray {
        val lines = book.lines
        val out = IntArray(Early.HEAD + Early.PER * lines.size) { -1 }
        out[0] = Early.VERSION; out[Early.H_MA] = marks[0] * 60; out[Early.H_MB] = marks[1] * 60
        fun line(gi: Int): Int { if (gi < 0) return -1; val pid = heroes.firstOrNull { it.gi == gi }?.pc?.p?.id ?: return -1; return lines.indexOfFirst { it.playerId == pid } }
        out[Early.H_FB] = fbTeam; out[Early.H_FBK] = line(fbKiller); out[Early.H_FBV] = line(fbVictim); out[Early.H_FBT] = fbAt
        out[Early.H_FT] = ftTeam; out[Early.H_FTT] = ftAt
        out[Early.H_FO] = foTeam; out[Early.H_FOT] = foAt; out[Early.H_FOC] = foCode
        for (h in heroes) { val li = line(h.gi); if (li >= 0) for (k in 0 until Early.PER) out[Early.HEAD + Early.PER * li + k] = markVals[h.gi * Early.PER + k] }
        return out
    }

    // ------------------------------------------------------------------------------ minion waves
    fun tickWaves() {
        if (now >= R.firstWave && now >= nextWave) {
            nextWave = (if (nextWave == 0) R.firstWave else nextWave) + 30
            for (li in 0..2) for (side in 0..1) {
                val enemy = 1 - side
                val sup = laneBroken(enemy, li) || pushUntil[side] > now
                val late = ((now / 60.0 - cfg.laneEnd) / (cfg.avgLength * 0.3)).toInt().coerceIn(0, 4)
                val base = R.waveSize + late
                val extra = if (sup) MobaEngine.SUP_EXTRA else 0
                val f0 = if (side == 0) 0.04f else 0.96f
                val k = (base + extra).toFloat() / base
                packets[li][side].add(
                    if (MobaEngine.SUP_MODE == 1 && extra > 0) Packet(f0, base.toFloat(), true, k)
                    else if (MobaEngine.SUP_MODE == 2 && extra > 0) Packet(f0, base.toFloat(), true, 1f, k * k)
                    else Packet(f0, (base + extra).toFloat(), sup))
            }
        }
        val step = minionSpeed * DTF
        for (li in 0..2) {
            val lane = map.laneIds[li]
            // Both sides' waves move at the same time: approaching fronts meet where their free
            // movement this step brings them (midway when both walk), not where the side that
            // happened to move first left its wave.
            val towerLimit0 = (frontStruct(1, li)?.f ?: 0.97f) - 0.025f
            val towerLimit1 = (frontStruct(0, li)?.f ?: 0.03f) + 0.025f
            val fa = findFront(li, 0); val fb = findFront(li, 1)
            var meet = Float.NaN
            if (fa != null && fb != null && fb.f > fa.f) {
                val ma = (towerLimit0 - fa.f).coerceIn(0f, step)
                val mb = (fb.f - towerLimit1).coerceIn(0f, step)
                val gap = fb.f - fa.f
                meet = if (ma + mb <= 0f) (fa.f + fb.f) / 2f else fa.f + gap * ma / (ma + mb)
            }
            for (side in 0..1) {
                val dir = if (side == 0) 1f else -1f
                val enemyFront = if (side == 0) fb else fa
                val list = packets[li][side]
                for (p in list) {
                    var limit = if (side == 0) towerLimit0 else towerLimit1
                    if (enemyFront != null && (enemyFront.f - p.f) * dir > 0) {
                        val stop = if (meet.isNaN()) enemyFront.f - dir * 0.01f else meet - dir * 0.01f
                        limit = if (side == 0) min(limit, stop) else max(limit, stop)
                    }
                    val nf = p.f + dir * step
                    // Never walk backwards because of a limit.
                    p.f = if (side == 0) max(p.f, min(nf, limit)) else min(p.f, max(nf, limit))
                }
                // Waves that catch up with the one ahead join it.
                var i = 0
                while (i < list.size) {
                    var j = i + 1
                    while (j < list.size) {
                        if (abs(list[i].f - list[j].f) < 0.015f) {
                            val a = list[i]; val b = list[j]
                            val n = a.n + b.n
                            list[i] = Packet(if (side == 0) max(a.f, b.f) else min(a.f, b.f), n, a.sup || b.sup,
                                if (n > 0f) (a.n * a.hp + b.n * b.hp) / n else 1f, if (n > 0f) (a.n * a.push + b.n * b.push) / n else 1f)
                            list.removeAt(j)
                        } else j++
                    }
                    i++
                }
            }
            // Clash: the two front packets fight (and heroes near the front clear enemy minions).
            val a = findFront(li, 0); val b = findFront(li, 1)
            if (a != null && b != null && abs(a.f - b.f) < 0.03f) {
                // Damage in normal-minion health; a tough packet deals more and loses fewer minions to it.
                val da = b.n * b.hp * (if (b.sup) 0.16f else 0.09f) * DTF
                val db = a.n * a.hp * (if (a.sup) 0.16f else 0.09f) * DTF
                minionDeaths(li, 0, a, min(a.n, da / a.hp))
                minionDeaths(li, 1, b, min(b.n, db / b.hp))
            }
            for (side in 0..1) {
                val p = findFront(li, 1 - side) ?: continue
                laneXY(lane, p.f, tmp)
                val fx = tmp[0]; val fy = tmp[1]
                for (h in bySide[side]) if (h.alive(now) && h.recallUntil <= now && abs(h.x - fx) < 45f && abs(h.y - fy) < 45f) {
                    val clear = (0.22f + 0.09f * h.items + 0.02f * h.plevel) * h.laning * (if (h.supportCls) 0.4f else 1f) * DTF / p.hp
                    minionDeaths(li, 1 - side, p, min(p.n, clear), h)
                }
            }
            for (side in 0..1) packets[li][side].removeAll { it.n <= 0.05f }
        }
        cacheFronts()
    }

    /** `n` minions of `side` die in lane li; the other side's nearby heroes farm them. */
    fun minionDeaths(li: Int, side: Int, p: Packet, n: Float, killer: Hero? = null) {
        if (n <= 0f) return
        p.n -= n
        val lane = map.laneIds[li]
        laneXY(lane, p.f, tmp)
        val fx = tmp[0]; val fy = tmp[1]
        val farmer = 1 - side
        val csGold = gpmPerSec() * 60f * 0.55f / (R.waveSize * 2f * 0.9f) * (if (p.sup) 1.2f else 1f)
        var share = 0; var cores = 0
        var weights = 0f
        if (plannedFarm[farmer]) for (h in bySide[farmer])
            if (h.alive(now) && abs(h.x-fx)<60f && abs(h.y-fy)<60f) weights+=h.farmWeight
        for (h in bySide[farmer]) if (h.alive(now) && abs(h.x - fx) < 60f && abs(h.y - fy) < 60f) { share++; if (!h.supportCls) cores++ }
        // Under the farmer's own tower the tower's shots take part of the last hits (a wave crashing into a tower is
        // farmed worse than one met in the lane).
        val underTower = frontStruct(farmer, li)?.let { st -> st.f >= 0f && abs(st.f - p.f) < 0.07f } == true
        val towerShare = if (underTower) MobaEngine.UNDER_TOWER else 1f
        if (share > 0) MobaEngine.farmAcc?.let { a -> a[farmer * 16 + 13] += n.toDouble() }
        // Map control ([MobaEngine.MAP_PRESSURE]): after laning, a team behind in gold farms looking over its shoulder
        // and gives up part of its last hits (the minions die to its own minions and towers).
        var held = 1f
        if (share > 0 && MobaEngine.MAP_PRESSURE > 0f && now / 60.0 >= cfg.laneEnd) {
            val gold = teamGold[1 - farmer] / max(1f, teamGold[farmer]) - 1f
            // Towers lost beyond the enemy's count as gold behind too ([MobaEngine.MAP_TOWER]).
            val behind = max(gold, (towersLost[farmer] - towersLost[1 - farmer]) * towerWeight)
            if (behind > 0f) held = 1f - MobaEngine.MAP_PRESSURE * Math.pow(behind.coerceAtMost(MobaEngine.MAP_CAP).toDouble(), MobaEngine.MAP_EXP.toDouble()).toFloat()
        }
        for (h in bySide[farmer]) {
            if (!h.alive(now) || abs(h.x - fx) >= 60f || abs(h.y - fy) >= 60f) continue
            addXp(h, n / (R.waveSize * 2.0) * (if (share > 1) 0.75 else 1.0) * 0.95)
            // Last hits: the main farmer of the lane takes most, by laning skill; supports leave them. Two cores at one
            // wave share it, the team's carry first (pro teams feed the carry the waves when they group); a carry with its
            // support beside it keeps the wave (the support leaves it to the carry).
            val shared = if (cores > 1 && !h.supportCls) (if (h.pc.role.isCarry) 1f else 1.3f) else 1f
            val lastHit = if (weights>0 && share>1) h.laning*h.farmWeight/weights else (if (h.supportCls && share > 1) 0.12f else h.laning) * (if (h === killer) 1.1f else 0.92f) / shared
            val reach = if (now < 300) 1f else MobaEngine.farmReach(lineOf[h.gi]!![CS] * 60.0 / now, csPace)
            val cs = n * lastHit.coerceIn(0.05f, 1f) * towerShare * held * reach
            MobaEngine.farmAcc?.let { a -> a[farmer * 16 + (if (killer == null) 0 else if ((p.f < 0.5f) == (farmer == 0)) 1 else 2)] += cs.toDouble(); if (held < 1f) a[farmer * 16 + 14] += (cs / held * (1f - held)).toDouble(); if (underTower) a[farmer * 16 + 15] += cs.toDouble() }
            stat(h, CS, cs.toDouble() * csShow)
            addGold(h, cs * csGold)
        }
        if (DN >= 0) for (h in bySide[side]) if (h.alive(now) && abs(h.x - fx) < 45f && abs(h.y - fy) < 45f && !h.supportCls) stat(h, DN, (n * 0.12f * (h.laning - 0.6f).coerceAtLeast(0f) * 3f).toDouble())
    }

    // ------------------------------------------------------------------------------ objectives
    fun tickObjectivesSpawn() {
        val m = now / 60.0
        for (o in objs) {
            if (o.alive) { if (o.o.until != null && m > o.o.until + 1) o.alive = false; continue }
            if (o.o.until != null && m > o.o.until) continue
            // League of Legends: once a team has its soul the Elder Dragon replaces the drakes.
            if (soulGated && o.o.id == "drake" && (soulTaken[0] || soulTaken[1])) continue
            if (soulGated && o.o.id == "elder" && !(soulTaken[0] || soulTaken[1])) continue
            if (now >= o.next && o.next >= 0) {
                o.place()
                o.alive = true; o.hp = o.maxHp * (1f + (m / 30.0).toFloat() * 0.6f); o.dmgBy[0] = 0f; o.dmgBy[1] = 0f
                o.kind = spawnKind(o.o.id)
                ev(Ev(now, "spawn", -1, x = o.idx, m = kindCode(o.kind), n = MobaEngine.packPos(o.x, o.y), text = o.kind?.name ?: ""))
            }
        }
    }

    fun tickObjectives() {
        for (o in objs) {
            if (!o.alive) continue
            var at0 = 0; var at1 = 0
            var tank: Hero? = null
            for (h in heroes) if (h.alive(now) && h.task == 3 && h.recallUntil == 0 && h.hpPct() > 0.3f && hypot(h.x - o.x, h.y - o.y) < 40f) {
                if (h.side == 0) at0++ else at1++
                if (o.capture) continue
                if (tank == null || h.hp > tank.hp) tank = h
                // Only uncontested heroes hit it: with an enemy next to them they deal with the threat first, so a team
                // has to win the fight around an objective to take it (not take it while losing the fight).
                val enemyNear = bySide[1 - h.side].any { it.alive(now) && it.visible && dist(it, h) < 50f }
                if (enemyNear) continue
                val dps = (h.atk() * h.attackSpeed() + h.apPower() * 20f) * (1f + 0.04f * h.z(Phase.OBJECTIVE))
                o.hp -= dps * DTF; o.dmgBy[h.side] += dps * DTF
                h.lastCombat = now - 3
            }
            // The monster hits the healthiest attacker.
            tank?.let { tk -> tk.hp -= (60f + now / 60f * 5f) * (1f - tk.resist()) * DMG_PACE * DTF; if (tk.hp <= 0f) die(tk, null) }
            if (o.capture && (at0 > 0) != (at1 > 0)) { o.hp = 0f; o.dmgBy[if (at0 > 0) 0 else 1] = 1f }
            if (o.hp <= 0f) takeObjective(o)
        }
    }

    fun takeObjective(o: Obj) {
        var side = if (o.dmgBy[0] >= o.dmgBy[1]) 0 else 1
        // Smite / Retribution contest: the other jungler can steal it.
        if (R.smite) {
            val other = bySide[1 - side].firstOrNull { it.alive(now) && hypot(it.x - o.x, it.y - o.y) < 60f && it.spellOf("smite") >= 0 }
            val mine = bySide[side].firstOrNull { it.alive(now) && hypot(it.x - o.x, it.y - o.y) < 60f && it.spells.any { s -> s.effect == "smite" } }
            mine?.spellOf("smite")?.takeIf { it >= 0 }?.let { useSpell(mine, it) }
            if (other != null) {
                val steal = 0.18f + 0.06f * other.clutch - 0.05f * (mine?.clutch ?: -1f) - (if (mine != null && mine.spellOf("smite") >= 0) 0.1f else 0f)
                useSpell(other, other.spellOf("smite"))
                val attackedSide = side
                if (rng.chance(steal.coerceIn(0.03f, 0.6f).toDouble())) { side = 1 - side; ev(Ev(now, "steal", side, other.pc.p.id, x = o.idx)) }
                if (t.id=="mlbb" && (o.o.id=="turtle" || o.o.id=="lord")) {
                    riverDuels.add(other.pc.p.id)
                    riverDuels.add(mine?.pc?.p?.id ?: -1)
                    riverDuels.add((if (o.o.id=="lord") 2 else 0) + (if (side!=attackedSide) 1 else 0))
                }
            }
        }
        o.alive = false
        o.next = now + (o.o.respawn * 60 * (patch?.objRespawn(o.o.id) ?: 1.0)).toInt()
        val taker = bySide[side].filter { it.alive(now) }.minByOrNull { hypot(it.x - o.x, it.y - o.y) + (if (it.jungler) -30f else 0f) }
        if (taker != null) stat(taker, OBJ, 1.0)
        ev(Ev(now, "obj", side, taker?.pc?.p?.id ?: -1, x = o.idx, m = kindCode(o.kind), n = MobaEngine.packPos(o.x, o.y), text = o.kind?.name ?: o.o.name))
        val mod = (patch?.objValue(o.o.id) ?: 1.0).toFloat()
        objKills[o.o.id] = (objKills[o.o.id] ?: 0) + 1
        objTakes.add((if (o.kind != null) kindCode(o.kind) else 500 + o.idx) * 2 + side)
        // The first neutral objective (a monster: Dota's Wisdom Runes are captured, not slain).
        if (foTeam < 0 && o.o.kind != "xp") { foTeam = side; foAt = now; foCode = objTakes.last() / 2 }
        if (kindsOf(o.o.id).isNotEmpty()) { takeKinds(o, side, taker, mod); return }
        val v = (o.o.value * mod).toFloat()
        val team = bySide[side]
        when (o.o.kind) {
            "gold" -> for (h in team) addGold(h, v)
            "stack" -> { val n = (stacks[side][o.o.id] ?: 0) + 1; stacks[side][o.o.id] = n; if (o.o.maxStacks > 0 && n == o.o.maxStacks && o.o.soul > 0) soul[side] += (o.o.soul * mod).toFloat() }
            "push" -> { pushUntil[side] = now + (if (o.o.major) 150 else 90); buffUntil[side] = pushUntil[side]; buffVal[side] = max(buffVal[side], v * 0.25f); for (h in team) addGold(h, gpmPerSec() * 40f) }
            "siege" -> siegeUntil[side] = now + 120
            "aegis" -> (team.filter { it.alive(now) }.maxByOrNull { it.earned } ?: team.firstOrNull())?.aegis = true
            "execute" -> executeUntil[side] = now + 150
            "xp" -> for (h in team) addXp(h, 0.9)
            "buff" -> { buffUntil[side] = now + 150; buffVal[side] = max(buffVal[side], v * 0.6f) }
        }
    }

    /**
     * The kind of an objective that spawns now. Elemental drakes follow League of Legends: the first
     * two are of different random elements, the third's element becomes the rift's and every later
     * drake is of it. Other objectives have one kind (Dota 2 Roshan drops by kill count instead).
     */
    fun spawnKind(objId: String): dev.uem.em.titles.NeutralDef? {
        val kinds = kindsOf(objId).filter { !it.killerOnly && it.fromKill <= 1 }
        if (kinds.isEmpty()) return null
        if (kinds.size == 1) return kinds.first()
        // A real objective and the forms patches added spawn in turn.
        if (objId != "drake") { val n = spawnCount[objId] ?: 0; spawnCount[objId] = n + 1; return kinds[n % kinds.size] }
        riftKind?.let { r -> kinds.firstOrNull { it.id == r }?.let { return it } }
        val fresh = kinds.filter { it.id !in drakeSeen }.ifEmpty { kinds }
        val k = fresh[rng.int(0, fresh.size - 1)]
        drakeSeen.add(k.id)
        if (drakeSeen.size >= 3) riftKind = k.id
        return k
    }

    /** What slaying an objective gives: the spawned kind, the last hitter's own reward, Roshan's drops. */
    fun takeKinds(o: Obj, side: Int, taker: Hero?, patchMod: Float) {
        val kills = objKills[o.o.id] ?: 1
        val given = ArrayList<dev.uem.em.titles.NeutralDef>()
        o.kind?.let { given.add(it) }
        for (k in kindsOf(o.o.id)) if (k !in given && (k.killerOnly || o.kind == null) && kills >= k.fromKill) given.add(k)
        for (k in given) applyKind(k, side, if (k.killerOnly) taker else null, patchMod)
        val n = (stacks[side][o.o.id] ?: 0) + 1
        stacks[side][o.o.id] = n
        // Soul: the team's fourth drake gives the soul of the rift's element.
        val soulDef = (riftKind?.let { r -> kindsOf(o.o.id).firstOrNull { it.id == r } } ?: o.kind)
        if (soulDef != null && soulDef.soulAt > 0 && n >= soulDef.soulAt && !soulTaken[side]) {
            soulTaken[side] = true
            if (soulGated) for (e in objs) if (e.o.id == "elder" && !e.alive) e.next = minOf(maxOf(e.next, 0), now + (e.o.respawn * 60).toInt())
            val m = (dev.uem.em.titles.Neutrals.mod(world, soulDef.id) * patchMod).toFloat()
            for ((key, v) in soulDef.soul) STAT_INDEX[key]?.let { tPerm[side][it] += (v * m).toFloat() } ?: run { if (key == "shield") for (h in bySide[side]) if (h.alive(now)) { h.shield = max(h.shield, h.maxHp * v.toFloat() * m); h.shieldUntil = nowF + 60f } }
            ev(Ev(now, "soul", side, m = kindCode(soulDef), text = soulDef.soulName))
            objTakes.add((1000 + kindCode(soulDef)) * 2 + side)
        }
    }

    fun applyKind(k: dev.uem.em.titles.NeutralDef, side: Int, only: Hero?, patchMod: Float) {
        val m = (dev.uem.em.titles.Neutrals.mod(world, k.id) * patchMod).toFloat()
        val team = if (only != null) listOf(only) else bySide[side]
        val v = FloatArray(NS)
        for ((key, x) in k.stats) STAT_INDEX[key]?.let { v[it] += (x * m).toFloat() }
        // Patch changes scale every number of the buff, gold, experience and empowered-minion time included.
        val nm = dev.uem.em.titles.Neutrals.mod(world, k.id)
        val gold = (k.stats["gold"] ?: 0.0) * nm; val xp = (k.stats["xp"] ?: 0.0) * nm
        for (h in team) {
            if (gold > 0) addGold(h, (gold * itemScale).toFloat())
            if (xp > 0) addXp(h, xp)
        }
        k.stats["push"]?.let { pushUntil[side] = max(pushUntil[side], now + (it * nm).toInt()); for (h in team) addGold(h, gpmPerSec() * 20f) }
        k.stats["shield"]?.let { sh -> for (h in team) if (h.alive(now)) { h.shield = max(h.shield, h.maxHp * (sh * m).toFloat()); h.shieldUntil = nowF + (if (k.duration > 0) k.duration else 60) } }
        if ((k.stats["aegis"] ?: 0.0) > 0) (only ?: team.filter { it.alive(now) }.maxByOrNull { it.earned })?.aegis = true
        if ((k.stats["cheese"] ?: 0.0) > 0) (only ?: team.firstOrNull())?.cheese = true
        if ((k.stats["refresher"] ?: 0.0) > 0) (only ?: team.firstOrNull())?.refresher = true
        if (v.all { it == 0f }) return
        if (k.duration == 0 && !k.endsOnDeath && only == null) { for (i in 0 until NS) tPerm[side][i] += v[i]; return }
        // A killer's drop (shard) is the hero's own for the rest of the game.
        val until = if (k.duration > 0) now + k.duration else Int.MAX_VALUE
        for (h in team) if (h.alive(now)) { h.hbuffs.add(HBuff(k.id, v, until, k.endsOnDeath)); h.retally() }
    }

    // ---------------------------------------------------------------------------- structures
    fun tickStructures() {
        for (st in active) {
            if (st.dead || !st.shoots) continue
            val side = st.s.team
            val rng0 = 45f
            // Minions in range first, then heroes who are attacking under it.
            var target: Hero? = null
            val li = st.laneIdx
            val enemyPacket = if (li >= 0) frontPacket(li, 1 - side)?.takeIf { abs(it.f - st.f) < 0.05f } else null
            var dives = false
            for (h in bySide[1 - side]) {
                if (!h.alive(now) || abs(h.x - st.s.x) > rng0 || abs(h.y - st.s.y) > rng0) continue
                if (hypot(h.x - st.s.x, h.y - st.s.y) > rng0) continue
                val diving = h.lastCombat >= now - 2 && bySide[side].any { it.alive(now) && it.dmgBy[h.gi] >= now - 2 && hypot(it.x - st.s.x, it.y - st.s.y) < rng0 + 10f }
                // Whoever attacks a defender is shot first, else the healthiest of those in reach: a team sends in the one who can take it. (The tower
                // used to shoot the first of the five in list order until they were dead: three deaths a game in League of Legends without a killer.)
                if ((enemyPacket == null || diving) && (target == null || diving && !dives || diving == dives && h.hp > target.hp)) { target = h; dives = diving }
            }
            if (target != null) { target.towerAt = now; damage(null, side, target, R.towerDps * (1f + now / 1800f) * 0.75f * DTF, 2) }
            else if (enemyPacket != null) { val k = 0.7f * DTF / enemyPacket.hp; enemyPacket.n -= k; MobaEngine.farmAcc?.let { a -> a[(1 - side) * 16 + 11] += k.toDouble() } }
        }
        // Minions and heroes damage exposed structures.
        for (li in 0..2) for (side in 0..1) {
            val st = frontStruct(1 - side, li)
            val p = frontPacket(li, side)
            if (st != null && p != null && abs(p.f - st.f) < 0.05f) hitStruct(st, side, p.n * p.hp * p.push * (if (p.sup) 30f else 14f) * (if (siegeUntil[side] > now) 1.5f else 1f) * (1f + (now / 60f / cfg.avgLength.toFloat()) * 0.8f) * R.paceMul.toFloat() * 1.3f * overtime() * DTF, null)
        }
        for (h in heroes) {
            if (!h.alive(now) || h.task == 4) continue
            for (st in active) {
                if (st.dead || st.s.team == h.side || abs(h.x - st.s.x) > 40f || abs(h.y - st.s.y) > 40f) continue
                // Heroes only hit a structure when nobody is fighting them. In an open base they also hit it between blows
                // (a fifth of the pace): the game is there to be ended.
                val fighting = h.lastCombat >= now - DT && h.focus >= 0
                if (fighting && st.s.lane != null) continue
                hitStruct(st, h.side, h.atk() * h.attackSpeed() * (if (fighting) 0.2f else 1f) * (if (siegeUntil[h.side] > now) 1.4f else 1f) * (1f + 0.03f * h.z(Phase.OBJECTIVE)) * 1.25f * R.paceMul.toFloat() * DTF, h)
                break
            }
        }
    }

    fun hitStruct(st: Struct, side: Int, dmg0: Float, h: Hero?) {
        if (st.dead || dmg0 <= 0f) return
        val dmg = dmg0 * (1f + (h?.st(STRUCT) ?: tPerm[side][STRUCT]))
        st.hp -= dmg
        val pct = (st.hp / st.maxHp * 100).roundToInt().coerceIn(0, 100)
        if (pct <= st.lastPct - 10 || st.hp <= 0f) { st.lastPct = pct; ev(Ev(now, "shp", side, x = st.s.idx, a = pct)) }
        if (st.hp <= 0f) destroy(st, side, h)
    }

    fun destroy(st: Struct, side: Int, h: Hero?) {
        if (st.dead) return
        st.dead = true; st.deadAt = now; st.hp = 0f
        if (st.s.kind == "tower" && st.s.lane != null) { towersLost[st.s.team]++; if (ftTeam < 0) { ftTeam = side; ftAt = now } }
        refreshActive()
        val near = bySide[side].filter { it.alive(now) && hypot(it.x - st.s.x, it.y - st.s.y) < 80f }
        // The structure counts for one player: the last hero to hit it, else the closest.
        if (st.s.kind == "tower") (h ?: near.minByOrNull { hypot(it.x - st.s.x, it.y - st.s.y) } ?: bySide[side].firstOrNull())?.let { stat(it, TOWERS, 1.0) }
        for (x in bySide[side]) addGold(x, gpmPerSec() * 60f * 0.18f)
        for (x in near) addGold(x, gpmPerSec() * 60f * 0.25f)
        when {
            st.s.kind == "core" -> { winner = side; ev(Ev(now, "core", side, a = 1, n = st.s.idx)) }
            st.s.lane == null || st.s.kind == "inhibitor" || st.s.kind == "barracks" -> ev(Ev(now, "base", side, a = structs.count { it.s.team == st.s.team && it.dead && (it.s.lane == null || it.s.kind != "tower") }, n = st.s.idx))
            else -> ev(Ev(now, "tower", side, x = st.laneIdx, a = laneStructs[st.s.team][st.laneIdx].count { it.dead }, n = st.s.idx))
        }
    }

    // --------------------------------------------------------------------------- team planning
    val plan = IntArray(2) // 0 laning/farm, 1 group+push, 2 objective, 3 defend
    val planLane = IntArray(2)
    val planObj = IntArray(2) { -1 }

    /** The coach call holding for [side] now (live games), or null. */
    fun callOf(side: Int): String? {
        if (opts.calls.isEmpty()) return null
        var c: Triple<Int, Int, String>? = null
        for (x in opts.calls) if (x.second == side && x.first <= now && now - x.first < MobaEngine.CALL_SECONDS && (c == null || x.first >= c.first)) c = x
        return c?.third
    }

    fun teamPower(side: Int): Float { var p = 0f; for (h in bySide[side]) if (h.alive(now)) p += h.power(); return p }
    /** Seconds ahead a team reads the enemy's death timers when it decides to dive a base. */
    val RESPAWN_WATCH = 10
    /** Heroes of [side] alive now or back from the fountain within [secs]. */
    fun soonAlive(side: Int, secs: Int): Int { var n = 0; for (h in bySide[side]) if (h.alive(now) || h.deadUntil - now <= secs) n++; return n }
    /** The power of [side]'s heroes back within [secs] (they respawn at full health). */
    fun soonPower(side: Int, secs: Int): Float { var p = 0f; for (h in bySide[side]) if (!h.alive(now) && h.deadUntil - now <= secs) p += h.power() / 0.35f; return p }
    /** Tuning aid: a team's damage a second (k = 0) or effective health (k = 1) at full health, form excluded. */
    fun gear(side: Int, k: Int): Int { var p = 0f; for (h in bySide[side]) p += if (k == 0) (h.atk() * h.attackSpeed() * 1.4f + h.apPower() * 55f) / teamForm[side] else h.maxHp / (1f - h.resist()); return p.toInt() }

    val planSince = IntArray(2)
    /** Until when a team that just sieged resets its waves and camps (see MobaEngine.PUSH_REST), and its siege seconds since. */
    val restUntil = IntArray(2)
    val siegeSecs = IntArray(2)
    val pow = FloatArray(2)
    /** Ganks per lane so far (junglers spread their pressure) and each jungler's favoured side this game. */
    val laneGanks = Array(2) { IntArray(3) }
    val plannedFarm = BooleanArray(2) { s -> t.id=="dota2" && teams[s].calls.keys.any { it.startsWith("farm") } }
    val smokeReady = IntArray(2)
    val smokeUntil = IntArray(2)
    val gankSide = IntArray(2) { s -> MatchCalls.lane(teams[s].calls, if ((teams[s].team.id * 31 + teams[1 - s].team.id + s) % 2 == 0) 0 else 2) }

    /**
     * After the laning phase: an enemy farming a side lane alone, deep toward our half, gets
     * collapsed on by our nearest healthy heroes (two or three). This is how split-pushers and
     * side-laners die in real games; without it the top / EXP lane was almost never caught.
     */
    fun huntCheck(side: Int) {
        if (now / 60.0 < cfg.laneEnd) return
        if (bySide[side].any { it.huntUntil > now }) return
        val aggression = teams[side].aggression / 100.0
        val macro = ((teams[side].phase[Phase.MACRO.ordinal] - 68) / 14).coerceIn(-2.5, 2.5)
        for (e in bySide[1 - side]) {
            if (!e.alive(now) || !e.visible || e.task != 0 || e.recallUntil > 0) continue
            val li = map.laneIds.indexOf(e.laneMap)
            if (li < 0 || li == 1) continue
            if (bySide[1 - side].any { it !== e && it.alive(now) && hypot(it.x - e.x, it.y - e.y) < 200f }) continue
            val deep = if (side == 0) 1f - laneFront(li, 1 - side) else laneFront(li, 1 - side)
            if (deep < 0.32f) continue
            // A split-pusher drawing pressure is the usual target: teams send people to catch him.
            // A team ahead controls the map and collapses with confidence; a team behind risks it less often.
            val pr = (pow[side] / max(1f, pow[1 - side])).toDouble().let { it * it }.coerceIn(0.45, 1.5)
            if (!rng.chance(((0.3 + aggression * 0.18 + macro * 0.03 + (if (e.idx == 0) 0.08 else 0.0)) * pr).coerceIn(0.05, 0.75))) continue
            val hunters = bySide[side].filter { it.alive(now) && it.hpPct() > 0.55f && it.task != 3 && it.task != 4 && it.recallUntil == 0 && it.lastCombat < now - 3 }
                .sortedBy { hypot(it.x - e.x, it.y - e.y) }.take(if (e.idx == 0 || e.power() > teamPower(1 - side) / 5f) 3 else 2)
            if (hunters.size < 2 || hypot(hunters[0].x - e.x, hunters[0].y - e.y) > 650f) continue
            for (x in hunters) { x.huntTarget = e.gi; x.huntUntil = now + 25 }
            e.huntedAt = now
            MobaEngine.dbg?.incrementAndGet(3 + li)
            return
        }
    }

    /**
     * Wave catching: while the team groups to siege one lane, a core (the laner of that side, else the carry, else the
     * nearest) catches a side wave that is pushing into our half when no enemy is near it, as pro teams do. Without it
     * the side waves died at our towers or fed the defenders, and losing teams ended games with more creep score than
     * the winners (MLBB -21%, HoK -48%, Wild Rift -29% for the winners; see FarmDiagTest).
     */
    fun catchCheck(side: Int) {
        // The mobile MOBAs only: in LoL the winners already farmed as much as the losers, and catching widened the gap
        // (2% → 5%) and gave losing mid laners and supports more 7+ death games than pro play (BoxScoreTest); Dota 2 even.
        if (t.id == "lol" || t.id == "dota2") return
        if (now / 60.0 < cfg.laneEnd) return
        // The team ahead controls the map and catches the side waves; a team behind is the one being sieged.
        if (teamGold[side] < teamGold[1 - side]) return
        // One catcher at a time; two when well ahead with everyone up (the rest of the team still outnumbers the enemy).
        val alive = bySide[side].count { it.alive(now) }
        if (alive < 4) return
        val most = if (MobaEngine.CATCH_TWO && alive == 5 && teamGold[side] > teamGold[1 - side] * 1.1f) 2 else 1
        var catching = 0
        for (h in bySide[side]) if (h.catchUntil > now && h.alive(now)) catching++
        if (catching >= most) return
        var bestLane = -1; var bestInto = 0f
        for (li in 0..2) {
            if (li == planLane[side]) continue
            if (catching > 0 && bySide[side].any { it.catchUntil > now && it.alive(now) && it.catchLane == li }) continue
            val ep = frontPacket(li, 1 - side) ?: continue
            if (ep.n < 2f) continue
            // How far the enemy wave is into our half (0 at the middle of the lane).
            val into = if (side == 0) 0.5f - ep.f else ep.f - 0.5f
            if (into < -MobaEngine.CATCH_INTO) continue
            laneXY(map.laneIds[li], ep.f, tmp)
            val x = tmp[0]; val y = tmp[1]
            if (bySide[1 - side].any { it.alive(now) && it.visible && abs(it.x - x) < 220f && abs(it.y - y) < 220f }) continue
            if (bestLane < 0 || into > bestInto) { bestInto = into; bestLane = li }
        }
        if (bestLane < 0) return
        laneXY(map.laneIds[bestLane], frontPacket(bestLane, 1 - side)!!.f, tmp)
        val x = tmp[0]; val y = tmp[1]
        var pick: Hero? = null; var pv = Float.MAX_VALUE
        for (h in bySide[side]) {
            if (!h.alive(now) || h.supportCls || h.jungler || h.hpPct() < 0.5f || h.huntUntil > now || h.recallUntil > 0 || h.catchUntil > now) continue
            val v = hypot(h.x - x, h.y - y) - (if (map.laneIds.indexOf(h.laneMap) == bestLane) 300f else 0f) - (if (h.marksman) 120f else 0f)
            if (v < pv) { pv = v; pick = h }
        }
        pick?.let { it.catchLane = bestLane; it.catchUntil = now + 25 }
    }

    /**
     * With the enemy at an objective: go and fight for it unless our own target is worth more, or worth as much
     * and we are already standing at it (then the objectives are traded, as teams do when the map splits).
     */
    /** How much a team wants an objective: the major ones most, then those that push lanes (Overlord, Herald), then the rest. */
    private fun objValue(o: Obj) = if (o.o.major) 2.0 else if (o.o.kind == "push") 1.4 else 1.0

    private fun contestRather(side: Int, enemyObj: Obj, myBest: Int): Boolean {
        if (myBest < 0 || myBest == enemyObj.k) return true
        val mine = objs.firstOrNull { it.k == myBest } ?: return true
        if (objValue(enemyObj) != objValue(mine)) return objValue(enemyObj) > objValue(mine)
        val atMine = bySide[side].count { it.alive(now) && hypot(it.x - mine.x, it.y - mine.y) < 90f } >= 2
        return !atMine
    }

    /** The objective both teams stand at without fighting (-1: none) and for how many seconds. */
    var standK = -1
    var standSecs = 0
    var lastDeath = -99
    /** Until when a fight that ends a stand-off is on: both teams go in on an even footing. */
    var clashUntil = 0
    /** The objective each team gave up in a stand-off, and until when it leaves it alone. */
    val yieldObj = IntArray(2) { -1 }
    val yieldUntil = IntArray(2)

    /**
     * Both teams at the same objective, each waiting for an edge the other will not give it. Pro stand-offs last half a
     * minute to a minute and a half; then somebody goes in, or the weaker side gives the objective up and plays elsewhere
     * on the map. Runs with [planTeams], every 4 seconds.
     */
    fun standOff() {
        val k = if (plan[0] == 2 && plan[1] == 2 && planObj[0] == planObj[1] && objs[planObj[0]].alive) planObj[0] else -1
        // Poking, and a duel beside the pit, do not stop the clock: somebody dying does.
        var facing = k >= 0 && now - lastDeath > 12
        if (facing) for (side in 0..1) {
            val o = objs[k]
            var n = 0
            for (h in bySide[side]) if (h.alive(now) && abs(h.x - o.x) < 90f && abs(h.y - o.y) < 90f) n++
            if (n < 2) facing = false
        }
        if (k != standK) { standK = k; standSecs = 0 }
        if (!facing) { standSecs = if (now - lastDeath <= 12) 0 else max(0, standSecs - 4); return }
        standSecs += 4
        if (standSecs < MobaEngine.STAND_OFF) return
        val weak = if (pow[0] <= pow[1]) 0 else 1
        val r = (pow[weak] / max(1f, pow[1 - weak])).toDouble()
        // The further behind, the likelier it walks away; two even teams fight it out sooner or later.
        if (rng.chance(((1.0 - r) * 0.8).coerceIn(0.02, 0.3))) { yieldObj[weak] = k; yieldUntil[weak] = now + 45; standSecs = 0; return }
        val nerve = (teams[0].aggression + teams[1].aggression) / 200.0
        if (rng.chance(0.1 + nerve * 0.15 + (standSecs - MobaEngine.STAND_OFF) * 0.006)) { clashUntil = now + 14; standSecs = 0 }
    }

    fun planTeams() {
        val m = now / 60.0
        pow[0] = teamPower(0); pow[1] = teamPower(1)
        for (side in 0..1) behind[side] = if (now < laneEndS || careful <= 0f) 0f else ((0.95f - teamGold[side] / max(1f, teamGold[1 - side])) / 0.2f).coerceIn(0f, 1f) * careful
        standOff()
        for (side in 0..1) {
            val tc = teams[side]
            val macro = ((tc.phase[Phase.MACRO.ordinal] - 68) / 14).coerceIn(-2.5, 2.5)
            val alive = bySide[side].count { it.alive(now) }
            val enemyAlive = bySide[1 - side].count { it.alive(now) }
            val ratio = pow[side] / max(1f, pow[1 - side])
            // Defend a structure under siege.
            var threatened = -1
            for (st in active) {
                if (st.s.team != side) continue
                var n = 0
                for (e in bySide[1 - side]) if (e.alive(now) && abs(e.x - st.s.x) < 85f && abs(e.y - st.s.y) < 85f) n++
                if (n >= 2) threatened = if (st.laneIdx >= 0) st.laneIdx else 1
            }
            // Objective worth taking now (better macro teams start earlier and more precisely).
            var bestObj = -1
            var bestVal = 0.0
            for (o in objs) {
                if (!o.alive && !(o.next - now in 0..20)) continue
                if (yieldUntil[side] > now && yieldObj[side] == o.k) continue
                val pit = o.o.id=="roshan" && "pit" in tc.calls
                val value = objValue(o) * (if (m < cfg.laneEnd) 0.75 else 1.0) * (if (pit) 1.45 else 1.0)
                val adv = (alive - enemyAlive) * 0.8 + (ratio - 1) * 2.2 + macro * 0.2 + (tc.aggression - 50) / 150.0
                // Nearer objectives first (each side's own Wisdom shrine and Tormentor).
                val near = hypot(o.x - fountain(side)[0], o.y - fountain(side)[1]) / 1000f
                val setup=when(tc.calls["setup"]) { "Set up early" -> .2; "Trade for towers" -> -.25; else -> 0.0 }
                val score = value * (0.55 + adv + setup) - (if (objs.count { it.idx == o.idx } > 1) near * 0.6 else 0.0)
                if (score > bestVal) { bestVal = score; bestObj = o.k }
            }
            val old = plan[side]
            // The enemy is taking an objective: a team that is not clearly weaker goes to contest it (the fight decides who gets it).
            val enemyObj = if (plan[1 - side] == 2) objs.firstOrNull { it.k == planObj[1 - side] && it.alive && !(yieldUntil[side] > now && yieldObj[side] == it.k) } else null
            val enemyThere = enemyObj != null && bySide[1 - side].count { it.alive(now) && hypot(it.x - enemyObj.x, it.y - enemyObj.y) < 90f } >= 2
            // A siege that ran its minute ends in a reset: the team farms its waves and camps before it groups again
            // (pro teams set up the next push with the side waves; a team grouped all game long left them to the enemy).
            val forced = alive > enemyAlive + 1 || pushUntil[side] > now || m > cfg.avgLength * 1.1
            // A minute of sieging in all (lane changes included; planTeams runs every 4 seconds).
            if (old == 1) siegeSecs[side] += 4
            if (MobaEngine.PUSH_REST > 0 && siegeSecs[side] >= 60 && !forced) { restUntil[side] = now + MobaEngine.PUSH_REST; siegeSecs[side] = 0 }
            val resting = now < restUntil[side] && !forced && ratio < 1.3f
            // In League, use a late two-player advantage to end instead of
            // detouring to a neutral objective. Still defend and check respawns.
            // In every game: with the enemy's base open and the numbers there, end it (a team that had won the fight in
            // the enemy base used to plan the next objective instead).
            val baseOpen = active.any { it.s.team != side && it.s.lane == null }
            val closeOut = alive >= 3 && ratio > 1.1 && (t.id == "lol" && m >= 25 && alive >= soonAlive(1 - side, RESPAWN_WATCH) + 2 ||
                baseOpen && alive > soonAlive(1 - side, RESPAWN_WATCH))
            if (threatened >= 0 && m > 2.5 && ratio > 0.45) { plan[side] = 3; planLane[side] = threatened }
            else if (!closeOut && enemyThere && alive >= 3 && ratio > 0.8 - macro * 0.03 && (m >= cfg.laneEnd * 0.4) && contestRather(side, enemyObj!!, bestObj)) { plan[side] = 2; planObj[side] = enemyObj.k }
            else if (!closeOut && bestObj >= 0 && bestVal > 0.85 - macro * 0.06 && alive >= 3 && (m >= cfg.laneEnd * 0.4)) { plan[side] = 2; planObj[side] = bestObj }
            else if (m >= cfg.laneEnd && alive >= 3 && !resting && (ratio > 1.0 + MobaEngine.GROUP_EDGE - macro * 0.03 || forced)) {
                // Group and push: keep the lane until its front structure falls (or a minute passes).
                val cur = planLane[side]
                val curDone = old != 1 || now - planSince[side] > 60 || frontStruct(1 - side, cur) == null && baseStructs[1 - side].all { it.dead }
                if (curDone) {
                    var best = 1; var bv = Float.MAX_VALUE
                    for (li in 0..2) {
                        val st = frontStruct(1 - side, li) ?: (baseStructs[1 - side].firstOrNull { !it.dead } ?: cores[1 - side])
                        // An open base comes first: go for the base towers / core through the broken lane.
                        val v = if (st.s.lane == null) -1f + st.hp / st.maxHp else st.hp / st.maxHp * 2000f + abs(laneFront(li, side) - (if (st.f >= 0) st.f else if (side == 0) 0.95f else 0.05f)) * 2500f
                        if (v < bv) { bv = v; best = li }
                    }
                    planLane[side] = best; planSince[side] = now
                }
                // The high ground (last lane towers, base towers, the core shoot too in MLBB / HoK): pro teams go up
                // with a numbers advantage, a buffed wave or a clear lead, not into full defences and respawning defenders.
                val target = frontStruct(1 - side, planLane[side]) ?: (baseStructs[1 - side].firstOrNull { !it.dead } ?: cores[1 - side])
                val highGround = target.s.lane == null || target.s.tier >= 3
                // The defenders about to respawn count too: their fountain is beside the base, and pro teams read the
                // death timers before going up (diving into the respawn wave was where winning teams died most late on).
                val enemySoon = soonAlive(1 - side, RESPAWN_WATCH)
                val ratioSoon = pow[side] / max(1f, pow[1 - side] + soonPower(1 - side, RESPAWN_WATCH))
                val canDive = alive > enemySoon || (pushUntil[side] > now && alive >= enemySoon) || ratioSoon > 1.25 || m > cfg.avgLength * 1.6
                val dive=when(tc.calls["siege"]) {
                    "Wait for Aegis" -> canDive && (bySide[side].any { it.aegis && it.alive(now) } ||
                        alive>=enemySoon+2 || m>cfg.avgLength*1.35)
                    "Push the lead" -> canDive || (alive>=enemySoon && ratioSoon>1.12)
                    else -> canDive
                }
                plan[side] = if (highGround && !dive) 0 else 1
            } else plan[side] = 0
            if (tc.calls["pit"]=="Smoke approach" && plan[side]==2 && old!=2 &&
                objs[planObj[side]].o.id=="roshan" && now>=smokeReady[side]) {
                smokeUntil[side]=now+16
                smokeReady[side]=now+180
            }
            // The coach's call (live games) overrides the team's own plan while it holds.
            when (callOf(side)) {
                "safe" -> if ((plan[side] == 1 || plan[side] == 2) && ratio < 1.15) plan[side] = 0
                "fight" -> if (alive >= 4 && m >= cfg.laneEnd * 0.5 && plan[side] == 0) plan[side] = 1
                "objective" -> if (bestObj >= 0 && alive >= 3 && plan[side] != 3) { plan[side] = 2; planObj[side] = bestObj }
                "split" -> if (plan[side] != 3 && alive >= 3) {
                    // The side lane whose front structure is weakest.
                    plan[side] = 1
                    planLane[side] = listOf(0, 2).minByOrNull { li -> frontStruct(1 - side, li)?.let { it.hp / it.maxHp } ?: 2f } ?: 0
                }
                "end" -> if (alive >= 3 && plan[side] != 3) { plan[side] = 1; pushUntil[side] = max(pushUntil[side], now + 15) }
            }
            if (plan[side] != old) planSince[side] = now
            if (plan[side] <= 1) huntCheck(side)
            if (plan[side] == 1 || (MobaEngine.CATCH_OBJ && plan[side] == 2)) catchCheck(side)
            MobaEngine.farmAcc?.let { a -> a[side * 16 + 6 + plan[side]] += 4.0; if (bySide[side].any { it.catchUntil > now }) a[side * 16 + 12] += 4.0 }
        }
    }

    // ------------------------------------------------------------------------------- hero ticks
    fun tickHero(h: Hero) {
        if (!h.alive(now)) {
            if (now == h.deadUntil - 1) Unit
            // Dota 2 buyback when the base is under siege.
            if (cfg.buyback && BB >= 0 && h.bbReady <= nowF && h.deadUntil - now > 20) {
                val cost = 200f + 60f * now / 60f
                val siege = bySide[1 - h.side].count { it.alive(now) && hypot(it.x - fountain(h.side)[0], it.y - fountain(h.side)[1]) < 380f } >= 3
                if (siege && teams[h.side].calls["buyback"]!="Spend on items" && h.gold > cost + 400f && rng.chance((0.35 + h.clutch * 0.08).coerceIn(0.1, 0.8))) {
                    h.gold -= cost; h.bbReady = nowF + 480f; stat(h, BB, 1.0)
                    h.deadUntil = now; ev(Ev(now, "buyback", h.side, h.pc.p.id))
                }
            }
            if (h.alive(now)) respawn(h)
            return
        }
        if (h.hp <= 0f) { if (h.deaths > 0) respawn(h) else return }
        // Regeneration, damage over time, mana.
        if (h.dotUntil > nowF) damage(heroes.getOrNull(h.dotBy), 1 - h.side, h, h.dotDps * DTF, 1)
        if (!h.alive(now)) return
        h.mana = min(h.maxMana, h.mana + (2f + 0.4f * h.plevel) * DTF)
        val inBase = inFountain(h.x, h.y, h.side)
        // The enemy's fountain shoots intruders, as in every one of these games: a hero who strayed in leaves at once.
        val intruder = !inBase && inFountain(h.x, h.y, 1 - h.side)
        if (intruder) { damage(null, 1 - h.side, h, h.maxHp * 0.18f * DTF, 2); if (!h.alive(now)) return }
        if (inBase) { h.baseAt = now; h.hp = min(h.maxHp, h.hp + h.maxHp * 0.12f * DTF); h.mana = h.maxMana; shop(h) }
        else if (h.lastCombat < now - 6) h.hp = min(h.maxHp, h.hp + h.maxHp * 0.004f * DTF)
        if (h.st(REGEN) > 0f) h.hp = min(h.maxHp, h.hp + (h.maxHp - h.hp) * h.st(REGEN) / 5f * DTF)
        if (h.hbuffs.isNotEmpty() && h.hbuffs.removeAll { it.until <= now }) h.retally()
        if (h.shieldUntil <= nowF) h.shield = 0f
        // Passive gold, in-lane purchases and the Dota courier.
        // A support economy for the designated position, independent of class.
        // The early stipend ends at three purchases or 18 minutes, so it cannot
        // keep scaling an established build. Carries still take the last hits.
        val stipend = if (h.pos == dev.uem.em.titles.RoleMeta.SUPPORT && h.items < 3 && now < 1080)
            when (t.id) { "wildrift" -> 0.085f; "hok", "lol" -> 0.045f; else -> 0f }
        else 0f
        addGold(h, gpmPerSec() * (0.25f + stipend) * DTF)
        if (R.courier && now % 60 == 0) shop(h)
        // Spending uses the same build choices, stat updates and replay events as the fountain.
        // Skip catalogue work until a purchase is possible. Revisit the first-item fallback every six seconds.
        if (R.shopAnywhere && !inBase && h.items < 6) {
            val next = h.nextItem
            if (next != null && h.gold >= next.cost * itemScale ||
                now % 6 == 0 && (next == null || h.items == 0 && now >= 420)) shop(h)
        }
        if (now % 60 == 0) addXp(h, if (h.supportCls) 0.25 else 0.15)
        // Cleanse / Purify out of crowd control when enemies are close.
        if (h.cc(nowF) && h.spells.isNotEmpty()) h.spellOf("cleanse").takeIf { it >= 0 && nearestEnemyDist(h) < 60f }?.let { h.stunUntil = 0f; h.rootUntil = 0f; h.slowUntil = 0f; useSpell(h, it) }
        if (h.cc(nowF)) return
        if (intruder) { h.focus = -1; h.recallUntil = 0; val f = fountain(h.side); moveTo(h, f[0], f[1]); return }
        // Recalling.
        if (h.recallUntil > 0) {
            if (h.lastCombat >= now - DT) h.recallUntil = 0
            else if (now >= h.recallUntil) { val f = fountain(h.side); h.x = f[0]; h.y = f[1]; h.recallUntil = 0; ev(Ev(now, "recall", h.side, h.pc.p.id)) }
            return
        }
        // Shot by an enemy tower with no wave to take its attention and not healthy enough to stay: step out
        // of its range (pro players rarely die to towers; only a dive for a sure kill stays in).
        if (h.towerAt >= now - DT * 2 && h.hpPct() < (if (now / 60.0 < cfg.laneEnd) 0.65f else MobaEngine.TOWER_STEP)) {
            val f = fountain(h.side)
            h.focus = -1
            moveTo(h, f[0], f[1])
            return
        }
        // Fight or flight.
        if (fight(h)) return
        // Map awareness: after laning, a hero alone in the enemy half backs off when enemies gather toward it.
        if (now >= laneEndS && h.huntUntil <= now && wary(h)) { h.focus = -1; val f = fountain(h.side); moveTo(h, f[0], f[1]); return }
        if (!inBase && R.recall > 0) {
            // Recover at low health even in titles with a shop on the map.
            val low = h.hpPct() < 0.3f || (h.mana < h.maxMana * 0.15f && h.hpPct() < 0.6f)
            val shopInBase = !R.shopAnywhere && !R.courier && h.lastCombat < now - 8
            val rich = shopInBase && plan[h.side] == 0 && h.gold > gpmPerSec() * 60f * 4.5f
            // A healthy hero who can afford an item should not spend the whole game away from the shop.
            val overdue = shopInBase && now - h.baseAt > MobaEngine.SHOP_AWAY && plan[h.side] != 2 &&
                plan[h.side] != 3 && h.inv.size < 6 && h.nextItem?.let { h.gold >= it.cost * itemScale } == true
            if ((low || rich || overdue) && nearestEnemyDist(h) > 70f) { h.recallUntil = now + R.recall; return }
        }
        if (!inBase && R.recall == 0 && h.hpPct() < 0.25f) { h.task = 4; val f = fountain(h.side); moveTo(h, f[0], f[1]); return }
        if (h.lastCombat >= now - 3 || (tick + h.gi) % 2 == 0) decide(h)
        if (h.task == 4) { val f = fountain(h.side); moveTo(h, f[0], f[1]) } else { keepClear(h); moveTo(h, h.targetX, h.targetY) }
        // Supports and junglers ward key spots.
        ward(h)
    }

    /**
     * Nobody walks into a tower's fire without a wave to take it: the hero waits a step out of its reach. A healthy one may, to end a siege: at the towers of an
     * open base, at a tower that is nearly down, or with hardly a defender left.
     */
    private fun keepClear(h: Hero) {
        for (st in active) {
            if (st.s.team == h.side || !st.shoots || abs(st.s.x - h.targetX) > 47f || abs(st.s.y - h.targetY) > 47f) continue
            if (st.laneIdx >= 0 && frontPacket(st.laneIdx, h.side)?.let { abs(it.f - st.f) < 0.05f } == true) return
            val end = now >= laneEndS && (st.s.lane == null || st.hp < st.maxHp * 0.35f || bySide[1 - h.side].count { it.alive(now) } <= 2)
            if (end && h.hpPct() > MobaEngine.TANK_HEALTH) return
            val f = fountain(h.side); val dx = f[0] - st.s.x; val dy = f[1] - st.s.y; val l = max(1f, hypot(dx, dy))
            h.targetX = st.s.x + dx / l * 54f; h.targetY = st.s.y + dy / l * 54f
            return
        }
    }

    fun respawn(h: Hero) {
        val f = fountain(h.side)
        h.x = f[0]; h.y = f[1]; h.maxHp = h.baseHp(); h.hp = h.maxHp; h.mana = h.maxMana
        h.stunUntil = 0f; h.rootUntil = 0f; h.slowUntil = 0f; h.silenceUntil = 0f; h.dotUntil = 0f; h.shield = 0f
        shop(h)
    }

    // ------------------------------------------------------------------------------------ items
    val world = opts.world
    val catalogue = dev.uem.em.titles.Items.of(world, t.id)
    /** The catalogue with this patch's item scales, worked out once for the game's shopping. */
    val itemTable = dev.uem.em.titles.Items.Table(catalogue, DoubleArray(catalogue.size) { dev.uem.em.titles.Items.mod(world, catalogue[it].id) })
    /** Engine gold per catalogue gold: a typical full item costs what the class power curves assume. */
    val itemScale = run {
        val full = catalogue.filter { it.type != "movement" && it.type != "support" && it.type != "jungle" }.map { it.cost }.sorted()
        if (full.isEmpty()) 1f else (gpmPerSec() * 60f * MobaEngine.itemMinutes(t.id)) / full[full.size / 2].coerceAtLeast(1)
    }
    /** How much of each side's damage is magic (the other side buys magic resistance against it). */
    val magicSide = DoubleArray(2) { s -> heroes.filter { it.side == s }.map { it.magicShare }.average() }

    private fun setupBuild(h: Hero) {
        if (h.build != null) return
        val front = bySide[h.side].count { it.tank }
        h.build = dev.uem.em.titles.Items.profile(h.cls, h.pc.role.isSupport || h.supportCls && !h.marksman, h.magicShare, front == 0 && !h.marksman && !h.mage, Rng.derive(rngKey, "build", h.gi))
    }
    /** Build choices draw from their own stream (the game's random sequence is left as it was). */
    private val rngKey = "build|${t.id}|" + heroes.joinToString(",") { "${it.pc.p.id}:${it.pc.charId}" }

    /** Spell codes for replays: index in the title's spells (as of this world) + 1. */
    val spellCodes = dev.uem.em.titles.Spells.all(world, t.id)
    init {
        for (h in heroes) h.spells = dev.uem.em.titles.Spells.choose(world, t.id, h.jungler, h.lane, h.pc.role.isSupport, h.pc.role.isCarry || h.marksman, h.cls, Rng.derive(rngKey, "spells", h.gi))
    }

    // Role metas of the patch: who the carry is (kill priority, farm share), ganking or farming junglers,
    // roaming or lane-bound supports and mids, the pace of fights.
    val roleMetas = dev.uem.em.titles.RoleMeta.current(world, t.id)
    /** The meta's carry position (see [MobaEngine.HOG_CARRY]). */
    val carryPos = dev.uem.em.titles.RoleMeta.carry(world, t.id)
    val gankEvery = if ("jungle-gank" in roleMetas) 4 else if ("jungle-farm" in roleMetas) 9 else 6
    val gankBias = if ("jungle-gank" in roleMetas) -0.12f else if ("jungle-farm" in roleMetas) 0.15f else 0f
    val roamMid = "mid-roam" in roleMetas
    val roamSup = "support-roam" in roleMetas
    val babysit = "support-babysit" in roleMetas
    /** Extra edge wanted before a fight in the laning phase (early skirmish metas fight more, scaling metas less). */
    val paceCaution = if ("early-skirmish" in roleMetas) -0.04f else if ("scaling" in roleMetas) 0.05f else 0f
    init {
        val prio = dev.uem.em.titles.RoleMeta.killPriority(world, t.id); val farm = dev.uem.em.titles.RoleMeta.farm(world, t.id)
        val cal = MobaEngine.DEATH_CAL[t.id]
        val topCarry = dev.uem.em.titles.RoleMeta.carry(world, t.id) == dev.uem.em.titles.RoleMeta.TOP
        for (h in heroes) {
            // Who takes the last hit: the meta's carry position, but by what the champion is (wherever it plays) — a tank
            // or an enchanter rarely, a fighter less than a marksman, a mage or an assassin — and by its kit (burst and
            // finishing abilities take kills; protective kits give them away).
            val cls = dev.uem.em.titles.RoleMeta.classKill(h.family).toFloat()
            val burst = h.acts.count { it.damage != null && (it.ai == Abilities.AI_BURST || it.ai == Abilities.AI_FINISH) }
            val protect = h.acts.count { it.ai == Abilities.AI_PROTECT || it.ai == Abilities.AI_BUFF }
            val kitMul = (1f + 0.06f * burst - 0.05f * protect).coerceIn(0.8f, 1.2f)
            h.killPrio = (prio[h.pos] ?: 0.5).toFloat() * cls * kitMul
            h.econ *= farm[h.pos] ?: 1f
            if (teams[h.side].calls["shape"]=="Funnel jungle") h.econ *= if (h.jungler) 1.12f else .97f
            h.takenMul = cal?.getOrNull(h.idx) ?: 1f
            // A top laner on a carry plays behind the front line rather than in it (the calibration is for the usual tank or bruiser);
            // so does a fighter when the meta makes the top lane the team's carry (the team plays for it and protects it).
            if (h.pos == "top" && !h.tank && (h.marksman || h.mage || h.assassin || topCarry)) h.takenMul *= 0.9f
            h.takenBase = h.takenMul
        }
    }

    fun useSpell(h: Hero, i: Int) {
        if (i < 0 || i >= h.spells.size) return
        val s = h.spells[i]
        val cd = dev.uem.em.titles.Spells.cooldown(world, s).toFloat()
        h.spellReady[i] = nowF + cd
        ev(Ev(now, "spell", h.side, h.pc.p.id, x = spellCodes.indexOf(s) + 1, m = cd.toInt(), n = MobaEngine.packPos(h.x, h.y)))
    }
    private fun spellPow(h: Hero, i: Int) = dev.uem.em.titles.Spells.mod(world, h.spells[i].id).toFloat()

    /** Damage and control spells once a hero commits to a fight. */
    fun offensiveSpells(h: Hero, best: Hero, near: Int) {
        if (h.spells.isEmpty()) return
        val side = h.side
        val d = dist(h, best)
        var i = h.spellOf("ignite")
        if (i >= 0 && best.hpPct() < 0.35f && d < 45f) { damage(h, side, best, best.maxHp * 0.12f * spellPow(h, i), 2); useSpell(h, i) }
        i = h.spellOf("execute")
        if (i >= 0 && best.alive(now) && best.hpPct() < 0.3f && d < 40f) { damage(h, side, best, ((best.maxHp - best.hp) * 0.18f + best.maxHp * 0.03f) * spellPow(h, i), 2); useSpell(h, i) }
        i = h.spellOf("poke")
        if (i >= 0 && best.alive(now) && best.hpPct() < 0.3f && d < 110f) { damage(h, side, best, best.maxHp * 0.08f * spellPow(h, i), 1); useSpell(h, i) }
        i = h.spellOf("weaken")
        if (i >= 0 && best.alive(now) && (best.marksman || best.mage || best.assassin) && d < 45f && best.lastCombat >= now - 2) { best.weakUntil = nowF + 3f * spellPow(h, i); useSpell(h, i) }
        i = h.spellOf("stun")
        if (i >= 0 && near >= 2) {
            var hit = 0
            for (e in bySide[1 - side]) if (e.alive(now) && e.immuneUntil <= nowF && abs(e.x - h.x) < 28f && abs(e.y - h.y) < 28f) { e.stunUntil = max(e.stunUntil, nowF + 0.8f * (1f - e.st(TEN))); hit++ }
            if (hit >= 1) useSpell(h, i)
        }
        i = h.spellOf("frenzy")
        if (i >= 0 && d < h.range + 10f) { h.asUntil = nowF + 5f; h.asPct = max(h.asPct, 0.3f * spellPow(h, i)); useSpell(h, i) }
        i = h.spellOf("haste")
        if (i >= 0 && h.task == 5 && d > h.range + 15f) { h.msUntil = nowF + 6f; h.msPct = max(h.msPct, 0.35f); useSpell(h, i) }
    }

    /** Spells that save a hero in trouble. */
    fun defensiveSpells(h: Hero, best: Hero) {
        if (h.spells.isEmpty()) return
        var i = h.spellOf("heal")
        if (i >= 0 && h.hpPct() < 0.35f) {
            heal(h, h, h.maxHp * 0.15f * spellPow(h, i))
            lowestAlly(h, 50f)?.takeIf { it !== h }?.let { heal(h, it, it.maxHp * 0.1f) }
            h.msUntil = nowF + 2f; h.msPct = max(h.msPct, 0.15f); useSpell(h, i)
        }
        i = h.spellOf("shield")
        if (i >= 0 && h.hpPct() < 0.3f) { h.shield = max(h.shield, h.maxHp * 0.18f * spellPow(h, i)); h.shieldUntil = nowF + 3f; useSpell(h, i) }
        i = h.spellOf("reflect")
        if (i >= 0 && h.hpPct() < 0.55f && h.caught) { h.reduceUntil = nowF + 3f; h.reducePct = max(h.reducePct, 0.35f); useSpell(h, i) }
    }

    // Rune pages (runes, emblems, arcana, talents), chosen before the game from each hero's class.
    init {
        for (h in heroes) {
            val pg = dev.uem.em.titles.Runes.page(world, t.id, h.pc.charId ?: "", h.cls, h.pc.role.isSupport || h.supportCls && !h.marksman, h.magicShare, Rng.derive(rngKey, "runes", h.gi)) ?: continue
            h.runePage = pg
            for ((k, v) in pg.stats(world)) STAT_INDEX[k]?.let { h.rs[it] += v.toFloat() }
            h.maxHp = h.baseHp(); h.hp = h.maxHp
        }
    }

    /** Buy items while the gold allows: the build's next pick, adapted to how the game is going. */
    fun shopItems(h: Hero) {
        setupBuild(h)
        val p = h.build ?: return
        var guard = 0
        while (h.inv.size < 6 && guard++ < 6) {
            // The choice is kept for a while: choosing from the whole catalogue every second in base was
            // the most expensive part of a season's simulation.
            val next = h.nextItem?.takeIf { now - h.nextAt < 30 } ?: run {
                val myGold = bySide[h.side].sumOf { it.earned.toDouble() }; val theirGold = bySide[1 - h.side].sumOf { it.earned.toDouble() }
                val behind = ((h.deaths - h.kills) / 4.0 + (theirGold - myGold) / maxOf(1.0, theirGold + myGold) * 4).coerceIn(-0.5, 1.5)
                dev.uem.em.titles.Items.next(world, t.id, h.inv, p, magicSide[1 - h.side],
                    DotaCalls.response(teams[h.side].calls["build"],magicSide[1-h.side],behind), Rng.derive(rngKey, "item", h.gi, h.inv.size), h.jungler, tab = itemTable)
                    ?.also { h.nextItem = it; h.nextAt = now }
            } ?: return
            var buy = next
            val reserve=DotaCalls.reserve(teams[h.side].calls["buyback"],now,h.bbReady<=nowF)
            if (h.gold-reserve < next.cost * itemScale) {
                // Still without a finished item well into the game (a poor start, a long save for an expensive first
                // item): something it can buy now, as players do, instead of walking around with an empty inventory.
                if (h.inv.isNotEmpty() || now < 420) return
                buy = dev.uem.em.titles.Items.next(world, t.id, h.inv, p, magicSide[1 - h.side], 0.0, Rng.derive(rngKey, "item-now", h.gi), h.jungler, maxCost = h.gold / itemScale.toDouble(), tab = itemTable)
                    ?.takeIf { h.gold >= it.cost * itemScale } ?: return
            }
            val cost = buy.cost * itemScale
            h.gold -= cost; h.spent += cost
            h.inv.add(buy); if (buy === next) h.nextItem = null
            val m = dev.uem.em.titles.Items.mod(world, buy.id)
            h.sOffP += buy.offP * m; h.sOffM += buy.offM * m; h.sDef += buy.def * m; h.sArm += buy.arm * m; h.sMr += buy.mr * m
            h.sAs += buy.asU * m; h.sHaste += buy.haste * m; h.sMs += buy.ms; h.sLs += buy.ls * m
            h.items = h.inv.size
            val frac = h.hpPct(); h.maxHp = h.baseHp(); h.hp = h.maxHp * frac
            ev(Ev(now, "item", h.side, h.pc.p.id, x = h.items, text = buy.id, m = catalogue.indexOf(buy) + 1, n = (h.spent * goldShow).roundToInt()))
        }
    }

    fun shop(h: Hero) {
        if (catalogue.isNotEmpty()) { shopItems(h); return }
        val itemCost = gpmPerSec() * 60f * 4.2f
        while (h.gold >= itemCost && h.items < 6) { h.gold -= itemCost; h.spent += itemCost; h.items++; val frac = h.hpPct(); h.maxHp = h.baseHp(); h.hp = h.maxHp * frac
            ev(Ev(now, "item", h.side, h.pc.p.id, x = h.items, n = h.spent.roundToInt())) }
        if (h.items >= 6 && h.gold >= itemCost * 1.5f) { h.gold -= itemCost; h.spent += itemCost } // upgrades / consumables
    }

    fun nearestEnemyDist(h: Hero): Float { var d = Float.MAX_VALUE; for (e in bySide[1 - h.side]) if (e.alive(now) && e.visible) d = min(d, dist(h, e)); return d }

    fun moveTo(h: Hero, tx: Float, ty: Float) {
        val sp = h.speed() * DTF
        if (sp <= 0f) return
        map.moveToward(h.x, h.y, tx, ty, sp, tmp)
        h.x = tmp[0]; h.y = tmp[1]
    }

    /** Where to be when not fighting. */
    fun decide(h: Hero) {
        val side = h.side
        val m = now / 60.0
        val laning = m < cfg.laneEnd
        val p = plan[side]
        if (h.huntUntil > now) {
            val tg = heroes.getOrNull(h.huntTarget)
            if (tg != null && tg.alive(now) && plan[side] <= 1) { h.task = 5; h.targetX = tg.x; h.targetY = tg.y; return }
            h.huntUntil = 0; h.huntTarget = -1
        }
        if (h.catchUntil > now) {
            val ep = if (p == 1 && h.hpPct() > 0.3f) frontPacket(h.catchLane, 1 - side) else null
            val into = if (ep == null) -1f else if (side == 0) 0.5f - ep.f else ep.f - 0.5f
            if (ep != null && into >= -0.06f) {
                laneXY(map.laneIds[h.catchLane], (ep.f + (if (side == 0) -0.02f else 0.02f)).coerceIn(0.02f, 0.98f), tmp)
                h.task = 0; h.targetX = tmp[0]; h.targetY = tmp[1]
                return
            }
            h.catchUntil = 0; h.catchLane = -1
        }
        when {
            p == 3 -> { val st = frontStruct(side, planLane[side]) ?: cores[side]; h.task = 2; h.targetX = st.s.x + (fountain(side)[0] - st.s.x) * 0.05f; h.targetY = st.s.y + (fountain(side)[1] - st.s.y) * 0.05f }
            p == 2 && h.hpPct() > 0.35f && (!laning || h.jungler || h.supportCls || h.lane == 1 || (h.lane == 0 && topJoins(h, objs[planObj[side]])) || rng.chance(0.02)) -> {
                val o = objs[planObj[side]]
                h.task = 3; h.targetX = o.x + (fountain(side)[0] - o.x) * 0.03f; h.targetY = o.y + (fountain(side)[1] - o.y) * 0.03f
            }
            p == 1 && !(MatchCalls.split(teams[side].calls,h.lane,h.idx,comp[side].prof("split")) && bySide[side].count { it.alive(now) } >= 4) -> {
                val li = planLane[side]
                val lane = map.laneIds[li]
                val target = frontStruct(1 - side, li) ?: baseStructs[1 - side].firstOrNull { !it.dead } ?: cores[1 - side]
                val f = laneFront(li, side)
                h.task = 2
                val own = frontPacket(li, side)
                val minionsThere = own != null && target.f >= 0 && abs(own.f - target.f) < 0.06f
                val lateSiege = target.s.lane == null || target.hp < target.maxHp * 0.35f || bySide[1 - side].count { it.alive(now) } <= 2
                if (target.s.lane == null || ((minionsThere || lateSiege) && exposed(target))) {
                    // All five within reach of it (40 either way): 4% of the way home is up to 35 units, and the outermost
                    // hero of the line, 6 further, could never hit LoL's Nexus or its towers.
                    val hx = fountain(side)[0] - target.s.x; val hy = fountain(side)[1] - target.s.y
                    val k = min(0.04f, 30f / max(1f, max(abs(hx), abs(hy))))
                    h.targetX = target.s.x + hx * k + (h.idx - 2) * 3f; h.targetY = target.s.y + hy * k
                }
                else {
                    // Formation: the front line (tanks, the top / EXP laner) a step ahead, carries and mages behind.
                    val fo = (if (h.tank || h.lane == 0) 0.018f else if (h.marksman || h.mage) -0.018f else 0f) * (if (side == 0) 1f else -1f)
                    laneXY(lane, (if (side == 0) min(f, target.f - 0.06f) else max(f, target.f + 0.06f)) + fo, tmp); h.targetX = tmp[0] + (h.idx - 2) * 4f; h.targetY = tmp[1] - (h.idx - 2) * 4f
                }
            }
            h.jungler && (laning || h.lane < 0) -> jungle(h)
            h.lane >= 0 -> {
                // Lane: stand just behind the own minion front (supports beside their carry).
                val li = map.laneIds.indexOf(h.laneMap)
                val f = laneFront(li, side)
                // After laning the carries and mages farm a safer wave (a step behind the front, nearer their tower).
                val safer = if (!laning && (h.marksman || h.mage || h.assassin)) 0.03f else 0f
                // Solo laners in the laning phase stand at their wave to contest it (melee ones a step ahead, to trade).
                val solo = laning && cfg.lanes.getOrNull(li)?.second?.size == 1 && h.hpPct() >= 0.5f
                val stance = if (!solo) 0.02f else if (h.range > 25f) 0.03f else if (li == 0) R.soloStance else 0.02f
                val back = (if (side == 0) -1f else 1f) * (stance + safer + (if (h.hpPct() < 0.5f) 0.03f else 0f) + (if (h.duoSecond) 0.01f else 0f))
                laneXY(h.laneMap, safeDepth(h, li, (f + back).coerceIn(0.02f, 0.98f), laning), tmp)
                h.task = 0; h.targetX = tmp[0]; h.targetY = tmp[1]
                // After laning: roam to mid / farm the side lane. The top / EXP laner splits its time:
                // side-lane farming, then a spell with the team (and its fights) in the middle; the carry
                // groups with the team most of the time too (pro carries take part in most fights) and farms
                // the side wave in between.
                if (!laning && (h.lane != 0 || (now / 40 + h.gi) % 5 < R.topGroup) && (!h.marksman || (now / 40 + h.gi) % 5 < 4)) {
                    laneXY("mid", safeDepth(h, 1, (laneFront(1, side) + back).coerceIn(0.05f, 0.95f), laning), tmp); h.targetX = tmp[0]; h.targetY = tmp[1]
                }
            }
            else -> jungle(h)
        }
        // Teleport / Arrival: a hero far from where the team needs him travels there; Disrupt silences a tower being pushed.
        if (h.spells.isNotEmpty() && h.lastCombat < now - 4 && h.recallUntil == 0) {
            val tp = h.spellOf("teleport")
            if (tp >= 0 && (p == 1 || p == 2 || p == 3 || (laning && h.lane >= 0)) && hypot(h.targetX - h.x, h.targetY - h.y) > 450f) {
                val f = fountain(side); val dx = f[0] - h.targetX; val dy = f[1] - h.targetY; val l = max(1f, hypot(dx, dy))
                h.x = h.targetX + dx / l * 25f; h.y = h.targetY + dy / l * 25f; useSpell(h, tp)
            }
            val dr = h.spellOf("disrupt")
            if (dr >= 0 && h.task == 2 && p == 1 && active.any { it.s.team != side && !it.dead && it.shoots && abs(it.s.x - h.x) < 60f && abs(it.s.y - h.y) < 60f }) { siegeUntil[side] = max(siegeUntil[side], now + 5); useSpell(h, dr) }
        }
        // Ganks in the laning phase.
        if (h.jungler && laning && now % (if (now<240) MatchCalls.interval(teams[side].calls,gankEvery) else gankEvery) == 0) gankCheck(h)
        // Roaming mids and supports (the meta): leave lane for a low enemy in another lane now and then.
        val calls=teams[side].calls
        val mid=h.pos==dev.uem.em.titles.RoleMeta.MID
        val support=h.pos==dev.uem.em.titles.RoleMeta.SUPPORT
        if (laning && now >= (if ("route" in calls) 90 else 180) && now % 10 == 0 && h.lane >= 0 && h.hpPct() > 0.6f && h.huntUntil <= now &&
            MatchCalls.roam(calls,mid,support,(roamMid && mid) || (roamSup && support)) && rng.chance(if ("route" in calls) .36 else .18)) {
            var tg: Hero? = null; var tv = Float.MAX_VALUE
            for (e in bySide[1 - side]) if (e.alive(now) && e.lane >= 0 && e.laneMap != h.laneMap) { val v = e.hpPct() + dist(h, e) / 1500f - (if (e.lane==MatchCalls.lane(calls,-1)) .6f else 0f); if (v < tv) { tv = v; tg = e } }
            if (tg != null && dist(h, tg) < 650f) { h.huntTarget = tg.gi; h.huntUntil = now + 14 }
        }
        if (h.task == 5 && h.focus < 0) { val tg = heroes.getOrNull(h.camp); if (tg != null && tg.alive(now)) { h.targetX = tg.x; h.targetY = tg.y } }
    }

    /**
     * A hero alone in the enemy half with two or more enemies closing in (stronger together than it is): it backs off.
     * The team ahead sees them coming from further away and through the fog — its vision of the enemy jungle and river,
     * its minions, the towers it has taken — so its side-laners are caught less often; a team behind sees only what is
     * in sight. Without it the leading side's lone farmers were picked off as often as the trailing side's.
     */
    fun wary(h: Hero): Boolean {
        val side = h.side
        val f0 = fountain(side); val f1 = fountain(1 - side)
        if (hypot(h.x - f0[0], h.y - f0[1]) < hypot(h.x - f1[0], h.y - f1[1])) return false
        for (a in bySide[side]) if (a !== h && a.alive(now) && abs(a.x - h.x) < 140f && abs(a.y - h.y) < 140f) return false
        val lead = teamGold[side] / max(1f, teamGold[1 - side])
        val reach = 150f + 150f * ((lead - 1f) * 6f).coerceIn(0f, 1f)
        val sees = lead > 1.05f
        var n = 0; var p = 0f
        for (e in bySide[1 - side]) if (e.alive(now) && (e.visible || sees) && abs(e.x - h.x) < reach && abs(e.y - h.y) < reach && hypot(e.x - h.x, e.y - h.y) < reach) { n++; p += e.power() }
        return n >= 2 && p > h.power() * 1.2f
    }

    /**
     * After laning, a hero farming alone does not follow its wave under the enemy's tower while the defenders can
     * answer (three or more alive, no ally beside it): it waits out of the tower's reach for the wave to come back,
     * as pro laners do. Standing there, lone farmers of the team ahead were collapsed on by the grouped defenders.
     */
    fun safeDepth(h: Hero, li: Int, f1: Float, laning: Boolean): Float {
        if (laning || li < 0) return f1
        val side = h.side
        var f = f1
        // A team far behind lets the wave come to its tower (see Rules.careful).
        if (behind[side] > 0f) {
            val own = frontStruct(side, li)?.f?.takeIf { it >= 0f } ?: if (side == 0) 0.05f else 0.95f
            val reach = 0.06f + (1f - min(1f, behind[side])) * 0.35f
            f = if (side == 0) min(f, own + reach) else max(f, own - reach)
        }
        val est = frontStruct(1 - side, li) ?: return f
        if (est.f < 0f || !est.shoots) return f
        if (bySide[1 - side].count { it.alive(now) } <= 2) return f
        for (a in bySide[side]) if (a !== h && a.alive(now) && abs(a.x - h.x) < 140f && abs(a.y - h.y) < 140f) return f
        return if (side == 0) min(f, est.f - 0.07f) else max(f, est.f + 0.07f)
    }

    /** The top / EXP / Baron laner rotates to an objective near it, or (teleport-style) in some fights elsewhere. */
    fun topJoins(h: Hero, o: Obj): Boolean = hypot(o.x - h.x, o.y - h.y) < 480f || (now / 30 + h.gi * 3) % 10 < 3

    fun jungle(h: Hero) {
        if (h.task == 5) return
        h.task = 1
        val side = h.side
        MobaEngine.farmAcc?.let { a -> a[side * 16 + 5] += DTF.toDouble() }
        if (h.camp < 0 || campNext[h.camp] > now || map.camps[h.camp].let { hypot(it.x - h.x, it.y - h.y) } > 600f) {
            var best = -1; var bd = Float.MAX_VALUE
            // A team well ahead invades: it takes the enemy's camps when no enemy is in sight of them (counter-jungling);
            // a team behind stays home.
            val lead = teamGold[side] / max(1f, teamGold[1 - side])
            // Ahead, an enemy camp that is up and unwatched is worth the walk (it is gold the enemy jungler loses);
            // negative: a pull toward it rather than a detour.
            val invade = if (now<200 && teams[side].calls["path"]=="Invade" && lead>=.92f) -.45f else if (lead > 1.08f) MobaEngine.INVADE else if (lead > 1.03f) 0.25f else if (lead < 0.92f) 1.6f else 1f
            // Counter-jungling: a team well ahead sends its jungler into the enemy jungle while the enemy jungler is
            // dead or shows himself elsewhere (the camps it takes are gold the enemy jungler never gets).
            val ejg = if (lead > 1.08f && MobaEngine.INVADE_PULL > 0f) bySide[1 - side].firstOrNull { it.jungler } else null
            for ((i, c) in map.camps.withIndex()) {
                if (campNext[i] > now) continue
                val own = c.team == side || c.team < 0
                // Skipped while an enemy is in sight near the camp (a quarter of the map across: the old 450-unit box
                // covered half the map, so a team that was ahead never took an enemy camp).
                if (!own && invade < 1f && bySide[1 - side].any { it.alive(now) && it.visible && hypot(it.x - c.x, it.y - c.y) < MobaEngine.INVADE_SIGHT }) continue
                val pull = if (!own && ejg != null && (!ejg.alive(now) || (ejg.visible && hypot(ejg.x - c.x, ejg.y - c.y) > 500f))) MobaEngine.INVADE_PULL else 0f
                val d = hypot(c.x - h.x, c.y - h.y) + (if (own) 0f else (260f - 60f * h.jungleSkill) * invade) + (if (c.kind == "buff") -60f else 0f) - pull
                if (d < bd) { bd = d; best = i }
            }
            h.camp = best
        }
        val c = map.camps.getOrNull(h.camp) ?: run { laneXY("mid", 0.5f, tmp); h.targetX = tmp[0]; h.targetY = tmp[1]; return }
        h.targetX = c.x; h.targetY = c.y
        if (hypot(c.x - h.x, c.y - h.y) < 22f) {
            MobaEngine.farmAcc?.let { a -> a[side * 16 + 10] += DTF.toDouble() }
            if (campHp[h.camp] <= 0f) campHp[h.camp] = (if (c.kind == "buff") 2200f else 1400f) * (1f + now / 900f)
            val dps = (h.atk() * h.attackSpeed() + h.apPower() * 25f) * h.jungleSkill * (if (t.id == "dota2") 1f else 1.15f)
            campHp[h.camp] -= dps * DTF
            h.hp -= (18f + now / 60f) * (1f - h.resist()) * (if (h.tank) 0.7f else 1f) * DTF
            if (h.hp <= h.maxHp * 0.05f) h.hp = h.maxHp * 0.05f
            if (campHp[h.camp] <= 0f) {
                val gold = gpmPerSec() * 60f * 0.55f / 1.6f * (if (c.kind == "buff") 1.3f else 1f) * (if (t.id == "dota2") 0.9f else 1f)
                addGold(h, gold)
                MobaEngine.farmAcc?.let { a -> a[side * 16 + (if (c.team == side || c.team < 0) 3 else 4)] += 1.0 }
                stat(h, CS, (if (t.id == "lol" || t.id == "dota2") 4.0 else 1.0) * csShow * (if (now < 300) 1f else MobaEngine.farmReach(lineOf[h.gi]!![CS] * 60.0 / now, csPace)))
                addXp(h, if (c.kind == "buff") 0.75 else 0.55)
                if (c.kind == "buff") { h.asUntil = nowF + 90f; h.asPct = 0.1f }
                if (rec != null && t.id == "mlbb") ev(Ev(now,"camp",side,h.pc.p.id,x=if(c.team==1-side) 1 else 0))
                campNext[h.camp] = now + R.campRespawn
                h.camp = -1
            }
        }
    }

    fun gankCheck(h: Hero) {
        val side = h.side
        // No gank on a low health bar (jungle camps wear the jungler down): clear, heal, then go.
        if (h.hpPct() < 0.6f) { if (h.task == 5) { h.task = 1; h.camp = -1 }; return }
        var best: Hero? = null; var bv = 0f; var bestLi = -1
        for (e in bySide[1 - side]) {
            if (!e.alive(now) || e.lane < 0 || e.jungler) continue
            val li = map.laneIds.indexOf(e.laneMap)
            val pushed = if (side == 0) 1f - laneFront(li, 1 - side) else laneFront(li, 1 - side) // how far the enemy pushed toward our side
            val ally = bySide[side].any { it.alive(now) && it.laneMap == e.laneMap && !it.jungler }
            val warded = wards.any { it[2].toInt() == 1 - side && it[3] > nowF && hypot(it[0] - e.x, it[1] - e.y) < 150f }
            // Junglers spread their ganks (each lane ganked counts against it) and play to a favoured side.
            val current = h.task == 5 && h.camp == e.gi
            val spread = if (li in 0..2) (laneGanks[side][li] - (if (current) 1 else 0)).coerceAtLeast(0) * 0.3f else 0f
            val pref = if (li == gankSide[side]) 0.3f else 0f
            val v = (1f - e.hpPct()) * 1.4f + pushed * 1.6f + (if (ally) 0.5f else 0f) - (if (warded) 0.9f else 0f) - dist(h, e) / 1100f - spread + pref
            if (v > bv) { bv = v; best = e; bestLi = li }
        }
        val aggression = (teams[side].aggression / 100.0).toFloat()
        if (best != null && bv > 1.15f + gankBias - aggression * 0.4f - 0.1f * h.z(Phase.JUNGLE)) {
            if ((h.task != 5 || h.camp != best.gi) && bestLi in 0..2) { laneGanks[side][bestLi]++; MobaEngine.dbg?.incrementAndGet(bestLi) }
            h.task = 5; h.camp = best.gi; h.targetX = best.x; h.targetY = best.y
        }
        else if (h.task == 5) { h.task = 1; h.camp = -1 }
    }

    fun ward(h: Hero) {
        if (!wardsOn || !(h.supportCls || h.jungler || h.pc.role.isSupport)) return
        val every = (90f / h.visionSkill).toInt().coerceIn(40, 180)
        if ((tick + h.gi * 7) % (every / DT).coerceAtLeast(1) != 0) return
        // At the nearest objective pit, else the river point closest to the hero.
        val spot = objs.minByOrNull { hypot(it.x - h.x, it.y - h.y) } ?: return
        val wx = (h.x + spot.x) / 2f; val wy = (h.y + spot.y) / 2f
        val dur = if (t.id == "dota2") 360f else 90f
        wards.add(floatArrayOf(wx, wy, h.side.toFloat(), nowF + dur))
        if (wards.size > 24) wards.removeAll { it[3] <= nowF }
        stat(h, VISION, 1.0)
        ev(Ev(now, "ward", h.side, h.pc.p.id, m = dur.toInt(), n = MobaEngine.packPos(wx, wy)))
        // Sweep: enemy wards near the hero are cleared.
        for (w in wards) if (w[2].toInt() != h.side && w[3] > nowF && hypot(w[0] - h.x, w[1] - h.y) < 60f) {
            w[3] = nowF; stat(h, VISION, 1.0); ev(Ev(now, "unward", h.side, h.pc.p.id, n = MobaEngine.packPos(w[0], w[1])))
        }
    }

    /**
     * Combat for one hero this second: choose to engage, keep fighting or escape from the local
     * balance of power; cast abilities by their AI tags; basic attack in range; chase or flee.
     */
    private fun score0(h: Hero, e: Hero, d: Float): Float { val prox = (120f - d) / 120f; return (1.4f - e.hpPct()) * prox * prox * 0.5f }

    fun fight(h: Hero): Boolean {
        val side = h.side
        val enemies = bySide[1 - side]
        var near = 0; var nearPow = 0f
        var best: Hero? = null; var bestScore = -1f
        val react = if (h.laning > 0.85f) 2 else 3
        for (e in enemies) {
            if (!e.alive(now) || !e.visible) continue
            val dx = e.x - h.x; val dy = e.y - h.y
            if (abs(dx) > 95f || abs(dy) > 95f) continue
            val d = sqrt(dx * dx + dy * dy)
            if (d > 95f) continue
            // An enemy in their own fountain is out of reach: they heal faster than they can be hurt, and it shoots back.
            if (inFountain(e.x, e.y, e.side)) continue
            // A jungler coming out of the fog to gank is noticed a moment late (better laners react sooner).
            if (e.task == 5 && e.camp == h.gi && (now - e.visSince) < react && now / 60.0 < cfg.laneEnd) { if (score0(h, e, d) > bestScore) { bestScore = score0(h, e, d); best = e }; continue }
            near++; nearPow += e.power()
            // Target choice: close, low health, damage dealers (better teamfighters pick better).
            // Whoever is in front gets hit (the front line soaks the fight); smart players still reach the carries.
            val prox = (120f - d) / 120f
            var score = (1.4f - e.hpPct()) * (if (e.marksman || e.mage) 1f + 0.12f * h.fightIq else 1f) * prox * prox + (if (e.gi == h.focus) 0.35f else 0f)
            // A carry behind its front line is hard to reach (divers and assassins still jump on him).
            if ((e.marksman || e.mage) && !h.assassin && !(now / 60.0 < cfg.laneEnd)) {
                for (g in enemies) if (g !== e && g.alive(now) && !g.marksman && !g.mage && abs(g.x - e.x) < 40f && abs(g.y - e.y) < 40f) {
                    val gd = (g.x - h.x) * (g.x - h.x) + (g.y - h.y) * (g.y - h.y)
                    if (gd < d * d) { score *= R.peel; break }
                }
            }
            if (score > bestScore) { bestScore = score; best = e }
        }
        if (best == null) { h.focus = -1; return false }
        if (now / 60.0 < cfg.laneEnd && h.lane >= 0 && best.lane == h.lane) MobaEngine.dbg?.let { d -> if (h.lane in 0..2) d.incrementAndGet(9 + h.lane) }
        var allyPow = 0f; var allies = 0
        for (a in bySide[side]) if (a.alive(now) && abs(a.x - h.x) < 95f && abs(a.y - h.y) < 95f) { allyPow += a.power(); if (a !== h) allies++ }
        // Towers on either side change the balance.
        for (st in active) if (!st.dead && st.shoots && abs(st.s.x - h.x) < 55f && abs(st.s.y - h.y) < 55f) { if (st.s.team == side) allyPow += R.towerDps * 2.2f else nearPow += R.towerDps * 2.6f }
        // Deep in the enemy third the defenders coming back from their fountain join the fight within seconds.
        val ownF = fountain(side); val enemyF = fountain(1 - side)
        val deepEnemy = hypot(h.x - enemyF[0], h.y - enemyF[1]) < hypot(h.x - ownF[0], h.y - ownF[1]) * 0.5f
        if (deepEnemy) nearPow += soonPower(1 - side, 4)
        val ratio = allyPow / max(1f, nearPow)
        val laningNow = now / 60.0 < cfg.laneEnd
        val aggression = (teams[side].aggression / 100.0).toFloat()
        fun burstOf(x: Hero) = x.atk() * x.attackSpeed() * 3f + x.apPower() * 95f * readyCount(x)
        // Kill pressure counts every ally close to the target (a gank or a 2v2 all-in), not one hero alone.
        var burst = burstOf(h)
        if (now / 60.0 < cfg.laneEnd) for (a in bySide[side]) if (a !== h && a.alive(now) && abs(a.x - best.x) < 60f && abs(a.y - best.y) < 60f) burst += burstOf(a) * 0.8f
        val killable = best.hp + best.shield < (if (now / 60.0 < cfg.laneEnd) burst * laneKill else burst)
        val committed = h.focus >= 0 && h.lastCombat >= now - 3
        if (!committed) h.engagedAt = now
        // Laning phase: nobody follows a laner under his own tower unless the dive kills (a gank that
        // fails at the tower is called off; junglers chasing into towers died far too often).
        // A tower dive on a low laner by two healthy heroes is allowed (it is how solo laners die early).
        val dive = best.hpPct() < 0.4f && h.hpPct() > 0.6f && bySide[side].any { it !== h && it.alive(now) && it.hpPct() > 0.5f && abs(it.x - best.x) < 60f && abs(it.y - best.y) < 60f }
        if (laningNow && !killable && !dive) {
            var underTower = false
            for (st in active) if (!st.dead && st.shoots && st.s.team == best.side && abs(st.s.x - best.x) < 62f && abs(st.s.y - best.y) < 62f) { underTower = true; break }
            if (underTower) {
                if (h.task == 5) { h.task = 1; h.camp = -1; h.huntUntil = 0; h.huntTarget = -1 }
                h.focus = -1
                if (abs(best.x - h.x) < 70f && abs(best.y - h.y) < 70f) { val f = fountain(side); moveTo(h, f[0], f[1]); return true }
                return false
            }
        }
        // Our jungler is ganking this enemy (or our team is collapsing on him): the laner joins in.
        val gankOn = laningNow && bySide[side].any { it !== h && it.alive(now) && it.task == 5 && (it.camp == best.gi || it.huntTarget == best.gi) && dist(it, best) < 70f }
        if (laningNow && h.jungler && h.task == 5 && h.camp == best.gi && !committed) MobaEngine.dbg?.let { d -> map.laneIds.indexOf(best.laneMap).takeIf { it in 0..2 }?.let { d.incrementAndGet(6 + it) } }
        // After the laning phase teams pick their fights: a skirmish away from an objective or a push
        // needs a clearer edge, and the back line (carries, mages, supports) does not start it.
        val back = if (supFront > 0f && h.pos == dev.uem.em.titles.RoleMeta.SUPPORT) !h.tank && (h.marksman || h.mage) else h.marksman || h.mage || h.supportCls
        val callBias = when (callOf(side)) { "safe" -> 0.22f; "fight" -> -0.22f; "end" -> -0.1f; else -> 0f }
        // Far behind and not in front of its own base: no fight that is not clearly won, and out of it sooner.
        val care = if (behind[side] <= 0f || plan[side] == 3 || hypot(h.x - ownF[0], h.y - ownF[1]) < 230f) 0f else behind[side]
        val lateC = (if (laningNow || h.task == 5) paceCaution else (if (back) R.lateCaution * 2f else R.lateCaution)) + callBias + care * 0.25f
        // The stand-off is over (see standOff): both teams go in, whoever is at the objective.
        val clash = clashUntil > now && h.task == 3 && ratio > 0.72f
        val engage = clash || when {
            // A gank in the laning phase goes in with the numbers (the jungler waits for its laner); later collapses as before.
            h.task == 5 && (h.camp == best.gi || h.huntTarget == best.gi) -> ratio > (if (laningNow) 1.15f else 0.75f) || (killable && ratio > 0.8f)
            gankOn -> ratio > 0.85f
            // Solo lanes (top / EXP / mid): a clear health lead is an all-in (solo kills).
            laningNow && !committed -> (killable && ratio > 1.0f) || (ratio > 1.9f && best.hpPct() < 0.45f) ||
                (best.lane == h.lane && ratio > 1.1f && h.hpPct() - best.hpPct() > (if (cfg.lanes.getOrNull(h.lane)?.second?.size == 1) R.soloAllIn else if (duoAllIn > 0f) duoAllIn else 9f))
            h.task == 2 || h.task == 3 -> ratio > 0.92f + R.caution + lateC * 0.4f - aggression * 0.12f || (committed && ratio > 0.75f) || killable && ratio > 0.8f + R.caution + lateC * 0.4f
            else -> ratio > 1.3f + R.caution + lateC - aggression * 0.2f || (killable && ratio > 0.95f + R.caution + lateC) || (committed && ratio > 0.85f)
        }
        // The opener of a gank or a collapse: the hunter's gap closer / crowd control lands on the fleeing target
        // (better junglers land it more often), so the target cannot simply walk away at the same speed.
        if (engage && h.task == 5 && (h.camp == best.gi || h.huntTarget == best.gi) && h.openReady <= nowF && dist(h, best) < 55f && best.immuneUntil <= nowF &&
            rng.chance((0.55 + 0.06 * h.z(Phase.JUNGLE) + 0.04 * h.clutch).coerceIn(0.25, 0.85))) {
            h.openReady = nowF + 25f
            best.slowUntil = nowF + 2.5f; best.slowPct = max(if (best.slowUntil > nowF) best.slowPct else 0f, 0.45f)
            best.dmgBy[h.gi] = now
        }
        // A gank in lane: the jungler (or the laner) flashes in to land the catch when the target is in reach.
        if (engage && laningNow && (h.task == 5 && h.camp == best.gi || gankOn) && h.spellOf("blink") >= 0 && best.hpPct() < 0.75f &&
            dist(h, best) in (h.range + 4f)..48f && rng.chance((0.35 + 0.08 * h.clutch).coerceIn(0.1, 0.7))) {
            push(h, best.x, best.y, 30f); useSpell(h, h.spellOf("blink"))
        }
        // Spells to save themselves (heal, barrier / aegis, vengeance, ghost / sprint when running).
        defensiveSpells(h, best)
        // Carries and mages back off earlier once the fight turns on them (flash, a step out of range).
        // The front line (tanks, bruisers) stays in a fight it started until much lower: their job is to absorb.
        val fleeHp = if (back && !laningNow) R.backFlee else if (!laningNow && !back) R.frontFlee else 0.25f
        // Deep in the enemy base a kill is not worth staying for against twice the power (the defenders' respawns,
        // their towers): pro players take the escape rather than trade themselves for it.
        val flee = (ratio < 0.72f + care * 0.23f - h.clutch * 0.04f && !killable) || (deepEnemy && ratio < 0.5f) || (h.hpPct() < fleeHp && !killable) || (laningNow && h.hpPct() < laneFlee && ratio < 1.1f) ||
            (committed && now - h.engagedAt > 7 && dist(h, best) > h.range + 25f)
        if (flee) {
            h.focus = -1
            for (i in h.acts.indices) { val a = h.acts[i]; if ((a.ai == Abilities.AI_MOBILITY || a.ai == Abilities.AI_SURVIVE) && ready(h, i) && dist(h, best) < 45f) { cast(h, i, best); break } }
            if (h.hpPct() < fleeHp - 0.03f && h.spellOf("blink") >= 0 && dist(h, best) < 30f) {
                val f = fountain(side); push(h, f[0], f[1], 30f); useSpell(h, h.spellOf("blink"))
            }
            h.spellOf("haste").takeIf { it >= 0 && dist(h, best) < 40f }?.let { h.msUntil = nowF + 6f; h.msPct = max(h.msPct, 0.35f); useSpell(h, it) }
            val f = fountain(side); moveTo(h, f[0], f[1])
            return true
        }
        if (!engage) {
            // After laning, a hero being hit in a fight it will not take steps out of it (pro players do not stand in
            // a losing trade): without this, heroes between the engage and the flee thresholds kept to their task —
            // sieging under an enemy tower, farming a deep wave — while the defenders picked them apart.
            if (!laningNow && ratio < 1f && h.task != 5) {
                var hit = false
                for (e in enemies) if (h.dmgBy[e.gi] >= now - 2) { hit = true; break }
                if (hit) { h.focus = -1; val f = fountain(side); moveTo(h, f[0], f[1]); return true }
            }
            if (laningNow && h.lane >= 0 && dist(h, best) < 75f && h.hpPct() > 0.5f) {
                for (i in h.acts.indices) { val a = h.acts[i]; if (!a.ult && a.ai == Abilities.AI_POKE && ready(h, i) && rng.chance((0.3 * h.laning + comp[side].counter * 0.05).coerceIn(0.05, 0.8))) { if (cast(h, i, best)) break } }
                // Short trades: the laner ahead on health trades basic attacks (solo lanes see more of them).
                if (best.lane == h.lane && h.hpPct() > best.hpPct() + 0.08f && dist(h, best) <= h.range + 6f && rng.chance(((if (h.lane == 1 || cfg.lanes.getOrNull(h.lane)?.second?.size == 1) 0.35 else 0.2) * h.laning).coerceIn(0.05, 0.6))) {
                    damage(h, side, best, h.atk() * h.attackSpeed() * h.execution * DMG_PACE * DTF, 0)
                }
            }
            return false
        }
        h.focus = best.gi
        h.lastCombat = now
        if (h.recallUntil > 0) h.recallUntil = 0
        offensiveSpells(h, best, near)
        // Abilities: by AI tag and situation (one cast per second of the step).
        val n = near
        var castsThisTick = 0
        for (i in h.acts.indices) {
            val a = h.acts[i]
            if (!ready(h, i)) continue
            val use = when (a.ai) {
                Abilities.AI_ENGAGE, Abilities.AI_CONTROL -> !best.cc(nowF) && (!a.ult || n >= 2 || killable || best.marksman || best.mage)
                Abilities.AI_POKE, Abilities.AI_ZONE -> true
                Abilities.AI_BURST -> !a.ult || killable || n >= 2 || best.hpPct() < 0.6f
                Abilities.AI_FINISH -> best.hpPct() < 0.45f
                Abilities.AI_PROTECT -> lowestAlly(h, 60f)?.let { it.hpPct() < 0.65f } ?: (h.hpPct() < 0.6f)
                Abilities.AI_SURVIVE -> h.hpPct() < 0.55f
                Abilities.AI_MOBILITY -> dist(h, best) > h.range + 8f
                Abilities.AI_BUFF -> true
                else -> n >= 1
            }
            if (!use) continue
            if (a.target == Abilities.T_ALLY || (a.ai == Abilities.AI_PROTECT && a.fx.any { it.ally })) { if (cast(h, i, best, lowestAlly(h, 60f) ?: h)) break }
            else if (cast(h, i, best)) { castsThisTick++; if (castsThisTick >= DT) break }
        }
        // Dota 2 Black King Bar for cores in big fights.
        if (t.id == "dota2" && h.items >= 3 && !h.supportCls && n >= 3 && h.bkbReady <= nowF) { h.immuneUntil = nowF + 5f; h.bkbReady = nowF + 75f; ev(Ev(now, "cast", side, h.pc.p.id, -1, 4, m = 1 shl Abilities.IMMUNE, n = MobaEngine.packPos(h.x, h.y))) }
        // Basic attack in range, else close in.
        val d = dist(h, best)
        if (d <= h.range + 2f) {
            damage(h, side, best, h.atk() * h.attackSpeed() * h.execution * DMG_PACE * DTF, 0)
            // Kiting ranged carries step back a little.
            if (h.range > 25f && d < h.range * 0.6f) { val dx = h.x - best.x; val dy = h.y - best.y; val l = max(1f, hypot(dx, dy)); push(h, h.x + dx / l * 6f * DTF, h.y + dy / l * 6f * DTF, 6f * DTF) }
        } else {
            moveTo(h, best.x, best.y)
            // A gank or a collapse: the hunters close in during the step and hit at its end (a 2-second step
            // otherwise leaves a chaser always a step behind a moving target), opening with crowd control.
            if ((h.task == 5 && (h.camp == best.gi || h.huntTarget == best.gi)) || gankOn) {
                if (dist(h, best) <= h.range + 2f) {
                    damage(h, side, best, h.atk() * h.attackSpeed() * h.execution * DMG_PACE * DTF * 0.6f, 0)
                    for (i in h.acts.indices) { val a = h.acts[i]; if ((a.ai == Abilities.AI_ENGAGE || a.ai == Abilities.AI_CONTROL) && ready(h, i) && !best.cc(nowF)) { if (cast(h, i, best)) break } }
                }
            }
        }
        return true
    }
}

/** Fast distance (Math.hypot is overflow-safe and slow; map values are small). */
@Suppress("NOTHING_TO_INLINE")
private inline fun hypot(x: Float, y: Float): Float = sqrt(x * x + y * y)
