# V3 quality-kit handoff — 1 January 2027
Initial setup only. Base inspected: codex/v3-foundation at 0d2cc01702cd59414374560665984d5717abddb5. Existing V3 handover and test reports are historical evidence, NOT runs by this kit author. The project already has separate Original/Arena; this effort is V3 only.

## Added
- Quality plan, verified external repository metadata and optional reference clone script.
- Local/cloud tool and MCP setup, existing replay test instructions and strict security/asset workflow.
- Original visual concept boards (not screenshots of finished app or production 3D models) and official-source catalogue of desired shots, with existing V3 screenshot baselines.
- Shared master/stage prompts, asset manifest and evidence-based quality gates.

## Actual validation
Read-only GitHub inspection of V3 build files, StudioView/StudioFeed, renderer scripts, current handover and preview; verified source repository metadata; inspected original art boards. Python clone helper compiled and dry-ran Core + Tools successfully (no clone/network side effect). Checked catalogue count, manifest field counts and all 29 gallery image paths (27 existing V3 captures and 2 generated boards). PowerShell helper not run (pwsh unavailable). No Gradle, APK, MCP installation, Blender export or GPU/device run. No claim to have installed tools on owner's systems. No commercial artwork copied or extracted into public repo. Need agents to run the baseline and do actual art work.

## Next
1. Fetch latest V3 changes and merge kit into active branch normally; follow root AGENTS and V3 handover.
2. Baseline + tool smoke test, audit r160 loader path, confirm licence-ready asset candidates, ask owner before paid services or major architecture change.
3. Implement one shooter and one MOBA slice without regression; request visual approval before expanding.
4. Update existing handover, task board and session report on milestones.

## Template — update each milestone
- Branch / base SHA / latest SHA / worktree status:
- Agent/date; files changed:
- Goal and acceptance gate:
- Asset source/licence/approval:
- Commands run and exact actual results (pass/fail/skipped/not run):
- Screenshots/recording paths, fixture/tick/camera/viewport:
- Baseline vs after; device/GPU, frame times / memory:
- Save and simulation parity status:
- Security/offline/fallback status:
- Known issues/risks:
- Owner approvals or blockers:
- Next concrete tasks, file ownership:
- APK status (Claude Code only delivers):
- Push status:

## Codex · 1 January 2027 · Import checkpoint

PR #1 merged normally at 0c7157c8 after the depth/ankle fix 93e9a162. Standalone codex/v3-foundation. See v3/quality/README.md for the tested commands. Confirmed npm and embedded Three 0.160.0 builds have identical SHA-256. Node 24.22.3, npm 11.19.1, Chromium 156 + Python Playwright, Blender 4.3.2 CLI, Pillow 13, FFmpeg 7.1.5. Core and Tools downloader dry run only. No working graphics MCP exposed here. No attached Android device. Draco unavailable and not used. Inspected both original boards, local gallery via in-memory Playwright and official catalogues (MLBB shell only). Aim for clear actor/background contrast, directional gestures and broad material groups. Keep all references separate from shipped assets.

Belt (47), Tide (44), Willow (16), Suri (27) are project-original study meshes by Codex for this project, 1 January 2027. No third-party mesh, texture or animation, external licence or attribution. No external distribution approval. Authoring source v3/quality/{atlas,sculpt}.py, scratch assets/Name.blend and Name.glb. See evidence/import.json for actual optimized hashes, LOD triangles, sizes and clips. Authoring decimation emitted mesh warnings, requiring visual checks. Khronos validator on four optimized GLBs after identity root cleanup returned 0 errors, 0 warnings, with 20 joints, UVs and both maps. Pilot only. See evidence/Willow-before.jpg, lane tick 7, model 4, azimuth 0, all vision, 400x480, high. Full before set and Gradle still running. Next, load the same clips offline, inspect poses and provide recordings. No approval yet, no change to match or save code, no APK.

## Replay integration · 1 January 2027

From d13c5a5e. v3/quality builds an isolated single file with the pinned Three r160 loader. Four skinned actors, real cast and gear selection, event blends, painted UV swatches, wall-aware skinned silhouette shader and extra district/river dressing. First capture exposed reversed shoulder axes, gloves missing stocks, bangs hiding eyes. Corrected the anatomy, eye line, stance and costume identity. Second import, four GLBs, 0 Khronos errors or warnings. Mesh validation now done before export. Matched sampler warning on the shared packed texture. See evidence/turn-000 through 003 (same model settings as before) and Belt-shoulder pair, defuse 40.15, 800x460, high, default third-person camera, both teams. Only the lab uses these assets. Earlier web tests including cached depth, four layout sizes and HUD controls passed. Studio-moments, V3 Gradle, final pilot including first-person gloves, paired set and movies in progress. Mobile not tested. Still needs kinetic polish, cloth/weapon contact work and physical profiling. No scale-out.

### Capture checkpoint after 8b847949

Inspected front, side and back on all four. Current gallery is a working candidate. First-person pilot captured an interleaved attribute exception while extracting the hand from a GLB. Replaced getComponent with getX/Y/Z across strides. Recheck first person before approval. The lab remains outside the Android project. Baseline studio-moments passed 15 cues including both cover shots, plus five header sizes, plant/disarm and team vision. The full V3 unit run, final captures and audit are still in progress. Reproduction commands in v3/quality/README.md. No engine change, production character swap or APK.

## Grip review · 1 January 2027 · branch codex/v3-foundation, parent daab344f

The first pose comparison showed the crescent staff crossing Willow’s eyes at clash tick 16.95. Bake the weapon orientation in armature space relative to the moving hand and skin the front tabard to the leading thigh and belt. Re-exported all four studies with Blender 4.3.2, optimized via glTF Transform 4.1.1 and validated with gltf-validator 2.0.0-dev.3.10. No errors or warnings. Only Willow’s optimized GLB hash changed. Updated manifest and evidence/import.json. Re-capture the affected frames and inspect before judging.

The environment restarted during FoundationTest.tenSeasonRolloverAndHistoricalReplay. Full-suite result unavailable. A targeted 17-class/method run and both movies restarted. Original/arena untouched. No APK or renderer migration. Keep checking the long run and device budgets separately.

## Matched review · 1 January 2027 · study assets at 7d8ef021

The diagonal spectator default, ground contact and occluded fragment pass are V3 app changes. The import trial remains in v3/quality, outside all Android applications. Compare the current studio export after 93e9a162 to the isolated rig trial at 7d8ef021. They share the same camera fix. Three r160 is still the renderer. No simulation, art expansion, APK or save work.

See [capture order](evidence/shots.json). Each row lists zero-based chapter, camera, subject, tick, zoom, azimuth in eighth turns, vision (-1 observer, 0 blue, 1 red), width and height. High detail, labels on. The offline gallery holds 18 matched pairs per sport, including three turntable angles per pilot. The full-size captures come directly from the renderer and HUD. After the host restarted, recovered the baseline and 19 unchanged candidates as the original JPEG bytes from the gallery, then rerendered 17 views affected by the Willow change. Reviewed the four corrected fronts and the cast at clash tick 16.95. The staff now clears Willow's eyes. The gallery loaded every pair at 400×920, 920×400, 860×946 and 946×860 in offline Chromium.

| Replay and camera | Current studio | Study |
| --- | --- | --- |
| Winter Shoals, lane tick 43.6, follow Willow, 1.55× | [Before](evidence/Willow-arc-before.jpg) | [After](evidence/Willow-arc.jpg) |
| Cinnabar, defuse tick 40.15, Belt from cover, 1× | [Before](evidence/Belt-shoulder-before.jpg) | [After](evidence/Belt-shoulder.jpg) |

All use StudioTest's rally world in 2027. Lane is week 5, 170 vs 171, RUSH vs CONTROL. Clash is week 5, 822 vs 823, CONTROL vs BALANCED. Both use Sundertide 33. Defuse is week 1, 12 vs 13, default vs CONTROL, Cinnabar 32. Firefight uses the same matchup on current Keelwater. See StudioTest.kt for fixture selection and outcome checks. All ten embedded chapters in both offline files matched the ordered StudioTest data. The four optimized GLBs in the lab and the private source archive matched the hashes in evidence/import.json.

### What the images show

- Suri's wide brim and red shoulder layers separate from Willow's high bun, long aqua panels and staff. The spell and minion health bars stay legible close up. Brush can still hide a torso and the pit overview clusters labels. The board has a much richer mix of rock, plants and water edges. This trial retains the underlying cell art with additional contact tones and ripples.
- Belt carries a warm shield-shaped back plate. Tide has a light swept fringe and twin cylinders. The first-person view retains the existing sight picture with new glove surfaces, rail and receiver details. The recorded Tide impact at firefight tick 18.12 displays in both versions. At defuse 40.15 the tight wall pushes the shoulder camera close enough to crop most of the body. Further work on this framing and support-hand contact is needed. Distant architecture and costumes are simpler than the target.
- The Blender sources are scripted, editable studies. Shared anatomy and facial planes are still apparent. Walk speed blends idle and run. Dedicated strafe, crouch and walk cycles and manual cloth and wrist polish remain open. Figures face +Z, Y up in the viewer. Authoring uses (X, −Z, Y) in Blender. Root motion comes from the recorded position. The four optimized files total 3,660,028 bytes. Two RGBA8 512-square maps with full mip chains would require about 2.67 MiB per loaded actor before geometry, bones and driver overhead. This estimate excludes the offline HTML payload and is not a GPU measurement.
- Hold further cast work. The owner should judge motion, scale, faces, the full-map labels, the tight cover shot and the impact pose. Hardware and duration gates stay open.

## First review package · 1 January 2027 · after 271b4e9c

Ran capture.py, gallery.py, check-gallery.py, report.py and FFmpeg as in v3/quality/README.md. See [timing method and limits](../PERFORMANCE_BENCHMARKS.md#four-character-review--1-january-2027) and [hashes](evidence/results.json). Both movies decoded, each H.264, 121 distinct source frames, 576×324, 8 samples per second, 15.125 seconds. Inspected the decoded strips and individual frames. See reel.py for the cuts. Chronological ticks 0–60 inclusive at half-tick steps, high, observer, azimuth 7. No generated in-between frames. The Sundertide view follows Suri and Willow into the river, then cuts back to the full map. Breachwire opens behind Belt in Cinnabar round 11, follows Wisp planting, shows Belt firing from cover, the interrupted attempt and Ghostlight completing the defuse. The Breachwire recording started before Willow was regenerated. That sport uses only Belt and Tide, both byte-identical throughout.

Review files delivered privately as V3-Replay-Lab.html, V3-Depth-Baseline.html, V3-Before-and-After.html, V3-Sundertide.mp4, V3-Breachwire.mp4 and V3-Blender-Studies.zip. Rebuild in fresh scratch folders. Only the source and selected original stills belong in Git. Browser playback uses the existing controls plus Study shots. The lab adds no Android bridge. The offline audit passed the two observer masks, seek-away-and-back image equality, one active mesh level, finite grips, stable texture count across 16 draws, stage release, fallback and unchanged replay JSON. Android tests still in progress. No measured phone performance, APK, permission to expand, or production asset migration.

## Targeted V3 regression check · after 75f3e9a6

[Commands and results](../TESTING.md#diagonal-studio-and-four-character-pilot--1-january-2027). 45 tests in 17 classes passed without failures, errors or skips. No simulation changes. All ten fresh replay exports matched the viewer inputs byte for byte, including earlier revision clips. The database size reported by VaultTest after one season and a second fresh slot was 1,581,056 bytes. This is a host measurement of the main file only. Full suite restarted after the targeted run.

## Full host suite · 1 January 2027 · codex/v3-foundation

After e2347e8d, the unfiltered V3 test task passed 71/71 across 29 classes with zero errors, failures and skips. See [regression inventory](evidence/regression.json), [long career](../PERFORMANCE_BENCHMARKS.md#headless-and-storage-checks-from-the-full-suite) and [testing notes](../TESTING.md). The previous interrupted run is superseded. All ten fresh exports still match. Reference code, capture assets, tools and evidence pushed on the V3 branch. No APK. Next decision is owner review of both benchmark slices. Test on Android hardware before making any phone performance claim. The legacy and Arena products stay separate.

### Portrait and motion revision · 1 Jan 2027

Still a four-candidate review. The owner wants a closer match to the boards. Preserve the earlier results and import-first.json as the comparison. The current import.json and manifest describe the new Blender models. Original texture sheet provenance and hashes are in v3/quality/textures/README.md. The fitted faces, outfit panels, walking and lateral motion are in the scratch build only. Each joint receives either a lower-body or upper-body layer. The remainder of the cast uses existing art. No Android promotion, scale-up or visual approval yet.

### Field and equipment revision · 1 Jan 2027

The lab now uses original WebP surfaces for stone paving, brush, crown foliage, weathered masonry and reinforced cargo. The same tile tests and GL depth buffer determine the visible shell. Webs and posts close seams on adjoining crates. The four Blender candidates have garment and armour passes and the optical sight uses the weapon class. Lighting includes static ground shadows and projected cast shadows where stencil is available.

Checked the [lane](evidence/review2/024.jpg), [spell cast](evidence/review2/025.jpg), [third person](evidence/review2/022.jpg) and [first person](evidence/review2/013.jpg) from the [36 captured camera positions](evidence/review2/shots.json). The latest exports validated with no errors or warnings. The hard edges on the gloves, repeated panels, joint angles and clipping at close camera distances need further review. Keep this in the lab. Recordings, the capture audit and targeted Gradle verification were interrupted and resumed against the byte-identical lab. No Android integration or approval.

### Comparison controls · 1 Jan 2027

V3-Refinement-Compared.html compares the first study (pilot digest 93d7ef74… from the initial results) with the revised export at 8771664c. All 36 matches passed the gallery harness at each of the four viewport sizes, including the drag alignment check and latest-only view. See [gallery run](evidence/review2/compare-layouts.txt). Study framing and other test runs pending.

### Guided lab · 1 January 2027

[Before framing](evidence/review2/before-framing.jpg) shows the arc leaving the 400 dp camera. In the additional tour.html entry point only, bias the follow camera smoothly toward the recorded impact when both participants are visible, with no future lookahead. Check [Willow upright](evidence/review2/Willow-400.jpg), [Willow wide](evidence/review2/Willow-920.jpg) and [Belt on approach](evidence/review2/Belt-400.jpg). The original pilot.html remains the source for timing, same-camera comparisons and movies. The extra viewer has the same replay data and assets. The four layouts passed with both endpoints in the opening shot, each expected model present and no GL errors. The script also checked first-person selection and Fit map. See [layout results](evidence/review2/layouts.json) and [host tests](evidence/review2/gradle.json).

The GLB import, gait track and joint-weight checks passed for four models. The first draft of the timed audit used a competing CPU workload and inherited the 360 × 420 pose viewport. Recheck with an explicit viewport and an alternating measurement order. The old numbers remain in audit-concurrent.json. No Android tests or APK, and no rollout until approval.

### Second review package · 1 January 2027

The camera and environment study is isolated on codex/v3-foundation. Code checkpoints are b91a3bc2, 8771664c, 2493241b and 3c3293bf. [Paired audit and file checksums](evidence/review2/results.json) and [timing analysis](../PERFORMANCE_BENCHMARKS.md#isolated-repeat) supersede the provisional timing. The earlier tests remain historical evidence. Verify the actual changes using the [lab steps](../../../v3/quality/README.md) and [testing record](../TESTING.md#painted-surfaces-and-four-rig-revisions--1-january-2027).

Private files use the V3-Refinement- prefix. Lab.html is the guided viewer. Compared.html has 36 matched captures with the first pilot on the left, high detail on both sides. Both H.264 recordings use the same camera cuts as the earlier study, at 576 × 324, eight real renderer samples per second, 121 unique images each, 15.125 seconds. Both decoded fully. The guided opening additionally frames the visible cast. The ZIP includes all tracked V3 files, the four Blender sources, GLBs, packed atlases, base replay page and checks. Reopened all four .blend files using Blender 4.3.2, checked 20 bones, 10 tracks, all three bound resolutions and both packed textures. No reference boards or commercial game assets in the runtime.

Keep the original games and V3 production app untouched. User approval and physical Android profiling remain outstanding. The new faces and materials are clearer at lane and shoulder distances. The arms and weapon contact, shoulder camera near a wall, distant silhouettes, overlapping tags and repeating prop shapes are still weaker than the boards. The optional follow framing was checked on the opening exchange. Check longer chains on each side's vision before proposing wider integration. Do not expand the roster or migrate engines.

### Body projection study · 1 Jan 2027

Built on the 34721960 benchmark. New front/rear topology and UVs for the four approved test slots, including asymmetric poses, the hat, vest, coat and shoulder transitions. Two 1536 × 1024 sheets and one 1024 × 1024 port sheet live under `v3/quality/textures`. Recreate the rig sources with the commands in `v3/quality/README.md`. The four updated GLBs pass Khronos validation and the skin and movement checks. Capture and visual QA pending. Keep this in the lab.

Added guided portraits with camera-only yaw on drag. Reshot the final harbour horizon and replaced the overly bright canal wall test with small lights only on solid bank cells. See `evidence/review3` for triangle and texture tradeoffs. All four packed Blender source files reopened. Full paired rendering and phone checks pending.

### Wrist seating · 2 Jan 2027

Resumed at 80c28bf6. The four cast candidates now have shaped glove palms, thumbs, knuckles, fingers and cuff overlap. A two-link arm solve in `v3/quality/pilot.js` seats the Breachwire grips in weapon space and leaves the simulation unchanged. The heads now have shorter profiles and fitted temple details. Updated renderer checks include a return seek and a contact tolerance for each hand. The reel sampling rate is doubled to 16 Hz. Four saved Blender files reopened, the ten clip and skin checks passed and all four final GLBs have zero validation errors or warnings. The new wrist and playback captures are in progress. The earlier 35 passing Android tests on the same app code are recorded in `evidence/review3/gradle.json`.

### Paired capture · 2 January

[Study 3 evidence](evidence/review3/README.md) covers nine selected shots, the shared plan for all 36 comparisons, grip measurements on both operatives and the renderer audit at 8430488a. All four gallery layouts passed. Use the matching `V3-Atelier-Compared.html` with `V3-Atelier-Lab.html`. The original ten StudioTest fixture hashes agree with the stored Gradle result. The full-map labels and the shoulder angle near cover remain visible risks. No change to Kotlin, the shipping renderer or any save. Keep both casts restricted to the lab.

### Final study 3 check · 2 January 2027

The layout, source rebuild and movie checks are complete for this four-model study. See the [review notes and remaining issues](evidence/review3/README.md), [verified media](evidence/review3/results.json) and [host measurements](../PERFORMANCE_BENCHMARKS.md#articulated-costumes--2-january-2027). The updated recordings each contain 241 real samples at 704 × 396. Preserve the previous three review stages as historical evidence. No phone test or production integration. The current direction needs owner review, more seam and close-cover work and Android measurements before any expansion. Do not issue an APK for this lab.
