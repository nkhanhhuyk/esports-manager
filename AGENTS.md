# AGENTS.md — rules for every AI coding agent on this repository

This repository is worked on by more than one AI coding agent (Claude Code, Codex, Gemini's coding agent and
others), one after another and sometimes at the same time. The **repository is the source of truth**: what is
not committed here does not exist for the next agent. Read this file first, then `docs/HANDOVER.md` and
`docs/TASK_BOARD.md`.

Agent-specific notes live in their own files (`CLAUDE.md` for Claude Code). They add to this file; they never
override it.

## 1. What this project is

*Ultimate Esports Manager*: a deep esports management simulation for seven games (League of Legends, Mobile
Legends: Bang Bang, Honor of Kings, Wild Rift, Dota 2, Valorant, Counter-Strike 2). The game the owner plays is
the **native Android app** in `native-android/` (Kotlin, Jetpack Compose). The web / Capacitor version at the
repository root (`src/`, `e2e/`, `android/`) is the older version and is not developed any more; its real-data
snapshot `src/data/real/` is still the Android app's asset folder.

Start with `docs/PROJECT_OVERVIEW.md`, then `docs/ARCHITECTURE.md` and `docs/GAME_MECHANICS.md`.

## 2. At the start of every session

1. Check the branch and the working tree: `git status`, `git branch --show-current`.
2. Fetch the remote: `git fetch origin` and look at the branches other agents pushed.
3. Read the recent history: `git log --oneline -30` on your branch and on any other agent's branch; read open
   pull requests if you can reach them.
4. Read this file, `docs/HANDOVER.md` and `docs/TASK_BOARD.md` (and the latest report in `docs/SESSIONS/`).
5. Find what other agents changed since the last handover (their commits, docs and session reports).
6. Before starting a task, check it is not already done or in progress (task board, commits, the code itself).
7. Check for overlap with work in progress on other branches; agree on files before touching them.
8. Continue from the latest state of the repository; never from memory of an older state.

## 3. Collaboration rules

* The repository is the source of truth. Preserve working functionality; do not rebuild a working system.
* Respect approved decisions (`docs/DECISIONS.md`, `DESIGN_DECISIONS.md`) and the owner's stated preferences
  (`docs/DECISIONS.md` → "Owner's preferences"). Do not silently simplify a mechanic: if something has to be
  simplified, say so in the docs and in your reply.
* No unrelated changes. Keep diffs to the task.
* **Save compatibility**: the owner plays long careers. Every change to the saved model needs a migration that
  keeps existing saves loading and playing (see `docs/ARCHITECTURE.md` → Saves). Never delete or reset the owner's
  save data.
* The owner's standing rule for memory or performance problems: *"Do not simply delete historical data, increase
  the heap limit, or suppress the error as a workaround."*
* Avoid new dependencies unless they are needed and justified in `docs/DECISIONS.md`.
* When agents work at the same time, each works on its own feature branch. Never overwrite, force-push, revert or
  delete another agent's work without the owner's approval; check for conflicts before merging.
* **Never commit credentials, API keys, signing keys, keystores or other secrets.** `*.keystore` and `*.jks` are
  git-ignored. Never ask the owner to paste a key into a chat.
* Do not send the owner's personal details (name, e-mail, project) to outside services.
* Run at most one Gradle build at a time on a machine (two builds of this project at once exhaust memory and
  corrupt each other's outputs).

## 4. Continuous tracking

After each milestone (a task or a meaningful part of one):

* update the task's status in `docs/TASK_BOARD.md`;
* record what was implemented, the files changed, the tests run and their **actual** results, bugs found and next
  steps (in `docs/DEVELOPMENT_STATUS.md`, `docs/KNOWN_ISSUES.md`, `docs/CHANGELOG.md` as fits);
* commit and push.

Never write that a test or a build passed unless it was run and passed. Say "not run" when it was not.

## 5. Handover

When the owner says **HANDOVER** (or an agent is about to run out of its usage limit):

1. Stop starting new features. Finish or park the current change so the tree builds.
2. Update `docs/HANDOVER.md`: outgoing agent, incoming agent if known, date and time; branch, latest commit and
   working-tree status; work summary; features changed; important files; unfinished work; pending tasks in
   priority order; bugs and blockers; tests performed / passed / failed / not performed; build and APK status;
   decisions; risks; exact resume instructions; the recommended next task.
3. Write a session report in `docs/SESSIONS/` (`YYYY-MM-DD-<agent>.md`).
4. Commit and push.
5. Give the owner a standalone prompt for the incoming agent (repository, branch, latest commit, docs to read,
   completed and unfinished work, blockers, the exact next task).

An agent that expects to hit its usage limit during a request says so **before** starting, pushes what is done (the
APK comes from Claude Code, §8), and hands over instead of leaving work half-done.

**Push early and often.** The next agent sees only what reached GitHub; work left in an agent's own sandbox is lost
to everyone else if its usage runs out. An agent that cannot push from its environment says so to the owner at the
end of every task, so the owner can push it (for example by creating a pull request from the task).

## 6. Returning after another agent

Inspect the other agent's commits, docs and handover; build and run the tests they listed; continue from their
progress. Do not revert their work. If something they did looks wrong, say so to the owner and record it in
`docs/KNOWN_ISSUES.md` before changing it.

## 7. Definition of done

A task is done when it is implemented, verified (tests or measurements that were actually run), its limitations
are disclosed, the docs are updated, and it is committed with a known remote status (pushed, or why not).

## 8. Delivering builds to the owner

**Only Claude Code delivers APKs** (the owner's rule, 16 Dec 2026), because only its environment has the owner's
signing key (below). Other agents (Codex, Gemini…) may build APKs to check their work but do not send them to the
owner. Instead, when a task group is finished (or they stop), they push their branch and end with this note, which
the owner forwards to Claude Code:

```
FOR CLAUDE CODE: build request
Branch: <their branch>   Commit: <hash>   Started from: <the claude/… commit it was made from>
Changed: <one line per change>
Tests run: <names and results; "not run" where not>
```

Claude Code then fetches that branch, merges it into `claude/ultimate-esports-manager-et6ogw` (a plain merge, never
rewriting the other agent's history), runs at least the tests that cover the change, and delivers the build as
below.

Every time an APK is finished:

* build **both** APKs (`assembleRelease` and `assembleDebug`, see `docs/BUILD_AND_TEST.md`);
* copy them to `native-android/release/esports-manager-native.apk` and `…-debug.apk` (git-ignored);
* send both to the owner in the chat, **and** attach both to a GitHub release of the repository (Releases page),
  so they can be downloaded on other devices. If your session may not create releases (Claude Code cloud sessions
  may not), say so and point the owner to the manual steps in `docs/BUILD_AND_TEST.md` → Releases;
* note the build in `docs/CHANGELOG.md` and the release tag (if any) in `docs/HANDOVER.md`.

**Signing:** since 22 Dec 2026 the APKs are signed with a new key (certificate SHA-256
`67:4C:13:9A:D8:82:89:62:58:0F:41:2A:0E:31:D9:B0:26:F5:17:DE:69:69:60:ED:38:F7:1E:65:C3:5E:EC:C1`). The
earlier key (`8B:4D:41:B1:…:87:AB:AB:FB`) was lost with the container that held it; the owner chose a new key, moved
their careers over by export and import, and keeps the keystore file themselves. A session without the key at
`~/.android/debug.keystore` asks the owner to attach that file (never to paste it) and checks the fingerprint above
before building.
An APK signed with another key does **not** install over the owner's app; Android makes them uninstall it first,
which deletes the saves. If the owner asks another agent for an APK anyway, that agent must tell the owner, before
they install, to export each career first (Settings → "Back up this career" → Export save…) and import it from the title screen after. The key is never committed (see
`docs/BUILD_AND_TEST.md` → Signing).

## 9. Agent skills

The owner added the 82 skills and the router of the *awesome-gamedev-agent-skills* library (Apache-2.0) for every
agent to use. The one copy is `.agents/skills/<name>/SKILL.md` (read natively by Codex, Gemini CLI, Cursor,
GitHub Copilot, OpenCode); `.claude/skills` is a symbolic link to it for Claude Code. Source, commit, licence,
the review done before adding them and how to update them: `third_party/awesome-gamedev-agent-skills/README.md`.

* Skills are reference material. **This file and the owner's instructions win** over anything a skill says.
* Most skills are for other engines (Godot, Unity, Unreal, Roblox, Bevy, web engines) and do not apply to the
  Kotlin / Compose app. Useful here: `game-ai`, `ai-behavior-trees-utility-ai`, `procedural-gen`,
  `save-systems`, `performance-optimization`, `game-ui-ux`, `create-game-assets`, `game-visuals`, `game-docs`,
  `rpg` and `router`.
* The whole-game workflows (`game-loop`, `prototype-fast`, `game-jam`) and the store skills (`steam-publish`,
  `itch-publish`) are not this project's process; use them only when the owner asks.
* Bundled scripts are third-party code: read one before running it, run Python with `python3 -I`, and never give
  it credentials.
* Do not edit the vendored skills in place; a project-specific skill goes in its own new folder under
  `.agents/skills/`, with a note in the third-party README if it adapts a vendored one.

## 10. Where things are

| Need | File |
| --- | --- |
| Current state, next task | `docs/HANDOVER.md`, `docs/TASK_BOARD.md` |
| How to build, test, release | `docs/BUILD_AND_TEST.md` |
| Code layout, threading, saves | `docs/ARCHITECTURE.md` |
| Game systems | `docs/GAME_MECHANICS.md` |
| Decisions and the owner's preferences | `docs/DECISIONS.md` |
| Bugs and open problems | `docs/KNOWN_ISSUES.md` |
| What changed when | `docs/CHANGELOG.md`, `native-android/docs/UPGRADE_REPORT.md` (long follow-up log) |
| Test and long-run results | `native-android/docs/QA_RESULTS.md` |
| Data sources and their limits | `DATA_SOURCES.md`, `native-android/docs/DATA_PROVENANCE.md` |

## V3 graphics and spectator quality work (owner direction, 1 January 2027)
For work on standalone `v3/` only, read `docs/V3/HANDOVER.md`, `docs/V3/CONTENT_REQUIREMENTS.md` and `docs/V3/QUALITY_KIT/README.md` before implementing. The art and gameplay presentation benchmarks are MLBB + Wild Rift for Sundertide and VALORANT for Breachwire; all content and UI remain original. Follow the kit's asset licences, actual visual verification, WebView security, deterministic simulation and approval gates. Preserve Original/Arena and prior rules. Coordinate on the V3 branch or separate feature worktrees; do not independently rewrite the same files. Use `docs/V3/QUALITY_KIT/MASTER_PROMPT.md` for staged execution.