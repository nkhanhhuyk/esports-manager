# Handover

The latest state for whichever agent works next. Rewrite this file at every handover (AGENTS.md §5); older
handovers live in `docs/SESSIONS/`.

## Header

| | |
| --- | --- |
| Outgoing agent | Claude Code (cloud session) |
| Incoming agent | not known yet (Codex or Gemini when the owner switches) |
| Written | 16 Dec 2026 |
| Branch | `claude/ultimate-esports-manager-et6ogw` (the working branch; `main` is behind it) |
| Latest code commit | `d764b79` (BC10: the full suite's three failures). Later commits change docs only |
| APKs | built from `d764b79` (see §6) |
| Working tree | clean after each commit; build outputs and `native-android/release/` are git-ignored |

The owner's requests of 10–15 Dec 2026 are finished, and so are the three full-suite failures found afterwards (BC10).
No task is half-done.

## 1. Summary of the session

Task IDs are those of `docs/TASK_BOARD.md`; numbers and method for each are in
`native-android/docs/UPGRADE_REPORT.md`, forty-sixth follow-up.

* **BC1 fights and farm**: winners' deaths / losers' now 0.54–0.69 (was 0.60–0.82; pro games about 0.5); team creep
  score of winners against losers −2 % to +3 %, except Honor of Kings −12 % (was −35 %). `FightOutcomeTest` holds
  every game to 0.75.
* **BC2** drawn pictures while the painted ones load; **BC3** More → World → Transfers page (Year / Split / League,
  game tabs, contract ends and free-agent signings).
* **BC4 ratings and MVPs by position**: every position averages 1.00 a game with the same gap between wins and
  losses; awards measured against the player's own position with a running balance; MVP shares 17–24 % per position
  over the five MOBAs. Supports are not rated high more often than others.
* **BC5** drafts and tier lists follow the patch metas; **BC6** upset rates measured, realistic.
* **BC7 national call-ups**: academies count less in selection; over two seasons the academy players called up were
  better than every tier-1 player of their nation and position left out in all but 1–3 of about 700 cases.
* **BC8 academies**: generated ladder prospects stay under the region's senior bar (senior-level academy signings
  69 → 0 over two seasons); AI clubs promote between windows from the second season. Remainder in KNOWN_ISSUES.
* **BD2** no blocking pages for squad naming and the season's close; **BD3** nationalities only from clubs in that
  country; **BD4** men only; **BE2** GOAT / Hall of Fame filter (League, Nation, Competition); **BE1** collaboration
  docs; **BF1** the owner's agent-skill library in `.agents/skills/`.
* **BC10 the full suite's three failures** (on `37a31f6`, fixed in `d764b79`):
  * bot carries again take about as many kills as mid laners or more in LoL and Dota 2 (class weights, mid's kill
    priority, kill credit, the carry's threshold);
  * series momentum is 2 % a game of lead, so 6.7 % of 2-0 leads are reversed (pro play about 5–7 %);
  * VALORANT's hand-set flex kill multipliers are protected from table re-measurements (`QuickTables.HAND_K`).

## 2. Important files changed in this batch

| File | Change |
| --- | --- |
| `sim/MobaEngine.kt`, `sim/QuickTables.kt` | BC1: form on the day, items that multiply, less catch-up experience, super waves, last hits under the defenders' tower, wave catching during objectives, counter-jungling, dives that read death timers; quick tables re-measured |
| `sim/Context.kt` | BC4: `StatBook.resultShift` (same win/loss gap in every position), per-position spread calibration |
| `comp/FairAward.kt` (new), `comp/Competitions.kt`, `mgmt/Career.kt` | BC4: awards measured against the player's own position, running balance per game |
| `sim/Draft.kt`, `titles/RoleMeta.kt`, `mgmt/Meta.kt` | BC5: role metas in picks and lists, patch strength, deny picks, live tier list |
| `mgmt/Nations.kt` | BC7: academy level and form count less (`tierLevel`); BD2: `dailySteps`; BD3: `migrate` level 3 |
| `mgmt/Academies.kt`, `mgmt/Market.kt` | BC8: `seniorBar`, `aiMoveUp` (windows and, from the second season, monthly between them), `discover` capped under the bar |
| `ui/TransfersScreen.kt` (new), `ui/Pics.kt`, `ui/ArtPool.kt` | BC3 Transfers page; BC2 drawn pictures while loading |
| `mgmt/Naturalise.kt`, `model/Model.kt` (`Team.country`), `gen/WorldGen.kt`, `mgmt/Extras.kt` | BD3: seasons count toward the club's own country |
| `game/Advance.kt`, `ui/GameVm.kt` | BD2: squad naming and season close as main-thread steps |
| `mgmt/MaleOnly.kt` (new), `gen/NameBank.kt`, `mgmt/Circuits.kt` | BD4: men only, old saves converted once |
| `mgmt/LegacyFilter.kt` (new), `mgmt/HistoryBook.kt`, `mgmt/Legacy.kt`, `ui/Directory.kt`, `ui/StaffUi.kt`, `ui/Detail.kt` | BE2: the filter |
| `titles/RoleMeta.kt`, `sim/MobaEngine.kt`, `sim/Context.kt`, `sim/QuickTables.kt` | BC10: `classKill` (`CK_MM`, `CK_MAGE`), `MID_PRIO`, `CREDIT`, `HOG_CARRY`, `TeamContexts.MOMENTUM`, `QuickTables.HAND_K`; each new constant keeps an environment override for tuning probes |
| tests | `FightOutcomeTest` (limit 0.75), `RoleAwardsProbeTest` (env-gated probe: ratings, awards, call-ups, academies), `ClubCountryTest`, `MaleOnlyTest`, `LegacyFilterTest`, `ui.LegacyFilterShotTest`, `StepsEquivalenceProbeTest`; BC10: `ComebackProbeTest` pools three worlds (`UEM_COMEBACK_SEEDS`) and reports favourites' series wins, `RoleDeathsTest` prints kills by hero class, `QuickTableProbeTest` keeps `HAND_K` references |

Paths are under `native-android/app/src/main/java/dev/uem/em/` (tests under `…/src/test/…`). Check exact file
names with `git show --stat` on the batch's commits (`33d3f5d` to `d764b79`).

## 3. Unfinished work, in priority order

Nothing the owner asked for is unfinished. The open problems below are all in `docs/KNOWN_ISSUES.md`, with how to
measure each.

**Recommended next task**, if the owner has no new request: item 1. It is the remainder of the owner's own complaint
about good players stuck in academies.

1. **Academy build-up between windows.** Academy players who outgrow every senior of their position still build up
   between windows: 0–13 per game a month in the second season, and 11–41 per game by November in the frozen first
   season.
   * The players counted were not broken down further.
   * Not checked: whether prospects grow too fast against real seniors in the first season.
   * Measure with `UEM_AWARDS_PROBE=1 UEM_AWARDS_DAYS=800 …RoleAwardsProbeTest` (about 7 minutes; writes
     `app/build/role-awards.txt`).
2. **Medium priority:**
   * memory still grows every season of a long career;
   * phone heat and lag are measured only on the build machine (this needs a performance log from the owner);
   * league dynasties in fictional leagues;
   * in Mobile Legends' mage APC meta, only about a third of gold laners switch to a mage.
3. **Low priority:**
   * the quick model's tables still have the 10 Dec kill shares (LoL mid above the bot carry): re-measure with
     `UEM_QTABLE=200 …QuickTableProbeTest`, keeping the comments and `HAND_K` references in `QuickTables.kt`;
   * LoL's kill order passes `RoleDeathsTest` with little room (3.42 against 3.52, the test needs 3.34);
   * Honor of Kings: the losers still show more creep score a minute (−12 %);
   * winners' deaths are a little above pro games (0.54–0.69 against about 0.5);
   * a few season-close steps take up to ~0.27 s on the main thread;
   * the GOAT filter's and the men-only conversion's limits;
   * the unfiltered GOAT rankings count play-in wins as trophies.

## 4. Bugs and blockers

* Creating GitHub releases is refused in Claude Code sessions (HTTP 403). The owner adds releases by hand, or another
  agent with permission does (`docs/BUILD_AND_TEST.md` → Releases).
* The APK signing key exists only in Claude Code's environment: APKs built by another agent are signed with another
  key and cannot install over the owner's app; the owner must export saves first (`AGENTS.md` §8).
* AI Horde art scripts need the owner's key as a network secret of the environment (`scripts/art/README.md`); never
  in a file or the chat.
* Open issues: `docs/KNOWN_ISSUES.md`.

## 5. Tests

* Full unit suite on `37a31f6` (16 Dec, 58 minutes): 247 tests, 25 skipped (opt-in probes), 3 failed: the engine
  statistics fixed in `d764b79` (BC10).
* On `d764b79`: `RoleDeathsTest`, `ClassKillsTest`, `ComebackProbeTest` pass; `FightOutcomeTest`, `BoxScoreTest` and
  `QuickBoxScoreTest` passed on the same kill settings with the old momentum.
* Full unit suite on `d764b79`: started 16 Dec (result below when it finishes).
* Measurements on 15 Dec: `FightOutcomeTest`, `UEM_FARM=1 UEM_FARM_N=200 …FarmDiagTest` (code of `643b40c`; the
  engines are unchanged since `33d3f5d`); `UEM_AWARDS_PROBE=1 …RoleAwardsProbeTest` for 368 days (`643b40c`) and
  800 days (three runs: `643b40c`, with promotions between windows, and `37a31f6`).
* Targeted tests earlier in the batch (each on its commit): `ClubCountryTest`, `NationsTest`, `MetaTest`,
  `DraftAdaptTest`, `DraftVarietyTest`, `PickVarietyTest`, `BatchFixesTest`, `ImportRulesTest`, `StaffTest`,
  `LegacyFilterTest`, `ui.LegacyFilterShotTest`, `HistoryTest`, `ui.LinkAuditTest`, `MaleOnlyTest`, `ui.ArtPoolTest`,
  `NamesTest`, `CircuitTest`, `CountryCircuitTest`, `MgmtTest`, `SeatsTest`, `SeasonTest`, `ui.SimLoopTest`,
  `ui.SaveBindingTest`, `StepsEquivalenceProbeTest`, `DayPhaseProbeTest`: all passed.
* Not done: anything on a phone.

## 6. Build and APK status

Interim pairs sent in the chat on 15 Dec: `671a339` and `643b40c`; on 16 Dec: `37a31f6`. Final pair of the batch:
`d764b79` (release 9.0 MB, debug 24.7 MB), signed with the usual key (checked with `apksigner`) and sent in the chat;
copies in `native-android/release/` (git-ignored). No GitHub release (refused for this session type).

## 7. Decisions and risks

* Decisions of this batch are in `docs/DECISIONS.md` (club country for naturalisation; draft knob values; kill credit
  and series momentum).
* The first season stays frozen (no transfers and no promotions inside organisations), as the owner asked earlier;
  academy players who outgrow their seniors in that season move up in the first window.
* BD4 renames fictional people in old saves once (ids, handles and histories kept; real people never renamed).

## 8. How to resume

1. Read `AGENTS.md`, this file and `docs/TASK_BOARD.md`; `git fetch` and check the branch for newer commits.
2. Build and run a few tests to check the environment (`docs/BUILD_AND_TEST.md`).
3. Wait for the owner's next request; if none, the open problems in §3 are approved work (`docs/ROADMAP.md`).
4. Build both APKs at the end of each finished task group and deliver them (`AGENTS.md` §8).
