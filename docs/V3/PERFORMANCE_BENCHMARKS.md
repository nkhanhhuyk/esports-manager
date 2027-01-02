# Initial run · 26 December 2026

JDK 21 in the cloud workspace. One Gradle worker. Raw output from the final V3 debug unit test run.

| Measurement | Result | Scope |
| --- | --- | --- |
| Ten consecutive seasons | 549, 463, 139, 126, 234, 203, 122, 117, 109, 111 ms | 64,980 matches, in memory, both championship games replayed at each season end. Excludes SQLite and Compose. |
| Separate full-season validation | 142 ms | Includes schedule assertions and sample replays. |
| SQLite file after season turnover | 1,490,944 bytes | Robolectric API 35, 6,498 scores and two slots, the second just created. Main database file only. |
| Gradle verification | 1 min 15 s | 11 tests, zero skipped, zero failures. Warm project build. |

These data describe a simplified simulation running on a host JVM. The timing includes warm-up effects. No phone speed, memory, thermal or storage growth claim follows from this run. Recheck before adding detailed snapshots. Track retained heap, database pages, open latency, week latency and replay correctness on the same seed over 1, 10 and 50 persisted seasons.

## Animated combat · 26 December 2026

After the combat changes every new fixture resolves health, movement, attacks and objectives. Only the watched match allocates a frame log. The final ten-season host run took 4,132, 3,050, 3,038, 2,857, 3,964, 3,089, 3,030, 3,155, 3,119 and 3,514 ms per season (64,980 matches, mean 3.295 seconds per season). The separate season-and-assertions test took 3,244 ms. The SQLite file with one complete season and one fresh slot was 1,585,152 bytes. The full V3 suite took 2 min 33 s.

There is a substantial CPU cost versus the first aggregate resolver. The recorded sizes are the test's main database file only. Profile the current version on the phone before changing offscreen play. Optimise targeting and shared work first. Preserve identical results for the same simulation inputs, and verify old scores and long saves before a release.

## Full maps · 27 December 2026

Source 3bbbda4, host JVM. Ten seasons of 6,498 fixtures each took 14,245, 8,922, 8,918, 8,731, 9,668, 9,115, 9,032, 9,068, 8,690 and 8,554 ms. Mean 9.494 s. The separate season with schedule assertions took 8,809 ms. The main SQLite file after one complete season plus a new slot was 1,581,056 bytes. The full V3 test task with native PNG captures took 7 min 29 s.

The earlier spatial build averaged 13.40 s per season. Both the rule timing and the lookup for clear distances changed between these runs. Results depend on host load. The older six-versus-six arena encounters averaged 3.295 s. Watch preparation and calendar work run off the main thread. There is no phone timing or memory measurement yet. Grid distances and routes use fixed-size shared arrays. The frame log is allocated only for the selected replay.

## 27 December · Earlier full suite · a9574c5

JDK 21, Android SDK 36, one Gradle worker. Full test task took 4m19s. FoundationTest ran 64,980 fixtures over ten seasons in 8,691, 8,289, 8,062, 8,614, 8,593, 8,352, 14,352, 12,860, 12,920 and 8,066 ms by season. Mean 9.88 s. An independent compatibility probe shared the host during part of this run. Avoid inferring a speed change from the earlier run. The season with schedule assertions took 8,436 ms. VaultTest reported 1,585,152 bytes for the database after a season plus a second fresh slot. These figures do not measure phone performance.

Across the two seeded 360-game samples, attackers won 7,435 of 14,244 rounds. By venue, Sunbreak 49.8%, Canopy 54.9%, Frostline 51.7%. There were 884 rounds with a visible pivot away from a defended site. Balanced won 304 of 720 matches, Pressure 205 and Control 211. Measure plan strength separately from attacker balance.

## 27 December · Sundertide 9 and Breachwire 10 at 1e4ec21

Full V3 suite on JDK 21 and SDK 36 with one worker took 6m48s. All 27 tests passed. Ten seasons of 6,498 fixtures took 13157, 12291, 12009, 12132, 13031, 12357, 12129, 12776, 12052, 11933 ms. Mean 12.39 s per season. The separate schedule assertion season took 13,375 ms. The main SQLite file after a full season plus a new slot measured 1,593,344 bytes. The mean is higher than the prior host sample. The rules and host load changed, and real device performance remains unmeasured.

Breachwire attack wins on two fixed worlds with 360 matches each. The exploratory fuse comparison also used these seeds. Use different seeds for an independent balance assessment.

| Venue | crosscheck | outsideSample | Combined |
| --- | --- | --- | --- |
| Keelwater | 49.4% | 50.7% | 50.1% |
| Cinnabar | 54.4% | 54.3% | 54.3% |
| Kiln | 52.4% | 56.2% | 54.3% |
| Night Arcade | 51.4% | 53.1% | 52.3% |
| Helix | 49.0% | 54.3% | 51.7% |
| Glasshouse | 49.8% | 52.2% | 51.0% |
| Whitecap | 52.9% | 53.0% | 52.9% |
| Downshaft | 54.0% | 52.5% | 53.3% |

Attack won 7,513 of 14,318 rounds. Defenders cut 5,852 relays. There were 4,491 detonations and 1,189 observed stack pivots. Balanced won 228 matches, Pressure 243 and Control 249. In 24 separate games 15,093 shots cleared the sight and smoke tests, and all 23 league pads were planted at least once. Across one practice match on each venue all five guns appeared, with 1,152 reserve reductions and 4,194 shot events at which the target ended the tick with less shield.

Sundertide ran 48 match pairs with all 16 Spells seen, 95/96 Junglers reaching Subjugate III, and 47/48 event streams changing under a first Top Spell override. In a separate 40-game sample, mean match length was 320 ticks and maximum 383. There were 727 melee strikes and 876 respawns. Both pits produced captures in all 36 WildsTest fixtures. The complete northwest sequence occurred in 35.

### Independent venue check

A separate host Java driver used the compiled revision 10 classes with three additional worlds (pomegranate, mariner and nectar). For each venue k from 0 to 15 and each world, take n from k modulo 8 up to 359 in steps of eight, pairing clubs 2n and 2n+1. Cycle the first plan every eight fixtures and the second every 24. Pin the practice venue for the inactive pool. The first eight maps used the regular week. No fuse override. Attack won 10,968 of 21,355 rounds on the pro maps (51.4%) and 21,465 of 42,510 across all 16 (50.5%). These 2,160 matches used different worlds from the tuning sample.

| Venue | Attack wins | Rounds | Share |
| --- | ---: | ---: | ---: |
| Keelwater | 1377 | 2788 | 49.4% |
| Cinnabar | 1269 | 2588 | 49.0% |
| Kiln | 1505 | 2680 | 56.2% |
| Night Arcade | 1502 | 2632 | 57.1% |
| Helix | 1387 | 2680 | 51.8% |
| Glasshouse | 1365 | 2677 | 51.0% |
| Whitecap | 1247 | 2642 | 47.2% |
| Downshaft | 1316 | 2668 | 49.3% |
| Rivet Works | 1260 | 2619 | 48.1% |
| Hill Market | 1416 | 2516 | 56.3% |
| Prism Array | 1271 | 2815 | 45.2% |
| Salt Crown | 1264 | 2644 | 47.8% |
| Tide Engine | 1332 | 2681 | 49.7% |
| Lantern Row | 1400 | 2618 | 53.5% |
| Aurora Relay | 1308 | 2635 | 49.6% |
| Fault Chamber | 1246 | 2627 | 47.4% |

### Sundertide 11 · 27 December

Matched opening sample in LaningTest, 48 fixtures per ruleset, ending on tick 111 before the first pit. Kills fell from 417 to 24 (8.69 to 0.50 per match). The new simulation logged 1,295 enemy-directed combat events, including multi-target effects. Average lane CS per player at that mark was 7.06 Top, 8.28 Mid and 11.73 Bot. The two teams averaged 15.06 camp clears together. Lane last hits and camp clears are separate counters. These are gameplay measurements on a compressed clock, without a real-world target.

The final focused host run passed 14/14 with native capture enabled. BattleTest, LaningTest, SpatialTest, TideKitTest, WildsTest and MotionTest.openingFromBaseToFirstRiverContest covered the engine, recorded and off-screen scores, historical replays, purchase choices, all 16 Spells and rendering. In WildsTest both pits were secured in 36/36 fixtures and the northern sequence reached its third capture in 34/36. The temporary revision that sent every jungler through all eight camps was replaced with conditional ganks. The first rendering showed crabs touching the pit clocks. Both crab locations now have at least three tiles of separation from the pits and an assertion covers it.

### Independent check on 71f10db

I ran a separate JVM comparison against the compiled app classes for worlds teak, samphire and garnet. Each world had 90 fixtures in 2027. For fixture n in 0–89 use week n mod 8, clubs 2n and 2n + 1, plans n mod 3 and floor(n / 3) mod 3 in enum order and otherwise default orders. Replay each fixture on 9 and 11 and count KILL beats before 28 seconds. The table covers 270 paired fixtures.

| Metric | Revision 9 | Revision 11 |
|---|---:|---:|
| Matches with a kill before either new pit opens | 270 | 83 |
| Combined kills before 0:28 | 2,350 | 112 |
| Kills over the entire match, both teams | 7,514 | 5,887 |
| Average match duration, compressed seconds | 78.9 | 85.8 |
| Home wins | 131 | 126 |

Revision 11 first blood ranged from 0:12 to 0:34 with median 0:29. Balanced, Pressure and Control scored 35, 62 and 15 opening kills respectively over equal exposure. They won 82, 87 and 101 games. Check whether the first kills cluster too closely around the first objective when reviewing real play. Device performance requires a separate phone test.

## Expanded basins and sight tables · 28 December 2026

A standalone JDK 21 probe kept one 2027 turntable world. Each revision ran in a fresh process with a 256 MiB heap and one active processor. Simulate 64 Sundertide and 32 Breachwire fixtures without recording, watch one of each, release the last match and play 160 more of each without recording. Measure used Java heap after requesting collection and waiting 120 ms. The fixture index selects week modulo eight, alternating years every eight games, clubs 2n and 2n+1 and the same plan on both sides cycling through all three.

| Retained Java heap | Earlier basins | Expanded, 16 bits per pair (e332adb) | Expanded, 1 bit per pair |
| --- | ---: | ---: | ---: |
| After releasing replay | 54.41 MiB | 75.51 MiB | 38.17 MiB |
| After 320 additional fixtures | 54.42 MiB | 75.52 MiB | 38.18 MiB |

This includes world and engine data. Android rendering, native allocations and long careers on the device need separate measurements. A separate thread CPU sample played 192 unrecorded games of each sport per iteration. Median combined time over the last three of five iterations was 2,007 ms before packing and 1,914 ms after. Too few samples to infer a speed improvement.

A separate JVM comparison wrote the clear flag and squared distance for each of 22,272,825 ordered walkable pairs on 29 grids, including the altered jungle banks and older replay maps. The two 66,818,475-byte streams matched exactly. On the checkpoint world starting in 2026, compared winners, scores and ordered Beat events for 32 fixtures on each of 16 prior spatial revisions and 96 fixtures per current revision before and after packing. All 704 matched. This comparison covers event histories, not every rendered frame.

## Four-character review · 1 January 2027

[Inputs and aggregate results](QUALITY_KIT/evidence/results.json) · [Raw samples](QUALITY_KIT/evidence/audit.json) · [Reproduction steps](../../v3/quality/README.md)

A functional check in Chromium 156 with SwiftShader and WebGL 2 on a two-CPU cloud host. Both passes were in the isolated page with its landscape and textures resident. Start at the Winter Shoals clash, whole map, medium, rotation 7, observer, viewport request 360 × 420. Take a warm-up seek, then 16 quarter-tick steps from 20.00 to 23.75, first with the existing cast, then with Willow and Suri replaced. Each step includes seeking, drawing and synchronous pixel readback. JVM compilation and two more software renderers shared the machine. Initial load to ready in the corrected capture run took 93.13 s. Earlier baseline load on the previous host took 68.26 s. These are uncontrolled host timings.

| Draw path | Median ms | p95 and p99 ms | Peak calls | Peak triangles | Retained geometry / texture counters |
| --- | ---: | ---: | ---: | ---: | ---: |
| Existing characters | 7,068.0 | 13,165.9 | 223 | 182,130 | 218 / 12 |
| Two imported characters | 7,138.4 | 10,524.7 | 197 | 179,814 | 218 / 12 |

The nearest-rank p95 and p99 both select the maximum with so few samples. The expensive synchronization and software rendering prevent any conclusion about Android FPS or speed differences. Three counters measure allocations known to the renderer. Chromium reported a single coarse JavaScript heap value of 64,000,000 bytes after disposal. No process peak, graphics-memory or leak bound follows from this. Texture counts held steady across the measured frames. The material and mesh teardown check verified removal of the two roots and a fallback draw. The recordings are deterministic image sequences at 8 samples per second.

Keep the approval gate closed. Missing measurements include real Android WebView frame intervals in both games on Low and High, memory before and after repeated lens and draft switches, 10-minute sustained load, physical heat and battery use. No GLB was added to the APK assets. Measure headless throughput independently on an idle host before any production adoption.

### Headless and storage checks from the full suite

The unfiltered run completed in 24m 24s after the capture processes exited. FoundationTest simulated 64,980 matches and reopened the universe to verify both finals for each of ten seasons. Times by season in milliseconds were 85,357, 82,776, 74,113, 78,072, 93,150, 80,665, 64,139, 75,551, 72,839 and 89,344. Total 796.006 seconds including championship replay. The separate season-and-schedule test took 95,605 ms. VaultTest reported a 1,581,056-byte main database after the first season with a second fresh slot.

These are host timings for the current rules. There is no controlled pre-change throughput run on the same host. The only Kotlin diff from 0d2cc017 is camera state in Broadcast.kt. The rigged studies are external to the app, and none of the headless code imports them.

## Second visual study · 1 January 2027

[GLB accounting](QUALITY_KIT/evidence/review2/rigs.json) covers 5,594,728 bytes across four embedded models before base64. Each model has two 512-square maps. Assuming RGBA8 with all mips, these require 2,796,200 texture bytes per model. Near mesh buffers are 548,192 to 773,908 bytes. These counts exclude driver allocation, object overhead, floor texture, world rendering and animation data. They are not measurements of device RAM.

[Initial readbacks](QUALITY_KIT/evidence/review2/audit-concurrent.json) used Chromium SwiftShader on the same revised map. The pose rewind set the viewport to 360 × 420 before timing, overriding the initial 400 × 580 configuration. Each cast rendered 16 samples. The legacy characters peaked at 223 draw calls and 182,130 triangles. The two revised characters with ten incumbent players peaked at 197 calls and 184,270 triangles. Both groups used 15 textures. JS heap reported 76,600,000 bytes at the end. Median and p95 readbacks were 2,308.7 and 6,494.7 ms for legacy and 4,116.2 and 5,891.6 ms for the revision. Sample sets ran sequentially on two CPU cores with concurrent captures and Gradle work, so median regression warrants a controlled recheck. These synchronous software readbacks cannot predict mobile FPS. No physical device, sustained thermal result or confirmation of a 30 FPS budget.

### Isolated repeat

Once the rendering and Gradle jobs finished, the [second audit](QUALITY_KIT/evidence/review2/audit.json) explicitly restored the 400 × 580 render target and alternated which cast went first for each quarter-tick in the same river encounter. Each variant uses the revised environment, on Medium. [Results and payload hashes](QUALITY_KIT/evidence/review2/results.json) include the unmodified studio, previous lab, new pilot and guided review. All rendering work ran in software.

| Cast | Samples | Median readback | p95 readback | Peak calls | Peak triangles |
| --- | ---: | ---: | ---: | ---: | ---: |
| Production cast | 16 | 477.5 ms | 721.8 ms | 223 | 182,130 |
| Willow and Suri revisions | 16 | 450.5 ms | 744.7 ms | 197 | 184,270 |

Both used 15 textures. With only 16 reads, p95 selects the slowest frame. The lower median and higher maximum do not establish an overall speedup. This is a synchronous diagnostic on the CPU, not a realtime mobile measurement. The change of viewport and concurrent load also preclude comparing absolute times with the first run. Android profiling remains a separate gate.


### Articulated costumes · 2 January 2027

[Verification and file hashes](QUALITY_KIT/evidence/review3/results.json) correspond to the rebuilt cast on the revised Winter Shoals terrain. Three.js r160, Chromium WebGL 2 and SwiftShader, 400 × 580, Medium. The test alternated which cast rendered first at each of the same 16 times between ticks 20 and 23.75. The [first pass](QUALITY_KIT/evidence/review3/concurrent.json) shared the two CPU cores with recording. The [repeat below](QUALITY_KIT/evidence/review3/audit.json) ran after recording and video decoding finished. Synchronous readback includes GPU synchronization.

| Characters in the same lab scene | Median ms | p95 ms | p99 ms | Peak calls | Peak triangles | Peak textures |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| Production cast | 905.8 | 1395.6 | 1395.6 | 223 | 182,130 | 15 |
| Willow and Suri rebuilt, ten unchanged | 949.4 | 1228.8 | 1228.8 | 197 | 184,422 | 15 |

At this sample count p95 and p99 both select the single slowest observation. These diagnostics cannot predict Android frame rates. The higher-resolution costume maps cost about 3 MiB more per active candidate than in the last study, assuming uncompressed RGBA8 with mipmaps. The four near meshes together use 41,784 triangles, down from 46,414. That reduction at portrait range does not imply fewer triangles in the full scene. Device memory, WebView startup, battery, thermal stability and sustained frame times remain open. There was no new headless benchmark or APK build. No production assets changed.
