# QA results: competition integrity, shooter maps, Android stability (27 Nov 2026)

Everything below was run on a JVM (Linux, 4 cores, 15 GB). No phone or emulator was available, so nothing here
was measured on a device. Commands are run from `native-android/`; long runs are opt-in environment switches.

## 1. Competition ecosystem

### What runs

* `EcosystemHarnessTest.oneSeasonAllGames` (in the suite): one season of all seven games, fast simulation, seed
  `qa-regress`, with a save and reload inside a running international.
* `EcosystemHarnessTest.determinism` (in the suite): the same seed twice, 40 days of all seven games, identical state.
* `EcosystemHarnessTest.manySeasons` (opt-in): `UEM_HARNESS=1 UEM_H_SEASONS=25 UEM_H_SEED=qa-1 ./gradlew testDebugUnitTest --tests '*EcosystemHarnessTest*'`.
  Each season: `Invariants.world` monthly; `Invariants.season` with box scores at the season end; finished
  editions hashed and re-checked every later season; formats frozen once running; seats conserved; reloads
  at the start of a season, inside a running international, at the end of a season and after a reform is announced.

What `comp/Invariants.kt` checks, for every competition of the season (leagues, academy leagues, tier-2 leagues,
amateur / collegiate / Game Changers circuits, open qualifiers, promotion series, regional finals, play-ins,
internationals, world championships, the best of the rest, CACL, rivalry cups and all-star showdowns, nations):
series point to their edition and stage, both sides entered the stage, best-of respected and the winner has the
deciding score; standings equal the results; round robins meet exactly once (twice in double round robins);
group games stay in their group; Swiss pairs share their pre-match record (one cross-record pairing per
odd-sized record group), nobody plays after advancing or going out, unavoidable rematches are logged; bracket
nodes agree with their series, nobody loses twice in single elimination or three times in double elimination,
no node left unresolved; a finished edition has every series played, distinct placings and one trophy; the
ledger equals the field, every placing-based place matches the source's final placing, no berth twice;
last-chance qualifiers hold nobody with a direct place; the best of the rest holds nobody at the world
championship; academies stay out of senior internationals and their parent's promotion series; no team and no
athlete plays two series on a day (from the box scores); rosters, development rosters, leagues, organisations,
transfers and awards have no duplicates.

### Problems found and fixed

| Found by | Problem | Fix |
|---|---|---|
| probe (season 1) | Swiss draws repeated a pairing when a draw without one existed (The International, the Demacia Cup) | the draw searches for a rematch-free pairing before accepting a rematch (`Stages.noRematch`) |
| harness (season 1, seed `qa-regress`) | a lower league lost a seat: LCP promotion sent SHKP up from the PCS and the relegated clubs home to VCS and the LJL; nothing refilled the PCS (11 → 10, and it would keep shrinking) | lower leagues are brought back to their size from the amateur circuit of their own region, or trim their last clubs to it (`Circuits.rebalance`) |
| same | the LCP region's amateur champion was always promoted into the LJL (the first lower league listed) | promoted into its own region's lower league |
| the 20-season run of the previous phase | amateur clubs drawn into two championships on one day after a league was recognised | (fixed then; checked every season now) |

### Long runs

All seven games at once, fast simulation, from the November 2026 start. A run is restarted from the
beginning whenever a fix is made (never resumed with older results), so the first round found the problems
and the last round confirms the fixes.

**Round 1** (seeds `qa-1` 25 seasons, `qa-2` and `qa-3` 20 seasons, three JVMs in parallel; `qa-1` was stopped
at 2047 once its failures were understood):

| Found | Seed, season | Cause | Fix |
|---|---|---|---|
| the academy league of the LCP grew from 4 to 5 | `qa-1`, 2027 | by design (a promoted club's second team joins); the seat check also excused leagues that only gained clubs | academy leagues are checked by their own rule (every member's club plays in the league above); the seat check now counts arrivals |
| HoK CNC 11 → 9 clubs | `qa-3`, 2030 | a league expansion took two clubs from the lower league after the seats had been refilled | the leagues an expansion takes clubs from refill from their region's amateur circuit at once |
| retired players on club rosters (10 clubs in `qa-1`) | all seeds, from 2035 | a club promoted to fill a seat signed every player on its amateur roster, including those who had just retired | retired players leave the roster first; a candidate club needs a full line-up of active players |
| "LCP Amateur Championship never finished" | `qa-2` 2043–46, `qa-3` 2042–46 | the seat refills drained the LCP region's amateur circuit to two clubs; the championship put one in each group, a stage with no series never completed (a softlock repeated every season) | amateur circuits top up to their size every season end; a stage with nothing to play completes at once; a stuck event in an existing save moves on when it is loaded |
| "3 pairings across records, only 2 allowed" (Worlds 2043) | `qa-1` | the check was too strict: when record groups are odd, a team passes down through several groups | the check counts the carries (no engine change) |

What round 1 showed besides (seeds `qa-2` / `qa-3`, 20 seasons each):

| Measure | `qa-2` | `qa-3` |
|---|---|---|
| Events per season | 443–448 (amateur 145–150, tier-1 leagues 84–87, academy leagues 54–57, nations 49, tier-2 leagues 27, internationals 21, open qualifiers 21, rivalry / all-star 7–8, world championships 7, collegiate 6, best of the rest 4, CACL 4, LCQs 3–6, Game Changers 3, play-ins 1–5, promotion series 1–2) | same range |
| Series / games per season | about 14,000 / 31,000 | about 14,100 / 31,100 |
| Final world | 32,101 players, 280,997 series, 9,366 events, 87,167 transfers; save 69 MB | 32,100 players, 282,865 series, 9,380 events; save 69 MB |
| Save + reload (JVM) | 3.6 s at 20 MB (2029) … 6.6 s at 45 MB (2038) | 2.8 s … 6.8 s |
| Heap after each season | 295–751 MB (991 MB in the season with the 45 MB reload) | 297–786 MB (941 MB) |
| Time per season (three runs sharing four cores) | 161–238 s | 157–242 s |
| Upsets (the team lower on Elo at the season start wins) by Elo gap < 50 / 50–100 / 100–200 / 200+ | 45 % / 37 % / 28 % / 10 % | 45 % / 36 % / 28 % / 9 % |
| Different world champions in 20 seasons (per game) | 5 to 10 (most by one club: 10) | 7 to 10 (most: 12, MLBB) |
| World championship places by league | move with results and reforms: e.g. LoL LCK 5 → 3, CBLOL 2 → 5, LCP 2 → 1; VALORANT stays 4 per league (fixed by design) | LoL LPL 5 → 6, LEC 2 → 5, LCP 2 → 4 |
| Richest organisation | 14.5 M → 575 M | 13.0 M → 363 M (Team Liquid, four games) |
| Median organisation | 1.0 M → 1.5 M | 1.0 M → 1.5 M |
| Organisations below zero | none in any season | none |

**Flagged, not tuned in this phase** (balance; see known issues):

* **League dynasties.** Over 60 league splits one club won 53 (Wild Rift APNES, `qa-2`), 46 (LEC), 42 (HoK CNC,
  `qa-3`), 40 (Wild Rift APNPL). The dynasty clubs sit 300–550 Elo above their league's average with rosters of
  86–93 current ability (MPL ID's ONIC), so talent concentrates in one club and stays there; it is not money
  (ONIC 37 M, VH 19 M).
* **Money keeps growing at the top.** Successful multi-game organisations accumulate (Team Liquid 363 M after
  20 seasons, about 18 % a year) with nothing to spend it on; the median barely moves.

**Final round** (after all fixes, commit `ca745d0`; same seeds, class files frozen for the whole run):

* First attempt: all three seeds reached 2036 (ten seasons) with **no failure**, then the container restarted
  and the runs were lost; they were started again from the beginning.
* Second attempt: `qa-2` was killed by the out-of-memory killer in its second season (three 4 GB runs plus the
  Gradle suite on a 15 GB machine) and restarted on its own after the suite; `qa-1` and `qa-3` ran on.
* Results: see the table below.

| | `qa-1` (25 seasons, 2027–2051) | `qa-3` (20 seasons, 2027–2046) | `qa-2` (20 seasons, 2027–2046) |
|---|---|---|---|
| Failures (every check, every season) | **0** | **0** | **0** |
| Warnings (unavoidable Swiss rematches, logged) | 3 | 6 | 4 |
| Events per season | 438–456 | 443–451 | 443–449 |
| Series / games per season | 13,740–14,066 / 29,720–31,576 | 13,931–14,369 / 30,868–31,713 | 13,933–14,237 / 30,800–31,623 |
| Series in total / players / transfers | 349,429 / 36,826 / 112,678 | 282,846 / 32,110 / 86,702 | 281,331 / 32,073 / 87,941 |
| Reforms applied (all games) | 69 | 54 | 54 |
| Save + reload at the four checkpoints (state digest identical each time) | 3.1–7.0 s, 20–45 MB | 2.9–7.4 s, 20–45 MB | 3.2–6.6 s, 20–46 MB |
| Final save | 84 MB | 69 MB | 69 MB |
| Heap after each season | 286–848 MB (946 MB with the 45 MB reload) | 297–779 MB (973 MB) | 295–744 MB (960 MB) |
| Time per season (two or three runs sharing four cores) | 174–310 s | 181–311 s | 163–206 s |
| Upsets by Elo gap < 50 / 50–100 / 100–200 / 200+ | 45 / 37 / 27 / 9 % | 45 / 36 / 27 / 9 % | 45 / 37 / 27 / 9 % |
| Different world champions per game | 8–12 (most by one club: 11, HoK) | 6–11 (most: 8) | 4–10 (most: 9, HoK) |
| Most league titles by one club | 56 of 75 (Wild Rift PH/ID), 48 of 75 (LCS, VCT China) | 43 of 60 (VCT Americas), 41 of 60 | 51 of 60 (Wild Rift APNES), 46 of 60 (Dota 2 APSES) |
| Richest / median organisation at the end | 404.8 M / 1.6 M | 414.7 M / 1.5 M | 572.7 M / 1.5 M |

The full logs of the three final runs are in [qa-runs/](qa-runs/) (`harness-qa-1.txt` …). Every season of every run: no unfinished event (amateur, collegiate and Game Changers circuits included), no
team or athlete in two series on a day, no duplicate entrant, no ledger mismatch, no contradictory table or
bracket, no edition changed after it finished or while it was running, no seat lost or gained without a
reform, and every reload reproduced the same world.

## Full suite and build

`./gradlew assembleDebug testDebugUnitTest` (commit `ca745d0` plus docs): **136 tests, 0 failures**, 10 skipped
(the opt-in long runs and probes: `LongEcosystemTest`, `LongRunTest`, `EcosystemHarnessTest.manySeasons`,
`QaProbeTest`, `MapStatsProbeTest`, `MapTraceProbeTest`, `SeatProbeTest`, `InspectSaveTest`, …). Debug APK:
`native-android/app/build/outputs/apk/debug/app-debug.apk` (17.9 MB), copied to
`release/esports-manager-native-debug.apk`. Not installed on a device (none available).

December 2026 (phone heat and lag build): **156 tests, 0 failures**, 14 skipped, 1,604 s; debug APK 18.1 MB,
same signing key. All-star / statistics-by-team / autosave / art build: **163 tests, 0 failures**, 14 skipped,
1,647 s; debug APK 18.6 MB, same signing key. Rivalry Cup / game art styles / stage MVPs / league rules and salary
caps build: **165 tests, 0 failures**, 14 skipped, 1,887 s (plus `RulesShotTest` run on its own: pass); debug APK
18.3 MB, same signing key. World championship play-ins build: **167 tests, 0 failures**, 14 skipped, 1,935 s; debug
APK 18.3 MB, same signing key. Fast-simulation calibration / fair seeds / news / events list build: 168 tests, 1
failure (`FormatsTest`: it expected every regional finals to start with groups; with a seed more for play-ins some have
fewer than six teams and use a knockout, as designed — check updated, `FormatsTest` re-run: pass), 14 skipped,
33.5 min (Gradle run); debug APK 18.3 MB, same signing key. Stronger favourites / table-driven fast box scores / more
formats build: **171 tests, 0 failures**, 15 skipped (opt-in probes), 2,013 s; debug APK 18.3 MB, same signing key.
Kills spread over the team build: **172 tests, 0 failures**, 15 skipped (opt-in probes), 2,147 s (36.3 min Gradle run);
two earlier runs of this batch failed on the way and were fixed before it (`BoxScoreTest`: LoL supports and top laners
on the 7+ death caps; `KdaTest`: top laners filling the KDA top 20 after a first calibration; `StaffTest`: 53% for LoL
on that same calibration). Debug APK 18.8 MB, same signing key.
Kills by hero class build: **173 tests**, 15 skipped (opt-in probes), 32.6 min Gradle run: 172 passed; `QualificationTest`
failed because it assumed the CS2 club with the best Elo before the season would still be in its region's top five at
invitation time (with the other games' results moving money and players between organisations, Vitality was sixth);
it now takes the club leading the standings the day before the invitations, re-run on its own: pass (only test files
and docs changed after that suite run). An earlier run of this batch failed `RoleDeathsTest` (LoL's ADC below the mid
laner once mage supports kept their kills), fixed before it. Debug APK 18.8 MB, same signing key.
Android build / faster season / box-score batch: **173 tests**, 15 skipped, 31.7 min Gradle run: 172 passed;
`FightOutcomeTest` failed on MLBB (winners' deaths / losers' 0.80 against a limit of 0.80 in its 120-game sample; 0.75
over 600 games): MLBB now plays 600 games like Honor of Kings, re-run on its own: pass (only that test changed after the
suite run). Profile-driven speed-ups checked against an identical season (same final world hash
-4585862727901753721 for seed `qa-regress`) before the box-score changes. Release APK (not debuggable, R8): 5.0 MB;
debug APK 17.3 MB; both version 2, same signing key. Neither run on a device.

## 2. Shooter maps

`ShooterMapsTest` (all 14 maps of the pool), `MapTest`, `ShooterBalanceTest`, `ReplayTest`; per-map figures from
`MapStatsProbeTest` (`UEM_MAPSTATS=16`: 16 seeded games per map, the same seeds before and after).

| Map | Attack wins before | after | Plants before | after | Kills / round before | after |
|---|---|---|---|---|---|---|
| valorant:bind | 51 % | 49 % | 62 % | 60 % | 7.11 | 7.04 |
| valorant:abyss | 59 % | 56 % | 45 % | 46 % | 5.54 | 5.55 |
| valorant:lotus | 54 % | 41 % | 41 % | 27 % | 7.85 | 7.69 |
| valorant:sunset | **9 %** | 52 % | 4 % | 49 % | 7.48 | 5.96 |
| valorant:summit | 63 % | 64 % | 52 % | 45 % | 7.33 | 7.15 |
| valorant:corrode | 58 % | 63 % | 33 % | 36 % | 7.19 | 7.15 |
| valorant:haven | 46 % | 43 % | 60 % | 55 % | 6.56 | 6.42 |
| cs2:mirage | 54 % | 46 % | 45 % | 41 % | 6.07 | 5.94 |
| cs2:inferno | 40 % | 46 % | 37 % | 42 % | 5.99 | 5.70 |
| cs2:dust2 | 57 % | 56 % | 43 % | 44 % | 6.34 | 6.31 |
| cs2:anubis | 62 % | 58 % | 70 % | 65 % | 6.17 | 5.96 |
| cs2:ancient | 62 % | 64 % | 42 % | 45 % | 6.42 | 6.20 |
| cs2:nuke | **11 %** | **13 %** | 10 % | 13 % | 6.81 | 6.60 |
| cs2:cache | 42 % | 37 % | 39 % | 35 % | 6.49 | 6.40 |

Changes behind the "after" column: sight on the exact wall raster, floors on Nuke, the Lotus wall, doors and
drop, legal re-routing and spawn exits, Sunset's B Main link, and a retune of the defenders' hold edge
(VALORANT 0.25 → 0.34, CS2 0.55 → 0.68) because the see-through walls had been giving defenders sight lines
the maps do not have: with the walls fixed, VALORANT attackers won 64 % in `ShooterBalanceTest` (its limit
is 60 %); after the retune 55 % (CS2 57 %). Lotus attacks are slower now (doors take time), hence fewer plants.

Map by map:

| Map | Special traversal | Changed | Evidence |
|---|---|---|---|
| Bind | two one-way teleporters | viewer no longer slides markers between teleporters; spawn exit fixed (a player walked through a wall leaving the attackers' spawn) | `fullGamesOnEveryMap` |
| Abyss, Summit, Corrode, Haven | none | no change needed | `graphs`, `sight`, `fullGamesOnEveryMap` |
| Lotus | one-way drop, rotating doors, breakable wall | the wall is closed until broken; doors are operated and block sight while closed; A Drop → A Site is a drop | `lotusMechanisms`, `graphs` |
| Sunset | none | B Lobby → B Main restored (B Main was a dead end) | per-map table; `maps_topology.json` source note |
| Mirage, Inferno, Dust II, Anubis, Ancient, Cache | none | no change needed | `graphs`, `sight`, `fullGamesOnEveryMap` |
| Nuke | levels, stairs, vents | floors block sight (A above B) | `sight` |

All 14 maps: every node reaches every site and both spawns; nothing stands in a wall; no walkable link crosses a
wall; one-way links cannot be used backwards; closed links are avoided and routes come back when they reopen;
every wall cell blocks a line through it; every position sample of full seeded games is on the map and outside
walls; every plant and defuse is inside its site; recording a game does not change its result or box score.

## 3. Saves and runtime

| Test | What it does | Result |
|---|---|---|
| `SaveRecoveryTest.damagedAndInterruptedSaves` | truncated save, flipped bytes, crash between the two renames (only the complete `.tmp` and the backup left), half-written `.tmp`, nothing readable | the backup / the complete `.tmp` / the save opens as appropriate, with an inbox note; an unreadable career gives a clear error and keeps its files |
| `SaveRecoveryTest.failedWriteKeepsThePreviousSave` | the temporary file cannot be written (as with a full disk) | the previous save loads unchanged; the next save works |
| `SaveRecoveryTest.integrityCheckOnLoad` | a fresh save loaded | no integrity problems reported |
| `IntegrityTest`, `SaveTest`, `MigrationTest`, `OldSaveFixtureTest` | reconciliation, export / import checksums, old saves | pass |
| `ReplayTest` | results applied once; a live series interrupted and resumed reaches the same result | pass |
| `SaveFormatTest` | format 2 (chunked) round trip compared field by field with the old whole-world encoding; a format 1 (gzip) save loads and is rewritten as format 2; no single array of the world is built | pass |
| `SaveProfileTest` (opt-in) | save / load time and heap on a long career | 12-season world: save 1.3 s, load 1.6 s, loaded heap 450 → 348 MB |
| `SimLoopTest` | the real app: a week simulated while screens are drawn (autosaved at the end), a date picked on the calendar (screens refreshed at most about once a second: 10 days, 1 refresh), Infinite stopped with Stop (saved) | pass |
| `ProgressionTest` | a season: development outlook moves potential, contracts and yearly ratings recorded, popularity and prize pools, save / load keeps it all | pass |
| `PacingTest` | phone heat: 75 days with the old Replays setting on "every match" keep no replay (5,346 games); threads and rests by speed mode and heat level; the same world on one thread and on every thread gives identical results | pass |
| `DayPhaseProbeTest` (opt-in, `UEM_DAYPROBE=days`, `UEM_DAYPROBE_CFG=record` / `fast`) | the day as the app runs it, step by step: time per part, the longest main-thread step and the slowest steps, processor time | 150 days: replays on every series 250 s of processor time, none 175 s, Fast 117 s; slowest main-thread steps after the first days 70–95 ms on the build machine |
| `AllStarTest` | one season, seven games: every top league's all-stars (two per position) in a Bo7 bracket; squads rotate so every fit all-star plays | pass: 3–6 leagues per game, 52–178 rotation substitutions per event |
| `AiArtTest` | optional AI pictures: request bodies, both providers' answers and errors, 256 px WebP kept, list of what is missing | pass (no real provider called) |
| `LeagueRulesTest` | salary cap rules for every league, a hard cap refusing an over-cap offer, luxury tax collected = shared, the rule book; double round robin (each pair twice), third-place matches deciding third, stage MVPs, flatter prize shares | pass: 38 leagues (23 none, 10 hard, 5 soft); 54 third-place matches in 57 first splits |
| `RulesShotTest` | a league's Rule changes tab at phone width (build/screens/rule-changes.png) | pass |
| `QuickCalibrationTest` | the quick model against the full engines: the same series both ways (250 per game), how often the stronger team wins a game | pass: within 5 points in every game after calibration (MLBB 65 vs 62%, Wild Rift 55 vs 50, HoK 55 vs 59, LoL 58 vs 59, Dota 2 69 vs 68, VALORANT 62 vs 64, CS2 54 vs 52) |
| `QuickBoxScoreTest` | the quick model's box scores against the full engines (150 series per game): every statistic per player and game, kills / deaths / assists / rating by position, game length, rounds | pass: every statistic within about 10%, by position too |
| `LeagueFormatsTest` | gauntlet ladders, reviewed league formats (single round robin, 8-team double elimination, Bo3), Worlds by regular season, regional finals of every team left as a gauntlet, league-format reviews over 11 seasons | pass: 15 changes, each announced |
| `WorldPlayInTest` | one season, seven games: a play-in / wildcard before every world championship, played first, its top teams and only they go on, its MVP, the rule book, an older save getting it announced | pass: LoL decider 2 → 1 (main 16); MLBB and HoK 4 → 2 (main 14); Wild Rift, Dota 2, VALORANT 4 → 2 (main 16); CS2 4 → 1 (main 16) |
| Harness reloads | save + load at four points of a long career, state digest compared | see the long runs |

Not measured: frame times, jank, start-up time and memory on a phone (no device here). The harness reports
JVM heap after each season and save sizes instead.

### The save crash (April 2030 career)

The reported `OutOfMemoryError` came from encoding the whole world into one growing byte array before compressing
it (a 134 MB block requested at `ProtoBuf.encodeToByteArray`). Saves are now streamed in independent ~3 MB blocks
(format 2, `persist/ChunkedSave.kt`); old saves load and are rewritten on the next save; the previous save is never
touched by a failed write. Not tested on the phone that crashed (no device here): the format was tested on JVM
worlds of up to 12 simulated seasons and in the long harness runs below.

### 24-season run (December 2026 build)

Seven games, seed `qa-2`, 24 seasons (2027–2050) with the competition invariants checked every season and the world
saved and reloaded at four points (state digest compared): **3 tests OK, 0 failures**, 6,138 s on the JVM (with
the unit test suite running beside it). Heap after GC per season 285–766 MB (the one-off peak of the season-2038
reload point was 851 MB, against 960–1,010 MB in the earlier runs of the same seed; every season so far lower than
before). Saves (format 2): 24 MB in 2029, 39 MB in 2034, 56 MB in 2038, 100 MB for the final 2051 world (35,762
players, 339,051 fixtures); save + load at the reload points 2.7–5.6 s. The run was started before the final
morale / chemistry calibration (which changes match strength only, not saving or the competition rules).

### December 2026 build (national teams by recent form, academies from the ladder)

Full unit suite: 177 tests, 0 failures (15 opt-in probes skipped). New checks: academies start empty and every one
of 329 covers every position within 21 days from the solo queue ladders, signings 23 or younger (22–23 only for
amateurs), no senior free agent joins an academy through the roster filling or the market; a phone-sized
competition page starts below the followed-team strip. Release and debug APKs built and signature-checked; not run
on a device.

### December 2026 build (qualification notes, expansions, five nationalities, rating swings)

Full unit suite: 182 tests, 15 skipped (opt-in probes), 46 minutes: 177 passed, 5 failed. Two were already fixed when
the run ended (`BatchFixesTest`: a historical Karmine Corp Blue shared the real academy's name; `FormatsTest`: an old
expectation of no regional finals with four places). Three came from the new wave catching in LoL (`BoxScoreTest`:
losing mid laners 15% and supports 17% of lost games with 7+ deaths; `RoleDeathsTest`: mid above the ADC in kills;
`StaffTest`: elite staff 53%); catching is now for MLBB, HoK and Wild Rift only. Re-run after the fixes: those five,
`MobaBalanceTest` and the 15 other MOBA-playing tests pass (LoL losers' 7+ death games 13% / 14%, elite staff 60%).
New checks: off-season swings both ways with breakouts and slumps and little carry-over (`SwingTest`), expansion
teams from the history database or new divisions that start with no players (`ExpansionTest`), real academies,
five nationalities with naturalisation and no cap-tying, qualification notes for every qualifier. Release (5.1 MB,
not debuggable) and debug (20 MB) APKs built and signature-checked; not run on a device.

### December 2026 build (memory for long careers, saves while simulating, import limits)

Full unit suite: 211 tests, 17 skipped (opt-in probes), 0 failures, 67 minutes (alongside the heap soak below). The
nine tests that start the app and simulate in it (15 tests) re-ran after the room check between days was added: pass.
Seven engine-statistics tests had failed in the batch's first full run: new name pools had reshuffled every
generated world, and the tests measured too few games to tell the engine from the world. They now measure more
games, can run on other worlds (`UEM_SEED_SALT`), and moved limits only where several worlds measured the engine's
level (see UPGRADE_REPORT.md).

Memory, measured on a 2047 career (21 seasons; 32,073 players, 9,367 events, 281,331 fixtures) on the JVM with
collections forced between samples: open 490 → 296 MB; highest while opening 556 → 373 MB (the first time, converting
the save) and 326 MB after; highest while saving 523 → 321 MB. Within a season, memory grew by about 1 MB a
simulated day, mostly two speed caches: the draft's preferred characters (43.5 MB after 120 days; now at most three
lists a player) and the maps' walking distances (25.7 MB; now walkable cells only, about 16 MB for all of them, at the
same speed and with the same 400 games' results): 120 days take the career from 293 to about 361 MB (414 MB before).
On a 448 MB heap the career then ran 800 days through two season ends, both saved on one thread (7.0 and 8.5 s), with
a live heap of 333–398 MB (up to 426 MB before the room checks between days) and 354 / 378 MB after the two saves
(`HeapSoakTest`). New checks:
`SaveBindingTest` (the real app: a long simulation saves only at each season's end and into its own file, and
opening another career stops it and saves it first), `CodexFixesTest` (careers with one name, older shared
box-score folders, streamed backups, offer ids, Sim rest keeping the draft), `CompactTest` (old events, news and
solo queue weeks packed without losing anything; compact containers write the same save bytes), `ImportRulesTest`
(import limits over the whole roster, five-season naturalisation, nation choice per event). Release (5.3 MB, not
debuggable) and debug (20 MB) APKs built and signature-checked; not run on a device.

### December 2026 build (packed statistics, a season of grace for import limits, death timers by level)

Full unit suite: 231 tests, 21 skipped (opt-in probes), no failures, 52 minutes. The screen tests had been downloading
real pictures (see UPGRADE_REPORT.md); they now stay offline, and the seven of them ran again and pass. New tests: `RespawnTest` and `LevelCurveTest` (each MOBA's death timers by level and game time,
and shown levels that follow pro games; see UPGRADE_REPORT.md), `FanMarketTest` (fan bases grow toward their market and
settle back when above it), `PerfLogTest` (the performance log's summary and CSV); `ImportRulesTest` adds the season of
grace and `CompactTest` the packed season lines and event statistics. New opt-in probes: `RoundTripProbeTest` (a real
career saved, reloaded and every packed value compared by checksum), `DeathDiagTest` (every death with its place and
context), `StatCensusTest`, `ImportProbeTest`, and `DynastyProbeTest` (money, fans and dynasties over many seasons; it
now pages box scores to disk as the app does).

Memory on the 2047 career (21 seasons): the world takes 216 MB instead of 264, and 800 simulated days on a 448 MB heap
keep 286–356 MB live (333–398 MB before), with the speed caches dropped 8 times instead of 234 and the two season-end
saves taking 4.0 and 4.4 s (7.0 and 8.5 s) (`HeapSoakTest`). The 24-season run of all seven games (seed `qa-2`) reached
2050 in 35 minutes on the build machine; its money and dynasty results are in the known issues below. Release (5.3 MB,
not debuggable) and debug (20 MB) APKs built and signature-checked; not run on a device.

### December 2026 build (painted pictures for fictional content)

Full unit suite on the final code with the bundled pictures: 235 tests, 21 skipped (opt-in probes), no failures,
43 minutes; the eleven test classes that load or check pictures ran again after the last 40 pictures changed (22 tests,
no failures). `ArtPoolTest.bundledPicturesCoverEverything` now runs instead of being skipped: the 557 bundled pictures
match their index, cover every class, item object, rune word, spell, drake, gun, origin and club word, and no real
player or club in a world of real teams gets one (see UPGRADE_REPORT.md). Every picture was reviewed by eye on contact
sheets and enlarged crops; 114 were replaced by a redraw. Release (8.8 MB, not debuggable) and debug (20.8 MB) APKs
built and signature-checked; not run on a device.

## 4. Known issues

| Priority | Issue | Reproduce | Why it is not fixed here |
|---|---|---|---|
| fixed (later) | CS2 Nuke: attackers won about 13 % of rounds | `UEM_MAPSTATS=24 UEM_MAPSTATS_ONLY=cs2:nuke …MapStatsProbeTest` | Squeaky and Hut doors added, then a calibrated holding edge (`holdScale` in `maps_topology.json`, with its sweep): 42 %. Summit (66 → 47 %) and Corrode (62 → 48 %) calibrated the same way |
| fixed (December 2026) | The richest organisation grew fast in very long careers | 24-season run, seed `qa-2`, all seven games (`UEM_DYN=1 UEM_DYN_SEASONS=24 …DynastyProbeTest`): richest balance 49–59 M from 2034 and 53.2 M in 2050 (before: 57.5 M in 2038, 66 M in 2039, 489 M in 2050); median 0.15 → 3.9 M, slowing | fan bases grow toward their organisation's market (reputation, region economy, the games' popularity there, divisions) and drift back when above it; every fan gain shrinks as the market fills, and merchandise, fan events and streams follow fans (`FanMarketTest`) |
| medium (improved) | League dynasties | same 24-season run: most titles by one club per league 46/35/34/30/29/29 of 72 (59/55/53 before); LEC 19, WR SEA 18, LPL 24, LCK 15 of 72 | dominant clubs no longer buy other clubs' players and can lose theirs to rivals; the clubs still on top are mostly in fictional leagues (AMERPL, APNC, CNPL), built from their own academies |
| fixed (later) | Money accumulated at the top | same run: richest organisation 95.5 M → 57.6 M, flat from 2033 | AI owners take 3 % a month of cash above a two-year reserve (`Economy.OWNER_SHARE`) |
| fixed (later) | One map pool for every season | `MapPoolsTest` | major patches rotate the pools (real maps return, fictional maps are released), in force next season; More → Maps |
| medium (recorder added) | No device profiling | on a phone: Settings → Performance log (DEVICE_PROFILING.md) | the app now records day times, pacing, thermal status and headroom, battery temperature, processor use, memory and frame times on the phone, with a shareable summary and CSV and a 15-minute test; no phone or emulator here, so no recording has come back yet |
| low | The quick model (fast simulation, second-tier leagues) and the positional engine give different results for the same seed by design | — | by design: whichever model played a series, its stored record is what every screen shows |
| by design (December 2026) | Simulated matches keep no 2D replay (they heated phones); only series watched live keep one | Watch → Watched live | asked for; the 2D engines are unchanged and watched live |
| medium (recorder added) | Phone heat and lag measured only on the build machine | `DayPhaseProbeTest`; on a phone, Settings → Performance log | the performance log above records the thermal readings (Android 10+ status, Android 11+ headroom), frame times and battery temperature; waiting for a recording from a phone |
| medium (improved) | MLBB, HoK and Wild Rift: winners die more often than in pro games (winners' deaths / losers' 0.73 / 0.82 / 0.70 over 600 games in the final December 2026 build; 0.76–0.81 before; pro games about 0.5) | `FightOutcomeTest` (build/fights.txt), `BoxScoreTest` | longer, level-based death timers, hunts that follow the two sides' strength, more vision for the team ahead and lone farmers who wait out of the enemy tower's reach; the test holds every MOBA to 0.8 again (HoK 0.85). Deaths in the side lanes, away from the team fights, still follow the result less than in pro play |
| medium (improved) | A long career's memory still grows every season | `HeapSoakTest` with `UEM_TEST_HEAP=448m` | players' season lines and finished events' player statistics are now packed in memory, nothing deleted: on the 2047 career (21 seasons) the world takes 216 MB instead of 264, and 800 simulated days on a 448 MB heap keep 286–356 MB live (333–398 before), with the speed caches dropped 8 times instead of 234. New players, events and records still add to it each season; retired players' other records (solo queue history, proficiencies, ability history) are the next to pack. Not measured on a phone |
| medium (investigated) | MLBB, HoK and Wild Rift: the losing side shows more creep score a minute than the winners (winners −17 / −35 / −24 % in the final December 2026 build, 200 games each; LoL −7 %, Dota 2 +2 %); gold still follows the result in every position | `UEM_FARM=1 UEM_FARM_N=200 …FarmDiagTest` | the winners' waves are pushed into the losers' half and cleared there by the losers (HoK 143 cs a game), while the losers' waves mostly die to the winners' minions with no winner near. Four changes were tried and taken out (tower kills credited to defenders, catching waves during objectives, catching deeper, a team behind farming at its towers): none closed it. Needs the team ahead to keep its side lanes pushed between objectives (how the map is played after laning) |
