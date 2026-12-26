# Initial run · 26 December 2026

JDK 21 in the cloud workspace. One Gradle worker. Raw output from the final V3 debug unit test run.

| Measurement | Result | Scope |
| --- | --- | --- |
| Ten consecutive seasons | 549, 463, 139, 126, 234, 203, 122, 117, 109, 111 ms | 64,980 matches, in memory, both championship games replayed at each season end. Excludes SQLite and Compose. |
| Separate full-season validation | 142 ms | Includes schedule assertions and sample replays. |
| SQLite file after season turnover | 1,490,944 bytes | Robolectric API 35, 6,498 scores and two slots, the second just created. Main database file only. |
| Gradle verification | 1 min 15 s | 11 tests, zero skipped, zero failures. Warm project build. |

These data describe a simplified simulation running on a host JVM. The timing includes warm-up effects. No phone speed, memory, thermal or storage growth claim follows from this run. Recheck before adding detailed snapshots. Track retained heap, database pages, open latency, week latency and replay correctness on the same seed over 1, 10 and 50 persisted seasons.
