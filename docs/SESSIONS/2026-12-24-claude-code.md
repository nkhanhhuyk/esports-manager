# Session report: Claude Code, 24 Dec 2026

Agent: Claude Code (cloud session). Branch `claude/ultimate-esports-manager-et6ogw`. Continues `2026-12-23-claude-code.md`.

## Asked for

"okay continue checking and fixing bugs and then start on the new features u suggested", with the performance log of the owner's
Find N5 (a new career, 298 days, Arena edition of the second build of 23 Dec). The five features are listed in
`docs/TASK_BOARD.md` (24 Dec table).

## Done

### The performance log (`5458b15`)

| What the phone showed | Cause | Now |
| --- | --- | --- |
| Season end 22 Nov 2027: 15.4 s, 9.45 s of it in "season end: box scores" | every stored box score was read again on the main thread to look for old 2D replays | the world knows which pages may hold one; pages are read and written on other threads |
| Mondays 2.4 s on average; box score paging up to 1,197 ms, mentoring up to 883 ms, solo queue 291 ms | work repeated for every club and player; pages written on the main thread | worked out once a day; long steps run in parts (`core/Pace.kt`) |
| "match results" up to 1,127 ms, "events starting" 371, "circuits" 375, "development" 168 | one long step each | parts with pauses |

Checked: four careers play on identically with the old and the new code (`SameWorldProbe`: over a season's end day by day,
42 and 28 days of the season, the first 14 days of a new career); `StepTimesProbe` before and after (spring, 62 days: 26.0 s →
15.8 s on the main thread); 37 test classes that touch the changed code, all passed.

### The five features

| Feature | What was built | Checked with |
| --- | --- | --- |
| Run an amateur club | "Amateur clubs" in a new career and among the job offers; its division is played for real; agreements for an allowance; budget, objectives and events of an amateur club; the way up (Amateur Championship, promotion series, league by league) and down | `AmateurJobTest`, `ui.AmateurClubPagesTest`; four careers of three seasons (SK Telecom T1, Sharks, Eldoret Union, RRQ O2) without a fault |
| New leagues in running careers | the leagues of 23 Dec join once, in the step "new leagues" of the season change, with clubs, players, staff and second teams | `MoreLeaguesTest`; the owner-like career of 22 Dec: 57 → 122 leagues, 973 teams, 4,358 players, no fault |
| Lineup fit | sorting and a "fit" column in the transfer list, scouting, shortlists, planner; a card on the player's page | `LineupFitTest` |
| AI clubs sign for synergy | the value of a signing includes what it does for the lineup; news name the skill | gaps per top-league lineup on 1 May of the next season 1.12 → 0.86 on the same career |
| National open cups | a cup in each country with professional clubs, 1–21 December; page, bracket, past winners, news, prize money | `OpenCupTest`: 219 cups in a December, 52 won matches of amateur clubs against professional ones in about 1,000; `ui.OpenCupPagesTest` |
| … and their pages by year (added in the evening) | the page of any other competition: bracket, box scores, statistics, places, awards | `AmateurBooksTest.aNationalCupOpensAsItWasPlayed`: seven cups of all sizes at the draw, half-way, at the end and a year later; pictures of the KeSPA Cup, the Demacia Cup and France's |

Found on the way: the synergy formula of 22 Dec saw three or four gaps in almost every lineup (now measured against what lineups
usually have); a roster could hold a player twice after a call-up; about 45 real clubs had a random home country
(`gen/ClubHomes.kt`; national leagues and cups made it visible); the board hardly noticed a relegation, because it compared the place
with the club's rating at the end of the season instead of its objective at the start; the user's own second-league club could never
be relegated to the amateur circuit.

The clubs' countries were looked up on loltv.gg, ensigame.com, rdy.gg, ggscore.com and gosugamers.net (search results; no
Liquipedia, Fandom, Leaguepedia or Wikimedia page).

## The owner's second message of 24 December

Nine screenshots and a list of wishes; the full text's tasks are QG1–QG8 in `docs/TASK_BOARD.md`.

| Wish | What was built | Checked with |
| --- | --- | --- |
| Results, tables, box scores and awards of amateur competitions, year by year | a competition page for every national league (each division), continental final and the world final: table or bracket, every match with its box score, statistics, placements, champions by year, awards and All-Pro teams; players and clubs of those matches have pages | `AmateurBooksTest`, `ui.AmateurPagesTest`; a career played to July 2027 and looked at page by page (243 leagues, 90 matches in a league of ten, 121 in Asia's finals) |
| Format of the amateur competitions ("maybe no playoffs and just a league? idk u decide") | a league: home and away, best of three, every Monday from February to June, no playoffs; the champions meet in continental finals with groups and a bracket (the final best of five), the best of them in the world final in August | `AmateurTest`, `AmateurBooksTest` |
| Logos of the past teams, downloadable | 1,093 of 1,747 (it was 196) | `PastLogosTest`, `ui.LogoGroundTest`; every new link answered |
| Team pages, pictures of players, nations | amateur club pages like professional ones; a club's own score in cup lines; a national team without a squad shows no ratings and pay; faces there from the first list on; flags and countries are links | `ui.NationLinksTest`, `ui.AmateurClubPagesTest`, pictures of the pages |
| Contracts end on 31 December, first window from 1 January to the day before split 1, second window 1–30 June | the season change split into its November and January halves; terms for the new year; windows per region | `SeasonTurnTest`, `RegionalCalendarTest`, `EcosystemHarnessTest`; as many moves as before (winter 1,566 → 1,572) |
| An OP tier | `mgmt/Overpowered.kt` | `OpTierTest`: over 90 patches a game none on 25–45 %, four or more on 2–7 %, 0.9 to 1.3 on average; nerfed in about nine of ten of the next bigger patches |
| Scrims: more strategies, more partners | `mgmt/Scrims.kt` | `ScrimVarietyTest`: own strategy in 41–45 % of the games (it was 78 %), 30 partners in 72 blocks (it was 19) |

Found and fixed on the way: a rebuilt league listed every match twice; a cup defeat was written with the winner's score first; the KeSPA Cup of
December 2026 stood under 2027 in the trophy cabinet; the heading "Indonesia · 45 places" above the champions of 45 countries.

Then a second look at everything (pictures of every page in December, counts over played careers, the tests that cover the changed parts):

| Found | Put right |
| --- | --- |
| "Picked or banned in 1xx %" of an overpowered hero: archived patches count games from the 40 most played characters only, and in VALORANT both teams may play the same agent | the most seen character's count is the least number of games; where both teams may play a character it says "played by 84 % of the teams" |
| Wild Rift had 1.8 overpowered heroes a patch in a played career: those that stayed came on top of the new ones | they count among the few; 0.8–1.2 on average in every game |
| 992 of a new career's "1,108 moves" were second teams being filled on its first day | the list starts empty (`gen/WorldGen.create`) |
| A one-season sponsor or content creator signed in December left on 1 January, as the old season counted as the first | `Market.firstSeason` for every deal that counts in seasons |
| Hanwha Life at strength 45 in December: an injured starter's place stayed empty until the next match | filled every day (`Extras.lineupParts`) |
| A support as the mid laner on a team page while a better mid sat on the bench: 161 of 376 League clubs showed another lineup than their coach would pick, 137 of them because a roster change only counted at the next match | `Extras.lineupParts` at the end of every day, `GameVm.edit` at once for your clubs |
| An amateur or student was a "Free agent" on their own page and in the search, and their club listed them as a former player (they are on its roster without a contract) | `Amateur.homes`: who plays where without a contract; used by the player page, the search and the club's history |
| The staff tab of a national team said "No staff (coaching level 55)" with what nobody adds | the coaches named with its last squad (`NationalCoaches` in `ui/TeamScreen.kt`) |
| Mentoring, ambitions and scrim results held a Monday for 0.1 to 0.2 s each | in parts like the other long steps: the longest block of a December Monday is 0.08 s (it was 0.23 s, both on a busy machine) |
| A photo that failed to load twice stayed away while its list was open (the second half of "player pictures dont show up until i tap into the player page") | `Pic` asks again after 3, 12 and 40 seconds, unless the picture does not exist (`ui/Pics.kt`, `PictureRetryTest`) |
| League of Legends photos are files of 410 KB (the middle one of 748), 5 loaded at a time: a team page needed several MB before its photos were there | small copies of about 10 KB in the picture's own shape through the image proxy that VALORANT's photos already use, the original as the second address (`Pics.display`, `Pics.other`); every one of the links was loaded once this way. A protected host's "no" at its own address no longer ends the asking while the proxy is only busy |
| 205 League players had a stand-in for a photo: a dark silhouette under names like `placeholder`, `download`, `darkimage`, `Dammy`, sometimes under the player's own name, and once an invisible one. Five teams wore the site's own icon | links taken out, found by name and by comparing the files; the scripts skip them (`STAND_IN`), `PastLogosTest.nobodyHasAStandInForAPicture` |
| Seven clubs shared an organisation with a namesake of another game (Dota 2's Team Nemesis with Counter-Strike's Nemesis, …); two Dota 2 teams from China and the Philippines played in the European league, because the data guess a region from the servers of the last matches | `WorldGen.namesake`, `DOTA_ABROAD`; older careers: `ClubHomes.apart` |
| An amateur club's page showed the league table but none of its own matches; the schedule said "Nothing scheduled yet" although the cup was drawn; a cup was "in progress" days before its first match; in January the season menu of a club's matches said 2027 over an empty list | `ClubMatches` in `ui/BookUi.kt`, `CupView.drawn`, `statusLabel`, `TeamSchedule`; ui.AmateurPagesTest, ui.OpenCupPagesTest |
| The daily look at the lineups only knew of rosters marked as changed; loans, trades and refills of amateur clubs were not (2 January 2028: 24 of 439 League clubs up to 5 points weaker on their page than they are; Samsung White without a support) | `Extras.lineupToday` compares the roster itself (`Team.squadSig`): 4 left, by form and fatigue only; SubsTest |
| "national team of *R1" on the page of a league's Rivalry Cup selection | `ui/TeamScreen.kt` |
| 1 January and 2 January still had blocks of 0.13–0.24 s (calendar, league rules, contracts, refilling the university clubs; three times that on a phone) | `Season.planParts`, `Market.seasonEndParts`, `Circuits.dailyParts`, own steps for each game's amateur calendar; the career plays out the same (SameWorldProbe) |
| "Group A · roun": the stage's name cut after 14 letters in match lists | `FixtureRow` shows it whole, on two lines |
| 117 amateur clubs had more than 50,000 supporters and the money of a professional club (Rascal Jester 570,000; the usual amateur club has 1,500 to 7,000): the organisations of the history file were drawn like professional ones | `PastTeams.modest`, in new careers and once in running ones; PastTeamsTest |
| The Squad page promised an amateur or second-division club's new academy a place in a professional second league, or said that Korea has no Challengers league (founded, it is a development squad: only a top league's club has a place for a second team) | `Academies.newLeague`/`noLeague`, used by the page and by the founding; AcademiesTest |
| `ui.OpenPageTest` took your club's cup matches in December for the league's first ones | it waits for league matches |
| Schedule, "All teams of a game": every day of the calendar said "WWW" (each match has a winner among all teams); two followed teams that met counted as one win | the number of the day's matches; "WL" for two followed teams (`dayMark`, DashboardTest) |
| The match page of a round played before you took over an amateur club said "Box scores are not available … kept for every match from now on" | "This round was played before you took over the club: only its result was kept." |
| Page tests that failed only in the Arena layout (a card below the screen's edge) or only after another class in the same process (a shared world whose box scores were emptied) | AmateurPagesTest scrolls; ScreenshotWideTest makes its world again |
| Development tab, "Playing time … 30 of 12 games": a player's games were compared with the club's series, so one game in three was "a regular" and only those who never played were short of games | `Growth.ctx` counts the season's games (`PlayingTimeTest`) |
| A career begun on 31 December 2026: "transfer recorded twice" on 1 January 2028. A second-division club had dropped to the amateur leagues, its academy went on, promoted a player, saw them released with the club and signed them again. 28 such academies after two seasons | `Academies.close`/`giveUp`: the academy of a club run by the game closes with its last league; yours stays and has a "Close the academy" of its own (`AcademiesTest`); academies sign their new players after the clubs have changed leagues |
| Match preview: "They usually leaves …", win chances that added up to 99 %, form written in the opposite order to the line above | `ui/MatchScreen.kt`, `mgmt/Scouting.kt` |
| Player page: one input proficiency was 79 on one tab and 64 on another; the page explained a formula; "67278 followers"; "Seasons left 0" | `ui/PlayerScreen.kt` |
| Texts between cards touched the screen's edge on seven pages; percentages were cut instead of rounded on six | `Aside` in `ui/Common.kt`; rounding |
| 800 creeps in 53 minutes (`EngineSanityTest`) | `MobaEngine.farmReach` falls faster above the usual rate and counts for jungle camps too |
| The abilities of a new agent ("Q: Flare; E: Blaze Wall") opened players of that name | `Links.BROUGHT`: what a patch brings names nobody |
| League junglers and top laners took 13 to 15 of the first 20 places by KDA in four of ten worlds, old code too | `MobaEngine.DEATH_CAL`: junglers 1.08 → 1.15, mid 0.84 → 0.80, bot 0.66 → 0.61; the quick model's death shares measured again |
| A patch's strategy values, multipliers around 1, were shown as "+1.1" | "10 % stronger than usual" |
| `DraftAdaptTest` failed for League: over eight rounds the effect of a club's memory on its bans (about 10 points) has a standard error of 4 | 20 rounds, more bans in each game and at least 5 points over the three together |
| A page of an amateur season or cup said "coach comms not allowed" whatever the game's rule was that year | the rule of the time, from the patch notes (`PatchState.comms`) |
| "MATCH TOMORROW" pushed the date out of the top bar on every page with a back button | `BarDate` in `ui/App.kt`: the date has priority, the label is shortened or left out |
| T1 played a support as top laner in February 2028 with a much better top laner in the academy: the support had been called up in July, the regular came back, nobody decided and the call-up went on | an undecided call-up ends after 14 days (`Academies.callUpsDaily`, `SubsTest`) |
| Page of a league's all-star or Rivalry Cup team between events: "an amateur would be called up" at all five positions (it looked for players of a nation called "*1") | `AllStars.today`: the choice an event would make today |
| A club relegated to the amateur leagues: "Payroll $440K" (the salaries of contracts that had ended) and 16 staff on $150K | `Economy.wages` counts contracts; `Staffing.trim`: rival clubs keep the head coach, as yours already did; older careers at the next New Year |
| "Form -0.0", "+0 a game" | `core.signedAs`: what rounds to nothing has no sign |
| "Roster (4) — 5 starters" | the number of starters there are |
| "with a eco buy", "missing a Offlaner", "a 18-year-old", "becomes a Australia national" | `core.aOrAn`; "a national of Australia" |
| History of a university, an amateur club or an academy without a league: "2027 · 0-0" whatever it had played | every series of the year is counted (`ClubStory.seasons`) |
| An all-star team's page: "The selections of 2027 were not recorded (until 22 Dec 2026 …)", a sentence about nations | left out; it says when such a squad is named |
| A sponsor called "Zentra Crypto-free"; "Keep the balance above -$226K" for a club at -$452K; "a amateur team" | "Zentra Fintech"; "Halve the debt: a balance above …"; the text for amateur clubs |
| Amateur clubs that lost players to professional clubs during the year played with four until December (3 to 16 of 1,400 a game) | `Amateur.refill` each Sunday (AmateurBooksTest) |
| First blood of a quickly simulated game: 8 to 25 % exactly at 1:00, Dota 2 at about seven minutes on average (professional games: median 1:49, https://teamsmurf.com/dota-2-first-blood-stats/) | `sim/Early.kt`: a time drawn from the game's kills (EarlyStatsTest); the engine's own late first blood in Dota 2 is in `KNOWN_ISSUES.md` |
| 39 "Season expectations" and some fifteen "host city" stories on one day | one entry each (`Headlines.fold`, ExpectationsTest) |
| New York was host city of "VALORANT Champions Austin" | `Hosts.namesake` (EcosystemEvolutionTest) |
| The KeSPA Cup's page said "First edition of this cup in the save" and named none of its ten real winners; an empty card for the cups before the career | `HistoryBook.forCup`, `ui/CompHistoryUi.kt` (OpenCupPagesTest) |
| "At the club since 11 Sep 2026" for a player who came in November 2020; a coach called head coach for four years who was so in two of them; December cups under the next year | `realSince`, `PastLife.role`, `HistoryBook.playedIn` (CoachPageTest, HistoryTest) |
| The market of a new career showed no line-up synergy until the first of the next month | `Composites.refresh` in `GameVm.newGame` |
| 1,192 moves of 1 January carried the season before: academies of relegated clubs were closed before the season number changed | `Circuits.endAcademy` (SeasonTurnTest) |
| A phone set to German, Indonesian or Arabic: "7,8" and "1.250" beside English words, Arabic pages mirrored | `App.englishNumbers`, `AppRoot` (PhoneLanguageTest) |
| Win rates cut off instead of rounded, "$1K, $1K, $966", "Teams 0" for an event to come, "MOUZ vs F…", two callouts on top of each other, "confidence 40+" that no rule knew, results in the board's reactions without links | `core.percent`, `formatMoney`, `teamsExpected`, `LinkedTitle`, `MapLayout`, `BoardNote` |
| "First objective (Lord)" in a Mobile Legends match whose first Turtle had gone to the other team; a first blood at 16:55 of 21 minutes with ten kills | `Early.quick`: the kind that is there first, not before its spawn; `latestBlood` (EarlyStatsTest; the winner's shares measured over 600 games a title against the full engine) |
| Names of heroes, agents and maps that are also a player's or club's opened their pages in eleven places; "SUP" on the coach's page a club | plain text there, `Links.asPosition` (LinkWordsTest) |
| "Choose your organisation" cut game labels off and said "development (academy)" several times; "Last loss to this opponent: Sett"; "1712K" fans; an empty line in the head of a club without a league; "str 22.0" for a side whose players are not known | `ui/ScreensMain.kt`, `ui/PlaybookUi.kt`, `ui/BusinessUi.kt`, `ui/TeamScreen.kt`, `ui/MatchScreen.kt` |
| The start page spoke of the rosters of 20 November 2026 (they are of 3 December); a prospect named "Bo" whose name was taken became "Bo5", a link in every "Bo5" of the page | `ROSTERS_OF` (RealDataTest), `NameBank.numbered`, `Links.tells` (LinkWordsTest) |
| Scrim partners were chosen by Elo: second teams won 38 to 44 % of their practice games, 8 to 30 % of them less than a quarter (20 July 2028, seven games) | by the line-ups' strength: 47 to 50 %, at most 4 % less than a quarter; first teams as before 50 to 51 % (`Scrims.pairs`, ScrimVarietyTest) |
| A finished national league with a "leader (round 18)"; the MVP award of the cup of December 2026 under 2027; "Challenger…" in the news; "[wildrift-2028-L17]" in the reform archive | `Amateur.played`, `Legacy.yearOf`, more lines, texts without the codes |
| A club renamed "100% Gaming" would have stopped pages: names stand in format strings, where "% G" asks for a number (found by reading; no real or generated name has the sign) | `core.typedName` where names are typed or imported (FeaturesTest) |
| "1 messages", "1 plants", "1 entries", "1 rows updated" | `core.counted` |
| The search did not know amateur leagues, continental amateur finals, national cups or made-up amateur clubs (they are in no list of the career) | `Search.amateurPages`, a group for the clubs without a record (SearchTest) |
| The amateur seasons of a league that has turned professional were listed under the professional league's name, in Events → Amateur of an earlier year without their champion | `Amateur.leagueName`, `AmateurView.board`; the new league's History tab leads to them (AmateurBooksTest, AmateurPagesTest) |
| A player's composite skills could stay a point behind while the page was open (OpenPageTest, Arena edition) | read anew each time: comfort picks change them without touching an attribute |
| “Chemistry” on the squad page and in the comparison of teams was the drilled cohesion (99), on the team page the lineup's chemistry (92) | the lineup's chemistry, which matches use, under that name everywhere; the other number is called cohesion |
| Would a career saved with the older app between 22 Nov and 31 Dec 2027 (its season had already changed) go on properly? | yes, no change needed: the window opens on 1 January, every club has its lineup by the first matches, the next season change is on 1 January 2029 (`OldCareerProbe`, 420 and 80 days) |
| Does a career's memory keep growing? | the world takes 119 MB in Nov 2027, 155 MB in Jan 2029 and, in an older test career, 145 MB in Dec 2030 (`SaveProfileTest` with `UEM_SAVEPROF_HOLD`): about 10 MB a season once settled; saves 35, 57 and 74 MB |
| Reputation 98 on Home, 99 on the club's page: a number was cut off on some pages and rounded on others | rounded everywhere (reputation, prestige, a coach's quality, aggression, comfort, chemistry of a pair, fame) |
| A card on an amateur season's page kept what it had read before the box scores were worked out, when a note stood above it (a season under way at the update) | `GameVm.KeptReport.of(w)`: an answer counts only for the world it was read from; `AmateurPagesTest.whatACardReadBelongsToItsSeason` fails on the code before |
| The champions' card said "the deciding lineup is unavailable" while the page said that the box scores were being worked out | it says nothing about the line-up until then |
| My quick runs of `ui.LinkAuditTest` on `02b45fe` (named in that commit's message) had no `UEM_LINKS=1` and checked nothing | the runner's script sets the switch now; the audits in the table below are real ones |
| `NationsTest` failed on `5d0fb6e`: one of 2005 places in the national squads of April 2027 out of position (Belarus, a bot laner at support) | the support had joined a club abroad days before and waited for the visa: named by the selectors, left out by the lineup. `Lineups.available(w, p, team)`: a visa is for the club, so it does not count for a national team; `NationsTest.aVisaForTheClubKeepsNobodyFromTheirNation` |
| `ui.TapAroundTest` failed on `5d0fb6e` without a fault of the app: the walk stayed 42 steps on one page and 35 on another and saw four pages | the robot goes elsewhere after a dozen steps on one page (the test still asks for as many pages as before) |
| "Role metas" on the patch page of a career in January 2029: "Role" opened a generated player of that name | the generator of in-game names can form 251 words of the app's sentences (found with 60 million draws): `Words.OWN`, for generated players only; `ui.FixedTextTest.norAnyNameThatCanBeGenerated` draws 3 million names and reads every sentence of the app with players of these names |
| Pictures of the same career: "Nunu & Willu…" under a draft, each game twice in an organisation's heading, "a single map" in a League cup | `NameUnder` (whole names under pictures), `gamesOf`, the cups' texts |
| 25 names in that career ended in "…" (transfers, history, national cups, long qualifiers) | `ui.LinkAuditTest` lists them now (`build/page-cut.txt`); `TeamChip` shrinks a long name, two names of a row wrap (`FlowRow`); `ui.HeroNamesTest` is new |
| All 61,446 texts of the 2029 career read for their links (25,046 news items, 483 messages, the posts): "MrNiboma (BOOM)" and "against BOOM" opened a player called BOOM, "Tema Sharks fold" the player Sharks, "ROM Buzz (GP)" a Buzz of another game, and stars called like a hero, a word or a number had no link | `Links.clubAfter`, `byClub`, `clubAgainst`, `endsClub` (LinkWordsTest): 6,321 clubs and national teams behind names open, 236 people are told by their club |
| Pictures of award news in the 2029 career: the badges under "Teams in this story" stood against the name before them, "VCT China 2027 Split 1 awards" opened the league's latest split (540 titles), "RL 2028 Split 3 awards" and "relegated to CD" opened nothing, "SUP ON (BLG)" took the position for the club with the tag SUP, and "against BOOM" opened nothing because two League clubs have that tag | gaps in the list of clubs; `Links.edition`, `shortLeague`, `startsPlayer`, `clubAgainst` (LinkWordsTest). None of the 25,046 news items names a split, a league by its tag or an opponent without a link now. `ui.LinkAuditTest` lists names and pictures that touch, on every page |
| Pictures of all 86 pages of both editions looked through: a league's name stopped in the list of events without a "…" ("… Philippines &"), so did "Nunu &" on the patch page, awards of the KeSPA Cup 2026 stood under 2027, an academy's day read "2026-12-03", and the opening card of a watched match lay under the players' markers in the Original edition | `FitText` / `NameUnder`, `Legacy.Honour.event` (HistoryTest), `noteOf`, `TitleSlate`; `LinkAuditTest` now also reports texts that stop without a sign (0 on the pages of the new career and of the 2029 career; the code before the fix is reported) |
| Contrast of every text on all pages (the colours a text is written in against the colour drawn behind it), light and dark theme, both editions: `UEM_LINKS_CONTRAST=1`, `UEM_LINKS_THEME=light` with `ui.LinkAuditTest` | Links and ratings were 2.0 : 1 on white in the Original's light theme: `LINK_COLOR`, `BandColors`, the light palette; with them no text of the 2029 career is below 3 : 1 in either theme or edition (the code before the fix lists 528) |
| Messages of the 2029 career (483, with 198 names in their titles) | Every player named in a title is a link and the right one: `ui/MessagePeople.kt` (LinkWordsTest); 9 titles had none or somebody else's |
| Every number in the code with a word behind it, and the 15,547 texts of the pages of the 2029 career | about forty wrote a plural after 1 ("1 titles"), two wrote "2." for "2nd": `core.counted`, `core.ordinal` |
| `ui.NextFeaturesTest` failed when `ui.ScreenshotWideTest` and `ui.ChampionsHistoryTest` had run before it in the same process: the career they share found the box scores of the other's career under its own match numbers | the shared career knows its own box scores (`ScreenshotWideTest.world`); the three pass in that order |
| Three long tests asked for the wrong thing: PrepTest took an amateur club for T1's first opponent (its first match is a December cup now), LiveDepthTest compared a team fight that was still going on at the coach's call, HeadlinesTest's feed | the tests |

One slip: the check of the badge links also loaded four pictures that `images.json` already named, two each from the picture hosts of Fandom and
bo3.gg, which are not to be asked. The script now leaves those hosts out (`NOT_ASKED`).

## Tests run (actual results)

| Run | Code | Result |
| --- | --- | --- |
| 266 classes (all but the 36 longest; 47 of the then 302 are measuring tools that end at once unless their `UEM_…` switch is set), four at a time | `eeb7aae` | 266 passed |
| 22 classes that cover the commits after it (scrims, amateur pages, cups, names, links, search, lists) | `449fcc3` | 22 passed |
| The three longest: MentorTest, QualificationTest, CareerModesTest | `449fcc3` | 3 passed |
| 32 of the other 33 long ones (among them AllStarTest, FormatsTest, CircuitTest, ProgressionTest, SimTest, ui.SaveBindingTest) | `5d0fb6e` | 30 passed; NationsTest (a real fault) and ui.TapAroundTest (the walk stood still) failed, both fixed in `8cfa432` |
| 28 classes: RuleBookCountTest and those that cover the changes since (features, academies, amateur pages, cups, lists, names, line-ups) | the code before `8cfa432` | 28 passed |
| All page tests and nine classes of names, academies, amateurs, cups and line-ups | `8cfa432` | 52 passed; ui.NextFeaturesTest failed because two other classes had run before it in the same process and left the box scores of their career, fixed in `ca9154f` |
| ui.ScreenshotWideTest, ui.ChampionsHistoryTest and ui.NextFeaturesTest in one process, in the order that had failed | `ca9154f` | 16 tests passed |
| Links in all 61,446 texts of the career of January 2029 (news, messages, posts) | `ca9154f` | 6,321 clubs and national teams behind names open, 236 people are told by their club only, nobody is reached through a club's tag |
| All page tests on a complete compile | `628b429` | 47 passed |
| NationsTest (four tests; the new one fails on the code before), ui.FixedTextTest (3 million drawn names), ui.HeroNamesTest (new) | `8cfa432` | 3 passed |
| ui.LinkAuditTest with `UEM_LINKS=1` in a career of 17 Jan 2029: the pages of League, VALORANT, Mobile Legends, Counter-Strike and Dota 2 | the code of `ca9154f` and `034f8f2` | 0 names that cannot be tapped (Counter-Strike: a weapon and Dota 2: a word of a table that are also somebody's name), 0 squeezed labels, 0 texts over each other |
| The same with `UEM_LINKS_CONTRAST=1`: League in Original and Arena, dark and light theme; VALORANT in the light Arena, Counter-Strike in the light Original | `736bb04` | 0 names that cannot be tapped, 0 squeezed, overlapping or cut-off texts, 0 texts below 3 : 1 (528 with the old colours when that run was stopped); Counter-Strike: the weapon "Wasp" is also a player's name |
| Classes of names, links, amateurs and past teams (12) | the code before `ca9154f` | 12 passed |
| The 168 quicker classes that are not page tests, on a complete compile | `628b429` | 168 passed (340 tests) |
| Eight of the longest (SaveTest, CountryCircuitTest, SeasonTest, IntegrityTest, MgmtTest, SeasonTurnTest, LeagueRulesTest, SubsTest) | `628b429` | 8 passed |
| ui.TapAroundTest on the career saved on 24 Nov 2027: 400 taps on 24 kinds of page, 294 kinds of buttons | the code before `8cfa432` | no fault |
| Classes compiled as the Arena edition | `449fcc3`, `5d0fb6e`, `628b429` | 47 classes on the first two, 40 on the last: all passed |
| HeapSoakTest: a new career with all seven games, 440 days, heap of 448 MB | `449fcc3` | passed; at most 201 MB live (right after New Year 2028), 419 MB in use after a day, caches dropped 0 times |
| `OldCareerProbe`: a career of 8 Aug 2027 made with an earlier build, played on for 170 days (to 25 Jan 2028) | `0abcde8` | 8,855 more series; recorded results changed 0, unfinished events 0, integrity faults 0 |
| `OldCareerProbe`: a career saved with the build of 24 Dec (`39f13cd`) on 24 Nov 2027, two days after that build changed the season, played on for 420 days (to 17 Jan 2029) | `5d0fb6e` | 30,695 more series; recorded results changed 0, unfinished events 0, integrity faults 0; the season changed on 1 Jan 2029; on 10 Jan 2028 none of the 1,012 clubs had a position open |
| The same with a career of the build of 22 Dec, saved on 6 Dec 2027, 80 days | `5d0fb6e` | 4,592 more series; changed 0, unfinished 0, integrity faults 0 |
| Four APKs, both builds: certificate, package, version, debuggable flag, every compiled class complete (`classcells.py`: 0 that may skip) | `449fcc3`, `628b429` | as they should be |

Nothing was run on a phone.
