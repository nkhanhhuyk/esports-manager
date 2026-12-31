# Task board

## Owner's requests · 30 Dec 2026 (Claude Code)

"fix all the things that bother u: crashes, long careers memory, matches for moba especially, made up leagues, and crowded pages. then start on your new
features u suggested such as 1, 2, 4, 7, 8, 9, 10, 11, 12, 13, 15, 16", and with it: loading into a game takes very long, 63 pictures cannot be downloaded,
organisations should found teams in games they are not in, a pop-up with the matches on the solo queue ladder, and whether the players who switch games are
preset. For the Original and Arena editions; version 3 stays with Codex.

| Task | Priority | Agent | Status | Evidence |
| --- | --- | --- | --- | --- |
| RQ1 Opening a career and starting the app take long | P0 | Claude Code | done on the branch | `persist/Wire.kt`, `persist/LoadClock.kt`, `StartUp.kt`, the profile in `app/build.gradle.kts`, `model/Tables.kt`; WireTest, TablesTest, the save tests |
| RQ2 63 pictures cannot be downloaded | P1 | Claude Code | done on the branch | `src/data/real/images.json`, `ui/PictureStore.kt`; every picture link asked once |
| RQ3 Players who switch games | P1 | Claude Code | done on the branch | `mgmt/GameChanges.kt`; GameChangesTest, HomeGameTest |
| RQ4 Solo queue ladder: a player's matches, heroes and positions | P1 | Claude Code | done on the branch | `mgmt/SoloMatches.kt`, `ui/SoloMatchesUi.kt`; SoloMatchesTest, SoloMatchesPageTest |
| RQ5 Organisations found teams in other games | P1 | Claude Code | done on the branch | `mgmt/Expansion.kt`, `ui/DivisionUi.kt`; NewTeamsTest, NewTeamPageTest |
| RQ6 Crashes and the memory of long careers | P0 | Claude Code | done, to be confirmed on the phone | memory: `model/RowList.kt`, `model/Compact.kt`, `model/History.kt`, `mgmt/CareerChoices.kt`; RowListTest, CareerChoicesTest, HeapProbeTest. Crashes: `KNOWN_ISSUES.md` → 30 and 31 Dec (social page, a change while a page reads, an unfinished live match in a save); SocialPageTest, ReadingWhileChangingTest, SaveFormatTest |
| RQ7 MOBA matches: deaths of the winners, Dota 2's first blood, supports' items | P1 | Claude Code | done on the branch | `sim/MobaEngine.kt`, `sim/QuickSim.kt`; FightOutcomeTest, RoleDeathsTest, KdaTest, QuickCalibrationTest and the other match tests |
| RQ8 Made-up leagues: the same clubs win too often | P1 | Claude Code | done | `mgmt/LeagueBalance.kt`; over the same five years one club won half the titles or more in 22 of 133 leagues instead of 48; `LeagueBalanceTest` |
| RQ9 Crowded pages | P1 | Claude Code | done | tabs and folds on settings, training, match overview, region standings, finances, business, circuits, the player page and the career centre: `ui/Folds.kt`, `GameVm.openAt` |
| RQ10 Found your own club (list of 29 Dec, 1) | P1 | Claude Code | done | `mgmt/OwnClub.kt`, `ui/OwnClubUi.kt`; `OwnClubTest`, `OwnClubPageTest`; the first two years of clubs in five countries measured |
| RQ11 Start in an earlier year (2) | P1 | Claude Code | planned | |
| RQ12 What's new, in the app (4) | P2 | Claude Code | done | `ui/WhatsNew.kt`; a new entry with every new feature; `ui.WhatsNewTest` presses every button |
| RQ13 Two live matches side by side (7) | P2 | Claude Code | done | `ui/LiveStage.kt`, `World.beside`; `ui.TwoMatchesTest` |
| RQ14 A rival manager (8) | P2 | Claude Code | planned | |
| RQ15 The clubs' meeting (9) | P2 | Claude Code | planned | |
| RQ16 Expansion draft (10) | P2 | Claude Code | done | `mgmt/ExpansionDraft.kt`, `ui/ExpansionDraftUi.kt`, `Leagues.grow`; `ExpansionDraftTest`, `ExpansionDraftPageTest` |
| RQ17 A cup of your own (11) | P2 | Claude Code | done | `mgmt/OwnCups.kt`, `ui/OwnCupUi.kt`; `OwnCupsTest`, `OwnCupPageTest` |
| RQ18 Farewell match (12) | P2 | Claude Code | done | `mgmt/Farewells.kt`, `ui/FarewellUi.kt`; `FarewellsTest`, `ui.FarewellPageTest` |
| RQ19 This season's shirt (13) | P2 | Claude Code | done | `mgmt/Shirts.kt`, `ui/ShirtUi.kt`; `ShirtsTest`, `ui.ShirtPageTest` |
| RQ20 Widget for the home screen (15) | P2 | Claude Code | done | `widget/CareerWidget.kt`, `widget/WidgetFacts.kt`; `WidgetTest` |
| RQ21 Written commentary in a tab of the match page (16; read aloud later) | P2 | Claude Code | done | `sim/MatchStory.kt`, `ui/CommentaryUi.kt`; `MatchStoryTest`, `CommentaryPageTest` |

The owner's second message of 30 Dec 2026 (nine screenshots of their career in November 2028 and 2029):

| Task | Priority | Agent | Status | Evidence |
| --- | --- | --- | --- | --- |
| RQ22 Regions without places can never gain coefficient: a second international competition at the end of the season | P1 | Claude Code | done | `comp/Wildcard.kt`, `Coefficients.seedScores`, `Race`; `WildcardTest`; League played over five seasons |
| RQ23 Coach page: the position a player had with that coach (Peyz shows a dash after a change of game) | P1 | Claude Code | done | `CoachBook.Mate.role`, `CareerPositions.on`; `CoachPageTest` |
| RQ24 Coaches: bought out, sacked, contracts that end and are renewed, more movement | P1 | Claude Code | done | `mgmt/CoachMarket.kt`, `ui/CoachMarketUi.kt`; `CoachMarketTest`; three seasons of 350 clubs counted |
| RQ25 Solo queue: players try things instead of following the tier lists | P2 | Claude Code | done | `SoloMatches.Why`, `Habits`; `SoloMatchesTest`; a professional plays 84–103 heroes a season |
| RQ26 A notification that drops down when simulating is done | P2 | Claude Code | done | `SimNotice.kt`, `game/SimReport.kt`; `SimNoticeTest` |
| RQ27 Stat lines like 0/14/4 and 20/1/19 | P0 | Claude Code | done | `MobaEngine.Rules` (`careful`, `leadCap`, `safer`, `feedCut`), `QuickSim`; set by 211 professional games |
| RQ28 Clubs of one brand are one organisation (three Impunity), in old careers too | P1 | Claude Code | done | `gen/Brands.kt`, about 130 brands; `BrandsTest`; a career of January 2029 joined and played on |

The owner's third message of 30 Dec 2026 (four screenshots of their career in December 2029 and November 2030):

| Task | Priority | Agent | Status | Evidence |
| --- | --- | --- | --- | --- |
| RQ29 Professional or amateur under the names of teams and organisations, and in the list of divisions | P1 | Claude Code | done | `AmateurUi.standing`, `LevelTag`; `ClubOriginTest` |
| RQ30 A club's country next to its name in all competitions and leagues | P1 | Claude Code | done | `HomeFlag`, `TeamChip(from = true)`; `ClubOriginTest` |
| RQ31 Seasons at a club with a break: "2027, 2030", not "2027–2030" | P1 | Claude Code | done | `CareerPositions.seasonsAt`, `seasonSpans`; `CareerPositionsTest`, `PlayerCareerHistoryTest` |
| RQ32 One organisation with several teams in one game, each in another country ("ONIC PH") | P1 | Claude Code | done | `mgmt/Abroad.kt`, `ui/DivisionUi.kt`; `AbroadTest`, `BrandsTest`, `NewTeamPageTest` |
| RQ33 A country's clubs leave a league of several countries for one of their own; weak leagues join into one and part again | P1 | Claude Code | done | `comp/Unions.kt`, `ui/UnionsUi.kt`; `UnionsTest` |

The owner's fourth message of 30 Dec 2026 (three screenshots: a support won the MSI as its MVP and was back in the academy two weeks later):

| Task | Priority | Agent | Status | Evidence |
| --- | --- | --- | --- | --- |
| RQ34 Somebody from the academy who plays well stays with the first team | P1 | Claude Code | done | `Lineups.merit`, `Academies.keepsCallUp`; `CallUpStarsTest` |
| RQ35 Organisations run by the computer also leave games, each for its own reason, and keep the others | P1 | Claude Code | done | `mgmt/Exits.kt`, `ui/OrgMovesUi.kt`; `ExitsTest`, `ui.OrgMovesPageTest` |

The owner's message of 31 Dec 2026: "yes pls continue and send the 4 apks once u done. then after ure send the apks, can u do seasons starting all the way to 2013 when the csgo esports kinda started and all the
way to 2011 when dota2 and league of legends both started esports proper. also when u start at earlier dates, it will have the original lineups right obv, then real life players will debut in the game in the year
they debut irl. also update the 2027 rosters."

| Task | Priority | Agent | Status | Evidence |
| --- | --- | --- | --- | --- |
| RQ36 Careers from 2011 (League of Legends, Dota 2) and 2013 (Counter-Strike), with the line-ups of that time; real players come in the year they did (extends RQ11) | P1 | Claude Code | in progress | |
| RQ37 The real rosters of 2027 (transfers of this winter) in every game with a source we may read | P1 | Claude Code | in progress | |

Not chosen from that list: fantasy league (3), try it out (5), two managers on one phone (6), share it (14).

## Career reports and qualification · 26 Dec 2026 · OpenAI Codex

On `codex/player-game-history`, latest app commit `3fd0639`. [Session](SESSIONS/2026-12-26-codex.md). Merged by Claude Code on 29 Dec 2026 (`aebb041`), build of `7fdd7f4`.

| Item | Status | Remaining |
| --- | --- | --- |
| PH2 · Coach report memory and career reload | Implemented and measured on a 512 MiB JVM, merged | Verify on the owner's OPPO |
| PH2 · Android Back, Sentinels and amateur histories | Implemented, navigation and roster checks pass, merged | Verify on the owner's OPPO |
| PH3 · International coefficient access | Arena passed 59/59 including real routes across all seven games. Original passed 50/50 then 13/13 with the final promotion checks. Merged; the race to Worlds lists such a league too (`comp/Race.kt`) | None known |

## Player career history · 26 Dec 2026 · OpenAI Codex

PH1 · Verified in both editions, merged by Claude Code on 29 Dec 2026 (`aebb041`), build of `7fdd7f4`. Distinguish national teams and clubs by game, show the position at the time of each move and date each stint and role change. Include earlier games in national appearances. [Checks and limitations](SESSIONS/2026-12-26-codex.md).

## Feature suggestions · 24 Dec 2026 · OpenAI Codex

[NF124–NF135](FEATURE_IDEAS.md#optional-suggestions--24-dec-2026) were selected by the owner on 25 Dec 2026 ("okay add all your new features. i think codex also suggested some new features so add them too"): the QH table below.

## Owner's requests · 25 Dec 2026 (Claude Code)

"okay add all your new features. i think codex also suggested some new features so add them too." and, before everything else, "the game keeps
crashing LOL cant even open the app after updating please fix. fix the crash first and send the apks". A third version with a generic 6v6 MOBA and
6v6 shooter and a new design was **not** to be started ("dont do it yet"); on 29 Dec the owner gave version 3 to Codex.

| Task | Priority | Agent | Status | Evidence |
| --- | --- | --- | --- | --- |
| QH0 The app crashes at every start after the update | P0 | Claude Code | done, third build of 25 Dec (`2273f37`) | `ui/Links.kt`; ui.ColdStartTest; opened on a virtual phone |
| QH1 Coach a national team beside the club | P1 | Claude Code | done, build of `7fdd7f4` | `mgmt/NationalJobs.kt`, `ui/NationalJobUi.kt`; NationalJobsTest, ui.NationalJobPageTest |
| QH2 Live international draws | P1 | Claude Code | done, build of `7fdd7f4` | `comp/Draw.kt`, `ui/DrawUi.kt`; DrawTest, ui.PickemPageTest |
| QH3 Draft practice | P1 | Claude Code | done, build of `7fdd7f4` | `sim/Rehearsal.kt`, `ui/PracticeUi.kt`; RehearsalTest, ui.PracticePageTest |
| QH4 Predictions of the world championships (Pick'em) | P1 | Claude Code | done, build of `7fdd7f4` | `mgmt/Pickem.kt`, `ui/PickemUi.kt`; PickemTest, ui.PickemPageTest |
| QH5 Amateur open trials | P1 | Claude Code | done, build of `7fdd7f4` | `mgmt/OpenTrials.kt`, `ui/OpenTrialUi.kt`; OpenTrialsTest, ui.OpenTrialsPageTest |
| NF124 My lineup on 1 January | P1 | Claude Code | done, build of `7fdd7f4` | `mgmt/NewYear.kt`, `sim/Lineups.kt` choose, `ui/NewYearUi.kt`; NewYearTest, ui.SplitPagesTest |
| NF125 Scout the cup upset | P1 | Claude Code | done, build of `7fdd7f4` | `mgmt/CupScout.kt`, `ui/CupScoutUi.kt`; ui.CupScoutPageTest |
| NF126 Road to pro | P1 | Claude Code | done, build of `7fdd7f4` | `mgmt/RoadToPro.kt`, `ui/RoadToProUi.kt`; RoadToProTest, ui.WayUpPagesTest |
| NF127 Final-day scenarios | P2 | Claude Code | done, build of `7fdd7f4` | `mgmt/FinalDay.kt`, `ui/FinalDayUi.kt`; FinalDayTest, ui.SplitPagesTest |
| NF128 First pro season | P2 | Claude Code | done, build of `7fdd7f4` | `mgmt/FirstPro.kt`, `ui/FirstProUi.kt`; ui.WayUpPagesTest |
| NF129 Scrims versus stage | P2 | Claude Code | done, build of `7fdd7f4` | `mgmt/StageCheck.kt`, `ui/StageCheckUi.kt`; ui.SeasonTwoPagesTest |
| NF130 Map veto rehearsal | P2 | Claude Code | done, build of `7fdd7f4` | `sim/Rehearsal.kt`, `ui/PracticeUi.kt`; RehearsalTest, ui.PracticePageTest |
| NF131 Fearless draft rehearsal | P2 | Claude Code | done, build of `7fdd7f4` | `sim/Rehearsal.kt`, `ui/PracticeUi.kt`; RehearsalTest, ui.PracticePageTest |
| NF132 Loan check-in | P2 | Claude Code | done, build of `7fdd7f4` | `mgmt/LoanCheck.kt`, `ui/LoanCheckUi.kt`; ui.SeasonTwoPagesTest |
| NF133 Transfer chain stories | P2 | Claude Code | done, build of `7fdd7f4` | `mgmt/MoveChain.kt`, `ui/SocialUi.kt`; ui.SeasonTwoPagesTest |
| NF134 Spoiler-free matchday | P2 | Claude Code | done, build of `7fdd7f4` | `mgmt/Spoilers.kt`, `ui/SpoilerUi.kt`; ui.SplitPagesTest |
| NF135 From amateurs to Worlds | P2 | Claude Code | done, build of `7fdd7f4` | `mgmt/Pioneers.kt`, `ui/PioneerUi.kt`; ui.WayUpPagesTest |

## Owner's requests · 24 Dec 2026, second message (Claude Code)

Nine screenshots (South Korea's and Singapore's LoL amateur leagues, the Events page, SK Telecom T1's page, a player whose
picture appeared only after a visit, Doran's nations, T1's scrims). "continue what u were doing first", then:

| Task | Priority | Agent | Status | Evidence |
| --- | --- | --- | --- | --- |
| QG1 Amateur leagues, finals and circuits with a full competition page for every year: results, box scores, statistics, awards | P1 | Claude Code | done, build of 25 Dec (`2273f37`) | `mgmt/AmateurBooks.kt`, `mgmt/Yearbooks.kt`, `ui/BookUi.kt`; AmateurBooksTest, ui.AmateurPagesTest; the search finds the leagues, finals, cups and clubs (`ui/SearchUi.kt`, ui.SearchTest) |
| QG2 The real logos of all teams of the past, downloaded like the others | P1 | Claude Code | done as far as permitted sources go (1,093 of 1,747), build of 25 Dec (`628b429`) | `scripts/data/past_team_logos.py`, `ui/LogoGround.kt`; PastLogosTest, ui.LogoGroundTest |
| QG3 Team pages that look weird or wrong | P1 | Claude Code | done, build of 25 Dec (`2273f37`) | `ui/TeamScreen.kt`, `ui/AmateurUi.kt`; ui.AmateurClubPagesTest, ui.NationLinksTest |
| QG4 Player pictures that appear only after the player's page was opened | P1 | Claude Code | done, build of 25 Dec (`2273f37`) | `prospectStandIn` in `ui/AmateurUi.kt`; ui.NationLinksTest |
| QG5 The nations on a player's page open the national team | P1 | Claude Code | done, build of 25 Dec (`2273f37`) | `NationLink` in `ui/Links.kt`; ui.NationLinksTest |
| QG6 Contracts end on 31 December; windows 1 January to the day before split 1 and 1 to 30 June; nobody joins or leaves before 1 January | P1 | Claude Code | done, build of 25 Dec (`2273f37`) | `Season` in `comp/Competitions.kt`, `comp/RegionalCalendar.kt`, `game/Advance.kt`; SeasonTurnTest, RegionalCalendarTest, SeasonTest |
| QG7 An OP tier above S: very few pick-or-ban heroes, often the heart of the meta, usually nerfed in a bigger patch | P1 | Claude Code | done, build of 25 Dec (`2273f37`) | `mgmt/Overpowered.kt`; OpTierTest |
| QG8 Scrims test more strategies and have more partners | P1 | Claude Code | done, build of 25 Dec (`2273f37`) | `mgmt/Scrims.kt`, `ui/ScrimsUi.kt`; ScrimVarietyTest |

## Owner's requests · 24 Dec 2026 (Claude Code)

"okay continue checking and fixing bugs and then start on the new features u suggested", with the performance log of the
owner's Find N5 (298 days of a new career in the Arena edition).

| Task | Priority | Agent | Status | Evidence |
| --- | --- | --- | --- | --- |
| QE1 Use the performance log: no long freezes at the season's end, on Mondays and with match results | P1 | Claude Code | done, build of 25 Dec (`2273f37`) | 5458b15; `core/Pace.kt`; StepTimesProbe, SameWorldProbe (four careers identical), 37 affected test classes |
| QE2 Another round of looking for bugs | P1 | Claude Code | done, build of 25 Dec (`2273f37`) | the long table in `docs/SESSIONS/2026-12-24-claude-code.md`; permanent guards: `ui.FixedTextTest`, `ui.LinkWordsTest`, `ui.PhoneLanguageTest`, `ui.HeroNamesTest`, `PastLogosTest` |
| QF1 Run an amateur club (a team of the past or a club of your home town) and climb to a professional league | P1 | Claude Code | done, build of 25 Dec (`2273f37`) | `mgmt/AmateurJobs.kt`, `ui/AmateurJobUi.kt`; AmateurJobTest, ui.AmateurClubPagesTest; four careers of three seasons without a fault |
| QF2 The leagues of 23 Dec join a running career at its next season change | P1 | Claude Code | done, build of 25 Dec (`2273f37`) | `WorldGen.joinLeagues`; MoreLeaguesTest (a career of 22 Dec: 57 → 122 leagues) |
| QF3 Transfer list and scouting sorted by lineup fit | P1 | Claude Code | done, build of 25 Dec (`2273f37`) | `sim/LineupFit.kt`, `ui/LineupFitUi.kt`; LineupFitTest |
| QF4 AI clubs sign for synergy | P1 | Claude Code | done, build of 25 Dec (`2273f37`) | `mgmt/Market.kt` `aiTeamMarket`; LineupFitTest; gaps per top-league lineup 1.12 → 0.86 after a season |
| QF5 National open cups: amateur clubs meet professional ones; a full page for every cup and year | P1 | Claude Code | done, build of 25 Dec (`2273f37`) | `mgmt/OpenCups.kt`, `ui/OpenCupUi.kt`, `mgmt/AmateurBooks.kt`; OpenCupTest, AmateurBooksTest, ui.OpenCupPagesTest |
| QE3 About 45 real clubs had a wrong home country (Fnatic, G2, NAVI, Vitality, the whole Arabian League …), found through the cups | P1 | Claude Code | done, build of 25 Dec (`2273f37`) | `gen/ClubHomes.kt`; corrected once in running careers |
| QE4 The board reacts to promotion and relegation and judges results by what it expected when the season began | P2 | Claude Code | done, build of 25 Dec (`2273f37`) | `mgmt/Career.kt`; AmateurJobTest |

## Owner's requests · 23 Dec 2026 (Claude Code)

Three messages with twelve screenshots (Worlds History, the Events page of 2030, a University League without teams, tier
lists, LYON's and kt Rolster's championship skins, FlyQuest's past rosters, coach Score's page, the amateur page, T1's scrims).

| Task | Priority | Agent | Status | Evidence |
| --- | --- | --- | --- | --- |
| QB1 Champions with their rosters and coaches by year, also after the save started, for every league and event | P1 | Claude Code | done | d054b19; ui.ChampionsHistoryTest |
| QB2 The amateur scene starts with the real teams of the past (1,747 of them); generated clubs only fill the rest | P1 | Claude Code | done | 39f13cd; `gen/PastTeams.kt`, `src/data/real/pastTeams.json`; PastTeamsTest, AmateurTest, CountryCircuitTest, ui.AmateurPagesTest |
| QB3 Events page: a team opens the league's split, not the club | P1 | Claude Code | done | d054b19; ui.ChampionsHistoryTest |
| QB4 Merged leagues leave the Events page of later years, their university leagues run again; one in every top league | P1 | Claude Code | done | d054b19; CircuitTest, EcosystemEvolutionTest |
| QB5 Every hero in every position's tier list, tier "Unplayable", positions as a soft lock opened and closed by patches | P1 | Claude Code | done | 39f13cd; `titles/LaneFit.kt`; LaneFitTest, ui.LaneTierPageTest, DraftVarietyTest |
| QB6 Less memory: big tables stay packed, attributes in half the room | P1 | Claude Code | done | 39f13cd; `data/JsonShelf.kt`, `model/Compact.kt`; CompactTest, HeapSoakTest |
| QB7 Championship skins by position; MVP skins for the final's and the event's MVP | P1 | Claude Code | done | d054b19; ChampionshipSkinsTest |
| QB8 A real player loses their photo after a change of game (Massu) | P1 | Claude Code | done | 2ada661; HomeGameTest |
| QB9 Links in the ledger and past rosters | P2 | Claude Code | done | 39f13cd; d054b19; ui.LinkAuditTest |
| QC1 Coach page with tabs: years of every job, win rates by season and club, style of play, ratings by year, honours, playing career | P1 | Claude Code | done | 39f13cd; `mgmt/CoachBook.kt`, `ui/CoachPage.kt`; ui.CoachPageTest |
| QC2 No two players of a champion share a skin; MVP skins are apart from them; nobody repeats a hero they already have. Skins a career already has are corrected when it is opened (the owner's picture of 23 Dec: Worlds 2028, the champions' MVP with a teammate's Ekko) | P1 | Claude Code | done | 39f13cd; `mgmt/ChampionshipSkins.kt` (`backfill`); ChampionshipSkinsTest |
| QD1 The amateur page opens at once and scrolls without lag or jumps; the same for every other long table | P1 | Claude Code | done | 39f13cd; `ui/LongCard.kt`, `ui/AmateurUi.kt`; ui.AmateurPagesTest, ui.LinkAuditTest (cards taller than the screen), ui.PageListsTest |
| QD2 Scrims: many champions, marked tests, no repeats in a block | P1 | Claude Code | done | 39f13cd; `mgmt/Scrims.kt`, `ui/ScrimsUi.kt`; ScrimVarietyTest |
| QD3 Real teams of the past hold the professional places that made-up clubs had, in new and running careers | P1 | Claude Code | done | 39f13cd; `mgmt/PastPlaces.kt`, `scripts/data/past_teams_mobile.py`; PastPlacesTest, PastTeamsTest |
| QD4 Blind pick as a draft rule of the MOBAs | P1 | Claude Code | done | 39f13cd; `comp/Fearless.kt`, `sim/Draft.kt`; BlindPickTest |
| QD5 Squad → Tactics and Training show all their settings again (they lay under other cards since 21 Nov; found while testing) | P0 | Claude Code | done | 39f13cd; `ui/ScrimsUi.kt` (`Locked`), `ui/ScreensMgmt.kt`, `ui/ScreensMain.kt`; ui.LinkAuditTest (texts over each other) |

## Owner's requests · 22 Dec 2026 (Claude Code)

The owner's message of 22 Dec (screenshots of First Stand 2028, Worlds 2028, the Worlds 2030 ledger, Champions by
season and Singapore's squad selections). Codex's `codex/next-features` merged first (`085c0ef`; full suite 410 tests,
0 failures).

| Task | Priority | Agent | Status | Evidence |
| --- | --- | --- | --- | --- |
| OB1 Playoff seeding after groups: no same-group or winner-v-winner first round | P1 | Claude Code | done (interim build) | 263b87f, 79d4e1d; PlayoffSeedingTest (incl. big knockouts), FormatTimingTest |
| OB2 Long names shrink to fit; Champions by season Year dropdown; Teams by league and seed | P1 | Claude Code | done (interim build) | 263b87f; LinkAuditTest, ScreenshotTest |
| OB3 Small nations' past squad selections (Singapore LoL) | P1 | Claude Code | done (interim build) | 263b87f; SmallNationSquadTest, NationalHistoryTest |
| OB5 Play of the Split; All-Pro team for every competition | P1 | Claude Code | done (interim build) | 263b87f, 35f8a95; PlaysTest, SplitAwardsTest |
| OB6 Two-year league coefficients share out international places (all games) | P1 | Claude Code | done (interim build) | 35f8a95, 79d4e1d; CoefficientsTest, FormatsTest, WorldPlayInTest |
| Specialities (composite skills) on the Attributes tab | P1 | Claude Code | done (interim build) | 507e7d3 |
| Signing key replaced (the first was lost); careers move by export and import | P1 | Claude Code | done | 8a97a02; BUILD_AND_TEST.md → Signing |
| OB4 Every new career generates a different world | P1 | Claude Code | done | 507e7d3, fc173d8; SaveVarietyProbe: no generated player is the same in two careers |
| OB7 BBGM-like rating spread (display scale), no inflation over the seasons; lineup synergy from composite skills | P1 | Claude Code | done | 9878459, fc173d8; LevelCurveTest, SynergyTest, RatingScaleProbe (real and made-up worlds) |
| OB8 Amateur leagues in every nation and game, Pro/Amateur filter, continental and world finals, turning professional and back | P1 | Claude Code | done | 9878459, fc173d8, b6a841e; AmateurTest, ui.AmateurPagesTest |
| PC1 Impossible scores: 46 deaths, 42 kills, 70-minute games, a support with 1,168 creeps | P1 | Claude Code | done | 9878459, fc173d8; RespawnTest, EngineSanityTest, FightOutcomeTest, SwingTest, KdaTest |
| PC2 Each winner's club next to every award; three All-Pro teams for every event | P1 | Claude Code | done | 9878459, fc173d8; SplitAwardsTest, PlaysTest, ui.LinkAuditTest |
| PC3 More professional leagues: every region has one in every game | P1 | Claude Code | done | 9878459, fc173d8; LeagueCoverProbeTest, RegionalLeaguesTest, ClashesTest, QualificationTest |
| PC4 Read the 6v6 vision and be prepared (nothing built) | P2 | Claude Code | done | `LONG_TERM_VISION.md`; what stands in the way of six players a side is noted in the [session report](SESSIONS/2026-12-22-claude-code.md) |
| PC5 Faults found while checking PC1–PC3: award levels, leaderboards by level, Counter-Strike positions, cut-off texts, wrong links, clubs with the same name | P2 | Claude Code | done | fc173d8, b6a841e, d79cd9a, 6a2c94e; AwardLevelsTest, OrgNamesTest, ui.LinkWordsTest, ui.LinkAuditTest |

The owner's second message of 22 Dec (five screenshots of the LCK and MSI 2027) is PC1–PC4. One-sided second divisions
were measured (PC5) and left as they are: `KNOWN_ISSUES.md` → League dynasties.

## Follow-up · 22 Dec 2026

- **Paging, 842ebb2**. The 2028 and 2030 career snapshots retained 102 and 118 MiB, down from 116 and 148 MiB. Original and Arena each passed 102 targeted tests. Both audits were clean. The 740-day Original simulation and reload passed. SaveTest also passed separately, including archive retrieval and 30 more days after reopening. The full 2030 comparison matched byte for byte. Next check bulk scan and save speed, transient peaks and temporary storage on the phone. See [test protocol](BUILD_AND_TEST.md#measuring-career-memory).

- **Verified at f26644e**. Each edition passed 105/105 targeted tests with UEM_LINKS=1. No untappable names or squeezed labels. Original passed a 740-day extension of the generated 2028 career and reloaded the 2030 save. Awaiting integration and signed builds by Claude Code.

- **Verified in both editions**. Shared proficiency keys and interned team statistics IDs, same save format. Original focused CompactTest passed 15 checks.

- **Documented**. [Fictional 6v6 world and live matches](LONG_TERM_VISION.md) covers the esports discussion from all 177 screenshots, the final Bot, Roamer and Support names and the possible separate app. Keep both current editions intact. Implementation awaits a separate brief.
- **Checked**. Wild Rift full simulation met the farm targets across 1,200 games. See KNOWN_ISSUES for each sample.
- **Verified in both editions**. Faster roster checks and reviews after monthly growth. AcademyReviewTest passed 3/3. Six-season comparison in the [session report](SESSIONS/2026-12-22-codex.md).
- **Open**. Repeat the dynasty comparison with more seeds and measure longer careers. A second Arena phone log needs the next signed build.

## Whole-game review · 21 Dec 2026

**Development references · done**. Reviewed eight links and recorded their uses in [FEATURE_IDEAS.md](FEATURE_IDEAS.md). No gameplay or dependency changes.

| Task | Priority | Agent | Status | Evidence |
| --- | --- | --- | --- | --- |
| Career storage and recovery | P1 | OpenAI Codex | done | d86d400, SaveReviewTest and recovery tests |
| Simulation failure paths, calendar and windows | P1 | OpenAI Codex | done | cbbccbc, SaveBindingTest and SimStopsTest |
| Contracts and transfer history | P1 | OpenAI Codex | done | 45d0c33 and aeb6478, DealsTest, TransferLogTest and GameChangesTest |
| Archived reports and replays | P1 | OpenAI Codex | done | a551775, MatchPageTest, ReplayTest and BoxRetentionTest |
| All-Star and Rivalry Cup selection | P1 | OpenAI Codex | done | 0dc9cf8, AllStarTest |
| Integration and signed builds | P1 | Claude Code | done | 085c0ef; interim builds of 79d4e1d and the builds of 23 Dec (`CHANGELOG.md`) |
| Checks on a phone | P1 | the owner | done | performance log of 24 Dec 2026 from the Find N5; see QE1 above |

Original full suite at 0dc9cf8 passed 371, skipped 28 and failed 0. Arena at 708357b (same game code) passed 112 targeted checks plus 2 AllStarTest cases with no skips or failures. Both link audits found zero untappable names and zero squeezed labels. [Report](SESSIONS/2026-12-21-codex.md).

Status values: `todo`, `in progress`, `done`, `blocked`, `parked`. Priority: P1 (do next) … P3. "Agent" is who
holds the task now; free tasks say `—`. Update this file when a task changes state (AGENTS.md §4).

Older work (tasks 1–327, the "follow-ups" one to forty-five) is done and described in
`native-android/docs/UPGRADE_REPORT.md`; it is not repeated here.

## Current batch (owner's requests of 10–15 Dec 2026)

| ID | Task | Priority | Depends on | Agent | Status | Notes |
| --- | --- | --- | --- | --- | --- | --- |
| BD1 | Interim APK pair for the owner, also on GitHub Releases | P1 | BD3 | Claude Code | done | built from `671a339`, sent in the chat; GitHub release refused for this session type (HTTP 403), owner can add it by hand |
| BD3 | Players gain nationalities of countries they never played in | P1 | — | Claude Code | done (code + tests) | seasons counted toward the club's country, not its organisation's; old saves repaired once (natFix 3) with an inbox note; `ClubCountryTest`, `NationsTest` pass |
| BC5 | Drafts and tier lists follow the patch meta (power picks, counters, denial) | P1 | — | Claude Code | done (tests) | live tier list; role metas weigh in picks (`Draft.ROLE_META`) and lists (`Draft.ROLE_PREF`); hybrid mages no longer take the bot slot of a mage APC meta (`RoleMeta.BOT_SWITCH`); `MetaTest`, draft tests pass. Real-career effect not measured over a season |
| BD2 | National squads and season close run in the background (no blocking page) | P1 | — | Claude Code | done (code + tests) | those days run as main-thread steps like ordinary days (`Nations.dailySteps`, `Advance.rolloverSteps`); the world after the first squad naming and after a season close is identical to the old code (`UEM_STEPS_EQ=1 …StepsEquivalenceProbeTest`); `NationsTest`, `SeasonTest`, `ui.SimLoopTest`, `ui.SaveBindingTest`, `ImportRulesTest`, `DayPhaseProbeTest` pass. Some season-close steps still take up to ~0.27 s (KNOWN_ISSUES) |
| BD4 | Male-only players and staff | P1 | — | Claude Code | done (code + tests) | men's names only (`NameBank.FEMALE = 0`), men's portraits (46 women's removed), no Game Changers circuit (`Circuits.GAME_CHANGERS`); old saves converted once (`MaleOnly.migrate`, `World.maleFix`) with an inbox note; real people and game heroes unchanged. `MaleOnlyTest` (3), `ui.ArtPoolTest`, `NamesTest`, `NationsTest`, `CircuitTest`, `CountryCircuitTest`, `MgmtTest`, `SeatsTest` pass |
| BC1 | Winners die nearly as often as losers; losers out-farm winners (MLBB, HoK, Wild Rift) | P2 | — | Claude Code | done (measured) | engine changes in `33d3f5d`; 15 Dec: winners' deaths / losers' 0.54–0.69 (was 0.60–0.82; `FightOutcomeTest` limit now 0.75), team creep score winners against losers −2 % to +3 % except Honor of Kings −12 % (was −35 %); HoK remainder in KNOWN_ISSUES |
| BC2 | Drawn pictures while bundled pictures load | P2 | — | Claude Code | done (code) | committed in `33d3f5d`; not verified on a phone |
| BC3 | More → World → Transfers page (Year / Split / League dropdowns, game tabs, contract ends and free-agent signings) | P2 | — | Claude Code | done (code) | `TransfersScreen.kt`, `LinkAuditTest` passes; not verified on a phone |
| BC4 | Support ratings and MVP share by role (20 % each) | P2 | — | Claude Code | done (measured) | same win/loss rating gap in every position (`StatBook.resultShift`), awards measured against the player's own position with a running balance (`comp/FairAward.kt`); 15 Dec `RoleAwardsProbeTest`: game ratings 1.00 in every position, supports top-rated in 16–19 % of games, competition / stage / finals MVPs 17–24 % per position over the five MOBAs; season awards (few) still uneven, in KNOWN_ISSUES |
| BC6 | Upset rates (weaker teams winning) | P3 | — | Claude Code | done | 9 Dec long run: lower-Elo team wins 41 % (gap < 50), 24 % (50–100), 13 % (100–200), 5 % (200+); realistic, no change |
| BC7 | National teams pick too many academy players | P2 | — | Claude Code | done (measured) | academy level and form count less (`Nations.tierLevel`, `33d3f5d`); two seasons: 1.3–6.2 % of call-ups are academy players, and in 1 of 700 a better tier-1 player of the same nation and position was left out (2 of 694 and 3 of 674 in two later runs); the rest were stuck in academies (BC8) |
| BC8 | Good players stuck in / signing with academy teams | P2 | — | Claude Code | done (measured; remainder listed) | generated ladder prospects stay under the senior bar (`Academies.discover`): senior-level academy signings 69 → 0 over two seasons and seven games; AI clubs promote between windows from the second season (`Academies.aiMoveUp(…, midSeason = true)`; 41 and 51 in the second season of two runs, against 1 before); the count of academy players above every senior of their position did not fall clearly (KNOWN_ISSUES) |
| BC9 | Full suite, docs (Forty-sixth follow-up), both APKs, commit, push | P1 | BC1–BC8, BD2, BD4 | Claude Code | done | full suite on `37a31f6`: 247 tests, 25 skipped, 3 failed (fixed in BC10); both APKs of `37a31f6` sent in the chat |
| BC10 | Fix the full-suite failures (engine statistics) | P1 | BC9 | Claude Code | done (tests) | `d764b79`: VALORANT flex kill multipliers protected (`QuickTables.HAND_K`); bot carry against mid (class weights, mid priority, credit, carry threshold); series momentum 2 % (reverse sweeps 6.7 % of 1,021 leads over four worlds); both APKs of `d764b79` sent in the chat. Full suite on `d764b79`: 2 failed (39 % kill share in HoK and Dota 2; a Wild Rift support with no item). `fad1ab5`: marksmen 1.2 / mages 0.8, carry threshold 0.38, heroes go home to buy after 180 s away (`SHOP_AWAY`), bot-lane hybrids play their damage class (`RoleMeta.playFamily`); twelve engine test classes pass together; **full suite on `fad1ab5`: 248 tests, 26 skipped, no failures**; both APKs of `fad1ab5` sent in the chat. Quick-model tables not re-measured (KNOWN_ISSUES) |
| BE1 | Collaboration protocol docs (AGENTS.md, CLAUDE.md, docs/*) | P1 | — | Claude Code | done | keep them current (AGENTS.md §4) |
| BE2 | GOAT / Hall of Fame filter: League, Nation, Competition dropdowns (players and coaches) | P2 | BD2, BD4 | Claude Code | done (code + tests) | `mgmt/LegacyFilter.kt` (scope and scores), Filter button and three dropdowns (searchable lists) in `ui/Directory.kt`, coaches in `ui/StaffUi.kt`; `LegacyFilterTest`, `ui.LegacyFilterShotTest` (screenshots), `HistoryTest`, `StaffTest`, `ui.LinkAuditTest` pass; not seen on a phone |
| BF1 | Add the owner's *awesome-gamedev-agent-skills* skills to the project for every agent | P2 | — | Claude Code | done | 82 skills + router in `.agents/skills/` (Claude Code: `.claude/skills` link), provenance and review in `third_party/awesome-gamedev-agent-skills/`, rules in `AGENTS.md` §9; `GEMINI.md` points Gemini's agents to `AGENTS.md`. Whether Claude Code lists them shows at the next session start |

The three earlier long-career suggestions are now covered by NF5, NF11 and NF13.

## Next batch (owner's requests of 16 Dec 2026)

The owner handed over to Codex on 16 Dec 2026; Codex did CX1 and stopped, and Claude Code took the batch back (CX1
checked, FC1, FC2, CX2, CX3). CX tasks are the owner's requests; CF tasks are features Claude Code proposed at the
owner's request ("tell Codex what features it should implement next"); details and acceptance checks in
`docs/HANDOVER.md` §3 and `docs/ROADMAP.md`. UI3 adds a second install for comparison.
Claude Code signs and delivers both playable editions once merged.

| ID | Task | Priority | Depends on | Agent | Status | Notes |
| --- | --- | --- | --- | --- | --- | --- |
| CX1 | Mobile Legends and Honor of Kings: heroes buy items anywhere on the map | P1 | — | OpenAI Codex, verified by Claude Code | done | Codex: `c0be418`, `5634fb7`, `a964c56`. Claude Code reran the 15 engine and UI test classes on `a964c56` (19 tests, all passed, 9 min 45 s); MLBB KDA EXP 2.85 below mid 3.10 and gold 2.92 |
| FC1 | Player and staff faces made with facesjs (the zengm face editor), drawn offline in the app | P1 | — | Claude Code | done (code + tests) | owner 16 Dec: "use zengm face editor to make the faces … if u can get the face to generate offline that will be amazing"; source: the owner's fork github.com/nkhanhhuyk/facesjs (Apache-2.0). Parts bundle + Kotlin port of `generate()` / `display()` + own SVG renderer (`faces/`), faces from seeds with palettes from name pools, club kit colours (`ui/TeamColors.kt`), editor page (`ui/FaceEditor.kt`, faces kept in `World.faces`), Settings → Faces. Drawings match facesjs in Chromium (24 faces: mean difference 0.05–0.25 of 255). `ui.FacesTest` (9) and the new `ui.FaceShotTest` pass; with every `ui.*` screen test and the save tests: 49 tests, 2 skipped (opt-in probes), no failures; full suite not run for this change; not seen on a phone |
| FC2 | Faces: everyone's own face, looks by background, made as the game goes and changing with age; real photos kept | P1 | FC1 | Claude Code | done (code + tests) | owner 16 Dec: "distinct from every player and every race … generated as the game goes on … use all the nations and countries and territories and ethnic identities … players and coaches who alr have their real life pictures … shld keep their real life pictures". Builds from the id, one to one in layers of 98,838 (`FaceGen.structure`); 46 look profiles mixed for 250 countries and territories and 107 name pools (`faces/Looks.kt`); the rest of the face from the age (`FaceGen.person`); nothing saved, no migration; no drawn face and no editor for people with a photo (`FaceArt.editable`). `FaceLooksTest` (4, new), `ui.FacesTest` (8), `ui.FaceShotTest`: 13 tests passed on `ee44c3d`. facesjs has no logo maker: the generated logos stay. Not seen on a phone |
| CX2 | Farm follows the game: losers clearly behind in creep score unless the game was close | P1 | — | Claude Code (from 16 Dec, after Codex stopped) | done (code + tests) | owner 16 Dec: "losers shldnt be close farm to winners unless its a close game". `FarmDiagTest` splits games into thirds by how close they were. Full engine: after laning the team behind in gold gives up last hits (`MobaEngine.MAP_PRESSURE` 0.55, `MAP_CAP` 0.6, `MAP_EXP` 0.5). Quick model: creep score and gold split by closeness (`QuickSim.farmRate`, `FARM_SHARE` 0.656); its five MOBA tables measured again. Winners against losers, closest / middle / most one-sided third (200 games a game): MLBB −2 / +17 / +40 %, HoK −10 / +10 / +30 %, Wild Rift −10 / +8 / +32 %, LoL −3 / +6 / +22 %, Dota 2 −4 / +16 / +33 %. Round of 13 engine test classes (16 tests) passed in 10 min 17 s; `BoxScoreTest` now 1,500 games and `ItemsTest` 40 (noise). Remainders (HoK / Wild Rift close games, quick model less sharp) in KNOWN_ISSUES |
| CX3 | Full suite, docs, commit, push; build and send both APKs | P1 | CX1, CX2 | Claude Code | done (16 Dec: full suite on `285a5ae`, 262 tests, 26 skipped, 1 timing-only failure explained in `KNOWN_ISSUES.md`; both APKs from `e827e0f` sent) | owner 16 Dec: only Claude Code builds and sends APKs, with the owner's key (`AGENTS.md` §8) |
| CX4 | Open problems in `docs/KNOWN_ISSUES.md`, in priority order (academy build-up first) | P2 | CX3 | OpenAI Codex (prompt of 17 Dec, after NF1–NF5) | in progress | owner 16 Dec: "fix whatever issues". 17 Dec: SI1 (academy stand-ins) and RD1 (`RoleDeathsTest`) were fixed by Claude Code; season history now packs in batches of 800. Full suite interrupted. Measurements and remaining priorities are in `docs/KNOWN_ISSUES.md` and the current handover |
| CF1 | League awards per split: All-Pro first / second / third teams per league, Rookie, Coach and Most Improved awards | P2 | CX3 | Claude Code | done 17 Dec (see that batch) | existing awards (`mgmt/Career.kt`): per game a Season MVP, Rookie of the Year, one All-Pro team and the Worlds MVP; each league's Player of the Year; academy MVP, Rookie and Team of the Season; competition, stage and finals MVPs. Extend these; balance by position like `comp/FairAward.kt` |
| CF2 | Early-game and objective statistics (gold / XP / CS difference at 10 and 15 minutes, first blood / tower / objective rates, objective control, kill participation, damage share) with the usual Year / Split / League / Competition filters | P2 | CX3 | Claude Code | done 17 Dec (see that batch) | pack the new numbers (memory, `docs/DECISIONS.md`); respect box score retention |
| CF3 | Player contracts: buyout (release) clauses, signing and performance bonuses | P3 | CX3 | Claude Code | done 17 Dec (see that batch) | today a player under contract moves only for a fee the selling club accepts (`mgmt/Market.kt`), every signing pays a flat bonus of 5 % of the salary, and staff have release compensation (`Staffing.compensation`). Old saves get contracts without clauses |
| UI3 | Side-by-side Arena UI for cover and inner screens in both orientations | P1 | — | OpenAI Codex; merged and built by Claude Code | done (code + UI tests); owner to compare | `2712402` on `codex/ui3-arena`, merged by fast-forward to `35efa83` (17 Dec). Screen tests on `35efa83`: original 42/42, Arena 41/42 (link audit word "Tap", fixed; the Arena audit then passed). Four APKs (original and Arena, release and debug) built, checked and sent. [Screenshots](SESSIONS/2026-12-16-codex.md). The owner compares on the Find N5; keep both editions until then |

## Batch of 17 Dec 2026 (owner's requests)

The owner, 17 Dec 2026: "some players dont have a real name? … then next is to fix the farm problem in hok and wild
rift. and then implement the next features u suggested, all 5 of them."

| ID | Task | Priority | Depends on | Agent | Status | Notes |
| --- | --- | --- | --- | --- | --- | --- |
| NM1 | Real players and coaches shown with only their handle get a real-looking name | P1 | — | Claude Code | done (code + tests) | `mgmt/RealNames.kt`; `RealNamesTest` (2) with the save, face, name and link tests: 33 tests passed |
| CX5 | Honor of Kings and Wild Rift: close games' losers out-farm the winners | P1 | CX2 | Claude Code | done (measured) | lane towers lost count as map pressure in the two games (`MobaEngine.MAP_TOWER`, `TOWER_BY_TITLE` hok 0.16, wildrift 0.2). `FarmDiagTest`, 200 games a game, winners' creep score against the losers' by closeness thirds: HoK +1 / +10 / +32 % (was −10 / +10 / +30), Wild Rift −4 / +8 / +29 % (was −10 / +8 / +32); MLBB, LoL, Dota 2 unchanged. Round of 15 engine test classes (21 tests) passed |
| CF2 | Early-game and objective statistics | P1 | — | Claude Code | done (code + tests) | `sim/Early.kt` (packed per game in `GameRecord.early`, running totals after the stats), full engine marks (`MobaEngine`), quick model (`Early.quick`, its share of firsts matched to the full engines' from `EarlyStatsTest`'s probe, 120 games a game), match page line and Early game tab, team card, stats columns (`ui/EarlyUi.kt`, `ScreensData.earlyGroups`). `EarlyStatsTest` |
| CF1 | League awards per split | P1 | — | Claude Code | done (code + tests) | `mgmt/SplitAwards.kt`, league Awards tab (`ui/AwardsUi.kt`), news, legacy points (`Legacy.awardPts`), coach honours. `SplitAwardsTest` |
| CF4 | Crest maker for club logos | P2 | — | Claude Code | done (code + tests) | `ui/Crest.kt`, `ui/CrestEditor.kt` (Screen.Crest from the team page), `World.crests`. `ui.CrestTest` |
| CF5 | Faces through the years (player and coach pages, Hall of Fame) | P2 | — | Claude Code | done (code + tests) | `ui/FaceYears.kt` (PlayerYearsCard, StaffYearsCard, PeakChip); nothing saved. `ui.FaceYearsTest` |
| CF3 | Player contract clauses (buyouts, signing and performance bonuses) | P2 | — | Claude Code | done (code + tests) | `mgmt/Clauses.kt`, `Economy.valueWith`, `Market.payClause` / AI `payClauseAi`, contract dialog and Market Clause column; old contracts without clauses. `ContractClausesTest` |
| WS1 | Worlds: one extra place for the First Stand winner's region and one for the MSI winner's region (replaces MSI's two best regions) | P1 | — | Claude Code | done (code + tests) | owner 17 Dec. `winregion:<event>` entrant rule (`comp/Competitions.kt`: planners, `bonusLeagues`, `winnerLeague`, `afterFinish`); old rules kept for seasons already planned; format reviews' "winner" / "runner" switches now name the two places; region standing at reviews = international results + 0.2 × strength + 0.15 × prestige (`Formats.standing`). `QualificationTest` |
| CT1 | Career timeline: every club, academy and amateur side played for | P1 | — | Claude Code | done (code + tests) | owner 17 Dec (screenshots of BayMaxxx). Day stand-ins left no move: `mgmt/CareerRows.kt` adds stand-in rows from the season lines (old saves too); day stand-ins chosen from around the team (`Subs.standInFor`); database moves recorded (`Database.move`). `CareerRowsTest` (2) |
| LK1 | Names shown grey instead of links (all-star and select squads, and other name lists) | P1 | — | Claude Code | done (code + tests) | owner 17 Dec. Lists with known ids link by id (`ui/Links.kt` `PlayerNames`): team page lists, match preparation warning, academy prospects. `ui.NameLinksTest` (new: "13", "Viper", "Hope", "ON" on an all-star page are links and open the player) and `ui.LinkAuditTest` with `UEM_LINKS=1` on both editions |
| FIN1 | Full suite, docs, both editions' APKs (four), commit, push | P1 | all above | Claude Code | done | full suite 280 of 281 (the one failure is Dota 2 kill-order noise between worlds, `docs/SESSIONS/2026-12-17-claude-code.md`); build of 17 Dec in `docs/CHANGELOG.md` |

## Batch of 17 Dec 2026, evening (owner's requests)

The owner, 17 Dec 2026 (with screenshots of the South Korea and China national team pages): "when using the search
button, the game freezes and crashes. also the national team selections page only shows this season and season before?
can u keep for all seasons. also past roster in national team pages put all the players that were called up for each
yr, not just the final roster. after this, handover, in ur handover prompt just tell codex to rebuild the ui from
scratch and keep everything in the code and gameplay, dont hide anything. okay ill ask codex to rebuild the ui now, u
fix the dota 2 failure, the stand in failure and these new bugs".

| ID | Task | Priority | Depends on | Agent | Status | Notes |
| --- | --- | --- | --- | --- | --- | --- |
| UI4 | Rebuild the Arena interface and preserve the original | P1 | — | OpenAI Codex; merged and built by Claude Code | done (code + UI tests); owner to compare | `codex/ui4-studio` (code `129fac7`, tip `255a0c7`) merged into the working branch as `8475be3` (a plain merge; one conflict, `ui/SearchUi.kt`: Codex's layout kept with SR1's off-thread search inside it; `ui/TeamScreen.kt` merged by itself). After the merge the Arena screen tests ran 55 tests with 1 failure, `ui.NationalPagesTest` (a new test of this batch). It clicked the Roster tab by its text, and in Arena the click is on the tab itself. It now clicks the tab's tag (`5354b7c`) and passes in both editions. Codex's report: [UI4 report](SESSIONS/2026-12-17-codex.md). |
| SR1 | The global search freezes the game and crashes it | P1 | — | Claude Code | done (code + tests) | `0160904`. Crash: two results with the same kind, name and description (two free agents sharing a handle, name and nationality) gave the list a duplicate key. Freeze: every keystroke scanned the whole world on the main thread (21–113 ms on a fresh world, far more on a long career). Now the names are copied once per visit (7 ms), and they are normalised and ranked on a worker (2 ms a query). Rows are keyed by the record's id. The scoring is unchanged (checked over 246,829 name/query pairs). `ui.SearchTest` (2) |
| NS1 | National team squad selections: keep every season (the Year list showed only this season and the last) | P1 | — | Claude Code | done (code + tests) | `50cba88`. Squads older than two years were deleted. Now every squad is kept: at the season's end (and on load), years two or more back are packed into compressed packs per event and year (`model/Archive.kt` `SquadPack`, `World.squadArchive`, about 100 bytes a squad, 1.2 MB over 20 years). The Year list offers every season. Old saves keep what they still had (deleted squads cannot come back). `NationalHistoryTest` (2), `ui.NationalPagesTest`, `SaveFormatTest`; opt-in `SquadSizeProbeTest` |
| NP1 | National team past rosters: everyone called up in each year, not only the final squad | P1 | — | Claude Code | done (code + tests) | `50cba88`. `mgmt/NationalRosters.kt`: for national teams and all-star and select squads, each year's past roster lists every player called up, with how often they were named and how many events they played; their names are links (`ui/TeamScreen.kt` `TeamPastRosters`). `NationalHistoryTest`, `ui.NationalPagesTest` |
| SI1 | Academy teams short at a position keep one unsigned stand-in for most of a season | P1 | — | Claude Code | done (code + tests, measured) | `bd2c0e0`. Measured over 200 days of a LoL world (opt-in `AcademyStandInProbeTest`, `UEM_ACADSTAND=200`). There were 77 academy stand-ins in 2,056 academy appearances. Causes: short absences; a regular out while their back-up was needed at another position; and 16-year-olds as the only player of a position (LoL's minimum age is 17). A 15-year-old started league matches. Now, when nobody on its roster can take the seat for four weeks (`Subs.longGap`), an AI academy registers its own unregistered player first, or signs a young player of the position (`Academies.signCover`: old enough, under the senior bar, registered at once, with a news item). Empty positions are filled with players old enough to play, and a player under the game's minimum age never starts. The same world after the fix: 58 stand-ins, all for short absences (48 unavailable, 10 under age for a few days); no long gaps. `AcademyCoverTest`, `SubsTest` |
| RD1 | `RoleDeathsTest`: pool several worlds (Dota 2's kill order moves from world to world) | P2 | — | Claude Code | done (test) | `2e3b008`. The test pools three worlds (`roles`, `roles2`, `roles3`) with the same limits. Single worlds had ranged 0.94–1.22 (Dota 2) and 0.90–1.35 (HoK). In the full suite after the merge, pooled: Dota 2 9.36 against 9.28 kills a game (1.01), Honor of Kings 3.30 against 3.01 (1.10), MLBB 4.00 against 3.67 (1.09), LoL 3.65 against 3.29 (1.11), Wild Rift 4.02 against 3.24 (1.24). It takes 58 s instead of 17 s |
| FIN2 | Merge UI4 when Codex is done, tests, four APKs, docs, push | P1 | all above | Claude Code | done | `codex/ui4-studio` (`255a0c7`) merged with a plain merge (`8475be3`; one conflict, `ui/SearchUi.kt`: Codex's layout kept, SR1's off-thread index and ranking inside it). Arena's screen tests: one new test clicked a tab by its text, fixed in `5354b7c`, then passed. Full suite on `5354b7c` with `UEM_LINKS=1`: 168 classes, 295 tests, 28 skipped, 0 failures (79 min); link audits clean in both editions. Four APKs built from `5354b7c`, signed with the usual key, checked and sent (`docs/CHANGELOG.md`) |

## Next batch (the owner, 17 Dec 2026: for Codex after UI4)

The owner, 17 Dec 2026: "write a handover prompt for codex to continue after its ui rebuild. in the prompt, add the
5 next features to add and whatever other issues there still are". The original brief is in the handover at 6316f76.

| ID | Task | Priority | Depends on | Agent | Status | Notes |
| --- | --- | --- | --- | --- | --- | --- |
| NF1 | Region standings page: each region's international results, strength, prestige and the standing the format reviews use; its places at First Stand, MSI and Worlds; regions close to gaining or losing a place | P1 | — | OpenAI Codex | done (both editions verified, awaiting merge) | `comp/Formats.kt` `standing`; WS1's places for the First Stand and MSI winners' regions |
| NF2 | Opponent early-game scouting in Prepare for Match (MOBAs) | P1 | — | OpenAI Codex | done (both editions verified, awaiting merge) | `ui/PrepareUi.kt`; data from `sim/Early.kt` (`GameRecord.early`, running totals) |
| NF3 | Player milestones (career kills, games, wins, titles, seasons) with news, social posts and a section on the player page | P2 | — | OpenAI Codex | done (both editions verified, awaiting merge) | News.milestonePlayer defaults to −1. Only simulated seasons count |
| NF4 | Form chart: this season's rating game by game on the player page | P2 | — | OpenAI Codex | done (both editions verified, awaiting merge) | this season's box scores (`GameRecord.lines[].rating`, weekly pages, `BoxRetention`), read off the main thread |
| NF5 | Transfer-window planner: keep, promote or sign side by side by position | P2 | — | OpenAI Codex | done (both editions verified, awaiting merge) | `docs/ROADMAP.md`; chemistry, import limits, salary cap, contract ends, release clauses (`mgmt/Clauses.kt`), cash forecast; a preview never bids or changes anything |

## 18 Dec · Owner approved all four follow-ups

| ID | Task | Agent | Status |
| --- | --- | --- | --- |
| NF6 | Patch impact report | Codex | verified in both editions, awaiting merge |
| NF7 | Fearless pool planner | Codex | verified in both editions, awaiting merge |
| NF8 | Lane and shooter partnerships | Codex | verified in both editions, awaiting merge |
| NF9 | Championship skins | Codex | verified in both editions, awaiting merge |

## 18 Dec · Career centre and club decisions

Codex on `codex/next-features`. Shared by Original and Arena. See [mechanics](GAME_MECHANICS.md) for calculations and [session checks](SESSIONS/2026-12-18-codex.md) for exact coverage.

| ID | Change | Scope |
| --- | --- | --- |
| NF10 | Bidding wars | Delays, rivals, raise, deadline, projected replacements and vacancy news |
| NF11 | Academy class tracking | First recorded intake and subsequent senior games, moves, national games, trophies and fees |
| NF12 | Qualification | Active round robins, sweep scenarios, strict win bounds, actual qualification paths |
| NF13 | Transfer review | Two-season grades and retained 6/12/24-month figures |
| NF14 | Roster eras | Retained unchanged runs, title and Worlds dynasties, Golden Road |
| NF15 | Career turns | Recoveries, declines, late peaks, transfer bounces and comeback award |
| NF16 | Coefficients | Weighted international placements by season |
| NF17 | Big games | Regular, knockout, elimination and finals ratings |
| NF18 | Finals | Team conversion and streaks |
| NF19 | Upsets | Pre-series expectation saved going forward |
| NF20 | Predictions | Field Elo shares and recent form |
| NF21 | Championship sets | Major wins, same-season sweep and Worlds |
| NF22 | Ranking history | Season-end Elo ranks and peak |
| NF23 | Rivalries | International meetings by club and region |
| NF24 | Deal terms | Sale rights and AI loan purchase option |
| NF25 | Succession | Coverage, age, expiry, shortlist |
| NF28 | Ownership | Capital and cross-title ownership groups with separate accounts |
| NF29 | Sponsor competition | Rival proposal and settlement |
| NF30 | Coach philosophies | Strongest attribute affects staff contribution |
| NF31 | Bootcamps | Foreign hosts, additional practice, grants and AI invitations for development teams |
| All titles | Game analysis | Seven reports, subject to replay retention |
| Long careers | Immersion | Archives, player stories, former teammates, dream teams, second careers, games alerts, manager tenures |
| CX4 | Memory | Smaller transient rating cache. Long-term growth remains open |

At 402e5d9, Original passed 92/92 and Arena passed 92/92 (70 + 22 in separate runs), zero skipped. Both link audits were clean. The release clause headline regression was fixed and the national roster test passed on rerun. HeapSoakTest at b1e2ce5 passed 720 days at 448 MB, ending at 208 MB live. NF26 and NF27 excluded.

## Optional squad decisions · 19 Dec

| ID | Feature | Status | Where to check |
| --- | --- | --- | --- |
| NF33 | Transfer rumours | done (code + tests) | Agora and Chirp → Rumours during a transfer window |
| NF35 | Player preferences | done (code + tests) | Player → Ambitions, club fit |
| NF38 | Position training | done (code + tests) | Development & mentoring and Career |
| NF39 | Veteran decisions | done (code + tests) | Career, news and season rollover |
| NF40 | Captain and shotcaller | done (code + tests) | Squad → Lineup → Team leaders |

At a5d3968 both editions passed 86/86 each (74 UI, save and management checks plus 12 engine checks), zero skipped. Both link audits reported zero untappable names and zero squeezed labels. Awaiting integration and signing by Claude Code.

## Simulation stops and stories · 19 Dec

Done in both editions. Both Original and Arena passed 94/94 selected tests each at 49c8ff6 (82 UI, management and save checks plus 12 engine checks). No skips. Both link audits found zero untappable names and zero squeezed labels. Full unfiltered suite, device, emulator and APK builds not run for this batch.

- **Choose simulation stops beside Continue**. Sim until… lets a manager select bids, contract warnings, starter injuries, matches and window dates. Spectators can choose window dates and followed matches when enabled. The first selected event pauses a normal run with a reason. Limit 366 days. Existing dates and long runs remain available.

- **Publish weekly recaps and transfer deadline coverage**. News and social media share Monday recaps of managed and followed clubs. Spectators without favourites see a weekly leader per game with results. Agora and Chirp include a Deadline day filter for live bids in the last two days and completed deadline moves. Reads use the weekly worker and the background feed.

- **Open championship memories from trophy cabinets**. Completed competitions show the champion, final score, deciding lineup, participants and MVPs. Read retained box scores off the main thread. When missing, identify tournament participants separately and keep the result. Old saves and standings-only events work without an inferred lineup.

- **Show earned reputation and tell player stories on social media**. Player Overview explains Rising Star, Veteran, Club Legend and Big Game Player from recorded achievements. Agora and Chirp report reunions and actual returns using club records. End-of-career tributes count simulated games, wins, titles and MVPs and exclude season breaks.

- **Compare league expectations with actual results in news and social feeds**. League and challenger fields are ranked by Elo before their opening matches. The original articles keep that order. Reviews compare final places, highlighting surprise climbs. No retrospective predictions.

## Selected features · 19–20 Dec

Code for the 78 selected IDs is on `codex/next-features` through cc6c6b4. NF57 and NF71 remain excluded. See the [feature list](FEATURE_IDEAS.md) and [20 Dec checks](SESSIONS/2026-12-20-codex.md) for scope and limitations.

21 Dec · NF61 ProgressionTest and AudienceTest passed on both editions. AiArtTest also passed with the required Java module access. Reduced the HoK quick simulation strength factor from 1.15 to 0.90 after measuring four worlds. The worst gap fell from 6.18 to 3.86 percentage points in the probe. Default HoK results rounded to 59% full vs 62% quick after the change.

21 Dec · At 83482db both editions passed 80/80 targeted JUnit checks, including all three previously failing cases. Both link audits found zero untappable names and zero squeezed labels. The later full Original run passed at 0dc9cf8. [Tests and build handoff](SESSIONS/2026-12-21-codex.md).

Both editions passed the expanded LinkAuditTest at 84cec17 with UEM_LINKS=1, zero untappable names and zero squeezed labels. Both passed 20/20 engine and 4/4 integration checks. Arena passed 158/158 selected checks. Original passed 157/158 before the audit fix. Both expanded screenshot runs passed. The unfiltered Original Gradle run was interrupted during MentorTest. An independent JUnit run of all 241 compiled Original test classes recorded 359 passes, 28 assumption skips and three failures. See the [21 Dec session](SESSIONS/2026-12-21-codex.md) for diagnosis and retests. No device or APK checks by Codex. See the [session report](SESSIONS/2026-12-20-codex.md).

- **NF61 Track national audiences alongside global popularity**. Region standings shows the worldwide and national audience against the starting level. Hosted events and finishes affect the annual local change. Combined interest (65–155%) scales media income, youth intake quality and the likelihood of AI academy investment.

- **NF62–64 Add competing bids, cash crises and division sales**. Club projects offers one optional bid at season close. Successful AI owners price new franchise places and distressed divisions using results, cash and national demand. Two losing seasons below 1380 Elo can prompt a multi-game exit. Repeated deficits can cost a sponsor, list a reserve and force an AI sale. A failed standalone AI operator can close after eight shortfalls. Its division continues under an independent operator. User ownership stays voluntary.

- **NF65 Link international hosting to crowds and travel**. The existing city bid system uses national audience trends. Attendance is fixed at opening from venue size, prestige, local interest and appeal. Home support adds up to three morale points. Travelling adds one or three fatigue once per event.

- **NF66 Stagger transfer openings and regional competition starts**. Three groups open on 23–25 November and 25–27 May, by game and region. Shared deadlines apply to cross-border bids. Regional standings list dates. Domestic starts and qualifiers vary within existing formats. Original passed all seven NF61–65 and save regression tests.

- **NF67 Track evolving club rivalries in match preparation and history**. Finals, upsets, local series and moves between rivals add tension. The career report weighs the selected year and three previous seasons. No new saved fields.

- **NF68 Pass coaching philosophies down championship benches**. At season close, younger assistants and analysts present for a title inherit the head coach’s school and two skill points once. Staff pages link mentors and their students. Original NF61–67 regression run passed 11/11.

- **NF69 Let eligible free agents move between related esports**. Each winter up to one unsigned 18–26 year old per destination can change games within the same genre. Input skills, ability, commitments and availability gate moves. Old skills and match history are kept. New game proficiency grows through the regular match system. Player career pages and news show moves.

- **NF70 Separate top-league and international reputation**. Club history, player awards and coach profiles show two placement scores, titles and top-two finishes from this career. A player must play and a coach must hold the job at the finish. Reports run off the main thread. No new saved records.

- **NF51–52 Save tactical playbooks and prepare draft priorities**. Prepare for Match offers three optional systems per division. Save the regular or experimental starters, plan emphasis, style, veto map and MOBA priorities. Auto-drafting checks counters, first choice, flex and fallback, respecting bans and locks. Live manual drafting remains available. Match-day eligibility takes precedence.

- **NF53 Schedule experimental blocks on the weekly practice calendar**. Training and team scrims let managers book an extra practice block on the next four practice days. Choose a partner, regular lineup or saved system, and a chemistry, draft, style or map focus. A booked reserve trains in place of the starter. If a lineup or map becomes unavailable, the game cancels with news.

- **NF54–55 Rehearse private tactics and adapt to past opponents**. Private pick and style sessions can add 0.3% and 0.2% to game-one form. Public use or the next practice patch ends the advantage. Coaches study the highest-rated pick or last lost map from a recent loss before rematches.

- **NF56 Explain losses using retained match evidence**. Both Analysis tabs now include a loss review with player links, unusual draft assignments, economy and objective gaps. MOBA positioning uses the last replay sample before each death. Missing evidence is skipped. These are prompts to investigate, not claims of causation.

- **NF58 Adjust between-game confidence by performance and experience**. On top of existing score momentum, previous-game ratings below 0.70 can depress confidence. Experienced players recover up to 60% of the penalty. Strong winning performances can add a small boost. Deriving this from the previous game keeps undo and resume consistent.

- **NF59–60 Automate starting rotations and conditional substitutions**. Opt in under Prepare for Match. Bracket games, a 150 Elo advantage and event type can select starters from a saved system. A series-specific lineup overrides rotation. Set one substitution rule per series based on score, rating, prior enemy pick or upcoming map. Existing bench and import checks still apply.

- **NF41 Fund independent partner clubs for a season**. Club projects offers optional one-season partnerships with independent lower-tier and amateur clubs. A 12,000 grant goes into the partner ledger. Both clubs build chemistry and the professional side gets recurring scouting reports.

- **NF42 Hold regional and international youth scouting trials**. Every April, unsigned players aged 15–20 contest individual position tournaments. Three skill tests decide the podium. Regional winners advance to an international final. Results appear in Club projects, raise scouting knowledge and generate news. These are individual skills events, separate from official fixtures.

- **NF43–44 Pay training clubs and rank academy graduates**. The last recorded amateur trainer receives a 1,500 development grant on the first market signing and 2% from a seller on fees of at least 100,000. The annual Club projects rankings credit the last academy before the first recorded senior season using current ownership, with linked players and clubs.

- **NF45 Turn top unsigned ladder runs into competing offers**. Up to three standout unsigned players per game earn followers each week. A personal equipment deal starts at 1,000. When a routine AI bid arrives, eligible clubs with a vacancy may compete on salary and reputation. Emergency cover keeps its existing rules. See the player solo queue card.

- **NF46 Send scouts on paid assignments**. In Club projects choose a game, location, league or event and position. Pay 1,500, 4,500 or 9,000 for seven, fourteen or twenty-eight days. A background search returns up to three, six or nine names and a completion message.

- **NF47 Show ranked peaks and professional challenges**. The player ladder card reads retained historical server ranks in the background and shows the current character pool. Top unsigned players play separate weekly individual challenges against professionals on the same server and role. Wins over opponents 100 points higher draw scouting attention.

- **NF48 Run junior national championships**. In July up to eight complete national squads per age group play a best-of-three round robin. Selection uses primary nationality and role strength. U18 and U21 events use a separate ratings model. Camps raise game familiarity. Club projects shows standings, results and squads.

- **NF49 Grow national talent pipelines**. Domestic leagues, international finishes, junior standings and academy investment influence initial youth ability, capped at +2.5 with 20% yearly decay. Nationality selection is unchanged.

- **NF50 Fund dedicated academy facilities**. In Club projects, Youth development shows regional pipelines and individual academy budgets. Each 15,000 allocation buys a level of coaching, training, accommodation or recruitment. Effects cover development, daily recovery, youth intake and regional investment.

- **NF66 Use the catalogue identifier for Wild Rift calendar offsets**. The calendar used an unrecognised abbreviation. Use wildrift to put it in the intended group with Dota and CS2. Added an explicit Korean Wild Rift date assertion. Earlier Original runs passed 13/13 through NF55 and 21/21 through NF44 including CircuitTest.

- **NF72–74 Plan division spending and track annual values**. Finances offers annual targets for each active division and academy, including staff and per-game scouting. These are warnings, not hard spending limits. Project three to five full seasons with wage, sponsor renewal and prize assumptions. Season-close valuations use Elo, reputation, interest, player values and cash.

- **NF75 Offer exclusive equipment, apparel and venue deals**. Two-season partnerships use the existing sponsorship ledger. Industry exclusivity prevents conflicting offers. Apparel raises merchandise income by 8% and venue naming requires an existing venue.

- **NF76 Grow personal streaming audiences and hire retired creators**. Streaming policy and player appeal grow a following during active careers. Hire retired players with 1,000 followers through the Career tab. The existing creator system pays fees, earns ad revenue, updates audiences and links back to the person.

- **NF77–78 Give supporters expectations and let managers choose an identity**. Business lets managers commit to an existing organisational strategy or domestic talent once a season. Fan response depends on recent results, academy promotions, signing costs and sales of long-serving players. Latest feedback links to the player.

- **NF79–82 Honour club legends and archive standout matches**. Career centre adds status by club, seasonal trophy cabinets with finals, MVPs and commemorative designs, plus a stakes and comeback ranking. Retiring an eligible handle reserves it in the organisation editor. Existing people and other organisations keep their names. Current followers proxy supporter sentiment.

- **NF83–84 Compare historical rosters in a sandbox exhibition**. Compare eras in Career centre uses archived team Elo and the most-used rated players on each closing roster. An independent best of five runs a rating-based simulation with a local seed and no world mutations. No reconstructed tactical replays.

- **NF85–88 Track records, generational peaks, museum entries and career challenges**. Career Centre reads existing stats, transfer records, league archives and streaks on demand. Optional challenges use recorded evidence.

- **NF89–90 Recognise manager specialties and rank recorded tenures**. Career Centre compares managers by dated spells. Club wins and academy promotions build reputation for job and wage negotiations.

- **NF91–93 Set League signature picks, first clears and side lanes**. Prepare for Match → Match calls. Highest mastery from 85 is a signature. Auto drafts can prioritise it within legal candidates. First clear, gank priority, side assignments and objective appetite affect full simulations. Quick matches have no pathing.

- **NF94–96 Prepare MLBB compositions and track contested Retributions**. AI coaches share two-season regional first clears. Match calls can favour jungle income, a support mid or a mage gold laner. Full games record actual Turtle and Lord challengers, defenders in range, wins and steals.

- **NF97–100 Plan mobile rotations and reward restricted hero picks**. HoK learns heroes 50% faster after the opener in restricted series. HoK and Wild Rift can coordinate mid and support roams with lane and objective pressure. Wild Rift early or scaling focus guides the draft.

- **Link match sides, gold comparisons and neutral objectives**. Team names on match cards now lead to the actual team. An objective opens the library for the correct game, including spawn timing for objectives without variants. The previous Arena run passed 117 of 118 checks, with eight findings in LinkAuditTest. The earlier Original compile overlapped edits and failed.

- **NF101–104 Add Dota captain drafts and economy calls**. Match calls can use captain leadership or prefer flex heroes. In full games choose shared wave priority by position, damage or counter builds, buyback reserves, Roshan emphasis, smoke approach and high ground risk. Smoke is a timed approach that breaks on contact.

- **NF105–108 Set Valorant map starters and coordinate rounds**. Set map-specific roles and agents, execute or split, stack a site or play for the retake, choose spending and ultimate use. Available substitutes must meet the existing bench and import rules. Assigned agent experience grows 50% faster.

- **NF109–112 Add CS2 veto, round calls and utility records**. Review starters’ map pools and set veto strategy, site plan, mid-round timing, AWP role and force-buy preference. Full CS2 games track blinds, flash assists and utility damage for the actual thrower.

- **NF113–114 Pack transfer history and read selected seasons on demand**. The transfer log pools repeated move types and packs IDs, dates and fees into season runs. The Transfers page reads the chosen season off the UI thread. Existing news, squads, leagues, stats and box scores keep their own archives. Whole-career heap savings remain unmeasured.

- **NF115–116 Watch record streaks and important fixtures and estimate run times**. Sim until can stop on a new club series win record from three wins, or before a bracket or international match. Fixed-duration runs estimate time remaining after three days in the app and notification. Event and endless runs have no predictable finish.

- **NF117 Keep three previous saves and recover a separate copy**. Title screen → Backups lists earlier save times and the last integrity report. Existing CRC and world checks still apply. Automatic recovery tries older copies if needed. Manual recovery uses a fresh slot and the available weekly box-score pages, which still follow the career retention policy. Allow disk space for two more saves.

- **NF118 My dashboard**. Manager and spectator home pages support widgets and favourite shortcuts. World.dashboard defaults to an empty list for old careers. Original passed 129/129 at 6b1f899 with a clean link audit and 25/25 focused checks at ce65c2a.

- **NF119 Universal comparison**. More → Compare shows two selections from the same category and links to the detailed player comparison. Runs off the UI thread.

- **NF120 Player filters and alerts**. Save searches by name, game, position, contract status, age, nationality, ability and salary. Optional weekly inbox alerts show entrants. World.directoryWatches defaults empty. Directory shows up to 400 players and recent alerts link the first 20.

## Backlog (asked for earlier, still open)

| ID | Task | Priority | Notes |
| --- | --- | --- | --- |
| KI-academy | Academy players who outgrow every senior of their position build up between windows | P1 | recommended next task (`docs/HANDOVER.md` §3); `docs/KNOWN_ISSUES.md` |
| KI-farm | Winners' side lanes pushed between objectives (farm gap in mobile MOBAs) | — | resolved by CX2 (16 Dec): the team behind in gold gives up last hits after laning (`MobaEngine.MAP_PRESSURE`) |
| KI-qtables | Re-measure the quick model's tables (kill shares from 10 Dec) | P3 | the five MOBAs re-measured on 16 Dec after CX2 (`UEM_QTABLE=200 UEM_TITLES=mlbb,wildrift,hok,lol,dota2 …QuickTableProbeTest`); VALORANT and CS2 tables older; keep `HAND_K` references |
| KI-lollength | LoL league games average 39 minutes on the full engine (pro about 32) | P3 | seen in `ItemProbeTest`, not investigated |
| KI-device | Profile on a real phone (Settings → Tools → Performance log) | P3 | needs the owner's recording |
