# Study 3 · articulated costumes

Baseline is the second lab on `codex/v3-foundation` at 34721960. Its original asset inspection is archived next to its results in `../review2`. Earlier experiments included disconnected upper arms, a horizon above the rooftops, and a flat pale bank that drew the eye away from the lane. Those frames are excluded. Use the latest lab and the original game recordings from StudioTest to reproduce this evidence.

* `../import.json` lists current GLB hashes, source and exported byte counts, and validation results. Every GLB uses one 1024 × 1024 sRGB albedo map and one 256 × 256 packed surface map. Each joint name and attachment is compatible with the existing benchmark player.
* `rigs.json` measures the skinned buffers per level of detail. Its RGBA8 texture number includes mips. It does not count temporary base64 strings, framebuffer memory, other terrain or VRAM driver overhead. The extra paint resolution costs 3 MiB per active rig. Measure target device memory before expanding to more slots.
* Each named model reopened from a packed Blender file with all 20 bones, 3 attached LODs and 10 animation tracks. The projection sheets are offline inputs. No image planes stand in for the actors. The full clothes and both sides of the face use separate UV islands on a joined ring surface. The hero staff and bow are weighted to the right wrist. Breachwire attaches the recorded loadout and extracts its hand mesh from the animated character.
* Runtime import still runs in a sandboxed Three.js 160 review page. The optional guided file adds four portrait shortcuts and continuous drag to inspect the fitted costumes. Standard replays, comparison frames and loadout assignments are unchanged.

The combined triangle count at close range is lower than the second study. Willow uses more triangles for the glove and staff details. The higher-resolution albedo is a tradeoff. Do not use these numbers as a 12-character device budget.

| Player | Previous near triangles | Rebuilt near triangles | Rebuilt GLB bytes |
|---|---:|---:|---:|
| Belt | 13,734 | 11,028 | 1,726,832 |
| Tide | 12,624 | 10,720 | 1,612,948 |
| Willow | 9,882 | 10,332 | 1,899,952 |
| Suri | 10,174 | 9,704 | 1,657,160 |

## Matched shots · 2 January 2027

Renderer at `8430488a`, Three.js r160. The [capture plan](shots.json) includes the chapter, camera, subject, fractional tick, zoom, eighth-turn, vision and pixel dimensions for each pair. Both views use High, names on, scale 1. The previous study's delivered gallery supplied the exact 36 baseline pictures. The latest 36 were drawn in offline Chromium with SwiftShader. The gallery harness switched between paired, slide and latest views on all 36 comparisons at each of 400 × 920, 920 × 400, 860 × 946 and 946 × 860. No page errors or external dependencies. Use [the build steps](../../../../../v3/quality/README.md) for the rendering and verification commands.

| View | Frames to inspect |
| --- | --- |
| Rigged models, front | [Willow](000.jpg), [Suri](001.jpg), [Belt](002.jpg), [Tide](003.jpg) |
| Cinnabar | [First person, tick 40.15](013.jpg), [approach from behind, tick 2](022.jpg) |
| Winter Shoals | [Early lane, tick 16](024.jpg), [arc, tick 43.6](025.jpg), [river exchange, tick 23.6](030.jpg) |

The [runtime audit](audit.json) checked each shooter at tick 7 of the defuse chapter. The largest distance between the two glove centres and their respective weapon-space targets was under 0.0000002 model units across Belt's rifle and Tide's pistol. Rewinding after sampling tick 50.5 gave identical images for each character. This checks two reference poses. Individual finger contacts and arm travel between poses still require visual review. Both sides' vision at three fight ticks, repeated MOBA pose, one visible LOD per model, stable texture count across the timed draws, release of cast instances, fallback and unchanged replay content passed. The [first timing pass](concurrent.json) shared the CPU with movie capture. Repeated the [audit](audit.json) after recording and decoding stopped. Both passes agree on the grip distances. Use the second set of durations for diagnostics.

## Guided browser checks

The [layout results](layouts.json) give the live viewport and canvas sizes, active candidates and camera for each game at all four sizes in Chromium. Willow's opening cast kept the origin and target inside the gameplay canvas. Belt's third-person view started at tick 2 of the defuse chapter. The test also switched from Belt's sight to Fit map and turned each of the four portraits by dragging at 946 × 860. Rotation kept the clock fixed at tick 7.

Sundertide's clip covers 0 through 60 in the clash chapter, starting on the full map, following Suri, then Willow, then Suri, and returning to overview. Decoded 241 different frames at 704 × 396. The frame rate is chosen for the file. These are offline captures.

## Review against the art targets

The strong changes are visible in the front and rear garment paint, the outline of Suri's brim and bow against Willow's long robe and staff, the contrasting weights of the two operative silhouettes and the brighter port skyline. At lane distance the improved paint reads mainly as larger colour shapes. The two art boards remain the targets. The older minions, neutral, other ten players and some hard-edged props still stand out beside the rebuilt cast.

The following ratings are visual review notes on the kit's 0–4 scale. Approval remains open.

| Category | Rating | Evidence and remaining risk |
| --- | ---: | --- |
| Models and materials | 2 | Front, side and back shots 0–11. Better tailoring and silhouettes. Fine side seams and wrist intersections still show. |
| Animation | 2 | Pose rewind and aim targets pass. Watch Belt during the reload and Willow during the cast. Fingers move with each palm. |
| Environment | 2 | Shots 22 and 24. Improved freight and river banks. Repeated props and incumbent creatures still show. |
| Lighting | 2 | Compare the port approach with the shadowed lane. Ambient shading is stronger on the costumes than on the old units. |
| VFX and readability | 2 | The opening cast fits all four screens. The centre of the pit fight in shot 30 has overlapping beams and armour. |
| Camera and visibility | 2 | Two-team visibility checks passed. At tick 40.15 shot 12 shows the barrel instead of a clean over-shoulder view. In the first-person clip near tick 38 Saber is immediately in front of Belt at (400,560) versus (400,592) in the recording. Their body briefly fills the view. Do not reveal opponents behind cover to address this. |
| HUD | 2 | Gallery controls fit. Full-map group labels crowd together in shot 31. |
| Android stability | Untested | No physical device. Successful desktop WebGL tests cannot close this gate. |

Before scaling up, review both games with the owner, refine camera collision and crowded labels, inspect side seams, grip travel and foot contact, then profile a physical Android WebView including prolonged playback. No new characters or production renderer changes are authorized by this study.

## Final media check

Breachwire follows the Cinnabar approach and overhead plant, switches to Belt's sight at tick 29, then follows the last exchange and defuse. The [report](results.json) verified the embedded recordings and their order, GLB hashes, three environmental paint files, all 72 paired JPEGs and both 15.0625-second H.264 streams. Each MP4 contained 241 distinct decoded frames, confirmed separately by counting unique frame hashes from `ffmpeg -v error -xerror -i FILE.mp4 -f framemd5 -`. Sampled the decoded images at 12 times per movie and inspected the corner frames at playback scale. Use the [separate timing comparison](../../../PERFORMANCE_BENCHMARKS.md#articulated-costumes--2-january-2027). Median CPU readback was about 4.8% slower for the new pair even with lower peak calls.

The private owner downloads use the prefix `V3-Atelier-` with `Lab.html`, `Compared.html`, `16-Sundertide.mp4`, `16-Breachwire.mp4`, `Cast.jpg` and `Source.zip`. The unnumbered movies and older gallery are from earlier attempts. Use the numbered ones here.
