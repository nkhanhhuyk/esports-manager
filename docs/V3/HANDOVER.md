# V3 · OpenAI Codex to Claude Code

## 26 Dec · Match broadcast

The club desk can play the selected fixture after saving both divisions. Replays reconstruct skill and weapon events on original animated maps. Revision 1 keeps its old viewer. [Session](../SESSIONS/2026-12-26-codex-v3.md).

## 26 Dec · Combat revision 2

New fixtures use six-a-side combat with per-player HP, mana, protections, gun economy, ammo, skills and a relay bomb. Old score JSON maps to revision 1. New viewer in progress. [Session](../SESSIONS/2026-12-26-codex-v3.md).

**This is the third, separately installed Android app.** Keep Original (`dev.uem.em`) and Arena (`dev.uem.em.arena`) on the seven existing games. The owner wants ongoing updates for **all three**, then signed APKs for all three from Claude Code **after Claude adds the requested features**. No APK at this checkpoint.

Read the [owner brief](OWNER_BRIEF.md), [original vision and reconciled screenshot notes](../LONG_TERM_VISION.md), [screen index](SCREEN_INVENTORY.md) and [session](../SESSIONS/2026-12-26-codex-v3.md). Branch `codex/v3-foundation` includes `ea84f4a` and PH1–PH3. Check ancestry before merging to avoid reapplying PH work.

V3 lives in `v3/` with its own Gradle settings, manifest and storage. The first playable foundation is verified. Never install it over a previous edition or migrate old careers into the new universe. The two sports are **Sundertide** and **Breachwire**. These are original working names. The owner's current message supersedes the APK instructions in the supplied design text.

## Reference material

- [6v6 discussion](https://drive.google.com/drive/folders/1bDmBORtSPwfkTWZAnbIVmas8pcUEyhC7)
- [UI references](https://drive.google.com/drive/folders/1GiDgI0HVkKbA2WHKTMeT2qxGQM6Nm41B)
- The owner's Arena-UI-Gallery.html contains 247 interface designs and 13 live concepts. Use it for hierarchy, density and match staging. Do not package reference screenshots or third-party assets. Arena-UI-Kit.zip exceeded the Codex transfer limit, so its original files remain unverified.

## Resume from GitHub

26 December 2026, 15:35 UTC. Outgoing OpenAI Codex, incoming Claude Code. [Repository](https://github.com/nkhanhhuyk/esports-manager). Fetch origin and inspect the tip of `codex/v3-foundation`. Last tested source commit `2fc4785`, pushed. The worktree was clean at that checkpoint. The handover follows in a documentation-only commit. Unmerged. No open pull request at the last check.

The base is `ea84f4a` on `codex/player-game-history`, including Claude's `fdc4c4d`. Review the PH handover in [the main handover](../HANDOVER.md) before integration. Fetch and compare with your latest branch. Merge the V3 branch normally, preserving newer work. PH1–PH3 are already in its ancestry. V3 work after ea84f4a changes only v3/ and docs/. Do not replace an existing edition or use the existing save directory.

## What works

* Start a career with a seed and year, choose from 250 territories and 1,000 clubs, and run both divisions. Universe.kt creates identities for 16,000 players on demand. Six starters and two substitutes per sport. Set tactics, swap players, inspect profiles and continue both divisions together.
* Calendar.kt plays six domestic weeks and eight world rounds. Follow standings and champions, start another season and revisit your earlier scores. Vault.kt keeps separate local slots and commits the whole week in a single SQLite transaction.
* Match.kt runs lane and river contests in Sundertide and attack, defence, purchases, relay installation and cuts in Breachwire. Replay.kt and TacticalField.kt reconstruct events and player totals. The visuals illustrate zones. They do not simulate continuous movement or vision.
* MainActivity.kt, Careers.kt, Style.kt, Stadium.kt, Desk.kt and Squad.kt provide the Android UI. [View actual test renders](PREVIEW.md). See [design](GAME_DESIGN.md), [asset sources](ASSET_MANIFEST.md), [Sundertide](MOBA_RULEBOOK.md) and [Breachwire](FPS_RULEBOOK.md).

## Verification and risks

JDK 21, SDK 36. From v3/ run `../native-android/gradlew -p . --max-workers=1 :app:testDebugUnitTest`. Passed 11 of 11, zero skipped, covering 10 simulated seasons, 400 replay samples, SQLite failure injection, launch, system Back and four foldable sizes. See [tests](TESTING.md) and [host measurements](PERFORMANCE_BENCHMARKS.md). No real phone, emulator, signed build or APK. No new tests of Original or Arena for this isolated change. [Known gaps](KNOWN_ISSUES.md) include a local-only first save schema without backup export. Do not use this foundation as the only copy of a long-running career.

## Next work in order

1. Protect historical results before adding mutable players. In Vault.kt, Universe.kt and Match.kt add versioned match inputs including the twelve ordered identities, skills, orders, rules and generator version. Keep a v1 read path, use an additive migration and test a v1 file across a simulated transfer and skill change. Assert that the old lineup, recorded events and result remain identical after reload. Benchmark disk and heap impact before adopting the new encoding. See [schema](DATABASE_SCHEMA.md) and [resolver](SIMULATION_ARCHITECTURE.md).
2. Continue phase 2 of [the roadmap](DEVELOPMENT_ROADMAP.md). Generate staff, introduce development and retirement, AI registrations, contracts and recruitment, then deepen the domestic and international pyramids. Keep delegation easy.
3. Implement the later brief phases including character kits, draft, equipment, moving pixel-art match views, long-career reliability and management screens. The reference index describes the target. Only the first slice is implemented. Respect the owner's exclusions and ask before reintroducing deferred systems.
4. Add the owner's outstanding features before compiling. When the owner is ready, Claude Code tests, signs and sends the updated Original, Arena and separate V3 APKs. Verify all three can coexist. Keep release keys outside the repository and preserve Original and Arena signing continuity.
