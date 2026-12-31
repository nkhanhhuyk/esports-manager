# Reference repositories (verified GitHub metadata 1 Jan 2027)
Do not clone all by default. The Core group is sufficient for the first asset spike. Download source separately from the repo using the opt-in script; inspect upstream and pin commits. The metadata licence field is not a licence review: check each dependency, asset, attribution and distribution requirement. None of these repositories was installed or executed during kit preparation.

| Repository | Group | GitHub default branch | Repo licence metadata | Use |
|---|---|---|---|---|
| [mrdoob/three.js](https://github.com/mrdoob/three.js) | Core | dev | MIT | Study r160-tagged GLTFLoader, animation skinning, materials and shadows; don't copy the dev build into r160. |
| [KhronosGroup/glTF-Sample-Assets](https://github.com/KhronosGroup/glTF-Sample-Assets) | Core | main | review | Use per-asset licensed samples only to validate loader features; not final game art. |
| [KhronosGroup/glTF-Validator](https://github.com/KhronosGroup/glTF-Validator) | Core | main | Apache-2.0 | Validate model assets. |
| [donmccurdy/glTF-Transform](https://github.com/donmccurdy/glTF-Transform) | Core | main | MIT | Inspect, deduplicate and optimize GLB assets, choose codecs only after testing. |
| [zeux/meshoptimizer](https://github.com/zeux/meshoptimizer) | Core | master | MIT | Geometry simplification and optional compression after decoder and WebView checks. |
| [google/filament](https://github.com/google/filament) | Alternative | main | Apache-2.0 | Native Android renderer/gltfio sample comparison only if existing Three.js proof fails. |
| [microsoft/playwright-mcp](https://github.com/microsoft/playwright-mcp) | Tools | main | Apache-2.0 | Optional interactive browser MCP; existing Python Playwright is primary. |
| [ahujasid/mcp-for-blender](https://github.com/ahujasid/mcp-for-blender) | Tools | main | GPL-3.0 | Local Blender tooling, inspect upstream, never vendor GPL code into runtime. |
| [Mugen87/yuka](https://github.com/Mugen87/yuka) | AI/reference | master | MIT | Steering and decision patterns only; keep Kotlin authoritative. |
| [isaac-mason/recast-navigation-js](https://github.com/isaac-mason/recast-navigation-js) | AI/reference | main | MIT | Navigation example only; do not replace deterministic simulation with renderer pathfinding. |
| [gkjohnson/three-mesh-bvh](https://github.com/gkjohnson/three-mesh-bvh) | Optional web | master | MIT | Visual raycasting if needed; not authoritative LOS. |
| [godotengine/godot-demo-projects](https://github.com/godotengine/godot-demo-projects) | Alternative | master | MIT | Study animations, scene layout, lighting; no engine migration by default. |
| [godotengine/tps-demo](https://github.com/godotengine/tps-demo) | Alternative | master | NOASSERTION | Movement/animation reference, individual code and asset licences need review. |
| [dimforge/rapier](https://github.com/dimforge/rapier) | Optional web | master | Apache-2.0 | Physics reference only, existing collision rules authoritative. |
| [wolfpld/tracy](https://github.com/wolfpld/tracy) | Profiling | master | NOASSERTION | Potential host profiler; no need to integrate now. |
| [baldurk/renderdoc](https://github.com/baldurk/renderdoc) | Profiling | v1.x | MIT | Debug supported graphics pipelines after environment review. |

## Further documentation
- Three.js r160 tag: https://github.com/mrdoob/three.js/tree/r160 ; do not assume latest Three.js supports old device targets. https://threejs.org/docs/ (read exact release documentation).
- glTF 2.0: https://registry.khronos.org/glTF/specs/2.0/glTF-2.0.html
- Filament: https://github.com/google/filament/tree/main/android ; test with same release host tools.
- No need to use CUE4Parse, game file extraction, or DirectX11. Use original models, permissively licensed assets, or commissioned work.
- Existing V3 tool directory and skill library are the strongest project-specific reference. Clone source only into a sibling directory and never commit clones to this public repo. Script downloads shallow refs, records SHA, skips existing dirs, and does not install packages or execute repo scripts. Review the selected sources and use fixed SHA for subsequent runs.

Cross-platform alternative from repo root: `python3 -I scripts/v3-quality/download_reference_repos.py --group Core` (dry run); append `--execute` only after reviewing. Repeat `--group Tools` etc. Windows equivalent: `powershell -NoProfile -File scripts/v3-quality/download-reference-repos.ps1 -Groups Core` (dry run), then `-Execute` if wanted. In cloud, network may be restricted; never circumvent such restrictions.
