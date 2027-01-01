# Independent release track

## Current visual gate

Second review at 8771664c and later on codex/v3-foundation. [Material and character evidence](QUALITY_KIT/HANDOFF.md#field-and-equipment-revision--1-jan-2027) now covers new portrait surfaces, skinned outfits, layered walk and side steps, brush, engraved paving, reinforced freight and weapon sights. Review the existing four in motion before any new cast. Next checks are two-hand contacts on the bow and rifle, close wall clearance in the shoulder camera, heavy combat labels and performance on a physical WebView. The approval and hardware gates remain open.

### Earlier study

The [paired images and playback evidence](QUALITY_KIT/HANDOFF.md#first-review-package--1-january-2027) are ready for owner review. Full V3 host suite passed 71/71. Keep the next iteration limited to the same four candidates. Priorities from inspection are the wrist and stock contact, shoulder-camera clearance against walls, dedicated lateral movement, crowded labels and softer terrain edges. Profile the exact same cuts on Android before production adoption.

Use [the four-character lab](../../v3/quality/README.md) and [the staged quality gates](QUALITY_KIT/QUALITY_GATES.md) before authoring a larger cast. Compare matched replays for both sports. The models are unapproved candidates. Use the owner’s current direction for material, animation and spectator quality. Keep the existing Three.js viewer and the independent Kotlin engine. Artist refinement, Android profiling and explicit owner review precede adoption or any expansion.

### Previous production camera checkpoint

Compare **Corner peek · eyes** and **Corner peek · chase** on Keelwater at ¼×, then review the round 15 smoke clear. Check shot alignment, shoulder clearance and crossing behind solid freight. Compare **6v6 · River clash** to **Laning** on the current layout. Measure frame pacing on the handset, including the wind and river in whole-map mode.

Check **Moments → Mid river brush**, both side entrances and the Keelwater hit cameras on the Find N5, folded and unfolded. Verify that Low quality still distinguishes reeds from trees. Profile the extra street detail in a long spectating session. Compare [the current kill mix](MATCH_BENCHMARKS.md) to another competition before tuning pistol buys again.

Compare **Model → Next action** against a replay from the same tick in both games. Review the face silhouettes, moving trim, staff framing and hand contact on the bomb kit. Check overhead legibility on the Find N5 and measure WebView load time, frame pacing, thermal behaviour and memory through repeated chapter switches. More individual faces and animation variations can follow an on-device review. Keep the current viewer and the headless career simulation independent.

Start with **Model** in both games. Rotate each cast member and compare the neutral version against the moving rig with the follow and shoulder cameras. Watch for clipping around the grip, scarf, train and chest. Then review the painted 3D pass on the same recordings. Check the distinction between the crew carrying a rifle and the archer at the river. Inspect the helms and capes when the camera faces the back of each wave. Confirm that the extra outlines and spell highlights still read in a crowded fight and in colourblind mode. Measure WebView memory at first load and after switching matches, and check sustained 30 FPS on a phone before choosing any larger textures. The current procedural outfits share a skeleton and pieces. The cast now has sculpted faces, a procedural face atlas and fitted gear. After phone measurements, evaluate how much individual garment painting, separate body rigs and finger animation would improve recognition at playing distance.

Review [Godot-authored motion](PREVIEW.md) in the 3D viewer, especially direction changes, hand placement during reloads and contact while moving sideways. Profile the shared clothing buffer and near-camera placement on Android before raising detail. The full roster still shares rigs and movement families.

Check [the larger units and action labels](PREVIEW.md) at phone size during crowded fights. Review the [3D prototypes](STUDIO.md) at full-map scale, in Lineup and during the Winter Shoals fight and 2-, 3- and 4-site rounds. Cross-check the shorter regroup interval in more careers and measure attack balance across the sixteen expanded tactical venues. Review the selected casts at match scale, then profile frame pacing, thermal load, memory and WebView startup on hardware. Only after review, commission distinct models across all 120 heroes, 72 Operatives, creatures, equipment, icons and map kits. The new painted fantasy and angular tactical direction supersedes the earlier pixel art and cartoon miniature briefs. Judge the new meshes and effects at match distance before increasing their complexity. Keep simulation and saves independent.

The [initial content requirements](CONTENT_REQUIREMENTS.md) are launch targets. Versions 15/16 introduce the first large roster and equipment pass. Players can leave all slots on Auto. The Match book in Squad contains the catalogue and draft preferences. This is a first balance pass. The counts below refer to entries, not bespoke designs or unique mechanics.

## Launch content status

| System | Running in this slice | Launch target |
| --- | --- | --- |
| Sundertide characters | 120 profiles using 12 active effect families and 10 passive families | 120 heroes and 600 abilities including passives |
| Equipment | 180 recipes and items, 60 Sigils in six paths | 180 items and 60 Sigils |
| Universal Spells | 16, including one Subjugate with three stages | 16 |
| Jungle and map | 28 types rotating across Estuary, Glass Caldera and Winter Shoals | 28 types and 3 maps |
| Breachwire characters | 72 Operatives with four slots built from five ability families | 72 Operatives and 288 abilities |
| Weapons | 60 models in nine categories using five firing rigs, four melee backups | 60 firearms and 4 melee weapons |
| Utility | 12 canisters, six shield profiles, four armour profiles, 24 gadgets in six families | Separate systems for 12 universal grenades, 6 shields, 4 armour configurations and 24 gadgets |
| Venues | 16 practice venues, alternating eight-map league pools | 16, with rotations and further tactical depth |

### Still in progress

* Individual lore, signature art, authored abilities, specialties and finer counterplay. Many entries share effects, firing animations, icon silhouettes and AI policies. The block models use cached orthographic projections, not a free camera through fully modelled 3D scenery.
* More diverse lane geometry, site approaches and defender retakes. The three maps share the same three lane centrelines, with different jungle geometry, cover and pits.
* Revision 18 adds directional, breakable cover, throw placement, area breaches and separate armour. See [the shield rules](FPS_RULEBOOK.md). Full-height solid walls remain fixed. More inventory controls, lifetime player utility statistics, dedicated equipment icons, additional placement strategies and a full tuning pass remain open.
* Versioned external content packs, scheduled releases, cross-career validation, complete match analytics and device performance verification remain outstanding. Earlier lists below are planning notes.

### Recommended development order

1. Preserve versioned match inputs and content IDs before changing old squads or introducing patches. Keep regression fixtures for old results.
2. Compare kit and economy choices across roles. Track why bots time utility, how often they waste it and when they give up a useful angle.
3. Add pick, ban, usage and counter statistics to the existing Match book, including Sigil paths. Verify sample sizes across patches.
4. Grow rosters and objectives in tested groups with distinct mechanics and art. Audit statistics across maps and roles, then add configurable releases and rotations. Keep existing replay versions independent.

## Broader management roadmap

**Checkpoint 27 Dec 2026.** Phase 1 is in place. The season, interaction and replay work is an initial slice of the later phases. [Start here](HANDOVER.md#next-work-in-order).

1. Audit and isolate. Keep the native Kotlin and Compose baseline. Extract sfc32, names and geography. Establish a reliable first playable season and test save boundaries.
2. Grow the world. Add staff, academies, amateur and university pyramids, continental and national-team routes, promotion, contracts, development and AI finance. Keep every territory active.
3. Expand the first twelve heroes and twelve Operatives into larger character catalogues, role flexibility, ability interactions, drafts, equipment and map pools.
4. Track the same results and statistics for watched, replayed and background games. Benchmark long careers.
5. Expand shared management pages and editors against the screen index. Add navigation, search, bookmarks, filters and accessible touch equivalents.
6. Continuous spatial matches, camera controls, team vision, lane and site priorities and 16 Breachwire maps, vetoes and a first-person camera are in place. Measure handheld readability, timing and gestures on the actual device. Continue improving AI, ability interactions and formation spacing.
7. Implement patch evolution, history, advanced career starts and customisation. Resolve owner decisions on previously deferred systems before enabling them.
8. Run repeated seasons, upgrades, failure injection, performance and real-device checks. Claude signs and delivers the three apps after the owner's additions.
