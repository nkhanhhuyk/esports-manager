# Device profiling: the performance log

There is no phone or emulator in the build environment, so every speed, memory and heat figure in the other documents
was measured on the build machine (a 4-core computer running the game on the JVM). The performance log measures the
same things on a phone, in the release build, while the game is played normally.

## Turning it on

Settings → **Performance log** (also in the start menu's settings, under Performance): **Off** / **Recording**. The
choice is kept between launches. While it records, the game writes:

| Row (`kind`) | When |
|---|---|
| `session` | recording starts (or the app starts with recording on); the note gives the date, the phone's maker and model, Android version and SDK level, the app version, the processor cores and the app's memory limit |
| `day` | after every simulated day: how long the day took, the rest after it and the pacing level it ran at |
| `idle` / `busy` | every ten seconds while the app is on screen and no day has ended (`busy`: a simulation is running but a day is taking longer, as on a season's last day) |
| `resume` / `pause` | the app comes to the front (the note gives the screen's refresh rate) or leaves it; a simulation that goes on with the screen off still writes its `day` rows |
| `stop` | recording is switched off |

The log is a CSV file in the app's own storage (`perf-log.csv`). It keeps the newest ~3 MB (about 30,000 rows; beyond
that the oldest 40 % are dropped), so it can be left on. **Share summary** sends a short text report through any app
(e-mail, chat); **Save as file…** saves the whole CSV where you choose; **Clear** empties it.

Recording costs little: one row a simulated day or every ten seconds, written in batches on a thread of its own, and
the frame times are counted on another thread from what Android reports anyway. Nothing in the game reads the log:
results and pacing are the same with it on or off.

## The 15-minute test

The card shows these steps; one run takes about a quarter of an hour.

1. Charge the phone to at least half, then unplug it (charging heats the battery and hides the game's own heat).
   Close other apps.
2. Simulation speed **Auto**, Performance log **Recording**.
3. Simulate for 10 minutes with the screen on, opening pages while it runs (a team, a player, standings), as you
   would normally play.
4. Then 3 minutes with the screen off (the simulation keeps going in the background).
5. Switch the log off and use **Share summary** or **Save as file…**.
6. To compare, **Clear**, set the speed to **Full speed** and repeat.

The summary says how many days a minute the phone simulated, how long a day took (the median and the slowest tenth),
how much of the time the game rested to let the phone cool, how often it ran at each pacing level and after how many
minutes it first warmed up, the processor cores it used, the highest thermal status Android reported, the throttling
forecast, the battery temperature at the start, the end and its highest, the frame counts (slow and frozen), the
memory in use against the limit, and the phone.

## Columns

Empty cells were not measured (an older Android version, or nothing to measure in that row).

| Column | Meaning |
|---|---|
| `t_s` | seconds since the session started |
| `kind` | the row's kind (table above) |
| `date` | the in-game date of a `day` row |
| `day_ms` | the simulated day's work, in milliseconds of wall time (matches, transfers, finances, saves at a season's end) |
| `rest_ms` | the pause after it to let the phone cool (see Pacing) |
| `heat` | the pacing level the game used: 0 cool, 1 warm, 2 hot, 3 or more very hot |
| `status` | Android's thermal status (Android 10+): 0 none, 1 light, 2 moderate, 3 severe, 4 critical, 5 emergency, 6 shutdown |
| `headroom` | Android's forecast of the thermal headroom ten seconds ahead (Android 11+): 1.0 means severe throttling is expected; read at most every ten seconds |
| `batt_c`, `batt_pct` | battery temperature (°C) and charge (%) |
| `plugged`, `power_save` | 1 when charging / when battery saver is on |
| `cpu_pct` | the app's processor time since the previous row, as a percentage of one core (200 = two cores busy throughout) |
| `threads` | simulation threads at that moment |
| `heap_mb`, `heap_max_mb` | Java memory in use and the app's limit (Android sets it per phone: 512 MB on the phone of the earlier crash reports) |
| `native_mb` | native memory allocated (pictures and other non-Java memory) |
| `frames`, `slow`, `frozen` | frames drawn since the previous row; slow ones took over 16 ms, frozen ones over 700 ms |
| `p50_ms`, `p95_ms`, `max_ms` | median, 95th-percentile and longest frame time since the previous row (1 ms steps; 100 means 100 ms or more) |
| `speed`, `detail` | the simulation speed setting (auto, full, cool) and the career's simulation detail |
| `note` | session and resume details (quoted text) |

## Reading it

* **Frames.** A frame that takes over 16 ms misses at least one refresh at 60 Hz (two at 120 Hz); one over 700 ms is
  a visible freeze. These are the limits Android vitals uses for slow and frozen frames. A few slow frames when a page
  opens are normal; frozen frames are worth reporting with the time they happened (`t_s`).
* **Heat.** The thermal status is what Android itself acts on: from *severe* (3) the phone throttles its processor
  hard. The forecast rises before that happens, which is why the game paces on it (below). Battery temperature
  rising a few degrees over ten minutes of simulation is expected; the question the log answers is whether the
  pacing keeps the status below severe and how fast the simulation still is.
* **Speed.** Days a minute is measured over consecutive days of one run, saves included. The season's end (a save and
  the new season's planning) shows as a few long `day` rows.
* **Memory.** `heap_mb` near `heap_max_mb` for a long time means the career is close to the limit (see QA_RESULTS.md,
  section 3, for the long-career measurements); the game drops its speed caches when room runs short.

## Pacing (what Auto, Full speed and Cool do)

Android's status and forecast give the pacing level: the status itself (0–4), raised to 1 when the forecast reaches
0.7, to 2 at 0.85 and to 3 at 1.0. The level sets the simulation threads and the rest after each day (the rest is a
multiple of the day's work, at most 3 s). Results never depend on it.

| Speed | Cool (0) | Warm (1) | Hot (2) | Very hot (3+) |
|---|---|---|---|---|
| Auto | half the cores (rounded up), no rest | one thread fewer (at least 2), rest ¼ of the work | 2 threads, rest equal to the work | 1 thread, rest 3× the work |
| Full speed | every core, no rest | every core, no rest | 2 threads, no rest | 1 thread, rest equal to the work |
| Cool | 2 threads, rest ½ of the work | 2 threads, rest ½ | 2 threads, rest 1½× | 1 thread, rest 3× |

`DayPhaseProbeTest` (opt-in) times the parts of a simulated day on the build machine; the performance log is the
measurement that counts for a phone.

## What has been measured on a phone

Nothing yet: the log was added in December 2026 and no recording has come back. The known issues in QA_RESULTS.md
(phone heat and lag) stay open until one does.
