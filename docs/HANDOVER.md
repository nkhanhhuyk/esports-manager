# Handover

The latest state for whichever agent works next. Rewrite this file at every handover (AGENTS.md §5); older
handovers live in `docs/SESSIONS/`.

## Header

| | |
| --- | --- |
| Outgoing agent | Claude Code (cloud session) |
| Incoming agent | not known yet (Codex or Gemini when the owner switches) |
| Written | 15 Dec 2026 |
| Branch | `claude/ultimate-esports-manager-et6ogw` (the working branch; `main` is behind it) |
| Latest code commit | the BE2 commit (GOAT filter; `git log -1 -- native-android/app/src/main/java/dev/uem/em/mgmt/LegacyFilter.kt`); APKs last built from `671a339`, so BD2, BD4 and BE2 are in no build yet |
| Working tree | clean after each commit; build outputs and `native-android/release/` are git-ignored |

This is a **checkpoint** handover, not a final one: Claude Code keeps working on the tasks below. If the owner says
"HANDOVER", the outgoing agent updates this file (and §3) before stopping.

## 1. Summary of the session

The owner's requests of 10–15 Dec 2026 (task IDs in `docs/TASK_BOARD.md`):

* **Done**: nationalities only from clubs actually in that country (BD3); drafts and tier lists follow the patch metas
  (BC5); upset rates measured (BC6, realistic, no change); interim APK pair sent (BD1); the collaboration docs (BE1).
* **Done in code, not measured or seen on a phone**: Transfers page (BC3), drawn pictures while painted ones load
  (BC2), rating calibration per position (BC4), academy penalties for national teams (BC7) and academy listings (BC8),
  engine knobs for winners' deaths and farm (BC1).
* **Done after `671a339`**: BD2, no blocking pages: the days national teams name their squads and the season's close
  run as main-thread steps like ordinary days (`Nations.dailySteps`, `Advance.rolloverSteps`, `GameVm.runSim`).
  Checked: the world after the first squad naming and after a season close is identical to the old code's
  (`UEM_STEPS_EQ=1 …StepsEquivalenceProbeTest`).
* **Done after `671a339`**: BD4, men only: men's names and portraits for generated people, no Game Changers circuit,
  older saves converted once (`mgmt/MaleOnly.kt`, `World.maleFix`); BF1, the owner's agent-skill library in
  `.agents/skills/` (`AGENTS.md` §9).
* **Done after `671a339`**: BE2, the GOAT / Hall of Fame filter (League, Nation, Competition) for players and
  coaches: `mgmt/LegacyFilter.kt` (scope and scores), `ui/Directory.kt` (Filter button, dropdowns), `ui/StaffUi.kt`
  (coaches), `ui/Detail.kt` (`SearchSelect`: long lists open with a search box).

## 2. Important files changed in this batch

| File | Change |
| --- | --- |
| `mgmt/Naturalise.kt` | `clubCountry`, `homeCountry`, `repair`, `recount`: seasons toward a nationality count by the club's own country |
| `model/Model.kt` | `Team.country` (new field, default "") |
| `gen/WorldGen.kt` | sets `team.country` for new worlds |
| `mgmt/Nations.kt` | `migrate(w, upTo)`: level 3 repairs old saves (inbox "Nationalities corrected"); academy penalty in national scores |
| `mgmt/Extras.kt` | residency by club country; heritage chance 0.004 → 0.001 a season |
| `mgmt/Staffing.kt`, `comp/LivingWorld.kt`, `ui/PlayerScreen.kt` | use `clubCountry` |
| `sim/Draft.kt` | `ROLE_META` 1.5, `ROLE_PREF` 1.3 (role metas in picks and lists), `META_PREF`, `META_PICK`, `DENY`, `META_BAN` |
| `titles/RoleMeta.kt` | class weights for bot metas; hybrids 0.12; `BOT_SWITCH` 0.5 |
| `mgmt/Meta.kt` | live tier list from the patch and pro play |
| `sim/Context.kt` | `StatBook` per-engine rating calibration with an anchor |
| `mgmt/Academies.kt` | `seniorBar`, `aiMoveUp` lists players too good for the academy |
| tests | `ClubCountryTest` (new), `MetaTest.botLaneMetaDrivesTheDraft`, `NationsTest`, probes `BotListProbeTest`, `BotMetaScanProbeTest`, `MetaFitProbeTest` (env-gated) |
| `mgmt/LegacyFilter.kt` (new) | BE2: the filter's choices (`leagues`, `nations`, `competitions`), scope (`Scope`: competitions, each club's league by season, real events), filtered players' and coaches' rankings |
| `mgmt/HistoryBook.kt`, `mgmt/Legacy.kt` | `Past.ev` (the event of a real title), `teamKeys` / `teamMatch` / `eventNamed`; Samsung White / Blue as Gen.G; `Legacy.HOF` |
| `ui/Directory.kt`, `ui/StaffUi.kt`, `ui/Detail.kt` | Filter bar on the GOAT / Hall of Fame tabs (players and coaches); `SearchSelect` |
| tests | `LegacyFilterTest`, `ui.LegacyFilterShotTest` (new) |

Paths are under `native-android/app/src/main/java/dev/uem/em/` (tests under `…/src/test/…`).

## 3. Unfinished work, in priority order

1. **BD2**: done (see §1). Possible follow-up, not needed for the owner's request: split the slowest season-close
   steps (`KNOWN_ISSUES.md`).
2. **BD4**: done (see §1). Telling women's names from men's relies on the name pools (`NameBank.origin`, word by
   word, so Vietnamese "Ngọc" as a middle name stays a man's); `MaleOnlyTest` draws 500 names in each of 14
   countries and allows at most 2 misreadings per country (names that are a man's in one pool and a woman's in another).
3. **BC1, BC4, BC7, BC8: measure and finish** (P2). `FightOutcomeTest`, `UEM_FARM=1 …FarmDiagTest`,
   `UEM_AWARDS_PROBE=1 UEM_AWARDS_DAYS=368 …RoleAwardsProbeTest`; national squads and academy rosters over a few
   seasons. Write the results in `UPGRADE_REPORT.md` (Forty-sixth follow-up) and `KNOWN_ISSUES.md`.
4. **BC9**: full suite, both APKs, docs.
5. **BE2**: done (see §1); spec kept below for reference. Limits in `KNOWN_ISSUES.md` (legends without a
   nationality, real titles only for events in the records, play-in "titles" in the unfiltered ranking).

### BE2 spec (owner's words summarised; approved; implemented)

* A **Filter** button on the players' GOAT rankings, the Hall of Fame and the coaches' GOAT / Hall of Fame
  (`ui/Directory.kt` History tabs, `ui/StaffUi.kt` coach rankings; scoring in `mgmt/Legacy.kt`, pre-save careers in
  `mgmt/HistoryBook.kt`).
* The filter has three dropdowns: **League**, **Nation**, **Competition**. Each starts with "None", then lists every
  league, nation and competition. "None" = that filter is not applied.
* League or competition chosen: rank by stats, trophies and GOAT / legacy score earned **only in that league /
  competition**. Nation chosen: only players of that nation, with their full careers (stats, trophies, score).
* Filters combine: e.g. best Vietnamese players in the LCK (Nation + League), best LCK players at Worlds (League +
  Competition: players' performances at Worlds while at LCK clubs is the natural reading; confirm with the owner if
  unsure).
* Needs: legacy points per honour already carry `compId` and `teamId` (`Legacy.Honour`); a filtered score recomputes
  from the honours that match. Pre-save careers (`HistoryBook.Legend`) need their honours' leagues / competitions.

## 4. Bugs and blockers

* Creating GitHub releases is refused in Claude Code sessions (HTTP 403). The owner adds releases by hand, or another
  agent with permission does (`docs/BUILD_AND_TEST.md` → Releases).
* The APK signing key exists only in Claude Code's environment: APKs built by another agent are signed with another
  key and cannot install over the owner's app; the owner must export saves first (`AGENTS.md` §8).
* AI Horde art scripts need the owner's key as a network secret of the environment (`scripts/art/README.md`); never
  in a file or the chat.
* Open issues: `docs/KNOWN_ISSUES.md`.

## 5. Tests

* Run on 15 Dec on the code of `671a339`: `ClubCountryTest` 2/2, `NationsTest` 3/3, `MetaTest` 4/4, `DraftAdaptTest`
  4/4, `DraftVarietyTest` 1/1, `PickVarietyTest` 1/1, `BatchFixesTest` 6/6, `ImportRulesTest` 6/6, `StaffTest` 7/7
  (earlier in the session, before the last draft change). All passed.
* 15 Dec, BE2: `LegacyFilterTest` 1/1, `ui.LegacyFilterShotTest` 1/1 (screenshots `app/build/screens/goat-filter*.png`),
  `HistoryTest` 1/1, `StaffTest` 7/7, `ui.LinkAuditTest` 1/1. BD4: `MaleOnlyTest` 3/3, `ui.ArtPoolTest` 4/4,
  `NamesTest`, `NationsTest` 3/3, `CircuitTest`, `CountryCircuitTest`, `MgmtTest`, `SeatsTest`.
* Not run on this code: the full suite (last full run 9 Dec: 235 tests, 21 skipped, no failures).
* Not done: anything on a phone.

## 6. Build and APK status

Both APKs built from `671a339` on 15 Dec (release 9,281,189 bytes, debug 24,715,172 bytes), signature checked
(certificate SHA-256 `8b4d41b1…abfb`, the usual key), sent in the chat. No GitHub release.

## 7. Decisions and risks

* Decisions of this batch are in `docs/DECISIONS.md` (club country for naturalisation; draft knob values).
* Risk: BD2 changes when the world is seen mid-update; test screens between steps.
* BD4 renames fictional people in old saves once (ids, handles and histories kept; real people never renamed).

## 8. How to resume

1. Read `AGENTS.md`, this file and `docs/TASK_BOARD.md`; `git fetch` and check the branch for newer commits.
2. Continue with the measurements (§3.3), then BC9 (full suite, both APKs).
3. Build both APKs at the end of each finished task group and deliver them (`AGENTS.md` §8).
