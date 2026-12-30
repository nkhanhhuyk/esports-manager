# Game mechanics (native app)

A map of the game's systems: what each does, where it lives, and where its detailed rules are written. Paths are
under `native-android/app/src/main/java/dev/uem/em/`. Formulas and constants: `DESIGN_DECISIONS.md` (shared
rules) and `native-android/docs/UPGRADE_REPORT.md` (each follow-up explains its changes with measurements).

## Career reports and planning (NF1–NF5, both editions)

* **More → Region standings** lists both top divisions and active independent professional leagues, including those formed when a country turns pro. Each earns its own points per team at the three internationals including play-ins, and at the International Wildcard Championship. Series wins earn 2, games won in a series loss earn half a point, advancing earns 1 and champion, runner-up and other semifinal finishes add 3, 2 and 1. Event weights are 1, 1.25 and 1.5, and 0.2 for the Wildcard Championship. Two complete seasons decide the next calendar. Previously recorded points stay with the league credited at the time.
* **The International Wildcard Championship** (`comp/Wildcard.kt`, since 30 Dec 2026) is the season's second international, in every game, for the leagues without a place at the world championship. It is played in the first half of October, from a few days after the world championship begins, before the promotions and the regional masters. Every such league sends its best club of the last split, the best leagues one or two more: 6 clubs of two leagues, 8 of up to eight, otherwise as many as there are leagues, rounded up to a multiple of four (at most 32). Up to 16 clubs play groups, more a Swiss stage; the best eight (four of a small event) play the knockout. Its results count 0.2 times in the coefficient, and the league of the club that wins has a place at the next world championship, as the winner of UEFA's Europa League has one in the Champions League; when the points gave it none, the place comes from the league that earned its last one with the least. A top league that loses its place plays here as well. In a League of Legends career of five seasons the winners came from LES, LCS, LJL, LFL and RL; LCS dropped out of the world championship after one poor season, won this event and was back a year later; three or four of the eight to ten leagues at each world championship from the second season on were leagues below the top division.
* **Allocating places** uses the two-year total plus 20–50% of the average coefficient (of as many of the best leagues as the game has top divisions): 20% for everybody, up to 20% for the league's relative strength (average Elo of its best four active senior squads), up to 10% for how well known these clubs' organisations are. In a career whose lower leagues never had an event of their own, the strongest league with zero points still competes at 95% of that average. These adjustments only affect seeding. Award the next place to the highest score divided by one plus places already won, subject to caps. A league can miss a whole event. The first calendar without results uses the original allocation. The forecast for evolving formats assumes the same event size and today’s results. Bonuses for the First Stand and MSI winners’ leagues are additional when the format provides them.
* **Event-specific routes** retain domestic split results and play-ins, CS2 invitations and open qualifiers, TI’s global invitations and regional qualifiers, and the top two from each open VCT territory event. Challengers can compete for the remaining VCT places on points, last completed split and Elo. Global invitations and shared routes have no guaranteed league in advance. Domestic promotion and format reform continue to use their own rules. The race to Worlds (`comp/Race.kt`) lists a league below the top division in the years it has a place of its own, and tells the clubs of a league without one what would still earn it one: a club of theirs winning one of the year’s internationals. Such a league's page shows its race to the Wildcard Championship: who is in line, who is out, when it starts.
* **Amateur club history** combines recorded line-ups, changed line-ups that played a round, finals, open cups and player appearances. Some old seasons kept only the champion’s five. Notable players links graduates to their first recorded senior pro team. Academy and national games do not qualify. A player can turn professional with the same club.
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
  reputation, contracts, careers, real coaches, moves between clubs (`mgmt/CoachMarket.kt`); GOAT and Hall of Fame for coaches.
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
* **The year** (`comp/Competitions.kt` `Season`, `comp/RegionalCalendar.kt`): a season is a calendar year. Its competitions end on
  22 November (`Season.endDay`): histories, awards, reviews, prize money, the board's verdict. Rosters, staff and contracts stay as they
  are until 31 December, the day contracts end. On 1 January (`Season.newYear`, `game/Advance.kt` `newYearSteps`) the year turns:
  contracts end, agreed moves happen, promotions, retirements, the staff carousel, swings in ability, youth intake, roster filling
  and the new season's plan. The first season of a career is frozen until 1 January 2028, as before.
* **Transfer windows**: 1 January to the day before the first match of split 1 in that region and game (7 to 14 January), and
  1 to 30 June. A player in the last year of a contract can agree terms with another club from 1 September, and after the season's end
  everybody without a club can; they join on 1 January (`mgmt/Deals.kt`, `Player.preTerms`). A club whose lineup is short can sign a free
  agent on any day. An agreement holds: nobody else can sign that player, only the players who are still there in the new season count
  against a hard cap or an import limit (`Deals.limits`), and a cap or limit the league decides afterwards does not undo it.

## Amateur scenes, circuits and open cups

* Every country (or group of small countries) has an amateur league in every game (`mgmt/Amateur.kt`): divisions of up to
  ten clubs, two up and two down, a best of three every Monday from February to June. The clubs are teams of the past first
  (`gen/PastTeams.kt`), then invented ones; their players are packed prospects that become full players when somebody signs or meets them.
  Champions and runners-up go to the continental finals in July, the best of those to the World Amateur Finals in August.
* Clubs also enter the national circuit (`mgmt/Circuits.kt`: Community Cups, the Amateur Championship, the promotion series). The
  amateur champion takes the place of the lowest independent club of the league below the top one.
* **Every amateur competition has pages like a professional one** for every year (`mgmt/AmateurBooks.kt`, `mgmt/Yearbooks.kt`,
  `ui/BookUi.kt`): table, results with box scores, statistics, best players, awards, champions. A season is stored as its scores and
  line-ups in packed columns (`model/Yearbook.kt`); the matches are played again on demand from those, always with the stored
  result. A country's league is a double round robin without playoffs (large countries: divisions of up to ten); continental and world
  finals have groups and a bracket. Years that ended before this was stored show what is known: the table, the champion and the final.
* A scene with enough fans, money, clubs and prestige turns professional; a failing professional league becomes amateur again
  (`Amateur.reform`).
* **Your own amateur club** (`mgmt/AmateurJobs.kt`): its division is played for real. Agreements last a season, are paid with an allowance
  and can be signed at any time; professional players who are far too good for the level refuse.
* **National open cups** (`mgmt/OpenCups.kt`), 1 to 21 December: one knockout cup per country with professional clubs. A third
  of the places belong to amateur clubs; the first round is a single map, the final a best of five. Prize money goes to clubs
  and scenes; an amateur club that beats a professional one gives its scene popularity. Every cup of every year opens as a full
  competition page (bracket, box scores, statistics, places, awards), rebuilt like an amateur season; its "About" tab has the
  upsets and the past winners.

## Matches

* **The coach's lineup** (`sim/Lineups.kt`): everybody at a main position first, then second positions, the best fit with the lineup among
  equals. It is chosen again before every match and at the end of a day on which the roster changed or somebody is fit again
  (`Extras.lineupParts`). A lineup you set yourself stays while everybody in it can play. Between two of a position who have both
  played at least five games for the team this season, how they played counts beside what they can do: rating above 1.00 times 60 plus
  25 times the share of games that were a series' MVP, weighed with games / (games + 12), from -10 to +20 points (`Lineups.merit`).
* **Call-ups** (`mgmt/Academies.kt`): somebody from the academy covers for a player who is out. When the regular is back, the club keeps
  the academy player if they are better, or if they played well (rating 1.05 and more) and are not further behind than three points
  plus their merit plus 6 for each event they were the MVP of. Everybody else goes back. Your own club decides within 14 days; without a
  decision somebody with at least 8 points of merit and awards stays, others go back.
* **Lineup synergy** (`sim/Composites.kt`): attributes are combined into phase skills (laning, teamfighting, objective control,
  late-game macro…; entry, utility, clutch… in shooters). A skill is covered when one player stands out in it against the
  lineup's level. Covered skills lift a team and gaps hold it back by up to 3 % in every match. `sim/LineupFit.kt` says what a
  signing would change; AI clubs look for it too.
* **Drafts** (`sim/Draft.kt`): ban / pick phases per game (sequential pick-ban, Fearless variants), side and order
  choices. AI picks weigh each player's list of characters (patch strength, comfort, style, the patch's role
  metas), the patch's power picks, counters, synergy, composition, denying the opponent's comfort picks, and what
  earlier games of the series showed (`SeriesIntel`). Knobs: `Draft.META_PREF`, `META_PICK`, `ROLE_META`,
  `ROLE_PREF`, `DENY`, `META_BAN`; `RoleMeta.BOT_SWITCH`.
  In a **blind pick** there are no bans and nothing to see, so both sides go by what the other has been playing: the champions a team
  has brought to most of its recent games are expected and worth less to it (`Draft.EXPECTED`), and answers to the opponents' usual ones
  are worth more. A team's favourite is in 50 to 80 % of its games (about 50 % in normal drafts; every game before 29 Dec 2026).
* **Patches** (`mgmt/Patches.kt`, `titles/RoleMeta.kt`): minor / medium / major with written notes; buffs and
  nerfs change characters' strength; the notes announce role metas (e.g. "mage APC meta", "support roam meta")
  that the drafts and tier lists follow; major patches change items, maps, Fearless rules and formats.
* **OP heroes** (`mgmt/Overpowered.kt`): the tier above S. A hero is overpowered when a patch leaves them far ahead of the rest of
  their position's list: none on about a third of the patches, usually one or two, on about one patch in twenty four or more, seldom in
  every position. Teams ban or pick them first. A bigger patch nerfs nine in ten of them (about 40 % of those a little), and about two in five
  new ones become the centre of the patch's role meta.
* **Engines**: positional MOBA engine on the real maps (`sim/MobaEngine.kt`: waves, structures, jungle,
  objectives, vision, abilities, death timers by level and time), shooter round engines (`sim/TacticalEngine.kt`,
  `ShooterRound.kt`: map graphs, line of sight, utility, economy), and the quick model (`sim/QuickSim.kt`) for
  lower-tier matches, calibrated to the full engines' box scores (`QuickTables`).
* **Fights, towers and the first minutes of a MOBA** (`sim/MobaEngine.kt` `Rules`, since 30 Dec 2026). A tower shoots whoever attacks one of its heroes, else
  the healthiest enemy in reach. Heroes keep out of a tower's reach without a wave (`keepClear`); healthy ones may stay to end a siege. A team's lead in gold
  counts in a fight beyond the items it bought (`leadWeight`: vision, ground, cooldowns). In lane `laneFlee` is the health at which a laner walks away, `laneKill` how
  much of a chance they take, `duoAllIn` the health lead at which a lane of two attacks. Finished items follow a clock of each game, the same in both models
  (`itemMinutes`: minutes of an average income an item costs, 2.2 in Mobile Legends to 4.2 in Dota 2). Between two clubs of a top league (240–300 games of each):

  | | minutes | kills | winners' deaths / losers' | first blood (median) | the stronger team wins |
  | --- | --- | --- | --- | --- | --- |
  | Mobile Legends | 14.6 | 23.1 | 0.53 | 1:28 | 68 % |
  | Honor of Kings | 16.8 | 20.8 | 0.60 | 1:32 | 70 % |
  | Wild Rift | 18.4 | 17.7 | 0.49 | 3:34 | 67 % |
  | League of Legends | 29.8 | 24.7 | 0.56 | 4:42 | 72 % |
  | Dota 2 | 38.6 | 47.1 | 0.57 | 1:16 | 65 % |

* **A side that is far behind plays like one** (since 30 Dec 2026; both models). Its laners wait near their own towers for the wave and it takes no fight away from
  them (`careful`), a lead counts for at most so much in a fight (`leadCap`), whoever has died three times is harder to catch (`safer`), and killing somebody who
  dies all the time pays little (`feedCut`). In the quick model nobody has more than twice their share of the kills to start with, and each death makes the next one
  less likely. How often lines get extreme is set by 211 professional League of Legends games of 2024 and 2025:

  | League of Legends | professional games | before | now, third season | now, first season | quick model now |
  | --- | --- | --- | --- | --- | --- |
  | kills in a game | 30.9 | 28.8 | 26.9 | 26.3 | 25.6 |
  | somebody died ten times or more | 1.9 % | 4.8 % | 1.6 % | 3.3 % | 1.0 % |
  | somebody died twelve times or more | 0.5 % | 0.9 % | 0.1 % | 0.0 % | 0.1 % |
  | somebody has fifteen kills or more | 1.4 % | – | 1.4 % | 1.1 % | 0.1 % |
  | twenty kills between the teams | 7.6 % | 14.5 % | 5.3 % | 6.0 % | 3.1 % |
  | winners' deaths / losers' | 0.52 | 0.52 | 0.51 | 0.54 | 0.49 |

  Dota 2 stays the bloodiest game: somebody dies ten times in 28 % of the matches of the third season (46 % before), and twelve times in 7 % (17 % before; the quick
  model 35 → 6 %).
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
  most days a club looks at its weakest position only; on one of the last three days of its window it goes through all
  its positions once and signs up to two players without a club who would start for it (`Market.lastLook`);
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
  After the frozen first season, AI clubs check again on the first of the month following development.
  Extra internal reviews require an eligible prospect at least 3 ability points ahead of the starter.
  A club's normal weekly review in its window still uses 2.5. Fictional top leagues rotate their
  academies' intake order each season from a seeded draw. With unchanged membership each gets a turn
  at the first slot in its league. They still compete for the same pool and must meet eligibility rules.
  A club that drops to the amateur leagues gives its academy up: contracts end, the staff leave. Yours stays until you close it (Squad
  page; between seasons, or on any day when it plays in no league), for half of what is left of its players' and staff's contracts.
* **Development** (`mgmt/Development.kt`, `Growth.kt`, `Mentoring.kt`): training, mentoring, development plans,
  monthly and weekly growth, peaks, yearly swings.
* **Economy** (`mgmt/Economy.kt`, `Business.kt`, `Commerce.kt`, `Supporters.kt`, `SalaryCap.kt`): sponsors,
  media, merchandise, streaming, venues and fan events, prize money, salaries, owners' reserves, fan segments and
  markets, salary caps and luxury tax.
* **Board and job** (`mgmt/Career.kt`): objectives, confidence, dismissal, job offers, career modes.
* **World life**: news, inbox, social media (`mgmt/Social*.kt`), solo queue ladders (`SoloQueue.kt`), scrims
  (`Scrims.kt`), rankings (`Rankings.kt`), ambitions and roster blow-ups (`Ambitions.kt`).
* **Scrims** (`mgmt/Scrims.kt`, Mondays): blocks of three games against clubs whose line-ups are about as strong (not: about the same Elo); a partner of the last weeks is
  taken again only when nobody else is near, and not the next opponent (about 30 different partners in 72 blocks). A club plays
  its own strategy in about 45 % of the games and tests the others: first those it has not tried on the patch, then those that did well. A
  test that keeps winning becomes the team's strategy.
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

## Career centre and club decisions (18 Dec, both editions)

Open **More → World → Career centre**. Choose the game, report, year and club. A report reads career data in the background while simulation is idle. Older seasons reflect what the save kept. A blank rate or a missing appearance does not establish that nothing happened.

### Transfers and development

- Market → Live bids shows confirmed live offers, possible internal cover and moves completed today. Racing bidders share a decision date within two or three days or at window close. Raise adds 10% or 1,000, whichever is higher. Among eligible bids within 7% of the best fee, player fit decides, then fee. Meeting a release clause takes precedence. An accepted user bid allows five more days for personal terms. Sales that leave an opening flag recruitment or academy cover. The existing recruitment logic chooses actual replacements.
- On incoming offers a seller can exchange 10% of the fee for 15% of the next sale, a buyback at 150% through season +2 or 20% on the first title. The resulting cash fee is the base. An optional loan price lets an AI host buy a starter when the loan ends, subject to eligibility, interest and valuation. No retroactive rights.
- Academy classes rank first recorded intakes at each academy by graduates with senior games. New signings carry their intake potential. The year-end snapshot is a separate measurement. National games count appearances. Transfer grades compare player ratings with the average for their current primary role, plus games, trophies and present value versus fee. Grades remain provisional below five games. Season totals span arrival and the next season. Player → Career → Transfer reviews uses exact 6/12/24-month windows through departure, retained games, signing fees and wages estimated from recorded contract dates. The wage estimate excludes performance payments.
- Succession shows expiry, projected age, up to two internal options and a shortlist candidate with import room. Career turns require ten games per season and a rating change of 0.03. Comeback Player of the Year requires a dip and gain of at least 0.04 and the normal annual eligibility check.

### Competitions and history

- Qualification simulates 240 remaining round robins per active table with a cut using Elo and the game's standings comparator. Win and Lose force a sweep in the next series. Only strict win bounds certify clinches and eliminations. A selected club also gets existing international and promotion route details. Predictions give relative Elo shares of the field. These are estimates and do not play future brackets.
- Coefficients show annual weighted placements at First Stand, MSI and Worlds. Historical prestige is unavailable. Rank history uses season-end Elo, plus current live Elo. Upsets require a newly recorded pre-series winner chance below 40%. Rivalries group international series by pair of teams and by current region.
- Big games uses retained ratings for regular, knockout, elimination and final games. Finals measures club conversion and consecutive appearances. Roster eras groups exact starting sets across games. Missing records interrupt unchanged runs. Three title-closing lineups or two Worlds earn dynasty labels. Championship sets use recorded appearances for winners. Golden Road counts all completed domestic league events entered and all official majors in a Worlds-winning season.
- Yearbooks, past rosters, former teammates and the player documentary use recorded career events. Dream teams select the highest career legacy in each primary role after 30 appearances, using current affiliations. Second careers links former players to staff. Manager legacy starts with appointments observed by this version. Season close can flag a player within ten games of the saved career record.

### Club projects

Choose Club projects for bootcamps, ownership and head coach strengths. Different job permissions apply. A foreign pro host costs 18,000. An amateur, country or collegiate host costs 6,000 and receives 3,000. Both teams get an extra practice block in each of two weekly scrim plans when ready. Travellers gain six fatigue. In the first scrim week of each month, each title can pair a development team with one foreign AI club holding at least 50 camp fees. This never books a user team.

Outside capital brings 400,000 for 12% of future positive monthly operating profits. Cross-title ownership groups preserve both teams, accounts and histories. A takeover returns 20% of positive monthly profit. A merger invests half the takeover price in the partner and returns 10%. Sponsorship offers can go to a rival. A head coach's strongest attribute determines their specialty.

### Game analysis

| Game | Recorded observations |
| --- | --- |
| League | Side and pick-order outcomes, champion performance, early lane swaps from paired top and carry positions |
| MLBB | Enemy camps among clears on new replays, wins after Lord takes, roaming and jungle pairs |
| HoK | Lane changes and presence during minutes 1–8, structures within 60 seconds of objectives |
| Wild Rift | Five-minute lead outcomes and comebacks, objective replies within 45 seconds |
| Dota 2 | Hero pool, Roshan control, buyback survival and greatest winning deficit in earned gold as a proxy for net worth |
| Valorant | Agent combinations, attack, defence, pistols, conversion, map and clutch records |
| CS2 | In-game rating, ADR, KAST, openings, five-second trades in timed replays, clutch and map records |

Replays are required for detailed timing and movement. Stats do not create additional stored copies of match histories.

## Player and squad decisions

- **Transfer talk (NF33)**. In More → Social media, open Agora or Chirp and choose Rumours. Fan speculation pairs available listed players with an open position. Press reports use actual live offers, with agreed fees marked as stronger leads. The feed is limited to eight players, follows game and club filters and reads in the background. Reports disappear when resolved. The first season stays frozen. Market → Live bids shows actual bids.
- **Preferences (NF35)**. A scouted player's Ambitions shows their top career priority. Their favourite club comes from the club season with the most appearances. Preferred region follows that club when loyalty outweighs staying home. A familiar teammate comes from their last shared roster there. These nudge the loyalty, home and development components of fit. There is nothing new to manage.
- **Change position (NF38)**. In the player's Overview under Development & mentoring, choose a role and start training. Four weekly sessions raise role familiarity by up to six points each, with a training cap of 75. Unavailability pauses training. Cancel to keep the current position. Completed moves are dated under Career. The previous primary role becomes secondary. Manual lineups stay as chosen. AI senior clubs can train a spare in an established second position to cover a gap after season close.
- **Veterans (NF39)**. Some players aged 30+ accept a rotation role. At rollover, unsigned players aged 33+ consider leaving based on age, fatigue and appearances. They may retire, join staff, switch to independent streaming or take one season off and return as free agents. Streaming is a career outcome shown in profiles and news, with no new management screen or creator contract. Existing retired players do not return on load.
- **Leaders (NF40)**. Squad → Lineup defaults both jobs to Auto. The captain uses leadership and composure to reduce morale loss after losing weeks. Shotcalling and communication affect team phases by at most 0.5%. A player can do both jobs. Change a choice or restore Auto at any time when managing lineups. A substitute covers an absent leader automatically.

### Choose simulation stops beside Continue

Sim until… lets a manager select bids, contract warnings, starter injuries, matches and window dates. Spectators can choose window dates and followed matches when enabled. The first selected event pauses a normal run with a reason. Limit 366 days. Existing dates and long runs remain available.

### Publish weekly recaps and transfer deadline coverage

News and social media share Monday recaps of managed and followed clubs. Spectators without favourites see a weekly leader per game with results. Agora and Chirp include a Deadline day filter for live bids in the last two days and completed deadline moves. Reads use the weekly worker and the background feed.

### Open championship memories from trophy cabinets

Completed competitions show the champion, final score, deciding lineup, participants and MVPs. Read retained box scores off the main thread. When missing, identify tournament participants separately and keep the result. Old saves and standings-only events work without an inferred lineup.

### Show earned reputation and tell player stories on social media

Player Overview explains Rising Star, Veteran, Club Legend and Big Game Player from recorded achievements. Agora and Chirp report reunions and actual returns using club records. End-of-career tributes count simulated games, wins, titles and MVPs and exclude season breaks.

### Compare league expectations with actual results in news and social feeds

League and challenger fields are ranked by Elo before their opening matches. The original articles keep that order. Reviews compare final places, highlighting surprise climbs. No retrospective predictions.

### Reading the new stories

Use the three dots beside Continue → Sim until… and tick at least one stop. Bids and injuries watch for changes during that run. A starter with a contract expiring in 30 days or less, a match tomorrow or a deadline today can stop the run immediately. Deselect an event to continue past it. Window stops respect the first-season freeze. The other date, duration and manual stop controls are unchanged.

Social media → Agora or Chirp → News includes weekly results, reunions, career tributes and league forecasts. Deadline day has its own filter. Confirmed deadline moves stay in the ten-day feed. Recaps count the last seven days including Monday. The first confirmed field of each league edition sets the predicted order. Opening Elo ties keep entry order. No later ratings are used to reconstruct missing forecasts.

Player Overview uses save-local achievements. Rising Star requires an active player aged 21 or below, ten games and two series MVPs. Veteran requires 300 games or six seasons played. Club Legend requires appearances in five seasons at one organisation. Big Game Player requires two finals MVPs outside play-ins. These labels have no rating or salary effects.

### NF61 Track national audiences alongside global popularity

Region standings shows the worldwide and national audience against the starting level. Hosted events and finishes affect the annual local change. Combined interest (65–155%) scales media income, youth intake quality and the likelihood of AI academy investment.

### NF62–64 Add competing bids, cash crises and division sales

Club projects offers one optional bid at season close. Successful AI owners price new franchise places and distressed divisions using results, cash and national demand. Two losing seasons below 1380 Elo can prompt a multi-game exit. Repeated deficits can cost a sponsor, list a reserve and force an AI sale. A failed standalone AI operator can close after eight shortfalls. Its division continues under an independent operator. User ownership stays voluntary.

### NF65 Link international hosting to crowds and travel

The existing city bid system uses national audience trends. Attendance is fixed at opening from venue size, prestige, local interest and appeal. Home support adds up to three morale points. Travelling adds one or three fatigue once per event.

### NF66 Stagger transfer openings and regional competition starts

Transfer windows open everywhere on 1 January and 1 June; the first closes the day before the region's first league match, the second on 30 June (until 24 Dec 2026 three groups opened on 23–25 November and 25–27 May). A bid needs both clubs' windows open. Regional standings list dates. Domestic starts and qualifiers vary within existing formats. Original passed all seven NF61–65 and save regression tests.

### NF67 Track evolving club rivalries in match preparation and history

Finals, upsets, local series and moves between rivals add tension. The career report weighs the selected year and three previous seasons. No new saved fields.

### NF68 Pass coaching philosophies down championship benches

At season close, younger assistants and analysts present for a title inherit the head coach’s school and two skill points once. Staff pages link mentors and their students. Original NF61–67 regression run passed 11/11.

### NF69 Let eligible free agents move between related esports

Each winter two to six unsigned 18–26 year olds start again in another game of the same genre (`mgmt/GameChanges.kt`), at most two in one game. Who it is comes from the career's own random numbers among everybody no club of their own game is about to sign: below what the weakest quarter of its league starters can do, or without a match for a season or more; nobody with an award or a name in the game unless they have not played for three seasons. The longer without a match, the more likely. Games close to each other (League of Legends and Wild Rift, Mobile Legends and Honor of Kings, VALORANT and Counter-Strike 2) and games with clubs in the player's region draw more of them. Old skills and match history are kept, proficiency in the new game grows through the regular match system, and career pages and news show the move with its reason.

Whoever is still clearly better at the old game goes back to it: without a club at the next turn of the year, and from a club of the new game when they would be far better there (never from yours). Until 30 December 2026 each game took the single best free agent of the others on the day contracts ended, before a club could sign anybody, so stars like Peyz or Chovy changed games in one career after the other; the way back brings them home in careers that go on.

### Ranked matches behind the solo queue ladder (30 Dec 2026)

A career has about 25,000 players on its ladders, who queue 15 to 20 times a week. Keeping every game would fill the phone, so one small record a week is
kept (`World.soloLogs`: how often everybody played and won, the last three weeks, about 200 KB together), and the games are told from it when somebody looks
(`mgmt/SoloMatches.kt`). Every draw comes from the career's seed, the week and the player: a game looks the same whoever's list it is opened from, today and
after a restart.

* **Who meets:** the known players of one server who queued at the same time, with similar ratings (450 points at the top of the ladder, 260 below 2,750) and
  positions that fit together. The other seats are players nobody has heard of. In a career of 2029 about four of the ten are known, five to nine at the top.
* **What they play:** solo queue is not the stage, so the tier lists count for less. Habits come in blocks of eight games: main picks (three blocks in ten
  for a professional, four in ten for everybody else), what is strong on this patch, a pick to practise for the stage, training mechanics, another position
  (about one game in seven, with that position's heroes), a hero the patch has just changed, one that gives them trouble, to learn to play against it,
  something new, or just for fun. Single games are a pick at random, whatever its tier, or a position nobody wanted. Some people try far more than others
  (`Habits.curious`, 0.3 to 1.8 times as often). A quarter of the experiments are the own hero in another position. In a career of 2029 a professional plays
  84 to 103 heroes in the 810 to 890 games of a season (35 agents in VALORANT) and spends 40 to 46 % of them on the five favourites (52 % in VALORANT);
  amateurs 46 to 54 %. Heroes somebody keeps trying become part of the pool over the weeks (`mgmt/SoloQueue.kt`).
* **The box score** is the quick match model's with the known winner, so K/D/A, gold and builds follow the game's rules. The season's record on the ladder page
  is the sum of the weekly records.
* A career from before this build has no records: the weeks so far are estimated from the season's totals the first time, and counted from then on.
* Whoever changes games starts at zero in the new one.

### One organisation behind every club of a brand (30 Dec 2026)

`gen/Brands.kt`. The data name each club's organisation as the club is called, so a brand with clubs in two countries or two games was several organisations.

* A list says which names belong together: branches in other countries (Impunity KH and SG), sister squads (CJ Entus Blaze and Frost), sponsors in the name (Papara
  SuperMassive), abbreviations (BIG, Berlin International Gaming). Namesakes that have nothing to do with each other and clubs that changed their brand are not on it.
* `Brands.join` runs at the end of a new world and when a career is opened, and does nothing when it was done and no organisation came since (`World.brands`). The
  organisation with the most clubs in a league carries on under the brand's name. It takes over clubs, staff, supporters, money, sponsors (one of each industry),
  creators, fan events and honours, and the better of the two facilities, reputations and venues.
* The other record stays with the books it kept until that day and says where it went (`Org.joined`); links and search lead to the one that carries on
  (`Brands.now`).
* Not joined: made-up worlds, organisations that belong to somebody (`Org.ownerOrg`), and yours while you run it.
* One organisation can therefore have two clubs in one league (RSG in Singapore and Malaysia, LGD Gaming and PSG.LGD). They are separate teams in everything.

### The market for coaches (30 Dec 2026)

`mgmt/CoachMarket.kt`; every move is a `StaffMove` in `World.staffMoves` (day, person, from, to, role, kind, fee, end of the contract). Older careers get the record from the
clubs on everybody's own page, without fees, the first time they are opened.

* **How secure a job is** (Transfers → Under pressure, the coach's page): 34 to start with, a little more or less by club; plus 62 times the places the team stands below what its
  line-up promises, as a share of the table (34 times for places above it), over the last 60 days; plus 125 times what the share of matches won lacks to 42 %; less when most games are
  won, and 18 less for each title of the last eleven months (two count). At most 46 in the first 150 days of a job. Below 25 very safe, below 42 safe, below 56 watched closely, below 72
  under pressure, then on the brink. From 58 on a club may sack the coach at the end of a month, more likely the higher it is; a second team waits longer.
* **Who comes:** the club's own assistant, somebody without a club, or somebody else's coach. A coach under contract is bought out: the salary of the time left plus half a year, less a
  fifth, more for a known name. A club spends at most 30 % of its balance on it, takes head coaches only from clubs with a lower reputation, and nobody who has been in the job for less
  than eight months. The club or the coach says no in six of ten cases, for assistants in about one of three.
* **How often:** four of ten clubs that want somebody better look at coaches under contract; of those who lost theirs one in eight while the transfer window is open, one in 33
  otherwise. In a new career of League of Legends and VALORANT over three seasons 29, 44 and 51 % of the 105 clubs of top leagues had another head coach than a year before, and 10, 13
  and 15 of them were bought out in a year, against some 140 transfers of players with a fee.
* **Contracts:** from May to November a club extends the contract of a coach it is happy with (pressure below 50). At New Year contracts that ran out are renewed or not, by the season's
  results; a coach far below expectations goes although the contract runs on; one top club in seven looks for somebody better.
* **Yours:** nobody sacks, buys or replaces your people without you. Clubs make offers for your coaches (more often in the windows); an offer stands for three weeks. You extend
  contracts and buy coaches on their page or in the staff market; what you leave to the staff they do.
* In the first season, which is played as it is in real life, nobody is bought.

### No club wins for ever (30 Dec 2026)

`mgmt/LeagueBalance.kt`; the leagues' usual balance is in Ambitions, the market and the draft of the academies.

* **Up:** a club of a higher league can always ask for a player of a lower one. Before, a club was only allowed to when its rating was not much lower, and a club that
  beats the same six opponents every week has the rating of a world champion.
* **Outgrown:** from five points of ability above the average starter of their league a player of a second or third league begins to want more, from ten points fully:
  their club's appeal falls by up to 45 % and the chance that they renew by up to 35 %.
* **Chased:** the rivals of a club that won the league's last three titles look for better players 1.6 times as often.
* **Mood:** a win lifts a team by 0.4 plus 1.2 times the chance that it would have lost; a defeat works the same way round. Winning every week against much weaker
  teams no longer keeps a side at its best mood all year.

### Every match told in writing (30 Dec 2026)

`sim/MatchStory.kt` writes it, `ui/CommentaryUi.kt` shows it: the match page's tab "Commentary", and while a match is watched live a tab below the map.

* **A match you watched** is told from its recording: every kill, tower, objective and fight at its second, every round of a shooter.
* **Every other match** is told from its box score and the few moments kept with it (first blood, first tower, first objective, gold at two marks). The minutes in
  between are drawn from the game's own seed, so a match reads the same every time, on every phone, and in careers from older versions.
* **The numbers add up.** Who has how many kills, deaths and assists at the end is the box score's; about 900 to 1,100 finished games of each title were told in a
  test and counted again: none was off.
* A covered result stays covered (`mgmt/Spoilers.kt`).

### When a simulation is done (30 Dec 2026)

`SimNotice.kt`, `game/SimReport.kt`. A run that took eight seconds or longer, or that ended while another app was in front, ends with a notification that drops down from
the top: how far it got and why it stopped, how long it took, your clubs' results, titles, world champions and new messages. A tap opens the game. It goes away by
itself after a minute while the game is open. Covered results are not in it. A run you stop by hand says nothing. Settings → Playing turns it off, and leads to
Android's own page when notifications are blocked there.

### A club of your own (30 Dec 2026)

`mgmt/OwnClub.kt`. A plan (game, country, town, name, crest, purse, five friends) is checked while it is made: no name a club or a player has already, ages the game allows, one rough
diamond and one old hand at most.

* **Level.** The five are worth the middle of the league's last division minus one, or up to two less where the clubs of the region's own cups are hardly better than that (six points behind
  their average). Whoever is known for something is clearly above the rest of themselves there and below it elsewhere, whatever their position asks for, and neither better nor worse as a player.
  Friends are not prodigies: their ceiling is 6 to 13 points above today's level, the rough diamond's 26 to 36.
* **Money.** $4,000, $16,000 or $90,000, times what money is worth in the country. The five have an agreement with an allowance; members, a sponsor and prize money pay the rest.
* **The league.** Founded before the season, the club enters the last division at once. Afterwards it waits for the next season and plays the cups, trials and scrims until then.
* **The way up** is the same as for every amateur club: the region's community cups give the draw for the Amateur Championship in November, and its winner joins the second league. Left to the
  game, clubs founded in Korea, Vietnam, Germany and the United States usually took one or two years, and one was still an amateur after two; what the manager does decides it.
* **Who fills a gap at short notice.** When one of the five leaves in the middle of a year, the club finds somebody of its own level: at most 4 points above its best five for an amateur
  club, 6 for a professional one (`Circuits.HELP`, `Market.REACH`). Before, it could be a former professional far above the league, and new clubs went up on them.
* **No board** (`Roles.hasBoard`), so no objectives and no dismissal, also when the money runs out.

### Organisations start teams in other games (30 Dec 2026)

`mgmt/Expansion.kt`, on 1 January, after bankrupt divisions were sold and before rosters are filled. Never in the first season, in which nobody moves.

* **Who can:** an organisation that is nobody's daughter, not in distress, with $400K and at least $200K beyond six months of its costs, and no new team in the
  last two years. **Who does** is drawn: fame (to the third power), money to spare, how popular the game is at home, a title last season, the club's strategy, and
  a team it once had in the game (1.8 times as likely). 9 to 16 a winter in a career with all seven games, at most three into one game and one place a league.
* **Take over a club** of its own or a neighbouring region: a made-up club, or a real one that runs out of money or lost two series for each it won in two
  seasons. It must have nothing but this team and be less known than the buyer. Players, contracts, staff and second team stay. A made-up club closes and keeps
  its page; a real one plays on in the amateur leagues.
* **A new place** in a second league with fewer than eight clubs. The league stays that size (`Circuits.rebalance`). The first five are free agents whose wages
  together fit what the league's clubs usually pay (`Market.firstSquad`).
* **From the bottom:** five unsigned players in the amateur league of the country; the Amateur Championship is the way up. After two seasons down there half of
  those organisations buy a club's place instead, if they can.
* The price is about two and a half years of what the place earns, more for a strong side and for titles; the first league costs most. A club never spends more
  than its strategy allows and keeps half a year of the new wages.
* A team that existed before (the past teams of the database, and divisions that were closed) wakes up with its old record instead of starting empty.
* **Yours:** arranged on the organisation's page or in Career centre → Club projects, for one game at a time, by a role that decides on new divisions. The money
  is taken on 1 January. If the place has gone by then, a message says so and nothing is paid.

### Organisations give teams up (30 Dec 2026)

`mgmt/Exits.kt`: looked at on 22 November, carried out on 1 January. The organisation keeps its other teams.

* **Who can:** an organisation with at least two teams, one of them another professional one. Never the team it is known for (titles, with those real teams won before the career, years, strength and
  league), never a team that is younger than two years unless the money has run out, never an organisation that belongs to another one, and never yours.
* **Why.** What speaks against a team adds up, and what speaks for it is taken off: a title this season (1.2) or last (0.5), a place among the first three (0.3), years in the game and real titles
  (0.4 each at most). At 0.7 it can go. The reasons:
  money (months in the red, or fewer than three months of costs left while spending more than it earns) · an investor leaves (4 % a year; a quarter of the balance goes too) · the team costs over
  5 % more than it brings in · fewer than 42 % of its league series won in two seasons, or five seasons without a title · relegated and not straight back up · two years in the amateur leagues ·
  fewest or second fewest supporters of a league of eight or more, or the country follows the game less than it did · the game has lost viewers · another team of the organisation won a title and gets
  the money · another game is a quarter more popular at home and they can afford it · five or more games · the main sponsor stops (5 %) · two or more starters have signed elsewhere · new plans of
  the owners (4 %) · a second-country team that loses · a merged league that costs more.
* **How many:** 5 to 11 a winter with all seven games, at most three from one game, one from a league and one an organisation. The draw follows the sum of the reasons; a reason that has been heard
  this winter counts less the next time.
* **Until New Year** the team can be bought by any organisation that could start one there, at 60 % of the usual price, also a real club and also by you. Its players may agree with other clubs and
  leave although their contracts run on. Nobody agrees to join it.
* **On 1 January,** in this order: a buyer (looked for with 75 % for a top league, 45 % below) takes over the place, the players, the staff and the second team; otherwise in four cases of ten a club
  of the past does and the squad stays together under its name; otherwise the team closes. Then players and staff are free, the organisation pays 15 % of a year's wages, and a top league gives
  the place to the best club below it. The organisation loses a part of its supporters, the buyer wins some.
* **An organisation that wanted another game** starts there twelve times as likely the same winter, and none goes back at once to the game it has left.
* **Yours:** "Give a team up" on your organisation's page, by a role that decides on new divisions, any day of the year for the next 1 January, and you can take it back until then.

### Several teams of one organisation in one game (30 Dec 2026)

`mgmt/Abroad.kt`. An organisation can have more teams in a game it already plays, each at home in another country: ONIC in Indonesia and ONIC PH.

* **Who may:** it won a top league or an international event of the game in the last two seasons, or its team is among the best tenth of the game's professional clubs (Elo), or it is among the
  tenth of all professional organisations with the most supporters. In a new career that is about one LoL organisation in eight.
* **How:** the same three ways as for a new game (take over a club, a new place, from the bottom), and the same rules about money. At most four teams a game, one a country, and never two
  in leagues that promote and relegate into each other.
* **The name** is the organisation's with the country's letters ("ONIC PH", "Team Liquid UK"). The organisation stays at home where it was. A brand that is spread over several countries in the
  data has its real home (`gen/Brands.kt`: ONIC in Indonesia).
* **Who does:** one to four a winter over all games, drawn like the organisations that go into a new game; bigger and more popular countries of the game are likelier.
* **Players move between the teams** without a fee while the window of the team they join is open: yours from the player's page ("Move to …"). The other organisations look at their teams on
  4 January and 4 June: somebody who sits on the bench of one and would clearly play for the other goes there, and the team in the stronger league takes a star of the other for its own
  weaker starter. The import limit counts as for any other move, and the contract stays the same.
* With two first teams in a game you say on a free agent's page which of them makes the offer.

### A cup of your own (30 Dec 2026)

`mgmt/OwnCups.kt`; one cup for each game in which your organisation has a first team, once a year. The edition is a competition like the ones of the Event studio (`Competition.customId` from 1,000,000
on), so it counts for nothing but itself: no points, no coefficient, no place anywhere.

* **When.** Four weekends on which most clubs are free: 5 and 6 January (4 to 6 with eight clubs), the Sunday on or before 21 March, 18 July and 20 November. The first club is asked at least 14 days before; the field closes five days
  before the start (1 January for the one in January, when the new line-ups are there).
* **What a club asks for.** Its size is 60 % the organisation's reputation and 40 % this team's strength. The price rises steeply with it, from about $1K for a small club to more than $50K for the biggest,
  and falls with what your cup draws: 45 % of your reputation, 35 % of the cup's renown and up to 20 points for the prize money. The journey comes on top ($1.5K in the country, $17K from another continent).
* **Whether it comes.** Likely when the cup draws as much as the club is big; better for neighbours and clubs that have been there, worse from another continent. Half of the price costs 30 points of a hundred,
  half as much again brings 16. A club that plays elsewhere on these days (or the day before or after) cannot come, and universities' teams are not asked.
* **On the closing day** the staff look for clubs for the open places (whoever would come with at least 35 %). With fewer than eight but at least four, a cup of eight becomes one of four; with fewer than four,
  or without the money for it, it is not held and nobody is paid.
* **Money.** Start money, hall and prize money are paid on the closing day. Tickets, food and shirts and the broadcast come in each evening. How many people come depends on your supporters, the guests' (many
  more from the same country), the round, the ticket (a price about 10 % higher costs 12 % of the visitors), the cup's renown and how popular the game is in the country; the hall sets the limit.
* **Sponsors.** Three offers when the first club is asked: a sum, a smaller one that doubles when 80 % of the seats are sold, and a bigger one for the company's name in front.
* **Afterwards.** The renown moves 40 % of the way to what the edition was worth: the clubs' size, the visitors, the prize money, and how often it has been held. A third of the visitors become supporters, and a
  cup that is better known than its club lifts the club's reputation. A cup held every year by the staff goes on when you leave the organisation.

### This season's shirt (30 Dec 2026)

`mgmt/Shirts.kt`, one a season for the organisation you run (`World.shirts`). What other clubs wear is worked out from the career's seed and never stored: mostly their own colours, one club in six something quite
different for a year.

* **What supporters give it,** of 100: your colours 25 (the club's main colour counts most), name and number 20 (contrast, in a loud pattern with both colours), colours together 15, something new
  15 (against last year's), in fashion 25 (two patterns, a collar, sleeves and a tone each year, the same for every club). A usual shirt gets 76.
* **How many are sold.** A usual shirt at a fair price sells what four tenths of the club's merchandise bring in. The rating counts with a power of 1.3; a price a tenth above the fair one costs
  15 % of the sales; the simple cloth is for everybody, the players' own for loyal supporters; a company across the chest costs a tenth of the sales, on the sleeve one in a hundred. The first
  weeks sell most. Each week also depends on the results of the last four weeks, titles of the last two months (45 % more for each) and on how well known your best player is.
* **Money.** The first batch is paid when the shirt comes out. A company of yours pays for its place once: 2.5, 1.4 or 0.8 months of its contract, more for a shirt people like. When few are left, more
  are ordered if you allow it: ten days, a fifth dearer. On 1 January what is left goes in the sale at a third of the price. While your shirt is in the shops the usual merchandise brings in 60 %, and
  the shirts what they really sell.
* **The vote** on 10 February: every club with a professional first team, mostly by the rating. The winner sells 15 % more and wins supporters and half a point of reputation.
* **Without you** the staff bring out your draft, or a design of their own, on 15 January.

### Farewell matches (30 Dec 2026)

`mgmt/Farewells.kt`; a best of three on one evening, a competition of its own (`Competition.customId` from 2,000,000 on) that leaves no trace in statistics, ratings, titles or Elo.

* **Who gets one.** A player who stopped at the last turn of the year (from their page, also in the year after). What they were to a club is graded like its legends: the games, 22 points for each season
  and 35 for each title there. Real people's years and titles before the career count, with 60 games a season. From 175 points on your club thinks about it (at most three a winter); from
  300 on your staff hold it if you have not decided by the end of January. On their page you can start one from 88 points on.
* **Other clubs** hold one for the best player of each game who has at least 300 points there and a legacy of 45.
* **When.** The Friday before the free weekends in March, July and November (see "A cup of your own"), at least two weeks after it is announced. A week before it the teams are named, the hall and the
  journeys are paid, and nothing can be changed any more.
* **Who plays.** Beside them: whoever shared a season with them, by years together, titles together and how good they were, if they are free that day. Players of the club's present team are on the other side,
  unless it is played against old rivals: the players they met most often in events, the best and best known first, and stars of the league in a young career. Who is injured or has a match that
  day is replaced in the morning.
* **How good they are.** Whoever has stopped or has no club plays at 97 % of their best ability, in all parts of their game. Of real players who stopped before the career began, what they won in real
  life says how good they were at their best (three world titles and several of the league's: about 72; one league title: about 58). Then almost everything that is left between the two sides, staff and team play
  included, is evened out, so either side wins about half of the time.
* **The people.** The club's supporters and the player's own followers, more for more years and titles and a bigger name, fewer for a dearer ticket; the hall sets the limit. A fifth of the visitors become
  supporters. A present lifts the team's morale by 5, a good cause wins two and a half times the supporters and a little reputation.

### Two live matches (30 Dec 2026)

`ui/LiveStage.kt` shows them, `World.live` and `World.beside` keep them when they are left; `LiveMatch.second` says which of the two one is.

* **Side by side** from 600 × 480 dp on; on a smaller screen one is shown at a time behind two tabs, and the other stands still. What each remembers (its moment in the game, speed, open parts) moves with
  it, so folding the phone changes nothing.
* **Which matches.** Any match of today or tomorrow whose clubs are not already on the screen and whose result is not covered. Yours is played, everybody else's watched. Whoever plays in one cannot stand in
  in the other.
* **Leaving.** Both wait, on Home and in the save. A day that is played finishes both from the games already played. Opening one of them again leaves the other where it is; opening a third match has
  the coaches finish the one that was second.

### Expansion draft (30 Dec 2026)

`mgmt/ExpansionDraft.kt`; `Leagues.grow` and `Leagues.change` ("expandleague"); only in the games whose publishers let leagues change (LoL, Mobile Legends, Honor of Kings, Wild Rift).

* **A league grows** by two clubs. It is announced on 22 November (chance 0.3 a game and year, at most every three seasons, not while leagues join or part) or at a major patch, for a
  top league with 6 to 11 clubs and at least 80 % of the usual audience. The two places go to a club from below, a club that comes back, an organisation that pays for a place, or a new club.
* **Lists.** Every club keeps one player less than a line-up (four). You tick yours until 31 December; what you leave open, and everybody else's list, is the best by ability and by what a young
  player can still become. A player needs a contract for the new season and must really belong to the club (no loan, no agreed move) to be on a list or to be picked.
* **The draft** is on 1 January, before the calendar is made. The order is drawn and goes there and back. A club loses one player at most. A new club without players picks up to five, one that came up with its own
  players two, never more than there are clubs to go round. The player keeps the contract they have; import limits, the wage cap and full rosters count. The league pays the old club 120 % of the market
  value. A club controlled by the computer fills open positions first, within the wages of a usual club of the league, and after that takes only somebody clearly better.
* **Afterwards** the new clubs sign whom they still need, and a club that lost its only player in a position signs another one. A player who was picked is not for sale for 330 days, like after a transfer.
* **Your organisation can offer for a place** when it has no team in the game and is at home where the league is. The highest offer gets it and pays on 1 January. On that day the simulation
  stops at your turn; if you go on to the next day, the staff pick.

### Leagues that split and join (30 Dec 2026)

`comp/Unions.kt`. On 22 November every professional league is looked at. What holds two seasons in a row can be announced, and it happens on 1 January, before the calendar is made. The
Teams tab of a league shows its clubs by country, which conditions hold and since when.

* **A country leaves** the league it shares when it has enough of the clubs (four, or three in a second league of up to eight, with at least two others left and six counting its amateur
  clubs), when they are stronger than the others (their three best 20 Elo above the three best of the others, or two thirds of the titles of three seasons), and when the game has an audience
  there (popularity in the region × the country's own interest: 50 for a top league, 40 for a second one, 25 with a lively amateur league). The new league, "Philippines LoL League",
  is on the same level, starts with eight clubs or more (the country's best from the leagues below and its amateur leagues join) and **counts for the coefficient by itself**: the
  points of the last two seasons go with the clubs that earned them. The old league fills its places from its other countries. From then on a club goes up into its own
  country's league (`Circuits.takes`). If the league was one of two countries, the other one has its own now as well.
* **Two leagues join** when both are weak (the best four clubs below the average of their level, a coefficient no better than the middle) and have few viewers (below 90 % of what is usual for
  a top league, 80 % for a second one). They have to be neighbours under the same top league. It is **one league with one table**, twelve clubs, at least four from each side; the places
  at the internationals are added up to what a league can have. The LCS and the CBLOL become the League of The Americas, other leagues take the name of their part of the world. A country's own
  weak league goes back to the regional league that covers it.
* **They part again** when more people watch on both sides than on the day they joined (4 % more together, neither side less than 96 %), two seasons in a row. Both old leagues come back with
  their name and their history.
* **How often:** at most one change in a game within two seasons, and every league more than at the start makes the next one harder to found. Before the first year of these reasons, leagues joined
  or split by chance after a patch; that is gone. Leagues that ended keep their pages and past seasons, but have no events any more.
* **Which games:** second leagues in all of them; top leagues in LoL, Mobile Legends, Honor of Kings and Wild Rift. The top leagues of VALORANT, Counter-Strike and Dota 2 are
  what their publishers made them.

### NF70 Separate top-league and international reputation

Club history, player awards and coach profiles show two placement scores, titles and top-two finishes from this career. A player must play and a coach must hold the job at the finish. Reports run off the main thread. No new saved records.

### NF51–52 Save tactical playbooks and prepare draft priorities

Prepare for Match offers three optional systems per division. Save the regular or experimental starters, plan emphasis, style, veto map and MOBA priorities. Auto-drafting checks counters, first choice, flex and fallback, respecting bans and locks. Live manual drafting remains available. Match-day eligibility takes precedence.

### NF53 Schedule experimental blocks on the weekly practice calendar

Training and team scrims let managers book an extra practice block on the next four practice days. Choose a partner, regular lineup or saved system, and a chemistry, draft, style or map focus. A booked reserve trains in place of the starter. If a lineup or map becomes unavailable, the game cancels with news.

### NF54–55 Rehearse private tactics and adapt to past opponents

Private pick and style sessions can add 0.3% and 0.2% to game-one form. Public use or the next practice patch ends the advantage. Coaches study the highest-rated pick or last lost map from a recent loss before rematches.

### NF56 Explain losses using retained match evidence

Both Analysis tabs now include a loss review with player links, unusual draft assignments, economy and objective gaps. MOBA positioning uses the last replay sample before each death. Missing evidence is skipped. These are prompts to investigate, not claims of causation.

### NF58 Adjust between-game confidence by performance and experience

On top of existing score momentum, previous-game ratings below 0.70 can depress confidence. Experienced players recover up to 60% of the penalty. Strong winning performances can add a small boost. Deriving this from the previous game keeps undo and resume consistent.

### NF59–60 Automate starting rotations and conditional substitutions

Opt in under Prepare for Match. Bracket games, a 150 Elo advantage and event type can select starters from a saved system. A series-specific lineup overrides rotation. Set one substitution rule per series based on score, rating, prior enemy pick or upcoming map. Existing bench and import checks still apply.

### NF41 Fund independent partner clubs for a season

Club projects offers optional one-season partnerships with independent lower-tier and amateur clubs. A 12,000 grant goes into the partner ledger. Both clubs build chemistry and the professional side gets recurring scouting reports.

### NF42 Hold regional and international youth scouting trials

Every April, unsigned players aged 15–20 contest individual position tournaments. Three skill tests decide the podium. Regional winners advance to an international final. Results appear in Club projects, raise scouting knowledge and generate news. These are individual skills events, separate from official fixtures.

### NF43–44 Pay training clubs and rank academy graduates

The last recorded amateur trainer receives a 1,500 development grant on the first market signing and 2% from a seller on fees of at least 100,000. The annual Club projects rankings credit the last academy before the first recorded senior season using current ownership, with linked players and clubs.

### NF45 Turn top unsigned ladder runs into competing offers

Up to three standout unsigned players per game earn followers each week. A personal equipment deal starts at 1,000. When a routine AI bid arrives, eligible clubs with a vacancy may compete on salary and reputation. Emergency cover keeps its existing rules. See the player solo queue card.

### NF46 Send scouts on paid assignments

In Club projects choose a game, location, league or event and position. Pay 1,500, 4,500 or 9,000 for seven, fourteen or twenty-eight days. A background search returns up to three, six or nine names and a completion message.

### NF47 Show ranked peaks and professional challenges

The player ladder card reads retained historical server ranks in the background and shows the current character pool. Top unsigned players play separate weekly individual challenges against professionals on the same server and role. Wins over opponents 100 points higher draw scouting attention.

### NF48 Run junior national championships

In July up to eight complete national squads per age group play a best-of-three round robin. Selection uses primary nationality and role strength. U18 and U21 events use a separate ratings model. Camps raise game familiarity. Club projects shows standings, results and squads.

### NF49 Grow national talent pipelines

Domestic leagues, international finishes, junior standings and academy investment influence initial youth ability, capped at +2.5 with 20% yearly decay. Nationality selection is unchanged.

### NF50 Fund dedicated academy facilities

In Club projects, Youth development shows regional pipelines and individual academy budgets. Each 15,000 allocation buys a level of coaching, training, accommodation or recruitment. Effects cover development, daily recovery, youth intake and regional investment.

### NF66 Use the catalogue identifier for Wild Rift calendar offsets

The calendar used an unrecognised abbreviation. Use wildrift to put it in the intended group with Dota and CS2. Added an explicit Korean Wild Rift date assertion. Earlier Original runs passed 13/13 through NF55 and 21/21 through NF44 including CircuitTest.

### NF72–74 Plan division spending and track annual values

Finances offers annual targets for each active division and academy, including staff and per-game scouting. These are warnings, not hard spending limits. Project three to five full seasons with wage, sponsor renewal and prize assumptions. Season-close valuations use Elo, reputation, interest, player values and cash.

### NF75 Offer exclusive equipment, apparel and venue deals

Two-season partnerships use the existing sponsorship ledger. Industry exclusivity prevents conflicting offers. Apparel raises merchandise income by 8% and venue naming requires an existing venue.

### People who never found a club move on (30 Dec 2026)

`mgmt/CareerChoices.kt` (`movesOn`). On 1 January players of 18 to 32 without a contract may stop looking for a club. Nobody does in the first year. After that it
depends on how many years no club took them, on their age and on how good they are: whoever is good enough for a bench keeps trying for years, an average amateur
gives up after two or three. Whoever plays for an amateur, community or university club goes on beside work or studies and stops from 26 on. People the world still
looks at (a national squad of the last two years, a name on the ladder) hold on about three times as long, and players on your shortlist never stop because of this
rule. They go back to studies, take a job outside esports or play for fun only, and their page says so; well-known ones start streaming. They do not become coaches,
and they stand in the lists of retired professionals only if they ever played as one. The yearly intake of new players follows the number of places the clubs have
(at most one and a half players for each), and an amateur is entered as a full player for a national team only when four points better than the nation's best there.

### NF76 Grow personal streaming audiences and hire retired creators

Streaming policy and player appeal grow a following during active careers. Hire retired players with 1,000 followers through the Career tab. The existing creator system pays fees, earns ad revenue, updates audiences and links back to the person.

### NF77–78 Give supporters expectations and let managers choose an identity

Business lets managers commit to an existing organisational strategy or domestic talent once a season. Fan response depends on recent results, academy promotions, signing costs and sales of long-serving players. Latest feedback links to the player.

### NF79–82 Honour club legends and archive standout matches

Career centre adds status by club, seasonal trophy cabinets with finals, MVPs and commemorative designs, plus a stakes and comeback ranking. Retiring an eligible handle reserves it in the organisation editor. Existing people and other organisations keep their names. Current followers proxy supporter sentiment.

### NF83–84 Compare historical rosters in a sandbox exhibition

Compare eras in Career centre uses archived team Elo and the most-used rated players on each closing roster. An independent best of five runs a rating-based simulation with a local seed and no world mutations. No reconstructed tactical replays.

### NF85–88 Track records, generational peaks, museum entries and career challenges

Career Centre reads existing stats, transfer records, league archives and streaks on demand. Optional challenges use recorded evidence.

### NF89–90 Recognise manager specialties and rank recorded tenures

Career Centre compares managers by dated spells. Club wins and academy promotions build reputation for job and wage negotiations.

### NF91–93 Set League signature picks, first clears and side lanes

Prepare for Match → Match calls. Highest mastery from 85 is a signature. Auto drafts can prioritise it within legal candidates. First clear, gank priority, side assignments and objective appetite affect full simulations. Quick matches have no pathing.

### NF94–96 Prepare MLBB compositions and track contested Retributions

AI coaches share two-season regional first clears. Match calls can favour jungle income, a support mid or a mage gold laner. Full games record actual Turtle and Lord challengers, defenders in range, wins and steals.

### NF97–100 Plan mobile rotations and reward restricted hero picks

HoK learns heroes 50% faster after the opener in restricted series. HoK and Wild Rift can coordinate mid and support roams with lane and objective pressure. Wild Rift early or scaling focus guides the draft.

### Link match sides, gold comparisons and neutral objectives

Team names on match cards now lead to the actual team. An objective opens the library for the correct game, including spawn timing for objectives without variants. The previous Arena run passed 117 of 118 checks, with eight findings in LinkAuditTest. The earlier Original compile overlapped edits and failed.

### NF101–104 Add Dota captain drafts and economy calls

Match calls can use captain leadership or prefer flex heroes. In full games choose shared wave priority by position, damage or counter builds, buyback reserves, Roshan emphasis, smoke approach and high ground risk. Smoke is a timed approach that breaks on contact.

### NF105–108 Set Valorant map starters and coordinate rounds

Set map-specific roles and agents, execute or split, stack a site or play for the retake, choose spending and ultimate use. Available substitutes must meet the existing bench and import rules. Assigned agent experience grows 50% faster.

### NF109–112 Add CS2 veto, round calls and utility records

Review starters’ map pools and set veto strategy, site plan, mid-round timing, AWP role and force-buy preference. Full CS2 games track blinds, flash assists and utility damage for the actual thrower.

### NF113–114 Pack transfer history and read selected seasons on demand

The transfer log pools repeated move types and packs IDs, dates and fees into season runs. The Transfers page reads the chosen season off the UI thread. Existing news, squads, leagues, stats and box scores keep their own archives. Whole-career heap savings remain unmeasured.

### NF115–116 Watch record streaks and important fixtures and estimate run times

Sim until can stop on a new club series win record from three wins, or before a bracket or international match. Fixed-duration runs estimate time remaining after three days in the app and notification. Event and endless runs have no predictable finish.

### NF117 Keep three previous saves and recover a separate copy

Title screen → Backups lists earlier save times and the last integrity report. Existing CRC and world checks still apply. Automatic recovery tries older copies if needed. Manual recovery uses a fresh slot and the available weekly box-score pages, which still follow the career retention policy. Allow disk space for two more saves.

### NF118–120 Dashboard, comparisons and searches

Choose My dashboard → Customise on Home. Pins appear in selection order. Restore defaults clears pins and shows all widgets in this career. Hidden sections still have their usual pages.

More → Compare accepts two players, staff members, teams, leagues or organisations of the same type. Type a name to narrow the first 40 matches. Players can also open the detailed head-to-head page.

Players → Saved searches → Advanced filters combines text, title, role, contract or real-player status, age, nationality, minimum ability and maximum current salary. Salary limits include free agents. Save a filter and opt into weekly inbox alerts. Enabling starts from today's matches. A player who leaves the results and later qualifies again can trigger a new alert. The card links up to 20 names from the latest alert. The table shows the top 400 current results by ability.

## The features of 25 Dec 2026

All of them are optional: none of them stops Continue unless you ask for it ("Sim until…"), and the coach goes on doing whatever you leave alone.

| Feature | How it works | Code |
| --- | --- | --- |
| **National team job** (QH1) | A country's federation offers you its head coach's job beside your club (Inbox, More → National team). You name the squad before an event registers it, pick the lineup and the style, and can play its matches live. The federation asks for a place in every event; its trust decides about the next two years. Whatever you leave open the staff do. | `mgmt/NationalJobs.kt`, `ui/NationalJobUi.kt` |
| **Live draws** (QH2) | The opening stage of First Stand, the mid-season events, the world championships, the Esports World Cup and the Nations Cup is drawn from pots by rating. The balls keep the clubs of one league apart as far as the numbers allow. The page shows the draw ball by ball, with your likely opponents before each one. | `comp/Draw.kt`, `ui/DrawUi.kt` |
| **Practice room** (QH3, NF130, NF131) | A mock draft against any club, or the next opponent, with their real habits: your win chance after every pick and what your coach would have taken. The veto of CS2 and VALORANT: a first ban, the likely answer and decider, two routes side by side, and how little is known. The pools of a Fearless series: which position runs out by the deciding game if a pick is spent now. Nothing counts. | `sim/Rehearsal.kt`, `ui/PracticeUi.kt` |
| **Pick'em** (QH4) | When the field of a world championship is known (three days before it starts) you say who reaches the knockout stage, the top four and the final, and who wins. The fans, the experts and your staff call it too; the points of every year stay. | `mgmt/Pickem.kt`, `ui/PickemUi.kt` |
| **Open trials** (QH5) | An amateur club announces a Saturday. Unsigned players of the country come, play two scrims in mixed teams and get marks, which are not the truth but close to it. They stay a week; whoever you like can be signed on the spot. One trial every eight weeks. | `mgmt/OpenTrials.kt`, `ui/OpenTrialUi.kt` |
| **My lineup on 1 January** (NF124) | Market → Transfer planner, or the squad's Contracts tab. What is certain (contracts that end, loans that come back, agreed moves) and your guesses (renewals, signings, academy, players let go) are kept apart; strength, synergy, chemistry, wages, imports and the league's cap are worked out for both squads. Nobody is asked and nothing is paid. | `mgmt/NewYear.kt`, `ui/NewYearUi.kt` |
| **Cup-upset scouting** (NF125) | After an amateur club knocks a professional one out of an open cup, the match shows who made the difference: each amateur beside the opponent of the position, their other performances and whether they would help you. One match is marked as little evidence. | `mgmt/CupScout.kt`, `ui/CupScoutUi.kt` |
| **Road to pro** (NF126) | A tab on every amateur club's page: what is behind it this season, the next finish it needs, how many matches are left, and the league the way leads to as the leagues stand today. The country's scene, which can turn professional as a whole, is shown apart. | `mgmt/RoadToPro.kt`, `ui/RoadToProUi.kt` |
| **Final-day scenarios** (NF127) | In the last three rounds of a table: give the matches scores and see who goes through, who goes down and who is level. Matches without a score are tried both ways; chances and what helps your club follow from that. | `mgmt/FinalDay.kt`, `ui/FinalDayUi.kt` |
| **First pro season** (NF128) | In the first window after going up: the squad that won the place beside a rebuild the club can pay for, with the league's backing, the agreements that run on and professional wages. Hold on to somebody or rule somebody out and the rest is worked out again. | `mgmt/FirstPro.kt`, `ui/FirstProUi.kt` |
| **Scrims versus stage** (NF129) | Squad → Training: practice and official results with the same pick, map or strategy on this patch (or the last three), with the number of games and how strong the opponents were, and one thing worth a rehearsal. A pick booked for a block is left open by the partner. | `mgmt/StageCheck.kt`, `ui/StageCheckUi.kt` |
| **Loan check-in** (NF132) | On the first of a month one message about everybody out on loan. More → Out on loan: games started and available, positions, progress; who has hardly played for two months is marked. In a window you can end the loan or choose a club where they would start. | `mgmt/LoanCheck.kt`, `ui/LoanCheckUi.kt` |
| **Transfer chains** (NF133) | A big move is followed by a thread in the social feed: who filled the gap at each club. "Played there since" and "in the lineup" come from matches and lineups, "likely" is only a guess, and an open place is called open. | `mgmt/MoveChain.kt`, `ui/SocialUi.kt` |
| **Covered results** (NF134) | Settings → Playing → Followed teams: simulated matches of followed teams show no score in match lists, news and posts until you go through them game by game or ask for the result. A round that only the covered result leads to is not listed yet, champions, trophies, the event's tables and awards wait, and everything opens on New Year's Day. Player statistics and rankings count every match at once. Your own matches are never covered. | `mgmt/Spoilers.kt`, `ui/SpoilerUi.kt` |
| **From amateurs to Worlds** (NF135) | The History tab of a club that came out of the amateur leagues keeps the squad that won the place, and who of them played at its first win among the professionals, its first title in a top league (and who lifted the trophy) and its first world championship. What is not on record is said to be missing. | `mgmt/Pioneers.kt`, `ui/PioneerUi.kt` |

Also new: a **safety page**. When the app closed by itself twice in a row while it started, the next start shows the report on a page
without anything of the game on it, to copy, instead of trying again (`StartGuard.kt`).
