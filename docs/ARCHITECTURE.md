# Architecture (native Android app)

Source root: `native-android/app/src/main/java/dev/uem/em/`. Kotlin, Jetpack Compose, no server; everything runs
on the phone.

## Packages

| Package | What is in it |
| --- | --- |
| `core` | seeded RNG (sfc32 / cyrb128, deterministic), calendar (`Dates`: days since an epoch), helpers |
| `model` | the saved world: `World`, `Player`, `Team`, `Org`, `League`, `Competition`, `Fixture`, `Staff`, contracts, careers, news, inbox…; the 86 attributes (`Attributes.kt`); packed / compact storage of old statistics (`Packed.kt`, `Compact.kt`, `Archive.kt`) |
| `titles` | the seven games' rules: roles and positions, characters (classes, styles, kits), items, runes, spells, neutral objectives, maps, draft modes (`Catalogue`, `Titles`), patch role metas (`RoleMeta`) |
| `data` | data loading (`GameData`: countries, regions, scenes), name banks by country (`NameBank`), spreadsheet import / export (`Xlsx`) |
| `gen` | world generation from the real-data snapshot (`WorldGen`), player generation (`PlayerGen`), historical teams |
| `comp` | competitions: calendar and formats (`Competitions`, `Formats`, `Leagues`), qualification (`Ecosystem`, `Race`), custom events, prizes, Fearless rules, the regional evolution of formats (`LivingWorld`), integrity checks |
| `sim` | match simulation: ratings, team contexts, drafts (`Draft`), the positional MOBA engine (`MobaEngine`, `MobaMap`, `Abilities`), the shooter engines (`TacticalEngine`, `ShooterRound`, `ShooterEconomy`), the quick model (`QuickSim`, `QuickTables`), series (`SeriesSim`), substitutions, replays, broadcast data, rating calibration (`Context.kt` → `StatBook`) |
| `game` | the day loop (`Advance`), box-score pages on disk (`BoxStore`), retention, speed caches (`Caches`) |
| `mgmt` | everything between matches: contracts, market, deals, academies, development, staff, economy, sponsors, fans, nations and naturalisation, ambitions, awards and careers, history and legacy (GOAT / Hall of Fame), patches and meta, solo queue, scrims, social media, rankings… |
| `persist` | saves (`SaveStore`, `ChunkedSave`, string interning) |
| `ui` | Compose screens (`App.kt` navigation, one file per area), the view model (`GameVm`), picture handling (`Pics`, `PictureStore`, `ArtPool`, generated art) |
| root | `MainActivity`, `SimService` (foreground service while simulating), `Thermal`, `PerfLog` (on-phone performance log) |

## The day loop and threads (`game/Advance.kt`, `ui/GameVm.kt`)

* A day is run by `Advance.DayRun`: **start steps** (the date moves on; academy call-ups; circuits; ecosystem;
  national squads; events starting; patches), then **batches** of series (`nextBatch` → `sims` → `applyBatch`, until
  no series is left today), then **finish steps** (daily upkeep; monthly and weekly management; the market; the
  season's end, `rollover`).
* Series are simulated in parallel on a thread pool from a world they only read; results are applied on the
  calling thread in fixture order, so results do not depend on threads (determinism tests exist).
* In the app (`GameVm.runSim`), every step that changes the world runs **on the main thread**, with a `yield()`
  between steps so taps and frames are handled; read-only work (series, scrim games, `Step.compute`) runs on
  background threads. Screens read the world directly (one mutable object graph), so **no background thread may
  change the world**.
* Until this batch, the two long kinds of day (a season's end, and national squads being named,
  `Advance.heavyDay`) ran off the main thread behind a blocking "working" screen. Task BD2 moves them to the same
  stepwise model (see `docs/HANDOVER.md`).
* `Advance.day(w)` runs a whole day in a row (tests, probes).
* Pacing: the phone's thermal state sets rests between days (`Advance.heat`, `restAfter`), never the results.

### Shared reports

`ui/RegionUi.report` invalidates results when the world, version, key or simulation state changes. `GameVm.readReport` reads under the simulation's save mutex on a worker. Region standings, early scouting, milestones, form and transfer forecasts use this path. Form and lane samples are derived from retained weekly pages. Neither writes additional game records.

Player and team transfers use the report worker. Packed TransferLog scans inspect IDs before decoding full rows. Title filters use the division at the time of the move. Archived match and replay pages read on Dispatchers.IO in ui/MatchPage. The four-entry page cache checks the folder and rejects delayed insertions after invalidation. The open series supplies earlier games to the draft and broadcast.

A failed simulation day sets a transient reload guard in GameVm. Save, Save As, export and continued simulation stay blocked until a clean career opens. A write failure after a complete day instead leaves the world available to retry the save. Loading waits for the save mutex before clearing cached records.

## Saves (`persist/`)

NF3 appends `News.milestonePlayer` to the protobuf message. Missing values decode as −1 in ordinary saves and compressed archives, so older stories remain ordinary news. The player cache `milestoneTotals` is transient. The first recorded game after a load rebuilds it from season lines including that game. Prior achievements count toward totals without replaying old announcements.

* Binary (protobuf-style) + gzip, written in chunks by a streaming writer to a temporary file and renamed into
  place. The last three generations are retained. Loading tries the primary, a temporary file and the backups. If .tmp already exists, a retry writes to .writing first. Save As and import prepare metadata and pages before publishing the world.
* **Version 3 (30 Dec 2026): tables.** A block of players or competitions is the records as before (protobuf) followed by the tables of `model/Tables.kt`: attributes,
  hero, role, map and weapon skills, the lines of finished seasons, solo queue history, and the player statistics of finished competitions. The serializers of these
  fields write nothing while `Beside.tables { }` is on, so the records keep their field numbers. Each name and each order of names stands once in a block. What is
  still open (the running season's lines, a running competition's statistics) stays in the records. `ChunkedSave.write(tables = false)` writes version 2 for tests;
  version 1 and 2 files are read as before. Whoever adds a field of one of these kinds to `Player` or `Competition` has to add it to `Tables` too, or give it a
  serializer of its own; TablesTest compares a career read from both versions byte for byte.
* Box scores live in page files next to the save (`BoxStore`), loaded when a match report opens; retention
  settings decide how long they are kept.
* Saved once per season while simulating several seasons, at the end of each run, on request, and when the app
  goes to the background.
* **Model changes need a migration**: new fields get defaults that keep old saves meaningful; one-off repairs run
  from `Economy.ensureSetup` → e.g. `Nations.migrate` (levels in `World.natFix`). Tests: `MigrationTest`,
  `OldSaveFixtureTest`, `SaveFormatTest`, `SaveRecoveryTest`, `RoundTripProbeTest`.
* Export / import of a whole career as one zip (Settings → Saves → "Back up this career"; title screen → import).

## Memory

### File-backed history while a career is open

`model/History.kt` works below the serializers. On the load/save worker, HistoryBatch groups immutable rows in batches of about 1 MiB, writes a private scratch file and maps it read-only. It unlinks the newly opened file before writing. Each slice keeps its own mapping alive, independent of the slot name, until the last reference disappears. The OS can reclaim clean pages. This trades heap space for file-backed memory, temporary storage and possible page faults. A batch requires at least 128 MiB free after writing. When the storage check, file creation or mapping fails, the batch keeps the original arrays. Real save failures still reach the existing recovery path.

- ChunkedSave archives completed competition and stage tables while loading chunks. SaveStore handles smaller collections and the old gzip format after normal migration. New data moves on subsequent saves. The key and offset tables and original packed row bytes travel together. Scans use absolute reads.
- Retired players' attributes and skills (`Skills`, `StrDoubleMap`) lie in the mapped file as well; a change to one of them brings its numbers back. `CareerLog` and
  `ContractLog` (`model/RowList.kt`) keep a player's career and contracts as rows of numbers, with every word once for the whole career. Every read of such a list gives
  a new object: compare rows by value, and write a changed row back with `set`.
- SeasonLines extends packed data when the season changes. SoloHistory restores a private array on edit. TransferLog keeps its appendable last run in memory. Live competition maps stay mutable.
- Fixture keeps its identity, game, competition, calendar day and report page. Completed fixtures older than a week share pages of numbers. Change a result to restore just its row. FixtureRow preserves the original protobuf names, order and defaults. No new persisted fields.
- The ordinary world save contains every row. Weekly box scores stay under the existing retention rules. Caches.trim can now evict decoded copies of match pages, archive news, ladders and national squads without touching unsaved records.

The heap probe measures managed heap after collection. Check mapped bytes and file space separately. Never treat a reduced heap as a measurement of phone RAM or assume a fixed cost per season.

At save load and season close, StrDoubleMap shares identical, full, ordered key and hash arrays for role, title, map and weapon proficiency. A packing batch has a temporary index of up to 256 sequences. Values are always private. Structural edits copy the keys first or grow new arrays. A hash collision still requires equal keys in order. The save loader also interns team scrim and draft keys. Neither optimisation changes the encoded model.

Old statistics are packed (`model/Packed.kt`, `Compact.kt`), finished events' player stats compressed, caches
bounded and dropped when memory runs low (`Caches.relieve` between simulated days, `Caches.room` before a page's
report is read; `GameVm.readReport` lets go of what earlier pages read at the same moment). A crash that ran out of memory writes what was in it
into its report (`Caches.census`). The owner's rule: no deleting history and no bigger
heap as a fix. Measured with `HeapSoakTest` (`UEM_TEST_HEAP=448m`).

## Data and assets

* Real data: `src/data/real/` at the repository root (teams, players, coaches, careers, competitions, characters,
  maps), served as the app's assets (`app/build.gradle.kts` → `sourceSets["main"].assets`). Provenance and limits:
  `native-android/docs/DATA_PROVENANCE.md`, `DATA_SOURCES.md`.
* `app/src/main/assets/gamedata.json`: countries, regions and name pools (exported from the web sources by
  `scripts/native-export.ts`).
* Pictures: real photos and logos downloaded on demand and stored for good (`PictureStore`); bundled painted
  pictures for fictional content (557, `ArtPool`, made with `scripts/art/`); generated art as fallback while
  pictures load or when none exist (`GenArt*`, `GenPortrait`, `GenLogos`).

## UI

Compose, one `World` graph read directly; `GameVm.version` / `touch()` triggers redraws (about once a second while
simulating). Navigation by `Screen` objects; Back keeps scroll position and tabs. Wide / two-pane layouts for
tablets and foldables; light and dark themes. Every name of a player, team, organisation, competition or staff
member is a link (`LinkAuditTest`).

### Original and Arena

The app module builds two editions from one set of Kotlin sources. `BuildConfig.ARENA` selects the
presentation at compile time. The original uses `dev.uem.em` and Arena uses `dev.uem.em.arena`. Their
Android storage, preferences, caches and notifications are independent. They share the same save format,
simulation and data assets. Use the existing export and import flow to copy a career between them.
See [Build and test](BUILD_AND_TEST.md#ui3--compare-two-installs) for the APK tasks.

`ui/App.kt` supplies the same navigation stack to both. Arena routes use the following layouts.

- `StudioShell.kt` puts navigation below the content on the cover. At 690 dp and above it uses a top row or,
  below 500 dp tall, a scrollable side rail. The schedule ribbon and simulation controls stay outside the page.
- `Arena.kt` supplies the palettes, custom stadium drawing, metrics, panels, tabs and `StudioSpread`.
  The latter renders summary and detail slots in one list below 680 dp of available content width.
  Larger windows get two independent scroll positions and wrapping filter groups in the left pane.
- `ClubDesk.kt` renders the launcher, home, directory, portraits and skill chart. `StudioWorkspace.kt`
  provides `Workspace` for filter and result pages, `Workbench` for editors with previews at 660 dp,
  `PositionBoard` and `ScoutBench`. The latter opens the existing player comparison page.
- `StudioGrid.kt` keeps the first column visible when it takes less than 56% of the available width
  and there are other columns. All rows share scrolling, measurements and the existing sort handlers.
- `StudioLive.kt` arranges the score, map and controls according to available height and width.
  The live session owns navigation. Entity links open a read-only dialog there. Dismissing it leaves
  the session in place. Both generations of replays use the existing simulation records.

Keep content, permissions and game actions shared across editions. Extend both slots in a page when needed.
Use ID-based links for known entities. Check both editions with `UEM_LINKS=1` and the screen tests.

## 18 Dec · Championship collections

Competition.skinLine is an appended nullable protobuf field. Older saves migrate to null on decode. The launch runs only at the end of the official world championship. It never runs at load time or from a screen. A non-null line prevents repeat payment. Store only player IDs, release handles, targets and the sales outcome. No match history or pages are duplicated.

## Career centre and club decisions

Career Centre queries run under GameVm.readReport. Fixture.winnerOdds is the winner's pre-series Elo probability in thousandths, captured before applying the rating delta. Absent fields decode to zero (unknown). Historical records without a probability stay unchanged.

Player.saleRights, Player.loanPrice and Offer.packageId decode to null, 0 and 0 for older agreements. No rights are generated on migration. Rights belong to the selling team and apply on a subsequent paid transfer through Market, or on the first trophy for a conditional fee.

On older saves Team.campHost and campUntil default to -1. Org.ownerOrg defaults to -1 with sharedOwnership and backed false. SponsorOffer.rivalOrg and rivalPrice default to -1 and 0. No old account is charged at migration. Group deals retain the individual clubs and team identities.

World.tenures defaults to an empty list for older saves. Track a manager from appointment or the next simulated day on an older career. A change of club or dismissal closes the preceding spell. Older tenures are not inferred. Game analysis reads retained pages off-thread. An appended MLBB camp event preserves previous replay codes.

CareerEntry.intakePotential decodes to zero for past admissions. New academy entries capture potential on signing. The separate year-end snapshot remains available.

## Position changes and veteran decisions

Player.path is appended and nullable. An absent value on older saves decodes to null. Allocate only for training or a career decision. Preserve prior retirements, history and contract records. The new path stores role changes separately to keep the employment timeline intact. Only explicit one-season breaks recorded by this version can return automatically.

Team.captain and Team.caller append two optional IDs. Old saves default to −1 (automatic). The saved preference never edits a lineup. Match contexts resolve the caller from the actual lineup, including substitutions. Pick calculations are read-only and draw no random numbers.

### League forecasts

News.forecastComp is appended to the serialized News record. The default -1 migrates both older live articles and packed NewsArchive articles without a forecast. Prediction and review articles record opening Elo order in the existing teamIds list. A league edition already underway in an older save has no preview, so its result never generates a retrospective prediction. No new pages or cached copies are needed.

### NF61 national audiences

World.gamePop retains the existing global keys. Optional title:country entries are relative local multipliers. Absent entries migrate to 1.0 on read and the next rollover populates them. No changes to player history or protobuf field order.

### NF62–64 owners and divisions

Org appends distress, closedSeason, slotTarget and slotBid, defaulting to 0, 0, -1 and 0.0 when reading older organisations. A division transfer keeps team IDs, national eligibility country, academy relationships, staff, playing contracts and competition places. Existing records still point to the original team ID. Organisation views based on current divisions reflect the new parent. The former organisation stays in the save and transaction news records the change.

NF65 appends Competition.attendance with a zero default for older records. The arrival effect only occurs for newly opened events. Historical attendance is left unknown.

NF68 appends Staff.mentorId and Staff.coachingSchool. Older saves default to -1 for each. Teaching starts at the next season review.

NF69 appends nullable PlayerPath.gameChange, absent on earlier saves. The one move retains prior roles, character, map and weapon proficiency and post-season ladder rating. Season lines retain title IDs.

Team.playbooks and PrepPlan.starters default to empty lists. PrepPlan.board defaults to null. Pre-existing saves use the regular lineup and unmodified automatic draft.

NF53 appends Team.practice with an empty default. Bookings hold immutable lineup and strategy snapshots so updating a saved slot cannot change the booked session.

Team.surprisePick and surpriseStyle default to empty. Team.matchups defaults to an empty list. This coaching memory tracks eight recent opponents for 180 days independently of match history.

Team.rotation defaults to empty and PrepPlan.change defaults to null on earlier saves. The existing substitution record tracks which rule ran. No history conversion required.

Team.affiliate and partnerUntil default to -1 and 0 on earlier saves. An expired agreement has no effects.

World.trials defaults to an empty list. Each trial saves podium IDs and scores as packed integers. The trial field and scores are computed on the simulation worker.

PlayerPath.breakout defaults to null. Only rising unsigned players allocate a following, sponsorship record and latest list of competing clubs.

World.missions defaults to empty. Completed findings remain accessible with the original scope, cost and deadline.

PlayerPath.duels defaults to empty. Individual challenges are stored independently of weekly ladder aggregates. No head-to-head claims are derived from rank.

World.youthCups defaults to empty. Packed squad IDs, series wins and game score matrices do not create senior fixtures, caps or trophies.

World.pipelines defaults to an empty map. Each country and title starts at zero.

Team.academyPlan defaults to null. No earlier budgets are charged. A division keeps its academy funds after ownership changes.

Org.budgets and valuations default to empty. Valuations store division IDs and amounts in packed arrays at season close. Earlier years have no invented estimates.

Sponsor.exclusive defaults to false. Existing contracts retain their original rights.

Player.followers defaults to zero. CreatorDeal.playerId defaults to -1, preserving unrelated creator names. A retiree planning a competitive return cannot sign.

Org.identitySeason and reactionDay default to zero, reaction to empty text and reactionPlayer to -1. Existing strategies continue until changed.

Org.honours defaults to empty. Each honour stores the player ID, original handle and year. Other reports read existing history, using participants if the championship lineup is unavailable.

NF89 appends World.managerStanding with an empty default. Old careers start building reputation prospectively. NF90 derives the hall from recorded tenure dates and current division ownership.

NF91 appends calls to PrepPlan and Playbook. Empty maps on load restore the default coach decisions.

NF95 appends packed GameRecord.duels and Player.riverDuels. Both default empty for old saves. Quick matches do not generate Retribution contests.

NF111 adds packed GameRecord.grenade and Player.utilityTotals defaulting empty. Tracking starts with new full-engine CS2 games.

NF113 preserves the ordinary transfer list on the wire. TransferLogSerializer migrates decoded rows into in-memory runs. ChunkedSave reads previous ArrayList chunks and slices the new collection without retaining all decoded transfers at once.

NF115–116 keep stop conditions and elapsed time local to the run. NF117 rotates three previous save files after the replacement is durable. SaveStore.recoverCopy reads a chosen generation, then uses saveAs to give it a separate slot and page folder. Pages still follow retention. The backup set does not contain three independent archives of weekly pages.

NF118 appends World.dashboard. An empty list restores default widgets and no pins. NF119 comparison selections are transient. NF120 appends World.directoryWatches with an empty default. Each active search saves a compact membership bitmap and the latest group of new player IDs. DirectoryWatch.changes reads the world off the UI thread weekly and apply records inbox updates. Existing saves acquire the new defaults on decode.
