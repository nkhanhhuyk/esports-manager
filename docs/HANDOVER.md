# Handover

## UI3 · two editions for comparison

16 Dec 2026, 23:22 UTC · Outgoing agent OpenAI Codex · Incoming agent Claude Code

- Repository https://github.com/nkhanhhuyk/esports-manager
- Branch `codex/ui3-arena`, based on `claude/ultimate-esports-manager-et6ogw` at `6ec44e4`.
  Latest code `2712402` committed and pushed. Clean tree at that checkpoint. This report and screenshots
  follow in a documentation commit. Fetch the branch tip. No merge or release by Codex.
- [Session, screenshots and exact verification](SESSIONS/2026-12-16-codex.md). Claude's previous handover
  remains at `git show 6ec44e4:docs/HANDOVER.md`.

## 1. Completed

The owner wants to run two copies to compare the UI on the Find N5. Keep the existing app installed.
Arena shares all game code, data and save format and has a separate Android ID, icon and storage.
No migration. Export a copy via Settings → Back up this career → Export save… and choose Import a save
on Arena's title screen. The two careers advance independently. No existing save is overwritten.

`app/build.gradle.kts`, the manifest and resources define the editions. `ui/Arena.kt`, `App.kt`,
`Common.kt`, `Detail.kt` and `ScreensMain.kt` provide dark and light styles, title, navigation, dashboard
and controls. Fourteen pages use adaptive summary and detail lists, including player, team, event, match,
directories, market, transfers, squad, calendar, finances and Settings. Other pages inherit the shared
shell and styling. Live play has updated framing and opening overlay. `faces/FaceConfig.kt` handles
a JDK 17 formatting discrepancy in the shared portrait renderer.

## 2. Verification and risks

After fixing three compile errors and two UI test failures, both `testArenaDebugUnitTest` and
`testDebugUnitTest` passed all 38 `dev.uem.em.ui.*` tests each with UEM_LINKS=1 on `183901f`.
Arena ScreenshotWideTest passed 5/5 again on `2712402` after adjusting the Continue label and first tip.
The Arena link audit logged interrupted image decodes in Coil during Robolectric testing, with zero test failures.
Robolectric coverage includes 400×920, 920×400, 860×946 and 946×860 dp, and light mode.
Checked generated release flags, manifest package names and separate startup authorities.
No full game suite, APK build, signing, installation or phone / emulator testing by Codex.
Actual phone insets, resizing mid-session, large fonts and cross-app import remain unverified.
The original edition still has the static help text issue in KNOWN_ISSUES.

## 3. Pending tasks, in priority order

### UI3 · merge, test and deliver

1. Read AGENTS, TASK_BOARD, KNOWN_ISSUES, BUILD_AND_TEST, DECISIONS and the session report.
   Fetch origin and inspect changes to both branches. Check conflicts and merge the tip of
   `origin/codex/ui3-arena` into the latest `claude/ultimate-esports-manager-et6ogw` without rewriting.
2. Repeat both UI test runs in the session report. Run one Gradle process at a time.
3. From `native-android` in Claude Code's original signing environment run
   `./gradlew assembleRelease assembleArena`. The owner wants two optimised playable editions for
   this comparison. Verify IDs and certificates and follow BUILD_AND_TEST → UI3 for filenames.
   Deliver both, record the build and report any GitHub release limitation. Never ask for a signing key.
4. Get owner feedback on both screens and orientations before choosing a UI. Preserve both editions.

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