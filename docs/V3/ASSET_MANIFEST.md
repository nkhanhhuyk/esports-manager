# Asset sources

| Input | Use |
| --- | --- |
| studio/pigment.js · visageURL | Original AI-generated face texture sheet, 30 December 2026, made for V3 with OpenAI image generation. 1254 × 1254 sRGB, 16 original adult character designs in 4 × 4 cells. Encoded as WebP at quality 93. Rows 1–2 serve Sundertide and 3–4 serve Breachwire. atelier.js registers eyes and mouth positions, feathers the edges into the skin, and bakes the current twelve faces into a single shared texture. The earlier canvas painting remains available while decoding. No external network request or third-party likeness. |
| studio/atelier.js and figures.js | Original parameterised head meshes, facial painting, hairstyles, armour, clothing, hands, footwear, props and an inspection backdrop. A 1024 × 768 sRGB face atlas for 12 slots is generated locally on demand. Original meshes use the existing Three.js renderer and animation data. No commercial models, logos or textures were imported. |
| v3/app/src/main/assets/places.tsv | Country code, geography and language tags extracted from native-android/app/src/main/assets/gamedata.json. Do not reorder rows. |
| v3/app/src/main/assets/names.json | Copy of the repository's scripts/names/build_names.py output. Includes curated and Faker name components and the upstream MIT notice in the license field. No imported player rosters. |
| res/drawable/v3_mark.xml, Style.kt, TacticalField.kt | Original app mark, game marks, procedural club crests and two Canvas diagrams. Uses system typography and AndroidX Material icons. |
| Arena-UI-Gallery.html and linked folders | Owner-supplied inspiration. The screen index records references. No gallery code, reference images or photographs bundled in the Android app. |
| Arena-UI-Kit.zip | Transfer exceeded 32 MiB. Contents unseen. Inspect provenance and compare to the gallery before incorporating any assets. |

The two chevrons on the teal wave mark stand for the two banks of Sundertide. The two coral signal arrows identify Breachwire. All names and art remain working designs. Check for accidental name collisions before publication.

## Combat art · 26 Dec

All new art is drawn from code without outside art inputs. Rebuild from v3/ with Python and Pillow 13 using `python3 tools/draw_sprites.py` , `python3 tools/draw_stages.py` and `python3 tools/draw_worlds.py`. Android loads the checked-in PNGs from drawable-nodpi. Pillow is an offline art tool only.

| File | Layout |
| --- | --- |
| contestants.png | 24 rows of six 52×52 frames. Hero and Operative rows align with Arsenal. Four stride frames, one attack pose, one hit pose. |
| armory.png | 17 rows of 52×32. Five gun silhouettes and twelve hero weapons. Mirrored, aimed and animated independently from the body. |
| reef0–3.png | Four 600×320 lane and river backgrounds. Original carved paving, forest, water and lamps. |
| quay0–1.png | Two 600×320 harbour sites with roof lines, piers and cargo stacks. |
| estuary.png and exchange.png | 496×368 original battlefields baked from Battlefield.kt and drawn at 992×736 world units. No reference images are used as input. |
| wilds.png | Eleven 48×48 sprites, matching Creature ordinals. Rebuild via python3 tools/draw_wilds.py in v3. |
| sunbreak.png, canopy.png, frostline.png | 656×464, 720×496 and 784×560, baked from District.kt via python3 tools/draw_districts.py. Each tile uses 16 art pixels and 32 world units. |

Decode the current title's art off the UI thread. PixelStage draws sprites with nearest-neighbour sampling and paints the effects, tags, objectives, structures, creeps, shields and numbers over the backgrounds. No copied gallery image or external character is in these files.

## Loadouts and Breachwire revision 10

Run the following repository scripts from v3/ with Python and Pillow. Android uses the baked PNGs and needs no Python dependency.

| Script | Output |
| --- | --- |
| tools/draw_loadouts.py | loadouts.png, 24-pixel item and Spell icons, first Spell at atlas offset 24 |
| tools/draw_venues.py | Sixteen terrain PNGs with hand-authored approaches, pads, connectors and cover. Writes VenueTiles.kt for matching navigation and visibility. Preserve these layouts for revision 10. |
| tools/draw_visor.py | facades.png, four wall and crate materials per theme, and hands.png, five weapon views with gloves |

## Facing angles

The original generator in v3/tools/draw_sprites.py produces facings.png for all 12 Operatives. Each has five views with six animation frames. Mirroring the three oblique and side views gives eight compass directions. The atlas loads only for Breachwire's first-person venues.

## Current draft and spectating art

Diorama.kt projects coloured blocks at eight headings for the Match book, overhead observer and first-person characters. It caches up to 384 images for poses, perspectives, team colours and weapon rigs. Many characters share silhouettes and motions. Weapon art uses the five gun families with per-model accents. The in-game kit uses the extended loadout atlas. draw_worlds.py and draw_wilds.py supply the new basin and creature artwork. The directional cover indicators and fire patches are drawn from match geometry. No external character models or recordings are bundled.

## 3D direction study · 29 December 2026

Reviewed the owner's fourteen screenshots, the [League of Legends play guide](https://www.leagueoflegends.com/en-us/how-to-play/) and its jungle footage, [Mobile Legends store images](https://apps.apple.com/sg/app/mobile-legends-bang-bang/id1160056295), the [VALORANT arsenal](https://playvalorant.com/en-us/arsenal/) and [an ability demonstration](https://playvalorant.com/en-us/agents/sova/). The owner's gameplay stills were the most useful reference for Mobile Legends. The store also featured event promotions. General references included light against foliage, readable silhouettes, restrained weapon finishes and strong ability highlights.

This pass originally used code-built geometry, surface marks and effects. The 30 December revision below adds original painted materials. The existing Three.js distribution and licence are unchanged. External art, footage, overlays, audio, character identities and gun assets are excluded.

## Cloth and equipment · 29 December 2026

The Godot editor is an optional authoring tool for changes to v3/motion/bake.gd. The exported poses, garment profiles, equipment geometry and joint logic are original. No Game Studios scripts, Godot engine libraries, external art or motion-capture files are packaged. See [STUDIO.md](STUDIO.md) for the rebake command. The default designs intentionally share clothing across related roles. The eight Android replays and the source reader are separate from any Android APK.

## Painted grounds · 30 December 2026

The optional 3D stage uses a new original image generated for V3 with OpenAI image generation. No reference-game assets are included. `studio/pigment.js` contains one 1254 × 1254 WebP sheet compressed at quality 93. In row order the materials are meadow, lane stone, worn plaster and paving slabs. The sheet is stored as a data URL so the offline review and the Android host share the same bytes without allowing an external image origin. The first three-dimensional frames can use local flat fills while decoding. On load the paused frame redraws too. The sheet costs about 6 MiB decoded, separate from the single active field texture and the 512² wall tile. The rest of the costumes, spell artwork, street components and equipment remain original code-built geometry and shading.
