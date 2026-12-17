# Handover

17 Dec 2026 · Outgoing agent Claude Code · Incoming agent OpenAI Codex (the owner will ask it to rebuild the UI)

- Repository https://github.com/nkhanhhuyk/esports-manager, branch `claude/ultimate-esports-manager-et6ogw`.
- Latest commit: the tip of that branch (`git log -1`); the build of this batch (four APKs from `8bd7986`) is
  recorded in `docs/CHANGELOG.md` ("Build: 17 Dec 2026"). Working tree clean at the push.
- Session report: [SESSIONS/2026-12-17-claude-code.md](SESSIONS/2026-12-17-claude-code.md). Codex's previous
  handover (UI3, the Arena edition) is at `git show 35efa83:docs/HANDOVER.md`.

## UI4 in progress · OpenAI Codex

Working on `codex/ui4-studio` from `20fa20b`. See [UI4 report](SESSIONS/2026-12-17-codex.md).
New Arena navigation, results dock, visual system, stadium artwork and detail layouts in Arena.kt and StudioShell.kt. Shared the existing simulation menu. Compilation pending.

Career library, club desk, More index, match ticket, lineup portraits, player radar and profile pages implemented. First shell compile needed a full JDK (the system Java 21 runtime lacks javac). Verified Temurin 21 via publisher SHA-256 and compiled dd67f20 successfully. New pages awaiting tests.

Rebuilt the management, competition, reference and social screen layouts, live coverage, selection, editors and data tables. The cover test on b6cdea6 failed with nested scrolling in the title art. Removed the inner scroll. Expanded ScreenshotWideTest to both themes at all four sizes with blank-frame detection. Both suites pending.

Added read-only profiles over live play, links in the broadcast and scoreboards, draft lineups, a stacked fixture scorecard, responsive directory and menu, wrapping filters and interaction checks. Initial renders on 19ed975 showed overlapping wide badges (now inline). In Arena photo mode, a known photo uses initials while unavailable. Faces for all remains an explicit override. Verification in progress.

Connected both generations of replay to Arena profiles by ID, including the map labels, scoreboards, objective counts, eliminations and assists. Live profiles use the current lineup. At 1f089cb the original passed 52 tests and Arena passed 51 of 52. The audit matched Str in the fixture scorecard to a player. The strength and Elo line now opens the team and spells out Strength. Final checks pending.

Claude Code owns the concurrent fixes and integration. Preserve the brief below.

## 1. Completed (17 Dec 2026, Claude Code)

The owner's requests of 17 Dec, all built (details, files and measurements in `docs/TASK_BOARD.md`, 17 Dec batch):

* **UI3 merged and built** as two editions (original `dev.uem.em`, Arena `dev.uem.em.arena`); the owner tried Arena
  and wants the UI rebuilt again (section 3).
* **Real names** for real people shown with only their handle (NM1).
* **Farm in Honor of Kings and Wild Rift** (CX5): close games' losers no longer out-farm the winners.
* **The five suggested features**: early-game and objective statistics (CF2), league awards per split (CF1), a crest
  maker (CF4), faces through the years (CF5), contract clauses (CF3).
* **Worlds extra places** (WS1): one for the First Stand winner's region and one for the MSI winner's region; region
  places at format reviews follow results, strength and prestige.
* **Career timeline** (CT1): every club, academy and amateur side a player played for; day stand-ins come from around
  the team.
* **Names as links** (LK1): name lists drawn by id, so short or common handles ("ON", "13", "Viper") link too.

## 2. Verification and risks

Tests actually run are listed with their results in `docs/TASK_BOARD.md` and in the session report (rounds of the
changed classes; the full suite and the four APKs of this batch are recorded in `docs/CHANGELOG.md`). Nothing was run on
a phone. Risks: the new screens (early-game card and tab, Awards tab, crest editor, faces-through-the-years card,
contract clause fields, timeline stand-in rows) were checked by screen tests and the link audit, not seen on a device;
the Worlds rule applies to seasons planned from now on (a season already drawn up keeps its rule).

## 3. Pending tasks, in priority order

### UI4 · rebuild the UI (OpenAI Codex, next)

The owner (17 Dec 2026): "codex didnt hit what i expected for the ui so ill ask it to rebuild it fully", and later the
same day: "tell codex to rebuild the ui from scratch and keep everything in the code and gameplay, dont hide anything".
So: rebuild the whole UI from scratch in the Arena edition. Every page, tab, table, card, button, setting, statistic and
feature that exists now must exist in the new UI and be reachable; nothing is hidden, dropped or left out. The original
edition (`dev.uem.em`) stays as it is. If the owner describes a look or sends screenshots, follow them.

**Claude Code works at the same time** on SR1 (the global search freezes and crashes), NS1 and NP1 (the national team
page's squad selections and past rosters), SI1 (academy stand-ins) and RD1 (a test), see `docs/TASK_BOARD.md`. Do not
work on those; Claude Code merges your branch when you are done. Where you rebuild those pages, call the same
functions as the current pages do (Claude Code keeps the logic out of the UI files).

* Start from the tip of `claude/ultimate-esports-manager-et6ogw` (UI3 is already merged there), on a new branch
  `codex/ui4-…`. Unless the owner says otherwise, build the new UI as the Arena edition (`BuildConfig.ARENA`,
  `dev.uem.em.arena`, `ui/Arena.kt` and the `if (BuildConfig.ARENA)` branches) and keep the original edition working
  as the fallback, so the owner can compare and keep playing.
* UI only: no change to game rules, simulation or the saved model (a model change needs a migration and the owner's
  saves must keep loading; `docs/DECISIONS.md`).
* Keep every page and feature reachable (`ui/App.kt` lists the routes, `Screen.*`). The 17 Dec features live in:
  `ui/EarlyUi.kt` (match page firsts line and Early game tab, team page early-game card), `ui/ScreensData.kt`
  `earlyGroups` (stats columns), `ui/AwardsUi.kt` (league page Awards tab), `ui/CrestEditor.kt` and `ui/Crest.kt`
  (Crest button on the team page of a club without a real logo), `ui/FaceYears.kt` (player and coach pages, Hall of
  Fame peak faces), `ui/ScreensMgmt.kt` (contract dialog clause fields, Market Clause column, Pay release clause),
  `ui/PlayerScreen.kt` (career timeline with stand-in rows from `mgmt/CareerRows.kt`), `ui/Links.kt` (`PlayerNames`).
* Every name of a person, team, organisation or competition stays a link: use the explicit link composables of
  `ui/Links.kt` (`PlayerLink`, `PlayerNames`, team and competition links) wherever the ids are known; free-text
  linking (`LinkedText`) is only for news-like text. Real photos stay; drawn faces only for people without one.
* Check both editions with the screen tests (`testDebugUnitTest` and `testArenaDebugUnitTest`, `dev.uem.em.ui.*`,
  `UEM_LINKS=1` for the link audit) and screenshots at the Find N5 shapes (400×920, 920×400, 860×946, 946×860 dp) in
  both themes (`ui.ScreenshotWideTest`).
* Do not send APKs: end with the build request note for Claude Code (`AGENTS.md` §8).

### CX4 (P2, after UI4 unless the owner reorders): the open problems in `docs/KNOWN_ISSUES.md`

1. Academy players who outgrow their seniors between windows (the owner's own complaint; keep the frozen first
   season, an owner preference). New on 17 Dec: academy teams short at a position use the same unsigned stand-in for
   most of a season instead of signing someone (the "Academy (second) teams" row of `docs/KNOWN_ISSUES.md`).
2. Medium rows: the MLBB mage APC meta; memory growth in long careers (the owner's rule: no deleting history, no larger
   heap, no hiding errors); league dynasties in fictional leagues; phone profiling (needs a performance log from the
   owner: ask them).
3. Low rows: the quick model's farm less sharp than the full engines', LoL's narrow kill order, supports with few
   items, LoL league games of 39 minutes, winners' deaths a little above pro games, slow season-close steps, play-in
   wins counted as trophies in the unfiltered GOAT rankings, help texts that link ordinary words, `RoleDeathsTest` reading
   one world (pool several; the full suite's one failure on 17 Dec). Rows marked "by design" stay.

The owner deferred press conferences and promises (`docs/ROADMAP.md` → Deferred): do not build them.

## 4. Resume instructions

Read `AGENTS.md`, this file, `docs/TASK_BOARD.md` and the latest session report. Gradle needs
`ANDROID_HOME=/opt/android-sdk` (JDK 21); see `docs/BUILD_AND_TEST.md` for the test tasks, probes and both editions.

## Suggested next features

The owner's standing request (16 Dec 2026, `CLAUDE.md`): Claude Code ends every reply and every push with a short
list of features to build next and keeps this list current. They are suggestions, not approved work: build them only
when the owner asks. The five of 16 Dec were approved and built on 17 Dec. Current list, most useful first:

1. **Region standings page**: each region's international results, strength and prestige, the standing the format
   reviews use, and which regions are close to gaining or losing a Worlds place.
2. **Opponent early-game scouting** in Prepare for Match: the opponent's first blood and first tower rates, gold lead
   at the two marks and lanes won, from the new early-game numbers.
3. **Player milestones**: career kills, games, titles and seasons (a 1,000th kill, a 100th game, a first title) with
   news, social posts and a section on the player page.
4. **Form chart**: a player's rating game by game this season, with wins and losses, on the player page.
5. **Transfer-window planner** (Codex's idea, `docs/ROADMAP.md`): keep, promote or sign side by side before a window,
   with release clauses and contract ends in view.
