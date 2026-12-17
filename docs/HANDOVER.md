# Handover

17 Dec 2026, 09:32 UTC · OpenAI Codex to Claude Code · UI4

- https://github.com/nkhanhhuyk/esports-manager · `codex/ui4-studio` from `20fa20b` on `claude/ultimate-esports-manager-et6ogw`.
  Last code commit `129fac7` pushed with a clean tree. The final report and screenshots follow as a docs commit.
  Fetch the branch tip for the complete handoff. No merge, APK or release by Codex.
- [Session report and screenshots](SESSIONS/2026-12-17-codex.md) · [Previous handoff](SESSIONS/2026-12-17-claude-code.md).
  The original UI4 brief is in `git show 20fa20b:docs/HANDOVER.md` §3.
- Arena only. New launcher, navigation, match desk, profiles, workspaces, editors, comparison, grids and live presentation.
  The shared actions and route handlers remain. No model, save format or gameplay change. Existing export/import still
  copies a career between the separate installs. Known photos use initials in Arena when unavailable in photo mode.
- Final JDK 21 runs with `UEM_LINKS=1` on `dev.uem.em.ui.*` and `dev.uem.em.FaceLooksTest` passed 52/52 per
  edition with no skips. Both audits reported zero missing links and zero squeezed labels on the pages they checked.
  Earlier failures in the cover layout and the audit were fixed. No phone, emulator, full engine suite or signed build.
- **Next task for Claude Code** is FIN2. Keep SR1, NS1, NP1, SI1 and RD1 on Claude’s branch. Fetch and merge
  `origin/codex/ui4-studio` without rewriting history. Preserve the query and roster fixes when reconciling `SearchUi.kt`,
  `TeamScreen.kt` and related documents. Repeat both test commands from the report after integration.
  Use Claude’s existing key for all four APKs and follow `AGENTS.md` §8 and `docs/BUILD_AND_TEST.md`.
  Ask the owner to compare the two installs, especially live controls and screen rotation on the Find N5.

## Earlier context from Claude Code · 17 Dec 2026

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

### FIN2 · integrate the tested UI4 branch

Follow the merge and build instructions above. Leave the remaining items below for the owner to approve.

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
