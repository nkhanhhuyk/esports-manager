# Handover

The latest state for whichever agent works next. Rewrite this file at every handover (AGENTS.md §5); older
handovers live in `docs/SESSIONS/`.

## UI3 in progress · 16 Dec 2026

OpenAI Codex on `codex/ui3-arena` from `6ec44e4`. The owner wants two installs, original and Arena, for comparison.
Same game and data with independent app storage. Claude Code builds and signs both in its original environment.
See BUILD_AND_TEST. The release and Arena manifests resolve to different names, icons and IDs. Arena.kt, App.kt, Common.kt,
Detail.kt and ScreensMain.kt add an adaptive shell, title, dashboard and shared styles. Player, team, staff,
event, match, squad and Settings pages use two scrollable panes where space permits. Base Arena build passed FitColumnsTest (2) and SaveBindingTest (1) before the design changes.
The first design compile found three nested width references. Fixed those, extended the adaptive pages
and ran Arena UI coverage with UEM_LINKS enabled. 36 of 38 passed. Addressed the two findings
(JDK 17 face coordinate formatting and catalog / tournament format false positives in LinkAuditTest).
Screenshot review also prompted a shorter phone toolbar, wrapping stat labels and a raised live title card.
Both editions passed 38/38 UI tests with link checks on 183901f. Aligned the Arena tutorial and toolbar wording. Focused repeat pending. No APK or device check. The previous report is preserved below.

## Header

| | |
| --- | --- |
| Outgoing agent | Claude Code (cloud session) |
| Incoming agent | **ChatGPT / OpenAI Codex** for the UI rebuild (task UI3; the owner's plan, 16 Dec 2026; the owner writes that prompt). Builds and APKs stay with Claude Code (`AGENTS.md` §8) |
| Written | 16 Dec 2026, about 14:45 UTC; §5 and §6 completed about 16:00 UTC, after the full suite and the build |
| Branch | `claude/ultimate-esports-manager-et6ogw`. `main` is more than 260 commits behind it: start from this branch, not from `main`. The remote also has `codex/cx1-buy-anywhere` (Codex's CX1 work, already merged here) |
| Latest code commit | `e827e0f` (the handover commit: `285a5ae`, CX2, plus a corrected help text in Settings → Faces, `ui/ScreensExtra.kt`). Later commits change docs only; the newest is `git log -1` |
| APKs | see §6 |
| Working tree | clean after the handover commit; build outputs and `native-android/release/` are git-ignored |

**Why this handover.** The owner's next request for another agent is a rebuild of the UI (UI3) by ChatGPT / OpenAI
Codex. Before that, the owner asked Claude Code (16 Dec) to finish what it was doing (faces and farm), to suggest the
next features at the end of every reply and push, and to leave the project ready for an easy handover. Everything the
owner asked for is finished; no change is half-done. The owner said they will write the UI3 prompt themselves, so
this handover has no standalone prompt (an exception to `AGENTS.md` §5, step 5, at the owner's request).

## 1. Summary of the session (16 Dec 2026, after taking the batch back from Codex)

Task IDs are those of `docs/TASK_BOARD.md`; method and numbers in `native-android/docs/UPGRADE_REPORT.md`,
forty-seventh and forty-eighth follow-ups.

* **CX1 checked** (Codex: Mobile Legends and Honor of Kings heroes buy items anywhere). Its branch was merged (a
  fast-forward; no history rewritten) and its round of 15 test classes rerun on `a964c56`: 19 tests, all passed.
* **FC1 faces** (`7213260`, `06e682f`): facesjs, the library of the zengm face editor (the owner's fork
  github.com/nkhanhhuyk/facesjs, Apache-2.0, `third_party/facesjs/`), ported to Kotlin with a bundled parts file
  (`assets/faces/parts.json`, made by `scripts/faces/`) and an SVG renderer (`faces/`): faces are drawn on the phone
  without internet. A face editor page (`ui/FaceEditor.kt`, `Screen.Face`) changes a face part by part, draws random
  ones, opens the zengm editor and reads faces pasted from it (kept in `World.faces`). Club kit colours
  (`ui/TeamColors.kt`) for badges, shirts and headers. Settings → Faces.
* **FC2 faces** (`ee44c3d`), the owner's follow-up:
  * every person has their own face: builds are one-to-one from the id, in layers (`FaceGen.structure`), unique while
    there are under about 1.9 million players and 98,838 staff;
  * looks follow the person's background for all 250 countries and territories and 107 name pools (46 look profiles
    mixed per country, `faces/Looks.kt`);
  * faces are made as people join the game and change with age (`FaceGen.person`): hairstyles over the years, beards,
    grey hair, baldness, glasses. Nothing is stored, so no save change and no migration; edited faces are kept;
  * real players and coaches keep their real photos: drawn faces and the editor only for generated people and people
    without a photo (`FaceArt.editable`); initials, not a face, show while a photo loads.
* **Logos**: facesjs makes faces only and has no logo generator; the game's generated club and competition logos
  (`ui/GenLogos.kt`, now in each club's kit colours) stay.
* **CX2 farm follows the game** (`285a5ae`): after laning, a team behind in gold gives up part of its last hits
  (`MobaEngine.MAP_PRESSURE`); the quick model splits creep score and gold by how one-sided the game was
  (`QuickSim.farmRate`); the quick model's five MOBA tables were measured again, which also fixed its kill shares
  (carry first, as in the full engines). Numbers in §5.
* **The owner's standing requests** are now in `CLAUDE.md` (suggested next features at the end of every reply and
  every push, kept in the section below; both APKs with every build; real photos kept) and in `docs/DECISIONS.md` →
  Owner's preferences.
* Builds: `06e682f` (CX1 and FC1) and this session's final pair (§6).

## 2. Important files changed in this session

Paths are under `native-android/app/src/main/java/dev/uem/em/` (tests under `…/src/test/…`).

| File | Change |
| --- | --- |
| `faces/FaceConfig.kt`, `FaceParts.kt`, `FaceSvg.kt`, `MiniSvg.kt`, `PathData.kt` (new); `assets/faces/parts.json` | FC1: facesjs's face model and parts, an SVG renderer for Compose |
| `faces/FaceGen.kt`, `faces/Looks.kt` (new) | FC1: facesjs's `generate()`; FC2: one-to-one builds (`structure`), 46 look profiles mixed per country and name pool, faces by age (`person`) |
| `ui/FaceArt.kt` (new), `ui/FaceEditor.kt` (new), `ui/Pics.kt`, `ui/StaffUi.kt`, `ui/PlayerScreen.kt`, `ui/ScreensExtra.kt`, `ui/GameVm.kt` (`Screen.Face`), `model/Model.kt` (`World.faces`) | pictures by the Faces setting (photos first), the editor page, initials while photos load, Settings → Faces |
| `ui/TeamColors.kt` (new), `ui/GenLogos.kt`, `ui/TeamScreen.kt`, `ui/SocialUi.kt` | club kit colours |
| `sim/MobaEngine.kt` | CX1 (Codex): `Rules.shopAnywhere`; CX2: `MAP_PRESSURE`, `MAP_CAP`, `MAP_EXP` (environment overrides `UEM_MAPZ`, `UEM_MAPZ_CAP`, `UEM_MAPZ_EXP`), the `held` share of last hits, farm diagnostics 14 (last hits given up) and 15 (under the team's own tower) |
| `sim/QuickSim.kt`, `sim/QuickTables.kt` | CX2: `FARM_SHARE`, `farmRate`; the five MOBA tables measured again on 16 Dec (VALORANT, CS2 and `HAND_K` kept) |
| tests | new `FaceLooksTest` (4), `ui.FacesTest` (8), `ui.FaceShotTest`; `FarmDiagTest` splits games into thirds by how close they were; `FightOutcomeTest` and `QuickBoxScoreTest` hold farm limits per third; `BoxScoreTest` 1,500 games and `ItemsTest` 40 (sample noise); `QuickTableProbeTest` takes `UEM_TITLES` |
| docs | `CLAUDE.md`; `docs/CHANGELOG.md`, `DECISIONS.md`, `DEVELOPMENT_STATUS.md`, `KNOWN_ISSUES.md`, `ROADMAP.md`, `TASK_BOARD.md`, this file, the session report `docs/SESSIONS/2026-12-16-claude-code.md`; `UPGRADE_REPORT.md` forty-seventh and forty-eighth follow-ups; `third_party/facesjs/` (licence and notice) |

## 3. Pending tasks, in priority order

**Recommended next task: UI3**, the owner's next request. Then CX4, then the proposed features CF1–CF3 and the list
under "Suggested next features" (only when the owner asks).

### UI3 (P1, owner 16 Dec): rebuild the UI, every feature kept

The owner writes the prompt ("my next prompt for chatgpt will be to rebuild the ui again"). What the UI is now and
what must keep working (each point an earlier owner request; tests named where there are some):

* **Size and shape.** `ui/` has 69 files and about 19,500 lines of Compose. The screens read one `World` graph
  directly; `GameVm` (`ui/GameVm.kt`) holds the state and the navigation: 43 screen types in `GameVm.Screen` (Home,
  Competitions, Teams, Players, More, Squad, Market, Inbox, Finances, Board, History, Patches, Schedule, Stats,
  Settings, competition, news article, team, organisation, player, staff member, face editor, match, compare, world,
  watch, tier lists, competition editor, solo queue, rankings, replay, libraries, map book, social media, road to
  internationals, circuits, prepare for match, search, business, staff directory, transfers…). Every page and every
  action must stay reachable; `docs/ARCHITECTURE.md` → UI and `docs/GAME_MECHANICS.md` describe what they show.
* **Leave the game alone.** The rebuild should change `ui/` (and resources) only: the simulation, the saves and the
  data stay as they are, and a save made before the rebuild must load after it (`ui.SaveBindingTest`, the save
  tests).
* **Links.** Every name of a player, team, organisation, competition or staff member is a link (`ui.LinkAuditTest`;
  `UEM_LINKS=1` for the full audit).
* **Back** returns to the previous page with its scroll position, tabs and filters (for example the Events game
  filter); the bottom bar and the side menu open pages fresh.
* **Every screen.** Wide and two-pane layouts for tablets and foldables, both orientations (the owner plays on a Find
  N5, cover and inner screen); light and dark themes (`ui/Common.kt`, `GameVm.setTheme`). `ui.ScreenshotTest` and
  `ui.ScreenshotWideTest` render real screens to `app/build/screens/*.png`.
* **Tables.** Numbers are never cut off (`ui.FitColumnsTest`).
* **Browse while simulating** (as in Basketball GM): the sim strip, the ticker of the followed team's schedule and the
  followed-team switcher with search (`ui.TickerShotTest`, `ui.SimLoopTest`); no full-screen "working" pages; autosave
  after every Continue; simulation keeps running in the background (foreground service).
* **Heat.** The screens redraw on `GameVm.version` / `touch()`, about once a second while simulating, and 2D replays
  are not drawn in the background. Keep both (the owner's phone heated up before).
* **Pictures** always through `PlayerPic`, `StaffPic` and `TeamPic` (`ui/Pics.kt`, `ui/FaceArt.kt`): real photos first,
  initials while they load, drawn faces only for people without a photo (unless Settings → Faces is on "Faces for
  all"), the face editor (`Screen.Face`) only where `FaceArt.editable` allows; club colours from `TeamColors.of(org)`;
  painted art from `ui/ArtPool.kt`. Pictures load from their owners' servers; offline, the game's own drawings show.
* **Search and tips**: global search (`ui/SearchUi.kt`), walkthrough tips (`ui/TipsUi.kt`).
* **Names in free text** (news, inbox, history lines) become links through `LinkedText` (`ui/Links.kt`). Help texts go
  through it too (`Muted`), so ordinary words that are also player handles turn into links (Settings: "Follow",
  "Cool", "heat", "nothing", "Save"; `docs/KNOWN_ISSUES.md`): link names only in game text.
* **Screen tests**: the 18 classes in `app/src/test/java/dev/uem/em/ui/` must pass, updated with the same coverage if
  pages move. Under Robolectric a text field inside a dialog never lets Compose go idle: tests set
  `searchListsInDialogs = false` (`ui/Detail.kt`, `docs/BUILD_AND_TEST.md`); that is why the face editor is a page.
* **No phone** in the agents' environments: Robolectric screenshots are the only way to look at the screens; say what
  was not seen on a phone.
* **No APKs from other agents**: end with the build-request note of `AGENTS.md` §8; Claude Code builds and sends them.

### CX4 (P2, owner 16 Dec: "fix whatever issues as well"): the open problems in `docs/KNOWN_ISSUES.md`

1. Academy players who outgrow their seniors between windows (the owner's own complaint; keep the frozen first
   season, an owner preference).
2. Medium rows: the MLBB mage APC meta; memory growth in long careers (the owner's rule: no deleting history, no larger
   heap, no hiding errors); league dynasties in fictional leagues; phone profiling (needs a performance log from the
   owner: ask them).
3. Low rows: farm after CX2 (close games in Honor of Kings and Wild Rift, the quick model less sharp), LoL's narrow kill
   order, supports with few items, LoL league games of 39 minutes, winners' deaths a little above pro games, slow
   season-close steps, play-in wins counted as trophies in the unfiltered GOAT rankings. Rows marked "by design" stay.

### CF1–CF3: features Claude Code proposed (after UI3 and CX4 unless the owner reorders)

Read the code first and extend what exists. Every change to the saved model needs a migration (`docs/ARCHITECTURE.md`
→ Saves) and attention to memory (`docs/DECISIONS.md`: packing).

* **CF1 League awards per split**: All-Pro first, second and third teams for every league and split, Rookie of the
  Split, Coach of the Split and a yearly Most Improved award, on league pages, the player's Awards tab, staff pages and
  news. Existing awards are in `mgmt/Career.kt` and `comp/Competitions.kt`; balance by position like
  `comp/FairAward.kt`; decide how they weigh in the GOAT and Hall of Fame (`mgmt/Legacy.kt`).
* **CF2 Early-game and objective statistics** for the five MOBAs: gold, experience and creep score difference at 10 and
  15 minutes, first blood, first tower and first objective rates, objective control, kill participation and damage
  share, with the usual Year / Split / League / Competition filters. Record them when a game is simulated (replays are
  not kept for most games), in packed form, for the quick model too; respect box score retention.
* **CF3 Player contract clauses**: buyout (release) clauses, negotiable signing bonuses (today a flat 5 % of the
  salary, `mgmt/Market.kt`) and performance bonuses paid through the ledger (`mgmt/Economy.kt`); AI clubs use them;
  old saves get contracts without clauses.

The owner deferred press conferences and promises (`docs/ROADMAP.md` → Deferred): do not build them.

## Suggested next features

The owner's standing request (16 Dec 2026, `CLAUDE.md`): Claude Code ends every reply and every push with a short
list of features to build next and keeps this list current. They are suggestions, not approved work: build them only
when the owner asks. Current list, most useful first:

1. **Early-game and objective stats (CF2)**: CS, gold and XP difference at 10 and 15 minutes, first blood / tower /
   objective rates, kill participation and damage share on match, player and team pages, so the player sees who wins
   lanes and how the new farm gaps build up.
2. **League awards per split (CF1)**: All-Pro first / second / third teams, Rookie, Coach and Most Improved for every
   league: more to win and more history on league and player pages.
3. **Crest maker for club logos**: shapes, charges and monograms in the club's colours, editable like faces, so a club
   can have a logo of its own (facesjs has no logo maker).
4. **Faces through the years**: a player's or coach's face at each age on their page and in the Hall of Fame, now that
   faces change with age.
5. **Contract clauses (CF3)**: buyout clauses, signing and performance bonuses, for more ways to win or lose a
   transfer.

## 4. Bugs and blockers

* **Signing key**: only in Claude Code's environment, so only Claude Code delivers APKs (the owner's rule,
  `AGENTS.md` §8). An APK signed elsewhere would not install over the owner's app.
* **Releases**: creating GitHub releases is refused in Claude Code sessions (HTTP 403); the owner adds them by hand
  (`docs/BUILD_AND_TEST.md` → Releases).
* **No phone or emulator** in the agents' environments: Robolectric screen tests and JVM tests only. Never claim a
  change was tested on a device. The faces and the farm change were not seen on a phone.
* AI Horde art scripts need the owner's key as a secret of the environment (`scripts/art/README.md`), never in a file
  or the chat.
* Open issues: `docs/KNOWN_ISSUES.md`.

## 5. Tests

* CX1 round on `a964c56` (15 classes, 19 tests): all passed.
* FC1 on `06e682f`: every `ui.*` screen test and the save tests, 49 tests, 2 skipped (opt-in probes), no failures.
* FC2 on `ee44c3d`: `FaceLooksTest` (4), `ui.FacesTest` (8), `ui.FaceShotTest`: 13 tests passed (50,000 faces in
  0.6 s; over 460 people restyled three or more times by 40: 99 %; beard at 19: 19 %, at 35: 45 %; grey or bald at 60:
  all; glasses at 60: 64 %).
* CX2 round on the CX2 code before its commit, with `UEM_FARM=1 UEM_FARM_N=200`: `FightOutcomeTest`, `BoxScoreTest`,
  `ItemsTest`, `QuickBoxScoreTest`, `KdaTest`, `QuickCalibrationTest`, `KillSpreadTest`, `ClassKillsTest`,
  `ComebackProbeTest`, `ObjTallyTest`, `PacingTest`, `RoleDeathsTest`, `FarmDiagTest`: 16 tests, all passed (10 min
  17 s). Creep score of winners against losers in the closest / middle / most one-sided third of games: MLBB −2 / +17 /
  +40 %, HoK −10 / +10 / +30 %, Wild Rift −10 / +8 / +32 %, LoL −3 / +6 / +22 %, Dota 2 −4 / +16 / +33 % (before: the
  most one-sided third +1 to +12 %); all games +6 to +15 %. Winners' deaths / losers' 0.53–0.68. Quick model, kill
  shares: MLBB gold lane 33 % against mid 30 %, HoK farm lane 34 / 30, LoL bot 35 / 30, Dota 2 position 1 36 /
  position 2 31. Reverse sweeps: 49 of 780 two-game leads (6.3 %).
* **Full unit suite on `285a5ae`** (16 Dec, 66 minutes): 262 tests, 26 skipped (opt-in probes), **1 failed**:
  `FeaturesTest.fastSimulationAndLadders`, a wall-clock comparison (60 days on the quick model took 8,358 ms against
  10,454 ms on the full engines; it needs under 75 %). Not caused by this session's code: run back to back on the same
  machine, the quick run took as long on `fad1ab5` (8.5 and 8.9 s), where the morning's suite passed, as on the new
  code (8.4 and 9.9 s); the test passes on its own. Recorded in `docs/KNOWN_ISSUES.md`; no limit was loosened.
* On `e827e0f` (with the corrected Settings → Faces text): `ui.ScreenshotTest`, `ui.FaceShotTest`, `ui.FacesTest`
  (10 tests) and `FeaturesTest` (3 tests) passed.
* Not done: anything on a phone.

## 6. Build and APK status

* **Latest pair: from `e827e0f`** (16 Dec, after the full suite): FC2 faces, CX2 farm and the corrected Settings →
  Faces text. Release 9.2 MB (9,170,536 bytes, not debuggable), debug 24.8 MB (24,798,582 bytes, debuggable), both
  signed with the usual key (`apksigner verify` passed on both, the same certificate as every earlier build, so they
  install over the previous version and keep the save). Both contain the new code (the new Settings text and the CX2
  map-control setting are in their dex files). Sent in the chat.
* Earlier on 16 Dec: the pair from `06e682f` (CX1 and FC1), sent in the chat.
* Copies of the latest pair are in `native-android/release/` (`esports-manager-native.apk`,
  `esports-manager-native-debug.apk`; git-ignored, not in a fresh clone).
* No GitHub release: this session type may not create one. The owner can add it by hand (`docs/BUILD_AND_TEST.md` →
  Releases).
* The next build: whoever finishes UI3 tells Claude Code which commit to build (`AGENTS.md` §8).

## 7. Decisions and risks

* Decisions of this session are in `docs/DECISIONS.md`: faces one-to-one and by background, computed rather than
  stored; photos kept; CX2's map control and the quick model's farm split; larger samples for two noisy tests. The
  owner's preferences (pictures of people, suggested next features, logos) are under Owner's preferences.
* Faces are computed from the id, the names, the nationality and the age; changing `faces/Looks.kt` or
  `FaceGen.structure` changes everyone's face in every save (edited faces excepted). Do that only on purpose.
* Engine statistics move by a few per cent with any engine change (one simulated world per test). After touching the
  MOBA engine, run the CX2 round of §5; `RoleDeathsTest`'s LoL kill order is the closest to its limit.
* The first season stays frozen (no transfers and no promotions inside organisations), as the owner asked earlier.
* CF1–CF3 and the suggested features are Claude Code's proposals, not the owner's requests.

## 8. How to resume

**ChatGPT / OpenAI Codex (UI3):**

1. Read `AGENTS.md`, this file, `docs/TASK_BOARD.md`, `docs/BUILD_AND_TEST.md`, `docs/ARCHITECTURE.md` (UI) and
   `docs/DECISIONS.md` (Owner's preferences).
2. `git fetch origin`; check `claude/ultimate-esports-manager-et6ogw` for commits newer than this file, and make your
   own branch from it (for example `codex/ui3-rebuild`), not from `main`. Never force-push, rewrite or revert another
   agent's branch.
3. Build and run the screen tests first (`docs/BUILD_AND_TEST.md`; the Android SDK path, one Gradle build at a time),
   and keep their screenshots as the "before".
4. Rebuild page by page; run the screen tests and `LinkAuditTest` after each step; commit and push after each
   milestone, unfinished work included (the next agent sees only what was pushed).
5. Finish with the full suite and the build-request note for Claude Code (`AGENTS.md` §8). Send no APK.

**Claude Code (next session):**

1. Read `CLAUDE.md` (the owner's standing requests: suggested next features at the end of every reply and push, kept
   current in "Suggested next features" above; both APKs with every build; real photos kept), `AGENTS.md`, this file.
2. If the owner forwards a build request or says another agent stopped: fetch, find its branch, read its commits and
   docs, merge it (a plain merge), run the tests that cover the change, then build, check and send both APKs and note
   the build in `docs/CHANGELOG.md`.
3. Otherwise continue with §3 in order.
