# Handover

The latest state for whichever agent works next. Rewrite this file at every handover (AGENTS.md §5); older
handovers live in `docs/SESSIONS/`.

## Claude Code took over again · 16 Dec 2026

OpenAI Codex worked on CX1 on `codex/cx1-buy-anywhere` (from `b52def2`; commits up to `a964c56`) and stopped before
rerunning its tests. The owner asked Claude Code to check that work and continue where Codex stopped, and to add
player faces made with facesjs (the zengm face editor), generated offline. Claude Code merged the branch into
`claude/ultimate-esports-manager-et6ogw` (a fast-forward, no history rewritten), reran the CX1 round on `a964c56`
(19 tests, all passed) and marked CX1 done. Then the faces (task FC1 in `docs/TASK_BOARD.md`; done: facesjs ported to
Kotlin, faces drawn on the phone without a connection, a face editor page that reads and makes zengm editor links,
club kit colours, Settings → Faces; method and checks in `native-android/docs/UPGRADE_REPORT.md`, forty-seventh
follow-up), and a build of both APKs from `06e682f`, sent in the chat (§6). Next in this session: CX2 (Claude Code
took it over from the queue), then CX4 and CF1–CF3. The handover below is Claude Code's handover to Codex, kept as
the baseline.

## Header

| | |
| --- | --- |
| Outgoing agent | Claude Code (cloud session) |
| Incoming agent | **Codex** (the owner's choice, 16 Dec 2026) |
| Written | 16 Dec 2026, 06:50 UTC |
| Branch | `claude/ultimate-esports-manager-et6ogw` (the working branch; `main` is behind it). No other agent's branch on the remote at the time of writing |
| Latest code commit | `fad1ab5` (BC10, second part). Every later commit changes docs only; the newest is the commit that adds this file (`git log -1`) |
| APKs | built from `fad1ab5` and sent in the chat (see §6) |
| Working tree | clean after the handover commit; build outputs and `native-android/release/` are git-ignored |

**Why this handover.** On 16 Dec 2026 the owner asked to hand over to Codex, with three new requests (CX1, CX2 and
"fix whatever issues as well") and a request that Codex be told which features to build next (CF1–CF3, proposed
by Claude Code). Claude Code stopped there, as `AGENTS.md` §5 says, and did **not** start the code of CX1. Every
earlier request is finished; no change is half-done.

## 1. Summary of the session

Task IDs are those of `docs/TASK_BOARD.md`; numbers and method for each are in
`native-android/docs/UPGRADE_REPORT.md`, forty-sixth follow-up.

* **BC1 fights and farm**: winners' deaths / losers' now 0.55–0.68 (was 0.60–0.82; pro games about 0.5); team creep
  score of winners against losers −2 % to +3 %, except Honor of Kings −12 % (was −35 %). `FightOutcomeTest` holds
  every game to 0.75. The owner now wants more than this: CX2.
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
* **16 Dec, handover**: the owner's new requests recorded (`docs/DECISIONS.md` → Owner's preferences,
  `docs/KNOWN_ISSUES.md`, `docs/TASK_BOARD.md` → Next batch, `docs/ROADMAP.md`); features proposed for Codex.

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
| docs (16 Dec) | the handover: `docs/HANDOVER.md`, `docs/TASK_BOARD.md` (Next batch), `docs/ROADMAP.md`, `docs/KNOWN_ISSUES.md`, `docs/DECISIONS.md`, `docs/DEVELOPMENT_STATUS.md`, the session report |

Paths are under `native-android/app/src/main/java/dev/uem/em/` (tests under `…/src/test/…`). Check exact file
names with `git show --stat` on the batch's commits (`33d3f5d` to `fad1ab5`).

## 3. Pending tasks, in priority order

**Recommended next task: CX1**, then CX2 (CX1 changes gold and time on the map in two games, so measure CX2 after
it). Line numbers below are those of `fad1ab5`.

### CX1 (P1, owner 16 Dec): Mobile Legends and Honor of Kings buy items anywhere

Both real games let players buy anywhere on the map; the engine makes their heroes go home to buy, like LoL and
Wild Rift. Wanted: in MLBB and HoK a hero buys its next item where it stands soon after it can afford it; LoL and
Wild Rift keep buying in base; Dota 2 keeps its courier.

* Code (`sim/MobaEngine.kt`):
  * `class Rules` (line ~213): the 14th positional argument is `courier`; the `"mlbb"` and `"hok"` entries of `RULES`
    (lines ~256 and ~258) have it `false`. `courier` means Dota 2's courier (a shop call every 60 s) and is read in
    two places, so a separate flag (for example `shopAnywhere`, default `false`) is clearer than reusing it.
  * The hero tick (lines ~1785–1837): `if (R.courier && now % 60 == 0) shop(h)` (line ~1797); the recall rule "Go home
    when low (or rich in the early game)" (line ~1821), whose "rich" case should not apply where heroes buy anywhere
    (they still go home to heal); the `SHOP_AWAY` rule (line ~1828), which should skip those titles.
  * `shop(h)` / `shopItems(h)` (line ~2002) emit the `item` events that the 2D viewer, the live scoreboard and the
    box score's build order read: check they still look right when items are bought in lane.
  * Checking every tick costs simulation speed over a season (`shopItems` is not free): check every few seconds or
    only when the gold reaches the next item's cost (`h.nextItem`, `itemScale`).
* Expect gold, item timings, fights, kill shares and game lengths to move in the two games.
* Tests, before and after (record both in the docs): `RoleDeathsTest`, `KillSpreadTest`, `FightOutcomeTest`,
  `ObjTallyTest`, `ComebackProbeTest`, `MobaBalanceTest`, `ClassKillsTest`, `BoxScoreTest`, `QuickBoxScoreTest`,
  `KdaTest`, `PacingTest`, `ItemsTest`; probes `UEM_ITEMPROBE=30 …ItemProbeTest` and
  `UEM_FARM=1 UEM_FARM_N=200 …FarmDiagTest`. The quick model's tables (`sim/QuickTables.kt`) may then need
  re-measuring (`UEM_QTABLE=200 …QuickTableProbeTest`, keep the comments and `HAND_K` references).
* Docs: move the KNOWN_ISSUES row to Resolved, CHANGELOG entry, DECISIONS row if a design choice was made.

### CX2 (P1, owner 16 Dec): farm follows the game

The owner: the losers should not be close to the winners in farm unless the game was close. Now (15 Dec,
`FarmDiagTest`, 200 games a game) team creep score a minute of winners against losers over all games: MLBB +1 %,
Wild Rift −2 %, LoL 0 %, Dota 2 +3 %, Honor of Kings −12 %. Gold already follows the result (winners 22–31 % ahead in
every position).

1. **Measure by closeness.** `FarmDiagTest` (`app/src/test/java/dev/uem/em/FarmDiagTest.kt`) adds up every game
   together. Split games into close and one-sided by a measure other than creep score (circular), for example the
   final kill or tower difference, the game's length against the title's average, or the largest lead the losers
   held. Report team creep score a minute (winners against losers) per bucket and per position, and document the
   choice.
2. **Targets** (suggested by Claude Code, **not verified** against real data; check real pro statistics if a source
   can be reached, but not Liquipedia, Fandom or Leaguepedia): one-sided games: winners clearly ahead (for example
   +10 % team creep score a minute or more); close games: within about ±5 %; all games together clearly positive
   (for example +5 to +12 %) in every MOBA, Honor of Kings included.
3. **Known causes** (`UPGRADE_REPORT.md` forty-fifth and forty-sixth follow-ups; `FarmDiagTest` prints where creep
   score comes from: lane clashes, clears in each half, camps, seconds per team plan, minions lost to towers): the
   losers clear the winners' waves in their own half while the winners group and take objectives (Honor of Kings:
   50 creep score a game against 13). Levers to try: winners farming side waves and the enemy jungle after
   objectives, zoning the losers off waves under their towers, invades by the stronger side.
4. **Keep the rest**: `FightOutcomeTest` (≤ 0.75), `ComebackProbeTest` (≤ 9 % of 2-0 leads reversed),
   `KillSpreadTest`, `RoleDeathsTest`, `MobaBalanceTest`, game lengths. Full engine first, then the quick model
   (`QuickBoxScoreTest`, re-measured tables). Add a test that holds the new targets, as `FightOutcomeTest` does for
   deaths.

### CX3 (P1): full suite, docs, and a build request for Claude Code

Full unit suite (about an hour), docs, commit, push. **No APKs from Codex** (the owner's rule, `AGENTS.md` §8): only
Claude Code has the owner's signing key. End with the build-request note of `AGENTS.md` §8 (branch, commit,
changes, tests run); the owner forwards it, and Claude Code merges the branch, builds both APKs and sends them.

### CX4 (P2, owner 16 Dec: "fix whatever issues as well"): the open problems in `docs/KNOWN_ISSUES.md`

In this order, with the measurement each row gives:

1. academy players who outgrow their seniors between windows (the owner's own complaint; keep the frozen first
   season, an owner preference);
2. medium: the MLBB mage APC meta (a third of gold laners switch), memory growth in long careers (the owner's rule:
   no deleting history, no larger heap, no hiding errors), league dynasties in fictional leagues, phone profiling
   (needs a performance log from the owner: ask them);
3. low: the quick model's kill shares (after CX1 and CX2), LoL's narrow kill order in `RoleDeathsTest`, supports with
   few items, LoL league games of 39 minutes (pro play about 32), winners' deaths a little above pro games, slow
   season-close steps, play-in wins counted as trophies in the unfiltered GOAT rankings.
   The rows marked "by design" stay as they are.

### CF1–CF3: features proposed for Codex (the owner asked for a list; build after CX1–CX4 unless the owner reorders)

Read the code first and extend what exists; nothing below should duplicate a feature. Every change to the saved
model needs a migration (`docs/ARCHITECTURE.md` → Saves) and attention to memory (`docs/DECISIONS.md`: packing).

* **CF1 League awards per split.** All-Pro first, second and third teams for every league and split, Rookie of the
  Split, Coach of the Split and a yearly Most Improved award, shown on league pages (Awards / History), the player's
  Awards tab, staff pages and news. Existing awards (`mgmt/Career.kt`): per game a Season MVP, Rookie of the Year, one
  All-Pro team and the Worlds MVP; each league's Player of the Year; academy MVP, Rookie and Team of the Season;
  competition, stage, finals and play-in MVPs (`comp/Competitions.kt`, `ui/CompScreen.kt`). Balance by position like
  `comp/FairAward.kt`; decide how the new awards weigh in the GOAT and Hall of Fame (`mgmt/Legacy.kt`).
* **CF2 Early-game and objective statistics** for the five MOBAs: gold, experience and creep score difference at 10
  and 15 minutes, first blood, first tower and first objective rates, objective control shares, kill participation
  and damage share, on match, player and team pages and leaderboards, with the Year / Split / League / Competition
  filters used elsewhere. Today first blood and first tower are found only from a replay's events
  (`sim/Broadcast.kt`, `ui/Analysis.kt`, `ui/Commentary.kt`) and kill participation only on the match page
  (`ui/MatchTabs.kt`); replays are not kept for most games, so record the numbers when a game is simulated, in packed
  form, for the quick model too, and respect box score retention. These numbers also show whether CX2 worked.
* **CF3 Player contract clauses.** Buyout (release) clauses that a club can pay without the selling club's agreement,
  negotiable signing bonuses (today every signing pays a flat 5 % of the salary, `mgmt/Market.kt`) and performance
  bonuses (trophies, awards, games played) paid through the organisation's ledger (`mgmt/Economy.kt`); AI clubs use
  them too; old saves get contracts without clauses. Staff already have release compensation
  (`Staffing.compensation`).

The owner deferred press conferences and promises (`docs/ROADMAP.md` → Deferred): do not build them.

## 4. Bugs and blockers

* **Signing key**: it exists only in Claude Code's environment, so only Claude Code delivers APKs (the owner's rule,
  `AGENTS.md` §8). An APK built by Codex would not install over the owner's app.
* **Releases**: creating GitHub releases is refused in Claude Code sessions (HTTP 403); the owner adds them by hand
  (`docs/BUILD_AND_TEST.md` → Releases).
* **No phone or emulator** in the agents' environments: Robolectric screen tests and JVM tests only. Never claim a
  change was tested on a device.
* AI Horde art scripts need the owner's key as a secret of the environment (`scripts/art/README.md`); never in a
  file or the chat.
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
* The handover commits change docs only: no test was run for them.
* Not done: anything on a phone.

## 6. Build and APK status

Interim pairs sent in the chat on 15 Dec: `671a339` and `643b40c`; on 16 Dec: `37a31f6` and `d764b79`. Final pair of
the batch: `fad1ab5` (release 9.0 MB, debug 24.7 MB), built after its full suite passed, signed with the usual key
(checked with `apksigner`; certificate SHA-256 `8b4d41b1…ababfb`) and sent in the chat; copies in
`native-android/release/` (git-ignored; they are not in a fresh clone). The new code is in both (their app dex files
differ from `d764b79`'s and contain `RoleMeta.playFamily`). No GitHub release (refused for this session type).

16 Dec, after the takeover: a pair from `06e682f` (CX1 and the faces; release 9.2 MB, debug 24.8 MB), the same key
(both checked), sent in the chat and copied to `native-android/release/`; tests listed in `docs/CHANGELOG.md`.

## 7. Decisions and risks

* Decisions of this batch are in `docs/DECISIONS.md` (club country for naturalisation; draft knob values; kill credit,
  series momentum, the shopping rule and bot-lane hybrids). The owner's two new preferences (buy anywhere in MLBB and
  HoK; farm follows the game) are under Owner's preferences.
* The first season stays frozen (no transfers and no promotions inside organisations), as the owner asked earlier;
  academy players who outgrow their seniors in that season move up in the first window.
* BD4 renames fictional people in old saves once (ids, handles and histories kept; real people never renamed).
* Engine statistics move by a few per cent with any engine change (one simulated world per test). `RoleDeathsTest`'s
  LoL kill order is the closest to its limit; check it first after touching the MOBA engine. CX1 and CX2 both touch
  the MOBA engine: run the engine tests listed under CX1 after each.
* CF1–CF3 are Claude Code's proposals, not the owner's requests; the owner may reorder or drop them.

## 8. How to resume (for Codex)

1. Read `AGENTS.md`, this file, `docs/TASK_BOARD.md`, `docs/KNOWN_ISSUES.md`, `docs/BUILD_AND_TEST.md` and
   `docs/DECISIONS.md` (Owner's preferences).
2. `git fetch origin`; check `claude/ultimate-esports-manager-et6ogw` for commits newer than this file. Work on your
   own branch made from it (for example `codex/cx1-buy-anywhere`), **not from `main`, which is 245 commits behind**;
   never force-push, rewrite or revert another agent's branch.
3. Build and run a few tests to check the environment (`docs/BUILD_AND_TEST.md`: Android SDK path, JDK, one Gradle
   build at a time), for example `FightOutcomeTest` and `KillSpreadTest`.
4. Do CX1, then CX2, then CX3; mark each in `docs/TASK_BOARD.md`, update the docs, commit and push after each
   milestone, unfinished work included (`AGENTS.md` §4, §5): the next agent sees only what was pushed.
5. Send no APK: at the end of each finished task group (or when you stop), end with the build-request note for
   Claude Code (`AGENTS.md` §8).
6. Before your usage runs out: hand over the same way (`AGENTS.md` §5), with a prompt for the next agent.
