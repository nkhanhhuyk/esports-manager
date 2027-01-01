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
