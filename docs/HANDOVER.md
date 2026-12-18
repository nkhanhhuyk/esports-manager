# Handover

OpenAI Codex → Claude Code · 18 Dec 2026 06:58 UTC

Repository https://github.com/nkhanhhuyk/esports-manager · branch `codex/next-features`.
Base `claude/ultimate-esports-manager-et6ogw` at 6316f76. Latest code 57115f2 pushed, tree clean before this documentation update. Unmerged. Use the remote branch tip for the latest documentation.

## 1. Changes in both editions

- **Region standings** under More → World. Compare the last two seasons of international results, strength, prestige, event places and earned Worlds bonuses. The review shows possible moves, without guaranteeing a change.
- **Prepare for Match** compares MOBA firsts and lane gold, CS and leads at both marks. Running team totals survive box-score retention. Lane observations require retained games.
- **Milestones** on player pages, news and Chirp. Count games, wins, kills, titles and seasons including five at one club. Only appearances recorded in the save count. Earlier biographical honours stay separate.
- **Form** on player pages. Tap a retained result to inspect the game. The season average covers all appearances even when some box scores have expired.
- **Transfer planner** in Market. Compare keeping, promoting and signing by position with contract, chemistry, import, cap, coverage and cash warnings. Each column models one change. The displaced starter stays on payroll. No bids or roster writes.
- **Management and balance**. Weekly academy reviews after the frozen first season, regional scouting in fictional leagues, MLBB mage drafts, more support income, quick farm based on gold, Wild Rift tower pressure and League siege and form tuning. League game length remains above target. Excluded play-ins from GOAT trophies.
- **Performance and usability**. Reused empty storage and trimmed unused capacity, split season close including player history packing into ordered batches and indexed prestige history. Added the slowest timed main-thread phase to performance logs. Static Settings help avoids player links. Searchable selectors work in screen tests without the old bypass.

The new reports are in comp/RegionReport, mgmt/LaneScout, Milestones, SeasonForm and WindowPlan with shared UI in ui/RegionUi, EarlyUi, MilestoneUi, SeasonFormUi and PlannerUi. GameVm.readReport coordinates background reads with simulation. News.milestonePlayer is appended with a default of −1 for old live and archived news. The transient counters rebuild from season lines. No history was deleted. No heap increase.

## 2. Checks and release

See [18 Dec session](SESSIONS/2026-12-18-codex.md) and [known issues](KNOWN_ISSUES.md). Original and Arena passed 64 tests each early on. Later Original passed 13 focused and 14 engine checks. Arena 49faad7 passed 120/121. The timing test failed, was corrected and passed in Original. Both editions passed 82/82 focused checks at b1c0159. Both link audits clean. Season-line packing now yields between 800-player batches. The wider suite remains incomplete after interruptions. The full suite on ce534de was interrupted. No release, APK, emulator or device testing by Codex. Only Claude Code has the installed signing key.

### Latest code 57115f2

- Original passed 4/4 targeted CompactTest checks including the new partial-range byte and live-stat test.

- Original DayPhaseProbeTest passed over 400 days. Season close had 274 steps, 2407 ms on the main thread, longest 179 ms (season end: awards). Whole probe processor time 776.0 s over 400.2 s. Machine speed varied between probes.

- Original passed 58/58 in ui.* and FaceLooksTest with UEM_LINKS=1. Zero untappable names and zero squeezed labels.

- Arena passed 4/4 targeted CompactTest checks including the new partial-range byte and live-stat test.

- Arena passed 58/58 in ui.* and FaceLooksTest with UEM_LINKS=1. Zero untappable names and zero squeezed labels.

## 3. Priorities

1. Verify the remote branch tip and run the outstanding checks before merging. Prioritise any owner feedback about UI4. Preserve SR1, NS1, NP1, SI1 and RD1.
2. CX4 remains open. Repeat the 800-day academy and six-season dynasty probes across more seeds. Keep the first season frozen. Profile retained memory across several season boundaries. The 720-day repeat still grew to 213 MB. Preserve history.
3. Ask for an updated Arena performance log after the next signed build. Compare against the Find N5 baseline in KNOWN_ISSUES. Four frozen frames and the 464/512 MB heap peak warrant investigation. The first log does not establish their cause.
4. Compare both League duration samples and winner deaths. Check full-engine WR farm, support inventories, remaining static help and other editable dialogs. No changes to by-design rows, press conferences or promises.

## 4. Resume

Fetch origin, inspect working status, open PRs and both tips, then read AGENTS.md, TASK_BOARD, KNOWN_ISSUES, BUILD_AND_TEST and the session report. From native-android use JDK 21 and ANDROID_HOME, one Gradle task at a time. Run both unit-test variants with UEM_LINKS=1 and filters for dev.uem.em.ui.* and dev.uem.em.FaceLooksTest. Complete the full Original suite. Check integration conflicts and merge normally into Claude's branch. Claude Code builds and signs both editions per AGENTS.md §8.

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
