# Handover

CX4 · Quick farm in close games now −2 to +5%. Corrected the speed test to include simulation. Indexing competition history for the season-end prestige calculation. See the 18 Dec session report.

CX4 · Use focusable scrolling menus for searchable selectors and the schedule picker. Removed the test-only dropdown fallback and added a real search and select test.

CX4 · FeaturesTest now compares match-phase nanoseconds for identical 60-day schedules with the same strict 75% limit.

CX4 · Static Settings and performance help use plain text in both editions. Keep name matching in news, history, inbox and social posts.

CX4 · Split rating snapshots, swing calculations, staff work and academy scouting across main-thread yields in season close. Preserve player order, keep one shared scouting pool and reuse the random stream.

CX4 · Exclude international play-in wins from player honours and the unfiltered player and coach GOAT trophy counts. Actual results and match histories remain available.

CX4 · Trial earlier late-game wave scaling in LoL, Wild Rift tower pressure, sharper quick-model creep score differences and early support income in WR, HoK and LoL. Verify balance before merging.

CX4 · Added the slowest timed main-thread simulation step and date to the shared performance summary. Existing log files remain readable. The Find N5 still needs a repeat run.

CX4 · In fictional top leagues after the freeze, academy discovery level now draws on regional and senior-team strength. No forced results or changes to established real leagues.

NF1–NF5 · Expanded checks at d22b157 passed 23/25, including academy, meta and compact storage tests. Linked region place counts to events after two untappable labels (MSI and Worlds). Removed early exits in composable loops and use the actual app navigation host in NextFeaturesTest after a repeated Compose failure. Pending retest.

CX4 · Empty proficiency maps share zero-length storage and allocate on first write. Trim spare capacity at season close and release retired players’ rebuildable speed caches. History stays intact.

CX4 · MLBB mage patches now use the full mage preference in the gold lane. Other patches and games keep their draft preferences. Raised the MLBB regression floor to 60%.

CX4 · Review AI academy promotions weekly after the first season at +3 ability. Recheck imports after each move. No changes to the freeze, temporary call-ups or user lineups.

NF2 follow-up · NextFeaturesTest on 6606c63 failed when opening Prepare for Match (Compose start/end imbalance). Moved both loading states outside the lazy item bodies in PrepareUi. Retest pending. FightOutcomeTest, QuickBoxScoreTest and BotMetaScanProbeTest passed.

OpenAI Codex · codex/next-features from 6316f76. Original and Arena each passed 64/64 on 2ec1b9a. Both link audits found 0 untappable names and 0 squeezed labels. Added NextFeaturesTest and extended LinkAuditTest for the new reports.

- NF5 · Market → Transfer planner compares independent keep, promote and shortlist options for each position. WindowPlan applies chemistry, imports, salary cap, clause and sponsor-aware cash projections without committing a deal. Other starters stay on payroll. Baseline probes completed successfully on 6316f76.

- NF4 · Player → Form loads weekly box scores off-thread, marks wins and losses, links to the chosen match and compares retained games with the full season average. No retained games produces an explicit message.

- NF3 · Career milestones from in-save games only. Every 1,000 kills, 100 games or wins, five seasons overall or at one organisation, first and every fifth title trigger news and a Chirp post. News.milestonePlayer defaults to −1 for old live and packed stories. Transient counters rebuild from season lines.

- NF2 · Prepare for Match shows both MOBA teams’ season firsts and gold, CS and win counts by actual position at both marks. LaneScout reads retained games and season totals off-thread. Missing observations are shown as unavailable.

- NF1 · More → Region standings or World → Region standings. RegionReport reads Formats review inputs, fixed calendar rules, earned Worlds bonuses and the closest legal seed exchange. RegionUi uses the shared off-thread report reader.

17 Dec 2026, evening · Claude Code → OpenAI Codex (the next agent the owner picks) · after UI4

- **Repository** https://github.com/nkhanhhuyk/esports-manager · branch `claude/ultimate-esports-manager-et6ogw`.
  App code at `5354b7c`. Codex's UI4 branch (`codex/ui4-studio` at `255a0c7`) was merged as `8475be3`. The docs
  commit that adds this file is the branch tip. Clean tree, pushed.
- **Builds**: four APKs from `5354b7c` (both editions, release and debug) were sent in the chat. See `docs/CHANGELOG.md`.
  No GitHub release: this session type may not create one (`docs/BUILD_AND_TEST.md` → Releases has the manual steps).
- **Tests**: full unit suite on `5354b7c` (original edition, link audit on): 168 classes, 295 tests, 28 skipped (opt-in probes), no failures (79 min). Arena's screen tests passed after a test fix (§2).
- **Next task**: section 5 has the prompt for Codex: the five features the owner asked for, then the open issues.

## 1. Completed (17 Dec 2026, evening, Claude Code)

* **FIN2: UI4 merged and built.** Codex's Arena rebuild was merged with a plain merge; its history was not rewritten.
  There was one conflict, `ui/SearchUi.kt`. It was resolved by keeping Codex's layout with SR1's off-thread search
  inside it. `ui/TeamScreen.kt` merged by itself: Codex's passport header and starting five, plus NS1's squads and
  NP1's past rosters. The original edition is still built and kept.
* **SR1**: the search no longer freezes or crashes.
* **NS1**: national squad selections are kept for every season.
* **NP1**: past rosters list everyone called up each year.
* **SI1**: AI academies sign cover for long gaps, and no under-age player starts.
* **RD1**: `RoleDeathsTest` pools three worlds.

Details, files and measurements are in `docs/TASK_BOARD.md` (the evening batch) and `docs/KNOWN_ISSUES.md` → Resolved.

## 2. Verification and risks

All on the build machine (JDK 21; screen tests with Robolectric); nothing ran on a phone.

| Round | Result |
| --- | --- |
| SR1, NS1, NP1: `ui.SearchTest`, `NationalHistoryTest`, `NationsTest`, `SaveFormatTest`, `ui.NationalPagesTest` | 9 of 9 passed (before the merge) |
| SI1: `SubsTest`, `AcademyCoverTest` | `SubsTest` passed. `AcademyCoverTest` failed on its first run: it injured every player who plays bot, which also emptied jungle and support. Fixed in the test; it then passed |
| Arena edition after the merge: `ui.*` and `FaceLooksTest`, `UEM_LINKS=1` | 55 tests, 54 passed. The failure was `ui.NationalPagesTest`: it clicked the Roster tab by its text, and in Arena the tab itself takes the click. It now clicks the tab's tag (`5354b7c`). It and `ui.SearchTest` then passed (3 of 3). Link audit: 0 names that cannot be tapped, 0 squeezed labels |
| Full unit suite, original edition, after the merge (`5354b7c`, `UEM_LINKS=1`) | 168 classes, 295 tests, 28 skipped (opt-in probes), **0 failures** (79 min 34 s). Includes the screen tests (23 classes, 51 tests) with the link audit (0 names that cannot be tapped, 0 squeezed labels) and the pooled `RoleDeathsTest` (58 s; bot carry against mid: Dota 2 9.36 against 9.28 kills a game (1.01), Honor of Kings 3.30 against 3.01 (1.10), MLBB 4.00 against 3.67 (1.09), LoL 3.65 against 3.29 (1.11), Wild Rift 4.02 against 3.24 (1.24)). `FeaturesTest`'s timing check passed this time |
| Four APKs from `5354b7c` | built in 8 min 35 s; all four signed with the usual key (certificate SHA-256 `8b4d41b1…abfb`, v2 signature verified); `dev.uem.em` and `dev.uem.em.arena`; releases not debuggable, debug builds debuggable; sent in the chat |

Risks:

* UI4 was checked only by screen tests and screenshots. Folding, rotation, touch latency and photo loading have not been
  tried on the Find N5. The owner will compare the two installs (Arena is `dev.uem.em.arena`, beside the original).
* NS1 adds `World.squadArchive` to the save. Old saves load, but squads deleted before this change cannot come back.
* SI1 changes what AI academies do: an academy short at a position for four weeks or more signs a young player. Over
  a season they sign a few more prospects than before.

## 3. Pending tasks, in priority order

1. **The owner's verdict on UI4.** If the owner reports problems with either edition, fix them first. Keep both
   editions, and keep every feature reachable in both.
2. **The five features** (asked for by the owner on 17 Dec, in the prompt below): NF1 region standings page, NF2
   opponent early-game scouting, NF3 player milestones, NF4 form chart, NF5 transfer-window planner.
   `docs/TASK_BOARD.md` → "Next batch" has the details.
3. **CX4: the open rows of `docs/KNOWN_ISSUES.md`**, in the order of section 5. Rows marked "by design" stay as they are.

The owner deferred press conferences and promises (`docs/ROADMAP.md` → Deferred). Do not build them.

## 4. Resume instructions

Read `AGENTS.md`, this file, `docs/TASK_BOARD.md`, `docs/KNOWN_ISSUES.md`, the two 17 Dec reports
(`docs/SESSIONS/2026-12-17-claude-code.md`, `docs/SESSIONS/2026-12-17-codex.md`) and `docs/ARCHITECTURE.md` →
"Original and Arena". Gradle needs `ANDROID_HOME=/opt/android-sdk` and JDK 21. Run one Gradle build at a time.
`docs/BUILD_AND_TEST.md` covers the test tasks (`testDebugUnitTest` for the original edition,
`testArenaDebugUnitTest` for Arena), the opt-in probes (`UEM_…` variables) and the link audit (`UEM_LINKS=1`).

## 5. Prompt for Codex (after UI4)

The owner gives this to Codex as it stands:

```text
Repository: https://github.com/nkhanhhuyk/esports-manager
Start from the tip of claude/ultimate-esports-manager-et6ogw (code 5354b7c, with your UI4 merged as 8475be3) and work
on a new branch, codex/next-features. Push early and often.

Read first: AGENTS.md (all of it), docs/HANDOVER.md, docs/TASK_BOARD.md, docs/KNOWN_ISSUES.md,
docs/SESSIONS/2026-12-17-claude-code.md, docs/ARCHITECTURE.md ("Original and Arena") and docs/BUILD_AND_TEST.md.

Your UI4 rebuild is merged and both editions were built and sent to the owner. Claude Code's fixes since then:
SR1 search freeze and crash; NS1 national squads kept for every season; NP1 past rosters list everyone called up;
SI1 AI academies sign cover for long gaps, and no under-age starters; RD1 RoleDeathsTest pools three worlds.
Keep them. If the owner reports problems with UI4 in either edition, fix those first.

Rules (from AGENTS.md and the owner):
- Keep everything in the code and the gameplay; hide nothing. Every feature stays reachable in both editions
  (original dev.uem.em and Arena dev.uem.em.arena). New screens work in both and use the shared screens with the
  Arena layout rules.
- Every player, team, organisation, competition and staff name is a link. Real players and coaches keep their real
  photos; drawn faces (facesjs) only for generated people and people without a photo. Male-only players and staff.
- Never delete or reset save data. Any change to the saved model needs a default value and a migration so old
  saves load (docs/ARCHITECTURE.md → Saves). For memory or speed problems: "Do not simply delete historical data,
  increase the heap limit, or suppress the error as a workaround."
- Heavy work stays off the main thread: reading box-score pages, scanning the world.
- No secrets in the repository. Do not build APKs for the owner: Claude Code builds and signs them.
- Never claim a test passed unless you ran it; say "not run" otherwise. Nothing can be tested on a phone here.
- Do not build press conferences or promises (deferred by the owner).
- Use they/them for players and staff in texts.

Task A: build these five features, in this order:
1. NF1 Region standings page (More → World). For each region (top league) of each game, show its international
   results, strength, prestige and the combined standing the format reviews use (comp/Formats.kt standing). Show its
   current places at First Stand, MSI and Worlds, including the extra places for the First Stand and MSI winners'
   regions. Show which regions are close to gaining or losing a place at the next format review. Region and league
   names are links.
2. NF2 Opponent early-game scouting in Prepare for Match (ui/PrepareUi.kt), for MOBAs. Show the opponent's first blood,
   first tower and first objective rates, and their gold and creep-score difference at the two marks lane by lane.
   Show which lanes they win, beside your own team's numbers. Use the early-game statistics already recorded
   (sim/Early.kt, GameRecord.early, the running totals).
3. NF3 Player milestones. Track career kills, games, wins, titles and seasons (a 1,000th kill, a 100th game, a first
   title, five seasons at one club). Each milestone gets a news item and a social post, and the player page gets a
   Milestones section. State how history from before the save is counted. Any new saved field needs a migration.
4. NF4 Form chart on the player page: this season's rating game by game, with wins and losses marked and the season
   average. Use this season's box scores (MatchRecord / GameRecord.lines[].rating, in the weekly box-score pages,
   which the BoxRetention settings decide). Load them off the main thread. When no box scores are kept, say so.
5. NF5 Transfer-window planner (docs/ROADMAP.md, your own idea). Compare keeping a starter, promoting an academy
   player and signing a shortlisted player, side by side by position. Reuse the chemistry, import limit, salary cap,
   contract end, release clause (mgmt/Clauses.kt) and cash forecast rules. Show which choices leave a position
   uncovered or run out of money before next season. Previewing a plan never bids, advances time or changes a lineup.

Task B: fix the open problems in docs/KNOWN_ISSUES.md, most important first. Measure each one before and after, and
write the numbers in the row.
1. Academy players better than every senior of their position build up between windows (low row; the owner's own
   complaint). Keep the frozen first season (the owner's preference).
2. Medium rows:
   - MLBB's mage APC meta: only about a third of gold laners switch to a mage.
   - A long career's memory grows every season (the owner's memory rule above).
   - League dynasties in fictional leagues.
   - Phone heat, lag and memory: ask the owner for a Settings → Performance log recording; do not guess.
3. Low rows:
   - LoL league games average 39 minutes on the full engine (pro about 32).
   - What is left of the farm gap (Wild Rift's losers clear waves in their half; the quick model's farm is less
     sharp).
   - Winners still die a little more often than in pro games.
   - Supports end mid-length games with few items.
   - The unfiltered GOAT rankings count an international play-in win as a trophy.
   - Season-close steps of up to 0.27 s on the main thread (keep the season's results identical).
   - Help and settings texts that link ordinary words (original edition).
   - FeaturesTest's wall-clock comparison (time only the matches phase, or CPU time; do not loosen the limit).
   - Robolectric dialogs with a text field that never go idle.
4. Leave the rows marked "by design": kit colours, GOAT filter limits, male-only news, quick vs full engine, signing key.

For every change, run the tests that cover it on both editions:
  testDebugUnitTest and testArenaDebugUnitTest with --tests 'dev.uem.em.ui.*' --tests dev.uem.em.FaceLooksTest
  and UEM_LINKS=1 (0 names that cannot be tapped).
For engine changes, also run the engine classes (RoleDeathsTest, KdaTest, BoxScoreTest, FightOutcomeTest,
FarmDiagTest, KillSpreadTest, MobaBalanceTest, ItemsTest, EarlyStatsTest).
Run the full suite before you hand back, if you can (about 80 minutes).
Keep docs/TASK_BOARD.md, docs/KNOWN_ISSUES.md, docs/CHANGELOG.md ("Not yet in a build"), docs/HANDOVER.md and a
session report (docs/SESSIONS/YYYY-MM-DD-codex.md) current.

When you finish or stop, push, then end with the build request of AGENTS.md §8:
FOR CLAUDE CODE: build request
Branch: codex/next-features   Commit: <hash>   Started from: <the claude/… commit>
Changed: <one line per change>
Tests run: <names and results; "not run" where not>
```

## Suggested next features

The owner's standing request (16 Dec 2026, `CLAUDE.md`): Claude Code ends every reply and every push with a short
list of features to build next, and keeps this list current. They are suggestions, not approved work: build them
only when the owner asks. On 17 Dec the owner gave the five suggestions of that day to Codex (NF1–NF5, above).
These come after them, most useful first:

1. **Patch impact report**: after each patch, a card on the home screen (the club desk in Arena) showing which of
   your players' best heroes or agents were buffed or nerfed and how the role metas moved, with the same for your
   next opponent.
2. **Fearless pool planner** in Prepare for Match: each player's hero pool depth for a Fearless series, the heroes
   already used, and a warning before the late games of a Bo5.
3. **Lane-partner statistics**: duos (bot lane, jungle and mid, and shooter pairs) with games together, win rate and
   KDA together, on the team page's Statistics tab.
4. **Championship skins**: world champions get a skin line named after their players. Fans buy it, which brings the
   club income and fans, and it shows on the player and team pages.
