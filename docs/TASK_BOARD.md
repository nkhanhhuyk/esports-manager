# Task board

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

Three optional ideas for long careers are in [Roadmap](ROADMAP.md#suggestions-not-approved). They are outside the approved queue.

## Next batch (owner's requests of 16 Dec 2026, handed over to the next agent)

The owner handed over to Codex on 16 Dec 2026. CX tasks are the owner's requests; CF tasks are features Claude Code
proposed at the owner's request ("tell Codex what features it should implement next"); details and acceptance
checks in `docs/HANDOVER.md` §3 and `docs/ROADMAP.md`.

| ID | Task | Priority | Depends on | Agent | Status | Notes |
| --- | --- | --- | --- | --- | --- | --- |
| CX1 | Mobile Legends and Honor of Kings: heroes buy items anywhere on the map | P1 | — | OpenAI Codex, verified by Claude Code | done | Codex: `c0be418`, `5634fb7`, `a964c56`. Claude Code reran the 15 engine and UI test classes on `a964c56` (19 tests, all passed, 9 min 45 s); MLBB KDA EXP 2.85 below mid 3.10 and gold 2.92 |
| FC1 | Player and staff faces made with facesjs (the zengm face editor), drawn offline in the app | P1 | — | Claude Code | done (code + tests) | owner 16 Dec: "use zengm face editor to make the faces … if u can get the face to generate offline that will be amazing"; source: the owner's fork github.com/nkhanhhuyk/facesjs (Apache-2.0). Parts bundle + Kotlin port of `generate()` / `display()` + own SVG renderer (`faces/`), faces from seeds with palettes from name pools, club kit colours (`ui/TeamColors.kt`), editor page (`ui/FaceEditor.kt`, faces kept in `World.faces`), Settings → Faces. Drawings match facesjs in Chromium (24 faces: mean difference 0.05–0.25 of 255). `ui.FacesTest` (9) and the new `ui.FaceShotTest` pass; with every `ui.*` screen test and the save tests: 49 tests, 2 skipped (opt-in probes), no failures; full suite not run for this change; not seen on a phone |
| CX2 | Farm follows the game: losers clearly behind in creep score unless the game was close | P1 | — | Claude Code (from 16 Dec, after Codex stopped) | in progress | owner 16 Dec; first split `FarmDiagTest` by how close games were; full engine and quick model |
| CX3 | Full suite, docs, commit, push; build request for Claude Code (branch, commit, changes, tests) | P1 | CX1, CX2 | — (next agent) | todo | owner 16 Dec: only Claude Code builds and sends APKs, with the owner's key (`AGENTS.md` §8) |
| CX4 | Open problems in `docs/KNOWN_ISSUES.md`, in priority order (academy build-up first; re-measure the quick model's tables after CX1 and CX2) | P2 | CX3 | — (next agent) | todo | owner 16 Dec: "fix whatever issues as well" |
| CF1 | League awards per split: All-Pro first / second / third teams per league, Rookie, Coach and Most Improved awards | P2 | CX3 | — (next agent) | todo (proposed) | existing awards (`mgmt/Career.kt`): per game a Season MVP, Rookie of the Year, one All-Pro team and the Worlds MVP; each league's Player of the Year; academy MVP, Rookie and Team of the Season; competition, stage and finals MVPs. Extend these; balance by position like `comp/FairAward.kt` |
| CF2 | Early-game and objective statistics (gold / XP / CS difference at 10 and 15 minutes, first blood / tower / objective rates, objective control, kill participation, damage share) with the usual Year / Split / League / Competition filters | P2 | CX3 | — (next agent) | todo (proposed) | pack the new numbers (memory, `docs/DECISIONS.md`); respect box score retention |
| CF3 | Player contracts: buyout (release) clauses, signing and performance bonuses | P3 | CX3 | — (next agent) | todo (proposed) | today a player under contract moves only for a fee the selling club accepts (`mgmt/Market.kt`), every signing pays a flat bonus of 5 % of the salary, and staff have release compensation (`Staffing.compensation`). Old saves get contracts without clauses |

## Backlog (asked for earlier, still open)

| ID | Task | Priority | Notes |
| --- | --- | --- | --- |
| KI-academy | Academy players who outgrow every senior of their position build up between windows | P1 | recommended next task (`docs/HANDOVER.md` §3); `docs/KNOWN_ISSUES.md` |
| KI-farm | Winners' side lanes pushed between objectives (farm gap in mobile MOBAs) | P2 | `docs/KNOWN_ISSUES.md` |
| KI-qtables | Re-measure the quick model's tables (kill shares from 10 Dec) | P3 | `UEM_QTABLE=200 …QuickTableProbeTest`; keep `HAND_K` references |
| KI-lollength | LoL league games average 39 minutes on the full engine (pro about 32) | P3 | seen in `ItemProbeTest`, not investigated |
| KI-device | Profile on a real phone (Settings → Performance log) | P3 | needs the owner's recording |
