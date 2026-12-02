# Audit against the APK review (21 Nov 2026)

Baseline before changes: 8 JVM test suites, all passing (`./gradlew testDebugUnitTest`).
After: 13 suites (adds ReplayTest, IntegrityTest, MapTest, DataReportTest; soak test with `UEM_SOAK=1`).

| File / class | Was implemented | Found incomplete or failing | Change made |
| --- | --- | --- | --- |
| `sim/SeriesSim.kt` `SeriesSim.run` | Whole series for background matches | Used `autoVeto()`, a different map-veto algorithm from the live `VetoSession` → watching a shooter series could change its maps | Background series now take the same veto / draft path as live series; `autoVeto` removed; optional recording and resume |
| `sim/MobaEngine.kt` | Minute-tick MOBA engine, kills, fights, objectives, structures | Dead players could still take part in plays; assists not attributable to kills; no levels; events only for the watched game | Deaths with exact respawn times (no play while dead, buyback restores), assist bit masks, experience → levels, per-tick gold / CS / level snapshots; recording draws no random numbers |
| `sim/TacticalEngine.kt` | Round engine (buys, duels, trades, plants, defuses, OT) | Kill location and assister not recorded; no economy snapshots | Kill location (approach / site / post-plant), assister id, per-round credits and loadout |
| `sim/Replay.kt` (new) `Recorder`, `ReplayCodec` | — | No stored replays | Compact replay (`GameRecord.replay`), codec, snapshot lookup |
| `ui/LiveMap.kt` `MobaViewer` / `TacticalViewer` | 2D viewers | Levels, gold, health were viewer estimates; assists apportioned; respawn timer guessed | Viewers read only the replay (K/D/A, respawns, gold, CS, levels, credits); jump to kill / fight / objective / structure / highlight; timeline markers; minion waves (drawn); team filter; follow camera |
| `ui/LiveVm.kt` `LiveMatch` | Live series for your team | No spectating; nothing survived an app restart mid-series | Spectator mode (both coaches draft step by step); progress saved to `World.live` after every game; resume; `simRest` records replays |
| `game/Advance.kt` | Day loop, apply, rollover | `apply` could count a result twice; unfinished live series lost; no replay policy; population drained over ~20 seasons | Apply-once guard; resume from `World.live`; replay policy (important / mine / all / off); replay pruning after ~2 seasons; youth intake keeps each game's active pool near its start size |
| `persist/SaveStore.kt` | Atomic world save + `.bak`, weekly box pages | Pages written in place; no export / import | Atomic page writes; export (zip + manifest + SHA-256) and import into a new slot with checks and renaming |
| `gen/WorldGen.kt` | Real snapshot + fictional leagues | Facts from a different person with the same handle applied (Peyz, Ruler, Caps, Knight); no provenance; HoK fictional and WR 2021 not labelled | Name-matching guard; `Team.dataNote` and player provenance (verified / estimated / generated / historical) shown in the UI; docs/DATA_PROVENANCE.md |
| `ui/MapGeo.kt` `Maps.Shooter` | Untyped two-way edges | No one-way links, levels, teleporters | Typed directed links (walk, stairs, ladder, door, vent, breakable, drop, teleport) and levels from `assets/maps_topology.json` (Bind teleporters, Lotus drop / doors / wall, Nuke levels / vents); directed pathfinding; drawn in the viewer |
| `ui/Watch.kt` (new) | — | No way to watch other matches or replays | Match centre, replay screen, spectator home, resume card |

## Follow-up requests (same day)

| Request | Where | What was done | Test |
|---|---|---|---|
| Choose your job like the web version | `mgmt/Roles.kt`, PickOrg, Settings | Six jobs with the web permissions (tactics, transfers, contracts, staff, finance, facilities, expansion); staff run every area you do not control; owner / commissioner have no board; without tactics your matches are watched, not played | `CareerModesTest.jobsAndDelegation` |
| More delegations | `Roles.AREAS`, Settings → Delegation | Lineups, training plan, signings, offers for your players, renewals, staff hiring, scouting list, facility upgrades | same |
| Real or fictional world | `WorldGen.create(fictional)`, start screen | Fictional: no snapshot, no historical teams, generated everything, a second Challengers league | `fictionalWorldHasNoRealTeams` |
| Academies | `mgmt/Academies.kt`, `Team.parentId` | LCK CL and MDL ID / PH academy leagues, academies in Challengers leagues, user / AI founding, intake, promotion / demotion, AI promotes before signing, faster development | `academiesExistAndWork` |
| Simulate 2 / 5 / 10 seasons | `GameVm.advanceYears`, Continue menu | Staff autopilot while it runs, save after each season, stoppable | `multiSeasonAutopilotKeepsTheClubRunning` |
| Generated pictures, tier lists, stat sheets, patch releases, flags, Fearless variants, pick / side display, role-need rosters, faster tables | `ui/GenArt.kt`, `ui/TierScreen.kt`, `ui/Sheets.kt`, `mgmt/Meta.kt`, `comp/Fearless.kt`, `mgmt/Market.kt`, `ui/Detail.kt` | See README | screenshot test, `ReplayTest`, `SeasonTest` |

## Not done / limits

* Movement between recorded events is drawn by the viewer (lanes, routes, rotations); the engines
  are event engines, not positional simulations. Wards / fog, cooldowns and per-ability casts are
  not simulated.
* Honor of Kings current rosters and current Wild Rift rosters: no source could be used (see
  docs/DATA_PROVENANCE.md).
* Nothing here was run on a phone or emulator (no hardware acceleration in this environment):
  background / force-stop behaviour is covered by the saved `World.live` state and JVM tests, not
  by device runs.
* Release build (December 2026): `./gradlew assembleRelease` makes the APK to play (not debuggable, libraries shrunk
  by R8). Without a key of your own (`UEM_STORE_FILE`, `UEM_STORE_PASSWORD`, `UEM_KEY_ALIAS`, `UEM_KEY_PASSWORD`) it is
  signed with the debug key, so it installs over the debug build and keeps the saves. A build signed with your own key
  cannot be installed over one signed with the debug key (export the save first).
