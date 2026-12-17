# Session report: Claude Code, 17 Dec 2026

Agent: Claude Code (cloud session). Branch `claude/ultimate-esports-manager-et6ogw`. Continues
`2026-12-16-claude-code.md` and Codex's UI3 session (`2026-12-16-codex.md`).

Commits:

* `35efa83`: Codex's UI3 branch (`codex/ui3-arena`), merged as a fast-forward; four APKs built and sent.
* `3abc95e`: real names for real people shown with only their handle (NM1); the two-edition build recorded.
* `ab36b93`: the five suggested features (CF1–CF5), the Honor of Kings and Wild Rift farm fix (CX5), Worlds places for
  the international winners' regions (WS1), career timelines (CT1), names as links (LK1), docs.
* `2135c56`, `083c069`: this report's first version; the academy stand-in known issue.
* `8bd7986`: two tests (`ui.NameLinksTest`, `RoleSeedsProbeTest`); the four APKs were built from it.
* The last commit: the full suite's results, the build record and this report.

## Asked for

1. (Morning) "chatgpt pushed the ui rebuild can u check and build the 2 apks. also btw some players dont have a real
   name? like its just their ign u might wanna fix. then next is to fix the farm problem in hok and wild rift. and then
   implement the next features u suggested, all 5 of them", with Codex's build request (two editions, check
   certificates and package ids, keep both editions, do not touch saves).
2. (Later, with four screenshots) Continue the features (Codex will rebuild the UI after); Worlds: one extra place for
   the First Stand winner's region and one for the MSI winner's region instead of MSI's winner's and runner-up's regions;
   do places per region, event sizes and play-ins change with region performance, strength and prestige; career
   timelines miss academy, senior and amateur teams for some players; some names are grey and not links (all-star and
   select squads).

## Done

* UI3 merged, screen tests on both editions, four APKs built, checked and sent (`docs/CHANGELOG.md`, build of 16 Dec,
  fourth).
* NM1 real names; CX5 farm; CF2 early-game statistics; CF1 split awards; CF4 crest maker; CF5 faces through the
  years; CF3 contract clauses; WS1 Worlds places and the region standing at format reviews; CT1 timelines; LK1 links.
  Details, files and numbers: `docs/TASK_BOARD.md` (17 Dec batch), `docs/CHANGELOG.md`, `native-android/docs/
  UPGRADE_REPORT.md` (forty-ninth follow-up).

The owner's question on evolving places, answered: yes. At the format reviews after major patches (at most every two
seasons) seeds move between regions, events grow or shrink (First Stand 4–10, MSI 6–16, Worlds 8–24), play-ins are
added, removed or resized and their direct places change, and regional finals and leagues change too. A region's case
was its international results (and a little of the game's following there); it is now results + strength + prestige
(`Formats.standing`).

## Tests run (actual results)

| Round | Classes / tests | Result |
| --- | --- | --- |
| UI3, original edition, `ui.*` + `FaceLooksTest`, links on | 19 / 42 | all passed (6 min 29 s) |
| UI3, Arena edition, same | 19 / 42 | 41 passed; the link audit's word list ("Tap"), fixed; Arena link audit then passed (after a second word-list fix for weapon names) |
| NM1 names with save, face, name and link tests | 12 / 33 | all passed |
| Farm and early stats iterations (`FarmDiagTest`, `EarlyStatsTest`, `SplitAwardsTest`, `ui.CrestTest`) | 3 / 5–6 each | one failure each, both fixed (a test world with no MOBA games played; a crest's letters) |
| Engine round after CX5 (15 engine classes incl. `FarmDiagTest`, `EarlyStatsTest`, `ui.CrestTest`) | 15 / 21 | all passed (9 min 46 s) |
| Features round 1 (`ContractClausesTest`, `ui.CrestTest`, `SplitAwardsTest`, `MgmtTest`, `DealsTest`, `LeagueRulesTest`, `EarlyStatsTest`, `ui.FaceYearsTest`) | 8 / 18 | 4 failed: Dota 2 quick early marks not monotonic (fixed: shared per-player noise, no shrinking totals); three `FaceYearsTest` cases with no fictional player on a club in a real-data world (fixed in the test) |
| Features round 2 (`CareerRowsTest`, `ui.FaceYearsTest`, `EarlyStatsTest`, `QualificationTest`, `SubsTest`, `FormatsTest`, `FormatTimingTest`, `EcosystemEvolutionTest`, `FeaturesTest`, `ui.LinkAuditTest`, `ui.RulesShotTest`, `ui.NewCardsShotTest`) | 12 / 23 | 22 passed; `FaceYearsTest` compared faces with each season's shirt on (fixed in the test). Correction: `ui.LinkAuditTest` checks nothing without `UEM_LINKS=1`, which this round did not set, so its pass here means nothing (it was run properly later, below) |
| Full suite on `ab36b93` (the final app code; later commits add tests and docs) | 160 / 281, 26 skipped | 280 passed, 1 failed (53 min 9 s): `RoleDeathsTest`, Dota 2's bot carry 9.21 kills a game against the mid's 9.77 (needs ≥ 0.95 × the mid; 0.94). Slowest classes: `QualificationTest` 5.2 min, `AmbitionsTest` 4.5, `CareerModesTest` 3.5 |
| `RoleSeedsProbeTest` (new, opt-in, five worlds), `ui.LinkAuditTest` with `UEM_LINKS=1`, `ui.NameLinksTest` (new), original edition | 3 / 3 | probe: Dota 2 bot/mid 0.94, 1.12, 1.07, 1.22, 0.94 (pooled 1.05); every game's pooled ratio above 1.1 (Wild Rift 1.29, LoL 1.13, HoK 1.12, MLBB 1.12), single worlds dip in other games too (HoK 0.90 on one). Link audit passed: 0 names that cannot be tapped, 0 squeezed labels. `NameLinksTest` failed: its world had no club of the user's, so the app showed the new-game menu (fixed in the test) |
| `ui.NameLinksTest` again | 1 / 1 | passed |
| Arena edition: `ui.*` + `FaceLooksTest`, `UEM_LINKS=1` | 22 / 48 | all passed (5 min 48 s); link audit 0 names that cannot be tapped, 0 squeezed labels |
| Build of the four APKs from `8bd7986` | | see `docs/CHANGELOG.md` (build of 17 Dec) |

Nothing was run on a phone.

## Open

* Academy teams short at a position play the same unsigned stand-in for most of a season (found while fixing CT1:
  BayMaxxx's 36 games for Fnatic Academy; the "Academy (second) teams" row of `docs/KNOWN_ISSUES.md`; part of CX4).
* `RoleDeathsTest` reads one world, too small a sample for its 5 % limit on Dota 2's kill order: pool several worlds
  (`docs/KNOWN_ISSUES.md`).
* UI4: the owner will ask Codex to rebuild the UI (`docs/HANDOVER.md` §3 has the brief).
* CX4: the open rows of `docs/KNOWN_ISSUES.md`.
* The Worlds rule applies to seasons planned from now on; a season already drawn up keeps its rule.
