# CLAUDE.md — notes for Claude Code

**Read `AGENTS.md` first.** Its rules apply to Claude Code in full; this file only adds what is specific to
Claude Code's sessions. Then read `docs/HANDOVER.md` and `docs/TASK_BOARD.md`.

## The owner's standing requests to Claude Code

* **Suggest what to build next, every time** (the owner, 16 Dec 2026: "at the end of each reply and github push can
  u also suggest what features shld be implemented next"):
  * end **every reply** to the owner with a short "Suggested next features" list (three to five items, most
    useful first, one line each saying what it adds for the player);
  * with **every push**, keep `docs/HANDOVER.md` → "Suggested next features" current, and end the message of the
    push's last commit with a `Suggested next features:` paragraph (the same items, one short line each);
  * suggest features that do not exist yet: read the code and `docs/TASK_BOARD.md` first, and do not suggest what
    the owner deferred (`docs/ROADMAP.md` → Deferred). Suggestions are not approved work; build them only when the
    owner asks.
* **Both APKs with every build** (release and debug), sent in the chat as attachments (`AGENTS.md` §8).
* **Pictures of people:** real players and coaches keep their real photos; drawn faces (facesjs) and the face editor
  are only for generated people and people without a photo (16 Dec 2026, `docs/DECISIONS.md`).

## Environment (Claude Code on the web / cloud sessions)

* The repository is cloned at `/home/user/esports-manager`; the Android project is `native-android/`.
* The Android SDK is at `/opt/android-sdk`: every Gradle command needs `ANDROID_HOME=/opt/android-sdk`.
* There is no phone. Never claim a change was tested on a real device; Robolectric screen tests and JVM tests are what
  can be run (`docs/BUILD_AND_TEST.md`), and before a build goes out its release APK is opened on a virtual phone, which
  works slowly here (the same file → Before a build goes out). Say exactly what was opened there and what was not.
* The release and debug APKs are signed with `~/.android/debug.keystore` (certificate SHA-256 `67:4C:13:9A:…:5E:EC:C1`
  since 22 Dec 2026, see `AGENTS.md` §8). If a session lacks that file, ask the owner to attach the keystore they keep
  (never to paste it), install it with mode 600 and check the fingerprint before building.
  It must never be committed or pasted anywhere.
* GitHub: `gh api` (REST) works; `gh` porcelain commands that use GraphQL do not. **Creating a release is refused
  in these sessions** (HTTP 403 "not permitted for this session type", 15 Dec 2026): send both APKs in the chat
  and give the owner the manual steps in `docs/BUILD_AND_TEST.md` → Releases. Do not look for another route.
* Push with retries: `for i in 1 2 3 4; do git push -u origin <branch> && break || sleep $((2**i)); done`.
* **Builds for the other agents** (the owner's rule, 16 Dec 2026; `AGENTS.md` §8): Claude Code makes every APK.
  When the owner forwards another agent's build request, or says that agent stopped: `git fetch origin`, find its
  branch (`git branch -r`), read its commits and its `docs/HANDOVER.md` / `docs/TASK_BOARD.md` to see where it
  stopped, merge the branch into `claude/ultimate-esports-manager-et6ogw` (a plain merge; never rewrite its
  history), run at least the tests that cover the change, then build, check and send both APKs and note the build
  in `docs/CHANGELOG.md`. Only what the other agent pushed can be seen.
* Project skills: `.claude/skills` is a symbolic link to `.agents/skills` (82 game-development skills and a router,
  `AGENTS.md` §9). Claude Code reads the skill list when a session starts, and with this many skills it may
  shorten some descriptions in the list (its listing budget); `/skills` shows them all.

## Working habits that have mattered here

* Long Gradle runs go in the background; never two Gradle builds at once; do not edit `app/src/main` while a
  build is compiling it (the build would pick up half an edit).
* Probes (measurements) are JUnit tests gated by an environment variable (`UEM_…`), so the normal suite skips
  them; they write their results under `native-android/app/build/` (the test working directory is `app/`).
* Experiments and scratch files go in the session's scratchpad, not in the repository.
* Python helpers are run with `python3 -I`.
* Keep the owner informed with short status lines during long work.
* In texts about players and staff, use they/them.
* Commit messages: describe the change; no model names in commits or files.
* No requests to Liquipedia, Fandom or Leaguepedia; stop at the first HTTP 429 from Wikidata. AI Horde requests
  (art scripts) use the anonymous client agent `art-batch:1.0:anonymous` and the key from the environment's
  network secret, never a key in a file.

## V3 visual quality kit
When the owner requests V3 graphics or match presentation, the existing standing instructions above still apply. Read the V3-specific section in AGENTS.md and `docs/V3/QUALITY_KIT/MASTER_PROMPT.md` and the active V3 handover before changing `v3/`. Coordinate with Codex; keep Original and Arena separate. Do not deliver an APK for unapproved benchmark changes.