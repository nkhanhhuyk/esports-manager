# Game mechanics (native app)

A map of the game's systems: what each does, where it lives, and where its detailed rules are written. Paths are
under `native-android/app/src/main/java/dev/uem/em/`. Formulas and constants: `DESIGN_DECISIONS.md` (shared
rules) and `native-android/docs/UPGRADE_REPORT.md` (each follow-up explains its changes with measurements).

## Career reports and planning (NF1–NF5, both editions)

* More → Region standings uses the same two-season international performance, current strength and prestige as format reviews. Regional entries include known Worlds bonuses. Global invitations and shared qualifiers remain unallocated. A potential exchange is conditional on a review.
* Prepare for Match compares MOBA firsts over the season. Lane figures use retained games at each title's two checkpoints. Winning a lane here means having more gold than the opposing player at that position. Equal gold is a tie.
* Player → Career counts appearances in this save across teams. News and Chirp announce each 100 games or wins, 1,000 kills, five seasons overall or at one organisation, first title and every fifth title. A season needs an appearance. Club seasons need not be consecutive. An eligible title needs a game on the winning team. Pre-save biographical honours stay separate.
* Player → Form plots retained games from weekly pages with the full season average. Select a result to open the match. The season average includes games whose boxes were discarded under the owner's retention setting.
* Market → Transfer planner compares one position at a time. The outgoing starter stays on payroll. Renewal and signing costs are estimates. Cash forecasts include expiring sponsorships and exclude speculative prize money. No offer, selection or transfer is committed.

## The world

* **Titles** (`titles/`): seven games with their positions (MOBAs: top, jungle, mid, bot carry, support under each
  game's names; shooters: duelist, initiator, controller, sentinel / entry, AWP, lurk, support, IGL), characters
  with classes, styles and kits, items, runes / emblems / arcana, spells, neutral objectives and maps.
* **Generation** (`gen/WorldGen.kt`): real leagues, clubs, players and coaches from `src/data/real/`, historical
  teams and former players as free agents, fictional leagues and players where there is no real data; or a fully
  generated world. Names by country (`data/NameBank.kt`); players and staff are men (`NameBank.FEMALE = 0`, older
  saves converted once by `mgmt/MaleOnly.kt`), so the VALORANT Game Changers circuit is not created.
* **Players** (`model/Model.kt` `Player`): 86 attributes, current and potential ability (CA / PA, dynamic, with
  yearly swings), positions (main and second), proficiencies by game, role, character and map, morale, form,
  fatigue, injuries, personality and ambitions, up to five nationalities (`nat`, `nat2`, `natMore`), contracts and a
  dated career, season statistics (packed when old).
* **Staff** (`mgmt/Staffing.kt`): roles (head coach, strategic coach, analyst, performance…), attributes,
  reputation, contracts, careers, real coaches; GOAT and Hall of Fame for coaches.
* **Organisations and clubs**: an organisation can field clubs in several games and regions; each club has its
  own country (`Team.country`, worked out by `mgmt/Naturalise.clubCountry`: an academy is based with its club).
  Academies / second teams (`mgmt/Academies.kt`) in academy leagues.

## The season

* Calendar (`comp/Competitions.kt`, `comp/Leagues.kt`): three splits per league, First Stand (hard Fearless in
  MOBAs), MSI (double elimination), Worlds by circuit points with play-ins; regional finals; EWC; Nations Cup /
  ENC with continental qualifiers; all-star events; rivalry cups; amateur and continental circuits; custom events.
* Formats change over the years through rule reviews (`comp/LivingWorld.kt`, Rule changes tab): sizes, play-ins,
  playoff formats, Bo lengths, salary caps, import limits, expansion, mergers.
* Qualification ledger (`comp/Ecosystem.kt`, `comp/Race.kt`): who qualifies for what and why.
* Season end (`game/Advance.kt` `rollover`): histories, promotions, awards, reviews, swings in ability, prestige,
  prize money, contracts ending, retirements, staff carousel, youth intake, roster filling, next season's plan.

## Matches

* **Drafts** (`sim/Draft.kt`): ban / pick phases per game (sequential pick-ban, Fearless variants), side and order
  choices. AI picks weigh each player's list of characters (patch strength, comfort, style, the patch's role
  metas), the patch's power picks, counters, synergy, composition, denying the opponent's comfort picks, and what
  earlier games of the series showed (`SeriesIntel`). Knobs: `Draft.META_PREF`, `META_PICK`, `ROLE_META`,
  `ROLE_PREF`, `DENY`, `META_BAN`; `RoleMeta.BOT_SWITCH`.
* **Patches** (`mgmt/Patches.kt`, `titles/RoleMeta.kt`): minor / medium / major with written notes; buffs and
  nerfs change characters' strength; the notes announce role metas (e.g. "mage APC meta", "support roam meta")
  that the drafts and tier lists follow; major patches change items, maps, Fearless rules and formats.
* **Engines**: positional MOBA engine on the real maps (`sim/MobaEngine.kt`: waves, structures, jungle,
  objectives, vision, abilities, death timers by level and time), shooter round engines (`sim/TacticalEngine.kt`,
  `ShooterRound.kt`: map graphs, line of sight, utility, economy), and the quick model (`sim/QuickSim.kt`) for
  lower-tier matches, calibrated to the full engines' box scores (`QuickTables`).
* **Ratings and MVPs** (`sim/Context.kt` `StatBook`): game ratings calibrated per position and engine so each
  position's average stays level; series and event MVPs spread about evenly over positions (~20 % each).
* **Item purchases** (`sim/MobaEngine.kt`). Mobile Legends and Honor of Kings heroes buy as soon as they can
  afford their next item, even in lane. Health and mana still trigger recalls. LoL and Wild Rift shop at base.
  Dota 2 keeps its courier. The live scoreboard and final build use the same order of purchases.
* Live matches: the owner's own draft / veto, a 2D view, coach calls and timeouts; replays kept only for matches
  watched live.

## Management

* **Contracts and market** (`mgmt/Market.kt`, `Contracts.kt`, `Deals.kt`): windows, free agents, bids then
  personal terms, release clauses, loans, trades, pre-contracts, renewals; AI clubs buy by positional need and fit;
  a player who moved must stay a season before moving again; contract records (`ContractRec`) give exact dates.
  Every move is listed in More → World → Transfers (Year / Split / League dropdowns, game tabs).
* **Import limits and naturalisation** (`mgmt/Imports.kt` in `Extras`/`Naturalise.kt`): leagues limit imports by
  rule; five seasons at clubs in a country earn its nationality (the count pauses when away and never restarts);
  heritage nationalities are rare; up to five nationalities; no cap-tying.
* **National teams** (`mgmt/Nations.kt`): squads named before each national event by recent form weighted by the
  level played at (tier, region strength), positions first; players with several nationalities choose a nation
  per event; coaches named with each squad.
* **Academies** (`mgmt/Academies.kt`): sign young players from the solo queue ladders, develop them faster,
  promote the ones better than the senior starters, list the ones good enough elsewhere.
* **Development** (`mgmt/Development.kt`, `Growth.kt`, `Mentoring.kt`): training, mentoring, development plans,
  monthly and weekly growth, peaks, yearly swings.
* **Economy** (`mgmt/Economy.kt`, `Business.kt`, `Commerce.kt`, `Supporters.kt`, `SalaryCap.kt`): sponsors,
  media, merchandise, streaming, venues and fan events, prize money, salaries, owners' reserves, fan segments and
  markets, salary caps and luxury tax.
* **Board and job** (`mgmt/Career.kt`): objectives, confidence, dismissal, job offers, career modes.
* **World life**: news, inbox, social media (`mgmt/Social*.kt`), solo queue ladders (`SoloQueue.kt`), scrims
  (`Scrims.kt`), rankings (`Rankings.kt`), ambitions and roster blow-ups (`Ambitions.kt`).
* **History** (`mgmt/HistoryBook.kt`, `Legacy.kt`, `PastRosters.kt`): champions, awards, records, past rosters,
  GOAT rankings and Hall of Fame for players and coaches (real careers before the save count too), with a Filter
  (`mgmt/LegacyFilter.kt`): League (only that league's own competitions: splits, playoffs, regional finals),
  Competition (every edition, its play-in included), Nation (born there or by family, not naturalised; whole
  careers), combinable; League + Competition = the competition while at a club of that league that season.

## Where the rules are explained in detail

| Topic | Where |
| --- | --- |
| Formulas, constants, balance (shared) | `DESIGN_DECISIONS.md`, `GAME_DESIGN.md` |
| Every change since the native rewrite, with measurements | `native-android/docs/UPGRADE_REPORT.md` |
| Competitions and long-run integrity | `native-android/docs/QA_RESULTS.md`, `QA_AUDIT.md`, `AUDIT_REGIONAL_EVOLUTION.md` |
| Data sources | `DATA_SOURCES.md`, `native-android/docs/DATA_PROVENANCE.md` |
| Phone performance | `native-android/docs/DEVICE_PROFILING.md` |
| Database editor and spreadsheets | `native-android/docs/DATABASE_EDITOR.md` |

## Championship merchandise

Each official world championship releases one collection of skins for players with appearances for the champion, including substitutes. Select the strongest known hero or agent at release, or a weapon from the strongest proficiency class in CS2. A missing hero uses a crest design. All clubs follow the same rules. The simulated launch sells a single bundle per buyer, without extra revenue for more substitutions. Modelled uptake is 8% of core, 1% of casual, 2.5% of local and 4% of international fans, multiplied by the existing merchandise factor and capped at 250,000 bundles. The club receives three currency units per bundle and gains international fans equal to 4% of sales scaled by remaining market room. These are initial game balance assumptions. Historical winners receive no retroactive payments.
