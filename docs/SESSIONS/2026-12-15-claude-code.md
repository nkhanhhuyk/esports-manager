# Session report: Claude Code, 10–16 Dec 2026

Agent: Claude Code (cloud session). Branch `claude/ultimate-esports-manager-et6ogw`.

Commits:

* `33d3f5d` (10 Dec): work in progress: fights and farm, Transfers page, drawn pictures, award balance, meta drafts.
* `671a339`: nationalities by club country, drafts follow the patch metas, collaboration docs.
* `9930daf`: docs.
* `dc3e391`: squad naming and the season's close as steps.
* `998420b`: agent skills.
* `121af80`: men only.
* `643b40c`: GOAT and Hall of Fame filter.
* `37a31f6`: academies, plus the batch's measurements.
* Later commits change docs only.

## Asked for

1. **10 Dec**
   * Winners dying nearly as often as losers, and losers out-farming winners.
   * Drawn pictures while the painted ones load.
   * A Transfers page under More → World: Year, Split and League dropdowns, game tabs, contract ends and free-agent
     signings.
   * Check support ratings and a 20 % MVP share per position.
   * Drafts and tier lists that follow the patch's metas: power picks, counters and denial.
   * Check whether weaker teams win too often.
   * Academy players in national teams (for example, USA with two).
   * Good players stuck in, or signing with, academies.
   * The AI Horde key steps.
2. **14 Dec**
   * Send a new APK before the weekly limit.
   * Players and staff male only.
   * Nationalities of countries players never played in.
   * National squad selections and the season's close in the background, with no page that blocks the game.
3. **15 Dec**
   * Fix the nationality bug (example: a US player at American clubs "naturalised in Indonesia").
   * A filter for the GOAT rankings and Hall of Fame: League, Nation and Competition dropdowns, combinable.
   * A protocol so Claude Code, Codex and Gemini can take turns: docs, a handover procedure, and a Codex prompt on
     "HANDOVER".
   * Every APK in the chat and on the Releases page.
   * Add the owner's game-development agent skills to the project.

## Done

Numbers for each item are in `native-android/docs/UPGRADE_REPORT.md`, forty-sixth follow-up.

* **BC1 fights and farm.**
  * Winners' deaths divided by losers' are now 0.54–0.69 (pro games about 0.5).
  * Team creep score a minute, winners against losers, is −2 % to +3 %.
  * Honor of Kings is the exception at −12 %, and stays listed.
* **BC2:** drawn pictures while the painted ones load.
* **BC3:** the Transfers page.
* **BC4 ratings and awards by position.**
  * The same win/loss gap in every position.
  * Awards are measured against the player's own position.
  * Supports are not rated high more often than other positions.
  * MVP shares are near 20 % per position.
* **BC5:** drafts and tier lists follow the patch metas.
* **BC6:** upsets measured; they are realistic, so no change.
* **BC7:** academies count less in national selection. The academy players called up were measured as deserved.
* **BC8:** generated academy prospects stay under the region's senior bar (senior-level academy signings 69 → 0).
  Clubs now promote between windows from the second season. The remainder is listed.
* **BD1:** interim APK pairs from `671a339` and `643b40c`, sent in the chat.
* **BD2:** squad naming and the season's close run as steps, with no blocking page.
* **BD3:** the nationality bug.
  * Cause: seasons counted toward the country of the club's organisation.
  * Multi-region organisations took the country of whichever of their teams was made first.
  * Fix: each club now has its own country. Old saves are recounted once, and wrong nationalities removed.
* **BD4:** men only. Real people are kept as they are.
* **BE1:** collaboration docs.
* **BE2:** the GOAT / Hall of Fame filter.
* **BF1:** the agent skills (`.agents/skills/`, `AGENTS.md` §9).

## Not done or blocked

* GitHub release: refused for this session type (HTTP 403). The owner adds releases by hand
  (`docs/BUILD_AND_TEST.md` → Releases).
* Open problems from this batch: academy build-up between windows, the Honor of Kings farm gap, and winners' deaths a
  little above pro games (`docs/KNOWN_ISSUES.md`).

## Tests actually run

* **Targeted tests,** each on its commit. All passed:
  * `ClubCountryTest`, `NationsTest`, `MetaTest`, `DraftAdaptTest`, `DraftVarietyTest`, `PickVarietyTest`;
  * `BatchFixesTest`, `ImportRulesTest`, `StaffTest`, `LegacyFilterTest`, `ui.LegacyFilterShotTest`, `HistoryTest`;
  * `ui.LinkAuditTest`, `MaleOnlyTest`, `ui.ArtPoolTest`, `NamesTest`, `CircuitTest`, `CountryCircuitTest`, `MgmtTest`;
  * `SeatsTest`, `SeasonTest`, `ui.SimLoopTest`, `ui.SaveBindingTest`, `StepsEquivalenceProbeTest`, `DayPhaseProbeTest`;
  * `FightOutcomeTest`.
* **Measurements:**
  * `FarmDiagTest` (200 games a game);
  * `RoleAwardsProbeTest`: one run of 368 days and three of 800 days.
* **Full unit suite and both APKs on `37a31f6`:** see `docs/HANDOVER.md` §5–6.
