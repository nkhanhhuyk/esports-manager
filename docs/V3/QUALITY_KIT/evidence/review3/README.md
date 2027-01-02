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
