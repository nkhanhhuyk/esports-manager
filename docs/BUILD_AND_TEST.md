# Build and test

Everything below is for the native Android app in `native-android/` (the version the owner plays). Commands run
from `native-android/`.

## Requirements

* JDK 17 and the Android SDK (compile SDK 36, build-tools 36). Set `ANDROID_HOME` (Claude Code's environment:
  `/opt/android-sdk`).
* The Gradle wrapper (`./gradlew`) downloads Gradle and the libraries on first use (needs network access to
  Maven Central and Google's Maven repository).
* About 3 GB of heap for the unit tests (`app/build.gradle.kts` sets `maxHeapSize`, override with `UEM_TEST_HEAP`).
* Run one Gradle build at a time per machine.

## Build the APKs

```
cd native-android
ANDROID_HOME=/opt/android-sdk ./gradlew --no-daemon assembleRelease assembleDebug
```

| Output | Path | Copy delivered to the owner |
| --- | --- | --- |
| Release (optimised, not debuggable; the one to play) | `app/build/outputs/apk/release/app-release.apk` | `release/esports-manager-native.apk` |
| Debug | `app/build/outputs/apk/debug/app-debug.apk` | `release/esports-manager-native-debug.apk` |

`native-android/release/` is git-ignored. Both builds have application id `dev.uem.em` and the same version, so
either installs over the other and keeps the saves (when signed with the same key).

Memory (22 Dec 2026): with the code as large as it is now, compiling two variants in one invocation (for example
`assembleArena assembleArenaDebug`) can fill the Kotlin compile daemon's heap, which then spends its time in garbage
collection and never finishes (`jstat -gcutil <pid>` shows the old generation at 100 %). Build one variant per
invocation and give the daemon more room: `./gradlew -Pkotlin.daemon.jvmargs=-Xmx5g assembleRelease`, then
`assembleDebug`, `assembleArena`, `assembleArenaDebug`.

A debug APK can come out some megabytes larger than the last one although its contents have the same size: Gradle updated the old
file in place and left gaps (25 Dec 2026: 28.5 instead of 24.3 MB). It works, and `./gradlew :app:packageDebug --rerun
:app:packageArenaDebug --rerun` packs it afresh.

Complete compiles (23 Dec 2026): `gradle.properties` sets `kotlin.incremental=false`, so a changed file means that all are
compiled again (about three minutes). Keep it: an incremental compile makes table cells keep old numbers on an open page,
because the Compose compiler no longer sees that the model's classes change in place (`docs/HANDOVER.md`).

### Before a build goes out

Two builds of 25 Dec 2026 crashed at every start although every test passed: a test process has loaded the game data long before a test
starts the app. Since then every build is also checked like this:

1. `ui.ColdStartTest` (the app starts with classes nobody has used yet, and draws its first frame while the data is still being read).
2. The release APK is opened on a virtual phone: title screen, a new career, one day. Google's emulator runs without hardware
   acceleration in the cloud container, slowly (about 18 minutes to start, a new world takes several): packages `emulator`, `platform-tools`
   and `system-images;android-30;aosp_atd;x86` in a folder of their own (not in the repository), then

   ```
   ANDROID_I_WANT_MY_TCG=yes emulator -avd <name> -no-window -no-audio -no-boot-anim -accel off -gpu swiftshader_indirect -no-snapshot -memory 3072 -cores 4
   adb root; adb shell setprop pm.dexopt.install verify    # installs in half a minute instead of four
   adb install -r release/esports-manager-native.apk
   adb shell am start -n dev.uem.em/.MainActivity
   adb shell uiautomator dump /data/local/tmp/ui.xml       # this image draws no pictures: read the screen as text, tap with "input tap"
   adb logcat -d -s AndroidRuntime:E
   ```

   Install the build before it first and the new one over it: that is what the owner does.

### Signing

Owner update, 16 Dec 2026. For the Codex batch, Claude Code builds and delivers both APKs from the pushed
Codex commit in the original environment. Fetch that branch, verify the requested commit, merge and retest per `AGENTS.md` §8.
Check the certificate fingerprint below on **both** outputs before delivery. Stop if it differs and notify
the owner. Do not overwrite or regenerate the original keystore. Reusing a filename does not recover a key.

`app/build.gradle.kts`: a release build is signed with your own key when `UEM_STORE_FILE`, `UEM_STORE_PASSWORD`,
`UEM_KEY_ALIAS` and `UEM_KEY_PASSWORD` are set; otherwise with the machine's Android debug key
(`~/.android/debug.keystore`), like the debug build.

Since 22 Dec 2026 every APK is signed with the key the owner holds a copy of (PKCS12, alias `androiddebugkey`,
certificate SHA-256 `67:4C:13:9A:D8:82:89:62:58:0F:41:2A:0E:31:D9:B0:26:F5:17:DE:69:69:60:ED:38:F7:1E:65:C3:5E:EC:C1`,
valid until 2076). The key before it (`8B:4D:41:B1:3E:F3:6A:6F:51:F0:DC:18:AD:36:2B:90:23:A1:4D:5E:93:41:B0:94:2F:46:52:D2:87:AB:AB:FB`)
was lost with an old cloud container; the owner exported their careers, reinstalled and imported them (the owner's
choice, 22 Dec 2026). If a new session has no `~/.android/debug.keystore`, ask the owner to attach the keystore file
in the chat, copy it to `~/.android/debug.keystore` (mode 600), check the fingerprint, and never commit it or print
its contents. Do not create another key without the owner's decision.
A build signed with any other key does not install over it: Android requires uninstalling first, which deletes
the saves. Check a build's key with

```
/opt/android-sdk/build-tools/36.0.0/apksigner verify --print-certs app/build/outputs/apk/release/app-release.apk
```

If the key differs, tell the owner before they install: export every career first (Settings → Saves → "Back up this
career" → Export save…), uninstall, install, then import from the title screen. Never commit a keystore; if the
owner wants other agents to sign with the same key, they hand it over privately as a secret of that agent's
environment.

## Releases (GitHub)

The owner wants every finished APK pair on the repository's Releases page as well, so it can be downloaded on any
device.

**Claude Code cloud sessions cannot create releases.** On 15 Dec 2026 the REST call below was refused with HTTP 403
"Creating, editing, or deleting releases is not permitted for this session type". From such a session, send the
APKs in the chat and remind the owner of the manual steps below. An agent whose session is allowed to create
releases can use the API:

```
# create the release (and its tag) on a commit of the working branch
gh api -X POST repos/nkhanhhuyk/esports-manager/releases -f tag_name=<tag> -f target_commitish=<commit sha> \
  -f name="<title>" -f body="<notes>" -F prerelease=true
# upload each APK (id from the response above)
gh api -X POST -H "Content-Type: application/vnd.android.package-archive" --input release/esports-manager-native.apk \
  "https://uploads.github.com/repos/nkhanhhuyk/esports-manager/releases/<id>/assets?name=esports-manager-native.apk"
```

By hand, in a web browser on github.com: the repository → Releases → "Draft a new release" → "Choose a tag" and
type a new tag (e.g. `native-2026-12-15`) → target: the working branch → a title → attach the two APK files
(downloaded from the chat) → tick "Set as a pre-release" → "Publish release".

No release exists yet (the repository had none on 15 Dec 2026). Builds are listed in `docs/CHANGELOG.md`.

## Tests

```
ANDROID_HOME=/opt/android-sdk ./gradlew --no-daemon testDebugUnitTest                      # the full suite (40-55 min)
ANDROID_HOME=/opt/android-sdk ./gradlew --no-daemon testDebugUnitTest --tests dev.uem.em.MetaTest   # one class
```

* Results: `app/build/test-results/testDebugUnitTest/TEST-*.xml` (and the HTML report under
  `app/build/reports/tests/`). Add `--rerun` to run tests whose inputs did not change.
* The tests are JVM tests (JUnit 4); the screen tests use Robolectric with native graphics
  (`app/src/test/java/dev/uem/em/ui/`, e.g. `ScreenshotTest` renders real screens to `app/build/screens/*.png`).
  There is no instrumented (device) test.
* Robolectric failed to settle when a dialog contained a search text field. SearchSelect and the
  schedule picker now use a focusable menu. Run ui.LegacyFilterShotTest for real text entry and filter
  navigation in both editions. Keep the production path enabled in tests.
* **Probes** are tests that measure something and are skipped unless an environment variable is set
  (`Assume.assumeTrue(System.getenv("UEM_…") != null)`); examples: `UEM_FARM=1 … FarmDiagTest`,
  `UEM_DAYPROBE=150 … DayPhaseProbeTest`, `UEM_BOTSCAN=1 … BotMetaScanProbeTest`, `UEM_DYN=1 … DynastyProbeTest`,
  `UEM_ITEMPROBE=30 … ItemProbeTest` (heroes who end games with few items).
  Their results are written under `app/build/` (the tests' working directory is `app/`).
* Some knobs can be overridden for a test run with environment variables (`UEM_ROLE_META`, `UEM_META_PREF`,
  `UEM_CK_MM`, `UEM_HOG_CARRY`, `UEM_SHOP_AWAY`, …; see the `@JvmField var` constants in `sim/Draft.kt`,
  `titles/RoleMeta.kt`, `sim/Context.kt`, `sim/MobaEngine.kt`).
* The last full-suite results are recorded in `native-android/docs/QA_RESULTS.md` and in each follow-up of
  `native-android/docs/UPGRADE_REPORT.md`. As of the Forty-fifth follow-up (9 Dec 2026): 235 tests, 21 skipped
  probes, no failures, 43 minutes. Later runs are recorded in `docs/HANDOVER.md` and the session reports.

### Tests that matter for common changes

| Change | Run at least |
| --- | --- |
| Draft, metas, patches | `MetaTest`, `DraftVarietyTest`, `DraftAdaptTest`, `PickVarietyTest` |
| MOBA engine | `MobaBalanceTest`, `BoxScoreTest`, `FightOutcomeTest`, `KillSpreadTest`, `ClassKillsTest`, `RoleDeathsTest`, `RespawnTest`, `EngineSanityTest`, `KdaTest`, `ObjTallyTest`, `ComebackProbeTest`; then the quick model's tables (`QuickTableProbeTest`, `UEM_QTABLE=200`) and `QuickBoxScoreTest`, `QuickCalibrationTest` |
| Shooters | `ShooterBalanceTest`, `ShooterMapsTest`, `MapTest` |
| Nations, naturalisation | `NationsTest`, `ClubCountryTest`, `ImportRulesTest` |
| Saves, model fields | `SaveTest`, `SaveFormatTest`, `MigrationTest`, `OldSaveFixtureTest`, `SaveRecoveryTest`, `CompactTest`; a career of the last build delivered with `OldCareerProbe` (below) |
| Season loop, competitions | `SeasonTest`, `FormatsTest`, `QualificationTest`, `IntegrityTest`, `SimLoopTest` (ui) |
| Screens | `ui/ScreenshotTest`, `ui/LinkAuditTest` (`UEM_LINKS=1`), `ui/LaunchTest`; anything a page keeps with `remember`: `ui/OpenPageTest` (days are played while each page and tab is open; it must show what it shows when it is opened again); buttons, fields and dialogs of any page: `ui/TapAroundTest` (taps, scrolls and types all over the app; make it long with `UEM_TAPS`); a button whose work takes a moment (live matches): `ui/LiveTapsTest` (a second tap made before the page is drawn again must do nothing) |
| News, messages, social posts, help sentences | `ui/LinkWordsTest`; `ui/LinkWordsProbe` and `scripts/qa/text_lint.py` on a played career (below) |
| Memory | `HistoryPagingTest`, `HeapProbeTest`, `HeapSoakTest`, `CompactTest` |

### Amateur clubs, open cups and lineup fit

- `AmateurJobTest`: taking a club over, a season as champion with promotion, a season at the bottom with relegation. Its probes play a
  career and print it month by month: `UEM_JOB='lol:SK Telecom T1'` (or `UEM_JOB_FIRST=KE` for a country's best club),
  `UEM_JOB_DAYS`, `UEM_JOB_BOOST=92,92,25` (how good your players are, season by season), `UEM_JOB_SAVE=<folder>` with
  `UEM_JOB_SAVE_AT=<month>`; `UEM_JOB_MONEY=1` compares the budgets of clubs in many countries.
- `MoreLeaguesTest`: leagues joining a running career; `UEM_MORE=<folder with slot1>` and `UEM_MORE_DAYS` do it with a saved one.
- `OpenCupTest` (`UEM_CUPS=1` prints every cup of a December), `ui.OpenCupPagesTest`, `ui.AmateurClubPagesTest`.
- `LineupFitTest`, `SynergyTest`; `UEM_FIT=<folder with slot1>` and `UEM_FIT_DAYS` measure the gaps in every top-league lineup of a career.

### Careers from an older version

The owner moves careers from one build to the next with Export and Import, so every build that changes the model, the
calendar or the leagues must play such a career on. `OldCareerProbe` does both halves: in a checkout of the older commit
(`git worktree add <folder> <commit>`) `UEM_OLD_MAKE=<saves>` makes a T1 career with every game and saves it in June, in
September and after the season change; in the new code `UEM_OLD_SAVE=<saves>/d287 UEM_OLD_DAYS=200` loads a copy, compares
every recorded result, award and trophy, plays on, checks that no event is left unfinished and nobody plays twice on a
day, and saves and loads again. `UEM_SHOTS=1 UEM_SHOTS_SAVE=<saves>/d287 … ui.OwnerShotsProbe` draws its pages
(`UEM_SHOTS_WIDE=1` on the unfolded screen, `UEM_SHOTS_COACH=<handle>` that coach's page with all its tabs).
`UEM_WORDS=<saves>/d287 … ui.LinkWordsProbe` writes every word of its news, messages and social posts that opens a
player's page to `app/build/link-words.txt`, the most frequent first. Ordinary words, heroes, maps or places in that list
belong in `data/Words.kt`.

### Wording and pages of a long career

A new world has few awards, past seasons and moved players, so some faults only show in a career that was played on:

```sh
# Every page and tab of a saved career (T1's; with UEM_LINKS_TITLE=cs2 the best Counter-Strike club's): names that are no
# links, labels without width and texts over each other (parts stacked in a Box or a grid item) go to
# app/build/link-audit.txt, all texts to app/build/page-texts.txt (…-cs2.txt), cards of three phone screens or more to
# app/build/page-tall.txt (they belong in longCard/longTable), and texts that stop without a "…" are listed too. Without a save
# the test fails on any of them. Texts that end in
# "…" are listed in app/build/page-cut.txt, those with a name first: a name should be whole (FitText, NameUnder or a FlowRow).
# At the end of link-audit.txt stand short labels on several lines ("28 / Nov / 2026"): look at them, not all are faults.
# UEM_SHOTS_WIDE=1 walks the same pages on the unfolded screen of a foldable phone, where columns are narrower.
UEM_LINKS=1 UEM_LINKS_SAVE=<folder of a save "slot1"> ./gradlew testDebugUnitTest --tests '*LinkAuditTest'
# UEM_LINKS_ONLY=team,practice walks only these pages (their names in LinkAuditTest).
# The same walk also compares the colours of every text with what is drawn behind it: those below 3 : 1 go to
# app/build/contrast.txt. Run it for both themes after a change of colours (a fixed light colour is hardly readable on white).
UEM_LINKS=1 UEM_LINKS_CONTRAST=1 UEM_LINKS_THEME=light UEM_LINKS_SAVE=<folder> ./gradlew testDebugUnitTest --tests '*LinkAuditTest'
# Broken sentences in those texts, or in app/build/career-texts.txt (news, messages, posts; written by LinkWordsProbe).
python3 -I ../scripts/qa/text_lint.py app/build/page-texts.txt
# How long each page takes to open, to redraw while the game simulates and to scroll (the longest frame), the slowest
# first, with the functions the time goes to: app/build/redraw.txt. UEM_REDRAW_TABS=1 measures every tab as well.
UEM_REDRAW=<folder of a save "slot1"> UEM_REDRAW_TABS=1 ./gradlew testDebugUnitTest --tests '*RedrawProbe'
# Somebody exploring the app: 5,000 taps, scrolls and typed words, first on what was tapped least. Whatever crashes, stops
# a simulation or leaves the career damaged fails the test, with the steps that led to it. Another seed walks another way;
# run several, in Arena too (testArenaDebugUnitTest). Nothing goes to the internet.
UEM_TAPS=5000 UEM_TAPS_SEED=7 UEM_TAPS_SAVE=<folder of a save "slot1"> ./gradlew testDebugUnitTest --tests '*TapAroundTest'
```

The same questions are asked of the pages that need a career in a certain state (a covered result, a club that just went up, the
last match day): a page test calls `PageShots.theme(vm)` at its start, `PageShots.of(view, "name")` at every page it looks at and
`PageShots.tidy()` in an `@After` function, which fails with everything `ui/PageAudit.kt` found. With `UEM_SHOTS=1` the pictures go to
`app/build/owner-shots/` as well (`UEM_SHOTS_THEME=light` for the light theme; `UEM_SHOTS_WIDE=1` runs the test on the inner screen of a
foldable, which needs the rule `PageWindow`). Before such a test plays days itself it calls `PageShots.quiet(rule)`: a report that gets ready
meanwhile would otherwise touch the screen from a background thread (Compose's test clock does that, the app never does).

### Measuring career memory

For each revision, start with identical **copies** of a generated career. Use a dedicated test checkout and a private folder outside `app/build`. The soak test recreates its own `app/build/heap-soak` working folder. Keep the input, previous results and all owner data elsewhere. Set `UEM_SAMPLE_DIR` to the separate input directory and `UEM_SAMPLE_SLOT` to its slot name without the .uem suffix.

```sh
UEM_TEST_HEAP=448m UEM_HEAP="$UEM_SAMPLE_DIR" UEM_HEAP_SLOT="$UEM_SAMPLE_SLOT" UEM_HEAP_FIELDS=0 \
  ./gradlew testDebugUnitTest --rerun --tests dev.uem.em.HeapProbeTest
UEM_TEST_HEAP=448m UEM_SOAK_SAVE="$UEM_SAMPLE_DIR" UEM_SOAK_SLOT="$UEM_SAMPLE_SLOT" UEM_SOAK_FAST=1 UEM_SOAK_DAYS=740 \
  ./gradlew testDebugUnitTest --rerun --tests dev.uem.em.HeapSoakTest
```

Run separately with JDK 21 and ANDROID_HOME. Preserve `app/build/heap-probe.txt` before repeating. Compare heap after GC on reload, in-use heap after each day and storage separately. The day samples miss peaks within a day. The JVM heap omits file-backed pages and native graphics. Switching from a desktop test to the phone also changes the filesystem and memory pressure. Collect a second Arena Settings → Performance log after a signed build.

A change that only stores or remembers things differently must not change a career. `SameWorldProbe` plays a copy of a
career on and prints a fingerprint of its players, teams, organisations, staff, events and news every two weeks
(`UEM_SAME=<folder with slot1>`, `UEM_SAME_DAYS=98`). Run it in a checkout of the old commit (copy the test file there) and
in the new code: the lines must be the same.

`StepTimesProbe` measures what each step of a day costs on the main thread, as the app runs it (work on other threads and
pauses left out): `UEM_STEPS=<days>` with `UEM_STEPS_NAME=<name>` plays a new career, `UEM_STEPS_SAVE=<folder>` with
`UEM_STEPS_SLOT=slot1` a copy of a saved one; `UEM_STEPS_KEEP=<folder>` and `UEM_STEPS_AT=100,260` keep saves on the way. The
table goes to `app/build/steps-<name>.txt`. Measure on a quiet machine, old code and new code one after the other.

HistoryPagingTest checks fallback when storage is low, exact save bytes and edits using synthetic 10, 25, 50 and 100 season histories. It does not measure the cost of simulating those careers.

## The web version (not developed any more)

The repository root holds the older web / Capacitor version (`npm`, Vite, Playwright; see `README.md`,
`TESTING.md`, `ANDROID_BUILD.md`). Only its data folder `src/data/real/` is used by the native app.

## UI3 · compare two installs

From `native-android/` with the usual SDK and JDK, Claude Code runs `./gradlew assembleRelease assembleArena`
in one invocation. Keep the original signing environment. Verify each certificate, package ID and label.
For this comparison the owner requested two playable APKs, both optimised. Copy separately and never
overwrite the classic output with Arena.

| Edition | Application ID | APK under app/build/outputs/apk | File in release/ | JVM tests |
| --- | --- | --- | --- | --- |
| Esports Manager | dev.uem.em | release/app-release.apk | esports-manager-native.apk | testDebugUnitTest |
| Esports Manager Arena | dev.uem.em.arena | arena/app-arena.apk | esports-manager-arena.apk | testArenaDebugUnitTest |

The debug tasks remain `assembleDebug` and `assembleArenaDebug` for development. Keep both apps installed.
Use Settings → Saves → Back up this career → Export save… in one edition and Import on the other's title screen.
Use a new slot. Each app keeps its own copy. Saves and simulation progress do not sync.
