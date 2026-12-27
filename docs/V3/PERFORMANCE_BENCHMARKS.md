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

## 27 December · Current full suite · a9574c5

JDK 21, Android SDK 36, one Gradle worker. Full test task took 4m19s. FoundationTest ran 64,980 fixtures over ten seasons in 8,691, 8,289, 8,062, 8,614, 8,593, 8,352, 14,352, 12,860, 12,920 and 8,066 ms by season. Mean 9.88 s. An independent compatibility probe shared the host during part of this run. Avoid inferring a speed change from the earlier run. The season with schedule assertions took 8,436 ms. VaultTest reported 1,585,152 bytes for the database after a season plus a second fresh slot. These figures do not measure phone performance.

Across the two seeded 360-game samples, attackers won 7,435 of 14,244 rounds. By venue, Sunbreak 49.8%, Canopy 54.9%, Frostline 51.7%. There were 884 rounds with a visible pivot away from a defended site. Balanced won 304 of 720 matches, Pressure 205 and Control 211. Measure plan strength separately from attacker balance.
