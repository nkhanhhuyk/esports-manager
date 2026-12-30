package dev.uem.em.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.protobuf.ProtoPacked

/**
 * The game world. Entities are addressed by integer ids that are their index in the world's lists
 * (no string-keyed maps on hot paths). Everything here is saved; derived caches live elsewhere.
 */
@Serializable
class World(
    val seed: String,
    var name: String,
    var day: Int,
    var season: Int,
    val titles: List<String>,
    val players: MutableList<Player> = ArrayList(),
    val teams: MutableList<Team> = ArrayList(),
    val orgs: MutableList<Org> = ArrayList(),
    val leagues: MutableList<League> = ArrayList(),
    val comps: MutableList<Competition> = ArrayList(),
    val fixtures: MutableList<Fixture> = ArrayList(),
    /** News of the last two seasons (older news: [newsArchive], see NewsArchive; read by index through NewsArchive.at). */
    var news: MutableList<News> = ArrayList(),
    var userOrg: Int = -1,
    var boxPage: Int = 0,
    var version: Int = 1,
    val staff: MutableList<Staff> = ArrayList(),
    val inbox: MutableList<Message> = ArrayList(),
    val offers: MutableList<Offer> = ArrayList(),
    @Serializable(with = TransferLogSerializer::class) val transfers: MutableList<Transfer> = TransferLog(),
    var board: Board? = null,
    val awards: MutableList<Award> = ArrayList(),
    val patches: MutableList<PatchRec> = ArrayList(),
    var lastMonth: Int = 0,
    var sacked: Boolean = false,
    var managerName: String = "Manager",
    /** Scouting knowledge of players (0-100) beyond your own squad. */
    val scouting: MutableMap<Int, Int> = HashMap(),
    val scoutQueue: MutableList<Int> = ArrayList(),
    val followed: MutableList<Int> = ArrayList(),
    var difficulty: String = "normal",
    var autosave: String = "week",
    /** Rivalry intensity by team pair ("a|b", a < b). */
    val rivalries: MutableMap<String, Double> = HashMap(),
    var delegateBids: Boolean = false,
    var delegateRenewals: Boolean = false,
    /** Players the user has shortlisted. */
    val shortlist: MutableList<Int> = ArrayList(),
    /** Which background matches keep a 2D replay: important, mine, all, off. */
    var replays: String = "important",
    /** Box-score pages already stripped of old replays. */
    var replayPrunedPage: Int = 0,
    /** A series being played or watched live, kept so it can be resumed after the app closes. */
    var live: LiveState? = null,
    /** Spectator career: stop advancing before followed teams play. */
    var stopForFollowed: Boolean = true,
    /** Active players per game the youth intake keeps the world near (set at creation). */
    val poolTarget: MutableMap<String, Int> = HashMap(),
    /** Fearless rules per game and event type ("lol:msi" → "insane"); changed by major patches. */
    val fearlessRules: MutableMap<String, String> = HashMap(),
    /** Spectator career (no club). */
    var spectator: Boolean = false,
    /** Character usage per season: "season|charId" (and "season|map|charId" for shooters) → games, wins, bans. */
    val charStats: MutableMap<String, IntArray> = HashMap(),
    /** Fictional characters and weapons released by patches. */
    val customChars: MutableList<CustomChar> = ArrayList(),
    val customWeapons: MutableList<CustomWeapon> = ArrayList(),
    /** Your job: coach-gm, head-coach, gm, director, owner or commissioner. */
    var role: String = "coach-gm",
    /** A fully fictional world (no real teams or players). */
    var fictional: Boolean = false,
    /** Areas handed to your staff (lineups, training, signings, sales, renewals, staff, scouting, facilities). */
    val delegation: MutableMap<String, Boolean> = HashMap(),
    /** User-created competitions (drafts and published, with their editions). */
    val customComps: MutableList<CustomComp> = ArrayList(),
    /** Folder name of this save's box-score pages (blank: the world name). Each save file has its own. */
    var pagesKey: String = "",
    /** Sponsorship offers waiting for your answer. */
    val sponsorOffers: MutableList<SponsorOffer> = ArrayList(),
    var nextOfferId: Int = 1,
    /** League import limits changed by the commissioner (league id → imports allowed in a lineup, -1 none). */
    val importRules: MutableMap<Int, Int> = HashMap(),
    /** Games whose rules allow coach comms in fights (introduced by a patch). */
    val coachCommsTitles: MutableList<String> = ArrayList(),
    /** Picture links you set in the database editor: "player:12", "team:3", "org:5", "league:2", "comp:9", "char:lol-ahri". */
    val images: MutableMap<String, String> = HashMap(),
    /** Simulation detail: "full" (every match on the 2D engines) or "fast" (unwatched matches use a quick model). */
    var simDetail: String = "balanced",
    /** The season the career started in (no transfers during it; 0 for older saves). */
    var firstSeason: Int = 0,
    /** MOBA items added by patches (new releases). */
    val customItems: MutableList<CustomItem> = ArrayList(),
    /** Patch changes to items: item id → scale of its stats (1 = as released). */
    val itemMods: MutableMap<String, Double> = HashMap(),
    /** Kinds of neutral objectives added by patches (fictional). */
    val customNeutrals: MutableList<CustomNeutral> = ArrayList(),
    /** Patch changes to neutral objective buffs: kind id → scale of its numbers. */
    val neutralMods: MutableMap<String, Double> = HashMap(),
    /** Runes / emblems / arcana / talents added by patches (fictional). */
    val customRunes: MutableList<CustomRune> = ArrayList(),
    /** Patch changes to runes and the like: id → scale of its stats. */
    val runeMods: MutableMap<String, Double> = HashMap(),
    /** Spells added by patches (fictional). */
    val customSpells: MutableList<CustomSpell> = ArrayList(),
    /** Patch changes to spells: id → strength (cooldowns divided by it). */
    val spellMods: MutableMap<String, Double> = HashMap(),
    /** Spells a patch removed from the game. */
    val removedSpells: MutableList<String> = ArrayList(),
    /** Role metas per game (titleId → one option per group, comma-separated, see titles.RoleMeta); none = the game's starting meta. */
    val roleMetas: MutableMap<String, String> = HashMap(),
    /** Invitations to competitions (ranking-based invites; the team accepts or declines before the deadline). */
    val invites: MutableList<Invite> = ArrayList(),
    /** Mentor relationships (veterans or staff teaching less experienced players). */
    val mentorships: MutableList<Mentorship> = ArrayList(),
    /** Development plans and pathway stages of players (one per player at most). */
    val devPlans: MutableList<DevPlan> = ArrayList(),
    /** Pre-match preparation plans (one per team and fixture), locked when the match starts. */
    val preps: MutableList<PrepPlan> = ArrayList(),
    /** Staff system version (0: the first staff model; see mgmt.Staffing.migrate). */
    var staffVersion: Int = 0,
    /** Approaches for staff under contract (compensation offers between clubs). */
    val staffBids: MutableList<StaffBid> = ArrayList(),
    var nextStaffBid: Int = 1,
    /** National squad announcements (players with the selectors' reasons, the coach), kept for two seasons. */
    val squads: MutableList<SquadPick> = ArrayList(),
    /** 1: national eligibility by nationality only (residency no longer grants a second nationality). */
    var natFix: Int = 0,
    /** MOBA rating calibration per game and lineup slot (see sim.StatBook.calibrate). */
    val ratingCal: MutableMap<String, DoubleArray> = HashMap(),
    /** Competition formats per game (seeds, play-ins, stage formats, qualification), changed by major patches (see comp.Formats). */
    val formats: MutableMap<String, TitleFormat> = HashMap(),
    /** Picks, wins and bans on each game's current patch ("titleId|charKey" → games, wins, bans); archived into the patch when the next one comes. */
    val patchRun: MutableMap<String, IntArray> = HashMap(),
    /** Weekly solo queue snapshots (each game's ladder top every Monday), kept for history. */
    var soloWeeks: MutableList<SoloWeek> = ArrayList(),
    /** Prestige of each event family (defKey), smoothed season to season (see comp.Prestige); new editions start from it. */
    val prestige: MutableMap<String, Double> = HashMap(),
    /** Fictional shooter maps released by major patches (see sim.MapForge). */
    val customMaps: MutableList<CustomMap> = ArrayList(),
    /** Competitive map pool per shooter: titleId → map ids, comma-separated, oldest first; none = the starting pool. */
    val mapPools: MutableMap<String, String> = HashMap(),
    /** Map pool changes announced by major patches (applied when the next season starts). */
    val mapPoolLog: MutableList<MapPoolChange> = ArrayList(),
    /** Rounds by map ("season|mapId", see mgmt.MapPools.F_*) and team records by map ("season|mapId|teamId": games, wins, rounds won, rounds lost; two seasons kept). */
    val mapStats: MutableMap<String, IntArray> = HashMap(),
    /** How each game's global popularity has moved since the save began (titleId → multiplier, 1 = as it started; see comp.Prizes). */
    val gamePop: MutableMap<String, Double> = HashMap(),
    /** Which old box scores to keep (see game.BoxRetention): category → past seasons kept (-1 all, 0 only this season); missing = default. */
    val boxKeep: MutableMap<String, Int> = HashMap(),
    /** Series watched (or played) live, oldest first, the last 200: the only matches that keep a 2D replay (Watch → Watched live). */
    val watched: MutableList<Int> = ArrayList(),
    /** Each league's rules by season: salary cap, luxury tax, import limit (see mgmt.SalaryCap). */
    val leagueRules: MutableList<LeagueRules> = ArrayList(),
    /** Luxury tax by "season:teamId": paid (positive) or the team's share of the league's tax (negative). */
    val capTax: MutableMap<String, Double> = HashMap(),
    /** Past teams added (1: some, careers from before 23 Dec 2026; 2: all of the list; see gen.PastTeams). */
    var histTeams: Int = 0,
    /** Community clubs of the countries no league covers (1: created; see mgmt.Circuits.ensureCountries). */
    var countryClubs: Int = 0,
    /**
     * The next transfer offer's id (0: not set yet; see mgmt.Market.newOfferId). Offers are found by id, never by
     * their place in [offers], which is trimmed in long careers.
     */
    var nextBidId: Int = 0,
    /** News from two or more seasons ago, oldest first, packed in blocks (see NewsArchive). */
    var newsArchive: MutableList<NewsBlock> = ArrayList(),
    /** Solo queue weekly snapshots from two or more seasons ago, packed per game and season (see SoloArchive). */
    var soloArchive: MutableList<SoloPack> = ArrayList(),
    /** Men-only conversion of an older save done (see mgmt.MaleOnly; 0: not yet). */
    var maleFix: Int = 0,
    /**
     * Faces you set in the face editor: "p:12" (player 12), "s:3" (staff member 3) → the face in facesjs's JSON (see
     * ui.FaceArt). Everyone else's face is made from their seed and never saved.
     */
    val faces: MutableMap<String, String> = HashMap(),
    /** Names for real people whose real name the data lacks, given in an older save (see mgmt.RealNames; 0: not yet). */
    var nameFix: Int = 0,
    /** Crests you made in the crest editor: organisation id → the crest (ui.Crest's saved form). Other clubs' logos are drawn from their seeds. */
    val crests: MutableMap<Int, String> = HashMap(),
    /** Awards whose performance bonuses are paid (an index into [awards]; -1: start counting now, see mgmt.Clauses). */
    var bonusAwards: Int = -1,
    /** National squads named two or more years ago, packed per game and year (see SquadArchive; [squads] keeps the last two years). */
    var squadArchive: MutableList<SquadPack> = ArrayList(),
    val tenures: MutableList<dev.uem.em.mgmt.Tenure> = ArrayList(),
    val trials: MutableList<dev.uem.em.mgmt.TrialResult> = ArrayList(),
    val missions: MutableList<dev.uem.em.mgmt.ScoutMission> = ArrayList(),
    val youthCups: MutableList<dev.uem.em.mgmt.YouthCup> = ArrayList(),
    val pipelines: MutableMap<String,Double> = HashMap(),
    val managerStanding: MutableMap<String,Int> = HashMap(),
    /** Optional per-career home shortcuts and hidden widget keys. */
    var dashboard: List<String> = emptyList(),
    val directoryWatches: MutableList<dev.uem.em.mgmt.DirectoryWatch> = ArrayList(),
    /** Every country's amateur scene in every game (see mgmt.Amateur), and the games' amateur players in packed columns. */
    val amScenes: MutableList<AmScene> = ArrayList(),
    val prospects: MutableList<Prospects> = ArrayList(),
    /** National amateur leagues set up (1; see mgmt.Amateur.ensure). */
    var amateurNat: Int = 0,
    /** Continental Amateur Finals played (compact): "title|season|continent" → "W:scene.club;R:scene.club;N:entrants". */
    val amFinals: MutableMap<String, String> = HashMap(),
    /** What lineup synergy is measured against in each game (see sim.Composites.refresh). */
    val synergy: MutableList<SynergyRef> = ArrayList(),
    /** Each game's standard of play (see mgmt.Standard): titleId → the level the world started at, and how far above it the best players are now. */
    val standards: MutableMap<String, DoubleArray> = HashMap(),
    /** Heroes can be played outside their profile positions (1; see titles.LaneFit.begin). */
    var softLanes: Int = 0,
    /** Real teams of the past have the made-up clubs' league places (1; see mgmt.PastPlaces.ensure). */
    var pastPlaces: Int = 0,
    /** The first box-score page written by a version that notes which pages hold a 2D replay (0: none yet), and the pages that do. */
    var replaySince: Int = 0,
    val replayPages: MutableList<Int> = ArrayList(),
    /** The national and regional leagues of 22 Dec 2026 are in this career (1; see gen.WorldGen.joinLeagues). */
    var moreLeagues: Int = 0,
    /** Its real organisations are based where they are in reality (1; see gen.ClubHomes). */
    var clubHomes: Int = 0,
    /** The first season that began on 1 January (0: none yet; the seasons before it began on 22 November, see comp.Season.turn). */
    var yearStart: Int = 0,
    /** The games start with a few overpowered characters at most (1: careers since 24 Dec 2026; see mgmt.PatchState). */
    var metaRule: Int = 0,
    /** Your jobs with national teams, the present one last, and the federations waiting for your answer (see mgmt.NationalJobs). */
    val nationalJobs: MutableList<dev.uem.em.mgmt.NationalJob> = ArrayList(),
    val nationalOffers: MutableList<dev.uem.em.mgmt.NationalOffer> = ArrayList(),
    /** Your calls of the world championships, year after year (see mgmt.Pickem). */
    val pickems: MutableList<dev.uem.em.mgmt.PickemEntry> = ArrayList(),
    /** Open trials of amateur clubs you run, the next one last (see mgmt.OpenTrials). */
    val openTrials: MutableList<dev.uem.em.mgmt.OpenTrial> = ArrayList(),
    /** Clubs of yours that went up a division, who won the place, and their firsts afterwards (see mgmt.FirstPro). */
    val wentUp: MutableList<dev.uem.em.mgmt.WentUp> = ArrayList(),
    /** The months of your players out on loan (see mgmt.LoanCheck). */
    val loanNotes: MutableList<dev.uem.em.mgmt.LoanNote> = ArrayList(),
    /** 1: results of followed teams stay covered until you have seen them; [covered]: these series (see mgmt.Spoilers). */
    var spoilers: Int = 0,
    @Serializable(with = IntListSerializer::class) val covered: MutableList<Int> = IntList(),
    /** The last weeks of ranked games: how much everybody played (see mgmt.SoloMatches, which tells the single games from it). */
    var soloLogs: MutableList<SoloLog> = ArrayList(),
    /** Which list of brands the organisations were joined by (see [dev.uem.em.gen.Brands]). */
    var brands: Int = 0,
    /** Every move of the coaches and general managers, the oldest first (see [dev.uem.em.mgmt.CoachMarket]). */
    val staffMoves: MutableList<StaffMove> = ArrayList(),
    /** Clubs you founded, the first one first (see [dev.uem.em.mgmt.OwnClub]). */
    val ownClubs: MutableList<dev.uem.em.mgmt.FoundedClub> = ArrayList(),
    /** The expansion drafts, the oldest first (see [dev.uem.em.mgmt.ExpansionDraft]). */
    val drafts: MutableList<dev.uem.em.mgmt.LeagueDraft> = ArrayList(),
    /** Cups organisations hold themselves, yours above all (see [dev.uem.em.mgmt.OwnCups]). */
    val ownCups: MutableList<dev.uem.em.mgmt.OwnCup> = ArrayList(),
    /** Organisations that went into a game or left one, the oldest first (see [dev.uem.em.mgmt.Exits]). */
    val orgMoves: MutableList<dev.uem.em.mgmt.OrgMove> = ArrayList(),
    /** Farewell matches for players who stopped (mgmt.Farewells): planned, played and called off. */
    val farewells: MutableList<dev.uem.em.mgmt.Farewell> = ArrayList(),
    /** The shirts of the clubs you run, one for each season (see mgmt.Shirts; what other clubs wear is worked out). */
    val shirts: MutableList<dev.uem.em.mgmt.Shirt> = ArrayList(),
    /** A second unfinished live series, played beside [live] on a wide screen. */
    var beside: LiveState? = null,
) {
    /** Where this world's box-score pages live. */
    fun pagesName() = pagesKey.ifBlank { name }
    /** Multi-year simulation in progress: staff run every area (not saved). */
    @kotlinx.serialization.Transient
    var autopilot: Boolean = false

    /** Fixture ids by day (rebuilt after loading; not saved). */
    @kotlinx.serialization.Transient
    var schedule: HashMap<Int, MutableList<Int>> = HashMap()

    /** The amateur season this small world was rebuilt for (null: a career; see mgmt.AmateurBooks; never saved). */
    @kotlinx.serialization.Transient
    var book: dev.uem.em.mgmt.Book? = null

    /** The seed the games' patches follow: a rebuilt season is played on its career's. */
    val gameSeed: String get() = book?.gameSeed ?: seed

    /** The leagues' first match days this season, for the winter window (see comp.RegionalCalendar; not saved). */
    @kotlinx.serialization.Transient
    var openings: dev.uem.em.comp.RegionalCalendar.Days? = null

    /** The day the old match plans were last cleared out (see mgmt.Prep.lock; not saved). */
    @kotlinx.serialization.Transient
    var prepsKept: Int = -1

    /** The national teams by game and nation (not saved). */
    @kotlinx.serialization.Transient
    val nationalTeams = NationalTeams()

    /** Players out on loan by the club they belong to (built when needed; dropped when a loan starts or ends; not saved). */
    @kotlinx.serialization.Transient
    @Volatile var loansOut: Map<Int, IntArray>? = null

    fun rebuildSchedule() {
        schedule = HashMap()
        for (f in fixtures) if (!f.done) schedule.getOrPut(f.day) { ArrayList() }.add(f.id)
    }

    fun isUserTeam(teamId: Int) = teamId >= 0 && teams[teamId].orgId == userOrg && userOrg >= 0

    /** The national team you coach beside your club (-1: none; see mgmt.NationalJobs). */
    val nationalTeam: Int get() = if (nationalJobs.isEmpty()) -1 else nationalJobs[nationalJobs.size - 1].let { if (it.ended == 0) it.teamId else -1 }

    /** A team whose matches are yours: one of your club's, or the national team you coach (whose players are not your club's: see [isUserTeam]). */
    fun isMine(teamId: Int) = teamId >= 0 && (isUserTeam(teamId) || teamId == nationalTeam)
    /** What is kept of a series left unfinished in the live view: it goes on from there. */
    fun unfinished(fixtureId: Int): LiveState? = live?.takeIf { it.fixtureId == fixtureId } ?: beside?.takeIf { it.fixtureId == fixtureId }
}

@Serializable
class Player(
    val id: Int,
    var first: String,
    var last: String,
    var handle: String,
    var birth: Int,
    var nat: String,
    var titleId: String,
    var roles: List<String>,
    /** 86 attributes, 1..99. */
    @ProtoPacked @Serializable(with = SkillsSerializer::class) var attrs: Skills,
    /** Input proficiency: touch, mouse & keyboard, controller. */
    @ProtoPacked var input: DoubleArray,
    @Serializable(with = StrDoubleMapSerializer::class) var profTitle: MutableMap<String, Double> = StrDoubleMap(),
    @Serializable(with = StrDoubleMapSerializer::class) var profRole: MutableMap<String, Double> = StrDoubleMap(),
    /** Character proficiency in the main title, by character id. */
    @Serializable(with = StrDoubleMapSerializer::class) var profChar: MutableMap<String, Double> = StrDoubleMap(),
    @Serializable(with = StrDoubleMapSerializer::class) var profMap: MutableMap<String, Double> = StrDoubleMap(),
    @Serializable(with = StrDoubleMapSerializer::class) var profWeapon: MutableMap<String, Double> = StrDoubleMap(),
    var teamId: Int = -1,
    var pa: Double = 0.0,
    var ca: Double = 0.0,
    var form: Double = 0.0,
    var morale: Double = 65.0,
    var fatigue: Double = 0.0,
    var injuryUntil: Int = 0,
    var injury: String = "",
    var dev: Dev = Dev(),
    /** ambition, loyalty, temperament, ego, greed, controversy, pressure (1..99). */
    @ProtoPacked var pers: IntArray = IntArray(7) { 50 },
    var salary: Double = 0.0,
    var contractEnd: Int = 0,
    var value: Double = 0.0,
    var rep: Double = 0.0,
    var real: Boolean = false,
    var realSrc: String = "",
    var realEst: List<String> = emptyList(),
    /** Season lines: finished seasons packed (see [SeasonLines]), saved as an ordinary list. */
    @Serializable(with = SeasonLinesSerializer::class) var stats: MutableList<SeasonLine> = SeasonLines(),
    /** Club moves, packed (see [CareerLog]); a change to one is written back with `set`. */
    @Serializable(with = CareerLogSerializer::class) var career: MutableList<CareerEntry> = CareerLog(),
    @ProtoPacked @Serializable(with = FloatListSerializer::class) var caHistory: MutableList<Float> = FloatList(),
    var retiredSeason: Int = 0,
    var attrVersion: Int = 0,
    var joinedDay: Int = 0,
    var listed: Boolean = false,
    var unhappy: Double = 0.0,
    var awards: MutableList<String> = ArrayList(),
    /** On loan: the parent team and the season the loan ends. */
    var loanFrom: Int = -1,
    var loanUntil: Int = 0,
    /** Pre-contract: joins this team on 1 January (see mgmt.Deals; its length and clauses in [preTerms]). */
    var preContractTeam: Int = -1,
    var preContractSalary: Double = 0.0,
    /** Solo queue: ladder rating (0 = not placed yet), this season's games / wins, season peak, last week's change. */
    var soloMmr: Double = 0.0,
    var soloGames: Int = 0,
    var soloWins: Int = 0,
    var soloPeak: Double = 0.0,
    var soloDelta: Double = 0.0,
    /** How much the player likes to grind solo queue (-1..1); set when first placed. */
    var soloGrind: Double = 0.0,
    /** Found on the ladder: an amateur who has never played professionally. */
    var amateur: Boolean = false,
    /** Past seasons on the ladder: "season|final rating|games|wins|peak". */
    @Serializable(with = SoloHistorySerializer::class) var soloHistory: MutableList<String> = SoloHistory(),
    /** An import waiting for a work visa cannot play for the club until this day (for a national team, yes). */
    var visaUntil: Int = 0,
    /** Second nationality (from the data, or earned after three straight seasons at clubs of one country). */
    var nat2: String = "",
    /** Country of the player's club and the consecutive seasons spent there (toward a second nationality). */
    var resCountry: String = "",
    var resYears: Int = 0,
    /** University the player is enrolled at (collegiate eligibility), blank if none. */
    var enrolled: String = "",
    /** Specialized circuits the player is registered as eligible for ("gc": VALORANT Game Changers; fictional players only). */
    var circuits: String = "",
    /** What the player wants from a team, weights summing to 100 in [dev.uem.em.mgmt.Ambitions.KEYS] order (empty: not set yet). */
    @ProtoPacked var ambitions: IntArray = EMPTY_INTS,
    /** Day the player asked to leave (0: settled). */
    var wantsOutDay: Int = 0,
    /** Country where three straight seasons made the player a local (not an import) — residency, not nationality. */
    var residency: String = "",
    /** Solo queue kills, deaths and assists this season (totals). */
    var soloK: Double = 0.0,
    var soloD: Double = 0.0,
    var soloA: Double = 0.0,
    /** Academy team this player was called up from for the main team's matches (-1: not called up). */
    var callUpFrom: Int = -1,
    /** The main-team player they cover: when that player is available again, they go back to the academy (-1: until sent back; below -1, in
     *  your club: minus the day they go back unless you decide otherwise). */
    var callUpFor: Int = -1,
    /** First day the player may be sold or traded to another club (see [dev.uem.em.mgmt.Holds]); 0: free to move. */
    var lockUntil: Int = 0,
    /** Every contract signed in this save and every departure, oldest first (see [dev.uem.em.mgmt.Contracts]). */
    @Serializable(with = ContractLogSerializer::class) var contracts: MutableList<ContractRec> = ContractLog(),
    /**
     * Ratings at the end of each season (see [dev.uem.em.mgmt.Yearly]): 12 bytes a season — season - 2000, CA, PA
     * and the nine attribute summaries (mechanics, combat, macro, game sense, mentality, teamplay, strategy, MOBA,
     * shooter), each rounded to a whole number.
     */
    var yearly: ByteArray = EMPTY_BYTES,
    /** Third to fifth nationalities, comma-separated (gained by naturalisation or heritage; empty for most players). */
    var natMore: String = "",
    /** The last off-season swing to current ability (see [dev.uem.em.mgmt.Swings]) and the season it ended. */
    var swing: Float = 0f,
    var swingSeason: Int = 0,
    /** "breakout", "slump", "surge" (a dramatic rise), "collapse" (a dramatic fall) or "" (an ordinary swing). */
    var swingKind: String = "",
    /** Each season's highest current ability on a club roster (see [dev.uem.em.mgmt.Peaks]): two bytes a season, season - 2000 and CA. */
    var peaks: ByteArray = EMPTY_BYTES,
    /**
     * Seasons at clubs in each country, counted at the end of every season and never reset: leaving a country pauses its
     * count, which goes on when the player comes back ("KR:3,CN:2"; see [dev.uem.em.mgmt.Naturalise]). Five seasons in a
     * country earn its nationality.
     */
    var natSeasons: String = "",
    /** How each nationality after the first was gained: "CN:n2031" (naturalised in 2031), "PH:h2028" (family heritage). */
    var natVia: String = "",
    /**
     * The real name is not in the data: [first] and [last] were made by the game for the player's country (see
     * mgmt.RealNames). Shown as generated on the player's page; faces ignore it.
     */
    var nameGen: Boolean = false,
    /** Release clause of the contract: a club that pays this fee takes the player, the selling club has no say (0: none; mgmt.Clauses). */
    var buyout: Double = 0.0,
    /** Performance bonus of the contract: paid for every trophy the club wins with the player and every individual award (0: none). */
    var perfBonus: Double = 0.0,
    var saleRights: dev.uem.em.mgmt.SaleRights? = null,
    var loanPrice: Double = 0.0,
    var path: dev.uem.em.mgmt.PlayerPath? = null,
    var followers: Int = 0,
    @ProtoPacked var riverDuels:IntArray=EMPTY_INTS,
    @ProtoPacked var utilityTotals:IntArray=EMPTY_INTS,
    /** The length and the clauses agreed with [preContractTeam] (null: two seasons and the usual signing bonus). */
    var preTerms: PreTerms? = null,
    /** The number they had as a prospect of an amateur league (0: none; see mgmt.Amateur.materialize): their face follows from it, before and after. */
    var amSeed: Long = 0,
) {
    // Rebuilt from the save's own season lines on first use. Never shared across careers.
    @kotlinx.serialization.Transient internal var milestoneTotals: IntArray? = null
    /** The number their drawn pictures follow from. */
    val look: Int get() = if (amSeed != 0L) ((amSeed ushr 1) % 1_900_000L).toInt() else id
    val retired get() = retiredSeason != 0
    /** Every nationality, up to five (the first is the main one). A player may play for any of these nations (no cap-tying). */
    fun nats(): List<String> = buildList { add(nat); if (nat2.isNotEmpty()) add(nat2); if (natMore.isNotEmpty()) natMore.split(',').forEach { if (it.isNotBlank()) add(it.trim()) } }.distinct().take(MAX_NATS)
    /** Add a nationality (false when the player already holds it or holds five). */
    fun addNat(cc: String): Boolean {
        if (cc.isBlank() || cc in nats() || nats().size >= MAX_NATS) return false
        if (nat2.isEmpty()) nat2 = cc else natMore = (natMore.split(',').filter { it.isNotBlank() } + cc).joinToString(",")
        return true
    }
    val mainRole get() = roles[0]
    /** Rating cache of this player object (not saved). Kept per object so two worlds in one process never share entries. */
    @kotlinx.serialization.Transient @Volatile @JvmField var ratingCache: dev.uem.em.sim.Ratings.Base? = null
    /** Draft preference lists of this player object (not saved; see Draft.preferred). */
    @kotlinx.serialization.Transient @JvmField var prefCache: Any? = null
    fun name() = if (first.isBlank() && last.isBlank()) handle else "$first \"$handle\" $last".trim()
}

/** What a pre-contract says besides the club and the salary (see mgmt.Deals.preContract). */
@Serializable
class PreTerms(val years: Int, val signing: Double = 0.0, val perf: Double = 0.0, val buyout: Double = 0.0)

/** A contract (or a departure: salary 0, [type] "released" / "contract ended") as it was signed. */
@Serializable
data class ContractRec(val day: Int, val season: Int, val teamId: Int, val salary: Double, val until: Int, val type: String,
    /** The clauses agreed (mgmt.Clauses): signing bonus paid, release clause, performance bonus (0: none; older records have none). */
    val signing: Double = 0.0, val buyout: Double = 0.0, val perf: Double = 0.0)

@Serializable
class Dev(var trajectory: String = "steady", var peakAge: Int = 23, var declineAge: Int = 26, var declineRate: Double = 1.0, var growthRate: Double = 1.0)

/** A player's season line in one title for one team (stats in the title's stat order). */
@Serializable
class SeasonLine(val season: Int, val titleId: String, val teamId: Int, var gp: Int = 0, var w: Int = 0, var l: Int = 0, var ratingSum: Double = 0.0, var mvps: Int = 0, @ProtoPacked var s: DoubleArray = DoubleArray(0))

/** Most nationalities a player can hold. */
const val MAX_NATS = 5

@Serializable
data class CareerEntry(val season: Int, val day: Int, val teamId: Int, val type: String, val intakePotential:Int=0)

@Serializable
class Team(
    val id: Int,
    var orgId: Int,
    val titleId: String,
    var name: String,
    var short: String,
    var region: String,
    var leagueId: Int = -1,
    val roster: MutableList<Int> = ArrayList(),
    /** Starting players in the title's lineup order (-1 = empty). */
    var lineup: MutableList<Int> = ArrayList(),
    var style: String = "",
    var aggression: Double = 50.0,
    var chemistry: Double = 60.0,
    var elo: Double = 1500.0,
    var metaAdapt: Double = 70.0,
    var coach: Double = 55.0,
    var real: Boolean = false,
    var realSrc: String = "",
    var active: Boolean = true,
    var lineupSig: Int = 0,
    val history: MutableList<TeamSeason> = ArrayList(),
    val trophies: MutableList<Trophy> = ArrayList(),
    val staffIds: MutableList<Int> = ArrayList(),
    var focus: String = "balanced",
    var intensity: Int = 60,
    var manualLineup: Boolean = false,
    /** Country code for a national team (Nations Cup), empty for clubs. */
    var nationalOf: String = "",
    /** Scrims per week (0-6): sharpness and chemistry, at the cost of fatigue. */
    var scrims: Int = 3,
    /** Where this team's data comes from (real snapshot, historical snapshot, fictional). */
    var dataNote: String = "",
    /** Main team this academy develops players for (-1 = not an academy). */
    var parentId: Int = -1,
    /** Solo queue practice the team asks of its players: 0 light, 1 normal, 2 heavy. */
    var soloFocus: Int = 1,
    /** Recent scrim blocks (newest last). */
    var scrimLog: MutableList<ScrimBlock> = ArrayList(),
    /** Scrim record on this patch by character (MOBAs, Valorant) or map (shooters): key → games, wins. */
    @Serializable(with = ScrimTallies::class) var scrimStats: Tallies = Tallies(),
    /** Patch the scrim record belongs to (a new patch halves the old record). */
    var scrimPatch: Int = -1,
    /** "" professional / academy / national; "amateur" (community club), "collegiate" (university team), "gc" (VALORANT Game Changers). */
    var kind: String = "",
    /** A roster being rebuilt ("blown up") until this day: the club sells, releases and signs more than usual. */
    var rebuildUntil: Int = 0,
    /** Why the last rebuild began (for news and the team page). */
    var rebuildNote: String = "",
    /** Characters shown in recent official series (MOBAs; fades every series): opponents' drafts read it. */
    @Serializable(with = ShownTallies::class) var shown: Tallies = Tallies(),
    /** National teams: the competition the current squad was selected for (-1: no squad; the team is empty between events). */
    var squadFor: Int = -1,
    /** Academies: the day the academy was founded (it starts with no players; -1 in older saves). */
    var foundedDay: Int = -1,
    /**
     * A club over its league's import limit gets one season to get within it (see [dev.uem.em.mgmt.Imports]): the
     * last season of that grace (0: none), the limit it was given for, and how many imports may play in a lineup
     * until it ends (the imports the club had when it began).
     */
    var importGrace: Int = 0,
    var importGraceLimit: Int = -1,
    var importGraceCap: Int = -1,
    /**
     * Country the club is based in: seasons there count toward its nationality (see
     * [dev.uem.em.mgmt.Naturalise.clubCountry]). Blank until first worked out, and for national teams.
     */
    var country: String = "",
    var campHost: Int = -1,
    var campUntil: Int = -1,
    var captain: Int = -1,
    var caller: Int = -1,
    var playbooks: List<dev.uem.em.mgmt.Playbook> = emptyList(),
    var practice: List<dev.uem.em.mgmt.SessionBooking> = emptyList(),
    var surprisePick: String = "",
    var surpriseStyle: String = "",
    var matchups: List<dev.uem.em.mgmt.MatchupRead> = emptyList(),
    var rotation: List<Int> = emptyList(),
    var affiliate: Int = -1,
    var partnerUntil: Int = 0,
    var academyPlan: dev.uem.em.mgmt.AcademyPlan? = null,
    /** Who was on the roster and could play when the coach last looked at the lineup, as one number (see [dev.uem.em.sim.Lineups.squad]; 0: not yet). */
    var squadSig: Int = 0,
)

/** One scrim block against a partner: games won and lost, and (for teams you follow) the picks of every game. */
@Serializable
class ScrimBlock(val day: Int, val opp: Int, val won: Int, val lost: Int, val picks: List<String> = emptyList(), val oppPicks: List<String> = emptyList(), val maps: List<String> = emptyList(), val results: String = "",
    /** Per game: the lineup slots whose pick was a test ("02": the first and the third player's), and a strategy it tried ("": its usual one). */
    val tests: List<String> = emptyList(), val styles: List<String> = emptyList())

@Serializable
class ScrimStat(var g: Int = 0, var w: Int = 0)

/** Games and wins with a character in a team's recent official series, fading with every series. */
@Serializable
class ShownStat(var g: Float = 0f, var w: Float = 0f)

@Serializable
class TeamSeason(val season: Int, val leagueId: Int, var position: Int, var w: Int, var l: Int, var elo: Double, @ProtoPacked val roster: IntArray = IntArray(0),
    /** National teams: the competition this squad played (-1 for a club season). */
    val compId: Int = -1)

/**
 * A national squad named for a competition: the players (positions, second-position picks), the
 * selectors' reason for each, the coaching staff, who came in and who dropped out.
 */
@Serializable
class SquadPick(val day: Int, val teamId: Int, val compId: Int, val titleId: String, val players: List<Int>, val roles: List<String>, val notes: List<String>,
    val coaches: List<Int>, val coachNotes: List<String>, val newIn: List<Int>, val dropped: List<Int>, val snubs: List<Int> = emptyList(),
    /** A smaller nation's squad for a continental qualifier: kept for the team page, not announced (22 Dec 2026). */
    val minor: Boolean = false)

@Serializable
class Trophy(val season: Int, val compId: Int, val name: String)

@Serializable
class Org(
    val id: Int,
    var name: String,
    var short: String,
    var country: String,
    var region: String,
    var rep: Double = 40.0,
    var fans: Double = 10000.0,
    var balance: Double = 1_000_000.0,
    var prestige: Double = 0.0,
    val teams: MutableList<Int> = ArrayList(),
    var real: Boolean = false,
    var colors: List<String> = listOf("#3a86ff", "#ffd166"),
    var sponsors: MutableList<Sponsor> = ArrayList(),
    val ledger: MutableList<LedgerLine> = ArrayList(),
    val months: MutableList<MonthFin> = ArrayList(),
    var facilities: IntArray = intArrayOf(3, 3, 3),
    /** Supporters by segment: core, casual, local, international. */
    @ProtoPacked var fanSeg: DoubleArray = DoubleArray(0),
    /** Players' streaming: 0 none, 1 normal, 2 heavy (more money and fans, less practice). */
    var streamPolicy: Int = 1,
    /** Merchandise range: 0 basic, 1 standard, 2 premium, 3 global (costs to run, sells more). */
    var merchLevel: Int = 1,
    /** How the organisation builds teams (see [dev.uem.em.mgmt.Ambitions.STRATEGIES]); blank until set. */
    var strategy: String = "",
    /** The organisation's venue: 0 none, 1 studio & content house, 2 esports arena, 3 stadium (see Business). */
    var venue: Int = 0,
    /** Content creators signed to the organisation. */
    var creators: MutableList<CreatorDeal> = ArrayList(),
    /** Fan events held (the last two years). */
    var fanEvents: MutableList<FanEvent> = ArrayList(),
    /** Money the owners took out of the organisation (AI organisations above their reserve; see Economy.OWNER_SHARE). */
    var withdrawn: Double = 0.0,
    var ownerOrg: Int = -1,
    var sharedOwnership: Boolean = false,
    var backed: Boolean = false,
    var distress: Int = 0,
    var closedSeason: Int = 0,
    var slotTarget: Int = -1,
    var slotBid: Double = 0.0,
    val honours: MutableList<dev.uem.em.mgmt.RetiredHandle> = ArrayList(),
    var identitySeason: Int = 0,
    var reaction: String = "",
    var reactionPlayer: Int = -1,
    var reactionDay: Int = 0,
    val budgets: MutableList<dev.uem.em.mgmt.Budget> = ArrayList(),
    val valuations: MutableList<dev.uem.em.mgmt.Valuation> = ArrayList(),
    /** What its drawn crest and colours follow from (0: its own number): an amateur club looks the same before and after it gets a record. */
    var mark: Int = 0,
    /** A team your organisation starts in another game on 1 January (see [dev.uem.em.mgmt.Expansion]). */
    var newTeam: NewTeam? = null,
    /** The organisation it became a part of (several clubs of one brand, see [dev.uem.em.gen.Brands]); -1: it stands on its own. */
    var joined: Int = -1,
) {
    /** The number its pictures are drawn from. */
    val look: Int get() = if (mark != 0) mark else id
}

/** A team arranged in another game: the way in (see [dev.uem.em.mgmt.Expansion.Way]), the league and the club it takes over (-1: none), the home country and the price. */
@Serializable
class NewTeam(val titleId: String, val way: Int, val leagueId: Int, val clubId: Int, val country: String, val cost: Double, val day: Int)

/** A content creator signed to an organisation: audience, monthly fee, until the end of a season. */
@Serializable
class CreatorDeal(val name: String, val platform: String, var followers: Double, val fee: Double, val untilSeason: Int, val titleId: String, val style: String, val signedDay: Int = 0, val playerId: Int = -1)

/** A fan event an organisation held: what it cost and brought in. */
@Serializable
class FanEvent(val day: Int, val kind: String, val cost: Double, val revenue: Double, val fans: Double, val rep: Double, val note: String = "")

@Serializable
class League(
    val id: Int,
    val titleId: String,
    val region: String,
    val tier: Int,
    var name: String,
    var short: String,
    val teamIds: MutableList<Int> = ArrayList(),
    var upperId: Int = -1,
    var lowerId: Int = -1,
    var real: Boolean = false,
    var realSrc: String = "",
    /** An academy league: second teams of the upper league's clubs (no promotion or relegation with it). */
    var academy: Boolean = false,
    /** League reforms: the leagues this one came from / became (a merger or a split), and the seasons it played. */
    val predecessors: MutableList<Int> = ArrayList(),
    val successors: MutableList<Int> = ArrayList(),
    var since: Int = 0,
    var until: Int = 0,
    /** A national league's country (the French LFL: FR), several for a league of a few countries ("DK SE NO FI IS"); blank for a league of a whole region. */
    val country: String = "",
) {
    /** Whether this is the league of [cc] itself (its national league, or the one it shares with a few neighbours). */
    fun isHome(cc: String): Boolean = cc.isNotEmpty() && (country == cc || (country.length > 2 && cc in country.split(' ')))
}

/**
 * One international event's format in a game (First Stand, MSI, Worlds): blank / 0 values keep the
 * calendar's default. Changed only by major patches (comp.Formats.evolve).
 */
@Serializable
class EventFormat(
    /** First stage: "swiss", "groups" or "none" (straight to the bracket). */
    var group: String = "",
    /** Bracket: "single" or "double" elimination. */
    var bracket: String = "",
    /** Best-of in the bracket and in the first stage. */
    var bo: Int = 0,
    var groupBo: Int = 0,
    /** Play-in before the main event: "decider", "group4", "group8", "swiss16", "knockout" (blank: none). */
    var playIn: String = "",
    var playInAdvance: Int = 0,
    /** World championship places from the leagues: "placings" (last split's playoffs) or "points" (circuit points). */
    var qual: String = "",
    /** The mid-season champion qualifies directly / its runner-up's region gets an extra seed: -1 the game's default, 0 no, 1 yes. */
    var winner: Int = -1,
    var runner: Int = -1,
    /** Main-event size when it has a play-in (0: every seed goes straight in). */
    var size: Int = 0,
    /** Teams in the play-in where the organiser sets it directly (VALORANT, CS2, Dota 2; 0: the default). */
    var playInTeams: Int = 0,
)

/** A change to a game's competitions, announced with a major patch. */
@Serializable
class FormatChange(val season: Int, val day: Int, val kind: String, val event: String, val text: String, val why: String = "", val leagues: List<Int> = emptyList(), val gain: List<Int> = emptyList(),
    /** Canonical id shared by the patch note, news and social posts ("lol-2029-2"). */
    val id: String = "",
    /** The season it applies from (0 in older saves: the next one). */
    val effective: Int = 0,
    /** announced → effective (or deferred / rejected when it could not be applied). */
    var status: String = "")

/** A game's evolving competition structure (see comp.Formats). */
@Serializable
class TitleFormat(
    val titleId: String,
    val events: MutableMap<String, EventFormat> = HashMap(),
    /** Seeds per league and event ("worlds:17" → 4); a league without one uses the calendar's allocation. */
    val seeds: MutableMap<String, Int> = HashMap(),
    /** Leagues ranked by recent international results, best first (decides main-event and play-in seeds). */
    var rank: List<Int> = emptyList(),
    /** League id → true: promotion and relegation with its lower leagues; false: franchised. Absent: the calendar's default. */
    val proRel: MutableMap<Int, Boolean> = HashMap(),
    /** Regional finals (last-chance qualifiers) for the world championship places not decided by placings. */
    var lastChance: Boolean = true,
    /** The best-of-the-rest invitational for teams that missed the world championship. */
    var invitational: Boolean = true,
    var lastReview: Int = 0,
    val log: MutableList<FormatChange> = ArrayList(),
    /** Promotion format per league with promotion/relegation: "rr" (round robin of all candidates) or "playoff" (bottom two vs the lower leagues' best two, cross-seeded semi-finals; the semi-final winners take the places). */
    val promo: MutableMap<Int, String> = HashMap(),
    /** The Continental Academy Champions League (the academy leagues' best two each). */
    var academyCup: Boolean = true,
    /** Changes announced ahead of time: they apply from their season (FormatChange.season + 1 is the announcement's next season; see Formats.pending). */
    val pending: MutableList<PendingChange> = ArrayList(),
    /** Host policy per event ("worlds" → "rotation" across continents, "champion": the last champion's region, "fixed": a permanent home). */
    val hosts: MutableMap<String, String> = HashMap(),
    /** The all-star event: every top league's all-stars (two per position) in a best-of-seven bracket. */
    var allStar: Boolean = true,
    /** The world championship's play-in (wildcard) has been given its default (once per save; after that only reviews change it). */
    var worldPlayIn: Boolean = false,
    /** A main event the first default play-in shrank has been given its places back (play-ins add seeds instead). */
    var worldPlayInFix: Boolean = false,
    /** Each league's format ("drr|single|6|5": regular season, playoff format, playoff teams, playoff best-of), changed by reviews. */
    val leagueFmt: MutableMap<Int, String> = HashMap(),
    /** Regional finals: teams (0: six), who plays ("" circuit points, "season" regular season standings, "all" every team not
     *  qualified) and format ("" groups then a knockout when six, "single", "double", "gauntlet"). */
    var rfTeams: Int = 0,
    var rfPick: String = "",
    var rfFormat: String = "",
    /** League coefficients (comp.Coefficients): a finished season's points per top league ("season:league" → points per team sent). */
    val coef: MutableMap<String, Double> = HashMap(),
    /** International places as the coefficient shared them out ("season:event:league" → places; from 22 Dec 2026). */
    val seats: MutableMap<String, Int> = HashMap(),
    /** Countries on their way out of a shared league and leagues on their way to each other (comp.Unions): seasons in a row in which everything spoke for it. */
    val talks: MutableMap<String, Int> = HashMap(),
)

/** A competition change announced in advance: applied when [effective]'s calendar is drawn up. */
@Serializable
class PendingChange(val kind: String, val effective: Int, val announced: Int, val text: String, val why: String = "", var status: String = "announced",
    /** "format": the game's format as it will be (JSON); a league reform: its parameters ("a=12;b=14"). */
    val state: String = "",
    /** The log entries (FormatChange ids) this announcement covers. */
    var ids: List<String> = emptyList())

enum class CompTier { LEAGUE, CHALLENGER, INTERNATIONAL, WORLDS, CUSTOM }
enum class StageType { RR, DRR, GROUPS, SWISS, SINGLE_ELIM, DOUBLE_ELIM }

@Serializable
class Competition(
    val id: Int,
    var name: String,
    var short: String,
    val titleId: String,
    val season: Int,
    val tier: CompTier,
    val leagueId: Int = -1,
    val split: Int = 0,
    val region: String = "",
    /** How entrants are found: "league:<id>", "top:<compId>:<count>", "circuit:<leagueId>:<count>", ... (see comp.Ecosystem.describe). */
    var entrants: List<String>,
    /** Stages (a finished event from two or more seasons ago keeps them packed, see [CompPacking]). */
    @Serializable(with = StagesSerializer::class) var stages: MutableList<Stage>,
    var teamIds: MutableList<Int> = ArrayList(),
    var current: Int = 0,
    var status: Int = 0, // 0 pending, 1 active, 2 done
    var startDay: Int = 0,
    var placements: MutableList<Int> = ArrayList(),
    val circuitPoints: List<Int> = emptyList(),
    var prizePool: Double = 0.0,
    val prestige: Int = 50,
    var fearless: Boolean = false,
    var realName: Boolean = false,
    /** Per-player stats in this competition. */
    @Serializable(with = StatMapSerializer::class) val pstats: MutableMap<Int, CompStats> = StatMap(),
    var mvp: Int = -1,
    /** Registered players per team (locked when the competition starts) and amendments used. */
    @Serializable(with = RegistrationsSerializer::class) var registrations: MutableMap<Int, Registration> = HashMap(),
    /** Draft rule across a series: none, soft, hard or insane Fearless (blank: from `fearless`). */
    var fearlessMode: String = "",
    /** Best-of of the final (0 = the title's default). */
    var finalBo: Int = 0,
    /** User-created competition this edition belongs to (-1 = official calendar). */
    var customId: Int = -1,
    /** Coach comms in fights: -1 the game's rule, 0 not allowed, 1 allowed. */
    var coachComms: Int = -1,
    /** Tactical timeouts per team per map in shooters (-1: the game's default). */
    var timeouts: Int = -1,
    /** Promotion tournament: the league whose places it decides (-1: not one). */
    var promoLeague: Int = -1,
    /** The competition this edition belongs to across seasons (e.g. "lol:L17:split1", "valorant:champions"). */
    var defKey: String = "",
    /** Ruleset the edition was created with (comp.Rulesets id); kept after the season, never rewritten. */
    var rules: String = "",
    /** Qualification ledger: how every entrant got its place (route, source result, replacements). */
    @Serializable(with = EntriesSerializer::class) var entries: MutableList<QualEntry> = ArrayList(),
    /** Circuit of a development event: "amateur", "collegiate", "gc" (blank: professional calendar). */
    var circuit: String = "",
    /** Eligibility rule, evaluated per player when registering and fielding ("amateur", "enrolled;age<=25", "circuit:gc"). */
    var elig: String = "",
    /** Host city ("Seoul, KR") and the bids it beat (blank: not hosted / older saves). */
    var host: String = "",
    var hostNote: String = "",
    /** Per-player stats in each stage (key: stage index × STAGE_KEY + player id), for stage MVPs and the stats range. */
    @Serializable(with = StatMapSerializer::class) val stageStats: MutableMap<Int, CompStats> = StatMap(),
    /** Teams the format plans for (an international's main event or play-in; 0: count the entry rules). */
    var plannedTeams: Int = 0,
    /** Day of the last series, kept once the event is over (0: not known yet; see mgmt.Rankings.endDay). */
    var endDay: Int = 0,
    /**
     * A finished event from two or more seasons ago: its [stages], [registrations] and [entries], protobuf-encoded and
     * deflated (empty: they are in those fields). About a tenth of their memory; read through [CompPacking].
     */
    var packed: ByteArray = ByteArray(0),
    /** Append-only migration. Older events have no launch and receive no retroactive payment. */
    var skinLine: ChampionshipLine? = null,
    /** Opening attendance, zero for older editions or events without an arena. */
    var attendance: Int = 0,
    /**
     * The edition's standout single-game performance so far (the Play of the Split and of each event, mgmt.Plays):
     * "score|player|team|fixture|game|k|d|a|clutch|multikills|character|map|opponent|flags" (blank: none yet; editions
     * before 22 Dec 2026, qualifiers and exhibitions have none).
     */
    var bestPlay: String = "",
    /** World championships: the MVP skins (mgmt.ChampionshipSkins). */
    var mvpSkins: List<MvpSkin> = emptyList(),
) {
    init { if (packed.isNotEmpty()) CompPacking.attach(this) }

    /** A player's stats in one stage (null if none). */
    fun stageStat(stage: Int, pid: Int): CompStats? = stageStats[stage * STAGE_KEY + pid]
    /** A finished event's stats packed into arrays ([StatMap]); [unpackStats] before changing them. */
    fun packStats() { (pstats as? StatMap)?.freeze(); (stageStats as? StatMap)?.freeze() }
    fun unpackStats() { (pstats as? StatMap)?.thaw(); (stageStats as? StatMap)?.thaw() }
    /** After reading a save: packed for an event that is over, open to change for any other. */
    fun settleStats() = if (status == 2) packStats() else unpackStats()
    /** Every player's stats in one stage: player id → stats. */
    fun stageRows(stage: Int): Map<Int, CompStats> = stageStats.filterKeys { it / STAGE_KEY == stage }.mapKeys { it.key % STAGE_KEY }

    val done get() = status == 2

    /**
     * Called off, or over without a single team (before 23 Dec 2026 the cups and university leagues of leagues that had
     * merged were still planned, with nobody to play them): the lists of events leave it out.
     */
    val neverPlayed get() = status == 2 && (name.endsWith("(cancelled)") || (teamIds.isEmpty() && placements.isEmpty()))
}

/** A league's rules in one season, set when its calendar is drawn up (see mgmt.SalaryCap). */
@Serializable
class LeagueRules(
    val leagueId: Int,
    val season: Int,
    /** Salary cap: "none", "soft" (a team may go over and pays the luxury tax) or "hard" (no signing that takes the payroll over it). */
    var cap: String = "none",
    var capAmount: Double = 0.0,
    /** Luxury tax: charged on the payroll above the line at the end of the season, at this rate per dollar (0: none). */
    var taxLine: Double = 0.0,
    var taxRate: Double = 0.0,
    /** Imports allowed on a roster, substitutes included (-1: no limit), and the roster limit. */
    var imports: Int = -1,
    var roster: Int = 0,
    /** What changed this season and why (blank: as the season before). */
    var note: String = "",
    /** Luxury tax collected at the end of the season. */
    var taxCollected: Double = 0.0,
    /** The import limit announced for the next season (-2: no change announced; -1: no limit). */
    var importsNext: Int = -2,
)

/** Key spacing of per-stage stats (stage index × STAGE_KEY + player id). */
const val STAGE_KEY = 10_000_000

@Serializable
class CompStats(var teamId: Int, var gp: Int = 0, var w: Int = 0, var r: Double = 0.0, var m: Int = 0, @ProtoPacked var v: DoubleArray = DoubleArray(0))

@Serializable
class Stage(
    val name: String,
    val type: StageType,
    var startDay: Int,
    val bestOf: Int,
    val dows: List<Int> = listOf(5, 6),
    val groups: Int = 0,
    val advance: Int = 0,
    val daysBetween: Int = 2,
    val swissWins: Int = 3,
    val swissLosses: Int = 3,
    @Serializable(with = IntListSerializer::class) var teamIds: MutableList<Int> = IntList(),
    var standings: MutableList<Standing> = ArrayList(),
    @Serializable(with = IntListSerializer::class) var fixtureIds: MutableList<Int> = IntList(),
    var bracket: MutableList<BracketNode> = ArrayList(),
    var swissRound: Int = 0,
    var status: Int = 0,
    @Serializable(with = IntListSerializer::class) var placements: MutableList<Int> = IntList(),
    /**
     * A knockout's shape: "" a bracket, "gauntlet" a ladder (the lowest seeds play first, the winner climbs to the top seed),
     * "cup" a bracket whose first round is a single map (national open cups).
     */
    var variant: String = "",
    /** The stage's MVP, kept when the stage ends (-1 none; -2 not kept: stages that ended before it was kept). */
    var mvp: Int = -2,
    /** The teams in the order their balls were drawn (see comp.Draw); empty: the stage was set by the seeding. */
    @Serializable(with = IntListSerializer::class) var balls: MutableList<Int> = IntList(),
)

@Serializable
class Standing(val teamId: Int, var w: Int = 0, var l: Int = 0, var gw: Int = 0, var gl: Int = 0, val group: Int = 0)

/** Bracket node; sources are "s<seed>", "w<node>" (winner of) or "l<node>" (loser of). */
@Serializable
class BracketNode(
    val id: String,
    val round: Int,
    val label: String,
    val a: String,
    val b: String,
    val elimPlace: Int,
    val isFinal: Boolean,
    val bestOf: Int,
    var teamA: Int = -2,
    var teamB: Int = -2,
    var fixtureId: Int = -1,
    var winner: Int = -2,
    var loser: Int = -2,
)

@Serializable
class News(val day: Int, val title: String, val body: String, val teamIds: List<Int> = emptyList(),
    // Append-only protobuf field. Decoding old live or archived stories migrates them to ordinary news.
    val milestonePlayer: Int = -1,
    // Older live and archived articles have no opening forecast.
    val forecastComp: Int = -1)

/** Box scores of one series. Not part of the world save: kept in weekly box-score pages. */
@Serializable
class MatchRecord(val fixtureId: Int, val day: Int, val games: List<GameRecord>)

@Serializable
class GameRecord(
    val winner: Int,
    val duration: Int,
    val mapId: String,
    /** Which series team played the first (blue / Radiant / attack-first) side. */
    val blue: Int = 0,
    /** Side choice: chooser, 0 side / 1 pick order, 0 coin / 1 previous loser. */
    @ProtoPacked val sel: IntArray = IntArray(0),
    val bans: List<String> = emptyList(),
    val picks: List<String> = emptyList(),
    @ProtoPacked val score: IntArray = IntArray(2),
    val lines: List<Line>,
    /** The game's authoritative event stream and state snapshots (null when not recorded). */
    var replay: Replay? = null,
    /** The draft step by step: "b|team|character" or "p|team|character|player" (team = series team). */
    val draftOrder: List<String> = emptyList(),
    /** Shooters: every round's buys (see sim.ShooterEconomy.Bank.econ). */
    @ProtoPacked val econ: IntArray = IntArray(0),
    /** MOBAs: every neutral objective taken, code * 2 + team (see ui.ObjTally): a kind (drake element...), an objective, a soul. */
    @ProtoPacked val objs: IntArray = IntArray(0),
    /** Why draft steps happened when earlier games shaped them: "step|kind|n|character" (see sim.DraftNotes). */
    val draftNotes: List<String> = emptyList(),
    /** Substitutions and stand-ins for this game: "side|slot|out|in|reason" (see sim.Subs). */
    var subs: List<String> = emptyList(),
    /** MOBAs: the early-game numbers (see sim.Early): the firsts, and each line's gold, creep score and level at two marks. */
    @ProtoPacked val early: IntArray = IntArray(0),
    @ProtoPacked val duels:IntArray=IntArray(0),
    @ProtoPacked val grenade:IntArray=IntArray(0),
    /** Both sides' strategies in the games of your and followed teams (0: not written down; see mgmt.StageCheck). */
    var tactics: Int = 0,
)

/**
 * A recorded game, exactly as the engine played it: events (9 ints each: time, kind, team, a, b,
 * x, m, n, 0; see sim/Replay.kt for the codes) and state snapshots for every player in `pids`
 * order (MOBA: gold, CS, level, dead-until second; shooters: credits, loadout, 0, 0 per round).
 */
@Serializable
class Replay(
    val v: Int = 1,
    @ProtoPacked val ev: IntArray = IntArray(0),
    @ProtoPacked val pids: IntArray = IntArray(0),
    @ProtoPacked val snapT: IntArray = IntArray(0),
    @ProtoPacked val snap: IntArray = IntArray(0),
    /** Snapshot values per player (4 in v1). */
    val per: Int = 4,
    /** Position sample interval in seconds (0 = no positions, v1). */
    val step: Int = 0,
    /** Ints per position sample. */
    val posN: Int = 0,
    @ProtoPacked val pos: IntArray = IntArray(0),
    /** Game second of each position sample (shooters; empty when samples are every `step` seconds). */
    @ProtoPacked val posT: IntArray = IntArray(0),
)

@Serializable
class Line(val playerId: Int, val team: Int, val roleId: String, val charId: String = "", var rating: Double = 1.0, @ProtoPacked val s: DoubleArray, val items: MutableList<String> = ArrayList(),
    /** Runes / emblems / arcana / talents taken into the game (MOBAs; ids in titles.Runes). */
    val runes: MutableList<String> = ArrayList(),
    /** Spells taken into the game (ids in titles.Spells). */
    val spells: MutableList<String> = ArrayList())

/** A spell a patch added (fictional). */
@Serializable
class CustomSpell(val id: String, val titleId: String, val name: String, val cd: Double, val desc: String, val effect: String, val season: Int = 0)

/** A rune, emblem talent or arcana a patch added (fictional). */
@Serializable
class CustomRune(val id: String, val titleId: String, val name: String, val group: String, val slot: String, val desc: String, val stats: Map<String, Double>, val season: Int = 0)

/** A kind of neutral objective a patch added (e.g. a new elemental drake). */
@Serializable
class CustomNeutral(val id: String, val titleId: String, val objId: String, val name: String, val stats: Map<String, Double>, val duration: Int = 0,
    val stacking: Boolean = false, val soulAt: Int = 0, val soulName: String = "", val soul: Map<String, Double> = emptyMap(), val text: String = "", val season: Int = 0)

/** A MOBA item a patch added to a game (fictional, with generated art). */
@Serializable
class CustomItem(val id: String, val titleId: String, val name: String, val cost: Int, val type: String, val stats: Map<String, Double>, val season: Int = 0)


// ------------------------------------------------------------------------------- management (stage 2)

/** Staff member: head coach, assistant coach, analyst, scout, psychologist or performance coach. */
@Serializable
class Staff(
    val id: Int,
    var first: String,
    var last: String,
    var nat: String,
    var birth: Int,
    var role: String,
    /** Ability in the current role (0-100), from the attributes (see mgmt.Staffing.quality). */
    var quality: Double,
    var titleId: String,
    var teamId: Int = -1,
    var orgId: Int = -1,
    var salary: Double = 0.0,
    var contractEnd: Int = 0,
    var retired: Boolean = false,
    /** The name the scene knows (real coaches, former players); empty for others. */
    var handle: String = "",
    /** Positional coaches: the lineup role they coach. */
    var spec: String = "",
    /** Attributes 0-100 in mgmt.Staffing.ATTRS order. */
    @ProtoPacked var attrs: IntArray = IntArray(0),
    /** Reputation 0-100: titles, clubs, years in the job. */
    var rep: Double = 0.0,
    var real: Boolean = false,
    var realSrc: String = "",
    /** A former player (id in World.players), or -1. */
    var playerId: Int = -1,
    /** Clubs and roles, oldest first. */
    val spells: MutableList<StaffSpell> = ArrayList(),
    /** Real honours from before the save: "year|event|team|tier|prestige|won(1/0)|head coach(1/0)". */
    val past: MutableList<String> = ArrayList(),
    var joinedDay: Int = 0,
    /** 0-100: how much a bigger club or a bigger role tempts them; loyalty keeps them. */
    var ambition: Int = 50,
    var loyalty: Int = 50,
    var retiredSeason: Int = 0,
    /** Weights (percent) of what the person wants from a job, like a player's ambitions (Staffing.AMB_KEYS). */
    @ProtoPacked var ambitions: IntArray = EMPTY_INTS,
    /** The real name is not in the data: made by the game (see mgmt.RealNames). */
    var nameGen: Boolean = false,
    var mentorId: Int = -1,
    var coachingSchool: Int = -1,
    /** Ratings at the end of every season (packed, see mgmt.StaffYearly). */
    var yearly: ByteArray = ByteArray(0),
) {
    fun name() = handle.ifEmpty { "$first $last".trim() }
    fun fullName() = "$first $last".trim()
}

/** A stint at a club: team, role, from day to day (-1 while there), and how it ended. */
@Serializable
class StaffSpell(val teamId: Int, var role: String, val from: Int, var to: Int = -1, var why: String = "")

/** A club's approach for staff under contract elsewhere: compensation to the current club, the role offered. */
@Serializable
class StaffBid(val id: Int, val staffId: Int, val fromTeam: Int, val toTeam: Int, val fee: Double, val role: String, val day: Int, var status: String = "pending", val salary: Double = 0.0, val years: Int = 2)

/**
 * A move of a coach or a general manager (see mgmt.CoachMarket): from a club (-1: without one) to a club (-1: without one), in which [role], what kind of
 * move, the compensation paid and the last season of the contract signed.
 */
@Serializable
class StaffMove(val day: Int, val staffId: Int, val fromTeam: Int, val toTeam: Int, val role: String, val kind: String, val fee: Double = 0.0, val until: Int = 0)

@Serializable
class Sponsor(val name: String, val perMonth: Double, val untilSeason: Int, val bonus: Double = 0.0, val industry: String = "", val exclusive: Boolean = false)

/** A sponsorship offer to your organisation: accept, reject or negotiate (ask for more). */
@Serializable
class SponsorOffer(val id: Int, val orgId: Int, val name: String, var perMonth: Double, var seasons: Int, var bonus: Double, val expires: Int, var round: Int = 0, val industry: String = "", var note: String = "",
    var rivalOrg: Int = -1, var rivalPrice: Double = 0.0)

@Serializable
class LedgerLine(val day: Int, val kind: String, val amount: Double, val note: String = "")

@Serializable
class MonthFin(val month: Int, val income: Double, val expenses: Double, val balance: Double, val detail: Map<String, Double> = emptyMap())

@Serializable
class Message(val day: Int, val from: String, val subject: String, val body: String, var read: Boolean = false, val offerId: Int = -1)

/** A transfer or contract offer. kind: bid (club fee for a contracted player), contract (personal terms). */
@Serializable
class Offer(
    val id: Int,
    val day: Int,
    val playerId: Int,
    val fromTeam: Int,
    val toTeam: Int,
    val kind: String,
    var fee: Double,
    var salary: Double,
    var years: Int,
    var status: String = "pending", // pending, accepted, rejected, withdrawn, done
    val expiresDay: Int = 0,
    var packageId: Int = 0,
)

@Serializable
class Transfer(val day: Int, val season: Int, val playerId: Int, val fromTeam: Int, val toTeam: Int, val fee: Double, val kind: String)

/** The user's board: season objectives and confidence (0-100). */
@Serializable
class Board(var season: Int, var confidence: Double, val objectives: MutableList<BoardObjective>, val notes: MutableList<String> = ArrayList(), var contractEnd: Int = 0)

@Serializable
class BoardObjective(val text: String, val kind: String, val teamId: Int, val target: Int, var status: String = "pending")

@Serializable
class Award(val season: Int, val titleId: String, val name: String, val playerId: Int = -1, val teamId: Int = -1, val compId: Int = -1,
    /** A staff member's award (the Coach of the Split, see mgmt.SplitAwards), or -1. */
    val staffId: Int = -1)

/** A balance patch: minor (random), medium (before First Stand / MSI / Worlds) or major (after Worlds). */
@Serializable
class PatchRec(
    val titleId: String,
    val version: String,
    val day: Int,
    val kind: String,
    val notes: List<String>,
    val charDelta: Map<String, Double> = emptyMap(),
    val styleDelta: Map<String, Double> = emptyMap(),
    val objMods: Map<String, Double> = emptyMap(),
    /** Role metas in force after this patch (snapshot; blank in older saves). */
    val roleMetas: String = "",
    /** What was played on this patch, written when the next patch arrives: "charKey:games:wins:bans;..." (most played first). */
    var usage: String = "",
    /** Positions this patch opened to characters of other positions, or closed again: "character@role" to the shift of the fit (see titles.LaneFit). */
    val laneDelta: Map<String, Double> = emptyMap(),
    /** How far apart this patch leaves the characters (0: a patch from before 24 Dec 2026, drawn from the seed; see mgmt.PatchState.spread). */
    val spread: Double = 0.0,
    /** The games played on this patch, written with [usage], which only has the most played characters (0: not counted yet). */
    var games: Int = 0,
)

@Serializable
class Registration(@Serializable(with = IntListSerializer::class) val players: MutableList<Int> = IntList(), var amendments: Int = 0)

/** An unfinished live series: the games already played and the draft history (for Fearless). */
@Serializable
class LiveState(
    val fixtureId: Int,
    val games: MutableList<GameRecord> = ArrayList(),
    val maps: List<String> = emptyList(),
    val fearless: List<String> = emptyList(),
    val spectator: Boolean = false,
    /** Both sides' lineups for the next game (after substitutions), side 0 first; empty in older saves. */
    val lineups: List<Int> = emptyList(),
    /** Substitutions made for the next game, not yet played. */
    val subs: List<String> = emptyList(),
)

/**
 * A game's solo queue ladder top in one week of a season (week 1 = the season's first seven days; a 53rd week
 * appears only when the season has one): players, their rating, games, wins, the week's change, server and team then.
 */
@Serializable
class SoloWeek(
    val titleId: String, val season: Int, val week: Int, val day: Int,
    @ProtoPacked val ids: IntArray, @ProtoPacked val mmr: IntArray, @ProtoPacked val games: IntArray, @ProtoPacked val wins: IntArray,
    @ProtoPacked val delta: IntArray, @ProtoPacked val teams: IntArray, val servers: List<String>,
    /** Compact servers (newer snapshots): each name once, and an index per entry ([servers] is then empty). */
    val serverNames: List<String> = emptyList(),
    @ProtoPacked val serverIdx: IntArray = IntArray(0),
) {
    fun server(i: Int): String = servers.getOrNull(i) ?: serverNames.getOrNull(serverIdx.getOrElse(i) { -1 }) ?: ""
}

/**
 * One week of ranked games of one game: everybody who played, the best rating first (see mgmt.SoloMatches). Two numbers a player:
 * [who] their id and rating, [did] their games and wins that week, the season's games up to then and their server.
 */
@Serializable
class SoloLog(val titleId: String, val season: Int, val day: Int, val servers: List<String>, @ProtoPacked val who: IntArray, @ProtoPacked val did: IntArray) {
    val size: Int get() = who.size
    fun id(i: Int) = who[i] ushr 12
    fun mmr(i: Int) = who[i] and 0xfff
    fun games(i: Int) = did[i] and 0x7f
    fun wins(i: Int) = did[i] ushr 7 and 0x7f
    fun total(i: Int) = did[i] ushr 14 and 0xfff
    fun server(i: Int) = did[i] ushr 26 and 0x3f

    companion object {
        fun who(id: Int, mmr: Int) = id shl 12 or mmr.coerceIn(0, 0xfff)
        fun did(games: Int, wins: Int, total: Int, server: Int) = games.coerceAtMost(0x7f) or (wins.coerceAtMost(0x7f) shl 7) or (total.coerceAtMost(0xfff) shl 14) or (server.coerceAtMost(0x3f) shl 26)
    }
}

/** A fictional champion / hero / agent released by a patch (drawn with generated art). */
@Serializable
class CustomChar(val titleId: String, val id: String, val name: String, val cls: String, val classes: List<String>, val lanes: List<String>, val season: Int, val epithet: String = "", @ProtoPacked val kit: IntArray = IntArray(0), val skills: List<String> = emptyList(),
    /** Day of release (0 in older saves: only the season is known). */
    val day: Int = 0)

/** A fictional weapon released by a patch. */
@Serializable
class CustomWeapon(val titleId: String, val id: String, val name: String, val category: String, val cost: Int, val damage: Int, val fireRate: Int, val magazine: Int, val season: Int)

/** A user-created competition: a draft until published; published editions are normal competitions. */
@Serializable
class CustomComp(
    val id: Int,
    var name: String,
    var short: String,
    var titleId: String,
    var format: String = "groups-se",
    val teams: MutableList<Int> = ArrayList(),
    /** Extra entrant sources: "league:<id>" or "top:<compId>:<count>". */
    val sources: MutableList<String> = ArrayList(),
    var groups: Int = 2,
    var advance: Int = 2,
    var boGroup: Int = 1,
    var boPlayoff: Int = 3,
    var boFinal: Int = 5,
    var startMonth: Int = 9,
    var startDom: Int = 10,
    var daysBetween: Int = 1,
    var prize: Double = 250000.0,
    var entryFee: Double = 0.0,
    var lan: Boolean = true,
    var recurring: Boolean = true,
    var fearless: String = "none",
    var published: Boolean = false,
    var cancelled: Boolean = false,
    val editions: MutableList<Int> = ArrayList(),
    /** Coach comms in MOBA fights: -1 the game's rule, 0 not allowed, 1 allowed. */
    var coachComms: Int = -1,
    /** Tactical timeouts per team per map in shooters (-1: the game's default). */
    var timeouts: Int = -1,
)

/**
 * One entrant's place in a competition edition: the entry route (the competition's rule that gave it),
 * the source competition and placing, how it was earned, and what happened to it. Status: "in",
 * "declined", "withdrawn" (the place passed to [note]'s replacement) or "replacement".
 */
@Serializable
class QualEntry(val teamId: Int, val route: String, val src: Int = -1, val place: Int = -1, val how: String = "", val note: String = "", var status: String = "in", val day: Int = 0)

/** An invitation to a competition: issued from a ranking before the event, accepted or declined by the deadline. */
@Serializable
class Invite(val compId: Int, val teamId: Int, val route: String, val rank: Int, val day: Int, val deadline: Int, var status: String = "pending")

/**
 * A mentor (a player, or staff when [staffMentor]) teaching a mentee toward a goal. Progress comes only
 * from completed sessions: [sessions] held, [missed] when either was unavailable or the mentor was
 * overbooked; [gained] attribute points so far (capped); [relation] 0-100 grows with compatible
 * personalities and sessions, falls with clashes; [log] keeps the evidence.
 */
@Serializable
class Mentorship(val id: Int, val mentorId: Int, val staffMentor: Boolean, val menteeId: Int, val goal: String, val startDay: Int, var reviewDay: Int,
                 var sessions: Int = 0, var missed: Int = 0, var gained: Double = 0.0, var relation: Double = 50.0, var active: Boolean = true,
                 val log: MutableList<String> = ArrayList(), var endedDay: Int = 0)

/** A player's development plan: pathway stage, focus, playtime target per month and the next review. */
@Serializable
class DevPlan(val playerId: Int, var stage: String = "", var focus: String = "", var gamesTarget: Int = 0, var reviewDay: Int = 0, var note: String = "", var trialTeam: Int = -1, var trialUntil: Int = 0)

/**
 * A team's preparation for one fixture: emphasis ("balanced", "counter", "comfort", "map", "rest"),
 * composition identity (MOBA style) or map focus (shooters), who decided it, and — once the match
 * starts — the locked snapshot: [effect] is the share of the plan the staff could deliver that week.
 */
@Serializable
class PrepPlan(val fixtureId: Int, val teamId: Int, var emphasis: String = "balanced", var style: String = "", var map: String = "", var by: String = "user",
               var locked: Boolean = false, var lockedDay: Int = 0, var effect: Double = 1.0, var note: String = "",
               var starters: List<Int> = emptyList(), var board: dev.uem.em.mgmt.DraftBoard? = null,
               var change: dev.uem.em.mgmt.ChangeRule? = null,
               var calls: Map<String,String> = emptyMap())

/** A callout of a fictional shooter map: region (A..D, Mid, Attacker Side...), position 0..1000, kind (atk-spawn, def-spawn, site, area). */
@Serializable
class CustomMapNode(val name: String, val sup: String, val x: Int, val y: Int, val kind: String = "area", val site: String = "")

/**
 * A fictional shooter map (released by a major patch). Links are "from,to,type" (walk, door, breakable, drop,
 * teleport, vent; drops and teleporters are one-way). The walls are compiled from the layout (sim.MapForge).
 */
@Serializable
class CustomMap(
    val titleId: String,
    val id: String,
    val name: String,
    val theme: String,
    val season: Int,
    val version: String,
    val nodes: List<CustomMapNode>,
    val links: List<String>,
    val blurb: String = "",
    val features: List<String> = emptyList(),
    /** VALORANT: agents the layout favours / punishes (short ids), and the class a flex player fills. */
    val staples: List<String> = emptyList(),
    val weak: List<String> = emptyList(),
    val flex: String = "",
)

/** A change to a shooter's competitive map pool, announced with a patch and in force from [effective]. */
@Serializable
class MapPoolChange(val titleId: String, val season: Int, val day: Int, val version: String, val added: String, val removed: String, val effective: Int, var applied: Boolean = false)

/** A world's national teams by game and nation: teams are only ever added to a world, and a nation's team keeps its nation and game. */
class NationalTeams {
    private val at = HashMap<String, Team>()
    private var seen = 0

    @Synchronized fun of(teams: List<Team>, titleId: String, nat: String): Team? {
        while (seen < teams.size) { val t = teams[seen++]; if (t.nationalOf.isNotEmpty()) at.putIfAbsent(t.titleId + "|" + t.nationalOf, t) }
        return at["$titleId|$nat"]
    }
}
