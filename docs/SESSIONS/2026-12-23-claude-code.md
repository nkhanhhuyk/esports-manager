# Session report: Claude Code, 23 Dec 2026

Agent: Claude Code (cloud session). Branch `claude/ultimate-esports-manager-et6ogw`. Continues
`2026-12-22-claude-code.md`, whose build (`4d0d7a0`, the first of the day) already holds the first part of these requests.

Commits: `d054b19` (first part, in the first build), `39f13cd` (everything below; the second build, sent on 24 Dec).

## Asked for

1. (First message, seven screenshots) Champions with their rosters also after the save started, for every league and
   competition; the amateur leagues filled with the real teams of the past before any generated one; the Events page
   opening a split instead of the club; merged leagues gone from later years; University Leagues that never start, and only
   in two regions; every hero in every position's tier list with a tier "Unplayable", positions as a soft lock that
   patches move; less memory; championship skins in position order, MVP skins; Massu's lost photo.
2. (Second message, two screenshots: coach Score's page, kt Rolster's skins) Coach pages like player pages: years of every
   job, win rates by season and team, style of play, ratings by year, the playing career of former players; no two players
   of a champion with the same skin, MVP skins apart from them, nobody repeating a hero they already have.
3. (Third message, three screenshots: the Events page, the table of national amateur leagues, T1's scrims; the owner was
   playing the first build of the day) The amateur page is slow to open, lags and jumps to its top or bottom; scrims use
   the same heroes all the time with hardly any experiments; past teams should hold the places of made-up clubs, in the
   amateur leagues and elsewhere; blind pick as a draft rule of the MOBAs (both teams can pick the same hero, no bans).
4. (Fourth message, one screenshot: the skins of Anyone's Legend at Worlds 2028 in the first build of the day) The Worlds
   MVP, who won with them, had the same skin as a teammate: only a Worlds MVP of another team may. That build is older than
   the rule of the second message.

## Done

Task by task with files and tests: `docs/TASK_BOARD.md` (23 Dec table). For the player: `docs/CHANGELOG.md`. Decisions:
`docs/DECISIONS.md` (rows of 23 Dec). Data: `native-android/docs/DATA_PROVENANCE.md` (Past teams, Positions corrected).

Off-position picks with the soft lock (`LaneFitTest`, 960 picks a game, VALORANT 768): Mobile Legends 8.6 %, Honor of
Kings 10.2 %, League of Legends 6.0 %, Wild Rift 4.0 %, Dota 2 0.8 %, VALORANT 0.3 %. Over 48 patches 36–42 positions opened
and 29–36 closed in each game; 4–6 are open at a time, at most 7–11.

Memory in use after a full collection: one career of all seven games (Fast, begun in November 2026), played on from 6
December 2027 with each version and saved after every season (35,375 players at the end). "Before" is this day's code
without the memory changes. The save files are as big as before.

| In early December | before | after | less |
|---|---|---|---|
| 2028 (two seasons played) | 219 MB | 181 MB | 17 % |
| 2029 | 239 MB | 196 MB | 18 % |
| 2030 | 255 MB | 210 MB | 18 % |
| 2031 | 278 MB | 227 MB | 18 % |
| 2032 (six seasons played) | 290 MB | 238 MB | 18 % |

Where it came from: the walking distances of the maps (opposite places share a table), each player's rating parts and
draft lists (built again when needed, dropped once out of date), scrim and draft records (arrays instead of maps), hero
abilities and past rosters (packed until asked for), attributes and hero pools (single precision), counter tables of
patches that are over. Nothing of a career's history is deleted and the heap is as it was.

**The amateur page.** All 243 countries were one item of the page's list: built in one piece before anything showed, and again
whenever it came back into view; its numbers were forgotten when it left the screen, so the item shrank to one line and the
list jumped; and it waited for the autosave. Rows are items now (`ui/LongCard.kt`), results are kept (`GameVm.keptReports`)
and pages read beside a save. The link check measures every card since: Statistics, a competition's player statistics, World
rankings, the Teams directory, World (countries, global rankings, organisations), the GOAT lists and Halls of Fame, retired players, transfer history and the ledger had the same fault.
A probe then timed every page and tab frame by frame in a career of six seasons (`ui.RedrawProbe`): Development circuits
froze for 0.4–0.55 s when its prospects came into view (every player against every event) and Home for 0.1 s (every series of
the save, several times for each team shown and each club followed, as for the top bar of every page). They read the calendar
(`World.schedule`) or go over the save once now (`Follow.lines`, `Follow.upcoming`, `Circuits.prospects`); `ui.PageListsTest`
checks that the short ways give what the long ones gave. A club's History, Past rosters and Training & scrims, and the
squad's Training, were one item each as well (233, 229, 118 and 192 ms to open for T1 on the test machine; 82, 75, 24 and
26 ms now); their cards and rows are items of the page's list now.

**Scrims**, six weeks of one saved career (December 2028), before and after:

| Game | different picks a position | the favourite's share of the games | most | tests |
|---|---|---|---|---|
| League of Legends | 6.6 → 17.0 | 75 % → 21 % | 97 % → 33 % | 25 % |
| Mobile Legends | 6.5 → 16.0 | 71 % → 20 % | 92 % → 31 % | 24 % |
| Honor of Kings | 6.3 → 16.0 | 78 % → 21 % | 94 % → 33 % | 24 % |
| Wild Rift | 6.1 → 16.5 | 72 % → 22 % | 92 % → 33 % | 25 % |
| Dota 2 | 6.4 → 16.5 | 65 % → 22 % | 94 % → 33 % | 27 % |
| VALORANT (24 maps, the others 36 games) | 4.2 → 7.2 | 74 % → 37 % | 100 % → 75 % | 19 % |

A week of scrims took 1,136 ms before and 794 ms now.

How often the stronger side wins a game, by the gap in strength (League of Legends; December 2028, real games of the
season beside the new scrims): under 1 point 54 % and 52 %, 1–2 56 and 54, 2–3 61 and 62, 3–5 66 and 66, 5–7 69 and 72,
7–10 73 and 81. Before, scrims gave 73 % at 3–5 points and 91 % at 7–10.

**Past teams in professional leagues.** Clubs in professional leagues of a new career, and what they are:

| Game | clubs | real teams of the past | made up |
|---|---|---|---|
| League of Legends | 188 | 21 | 12 |
| VALORANT | 158 | 21 | 1 |
| Counter-Strike | 125 | 5 | 16 |
| Dota 2 | 100 | 59 | 29 |
| Mobile Legends | 77 | 31 | 29 |
| Honor of Kings | 74 | 22 | 52 |
| Wild Rift | 73 | 26 | 13 |

Every team of the list has a place. In a career of the 22 Dec build, opened on 6 December 2027, 83 made-up clubs sold theirs.

**Blind pick.** The same champion stood on both sides in 36 of 36 games of League of Legends, 37 of 37 of Mobile Legends, 33
of 35 of Honor of Kings, 34 of 36 of Wild Rift and 29 of 38 of Dota 2 (`BlindPickTest`).

**Skins of a running career.** They are corrected once, when the career is opened (`ChampionshipSkins.backfill`): in a
test career of the first build (December 2028) 4 of 14 world championships went against the rules and none does
afterwards; in one of December 2032, made with the rules, nothing changed (42 championships). Names, sales and dates stay.

## Tests run (actual results)

| Run | Code | Result |
| --- | --- | --- |
| 227 classes in a first complete run | `2847930` | 375 tests, 3 failures: CareerModesTest and QuickBoxScoreTest judged by luck, RealDataTest had found a real fault, fixed in `39f13cd` (all three below) |
| 254 of the 269 test classes, four at a time | `39f13cd` | 253 passed at once. `ui.ClubReportsTest` ran out of its 30 seconds (the first screen test of its process, on a shared machine) and passed twice when run again |
| The 15 longest season simulations (QualificationTest, AmbitionsTest, EcosystemHarnessTest, BoxScoreTest, MentorTest, CircuitTest, SaveTest, MgmtTest, ProgressionTest, ComebackProbeTest, FormatsTest, DealsTest, AllStarTest, RoleDeathsTest, WorldPlayInTest) | `2847930` | passed; what came after that commit: the live-match screens, a guard against signing a creator twice, and one step in the creation of a new career. 476 tests in all 269 classes |
| The Arena edition's 38 screen-test classes | `39f13cd` | passed (87 tests) |
| Timing tests alone on a quiet machine: FormatTimingTest, PacingTest, PerfLogTest, SeasonSpeedTest, WorldCostProbe | `39f13cd` | passed; 60 days take 24.6 s when one game is followed and 72.5 s with every league in full detail, against 23.7 and 75.9 s for the first build of 23 Dec measured in the same half hour (the machine was about 1.6 times slower than on the morning of 23 Dec) |
| HeapSoakTest: a new career with all seven games, 400 days, saved at the season's end, in a heap of 448 MB | `39f13cd` | passed; the career itself needs at most 167 MB (158 MB after the season's save), at most 418 MB were in use right after a day |
| Careers made with the builds of 17 and 22 Dec and with the first build of 23 Dec, played on for 400 days (OldCareerProbe) | `39f13cd` | every recorded result, award and trophy as before; no unfinished event, no team twice on a day, no integrity fault |
| Every page and tab of a career of the first build (December 2028) in all seven games (`ui.LinkAuditTest`) | `39f13cd` | passed in all seven: no text over another, no squeezed label, 11 names in plain text, none of them a missing link (see below) |
| 134 pages and tabs timed in a career of December 2028, one after the other with the first build of 23 Dec (`ui.RedrawProbe`) | `39f13cd` | opening them all takes 4.0 s instead of 6.1 s (Countries & scenes 78 ms instead of 626, Organisations 43 instead of 409, a club's History 98 instead of 426, Past rosters 92 instead of 324); redrawing them all after a day 1.0 s instead of 0.8 s (Statistics 28 ms instead of 10); the longest frames while scrolling add up to 2.7 s instead of 2.8 s |
| The four APKs | `39f13cd` | package, version, debuggable flag and certificate checked on each |

Nothing was run on a phone.

## Found by the checks

* `ui.LinkAuditTest` drew no new page between Home and Players since 20 Dec: its frames come from a test clock that nobody
  moved, so Regions, Planner, Prepare, Events, a league, a club, an organisation, a player, a staff member, a match, Stats
  and Rankings were never looked at. It moves the clock now, waits for numbers worked out on another thread, and fails if a
  page does not change. On the final code the seven career checks (every page and tab of a career of the
  first build, one game each) find no text over another, no squeezed label and 11 names in plain text, none of them a
  missing link: a person's own name on their page, sponsors called Cloud, a content creator called Fable like a player,
  the two sides of an all-star match in its title, and the word "signed".
* **The squad's own settings were out of reach.** Squad → Tactics and Squad → Training put their cards into a `Box` since
  `449660b` (21 Nov, to show them paler to a job without the tactics role), so the last card lay over the others: playstyle
  and aggression under the champion pools; training focus, intensity, scrims a week and solo queue practice under the
  players' table. They stand under each other again (`Locked` in `ui/ScrimsUi.kt`), and `ui.LinkAuditTest` now lists texts
  over each other and fails on them in a new world. It found one more: on Home "Club at a glance" lay over its first row of
  tiles (an item of a staggered grid stacks its parts as a `Box` does).
* A page left open while days are played has to move with them: what it keeps with `remember` needs the version among its
  keys. `ui.OpenPageTest` (new) plays days with every page and tab open and compares it with the same page opened again. The
  Schedule and an event's Player stats had stood still since the pages were split into rows on this day (never delivered).
  A club's Past rosters tab was up to twenty refreshes behind (`GameVm.step` now: every nth refresh only while days are
  played), and a table sorted by a column kept its rows in the old order when only their numbers changed (`SortTable`).
* **How the app is compiled decides whether open tables move.** The project switches Compose's strong skipping off because
  the world changes in place. Whether a table cell may skip its redraw then depends on the compiler seeing that `Player`,
  `Org` or `SeasonLine` can change, and it sees that only when it compiles their file in the same run: after an incremental
  compile 47 of the 50 cells that show such an object could skip, after a complete one none. The first build of the day
  was a complete one; `kotlin.incremental=false` in `gradle.properties` keeps it that way.
* **A walk through the app at random** (`ui.TapAroundTest`, new) taps, scrolls and types on whatever a page offers, first on
  what it touched least; it simulates days, plays live matches, presses Back, and at the end checks, plays on, saves and
  reads the career. It took 5,900 steps on the code before the live-match fixes and 3,000 after them, in both
  editions, as a phone and unfolded, in new careers and in those of the builds of 17, 22 and 23 Dec, with 21 live matches
  in all seven games after the fixes: nothing broke, and every career was sound afterwards.
* **Reading `ui/LiveVm.kt` for it showed a crash**: "Resume" on an unfinished Counter-Strike series closed the app, and so
  did any other live match while that series waited. The lists of your timeouts and calls were created below the start-up
  block, which starts the next map at once when a game has no draft. `ReplayTest` opens a saved series on the live screen
  now, for Counter-Strike too; no other class has start-up code that uses something declared below it (searched).
* In the same place: a second tap made while a game was being played (the app is busy for a moment) met the button of the
  game before and played another game nobody saw, or passed over a map ("Start game", "Next game", "Resume", the last map
  of the veto); and Back closed the app in the middle of a live match started from Home. Buttons act only for the game
  they were shown for now, and Back asks (`ui.LiveTapsTest`, new: it sends two real taps to the window, one straight after
  the other, and fails on the code before).
  The buttons for timeouts and coach calls also stayed in the viewer after a live match and showed in stored replays; they
  are cleared when the live screen closes (`LiveHooks.clear`). And the save a live match makes after each game is made
  again quietly when the result changes the career while it is being written, instead of saying "Save failed".
* The one failure of `ui.LinkAuditTest` in the first complete run ("Gen.G" as plain text in the LCK's history) came from the
  test runner: the app object of the test read an old copy of the bundled data without the list of past teams, in some
  runs before and in some after the page was drawn. Every test snapshot has its own current copy now.
* Two past teams began a new career with more supporters than their market holds: they had been counted for the region of the
  made-up club whose place they got (`WorldGen.createClub`; `FanMarketTest`).
* Players who had changed games stood as top laners in the rosters and event statistics of their old game (their position
  there comes from `Champions.rolesIn` now).
* In a new career 120 organisations of today have a past team again (T1 its Wild Rift team of 2022), and it stood first in
  the organisation's list because the games are made in a fixed order: the squad page, the schedule strip and the crest of
  the organisation opened with it. Past teams stand behind the teams of today now (`WorldGen.create`; `PastPlacesTest`).
  Fifteen test classes had looked for "the first team called T1" and tested the wrong one; they name the game now.
* Home told T1's VALORANT team of VCT China's open qualifier: the "next event" was the game's next one, whoever plays in it.
  It comes from the team's road now (`Ecosystem.road`), which also says "Did not qualify" once an event's places are gone.
* A top league that a scene founds by turning professional had its community cups and University League called off in the
  first season, because its clubs were only made a year later (`Circuits.found`).
* Saudi clubs counted as South Asian and Namibian ones as North American wherever a country was looked up among region ids
  ("SA", "NA"): Team Falcons stood in the South Asian league (`GameData.lies`).
* A hero's sheet that one test left open covered the pages of the next class in the same process (`TestData.init` closes it).
* `CareerModesTest` failed in the last complete run: after two years on autopilot one of T1's teams had nobody for a
  position. Contracts end on the day the season changes and the staff sign for the empty place on the next day
  (`Roles.daily`), but the test looked on that very day; since every world has other people, it had passed by luck. It
  looks a day later now and names the gap. No match is played on that day, so the game was left as it is.
* `QuickBoxScoreTest` failed in the same run by one point: winners of the closest quick Honor of Kings games were 9% ahead
  in creep score, the limit is 8%. About 90 games are too few for that: with 1,100 games the code of the first build and
  the present one both say 7%. The test plays five times as many quick games for this check now.
* `RealDataTest` failed in the same run, and rightly: a real player of LCK Challengers was rated 65.1 in one new career and
  65.2 in another. A real second team is rated by the strength of its club's first team, and since positions became soft,
  a new career let the first teams pick up heroes for other positions before that, differently in every career: 13 of
  2,769 real players differed by a point in an attribute or two. The heroes are picked up once every team stands now
  (`WorldGen.create`), all 2,769 are the same in five careers again, and the test compares every attribute.

## Open

* The national and regional leagues of the first build join new careers only (first of the suggested features).
* A career that was already opened in the first build of the day gets the teams of the past between two seasons; one that
  comes from an older build gets them at once.
* An Arena performance log from the owner's phone is still wanted (Settings → Performance log).
