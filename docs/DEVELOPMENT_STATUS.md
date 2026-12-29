# Development status

Last shipped builds as of **29 Dec 2026** (code at `7fdd7f4`: the seventeen features chosen on 25 Dec and Codex's PH1 to PH3; four APKs of the two
editions built and sent; see `docs/CHANGELOG.md`). Update it when a batch is finished. "Verified" means tests or measurements that were actually run; nothing has
been run on a real phone by an agent (since the third build of 25 Dec each one is opened on a virtual phone).

## Batch of 25 Dec 2026 (owner's requests): finished, sent on 29 Dec

First the start-up crash of that day's first two builds (`2273f37`, sent at once), then Claude Code's five suggestions (a national team to coach,
live draws, a practice room, Pick'em, open trials) and Codex's twelve (NF124 to NF135). All of them are optional and none stops Continue by
itself. `docs/TASK_BOARD.md` (QH table), `docs/SESSIONS/2026-12-25-claude-code.md` (what was found, measurements and test runs),
`docs/GAME_MECHANICS.md` → The features of 25 Dec 2026 (how each works). Codex's career histories, coach reports, Android Back and open places at
the internationals came with it (`docs/SESSIONS/2026-12-26-codex.md`); the test runs and the build: `docs/SESSIONS/2026-12-29-claude-code.md`.
Version 3 (two fictional 6v6 games, a new design) is Codex's (`docs/DECISIONS.md`).

## Batch of 24 Dec 2026 (owner's requests): finished, sent on 25 Dec

First message: the phone's long pauses (`5458b15`), running an amateur club, the leagues of 23 Dec joining running careers, lineup
fit, AI clubs signing for synergy, national open cups, about 45 clubs' true home countries. Second message: amateur competition
pages with box scores, awards and past years, 1,093 of the 1,747 past teams' real badges, contracts and windows by the calendar
year, the OP tier, varied scrims, links to national teams, tidier team pages, photos that load by themselves. Then a long round of
checks: every page of all seven games, words and hero names that opened somebody's page, numbers of quick games, older careers.
`docs/TASK_BOARD.md` (first two tables), `docs/SESSIONS/2026-12-24-claude-code.md` (what was found, measurements and test runs).

## Batch of 23 Dec 2026 (owner's requests, second build, sent on 24 Dec): finished

Teams of the past in the amateur leagues and in the places of made-up clubs, positions as a soft lock, varied scrims,
blind pick, coach pages, skin rules, long tables drawn row by row, 18 % less memory; the squad's tactics and training
settings back in reach:
`docs/TASK_BOARD.md` (23 Dec table), `docs/SESSIONS/2026-12-23-claude-code.md` (measurements and test runs),
`docs/CHANGELOG.md` (for the player).

## Batch of 22–23 Dec 2026 (owner's requests): finished

What was asked, what was done and where: `docs/TASK_BOARD.md` (first table), `docs/SESSIONS/2026-12-22-claude-code.md`
(with the measurements and the test runs), `docs/CHANGELOG.md` (for the player). On `4d0d7a0`
256 of 259 test classes pass in one run and the other three alone; the Arena screens, timing, memory and older-career checks
are in the session report.

## Codex's work of 18–22 Dec (merged on 22 Dec as `085c0ef`, built on 23 Dec)

22 Dec · On-demand history reduced retained JVM heap on two generated seven-title snapshots from 116 and 148 MiB to 102 and 118 MiB. Original and Arena each passed 102 targeted tests including all six paging cases. Both link audits were clean. Mapped pages use temporary storage. See [measurements and remaining checks](SESSIONS/2026-12-22-codex.md).

22 Dec · At f26644e, Original and Arena each passed 105 targeted tests with both link audits clean. Shared keys reduced estimated retained memory on a fixed test career by 11 MB. Another 740 days and a reload succeeded. Longer-term growth and league dynasties remain open. [Session and measurements](SESSIONS/2026-12-22-codex.md). The [6v6 discussion](LONG_TERM_VISION.md) is documentation only.

21 Dec · Original full suite at 0dc9cf8 passed 371, skipped 28 and failed 0. Arena at 708357b (same game code) passed 112 targeted checks plus 2 AllStarTest cases with no skips or failures. Both link audits found zero untappable names and zero squeezed labels. Awaiting integration and signed builds by Claude Code. See HANDOVER.md.

Code for the 78 selected IDs is on `codex/next-features` through cc6c6b4. NF57 and NF71 remain excluded. See the [feature list](FEATURE_IDEAS.md) and [20 Dec checks](SESSIONS/2026-12-20-codex.md) for scope and limitations.

21 Dec · NF61 ProgressionTest and AudienceTest passed on both editions. AiArtTest also passed with the required Java module access. Reduced the HoK quick simulation strength factor from 1.15 to 0.90 after measuring four worlds. The worst gap fell from 6.18 to 3.86 percentage points in the probe. Default HoK results rounded to 59% full vs 62% quick after the change.

21 Dec · At 83482db both editions passed 80/80 targeted JUnit checks, including all three previously failing cases. Both link audits found zero untappable names and zero squeezed labels. The later full Original run passed at 0dc9cf8. [Tests and build handoff](SESSIONS/2026-12-21-codex.md).

Both editions passed the expanded LinkAuditTest at 84cec17 with UEM_LINKS=1, zero untappable names and zero squeezed labels. Both passed 20/20 engine and 4/4 integration checks. Arena passed 158/158 selected checks. Original passed 157/158 before the audit fix. Both expanded screenshot runs passed. The unfiltered Original Gradle run was interrupted during MentorTest. An independent JUnit run of all 241 compiled Original test classes recorded 359 passes, 28 assumption skips and three failures. See the [21 Dec session](SESSIONS/2026-12-21-codex.md) for diagnosis and retests. No device or APK checks by Codex. See the [session report](SESSIONS/2026-12-20-codex.md).

Both Original and Arena passed 94/94 selected tests each at 49c8ff6 (82 UI, management and save checks plus 12 engine checks). No skips. Both link audits found zero untappable names and zero squeezed labels. Full unfiltered suite, device, emulator and APK builds not run for this batch. All eight named features are pushed and await Claude Code integration.

NF33, NF35 and NF38–40 are on the branch for both editions. At a5d3968 both editions passed 86/86 each (74 UI, save and management checks plus 12 engine checks), zero skipped. Both link audits reported zero untappable names and zero squeezed labels. See the [19 Dec report](SESSIONS/2026-12-19-codex.md).

NF10–25 and NF28–31, game reports, long-career features and rating indexes are implemented. At 402e5d9, Original passed 92/92 and Arena passed 92/92 (70 + 22 in separate runs), zero skipped. Both link audits were clean. The release clause headline regression was fixed and the national roster test passed on rerun. HeapSoakTest passed 720 days at 448 MB, ending at 208 MB live. The [task board](TASK_BOARD.md) tracks scope.

NF6–NF9 await integration and signing by Claude Code. Original and Arena each passed 65/65, zero skipped, at e0f31f5. The four feature classes ran alongside ui.* (including ClubReportsTest), FaceLooksTest and SaveFormatTest with UEM_LINKS=1. Both audits reported zero names without a tap target and zero squeezed labels.

NF1–NF5 are implemented in both editions. Both editions passed 82/82 focused checks at b1c0159. Both link audits were clean. Later history packing checks at 57115f2 are recorded in the session report. The expanded navigation test exposed a Prepare for Match failure and the audit found two unlinked event labels. Both were fixed. CX4 is partially complete. See the [18 Dec session record](SESSIONS/2026-12-18-codex.md) for exact runs, regressions, and the interrupted full suite. No APK from Codex.

## Arena edition · UI4 merged and built

UI3 merged on 16 Dec (`35efa83`). Codex's UI4 rebuild (`codex/ui4-studio`, code `129fac7`, tip `255a0c7`) was merged on
17 Dec as `8475be3` and built in both editions (FIN2). The original edition is still built and kept. Codex's checks:
52/52 per edition with link audits. After the merge, Arena's screen tests ran 55 tests with one failure in a new test of this batch (fixed: it clicked a tab by its text), and the full suite passed (below). The [report and screenshots](SESSIONS/2026-12-17-codex.md)
are Codex's. The owner compares the two installs; nothing was tried on a phone by an agent.

## Overall

* The **native Android app** (`native-android/`, Kotlin + Jetpack Compose) is the game the owner plays. It is
  feature-complete for a long single-player career across seven games (see `docs/PROJECT_OVERVIEW.md` and
  `docs/GAME_MECHANICS.md`), with 50 follow-up batches documented in `native-android/docs/UPGRADE_REPORT.md`.
* The **web version** (repository root, TypeScript) is the older edition; it is kept and not developed further.
* Saves: streaming chunked format with migrations; old saves are migrated on load (`docs/ARCHITECTURE.md`).
* Full unit suite on `37a31f6` (16 Dec 2026): 247 tests, 25 skipped (opt-in probes), 3 failed (engine statistics,
  fixed in `d764b79`, task BC10 below). On `d764b79`: 247 tests, 25 skipped, 2 failed (fixed in `fad1ab5`). **On
  `fad1ab5`: 248 tests, 26 skipped, no failures (61 minutes).** On `285a5ae` (FC2 and CX2): 262 tests, 26 skipped, 1
  failed, the wall-clock comparison in `FeaturesTest` (a slower machine, not slower code: timed back to back, the old
  code was as slow; it passes on its own; `docs/KNOWN_ISSUES.md`). **On `ab36b93` (17 Dec batch; later commits add
  only tests and docs): 160 classes, 281 tests, 26 skipped, 1 failed (53 minutes)**: `RoleDeathsTest`, Dota 2's bot carry
  9.21 kills a game against the mid's 9.77 (the test asks for at least 0.95 × the mid). No change of the batch touches
  Dota 2's fights; on five worlds the ratio is 0.94, 1.12, 1.07, 1.22, 0.94 (pooled 1.05), so one world is too small a
  sample (`docs/KNOWN_ISSUES.md`; the limit was not changed).
  **On `5354b7c` (UI4 merged and the evening fixes): 168 classes, 295 tests, 28 skipped, no failures (79 minutes)**, with
  the link audit on (0 names that cannot be tapped). `RoleDeathsTest` now pools three worlds (RD1).

## Batch of 17 Dec 2026, evening (owner's requests): finished

| Area | State | Verified by |
| --- | --- | --- |
| UI4 merged into the working branch (FIN2) | done | Arena screen tests after the merge (`ui.*`, `FaceLooksTest`, `UEM_LINKS=1`): 55 tests, 1 failure in a new test (`ui.NationalPagesTest` clicked a tab by its text), fixed; then passed in both editions |
| Search freeze and crash (SR1) | done | `ui.SearchTest` (2): reproduced the crash first; scoring unchanged over 246,829 name/query pairs |
| National squads of every season (NS1) | done | `NationalHistoryTest` (2), `ui.NationalPagesTest`, `SaveFormatTest`; opt-in `SquadSizeProbeTest` (about 100 bytes a squad) |
| Past national rosters with everyone called up (NP1) | done | `NationalHistoryTest`, `ui.NationalPagesTest` |
| Academy cover signings; no under-age starters (SI1) | done, measured | opt-in `AcademyStandInProbeTest` (77 → 58 stand-ins over 200 days of a LoL world, all short after the fix), `AcademyCoverTest`, `SubsTest` |
| `RoleDeathsTest` pools three worlds (RD1) | done | the full suite below |
| Full suite and build (FIN2) | done | full suite on `5354b7c`: 295 tests, 0 failures; four APKs from `5354b7c` built, checked and sent (`docs/CHANGELOG.md`) |

## Batch of 17 Dec 2026 (owner's requests): finished

| Area | State | Verified by |
| --- | --- | --- |
| Real names for real people shown with only their handle (NM1) | done | `RealNamesTest` (2) with the save, face, name and link tests: 33 tests passed |
| Honor of Kings and Wild Rift farm (CX5) | done, measured | `FarmDiagTest`, 200 games a game, winners' creep score against the losers' in the closest third: HoK +1 % (was −10 %), Wild Rift −4 % (was −10 %); a round of 15 engine classes (21 tests) passed |
| Early-game and objective statistics (CF2) | done | `EarlyStatsTest`, `ui.NewCardsShotTest` |
| League awards per split (CF1) | done | `SplitAwardsTest` |
| Crest maker (CF4) | done | `ui.CrestTest` |
| Faces through the years (CF5) | done | `ui.FaceYearsTest` |
| Contract clauses (CF3) | done | `ContractClausesTest`, `MgmtTest`, `DealsTest` |
| Worlds places for the First Stand and MSI winners' regions; region standing at format reviews (WS1) | done | `QualificationTest`, `FormatsTest`, `FormatTimingTest`, `EcosystemEvolutionTest` |
| Career timelines with every club played for (CT1) | done | `CareerRowsTest` (2), `SubsTest` |
| Names in lists as links (LK1) | done | `ui.NameLinksTest` (new) and `ui.LinkAuditTest` with `UEM_LINKS=1` on both editions: 0 names that cannot be tapped |
| Full suite and build (FIN1) | done | full suite above (280 of 281); Arena screen tests 48 of 48 with link checks; four APKs built from `8bd7986` and checked (`docs/CHANGELOG.md`) |

None of it was seen on a phone. Found on the way and listed in `docs/KNOWN_ISSUES.md`: academy teams play the same
unsigned stand-in for most of a season.

## Previous batch (owner's requests of 16 Dec 2026): taken back by Claude Code, finished

**CX1 (done)** · OpenAI Codex added in-lane shopping for MLBB and HoK (`MobaEngine.kt`: `Rules.shopAnywhere`; heroes buy as soon
as they can afford the next item and no longer recall only to shop) and lowered MLBB back-line protection from 0.86 to 0.80;
`ItemsTest` checks replay purchase events against the final builds and `ui/ShoppingUiTest` the inventories on the 2D view and
the Economy tab. No save changes. Codex's first run had one failure (MLBB EXP KDA 3.02 above both carries) and stopped
before the rerun. Claude Code reran the round on `a964c56`: 15 classes, 19 tests, all passed (RoleDeathsTest, KillSpreadTest,
FightOutcomeTest, ObjTallyTest, ComebackProbeTest, MobaBalanceTest, ClassKillsTest, BoxScoreTest, QuickBoxScoreTest, KdaTest,
PacingTest, ItemsTest, ItemProbeTest with `UEM_ITEMPROBE=30`, FarmDiagTest with `UEM_FARM=1 UEM_FARM_N=200`, ShoppingUiTest).
MLBB KDA: EXP 2.85, mid 3.10, gold 2.92. Purchases away from base in the first three games: MLBB 106, HoK 121, Dota 2
courier 118, LoL and Wild Rift 0. Reverse sweeps 51 of 772 (6.6 %). Not seen on a phone.

**FC1 and FC2 (done)** · Faces: everyone without a real photo has a facesjs face drawn on the phone without internet
(`faces/`, from the owner's fork of the zengm face editor's library). Each person's face is their own (no two players and
no two staff share one), follows their background for 250 countries and territories and 107 name pools (46 looks,
`faces/Looks.kt`), is made as people join the game, and changes with age (hairstyles, beards, grey hair, baldness,
glasses). Real players and coaches keep their photos; the face editor (`ui/FaceEditor.kt`, a page) only opens for people
without one. Club colours for badges and shirts (`ui/TeamColors.kt`). Verified: `FaceLooksTest` (4), `ui.FacesTest` (8)
and `ui.FaceShotTest` passed on `ee44c3d`; with FC1, every `ui.*` screen test and the save tests passed on `06e682f`
(49 tests, 2 skipped). Not seen on a phone.

**CX2 (done)** · Farm follows the game. After laning, a team behind in gold gives up part of its last hits
(`MobaEngine.MAP_PRESSURE`); the quick model splits creep score and gold by how one-sided the game was
(`QuickSim.farmRate`), and its five MOBA tables were measured again (kill shares now match the full engines).
`FarmDiagTest`, 200 games a game, winners against losers in the closest / middle / most one-sided third: MLBB −2 / +17 /
+40 %, HoK −10 / +10 / +30 %, Wild Rift −10 / +8 / +32 %, LoL −3 / +6 / +22 %, Dota 2 −4 / +16 / +33 % (before, the
most one-sided third was +1 to +12 %). A round of 13 engine test classes (16 tests) passed in 10 min 17 s. Remainders in
`KNOWN_ISSUES.md`.

**CX3 (done)** · full suite on the CX2 commit (above), then both APKs from `e827e0f` (built, checked, sent in the
chat). On `e827e0f` (only a help text changed) `ui.ScreenshotTest`, `ui.FaceShotTest`, `ui.FacesTest` and
`FeaturesTest` passed.

UI3 was merged and built as two editions on 16 Dec (`35efa83`); CF1–CF5 were asked for and built on 17 Dec (above).
Open: FIN2 (Claude Code integration and builds) and CX4 (the open rows of `docs/KNOWN_ISSUES.md`).

## Previous batch (owner's requests of 10–15 Dec 2026): finished

| Area | State | Verified by |
| --- | --- | --- |
| Nationalities only from clubs in that country (BD3) | done | `ClubCountryTest` (2), `NationsTest` (3) pass; old saves repaired once |
| Drafts and tier lists follow the patch metas (BC5) | done | `MetaTest` (4), `DraftAdaptTest` (4), `DraftVarietyTest`, `PickVarietyTest` pass; bot-meta shares in `CHANGELOG.md` |
| Upset rates (BC6) | measured, no change needed | 9 Dec long run (`app/build/harness-regress.txt`): the team lower on Elo at the season start wins 41 % of matches when the gap is under 50, 24 % at 50–100, 13 % at 100–200, 5 % at 200+ |
| Transfers page (BC3) | done in code | `LinkAuditTest` passes; not seen on a phone |
| Drawn pictures while painted ones load (BC2) | done in code | not seen on a phone |
| Ratings and MVPs by position (BC4) | done, measured | `RoleAwardsProbeTest` (15 Dec, one season): every position averages 1.00 a game and the same in wins and losses; pooled over the five MOBAs supports take 19–21 % of competition, stage, finals and season awards; series MVPs 20 % each |
| Academy players in national teams (BC7) | done, measured; selection left as it was | `RoleAwardsProbeTest`, two seasons (800 days), three runs: of about 700 academy call-ups a run, 1–3 had a better tier-1 player of the same nation and position left out; academies now count 11 points below a tier-1 club (was 7) |
| Good players in academies (BC8) | done, measured; remainder in `KNOWN_ISSUES.md` | same probe, two seasons: academy signings of players already at the senior bar 69 → 0; promotions between windows in the second season 1 → 51; the monthly count of academy players above every senior of their position did not fall clearly (218 → 205, within the run-to-run difference) |
| Winners' deaths and farm gap (BC1) | done, measured; small remainders listed; the owner wants farm to follow the game (CX2, next batch) | `FightOutcomeTest` (15 Dec): winners' deaths / losers' 0.54–0.69 (was 0.70–0.82; pro about 0.5); `FarmDiagTest`: team cs a minute, winners against losers, MLBB +1 %, Wild Rift −2 %, HoK −12 % (was −17 / −24 / −35 %) |
| No blocking pages for squad selections and the season's close (BD2) | done | same world as the old code after a squad naming and a season close (`StepsEquivalenceProbeTest`); `NationsTest`, `SeasonTest`, `ui.SimLoopTest`, `ui.SaveBindingTest`, `ImportRulesTest`, `DayPhaseProbeTest` pass; not seen on a phone |
| Male-only players and staff (BD4) | done | `MaleOnlyTest` (3), `ui.ArtPoolTest` (4), `NamesTest`, `NationsTest` (3), `CircuitTest`, `CountryCircuitTest`, `MgmtTest`, `SeatsTest` pass; not seen on a phone |
| GOAT / Hall of Fame filter (BE2) | done | `LegacyFilterTest` (nation, league, competition, league + competition, in-save titles, coaches, Hall of Fame), `ui.LegacyFilterShotTest` (filter used on the screen, screenshots), `HistoryTest`, `StaffTest`, `ui.LinkAuditTest` pass; the search box of long lists not exercised by a test (Robolectric, `BUILD_AND_TEST.md`); not seen on a phone |
| Agent skills for every coding agent (BF1) | done | `.agents/skills/` (82 skills + router), `AGENTS.md` §9 |
| Collaboration docs (BE1) | done | this folder, `AGENTS.md`, `CLAUDE.md` |
| The full suite's failures (BC10, two rounds) | done | on `fad1ab5`, run together: `RoleDeathsTest` (bot carry / mid kills a game: LoL 3.53 / 3.58, Dota 2 9.59 / 9.75), `KillSpreadTest` (largest share of a team's kills 31–37 %), `ObjTallyTest`, `ItemProbeTest` (no hero without an item), `ClassKillsTest`, `ComebackProbeTest` (6.6 % of 772 two-game leads reversed over three worlds), `FightOutcomeTest`, `BoxScoreTest`, `QuickBoxScoreTest`, `ItemsTest`, `KdaTest`, `PacingTest` pass |

## Builds

Latest: 17 Dec 2026, commit `8bd7986`: four APKs, the original edition (`dev.uem.em`) and the Arena edition
(`dev.uem.em.arena`), each as release and debug, signed with the usual key and checked with `apksigner` and `aapt`
(sizes in `docs/CHANGELOG.md`). Sent in the chat; no GitHub release (not permitted for Claude Code sessions, see
`docs/BUILD_AND_TEST.md` → Releases). Earlier builds: `35efa83` (the first of two editions), `e827e0f`, `06e682f`,
`fad1ab5`, `d764b79`, `37a31f6`, `643b40c`, `671a339`.
