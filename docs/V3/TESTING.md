# Testing V3 independently

## Costume and weapon review · 2 January 2027

Study 3 uses the same production app as study 2. The [35 targeted passes](QUALITY_KIT/evidence/review3/gradle.json) below were carried forward for that unchanged code. Rechecked the hashes of all ten exported recordings. No additional Android test run, signing or APK build in this pass.

The [lab](../../v3/quality/README.md) ran in offline Chromium with Three.js r160 and SwiftShader. [Results](QUALITY_KIT/evidence/review3/README.md) include both aim poses, reload and cast rewind, both sides' visibility, resource checks and all 36 comparisons at four screen sizes. The guided viewer loaded both games at those sizes, switched camera and passed four portrait drag checks. The source ZIP was unpacked and the two lab pages rebuilt using the matching installed Three.js package. Both matched the original HTML byte for byte. Android WebView, physical-device stability, long-session memory and thermal behaviour remain untested for this lab.

## Painted surfaces and four rig revisions · 1 January 2027

Offline JDK 21, SDK 36, Kotlin compiler in process. Ran the following from a scratch copy of the standalone V3 project with unchanged app sources. The initial test job was interrupted. The complete repeat took 7m30s and passed **35 tests in 13 classes**, zero errors, failures or skips. All ten chapter exports were byte-identical to the lab inputs. See [test counts and fixture hashes](QUALITY_KIT/evidence/review2/gradle.json). The 71-test full suite below belongs to the earlier review.

```bash
tests=()
for c in StudioTest StudioHostTest StudioComparisonTest MotionTest ModelActionTest VisorTest RiverAndAimTest SightTest ContactTest EntryTest SpatialTest WaveCombatTest LaningTest
do
  tests+=(--tests "dev.uem.v3.$c")
done
../native-android/gradlew --offline --max-workers=1 -Pkotlin.compiler.execution.strategy=in-process :app:testDebugUnitTest "${tests[@]}"
```

[Lab commands](../../v3/quality/README.md) are separate. The browser audit passed the six team-vision checks, pose rewind, active LOD, socket finiteness, texture count, disposal, fallback and read-only replay checks. [Four model inspections](QUALITY_KIT/evidence/review2/rigs.json) also validated skin indices and weight sums and nonstatic rotations for all ten clips, including both legs on walk, run and strafe. Variation in joint transforms does not establish convincing footwork.

## Diagonal studio and four-character pilot · 1 January 2027

- **Unfiltered rerun passed all 71 tests across 29 classes** in 24m 24s. Zero failures, errors or skips. Ran the same V3 command without test filters, after the captures and targeted run. This resolves the interrupted earlier attempt. [Test case inventory from both sets of XML reports](QUALITY_KIT/evidence/regression.json). The 45 targeted tests overlap with the full run. All ten chapters regenerated again and matched [the recorded hashes](QUALITY_KIT/evidence/results.json).

- V3 app changes at 93e9a162. Isolated assets at 7d8ef021 and report tooling at 271b4e9c. [Review evidence](QUALITY_KIT/HANDOFF.md) and [host measurements](PERFORMANCE_BENCHMARKS.md#four-character-review--1-january-2027). No Original or Arena changes.
- V3 Gradle on JDK 21 and SDK 36, one worker, offline, Kotlin compiler in process. Ran `:app:testDebugUnitTest` with `--tests dev.uem.v3.<filter>` for StudioTest, StudioHostTest, StudioComparisonTest, MotionTest, ModelActionTest, VisorTest, RiverAndAimTest, SightTest, ContactTest, EntryTest, SpatialTest, BattleTest, WaveCombatTest, LaningTest, InterfaceTest, VaultTest and FoundationTest.recordingsAreReproducibleAndOrdersAffectPlay. **45 passed**, 0 failed, 0 errors, 0 skipped in 23m 2s including compilation while making software captures. App sources were identical in the staging tree. Confirmed all ten StudioTest JSON files were newly written and byte-identical to the viewer sources. InterfaceTest exercised the four foldable layouts. Robolectric uses the Android fallback, so the skinned lab requires separate browser tests.
- Before the lab, studio-check.py passed 14,560 layouts, 124,120 label checks, the cached depth check, 2,544 model transforms, 18,420 motion samples, 49,952 lens samples and 137 smoke checks. studio-moments.py passed the 15 cues including both cover shots and five header sizes. Used longer host timeouts and disabled accelerated 2D canvas. After the lab, capture.py and check-gallery.py passed. See [lab instructions](../../v3/quality/README.md). No phone or sustained GPU/thermal test.

## Motion and vision · 31 December 2026

* From the standalone V3 directory ran `:app:testDebugUnitTest` with a separate `--tests dev.uem.v3.<class>` filter for StudioTest, StudioHostTest, MotionTest, RiverAndAimTest, ModelActionTest, VisorTest, SightTest, EntryTest and ContactTest. JDK 21, SDK 36, offline, one worker. Both passes completed with 26 tests and zero failures, errors or skips. Final run took 4m 40s. Staged app/src and all ten exported chapters matched the review inputs byte for byte. No full suite, APK build, emulator, device tests or hardware performance measurements.
* Used Playwright with offline Chromium and software WebGL. `studio-check.py` passed controls and fit at 400×920, 920×400, 860×946 and 946×860. It covered 7,280 layouts, 62,060 label checks, 2,544 model configurations, 18,420 movement samples, 530 cross-tick turns, 5,523 stationary samples and 22 action types. Tests also check that the wind changes a plant transform, preserves its location and returns to the same transform on a seek. Used extended timeouts on the host.
* `studio-sight.js` exercised 49,952 camera samples, 800 direct shot alignments and 137 smoke checks. Of 44 recorded lethal gun contacts in five rounds, 15 victims were absent from the previous team mask. Of these, ten now have a visible approach sample before the shot in both first and third person. Five stay obscured until a cloud changes. The 20 subdivisions per tick test geometry and projection, not actual phone display frames. The review images in PREVIEW.md are renderer captures.
* The controls and bounds run preceded the Cinders annotation. On the final HTML, `studio-moments.py` passed five header sizes and thirteen cues including both Corner peek views and the Cinders change at tick 55. The software browser used the same extended timeout and disabled accelerated 2D canvas. The six-second review clip combines 144 frames at 24 fps from deterministic slow seeks in the actual player and fight lenses.

## River cover and Breachwire 36 · 30 December 2026

* Tested app code at c8c3378e on JDK 21 and SDK 36 with one offline Gradle worker. Ran V3 `:app:testDebugUnitTest` with a `--tests dev.uem.v3.<class>` filter per class below. **59 passed, 0 failed, 0 errors, 0 skipped** in 7m 16s. Covered all V3 test classes except FoundationTest, InterfaceTest and VaultTest. The earlier unfiltered Gradle attempt on v34 was stopped during the ten-season test when a separate 34-test JVM run found the Cinnabar failure. The full suite was not completed.
* BattleTest, CatalogueTest, ContactTest, ContentSurveyTest, CoverTest, CurrentTest, DuelTest, EntryTest, FootprintTest, GunProfileTest, LaningTest, LaunchTest, ModelActionTest, MotionTest, ReachTest, RiverAndAimTest, RotationTest, SightTest, SpatialTest, StudioComparisonTest, StudioHostTest, StudioTest, TideKitTest, VisorTest, WaveCombatTest and WildsTest.
* SpatialTest kept its limits. Crosscheck had 4,051 attacking wins in 7,145 rounds, outsideSample 4,116 in 7,218. Cinnabar passed in both. The integer percentage used by the existing test floors the value. Kiln's 532/877 (60.66%) on outsideSample remains worth monitoring. GunProfileTest also checked that 32 and 34 retain the old timers. [Current measurements and reference](MATCH_BENCHMARKS.md).
* The Gradle staging copy of app/src and all nine Gradle replay JSON files matched the code and review inputs byte for byte. Regenerate with `python3 v3/tools/studio-review.py review.html` after StudioTest writes app/build/studio. Run `studio-check.py review.html` and `studio-moments.py review.html` under Python with Chromium and Playwright.
* Offline software WebGL on the final app assets passed controls and bounds at 400×920, 920×400, 860×946 and 946×860, 6,630 layouts, 56,850 label checks, 49,952 player lens samples, 800 hit projections, 2,544 model configurations and 16,878 motion positions. Used longer browser timeouts. The two later review shortcuts passed separately on the final HTML along with seven other cues, five header widths and team filtering. Reran the brush section with added checks for geometry at all eight approach centres on Low and Medium and all three camera stops. Inspected screenshots including 400-pixel Low and first- and third-person impacts.
* The browser measurements do not establish Android GPU frame pacing, temperature or battery use. No physical phone, APK or changes to Original or Arena.

## Riverlands and shooter placement · 30 December 2026

* Android Gradle, JDK 21, SDK 36, offline with one worker, :app:testDebugUnitTest. The first 22-class pass ran 50 tests, with 49 passed and 1 failure. VisorTest expected a half plant on tick 63. The newer simulation had planted already. Changed the test to locate plant and disarm from the recorded events, retaining the intermediate fractions, exact pixel colours, hidden view, interrupted defuse and completion checks. Reran all five VisorTest and both StudioHostTest tests on the final assets. All seven passed. All 50 distinct tests therefore passed across the two runs. The staged studio assets matched the repository and all eight Gradle recording files matched the offline viewer inputs byte for byte.
* Classes covered were BattleTest, ContactTest, CoverTest, CurrentTest, DuelTest, EntryTest, FootprintTest, LaningTest, ModelActionTest, MotionTest, ReachTest, RiverAndAimTest, RotationTest, SightTest, SpatialTest, StudioComparisonTest, StudioHostTest, StudioTest, TideKitTest, VisorTest, WaveCombatTest, WildsTest.
* Direct JVM checks first caught an obsolete pit fixture and an overly strict wave assertion. The replacements check actual v33 pit fights and allow the exact four-step displacement when a hook follows a minion shot on that tick. WaveCombatTest and StudioTest passed all six on rerun. See [sample counts and trade-offs](MATCH_BENCHMARKS.md).
* Offline Chromium, software WebGL, extended timeouts. Ran studio-check.py in stages. The initial pass covered 5,590 layouts, 51,620 label checks, 2,544 model cases, 15,345 motion samples, Laning and the older Winter Shoals fight. The Keelwater start check assumed blue always attacks. Changed it to compare all six pairs with the recorded carrier's side since round 15 is after the switch. Reran the lens audit, camp controls and Keelwater through the defuse sequence. All eight chapters covered. Both titles passed map bounds and rotation at 400 × 920, 920 × 400, 860 × 946 and 946 × 860. The audit counted 41,584 camera samples, 128 head-impact projections and 31 confirmed finishes outside the living vision mask. Checks include smoke suppression and the opposing side's vision.
* Reviewed the final over-the-shoulder and first-person impacts in separate captures after adjusting overlapping names. See [gallery](PREVIEW.md). No full-suite run, hardware, thermal or device frame-rate test. No APK generated.

## Recorded actions and painted cast · 30 December 2026

- Android Gradle with JDK 21 and SDK 36. ModelActionTest, StudioHostTest, MotionTest, StudioTest and VisorTest passed 17/17 during the gear pass. Reran both StudioHostTest tests against the final assets at 3066a188. The copied asset directory matched the source and the eight exported recording files matched the review input byte for byte.
- Godot 4.7.2 regenerated and verified 11 tracks × 49 samples, including the new hand interaction track. JavaScript syntax checks passed.
- Checked 2,544 role and character configurations across both detail levels with 181,881 parts. Confirmed the costume material accepts painted colours after a first pass washed out the clothes. Motion checks covered 16,470 samples, including 11,343 moving, 5,127 stationary, 462 reloading and 22 action types. Camera and label checks covered 47,440 samples and 6,090 frames.
- Captured 16 before and after pairings using the same equipment and camera settings as 51d43e51. Tested the comparison slider, image decoding and switching games at 400 × 920, 920 × 400, 860 × 946 and 946 × 860. See [selected frames](PREVIEW.md). Checked the raised staff, attack, reload, sidearm and defuse poses. The portrait camera deliberately crops long weapons. The full-body view allows additional space for action.
- Completed studio-check.py in two passes against the same HTML after a workspace restart. The first checked the geometry, timeline, Laning and Winter Shoals. Resumed from Keelwater through the end. All eight recordings covered. Full-map bounds and rotation passed on both games at all four sizes. Verified Model, Next action, zoom, replay scrubbing, first and third person, team vision, the half-filled plant and defuse bars including the defuser's model view, and the final defused state. Chromium used extended timeouts on software WebGL.
- Decoded the complete 120-frame action review at 448 × 536. Captures use Willow, Selin, Arc and Krait on the same stage as Model in the offline viewer. The export resumed at frame 68 with matching shot, angle and tick spacing.
- The tests use desktop software rendering and focused JVM tests. No physical phone, Android GPU, thermal test, APK or full suite. The video is an offline capture at half playback speed. Its encoded frame rate cannot establish phone performance.

## Model inspection · 30 December 2026

Offline studio-check.py passed on the final embedded viewer. Ran with extra timeout allowance for software rendering. Verified all eight recordings, both games at all four phone sizes, rotation, restricted spectator selection, player cameras, bomb indicators and playback. Captured 35 viewer frames.

- JDK 21 and SDK 36. StudioHostTest, MotionTest, StudioTest and VisorTest passed 15/15 in the first Android run, during model work. Reran both StudioHostTest tests against the final 89b684f0 asset directory, 2/2 passed. Matched the asset directory and compared all eight exported recordings byte for byte with the previous set. No changes.
- Offline Chromium with software WebGL. studio-rigs.js now discards slot geometry before each ID and role pair. It inspected 2,544 transforms across 120 hero IDs × 7 roles and 72 agent IDs × 6 roles, two detail levels per combination, 176,984 parts. Checked nonempty buffers, finite attributes, index ranges and balanced transforms. This checks compatibility rather than artistic uniqueness.
- studio-motion.js verified 16,470 positions, including 11,343 movement and 5,127 stationary samples, 462 reload samples and 23 action types. Camera audit checked 47,440 samples and layout audit covered 6,090 frames. The Model control test paused, rotated, zoomed, enforced restricted spectator selection, wrapped to the next available teammate and returned to the match.
- 16 before and after pairs use the same 576 × 688 inspection viewport with the previous 01f62c03 figures and the new models on the same two recordings. The previous figures were loaded in a test copy of the new inspection camera. Posing, framing and backdrop differ. Tested both image versions, switch controls and width at 400 × 920, 920 × 400, 860 × 946 and 946 × 860 in Chromium.
- No full suite, APK, Android hardware or thermal test. The depth and scale of fine clothing and hand contact still need visual review on device. See [the gallery](PREVIEW.md).

## Painted 3D stage · 30 December 2026

The Kotlin host change was included in a JDK 21 and SDK 36 run of StudioHostTest, StudioTest, MotionTest and VisorTest. All 15 passed with zero skips. The JS was being refined during this run. Compared all eight freshly exported recordings against the previous files byte for byte. All eight matched. Reran StudioHostTest against the final 66ab5959 asset tree. Both tests passed and the tested directory matched the checkout. These tests do not render WebGL on a device.

Godot 4.7.2 verified all ten 49-sample clips. Offline Chromium with software WebGL ran studio-check.py against the final self-contained file with the startup and capture timeouts extended for the shared host. The test checked the decoded sheet and the use of the plaster texture in both player lenses, 6,090 label layouts, 55,380 actor observations, 230 bomb meters, 47,440 camera probes, 2,544 synthetic rig cases and 16,470 motion positions. It passed playback, bounds and controls and captured 33 frames. The earlier preflight was stopped to include the last roof changes. The 12-pair comparison was checked for image decoding, navigation and sizing at 400 × 920, 920 × 400, 860 × 946 and 946 × 860 CSS pixels.

The [gallery](PREVIEW.md) uses frames from the five-second offline capture. The 704 × 396 MP4 decoded successfully with 120 frames. The 24 fps is the encoded playback rate. It gives no measure of sustained phone performance. WebView memory, GPU frame time, heat and touch on a physical device remain unverified. The complete test suite was not run. No APK was built.

## Character motion · 30 December 2026

The Godot 4.7.2 headless bake and --check produced ten matching 49-sample tracks. Reproduce with [the motion instructions](STUDIO.md). At 7cf749a both Node and offline Chromium evaluated studio-motion.js for 16,470 positions from eight recordings, including 11,343 moving and 5,127 stationary samples, 462 reload samples and 16 full-roster surface checks. The slip bound checks the isolated forward curve on its contact interval. It does not guarantee the absence of foot drift during turns, a speed change or an oversized map projection.

Chromium passed offline controls, 6,090 layouts, 55,380 actor observations, 230 bomb meter cases, 47,440 camera probes and 2,544 synthetic poses. The end-to-end captures included 400×920, 920×400, 860×946 and 946×860. The six-second video uses 144 individual 704×396 frames exported at 24 fps. This is offline capture speed.

JDK 21 and Android SDK 36, one Gradle process at a time. StudioHostTest, StudioTest, MotionTest and VisorTest passed 15/15 twice with zero skipped. On the second run the Android studio asset directory matched the repository and all eight regenerated chapter files matched the prior recordings byte for byte. No phone, full suite, thermal measurement or APK run.

Use JDK 21, Android SDK platform 36 and the repository's existing Gradle wrapper. Set ANDROID_HOME to the SDK. Run one Gradle invocation at a time. From the repository root run

```sh
cd v3
../native-android/gradlew -p . --max-workers=1 :app:testDebugUnitTest
```

This runs local JVM and Robolectric tests. It neither installs an app nor delivers a release. Use the Android Studio project in v3/ for V3. The native-android settings and task names only apply to the older games when invoked against that root.

| Test | Coverage |
| --- | --- |
| FoundationTest | 1,000 club names, 16,000 player identities, two lineups per organisation, seed replay, domestic pairings, international draws, 400 match samples, ten simulated seasons and replaying prior finals |
| VaultTest | Independent slots, field edits, revision conflict, year rollover, reopen, saved result count, replay and injected SQLite transaction failure after one sport's writes |
| InterfaceTest | Both desk themes at 400×920, 920×400, 860×946 and 946×860 dp. On all four layouts also check squad edits, player profile, Back, advance, results, playback, end state and reopening a slot |
| LaunchTest | MainActivity in the V3 package, opening the setup flow and handling system Back |

Inspect app/build/test-results/testDebugUnitTest for XML and app/build/screens for generated PNGs. Native graphics use Robolectric API 35. Inspect new captures for clipping as well as checking assertions. The [session](../SESSIONS/2026-12-26-codex-v3.md) records actual runs.

Before a first signed release, run install-coexistence checks alongside both seven-title builds on the owner's device. Verify seed recovery, process death, app update migrations, focus and keyboard behaviour, rotation mid-playback, repeated season changes, save export and restore, low disk behaviour and performance under memory pressure. No device tests or APKs in this session.

## Animated match checks

* SpatialTest checks navigation, corners, smoke, all gun rays, planting and cutting distances, all nine pads, priorities, feints, drops, cuts, detonations, lane continuity, close-combat reach, boss captures, respawn location and winning breaches. Its two 360-match Breachwire samples also check for side imbalance across all nine tactic pairings.
* WildsTest checks the four quadrants, five individual minions, both pit schedules, buffs and all eleven jungle and pit creatures. SpatialTest also compares opening movement under different orders, verifies separate attack bounds per map and checks Auto fallback.
* BattleTest checks each historical score revision and the current score. The suite compares recorded and unrecorded matches, damage and shield accounting, HP, ammunition, reloads, bomb and cut conditions, use of all five guns and every hero skill.
* MotionTest renders a river contest and a relay round under Robolectric. It compares samples within the same simulation step, then seeks back and checks exact reproducibility. Use `V3_FRAMES=1` for diagnostic PNG sequences under app/build/worldFilm and app/build/maps, three samples per quarter second. That environment flag does not change the resolver. Use fresh output directories when re-recording. The [preview](PREVIEW.md) uses the moonrise seed with the in-app camera.
* MotionTest.tacticalMapsFitTheCameraAndShowLivePlay checks the scale of the eight active venues and writes nine stills including Estuary. Auto cam uses a deterministic shot list so it works with pause and seeking.
* VaultTest also double-submits Watch week while loading. The committed week must advance once, reopen at the right week and show the chosen division. InterfaceTest checks loadout inspection, follow, zoom, speed, stepping and the final winner. These tests do not measure smoothness on a real display.

## Revisions 9 and 10

* TideKitTest exercises each recipe and checks cost, component consumption, sale value, duplicate prevention, Spell eligibility, stage progression and shape of both bases. It samples each frame for out-of-order attacks and compares background scores to complete matches.
* SpatialTest checks navigation between every pair of walkable cells, veto resolution, map selection, reserve conservation, equipment usage, smoke and wall checks, uninterrupted cuts, plants on all active sites and the two-world balance sample. All 16 practice venues receive a watched, an off-screen and a replay comparison.
* InterfaceTest edits Spells and venue orders, watches practice without advancing, reopens a career, checks both comparison sheets, selects the final row and checks spectator controls on four display shapes.
* VisorTest draws each venue, checks seek determinism and compares the same view with and without a target behind smoke or a wall. To generate a first-person film only, run `V3_FRAMES=1 ../native-android/gradlew -p . --max-workers=1 :app:testDebugUnitTest --tests dev.uem.v3.VisorTest --rerun` under v3/. Encode app/build/visor/film/%d.png at 16 fps. Keep the capture directory separate from any previous run.

## 27 December results

The full suite on 1e4ec21 passed 27 tests, zero skipped. On the subsequent equipment comparison screens the first four interface tests failed on a case-sensitive heading lookup. After correcting the test to the displayed uppercase text, the focused run on 5009ce1 passed InterfaceTest (4/4) and VisorTest (2/2), zero skipped. This follow-up changed the broadcast, camera, icons, tests and documentation. The simulation source is unchanged from the full run. No release or device tests.

## Breachwire 12 · 27 December

DuelTest ran 32 identical fixtures on each ruleset, world duels. Count a reply when the target fires at the attacker on the same tick or within four ticks. Count incoming bursts including misses, excluding dead, stunned, reloading, planting, cutting or out-of-range targets at the end of the tick. Attackers replied on 4,861/6,645 (73.2%) before and 5,675/6,898 (82.3%) after. Defenders went from 5,008/8,427 (59.4%) to 6,150/8,507 (72.3%). This includes simultaneous exchanges. SpatialTest ran another 720 fixtures over two seeds, with attackers winning 7,043/14,379 rounds. Gradle testDebugUnitTest with BattleTest, DuelTest, SpatialTest and VisorTest passed 11/11 with V3_FRAMES=1. Native Robolectric graphics produced the example clip. No device or APK.

## Sundertide 11 · opening coverage

LaningTest compares 48 paired fixtures in the waves world, with Balanced, Pressure and Control. It checks every initial monster timer, the first live frame of each monster, the assignments and last-hit transitions before 0:28, the distribution of farm and the recorded and unrecorded scores. BattleTest replays older revisions including Sundertide 9 and Breachwire 10. To capture the current 64-second opening from v3/ use

```sh
V3_FRAMES=1 ../native-android/gradlew -p . --max-workers=1 :app:testDebugUnitTest --tests dev.uem.v3.MotionTest.openingFromBaseToFirstRiverContest
```

The silent sequence in app/build/lanes is 768 native frames at 12 fps.

### Waiting for results on the foldable

The initial full check at 71f10db completed 30/31 tests. In InterfaceTest.book, polling for replay-0 inside waitUntil triggered a nested layout in the Compose test harness. The exception was “performMeasureAndLayout called during measure layout” from the Espresso idle loop at line 106. InterfaceTest.awaitReplay now obtains the semantics owner once and checks its tree on the UI thread. It retains the ten-second limit and asserts the button exists before using it. No game-side code was changed by this test fix.

### Historical resolver comparison

Compared the previous compiled app classes (default Sundertide 9 and Breachwire 10) with the corresponding compatibility resolvers in the new app classes. The separate host driver used the preduel 2027 world, 32 fixtures per sport, week n mod 8, clubs 2n and 2n+1, home focus and plan n mod 3, away plan floor(n/3) mod 3. Captured the score, every beat, chapter index, time, zone, attacking side, outcome, all strikes and every frame's 12 poses. Both outputs matched byte for byte over 102,619 lines. This compares the simulation. The new facing art also applies when watching those older shooter replays.

### Final rerun · 986e99b

Gradle :app:testDebugUnitTest, JDK 21 and Android SDK 36, single worker, Robolectric API 35. All 31 passed in 6m 38s with zero skips and zero errors. BattleTest 2, DuelTest 1, FoundationTest 4, InterfaceTest 4, LaningTest 1, LaunchTest 1, MotionTest 3, SpatialTest 6, TideKitTest 2, VaultTest 3, VisorTest 2 and WildsTest 2. The new wait reached both games on 400 × 920, 920 × 400, 860 × 946 and 946 × 860. Inspected the Builds, lane totals and Gear captures. No phone run or APK.

## Revisions 15 and 16

Set `V3_SURVEY=360 V3_CLIPS=1` on the V3 unit test command to sample 360 fixtures per sport, render the current opening of 64 seconds at 12 fps into app/build/lanes and render four first-person exchanges at 16 fps into app/build/visor/film. The survey writes app/build/v3-survey.csv. The last-player rows count each team once when it first has one player left against at least one opponent. That includes rounds won on the timer or objective.

ContactTest checks each advancing live wave against its own route, the two protection states, neutral timers, early events and shots past visible adjacent targets over both venue pools. CatalogueTest checks counts, paths, recipe order, automatic Sigil choices and pit rotation before 2027. FoundationTest checks that a posthumous kill can be traced to a live fire patch from the recorded thrower.

## Revision 18

CoverTest checks front and back shots, facing changes, breakage, no refills, shields left behind, folding plates, nearby allies, Breach, Barrier expiry and match parity on all 16 maps. The first direct JUnit run after the movement adjustment passed 4/4. The corresponding SpatialTest run passed 6/6. The Android suite also opens the Match book pages for both games and captures the gear and characters on the unfolded portrait screen.

## Sundertide 15 and Breachwire 20 · 28 December 2026

The full V3 debug unit suite at 305c456 passed all 41 tests in 10m 41s with zero skips. This included the ten-season run (64,980 matches), replay compatibility, the 360-fixture survey per sport and both pools of maps. [See measurements and limits](MATCH_BENCHMARKS.md).

The first unfolded screenshot showed the first-person weapon extending into the controls. After adding a native canvas clip, reran InterfaceTest and VisorTest with V3_CLIPS=1. All seven tests passed in a separate three-minute run with zero skips. The new pixel test checks a translated viewport at heights 140, 196 and 320. The 324 full-frame 800×450 PNGs matched the earlier capture byte for byte. The interface test covers 400×920, 920×400, 860×946 and 946×860 dp. JDK 21, Android SDK 36 and Robolectric API 35. Phone performance and APK builds were outside this run.

## Sundertide 21 and Breachwire 22 · 28 December 2026

Full V3 :app:testDebugUnitTest on e332adb with V3_SURVEY=360 and V3_CLIPS=1 passed 46/46 in 12m 42s. All 18 classes ran with zero skips, failures or errors. Includes the 64,980-fixture ten-season check, 360 games per sport in the survey, old replay checks and four foldable sizes. [Clips and silhouette sheets](PREVIEW.md).

After the sight cache changed, reran BattleTest, SightTest, ReachTest, EntryTest, SpatialTest, ContactTest, VisorTest and CoverTest. Passed 22/22 in 3m 58s with no skips, failures or errors. This is a targeted rerun. Both runs used one Gradle worker, JDK 21, Android SDK 36 and Robolectric API 35 for Android rendering. [Separate host parity probes](PERFORMANCE_BENCHMARKS.md). No phone test or APK.

## Revision 23 and 24 host checks · 28 December

First V3 suite on f18506f caught an EntryTest assertion on the local sound direction. When a bot moved after a noise, the old bearing could extend past three steps. Reprojecting the report used by the AI affected positioning and a SpatialTest venue bound failed. The correction shortens the recorded pointer from the new position and leaves the original location in memory for the bot.

Direct JVM rerun with that correction passed 11/11 across EntryTest, ContactTest, SpatialTest and BattleTest. The 120 shooter samples found 5,459 contacts including cover and shields in 5,513 adjacent bursts, with zero shots ignoring a visible adjacent threat. The two 360-match first-pool probes had 3,707/7,182 and 3,807/7,249 rounds won by attackers. The unchanged venue assertions passed on both. See [the wider samples](MATCH_BENCHMARKS.md). A separate host comparison against the earlier binaries matched winners, scores and ordered events in 512 older matches and 96 each from 21 and 22.

## Android verification of 23 and 24 · 28 December 2026

Full V3 run at f18506f, one Gradle worker, JDK 21, SDK 36, Robolectric API 35, V3_SURVEY=360 and V3_CLIPS=1. Gradle reported 21m 31s. The XML reports recorded 46 passes, 2 failures, no skips and no errors across 20 classes. The failures were EntryTest.callsUseRealSightLinesAndComeFromRecordedPlay (bearing length) and InterfaceTest.unfolded (the 946×860 check waited 10 seconds for Continue at line 139). The other three display shapes passed. Continue plays 500 fixtures in each sport during a domestic week. The independent ten-season check passed all 64,980 fixtures. Its per-year timings averaged 58.16 seconds on this shared host. This is not a phone benchmark.

The [tag screenshots](PREVIEW.md) are from the 400×920 Android UI test. The standalone video renders use the regular spectator view without selecting the character names.

The faba72d follow-up ran BattleTest, EntryTest, ContactTest, SpatialTest, VisorTest and InterfaceTest.unfolded. 15 of 16 passed with no skips. The same Continue timeout recurred in the group (3m 48s) and in isolation (1m 53s). EntryTest passed with the display-only fix. Original first-week throughput over ten seconds remains an open performance issue. The new UI reports completed fixtures in batches of 25 on Continue and Watch. The UI test now measures total latency and checks for monotonic progress through 1,000 matches, allowing at most ten seconds without progress. This no longer asserts that the whole first week finishes within ten seconds.

Host JUnit on the new sources passed 10/10 including StudioTest, RotationTest, ContactTest, BattleTest, CurrentTest and WildsTest. The first progress-bar Android build missed an Alignment import. Fixed it and restarted the real Gradle check. StudioTest exports two JSON chapters under app/build/studio for the viewer and verifies score replay, masks, health and event counts.

Post-import Android progress rerun succeeded in 4m 39s. InterfaceTest.unfolded and VaultTest passed 4/4 without skips. Actual time inside the first Continue wait was 12,628 ms on this host. Profile before optimising further. The in-app graphics surface is optional pending device tests. Desktop Chromium has executed the exact local stage with both feeds. This is separate from Android integration compilation.

Android project verification after integrating the studio. A targeted Gradle :app:testDebugUnitTest passed 26/26 with no skips or errors in 7m 47s on JDK 21, SDK 36, Robolectric API 35. Suite selection included StudioTest, StudioComparisonTest, InterfaceTest, RotationTest, ContactTest, BattleTest, CurrentTest, SpatialTest, WildsTest, EntryTest and VisorTest. All four Android layouts ran. Continue completed in 30,143, 21,623, 19,396 and 15,567 ms during concurrent software rendering. The older full suite was not repeated on revision 25.

The Android tests verify the underlying record and traditional replay screens. The 3D view runs separately from Robolectric. Desktop Chromium loaded the offline HTML generated from the app assets. Both replays could be restarted, switched, resized and sought to their final frames (64 and 96). Final viewport checks confirmed exact fit at 400×920, 920×400, 860×946 and 946×860 without overflowing the page. Camera, team view and quality control checks also ran in the earlier browser pass. No emulator, phone or APK. See [the studio report](STUDIO.md).

Final follow-up after the viewer asset changes and WebView error handling passed 4/4 (no skips, 2m 25s). StudioHostTest constructed the Android host, checked WebSettings and exercised the local request allowlist for every script and rejected URL. StudioTest exported both chapters byte-for-byte identically to those viewed in the offline page. RotationTest repeated the matched sample. This run overlaps with the 26-test group. No physical WebView acceleration test.

## Fitted map review · 27 and 26

FootprintTest checks every basin and district, both starts, new roads, and watched versus headless scores. Across 32 fixtures there were 15,646 hostile hits or shots and 3,600 support actions. The initial check treated Aegis expiry as an attack. It now checks the self event name and zero damage explicitly. FootprintTest and StudioTest passed all five methods on the JVM.

The offline Chromium check on Winter Shoals and Keelwater verified playable cell centres for eight rotations at each of 400×920, 920×400, 860×946 and 946×860. It also tested tapping in, dragging, zooming out, returning to the overview, entering and leaving Lineup, restarting playback, seeking to the last frame and filtering actors through team vision. The additional Cinnabar and Lantern Row chapters opened in portrait. The first check caught an undefined zoom variable in the offline controls. The rerun completed without page errors. [Screenshots](PREVIEW.md).

## Follow-up · 29 and 26

The full run on the first expanded maps (27, 26) took 23m 31s. 54 of 56 passed, none skipped. This includes ten seasons with 64,980 results and historical finals, the Android UI at four sizes, and all sixteen district samples. Two failures surfaced. FootprintTest did not distinguish a self-expiring shield from an attack. RotationTest recorded only 12/48 grouped contests against the 16 minimum. [Reassessment timing and the matched sample](MATCH_BENCHMARKS.md) explain the fix. The revised simulation changed the earlier showcase fight, so that recording is now explicitly replayed as revision 27, with two additional revision 29 chapters from the same draft.

An early direct JUnit invocation while Gradle regenerated class files failed to load Geography. After compilation the direct run passed StudioTest, RotationTest and FootprintTest (7/7). Across 32 matches there were 15,780 hostile hits or shots, all across teams, and 3,583 support actions. Headless scores matched the recorded fixtures. Ten sampled tactical matches used the new wings. The Android project rerun covers the two initial failures plus camera and gameplay checks.

The Android follow-up on cb9f9ed completed successfully in 8m 48s. All 36 selected tests in 16 classes passed without skips, including both previously failing checks, four InterfaceTest layouts, MotionTest, StudioHostTest, StudioTest, RotationTest, FootprintTest and replay compatibility. All six Gradle chapters matched the viewer data byte for byte. The offline Chromium controls and camera check passed. This was a targeted rerun. The ten-season run belongs to the earlier version.

## Whole-map cues · 29 December

Run the commands in [STUDIO.md](STUDIO.md). studio-check.py now loads studio-labels.js on a separate canvas before running WebGL. It checks every recorded tick from the six clips at five usable field sizes (400×703, 920×299, 860×756, 946×715 and a compact 400×296 Android field). This isolates projection, label placement and visibility from GPU time. The resulting 2,185 layouts covered 20,425 living actor appearances. No two labels overlapped by more than a square CSS pixel. Each living actor had the correct identity, each living Operative had the recorded gun and all cards stayed inside the canvas. The team-view checks suppressed actions in 5,092 hidden actor observations. Targeted examples verify two-way fire at Keelwater tick 76, and Echoa's Dawn Circuit aimed at Glain at Winter Shoals tick 46. This is coverage of six recordings, not proof for every possible match.

On 24d80cc the Android Gradle run took 6m 5s. All 13 selected tests passed without skips across StudioTest, StudioComparisonTest, StudioHostTest, FootprintTest, MotionTest and RotationTest. All six replay exports still matched byte for byte. The browser checked 2,646 targeted rows, including the distinction between hostile and friendly actions. The offline Chromium WebGL review passed the controls, all six clip loads and the two main fixtures' projection and pan checks at eight angles on four phone and foldable sizes. See the [actual captures](PREVIEW.md). The full suite was not rerun after these rendering changes. No APK, physical phone or on-device performance test.

## Enlarged maps and individual minion hits · 29 December

The final engine run on revisions 31 and 28 took 10m 7s. 41/41 selected tests passed without skips in 17 classes. The selection covered WaveCombatTest, RotationTest, StudioTest, FootprintTest, StudioHostTest, BattleTest, SpatialTest, ContactTest, CurrentTest, EntryTest, DuelTest, MotionTest, VisorTest, CoverTest, SightTest, WildsTest and InterfaceTest. Both early balance failures passed after the timing changes. The Gradle exports matched all seven offline clips byte for byte. Chromium tested 2,570 layouts, 24,110 actor placements, camera controls and the seven recordings. The checks use the new draft's Glass Briars cast in the Regroup clip. The earlier Dawn Circuit check referred to the historical draft. See [the measurements](MATCH_BENCHMARKS.md). No APK, phone or full V3 suite in this pass.

## Bomb and ability cards · 29 December

StudioTest exported eight chapters. All eight matched the first Gradle run byte for byte. The first run with bomb labels passed 14/15 tests. On InterfaceTest.book the test clock ran an entire practice series while Espresso waited to go idle, reaching its 60 second timeout. The revised test takes control of the clock, uses the actual Pause button and checks it changes to Play. Practice still has to leave the career unchanged.

Run studio-check.py with the offline HTML and an output directory. The initial software capture timed out at 90 seconds under load. The check now uses CPU Canvas2D for the HUD and SwiftShader WebGL for the world, with a 180 second screenshot timeout. This is an offline visual check. It does not measure Android performance.

The placement check covers both detail settings and five field sizes over eight clips. 6,090 layouts passed, covering 55,380 living actor observations, 7,441 hidden observations and 2,966 targeted actions. Cases include first wave damage and all eight bomb states. The latest check rejects any outgoing target on a planting or defusing card, including a stale shot just before an interaction.

The final offline Chromium run on b70d961 passed with all eight recordings. In addition to the label checks it exercised replay selection, team vision, playback, lineup, tap-to-zoom, pan, map fit and rotation. Projection checks covered eight angles for the main MOBA and shooter fixtures at 400 × 920, 920 × 400, 860 × 946 and 946 × 860. The added Cinnabar check followed the visible defender and checked their recorded firearm and defuse label, then scrubbed back to the plant and forward to the completed defuse. See [the captures](PREVIEW.md). The HTML source reader's search, navigation and all 133 text entries were checked against the working files.

The Android rerun completed in 5m 39s with 15 passed, 0 skipped and 0 failures across InterfaceTest, StudioHostTest, StudioTest, MotionTest and WaveCombatTest. The practice playback assertion ran at all four phone and foldable sizes. Each of the eight Gradle JSON files matched the offline recordings byte for byte. The last marker and stale-target changes were verified in Chromium. Robolectric does not run the 3D WebView. The full V3 suite and physical device tests were not run and no APK was built.

## Breachwire plant and defuse bar · 29 December

The Android run on the meter changes took 5m 6s. StudioTest, StudioHostTest and VisorTest passed 12/12 without skips. VisorTest uses the recorded Cinnabar round to check that Wisp's plant and Krait's defuse have half-filled bars at ticks 63 and 91 in both first-person and tactical renderers. It samples the filled and unfilled sides on real rendered bitmaps. It also checks fractional ticks, an interrupted defuse, fog and the absence of a bar before and after the task. The eight Gradle recordings matched the previous review byte for byte.

In Chromium the five-size audit passed 6,090 layouts including 230 active meter layouts. It checked the position, progress, label clearance, vision and interrupted tasks. The WebGL check compared pixels at half progress in Whole map and Follow, exercised replay controls and checked camera fit. A separate offline opening check on the --plant file confirmed that it starts at the plant, advances to defuse, keeps progress when names are off, hides the task in opposing fog and reopens the defuse from the selector. See [the captures](PREVIEW.md). Physical Android performance and the full suite were not tested. No APK.

## Tilted whole map · 29 December 2026

On 2ed0330, StudioHostTest and StudioTest passed 7/7 in 1m 50s with zero failures, errors or skips in the V3 debug test task. All eight regenerated chapter files matched the inputs to the offline check byte for byte. The tests cover the Android host, pinch anchoring and replay data. Robolectric does not draw this WebGL scene.

The offline Chromium run of studio-check.py passed. The audit checked 6,090 layouts across five canvas sizes and both detail settings, 55,380 live actor observations and 230 active meter layouts. It now checks the direction of the axes, the order of the bases and sites, the projected height of a 1.6-unit standing figure, clearance for the body and objective bar, and the two phone roster bands. These projection checks cannot prove each model is unobstructed in a group.

For Winter Shoals and Keelwater, the 400 × 920, 920 × 400, 860 × 946 and 946 × 860 browser viewports kept playable cells in bounds across eight rotations. Tap, pan, reset, team vision, playback, the planting and defusing bars and the end of each replay were checked. See [captures](PREVIEW.md). The full game suite, a device WebView, frame timing on hardware and an APK build were outside this camera check.

## Combat and player cameras · 29 December 2026

On V3 app revision 7d81fc2, StudioHostTest, StudioTest, MotionTest and VisorTest ran under JDK 21 with Android SDK 36. All 15 passed with no skips. The eight regenerated chapter exports matched the offline viewer inputs byte for byte.

The offline Chromium run of studio-check.py passed on the eight recordings, including the full map, zoom, resize, squad views, Willow's cast, Gaze in both player views, and the plant and defuse bars. The layout pass checked 6,090 frame and viewport combinations including 55,380 actor observations and 230 active progress layouts. Fixed hero labels are tested for their attachment to the hero. They can overlap in a tight stack.

The additional studio-sight.js geometry test ran separately and again together with the label test. It exercised 47,440 lens positions across the Breachwire samples, two lenses and four viewports, using live actor positions and linear half-tick samples. No sampled camera intersected a solid cell or crossed a wall on the way to its subject. In 2,004 samples the shoulder distance fell below three tiles. The 82 smoke checks passed. These probes exercise camera geometry, not every animated subframe or a mobile GPU. No full suite, APK or device test in this pass.

## Grounded 3D pass · 29 December 2026

App revision d217c64. The V3 debug JVM run with JDK 21 passed StudioHostTest, StudioTest, MotionTest and VisorTest. All 15 tests ran with zero failures, skips or errors. The tested studio assets matched the checkout. All eight regenerated replay files were byte-identical to their pre-pass counterparts.

The offline Chromium viewer passed controls, visibility and fit checks. The run covered 6,090 label layouts, 55,380 actor observations, 230 bomb meter checks and 47,440 camera geometry probes, including 2,004 shoulder retractions and 82 smoke checks. The synthetic rig sweep checked transforms for 200,664 parts across 2,544 combinations of roster ID, class and detail. It includes artificial class combinations and does not verify visual uniqueness. The separate before/after slider decoded all 11 pairs and passed view switching and width checks at 400×920, 920×400, 860×946 and 946×860. Captures in [the gallery](PREVIEW.md) come from software Chromium.

At high quality, 1000 × 660, Winter Shoals fitted at tick 38, submitted geometry fell from 427,452 to 182,978 triangles as small surfaces and distant troops were simplified during this pass. Both counts are from the new art direction. The 12 fps slow-motion clip was exported from 102 individual frames. Neither measurement gives Android playback speed. The full suite, APK, phone frame pacing, memory and thermal tests were not run.

### Offline Moments menu · 30 December 2026

Run `python3 v3/tools/studio-moments.py path/to/review.html` after building the HTML review. The menu test passed seven replay jumps, side filtering, and screen fit at the four sizes above and 360×740. The final test checks that Willow and the target of Bronze Circuit both fit at 400×920. Menu changes are confined to the review page.
