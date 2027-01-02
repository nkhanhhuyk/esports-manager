# V3 · Active development with OpenAI Codex

The owner is keeping V3 with Codex for now. No handoff or build requested. Current launch direction is in [the content brief](CONTENT_REQUIREMENTS.md). The earlier checkpoints below are historical.

V3 · Reinforcements and team tactics · Standalone V3 on codex/v3-foundation. Study 3 ready for owner review in the isolated V3 lab at renderer commit 8430488a. Rebuilt Willow, Suri, Belt and Tide, improved port and river surfaces and weapon contact. All 36 paired comparisons, eight screen checks, four portrait drags and both 241-frame recordings verified. All ten replay exports match. The prior 35 Gradle passes cover unchanged app code. Median software readback rose 4.8% with fewer peak calls. See docs/V3/QUALITY_KIT/evidence/review3 for remaining camera, seam, label and device risks. Approval pending. No rollout, APK, production app or save changes.

V3 · Sundertide 21 and Breachwire 22 on `codex/v3-foundation` have new silhouettes, larger basins, changing rivers and light, longer objective contests, lane and invasion decisions, hit feedback and coordinated entries. [Watch both replays](PREVIEW.md) · [balance](MATCH_BENCHMARKS.md) · [memory and compatibility](PERFORMANCE_BENCHMARKS.md). Full V3 suite passed 46/46 at e332adb. After packing visibility, 22/22 targeted tests passed. Next check pre-plant 1v2s and individual map bias. Original and Arena are unchanged. No APK or phone run.

**This is the third, separately installed Android app.** Keep Original (`dev.uem.em`) and Arena (`dev.uem.em.arena`) on the seven existing games. The owner wants ongoing updates for **all three**, then signed APKs for all three from Claude Code **after Claude adds the requested features**. No APK at this checkpoint.

Read the [owner brief](OWNER_BRIEF.md), [original vision and reconciled screenshot notes](../LONG_TERM_VISION.md), [screen index](SCREEN_INVENTORY.md) and [session](../SESSIONS/2026-12-27-codex-v3.md). Branch `codex/v3-foundation` includes `ea84f4a` and PH1–PH3. Check ancestry before merging to avoid reapplying PH work.

V3 lives in `v3/` with its own Gradle settings, manifest and storage. The first playable foundation is verified. Never install it over a previous edition or migrate old careers into the new universe. The two sports are **Sundertide** and **Breachwire**. These are original working names. The owner's current message supersedes the APK instructions in the supplied design text.

## Laning and return fire · 27 December

Full V3 verification on 986e99b passed 31/31 with zero skips, including 64,980 fixtures over ten seasons, historical replays and all four foldable layouts. The separate 64-fixture compatibility comparison matched the previous engines. Host tests only. No APK or device run. New results use revisions 11 and 12. [See the clips](PREVIEW.md). Check the frequency of first blood around the first objective on more seeds and in owner feedback.

## Watch week · Full maps · 27 December

Use a freshly played fixture. [Open the clips and screenshots](PREVIEW.md). New fixtures use Sundertide revision 11 and Breachwire revision 12. The former adds farming, delayed neutrals and conditional ganks. The latter adds reactive duels and view-relative poses in both cameras. Revisions 8 and 7 keep the former jungle and three-venue format. Squad now exposes automatic or manual Spells, venue choices and practice. Each new shooter round supports first-person POV. Gear compares the two sides. Builds shows their MOBA counterparts. Both pause on the selected timestamp and link to each player. Sundertide has six inventory slots, lane inhibitors and base guards. See the current [content status and next steps](DEVELOPMENT_ROADMAP.md#launch-content-status). Revision 6 remains available for eight-camp matches and 4 and 5 keep the original full maps. Scores without a version still open the old diagram, revisions 2 and 3 reopen their old arena, and the first spatial shooter scores retain revision 4. No schema change or release key needed.

* Battlefield.kt, District.kt and the terrain scripts share the authored map geometry. Walls and crates block movement and sight. Spatial.kt runs the same game for watched and off-screen fixtures. Heavy work stays in Manager.work. Keep the grid and revision intact when working on new match rules.
* Sundertide.kt handles the continuous three lanes, five-minion formations, towers, both Hearts, four camps per jungle quadrant, two rotating objectives, health, respawn and melee combat. See [MOBA rules](MOBA_RULEBOOK.md).
* Breachwire.kt handles two, three or four simultaneous sites depending on the week, both crews’ movement, vision and smoke, tactical splits, feints, post-plant retakes and attempts to recover the dropped relay. Revision 5 also adjusts timing and group protection. See [shooter rules](FPS_RULEBOOK.md).
* Broadcast.kt and PixelStage.kt open on the whole field. Tap, pinch or pan. Use the minimap or Whole map, follow a starter, or cycle the teams’ vision. Auto cam cuts between clashes, major objectives and the relay. The three plans and the lane or site priority in Squad are optional. Tap the call in the spectator controls for timings, team plans and current jobs. These are pre-resolved spectator matches. A watch advances the week once, replays never advance time.
* Preserve the original hero and Operative art, 48 skills, five gun profiles, gear, ammo, hits and shields from the 26 Dec work. The 26 Dec separate stage backgrounds are for historical results.

## Reference material

- [Full-map and combat direction](https://drive.google.com/drive/folders/1Rf-5Q609RMnQJDqhJGbJDX3jQhb0JjIo) reviewed on 27 December. Original assets only.
- [6v6 discussion](https://drive.google.com/drive/folders/1bDmBORtSPwfkTWZAnbIVmas8pcUEyhC7)
- [UI references](https://drive.google.com/drive/folders/1GiDgI0HVkKbA2WHKTMeT2qxGQM6Nm41B)
- The owner's Arena-UI-Gallery.html contains 247 interface designs and 13 live concepts. Use it for hierarchy, density and match staging. Do not package reference screenshots or third-party assets. Arena-UI-Kit.zip exceeded the Codex transfer limit, so its original files remain unverified.

## Earlier GitHub checkpoint

27 December 2026, 00:50 UTC. Outgoing OpenAI Codex, incoming Claude Code. [Repository](https://github.com/nkhanhhuyk/esports-manager). Fetch origin and inspect the tip of `codex/v3-foundation`. Last tested source commit `3bbbda4`, pushed. Only documentation and captures follow that source commit. Unmerged. No open pull request at the last check.

The base is `ea84f4a` on `codex/player-game-history`, including Claude's `fdc4c4d`. Review the PH handover in [the main handover](../HANDOVER.md) before integration. Fetch and compare with your latest branch. Merge the V3 branch normally, preserving newer work. PH1–PH3 are already in its ancestry. V3 work after ea84f4a changes only v3/ and docs/. Do not replace an existing edition or use the existing save directory.

## What works

* Start a career with a seed and year, choose from 250 territories and 1,000 clubs, and run both divisions. Universe.kt creates identities for 16,000 players on demand. Six starters and two substitutes per sport. Set tactics, swap players, inspect profiles and continue both divisions together.
* Calendar.kt plays six domestic weeks and eight world rounds. Follow standings and champions, start another season and revisit your earlier scores. Vault.kt keeps separate local slots and commits the whole week in a single SQLite transaction.
* Match.kt dispatches old and new scores by resolver version. The legacy Replay.kt and TacticalField.kt paths remain only for older results.
* MainActivity.kt, Careers.kt, Style.kt, Stadium.kt, Desk.kt and Squad.kt provide the Android UI. [View actual test renders](PREVIEW.md). See [design](GAME_DESIGN.md), [asset sources](ASSET_MANIFEST.md), [Sundertide](MOBA_RULEBOOK.md) and [Breachwire](FPS_RULEBOOK.md).

## Verification and risks

JDK 21, SDK 36. From v3/ run `../native-android/gradlew -p . --max-workers=1 :app:testDebugUnitTest`. Full V3 suite on 1e4ec21 passed all 27 with zero skipped, covering 10 simulated seasons, 400 replay samples, SQLite failure injection, launch, system Back, both map cameras, both team vision filters, shooter balance checks and four foldable sizes. After the comparison and camera changes, all four InterfaceTest layouts and both VisorTest methods passed on 5009ce1. See [tests](TESTING.md) and [host measurements](PERFORMANCE_BENCHMARKS.md). No real phone, emulator, signed build or APK. No new tests of Original or Arena for this isolated change. [Known gaps](KNOWN_ISSUES.md) include a local-only first save schema without backup export. Do not use this foundation as the only copy of a long-running career.

## Next work in order

1. First play a fresh Watch week for each V3 game on the owner’s device, check landscape and unfolded gestures, then measure next-week time. Review performance, camera readability and strategy balance across additional seeds on all eight active venues. Protect historical results before adding mutable players. In Vault.kt, Universe.kt and Match.kt add versioned match inputs including the twelve ordered identities, skills, orders, rules and generator version. Keep a v1 read path, use an additive migration and test a v1 file across a simulated transfer and skill change. Assert that the old lineup, recorded events and result remain identical after reload. Benchmark disk and heap impact before adopting the new encoding. See [schema](DATABASE_SCHEMA.md) and [resolver](SIMULATION_ARCHITECTURE.md).
2. Continue phase 2 of [the roadmap](DEVELOPMENT_ROADMAP.md). Generate staff, introduce development and retirement, AI registrations, contracts and recruitment, then deepen the domestic and international pyramids. Keep delegation easy.
3. Expand the character roster, draft, equipment, pixel-art match viewer, long-career reliability and management screens. The reference index describes the target. Only the first slice is implemented. Respect the owner's exclusions and ask before reintroducing deferred systems.
4. Add the owner's outstanding features before compiling. When the owner is ready, Claude Code tests, signs and sends the updated Original, Arena and separate V3 APKs. Verify all three can coexist. Keep release keys outside the repository and preserve Original and Arena signing continuity.

## Graphics-quality kit · 1 January 2027 (documentation checkpoint)
Owner's revised V3 direction: MLBB and Wild Rift for Sundertide and VALORANT for Breachwire, as quality and genre benchmarks with original content. The [quality kit](QUALITY_KIT/README.md) adds a branch-specific inspection, existing renderer-first GLB asset pipeline, source links, two original conceptual art boards, tool setup, QA gates and a [master prompt](QUALITY_KIT/MASTER_PROMPT.md). Review [gallery](../../references/v3/index.html). No game code, tests, build, signing, APK, save change or device work in this checkpoint. Continue from latest V3 branch and follow existing collaboration notes. Next: run baseline/replay and tooling checks, build licensed original rigged-asset benchmarks; owner approval before full-cast expansion or engine migration. Original/Arena unchanged.
