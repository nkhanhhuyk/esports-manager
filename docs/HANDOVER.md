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
| Latest code commit | `fad1ab5` (BC10, second part: kill shares, heroes who never shopped, bot-lane hybrids). Later commits change docs only |
| APKs | built from `fad1ab5` and sent in the chat (see §6) |
| Working tree | clean after each commit; build outputs and `native-android/release/` are git-ignored |

The owner's requests of 10–16 Dec 2026 are finished, and so are the full-suite failures found afterwards (BC10, two
rounds). No task is half-done.

## 1. Summary of the session

Task IDs are those of `docs/TASK_BOARD.md`; numbers and method for each are in
`native-android/docs/UPGRADE_REPORT.md`, forty-sixth follow-up.

* **BC1 fights and farm**: winners' deaths / losers' now 0.55–0.68 (was 0.60–0.82; pro games about 0.5); team creep
  score of winners against losers −2 % to +3 %, except Honor of Kings −12 % (was −35 %). `FightOutcomeTest` holds
  every game to 0.75.
* **BC2** drawn pictures while the painted ones load; **BC3** More → World → Transfers page (Year / Split / League,
  game tabs, contract ends and free-agent signings).
* **BC4 ratings and MVPs by position**: every position averages 1.00 a game with the same gap between wins and
  losses; awards measured against the player's own position with a running balance; competition, stage and finals
  MVP shares 17–24 % per position over the five MOBAs. Supports are not rated high more often than others.
* **BC5** drafts and tier lists follow the patch metas; **BC6** upset rates measured, realistic.
* **BC7 national call-ups**: academies count less in selection; over two seasons the academy players called up were
  better than every tier-1 player of their nation and position left out in all but 1–3 of about 700 cases.
* **BC8 academies**: generated ladder prospects stay under the region's senior bar (senior-level academy signings
  69 → 0 over two seasons); AI clubs promote between windows from the second season. Remainder in KNOWN_ISSUES.
* **BD2** no blocking pages for squad naming and the season's close; **BD3** nationalities only from clubs in that
  country; **BD4** men only; **BE2** GOAT / Hall of Fame filter (League, Nation, Competition); **BE1** collaboration
  docs; **BF1** the owner's agent-skill library in `.agents/skills/`.
* **BC10 the full suite's failures**, two rounds:
  * on `37a31f6`, fixed in `d764b79`: bot carries out-killed by mid laners in LoL and Dota 2 once drafts followed the
    metas; 9.1 % of 2-0 leads reversed (now 6.6 %); VALORANT's hand-set flex kill multipliers overwritten by table
    re-measurements (`QuickTables.HAND_K`);
  * on `d764b79`, fixed in `fad1ab5`: the carry took 39 % of its team's kills in Honor of Kings and Dota 2 (now 31–37 %
    for the largest share in every MOBA); a Wild Rift support ended a game with no item (heroes now go home to buy
    after three minutes away when they can afford their next item); Senna and Seraphine at bot were treated as
    supports (`RoleMeta.playFamily`).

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
| `titles/RoleMeta.kt`, `sim/MobaEngine.kt`, `sim/Context.kt`, `sim/QuickTables.kt` | BC10 (`d764b79`): `classKill`, `MID_PRIO`, `CREDIT`, `TeamContexts.MOMENTUM`, `QuickTables.HAND_K` |
| `titles/RoleMeta.kt`, `sim/MobaEngine.kt`, `sim/QuickSim.kt` | BC10 (`fad1ab5`): `CK_MM` 1.2, `CK_MAGE` 0.8, `HOG_CARRY` 0.38, `SHOP_AWAY` 180 with `Hero.baseAt`, `RoleMeta.playFamily` (full engine and quick model). Every tuning constant keeps an environment override for probes |
| tests | `FightOutcomeTest` (limit 0.75), `RoleAwardsProbeTest` (env-gated probe: ratings, awards, call-ups, academies), `ClubCountryTest`, `MaleOnlyTest`, `LegacyFilterTest`, `ui.LegacyFilterShotTest`, `StepsEquivalenceProbeTest`; BC10: `ComebackProbeTest` pools three worlds (`UEM_COMEBACK_SEEDS`), `RoleDeathsTest` prints kills by hero class, `QuickTableProbeTest` keeps `HAND_K` references, new probe `ItemProbeTest` (`UEM_ITEMPROBE`: heroes with no item, one item or at most two, by position); the kill tests use `RoleMeta.playFamily` |

Paths are under `native-android/app/src/main/java/dev/uem/em/` (tests under `…/src/test/…`). Check exact file
names with `git show --stat` on the batch's commits (`33d3f5d` to `fad1ab5`).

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
   * **Mobile Legends and Honor of Kings: buy items anywhere.** Both real games let players buy anywhere on the map;
     the engine makes their heroes go home to buy, like LoL and Wild Rift. The rules already have a courier path for
     Dota 2: `courier` in `MobaEngine.RULES` (the `"mlbb"` and `"hok"` entries have it `false`), shopping every 60 s
     anywhere in the hero tick (`if (R.courier && now % 60 == 0) shop(h)`); the recall rule below it ("Go home when low
     (or rich in the early game)") would then also need to skip courier titles for the "rich" case, and real players
     buy almost at once, so a shorter interval may fit better. Changing it moves gold, fights and kill shares in two games: run `RoleDeathsTest`,
     `KillSpreadTest`, `FightOutcomeTest`, `ObjTallyTest`, `ComebackProbeTest`, `MobaBalanceTest` and
     `UEM_ITEMPROBE=30 …ItemProbeTest` before and after, then the full suite;
   * memory still grows every season of a long career;
   * phone heat and lag are measured only on the build machine (this needs a performance log from the owner);
   * league dynasties in fictional leagues;
   * in Mobile Legends' mage APC meta, only about a third of gold laners switch to a mage.
3. **Low priority:**
   * the quick model's tables still have the 10 Dec kill shares (mid above the carry in MLBB and Honor of Kings, even
     in LoL): re-measure with `UEM_QTABLE=200 …QuickTableProbeTest`, keeping the comments and `HAND_K` references in
     `QuickTables.kt`;
   * LoL's kill order passes `RoleDeathsTest` with little room (3.53 against 3.58, the test needs 3.40);
   * supports end some mid-length games with at most two items (Wild Rift 41 of 136 games of 15+ minutes);
   * LoL league games average 39 minutes on the full engine (pro play about 32);
   * Honor of Kings: the losers still show more creep score a minute (−12 %);
   * winners' deaths are a little above pro games (0.55–0.68 against about 0.5);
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

* Full unit suite on `37a31f6` (16 Dec, 58 minutes): 247 tests, 25 skipped (opt-in probes), 3 failed: engine
  statistics fixed in `d764b79`.
* Full unit suite on `d764b79` (16 Dec, 60 minutes): 247 tests, 25 skipped, 2 failed (`KillSpreadTest`,
  `ObjTallyTest`): fixed in `fad1ab5`.
* On `fad1ab5`, run together before the commit: `BoxScoreTest`, `ClassKillsTest`, `ComebackProbeTest`,
  `FightOutcomeTest`, `ItemProbeTest`, `ItemsTest`, `KdaTest`, `KillSpreadTest`, `ObjTallyTest`, `PacingTest`,
  `QuickBoxScoreTest`, `RoleDeathsTest`: all passed.
* **Full unit suite on `fad1ab5`** (16 Dec, 61 minutes): 248 tests, 26 skipped (opt-in probes, now including
  `ItemProbeTest`), **no failures**. `MobaBalanceTest` there: average lengths MLBB 14.2, Wild Rift 16.4, Honor of
  Kings 13.7, LoL 27.4 (21–31), Dota 2 32.2 minutes for its lopsided pairs.
* Measurements on 15 Dec: `FightOutcomeTest`, `UEM_FARM=1 UEM_FARM_N=200 …FarmDiagTest` (code of `643b40c`);
  `UEM_AWARDS_PROBE=1 …RoleAwardsProbeTest` for 368 days (`643b40c`) and 800 days (three runs: `643b40c`, with
  promotions between windows, and `37a31f6`).
* Targeted tests earlier in the batch (each on its commit): `ClubCountryTest`, `NationsTest`, `MetaTest`,
  `DraftAdaptTest`, `DraftVarietyTest`, `PickVarietyTest`, `BatchFixesTest`, `ImportRulesTest`, `StaffTest`,
  `LegacyFilterTest`, `ui.LegacyFilterShotTest`, `HistoryTest`, `ui.LinkAuditTest`, `MaleOnlyTest`, `ui.ArtPoolTest`,
  `NamesTest`, `CircuitTest`, `CountryCircuitTest`, `MgmtTest`, `SeatsTest`, `SeasonTest`, `ui.SimLoopTest`,
  `ui.SaveBindingTest`, `StepsEquivalenceProbeTest`, `DayPhaseProbeTest`: all passed.
* Not done: anything on a phone.

## 6. Build and APK status

Interim pairs sent in the chat on 15 Dec: `671a339` and `643b40c`; on 16 Dec: `37a31f6` and `d764b79`. Final pair of
the batch: `fad1ab5` (release 9.0 MB, debug 24.7 MB), built after its full suite passed, signed with the usual key
(checked with `apksigner`; certificate SHA-256 `8b4d41b1…ababfb`) and sent in the chat; copies in
`native-android/release/` (git-ignored). The new code is in both (their app dex files differ from `d764b79`'s and
contain `RoleMeta.playFamily`). No GitHub release (refused for this session type).

## 7. Decisions and risks

* Decisions of this batch are in `docs/DECISIONS.md` (club country for naturalisation; draft knob values; kill credit,
  series momentum, the shopping rule and bot-lane hybrids).
* The first season stays frozen (no transfers and no promotions inside organisations), as the owner asked earlier;
  academy players who outgrow their seniors in that season move up in the first window.
* BD4 renames fictional people in old saves once (ids, handles and histories kept; real people never renamed).
* Engine statistics move by a few per cent with any engine change (one simulated world per test). `RoleDeathsTest`'s
  LoL kill order is the closest to its limit; check it first after touching the MOBA engine.

## 8. How to resume

1. Read `AGENTS.md`, this file and `docs/TASK_BOARD.md`; `git fetch` and check the branch for newer commits.
2. Build and run a few tests to check the environment (`docs/BUILD_AND_TEST.md`).
3. Wait for the owner's next request; if none, the open problems in §3 are approved work (`docs/ROADMAP.md`).
4. Build both APKs at the end of each finished task group and deliver them (`AGENTS.md` §8).
