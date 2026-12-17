# Development status

Last shipped builds as of **17 Dec 2026** (code at `8bd7986`: the 17 Dec batch — real names, Honor of Kings and Wild
Rift farm, the five suggested features, Worlds places for the First Stand and MSI winners' regions, career timelines,
names as links — full suite run, four APKs of the two editions built and sent; see `docs/CHANGELOG.md`). Update it when
a batch is finished. "Verified" means tests or measurements that were actually run; nothing has been run on a phone by
an agent.

## Arena edition (UI3): merged and built; UI4 next

Claude Code merged Codex's UI3 branch on 16 Dec (`35efa83`) and has built both editions since (four APKs a build).
The owner (17 Dec) wants the UI rebuilt again: UI4, OpenAI Codex next (`docs/HANDOVER.md` §3). Codex's notes of 16 Dec:

From `6ec44e4`, original and Arena share every route, save format and game system. The original release
manifest still uses dev.uem.em. Arena uses dev.uem.em.arena with its own launcher resources. Checked both
merged manifests. ScreenshotWideTest now covers 400×920, 920×400, 860×946 and 946×860 dp. Base checks passed 3/3 in 9m44. The first UI compile failed with three ambiguous
BoxWithConstraints width references in Arena and ScreensMain. Fixed using explicit receivers. First Arena UI run on 4b83bd8 passed 36/38. Updated face number formatting and link test context. On `183901f` both editions passed 38/38 UI tests with link checks enabled. On `2712402`, Arena passed five more screenshot tests after a wording change. Reviewed representative
screens at all four target shapes and in both themes. See [session and screenshots](SESSIONS/2026-12-16-codex.md).
Full gameplay suite, APK assembly, device testing and the comparison by the owner remain outside this run.

## Overall

* The **native Android app** (`native-android/`, Kotlin + Jetpack Compose) is the game the owner plays. It is
  feature-complete for a long single-player career across seven games (see `docs/PROJECT_OVERVIEW.md` and
  `docs/GAME_MECHANICS.md`), with 49 follow-up batches documented in `native-android/docs/UPGRADE_REPORT.md`.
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
Open: UI4 (Codex) and CX4 (the open rows of `docs/KNOWN_ISSUES.md`).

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
